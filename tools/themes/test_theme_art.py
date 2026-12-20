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
from pathlib import Path
from typing import Dict, Tuple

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


if __name__ == "__main__":
    unittest.main(verbosity=2)
