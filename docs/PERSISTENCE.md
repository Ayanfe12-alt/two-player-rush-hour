# SQLite layout persistence

BoardRepository is consumed by BoardEditor and CommandInterface.
SQLiteBoardRepository uses SQLite JDBC; no separate SQLite application is
required. The default file is `rushhour.db` in the working directory. The
optional second launch argument selects another file. Its parent directory
must exist. The database/schema are created on the first storage operation.

## Save and load semantics

Every `save(name, board)` creates a **new** record and returns its ID. Names are
nonblank display labels, not update keys; repeated names remain independent
saves. There is no update/delete API. Console saving reports the committed
ID. Selection lists IDs, names, dimensions and saved validation mode.

Save all dimensions, identifiers, anchors, lengths, orientations, roles, hero
assignments and exits. The repository preserves draft/playable mode exactly;
equality and rendered layout match after reload. Incomplete drafts are supported.
The console opens loaded layouts as editor drafts and requires `asPlayable()`
validation before starting. Runtime exits, winners and turns are not saved:
records are levels, not suspended sessions.

## Schema and resources

| Relation | Columns and keys |
| --- | --- |
| boards | id primary key, name, rows, columns, playable flag |
| vehicles | board_id foreign key, vehicle_name; composite primary key; row, column, length, orientation, vehicle_type |
| exits | board_id foreign key, hero_type (A/B); composite primary key; side, boundary_index; unique opening within a board |

Both child relations cascade on board deletion. Each operation opens its own
connection, enables foreign keys and sets a 5-second busy timeout. Connections,
statements and result sets use try-with-resources. Input values use prepared
parameters; schema statements contain no user text.

Save inserts metadata and children in one transaction. Child-insert or commit
failure rolls back the operation. Load uses a read transaction so all rows form
one consistent snapshot, then validates the reconstructed Board. Invalid stored
layouts throw SQLException. Rollback/close failures retain original diagnostic
context where available. No persistent connection is held; a newly opened
repository can immediately load earlier saves.

Console errors report failure and retain the draft. No success message appears
before a save commits or a load validates. Absent IDs return Optional.empty.
Invalid TXT files have a documented hardcoded fallback; database failures do not.

Temporary-database tests check new-instance round trips, repeated names, drafts,
quoted names, corrupt-layout rejection, foreign keys/cascades and rollback after
a forced child-insert failure. A packaged-JAR smoke test saves in one process,
then reopens, lists/selects and plays the edited board in another process.
