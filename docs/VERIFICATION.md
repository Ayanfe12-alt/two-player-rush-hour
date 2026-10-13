# Stage verification

## Checklist recheck — 13 October 2026

The local history was reviewed: six real staged commits through e7fbe38,
clean working tree before this documentation update, no GitHub remote and no
tracked databases, logs, Maven output, IDE metadata or Python bytecode.
Git's ownership check required a command-scoped safe.directory for this exact
user-requested repository; no global setting was changed.

The original repository's `mvn clean test` was blocked when Windows refused to
delete rushhour.jar, which the user's running browser console held open.
To preserve that session, an isolated export of the same committed source was
built using Java 17.0.20.1, Maven 3.9.9 and the existing dependency cache:

| Recheck | Result |
| --- | --- |
| `mvn -o -B clean test` (isolated committed-source copy) | 171 cases; 0 failures/errors/skips; BUILD SUCCESS |
| `mvn -o -B package` | Executable dependency JAR and JavaDoc JAR generated; BUILD SUCCESS |
| `mvn -o -B javadoc:javadoc` | Strict private-member JavaDoc; BUILD SUCCESS |
| Compiler-AST JavaDoc completeness | 275 declarations; zero incomplete descriptions/tags |
| Packaged CLI smoke harness | All 13 scenarios passed |
| Browser/Java/SQLite integration suite | All four tests passed |

The manifest overlap warning is the previously documented harmless Shade
warning. Generated documentation and test reports were restored to the main
project, retaining the JAR used by the browser. The README now explains exiting
Java before clean on Windows. No gameplay source or user database was changed.
GitHub publication remains pending explicit user instruction; it is not
claimed as a completed deliverable.

## Follow-up — Local browser console

At the user's request, scripts/browser_console.py now exposes the existing Java
JAR through a loopback-only HTTP console at http://127.0.0.1:8765/. Game rules
remain in Java; input is forwarded as one console line and output is captured
with UTF-8 settings for Windows. The optional Python server uses no third-party
dependencies and supports restart while retaining the selected SQLite file.

Four real HTTP/Java integration tests passed: invalid-move retry/immediate win,
save/restart/reload, local-host/origin/token guards, and malformed request
rejection. These are additional Python tests, separate from the 171 JUnit cases.
The in-app browser also visibly verified Start Game, rejected A UP 1, accepted
A RIGHT 11, displayed Human victory and successfully restarted to the menu.
The active preview uses a separate work/browser-console.db test database.
README documents launching/stopping the server and its single-session behavior.

## Stage 6 — Final audit

On 6 October 2026, the complete handover, source and tests were audited.
`clean test`, executable-JAR `package`, and standalone `javadoc:javadoc` all
passed using Java 17.0.20.1 and Maven 3.9.9 with the workspace-local cache.
Final JUnit results: **171 cases, 0 failures, 0 errors, 0 skipped** across
103 test methods, including 31 core rules/strategy/turn methods. All 275
declared main/test methods and constructors passed the compiler-based JavaDoc
completeness audit. Strict private-member JavaDoc passed after documenting the
fields it exposed, with no documentation warnings.

The packaged JAR passed **13 asserted smoke scenarios** via
`scripts/smoke_test.py`, including gameplay/invalid-input recovery, machine
turns, both winners, blocked draw, editor rollback, save/new-process reload,
TXT loading/fallback/BOM, database-error honesty and EOF. Independent SQL
assertions verified the saved edited values. The temporary transcript directory
is printed by the harness and retained outside the repository.

Git review found no tracked database/journal/log/build/IDE output, verified
ignore patterns and diff whitespace, and confirmed no remote. Existing stage
history is preserved with a final local audit commit. No push occurred.
No final required check remains environment-blocked. Mac/Linux and a separate
manual interactive session were not run; GitHub publication is deferred by
explicit user instruction. FINAL_AUDIT.md contains the complete per-requirement
evidence, exact commands and limitations. Earlier sections below are historical
stage reports; their pending-feature/uncommitted notes do not describe the
final project.

## Stage 5 — Editor, TXT levels and SQLite

Verified on 6 October 2026 using Java 17, Maven 3.9.9 and the workspace cache.
`mvn -o clean verify` passed all 170 cases, zero failures/errors/skips. New cases:
five editor, 17 loader, seven real SQLite and six storage-console integration.
Strict JavaDoc and executable dependency-inclusive JAR packaging passed.

Temporary DB tests cover properties/exits/mode through a new repository,
new-record semantics, drafts, prepared quoted names, enforced foreign keys,
cascades, corruption rejection and rollback after a child-insert failure.
Console checks cover selection, bad/missing IDs, empty databases, failure without
false success, fallback, custom editing and pre-start completeness validation.

The shipped TXT equals the hardcoded board. Loader checks cover horizontal and
vertical legacy defaults, explicit exits, comments/blank lines, missing files,
malformed records, bad roles/axes, overlaps, bounds and incomplete exits.

A packaged two-process smoke passed: reject an overlapping edit, change C's
orientation/position/length, assign C to Hero A with RIGHT exit row 3, save and
exit. A second Java process opened the same temporary DB, selected record #1,
reproduced C's properties and won with `C RIGHT 8`. Output and JUL end events
were checked. Logs/database are in workspace `work`, outside the repository.
No remote or push.

## Stage 4 — Console gameplay

Verified on 6 October 2026 using the existing Java 17/Maven tools and local cache.
`mvn -o clean verify` passed all 135 cases, zero failures/errors/skips, including
eight new Game tests and eight CommandInterface tests. Strict JavaDoc and shaded
JAR packaging passed. The existing harmless manifest overlap warning remains.

Controller checks cover Human-first order, invalid retry, alternating turns,
immediate Human/Machine victories, opponent-hero ownership, forced passes/draw,
cancellation, terminal snapshots and game-end logging on a broken test strategy.
Console checks cover pending features, malformed menu/move recovery, invalid
axis/identifier retry, full-exit win, displayed machine moves, fresh sessions,
EOF, missing trailing newline, read errors, coordinate labels and blocked draws.

Three scripted packaged-JAR smoke sessions passed: malformed menu/pending
actions plus invalid move retry and Human victory; valid Human move followed by
a displayed random Machine move and menu return; EOF cancellation. JUL events
and clean process exit were checked. Raw logs are in workspace `work`, outside
the repository. Editor and persistence actions remain explicitly pending.

## Stage 3 — Business rules and random Strategy

Verified on 6 October 2026 with workspace-local Java 17 and Maven 3.9.9.
`mvn -o clean verify` succeeded: 119 test cases, zero failures/errors/skips.
This includes 43 engine cases, five random-strategy cases and all 71 existing
domain/setup cases. Strict JavaDoc and executable JAR packaging also succeeded.

Engine coverage includes long/unit horizontal and vertical slides, forbidden
axes, intermediate blockers in every direction, bounds, malformed requests,
all four assigned exits for both heroes, partial/full departure, retreat,
visible partial occupancy, wrong/borrowed exits, blocked wins, terminal-state
rejection, opponent-hero victory, exact exhaustive move catalogs, immutable
source/siblings and unique successors. A separate full-footprint oracle checks
every candidate request across initial, partial and terminal states.

Random Strategy tests prove every bounded index maps to one distinct successor,
use equal seeds to check repeatability and legality, allow opponent-winning
selection, and verify no RNG call when no moves exist. No statistical frequency
assertions are used. The prior manifest-overlap packaging warning is unchanged.

The local stage commit records the engine, runtime snapshots, random Strategy,
tests and updated checklist/documentation. No remote or push is involved.

## Stage 2 — Immutable domain and placement

Verified on 6 October 2026 using the same workspace-local Java 17 and Maven 3.9.9.
`mvn -o clean verify` succeeded with 71 executed test cases: 46 Board cases,
23 domain-value cases and the two existing setup cases. There were zero failures,
errors or skipped cases. Parameterized invocations account for multiple cases.
These are domain tests; the gameplay test suite is still pending.

Coverage includes both placement axes, fit at boundaries, overflowing lengths,
overlap, case-sensitive identifiers, invalid/null values, immutable orientation,
factory reposition/replacement, copied input collections, immutable output maps,
old/new snapshot occupancy, failed update rollback, all four exit sides,
duplicate heroes/exits, lane/axis mismatch, missing heroes/exits, playable-mode
preservation and exact deterministic rendering. The SQLite setup test also ran.

The final `mvn -o verify` after updating the entry point also succeeded and the
packaged JAR starts with the domain-stage status. Strict JavaDoc generation
passed and HTML plus the JavaDoc JAR were regenerated. The existing harmless
Shade manifest overlap warning remains unchanged.

Git identity is configured. This stage's local commit includes the previously
uncommitted stage-1 scaffolding and the domain implementation/documentation.
There is no remote and no push. The initial uncommitted observation below is
historical; the stage-2 commit records the complete source tree.

## Stage 1 — Setup

Verified on 6 October 2026 with Windows PowerShell, Temurin OpenJDK
17.0.20.1+1 and Apache Maven 3.9.9. The tools and Maven cache are workspace-local
under `work`, outside the project repository.

| Check | Result |
| --- | --- |
| Read specification | All 18 sections and five tables read; no source modification |
| Existing work/instructions | Only empty work/outputs folders; no applicable AGENTS.md found |
| `mvn clean verify` | BUILD SUCCESS; compiled with release 17 |
| `mvn -o clean test` with local cache | BUILD SUCCESS; 2 tests, 0 failures/errors/skips |
| `mvn -o verify` with local cache | BUILD SUCCESS; 2 tests, 0 failures/errors/skips |
| JavaDoc | Strict doclint passed; target/reports/apidocs/index.html and rushhour-javadoc.jar generated |
| Executable JAR | `java -jar target/rushhour.jar` exited successfully with scaffold status and JUL startup event |
| Packaged JDBC | Temporary source-file probe with only rushhour.jar on classpath connected to in-memory SQLite and returned version 3.47.2 |
| Git | Initialized local main branch; no remote configured and no push |
| Ignore rules | Maven target, database, WAL, log and IntelliJ paths confirmed ignored |

The temporary JDBC probe and raw Maven logs are retained under `work`, not in
the repository. Runtime dependencies and SQLite native libraries are included
in `target/rushhour.jar`; JDBC service discovery works without manually loading
the driver. Only the current scaffold is tested; no gameplay is implemented.

## Environment observations

Initial network downloads required execution outside the restricted sandbox.
The first build succeeded there. An offline rebuild inside the sandbox failed
with a compiler file-access error on the cached SQLite JAR; the identical
offline checks passed outside the sandbox. This was an execution restriction,
not a compilation defect. Java and Maven were not initially on system PATH.

Maven Shade reported the expected duplicate META-INF/MANIFEST.MF from the
application and SQLite JAR. The configured manifest transformer supplied the
application entry point, verified by launching the JAR. No JavaDoc warning was
reported.

Git initialized under the sandbox account; an elevated Git inspection reports
different filesystem ownership. Repository checks under the owning sandbox
account work. No global safe.directory setting or global Git configuration was
changed. Files are left uncommitted for review; an initial commit can be made
using the user's configured Git identity when reviewing this stage.
