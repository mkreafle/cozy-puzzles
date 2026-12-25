#!/usr/bin/env python3
"""Joins grids.txt with the clue files, checks everything, and writes the app's crosswords.json."""
import collections, json, pathlib, re, sys

here = pathlib.Path(__file__).parent
problems = []


def entries(rows):
    """Numbered answers in standard crossword order: [(number, 'across' or 'down', word)]."""
    size, number, found = len(rows), 0, []
    white = lambda r, c: 0 <= r < size and 0 <= c < size and rows[r][c] != "#"
    for r in range(size):
        for c in range(size):
            starts = [(d, dr, dc) for d, dr, dc in (("across", 0, 1), ("down", 1, 0))
                      if white(r, c) and not white(r - dr, c - dc) and white(r + dr, c + dc)]
            number += bool(starts)
            for d, dr, dc in starts:
                word, a, b = "", r, c
                while white(a, b):
                    word, a, b = word + rows[a][b], a + dr, b + dc
                found.append((number, d, word))
    return found


clues = {}
for level in ("EASY", "MEDIUM", "HARD"):
    clues[level] = {}
    for line in (here / f"clues_{level.lower()}.txt").read_text().splitlines():
        if line.strip():
            word, text = line.split("|", 1)
            if word in clues[level]:
                problems.append(f"{level}: two lines for {word}")
            clues[level][word] = text.split(" ~ ")  # alternatives, used in turn

used, puzzles, counts = collections.Counter(), [], collections.Counter()
for line in (here / "grids.txt").read_text().splitlines():
    if not line or line.startswith("#"):
        continue
    level, title, grid = line.split("|")
    rows = grid.split("/")
    size = len(rows)
    counts[level] += 1
    if any(len(r) != size for r in rows):
        problems.append(f"{title}: not square")
        continue
    if [r[::-1] for r in rows[::-1]] and [[x == "#" for x in r] for r in rows] != [[x == "#" for x in r[::-1]] for r in rows[::-1]]:
        problems.append(f"{title}: not symmetrical")
    found = entries(rows)
    words = [w for _, _, w in found]
    if min(map(len, words)) < 3:
        problems.append(f"{title}: answer under 3 letters")
    for w in words:
        if words.count(w) > 1 or w + "S" in words or w + "ED" in words:
            problems.append(f"{title}: {w} is repeated")
    out = {"across": [], "down": []}
    for number, direction, word in found:
        options = clues[level].get(word)
        if not options:
            problems.append(f"{level} missing: {word}")
            continue
        text = options[used[level, word] % len(options)]
        used[level, word] += 1
        if re.search(rf"\b{word}", re.sub("[^A-Z ]", "", text.upper())):
            problems.append(f"{level}: clue gives away {word}")
        out[direction].append(text)
    puzzles.append({"id": f"{level.lower()}-{counts[level]}", "title": title, "level": level, "rows": rows, **out})
for level, words in clues.items():
    problems += [f"{level} unused: {w}" for w in words if not used[level, w]]
    texts = collections.Counter(t for w in words.values() for t in w)
    problems += [f"{level}: same clue twice: {t}" for t, n in texts.items() if n > 1]

print(dict(counts), "clues:", sum(used.values()))
if problems:
    sys.exit("\n".join(sorted(set(problems))))
(here / "../../app/src/main/assets/crosswords.json").write_text(json.dumps(
    {"app": "cozypuzzles-pack", "format": 1, "id": "builtin", "title": "Built in", "crosswords": puzzles},
    ensure_ascii=False, indent=1))
print("written")
