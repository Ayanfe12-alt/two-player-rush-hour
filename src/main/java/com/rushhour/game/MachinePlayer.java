package com.rushhour.game;

import com.rushhour.model.Move;
import com.rushhour.model.PlayerType;
import com.rushhour.strategy.MoveSelectionStrategy;
import java.util.Objects;
import java.util.Optional;

/** Machine Player B; production wiring supplies the uniform random strategy. */
public final class MachinePlayer implements Player {
    /** Injected move-selection behavior for this player. */
    private final MoveSelectionStrategy strategy;

    /**
     * Injects move selection, allowing deterministic controller tests.
     * @param strategy machine selection strategy
     * @throws NullPointerException if strategy is null
     */
    public MachinePlayer(MoveSelectionStrategy strategy) { this.strategy = Objects.requireNonNull(strategy, "strategy"); }

    /**
     * Returns Player B.
     * @return Player B
     */
    @Override
    public PlayerType type() { return PlayerType.B; }

    /**
     * Delegates machine selection.
     * @param state current board
     * @return legal request, or empty if no legal successor exists
     */
    @Override
    public Optional<Move> selectMove(GameState state) { return strategy.selectMove(state); }
}
