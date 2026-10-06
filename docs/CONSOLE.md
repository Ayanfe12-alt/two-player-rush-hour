# Console gameplay

Build with `mvn clean verify`, then launch `java -jar target/rushhour.jar`.
The menu contains Start Game, Edit Board, Load Board, Save Board and Exit.
Start Game validates the current draft and starts a fresh Human A versus random
Machine B session. Startup loads the optional TXT path (default
`levels/default.txt`) or its matching hardcoded fallback. The optional second
argument selects the SQLite file (default `rushhour.db`).

The board shows zero-based row/column labels, each vehicle identifier, current
anchors, both assigned exits and the active turn. Vehicle definitions show
role, immutable orientation and length. Rows increase downwards and columns
rightwards. LEFT/RIGHT exit indices are rows; TOP/BOTTOM indices are columns.

At a human prompt enter one complete line:

```text
A RIGHT 3
C DOWN 1
MENU
```

Vehicle identifiers are case-sensitive. Direction names are case-insensitive:
UP, DOWN, LEFT or RIGHT. Distance is a positive integer. A request may select
either hero or any neutral vehicle. Malformed values and illegal moves display
an explanation and retry without consuming A's turn or invoking the machine.
MENU, in either case, cancels the session and returns to the menu. EOF or an
input read error cancels the active session and terminates the application.

Human A always starts. After every valid move the controller checks victory
before switching players. It prints the machine's selected vehicle, direction
and distance. Complete hero departure awards the hero's owner, even if the
opponent made the move. With no legal moves, A and B each pass and the game
ends as a draw. Both players share the legal move set, so an isolated forced
pass cannot be followed by an opponent move under these rules. Cancellation
and invalid input are never treated as passes.

JUL logs start, Human/Machine moves, invalid attempts, forced passes,
winner/draw/cancellation and end. Logging is separate from injected console
output and uses the bundled ConsoleHandler. Game end is logged even when an
injected strategy violates its contract. Production uses RandomMachineStrategy,
which always selects a legal move when successors exist.

The default is deliberately introductory: A can fully exit with `A RIGHT 11`,
or B with `B LEFT 10`, on the first turn. Shorter/neutral moves allow alternating
Human/Machine play. Use the editor or load another TXT/SQLite layout for a
more challenging board.

CommandInterface accepts InputStream, OutputStream, playable Board, GameEngine,
RandomGenerator and Logger. It does not close caller-owned streams. HumanStrategy
adapts input through an injected callback; Game communicates through Observer
events and knows nothing about streams or text parsing. MachinePlayer delegates
to the injected selection strategy. Tests control inputs, outputs, randomness
and logger handlers without replacing System.in/System.out globally. The
extended constructor also injects BoardRepository for storage tests.

## Editor and storage

Editor commands are whole lines, shown when selecting Edit Board:

```text
ADD X 0 0 2 H NORMAL
REMOVE X
POSITION C 3 4
LENGTH C 3
ORIENTATION C H
HERO A C
EXIT A RIGHT 3
CLEAR_EXIT A
NEW 6 12
SHOW
SAVE
DONE
```

ADD accepts `id row column length H|V HERO_A|HERO_B|NORMAL`. Commands/enums are
case-insensitive; vehicle identifiers retain case. HERO demotes the previous
hero for that player to NORMAL. Clear an incompatible exit with CLEAR_EXIT
before changing a hero's lane/orientation or reassigning it, then configure a
compatible exit. Every edit validates the entire candidate before replacing the
draft; failed edits leave it unchanged. NEW creates an empty valid draft. DONE
or MENU returns to the menu, retaining accepted edits. SAVE inside the editor
and Save Board in the menu both prompt for a name and create a new SQLite record.

Drafts may omit heroes/exits and still save. Start Game rejects incomplete drafts
without starting a session. Saving the same name creates another ID, never an
overwrite. A success message includes the committed record ID.

Load Board asks for source 1 (SQLite) or 2 (TXT). SQLite lists IDs, names,
dimensions and mode, then asks for an ID. Loading opens that layout as a draft;
bad/missing IDs and database errors leave the current draft unchanged. TXT asks
for a path; missing/invalid files explain the error and replace the draft with
the hardcoded fallback. MENU cancels prompts; EOF terminates gracefully. See
`levels/README.md` and `PERSISTENCE.md` for formats and semantics.
