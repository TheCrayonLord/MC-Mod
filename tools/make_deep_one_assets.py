#!/usr/bin/env python3
"""Writes the Deep One's model, its three textures and its animations. Needs numpy and Pillow.

Run from anywhere. It overwrites the files that the game loads, in src/main/resources/assets/eldritchhorror.
Each Deep One has one of the textures for good, so the names in VARIANTS are those of DeepOneVariant. Draw them
afterwards with tools/render_creature.py deep_one.

Its body has to stay within its hitbox (ModEntities.DEEP_ONE), which is what makes it so narrow for its height:
DeepOneAssetsTest says what may stand out, and by how much. Lengths are in model units, 16 to a block. +X is its
left and -Z its front.
"""

import math
from pathlib import Path

import numpy as np

from creature_assets import Builder, Painter, animate, keys, lattice, lay_out, noise, smoothstep, wave, write_json
from geckolib_model import Model

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/eldritchhorror"
GEOMETRY = ASSETS / "geckolib/models/entity/deep_one.geo.json"
ANIMATIONS = ASSETS / "geckolib/animations/entity/deep_one.animation.json"
TEXTURES = ASSETS / "textures/entity"

TEXTURE_SIZE = 128
# Texture pixels to a model unit.
DENSITY = 1.85

SIDES = {"left": 1, "right": -1}

# For each variant the darkest and the lightest colour of each material, and how far its pale belly goes up
# its sides, from 0 to 1.
VARIANTS = {
    "grey_green": {"hide": ((16, 27, 23), (126, 150, 118)), "belly": ((86, 92, 70), (206, 208, 172)),
                   "fin": ((26, 34, 30), (142, 148, 104)), "reach": 0.3},
    "pale_belly": {"hide": ((34, 40, 46), (142, 152, 156)), "belly": ((128, 124, 116), (240, 234, 220)),
                   "fin": ((52, 48, 54), (190, 166, 162)), "reach": 0.75},
    "dark_brine": {"hide": ((6, 13, 20), (64, 100, 108)), "belly": ((44, 62, 62), (136, 158, 144)),
                   "fin": ((12, 22, 32), (70, 124, 128)), "reach": 0.15},
}
# The same for all.
COMMON = {"eye": ((70, 70, 52), (255, 253, 230)), "gill": ((40, 6, 10), (172, 50, 50)),
          "mouth": ((22, 8, 12), (104, 42, 46)), "tooth": ((120, 112, 84), (240, 234, 204))}

# ---------------------------------------------------------------------------------------------
# Shape. The joints of its left side; the right one mirrors them.

HIPS = (0, 10.4, 2.4)
WAIST = (0, 16.2, 2.2)
NAPE = (0, 23, -2)
SHOULDER, ELBOW, WRIST = (5.8, 22.8, 1), (6.3, 13.9, 2.2), (5.8, 6.8, -1)
HIP, KNEE, ANKLE = (1.9, 10.2, 2.4), (2.1, 5.6, 0.7), (2.1, 1.9, 2.9)

EYE = (3.3, 24.4, -5.6)
PUPIL = 0.95


def sided(s, point):
    return (s * point[0], *point[1:])


def build():
    b = Builder("deep_one", TEXTURE_SIZE, (4, 3, 1))
    b.bone("root", (0, 0, 0))
    b.bone("body", HIPS, "root")
    b.bone("chest", WAIST, "body")
    b.bone("head", NAPE, "chest")
    b.bone("jaw", (0, 21.4, -3.6), "head")

    # A long trunk that widens all the way up, and bends forwards into a hump that is higher than the head.
    b.add("body", "hide", (0, 10.9, 2.2), (5.6, 3.6, 4.4))
    b.add("body", "hide", (0, 14.4, 2.1), (6.2, 4.6, 5), (-2, 0, 0))
    b.add("body", "hide", (0, 13.8, -0.4), (4.6, 4.2, 1.4), (-4, 0, 0))
    b.add("chest", "hide", (0, 18.9, 1.7), (6.8, 6.6, 5.4), (9, 0, 0))
    b.add("chest", "hide", (0, 18.6, -0.8), (5, 5.2, 1), (9, 0, 0))
    b.add("chest", "hide", (0, 23.4, 1), (10.2, 4.6, 6), (24, 0, 0))
    b.add("chest", "hide", (0, 26, 1.3), (7.2, 2.2, 5), (24, 0, 0))
    # There is no neck: the head hangs straight out of the front of the shoulders.
    b.add("chest", "hide", (0, 22.9, -2), (6.2, 5.4, 3.6), (20, 0, 0))
    for s in SIDES.values():
        for at in range(3):
            z = -3.2 + at * 0.8
            b.add("chest", "gill", (s * 3.2, 21.6, z), (0.7, 3.8 - at * 0.3, 0.45), (-8, 0, 0))
            b.add("chest", "hide", (s * 3.4, 21.7, z - 0.4), (0.7, 4 - at * 0.3, 0.3), (-8, 0, 0))
        # Old growths from the sea bed.
        b.add("chest", "tooth", (s * 2.9, 26.95 + s * 0.4, 1.3 + s * 0.9), (1.2, 0.8, 1.2), (24, 0, s * -10))
        b.add("chest", "tooth", (s * 4.3, 25.9, 1.3 + s * 0.3), (0.8, 0.7, 0.8), (24, 0, s * -10))

    head(b)
    for side, s in SIDES.items():
        arm(b, side, s)
        leg(b, side, s)

    # The fin down its head and back, highest over the shoulders, with its roots inside the hide. Bones of its own tell it from the body itself.
    for bone, pivot in (("head", NAPE), ("chest", WAIST), ("body", HIPS)):
        b.bone(f"{bone}_fin", pivot, bone)
    fin(b, "head_fin", ((0, 26.1, -7), (0, 26.4, -5.2), (0, 26.4, -3.4)), ((0, 27, -6.5), (0, 28.6, -4.1), (0, 29.4, -1.8)))
    fin(b, "chest_fin", ((0, 26.7, 0.6), (0, 27.3, 2.6), (0, 25.1, 3.2), (0, 22.2, 3.8), (0, 18.6, 3.9)),
        ((0, 30.6, 2), (0, 31, 5), (0, 27.2, 7.2), (0, 22.8, 7.6), (0, 18.4, 7)))
    fin(b, "body_fin", ((0, 15.8, 4.5), (0, 13.4, 4.4), (0, 11.2, 4.2)), ((0, 15.3, 6.7), (0, 12.6, 6.2), (0, 10.4, 5.5)))
    return b


def head(b):
    b.add("head", "hide", (0, 24.2, -5.5), (6.4, 4.2, 5))
    b.add("head", "hide", (0, 26.1, -5), (4.6, 0.9, 4))
    # A bare slope down to a blunt upper lip: anything on it, were it only nostrils, would read as eyes that look
    # ahead. The mouth is as wide as the head.
    b.add("head", "hide", (0, 22.9, -7.6), (6.6, 1.7, 2.6))
    b.add("head", "hide", (0, 24.4, -7.7), (5.4, 3, 1.4), (-20, 0, 0))
    b.add("head", "mouth", (0, 21.7, -6), (5.8, 1, 4.6))
    for s in SIDES.values():
        # An eye like half a ball, with nothing that could ever close over it.
        x, y, z = sided(s, EYE)
        for tall, deep in ((4.6, 3.1), (3.1, 4.6), (3.7, 3.7)):
            b.add("head", "hide", (x, y, z), (1.1, tall, deep))
        for thick, tall, deep in ((1.4, 4.2, 2.1), (1.4, 2.1, 4.2), (1.4, 3.4, 3.4), (1.7, 3.2, 3.2)):
            b.add("head", "eye", (x + s * (thick / 2 - 0.45), y, z), (thick, tall, deep))
        # The lip hangs down over the corners of the mouth, and back along the cheek.
        b.add("head", "hide", (s * 2.9, 21.5, -7.5), (1.5, 2, 2.7), (0, 0, s * 24))
        b.add("head", "hide", (s * 3.1, 21.3, -5.1), (0.9, 2.2, 3.2), (6, 0, 0))

    b.add("jaw", "hide", (0, 20.3, -6), (7, 1.5, 5.3), (-2, 0, 0))
    b.add("jaw", "mouth", (0, 21.15, -6.1), (6, 0.5, 4.6), (-2, 0, 0))
    b.add("jaw", "hide", (0, 19.1, -5.5), (5, 1.3, 3.8), (-8, 0, 0))
    # Thin teeth of all lengths that stand up over the upper lip.
    for x, tall in ((-2.1, 1), (-1.5, 1.7), (-0.7, 1.1), (0.1, 1.5), (0.8, 0.9), (1.4, 1.9), (2.2, 1.2)):
        b.add("jaw", "tooth", (x, 20.7 + tall / 2, -8.8), (0.3, tall, 0.3), (0, 0, 4 * math.sin(7 * x)))
    for s in SIDES.values():
        # Barbels at the corners of the mouth.
        b.limb("jaw", "fin", (s * 2.9, 19.6, -8.2), (s * 3.3, 17, -8), (0.45, 0.45))


def fin(b, bone, roots, tips):
    """Spines from each root to its tip, and a skin between them that falls short of the tips."""
    roots, tips = np.array(roots, float), np.array(tips, float)
    for root, tip in zip(roots, tips):
        b.limb(bone, "fin", tip, root, (0.55, 0.55), 0.15)
    for at in range(len(roots) - 1):
        for part in (0.25, 0.75):
            low = roots[at] + (roots[at + 1] - roots[at]) * part
            high = tips[at] + (tips[at + 1] - tips[at]) * part
            high = low + (high - low) * 0.78
            way = (high - low) / np.linalg.norm(high - low)
            across = roots[at + 1] - roots[at] + tips[at + 1] - tips[at]
            width = np.linalg.norm(across / 2 - way * (way @ across / 2)) / 2 + 0.12
            b.limb(bone, "skin", high, low, (0.28, width), 0.1)


def arm(b, side, s):
    """It reaches down to the shins, and thickens towards the hand."""
    b.bone(f"{side}_arm", sided(s, SHOULDER), "chest")
    b.add(f"{side}_arm", "hide", sided(s, (5.9, 22.7, 1.2)), (3.8, 5.2, 5.2), (14, 0, 0))
    b.limb(f"{side}_arm", "hide", sided(s, SHOULDER), sided(s, ELBOW), (2.7, 3.3), 0.3)
    b.bone(f"{side}_forearm", sided(s, ELBOW), f"{side}_arm")
    b.limb(f"{side}_forearm", "hide", sided(s, ELBOW), sided(s, WRIST), (2.3, 2.8), 0.3)
    fin(b, f"{side}_forearm", [sided(s, p) for p in ((6.4, 13.5, 3.3), (6.2, 11.1, 2.3), (6, 8.8, 1.2))],
        [sided(s, p) for p in ((6.5, 15.1, 5.2), (6.4, 11.9, 5.1), (6.1, 9, 3.4))])
    x, y, z = WRIST
    b.bone(f"{side}_hand", sided(s, WRIST), f"{side}_forearm")
    b.add(f"{side}_hand", "hide", (s * x, y - 1.2, z - 0.1), (1.5, 2.8, 3), (4, 0, 0))
    b.bone(f"{side}_fingers", (s * x, y - 2.4, z - 0.1), f"{side}_hand")
    roots = [(s * x, y - 2.2, z - 0.1 + at * 0.85) for at in (-1.5, -0.5, 0.5, 1.5)]
    ends = [(s * (x + 0.1), y - 5.2 + abs(at) * 0.5, z - 0.3 + at * 1.5) for at in (-1.5, -0.5, 0.5, 1.5)]
    webbed(b, f"{side}_fingers", roots, ends, 0.75, 0.9)
    b.limb(f"{side}_hand", "hide", (s * (x - 0.5), y - 0.9, z - 1.2), (s * (x - 1.4), y - 3.2, z - 2), (0.7, 0.7), 0.1)


def leg(b, side, s):
    """Short and bent, on a broad flat foot."""
    b.bone(f"{side}_leg", sided(s, HIP), "body")
    b.limb(f"{side}_leg", "hide", sided(s, HIP), sided(s, KNEE), (2.7, 3.2), 0.5)
    b.bone(f"{side}_shin", sided(s, KNEE), f"{side}_leg")
    b.limb(f"{side}_shin", "hide", sided(s, KNEE), sided(s, ANKLE), (2.1, 2.2), 0.4)
    fin(b, f"{side}_shin", [sided(s, p) for p in ((2.2, 5.4, 2), (2.2, 3, 3.3))],
        [sided(s, p) for p in ((2.7, 5.6, 3.9), (2.7, 3.4, 5))])
    x, y, z = ANKLE
    b.bone(f"{side}_foot", sided(s, ANKLE), f"{side}_shin")
    b.add(f"{side}_foot", "hide", (s * x, 0.95, z - 1.4), (2.6, 1.5, 4.4), (6, 0, 0))
    roots = [(s * x + at * 0.8, 0.65, z - 3) for at in (-1, 0, 1)]
    ends = [(s * x + at * 1.75, 0.4, z - 7.6 + abs(at) * 0.9) for at in (-1, 0, 1)]
    webbed(b, f"{side}_foot", roots, ends, 0.7, 0.9)


def webbed(b, bone, roots, ends, thick, share):
    """Fingers or toes with claws, and a skin between them for this share of their length."""
    roots, ends = np.array(roots, float), np.array(ends, float)
    for root, end in zip(roots, ends):
        tip = root + (end - root) * 0.74
        b.limb(bone, "hide", root, tip, (thick, thick), 0.15)
        b.limb(bone, "tooth", tip, end, (thick * 0.6, thick * 0.6))
    for at in range(len(roots) - 1):
        low = (roots[at] + roots[at + 1]) / 2
        high = low + ((ends[at] + ends[at + 1]) / 2 - low) * 0.74 * share
        gap = (ends[at + 1] - ends[at]) * 0.55 + (roots[at + 1] - roots[at]) * 0.3
        flat = abs(gap[0]) > abs(gap[2])
        b.limb(bone, "skin", low, high, (np.linalg.norm(gap), 0.3) if flat else (0.3, np.linalg.norm(gap)))


# ---------------------------------------------------------------------------------------------
# Colour.

class DeepOnePainter(Painter):
    def paint(self, colors):
        spot, normal = self.spot, self.normal
        x, y, z = spot.T
        blotches = noise(spot, (2.6, 3.4, 2.6), 31)
        speck = lattice(np.stack((*self.pixel.T, self.owner), axis=1), 7)
        is_a = {name: self.material == name for name in (*COMMON, "hide", "fin", "skin")}
        kinds = np.select([is_a["skin"]], ["fin"], self.material)

        # Pale below and in front, dark above and behind, as a fish is.
        trunk = np.isin(self.bone, ("body", "chest", "head", "jaw"))
        front = np.where(trunk, -normal[:, 2] * 0.9 - normal[:, 1] * 0.5 - 0.22 * np.maximum(np.abs(x) - 2, 0),
                         -np.sign(x) * normal[:, 0] * 0.5 - 0.1)
        front -= np.where(np.isin(self.bone, ("head",)), 0.55, 0) + np.where(y > 23.4, 0.5, 0) * trunk
        front += 1.1 * (noise(spot, (1.7, 1.7, 1.7), 41) - 0.5)
        # The chin and the upper lip always are.
        front += np.select([self.bone == "jaw", (self.bone == "head") & (y < 22.8)], [0.35, 0.5], 0)
        pale = smoothstep(0.5, 0.75, front + colors["reach"]) * is_a["hide"]

        # Overlapping scales on the dark side: rows that are shifted by half a scale each, each scale lit from above.
        around = np.where(np.abs(normal[:, 0]) > 0.7, z, x)
        row = np.floor(y / 1.35)
        across = (around / 1.5 + 0.5 * (row % 2)) % 1
        scale = (y / 1.35 % 1 > 0.66).astype(float) - 0.8 * ((y / 1.35 % 1 < 0.34) | (across < 0.3))
        wet = smoothstep(0.62, 0.8, noise(spot, (1.3, 6, 1.3), 67))

        light = 0.34 + 0.1 * normal[:, 1] + 0.5 * (blotches - 0.5) + 0.1 * (speck - 0.5) + 0.3 * wet
        light += 0.16 * scale * (1 - pale) + np.where(self.edge, 0.06, 0)
        belly = 0.62 + 0.3 * (blotches - 0.5) + 0.1 * (speck - 0.5) + 0.14 * wet
        # Folds across the belly.
        belly -= np.where((y % 1.9 < 0.6) & np.isin(self.bone, ("body", "chest")), 0.17, 0)
        # Spines are pale, and the skin between them dark with bright veins.
        light = np.where(is_a["fin"], 0.62 + 0.4 * (speck - 0.5), light)
        light = np.where(is_a["skin"], 0.3 + 0.4 * (blotches - 0.5) + 0.24 * (speck - 0.5), light)
        light = np.where(is_a["gill"], 0.55 + 0.5 * (speck - 0.5), light)
        light = np.where(is_a["mouth"], 0.3 + 0.4 * (speck - 0.5), light)
        light = np.where(is_a["tooth"], 0.62 + 0.5 * (speck - 0.5), light)

        # A round black pupil in the middle of each eye's outer face, which looks straight out to the side.
        off = np.hypot(y - EYE[1], z - EYE[2])
        outer = np.abs(normal[:, 0]) > 0.7
        gaze = np.where(off > 1.9, 0.92, 1)
        light = np.where(is_a["eye"], gaze + 0.1 * (speck - 0.5), light)

        light, belly = np.clip(light, 0, 1)[:, None], np.clip(belly, 0, 1)[:, None]
        palette = {**COMMON, **colors}
        dark = np.array([palette[kind][0] for kind in kinds], float)
        bright = np.array([palette[kind][1] for kind in kinds], float)
        color = dark + (bright - dark) * light
        low, high = np.array(colors["belly"], float)
        color += (low + (high - low) * belly - color) * pale[:, None]
        # It is only four pixels wide. Those at its corners are less dark, or it would look like a plus sign.
        pupil = (is_a["eye"] & outer) * np.select([off < PUPIL, off < 1.3 * PUPIL], [1, 0.78], 0)
        color += (np.array((10, 12, 12)) - color) * pupil[:, None]
        shadow = 0.5 + 0.5 * smoothstep(0.08, 0.7, self.openness)
        shadow = np.where(is_a["eye"] | is_a["skin"], 1, shadow)
        return self.image(color * (shadow * self.darkening)[:, None])


# ---------------------------------------------------------------------------------------------
# Animation. An attack moves only what `walk` and `swim` can do without, as it is played on top of them.

class Pose:
    """How far bones are turned from their rest position, and how far the body has moved from its own."""

    def __init__(self, moved=(0, 0, 0), **turns):
        self.moved = moved
        self.turns = turns

    def side(self, side, **turns):
        """Turns bones of one side, given the turns that they would have on the left."""
        for bone, (x, y, z) in turns.items():
            s = SIDES[side]
            self.turns[f"{side}_{bone}"] = (x, s * y, s * z)

    def channels(self, bones):
        pose = {bone: {"rotation": self.turns.get(bone, (0, 0, 0))} for bone in bones}
        if "body" in bones:
            pose["body"]["position"] = self.moved
        return pose


def idle(time, length):
    """It hardly moves: a slow breath through the gills, and its head tilts a little, one eye up."""
    phase = time / length
    breath = wave(2 * phase)
    tilt = keys(time, (0, 0), (0.9, 0), (1.3, 9), (2.4, 9), (2.9, -6), (3.7, -6), (length, 0))
    pose = Pose(body=(0.8 * breath, 0, 0), chest=(-1.6 * breath, 0, 0), head=(1.2 * breath, tilt * 0.5, tilt),
                jaw=(2 + 2 * breath, 0, 0))
    for side, s in SIDES.items():
        sway = wave(phase - 0.1 * s)
        pose.side(side, arm=(1.5 * sway, 0, 0), forearm=(-3 + 1.5 * sway, 0, 0), hand=(2, 0, 0),
                  fingers=(4 * wave(phase + 0.25 * s), 0, 0))
    return pose


def walk(time, length):
    """A heavy waddle on bent legs, in which the whole trunk rolls over the foot that bears it."""
    phase = time / length
    roll = wave(phase)
    pose = Pose((0.1 * roll, -0.15 + 0.45 * abs(wave(phase + 0.25)), 0.9), body=(3, 3 * wave(phase + 0.25), 2.2 * roll),
                chest=(2, -5 * wave(phase + 0.25), -1.5 * roll), head=(-5 + 1.5 * wave(2 * phase), 0, -2 * roll),
                jaw=(4 + 2 * wave(2 * phase), 0, 0))
    for side, s in SIDES.items():
        step = phase + (0.25 if s > 0 else 0.75)
        swing, lift = wave(step), max(0, wave(step + 0.25))
        pose.side(side, leg=(-20 * swing - 8 * lift - 3, 0, -2.2 * s * roll), shin=(6 + 24 * lift, 0, 0),
                  foot=(18 * swing - 10 * lift - 6, 0, 0),
                  arm=(9 * swing - 2, 0, 0), forearm=(-10 + 5 * swing, 0, 0), hand=(6, 0, 0), fingers=(6 * swing, 0, 0))
    return pose


def swim(time, length):
    """Tipped forwards with its arms along its sides, driven by the legs in turn and a wave down its back."""
    phase = time / length
    beat = wave(phase)
    pose = Pose((0, 2.8 + 0.3 * wave(2 * phase), 2.8), body=(50 + 3 * beat, 2 * wave(phase - 0.1), 4 * beat),
                chest=(4 - 4 * wave(phase - 0.12), 0, -3 * beat), head=(-30 + 3 * wave(phase - 0.3), 0, -3 * beat),
                jaw=(3, 0, 0))
    for side, s in SIDES.items():
        kick = wave(phase + (0 if s > 0 else 0.5))
        late = wave(phase - 0.18 + (0 if s > 0 else 0.5))
        pose.side(side, leg=(10 + 20 * kick, 0, -2), shin=(20 + 13 * late, 0, 0), foot=(58 + 14 * late, 0, 0),
                  arm=(14 + 7 * late, 0, -3), forearm=(-20 - 6 * late, 0, 0), hand=(12 + 6 * late, 0, 0),
                  fingers=(8 * late, 0, 0))
    return pose


def attack(time, length):
    """Both arms come up and forwards at once, with the mouth wide open, and rake down and back."""
    def through(rest, raised, struck):
        return keys(time, (0, rest), (0.15, raised), (0.35, struck), (length, rest))

    pose = Pose(chest=(through(0, -6, 5), 0, 0), head=(through(0, -8, 4), 0, through(0, 4, -3)),
                jaw=(through(2, 34, 14), 0, 0))
    for side, s in SIDES.items():
        late = 0 if s > 0 else 8
        pose.side(side, arm=(through(0, -66 + late, -40 - late), 0, through(0, 4, -4)),
                  forearm=(through(-3, -62, -34), 0, 0), hand=(through(2, 30, -14), 0, 0),
                  fingers=(through(0, 24, -20), 0, 0))
    return pose


# ---------------------------------------------------------------------------------------------

SHAPE = build()
GEOMETRY_DATA = SHAPE.geometry()
FACES = lay_out(GEOMETRY_DATA, DENSITY)

MOVING = tuple(bone for bone in Model(GEOMETRY_DATA).bones if bone != "root" and not bone.endswith("_fin"))
STRIKING = ("chest", "head", "jaw",
            *(f"{side}_{bone}" for side in SIDES for bone in ("arm", "forearm", "hand", "fingers")))
# Each animation with its length in seconds, whether it loops, and the bones that it moves.
CYCLES = {"idle": (idle, 4.0, True, MOVING), "walk": (walk, 1.2, True, MOVING), "swim": (swim, 1.1, True, MOVING),
          "attack": (attack, 0.6, False, STRIKING)}


def main():
    write_json(GEOMETRY, GEOMETRY_DATA)
    write_json(ANIMATIONS, animate(CYCLES))
    painter = DeepOnePainter(GEOMETRY_DATA, SHAPE, FACES)
    TEXTURES.mkdir(parents=True, exist_ok=True)
    for name, colors in VARIANTS.items():
        painter.paint(colors).save(TEXTURES / f"deep_one_{name}.png", optimize=True)


if __name__ == "__main__":
    main()
