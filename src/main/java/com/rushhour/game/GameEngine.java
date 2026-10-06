package com.rushhour.game;

import com.rushhour.game.GameState.Placement;
import com.rushhour.model.Direction;
import com.rushhour.model.Exit;
import com.rushhour.model.Move;
import com.rushhour.model.Orientation;
import com.rushhour.model.PlayerType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Pure slide, exit and successor rules; any player may move any vehicle. */
public final class GameEngine {
    /** Creates a stateless rules engine. */
    public GameEngine() { }

    /**
     * Validates a request, including all traversed cells and boundary crossings.
     * @param state immutable runtime board
     * @param move request; null is invalid
     * @return whether the nonterminal state admits this move
     * @throws NullPointerException if state is null
     */
    public boolean isValidMove(GameState state, Move move) {
        Objects.requireNonNull(state, "state");
        if (move == null || checkWinner(state).isPresent()) { return false; }
        var v = state.vehicles().get(move.vehicleId());
        if (v == null || v.orientation() != move.direction().orientation()) { return false; }
        long maximum = maximumDistance(state, v, move.direction());
        if (move.distance() > maximum) { return false; }
        long anchor = v.orientation() == Orientation.HORIZONTAL ? v.column() : v.row();
        boolean positive = move.direction() == Direction.RIGHT || move.direction() == Direction.DOWN;
        long first = positive ? anchor + v.length() : anchor - move.distance();
        long last = positive ? anchor + v.length() + move.distance() - 1 : anchor - 1;
        int size = v.orientation() == Orientation.HORIZONTAL ? state.columns() : state.rows();
        // Check every newly traversed in-board cell, including intermediate blockers.
        for (long cell = Math.max(0, first); cell <= Math.min(size - 1L, last); cell++) {
            int row = v.orientation() == Orientation.HORIZONTAL ? (int) v.row() : (int) cell;
            int column = v.orientation() == Orientation.HORIZONTAL ? (int) cell : (int) v.column();
            if (state.occupantAt(row, column).filter(other -> !other.id().equals(v.id())).isPresent()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Validates raw console-style values without constructing an invalid Move.
     * @param state runtime board
     * @param vehicleId identifier
     * @param direction requested direction
     * @param distance requested positive cell count
     * @return false for malformed values, unknown vehicles or illegal slides
     * @throws NullPointerException if state is null
     */
    public boolean isValidMove(GameState state, String vehicleId, Direction direction, int distance) {
        Objects.requireNonNull(state, "state");
        final Move request;
        try { request = new Move(vehicleId, direction, distance); }
        catch (IllegalArgumentException | NullPointerException invalid) { return false; }
        return isValidMove(state, request);
    }

    /**
     * Applies a legal slide to a new snapshot; original values are never changed.
     * This has no actor restriction; victory belongs to the exiting hero.
     * @param state source board
     * @param move slide request
     * @return independently immutable resulting board
     * @throws IllegalArgumentException if the move is invalid or the game is won
     * @throws NullPointerException if state is null
     */
    public GameState moveVehicle(GameState state, Move move) {
        Objects.requireNonNull(state, "state");
        if (!isValidMove(state, move)) { throw new IllegalArgumentException("Illegal move: " + move); }
        return state.afterMove(move);
    }

    /**
     * Enumerates one representative move for every distinct one-turn successor.
     * Order is identifier, Direction enum order, then ascending distance.
     * @param state source board
     * @return unmodifiable exhaustive moves; empty when blocked or won
     * @throws NullPointerException if state is null
     */
    public List<Move> getPossibleMoves(GameState state) {
        return List.copyOf(successors(state).values());
    }

    /**
     * Enumerates distinct successors in the same order as getPossibleMoves.
     * @param state source board
     * @return unmodifiable immutable snapshots, including partial and full exits
     * @throws NullPointerException if state is null
     */
    public List<GameState> getPossibleStates(GameState state) {
        return List.copyOf(successors(state).keySet());
    }

    /**
     * Identifies the hero whose whole vehicle has crossed its assigned exit.
     * @param state runtime board
     * @return hero owner A or B, or empty before complete departure
     * @throws NullPointerException if state is null
     */
    public Optional<PlayerType> checkWinner(GameState state) {
        Objects.requireNonNull(state, "state");
        for (var v : state.vehicles().values()) {
            if (v.type().owner().isEmpty()) { continue; }
            var owner = v.type().owner().orElseThrow();
            var exit = state.exits().get(owner);
            boolean complete = switch (exit.side()) {
                case LEFT -> v.column() + v.length() <= 0;
                case RIGHT -> v.column() >= state.columns();
                case TOP -> v.row() + v.length() <= 0;
                case BOTTOM -> v.row() >= state.rows();
            };
            if (complete) { return Optional.of(owner); }
        }
        return Optional.empty();
    }

    /**
     * Computes the geometric travel bound, permitting only the hero's own exit.
     * Exact full departure is the single canonical terminal placement.
     * @param state board
     * @param v placement
     * @param direction axis-compatible direction
     * @return maximum distance before an unauthorized crossing or overshoot
     */
    private long maximumDistance(GameState state, Placement v, Direction direction) {
        long anchor = v.orientation() == Orientation.HORIZONTAL ? v.column() : v.row();
        int size = v.orientation() == Orientation.HORIZONTAL ? state.columns() : state.rows();
        boolean positive = direction == Direction.RIGHT || direction == Direction.DOWN;
        Exit.Side side = switch (direction) {
            case LEFT -> Exit.Side.LEFT;
            case RIGHT -> Exit.Side.RIGHT;
            case UP -> Exit.Side.TOP;
            case DOWN -> Exit.Side.BOTTOM;
        };
        var exit = v.type().owner().map(state.exits()::get).orElse(null);
        long lane = v.orientation() == Orientation.HORIZONTAL ? v.row() : v.column();
        boolean assigned = exit != null && exit.side() == side && exit.index() == lane
                && exit.side().orientation() == v.orientation();
        return positive ? size - anchor - (assigned ? 0 : v.length())
                : anchor + (assigned ? v.length() : 0);
    }

    /**
     * Builds exhaustive distinct outcomes and their representative moves.
     * Stops each direction at its first blocker because longer slides share that
     * blocked path. Distances are capped at the positive int range of Move so
     * signed partial-exit anchors cannot cause an overflowing narrowing cast.
     * @param state source board
     * @return deterministic state-to-move map
     * @throws NullPointerException if state is null
     */
    private Map<GameState, Move> successors(GameState state) {
        Objects.requireNonNull(state, "state");
        var results = new LinkedHashMap<GameState, Move>();
        if (checkWinner(state).isPresent()) { return results; }
        for (var v : state.vehicles().values()) {
            for (var direction : Direction.values()) {
                if (v.orientation() != direction.orientation()) { continue; }
                long maximum = maximumDistance(state, v, direction);
                for (long distance = 1; distance <= Math.min(maximum, Integer.MAX_VALUE); distance++) {
                    var move = new Move(v.id(), direction, (int) distance);
                    if (!isValidMove(state, move)) { break; }
                    results.putIfAbsent(state.afterMove(move), move);
                }
            }
        }
        return results;
    }
}
