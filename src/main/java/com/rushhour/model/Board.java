package com.rushhour.model;

import com.rushhour.factory.VehicleFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Immutable, validated editor layout. Drafts may lack heroes or exits; playable
 * layouts require both. Every editor update returns a fully validated new board.
 * Occupancy is derived from placements, with no independently mutable grid.
 * Runtime slides and partially exited heroes are represented by GameState.
 */
public final class Board {
    /** Positive height retained by every snapshot. */
    private final int rows;
    /** Positive width retained by every snapshot. */
    private final int columns;
    /** Whether complete hero and exit validation was required for this layout. */
    private final boolean playable;
    /** Owned immutable identifier-to-placement map; occupancy is derived from these values. */
    private final Map<String, Vehicle> vehicles;
    /** Immutable owner-to-exit assignments retained throughout gameplay. */
    private final Map<PlayerType, Exit> exits;

    /**
     * Copies and validates a complete candidate layout.
     * @param rows positive row count
     * @param columns positive column count
     * @param placements vehicle placements
     * @param openings assigned exits
     * @param playable whether both heroes and exits are required
     * @throws IllegalArgumentException if invalid dimensions, duplicate identifiers/heroes/exits, overlapping or out-of-bounds placements, incompatible exits, or incomplete playable metadata
     * @throws NullPointerException if any supplied collection or member is null
     */
    private Board(int rows, int columns, Collection<Vehicle> placements,
                  Collection<Exit> openings, boolean playable) {
        if (rows <= 0 || columns <= 0) {
            throw new IllegalArgumentException("Board dimensions must be positive");
        }
        this.rows = rows;
        this.columns = columns;
        this.playable = playable;
        Objects.requireNonNull(placements, "placements");
        Objects.requireNonNull(openings, "openings");
        var byId = new TreeMap<String, Vehicle>();
        var heroes = new EnumMap<PlayerType, Vehicle>(PlayerType.class);
        for (Vehicle vehicle : placements) {
            Objects.requireNonNull(vehicle, "vehicle");
            validateBounds(vehicle);
            if (byId.putIfAbsent(vehicle.id(), vehicle) != null) {
                throw new IllegalArgumentException("Duplicate vehicle id: " + vehicle.id());
            }
            vehicle.type().owner().ifPresent(owner -> {
                if (heroes.putIfAbsent(owner, vehicle) != null) {
                    throw new IllegalArgumentException("Multiple heroes assigned to " + owner);
                }
            });
        }
        var ordered = new ArrayList<>(byId.values());
        for (int i = 0; i < ordered.size(); i++) {
            for (int j = i + 1; j < ordered.size(); j++) {
                if (overlaps(ordered.get(i), ordered.get(j))) {
                    throw new IllegalArgumentException("Overlapping vehicles: "
                            + ordered.get(i).id() + " and " + ordered.get(j).id());
                }
            }
        }
        var byPlayer = new EnumMap<PlayerType, Exit>(PlayerType.class);
        for (Exit exit : openings) {
            Objects.requireNonNull(exit, "exit");
            int limit = exit.side().orientation() == Orientation.HORIZONTAL ? rows : columns;
            if (exit.index() >= limit) { throw new IllegalArgumentException("Exit index outside boundary"); }
            if (byPlayer.putIfAbsent(exit.player(), exit) != null) {
                throw new IllegalArgumentException("Multiple exits assigned to " + exit.player());
            }
            var hero = heroes.get(exit.player());
            if (hero != null) {
                int lane = hero.orientation() == Orientation.HORIZONTAL ? hero.row() : hero.column();
                if (hero.orientation() != exit.side().orientation() || lane != exit.index()) {
                    throw new IllegalArgumentException("Exit incompatible with hero " + hero.id());
                }
            }
        }
        Exit a = byPlayer.get(PlayerType.A);
        Exit b = byPlayer.get(PlayerType.B);
        if (a != null && b != null && a.side() == b.side() && a.index() == b.index()) {
            throw new IllegalArgumentException("Heroes must have distinct boundary openings");
        }
        if (playable && (heroes.size() != 2 || byPlayer.size() != 2)) {
            throw new IllegalArgumentException("Playable board requires exactly one hero and exit per player");
        }
        this.vehicles = Collections.unmodifiableMap(byId);
        this.exits = Collections.unmodifiableMap(byPlayer);
    }

    /**
     * Creates an incomplete but structurally valid editor draft.
     * @param rows row count
     * @param columns column count
     * @param vehicles vehicle placements
     * @param exits optional assigned exits
     * @return validated immutable draft
     * @throws IllegalArgumentException if any placement, identity, dimensions or exit assignment is invalid
     * @throws NullPointerException if a collection or member is null
     */
    public static Board draft(int rows, int columns, Collection<Vehicle> vehicles, Collection<Exit> exits) {
        return new Board(rows, columns, vehicles, exits, false);
    }

    /**
     * Creates a complete playable layout.
     * @param rows row count
     * @param columns column count
     * @param vehicles placements including exactly one hero per player
     * @param exits exactly one compatible exit per player
     * @return validated immutable playable layout
     * @throws IllegalArgumentException if the layout is invalid or lacks exactly one hero and compatible exit per player
     * @throws NullPointerException if a collection or member is null
     */
    public static Board playable(int rows, int columns, Collection<Vehicle> vehicles, Collection<Exit> exits) {
        return new Board(rows, columns, vehicles, exits, true);
    }

    /**
     * Returns positive row count.
     * @return positive row count
     */
    public int rows() { return rows; }

    /**
     * Returns positive column count.
     * @return positive column count
     */
    public int columns() { return columns; }

    /**
     * Returns true if constructed with complete playable validation.
     * @return true if constructed with complete playable validation
     */
    public boolean isPlayable() { return playable; }

    /**
     * Returns unmodifiable placements ordered lexicographically by identifier.
     * @return unmodifiable placements ordered lexicographically by identifier
     */
    public Map<String, Vehicle> vehicles() { return vehicles; }

    /**
     * Returns unmodifiable assigned exits ordered by player A then B.
     * @return unmodifiable assigned exits ordered by player A then B
     */
    public Map<PlayerType, Exit> exits() { return exits; }

    /**
     * Retrieves an existing placement.
     * @param id vehicle identifier
     * @return matching immutable vehicle
     * @throws IllegalArgumentException if no such vehicle exists
     * @throws NullPointerException if id is null
     */
    public Vehicle vehicle(String id) {
        var vehicle = vehicles.get(Objects.requireNonNull(id, "id"));
        if (vehicle == null) { throw new IllegalArgumentException("Unknown vehicle: " + id); }
        return vehicle;
    }

    /**
     * Derives occupancy directly from validated placements.
     * @param row in-board row
     * @param column in-board column
     * @return occupying vehicle, or empty for an empty cell
     * @throws IllegalArgumentException if coordinates are outside the board
     */
    public Optional<Vehicle> occupantAt(int row, int column) {
        if (row < 0 || row >= rows || column < 0 || column >= columns) {
            throw new IllegalArgumentException("Cell outside board");
        }
        return vehicles.values().stream().filter(v -> row >= v.row() && row <= endRow(v)
                && column >= v.column() && column <= endColumn(v)).findFirst();
    }

    /**
     * Adds a new vehicle as an editor operation; existing identifiers are rejected.
     * @param vehicle candidate placement
     * @return validated new board preserving draft/playable mode
     * @throws IllegalArgumentException if the identifier already exists or the resulting layout is invalid
     * @throws NullPointerException if vehicle is null
     */
    public Board withVehicle(Vehicle vehicle) {
        Objects.requireNonNull(vehicle, "vehicle");
        var candidates = new ArrayList<>(vehicles.values());
        candidates.add(vehicle);
        return new Board(rows, columns, candidates, exits.values(), playable);
    }

    /**
     * Replaces an existing vehicle, validating the entire candidate before returning.
     *  This editor operation checks final placement, not a gameplay slide's path.
     * @param replacement same identifier as an existing vehicle
     * @return validated new board preserving mode
     * @throws IllegalArgumentException if the identifier is absent or the resulting layout is invalid
     * @throws NullPointerException if replacement is null
     */
    public Board replaceVehicle(Vehicle replacement) {
        Objects.requireNonNull(replacement, "replacement");
        vehicle(replacement.id());
        var candidates = new TreeMap<>(vehicles);
        candidates.put(replacement.id(), replacement);
        return new Board(rows, columns, candidates.values(), exits.values(), playable);
    }

    /**
     * Repositions an existing vehicle through the factory and board validation.
     * @param id existing identifier
     * @param row new anchor row
     * @param column new anchor column
     * @return new editor snapshot, without path or turn validation
     * @throws IllegalArgumentException if the identifier is absent or the proposed placement is invalid
     * @throws NullPointerException if identifier is null
     */
    public Board repositionVehicle(String id, int row, int column) {
        return replaceVehicle(VehicleFactory.reposition(vehicle(id), row, column));
    }

    /**
     * Removes a vehicle; playable mode still requires both heroes.
     * @param id existing identifier
     * @return validated new board
     * @throws IllegalArgumentException if the identifier is absent or removing it violates playable completeness
     * @throws NullPointerException if identifier is null
     */
    public Board withoutVehicle(String id) {
        vehicle(id);
        var candidates = new TreeMap<>(vehicles);
        candidates.remove(id);
        return new Board(rows, columns, candidates.values(), exits.values(), playable);
    }

    /**
     * Adds or replaces the assigned exit for one player.
     * @param exit candidate assigned exit
     * @return validated new board
     * @throws IllegalArgumentException if the exit is out of range, shares an opening or is incompatible with its hero
     * @throws NullPointerException if exit is null
     */
    public Board withExit(Exit exit) {
        Objects.requireNonNull(exit, "exit");
        var candidates = new EnumMap<PlayerType, Exit>(PlayerType.class);
        candidates.putAll(exits);
        candidates.put(exit.player(), exit);
        return new Board(rows, columns, vehicles.values(), candidates.values(), playable);
    }

    /**
     * Removes an assignment, permitting its absence only in draft mode.
     * @param player exit owner
     * @return validated new board
     * @throws IllegalArgumentException if removal would make a playable layout incomplete
     * @throws NullPointerException if player is null
     */
    public Board withoutExit(PlayerType player) {
        Objects.requireNonNull(player, "player");
        var candidates = new EnumMap<PlayerType, Exit>(PlayerType.class);
        candidates.putAll(exits);
        candidates.remove(player);
        return new Board(rows, columns, vehicles.values(), candidates.values(), playable);
    }

    /**
     * Promotes a draft only after complete hero and exit validation.
     * @return complete playable snapshot
     * @throws IllegalArgumentException if the draft lacks either hero or its compatible exit
     */
    public Board asPlayable() {
        return new Board(rows, columns, vehicles.values(), exits.values(), true);
    }

    /**
     * Returns draft snapshot permitting subsequent removal of heroes or exits.
     * @return draft snapshot permitting subsequent removal of heroes or exits
     */
    public Board asDraft() {
        return new Board(rows, columns, vehicles.values(), exits.values(), false);
    }

    /**
     * Returns this immutable snapshot, safe to retain while deriving later boards.
     * @return this immutable snapshot, safe to retain while deriving later boards
     */
    public Board snapshot() { return this; }

    /**
     * Renders zero-based row/column labels, complete identifiers and assigned exits.
     * Empty cells use a dot. Output uses LF and stable ordering on every platform.
     * @return deterministic text including dimensions and draft/playable mode
     */
    public String render() {
        int width = Math.max(Integer.toString(rows - 1).length(), Integer.toString(columns - 1).length());
        for (String id : vehicles.keySet()) { width = Math.max(width, id.length()); }
        var text = new StringBuilder("Board " + rows + "x" + columns
                + (playable ? " PLAYABLE\n" : " DRAFT\n"));
        text.append(cell("", width));
        for (int column = 0; column < columns; column++) {
            text.append(' ').append(cell(Integer.toString(column), width));
        }
        text.append('\n');
        for (int row = 0; row < rows; row++) {
            text.append(cell(Integer.toString(row), width));
            for (int column = 0; column < columns; column++) {
                String id = occupantAt(row, column).map(Vehicle::id).orElse(".");
                text.append(' ').append(cell(id, width));
            }
            text.append('\n');
        }
        for (Exit exit : exits.values()) {
            text.append("Exit ").append(exit.player()).append(": ")
                    .append(exit.side()).append(' ').append(exit.index()).append('\n');
        }
        return text.toString();
    }

    /**
     * Pads a display token without locale-dependent formatting.
     * @param value token
     * @param width minimum width
     * @return right-aligned token
     */
    private static String cell(String value, int width) {
        return " ".repeat(width - value.length()) + value;
    }

    /**
     * Validates fit using subtraction to avoid integer overflow on long vehicles.
     * @param vehicle placement to validate
     * @throws IllegalArgumentException if the vehicle footprint extends outside the board
     */
    private void validateBounds(Vehicle vehicle) {
        if (vehicle.row() >= rows || vehicle.column() >= columns
                || (vehicle.orientation() == Orientation.HORIZONTAL
                    ? vehicle.length() > columns - vehicle.column()
                    : vehicle.length() > rows - vehicle.row())) {
            throw new IllegalArgumentException("Vehicle outside board: " + vehicle.id());
        }
    }

    /**
     * Gets the last occupied row after fit validation.
     * @param vehicle bounded placement
     * @return last occupied row
     */
    private static int endRow(Vehicle vehicle) {
        return vehicle.row() + (vehicle.orientation() == Orientation.VERTICAL ? vehicle.length() - 1 : 0);
    }

    /**
     * Gets the last occupied column after fit validation.
     * @param vehicle bounded placement
     * @return last occupied column
     */
    private static int endColumn(Vehicle vehicle) {
        return vehicle.column() + (vehicle.orientation() == Orientation.HORIZONTAL ? vehicle.length() - 1 : 0);
    }

    /**
     * Checks intersection of the occupied intervals of two bounded placements.
     * @param a first vehicle
     * @param b second vehicle
     * @return whether at least one cell is shared
     */
    private static boolean overlaps(Vehicle a, Vehicle b) {
        return a.row() <= endRow(b) && b.row() <= endRow(a)
                && a.column() <= endColumn(b) && b.column() <= endColumn(a);
    }

    /**
     * Compares layout values and validation mode, independent of insertion order.
     * @param other candidate board
     * @return whether dimensions, placements, exits and mode match
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof Board board && rows == board.rows && columns == board.columns
                && playable == board.playable && vehicles.equals(board.vehicles) && exits.equals(board.exits);
    }

    /**
     * Returns value hash consistent with equality.
     * @return value hash consistent with equality
     */
    @Override
    public int hashCode() { return Objects.hash(rows, columns, playable, vehicles, exits); }

    /**
     * Returns the deterministic board rendering.
     * @return the deterministic board rendering
     */
    @Override
    public String toString() { return render(); }
}
