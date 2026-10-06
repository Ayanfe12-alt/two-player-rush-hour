package com.rushhour.strategy;

import com.rushhour.game.GameState;
import com.rushhour.model.Move;
import java.util.Optional;

/** Strategy contract for choosing a legal move without mutating the board. */
@FunctionalInterface
public interface MoveSelectionStrategy {
    /**
     * Obtains one move request without changing the current state. Game validates
     * human requests and retries illegal input; a machine implementation must
     * choose a legal successor or return empty only when blocked or terminal.
     * @param state runtime board
     * @return selected move, or empty if no move exists or human input is cancelled/exhausted
     */
    Optional<Move> selectMove(GameState state);
}
