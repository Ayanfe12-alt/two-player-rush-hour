package com.rushhour.ui;

import com.rushhour.game.*;
import com.rushhour.model.*;
import com.rushhour.strategy.*;
import com.rushhour.database.*;
import com.rushhour.editor.BoardEditor;
import com.rushhour.factory.VehicleFactory;
import com.rushhour.io.BoardLoader;
import java.nio.file.Path;
import java.sql.SQLException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/** Console presentation and parsing with injected streams, layout and randomness. */
public final class CommandInterface implements Game.Observer {
    /** UTF-8 line reader; caller retains ownership of its underlying stream. */
    private final BufferedReader input;
    /** UTF-8 auto-flushing writer; caller retains ownership of its underlying stream. */
    private final PrintWriter output;
    /** Validated menu layout, separate from every runtime game snapshot. */
    private final BoardEditor editor;
    /** Injected persistence abstraction used for listing, saving and loading layouts. */
    private final BoardRepository repository;
    /** Injected stateless movement and successor rules. */
    private final GameEngine engine;
    /** Injected bounded random source for uniform successor selection. */
    private final RandomGenerator random;
    /** Injected JUL destination for application and game events. */
    private final Logger logger;
    /** Whether EOF or a read failure has ended further console prompting. */
    private boolean inputEnded;

    /**
     * Wires a console without taking ownership of the supplied streams.
     * @param input UTF-8 input
     * @param output UTF-8 output
     * @param board valid menu starting draft or playable layout
     * @param engine rules engine
     * @param random machine random source
     * @param logger event logger
     * @throws NullPointerException if any injected dependency is null
     */
    public CommandInterface(InputStream input, OutputStream output, Board board,
                            GameEngine engine, RandomGenerator random, Logger logger) {
        this(input, output, board, engine, random, logger, new SQLiteBoardRepository(Path.of("rushhour.db")));
    }

    /**
     * Wires console streams, current draft and injected persistence.
     * @param input UTF-8 input
     * @param output UTF-8 output
     * @param board valid initial draft or playable layout
     * @param engine rules engine
     * @param random machine random source
     * @param logger event logger
     * @param repository saved-layout storage
     * @throws NullPointerException if any injected dependency is null
     */
    public CommandInterface(InputStream input, OutputStream output, Board board,
                            GameEngine engine, RandomGenerator random, Logger logger, BoardRepository repository) {
        this.input = new BufferedReader(new InputStreamReader(Objects.requireNonNull(input, "input"), StandardCharsets.UTF_8));
        this.output = new PrintWriter(new OutputStreamWriter(Objects.requireNonNull(output, "output"), StandardCharsets.UTF_8), true);
        this.editor = new BoardEditor(board);
        this.repository = Objects.requireNonNull(repository, "repository");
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
                case "2" -> editBoard();
                case "3" -> loadBoard();
                case "4" -> saveBoard();
                case "5" -> { output.println("Goodbye."); return; }
                default -> output.println("Invalid menu choice. Enter a number from 1 to 5.");
            }
        }
        output.println("Input ended. Goodbye.");
    }

    /** Starts a fresh session with the unchanged menu layout and Player A first. */
    private void startGame() {
        final Board board;
        try { board = editor.playableBoard(); }
        catch (IllegalArgumentException incomplete) {
            output.println("Cannot start game: " + incomplete.getMessage() + ". Complete the draft in Edit Board.");
            return;
        }
        output.println("Coordinates are zero-based: rows 0–" + (board.rows() - 1)
                + ", columns 0–" + (board.columns() - 1) + ". Exit LEFT/RIGHT index is a row; TOP/BOTTOM is a column.");
        output.println("Either player may move any vehicle. Victory belongs to the hero that fully exits.");
        var human = new HumanPlayer(new HumanStrategy(this::readHumanMove));
        var machine = new MachinePlayer(new RandomMachineStrategy(engine, random));
        new Game(engine, human, machine, this, logger).play(GameState.start(board));
    }

    /** Runs validated draft edits; rejected commands leave the current draft intact. */
    private void editBoard() {
        output.println("Editor uses zero-based anchors. Commands:");
        output.println("ADD id row col length H|V HERO_A|HERO_B|NORMAL; REMOVE id; POSITION id row col;");
        output.println("LENGTH id length; ORIENTATION id H|V; HERO A|B id; EXIT A|B LEFT|RIGHT|TOP|BOTTOM index;");
        output.println("CLEAR_EXIT A|B; NEW rows columns; SAVE; SHOW; DONE (or MENU).");
        while (!inputEnded) {
            output.print(editor.snapshot().render());
            String line = readLine("Edit: ");
            if (line == null) { return; }
            String[] t = line.strip().split("\\s+");
            String command = t[0].toUpperCase(Locale.ROOT);
            try {
                switch (command) {
                    case "DONE", "MENU" -> { requireTokens(t, 1); return; }
                    case "SHOW" -> { requireTokens(t, 1); continue; }
                    case "SAVE" -> { requireTokens(t, 1); saveBoard(); continue; }
                    case "ADD" -> {
                        requireTokens(t, 7);
                        editor.addVehicle(VehicleFactory.create(t[1], Integer.parseInt(t[2]), Integer.parseInt(t[3]),
                                Integer.parseInt(t[4]), BoardLoader.parseOrientation(t[5].toUpperCase(Locale.ROOT)),
                                VehicleType.valueOf(t[6].toUpperCase(Locale.ROOT))));
                    }
                    case "REMOVE" -> { requireTokens(t, 2); editor.removeVehicle(t[1]); }
                    case "POSITION" -> { requireTokens(t, 4); editor.changePosition(t[1], Integer.parseInt(t[2]), Integer.parseInt(t[3])); }
                    case "LENGTH" -> { requireTokens(t, 3); editor.setLength(t[1], Integer.parseInt(t[2])); }
                    case "ORIENTATION" -> { requireTokens(t, 3); editor.setOrientation(t[1], BoardLoader.parseOrientation(t[2].toUpperCase(Locale.ROOT))); }
                    case "HERO" -> { requireTokens(t, 3); editor.assignHero(PlayerType.valueOf(t[1].toUpperCase(Locale.ROOT)), t[2]); }
                    case "EXIT" -> {
                        requireTokens(t, 4); editor.setExit(new Exit(PlayerType.valueOf(t[1].toUpperCase(Locale.ROOT)),
                                Exit.Side.valueOf(t[2].toUpperCase(Locale.ROOT)), Integer.parseInt(t[3])));
                    }
                    case "CLEAR_EXIT" -> { requireTokens(t, 2); editor.clearExit(PlayerType.valueOf(t[1].toUpperCase(Locale.ROOT))); }
                    case "NEW" -> { requireTokens(t, 3); editor.replaceBoard(Board.draft(Integer.parseInt(t[1]), Integer.parseInt(t[2]), java.util.List.of(), java.util.List.of())); }
                    default -> throw new IllegalArgumentException("Unknown editor command; use the displayed syntax");
                }
                output.println("Draft updated.");
            } catch (IllegalArgumentException invalid) {
                output.println("Edit rejected: " + invalid.getMessage() + ". Previous draft unchanged.");
            }
        }
    }

    /**
     * Checks command arity before accessing token positions.
     * @param tokens split input
     * @param count exact expected count
     * @throws IllegalArgumentException if the command has the wrong number of tokens
     */
    private static void requireTokens(String[] tokens, int count) {
        if (tokens.length != count) { throw new IllegalArgumentException("Incorrect number of values for " + tokens[0]); }
    }

    /** Saves a new record; reports success only after the repository commits. */
    private void saveBoard() {
        String name = readLine("Save creates a NEW SQLite record (never overwrites). Board name, or MENU: ");
        if (name == null || name.strip().equalsIgnoreCase("MENU")) { return; }
        try {
            long id = editor.save(repository, name);
            output.println("Saved new draft record #" + id + " named '" + name.strip() + "'. Start Game validates completeness.");
        } catch (SQLException | IllegalArgumentException failure) {
            output.println("Save failed: " + failure.getMessage() + ". Current draft unchanged.");
            logger.warning("Board save failed: " + failure.getMessage());
        }
    }

    /** Loads a selected database record or TXT file, preserving the draft on database errors. */
    private void loadBoard() {
        String source = readLine("Load source: 1 SQLite saved boards, 2 TXT file, or MENU: ");
        if (source == null || source.strip().equalsIgnoreCase("MENU")) { return; }
        try {
            switch (source.strip()) {
                case "1" -> {
                    var saved = repository.list();
                    if (saved.isEmpty()) { output.println("No saved boards in this database."); return; }
                    for (var item : saved) {
                        output.println("#" + item.id() + " " + item.name() + " " + item.rows() + "x" + item.columns()
                                + (item.playable() ? " PLAYABLE" : " DRAFT"));
                    }
                    String choice = readLine("Board ID to load, or MENU: ");
                    if (choice == null || choice.strip().equalsIgnoreCase("MENU")) { return; }
                    var loaded = repository.load(Long.parseLong(choice.strip()));
                    if (loaded.isEmpty()) { output.println("Board ID not found. Current draft unchanged."); return; }
                    editor.replaceBoard(loaded.orElseThrow());
                    output.println("Loaded saved board #" + choice.strip() + " into the editor draft.");
                }
                case "2" -> {
                    String path = readLine("TXT file path, or MENU: ");
                    if (path == null || path.strip().equalsIgnoreCase("MENU")) { return; }
                    var loaded = new BoardLoader().loadOrDefault(Path.of(path.strip()), output::println);
                    editor.replaceBoard(loaded);
                    output.println("Current draft set from TXT loading or its reported hardcoded fallback.");
                }
                default -> output.println("Invalid load source. Choose 1 or 2.");
            }
        } catch (SQLException | IllegalArgumentException failure) {
            output.println("Load failed: " + failure.getMessage() + ". Current draft unchanged.");
            logger.warning("Board load failed: " + failure.getMessage());
        }
    }

    /**
     * Parses whole lines, retrying malformed input without advancing the game.
     * @param state current board
     * @return move request, or empty for MENU/EOF/read failure
     * @throws NullPointerException if state is null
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
