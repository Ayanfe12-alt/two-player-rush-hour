# Requirements checklist

Source: the entire supplied handover, including technology, marking, class,
schedule and deliverable tables. Stages 1–6 are complete and audited in
FINAL_AUDIT.md. The sole deferred deliverable is GitHub publication, which the
user explicitly prohibited without another instruction.

## Setup and delivery (sections 7, 15–18)

- [x] Java 17 Maven project in `com.rushhour` with clear package responsibilities.
- [x] JUnit 5, SQLite JDBC and JDK java.util.logging dependencies/configuration.
- [x] Maven test execution, JavaDoc generation and executable JAR with runtime dependencies.
- [x] Local Git initialization and Maven/database/log/IDE exclusions.
- [x] README, requirements checklist, implementation plan and explicit assumptions.
- [x] Verify the scaffold build; record actual results in VERIFICATION.md.
- [x] Local commit recording setup and domain implementation; continue staged history.
- [ ] GitHub repository and final push, only when explicitly authorized later.
- [x] Final playable deliverable and `mvn clean test` pass (171 cases, no failures/errors/skips).

## Model and gameplay (sections 1–3, 9–10)

- [x] Positive N x M board dimensions, unique vehicle identities and positive fixed lengths.
- [x] Matching hardcoded and TXT introductory 6 x 12 default with file fallback.
- [x] Immutable horizontal/vertical orientation and validated vehicle placement.
- [x] Immutable snapshots, defensive collection ownership and derived occupancy.
- [x] Editor drafts versus complete playable layouts with one hero and exit per player.
- [x] Hero uniqueness, exit range, orientation and fixed-lane compatibility validation.
- [x] Axis-only sliding; all positive legal distances over contiguous empty cells.
- [x] Reject jumping, overlap, rotation and unauthorized boundary crossing.
- [x] Hero A and B roles with assigned boundary exits in the domain model.
- [x] Complete departure through assigned exit wins; partial exit does not win.
- [x] Immutable runtime GameState supports partial departure without weakening editor bounds.
- [x] Human A starts; either player may move any vehicle; exiting hero owns victory.
- [x] Forced pass and draw when neither player has legal moves.
- [x] isValidMove, moveVehicle, getPossibleMoves, getPossibleStates, checkWinner implemented.
- [x] Distinct exhaustive one-move successors and uniform random move selection strategy.
- [x] Wire RandomMachineStrategy into actual alternating Human/Machine turns.

## Console, editor and files (sections 4–6)

- [x] Five-option menu with all actions implemented.
- [x] Complete Edit Board, Load Board and Save Board menu actions with honest error reporting.
- [x] Human vehicle/direction/distance input, validation and useful error messages.
- [x] Retry invalid requests without consuming a turn; MENU cancellation; graceful EOF/read failure.
- [x] Display current board, vehicle roles/identifiers, exits, active player and selected machine move.
- [x] Deterministic board rendering with complete identifiers and zero-based row/column labels.
- [x] Console prompts explain coordinates and validate input.
- [x] Add/remove vehicles, change position/length/orientation, set both heroes/exits.
- [x] Board API validates editor replacements atomically; rejects overlap/out-of-bounds placement.
- [x] Interactive BoardEditor validates replacements; rejected edits preserve draft.
- [x] Save edited layouts; validate complete board before starting a game.
- [x] Documented TXT format, explicit exits, legacy exit defaults and file fallback.

## Persistence, logging, documentation and patterns (sections 11–14)

- [x] SQLite boards/vehicles/exits relations, foreign keys and transactional save/load round trip.
- [x] BoardRepository interface and SQLiteBoardRepository implementation (Repository).
- [x] New-record saving, names/IDs for selection, exact properties/exits/mode persistence, error recovery.
- [x] MoveSelectionStrategy and injected RandomMachineStrategy (Strategy).
- [x] HumanStrategy and turn-controller integration with injected streams and callbacks.
- [x] VehicleFactory for validated creation and editor replacement (Factory); Board is a client.
- [x] Startup logging and configurable JUL console handler.
- [x] JUL game start, human/machine moves, invalid attempts, passes, winner/draw and game end.
- [x] JavaDoc for every declared production/test method and constructor: 275 declarations audited.
- [x] Strict private-member JavaDoc generation; README covers commands, controls, rules, editor, TXT, SQLite, logs, OO/patterns, tests, assumptions and limitations.

## Testing (section 13)

- [x] Setup tests verify SQLite query execution and bundled JUL configuration.
- [x] Focused placement/value/snapshot tests: 69 domain cases, including parameterized inputs.
- [x] Focused engine/strategy tests: 48 cases plus an exhaustive independent footprint oracle.
- [x] Focused turn-controller and console-input tests (16 new cases).
- [x] 36 editor, loader, SQLite and console integration cases using temporary databases.
- [x] Immutable orientation and identity; placement overlap/bounds; hero/exit completeness.
- [x] Failed editor replacement preserves original board; copied collections cannot mutate snapshots.
- [x] Horizontal/vertical movement, wrong axis, immutable orientation.
- [x] Overlap, jumping, normal-vehicle boundary rejection.
- [x] Long empty slides and blocked long-slide rejection.
- [x] Complete valid move/state enumeration; input board unchanged on rejection.
- [x] Both heroes, correct/wrong exits, alignment and partial/full departure.
- [x] Opponent moving a hero still awards victory to that hero.
- [x] Machine only selects legal successors; deterministic RNG injection tests.
- [x] Human-first turn flow, forced pass/draw and terminal game behavior.
- [x] Editor rejection preserves board; TXT fallback; SQLite exit-preserving round trip.
- [x] Newly opened repository loads saved board; failed child inserts roll back whole save.
- [x] Packaged editor/save/reopen/load smoke test across separate Java processes.
- [x] Final executable smoke harness: 13 asserted scenarios, including independently queried SQLite values.
- [x] Final Git hygiene review: build output, databases/journals, logs and IDE files untracked; no remote/push.

## All six marking categories (60 points)

| Exact category | Points | Implementation evidence | Stages |
| --- | ---: | --- | --- |
| Git + Maven | 5 | Local staged history, pinned POM, tests/docs/fat JAR; GitHub only on instruction | 1, 6 |
| Quality of OO implementation | 20 | Encapsulated model, immutable values, pure engine, separate UI/editor/storage/strategy | 2–6 |
| Correct gameplay | 10 | All legal slides/states, exit and winner semantics, Human-first and random Machine | 3–4 |
| Tested correctness | 15 | 25–40 focused rule tests plus boundary, editor, loader and DB checks | 1–6 |
| Saving into relational DB | 5 | SQLite foreign keys and transactions; boards, vehicles and assigned exits round trip | 5 |
| 2–3 design patterns visible in source | 5 | Strategy classes, VehicleFactory, BoardRepository/SQLiteBoardRepository | 2, 4, 5 |

OO quality and testing account for 35/60 points and remain the main implementation
priority. Setup tests do not count as completed gameplay coverage.
