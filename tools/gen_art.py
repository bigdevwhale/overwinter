"""Generates the station's painted art with the Codex CLI image tool (#7): the landscapes and the sprites.

Codex saves images into ~/.codex/generated_images/<session>/; the run's own image is copied to art/sheets/<id>.png.
Sheets already there are skipped. Cut into res/drawable-nodpi with tools/cut_art.py.

    python tools/gen_art.py              # everything missing
    python tools/gen_art.py polar_winter # only these
"""
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "art" / "sheets"
GEN = Path.home() / ".codex" / "generated_images"

STYLE = (
    "Style: a hand-painted storybook illustration in soft gouache and watercolour, like an old illustrated book about "
    "explorers and weather stations; gentle brush texture, calm muted natural palette, soft light, no harsh outlines, "
    "no neon, no glossy 3D, quiet and cosy."
)

LAND = """Use your image generation tool to create ONE image. Do nothing else (no file copying).

Image: a wide landscape backdrop for a weather-station diary app, seen from the side like a stage set. Landscape 3:2.
""" + STYLE + """
Composition, IMPORTANT: the sky fills the upper part; the horizon and far scenery sit at about 60-70% of the height;
the lower third is flat open ground, even and empty from left to right (a small weather station will be placed on it later).
Keep the middle and the ground completely free of buildings, people, animals, vehicles, signs and text.
Scene: {scene}. Season: {season}. Daytime, {sky}."""

LANDS = {
    "polar": ("a polar coast in the far north: a strip of cold sea on the left, low rounded white hills on the right, a flat snowy plain in front",
              {"winter": ("deep winter, thick snow everywhere, blue shadows", "a pale clear winter sky"),
               "spring": ("polar spring, snow melting in patches, ice breaking up on the sea", "a soft bright sky"),
               "summer": ("short polar summer, tundra moss and small flowers showing through thin snow patches, open dark sea", "a light summer sky"),
               "autumn": ("polar autumn, first snow over brown and rust tundra, grey sea", "an overcast silvery sky")}),
    "island": ("a small island in a warm ocean: turquoise sea on both sides to the horizon, a few palm trees at the edges, a flat sandy beach in front",
               {"winter": ("the cooler rainy season, windswept palms, a darker sea with white crests", "a cloudy sky"),
                "spring": ("fresh green season, flowering bushes at the edges", "a clear bright sky"),
                "summer": ("hot dry season, pale sand, bright turquoise water", "a deep blue sky"),
                "autumn": ("stormy season, heavy waves far out, wet sand", "a dramatic cloudy sky")}),
    "tundra": ("an open tundra plain with small lakes and low hills far away, a flat mossy plain in front",
               {"winter": ("winter, snow over the whole plain, frozen lakes", "a low winter sun"),
                "spring": ("spring, melting snow, lakes full of meltwater, the first green", "a fresh sky"),
                "summer": ("summer, green and ochre moss, cotton grass, blue lakes", "a long light summer sky"),
                "autumn": ("autumn, the tundra in red, orange and gold, berries", "a clear cool sky")}),
    "desert": ("a sandy desert: soft dunes far away, a few cacti and dry shrubs at the edges, flat hard sand in front",
               {"winter": ("the cool season, pale sand, long shadows", "a pale cool sky"),
                "spring": ("a rare desert bloom, small flowers among the cacti", "a clear sky"),
                "summer": ("the hot season, shimmering heat over the dunes, golden sand", "a hazy hot sky"),
                "autumn": ("the windy season, sand drifting off the dune crests", "a dusty amber sky")}),
    "mountains": ("a high mountain valley: snowy peaks far away, pine slopes at the sides, a flat alpine meadow in front",
                  {"winter": ("winter, deep snow on the meadow and the pines", "a crisp blue sky"),
                   "spring": ("spring, snow left only on the peaks, a meadow with crocuses", "a fresh sky"),
                   "summer": ("summer, a green flowering alpine meadow", "a bright sky with small clouds"),
                   "autumn": ("autumn, golden larches, first snow on the peaks", "a clear autumn sky")}),
    "taiga": ("a clearing in a northern taiga forest: dark spruces and birches all around at the edges and far behind, a flat forest clearing in front",
              {"winter": ("winter, the spruces heavy with snow, a snowy clearing", "a soft winter sky"),
               "spring": ("spring, melting snow, young green birch leaves", "a fresh sky"),
               "summer": ("summer, a green clearing with ferns and flowers", "a warm summer sky"),
               "autumn": ("autumn, golden birches among dark spruces, fallen leaves", "a calm autumn sky")}),
}

SHEET = """Use your image generation tool to create ONE image. Do nothing else (no file copying).

Image: {what} for a weather-station diary app.
""" + STYLE + """
Layout: {cols} columns x {rows} rows of equal square cells on a flat solid pure magenta (#FF00FF) background. One subject per cell,
centered, standing on the bottom third of its cell, seen from the side at the same small scale; a soft small shadow under it is fine;
nothing touches the cell borders. No text, no letters, no numbers, no grid lines, no people.
Subjects in order (left to right, top to bottom):
{items}"""


def sheet(what, cols, rows, items):
    return SHEET.format(what=what, cols=cols, rows=rows, items="\n".join(f"{i + 1}) {t}" for i, t in enumerate(items)))


JOBS = {}
for land, (scene, seasons) in LANDS.items():
    for season, (sdesc, sky) in seasons.items():
        JOBS[f"{land}_{season}"] = LAND.format(scene=scene, season=sdesc, sky=sky)

JOBS["buildings"] = sheet("a sheet of the buildings and things of a small cosy weather station, all in one matching style, wood painted red and white", 4, 4, [
    "a small red wooden station hut with a white pitched roof, a little chimney and two warm windows",
    "a white louvred Stevenson screen weather box on four thin legs",
    "a tall thin weather vane with a wind sock",
    "a slim radio mast with guy wires and a small platform",
    "a little radio cabin with a dish antenna on the roof",
    "a small wind turbine with three blades on a pole",
    "a wooden dog kennel with a sleeping friendly husky beside it",
    "a small log sauna hut with a stove pipe",
    "a white weather balloon with a tiny instrument box, floating",
    "a small arched greenhouse with plants inside",
    "a red and white striped beacon tower with a lamp on top",
    "a white observatory dome on a low round base",
    "a round helipad mark on the ground with a small red-white helicopter",
    "a small red icebreaker ship, seen from the side",
    "a stack of wooden crates and a fuel barrel",
    "a little wooden bench with a lantern",
])

ANIMALS = {
    "polar": ["an arctic fox, white", "a polar bear", "a snowy owl perched on a stump", "a reindeer"],
    "island": ["a red crab", "a big sea turtle", "a white seagull on a post", "a small island goat"],
    "tundra": ["an arctic fox in summer brown", "a brown bear", "a snowy owl on a rock", "a reindeer with antlers"],
    "desert": ["a fennec fox with big ears", "a camel", "a small owl on a cactus", "a gazelle"],
    "mountains": ["a red fox", "a brown bear", "an eagle owl on a rock", "an ibex with curved horns"],
    "taiga": ["a red fox", "a brown bear", "a great grey owl on a stump", "an elk (moose)"],
}
JOBS["animals"] = sheet("a sheet of 24 wild animals visiting a weather station, 4 for each of 6 landscapes, all in one matching style, calm and natural (not cartoonish)", 4, 6,
                        [a for land in ANIMALS for a in ANIMALS[land]])


def image_of(output):
    m = re.search(r"session id:\s*([0-9a-f-]+)", output)
    if not m:
        return None
    pngs = sorted((GEN / m.group(1)).glob("*.png"), key=lambda p: p.stat().st_mtime)
    return pngs[-1] if pngs else None


def run(name, prompt):
    dst = OUT / f"{name}.png"
    if dst.exists():
        print("skip", name, flush=True)
        return
    r = subprocess.run([shutil.which("codex.cmd") or shutil.which("codex") or "codex", "exec", "--skip-git-repo-check", "--sandbox", "read-only", "-"],
                       input=prompt, text=True, encoding="utf-8", capture_output=True, cwd=str(ROOT))
    p = image_of(r.stdout + r.stderr)
    if p is None:
        print("FAIL", name, r.stdout[-300:], r.stderr[-300:], flush=True)
        return
    shutil.copy(p, dst)
    print("ok", name, flush=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    want = sys.argv[1:]
    for name, prompt in JOBS.items():
        if want and name not in want:
            continue
        run(name, prompt)


if __name__ == "__main__":
    main()
