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

5. Movement beyond