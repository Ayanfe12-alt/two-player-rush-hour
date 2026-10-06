# Immutable domain model

Stage 2 provides Board, Vehicle, Move, Orientation, Direction, VehicleType,
PlayerType, Exit and VehicleFactory. Records provide immutable vehicle, move
and exit values; Board is a final class with a private validating constructor.
No setter, mutable vehicle reference or occupancy array is exposed.

## Validation and ownership

Vehicle identity, length, orientation, role and anchor coordinates are immutable.
Identifiers are case-sensitive nonempty tokens of ASCII letters, digits,
underscores or hyphens. Length is positive; anchors for these editor layouts are
nonnegative. Orientation and role cannot be null. Direct record construction
enforces the same intrinsic validation as VehicleFactory.

Board validates positive dimensions, full vehicle fit, identifier uniqueness,
overlap, at most one hero per player, exit uniqueness, boundary ranges and
compatibility. Fit checks use subtraction to avoid overflow. Occupancy is derived
on query from the immutable placements, so position and occupancy cannot diverge.
Collision validation compares occupied intervals without allocating a grid.

`Board.draft(rows, columns, vehicles, exits)` permits missing heroes and exits.
An exit may exist before its hero, but must be in range. Once both are present,
the orientation and fixed lane must match. LEFT/RIGHT require a horizontal hero
in the exit row; TOP/BOTTOM require a vertical hero in the exit column.
Two heroes cannot share the same physical opening. Drafts still reject duplicate
hero roles, duplicates, collisions and invalid placements.

`Board.playable(...)` and `asPlayable()` require exactly one HERO_A, one HERO_B
and one compatible assigned exit per player. This means a valid initial layout,
not a guarantee that the puzzle is solvable. It does not start or simulate a game.
`isPlayable()` reports the declared validation mode; even a complete draft must
be promoted explicitly. `asDraft()` permits incomplete editor operations again.

Collections are copied on construction and exposed as unmodifiable maps.
Vehicles iterate lexicographically by identifier; exits iterate A then B.
`snapshot()` safely returns the immutable board itself. Subsequent updates
produce separate board values, leaving the retained snapshot unchanged.

## Editor updates and the Factory pattern

- `withVehicle` inserts a new identifier; it rejects duplicate identifiers.
- `replaceVehicle` replaces an existing identifier and validates the whole board.
- `repositionVehicle` uses VehicleFactory.reposition to preserve fixed attributes.
- `withoutVehicle` removes an existing vehicle and revalidates completeness.
- `withExit` inserts or replaces one player's exit; `withoutExit` removes it.
- Every operation retains draft/playable mode. A playable update cannot remove a
  required hero or exit. Unknown vehicle identifiers are rejected.

VehicleFactory creates intrinsically valid values. Its `replacement` operation
allows editor changes of length, axis and role while preserving identity; Board
performs contextual validation when accepting the replacement. Changing a hero's
lane or axis may require an intermediate draft with its old exit removed.
Failed updates throw and leave the original value untouched. No placement method
checks a slide's swept path; repositioning is specifically an editor operation.

```java
var vehicle = VehicleFactory.create("C", 0, 0, 3,
        Orientation.HORIZONTAL, VehicleType.NORMAL);
var initial = Board.draft(6, 12, List.of(vehicle), List.of());
var snapshot = initial.snapshot();
var changed = initial.repositionVehicle("C", 2, 4);
// snapshot still has C at (0, 0); changed has C at (2, 4).
```

Invalid non-null values or layout conflicts throw IllegalArgumentException;
missing required references throw NullPointerException. `occupantAt` rejects
coordinates outside the board and returns Optional.empty for an empty cell.

## Rendering and equality

`render()` and `toString()` include dimensions/mode, zero-based row and column
labels, full vehicle identifiers, dots for empty cells and assigned exit records.
Columns are padded to the longest identifier or coordinate. Ordering and LF
line endings are fixed, independent of insertion order, OS or locale.
Board equality/hash code include dimensions, placements, exits and mode.

## Stage boundary

Move validates identifier, non-null direction and positive distance only; it is
a request, not a validated legal slide. Direction supplies its axis and unit
row/column deltas. VehicleType identifies a hero's owner; neutral vehicles have
no owner. Player A is Human and B is Machine, irrespective of who moves a hero.

Stage 3 adds GameState and GameEngine for gameplay path checks, random selection,
partial/full departure and victory. Board/Vehicle retain the strict editor rules.
GameState starts from a playable Board and provides immutable runtime Placement
values with current signed anchors. The only transition path revalidates a Move
through GameEngine; there is no public insertion of runtime placements.
See `GAME_RULES.md` for runtime API and selection behavior.
