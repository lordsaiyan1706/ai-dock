#!/usr/bin/env python3
"""Generates the "AI-4" device art for the Hardware widget style.

Nine-patch PNGs (shaded from signed-distance models, one light from above):
  dev_plate        light-grey aluminium front plate with four slotted corner screws
  dev_panel        the recessed panel the keys sit in
  dev_cap_light    light grey key cap, plus _pressed
  dev_cap_orange   orange accent key cap, plus _pressed
Vector drawables (crisp at any density):
  dev_lcd_text     dot-matrix "AI LAUNCHER" with a cursor row (an original 5x7 dot font)
  dev_lcd_eq       dot-matrix level bars
  dev_grille       speaker grille
  dev_ff           orange fast-forward mark
  dev_fader        decorative fader with tick marks
  dev_indicator    four-square status indicator
  dev_led_<c>      indicator LED, idle and lit

    python3 tools/generate_device_art.py   (needs numpy + Pillow; writes into app/src/main/res)
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
SS = 3
RNG = np.random.default_rng(11)

ORANGE = "F05A1A"


def hexc(s):
    s = s.lstrip("#")
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float64) / 255.0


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


def canvas(w0, h0, scale):
    px = scale * SS
    w, h = round(w0 * scale) * SS, round(h0 * scale) * SS
    x, y = np.meshgrid((np.arange(w) + 0.5) / px, (np.arange(h) + 0.5) / px)
    return x, y, np.zeros((h, w, 4)), px, w, h


def finish(out, w, h):
    a = out[..., 3:]
    rgb = np.where(a > 0, out[..., :3] / np.maximum(a, 1e-9), 0)
    rgba = (np.concatenate([rgb, a], axis=2) * 255 + 0.5).clip(0, 255).astype(np.uint8)
    return Image.fromarray(rgba, "RGBA").resize((w // SS, h // SS), Image.LANCZOS)


def normals(d):
    gy, gx = np.gradient(d)
    n = np.hypot(gx, gy) + 1e-9
    return gx / n, gy / n


def grain(shape, amount):
    return 1 + amount * RNG.standard_normal(shape)[..., None]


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


# ---- Front plate -----------------------------------------------------------------------------
PLATE_W, PLATE_H, PLATE_FIX, PLATE_R, SCREW = 120, 150, 28, 20.0, 13.0  # screws clear of launcher corner clipping


def brushed(x, y, amount):
    """Horizontal brushed-metal streaks: per-row variation plus long, faint streak segments."""
    rows = y[:, 0]
    k = np.random.default_rng(5)
    row_noise = np.interp(rows, np.linspace(0, rows.max(), 900), k.standard_normal(900))
    streak = np.interp(x[0], np.linspace(0, x.max(), 40), k.standard_normal(40))
    return 1 + amount * (0.8 * row_noise[:, None] + 0.35 * np.sin(rows[:, None] * 7.1 + 2 * streak[None, :]))


def plate(scale):
    x, y, out, px, w, h = canvas(PLATE_W, PLATE_H, scale)
    d = sdf_rrect(x, y, 0.5, 0.5, PLATE_W - 0.5, PLATE_H - 0.5, PLATE_R)
    fin = np.maximum(-d, 0)
    nx, ny = normals(d)
    rgb = np.broadcast_to(hexc("CAC7C1"), x.shape + (3,)).copy()
    rgb = rgb * brushed(x, y, 0.022)[..., None]                                   # brushed aluminium
    # Slight vignette towards the edges, like light falling off across the panel.
    vx = np.abs(x / PLATE_W - 0.5) * 2
    vy = np.abs(y / PLATE_H - 0.5) * 2
    rgb = rgb * (1 - 0.05 * np.clip(np.maximum(vx, vy) - 0.6, 0, 1) / 0.4)[..., None]
    edge = np.clip(1 - fin / 2.6, 0, 1) ** 1.3
    rgb = rgb + (1 - rgb) * (0.55 * np.clip(-ny, 0, 1) * edge)[..., None]        # lit top bevel
    rgb = rgb * (1 - (0.38 * np.clip(ny, 0, 1) + 0.16 * np.abs(nx)) * edge)[..., None]
    rgb = rgb * (1 - 0.35 * np.clip(1 - fin / 0.8, 0, 1))[..., None]              # dark outer rim
    over(out, np.clip(rgb, 0, 1), cov(d, px))
    for sx, sy in [(SCREW, SCREW), (PLATE_W - SCREW, SCREW), (SCREW, PLATE_H - SCREW), (PLATE_W - SCREW, PLATE_H - SCREW)]:
        r = np.hypot(x - sx, y - sy)
        over(out, np.zeros(3), 0.40 * np.clip(1 - np.abs(r - 4.1) / 0.8, 0, 1))          # countersink
        head = hexc("BDBAB4") * (1 + 0.16 * np.clip(-(y - sy) / 3.4, -1, 1))[..., None]
        over(out, np.clip(head, 0, 1), cov(r - 3.6, px))
        over(out, np.ones(3), 0.45 * np.clip(1 - np.abs(r - 3.2) / 0.4, 0, 1) * np.clip(-(y - sy), 0, 1))
        u, v = (x - sx + y - sy) / np.sqrt(2), (x - sx - (y - sy)) / np.sqrt(2)      # diagonal slot
        slot = (np.abs(v) < 0.45) & (np.abs(u) < 2.9)
        over(out, hexc("6E6C67"), slot.astype(np.float64) * 0.95)
    return finish(out, w, h)


# ---- Recessed key panel ----------------------------------------------------------------------
PANEL_W, PANEL_H, PANEL_FIX, PANEL_R = 40, 40, 13, 11.0


def panel(scale):
    x, y, out, px, w, h = canvas(PANEL_W, PANEL_H, scale)
    d = sdf_rrect(x, y, 0.5, 0.5, PANEL_W - 0.5, PANEL_H - 0.5, PANEL_R)
    fin = np.maximum(-d, 0)
    nx, ny = normals(d)
    rgb = np.broadcast_to(hexc("BEBBB5"), x.shape + (3,)).copy()
    rgb = rgb * brushed(x, y, 0.015)[..., None]
    # Recessed: the top lip casts a shadow inside, the bottom lip catches light.
    shadow = np.clip(1 - fin / 3.0, 0, 1) ** 2 * np.clip(-ny * 0.9 + 0.25, 0, 1)
    rgb = rgb * (1 - 0.32 * shadow)[..., None]
    lip = np.clip(1 - np.abs(fin - 0.6) / 0.6, 0, 1) * np.clip(ny, 0, 1)
    rgb = rgb + (1 - rgb) * (0.6 * lip)[..., None]
    rgb = rgb * grain(x.shape, 0.007)
    over(out, np.clip(rgb, 0, 1), cov(d, px))
    ring = np.clip(1 - np.abs(d + 0.25) / 0.45, 0, 1)                              # parting line
    over(out, hexc("8F8C86"), 0.85 * ring)
    return finish(out, w, h)


# ---- Key caps ---------------------------------------------------------------------------------
CAP_W, CAP_H = 48, 54
CAP_FIX_X, CAP_FIX_TOP, CAP_FIX_BOTTOM = 9, 8, 14
CAP_R, SIDE, SIDE_PRESSED, TRAVEL = 6.0, 4.5, 1.0, 2.0
CAP_X0, CAP_X1, CAP_TOP, BODY_BOTTOM = 1.5, CAP_W - 1.5, 1.0, CAP_H - 4.0


def cap(face_hex, pressed, scale):
    face_c = hexc(face_hex)
    x, y, out, px, w, h = canvas(CAP_W, CAP_H, scale)
    side = SIDE_PRESSED if pressed else SIDE
    top = CAP_TOP + (TRAVEL if pressed else 0.0)
    bottom = BODY_BOTTOM - side + (TRAVEL if pressed else 0.0) * 0
    face_bottom = BODY_BOTTOM - side
    # Contact shadow under the key: soft and offset when up, almost gone when pressed.
    off, sig, alpha = (0.6, 0.8, 0.40) if pressed else (2.4, 1.6, 0.70)
    sh = cov(sdf_rrect(x, y - off, CAP_X0 + 0.5, top + 2, CAP_X1 - 0.5, BODY_BOTTOM, CAP_R), px)
    over(out, np.zeros(3), alpha * blur(sh, sig * px))
    # Side of the cap.
    sd = sdf_rrect(x, y, CAP_X0, top + side, CAP_X1, BODY_BOTTOM, CAP_R)
    over(out, face_c * 0.62, cov(sd, px))
    over(out, face_c * 0.40, np.clip(1 - np.abs(sd + 0.3) / 0.5, 0, 1))          # side outline
    # Face.
    fd = sdf_rrect(x, y, CAP_X0, top, CAP_X1, face_bottom, CAP_R)
    fin = np.maximum(-fd, 0)
    nx, ny = normals(fd)
    v = np.clip((y - top) / (face_bottom - top), 0, 1)
    rgb = np.broadcast_to(face_c, x.shape + (3,)).copy()
    rgb = rgb * (1.02 - 0.06 * v)[..., None]                                      # soft top light
    edge = np.clip(1 - fin / 2.0, 0, 1) ** 1.5
    hi = 0.15 if pressed else 0.55
    rgb = rgb + (1 - rgb) * (hi * np.clip(-ny, 0, 1) * edge)[..., None]
    rgb = rgb * (1 - (0.28 * np.clip(ny, 0, 1) + 0.12 * np.abs(nx)) * edge)[..., None]
    if pressed:
        rgb = rgb * (1 - 0.18 * np.clip(1 - (y - top) / 3.0, 0, 1) ** 1.5)[..., None] * 0.97
    rgb = rgb * grain(x.shape, 0.008)
    over(out, np.clip(rgb, 0, 1), cov(fd, px))
    over(out, face_c * 0.55, 0.75 * np.clip(1 - np.abs(fd + 0.3) / 0.5, 0, 1))  # face outline
    del bottom
    return finish(out, w, h)


# ---- Vectors ----------------------------------------------------------------------------------
FONT = {  # an original 5x7 dot font, just the glyphs the display needs
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "I": [".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."],
    "L": ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    "U": ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "N": ["#...#", "##..#", "#.#.#", "#.#.#", "#..##", "#...#", "#...#"],
    "C": [".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."],
    "H": ["#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "R": ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    " ": ["....."] * 7,
}
HDR = '<?xml version="1.0" encoding="utf-8"?>\n'


def vector(name, w, h, vw, vh, body, comment):
    (RES / "drawable" / f"{name}.xml").write_text(
        HDR + f"<!-- {comment} Generated by tools/generate_device_art.py. -->\n"
        f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{w:g}dp" android:height="{h:g}dp"\n'
        f'    android:viewportWidth="{vw:g}" android:viewportHeight="{vh:g}">\n{body}</vector>\n')


def rects(cells, size=0.78):
    o = (1 - size) / 2
    return "".join(f"M{x + o:g},{y + o:g}h{size:g}v{size:g}h-{size:g}z" for x, y in cells)


def path(color, data, alpha=None):
    a = f' android:fillAlpha="{alpha:g}"' if alpha is not None else ""
    return f'    <path android:fillColor="#{color}"{a} android:pathData="{data}" />\n'


def lcd_text():
    text = "AI LAUNCHER"
    lit, unlit = [], []
    for i, ch in enumerate(text):
        for r, row in enumerate(FONT[ch]):
            for c, bit in enumerate(row):
                (lit if bit == "#" else unlit).append((i * 6 + c, r))
    cursor = [(c, 9) for c in range(0, 8, 2)]
    vw = len(text) * 6 - 1
    vector("dev_lcd_text", vw * 1.9, 11 * 1.9, vw, 11,
           path("FFE4E4E0", rects(lit, 0.82)) + path("FFE4E4E0", rects(cursor, 0.6)),
           "LCD dot-matrix legend.")


def lcd_eq():
    heights = [3, 5, 4, 7, 6, 9, 5, 8, 6]
    lit = [(i * 2, 9 - k) for i, hgt in enumerate(heights) for k in range(hgt)]
    vector("dev_lcd_eq", 17 * 1.7, 10 * 1.7, 17, 10, path("FFE4E4E0", rects(lit, 0.75)), "LCD level bars.")


def grille():
    holes = "".join(
        f"M{c + (0.5 if r % 2 else 0) + 0.5:g},{r + 0.5:g}m-0.36,0a0.36,0.36 0 1,0 0.72,0a0.36,0.36 0 1,0 -0.72,0z"
        for r in range(5) for c in range(10 - (r % 2)))
    vector("dev_grille", 10 * 5.2, 5 * 5.2, 10, 5, path("FF4A4845", holes), "Speaker grille.")


def ff():
    vector("dev_ff", 21, 14, 12, 8, path(f"FF{ORANGE}", "M0,0L6,4L0,8z M6,0L12,4L6,8z"), "Fast-forward mark.")


def fader():
    ticks = "".join(f"M{x:g},10h0.8v4h-0.8z" for x in range(66, 120, 9))
    body = (path("FF1C1C1C", "M2,7.2h40v1.6h-40z")                   # travelled part of the track
            + path("FF9A9893", "M42,7.6h76v0.8h-76z")                # rest of the track
            + path("FF8E8C88", ticks)
            + path("FF000000", "M37.5,2.5h19a2.5,2.5 0 0 1 2.5,2.5v8a2.5,2.5 0 0 1 -2.5,2.5h-19a2.5,2.5 0 0 1 -2.5,-2.5v-8a2.5,2.5 0 0 1 2.5,-2.5z", 0.18)
            + path("FFE4E2DE", "M37,1h19a2.5,2.5 0 0 1 2.5,2.5v8a2.5,2.5 0 0 1 -2.5,2.5h-19a2.5,2.5 0 0 1 -2.5,-2.5v-8a2.5,2.5 0 0 1 2.5,-2.5z")
            + path("FFFFFFFF", "M37,1.6h19v1h-19z", 0.8)
            + path(f"FF{ORANGE}", "M45.4,1.5h2.4v12.5h-2.4z"))
    vector("dev_fader", 128, 17, 120, 16, body, "Decorative fader.")


def indicator():
    body = (path("FFB7B5B0", "M2,0h42a2,2 0 0 1 2,2v12a2,2 0 0 1 -2,2h-42a2,2 0 0 1 -2,-2v-12a2,2 0 0 1 2,-2z")
            + path("FFE6E4E0", "M2,1h42a1,1 0 0 1 1,1v12a1,1 0 0 1 -1,1h-42a1,1 0 0 1 -1,-1v-12a1,1 0 0 1 1,-1z")
            + path("FF151515", "M7,5.5h5v5h-5z") + path("FF6F6D72", "M16,5.5h5v5h-5z")
            + path("FF8E8C88", "M25,5.5h5v5h-5z") + path(f"FF{ORANGE}", "M34,5.5h5v5h-5z"))
    vector("dev_indicator", 48, 17, 46, 16, body, "Four-square status indicator.")


LEDS = {  # name: (idle colour, lit colour)
    "dark": ("2A2A2C", "F4F1EA"),
    "orange": (ORANGE, "FF8A3D"),
    "blue": ("3D6FE8", "6E98FF"),
    "darkorange": ("2A2A2C", ORANGE),
}


def leds():
    circle = lambda cx, cy, r: f"M{cx - r:g},{cy:g}a{r:g},{r:g} 0 1,0 {2 * r:g},0a{r:g},{r:g} 0 1,0 {-2 * r:g},0z"
    for name, (idle, lit) in LEDS.items():
        vector(f"dev_led_{name}_idle", 12, 12, 12, 12,
               path("FFB5B3AE", circle(6, 6, 3.4)) + path(f"FF{idle}", circle(6, 6, 2.6))
               + path("FFFFFFFF", circle(5.2, 5.1, 0.7), 0.45), "Indicator LED, idle.")
        vector(f"dev_led_{name}_lit", 12, 12, 12, 12,
               path(f"FF{lit}", circle(6, 6, 5.6), 0.18) + path(f"FF{lit}", circle(6, 6, 4.2), 0.30)
               + path("FFB5B3AE", circle(6, 6, 3.4)) + path(f"FF{lit}", circle(6, 6, 2.6))
               + path("FFFFFFFF", circle(5.4, 5.3, 1.0), 0.75), "Indicator LED, lit.")
        (RES / "drawable" / f"dev_led_{name}.xml").write_text(HDR + f"""<!-- LED lights while its key is held. Generated by tools/generate_device_art.py. -->
<selector xmlns:android="http://schemas.android.com/apk/res/android" android:exitFadeDuration="120">
    <item android:drawable="@drawable/dev_led_{name}_lit" android:state_pressed="true" />
    <item android:drawable="@drawable/dev_led_{name}_idle" />
</selector>
""")


def main():
    for folder, scale in DENSITIES.items():
        d = RES / f"drawable-{folder}"
        d.mkdir(parents=True, exist_ok=True)
        nine_patch(plate(scale), scale, PLATE_FIX, PLATE_W - PLATE_FIX, PLATE_FIX, PLATE_H - PLATE_FIX).save(d / "dev_plate.9.png", optimize=True)
        nine_patch(panel(scale), scale, PANEL_FIX, PANEL_W - PANEL_FIX, PANEL_FIX, PANEL_H - PANEL_FIX).save(d / "dev_panel.9.png", optimize=True)
        for name, hexv in (("light", "E4E2DE"), ("orange", ORANGE)):
            for pressed in (False, True):
                img = cap(hexv, pressed, scale)
                fn = f"dev_cap_{name}_face{'_pressed' if pressed else ''}.9.png"
                nine_patch(img, scale, CAP_FIX_X, CAP_W - CAP_FIX_X, CAP_FIX_TOP, CAP_H - CAP_FIX_BOTTOM).save(d / fn, optimize=True)
    for name in ("light", "orange"):
        (RES / "drawable" / f"dev_cap_{name}.xml").write_text(HDR + f"""<!-- Key cap: pressed travels {TRAVEL:g}dp down, loses its side and shadow. Generated by tools/generate_device_art.py. -->
<selector xmlns:android="http://schemas.android.com/apk/res/android" android:exitFadeDuration="90">
    <item android:drawable="@drawable/dev_cap_{name}_face_pressed" android:state_pressed="true" />
    <item android:drawable="@drawable/dev_cap_{name}_face" />
</selector>
""")
    lcd_text(), lcd_eq(), grille(), ff(), fader(), indicator(), leds()
    print("device art written")


if __name__ == "__main__":
    main()
