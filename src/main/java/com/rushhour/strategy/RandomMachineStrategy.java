package com.rushhour.strategy;

import com.rushhour.game.GameEngine;
import com.rushhour.game.GameState;
import com.rushhour.model.Move;
import java.util.Objects;
import java.util.Optional;
import java.util.random.RandomGenerator;

/** Uniform selection among distinct legal next states, without tactical scoring. */
public final class RandomMachineStrategy implements MoveSelectionStrategy {
    /** Injected stateless movement and successor rules. */
    private final GameEngine engine;
    /** Injected bounded random source for uniform successor selection. */
    private final RandomGenerator random;

    /**
     * Injects the rules engine and random source for reproducible tests.
     * @param engine rules engine
     * @param random source whose bounded nextInt is uniform
     * @throws NullPointerException if engine or random is null
     */
    public RandomMachineStrategy(GameEngine engine, RandomGenerator random) {
        this.engine = Objects.requireNonNull(engine, "engine");
        this.random = Objects.requireNonNull(random, "random");
    }

    /**
     * Uses exactly one bounded random draw, one index per distinct outcome.
     * @param state runtime board
     * @return representative move for the selected outcome, or empty if blocked/won
     * @throws NullPointerException if state is null
     */
    @Override
    public Optional<Move> selectMove(GameState state) {
        var moves = engine.getPossibleMoves(state);
        if (moves.isEmpty()) { return Optional.empty(); }
        return Optional.of(moves.get(random.nextInt(moves.size())));
    }
}
