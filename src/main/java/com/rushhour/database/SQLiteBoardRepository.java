package com.rushhour.database;

import com.rushhour.factory.VehicleFactory;
import com.rushhour.model.*;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;

/** SQLite Repository using per-operation connections, prepared SQL and transactions. */
public final class SQLiteBoardRepository implements BoardRepository {
    /** SQLite JDBC URL; each operation opens and closes its own connection. */
    private final String url;

    /**
     * Stores the file location; connections/schema initialization are deferred to operations.
     * @param file local SQLite file; its parent directory must already exist
     * @throws NullPointerException if file is null
     */
    public SQLiteBoardRepository(Path file) {
        url = "jdbc:sqlite:" + Objects.requireNonNull(file, "file").toAbsolutePath().normalize();
    }

    /**
     * Opens and configures a connection, closing it if schema initialization fails.
     * @return configured connection owned by the operation
     * @throws SQLException if open/configuration fails
     */
    private Connection open() throws SQLException {
        var connection = DriverManager.getConnection(url);
        try (var sql = connection.createStatement()) {
            sql.execute("PRAGMA foreign_keys = ON");
            sql.execute("PRAGMA busy_timeout = 5000");
            sql.execute("CREATE TABLE IF NOT EXISTS boards (id INTEGER PRIMARY KEY, name TEXT NOT NULL, "
                    + "rows INTEGER NOT NULL CHECK(rows>0), columns INTEGER NOT NULL CHECK(columns>0), "
                    + "playable INTEGER NOT NULL CHECK(playable IN (0,1)))");
            sql.execute("CREATE TABLE IF NOT EXISTS vehicles (board_id INTEGER NOT NULL REFERENCES boards(id) ON DELETE CASCADE, "
                    + "vehicle_name TEXT NOT NULL, row INTEGER NOT NULL CHECK(row>=0), column INTEGER NOT NULL CHECK(column>=0), "
                    + "length INTEGER NOT NULL CHECK(length>0), orientation TEXT NOT NULL CHECK(orientation IN ('HORIZONTAL','VERTICAL')), "
                    + "vehicle_type TEXT NOT NULL CHECK(vehicle_type IN ('HERO_A','HERO_B','NORMAL')), PRIMARY KEY(board_id,vehicle_name))");
            sql.execute("CREATE TABLE IF NOT EXISTS exits (board_id INTEGER NOT NULL REFERENCES boards(id) ON DELETE CASCADE, "
                    + "hero_type TEXT NOT NULL CHECK(hero_type IN ('A','B')), side TEXT NOT NULL CHECK(side IN ('LEFT','RIGHT','TOP','BOTTOM')), "
                    + "boundary_index INTEGER NOT NULL CHECK(boundary_index>=0), PRIMARY KEY(board_id,hero_type), "
                    + "UNIQUE(board_id,side,boundary_index))");
            return connection;
        } catch (SQLException failure) {
            try { connection.close(); } catch (SQLException close) { failure.addSuppressed(close); }
            throw failure;
        }
    }

    /**
     * Inserts one new board and all child rows atomically, retaining draft/playable mode.
     * @param name nonblank display name
     * @param board validated immutable layout
     * @return new identifier
     * @throws SQLException if the transaction fails
     * @throws IllegalArgumentException if name is null or blank
     * @throws NullPointerException if board is null
     */
    @Override
    public long save(String name, Board board) throws SQLException {
        Objects.requireNonNull(board, "board");
        if (name == null || name.isBlank()) { throw new IllegalArgumentException("Board name must not be blank"); }
        try (var connection = open()) {
            connection.setAutoCommit(false);
            try {
                long id;
                try (var insert = connection.prepareStatement("INSERT INTO boards(name,rows,columns,playable) VALUES(?,?,?,?) RETURNING id")) {
                    insert.setString(1, name.strip()); insert.setInt(2, board.rows()); insert.setInt(3, board.columns());
                    insert.setInt(4, board.isPlayable() ? 1 : 0);
                    try (var result = insert.executeQuery()) {
                        if (!result.next()) { throw new SQLException("No board id returned"); }
                        id = result.getLong(1);
                    }
                }
                try (var insert = connection.prepareStatement("INSERT INTO vehicles(board_id,vehicle_name,row,column,length,orientation,vehicle_type) VALUES(?,?,?,?,?,?,?)")) {
                    for (var v : board.vehicles().values()) {
                        insert.setLong(1, id); insert.setString(2, v.id()); insert.setInt(3, v.row()); insert.setInt(4, v.column());
                        insert.setInt(5, v.length()); insert.setString(6, v.orientation().name()); insert.setString(7, v.type().name());
                        insert.addBatch();
                    }
                    insert.executeBatch();
                }
                try (var insert = connection.prepareStatement("INSERT INTO exits(board_id,hero_type,side,boundary_index) VALUES(?,?,?,?)")) {
                    for (var exit : board.exits().values()) {
                        insert.setLong(1, id); insert.setString(2, exit.player().name());
                        insert.setString(3, exit.side().name()); insert.setInt(4, exit.index()); insert.addBatch();
                    }
                    insert.executeBatch();
                }
                connection.commit();
                return id;
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
    }

    /**
     * Reconstructs and revalidates a board, never exposing corrupt rows as a layout.
     * @param id saved identifier
     * @return exact saved layout and mode, or empty
     * @throws SQLException if reading or validation fails
     */
    @Override
    public Optional<Board> load(long id) throws SQLException {
        try (var connection = open()) {
            connection.setAutoCommit(false);
            try {
                int rows;
                int columns;
                boolean playable;
                try (var select = connection.prepareStatement("SELECT rows,columns,playable FROM boards WHERE id=?")) {
                    select.setLong(1, id);
                    try (var result = select.executeQuery()) {
                        if (!result.next()) { connection.commit(); return Optional.empty(); }
                        rows = result.getInt(1); columns = result.getInt(2); playable = result.getBoolean(3);
                    }
                }
                var vehicles = new ArrayList<Vehicle>();
                try (var select = connection.prepareStatement("SELECT vehicle_name,row,column,length,orientation,vehicle_type FROM vehicles WHERE board_id=? ORDER BY vehicle_name")) {
                    select.setLong(1, id);
                    try (var result = select.executeQuery()) {
                        while (result.next()) {
                            vehicles.add(VehicleFactory.create(result.getString(1), result.getInt(2), result.getInt(3),
                                    result.getInt(4), Orientation.valueOf(result.getString(5)), VehicleType.valueOf(result.getString(6))));
                        }
                    }
                }
                var exits = new ArrayList<Exit>();
                try (var select = connection.prepareStatement("SELECT hero_type,side,boundary_index FROM exits WHERE board_id=? ORDER BY hero_type")) {
                    select.setLong(1, id);
                    try (var result = select.executeQuery()) {
                        while (result.next()) { exits.add(new Exit(PlayerType.valueOf(result.getString(1)),
                                Exit.Side.valueOf(result.getString(2)), result.getInt(3))); }
                    }
                }
                var board = playable ? Board.playable(rows, columns, vehicles, exits) : Board.draft(rows, columns, vehicles, exits);
                connection.commit();
                return Optional.of(board);
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                if (failure instanceof SQLException sql) { throw sql; }
                throw new SQLException("Stored board " + id + " is invalid: " + failure.getMessage(), failure);
            }
        }
    }

    /**
     * Lists all saved identifiers, including repeated names and incomplete drafts.
     * @return immutable ordered summaries
     * @throws SQLException if querying fails
     */
    @Override
    public List<SavedBoard> list() throws SQLException {
        try (var connection = open(); var select = connection.prepareStatement("SELECT id,name,rows,columns,playable FROM boards ORDER BY id");
             var result = select.executeQuery()) {
            var boards = new ArrayList<SavedBoard>();
            while (result.next()) { boards.add(new SavedBoard(result.getLong(1), result.getString(2),
                    result.getInt(3), result.getInt(4), result.getBoolean(5))); }
            return List.copyOf(boards);
        }
    }

    /**
     * Rolls back a failed operation while preserving its original exception.
     * @param connection active transaction
     * @param failure original failure
     */
    private static void rollback(Connection connection, Exception failure) {
        try { connection.rollback(); } catch (SQLException rollback) { failure.addSuppressed(rollback); }
    }
}
