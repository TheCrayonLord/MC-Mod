"""What the scripts that make the creatures' models, animations and textures have in common.

make_screecher_assets.py and its like build a creature out of cubes with a `Builder`, give every face
of it a part of the texture with `lay_out`, colour that in with a `Painter` of their own, and write
the files that the game loads with `write_json`. Needs numpy and Pillow.

Lengths are in model units, 16 to a block. +X is the creature's left and -Z its front.
"""

import json
import math

import numpy as np
from PIL import Image

from geckolib_model import FACE_CORNERS, FACE_NORMALS, Model, face_size

LEFT, RIGHT = 1, -1
SIDES = {"l": LEFT, "r": RIGHT}


def rounded(values):
    return [round(float(value), 3) + 0.0 for value in values]


# ---------------------------------------------------------------------------------------------
# Shape.

class Builder:
    """Collects the bones and cubes of a model. `name` is the creature's, as in the names of its files."""

    def __init__(self, name, texture_size, visible_bounds):
        self.name = name
        self.texture_size = texture_size
        # Width, height and how high the middle is, in blocks. For Blockbench only.
        self.visible_bounds = visible_bounds
        self.bones = {}
        # For each cube, in the order of the file: what it is made of.
        self.materials = []
        # Places where the texture is darkened: a bone, a point on it, how far and how much,
        # and the one material that it is for, if it is not for all.
        self.smudges = []

    def bone(self, name, pivot, parent=None, rotation=(0, 0, 0)):
        """Starts a bone. Its rotation is on top of that of its parent."""
        data = {"name": name}
        if parent:
            data["parent"] = parent
        data["pivot"] = self.placed(*pivot) if parent else [0, 0, 0]
        if any(rotation):
            data["rotation"] = rounded(rotation)
        data["cubes"] = []
        self.bones[name] = data

    def add(self, bone, material, center, size, rotation=None, pivot=None):
        """Adds a cube, given the middle of it. It turns around its own middle unless told otherwise."""
        x, y, z = center
        w, h, d = size
        cube = {"origin": self.placed(x - w / 2, y - h / 2, z - d / 2), "size": rounded(size)}
        if rotation:
            cube["pivot"] = self.placed(*(pivot or center))
            cube["rotation"] = rounded(rotation)
        self.bones[bone]["cubes"].append(cube)
        self.materials.append((bone, material))

    def limb(self, bone, material, start, end, thick, beyond=0.0):
        """Adds a cube from one point to another, `thick` wide and deep, that goes `beyond` both."""
        start, end = np.array(start, float), np.array(end, float)
        up = (start - end) / np.linalg.norm(start - end)
        lean = math.degrees(math.asin(np.clip(up[2], -1, 1)))
        roll = math.degrees(math.atan2(up[0], up[1]))
        wide, deep = thick
        self.add(bone, material, tuple((start + end) / 2), (wide, np.linalg.norm(start - end) + 2 * beyond, deep),
                 (-lean, 0, roll))

    def smudge(self, bone, point, reach, strength, material=None):
        x, y, z = self.placed(*point)
        self.smudges.append((bone, (-x, y, z), reach, strength, material))

    @staticmethod
    def placed(x, y, z):
        """Where a point given to this builder is in the model."""
        return rounded((x, y, z))

    def geometry(self):
        # `materials` was filled in the order of adding, and the file goes bone by bone.
        order = {name: at for at, name in enumerate(self.bones)}
        self.materials.sort(key=lambda entry: order[entry[0]])
        for data in self.bones.values():
            if not data["cubes"]:
                del data["cubes"]
        width, height, middle = self.visible_bounds
        return {
            "format_version": "1.12.0",
            "minecraft:geometry": [{
                "description": {
                    "identifier": f"geometry.eldritchhorror.{self.name}",
                    "texture_width": self.texture_size, "texture_height": self.texture_size,
                    "visible_bounds_width": width, "visible_bounds_height": height,
                    "visible_bounds_offset": [0, middle, 0],
                },
                "bones": list(self.bones.values()),
            }],
        }


# ---------------------------------------------------------------------------------------------
# Texture layout: every face of every cube gets a rectangle of its own.

def lay_out(geometry, density, left_out=()):
    """Fills in the "uv" of every cube, with `density` texture pixels to a model unit.

    The faces in `left_out`, each a (cube number, face), get none, and the game does not draw them.
    Gives back the faces as (cube number, face, x, y, width, height).
    """
    texture_size = geometry["minecraft:geometry"][0]["description"]["texture_width"]
    cubes = [cube for bone in geometry["minecraft:geometry"][0]["bones"] for cube in bone.get("cubes", ())]
    faces = []
    for number, cube in enumerate(cubes):
        cube["uv"] = {}
        for face in FACE_CORNERS:
            if (number, face) in left_out:
                continue
            width, height = (max(1, round(length * density)) for length in face_size(cube["size"], face))
            faces.append((number, face, width, height))
    # Rows of falling height, with each row's leftover height filled by stacking low faces in it.
    waiting = sorted(faces, key=lambda entry: (-entry[3], -entry[2], entry[0]))
    placed = []
    y = 0
    while waiting:
        row = waiting[0][3]
        x = 0
        while x < texture_size:
            first = next((face for face in waiting if face[2] <= texture_size - x and face[3] <= row), None)
            if first is None:
                break
            column, down = first[2], 0
            while True:
                fits = next((face for face in waiting if face[2] <= column and face[3] <= row - down), None)
                if fits is None:
                    break
                waiting.remove(fits)
                number, face, width, height = fits
                placed.append((number, face, x, y + down, width, height))
                cubes[number]["uv"][face] = {"uv": [x, y + down], "uv_size": [width, height]}
                down += height
            x += column
        y += row
    if y > texture_size:
        raise SystemExit(f"The texture is too small: the faces need {y} rows of {texture_size}")
    print(f"{len(cubes)} cubes, {len(placed)} faces, {y} of {texture_size} texture rows used")
    return placed


# ---------------------------------------------------------------------------------------------
# Painting. Every pixel is worked out from the place on the body that it covers, so the grain
# and the shadows run on from one cube to the next.

def lattice(points, seed):
    """A random number from 0 to 1 for each whole-numbered point, always the same one."""
    mixed = np.full(points.shape[:-1], seed, np.uint64)
    with np.errstate(over="ignore"):
        for axis in range(points.shape[-1]):
            mixed = (mixed ^ points[..., axis].astype(np.int64).astype(np.uint64)) * np.uint64(0x9E3779B97F4A7C15)
            mixed ^= mixed >> np.uint64(29)
    return (mixed % np.uint64(1 << 20)).astype(float) / (1 << 20)


def noise(points, scale, seed):
    """Smooth random values from 0 to 1, that change over about `scale` units."""
    points = points / np.array(scale)
    base = np.floor(points)
    part = points - base
    part = part * part * (3 - 2 * part)
    total = np.zeros(len(points))
    for corner in np.ndindex(2, 2, 2):
        weight = np.prod(np.where(corner, part, 1 - part), axis=1)
        total += weight * lattice(base + corner, seed)
    return total


def openness(model, matrices, points, normals, owners, reach=7.0, count=56):
    """How much of its surroundings each point can see, from 0 to 1, with nothing beyond `reach` counted."""
    golden = math.pi * (3 - math.sqrt(5))
    z = 1 - (np.arange(count) + 0.5) * 2 / count
    ring = np.sqrt(1 - z * z)
    rays = np.stack((ring * np.cos(golden * np.arange(count)), z, ring * np.sin(golden * np.arange(count))), axis=1)
    facing = normals @ rays.T
    nearest = np.full(facing.shape, reach)
    origins = points + normals * 0.02
    for number, (cube, matrix) in enumerate(zip(model.cubes, matrices)):
        # Only the points that are near enough to it for it to count.
        middle = matrix[:3, :3] @ (cube.low + cube.size / 2) + matrix[:3, 3]
        span = np.linalg.norm(matrix[:3, :3], 2) * np.linalg.norm(cube.size) / 2
        near = np.flatnonzero((np.linalg.norm(origins - middle, axis=1) < reach + span) & (owners != number))
        if not len(near):
            continue
        back = np.linalg.inv(matrix)
        start = (origins[near] @ back[:3, :3].T + back[:3, 3])[:, None, :]
        ray = rays @ back[:3, :3].T
        ray = np.where(np.abs(ray) < 1e-9, 1e-9, ray)[None]
        first, second = (cube.low - start) / ray, (cube.low + cube.size - start) / ray
        enter = np.minimum(first, second).max(axis=2)
        leave = np.maximum(first, second).min(axis=2)
        hit = leave > np.maximum(enter, 0)
        nearest[near] = np.where(hit, np.minimum(nearest[near], np.maximum(enter, 0)), nearest[near])
    weight = np.maximum(facing, 0)
    return (weight * nearest / reach).sum(axis=1) / weight.sum(axis=1)


def smoothstep(low, high, value):
    share = np.clip((value - low) / (high - low), 0, 1)
    return share * share * (3 - 2 * share)


class Painter:
    """Works out once what the texture shows where, for a creature's own painter to colour in.

    For each painted pixel it has: `pixel`, its place in the texture; `spot`, the place on the body at
    rest; `normal`, the way it faces; `owner`, the number of its cube; `edge`, whether it is at the edge
    of a large face; `material`; `bone`; `openness`, from 0 to 1; and `darkening`, what the smudges leave
    of its light. Shadows are taken in `pose`.
    """

    def __init__(self, geometry, builder, faces, pose=None):
        self.texture_size = builder.texture_size
        model = Model(geometry)
        matrices = model.cube_matrices(pose)
        columns = {name: [] for name in ("pixel", "spot", "point", "normal", "owner", "edge")}
        for number, face, left, top, width, height in faces:
            cube, matrix = model.cubes[number], matrices[number]
            corners = cube.corners(face)
            across, down = np.meshgrid((np.arange(width) + 0.5) / width, (np.arange(height) + 0.5) / height)
            across, down = across.ravel(), down.ravel()
            spots = corners[1] + np.outer(across, corners[0] - corners[1]) + np.outer(down, corners[2] - corners[1])
            columns["pixel"].append(np.stack((left + across * width, top + down * height), axis=1).astype(int))
            columns["spot"].append(spots @ cube.matrix[:3, :3].T + cube.matrix[:3, 3])
            columns["point"].append(spots @ matrix[:3, :3].T + matrix[:3, 3])
            columns["normal"].append(np.tile(matrix[:3, :3] @ FACE_NORMALS[face], (len(spots), 1)))
            columns["owner"].append(np.full(len(spots), number))
            sizes = np.array(face_size(cube.size, face))
            border = np.minimum(np.minimum(across, 1 - across) * sizes[0], np.minimum(down, 1 - down) * sizes[1])
            columns["edge"].append((border < 0.5) & (sizes.min() > 2.2))
        for name, parts in columns.items():
            setattr(self, name, np.concatenate(parts))
        self.material = np.array([material for _, material in builder.materials])[self.owner]
        self.openness = openness(model, matrices, self.point, self.normal, self.owner)
        self.bone = np.array([bone for bone, _ in builder.materials])[self.owner]
        self.darkening = np.ones(len(self.owner))
        for bone, place, reach, strength, material in builder.smudges:
            away = np.linalg.norm(self.spot - place, axis=1)
            shade = 1 - strength * (1 - smoothstep(reach * 0.35, reach, away))
            touched = (self.bone == bone) & ((material is None) | (self.material == material))
            self.darkening = np.where(touched, self.darkening * shade, self.darkening)

    def image(self, color):
        """The texture, given the colour of each painted pixel."""
        image = np.zeros((self.texture_size, self.texture_size, 4), np.uint8)
        image[self.pixel[:, 1], self.pixel[:, 0], :3] = np.clip(np.round(color), 0, 255)
        image[self.pixel[:, 1], self.pixel[:, 0], 3] = 255
        return Image.fromarray(image)


# ---------------------------------------------------------------------------------------------
# Animation. Each one is a function of time and of its own length, sampled once a tick.

TICK = 0.05


def wave(turns, size=1.0):
    return size * math.sin(2 * math.pi * turns)


def keys(time, *points):
    """A value that moves smoothly from one (time, value) to the next."""
    times, values = zip(*points)
    if time <= times[0]:
        return values[0]
    for at in range(1, len(times)):
        if time < times[at]:
            return values[at - 1] + (values[at] - values[at - 1]) * float(smoothstep(times[at - 1], times[at], time))
    return values[-1]


def thinned(times, values):
    """Drops the keys that lie on the line between their neighbours."""
    kept = [0]
    for at in range(1, len(times) - 1):
        last = kept[-1]
        between = np.arange(last + 1, at + 1)
        share = ((between - last) / (at + 1 - last))[:, None]
        if np.abs(values[last] + (values[at + 1] - values[last]) * share - values[between]).max() > 0.05:
            kept.append(at)
    return [*kept, len(times) - 1]


def animate(cycles):
    """The animations of a file, from a map of name to (function, length in seconds, whether it loops, bones).

    The function gives a pose for a time and the length. The pose has a method `channels` that gives,
    for the bones asked for, a map of bone to its "rotation", "position" and "scale".
    """
    animations = {}
    for name, (function, length, loops, bones) in cycles.items():
        times = [round(at * TICK, 2) for at in range(round(length / TICK) + 1)]
        poses = [function(time, length).channels(bones) for time in times]
        animation = {"loop": loops, "animation_length": length, "bones": {}}
        for bone in bones:
            channels = {}
            for channel in poses[0][bone]:
                values = np.array([pose[bone][channel] for pose in poses], float)
                if channel == "scale":
                    # Scales change far less than angles do, so none of their keys are dropped.
                    kept = range(len(times))
                else:
                    # So that no angle goes the long way round from one key to the next.
                    values = np.unwrap(values, period=360, axis=0) if channel == "rotation" else values
                    kept = thinned(times, values)
                channels[channel] = {str(times[at]): rounded(values[at]) for at in kept}
            animation["bones"][bone] = channels
        animations[name] = animation
    return {"format_version": "1.8.0", "animations": animations}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(data, indent="\t")
    # Keeps each short list of numbers on one line.
    lines = []
    for line in text.split("\n"):
        if lines and lines[-1].endswith("[") and line.strip()[:1] in "-0123456789":
            lines[-1] += line.strip()
        elif lines and lines[-1].endswith(",") and lines[-1].strip()[:1] not in "{}]" and "[" in lines[-1] \
                and "]" not in lines[-1]:
            lines[-1] += " " + line.strip()
        elif lines and "[" in lines[-1] and "]" not in lines[-1] and line.strip() in ("]", "],") \
                and not lines[-1].endswith("["):
            lines[-1] += line.strip()
        else:
            lines.append(line)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
