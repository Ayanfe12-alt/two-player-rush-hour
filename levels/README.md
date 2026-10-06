# Level files

Stage 5 will add `default.txt` and the loader. Stage 4's DefaultBoard provides
the hardcoded playable console layout; no external level file is parsed yet.
The handover example loses its line breaks and omits exits. The proposed text
format will use one board header (`rows columns`), one vehicle per line
(`id row column length H|V HERO_A|HERO_B|NORMAL`), and explicit assigned exit
records. See `docs/ASSUMPTIONS.md` for coordinates and exit semantics.
