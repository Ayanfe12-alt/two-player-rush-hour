package com.rushhour.database;

import static org.junit.jupiter.api.Assertions.*;
import com.rushhour.editor.BoardEditor;
import com.rushhour.io.DefaultBoard;
import com.rushhour.model.*;
import java.nio.file.Path;
import java.sql.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Real JDBC round trips, process-independent reopening and transaction failure checks. */
class SQLiteBoardRepositoryTest {
    @TempDir Path directory;

    /**
     * Returns a local temporary database file.
     * @return path to a fresh temporary SQLite database
     */
    private Path database() { return directory.resolve("boards.db"); }

    /**
     * Complete mode, exits and every vehicle property survive a newly opened repository.
     * @throws Exception if temporary database setup or independent SQL verification fails
     */
    @Test
    void savedBoardLoadsThroughNewRepositoryInstance() throws Exception {
        var board = DefaultBoard.create().asDraft().withoutExit(PlayerType.A)
                .replaceVehicle(new Vehicle("A", 1, 1, 3, Orientation.VERTICAL, VehicleType.HERO_A))
                .withExit(new Exit(PlayerType.A, Exit.Side.TOP, 1)).asPlayable();
        var first = new SQLiteBoardRepository(database());
        long id = first.save("A 'quoted' board; DROP TABLE boards; --", board);
        var reopened = new SQLiteBoardRepository(database());
        var loaded = reopened.load(id).orElseThrow();
        assertEquals(board, loaded);
        assertEquals(board.render(), loaded.render());
        assertEquals(board.exits(), loaded.exits());
        assertEquals("A 'quoted' board; DROP TABLE boards; --", reopened.list().get(0).name());
    }

    /**
     * Saving the same name inserts independent records instead of silently overwriting.
     * @throws Exception if temporary database setup or independent SQL verification fails
     */
    @Test
    void saveAlwaysCreatesNewRecord() throws Exception {
        var repo = new SQLiteBoardRepository(database());
        var original = DefaultBoard.create();
        long first = repo.save("same", original);
        var changed = original.repositionVehicle("C", 2, 4);
        long second = repo.save("same", changed);
        assertNotEquals(first, second);
        assertEquals(2, repo.list().size());
        assertEquals(original, repo.load(first).orElseThrow());
        assertEquals(changed, repo.load(second).orElseThrow());
        assertTrue(repo.load(999).isEmpty());
    }

    /**
     * Incomplete editor drafts round-trip without pretending to be playable.
     * @throws Exception if temporary database setup or independent SQL verification fails
     */
    @Test
    void incompleteDraftRoundTripsAndEditorSavePreservesSnapshot() throws Exception {
        var editor = new BoardEditor(Board.draft(3, 7, List.of(), List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 1))));
        var before = editor.snapshot();
        var repo = new SQLiteBoardRepository(database());
        long id = editor.save(repo, "unfinished");
        assertSame(before, editor.snapshot());
        assertEquals(before, repo.load(id).orElseThrow());
        assertFalse(repo.list().get(0).playable());
        assertThrows(IllegalArgumentException.class, editor::playableBoard);
    }

    /**
     * A failure after board/vehicle inserts rolls back every row, preserving earlier saves.
     * @throws Exception if temporary database setup or independent SQL verification fails
     */
    @Test
    void failedSaveRollsBackEntireTransaction() throws Exception {
        var repo = new SQLiteBoardRepository(database());
        long existing = repo.save("existing", DefaultBoard.create());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database()); var sql = connection.createStatement()) {
            sql.execute("CREATE TRIGGER reject_exit BEFORE INSERT ON exits BEGIN SELECT RAISE(ABORT,'test failure'); END");
        }
        assertThrows(SQLException.class, () -> repo.save("failed", DefaultBoard.create()));
        assertEquals(1, repo.list().size());
        assertEquals(DefaultBoard.create(), repo.load(existing).orElseThrow());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database()); var sql = connection.createStatement();
             var result = sql.executeQuery("SELECT COUNT(*) FROM vehicles")) {
            assertTrue(result.next()); assertEquals(5, result.getInt(1));
        }
    }

    /**
     * Every save connection enables foreign keys, and schema relationships cascade correctly.
     * @throws Exception if temporary database setup or independent SQL verification fails
     */
    @Test
    void foreignKeysEnabledAndChildRowsCascade() throws Exception {
        var repo = new SQLiteBoardRepository(database());
        repo.list();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database()); var sql = connection.createStatement()) {
            sql.execute("CREATE TRIGGER require_fk BEFORE INSERT ON vehicles WHEN (SELECT foreign_keys FROM pragma_foreign_keys)=0 "
                    + "BEGIN SELECT RAISE(ABORT,'foreign keys disabled'); END");
        }
        long id = repo.save("with FK", DefaultBoard.create());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database()); var sql = connection.createStatement()) {
            sql.execute("PRAGMA foreign_keys=ON");
            assertThrows(SQLException.class, () -> sql.execute("INSERT INTO exits VALUES(999,'A','LEFT',0)"));
            try (var delete = connection.prepareStatement("DELETE FROM boards WHERE id=?")) {
                delete.setLong(1, id); delete.executeUpdate();
            }
            try (var count = sql.executeQuery("SELECT (SELECT COUNT(*) FROM vehicles)+(SELECT COUNT(*) FROM exits)")) {
                assertTrue(count.next()); assertEquals(0, count.getInt(1));
            }
        }
    }

    /**
     * Corrupt stored placement cannot bypass board validation during loading.
     * @throws Exception if temporary database setup or independent SQL verification fails
     */
    @Test
    void invalidStoredLayoutIsRejected() throws Exception {
        var repo = new SQLiteBoardRepository(database());
        long id = repo.save("corrupt later", DefaultBoard.create());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database());
             var update = connection.prepareStatement("UPDATE vehicles SET row=99 WHERE board_id=? AND vehicle_name='A'")) {
            update.setLong(1, id); update.executeUpdate();
        }
        assertThrows(SQLException.class, () -> repo.load(id));
    }

    /** Blank names and unavailable database parents cannot produce successful saves. */
    @Test
    void invalidSaveFailsWithoutChangingDraft() {
        var editor = new BoardEditor(DefaultBoard.create());
        var before = editor.snapshot();
        var repo = new SQLiteBoardRepository(directory.resolve("absent/boards.db"));
        assertThrows(SQLException.class, () -> editor.save(repo, "failed"));
        assertSame(before, editor.snapshot());
        assertThrows(IllegalArgumentException.class, () -> repo.save(" ", DefaultBoard.create()));
    }
}
