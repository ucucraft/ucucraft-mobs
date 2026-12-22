"""The pictures of /bestiary: each mob at rest, cut to its outline, on a transparent square."""
import io

import numpy as np
from PIL import Image

from render import Scene

SIZES = dict(small=48, big=96)
KEY = np.array([255, 0, 255])


def pictures(job):
    """(slug, bbmodel) to the slug and a PNG for each size. The outline fills the square but for a thin margin."""
    slug, data = job
    scene = Scene(data)
    pose = [('idle', 0)]
    pts = np.array([p for quad in scene.quads(pose) for p in quad[0]])
    low, high = pts.min(0), pts.max(0)
    reach = np.linalg.norm(high - low)
    img = np.array(scene.draw((400, 400), 32, 14, 390 / reach, tuple((low + high) / 2), pose=pose, back=tuple(KEY)).convert('RGB'))
    solid = ~(img == KEY).all(-1)
    ys, xs = np.where(solid)
    img, solid = (a[ys.min():ys.max() + 1, xs.min():xs.max() + 1] for a in (img, solid))
    h, w = solid.shape
    side = max(h, w)
    square = np.zeros((side, side, 4), np.float32)
    top, left = (side - h) // 2, (side - w) // 2
    square[top:top + h, left:left + w, :3] = img * solid[..., None]
    square[top:top + h, left:left + w, 3] = solid * 255
    out = {}
    for name, size in SIZES.items():
        inner = size - size // 16
        # Colours are averaged with their coverage, so the background never bleeds into the rim.
        layers = [np.array(Image.fromarray(square[..., k], 'F').resize((inner, inner), Image.BOX if side > inner else Image.NEAREST)) for k in range(4)]
        cover = layers[3] / 255
        rgb = [np.where(cover > 0, layer / np.maximum(cover, 1e-6), 0) for layer in layers[:3]]
        # Items draw with a hard edge.
        face = np.dstack([*rgb, np.where(cover >= .4, 255, 0)]).clip(0, 255).astype(np.uint8)
        face[face[..., 3] == 0] = 0
        canvas = np.zeros((size, size, 4), np.uint8)
        edge = (size - inner) // 2
        canvas[edge:edge + inner, edge:edge + inner] = face
        buf = io.BytesIO()
        # A palette of 63 colours and clear halves the pack and looks the same at this size.
        Image.fromarray(canvas, 'RGBA').quantize(64, Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(buf, 'PNG', optimize=True)
        out[name] = buf.getvalue()
    return slug, out
