package com.rushhour.io;

import static org.junit.jupiter.api.Assertions.*;
import com.rushhour.model.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** TXT grammar, legacy derivation, validation and fallback checks. */
class BoardLoaderTest {
    @TempDir Path directory;
    private final BoardLoader loader = new BoardLoader();
    private static final String VEHICLES = "6 12\nA 1 1 2 H HERO_A\nB 4 5 2 H HERO_B\nC 2 3 3 V NORMAL\n";

    /**
     * Creates a UTF-8 fixture.
     * @param contents UTF-8 level fixture text
     * @return path to the written temporary level
     * @throws IOException if a temporary UTF-8 level cannot be written or read
     */
    private Path file(String contents) throws IOException {
        return Files.writeString(directory.resolve("level.txt"), contents);
    }

    /**
     * The delivered default file and hardcoded fallback are identical playable layouts.
     * @throws Exception if a temporary UTF-8 level cannot be written or read
     */
    @Test
    void shippedDefaultMatchesHardcodedBoard() throws Exception {
        assertEquals(DefaultBoard.create(), loader.load(Path.of("levels/default.txt")));
    }

    /**
     * Supports exact handover vehicle lines and explicit exits, blank lines and comments.
     * @throws Exception if a temporary UTF-8 level cannot be written or read
     */
    @Test
    void explicitTxtRecordsPreserveProperties() throws Exception {
        var board = loader.load(file("# fixture\n\n" + VEHICLES + "EXIT A LEFT 1 # assigned\nEXIT B RIGHT 4\n"));
        assertTrue(board.isPlayable());
        assertEquals(3, board.vehicle("C").length());
        assertEquals(Orientation.VERTICAL, board.vehicle("C").orientation());
        assertEquals(new Exit(PlayerType.A, Exit.Side.LEFT, 1), board.exits().get(PlayerType.A));
        assertEquals(new Exit(PlayerType.B, Exit.Side.RIGHT, 4), board.exits().get(PlayerType.B));
    }

    /**
     * A UTF-8 byte-order mark on the first physical line is not part of a record.
     * @throws IOException if the temporary level cannot be written or read
     */
    @Test
    void utf8ByteOrderMarkBeforeCommentIsAccepted() throws IOException {
        var board = loader.load(file("\uFEFF# exported level\n" + VEHICLES));
        assertEquals(Board.playable(6, 12, java.util.List.of(
                new Vehicle("A", 1, 1, 2, Orientation.HORIZONTAL, VehicleType.HERO_A),
                new Vehicle("B", 4, 5, 2, Orientation.HORIZONTAL, VehicleType.HERO_B),
                new Vehicle("C", 2, 3, 3, Orientation.VERTICAL, VehicleType.NORMAL)),
                java.util.List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 1),
                        new Exit(PlayerType.B, Exit.Side.LEFT, 4))), board);
    }

    /**
     * A legacy file with no exits derives horizontal defaults from hero rows.
     * @throws Exception if a temporary UTF-8 level cannot be written or read
     */
    @Test
    void legacyHorizontalExitsAreDerived() throws Exception {
        var board = loader.load(file(VEHICLES));
        assertEquals(new Exit(PlayerType.A, Exit.Side.RIGHT, 1), board.exits().get(PlayerType.A));
        assertEquals(new Exit(PlayerType.B, Exit.Side.LEFT, 4), board.exits().get(PlayerType.B));
    }

    /**
     * Vertical legacy heroes derive A BOTTOM and B TOP using their columns.
     * @throws Exception if a temporary UTF-8 level cannot be written or read
     */
    @Test
    void legacyVerticalExitsAreDerived() throws Exception {
        var board = loader.load(file("6 6\nA 1 1 2 V HERO_A\nB 3 4 2 V HERO_B\n"));
        assertEquals(new Exit(PlayerType.A, Exit.Side.BOTTOM, 1), board.exits().get(PlayerType.A));
        assertEquals(new Exit(PlayerType.B, Exit.Side.TOP, 4), board.exits().get(PlayerType.B));
    }

    /**
     * Rejects malformed dimensions/records, bad roles/axes, overlap, bounds and missing heroes/exits.
     * @param contents UTF-8 level fixture text
     * @throws Exception if a temporary UTF-8 level cannot be written or read
     */
    @ParameterizedTest
    @ValueSource(strings = {"", "0 6\n", "6\n", "6 12\nX 0 0 2 Q NORMAL\n",
            "6 12\nX 0 0 2 H ALIEN\n", "6 12\nX 0 0\n", "6 12\nA 1 1 0 H HERO_A\n",
            "6 12\nA 1 1 2 H HERO_A\nB 1 2 2 H HERO_B\n", "6 12\nA 1 11 2 H HERO_A\nB 4 5 2 H HERO_B\n",
            "6 12\nA 1 1 2 H HERO_A\nB 4 5 2 H HERO_B\nEXIT A RIGHT 1\n",
            "6 12\nA 1 1 2 H HERO_A\nB 4 5 2 H HERO_B\nEXIT A TOP 1\nEXIT B LEFT 4\n",
            "6 12\nA 1 1 2 H HERO_A\nB 4 5 2 H HERO_B\nEXIT A RIGHT 99\nEXIT B LEFT 4\n"})
    void invalidLevelsAreRejectedAndFallbackExplained(String contents) throws Exception {
        var path = file(contents);
        assertThrows(IOException.class, () -> loader.load(path));
        var messages = new ArrayList<String>();
        assertEquals(DefaultBoard.create(), loader.loadOrDefault(path, messages::add));
        assertEquals(1, messages.size());
        assertTrue(messages.get(0).contains("Using the hardcoded default board"));
    }

    /** Missing files explain the requested path and return a validated fallback. */
    @Test
    void missingFileLoadsDefaultWithMessage() {
        var messages = new ArrayList<String>();
        assertEquals(DefaultBoard.create(), loader.loadOrDefault(directory.resolve("missing.txt"), messages::add));
        assertTrue(messages.get(0).contains("missing.txt"));
    }
}
