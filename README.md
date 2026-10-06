# Two-Player Rush Hour

Java 17 command-line project based on the complete
`Rush_Hour_Project_Handover_Resent.docx` (18 sections and five tables).
**Stages 1–5 are complete: Human versus random Machine gameplay, validated board
editing, TXT levels and SQLite save/load.**

## Build and run

Install a JDK 17 and Maven 3.9 or later. Set `JAVA_HOME` to the JDK and add
its `bin` and Maven's `bin` to PATH. From this directory:

```text
mvn clean test
mvn clean verify
java -jar target/rushhour.jar
java -jar target/rushhour.jar levels/default.txt rushhour.db
mvn javadoc:javadoc
```

`verify` runs JUnit 5, packages an executable JAR containing runtime dependencies
and SQLite native libraries, and generates `target/rushhour-javadoc.jar`.
HTML JavaDoc is also available in `target/reports/apidocs` after the documentation
goal. Compiler release 17 prevents using APIs newer than Java 17. Tests are
excluded from the executable JAR. `java.util.logging` is supplied by the JDK;
`src/main/resources/logging.properties` configures console logging. Logged
game events include start, human/machine moves, invalid attempts, passes,
winner/draw, cancellation and game end.

For this workspace, Java 17 and Maven were downloaded into `../../work/tools`
without changing system PATH or installing them globally. In PowerShell, from
this project directory, the already-downloaded tools can be used as follows:

```powershell
$env:JAVA_HOME = (Resolve-Path '../../work/tools/jdk-17.0.20.1+1').Path
$env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
& '../../work/tools/apache-maven-3.9.9/bin/mvn.cmd' '-Dmaven.repo.local=../../work/m2' clean verify
java -jar target/rushhour.jar
```

The local tools/cache are verification intermediates outside this repository;
other checkouts should use their own JDK 17 and Maven installation.

## Current files and architecture

- `pom.xml`: pinned build plugins, Java 17, JUnit 5 and SQLite JDBC.
- `src/main/java/com/rushhour/Main.java`: executable startup and JUL configuration.
- `src/main/java/com/rushhour/**/package-info.java`: package responsibilities.
- `src/main/resources/logging.properties`: bundled logging settings.
- `src/test/java/com/rushhour/ProjectSetupTest.java`: JDBC and logging resource checks.
- `src/main/java/com/rushhour/model/`: Board, Vehicle, Move, Exit and four enums.
- `src/main/java/com/rushhour/factory/VehicleFactory.java`: creation/replacement factory.
- `src/test/java/com/rushhour/model/`: placement, value, snapshot and completeness tests.
- `src/main/java/com/rushhour/game/`: immutable GameState and pure GameEngine.
- `src/main/java/com/rushhour/strategy/`: Strategy contract and uniform random selector.
- `src/main/java/com/rushhour/game/Game.java` and player classes: stream-independent turn flow.
- `src/main/java/com/rushhour/ui/CommandInterface.java`: injected console streams and menu.
- `src/main/java/com/rushhour/io/DefaultBoard.java`: validated introductory 6 x 12 layout.
- `src/main/java/com/rushhour/io/BoardLoader.java`: explicit/legacy TXT loading and fallback.
- `src/main/java/com/rushhour/editor/BoardEditor.java`: validated atomic draft operations.
- `src/main/java/com/rushhour/database/`: Repository contract and transactional SQLite implementation.
- `src/test/java/com/rushhour/game/` and `strategy/`: rules/oracle and deterministic RNG checks.
- `levels/default.txt` and `levels/README.md`: matching default level and documented TXT syntax.
- `docs/REQUIREMENTS.md`: checklist and all six marking categories.
- `docs/IMPLEMENTATION_PLAN.md`: staged implementation and acceptance gates.
- `docs/ASSUMPTIONS.md`: explicit rule and input decisions.
- `docs/DOMAIN_MODEL.md`: API, validation, rendering and editor/gameplay boundaries.
- `docs/GAME_RULES.md`: runtime movement/exit API and random-selection contract.
- `docs/CONSOLE.md`: gameplay/menu/editor input and cancellation.
- `docs/PERSISTENCE.md`: schema, new-record semantics and error handling.
- `docs/VERIFICATION.md`: recorded setup and domain verification.
- `.gitignore`: Maven, database, log, IDE and OS exclusions.

Factory, both human/random move-selection Strategies and Repository are implemented.
GameEngine checks complete paths and exact full exits on immutable GameState
snapshots. Start Game validates the current editor draft before play. Editor
changes persist in the menu; runtime gameplay never changes that starting layout.
Load Board offers SQLite selection by ID or TXT loading. Each save creates a
new SQLite record; repeated names do not overwrite earlier saves. Incomplete
drafts can be saved and loaded, but cannot start a game until completed.

Optional launch arguments are TXT path then SQLite file path. Defaults are
`levels/default.txt` and `rushhour.db`, relative to the working directory.
Missing/invalid TXT files display a message and use the matching hardcoded board.
The database is created on first storage operation; its parent folder must exist.

Git is local only. No remote, GitHub repository or push is part of these stages.
The handover's Mac/IntelliJ choice is an IDE preference; this Maven project is
platform independent and was scaffolded on Windows. Sensible local commits can
be made after reviewing each stage; publication needs a separate instruction.

## Build references

Executable manifest and service merging follow the Apache Maven documentation:
[executable JAR](https://maven.apache.org/components/plugins/maven-shade-plugin/examples/executable-jar.html)
and [resource transformers](https://maven.apache.org/components/plugins/maven-shade-plugin/examples/resource-transformers.html).
Service entries are retained so JDBC discovery works from the packaged JAR.
