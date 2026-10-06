package com.rushhour.model;

import java.util.Objects;

/**
 * A move request, not proof of a legal move. The later engine checks axis and path.
 * @param vehicleId case-sensitive vehicle identifier
 * @param direction direction of travel
 * @param distance positive number of cells
 */
public record Move(String vehicleId, Direction direction, int distance) {
    /**
     * Validates a structurally well-formed request without applying it.
     * @param vehicleId vehicle identifier
     * @param direction direction of travel
     * @param distance positive cell count
     * @throws IllegalArgumentException if the identifier or distance is invalid
     * @throws NullPointerException if identifier or direction is null
     */
    public Move {
        Vehicle.validateId(vehicleId);
        Objects.requireNonNull(direction, "direction");
        if (distance <= 0) { throw new IllegalArgumentException("Move distance must be positive"); }
    }
}
