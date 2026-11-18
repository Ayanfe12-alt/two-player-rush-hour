# Rule and Input Assumptions

This document records the technical assumptions used by the Rush Hour implementation.

## Coordinates

1. Coordinates are zero-based.

   `(row, column)` starts at `(0, 0)` in the upper-left corner.

2. Rows increase downward and columns increase to the right.

3. A 6 × 12 board therefore uses:

    - rows `0–5`
    - columns `0–11`

4. Vehicle position represents:

    - the leftmost cell for a horizontal vehicle
    - the topmost cell for a vertical vehicle

5. Console input, TXT level files and SQLite persistence use the same coordinate system.

## Exits

1. Each exit has:

    - a player assignment
    - a boundary side
    - a boundary index

2. Supported boundary sides are:

    - `LEFT`
    - `RIGHT`
    - `TOP`
    - `BOTTOM`

3. `LEFT` and `RIGHT` exits use a row index.

4. `TOP` and `BOTTOM` exits use a column index.

5. Exit indices must be inside the corresponding board boundary.

6. Each Hero Car has its own assigned exit.

7. The Hero Car orientation must be compatible with the exit:

    - horizontal for `LEFT` or `RIGHT`
    - vertical for `TOP` or `BOTTOM`

8. The Hero Car must already be in the same fixed lane as its exit because vehicles cannot change lanes during gameplay.

9. The two Hero Cars must use distinct physical boundary openings.

## Vehicle Movement

1. Vehicles may move only along their fixed orientation.

2. Vehicles cannot rotate during gameplay.

3. A move may cover any positive number of cells.

4. Every traversed in-board cell must be empty.

5. Vehicles cannot:

    - jump over another vehicle
    - overlap another vehicle
    - move outside the board through an unassigned boundary

6. Normal vehicles always remain completely inside the board.

7. Only the assigned Hero Car may move through its own exit.

8. The other Hero Car and normal vehicles cannot use that exit.

## Hero Car Exits and Victory

1. A Hero Car may move partially outside the board through its assigned exit.

2. Any visible portion of a partially exited Hero Car still occupies board cells and can block other vehicles.

3. A partially exited Hero Car may move back inside through the same exit.

4. Victory occurs only when the entire Hero Car has left the board.

5. Movement beyond complete departure is not allowed.

6. This gives one final winning position for each exit rather than multiple equivalent positions outside the board.

## Players and Turns

1. Human Player A always starts.

2. Machine Player B plays second.

3. Either player may move any vehicle.

4. Vehicle ownership does not restrict who may move it.

5. Victory belongs to the owner of the Hero Car that completely exits, regardless of which player performed the move.

6. Invalid Human input does not consume the turn.

7. Returning to the menu is not treated as a pass.

## No Legal Moves

1. If no legal moves exist, the active player passes.

2. Two consecutive forced passes produce a draw.

3. Because both players may move every vehicle, both players have the same legal move set.

4. No repetition-based draw rule or turn-limit draw is used.

## Board Editing

1. Board dimensions must be positive.

2. Vehicle length must be positive.

3. Vehicle length is typically 2 or 3 cells, but the implementation allows other positive lengths if they fit the board.

4. Every vehicle on an edited or newly loaded board must be completely inside the board.

5. Draft boards may temporarily lack Hero Cars or exits.

6. A game may start only when the board contains:

    - exactly one `HERO_A`
    - exactly one `HERO_B`
    - one compatible exit for each Hero Car

7. Vehicle orientation is immutable in each `Vehicle` value.

8. Changing a vehicle's orientation in the editor creates a replacement `Vehicle`.

9. Every edit validates the complete candidate board before replacing the current draft.

10. If validation fails, the previous board remains unchanged.

## Vehicle Identifiers

Vehicle identifiers are case-sensitive and may contain:

- ASCII letters
- digits
- underscores
- hyphens

Empty cells are displayed using a dot (`.`).

## Machine Selection

`RandomMachineStrategy` selects uniformly from the distinct legal next game states.

Each generated move contains:

- vehicle identifier
- direction
- distance

The random generator is injected so machine behavior can be tested reproducibly.

## TXT Level Files

TXT levels use a line-based format.

Vehicle format:

```text
vehicleId row column length H|V HERO_A|HERO_B|NORMAL
```

Exit format:

```text
EXIT A|B LEFT|RIGHT|TOP|BOTTOM index
```

If no `EXIT` records are present, default exits are derived from the Hero Car orientation and lane:

- Hero A:
    - horizontal → `RIGHT`
    - vertical → `BOTTOM`
- Hero B:
    - horizontal → `LEFT`
    - vertical → `TOP`

If any explicit exit is supplied, both Hero Car exits must be supplied.

Invalid, incomplete, missing or unreadable level files use the hardcoded default board.

See `levels/README.md` for the level format.

## SQLite Persistence

Saved database records represent board layouts, not suspended games.

Saved data includes:

- board dimensions
- vehicle identifiers
- vehicle positions
- vehicle lengths
- vehicle orientations
- vehicle roles
- assigned exits
- draft/playable mode

Saving always creates a new record.

Repeated names are allowed and do not overwrite previous records.

Draft boards may be saved even when they are not complete enough to start a game.

Loaded database boards return to the editor as drafts before gameplay.