# Puzzle packs

A pack is one JSON text file with extra puzzles. In the app: **My Puzzles → Add from a file**.
`spring-birds.json` in this folder is a working example to copy.

| Field | Meaning |
|---|---|
| `app` | Always `cozypuzzles-pack` |
| `format` | Always `1` |
| `id` | Letters, numbers, `-` and `_`. Loading a pack with the same `id` replaces the old copy. `mine` is reserved for lists saved from the app |
| `title` | Shown in the app, up to 40 characters |
| `wordLists` | Word lists, each with its own `id`, `title` and `words` |
| `crosswords` | Crosswords, described below |
| `pictures` | Pictures for Picture Logic, described below |

A pack needs at least one puzzle of any kind.

Rules for words:

- 3 to 15 letters, and at least 3 words per list
- Spaces, hyphens, apostrophes and accents are fine; numbers are not
- Easy boards only fit words of up to 8 letters, and Medium up to 12
- For full-size puzzles at every difficulty, aim for 16 or more words, including at least 6 short ones

## Crosswords

```json
{
  "id": "tiny", "title": "Tiny", "level": "easy",
  "rows": ["CAB", "ARE", "TED"],
  "across": ["Taxi", "\"There you ___!\"", "Lasso of TV"],
  "down": ["It purrs", "Period in history", "Place to sleep"]
}
```

- `rows` holds the answers, with `#` for black squares. The grid must be square, 3 to 21 wide
- `across` and `down` list the clues in number order. The app works out the numbers itself
- `level` is `easy`, `medium` or `hard`

## Pictures

```json
{
  "id": "little-heart", "title": "Little Heart", "level": "easy",
  "rows": [".#.#.", "#####", "#####", ".###.", "..#.."]
}
```

- `#` is a filled square and `.` is an empty one. The picture must be square, 5 to 20 wide
- The app works out the number clues itself
- It must be solvable without guessing. The app checks this, and changing a square or two usually fixes it
- The title is only shown once the picture is finished

## Checking

The app checks the whole file first. If anything is wrong it says what, and changes nothing.
