# Runtime Rules and Move Selection

`GameEngine` and `GameState` implement the runtime movement, exit, winner and successor-state rules.

`Board` continues to represent fully contained editor layouts, while runtime `GameState` snapshots allow signed Hero Car coordinates during partial exit traversal.

## API

```java id="r2s83n"
var state = GameState.start(playableBoard);
var engine = new GameEngine();

var requested = new Move("A", Direction.RIGHT, 3);

if (engine.isValidMove(state, requested)) {
    var next = engine.moveVehicle(state, requested);
    var winner = engine.checkWinner(next); // Optional<PlayerType>
}

var moves = engine.getPossibleMoves(state);   // List<Move>
var states = engine.getPossibleStates(state); // List<GameState>

MoveSelectionStrategy machine =
        new RandomMachineStrategy(engine, new Random(123));

var chosen = machine.selectMove(state);       // Optional<Move>
```

`GameState.start(...)` requires an explicitly playable `Board`.

Current runtime placements are available through:

- `vehicle(id)`
- the unmodifiable `vehicles()` map

Vehicle identity, length, role and orientation do not change during a game.

Runtime coordinates use signed `long` values. This allows Hero Cars to move partly outside the board through LEFT or TOP exits without losing their exact position.

There is no public API for inserting arbitrary runtime placements into a `GameState`.

Every runtime transition is validated before a new state is created.

## Move Validation

`isValidMove(state, move)` rejects:

- null move requests
- unknown vehicle identifiers
- movement on the wrong axis
- blocked paths
- illegal boundary crossings
- excessive exit movement
- moves after the game has already been won

The raw overload:

```java id="1bk2as"
isValidMove(state, vehicleId, direction, distance)
```

also returns `false` for malformed values such as:

- null direction
- invalid vehicle identifier
- zero distance
- negative distance

`Move` construction itself also rejects malformed move values.

A null `GameState` is treated as a programming error.

`moveVehicle(...)` throws `IllegalArgumentException` if the requested move is illegal.

The original immutable state is never modified.

## Path Rules

A vehicle may move only along its immutable orientation.

For every move, the engine checks each newly traversed in-board cell.

This ensures that vehicles cannot:

- jump over another vehicle
- overlap another vehicle
- move through an occupied cell

A moving vehicle may overlap its own previous footprint during a short slide because those cells belong to the same vehicle.

Normal vehicles must remain completely inside the board.

## Hero Car Exit Rules

A Hero Car may cross only its assigned exit.

The exit must match:

- the Hero Car's orientation
- the Hero Car's fixed lane
- the correct boundary side

Normal vehicles cannot use Hero Car exits.

The other Hero Car cannot use another player's exit.

Either player may move either Hero Car. The movement engine does not restrict vehicles by the player taking the turn.

## Partial Exit

A Hero Car may move partly outside the board through its assigned exit.

Its actual signed anchor is retained in the `GameState`.

Only the visible cells that remain inside the board continue to occupy board positions.

These visible cells can still block other vehicles.

A partially exited Hero Car may:

- continue moving outward
- retreat back through its assigned exit

Simply touching the exit or moving only part of the Hero Car outside does not produce a win.

## Victory

Victory occurs only when the entire Hero Car has crossed its assigned exit.

`checkWinner(...)` returns the owner of the Hero Car that completely exited.

This is true even when the opponent performed the winning move.

After a winner exists:

- further moves are invalid
- legal successor lists are empty

The completely exited Hero Car remains represented in the final immutable game state so its identity and winning position remain available.

## Maximum Exit Distance

Exit movement stops at exact complete departure.

For LEFT and TOP exits, complete departure occurs when the Hero Car's anchor reaches:

```text id="9mk67s"
-length
```

For RIGHT and BOTTOM exits, complete departure occurs when the anchor reaches the corresponding board dimension.

Movement farther than complete departure is invalid.

This prevents multiple different out-of-board positions from representing the same victory.

## Legal Move Enumeration

`GameEngine` can generate:

```java id="i78m62"
getPossibleMoves(state)
```

and:

```java id="l2cg2z"
getPossibleStates(state)
```

The engine considers:

1. vehicles in lexicographical identifier order
2. directions in `Direction` enum order:
    - `UP`
    - `DOWN`
    - `LEFT`
    - `RIGHT`
3. distances in ascending order

Only directions compatible with the vehicle orientation are considered.

For each direction, legal distances are generated until the first illegal distance is reached.

Because a blocker prevents every longer move along the same path, enumeration stops at that point.

## Distinct Successor States

Successors are stored using a `LinkedHashMap<GameState, Move>`.

The `GameState` is used as the key.

This ensures that only one representative move exists for each distinct resulting state.

The returned move and state lists are unmodifiable.

Every generated state is immutable.

`GameState` equality depends on:

- board dimensions
- vehicle definitions
- current vehicle coordinates
- assigned exits

Move history is not part of state equality.

## Machine Selection

`RandomMachineStrategy` receives:

- `GameEngine`
- `RandomGenerator`

It first obtains the distinct legal successor moves.

If no legal successor exists, it returns:

```java id="yj3dg0"
Optional.empty()
```

Otherwise it performs exactly one bounded random selection:

```java id="w29r57"
random.nextInt(numberOfDistinctStates)
```

Each distinct successor therefore has the same probability of being selected.

The machine does not apply tactical scoring.

It has no preference for:

- shorter moves
- longer moves
- its own Hero Car
- normal vehicles
- avoiding an opponent victory

Because either player may move any vehicle, the random machine may legally move Human A's Hero Car.

If that move causes Hero A to exit completely, Human A wins.

## Turn Control

`Game` controls turn order separately from `GameEngine`.

Human A starts each game.

After every valid move:

1. the new immutable state is created
2. victory is checked immediately
3. if there is no winner, the active player changes

Invalid Human moves do not consume the Human player's turn.

Human cancellation or end-of-input stops the session rather than creating a pass.

A forced pass occurs only when the engine reports that no legal moves exist.

Two consecutive forced passes produce a draw.

Because both players may move every vehicle, both players normally share the same legal move set.

## Testing

Runtime tests cover:

- horizontal movement
- vertical movement
- movement in both directions
- one-cell and long slides
- intermediate blockers
- destination collisions
- illegal rotations
- normal vehicle boundary restrictions
- all four exit sides
- both Hero Car owners
- partial exit
- full departure
- retreat after partial exit
- wrong exit rejection
- opponent Hero Car movement
- winner ownership
- exhaustive legal move generation
- distinct successor states
- immutable runtime snapshots
- blocked boards

An independent test oracle also simulates movement one cell at a time and checks every occupied footprint.

This provides a separate comparison against `GameEngine.isValidMove(...)`.

Random machine tests control every possible bounded random index and verify that each index maps to exactly one distinct legal successor.

Seeded random generators are also used to verify reproducible legal selections without relying on statistical probability thresholds.