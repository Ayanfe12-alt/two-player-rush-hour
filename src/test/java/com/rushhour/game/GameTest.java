package com.rushhour.game;

import static org.junit.jupiter.api.Assertions.*;
import com.rushhour.factory.VehicleFactory;
import com.rushhour.model.*;
import com.rushhour.strategy.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.*;
import org.junit.jupiter.api.Test;

/** Turn order, immediate results, retry, passes and event logging. */
class GameTest {
    private final GameEngine engine = new GameEngine();
    private final RecordingObserver observer = new RecordingObserver();
    private final List<String> events = new ArrayList<>();
    private final Logger logger = Logger.getAnonymousLogger();

    /** Captures JUL events without changing the process-wide logger configuration. */
    GameTest() {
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
    }

    /**
     * Creates an open two-hero fixture.
     * @return open two-hero starting snapshot
     */
    private GameState initial() {
        return GameState.start(Board.playable(2, 5, List.of(
                VehicleFactory.create("A", 0, 0, 2, Orientation.HORIZONTAL, VehicleType.HERO_A),
                VehicleFactory.create("B", 1, 3, 2, Orientation.HORIZONTAL, VehicleType.HERO_B)),
                List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 0), new Exit(PlayerType.B, Exit.Side.LEFT, 1))));
    }

    /**
     * Wires controlled input and a test machine strategy.
     * @param input injected input stream or human move callback
     * @param machine controlled machine selection strategy
     * @return controller with injected test players and observer
     */
    private Game game(java.util.function.Function<GameState, Optional<Move>> input, MoveSelectionStrategy machine) {
        return new Game(engine, new HumanPlayer(new HumanStrategy(input)), new MachinePlayer(machine), observer, logger);
    }

    /** A winning first move ends the session before machine selection or another turn. */
    @Test
    void humanAlwaysStartsAndVictoryIsImmediate() {
        var calls = new AtomicInteger();
        var result = game(s -> Optional.of(new Move("A", Direction.RIGHT, 5)), s -> {
            calls.incrementAndGet(); return Optional.empty();
        }).play(initial());
        assertEquals(List.of(PlayerType.A), observer.turns);
        assertEquals(0, calls.get());
        assertEquals(Game.Status.WON, result.status());
        assertEquals(PlayerType.A, result.winner().orElseThrow());
        assertEquals(List.of(result), observer.results);
        assertEquals(List.of("Game started", "Human move: Move[vehicleId=A, direction=RIGHT, distance=5]",
                "Winner: A", "Game ended"), events);
    }

    /** Rejected input keeps A active; successful human and machine turns then alternate. */
    @Test
    void invalidRequestRetriesWithoutConsumingTurn() {
        var requests = new ArrayDeque<>(List.of(new Move("A", Direction.UP, 1), new Move("A", Direction.RIGHT, 1)));
        var result = game(s -> requests.isEmpty() ? Optional.empty() : Optional.of(requests.remove()),
                s -> Optional.of(new Move("B", Direction.LEFT, 1))).play(initial());
        assertEquals(List.of(PlayerType.A, PlayerType.A, PlayerType.B, PlayerType.A), observer.turns);
        assertEquals(1, observer.invalid);
        assertEquals(List.of(PlayerType.A, PlayerType.B), observer.movers);
        assertEquals(Game.Status.CANCELLED, result.status());
        assertEquals(1, result.state().vehicle("A").column());
        assertEquals(2, result.state().vehicle("B").column());
        assertTrue(events.stream().anyMatch(e -> e.startsWith("Invalid attempt by A")));
        assertTrue(events.stream().anyMatch(e -> e.startsWith("Machine move:")));
        assertEquals("Game ended", events.get(events.size() - 1));
    }

    /** A machine victory is detected before requesting another human move. */
    @Test
    void machineMovesAfterHumanAndCanWinImmediately() {
        var calls = new AtomicInteger();
        var result = game(s -> { calls.incrementAndGet(); return Optional.of(new Move("A", Direction.RIGHT, 1)); },
                s -> Optional.of(new Move("B", Direction.LEFT, 5))).play(initial());
        assertEquals(List.of(PlayerType.A, PlayerType.B), observer.turns);
        assertEquals(1, calls.get());
        assertEquals(PlayerType.B, result.winner().orElseThrow());
        assertEquals(List.of(PlayerType.A, PlayerType.B), observer.movers);
    }

    /** A Human moving B's hero awards the victory to Machine B. */
    @Test
    void humanMovingOpponentsHeroAwardsOpponent() {
        var result = game(s -> Optional.of(new Move("B", Direction.LEFT, 5)), s -> {
            fail("Machine must not be asked after Human exits B"); return Optional.empty();
        }).play(initial());
        assertEquals(PlayerType.B, result.winner().orElseThrow());
        assertEquals(List.of(PlayerType.A), observer.movers);
    }

    /** Both forced passes occur without prompting for input, then the session draws. */
    @Test
    void noLegalMovesPassAndDrawWithoutSelecting() {
        var blocked = GameState.start(Board.playable(2, 3, List.of(
                VehicleFactory.create("A", 0, 0, 2, Orientation.HORIZONTAL, VehicleType.HERO_A),
                VehicleFactory.create("B", 1, 0, 2, Orientation.HORIZONTAL, VehicleType.HERO_B),
                VehicleFactory.create("X", 0, 2, 2, Orientation.VERTICAL, VehicleType.NORMAL)),
                List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 0), new Exit(PlayerType.B, Exit.Side.RIGHT, 1))));
        var result = game(s -> { fail("Blocked Human must pass"); return Optional.empty(); },
                s -> { fail("Blocked Machine must pass"); return Optional.empty(); }).play(blocked);
        assertEquals(List.of(PlayerType.A, PlayerType.B), observer.passes);
        assertEquals(Game.Status.DRAW, result.status());
        assertTrue(result.winner().isEmpty());
        assertEquals(blocked, result.state());
        assertEquals(List.of(result), observer.results);
        assertTrue(events.contains("Draw: neither player has legal moves"));
        assertEquals("Game ended", events.get(events.size() - 1));
    }

    /** Empty human input cancels rather than simulating a voluntary pass or draw. */
    @Test
    void cancellationPreservesStateAndDoesNotMoveMachine() {
        var initial = initial();
        var result = game(s -> Optional.empty(), s -> { fail("Cancelled game must stop"); return Optional.empty(); }).play(initial);
        assertEquals(Game.Status.CANCELLED, result.status());
        assertEquals(initial, result.state());
        assertEquals(List.of(result), observer.results);
        assertTrue(observer.passes.isEmpty());
    }

    /** A terminal starting snapshot reports its winner without taking another turn. */
    @Test
    void alreadyWonSnapshotNeverBecomesDraw() {
        var won = engine.moveVehicle(initial(), new Move("A", Direction.RIGHT, 5));
        var result = game(s -> Optional.empty(), s -> Optional.empty()).play(won);
        assertEquals(Game.Status.WON, result.status());
        assertTrue(observer.turns.isEmpty());
    }

    /** Invalid injected machine strategies fail explicitly and still log session end. */
    @Test
    void illegalMachineRequestIsNotAnInfiniteRetry() {
        assertThrows(IllegalStateException.class, () -> game(s -> Optional.of(new Move("A", Direction.RIGHT, 1)),
                s -> Optional.of(new Move("B", Direction.UP, 1))).play(initial()));
        assertEquals("Game ended", events.get(events.size() - 1));
    }

    /** Stores observable turn events without console streams. */
    private static final class RecordingObserver implements Game.Observer {
        private final List<PlayerType> turns = new ArrayList<>();
        private final List<PlayerType> movers = new ArrayList<>();
        private final List<PlayerType> passes = new ArrayList<>();
        private final List<Game.Result> results = new ArrayList<>();
        private int invalid;
        /**
         * Records which player was prompted, including retries.
         * @param state immutable current game snapshot
         * @param player active or moving player identity
         */
        @Override public void onTurn(GameState state, PlayerType player) { turns.add(player); }
        /**
         * Records the identity that performed the accepted move.
         * @param player active or moving player identity
         * @param move requested or observed slide
         * @param state immutable current game snapshot
         */
        @Override public void onMove(PlayerType player, Move move, GameState state) { movers.add(player); }
        /**
         * Counts rejected requests without treating them as completed turns.
         * @param player active or moving player identity
         * @param move requested or observed slide
         */
        @Override public void onInvalidMove(PlayerType player, Move move) { invalid++; }
        /**
         * Records a forced pass for the blocked player.
         * @param player active or moving player identity
         */
        @Override public void onPass(PlayerType player) { passes.add(player); }
        /**
         * Records the final outcome delivered to the presentation callback.
         * @param result completed game outcome
         */
        @Override public void onResult(Game.Result result) { results.add(result); }
    }
}
