"""Draws the fonts that are made for this app: digits of dots, digits of a liquid crystal display and very tall digits.

Needs fontTools and Shapely. Run from the project root: python3 tools/drawn_fonts.py
"""
import math

from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen
from shapely.geometry import LineString
from shapely.geometry.polygon import orient
from shapely.ops import unary_union

TARGET = "shared/res/font/wm_{}.ttf"
ASCENT, DESCENT = 1000, -260

# Five dots across and seven down, one number for each row.
DOTS = {
    "0": (14, 17, 17, 17, 17, 17, 14), "1": (4, 12, 4, 4, 4, 4, 14), "2": (14, 17, 1, 6, 8, 16, 31), "3": (30, 1, 1, 14, 1, 1, 30),
    "4": (2, 6, 10, 18, 31, 2, 2), "5": (31, 16, 30, 1, 1, 17, 14), "6": (6, 8, 16, 30, 17, 17, 14), "7": (31, 1, 2, 4, 8, 8, 8),
    "8": (14, 17, 17, 14, 17, 17, 14), "9": (14, 17, 17, 15, 1, 2, 12),
    "A": (14, 17, 17, 31, 17, 17, 17), "B": (30, 17, 17, 30, 17, 17, 30), "C": (14, 17, 16, 16, 16, 17, 14), "D": (30, 17, 17, 17, 17, 17, 30),
    "E": (31, 16, 16, 30, 16, 16, 31), "F": (31, 16, 16, 30, 16, 16, 16), "G": (14, 17, 16, 23, 17, 17, 14), "H": (17, 17, 17, 31, 17, 17, 17),
    "I": (14, 4, 4, 4, 4, 4, 14), "J": (7, 2, 2, 2, 2, 18, 12), "K": (17, 18, 20, 24, 20, 18, 17), "L": (16, 16, 16, 16, 16, 16, 31),
    "M": (17, 27, 21, 21, 17, 17, 17), "N": (17, 25, 21, 19, 17, 17, 17), "O": (14, 17, 17, 17, 17, 17, 14), "P": (30, 17, 17, 30, 16, 16, 16),
    "Q": (14, 17, 17, 17, 21, 18, 13), "R": (30, 17, 17, 30, 20, 18, 17), "S": (15, 16, 16, 14, 1, 1, 30), "T": (31, 4, 4, 4, 4, 4, 4),
    "U": (17, 17, 17, 17, 17, 17, 14), "V": (17, 17, 17, 17, 17, 10, 4), "W": (17, 17, 17, 21, 21, 27, 17), "X": (17, 17, 10, 4, 10, 17, 17),
    "Y": (17, 17, 10, 4, 4, 4, 4), "Z": (31, 1, 2, 4, 8, 16, 31), "Ä": (10, 0, 14, 17, 31, 17, 17), "Ö": (10, 0, 14, 17, 17, 17, 14), "Ü": (10, 0, 17, 17, 17, 17, 14),
    "ß": (12, 18, 18, 22, 17, 17, 22), "%": (24, 25, 2, 4, 8, 19, 3), "°": (12, 18, 18, 12, 0, 0, 0), "-": (0, 0, 0, 14, 0, 0, 0), "/": (1, 1, 2, 4, 8, 16, 16),
    ".": (0, 0, 0, 0, 0, 0, 1), ",": (0, 0, 0, 0, 0, 1, 2), ":": (0, 0, 1, 0, 1, 0, 0), "'": (1, 1, 0, 0, 0, 0, 0), "+": (0, 4, 4, 31, 4, 4, 0),
}
NARROW = {".": 1, ",": 2, ":": 1, "'": 1}
SEGMENTS = {
    "0": "abcdef", "1": "bc", "2": "abged", "3": "abgcd", "4": "fgbc", "5": "afgcd", "6": "afgedc", "7": "abc", "8": "abcdefg", "9": "abcdfg", "-": "g",
}


def circle(pen, x, y, r):
    # Eight curves are round enough for a dot.
    points = [(x + r * math.cos(-i * math.pi / 4), y + r * math.sin(-i * math.pi / 4)) for i in range(8)]
    outer = r / math.cos(math.pi / 8)
    corners = [(x + outer * math.cos(-(i + 0.5) * math.pi / 4), y + outer * math.sin(-(i + 0.5) * math.pi / 4)) for i in range(8)]
    pen.moveTo(points[0])
    for i in range(8):
        pen.qCurveTo(corners[i], points[(i + 1) % 8])
    pen.closePath()


def polygon(pen, points):
    pen.moveTo(points[0])
    for point in points[1:]:
        pen.lineTo(point)
    pen.closePath()


def dots():
    # All dots of a line stand in one grid, also those of neighbouring digits, with the fourth row in the middle of the line.
    step = 116
    result = {}
    for letter, rows in DOTS.items():
        columns = NARROW.get(letter, 5)
        pen = TTGlyphPen(None)
        for row, bits in enumerate(rows):
            for column in range(columns):
                if bits >> (columns - 1 - column) & 1:
                    circle(pen, (column + 1) * step, 22 + (6 - row) * step, 49)
        result[letter] = (pen.glyph(), (columns + 1) * step)
    result[" "] = (TTGlyphPen(None).glyph(), step * 3)
    return result


def segments():
    width, height, t, gap, lean = 440, 760, 92, 9, 0.07
    result = {}

    def lying(pen, y):
        h = t / 2
        polygon(pen, [slant(p) for p in ((h + gap, y), (t + gap, y + h), (width - t - gap, y + h), (width - h - gap, y), (width - t - gap, y - h), (t + gap, y - h))])

    def standing(pen, x, low, high):
        h = t / 2
        polygon(pen, [slant(p) for p in ((x, low + gap), (x - h, low + h + gap), (x - h, high - h - gap), (x, high - gap), (x + h, high - h - gap), (x + h, low + h + gap))])

    def slant(point):
        return point[0] + 60 + point[1] * lean, point[1]

    low, middle, high, left, right = t / 2, height / 2, height - t / 2, t / 2, width - t / 2
    for letter, lit in SEGMENTS.items():
        pen = TTGlyphPen(None)
        for name in lit:
            if name in "agd":
                lying(pen, {"a": high, "g": middle, "d": low}[name])
            else:
                standing(pen, left if name in "ef" else right, low if name in "ce" else middle, middle if name in "ce" else high)
        result[letter] = (pen.glyph(), width + 150)
    for letter, places in ((":", (height * 0.3, height * 0.7)), (".", (t / 2,))):
        pen = TTGlyphPen(None)
        for y in places:
            polygon(pen, [slant(p) for p in ((-48, y - 48), (-48, y + 48), (48, y + 48), (48, y - 48))])
        result[letter] = (pen.glyph(), 200)
    result[" "] = (TTGlyphPen(None).glyph(), 300)
    return result


def tall():
    """Digits of one even line with round ends."""
    width, height, thick = 300, 760, 84
    low, high, left, right = thick / 2, height - thick / 2, thick / 2, width - thick / 2
    middle, r = (left + right) / 2, (right - left) / 2

    def bow(cy, start, end):
        return [(middle + r * math.cos(math.radians(a)), cy + r * math.sin(math.radians(a))) for a in (start + (end - start) * i / 16 for i in range(17))]

    top, bottom, waist = high - r, low + r, height * 0.53
    strokes = {
        "0": [bow(top, 0, 180) + bow(bottom, 180, 360) + [(right, top)]],
        "1": [[(middle - 86, high - 92), (middle + 30, high), (middle + 30, low)]],
        "2": [bow(top, 180, 0) + [(right, waist + 60), (left, low), (right, low)]],
        "3": [bow(top, 180, 0) + bow(waist + r, 0, -90) + bow(waist - r, 90, 0) + bow(bottom, 0, -180)],
        "4": [[(middle + 34, high), (left, height * 0.27), (right + 14, height * 0.27)], [(right - 46, height * 0.48), (right - 46, low)]],
        "5": [[(right, high), (left, high), (left, waist - 40)] + bow(waist - r + 20, 150, 0) + bow(bottom, 0, -180)],
        "6": [bow(top, 20, 180) + bow(bottom, 180, 360) + bow(waist - r + 10, 0, 180)],
        "7": [[(left, high), (right, high), (middle - 40, low)]],
        "8": [bow(top, 0, 180) + bow(waist + r, 180, 270) + bow(waist - r, 90, 180) + bow(bottom, 180, 360) + bow(waist - r, 0, 90) + bow(waist + r, 270, 360) + [(right, top)]],
        "9": [bow(bottom, 200, 360) + bow(top, 0, 180) + bow(waist - 10 + r, 180, 360)],
        ":": [[(thick / 2, height * 0.32), (thick / 2, height * 0.32 + 0.1)], [(thick / 2, height * 0.68), (thick / 2, height * 0.68 + 0.1)]],
        "-": [[(left, waist), (right, waist)]],
    }
    result = {}
    for letter, lines in strokes.items():
        shape = unary_union([LineString(line).buffer(thick / 2, quad_segs=6) for line in lines]).simplify(0.6)
        pen = TTGlyphPen(None)
        for part in getattr(shape, "geoms", [shape]):
            part = orient(part, -1)
            for ring in (part.exterior, *part.interiors):
                polygon(pen, [(round(x + 48), round(y)) for x, y in list(ring.coords)[:-1]])
        result[letter] = (pen.glyph(), (thick if letter == ":" else width) + 96)
    result[" "] = (TTGlyphPen(None).glyph(), 200)
    return result


def write(name, family, glyphs):
    empty = TTGlyphPen(None).glyph()
    names = {letter: f"uni{ord(letter):04X}" for letter in glyphs}
    cmap = {ord(letter): name for letter, name in names.items()}
    for letter, glyph in names.items():
        small = letter.lower()
        if letter != "ß" and small != letter and len(small) == 1:
            cmap.setdefault(ord(small), glyph)
    font = FontBuilder(1000, isTTF=True)
    font.setupGlyphOrder([".notdef", *names.values()])
    font.setupCharacterMap(cmap)
    font.setupGlyf({".notdef": empty, **{names[letter]: glyph for letter, (glyph, _) in glyphs.items()}})
    for glyph, _ in glyphs.values():
        glyph.recalcBounds(None)
    font.setupHorizontalMetrics({".notdef": (500, 0), **{names[letter]: (width, glyph.xMin if glyph.numberOfContours else 0) for letter, (glyph, width) in glyphs.items()}})
    font.setupHorizontalHeader(ascent=ASCENT, descent=DESCENT)
    font.setupNameTable({"familyName": family, "styleName": "Regular"})
    font.setupOS2(sTypoAscender=ASCENT, sTypoDescender=DESCENT, usWinAscent=ASCENT, usWinDescent=-DESCENT)
    font.setupPost()
    font.font["head"].created = font.font["head"].modified = 0
    font.save(TARGET.format(name))


write("dots", "Watch Mixer Dots", dots())
write("segments", "Watch Mixer Segments", segments())
write("tall", "Watch Mixer Tall", tall())
