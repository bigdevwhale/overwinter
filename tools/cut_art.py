"""Cuts the painted art (art/sheets, from tools/gen_art.py) into res/drawable-nodpi (#7).

    python tools/cut_art.py

Landscapes <land>_<season>.png → land_<land>_<season>.webp, 1200 px wide.
buildings.png (4×4) → b_<name>.webp; animals.png (4×6) → a_<land>_<fox|bear|owl|deer>.webp.
The magenta is keyed out and each sprite cropped to its picture, standing on its bottom edge.
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SHEETS = ROOT / "art" / "sheets"
OUT = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"

BUILDINGS = ["hut", "screen", "vane", "mast", "radio", "windmill", "dog", "banya", "balloon", "greenhouse", "beacon", "dome",
             "helipad", "icebreaker", "crates", "bench"]
LANDS = ["polar", "island", "tundra", "desert", "mountains", "taiga"]
ANIMALS = ["fox", "bear", "owl", "deer"]


def key(im):
    im = im.convert("RGBA")
    px = im.load()
    w, h = im.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            # magenta and its soft fringe
            if r > 150 and b > 150 and g < 120:
                px[x, y] = (0, 0, 0, 0)
            elif r > 120 and b > 120 and g < r - 60 and g < b - 60:
                px[x, y] = (r, g, b, max(0, 255 - (min(r, b) - g) * 2))
    return im


def cells(path, cols, rows, names, prefix, size):
    im = key(Image.open(path))
    w, h = im.size
    cw, ch = w / cols, h / rows
    for i, n in enumerate(names):
        c, r = i % cols, i // cols
        cell = im.crop((int(c * cw), int(r * ch), int((c + 1) * cw), int((r + 1) * ch)))
        box = cell.getbbox()
        if not box:
            print("empty", n); continue
        cell = cell.crop(box)
        cell.thumbnail((size, size), Image.LANCZOS)
        cell.save(OUT / f"{prefix}{n}.webp", "WEBP", quality=90)
        print("cut", prefix + n, cell.size)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for f in sorted(SHEETS.glob("*_*.png")):
        land, season = f.stem.split("_", 1)
        if land not in LANDS:
            continue
        im = Image.open(f).convert("RGB")
        im = im.resize((1200, round(1200 * im.height / im.width)), Image.LANCZOS)
        im.save(OUT / f"land_{land}_{season}.webp", "WEBP", quality=86)
        print("cut", f.stem)
    if (SHEETS / "buildings.png").exists():
        cells(SHEETS / "buildings.png", 4, 4, BUILDINGS, "b_", 320)
    if (SHEETS / "animals.png").exists():
        cells(SHEETS / "animals.png", 4, 6, [f"{l}_{a}" for l in LANDS for a in ANIMALS], "a_", 240)


if __name__ == "__main__":
    main()
