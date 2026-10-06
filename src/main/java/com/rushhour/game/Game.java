package com.rushhour.game;

import com.rushhour.model.Move;
import com.rushhour.model.PlayerType;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

/** Turn controller independent of console parsing, rendering and streams. */
public final class Game {
    /** Session outcomes. */
    public enum Status {
        /** A hero exited entirely. */
        WON,
        /** Neither player can move. */
        DRAW,
        /** Human returned to the menu or input ended. */
        CANCELLED
    }

    /**
     * Final session snapshot and outcome.
     * @param state final state
     * @param status outcome
     * @param winner hero owner only for WON
     */
    public record Result(GameState state, Status status, Optional<PlayerType> winner) {
        /**
         * Requires consistent outcome metadata.
         * @param state final snapshot
         * @param status outcome
         * @param winner optional owner
         * @throws IllegalArgumentException if winner presence does not match WON status
         * @throws NullPointerException if state, status or winner is null
         */
        public Result {
            Objects.requireNonNull(state, "state");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(winner, "winner");
            if ((status == Status.WON) != winner.isPresent()) {
                throw new IllegalArgumentException("Winner must be present exactly for WON");
            }
        }
    }

    /** Presentation callbacks; game rules contain no console dependency. */
    public interface Observer {
        /**
         * Presents a turn, including retries on the same player's turn.
         * @param state current state
         * @param player active identity
         */
        void onTurn(GameState state, PlayerType player);

        /**
         * Presents a completed slide.
         * @param player mover
         * @param move applied slide
         * @param state resulting state
         */
        void onMove(PlayerType player, Move move, GameState state);

        /**
         * Explains an invalid request without consuming a turn.
         * @param player requester
         * @param move rejected move
         */
        void onInvalidMove(PlayerType player, Move move);

        /**
         * Presents a forced pass.
         * @param player blocked player
         */
        void onPass(PlayerType player);

        /**
         * Presents a completed session.
         * @param result final outcome
         */
        void onResult(Result result);
    }

    /** Injected stateless movement and successor rules. */
    private final GameEngine engine;
    /** Player A, whose input is requested first. */
    private final HumanPlayer human;
    /** Player B, whose selections follow valid nonterminal human turns. */
    private final MachinePlayer machine;
    /** Injected presentation callbacks, keeping turn flow independent of streams. */
    private final Observer observer;
    /** Injected JUL destination for application and game events. */
    private final Logger logger;

    /**
     * Injects game rules, players, presentation and logging.
     * @param engine rules engine
     * @param human Player A
     * @param machine Player B
     * @param observer presentation callbacks
     * @param logger game event logger
     * @throws NullPointerException if any injected dependency is null
     */
    public Game(GameEngine engine, HumanPlayer human, MachinePlayer machine, Observer observer, Logger logger) {
        this.engine = Objects.requireNonNull(engine, "engine");
        this.human = Objects.requireNonNull(human, "human");
        this.machine = Objects.requireNonNull(machine, "machine");
        this.observer = Objects.requireNonNull(observer, "observer");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Runs one session. A starts, invalid human requests retry, and victory is
     * checked before changing turns. Consecutive forced passes produce a draw.
     * @param initial immutable starting state
     * @return final outcome
     * @throws NullPointerException if initial is null
     * @throws IllegalStateException if an injected machine strategy returns no move
     *         on a movable board or selects an illegal move
     */
    public Result play(GameState initial) {
        var state = Objects.requireNonNull(initial, "initial");
        Player current = human;
        int passes = 0;
        logger.info("Game started");
        try {
            while (true) {
                var existingWinner = engine.checkWinner(state);
                if (existingWinner.isPresent()) { return finish(state, Status.WON, existingWinner); }
                observer.onTurn(state, current.type());
                if (engine.getPossibleMoves(state).isEmpty()) {
                    observer.onPass(current.type());
                    logger.info("Player " + current.type() + " passed: no legal moves");
                    if (++passes == 2) { return finish(state, Status.DRAW, Optional.empty()); }
                    current = current == human ? machine : human;
                    continue;
                }
                var requested = current.selectMove(state);
                if (requested.isEmpty()) {
                    if (current == machine) { throw new IllegalStateException("Machine returned no move on a movable board"); }
                    return finish(state, Status.CANCELLED, Optional.empty());
                }
                var move = requested.orElseThrow();
                if (!engine.isValidMove(state, move)) {
                    logger.info("Invalid attempt by " + current.type() + ": " + move);
                    observer.onInvalidMove(current.type(), move);
                    if (current == machine) { throw new IllegalStateException("Machine selected an illegal move"); }
                    continue;
                }
                state = engine.moveVehicle(state, move);
                logger.info((current == human ? "Human move: " : "Machine move: ") + move);
                observer.onMove(current.type(), move, state);
                var winner = engine.checkWinner(state);
                if (winner.isPresent()) { return finish(state, Status.WON, winner); }
                passes = 0;
                current = current == human ? machine : human;
            }
        } finally {
            logger.info("Game ended");
        }
    }

    /**
     * Emits an outcome exactly once without starting another turn.
     * @param state final snapshot
     * @param status outcome
     * @param winner optional owner
     * @return final result
     */
    private Result finish(GameState state, Status status, Optional<PlayerType> winner) {
        logger.info(switch (status) {
            case WON -> "Winner: " + winner.orElseThrow();
            case DRAW -> "Draw: neither player has legal moves";
            case CANCELLED -> "Game cancelled: return to menu or input ended";
        });
        var result = new Result(state, status, winner);
        observer.onResult(result);
        return result;
    }
}
