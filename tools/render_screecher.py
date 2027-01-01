#!/usr/bin/env python3
"""Draws the screecher for approval, from the same model, animation and texture files that the
game loads. Needs numpy and Pillow.

Run from anywhere, after tools/make_screecher_assets.py. It overwrites the pictures in
docs/art/screecher. The figure beside it is as tall as a player.
"""

import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

from geckolib_model import FACE_CORNERS, FACE_NORMALS, Model, load_animations, pose_at

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/eldritchhorror"
OUT = ROOT / "docs/art/screecher"

MODEL = Model.load(ASSETS / "geckolib/models/entity/screecher.geo.json")
ANIMATIONS = load_animations(ASSETS / "geckolib/animations/entity/screecher.animation.json")
IN_GAME = ASSETS / "textures/entity/screecher.png"
VARIANTS = {path.stem: path for path in sorted((OUT / "textures").glob("*.png"))}

# The two lights that the game shines on creatures, and how bright everything is without them.
LIGHTS = [np.array(light) / np.linalg.norm(light) for light in ((0.2, 1, -0.7), (-0.2, 1, 0.7))]
AMBIENT, DIFFUSE = 0.4, 0.6

FIELD_OF_VIEW = math.radians(24)
SMOOTHING = 2
DAYLIGHT = {"sky": ((66, 70, 78), (112, 116, 122)), "ground": (84, 87, 92), "light": (1, 1, 1)}
NIGHT = {"sky": ((8, 10, 18), (26, 31, 44)), "ground": (20, 26, 25), "light": (0.56, 0.62, 0.8)}

# The parts of the figure for scale: low corner, size and colour.
PLAYER = (((-4, 0, -2), (8, 12, 4), (58, 62, 108)), ((-4, 12, -2), (8, 12, 4), (52, 116, 116)),
          ((-8, 12, -2), (4, 12, 4), (164, 122, 100)), ((4, 12, -2), (4, 12, 4), (164, 122, 100)),
          ((-4, 24, -4), (8, 8, 8), (172, 130, 108)))


def load_texture(path):
    return np.asarray(Image.open(path).convert("RGBA"), float)


def creature_faces(texture, pose):
    """The faces of the posed model, each as (corners, normal, texture corners, texture)."""
    faces = []
    for cube, matrix in zip(MODEL.cubes, MODEL.cube_matrices(pose)):
        # A bone that is scaled bends normals, so they are turned the other way about.
        turn = np.linalg.inv(matrix[:3, :3]).T
        for face in FACE_CORNERS:
            (u, v), (width, height) = cube.uv[face]["uv"], cube.uv[face]["uv_size"]
            corners = cube.corners(face) @ matrix[:3, :3].T + matrix[:3, 3]
            normal = turn @ FACE_NORMALS[face]
            around = np.array(((u + width, v), (u, v), (u, v + height), (u + width, v + height)), float)
            faces.append((corners, normal / np.linalg.norm(normal), around, texture))
    return faces


def player_faces(place):
    faces = []
    for low, size, color in PLAYER:
        for face, corners in FACE_CORNERS.items():
            points = np.array(low, float) + np.array(size) * np.array(corners) + place
            faces.append((points, np.array(FACE_NORMALS[face], float), np.zeros((4, 2)),
                          np.array([[(*color, 255)]], float)))
    return faces


class Camera:
    """Looks at a point from a bearing: 0 is from in front, and 90 from the creature's left."""

    def __init__(self, width, height, bearing, tilt, target, tall):
        bearing, tilt = math.radians(bearing), math.radians(tilt)
        towards = np.array((-math.sin(bearing) * math.cos(tilt), math.sin(tilt), -math.cos(bearing) * math.cos(tilt)))
        self.size = np.array((width, height))
        self.zoom = height / 2 / math.tan(FIELD_OF_VIEW / 2)
        self.place = np.array(target, float) + towards * (tall / 2 / math.tan(FIELD_OF_VIEW / 2))
        ahead = -towards
        right = np.cross(ahead, (0, 1, 0))
        right /= np.linalg.norm(right)
        self.axes = np.stack((right, np.cross(right, ahead), ahead))

    def project(self, points):
        """The place on the picture of each point, and how far off it is."""
        seen = (points - self.place) @ self.axes.T
        flat = seen[:, :2] / seen[:, 2:] * self.zoom * (1, -1) + self.size / 2
        return flat, seen[:, 2]

    def rays(self):
        x, y = np.meshgrid(np.arange(self.size[0]) + 0.5, np.arange(self.size[1]) + 0.5)
        flat = np.stack(((x - self.size[0] / 2) / self.zoom, (self.size[1] / 2 - y) / self.zoom, np.ones_like(x)), -1)
        return flat @ self.axes


def triangle(image, depths, flat, away, around, texture, light):
    """Draws a triangle, as the game does: the nearest texture pixel, without any smoothing."""
    low = np.maximum(np.floor(flat.min(axis=0)).astype(int), 0)
    high = np.minimum(np.ceil(flat.max(axis=0)).astype(int) + 1, (image.shape[1], image.shape[0]))
    (ax, ay), (bx, by), (cx, cy) = flat
    area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
    if (high <= low).any() or abs(area) < 1e-9:
        return
    x, y = np.meshgrid(np.arange(low[0], high[0]) + 0.5, np.arange(low[1], high[1]) + 0.5)
    second = ((x - ax) * (cy - ay) - (y - ay) * (cx - ax)) / area
    third = ((bx - ax) * (y - ay) - (by - ay) * (x - ax)) / area
    shares = np.stack((1 - second - third, second, third), axis=-1)
    window = (slice(low[1], high[1]), slice(low[0], high[0]))
    closeness = shares @ (1 / away)
    drawn = (shares >= -1e-9).all(axis=-1) & (closeness > depths[window])
    if not drawn.any():
        return
    spots = (shares[drawn] @ (around / away[:, None])) / closeness[drawn][:, None]
    columns = np.clip(np.floor(spots[:, 0] + 1e-6).astype(int), 0, texture.shape[1] - 1)
    rows = np.clip(np.floor(spots[:, 1] + 1e-6).astype(int), 0, texture.shape[0] - 1)
    image[window][drawn] = texture[rows, columns, :3] * light
    depths[window][drawn] = closeness[drawn]


def background(camera, faces, scene):
    """The sky, and a ground with the shadow of everything that stands on it."""
    rays = camera.rays()
    height = np.linspace(0, 1, camera.size[1])[:, None, None]
    image = np.broadcast_to(np.array(scene["sky"][0]) * (1 - height) + np.array(scene["sky"][1]) * height,
                            (camera.size[1], camera.size[0], 3)).copy()
    span, grain = 320, 4
    mask = Image.new("L", (span * grain // 2, span * grain // 2))
    drawing = ImageDraw.Draw(mask)
    for corners, *_ in faces:
        fallen = corners[:, [0, 2]] + corners[:, 1:2] * (0.25, 0.2)
        drawing.polygon([tuple(point) for point in (fallen + span / 2) * grain / 2], fill=255)
    shade = np.asarray(mask.filter(ImageFilter.GaussianBlur(3)), float) / 255
    down = rays[..., 1] < -1e-6
    far = np.where(down, -camera.place[1] / np.where(down, rays[..., 1], -1), 0)
    spots = camera.place[[0, 2]] + rays[..., [0, 2]] * far[..., None]
    away = np.linalg.norm(spots, axis=-1)
    cells = np.clip(((spots + span / 2) * grain / 2).astype(int), 0, shade.shape[0] - 1)
    # Squares of one block each.
    checks = 1 + 0.045 * (np.floor(spots / 16).sum(axis=-1) % 2 * 2 - 1)
    ground = np.array(scene["ground"]) * (checks * (1 - 0.55 * shade[cells[..., 1], cells[..., 0]]))[..., None]
    fade = (np.clip(1.5 - away / 260, 0, 1) * down)[..., None]
    return image * (1 - fade) + ground * fade


def draw(texture, pose=None, bearing=35, tilt=6, size=(900, 1400), target=(0, 40, -4), tall=96, player=None,
         scene=DAYLIGHT):
    camera = Camera(size[0] * SMOOTHING, size[1] * SMOOTHING, bearing, tilt, target, tall)
    faces = creature_faces(texture, pose)
    if player is not None:
        faces += player_faces(np.array(player, float))
    image = background(camera, faces, scene)
    depths = np.zeros(image.shape[:2])
    for corners, normal, around, pixels in faces:
        if normal @ (camera.place - corners[0]) <= 0:
            continue
        light = min(1, AMBIENT + DIFFUSE * sum(max(0, normal @ lamp) for lamp in LIGHTS)) * np.array(scene["light"])
        flat, away = camera.project(corners)
        for three in ((0, 1, 2), (0, 2, 3)):
            triangle(image, depths, flat[list(three)], away[list(three)], around[list(three)], pixels, light)
    picture = Image.fromarray(np.clip(image, 0, 255).astype(np.uint8))
    return picture.resize(size, Image.Resampling.LANCZOS)


def sheet(pictures, name):
    """Puts pictures with their captions side by side in one file."""
    height = pictures[0][1].height
    result = Image.new("RGB", (sum(picture.width for _, picture in pictures), height))
    drawing = ImageDraw.Draw(result)
    font = ImageFont.load_default(34)
    x = 0
    for caption, picture in pictures:
        result.paste(picture, (x, 0))
        drawing.text((x + 24, 20), caption, font=font, fill=(236, 236, 236), stroke_width=2, stroke_fill=(20, 20, 24))
        x += picture.width
    result.save(OUT / name, optimize=True)
    print(OUT / name)


def moment(name, seconds):
    return pose_at(ANIMATIONS[name], seconds)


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
    sheet([("head, at rest", draw(texture, still, 32, 4, (1000, 1000), (0, 74, -16), 30)),
           ("head, screeching", draw(texture, moment("screech", 0.9), 18, 0, (1000, 1000), (0, 76, 2), 44))],
          "head.png")
    sheet([("", draw(texture, moment("run", 0.05), 28, -1, (1600, 1000), (8, 34, -10), 92, (40, 0, -30), NIGHT))],
          "night.png")


if __name__ == "__main__":
    main()
