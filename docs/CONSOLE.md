# Console gameplay

Build with `mvn clean verify`, then launch `java -jar target/rushhour.jar`.
The menu contains Start Game, Edit Board, Load Board, Save Board and Exit.
Start Game starts a fresh Human A versus random Machine B session on the
introductory DefaultBoard. Edit/Load/Save explicitly say they are pending and
perform no operation; these will be completed in stage 5.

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
Human/Machine play. More challenging levels and editing come in stage 5.

CommandInterface accepts InputStream, OutputStream, playable Board, GameEngine,
RandomGenerator and Logger. It does not close caller-owned streams. HumanStrategy
adapts input through an injected callback; Game communicates through Observer
events and knows nothing about streams or text parsing. MachinePlayer delegates
to the injected selection strategy. Tests control inputs, outputs, randomness
and logger handlers without replacing System.in/System.out globally.
