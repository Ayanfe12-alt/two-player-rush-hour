# TXT Level Format

UTF-8 text files are used for external Rush Hour level definitions.

An optional leading BOM is supported.

Each record is written on its own line.

Coordinates are zero-based.

Blank lines and `#` comments are ignored, including comments placed at the end of a line.

Tokens are case-sensitive.

## Board Size

The first non-comment record defines the board dimensions:

```text
rows columns
```

Both values must be positive integers.

Example:

```text
6 12
```

This creates a board with:

- rows `0–5`
- columns `0–11`

## Vehicle Records

Vehicle records use the following syntax:

```text
vehicleId row column length H|V HERO_A|HERO_B|NORMAL
```

Example:

```text
A 1 1 2 H HERO_A
B 4 8 2 H HERO_B
C 2 3 2 V NORMAL
```

The vehicle anchor represents:

- the leftmost cell for a horizontal vehicle
- the topmost cell for a vertical vehicle

Supported orientation values are:

- `H` — horizontal
- `V` — vertical

Supported vehicle roles are:

- `HERO_A`
- `HERO_B`
- `NORMAL`

Vehicle identifiers may contain:

- letters
- digits
- underscores
- hyphens

`EXIT` is reserved as a record keyword and cannot be used as a vehicle identifier.

Vehicle length must be positive.

Vehicle identifiers must be unique.

Each Hero Car role must also be unique.

All vehicles must fit completely inside the initial board without overlapping another vehicle.

## Exit Records

Explicit exits use the following syntax:

```text
EXIT A|B LEFT|RIGHT|TOP|BOTTOM index
```

Example:

```text
EXIT A RIGHT 1
EXIT B LEFT 4
```

`LEFT` and `RIGHT` exits use a row index.

`TOP` and `BOTTOM` exits use a column index.

A Hero Car must have an orientation compatible with its exit:

- horizontal Hero Car → `LEFT` or `RIGHT`
- vertical Hero Car → `TOP` or `BOTTOM`

The Hero Car must also already occupy the same fixed lane as its exit.

Each Hero Car receives exactly one compatible exit.

Exit records may appear anywhere after the board-size header and may be interleaved with vehicle records.

## Legacy Files Without Exits

If a level contains no `EXIT` records, exits are automatically derived from the Hero Cars' fixed lanes.

| Hero | Horizontal | Vertical |
| --- | --- | --- |
| `HERO_A` | `RIGHT` at its row | `BOTTOM` at its column |
| `HERO_B` | `LEFT` at its row | `TOP` at its column |

Derived layouts still undergo complete playable-board validation.

The board must contain exactly one Hero Car for each player.

If any explicit `EXIT` record is present, then both Hero Car exits must be supplied.

Mixed explicit and automatically derived exits are not allowed.

## Default Level

`default.txt` matches `DefaultBoard.create()`.

The default level is:

```text
6 12
A 1 1 2 H HERO_A
B 4 8 2 H HERO_B
C 2 3 2 V NORMAL
D 2 7 3 H NORMAL
E 5 1 3 H NORMAL
EXIT A RIGHT 1
EXIT B LEFT 4
```

## Loading and Fallback

`BoardLoader.load(...)` performs strict TXT validation.

It throws `IOException` when the file cannot be loaded or contains invalid level data.

`BoardLoader.loadOrDefault(...)` is used by the application when fallback behavior is required.

The hardcoded default board is loaded when the requested TXT file is:

- missing
- unreadable
- malformed
- incomplete
- structurally invalid
- incompatible with the Rush Hour board rules

Invalid TXT data is never partially applied.

Database loading behaves differently.

A database error preserves the current board instead of replacing it with the hardcoded fallback.