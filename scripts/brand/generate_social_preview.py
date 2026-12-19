#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
# http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Generate the 1280x640 GitHub repository social preview PNG for Akshar."""

import argparse
import ctypes
import math
import os

# Load native C libraries (Cairo + Pango + PangoCairo + Fontconfig)
libcairo = ctypes.CDLL("libcairo.so.2")
libpango = ctypes.CDLL("libpango-1.0.so.0")
libpangocairo = ctypes.CDLL("libpangocairo-1.0.so.0")
libfc = ctypes.CDLL("libfontconfig.so.1")
libgobject = ctypes.CDLL("libgobject-2.0.so.0")

CAIRO_FORMAT_ARGB32 = 0
CAIRO_ANTIALIAS_BEST = 6
CAIRO_LINE_CAP_ROUND = 1
CAIRO_LINE_JOIN_ROUND = 1
PANGO_SCALE = 1024

libfc.FcInit.restype = ctypes.c_int
libfc.FcConfigGetCurrent.restype = ctypes.c_void_p
libfc.FcConfigAppFontAddFile.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
libfc.FcConfigAppFontAddFile.restype = ctypes.c_int

libcairo.cairo_image_surface_create.argtypes = [ctypes.c_int, ctypes.c_int, ctypes.c_int]
libcairo.cairo_image_surface_create.restype = ctypes.c_void_p
libcairo.cairo_create.argtypes = [ctypes.c_void_p]
libcairo.cairo_create.restype = ctypes.c_void_p
libcairo.cairo_destroy.argtypes = [ctypes.c_void_p]
libcairo.cairo_surface_destroy.argtypes = [ctypes.c_void_p]
libcairo.cairo_surface_write_to_png.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
libcairo.cairo_surface_write_to_png.restype = ctypes.c_int
libcairo.cairo_set_antialias.argtypes = [ctypes.c_void_p, ctypes.c_int]
libcairo.cairo_save.argtypes = [ctypes.c_void_p]
libcairo.cairo_restore.argtypes = [ctypes.c_void_p]
libcairo.cairo_pattern_create_linear.argtypes = [
    ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double
]
libcairo.cairo_pattern_create_linear.restype = ctypes.c_void_p
libcairo.cairo_pattern_create_radial.argtypes = [
    ctypes.c_double, ctypes.c_double, ctypes.c_double,
    ctypes.c_double, ctypes.c_double, ctypes.c_double,
]
libcairo.cairo_pattern_create_radial.restype = ctypes.c_void_p
libcairo.cairo_pattern_add_color_stop_rgba.argtypes = [
    ctypes.c_void_p, ctypes.c_double,
    ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double,
]
libcairo.cairo_pattern_destroy.argtypes = [ctypes.c_void_p]
libcairo.cairo_set_source.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
libcairo.cairo_set_source_rgba.argtypes = [
    ctypes.c_void_p, ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double
]
libcairo.cairo_paint.argtypes = [ctypes.c_void_p]
libcairo.cairo_rectangle.argtypes = [
    ctypes.c_void_p, ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double
]
libcairo.cairo_arc.argtypes = [
    ctypes.c_void_p, ctypes.c_double, ctypes.c_double,
    ctypes.c_double, ctypes.c_double, ctypes.c_double,
]
libcairo.cairo_move_to.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double]
libcairo.cairo_line_to.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double]
libcairo.cairo_curve_to.argtypes = [
    ctypes.c_void_p,
    ctypes.c_double, ctypes.c_double,
    ctypes.c_double, ctypes.c_double,
    ctypes.c_double, ctypes.c_double,
]
libcairo.cairo_close_path.argtypes = [ctypes.c_void_p]
libcairo.cairo_new_sub_path.argtypes = [ctypes.c_void_p]
libcairo.cairo_fill.argtypes = [ctypes.c_void_p]
libcairo.cairo_fill_preserve.argtypes = [ctypes.c_void_p]
libcairo.cairo_stroke.argtypes = [ctypes.c_void_p]
libcairo.cairo_stroke_preserve.argtypes = [ctypes.c_void_p]
libcairo.cairo_set_line_width.argtypes = [ctypes.c_void_p, ctypes.c_double]
libcairo.cairo_set_line_cap.argtypes = [ctypes.c_void_p, ctypes.c_int]
libcairo.cairo_set_line_join.argtypes = [ctypes.c_void_p, ctypes.c_int]


class PangoRectangle(ctypes.Structure):
    _fields_ = [
        ("x", ctypes.c_int),
        ("y", ctypes.c_int),
        ("width", ctypes.c_int),
        ("height", ctypes.c_int),
    ]


libpangocairo.pango_cairo_create_layout.argtypes = [ctypes.c_void_p]
libpangocairo.pango_cairo_create_layout.restype = ctypes.c_void_p
libpangocairo.pango_cairo_show_layout.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
libpangocairo.pango_cairo_layout_path.argtypes = [ctypes.c_void_p, ctypes.c_void_p]

libpango.pango_font_description_from_string.argtypes = [ctypes.c_char_p]
libpango.pango_font_description_from_string.restype = ctypes.c_void_p
libpango.pango_font_description_free.argtypes = [ctypes.c_void_p]
libpango.pango_layout_set_font_description.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
libpango.pango_layout_set_text.argtypes = [ctypes.c_void_p, ctypes.c_char_p, ctypes.c_int]
libpango.pango_layout_set_markup.argtypes = [ctypes.c_void_p, ctypes.c_char_p, ctypes.c_int]
libpango.pango_layout_get_pixel_extents.argtypes = [
    ctypes.c_void_p, ctypes.POINTER(PangoRectangle), ctypes.POINTER(PangoRectangle)
]
libpango.pango_layout_get_baseline.argtypes = [ctypes.c_void_p]
libpango.pango_layout_get_baseline.restype = ctypes.c_int
libgobject.g_object_unref.argtypes = [ctypes.c_void_p]


def register_fonts(font_dir: str) -> None:
    libfc.FcInit()
    cfg = libfc.FcConfigGetCurrent()
    for fname in sorted(os.listdir(font_dir)):
        if fname.endswith((".ttf", ".otf")):
            path = os.path.join(font_dir, fname).encode("utf-8")
            if not libfc.FcConfigAppFontAddFile(cfg, path):
                raise RuntimeError(f"Failed to register font: {fname}")


def hex_rgba(h: str, a: float = 1.0):
    h = h.lstrip("#")
    return (int(h[0:2], 16) / 255.0, int(h[2:4], 16) / 255.0, int(h[4:6], 16) / 255.0, a)


def rounded_rect(cr, x, y, w, h, r):
    r = min(r, w / 2.0, h / 2.0)
    libcairo.cairo_new_sub_path(cr)
    libcairo.cairo_arc(cr, x + w - r, y + r, r, -math.pi / 2.0, 0.0)
    libcairo.cairo_arc(cr, x + w - r, y + h - r, r, 0.0, math.pi / 2.0)
    libcairo.cairo_arc(cr, x + r, y + h - r, r, math.pi / 2.0, math.pi)
    libcairo.cairo_arc(cr, x + r, y + r, r, math.pi, 3.0 * math.pi / 2.0)
    libcairo.cairo_close_path(cr)


def create_pango_layout(cr, text: str, font_desc_str: str, is_markup: bool = False):
    layout = libpangocairo.pango_cairo_create_layout(cr)
    desc = libpango.pango_font_description_from_string(font_desc_str.encode("utf-8"))
    libpango.pango_layout_set_font_description(layout, desc)
    libpango.pango_font_description_free(desc)
    data = text.encode("utf-8")
    if is_markup:
        libpango.pango_layout_set_markup(layout, data, -1)
    else:
        libpango.pango_layout_set_text(layout, data, -1)
    ink = PangoRectangle()
    logical = PangoRectangle()
    libpango.pango_layout_get_pixel_extents(layout, ctypes.byref(ink), ctypes.byref(logical))
    baseline = libpango.pango_layout_get_baseline(layout) / float(PANGO_SCALE)
    return layout, ink, logical, baseline


def draw_glow(cr, cx, cy, r_inner, r_outer, color_hex, alpha_inner, alpha_mid=None, mid_stop=0.48):
    pat = libcairo.cairo_pattern_create_radial(cx, cy, r_inner, cx, cy, r_outer)
    r, g, b, _ = hex_rgba(color_hex)
    libcairo.cairo_pattern_add_color_stop_rgba(pat, 0.0, r, g, b, alpha_inner)
    if alpha_mid is not None:
        libcairo.cairo_pattern_add_color_stop_rgba(pat, mid_stop, r, g, b, alpha_mid)
    libcairo.cairo_pattern_add_color_stop_rgba(pat, 1.0, r, g, b, 0.0)
    libcairo.cairo_set_source(cr, pat)
    libcairo.cairo_paint(cr)
    libcairo.cairo_pattern_destroy(pat)


def draw_background(cr, W, H):
    # Deep midnight navy base with refined diagonal depth
    bg = libcairo.cairo_pattern_create_linear(0, 0, W, H)
    libcairo.cairo_pattern_add_color_stop_rgba(bg, 0.0, *hex_rgba("#040814", 1.0))
    libcairo.cairo_pattern_add_color_stop_rgba(bg, 0.48, *hex_rgba("#08122B", 1.0))
    libcairo.cairo_pattern_add_color_stop_rgba(bg, 1.0, *hex_rgba("#050B1D", 1.0))
    libcairo.cairo_set_source(cr, bg)
    libcairo.cairo_paint(cr)
    libcairo.cairo_pattern_destroy(bg)

    # Rich layered indigo & electric blue volumetric light fields
    draw_glow(cr, W * 0.45, H * 0.27, 10, 480, "#4338CA", 0.36, 0.14, 0.48)
    draw_glow(cr, W * 0.80, H * 0.20, 10, 430, "#2563EB", 0.27, 0.10, 0.50)
    draw_glow(cr, W * 0.17, H * 0.78, 10, 400, "#3730A3", 0.28, 0.10, 0.50)
    draw_glow(cr, W * 0.65, H * 0.74, 10, 360, "#0284C7", 0.18, 0.06, 0.52)
    # Focused ambient radiance directly behind the hero Devanagari lockup
    draw_glow(cr, W * 0.39, H * 0.28, 8, 230, "#38BDF8", 0.18, 0.06, 0.46)
    draw_glow(cr, W * 0.62, H * 0.28, 8, 220, "#6366F1", 0.14, 0.04, 0.50)

    # Fine architectural coordinate dot matrix fading smoothly outward
    step = 32
    for gx in range(24, W, step):
        for gy in range(24, H, step):
            dx = (gx - W * 0.5) / (W * 0.54)
            dy = (gy - H * 0.5) / (H * 0.58)
            dist = math.hypot(dx, dy)
            fade = max(0.0, 1.0 - dist * 0.90)
            if fade <= 0.04:
                continue
            alpha = 0.060 * fade
            libcairo.cairo_set_source_rgba(cr, *hex_rgba("#93C5FD", alpha))
            libcairo.cairo_arc(cr, gx, gy, 0.85, 0.0, 2.0 * math.pi)
            libcairo.cairo_fill(cr)


def draw_abstract_keyboard_horizon(cr, W, H):
    """Whisper-subtle abstract minimalist keycap grid along the lower horizon."""
    libcairo.cairo_save(cr)
    rows = [
        # (y, key_w, key_h, gap, count, x_offset, base_alpha)
        (424, 58, 40, 10, 13, 0, 0.075),
        (476, 58, 40, 10, 12, 18, 0.095),
        (528, 58, 40, 10, 11, -12, 0.080),
    ]
    for ry, kw, kh, gap, count, x_off, base_a in rows:
        total_w = count * kw + (count - 1) * gap
        start_x = (W - total_w) / 2.0 + x_off
        for i in range(count):
            kx = start_x + i * (kw + gap)
            w_cur = kw
            if ry == 528 and i == 5:
                w_cur = kw * 2.18
            elif ry == 528 and i > 5:
                kx += kw * 1.18

            cx_key = kx + w_cur * 0.5
            norm_x = abs((cx_key - W * 0.5) / (W * 0.45))
            edge_fade = max(0.0, 1.0 - norm_x ** 1.65)
            # Softly dim directly behind the centered repository URL so legibility stays immaculate
            url_calm = 0.55 if (ry == 528 and abs(cx_key - W * 0.5) < 200) else 1.0

            a_stroke = base_a * (0.35 + 0.85 * edge_fade) * url_calm
            a_fill = base_a * 0.24 * edge_fade * url_calm
            if a_stroke < 0.010:
                continue

            rounded_rect(cr, kx, ry, w_cur, kh, 9.5)
            libcairo.cairo_set_source_rgba(cr, *hex_rgba("#38BDF8", a_fill))
            libcairo.cairo_fill_preserve(cr)
            libcairo.cairo_set_line_width(cr, 1.0)
            libcairo.cairo_set_source_rgba(cr, *hex_rgba("#818CF8", a_stroke))
            libcairo.cairo_stroke(cr)

            # Subtle top-bevel highlight on inner horizon keys
            if edge_fade > 0.45 and ry == 476:
                libcairo.cairo_set_line_width(cr, 0.8)
                libcairo.cairo_set_source_rgba(cr, *hex_rgba("#7DD3FC", a_stroke * 0.65))
                libcairo.cairo_move_to(cr, kx + 10, ry + 1.5)
                libcairo.cairo_line_to(cr, kx + w_cur - 10, ry + 1.5)
                libcairo.cairo_stroke(cr)
    libcairo.cairo_restore(cr)


def draw_ecosystem_constellation(cr, W, H):
    """Delicate interconnected geometric nodes & sweeping ecosystem arcs."""
    libcairo.cairo_save(cr)

    # Sweeping subtle concentric geometric arcs unifying the canvas
    arcs = [
        (W * 0.5, H * 0.48, 435, "#6366F1", 0.11, 1.0),
        (W * 0.5, H * 0.48, 560, "#38BDF8", 0.085, 1.0),
        (W * 0.5, H * 0.48, 678, "#4F46E5", 0.055, 0.9),
    ]
    for cx, cy, rad, col, alpha, lw in arcs:
        libcairo.cairo_set_line_width(cr, lw)
        libcairo.cairo_set_source_rgba(cr, *hex_rgba(col, alpha))
        libcairo.cairo_arc(cr, cx, cy, rad, 0.0, 2.0 * math.pi)
        libcairo.cairo_stroke(cr)

    # Gentle upper and lower bridging bezier curves connecting left & right ecosystem wings
    bridge_specs = [
        ((178, 96), (470, 26), (W - 470, 26), (W - 188, 92), "#60A5FA", 0.12),
        ((164, 398), (430, 588), (W - 430, 588), (W - 166, 408), "#818CF8", 0.10),
    ]
    for (x0, y0), (x1, y1), (x2, y2), (x3, y3), col, alpha in bridge_specs:
        pat = libcairo.cairo_pattern_create_linear(x0, y0, x3, y3)
        libcairo.cairo_pattern_add_color_stop_rgba(pat, 0.0, *hex_rgba(col, alpha))
        libcairo.cairo_pattern_add_color_stop_rgba(pat, 0.5, *hex_rgba("#38BDF8", alpha * 0.45))
        libcairo.cairo_pattern_add_color_stop_rgba(pat, 1.0, *hex_rgba(col, alpha))
        libcairo.cairo_set_source(cr, pat)
        libcairo.cairo_set_line_width(cr, 0.95)
        libcairo.cairo_move_to(cr, x0, y0)
        libcairo.cairo_curve_to(cr, x1, y1, x2, y2, x3, y3)
        libcairo.cairo_stroke(cr)
        libcairo.cairo_pattern_destroy(pat)

    # Left & Right wing ecosystem constellation nodes (6 luminous primary hubs total)
    left_nodes = [
        (86, 138, 4.0, True),
        (178, 96, 2.4, False),
        (142, 248, 4.4, True),
        (72, 338, 2.4, False),
        (164, 398, 4.0, True),
        (98, 504, 2.6, False),
        (228, 174, 2.1, False),
        (232, 476, 2.2, False),
        (54, 218, 1.8, False),
    ]
    right_nodes = [
        (W - 92, 126, 4.0, True),
        (W - 188, 92, 2.4, False),
        (W - 140, 256, 4.4, True),
        (W - 68, 344, 2.4, False),
        (W - 166, 408, 4.0, True),
        (W - 102, 514, 2.6, False),
        (W - 236, 178, 2.1, False),
        (W - 238, 486, 2.2, False),
        (W - 52, 216, 1.8, False),
    ]
    edges = [
        (0, 1), (0, 2), (1, 6), (2, 6), (2, 3), (2, 4), (3, 4),
        (3, 5), (4, 5), (4, 7), (0, 8), (8, 2), (8, 3), (5, 7),
    ]

    for nodes in (left_nodes, right_nodes):
        for i, j in edges:
            x1, y1, _, m1 = nodes[i]
            x2, y2, _, m2 = nodes[j]
            pat = libcairo.cairo_pattern_create_linear(x1, y1, x2, y2)
            a1 = 0.32 if m1 else 0.16
            a2 = 0.32 if m2 else 0.16
            libcairo.cairo_pattern_add_color_stop_rgba(pat, 0.0, *hex_rgba("#60A5FA", a1))
            libcairo.cairo_pattern_add_color_stop_rgba(pat, 1.0, *hex_rgba("#818CF8", a2))
            libcairo.cairo_set_source(cr, pat)
            libcairo.cairo_set_line_width(cr, 1.1 if (m1 or m2) else 0.8)
            libcairo.cairo_move_to(cr, x1, y1)
            libcairo.cairo_line_to(cr, x2, y2)
            libcairo.cairo_stroke(cr)
            libcairo.cairo_pattern_destroy(pat)

        for nx, ny, nr, is_major in nodes:
            if is_major:
                gpat = libcairo.cairo_pattern_create_radial(nx, ny, 1.0, nx, ny, nr * 5.6)
                libcairo.cairo_pattern_add_color_stop_rgba(gpat, 0.0, *hex_rgba("#38BDF8", 0.38))
                libcairo.cairo_pattern_add_color_stop_rgba(gpat, 1.0, *hex_rgba("#38BDF8", 0.0))
                libcairo.cairo_set_source(cr, gpat)
                libcairo.cairo_arc(cr, nx, ny, nr * 5.6, 0.0, 2.0 * math.pi)
                libcairo.cairo_fill(cr)
                libcairo.cairo_pattern_destroy(gpat)

                libcairo.cairo_set_line_width(cr, 1.05)
                libcairo.cairo_set_source_rgba(cr, *hex_rgba("#93C5FD", 0.48))
                libcairo.cairo_arc(cr, nx, ny, nr * 2.4, 0.0, 2.0 * math.pi)
                libcairo.cairo_stroke(cr)

                libcairo.cairo_set_source_rgba(cr, *hex_rgba("#E0F2FE", 0.94))
                libcairo.cairo_arc(cr, nx, ny, nr, 0.0, 2.0 * math.pi)
                libcairo.cairo_fill(cr)
            else:
                libcairo.cairo_set_source_rgba(cr, *hex_rgba("#A5B4FC", 0.56))
                libcairo.cairo_arc(cr, nx, ny, nr, 0.0, 2.0 * math.pi)
                libcairo.cairo_fill(cr)

    libcairo.cairo_restore(cr)


def draw_floating_devanagari(cr, W, H):
    """Subtle floating Devanagari glyphs integrated softly across depth layers."""
    glyphs = [
        # Left atmospheric wing
        ("क", 76, 56, 52, 0.105, "#93C5FD"),
        ("ज्ञ", 214, 108, 38, 0.088, "#A5B4FC"),
        ("म", 42, 240, 62, 0.095, "#818CF8"),
        ("न", 198, 294, 34, 0.085, "#7DD3FC"),
        ("त्र", 64, 412, 46, 0.098, "#93C5FD"),
        ("य", 198, 512, 44, 0.085, "#A5B4FC"),
        ("स", 306, 558, 30, 0.068, "#60A5FA"),
        # Right atmospheric wing
        ("ग", W - 138, 50, 54, 0.105, "#7DD3FC"),
        ("श्र", W - 270, 114, 38, 0.088, "#A5B4FC"),
        ("प", W - 98, 228, 62, 0.095, "#93C5FD"),
        ("त", W - 242, 298, 36, 0.085, "#818CF8"),
        ("र", W - 114, 416, 50, 0.100, "#7DD3FC"),
        ("ह", W - 246, 514, 44, 0.085, "#93C5FD"),
        ("द", W - 348, 558, 30, 0.068, "#A5B4FC"),
        # Delicate upper horizon accents
        ("ब", 344, 52, 29, 0.065, "#818CF8"),
        ("व", W - 378, 52, 29, 0.065, "#7DD3FC"),
    ]
    for ch, gx, gy, size_pt, alpha, col in glyphs:
        layout, _, _, _ = create_pango_layout(cr, ch, f"Noto Sans Devanagari SemiBold {size_pt}")
        libcairo.cairo_save(cr)
        libcairo.cairo_move_to(cr, gx, gy)
        libcairo.cairo_set_source_rgba(cr, *hex_rgba(col, alpha))
        libpangocairo.pango_cairo_show_layout(cr, layout)
        libcairo.cairo_restore(cr)
        libgobject.g_object_unref(layout)


def draw_hero_lockup(cr, W):
    """Render 'अक्षर | Akshar' with razor-sharp HarfBuzz Devanagari shaping and optical balance."""
    deva_layout, deva_ink, _, deva_base = create_pango_layout(
        cr, "अक्षर", "Noto Sans Devanagari Bold 82"
    )
    latin_layout, latin_ink, _, latin_base = create_pango_layout(
        cr, "Akshar", "Plus Jakarta Sans Bold 63"
    )

    deva_w = deva_ink.width
    latin_w = latin_ink.width
    sep_gap = 34.0
    sep_w = 2.6
    total_w = deva_w + sep_gap + sep_w + sep_gap + latin_w

    start_x = (W - total_w) / 2.0
    # Align optical vertical centers cleanly around y = 168
    center_y = 166.0
    deva_draw_x = start_x - deva_ink.x
    deva_draw_y = center_y - (deva_ink.y + deva_ink.height / 2.0)

    latin_draw_x = start_x + deva_w + sep_gap + sep_w + sep_gap - latin_ink.x
    latin_draw_y = center_y - (latin_ink.y + latin_ink.height / 2.0) + 1.0

    # Razor-sharp 'अक्षर' with clean white-to-ice-blue gradient (ambient glow comes from soft radial bloom behind it!)
    libcairo.cairo_save(cr)
    libcairo.cairo_move_to(cr, deva_draw_x, deva_draw_y)
    libpangocairo.pango_cairo_layout_path(cr, deva_layout)
    deva_grad = libcairo.cairo_pattern_create_linear(
        0, deva_draw_y + deva_ink.y, 0, deva_draw_y + deva_ink.y + deva_ink.height
    )
    libcairo.cairo_pattern_add_color_stop_rgba(deva_grad, 0.0, *hex_rgba("#FFFFFF", 1.0))
    libcairo.cairo_pattern_add_color_stop_rgba(deva_grad, 0.65, *hex_rgba("#F0F9FF", 1.0))
    libcairo.cairo_pattern_add_color_stop_rgba(deva_grad, 1.0, *hex_rgba("#BAE6FD", 0.98))
    libcairo.cairo_set_source(cr, deva_grad)
    libcairo.cairo_fill(cr)
    libcairo.cairo_pattern_destroy(deva_grad)
    libcairo.cairo_restore(cr)

    # Crisp luminous vertical '|' separator centered optically between अक्षर and Akshar
    sep_x = start_x + deva_w + sep_gap
    sep_h = 80.0
    sep_top = center_y - sep_h / 2.0
    sep_grad = libcairo.cairo_pattern_create_linear(0, sep_top, 0, sep_top + sep_h)
    libcairo.cairo_pattern_add_color_stop_rgba(sep_grad, 0.0, *hex_rgba("#38BDF8", 0.20))
    libcairo.cairo_pattern_add_color_stop_rgba(sep_grad, 0.5, *hex_rgba("#7DD3FC", 0.92))
    libcairo.cairo_pattern_add_color_stop_rgba(sep_grad, 1.0, *hex_rgba("#818CF8", 0.24))
    rounded_rect(cr, sep_x, sep_top, sep_w, sep_h, 1.3)
    libcairo.cairo_set_source(cr, sep_grad)
    libcairo.cairo_fill(cr)
    libcairo.cairo_pattern_destroy(sep_grad)

    # Crisp 'Akshar' Latin wordmark
    libcairo.cairo_save(cr)
    libcairo.cairo_move_to(cr, latin_draw_x, latin_draw_y)
    libpangocairo.pango_cairo_layout_path(cr, latin_layout)
    latin_grad = libcairo.cairo_pattern_create_linear(
        0, latin_draw_y + latin_ink.y, 0, latin_draw_y + latin_ink.y + latin_ink.height
    )
    libcairo.cairo_pattern_add_color_stop_rgba(latin_grad, 0.0, *hex_rgba("#FFFFFF", 0.98))
    libcairo.cairo_pattern_add_color_stop_rgba(latin_grad, 1.0, *hex_rgba("#DBEAFE", 0.94))
    libcairo.cairo_set_source(cr, latin_grad)
    libcairo.cairo_fill(cr)
    libcairo.cairo_pattern_destroy(latin_grad)
    libcairo.cairo_restore(cr)

    libgobject.g_object_unref(deva_layout)
    libgobject.g_object_unref(latin_layout)

    # Delicate horizontal accent hairline anchoring the hero lockup
    rule_w = 196.0
    rule_x = (W - rule_w) / 2.0
    rule_y = 242.0
    rpat = libcairo.cairo_pattern_create_linear(rule_x, rule_y, rule_x + rule_w, rule_y)
    libcairo.cairo_pattern_add_color_stop_rgba(rpat, 0.0, *hex_rgba("#38BDF8", 0.0))
    libcairo.cairo_pattern_add_color_stop_rgba(rpat, 0.5, *hex_rgba("#38BDF8", 0.72))
    libcairo.cairo_pattern_add_color_stop_rgba(rpat, 1.0, *hex_rgba("#818CF8", 0.0))
    libcairo.cairo_set_source(cr, rpat)
    libcairo.cairo_rectangle(cr, rule_x, rule_y, rule_w, 1.6)
    libcairo.cairo_fill(cr)
    libcairo.cairo_pattern_destroy(rpat)


def draw_centered_text(cr, W, y_top, text, font_desc, color_hex, alpha=1.0, is_markup=False):
    layout, _, log, _ = create_pango_layout(cr, text, font_desc, is_markup=is_markup)
    x = (W - log.width) / 2.0
    libcairo.cairo_save(cr)
    libcairo.cairo_move_to(cr, x, y_top)
    libcairo.cairo_set_source_rgba(cr, *hex_rgba(color_hex, alpha))
    libpangocairo.pango_cairo_show_layout(cr, layout)
    libcairo.cairo_restore(cr)
    w, h = log.width, log.height
    libgobject.g_object_unref(layout)
    return x, y_top, w, h


def draw_ecosystem_pill(cr, W, center_y):
    markup = (
        'Engine'
        '  <span foreground="#38BDF8">·</span>  '
        'Keyboard'
        '  <span foreground="#38BDF8">·</span>  '
        'Corpus'
        '  <span foreground="#38BDF8">·</span>  '
        'Lab'
        '  <span foreground="#38BDF8">·</span>  '
        'Benchmark'
        '  <span foreground="#38BDF8">·</span>  '
        'SDK'
    )
    layout, _, log, _ = create_pango_layout(
        cr, markup, "Inter Medium 15.5", is_markup=True
    )
    pad_x = 36.0
    pad_y = 14.0
    pill_w = log.width + 2 * pad_x
    pill_h = log.height + 2 * pad_y
    pill_x = (W - pill_w) / 2.0
    pill_y = center_y - pill_h / 2.0

    # Soft shadow beneath pill
    rounded_rect(cr, pill_x, pill_y + 4, pill_w, pill_h, pill_h / 2.0)
    libcairo.cairo_set_source_rgba(cr, *hex_rgba("#020617", 0.50))
    libcairo.cairo_fill(cr)

    # Frosted dark-glass pill surface
    fill_pat = libcairo.cairo_pattern_create_linear(pill_x, pill_y, pill_x, pill_y + pill_h)
    libcairo.cairo_pattern_add_color_stop_rgba(fill_pat, 0.0, *hex_rgba("#1E293B", 0.66))
    libcairo.cairo_pattern_add_color_stop_rgba(fill_pat, 1.0, *hex_rgba("#0F172A", 0.82))
    rounded_rect(cr, pill_x, pill_y, pill_w, pill_h, pill_h / 2.0)
    libcairo.cairo_set_source(cr, fill_pat)
    libcairo.cairo_fill_preserve(cr)
    libcairo.cairo_pattern_destroy(fill_pat)

    # Crisp gradient hairline border
    border_pat = libcairo.cairo_pattern_create_linear(pill_x, pill_y, pill_x + pill_w, pill_y + pill_h)
    libcairo.cairo_pattern_add_color_stop_rgba(border_pat, 0.0, *hex_rgba("#60A5FA", 0.48))
    libcairo.cairo_pattern_add_color_stop_rgba(border_pat, 0.5, *hex_rgba("#818CF8", 0.36))
    libcairo.cairo_pattern_add_color_stop_rgba(border_pat, 1.0, *hex_rgba("#38BDF8", 0.50))
    libcairo.cairo_set_line_width(cr, 1.25)
    libcairo.cairo_set_source(cr, border_pat)
    libcairo.cairo_stroke(cr)
    libcairo.cairo_pattern_destroy(border_pat)

    text_x = (W - log.width) / 2.0
    text_y = pill_y + pad_y
    libcairo.cairo_save(cr)
    libcairo.cairo_move_to(cr, text_x, text_y)
    libcairo.cairo_set_source_rgba(cr, *hex_rgba("#F8FAFC", 0.97))
    libpangocairo.pango_cairo_show_layout(cr, layout)
    libcairo.cairo_restore(cr)
    libgobject.g_object_unref(layout)


def draw_vignette_and_frame(cr, W, H):
    vig = libcairo.cairo_pattern_create_radial(
        W * 0.5, H * 0.48, H * 0.42, W * 0.5, H * 0.5, W * 0.62
    )
    libcairo.cairo_pattern_add_color_stop_rgba(vig, 0.0, 0.0, 0.0, 0.0, 0.0)
    libcairo.cairo_pattern_add_color_stop_rgba(vig, 1.0, *hex_rgba("#02040B", 0.46))
    libcairo.cairo_set_source(cr, vig)
    libcairo.cairo_paint(cr)
    libcairo.cairo_pattern_destroy(vig)

    libcairo.cairo_set_line_width(cr, 1.0)
    libcairo.cairo_set_source_rgba(cr, *hex_rgba("#93C5FD", 0.11))
    rounded_rect(cr, 18.5, 18.5, W - 37.0, H - 37.0, 14.0)
    libcairo.cairo_stroke(cr)


def render_social_preview(font_dir: str, out_path: str) -> None:
    W, H = 1280, 640
    register_fonts(font_dir)

    surface = libcairo.cairo_image_surface_create(CAIRO_FORMAT_ARGB32, W, H)
    cr = libcairo.cairo_create(surface)
    libcairo.cairo_set_antialias(cr, CAIRO_ANTIALIAS_BEST)
    libcairo.cairo_set_line_cap(cr, CAIRO_LINE_CAP_ROUND)
    libcairo.cairo_set_line_join(cr, CAIRO_LINE_JOIN_ROUND)

    draw_background(cr, W, H)
    draw_abstract_keyboard_horizon(cr, W, H)
    draw_ecosystem_constellation(cr, W, H)
    draw_floating_devanagari(cr, W, H)
    draw_vignette_and_frame(cr, W, H)

    # Hero: अक्षर | Akshar
    draw_hero_lockup(cr, W)

    # Subtitle
    draw_centered_text(
        cr, W, 264,
        "Open-source Nepali Language Technology",
        "Plus Jakarta Sans SemiBold 23.5",
        "#F8FAFC",
        0.96,
    )

    # Tagline
    draw_centered_text(
        cr, W, 314,
        "Your language. Your keyboard. Your privacy.",
        "Inter Regular 17.5",
        "#7DD3FC",
        0.95,
    )

    # Ecosystem pillars
    draw_ecosystem_pill(cr, W, 396)

    # Core values
    values_markup = (
        'Free'
        '  <span foreground="#818CF8">•</span>  '
        'Ad-free'
        '  <span foreground="#818CF8">•</span>  '
        'Offline-first'
    )
    draw_centered_text(
        cr, W, 458,
        values_markup,
        "Inter Medium 15",
        "#E2E8F0",
        0.93,
        is_markup=True,
    )

    # Repository URL
    draw_centered_text(
        cr, W, 518,
        "github.com/Rajsitaula/akshar",
        "JetBrains Mono Medium 14",
        "#BAE6FD",
        0.90,
    )

    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    status = libcairo.cairo_surface_write_to_png(surface, out_path.encode("utf-8"))
    libcairo.cairo_destroy(cr)
    libcairo.cairo_surface_destroy(surface)
    if status != 0:
        raise RuntimeError(f"cairo_surface_write_to_png failed with status {status}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate Akshar 1280x640 GitHub social preview PNG")
    parser.add_argument("--font-dir", default="/tmp/akshar-brand-fonts")
    parser.add_argument("--output", default=".github/social-preview.png")
    args = parser.parse_args()
    render_social_preview(args.font_dir, args.output)
    print(f"Wrote {args.output} ({os.path.getsize(args.output)} bytes)")


if __name__ == "__main__":
    main()
