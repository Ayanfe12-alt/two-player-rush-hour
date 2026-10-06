package com.rushhour.game;

import static org.junit.jupiter.api.Assertions.*;
import static com.rushhour.model.Orientation.*;
import static com.rushhour.model.VehicleType.*;

import com.rushhour.factory.VehicleFactory;
import com.rushhour.model.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Business rules tested by examples and an independent step-by-step oracle. */
class GameEngineTest {
    private final GameEngine engine = new GameEngine();

    /**
     * Creates a neutral placement fixture.
     * @param id case-sensitive fixture vehicle identifier
     * @param row zero-based anchor or expected resulting row for this case
     * @param col zero-based anchor column or expected column displacement for this case
     * @param length vehicle cell count under validation
     * @param axis vehicle axis for this movement case
     * @return immutable neutral fixture vehicle
     */
    private Vehicle normal(String id, int row, int col, int length, Orientation axis) {
        return VehicleFactory.create(id, row, col, length, axis, NORMAL);
    }

    /**
     * Creates a board with isolated heroes and supplied neutral placements.
     * @param extras additional neutral vehicles placed in the fixture
     * @return playable immutable movement fixture
     */
    private GameState state(Vehicle... extras) {
        var vehicles = new ArrayList<>(List.of(
                VehicleFactory.create("A", 0, 0, 2, HORIZONTAL, HERO_A),
                VehicleFactory.create("B", 5, 6, 2, HORIZONTAL, HERO_B)));
        vehicles.addAll(List.of(extras));
        return GameState.start(Board.playable(6, 8, vehicles, List.of(
                new Exit(PlayerType.A, Exit.Side.RIGHT, 0), new Exit(PlayerType.B, Exit.Side.LEFT, 5))));
    }

    /**
     * Creates an assigned hero fixture for any side and either owner.
     * @param owner hero owner whose exit is being exercised
     * @param side assigned boundary side
     * @return fixture with the selected hero aligned to the requested exit
     */
    private GameState exiting(PlayerType owner, Exit.Side side) {
        var axis = side.orientation();
        var targetType = owner == PlayerType.A ? HERO_A : HERO_B;
        var otherType = owner == PlayerType.A ? HERO_B : HERO_A;
        var otherOwner = owner == PlayerType.A ? PlayerType.B : PlayerType.A;
        return GameState.start(Board.playable(6, 6, List.of(
                VehicleFactory.create("target", 2, 2, 2, axis, targetType),
                VehicleFactory.create("other", 5, 0, 2, HORIZONTAL, otherType)),
                List.of(new Exit(owner, side, 2), new Exit(otherOwner, Exit.Side.RIGHT, 5))));
    }

    /**
     * Both axes support unit and long slides in both directions.
     * @param axis vehicle axis for this movement case
     * @param direction requested slide direction
     * @param distance requested slide distance in cells
     * @param row zero-based anchor or expected resulting row for this case
     * @param col zero-based anchor column or expected column displacement for this case
     */
    @ParameterizedTest
    @CsvSource({"HORIZONTAL,LEFT,1,2,1", "HORIZONTAL,RIGHT,4,2,6",
            "VERTICAL,UP,2,0,2", "VERTICAL,DOWN,2,4,2"})
    void slidesPreserveDefinitionAndUpdateOccupancy(Orientation axis, Direction direction,
                                                  int distance, int row, int col) {
        var old = state(normal("X", 2, 2, 2, axis));
        var move = new Move("X", direction, distance);
        assertTrue(engine.isValidMove(old, move));
        var next = engine.moveVehicle(old, move);
        var v = next.vehicle("X");
        assertEquals(row, v.row());
        assertEquals(col, v.column());
        assertEquals(2, v.length());
        assertEquals(axis, v.orientation());
        assertEquals(NORMAL, v.type());
        assertEquals("X", next.occupantAt(row, col).orElseThrow().id());
        assertEquals(2, old.vehicle("X").row());
        assertEquals(2, old.vehicle("X").column());
    }

    /**
     * Vehicles cannot change axis, even when destination cells are empty.
     * @param axis vehicle axis for this movement case
     * @param direction requested slide direction
     */
    @ParameterizedTest
    @CsvSource({"HORIZONTAL,UP", "HORIZONTAL,DOWN", "VERTICAL,LEFT", "VERTICAL,RIGHT"})
    void perpendicularSlidesAreRejected(Orientation axis, Direction direction) {
        var old = state(normal("X", 2, 2, 2, axis));
        var request = new Move("X", direction, 1);
        assertFalse(engine.isValidMove(old, request));
        assertThrows(IllegalArgumentException.class, () -> engine.moveVehicle(old, request));
        assertEquals(axis, old.vehicle("X").orientation());
    }

    /**
     * Every swept cell is checked even when a far destination is clear.
     * @param axis vehicle axis for this movement case
     * @param direction requested slide direction
     * @param row zero-based anchor or expected resulting row for this case
     * @param col zero-based anchor column or expected column displacement for this case
     * @param blockerRow blocking vehicle anchor row
     * @param blockerCol blocking vehicle anchor column
     * @param distance requested slide distance in cells
     */
    @ParameterizedTest
    @CsvSource({"HORIZONTAL,RIGHT,2,0,2,3,4", "HORIZONTAL,LEFT,2,6,2,4,4",
            "VERTICAL,DOWN,0,3,3,3,4", "VERTICAL,UP,4,3,2,3,4"})
    void intermediateBlockerPreventsJump(Orientation axis, Direction direction, int row, int col,
                                        int blockerRow, int blockerCol, int distance) {
        var original = state(normal("X", row, col, 2, axis), normal("Z", blockerRow, blockerCol, 1, HORIZONTAL));
        var before = original.render();
        var move = new Move("X", direction, distance);
        int destinationRow = row + direction.rowDelta() * distance;
        int destinationCol = col + direction.columnDelta() * distance;
        assertTrue(original.occupantAt(destinationRow, destinationCol).isEmpty());
        assertFalse(engine.isValidMove(original, move));
        assertThrows(IllegalArgumentException.class, () -> engine.moveVehicle(original, move));
        assertEquals(before, original.render());
    }

    /** A blocker at the destination rejects overlap as well as a longer jump. */
    @Test
    void destinationCollisionIsRejected() {
        var source = state(normal("X", 2, 1, 2, HORIZONTAL), normal("Z", 2, 4, 2, VERTICAL));
        assertTrue(engine.isValidMove(source, new Move("X", Direction.RIGHT, 1)));
        assertFalse(engine.isValidMove(source, new Move("X", Direction.RIGHT, 2)));
        assertFalse(engine.isValidMove(source, new Move("X", Direction.RIGHT, 4)));
    }

    /**
     * Ordinary vehicles may end at a boundary but cannot cross it.
     * @param axis vehicle axis for this movement case
     * @param direction requested slide direction
     * @param legalDistance furthest legal in-board slide
     */
    @ParameterizedTest
    @CsvSource({"HORIZONTAL,LEFT,2", "HORIZONTAL,RIGHT,4", "VERTICAL,UP,2", "VERTICAL,DOWN,2"})
    void neutralsStayInsideAllBoundaries(Orientation axis, Direction direction, int legalDistance) {
        var source = state(normal("X", 2, 2, 2, axis));
        assertTrue(engine.isValidMove(source, new Move("X", direction, legalDistance)));
        assertFalse(engine.isValidMove(source, new Move("X", direction, legalDistance + 1)));
        assertFalse(engine.isValidMove(source, new Move("X", direction, Integer.MAX_VALUE)));
    }

    /** Invalid raw requests return false; invalid immutable Move construction is also rejected. */
    @Test
    void malformedRequestsAndUnknownIdentifiersAreRejected() {
        var source = state();
        assertFalse(engine.isValidMove(source, "A", Direction.RIGHT, 0));
        assertFalse(engine.isValidMove(source, "A", Direction.RIGHT, -1));
        assertFalse(engine.isValidMove(source, "A", null, 1));
        assertFalse(engine.isValidMove(source, null, Direction.RIGHT, 1));
        assertFalse(engine.isValidMove(source, "unknown", Direction.RIGHT, 1));
        assertFalse(engine.isValidMove(source, "A B", Direction.RIGHT, 1));
        assertFalse(engine.isValidMove(source, (Move) null));
        assertThrows(IllegalArgumentException.class, () -> engine.moveVehicle(source, new Move("unknown", Direction.RIGHT, 1)));
        assertThrows(IllegalArgumentException.class, () -> engine.moveVehicle(source, null));
        assertThrows(IllegalArgumentException.class, () -> new Move("A", Direction.RIGHT, 0));
        assertThrows(IllegalArgumentException.class, () -> new Move("A", Direction.RIGHT, -2));
    }

    /**
     * Complete departure alone wins on each boundary, for both heroes.
     * @param owner hero owner whose exit is being exercised
     * @param side assigned boundary side
     */
    @ParameterizedTest
    @CsvSource({"A,LEFT", "A,RIGHT", "A,TOP", "A,BOTTOM",
            "B,LEFT", "B,RIGHT", "B,TOP", "B,BOTTOM"})
    void partialExitDoesNotWinAndFullExitAwardsOwner(PlayerType owner, Exit.Side side) {
        var source = exiting(owner, side);
        Direction direction = Direction.valueOf(side == Exit.Side.TOP ? "UP" : side == Exit.Side.BOTTOM ? "DOWN" : side.name());
        var edge = engine.moveVehicle(source, new Move("target", direction, 2));
        assertTrue(engine.checkWinner(edge).isEmpty());
        var partial = engine.moveVehicle(edge, new Move("target", direction, 1));
        assertTrue(engine.checkWinner(partial).isEmpty());
        long visibleCells = 0;
        for (int r = 0; r < partial.rows(); r++) {
            for (int c = 0; c < partial.columns(); c++) {
                if (partial.occupantAt(r, c).filter(v -> v.id().equals("target")).isPresent()) { visibleCells++; }
            }
        }
        assertEquals(1, visibleCells);
        var won = engine.moveVehicle(partial, new Move("target", direction, 1));
        assertEquals(owner, engine.checkWinner(won).orElseThrow());
        assertEquals(won, engine.moveVehicle(source, new Move("target", direction, 4)));
        assertEquals(won.hashCode(), engine.moveVehicle(edge, new Move("target", direction, 2)).hashCode());
        assertFalse(engine.isValidMove(source, new Move("target", direction, 5)));
        assertTrue(engine.getPossibleMoves(won).isEmpty());
        assertTrue(engine.getPossibleStates(won).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> engine.moveVehicle(won, new Move("other", Direction.RIGHT, 1)));
    }

    /**
     * Partially exited heroes may retreat inside along their immutable axis.
     * @param side assigned boundary side
     */
    @ParameterizedTest
    @EnumSource(Exit.Side.class)
    void partialHeroCanReturnThroughItsOwnOpening(Exit.Side side) {
        var source = exiting(PlayerType.A, side);
        var out = switch (side) { case LEFT -> Direction.LEFT; case RIGHT -> Direction.RIGHT;
            case TOP -> Direction.UP; case BOTTOM -> Direction.DOWN; };
        var back = switch (out) { case LEFT -> Direction.RIGHT; case RIGHT -> Direction.LEFT;
            case UP -> Direction.DOWN; case DOWN -> Direction.UP; };
        var partial = engine.moveVehicle(source, new Move("target", out, 3));
        assertEquals(source, engine.moveVehicle(partial, new Move("target", back, 3)));
        assertFalse(engine.isValidMove(partial, new Move("target", back, 6)));
    }

    /**
     * The assigned lane blocks crossing the opposite side for every hero axis.
     * @param side assigned boundary side
     */
    @ParameterizedTest
    @EnumSource(Exit.Side.class)
    void wrongBoundaryDoesNotExitOrWin(Exit.Side side) {
        var source = exiting(PlayerType.A, side);
        var wrong = switch (side) { case LEFT -> Direction.RIGHT; case RIGHT -> Direction.LEFT;
            case TOP -> Direction.DOWN; case BOTTOM -> Direction.UP; };
        assertTrue(engine.isValidMove(source, new Move("target", wrong, 2)));
        assertFalse(engine.isValidMove(source, new Move("target", wrong, 3)));
        assertTrue(engine.checkWinner(source).isEmpty());
    }

    /** Neither the opponent's hero nor a neutral can borrow another hero's opening. */
    @Test
    void exitAssignmentIsNotShared() {
        var initial = Board.playable(4, 6, List.of(
                VehicleFactory.create("A", 0, 0, 2, HORIZONTAL, HERO_A),
                VehicleFactory.create("B", 0, 4, 2, HORIZONTAL, HERO_B),
                normal("X", 2, 0, 2, HORIZONTAL)),
                List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 0), new Exit(PlayerType.B, Exit.Side.LEFT, 0)));
        var source = GameState.start(initial);
        assertFalse(engine.isValidMove(source, new Move("B", Direction.RIGHT, 1)));
        assertFalse(engine.isValidMove(source, new Move("A", Direction.LEFT, 1)));
        assertFalse(engine.isValidMove(source, new Move("X", Direction.LEFT, 1)));
    }

    /** Heroes also check intermediate obstacles on winning slides. */
    @Test
    void blockedHeroCannotJumpToWinningExit() {
        var source = state(normal("X", 0, 4, 2, VERTICAL));
        assertFalse(engine.isValidMove(source, new Move("A", Direction.RIGHT, 8)));
        assertTrue(engine.checkWinner(source).isEmpty());
        assertTrue(engine.getPossibleMoves(source).stream().noneMatch(m -> m.vehicleId().equals("A") && m.distance() > 2));
    }

    /** Visible parts of a partially exited hero continue blocking other vehicles. */
    @Test
    void partialExitStillOccupiesItsRemainingCells() {
        var source = state(normal("X", 1, 7, 2, VERTICAL));
        var partial = engine.moveVehicle(source, new Move("A", Direction.RIGHT, 7));
        assertEquals("A", partial.occupantAt(0, 7).orElseThrow().id());
        assertFalse(engine.isValidMove(partial, new Move("X", Direction.UP, 1)));
    }

    /** Actor identity is not a movement restriction: moving the opponent hero awards its owner. */
    @Test
    void movingOpponentsHeroAwardsExitingHero() {
        // Player A's eventual UI may request B; the engine has no actor filter.
        var source = state();
        var byHuman = engine.moveVehicle(source, new Move("B", Direction.LEFT, 8));
        assertEquals(PlayerType.B, engine.checkWinner(byHuman).orElseThrow());
        // Player B's strategy may likewise request A.
        var byMachine = engine.moveVehicle(source, new Move("A", Direction.RIGHT, 8));
        assertEquals(PlayerType.A, engine.checkWinner(byMachine).orElseThrow());
    }

    /** Hand-enumerated moves include all distances and exactly one win per exiting hero. */
    @Test
    void exhaustiveGenerationMatchesExactExpectedMoves() {
        var source = catalogFixture();
        var expected = Set.of(new Move("A", Direction.RIGHT, 1), new Move("A", Direction.RIGHT, 2),
                new Move("A", Direction.RIGHT, 3), new Move("A", Direction.RIGHT, 4),
                new Move("B", Direction.UP, 1), new Move("B", Direction.DOWN, 1),
                new Move("B", Direction.DOWN, 2), new Move("B", Direction.DOWN, 3),
                new Move("C", Direction.RIGHT, 1), new Move("C", Direction.RIGHT, 2));
        assertEquals(expected, new HashSet<>(engine.getPossibleMoves(source)));
        var successors = engine.getPossibleStates(source);
        assertEquals(10, successors.size());
        assertEquals(successors.size(), new HashSet<>(successors).size());
        assertEquals(1, successors.stream().filter(s -> engine.checkWinner(s).equals(java.util.Optional.of(PlayerType.A))).count());
        assertEquals(1, successors.stream().filter(s -> engine.checkWinner(s).equals(java.util.Optional.of(PlayerType.B))).count());
    }

    /**
     * Creates a small catalog with cross-axis blockers and both exit directions.
     * @return independently specified fixture with both blocked and movable vehicles
     */
    private GameState catalogFixture() {
        return GameState.start(Board.playable(4, 5, List.of(
                VehicleFactory.create("A", 0, 1, 2, HORIZONTAL, HERO_A),
                VehicleFactory.create("B", 1, 4, 2, VERTICAL, HERO_B),
                normal("C", 2, 0, 2, HORIZONTAL), normal("D", 0, 0, 2, VERTICAL)),
                List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 0), new Exit(PlayerType.B, Exit.Side.BOTTOM, 4))));
    }

    /** Checks all requests against an independently stepped full-footprint oracle. */
    @Test
    void generationAgreesWithIndependentOracleIncludingPartialStates() {
        var catalog = new ArrayList<GameState>();
        catalog.add(catalogFixture());
        catalog.add(state(normal("X", 2, 2, 3, HORIZONTAL)));
        for (Exit.Side side : Exit.Side.values()) {
            var initial = exiting(PlayerType.A, side);
            catalog.add(initial);
            catalog.addAll(engine.getPossibleStates(initial));
        }
        for (var source : catalog) {
            var expected = new HashSet<Move>();
            for (String id : source.vehicles().keySet()) {
                for (Direction dir : Direction.values()) {
                    for (int distance = 1; distance <= Math.max(source.rows(), source.columns()) + 3; distance++) {
                        var move = new Move(id, dir, distance);
                        boolean oracle = oracleAccepts(source, move);
                        assertEquals(oracle, engine.isValidMove(source, move), () -> source.render() + move);
                        if (oracle) { expected.add(move); }
                    }
                }
            }
            var moves = engine.getPossibleMoves(source);
            var states = engine.getPossibleStates(source);
            assertEquals(expected, new HashSet<>(moves));
            assertEquals(moves.size(), states.size());
            assertEquals(states.size(), new HashSet<>(states).size());
            for (int index = 0; index < moves.size(); index++) {
                assertEquals(engine.moveVehicle(source, moves.get(index)), states.get(index));
            }
        }
    }

    /**
     * Independently checks every occupied footprint after every unit step.
     * @param state immutable current game snapshot
     * @param move requested or observed slide
     * @return whether independent cell-by-cell simulation accepts the move
     */
    private boolean oracleAccepts(GameState state, Move move) {
        for (var placement : state.vehicles().values()) {
            if (placement.type().owner().isPresent()) {
                if (placement.row() + (placement.orientation() == VERTICAL ? placement.length() : 1) <= 0
                        || placement.column() + (placement.orientation() == HORIZONTAL ? placement.length() : 1) <= 0
                        || placement.row() >= state.rows() || placement.column() >= state.columns()) { return false; }
            }
        }
        var v = state.vehicle(move.vehicleId());
        if (move.direction().orientation() != v.orientation()) { return false; }
        var exit = v.type().owner().map(state.exits()::get).orElse(null);
        for (int step = 1; step <= move.distance(); step++) {
            long row = v.row() + (long) step * move.direction().rowDelta();
            long col = v.column() + (long) step * move.direction().columnDelta();
            if (row < -(long) v.length() || col < -(long) v.length() || row > state.rows() || col > state.columns()) { return false; }
            for (int cell = 0; cell < v.length(); cell++) {
                long r = row + (v.orientation() == VERTICAL ? cell : 0);
                long c = col + (v.orientation() == HORIZONTAL ? cell : 0);
                if (r < 0 || r >= state.rows() || c < 0 || c >= state.columns()) {
                    var crossed = r < 0 ? Exit.Side.TOP : r >= state.rows() ? Exit.Side.BOTTOM
                            : c < 0 ? Exit.Side.LEFT : Exit.Side.RIGHT;
                    if (exit == null || exit.side() != crossed) { return false; }
                } else if (state.occupantAt((int) r, (int) c).filter(other -> !other.id().equals(v.id())).isPresent()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Fully blocked boards produce no moves without being declared a winner. */
    @Test
    void noMovesOnBlockedBoard() {
        var source = GameState.start(Board.playable(2, 3, List.of(
                VehicleFactory.create("A", 0, 0, 2, HORIZONTAL, HERO_A), normal("X", 0, 2, 1, VERTICAL),
                VehicleFactory.create("B", 1, 0, 2, HORIZONTAL, HERO_B), normal("Y", 1, 2, 1, VERTICAL)),
                List.of(new Exit(PlayerType.A, Exit.Side.RIGHT, 0), new Exit(PlayerType.B, Exit.Side.RIGHT, 1))));
        assertTrue(engine.getPossibleMoves(source).isEmpty());
        assertTrue(engine.getPossibleStates(source).isEmpty());
        assertTrue(engine.checkWinner(source).isEmpty());
    }

    /** Sibling states and the source retain independent occupancy and immutable collections. */
    @Test
    void generationPreservesSourceAndIndependentSnapshots() {
        var source = state(normal("X", 2, 2, 2, HORIZONTAL));
        var snapshot = source.snapshot();
        var before = source.render();
        var moves = engine.getPossibleMoves(source);
        var results = engine.getPossibleStates(source);
        assertEquals(before, snapshot.render());
        assertThrows(UnsupportedOperationException.class, () -> moves.clear());
        assertThrows(UnsupportedOperationException.class, () -> results.clear());
        assertThrows(UnsupportedOperationException.class, () -> results.get(0).vehicles().clear());
        assertThrows(UnsupportedOperationException.class, () -> results.get(0).exits().clear());
        var left = engine.moveVehicle(source, new Move("X", Direction.LEFT, 2));
        var right = engine.moveVehicle(source, new Move("X", Direction.RIGHT, 4));
        assertTrue(left.occupantAt(2, 6).isEmpty());
        assertEquals("X", right.occupantAt(2, 6).orElseThrow().id());
        assertEquals(2, source.vehicle("X").column());
        assertEquals(before, source.render());
        assertEquals(results, engine.getPossibleStates(source));
    }

    /** Runtime construction cannot weaken the editor's layout checks. */
    @Test
    void startingStateRequiresPlayableLayout() {
        assertThrows(IllegalArgumentException.class, () -> GameState.start(Board.draft(6, 8, List.of(), List.of())));
        assertThrows(NullPointerException.class, () -> GameState.start(null));
        assertThrows(IllegalArgumentException.class, () -> state().occupantAt(-1, 0));
    }
}
