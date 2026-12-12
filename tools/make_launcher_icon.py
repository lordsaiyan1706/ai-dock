#!/usr/bin/env python3
"""Builds the adaptive launcher icon's foreground from the AI Dock icon artwork.

The artwork is a square image of the AI Dock computer on a cream tile. The computer is cropped
from the tile and placed so it sits inside the adaptive icon's 66dp safe zone. Its edges fade into
the cream background layer (res/drawable/ic_launcher_background.xml, a gradient matched to the
tile's lighting), so any launcher mask shape shows one continuous tile.

    python3 tools/make_launcher_icon.py path/to/artwork.png   (needs Pillow)
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}

# In artwork pixels (1254 x 1254 source): the computer's centre and the crop around it.
CENTER = (638, 612)
CROP = 860
# The computer is ~715px wide in the source; at CROP_DP it measures ~52dp, which keeps it
# inside the 66dp safe zone under circle, squircle and rounded-square masks.
CROP_DP = 62.0


def main(src):
    art = Image.open(src).convert("RGBA")
    s = art.width / 1254
    cx, cy, half = CENTER[0] * s, CENTER[1] * s, CROP * s / 2
    tile = art.crop((round(cx - half), round(cy - half), round(cx + half), round(cy + half)))
    # Feathered rounded mask: hides the tile's own corners and blends into the background layer.
    n = tile.width
    mask = Image.new("L", (n, n), 0)
    inset = n * 0.07
    ImageDraw.Draw(mask).rounded_rectangle((inset, inset, n - inset, n - inset), radius=n * 0.30, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(n * 0.035))
    tile.putalpha(mask)
    for folder, d in DENSITIES.items():
        size = round(108 * d)
        crop_px = round(CROP_DP * d)
        layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        fg = tile.resize((crop_px, crop_px), Image.LANCZOS)
        layer.alpha_composite(fg, ((size - crop_px) // 2, (size - crop_px) // 2))
        out = RES / f"mipmap-{folder}" / "ic_launcher_foreground.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        layer.save(out, optimize=True)
    print("launcher icon foreground written")


if __name__ == "__main__":
    main(sys.argv[1])
