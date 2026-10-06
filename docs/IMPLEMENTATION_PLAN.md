# Staged implementation plan

Stages 1–6 are complete. FINAL_AUDIT.md records the full handover review,
actual test/build/smoke results, documentation checks and remaining limitations.
Tests, JavaDoc and relevant logging accompany each stage rather than waiting
until the last day. The handover's suggested 5–12 October schedule is planning
context; this setup was requested on 6 October 2026.

| Stage | Scope and named components | Acceptance gate | Marking categories |
| --- | --- | --- | --- |
| 1 — Project setup | Maven Java 17, dependencies, Main, JUL resource, package documentation, setup tests, Git, requirements/assumptions/plan | clean test and verify; runnable dependency-inclusive JAR; generated JavaDoc | Git + Maven; Tested correctness; OO foundation |
| 2 — Model and placement | Board, Vehicle, Move, Exit, Orientation, Direction, PlayerType/VehicleType; VehicleFactory | Dimensions, identity, length and bounds validated; overlap rejected; immutable orientation and candidate board replacement tests | Quality of OO implementation; Tested correctness; Factory pattern |
| 3 — Game engine | GameEngine movement validation, application, all moves and distinct states, exit traversal, winner | Axis and swept-path checks; both exit directions; partial/full departure; normal/wrong exit rejection; no mutation on failure | Correct gameplay; Quality of OO implementation; Tested correctness |
| 4 — Turns and console | Game, Player/HumanPlayer/MachinePlayer; MoveSelectionStrategy, HumanStrategy, RandomMachineStrategy; CommandInterface | Human first; uniform random valid successor selection; vehicle/direction/distance input; shared access; owner victory; pass/draw; game event logs | Correct gameplay; Quality of OO implementation; Tested correctness; Strategy pattern |
| 5 — Editor and persistence | BoardEditor; BoardLoader and default.txt; BoardRepository and SQLiteBoardRepository | All editor operations validated atomically; TXT fallback; SQL transaction and foreign keys; boards/vehicles/exits saved and reloaded; complete menu | Saving into relational DB; Quality of OO implementation; Tested correctness; Repository pattern |
| 6 — Final verification | Audit actual rules/tests, 31 focused core test methods plus supporting coverage, docs, logging, error handling and history | clean test, executable package, private JavaDoc; scripted Human/Machine play, editor/save/reopen/load/fallback; three visible patterns; final local commit | All six categories |

## Design responsibilities and dependency boundaries

- `com.rushhour.model`: domain values and board occupancy; no console or JDBC access.
- `com.rushhour.factory.VehicleFactory`: one creation path for valid vehicles.
- `com.rushhour.game.GameEngine`: rules and successor states independent of UI,
  storage and random choice. `Game` owns turn progression and terminal state.
- `com.rushhour.strategy.MoveSelectionStrategy`: selection contract;
  `HumanStrategy` adapts validated human choice, `RandomMachineStrategy` receives
  a random generator and selects uniformly from engine-generated successors.
- `com.rushhour.database.BoardRepository`: persistence contract consumed by
  application/editor services; `SQLiteBoardRepository` owns JDBC/schema/transactions.
- `com.rushhour.editor.BoardEditor`: validate the entire candidate before replacing
  a vehicle; VehicleFactory enforces vehicle construction constraints.
- `com.rushhour.io.BoardLoader`: explicit TXT grammar and validated default fallback.
- `com.rushhour.ui.CommandInterface`: menu, labelled board display and input only.
- `com.rushhour.Main`: wire dependencies and start the application.

VehicleFactory is implemented and used by Board.repositionVehicle in stage 2.
MoveSelectionStrategy and RandomMachineStrategy are implemented in stage 3,
ahead of the rest of stage 4. HumanStrategy and the turn controller now consume
the Strategy contract. BoardEditor and CommandInterface consume BoardRepository;
SQLiteBoardRepository implements real storage behavior in stage 5.

## Implemented persistence

Use `boards(id, name, rows, columns, playable)`,
`vehicles(board_id, vehicle_name, row, column, length, orientation, vehicle_type)`
and `exits(board_id, hero_type, side, boundary_index)`. Enforce vehicle-name
uniqueness within a board, foreign keys and one assigned exit per hero. Save all
rows in a transaction; validate reconstructed boards before exposing them. Saves
create new records and return identifiers. Draft/playable mode is persisted;
incomplete drafts require promotion before starting. Use
prepared statements and try-with-resources. No gameplay SQL belongs in GameEngine.

## Final stage outcome

Stage 6 reviewed the complete application against all handover sections/tables.
Final results: 171 passing JUnit cases, 13 executable smoke scenarios, strict
private JavaDoc and complete README/checklist. A compiler audit found all 275
declared main/test methods and constructors documented. The final local commit
preserves actual stage history. See FINAL_AUDIT.md for evidence and limitations.
Keep saved editor layouts separate from runtime snapshots; saves are levels,
not suspended sessions.
GitHub publication remains a separate, explicitly authorized action.
