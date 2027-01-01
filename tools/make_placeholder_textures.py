#!/usr/bin/env python3
"""Writes the mod's placeholder textures. Needs nothing but Python.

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


write_png(OUT / "item/strange_sinew.png", strange_sinew())
