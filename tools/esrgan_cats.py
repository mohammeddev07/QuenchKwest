"""AI-upscale the 89x99 cat frames with Real-ESRGAN (ncnn build), keeping clean transparency.

usage: python esrgan_cats.py <realesrgan-ncnn-vulkan dir> <src_dir> <out_dir> [model]
Needs pillow + numpy. RGB and alpha are upscaled separately: the RGB gets its transparent
area pre-filled with nearby fur colour so the model can't invent a halo at the edge.
"""
import glob, os, subprocess, sys, tempfile
import numpy as np
from PIL import Image, ImageFilter

OUT_SCALE = 5  # final frame = 445x495; the app shows the cat at up to ~460 px tall


def bleed(rgb, a):
    """Fill every non-solid pixel with the average of nearby solid ones, growing outward."""
    rgb = rgb.copy(); known = a >= 250
    h, w = a.shape
    for _ in range(40):
        if known.all(): break
        pad = lambda x: np.pad(x, ((1, 1), (1, 1)) + ((0, 0),) * (x.ndim - 2), mode='edge')
        acc = sum(pad(rgb * known[..., None])[dy:dy + h, dx:dx + w] for dy in range(3) for dx in range(3))
        cnt = sum(pad(known.astype(float))[dy:dy + h, dx:dx + w] for dy in range(3) for dx in range(3))
        grow = (~known) & (cnt > 0)
        rgb[grow] = acc[grow] / cnt[grow][:, None]
        known = known | grow
    return rgb


def run(exe_dir, src_png, dst_png, model):
    subprocess.run([os.path.join(exe_dir, 'realesrgan-ncnn-vulkan'), '-i', src_png, '-o', dst_png, '-n', model,
                    '-m', os.path.join(exe_dir, 'models')], check=True, capture_output=True)


def enhance(exe_dir, path, model, tmp):
    src = np.asarray(Image.open(path).convert('RGBA')).astype(np.float64)
    rgb, a = src[..., :3], src[..., 3]
    name = os.path.splitext(os.path.basename(path))[0]
    p_rgb, p_a = os.path.join(tmp, name + '_rgb.png'), os.path.join(tmp, name + '_a.png')
    Image.fromarray(np.clip(bleed(rgb, a), 0, 255).astype(np.uint8)).save(p_rgb)
    Image.fromarray(a.astype(np.uint8)).convert('RGB').save(p_a)
    run(exe_dir, p_rgb, p_rgb + '.x4.png', model)
    run(exe_dir, p_a, p_a + '.x4.png', model)
    size = (src.shape[1] * OUT_SCALE, src.shape[0] * OUT_SCALE)
    up_rgb = Image.open(p_rgb + '.x4.png').convert('RGB').resize(size, Image.LANCZOS)
    alpha = Image.open(p_a + '.x4.png').convert('L').resize(size, Image.LANCZOS)
    # Silhouette: erode past the source's yellow matte, then smooth the ragged edge into a clean curve.
    al = alpha.filter(ImageFilter.MinFilter(5)).filter(ImageFilter.GaussianBlur(2.2))
    al = np.clip((np.asarray(al).astype(np.float64) / 255 - 0.3) / 0.45, 0, 1)
    al = al * al * (3 - 2 * al)
    # Edge colour: pixels near the edge take the colour of the fur just inside it (kills the yellow fringe).
    core = Image.fromarray((al > 0.99).astype(np.uint8) * 255).filter(ImageFilter.MinFilter(9))
    c = np.asarray(core).astype(np.float64) / 255
    blur = lambda x: np.asarray(Image.fromarray(np.clip(x, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(7))).astype(np.float64)
    rgbf = np.asarray(up_rgb).astype(np.float64)
    w = blur(c * 255)[..., None] / 255
    inner = np.stack([blur(rgbf[..., i] * c) for i in range(3)], -1) / np.maximum(w, 1e-3)
    band = (1 - c)[..., None] * (w > 0.02)
    rgbf = rgbf * (1 - 0.75 * band) + inner * 0.75 * band
    out = Image.fromarray(np.clip(rgbf, 0, 255).astype(np.uint8))
    return Image.merge('RGBA', (*out.split(), Image.fromarray((al * 255).astype(np.uint8))))

if __name__ == '__main__':
    exe_dir, src, dst = sys.argv[1:4]
    model = sys.argv[4] if len(sys.argv) > 4 else 'realesrgan-x4plus'  # anime model turned fur into ink lines
    with tempfile.TemporaryDirectory() as tmp:
        for f in sorted(glob.glob(os.path.join(src, 'cat_*.webp'))):
            enhance(exe_dir, f, model, tmp).save(os.path.join(dst, os.path.basename(f)), 'WEBP', quality=92, method=6)
            print('ok', os.path.basename(f))
