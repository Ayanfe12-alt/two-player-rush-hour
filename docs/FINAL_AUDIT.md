# Final handover audit — 6 October 2026

The complete `Rush_Hour_Project_Handover_Resent.docx` was read in document order,
including all 18 sections and all five tables. Actual source, fixtures, assertions
and build reports were reviewed. Document instructions are the specification;
the user's explicit prohibition on remote creation/pushing takes precedence.
The existing four local stage commits are preserved. This audit adds the final
stage rather than recreating earlier history or dates.

## Requirement-by-requirement result

| Handover section / requirement | Result | Source and verification evidence |
| --- | --- | --- |
| 1. Complete console Human A versus Machine B application | Complete | Main, Game, CommandInterface; `humanAlwaysStartsAndVictoryIsImmediate`, `machineMovesAfterHumanAndCanWinImmediately`; executable smoke scenarios 1–3. |
| 2. N x M board, default 6 x 12, fixed positive lengths and orientations | Complete | Board/Vehicle/Orientation and matching DefaultBoard/default.txt; BoardTest/DomainValueTest validate dimensions, placement, length and identity. |
| 2. Axis-only arbitrary positive slides, no jumps/overlap/rotation/illegal boundaries | Complete | GameEngine.isValidMove and immutable GameState transitions; both-axis/all-direction parameter cases, intermediate blockers and long slides. Every swept in-board cell is checked. |
| 2. Assigned hero exits, either player moving any vehicle, correct owner victory | Complete | Exit and GameEngine.checkWinner; all four sides for both heroes, partial/full departures, wrong/borrowed exits, opponent-hero movement; smoke awards B victory on A's turn. |
| 3. Uniform random selection from every legal one-turn state, no advanced AI | Complete | Deterministic successor map, exact full-departure cap and RandomMachineStrategy; explicit ten-move expected set, independent footprint oracle, distinct-state assertions and controlled bounded-index tests. |
| 4. Five menu actions and vehicle/direction/distance input | Complete | CommandInterface implements all options, retries without consuming turns, prints board/exits/turn/machine move and handles MENU/EOF/read errors; console JUnit and executable smoke. |
| 5. Add/remove/position/length/orientation/hero A/hero B/exits/save editor | Complete | BoardEditor validates the candidate before assignment. Failed changes preserve the previous snapshot; orientation changes replace a Vehicle. BoardEditorTest and PersistenceConsoleTest exercise every command and rollback. |
| 6. External TXT with hardcoded missing/invalid fallback | Complete | BoardLoader and levels/default.txt; documented line grammar, explicit exits and legacy derivation. Strict parser/fallback tests plus missing/invalid/BOM/vertical/menu-load smoke scenarios. |
| 7. Java, Maven, SQLite JDBC, JUnit 5, JUL, JavaDoc and Git | Complete locally | pom.xml pins Java release 17, dependencies and build plugins; final clean tests/package/JavaDoc succeed. IDE preference is not a runtime dependency; Mac/IntelliJ was not manually exercised. GitHub remains deferred by user instruction. |
| 8. Six marking categories, 60 points | Mapped | Six-category evidence table below and README. No score is asserted; OO and business testing received priority. |
| 9. Suggested OO responsibilities and enums | Complete | All named responsibilities exist in com.rushhour packages. Board owns validated layouts and derived occupancy; additional GameState safely models partial exits. UI, rules, selection and JDBC are separate. |
| 10. Five named engine methods | Complete | isValidMove, moveVehicle, getPossibleMoves, getPossibleStates and checkWinner; pure operations return immutable snapshots/collections, with focused tests for each. |
| 11. Relational save and later load | Complete | BoardRepository/SQLiteBoardRepository: boards, vehicles and exits, prepared SQL, per-connection foreign keys, transactions, rollback and try-with-resources. Every property and layout mode survives a new repository instance and a new JVM. |
| 12. Game start, human/machine moves, winner, game end logging | Complete | Game logs required events plus invalid attempts, passes, draw/cancellation. Bundled JUL ConsoleHandler writes stderr; captured event assertions and packaged stderr smoke assertions verify it. |
| 13. Strong JUnit 5 business tests | Complete | 31 core rules/strategy/turn test methods, 56 executed cases; supporting tests cover domain/editor/parser/console/SQL. Total 103 methods / 171 cases, zero failures/errors/skips. Explicit winning and blocked examples and hand-specified move sets do not merely mirror implementation. |
| 14. Strategy, Factory, Repository visible in source | Complete | HumanStrategy/RandomMachineStrategy implement MoveSelectionStrategy; VehicleFactory is used by board/editor/loaders; BoardRepository is implemented by SQLiteBoardRepository and consumed through its interface. README explains actual clients and injection. |
| 15. Maven package/source/test/levels structure | Complete | src/main/java/com/rushhour, src/main/resources, src/test/java, levels/default.txt, pom.xml and package-info documentation; executable dependency JAR and JavaDoc artifacts generated. |
| 16. Suggested dated work plan | Completed in user-directed stages | IMPLEMENTATION_PLAN.md records six stages and acceptance gates. Real local Git history is retained; no dates or historical commits fabricated. Publication is excluded by the user's instruction. |
| 17. Final deliverables and clean test | Complete except GitHub publication | Working/playable project, editor, SQL, TXT fallback, logs, JUnit, JavaDoc, three patterns, README and actual clean test pass. GitHub repository/push not performed. Scripted gameplay was exercised; no separate manual human play session is claimed. |
| 18. Keep the scope simple | Complete | Console application with random selection, no graphics/networking/advanced AI; local SQLite with three small related tables. |
| User additions: immutable identity/length/orientation, safe updates, drafts, passes/draw and error recovery | Complete | Board/Vehicle/GameState enforce ownership/immutability; editor replacement and playable promotion validate; GameTest covers forced passes/draw and immediate win; injected streams/RNG and temp databases keep tests isolated. |
| User addition: every declared method and constructor documented | Complete | Strict private-visibility JavaDoc succeeds without documentation warnings. Compiler AST audit checked all 275 explicit declarations in main/test Java sources: descriptions, parameter tags, nonvoid return tags and declared checked exceptions present; validation preconditions documented in production. Generated record accessors are covered by record component documentation. |

## Important assumptions

1. Model, console, TXT and SQLite coordinates are zero-based row/column anchors.
2. Exits have a boundary side and a row index (LEFT/RIGHT) or column index (TOP/BOTTOM).
3. Only the assigned hero can cross its exit, with matching immutable axis/lane.
4. A hero wins only after full departure. Partial exits still occupy their visible cells and may retreat; moves stop at exact full departure.
5. Either player may move any vehicle; the exiting hero's owner wins.
6. No legal moves forces a pass; neither player able to move yields a two-pass draw.
7. Editor orientation changes replace the Vehicle after full candidate validation; gameplay cannot rotate it.

Additional documented decisions: distinct exit openings, ASCII/case-sensitive
identifiers, positive int extents, incomplete editor drafts, strict playable
promotion, legacy exit derivation, and saves creating new records rather than
overwriting. See ASSUMPTIONS.md and README for complete details.

## Six marking categories

| Category | Points | Evidence |
| --- | ---: | --- |
| Git + Maven | 5 | Preserved local stage commits, final audit commit, pinned POM, all requested goals pass, ignored runtime/build files. GitHub is explicitly deferred. |
| Quality of OO implementation | 20 | Immutable value/snapshot model, validation gates, derived occupancy, pure engine, separated turn/UI/editor/repository responsibilities and constructor injection. |
| Correct gameplay | 10 | Complete swept paths and distinct successor generation, assigned full exits, both owners, any mover, A first, immediate result, uniform random B and pass/draw. |
| Tested correctness | 15 | Independently specified move set and unit-step oracle; 171 passing cases and 13 executable smoke scenarios. |
| Saving into relational DB | 5 | Prepared statements, foreign keys, transactions, rollback, complete round trips and reopened repository/JVM persistence. |
| 2–3 design patterns visible in source | 5 | Concrete Strategy, Factory and Repository classes, with actual clients and README explanations. |

## Actual JUnit results

| Test class | Executed cases | Failures / errors / skipped |
| --- | ---: | --- |
| BoardTest | 46 | 0 / 0 / 0 |
| DomainValueTest | 23 | 0 / 0 / 0 |
| GameEngineTest | 43 | 0 / 0 / 0 |
| RandomMachineStrategyTest | 5 | 0 / 0 / 0 |
| GameTest | 8 | 0 / 0 / 0 |
| CommandInterfaceTest | 8 | 0 / 0 / 0 |
| BoardEditorTest | 5 | 0 / 0 / 0 |
| BoardLoaderTest | 18 | 0 / 0 / 0 |
| SQLiteBoardRepositoryTest | 7 | 0 / 0 / 0 |
| PersistenceConsoleTest | 6 | 0 / 0 / 0 |
| ProjectSetupTest | 2 | 0 / 0 / 0 |
| **Total** | **171** | **0 / 0 / 0** |

The handover's approximate 25–40 test target is met by the 31 core methods;
the additional methods cover separate validation, editor, console, parsing and
database obligations. Parameterized invocations are reported as executed cases,
not inflated method counts. No empty placeholder tests or statistical randomness
thresholds were added. The audit strengthened observer-result assertions and
added a meaningful BOM fixture with an independently constructed expected board.
Successor enumeration also caps its long arithmetic at Move's positive int
distance range, preventing narrowing overflow on extreme partial-exit anchors;
practical puzzle boards retain exactly the same exhaustive move sets.

## Checks actually run

Windows / OpenJDK 17.0.20.1 / Maven 3.9.9, with the populated workspace-local
dependency cache. Commands were run from outputs/RushHour after setting
JAVA_HOME and PATH as shown in README:

```powershell
& '../../work/tools/apache-maven-3.9.9/bin/mvn.cmd' '-Dmaven.repo.local=../../work/m2' -o -B clean test
& '../../work/tools/apache-maven-3.9.9/bin/mvn.cmd' '-Dmaven.repo.local=../../work/m2' -o -B package
& '../../work/tools/apache-maven-3.9.9/bin/mvn.cmd' '-Dmaven.repo.local=../../work/m2' -o -B javadoc:javadoc
```

All passed. Packaging reran 171 tests and produced executable rushhour.jar and
rushhour-javadoc.jar. HTML JavaDoc exists at target/reports/apidocs/index.html.
Enabling private JavaDoc initially exposed 34 undocumented fields; they were
documented and the rerun passed. The only remaining package warning is the
expected shared META-INF/MANIFEST.MF resource from SQLite and the application;
the configured manifest transformer writes the executable main class, verified
by actual java -jar runs. No JavaDoc warnings remain.

The checked-in smoke harness can be rerun after packaging with optional Python
3.9+:

```text
python scripts/smoke_test.py
python scripts/smoke_test.py --java path/to/jdk-17/bin/java
```

It ran successfully with the bundled Python and workspace JDK. Every scenario
uses a fresh Java process; fixture databases and stdout/stderr transcripts are
retained in a uniquely named temporary directory, printed by the script.

| Executable smoke scenario | Result |
| --- | --- |
| Invalid menu/malformed direction/distance/axis retry then immediate A victory, with required log events | PASS |
| Human moves B fully out; B owns victory and no machine turn is requested | PASS |
| Human moves first, then a displayed/legal machine selection and machine log | PASS |
| Explicit blocked board forces A/B passes and draw without reading a move | PASS |
| Editor rejects overlap, replaces axis/position/length/hero/exit, then saves | PASS |
| New JVM selects the saved ID and wins with the persisted replacement hero | PASS |
| Invalid overlapping TXT explains hardcoded fallback | PASS |
| Missing TXT explains hardcoded fallback | PASS |
| UTF-8 BOM legacy vertical TXT derives exits and yields a full-exit win | PASS |
| Menu loads the TXT and plays it | PASS |
| Missing database parent reports save/load failure and preserves playable board | PASS |
| Incomplete draft cannot start but can save | PASS |
| Gameplay EOF cancels gracefully without an invented winner | PASS |

The save smoke independently queried SQLite to assert dimensions/mode and C's
row/column/length/orientation/hero role, old A's demotion and A's exit side/index.
JUnit additionally checks complete saved-board equality through a new repository,
rollback after vehicle inserts, foreign-key enablement/cascade and stored-layout
corruption rejection. Input read failure is injected in JUnit, not claimed as
a process smoke scenario.

Git review ran diff --check, status, history, remote listing, tracked-file search
and check-ignore. No database/journal, log, target, class/JAR or IDE file is
tracked. Project ignores match representative runtime files; no remote exists.
The final commit contains source, tests, README, checklist, audit and smoke
harness, preserving all real earlier commits.

## Exact launch and remaining gaps

With JDK 17 on PATH, from the repository root:

```text
java -jar target/rushhour.jar
java -jar target/rushhour.jar levels/default.txt rushhour.db
```

No required final build/test/smoke check remains blocked by the environment;
the local Java/Maven tools and cache allowed all checks to run. Sandboxed tool
access required the approved elevated execution path. A harmless Git warning
about access to the user's global ignore file did not prevent local Git checks
or commits; the project .gitignore was explicitly verified.

Unperformed checks/actions: GitHub repository/push (prohibited by user), separate
manual interactive human play, and execution on Mac/Linux/IntelliJ. These are not
represented as passing or as environment-blocked tests. Functional scope has
no suspended-game save, update/delete menu, repetition draw, schema migration,
GUI or advanced AI; none was requested. Very large int-sized boards are not
practical for exhaustive enumeration/rendering. The supplied default is an
introductory board with immediate wins rather than a challenging puzzle.
