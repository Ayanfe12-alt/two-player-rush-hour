# Immutable Domain Model

The domain model provides `Board`, `Vehicle`, `Move`, `Orientation`, `Direction`, `VehicleType`, `PlayerType`, `Exit` and `VehicleFactory`.

Records provide immutable vehicle, move and exit values. `Board` is a final class with a private validating constructor.

No setter, mutable vehicle reference or occupancy array is exposed.

## Validation and Ownership

Vehicle identity, length, orientation, role and anchor coordinates are immutable.

Identifiers are case-sensitive nonempty tokens containing ASCII letters, digits, underscores or hyphens.

Length must be positive. Initial vehicle anchors must be nonnegative.

Orientation and role cannot be null.

Direct record construction enforces the same intrinsic validation as `VehicleFactory`.

`Board` validates:

- positive dimensions
- full vehicle fit
- unique vehicle identifiers
- collision-free placement
- at most one Hero Car per player
- exit uniqueness
- exit boundary ranges
- Hero Car and exit compatibility

Placement validation uses subtraction when checking available space so very large lengths do not overflow integer arithmetic.

Occupancy is derived directly from immutable vehicle placements. There is no separate mutable grid that could become inconsistent with vehicle positions.

Collision checking compares the occupied row and column ranges of vehicles without allocating a board-sized occupancy array.

## Draft and Playable Boards

`Board.draft(rows, columns, vehicles, exits)` permits missing Hero Cars and exits.

An exit may exist before its Hero Car, but its boundary index must still be valid.

Once both a Hero Car and its assigned exit exist, their orientation and lane must be compatible:

- `LEFT` and `RIGHT` require a horizontal Hero Car in the exit row
- `TOP` and `BOTTOM` require a vertical Hero Car in the exit column

Two Hero Cars cannot use the same physical boundary opening.

Draft boards still reject:

- duplicate vehicle identifiers
- duplicate Hero Car roles
- collisions
- invalid placements
- incompatible Hero Car and exit combinations

`Board.playable(...)` and `asPlayable()` require:

- exactly one `HERO_A`
- exactly one `HERO_B`
- exactly one compatible assigned exit per player

A playable board represents a valid starting layout. It does not guarantee that the puzzle is solvable.

`isPlayable()` reports the board's validation mode.

A complete draft remains a draft until it is explicitly promoted with `asPlayable()`.

`asDraft()` returns a draft version that permits incomplete editor operations again.

## Immutability

Collections supplied to `Board` are copied during construction.

The board exposes unmodifiable maps.

Vehicle identifiers are stored in lexicographical order.

Exit assignments are stored in player order.

`snapshot()` safely returns the immutable board itself.

Every board update creates and validates a new board value.

The original board remains unchanged.

## Editor Updates and the Factory Pattern

Available board update operations include:

- `withVehicle` — inserts a new vehicle
- `replaceVehicle` — replaces an existing vehicle
- `repositionVehicle` — changes a vehicle's editor position
- `withoutVehicle` — removes a vehicle
- `withExit` — inserts or replaces a player's exit
- `withoutExit` — removes an exit

Every operation retains the board's current draft/playable mode.

A playable board cannot be updated in a way that removes required Hero Cars or exits.

Unknown vehicle identifiers are rejected.

`VehicleFactory` creates intrinsically valid `Vehicle` values.

Its `replacement` method allows editor changes to:

- position
- length
- orientation
- role

while preserving vehicle identity.

`Board` then performs contextual validation before accepting the replacement.

Changing a Hero Car's lane or orientation may require removing its old exit first, applying the vehicle change, and then assigning a new compatible exit.

Failed updates throw an exception and leave the original board unchanged.

Editor repositioning checks the final placement only. It does not simulate the swept movement path used during gameplay.

Example:

```java id="1z4myz"
var vehicle = VehicleFactory.create(
        "C",
        0,
        0,
        3,
        Orientation.HORIZONTAL,
        VehicleType.NORMAL
);

var initial = Board.draft(
        6,
        12,
        List.of(vehicle),
        List.of()
);

var snapshot = initial.snapshot();

var changed = initial.repositionVehicle("C", 2, 4);

// snapshot still contains C at (0, 0)
// changed contains C at (2, 4)
```

Invalid non-null values or layout conflicts throw `IllegalArgumentException`.

Missing required reference values throw `NullPointerException`.

`occupantAt(row, column)` rejects coordinates outside the board and returns `Optional.empty()` when the requested cell is empty.

## Rendering and Equality

`render()` and `toString()` include:

- board dimensions
- draft/playable mode
- zero-based row and column labels
- complete vehicle identifiers
- dots for empty cells
- assigned exits

Columns are padded according to the longest identifier or coordinate.

Vehicle and exit ordering is deterministic.

The rendering uses stable line endings and is independent of caller insertion order.

Board equality and hash code include:

- dimensions
- vehicle placements
- exits
- validation mode

## Runtime Relationship

`Move` validates only the structure of a move request:

- vehicle identifier
- non-null direction
- positive distance

A `Move` object is not proof that a gameplay move is legal.

`Direction` provides:

- compatible orientation
- row delta
- column delta

`VehicleType` identifies whether a vehicle is:

- `HERO_A`
- `HERO_B`
- `NORMAL`

Hero roles identify the owner of the Hero Car. Normal vehicles have no owner.

Player A represents the Human player and Player B represents the Machine player.

Either player may still move any vehicle.

Gameplay uses `GameState` and `GameEngine` for:

- path validation
- collision checking during movement
- exit traversal
- partial Hero Car exits
- full departure
- successor generation
- winner detection

`GameState` starts from a playable `Board` and stores immutable runtime placements.

Runtime placements may use signed coordinates while a Hero Car is partially outside the board.

Gameplay transitions are validated through `GameEngine`.

See `GAME_RULES.md` for detailed runtime movement and victory behavior.