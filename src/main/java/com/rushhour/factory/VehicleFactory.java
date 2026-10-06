package com.rushhour.factory;

import java.util.Objects;
import com.rushhour.model.Orientation;
import com.rushhour.model.Vehicle;
import com.rushhour.model.VehicleType;

/** Factory for validated new placements and editor replacements. */
public final class VehicleFactory {
    /** Prevents instantiation of the stateless factory. */
    private VehicleFactory() { }

    /**
     * Creates a placement; Board checks fit, uniqueness and collisions on insertion.
     * @param id case-sensitive vehicle identifier
     * @param row anchor row
     * @param column anchor column
     * @param length occupied cell count
     * @param orientation immutable axis
     * @param type role
     * @return intrinsically valid immutable vehicle
     * @throws IllegalArgumentException if identifier, position or length is invalid
     * @throws NullPointerException if a reference attribute is null
     */
    public static Vehicle create(String id, int row, int column, int length,
                                 Orientation orientation, VehicleType type) {
        return new Vehicle(id, row, column, length, orientation, type);
    }

    /**
     * Creates a repositioned value while preserving identity, length, axis and role.
     *  This is an editor placement operation, not a gameplay move or path check.
     * @param original original placement
     * @param row new anchor row
     * @param column new anchor column
     * @return immutable replacement to validate through Board.replaceVehicle
     * @throws IllegalArgumentException if an anchor coordinate is negative
     * @throws NullPointerException if original is null
     */
    public static Vehicle reposition(Vehicle original, int row, int column) {
        Objects.requireNonNull(original, "original");
        return create(original.id(), row, column, original.length(), original.orientation(), original.type());
    }

    /**
     * Creates an editor replacement preserving identity; all other attributes may change.
     * @param original original placement
     * @param row new row
     * @param column new column
     * @param length new positive length
     * @param orientation replacement axis
     * @param type replacement role
     * @return replacement to validate through Board.replaceVehicle
     * @throws IllegalArgumentException if position or length is invalid
     * @throws NullPointerException if original, orientation or type is null
     */
    public static Vehicle replacement(Vehicle original, int row, int column, int length,
                                      Orientation orientation, VehicleType type) {
        Objects.requireNonNull(original, "original");
        return create(original.id(), row, column, length, orientation, type);
    }
}
