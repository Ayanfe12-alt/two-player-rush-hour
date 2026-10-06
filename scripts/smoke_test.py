"""Exercise the packaged CLI in fresh processes, retaining transcripts for review.

Requires Python 3.9+ and an already packaged target/rushhour.jar. No application
source or user database is modified; fixtures go into a new temporary directory.
"""

import argparse
import json
from pathlib import Path
import sqlite3
import subprocess
import tempfile


def main():
    """Run asserted gameplay/editor/storage scenarios and print their outcomes."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", default="java", help="Java 17 executable")
    options = parser.parse_args()
    project = Path(__file__).resolve().parents[1]
    jar = project / "target/rushhour.jar"
    if not jar.is_file():
        parser.error("Build target/rushhour.jar with mvn package first")
    fixtures = Path(tempfile.mkdtemp(prefix="rushhour-final-smoke-"))
    outcomes = []

    def run(name, script, expected, *, level=None, database=None, absent=()):
        """Run one fresh JVM and assert independently specified output fragments."""
        command = [options.java, "-jar", str(jar),
                   str(level or project / "levels/default.txt"),
                   str(database or fixtures / (name + ".db"))]
        process = subprocess.run(command, input=script, encoding="utf-8",
                                 capture_output=True, cwd=project, timeout=20)
        (fixtures / (name + ".stdout.txt")).write_text(process.stdout, encoding="utf-8")
        (fixtures / (name + ".stderr.txt")).write_text(process.stderr, encoding="utf-8")
        assert process.returncode == 0, (name, process.stderr)
        for fragment in expected:
            assert fragment in process.stdout, (name, fragment, process.stdout)
        for fragment in absent:
            assert fragment not in process.stdout, (name, fragment)
        outcomes.append({"scenario": name, "status": "PASS"})
        return process

    invalid = run("invalid-input-and-immediate-win",
                  "oops\n1\nA SIDEWAYS 2\nA RIGHT text\nA RIGHT 0\nA UP 1\nA RIGHT 11\n5\n",
                  ["Invalid menu choice", "Invalid input:", "Invalid move:",
                   "Human moved: A RIGHT 11", "Winner: Human (A)", "Goodbye."],
                  absent=["Machine selected:"])
    for event in ["Game started", "Invalid attempt by A", "Human move:", "Winner: A", "Game ended"]:
        assert event in invalid.stderr, event

    run("opponent-hero-wins", "1\nB LEFT 10\n5\n",
        ["Human moved: B LEFT 10", "Winner: Machine (B)"], absent=["Machine selected:"])
    machine = run("human-first-machine-turn", "1\nA RIGHT 1\nMENU\n5\n",
                  ["Turn: Human (A)", "Human moved: A RIGHT 1", "Machine selected:"])
    assert machine.stdout.index("Human moved:") < machine.stdout.index("Machine selected:")
    assert "Machine move:" in machine.stderr

    blocked = fixtures / "blocked.txt"
    blocked.write_text("2 3\nA 0 0 2 H HERO_A\nB 1 0 2 H HERO_B\n"
                       "X 0 2 2 V NORMAL\nEXIT A RIGHT 0\nEXIT B RIGHT 1\n", encoding="utf-8")
    draw = run("blocked-pass-draw", "1\n5\n",
               ["Human (A) has no legal moves and passes.",
                "Machine (B) has no legal moves and passes.", "Draw: neither player has a legal move."],
               level=blocked, absent=["Move: <vehicle>", "Winner:"])
    assert "Draw: neither player has legal moves" in draw.stderr

    database = fixtures / "roundtrip.db"
    run("edit-rollback-and-save",
        "2\nPOSITION C 1 1\nORIENTATION C H\nPOSITION C 3 4\nLENGTH C 3\n"
        "CLEAR_EXIT A\nHERO A C\nEXIT A RIGHT 3\nSAVE\ncustom\nDONE\n5\n",
        ["Edit rejected:", "Previous draft unchanged.", "Saved new draft record #1"], database=database)
    # Independent SQL assertions verify stored values, not merely success messages.
    with sqlite3.connect(database) as connection:
        assert connection.execute("SELECT rows,columns,playable FROM boards WHERE id=1").fetchone() == (6, 12, 0)
        assert connection.execute("SELECT row,column,length,orientation,vehicle_type FROM vehicles "
                                  "WHERE board_id=1 AND vehicle_name='C'").fetchone() == (3, 4, 3, "HORIZONTAL", "HERO_A")
        assert connection.execute("SELECT vehicle_type FROM vehicles WHERE board_id=1 AND vehicle_name='A'").fetchone() == ("NORMAL",)
        assert connection.execute("SELECT side,boundary_index FROM exits WHERE board_id=1 AND hero_type='A'").fetchone() == ("RIGHT", 3)
    run("reopen-select-and-play-saved-board", "3\n1\n1\n1\nC RIGHT 8\n5\n",
        ["#1 custom 6x12 DRAFT", "Loaded saved board #1", "C: HERO_A HORIZONTAL length 3",
         "Human moved: C RIGHT 8", "Winner: Human (A)"], database=database)

    bad = fixtures / "invalid.txt"
    bad.write_text("2 3\nA 0 0 2 H HERO_A\nB 0 1 2 H HERO_B\n", encoding="utf-8")
    run("invalid-txt-fallback", "1\nA RIGHT 11\n5\n",
        ["Invalid level", "Using the hardcoded default board", "Winner: Human (A)"], level=bad)
    run("missing-txt-fallback", "1\nA RIGHT 11\n5\n",
        ["Could not load level", "Using the hardcoded default board", "Winner: Human (A)"],
        level=fixtures / "missing.txt")

    vertical = fixtures / "legacy-bom.txt"
    vertical.write_text("\ufeff# UTF-8 export\n4 4\nA 1 0 2 V HERO_A\nB 0 3 2 V HERO_B\n", encoding="utf-8")
    run("legacy-bom-vertical-level", "1\nA DOWN 3\n5\n",
        ["A: HERO_A VERTICAL length 2", "Winner: Human (A)"], level=vertical,
        absent=["Using the hardcoded default board"])
    run("menu-txt-loading", "3\n2\n" + str(vertical) + "\n1\nA DOWN 3\n5\n",
        ["Current draft set from TXT", "Winner: Human (A)"], absent=["Using the hardcoded default board"])
    run("database-error-preserves-board", "4\nfailed\n3\n1\n1\nA RIGHT 11\n5\n",
        ["Save failed:", "Load failed:", "Winner: Human (A)"],
        database=fixtures / "absent-parent/menu.db", absent=["Saved new", "Loaded saved"])
    run("incomplete-draft-gated-and-saved", "2\nREMOVE B\nDONE\n1\n4\nunfinished\n5\n",
        ["Cannot start game:", "Saved new draft record #1"], absent=["Turn: Human"])
    run("gameplay-eof", "1\n", ["Game stopped without a winner", "Input ended. Goodbye."],
        absent=["Machine selected:", "Winner:"])
    report = {"java": options.java, "jar": str(jar), "transcripts": str(fixtures), "outcomes": outcomes}
    (fixtures / "results.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
