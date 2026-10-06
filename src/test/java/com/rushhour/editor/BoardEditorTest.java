package com.rushhour.editor;

import static org.junit.jupiter.api.Assertions.*;
import com.rushhour.factory.VehicleFactory;
import com.rushhour.io.DefaultBoard;
import com.rushhour.model.*;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Atomic draft edits, replacement and complete-start validation. */
class BoardEditorTest {
    /** An overlap, invalid length, bad exit or unknown identity cannot change the draft. */
    @Test
    void failedChangesPreserveExactSnapshot() {
        var editor = new BoardEditor(DefaultBoard.create());
        var old = editor.snapshot();
        assertThrows(IllegalArgumentException.class, () -> editor.changePosition("C", 1, 1));
        assertThrows(IllegalArgumentException.class, () -> editor.setLength("D", 99));
        assertThrows(IllegalArgumentException.class, () -> editor.setLength("D", 0));
        assertThrows(IllegalArgumentException.class, () -> editor.setExit(new Exit(PlayerType.A, Exit.Side.RIGHT, 0)));
        assertThrows(IllegalArgumentException.class, () -> editor.removeVehicle("unknown"));
        assertThrows(IllegalArgumentException.class, () -> editor.addVehicle(DefaultBoard.create().vehicle("A")));
        assertSame(old, editor.snapshot());
    }

    /** Orientation is replaced, and previously retained snapshots stay unchanged. */
    @Test
    void validOrientationLengthPositionAndRemovalProduceNewValues() {
        var editor = new BoardEditor(DefaultBoard.create());
        var old = editor.snapshot();
        editor.setOrientation("C", Orientation.HORIZONTAL);
        editor.setLength("C", 3);
        editor.changePosition("C", 3, 4);
        assertEquals(Orientation.VERTICAL, old.vehicle("C").orientation());
        assertEquals(Orientation.HORIZONTAL, editor.snapshot().vehicle("C").orientation());
        assertEquals(3, editor.snapshot().vehicle("C").length());
        assertEquals(4, editor.snapshot().vehicle("C").column());
        editor.removeVehicle("C");
        editor.addVehicle(VehicleFactory.create("X", 0, 0, 2, Orientation.VERTICAL, VehicleType.NORMAL));
        assertFalse(editor.snapshot().vehicles().containsKey("C"));
        assertTrue(editor.snapshot().vehicles().containsKey("X"));
    }

    /** Hero reassignment demotes the previous hero as one validated transaction. */
    @Test
    void heroReassignmentIsAtomicAndRequiresCompatibleExit() {
        var editor = new BoardEditor(DefaultBoard.create());
        var old = editor.snapshot();
        assertThrows(IllegalArgumentException.class, () -> editor.assignHero(PlayerType.A, "C"));
        assertSame(old, editor.snapshot());
        editor.clearExit(PlayerType.A);
        editor.assignHero(PlayerType.A, "C");
        assertEquals(VehicleType.NORMAL, editor.snapshot().vehicle("A").type());
        assertEquals(VehicleType.HERO_A, editor.snapshot().vehicle("C").type());
        editor.setExit(new Exit(PlayerType.A, Exit.Side.BOTTOM, 3));
        assertTrue(editor.playableBoard().isPlayable());
    }

    /** A hero's immutable axis can be replaced after clearing its old exit. */
    @Test
    void heroOrientationReplacementNeedsReconfiguredExit() {
        var editor = new BoardEditor(DefaultBoard.create());
        var old = editor.snapshot();
        assertThrows(IllegalArgumentException.class, () -> editor.setOrientation("A", Orientation.VERTICAL));
        assertSame(old, editor.snapshot());
        editor.clearExit(PlayerType.A);
        editor.setOrientation("A", Orientation.VERTICAL);
        editor.setExit(new Exit(PlayerType.A, Exit.Side.BOTTOM, 1));
        assertEquals(Orientation.VERTICAL, editor.playableBoard().vehicle("A").orientation());
    }

    /** Removing a hero is permitted in drafts but prevents play until repaired. */
    @Test
    void incompleteDraftCannotStartGame() {
        var editor = new BoardEditor(DefaultBoard.create());
        editor.removeVehicle("B");
        assertThrows(IllegalArgumentException.class, editor::playableBoard);
        editor.replaceBoard(Board.draft(3, 4, List.of(), List.of()));
        assertEquals(3, editor.snapshot().rows());
        assertThrows(IllegalArgumentException.class, editor::playableBoard);
    }
}
