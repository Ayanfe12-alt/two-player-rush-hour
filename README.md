# Two-Player Rush Hour

Java 17 command-line project based on the complete
`Rush_Hour_Project_Handover_Resent.docx` (18 sections and five tables).
**Stages 1–4 are complete: scaffolding, immutable model, business rules and
interactive Human versus random Machine gameplay. Editor and persistence are pending.**

## Build and run

Install a JDK 17 and Maven 3.9 or later. Set `JAVA_HOME` to the JDK and add
its `bin` and Maven's `bin` to PATH. From this directory:

```text
mvn clean test
mvn clean verify
java -jar target/rushhour.jar
mvn javadoc:javadoc
```

`verify` runs JUnit 5, packages an executable JAR containing runtime dependencies
and SQLite native libraries, and generates `target/rushhour-javadoc.jar`.
HTML JavaDoc is also available in `target/reports/apidocs` after the documentation
goal. Compiler release 17 prevents using APIs newer than Java 17. Tests are
excluded from the executable JAR. `java.util.logging` is supplied by the JDK;
`src/main/resources/logging.properties` configures console logging. Persistent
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
- `src/test/java/com/rushhour/game/` and `strategy/`: rules/oracle and deterministic RNG checks.
- `levels/README.md`: planned level file contract; no loader yet.
- `docs/REQUIREMENTS.md`: checklist and all six marking categories.
- `docs/IMPLEMENTATION_PLAN.md`: staged implementation and acceptance gates.
- `docs/ASSUMPTIONS.md`: explicit rule and input decisions.
- `docs/DOMAIN_MODEL.md`: API, validation, rendering and editor/gameplay boundaries.
- `docs/GAME_RULES.md`: runtime movement/exit API and random-selection contract.
- `docs/CONSOLE.md`: input format, menu, cancellation and pending features.
- `docs/VERIFICATION.md`: recorded setup and domain verification.
- `.gitignore`: Maven, database, log, IDE and OS exclusions.

Factory and both human/random move-selection Strategies are implemented.
Repository remains for stage 5.
GameEngine checks complete paths and exact full exits on immutable GameState
snapshots. The menu starts a fresh game on the default board; Edit/Load/Save
explicitly report pending implementation.

Git is local only. No remote, GitHub repository or push is part of these stages.
The handover's Mac/IntelliJ choice is an IDE preference; this Maven project is
platform independent and was scaffolded on Windows. Sensible local commits can
be made after reviewing each stage; publication needs a separate instruction.

## Build references

Executable manifest and service merging follow the Apache Maven documentation:
[executable JAR](https://maven.apache.org/components/plugins/maven-shade-plugin/examples/executable-jar.html)
and [resource transformers](https://maven.apache.org/components/plugins/maven-shade-plugin/examples/resource-transformers.html).
Service entries are retained so JDBC discovery works from the packaged JAR.
