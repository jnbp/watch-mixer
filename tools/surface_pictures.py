"""Draws the surfaces that are no plain shapes, for the app and the watch face package.

White pictures that get their colour when they are drawn: textures as light patterns, landscapes as
one picture for each row of hills. Needs Pillow and NumPy. Run from the project root:
python3 tools/surface_pictures.py
"""
from pathlib import Path

import numpy as np
from PIL import Image

WIDTH, HEIGHT = 450, 448  # not square, because the package finds its preview by that
SMOOTH = 3
TARGET = Path("shared/res/drawable-nodpi")
PHOTO = Path("watchface/src/main/res/drawable-nodpi/wm_photo.png")


def save(name, strength):
    """Few steps of strength keep the files small."""
    alpha = np.clip(strength, 0, 1) * 255
    picture = np.full((*alpha.shape, 2), 255, np.uint8)
    picture[..., 1] = np.rint(alpha)
    Image.fromarray(picture, "LA").save(TARGET / f"wm_{name}.png", optimize=True)


def steps(strength, count, top):
    return np.rint(np.clip(strength, 0, 1) * count) / count * top


def landscape(name, row, heights):
    """Everything below the line of [heights], from the left edge to the right one, in parts of the dial."""
    lines = np.repeat(np.arange(HEIGHT * SMOOTH)[:, None], WIDTH * SMOOTH, 1)
    filled = (lines >= heights * HEIGHT * SMOOTH).astype(float)
    save(f"{name}_{row}", filled.reshape(HEIGHT, SMOOTH, WIDTH, SMOOTH).mean((1, 3)))


def smooth(values, width):
    kernel = np.hanning(width)
    return np.convolve(np.pad(values, width, mode="wrap"), kernel / kernel.sum(), "same")[width:-width]


def main():
    random = np.random.default_rng(7)
    y, x = np.mgrid[0:HEIGHT, 0:WIDTH].astype(float)
    x, y = x / WIDTH - 0.5, y / HEIGHT - 0.5
    distance, angle = np.hypot(x, y), np.arctan2(x, -y)

    # Boards from top to bottom, each with its own shade and grain.
    board = np.floor((x + 0.5) * 5).astype(int).clip(0, 4)
    offset = random.uniform(0, 9, 5)[board]
    shade = random.uniform(0.1, 0.5, 5)[board]
    bend = 0.05 * np.sin(y * 7 + offset * 3) + 0.03 * np.sin(y * 17 + offset)
    grain = 0.5 + 0.5 * np.sin((x * 5 % 1 + bend + offset) * 46)
    gap = np.abs(x * 5 + 0.5 - np.rint(x * 5 + 0.5)) < 0.012
    save("wood", np.where(gap, 0.42, steps(shade * 0.55 + grain * 0.4, 10, 0.3)))

    # Rays of light on brushed metal, strongest in four directions.
    fine = smooth(random.uniform(0, 1, 1440), 5)[((angle / (2 * np.pi) + 0.5) * 1439).astype(int)]
    light = 0.5 + 0.5 * np.cos(2 * (angle - 0.7))
    save("brushed", steps(light * 0.72 + fine * 0.28, 16, 0.34))

    dither = random.uniform(-0.5, 0.5, distance.shape)
    save("gradient", np.rint(np.clip((y + 0.5) * 0.44, 0, 1) * 48 + dither * 0.8) / 48)
    save("edge", np.rint(np.clip((distance - 0.16) / 0.36, 0, 1) ** 1.7 * 0.5 * 48 + dither * 0.8) / 48)

    across = np.linspace(0, 1, WIDTH * SMOOTH)
    wave = lambda count, start: np.sin((across * count + start) * 2 * np.pi)
    landscape("hills", 1, 0.60 - 0.045 * wave(1.1, 0.05) - 0.02 * wave(2.3, 0.4))
    landscape("hills", 2, 0.70 - 0.05 * wave(0.9, 0.55) - 0.012 * wave(2.6, 0.1))
    landscape("hills", 3, 0.82 - 0.04 * wave(1.2, 0.2))

    def ridge(peaks):
        return np.interp(across, [p[0] for p in peaks], [p[1] for p in peaks])

    landscape("mountains", 1, ridge([(0, 0.62), (0.13, 0.53), (0.22, 0.58), (0.4, 0.40), (0.52, 0.53), (0.6, 0.49), (0.75, 0.60), (0.88, 0.52), (1, 0.60)]))
    landscape("mountains", 2, ridge([(0, 0.70), (0.1, 0.72), (0.27, 0.59), (0.42, 0.70), (0.5, 0.67), (0.7, 0.54), (0.86, 0.68), (1, 0.64)]))
    landscape("mountains", 3, 0.82 - 0.03 * wave(1.3, 0.1) - 0.012 * wave(3.1, 0.3))
    landscape("sea", 1, np.full_like(across, 0.60))
    landscape("sea", 2, 0.70 - 0.014 * np.abs(wave(3.5, 0.1)))
    landscape("sea", 3, 0.81 - 0.018 * np.abs(wave(2.5, 0.35)))

    def houses(count, low, high, seed):
        heights = np.random.default_rng(seed).uniform(low, high, count)
        return heights[(across * count).astype(int).clip(0, count - 1)]

    landscape("city", 1, houses(17, 0.48, 0.62, 3))
    landscape("city", 2, houses(12, 0.62, 0.74, 5))
    landscape("city", 3, houses(8, 0.76, 0.86, 9))

    # Lines of equal height on the lower half.
    height = 0.5 * np.sin(x * 9 + 1.2) * np.cos(y * 7) + 0.35 * np.sin(x * 4 - y * 11) + 1.6 * y
    line = np.abs((height * 7) % 1 - 0.5)
    steep = np.hypot(*np.gradient(height * 7))
    save("terrain", np.where(y > 0, np.clip(1.5 - (0.5 - line) / np.maximum(steep, 1e-6), 0, 1), 0))

    # Points all over, like on a display that shows nothing.
    # Finer than the others and up to every edge, because the app draws it larger to match the digits of dots.
    # A square picture would be taken for the preview. This one is a little lower, and stretched to a square it fits again.
    across, down = (np.arange(1200) + 0.5) - 600, (np.arange(1196) + 0.5) * 1200 / 1196 - 600
    near = np.hypot(*np.meshgrid((across / 20 + 0.5) % 1 - 0.5, (down / 20 + 0.5) % 1 - 0.5)) * 20
    save("matrix", np.clip(8.4 - near, 0, 1))

    # Two rounds of four petals each.
    for row, start in ((1, 0), (2, np.pi / 4)):
        petal = (angle - start + np.pi / 4) % (np.pi / 2) - np.pi / 4
        along, beside = distance * np.cos(petal), distance * np.sin(petal)
        save(f"blossom_{row}", np.clip((1 - np.hypot((along - 0.235) / 0.2, beside / 0.115)) * 40, 0, 1))

    # Stand in for the photos of the user. The phone knows them by their size.
    for number, height in enumerate((449, 447, 446, 445)):
        suffix = f"_{number + 1}" if number else ""
        Image.new("RGB", (WIDTH, height), "#808080").save(PHOTO.with_name(f"wm_photo{suffix}.png"), optimize=True)


main()
