package com.rushhour.strategy;

import com.rushhour.game.GameState;
import com.rushhour.model.Move;
import java.util.Optional;

/** Strategy contract for choosing a legal move without mutating the board. */
@FunctionalInterface
public interface MoveSelectionStrategy {
    /**
     * Chooses a move from the current state's legal successors.
     * @param state runtime board
     * @return selected move, or empty if no move exists or human input is cancelled/exhausted
     */
    Optional<Move> selectMove(GameState state);
}
