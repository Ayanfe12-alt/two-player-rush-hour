package com.rushhour.game;

import com.rushhour.model.Move;
import com.rushhour.model.PlayerType;
import java.util.Optional;

/** A player delegates selection to a strategy; ownership does not restrict vehicles. */
public interface Player {
    /**
     * Returns fixed player identity.
     * @return fixed player identity
     */
    PlayerType type();

    /**
     * Requests a move without changing the state.
     * @param state current runtime board
     * @return move request, or empty when human input is cancelled/exhausted
     */
    Optional<Move> selectMove(GameState state);
}
