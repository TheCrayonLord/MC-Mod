#!/usr/bin/env python3
"""Writes the kraken's models, textures and animations: a tentacle, its body and its shade. Needs numpy and Pillow.

Run from anywhere. It overwrites the files that the game loads, in src/main/resources/assets/eldritchhorror.
Draw them afterwards with tools/render_creature.py kraken.

Lengths are in model units, 16 to a block. +X is a creature's left and -Z its front, which is where the boat is.

The tentacle stands on the surface of the water, at a height of 0, and goes on below it. It is one chain of
segments, each bent from the one before it. How it is bent is given here as the lean of each segment from upright:
0 points up, 90 at the boat and 180 down. `grip` is made for a boat at the default ring radius. For any other the
game bends it on, as TentacleReach does, which is the same sum as `reach` here. KrakenAssetsTest says how far each
animation may pass the hitbox. Its root hangs straight down here. The game lays that to the crown of the body, wherever
that is, and all of a tentacle that holds a swimmer: see TentacleShape.

The body has its beak at 0, which opens upwards, in the middle of a crown of arms. Its head is below that and its mantle
goes off to the front. The game turns the head, and so the crown, back or down. KrakenBody has the room that it takes.

The shade is the same body, seen from above as flat slices that are laid on the water, for those who are above that. It
has one texture for when it swims, and one for when it has come below its prey and spreads its arms.
"""

import math
from pathlib import Path

import numpy as np
from PIL import Image

from creature_assets import Builder, Painter, animate, keys, lattice, lay_out, noise, smoothstep, wave, write_json

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/eldritchhorror"
MODELS = ASSETS / "geckolib/models/entity"
ANIMATIONS = ASSETS / "geckolib/animations/entity"
TEXTURES = ASSETS / "textures/entity"

BLOCK = 16

# ---------------------------------------------------------------------------------------------
# The tentacle's shape.

TENTACLE_TEXTURE = 768
# Texture pixels to a model unit.
DENSITY = 1.6

# The first eight are its root, which stays under water.
LENGTHS = (22, 22, 22, 22, 22, 22, 22, 22, 12.5, 12.5, 12, 11.5, 11, 10.5, 10, 9.5, 9, 8.5, 8, 7.5, 6.5, 6, 5, 4.5, 4)
BOTTOM = -184
# From here up it tapers.
FULL_WIDTH_UP_TO = -96
SEGMENTS = [f"segment_{number}" for number in range(1, len(LENGTHS) + 1)]
SKINS = [f"skin_{number}" for number in range(1, len(LENGTHS) + 1)]
JOINTS = BOTTOM + np.concatenate(([0], np.cumsum(LENGTHS)))
TOP = JOINTS[-1]
# The lowest segment that bends, and the one whose far end lies on the boat.
FIRST_BENT = 8
HOLDING = 22


def width_at(height):
    """How wide it is there. It tapers slowly at first and fast at the tip."""
    share = max(0, (height - FULL_WIDTH_UP_TO) / (TOP - FULL_WIDTH_UP_TO))
    return 3 + 25 * (1 - share) ** 0.85 - 2.5 * share * (1 - share)


def build_tentacle():
    b = Builder("kraken_tentacle", TENTACLE_TEXTURE, (8, 20, -2))
    b.bone("root", (0, 0, 0))
    b.bone("arm", (0, BOTTOM, 0), "root")
    parent = "arm"
    for number, name in enumerate(SEGMENTS):
        low, high = JOINTS[number], JOINTS[number + 1]
        b.bone(name, (0, low, 0), parent)
        # What is drawn of a segment is in a bone of its own. The game can draw that longer, and not what follows on it.
        b.bone(SKINS[number], (0, low, 0), name)
        segment(b, SKINS[number], number, low, high)
        parent = name
    return b


def segment(b, name, number, low, high):
    middle, length = (low + high) / 2, high - low
    wide = width_at(middle)
    # Far enough into its neighbours that no bend opens a gap between them.
    tall = length + 0.3 * wide
    for across, deep in ((1, 0.56), (0.84, 0.82), (0.56, 1)):
        b.add(name, "hide", (0, middle, 0.02 * wide), (across * wide, tall, deep * wide * 0.94))
    under = -0.45 * wide
    b.add(name, "belly", (0, middle, under), (0.7 * wide, tall - 0.06 * wide, 0.14 * wide))
    # A fold of thick skin round it at each joint, and a broken keel down its back.
    fold = width_at(low) * (1.03 + 0.07 * float(lattice(np.array([[number, 0]]), 11)[0]))
    b.add(name, "fold", (0, low + 0.07 * wide, 0.1 * wide), (fold, 0.2 * wide, 0.74 * fold))
    b.add(name, "fold", (0, low + 0.07 * wide, 0.17 * wide), (0.66 * fold, 0.2 * wide, 0.86 * fold))
    for side in (-1, 1):
        b.add(name, "fold", (side * 0.17 * wide, middle + side * 0.16 * length, 0.53 * wide),
              (0.2 * wide, 0.52 * length, 0.16 * wide), (4 * side, 0, 7 * side))
    suckers(b, name, low, high, wide, under - 0.07 * wide)
    if -60 < low < 32:
        barnacles(b, name, number, middle, length, wide)


def suckers(b, name, low, high, wide, front):
    """Two rows of round cups, which get smaller towards the tip."""
    length = high - low
    rows = max(1, round(length / (0.36 * wide)))
    size = min(0.33 * wide, 0.94 * length / rows)
    for row in range(rows):
        y = low + (row + 0.5) * length / rows
        for side in (-1, 1):
            # The rows are out of step with each other by a third of a cup.
            at = (side * 0.19 * wide, y + side * size / 6, front - 0.05 * wide)
            for across, tall in ((1, 0.62), (0.62, 1)):
                b.add(name, "sucker", at, (across * size, tall * size, 0.16 * wide))
            b.smudge(name, (at[0], at[1], at[2] - 0.08 * wide), 0.42 * size, 0.85, "sucker")


def barnacles(b, name, number, middle, length, wide):
    """Old growths on its back and sides, where it comes out of the water."""
    for at in range(5):
        spot = np.array([[number, at]])
        turn, up, size = (float(lattice(spot, seed)[0]) for seed in (5, 6, 7))
        angle = math.radians(-35 + 250 * (at + 0.7 * turn) / 5)
        out = np.array((math.cos(angle), 0, math.sin(angle)))
        size = (0.11 + 0.1 * size) * wide
        foot = out * wide * 0.46 + (0, middle + (up - 0.5) * length * 0.7, 0)
        lean = (0, -math.degrees(angle), 0)
        for reach, thick in ((0.3, 1.15), (0.75, 0.85), (1.1, 0.6)):
            b.add(name, "barnacle", tuple(foot + out * size * reach), (0.5 * size, thick * size, thick * size), lean)
        b.smudge(name, tuple(foot + out * size * 1.35), 0.42 * size, 0.8, "barnacle")


# For each material the darkest and the lightest colour.
COLORS = {"hide": ((9, 4, 7), (122, 46, 46)), "fold": ((6, 3, 6), (112, 42, 46)),
          "belly": ((70, 40, 42), (176, 130, 116)), "sucker": ((104, 66, 62), (226, 196, 176)),
          "barnacle": ((72, 72, 62), (202, 198, 178))}


class TentaclePainter(Painter):
    def paint(self):
        x, y, z = self.spot.T
        blotches = noise(self.spot, (5, 9, 5), 31)
        fine = noise(self.spot, (1.4, 2, 1.4), 47)
        speck = lattice(np.stack((*self.pixel.T, self.owner), axis=1), 7)
        is_a = {name: self.material == name for name in COLORS}
        # Water running down it: thin light streaks, on the back most of all.
        wet = smoothstep(0.62, 0.84, noise(self.spot, (1.1, 11, 1.1), 67)) * smoothstep(-0.5, 0.5, self.normal[:, 2] + 0.4)
        # Warts, each lit from above.
        warts = smoothstep(0.7, 0.8, noise(self.spot, (1.7, 1.7, 1.7), 71)) \
            - smoothstep(0.7, 0.8, noise(self.spot + (0, 0.9, 0), (1.7, 1.7, 1.7), 71))
        light = 0.25 + 0.42 * (blotches - 0.4) + 0.2 * (fine - 0.5) + 0.1 * (speck - 0.5) + 0.42 * wet
        light += np.where(is_a["hide"], 0.25 * warts, 0.06) + 0.1 * self.normal[:, 1]
        light = np.where(is_a["belly"], 0.45 + 0.6 * (blotches - 0.5) + 0.3 * (fine - 0.5), light)
        light = np.where(is_a["sucker"], 0.66 + 0.3 * (fine - 0.5) + 0.2 * (speck - 0.5), light)
        light = np.where(is_a["barnacle"], 0.5 + 0.7 * (fine - 0.5) + 0.3 * (speck - 0.5), light)
        light = np.clip(light, 0, 1)[:, None]
        dark = np.array([COLORS[name][0] for name in self.material], float)
        bright = np.array([COLORS[name][1] for name in self.material], float)
        color = dark + (bright - dark) * light
        shadow = 0.45 + 0.55 * smoothstep(0.05, 0.6, self.openness)
        return self.image(color * (shadow * self.darkening)[:, None])


# ---------------------------------------------------------------------------------------------
# The tentacle's movement.

def joints(leans, lift=0.0):
    """Where each joint is, as how far towards the boat and how high."""
    leans = np.radians(leans)
    steps = np.array(LENGTHS)[:, None] * np.stack((np.sin(leans), np.cos(leans)), axis=1)
    return np.concatenate(([(0, 0)], np.cumsum(steps, axis=0))) + (0, BOTTOM + lift)


def reach(leans, forward, height):
    """Bends it so that the far end of the holding segment is this far towards the boat and this high.

    What can bend is turned the same share of the way to level, or away from it for a boat that is nearer, and then
    the whole is lifted. Gives back the leans and the lift.
    """
    leans = np.array(leans, float)

    def levelled(share):
        turned = leans.copy()
        turned[FIRST_BENT:HOLDING] += share * (90 - leans[FIRST_BENT:HOLDING])
        turned[HOLDING:] += turned[HOLDING - 1] - leans[HOLDING - 1]
        return turned

    low, high = -1.0, 1.0
    for _ in range(30):
        middle = (low + high) / 2
        if joints(levelled(middle))[HOLDING][0] < forward:
            low = middle
        else:
            high = middle
    leans = levelled((low + high) / 2)
    return leans, height - joints(leans)[HOLDING][1]


# Where each segment is along the part that can bend: 0 at its foot and 1 at the tip.
ALONG = np.clip((JOINTS[:-1] + np.array(LENGTHS) / 2 - JOINTS[FIRST_BENT]) / (TOP - JOINTS[FIRST_BENT]), 0, 1)


def curve(*points):
    return rooted(np.array([np.interp(at, *zip(*points)) for at in ALONG]))


def rooted(leans):
    """With its root upright."""
    return np.concatenate((np.zeros(FIRST_BENT), leans[FIRST_BENT:]))


SPEAR = curve((0, 0), (0.5, 3), (0.8, 10), (1, 26))
LOOMING = curve((0, 0), (0.3, -7), (0.5, 6), (0.64, 42), (0.78, 112), (0.9, 205), (1, 300))
GRIPPING = curve((0, -4), (0.1, -2), (0.22, 8), (0.33, 32), (0.42, 72), (0.51, 122), (0.62, 160), (0.88, 152), (0.92, 142), (1, 128))

# The side of the boat that is nearest to it, as KrakenTentacleRenderer has it: how far in front of the boat's
# middle, and how high above the boat's own place. A boat floats with its place this much under the surface.
BOAT_SIDE, BOAT_RIM = 0.95 * BLOCK, 0.8 * BLOCK
BOAT_DRAUGHT = 0.35 * BLOCK
RING_RADIUS = 4 * BLOCK
# How far it is out of the water when it looms, from where its model is at rest.
LOOMS_AT = -13
# How low it has to go for nothing of it to be left above the water.
UNDER = -150


class TentaclePose:
    def __init__(self, leans, lift=0.0, sideways=None):
        self.leans = rooted(leans)
        self.lift = lift
        # How far each segment is bent to its left from the one before it.
        self.sideways = np.zeros(len(LENGTHS)) if sideways is None else sideways

    def channels(self, bones):
        bends = np.diff(self.leans, prepend=0)
        pose = {name: {"rotation": (bends[at], 0, self.sideways[at])} for at, name in enumerate(SEGMENTS)}
        pose["arm"] = {"position": (0, self.lift, 0)}
        return {bone: pose[bone] for bone in bones}


def sway(time, length):
    """It looms over the boat with its tip curled, and a slow wave goes up it."""
    phase = time / length
    wander = np.array([wave(phase - 0.55 * at) for at in ALONG])
    turning = np.array([wave(phase - 0.55 * at + 0.25) for at in ALONG])
    return TentaclePose(LOOMING + 6 * ALONG * wander + 16 * ALONG ** 4 * wave(2 * phase),
                        LOOMS_AT + 1.2 * wave(phase), 1.6 * ALONG * turning)


def rise(time, length):
    """It breaks the surface straight up like a spear, shoots too high, and sinks back into a curl."""
    settled = sway(0, 1)
    curl = keys(time, (0.3, 0), (length, 1))
    lift = keys(time, (0, UNDER), (0.95, LOOMS_AT - 12), (1.4, LOOMS_AT + 2), (length, settled.lift))
    shiver = np.array([2.2 * math.sin(9 * time - 5 * at) * at for at in ALONG]) * (1 - curl)
    return TentaclePose(SPEAR + (settled.leans - SPEAR) * curl, lift, settled.sideways * curl + shiver)


def grip(time, length):
    """It lies over the side of the boat and hauls: the arch draws tight, and lets go a little."""
    phase = time / length
    pull = wave(phase) + 0.35 * wave(2 * phase + 0.1)
    leans = GRIPPING + 5 * pull * np.sin(np.pi * ALONG) + 2 * np.array([wave(phase - at) for at in ALONG]) * ALONG
    leans, lift = reach(leans, RING_RADIUS - BOAT_SIDE, BOAT_RIM - BOAT_DRAUGHT)
    return TentaclePose(leans, lift)


def sink(time, length):
    """It lets go and slides under, tip last."""
    down = keys(time, (0, 0.35), (0.4, 1))
    return TentaclePose(LOOMING * (1 - 0.55 * down), UNDER * down)


def cut(time, length):
    """It thrashes from side to side, stiff with pain, and then falls slack and goes down."""
    pain = keys(time, (0, 1), (0.55, 1), (length, 0.15))
    lash = np.array([math.sin(17 * time - 3.2 * at) * at for at in ALONG])
    writhe = np.array([math.cos(13 * time - 4 * at) * at for at in ALONG])
    limp = keys(time, (0.5, 0), (length, 1))
    leans = (LOOMING * 0.5 + 50 * lash * ALONG) * (1 - limp) + limp * LOOMING * 0.7 + 22 * pain * writhe * ALONG
    return TentaclePose(leans, keys(time, (0, LOOMS_AT), (0.25, LOOMS_AT - 4), (0.55, LOOMS_AT - 14), (length, UNDER)), 7 * pain * lash)


TENTACLE_BONES = ("arm", *SEGMENTS[FIRST_BENT:])
TENTACLE_CYCLES = {"rise": (rise, 2.0, False, TENTACLE_BONES), "sway": (sway, 4.0, True, TENTACLE_BONES),
                   "grip": (grip, 2.4, True, TENTACLE_BONES), "sink": (sink, 0.6, False, TENTACLE_BONES),
                   "cut": (cut, 1.35, False, TENTACLE_BONES)}


def write_tentacle():
    shape = build_tentacle()
    geometry = shape.geometry()
    faces = lay_out(geometry, DENSITY)
    write_json(MODELS / "kraken_tentacle.geo.json", geometry)
    write_json(ANIMATIONS / "kraken_tentacle.animation.json", animate(TENTACLE_CYCLES))
    TentaclePainter(geometry, shape, faces).paint().save(TEXTURES / "kraken_tentacle.png", optimize=True)


# ---------------------------------------------------------------------------------------------
# The body, for whoever is under water.

BODY_TEXTURE = 1024
BODY_DENSITY = 0.9
HEAD = (0, -2 * BLOCK, 0)
# The mantle is made of parts that bend from one to the next, each of some slices.
MANTLE_LENGTH = 12 * BLOCK
MANTLE_PARTS = 4
MANTLE = [f"mantle_{number}" for number in range(1, MANTLE_PARTS + 1)]
SLICES_IN_PART = 4
ARMS = 8
ARM_LENGTHS = (23, 21, 20, 18, 15, 12, 9, 6)
# How far from the middle of the crown they grow.
ARM_RING = 1.75 * BLOCK


def arm_bone(arm, at):
    return f"arm_{arm + 1}_{at + 1}"


ARM_BONES = [arm_bone(arm, at) for arm in range(ARMS) for at in range(len(ARM_LENGTHS))]


def mantle_half(along):
    """Half its width this far from the middle of the head, in blocks. It has no waist: the head goes over into it."""
    return float(np.interp(along, (0, 1, 2.5, 4.5, 6.5, 8.5, 10, 11.2, 12), (2.5, 2.9, 3.5, 4.0, 3.9, 3.1, 2.2, 1.2, 0.35)))


def build_body():
    b = Builder("kraken_shadow_body", BODY_TEXTURE, (24, 12, -2))
    b.bone("root", (0, 0, 0))
    b.bone("body", (0, 0, 0), "root")
    mantle(b)
    b.bone("head", HEAD, "body")
    # Flat on top, where the mouth is.
    for across, deep, low, high in ((26, 26, -66, -14), (36, 36, -60, -14), (40, 30, -58, -12), (30, 40, -58, -12),
                                    (60, 28, -54, -14), (28, 60, -54, -14), (48, 48, -54, -13), (66, 34, -46, -20),
                                    (34, 66, -46, -20), (56, 56, -46, -18)):
        b.add("head", "mantle", (0, (low + high) / 2, 0), (across, high - low, deep))
    for side in (-1, 1):
        # Small, without lids, and far apart.
        b.add("head", "fold", (side * 32, -33, -9), (6, 13, 13), (0, 0, 8 * side))
        b.add("head", "eye", (side * 34.6, -33, -9), (3, 8, 8), (0, 0, 8 * side))
        b.add("head", "pupil", (side * 36, -33, -9), (1.2, 2.2, 7), (0, 0, 8 * side))
    mouth(b)
    for arm in range(ARMS):
        add_arm(b, arm)
    return b


def mantle(b):
    parent, length = "body", MANTLE_LENGTH / MANTLE_PARTS
    for part, name in enumerate(MANTLE):
        front = -part * length
        b.bone(name, (0, HEAD[1], front), parent)
        parent = name
        deep = length / SLICES_IN_PART
        for at in range(SLICES_IN_PART):
            middle = front - (at + 0.5) * deep
            half = mantle_half(-middle / BLOCK) * BLOCK
            # The outermost of it is thin, and the thickest of it narrow. Each slice goes into the next.
            for across, tall in ((1, 0.2), (0.9, 0.36), (0.72, 0.5), (0.45, 0.6)):
                b.add(name, "mantle", (0, HEAD[1], middle), (2 * across * half, 2 * tall * half, deep + 0.25 * half * across))
            # A keel along its back, and scars.
            b.add(name, "fold", (0, HEAD[1] + 0.6 * half, middle), (0.14 * half + 2, 0.12 * half, 0.8 * deep))
        if part == MANTLE_PARTS - 1:
            for side in (-1, 1):
                for reach, back in ((20, 0), (34, 6), (46, 14)):
                    b.add(name, "fold", (side * reach, HEAD[1], front + 8 - back / 2), (20, 4, 34 - back), (0, 14 * side, 0))


def mouth(b):
    """Pale flesh round a dark throat, and a hooked beak in it, whose halves turn on their own hinges."""
    b.add("head", "throat", (0, -10, 0), (22, 3, 22))
    for at in range(12):
        angle = 30 * at
        out = (math.sin(math.radians(angle)), -math.cos(math.radians(angle)))
        b.add("head", "flesh", (15.5 * out[0], -7.5, 15.5 * out[1]), (10, 9, 7), (0, -angle, 0))
        b.add("head", "flesh", (19.5 * out[0], -9, 19.5 * out[1]), (12, 7, 6), (0, -angle, 0))
    # The upper one is on the side of the mantle, and longer. The other shuts inside it.
    b.bone("beak_upper", (0, -10, -13), "head")
    b.bone("beak_lower", (0, -10, 13), "head")
    for name, side, long, wide in (("beak_upper", -1, 1.0, 19), ("beak_lower", 1, 0.8, 14.5)):
        at = -10
        for rise, out, thick, share, lean in ((11, 11.5, 9, 1, 4), (11, 10, 8.5, 0.86, 12), (10, 6.5, 7.5, 0.62, 30), (9, 1.6, 4.6, 0.34, 48)):
            tall = rise * long
            b.add(name, "beak", (0, at + tall / 2, side * out), (wide * share, tall + 3, thick), (side * lean, 0, 0))
            at += tall * 0.94
        # Its cutting edges.
        for edge in (-1, 1):
            b.add(name, "edge", (edge * wide * 0.36, -10 + 16 * long, side * 5.4), (2, 18 * long, 3), (side * 9, 0, 0))


def add_arm(b, arm):
    base = f"arm_{arm + 1}"
    b.bone(base, (0, -12, 0), "head", (0, 360 * (arm + 0.5) / ARMS, 0))
    parent, low, all_of_it = base, -16.0, sum(ARM_LENGTHS)
    for at, length in enumerate(ARM_LENGTHS):
        name = arm_bone(arm, at)
        b.bone(name, (0, low, -ARM_RING), parent)
        wide = 15.5 - 12.9 * (low + 16 + length / 2) / all_of_it
        b.add(name, "hide", (0, low + length / 2, -ARM_RING), (wide, length + 0.4 * wide, 0.72 * wide))
        b.add(name, "hide", (0, low + length / 2, -ARM_RING), (0.7 * wide, length + 0.4 * wide, wide))
        # The suckers are on the side of the mouth.
        rows = max(2, round(length / (0.5 * wide)))
        for row in range(rows):
            for side in (-1, 1):
                b.add(name, "sucker", (side * 0.2 * wide, low + (row + 0.5 + 0.15 * side) * length / rows, -ARM_RING + 0.52 * wide),
                      (0.3 * wide, 0.62 * length / rows, 0.14 * wide))
        parent, low = name, low + length


BODY_COLORS = {"mantle": ((7, 6, 10), (74, 40, 48)), "hide": ((16, 6, 10), (128, 46, 46)), "fold": ((8, 5, 9), (88, 42, 48)),
               "flesh": ((96, 32, 34), (214, 128, 116)), "throat": ((8, 2, 3), (40, 8, 10)), "beak": ((26, 20, 15), (150, 122, 88)),
               "edge": ((96, 82, 60), (206, 186, 146)), "sucker": ((104, 66, 62), (214, 180, 160)),
               "eye": ((120, 112, 70), (214, 204, 132)), "pupil": ((2, 2, 2), (10, 8, 6))}


class BodyPainter(Painter):
    def paint(self):
        blotches = noise(self.spot, (17, 13, 21), 31)
        fine = noise(self.spot, (4, 4, 4), 47)
        speck = lattice(np.stack((*self.pixel.T, self.owner), axis=1), 7)
        # Scars: long thin light lines, as of what has fought with it.
        scars = smoothstep(0.80, 0.9, noise(self.spot, (3, 9, 30), 67))
        light = 0.28 + 0.6 * (blotches - 0.45) + 0.28 * (fine - 0.5) + 0.12 * (speck - 0.5) + 0.12 * self.normal[:, 1]
        for name, base, grain in (("flesh", 0.5, 0.6), ("sucker", 0.6, 0.4), ("beak", 0.34, 0.7), ("edge", 0.6, 0.4),
                                  ("eye", 0.7, 0.3), ("throat", 0.3, 0.4)):
            light = np.where(self.material == name, base + grain * (fine - 0.5) + 0.15 * (speck - 0.5), light)
        light = np.where(self.material == "mantle", light + 0.5 * scars, light)
        light = np.clip(light, 0, 1)[:, None]
        dark = np.array([BODY_COLORS[name][0] for name in self.material], float)
        bright = np.array([BODY_COLORS[name][1] for name in self.material], float)
        shadow = 0.5 + 0.5 * smoothstep(0.05, 0.6, self.openness)
        return self.image((dark + (bright - dark) * light) * (shadow * self.darkening)[:, None])


# ---------------------------------------------------------------------------------------------
# The shade. It is cut across into thin slices that slide from side to side. Nothing of it overlaps, as what overlaps
# would be darker.

SLICE = 0.5 * BLOCK
FRONT, BACK = -15 * BLOCK, 10 * BLOCK
SLICES = [f"slice_{number}" for number in range(1, round((BACK - FRONT) / SLICE) + 1)]
SHADE_HALF = 10 * BLOCK
SHADOW_TEXTURE = 256
# Model units to a pixel of the shade.
COARSE = 2
# How much of the light the shade takes away in the middle, and how far its edge is smeared, in model units.
DARKEST = 0.72
SMEAR = 0.45 * BLOCK
DEEP_BLACK = (2, 4, 8)


def in_body(x, z):
    """Whether its head or its mantle is at a spot, in blocks."""
    along = -z - 2
    half = np.where((along > -2.2) & (along < 12), np.vectorize(mantle_half)(np.maximum(along, 0)), 0)
    head = x ** 2 + along ** 2 < 2.2 ** 2
    return (np.abs(x) < np.where(along < 0, 0, half)) | head


def in_swimming_arms(x, z):
    """They trail behind it, side by side."""
    along = np.clip(z + 0.6, 0, None)
    found = np.zeros(x.shape, bool)
    for at in (-5, -3, -1, 1, 3, 5):
        middle = 0.4 * at + 0.09 * at * along + 0.22 * np.sin(0.8 * along + at)
        found |= (z > -0.6) & (along < 8.4 - 0.5 * abs(at - 1.3)) & (np.abs(x - middle) < np.maximum(0.13, 0.52 - 0.05 * along))
    return found


def in_spread_arms(x, z):
    """They go out to all sides round its beak, each with a bend to one side."""
    off, angle = np.hypot(x, z), np.arctan2(x, -z)
    found = off < 2.1
    for arm in range(ARMS):
        middle = 2 * math.pi * (arm + 0.5) / ARMS + 0.05 * (off - 2) * (1 if arm % 2 else -1) + 0.07 * np.sin(off + arm)
        aside = np.abs((angle - middle + math.pi) % (2 * math.pi) - math.pi) * off
        found |= (off < 8 - 0.5 * (arm % 3)) & (aside < np.maximum(0.15, 0.62 - 0.06 * off))
    return found


def shade(arms):
    """How dark each spot of the shade is, by rows from the front and columns from its right."""
    across = ((np.arange(2 * SHADE_HALF // COARSE) + 0.5) * COARSE - SHADE_HALF) / BLOCK
    lengthwise = (FRONT + (np.arange((BACK - FRONT) // COARSE) + 0.5) * COARSE) / BLOCK
    x, z = np.meshgrid(across, lengthwise)
    dark = (in_body(x, z) | arms(x, z)).astype(float)
    spread = np.exp(-0.5 * ((np.arange(-16, 17) * COARSE) / SMEAR) ** 2)
    for axis in (0, 1):
        dark = np.apply_along_axis(lambda line: np.convolve(line, spread / spread.sum(), "same"), axis, dark)
    # So that it ends in nothing at the edges of what is drawn.
    return DARKEST * smoothstep(0.02, 0.9, dark)


def shade_cube(at):
    """A flat piece that only has an upper side."""
    rows = SLICE / COARSE
    # The game puts the top of the texture at the back.
    return [{"origin": [-SHADE_HALF, 0, FRONT + at * SLICE], "size": [2 * SHADE_HALF, 0, SLICE],
             "uv": {"up": {"uv": [0, (at + 1) * rows], "uv_size": [2 * SHADE_HALF / COARSE, -rows]}}}]


def shade_model():
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.eldritchhorror.kraken_shadow", "texture_width": SHADOW_TEXTURE,
                        "texture_height": SHADOW_TEXTURE, "visible_bounds_width": 26, "visible_bounds_height": 2,
                        "visible_bounds_offset": [0, 0, 0]},
        "bones": [{"name": "root", "pivot": [0, 0, 0]}]
        + [{"name": bone, "parent": "root", "pivot": [0, 0, FRONT + (at + 0.5) * SLICE], "cubes": shade_cube(at)}
           for at, bone in enumerate(SLICES)]}]}


# ---------------------------------------------------------------------------------------------
# How the body and its shade move. One animation moves both.

class BodyPose:
    def __init__(self, sideways, mantle_bends, leans, twists):
        self.pose = {bone: {"position": (shift, 0, 0)} for bone, shift in zip(SLICES, sideways)}
        self.pose |= {bone: {"rotation": (up, aside, 0)} for bone, (up, aside) in zip(MANTLE, mantle_bends)}
        for arm in range(ARMS):
            bends = np.diff(leans[arm], prepend=0)
            self.pose |= {arm_bone(arm, at): {"rotation": (bends[at], 0, twists[arm][at])} for at in range(len(ARM_LENGTHS))}

    def channels(self, bones):
        return {bone: self.pose[bone] for bone in bones}


ALONG_ARM = np.arange(len(ARM_LENGTHS)) / (len(ARM_LENGTHS) - 1)


def swim(time, length):
    """A slow wave runs back along it, and grows towards the ends of its arms, which trail close together."""
    phase = time / length
    sideways = [wave(phase - 0.75 * at / len(SLICES), BLOCK * (0.12 + 1.1 * (at / len(SLICES)) ** 2)) for at in range(len(SLICES))]
    mantle_bends = [(wave(phase - 0.1 * at + 0.3, 1.5), wave(phase - 0.1 * at, 2.5)) for at in range(MANTLE_PARTS)]
    leans = [[10 * (1 - at) - 3 + 5 * wave(phase - 0.5 * at + arm / 3) * at for at in ALONG_ARM] for arm in range(ARMS)]
    twists = [[6 * wave(phase - 0.5 * at + arm / 5) * at for at in ALONG_ARM] for arm in range(ARMS)]
    return BodyPose(sideways, mantle_bends, leans, twists)


def reaching(time, length):
    """It lies below its prey, or over it, with its arms spread wide, and they feel about with their ends."""
    phase = time / length
    sideways = [wave(phase - 0.5 * at / len(SLICES), 0.12 * BLOCK) for at in range(len(SLICES))]
    mantle_bends = [(wave(phase - 0.1 * at, 1.2), wave(phase - 0.12 * at + 0.2, 1.6)) for at in range(MANTLE_PARTS)]
    rest = np.array((38, 62, 80, 88, 84, 66, 42, 16))
    leans = [rest + [(5 + 12 * at) * wave(phase - 0.45 * at + 0.37 * arm) for at in ALONG_ARM] for arm in range(ARMS)]
    twists = [[(3 + 6 * at) * wave(phase - 0.5 * at + 0.29 * arm) + (2 if arm % 2 else -2) for at in ALONG_ARM] for arm in range(ARMS)]
    return BodyPose(sideways, mantle_bends, leans, twists)


# How its arms lie once they are slack. Farther down they would be in the sea bed where that is near.
APART = np.array((80, 94, 102, 106, 104, 100, 96, 94))


def slack(time, length):
    """It has nothing left to guard itself with: its arms have fallen apart, away from the beak, and only drift."""
    phase = time / length
    sideways = [wave(phase - 0.5 * at / len(SLICES), 0.05 * BLOCK) for at in range(len(SLICES))]
    mantle_bends = [(wave(phase - 0.1 * at, 0.8), wave(phase - 0.12 * at + 0.2, 0.8)) for at in range(MANTLE_PARTS)]
    leans = [APART + 5 * wave(0.31 * arm) + [(2 + 5 * at) * wave(phase - 0.3 * at + 0.37 * arm) for at in ALONG_ARM]
             for arm in range(ARMS)]
    twists = [[(6 if arm % 2 else -6) * (1 - at) + 3 * at * wave(phase + 0.29 * arm) for at in ALONG_ARM] for arm in range(ARMS)]
    return BodyPose(sideways, mantle_bends, leans, twists)


def die(time, length):
    """It starts up, draws its arms together and rolls over, and then they trail above it as it goes down."""
    jolt = keys(time, (0, 0), (0.25, 1), (0.8, 0.35), (1.1, 0.8), (1.9, 0))
    limp = keys(time, (0.9, 0), (2.4, 1))
    sideways = [wave(0.9 * time - 0.5 * at / len(SLICES), 0.3 * BLOCK * (1 - limp)) for at in range(len(SLICES))]
    mantle_bends = [(9 * limp - 9 * jolt, wave(0.8 * time - 0.2 * at, 7 * (1 - limp))) for at in range(MANTLE_PARTS)]
    clenched = np.array((30, 34, 20, -10, -50, -90, -130, -160))
    trailing = np.array((24, 26, 24, 20, 16, 12, 10, 8))
    rest = APART * (1 - jolt) + clenched * jolt
    rest = rest * (1 - limp) + trailing * limp
    leans = [rest + [(3 + 12 * at) * (1 - 0.7 * limp) * wave(0.9 * time - 0.5 * at + 0.37 * arm) for at in ALONG_ARM]
             for arm in range(ARMS)]
    twists = [[14 * (1 - 0.6 * limp) * at * wave(0.7 * time - 0.4 * at + 0.29 * arm) for at in ALONG_ARM] for arm in range(ARMS)]
    pose = BodyPose(sideways, mantle_bends, leans, twists)
    pose.pose["body"] = {"rotation": (keys(time, (0, 0), (0.3, -9), (1.2, 6), (length, 16)), 0,
                                      keys(time, (0.2, 0), (0.7, -10), (length, 150)))}
    return pose


def write_body_animations():
    bones = (*SLICES, *MANTLE, *ARM_BONES)
    write_json(ANIMATIONS / "kraken_shadow.animation.json",
               animate({"swim": (swim, 5.0, True, bones), "reach": (reaching, 6.0, True, bones),
                        "slack": (slack, 6.0, True, bones), "die": (die, 4.5, False, ("body", *bones))}))


def write_body():
    shape = build_body()
    geometry = shape.geometry()
    faces = lay_out(geometry, BODY_DENSITY)
    write_json(MODELS / "kraken_shadow_body.geo.json", geometry)
    write_body_animations()
    BodyPainter(geometry, shape, faces).paint().save(TEXTURES / "kraken_shadow_body.png", optimize=True)


def write_shade():
    write_json(MODELS / "kraken_shadow.geo.json", shade_model())
    for name, arms in (("kraken_shadow", in_swimming_arms), ("kraken_shadow_reach", in_spread_arms)):
        dark = shade(arms)
        image = np.zeros((SHADOW_TEXTURE, SHADOW_TEXTURE, 4), np.uint8)
        image[..., :3] = DEEP_BLACK
        image[:dark.shape[0], :dark.shape[1], 3] = np.round(255 * dark)
        Image.fromarray(image).save(TEXTURES / f"{name}.png", optimize=True)


def main():
    TEXTURES.mkdir(parents=True, exist_ok=True)
    write_tentacle()
    write_body()
    write_shade()


if __name__ == "__main__":
    main()
