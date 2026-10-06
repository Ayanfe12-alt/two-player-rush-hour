# TXT level format

UTF-8 (optional leading BOM), one record per line, zero-based coordinates. Blank lines and `#` comments
(including end-of-line comments) are ignored. Tokens are case-sensitive.

The first non-comment record is `rows columns`, both positive integers.
Vehicle records use the handover syntax:

```text
vehicleId row column length H|V HERO_A|HERO_B|NORMAL
```

Anchor is the leftmost horizontal cell or topmost vertical cell. Identifiers
use letters, digits, underscores or hyphens; `EXIT` is reserved as a record
keyword. Length is positive. Identifiers and each hero role are unique.
Vehicles must fit entirely inside without overlapping.

Explicit exit records use `EXIT A|B LEFT|RIGHT|TOP|BOTTOM index`:

```text
EXIT A RIGHT 1
EXIT B LEFT 4
```

LEFT/RIGHT use a row index and a horizontal hero in that row. TOP/BOTTOM use
a column index and a vertical hero in that column. Each hero gets exactly one
compatible exit. Records may be interleaved with vehicles after the header.

## Legacy files without exits

If there are **no** EXIT records, derive them from the heroes' fixed lanes:

| Hero | Horizontal | Vertical |
| --- | --- | --- |
| HERO_A | RIGHT at its row | BOTTOM at its column |
| HERO_B | LEFT at its row | TOP at its column |

Derived layouts still undergo full playable validation with exactly one hero
per player. If any explicit EXIT record exists, both exits must be supplied;
mixed explicit/derived configurations are rejected.

## Default and fallback

`default.txt` matches `DefaultBoard.create()` exactly. Missing/unreadable files,
malformed syntax or invalid layouts display a message naming the file and load
the hardcoded default. `BoardLoader.load` is strict and throws IOException;
`loadOrDefault` supplies the console/Main fallback. Invalid TXT is never partly
applied. Database errors instead preserve the current draft without fallback.
