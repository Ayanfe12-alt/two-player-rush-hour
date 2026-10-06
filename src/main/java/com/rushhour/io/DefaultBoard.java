package com.rushhour.io;

import com.rushhour.factory.VehicleFactory;
import com.rushhour.model.*;
import java.util.List;

/** Introductory playable 6-by-12 layout matching levels/default.txt and the loader fallback. */
public final class DefaultBoard {
    /** Prevents instantiation of the layout provider. */
    private DefaultBoard() { }

    /**
     * Returns a validated fresh immutable starting layout.
     * @return a validated fresh immutable starting layout
     */
    public static Board create() {
        return Board.playable(6, 12, List.of(
                VehicleFactory.create("A", 1, 1, 2, Orientation.HORIZONTAL, VehicleType.HERO_A),
                VehicleFactory.create("B", 4, 8, 2, Orientation.HORIZONTAL, VehicleType.HERO_B),
                VehicleFactory.create("C", 2, 3, 2, Orientation.VERTICAL, VehicleType.NORMAL),
                VehicleFactory.create("D", 2, 7, 3, Orientation.HORIZONTAL, VehicleType.NORMAL),
                VehicleFactory.create("E", 5, 1, 3, Orientation.HORIZONTAL, VehicleType.NORMAL)),
                List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 1), new Exit(PlayerType.B, Exit.Side.LEFT, 4)));
    }
}
