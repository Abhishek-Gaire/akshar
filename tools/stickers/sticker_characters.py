#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Original Akshar Nepali mascot characters, props and facial expressions (128x128 viewport).

Mascots: Dai (Dhaka Topi + daura), Didi (tika, marigold, earrings), Momo, Chiya glass,
Himalayan red panda, Diyo lamp and a Himal (mountain) buddy. All shapes are hand-authored
here and released under Apache-2.0 as part of Project Akshar.
"""

from __future__ import annotations

import math
from typing import Sequence, Tuple

from sticker_engine import OUTLINE, OUTLINE_W, Art

Point = Tuple[float, float]

# ---- palette ------------------------------------------------------------------------------
SKIN = "#F8CDA6"
SKIN_SH = "#EDB088"
BLUSH = "#66FF6B6B"
HAIR = "#2A1A14"
WHITE = "#FFFFFF"
DAURA = "#F6EEDD"
VEST = "#2F4C6E"
TOPI = "#B3233A"
ORANGE = "#F59E1B"
YELLOW = "#FFD23F"
GREEN = "#2E9E5B"
NAVY = "#22305C"
KURTA = "#D7263D"
KURTA_TRIM = "#F2B705"
GOLD = "#F2B705"
PANDA = "#E2672C"
PANDA_DARK = "#5B2A17"
PANDA_LIGHT = "#FFF4E6"
MOMO = "#FFF7EA"
MOMO_SH = "#EBD6B3"
TEA = "#C4793A"
TEA_DARK = "#9B5A26"
GLASS = "#DDF1FF"
CLAY = "#C9562F"
CLAY_DARK = "#9C3E1E"
FLAME = "#FFC531"
FLAME_IN = "#FF7A1A"
MOUTH = "#7A1F2B"
TONGUE = "#FF7F86"
TEAR = "#7FD3FF"
SWEAT = "#8EDBFF"
SNOW = "#FFFFFF"
ROCK = "#6E86B5"
ROCK_SH = "#56709F"
SKY_SUN = "#FFB627"
MARIGOLD = "#FF9F1C"
MARIGOLD_DARK = "#E8740C"
RED = "#E63946"
PINK = "#FF5FA2"
BLUE = "#3A86FF"
PURPLE = "#8E5CF7"
LEAF = "#5DBB63"
JAMARA = "#C9E265"


# ==========================================================================================
# Face parts
# ==========================================================================================

def eyes(a: Art, kind: str, lx: float, rx: float, y: float, s: float = 1.0) -> None:
    if kind == "dot":
        a.fill(a.E(lx, y, 3.1 * s, 4.0 * s) + a.E(rx, y, 3.1 * s, 4.0 * s), OUTLINE)
        a.dots([(lx + 1.0 * s, y - 1.5 * s), (rx + 1.0 * s, y - 1.5 * s)], 1.2 * s, WHITE)
    elif kind == "happy":
        for x in (lx, rx):
            a.line(a.smooth([(x - 3.8 * s, y + 1.2 * s), (x, y - 2.6 * s), (x + 3.8 * s, y + 1.2 * s)], closed=False),
                   OUTLINE, 2.5)
    elif kind == "closed":
        for x in (lx, rx):
            a.line(a.smooth([(x - 3.8 * s, y - 0.8 * s), (x, y + 2.0 * s), (x + 3.8 * s, y - 0.8 * s)], closed=False),
                   OUTLINE, 2.4)
    elif kind == "wide":
        a.shape(a.E(lx, y, 5.6 * s, 6.6 * s) + a.E(rx, y, 5.6 * s, 6.6 * s), WHITE, 2.2)
        a.dots([(lx, y + 0.6 * s), (rx, y + 0.6 * s)], 2.1 * s, OUTLINE)
    elif kind == "laugh":
        a.line(a.poly([(lx - 3.4 * s, y - 3.2 * s), (lx + 2.8 * s, y), (lx - 3.4 * s, y + 3.2 * s)], close=False),
               OUTLINE, 2.5)
        a.line(a.poly([(rx + 3.4 * s, y - 3.2 * s), (rx - 2.8 * s, y), (rx + 3.4 * s, y + 3.2 * s)], close=False),
               OUTLINE, 2.5)
    elif kind == "puppy":
        a.fill(a.E(lx, y, 4.8 * s, 5.8 * s) + a.E(rx, y, 4.8 * s, 5.8 * s), OUTLINE)
        a.dots([(lx + 1.3 * s, y - 2.0 * s), (rx + 1.3 * s, y - 2.0 * s)], 2.0 * s, WHITE)
        a.dots([(lx - 1.6 * s, y + 2.4 * s), (rx - 1.6 * s, y + 2.4 * s)], 1.0 * s, WHITE)
    elif kind == "wink":
        a.fill(a.E(lx, y, 3.1 * s, 4.0 * s), OUTLINE)
        a.dots([(lx + 1.0 * s, y - 1.5 * s)], 1.2 * s, WHITE)
        a.line(a.smooth([(rx - 3.8 * s, y + 1.2 * s), (rx, y - 2.6 * s), (rx + 3.8 * s, y + 1.2 * s)], closed=False),
               OUTLINE, 2.5)
    elif kind == "sleepy":
        for x in (lx, rx):
            a.line(a.poly([(x - 4.2 * s, y - 0.6 * s), (x + 4.2 * s, y - 0.6 * s)], close=False), OUTLINE, 2.4)
            a.fill(a.path([("M", x - 3.4 * s, y - 0.6 * s), ("Q", x, y + 4.4 * s, x + 3.4 * s, y - 0.6 * s), ("Z",)]),
                   OUTLINE)
    elif kind == "shades":
        lens = a.path([("M", lx - 8, y - 4.5), ("L", lx + 6.5, y - 4.5), ("Q", lx + 7, y + 5.5, lx - 0.5, y + 5.5),
                       ("Q", lx - 8, y + 5.5, lx - 8, y - 4.5), ("Z",)])
        lens += a.path([("M", rx - 6.5, y - 4.5), ("L", rx + 8, y - 4.5), ("Q", rx + 8, y + 5.5, rx + 0.5, y + 5.5),
                        ("Q", rx - 7, y + 5.5, rx - 6.5, y - 4.5), ("Z",)])
        a.shape(lens, "#1B1B24", 2.2)
        a.line(a.poly([(lx + 6.5, y - 3.5), (rx - 6.5, y - 3.5)], close=False) +
               a.poly([(lx - 8, y - 3.5), (lx - 13, y - 5.5)], close=False) +
               a.poly([(rx + 8, y - 3.5), (rx + 13, y - 5.5)], close=False), OUTLINE, 2.6)
        a.line(a.poly([(lx - 5, y - 1.2), (lx - 2, y - 2.6)], close=False) +
               a.poly([(rx - 3.6, y - 1.2), (rx - 0.6, y - 2.6)], close=False), WHITE, 1.8)
    elif kind == "shock":
        a.shape(a.E(lx, y, 6.2 * s, 7.2 * s) + a.E(rx, y, 6.2 * s, 7.2 * s), WHITE, 2.2)
        a.dots([(lx, y), (rx, y)], 1.6 * s, OUTLINE)
    else:
        raise ValueError(kind)


def mouth(a: Art, kind: str, x: float, y: float, s: float = 1.0) -> None:
    if kind == "smile":
        a.line(a.smooth([(x - 5 * s, y - 1 * s), (x, y + 3 * s), (x + 5 * s, y - 1 * s)], closed=False), OUTLINE, 2.4)
    elif kind == "small":
        a.line(a.smooth([(x - 3 * s, y - 0.5 * s), (x, y + 1.6 * s), (x + 3 * s, y - 0.5 * s)], closed=False),
               OUTLINE, 2.2)
    elif kind in ("open", "grin"):
        w = 7.0 * s
        h = 10.0 * s
        d = a.path([("M", x - w, y), ("Q", x, y + 1.6 * s, x + w, y), ("Q", x + w * 0.9, y + h, x, y + h),
                    ("Q", x - w * 0.9, y + h, x - w, y), ("Z",)])
        a.shape(d, MOUTH, 2.2)
        if kind == "open":
            a.fill(a.E(x, y + h * 0.72, w * 0.5, h * 0.22), TONGUE)
        else:
            a.fill(a.path([("M", x - w * 0.82, y + 1.3 * s), ("Q", x, y + 2.6 * s, x + w * 0.82, y + 1.3 * s),
                           ("L", x + w * 0.7, y + 3.4 * s), ("Q", x, y + 4.6 * s, x - w * 0.7, y + 3.4 * s), ("Z",)]),
                   WHITE)
    elif kind == "o":
        a.shape(a.E(x, y + 2 * s, 3.2 * s, 4.2 * s), MOUTH, 2.2)
    elif kind == "big_o":
        a.shape(a.E(x, y + 4 * s, 5.2 * s, 7.0 * s), MOUTH, 2.3)
        a.fill(a.E(x, y + 8 * s, 3.0 * s, 2.0 * s), TONGUE)
    elif kind == "wavy":
        a.line(a.smooth([(x - 6 * s, y + 1 * s), (x - 3 * s, y - 1 * s), (x, y + 1 * s), (x + 3 * s, y - 1 * s),
                         (x + 6 * s, y + 1 * s)], closed=False), OUTLINE, 2.2)
    elif kind == "cat":
        a.line(a.smooth([(x - 5 * s, y - 0.5 * s), (x - 2.5 * s, y + 2 * s), (x, y)], closed=False)
               + a.smooth([(x, y), (x + 2.5 * s, y + 2 * s), (x + 5 * s, y - 0.5 * s)], closed=False), OUTLINE, 2.2)
    elif kind == "pout":
        a.line(a.smooth([(x - 4 * s, y + 1.5 * s), (x, y - 1 * s), (x + 4 * s, y + 1.5 * s)], closed=False),
               OUTLINE, 2.3)
    elif kind == "tongue":
        a.line(a.smooth([(x - 5 * s, y), (x, y + 2 * s), (x + 5 * s, y)], closed=False), OUTLINE, 2.3)
        a.shape(a.path([("M", x - 2.6 * s, y + 1.4 * s), ("L", x - 2.6 * s, y + 4.5 * s),
                        ("Q", x, y + 8 * s, x + 2.6 * s, y + 4.5 * s), ("L", x + 2.6 * s, y + 1.4 * s)]),
                TONGUE, 2.0)
    else:
        raise ValueError(kind)


def cheeks(a: Art, lx: float, rx: float, y: float, rx_: float = 4.8, ry_: float = 3.0) -> None:
    a.fill(a.E(lx, y, rx_, ry_) + a.E(rx, y, rx_, ry_), BLUSH)


def brows(a: Art, lx: float, rx: float, y: float, tilt: float = 0.0, w: float = 4.0) -> None:
    """tilt > 0: worried (inner ends up); tilt < 0: angry/confident (inner ends down)."""
    a.line(a.poly([(lx - w, y + tilt * 0.5), (lx + w, y - tilt * 0.5)], close=False)
           + a.poly([(rx - w, y - tilt * 0.5), (rx + w, y + tilt * 0.5)], close=False), OUTLINE, 2.3)


# ==========================================================================================
# Props
# ==========================================================================================

def sparkles(a: Art, pts: Sequence[Tuple[float, float, float]], color: str = YELLOW) -> None:
    d = "".join(a.sparkle(x, y, r) for x, y, r in pts)
    a.shape(d, color, 1.8)


def sweat(a: Art, x: float, y: float, s: float = 3.2, rot: float = 0.0) -> None:
    a.shape(a.drop(x, y, s, rot), SWEAT, 1.8)
    a.fill(a.E(x - s * 0.35, y + s * 0.05, s * 0.28, s * 0.4), WHITE)


def motion_lines(a: Art, lines: Sequence[Tuple[Point, Point]], w: float = 2.2) -> None:
    a.line("".join(a.poly([p, q], close=False) for p, q in lines), OUTLINE, w)


def zzz(a: Art, x: float, y: float, s: float) -> None:
    def z(cx: float, cy: float, k: float) -> str:
        return a.poly([(cx - k, cy - k), (cx + k, cy - k), (cx - k, cy + k), (cx + k, cy + k)], close=False)
    d = z(x, y, s) + z(x + s * 2.6, y - s * 2.4, s * 0.75) + z(x + s * 4.6, y - s * 4.3, s * 0.55)
    a.line(d, OUTLINE, 4.6)
    a.line(d, "#9CC9FF", 2.0)


def heart(a: Art, x: float, y: float, s: float, color: str = RED) -> None:
    a.shape(a.heart(x, y, s), color, 2.2)
    a.fill(a.E(x - s * 0.45, y - s * 0.2, s * 0.22, s * 0.16, rot=-35), "#B3FFFFFF")


def marigold(a: Art, x: float, y: float, r: float) -> None:
    n = 7
    pts = []
    for i in range(n * 2):
        rr = r if i % 2 == 0 else r * 0.78
        ang = math.radians(i * 180.0 / n)
        pts.append((x + rr * math.cos(ang), y + rr * math.sin(ang)))
    a.shape(a.smooth(pts), MARIGOLD, 1.8)
    a.fill(a.E(x, y, r * 0.55), MARIGOLD_DARK)
    a.fill(a.E(x - r * 0.15, y - r * 0.2, r * 0.22), YELLOW)


def confetti(a: Art, items: Sequence[Tuple[float, float, str, float]]) -> None:
    """Confetti strips as short round-capped strokes, grouped per color."""
    by_color = {}
    for x, y, color, rot in items:
        dx, dy = 2.0 * math.cos(math.radians(rot)), 2.0 * math.sin(math.radians(rot))
        by_color.setdefault(color, "")
        by_color[color] += a.poly([(x - dx, y - dy), (x + dx, y + dy)], close=False)
    for color, d in by_color.items():
        a.line(d, color, 2.6)


def exclaim(a: Art, x: float, y: float, s: float, color: str = RED) -> None:
    d = a.path([("M", x - 2.6 * s, y - 9 * s), ("L", x + 2.6 * s, y - 9 * s), ("L", x + 1.3 * s, y + 2 * s),
                ("L", x - 1.3 * s, y + 2 * s), ("Z",)]) + a.E(x, y + 5.6 * s, 2.0 * s)
    a.shape(d, color, 2.0)


def question(a: Art, x: float, y: float, s: float, color: str = BLUE) -> None:
    d = a.smooth([(x - 4 * s, y - 5 * s), (x - 1 * s, y - 9 * s), (x + 4 * s, y - 7 * s), (x + 3 * s, y - 2.5 * s),
                  (x, y + 0.5 * s), (x, y + 2.5 * s)], closed=False)
    a.line(d, OUTLINE, 6.4 * s)
    a.line(d, color, 3.4 * s)
    a.shape(a.E(x, y + 6.6 * s, 2.0 * s), color, 2.0)


def steam(a: Art, xs: Sequence[float], y: float, h: float = 12.0) -> None:
    d = ""
    for i, x in enumerate(xs):
        sgn = 1 if i % 2 == 0 else -1
        d += a.smooth([(x, y), (x + 2.6 * sgn, y - h * 0.33), (x - 2.6 * sgn, y - h * 0.66), (x, y - h)], closed=False)
    a.line(d, "#B8C2CC", 4.6)
    a.line(d, WHITE, 2.2)


def mountains(a: Art, base_y: float = 104, x0: float = 4, x1: float = 124, peaks=None) -> None:
    peaks = peaks or [(30, 52), (70, 40), (104, 58)]
    pts = [(x0, base_y)] + [(px, py) for px, py in peaks] + [(x1, base_y)]
    # Rocky silhouette with intermediate saddles.
    sil = [(x0, base_y)]
    for i, (px, py) in enumerate(peaks):
        if i > 0:
            ppx, ppy = peaks[i - 1]
            sil.append(((ppx + px) / 2, max(ppy, py) + 14))
        sil.append((px, py))
    sil.append((x1, base_y))
    a.shape(a.poly(sil), ROCK, 2.4)
    snow = ""
    for px, py in peaks:
        snow += a.poly([(px - 9.5, py + 10), (px, py), (px + 9.5, py + 10), (px + 5, py + 8), (px + 2, py + 11),
                        (px - 2, py + 8), (px - 5.5, py + 11)])
    a.shape(snow, SNOW, 2.0)
    del pts


def clock(a: Art, x: float, y: float, r: float) -> None:
    a.shape(a.E(x - r * 0.7, y - r * 0.85, r * 0.32) + a.E(x + r * 0.7, y - r * 0.85, r * 0.32), RED, 2.0)
    a.shape(a.E(x, y, r), WHITE, 2.6)
    a.fill(a.E(x, y, r * 0.75), "#FFF6D6")
    a.line(a.poly([(x, y - r * 0.55), (x, y), (x + r * 0.42, y + r * 0.2)], close=False), OUTLINE, 2.4)
    a.dots([(x, y)], 1.4, RED)


# ==========================================================================================
# Dai (Dhaka Topi mascot)
# ==========================================================================================

def dhaka_topi(a: Art, cx: float, cy: float) -> None:
    """Dhaka topi sitting on a head centered at (cx, cy) (head rx 29, ry 27)."""
    shape = a.path([
        ("M", cx - 28, cy - 12), ("L", cx - 26.5, cy - 37.5), ("Q", cx - 26.2, cy - 41.2, cx - 22.6, cy - 41),
        ("L", cx + 23.4, cy - 36.2), ("Q", cx + 27, cy - 35.8, cx + 27.4, cy - 32.3), ("L", cx + 29, cy - 12),
        ("Q", cx, cy - 5.5, cx - 28, cy - 12), ("Z",),
    ])
    a.fill(shape, TOPI)

    def ytop(x_rel: float) -> float:
        # Slanted top edge reference (left high, right lower).
        return cy - 41 + (x_rel + 22.6) * (4.8 / 46.0)

    # Navy band with orange zigzag teeth.
    band = []
    for xr in (-29.0, 30.0):
        band.append((cx + xr, ytop(xr) + 10.5))
    band += [(cx + 30.0, ytop(30.0) + 17.5), (cx - 29.0, ytop(-29.0) + 17.5)]
    a.fill(a.poly(band), NAVY)
    zig = [(cx - 27.5, ytop(-27.5) + 16.2)]
    for i in range(10):
        x0 = -27.5 + i * 5.6
        zig += [(cx + x0 + 2.8, ytop(x0 + 2.8) + 11.8), (cx + x0 + 5.6, ytop(x0 + 5.6) + 16.2)]
    a.fill(a.poly(zig), ORANGE)
    # Diamonds row below the band, alternating white/yellow.
    dw, dy_ = "", ""
    for i in range(9):
        xr = -24 + i * 6.1
        yy = ytop(xr) + 21.5
        dmd = a.poly([(cx + xr, yy - 2.2), (cx + xr + 2.0, yy), (cx + xr, yy + 2.2), (cx + xr - 2.0, yy)])
        if i % 2 == 0:
            dw += dmd
        else:
            dy_ += dmd
    a.fill(dw, WHITE)
    a.fill(dy_, YELLOW)
    # Dotted top row: green + white.
    dots_g, dots_w = [], []
    for i in range(8):
        xr = -20 + i * 6.0
        (dots_g if i % 2 == 0 else dots_w).append((cx + xr, ytop(xr) + 5.2))
    a.dots(dots_g, 1.5, GREEN)
    a.dots(dots_w, 1.3, WHITE)
    a.line(shape, OUTLINE, OUTLINE_W)


def dai_head(a: Art, cx: float = 64, cy: float = 56, eye: str = "dot", mth: str = "smile",
             brow_tilt: float | None = None, blush: bool = True, topi: bool = True, tika: bool = False) -> None:
    # Ears
    a.shape(a.E(cx - 28.5, cy + 3, 5, 6.5) + a.E(cx + 28.5, cy + 3, 5, 6.5), SKIN)
    # Head
    a.shape(a.E(cx, cy, 29, 27), SKIN)
    # Sideburns under the topi
    hair = a.smooth([(cx - 28.5, cy - 12), (cx - 22, cy - 11), (cx - 23.5, cy - 4), (cx - 27.6, cy - 2.5)]) + \
        a.smooth([(cx + 28.5, cy - 12), (cx + 22, cy - 11), (cx + 23.5, cy - 4), (cx + 27.6, cy - 2.5)])
    a.fill(hair, HAIR)
    if topi:
        dhaka_topi(a, cx, cy)
    if blush:
        cheeks(a, cx - 17, cx + 17, cy + 11)
    eyes(a, eye, cx - 10.5, cx + 10.5, cy + 3)
    if brow_tilt is not None:
        brows(a, cx - 10.5, cx + 10.5, cy - 6, brow_tilt)
    # Nose
    a.line(a.smooth([(cx - 1.6, cy + 7.6), (cx, cy + 8.8), (cx + 1.6, cy + 7.6)], closed=False), SKIN_SH, 2.0)
    mouth(a, mth, cx, cy + 13.5)
    if tika:
        a.shape(a.path([("M", cx, cy - 13), ("Q", cx + 5.5, cy - 7, cx, cy - 0.5), ("Q", cx - 5.5, cy - 7, cx, cy - 13),
                        ("Z",)]), RED, 1.8)
        a.dots([(cx - 1.2, cy - 8.5), (cx + 1.4, cy - 5.5), (cx - 0.6, cy - 3.6)], 1.0, WHITE)


def dai_body(a: Art, cx: float = 64, top: float = 80, legs: bool = True) -> None:
    if legs:
        a.tube(a.poly([(cx - 9, top + 28), (cx - 9.5, top + 40)], close=False), DAURA, 10)
        a.tube(a.poly([(cx + 9, top + 28), (cx + 9.5, top + 40)], close=False), DAURA, 10)
        a.shape(a.E(cx - 11.5, top + 43.5, 7, 3.8) + a.E(cx + 11.5, top + 43.5, 7, 3.8), HAIR, 2.2)
    torso = a.path([("M", cx - 17, top), ("Q", cx - 21, top + 2, cx - 22, top + 12), ("L", cx - 23.5, top + 27),
                    ("Q", cx - 23.5, top + 32, cx - 19, top + 32), ("L", cx + 19, top + 32),
                    ("Q", cx + 23.5, top + 32, cx + 23.5, top + 27), ("L", cx + 22, top + 12),
                    ("Q", cx + 21, top + 2, cx + 17, top), ("Z",)])
    a.shape(torso, DAURA)
    vest_l = a.path([("M", cx - 17, top), ("Q", cx - 21, top + 2, cx - 22, top + 12), ("L", cx - 23.5, top + 27),
                     ("Q", cx - 23.5, top + 32, cx - 19, top + 32), ("L", cx - 8, top + 32), ("L", cx - 7.5, top + 14),
                     ("Z",)])
    vest_r = a.path([("M", cx + 17, top), ("Q", cx + 21, top + 2, cx + 22, top + 12), ("L", cx + 23.5, top + 27),
                     ("Q", cx + 23.5, top + 32, cx + 19, top + 32), ("L", cx + 8, top + 32), ("L", cx + 7.5, top + 14),
                     ("Z",)])
    a.shape(vest_l + vest_r, VEST)


def hand(a: Art, x: float, y: float, r: float = 5.2) -> None:
    a.shape(a.E(x, y, r), SKIN)


def open_palm(a: Art, x: float, y: float, rot: float = 0.0, skin: str = SKIN) -> None:
    """Open hand, fingers up, palm centered at (x, y)."""
    a.push(rotate=rot, about=(x, y), dx=x - 100.5, dy=y - 64)
    palm = a.path([("M", 93, 74), ("L", 93, 56), ("Q", 93, 53, 96, 53), ("Q", 98, 53, 98, 56), ("L", 98, 52),
                   ("Q", 98, 49, 100.5, 49), ("Q", 103, 49, 103, 52), ("L", 103, 54), ("Q", 103, 51.5, 105.5, 51.5),
                   ("Q", 108, 51.5, 108, 54.5), ("L", 108, 66), ("Q", 108, 76, 100, 77), ("Q", 93, 77, 93, 74),
                   ("Z",)])
    a.shape(palm, skin)
    a.pop()


def arm(a: Art, pts: Sequence[Point], sleeve: str = DAURA, w: float = 10.5) -> None:
    a.tube(a.smooth(list(pts), closed=False), sleeve, w)


def thumbs_up(a: Art, x: float, y: float, s: float = 1.0, skin: str = SKIN) -> None:
    """Fist with raised thumb; (x, y) is fist center."""
    a.shape(a.path([("M", x - 1.5 * s, y - 4.5 * s), ("L", x - 2.6 * s, y - 11.5 * s),
                    ("Q", x - 2.4 * s, y - 14.5 * s, x + 0.6 * s, y - 14 * s), ("Q", x + 3 * s, y - 13.4 * s,
                                                                                x + 3.2 * s, y - 10 * s),
                    ("L", x + 3.4 * s, y - 4.5 * s), ("Z",)]), skin, 2.2)
    a.shape(a.rrect(x - 6 * s, y - 6 * s, 12 * s, 12 * s, 4.2 * s), skin, 2.4)
    a.line(a.poly([(x - 5 * s, y - 1.4 * s), (x + 1.8 * s, y - 1.4 * s)], close=False) +
           a.poly([(x - 5 * s, y + 2.2 * s), (x + 1.8 * s, y + 2.2 * s)], close=False), SKIN_SH if skin == SKIN else
           PANDA_DARK, 1.6)


# ==========================================================================================
# Didi
# ==========================================================================================

def didi_head(a: Art, cx: float = 64, cy: float = 56, eye: str = "dot", mth: str = "smile",
              brow_tilt: float | None = None, flower: bool = True, holi: bool = False) -> None:
    # Hair back volume + bun
    a.shape(a.E(cx + 22, cy - 22, 9.5, 9), HAIR)
    a.shape(a.smooth([(cx - 31, cy + 2), (cx - 30, cy - 18), (cx - 16, cy - 31), (cx + 4, cy - 33),
                      (cx + 24, cy - 26), (cx + 32, cy - 10), (cx + 32, cy + 10), (cx + 27, cy + 22),
                      (cx - 27, cy + 22)]), HAIR)
    # Earrings (behind the face edge)
    a.shape(a.E(cx - 27.5, cy + 12, 2.6, 3.4) + a.E(cx + 27.5, cy + 12, 2.6, 3.4), GOLD, 1.8)
    # Face
    a.shape(a.E(cx, cy + 2, 26.5, 25), SKIN)
    # Fringe with centre parting
    fringe = a.path([("M", cx - 27.5, cy + 2), ("Q", cx - 26, cy - 22, cx, cy - 22.5), ("Q", cx + 26, cy - 22, cx + 27.5,
                                                                                         cy + 2),
                     ("Q", cx + 22, cy - 9, cx + 1, cy - 12.5), ("Q", cx, cy - 10.5, cx - 1, cy - 12.5),
                     ("Q", cx - 22, cy - 9, cx - 27.5, cy + 2), ("Z",)])
    a.shape(fringe, HAIR)
    a.fill(a.path([("M", cx - 16, cy - 17), ("Q", cx - 8, cy - 21, cx - 2, cy - 19.5)]) + "z", "#4D3328")
    # Sindoor-free simple tika
    a.shape(a.E(cx, cy - 6.5, 2.1, 3.0), RED, 1.4)
    if flower:
        marigold(a, cx - 22, cy - 18, 7.5)
    if holi:
        a.fill(a.E(cx - 16, cy + 11, 6, 4.5, rot=-20), "#B3FF4FA0")
        a.fill(a.E(cx + 17, cy + 8, 5.5, 4, rot=25), "#B34FC3F7")
        a.fill(a.E(cx + 10, cy - 13, 4, 2.6), "#B3FFD23F")
    else:
        cheeks(a, cx - 15.5, cx + 15.5, cy + 12, 4.6, 2.9)
    eyes(a, eye, cx - 9.5, cx + 9.5, cy + 4, 0.95)
    if eye in ("dot", "wink", "puppy"):
        # lashes
        a.line(a.poly([(cx - 13.2, cy + 0.4), (cx - 15, cy - 1.2)], close=False) +
               a.poly([(cx + 13.2, cy + 0.4), (cx + 15, cy - 1.2)], close=False), OUTLINE, 1.8)
    if brow_tilt is not None:
        brows(a, cx - 9.5, cx + 9.5, cy - 4, brow_tilt, 3.4)
    mouth(a, mth, cx, cy + 14, 0.9)


def didi_body(a: Art, cx: float = 64, top: float = 80) -> None:
    body = a.path([("M", cx - 14, top), ("Q", cx - 20, top + 2, cx - 22, top + 14), ("L", cx - 26, top + 40),
                   ("Q", cx, top + 45, cx + 26, top + 40), ("L", cx + 22, top + 14), ("Q", cx + 20, top + 2, cx + 14,
                                                                                          top), ("Z",)])
    a.shape(body, KURTA)
    # Gold trim at the hem and neckline + necklace
    a.line(a.path([("M", cx - 24.6, top + 35.5), ("Q", cx, top + 40.5, cx + 24.6, top + 35.5)]), KURTA_TRIM, 2.6)
    a.shape(a.path([("M", cx - 8, top + 0.5), ("Q", cx, top + 12, cx + 8, top + 0.5), ("Z",)]), SKIN, 2.0)
    a.line(a.path([("M", cx - 8.5, top + 1.5), ("Q", cx, top + 13.5, cx + 8.5, top + 1.5)]), GOLD, 2.2)
    a.fill(a.E(cx, top + 9.2, 2.2), GREEN)


# ==========================================================================================
# Red panda
# ==========================================================================================

def panda_head(a: Art, cx: float = 64, cy: float = 54, eye: str = "dot", mth: str = "cat",
               brow_tilt: float | None = None) -> None:
    # Ears
    for sgn in (-1, 1):
        ear = a.path([("M", cx + sgn * 18, cy - 20), ("Q", cx + sgn * 30, cy - 38, cx + sgn * 33, cy - 31),
                      ("Q", cx + sgn * 37, cy - 18, cx + sgn * 31, cy - 9), ("Z",)])
        a.shape(ear, PANDA)
        a.fill(a.path([("M", cx + sgn * 21, cy - 19), ("Q", cx + sgn * 29.5, cy - 32, cx + sgn * 31.5, cy - 27.5),
                       ("Q", cx + sgn * 33.5, cy - 19, cx + sgn * 29.5, cy - 12.5), ("Z",)]), PANDA_LIGHT)
    # Head (wide)
    a.shape(a.smooth([(cx - 34, cy + 4), (cx - 28, cy - 16), (cx, cy - 25), (cx + 28, cy - 16), (cx + 34, cy + 4),
                      (cx + 22, cy + 22), (cx, cy + 25), (cx - 22, cy + 22)]), PANDA)
    # White muzzle + cheek patches + eyebrow spots
    a.fill(a.smooth([(cx - 30.5, cy + 6), (cx - 18, cy + 2), (cx - 7, cy + 8), (cx, cy + 7), (cx + 7, cy + 8),
                     (cx + 18, cy + 2), (cx + 30.5, cy + 6), (cx + 19.5, cy + 20.5), (cx, cy + 23.2),
                     (cx - 19.5, cy + 20.5)]),
           PANDA_LIGHT)
    a.fill(a.E(cx - 12, cy - 10, 4.6, 3.2, rot=-12) + a.E(cx + 12, cy - 10, 4.6, 3.2, rot=12), PANDA_LIGHT)
    # Tear marks
    a.fill(a.path([("M", cx - 15, cy + 6), ("Q", cx - 11, cy + 12, cx - 13, cy + 18), ("Q", cx - 17, cy + 12, cx - 15,
                                                                                      cy + 6), ("Z",)]) +
           a.path([("M", cx + 15, cy + 6), ("Q", cx + 11, cy + 12, cx + 13, cy + 18), ("Q", cx + 17, cy + 12, cx + 15,
                                                                                      cy + 6), ("Z",)]),
           "#C4552A")
    eyes(a, eye, cx - 12, cx + 12, cy + 1, 1.0)
    if brow_tilt is not None:
        brows(a, cx - 12, cx + 12, cy - 9, brow_tilt, 3.4)
    # Nose
    a.fill(a.path([("M", cx - 3.4, cy + 8.4), ("Q", cx, cy + 7.2, cx + 3.4, cy + 8.4), ("Q", cx, cy + 13, cx - 3.4,
                                                                                         cy + 8.4), ("Z",)]), OUTLINE)
    if mth == "cat":
        a.line(a.smooth([(cx - 5, cy + 13), (cx - 2.5, cy + 15.5), (cx, cy + 12.2)], closed=False) +
               a.smooth([(cx, cy + 12.2), (cx + 2.5, cy + 15.5), (cx + 5, cy + 13)], closed=False), OUTLINE, 2.1)
    else:
        mouth(a, mth, cx, cy + 13.5, 0.9)


def panda_body(a: Art, cx: float = 64, top: float = 76, tail: bool = True) -> None:
    if tail:
        tail_d = a.smooth([(cx + 18, top + 32), (cx + 34, top + 30), (cx + 44, top + 16), (cx + 42, top + 2)],
                          closed=False)
        a.tube(tail_d, PANDA, 15)
        rings = a.E(cx + 37.5, top + 25, 5.6, 2.6, rot=-35) + a.E(cx + 43.2, top + 13, 5.4, 2.4, rot=-70)
        a.fill(rings, PANDA_DARK)
    body = a.smooth([(cx - 18, top + 2), (cx + 18, top + 2), (cx + 24, top + 22), (cx + 18, top + 38),
                     (cx - 18, top + 38), (cx - 24, top + 22)])
    a.shape(body, PANDA_DARK)
    a.fill(a.E(cx, top + 25, 11, 10), "#7A3A22")
    # Feet
    a.shape(a.E(cx - 11, top + 40, 8, 5) + a.E(cx + 11, top + 40, 8, 5), PANDA_DARK, 2.4)


def paw(a: Art, x: float, y: float, r: float = 5.6) -> None:
    a.shape(a.E(x, y, r), PANDA_DARK)


def panda_arm(a: Art, pts: Sequence[Point], w: float = 11.0) -> None:
    a.tube(a.smooth(list(pts), closed=False), PANDA_DARK, w)


# ==========================================================================================
# Momo
# ==========================================================================================

def momo_body(a: Art, cx: float = 64, cy: float = 78, s: float = 1.0, eye: str = "dot", mth: str = "open",
              brow_tilt: float | None = None, blush: bool = True, rot: float = 0.0) -> None:
    a.push(rotate=rot, about=(cx, cy), scale=s)
    body = a.smooth([(cx - 38, cy + 20), (cx - 40, cy + 4), (cx - 30, cy - 14), (cx - 13, cy - 27), (cx, cy - 34),
                     (cx + 13, cy - 27), (cx + 30, cy - 14), (cx + 40, cy + 4), (cx + 38, cy + 20), (cx + 20, cy + 26),
                     (cx - 20, cy + 26)])
    a.shape(body, MOMO)
    # Bottom shade
    a.fill(a.path([("M", cx - 37, cy + 15), ("Q", cx, cy + 26, cx + 37, cy + 15), ("Q", cx + 34, cy + 24.5, cx + 20,
                                                                                    cy + 25.5),
                   ("Q", cx, cy + 27.5, cx - 20, cy + 25.5), ("Q", cx - 34, cy + 24.5, cx - 37, cy + 15), ("Z",)]),
           MOMO_SH)
    # Pleats radiating from the top knot
    pleats = ""
    for dx, ex, ey in ((-4, -20, -8), (-2, -10, -12), (2, 10, -12), (4, 20, -8)):
        pleats += a.smooth([(cx + dx, cy - 30), (cx + (dx + ex) * 0.55, cy - 22), (cx + ex, cy + ey)], closed=False)
    a.line(pleats, "#D7BE95", 2.2)
    # Knot
    a.shape(a.smooth([(cx - 6, cy - 31), (cx - 3, cy - 38), (cx + 3, cy - 38), (cx + 6, cy - 31)]), MOMO, 2.4)
    # Highlight
    a.fill(a.E(cx - 24, cy - 4, 4, 7, rot=30), "#CCFFFFFF")
    if blush:
        cheeks(a, cx - 21, cx + 21, cy + 9, 5, 3.2)
    eyes(a, eye, cx - 12, cx + 12, cy + 3, 1.0)
    if brow_tilt is not None:
        brows(a, cx - 12, cx + 12, cy - 6, brow_tilt)
    mouth(a, mth, cx, cy + 10)
    a.pop()


def achar_bowl(a: Art, x: float, y: float, s: float = 1.0) -> None:
    a.push(about=(x, y), scale=s)
    a.shape(a.E(x, y, 15, 5), "#E4572E", 2.4)
    a.dots([(x - 4, y - 1), (x + 5, y), (x + 1, y - 2)], 1.1, "#FFB703")
    bowl = a.path([("M", x - 16.5, y), ("Q", x - 15, y + 15, x, y + 15), ("Q", x + 15, y + 15, x + 16.5, y),
                   ("Q", x, y + 6.5, x - 16.5, y), ("Z",)])
    a.shape(bowl, "#8C5A3C")
    a.line(a.path([("M", x - 11, y + 8.5), ("Q", x, y + 12, x + 11, y + 8.5)]), "#B07A55", 2.0)
    a.pop()


# ==========================================================================================
# Chiya glass
# ==========================================================================================

def chiya(a: Art, cx: float = 64, top: float = 44, eye: str = "happy", mth: str = "open", saucer: bool = True) -> None:
    bottom = top + 58
    if saucer:
        a.shape(a.E(cx, bottom + 4, 34, 7), "#F4F1EA", 2.4)
        a.fill(a.E(cx, bottom + 2.4, 24, 4), "#E1DACB")
    glass = a.path([("M", cx - 27, top), ("L", cx + 27, top), ("L", cx + 21, bottom - 4),
                    ("Q", cx + 20.5, bottom, cx + 16.5, bottom), ("L", cx - 16.5, bottom),
                    ("Q", cx - 20.5, bottom, cx - 21, bottom - 4), ("Z",)])
    a.shape(glass, GLASS)
    tea = a.path([("M", cx - 25.4, top + 8), ("Q", cx, top + 11, cx + 25.4, top + 8), ("L", cx + 20.6, bottom - 4.2),
                  ("Q", cx + 20, bottom - 1.6, cx + 16.4, bottom - 1.6), ("L", cx - 16.4, bottom - 1.6),
                  ("Q", cx - 20, bottom - 1.6, cx - 20.6, bottom - 4.2), ("Z",)])
    a.fill(tea, TEA)
    a.fill(a.path([("M", cx - 25.4, top + 8), ("Q", cx, top + 11, cx + 25.4, top + 8), ("Q", cx, top + 5, cx - 25.4,
                                                                                         top + 8), ("Z",)]),
           "#E3A66B")
    # Glass shine
    a.fill(a.path([("M", cx - 20, top + 14), ("L", cx - 16.5, top + 14), ("L", cx - 14, bottom - 8),
                   ("L", cx - 16.6, bottom - 8), ("Z",)]), "#80FFFFFF")
    a.line(glass, OUTLINE, OUTLINE_W)
    a.line(a.E(cx, top, 27, 2.8), OUTLINE, 2.2)
    cheeks(a, cx - 15, cx + 15, top + 35, 4.6, 2.9)
    eyes(a, eye, cx - 10, cx + 10, top + 27, 1.0)
    mouth(a, mth, cx, top + 34, 0.85)


# ==========================================================================================
# Diyo (Tihar clay lamp)
# ==========================================================================================

def diyo(a: Art, cx: float = 64, cy: float = 92, eye: str = "happy", mth: str = "open") -> None:
    # Glow
    a.fill(a.E(cx + 14, cy - 30, 18, 22), "#40FFD23F")
    # Flame at the spout
    flame = a.path([("M", cx + 22, cy - 46), ("C", cx + 30, cy - 34, cx + 32, cy - 26, cx + 24, cy - 18),
                    ("C", cx + 18, cy - 14, cx + 10, cy - 18, cx + 12, cy - 26),
                    ("C", cx + 13, cy - 32, cx + 20, cy - 36, cx + 22, cy - 46), ("Z",)])
    a.shape(flame, FLAME, 2.4)
    a.fill(a.path([("M", cx + 20.5, cy - 34), ("C", cx + 25, cy - 28, cx + 25, cy - 23, cx + 20.5, cy - 20),
                   ("C", cx + 16.5, cy - 22, cx + 16.5, cy - 27, cx + 20.5, cy - 34), ("Z",)]), FLAME_IN)
    # Lamp bowl (leaf-shaped with spout to the right)
    bowl = a.path([("M", cx - 40, cy - 14), ("Q", cx - 8, cy - 8, cx + 28, cy - 20), ("Q", cx + 22, cy - 10, cx + 16,
                                                                                       cy + 2),
                   ("Q", cx + 6, cy + 18, cx - 14, cy + 17), ("Q", cx - 34, cy + 14, cx - 40, cy - 14), ("Z",)])
    a.shape(bowl, CLAY)
    a.fill(a.path([("M", cx - 38, cy - 13), ("Q", cx - 8, cy - 7.4, cx + 26, cy - 19),
                   ("Q", cx - 8, cy - 13, cx - 38, cy - 13), ("Z",)]), "#7A2E14")
    # Decorative dots
    a.dots([(cx - 26, cy + 9), (cx - 6, cy + 12), (cx + 10, cy + 5)], 1.6, YELLOW)
    cheeks(a, cx - 24, cx + 6, cy + 3, 4.2, 2.6)
    eyes(a, eye, cx - 18, cx, cy - 1, 0.9)
    mouth(a, mth, cx - 9, cy + 4, 0.7)


def garland(a: Art, pts: Sequence[Point], r: float = 5.4) -> None:
    a.line(a.smooth(list(pts), closed=False), LEAF, 2.4)
    # Flowers sampled along the polyline, spaced so neighbours never overlap.
    seg = [math.hypot(pts[i + 1][0] - pts[i][0], pts[i + 1][1] - pts[i][1]) for i in range(len(pts) - 1)]
    total = sum(seg)
    n = max(2, int(total / (r * 2.25)))
    flowers, centers = "", []
    for k in range(n + 1):
        t = total * k / n
        acc = 0.0
        for i, L in enumerate(seg):
            if acc + L >= t or i == len(seg) - 1:
                u = (t - acc) / L if L else 0.0
                x = pts[i][0] + (pts[i + 1][0] - pts[i][0]) * u
                y = pts[i][1] + (pts[i + 1][1] - pts[i][1]) * u
                flowers += a.E(x, y, r)
                centers.append((x - r * 0.12, y - r * 0.12))
                break
            acc += L
    a.shape(flowers, MARIGOLD, 1.8)
    a.dots(centers, r * 0.42, MARIGOLD_DARK)


# ==========================================================================================
# Himal buddy (mountain character)
# ==========================================================================================

def himal(a: Art, cx: float = 64, base: float = 116, eye: str = "happy", mth: str = "open") -> None:
    body = a.path([("M", cx - 50, base), ("Q", cx - 30, base - 30, cx - 8, base - 70),
                   ("Q", cx, base - 80, cx + 8, base - 70), ("Q", cx + 30, base - 30, cx + 50, base),
                   ("Q", cx, base + 6, cx - 50, base), ("Z",)])
    a.shape(body, ROCK)
    a.fill(a.path([("M", cx + 6, base - 72), ("Q", cx + 30, base - 30, cx + 48, base - 1),
                   ("Q", cx + 28, base + 3, cx + 16, base + 2), ("Q", cx + 18, base - 40, cx + 6, base - 72), ("Z",)]),
           ROCK_SH)
    snow = a.path([("M", cx - 20, base - 46), ("Q", cx - 10, base - 66, cx - 6, base - 72),
                   ("Q", cx, base - 80, cx + 6, base - 72), ("Q", cx + 12, base - 62, cx + 20, base - 46),
                   ("Q", cx + 14, base - 42, cx + 10, base - 48), ("Q", cx + 5, base - 40, cx, base - 47),
                   ("Q", cx - 6, base - 40, cx - 10, base - 48), ("Q", cx - 15, base - 42, cx - 20, base - 46), ("Z",)])
    a.shape(snow, SNOW, 2.2)
    a.line(body, OUTLINE, OUTLINE_W)
    cheeks(a, cx - 17, cx + 17, base - 22, 5, 3.2)
    eyes(a, eye, cx - 11, cx + 11, base - 30, 1.05)
    mouth(a, mth, cx, base - 23, 0.95)


def firework(a: Art, x: float, y: float, r: float, color: str) -> None:
    d = ""
    for i in range(8):
        ang = math.radians(i * 45 + 9)
        d += a.poly([(x + math.cos(ang) * r * 0.42, y + math.sin(ang) * r * 0.42),
                     (x + math.cos(ang) * r, y + math.sin(ang) * r)], close=False)
    a.line(d, OUTLINE, 4.4)
    a.line(d, color, 2.2)
    a.shape(a.E(x, y, r * 0.2), WHITE, 1.6)
