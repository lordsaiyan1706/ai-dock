#!/usr/bin/env python3
"""Generates the arcade-style widget tiles as nine-patch PNGs.

Each tile is drawn on a 2dp "art pixel" grid and scaled with nearest-neighbour to every density,
so the stepped corners and borders stay crisp. The provider's gradient lives in the stretchable
region, so it spans the tile at any widget size.

    python3 tools/generate_arcade_tiles.py   (needs Pillow; writes into app/src/main/res)
"""
from pathlib import Path
from PIL import Image

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}

# Geometry in art pixels (1u = ART dp). Keep app/src/main/res/values/dimens.xml in step:
# arcade_edge = EDGE * ART, arcade_content_bottom = (OUTLINE + EDGE + 1) * ART.
ART = 2
OUTLINE = 1     # dark pixel border
EDGE = 2        # darker bottom "arcade button" edge, removed when pressed
STRETCH = 16    # stretchable band carrying the gradient
FIX_SIDE = 4    # fixed left/right/top band: outline + highlight + room for the stepped corner
FIX_BOTTOM = OUTLINE + EDGE + 1 + 2  # outline + edge + separator + face
W = FIX_SIDE * 2 + STRETCH
H = FIX_SIDE + STRETCH + FIX_BOTTOM


def hexc(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def ramp(stops, t):
    t = min(max(t, 0.0), 1.0)
    for (p0, c0), (p1, c1) in zip(stops, stops[1:]):
        if t <= p1:
            return lerp(c0, c1, (t - p0) / (p1 - p0) if p1 > p0 else 0)
    return stops[-1][1]


SKINS = {
    # id: (gradient stops, gradient direction (wx, wy), edge, outline)
    "chatgpt": ([(0, hexc("2EE6A0")), (1, hexc("0C9466"))], (0.5, 0.5), hexc("06603F"), hexc("02281B")),
    "claude": ([(0, hexc("FF9466")), (1, hexc("E2522A"))], (0.5, 0.5), hexc("97300F"), hexc("3D1205")),
    "gemini": ([(0, hexc("3D7BFF")), (0.5, hexc("8B55F7")), (1, hexc("EE4A9C"))], (0.8, 0.2), hexc("44198F"), hexc("170741")),
    "grok": ([(0, hexc("5CE6FF")), (1, hexc("0A86D6"))], (0.5, 0.5), hexc("0B2B60"), hexc("050F27")),
}

WHITE = (255, 255, 255)
BLACK = (0, 0, 0)


def axis_t(i, fixed_start, size):
    if i < fixed_start:
        return 0.0
    if i >= fixed_start + STRETCH:
        return 1.0
    return (i - fixed_start + 0.5) / STRETCH


def blend(base, over, a):
    return lerp(base, over, a)


def tile(skin, pressed):
    stops, (wx, wy), edge, outline = skin
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    top = EDGE if pressed else 0                     # pressed tile sits lower by the edge height
    bottom_edge = 0 if pressed else EDGE + 1         # edge band + separator line
    fix_top = FIX_SIDE + (EDGE if pressed else 0)
    for y in range(top, H):
        for x in range(W):
            dx, dy = min(x, W - 1 - x), min(y - top, H - 1 - y)
            if dx + dy < 2:                          # stepped pixel corner
                continue
            # Distance to the silhouette's outside, stepping around the corner.
            d = min(dx, dy, dx + dy - 2 + 0 if dx + dy < 3 else 99)
            if d < OUTLINE:
                c = outline
            else:
                fy = H - 1 - OUTLINE - bottom_edge   # last face row
                if not pressed and y > fy:
                    c = blend(edge, BLACK, 0.35) if y == fy + 1 else edge
                    if y == fy + 2:
                        c = blend(edge, WHITE, 0.12)
                else:
                    tx = axis_t(x, FIX_SIDE, W)
                    ty = axis_t(y, fix_top, H)
                    c = ramp(stops, tx * wx + ty * wy)
                    if pressed:
                        c = blend(c, WHITE, 0.22)    # flash
                    if d == OUTLINE and (y - top == OUTLINE or x == OUTLINE) and (x, y - top) != (2, 2):
                        c = blend(c, WHITE, 0.5 if y - top == OUTLINE else 0.3)   # inner highlight
                    elif d == OUTLINE and x == W - 1 - OUTLINE:
                        c = blend(c, BLACK, 0.16)    # inner shade
                    if (x, y - top) in {(2, 2)}:
                        c = blend(c, WHITE, 0.75)    # glint
            px[x, y] = c + (255,)
    return img, fix_top, H - FIX_BOTTOM if not pressed else H - (OUTLINE + 3)


def nine_patch(img, s, fix_top, stretch_bottom):
    w, h = img.size
    big = img.resize((w * s, h * s), Image.NEAREST)
    out = Image.new("RGBA", (w * s + 2, h * s + 2), (0, 0, 0, 0))
    out.paste(big, (1, 1))
    p = out.load()
    for x in range(FIX_SIDE * s, (FIX_SIDE + STRETCH) * s):
        p[x + 1, 0] = (0, 0, 0, 255)
    for y in range(fix_top * s, stretch_bottom * s):
        p[0, y + 1] = (0, 0, 0, 255)
    return out


def main():
    for pid, skin in SKINS.items():
        for pressed in (False, True):
            img, fix_top, stretch_bottom = tile(skin, pressed)
            assert stretch_bottom - fix_top == STRETCH, (pid, pressed, fix_top, stretch_bottom)
            name = f"arcade_face_{pid}{'_pressed' if pressed else ''}.9.png"
            for folder, density in DENSITIES.items():
                s = int(density * ART)  # whole device pixels per art pixel (hdpi: 3)
                d = RES / f"drawable-{folder}"
                d.mkdir(parents=True, exist_ok=True)
                nine_patch(img, s, fix_top, stretch_bottom).save(d / name, optimize=True)
    print(f"tiles: {W}x{H}u, written to {RES}")


if __name__ == "__main__":
    main()
