#!/usr/bin/env python3
"""Checks pictures.txt and writes the app's pictures.json. "--draw FILE.png" also draws them all (needs Pillow)."""
import json, sys
from pathlib import Path

HERE = Path(__file__).parent
SIZES = {"easy": 8, "medium": 10, "hard": 15}


def runs(line):
    return [len(r) for r in "".join(line).replace(".", " ").split()]


def options(clue, n):
    """Every way to fit the runs in n squares."""
    if not clue:
        yield "." * n
        return
    for gap in range(n - sum(clue) - len(clue) + 2):
        start = "." * gap + "#" * clue[0]
        if len(clue) == 1:
            yield start + "." * (n - len(start))
        else:
            for rest in options(clue[1:], n - len(start) - 1):
                yield start + "." + rest


def unsolved(rows):
    """Squares left open after looking at one row or column at a time, which is all a player should need."""
    n = len(rows)
    lines = [[r * n + c for c in range(n)] for r in range(n)] + [[r * n + c for r in range(n)] for c in range(n)]
    solution, known = "".join(rows), ["?"] * (n * n)
    fits = [list(options(runs(solution[i] for i in line), n)) for line in lines]
    changed = True
    while changed:
        changed = False
        for k, line in enumerate(lines):
            fits[k] = [f for f in fits[k] if all(known[i] in ("?", c) for i, c in zip(line, f))]
            for i, seen in zip(line, map(set, zip(*fits[k]))):
                if known[i] == "?" and len(seen) == 1:
                    known[i], changed = seen.pop(), True
    return known.count("?")


pictures, problems, counts = [], [], {}
for text in (HERE / "pictures.txt").read_text().splitlines():
    if text.startswith("="):
        _, level, title = text.split(" ", 2)
        counts[level] = counts.get(level, 0) + 1
        pictures.append({"id": f"{level}-{counts[level]}", "title": title, "level": level.upper(), "rows": []})
    elif text and not text.startswith("# "):
        half = text[:-1]
        pictures[-1]["rows"].append(
            half + half[::-1] if text[-1] == "|" else half + half[-2::-1] if text[-1] == "!" else text)
for p in pictures:
    n = SIZES[p["level"].lower()]
    if len(p["rows"]) != n or any(len(r) != n or set(r) - set("#.") for r in p["rows"]):
        problems.append(f"{p['id']} {p['title']}: not {n} by {n}")
    elif left := unsolved(p["rows"]):
        problems.append(f"{p['id']} {p['title']}: {left} squares need guessing")

if "--draw" in sys.argv:
    from PIL import Image, ImageDraw
    sheet = Image.new("RGB", (9 * 170, 4 * 190), "white")
    draw = ImageDraw.Draw(sheet)
    for k, p in enumerate(pictures):
        x, y, s = k % 9 * 170 + 8, k // 9 * 190 + 8, 150 // len(p["rows"])
        for r, row in enumerate(p["rows"]):
            for c, ch in enumerate(row):
                draw.rectangle([x + c * s, y + r * s, x + c * s + s, y + r * s + s], fill="black" if ch == "#" else "white", outline="#ccc")
        draw.text((x, y + 154), f"{p['id']} {p['title']}", fill="red")
    sheet.save(sys.argv[sys.argv.index("--draw") + 1])
if problems:
    sys.exit("\n".join(problems))
pack = {"app": "cozypuzzles-pack", "format": 1, "id": "builtin", "title": "Cozy Puzzles", "pictures": pictures}
(HERE / "../../app/src/main/assets/pictures.json").resolve().write_text(json.dumps(pack, indent=1) + "\n")
print(f"{len(pictures)} pictures, all solvable without guessing: {counts}")
