#!/usr/bin/env python3
"""Writes the stranger's five models, their textures and the animations that they share. Needs
numpy and Pillow.

Run from anywhere. It overwrites the files that the game loads, in
src/main/resources/assets/eldritchhorror. Draw them afterwards with
tools/render_creature.py stranger.

Lengths are in model units, 16 to a block. +X is the stranger's left and -Z its front.
"""

from pathlib import Path

import numpy as np

from PIL import Image

from creature_assets import SIDES, Builder, Painter, animate, keys, lattice, lay_out, noise, smoothstep, wave, write_json
from geckolib_model import Model, pose_at

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/eldritchhorror"

TEXTURE_SIZE = 128
# Texture pixels to a model unit: for the two forms of day and dusk, and for the three skins of the tall one.
DENSITY = 1.5
SKIN_DENSITY = 2
# The sheets that the Mourner's cloth hangs in are this thick, and nothing else is as thin.
CLOTH_THICKNESS = 0.2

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


def tall(name, **heights):
    """Starts one of the three skins of the tall form, which is a person drawn too tall."""
    b = StrangerBuilder(name)
    b.skeleton(**{**dict(legs=20.6, body=20.6, neck=34.4, head=38.9, arms=(3.4, 33.4)), **heights})
    return b


def mourner():
    """Veiled, in hanging cloth with torn edges, with nothing under the veil but two faint points."""
    b = tall("mourner")
    for s in SIDES.values():
        b.limb("legs", "skin", (s * 1.25, 21.5, 0.1), (s * 1.45, 0.5, 0.1), (1.9, 2.1))
        b.add("legs", "skin", (s * 1.45, 0.55, -1), (1.85, 1.1, 4.2))
    # A skirt of four hanging sheets.
    b.add("legs", "shroud", (0, 12, -1.9), (5.6, 20, CLOTH_THICKNESS), (2, 0, 0), (0, 22, -1.9))
    b.add("legs", "shroud", (0, 11.5, 2.1), (5.6, 21, CLOTH_THICKNESS), (-3, 0, 0), (0, 22, 2.1))
    for s in SIDES.values():
        b.add("legs", "shroud", (s * 2.75, 12, 0.1), (CLOTH_THICKNESS, 20, 4), (0, 0, s * -0.5), (s * 2.75, 22, 0))

    for s in SIDES.values():
        b.limb("body", "shroud", (s * 1.75, 34, 0), (s * 1.3, 20.6, 0), (2.7, 3.2))
        b.limb("body", "shroud", (s * 0.3, 33.7, 0), (s * 3.3, 32.3, 0), (3.2, 3.1), 0.3)
    b.add("body", "shroud", (0, 27.3, 0), (2.6, 14, 3.3))
    b.add("body", "cord", (0, 22.6, 0), (5.7, 0.9, 3.8))
    b.add("neck", "skin", (0, 36.6, 0.1), (1.9, 6, 1.9))

    b.add("head", "void", (0, 41.9, 0.3), (4.2, 6.2, 3.9))
    # The veil: a cap, a short fringe over the brow, and sheets down the back, the sides and beside the face.
    b.add("head", "veil", (0, 44.8, 0), (5.5, 0.9, 5.5))
    b.add("head", "veil", (0, 45.5, 0.1), (4.2, 0.6, 4.2))
    b.add("head", "fringe", (0, 43.9, -2.45), (4.8, 2.2, CLOTH_THICKNESS))
    b.add("head", "back veil", (0, 33.9, 2.6), (5.6, 21.6, CLOTH_THICKNESS), (-2, 0, 0), (0, 44.7, 2.6))
    for s in SIDES.values():
        b.add("head", "side veil", (s * 2.55, 39.4, 0.1), (CLOTH_THICKNESS, 10.8, 5.1), (0, 0, s * -1), (s * 2.55, 44.8, 0))
        b.add("head", "front veil", (s * 2.05, 36.4, -2.55), (1.2, 16.8, CLOTH_THICKNESS), (1, 0, s * 2),
              (s * 2.6, 44.8, -2.55))

    for side, s in SIDES.items():
        arm = f"arm_{side}"
        b.limb(arm, "shroud", (s * 3.65, 33.4, 0.1), (s * 4.35, 24.4, 0.2), (1.7, 2.2), 0.1)
        b.limb(arm, "shroud", (s * 4.35, 24.5, 0.2), (s * 4.7, 16.4, -0.1), (2, 2.8), 0.1)
        b.limb(arm, "skin", (s * 4.6, 18, 0), (s * 4.75, 12.5, -0.3), (1, 1.3))
        b.limb(arm, "skin", (s * 4.75, 12.8, -0.3), (s * 4.75, 10.2, -0.5), (0.9, 2.3))
        for at in range(3):
            z = 0.35 - at * 0.85
            b.limb(arm, "skin", (s * 4.75, 10.4, z), (s * 4.5, 4.6 + abs(at - 1) * 0.9, z - 0.3), (0.55, 0.55))
    return b


def branch_crown():
    """Like grey driftwood, with bark climbing its limbs, roots for feet and a crown of branches."""
    b = tall("branch_crown")
    for s in SIDES.values():
        b.limb("legs", "bark", (s * 1.25, 21.5, 0.1), (s * 1.45, 0.5, 0.1), (1.9, 2.1))
        b.add("legs", "bark", (s * 1.45, 0.5, -0.9), (1.5, 1, 3.6))
        b.add("legs", "bark", (s * 2.6, 0.4, -1), (0.7, 0.8, 3.4), (0, s * -28, 0))
        b.add("legs", "bark", (s * 0.75, 0.35, -1.6), (0.6, 0.7, 3), (0, s * 12, 0))
        b.add("legs", "bark", (s * 1.9, 0.4, 1.7), (0.7, 0.8, 2.4), (0, s * 20, 0))

    for s in SIDES.values():
        b.limb("body", "bark", (s * 1.75, 34, 0), (s * 1.15, 20.2, 0), (2.5, 2.5))
        b.limb("body", "bark", (s * 0.3, 33.7, 0), (s * 3.3, 32.3, 0), (3.2, 2.56), 0.3)
    b.add("body", "bark", (0, 27.3, 0), (2.6, 15, 2.58))
    b.add("neck", "bark", (0, 36.2, 0.1), (1.9, 6, 1.9))

    # The head sits lower than that of the others, so that the crown ends where the tops of theirs are.
    b.add("head", "bark", (0, 40.1, 0), (4.4, 5.4, 4.4))
    b.add("head", "bark", (0, 38.1, -0.5), (3, 2.2, 3.6))
    # Uneven, and forked only here and there, so that it is no deer's.
    for start, end, thick in (((2, 42.5, -1.6), (3.5, 45.5, -2.4), 0.6), ((2.7, 43.8, -2), (4.6, 44.6, -1.6), 0.45),
                              ((2.1, 42.5, 0.6), (4.7, 43.6, 0.9), 0.55), ((2, 42.5, 1.8), (2.9, 45.3, 2.9), 0.6),
                              ((-2, 42.5, -1.4), (-4.3, 44.3, -2.2), 0.6), ((-3.2, 43.4, -1.8), (-3.3, 45.4, -1.6), 0.45),
                              ((-2.1, 42.5, 0.9), (-3.6, 45, 1.3), 0.55), ((-1.8, 42.5, 2), (-2.8, 44.4, 3.2), 0.5),
                              ((-1.1, 42.6, -2), (-1.3, 45.7, -2.7), 0.55), ((-1.2, 44.2, -2.4), (-0.3, 45.2, -2.9), 0.4),
                              ((0.5, 42.6, -2), (1.4, 44.9, -2.9), 0.5), ((0.3, 42.6, 2), (-0.5, 45.5, 2.8), 0.6)):
        b.limb("head", "twig", start, end, (thick, thick), 0.1)
    b.add("head", "twig", (0, 42.7, 0), (4.8, 0.7, 4.8), (0, 0, 3))

    for side, s in SIDES.items():
        arm = f"arm_{side}"
        b.limb(arm, "bark", (s * 3.65, 33.4, 0.1), (s * 4.35, 24.4, 0.2), (1.35, 1.6), 0.1)
        b.limb(arm, "bark", (s * 4.35, 24.5, 0.2), (s * 4.75, 15, -0.2), (1.3, 1.5), 0.1)
        b.limb(arm, "bark", (s * 4.75, 15.5, -0.2), (s * 4.75, 12.6, -0.4), (1.1, 1.8))
        # Fingers like twigs, each of another length.
        for at, low in enumerate((7.4, 5.6, 8.2)):
            z = 0.25 - at * 0.65
            b.limb(arm, "bark", (s * 4.75, 12.8, z), (s * (4.9 - 0.25 * at), low, z + (1 - at) * 0.7), (0.5, 0.5))
    return b


def stitched_hide():
    """Sewn together from different hides, with arms to its knees, and its mouth sewn shut."""
    b = tall("stitched_hide")
    # Long single cubes, so that no joint shows but the seams.
    for s in SIDES.values():
        b.limb("legs", "hide", (s * 1.25, 21.5, 0.1), (s * 1.45, 0.5, 0.1), (1.9, 2.1))
        b.add("legs", "hide", (s * 1.45, 0.55, -1), (1.85, 1.1, 4.2))

    # Two halves that lean apart make the torso widen evenly from the hips to the shoulders. The
    # middle covers where they meet.
    for s in SIDES.values():
        b.limb("body", "hide", (s * 1.75, 34, 0), (s * 1.15, 20.2, 0), (2.5, 2.5))
        b.limb("body", "hide", (s * 0.3, 33.7, 0), (s * 3.3, 32.3, 0), (3.2, 2.56), 0.3)
    b.add("body", "hide", (0, 27.3, 0), (2.6, 15, 2.58))

    b.add("neck", "hide", (0, 36.6, 0.1), (1.9, 6, 1.9))

    b.add("head", "hide", (0, 42.05, 0), (4.6, 6.5, 4.8))
    b.add("head", "hide", (0, 45.5, 0), (3.9, 0.6, 4.1))

    for side, s in SIDES.items():
        arm = f"arm_{side}"
        b.limb(arm, "hide", (s * 3.65, 33.4, 0.1), (s * 4.35, 24.4, 0.2), (1.35, 1.6), 0.1)
        b.limb(arm, "hide", (s * 4.35, 24.5, 0.2), (s * 4.75, 15, -0.2), (1.3, 1.5), 0.1)
        b.limb(arm, "hide", (s * 4.75, 15.5, -0.2), (s * 4.75, 9.6, -0.5), (1.1, 1.8))
    return b


CLOTH = ("coat", "robe", "trim", "trousers", "lining")


class StrangerPainter(Painter):
    """For the forms of day and dusk. Each material has a darkest and a lightest colour."""

    colors = {}

    def paint(self):
        spot, up = self.spot, self.normal[:, 1]
        folds = noise(spot, (1.3, 13, 1.3), 11)
        blotches = noise(spot, (3.5, 4.5, 3.5), 23)
        speck = lattice(np.stack((*self.pixel.T, self.owner), axis=1), 5)
        cloth, skin = np.isin(self.material, CLOTH), self.material == "skin"
        light = 0.5 + 0.1 * up + 0.3 * (blotches - 0.5) + 0.14 * (speck - 0.5) + np.where(self.edge, 0.1, 0)
        light += np.where(cloth, 0.5 * (folds - 0.5) + 0.1 * (speck - 0.5), 0)
        # Skin is paler and smoother, with thin dark veins.
        light += np.where(skin, 0.16 - 0.08 * (speck - 0.5), 0)
        veins = np.abs(noise(spot, (2.4, 5, 2.4), 37) - 0.5) < 0.018
        light -= np.where(skin & veins, 0.16, 0)
        light = np.clip(light, 0, 1)[:, None]

        dark = np.array([self.colors[material][0] for material in self.material], float)
        bright = np.array([self.colors[material][1] for material in self.material], float)
        color = dark + (bright - dark) * light
        shadow = 0.45 + 0.55 * smoothstep(0.1, 0.85, self.openness)
        # Mud on what hangs near the ground.
        mud = np.where(cloth, 0.55 * (1 - smoothstep(1, 6.5, spot[:, 1] + 3 * (folds - 0.5))), 0)[:, None]
        color += (np.array((44, 36, 26)) - color) * mud
        return self.image(color * (shadow * self.darkening)[:, None])


class HatAndCoat(StrangerPainter):
    colors = {
        "coat": ((11, 12, 17), (66, 68, 80)), "felt": ((9, 9, 12), (54, 53, 60)), "band": ((28, 12, 14), (70, 34, 34)),
        "lining": ((4, 4, 6), (22, 21, 26)), "trousers": ((12, 12, 14), (46, 46, 52)), "shoe": ((8, 7, 7), (48, 44, 42)),
        "button": ((60, 56, 48), (140, 130, 110)), "skin": ((92, 88, 82), (206, 199, 186)),
    }


class AlmostVillager(StrangerPainter):
    colors = {
        "robe": ((38, 26, 20), (116, 82, 62)), "trim": ((54, 46, 32), (146, 126, 92)), "lining": ((12, 8, 7), (38, 27, 22)),
        "shoe": ((20, 15, 12), (70, 54, 42)), "skin": ((118, 84, 68), (212, 168, 142)), "brow": ((20, 14, 11), (60, 42, 32)),
    }


def rgb(*color):
    return np.array(color, float)


def column(values):
    """One value for each pixel, to be multiplied with its colour."""
    return np.asarray(values)[:, None]


class SkinPainter(Painter):
    """What the painters of the tall form's three skins share. `x` is to its left, as in the builder."""

    def __init__(self, geometry, builder, faces):
        super().__init__(geometry, builder, faces)
        self.x, self.y, self.z = -self.spot[:, 0], self.spot[:, 1], self.spot[:, 2]
        self.speck = lattice(np.stack((*self.pixel.T, self.owner), axis=1), 5)
        self.front, self.back = self.normal[:, 2] < -0.7, self.normal[:, 2] > 0.7
        self.head, self.body, self.legs, self.neck = (self.bone == name for name in ("head", "body", "legs", "neck"))
        self.arms = np.char.startswith(self.bone, "arm")


def drop_scraps(alpha):
    """Clears, in place, what no longer hangs together with the upper edge of a sheet."""
    hangs = np.zeros(alpha.shape, bool)
    hangs[0] = alpha[0] > 0
    while True:
        near = np.pad(hangs, 1)
        near = near[1:-1, 1:-1] | near[:-2, 1:-1] | near[2:, 1:-1] | near[1:-1, :-2] | near[1:-1, 2:]
        near &= alpha > 0
        if (near == hangs).all():
            break
        hangs = near
    alpha[~hangs] = 0


class Mourner(SkinPainter):
    def __init__(self, geometry, builder, faces):
        super().__init__(geometry, builder, faces)
        sheets = [is_sheet(cube) for cube in cubes_of(geometry)]
        self.sheet = np.array(sheets)[self.owner]
        # Where the sides of the sheets are in the texture.
        self.sides = [(slice(top, top + height), slice(left, left + width))
                      for number, face, left, top, width, height in faces if sheets[number] and face not in ("up", "down")]

    def paint(self):
        x, y, z, material = self.x, self.y, self.z, self.material
        folds = noise(self.spot, (0.9, 22, 0.9), 11)
        stain = noise(self.spot, (2.5, 6, 2.5), 31)
        skin, void = material == "skin", material == "void"
        veil = np.isin(material, ("veil", "fringe", "back veil", "side veil", "front veil"))
        cloth = veil | (material == "shroud")
        light = column(np.clip(0.52 + 1.15 * (folds - 0.5) + 0.25 * (stain - 0.5) + 0.12 * (self.speck - 0.5), 0, 1))
        color = np.where(column(veil), rgb(112, 118, 122) + rgb(126, 126, 124) * light,
                         rgb(70, 76, 80) + rgb(112, 112, 110) * light)
        # Water has crept up from the hem, and dried in tide lines.
        damp = column(1 - smoothstep(3, 17, y + 7 * (stain - 0.5)))
        color = np.where(column(cloth), color * (1 - 0.6 * damp) + rgb(20, 30, 28) * 0.6 * damp, color)
        pale = rgb(150, 160, 164) + rgb(60, 60, 58) * column(
            np.clip(0.5 + (stain - 0.5) + 0.3 * (self.speck - 0.5), 0, 1))
        # Its fingers darken to their tips.
        pale *= column(1 - 0.62 * np.where(self.arms, 1 - smoothstep(4.5, 11, y), 1 - smoothstep(0, 6, y)))
        color = np.where(column(skin), pale, color)
        color = np.where(column(material == "cord"), rgb(34, 32, 34) + 30 * column(self.speck), color)
        color *= column(0.5 + 0.5 * smoothstep(0.1, 0.8, self.openness))
        color = np.where(column(void), rgb(7, 8, 10) + 5 * column(self.speck), color)
        # Two faint pinpoints, not quite level.
        for eye_x, eye_y in ((0.79, 42.16), (-0.79, 41.64)):
            color[void & self.front & (np.abs(x - eye_x) < 0.25) & (np.abs(y - eye_y) < 0.25)] = (150, 168, 172)
        return self.torn(self.image(color * column(self.darkening)))

    def torn(self, image):
        """Clears what is torn off the sheets: strips of different lengths at their lower ends, and a few holes."""
        x, y, z, material = self.x, self.y, self.z, self.material

        def strips(to_a_unit, seed):
            places = (np.floor((x + 30) * to_a_unit), np.floor((z + 30) * to_a_unit), self.owner)
            return lattice(np.stack(places, axis=1), seed)

        fine = strips(2, 77)
        torn = 4.6 * strips(1, 71) + 1.6 * fine
        # Up to the height of its chin, as the dark under the veil would show through the sides above that.
        end = np.select([material == name for name in ("back veil", "front veil", "side veil")],
                        [22.5 + torn, 27.7 + torn, np.minimum(33.6 + torn, 38.5)], 0)
        end = np.where(material == "fringe", 42.7 + 1.1 * fine, end)
        end = np.where(material == "shroud", 1.9 + 1.25 * torn, end)
        hole = (noise(self.spot, (1.1, 2.6, 1.1), 91) > 0.79) & (y < 34) & (y > 3)
        clear = self.pixel[self.sheet & ((y < end) | hole)]
        pixels = np.array(image)
        pixels[clear[:, 1], clear[:, 0], 3] = 0
        for side in self.sides:
            drop_scraps(pixels[side][..., 3])
        return Image.fromarray(pixels)


class BranchCrown(SkinPainter):
    def paint(self):
        x, y, body, arms = self.x, self.y, self.body, self.arms
        twig = self.material == "twig"
        streak = noise(self.spot, (0.55, 7, 0.55), 11)
        blotch = noise(self.spot, (1.4, 5, 1.4), 37)
        wood = rgb(206, 198, 180) + 40 * column(np.clip(0.5 + 0.8 * (blotch - 0.5) + 0.3 * (self.speck - 0.5), 0, 1))
        # Fine grain, as on old driftwood.
        wood *= column(1 - 0.24 * ((np.abs(streak - 0.5) < 0.05) & ~(body & (y > 30.5))))
        bark = rgb(44, 36, 30) + rgb(74, 64, 54) * column(
            np.clip(0.45 + 1.7 * (streak - 0.5) + 0.3 * (self.speck - 0.5), 0, 1))
        # Bark climbs its legs and arms in long fingers, and creeps up the middle of its back.
        height = np.select([arms, body, self.head], [y - 4, y + 1, 99], y)
        bare = smoothstep(15, 17, height + 15 * (noise(self.spot, (0.8, 30, 0.8), 61) - 0.5))
        vine = body & self.back & (np.abs(x + 0.9 * np.sin(y * 0.5)) < 0.55)
        color = bark + (wood - bark) * column(np.where(vine, 0, bare))
        # Ribs like split wood.
        ribs = (np.abs(x) > 0.6) & (y > 25.5) & (y < 31.8 + 0.3 * np.abs(x)) & (np.mod(y - 0.5 * np.abs(x), 1.8) < 0.55)
        color[body & self.front & ribs] *= 0.62
        color[body & self.front & (np.abs(x) < 0.27) & (y > 26) & (y < 32)] *= 0.72
        color[twig] = (rgb(58, 47, 38) + rgb(62, 54, 46) * column(0.6 * streak + 0.4 * self.speck))[twig]
        color *= column(0.5 + 0.5 * smoothstep(0.1, 0.8, self.openness))

        # The face is set pixel by pixel: hollow sockets set too wide, one longer than the other, and a split down
        # from each. Rows go up from the chin and columns out from the middle.
        face = self.head & self.front & ~twig
        row, col = np.round((y - 37.65) / 0.5).astype(int), np.round(x / 0.489).astype(int)
        color[face & (np.abs(col) >= 1) & (np.abs(col) <= 4) & (row >= 4) & (row <= 9)] *= 0.72
        sockets = (col >= 2) & (col <= 3) & (row >= 5) & (row <= 8) | (col <= -2) & (col >= -3) & (row >= 6) & (row <= 8)
        color[face & sockets] = (12, 9, 9)
        splits = (col == 2) & (row == 4) | (col == -3) & (row >= 2) & (row <= 5) | (col == 3) & (row == 3)
        color[face & splits] = (58, 46, 39)
        return self.image(color * column(self.darkening))


class StitchedHide(SkinPainter):
    # The colours of the different hides.
    HIDES = ((226, 224, 216), (206, 200, 190), (214, 218, 222), (188, 180, 172), (232, 226, 210), (196, 200, 204))

    def seams(self):
        """For each pixel the distance to the nearest seam, where along that it is, and which piece of hide it is on."""
        x, y, z, head, body = self.x, self.y, self.z, self.head, self.body
        # Each seam as where it can be, how far across it a place is, and where along it.
        seams = [
            (head, np.where(z < 0, x - 1.2 - 0.3 * (y - 42), x + 0.5), y),
            (head & ((z > -2) | (x > 1.2 + 0.3 * (y - 42))), y - 43.5 + 0.2 * z, x + z),
            (self.neck, y - 36.3 + 0.4 * x, x + z),
            (body & (z < 0), x + 0.12, y),
            (body & (z > 0), x - 0.6 - 0.12 * (y - 27), y),
            (body, y - 31.2 + 0.55 * np.abs(x) - 0.2 * z, x + z),
            (body, y - 24.1 - 0.35 * x + 0.2 * z, x + z),
        ]
        for s, heights in ((1, (29.6, 21.8, 15.3)), (-1, (27, 19.2, 15.3))):
            seams += [(self.arms & (x * s > 0), y - at + 0.3 * s * (x - s * 4.4), x + z) for at in heights]
        for s, heights in ((1, (17, 9.5, 3.4)), (-1, (14.2, 6.4, 1.9))):
            seams += [(self.legs & (x * s > 0), y - at + 0.3 * x - 0.2 * z, x + z) for at in heights]
        # A piece is numbered by which side of every seam it is on.
        piece = np.zeros(len(x))
        for where, across, _ in seams:
            piece = piece * 2 + (where & (across > 0))
        away = np.array([np.where(where, np.abs(across), 99) for where, across, _ in seams])
        nearest = away.argmin(axis=0)
        along = np.array([along for *_, along in seams])[nearest, np.arange(len(x))]
        return away.min(axis=0), along, piece

    def paint(self):
        x, y, z, head, body, legs = self.x, self.y, self.z, self.head, self.body, self.legs
        aside = np.abs(x)
        seam, along, piece = self.seams()
        blotch = noise(self.spot, (2.5, 3.5, 2.5), 23)
        pick = lattice(np.stack((piece % 65536, piece // 65536, piece * 0), axis=1), 64)
        color = np.array(self.HIDES, float)[(pick * len(self.HIDES)).astype(int)]
        color *= column(0.93 + 0.22 * (blotch - 0.5) + 0.06 * (self.speck - 0.5))
        # Ribs, a hollow belly, a spine and knees.
        ribs = (y - 0.3 * aside < 30.6) & (y > 25.2 + 0.5 * (2 - np.minimum(aside, 2))) & (aside > 0.7)
        ripple = 0.87 + 0.13 * np.cos((y - 0.42 * aside) * 2 * np.pi / 1.75)
        color *= column(np.where(body & (self.front | self.back) & ribs, ripple, 1))
        color *= column(1 - 0.24 * np.where(body & self.front, np.exp(-((y - 23) / 1.7) ** 2 - (x / 1.6) ** 2), 0))
        color[body & self.back & (aside < 0.5) & (np.mod(y, 2) < 1)] *= 0.84
        for s in SIDES.values():
            knee = np.exp(-((y - 11.6) / 1.1) ** 2 - ((x - s * 1.35) / 0.8) ** 2)
            color *= column(1 - 0.16 * np.where(legs & self.front, knee, 0))
            # Where its eyes would be the hide only sinks in.
            sink = np.exp(-((x - s * 1.15) / 0.75) ** 2 - ((y - 42.3) / 0.8) ** 2)
            color *= column(1 - 0.42 * np.where(head & self.front, sink, 0))
        # Puckered hide, thread across the seam, and the seam itself.
        color *= column(1 - 0.22 * (1 - smoothstep(0.3, 1, seam)))
        color[(seam < 0.85) & (np.mod(along + 0.13, 1.5) < 0.5)] = (104, 86, 80)
        color[seam < 0.27] = (40, 30, 31)
        # The mouth is set pixel by pixel: too wide, and sewn shut with long stitches.
        face = head & (np.abs(self.normal[:, 1]) < 0.5) & (z < -1.1)
        row = np.round((y - 40.55) / 0.5).astype(int)
        col = np.where(self.front, np.round(x / 0.511), 1 + np.round((z + 2.16) / 0.48)).astype(int)
        color[face & (np.abs(row) < 3)] *= 0.92
        color[face & (col % 2 == 0) & (row <= 1) & (row >= np.where(col % 4 == 0, -2, -1))] = (88, 64, 62)
        color[face & (row == 0)] = (18, 11, 13)
        return self.image(color * column(self.darkening))


def cubes_of(geometry):
    return [cube for bone in geometry["minecraft:geometry"][0]["bones"] for cube in bone.get("cubes", ())]


def is_sheet(cube):
    return min(cube["size"]) <= CLOTH_THICKNESS


# For each form its shape, its painter and its texture pixels to a model unit.
FORMS = {
    "hat_and_coat": (hat_and_coat, HatAndCoat, DENSITY),
    "almost_villager": (almost_villager, AlmostVillager, DENSITY),
    "mourner": (mourner, Mourner, SKIN_DENSITY),
    "branch_crown": (branch_crown, BranchCrown, SKIN_DENSITY),
    "stitched_hide": (stitched_hide, StitchedHide, SKIN_DENSITY),
}
# How tall the server takes each form to be, in blocks: see StrangerForm.
HEIGHTS = {"hat_and_coat": 1.9, "almost_villager": 1.9, "mourner": 2.9, "branch_crown": 2.9, "stitched_hide": 2.9}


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

def check_height(form, geometry, animations):
    """It must never stand taller than the cover that the server finds for it, whatever it is doing."""
    model = Model(geometry)
    for name, animation in animations.items():
        length = animation["animation_length"]
        highest = max((matrix @ (*corner, 1))[1]
                      for seconds in np.linspace(0, length, round(length / 0.05) + 1)
                      for cube, matrix in zip(model.cubes, model.cube_matrices(
                          pose_at({**animation, "loop": False}, seconds)))
                      for corner in (*cube.corners("up"), *cube.corners("down"))) / 16
        print(f"{form}: {highest:.3f} of {HEIGHTS[form]} blocks tall in {name}")
        if highest > HEIGHTS[form]:
            raise SystemExit(f"{form} is too tall in {name}")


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
    for form, (build, painter, density) in FORMS.items():
        shape = build()
        geometry = shape.geometry()
        # The lower ends of the sheets are all torn away, so their undersides would show nothing.
        undersides = {(number, "down") for number, cube in enumerate(cubes_of(geometry)) if is_sheet(cube)}
        faces = lay_out(geometry, density, undersides)
        check_height(form, geometry, animations["animations"])
        check_lean(form, geometry, animations["animations"])
        write_json(ASSETS / f"geckolib/models/entity/stranger_{form}.geo.json", geometry)
        texture = ASSETS / f"textures/entity/stranger_{form}.png"
        painter(geometry, shape, faces).paint().save(texture, optimize=True)


if __name__ == "__main__":
    main()
