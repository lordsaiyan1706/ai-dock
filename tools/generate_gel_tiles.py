#!/usr/bin/env python3
"""Generates the glossy 3D "gel" widget buttons as nine-patch PNGs.

Each button is shaded from a signed-distance model of a rounded, inflated keycap: a soft
ambient shadow, a darker side wall (the button's thickness), a convex face lit from the upper
left with bevelled edges, a glossy cap and specular rim along the top, and a faint resin-like
glow inside the lower edge. The pressed variant is the same cap compressed: the face sinks, the
side wall and shadow shrink, the gloss dims and the top edge turns slightly concave.

The image is drawn at a canonical size and its middle band is the nine-patch stretch area, so
the rounded corners stay exact while the smooth shading scales with the tile.

    python3 tools/generate_gel_tiles.py   (needs numpy + Pillow; writes into app/src/main/res)
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
SS = 3  # supersampling for anti-aliasing

# Canonical geometry in dp. Keep in step with res/values/dimens.xml (gel_*).
FIX_SIDE, FIX_TOP, FIX_BOTTOM = 18, 18, 26   # radius (15) + margin, so narrow tiles still stretch
STRETCH_X, STRETCH_Y = 28, 26
W0 = FIX_SIDE * 2 + STRETCH_X        # 64
H0 = FIX_TOP + STRETCH_Y + FIX_BOTTOM # 70
MARGIN_X, MARGIN_TOP = 3.0, 2.0      # room for the shadow's spread
BODY_BOTTOM = H0 - 6.0               # bottom of the side wall; below it only shadow
RADIUS = 15.0
DEPTH, DEPTH_PRESSED = 5.0, 1.5      # visible side-wall height
PRESS = DEPTH - DEPTH_PRESSED        # how far the face sinks (gel_press_depth)


def hexc(s):
    s = s.lstrip("#")
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float64) / 255.0


SKINS = {
    # face gradient (top-left -> bottom-right), side wall (top -> bottom)
    "chatgpt": (hexc("3BE8A2"), hexc("0A9A60"), hexc("07734A"), hexc("033F27")),
    "claude": (hexc("FFA273"), hexc("EC5A2C"), hexc("B83F17"), hexc("6E2008")),
    "gemini": (hexc("A066FF"), hexc("F24A9E"), hexc("7A2BC2"), hexc("6E1648")),
    "grok": (hexc("5CEBFF"), hexc("1676E8"), hexc("0F55AE"), hexc("082A62")),
}


def sdf_rrect(x, y, x0, y0, x1, y1, r):
    """Signed distance to a rounded rectangle (negative inside), in dp."""
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    hx, hy = (x1 - x0) / 2 - r, (y1 - y0) / 2 - r
    qx, qy = np.abs(x - cx) - hx, np.abs(y - cy) - hy
    outside = np.hypot(np.maximum(qx, 0), np.maximum(qy, 0))
    inside = np.minimum(np.maximum(qx, qy), 0)
    return outside + inside - r


def coverage(d, px_per_dp):
    return np.clip(0.5 - d * px_per_dp, 0, 1)


def smooth(e0, e1, v):
    t = np.clip((v - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def over(dst, rgb, a):
    """Composite a straight-alpha layer over a premultiplied canvas."""
    a = a[..., None]
    dst[..., :3] = rgb * a + dst[..., :3] * (1 - a)
    dst[..., 3:] = a + dst[..., 3:] * (1 - a)


def render(skin, pressed, scale):
    face_a, face_b, wall_a, wall_b = skin
    px = scale * SS
    w, h = round(W0 * scale) * SS, round(H0 * scale) * SS
    x, y = np.meshgrid((np.arange(w) + 0.5) / px, (np.arange(h) + 0.5) / px)
    out = np.zeros((h, w, 4))

    depth = DEPTH_PRESSED if pressed else DEPTH
    x0, x1 = MARGIN_X, W0 - MARGIN_X
    face_top = MARGIN_TOP + (PRESS if pressed else 0.0)
    face_bottom = BODY_BOTTOM - depth

    # 1. Soft ambient shadow under the body; tighter when pressed.
    off, blur, alpha = (1.2, 1.6, 0.55) if pressed else (3.0, 3.2, 0.62)
    body = sdf_rrect(x, y - off, x0 + 0.5, face_top + depth, x1 - 0.5, BODY_BOTTOM, RADIUS)
    mask = Image.fromarray((coverage(body, px) * 255).astype(np.uint8))
    mask = np.asarray(mask.filter(ImageFilter.GaussianBlur(blur * px)), dtype=np.float64) / 255
    over(out, np.zeros(3), mask * alpha)

    # 2. Side wall: the button's thickness, visible below the face.
    wall = sdf_rrect(x, y, x0, face_top + depth, x1, BODY_BOTTOM, RADIUS)
    t = np.clip((y - face_top) / (BODY_BOTTOM - face_top), 0, 1)[..., None]
    wall_rgb = wall_a * (1 - t) + wall_b * t
    side = np.clip(np.abs(x - W0 / 2) / ((x1 - x0) / 2), 0, 1)[..., None]
    wall_rgb = wall_rgb * (1 - 0.25 * side ** 3)
    over(out, wall_rgb, coverage(wall, px))

    # 3. Convex face.
    d = sdf_rrect(x, y, x0, face_top, x1, face_bottom, RADIUS)
    gy, gx = np.gradient(d)
    n = np.hypot(gx, gy) + 1e-9
    nx, ny = gx / n, gy / n                       # outward normal
    inside = np.maximum(-d, 0)                    # depth into the face, dp
    u = np.clip((x - x0) / (x1 - x0), 0, 1)
    v = np.clip((y - face_top) / (face_bottom - face_top), 0, 1)
    g = np.clip(0.55 * u + 0.45 * v, 0, 1)[..., None]
    rgb = face_a * (1 - g) + face_b * g

    # Bevel: edges facing the light (upper left) brighten, edges facing away darken.
    lx, ly = -0.35, -0.94
    lam = (nx * lx + ny * ly)[..., None]
    band = (np.clip(1 - inside / 7.0, 0, 1) ** 1.6)[..., None]
    rgb = np.where(lam > 0, rgb + (1 - rgb) * 0.30 * band * lam, rgb * (1 + 0.50 * band * lam))
    # Dome: the convex top falls off towards the bottom.
    rgb = rgb * (1 - 0.14 * v[..., None] ** 1.5)
    # Resin glow: light scattering back up just inside the lower edge.
    glow = (np.clip(1 - np.abs(inside - 4.0) / 3.0, 0, 1) * smooth(0.55, 0.95, v))[..., None]
    rgb = rgb + (np.clip(rgb * 1.45, 0, 1) - rgb) * 0.55 * glow
    if pressed:
        # Compressed inward: the top edge goes slightly concave and the face dims.
        concave = (np.clip(1 - inside / 6.0, 0, 1) * np.clip(-ny, 0, 1))[..., None]
        rgb = rgb * (1 - 0.28 * concave) * 0.95
    # Defined outer edge (a soft falloff, not a border line).
    rgb = rgb * (1 - 0.14 * np.clip(1 - inside / 1.2, 0, 1)[..., None])
    face_cov = coverage(d, px)
    over(out, np.clip(rgb, 0, 1), face_cov)

    white = np.ones(3)
    # 4. Gloss cap over the upper part of the face.
    cap_top = face_top + 2.2
    cap_bottom = face_top + (face_bottom - face_top) * 0.48
    cap = sdf_rrect(x, y, x0 + 4.5, cap_top, x1 - 4.5, cap_bottom, RADIUS - 4)
    vv = np.clip((y - cap_top) / (cap_bottom - cap_top), 0, 1)
    cap_alpha = (0.30 if pressed else 0.50) * (1 - vv) ** 1.7 * np.clip(-cap / 2.5, 0, 1)
    over(out, white, cap_alpha * face_cov)
    # 5. Specular rim along the upper edge.
    rim = np.clip(1 - np.abs(inside - 1.6) / 1.0, 0, 1) * np.clip(-ny, 0, 1) ** 2
    over(out, white, (0.35 if pressed else 0.62) * rim * face_cov)
    # 6. Hotspot near the upper-left curve.
    hx, hy = x0 + 13.0, face_top + 6.0
    hot = np.exp(-(((x - hx) / 5.5) ** 2 + ((y - hy) / 2.2) ** 2))
    over(out, white, (0.40 if pressed else 0.80) * hot * face_cov)

    # Un-premultiply and downsample.
    a = out[..., 3:]
    rgb = np.where(a > 0, out[..., :3] / np.maximum(a, 1e-9), 0)
    rgba = (np.concatenate([rgb, a], axis=2) * 255 + 0.5).clip(0, 255).astype(np.uint8)
    return Image.fromarray(rgba, "RGBA").resize((w // SS, h // SS), Image.LANCZOS)


def nine_patch(img, scale):
    w, h = img.size
    out = Image.new("RGBA", (w + 2, h + 2), (0, 0, 0, 0))
    out.paste(img, (1, 1))
    p = out.load()
    for xx in range(round(FIX_SIDE * scale), round((FIX_SIDE + STRETCH_X) * scale)):
        p[xx + 1, 0] = (0, 0, 0, 255)
    for yy in range(round(FIX_TOP * scale), round((FIX_TOP + STRETCH_Y) * scale)):
        p[0, yy + 1] = (0, 0, 0, 255)
    return out


def main():
    for pid, skin in SKINS.items():
        for pressed in (False, True):
            name = f"gel_face_{pid}{'_pressed' if pressed else ''}.9.png"
            for folder, scale in DENSITIES.items():
                d = RES / f"drawable-{folder}"
                d.mkdir(parents=True, exist_ok=True)
                nine_patch(render(skin, pressed, scale), scale).save(d / name, optimize=True)
    print(f"gel tiles {W0}x{H0}dp written; press depth {PRESS}dp")


if __name__ == "__main__":
    main()
