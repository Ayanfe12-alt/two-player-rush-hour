package com.rushhour.ui;

import static org.junit.jupiter.api.Assertions.*;
import com.rushhour.database.SQLiteBoardRepository;
import com.rushhour.game.GameEngine;
import com.rushhour.io.DefaultBoard;
import com.rushhour.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Random;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Real menu/editor/repository integration with temporary databases. */
class PersistenceConsoleTest {
    @TempDir Path directory;

    /**
     * Runs a new console instance with a newly opened repository at the given file.
     * @param script newline-separated console input
     * @param database temporary SQLite database path
     * @return captured output from the scripted console session
     */
    private String run(String script, Path database) {
        var output = new ByteArrayOutputStream();
        var logger = Logger.getAnonymousLogger(); logger.setUseParentHandlers(false);
        new CommandInterface(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), output,
                DefaultBoard.create(), new GameEngine(), new Random(1), logger,
                new SQLiteBoardRepository(database)).run();
        return output.toString(StandardCharsets.UTF_8);
    }

    /**
     * Edits with rollback, saves, reopens the console, selects a board and wins using its new hero.
     * @throws Exception if independent verification of the saved temporary database fails
     */
    @Test
    void editSaveReopenSelectAndPlayLoadedLayout() throws Exception {
        Path database = directory.resolve("menu.db");
        String edit = run("2\nPOSITION C 1 1\nORIENTATION C H\nPOSITION C 3 4\nLENGTH C 3\n"
                + "CLEAR_EXIT A\nHERO A C\nEXIT A RIGHT 3\nSAVE\ncustom\nDONE\n5\n", database);
        assertTrue(edit.contains("Edit rejected:"));
        assertTrue(edit.contains("Saved new draft record #1"));
        var saved = new SQLiteBoardRepository(database).load(1).orElseThrow();
        assertEquals(VehicleType.NORMAL, saved.vehicle("A").type());
        assertEquals(VehicleType.HERO_A, saved.vehicle("C").type());
        assertEquals(Orientation.HORIZONTAL, saved.vehicle("C").orientation());
        assertEquals(3, saved.vehicle("C").length());
        assertEquals(3, saved.vehicle("C").row());
        assertEquals(4, saved.vehicle("C").column());
        assertEquals(new Exit(PlayerType.A, Exit.Side.RIGHT, 3), saved.exits().get(PlayerType.A));
        String reopened = run("3\n1\n1\n1\nC RIGHT 8\n5\n", database);
        assertTrue(reopened.contains("#1 custom 6x12 DRAFT"));
        assertTrue(reopened.contains("Loaded saved board #1"));
        assertTrue(reopened.contains("Winner: Human (A)"));
        assertFalse(reopened.contains("pending"));
    }

    /**
     * Draft completeness is checked before starting, while incomplete drafts can be saved.
     * @throws Exception if independent verification of the saved temporary database fails
     */
    @Test
    void incompleteDraftIsSavedButCannotStart() throws Exception {
        Path database = directory.resolve("draft.db");
        String output = run("2\nREMOVE B\nDONE\n1\n4\nunfinished\n5\n", database);
        assertTrue(output.contains("Cannot start game:"));
        assertFalse(output.contains("Turn: Human"));
        var loaded = new SQLiteBoardRepository(database).load(1).orElseThrow();
        assertFalse(loaded.vehicles().containsKey("B"));
        assertFalse(loaded.isPlayable());
    }

    /** Database errors are reported honestly and do not replace the current valid board. */
    @Test
    void databaseFailuresNeverReportSuccessfulSaveOrLoad() {
        String output = run("4\nfailed\n3\n1\n1\nA RIGHT 11\n5\n", directory.resolve("absent/menu.db"));
        assertTrue(output.contains("Save failed:"));
        assertTrue(output.contains("Load failed:"));
        assertFalse(output.contains("Saved new"));
        assertFalse(output.contains("Loaded saved"));
        assertTrue(output.contains("Winner: Human (A)"));
    }

    /** Malformed selection and unknown IDs recover to the menu without changing the board. */
    @Test
    void selectionFailuresAndEmptyDatabaseAreRecoverable() {
        Path database = directory.resolve("selection.db");
        String output = run("3\n1\n4\nfirst\n3\n1\nabc\n3\n1\n999\n1\nA RIGHT 11\n5\n", database);
        assertTrue(output.contains("No saved boards"));
        assertTrue(output.contains("Load failed:"));
        assertTrue(output.contains("Board ID not found"));
        assertTrue(output.contains("Winner: Human (A)"));
    }

    /** Missing TXT input explains fallback and yields a playable default. */
    @Test
    void menuLoadsTxtWithHelpfulFallback() {
        String output = run("3\n2\n" + directory.resolve("missing.txt") + "\n1\nA RIGHT 11\n5\n", directory.resolve("unused.db"));
        assertTrue(output.contains("Using the hardcoded default board"));
        assertTrue(output.contains("Winner: Human (A)"));
    }

    /**
     * All editor syntax is usable to create a complete custom board from an empty draft.
     * @throws Exception if independent verification of the saved temporary database fails
     */
    @Test
    void newBoardAddHeroExitAndSaveCommandsAreWired() throws Exception {
        Path database = directory.resolve("new.db");
        String output = run("2\nNEW 2 5\nADD X 0 0 2 H NORMAL\nADD Y 1 3 2 H NORMAL\n"
                + "HERO A X\nHERO B Y\nEXIT A RIGHT 0\nEXIT B LEFT 1\nORIENTATION missing V\n"
                + "LENGTH X\nSHOW\nDONE\n4\nnew board\n1\nX RIGHT 5\n5\n", database);
        assertTrue(output.contains("Edit rejected:"));
        assertTrue(output.contains("Saved new draft record #1"));
        assertTrue(output.contains("Winner: Human (A)"));
        var saved = new SQLiteBoardRepository(database).load(1).orElseThrow();
        assertEquals(2, saved.rows()); assertEquals(5, saved.columns());
        assertTrue(saved.asPlayable().isPlayable());
    }
}
