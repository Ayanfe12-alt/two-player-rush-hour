# Rule and input assumptions

The following decisions fill gaps in the handover and follow the user's request.
Domain, placement, movement, exit, victory and random-selection portions are
implemented in stages 2–5, including turn flow, editor operations, loading and storage.

1. Model coordinates are zero-based: `(row, column)` starts at `(0, 0)` at the
   upper left; rows increase downwards and columns increase rightwards.
   Console display and input are also zero-based, with row and column labels
   and prompts stating valid ranges. A 6 x 12 board accepts rows 0–5 and columns
   0–11. Text files and SQLite use the same convention. Vehicle position is its
   topmost cell for vertical vehicles or leftmost cell for horizontal vehicles.
2. Each exit has a boundary side (`LEFT`, `RIGHT`, `TOP`, `BOTTOM`) and an index.
   LEFT/RIGHT use a row index; TOP/BOTTOM use a column index. Indices must lie
   within that boundary. Exit assignment is persisted, not inferred from a hero.
3. Only the hero assigned to an exit may cross it. Its orientation must align:
   horizontal for LEFT/RIGHT and vertical for TOP/BOTTOM. Neutrals and the other
   hero cannot use that exit. An assigned hero may be moved by either player.
4. Victory occurs only when the entire hero has passed through its assigned exit.
   Partial departure does not win. An exiting move may leave the hero partially
   outside, represented by its anchor position; its in-board cells still block
   others. The swept path must be empty inside the board. Distances are positive
   and bounded by complete departure, avoiding infinitely many equivalent moves.
   A new or edited board must have every vehicle fully inside the board.
5. Either player may move any vehicle. Victory belongs to Hero A (Human) or
   Hero B (Machine) according to the hero that exits, regardless of the mover.
   Human A starts. A turn is one vehicle sliding any positive legal distance.
6. A player with no legal moves passes. If neither can move, the game is a draw.
   With shared vehicle access, both players have the same legal move set; an
   empty set therefore permits immediate draw detection. A voluntarily refused
   or invalid move is not a forced pass.
7. Orientation is immutable during gameplay. The editor changes orientation by
   creating and validating a replacement vehicle, committing it only after the
   whole candidate board is valid; failed replacement leaves the original intact.

## Additional implementation decisions

- Board dimensions are positive N x M; 6 x 12 is the default, not a fixed limit.
  Length is a positive fixed integer, typically 2 or 3, that must fit when placed.
- Editing may temporarily omit heroes/exits; starting a game requires exactly
  one hero and one assigned exit per player, with compatible orientations.
- Board validates exit compatibility with both orientation and fixed lane:
  a horizontal hero must already occupy the exit's row; a vertical hero must
  already occupy its column, because sliding cannot change that lane. Drafts
  also reject incompatibility when both the hero and its exit are present.
- Each hero has a distinct boundary opening. Identifiers are case-sensitive
  console tokens using ASCII letters, digits, underscores or hyphens. Empty
  cells render as a dot. These additional domain choices are documented in
  `DOMAIN_MODEL.md`.
- RandomMachineStrategy chooses uniformly from distinct legal successor
  states; each generated move identifies one vehicle, direction and distance.
  Inject the random generator so legality and selection can be tested repeatably.
- Saved boards are level layouts, not suspended games. Preserve dimensions,
  vehicle identities, positions, lengths, orientations, roles and both exits.
  Add an `exits` relation to the handover's suggested boards/vehicles schema.
- The sample TXT lacks exits and appears concatenated. The line-based format uses
  `EXIT A|B LEFT|RIGHT|TOP|BOTTOM index`. With no EXIT records, derive A as RIGHT
  (horizontal) or BOTTOM (vertical), and B as LEFT (horizontal) or TOP (vertical),
  from the fixed hero row/column. If any explicit EXIT appears, both must be
  supplied. Invalid/incomplete levels load the hardcoded fallback with an
  explanation. See `levels/README.md`.
- SQLite saves create new records, including when names repeat. Drafts can save
  without completeness; the repository preserves draft/playable mode, and the
  console requires full validation before gameplay. Console loading opens saved
  layouts as editor drafts. Saving never resumes games.
- No repetition draw rule or advanced AI is requested. Do not silently introduce
  either. The user-directed staged plan replaces the handover's dated schedule.
  Implementation and final verification completed on 6 October 2026, before
  the handover's 12 October target. GitHub publication awaits explicit instruction.
