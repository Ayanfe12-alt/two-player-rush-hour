package com.rushhour.model;

import static org.junit.jupiter.api.Assertions.*;
import static com.rushhour.model.Orientation.*;
import static com.rushhour.model.VehicleType.*;

import com.rushhour.factory.VehicleFactory;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Placement, snapshot and complete-layout validation tests. */
class BoardTest {
    /**
     * Creates a neutral fixture placement.
     * @param id case-sensitive fixture vehicle identifier
     * @param row zero-based anchor or expected resulting row for this case
     * @param column zero-based anchor or expected resulting column for this case
     * @param length vehicle cell count under validation
     * @param orientation immutable vehicle axis
     * @return immutable neutral fixture vehicle
     */
    private Vehicle normal(String id, int row, int column, int length, Orientation orientation) {
        return VehicleFactory.create(id, row, column, length, orientation, NORMAL);
    }

    /**
     * Creates an empty draft fixture.
     * @return empty validated editor draft
     */
    private Board empty() { return Board.draft(6, 12, List.of(), List.of()); }

    /**
     * Creates two compatible hero fixtures.
     * @return two compatible hero placements
     */
    private List<Vehicle> heroes() {
        return List.of(VehicleFactory.create("A", 1, 1, 2, HORIZONTAL, HERO_A),
                VehicleFactory.create("B", 3, 5, 3, VERTICAL, HERO_B));
    }

    /**
     * Creates matching exit fixtures.
     * @return assigned compatible openings for both heroes
     */
    private List<Exit> exits() {
        return List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 1),
                new Exit(PlayerType.B, Exit.Side.BOTTOM, 5));
    }

    /**
     * Rejects invalid board dimensions.
     * @param rows board row count under validation
     * @param columns board column count under validation
     */
    @ParameterizedTest
    @CsvSource({"0,12", "6,0", "-1,12", "6,-1"})
    void dimensionsMustBePositive(int rows, int columns) {
        assertThrows(IllegalArgumentException.class, () -> Board.draft(rows, columns, List.of(), List.of()));
    }

    /** Verifies occupancy of both axes and empty neighboring cells. */
    @Test
    void occupancyFollowsVehiclePositions() {
        var h = normal("H", 0, 0, 3, HORIZONTAL);
        var v = normal("V", 1, 4, 2, VERTICAL);
        var board = Board.draft(6, 12, List.of(h, v), List.of());
        for (int col = 0; col < 3; col++) { assertEquals(h, board.occupantAt(0, col).orElseThrow()); }
        for (int row = 1; row < 3; row++) { assertEquals(v, board.occupantAt(row, 4).orElseThrow()); }
        assertTrue(board.occupantAt(0, 3).isEmpty());
        assertTrue(board.occupantAt(3, 4).isEmpty());
    }

    /** A length-one vehicle occupies exactly one cell. */
    @Test
    void positiveLengthOneIsSupported() {
        var board = Board.draft(1, 1, List.of(normal("X", 0, 0, 1, VERTICAL)), List.of());
        assertEquals("X", board.occupantAt(0, 0).orElseThrow().id());
    }

    /**
     * Rejects positive anchors or extents beyond each boundary, including overflow.
     * @param row zero-based anchor or expected resulting row for this case
     * @param column zero-based anchor or expected resulting column for this case
     * @param length vehicle cell count under validation
     * @param axis vehicle axis for this movement case
     */
    @ParameterizedTest
    @CsvSource({"6,0,1,HORIZONTAL", "0,12,1,VERTICAL", "5,11,2,HORIZONTAL",
            "5,11,2,VERTICAL", "0,1,2147483647,HORIZONTAL", "1,0,2147483647,VERTICAL"})
    void outOfBoundsPlacementRejected(int row, int column, int length, Orientation axis) {
        assertThrows(IllegalArgumentException.class, () -> empty().withVehicle(normal("X", row, column, length, axis)));
    }

    /** A vehicle ending exactly at the boundary is valid. */
    @Test
    void exactBoundaryFitIsAccepted() {
        var board = empty().withVehicle(normal("H", 5, 10, 2, HORIZONTAL))
                .withVehicle(normal("V", 3, 0, 3, VERTICAL));
        assertEquals("H", board.occupantAt(5, 11).orElseThrow().id());
        assertEquals("V", board.occupantAt(5, 0).orElseThrow().id());
    }

    /** Dimensions near the integer limit do not overflow placement validation. */
    @Test
    void largeValidExtentDoesNotOverflow() {
        var vehicle = normal("X", 0, 0, Integer.MAX_VALUE, HORIZONTAL);
        var board = Board.draft(1, Integer.MAX_VALUE, List.of(vehicle), List.of());
        assertEquals(vehicle, board.occupantAt(0, Integer.MAX_VALUE - 1).orElseThrow());
    }

    /**
     * Rejects collisions for parallel and crossing vehicles.
     * @param row zero-based anchor or expected resulting row for this case
     * @param column zero-based anchor or expected resulting column for this case
     * @param length vehicle cell count under validation
     * @param axis vehicle axis for this movement case
     */
    @ParameterizedTest
    @CsvSource({"0,1,2,HORIZONTAL", "0,1,3,VERTICAL", "0,0,1,VERTICAL"})
    void overlapsRejected(int row, int column, int length, Orientation axis) {
        var original = empty().withVehicle(normal("H", 0, 0, 3, HORIZONTAL));
        assertThrows(IllegalArgumentException.class, () -> original.withVehicle(normal("X", row, column, length, axis)));
        assertEquals(1, original.vehicles().size());
    }

    /** Adjacent cells are not treated as overlapping intervals. */
    @Test
    void adjacentPlacementsAreAccepted() {
        var board = empty().withVehicle(normal("H", 0, 0, 2, HORIZONTAL))
                .withVehicle(normal("V", 0, 2, 2, VERTICAL))
                .withVehicle(normal("W", 1, 0, 2, HORIZONTAL));
        assertEquals(3, board.vehicles().size());
    }

    /** Duplicate identifiers are rejected even at different positions. */
    @Test
    void identityMustBeUnique() {
        var x = normal("X", 0, 0, 2, HORIZONTAL);
        assertThrows(IllegalArgumentException.class, () -> Board.draft(6, 12,
                List.of(x, normal("X", 1, 0, 2, HORIZONTAL)), List.of()));
        assertThrows(IllegalArgumentException.class, () -> empty().withVehicle(x).withVehicle(x));
    }

    /** Case-sensitive identifiers remain distinct and render in stable order. */
    @Test
    void identifiersAreCaseSensitive() {
        var board = empty().withVehicle(normal("a", 0, 0, 1, HORIZONTAL))
                .withVehicle(normal("A", 1, 0, 1, HORIZONTAL));
        assertEquals(List.of("A", "a"), new ArrayList<>(board.vehicles().keySet()));
    }

    /** Caller collections are copied and exposed collections cannot be mutated. */
    @Test
    void collectionOwnershipCannotBypassValidation() {
        var sourceVehicles = new ArrayList<>(heroes());
        var sourceExits = new ArrayList<>(exits());
        var board = Board.playable(6, 12, sourceVehicles, sourceExits);
        sourceVehicles.clear();
        sourceExits.clear();
        assertEquals(2, board.vehicles().size());
        assertEquals(2, board.exits().size());
        assertThrows(UnsupportedOperationException.class, () -> board.vehicles().clear());
        assertThrows(UnsupportedOperationException.class, () -> board.exits().clear());
        assertThrows(UnsupportedOperationException.class, () -> board.vehicles().entrySet().iterator().next()
                .setValue(normal("X", 0, 0, 1, HORIZONTAL)));
    }

    /** Independent derived snapshots retain occupancy of their own placements. */
    @Test
    void snapshotSurvivesRepositionAndRemoval() {
        var old = empty().withVehicle(normal("X", 0, 0, 2, HORIZONTAL)).snapshot();
        var next = old.repositionVehicle("X", 2, 4);
        var removed = next.withoutVehicle("X");
        assertEquals(0, old.vehicle("X").row());
        assertEquals("X", old.occupantAt(0, 1).orElseThrow().id());
        assertTrue(old.occupantAt(2, 4).isEmpty());
        assertTrue(next.occupantAt(0, 0).isEmpty());
        assertEquals("X", next.occupantAt(2, 5).orElseThrow().id());
        assertTrue(removed.vehicles().isEmpty());
    }

    /** Failed replacement leaves both placements and occupancy intact. */
    @Test
    void rejectedReplacementLeavesOriginalUnchanged() {
        var board = empty().withVehicle(normal("X", 0, 0, 2, HORIZONTAL))
                .withVehicle(normal("Y", 2, 0, 3, VERTICAL));
        var text = board.render();
        assertThrows(IllegalArgumentException.class, () -> board.repositionVehicle("X", 2, 0));
        assertThrows(IllegalArgumentException.class, () -> board.repositionVehicle("X", 5, 11));
        assertEquals(text, board.render());
        assertEquals("X", board.occupantAt(0, 1).orElseThrow().id());
    }

    /** Editor orientation changes produce a replacement rather than mutating a vehicle. */
    @Test
    void orientationChangesOnlyThroughValidatedReplacement() {
        var original = normal("X", 0, 0, 3, HORIZONTAL);
        var board = empty().withVehicle(original);
        var replacement = VehicleFactory.replacement(original, 0, 0, 3, VERTICAL, NORMAL);
        var next = board.replaceVehicle(replacement);
        assertEquals(HORIZONTAL, original.orientation());
        assertEquals(HORIZONTAL, board.vehicle("X").orientation());
        assertEquals(VERTICAL, next.vehicle("X").orientation());
        assertEquals(original.id(), replacement.id());
        assertTrue(next.occupantAt(0, 1).isEmpty());
        assertEquals(replacement, next.occupantAt(2, 0).orElseThrow());
    }

    /** Unknown identifiers cannot silently add, remove or reposition vehicles. */
    @Test
    void updatesRequireExistingIdentity() {
        assertThrows(IllegalArgumentException.class, () -> empty().replaceVehicle(normal("X", 0, 0, 1, HORIZONTAL)));
        assertThrows(IllegalArgumentException.class, () -> empty().withoutVehicle("X"));
        assertThrows(IllegalArgumentException.class, () -> empty().repositionVehicle("X", 0, 0));
    }

    /** Incomplete drafts are allowed but must pass validation before promotion. */
    @Test
    void draftAndPlayableHaveDifferentCompletenessRules() {
        var draft = empty();
        assertFalse(draft.isPlayable());
        assertThrows(IllegalArgumentException.class, draft::asPlayable);
        assertThrows(IllegalArgumentException.class, () -> Board.playable(6, 12, heroes(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> Board.playable(6, 12, List.of(heroes().get(0)), exits()));
        var completeDraft = Board.draft(6, 12, heroes(), exits());
        assertFalse(completeDraft.isPlayable());
        assertTrue(completeDraft.asPlayable().isPlayable());
        assertFalse(completeDraft.asPlayable().asDraft().isPlayable());
    }

    /**
     * Duplicate hero assignments are invalid even in editor drafts.
     * @param role hero role under uniqueness validation
     */
    @ParameterizedTest
    @EnumSource(value = VehicleType.class, names = {"HERO_A", "HERO_B"})
    void duplicateHeroRolesRejected(VehicleType role) {
        assertThrows(IllegalArgumentException.class, () -> Board.draft(6, 12,
                List.of(VehicleFactory.create("X", 0, 0, 2, HORIZONTAL, role),
                        VehicleFactory.create("Y", 1, 0, 2, HORIZONTAL, role)), List.of()));
    }

    /** Playable mode cannot be silently degraded by a vehicle or exit update. */
    @Test
    void playableUpdatesRetainRequiredHeroesAndExits() {
        var board = Board.playable(6, 12, heroes(), exits());
        assertThrows(IllegalArgumentException.class, () -> board.withoutVehicle("A"));
        assertThrows(IllegalArgumentException.class, () -> board.withoutExit(PlayerType.B));
        assertThrows(IllegalArgumentException.class, () -> board.replaceVehicle(
                VehicleFactory.replacement(board.vehicle("A"), 1, 1, 2, HORIZONTAL, NORMAL)));
        assertEquals(2, board.exits().size());
        assertTrue(board.asDraft().withoutVehicle("A").withoutExit(PlayerType.A).vehicle("B") != null);
    }

    /**
     * All boundary sides accept an appropriately oriented hero in its fixed lane.
     * @param side assigned boundary side
     */
    @ParameterizedTest
    @EnumSource(Exit.Side.class)
    void allExitSidesSupported(Exit.Side side) {
        var axis = side.orientation();
        var a = VehicleFactory.create("A", 0, 0, 2, axis, HERO_A);
        var b = VehicleFactory.create("B", 2, 2, 2, axis, HERO_B);
        var board = Board.playable(6, 12, List.of(a, b),
                List.of(new Exit(PlayerType.A, side, 0), new Exit(PlayerType.B, side, 2)));
        assertTrue(board.isPlayable());
    }

    /**
     * Range checks use rows on horizontal exits and columns on vertical exits.
     * @param side assigned boundary side
     * @param index zero-based exit lane or controlled random selection index
     */
    @ParameterizedTest
    @CsvSource({"LEFT,6", "RIGHT,6", "TOP,12", "BOTTOM,12"})
    void exitBoundaryIndexRejected(Exit.Side side, int index) {
        assertThrows(IllegalArgumentException.class, () -> empty().withExit(new Exit(PlayerType.A, side, index)));
    }

    /** An exit may precede its hero in a draft, but adding that hero checks compatibility. */
    @Test
    void draftChecksExitCompatibilityWhenHeroIsAdded() {
        var draft = empty().withExit(new Exit(PlayerType.A, Exit.Side.RIGHT, 1));
        assertThrows(IllegalArgumentException.class, () -> draft.withVehicle(
                VehicleFactory.create("A", 0, 0, 2, VERTICAL, HERO_A)));
        assertThrows(IllegalArgumentException.class, () -> draft.withVehicle(
                VehicleFactory.create("A", 2, 0, 2, HORIZONTAL, HERO_A)));
        assertEquals(1, draft.withVehicle(heroes().get(0)).vehicles().size());
    }

    /** Exit updates and hero replacements must preserve lane and orientation compatibility. */
    @Test
    void compatibilityCheckedOnEveryUpdate() {
        var board = Board.playable(6, 12, heroes(), exits());
        assertThrows(IllegalArgumentException.class, () -> board.withExit(new Exit(PlayerType.A, Exit.Side.TOP, 1)));
        assertThrows(IllegalArgumentException.class, () -> board.repositionVehicle("A", 2, 1));
        assertThrows(IllegalArgumentException.class, () -> board.replaceVehicle(
                VehicleFactory.replacement(board.vehicle("A"), 1, 1, 2, VERTICAL, HERO_A)));
        assertTrue(board.repositionVehicle("A", 1, 3).isPlayable());
    }

    /** Duplicate assignments and shared physical openings are rejected. */
    @Test
    void exitAssignmentsMustBeUnique() {
        assertThrows(IllegalArgumentException.class, () -> Board.draft(6, 12, List.of(),
                List.of(new Exit(PlayerType.A, Exit.Side.LEFT, 1), new Exit(PlayerType.A, Exit.Side.RIGHT, 1))));
        assertThrows(IllegalArgumentException.class, () -> Board.draft(6, 12, List.of(),
                List.of(new Exit(PlayerType.A, Exit.Side.LEFT, 1), new Exit(PlayerType.B, Exit.Side.LEFT, 1))));
    }

    /**
     * Occupancy queries require an in-board coordinate.
     * @param row zero-based anchor or expected resulting row for this case
     * @param column zero-based anchor or expected resulting column for this case
     */
    @ParameterizedTest
    @CsvSource({"-1,0", "0,-1", "6,0", "0,12"})
    void cellQueriesRejectOutOfBounds(int row, int column) {
        assertThrows(IllegalArgumentException.class, () -> empty().occupantAt(row, column));
    }

    /** Equal layouts render identically regardless of caller insertion order. */
    @Test
    void renderingAndEqualityAreDeterministic() {
        var x = normal("XX", 0, 0, 2, HORIZONTAL);
        var y = normal("Y", 1, 2, 1, VERTICAL);
        var first = Board.draft(2, 3, List.of(y, x), List.of(new Exit(PlayerType.B, Exit.Side.BOTTOM, 2)));
        var second = Board.draft(2, 3, List.of(x, y), List.of(new Exit(PlayerType.B, Exit.Side.BOTTOM, 2)));
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertEquals("Board 2x3 DRAFT\n    0  1  2\n 0 XX XX  .\n 1  .  .  Y\nExit B: BOTTOM 2\n", first.render());
        assertEquals(first.render(), second.render());
        assertEquals(first.render(), first.toString());
        assertNotEquals(first, first.withoutVehicle("Y"));
    }

    /** Missing collections or null members are rejected during construction. */
    @Test
    void nullInputsCannotEnterBoard() {
        assertThrows(NullPointerException.class, () -> Board.draft(6, 12, null, List.of()));
        assertThrows(NullPointerException.class, () -> Board.draft(6, 12, List.of(), null));
        var vehicles = new ArrayList<Vehicle>(); vehicles.add(null);
        var openings = new ArrayList<Exit>(); openings.add(null);
        assertThrows(NullPointerException.class, () -> Board.draft(6, 12, vehicles, List.of()));
        assertThrows(NullPointerException.class, () -> Board.draft(6, 12, List.of(), openings));
    }
}
