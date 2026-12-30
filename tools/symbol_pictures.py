"""Draws the small signs on the dial as white pictures, for the app and the watch face package.

Needs Pillow and rsvg-convert. Run from the project root: python3 tools/symbol_pictures.py
"""
import io
import subprocess
from pathlib import Path

from PIL import Image

WIDTH, HEIGHT = 96, 95  # not square, because the package finds its preview by that
TARGET = Path("shared/res/drawable-nodpi")
SYMBOLS = {
    "alarm": "M12 7.5v5.2l3 2M12 4.5a8 8 0 1 0 .01 0M4.6 3.2L2.2 5.4M19.4 3.2l2.4 2.2",
    "calendar": "M5.5 5h13a1.8 1.8 0 0 1 1.8 1.8v11.4a1.8 1.8 0 0 1-1.8 1.8h-13a1.8 1.8 0 0 1-1.8-1.8v-11.4a1.8 1.8 0 0 1 1.8-1.8zM3.7 10h16.6M8 3v3.6M16 3v3.6",
    "message": "M5 4.5h14a2 2 0 0 1 2 2v8.6a2 2 0 0 1-2 2h-8l-4.6 3.6v-3.6h-1.4a2 2 0 0 1-2-2v-8.6a2 2 0 0 1 2-2z",
    "music": "M9 17.6v-12l10-2v11.8M9 17.6a2.6 2.3 0 1 1-5.2 0a2.6 2.3 0 1 1 5.2 0M19 15.4a2.6 2.3 0 1 1-5.2 0a2.6 2.3 0 1 1 5.2 0",
    "call": "M6.6 3.6h3l1.5 4.2l-2 1.6a12 12 0 0 0 5.5 5.5l1.6-2l4.2 1.5v3a2 2 0 0 1-2.2 2c-7.4-.6-13-6.2-13.6-13.6a2 2 0 0 1 2-2.2z",
    "settings": "M4 7.5h7M17 7.5h3M4 16.5h3M13 16.5h7M14 5a2.5 2.5 0 1 0 .01 0M10 14a2.5 2.5 0 1 0 .01 0",
    "battery": "M7.5 5.5h9a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1-1.5 1.5h-9a1.5 1.5 0 0 1-1.5-1.5v-12a1.5 1.5 0 0 1 1.5-1.5zM10 3h4M9.5 16.8h5M9.5 13.4h5",
    "heart": "M12 19.8c-5.4-3.8-8.4-6.9-8.4-10.7a4.5 4.5 0 0 1 8.4-2.3a4.5 4.5 0 0 1 8.4 2.3c0 3.8-3 6.9-8.4 10.7z",
    "steps": "M13.4 5.2a1.6 1.6 0 1 0 .01 0M8 11.8l3-2.6l2.6.6l1.6 2.6l2.8.8M12 10.6l-1.2 4.2l3 2.2l.6 4M10.4 16.4l-1.6 2.4l-3 .6",
}
CLOUD = "M7.6 {0}h8.8a3.6 3.6 0 0 0 .5-7.1a5.1 5.1 0 0 0-9.8-.6a3.9 3.9 0 0 0 .5 7.7z"
SKIES = {
    "sun": "M12 8a4 4 0 1 0 .01 0M12 2.6v1.6M12 19.8v1.6M2.6 12h1.6M19.8 12h1.6M5.4 5.4l1.1 1.1M17.5 17.5l1.1 1.1M5.4 18.6l1.1-1.1M17.5 6.5l1.1-1.1",
    "moon": "M19.5 14.2a8 8 0 1 1-9.7-9.7a6.4 6.4 0 0 0 9.7 9.7z",
    "partly": CLOUD.format(19.5) + "M4.6 9.6a4.4 4.4 0 0 1 5.2-4.9M8 1.4v.6M2.4 4.2l.6.5",
    "clouds": CLOUD.format(17.5),
    "fog": "M4 8.5h16M6.5 12.5h13M4 16.5h11.5",
    "rain": CLOUD.format(14.5) + "M8.6 18l-1 2.6M12.6 18l-1 2.6M16.6 18l-1 2.6",
    "snow": CLOUD.format(14.5) + "M8 18.4v.01M12 20.6v.01M16 18.4v.01",
    "thunder": CLOUD.format(14) + "M12.8 16l-2.4 3h3l-2.2 3",
    "wind": "M3.5 9h10.5a2.6 2.6 0 1 0-2.6-2.6M3.5 13h14.5a2.6 2.6 0 1 1-2.6 2.6M3.5 17h6.5",
}
PICTURES = {f"sign_{name}": path for name, path in SYMBOLS.items()} | {f"sky_{name}": path for name, path in SKIES.items()}
for name, path in PICTURES.items():
    svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="{path}" fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>'
    png = subprocess.run(["rsvg-convert", "-w", str(WIDTH), "-h", str(WIDTH)], input=svg.encode(), capture_output=True, check=True).stdout
    picture = Image.open(io.BytesIO(png)).convert("LA").crop((0, 0, WIDTH, HEIGHT))
    white = Image.new("LA", picture.size, (255, 0))
    white.putalpha(picture.getchannel("A"))
    white.save(TARGET / f"wm_{name}.png", optimize=True)
