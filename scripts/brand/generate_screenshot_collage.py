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
"""Generate publication-grade screenshot collages from real Akshar Android captures.

Uses native libcairo + libpangocairo + libgdk_pixbuf-2.0 via ctypes so no third-party
Python image packages are required. Every pixel inside each phone or keyboard card comes
directly from real physical-device Android screenshots without fabricating UI elements.
"""

from __future__ import annotations

import argparse
import ctypes
import math
import os
import shutil
from pathlib import Path

libcairo = ctypes.CDLL("libcairo.so.2")
libpango = ctypes.CDLL("libpango-1.0.so.0")
libpangocairo = ctypes.CDLL("libpangocairo-1.0.so.0")
libfc = ctypes.CDLL("libfontconfig.so.1")
libgobject = ctypes.CDLL("libgobject-2.0.so.0")
libgdkpixbuf = ctypes.CDLL("libgdk_pixbuf-2.0.so.0")

CAIRO_FORMAT_ARGB32 = 0
CAIRO_ANTIALIAS_BEST = 6
CAIRO_FILTER_BEST = 5
GDK_INTERP_HYPER = 3

libfc.FcInit.restype = ctypes.c_int
libfc.FcConfigGetCurrent.restype = ctypes.c_void_p
libfc.FcConfigAppFontAddFile.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
libfc.FcConfigAppFontAddFile.restype = ctypes.c_int

libcairo.cairo_image_surface_create.argtypes = [ctypes.c_int, ctypes.c_int, ctypes.c_int]
libcairo.cairo_image_surface_create.restype = ctypes.c_void_p
libcairo.cairo_image_surface_create_for_data.argtypes = [
    ctypes.c_void_p,
    ctypes.c_int,
    ctypes.c_int,
    ctypes.c_int,
    ctypes.c_int,
]
libcairo.cairo_image_surface_create_for_data.restype = ctypes.c_void_p
libcairo.cairo_format_stride_for_width.argtypes = [ctypes.c_int, ctypes.c_int]
libcairo.cairo_format_stride_for_width.restype = ctypes.c_int
libcairo.cairo_create.argtypes = [ctypes.c_void_p]
libcairo.cairo_create.restype = ctypes.c_void_p
libcairo.cairo_destroy.argtypes = [ctypes.c_void_p]
libcairo.cairo_surface_destroy.argtypes = [ctypes.c_void_p]
libcairo.cairo_surface_write_to_png.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
libcairo.cairo_surface_write_to_png.restype = ctypes.c_int
libcairo.cairo_set_antialias.argtypes = [ctypes.c_void_p, ctypes.c_int]
libcairo.cairo_save.argtypes = [ctypes.c_void_p]
libcairo.cairo_restore.argtypes = [ctypes.c_void_p]
libcairo.cairo_clip.argtypes = [ctypes.c_void_p]
libcairo.cairo_paint.argtypes = [ctypes.c_void_p]
libcairo.cairo_set_source.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
libcairo.cairo_set_source_rgba.argtypes = [
    ctypes.c_void_p,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
]
libcairo.cairo_set_source_surface.argtypes = [
    ctypes.c_void_p,
    ctypes.c_void_p,
    ctypes.c_double,
    ctypes.c_double,
]
libcairo.cairo_pattern_create_linear.argtypes = [
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
]
libcairo.cairo_pattern_create_linear.restype = ctypes.c_void_p
libcairo.cairo_pattern_create_radial.argtypes = [
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
]
libcairo.cairo_pattern_create_radial.restype = ctypes.c_void_p
libcairo.cairo_pattern_add_color_stop_rgba.argtypes = [
    ctypes.c_void_p,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
]
libcairo.cairo_pattern_destroy.argtypes = [ctypes.c_void_p]
libcairo.cairo_get_source.argtypes = [ctypes.c_void_p]
libcairo.cairo_get_source.restype = ctypes.c_void_p
libcairo.cairo_pattern_set_filter.argtypes = [ctypes.c_void_p, ctypes.c_int]
libcairo.cairo_rectangle.argtypes = [
    ctypes.c_void_p,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
]
libcairo.cairo_arc.argtypes = [
    ctypes.c_void_p,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
    ctypes.c_double,
]
libcairo.cairo_move_to.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double]
libcairo.cairo_line_to.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double]
libcairo.cairo_close_path.argtypes = [ctypes.c_void_p]
libcairo.cairo_new_sub_path.argtypes = [ctypes.c_void_p]
libcairo.cairo_fill.argtypes = [ctypes.c_void_p]
libcairo.cairo_fill_preserve.argtypes = [ctypes.c_void_p]
libcairo.cairo_stroke.argtypes = [ctypes.c_void_p]
libcairo.cairo_set_line_width.argtypes = [ctypes.c_void_p, ctypes.c_double]

libgdkpixbuf.gdk_pixbuf_new_from_file.argtypes = [ctypes.c_char_p, ctypes.POINTER(ctypes.c_void_p)]
libgdkpixbuf.gdk_pixbuf_new_from_file.restype = ctypes.c_void_p
libgdkpixbuf.gdk_pixbuf_new_subpixbuf.argtypes = [
    ctypes.c_void_p,
    ctypes.c_int,
    ctypes.c_int,
    ctypes.c_int,
    ctypes.c_int,
]
libgdkpixbuf.gdk_pixbuf_new_subpixbuf.restype = ctypes.c_void_p
libgdkpixbuf.gdk_pixbuf_scale_simple.argtypes = [
    ctypes.c_void_p,
    ctypes.c_int,
    ctypes.c_int,
    ctypes.c_int,
]
libgdkpixbuf.gdk_pixbuf_scale_simple.restype = ctypes.c_void_p
libgdkpixbuf.gdk_pixbuf_get_width.argtypes = [ctypes.c_void_p]
libgdkpixbuf.gdk_pixbuf_get_width.restype = ctypes.c_int
libgdkpixbuf.gdk_pixbuf_get_height.argtypes = [ctypes.c_void_p]
libgdkpixbuf.gdk_pixbuf_get_height.restype = ctypes.c_int
libgdkpixbuf.gdk_pixbuf_get_rowstride.argtypes = [ctypes.c_void_p]
libgdkpixbuf.gdk_pixbuf_get_rowstride.restype = ctypes.c_int
libgdkpixbuf.gdk_pixbuf_get_n_channels.argtypes = [ctypes.c_void_p]
libgdkpixbuf.gdk_pixbuf_get_n_channels.restype = ctypes.c_int
libgdkpixbuf.gdk_pixbuf_get_pixels.argtypes = [ctypes.c_void_p]
libgdkpixbuf.gdk_pixbuf_get_pixels.restype = ctypes.c_void_p
libgdkpixbuf.gdk_pixbuf_savev.argtypes = [
    ctypes.c_void_p,
    ctypes.c_char_p,
    ctypes.c_char_p,
    ctypes.POINTER(ctypes.c_char_p),
    ctypes.POINTER(ctypes.c_char_p),
    ctypes.POINTER(ctypes.c_void_p),
]
libgdkpixbuf.gdk_pixbuf_savev.restype = ctypes.c_int

libgobject.g_object_unref.argtypes = [ctypes.c_void_p]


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

libpango.pango_font_description_from_string.argtypes = [ctypes.c_char_p]
libpango.pango_font_description_from_string.restype = ctypes.c_void_p
libpango.pango_font_description_free.argtypes = [ctypes.c_void_p]
libpango.pango_layout_set_font_description.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
libpango.pango_layout_set_text.argtypes = [ctypes.c_void_p, ctypes.c_char_p, ctypes.c_int]
libpango.pango_layout_get_pixel_extents.argtypes = [
    ctypes.c_void_p,
    ctypes.POINTER(PangoRectangle),
    ctypes.POINTER(PangoRectangle),
]


def register_fonts(font_dir: Path | None) -> None:
    libfc.FcInit()
    if font_dir and font_dir.is_dir():
        cfg = libfc.FcConfigGetCurrent()
        for fname in sorted(os.listdir(font_dir)):
            if fname.endswith((".ttf", ".otf")):
                libfc.FcConfigAppFontAddFile(cfg, str(font_dir / fname).encode("utf-8"))


def hex_rgba(h: str, a: float = 1.0) -> tuple[float, float, float, float]:
    h = h.lstrip("#")
    return (
        int(h[0:2], 16) / 255.0,
        int(h[2:4], 16) / 255.0,
        int(h[4:6], 16) / 255.0,
        a,
    )


def rounded_rect(cr, x: float, y: float, w: float, h: float, r: float) -> None:
    r = min(r, w / 2.0, h / 2.0)
    libcairo.cairo_new_sub_path(cr)
    libcairo.cairo_arc(cr, x + w - r, y + r, r, -math.pi / 2.0, 0.0)
    libcairo.cairo_arc(cr, x + w - r, y + h - r, r, 0.0, math.pi / 2.0)
    libcairo.cairo_arc(cr, x + r, y + h - r, r, math.pi / 2.0, math.pi)
    libcairo.cairo_arc(cr, x + r, y + r, r, math.pi, 3.0 * math.pi / 2.0)
    libcairo.cairo_close_path(cr)


def load_pixbuf(path: Path):
    err = ctypes.c_void_p(None)
    pb = libgdkpixbuf.gdk_pixbuf_new_from_file(str(path).encode("utf-8"), ctypes.byref(err))
    if not pb:
        raise RuntimeError(f"Failed to load image: {path}")
    return pb


def strip_and_save_jpeg(src: Path, dst: Path, quality: int = 90) -> None:
    """Re-encode JPEG via GdkPixbuf to strip EXIF/device metadata cleanly."""
    pb = load_pixbuf(src)
    try:
        dst.parent.mkdir(parents=True, exist_ok=True)
        keys = (ctypes.c_char_p * 2)(b"quality", None)
        vals = (ctypes.c_char_p * 2)(str(quality).encode("ascii"), None)
        err = ctypes.c_void_p(None)
        ok = libgdkpixbuf.gdk_pixbuf_savev(
            pb, str(dst).encode("utf-8"), b"jpeg", keys, vals, ctypes.byref(err)
        )
        if not ok:
            raise RuntimeError(f"Failed to save stripped JPEG: {dst}")
    finally:
        libgobject.g_object_unref(pb)


def pixbuf_to_cairo_surface(pb) -> tuple[ctypes.c_void_p, bytearray]:
    """Convert an RGB/RGBA GdkPixbuf to a premultiplied CAIRO_FORMAT_ARGB32 surface."""
    w = libgdkpixbuf.gdk_pixbuf_get_width(pb)
    h = libgdkpixbuf.gdk_pixbuf_get_height(pb)
    rowstride = libgdkpixbuf.gdk_pixbuf_get_rowstride(pb)
    n_ch = libgdkpixbuf.gdk_pixbuf_get_n_channels(pb)
    ptr = libgdkpixbuf.gdk_pixbuf_get_pixels(pb)
    src_bytes = ctypes.string_at(ptr, rowstride * h)

    dst_stride = libcairo.cairo_format_stride_for_width(CAIRO_FORMAT_ARGB32, w)
    buf = bytearray(dst_stride * h)

    # Little-endian ARGB32 byte order is B, G, R, A.
    for y in range(h):
        src_row = src_bytes[y * rowstride : y * rowstride + w * n_ch]
        dst_off = y * dst_stride
        if n_ch == 3:
            # Fast slicing for RGB -> BGRA (alpha=255)
            buf[dst_off + 0 : dst_off + w * 4 : 4] = src_row[2::3]
            buf[dst_off + 1 : dst_off + w * 4 : 4] = src_row[1::3]
            buf[dst_off + 2 : dst_off + w * 4 : 4] = src_row[0::3]
            buf[dst_off + 3 : dst_off + w * 4 : 4] = b"\xff" * w
        else:
            for x in range(w):
                r = src_row[x * 4]
                g = src_row[x * 4 + 1]
                b = src_row[x * 4 + 2]
                a = src_row[x * 4 + 3]
                p = dst_off + x * 4
                buf[p] = (b * a) // 255
                buf[p + 1] = (g * a) // 255
                buf[p + 2] = (r * a) // 255
                buf[p + 3] = a

    arr = (ctypes.c_ubyte * len(buf)).from_buffer(buf)
    surf = libcairo.cairo_image_surface_create_for_data(
        ctypes.addressof(arr), CAIRO_FORMAT_ARGB32, w, h, dst_stride
    )
    return surf, (buf, arr)


def load_cropped_surface(
    path: Path, crop: tuple[int, int, int, int] | None, target_w: int, target_h: int
):
    pb = load_pixbuf(path)
    sub = None
    scaled = None
    try:
        src_pb = pb
        if crop is not None:
            cx, cy, cw, ch = crop
            sub = libgdkpixbuf.gdk_pixbuf_new_subpixbuf(pb, cx, cy, cw, ch)
            src_pb = sub
        scaled = libgdkpixbuf.gdk_pixbuf_scale_simple(
            src_pb, target_w, target_h, GDK_INTERP_HYPER
        )
        return pixbuf_to_cairo_surface(scaled)
    finally:
        if scaled:
            libgobject.g_object_unref(scaled)
        if sub:
            libgobject.g_object_unref(sub)
        libgobject.g_object_unref(pb)


def draw_text(
    cr,
    text: str,
    x: float,
    y: float,
    font_desc: str,
    color_hex: str,
    alpha: float = 1.0,
    align: str = "left",
) -> tuple[int, int]:
    layout = libpangocairo.pango_cairo_create_layout(cr)
    desc = libpango.pango_font_description_from_string(font_desc.encode("utf-8"))
    libpango.pango_layout_set_font_description(layout, desc)
    libpango.pango_font_description_free(desc)
    libpango.pango_layout_set_text(layout, text.encode("utf-8"), -1)
    ink = PangoRectangle()
    logical = PangoRectangle()
    libpango.pango_layout_get_pixel_extents(layout, ctypes.byref(ink), ctypes.byref(logical))

    draw_x = x
    if align == "center":
        draw_x = x - logical.width / 2.0
    elif align == "right":
        draw_x = x - logical.width

    libcairo.cairo_save(cr)
    libcairo.cairo_set_source_rgba(cr, *hex_rgba(color_hex, alpha))
    libcairo.cairo_move_to(cr, draw_x, y)
    libpangocairo.pango_cairo_show_layout(cr, layout)
    libcairo.cairo_restore(cr)
    libgobject.g_object_unref(layout)
    return logical.width, logical.height


def draw_shadow(cr, x: float, y: float, w: float, h: float, r: float, layers: int = 12) -> None:
    for i in range(layers, 0, -1):
        spread = i * 2.2
        y_off = i * 1.4 + 4.0
        alpha = 0.042 * ((layers - i + 1) / layers)
        rounded_rect(cr, x - spread * 0.5, y + y_off - spread * 0.25, w + spread, h + spread * 0.85, r + spread * 0.35)
        libcairo.cairo_set_source_rgba(cr, 0.0, 0.01, 0.04, alpha)
        libcairo.cairo_fill(cr)


def draw_background(cr, width: int, height: int) -> None:
    # Midnight navy-to-indigo diagonal canvas matching Akshar's social preview branding
    bg = libcairo.cairo_pattern_create_linear(0.0, 0.0, float(width), float(height))
    libcairo.cairo_pattern_add_color_stop_rgba(bg, 0.0, *hex_rgba("#080D1B", 1.0))
    libcairo.cairo_pattern_add_color_stop_rgba(bg, 0.52, *hex_rgba("#0D1630", 1.0))
    libcairo.cairo_pattern_add_color_stop_rgba(bg, 1.0, *hex_rgba("#121D3D", 1.0))
    libcairo.cairo_set_source(cr, bg)
    libcairo.cairo_paint(cr)
    libcairo.cairo_pattern_destroy(bg)

    # Subtle ambient radial glows (electric blue + soft crimson heritage accent)
    glow1 = libcairo.cairo_pattern_create_radial(
        width * 0.22, height * 0.35, 30.0, width * 0.22, height * 0.35, width * 0.38
    )
    libcairo.cairo_pattern_add_color_stop_rgba(glow1, 0.0, *hex_rgba("#3B82F6", 0.16))
    libcairo.cairo_pattern_add_color_stop_rgba(glow1, 1.0, *hex_rgba("#3B82F6", 0.0))
    libcairo.cairo_set_source(cr, glow1)
    libcairo.cairo_paint(cr)
    libcairo.cairo_pattern_destroy(glow1)

    glow2 = libcairo.cairo_pattern_create_radial(
        width * 0.82, height * 0.72, 20.0, width * 0.82, height * 0.72, width * 0.34
    )
    libcairo.cairo_pattern_add_color_stop_rgba(glow2, 0.0, *hex_rgba("#DC143C", 0.12))
    libcairo.cairo_pattern_add_color_stop_rgba(glow2, 1.0, *hex_rgba("#DC143C", 0.0))
    libcairo.cairo_set_source(cr, glow2)
    libcairo.cairo_paint(cr)
    libcairo.cairo_pattern_destroy(glow2)

    # Subtle dot matrix texture
    libcairo.cairo_set_source_rgba(cr, 1.0, 1.0, 1.0, 0.03)
    for gx in range(36, width, 44):
        for gy in range(36, height, 44):
            libcairo.cairo_arc(cr, float(gx), float(gy), 1.1, 0.0, 2.0 * math.pi)
            libcairo.cairo_fill(cr)

    # Crisp outer inner-hairline frame
    rounded_rect(cr, 14.0, 14.0, width - 28.0, height - 28.0, 24.0)
    libcairo.cairo_set_source_rgba(cr, 1.0, 1.0, 1.0, 0.08)
    libcairo.cairo_set_line_width(cr, 1.4)
    libcairo.cairo_stroke(cr)


def draw_pill(cr, text: str, right_x: float, y: float, accent: str = "#60A5FA") -> float:
    layout = libpangocairo.pango_cairo_create_layout(cr)
    desc = libpango.pango_font_description_from_string(b"Inter SemiBold 11.5")
    libpango.pango_layout_set_font_description(layout, desc)
    libpango.pango_font_description_free(desc)
    libpango.pango_layout_set_text(layout, text.encode("utf-8"), -1)
    ink = PangoRectangle()
    logical = PangoRectangle()
    libpango.pango_layout_get_pixel_extents(layout, ctypes.byref(ink), ctypes.byref(logical))
    libgobject.g_object_unref(layout)

    pad_x = 16.0
    pill_h = 34.0
    pill_w = logical.width + pad_x * 2.0
    px = right_x - pill_w

    rounded_rect(cr, px, y, pill_w, pill_h, pill_h / 2.0)
    libcairo.cairo_set_source_rgba(cr, *hex_rgba("#1E293B", 0.72))
    libcairo.cairo_fill_preserve(cr)
    libcairo.cairo_set_source_rgba(cr, *hex_rgba(accent, 0.38))
    libcairo.cairo_set_line_width(cr, 1.1)
    libcairo.cairo_stroke(cr)

    draw_text(
        cr,
        text,
        px + pad_x,
        y + (pill_h - logical.height) / 2.0 - 1.0,
        "Inter SemiBold 11.5",
        "#E2E8F0",
        0.96,
    )
    return px - 12.0


def draw_image_card(
    cr,
    img_path: Path,
    x: float,
    y: float,
    w: int,
    h: int,
    radius: float,
    title: str,
    subtitle: str,
    crop: tuple[int, int, int, int] | None = None,
    bezel: float = 8.0,
    badge: str | None = None,
) -> None:
    # Outer dark slate card bezel
    outer_x = x - bezel
    outer_y = y - bezel
    outer_w = w + bezel * 2.0
    outer_h = h + bezel * 2.0
    outer_r = radius + bezel * 0.7

    draw_shadow(cr, outer_x, outer_y, outer_w, outer_h, outer_r)

    rounded_rect(cr, outer_x, outer_y, outer_w, outer_h, outer_r)
    libcairo.cairo_set_source_rgba(cr, *hex_rgba("#0F172A", 0.96))
    libcairo.cairo_fill_preserve(cr)
    libcairo.cairo_set_source_rgba(cr, 1.0, 1.0, 1.0, 0.14)
    libcairo.cairo_set_line_width(cr, 1.3)
    libcairo.cairo_stroke(cr)

    surf, _keep = load_cropped_surface(img_path, crop, w, h)
    try:
        libcairo.cairo_save(cr)
        rounded_rect(cr, x, y, float(w), float(h), radius)
        libcairo.cairo_clip(cr)
        libcairo.cairo_set_source_surface(cr, surf, x, y)
        pat = libcairo.cairo_get_source(cr)
        libcairo.cairo_pattern_set_filter(pat, CAIRO_FILTER_BEST)
        libcairo.cairo_paint(cr)
        libcairo.cairo_restore(cr)
    finally:
        libcairo.cairo_surface_destroy(surf)

    # Subtle inner glass rim on screen
    rounded_rect(cr, x, y, float(w), float(h), radius)
    libcairo.cairo_set_source_rgba(cr, 0.0, 0.0, 0.0, 0.16)
    libcairo.cairo_set_line_width(cr, 1.0)
    libcairo.cairo_stroke(cr)

    # Caption underneath
    cap_y = outer_y + outer_h + 10.0
    if badge:
        bw, _ = draw_text(cr, badge, outer_x + 2.0, cap_y, "Noto Sans Devanagari SemiBold 11.5", "#F87171", 0.98)
        draw_text(cr, title, outer_x + bw + 10.0, cap_y, "Plus Jakarta Sans Bold 12", "#F8FAFC", 0.98)
    else:
        draw_text(cr, title, outer_x + 2.0, cap_y, "Plus Jakarta Sans Bold 12", "#F8FAFC", 0.98)
    draw_text(cr, subtitle, outer_x + 2.0, cap_y + 22.0, "Inter Regular 10.5", "#94A3B8", 0.94)


def render_hero_collage(shots_dir: Path, out_png: Path) -> None:
    width, height = 1884, 1112
    surface = libcairo.cairo_image_surface_create(CAIRO_FORMAT_ARGB32, width, height)
    cr = libcairo.cairo_create(surface)
    libcairo.cairo_set_antialias(cr, CAIRO_ANTIALIAS_BEST)

    draw_background(cr, width, height)

    # Header bar
    draw_text(cr, "अक्षर", 56.0, 38.0, "Noto Sans Devanagari Bold 28", "#FFFFFF", 1.0)
    draw_text(cr, "|  Akshar on Android", 156.0, 46.0, "Plus Jakarta Sans Bold 22", "#E2E8F0", 0.98)
    draw_text(
        cr,
        "Real physical-device screenshots - Your language. Your keyboard. Your privacy.",
        56.0,
        88.0,
        "Inter Regular 12.5",
        "#94A3B8",
        0.96,
    )

    rx = width - 56.0
    rx = draw_pill(cr, "Apache-2.0 Open Source", rx, 48.0, "#60A5FA")
    rx = draw_pill(cr, "Zero Ads & Tracking", rx, 48.0, "#34D399")
    rx = draw_pill(cr, "100% Offline Core", rx, 48.0, "#F87171")

    # Subtle divider line
    libcairo.cairo_move_to(cr, 56.0, 124.0)
    libcairo.cairo_line_to(cr, width - 56.0, 124.0)
    libcairo.cairo_set_source_rgba(cr, 1.0, 1.0, 1.0, 0.08)
    libcairo.cairo_set_line_width(cr, 1.0)
    libcairo.cairo_stroke(cr)

    # Left Hero Full-Phone Frame: exact 923:2000 aspect ratio (399 x 864)
    hero_x = 64.0
    hero_y = 152.0
    hero_w = 399
    hero_h = 864
    draw_image_card(
        cr,
        shots_dir / "akshar-bakaman.jpg",
        hero_x,
        hero_y,
        hero_w,
        hero_h,
        radius=26.0,
        title="Traditional Bakaman (बकमान)",
        subtitle="Home setup + 4-row Nepali layout & flag switch",
        crop=None,
        bezel=10.0,
    )

    # Right 3x2 Grid: exact 923:890 aspect ratio (408 x 393) aligned top & bottom with hero phone
    kb_crop = (0, 1090, 923, 890)
    grid_x0 = hero_x + hero_w + 54.0
    grid_y0 = 152.0
    card_w = 408
    card_h = 393
    col_gap = 34.0
    row_gap = 78.0

    cards = [
        (
            "akshar-romanized.jpg",
            "Romanized Nepali",
            "Offline phonetic typing (hamro -> हाम्रो)",
            0,
            0,
        ),
        (
            "akshar-alphabet.jpg",
            "Nepali Alphabet (वर्णमाला)",
            "Direct Devanagari consonants & vowels",
            1,
            0,
        ),
        (
            "akshar-bs-date.jpg",
            "Bikram Sambat Date (मिति)",
            "1-tap BS / AD Nepali date converter",
            2,
            0,
        ),
        (
            "akshar-snippets.jpg",
            "Nepali Quick Snippets (वाक्यांश)",
            "Greetings, formal phrases & festival wishes",
            0,
            1,
        ),
        (
            "akshar-quick-actions.jpg",
            "Quick Actions & Resize",
            "Undo, Redo, Floating, Resize & One-handed",
            1,
            1,
        ),
        (
            "akshar-emoji.jpg",
            "Emoji Picker & Offline Search",
            "Full emoji panel with Nepali keyword search",
            2,
            1,
        ),
    ]

    for fname, title, subtitle, col, row in cards:
        cx = grid_x0 + col * (card_w + col_gap)
        cy = grid_y0 + row * (card_h + row_gap)
        draw_image_card(
            cr,
            shots_dir / fname,
            cx,
            cy,
            card_w,
            card_h,
            radius=16.0,
            title=title,
            subtitle=subtitle,
            crop=kb_crop,
            bezel=7.0,
        )

    out_png.parent.mkdir(parents=True, exist_ok=True)
    status = libcairo.cairo_surface_write_to_png(surface, str(out_png).encode("utf-8"))
    libcairo.cairo_destroy(cr)
    libcairo.cairo_surface_destroy(surface)
    if status != 0:
        raise RuntimeError(f"cairo_surface_write_to_png failed with status {status}")


def render_layouts_strip(shots_dir: Path, out_png: Path) -> None:
    """Clean 3-panel keyboard layouts strip for docs, Wiki, and website Features."""
    width, height = 1600, 650
    surface = libcairo.cairo_image_surface_create(CAIRO_FORMAT_ARGB32, width, height)
    cr = libcairo.cairo_create(surface)
    libcairo.cairo_set_antialias(cr, CAIRO_ANTIALIAS_BEST)

    draw_background(cr, width, height)

    draw_text(
        cr,
        "Akshar Nepali Keyboard Layouts on Android",
        52.0,
        34.0,
        "Plus Jakarta Sans Bold 19",
        "#F8FAFC",
        0.98,
    )
    draw_text(
        cr,
        "Switch instantly with the bottom-row flag key; long-press Spacebar for the Android System Keyboard Picker.",
        52.0,
        70.0,
        "Inter Regular 11.5",
        "#94A3B8",
        0.95,
    )

    kb_crop = (0, 1090, 923, 890)
    card_w = 468
    card_h = 451
    gap = 42.0
    x0 = (width - (3 * card_w + 2 * gap)) / 2.0
    y0 = 114.0

    panels = [
        ("akshar-bakaman.jpg", "Traditional Bakaman (बकमान)", "MPP/LTK 4-row direct Devanagari + Preeti mode"),
        ("akshar-romanized.jpg", "Romanized Nepali (रोमनाइज्ड)", "Offline transliteration + bilingual English"),
        ("akshar-alphabet.jpg", "Nepali Alphabet (वर्णमाला)", "Alphabetical Devanagari for learners & casual typing"),
    ]
    for idx, (fname, title, subtitle) in enumerate(panels):
        draw_image_card(
            cr,
            shots_dir / fname,
            x0 + idx * (card_w + gap),
            y0,
            card_w,
            card_h,
            radius=16.0,
            title=title,
            subtitle=subtitle,
            crop=kb_crop,
            bezel=7.0,
        )

    out_png.parent.mkdir(parents=True, exist_ok=True)
    status = libcairo.cairo_surface_write_to_png(surface, str(out_png).encode("utf-8"))
    libcairo.cairo_destroy(cr)
    libcairo.cairo_surface_destroy(surface)
    if status != 0:
        raise RuntimeError(f"cairo_surface_write_to_png failed with status {status}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Build Akshar screenshot collages.")
    parser.add_argument(
        "--shots-dir",
        type=Path,
        default=Path("docs/assets/screenshots"),
        help="Directory containing the clean named akshar-*.jpg screenshots.",
    )
    parser.add_argument(
        "--website-dir",
        type=Path,
        default=Path("website/static/screenshots"),
        help="Mirror directory for the SvelteKit website static assets.",
    )
    parser.add_argument(
        "--font-dir",
        type=Path,
        default=Path("/tmp/akshar-brand-fonts"),
        help="Optional directory with Inter/PlusJakartaSans/NotoSansDevanagari TTF fonts.",
    )
    parser.add_argument(
        "--import-raw",
        nargs=7,
        metavar=("BAKAMAN", "ROMANIZED", "ALPHABET", "BS_DATE", "SNIPPETS", "QUICK_ACTIONS", "EMOJI"),
        help="Optional 7 raw screenshot paths to strip metadata and import into --shots-dir first.",
    )
    args = parser.parse_args()

    register_fonts(args.font_dir)

    names = [
        "akshar-bakaman.jpg",
        "akshar-romanized.jpg",
        "akshar-alphabet.jpg",
        "akshar-bs-date.jpg",
        "akshar-snippets.jpg",
        "akshar-quick-actions.jpg",
        "akshar-emoji.jpg",
    ]
    if args.import_raw:
        for raw, name in zip(args.import_raw, names):
            strip_and_save_jpeg(Path(raw), args.shots_dir / name, quality=90)

    collage_path = args.shots_dir / "akshar-collage.png"
    strip_path = args.shots_dir / "akshar-layouts-strip.png"
    render_hero_collage(args.shots_dir, collage_path)
    render_layouts_strip(args.shots_dir, strip_path)

    if args.website_dir:
        args.website_dir.mkdir(parents=True, exist_ok=True)
        for fname in [*names, "akshar-collage.png", "akshar-layouts-strip.png"]:
            shutil.copy2(args.shots_dir / fname, args.website_dir / fname)

    print(f"Rendered {collage_path} ({collage_path.stat().st_size} B)")
    print(f"Rendered {strip_path} ({strip_path.stat().st_size} B)")


if __name__ == "__main__":
    main()
