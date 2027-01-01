"""Draws the surfaces that are no plain shapes, for the app and the watch face package.

White pictures that get their colour when they are drawn: textures as light patterns, landscapes as
one picture for each row of hills. Needs Pillow and NumPy. Run from the project root:
python3 tools/surface_pictures.py
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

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

    # Fine ribs that shine out from the middle, in two sets that take turns.
    ribs = 72
    part = ((angle / (2 * np.pi) + 0.5) * ribs) % 1
    side = np.minimum(part, 1 - part) * distance * 2 * np.pi / ribs * WIDTH
    out = np.clip((distance - 0.015) * 14, 0, 1)
    which = np.floor((angle / (2 * np.pi) + 0.5) * ribs + 0.5) % 2
    for number in (0, 1):
        save(f"fan_{number + 1}", np.clip(0.9 + distance * 6.4 - side, 0, 1) * out * (which == number))

    # Dashes that follow a bent field from edge to edge.
    def dashes(pick, bend):
        big = Image.new("L", (WIDTH * SMOOTH, HEIGHT * SMOOTH))
        pen = ImageDraw.Draw(big)
        for row in np.arange(-0.62, 0.62, 0.05):
            for column in np.arange(-0.62, 0.62, 0.043):
                px, py = column + 0.02 * (round(row / 0.05) % 2), row
                r = np.hypot(px, py)
                if r > 0.49:
                    continue
                turn = bend * (0.5 - r) + 0.5 * np.arctan2(py, px)
                dx, dy = np.cos(turn) * 0.0145, np.sin(turn) * 0.0145
                thick = 2 + 9 * r
                pen.line([((px - dx + 0.5) * WIDTH * SMOOTH, (py - dy + 0.5) * HEIGHT * SMOOTH), ((px + dx + 0.5) * WIDTH * SMOOTH, (py + dy + 0.5) * HEIGHT * SMOOTH)], fill=255, width=round(thick))
        return np.asarray(big.resize((WIDTH, HEIGHT), Image.LANCZOS)) / 255
    save("swirl", dashes(0, 2.6))

    # Round after round of soft bubbles, the largest outside.
    for number in (1, 2):
        strength = np.zeros_like(x)
        for ring, (radius, count, size) in enumerate(((0.36, 18, 0.066), (0.285, 18, 0.052), (0.215, 16, 0.042), (0.155, 13, 0.034), (0.1, 10, 0.026), (0.05, 6, 0.02))):
            if ring % 2 != number - 1:
                continue
            for index in range(count):
                turn = 2 * np.pi * (index + ring % 2 * 0.5) / count
                near = np.hypot(x - radius * np.sin(turn), y + radius * np.cos(turn))
                inside = np.clip((size - near) * WIDTH, 0, 1)
                strength = 1 - (1 - strength) * (1 - inside * (0.26 + 0.42 * (near / size) ** 5))
        save(f"bubbles_{number}", steps(strength, 28, 1))

    # Points in rounds that grow towards the edge.
    strength = np.zeros_like(x)
    for ring in range(9):
        radius = 0.13 + ring * 0.042
        shift = ring % 2 * 0.5
        step = ((angle / (2 * np.pi) + 0.5) * 30 + shift) % 1 - 0.5
        near = np.hypot(distance - radius, step * 2 * np.pi * radius / 30)
        strength = np.maximum(strength, np.clip((0.0035 + ring * 0.0014 - near) * WIDTH + 0.5, 0, 1) * (0.25 + 0.75 * ring / 8))
    save("spray", strength)

    # Long waves from side to side, like raked sand.
    wavy = y * 26 + 0.9 * np.sin(x * 9 + y * 5) + 0.5 * np.sin(x * 17 - y * 9)
    save("waves", steps(np.clip(np.cos(wavy * 2 * np.pi) * 0.5 + 0.5, 0, 1) ** 2, 16, 0.55))
    save("stripes", steps(np.clip(np.cos(y * 30 * 2 * np.pi) * 1.6 + 0.4, 0, 1), 12, 0.4))

    # Facets of hammered metal, each with its own shade.
    points = random.uniform(-0.55, 0.55, (900, 2))
    nearest = np.full(x.shape, 9.0)
    owner = np.zeros(x.shape, int)
    for index, (px, py) in enumerate(points):
        away = (x - px) ** 2 + (y - py) ** 2
        owner = np.where(away < nearest, index, owner)
        nearest = np.minimum(nearest, away)
    save("hammered", steps(random.uniform(0.05, 1, 900)[owner], 14, 0.42))

    # A night sky: many faint stars, a few bright ones and three figures of our own.
    big = Image.new("L", (WIDTH * SMOOTH, HEIGHT * SMOOTH))
    pen = ImageDraw.Draw(big)
    def star(px, py, r, light):
        cx, cy, r = (px + 0.5) * WIDTH * SMOOTH, (py + 0.5) * HEIGHT * SMOOTH, r * SMOOTH
        pen.ellipse([cx - r, cy - r, cx + r, cy + r], fill=light)
    for px, py, size in random.uniform(0, 1, (260, 3)):
        star(px - 0.5, py - 0.5, 0.35 + size ** 4 * 1.1, int(70 + 130 * size))
    for figure in (((-0.33, -0.12), (-0.24, -0.22), (-0.13, -0.19), (-0.09, -0.3), (0.02, -0.33)), ((0.14, -0.2), (0.25, -0.15), (0.31, -0.02), (0.22, 0.05), (0.14, -0.2)), ((-0.22, 0.16), (-0.1, 0.24), (0.03, 0.2), (0.12, 0.31), (0.25, 0.24))):
        pen.line([((px + 0.5) * WIDTH * SMOOTH, (py + 0.5) * HEIGHT * SMOOTH) for px, py in figure], fill=80, width=SMOOTH)
        for px, py in figure:
            star(px, py, 2.6, 255)
    save("stars", np.rint(np.asarray(big.resize((WIDTH, HEIGHT), Image.LANCZOS)) / 255 * 32) / 32)

    # Two blossoms that lean in from the edge, petals and veins.
    petals, veins = np.zeros_like(x), np.zeros_like(x)
    for cx, cy, size, begin in ((0.33, -0.2, 0.27, 0.2), (-0.3, 0.36, 0.25, 0.5)):
        far, turn = np.hypot(x - cx, y - cy), np.arctan2(x - cx, -(y - cy))
        for index in range(9):
            petal = (turn - begin - index * 2 * np.pi / 9 + np.pi) % (2 * np.pi) - np.pi
            along, beside = far * np.cos(petal), far * np.sin(petal)
            inside = np.clip((1 - ((along - size * 0.55) / (size * 0.45)) ** 2 - (beside / (size * 0.17)) ** 2) * 9, 0, 1)
            petals = np.where(inside > 0, petals * (1 - inside) + inside * (0.45 + 0.5 * np.clip(along / size, 0, 1)), petals)
            veins = np.maximum(veins, inside * np.clip(1.2 - np.abs(beside) * WIDTH, 0, 1) * 0.8)
    save("flower_1", steps(petals, 24, 1))
    save("flower_2", steps(veins, 8, 1))

    # Light from the middle, dark at the edge.
    save("smoke", np.rint(np.clip(1 - distance / 0.5, 0, 1) ** 1.4 * 0.62 * 48 + dither * 0.8) / 48)

    # One gear for all sizes.
    teeth = np.clip(((np.cos(angle * 24) * 0.5 + 0.5) - 0.42) * 3, 0, 1) * 0.045
    body = np.clip((0.43 + teeth - distance) * WIDTH, 0, 1) - np.clip((0.35 - distance) * WIDTH, 0, 1)
    spoke = np.abs((angle / (2 * np.pi) * 5 + 0.5) % 1 - 0.5) / 5 * 2 * np.pi * distance
    arms = np.clip((0.028 - spoke) * WIDTH, 0, 1) * (distance < 0.36)
    hub = np.clip((0.1 - distance) * WIDTH, 0, 1) - np.clip((0.035 - distance) * WIDTH, 0, 1)
    save("gear", np.clip(np.maximum(np.maximum(body, arms * (distance > 0.035)), hub), 0, 1))

    # The triangle of a diver's watch.
    save("triangle", np.clip((0.44 - 1.06 * (y + 0.44) / 2 - np.abs(x)) * WIDTH, 0, 1) * (y > -0.44))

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

    # Light from behind, a little below the middle.
    save("glow", np.rint(np.clip(1 - np.hypot(x, y - 0.08) / 0.5, 0, 1) ** 1.5 * 48 + dither * 0.8) / 48)

    # Two rounds of rays with different numbers, which cross each other. The middle stays free.
    for row, count in ((1, 90), (2, 84)):
        beside = np.abs((angle / (2 * np.pi) * count + 0.5) % 1 - 0.5) / count * 2 * np.pi * distance
        wide = 0.0012 + 0.004 * distance
        save(f"rays_{row}", np.clip((wide - beside) * WIDTH + 0.5, 0, 1) * np.clip((distance - 0.2) * 14, 0, 1))

    # Stand in for the photos of the user. The phone knows them by their size.
    for number, height in enumerate((449, 447, 446, 445)):
        suffix = f"_{number + 1}" if number else ""
        Image.new("RGB", (WIDTH, height), "#808080").save(PHOTO.with_name(f"wm_photo{suffix}.png"), optimize=True)


main()
