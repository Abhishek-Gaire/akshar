#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Deterministic stdlib-only artwork generator for Akshar built-in keyboard themes.

Produces six 1080x720 RGBA PNG background images under:
  app/src/main/assets/ime/theme/org.projectakshar.themes/images/

Themes:
  - everest.png        (Akshar Everest Day)
  - chandra_surya.png  (Akshar Chandra-Surya Night)
  - jhanda.png         (Akshar Jhanda Night)
  - rastriya.png       (Akshar Rastriya Day: hills, rhododendron, peaks only)
  - dhaka_topi.png     (Akshar Dhaka Topi Day)
  - daura.png          (Akshar Daura Day)
"""

from __future__ import annotations

import argparse
import math
import struct
import zlib
from pathlib import Path
from typing import Callable, Dict, List, Sequence, Tuple

WIDTH = 1080
HEIGHT = 720
SUPERSAMPLE = 3
MAX_MOTIF_ALPHA = 0.35

RGB = Tuple[int, int, int]
RGBA = Tuple[int, int, int, float]
Point = Tuple[float, float]

# National theme motif allowlist: colours and landscape/floral motifs only (no coat of arms).
RASTRIYA_MOTIFS: Tuple[str, ...] = ("hills", "rhododendron", "peaks")

DEFAULT_OUTPUT_DIR = (
    Path(__file__).resolve().parents[2]
    / "app"
    / "src"
    / "main"
    / "assets"
    / "ime"
    / "theme"
    / "org.projectakshar.themes"
    / "images"
)


def _hex_to_rgb(color: str) -> RGB:
    s = color.strip().lstrip("#")
    if len(s) != 6:
        raise ValueError(f"Expected 6-digit RGB hex color, got {color!r}")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))


def _motif_rgba(color: str, alpha: float) -> RGBA:
    if not (0.0 <= alpha <= MAX_MOTIF_ALPHA + 1e-9):
        raise ValueError(f"Motif alpha {alpha} exceeds MAX_MOTIF_ALPHA={MAX_MOTIF_ALPHA}")
    r, g, b = _hex_to_rgb(color)
    return (r, g, b, alpha)


def _make_blend_luts(sr: int, sg: int, sb: int, alpha_byte: int) -> Tuple[bytes, bytes, bytes]:
    inv = 255 - alpha_byte
    lut_r = bytes((sr * alpha_byte + d * inv + 127) // 255 for d in range(256))
    lut_g = bytes((sg * alpha_byte + d * inv + 127) // 255 for d in range(256))
    lut_b = bytes((sb * alpha_byte + d * inv + 127) // 255 for d in range(256))
    return lut_r, lut_g, lut_b


def _intersect_span_lists(
    span_lists: Sequence[Sequence[Tuple[int, int]]],
) -> List[Tuple[int, int]]:
    """Intersect multiple sorted lists of half-open integer intervals [x0, x1)."""
    if not span_lists:
        return []
    current = list(span_lists[0])
    for nxt in span_lists[1:]:
        if not current or not nxt:
            return []
        merged: List[Tuple[int, int]] = []
        i = 0
        j = 0
        while i < len(current) and j < len(nxt):
            lo = max(current[i][0], nxt[j][0])
            hi = min(current[i][1], nxt[j][1])
            if lo < hi:
                merged.append((lo, hi))
            if current[i][1] < nxt[j][1]:
                i += 1
            else:
                j += 1
        current = merged
    return current


class Canvas:
    """Tiny stdlib RGBA canvas backed by bytearrays with Nx supersampled anti-aliasing."""

    def __init__(self, width: int = WIDTH, height: int = HEIGHT, supersample: int = SUPERSAMPLE) -> None:
        self.width = width
        self.height = height
        self.supersample = max(1, supersample)
        size = width * height
        self._r = bytearray(size)
        self._g = bytearray(size)
        self._b = bytearray(size)
        self._a = bytearray(size)
        self._opaque = False
        self._row_uniform = [True] * height

    def _blend_pixel(self, idx: int, sr: int, sg: int, sb: int, sa: float) -> None:
        if sa <= 0.0:
            return
        if self._opaque:
            ai = int(sa * 255.0 + 0.5)
            if ai <= 0:
                return
            if ai >= 255:
                self._r[idx] = sr
                self._g[idx] = sg
                self._b[idx] = sb
                return
            inv = 255 - ai
            self._r[idx] = (sr * ai + self._r[idx] * inv + 127) // 255
            self._g[idx] = (sg * ai + self._g[idx] * inv + 127) // 255
            self._b[idx] = (sb * ai + self._b[idx] * inv + 127) // 255
            return

        da = self._a[idx] / 255.0
        if da <= 0.0:
            self._r[idx] = sr
            self._g[idx] = sg
            self._b[idx] = sb
            self._a[idx] = min(255, int(sa * 255.0 + 0.5))
            return

        out_a = sa + da * (1.0 - sa)
        if out_a <= 0.0:
            return
        w_src = sa / out_a
        w_dst = 1.0 - w_src
        self._r[idx] = min(255, int(sr * w_src + self._r[idx] * w_dst + 0.5))
        self._g[idx] = min(255, int(sg * w_src + self._g[idx] * w_dst + 0.5))
        self._b[idx] = min(255, int(sb * w_src + self._b[idx] * w_dst + 0.5))
        self._a[idx] = min(255, int(out_a * 255.0 + 0.5))

    def _blend_span_full(
        self,
        row_offset: int,
        x0: int,
        x1: int,
        sr: int,
        sg: int,
        sb: int,
        sa: float,
        luts: Tuple[bytes, bytes, bytes] | None,
    ) -> None:
        if x0 >= x1:
            return
        i0 = row_offset + x0
        i1 = row_offset + x1
        if self._opaque and luts is not None:
            lut_r, lut_g, lut_b = luts
            self._r[i0:i1] = self._r[i0:i1].translate(lut_r)
            self._g[i0:i1] = self._g[i0:i1].translate(lut_g)
            self._b[i0:i1] = self._b[i0:i1].translate(lut_b)
        else:
            for idx in range(i0, i1):
                self._blend_pixel(idx, sr, sg, sb, sa)

    def fill_gradient(
        self,
        stops: Sequence[Tuple[float, RGB]],
        y_start: int = 0,
        y_end: int | None = None,
        alpha: float = 1.0,
    ) -> None:
        """Fill a vertical multi-stop linear gradient across [y_start, y_end)."""
        if not stops or alpha <= 0.0:
            return
        ordered = sorted(stops, key=lambda item: item[0])
        y0 = max(0, y_start)
        y1 = self.height if y_end is None else min(self.height, y_end)
        if y0 >= y1:
            return
        span_h = max(1, (y1 - y0) - 1)
        w = self.width
        full_opaque = alpha >= 1.0 and y0 == 0 and y1 == self.height

        for y in range(y0, y1):
            t = (y - y0) / span_h if span_h > 0 else 0.0
            if t <= ordered[0][0]:
                cr, cg, cb = ordered[0][1]
            elif t >= ordered[-1][0]:
                cr, cg, cb = ordered[-1][1]
            else:
                cr, cg, cb = ordered[-1][1]
                for idx in range(len(ordered) - 1):
                    t0, c0 = ordered[idx]
                    t1, c1 = ordered[idx + 1]
                    if t0 <= t <= t1:
                        local = (t - t0) / (t1 - t0) if t1 > t0 else 0.0
                        cr = int(c0[0] + (c1[0] - c0[0]) * local + 0.5)
                        cg = int(c0[1] + (c1[1] - c0[1]) * local + 0.5)
                        cb = int(c0[2] + (c1[2] - c0[2]) * local + 0.5)
                        break

            row_start = y * w
            row_end = row_start + w
            if alpha >= 1.0:
                self._r[row_start:row_end] = bytes([cr]) * w
                self._g[row_start:row_end] = bytes([cg]) * w
                self._b[row_start:row_end] = bytes([cb]) * w
                self._a[row_start:row_end] = b"\xff" * w
                self._row_uniform[y] = True
            else:
                ai = int(alpha * 255.0 + 0.5)
                luts = _make_blend_luts(cr, cg, cb, ai) if self._opaque else None
                self._blend_span_full(row_start, 0, w, cr, cg, cb, alpha, luts)

        if full_opaque:
            self._opaque = True

    def fill_polygon(self, points: Sequence[Point], rgba: RGBA) -> None:
        """Rasterize a polygon with NxN supersampled anti-aliasing (even-odd rule)."""
        n = len(points)
        if n < 3:
            return
        sr, sg, sb, sa = rgba
        if sa <= 0.0:
            return

        ys = [p[1] for p in points]
        min_y = max(0, int(math.floor(min(ys))))
        max_y = min(self.height - 1, int(math.ceil(max(ys))))
        if min_y > max_y:
            return

        edges: List[Tuple[float, float, float, float, float]] = []
        for i in range(n):
            x0, y0 = points[i]
            x1, y1 = points[(i + 1) % n]
            if y0 == y1:
                continue
            if y0 > y1:
                x0, y0, x1, y1 = x1, y1, x0, y0
            edges.append((x0, y0, x1, y1, (x1 - x0) / (y1 - y0)))
        if not edges:
            return

        w = self.width
        ss = self.supersample
        inv_ss = 1.0 / ss
        total_samples = float(ss * ss)
        sub_x_offsets = tuple((k + 0.5) * inv_ss for k in range(ss))
        ai = int(sa * 255.0 + 0.5)
        luts = _make_blend_luts(sr, sg, sb, ai) if self._opaque else None

        for y in range(min_y, max_y + 1):
            sub_spans: List[List[Tuple[float, float]]] = []
            full_candidates: List[List[Tuple[int, int]]] = []
            any_span = False
            row_x_min = w
            row_x_max = 0

            for s in range(ss):
                sy = y + (s + 0.5) * inv_ss
                xs: List[float] = []
                for x0, y0, _, y1, slope in edges:
                    if y0 <= sy < y1:
                        xs.append(x0 + (sy - y0) * slope)
                if len(xs) < 2:
                    sub_spans.append([])
                    full_candidates.append([])
                    continue
                xs.sort()
                spans_s: List[Tuple[float, float]] = []
                full_s: List[Tuple[int, int]] = []
                for idx in range(0, len(xs) - 1, 2):
                    xa = max(0.0, xs[idx])
                    xb = min(float(w), xs[idx + 1])
                    if xb <= xa:
                        continue
                    any_span = True
                    spans_s.append((xa, xb))
                    bx0 = int(math.floor(xa))
                    bx1 = min(w, int(math.ceil(xb)))
                    if bx0 < row_x_min:
                        row_x_min = bx0
                    if bx1 > row_x_max:
                        row_x_max = bx1
                    fx0 = int(math.ceil(xa))
                    fx1 = int(math.floor(xb))
                    if fx0 < fx1:
                        full_s.append((fx0, fx1))
                sub_spans.append(spans_s)
                full_candidates.append(full_s)

            if not any_span:
                continue

            self._row_uniform[y] = False
            row_offset = y * w
            full_runs = _intersect_span_lists(full_candidates)

            for fx0, fx1 in full_runs:
                self._blend_span_full(row_offset, fx0, fx1, sr, sg, sb, sa, luts)

            # Build partial x-ranges outside full_runs within [row_x_min, row_x_max).
            partial_ranges: List[Tuple[int, int]] = []
            cursor = max(0, row_x_min)
            for fx0, fx1 in full_runs:
                if cursor < fx0:
                    partial_ranges.append((cursor, fx0))
                if fx1 > cursor:
                    cursor = fx1
            if cursor < min(w, row_x_max):
                partial_ranges.append((cursor, min(w, row_x_max)))

            for px0, px1 in partial_ranges:
                for x in range(px0, px1):
                    hits = 0
                    for spans_s in sub_spans:
                        if not spans_s:
                            continue
                        for xa, xb in spans_s:
                            if x + 1 <= xa:
                                break
                            if x >= xb:
                                continue
                            for ox in sub_x_offsets:
                                sx = x + ox
                                if xa <= sx < xb:
                                    hits += 1
                    if hits > 0:
                        self._blend_pixel(row_offset + x, sr, sg, sb, sa * (hits / total_samples))

    def fill_circle(self, cx: float, cy: float, radius: float, rgba: RGBA) -> None:
        """Rasterize a filled circle with NxN supersampled anti-aliasing."""
        if radius <= 0.0:
            return
        sr, sg, sb, sa = rgba
        if sa <= 0.0:
            return

        w = self.width
        min_y = max(0, int(math.floor(cy - radius)))
        max_y = min(self.height - 1, int(math.ceil(cy + radius)))
        if min_y > max_y:
            return

        ss = self.supersample
        inv_ss = 1.0 / ss
        total_samples = float(ss * ss)
        sub_offsets = tuple((k + 0.5) * inv_ss for k in range(ss))
        r2 = radius * radius
        ai = int(sa * 255.0 + 0.5)
        luts = _make_blend_luts(sr, sg, sb, ai) if self._opaque else None

        for y in range(min_y, max_y + 1):
            y_lo = y + sub_offsets[0]
            y_hi = y + sub_offsets[-1]
            if y_lo <= cy <= y_hi:
                dy_min = 0.0
            else:
                dy_min = min(abs(y_lo - cy), abs(y_hi - cy))
            if dy_min >= radius:
                continue

            dx_out = math.sqrt(r2 - dy_min * dy_min)
            bx0 = max(0, int(math.floor(cx - dx_out)))
            bx1 = min(w, int(math.ceil(cx + dx_out)))
            if bx0 >= bx1:
                continue

            self._row_uniform[y] = False
            row_offset = y * w

            dy_max = max(abs(y_lo - cy), abs(y_hi - cy))
            if dy_max < radius:
                dx_in = math.sqrt(r2 - dy_max * dy_max)
                fx0 = max(bx0, int(math.ceil(cx - dx_in)))
                fx1 = min(bx1, int(math.floor(cx + dx_in)))
            else:
                fx0 = bx1
                fx1 = bx0

            if fx0 < fx1:
                self._blend_span_full(row_offset, fx0, fx1, sr, sg, sb, sa, luts)
                edge_ranges = ((bx0, fx0), (fx1, bx1))
            else:
                edge_ranges = ((bx0, bx1),)

            dy_sq = tuple((y + oy - cy) ** 2 for oy in sub_offsets)
            for ex0, ex1 in edge_ranges:
                for x in range(ex0, ex1):
                    hits = 0
                    for ox in sub_offsets:
                        dx2 = (x + ox - cx) ** 2
                        for dy2 in dy_sq:
                            if dx2 + dy2 <= r2:
                                hits += 1
                    if hits > 0:
                        self._blend_pixel(row_offset + x, sr, sg, sb, sa * (hits / total_samples))

    def fill_pattern(
        self,
        tile_width: int,
        tile_height: int,
        draw_tile: Callable[["Canvas"], None],
        max_alpha: float = MAX_MOTIF_ALPHA,
    ) -> None:
        """Render a repeating supersampled pattern tile and composite it across the canvas."""
        if tile_width <= 0 or tile_height <= 0:
            return
        if max_alpha > MAX_MOTIF_ALPHA + 1e-9:
            raise ValueError(f"Pattern max_alpha {max_alpha} exceeds MAX_MOTIF_ALPHA={MAX_MOTIF_ALPHA}")

        tile = Canvas(tile_width, tile_height, supersample=self.supersample)
        draw_tile(tile)

        cap_byte = int(max_alpha * 255.0 + 0.5)
        if cap_byte < 255:
            for idx in range(len(tile._a)):
                if tile._a[idx] > cap_byte:
                    tile._a[idx] = cap_byte

        w = self.width
        h = self.height
        tw = tile_width
        th = tile_height
        repeats, rem = divmod(w, tw)

        for y in range(h):
            ty = y % th
            t_off = ty * tw
            row_off = y * w
            if self._opaque and self._row_uniform[y]:
                br = self._r[row_off]
                bg = self._g[row_off]
                bb = self._b[row_off]
                row_r = bytearray(tw)
                row_g = bytearray(tw)
                row_b = bytearray(tw)
                for tx in range(tw):
                    tidx = t_off + tx
                    ai = tile._a[tidx]
                    if ai == 0:
                        row_r[tx] = br
                        row_g[tx] = bg
                        row_b[tx] = bb
                    else:
                        inv = 255 - ai
                        row_r[tx] = (tile._r[tidx] * ai + br * inv + 127) // 255
                        row_g[tx] = (tile._g[tidx] * ai + bg * inv + 127) // 255
                        row_b[tx] = (tile._b[tidx] * ai + bb * inv + 127) // 255
                full_r = bytes(row_r) * repeats + bytes(row_r[:rem])
                full_g = bytes(row_g) * repeats + bytes(row_g[:rem])
                full_b = bytes(row_b) * repeats + bytes(row_b[:rem])
                self._r[row_off : row_off + w] = full_r
                self._g[row_off : row_off + w] = full_g
                self._b[row_off : row_off + w] = full_b
                self._row_uniform[y] = False
            else:
                self._row_uniform[y] = False
                for x in range(w):
                    tidx = t_off + (x % tw)
                    ai = tile._a[tidx]
                    if ai > 0:
                        self._blend_pixel(
                            row_off + x,
                            tile._r[tidx],
                            tile._g[tidx],
                            tile._b[tidx],
                            ai / 255.0,
                        )

    def to_rgba(self) -> bytearray:
        """Pack channel planes into a contiguous RGBA bytearray."""
        rgba = bytearray(self.width * self.height * 4)
        rgba[0::4] = self._r
        rgba[1::4] = self._g
        rgba[2::4] = self._b
        rgba[3::4] = self._a
        return rgba

    def to_png_bytes(self) -> bytes:
        return encode_png(self.width, self.height, self.to_rgba())


def _png_chunk(chunk_type: bytes, payload: bytes) -> bytes:
    crc = zlib.crc32(chunk_type)
    crc = zlib.crc32(payload, crc) & 0xFFFFFFFF
    return struct.pack(">I", len(payload)) + chunk_type + payload + struct.pack(">I", crc)


def encode_png(width: int, height: int, rgba: bytearray | bytes) -> bytes:
    """Encode an 8-bit RGBA bytearray into a deterministic PNG byte stream."""
    stride = width * 4
    if len(rgba) != stride * height:
        raise ValueError(f"Expected {stride * height} RGBA bytes, got {len(rgba)}")

    raw = bytearray((stride + 1) * height)
    mv = memoryview(rgba)
    for y in range(height):
        dst_off = y * (stride + 1)
        raw[dst_off] = 0  # Filter type 0 (None)
        raw[dst_off + 1 : dst_off + 1 + stride] = mv[y * stride : (y + 1) * stride]

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), level=9)
    return (
        b"\x89PNG\r\n\x1a\n"
        + _png_chunk(b"IHDR", ihdr)
        + _png_chunk(b"IDAT", idat)
        + _png_chunk(b"IEND", b"")
    )


def _scale_pts(canvas: Canvas, pts: Sequence[Point]) -> List[Point]:
    sx = canvas.width / float(WIDTH)
    sy = canvas.height / float(HEIGHT)
    return [(x * sx, y * sy) for x, y in pts]


def _ribbon_polygon(p0: Point, p1: Point, half_width: float) -> List[Point]:
    dx = p1[0] - p0[0]
    dy = p1[1] - p0[1]
    length = math.hypot(dx, dy)
    if length == 0.0:
        return [p0, p0, p0, p0]
    nx = -dy / length * half_width
    ny = dx / length * half_width
    return [
        (p0[0] + nx, p0[1] + ny),
        (p1[0] + nx, p1[1] + ny),
        (p1[0] - nx, p1[1] - ny),
        (p0[0] - nx, p0[1] - ny),
    ]


# ---------------------------------------------------------------------------
# Theme 1: Everest (Day) - dawn gradient + layered snow peaks bottom 40%
# ---------------------------------------------------------------------------
def _fill_soft_glow(
    canvas: Canvas,
    cx: float,
    cy: float,
    max_radius: float,
    color: str,
    step_alpha: float,
    rings: int = 6,
) -> None:
    """Render a soft radial glow using gentle graduated translucent circles."""
    sx = canvas.width / float(WIDTH)
    sy = canvas.height / float(HEIGHT)
    s_min = min(sx, sy)
    rgba = _motif_rgba(color, step_alpha)
    for i in range(rings, 0, -1):
        frac = i / float(rings)
        canvas.fill_circle(cx * sx, cy * sy, max_radius * frac * s_min, rgba)


def render_everest(canvas: Canvas) -> None:
    canvas.fill_gradient(
        [
            (0.00, _hex_to_rgb("#D4E3F3")),
            (0.36, _hex_to_rgb("#DCE8F5")),
            (0.58, _hex_to_rgb("#ECE6EC")),
            (0.76, _hex_to_rgb("#DFE7F2")),
            (1.00, _hex_to_rgb("#CDDDF0")),
        ]
    )

    # Soft Himalayan dawn sun glow behind the eastern ridge.
    _fill_soft_glow(canvas, 760.0, 440.0, 210.0, "#FFE4BD", step_alpha=0.032, rings=7)

    # Distant back range sitting strictly above the main ridge contour (flush with Everest shoulders).
    back_range_left = [
        (0, 588),
        (0, 540),
        (115, 488),
        (215, 515),
        (345, 456),
        (456, 501),  # flush on (420, 530) -> (540, 432)
        (420, 530),
        (310, 492),
        (185, 562),
        (95, 535),
    ]
    back_range_right = [
        (578, 457),  # flush on (540, 432) -> (638, 496)
        (640, 444),
        (735, 476),
        (865, 450),
        (985, 495),
        (1080, 468),
        (1080, 548),
        (965, 492),
        (855, 524),
        (745, 466),
        (638, 496),
    ]
    canvas.fill_polygon(_scale_pts(canvas, back_range_left), _motif_rgba("#5B82B0", 0.18))
    canvas.fill_polygon(_scale_pts(canvas, back_range_right), _motif_rgba("#5B82B0", 0.18))

    # Main Everest (Sagarmatha) + Nuptse + Lhotse snow ridge (bottom 40%, crest at y=432).
    main_range = [
        (0, 642),
        (0, 588),
        (95, 535),
        (185, 562),
        (310, 492),
        (420, 530),
        (540, 432),  # Sagarmatha central pyramid crest
        (638, 496),
        (745, 466),
        (855, 524),
        (965, 492),
        (1080, 548),
        (1080, 604),
        (930, 632),
        (775, 598),
        (610, 628),
        (445, 594),
        (295, 636),
        (145, 608),
    ]
    canvas.fill_polygon(_scale_pts(canvas, main_range), _motif_rgba("#2B5A94", 0.24))

    # Dawn-lit snow facets on the right/sunward flanks of major peaks.
    snow_facets = [
        [(540, 432), (638, 496), (590, 534), (552, 486)],
        [(745, 466), (855, 524), (798, 550), (754, 510)],
        [(310, 492), (390, 534), (344, 552), (316, 520)],
        [(965, 492), (1048, 544), (998, 560), (968, 525)],
        [(95, 535), (165, 566), (125, 580), (100, 556)],
    ]
    for facet in snow_facets:
        canvas.fill_polygon(_scale_pts(canvas, facet), _motif_rgba("#FFFFFF", 0.34))

    # Crisp snow ridge highlight along Everest's west shoulder.
    west_snow = [(540, 432), (512, 476), (534, 484), (548, 460)]
    canvas.fill_polygon(_scale_pts(canvas, west_snow), _motif_rgba("#F2F7FF", 0.28))

    # Foreground dark alpine foothills anchoring bottom edge (flush against main range).
    foothills = [
        (0, 720),
        (0, 642),
        (145, 608),
        (295, 636),
        (445, 594),
        (610, 628),
        (775, 598),
        (930, 632),
        (1080, 604),
        (1080, 720),
    ]
    canvas.fill_polygon(_scale_pts(canvas, foothills), _motif_rgba("#14284B", 0.24))


# ---------------------------------------------------------------------------
# Theme 2: Chandra-Surya (Night) - navy + crescent moon top-left, 12-ray sun top-right
# ---------------------------------------------------------------------------
def _crescent_polygon(
    cx: float,
    cy: float,
    outer_r: float,
    inner_r: float,
    inner_dy: float,
    steps: int = 40,
) -> List[Point]:
    """Construct a smooth upward-cradling Nepali crescent moon polygon."""
    # Solve circle-circle intersection for outer (0, 0, outer_r) and inner (0, inner_dy, inner_r).
    # x^2 + y^2 = R^2 and x^2 + (y - dy)^2 = r^2  =>  y = (R^2 - r^2 + dy^2) / (2 * dy)
    y_int = (outer_r * outer_r - inner_r * inner_r + inner_dy * inner_dy) / (2.0 * inner_dy)
    x_int = math.sqrt(max(1.0, outer_r * outer_r - y_int * y_int))

    # Outer lower arc from right horn (+x_int, y_int) through bottom (0, +outer_r) to left horn (-x_int, y_int).
    a_right = math.atan2(y_int, x_int)
    a_left = math.atan2(y_int, -x_int)
    if a_left < a_right:
        a_left += 2.0 * math.pi

    pts: List[Point] = []
    for i in range(steps + 1):
        ang = a_right + (a_left - a_right) * (i / steps)
        pts.append((cx + outer_r * math.cos(ang), cy + outer_r * math.sin(ang)))

    # Inner concave arc back from left horn to right horn around (cx, cy + inner_dy).
    b_left = math.atan2(y_int - inner_dy, -x_int)
    b_right = math.atan2(y_int - inner_dy, x_int)
    if b_left < b_right:
        b_left += 2.0 * math.pi

    for i in range(1, steps):
        ang = b_left - (b_left - b_right) * (i / steps)
        pts.append((cx + inner_r * math.cos(ang), cy + inner_dy + inner_r * math.sin(ang)))

    return pts


def _star_polygon(
    cx: float,
    cy: float,
    outer_r: float,
    inner_r: float,
    rays: int,
    start_angle_deg: float = -90.0,
) -> List[Point]:
    pts: List[Point] = []
    start = math.radians(start_angle_deg)
    step = math.pi / rays
    for i in range(rays * 2):
        r = outer_r if i % 2 == 0 else inner_r
        ang = start + i * step
        pts.append((cx + r * math.cos(ang), cy + r * math.sin(ang)))
    return pts


def render_chandra_surya(canvas: Canvas) -> None:
    canvas.fill_gradient(
        [
            (0.00, _hex_to_rgb("#071229")),
            (0.45, _hex_to_rgb("#0B1B3A")),
            (1.00, _hex_to_rgb("#11264E")),
        ]
    )

    sx = canvas.width / float(WIDTH)
    sy = canvas.height / float(HEIGHT)
    s_min = min(sx, sy)

    # Subtle deterministic starfield in upper sky.
    stars = (
        (320, 72, 2.0, 0.16),
        (415, 118, 1.7, 0.12),
        (510, 60, 2.3, 0.18),
        (605, 102, 1.8, 0.14),
        (695, 68, 2.1, 0.16),
        (760, 128, 1.6, 0.12),
        (365, 195, 1.8, 0.12),
        (540, 165, 2.0, 0.14),
        (655, 205, 1.6, 0.10),
        (260, 255, 1.7, 0.11),
        (815, 250, 1.7, 0.11),
        (470, 268, 1.5, 0.10),
    )
    for x, y, rad, alpha in stars:
        canvas.fill_circle(x * sx, y * sy, rad * s_min, _motif_rgba("#DCE8FF", alpha))

    # Top-left Chandra (crescent moon + subtle inner sunburst crest).
    moon_cx, moon_cy = 165.0, 145.0
    _fill_soft_glow(canvas, moon_cx, moon_cy, 128.0, "#A8C6FF", step_alpha=0.022, rings=6)

    crescent_pts = _crescent_polygon(moon_cx, moon_cy, outer_r=72.0, inner_r=58.0, inner_dy=-24.0)
    canvas.fill_polygon(_scale_pts(canvas, crescent_pts), _motif_rgba("#F3F6FF", 0.28))

    # Subtle 8-ray lunar crest seated gently in the cradle of the crescent.
    moon_crest = _star_polygon(moon_cx, moon_cy - 6.0, outer_r=31.0, inner_r=17.0, rays=8)
    canvas.fill_polygon(_scale_pts(canvas, moon_crest), _motif_rgba("#E4EEFF", 0.22))

    # Top-right Surya (12-ray sun).
    sun_cx, sun_cy = 915.0, 145.0
    _fill_soft_glow(canvas, sun_cx, sun_cy, 132.0, "#FFE0B0", step_alpha=0.024, rings=6)

    sun_pts = _star_polygon(sun_cx, sun_cy, outer_r=76.0, inner_r=45.0, rays=12)
    canvas.fill_polygon(_scale_pts(canvas, sun_pts), _motif_rgba("#F7EBD5", 0.26))
    canvas.fill_circle(sun_cx * sx, sun_cy * sy, 34.0 * s_min, _motif_rgba("#FFF5E4", 0.12))

    # Faint Himalayan ridge silhouette along very bottom edge to ground the night sky.
    horizon = [
        (0, 720),
        (0, 650),
        (190, 622),
        (370, 646),
        (540, 608),
        (725, 642),
        (910, 616),
        (1080, 644),
        (1080, 720),
    ]
    canvas.fill_polygon(_scale_pts(canvas, horizon), _motif_rgba("#DC143C", 0.10))


# ---------------------------------------------------------------------------
# Theme 3: Jhanda (Night) - crimson with blue double-pennant border stripes at edges
# ---------------------------------------------------------------------------
def render_jhanda(canvas: Canvas) -> None:
    canvas.fill_gradient(
        [
            (0.00, _hex_to_rgb("#820C20")),
            (0.50, _hex_to_rgb("#8E0E24")),
            (1.00, _hex_to_rgb("#750A1C")),
        ]
    )

    # Outer navy-shaded corner void outside the Nepali double-pennant silhouette on the right.
    outer_void = [
        (782, 0),
        (1080, 0),
        (1080, 720),
        (1072, 720),
        (868, 360),
        (1062, 360),
    ]
    canvas.fill_polygon(_scale_pts(canvas, outer_void), _motif_rgba("#00225A", 0.28))

    # Single continuous mitred royal-blue (#003893) double-pennant border frame (zero joint overlap).
    outer_frame = [
        # Outer boundary (clockwise)
        (0, 0),
        (782, 0),
        (1062, 360),
        (868, 360),
        (1072, 720),
        (0, 720),
        (0, 0),
        # Inner cutout (counter-clockwise, returns cleanly to start via even-odd rule)
        (26, 22),
        (26, 698),
        (1030, 698),
        (824, 336),
        (1012, 336),
        (768, 22),
        (26, 22),
    ]
    canvas.fill_polygon(_scale_pts(canvas, outer_frame), _motif_rgba("#003893", 0.35))

    # Delicate inner parallel double-pennant hairline accent stripe (single continuous mitred loop).
    inner_accent = [
        (38, 34),
        (760, 34),
        (986, 324),
        (802, 324),
        (1008, 686),
        (38, 686),
        (38, 34),
        (44, 40),
        (44, 680),
        (997, 680),
        (791, 318),
        (973, 318),
        (756, 40),
        (44, 40),
    ]
    canvas.fill_polygon(_scale_pts(canvas, inner_accent), _motif_rgba("#2B6AE0", 0.24))


# ---------------------------------------------------------------------------
# Theme 4: Rastriya (Day) - green hills bottom, white peaks, rhododendron dots ONLY
# ---------------------------------------------------------------------------
def _draw_rastriya_hills(canvas: Canvas) -> None:
    """Draw rolling green Mahabharat hills along the lower edge."""
    far_hills = [
        (0, 720),
        (0, 560),
        (130, 526),
        (265, 548),
        (415, 514),
        (560, 544),
        (715, 518),
        (875, 546),
        (1005, 524),
        (1080, 540),
        (1080, 720),
    ]
    near_hills = [
        (0, 720),
        (0, 616),
        (165, 584),
        (340, 618),
        (525, 588),
        (695, 622),
        (880, 582),
        (1080, 612),
        (1080, 720),
    ]
    canvas.fill_polygon(_scale_pts(canvas, far_hills), _motif_rgba("#3E7C4B", 0.20))
    canvas.fill_polygon(_scale_pts(canvas, near_hills), _motif_rgba("#285E36", 0.24))


def _draw_rastriya_rhododendron(canvas: Canvas) -> None:
    """Draw subtle Lali Gurans (rhododendron) dot clusters."""
    sx = canvas.width / float(WIDTH)
    sy = canvas.height / float(HEIGHT)
    s_min = min(sx, sy)

    # Clustered 5-petal dot blossoms in lower hillsides and delicate accents near top edges.
    blossoms = (
        (92.0, 646.0, 15.0, 0.32),
        (164.0, 672.0, 12.0, 0.28),
        (244.0, 650.0, 10.5, 0.26),
        (540.0, 668.0, 11.0, 0.26),
        (988.0, 648.0, 15.0, 0.32),
        (912.0, 672.0, 12.0, 0.28),
        (834.0, 652.0, 10.5, 0.26),
        (88.0, 82.0, 9.5, 0.24),
        (136.0, 64.0, 7.5, 0.19),
        (992.0, 82.0, 9.5, 0.24),
        (944.0, 64.0, 7.5, 0.19),
    )
    petal_angles = tuple(math.radians(a) for a in (-90, -18, 54, 126, 198))
    for cx, cy, size, alpha in blossoms:
        petal_r = size * 0.48
        offset_r = size * 0.62
        for ang in petal_angles:
            px = (cx + math.cos(ang) * offset_r) * sx
            py = (cy + math.sin(ang) * offset_r) * sy
            canvas.fill_circle(px, py, petal_r * s_min, _motif_rgba("#C8102E", alpha))
        canvas.fill_circle(cx * sx, cy * sy, size * 0.26 * s_min, _motif_rgba("#D49B2A", min(alpha, 0.26)))


def _draw_rastriya_peaks(canvas: Canvas) -> None:
    """Draw crisp white Himalayan snow peaks rising cleanly above the hills."""
    # Base contour follows the upper valley line (y=514..548) so peaks sit cleanly behind the hills.
    peaks_shadow = [
        (0, 560),
        (120, 442),
        (240, 488),
        (365, 396),
        (485, 466),
        (600, 382),
        (720, 464),
        (845, 410),
        (965, 476),
        (1080, 434),
        (1080, 540),
        (1005, 524),
        (875, 546),
        (715, 518),
        (560, 544),
        (415, 514),
        (265, 548),
        (130, 526),
    ]
    canvas.fill_polygon(_scale_pts(canvas, peaks_shadow), _motif_rgba("#6E8FA8", 0.20))

    # Bright sunlit white snow faces on each peak.
    snow_caps = [
        [(120, 442), (188, 502), (146, 514), (118, 478)],
        [(365, 396), (446, 476), (398, 492), (362, 444)],
        [(600, 382), (682, 474), (632, 492), (596, 436)],
        [(845, 410), (924, 486), (878, 498), (842, 452)],
        [(1080, 434), (1080, 504), (1035, 504)],
    ]
    for cap in snow_caps:
        canvas.fill_polygon(_scale_pts(canvas, cap), _motif_rgba("#FFFFFF", 0.35))


RASTRIYA_MOTIF_DRAWERS: Dict[str, Callable[[Canvas], None]] = {
    "hills": _draw_rastriya_hills,
    "rhododendron": _draw_rastriya_rhododendron,
    "peaks": _draw_rastriya_peaks,
}


def render_rastriya(canvas: Canvas) -> None:
    canvas.fill_gradient(
        [
            (0.00, _hex_to_rgb("#F4F7F2")),
            (0.55, _hex_to_rgb("#EEF4EB")),
            (1.00, _hex_to_rgb("#E5EEE1")),
        ]
    )
    for motif in RASTRIYA_MOTIFS:
        RASTRIYA_MOTIF_DRAWERS[motif](canvas)


# ---------------------------------------------------------------------------
# Theme 5: Dhaka Topi (Day) - repeating diamond/triangle lattice (red/black/white @ 18%)
# ---------------------------------------------------------------------------
def _draw_dhaka_tile(tile: Canvas) -> None:
    """Draw a 120x120 Palpali Dhaka geometric diamond & triangle lattice tile at 18% opacity."""
    tw = float(tile.width)
    th = float(tile.height)
    cx = tw * 0.5
    cy = th * 0.5
    opacity = 0.18

    red = _motif_rgba("#9C2A1F", opacity)
    black = _motif_rgba("#2B1D14", opacity)
    white = _motif_rgba("#FFFFFF", opacity)

    # Outer diagonal black lattice bands connecting midpoints of tile edges.
    edges = (
        ((cx, 0.0), (tw, cy)),
        ((tw, cy), (cx, th)),
        ((cx, th), (0.0, cy)),
        ((0.0, cy), (cx, 0.0)),
    )
    for p0, p1 in edges:
        tile.fill_polygon(_ribbon_polygon(p0, p1, tw * 0.042), black)

    # Corner Dhaka stepped triangles (red outer, white inner highlight).
    s1 = tw * 0.30
    s2 = tw * 0.14
    corners = (
        ((0.0, 0.0), (s1, 0.0), (0.0, s1)),
        ((tw, 0.0), (tw - s1, 0.0), (tw, s1)),
        ((0.0, th), (s1, th), (0.0, th - s1)),
        ((tw, th), (tw - s1, th), (tw, th - s1)),
    )
    for tri in corners:
        tile.fill_polygon(tri, red)

    inner_corners = (
        ((0.0, 0.0), (s2, 0.0), (0.0, s2)),
        ((tw, 0.0), (tw - s2, 0.0), (tw, s2)),
        ((0.0, th), (s2, th), (0.0, th - s2)),
        ((tw, th), (tw - s2, th), (tw, th - s2)),
    )
    for tri in inner_corners:
        tile.fill_polygon(tri, white)

    # Central nested Dhaka diamond motif: red outer diamond, white inner band, black core lozenge.
    d_outer = tw * 0.34
    d_mid = tw * 0.22
    d_inner = tw * 0.11

    outer_diamond = [(cx, cy - d_outer), (cx + d_outer, cy), (cx, cy + d_outer), (cx - d_outer, cy)]
    mid_diamond = [(cx, cy - d_mid), (cx + d_mid, cy), (cx, cy + d_mid), (cx - d_mid, cy)]
    inner_diamond = [(cx, cy - d_inner), (cx + d_inner, cy), (cx, cy + d_inner), (cx - d_inner, cy)]

    tile.fill_polygon(outer_diamond, red)
    tile.fill_polygon(mid_diamond, white)
    tile.fill_polygon(inner_diamond, black)

    # Four flanking woven accent triangles around the central diamond.
    flank_r = tw * 0.43
    flank_w = tw * 0.075
    flanks = (
        [(cx, cy - flank_r), (cx + flank_w, cy - d_outer - 2.0), (cx - flank_w, cy - d_outer - 2.0)],
        [(cx, cy + flank_r), (cx + flank_w, cy + d_outer + 2.0), (cx - flank_w, cy + d_outer + 2.0)],
        [(cx - flank_r, cy), (cx - d_outer - 2.0, cy - flank_w), (cx - d_outer - 2.0, cy + flank_w)],
        [(cx + flank_r, cy), (cx + d_outer + 2.0, cy - flank_w), (cx + d_outer + 2.0, cy + flank_w)],
    )
    for tri in flanks:
        tile.fill_polygon(tri, white)


def render_dhaka_topi(canvas: Canvas) -> None:
    canvas.fill_gradient(
        [
            (0.00, _hex_to_rgb("#F2EAE0")),
            (0.50, _hex_to_rgb("#EFE6DA")),
            (1.00, _hex_to_rgb("#E8DDD0")),
        ]
    )
    tile_w = max(24, round(120 * canvas.width / WIDTH))
    tile_h = max(24, round(120 * canvas.height / HEIGHT))
    canvas.fill_pattern(tile_w, tile_h, _draw_dhaka_tile, max_alpha=0.18)


# ---------------------------------------------------------------------------
# Theme 6: Daura (Day) - cream with vertical pleat lines and crossed tie-string at left
# ---------------------------------------------------------------------------
def _draw_daura_pleat_tile(tile: Canvas) -> None:
    """Draw repeating handloom cream cotton vertical pleat fold lines."""
    tw = float(tile.width)
    th = float(tile.height)

    # Crisp pleat shadow crease + soft white ridge highlight + fine linen weave hairline.
    shadow_x = tw * 0.20
    ridge_x = tw * 0.26
    stitch_x = tw * 0.68

    tile.fill_polygon(
        [(shadow_x, 0.0), (shadow_x + tw * 0.055, 0.0), (shadow_x + tw * 0.055, th), (shadow_x, th)],
        _motif_rgba("#6E5A3A", 0.11),
    )
    tile.fill_polygon(
        [(ridge_x, 0.0), (ridge_x + tw * 0.07, 0.0), (ridge_x + tw * 0.07, th), (ridge_x, th)],
        _motif_rgba("#FFFFFF", 0.26),
    )
    tile.fill_polygon(
        [(stitch_x, 0.0), (stitch_x + tw * 0.025, 0.0), (stitch_x + tw * 0.025, th), (stitch_x, th)],
        _motif_rgba("#8A7350", 0.07),
    )


def _draw_daura_tie_knot(canvas: Canvas, cx: float, cy: float, scale: float = 1.0) -> None:
    """Draw a traditional Daura crossed tie-string (tunaa) motif with zero ribbon overlap."""
    sx = canvas.width / float(WIDTH)
    sy = canvas.height / float(HEIGHT)
    s_min = min(sx, sy)

    # Six non-overlapping ribbon arms radiating cleanly from the central knot radius.
    hub = 9.5 * scale
    arm_dirs = (
        (-0.86, -0.50, 48.0 * scale, 4.6 * scale),  # upper-left tie
        (0.86, -0.50, 48.0 * scale, 4.6 * scale),   # upper-right tie
        (-0.86, 0.50, 48.0 * scale, 4.6 * scale),   # lower-left tie
        (0.86, 0.50, 48.0 * scale, 4.6 * scale),    # lower-right tie
        (-0.36, 0.93, 66.0 * scale, 3.8 * scale),   # hanging left tail
        (0.40, 0.92, 62.0 * scale, 3.8 * scale),    # hanging right tail
    )
    ribbon_color = _motif_rgba("#6E5A3A", 0.28)
    for ux, uy, length, half_w in arm_dirs:
        p0 = (cx + ux * hub, cy + uy * hub)
        p1 = (cx + ux * length, cy + uy * length)
        canvas.fill_polygon(_scale_pts(canvas, _ribbon_polygon(p0, p1, half_w)), ribbon_color)

    # Central woven knot disc.
    canvas.fill_circle(cx * sx, cy * sy, 11.0 * scale * s_min, _motif_rgba("#5C4A2E", 0.32))
    canvas.fill_circle(cx * sx, cy * sy, 4.8 * scale * s_min, _motif_rgba("#FFFDF8", 0.28))


def render_daura(canvas: Canvas) -> None:
    canvas.fill_gradient(
        [
            (0.00, _hex_to_rgb("#F8F4EC")),
            (0.50, _hex_to_rgb("#F6F1E7")),
            (1.00, _hex_to_rgb("#EFE8DB")),
        ]
    )

    tile_w = max(16, round(72 * canvas.width / WIDTH))
    tile_h = max(16, round(72 * canvas.height / HEIGHT))
    canvas.fill_pattern(tile_w, tile_h, _draw_daura_pleat_tile, max_alpha=0.28)

    # Single continuous mitred diagonal overlapping chest-panel seam of the Daura along the left.
    seam_main = [
        (307.0, 0.0),
        (313.0, 0.0),
        (121.0, 441.0),
        (121.0, 720.0),
        (115.0, 720.0),
        (115.0, 439.0),
    ]
    seam_stitch = [
        (322.0, 0.0),
        (325.0, 0.0),
        (134.0, 442.0),
        (134.0, 720.0),
        (131.0, 720.0),
        (131.0, 441.0),
    ]

    canvas.fill_polygon(_scale_pts(canvas, seam_main), _motif_rgba("#6E5A3A", 0.16))
    canvas.fill_polygon(_scale_pts(canvas, seam_stitch), _motif_rgba("#8F7752", 0.12))

    # Crossed tie-string (tunaa) motifs anchored along the left overlap edge.
    _draw_daura_tie_knot(canvas, 212.0, 224.0, scale=1.0)
    _draw_daura_tie_knot(canvas, 118.0, 466.0, scale=0.92)


THEME_RENDERERS: Tuple[Tuple[str, Callable[[Canvas], None]], ...] = (
    ("everest", render_everest),
    ("chandra_surya", render_chandra_surya),
    ("jhanda", render_jhanda),
    ("rastriya", render_rastriya),
    ("dhaka_topi", render_dhaka_topi),
    ("daura", render_daura),
)


def generate(out_dir: Path) -> List[Path]:
    """Generate all six theme background PNGs into out_dir and return their paths."""
    out_dir = Path(out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    generated: List[Path] = []
    for name, renderer in THEME_RENDERERS:
        canvas = Canvas(WIDTH, HEIGHT, supersample=SUPERSAMPLE)
        renderer(canvas)
        out_path = out_dir / f"{name}.png"
        out_path.write_bytes(canvas.to_png_bytes())
        generated.append(out_path)
    return generated


def main(argv: Sequence[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate Akshar built-in keyboard theme artwork PNGs.")
    parser.add_argument(
        "--out-dir",
        type=Path,
        default=DEFAULT_OUTPUT_DIR,
        help="Destination directory for generated PNG files.",
    )
    args = parser.parse_args(argv)
    paths = generate(args.out_dir)
    for path in paths:
        print(f"Generated {path} ({path.stat().st_size:,} bytes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
