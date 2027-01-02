#!/usr/bin/env python3
"""Draws a creature for approval, from the same model, animation and texture files that the game
loads. Needs numpy and Pillow.

    python3 tools/render_creature.py stranger
    python3 tools/render_creature.py night_gaunt
    python3 tools/render_creature.py deep_one
    python3 tools/render_creature.py kraken

Run from anywhere, after the script that makes the creature's files. It overwrites the pictures in
docs/art/<creature>. tools/render_screecher.py draws the screecher with what is here.

Places are in model units, 16 to a block. A creature stands at the origin and faces -Z unless told
otherwise, with +X to its right.
"""

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

from creature_assets import lattice
from geckolib_model import FACE_CORNERS, FACE_NORMALS, Model, face_size, load_animations, pose_at

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/eldritchhorror"
ART = ROOT / "docs/art"

# The two lights that the game shines on creatures, and how bright everything is without them.
LIGHTS = [np.array(light) / np.linalg.norm(light) for light in ((0.2, 1, -0.7), (-0.2, 1, 0.7))]
AMBIENT, DIFFUSE = 0.4, 0.6

FIELD_OF_VIEW = math.radians(24)
SMOOTHING = 2
# Whatever is nearer than this to the camera is left out, in model units.
WIDEST_PAGE = 1600
NEAREST = 1
DAYLIGHT = {"sky": ((66, 70, 78), (112, 116, 122)), "ground": (84, 87, 92), "light": (1, 1, 1)}
NIGHT = {"sky": ((8, 10, 18), (26, 31, 44)), "ground": (20, 26, 25), "light": (0.56, 0.62, 0.8)}

# The parts of the figure for scale: low corner, size and colour.
PLAYER = (((-4, 0, -2), (8, 12, 4), (58, 62, 108)), ((-4, 12, -2), (8, 12, 4), (52, 116, 116)),
          ((-8, 12, -2), (4, 12, 4), (164, 122, 100)), ((4, 12, -2), (4, 12, 4), (164, 122, 100)),
          ((-4, 24, -4), (8, 8, 8), (172, 130, 108)))
# The game draws a player this much smaller than its model.
PLAYER_SCALE = 0.9375


def load_texture(path):
    return np.asarray(Image.open(path).convert("RGBA"), float)


def _turn(bearing):
    angle = math.radians(bearing)
    return np.array(((math.cos(angle), 0, math.sin(angle), 0), (0, 1, 0, 0),
                     (-math.sin(angle), 0, math.cos(angle), 0), (0, 0, 0, 1)))


def creature_faces(model, texture, pose=None, place=(0, 0, 0), bearing=0):
    """The faces of the posed model, each as (corners, normal, texture corners, texture).

    It stands at `place`, and is turned to face that bearing.
    """
    turned = _turn(bearing)
    turned[:3, 3] = place
    faces = []
    for cube, matrix in zip(model.cubes, model.cube_matrices(pose)):
        matrix = turned @ matrix
        # A bone that is scaled to nothing is how an animation hides it.
        if abs(np.linalg.det(matrix[:3, :3])) < 1e-9:
            continue
        # A bone that is scaled bends normals, so they are turned the other way about.
        turn = np.linalg.inv(matrix[:3, :3]).T
        # A flat cube may have only one side.
        for face in cube.uv:
            (u, v), (width, height) = cube.uv[face]["uv"], cube.uv[face]["uv_size"]
            corners = cube.corners(face) @ matrix[:3, :3].T + matrix[:3, 3]
            normal = turn @ FACE_NORMALS[face]
            around = np.array(((u + width, v), (u, v), (u, v + height), (u + width, v + height)), float)
            faces.append((corners, normal / np.linalg.norm(normal), around, texture))
    return faces


def player_faces(place, scale=1):
    """A plain figure of a player's model, for scale. With PLAYER_SCALE it is as tall as the game draws one."""
    faces = []
    for low, size, color in PLAYER:
        for face, corners in FACE_CORNERS.items():
            points = (np.array(low, float) + np.array(size) * np.array(corners)) * scale + place
            faces.append((points, np.array(FACE_NORMALS[face], float), np.zeros((4, 2)),
                          np.array([[(*color, 255)]], float)))
    return faces


class Camera:
    """Looks at a point from a bearing: 0 is from in front, and 90 from the creature's left.

    `tall` is how much height the picture shows there. From a given distance the view narrows to fit that.
    """

    def __init__(self, width, height, bearing, tilt, target, tall, distance=None):
        bearing, tilt = math.radians(bearing), math.radians(tilt)
        towards = np.array((-math.sin(bearing) * math.cos(tilt), math.sin(tilt), -math.cos(bearing) * math.cos(tilt)))
        self.size = np.array((width, height))
        spread = tall / 2 / distance if distance else math.tan(FIELD_OF_VIEW / 2)
        self.zoom = height / 2 / spread
        self.place = np.array(target, float) + towards * (tall / 2 / spread)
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
    pixels = texture[rows, columns]
    # A clear pixel is not there at all, and hides nothing.
    there = pixels[:, 3] > 0
    drawn[drawn], pixels = there, pixels[there]
    if (pixels[:, 3] == 255).all():
        image[window][drawn] = pixels[:, :3] * light
        depths[window][drawn] = closeness[drawn]
    else:
        # Glass: what is behind it has been drawn already, and nothing comes after it but more glass.
        share = pixels[:, 3:] / 255
        image[window][drawn] = image[window][drawn] * (1 - share) + pixels[:, :3] * light * share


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


def draw(faces, bearing=35, tilt=6, size=(900, 1400), target=(0, 40, -4), tall=96, distance=None, scene=DAYLIGHT):
    """Draws faces as `creature_faces` gives them. Those that can be seen through must come last."""
    camera = Camera(size[0] * SMOOTHING, size[1] * SMOOTHING, bearing, tilt, target, tall, distance)
    image = background(camera, faces, scene)
    depths = np.zeros(image.shape[:2])
    for corners, normal, around, pixels in faces:
        if normal @ (camera.place - corners[0]) <= 0:
            continue
        light = min(1, AMBIENT + DIFFUSE * sum(max(0, normal @ lamp) for lamp in LIGHTS)) * np.array(scene["light"])
        flat, away = camera.project(corners)
        if away.min() < NEAREST:
            continue
        for three in ((0, 1, 2), (0, 2, 3)):
            triangle(image, depths, flat[list(three)], away[list(three)], around[list(three)], pixels, light)
    picture = Image.fromarray(np.clip(image, 0, 255).astype(np.uint8))
    return picture.resize(size, Image.Resampling.LANCZOS)


def sheet(pictures, path, gap=0):
    """Puts pictures with their captions side by side in one file, this many pixels apart."""
    height = pictures[0][1].height
    result = Image.new("RGB", (sum(picture.width + gap for _, picture in pictures) - gap, height))
    drawing = ImageDraw.Draw(result)
    font = ImageFont.load_default(34)
    x = 0
    for caption, picture in pictures:
        result.paste(picture, (x, 0))
        drawing.text((x + 24, 20), caption, font=font, fill=(236, 236, 236), stroke_width=2, stroke_fill=(20, 20, 24))
        x += picture.width + gap
    path.parent.mkdir(parents=True, exist_ok=True)
    result.save(path, optimize=True)
    print(path)


def page(pictures, path, across=None, every_color=False):
    """As a sheet with so many pictures in a row, no wider than a page shows, in a file as small as does not show.

    Few colours make it small, but those that little of the picture has are lost, unless `every_color` is kept.
    """
    across = across or len(pictures)
    share = min(1, WIDEST_PAGE / (across * pictures[0][1].width))
    wide, high = (round(side * share) for side in pictures[0][1].size)
    result = Image.new("RGB", (across * wide, math.ceil(len(pictures) / across) * high))
    drawing = ImageDraw.Draw(result)
    font = ImageFont.load_default(22)
    for at, (caption, picture) in enumerate(pictures):
        x, y = at % across * wide, at // across * high
        result.paste(picture.resize((wide, high), Image.Resampling.LANCZOS), (x, y))
        drawing.text((x + 14, y + 12), caption, font=font, fill=(236, 236, 236), stroke_width=2, stroke_fill=(20, 20, 24))
    path.parent.mkdir(parents=True, exist_ok=True)
    (result if every_color else result.quantize(256, dither=Image.Dither.NONE)).save(path, optimize=True)
    print(path)


# ---------------------------------------------------------------------------------------------
# Blocks to stand creatures behind. Their textures are made up here, and are not the game's.

BLOCK = 16


def grain(name, color, spread, streaks):
    """A 16 by 16 texture of a colour with random light and dark, in streaks if wanted: "across" or "down"."""
    y, x = np.mgrid[0:BLOCK, 0:BLOCK]
    seed = sum(name.encode())
    fine = lattice(np.stack((x, y), axis=-1), seed)
    if streaks:
        line, along = (y, x) if streaks == "across" else (x, y)
        fine = (fine + 2 * lattice(np.stack((line, (along + 5 * line) // 7), axis=-1), seed + 1)) / 3
    shade = 1 + spread * (fine - 0.5)
    if streaks == "across":
        shade *= np.where(y % 4 == 3, 0.72, 1)
    return np.dstack((np.array(color) * shade[..., None], np.full((BLOCK, BLOCK), 255.0)))


BARK = grain("bark", (92, 70, 46), 0.9, "down")
PLANKS = grain("planks", (150, 112, 66), 0.35, "across")


def glass():
    texture = np.zeros((BLOCK, BLOCK, 4))
    texture[...] = (150, 180, 200, 16)
    texture[[0, -1], :] = texture[:, [0, -1]] = (176, 196, 204, 255)
    for at in range(3, 7):
        texture[9 - at, at] = (220, 235, 240, 110)
    return texture


def box_faces(low, size, texture, light=1.0):
    """A box with the texture once on every 16 units of it. Each block of it is a face of its own."""
    texture = texture * (light, light, light, 1)
    faces = []
    for face, corners in FACE_CORNERS.items():
        width, height = face_size(size, face)
        top_right, top_left, low_left, _ = np.array(low, float) + np.array(size, float) * np.array(corners)
        across, down = (top_right - top_left) / width, (low_left - top_left) / height
        for y in range(0, math.ceil(height), BLOCK):
            for x in range(0, math.ceil(width), BLOCK):
                right, bottom = min(x + BLOCK, width), min(y + BLOCK, height)
                around = np.array(((right, y), (x, y), (x, bottom), (right, bottom)), float)
                places = np.array([top_left + across * u + down * v for u, v in around])
                faces.append((places, np.array(FACE_NORMALS[face], float), around - (x, y), texture))
    return faces


# ---------------------------------------------------------------------------------------------
# The stranger.

STRANGER_FORMS = {"hat_and_coat": "hat and coat", "almost_villager": "almost a villager", "mourner": "the Mourner",
                  "branch_crown": "Branch Crown", "stitched_hide": "Stitched Hide"}
TALL_FORMS = ("mourner", "branch_crown", "stitched_hide")
DUSK = {"sky": ((38, 44, 62), (92, 96, 108)), "ground": (48, 54, 56), "light": (1, 1, 1)}
MOONLIT = (0.5, 0.56, 0.7)


def stranger():
    out = ART / "stranger"
    models = {form: Model.load(ASSETS / f"geckolib/models/entity/stranger_{form}.geo.json") for form in STRANGER_FORMS}
    textures = {form: load_texture(ASSETS / f"textures/entity/stranger_{form}.png") for form in STRANGER_FORMS}
    animations = load_animations(ASSETS / "geckolib/animations/entity/stranger.animation.json")

    def figure(form, animation="idle", seconds=0.0, tint=(1, 1, 1), **where):
        return creature_faces(models[form], textures[form] * (*tint, 1), pose_at(animations[animation], seconds), **where)

    # To its right is to the left of whoever looks at it.
    faces = player_faces((52, 0, 0), PLAYER_SCALE)
    for form, x in zip(STRANGER_FORMS, (31, 10, -11, -32, -53)):
        faces += figure(form, place=(x, 0, 0), bearing=18)
    page([("a player's height, then: " + ", ".join(STRANGER_FORMS.values()),
           draw(faces, 0, 4, (2600, 1300), (0, 24, 0), 62))], out / "forms.png", every_color=True)

    for form, caption in STRANGER_FORMS.items():
        tall = 62 if form in TALL_FORMS else 42
        view = {"size": (760, 1300), "target": (0, tall * 0.44, 0), "tall": tall, "tilt": 4}
        page([(f"{caption}: front", draw(figure(form), 0, **view)), ("its left side", draw(figure(form), 90, **view)),
              ("back", draw(figure(form), 180, **view)), ("three-quarter", draw(figure(form), 35, **view))],
             out / f"views-{form.replace('_', '-')}.png", every_color=True)

    page([(caption, draw(figure(form), 20, 0, (900, 900), (0, 42 if form in TALL_FORMS else 25, 0), 18))
          for form, caption in STRANGER_FORMS.items()], out / "heads.png", 3, True)

    # It stands one block behind the trunk's middle, with its own middle just past the trunk's edge.
    trunk = box_faces((-8, 0, -24), (16, 96, 16), BARK)
    page([(f"{caption}, 30 blocks away, zoomed in",
           draw(trunk + figure(form, place=(x, 0, 0)), 0, 1.5, (900, 1200), (x / 2, 27, 0), 62, 30 * BLOCK))
          for (form, caption), x in zip(STRANGER_FORMS.items(), (8.8, -8.8, 8.8, -8.8, 8.8))], out / "peeking.png", 3, True)

    page([(f"{caption}, slipping away to its left", draw(figure(form, "slip", 0.6), 0, 3, (900, 1200), (0, 25, 0), 60))
          for form, caption in STRANGER_FORMS.items()], out / "slip.png", 3, True)

    page([(caption, draw(room(figure(form, tint=MOONLIT)), bearing, 0, (1000, 860), (0, 31, -16), 54, 5 * BLOCK,
                         scene=DUSK))
          for (form, caption), bearing in zip(STRANGER_FORMS.items(), (-8, 8, -8, 8, -8))], out / "at-the-window.png", 3, True)


def room(figure):
    """The figure outside the middle of a window three blocks wide and two high, seen from inside a room of planks."""
    left, right, top, wall = -6.5 * BLOCK, 6.5 * BLOCK, 4 * BLOCK, -1.5 * BLOCK
    edge = 1.5 * BLOCK
    dim = 0.55
    pane = -1 * BLOCK
    faces = [*figure]
    faces += box_faces((left, 0, wall), (right - left, BLOCK, BLOCK), PLANKS, dim)
    faces += box_faces((left, 3 * BLOCK, wall), (right - left, BLOCK, BLOCK), PLANKS, dim)
    for low, high in ((left, -edge), (edge, right)):
        faces += box_faces((low, BLOCK, wall), (high - low, 2 * BLOCK, BLOCK), PLANKS, dim)
    for height in (-BLOCK, top):
        faces += box_faces((left, height, wall - 10 * BLOCK), (right - left, BLOCK, 10 * BLOCK), PLANKS, dim * 0.8)
    return faces + box_faces((-edge, BLOCK, pane), (2 * edge, 2 * BLOCK, 0.01), glass())


# ---------------------------------------------------------------------------------------------
# The night-gaunt.

NIGHT_GAUNT_VARIANTS = ("oil-black", "deep-blue", "ash-grey")
# A clear night as the game shows it, and about the light that the night-gaunt's renderer then draws it in.
DEEP_NIGHT = {"sky": ((4, 5, 10), (14, 17, 28)), "ground": (9, 12, 10), "light": (0.62, 0.57, 0.62)}
# How far below the night-gaunt's own feet those of the player are whom it carries: see ModEntities.
CARRIED_BELOW = 1.6 * BLOCK


def night_gaunt():
    out = ART / "night-gaunt"
    model = Model.load(ASSETS / "geckolib/models/entity/night_gaunt.geo.json")
    textures = {name: load_texture(out / f"textures/{name}.png") for name in NIGHT_GAUNT_VARIANTS}
    in_game = load_texture(ASSETS / "textures/entity/night_gaunt.png")
    animations = load_animations(ASSETS / "geckolib/animations/entity/night_gaunt.animation.json")

    def figure(animation="fly", seconds=0.2, texture=in_game, **where):
        return creature_faces(model, texture, pose_at(animations[animation], seconds), **where)

    def carrying(seconds, height=37):
        return (figure("carry", seconds, place=(0, height, 0))
                + player_faces((0, height - CARRIED_BELOW, 0), PLAYER_SCALE))

    for name, texture in textures.items():
        faces = figure(texture=texture, place=(0, 10, 0))
        view = {"size": (1100, 1100), "target": (0, 31, 0), "tall": 76, "tilt": 3}
        sheet([("front, with a player's height", draw(faces + player_faces((26, 0, -14), PLAYER_SCALE), 0, **view)),
               ("its left side", draw(faces, 90, **view)),
               ("three-quarter", draw(faces, 35, **view))], out / f"views-{name}.png")
    sheet([(name, draw(figure(texture=texture, place=(0, 10, 0)), 28, 3, (1000, 1000), (0, 32, 0), 74))
           for name, texture in textures.items()], out / "variants.png")

    view = {"size": (1100, 1200), "target": (0, 38, 2), "tall": 84, "tilt": 3}
    sheet([("carrying a player: front", draw(carrying(0.9), 0, **view)),
           ("its left side", draw(carrying(0.2), 90, **view)),
           ("three-quarter", draw(carrying(0.2), 35, **view))], out / "pose-carry.png")
    sheet([("the hands on the player's shoulders", draw(carrying(0.9), 35, 8, (1000, 900), (0, 33, 0), 30)),
           ("from behind", draw(carrying(0.9), 150, 12, (1000, 900), (0, 33, 0), 30))], out / "carry-hands.png")
    sheet([("swooping", draw(figure("swoop", place=(0, 8, 0)), 35, 3, (1100, 1100), (0, 32, 0), 76)),
           ("from the front", draw(figure("swoop", place=(0, 8, 0)), 0, 3, (1100, 1100), (0, 32, 0), 76))],
          out / "pose-swoop.png")
    sheet([("the head", draw(figure(place=(0, 10, 0)), 25, 0, (1000, 1000), (0, 43, -12), 32)),
           ("from straight in front", draw(figure(place=(0, 10, 0)), 0, 0, (1000, 1000), (0, 43, -12), 32))],
          out / "head.png")

    far = {"size": (1000, 700), "target": (0, 88, 0), "tall": 96, "distance": 20 * BLOCK, "scene": DEEP_NIGHT}
    sheet([(caption, draw(figure(seconds=seconds, place=(0, 70, 0), bearing=bearing), 0, -10, **far))
           for caption, seconds, bearing in (("20 blocks away, by night", 0.3, 20), ("coming straight on", 1.4, 0),
                                             ("passing by", 0.8, -50))], out / "night.png")


# ---------------------------------------------------------------------------------------------
# The Deep One.

DEEP_ONE_VARIANTS = ("grey-green", "pale-belly", "dark-brine")
SAND = grain("sand", (196, 182, 136), 0.16, None)
# What lies under the sea in the night picture, and the surface over it, which hides most of that.
SEA_BED = grain("sea bed", (92, 96, 84), 0.3, None)
MOONLIT_SEA = {"sky": ((5, 7, 14), (22, 29, 44)), "ground": (11, 19, 32), "light": (0.5, 0.56, 0.72)}
UNDER_WATER = {"sky": ((34, 78, 104), (12, 34, 56)), "ground": (26, 50, 58), "light": (0.72, 0.95, 1)}


def water():
    """One block of the water's surface, with low streaks of light on it."""
    y, x = np.mgrid[0:BLOCK, 0:BLOCK]
    streaks = lattice(np.stack((y, (x + 3 * y) // 6), axis=-1), 77)
    texture = np.zeros((BLOCK, BLOCK, 4))
    texture[..., :3] = np.array((26, 48, 84)) * (0.8 + 0.5 * streaks[..., None])
    texture[..., 3] = 205
    return texture


def shore():
    """Sand up to z = 0, just above a sea that lies at a height of 0 and gets deeper by steps. The water comes last."""
    wide, out = 14 * BLOCK, 9 * BLOCK
    land = box_faces((-wide, 2 - BLOCK, -14 * BLOCK), (2 * wide, BLOCK, 14 * BLOCK), SAND)
    for z, depth in ((0, 1), (2, 2), (4, 3)):
        land += box_faces((-wide, 2 - (depth + 1) * BLOCK, z * BLOCK), (2 * wide, BLOCK, out - z * BLOCK), SEA_BED)
    return land, box_faces((-wide, -0.02, 0), (2 * wide, 0.02, out), water())


def deep_one():
    out = ART / "deep-one"
    model = Model.load(ASSETS / "geckolib/models/entity/deep_one.geo.json")
    textures = {name: load_texture(ASSETS / f"textures/entity/deep_one_{name.replace('-', '_')}.png")
                for name in DEEP_ONE_VARIANTS}
    animations = load_animations(ASSETS / "geckolib/animations/entity/deep_one.animation.json")

    def figure(animation="idle", seconds=0.0, variant=DEEP_ONE_VARIANTS[0], over=None, **where):
        """`over` is an attack this many seconds in, on top of the animation."""
        pose = pose_at(animations[animation], seconds)
        if over is not None:
            pose |= pose_at(animations["attack"], over)
        return creature_faces(model, textures[variant], pose, **where)

    for name in DEEP_ONE_VARIANTS:
        faces = figure(variant=name)
        view = {"size": (860, 1200), "target": (0, 16.5, 0), "tall": 38, "tilt": 4}
        page([(f"{name}: front", draw(faces, 0, **view)), ("its left side", draw(faces, 90, **view)),
               ("back", draw(faces, 180, **view)), ("three-quarter", draw(faces, 38, **view))], out / f"views-{name}.png")
    faces = player_faces((40, 0, 0), PLAYER_SCALE)
    for name, x in zip(DEEP_ONE_VARIANTS, (17, -6, -29)):
        faces += figure("walk", 0.3, name, place=(x, 0, 0), bearing=30)
    page([("a player's height, then: " + ", ".join(DEEP_ONE_VARIANTS),
            draw(faces, 0, 4, (2200, 1100), (5, 17, 0), 46))], out / "variants.png")
    head = {"size": (900, 900), "target": (0, 24, -2), "tall": 16}
    page([("the head", draw(figure(), 35, 6, **head)), ("from straight in front", draw(figure(), 0, 0, **head)),
           ("from its left", draw(figure(), 90, 0, **head))], out / "head.png")

    swimming = {"size": (1000, 900), "target": (0, 14, 0), "tall": 40, "scene": UNDER_WATER}
    page([("swimming: its left side", draw(figure("swim", 0.2), 90, 2, **swimming)),
           ("three-quarter", draw(figure("swim", 0.2), 40, 8, **swimming)),
           ("half a stroke later", draw(figure("swim", 0.75), 40, 8, **swimming))], out / "pose-swim.png")
    fighting = {"size": (1000, 1100), "target": (0, 18, -3), "tall": 42, "tilt": 4}
    page([("attacking: the arms come up", draw(figure(over=0.15), 50, **fighting)),
           ("and rake down", draw(figure(over=0.35), 50, **fighting)),
           ("from the front", draw(figure(over=0.15), 0, **fighting))], out / "pose-attack.png")

    land, surface = shore()
    # To its right is to the left of whoever looks at it. Each: animation, seconds, x, height of its feet, z, bearing.
    group = (("walk", 0.3, 22, 2, -46, -14), ("walk", 0.85, -34, 2, -24, 10), ("walk", 0.55, -2, 2, -12, 4),
             ("walk", 0.1, -52, -14, 14, 16), ("walk", 0.6, 52, -14, 20, -12), ("idle", 0, -18, -24, 44, 0),
             ("swim", 0.3, 24, -20, 62, -6))
    faces = [*land]
    for at, (animation, seconds, x, height, z, bearing) in enumerate(group):
        faces += figure(animation, seconds, DEEP_ONE_VARIANTS[at % 3], place=(x, height, z), bearing=bearing)
    page([("", draw(faces + surface, 0, 7, (2200, 1100), (0, 14, 0), 62, 9 * BLOCK, MOONLIT_SEA))], out / "night-beach.png")
    far = figure("walk", 0.3, place=(-14, 2, -4), bearing=20) + figure("walk", 0.8, "dark-brine", place=(18, 2, 0),
                                                                     bearing=-60)
    page([("20 blocks away, by night, zoomed in",
            draw(land + far + surface, 0, 3, (1600, 900), (0, 18, 0), 46, 20 * BLOCK, MOONLIT_SEA))], out / "night-far.png")


# ---------------------------------------------------------------------------------------------
# The kraken.

OPEN_SEA = {"sky": ((92, 112, 132), (150, 164, 172)), "ground": (20, 38, 58), "light": (1, 1, 1)}
OPEN_SEA_BLUE = (44, 78, 130)
# How far each tentacle stands from the boat, and how deep the boat's own place is under the surface.
RING_RADIUS = 4 * BLOCK
BOAT_DRAUGHT = 0.35 * BLOCK


def boat_faces(place, bearing=0):
    """A plain boat as large as the game's, with its bow at that bearing, and a player's height sitting in it."""
    parts = (((-8, 3, -14), (16, 3, 28)), ((-10, 3, -14), (2, 6, 28)), ((8, 3, -14), (2, 6, 28)),
             ((-8, 3, -16), (16, 6, 2)), ((-9, 3, 14), (18, 6, 2)))
    faces = [face for low, size in parts for face in box_faces(low, size, PLANKS)]
    # The game seats a player with the legs along the floor of the boat; here they stand through it instead.
    faces += player_faces((0, -8, 0), PLAYER_SCALE)
    turned = _turn(bearing)
    return [(corners @ turned[:3, :3].T + place, turned[:3, :3] @ normal, around, texture)
            for corners, normal, around, texture in faces]


def sea(reach=150 * BLOCK):
    """The surface, around what stands in it. It hides most of what is below."""
    return box_faces((-reach, -0.02, -reach), (2 * reach, 0.02, 2 * reach), water())


# How the game's renderer poses the body, in KrakenShadowRenderer.
BODY_HEAD, MANTLE_SLOPES, UPPER_OPENS, LOWER_OPENS = 32, 12, 32, 36


def kraken():
    out = ART / "kraken"
    model = Model.load(ASSETS / "geckolib/models/entity/kraken_tentacle.geo.json")
    texture = load_texture(ASSETS / "textures/entity/kraken_tentacle.png")
    animations = load_animations(ASSETS / "geckolib/animations/entity/kraken_tentacle.animation.json")

    def tentacle(animation, seconds, **where):
        return creature_faces(model, texture, pose_at(animations[animation], seconds), **where)

    def ring(animation, seconds):
        """Four round a boat in the middle, each a little further on than the last."""
        faces = boat_faces((0, -BOAT_DRAUGHT, 0), 20)
        for at in range(4):
            angle = math.radians(22 + 90 * at)
            faces += tentacle(animation, seconds + 0.55 * at, bearing=math.degrees(angle),
                              place=(RING_RADIUS * math.sin(angle), 0, RING_RADIUS * math.cos(angle)))
        return faces

    beside = player_faces((-26, 0, 0), PLAYER_SCALE)
    view = {"size": (800, 1300), "target": (-4, 40, -6), "tall": 112, "tilt": 6, "scene": OPEN_SEA}
    looming = tentacle("sway", 0)
    page([("front, with a player's height", draw(looming + beside + sea(), 0, **view)),
           ("its left side", draw(looming + sea(), 90, **view)), ("back", draw(looming + sea(), 180, **view)),
           ("three-quarter", draw(looming + sea(), 38, **view))], out / "views-tentacle.png")
    page([("the suckers", draw(tentacle("sway", 0), 25, -4, (1000, 1000), (0, 44, -8), 44, scene=OPEN_SEA)),
           ("the back and the waterline", draw(tentacle("sway", 0) + sea(), 205, 12, (1000, 1000), (0, 16, 0), 44,
                                               scene=OPEN_SEA))], out / "close.png")

    boat = boat_faces((0, -BOAT_DRAUGHT, -RING_RADIUS), 90)
    wide = {"size": (800, 900), "target": (0, 42, -26), "tall": 130, "tilt": 5, "scene": OPEN_SEA}

    def course(animation, moments):
        return [(f"{animation}, {moment} s", draw(boat + tentacle(animation, moment) + sea(), 90, **wide))
                for moment in moments]

    page(course("rise", (0.3, 0.6, 1.0, 1.5)), out / "pose-rise.png")
    page(course("sway", (0, 1, 2, 3)), out / "pose-sway.png")
    page([("gripping: its left side", draw(boat + tentacle("grip", 0) + sea(), 90, **wide)),
           ("pulled tight", draw(boat + tentacle("grip", 0.5) + sea(), 90, **wide)),
           ("three-quarter", draw(boat + tentacle("grip", 0) + sea(), 40, **{**wide, "tilt": 14})),
           ("from behind the boat", draw(boat + tentacle("grip", 0) + sea(), -25, **{**wide, "tilt": 10}))],
          out / "pose-grip.png")
    page(course("cut", (0.15, 0.4, 0.8, 1.0)), out / "pose-cut.png")
    page(course("sink", (0, 0.1, 0.2, 0.3)), out / "pose-sink.png")

    around = {"size": (1100, 1000), "target": (0, 28, 0), "tall": 172, "scene": OPEN_SEA}
    page([("four round a boat, swaying", draw(ring("sway", 0.2) + sea(), 0, 24, **around)),
           ("gripping", draw(ring("grip", 0.2) + sea(), 0, 24, **around))], out / "ring.png")

    poses = load_animations(ASSETS / "geckolib/animations/entity/kraken_shadow.animation.json")
    shape = Model.load(ASSETS / "geckolib/models/entity/kraken_shadow.geo.json")
    plain = box_faces((-60 * BLOCK, -0.2, -60 * BLOCK), (120 * BLOCK, 0.1, 120 * BLOCK), np.array([[(*OPEN_SEA_BLUE, 255.0)]]))

    def laid(name, animation):
        """Its shade from above. This renderer does not mix colors, so the shade is laid on a plain water here."""
        shade = load_texture(ASSETS / f"textures/entity/{name}.png")
        dark = shade[..., 3:] / 255
        mixed = np.concatenate([shade[..., :3] * dark + np.array(OPEN_SEA_BLUE) * (1 - dark), np.full_like(dark, 255)], axis=-1)
        faces = plain + creature_faces(shape, mixed, pose_at(poses[animation], 1)) + boat_faces((0, 0, 0))
        return draw(faces, 90, 89, (1100, 900), (0, 0, -40), 390, scene=OPEN_SEA)

    page([("while it swims", laid("kraken_shadow", "swim")),
           ("once it has come for its prey", laid("kraken_shadow_reach", "reach"))], out / "shadow.png")

    form = Model.load(ASSETS / "geckolib/models/entity/kraken_shadow_body.geo.json")
    skin = load_texture(ASSETS / "textures/entity/kraken_shadow_body.png")

    def body(turned, opened=0, animation=None, seconds=1):
        """As the game's renderer poses it: 0 is swimming, and 1 is with its crown up to its prey."""
        pose = pose_at(poses[animation or ("reach" if turned else "swim")], seconds)
        up = turned * math.pi / 2
        pose.setdefault("body", {})["position"] = (0, BODY_HEAD * (1 - math.sin(up)), -BODY_HEAD * math.cos(up))
        pose["head"] = {"rotation": (90 * turned - 90, 0, 0)}
        bend, aside, roll = pose["mantle_1"]["rotation"]
        pose["mantle_1"] = {"rotation": (bend + MANTLE_SLOPES * turned, aside, roll)}
        pose["beak_upper"] = {"rotation": (UPPER_OPENS * opened, 0, 0)}
        pose["beak_lower"] = {"rotation": (-LOWER_OPENS * opened, 0, 0)}
        return creature_faces(form, skin, pose)

    under = {"sky": ((34, 62, 96), (70, 112, 150)), "ground": (26, 44, 66), "light": (1.25, 1.25, 1.25)}
    whole = {"size": (1100, 800), "target": (0, -16, -60), "tall": 300, "scene": under}
    swimmer = player_faces((0, 6, 0), PLAYER_SCALE)
    page([("swimming, from the side", draw(body(0), 90, 4, **{**whole, "target": (0, 0, -20)})),
           ("come for a swimmer, from the side", draw(body(1, 1) + swimmer, 90, 4, **whole)),
           ("from above", draw(body(1, 1), 90, 80, **whole)),
           ("from below", draw(body(1, 1), 60, -40, **whole))], out / "body.png", across=2)
    near = {"size": (900, 900), "target": (0, 2, 0), "tall": 92, "scene": under}
    page([("its beak, closed", draw(body(1), 125, 42, **near)), ("open", draw(body(1, 1), 125, 42, **near)),
           ("open, from straight above", draw(body(1, 1), 125, 86, **near))], out / "beak.png")

    def exposed(seconds=1):
        return body(1, 1, "slack", seconds)

    page([("guarded, with its arms up round its beak", draw(body(1), 125, 30, **{**near, "tall": 190})),
           ("exposed, with its arms fallen apart", draw(exposed(), 125, 30, **{**near, "tall": 190})),
           ("exposed, as a diver beside it sees it", draw(exposed(), 125, 12, **{**near, "tall": 110}))], out / "exposed.png")
    throe = {**whole, "size": (800, 800), "tall": 330, "target": (0, -10, -30)}
    page([(f"{seconds} s after the last blow", draw(body(1, 1, "die", seconds), 60, 6, **throe))
           for seconds in (0, 0.3, 1, 2, 3, 4.4)], out / "throe.png", across=3)

    lantern = Model.load(ASSETS / "geckolib/models/block/warding_float.geo.json")
    close = {"size": (700, 700), "target": (0, 9, 8), "tall": 46, "scene": OPEN_SEA}
    page([(name, draw(boat_faces((0, 0, 0), 0)
                       + creature_faces(lantern, load_texture(ASSETS / f"textures/block/warding_float_{step}.png"), {}),
                       150, 22, **close))
           for step, name in ((3, "new"), (2, "a third of it used"), (1, "nearly used up"))], out / "warding-float.png")


CREATURES = {"stranger": stranger, "night_gaunt": night_gaunt, "deep_one": deep_one, "kraken": kraken}


def main():
    if len(sys.argv) != 2 or sys.argv[1] not in CREATURES:
        raise SystemExit(f"Say which creature to draw: {', '.join(CREATURES)}")
    CREATURES[sys.argv[1]]()


if __name__ == "__main__":
    main()
