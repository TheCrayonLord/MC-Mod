#!/usr/bin/env python3
"""Writes the night-gaunt's model, textures and animations. Needs numpy and Pillow.

Run from anywhere. It overwrites the files that the game loads, in src/main/resources/assets/eldritchhorror,
and the texture of every variant in docs/art/night-gaunt/textures. Set VARIANT to choose which one the game
loads. Draw them afterwards with tools/render_creature.py night_gaunt.

At rest it stands upright with its wings spread, and the animations tip it forwards into the air. Lengths are
in model units, 16 to a block. +X is its left and -Z its front.
"""

import math
from pathlib import Path

import numpy as np

from creature_assets import Builder, Painter, animate, lattice, lay_out, noise, smoothstep, wave, write_json
from geckolib_model import Model, pose_at

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/eldritchhorror"
GEOMETRY = ASSETS / "geckolib/models/entity/night_gaunt.geo.json"
ANIMATIONS = ASSETS / "geckolib/animations/entity/night_gaunt.animation.json"
TEXTURE = ASSETS / "textures/entity/night_gaunt.png"
VARIANT_TEXTURES = ROOT / "docs/art/night-gaunt/textures"

TEXTURE_SIZE = 128
# Texture pixels to a model unit.
DENSITY = 1.5

SIDES = {"left": 1, "right": -1}

# For each variant the darkest and the lightest colour of each material.
VARIANT = "oil-black"
VARIANTS = {
    "oil-black": {"hide": ((7, 8, 13), (104, 110, 136)), "membrane": ((38, 39, 60), (160, 160, 208)),
                  "horn": ((52, 50, 54), (238, 232, 222))},
    "deep-blue": {"hide": ((8, 13, 30), (84, 112, 174)), "membrane": ((26, 42, 90), (104, 136, 212)),
                  "horn": ((48, 54, 68), (226, 234, 244))},
    "ash-grey": {"hide": ((34, 34, 36), (160, 158, 158)), "membrane": ((66, 62, 65), (176, 166, 168)),
                 "horn": ((24, 22, 22), (116, 108, 102))},
}
# How strongly each variant shimmers green and violet.
FILM = {"oil-black": 0.45, "deep-blue": 0.45, "ash-grey": 0.12}

# ---------------------------------------------------------------------------------------------
# Shape. The joints of its left side; the right one mirrors them.

SHOULDER, ELBOW, WRIST = (4, 25.6, 0), (5, 16.6, 0.7), (5.2, 7.2, -0.3)
PALM = 2.8
HIP, KNEE, ANKLE = (1.6, 15, 0.3), (2.1, 8.4, -0.9), (2, 2.2, 1.2)
TAIL = ((0, 15, 1.4), (0, 8.5, 4.6), (0, 2.6, 9), (0, 0.8, 15.4), (0, 1.6, 20.6))
TAIL_BONES = ("tail", "tail_middle", "tail_end", "tail_barb")

# The wing lies flat at this depth. Its front edge goes from the shoulder over an elbow to the
# wrist, where it folds, and on along the first finger. The other fingers fan out from the wrist.
WING_DEPTH = 2.7
WING_ROOT, WING_WRIST = (1.4, 25.4), (12.5, 33.4)
FRONT_EDGE = (WING_ROOT, (6.6, 28.6), WING_WRIST, (23, 34.6), (32.5, 30))
FINGERS = (((23, 34.6), (32.5, 30)), ((22.5, 28), (29, 15.5)), ((17.6, 22.5), (20.8, 8)))
# The back edge hangs between these points, in arcs that rise by so much.
BACK_EDGE = (((1.4, 12.5), 0), ((12.5, 9), 2.6), ((20.8, 8.6), 2.4), ((29, 16), 3), ((32.5, 29.4), -0.5))
STRIP = 1.5


class NightGauntBuilder(Builder):
    def __init__(self):
        super().__init__("night_gaunt", TEXTURE_SIZE, (6, 4, 1.5))

    def limb(self, bone, material, start, end, thick, beyond=0.0):
        """Adds a cube from one point to another, `thick` wide and deep, that goes `beyond` both."""
        start, end = np.array(start, float), np.array(end, float)
        up = (start - end) / np.linalg.norm(start - end)
        lean = math.degrees(math.asin(np.clip(up[2], -1, 1)))
        roll = math.degrees(math.atan2(up[0], up[1]))
        wide, deep = thick
        self.add(bone, material, tuple((start + end) / 2), (wide, np.linalg.norm(start - end) + 2 * beyond, deep),
                 (-lean, 0, roll))


def sided(s, point):
    return (s * point[0], *point[1:])


def build():
    b = NightGauntBuilder()
    b.bone("root", (0, 0, 0))
    b.bone("body", (0, 18, 0), "root")
    b.bone("chest", (0, 20, 0), "body")
    b.bone("neck", (0, 27, 0.2), "chest")
    b.bone("head", (0, 29.6, 0), "neck")

    b.add("body", "hide", (0, 15.4, 0.3), (4.6, 3.2, 3))
    b.limb("body", "hide", (0, 21.6, 0), (0, 16.4, 0.2), (3, 2.4))
    b.add("chest", "hide", (0, 23.2, 0), (5, 4.6, 3.6))
    b.add("chest", "hide", (0, 25.8, 0.2), (7, 2.2, 3.2))
    # The knobs of its spine.
    for y in (22, 24, 26):
        b.add("chest", "hide", (0, y, 2.1), (1, 1, 1.2), (20, 0, 0))
    for y in (16, 18.2, 20):
        b.add("body", "hide", (0, y, 1.6 if y < 17 else 1.4), (0.9, 0.9, 1), (20, 0, 0))

    b.limb("neck", "hide", (0, 30.4, -0.1), (0, 26.4, 0.2), (1.8, 1.8))
    # One smooth front. Anything that stood out on it would read as a face.
    b.add("head", "hide", (0, 32.2, -0.4), (4.6, 6, 5))
    b.add("head", "hide", (0, 35.4, -0.2), (3.7, 0.7, 4))
    b.add("head", "hide", (0, 32.9, 2.4), (3.6, 3.8, 1))

    for side, s in SIDES.items():
        horn = [(1.8, 34.4, 0), (4.3, 37, 0.2), (4.9, 40.4, 0.6), (3.7, 43.6, 0.6), (2, 45.6, 0)]
        for at, thick in enumerate((1.5, 1.25, 0.95, 0.6)):
            b.limb("head", "horn", sided(s, horn[at]), sided(s, horn[at + 1]), (thick, thick), 0.2)
        arm(b, side, s)
        leg(b, side, s)
        wing(b, side, s)

    parent = "body"
    for at, (bone, thick) in enumerate(zip(TAIL_BONES, (1.7, 1.3, 0.95, 0.7))):
        b.bone(bone, TAIL[at], parent)
        b.limb(bone, "hide", TAIL[at], TAIL[at + 1], (thick, thick), 0.3)
        parent = bone
    _, y, z = TAIL[-1]
    for s in SIDES.values():
        b.limb("tail_barb", "horn", (0, y + 0.3, z + 2.2), (s * 2, y - 0.1, z - 1.2), (0.9, 0.6), 0.2)
    b.smudge("neck", (0, 28.5, 0), 3, 0.35)
    return b


def arm(b, side, s):
    b.bone(f"{side}_arm", sided(s, SHOULDER), "chest")
    b.limb(f"{side}_arm", "hide", sided(s, SHOULDER), sided(s, ELBOW), (1.5, 1.6), 0.4)
    b.bone(f"{side}_forearm", sided(s, ELBOW), f"{side}_arm")
    b.limb(f"{side}_forearm", "hide", sided(s, ELBOW), sided(s, WRIST), (1.15, 1.25), 0.3)
    b.limb(f"{side}_forearm", "hide", sided(s, (5.1, 17, 0.9)), sided(s, (5.1, 17.4, 2.4)), (0.7, 0.7))
    x, y, z = WRIST
    b.bone(f"{side}_hand", sided(s, WRIST), f"{side}_forearm")
    b.add(f"{side}_hand", "hide", (s * x, y - PALM / 2, z), (1.1, PALM + 0.3, 2.6))
    low = y - PALM
    b.bone(f"{side}_fingers", (s * x, low, z), f"{side}_hand")
    b.bone(f"{side}_fingertips", (s * x, low - 2.8, z), f"{side}_fingers")
    for at, length in ((-1, 2.6), (0, 3.1), (1, 2.5)):
        root, joint = z + at * 0.95, z + at * 1.3
        b.limb(f"{side}_fingers", "hide", (s * x, low, root), (s * x, low - 2.8, joint), (0.65, 0.65), 0.2)
        b.limb(f"{side}_fingertips", "horn", (s * x, low - 2.8, joint), (s * x, low - 2.8 - length, joint + at * 0.1),
               (0.45, 0.5))
    # The thumb comes out of the palm, and so faces the fingers when the hand closes.
    b.bone(f"{side}_thumb", (s * (x - 0.4), y - 1, z), f"{side}_hand")
    # Its claw is as dark as the rest: pale, the two looked like eyes when it reaches for a player.
    b.limb(f"{side}_thumb", "hide", (s * (x - 0.3), y - 0.9, z), (s * (x - 2.6), y - 3.7, z), (0.65, 0.75), 0.2)
    b.limb(f"{side}_thumb", "hide", (s * (x - 2.6), y - 3.7, z), (s * (x - 1.2), y - 6.1, z), (0.5, 0.55))

def leg(b, side, s):
    b.bone(f"{side}_leg", sided(s, HIP), "body")
    b.limb(f"{side}_leg", "hide", sided(s, HIP), sided(s, KNEE), (1.8, 2), 0.3)
    b.bone(f"{side}_shin", sided(s, KNEE), f"{side}_leg")
    b.limb(f"{side}_shin", "hide", sided(s, KNEE), sided(s, ANKLE), (1.2, 1.3), 0.3)
    x, y, z = ANKLE
    b.bone(f"{side}_foot", sided(s, ANKLE), f"{side}_shin")
    b.limb(f"{side}_foot", "hide", (s * x, y, z), (s * x, 0.7, z - 2), (1.3, 1.1), 0.2)
    for at in (-1, 0, 1):
        b.limb(f"{side}_foot", "horn", (s * x + at * 0.45, 0.8, z - 1.9), (s * x + at * 1.1, 0.3, z - 5 + abs(at) * 0.7),
               (0.5, 0.5))
    b.limb(f"{side}_foot", "horn", (s * x, y - 0.4, z + 0.2), (s * x, 0.6, z + 2), (0.5, 0.5))


def wing(b, side, s):
    """An arm with three long fingers, and a skin of upright strips between them that ends in arcs."""
    b.bone(f"{side}_wing", (s * WING_ROOT[0], WING_ROOT[1], WING_DEPTH), "chest")
    b.bone(f"{side}_wing_tip", (s * WING_WRIST[0], WING_WRIST[1], WING_DEPTH), f"{side}_wing")

    def bone_of(x):
        return f"{side}_wing" if x < WING_WRIST[0] else f"{side}_wing_tip"

    def spar(start, end, thick):
        b.limb(bone_of((start[0] + end[0]) / 2), "hide", (s * start[0], start[1], WING_DEPTH),
               (s * end[0], end[1], WING_DEPTH), (thick, thick), 0.25)

    spar(FRONT_EDGE[0], FRONT_EDGE[1], 1.7)
    spar(FRONT_EDGE[1], FRONT_EDGE[2], 1.4)
    for joint, tip in FINGERS:
        spar(WING_WRIST, joint, 1)
        spar(joint, tip, 0.75)
        # Each finger ends in a claw that stands out past the skin.
        way = (np.array(tip) - joint) / np.linalg.norm(np.array(tip) - joint)
        end = np.array(tip) + way * 1.7
        b.limb(f"{side}_wing_tip", "horn", (s * tip[0], tip[1], WING_DEPTH), (s * end[0], end[1], WING_DEPTH), (0.5, 0.5))
    # The hooked thumb at the fold.
    x, y = WING_WRIST
    b.limb(f"{side}_wing", "horn", (s * x, y, WING_DEPTH), (s * (x + 0.5), y + 3.2, WING_DEPTH - 0.4), (0.8, 0.8), 0.2)
    b.limb(f"{side}_wing", "horn", (s * (x + 0.5), y + 3.2, WING_DEPTH - 0.4), (s * (x - 0.3), y + 5, WING_DEPTH - 1.2),
           (0.5, 0.5))

    ends = [x for x, _ in FRONT_EDGE]
    for low, high in ((WING_ROOT[0], WING_WRIST[0]), (WING_WRIST[0], ends[-1])):
        count = round((high - low) / STRIP)
        width = (high - low) / count
        for at in range(count):
            x = low + (at + 0.5) * width
            top = np.interp(x, ends, [y for _, y in FRONT_EDGE])
            bottom = back_edge(x)
            b.add(bone_of(x), "membrane", (s * x, (top + bottom) / 2, WING_DEPTH), (width, top - bottom, 0.35))


def back_edge(x):
    for (start, _), (end, rise) in zip(BACK_EDGE, BACK_EDGE[1:]):
        if x <= end[0]:
            share = (x - start[0]) / (end[0] - start[0])
            return start[1] + (end[1] - start[1]) * share + 4 * rise * share * (1 - share)
    return BACK_EDGE[-1][0][1]


# ---------------------------------------------------------------------------------------------
# Colour.

class NightGauntPainter(Painter):
    def paint(self, colors, shimmer):
        spot, up = self.spot, self.normal[:, 1]
        blotches = noise(spot, (3.2, 5, 3.2), 23)
        speck = lattice(np.stack((*self.pixel.T, self.owner), axis=1), 5)
        hide, membrane, horn = (self.material == name for name in ("hide", "membrane", "horn"))

        # Wet rubber: dark, with soft streaks of light along it and brighter edges.
        streaks = smoothstep(0.6, 0.8, noise(spot, (1.5, 7, 1.5), 61))
        light = 0.26 + 0.12 * up + 0.2 * (blotches - 0.5) + 0.07 * (speck - 0.5) + 0.34 * streaks
        light += np.where(self.edge, 0.06, 0)
        # Hardly a mark where a face would be.
        front = (self.bone == "head") & hide
        light = np.where(front, 0.3 + 0.1 * up + 0.12 * (blotches - 0.5), light)

        # The skin of the wings is thinner and lighter towards its back edge, with veins that fan out.
        out, height = np.abs(spot[:, 0]), spot[:, 1]
        around = np.degrees(np.arctan2(out - WING_WRIST[0], WING_WRIST[1] - height))
        veins = np.abs((around / 15 + 0.5 * noise(spot, (7, 7, 7), 71)) % 1 - 0.5) < 0.05
        from_wrist = np.hypot(out - WING_WRIST[0], height - WING_WRIST[1])
        skin = 0.34 + 0.4 * smoothstep(4, 24, from_wrist) + 0.3 * (blotches - 0.5) + 0.08 * (speck - 0.5)
        light = np.where(membrane, skin - np.where(veins, 0.16, 0), light)

        # Horns and claws are dark at the root, and pale and ringed towards the tip.
        rings = 0.07 * np.sin(height * 3.4)
        pale = np.where(self.bone == "head", smoothstep(34, 45, height), 0.55)
        light = np.where(horn, 0.14 + 0.62 * pale + rings + 0.1 * (speck - 0.5), light)
        light = np.clip(light, 0, 1)[:, None]

        dark = np.array([colors[material][0] for material in self.material], float)
        bright = np.array([colors[material][1] for material in self.material], float)
        color = dark + (bright - dark) * light
        # A film of oil: the lighter parts turn a little green here and violet there.
        film = (noise(spot, (6, 8, 6), 83) - 0.5)[:, None] * np.array((0.7, -0.5, 0.3))
        color *= 1 + np.where(horn, 0, shimmer)[:, None] * film
        shadow = 0.5 + 0.5 * smoothstep(0.1, 0.8, self.openness)
        shadow = np.where(membrane, 1, shadow)
        return self.image(color * (shadow * self.darkening)[:, None])


# ---------------------------------------------------------------------------------------------
# Animation.

# In `carry` the hands hold the player by the shoulders, whatever the body does. The game hangs a player's feet
# 1.6 blocks below the night-gaunt's own (ModEntities.NIGHT_GAUNT), and draws them at 15/16 of their model's size.
PLAYER_FEET = -1.6 * 16
PLAYER_SCALE = 0.9375
PLAYER_SHOULDER = (6 * PLAYER_SCALE, PLAYER_FEET + 24 * PLAYER_SCALE, 0)
# Where the wrist is from the top of the player's shoulder, which is between the fingers and the thumb.
GRIP = (0, 2.9, -2.15)

LENGTHS = (math.dist(SHOULDER, ELBOW), math.dist(ELBOW, WRIST))


def mirrored(point):
    """A point as the posed model has it, whose X goes the other way."""
    return np.array(point, float) * (-1, 1, 1)


def turn_between(start, end):
    """The smallest turn that takes one direction to the other."""
    start, end = start / np.linalg.norm(start), end / np.linalg.norm(end)
    x, y, z = np.cross(start, end)
    skew = np.array(((0, -z, y), (z, 0, -x), (-y, x, 0)))
    return np.eye(3) + skew + skew @ skew / (1 + start @ end)


def file_rotation(matrix):
    """The rotation as the files give it: see geckolib_model."""
    return (-math.degrees(math.atan2(matrix[2, 1], matrix[2, 2])), -math.degrees(math.asin(np.clip(-matrix[2, 0], -1, 1))),
            math.degrees(math.atan2(matrix[1, 0], matrix[0, 0])))


class Pose:
    """How far bones are turned from their rest position, and how far the body has moved from its own."""

    def __init__(self, moved, **turns):
        self.moved = moved
        self.turns = turns

    def both(self, bone, turn):
        """Turns a bone of each side, given the turn of the left one."""
        x, y, z = turn
        self.turns[f"left_{bone}"] = (x, y, z)
        self.turns[f"right_{bone}"] = (x, -y, -z)

    def wings(self, beat, fold, sweep=0.0):
        """Raises the wings by so many degrees, folds their outer half back, and sweeps them towards the tail."""
        self.both("wing", (0, -beat, -sweep))
        self.both("wing_tip", (0, -fold, 0))

    def tail(self, bends, phase, sway):
        """Bends each part of the tail up or down, and has it sway in a wave that runs to its end."""
        for at, (bone, bend) in enumerate(zip(TAIL_BONES, bends)):
            self.turns[bone] = (bend + wave(phase - 0.13 * at, sway * 0.4), wave(phase - 0.16 * at, sway), 0)

    def hold(self, side):
        """Bends an arm so that its hand lies on the player's shoulder with the fingers in front."""
        s = SIDES[side]
        placed = SKELETON.bone_matrices(self.channels(tuple(SKELETON.bones)))["chest"]
        chest = placed[:3, :3]
        shoulder = (placed @ (*mirrored(sided(s, SHOULDER)), 1))[:3]
        wrist = mirrored(sided(s, np.add(PLAYER_SHOULDER, GRIP)))
        across = wrist - shoulder
        distance = np.linalg.norm(across)
        first, second = LENGTHS
        if distance >= first + second:
            raise SystemExit(f"Its arms are too short to carry a player, by {distance - first - second:.2f}")
        along = across / distance
        near = (first ** 2 + distance ** 2 - second ** 2) / (2 * distance)
        # The elbows point out and back.
        out = np.array((-s * 1.0, 0, 0.5))
        out -= along * (out @ along)
        elbow = shoulder + along * near + out / np.linalg.norm(out) * math.sqrt(first ** 2 - near ** 2)
        upper = turn_between(chest @ mirrored(sided(s, np.subtract(ELBOW, SHOULDER))), elbow - shoulder) @ chest
        lower = turn_between(upper @ mirrored(sided(s, np.subtract(WRIST, ELBOW))), wrist - elbow) @ upper
        # The palm looks back: its left hand's faces right at rest.
        hand = np.array(((0, 0, -s), (0, 1, 0), (s, 0, 0)), float)
        self.turns[f"{side}_arm"] = file_rotation(chest.T @ upper)
        self.turns[f"{side}_forearm"] = file_rotation(upper.T @ lower)
        self.turns[f"{side}_hand"] = file_rotation(lower.T @ hand)

    def channels(self, bones):
        pose = {bone: {"rotation": self.turns.get(bone, (0, 0, 0))} for bone in bones}
        if "body" in bones:
            pose["body"]["position"] = self.moved
        return pose


def fly(time, length):
    """A slow wingbeat, with the body slung below it and the limbs trailing."""
    phase = time / length
    beat = wave(phase)
    late = wave(phase - 0.14)
    pose = Pose((0, -1.3 * wave(phase + 0.25), -0.7), body=(50 + 3 * late, 0, 0), chest=(4 - 3 * late, 0, 0),
                neck=(-14, 0, 0), head=(-22 + 2 * late, 0, wave(phase, 2)))
    pose.wings(12 + 34 * beat, 8 - 26 * wave(phase + 0.17), 4)
    pose.both("arm", (10 + 3 * late, 0, -7))
    pose.both("forearm", (-34 - 3 * late, 0, 4))
    pose.both("hand", (14, 0, 0))
    pose.both("fingers", (0, 0, 10))
    pose.both("fingertips", (0, 0, 14))
    for side, s in SIDES.items():
        trail = wave(phase - 0.2 - 0.06 * s, 4)
        pose.turns[f"{side}_leg"] = (2 + trail + 3 * s, 0, -3 * s)
        pose.turns[f"{side}_shin"] = (24 + trail, 0, 0)
        pose.turns[f"{side}_foot"] = (42, 0, 0)
    pose.tail((-14, 2, -32, -18), phase, 9)
    return pose


def swoop(time, length):
    """It drops with its wings half folded above it and its arms stretched down for its prey."""
    phase = time / length
    shake = wave(phase, 1.5)
    pose = Pose((0, 0, 0), body=(34, 0, 0), chest=(8, 0, 0), neck=(0, 0, 0), head=(14, 0, shake))
    pose.wings(54 + 2 * shake, 34 - 3 * shake, 22)
    pose.both("arm", (-76 + shake, 0, -5))
    pose.both("forearm", (-12 - shake, 0, 6))
    pose.both("hand", (6, 0, 0))
    pose.both("fingers", (0, 0, -24 + 2 * shake))
    pose.both("fingertips", (0, 0, 30))
    pose.both("thumb", (0, 0, 16))
    for side, s in SIDES.items():
        pose.turns[f"{side}_leg"] = (-26 + 6 * s + shake, 0, -4 * s)
        pose.turns[f"{side}_shin"] = (48 - shake, 0, 0)
        pose.turns[f"{side}_foot"] = (26, 0, 0)
    pose.tail((34, 14, -6, -10), phase, 4)
    return pose


def carry(time, length):
    """A heavier wingbeat, with the arms straight down and the hands closed on the player's shoulders."""
    phase = time / length
    beat = wave(phase)
    late = wave(phase - 0.14)
    pose = Pose((0, -4.2 - 0.5 * wave(phase + 0.25), 6.4), body=(66 + 1.5 * late, 0, 0), chest=(4 - 1.5 * late, 0, 0),
                neck=(-20, 0, 0), head=(-26 + 2 * late, 0, 0))
    pose.wings(16 + 36 * beat, 6 - 28 * wave(phase + 0.17))
    for side in SIDES:
        pose.hold(side)
    pose.both("fingers", (0, 0, -14))
    pose.both("fingertips", (0, 0, 18))
    pose.both("thumb", (0, 0, 44))
    for side, s in SIDES.items():
        trail = wave(phase - 0.2 - 0.06 * s, 3)
        pose.turns[f"{side}_leg"] = (-12 + trail + 3 * s, 0, -3 * s)
        pose.turns[f"{side}_shin"] = (20 + trail, 0, 0)
        pose.turns[f"{side}_foot"] = (40, 0, 0)
    pose.tail((-62, -20, -4, 6), phase, 7)
    return pose


# ---------------------------------------------------------------------------------------------

SHAPE = build()
GEOMETRY_DATA = SHAPE.geometry()
FACES = lay_out(GEOMETRY_DATA, DENSITY)
SKELETON = Model(GEOMETRY_DATA)

MOVING = tuple(bone for bone in SKELETON.bones if bone != "root")
# Each animation with its length in seconds, whether it loops, and the bones that it moves.
CYCLES = {"fly": (fly, 2.0, True, MOVING), "swoop": (swoop, 0.6, True, MOVING), "carry": (carry, 1.4, True, MOVING)}


def main():
    animations = animate(CYCLES)
    write_json(GEOMETRY, GEOMETRY_DATA)
    write_json(ANIMATIONS, animations)
    # Shadows are taken as it flies, for it is seen on the wing.
    painter = NightGauntPainter(GEOMETRY_DATA, SHAPE, FACES, pose_at(animations["animations"]["fly"], 0))
    VARIANT_TEXTURES.mkdir(parents=True, exist_ok=True)
    TEXTURE.parent.mkdir(parents=True, exist_ok=True)
    for name, colors in VARIANTS.items():
        image = painter.paint(colors, FILM[name])
        image.save(VARIANT_TEXTURES / f"{name}.png", optimize=True)
        if name == VARIANT:
            image.save(TEXTURE, optimize=True)


if __name__ == "__main__":
    main()
