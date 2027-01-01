"""Reads GeckoLib model and animation files, and poses them the way GeckoLib 5.6 does.

Shared by the scripts that make a creature's files and that draw pictures of it. Needs numpy.

The files have +X to the creature's left and -Z to its front. GeckoLib turns X around when it
loads them, so everything that comes out of here has +X to its right instead. Lengths stay in
model units, 16 to a block.
"""

import json

import numpy as np

# For each face, the corners of the cube in the order in which the texture's top right, top left,
# bottom left and bottom right go on it. 0 is the low end of the axis and 1 the high end.
FACE_CORNERS = {
    "west": ((0, 1, 1), (0, 1, 0), (0, 0, 0), (0, 0, 1)),
    "east": ((1, 1, 0), (1, 1, 1), (1, 0, 1), (1, 0, 0)),
    "north": ((0, 1, 0), (1, 1, 0), (1, 0, 0), (0, 0, 0)),
    "south": ((1, 1, 1), (0, 1, 1), (0, 0, 1), (1, 0, 1)),
    "up": ((0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)),
    "down": ((0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)),
}
FACE_NORMALS = {
    "west": (-1, 0, 0), "east": (1, 0, 0), "north": (0, 0, -1),
    "south": (0, 0, 1), "up": (0, 1, 0), "down": (0, -1, 0),
}


def face_size(size, face):
    """The width and height of a face of a cube of this size, as the texture sees it."""
    x, y, z = size
    return {"west": (z, y), "east": (z, y), "north": (x, y), "south": (x, y), "up": (x, z), "down": (x, z)}[face]


def _shift(offset):
    matrix = np.eye(4)
    matrix[:3, 3] = offset
    return matrix


def rotation_matrix(degrees):
    """A turn by a rotation as the files give it, around X first, then Y, then Z."""
    x, y, z = np.radians(degrees) * (-1, -1, 1)
    cx, sx, cy, sy, cz, sz = np.cos(x), np.sin(x), np.cos(y), np.sin(y), np.cos(z), np.sin(z)
    matrix = np.eye(4)
    matrix[:3, :3] = (np.array(((cz, -sz, 0), (sz, cz, 0), (0, 0, 1)))
                      @ np.array(((cy, 0, sy), (0, 1, 0), (-sy, 0, cy)))
                      @ np.array(((1, 0, 0), (0, cx, -sx), (0, sx, cx))))
    return matrix


def _around(pivot, matrix):
    pivot = np.array(pivot, float) * (-1, 1, 1)
    return _shift(pivot) @ matrix @ _shift(-pivot)


class Cube:
    """A cube of the model. `low` and `size` are in its bone's space, before its own rotation."""

    def __init__(self, bone, data):
        self.bone = bone
        self.size = np.array(data["size"], float)
        x, y, z = data["origin"]
        self.low = np.array((-(x + self.size[0]), y, z), float)
        self.uv = data["uv"]
        self.matrix = _around(data.get("pivot", (0, 0, 0)), rotation_matrix(data.get("rotation", (0, 0, 0))))

    def corners(self, face):
        return self.low + self.size * np.array(FACE_CORNERS[face])


class Model:
    def __init__(self, geometry):
        definition = geometry["minecraft:geometry"][0]
        self.texture_size = (definition["description"]["texture_width"], definition["description"]["texture_height"])
        self.bones = {bone["name"]: bone for bone in definition["bones"]}
        self.cubes = [Cube(name, cube) for name, bone in self.bones.items() for cube in bone.get("cubes", ())]

    @classmethod
    def load(cls, path):
        with open(path, encoding="utf-8") as file:
            return cls(json.load(file))

    def bone_matrices(self, pose=None):
        """Where each bone goes in a pose, a map of bone to its "rotation", "position" and "scale"."""
        pose = pose or {}
        matrices = {}

        def place(name):
            if name not in matrices:
                bone = self.bones[name]
                change = pose.get(name, {})
                turn = np.array(bone.get("rotation", (0, 0, 0)), float) + change.get("rotation", (0, 0, 0))
                scale = np.diag((*change.get("scale", (1, 1, 1)), 1)).astype(float)
                parent = place(bone["parent"]) if "parent" in bone else np.eye(4)
                offset = np.array(change.get("position", (0, 0, 0)), float) * (-1, 1, 1)
                matrices[name] = parent @ _shift(offset) @ _around(bone["pivot"], rotation_matrix(turn) @ scale)
            return matrices[name]

        for bone_name in self.bones:
            place(bone_name)
        return matrices

    def cube_matrices(self, pose=None):
        """Where each cube goes in a pose, in the order of `cubes`."""
        bones = self.bone_matrices(pose)
        return [bones[cube.bone] @ cube.matrix for cube in self.cubes]


def load_animations(path):
    with open(path, encoding="utf-8") as file:
        return json.load(file)["animations"]


def pose_at(animation, seconds):
    """The pose at a moment of an animation that has only plain numbers and straight lines between its keys."""
    if animation.get("loop"):
        seconds %= animation["animation_length"]
    pose = {}
    for bone, channels in animation["bones"].items():
        pose[bone] = {}
        for channel, keys in channels.items():
            if isinstance(keys, list):
                pose[bone][channel] = keys
                continue
            times = [float(time) for time in keys]
            values = np.array(list(keys.values()), float)
            pose[bone][channel] = [np.interp(seconds, times, values[:, axis]) for axis in range(3)]
    return pose
