#!/usr/bin/env python3
"""Writes the stranger's three models, their textures and the animations that they share. Needs
numpy and Pillow.

Run from anywhere. It overwrites the files that the game loads, in
src/main/resources/assets/eldritchhorror. Draw them afterwards with
tools/render_creature.py stranger.

Lengths are in model units, 16 to a block. +X is the stranger's left and -Z its front.
"""

import math
from pathlib import Path

import numpy as np

from creature_assets import SIDES, Builder, Painter, animate, keys, lattice, lay_out, noise, smoothstep, wave, write_json
from geckolib_model import Model, pose_at

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/eldritchhorror"

TEXTURE_SIZE = 128
# Texture pixels to a model unit.
DENSITY = 1.5

# The bones that every form has, so that one set of animations fits them all. The head bone carries
# the hat, and each arm is a single bone.
PARENTS = {"root": None, "legs": "root", "body": "root", "neck": "body", "head": "neck", "arm_l": "body", "arm_r": "body"}


class StrangerBuilder(Builder):
    def __init__(self, form):
        super().__init__(f"stranger_{form}", TEXTURE_SIZE, (3, 4, 1.5))
        self.bone("root", (0, 0, 0))

    def skeleton(self, **heights):
        """Starts the bones with a joint at each of these heights. The arms also say how far out it is."""
        for name in PARENTS:
            if name in heights:
                self.bone(name, (0, heights[name], 0), PARENTS[name])
        out, height = heights["arms"]
        for side, s in SIDES.items():
            self.bone(f"arm_{side}", (s * out, height, 0), "body")

    def limb(self, bone, material, start, end, thick, beyond=0.0):
        """Adds a cube from one point to another, `thick` wide and deep, that goes `beyond` both."""
        start, end = np.array(start, float), np.array(end, float)
        up = (start - end) / np.linalg.norm(start - end)
        lean = math.degrees(math.asin(np.clip(up[2], -1, 1)))
        roll = math.degrees(math.atan2(up[0], up[1]))
        wide, deep = thick
        self.add(bone, material, tuple((start + end) / 2),
                 (wide, np.linalg.norm(start - end) + 2 * beyond, deep), (-lean, 0, roll))


def hat_and_coat():
    """A man in a long coat with its collar up, under a hat whose brim keeps his face in the dark."""
    b = StrangerBuilder("hat_and_coat")
    b.skeleton(legs=11, body=11, neck=21.4, head=22.4, arms=(4.2, 20.6))

    b.add("legs", "lining", (0, 8.4, 0.1), (5.8, 7, 3.6))
    b.add("legs", "coat", (0, 7.8, 2.5), (7.4, 8.8, 1), (-4, 0, 0), (0, 12, 2.5))
    for s in SIDES.values():
        b.add("legs", "shoe", (s * 1.75, 0.85, -0.8), (2.3, 1.7, 4.8))
        b.add("legs", "trousers", (s * 1.75, 3.6, 0.2), (2.2, 4.6, 2.5))
        b.add("legs", "coat", (s * 3.45, 7.7, 0.1), (1, 8.8, 4.4), (0, 0, s * 3), (s * 3.45, 12, 0))
        b.add("legs", "coat", (s * 2.05, 7.6, -2.3), (3.3, 8.8, 0.9), (4, 0, s * 2), (s * 2, 12, -2.3))

    b.add("body", "coat", (0, 14.6, 0), (7, 7.2, 4.5))
    b.add("body", "coat", (0, 18.9, 0.1), (7.9, 4.2, 4.9))
    b.add("body", "coat", (0, 20.9, 0.3), (8.6, 1.5, 4.2))
    # The left side is buttoned over the right.
    b.add("body", "coat", (-0.6, 14.3, -2.4), (4, 6.8, 0.6))
    for y in (12.6, 15, 17.2):
        b.add("body", "button", (-1.7, y, -2.8), (0.8, 0.8, 0.4))
    b.add("body", "lining", (0, 19.6, -2.4), (2.2, 3.2, 0.5))
    for s in SIDES.values():
        b.add("body", "coat", (s * 1.75, 19.3, -2.65), (1.7, 4.6, 0.6), (0, 0, s * 17))
        b.add("body", "coat", (s * 2.9, 22.4, 0.2), (0.9, 3.4, 4.6), (0, 0, s * 9))
        b.add("body", "coat", (s * 2.3, 21.9, -2.3), (2, 2.7, 0.8), (0, s * -28, s * 12))
        b.add("body", "coat", (s * 2.2, 12.8, -2.45), (2.2, 1, 0.5), (0, 0, s * -8))
    b.add("body", "coat", (0, 22.7, 2.4), (5.9, 3.8, 0.9), (-6, 0, 0))

    b.add("neck", "skin", (0, 21.9, 0), (2.6, 2.6, 2.6))

    b.add("head", "skin", (0, 25.3, 0), (5.2, 5, 5.4))
    b.add("head", "skin", (0, 22.9, -0.3), (4.1, 1.6, 4.5))
    # Two boards across each other make the brim less square.
    tilt, around = (5, 0, 0), (0, 27.1, 0)
    b.add("head", "felt", (0, 27.1, 0), (14.4, 0.6, 10), tilt, around)
    b.add("head", "felt", (0, 27.1, 0), (10.4, 0.7, 14.4), tilt, around)
    b.add("head", "band", (0, 27.8, 0.1), (6.5, 1, 6.7), tilt, around)
    b.add("head", "felt", (0, 28.5, 0.1), (6.2, 1.6, 6.4), tilt, around)
    for s in SIDES.values():
        b.add("head", "felt", (s * 1.9, 29.2, 0.1), (2.1, 0.7, 5.8), tilt, around)
    b.smudge("head", (0, 27.2, -2.6), 5.4, 0.94, "skin")
    b.smudge("head", (0, 27.2, 0), 5.2, 0.7, "skin")
    b.smudge("neck", (0, 22, 0), 4, 0.5)

    for side, s in SIDES.items():
        arm = f"arm_{side}"
        b.limb(arm, "coat", (s * 4.4, 21, 0.2), (s * 5.1, 14.6, 0.5), (2.5, 3), 0.2)
        b.limb(arm, "coat", (s * 5.1, 14.6, 0.5), (s * 5, 9.2, -0.5), (2.2, 2.6), 0.3)
        b.limb(arm, "coat", (s * 5, 9.9, -0.4), (s * 5, 8.8, -0.6), (2.6, 3))
        b.limb(arm, "skin", (s * 5, 9, -0.6), (s * 4.9, 6.6, -0.9), (1.2, 2))
        for at in range(3):
            z = -0.2 - at * 0.72
            b.limb(arm, "skin", (s * 4.9, 6.9, z), (s * 4.7, 4.4 + abs(at - 1) * 0.4, z - 0.2), (0.6, 0.55))
    return b


def almost_villager():
    """Robed, with its arms folded, as a villager is; but its neck and its arms are too long, and it has no face."""
    b = StrangerBuilder("almost_villager")
    b.skeleton(legs=10, body=10, neck=19.4, head=22.9, arms=(3.5, 18.6))

    for s in SIDES.values():
        b.add("legs", "shoe", (s * 1.7, 0.7, -1.1), (2.4, 1.4, 4.4))
    b.add("legs", "lining", (0, 1.6, 0), (6.4, 1.4, 4.4))
    b.add("legs", "robe", (0, 4.6, 0), (8.2, 6.4, 5.8))
    b.add("legs", "trim", (0, 1.8, 0), (8.6, 1, 6.2))
    b.add("legs", "robe", (0, 9, 0), (7.6, 3, 5.3))

    b.add("body", "robe", (0, 14.2, 0), (7, 8.6, 4.8))
    b.add("body", "robe", (0, 18.9, 0.1), (6.4, 1.6, 4.2))
    b.add("body", "trim", (0, 10.6, 0), (7.8, 1, 5.5))
    # The ends of the cord that it is tied with.
    b.add("body", "trim", (1.3, 8, -2.95), (0.7, 4.8, 0.5), (0, 0, 4))
    b.add("body", "trim", (2.3, 8.7, -2.95), (0.7, 3.4, 0.5), (0, 0, -5))
    b.add("body", "trim", (0, 19.8, 0), (4.6, 0.8, 3.9))

    b.add("neck", "skin", (0, 21.5, 0.1), (2.2, 4.6, 2.4))
    for s in SIDES.values():
        b.add("neck", "skin", (s * 0.8, 21.2, -1), (0.6, 4, 0.7), (0, 0, s * 6))

    b.add("head", "skin", (0, 26.2, 0), (5.8, 6.6, 5.8))
    b.add("head", "skin", (0, 29.6, 0.2), (5, 0.6, 5))
    b.add("head", "skin", (0, 22.8, -0.2), (4.6, 0.8, 4.6))
    b.add("head", "brow", (0, 27.9, -3), (5.2, 0.9, 0.7), (-10, 0, 0))
    b.smudge("neck", (0, 23, 0), 3, 0.45)
    b.smudge("head", (0, 22.6, 0), 3, 0.35)

    # The left forearm lies over the right, and each hand reaches round the other arm.
    for side, s, wrist_height, front in (("l", 1, 13.6, -5.2), ("r", -1, 15.4, -3.6)):
        arm = f"arm_{side}"
        elbow = (s * 5.4, 10.4, -1.7)
        wrist = (s * -3.1, wrist_height, front)
        b.limb(arm, "robe", (s * 3.9, 19.1, 0.1), elbow, (2.5, 2.9))
        b.add(arm, "robe", elbow, (2.9, 3, 3), (0, 0, s * 12))
        b.limb(arm, "robe", elbow, wrist, (2.6, 2.4))
        b.limb(arm, "trim", (s * -2.5, wrist_height - 0.2, front + 0.1), (s * -3.5, wrist_height + 0.15, front - 0.1),
               (3, 2.8))
        b.limb(arm, "skin", wrist, (s * -5.2, wrist_height + 0.5, front + 0.1), (1.9, 1))
        for at in range(3):
            y = wrist_height + 1.2 - at * 0.75
            b.limb(arm, "skin", (s * -5, y, front + 0.1), (s * -6.5, y - 0.1, front + 1.5 + abs(at - 1) * 0.3), (0.55, 0.6),
                   0.2)
    return b


def tall_pale():
    """Nearly three blocks of skin and bone, with arms to its knees and nothing at all where a face should be."""
    b = StrangerBuilder("tall_pale")
    b.skeleton(legs=20.6, body=20.6, neck=34.6, head=38.6, arms=(4, 34))

    for s in SIDES.values():
        b.limb("legs", "skin", (s * 1.5, 20.8, 0.2), (s * 1.8, 11, -0.5), (1.7, 2))
        b.add("legs", "joint", (s * 1.8, 10.8, -0.6), (1.9, 2.1, 2.2))
        b.limb("legs", "skin", (s * 1.8, 10.6, -0.4), (s * 1.7, 1, 0.7), (1.3, 1.5))
        b.add("legs", "joint", (s * 1.7, 1.3, 0.6), (1.7, 1.4, 1.9))
        for toe in (-1, 0, 1):
            b.add("legs", "skin", (s * 1.7 + toe * 0.62, 0.45, -1.6), (0.56, 0.9, 4.2 - abs(toe) * 0.5), (0, toe * -6, 0))
        b.smudge("legs", (s * 1.8, 10.8, -0.6), 3, 0.25)

    b.add("body", "skin", (0, 21.3, 0.2), (4.6, 2.4, 2.5))
    for s in SIDES.values():
        b.add("body", "skin", (s * 1.7, 22.5, -0.3), (1.3, 1.6, 1.9), (0, 0, s * -14))
    b.add("body", "skin", (0, 24.8, 0.3), (3, 5.2, 2.1))
    b.add("body", "hollow", (0, 30.3, 0), (5, 7.2, 3.1))
    for level in range(5):
        half = (2.5, 2.85, 3, 2.95, 2.7)[level]
        y = 27.3 + level * 1.5
        for s in SIDES.values():
            b.add("body", "skin", (s * half / 2, y, -1.5), (half, 0.75, 0.6), (0, s * -8, s * 7))
            b.add("body", "skin", (s * half, y + 0.35, 0.1), (0.6, 0.75, 3.2))
        b.add("body", "skin", (0, y + 0.4, 1.5), (half * 2, 0.75, 0.6))
    b.add("body", "skin", (0, 30.8, -1.7), (1, 6, 0.9))
    for level in range(8):
        b.add("body", "joint", (0, 23 + level * 1.5, 1.9), (0.8, 0.9, 0.9))
    b.add("body", "skin", (0, 34.3, 0.1), (7.2, 1.1, 2.3))
    for s in SIDES.values():
        b.add("body", "skin", (s * 2, 34.6, -1.1), (3.6, 0.6, 0.7), (0, s * 10, s * 7))

    b.add("neck", "skin", (0, 36.8, 0.1), (1.7, 5, 1.8))
    for s in SIDES.values():
        b.add("neck", "joint", (s * 0.75, 36.6, -0.7), (0.5, 4.4, 0.5), (0, 0, s * 6))
    b.smudge("neck", (0, 39, 0), 2.6, 0.45)

    b.add("head", "skin", (0, 42.6, 0), (4.3, 6, 4.6))
    b.add("head", "skin", (0, 45.6, 0.2), (3.5, 0.6, 3.8))
    b.add("head", "skin", (0, 39.3, -0.3), (3.4, 1.4, 3.6))

    for side, s in SIDES.items():
        arm = f"arm_{side}"
        shoulder, elbow, wrist = (s * 4.1, 34.2, 0.1), (s * 5.1, 24.2, 0.8), (s * 4.7, 14.8, -0.7)
        b.add(arm, "joint", shoulder, (2, 2, 2.1))
        b.limb(arm, "skin", shoulder, elbow, (1.4, 1.6))
        b.add(arm, "joint", elbow, (1.7, 1.8, 1.9))
        b.limb(arm, "skin", elbow, wrist, (1.2, 1.4))
        b.add(arm, "joint", wrist, (1.3, 1.1, 1.5))
        b.limb(arm, "skin", wrist, (s * 4.6, 12.2, -0.9), (0.8, 2))
        for at in range(4):
            z = -0.1 - at * 0.58
            b.limb(arm, "skin", (s * 4.6, 12.4, z), (s * 4.3, 8.2 + abs(at - 1.5) * 0.5, z + (1.5 - at) * 0.25), (0.45, 0.45))
        b.smudge(arm, elbow, 2.6, 0.25)
    return b


# For each form its shape, and for each of its materials the darkest and the lightest colour.
FORMS = {
    "hat_and_coat": (hat_and_coat, {
        "coat": ((11, 12, 17), (66, 68, 80)), "felt": ((9, 9, 12), (54, 53, 60)), "band": ((28, 12, 14), (70, 34, 34)),
        "lining": ((4, 4, 6), (22, 21, 26)), "trousers": ((12, 12, 14), (46, 46, 52)), "shoe": ((8, 7, 7), (48, 44, 42)),
        "button": ((60, 56, 48), (140, 130, 110)), "skin": ((92, 88, 82), (206, 199, 186)),
    }),
    "almost_villager": (almost_villager, {
        "robe": ((38, 26, 20), (116, 82, 62)), "trim": ((54, 46, 32), (146, 126, 92)), "lining": ((12, 8, 7), (38, 27, 22)),
        "shoe": ((20, 15, 12), (70, 54, 42)), "skin": ((118, 84, 68), (212, 168, 142)), "brow": ((20, 14, 11), (60, 42, 32)),
    }),
    "tall_pale": (tall_pale, {
        "skin": ((116, 116, 118), (232, 230, 222)), "joint": ((92, 90, 94), (196, 192, 186)),
        "hollow": ((92, 88, 92), (192, 186, 182)),
    }),
}
# How tall the server takes each form to be, in blocks: see StrangerForm.
HEIGHTS = {"hat_and_coat": 1.9, "almost_villager": 1.9, "tall_pale": 2.9}

CLOTH = ("coat", "robe", "trim", "trousers", "lining")
FLESH = ("skin", "joint", "hollow")


class StrangerPainter(Painter):
    def paint(self, colors):
        spot, up = self.spot, self.normal[:, 1]
        folds = noise(spot, (1.3, 13, 1.3), 11)
        blotches = noise(spot, (3.5, 4.5, 3.5), 23)
        speck = lattice(np.stack((*self.pixel.T, self.owner), axis=1), 5)
        cloth, flesh = np.isin(self.material, CLOTH), np.isin(self.material, FLESH)
        light = 0.5 + 0.1 * up + 0.3 * (blotches - 0.5) + 0.14 * (speck - 0.5) + np.where(self.edge, 0.1, 0)
        light += np.where(cloth, 0.5 * (folds - 0.5) + 0.1 * (speck - 0.5), 0)
        # Skin is paler and smoother, with thin dark veins.
        light += np.where(flesh, 0.16 - 0.08 * (speck - 0.5), 0)
        veins = np.abs(noise(spot, (2.4, 5, 2.4), 37) - 0.5) < 0.018
        light -= np.where((self.material == "skin") & veins, 0.16, 0)
        light = np.clip(light, 0, 1)[:, None]

        dark = np.array([colors[material][0] for material in self.material], float)
        bright = np.array([colors[material][1] for material in self.material], float)
        color = dark + (bright - dark) * light
        shadow = 0.45 + 0.55 * smoothstep(0.1, 0.85, self.openness)
        # Mud on what hangs near the ground.
        mud = np.where(cloth, 0.55 * (1 - smoothstep(1, 6.5, spot[:, 1] + 3 * (folds - 0.5))), 0)[:, None]
        color += (np.array((44, 36, 26)) - color) * mud
        return self.image(color * (shadow * self.darkening)[:, None])


# ---------------------------------------------------------------------------------------------
# Animation.

class Pose:
    """How far bones are turned from their rest position."""

    def __init__(self, **turns):
        self.turns = turns

    def channels(self, bones):
        return {bone: {"rotation": self.turns[bone]} for bone in bones}


def idle(time, length):
    """It hardly moves: it breathes, sways a little, and slowly puts its head on one side and back."""
    sway, breath = wave(time / length), wave(time / length * 3)
    tilt = keys(time, (1, 0), (4, 1), (7.5, 1), (10, 0))
    return Pose(body=(breath * 0.35, 0, sway * 0.5), head=(-breath * 0.3 + tilt * 1.5, sway * 1.5, tilt * 6.5 - sway * 0.5),
                arm_l=(breath * 0.4, 0, 0), arm_r=(breath * 0.4, 0, 0))


def slip(time, length):
    """It leans over to its left, its head last, and stays so."""
    lean = float(smoothstep(0, length * 0.8, time))
    late = float(smoothstep(length * 0.25, length, time))
    return Pose(root=(0, 0, 5 * lean), body=(0, 0, 6 * lean), head=(0, 0, 4 * late - 9 * lean),
                arm_l=(0, 0, -5 * lean), arm_r=(0, 0, -5 * lean))


def slip_right(time, length):
    turns = slip(time, length).turns
    return Pose(**{bone: (x, -y, -z) for bone, (x, y, z) in turns.items()})


# Each animation with its length in seconds, whether it loops, and the bones that it moves.
CYCLES = {
    "idle": (idle, 12.0, True, ("body", "head", "arm_l", "arm_r")),
    "slip": (slip, 0.6, False, ("root", "body", "head", "arm_l", "arm_r")),
    "slip_right": (slip_right, 0.6, False, ("root", "body", "head", "arm_l", "arm_r")),
}


# ---------------------------------------------------------------------------------------------

def check_height(form, geometry, animation):
    """It must never stand taller than the cover that the server finds for it, whichever way it holds its head."""
    model = Model(geometry)
    highest = max((matrix @ (*corner, 1))[1]
                  for seconds in np.arange(0, animation["animation_length"], 0.25)
                  for cube, matrix in zip(model.cubes, model.cube_matrices(pose_at(animation, seconds)))
                  for corner in (*cube.corners("up"), *cube.corners("down"))) / 16
    print(f"{form}: {highest:.2f} of {HEIGHTS[form]} blocks tall")
    if highest > HEIGHTS[form]:
        raise SystemExit(f"{form} is too tall")


def check_lean(form, geometry, animations):
    """The game plays "slip" when it goes to its own left. +X is to its right in a posed model."""
    model = Model(geometry)
    for name, side in (("slip", -1), ("slip_right", 1)):
        head = model.bone_matrices(pose_at(animations[name], animations[name]["animation_length"]))["head"]
        if (head @ (0, HEIGHTS[form] * 16, 0, 1))[0] * side <= 0:
            raise SystemExit(f"{form} leans the wrong way in {name}")


def main():
    animations = animate(CYCLES)
    write_json(ASSETS / "geckolib/animations/entity/stranger.animation.json", animations)
    for form, (build, colors) in FORMS.items():
        shape = build()
        geometry = shape.geometry()
        faces = lay_out(geometry, DENSITY)
        check_height(form, geometry, animations["animations"]["idle"])
        check_lean(form, geometry, animations["animations"])
        write_json(ASSETS / f"geckolib/models/entity/stranger_{form}.geo.json", geometry)
        texture = ASSETS / f"textures/entity/stranger_{form}.png"
        StrangerPainter(geometry, shape, faces).paint(colors).save(texture, optimize=True)


if __name__ == "__main__":
    main()
