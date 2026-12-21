#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Original Apache-2.0 kawaii chibi Momo Couple animated sticker pack (128x128 viewport).

Features two anthropomorphic steamed Nepali dumplings:
  * Male momo: warm pastel cream dumpling with folded dough pleats, pinched top knot,
    expressive stickman-style line arms, tiny feet, expressive eyes, rosy cheeks, and a
    miniature traditional Nepali Dhaka topi.
  * Female momo: matching warm pastel cream dumpling with folded dough pleats, pinched top knot,
    expressive stickman-style line arms, tiny feet, expressive eyes, rosy cheeks, a tiny red tika,
    cute rose bow, and subtle traditional Nepali gold jhumka & marigold accents.

Each of the 12 couple stickers generates two deterministic VectorDrawable keyframes:
  * ``akshar_sticker_<id>.xml``     (hero frame for static PNGs, keyboard tiles & primary loop phase)
  * ``akshar_sticker_<id>_alt.xml`` (secondary animation keyframe: blink, squish, kiss lean, blush, etc.)

No English text, no plates, no scenery, no watermarks, no third-party assets.
"""

from __future__ import annotations

import math
from typing import Callable, List, NamedTuple, Optional, Sequence, Tuple

from sticker_engine import OUTLINE, OUTLINE_W, Art

Point = Tuple[float, float]

# ---- Warm pastel kawaii palette (designed to quantize cleanly to #RGB / #ARGB) -------------
DOUGH = "#FFEEDD"         # Warm pastel steamed-dumpling cream -> #FED
DOUGH_SHADE = "#EECCBB"   # Soft underside cream dough shadow -> #ECB
PLEAT = "#CCA888"         # Delicate folded dough pleat creases -> #CA8
PEACH_BLUSH = "#BBFF9988" # Soft peach rosy cheeks -> #BF98
DEEP_BLUSH = "#DDFF7788"  # Extra rosy embarrassed / kiss blush -> #DF78
BLUSH_LINE = "#EE6677"    # Cute diagonal blush hatch lines -> #E67

WHITE = "#FFFFFF"
GOLD = "#FFCC44"          # Traditional Nepali gold jhumka & stars -> #FC4
GOLD_BRIGHT = "#FFEE66"   # Sparkle highlight -> #FE6
TOPI_RED = "#BB2233"      # Traditional Dhaka topi crimson -> #B23
TOPI_NAVY = "#223355"     # Dhaka topi band -> #235
TOPI_ORANGE = "#FFAA22"   # Dhaka topi marigold zigzag -> #FA2
TOPI_GREEN = "#33AA55"    # Dhaka topi woven dot -> #3A5

TIKA_RED = "#EE3344"      # Traditional red tika / rose / hearts -> #E34
BOW_PINK = "#EE5577"      # Female momo cute bow -> #E57
BOW_LIGHT = "#FF99AA"     # Bow soft highlight / soft hearts -> #F9A
HEART_RED = "#EE3355"     # Vibrant love heart -> #E35
HEART_PINK = "#FF7799"    # Pastel pink floating heart -> #F79
ROSE_LEAF = "#44AA55"     # Tiny rose stem & leaves -> #4A5

MOUTH_INK = "#882233"     # Warm burgundy open mouth -> #823
TONGUE_PINK = "#FF8899"   # Cute little tongue -> #F89
TEAR_BLUE = "#88DDFF"     # Tiny emotional sparkle tear / sweat -> #8DF

ACHAR_BOWL = "#AA5533"    # Tiny terracotta momo achar bowl -> #A53
ACHAR_RIM = "#CC7755"     # Bowl rim accent -> #C75
ACHAR_RED = "#EE5522"     # Nepali tomato-sesame momo achar -> #E52

BLANKET = "#AABBEE"       # Cozy pastel periwinkle blanket -> #ABE
BLANKET_SH = "#8899DD"    # Blanket soft fold shadow -> #89D
BLANKET_TRIM = "#FFEEDD"  # Scalloped cream blanket fold -> #FED
MOON_GOLD = "#FFDD66"     # Dreamy crescent moon -> #FD6


class CoupleSticker(NamedTuple):
    id: str
    text: str
    subtitle: str
    style_id: str
    animation_preset: str
    draw_base: Callable[[Art], None]
    draw_alt: Callable[[Art], None]


# ==========================================================================================
# Shared kawaii face parts & cultural accessories
# ==========================================================================================

def _mini_dhaka_topi(a: Art, cx: float, cy: float, s: float = 1.0, rot: float = -13.0) -> None:
    """Miniature traditional Nepali Dhaka topi perched jauntily on Male momo's crown."""
    a.push(rotate=rot, about=(cx, cy), scale=s)
    body = a.path([
        ("M", cx - 13.5, cy + 4.5),
        ("L", cx - 12.5, cy - 9.5),
        ("Q", cx - 12.2, cy - 11.8, cx - 9.8, cy - 11.5),
        ("L", cx + 10.2, cy - 8.6),
        ("Q", cx + 12.4, cy - 8.2, cx + 12.6, cy - 6.0),
        ("L", cx + 13.5, cy + 4.5),
        ("Q", cx, cy + 7.8, cx - 13.5, cy + 4.5),
        ("Z",),
    ])
    a.fill(body, TOPI_RED)

    def y_edge(xr: float) -> float:
        return cy - 11.5 + (xr + 10.0) * (2.9 / 20.0)

    band = a.poly([
        (cx - 12.8, y_edge(-12.8) + 4.4),
        (cx + 12.8, y_edge(12.8) + 4.4),
        (cx + 13.1, y_edge(13.1) + 9.4),
        (cx - 13.1, y_edge(-13.1) + 9.4),
    ])
    a.fill(band, TOPI_NAVY)

    zig: List[Point] = [(cx - 12.0, y_edge(-12.0) + 8.6)]
    for i in range(4):
        x0 = -12.0 + i * 6.0
        zig.append((cx + x0 + 3.0, y_edge(x0 + 3.0) + 5.0))
        zig.append((cx + x0 + 6.0, y_edge(x0 + 6.0) + 8.6))
    a.fill(a.poly(zig), TOPI_ORANGE)

    dw, dg = "", ""
    for i in range(4):
        xr = -8.4 + i * 5.6
        yy = y_edge(xr) + 12.4
        dmd = a.poly([(cx + xr, yy - 1.6), (cx + xr + 1.6, yy), (cx + xr, yy + 1.6), (cx + xr - 1.6, yy)])
        if i % 2 == 0:
            dw += dmd
        else:
            dg += dmd
    a.fill(dw, WHITE)
    a.fill(dg, GOLD_BRIGHT)

    a.dots([(cx - 6.0, y_edge(-6.0) + 2.5), (cx + 4.5, y_edge(4.5) + 2.5)], 1.0, TOPI_GREEN)
    a.dots([(cx - 0.8, y_edge(-0.8) + 2.5)], 0.9, WHITE)
    a.line(body, OUTLINE, 2.3)
    a.pop()


def _cute_bow(a: Art, cx: float, cy: float, s: float = 1.0, rot: float = 18.0) -> None:
    """Cute rose-pink bow with gold center on Female momo."""
    a.push(rotate=rot, about=(cx, cy), scale=s)
    tails = a.poly([(cx - 1.5, cy + 1.5), (cx - 6.2, cy + 8.6), (cx - 1.8, cy + 7.6), (cx, cy + 2.4)]) + \
        a.poly([(cx + 1.5, cy + 1.5), (cx + 6.2, cy + 8.6), (cx + 1.8, cy + 7.6), (cx, cy + 2.4)])
    a.shape(tails, BOW_PINK, 2.0)
    loops = a.path([
        ("M", cx - 1.0, cy),
        ("C", cx - 6.0, cy - 7.5, cx - 13.5, cy - 5.5, cx - 12.5, cy + 0.5),
        ("C", cx - 11.8, cy + 6.5, cx - 5.0, cy + 5.5, cx - 1.0, cy + 1.2),
        ("Z",),
    ]) + a.path([
        ("M", cx + 1.0, cy),
        ("C", cx + 6.0, cy - 7.5, cx + 13.5, cy - 5.5, cx + 12.5, cy + 0.5),
        ("C", cx + 11.8, cy + 6.5, cx + 5.0, cy + 5.5, cx + 1.0, cy + 1.2),
        ("Z",),
    ])
    a.shape(loops, BOW_PINK, 2.2)
    a.fill(a.E(cx - 7.4, cy - 1.0, 2.6, 1.4, rot=-15) + a.E(cx + 7.4, cy - 1.0, 2.6, 1.4, rot=15), BOW_LIGHT)
    a.shape(a.E(cx, cy + 0.4, 3.2, 3.0), GOLD, 2.0)
    a.dots([(cx - 0.8, cy - 0.5)], 0.8, WHITE)
    a.pop()


def _kawaii_eyes(
    a: Art,
    kind: str,
    lx: float,
    rx: float,
    y: float,
    s: float = 1.0,
    lashes: bool = False,
) -> None:
    """Expressive kawaii chibi eyes with crisp sparkle catchlights."""
    if kind == "kawaii":
        a.fill(a.E(lx, y, 3.8 * s, 4.6 * s) + a.E(rx, y, 3.8 * s, 4.6 * s), OUTLINE)
        a.dots([(lx + 1.2 * s, y - 1.6 * s), (rx + 1.2 * s, y - 1.6 * s)], 1.5 * s, WHITE)
        a.dots([(lx - 1.1 * s, y + 1.7 * s), (rx - 1.1 * s, y + 1.7 * s)], 0.75 * s, WHITE)
    elif kind == "puppy":
        a.fill(a.E(lx, y, 4.5 * s, 5.4 * s) + a.E(rx, y, 4.5 * s, 5.4 * s), OUTLINE)
        a.dots([(lx + 1.4 * s, y - 1.9 * s), (rx + 1.4 * s, y - 1.9 * s)], 1.9 * s, WHITE)
        a.dots([(lx - 1.3 * s, y + 2.0 * s), (rx - 1.3 * s, y + 2.0 * s)], 1.0 * s, WHITE)
        a.fill(a.E(lx, y + 3.4 * s, 2.2 * s, 1.0 * s) + a.E(rx, y + 3.4 * s, 2.2 * s, 1.0 * s), TEAR_BLUE)
    elif kind == "happy":
        d = "".join(
            a.path([("M", x - 4.0 * s, y + 1.2 * s), ("Q", x, y - 3.6 * s, x + 4.0 * s, y + 1.2 * s)])
            for x in (lx, rx)
        )
        a.line(d, OUTLINE, 2.5)
    elif kind in ("blink", "closed", "sleepy"):
        dip = 2.8 * s if kind == "sleepy" else 2.0 * s
        d = "".join(
            a.path([("M", x - 3.9 * s, y - 0.6 * s), ("Q", x, y + dip, x + 3.9 * s, y - 0.6 * s)])
            for x in (lx, rx)
        )
        a.line(d, OUTLINE, 2.4)
    elif kind == "squeeze":
        a.line(
            a.poly([(lx - 3.6 * s, y - 2.8 * s), (lx + 2.6 * s, y), (lx - 3.6 * s, y + 2.8 * s)], close=False) +
            a.poly([(rx + 3.6 * s, y - 2.8 * s), (rx - 2.6 * s, y), (rx + 3.6 * s, y + 2.8 * s)], close=False),
            OUTLINE, 2.5,
        )
    elif kind == "heart":
        a.shape(a.heart(lx, y + 0.5 * s, 5.7 * s) + a.heart(rx, y + 0.5 * s, 5.7 * s), HEART_RED, 1.8)
        a.dots([(lx - 1.8 * s, y - 1.1 * s), (rx - 1.8 * s, y - 1.1 * s)], 1.2 * s, WHITE)
    elif kind == "wink_r":
        a.fill(a.E(lx, y, 3.8 * s, 4.6 * s), OUTLINE)
        a.dots([(lx + 1.2 * s, y - 1.6 * s)], 1.5 * s, WHITE)
        a.line(
            a.poly([(rx + 3.6 * s, y - 2.6 * s), (rx - 2.6 * s, y), (rx + 3.6 * s, y + 2.6 * s)], close=False),
            OUTLINE, 2.5,
        )
    elif kind == "pout_l":
        a.shape(a.E(lx, y, 4.3 * s, 4.4 * s) + a.E(rx, y, 4.3 * s, 4.4 * s), WHITE, 2.0)
        a.fill(a.E(lx - 1.5 * s, y + 0.2 * s, 2.4 * s, 2.8 * s) + a.E(rx - 1.5 * s, y + 0.2 * s, 2.4 * s, 2.8 * s),
               OUTLINE)
        a.dots([(lx - 0.9 * s, y - 1.0 * s), (rx - 0.9 * s, y - 1.0 * s)], 0.9 * s, WHITE)
    elif kind == "peek_l":
        a.fill(a.E(lx - 0.8 * s, y, 3.6 * s, 4.4 * s) + a.E(rx - 0.8 * s, y, 3.6 * s, 4.4 * s), OUTLINE)
        a.dots([(lx - 1.8 * s, y - 1.5 * s), (rx - 1.8 * s, y - 1.5 * s)], 1.4 * s, WHITE)
        a.dots([(lx + 0.4 * s, y + 1.5 * s), (rx + 0.4 * s, y + 1.5 * s)], 0.7 * s, WHITE)
    elif kind == "shy":
        d = "".join(
            a.path([("M", x - 3.5 * s, y + 0.9 * s), ("Q", x, y - 2.4 * s, x + 3.5 * s, y + 0.9 * s)])
            for x in (lx, rx)
        )
        a.line(d, OUTLINE, 2.3)
    else:
        raise ValueError(f"Unknown eye kind: {kind}")

    if lashes and kind not in ("squeeze", "heart"):
        a.line(
            a.poly([(lx - 3.4 * s, y - 1.8 * s), (lx - 5.4 * s, y - 3.2 * s)], close=False) +
            a.poly([(rx + 3.4 * s, y - 1.8 * s), (rx + 5.4 * s, y - 3.2 * s)], close=False),
            OUTLINE, 1.8,
        )


def _kawaii_mouth(a: Art, kind: str, x: float, y: float, s: float = 1.0) -> None:
    if kind == "cat":
        a.line(
            a.path([
                ("M", x - 4.4 * s, y - 0.4 * s),
                ("Q", x - 2.2 * s, y + 2.8 * s, x, y + 0.1 * s),
                ("Q", x + 2.2 * s, y + 2.8 * s, x + 4.4 * s, y - 0.4 * s),
            ]),
            OUTLINE, 2.2,
        )
    elif kind == "smile":
        a.line(a.path([("M", x - 4.4 * s, y - 0.6 * s), ("Q", x, y + 3.8 * s, x + 4.4 * s, y - 0.6 * s)]),
               OUTLINE, 2.3)
    elif kind == "tiny_smile":
        a.line(a.path([("M", x - 2.8 * s, y - 0.2 * s), ("Q", x, y + 2.3 * s, x + 2.8 * s, y - 0.2 * s)]),
               OUTLINE, 2.1)
    elif kind == "open":
        w, h = 5.4 * s, 6.8 * s
        d = a.path([
            ("M", x - w, y),
            ("Q", x, y + 1.1 * s, x + w, y),
            ("Q", x + w * 0.85, y + h, x, y + h),
            ("Q", x - w * 0.85, y + h, x - w, y),
            ("Z",),
        ])
        a.shape(d, MOUTH_INK, 2.0)
        a.fill(a.E(x, y + h * 0.72, w * 0.5, h * 0.22), TONGUE_PINK)
    elif kind == "kiss":
        a.line(
            a.path([
                ("M", x + 1.2 * s, y - 2.4 * s),
                ("Q", x - 3.2 * s, y - 1.4 * s, x - 0.6 * s, y + 0.2 * s),
                ("Q", x - 3.2 * s, y + 1.8 * s, x + 1.2 * s, y + 2.8 * s),
            ]),
            OUTLINE, 2.2,
        )
    elif kind == "pout":
        a.line(a.path([("M", x - 3.2 * s, y + 1.6 * s), ("Q", x, y - 1.8 * s, x + 3.2 * s, y + 1.6 * s)]),
               OUTLINE, 2.3)
    elif kind == "o":
        a.shape(a.E(x, y + 1.8 * s, 2.6 * s, 3.2 * s), MOUTH_INK, 2.0)
    elif kind == "wavy":
        a.line(
            a.path([
                ("M", x - 4.4 * s, y + 1.0 * s),
                ("Q", x - 2.2 * s, y - 1.5 * s, x, y + 0.8 * s),
                ("Q", x + 2.2 * s, y - 1.5 * s, x + 4.4 * s, y + 1.0 * s),
            ]),
            OUTLINE, 2.1,
        )
    else:
        raise ValueError(f"Unknown mouth kind: {kind}")


def _brows(a: Art, lx: float, rx: float, y: float, tilt: float, s: float = 1.0) -> None:
    """tilt > 0 = worried/yearning; tilt < 0 = pouty/determined."""
    w = 3.2 * s
    a.line(
        a.poly([(lx - w, y + tilt * 0.55), (lx + w, y - tilt * 0.55)], close=False) +
        a.poly([(rx - w, y - tilt * 0.55), (rx + w, y + tilt * 0.55)], close=False),
        OUTLINE, 2.0,
    )


# ==========================================================================================
# Core Momo Couple character builders (consistent proportions + clean stickman line hands!)
# ==========================================================================================

def stick_arm(
    a: Art,
    pts: Sequence[Point],
    hand: str = "dot",  # "dot", "open", or "none"
    w: float = 2.6,
) -> None:
    """Clean, cute kawaii stickman-style dark-brown curved line arm & hand."""
    if len(pts) == 2:
        d = a.poly(pts, close=False)
    elif len(pts) == 3:
        d = a.path([("M", pts[0][0], pts[0][1]), ("Q", pts[1][0], pts[1][1], pts[2][0], pts[2][1])])
    else:
        d = a.smooth(list(pts), closed=False)
    a.line(d, OUTLINE, w)

    ex, ey = pts[-1]
    px, py = pts[-2]
    ang = math.atan2(ey - py, ex - px)
    if hand == "dot":
        a.dots([(ex, ey)], 1.9, OUTLINE)
    elif hand == "open":
        # Cute mini 3-finger stickman hand radiating cleanly from the wrist
        fingers = ""
        for delta, flen in ((-0.75, 2.7), (0.0, 3.1), (0.75, 2.7)):
            fa = ang + delta
            fingers += a.poly([(ex, ey), (ex + math.cos(fa) * flen, ey + math.sin(fa) * flen)], close=False)
        a.line(fingers, OUTLINE, 2.0)


def draw_momo_character(
    a: Art,
    cx: float,
    cy: float,
    role: str,  # "male" or "female"
    s: float = 0.80,
    rot: float = 0.0,
    eye: str = "kawaii",
    mth: str = "cat",
    brow_tilt: Optional[float] = None,
    deep_blush: bool = False,
    blush_lines: bool = False,
    puffed: bool = False,
    face_dx: float = 0.0,
    legs: bool = True,
    legs_lifted: bool = False,
    squish_x: float = 1.0,
    topi_rot: float = -13.0,
    topi_dy: float = 0.0,
    bow_rot: float = 18.0,
    jhumka: bool = True,
) -> None:
    """Draws either Male Momo (Dhaka topi) or Female Momo (red tika, cute bow, gold jhumka).

    Both share an unmistakable steamed Nepali dumpling silhouette, folded dough pleats,
    pinched top knot, warm pastel cream body, soft peach blush, and bold dark-brown outline.
    """
    a.push(rotate=rot, about=(cx, cy), scale=s)

    sx = squish_x

    # 1. Tiny cute stickman feet peeking neatly below the plump dumpling belly
    if legs:
        if legs_lifted:
            feet_d = (
                a.path([("M", cx - 10.5 * sx, cy + 22.0), ("Q", cx - 12.0 * sx, cy + 26.5, cx - 16.5 * sx, cy + 25.5)]) +
                a.path([("M", cx + 10.5 * sx, cy + 22.0), ("Q", cx + 12.0 * sx, cy + 26.5, cx + 16.5 * sx, cy + 25.5)])
            )
        else:
            feet_d = (
                a.poly([(cx - 10.0 * sx, cy + 22.0), (cx - 10.5 * sx, cy + 27.2), (cx - 15.0 * sx, cy + 27.6)], close=False) +
                a.poly([(cx + 10.0 * sx, cy + 22.0), (cx + 10.5 * sx, cy + 27.2), (cx + 15.0 * sx, cy + 27.6)], close=False)
            )
        a.line(feet_d, OUTLINE, 2.8)

    # 2. Female subtle traditional Nepali gold jhumka drops peeking softly at the sides
    if role == "female" and jhumka:
        jx = 31.4 * sx
        a.shape(a.E(cx - jx, cy + 5.2, 2.6, 3.0) + a.E(cx + jx, cy + 5.2, 2.6, 3.0), GOLD, 1.9)
        a.dots([(cx - jx, cy + 8.6), (cx + jx, cy + 8.6)], 1.2, TIKA_RED)

    # 3. Plump rounded steamed momo dumpling silhouette
    body = a.smooth([
        (cx - 31.8 * sx, cy + 8.0),
        (cx - 26.5 * sx, cy - 13.5),
        (cx, cy - 28.5),
        (cx + 26.5 * sx, cy - 13.5),
        (cx + 31.8 * sx, cy + 8.0),
        (cx + 18.5 * sx, cy + 22.0),
        (cx, cy + 23.8),
        (cx - 18.5 * sx, cy + 22.0),
    ])
    a.fill(body, DOUGH)

    shade = a.path([
        ("M", cx - 30.2 * sx, cy + 10.5),
        ("Q", cx, cy + 21.5, cx + 30.2 * sx, cy + 10.5),
        ("Q", cx + 24.5 * sx, cy + 21.8, cx, cy + 23.6),
        ("Q", cx - 24.5 * sx, cy + 21.8, cx - 30.2 * sx, cy + 10.5),
        ("Z",),
    ])
    a.fill(shade, DOUGH_SHADE)
    a.line(body, OUTLINE, OUTLINE_W)

    # 4. Delicate folded dough pleats radiating from the pinched crown
    pleats = ""
    for dx0, ex, ey in (
        (-5.0 * sx, -19.0 * sx, -11.5),
        (-2.5 * sx, -10.0 * sx, -15.0),
        (0.0, 0.0, -16.0),
        (2.5 * sx, 10.0 * sx, -15.0),
        (5.0 * sx, 19.0 * sx, -11.5),
    ):
        pleats += a.path([
            ("M", cx + dx0, cy - 26.8),
            ("Q", cx + (dx0 + ex) * 0.56, cy - 21.5, cx + ex, cy + ey),
        ])
    a.line(pleats, PLEAT, 2.0)

    # 5. Pinched ruffled top dough knot
    knot = a.path([
        ("M", cx - 7.8 * sx, cy - 26.8),
        ("Q", cx - 6.0 * sx, cy - 35.0, cx - 2.0 * sx, cy - 32.0),
        ("Q", cx, cy - 37.0, cx + 2.0 * sx, cy - 32.0),
        ("Q", cx + 6.0 * sx, cy - 35.0, cx + 7.8 * sx, cy - 26.8),
        ("Q", cx, cy - 25.0, cx - 7.8 * sx, cy - 26.8),
        ("Z",),
    ])
    a.shape(knot, DOUGH, 2.3)

    a.fill(a.E(cx - 20.0 * sx, cy - 6.5, 3.2, 5.4, rot=26), "#CCFFFFFF")

    # 6. Signature traditional Nepali accessories
    if role == "male":
        _mini_dhaka_topi(a, cx - 4.0 * sx, cy - 32.5 + topi_dy, s=1.0, rot=topi_rot)
    else:
        _cute_bow(a, cx + 13.5 * sx, cy - 25.5, s=1.0, rot=bow_rot)
        a.shape(a.E(cx + 21.2 * sx, cy - 17.6, 3.4), TOPI_ORANGE, 1.7)
        a.dots([(cx + 21.2 * sx, cy - 17.6)], 1.1, GOLD_BRIGHT)

    # 7. Expressive kawaii chibi face
    fx = cx + face_dx
    eye_y = cy - 1.4
    eye_sep = 11.2 * sx
    cheek_y = cy + 5.2
    cheek_sep = 18.8 * sx

    blush_color = DEEP_BLUSH if deep_blush else PEACH_BLUSH
    if puffed:
        a.shape(
            a.E(fx - cheek_sep + 1.0, cheek_y + 0.6, 6.6, 5.4) +
            a.E(fx + cheek_sep - 1.0, cheek_y + 0.6, 6.6, 5.4),
            DOUGH, 1.9,
        )
        a.fill(
            a.E(fx - cheek_sep + 1.0, cheek_y + 0.9, 5.1, 3.7) +
            a.E(fx + cheek_sep - 1.0, cheek_y + 0.9, 5.1, 3.7),
            DEEP_BLUSH,
        )
    else:
        a.fill(
            a.E(fx - cheek_sep, cheek_y, 5.4, 3.3) +
            a.E(fx + cheek_sep, cheek_y, 5.4, 3.3),
            blush_color,
        )
    if blush_lines:
        hatch = ""
        for side in (-1, 1):
            bx = fx + side * cheek_sep
            for ox in (-2.4, 0.0, 2.4):
                hatch += a.poly([(bx + ox - 1.0, cheek_y + 1.4), (bx + ox + 1.0, cheek_y - 1.4)], close=False)
        a.line(hatch, BLUSH_LINE, 1.5)

    if role == "female":
        a.shape(a.E(fx, eye_y - 7.0, 2.2, 2.6), TIKA_RED, 1.5)

    _kawaii_eyes(a, eye, fx - eye_sep, fx + eye_sep, eye_y, s=1.0, lashes=(role == "female"))
    if brow_tilt is not None:
        _brows(a, fx - eye_sep, fx + eye_sep, eye_y - 7.2, brow_tilt)
    _kawaii_mouth(a, mth, fx, cy + 5.6)

    a.pop()


# ==========================================================================================
# Romantic & playful props (100% vector, zero English letters)
# ==========================================================================================

def _heart(a: Art, x: float, y: float, s: float, color: str = HEART_RED, rot: float = 0.0) -> None:
    a.push(rotate=rot, about=(x, y))
    a.shape(a.heart(x, y, s), color, 2.0)
    a.fill(a.E(x - s * 0.42, y - s * 0.18, s * 0.22, s * 0.14, rot=-30), "#CCFFFFFF")
    a.pop()


def _sparkle(a: Art, x: float, y: float, r: float, color: str = GOLD_BRIGHT) -> None:
    a.shape(a.sparkle(x, y, r), color, 1.7)


def _star(a: Art, x: float, y: float, r: float, color: str = GOLD, rot: float = -18.0) -> None:
    a.shape(a.star(x, y, r, r * 0.48, n=5, rot=rot), color, 1.9)


def _mini_rose(a: Art, x: float, y: float, s: float = 1.0, rot: float = 20.0) -> None:
    """Cute tiny red rose offered by Male momo in फकाऊ न!"""
    a.push(rotate=rot, about=(x, y), scale=s)
    stem = a.path([("M", x, y + 2), ("Q", x - 1, y + 12, x - 3, y + 22)])
    a.line(stem, OUTLINE, 4.4)
    a.line(stem, ROSE_LEAF, 2.2)
    leaves = a.path([("M", x - 1.5, y + 14), ("Q", x - 9, y + 11, x - 9, y + 16), ("Q", x - 5, y + 19, x - 1.5, y + 15), ("Z",)]) + \
        a.path([("M", x - 1.0, y + 11), ("Q", x + 6.5, y + 7, x + 6.5, y + 12), ("Q", x + 3, y + 15, x - 1.0, y + 12), ("Z",)])
    a.shape(leaves, ROSE_LEAF, 1.8)
    bud = a.path([
        ("M", x - 6.2, y + 0.5),
        ("C", x - 7.5, y - 6.5, x - 2.0, y - 9.0, x, y - 8.2),
        ("C", x + 2.0, y - 9.0, x + 7.5, y - 6.5, x + 6.2, y + 0.5),
        ("Q", x, y + 4.2, x - 6.2, y + 0.5),
        ("Z",),
    ])
    a.shape(bud, TIKA_RED, 2.0)
    a.line(
        a.path([
            ("M", x - 3.4, y - 3.2),
            ("Q", x, y - 6.0, x + 3.0, y - 2.8),
            ("Q", x + 0.8, y - 0.4, x - 1.4, y - 2.2),
        ]),
        "#881122", 1.6,
    )
    a.dots([(x - 3.0, y - 5.0)], 1.0, BOW_LIGHT)
    a.pop()


def _mini_achar_bowl(a: Art, cx: float, cy: float, s: float = 1.0) -> None:
    """Tiny terracotta bowl of Nepali tomato-sesame momo achar (no plate!)."""
    a.push(about=(cx, cy), scale=s)
    a.shape(a.E(cx, cy, 13.5, 4.8), ACHAR_RED, 2.1)
    a.dots([(cx - 4.5, cy - 0.6), (cx + 4.0, cy + 0.4), (cx + 0.5, cy - 1.5)], 1.1, GOLD_BRIGHT)
    a.dots([(cx - 1.0, cy + 1.0), (cx + 6.0, cy - 0.8)], 0.9, ROSE_LEAF)
    bowl = a.path([
        ("M", cx - 14.5, cy),
        ("Q", cx - 13.5, cy + 13.5, cx, cy + 13.5),
        ("Q", cx + 13.5, cy + 13.5, cx + 14.5, cy),
        ("Q", cx, cy + 5.6, cx - 14.5, cy),
        ("Z",),
    ])
    a.shape(bowl, ACHAR_BOWL, 2.2)
    a.line(a.path([("M", cx - 9.5, cy + 7.2), ("Q", cx, cy + 10.4, cx + 9.5, cy + 7.2)]), ACHAR_RIM, 1.8)
    a.pop()


def _steam_curls(a: Art, xs: Sequence[float], y: float, h: float = 11.0, phase_flip: bool = False) -> None:
    d = ""
    for i, x in enumerate(xs):
        sgn = (-1 if phase_flip else 1) * (1 if i % 2 == 0 else -1)
        d += a.path([
            ("M", x, y),
            ("Q", x + 2.6 * sgn, y - h * 0.35, x, y - h * 0.55),
            ("Q", x - 2.6 * sgn, y - h * 0.8, x, y - h),
        ])
    a.line(d, "#CCBBAA", 3.6)
    a.line(d, WHITE, 1.8)


def _sweat_drop(a: Art, x: float, y: float, s: float = 2.8, rot: float = 15.0) -> None:
    a.shape(a.drop(x, y, s, rot), TEAR_BLUE, 1.7)
    a.dots([(x - s * 0.3, y + s * 0.1)], s * 0.25, WHITE)


def _pout_puff(a: Art, x: float, y: float, s: float = 1.0) -> None:
    """Cute kawaii scalloped steam-puff cloud for pouting (no English text)."""
    a.push(about=(x, y), scale=s)
    puff = a.path([
        ("M", x - 5.5, y + 3.5),
        ("C", x - 10.0, y + 2.5, x - 9.5, y - 4.5, x - 4.0, y - 4.8),
        ("C", x - 2.0, y - 9.2, x + 5.5, y - 8.5, x + 6.0, y - 3.5),
        ("C", x + 10.5, y - 2.2, x + 9.8, y + 4.8, x + 4.5, y + 4.5),
        ("Q", x, y + 6.5, x - 5.5, y + 3.5),
        ("Z",),
    ])
    a.shape(puff, WHITE, 2.0)
    a.line(a.path([("M", x - 3.5, y + 0.8), ("Q", x, y - 2.4, x + 3.5, y + 0.5)]), BOW_LIGHT, 1.8)
    a.dots([(x - 9.2, y + 7.2)], 1.6, WHITE)
    a.pop()


# ==========================================================================================
# 12 Momo Couple sticker compositions (Base + Alt animation keyframes)
# ==========================================================================================

# 1. माया गर्छु — hugging each other with floating hearts
def _s_maya_garchu(a: Art, alt: bool) -> None:
    hug_in = 1.8 if alt else 0.0
    tilt = 9.5 if alt else 7.0
    hy = -3.0 if alt else 0.0
    _heart(a, 64, 21 + hy, 9.2 if alt else 8.4, HEART_RED, rot=-4 if alt else 4)
    _heart(a, 34, 30 - hy * 0.5, 5.6, HEART_PINK, rot=-14)
    _heart(a, 96, 28 + hy * 0.5, 5.8, HEART_PINK, rot=14)
    _sparkle(a, 18, 46, 4.4 if alt else 3.6)
    _sparkle(a, 111, 44, 3.8 if alt else 4.5)

    # Cute stickman outer arms tucked gently at sides
    stick_arm(a, [(20, 93), (15, 98), (19, 102)], hand="dot")
    stick_arm(a, [(108, 93), (113, 98), (109, 102)], hand="dot")

    draw_momo_character(
        a, 44 + hug_in, 86, "male", s=0.80, rot=tilt,
        eye="happy", mth="cat", deep_blush=True, squish_x=0.95 if alt else 0.98,
    )
    draw_momo_character(
        a, 84 - hug_in, 86, "female", s=0.80, rot=-tilt,
        eye="happy", mth="cat", deep_blush=True, squish_x=0.95 if alt else 0.98,
    )
    # Clean stickman hugging arms wrapping warmly across each other's bellies!
    stick_arm(a, [(45, 97), (61, 101), (78, 96)], hand="dot")
    stick_arm(a, [(83, 99), (66, 103), (50, 99)], hand="dot")


# 2. म्वाऽऽ — female momo kissing the male momo, who blushes
def _s_mwaa(a: Art, alt: bool) -> None:
    lean = 2.4 if alt else 0.0
    _heart(a, 61, 30 - (3 if alt else 0), 9.6 if alt else 8.2, HEART_RED, rot=-10)
    _heart(a, 41, 21 + (2 if alt else 0), 5.2, HEART_PINK, rot=-18)
    _heart(a, 83, 20 - (2 if alt else 0), 4.8, HEART_PINK, rot=15)
    _sparkle(a, 20, 44, 4.4 if alt else 3.5)

    # Female momo's outer joyful stickman arm
    stick_arm(a, [(104 - lean, 92), (111 - lean, 96)], hand="dot")

    # Male momo on left — blushing deeply with cute surprised / squeezed shy blush eyes!
    draw_momo_character(
        a, 40, 88, "male", s=0.79, rot=-6.0 if alt else -4.0,
        eye="squeeze" if alt else "kawaii",
        mth="o" if not alt else "tiny_smile",
        deep_blush=True, blush_lines=True,
        topi_rot=-20.0 if alt else -15.0,
        topi_dy=-3.2 if alt else -1.5,
    )
    # Male momo's shy little stickman hands clasped at his tummy
    stick_arm(a, [(20, 94), (27, 101), (36, 100)], hand="dot")
    stick_arm(a, [(54, 96), (48, 101), (42, 100)], hand="dot")

    # Female momo on right — leaning in sweetly with closed eyes & puckered kiss mouth!
    draw_momo_character(
        a, 84 - lean, 87, "female", s=0.79, rot=-13.0 if alt else -10.0,
        eye="closed", mth="kiss",
        face_dx=-7.0, deep_blush=True,
    )
    # Female momo's gentle stickman hand resting lovingly on his shoulder
    stick_arm(a, [(68 - lean, 96), (62 - lean, 95), (58 - lean, 93)], hand="dot")


# 3. रिसाएँ है! — female momo turning away with puffed cheeks
def _s_risayen_hai(a: Art, alt: bool) -> None:
    _pout_puff(a, 108, 40 - (2 if alt else 0), s=1.02 if alt else 0.92)
    _sweat_drop(a, 19, 56 + (2 if alt else 0), s=3.0, rot=-20)
    _sparkle(a, 62, 34, 3.6 if alt else 3.0, HEART_PINK)

    stick_arm(a, [(16, 93), (10, 99)], hand="dot")

    # Male momo on left — peeking nervously & reaching out a coaxing open stickman hand!
    draw_momo_character(
        a, 37, 88, "male", s=0.78, rot=7.0 if alt else 5.0,
        eye="blink" if alt else "puppy",
        mth="wavy", brow_tilt=2.2, face_dx=3.5,
    )
    stick_arm(a, [(54, 93), (60, 91), (64, 89)], hand="open")

    # Female momo on right — turned away right, big puffed rosy cheeks, side-glancing pout!
    draw_momo_character(
        a, 90, 87 - (1.5 if alt else 0), "female", s=0.80, rot=9.0 if alt else 7.0,
        eye="blink" if alt else "pout_l",
        mth="pout", brow_tilt=-1.8,
        puffed=True, face_dx=4.5,
        squish_x=1.04 if alt else 1.0,
    )
    # Stubbornly crossed stickman arms cleanly below her puffed cheeks!
    stick_arm(a, [(76, 98), (88, 101), (99, 98)], hand="none")
    stick_arm(a, [(103, 98), (92, 102), (81, 99)], hand="none")


# 4. फकाऊ न! — male momo offering a tiny red rose
def _s_fakau_na(a: Art, alt: bool) -> None:
    _heart(a, 64, 27 - (2.5 if alt else 0), 6.2 if alt else 5.2, HEART_PINK, rot=8)
    _sparkle(a, 49, 41, 4.2 if alt else 3.4)
    _sparkle(a, 79, 37, 3.4 if alt else 4.2)

    stick_arm(a, [(16, 93), (10, 99)], hand="dot")
    stick_arm(a, [(112, 93), (118, 99)], hand="dot")

    # Male momo on left — earnestly offering a cute tiny red rose
    draw_momo_character(
        a, 36, 88, "male", s=0.78, rot=7.0 if alt else 5.0,
        eye="blink" if alt else "puppy",
        mth="smile", brow_tilt=1.2, face_dx=2.5,
    )

    # Female momo on right — shyly peeking at the rose and blushing softly
    draw_momo_character(
        a, 92, 88, "female", s=0.78, rot=-4.0 if alt else -2.0,
        eye="shy" if alt else "peek_l",
        mth="tiny_smile", face_dx=-3.5, deep_blush=True,
    )
    # Shy little stickman hand held cutely near her chin
    stick_arm(a, [(76, 96), (78, 92), (82, 93)], hand="dot")

    # Tiny red rose held cleanly in Male momo's outstretched stickman hand!
    _mini_rose(a, 66, 74 - (2 if alt else 0), s=1.05, rot=24.0 if alt else 16.0)
    stick_arm(a, [(53, 94), (59, 93), (64, 90)], hand="dot")


# 5. याद आयो — both reaching toward each other with emotional expressions
def _s_yaad_aayo(a: Art, alt: bool) -> None:
    reach = 2.0 if alt else 0.0
    _heart(a, 64, 62 - (2 if alt else 0), 8.2 if alt else 7.2, HEART_PINK, rot=0)
    _heart(a, 64, 30 - (2 if alt else 0), 5.4, HEART_RED, rot=-6 if alt else 6)
    _sparkle(a, 46, 36, 3.6)
    _sparkle(a, 82, 36, 3.6)

    stick_arm(a, [(15, 94), (9, 100)], hand="dot")
    stick_arm(a, [(113, 94), (119, 100)], hand="dot")

    draw_momo_character(
        a, 34 + reach * 0.5, 89, "male", s=0.77, rot=8.0,
        eye="blink" if alt else "puppy",
        mth="wavy", brow_tilt=2.5, face_dx=3.0,
    )
    draw_momo_character(
        a, 94 - reach * 0.5, 89, "female", s=0.77, rot=-8.0,
        eye="blink" if alt else "puppy",
        mth="wavy", brow_tilt=2.5, face_dx=-3.0,
    )
    if not alt:
        a.shape(a.drop(22, 90, 2.2, -25) + a.drop(106, 90, 2.2, 25), TEAR_BLUE, 1.5)
    # Yearning outstretched stickman arms with open reaching fingers!
    stick_arm(a, [(51, 93), (56, 91), (60 + reach, 89)], hand="open")
    stick_arm(a, [(77, 93), (72, 91), (68 - reach, 89)], hand="open")


# 6. मेरो मान्छे — holding hands with sparkling hearts
def _s_mero_manche(a: Art, alt: bool) -> None:
    lift = -3.0 if alt else 0.0
    _heart(a, 64, 24 + lift, 8.6 if alt else 7.8, HEART_RED, rot=0)
    _heart(a, 32, 32, 5.4, HEART_PINK, rot=-15)
    _heart(a, 96, 32, 5.4, HEART_PINK, rot=15)
    _sparkle(a, 46, 22, 4.6 if alt else 3.6)
    _sparkle(a, 82, 22, 3.6 if alt else 4.6)
    _sparkle(a, 64, 48 + lift, 4.4)

    # Outer joyful stickman arms raised with cute open hands!
    stick_arm(a, [(16, 89), (11, 84), (8, 78 + lift)], hand="open")
    stick_arm(a, [(112, 89), (117, 84), (120, 78 + lift)], hand="open")

    draw_momo_character(
        a, 37, 88 + (lift * 0.4), "male", s=0.78, rot=3.0,
        eye="happy" if alt else "kawaii",
        mth="open" if not alt else "cat",
    )
    draw_momo_character(
        a, 91, 88 + (lift * 0.4), "female", s=0.78, rot=-3.0,
        eye="happy" if alt else "kawaii",
        mth="open" if not alt else "cat",
    )
    # Sweetly holding hands in the center with a clasped heart above!
    stick_arm(a, [(56, 94), (60, 96), (64, 93 + lift)], hand="dot")
    stick_arm(a, [(72, 94), (68, 96), (64, 93 + lift)], hand="dot")
    _heart(a, 64, 78 + lift, 4.4, HEART_PINK)


# 7. नजिस्क न! — playful teasing and embarrassed blushing
def _s_najiska_na(a: Art, alt: bool) -> None:
    poke = 2.6 if alt else 0.0
    _sparkle(a, 62, 34, 4.4 if alt else 3.6, GOLD_BRIGHT)
    _heart(a, 96, 28 - (2 if alt else 0), 5.6, HEART_PINK, rot=16)
    _sparkle(a, 24, 38, 3.8, BOW_LIGHT)

    # Male momo's cheeky hand on hip
    stick_arm(a, [(17, 92), (11, 96), (17, 100)], hand="none")

    # Male momo on left — cheeky playful wink & mischievous cat smile!
    draw_momo_character(
        a, 37, 88, "male", s=0.78, rot=9.0 if alt else 6.0,
        eye="wink_r", mth="cat", face_dx=3.5,
    )

    # Female momo on right — embarrassed deep blush, shy squint, flustered stickman hands!
    draw_momo_character(
        a, 90, 88, "female", s=0.78, rot=7.0 if alt else 4.0,
        eye="squeeze" if alt else "shy",
        mth="wavy", deep_blush=True, blush_lines=True,
    )
    stick_arm(a, [(108, 93), (113, 89)], hand="open")
    stick_arm(a, [(77, 98), (81, 95), (84, 96)], hand="dot")

    # Male momo's teasing stickman arm playfully booping her rosy cheek!
    stick_arm(a, [(54, 92), (63 + poke, 89), (71 + poke, 91)], hand="dot")


# 8. लभ पर्‍यो — both falling in love with heart-shaped eyes
def _s_love_paryo(a: Art, alt: bool) -> None:
    hop = -2.2 if alt else 0.0
    _heart(a, 64, 20 + hop, 9.6 if alt else 8.4, HEART_RED, rot=0)
    _heart(a, 26, 28 - hop, 6.2, HEART_PINK, rot=-18)
    _heart(a, 102, 28 - hop, 6.2, HEART_PINK, rot=18)
    _heart(a, 46, 38 + hop, 4.2, HEART_RED, rot=-8)
    _heart(a, 82, 38 + hop, 4.2, HEART_RED, rot=8)
    _sparkle(a, 16, 54, 4.0 if alt else 3.2)
    _sparkle(a, 112, 54, 3.2 if alt else 4.0)

    draw_momo_character(
        a, 39, 88 + hop, "male", s=0.79, rot=6.0 if alt else 4.0,
        eye="heart", mth="open" if alt else "smile",
        deep_blush=True, legs_lifted=alt,
    )
    draw_momo_character(
        a, 89, 88 + hop, "female", s=0.79, rot=-6.0 if alt else -4.0,
        eye="heart", mth="open" if alt else "smile",
        deep_blush=True, legs_lifted=alt,
    )
    # Swooning stickman hands clasped cutely on their cheeks/tummies!
    stick_arm(a, [(19, 95 + hop), (24, 101 + hop), (31, 99 + hop)], hand="dot")
    stick_arm(a, [(56, 95 + hop), (51, 101 + hop), (45, 99 + hop)], hand="dot")
    stick_arm(a, [(72, 95 + hop), (77, 101 + hop), (83, 99 + hop)], hand="dot")
    stick_arm(a, [(109, 95 + hop), (104, 101 + hop), (97, 99 + hop)], hand="dot")


# 9. सँगै खाऔँ — sharing a tiny bowl of momo achar
def _s_sangai_khaun(a: Art, alt: bool) -> None:
    _steam_curls(a, [59, 64, 69], 77, h=12.0, phase_flip=alt)
    _heart(a, 64, 26 - (2 if alt else 0), 6.5, HEART_RED, rot=0)
    _sparkle(a, 24, 38, 4.2 if alt else 3.4)
    _sparkle(a, 104, 38, 3.4 if alt else 4.2)

    # Outer cheerful stickman arms raised in "yum!" excitement
    stick_arm(a, [(15, 91), (10, 85)], hand="open")
    stick_arm(a, [(113, 91), (118, 85)], hand="open")

    draw_momo_character(
        a, 35, 86 - (1.5 if alt else 0), "male", s=0.77, rot=5.0,
        eye="happy" if alt else "kawaii",
        mth="open", face_dx=2.0,
    )
    draw_momo_character(
        a, 93, 86 - (1.5 if alt else 0), "female", s=0.77, rot=-5.0,
        eye="happy" if alt else "kawaii",
        mth="open", face_dx=-2.0,
    )

    # Tiny terracotta bowl of Nepali tomato-sesame momo achar shared right between them!
    _mini_achar_bowl(a, 64, 99, s=1.06)
    stick_arm(a, [(48, 96), (50, 102), (53, 104)], hand="dot")
    stick_arm(a, [(80, 96), (78, 102), (75, 104)], hand="dot")


# 10. शुभरात्रि माया — sleeping together under a tiny blanket (NO English Zzz!)
def _s_shubharatri_maya(a: Art, alt: bool) -> None:
    breath = -1.8 if alt else 0.0
    moon = a.path([
        ("M", 26, 14),
        ("A", 13, 13, 0, 1, 0, 36, 36),
        ("A", 9.5, 9.5, 0, 1, 1, 26, 14),
        ("Z",),
    ])
    a.shape(moon, MOON_GOLD, 2.0)
    _star(a, 96, 22, 6.2 if alt else 5.2, GOLD_BRIGHT, rot=-15)
    _sparkle(a, 54, 22, 4.2 if alt else 3.4, GOLD_BRIGHT)
    _sparkle(a, 108, 38, 3.6 if alt else 4.4, GOLD_BRIGHT)
    _heart(a, 74, 28 + breath, 5.2, HEART_PINK, rot=8)

    draw_momo_character(
        a, 44, 80 + breath, "male", s=0.79, rot=6.0,
        eye="sleepy", mth="tiny_smile", legs=False,
    )
    draw_momo_character(
        a, 84, 80 + breath, "female", s=0.79, rot=-6.0,
        eye="sleepy", mth="tiny_smile", legs=False, jhumka=False,
    )

    by = 91.0 + breath * 0.7
    blanket_body = a.path([
        ("M", 16, by + 2),
        ("Q", 64, by - 5, 112, by + 2),
        ("Q", 116, by + 18, 106, by + 26),
        ("Q", 64, by + 32, 22, by + 26),
        ("Q", 12, by + 18, 16, by + 2),
        ("Z",),
    ])
    a.fill(blanket_body, BLANKET)
    a.fill(a.path([
        ("M", 19, by + 19),
        ("Q", 64, by + 25, 109, by + 19),
        ("Q", 104, by + 27, 64, by + 30),
        ("Q", 24, by + 27, 19, by + 19),
        ("Z",),
    ]), BLANKET_SH)
    a.line(blanket_body, OUTLINE, 2.5)
    trim = a.path([
        ("M", 15.5, by + 2),
        ("Q", 64, by - 6.5, 112.5, by + 2),
        ("L", 111.5, by + 9.2),
        ("Q", 64, by + 1.8, 16.5, by + 9.2),
        ("Z",),
    ])
    a.shape(trim, BLANKET_TRIM, 2.1)
    _star(a, 38, by + 17, 4.0, GOLD_BRIGHT)
    _heart(a, 64, by + 16, 4.0, HEART_PINK)
    _star(a, 90, by + 17, 4.0, GOLD_BRIGHT)


# 11. कति माया लागेको! — squeezing each other in an adorable hug
def _s_kati_maya_lageko(a: Art, alt: bool) -> None:
    sq = 0.90 if alt else 0.94
    dy = -2.0 if alt else 0.0
    _heart(a, 64, 19 + dy, 9.8 if alt else 8.8, HEART_RED, rot=0)
    _heart(a, 24, 34, 6.2, HEART_PINK, rot=-20)
    _heart(a, 104, 34, 6.2, HEART_PINK, rot=20)
    _sparkle(a, 42, 26, 4.6 if alt else 3.6)
    _sparkle(a, 86, 26, 3.6 if alt else 4.6)

    draw_momo_character(
        a, 47 + (1.5 if alt else 0), 87 + dy, "male", s=0.80, rot=12.0 if alt else 9.0,
        eye="squeeze", mth="cat", deep_blush=True, blush_lines=True,
        legs_lifted=True, squish_x=sq,
    )
    draw_momo_character(
        a, 81 - (1.5 if alt else 0), 87 + dy, "female", s=0.80, rot=-12.0 if alt else -9.0,
        eye="squeeze", mth="cat", deep_blush=True, blush_lines=True,
        legs_lifted=True, squish_x=sq,
    )
    # Tight affectionate stickman hugging arms wrapped snugly around each other!
    stick_arm(a, [(35, 96 + dy), (56, 100 + dy), (79, 95 + dy)], hand="dot")
    stick_arm(a, [(93, 98 + dy), (72, 103 + dy), (49, 98 + dy)], hand="dot")


# 12. मेरो जिग्री — cheerful high-five with bouncing stars
def _s_mero_jigri(a: Art, alt: bool) -> None:
    jump = -4.0 if alt else -1.0
    _star(a, 64, 20 + jump, 8.8 if alt else 7.6, GOLD, rot=-18 if alt else 0)
    _star(a, 34, 28 - jump * 0.5, 5.8, GOLD_BRIGHT, rot=15)
    _star(a, 94, 28 - jump * 0.5, 5.8, GOLD_BRIGHT, rot=-15)
    _sparkle(a, 18, 48, 4.6 if alt else 3.6, GOLD)
    _sparkle(a, 110, 48, 3.6 if alt else 4.6, GOLD)
    a.line(
        a.poly([(64, 49 + jump), (64, 43 + jump)], close=False) +
        a.poly([(56, 52 + jump), (51, 47 + jump)], close=False) +
        a.poly([(72, 52 + jump), (77, 47 + jump)], close=False),
        GOLD, 2.5,
    )

    # Outer joyful bouncing stickman arms
    stick_arm(a, [(15, 90 + jump), (10, 84 + jump), (7, 78 + jump)], hand="open")
    stick_arm(a, [(113, 90 + jump), (118, 84 + jump), (121, 78 + jump)], hand="open")
    # Inner raised stickman arms slapping together in an energetic high-five!
    stick_arm(a, [(54, 83 + jump), (58, 70 + jump), (62, 60 + jump)], hand="open")
    stick_arm(a, [(74, 83 + jump), (70, 70 + jump), (66, 60 + jump)], hand="open")

    draw_momo_character(
        a, 36, 89 + jump, "male", s=0.78, rot=5.0 if alt else 2.5,
        eye="happy" if alt else "kawaii",
        mth="open", legs_lifted=True,
    )
    draw_momo_character(
        a, 92, 89 + jump, "female", s=0.78, rot=-5.0 if alt else -2.5,
        eye="happy" if alt else "kawaii",
        mth="open", legs_lifted=True,
    )
    a.shape(a.E(64, 58 + jump, 4.0), GOLD_BRIGHT, 1.8)


# ==========================================================================================
# Complete 12-sticker Momo Couple catalog (exact Devanagari spellings preserved verbatim)
# ==========================================================================================

COUPLE_STICKERS: List[CoupleSticker] = [
    CoupleSticker(
        "couple_maya_garchu", "माया गर्छु", "I LOVE YOU",
        "CRIMSON_FESTIVE", "COUPLE_HUG_HEARTS",
        lambda a: _s_maya_garchu(a, False), lambda a: _s_maya_garchu(a, True),
    ),
    CoupleSticker(
        "couple_mwaa", "म्वाऽऽ", "MWAH",
        "CRIMSON_FESTIVE", "COUPLE_KISS_BLUSH",
        lambda a: _s_mwaa(a, False), lambda a: _s_mwaa(a, True),
    ),
    CoupleSticker(
        "couple_risayen_hai", "रिसाएँ है!", "I AM MAD",
        "MARIGOLD_TIHAR", "COUPLE_POUT_PUFF",
        lambda a: _s_risayen_hai(a, False), lambda a: _s_risayen_hai(a, True),
    ),
    CoupleSticker(
        "couple_fakau_na", "फकाऊ न!", "COAX ME",
        "CRIMSON_FESTIVE", "COUPLE_ROSE_OFFER",
        lambda a: _s_fakau_na(a, False), lambda a: _s_fakau_na(a, True),
    ),
    CoupleSticker(
        "couple_yaad_aayo", "याद आयो", "MISS YOU",
        "HIMALAYAN_BLUE", "COUPLE_YEARNING",
        lambda a: _s_yaad_aayo(a, False), lambda a: _s_yaad_aayo(a, True),
    ),
    CoupleSticker(
        "couple_mero_manche", "मेरो मान्छे", "MY PERSON",
        "CRIMSON_FESTIVE", "COUPLE_HOLD_HANDS",
        lambda a: _s_mero_manche(a, False), lambda a: _s_mero_manche(a, True),
    ),
    CoupleSticker(
        "couple_najiska_na", "नजिस्क न!", "STOP TEASING",
        "MARIGOLD_TIHAR", "COUPLE_TEASE_BLUSH",
        lambda a: _s_najiska_na(a, False), lambda a: _s_najiska_na(a, True),
    ),
    CoupleSticker(
        "couple_love_paryo", "लभ पर्\u200dयो", "FELL IN LOVE",
        "CRIMSON_FESTIVE", "COUPLE_HEART_EYES",
        lambda a: _s_love_paryo(a, False), lambda a: _s_love_paryo(a, True),
    ),
    CoupleSticker(
        "couple_sangai_khaun", "सँगै खाऔँ", "LET US EAT TOGETHER",
        "MARIGOLD_TIHAR", "COUPLE_SHARE_ACHAR",
        lambda a: _s_sangai_khaun(a, False), lambda a: _s_sangai_khaun(a, True),
    ),
    CoupleSticker(
        "couple_shubharatri_maya", "शुभ रात्रि माया", "GOOD NIGHT LOVE",
        "HIMALAYAN_BLUE", "COUPLE_SLEEP_COZY",
        lambda a: _s_shubharatri_maya(a, False), lambda a: _s_shubharatri_maya(a, True),
    ),
    CoupleSticker(
        "couple_kati_maya_lageko", "कति माया लागेको!", "SO MUCH LOVE",
        "CRIMSON_FESTIVE", "COUPLE_SQUISH_HUG",
        lambda a: _s_kati_maya_lageko(a, False), lambda a: _s_kati_maya_lageko(a, True),
    ),
    CoupleSticker(
        "couple_mero_jigri", "मेरो जिग्री", "MY BESTIE",
        "FOREST_EMERALD", "COUPLE_HIGH_FIVE",
        lambda a: _s_mero_jigri(a, False), lambda a: _s_mero_jigri(a, True),
    ),
]


def build_couple(sticker: CoupleSticker, alt: bool = False) -> Art:
    a = Art()
    (sticker.draw_alt if alt else sticker.draw_base)(a)
    return a
