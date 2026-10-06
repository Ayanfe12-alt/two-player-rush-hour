package com.rushhour.model;

import java.util.Objects;

/**
 * Assigned opening on a board boundary. Its index is a row for LEFT/RIGHT and
 * a column for TOP/BOTTOM; Board checks its range and the hero's fixed lane.
 * @param player assigned hero owner
 * @param side boundary side
 * @param index zero-based boundary index
 */
public record Exit(PlayerType player, Side side, int index) {
    /** The four board boundaries. */
    public enum Side {
        /** Left boundary; horizontal hero required. */
        LEFT(Orientation.HORIZONTAL),
        /** Right boundary; horizontal hero required. */
        RIGHT(Orientation.HORIZONTAL),
        /** Top boundary; vertical hero required. */
        TOP(Orientation.VERTICAL),
        /** Bottom boundary; vertical hero required. */
        BOTTOM(Orientation.VERTICAL);

        /** Fixed axis compatible with this direction or boundary. */
        private final Orientation orientation;

        /**
         * Defines the axis that can cross the boundary.
         * @param orientation compatible vehicle axis
         */
        Side(Orientation orientation) { this.orientation = orientation; }

        /**
         * Returns compatible vehicle axis.
         * @return compatible vehicle axis
         */
        public Orientation orientation() { return orientation; }
    }

    /**
     * Validates assignment, side and nonnegative index.
     * @param player hero owner
     * @param side boundary side
     * @param index zero-based row or column
     * @throws IllegalArgumentException if index is negative
     * @throws NullPointerException if player or side is null
     */
    public Exit {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(side, "side");
        if (index < 0) { throw new IllegalArgumentException("Exit index must be nonnegative"); }
    }
}
