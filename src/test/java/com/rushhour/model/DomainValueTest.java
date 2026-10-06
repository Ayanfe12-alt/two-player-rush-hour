package com.rushhour.model;

import static org.junit.jupiter.api.Assertions.*;
import com.rushhour.factory.VehicleFactory;
import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Intrinsic value validation and factory contracts, independent of any board. */
class DomainValueTest {
    /**
     * Rejects identifiers unsuitable for unambiguous console tokens.
     * @param id case-sensitive fixture vehicle identifier
     */
    @ParameterizedTest
    @ValueSource(strings = {"", " ", "A B", " A", ".", "A\nB"})
    void identifiersMustBeUnambiguous(String id) {
        assertThrows(IllegalArgumentException.class, () -> VehicleFactory.create(id, 0, 0, 2,
                Orientation.HORIZONTAL, VehicleType.NORMAL));
        assertThrows(IllegalArgumentException.class, () -> new Move(id, Direction.RIGHT, 1));
    }

    /**
     * Rejects zero and negative vehicle lengths.
     * @param length vehicle cell count under validation
     */
    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void lengthMustBePositive(int length) {
        assertThrows(IllegalArgumentException.class, () -> new Vehicle("X", 0, 0, length,
                Orientation.HORIZONTAL, VehicleType.NORMAL));
    }

    /**
     * Initial vehicle anchors cannot be negative.
     * @param row zero-based anchor or expected resulting row for this case
     * @param column zero-based anchor or expected resulting column for this case
     */
    @ParameterizedTest
    @CsvSource({"-1,0", "0,-1"})
    void positionMustBeNonnegative(int row, int column) {
        assertThrows(IllegalArgumentException.class, () -> VehicleFactory.create("X", row, column, 2,
                Orientation.HORIZONTAL, VehicleType.NORMAL));
    }

    /** Null identity, orientation and role are invalid even via direct construction. */
    @Test
    void vehicleReferencesAreRequired() {
        assertThrows(NullPointerException.class, () -> new Vehicle(null, 0, 0, 2, Orientation.HORIZONTAL, VehicleType.NORMAL));
        assertThrows(NullPointerException.class, () -> new Vehicle("X", 0, 0, 2, null, VehicleType.NORMAL));
        assertThrows(NullPointerException.class, () -> new Vehicle("X", 0, 0, 2, Orientation.HORIZONTAL, null));
    }

    /** Factory repositioning keeps identity, length, orientation and hero ownership intact. */
    @Test
    void factoryRepositionPreservesFixedAttributes() {
        var original = VehicleFactory.create("hero-A_1", 0, 0, 3, Orientation.HORIZONTAL, VehicleType.HERO_A);
        var replacement = VehicleFactory.reposition(original, 2, 4);
        assertNotSame(original, replacement);
        assertEquals(original.id(), replacement.id());
        assertEquals(original.length(), replacement.length());
        assertEquals(original.orientation(), replacement.orientation());
        assertEquals(original.type(), replacement.type());
        assertEquals(0, original.row());
        assertEquals(2, replacement.row());
        assertEquals(4, replacement.column());
    }

    /** The value class has no mutable instance field or setter API. */
    @Test
    void vehicleCannotBeMutatedInPlace() {
        assertTrue(Vehicle.class.isRecord());
        for (var field : Vehicle.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) { assertTrue(Modifier.isFinal(field.getModifiers())); }
        }
        assertTrue(java.util.Arrays.stream(Vehicle.class.getMethods()).noneMatch(m -> m.getName().startsWith("set")));
    }

    /**
     * Move requests reject zero or negative distances.
     * @param distance requested slide distance in cells
     */
    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void moveDistanceMustBePositive(int distance) {
        assertThrows(IllegalArgumentException.class, () -> new Move("A", Direction.LEFT, distance));
    }

    /** Moves carry values only and require a direction. */
    @Test
    void moveRequestRetainsValues() {
        var move = new Move("A", Direction.RIGHT, 4);
        assertEquals("A", move.vehicleId());
        assertEquals(Direction.RIGHT, move.direction());
        assertEquals(4, move.distance());
        assertEquals(move, new Move("A", Direction.RIGHT, 4));
        assertThrows(NullPointerException.class, () -> new Move("A", null, 1));
    }

    /**
     * Direction vectors and axes follow screen coordinates.
     * @param direction requested slide direction
     * @param axis vehicle axis for this movement case
     * @param row zero-based anchor or expected resulting row for this case
     * @param col zero-based anchor column or expected column displacement for this case
     */
    @ParameterizedTest
    @CsvSource({"UP,VERTICAL,-1,0", "DOWN,VERTICAL,1,0", "LEFT,HORIZONTAL,0,-1", "RIGHT,HORIZONTAL,0,1"})
    void directionDefinesCorrectAxisAndDelta(Direction direction, Orientation axis, int row, int col) {
        assertEquals(axis, direction.orientation());
        assertEquals(row, direction.rowDelta());
        assertEquals(col, direction.columnDelta());
    }

    /** Hero roles identify owners while neutral vehicles have none. */
    @Test
    void ownershipFollowsHeroRole() {
        assertEquals(PlayerType.A, VehicleType.HERO_A.owner().orElseThrow());
        assertEquals(PlayerType.B, VehicleType.HERO_B.owner().orElseThrow());
        assertTrue(VehicleType.NORMAL.owner().isEmpty());
    }

    /** Exit values reject missing assignments, missing sides and negative indices. */
    @Test
    void exitAttributesAreValidated() {
        assertThrows(NullPointerException.class, () -> new Exit(null, Exit.Side.LEFT, 0));
        assertThrows(NullPointerException.class, () -> new Exit(PlayerType.A, null, 0));
        assertThrows(IllegalArgumentException.class, () -> new Exit(PlayerType.A, Exit.Side.LEFT, -1));
        assertEquals(new Exit(PlayerType.B, Exit.Side.TOP, 3), new Exit(PlayerType.B, Exit.Side.TOP, 3));
    }
}
