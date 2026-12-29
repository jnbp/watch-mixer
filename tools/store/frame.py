#!/usr/bin/env python3
"""Turns the raw screenshots into the pictures for Google Play: a caption above, the phone below.

    python3 tools/store/frame.py <folder of screenshots.py> [fastlane metadata folder]

Needs Chrome. Every picture is 1080 x 1920 pixels.
"""
import os
import shutil
import subprocess
import sys
import tempfile
from html import escape

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
CAPTIONS = {
    "1_discover": ("Mix your own watch face", "Mix dir dein Zifferblatt"),
    "2_mixer": ("Change every part", "Ändere jedes Teil"),
    "8_apart": ("Your watch in 3D", "Deine Uhr in 3D"),
    "own_colors": ("Your colours, your mix", "Deine Farben, dein Mix"),
    "nature": ("Landscapes, weather, moon", "Landschaft, Wetter, Mond"),
    "4_looks": ("All your looks in one face", "Alle Looks in einem Zifferblatt"),
    "5_watch": ("Fields for what matters", "Felder für das, was zählt"),
    "6_colors": ("Light, dark, all black", "Hell, dunkel, ganz schwarz"),
}
PAGE = """<!DOCTYPE html><meta charset="utf-8"><style>
@font-face {{ font-family: Caption; src: url("file://{root}/shared/res/font/wm_jost.ttf") }}
body {{ margin: 0; width: 1080px; height: 1920px; overflow: hidden; background: {back}; color: {ink}; font-family: Caption }}
h1 {{ margin: 0; height: 340px; padding: 0 90px; display: flex; align-items: center; justify-content: center; text-align: center; font-size: 82px; line-height: 1.08; letter-spacing: -1.5px; font-weight: 500; text-wrap: balance }}
img {{ display: block; width: 660px; margin: 0 auto; border-radius: 60px; border: 14px solid {rim}; box-shadow: 0 30px 80px rgba(12, 30, 62, .25) }}
</style><h1>{caption}</h1><img src="file://{picture}">"""


def main(raw, metadata=os.path.join(ROOT, "fastlane", "metadata", "android")):
    chrome = next(filter(None, map(shutil.which, ("google-chrome", "google-chrome-stable", "chromium"))))
    for index, locale in enumerate(("en-US", "de-DE")):
        target = os.path.join(metadata, locale, "images", "phoneScreenshots")
        os.makedirs(target, exist_ok=True)
        for old in os.listdir(target):
            os.remove(os.path.join(target, old))
        # Google Play shows them in the order of their names.
        for number, (name, captions) in enumerate(CAPTIONS.items(), 1):
            file = f"{number}_{name.lstrip('0123456789_')}.png"
            dark = name == "6_colors"
            page = PAGE.format(
                root=ROOT, caption=escape(captions[index]), picture=os.path.abspath(os.path.join(raw, locale, name + ".png")),
                back="#0C1E3E" if dark else "#E9EEF7", ink="#FFFFFF" if dark else "#0C1E3E", rim="#2A3A5A" if dark else "#0C1E3E",
            )
            with tempfile.TemporaryDirectory() as folder:
                html = os.path.join(folder, "page.html")
                with open(html, "w", encoding="utf-8") as f:
                    f.write(page)
                subprocess.run(
                    [chrome, "--headless", "--no-sandbox", "--hide-scrollbars", "--allow-file-access-from-files", "--window-size=1080,1920",
                     f"--user-data-dir={folder}/profile", f"--screenshot={os.path.join(target, file)}", f"file://{html}"],
                    check=True, capture_output=True, timeout=120,
                )


if __name__ == "__main__":
    main(*sys.argv[1:])
