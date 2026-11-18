# Two-Player Rush Hour

A Java 17 command-line implementation of a two-player Rush Hour game.

Human Player A always starts. Machine Player B selects randomly and uniformly from the distinct legal next board states.

## Requirements

- JDK 17
- Maven 3.9+

SQLite does not need to be installed separately. The SQLite JDBC dependency is handled by Maven.

## Build and Run

Run the following commands from the directory containing `pom.xml`:

```bash
mvn clean test
mvn package
```

Run the application:

```bash
java -jar target/rushhour.jar
```

Optional arguments:

```bash
java -jar target/rushhour.jar <level-file> <database-file>
```

Example:

```bash
java -jar target/rushhour.jar levels/default.txt rushhour.db
```

If no arguments are supplied:

- Level file: `levels/default.txt`
- Database file: `rushhour.db`

JavaDoc can be generated with:

```bash
mvn javadoc:javadoc
```

## Main Menu

The application provides the following menu:

```text
1. Start Game
2. Edit Board
3. Load Board
4. Save Board
5. Exit
```

## Game Rules

The board is a rectangular grid using zero-based coordinates.

A vehicle has:

- an identifier
- a position
- a length
- a fixed orientation: horizontal or vertical
- a role: `HERO_A`, `HERO_B`, or `NORMAL`

Vehicles may move only along their fixed orientation.

A move may cover any positive number of consecutive empty cells.

Vehicles:

- cannot rotate
- cannot overlap
- cannot jump over another vehicle
- cannot leave the normal board boundaries

The only exception is a Hero Car leaving through its own assigned exit.

Each Hero Car has its own exit. The Hero Car must completely leave the board before victory is awarded.

Either player may move any vehicle.

Victory belongs to the owner of the Hero Car that exits, regardless of which player moved it.

Human Player A always takes the first turn.

Machine Player B selects uniformly at random from the distinct legal next board states.

If no legal moves exist, the players pass. Two consecutive forced passes produce a draw.

## Gameplay Input

Move format:

```text
vehicleId DIRECTION distance
```

Example:

```text
A RIGHT 2
```

Available directions:

```text
UP
DOWN
LEFT
RIGHT
```

Directions are case-insensitive.

Vehicle identifiers are case-sensitive.

Enter:

```text
MENU
```

during gameplay to return to the main menu.

Invalid input or an illegal move does not consume the Human player's turn.

## Board Editor

Choose option `2` from the main menu.

Supported commands:

```text
NEW rows columns

ADD id row column length H|V HERO_A|HERO_B|NORMAL

REMOVE id

POSITION id row column

LENGTH id length

ORIENTATION id H|V

HERO A|B id

EXIT A|B LEFT|RIGHT|TOP|BOTTOM index

CLEAR_EXIT A|B

SHOW

SAVE

DONE
```

The editor works with validated immutable board snapshots.

If an edit is invalid, the previous board remains unchanged.

Draft boards may be incomplete and can still be saved.

A game can start only when the board contains:

- exactly one Hero A
- exactly one Hero B
- one compatible exit for each Hero Car

## TXT Level Files

Levels can be loaded from external UTF-8 `.txt` files.

The first record defines the board dimensions:

```text
rows columns
```

Vehicle format:

```text
vehicleId row column length H|V HERO_A|HERO_B|NORMAL
```

Exit format:

```text
EXIT A|B LEFT|RIGHT|TOP|BOTTOM index
```

Example:

```text
3 5
A 0 1 2 H HERO_A
B 1 4 2 V HERO_B
EXIT A RIGHT 0
EXIT B BOTTOM 4
```

Blank lines and `#` comments are ignored.

If no exit records are supplied, legacy exits are derived from the Hero Car positions and orientations.

If the requested level file is missing, unreadable, or invalid, the program reports the problem and loads the hardcoded default board.

The supplied:

```text
levels/default.txt
```

matches the hardcoded `DefaultBoard`.

## SQLite Persistence

Boards can be stored in a local SQLite relational database.

The database contains separate tables for:

- boards
- vehicles
- exits

Every save creates a new database record. Existing records are not overwritten.

Saved boards retain:

- dimensions
- vehicle identifiers
- vehicle positions
- vehicle lengths
- vehicle orientations
- Hero roles
- exits
- draft/playable state

The implementation uses:

- JDBC
- prepared statements
- foreign keys
- transactions
- rollback on failure
- try-with-resources

Database failures do not modify the current editor board.

## Logging

The application uses `java.util.logging`.

Logging configuration is loaded from:

```text
src/main/resources/logging.properties
```

Logged events include:

- application start
- game start
- human moves
- machine moves
- invalid attempts
- passes
- wins
- draws
- cancellation
- game end

## Project Structure

The project separates responsibilities into the following packages:

```text
com.rushhour.model
com.rushhour.game
com.rushhour.strategy
com.rushhour.editor
com.rushhour.database
com.rushhour.factory
com.rushhour.io
com.rushhour.ui
```

### Model Package

Contains immutable domain values such as:

- `Board`
- `Vehicle`
- `Move`
- `Exit`
- orientation, player, and vehicle enums

### Game Package

Contains:

- `GameState`
- `GameEngine`
- `Game`
- player implementations

`GameEngine` contains the main movement, exit, successor-state, and winner rules.

`Game` controls turn order and game outcomes.

## Design Patterns

### Strategy Pattern

`MoveSelectionStrategy` defines move-selection behavior.

Implementations include:

- `HumanStrategy`
- `RandomMachineStrategy`

This allows human and machine move selection to change independently from the player classes.

### Factory Pattern

`VehicleFactory` centralizes creation and replacement of immutable `Vehicle` objects.

### Repository Pattern

`BoardRepository` defines the persistence interface.

`SQLiteBoardRepository` implements it using SQLite and JDBC.

The editor and UI can therefore use board storage without depending directly on SQL implementation details.

## Testing

The project uses JUnit 5.

Tests cover:

- domain value validation
- board dimensions and collisions
- immutable board snapshots
- movement in both axes
- blockers and illegal jumps
- Hero Car exits
- partial and complete exits
- winner detection
- exhaustive legal successor generation
- random machine selection
- turn order
- invalid move retries
- editor operations
- TXT loading and fallback
- SQLite persistence and rollback
- console input and output
- application setup

Run all tests with:

```bash
mvn clean test
```

## Notes

- Coordinates are zero-based.
- LEFT and RIGHT exit indices represent rows.
- TOP and BOTTOM exit indices represent columns.
- Saved database records represent board layouts, not suspended games.
- Gameplay uses immutable state snapshots.
- Starting a new game uses the current editor layout again rather than the previous game's final positions.