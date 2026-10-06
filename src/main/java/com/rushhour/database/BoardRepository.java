package com.rushhour.database;

import com.rushhour.model.Board;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Repository contract for immutable level layouts, including incomplete drafts. */
public interface BoardRepository {
    /**
     * Creates a new record every time; an existing name is not overwritten.
     * @param name nonblank display name
     * @param board validated layout
     * @return new database identifier
     * @throws SQLException if saving fails
     * @throws IllegalArgumentException if name is null or blank
     * @throws NullPointerException if board is null
     */
    long save(String name, Board board) throws SQLException;

    /**
     * Loads a complete snapshot under a consistent read transaction.
     * @param id database identifier
     * @return saved layout, or empty when absent
     * @throws SQLException if storage or stored layout validation fails
     */
    Optional<Board> load(long id) throws SQLException;

    /**
     * Lists saved layouts in increasing identifier order.
     * @return unmodifiable selection summaries
     * @throws SQLException if listing fails
     */
    List<SavedBoard> list() throws SQLException;

    /**
     * Board selection summary.
     * @param id persistent identifier
     * @param name saved display name
     * @param rows row count
     * @param columns column count
     * @param playable saved validation mode
     */
    record SavedBoard(long id, String name, int rows, int columns, boolean playable) { }
}
