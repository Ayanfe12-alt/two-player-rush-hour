# Two-Player Rush Hour

A Java 17 console game: Human A starts against Machine B, which selects uniformly
from distinct legal next states. The complete handover (18 sections and five
tables) is mapped in [the final audit](docs/FINAL_AUDIT.md) and
[requirements checklist](docs/REQUIREMENTS.md). All six implementation stages are
complete. Git remains local; no remote repository or push has been created.

## Prerequisites, build and run

Install a **JDK 17** and **Maven 3.9+**. Set `JAVA_HOME` to the JDK and put Java
and Maven on `PATH`. The first build requires access to Maven Central to download
the pinned dependencies/plugins; subsequent builds can use Maven's cache.
Run these commands from the directory containing `pom.xml`:

```text
mvn clean test
mvn package
mvn javadoc:javadoc
java -jar target/rushhour.jar
java -jar target/rushhour.jar levels/default.txt rushhour.db
```

Alternatively, `mvn clean verify` runs tests and packaging together. Packaging
produces `target/rushhour.jar` with SQLite JDBC, its native libraries and an
executable manifest, plus `target/rushhour-javadoc.jar`. Standalone HTML JavaDoc
is generated at `target/reports/apidocs/index.html`. JavaDoc includes private
members and uses full doclint with warnings treated as errors. JUnit is a test
dependency and is excluded from the executable JAR.

Optional launch arguments are the TXT level path, then SQLite database path.
Defaults are `levels/default.txt` and `rushhour.db`, both relative to the current
working directory. The SQLite parent directory must exist; the database and
schema are created on the first storage operation. No separate SQLite install
or database server is required.

This workspace also has local verification tools. From `outputs/RushHour` in
PowerShell, these exact commands use them without a global installation:

```powershell
$env:JAVA_HOME = (Resolve-Path '../../work/tools/jdk-17.0.20.1+1').Path
$env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
& '../../work/tools/apache-maven-3.9.9/bin/mvn.cmd' '-Dmaven.repo.local=../../work/m2' -o clean test
& '../../work/tools/apache-maven-3.9.9/bin/mvn.cmd' '-Dmaven.repo.local=../../work/m2' -o package
& '../../work/tools/apache-maven-3.9.9/bin/mvn.cmd' '-Dmaven.repo.local=../../work/m2' -o javadoc:javadoc
java -jar target/rushhour.jar levels/default.txt rushhour.db
```

`-o` works here because the cache is populated. Other checkouts should omit it
on their first build and use their own installed Java/Maven.

## Console controls and rules

### Optional local browser console

To test the same Java application at a localhost URL, install Python 3.9+ and
run this from the repository root after packaging:

```text
python scripts/browser_console.py
```

Then open **http://127.0.0.1:8765/**. Enter one console command in the input box
and click Send (or press Enter). Start with `1`, then try `A UP 1` (rejected)
and `A RIGHT 11` (Human wins). The full editor and load/save menus work too.
This browser console runs the existing JAR; it introduces no duplicate game
rules. Java output and JUL events are displayed together. Restart console
cancels the game and starts a new menu, retaining saved database boards.
All browser tabs share one console session; use this for local testing.

Optional arguments are `--java path/to/jdk-17/bin/java`, `--port 8766`,
`--level path/to/level.txt` and `--database path/to/boards.db`. By default saves
use the project's `rushhour.db`. The server binds only to 127.0.0.1, checks
local hosts/origins and protects input/restart requests with a per-launch token.
It is not a public hosting service. Stop it with Ctrl+C in its terminal.
On Windows, the running Java console keeps the JAR open. Before `mvn clean`,
choose `5` at the console's main menu to exit Java, or stop the server. After
`mvn package` recreates the JAR, use Restart console to play again.
The optional HTTP/Java integration checks run with
`python scripts/test_browser_console.py`; set `RUSHHOUR_JAVA` if Java is not
on PATH. These four checks are separate from the 171-case JUnit suite.

### Command-line input

The menu offers `1 Start Game`, `2 Edit Board`, `3 Load Board`, `4 Save Board`,
and `5 Exit`. Enter one choice per line. Gameplay input is
`vehicleId UP|DOWN|LEFT|RIGHT distance`, for example `A RIGHT 2`.
Directions and editor commands are case-insensitive; vehicle IDs are
case-sensitive. Enter `MENU` during gameplay to return to the menu. Malformed
input and illegal moves explain the error and retry without consuming a turn.
EOF or a read failure ends input gracefully.

Coordinates are **zero-based everywhere**: `(row, column)` is measured from
the upper left, rows increase downwards, columns rightwards. A vehicle's anchor
is its topmost/leftmost cell. The default 6 x 12 board uses rows 0–5 and columns
0–11. LEFT/RIGHT exits specify a row; TOP/BOTTOM exits specify a column.
The console displays coordinates, complete vehicle IDs/roles, both exits and
the active player; machine selections are printed explicitly.

- A vehicle slides only along its immutable horizontal or vertical axis. One
  turn may cover any positive integer distance over contiguous empty cells.
  Every traversed cell is checked; vehicles cannot jump, overlap or rotate.
- Normal vehicles stay fully inside. Only the assigned hero may cross its own
  exit, in the matching axis and lane. The other hero cannot borrow that exit.
- **The whole hero must leave to win.** Partial exits are legal and remain
  blocking in their visible cells; the hero may retreat. A move stops no later
  than exact full departure, giving one canonical winning successor per exit.
- Either player can move any vehicle. The exiting hero owns the victory,
  regardless of who moved it. A valid move is followed immediately by the
  winner check, before switching players.
- Human A always starts each new game. Machine B uses one bounded random draw
  over every distinct legal next state, including long slides and exits. It
  performs no scoring or tactical search.
- A player with no legal moves passes. Two consecutive forced passes produce
  a draw. Shared vehicle access gives both players the same move set. Invalid
  input or `MENU` is not a pass. No repetition/turn-limit draw is imposed.

Gameplay uses immutable snapshots and does not alter the editor's starting
layout. Starting another game therefore resets to that layout.

## Board editor

Choose `2`. Each command validates its complete proposed layout before replacing
the draft; a rejection leaves the previous draft intact. `NEW` deliberately
replaces the current draft with an empty board. Commands are:

```text
NEW rows columns
ADD id row column length H|V HERO_A|HERO_B|NORMAL
REMOVE id
POSITION id row column
LENGTH id positiveLength
ORIENTATION id H|V
HERO A|B id
EXIT A|B LEFT|RIGHT|TOP|BOTTOM index
CLEAR_EXIT A|B
SHOW
SAVE
DONE
```

`POSITION` validates final editor placement, not a swept gameplay path.
`LENGTH` and `ORIENTATION` create new immutable vehicle values. `HERO A C`, for
example, makes C Hero A and demotes the old Hero A to NORMAL atomically.
Clear an incompatible exit before moving a hero to a new lane or replacing its
axis, then configure the replacement exit. `SAVE` prompts for a database name;
`DONE` or `MENU` returns to the main menu. Drafts may lack heroes/exits and can
be saved, but Start Game requires exactly one HERO_A and one HERO_B, each with
a distinct compatible assigned exit.

## TXT levels and fallback

Choose `3`, then `2`, and enter a path, or supply the path as the first launch
argument. Files are UTF-8 (an optional leading BOM is accepted); blank lines
and `#` comments are ignored. TXT tokens are case-sensitive. The first record
is `rows columns`. Subsequent records are:

```text
vehicleId row column length H|V HERO_A|HERO_B|NORMAL
EXIT A|B LEFT|RIGHT|TOP|BOTTOM index
```

For example, this complete level has independently assigned openings:

```text
3 5
A 0 1 2 H HERO_A
B 1 4 2 V HERO_B
EXIT A RIGHT 0
EXIT B BOTTOM 4
```

Identifiers use ASCII letters, digits, underscores or hyphens; `EXIT` is
reserved in TXT files. Length is positive, dimensions are positive and all
placements must fit without overlaps. Exits and vehicles may be interleaved
after the dimensions. If there are no exit records, legacy defaults derive
A RIGHT/BOTTOM and B LEFT/TOP from the horizontal hero's row or vertical
hero's column. If any explicit exit is supplied, both are required.
All levels undergo full playable validation.

Missing, unreadable or invalid TXT files report the reason and use the matching
hardcoded default. `levels/default.txt` and `DefaultBoard.create()` are equal
and tested. This introductory level permits immediate wins, such as `A RIGHT 11`
or `B LEFT 10`; it demonstrates rules rather than puzzle difficulty.
See [full TXT syntax](levels/README.md).

## SQLite and logging

Choose `4` (or editor `SAVE`) and give a nonblank name. **Every save creates a
new record** and displays its ID after commit; repeated names do not overwrite.
Choose `3`, then `1`, view the saved IDs/names/dimensions/modes, and enter an ID
to load. Loaded layouts open as editor drafts. Database errors preserve the
current layout and report failure, never success.

SQLite stores dimensions, identities, positions, lengths, orientations, hero
roles, assigned exits and draft/playable mode in `boards`, `vehicles` and
`exits`. Prepared statements, enabled foreign keys, save/read transactions,
rollback and try-with-resources protect complete round trips. Each operation
opens/closes its connection; a later application/repository instance can load
the same file. The default location is **`rushhour.db` in the working
directory**; the second launch argument changes it. Saves are levels, not
suspended games. See [persistence details](docs/PERSISTENCE.md).

`java.util.logging` reads bundled `logging.properties` and writes INFO events
to **standard error via ConsoleHandler**. There is no automatic log file.
Events include application/game start, human/machine moves, invalid attempts,
passes, winner/draw, cancellation and game end. To retain them in a file:

```text
java -jar target/rushhour.jar levels/default.txt rushhour.db 2>rushhour.log
```

Database files/journals, logs, Maven output and IDE metadata are ignored by Git.

## OO structure and visible design patterns

`model` contains immutable values and validated `Board` layouts. All contextual
updates return a validated new board, with unmodifiable owned collections.
Occupancy is derived from placements, so no mutable grid can diverge.
`GameState` represents signed partial-exit anchors and permits transitions only
through engine validation. `GameEngine` owns pure movement/successor/winner
rules; `Game` owns turns, retries and outcomes. `CommandInterface` owns parsing
and presentation with injected streams; `BoardEditor` owns only a draft
reference. Rules have no console or JDBC dependency.

| Pattern | Concrete source and use |
| --- | --- |
| Strategy | `MoveSelectionStrategy` is implemented by `HumanStrategy` and `RandomMachineStrategy`. HumanPlayer/MachinePlayer delegate selection; the random strategy receives GameEngine and RandomGenerator, so deterministic tests can supply each possible index. |
| Factory | `VehicleFactory.create`, `reposition` and `replacement` centralize valid immutable vehicle creation. Board, BoardEditor, BoardLoader and SQLiteBoardRepository use it; editor replacements retain identity and require full board validation. |
| Repository | `BoardRepository` exposes save/load/list without JDBC. `SQLiteBoardRepository` implements transactional storage. BoardEditor and CommandInterface depend on the interface, allowing temporary database integration tests. |

Small enums and Java records make identities, axes, moves and assignments
explicit. Package separation and constructor injection keep responsibilities
testable. Source JavaDoc explains declared methods/constructors, parameters,
returns, checked errors and important validation preconditions, including
private helpers and test fixtures.

## Tests, marking categories and evidence

The final suite contains **103 focused test methods and 171 executed JUnit
cases**, including parameterized cases. The core engine/strategy/turn suite is
**31 methods (56 executed cases)**, within the handover's approximate 25–40
business-test target. Extra domain, console, editor, parser and database tests
cover distinct requirements rather than placeholder assertions.

Expected move sets are specified explicitly; an independent unit-step
full-footprint oracle checks the sweep implementation. Tests include both
axes, all exit sides/owners, intermediate blockers, exact winning/blocked
fixtures, partial exits and retreat, distinct successor states, immutability,
invalid-turn retry, draw and immediate victory. Random tests control every
bounded index and use seeded repeatability; no flaky statistical thresholds.
Temporary SQLite tests exercise new-instance reload, rollback on child insert
failure, foreign-key enforcement, corruption rejection and exact values.

The optional Python 3.9+ harness runs the packaged application in separate JVMs:
`python scripts/smoke_test.py` (or add `--java path/to/jdk-17/bin/java`). It checks
13 gameplay/input/editor/storage/loading scenarios and prints the temporary
directory holding transcripts; it does not use a user's database.

| Handover marking category | Points | Concrete evidence |
| --- | ---: | --- |
| Git + Maven | 5 | Local staged commits, pinned POM, clean tests, executable dependency JAR and JavaDoc; remote/push deferred by user instruction. |
| Quality of OO implementation | 20 | Immutable Board/Vehicle/GameState, validated replacements, pure rules, injected UI/strategy/storage dependencies. |
| Correct gameplay | 10 | Five engine operations, complete paths/exits, Human first, immediate winner, uniform Machine and forced passes/draw. |
| Tested correctness | 15 | 31 core test methods plus supporting tests; 171 cases passing and executable scripted smoke evidence. |
| Saving into relational DB | 5 | SQLite boards/vehicles/exits, prepared SQL, foreign keys, transactions and reopened-instance round trips. |
| 2–3 visible design patterns | 5 | Strategy, Factory and Repository as described above. |

[Final audit](docs/FINAL_AUDIT.md) records requirement-by-requirement evidence,
actual commands/results and limitations. [Verification history](docs/VERIFICATION.md)
preserves previous stage results, and [implementation plan](docs/IMPLEMENTATION_PLAN.md)
records the staged work. No marking score is claimed.

## Assumptions and limitations

The explicit decisions are zero-based coordinates; boundary side plus lane
exits; only assigned aligned heroes exiting; full departure to win; either
player moving any vehicle with victory belonging to its hero; forced passes
and two-pass draw; immutable gameplay orientation replaced atomically by the
editor. [All assumptions](docs/ASSUMPTIONS.md) include legacy exit defaults,
draft completeness, identifiers, distinct openings and new-record saving.

The core is a local console application with random AI. The optional browser
console displays that application through a loopback-only testing bridge.
It has no suspended-game saving, database update/delete menu or schema
migration framework. Repetitions can continue until a win or `MENU`.
Positive int dimensions/lengths/distances are modeled, but exhaustive successor
enumeration and console rendering are intended for practical puzzle-sized
boards, not billion-cell layouts. Automated and scripted checks ran on Windows
with JDK 17; Mac/Linux and IntelliJ were not manually exercised. No required
final check remains blocked by this environment. GitHub publication remains
unperformed because the user prohibited creating a remote or pushing.
