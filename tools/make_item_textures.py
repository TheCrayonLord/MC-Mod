#!/usr/bin/env python3
"""Writes the mod's placeholder item and block textures. Needs nothing but Python.

Run from anywhere; it overwrites the files in
src/main/resources/assets/eldritchhorror/textures.
"""

import math
import struct
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/eldritchhorror/textures"
SIZE = 16
CLEAR = (0, 0, 0, 0)


def write_png(path, pixels):
    """Writes rows of (red, green, blue, alpha) pixels."""
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    header = struct.pack(">IIBBBBB", len(pixels[0]), len(pixels), 8, 6, 0, 0, 0)
    rows = b"".join(b"\0" + bytes(value for pixel in row for value in pixel) for row in pixels)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(rows, 9))
                     + chunk(b"IEND", b""))


def strange_sinew():
    """A few pale cords twisted around each other, from corner to corner."""
    pixels = [[CLEAR] * SIZE for _ in range(SIZE)]
    cords = [((96, 62, 74, 255), 0.0), ((158, 120, 122, 255), 2.1), ((206, 184, 168, 255), 4.2)]
    for step in range(2, 54):
        along = step / 55 * SIZE
        for color, phase in cords:
            aside = 1.9 * math.sin(along * 0.9 + phase)
            x, y = int(along + aside), int(SIZE - along + aside)
            if 0 <= x < SIZE and 0 <= y < SIZE:
                pixels[y][x] = color
    return pixels


def torn_page():
    """A yellowed sheet with lines of writing, torn along the bottom and stained at one corner."""
    edge, paper, stain, ink = (134, 110, 74, 255), (214, 196, 152, 255), (184, 158, 110, 255), (74, 58, 44, 255)
    left, right, top = 3, 12, 1
    bottoms = [13, 14, 14, 13, 12, 13, 12, 11, 12, 10]
    line_ends = {4: 10, 6: 11, 8: 9, 10: 8}
    pixels = [[CLEAR] * SIZE for _ in range(SIZE)]
    for x, bottom in zip(range(left, right + 1), bottoms):
        for y in range(top, bottom + 1):
            if x in (left, right) or y in (top, bottom):
                pixels[y][x] = edge
            elif left + 2 <= x <= line_ends.get(y, 0) and (x * 5 + y) % 7:
                pixels[y][x] = ink
            else:
                pixels[y][x] = stain if x + y <= 6 or x - y >= 8 else paper
    return pixels


def gaunt_hide():
    """A black, oily piece of skin with a ragged edge and a dull sheen across it."""
    edge, skin, fold, sheen = (10, 11, 16, 255), (26, 28, 38, 255), (18, 19, 27, 255), (62, 70, 92, 255)
    spans = {2: (4, 8), 3: (3, 11), 4: (2, 13), 5: (2, 13), 6: (3, 13), 7: (3, 12), 8: (2, 12), 9: (2, 13),
             10: (3, 13), 11: (4, 12), 12: (4, 9), 13: (5, 7)}
    pixels = [[CLEAR] * SIZE for _ in range(SIZE)]
    for y, (left, right) in spans.items():
        for x in range(left, right + 1):
            outside = any(not spans.get(y + dy, (SIZE, 0))[0] <= x <= spans.get(y + dy, (SIZE, 0))[1] for dy in (-1, 1))
            if x in (left, right) or outside:
                pixels[y][x] = edge
            elif x + y in (11, 12) and y < 9:
                pixels[y][x] = sheen
            else:
                pixels[y][x] = fold if (x * 2 - y) % 9 < 2 else skin
    return pixels


def deep_scale():
    """One broad fish scale, dark green with paler growth rings and a wet glint, its root torn ragged."""
    edge, scale, ring, glint = (14, 30, 32, 255), (38, 72, 66, 255), (62, 104, 88, 255), (164, 204, 180, 255)
    spans = {2: (6, 7), 3: (5, 10), 4: (4, 11), 5: (3, 12), 6: (2, 13), 7: (2, 13), 8: (2, 13), 9: (2, 13),
             10: (3, 12), 11: (3, 12), 12: (4, 11), 13: (6, 9)}
    pixels = [[CLEAR] * SIZE for _ in range(SIZE)]
    for y, (left, right) in spans.items():
        for x in range(left, right + 1):
            outside = any(not spans.get(y + dy, (SIZE, 0))[0] <= x <= spans.get(y + dy, (SIZE, 0))[1] for dy in (-1, 1))
            from_root = math.hypot(x - 7.5, y - 2)
            if x in (left, right) or outside:
                pixels[y][x] = edge
            elif x in (4, 5) and 6 <= y <= 8 and x + y <= 12:
                pixels[y][x] = glint
            else:
                pixels[y][x] = ring if int(from_root) % 3 == 1 else scale
    return pixels


def kraken_tendon():
    """One thick, pale cord that bends back on itself, with a wet sheen along it and both ends torn red."""
    shade, cord, sheen, torn = (74, 62, 92, 255), (150, 132, 158, 255), (214, 202, 214, 255), (122, 38, 52, 255)
    pixels = [[CLEAR] * SIZE for _ in range(SIZE)]
    steps = 60
    for layer, radius in ((shade, 2.0), (cord, 1.3)):
        for step in range(steps + 1):
            along = step / steps
            x, y = 2.5 + 10.5 * along, 7.5 - 4.5 * math.sin(along * 2 * math.pi)
            ragged = along < 0.08 or along > 0.92
            for py in range(SIZE):
                for px in range(SIZE):
                    if math.hypot(px - x, py - y) <= radius:
                        pixels[py][px] = torn if ragged and layer == cord else layer
    for step in range(8, steps - 8):
        along = step / steps
        if step % 7 < 4:
            pixels[round(6.9 - 4.5 * math.sin(along * 2 * math.pi))][round(2.5 + 10.5 * along)] = sheen
    return pixels


def sea_idol():
    """A squat, hunched figure of green-black stone on a worn base, with two pale eyes and the stain of salt."""
    colors = {".": CLEAR, "e": (12, 24, 26, 255), "s": (36, 62, 58, 255), "l": (66, 100, 88, 255),
              "d": (24, 42, 42, 255), "o": (190, 208, 150, 255), "w": (132, 148, 138, 255)}
    rows = [
        "................",
        ".....eeeee......",
        "....elllsse.....",
        "...ellssssde....",
        "...eossssode....",
        "...esseesdde....",
        "....ededede.....",
        "...eldedesde....",
        "..elsededesde...",
        "..esseesesdde...",
        "..esdessseded...",
        "..eedssssddee...",
        "...essdesdde....",
        "..eeeeeeeeeee...",
        "..ewlwsslwsde...",
        "..eeeeeeeeeee...",
    ]
    return [[colors[letter] for letter in row] for row in rows]


# The warding lantern: frame and its worn edges, hide and the sheen on it, and the light from its rim to its heart.
LANTERN_COLORS = {
    ".": CLEAR,
    "f": (17, 16, 20, 255), "e": (48, 46, 54, 255),
    "h": (28, 30, 41, 255), "s": (78, 86, 112, 255),
    "1": (128, 168, 222, 255), "2": (186, 216, 246, 255), "3": (240, 249, 255, 255),
}


def drawn(rows):
    """A lantern texture from a picture in letters, which may leave out clear pixels on the right and at the bottom."""
    rows = [row.ljust(SIZE, ".") for row in rows + [""] * (SIZE - len(rows))]
    return [[LANTERN_COLORS[letter] for letter in row] for row in rows]


def warding_lantern_block():
    """Laid out as the game's lantern model wants it: the cap, a side and the top on the left, the chain on the right."""
    return drawn([
        ".effe",
        ".hssh......hhs",
        "effffe.....h.h",
        "f123hh.....s.h",
        "f23hsf.....hhs",
        "f3hs1f",
        "fhs32f.....hss",
        "hh321f.....h.h",
        "effffe.....hsh",
        "effffe",
        "feeeef.....s.h",
        "fehsef.....hhh",
        "feshef",
        "feeeef",
        "effffe",
    ])


def warding_lantern_item():
    """A squat black lantern on a loop of hide, with more hide wound across its light and hanging loose."""
    return drawn([
        "......hss",
        ".....h...h",
        ".....s...h",
        "......hhs",
        ".....effe",
        "....hssssh",
        "...effffffe",
        "...f1123shf",
        "...f123shhf",
        "...f23shh1f",
        "...f3shh21f",
        "...fshh321f",
        "...shh3211f",
        "...effffffe",
        "....h.....",
        "....s",
    ])


def lettered(rows, colors):
    return [[colors[letter] for letter in row.ljust(SIZE, ".")] for row in rows + [""] * (SIZE - len(rows))]


def warding_float():
    """A small lantern with a sea-green light in a frame of iron and scales, hung by a loop of pale tendon."""
    colors = {".": CLEAR, "f": (16, 20, 22, 255), "e": (52, 60, 60, 255), "t": (196, 146, 126, 255), "r": (118, 66, 62, 255),
              "s": (38, 72, 66, 255), "g": (108, 156, 128, 255), "1": (92, 196, 168, 255), "2": (164, 234, 204, 255),
              "3": (232, 255, 238, 255)}
    return lettered([
        "......tttr",
        ".....t...r",
        ".....t...r",
        "......ttr",
        ".......r",
        ".....effe",
        "...effffffe",
        "..gf112211fg",
        ".gsf123321fsg",
        ".ssf233332fss",
        ".gsf123321fsg",
        "..sf112211fs",
        "...effffffe",
        "....r.ff.t",
        "....r....t",
        ".........r",
    ], colors)


def kraken_beak():
    """Two dark, hooked halves, one shut inside the other, with worn pale edges and torn flesh at the root."""
    colors = {".": CLEAR, "o": (18, 13, 10, 255), "b": (52, 40, 30, 255), "m": (92, 72, 50, 255), "l": (146, 120, 84, 255),
              "w": (206, 186, 146, 255), "r": (122, 42, 42, 255), "p": (200, 116, 104, 255)}
    return lettered([
        "",
        "......ooooo",
        "....oobmmmbo",
        "...obmmllmmbo",
        "..obmllllmmmbo",
        "..obmlwwllmmbor",
        ".obmlw.owlmmbrp",
        ".obmw...owlmrpr",
        ".obw....oowbrpp",
        ".obw...obmwrppr",
        "..o...obmmlbrpr",
        ".....obmlllmbrp",
        ".....owwllmbor",
        "......oowwbo",
        "........oo",
    ], colors)


def kraken_ink():
    """A full, black sac with a violet sheen, tied off with a strip of tendon, and a drop that has run from it."""
    colors = {".": CLEAR, "k": (8, 7, 14, 255), "d": (20, 17, 34, 255), "v": (46, 38, 78, 255), "s": (104, 92, 158, 255),
              "w": (196, 190, 228, 255), "t": (196, 146, 126, 255), "r": (118, 66, 62, 255)}
    return lettered([
        "......d.v",
        ".......dv.d",
        ".......dvd",
        "......trttr",
        ".......ddk",
        ".....kddvdk",
        "....kdvvvddk",
        "...kdvsssvddk",
        "...kdvswsvddk",
        "..kddvsssvdddk",
        "..kdddvvvddddk",
        "..kkdddddddvdk",
        "...kkddddvvdk",
        "....kkkkddkk",
        ".......kkk",
        "........v",
    ], colors)


write_png(OUT / "item/strange_sinew.png", strange_sinew())
write_png(OUT / "item/torn_page.png", torn_page())
write_png(OUT / "item/gaunt_hide.png", gaunt_hide())
write_png(OUT / "item/deep_scale.png", deep_scale())
write_png(OUT / "item/kraken_tendon.png", kraken_tendon())
write_png(OUT / "item/sea_idol.png", sea_idol())
write_png(OUT / "item/warding_float.png", warding_float())
write_png(OUT / "item/kraken_beak.png", kraken_beak())
write_png(OUT / "item/kraken_ink.png", kraken_ink())
write_png(OUT / "item/warding_lantern.png", warding_lantern_item())
write_png(OUT / "block/warding_lantern.png", warding_lantern_block())
