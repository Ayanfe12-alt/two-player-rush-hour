package com.rushhour.strategy;

import com.rushhour.game.GameState;
import com.rushhour.model.Move;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** Strategy adapter for injected human input, independent of console streams. */
public final class HumanStrategy implements MoveSelectionStrategy {
    private final Function<GameState, Optional<Move>> input;

    /**
     * Injects the input callback; empty denotes return-to-menu or exhausted input.
     * @param input human move reader
     */
    public HumanStrategy(Function<GameState, Optional<Move>> input) {
        this.input = Objects.requireNonNull(input, "input");
    }

    /**
     * Obtains a request; engine validation and retry are controlled by Game.
     * @param state current board
     * @return input request, or empty for cancellation/EOF
     */
    @Override
    public Optional<Move> selectMove(GameState state) {
        return Objects.requireNonNull(input.apply(Objects.requireNonNull(state, "state")), "input result");
    }
}
