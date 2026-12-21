#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Stdlib-only vector art engine for Akshar Nepali character stickers.

Provides:
  * ``Art``: a tiny drawing DSL whose shapes become Android VectorDrawable ``<path>`` elements.
  * ``parse_path``/``flatten``: an SVG/VectorDrawable path-data parser (M L H V C S Q T A Z, abs + rel).
  * ``rasterize``: a supersampled premultiplied-alpha rasterizer used for preview PNG contact sheets,
    so every committed drawable is visually verified from the *same* path data Android renders.
  * ``encode_png``: deterministic PNG encoder (zlib + struct only).
"""

from __future__ import annotations

import math
import re
import struct
import zlib
from typing import Dict, List, Optional, Sequence, Tuple

Point = Tuple[float, float]

VIEWPORT = 128
OUTLINE = "#3A2216"
OUTLINE_W = 2.6


# --------------------------------------------------------------------------------------
# Number / color formatting
# --------------------------------------------------------------------------------------

def fmt(v: float, nd: int = 1) -> str:
    """Compact number formatting with at most ``nd`` (0 or 1) decimals (".5", "-.5", "12")."""
    if nd == 0:
        s = str(int(round(v + 0.0)))
        return "0" if s == "-0" else s
    s = f"{round(v + 0.0, 1):.1f}"
    if s.endswith(".0"):
        s = s[:-2]
    if s.startswith("0."):
        s = s[1:]
    elif s.startswith("-0."):
        s = "-" + s[2:]
    if s in ("-0", ""):
        s = "0"
    return s


def short_color(c: Optional[str]) -> Optional[str]:
    """Quantize #RRGGBB / #AARRGGBB to the 3/4-digit #RGB / #ARGB forms Android accepts."""
    if c is None:
        return None
    r, g, b, a = parse_color(c)
    q = [format(int(round(v / 17.0)), "X") for v in (a, r, g, b)]
    return "#" + ("".join(q[1:]) if a == 255 else "".join(q))


def parse_color(c: str) -> Tuple[int, int, int, int]:
    s = c.strip().lstrip("#")
    if len(s) in (3, 4):
        s = "".join(ch * 2 for ch in s)
        if len(s) == 6:
            return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255
    if len(s) == 6:
        return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255
    if len(s) == 8:
        return int(s[2:4], 16), int(s[4:6], 16), int(s[6:8], 16), int(s[0:2], 16)
    raise ValueError(f"Bad color {c!r}")


# --------------------------------------------------------------------------------------
# Drawing DSL
# --------------------------------------------------------------------------------------

def quantize_width(w: float) -> float:
    """Snap outline-weight strokes to a few standard weights so more paths can merge."""
    if 1.7 <= w < 2.15:
        return 2.0
    if 2.15 <= w < 2.45:
        return 2.4
    if 2.45 <= w <= 2.8:
        return 2.6
    return round(w, 1)


class Op:
    __slots__ = ("d", "fill", "stroke", "sw")

    def __init__(self, d: str, fill: Optional[str], stroke: Optional[str], sw: float) -> None:
        self.d = d
        self.fill = fill
        self.stroke = stroke
        self.sw = sw


class Art:
    """Accumulates paths. Coordinates pass through a similarity transform stack."""

    def __init__(self) -> None:
        self.ops: List[Op] = []
        self._xf: List[Tuple[float, float, float, float]] = [(1.0, 0.0, 0.0, 0.0)]  # (cos*s, sin*s, tx, ty)

    # ---- transforms -------------------------------------------------------------
    def push(self, rotate: float = 0.0, about: Point = (64.0, 64.0), dx: float = 0.0, dy: float = 0.0,
             scale: float = 1.0) -> None:
        a, b, tx, ty = self._xf[-1]
        rad = math.radians(rotate)
        ca, sa = math.cos(rad) * scale, math.sin(rad) * scale
        px, py = about
        # local: p' = R*S*(p - about) + about + (dx, dy)
        lt_x = px + dx - (ca * px - sa * py)
        lt_y = py + dy - (sa * px + ca * py)
        # compose parent ∘ local
        na = a * ca - b * sa
        nb = b * ca + a * sa
        ntx = a * lt_x - b * lt_y + tx
        nty = b * lt_x + a * lt_y + ty
        self._xf.append((na, nb, ntx, nty))

    def pop(self) -> None:
        self._xf.pop()

    def T(self, x: float, y: float) -> Point:
        a, b, tx, ty = self._xf[-1]
        return (a * x - b * y + tx, b * x + a * y + ty)

    def _scale(self) -> float:
        a, b, _, _ = self._xf[-1]
        return math.hypot(a, b)

    def _rot(self) -> float:
        a, b, _, _ = self._xf[-1]
        return math.degrees(math.atan2(b, a))

    def _pt(self, x: float, y: float) -> str:
        X, Y = self.T(x, y)
        return f"{fmt(X)},{fmt(Y)}"

    # ---- path builders (return pathData strings) --------------------------------
    def E(self, cx: float, cy: float, rx: float, ry: Optional[float] = None, rot: float = 0.0) -> str:
        ry = rx if ry is None else ry
        s = self._scale()
        ang = rot + self._rot()
        rad = math.radians(ang)
        CX, CY = self.T(cx, cy)
        RX, RY = rx * s, ry * s
        ux, uy = math.cos(rad) * RX, math.sin(rad) * RX
        rr = fmt(ang % 180.0) if abs(RX - RY) > 1e-6 else "0"
        return (f"M{fmt(CX - ux)},{fmt(CY - uy)}"
                f"a{fmt(RX)},{fmt(RY)} {rr} 1,0 {fmt(2 * ux)},{fmt(2 * uy)}"
                f"a{fmt(RX)},{fmt(RY)} {rr} 1,0 {fmt(-2 * ux)},{fmt(-2 * uy)}z")

    def poly(self, pts: Sequence[Point], close: bool = True) -> str:
        out = "M" + self._pt(*pts[0]) + "".join("L" + self._pt(*p) for p in pts[1:])
        return out + ("z" if close else "")

    def smooth(self, pts: Sequence[Point], closed: bool = True, t: float = 1.0) -> str:
        """Catmull-Rom spline through points, emitted as cubic Béziers."""
        n = len(pts)
        if n < 2:
            raise ValueError("need >= 2 points")
        out = "M" + self._pt(*pts[0])
        rng = range(n) if closed else range(n - 1)
        for i in rng:
            if closed:
                p0, p1, p2, p3 = pts[(i - 1) % n], pts[i], pts[(i + 1) % n], pts[(i + 2) % n]
            else:
                p0 = pts[i - 1] if i > 0 else pts[i]
                p1, p2 = pts[i], pts[i + 1]
                p3 = pts[i + 2] if i + 2 < n else pts[i + 1]
            c1 = (p1[0] + (p2[0] - p0[0]) * t / 6.0, p1[1] + (p2[1] - p0[1]) * t / 6.0)
            c2 = (p2[0] - (p3[0] - p1[0]) * t / 6.0, p2[1] - (p3[1] - p1[1]) * t / 6.0)
            out += "C" + self._pt(*c1) + " " + self._pt(*c2) + " " + self._pt(*p2)
        return out + ("z" if closed else "")

    def path(self, cmds: Sequence[Tuple]) -> str:
        """Absolute command list: ('M',x,y) ('L',x,y) ('Q',x1,y1,x,y) ('C',x1,y1,x2,y2,x,y) ('Z',)."""
        out = ""
        for c in cmds:
            k = c[0]
            if k == "Z":
                out += "z"
                continue
            nums = c[1:]
            if k == "A":
                rx, ry, rot, large, sweep, x, y = nums
                s = self._scale()
                out += (f"A{fmt(rx * s)},{fmt(ry * s)} {fmt((rot + self._rot()) % 180.0)} "
                        f"{int(large)},{int(sweep)} {self._pt(x, y)}")
                continue
            pts = [self._pt(nums[i], nums[i + 1]) for i in range(0, len(nums), 2)]
            out += k + " ".join(pts)
        return out

    def rrect(self, x: float, y: float, w: float, h: float, r: float) -> str:
        r = min(r, w / 2, h / 2)
        return self.path([
            ("M", x + r, y), ("L", x + w - r, y), ("Q", x + w, y, x + w, y + r),
            ("L", x + w, y + h - r), ("Q", x + w, y + h, x + w - r, y + h),
            ("L", x + r, y + h), ("Q", x, y + h, x, y + h - r),
            ("L", x, y + r), ("Q", x, y, x + r, y), ("Z",),
        ])

    def star(self, cx: float, cy: float, r_out: float, r_in: float, n: int = 5, rot: float = -90.0) -> str:
        pts = []
        for i in range(n * 2):
            r = r_out if i % 2 == 0 else r_in
            ang = math.radians(rot + i * 180.0 / n)
            pts.append((cx + r * math.cos(ang), cy + r * math.sin(ang)))
        return self.poly(pts)

    def sparkle(self, cx: float, cy: float, r: float) -> str:
        """Four-point twinkle star with concave sides."""
        k = r * 0.22
        return self.path([
            ("M", cx, cy - r), ("Q", cx + k, cy - k, cx + r, cy), ("Q", cx + k, cy + k, cx, cy + r),
            ("Q", cx - k, cy + k, cx - r, cy), ("Q", cx - k, cy - k, cx, cy - r), ("Z",),
        ])

    def heart(self, cx: float, cy: float, s: float) -> str:
        return self.path([
            ("M", cx, cy + s * 0.9),
            ("C", cx - s * 1.25, cy + s * 0.05, cx - s * 0.95, cy - s * 0.95, cx, cy - s * 0.4),
            ("C", cx + s * 0.95, cy - s * 0.95, cx + s * 1.25, cy + s * 0.05, cx, cy + s * 0.9),
            ("Z",),
        ])

    def drop(self, cx: float, cy: float, s: float, rot: float = 0.0) -> str:
        """Teardrop (sweat / tear) pointing up, bulb centered at (cx, cy)."""
        self.push(rotate=rot, about=(cx, cy))
        d = self.path([
            ("M", cx, cy - s * 1.6),
            ("C", cx + s * 0.4, cy - s * 0.9, cx + s, cy - s * 0.4, cx + s, cy + s * 0.1),
            ("C", cx + s, cy + s * 0.7, cx + s * 0.5, cy + s, cx, cy + s),
            ("C", cx - s * 0.5, cy + s, cx - s, cy + s * 0.7, cx - s, cy + s * 0.1),
            ("C", cx - s, cy - s * 0.4, cx - s * 0.4, cy - s * 0.9, cx, cy - s * 1.6),
            ("Z",),
        ])
        self.pop()
        return d

    def dots(self, pts: Sequence[Point], r: float, color: str) -> None:
        """Round dots as tiny round-capped strokes (much smaller than arc circles)."""
        d = ""
        for x, y in pts:
            X, Y = self.T(x, y)
            d += f"M{fmt(X)},{fmt(Y)}h.1"
        self.line(d, color, 2 * r)

    # ---- op emitters ------------------------------------------------------------
    def fill(self, d: str, color: str) -> None:
        self.ops.append(Op(d, color, None, 0.0))

    def shape(self, d: str, color: str, w: float = OUTLINE_W, outline: str = OUTLINE) -> None:
        self.ops.append(Op(d, color, outline, quantize_width(w * self._scale())))

    def line(self, d: str, color: str = OUTLINE, w: float = OUTLINE_W) -> None:
        self.ops.append(Op(d, None, color, quantize_width(w * self._scale())))

    def tube(self, d: str, color: str, w: float, outline_w: float = OUTLINE_W) -> None:
        """Outlined limb: thick outline stroke with a narrower colored stroke on top."""
        self.line(d, OUTLINE, w)
        self.line(d, color, w - 2 * outline_w)

    # ---- serialization ----------------------------------------------------------
    def final_ops(self) -> List[Op]:
        """Minified + merged ops: exactly what is serialized to XML and rendered in previews."""
        merged: List[Op] = []
        prints: List[Spans] = []
        for op in self.ops:
            fp = footprint(op)
            target = -1
            # Walk back while the new op commutes with everything after the candidate
            # (footprints do not touch), looking for an identical style to merge into.
            for j in range(len(merged) - 1, -1, -1):
                prev = merged[j]
                touching = spans_intersect(prints[j], fp)
                if (prev.fill, prev.stroke, prev.sw) == (op.fill, op.stroke, op.sw) and \
                        (op.fill is None or not touching):
                    target = j
                    break
                if touching:
                    break
            if target >= 0:
                prev = merged[target]
                merged[target] = Op(prev.d + op.d, prev.fill, prev.stroke, prev.sw)
                prints[target] = union_spans(prints[target], fp)
                continue
            merged.append(Op(op.d, op.fill, op.stroke, op.sw))
            prints.append(fp)
        out = []
        for op in merged:
            x0, y0, x1, y1 = path_bbox(op.d)
            nd = 0 if min(x1 - x0, y1 - y0) >= LARGE_SHAPE and not _has_small_subpath(op.d) else 1
            out.append(Op(minify_path(op.d, nd), short_color(op.fill), short_color(op.stroke), op.sw))
        return out

    def to_vector_xml(self, comment: str) -> str:
        lines = [
            f"<!-- {comment} -->",
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"'
            f' android:width="{VIEWPORT}dp" android:height="{VIEWPORT}dp"'
            f' android:viewportWidth="{VIEWPORT}" android:viewportHeight="{VIEWPORT}">',
        ]
        for op in self.final_ops():
            attrs = []
            if op.fill:
                attrs.append(f'android:fillColor="{op.fill}"')
            if op.stroke:
                attrs.append(f'android:strokeColor="{op.stroke}"')
                attrs.append(f'android:strokeWidth="{fmt(op.sw)}"')
                if _has_open_subpath(op.d):
                    attrs.append('android:strokeLineCap="round"')
                if op.fill is None and _has_corners(op.d):
                    attrs.append('android:strokeLineJoin="round"')
            attrs.append(f'android:pathData="{op.d}"')
            lines.append("<path " + " ".join(attrs) + "/>")
        lines.append("</vector>")
        return "\n".join(lines) + "\n"

    def to_svg(self, size: int) -> str:
        parts = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {VIEWPORT} {VIEWPORT}" '
                 f'width="{size}" height="{size}">']
        for op in self.final_ops():
            a = [f'd="{op.d}"']
            if op.fill:
                r, g, b, al = parse_color(op.fill)
                a.append(f'fill="#{r:02x}{g:02x}{b:02x}"')
                if al < 255:
                    a.append(f'fill-opacity="{al / 255:.3f}"')
            else:
                a.append('fill="none"')
            if op.stroke:
                r, g, b, al = parse_color(op.stroke)
                a.append(f'stroke="#{r:02x}{g:02x}{b:02x}" stroke-width="{fmt(op.sw)}" '
                         f'stroke-linecap="round" stroke-linejoin="round"')
                if al < 255:
                    a.append(f'stroke-opacity="{al / 255:.3f}"')
            parts.append("<path " + " ".join(a) + "/>")
        parts.append("</svg>")
        return "".join(parts)


# --------------------------------------------------------------------------------------
# Path parsing & flattening
# --------------------------------------------------------------------------------------

_TOKEN = re.compile(r"[MmLlHhVvCcSsQqTtAaZz]|[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?")
_ARGC = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "S": 4, "Q": 4, "T": 2, "A": 7, "Z": 0}
VALID_COMMANDS = set("MmLlHhVvCcSsQqTtAaZz")


def tokenize(d: str) -> List[str]:
    stripped = _TOKEN.sub(" ", d).replace(",", " ").strip()
    if stripped:
        raise ValueError(f"Unexpected characters in pathData: {stripped!r}")
    return _TOKEN.findall(d)


def _arc_points(x1, y1, rx, ry, phi, fa, fs, x2, y2) -> List[Point]:
    if rx == 0 or ry == 0 or (x1 == x2 and y1 == y2):
        return [(x2, y2)]
    rx, ry = abs(rx), abs(ry)
    cp, sp = math.cos(math.radians(phi)), math.sin(math.radians(phi))
    dx, dy = (x1 - x2) / 2.0, (y1 - y2) / 2.0
    x1p, y1p = cp * dx + sp * dy, -sp * dx + cp * dy
    lam = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry)
    if lam > 1:
        s = math.sqrt(lam)
        rx, ry = rx * s, ry * s
    num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p
    den = rx * rx * y1p * y1p + ry * ry * x1p * x1p
    co = math.sqrt(max(0.0, num / den)) if den else 0.0
    if fa == fs:
        co = -co
    cxp, cyp = co * rx * y1p / ry, -co * ry * x1p / rx
    cx = cp * cxp - sp * cyp + (x1 + x2) / 2.0
    cy = sp * cxp + cp * cyp + (y1 + y2) / 2.0

    def ang(ux, uy, vx, vy):
        a = math.atan2(ux * vy - uy * vx, ux * vx + uy * vy)
        return a

    t1 = ang(1, 0, (x1p - cxp) / rx, (y1p - cyp) / ry)
    dt = ang((x1p - cxp) / rx, (y1p - cyp) / ry, (-x1p - cxp) / rx, (-y1p - cyp) / ry)
    if not fs and dt > 0:
        dt -= 2 * math.pi
    elif fs and dt < 0:
        dt += 2 * math.pi
    n = max(4, int(abs(dt) / (math.pi / 24)) + 1)
    out = []
    for i in range(1, n + 1):
        t = t1 + dt * i / n
        ex, ey = rx * math.cos(t), ry * math.sin(t)
        out.append((cp * ex - sp * ey + cx, sp * ex + cp * ey + cy))
    return out


def _cubic(p0, p1, p2, p3, n) -> List[Point]:
    out = []
    for i in range(1, n + 1):
        t = i / n
        mt = 1 - t
        a, b, c, d = mt * mt * mt, 3 * mt * mt * t, 3 * mt * t * t, t * t * t
        out.append((a * p0[0] + b * p1[0] + c * p2[0] + d * p3[0], a * p0[1] + b * p1[1] + c * p2[1] + d * p3[1]))
    return out


def _seg_count(*pts: Point) -> int:
    length = sum(math.hypot(pts[i + 1][0] - pts[i][0], pts[i + 1][1] - pts[i][1]) for i in range(len(pts) - 1))
    return max(3, min(40, int(length / 2.0) + 1))


def parse_path(d: str) -> List[Tuple[List[Point], bool]]:
    """Return list of (polyline points, closed) subpaths in viewport units."""
    toks = tokenize(d)
    i = 0
    cmd = None
    cx = cy = sx = sy = 0.0
    last_c2: Optional[Point] = None
    last_q: Optional[Point] = None
    subs: List[Tuple[List[Point], bool]] = []
    cur: List[Point] = []

    def nums(k):
        nonlocal i
        vals = []
        for _ in range(k):
            if i >= len(toks) or toks[i] in VALID_COMMANDS:
                raise ValueError(f"Missing numbers for {cmd} in {d[:60]!r}")
            vals.append(float(toks[i]))
            i += 1
        return vals

    while i < len(toks):
        if toks[i] in VALID_COMMANDS:
            cmd = toks[i]
            i += 1
        elif cmd is None:
            raise ValueError("pathData must start with a command")
        up = cmd.upper()
        rel = cmd.islower()
        if up == "Z":
            if cur:
                subs.append((cur, True))
            cur = []
            cx, cy = sx, sy
            last_c2 = last_q = None
            if i < len(toks) and toks[i] not in VALID_COMMANDS:
                raise ValueError("Numbers after Z")
            continue
        v = nums(_ARGC[up])
        ox, oy = (cx, cy) if rel else (0.0, 0.0)
        if up == "M":
            if cur:
                subs.append((cur, False))
            cx, cy = v[0] + ox, v[1] + oy
            sx, sy = cx, cy
            cur = [(cx, cy)]
            cmd = "l" if rel else "L"
            last_c2 = last_q = None
            continue
        if not cur:
            cur = [(cx, cy)]
        if up == "L":
            cx, cy = v[0] + ox, v[1] + oy
            cur.append((cx, cy))
            last_c2 = last_q = None
        elif up == "H":
            cx = v[0] + ox
            cur.append((cx, cy))
            last_c2 = last_q = None
        elif up == "V":
            cy = v[0] + (cy if rel else 0.0)
            cur.append((cx, cy))
            last_c2 = last_q = None
        elif up in ("C", "S"):
            if up == "C":
                p1 = (v[0] + ox, v[1] + oy)
                p2 = (v[2] + ox, v[3] + oy)
                p3 = (v[4] + ox, v[5] + oy)
            else:
                p1 = (2 * cx - last_c2[0], 2 * cy - last_c2[1]) if last_c2 else (cx, cy)
                p2 = (v[0] + ox, v[1] + oy)
                p3 = (v[2] + ox, v[3] + oy)
            cur.extend(_cubic((cx, cy), p1, p2, p3, _seg_count((cx, cy), p1, p2, p3)))
            last_c2 = p2
            last_q = None
            cx, cy = p3
        elif up in ("Q", "T"):
            if up == "Q":
                q = (v[0] + ox, v[1] + oy)
                p = (v[2] + ox, v[3] + oy)
            else:
                q = (2 * cx - last_q[0], 2 * cy - last_q[1]) if last_q else (cx, cy)
                p = (v[0] + ox, v[1] + oy)
            c1 = (cx + 2.0 / 3.0 * (q[0] - cx), cy + 2.0 / 3.0 * (q[1] - cy))
            c2 = (p[0] + 2.0 / 3.0 * (q[0] - p[0]), p[1] + 2.0 / 3.0 * (q[1] - p[1]))
            cur.extend(_cubic((cx, cy), c1, c2, p, _seg_count((cx, cy), q, p)))
            last_q = q
            last_c2 = None
            cx, cy = p
        elif up == "A":
            if v[3] not in (0.0, 1.0) or v[4] not in (0.0, 1.0):
                raise ValueError("Arc flags must be 0 or 1")
            ex, ey = v[5] + ox, v[6] + oy
            cur.extend(_arc_points(cx, cy, v[0], v[1], v[2], int(v[3]), int(v[4]), ex, ey))
            cx, cy = ex, ey
            last_c2 = last_q = None
    if cur:
        subs.append((cur, False))
    return subs


LARGE_SHAPE = 22.0  # shapes at least this big (viewport units) are emitted with integer precision
FOOTPRINT_SCALE = 3.0  # footprint raster resolution per viewport unit


def footprint(op: "Op") -> "Spans":
    """Conservative painted area of an op (fill + stroke, padded by one raster pixel)."""
    subs = parse_path(op.d)
    W = int(VIEWPORT * FOOTPRINT_SCALE) + 8
    parts: List[Spans] = []
    if op.fill:
        parts.append(fill_spans(subs, FOOTPRINT_SCALE, 4, 4, W))
    pad = 1.0 / FOOTPRINT_SCALE
    parts.append(stroke_spans(subs, (op.sw / 2.0 if op.stroke else 0.0) + pad, FOOTPRINT_SCALE, 4, 4, W))
    out: Spans = {}
    for part in parts:
        out = union_spans(out, part)
    return out


def union_spans(a: "Spans", b: "Spans") -> "Spans":
    out = dict(a)
    for r, ss in b.items():
        out[r] = _merge(list(out.get(r, [])) + list(ss)) if r in out else list(ss)
    return out


def spans_intersect(a: "Spans", b: "Spans") -> bool:
    if len(b) < len(a):
        a, b = b, a
    for r, sa in a.items():
        sb = b.get(r)
        if not sb:
            continue
        i = j = 0
        while i < len(sa) and j < len(sb):
            if sa[i][0] < sb[j][1] and sb[j][0] < sa[i][1]:
                return True
            if sa[i][1] <= sb[j][1]:
                i += 1
            else:
                j += 1
    return False


def path_bbox(d: str, pad: float = 0.0) -> Tuple[float, float, float, float]:
    xs: List[float] = []
    ys: List[float] = []
    for pts, _ in parse_path(d):
        for x, y in pts:
            xs.append(x)
            ys.append(y)
    return (min(xs) - pad, min(ys) - pad, max(xs) + pad, max(ys) + pad)


def _boxes_overlap(a: Tuple[float, float, float, float], b: Tuple[float, float, float, float]) -> bool:
    return not (a[2] < b[0] or b[2] < a[0] or a[3] < b[1] or b[3] < a[1])


def _has_small_subpath(d: str) -> bool:
    for pts, _ in parse_path(d):
        xs = [p[0] for p in pts]
        ys = [p[1] for p in pts]
        if min(max(xs) - min(xs), max(ys) - min(ys)) < LARGE_SHAPE:
            return True
    return False


def _has_open_subpath(d: str) -> bool:
    return any(not closed for _, closed in parse_path(d))


def _has_corners(d: str) -> bool:
    """True when a subpath has a straight segment meeting another segment (a visible joint)."""
    segs = 0
    has_line = False
    for up, _v in absolute_commands(d):
        if up == "M":
            segs, has_line = 0, False
        elif up == "Z":
            if has_line and segs >= 2:
                return True
        else:
            segs += 1
            has_line = has_line or up == "L"
            if has_line and segs >= 2:
                return True
    return False


def absolute_commands(d: str) -> List[Tuple[str, List[float]]]:
    """Normalize pathData to absolute (M L C Q A Z) commands without flattening curves."""
    toks = tokenize(d)
    i = 0
    cmd = None
    cx = cy = sx = sy = 0.0
    out: List[Tuple[str, List[float]]] = []
    while i < len(toks):
        if toks[i] in VALID_COMMANDS:
            cmd = toks[i]
            i += 1
        up = cmd.upper()
        rel = cmd.islower()
        if up == "Z":
            out.append(("Z", []))
            cx, cy = sx, sy
            continue
        if up not in ("M", "L", "H", "V", "C", "S", "Q", "A"):
            raise ValueError(f"minify does not support {cmd}")
        n = _ARGC[up]
        v = [float(t) for t in toks[i:i + n]]
        i += n
        if up == "S":
            if rel:
                v = [v[k] + (cx if k % 2 == 0 else cy) for k in range(4)]
            if out and out[-1][0] == "C":
                c2x, c2y = out[-1][1][2], out[-1][1][3]
                r1 = [2 * cx - c2x, 2 * cy - c2y]
            else:
                r1 = [cx, cy]
            v = r1 + v
            up, rel = "C", False
        if up in ("H", "V"):
            val = v[0] + ((cx if up == "H" else cy) if rel else 0.0)
            v = [val, cy] if up == "H" else [cx, val]
            up, rel = "L", False
        if up == "A":
            if rel:
                v[5] += cx
                v[6] += cy
            cx, cy = v[5], v[6]
        else:
            if rel:
                v = [v[k] + (cx if k % 2 == 0 else cy) for k in range(n)]
            cx, cy = v[-2], v[-1]
        if up == "M":
            sx, sy = cx, cy
            cmd = "l" if rel else "L"
        out.append((up, v))
    return out


def _join(nums: Sequence[str]) -> str:
    s = ""
    for k, n in enumerate(nums):
        if k > 0 and not n.startswith("-"):
            s += " "
        s += n
    return s


def minify_path(d: str, nd: int = 1) -> str:
    """Shortest of absolute/relative per command, S-shorthand for C1-continuous cubics,
    implicit command repetition and sign separators."""
    def F(v: float) -> str:
        return fmt(v, nd)

    out = ""
    last = None
    cx = cy = sx = sy = 0.0
    prev_c2: Optional[Point] = None
    for up, v in absolute_commands(d):
        if up == "Z":
            out += "z"
            last = "z"
            cx, cy = sx, sy
            prev_c2 = None
            continue
        rv = [float(F(x)) for x in v] if up != "A" else v
        emit_cmd = up
        vals = rv
        if up == "C":
            if prev_c2 is not None and abs(2 * cx - prev_c2[0] - rv[0]) <= (0.11 if nd else 1.01) and \
                    abs(2 * cy - prev_c2[1] - rv[1]) <= (0.11 if nd else 1.01):
                emit_cmd = "S"
                vals = rv[2:]
            prev_c2 = (rv[2], rv[3])
        else:
            prev_c2 = None
        if up == "L" and F(rv[1] - cy) == "0" and F(rv[0] - cx) == "0":
            continue  # drop zero-length straight segments
        if up == "L" and (F(rv[1] - cy) == "0" or F(rv[0] - cx) == "0"):
            horiz = F(rv[1] - cy) == "0"
            k = 0 if horiz else 1
            base = cx if horiz else cy
            sa, sr = F(rv[k]), F(rv[k] - base)
            hv = "H" if horiz else "V"
            letter, body = (hv.lower(), sr) if len(sr) < len(sa) else (hv, sa)
            out += ("" if (letter == last and body.startswith("-")) else (" " if letter == last else letter)) + body
            last = letter
            cx, cy = rv[-2], rv[-1]
            continue
        if up == "A":
            head = [F(v[0]), F(v[1]), F(v[2]), str(int(v[3])), str(int(v[4]))]
            ab = head + [F(v[5]), F(v[6])]
            rl = head + [F(v[5] - cx), F(v[6] - cy)]
        else:
            ab = [F(x) for x in vals]
            rl = [F(x - (cx if k % 2 == 0 else cy)) for k, x in enumerate(vals)]
        sa, sr = _join(ab), _join(rl)
        if up == "M":
            letter, body = ("m", sr) if (last is not None and len(sr) < len(sa)) else ("M", sa)
        elif len(sr) < len(sa):
            letter, body = emit_cmd.lower(), sr
        else:
            letter, body = emit_cmd, sa
        if letter == last and letter not in ("M", "m"):
            out += ("" if body.startswith("-") else " ") + body
        else:
            out += letter + body
        last = letter
        if up == "A":
            cx, cy = float(F(v[5])), float(F(v[6]))
        else:
            cx, cy = rv[-2], rv[-1]
        if up == "M":
            sx, sy = cx, cy
    return out


# --------------------------------------------------------------------------------------
# Rasterizer
# --------------------------------------------------------------------------------------

Spans = Dict[int, List[Tuple[int, int]]]


def _merge(spans: List[Tuple[int, int]]) -> List[Tuple[int, int]]:
    spans.sort()
    out: List[Tuple[int, int]] = []
    for a, b in spans:
        if out and a <= out[-1][1]:
            if b > out[-1][1]:
                out[-1] = (out[-1][0], b)
        else:
            out.append((a, b))
    return out


def fill_spans(subpaths: List[Tuple[List[Point], bool]], scale: float, ox: float, oy: float, W: int) -> Spans:
    """Nonzero-winding scanline spans at pixel-center sampling."""
    buckets: Dict[int, List[Tuple[float, float, float, int]]] = {}
    for pts, _closed in subpaths:
        n = len(pts)
        if n < 2:
            continue
        for k in range(n):
            x0, y0 = pts[k]
            x1, y1 = pts[(k + 1) % n]
            x0, y0, x1, y1 = x0 * scale + ox, y0 * scale + oy, x1 * scale + ox, y1 * scale + oy
            if y0 == y1:
                continue
            direction = 1 if y1 > y0 else -1
            if y0 > y1:
                x0, y0, x1, y1 = x1, y1, x0, y0
            r0 = max(0, int(math.ceil(y0 - 0.5)))
            r1 = min(W - 1, int(math.ceil(y1 - 0.5)) - 1)
            slope = (x1 - x0) / (y1 - y0)
            for r in range(r0, r1 + 1):
                buckets.setdefault(r, []).append((x0 + (r + 0.5 - y0) * slope, 0, 0, direction))
    out: Spans = {}
    for r, xs in buckets.items():
        xs.sort()
        wind = 0
        spans = []
        start = 0.0
        for x, _, _, dr in xs:
            prev = wind
            wind += dr
            if prev == 0 and wind != 0:
                start = x
            elif prev != 0 and wind == 0:
                a = max(0, int(math.ceil(start - 0.5)))
                b = min(W, int(math.ceil(x - 0.5)))
                if a < b:
                    spans.append((a, b))
        if spans:
            out[r] = _merge(spans)
    return out


def stroke_spans(subpaths: List[Tuple[List[Point], bool]], half_w: float, scale: float, ox: float, oy: float,
                 W: int) -> Spans:
    """Round-cap/round-join stroke as a union of per-segment capsules."""
    acc: Dict[int, List[Tuple[int, int]]] = {}
    hw = half_w * scale
    hw2 = hw * hw
    for pts, closed in subpaths:
        P = [(x * scale + ox, y * scale + oy) for x, y in pts]
        if closed and len(P) > 1:
            P = P + [P[0]]
        if len(P) == 1:
            P = P + [P[0]]
        for k in range(len(P) - 1):
            (x0, y0), (x1, y1) = P[k], P[k + 1]
            dx, dy = x1 - x0, y1 - y0
            L = math.hypot(dx, dy)
            if L > 1e-9:
                nx, ny = -dy / L * hw, dx / L * hw
                quad = [(x0 + nx, y0 + ny), (x1 + nx, y1 + ny), (x1 - nx, y1 - ny), (x0 - nx, y0 - ny)]
            else:
                quad = None
            ymin = min(y0, y1) - hw
            ymax = max(y0, y1) + hw
            r0 = max(0, int(math.ceil(ymin - 0.5)))
            r1 = min(W - 1, int(math.ceil(ymax - 0.5)) - 1)
            for r in range(r0, r1 + 1):
                yc = r + 0.5
                lo, hi = math.inf, -math.inf
                for (cx, cy) in ((x0, y0), (x1, y1)):
                    ddy = yc - cy
                    if ddy * ddy <= hw2:
                        h = math.sqrt(hw2 - ddy * ddy)
                        lo = min(lo, cx - h)
                        hi = max(hi, cx + h)
                if quad is not None:
                    for q in range(4):
                        (ax, ay), (bx, by) = quad[q], quad[(q + 1) % 4]
                        if (ay <= yc < by) or (by <= yc < ay):
                            xi = ax + (yc - ay) * (bx - ax) / (by - ay)
                            lo = min(lo, xi)
                            hi = max(hi, xi)
                if lo < hi:
                    a = max(0, int(math.ceil(lo - 0.5)))
                    b = min(W, int(math.ceil(hi - 0.5)))
                    if a < b:
                        acc.setdefault(r, []).append((a, b))
    return {r: _merge(s) for r, s in acc.items()}


class Raster:
    """Premultiplied RGBA planes at supersampled resolution."""

    def __init__(self, size: int, ss: int = 3) -> None:
        self.size = size
        self.ss = ss
        self.W = size * ss
        n = self.W * self.W
        self.r = bytearray(n)
        self.g = bytearray(n)
        self.b = bytearray(n)
        self.a = bytearray(n)

    def paint(self, spans: Spans, color: str, alpha_mul: float = 1.0) -> None:
        cr, cg, cb, ca = parse_color(color)
        al = int(round(ca * alpha_mul))
        if al <= 0:
            return
        W = self.W
        if al >= 255:
            for r, ss in spans.items():
                base = r * W
                for x0, x1 in ss:
                    n = x1 - x0
                    i0, i1 = base + x0, base + x1
                    self.r[i0:i1] = bytes((cr,)) * n
                    self.g[i0:i1] = bytes((cg,)) * n
                    self.b[i0:i1] = bytes((cb,)) * n
                    self.a[i0:i1] = b"\xff" * n
            return
        inv = 255 - al
        lr = bytes((cr * al + d * inv + 127) // 255 for d in range(256))
        lg = bytes((cg * al + d * inv + 127) // 255 for d in range(256))
        lb = bytes((cb * al + d * inv + 127) // 255 for d in range(256))
        la = bytes((255 * al + d * inv + 127) // 255 for d in range(256))
        for r, ss in spans.items():
            base = r * W
            for x0, x1 in ss:
                i0, i1 = base + x0, base + x1
                self.r[i0:i1] = self.r[i0:i1].translate(lr)
                self.g[i0:i1] = self.g[i0:i1].translate(lg)
                self.b[i0:i1] = self.b[i0:i1].translate(lb)
                self.a[i0:i1] = self.a[i0:i1].translate(la)

    def draw_ops(self, ops: Sequence[Op], scale: float, ox: float = 0.0, oy: float = 0.0,
                 override: Optional[str] = None, extra_stroke: float = 0.0, alpha_mul: float = 1.0) -> None:
        for op in ops:
            subs = parse_path(op.d)  # ops should be Art.final_ops() so previews match the XML
            if op.fill:
                self.paint(fill_spans(subs, scale, ox, oy, self.W), override or op.fill, alpha_mul)
            if op.stroke or extra_stroke > 0:
                w = (op.sw if op.stroke else 0.0) + extra_stroke
                if w > 0:
                    color = override or op.stroke or OUTLINE
                    self.paint(stroke_spans(subs, w / 2.0, scale, ox, oy, self.W), color, alpha_mul)

    def downsample(self) -> bytearray:
        """Box-filter to output size, un-premultiply, return straight RGBA bytes."""
        s, W, size = self.ss, self.W, self.size
        out = bytearray(size * size * 4)
        n = s * s
        for y in range(size):
            rows = [(y * s + k) * W for k in range(s)]
            for x in range(size):
                sr = sg = sb = sa = 0
                xs = x * s
                for base in rows:
                    i = base + xs
                    sr += sum(self.r[i:i + s])
                    sg += sum(self.g[i:i + s])
                    sb += sum(self.b[i:i + s])
                    sa += sum(self.a[i:i + s])
                o = (y * size + x) * 4
                if sa:
                    out[o] = min(255, sr * 255 // sa)
                    out[o + 1] = min(255, sg * 255 // sa)
                    out[o + 2] = min(255, sb * 255 // sa)
                    out[o + 3] = sa // n
        return out


def composite_over(dst: bytearray, dst_w: int, src: bytearray, src_w: int, src_h: int, ox: int, oy: int) -> None:
    """Straight-alpha source-over of src onto an opaque RGB(A) destination."""
    for y in range(src_h):
        for x in range(src_w):
            si = (y * src_w + x) * 4
            a = src[si + 3]
            if not a:
                continue
            di = ((y + oy) * dst_w + (x + ox)) * 4
            inv = 255 - a
            for c in range(3):
                dst[di + c] = (src[si + c] * a + dst[di + c] * inv + 127) // 255
            dst[di + 3] = 255


def _png_chunk(kind: bytes, payload: bytes) -> bytes:
    crc = zlib.crc32(kind)
    crc = zlib.crc32(payload, crc) & 0xFFFFFFFF
    return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", crc)


def encode_png(width: int, height: int, rgba: bytes) -> bytes:
    stride = width * 4
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        raw.extend(rgba[y * stride:(y + 1) * stride])
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + _png_chunk(b"IHDR", ihdr)
            + _png_chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + _png_chunk(b"IEND", b""))
