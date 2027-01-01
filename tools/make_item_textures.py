#!/usr/bin/env python3
"""Writes the mod's placeholder item textures. Needs nothing but Python.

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


write_png(OUT / "item/strange_sinew.png", strange_sinew())
write_png(OUT / "item/torn_page.png", torn_page())
write_png(OUT / "item/gaunt_hide.png", gaunt_hide())
