#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Tests for Akshar built-in theme artwork generator, stylesheets, and contrast."""

from __future__ import annotations

import json
import struct
import sys
import tempfile
import unittest
import zlib
from pathlib import Path
from typing import Dict, Sequence, Tuple

REPO_ROOT = Path(__file__).resolve().parents[2]
THEMES_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "ime" / "theme" / "org.projectakshar.themes"
STYLESHEETS_DIR = THEMES_DIR / "stylesheets"
IMAGES_DIR = THEMES_DIR / "images"
EXTENSION_JSON = THEMES_DIR / "extension.json"

sys.path.insert(0, str(Path(__file__).resolve().parent))
import generate_theme_art  # noqa: E402

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
MAX_PNG_BYTES = 400 * 1024
EXPECTED_WIDTH = 1080
EXPECTED_HEIGHT = 720

NEW_THEMES = (
    ("akshar_everest_day", "Akshar Everest (Day)", "everest", False),
    ("akshar_chandra_surya_night", "Akshar Chandra-Surya (Night)", "chandra_surya", True),
    ("akshar_jhanda_night", "Akshar Jhanda (Night)", "jhanda", True),
    ("akshar_rastriya_day", "Akshar Rastriya (Day)", "rastriya", False),
    ("akshar_dhaka_topi_day", "Akshar Dhaka Topi (Day)", "dhaka_topi", False),
    ("akshar_daura_day", "Akshar Daura (Day)", "daura", False),
)

EXPECTED_PALETTES = {
    "akshar_everest_day": ("#DCE8F5", "#FFFFFFE6", "#14284B", "#1F5FA8"),
    "akshar_chandra_surya_night": ("#0B1B3A", "#16294FE0", "#F3F6FF", "#DC143C"),
    "akshar_jhanda_night": ("#8E0E24", "#B3122EE0", "#FFFFFF", "#003893"),
    "akshar_rastriya_day": ("#F4F7F2", "#FFFFFF", "#1E2A1E", "#C8102E"),
    "akshar_dhaka_topi_day": ("#EFE6DA", "#FFFFFFE8", "#2B1D14", "#9C2A1F"),
    "akshar_daura_day": ("#F6F1E7", "#FFFDF8", "#2E2A22", "#6E5A3A"),
}


def parse_snygg_hex(value: str) -> Tuple[int, int, int, float]:
    """Parse Snygg #RRGGBB or #RRGGBBAA (alpha last) hex color."""
    s = value.strip()
    if not s.startswith("#") or len(s) not in (7, 9):
        raise ValueError(f"Unsupported Snygg hex color: {value!r}")
    r = int(s[1:3], 16)
    g = int(s[3:5], 16)
    b = int(s[5:7], 16)
    a = int(s[7:9], 16) / 255.0 if len(s) == 9 else 1.0
    return (r, g, b, a)


def composite_over(fg: Tuple[int, int, int, float], bg: Tuple[int, int, int, float]) -> Tuple[float, float, float]:
    """Alpha-composite fg RGBA over opaque bg RGB."""
    fr, fg_c, fb, fa = fg
    br, bg_c, bb, _ = bg
    return (
        fr * fa + br * (1.0 - fa),
        fg_c * fa + bg_c * (1.0 - fa),
        fb * fa + bb * (1.0 - fa),
    )


def relative_luminance(rgb: Tuple[float, float, float]) -> float:
    """Compute WCAG 2.1 relative luminance for 0..255 sRGB channel values."""
    def channel(c: float) -> float:
        s = c / 255.0
        return s / 12.92 if s <= 0.03928 else ((s + 0.055) / 1.055) ** 2.4

    r, g, b = rgb
    return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)


def contrast_ratio(rgb1: Tuple[float, float, float], rgb2: Tuple[float, float, float]) -> float:
    """Compute WCAG 2.1 contrast ratio between two opaque RGB colors."""
    l1 = relative_luminance(rgb1)
    l2 = relative_luminance(rgb2)
    lighter, darker = (l1, l2) if l1 >= l2 else (l2, l1)
    return (lighter + 0.05) / (darker + 0.05)


def load_stylesheet(theme_id: str) -> Dict:
    path = STYLESHEETS_DIR / f"{theme_id}.json"
    return json.loads(path.read_text(encoding="utf-8"))


def decode_png_rgba(path: Path) -> Tuple[int, int, bytearray]:
    """Decode an uncompressed-filter (type 0) 8-bit RGBA PNG into (width, height, rgba_bytes)."""
    data = path.read_bytes()
    if not data.startswith(PNG_SIGNATURE):
        raise ValueError(f"Invalid PNG signature in {path}")
    pos = 8
    width = height = 0
    idat = bytearray()
    while pos < len(data):
        length, chunk_type = struct.unpack(">I4s", data[pos : pos + 8])
        payload = data[pos + 8 : pos + 8 + length]
        pos += 12 + length
        if chunk_type == b"IHDR":
            width, height = struct.unpack(">II", payload[:8])
        elif chunk_type == b"IDAT":
            idat.extend(payload)
    raw = zlib.decompress(bytes(idat))
    stride = width * 4
    rgba = bytearray(width * height * 4)
    for y in range(height):
        if raw[y * (stride + 1)] != 0:
            raise ValueError(f"Unsupported PNG filter {raw[y * (stride + 1)]} on row {y}")
        rgba[y * stride : (y + 1) * stride] = raw[y * (stride + 1) + 1 : (y + 1) * (stride + 1)]
    return width, height, rgba


def sample_rgb(rgba: bytearray, width: int, x: float, y: float) -> Tuple[int, int, int]:
    idx = (int(round(y)) * width + int(round(x))) * 4
    return (rgba[idx], rgba[idx + 1], rgba[idx + 2])


def _segments_intersect(
    a: Tuple[float, float],
    b: Tuple[float, float],
    c: Tuple[float, float],
    d: Tuple[float, float],
) -> bool:
    def orient(p: Tuple[float, float], q: Tuple[float, float], r: Tuple[float, float]) -> float:
        return (q[0] - p[0]) * (r[1] - p[1]) - (q[1] - p[1]) * (r[0] - p[0])

    def on_seg(p: Tuple[float, float], q: Tuple[float, float], r: Tuple[float, float]) -> bool:
        return (
            min(p[0], r[0]) <= q[0] <= max(p[0], r[0])
            and min(p[1], r[1]) <= q[1] <= max(p[1], r[1])
        )

    o1 = orient(a, b, c)
    o2 = orient(a, b, d)
    o3 = orient(c, d, a)
    o4 = orient(c, d, b)
    if (o1 > 0) != (o2 > 0) and (o3 > 0) != (o4 > 0):
        return True
    if o1 == 0 and on_seg(a, c, b):
        return True
    if o2 == 0 and on_seg(a, d, b):
        return True
    if o3 == 0 and on_seg(c, a, d):
        return True
    if o4 == 0 and on_seg(c, b, d):
        return True
    return False


def _polygon_has_self_intersection(pts: Sequence[Tuple[float, float]]) -> bool:
    n = len(pts)
    for i in range(n):
        a, b = pts[i], pts[(i + 1) % n]
        for j in range(i + 2, n):
            if i == 0 and j == n - 1:
                continue
            c, d = pts[j], pts[(j + 1) % n]
            if _segments_intersect(a, b, c, d):
                return True
    return False


class TestThemeArtAndStylesheets(unittest.TestCase):
    def test_generator_is_deterministic(self) -> None:
        with tempfile.TemporaryDirectory() as tmp1, tempfile.TemporaryDirectory() as tmp2:
            out1 = Path(tmp1)
            out2 = Path(tmp2)
            paths1 = generate_theme_art.generate(out1)
            paths2 = generate_theme_art.generate(out2)

            expected_names = [f"{img}.png" for _, _, img, _ in NEW_THEMES]
            self.assertEqual([p.name for p in paths1], expected_names)
            self.assertEqual([p.name for p in paths2], expected_names)

            for p1, p2 in zip(paths1, paths2):
                generated_bytes = p1.read_bytes()
                self.assertEqual(
                    generated_bytes,
                    p2.read_bytes(),
                    f"Generated PNG {p1.name} is not deterministic across runs",
                )
                committed_path = IMAGES_DIR / p1.name
                self.assertTrue(committed_path.is_file(), f"Missing committed PNG {committed_path}")
                self.assertEqual(
                    generated_bytes,
                    committed_path.read_bytes(),
                    f"Committed PNG {committed_path.name} differs from generator output",
                )

    def test_pngs_valid_and_sized(self) -> None:
        for _, _, image_name, _ in NEW_THEMES:
            png_path = IMAGES_DIR / f"{image_name}.png"
            self.assertTrue(png_path.is_file(), f"Missing generated PNG: {png_path}")
            data = png_path.read_bytes()
            self.assertTrue(data.startswith(PNG_SIGNATURE), f"Invalid PNG signature in {png_path.name}")
            self.assertLess(
                len(data),
                MAX_PNG_BYTES,
                f"{png_path.name} is {len(data)} bytes (must be < {MAX_PNG_BYTES})",
            )
            # IHDR chunk immediately follows the 8-byte PNG signature.
            ihdr_len, ihdr_type = struct.unpack(">I4s", data[8:16])
            self.assertEqual(ihdr_type, b"IHDR", f"First chunk is not IHDR in {png_path.name}")
            self.assertEqual(ihdr_len, 13, f"Invalid IHDR length in {png_path.name}")
            width, height = struct.unpack(">II", data[16:24])
            self.assertEqual(
                (width, height),
                (EXPECTED_WIDTH, EXPECTED_HEIGHT),
                f"{png_path.name} dimensions {(width, height)} != {(EXPECTED_WIDTH, EXPECTED_HEIGHT)}",
            )

    def test_every_new_stylesheet_references_existing_image(self) -> None:
        for theme_id, _, image_name, _ in NEW_THEMES:
            sheet_path = STYLESHEETS_DIR / f"{theme_id}.json"
            self.assertTrue(sheet_path.is_file(), f"Missing stylesheet: {sheet_path}")
            sheet = load_stylesheet(theme_id)
            window = sheet.get("window", {})
            expected_uri = f"uri(`flex:/images/{image_name}.png`)"
            self.assertEqual(
                window.get("background-image"),
                expected_uri,
                f"{theme_id}: window.background-image must be {expected_uri!r}",
            )
            self.assertEqual(
                window.get("content-scale"),
                "crop",
                f"{theme_id}: window.content-scale must be 'crop'",
            )
            img_path = IMAGES_DIR / f"{image_name}.png"
            self.assertTrue(img_path.is_file(), f"{theme_id}: referenced image missing at {img_path}")
            # Ensure background-image is set on the window rule only.
            for rule_name, rule_props in sheet.items():
                if rule_name in ("$schema", "@defines", "window") or not isinstance(rule_props, dict):
                    continue
                self.assertNotIn(
                    "background-image",
                    rule_props,
                    f"{theme_id}: background-image must only be on 'window', found on {rule_name!r}",
                )

    def test_every_theme_is_complete_without_image(self) -> None:
        base_sheet = json.loads((STYLESHEETS_DIR / "akshar_day.json").read_text(encoding="utf-8"))
        base_rules = {k for k in base_sheet.keys() if k not in ("$schema", "@defines")}

        for theme_id, _, _, _ in NEW_THEMES:
            sheet = load_stylesheet(theme_id)
            defines = sheet.get("@defines", {})
            self.assertTrue(sheet.get("window", {}).get("background"), f"{theme_id}: missing window.background")
            self.assertTrue(sheet.get("key", {}).get("background"), f"{theme_id}: missing key.background")
            self.assertTrue(sheet.get("key", {}).get("foreground"), f"{theme_id}: missing key.foreground")
            self.assertTrue(sheet.get("smartbar", {}).get("background"), f"{theme_id}: missing smartbar.background")

            # Every rule from akshar_day.json must be preserved.
            missing_rules = base_rules - set(sheet.keys())
            self.assertEqual(missing_rules, set(), f"{theme_id}: missing base rules {sorted(missing_rules)}")

            # Every var(--...) reference used by window/key/smartbar must exist in @defines.
            for rule_name, prop_name in (
                ("window", "background"),
                ("key", "background"),
                ("key", "foreground"),
                ("smartbar", "background"),
            ):
                val = sheet[rule_name][prop_name]
                if val.startswith("var(") and val.endswith(")"):
                    var_name = val[4:-1].strip()
                    self.assertIn(var_name, defines, f"{theme_id}: {rule_name}.{prop_name} references undefined {var_name}")

    def test_key_label_contrast_meets_wcag_aa(self) -> None:
        for theme_id, _, _, _ in NEW_THEMES:
            sheet = load_stylesheet(theme_id)
            defines = sheet["@defines"]

            exp_bg, exp_surface, exp_on_surface, exp_primary = EXPECTED_PALETTES[theme_id]
            self.assertEqual(defines["--background"].upper(), exp_bg)
            self.assertEqual(defines["--surface"].upper(), exp_surface)
            self.assertEqual(defines["--on-surface"].upper(), exp_on_surface)
            self.assertEqual(defines["--primary"].upper(), exp_primary)

            bg = parse_snygg_hex(defines["--background"])
            surface = parse_snygg_hex(defines["--surface"])
            on_surface = parse_snygg_hex(defines["--on-surface"])

            effective_key_bg = composite_over(surface, bg)
            effective_label = composite_over(on_surface, (*effective_key_bg, 1.0))
            ratio = contrast_ratio(effective_label, effective_key_bg)
            self.assertGreaterEqual(
                ratio,
                4.5,
                f"{theme_id}: key label contrast {ratio:.2f} < 4.5 WCAG AA",
            )

            # Also verify primary Enter-key contrast (--on-primary over --primary).
            primary = parse_snygg_hex(defines["--primary"])
            on_primary = parse_snygg_hex(defines["--on-primary"])
            primary_ratio = contrast_ratio(on_primary[:3], primary[:3])
            self.assertGreaterEqual(
                primary_ratio,
                4.5,
                f"{theme_id}: Enter key primary contrast {primary_ratio:.2f} < 4.5 WCAG AA",
            )

    def test_extension_lists_all_six_themes(self) -> None:
        ext = json.loads(EXTENSION_JSON.read_text(encoding="utf-8"))
        themes_by_id = {entry["id"]: entry for entry in ext.get("themes", [])}

        for theme_id, expected_label, _, expected_is_night in NEW_THEMES:
            self.assertIn(theme_id, themes_by_id, f"extension.json missing theme id {theme_id}")
            entry = themes_by_id[theme_id]
            self.assertEqual(entry.get("label"), expected_label, f"{theme_id}: unexpected label")
            self.assertEqual(
                entry.get("isNight"),
                expected_is_night,
                f"{theme_id}: isNight must match suffix ({expected_is_night})",
            )
            if theme_id.endswith("_night"):
                self.assertTrue(entry.get("isNight"), f"{theme_id}: _night suffix must have isNight=true")
            elif theme_id.endswith("_day"):
                self.assertFalse(entry.get("isNight"), f"{theme_id}: _day suffix must have isNight=false")

    def test_no_coat_of_arms(self) -> None:
        expected_motifs = ("hills", "rhododendron", "peaks")
        self.assertEqual(generate_theme_art.RASTRIYA_MOTIFS, expected_motifs)
        self.assertEqual(
            tuple(generate_theme_art.RASTRIYA_MOTIF_DRAWERS.keys()),
            expected_motifs,
            "RASTRIYA_MOTIF_DRAWERS must contain only the allowed non-emblem motifs",
        )
        for motif_name, fn in generate_theme_art.RASTRIYA_MOTIF_DRAWERS.items():
            self.assertTrue(callable(fn), f"Motif drawer for {motif_name!r} is not callable")
            self.assertIn(
                motif_name,
                fn.__name__,
                f"Motif drawer {fn.__name__!r} must be named for motif {motif_name!r}",
            )

        # Verify rendering Rastriya invokes strictly and exclusively the registered motif helpers.
        called_motifs = []
        original_drawers = dict(generate_theme_art.RASTRIYA_MOTIF_DRAWERS)
        spy_drawers = {}
        for motif_name, fn in original_drawers.items():
            def _make_spy(name: str, orig):
                def _spy(canvas):
                    called_motifs.append(name)
                    return orig(canvas)
                return _spy
            spy_drawers[motif_name] = _make_spy(motif_name, fn)

        canvas = generate_theme_art.Canvas(180, 120, supersample=3)
        try:
            generate_theme_art.RASTRIYA_MOTIF_DRAWERS.clear()
            generate_theme_art.RASTRIYA_MOTIF_DRAWERS.update(spy_drawers)
            generate_theme_art.render_rastriya(canvas)
        finally:
            generate_theme_art.RASTRIYA_MOTIF_DRAWERS.clear()
            generate_theme_art.RASTRIYA_MOTIF_DRAWERS.update(original_drawers)

        self.assertEqual(
            tuple(called_motifs),
            expected_motifs,
            f"render_rastriya must invoke only {expected_motifs}, invoked {tuple(called_motifs)}",
        )

        # Also verify render_rastriya draws zero shapes directly outside RASTRIYA_MOTIF_DRAWERS.
        direct_shape_calls = []

        class _NoDirectShapeCanvas(generate_theme_art.Canvas):
            def fill_polygon(self, points, rgba):
                direct_shape_calls.append("fill_polygon")

            def fill_circle(self, cx, cy, radius, rgba):
                direct_shape_calls.append("fill_circle")

            def fill_pattern(self, tile_width, tile_height, draw_tile, max_alpha=generate_theme_art.MAX_MOTIF_ALPHA):
                direct_shape_calls.append("fill_pattern")

        probe = _NoDirectShapeCanvas(60, 40, supersample=1)
        noop_drawers = {name: (lambda _c: None) for name in expected_motifs}
        try:
            generate_theme_art.RASTRIYA_MOTIF_DRAWERS.clear()
            generate_theme_art.RASTRIYA_MOTIF_DRAWERS.update(noop_drawers)
            generate_theme_art.render_rastriya(probe)
        finally:
            generate_theme_art.RASTRIYA_MOTIF_DRAWERS.clear()
            generate_theme_art.RASTRIYA_MOTIF_DRAWERS.update(original_drawers)

        self.assertEqual(
            direct_shape_calls,
            [],
            f"render_rastriya drew shapes outside RASTRIYA_MOTIF_DRAWERS: {direct_shape_calls}",
        )

        # Ensure motif alpha ceiling is enforced <= 0.35.
        self.assertLessEqual(generate_theme_art.MAX_MOTIF_ALPHA, 0.35)

    def test_jhanda_two_stacked_pennants_and_blue_border(self) -> None:
        outer, inner = generate_theme_art._jhanda_polygons()
        self.assertEqual(len(outer), 5)
        self.assertEqual(len(inner), 5)

        # Vertical hoist on the left; sharp top-left apex sloping down to upper tip;
        # deep waist notch separating a smaller upper pennant from a larger lower pennant.
        c_out, g_out, e_out, b_out, a_out = outer
        self.assertAlmostEqual(c_out[0], a_out[0], places=3)
        self.assertGreater(g_out[1] - c_out[1], 250.0, "Upper pennant top edge must slant down-right from apex")
        self.assertLess(e_out[0], g_out[0] - 180.0, "Waist notch must cut deeply back toward hoist")
        self.assertLess(g_out[0], b_out[0], "Upper pennant must be smaller/narrower than lower pennant")
        flag_height = a_out[1] - c_out[1]
        self.assertGreaterEqual(flag_height, EXPECTED_HEIGHT * 0.80)
        self.assertLessEqual(flag_height, EXPECTED_HEIGHT * 0.90)

        w, h, rgba = decode_png_rgba(IMAGES_DIR / "jhanda.png")
        self.assertEqual((w, h), (EXPECTED_WIDTH, EXPECTED_HEIGHT))

        # Every one of the five border sides must visibly read #003893-ish blue (not purple).
        for side_idx, side_name in enumerate(("upper_slant", "notch_horiz", "lower_slant", "bottom", "hoist")):
            o0, o1 = outer[side_idx], outer[(side_idx + 1) % 5]
            i0, i1 = inner[side_idx], inner[(side_idx + 1) % 5]
            mx = (o0[0] + o1[0] + i0[0] + i1[0]) * 0.25
            my = (o0[1] + o1[1] + i0[1] + i1[1]) * 0.25
            r, g, b = sample_rgb(rgba, w, mx, my)
            self.assertGreater(b, 100, f"jhanda {side_name} border blue too weak: {(r, g, b)}")
            self.assertGreater(b, r * 4, f"jhanda {side_name} border reads purple instead of blue: {(r, g, b)}")
            self.assertGreater(g, r, f"jhanda {side_name} border has purple red>green cast: {(r, g, b)}")

        # Background outside flag and inside notch cutout stays dark crimson (--background).
        bg_r, bg_g, bg_b = sample_rgb(rgba, w, 900, 360)
        notch_r, notch_g, notch_b = sample_rgb(rgba, w, 520, 420)
        upper_void_r, _, _ = sample_rgb(rgba, w, 500, 140)
        self.assertGreater(bg_r, 110)
        self.assertLess(bg_b, 50)
        self.assertAlmostEqual(notch_r, bg_r, delta=15)
        self.assertAlmostEqual(upper_void_r, bg_r, delta=15)

        # Both stacked pennants are filled with brighter Nepali crimson (#DC143C over #8E0E24).
        for label, pt in (("upper_pennant", (260, 260)), ("lower_pennant", (300, 540))):
            fr, fg, fb = sample_rgb(rgba, w, pt[0], pt[1])
            self.assertGreater(fr, bg_r + 15, f"{label} crimson field should stand out over background")
            self.assertGreater(fr, fb * 2.5, f"{label} should read crimson, got {(fr, fg, fb)}")

    def test_dhaka_topi_horizontal_multicolour_weave_bands(self) -> None:
        w, h, rgba = decode_png_rgba(IMAGES_DIR / "dhaka_topi.png")
        self.assertEqual((w, h), (EXPECTED_WIDTH, EXPECTED_HEIGHT))

        crimson = black = ochre = green = white = 0
        lum_sum = 0.0
        for i in range(0, len(rgba), 4):
            r, g, b = rgba[i], rgba[i + 1], rgba[i + 2]
            lum_sum += relative_luminance((float(r), float(g), float(b)))
            if r - g >= 25 and r - b >= 25 and g - b <= 12:
                crimson += 1
            elif max(r, g, b) < 185 and (max(r, g, b) - min(r, g, b)) < 25:
                black += 1
            elif r > g > b and (r - b) >= 40 and (g - b) >= 20:
                ochre += 1
            elif g > r + 5 and g > b + 5:
                green += 1
            elif r >= 242 and g >= 236 and b >= 226:
                white += 1

        # All five traditional Dhaka weave colours must be clearly represented.
        for name, count in (
            ("crimson", crimson),
            ("black", black),
            ("ochre", ochre),
            ("green", green),
            ("white", white),
        ):
            self.assertGreater(
                count,
                20_000,
                f"dhaka_topi.png missing sufficient {name} weave pixels (found {count})",
            )

        # Keep overall weave muted and light so key labels remain legible.
        mean_lum = lum_sum / (w * h)
        self.assertGreater(mean_lum, 0.60, f"dhaka_topi.png too dark for day theme (mean lum {mean_lum:.3f})")

        # Verify distinct horizontal band rhythm across the 240px weave cycle (not uniform argyle).
        row_green_excess = []
        row_red_excess = []
        for y in range(240):
            base = y * w * 4
            g_acc = 0
            r_acc = 0
            for x in range(0, w, 4):
                idx = base + x * 4
                r, g, b = rgba[idx], rgba[idx + 1], rgba[idx + 2]
                g_acc += g - r
                r_acc += r - g
            row_green_excess.append(g_acc / (w / 4))
            row_red_excess.append(r_acc / (w / 4))
        self.assertGreater(
            max(row_red_excess) - min(row_red_excess),
            25.0,
            "dhaka_topi.png should have distinct horizontal band variation",
        )
        self.assertGreater(
            max(row_green_excess),
            5.0,
            "dhaka_topi.png should include distinct green horizontal weave accent bands",
        )

    def test_everest_back_range_no_self_intersection(self) -> None:
        pts = generate_theme_art.EVEREST_BACK_RANGE_RIGHT
        self.assertIn((735, 456), pts)
        self.assertNotIn((735, 476), pts)
        self.assertFalse(
            _polygon_has_self_intersection(pts),
            "EVEREST_BACK_RANGE_RIGHT must not self-intersect",
        )


if __name__ == "__main__":
    unittest.main(verbosity=2)
