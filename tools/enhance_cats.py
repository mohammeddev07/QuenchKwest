"""Upscale the 89x99 cat sprite frames 4x and remove the yellow edge halo.

usage: python enhance_cats.py <src_dir> <out_dir>   (needs pillow + numpy)
"""
import sys, glob, os
import numpy as np
from PIL import Image, ImageFilter

SCALE = 4

def blur(a, r):  # (2r+1)^2 box blur
    p = np.pad(a, r, mode='edge')
    h, w = a.shape
    return sum(p[dy:dy + h, dx:dx + w] for dy in range(2 * r + 1) for dx in range(2 * r + 1)) / (2 * r + 1) ** 2

def enhance(path):
    rgba = np.asarray(Image.open(path).convert('RGBA')).astype(np.float32)
    rgb, a = rgba[..., :3], rgba[..., 3]
    solid = (a >= 250).astype(np.float32)
    # Halo fix: edge pixels take the colour of nearby solid fur instead of the yellow matte.
    w = blur(solid, 2)
    bled = np.stack([blur(rgb[..., c] * solid, 2) for c in range(3)], -1) / np.maximum(w, 1e-4)[..., None]
    edge = (a < 250) & (w > 0.01)
    rgb = np.where(edge[..., None], bled, rgb)
    a = np.clip((a - 30) / (255 - 30), 0, 1)  # drop the faintest matte pixels
    # Premultiplied Lanczos upscale so transparent pixels can't bleed dark into the fur.
    size = (rgba.shape[1] * SCALE, rgba.shape[0] * SCALE)
    up = lambda ch: np.asarray(Image.fromarray(ch.astype(np.float32)).resize(size, Image.LANCZOS))
    A = np.clip(up(a), 0, 1)
    RGB = np.stack([up(rgb[..., c] * a) for c in range(3)], -1) / np.maximum(A, 1e-4)[..., None]
    # Smooth the stair-stepped 89px silhouette, then firm it up again: soft fur, clean edge.
    A = np.asarray(Image.fromarray((A * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(2.2))) / 255
    A = np.clip((A - 0.5) * 1.8 + 0.5, 0, 1)
    out = Image.fromarray(np.dstack([np.clip(RGB, 0, 255), A * 255]).astype(np.uint8), 'RGBA')
    r, g, b, al = out.split()
    sharp = Image.merge('RGB', (r, g, b)).filter(ImageFilter.UnsharpMask(radius=1.6, percent=45, threshold=3))
    return Image.merge('RGBA', (*sharp.split(), al))

if __name__ == '__main__':
    src, dst = sys.argv[1], sys.argv[2]
    for f in sorted(glob.glob(os.path.join(src, 'cat_*.webp'))):
        enhance(f).save(os.path.join(dst, os.path.basename(f)), 'WEBP', quality=90, method=6)
        print('ok', os.path.basename(f))
