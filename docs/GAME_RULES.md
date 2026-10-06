# Runtime rules and move selection

Stage 3 implements GameEngine, GameState, MoveSelectionStrategy and
RandomMachineStrategy. Board continues to represent fully contained editor
layouts. Runtime snapshots support signed hero anchors outside the board.

## API

```java
var state = GameState.start(playableBoard);
var engine = new GameEngine();
var requested = new Move("A", Direction.RIGHT, 3);
if (engine.isValidMove(state, requested)) {
    var next = engine.moveVehicle(state, requested);
    var winner = engine.checkWinner(next); // Optional<PlayerType>
}
var moves = engine.getPossibleMoves(state);   // List<Move>
var states = engine.getPossibleStates(state); // List<GameState>, same ordering
MoveSelectionStrategy machine = new RandomMachineStrategy(engine, new Random(123));
var chosen = machine.selectMove(state);       // Optional<Move>
```

`GameState.start` requires an explicitly playable Board. Current placements are
available through `vehicle(id)` and the unmodifiable `vehicles()` map. Their
identity, length, role and orientation never change during a game. Coordinates
are signed longs, allowing left/top departure and safe arithmetic near integer
limits. No public API constructs a GameState from arbitrary runtime placements.
The package transition also revalidates the requested move, so validation cannot
be bypassed by another game-package client.

`isValidMove(state, move)` rejects null requests, unknown vehicles, wrong axes,
blocked paths, illegal boundary crossings, overshoot and moves after a win.
The raw overload `(state, id, direction, distance)` also returns false for null
direction, malformed identifiers and zero/negative distances. Move construction
itself rejects malformed requests. A null state is a programming error.
`moveVehicle` throws IllegalArgumentException on an illegal request, leaving the
original snapshot unchanged.

## Path and exit rules

A slide checks every newly traversed in-board cell from the leading edge through
the requested distance. It ignores the moving vehicle's own cells, allowing
short slides where old and new footprints overlap. It rejects jumping even if
the final placement would be clear. Normal vehicles remain entirely in bounds.

A hero can cross only its assigned side in its compatible fixed lane. Neutral
vehicles and the other hero cannot borrow that opening. Neither actor nor turn
ownership restricts vehicle selection; the later controller chooses when to call
the engine, not which player's vehicles the engine permits.

Partially departed heroes retain their actual signed anchors. Only their
remaining visible cells block the board. They can continue exiting or retreat
through the same opening. Touching the exit or leaving only part of the vehicle
outside does not win. Once the entire hero leaves, `checkWinner` returns that
hero's owner, even when the opponent moved it. An entirely exited vehicle remains
in the snapshot at the exact full-departure anchor so its identity and winner
remain explicit. Moves after a win are rejected.

Legal distances stop at exact complete departure (`anchor = -length` on LEFT/TOP;
`anchor = boundary size` on RIGHT/BOTTOM). Greater distances are invalid rather
than duplicate terminal outcomes. Positive one-cell distances continue to the
first obstruction, including every unobstructed longer move.

## Enumeration and randomness

The engine orders vehicles lexicographically, directions by Direction enum order
(UP, DOWN, LEFT, RIGHT), and distances ascending. A LinkedHashMap keyed by full
GameState values ensures one representative move for each distinct resulting
state. Lists are unmodifiable; every state is independently immutable. Equality
depends on current dimensions, definitions, anchors and exits, not move history.

RandomMachineStrategy draws exactly one `random.nextInt(numberOfDistinctStates)`
and returns the move with that outcome's index. Uniform bounded RNG selection
therefore gives each distinct next state equal probability. There is no preference
for short moves, own vehicles, avoiding opponent wins or tactical scoring.
No random value is consumed for an empty successor set. This includes blocked
positions and already-won games, so the later controller must check the winner
before interpreting an empty move list as a draw.

## Verification

Tests cover both axes/directions, swept-path blockers, boundaries, immutable
snapshots, partial/full exit and retreat on all four sides, both hero owners,
opponent-hero wins, exact move catalogs, unique outcomes and an independent
full-footprint oracle. The oracle steps each vehicle one cell at a time and
examines every occupied cell at every step, including partial and terminal states.

Randomness tests inject each possible bounded index and verify a one-to-one
mapping to all distinct successors with exactly one draw at the correct bound.
Equal seeds reproduce equal move sequences. There are no probabilistic frequency
thresholds or flaky statistical assertions.

Stage 4 integrates HumanStrategy, alternating turns, menu/input, forced pass/draw
control and JUL events. Human input cancellation/EOF returns an empty request,
which Game treats as cancellation rather than a voluntary pass. Game only passes
when the engine reports no legal moves. Stage 5 adds validated editing and
save/load operations; GameState remains separate from saved starting layouts.
