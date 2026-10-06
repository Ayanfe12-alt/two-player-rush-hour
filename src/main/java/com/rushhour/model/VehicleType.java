package com.rushhour.model;

import java.util.Optional;

/** A vehicle's role, independent of which player moves it. */
public enum VehicleType {
    /** Human's hero. */
    HERO_A(PlayerType.A),
    /** Machine's hero. */
    HERO_B(PlayerType.B),
    /** Neutral obstacle with no owner or exit. */
    NORMAL(null);

    /** Hero owner, or null for the neutral role. */
    private final PlayerType owner;

    /**
     * Defines a role's hero owner.
     * @param owner hero owner, or null for a neutral vehicle
     */
    VehicleType(PlayerType owner) { this.owner = owner; }

    /**
     * Returns hero owner, or empty for a neutral vehicle.
     * @return hero owner, or empty for a neutral vehicle
     */
    public Optional<PlayerType> owner() { return Optional.ofNullable(owner); }
}
