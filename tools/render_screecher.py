#!/usr/bin/env python3
"""Draws the screecher for approval, from the same model, animation and texture files that the
game loads. Needs numpy and Pillow.

Run from anywhere, after tools/make_screecher_assets.py. It overwrites the pictures in
docs/art/screecher. The figure beside it is as tall as a player. Beams show how high a gap is, and a wall what it climbs.
"""

import math

import numpy as np

import render_creature
from geckolib_model import Model, load_animations, pose_at
from render_creature import (ART, ASSETS, BARK, BLOCK, DAYLIGHT, NIGHT, PLANKS, PLAYER_SCALE, box_faces, creature_faces,
                             load_texture, page, player_faces)

OUT = ART / "screecher"

MODEL = Model.load(ASSETS / "geckolib/models/entity/screecher.geo.json")
ANIMATIONS = load_animations(ASSETS / "geckolib/animations/entity/screecher.animation.json")
# By the land where it appears, in the order of ScreecherColour.java.
VARIANTS = {name: ASSETS / f"textures/entity/screecher_{name.replace('-', '_')}.png"
            for name in ("bone-grey", "ash-black", "grave-pale")}
IN_GAME = VARIANTS["bone-grey"]

# How the joints of its head share a turn to a side and one up or down, as in ScreecherBody.java and ScreecherRenderer.java.
LOOK_SHARES = {"neck": (0.3, 0.15), "neck_upper": (0.3, 0.15), "head": (0.4, 0.7)}


def moment(name, seconds):
    return pose_at(ANIMATIONS[name], seconds)


def around(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    return np.array(((1, 0, 0), (0, c, -s), (0, s, c)) if axis == "x" else ((c, 0, s), (0, 1, 0), (-s, 0, c)))


def looking(pose, yaw, pitch):
    """A pose with the head turned so far to its right and down on top, as HeadTurn.java does it."""
    bones = MODEL.bone_matrices(pose)
    result = {bone: dict(channels) for bone, channels in pose.items()}
    turned = bones[MODEL.bones["neck"]["parent"]][:3, :3]
    yaw_done = pitch_done = 0
    for bone, (yaw_share, pitch_share) in LOOK_SHARES.items():
        yaw_done, pitch_done = yaw_done + yaw_share, pitch_done + pitch_share
        wanted = around("y", -yaw * yaw_done) @ around("x", -pitch * pitch_done) @ bones[bone][:3, :3]
        own = turned.T @ wanted
        turn = np.degrees((-math.atan2(own[2, 1], own[2, 2]), math.asin(own[2, 0]), math.atan2(own[1, 0], own[0, 0])))
        result.setdefault(bone, {})["rotation"] = tuple(turn - np.array(MODEL.bones[bone].get("rotation", (0, 0, 0))))
        turned = wanted
    return result


def gap(high, back=52, front=-34):
    """The opening of a low place, one block wide and this many blocks high: a frame at each end."""
    faces = []
    for z in (back, front):
        faces += box_faces((-10, 0, z), (2, high * BLOCK, 2), BARK) + box_faces((8, 0, z), (2, high * BLOCK, 2), BARK)
        faces += box_faces((-10, high * BLOCK, z), (20, 2, 2), PLANKS)
    return faces


def draw(texture, pose=None, bearing=35, tilt=6, size=(900, 1400), target=(0, 40, -4), tall=96, player=None,
         scene=DAYLIGHT, beside=()):
    faces = creature_faces(MODEL, texture, pose) + list(beside)
    if player is not None:
        faces += player_faces(np.array(player, float), PLAYER_SCALE)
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
    size = (1000, 800)
    for name, high, tall in (("stoop", 2, 64), ("crawl", 1, 64)):
        page([(caption, draw(texture, moment(name, time), bearing, tilt, size, (0, 14, 6), tall, (34, 0, 20), beside=gap(high)))
              for caption, time, bearing, tilt in ((f"{name}, through a gap {high} high", 0.1, 90, 5),
                                                    ("half a cycle on", 0.1 + ANIMATIONS[name]["animation_length"] / 2, 90, 5),
                                                    ("from in front", 0.1, 28, 12), ("from behind", 0.1, 215, 30))],
             OUT / f"pose-{name}.png", 2, True)
    # It hangs 0.65 blocks from the wall.
    wall = box_faces((-32, 0, -10.4 - 16), (64, 112, 16), BARK)
    page([(caption, draw(texture, moment("climb", time), bearing, 4, (800, 1000), (0, 46, 0), 112, (38, 0, 4), beside=wall))
          for caption, time, bearing in (("climb", 0, 90), ("half a cycle on", 0.4, 90), ("from behind", 0, 205),
                                          ("half a cycle on", 0.4, 205))], OUT / "pose-climb.png", every_color=True)
    looks = (("at the player", 62, 30, (34, 0, -22)), ("to its left", -75, 0, None), ("up", 20, -45, None))
    page([(caption, draw(texture, looking(moment("idle", 0), yaw, pitch), 15, 6, (800, 1000), (0, 46, 0), 112, player))
          for caption, yaw, pitch, player in (("ahead", 0, 0, None), *looks)], OUT / "pose-look.png", every_color=True)
    sheet([("head, at rest", draw(texture, still, 32, 4, (1000, 1000), (0, 74, -16), 30)),
           ("head, screeching", draw(texture, moment("screech", 0.9), 18, 0, (1000, 1000), (0, 76, 2), 44))],
          "head.png")
    sheet([("", draw(texture, moment("run", 0.05), 28, -1, (1600, 1000), (8, 34, -10), 92, (40, 0, -30), NIGHT))],
          "night.png")


if __name__ == "__main__":
    main()
