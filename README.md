# Two-Player Rush Hour

Java 17 command-line project based on the complete
`Rush_Hour_Project_Handover_Resent.docx` (18 sections and five tables).
**Stages 1 and 2 are complete: scaffolding and immutable domain model. The game
is not playable yet; a playable board is a validated starting layout.**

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
game-event logs will be added with gameplay.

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
- `levels/README.md`: planned level file contract; no loader yet.
- `docs/REQUIREMENTS.md`: checklist and all six marking categories.
- `docs/IMPLEMENTATION_PLAN.md`: staged implementation and acceptance gates.
- `docs/ASSUMPTIONS.md`: explicit rule and input decisions.
- `docs/DOMAIN_MODEL.md`: API, validation, rendering and editor/gameplay boundaries.
- `docs/VERIFICATION.md`: recorded setup and domain verification.
- `.gitignore`: Maven, database, log, IDE and OS exclusions.

The Factory pattern is implemented and used by Board editor repositioning.
Strategy and Repository remain planned for stages 4 and 5. Immutable values and
validated board snapshots form the domain foundation; no game engine or menu
has been added yet.

Git is local only. No remote, GitHub repository or push is part of these stages.
The handover's Mac/IntelliJ choice is an IDE preference; this Maven project is
platform independent and was scaffolded on Windows. Sensible local commits can
be made after reviewing each stage; publication needs a separate instruction.

## Build references

Executable manifest and service merging follow the Apache Maven documentation:
[executable JAR](https://maven.apache.org/components/plugins/maven-shade-plugin/examples/executable-jar.html)
and [resource transformers](https://maven.apache.org/components/plugins/maven-shade-plugin/examples/resource-transformers.html).
Service entries are retained so JDBC discovery works from the packaged JAR.
