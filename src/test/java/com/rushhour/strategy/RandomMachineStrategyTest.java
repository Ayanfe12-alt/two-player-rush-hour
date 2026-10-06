package com.rushhour.strategy;

import static org.junit.jupiter.api.Assertions.*;
import com.rushhour.factory.VehicleFactory;
import com.rushhour.game.GameEngine;
import com.rushhour.game.GameState;
import com.rushhour.model.*;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

/** Deterministic tests of bounded index mapping, reproducibility and machine legality. */
class RandomMachineStrategyTest {
    private final GameEngine engine = new GameEngine();

    /**
     * Creates open lanes with long moves and both winning outcomes.
     * @return immutable starting machine fixture
     */
    private GameState source() {
        return GameState.start(Board.playable(2, 5, List.of(
                VehicleFactory.create("A", 0, 1, 2, Orientation.HORIZONTAL, VehicleType.HERO_A),
                VehicleFactory.create("B", 1, 1, 2, Orientation.HORIZONTAL, VehicleType.HERO_B)),
                List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 0), new Exit(PlayerType.B, Exit.Side.LEFT, 1))));
    }

    /** A controllable bounded draw; unexpected randomness calls fail the test. */
    private static final class IndexRandom implements RandomGenerator {
        private final int index;
        private int calls;
        private int lastBound;

        /**
         * Supplies a chosen index for the next bounded draw.
         * @param index zero-based exit lane or controlled random selection index
         */
        private IndexRandom(int index) { this.index = index; }

        /**
         * Records the exact bound and supplies the deterministic result.
         * @param bound exclusive successor-index upper bound
         * @return the controlled index after verifying the expected bound
         */
        @Override
        public int nextInt(int bound) {
            assertTrue(index >= 0 && index < bound);
            calls++;
            lastBound = bound;
            return index;
        }

        /**
         * Rejects use of an unbounded/random alternative by the strategy.
         * @return no value; this method rejects unexpected random API use
         */
        @Override
        public long nextLong() { throw new AssertionError("Expected a single bounded nextInt draw"); }
    }

    /** Every possible RNG index maps to exactly one distinct legal next state. */
    @Test
    void uniformBoundedIndexCoversEveryDistinctSuccessorExactlyOnce() {
        var original = source();
        var before = original.render();
        var states = engine.getPossibleStates(original);
        var selected = new HashSet<GameState>();
        for (int index = 0; index < states.size(); index++) {
            var random = new IndexRandom(index);
            MoveSelectionStrategy strategy = new RandomMachineStrategy(engine, random);
            var move = strategy.selectMove(original).orElseThrow();
            assertTrue(engine.isValidMove(original, move));
            var next = engine.moveVehicle(original, move);
            assertEquals(states.get(index), next);
            assertTrue(selected.add(next));
            assertEquals(1, random.calls);
            assertEquals(states.size(), random.lastBound);
        }
        assertEquals(new HashSet<>(states), selected);
        assertEquals(before, original.render());
    }

    /** Equal seeded sources produce equal sequences of legal moves without statistical assertions. */
    @Test
    void seededSelectionIsReproducibleAndAlwaysLegal() {
        var first = new RandomMachineStrategy(engine, new Random(67291));
        var second = new RandomMachineStrategy(engine, new Random(67291));
        var original = source();
        for (int selection = 0; selection < 40; selection++) {
            var a = first.selectMove(original).orElseThrow();
            assertEquals(a, second.selectMove(original).orElseThrow());
            assertTrue(engine.isValidMove(original, a));
            assertTrue(engine.getPossibleStates(original).contains(engine.moveVehicle(original, a)));
        }
    }

    /** The machine may move Human A's hero and award Human A the resulting win. */
    @Test
    void machineCanChooseOpponentsWinningMoveWithoutScoring() {
        var original = source();
        var states = engine.getPossibleStates(original);
        int winningIndex = -1;
        for (int index = 0; index < states.size(); index++) {
            if (engine.checkWinner(states.get(index)).equals(java.util.Optional.of(PlayerType.A))) {
                winningIndex = index;
                break;
            }
        }
        assertTrue(winningIndex >= 0);
        var strategy = new RandomMachineStrategy(engine, new IndexRandom(winningIndex));
        var move = strategy.selectMove(original).orElseThrow();
        assertEquals("A", move.vehicleId());
        assertEquals(PlayerType.A, engine.checkWinner(engine.moveVehicle(original, move)).orElseThrow());
    }

    /** Blocked boards and won games consume no randomness and return no move. */
    @Test
    void noLegalStateReturnsEmptyWithoutDrawingRandomness() {
        var blocked = GameState.start(Board.playable(2, 3, List.of(
                VehicleFactory.create("A", 0, 0, 2, Orientation.HORIZONTAL, VehicleType.HERO_A),
                VehicleFactory.create("B", 1, 0, 2, Orientation.HORIZONTAL, VehicleType.HERO_B),
                VehicleFactory.create("X", 0, 2, 2, Orientation.VERTICAL, VehicleType.NORMAL)),
                List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 0), new Exit(PlayerType.B, Exit.Side.RIGHT, 1))));
        var random = new IndexRandom(0);
        var strategy = new RandomMachineStrategy(engine, random);
        assertTrue(strategy.selectMove(blocked).isEmpty());
        var won = engine.moveVehicle(source(), new Move("A", Direction.RIGHT, 4));
        assertTrue(strategy.selectMove(won).isEmpty());
        assertEquals(0, random.calls);
    }

    /** Missing dependencies are rejected at wiring time. */
    @Test
    void injectedDependenciesAreRequired() {
        assertThrows(NullPointerException.class, () -> new RandomMachineStrategy(null, new Random(1)));
        assertThrows(NullPointerException.class, () -> new RandomMachineStrategy(engine, null));
    }
}
