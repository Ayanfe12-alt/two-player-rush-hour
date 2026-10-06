package com.rushhour.editor;

import com.rushhour.database.BoardRepository;
import com.rushhour.factory.VehicleFactory;
import com.rushhour.model.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Objects;

/** Owns the current immutable draft; assignment occurs only after validation succeeds. */
public final class BoardEditor {
    private Board draft;

    /**
     * Starts editing a valid layout without requiring completeness.
     * @param initial initial draft or playable board
     */
    public BoardEditor(Board initial) { draft = Objects.requireNonNull(initial, "initial").asDraft(); }

    /** @return safe immutable current draft */
    public Board snapshot() { return draft; }

    /** @return completely validated playable layout, or throws for an incomplete draft */
    public Board playableBoard() { return draft.asPlayable(); }

    /**
     * Replaces the draft with an already validated immutable layout.
     * @param board loaded layout
     */
    public void replaceBoard(Board board) { draft = Objects.requireNonNull(board, "board").asDraft(); }

    /**
     * Adds a placement atomically.
     * @param vehicle candidate vehicle
     */
    public void addVehicle(Vehicle vehicle) { draft = draft.withVehicle(vehicle); }

    /**
     * Removes an existing vehicle atomically.
     * @param id identifier
     */
    public void removeVehicle(String id) { draft = draft.withoutVehicle(id); }

    /**
     * Changes final placement, not a gameplay swept path.
     * @param id identifier
     * @param row new anchor row
     * @param column new anchor column
     */
    public void changePosition(String id, int row, int column) { draft = draft.repositionVehicle(id, row, column); }

    /**
     * Replaces a vehicle with a new fixed length and validates the candidate.
     * @param id identifier
     * @param length positive cell count
     */
    public void setLength(String id, int length) {
        var v = draft.vehicle(id);
        draft = draft.replaceVehicle(VehicleFactory.replacement(v, v.row(), v.column(), length, v.orientation(), v.type()));
    }

    /**
     * Replaces rather than mutates a vehicle's immutable orientation.
     * @param id identifier
     * @param orientation replacement axis
     */
    public void setOrientation(String id, Orientation orientation) {
        var v = draft.vehicle(id);
        draft = draft.replaceVehicle(VehicleFactory.replacement(v, v.row(), v.column(), v.length(), orientation, v.type()));
    }

    /**
     * Assigns one hero atomically, demoting its previous vehicle to NORMAL.
     * Existing exits must remain compatible; remove/reconfigure one first if needed.
     * @param player hero owner
     * @param id replacement hero identifier
     */
    public void assignHero(PlayerType player, String id) {
        Objects.requireNonNull(player, "player");
        draft.vehicle(id);
        var role = player == PlayerType.A ? VehicleType.HERO_A : VehicleType.HERO_B;
        var vehicles = new ArrayList<Vehicle>();
        for (var v : draft.vehicles().values()) {
            var type = v.id().equals(id) ? role : v.type() == role ? VehicleType.NORMAL : v.type();
            vehicles.add(VehicleFactory.replacement(v, v.row(), v.column(), v.length(), v.orientation(), type));
        }
        draft = Board.draft(draft.rows(), draft.columns(), vehicles, draft.exits().values());
    }

    /**
     * Configures a compatible assigned boundary exit atomically.
     * @param exit assigned opening
     */
    public void setExit(Exit exit) { draft = draft.withExit(exit); }

    /**
     * Clears an assignment to allow an intermediate editor orientation/lane change.
     * @param player exit owner
     */
    public void clearExit(PlayerType player) { draft = draft.withoutExit(player); }

    /**
     * Saves the current draft as a new record, without mutating it on success or failure.
     * @param repository persistence abstraction
     * @param name display name
     * @return new record id
     * @throws SQLException if saving fails
     */
    public long save(BoardRepository repository, String name) throws SQLException {
        return Objects.requireNonNull(repository, "repository").save(name, draft);
    }
}
