#!/usr/bin/env python3
"""Generates the "hardware" widget art as nine-patch PNGs: a matte mounting plate with screws,
and per-assistant push-button modules (recessed well + matte cap + indicator LED), each with a
pressed variant.

Everything is shaded from signed-distance models with one light source above and slightly to
the left: ambient occlusion inside the well, a directional shadow under the cap, a thin lit rim
on the cap's top edge, a darker cap side, a barely raised centre and fine ABS-like grain.

Pressed: the cap travels down PRESS dp into the well. Its side and drop shadow vanish, its top
highlight dims, the well's lip shadow falls across its top edge, and the LED lights.

    python3 tools/generate_hw_tiles.py   (needs numpy + Pillow; writes into app/src/main/res)
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
SS = 3
RNG = np.random.default_rng(7)


def hexc(s):
    s = s.lstrip("#")
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float64) / 255.0


# ---- Button module geometry (dp). Keep in step with res/values/dimens.xml (hw_*). ----
W0, H0 = 64, 72
FIX_SIDE, FIX_TOP, FIX_BOTTOM = 13, 18, 16
LED_ROW = 7.0                         # strip above the well holding the LED
WELL = (1.0, LED_ROW, W0 - 1.0, H0 - 1.0)
WELL_R = 10.0
CAP_INSET = 3.0
CAP_R = 7.5
SKIRT = 2.5                           # visible cap side when released
PRESS = 2.5                           # cap travel (hw_press_depth)
CAP_TOP = WELL[1] + CAP_INSET         # 10dp: hw_pad_top
CAP_BOTTOM = WELL[3] - CAP_INSET      # bottom of the cap body
LED = (W0 - 8.0, LED_ROW / 2)         # top-right, above the well

PLATE = hexc("1B1B1D")
WELL_FLOOR = hexc("0B0B0C")

# Every cap is the same industrial silver; the only colour is each module's indicator LED,
# which lights while the button is held.
CAP_SILVER = hexc("C8CCD1")

# id: cap colour, LED colour, optional printed accent dot colour
SKINS = {
    "chatgpt": (CAP_SILVER, hexc("B8FF3A"), None),
    "claude": (CAP_SILVER, hexc("FF7A1A"), None),
    "gemini": (CAP_SILVER, hexc("FF2E9A"), None),
    "grok": (CAP_SILVER, hexc("38E1FF"), None),
}


def sdf_rrect(x, y, x0, y0, x1, y1, r):
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    hx, hy = (x1 - x0) / 2 - r, (y1 - y0) / 2 - r
    qx, qy = np.abs(x - cx) - hx, np.abs(y - cy) - hy
    return np.hypot(np.maximum(qx, 0), np.maximum(qy, 0)) + np.minimum(np.maximum(qx, qy), 0) - r


def cov(d, px):
    return np.clip(0.5 - d * px, 0, 1)


def over(dst, rgb, a):
    a = a[..., None]
    dst[..., :3] = rgb * a + dst[..., :3] * (1 - a)
    dst[..., 3:] = a + dst[..., 3:] * (1 - a)


def blur(a, sigma_px):
    img = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8))
    return np.asarray(img.filter(ImageFilter.GaussianBlur(sigma_px)), dtype=np.float64) / 255


def finish(out, w, h):
    a = out[..., 3:]
    rgb = np.where(a > 0, out[..., :3] / np.maximum(a, 1e-9), 0)
    rgba = (np.concatenate([rgb, a], axis=2) * 255 + 0.5).clip(0, 255).astype(np.uint8)
    return Image.fromarray(rgba, "RGBA").resize((w // SS, h // SS), Image.LANCZOS)


def grain(shape, amount):
    return 1 + amount * RNG.standard_normal(shape)[..., None]


def module(skin, pressed, scale):
    cap_rgb, led_rgb, accent = skin
    px = scale * SS
    w, h = round(W0 * scale) * SS, round(H0 * scale) * SS
    x, y = np.meshgrid((np.arange(w) + 0.5) / px, (np.arange(h) + 0.5) / px)
    out = np.zeros((h, w, 4))

    # Indicator LED on the plate: a dark lens when idle, lit with a halo when pressed.
    ld = np.hypot(x - LED[0], y - LED[1])
    if pressed:
        over(out, led_rgb, 0.55 * np.exp(-(ld / 2.6) ** 2))          # halo
        hot = np.exp(-(ld / 0.8) ** 2)[..., None]
        lens = np.clip(led_rgb + (1 - led_rgb) * 0.55 * hot, 0, 1)
        over(out, lens, cov(ld - 1.5, px))
    else:
        over(out, led_rgb * 0.22 + 0.04, cov(ld - 1.5, px))                  # unlit lens
        glint = np.exp(-(((x - LED[0] + 0.5) / 0.5) ** 2 + ((y - LED[1] + 0.6) / 0.4) ** 2))
        over(out, np.ones(3), 0.35 * glint)

    # Recessed well: dark floor, occluded under its top lip, a lit lower lip where the plate
    # turns down into it.
    wd = sdf_rrect(x, y, *WELL, WELL_R)
    depth_in = np.maximum(-wd, 0)
    over(out, WELL_FLOOR, cov(wd, px))
    gy, gx = np.gradient(wd)
    n = np.hypot(gx, gy) + 1e-9
    ny = gy / n
    ao = np.clip(1 - depth_in / 3.5, 0, 1) ** 2 * np.clip(-ny * 0.8 + 0.5, 0, 1)
    over(out, np.zeros(3), 0.55 * ao * cov(wd, px))
    lip = np.clip(1 - np.abs(depth_in - 0.5) / 0.6, 0, 1) * np.clip(ny, 0, 1)
    over(out, np.ones(3), 0.16 * lip * cov(wd, px))
    well_mask = cov(wd, px)

    travel = PRESS if pressed else 0.0
    skirt = 0.0 if pressed else SKIRT
    cx0, cx1 = WELL[0] + CAP_INSET, WELL[2] - CAP_INSET
    face_top = CAP_TOP + travel
    face_bottom = CAP_BOTTOM - skirt

    # Directional shadow of the cap on the well floor (gone when the cap is pressed down).
    if not pressed:
        sh = cov(sdf_rrect(x, y - 1.8, cx0 + 0.3, face_top + 1.0, cx1 - 0.3, CAP_BOTTOM, CAP_R), px)
        over(out, np.zeros(3), 0.75 * blur(sh, 1.4 * px) * well_mask)

    # Cap side (the plastic's thickness), darker, visible below the face when released.
    if skirt > 0:
        sd = sdf_rrect(x, y, cx0, face_top + skirt, cx1, CAP_BOTTOM, CAP_R)
        side = cap_rgb * 0.62 * (1 - 0.15 * np.clip((y - face_bottom) / skirt, 0, 1))[..., None]
        over(out, side, cov(sd, px))

    # Cap face: solid matte colour with restrained material shading.
    fd = sdf_rrect(x, y, cx0, face_top, cx1, face_bottom, CAP_R)
    fin = np.maximum(-fd, 0)
    gy, gx = np.gradient(fd)
    n = np.hypot(gx, gy) + 1e-9
    nx, ny = gx / n, gy / n
    u = (x - cx0) / (cx1 - cx0)
    v = np.clip((y - face_top) / (face_bottom - face_top), 0, 1)
    rgb = np.broadcast_to(cap_rgb, x.shape + (3,)).copy()
    # Barely raised centre + soft top-to-bottom falloff.
    dome = np.exp(-(((u - 0.5) / 0.55) ** 2 + ((v - 0.42) / 0.6) ** 2))
    rgb = rgb * (0.955 + 0.06 * dome)[..., None] * (1 - 0.05 * v)[..., None]
    # Rounded edge: rolls off towards the light at the top, away from it at the sides/bottom.
    edge = np.clip(1 - fin / 2.6, 0, 1) ** 1.6
    lit = np.clip(-ny, 0, 1) * edge
    dark = (np.clip(ny, 0, 1) * 0.9 + np.abs(nx) * 0.4) * edge
    hi = 0.12 if pressed else 0.50
    rgb = rgb + (1 - rgb) * (hi * lit)[..., None]
    rgb = rgb * (1 - 0.36 * dark)[..., None]
    if pressed:
        # Sunk below the well's lip: its top edge falls into the lip's shadow; slightly dimmer.
        occl = np.clip(1 - (y - face_top) / 3.2, 0, 1) ** 1.5
        rgb = rgb * (1 - 0.30 * occl)[..., None] * 0.96
    rgb = rgb * grain(x.shape, 0.012)                       # matte ABS grain
    face_mask = cov(fd, px)
    over(out, np.clip(rgb, 0, 1), face_mask)

    # Printed accent dot (Gemini magenta, Grok cyan) in the cap's bottom-right corner.
    if accent is not None:
        ad = np.hypot(x - (cx1 - 6.0), y - (face_bottom - 5.0)) - 1.6
        over(out, accent, cov(ad, px) * face_mask)

    return finish(out, w, h)


# ---- Mounting plate (widget background). ----
PW, PH, PFIX, PR = 48, 48, 16, 14.0
SCREW = 6.0  # screw centre inset


def plate(scale):
    px = scale * SS
    w, h = round(PW * scale) * SS, round(PH * scale) * SS
    x, y = np.meshgrid((np.arange(w) + 0.5) / px, (np.arange(h) + 0.5) / px)
    out = np.zeros((h, w, 4))
    d = sdf_rrect(x, y, 0, 0, PW, PH, PR)
    fin = np.maximum(-d, 0)
    gy, gx = np.gradient(d)
    n = np.hypot(gx, gy) + 1e-9
    ny = gy / n
    rgb = np.broadcast_to(PLATE, x.shape + (3,)).copy()
    edge = np.clip(1 - fin / 1.6, 0, 1)
    rgb = rgb + (1 - rgb) * (0.13 * np.clip(-ny, 0, 1) * edge)[..., None]   # lit top bevel
    rgb = rgb * (1 - 0.45 * np.clip(ny, 0, 1) * edge)[..., None]             # shaded bottom bevel
    rgb = rgb * grain(x.shape, 0.010)
    over(out, np.clip(rgb, 0, 1), cov(d, px))
    # Four screws: a shallow countersink, a satin head, a cross slot.
    for sx, sy in [(SCREW, SCREW), (PW - SCREW, SCREW), (SCREW, PH - SCREW), (PW - SCREW, PH - SCREW)]:
        r = np.hypot(x - sx, y - sy)
        over(out, np.zeros(3), 0.55 * np.clip(1 - np.abs(r - 2.15) / 0.6, 0, 1))      # countersink ring
        head = hexc("4A4B4F") * (1 + 0.35 * np.clip(-(y - sy) / 1.8, -1, 1))[..., None]
        over(out, np.clip(head, 0, 1), cov(r - 1.75, px))
        slot = ((np.abs(x - sx) < 0.22) | (np.abs(y - sy) < 0.22)) & (r < 1.25)
        over(out, hexc("17171A"), slot.astype(np.float64) * 0.9)
    return finish(out, w, h)


def nine_patch(img, scale, fx0, fx1, fy0, fy1):
    w, h = img.size
    out = Image.new("RGBA", (w + 2, h + 2), (0, 0, 0, 0))
    out.paste(img, (1, 1))
    p = out.load()
    for xx in range(round(fx0 * scale), round(fx1 * scale)):
        p[xx + 1, 0] = (0, 0, 0, 255)
    for yy in range(round(fy0 * scale), round(fy1 * scale)):
        p[0, yy + 1] = (0, 0, 0, 255)
    return out


def main():
    for folder, scale in DENSITIES.items():
        d = RES / f"drawable-{folder}"
        d.mkdir(parents=True, exist_ok=True)
        nine_patch(plate(scale), scale, PFIX, PW - PFIX, PFIX, PH - PFIX).save(d / "hw_plate.9.png", optimize=True)
        for pid, skin in SKINS.items():
            for pressed in (False, True):
                img = module(skin, pressed, scale)
                name = f"hw_module_{pid}{'_pressed' if pressed else ''}.9.png"
                nine_patch(img, scale, FIX_SIDE, W0 - FIX_SIDE, FIX_TOP, H0 - FIX_BOTTOM).save(d / name, optimize=True)
    print(f"hardware art written: module {W0}x{H0}dp, cap top {CAP_TOP}dp, press {PRESS}dp")


if __name__ == "__main__":
    main()
