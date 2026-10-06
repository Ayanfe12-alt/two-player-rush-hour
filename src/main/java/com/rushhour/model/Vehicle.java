package com.rushhour.model;

import java.util.Objects;

/**
 * Immutable vehicle placement. Board construction validates dimensions and collisions.
 * Identity, length, orientation, role and coordinates have no mutators.
 * @param id case-sensitive identifier containing letters, digits, underscores or hyphens
 * @param row zero-based top/left anchor row
 * @param column zero-based top/left anchor column
 * @param length positive number of occupied cells
 * @param orientation immutable axis
 * @param type hero or neutral role
 */
public record Vehicle(String id, int row, int column, int length,
                      Orientation orientation, VehicleType type) {
    /**
     * Validates intrinsic vehicle attributes; board-specific validation is separate.
     * @param id vehicle identifier
     * @param row anchor row
     * @param column anchor column
     * @param length occupied cell count
     * @param orientation vehicle axis
     * @param type vehicle role
     * @throws IllegalArgumentException if identity, length or position is invalid
     * @throws NullPointerException if any reference attribute is null
     */
    public Vehicle {
        validateId(id);
        Objects.requireNonNull(orientation, "orientation");
        Objects.requireNonNull(type, "type");
        if (length <= 0) { throw new IllegalArgumentException("Vehicle length must be positive"); }
        if (row < 0 || column < 0) {
            throw new IllegalArgumentException("Vehicle anchor must be nonnegative");
        }
    }

    /**
     * Checks the identifier grammar shared by placements and move requests.
     * @param id case-sensitive vehicle identifier
     * @throws IllegalArgumentException if the identifier is invalid
     * @throws NullPointerException if the identifier is null
     */
    static void validateId(String id) {
        Objects.requireNonNull(id, "id");
        if (!id.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Vehicle id must contain letters, digits, underscores or hyphens");
        }
    }
}
