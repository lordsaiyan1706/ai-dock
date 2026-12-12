#!/usr/bin/env python3
"""Generates the widget's pixel-art spider: an original 15x13 red-and-blue sprite and a looping
crawl timeline, emitted as one animated-vector drawable per widget layout.

Why an animated vector: home-screen widgets cannot run app code per frame. An indeterminate
ProgressBar whose drawable is an AnimatedVectorDrawable is animated by the launcher itself (on
its render thread), only while the widget is visible, and the ProgressBar takes no touches.

Everything is frame-stepped at FPS: position, facing and the sprite frame change on frame ticks,
like a sprite in an old arcade game. Sprite pixels are axis-aligned squares on a 1dp grid and
turns are in 90 degree steps, so the sprite keeps its pixel shape.

    python3 tools/generate_spider.py  [--preview DIR]
"""
import math
import sys
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res/drawable"
FPS = 12
EPS = 1e-4

# ---- Sprite (15 x 13, facing up) ------------------------------------------------------------
PALETTE = {
    "R": "#FFE2343C",  # red
    "r": "#FFA11C2C",  # shaded red
    "B": "#FF2443B8",  # deep blue
    "b": "#FF15296E",  # shaded blue
    "h": "#FF5A80F0",  # blue highlight
    "K": "#FF0A0A10",  # eyes
    "L": "#FF3550D0",  # legs: blue, so they read on both the charcoal plate and the silver caps
}
SPRITE_W, SPRITE_H = 15, 13
BODY = {  # row: (first col, last col, shade)
    1: (6, 8, "R"), 2: (5, 9, "R"), 3: (5, 9, "R"), 4: (6, 8, "r"),
    5: (5, 9, "B"), 6: (4, 10, "B"), 7: (4, 10, "B"), 8: (4, 10, "B"), 9: (4, 10, "B"),
    10: (5, 9, "b"), 11: (6, 8, "b"),
}
DETAIL = {(6, 7): "R", (8, 7): "R", (7, 8): "R", (5, 6): "h"}  # red chevron + highlight
EYES = {"C": [(6, 2), (8, 2)], "L": [(5, 2), (7, 2)], "R": [(7, 2), (9, 2)]}
# Left legs as connected pixel polylines from the hip outwards (front to back);
# the right legs mirror them. Pixels from index 2 on are the moving lower leg.
LEGS = [
    [(4, 3), (3, 2), (2, 1), (1, 0)],
    [(4, 5), (3, 4), (2, 4), (1, 3)],
    [(3, 7), (2, 7), (1, 8), (0, 8)],
    [(3, 9), (2, 10), (1, 11), (1, 12)],
]
TUCKED = [[(4, 3), (3, 2)], [(4, 5), (3, 4)], [(3, 7), (2, 8)], [(3, 9), (2, 10)]]


def frame(eyes="C", gait=0, tucked=False, twitch=False):
    """gait: 0 neutral; +1 / -1 move the two alternating tripods' feet forward or back."""
    px = {}
    for y, (x0, x1, c) in BODY.items():
        for x in range(x0, x1 + 1):
            px[(x, y)] = c
    px.update(DETAIL)
    for e in EYES[eyes]:
        px[e] = "K"
    for i in range(4):
        tripod_a = i % 2 == 0                       # legs 1 & 3 on the left, 2 & 4 on the right
        for side in (0, 1):
            shift = (-gait if (tripod_a == (side == 0)) else gait)
            if tucked:
                leg = list(TUCKED[i])
                if twitch and i == (0 if side == 0 else 3):
                    leg.append((leg[-1][0] - 1, leg[-1][1] + (-1 if i == 0 else 1)))
            else:
                leg = [(x, y + (shift if j >= 2 else 0)) for j, (x, y) in enumerate(LEGS[i])]
            for (x, y) in leg:
                if 0 <= y < SPRITE_H:
                    px.setdefault((x if side == 0 else SPRITE_W - 1 - x, y), "L")
    return px


FRAMES = {
    "w0": frame(gait=+1), "w1": frame(gait=0), "w2": frame(gait=-1), "w3": frame(gait=0),
    "il": frame(eyes="L"), "ic": frame(eyes="C"), "ir": frame(eyes="R"),
    "h0": frame(tucked=True), "h1": frame(tucked=True, twitch=True),
}
WALK = ["w0", "w1", "w2", "w3"]
CX, CY = SPRITE_W / 2, SPRITE_H / 2  # sprite is centred on its position
SPRITE_SCALE = 1.25                  # dp per sprite pixel: about 19 x 16dp on screen


def path_data(pixels):
    return "".join(f"M{x - CX:g},{y - CY:g}h1v1h-1z" for (x, y) in sorted(pixels))


# ---- Timeline -------------------------------------------------------------------------------
UP, RIGHT, DOWN, LEFT = 0, 90, 180, 270


class Timeline:
    def __init__(self):
        self.ticks = []  # dicts: x, y, face, frame, swing, thread, web
        self.x = self.y = 0.0
        self.face = DOWN

    def _push(self, frame, swing=0.0, thread=0.0, web=0):
        self.ticks.append(dict(x=round(self.x, 2), y=round(self.y, 2), face=self.face, frame=frame,
                               swing=round(swing, 2), thread=round(thread, 2), web=web))

    def place(self, x, y, face):
        self.x, self.y, self.face = x, y, face

    def walk(self, x, y, speed=20.0):
        dx, dy = x - self.x, y - self.y
        dist = math.hypot(dx, dy)
        if dist == 0:
            return
        self.face = (RIGHT if dx > 0 else LEFT) if abs(dx) > abs(dy) else (DOWN if dy > 0 else UP)
        n = max(1, round(dist / speed * FPS))
        x0, y0 = self.x, self.y
        for i in range(1, n + 1):
            self.x, self.y = x0 + dx * i / n, y0 + dy * i / n
            self._push(WALK[len(self.ticks) % 4])

    def turn(self, face, hold=0.25):
        self.face = face
        for _ in range(round(hold * FPS)):
            self._push("ic")

    def look_around(self, seconds):
        seq = ["ic", "il", "il", "ic", "ir", "ir"]
        for i in range(round(seconds * FPS)):
            self._push(seq[(i // 3) % len(seq)])

    def descend(self, anchor_y, to_y, speed=26.0):
        self.face = DOWN
        n = max(1, round(abs(to_y - self.y) / speed * FPS))
        y0 = self.y
        for i in range(1, n + 1):
            self.y = y0 + (to_y - y0) * i / n
            self._push("h0", thread=max(0.0, self.y - anchor_y - 6.5), web=1)

    def swing(self, anchor_y, seconds):
        n = round(seconds * FPS)
        for i in range(n):
            t = i / FPS
            angle = 11 * math.exp(-t / 1.6) * math.sin(2 * math.pi * t / 1.15)
            self._push("h1" if (i // 5) % 2 else "h0", swing=angle, thread=self.y - anchor_y - 6.5, web=1)

    def hide(self, seconds):
        for _ in range(round(seconds * FPS)):
            self._push("ic")


OFF = -14.0   # fully above the widget: where the spider enters and leaves
RIM = 4.5     # walking line along the plate's top edge


def route_grid(w, h, gap_y, perch_x, perch_y):
    """2x2 keys: drop between the columns to the gap between the rows, perch on a key."""
    t = Timeline()
    xr, xg, xl = w - 26, w / 2, 5.0
    t.place(xr, OFF, DOWN)
    t.walk(xr, RIM)                                   # climb in over the top edge
    t.walk(xr - 34, RIM)                              # along the rim...
    t.look_around(0.75)                               # ...hesitate
    t.turn(RIGHT, 0.4)                                # double back for a moment
    t.walk(xr - 26, RIM, speed=26)
    t.turn(LEFT, 0.3)
    t.walk(xg, RIM)                                   # on to the gap between the columns
    t.turn(DOWN, 0.2)
    t.look_around(1.5)                                # pause and look around
    t.descend(RIM, gap_y)                             # drop on a web thread between the keys
    t.swing(RIM, 2.4)                                 # dangle and swing
    t.turn(LEFT, 0.2)
    t.walk(perch_x, gap_y)                            # along the gap between the rows
    t.walk(perch_x, perch_y)                          # over the edge onto a key
    t.look_around(1.6)                                # sit on the key
    t.walk(xl, perch_y)                               # off the key to the plate edge
    t.walk(xl, OFF, speed=24)                         # up the side and away over the top
    t.hide(3.5)
    return t.ticks


def route_row(w, h):
    """The 4x2 AI-4 device: one row of keys under the header, footer below."""
    panel_bottom = h - 10 - 22 - 3                    # strip between the key panel and the footer
    keys_mid = 46 + (panel_bottom - 46) * 0.55
    cell = (w - 24 - 14) / 4
    gap1 = 12 + 7 + cell                              # between ChatGPT and Claude
    cap_top = 46 + 5 + 3 + 13 + 6
    t = Timeline()
    xr, xg = w - 48, w / 2
    t.place(xr, OFF, DOWN)
    t.walk(xr, RIM)                                   # climb in over the top edge
    t.walk(xg + 40, RIM)                              # along the rim, past the grille
    t.look_around(0.75)
    t.turn(RIGHT, 0.4)                                # double back for a moment
    t.walk(xg + 50, RIM, speed=26)
    t.turn(LEFT, 0.3)
    t.walk(xg, RIM)                                   # above the gap between Claude and Gemini
    t.turn(DOWN, 0.2)
    t.look_around(1.5)
    t.descend(RIM, keys_mid)                          # down the web, past the LCD, between the keys
    t.swing(RIM, 2.4)
    t.descend(RIM, panel_bottom)                      # all the way to the panel's lower edge
    t.turn(LEFT, 0.2)
    t.walk(gap1, panel_bottom)                        # along the panel edge
    t.walk(gap1, cap_top)                             # up the gap beside ChatGPT
    t.turn(LEFT, 0.2)
    t.walk(gap1 - 11, cap_top)                        # onto the ChatGPT key's corner
    t.look_around(1.6)
    t.walk(gap1 - 11, cap_top - 12)                   # up to the LED row
    t.walk(5.0, cap_top - 12)                         # along it to the plate edge
    t.walk(5.0, OFF, speed=24)                        # and away over the top
    t.hide(3.5)
    return t.ticks


def route(w, h):
    if w / h > 1.5:
        return route_row(w, h)
    if h >= 200:                                      # 2x2 with the device header and footer
        gap_y = 46 + (h - 10 - 22 - 46) / 2
    else:                                             # short 2x2: keys only
        gap_y = h / 2
    perch_x = 12 + 7 + 3 + 9                          # a key's top-left corner, clear of its logo
    return route_grid(w, h, gap_y, perch_x, gap_y + 3 + 13 + 8)

# ---- AVD emission ---------------------------------------------------------------------------
def stepped(values, n):
    """Keyframes that hold each value for a whole tick (sprite-style stepping)."""
    out = []
    prev = None
    for i, v in enumerate(values):
        if v != prev:
            if prev is not None:
                out.append((max(i / n - EPS, out[-1][0] + EPS / 4), prev))
            out.append((i / n, v))
            prev = v
    out.append((1.0, prev))
    # Fractions must be strictly increasing.
    clean = []
    for f, v in out:
        if clean and f <= clean[-1][0]:
            f = clean[-1][0] + EPS / 8
        clean.append((min(f, 1.0), v))
    return clean


def animator(prop, keys, duration, value_type="floatType"):
    frames = "\n".join(
        f'                        <keyframe android:fraction="{f:.6f}" android:value="{v:g}" />' for f, v in keys)
    return f"""                <objectAnimator
                    android:duration="{duration}"
                    android:interpolator="@android:interpolator/linear"
                    android:repeatCount="infinite">
                    <propertyValuesHolder android:propertyName="{prop}" android:valueType="{value_type}">
{frames}
                    </propertyValuesHolder>
                </objectAnimator>"""


def target(name, animators):
    body = "\n".join(animators)
    return f"""    <target android:name="{name}">
        <aapt:attr name="android:animation">
            <set android:ordering="together">
{body}
            </set>
        </aapt:attr>
    </target>"""


def build(w, h):
    ticks = route(w, h)
    n = len(ticks)
    duration = round(n * 1000 / FPS)
    anchor_x, anchor_y = w / 2, 4.5
    # Vector: swing pivots about the web anchor; the thread and the spider both hang from it.
    frame_groups = []
    for name, pixels in FRAMES.items():
        by_colour = {}
        for p, c in pixels.items():
            by_colour.setdefault(c, []).append(p)
        paths = "\n".join(
            f'                        <path android:fillColor="{PALETTE[c]}" android:pathData="{path_data(ps)}" />'
            for c, ps in sorted(by_colour.items()))
        vis = 1 if name == ticks[0]["frame"] else 0
        frame_groups.append(f"""                    <group android:name="f_{name}" android:scaleX="{vis}">
{paths}
                    </group>""")
    vector = f"""        <vector
            android:width="{w:g}dp"
            android:height="{h:g}dp"
            android:viewportWidth="{w:g}"
            android:viewportHeight="{h:g}">
            <group android:name="swing" android:pivotX="{anchor_x:g}" android:pivotY="{anchor_y:g}">
                <group android:name="thread" android:translateX="{anchor_x:g}" android:translateY="{anchor_y:g}" android:scaleY="0">
                    <path android:name="thread_line" android:fillColor="#FFF2F2F5" android:fillAlpha="0"
                        android:pathData="M-0.4,0h0.8v1h-0.8z" />
                </group>
                <group android:name="move" android:translateX="{ticks[0]['x']:g}" android:translateY="{ticks[0]['y']:g}">
                    <group android:name="face" android:rotation="{ticks[0]['face']}"
                        android:scaleX="{SPRITE_SCALE:g}" android:scaleY="{SPRITE_SCALE:g}">
{chr(10).join(frame_groups)}
                    </group>
                </group>
            </group>
            <path android:name="anchor_dot" android:fillColor="#FFF2F2F5" android:fillAlpha="0"
                android:pathData="M{anchor_x - 1:g},{anchor_y - 1:g}h2v2h-2z" />
        </vector>"""

    col = lambda k: [t[k] for t in ticks]
    targets = [
        target("move", [animator("translateX", stepped(col("x"), n), duration),
                        animator("translateY", stepped(col("y"), n), duration)]),
        target("face", [animator("rotation", stepped(col("face"), n), duration)]),
        target("swing", [animator("rotation", stepped(col("swing"), n), duration)]),
        target("thread", [animator("scaleY", stepped(col("thread"), n), duration)]),
        target("thread_line", [animator("fillAlpha", stepped([0.85 * t["web"] for t in ticks], n), duration)]),
        target("anchor_dot", [animator("fillAlpha", stepped([0.9 * t["web"] for t in ticks], n), duration)]),
    ]
    for name in FRAMES:
        targets.append(target(f"f_{name}", [animator("scaleX", stepped([1 if t["frame"] == name else 0 for t in ticks], n), duration)]))

    xml = f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by tools/generate_spider.py: do not edit by hand.
     A {w:g}x{h:g}dp loop of {n} frames at {FPS} fps ({duration / 1000:.1f}s). -->
<animated-vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt">
    <aapt:attr name="android:drawable">
{vector}
    </aapt:attr>
{chr(10).join(targets)}
</animated-vector>
"""
    return xml, ticks


# Viewport per widget layout: the launcher fits the drawable to the widget keeping this aspect.
LAYOUTS = {"standard": (190, 160), "tall": (190, 230), "large": (336, 185)}


def preview(out_dir, scale=4):
    """Sprite sheet and a few timeline stills over the widget screenshots, for review."""
    from PIL import Image, ImageDraw
    out_dir = Path(out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    def sprite(name, s):
        img = Image.new("RGBA", (SPRITE_W * s, SPRITE_H * s), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        for (x, y), c in FRAMES[name].items():
            col = PALETTE[c]
            d.rectangle([x * s, y * s, x * s + s - 1, y * s + s - 1], fill="#" + col[3:])
        return img

    sheet = Image.new("RGBA", (len(FRAMES) * 17 * 8, 15 * 8), (200, 204, 209, 255))
    for i, name in enumerate(FRAMES):
        sheet.paste(sprite(name, 8), (i * 17 * 8 + 8, 8), sprite(name, 8))
    sheet.save(out_dir / "spider_sheet.png")
    return sprite


def main():
    args = sys.argv[1:]
    for name, (w, h) in LAYOUTS.items():
        xml, ticks = build(w, h)
        (RES / f"spider_{name}.xml").write_text(xml)
        print(f"spider_{name}.xml: {len(ticks)} frames, {len(xml) // 1024} KB")
    if args[:1] == ["--preview"]:
        preview(args[1])


if __name__ == "__main__":
    main()
