#!/usr/bin/env python3
"""Writes the screecher's model, animations and textures. Needs numpy and Pillow.

Run from anywhere. It overwrites the files that the game loads, in
src/main/resources/assets/eldritchhorror, with a texture for each colour in VARIANTS.
Draw them afterwards with tools/render_screecher.py.

Lengths are in model units, 16 to a block. +X is the screecher's left and -Z its front.
"""

import math
from pathlib import Path

import numpy as np

from creature_assets import SIDES, Builder, Painter, animate, keys, lattice, lay_out, noise, rounded, smoothstep, wave, \
    write_json
from geckolib_model import Model

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/eldritchhorror"
GEOMETRY = ASSETS / "geckolib/models/entity/screecher.geo.json"
ANIMATIONS = ASSETS / "geckolib/animations/entity/screecher.animation.json"
TEXTURES = ASSETS / "textures/entity"

TEXTURE_SIZE = 128
# Texture pixels to a model unit.
DENSITY = 1.3

# ---------------------------------------------------------------------------------------------
# Posture. Every bone is modelled standing straight up or hanging straight down, and is then
# tilted. A tilt is how far a bone leans in the world, in degrees: forwards for one that stands
# up, and backwards for one that hangs down.

THIGH, SHIN, INSTEP, SOLE = 16.5, 17.5, 11, 1.2
LOIN, CHEST, SHOULDER, NECK, NECK_UPPER = 9, 15, 1.5, 6.5, 6.5
ARM, FOREARM, PALM, FINGERS = 26, 25, 4, 12
HIP_X, HIP_DROP, WAIST = 4, 1, 2
ARM_X = 8.5

PARENTS = {
    "root": None, "hips": "root", "torso": "hips", "chest": "torso", "ribs": "chest", "shoulders": "chest",
    "neck": "shoulders", "neck_upper": "neck", "head": "neck_upper", "jaw_l": "head", "jaw_r": "head",
}
TILTS = {
    "root": 0, "hips": 0, "torso": 10, "chest": 24, "ribs": 24, "shoulders": 30,
    "neck": 60, "neck_upper": 28, "head": 6, "jaw_l": 6, "jaw_r": 6,
}
for _side in SIDES:
    for _name, _parent, _tilt in (
            (f"leg_{_side}_upper", "hips", -35), (f"leg_{_side}_lower", f"leg_{_side}_upper", 40),
            (f"foot_{_side}", f"leg_{_side}_lower", -15), (f"toes_{_side}", f"foot_{_side}", 0),
            (f"arm_{_side}_upper", "shoulders", 18), (f"arm_{_side}_lower", f"arm_{_side}_upper", -26),
            (f"hand_{_side}", f"arm_{_side}_lower", -8), (f"fingers_{_side}", f"hand_{_side}", -4)):
        PARENTS[_name] = _parent
        TILTS[_name] = _tilt

# How far the arms are held away from the body, and the jaws apart, when at rest.
ARM_SPREAD, FOREARM_SPREAD, JAW_GAP = 7, -6, 5
# How far the backs of the hands are turned to the front.
HAND_TURN = 35


def hanging(length, tilt):
    """The (z, y) from the top of a bone that hangs down to its other end."""
    return np.array((math.sin(math.radians(tilt)), -math.cos(math.radians(tilt)))) * length


# The height at which the hips must be for the soles to be on the ground, and how far back they are.
HIP_HEIGHT = (HIP_DROP + SOLE - hanging(THIGH, TILTS["leg_l_upper"])[1] - hanging(SHIN, TILTS["leg_l_lower"])[1]
              - hanging(INSTEP, TILTS["foot_l"])[1])
HIP_BACK = 6


# ---------------------------------------------------------------------------------------------
# Shape. Heights here are from the hips: the builder moves everything to where it belongs.

class ScreecherBuilder(Builder):
    """Takes heights from the hips, and leans each bone as TILTS says."""

    def __init__(self):
        super().__init__("screecher", TEXTURE_SIZE, (7, 8, 3))

    def lean(self, name, pivot, turn=(0, 0)):
        """Starts a bone, turned by `turn` around Y and Z."""
        parent = PARENTS[name]
        self.bone(name, pivot, parent, (TILTS[name] - (TILTS[parent] if parent else 0), *turn))

    @staticmethod
    def placed(x, y, z):
        return rounded((x, y + HIP_HEIGHT, z + HIP_BACK))


def build():
    b = ScreecherBuilder()
    b.lean("root", (0, 0, 0))
    hips(b)
    loin(b)
    chest(b)
    for side in SIDES:
        leg(b, side)
        arm(b, side)
    neck(b)
    head(b)
    return b


def hips(b):
    b.lean("hips", (0, 0, 0))
    b.add("hips", "bone", (0, 0.5, 0.8), (5, 4, 4.4))
    b.add("hips", "joint", (0, -2.2, 0.4), (3, 2, 3))
    b.add("hips", "bone", (0, 0.4, 3.6), (2.4, 5, 1.6), (-14, 0, 0))
    for x in SIDES.values():
        b.add("hips", "bone", (x * 4, 1.8, 0.4), (2.2, 5.6, 5.4), (0, x * 12, x * -16))


def loin(b):
    """The starved waist: hardly more than a spine with what is left of the belly in front."""
    b.lean("torso", (0, WAIST, 0))
    for level in range(3):
        y = WAIST + 1.4 + level * 3.1
        b.add("torso", "bone", (0, y, 2), (3.2, 2.3, 3))
        b.add("torso", "bone", (0, y - 0.3, 4.2), (1, 1.5, 2), (24, 0, 0))
    b.add("torso", "joint", (0, WAIST + 4.5, 2), (2.2, 9.6, 2))
    b.add("torso", "gut", (0, WAIST + 1.8, -0.2), (5.4, 4.4, 2.8), (10, 0, 0))
    b.add("torso", "gut", (0, WAIST + 6.2, 0.2), (3.8, 6.4, 2.2), (-8, 0, 0))


def chest(b):
    low = WAIST + LOIN
    b.lean("chest", (0, low, 0))
    b.add("chest", "joint", (0, low + 7.5, 2.6), (2.6, 15, 2.6))
    for level in range(4):
        b.add("chest", "bone", (0, low + 1.8 + level * 3.5, 4.9), (1.1, 2, 2.8), (28, 0, 0))
    b.add("chest", "dark", (0, low + 8.4, -0.6), (6, 11, 4.4))

    b.lean("ribs", (0, low + 7, 0))
    # Half the width and the depth of each pair, from the lowest up. The lowest does not meet in front.
    for level, (half, depth) in enumerate(((5.2, 5.2), (6.3, 7.4), (6.8, 8), (6.5, 7.6), (5.4, 6.2))):
        y, back = low + 2 + level * 2.85, 2.6
        thick = 1.25
        droop = (16, 0, 0)
        for x in SIDES.values():
            around = (0, y, back)
            b.add("ribs", "bone", (x * half / 2, y, back), (half, thick, thick), droop, around)
            b.add("ribs", "bone", (x * half, y, back - depth / 2 + thick / 2), (thick, thick, depth), droop, around)
            if level > 0:
                b.add("ribs", "bone", (x * half / 2, y, back - depth + thick / 2), (half, thick, thick), droop, around)
    b.add("ribs", "bone", (0, low + 7.6, -4.9), (1.9, 10, 1.1), (-10, 0, 0))

    top = low + CHEST
    b.lean("shoulders", (0, top, 0))
    b.add("shoulders", "bone", (0, top - 0.2, 1.8), (6.4, 3.4, 4.6))
    b.add("shoulders", "bone", (0, top + 0.6, 4.7), (1.3, 2, 2.6), (20, 0, 0))
    for x in SIDES.values():
        b.add("shoulders", "bone", (x * 4.6, top - 0.2, -2.2), (8.2, 1.4, 1.4), (0, x * 20, x * 6))
        b.add("shoulders", "bone", (x * 4.8, top - 3, 4.2), (4.6, 6.6, 1.1), (-6, x * -14, x * 10))


def leg(b, side):
    x = SIDES[side] * HIP_X
    upper, lower, foot, toes = f"leg_{side}_upper", f"leg_{side}_lower", f"foot_{side}", f"toes_{side}"
    y = -HIP_DROP
    b.lean(upper, (x, y, 0))
    b.add(upper, "joint", (x, y, 0), (3.8, 3.8, 3.8))
    b.add(upper, "bone", (x, y - 5, 0.2), (3.6, 9, 4.6))
    b.add(upper, "bone", (x, y - 11.6, 0), (2.9, 7, 3.3))
    b.smudge(upper, (x, y, 0), 4, 0.25)

    y -= THIGH
    b.lean(lower, (x, y, 0))
    b.add(lower, "joint", (x, y, 0), (3.3, 3.3, 3.5))
    b.add(lower, "bone", (x, y + 0.2, -2), (2.3, 2.7, 1.1))
    b.add(lower, "bone", (x, y - 8.4, -0.3), (2.4, 14, 2.4))
    b.add(lower, "sinew", (x, y - 6, 1.5), (1.7, 8.5, 1.8))
    b.smudge(upper, (x, y, 0), 4.5, 0.38)
    b.smudge(lower, (x, y, 0), 4.5, 0.38)

    y -= SHIN
    b.lean(foot, (x, y, 0))
    b.add(foot, "joint", (x, y, 0), (2.9, 2.9, 2.9))
    b.add(foot, "bone", (x, y - 5.8, 0), (2.2, 9.4, 2.1))
    b.smudge(lower, (x, y, 0), 4, 0.38)
    b.smudge(foot, (x, y, 0), 4, 0.38)

    y -= INSTEP
    b.lean(toes, (x, y, 0))
    b.add(toes, "joint", (x, y + 0.1, -0.3), (3.4, 2.4, 2.8))
    for spread in (-1, 0, 1):
        turn, around = (0, spread * 21, 0), (x, y, 0)
        reach = 5.4 if spread == 0 else 4.6
        b.add(toes, "bone", (x + spread * 0.7, y - 0.4, -reach / 2 - 0.6), (1.2, 1.5, reach), turn, around)
        b.add(toes, "claw", (x + spread * 0.7, y - 0.7, -reach - 1.8), (0.8, 1, 2.8), turn, around)


def arm(b, side):
    s = SIDES[side]
    x = s * ARM_X
    upper, lower, hand, fingers = f"arm_{side}_upper", f"arm_{side}_lower", f"hand_{side}", f"fingers_{side}"
    y = WAIST + LOIN + CHEST
    b.lean(upper, (x, y, 0), (0, -s * ARM_SPREAD))
    b.add(upper, "bone", (x + s * 0.3, y - 0.2, 0), (3.7, 4.2, 4.2), (0, 0, s * 10))
    b.add(upper, "bone", (x, y - 13, 0), (2.3, 22.5, 2.5))
    b.add(upper, "sinew", (x - s * 0.2, y - 8.5, -1.4), (1.6, 11, 1.4))
    b.smudge(upper, (x, y, 0), 4, 0.25)

    y -= ARM
    b.lean(lower, (x, y, 0), (0, -s * FOREARM_SPREAD))
    b.add(lower, "joint", (x, y, 0), (3, 3.1, 3.1))
    b.add(lower, "bone", (x, y + 0.6, 2), (1.4, 2.6, 1.6), (20, 0, 0))
    # Two bones with a gap between them.
    b.add(lower, "bone", (x + s * 0.85, y - 12.7, 0.3), (1.2, 23.4, 1.7))
    b.add(lower, "bone", (x - s * 0.85, y - 12.7, -0.4), (1.2, 23.4, 1.5))
    b.add(lower, "sinew", (x, y - 5.5, -0.1), (2.1, 8, 2.3))
    b.smudge(upper, (x, y, 0), 5, 0.38)
    b.smudge(lower, (x, y, 0), 5, 0.38)

    y -= FOREARM
    b.lean(hand, (x, y, 0), (-s * HAND_TURN, 0))
    b.add(hand, "joint", (x, y, 0), (2.8, 2, 2.4))
    b.add(hand, "bone", (x, y - 2.6, 0), (2, 3.6, 4.4))
    b.smudge(lower, (x, y, 0), 4.5, 0.38)
    b.smudge(hand, (x, y, 0), 2.5, 0.4)

    y -= PALM
    b.lean(fingers, (x, y, 0))
    for at in range(4):
        z = (at - 1.5) * 1.35
        turn, around = ((at - 1.5) * 10, 0, 0), (x, y, z)
        knuckle = 5 - abs(at - 1.5) * 0.8
        b.add(fingers, "joint", (x, y - knuckle / 2 + 0.3, z), (1.2, knuckle, 1.2), turn, around)
        b.add(fingers, "claw", (x - s * 0.3, y - knuckle - 3.2, z), (0.8, 7.4, 1), turn, around)


def neck(b):
    low = WAIST + LOIN + CHEST + SHOULDER
    b.lean("neck", (0, low, 0))
    b.add("neck", "bone", (0, low + 3, 0.3), (3.6, 7.4, 3.6))
    b.lean("neck_upper", (0, low + NECK, 0))
    b.add("neck_upper", "bone", (0, low + NECK + 2.9, 0.3), (3, 7.6, 3.2))
    for bone, y in (("neck", low + 1.4), ("neck", low + 4.6), ("neck_upper", low + NECK + 1.2),
                    ("neck_upper", low + NECK + 4.2)):
        b.add(bone, "bone", (0, y, 2.6), (1.2, 1.7, 2.2), (26, 0, 0))
    for x in SIDES.values():
        b.add("neck", "sinew", (x * 1.5, low + 3.2, -1.8), (0.9, 6.6, 0.9), (0, 0, x * 7))
    b.smudge("neck", (0, low + NECK, 0), 3, 0.35)
    b.smudge("neck_upper", (0, low + NECK, 0), 3, 0.35)


def head(b):
    """A skull with no eyes, split from top to bottom into two jaws that swing out to the sides."""
    y = WAIST + LOIN + CHEST + SHOULDER + NECK + NECK_UPPER
    b.lean("head", (0, y, 0))
    b.add("head", "bone", (0, y + 0.3, -0.6), (7.6, 6.8, 7.6))
    b.add("head", "bone", (0, y + 3.8, 0.4), (5, 1.1, 7), (-7, 0, 0))
    b.add("head", "bone", (0, y + 0.3, 4.1), (5.2, 4.8, 2.6), (-12, 0, 0))
    b.add("head", "mouth", (0, y - 0.2, -4.6), (5, 5, 1))
    b.add("head", "mouth", (0, y - 1.2, -7.6), (1.3, 0.9, 6), (6, 0, 0))
    for x in SIDES.values():
        b.add("head", "joint", (x * 3.8, y - 1, -3.9), (1, 3, 2))
        b.smudge("head", (x * 3.8, y + 1.6, -2.4), 2.4, 0.4)

    for side, s in SIDES.items():
        jaw = f"jaw_{side}"
        b.lean(jaw, (s * 3.7, y, -4.4), (-s * JAW_GAP, 0))
        # The plates lean in towards the front, so that the snout narrows.
        b.add(jaw, "bone", (s * 3.1, y, -9), (0.9, 5.6, 9.4), (0, s * 7, 0))
        b.add(jaw, "bone", (s * 1.6, y + 2.4, -9), (2.9, 0.9, 9.2), (5, 0, 0))
        b.add(jaw, "bone", (s * 1.6, y - 2.4, -9), (2.9, 0.9, 9.2), (-5, 0, 0))
        b.add(jaw, "bone", (s * 1.5, y, -13.5), (2.6, 4.2, 1))
        b.add(jaw, "mouth", (s * 2.1, y, -9), (1.1, 4, 8.4), (0, s * 7, 0))
        b.smudge(jaw, (s * 3.6, y + 1.2, -7), 1.8, 0.3)
        # The teeth cross the split, those of one jaw between those of the other.
        shift = 0 if side == "l" else 1.2
        for at in range(3):
            along, length = -6.8 - at * 2.4 - shift, 1.9 + (at * 7 + int(shift)) % 3 * 0.35
            top = 3.1 - (-along - 6) * 0.09
            b.add(jaw, "tooth", (s * 0.3, y + top, along), (length, 0.8, 0.8))
            b.add(jaw, "tooth", (s * 0.3, y - top, along), (length, 0.8, 0.8))
            b.add(jaw, "tooth", (s * 0.4, y + 1.5 - at * 1.5 - shift * 0.6, -13.9), (length, 0.7, 0.9))


# ---------------------------------------------------------------------------------------------
# Painting. Every pixel is worked out from the place on the body that it covers, so the grain
# and the shadows run on from one cube to the next.

# For each of the colours in ScreecherColour, and each material, its darkest and its lightest colour.
VARIANTS = {
    "bone_grey": {
        "bone": ((74, 76, 82), (196, 196, 192)), "joint": ((46, 46, 52), (126, 125, 128)),
        "sinew": ((58, 46, 50), (136, 116, 116)), "gut": ((40, 24, 26), (112, 74, 70)),
        "dark": ((8, 5, 7), (40, 18, 21)), "mouth": ((52, 4, 8), (150, 22, 26)),
        "tooth": ((150, 138, 112), (236, 228, 204)), "claw": ((20, 19, 23), (98, 94, 96)),
        "stain": (58, 20, 18),
    },
    "grave_pale": {
        "bone": ((92, 76, 56), (214, 202, 170)), "joint": ((58, 42, 32), (140, 112, 86)),
        "sinew": ((74, 40, 34), (156, 100, 84)), "gut": ((54, 30, 24), (132, 84, 68)),
        "dark": ((12, 6, 5), (48, 22, 18)), "mouth": ((60, 4, 6), (164, 26, 24)),
        "tooth": ((140, 120, 78), (226, 210, 166)), "claw": ((30, 22, 16), (106, 86, 68)),
        "stain": (70, 26, 16),
    },
    "ash_black": {
        "bone": ((26, 27, 32), (112, 114, 122)), "joint": ((10, 10, 13), (50, 50, 56)),
        "sinew": ((34, 22, 26), (88, 64, 68)), "gut": ((28, 10, 14), (82, 34, 38)),
        "dark": ((3, 2, 3), (22, 9, 11)), "mouth": ((70, 4, 8), (186, 24, 26)),
        "tooth": ((158, 150, 130), (240, 236, 220)), "claw": ((120, 112, 98), (206, 198, 178)),
        "stain": (44, 10, 12),
    },
}


class ScreecherPainter(Painter):
    def __init__(self, geometry, builder, faces):
        # Shadows are taken with the jaws open, or the whole mouth would be black.
        super().__init__(geometry, builder, faces,
                         {f"jaw_{side}": {"rotation": (0, -s * 32, 0)} for side, s in SIDES.items()})

    def paint(self, colors):
        spot, up = self.spot, self.normal[:, 1]
        fibres = noise(spot, (1.1, 6, 1.1), 11)
        blotches = noise(spot, (4, 5, 4), 23)
        speck = lattice(np.stack((*self.pixel.T, self.owner), axis=1), 5)
        light = 0.52 + 0.42 * (fibres - 0.5) + 0.42 * (blotches - 0.5) + 0.16 * (speck - 0.5) + 0.12 * up
        light += np.where(self.edge, 0.12, 0)
        hard = np.isin(self.material, ("bone", "tooth"))
        cracks = np.abs(noise(spot, (2.6, 4.5, 2.6), 37) - 0.5) < 0.022
        light -= np.where(hard & cracks, 0.34, 0)
        # Folds across the flesh of the mouth, and claws that are paler towards their tips.
        light += np.where(self.material == "mouth", 0.2 * np.sin(spot[:, 1] * 2.6 + 2 * blotches), 0)
        light = np.clip(light, 0, 1)[:, None]

        dark = np.array([colors[material][0] for material in self.material], float)
        bright = np.array([colors[material][1] for material in self.material], float)
        color = dark + (bright - dark) * light
        shadow = 0.4 + 0.6 * smoothstep(0.1, 0.85, self.openness)
        color *= (shadow * self.darkening)[:, None]

        # Old blood round the mouth and on the claws.
        bloody = np.where(np.isin(self.material, ("tooth", "claw")), 0.42, 0)
        mouth = np.array([0, HIP_HEIGHT + WAIST + LOIN + CHEST + SHOULDER + NECK + NECK_UPPER, HIP_BACK - 13])
        near_mouth = 1 - smoothstep(1.5, 5, np.linalg.norm((spot - mouth) * (1, 0.6, 0.45), axis=1))
        bloody = np.maximum(bloody, np.where(self.material == "bone", 0.6 * near_mouth, 0))
        bloody *= smoothstep(0.46, 0.66, noise(spot, (1.3, 2.6, 1.3), 53))
        color += (np.array(colors["stain"]) - color) * bloody[:, None]

        return self.image(color)


# ---------------------------------------------------------------------------------------------
# Animation. Each one is a function of time that gives tilts like those above and where the feet
# and claws are, sampled once a tick. Where a foot is given, the leg is worked out from it, so
# that feet stay on the ground.

REST_BALL = HIP_BACK + sum(hanging(length, TILTS[bone])[0] for length, bone in
                           ((THIGH, "leg_l_upper"), (SHIN, "leg_l_lower"), (INSTEP, "foot_l")))


def bend(start, end, first, second, backwards):
    """The tilts of two bones that hang from `start` and reach `end`, with the joint between them in front or behind."""
    across = end - start
    distance = min(np.hypot(*across), (first + second) * 0.995)
    aim = math.atan2(across[0], -across[1])
    inside = math.acos(np.clip((first ** 2 + distance ** 2 - second ** 2) / (2 * first * distance), -1, 1))
    upper = math.degrees(aim + (inside if backwards else -inside))
    rest = start + hanging(distance, math.degrees(aim)) - start - hanging(first, upper)
    return upper, math.degrees(math.atan2(rest[0], -rest[1]))


# How each bone that `limb` places was turned in the moment before, in this animation.
BEFORE = {}


def unit(vector):
    return np.array(vector, float) / np.linalg.norm(vector)


def facing(along, front):
    """The turn that points a bone that hangs down along one way, with its front as near as can be to another."""
    down = unit(along)
    ahead = unit(np.array(front, float) - np.dot(front, down) * down)
    return np.stack((np.cross(ahead, -down), -down, -ahead), axis=1)


def file_turn(matrix):
    """The turn of a matrix as the files give it: around X, then Y, then Z, in degrees."""
    x, z = math.atan2(matrix[2, 1], matrix[2, 2]), math.atan2(matrix[1, 0], matrix[0, 0])
    return np.degrees((-x, math.asin(np.clip(matrix[2, 0], -1, 1)), z))


def begins(time):
    if time == 0:
        BEFORE.clear()


class Pose:
    """One moment of an animation. Turns tilts into the turns from the rest position that the file holds.

    Limbs that leave the plane in which tilts turn are placed with `limb` instead, once the rest of the body is.
    Places for that are as in the game: +X is the screecher's right.
    """

    def __init__(self, tilts=None, drop=0.0, shift=0.0):
        self.tilts = dict(TILTS)
        self.turns = {}
        self.scales = {}
        self.moves = {}
        self.aimed = {}
        self.hips = np.array((HIP_BACK + shift, HIP_HEIGHT - drop))
        self.tilt(tilts or {})

    def tilt(self, tilts):
        self.tilts.update(tilts)
        self.tilts["ribs"] = self.tilts["chest"]
        for side in SIDES:
            self.tilts[f"jaw_{side}"] = self.tilts["head"]

    def turn(self, bone, yaw=0.0, roll=0.0):
        """Turns a bone to its left and rolls it to its left, on top of its rest position."""
        before = self.turns.get(bone, (0, 0))
        self.turns[bone] = (before[0] - yaw, before[1] - roll)

    def jaws(self, opening):
        """Opens the jaws, each by so many degrees."""
        for side, s in SIDES.items():
            self.turn(f"jaw_{side}", yaw=s * (opening - JAW_GAP))

    def spread(self, side, arm, forearm=0.0):
        """Holds an arm further out to the side than at rest."""
        self.turn(f"arm_{side}_upper", roll=SIDES[side] * arm)
        self.turn(f"arm_{side}_lower", roll=SIDES[side] * forearm)

    def standing(self, start, *bones):
        """Follows bones that stand up, each given with its length."""
        for bone, length in bones:
            start = start - hanging(length, self.tilts[bone])
        return start

    def foot(self, side, z, height=0.0, instep=-15.0, toes=0.0):
        """Puts the ball of a foot somewhere."""
        hip = self.hips + hanging(HIP_DROP, self.tilts["hips"])
        ball = np.array((z, height + SOLE))
        upper, lower = bend(hip, ball - hanging(INSTEP, instep), THIGH, SHIN, backwards=False)
        self.tilts.update({f"leg_{side}_upper": upper, f"leg_{side}_lower": lower,
                           f"foot_{side}": instep, f"toes_{side}": toes})

    def claws(self, side, z, height=0.0, hand=-20.0, fingers=-55.0):
        """Puts a hand down somewhere, with its lowest claw at a height."""
        shoulder = self.standing(self.hips, ("hips", WAIST), ("torso", LOIN), ("chest", CHEST))
        wanted = np.array((z, height))
        target = wanted.copy()
        # An arm that is held out to the side reaches less far down, so aim again by what was missed.
        for _ in range(8):
            wrist = target - hanging(FINGERS, fingers) - hanging(PALM, hand)
            upper, lower = bend(shoulder, wrist, ARM, FOREARM, backwards=True)
            self.tilts.update({f"arm_{side}_upper": upper, f"arm_{side}_lower": lower,
                               f"hand_{side}": hand, f"fingers_{side}": fingers})
            target += wanted - self.tip(side)

    def tip(self, side):
        """Where the claws of a hand really end up: how far back their middle is, and how high the lowest is."""
        matrix = SKELETON.bone_matrices(self.channels(tuple(TILTS)))[f"fingers_{side}"]
        x, y, z = ScreecherBuilder.placed(-SIDES[side] * ARM_X, WAIST + LOIN + CHEST - ARM - FOREARM - PALM - FINGERS, 0)
        lowest = min((matrix @ cube.matrix @ (*(cube.low + cube.size * corner), 1))[1]
                     for cube in SKELETON.cubes if cube.bone == f"fingers_{side}" for corner in np.ndindex(2, 2, 2))
        return np.array(((matrix @ (x, y, z, 1))[2], lowest))

    def hold(self, side, tip, palm, fingers, across, hinge, root=(0, 0, 0)):
        """Puts the claws of a hand somewhere: which way its palm and its fingers point, and which way they lie side by side."""
        knuckles = np.array(tip, float) - unit(fingers) * FINGERS
        self.limb(side, ("arm_{}_upper", "arm_{}_lower", "hand_{}", "fingers_{}"), (ARM, FOREARM, PALM),
                  (knuckles, palm), hinge, (across, fingers, across), -1, root)

    def tread(self, side, ball, instep, toes, sole, hinge, root=(0, 0, 0)):
        """Puts the ball of a foot somewhere: which way its instep comes to it, its toes point and its sole faces."""
        self.limb(side, ("leg_{}_upper", "leg_{}_lower", "foot_{}", "toes_{}"), (THIGH, SHIN, INSTEP),
                  (ball, instep), hinge, (np.cross((1, 0, 0), instep), sole, toes), 1, root)

    def limb(self, side, bones, lengths, ends, hinge, fronts, bends, root):
        """Places a limb of four bones: two long ones that bend around `hinge`, and the two of its hand or foot.

        `ends` is where the last joint is and which way the third bone points to it. `fronts` are the ways that the last
        two bones point and face, as (third's front, fourth's way, fourth's front). The joint of the first two
        is on the side to which the limb turns around the hinge, and their front too if `bends` is 1. `root` moves the limb
        at its root, outwards, up and back.
        """
        names = [bone.format(side) for bone in bones]
        if any(root):
            # Of the body's own position, and with X as the files have it. What moves a bone is turned with its parent.
            turned = SKELETON.bone_matrices(self.channels(tuple(TILTS)))[PARENTS[names[0]]][:3, :3]
            x, y, z = turned.T @ (-SIDES[side] * root[0], root[1], root[2])
            self.moves[names[0]] = (-x, y, z)
        placed = SKELETON.bone_matrices(self.channels(tuple(TILTS)))
        first = SKELETON.bones[names[0]]["pivot"]
        start = (placed[names[0]] @ (-first[0], first[1], first[2], 1))[:3]
        last, third = np.array(ends[0], float), unit(ends[1])
        across = last - third * lengths[2] - start
        distance = np.clip(np.linalg.norm(across), abs(lengths[0] - lengths[1]) + 0.05, sum(lengths[:2]) - 0.05)
        aim = unit(across)
        along = (lengths[0] ** 2 + distance ** 2 - lengths[1] ** 2) / (2 * distance)
        aside = unit(np.cross(hinge, aim)) * math.sqrt(max(0, lengths[0] ** 2 - along ** 2))
        joint, wrist = start + aim * along + aside, start + aim * distance
        turns = [facing(way, np.cross(hinge, way) * bends) for way in (joint - start, wrist - joint)] + [
            facing(third, fronts[0]), facing(fronts[1], fronts[2])]
        parent = placed[PARENTS[names[0]]][:3, :3]
        for name, turn in zip(names, turns):
            self.aimed[name] = file_turn(parent.T @ turn)
            parent = turn

    def channels(self, bones):
        pose = {}
        for bone in bones:
            parent = PARENTS[bone]
            lean = self.tilts[bone] - TILTS[bone]
            if parent:
                lean -= self.tilts[parent] - TILTS[parent]
            if bone in self.aimed:
                rest = SHAPE.bones[bone].get("rotation", (0, 0, 0))
                # The same turn can be written in two ways. This is the one nearer to that of the moment before.
                before = BEFORE.get(bone, np.zeros(3))
                ways = (self.aimed[bone] - rest - before, self.aimed[bone] * (1, -1, 1) + 180 - rest - before)
                BEFORE[bone] = before + min(((way + 180) % 360 - 180 for way in ways), key=np.linalg.norm)
                pose[bone] = {"rotation": tuple(BEFORE[bone])}
            else:
                pose[bone] = {"rotation": (lean, *self.turns.get(bone, (0, 0)))}
            if bone in self.moves:
                pose[bone]["position"] = self.moves[bone]
            if bone in self.scales:
                pose[bone]["scale"] = self.scales[bone]
        if "hips" in bones:
            pose["hips"]["position"] = (0, self.hips[1] - HIP_HEIGHT, self.hips[0] - HIP_BACK)
        return pose


def step(phase, front, back, lift, grounded):
    """Where a foot or hand is in its stride, as (z, height, how far its heel has come up, from 0 to 1)."""
    phase %= 1
    if phase < grounded:
        share = phase / grounded
        return front + (back - front) * share, 0.0, share
    share = (phase - grounded) / (1 - grounded)
    forward = float(smoothstep(0, 1, share))
    return back + (front - back) * forward, lift * math.sin(math.pi * share), 1 - forward


def idle(time, length):
    """Slow breaths, with now and then a twitch of the head, as of something listening."""
    breath = wave(time / (length / 2))
    sway = wave(time / length)
    # Each twitch is over in a tick or two, and is then held.
    cock = keys(time, (1.55, 0), (1.65, 1), (2.6, 1), (2.7, 0), (4.3, 0), (4.35, -0.8), (4.5, -0.55), (4.55, -1),
                (5.3, -1), (5.5, 0))
    pose = Pose({"torso": 10 + breath * 1.2, "chest": 24 + breath * 2, "shoulders": 30 + breath * 1.2,
                 "neck": 60 + breath * 3, "neck_upper": 28 + breath * 2, "head": 6 - breath * 2 + abs(cock) * 5},
                drop=0.9 - breath * 0.35, shift=sway * 0.7)
    pose.scales["ribs"] = (1 + breath * 0.035, 1 + breath * 0.012, 1 + breath * 0.05)
    pose.turn("head", yaw=sway * 5 + cock * 16, roll=cock * 24)
    pose.turn("neck", yaw=sway * 4)
    pose.jaws(7 + breath * 3 + abs(cock) * 6)
    for side, s in SIDES.items():
        pose.foot(side, REST_BALL)
        twitch = wave(time / length * 3 + s * 0.2, 5)
        pose.tilt({f"arm_{side}_upper": 19 + breath * 1.5, f"arm_{side}_lower": -29 - breath * 2,
                   f"hand_{side}": -8 + twitch, f"fingers_{side}": -4 + twitch * 2})
        pose.spread(side, breath * 1.5)
    return pose


def walk(time, length):
    """A slow stalk with the claws dragging, heavier on one side."""
    phase = time / length
    pose = Pose({"torso": 16 + wave(phase * 2, 2), "chest": 32 + wave(phase * 2 - 0.1, 2.5), "shoulders": 38,
                 "neck": 66 + wave(phase * 2 - 0.2, 4), "neck_upper": 32 + wave(phase * 2 - 0.25, 4),
                 "head": 8 + wave(phase * 2 - 0.3, 4)},
                drop=3.2 + wave(phase * 2 + 0.1, 0.9) + wave(phase, 0.5))
    pose.turn("torso", yaw=wave(phase + 0.25, -4), roll=wave(phase, 3))
    pose.turn("shoulders", yaw=wave(phase + 0.25, 9))
    pose.turn("head", yaw=wave(phase + 0.25, -5), roll=wave(phase + 0.1, 5))
    pose.jaws(8 + wave(phase * 2, 3))
    for side, s in SIDES.items():
        own = phase + (0 if side == "l" else 0.5)
        z, height, _ = step(own, -11, 19, 6 if side == "l" else 4, 0.62)
        pose.foot(side, z, height, instep=-18 + 34 * float(smoothstep(0.4, 0.66, own % 1))
                  * (1 - float(smoothstep(0.7, 0.95, own % 1))), toes=height * 4)
        pose.spread(side, 3)
        z, height, _ = step(own + 0.5, -28, -1.4, 7, 0.55)
        pose.claws(side, z, height, hand=-10 + height * 2, fingers=-28 + height * 5)
    return pose


def run(time, length):
    """A lope: the long arms reach out and haul the body after them, and the legs are thrown forward between them."""
    phase = time / length
    reach = wave(phase + 0.12)
    pose = Pose({"torso": 36 - reach * 8, "chest": 50 - reach * 9, "shoulders": 54 - reach * 9,
                 "neck": 70 - reach * 5, "neck_upper": 34, "head": 8 + reach * 5},
                drop=8 + wave(phase + 0.45, 2.4), shift=wave(phase + 0.1, 1.5))
    pose.turn("shoulders", roll=wave(phase, 5), yaw=6)
    pose.turn("head", roll=wave(phase + 0.3, 7))
    pose.jaws(20 + wave(phase + 0.2, 8))
    for side, s in SIDES.items():
        late = 0 if side == "l" else 0.13
        z, height, heel = step(phase - 0.5 - late, -13, 22, 10, 0.38)
        pose.foot(side, z, height, instep=-15 + 45 * heel, toes=height * 5)
        pose.spread(side, 7, -5)
        z, height, _ = step(phase - late, -46, -10, 13, 0.38)
        pose.claws(side, z, height, hand=-25 + height * 3, fingers=-62 + height * 7)
    return pose


def flee(time, length):
    """A scramble on all fours, low to the ground, with the elbows out."""
    phase = time / length
    pose = Pose({"torso": 60 + wave(phase * 2, 4), "chest": 72 + wave(phase * 2 - 0.15, 4), "shoulders": 74,
                 "neck": 78 + wave(phase * 2, 6), "neck_upper": 52, "head": 14 + wave(phase * 2 + 0.2, 6)},
                drop=15 + wave(phase * 2 + 0.1, 1.2))
    pose.turn("hips", yaw=wave(phase, 7))
    pose.turn("chest", yaw=wave(phase, -12), roll=wave(phase + 0.25, 7))
    pose.turn("neck", yaw=wave(phase + 0.3, 12))
    pose.turn("head", yaw=wave(phase + 0.4, 14), roll=wave(phase * 2, 8))
    pose.jaws(15 + wave(phase * 2, 8))
    for side, s in SIDES.items():
        own = phase + (0 if side == "l" else 0.5)
        z, height, heel = step(own, -12, 20, 8, 0.42)
        pose.foot(side, z, height, instep=-10 + 45 * heel, toes=height * 6)
        pose.spread(side, 20, -24)
        z, height, _ = step(own + 0.5, -46, -16, 9, 0.42)
        pose.claws(side, z, height, hand=-30 + height * 3, fingers=-65 + height * 7)
    return pose


def stroke(phase, front, back, grounded):
    """As `step`, with how far it is lifted as a share, and off the ground at once, as such low steps need."""
    at, height, _ = step(phase, front, back, 1, grounded)
    return at, max(0, height) ** 0.5


def stoop(time, length):
    """Folded down to the height of a doorway: it creeps on all fours with its back bent and its head hung low in front."""
    begins(time)
    phase = time / length
    pose = Pose({"hips": 66, "torso": 84 + wave(phase * 2, 2), "chest": 79 + wave(phase * 2 - 0.1, 2), "shoulders": 86,
                 "neck": 52 + wave(phase * 2 - 0.2, 4), "neck_upper": 116 + wave(phase * 2 - 0.25, 4),
                 "head": 8 + wave(phase * 2 - 0.3, 3)},
                drop=HIP_HEIGHT - 18 - wave(phase * 2 + 0.1, 0.4), shift=16)
    pose.turn("chest", yaw=wave(phase, -4))
    pose.turn("head", roll=wave(phase + 0.1, 5))
    pose.jaws(8 + wave(phase * 2, 3))
    for side, s in SIDES.items():
        own, out = phase + (0 if side == "l" else 0.5), -s
        z, lift = stroke(own, 13, 32, 0.58)
        pose.tread(side, (out * 5, SOLE + 3 * lift, z), (0, -1, -0.1 + (z - 22.5) * 0.08), (0, -0.3 * lift, -1),
                   (0, -1, 0.3 * lift), (1, 0, out * 0.07))
        z, lift = stroke(own + 0.5, -18.5, 0.5, 0.58)
        pose.hold(side, (out * 4, 1 + 2.4 * lift, z - 9), (0, -1, -1), (0, -0.25 - 0.3 * lift, -1), (-out, 0, 0),
                  (-1, 0, out * 0.08), root=(-2.6, 1, 0))
    return pose


def crawl(time, length):
    """Flat on the ground. There is no room for its limbs but folded under it, so it shuffles them to and fro from the
    shoulders and the hips."""
    begins(time)
    phase = time / length
    pose = Pose({"hips": 88, "torso": 91 + wave(phase * 2, 0.6), "chest": 90, "shoulders": 90,
                 "neck": 92 + wave(phase * 2 - 0.2, 2), "neck_upper": 88 + wave(phase * 2 - 0.25, 2),
                 "head": 3 + wave(phase * 2 - 0.3, 2)},
                drop=HIP_HEIGHT - 8, shift=28)
    pose.turn("head", yaw=wave(phase, 4), roll=wave(phase + 0.1, 6))
    pose.jaws(7 + wave(phase * 2, 3))
    for side, s in SIDES.items():
        own, out = phase + (0 if side == "l" else 0.5), -s
        z, lift = stroke(own, -6, 6, 0.58)
        pose.tread(side, (out * 5.4, SOLE + 1.5 * lift, z + 45.8), (0, -3, 10.5), (0, 0, -1), (0, -1, 0),
                   (1, 0, out * 0.1), root=(0, 1, z))
        z, lift = stroke(own + 0.5, -6, 6, 0.58)
        pose.hold(side, (out * 4, 1 + 1.5 * lift, z - 8), (0, -0.1, -1), (0, -0.2, -1), (-out, 0, 0),
                  (-1, 0, out * 0.05), root=(-2.6, 3, z))
    return pose


# How far in front of the middle of its body the wall is that it climbs.
WALL = 10.4


def climb(time, length):
    """Up a wall like a spider, hung out from it on its long arms, with its elbows and knees to the sides."""
    begins(time)
    phase = time / length
    pose = Pose({"hips": -6, "torso": -12, "chest": -14, "shoulders": -4, "neck": 22 + wave(phase * 2 - 0.2, 3),
                 "neck_upper": 2 + wave(phase * 2 - 0.25, 3), "head": -8 + wave(phase * 2 - 0.3, 3)},
                drop=HIP_HEIGHT - 28 - wave(phase * 2, 1), shift=-7)
    pose.turn("hips", roll=wave(phase, 5))
    pose.turn("torso", yaw=wave(phase + 0.25, 5), roll=wave(phase, -7))
    pose.turn("chest", roll=wave(phase, 5))
    pose.turn("head", roll=wave(phase + 0.1, 5))
    pose.jaws(8 + wave(phase * 2, 3))
    for side, s in SIDES.items():
        own, out = phase + (0 if side == "l" else 0.5), -s
        y, lift = stroke(own, 22, 2, 0.58)
        pose.tread(side, (out * 11, y, SOLE - WALL + 5 * lift), (out * 0.2, -1, -0.5), (out * 0.3, 1, 0), (0, 0, -1),
                   (0, 0, out))
        y, lift = stroke(own + 0.5, 77, 57, 0.58)
        pose.hold(side, (out * 13, y, 0.6 - WALL + 5 * lift), (0, 0.5, -1), (out * 0.12, 1, -0.2), (out, 0, 0),
                  (0, -out, -out))
    return pose


def attack(time, length):
    """One arm comes over the head and down. It lands early, as the game does the harm when this starts."""
    def swing(rest, raised, struck, through):
        return keys(time, (0, rest), (0.14, raised), (0.25, struck), (0.38, through), (length, rest))

    pose = Pose({"torso": swing(10, -4, 30, 34), "chest": swing(24, 6, 50, 54), "shoulders": swing(30, 8, 58, 62),
                 "neck": swing(60, 30, 78, 76), "neck_upper": swing(28, 6, 44, 40), "head": swing(6, -14, 12, 16),
                 "arm_r_upper": swing(18, -158, -72, -34), "arm_r_lower": swing(-26, -214, -62, -30),
                 "hand_r": swing(-8, -236, -40, 30), "fingers_r": swing(-4, -208, -20, 48),
                 "arm_l_upper": swing(18, 34, 42, 40), "arm_l_lower": swing(-26, -44, -20, -24),
                 "hand_l": swing(-8, -50, -10, -14), "fingers_l": swing(-4, -20, 0, -6)})
    pose.turn("shoulders", yaw=swing(0, -26, 24, 30))
    pose.turn("neck", yaw=swing(0, 18, -16, -20))
    pose.spread("r", swing(0, -14, 2, -8))
    pose.spread("l", swing(0, 16, 20, 14))
    pose.jaws(swing(JAW_GAP, 24, 38, 30))
    return pose


def screech(time, length):
    """It folds up, then throws its head back and its jaws wide apart, shaking, for as long as the sound lasts."""
    def held(rest, folded, thrown):
        return keys(time, (0, rest), (0.2, folded), (0.4, thrown), (1.75, thrown), (length, rest))

    shaking = held(0, 0, 1)
    shake = shaking * wave(time * 8.3)
    pose = Pose({"torso": held(10, 24, -6), "chest": held(24, 40, 2), "shoulders": held(30, 48, -4) + shake,
                 "neck": held(60, 78, 2), "neck_upper": held(28, 54, -24) + shake * 2,
                 "head": held(6, 34, -42) + shake * 3})
    pose.turn("head", yaw=shaking * wave(time * 1.9, 9), roll=shaking * wave(time * 7.1, 4))
    pose.turn("chest", yaw=shaking * wave(time * 1.3, 4))
    pose.jaws(held(JAW_GAP, 0, 62) + shaking * wave(time * 9.3, 4))
    pose.scales["ribs"] = (held(1, 0.96, 1.09), 1, held(1, 0.95, 1.08))
    for side, s in SIDES.items():
        quiver = shaking * wave(time * 7.7 + s * 0.2, 3)
        pose.tilt({f"arm_{side}_upper": held(18, 8, 38) + quiver, f"arm_{side}_lower": held(-26, -58, -18) - quiver,
                   f"hand_{side}": held(-8, -60, -50), f"fingers_{side}": held(-4, -40, -84) + quiver * 2})
        pose.spread(side, held(0, -3, 34), held(0, 0, -10))
    return pose


# Those that the action controller plays leave the hips and legs to the movement controller.
UPPER_BODY = tuple(bone for bone in TILTS
                   if bone not in ("root", "hips") and not bone.startswith(("leg", "foot", "toes")))
WHOLE_BODY = tuple(bone for bone in TILTS if bone != "root")
# Each way of moving is made for one speed, at which feet on the ground or the wall stay put. The game has to know them,
# so they are in ScreecherGait.java, and ScreecherAssetsTest.java compares the two.
# Each animation with its length in seconds, whether it loops, and the bones that it moves.
CYCLES = {
    "idle": (idle, 6.0, True, WHOLE_BODY), "walk": (walk, 1.2, True, WHOLE_BODY), "run": (run, 0.6, True, WHOLE_BODY),
    "flee": (flee, 0.5, True, WHOLE_BODY), "attack": (attack, 0.8, False, UPPER_BODY),
    "screech": (screech, 2.2, False, UPPER_BODY), "stoop": (stoop, 0.8, True, WHOLE_BODY),
    "crawl": (crawl, 0.5, True, WHOLE_BODY), "climb": (climb, 0.8, True, WHOLE_BODY),
}


# ---------------------------------------------------------------------------------------------

SHAPE = build()
GEOMETRY_DATA = SHAPE.geometry()
FACES = lay_out(GEOMETRY_DATA, DENSITY)
SKELETON = Model(GEOMETRY_DATA)


def main():
    write_json(GEOMETRY, GEOMETRY_DATA)
    write_json(ANIMATIONS, animate(CYCLES))
    painter = ScreecherPainter(GEOMETRY_DATA, SHAPE, FACES)
    TEXTURES.mkdir(parents=True, exist_ok=True)
    for name, colors in VARIANTS.items():
        painter.paint(colors).save(TEXTURES / f"screecher_{name}.png", optimize=True)


if __name__ == "__main__":
    main()
