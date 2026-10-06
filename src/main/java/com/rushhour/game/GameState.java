package com.rushhour.game;

import com.rushhour.model.Board;
import com.rushhour.model.Exit;
import com.rushhour.model.Move;
import com.rushhour.model.Orientation;
import com.rushhour.model.PlayerType;
import com.rushhour.model.VehicleType;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Immutable runtime board snapshot. Only a validated playable layout can start
 * a game; engine transitions preserve definitions and may clip heroes at exits.
 * No caller-supplied runtime placements can be inserted through the public API.
 */
public final class GameState {
    /**
     * Immutable runtime placement with signed anchors for partial exit traversal.
     * Instances alone cannot be inserted into a GameState.
     * @param id vehicle identifier
     * @param row current top/left anchor row
     * @param column current top/left anchor column
     * @param length immutable cell count
     * @param orientation immutable axis
     * @param type immutable hero or neutral role
     */
    public record Placement(String id, long row, long column, int length,
                            Orientation orientation, VehicleType type) {
        /**
         * Requires metadata; contextual coordinates are checked by engine transitions.
         * @param id identifier
         * @param row signed current row
         * @param column signed current column
         * @param length positive cell count
         * @param orientation axis
         * @param type role
         * @throws IllegalArgumentException if length is not positive
         * @throws NullPointerException if id, orientation or type is null
         */
        public Placement {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(orientation, "orientation");
            Objects.requireNonNull(type, "type");
            if (length <= 0) { throw new IllegalArgumentException("Length must be positive"); }
        }
    }

    /** Positive height retained by every snapshot. */
    private final int rows;
    /** Positive width retained by every snapshot. */
    private final int columns;
    /** Owned immutable identifier-to-placement map; occupancy is derived from these values. */
    private final Map<String, Placement> vehicles;
    /** Immutable owner-to-exit assignments retained throughout gameplay. */
    private final Map<PlayerType, Exit> exits;

    /**
     * Captures an already validated initial layout.
     * @param board playable layout
     * @throws IllegalArgumentException if board is an editor draft
     * @throws NullPointerException if board is null
     */
    private GameState(Board board) {
        if (!board.isPlayable()) { throw new IllegalArgumentException("Start requires a playable board"); }
        rows = board.rows();
        columns = board.columns();
        exits = board.exits();
        var placements = new TreeMap<String, Placement>();
        for (var v : board.vehicles().values()) {
            placements.put(v.id(), new Placement(v.id(), v.row(), v.column(), v.length(), v.orientation(), v.type()));
        }
        vehicles = Collections.unmodifiableMap(placements);
    }

    /**
     * Derives a runtime placement only after complete movement validation.
     * @param original source snapshot
     * @param move engine-approved slide
     * @throws IllegalArgumentException if the move is null, illegal or follows victory
     * @throws NullPointerException if original is null
     */
    private GameState(GameState original, Move move) {
        if (!new GameEngine().isValidMove(original, move)) {
            throw new IllegalArgumentException("Illegal move: " + move);
        }
        rows = original.rows;
        columns = original.columns;
        exits = original.exits;
        var placements = new TreeMap<>(original.vehicles);
        var v = original.vehicle(move.vehicleId());
        placements.put(v.id(), new Placement(v.id(), v.row() + (long) move.direction().rowDelta() * move.distance(),
                v.column() + (long) move.direction().columnDelta() * move.distance(),
                v.length(), v.orientation(), v.type()));
        vehicles = Collections.unmodifiableMap(placements);
    }

    /**
     * Starts a runtime snapshot, preserving the editor's stricter placement rules.
     * @param board playable starting layout
     * @return initial immutable game state
     * @throws IllegalArgumentException if board is an editor draft rather than a playable layout
     * @throws NullPointerException if board is null
     */
    public static GameState start(Board board) {
        return new GameState(Objects.requireNonNull(board, "board"));
    }

    /**
     * Package transition used by the engine; validation cannot be bypassed.
     * @param move slide to validate and apply
     * @return new immutable snapshot
     * @throws IllegalArgumentException if the move is null, illegal or follows victory
     */
    GameState afterMove(Move move) { return new GameState(this, move); }

    /**
     * Returns row count.
     * @return row count
     */
    public int rows() { return rows; }

    /**
     * Returns column count.
     * @return column count
     */
    public int columns() { return columns; }

    /**
     * Returns unmodifiable current placements in identifier order.
     * @return unmodifiable current placements in identifier order
     */
    public Map<String, Placement> vehicles() { return vehicles; }

    /**
     * Returns immutable assigned exits in player order.
     * @return immutable assigned exits in player order
     */
    public Map<PlayerType, Exit> exits() { return exits; }

    /**
     * Looks up a current placement, including signed coordinates while exiting.
     * @param id vehicle identifier
     * @return immutable runtime placement
     * @throws IllegalArgumentException if the identifier does not exist
     * @throws NullPointerException if id is null
     */
    public Placement vehicle(String id) {
        var v = vehicles.get(Objects.requireNonNull(id, "id"));
        if (v == null) { throw new IllegalArgumentException("Unknown vehicle: " + id); }
        return v;
    }

    /**
     * Derives occupancy of a visible cell; outside vehicle portions occupy no cell.
     * @param row in-board row
     * @param column in-board column
     * @return occupant, or empty for an empty cell
     * @throws IllegalArgumentException if the queried coordinates are outside the board
     */
    public Optional<Placement> occupantAt(int row, int column) {
        if (row < 0 || row >= rows || column < 0 || column >= columns) {
            throw new IllegalArgumentException("Cell outside board");
        }
        return vehicles.values().stream().filter(v -> row >= v.row() && column >= v.column()
                && row < v.row() + (v.orientation() == Orientation.VERTICAL ? v.length() : 1)
                && column < v.column() + (v.orientation() == Orientation.HORIZONTAL ? v.length() : 1)).findFirst();
    }

    /**
     * Returns this safe immutable snapshot.
     * @return this safe immutable snapshot
     */
    public GameState snapshot() { return this; }

    /**
     * Renders visible occupancy plus exact anchors, exits and winner in stable order.
     * @return deterministic text with zero-based labels and LF line endings
     */
    public String render() {
        int width = Math.max(Integer.toString(rows - 1).length(), Integer.toString(columns - 1).length());
        for (String id : vehicles.keySet()) { width = Math.max(width, id.length()); }
        var text = new StringBuilder("Game " + rows + "x" + columns + "\n");
        text.append(cell("", width));
        for (int col = 0; col < columns; col++) { text.append(' ').append(cell(Integer.toString(col), width)); }
        text.append('\n');
        for (int row = 0; row < rows; row++) {
            text.append(cell(Integer.toString(row), width));
            for (int col = 0; col < columns; col++) {
                text.append(' ').append(cell(occupantAt(row, col).map(Placement::id).orElse("."), width));
            }
            text.append('\n');
        }
        for (var v : vehicles.values()) {
            text.append(v.id()).append(" @ ").append(v.row()).append(',').append(v.column()).append('\n');
        }
        for (var exit : exits.values()) {
            text.append("Exit ").append(exit.player()).append(": ").append(exit.side()).append(' ')
                    .append(exit.index()).append('\n');
        }
        new GameEngine().checkWinner(this).ifPresent(winner -> text.append("Winner: ").append(winner).append('\n'));
        return text.toString();
    }

    /**
     * Pads a token without platform-specific formatting.
     * @param value token
     * @param width cell width
     * @return padded token
     */
    private static String cell(String value, int width) { return " ".repeat(width - value.length()) + value; }

    /**
     * Compares current board values, independent of move history or initial anchors.
     * @param other candidate state
     * @return whether all dimensions, definitions, positions and exits match
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof GameState state && rows == state.rows && columns == state.columns
                && vehicles.equals(state.vehicles) && exits.equals(state.exits);
    }

    /**
     * Returns value hash consistent with equality.
     * @return value hash consistent with equality
     */
    @Override
    public int hashCode() { return Objects.hash(rows, columns, vehicles, exits); }

    /**
     * Returns deterministic rendering.
     * @return deterministic rendering
     */
    @Override
    public String toString() { return render(); }
}
