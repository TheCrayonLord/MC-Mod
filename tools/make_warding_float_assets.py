#!/usr/bin/env python3
"""Writes the model and the textures of the warding float as it hangs on a boat. Needs NumPy and Pillow.

Run from anywhere; it overwrites the files named warding_float* in
src/main/resources/assets/eldritchhorror/geckolib/models/block and textures/block.
Its picture as an item is written by make_item_textures.py.
"""

import numpy as np

from creature_assets import Builder, Painter, lay_out, lattice, smoothstep, write_json
from make_kraken_assets import ASSETS

NAME = "warding_float"
TEXTURE = 64
DENSITY = 1.5
# The middle of the lantern behind the middle of the boat, and what it hangs from, in sixteenths of a block.
BEHIND = 22
TOP = 17.6

COLORS = {"wood": ((38, 27, 18), (96, 72, 48)), "iron": ((12, 14, 16), (58, 62, 62)),
          "tendon": ((92, 52, 50), (196, 142, 122)), "scale": ((16, 36, 36), (92, 138, 112))}
# How its light looks when it is as good as new, half used and nearly used up. Each from its edge to its middle.
LIGHT = {3: ((98, 206, 176), (226, 255, 232)), 2: ((44, 112, 104), (118, 190, 160)), 1: ((18, 44, 48), (52, 92, 84))}


def build():
    b = Builder(NAME, TEXTURE, (3, 2, 0.7))
    b.bone("root", (0, 0, 0))
    b.bone("bracket", (0, 0, 0), "root")
    # The model looks to the bow, and the stern is at its back.
    b.add("bracket", "wood", (0, 6.5, 16.4), (4, 7, 1.4))
    b.add("bracket", "wood", (0, 11.5, 17), (1.7, 14, 1.7))
    b.add("bracket", "wood", (0, TOP + 0.6, 19.4), (1.5, 1.5, 7))
    b.add("bracket", "tendon", (0, TOP - 1.5, 17), (2.2, 1.6, 2.2))
    b.bone("lantern", (0, TOP, BEHIND), "root")
    b.add("lantern", "tendon", (0, TOP - 0.9, BEHIND), (0.8, 2.6, 0.8))
    b.add("lantern", "tendon", (0, TOP + 0.6, BEHIND), (2, 2, 1))
    b.add("lantern", "iron", (0, 15.5, BEHIND), (3.4, 1, 3.4))
    b.add("lantern", "iron", (0, 14.5, BEHIND), (6, 1.2, 6))
    b.add("lantern", "iron", (0, 7.6, BEHIND), (6, 1.2, 6))
    b.add("lantern", "light", (0, 11.05, BEHIND), (4.2, 5.8, 4.2))
    for side in (-1, 1):
        for end in (-1, 1):
            b.add("lantern", "iron", (2.5 * side, 11.05, BEHIND + 2.5 * end), (0.8, 6, 0.8))
        # A scale on either side, and a loose end of tendon below.
        b.add("lantern", "scale", (3.2 * side, 10.6, BEHIND), (0.6, 4.4, 3.2), (0, 0, 7 * side))
        b.add("lantern", "tendon", (1.6 * side, 6, BEHIND + 0.8 * side), (0.7, 2.6 + side * 0.6, 0.7))
    return b


class FloatPainter(Painter):
    def paint(self, step):
        speck = lattice(np.stack((*self.pixel.T, self.owner), axis=1), 11)
        light = np.clip(0.45 + 0.5 * (speck - 0.5) + 0.2 * self.normal[:, 1] - 0.25 * self.edge, 0, 1)[:, None]
        light = np.where((self.material == "scale")[:, None], light + 0.2 * np.sin(2.2 * self.spot[:, 1:2]), light)
        shadow = 0.6 + 0.4 * smoothstep(0.05, 0.6, self.openness)
        names = [name if name in COLORS else "iron" for name in self.material]
        dark, bright = (np.array([COLORS[name][at] for name in names], float) for at in (0, 1))
        color = (dark + (bright - dark) * light) * shadow[:, None]
        # Brightest in its middle, and not darkened by what is round it.
        middle = 1 - smoothstep(0.3, 3.4, np.abs(self.spot[:, 1] - 11.05) + 0.6 * np.abs(speck - 0.5))[:, None]
        low, high = (np.array(LIGHT[step][at], float) for at in (0, 1))
        return self.image(np.where((self.material == "light")[:, None], low + (high - low) * middle, color))


def main():
    shape = build()
    geometry = shape.geometry()
    faces = lay_out(geometry, DENSITY)
    write_json(ASSETS / f"geckolib/models/block/{NAME}.geo.json", geometry)
    painter = FloatPainter(geometry, shape, faces)
    for step in LIGHT:
        painter.paint(step).save(ASSETS / f"textures/block/{NAME}_{step}.png", optimize=True)


if __name__ == "__main__":
    main()
