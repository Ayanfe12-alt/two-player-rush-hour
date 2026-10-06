package com.rushhour.game;

import com.rushhour.model.Move;
import com.rushhour.model.PlayerType;
import com.rushhour.strategy.HumanStrategy;
import java.util.Objects;
import java.util.Optional;

/** Human Player A; move validity remains the engine's responsibility. */
public final class HumanPlayer implements Player {
    /** Injected move-selection behavior for this player. */
    private final HumanStrategy strategy;

    /**
     * Injects the human input strategy.
     * @param strategy input selection adapter
     * @throws NullPointerException if strategy is null
     */
    public HumanPlayer(HumanStrategy strategy) { this.strategy = Objects.requireNonNull(strategy, "strategy"); }

    /**
     * Returns Player A.
     * @return Player A
     */
    @Override
    public PlayerType type() { return PlayerType.A; }

    /**
     * Delegates human input selection.
     * @param state current board
     * @return request, or empty for cancellation/EOF
     */
    @Override
    public Optional<Move> selectMove(GameState state) { return strategy.selectMove(state); }
}
