#!/usr/bin/env python3
"""Draws the screecher for approval, from the same model, animation and texture files that the
game loads. Needs numpy and Pillow.

Run from anywhere, after tools/make_screecher_assets.py. It overwrites the pictures in
docs/art/screecher. The figure beside it is as tall as a player.
"""

import numpy as np

import render_creature
from geckolib_model import Model, load_animations, pose_at
from render_creature import ART, ASSETS, DAYLIGHT, NIGHT, creature_faces, load_texture, player_faces

OUT = ART / "screecher"

MODEL = Model.load(ASSETS / "geckolib/models/entity/screecher.geo.json")
ANIMATIONS = load_animations(ASSETS / "geckolib/animations/entity/screecher.animation.json")
IN_GAME = ASSETS / "textures/entity/screecher.png"
VARIANTS = {path.stem: path for path in sorted((OUT / "textures").glob("*.png"))}


def moment(name, seconds):
    return pose_at(ANIMATIONS[name], seconds)


def draw(texture, pose=None, bearing=35, tilt=6, size=(900, 1400), target=(0, 40, -4), tall=96, player=None,
         scene=DAYLIGHT):
    faces = creature_faces(MODEL, texture, pose)
    if player is not None:
        faces += player_faces(np.array(player, float))
    return render_creature.draw(faces, bearing, tilt, size, target, tall, scene=scene)


def sheet(pictures, name):
    render_creature.sheet(pictures, OUT / name)


def main():
    still = moment("idle", 0)
    for name, path in VARIANTS.items():
        texture = load_texture(path)
        sheet([("front", draw(texture, still, 0, player=(32, 0, 0), target=(12, 40, 0))),
               ("side", draw(texture, still, 90, target=(0, 40, -4))),
               ("three-quarter", draw(texture, still, 35))], f"views-{name}.png")
    sheet([(name, draw(load_texture(path), still, 35)) for name, path in VARIANTS.items()], "variants.png")

    texture = load_texture(IN_GAME)
    wide = (1300, 1200)
    sheet([("screech", draw(texture, moment("screech", 0.9), 40, 2, wide, (0, 42, 0), 100)),
           ("screech, from in front", draw(texture, moment("screech", 0.9), 0, 2, wide, (0, 42, 0), 100))],
          "pose-screech.png")
    sheet([("attack, raised", draw(texture, moment("attack", 0.15), 50, 2, wide, (0, 62, -6), 142)),
           ("attack, struck", draw(texture, moment("attack", 0.25), 50, 2, wide, (0, 62, -6), 142))],
          "pose-attack.png")
    sheet([("run, reaching", draw(texture, moment("run", 0.05), 75, 3, wide, (0, 34, -10), 96)),
           ("run, hauling", draw(texture, moment("run", 0.35), 75, 3, wide, (0, 34, -10), 96))], "pose-run.png")
    sheet([("walk", draw(texture, moment("walk", 0.3), 65, 3, wide, (0, 38, -4), 96)),
           ("flee", draw(texture, moment("flee", 0.1), 65, 8, wide, (0, 26, -12), 86))], "pose-walk-flee.png")
    sheet([("head, at rest", draw(texture, still, 32, 4, (1000, 1000), (0, 74, -16), 30)),
           ("head, screeching", draw(texture, moment("screech", 0.9), 18, 0, (1000, 1000), (0, 76, 2), 44))],
          "head.png")
    sheet([("", draw(texture, moment("run", 0.05), 28, -1, (1600, 1000), (8, 34, -10), 92, (40, 0, -30), NIGHT))],
          "night.png")


if __name__ == "__main__":
    main()
