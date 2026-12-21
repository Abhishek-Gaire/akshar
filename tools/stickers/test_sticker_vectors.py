#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Tests for Akshar's illustrated Nepali character sticker VectorDrawables and generator."""

from __future__ import annotations

import re
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
DRAWABLE_DIR = REPO_ROOT / "app" / "src" / "main" / "res" / "drawable"
PACKS_KT = (REPO_ROOT / "app" / "src" / "main" / "kotlin" / "dev" / "patrickgold" / "florisboard" / "ime"
            / "utilities" / "NepaliStickerPacks.kt")

sys.path.insert(0, str(Path(__file__).resolve().parent))
import generate_sticker_vectors as gen  # noqa: E402
import sticker_engine as eng  # noqa: E402

ANDROID_NS = "http://schemas.android.com/apk/res/android"
A = "{" + ANDROID_NS + "}"
MAX_TOTAL_BYTES = 100 * 1024
MAX_FILE_BYTES = 8 * 1024
COLOR_RE = re.compile(r"^#(?:[0-9A-Fa-f]{3}|[0-9A-Fa-f]{4}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")
ALLOWED_VECTOR_ATTRS = {A + "width", A + "height", A + "viewportWidth", A + "viewportHeight"}
ALLOWED_PATH_ATTRS = {
    A + "pathData", A + "fillColor", A + "strokeColor", A + "strokeWidth", A + "strokeLineCap",
    A + "strokeLineJoin",
}


def sticker_files():
    return sorted(DRAWABLE_DIR.glob(gen.DRAWABLE_PREFIX + "*.xml"))


def kotlin_catalog():
    """(id, text, drawable suffix) tuples parsed from NepaliStickerPacks.curatedStickers."""
    src = PACKS_KT.read_text(encoding="utf-8")
    block = src[src.index("val curatedStickers"):src.index("fun stickersForCategory")]
    items = re.findall(
        r'id = "([a-z0-9_]+)",.*?text = "([^"]+)",.*?drawableRes = R\.drawable\.akshar_sticker_([a-z0-9_]+),',
        block, flags=re.S)
    return items


class VectorDrawableTest(unittest.TestCase):

    def test_every_curated_sticker_has_a_matching_compact_drawable(self):
        catalog = kotlin_catalog()
        self.assertTrue(20 <= len(catalog) <= 24, f"expected 20-24 curated stickers, got {len(catalog)}")
        files = {p.stem for p in sticker_files()}
        for sticker_id, _text, drawable_suffix in catalog:
            self.assertEqual(sticker_id, drawable_suffix, f"{sticker_id} must use its own drawable")
            self.assertIn(gen.drawable_name(sticker_id), files, f"missing drawable for {sticker_id}")
        self.assertEqual(files, {gen.drawable_name(i) for i, _t, _d in catalog}, "orphan or missing drawables")

    def test_kotlin_catalog_matches_generator(self):
        catalog = [(i, t) for i, t, _d in kotlin_catalog()]
        self.assertEqual(catalog, [(s.id, s.text) for s in gen.STICKERS])

    def test_total_and_per_file_size_budget(self):
        sizes = {p.name: p.stat().st_size for p in sticker_files()}
        self.assertLess(sum(sizes.values()), MAX_TOTAL_BYTES, f"total {sum(sizes.values())} bytes")
        for name, size in sizes.items():
            self.assertLess(size, MAX_FILE_BYTES, f"{name} is {size} bytes")

    def test_valid_android_vector_drawable_xml(self):
        for path in sticker_files():
            with self.subTest(path.name):
                text = path.read_text(encoding="utf-8")
                self.assertNotIn("\u2014", text)
                root = ET.fromstring(text)
                self.assertEqual(root.tag, "vector")
                self.assertTrue(set(root.attrib) <= ALLOWED_VECTOR_ATTRS, root.attrib)
                self.assertEqual(root.get(A + "viewportWidth"), str(eng.VIEWPORT))
                self.assertEqual(root.get(A + "viewportHeight"), str(eng.VIEWPORT))
                self.assertRegex(root.get(A + "width"), r"^\d+dp$")
                self.assertRegex(root.get(A + "height"), r"^\d+dp$")
                children = list(root)
                self.assertGreater(len(children), 5)
                for el in children:
                    self.assertEqual(el.tag, "path", "only <path> elements (no SVG-only tags)")
                    self.assertTrue(set(el.attrib) <= ALLOWED_PATH_ATTRS, el.attrib)
                    self.assertTrue(el.get(A + "fillColor") or el.get(A + "strokeColor"))
                    for key in ("fillColor", "strokeColor"):
                        if el.get(A + key) is not None:
                            self.assertRegex(el.get(A + key), COLOR_RE)
                    if el.get(A + "strokeColor") is not None:
                        self.assertGreater(float(el.get(A + "strokeWidth")), 0.0)
                    for key, allowed in (("strokeLineCap", {"round", "butt", "square"}),
                                         ("strokeLineJoin", {"round", "miter", "bevel"})):
                        if el.get(A + key) is not None:
                            self.assertIn(el.get(A + key), allowed)
                    data = el.get(A + "pathData")
                    self.assertTrue(data and data[0] in "Mm", data[:20])
                    subpaths = eng.parse_path(data)  # raises on malformed data
                    self.assertTrue(subpaths)
                    for pts, _closed in subpaths:
                        for x, y in pts:
                            self.assertTrue(-0.5 <= x <= eng.VIEWPORT + 0.5 and -0.5 <= y <= eng.VIEWPORT + 0.5,
                                            f"{path.name}: point ({x:.1f}, {y:.1f}) outside the viewport")
                        span = max(abs(pts[k][0] - pts[0][0]) + abs(pts[k][1] - pts[0][1]) for k in range(len(pts)))
                        self.assertGreater(span, 0.0, f"{path.name}: zero-length subpath would not render")

    def test_generator_is_deterministic_and_committed_output_is_current(self):
        with tempfile.TemporaryDirectory() as tmp:
            written = gen.generate(Path(tmp))
            self.assertEqual(len(written), len(gen.STICKERS))
            for out in written:
                committed = DRAWABLE_DIR / out.name
                self.assertTrue(committed.exists(), out.name)
                self.assertEqual(out.read_bytes(), committed.read_bytes(),
                                 f"{out.name} is stale: rerun tools/stickers/generate_sticker_vectors.py")


class EngineTest(unittest.TestCase):

    def test_fmt_and_short_color(self):
        self.assertEqual(eng.fmt(0.5), ".5")
        self.assertEqual(eng.fmt(-0.5), "-.5")
        self.assertEqual(eng.fmt(12.0), "12")
        self.assertEqual(eng.fmt(-0.01), "0")
        self.assertEqual(eng.fmt(12.6, 0), "13")
        self.assertEqual(eng.short_color("#3A2216"), "#321")
        self.assertEqual(eng.short_color("#66FF6B6B"), "#6F66")
        self.assertEqual(eng.parse_color("#321"), (0x33, 0x22, 0x11, 255))

    def test_minify_preserves_geometry(self):
        art = eng.Art()
        d = (art.smooth([(10, 10), (40, 6), (60, 30), (30, 50)]) + art.E(80, 80, 12, 6, rot=20)
             + art.path([("M", 5, 100), ("L", 40, 100), ("L", 40, 120), ("Q", 20, 126, 5, 100), ("Z",)]))
        mini = eng.minify_path(d)
        self.assertLess(len(mini), len(d))
        a, b = eng.parse_path(d), eng.parse_path(mini)
        self.assertEqual(len(a), len(b))
        for (pa, ca), (pb, cb) in zip(a, b):
            self.assertEqual(ca, cb)
            for (x0, y0), (x1, y1) in ((pa[0], pb[0]), (pa[-1], pb[-1])):
                self.assertAlmostEqual(x0, x1, delta=0.15)
                self.assertAlmostEqual(y0, y1, delta=0.15)

    def test_parse_rejects_garbage(self):
        with self.assertRaises(ValueError):
            eng.parse_path("M0 0 L 1 1 <script>")

    def test_preview_render_is_transparent_die_cut(self):
        art = gen.build(gen.STICKERS[0])
        size = 48
        rgba = gen.render_sticker_rgba(art, size, ss=2)
        self.assertEqual(len(rgba), size * size * 4)
        self.assertEqual(rgba[3], 0, "corner must stay transparent")
        center = ((size // 2) * size + size // 2) * 4
        self.assertEqual(rgba[center + 3], 255)
        png = eng.encode_png(size, size, bytes(rgba))
        self.assertTrue(png.startswith(b"\x89PNG\r\n\x1a\n"))


if __name__ == "__main__":
    unittest.main(verbosity=2)
