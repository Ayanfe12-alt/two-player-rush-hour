package com.rushhour.strategy;

import com.rushhour.game.GameState;
import com.rushhour.model.Move;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** Strategy adapter for injected human input, independent of console streams. */
public final class HumanStrategy implements MoveSelectionStrategy {
    /** Injected request reader; empty means cancellation or exhausted human input. */
    private final Function<GameState, Optional<Move>> input;

    /**
     * Injects the input callback; empty denotes return-to-menu or exhausted input.
     * @param input human move reader
     * @throws NullPointerException if input is null
     */
    public HumanStrategy(Function<GameState, Optional<Move>> input) {
        this.input = Objects.requireNonNull(input, "input");
    }

    /**
     * Obtains a request; engine validation and retry are controlled by Game.
     * @param state current board
     * @return input request, or empty for cancellation/EOF
     * @throws NullPointerException if state or the callback result is null
     */
    @Override
    public Optional<Move> selectMove(GameState state) {
        return Objects.requireNonNull(input.apply(Objects.requireNonNull(state, "state")), "input result");
    }
}
