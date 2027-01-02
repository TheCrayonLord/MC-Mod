#!/usr/bin/env python3
"""Writes the kraken's models, textures and animations: a tentacle and its shadow. Needs numpy and Pillow.

Run from anywhere. It overwrites the files that the game loads, in src/main/resources/assets/eldritchhorror.
Draw them afterwards with tools/render_creature.py kraken.

Lengths are in model units, 16 to a block. +X is a creature's left and -Z its front, which is where the boat is.

The tentacle stands on the surface of the water, at a height of 0, and goes on below it. It is one chain of
segments, each bent from the one before it. How it is bent is given here as the lean of each segment from upright:
0 points up, 90 at the boat and 180 down. `grip` is made for a boat at the default ring radius. For any other the
game bends it on, as TentacleReach does, which is the same sum as `reach` here. KrakenAssetsTest says how far each
animation may pass the hitbox.

The shadow is two models with the same bones, so that one animation moves both: a flat shade that is laid on the
water for those above it, and a solid body for those who are under water.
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

TENTACLE_TEXTURE = 640
# Texture pixels to a model unit.
DENSITY = 1.6

# The three lowest stay under water. They go down to where the body swims, so that whoever is under water does not see
# them end.
LENGTHS = (56, 30, 26, 12.5, 12.5, 12, 11.5, 11, 10.5, 10, 9.5, 9, 8.5, 8, 7.5, 6.5, 6, 5, 4.5, 4)
BOTTOM = -120
# From here up it tapers.
FULL_WIDTH_UP_TO = -96
SEGMENTS = [f"segment_{number}" for number in range(1, len(LENGTHS) + 1)]
SKINS = [f"skin_{number}" for number in range(1, len(LENGTHS) + 1)]
JOINTS = BOTTOM + np.concatenate(([0], np.cumsum(LENGTHS)))
TOP = JOINTS[-1]
# The lowest segment that bends, and the one whose far end lies on the boat.
FIRST_BENT = 3
HOLDING = 17


def width_at(height):
    """How wide it is there. It tapers slowly at first and fast at the tip."""
    share = max(0, (height - FULL_WIDTH_UP_TO) / (TOP - FULL_WIDTH_UP_TO))
    return 3 + 25 * (1 - share) ** 0.85 - 2.5 * share * (1 - share)


def build_tentacle():
    b = Builder("kraken_tentacle", TENTACLE_TEXTURE, (8, 12, 2))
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
    if low < 32:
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

# The lean of those under water. They always come out from the middle, where the body is, so that none of them is seen
# to end in the open water. That brings their foot nearer to the boat by this much, and the whole lower.
ROOTS = (-38, -31, -14)
FOOT_NEARER = -sum(length * math.sin(math.radians(lean)) for length, lean in zip(LENGTHS, ROOTS))
LOWERED = sum(length * (1 - math.cos(math.radians(lean))) for length, lean in zip(LENGTHS, ROOTS))


def joints(leans, lift=0.0):
    """Where each joint is, as how far towards the boat and how high."""
    leans = np.radians(leans)
    steps = np.array(LENGTHS)[:, None] * np.stack((np.sin(leans), np.cos(leans)), axis=1)
    return np.concatenate(([(0, 0)], np.cumsum(steps, axis=0))) + (FOOT_NEARER, BOTTOM + LOWERED + lift)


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
    return rooted([np.interp(at, *zip(*points)) for at in ALONG])


def rooted(leans):
    return np.concatenate((ROOTS, leans[FIRST_BENT:]))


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
# How high the middle of the body is, which hides what is below that.
BODY_AT = -8.5 * BLOCK


class TentaclePose:
    def __init__(self, leans, lift=0.0, sideways=None, hidden=False):
        self.leans = rooted(leans)
        self.lift = lift
        # Whether its roots are not there while they are down in the body. They would be seen to come out below that.
        self.hidden = hidden
        # How far each segment is bent to its left from the one before it.
        self.sideways = np.zeros(len(LENGTHS)) if sideways is None else sideways

    def channels(self, bones):
        bends = np.diff(self.leans, prepend=0)
        pose = {name: {"rotation": (bends[at], 0, self.sideways[at])} for at, name in enumerate(SEGMENTS)}
        pose["arm"] = {"position": (0, LOWERED + self.lift, -FOOT_NEARER)}
        tops = joints(self.leans, self.lift)[1:, 1]
        for at, skin in enumerate(ROOT_SKINS):
            pose[skin] = {"scale": (0.0, 0.0, 0.0) if self.hidden and tops[at] < BODY_AT else (1.0, 1.0, 1.0)}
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
    return TentaclePose(SPEAR + (settled.leans - SPEAR) * curl, lift, settled.sideways * curl + shiver, hidden=True)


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


ROOT_SKINS = SKINS[:FIRST_BENT]
TENTACLE_BONES = ("arm", *SEGMENTS)
TENTACLE_CYCLES = {"rise": (rise, 2.0, False, (*TENTACLE_BONES, *ROOT_SKINS)), "sway": (sway, 4.0, True, TENTACLE_BONES),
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
# The shadow. It swims with the point of its body first and its arms behind, and is cut across into thin slices
# that slide from side to side. Nothing of it overlaps, as what overlaps would be darker.

SLICE = 0.5 * BLOCK
FRONT, BACK = -11 * BLOCK, 16 * BLOCK
SLICES = [f"slice_{number}" for number in range(1, round((BACK - FRONT) / SLICE) + 1)]
SHADE_HALF = 8 * BLOCK
SHADOW_TEXTURE = 256
# Model units to a pixel of the shade.
COARSE = 2
# How much of the light the shade takes away in the middle, and how far its edge is smeared, in model units.
DARKEST = 0.72
SMEAR = 0.45 * BLOCK
DEEP_BLACK = (2, 4, 8)


def half_width(z):
    """Half the width of its body, in blocks. Behind the head it is that of the arms where they begin."""
    return np.interp(z / BLOCK, (-11, -10.7, -10, -9, -7, -4.5, -1, 1.5, 3, 4.5, 6, 7), (0, 1.1, 1.9, 2.5, 3.2, 3.9, 4.4, 3.9, 2.9, 3.1, 2.3, 0))


def fin(z):
    """How far the broad fins at its front stand out from its body in the shade, in blocks. The solid body has none: seen
    from the side they are as thin as a blade."""
    return np.interp(z / BLOCK, (-10.5, -8.6, -6.5, -4.5), (0, 2, 1.7, 0))


def arms(z):
    """The middle and the half width of each arm in the shade, in blocks."""
    along = z / BLOCK - 5.5
    if along <= 0:
        return []
    return [(0.42 * at + 0.1 * at * along + 0.25 * math.sin(0.7 * along + at), max(0.12, 0.5 - 0.055 * along))
            for at in (-5, -3, -1, 1, 3, 5) if along < 7.5 - 0.5 * abs(at - 1.3)]


def body_half_width(z):
    """The same for the solid body. It narrows evenly into its arms, as a neck there would make those look like a tail."""
    return np.interp(z / BLOCK, (-11, -10.7, -10, -9, -7, -4.5, -1, 1.5, 3.5, 5.5, 7, 8),
                     (0, 1.1, 1.9, 2.5, 3.2, 3.9, 4.4, 4.1, 3.4, 2.5, 1.5, 0))


def body_arms(z):
    """The place across and up, and the half width and height, of each arm of the solid body in a slice, in blocks.

    They come out all round its mouth and spread to all sides, each with a wave of its own, as the whole mass of them
    is seen from the side and from below. The longest are in the middle, or they would look like a forked tail. The
    shade has fewer, as they would run together in it.
    """
    along = z / BLOCK - 4.5
    found = []
    for at in range(14):
        inner = at >= 9
        angle = math.radians(72 * at + 20 if inner else 40 * at + 11 * math.sin(5 * at))
        if 0 < along < (11.4 - 0.6 * (at - 9) if inner else 10.2 - 3 * abs(math.sin(2.3 * at))):
            ends = []
            for spot in (along - 0.25, along + 0.25):
                out, curl = (0.45 + 0.12 * spot, 0.11 * spot) if inner else (1.35 + 0.25 * spot, 0.13 * spot)
                ends.append((1.35 * out * math.cos(angle) + curl * math.sin(0.8 * spot + 2.1 * at),
                             out * math.sin(angle) + curl * math.sin(0.7 * spot + 1.3 * at + 1)))
            (x, y), (next_x, next_y) = ends
            # Wide enough to touch the next piece, however far aside that is.
            thick = max(0.15, 0.5 - 0.035 * along)
            found.append(((x + next_x) / 2, (y + next_y) / 2, thick + abs(next_x - x) / 2, thick + abs(next_y - y) / 2))
    return found


def shade():
    """How dark each spot of the shade is, by rows from the front and columns from its right."""
    across = (np.arange(2 * SHADE_HALF // COARSE) + 0.5) * COARSE - SHADE_HALF
    lengthwise = FRONT + (np.arange((BACK - FRONT) // COARSE) + 0.5) * COARSE
    rows = []
    for z in lengthwise:
        row = np.abs(across) < (half_width(z) + fin(z)) * BLOCK
        for middle, half in arms(z):
            row |= np.abs(across - middle * BLOCK) < half * BLOCK
        rows.append(row)
    dark = np.array(rows, float)
    spread = np.exp(-0.5 * ((np.arange(-16, 17) * COARSE) / SMEAR) ** 2)
    for axis in (0, 1):
        dark = np.apply_along_axis(lambda line: np.convolve(line, spread / spread.sum(), "same"), axis, dark)
    # So that it ends in nothing at the edges of what is drawn.
    return DARKEST * smoothstep(0.02, 0.9, dark)


def shadow_model(name, cubes):
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.eldritchhorror.{name}", "texture_width": SHADOW_TEXTURE,
                        "texture_height": SHADOW_TEXTURE, "visible_bounds_width": 26, "visible_bounds_height": 8,
                        "visible_bounds_offset": [0, 0, 0]},
        "bones": [{"name": "root", "pivot": [0, 0, 0]}]
        + [{"name": bone, "parent": "root", "pivot": [0, 0, FRONT + (at + 0.5) * SLICE], "cubes": cubes(at)}
           for at, bone in enumerate(SLICES)]}]}


def shade_cube(at):
    """A flat piece that only has an upper side."""
    rows = SLICE / COARSE
    # The game puts the top of the texture at the back.
    return [{"origin": [-SHADE_HALF, 0, FRONT + at * SLICE], "size": [2 * SHADE_HALF, 0, SLICE],
             "uv": {"up": {"uv": [0, (at + 1) * rows], "uv_size": [2 * SHADE_HALF / COARSE, -rows]}}}]


def body_cubes(at):
    low = FRONT + at * SLICE
    middle = low + SLICE / 2
    # Everything that is on it is the same plain dark, from a corner of the texture that the shade does not reach.
    uv = {face: {"uv": [SHADOW_TEXTURE - 16, 0], "uv_size": [16, 16]} for face in ("north", "south", "east", "west", "up", "down")}
    half = float(body_half_width(middle)) * BLOCK
    boxes = [(0, 0, across * half, tall * half) for across, tall in ((1, 0.34), (0.82, 0.56), (0.5, 0.72))] if half > 0 else []
    boxes += [tuple(BLOCK * length for length in arm) for arm in body_arms(middle)]
    return [{"origin": [round(float(x - across), 3), round(float(y - tall), 3), low],
             "size": [round(float(2 * across), 3), round(float(2 * tall), 3), SLICE], "uv": uv} for x, y, across, tall in boxes]


class SwimPose:
    def __init__(self, sideways):
        self.sideways = sideways

    def channels(self, bones):
        return {bone: {"position": (self.sideways[bone], 0, 0)} for bone in bones}


def swim(time, length):
    """A slow wave runs back along it, and grows towards the ends of its arms."""
    return SwimPose({bone: wave(time / length - 0.75 * at / len(SLICES), BLOCK * (0.15 + 1.25 * (at / len(SLICES)) ** 2))
                     for at, bone in enumerate(SLICES)})


def write_shadow():
    write_json(MODELS / "kraken_shadow.geo.json", shadow_model("kraken_shadow", shade_cube))
    write_json(MODELS / "kraken_shadow_body.geo.json", shadow_model("kraken_shadow_body", body_cubes))
    write_json(ANIMATIONS / "kraken_shadow.animation.json", animate({"swim": (swim, 5.0, True, SLICES)}))
    dark = shade()
    image = np.zeros((SHADOW_TEXTURE, SHADOW_TEXTURE, 4), np.uint8)
    image[..., :3] = DEEP_BLACK
    image[:dark.shape[0], :dark.shape[1], 3] = np.round(255 * dark)
    image[:16, -16:, 3] = 255
    Image.fromarray(image).save(TEXTURES / "kraken_shadow.png", optimize=True)


def main():
    TEXTURES.mkdir(parents=True, exist_ok=True)
    write_tentacle()
    write_shadow()


if __name__ == "__main__":
    main()
