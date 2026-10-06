package com.rushhour.ui;

import static org.junit.jupiter.api.Assertions.*;
import com.rushhour.game.GameEngine;
import com.rushhour.io.DefaultBoard;
import com.rushhour.model.*;
import com.rushhour.factory.VehicleFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.logging.*;
import org.junit.jupiter.api.Test;

/** Scripted console recovery, menu, gameplay, termination and logging tests. */
class CommandInterfaceTest {
    private final List<String> events = new ArrayList<>();

    /**
     * Runs UTF-8 scripted input with deterministic machine randomness.
     * @param script newline-separated console input
     * @return captured UTF-8 console output
     */
    private String console(String script) {
        return console(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), DefaultBoard.create());
    }

    /**
     * Captures output and injected logs using a supplied starting layout.
     * @param input injected input stream or human move callback
     * @param board validated starting layout
     * @return captured UTF-8 console output
     */
    private String console(InputStream input, Board board) {
        var output = new ByteArrayOutputStream();
        var logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            /**
             * Captures the game event for assertions.
             * @param record log event to capture
             */
            @Override public void publish(LogRecord record) { events.add(record.getMessage()); }
            /**
             * Requires no flushing because captured events are kept in memory.
             */
            @Override public void flush() { }
            /**
             * Releases no resources because this handler owns none.
             */
            @Override public void close() { }
        });
        new CommandInterface(input, output, board, new GameEngine(), new Random(42), logger).run();
        return output.toString(StandardCharsets.UTF_8);
    }

    /** Malformed menu input is rejected before returning to Exit. */
    @Test
    void menuRecoversBeforeExit() {
        String output = console("oops\n9\n\n5\n");
        assertTrue(output.contains("Invalid menu choice"));
        assertTrue(output.contains("Goodbye."));
        assertFalse(events.contains("Game started"));
    }

    /** Malformed values and invalid slides retry without handing the turn to B. */
    @Test
    void malformedAndIllegalInputRetriesUntilImmediateHumanWin() {
        String output = console("1\n\nA SIDEWAYS 1\nA RIGHT abc\nA RIGHT 99999999999\nA RIGHT 0\nA RIGHT -1\nmissing RIGHT 1\nA UP 1\nA right 11\n5\n");
        assertTrue(output.contains("Use exactly three values"));
        assertTrue(output.contains("Direction must be"));
        assertTrue(output.contains("Distance must be"));
        assertTrue(output.contains("Move distance must be positive"));
        assertTrue(output.contains("Invalid move:"));
        assertTrue(output.contains("Winner: Human (A)"));
        assertFalse(output.contains("Turn: Machine (B)"));
        assertFalse(output.contains("Machine selected:"));
        assertTrue(output.contains("rows 0–5, columns 0–11"));
        assertTrue(output.contains("Exit A: RIGHT 1"));
        assertTrue(output.contains("Exit B: LEFT 4"));
        assertTrue(output.contains("A: HERO_A HORIZONTAL length 2"));
        assertTrue(events.stream().anyMatch(e -> e.startsWith("Invalid attempt by A")));
        assertTrue(events.contains("Winner: A"));
        assertEquals("Game ended", events.get(events.size() - 1));
    }

    /** A nonwinning valid move invokes and displays the machine before another human prompt. */
    @Test
    void machineSelectionIsDisplayedAndMenuCancellationWorks() {
        String output = console("1\nA RIGHT 1\nMENU\n5\n");
        assertTrue(output.indexOf("Human moved:") < output.indexOf("Turn: Machine (B)"));
        assertTrue(output.contains("Machine selected:"));
        assertTrue(events.stream().anyMatch(e -> e.startsWith("Machine move:")));
        assertTrue(output.contains("Returning to menu."));
        assertTrue(output.endsWith("Goodbye.\n") || output.endsWith("Goodbye.\r\n"));
    }

    /** Two starts reset the initial board and always return to Player A. */
    @Test
    void newGameAfterVictoryStartsFromOriginalLayout() {
        String output = console("1\nA RIGHT 11\n1\nA RIGHT 11\n5\n");
        assertEquals(2, events.stream().filter(e -> e.equals("Game started")).count());
        assertEquals(2, events.stream().filter(e -> e.equals("Winner: A")).count());
        assertFalse(output.contains("Invalid move"));
    }

    /** EOF is graceful both at the menu and after malformed gameplay input. */
    @Test
    void eofTerminatesWithoutLoopingOrInventingWinner() {
        assertTrue(console("").contains("Input ended. Goodbye."));
        String output = console("1\nA RIGHT nope\n");
        assertTrue(output.contains("Game stopped without a winner."));
        assertTrue(output.contains("Input ended. Goodbye."));
        assertFalse(output.contains("Returning to menu."));
        assertTrue(events.contains("Game ended"));
    }

    /** Final input lines need no trailing newline. */
    @Test
    void acceptsFinalLineWithoutNewline() {
        assertTrue(console("1\nA RIGHT 11\n5").contains("Winner: Human (A)"));
    }

    /** Read errors are explained and terminate the input loop. */
    @Test
    void inputReadFailureIsHandled() {
        String output = console(new InputStream() {
            /**
             * Simulates an input failure to verify graceful console recovery.
             * @return no byte; the simulated read always throws an input exception
             * @throws IOException if fixture setup, input/output or database access cannot complete
             */
            @Override public int read() throws IOException { throw new IOException("test read failure"); }
        }, DefaultBoard.create());
        assertTrue(output.contains("Unable to read input"));
        assertTrue(output.contains("Input ended. Goodbye."));
        assertTrue(events.stream().anyMatch(e -> e.startsWith("Input read failed:")));
    }

    /** A blocked layout reports both passes and draw, then consumes the next menu choice. */
    @Test
    void blockedConsoleDrawDoesNotConsumeHumanMoveInput() {
        var blocked = Board.playable(2, 3, List.of(
                VehicleFactory.create("A", 0, 0, 2, Orientation.HORIZONTAL, VehicleType.HERO_A),
                VehicleFactory.create("B", 1, 0, 2, Orientation.HORIZONTAL, VehicleType.HERO_B),
                VehicleFactory.create("X", 0, 2, 2, Orientation.VERTICAL, VehicleType.NORMAL)),
                List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 0), new Exit(PlayerType.B, Exit.Side.RIGHT, 1)));
        String output = console(new ByteArrayInputStream("1\n5\n".getBytes(StandardCharsets.UTF_8)), blocked);
        assertTrue(output.contains("Human (A) has no legal moves and passes."));
        assertTrue(output.contains("Machine (B) has no legal moves and passes."));
        assertTrue(output.contains("Draw: neither player has a legal move."));
        assertFalse(output.contains("Move: <vehicle>"));
        assertTrue(output.contains("Goodbye."));
    }
}
