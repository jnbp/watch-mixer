"""Draws the hands that are no plain bars as white pictures for the watch face package.

The corner points are the ones of PictureHand in Scene.kt. Needs Pillow. Run from the project root:
python3 tools/hand_pictures.py
"""
import re
from pathlib import Path

from PIL import Image, ImageDraw

SCALE = 5  # pixels per unit
SMOOTH = 8  # drawn larger, then scaled down
LEFT, TOP, WIDTH, HEIGHT = -6, -84, 12, 100

source = Path("app/src/main/java/io/github/jnbp/watchmixer/face/Scene.kt").read_text()
target = Path("watchface/src/main/res/drawable-nodpi")
for name, numbers in re.findall(r'\("(hand_\w+)", ([^)]*)\)', source):
    values = [float(value.strip().rstrip("f")) for value in numbers.split(",")]
    points = [((x - LEFT) * SCALE * SMOOTH, (y - TOP) * SCALE * SMOOTH) for x, y in zip(values[::2], values[1::2])]
    mask = Image.new("L", (WIDTH * SCALE * SMOOTH, HEIGHT * SCALE * SMOOTH), 0)
    ImageDraw.Draw(mask).polygon(points, fill=255)
    picture = Image.new("RGBA", (WIDTH * SCALE, HEIGHT * SCALE), (255, 255, 255, 0))
    picture.putalpha(mask.resize(picture.size, Image.LANCZOS))
    picture.save(target / f"{name}.png", optimize=True)
