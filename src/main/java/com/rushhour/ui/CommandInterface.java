package com.rushhour.ui;

import com.rushhour.game.*;
import com.rushhour.model.*;
import com.rushhour.strategy.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/** Console presentation and parsing with injected streams, layout and randomness. */
public final class CommandInterface implements Game.Observer {
    private final BufferedReader input;
    private final PrintWriter output;
    private final Board board;
    private final GameEngine engine;
    private final RandomGenerator random;
    private final Logger logger;
    private boolean inputEnded;

    /**
     * Wires a console without taking ownership of the supplied streams.
     * @param input UTF-8 input
     * @param output UTF-8 output
     * @param board playable menu starting layout
     * @param engine rules engine
     * @param random machine random source
     * @param logger event logger
     */
    public CommandInterface(InputStream input, OutputStream output, Board board,
                            GameEngine engine, RandomGenerator random, Logger logger) {
        this.input = new BufferedReader(new InputStreamReader(Objects.requireNonNull(input, "input"), StandardCharsets.UTF_8));
        this.output = new PrintWriter(new OutputStreamWriter(Objects.requireNonNull(output, "output"), StandardCharsets.UTF_8), true);
        this.board = Objects.requireNonNull(board, "board");
        GameState.start(board); // Reject incomplete menu layouts during wiring.
        this.engine = Objects.requireNonNull(engine, "engine");
        this.random = Objects.requireNonNull(random, "random");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Runs the menu until Exit, EOF or an input read error, leaving streams open. */
    public void run() {
        output.println("Two-Player Rush Hour — Human A versus Machine B");
        while (!inputEnded) {
            output.println("\n1. Start Game\n2. Edit Board\n3. Load Board\n4. Save Board\n5. Exit");
            String choice = readLine("Choose 1–5: ");
            if (choice == null) { break; }
            switch (choice.strip()) {
                case "1" -> startGame();
                case "2" -> output.println("Edit Board is pending implementation. No changes were made.");
                case "3" -> output.println("Load Board is pending implementation. No board was loaded.");
                case "4" -> output.println("Save Board is pending implementation. No board was saved.");
                case "5" -> { output.println("Goodbye."); return; }
                default -> output.println("Invalid menu choice. Enter a number from 1 to 5.");
            }
        }
        output.println("Input ended. Goodbye.");
    }

    /** Starts a fresh session with the unchanged menu layout and Player A first. */
    private void startGame() {
        output.println("Coordinates are zero-based: rows 0–" + (board.rows() - 1)
                + ", columns 0–" + (board.columns() - 1) + ". Exit LEFT/RIGHT index is a row; TOP/BOTTOM is a column.");
        output.println("Either player may move any vehicle. Victory belongs to the hero that fully exits.");
        var human = new HumanPlayer(new HumanStrategy(this::readHumanMove));
        var machine = new MachinePlayer(new RandomMachineStrategy(engine, random));
        new Game(engine, human, machine, this, logger).play(GameState.start(board));
    }

    /**
     * Parses whole lines, retrying malformed input without advancing the game.
     * @param state current board
     * @return move request, or empty for MENU/EOF/read failure
     */
    public Optional<Move> readHumanMove(GameState state) {
        Objects.requireNonNull(state, "state");
        while (!inputEnded) {
            String line = readLine("Move: <vehicle> <UP|DOWN|LEFT|RIGHT> <positive distance>, or MENU: ");
            if (line == null || line.strip().equalsIgnoreCase("MENU")) { return Optional.empty(); }
            String[] tokens = line.strip().split("\\s+");
            if (tokens.length != 3) {
                invalidInput("Use exactly three values, for example A RIGHT 2, or MENU.");
                continue;
            }
            final Direction direction;
            try { direction = Direction.valueOf(tokens[1].toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException unknown) {
                invalidInput("Direction must be UP, DOWN, LEFT or RIGHT.");
                continue;
            }
            final int distance;
            try { distance = Integer.parseInt(tokens[2]); }
            catch (NumberFormatException malformed) {
                invalidInput("Distance must be a positive whole number within the integer range.");
                continue;
            }
            try { return Optional.of(new Move(tokens[0], direction, distance)); }
            catch (IllegalArgumentException invalid) { invalidInput(invalid.getMessage()); }
        }
        return Optional.empty();
    }

    /**
     * Reads one complete line and treats EOF/read failure as termination.
     * @param prompt visible prompt
     * @return line, or null if input ended
     */
    private String readLine(String prompt) {
        output.print(prompt);
        output.flush();
        try {
            String line = input.readLine();
            if (line == null) { inputEnded = true; }
            return line;
        } catch (IOException failure) {
            inputEnded = true;
            output.println("Unable to read input. Ending this session.");
            logger.warning("Input read failed: " + failure.getMessage());
            return null;
        }
    }

    /**
     * Presents and logs a malformed human request without logging arbitrary input.
     * @param explanation useful parsing error
     */
    private void invalidInput(String explanation) {
        output.println("Invalid input: " + explanation + " Try again; your turn is unchanged.");
        logger.info("Invalid attempt by A: " + explanation);
    }

    /**
     * Shows current positions, definitions, exits and active player.
     * @param state board snapshot
     * @param player active identity
     */
    @Override
    public void onTurn(GameState state, PlayerType player) {
        output.print(state.render());
        output.println("Vehicles (case-sensitive identifiers):");
        for (var vehicle : state.vehicles().values()) {
            output.println(vehicle.id() + ": " + vehicle.type() + " " + vehicle.orientation() + " length " + vehicle.length());
        }
        output.println("Turn: " + label(player));
    }

    /**
     * Displays the machine selection or accepted human move.
     * @param player mover
     * @param move applied move
     * @param state result snapshot
     */
    @Override
    public void onMove(PlayerType player, Move move, GameState state) {
        output.println((player == PlayerType.B ? "Machine selected: " : "Human moved: ")
                + move.vehicleId() + " " + move.direction() + " " + move.distance());
    }

    /**
     * Explains a rejected legal-format request while preserving the human turn.
     * @param player requester
     * @param move rejected move
     */
    @Override
    public void onInvalidMove(PlayerType player, Move move) {
        output.println("Invalid move: check the vehicle identifier, immutable axis, clear path, distance and assigned exit.");
        output.println("Try again; " + label(player) + " keeps the turn.");
    }

    /**
     * Displays a forced pass.
     * @param player blocked identity
     */
    @Override
    public void onPass(PlayerType player) { output.println(label(player) + " has no legal moves and passes."); }

    /**
     * Shows the final board and outcome, distinguishing cancellation from victory.
     * @param result completed session
     */
    @Override
    public void onResult(Game.Result result) {
        output.print(result.state().render());
        output.println(switch (result.status()) {
            case WON -> "Winner: " + label(result.winner().orElseThrow()) + " — its hero fully exited.";
            case DRAW -> "Draw: neither player has a legal move.";
            case CANCELLED -> "Game stopped without a winner.";
        });
        if (!inputEnded) { output.println("Returning to menu."); }
    }

    /**
     * Formats identity consistently across turns and outcome messages.
     * @param player identity
     * @return human-readable player label
     */
    private static String label(PlayerType player) { return player == PlayerType.A ? "Human (A)" : "Machine (B)"; }
}
