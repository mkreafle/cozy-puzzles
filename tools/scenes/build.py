#!/usr/bin/env python3
"""Checks objects.txt, scenes.txt, decor.txt and windows.txt and writes the app's scenes.json. "--draw DIR" also draws them (needs librsvg)."""
import json, re, sys
from pathlib import Path

HERE = Path(__file__).parent


def expand(path):
    def ellipse(x, y, rx, ry):
        return f"M{x - rx:g} {y:g} a{rx:g} {ry:g} 0 1 0 {2 * rx:g} 0 a{rx:g} {ry:g} 0 1 0 {-2 * rx:g} 0Z"

    def shape(m):
        v = [float(n) for n in m[2].split(",")]
        if m[1] == "O":
            return ellipse(v[0], v[1], v[2], v[2])
        if m[1] == "E":
            return ellipse(*v)
        return f"M{v[0]:g} {v[1]:g} h{v[2]:g} v{v[3]:g} h{-v[2]:g}Z"

    path = re.sub(r"([OER])\(([^)]*)\)", shape, path)
    assert re.fullmatch(r"[MmLlHhVvCcQqAaZz0-9 .\-]+", path) and path[0] == "M", path
    return path


def blocks(file, mark):
    for line in (HERE / file).read_text().splitlines():
        if line.startswith(mark):
            yield [part.strip() for part in line[1:].split("|")], (rest := [])
        elif line and not line.startswith("#"):
            rest.append(line)


def strokes(lines):
    return [[kind, expand(path)] for kind, path in (line.split(" ", 1) for line in lines) if re.fullmatch("b[0-5]?|w|l|k", kind)]


objects = {}
for (key, name, box, size, tint), lines in list(blocks("objects.txt", "@")) + list(blocks("decor.txt", "@")):
    assert key not in objects, key
    assert lines, key
    w, h = map(int, box.split())
    objects[key] = {"id": key, "name": "" if name == "-" else name, "w": w, "h": h, "size": float(size), "tint": int(tint), "art": strokes(lines)}
scenes = []
for (key, title, scenery, without), lines in list(blocks("scenes.txt", "=")):
    assert all(k in objects for k in (scenery + " " + without).split()), key
    scenes.append({
        "id": key, "title": title, "scenery": scenery.split(),
        "hide": [k for k, o in objects.items() if o["name"] and k not in (scenery + " " + without).split()],
        "art": strokes(lines),
        "surfaces": [list(map(int, line[2:].split())) for line in lines if line[0] == "s"],
    })
windows = {key: {"sky": sky, "art": strokes(lines)} for (key, sky), lines in list(blocks("windows.txt", "~"))}
out = {"objects": list(objects.values()), "scenes": scenes, "windows": windows}
(HERE / "../../app/src/main/assets/scenes.json").resolve().write_text(json.dumps(out, indent=1) + "\n")
print(f"{sum(bool(o['name']) for o in objects.values())} objects to find, {len(scenes)} scenes,",
      ", ".join(f"{len(s['hide'])} in {s['id']}" for s in scenes))

if "--draw" in sys.argv:
    import gi
    gi.require_version("Rsvg", "2.0")
    from gi.repository import Rsvg
    import cairo
    tints = ["#BFE3D0", "#F6D58E", "#F3BFC9", "#BCD7F2", "#D9C8F0", "#F5C7A5"]

    def svg(art, tint, scale=1.0, line=3.0):
        fill = {"b": tint, "w": "#fff", "l": "none", "k": "#1c2622"}
        return "".join(f'<path d="{d}" fill="{tints[int(k[1])] if k[1:] else fill[k]}" stroke="#1c2622" stroke-width="{line / scale}" stroke-linejoin="round" stroke-linecap="round"/>' for k, d in art)

    def save(body, w, h, name):
        doc = f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}"><rect width="100%" height="100%" fill="#fff"/>{body}</svg>'
        surface = cairo.ImageSurface(cairo.FORMAT_RGB24, w, h)
        box = Rsvg.Rectangle()
        box.width, box.height = w, h
        Rsvg.Handle.new_from_data(doc.encode()).render_document(cairo.Context(surface), box)
        surface.write_to_png(str(Path(sys.argv[sys.argv.index("--draw") + 1]) / name))

    body = ""
    for i, o in enumerate(objects.values()):
        s = min(130 / o["w"], 130 / o["h"])
        x, y = i % 11 * 160 + 15, i // 11 * 175 + 10
        body += f'<g transform="translate({x},{y}) scale({s})">{svg(o["art"], tints[o["tint"]], s)}</g><text x="{x}" y="{y + 152}" font-size="15">{o["name"] or o["id"]}</text>'
    save(body, 1770, (len(objects) + 10) // 11 * 175, "objects.png")
    body = ""
    for i, s in enumerate(scenes):
        marks = "".join(f'<path d="M{a} {y}H{b}" stroke="red" stroke-width="3"/><path d="M{a} {y}v{-h}" stroke="red"/>' for a, b, y, h in s["surfaces"])
        body += f'<g transform="translate({i * 720},0) scale(.7)">{svg(s["art"], "#e8efe9", 1, 2.5)}{marks}</g>'
    save(body, 2160, 700, "scenes.png")
    body = ""
    for i, (key, v) in enumerate(windows.items()):
        back = "#fff" if not v["sky"].isdigit() else tints[int(v["sky"])]
        body += f'<g transform="translate({i % 3 * 620 + 10},{i // 3 * 200 + 10}) scale(.6)"><clipPath id="c{i}"><path d="M60 24H940V250H60Z"/></clipPath><path d="M60 24H940V250H60Z" fill="{back}" fill-opacity=".5"/><g clip-path="url(#c{i})">{svg(v["art"], "#fff")}</g></g>'
    save(body, 1870, (len(windows) + 2) // 3 * 200, "windows.png")
