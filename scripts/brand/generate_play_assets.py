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
"""Generate Google Play store listing graphics for Akshar (en-US and ne-NP).

Every asset is an HTML page rendered by headless Chromium at its exact pixel
size. Pages have an opaque background, so Chromium writes 24-bit RGB PNGs
(Play rejects alpha in the feature graphic). The app icon is then widened to
32-bit RGBA, the format Play asks for.

Device screenshots come from real captures in docs/assets/screenshots/
(923x2000). Replace a capture there and re-run to refresh every asset.

Usage:
    python3 scripts/brand/generate_play_assets.py
    python3 scripts/brand/generate_play_assets.py --locale ne-NP
    python3 scripts/brand/generate_play_assets.py --include-outdated
    CHROME=/path/to/chrome python3 scripts/brand/generate_play_assets.py
"""

import argparse
import glob
import html
import os
import shutil
import subprocess
import sys
import struct
import tempfile
import zlib

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "store", "google-play")
FONTS = os.path.join(OUT, "_src", "fonts")
SHOTS = os.path.join(ROOT, "docs", "assets", "screenshots")
SHOT_W, SHOT_H = 923, 2000
KEYBOARD_TOP = 1097  # y where the Smartbar starts in every capture

NAVY = "#1B2A4A"
NAVY_DEEP = "#0B1426"
CRIMSON = "#C8102E"
ROSE = "#FF6B7F"
CREAM = "#FAF6F0"
SAND = "#E2DBD0"

# --------------------------------------------------------------------------
# Copy. Nepali strings follow the app's values-ne wording where one exists.
# --------------------------------------------------------------------------

BRAND = {
    "en-US": {"name": "Akshar", "kind": "Nepali Keyboard",
              "tagline": "Your language. Your keyboard. Your privacy."},
    "ne-NP": {"name": "अक्षर", "kind": "नेपाली किबोर्ड",
              "tagline": "तपाईंको भाषा। तपाईंको किबोर्ड। तपाईंको गोपनीयता।"},
}

# id, screenshot, headline (with *accent*), subline, outdated flag.
# "outdated" marks captures that show a panel redesigned after the capture
# was taken; they are skipped unless --include-outdated is passed.
SLIDES = [
    {
        "id": "layouts", "shot": "akshar-bakaman.jpg",
        "en-US": ("Nepali typing,\n*made natural*",
                  "Bakaman, Romanized, Alphabet and English layouts in one keyboard."),
        "ne-NP": ("नेपाली टाइपिङ,\n*अब सहज*",
                  "बकमान, रोमनाइज्ड, वर्णमाला र अङ्ग्रेजी लेआउट, एउटै किबोर्डमा।"),
    },
    {
        "id": "romanized", "shot": "akshar-romanized.jpg",
        "en-US": ("Type hamro,\nget *हाम्रो*",
                  "Offline phonetic typing with Nepali word suggestions."),
        "ne-NP": ("hamro लेख्नुहोस्,\n*हाम्रो* पाउनुहोस्",
                  "इन्टरनेटबिनै फोनेटिक टाइपिङ र नेपाली शब्द सुझाव।"),
    },
    {
        "id": "alphabet", "shot": "akshar-alphabet.jpg",
        "en-US": ("Every akshar at\n*your fingertips*",
                  "A direct Devanagari layout, from क to ज्ञ."),
        "ne-NP": ("हरेक अक्षर\n*औँलाको टुप्पोमा*",
                  "क देखि ज्ञ सम्म, सिधै देवनागरी लेआउट।"),
    },
    {
        "id": "date", "shot": "akshar-bs-date.jpg", "outdated": True,
        "en-US": ("Bikram Sambat date\n*in one tap*",
                  "Insert today's BS or AD date in Nepali or English."),
        "ne-NP": ("एक ट्यापमा\n*विक्रम संवत् मिति*",
                  "आजको वि.सं. वा ई.सं. मिति नेपाली वा अङ्ग्रेजीमा।"),
    },
    {
        "id": "snippets", "shot": "akshar-snippets.jpg", "outdated": True,
        "en-US": ("Ready-made\n*Nepali phrases*",
                  "Greetings, formal letters and festival wishes, sorted by category."),
        "ne-NP": ("तयारी\n*नेपाली वाक्यांश*",
                  "अभिवादन, निवेदन/पत्र र चाडपर्वका शुभकामना, वर्ग अनुसार।"),
    },
    {
        "id": "emoji", "shot": "akshar-emoji.jpg",
        "en-US": ("Find emoji\n*in Nepali*",
                  "Search the full emoji set offline, in Nepali or English."),
        "ne-NP": ("नेपालीमै\n*इमोजी खोज्नुहोस्*",
                  "नेपाली वा अङ्ग्रेजीमा, इन्टरनेटबिनै पूरा इमोजी खोज।"),
    },
    {
        "id": "fit", "shot": "akshar-quick-actions.jpg",
        "en-US": ("A keyboard\n*that fits you*",
                  "Resize it, float it or go one-handed, in a tap."),
        "ne-NP": ("तपाईंलाई\n*मिल्ने किबोर्ड*",
                  "एक ट्यापमा आकार मिलाउनुहोस्, फ्लोटिङ वा एक हाते मोड।"),
    },
]

PRIVACY = {
    "shot": "akshar-alphabet.jpg",
    "en-US": {
        "head": "Your words stay\n*on your phone*",
        "sub": "Typing, suggestions and utilities work without internet.",
        "items": [("offline", "Offline core", "No account, no sign-in"),
                  ("ads", "No ads", "Nothing between you and your words"),
                  ("eye", "No keystroke tracking", "Learning stays on the device"),
                  ("code", "Open source", "Apache-2.0, built in public")],
    },
    "ne-NP": {
        "head": "तपाईंका शब्द\n*तपाईंकै फोनमा*",
        "sub": "टाइपिङ, सुझाव र उपयोगी औजार इन्टरनेटबिनै चल्छन्।",
        "items": [("offline", "अफलाइन मूल सुविधा", "खाता वा लगइन चाहिँदैन"),
                  ("ads", "विज्ञापन छैन", "तपाईं र तपाईंका शब्दबीच केही छैन"),
                  ("eye", "किस्ट्रोक ट्र्याकिङ छैन", "सिकाइ फोनमै रहन्छ"),
                  ("code", "खुला स्रोत", "Apache-2.0, सार्वजनिक रूपमा निर्मित")],
    },
}

LARGE = {
    "layouts": {
        "shots": ["akshar-romanized.jpg", "akshar-bakaman.jpg", "akshar-alphabet.jpg"],
        "en-US": ("Every way to\ntype *Nepali*",
                  "Bakaman, Romanized and Alphabet layouts, plus English. Switch with one tap on the flag."),
        "ne-NP": ("नेपाली टाइप गर्ने\n*हरेक तरिका*",
                  "बकमान, रोमनाइज्ड, वर्णमाला र अङ्ग्रेजी। झन्डामा एक ट्याप गरेर लेआउट बदल्नुहोस्।"),
    },
    "tools": {
        "shots": ["akshar-emoji.jpg", "akshar-quick-actions.jpg"],
        "en-US": ("Emoji, tools and\n*a keyboard that fits*",
                  "Search emoji in Nepali, then resize, float or go one-handed."),
        "ne-NP": ("इमोजी, औजार र\n*मिल्ने किबोर्ड*",
                  "नेपालीमा इमोजी खोज्नुहोस्, अनि आकार, फ्लोटिङ वा एक हाते मोड।"),
    },
    "privacy": {
        "shots": ["akshar-bakaman.jpg"],
        "privacy": True,
    },
}

# --------------------------------------------------------------------------
# HTML building blocks
# --------------------------------------------------------------------------


def font_css():
    faces = []
    for family, weights in (("Poppins", {400: "Regular", 500: "Medium", 600: "SemiBold", 700: "Bold"}),
                            ("Mukta", {400: "Regular", 500: "Medium", 600: "SemiBold", 700: "Bold", 800: "ExtraBold"})):
        for w, name in weights.items():
            path = os.path.join(FONTS, f"{family}-{name}.ttf")
            faces.append(f"@font-face{{font-family:'{family}';font-weight:{w};"
                         f"src:url('file://{path}') format('truetype');}}")
    return "\n".join(faces)


def shot_url(name):
    return "file://" + os.path.join(SHOTS, name)


def rich(text):
    """Escape text, turn *x* into an accent span and \\n into <br>."""
    out, accent = [], False
    for i, part in enumerate(text.split("*")):
        part = html.escape(part).replace("\n", "<br>")
        out.append(f'<span class="accent">{part}</span>' if i % 2 else part)
    return "".join(out)


def logo_svg(size, square=False):
    bg = (f'<rect x="0" y="0" width="108" height="108" fill="url(#lg)"/>' if square
          else '<rect x="4" y="4" width="100" height="100" rx="24" fill="url(#lg)"/>')
    return f"""<svg width="{size}" height="{size}" viewBox="0 0 108 108" xmlns="http://www.w3.org/2000/svg">
<defs><linearGradient id="lg" x1="0" y1="0" x2="1" y2="1">
<stop offset="0" stop-color="#243A63"/><stop offset="1" stop-color="{NAVY}"/></linearGradient></defs>
{bg}
<rect x="24" y="27" width="60" height="58" rx="14" fill="#0F1A30" opacity="0.45"/>
<rect x="24" y="24" width="60" height="58" rx="14" fill="{SAND}"/>
<rect x="24" y="22" width="60" height="54" rx="13" fill="{CREAM}"/>
<rect x="35" y="34" width="38" height="4.8" rx="2.4" fill="{CRIMSON}"/>
<path d="M 40,45.5 C 43,42.5 51,42.5 51,47.8 C 51,51.2 47.2,52.8 44.2,53.2 C 50,53.5 53.5,57.2 52.5,62 C 51.4,66.8 43.2,67.6 39,63.5" fill="none" stroke="{NAVY}" stroke-width="4.4" stroke-linecap="round" stroke-linejoin="round"/>
<path d="M 51.5,54.5 L 64.5,54.5" fill="none" stroke="{NAVY}" stroke-width="4.2" stroke-linecap="round"/>
<path d="M 64.5,38.8 L 64.5,66.2" fill="none" stroke="{NAVY}" stroke-width="4.4" stroke-linecap="round"/>
<rect x="46" y="70" width="16" height="2.4" rx="1.2" fill="{CRIMSON}" opacity="0.55"/>
</svg>"""


ICONS = {
    "offline": '<path d="M4 9.5a12 12 0 0 1 16 0M7 12.8a7.5 7.5 0 0 1 10 0M10 16a3 3 0 0 1 4 0"/><circle cx="12" cy="19" r="0.6"/><path d="M3 3l18 18"/>',
    "ads": '<rect x="3" y="6" width="18" height="12" rx="2.5"/><path d="M7 15l2-6 2 6M7.7 13h2.6M14 9v6h1.5a3 3 0 0 0 0-6z"/><path d="M3 3l18 18"/>',
    "eye": '<path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z"/><circle cx="12" cy="12" r="3"/><path d="M3 3l18 18"/>',
    "code": '<path d="M8.5 7L3.5 12l5 5M15.5 7l5 5-5 5M13.5 5l-3 14"/>',
}


def icon_svg(name, size):
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" '
            f'stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">{ICONS[name]}</svg>')


def page(w, h, locale, body, extra_css=""):
    ne = locale == "ne-NP"
    head_font = "'Mukta','Poppins'" if ne else "'Poppins','Mukta'"
    return f"""<!doctype html><html lang="{'ne' if ne else 'en'}"><head><meta charset="utf-8">
<style>
{font_css()}
*{{box-sizing:border-box;margin:0;padding:0}}
html,body{{width:{w}px;height:{h}px;overflow:hidden}}
body{{position:relative;font-family:{head_font};color:{CREAM};
  background:
    radial-gradient(ellipse 70% 45% at 92% 4%, rgba(200,16,46,.42), transparent 70%),
    radial-gradient(ellipse 60% 40% at 0% 100%, rgba(90,130,210,.22), transparent 70%),
    linear-gradient(165deg, #1E3157 0%, {NAVY} 38%, {NAVY_DEEP} 100%);
  -webkit-font-smoothing:antialiased;text-rendering:geometricPrecision}}
.grain{{position:absolute;inset:0;opacity:.05;background-image:radial-gradient(rgba(255,255,255,.9) 1px,transparent 1px);background-size:6px 6px}}
.accent{{color:{ROSE}}}
.bar{{display:block;background:{CRIMSON};border-radius:99px}}
.head{{font-weight:{700 if ne else 600};letter-spacing:{'0' if ne else '-0.02em'};line-height:{1.18 if ne else 1.08}}}
.sub{{font-family:{head_font};font-weight:{500 if ne else 400};color:rgba(250,246,240,.76);line-height:1.35}}
.lockup{{display:flex;align-items:center;gap:.4em;font-weight:600}}
.lockup b{{font-weight:{700 if ne else 600}}}
.lockup i{{font-style:normal;font-weight:400;opacity:.65}}
.phone{{position:absolute;background:#070C18;border-radius:var(--r);padding:var(--b);
  box-shadow:0 0 0 2px rgba(255,255,255,.10) inset,0 40px 90px rgba(0,0,0,.55),0 0 0 1.5px rgba(255,255,255,.14)}}
.phone .screen{{width:100%;height:100%;border-radius:calc(var(--r) - var(--b));background-size:cover;background-position:top center}}
{extra_css}
</style></head><body><div class="grain"></div>{body}</body></html>"""


def phone(x, y, w, shot, extra_style=""):
    bezel = round(w * 0.026)
    inner_w = w - 2 * bezel
    h = round(inner_w * SHOT_H / SHOT_W) + 2 * bezel
    r = round(w * 0.11)
    return (f'<div class="phone" style="left:{x}px;top:{y}px;width:{w}px;height:{h}px;'
            f'--b:{bezel}px;--r:{r}px;{extra_style}">'
            f'<div class="screen" style="background-image:url(\'{shot_url(shot)}\')"></div></div>'), h


def phone_height(w):
    bezel = round(w * 0.026)
    return round((w - 2 * bezel) * SHOT_H / SHOT_W) + 2 * bezel


def lockup(locale, size):
    b = BRAND[locale]
    return (f'<div class="lockup" style="font-size:{size}px">{logo_svg(round(size * 1.55))}'
            f'<b>{html.escape(b["name"])}</b><i>·&nbsp;{html.escape(b["kind"])}</i></div>')


# --------------------------------------------------------------------------
# Asset templates
# --------------------------------------------------------------------------


def portrait_slide(w, h, locale, head, sub, shot):
    """Headline on top, one large phone fading in behind it (phone, foldable outer)."""
    u = w / 1080
    pad = round(84 * u)
    pw = round(860 * u)
    ph = phone_height(pw)
    bottom_gap = round(56 * u)
    py = h - bottom_gap - ph
    fade_from = round(540 * u) - py
    fade_to = round(760 * u) - py
    ph_html, _ = phone((w - pw) // 2, py, pw, shot,
                       f"-webkit-mask-image:linear-gradient(to bottom,transparent {fade_from}px,#000 {fade_to}px)")
    ne = locale == "ne-NP"
    body = f"""
{ph_html}
<div style="position:absolute;left:{pad}px;right:{pad}px;top:{round(70*u)}px">
  {lockup(locale, round(30*u))}
  <span class="bar" style="width:{round(120*u)}px;height:{round(10*u)}px;margin:{round(46*u)}px 0 {round(26*u)}px"></span>
  <div class="head" style="font-size:{round((92 if ne else 86)*u)}px">{rich(head)}</div>
  <div class="sub" style="font-size:{round((40 if ne else 36)*u)}px;margin-top:{round(22*u)}px;max-width:{round(880*u)}px">{html.escape(sub)}</div>
</div>"""
    return page(w, h, locale, body)


def privacy_slide(w, h, locale):
    u = w / 1080
    p = PRIVACY[locale]
    ne = locale == "ne-NP"
    pad = round(84 * u)
    cards = "".join(
        f"""<div class="card"><div class="ic">{icon_svg(k, round(46*u))}</div>
<div class="ct">{html.escape(t)}</div><div class="cd">{html.escape(d)}</div></div>"""
        for k, t, d in p["items"])
    pw = round(760 * u)
    ph = phone_height(pw)
    py = h - round(40 * u) - ph
    fade_from = round(1180 * u) - py
    fade_to = round(1330 * u) - py
    ph_html, _ = phone((w - pw) // 2, py, pw, PRIVACY["shot"],
                       f"-webkit-mask-image:linear-gradient(to bottom,transparent {fade_from}px,#000 {fade_to}px)")
    css = f""".grid{{display:grid;grid-template-columns:1fr 1fr;gap:{round(22*u)}px;margin-top:{round(48*u)}px}}
.card{{background:rgba(250,246,240,.07);border:1.5px solid rgba(250,246,240,.14);border-radius:{round(34*u)}px;padding:{round(30*u)}px {round(30*u)}px {round(28*u)}px}}
.ic{{width:{round(80*u)}px;height:{round(80*u)}px;border-radius:{round(24*u)}px;background:{CRIMSON};display:grid;place-items:center;color:#fff;margin-bottom:{round(20*u)}px;box-shadow:0 10px 24px rgba(200,16,46,.35)}}
.ct{{font-weight:{700 if ne else 600};font-size:{round((38 if ne else 33)*u)}px;line-height:1.15}}
.cd{{font-size:{round((28 if ne else 25)*u)}px;color:rgba(250,246,240,.68);margin-top:{round(8*u)}px;line-height:1.3;font-weight:{500 if ne else 400}}}"""
    body = f"""
{ph_html}
<div style="position:absolute;left:{pad}px;right:{pad}px;top:{round(70*u)}px">
  {lockup(locale, round(30*u))}
  <span class="bar" style="width:{round(120*u)}px;height:{round(10*u)}px;margin:{round(46*u)}px 0 {round(26*u)}px"></span>
  <div class="head" style="font-size:{round((92 if ne else 86)*u)}px">{rich(p['head'])}</div>
  <div class="sub" style="font-size:{round((40 if ne else 36)*u)}px;margin-top:{round(22*u)}px">{html.escape(p['sub'])}</div>
  <div class="grid">{cards}</div>
</div>"""
    return page(w, h, locale, body, css)


def phone_row(shots, area_x, area_y, area_w, area_h, max_w=None):
    """Lay phones out in a row, centred in the area, middle one raised."""
    n = len(shots)
    overlap = (0.20 if n > 2 else 0.08) if n > 1 else 0
    # widest phone that fits both the height and the width of the area
    w_by_h = (area_h - 40) * SHOT_W / SHOT_H
    w_by_w = area_w / (n - overlap * (n - 1))
    pw = int(min(w_by_h, w_by_w, max_w or 1e9))
    ph = phone_height(pw)
    step = pw * (1 - overlap)
    total = pw + step * (n - 1)
    x0 = area_x + (area_w - total) / 2
    out = []
    order = sorted(range(n), key=lambda i: -abs(i - (n - 1) / 2))  # outer first, centre on top
    for i in order:
        lift = 0 if n == 1 or i == (n - 1) / 2 else 40
        y = area_y + (area_h - ph) / 2 + lift
        z = 10 - abs(i - (n - 1) / 2)
        htm, _ = phone(round(x0 + i * step), round(y), pw, shots[i], f"z-index:{int(z)}")
        out.append(htm)
    return "".join(out)


def large_slide(w, h, locale, key, text_side):
    """Tablet and foldable inner-screen compositions."""
    spec = LARGE[key]
    ne = locale == "ne-NP"
    if spec.get("privacy"):
        p = PRIVACY[locale]
        head, sub = p["head"], p["sub"]
        chips = "".join(f'<div class="chip">{icon_svg(k, 30)}<span>{html.escape(t)}</span></div>'
                        for k, t, _ in p["items"])
    else:
        head, sub = spec[locale]
        chips = ""
    css = f""".chips{{display:flex;flex-wrap:wrap;gap:16px;margin-top:44px}}
.chip{{display:flex;align-items:center;gap:12px;padding:14px 24px 14px 18px;border-radius:99px;background:rgba(250,246,240,.08);border:1.5px solid rgba(250,246,240,.16);font-size:{30 if ne else 27}px;font-weight:{600 if ne else 500}}}
.chip svg{{color:{ROSE}}}"""
    if text_side == "left":
        text_w = round(w * 0.34)
        pad = round(w * 0.055)
        text = f"""<div style="position:absolute;left:{pad}px;width:{text_w}px;top:50%;transform:translateY(-50%)">
{lockup(locale, 34)}
<span class="bar" style="width:130px;height:11px;margin:54px 0 30px"></span>
<div class="head" style="font-size:{round(h*(0.078 if ne else 0.072))}px">{rich(head)}</div>
<div class="sub" style="font-size:{round(h*0.029)}px;margin-top:28px">{html.escape(sub)}</div>
<div class="chips">{chips}</div></div>"""
        px = pad + text_w + round(w * 0.02)
        phones = phone_row(spec["shots"], px, round(h * 0.04), w - px - round(w * 0.03), round(h * 0.94))
    else:  # top
        pad = round(w * 0.07)
        text_h = round(h * 0.19)
        text = f"""<div style="position:absolute;left:{pad}px;right:{pad}px;top:{round(h*0.05)}px;text-align:center">
<div style="display:flex;justify-content:center">{lockup(locale, 34)}</div>
<div class="head" style="font-size:{round(w*(0.052 if ne else 0.048))}px;margin-top:34px">{rich(head.replace(chr(10), ' '))}</div>
<div class="sub" style="font-size:{round(w*0.020)}px;margin:22px auto 0;max-width:{round(w*0.75)}px">{html.escape(sub)}</div>
<div class="chips" style="justify-content:center;margin-top:28px">{chips}</div></div>"""
        top = round(h * 0.05) + text_h + (60 if chips else 0)
        phones = phone_row(spec["shots"], pad, top, w - 2 * pad, h - top - round(h * 0.015))
    body = f"""{phones}{text}"""
    return page(w, h, locale, body, css)


def feature_graphic(locale):
    b = BRAND[locale]
    ne = locale == "ne-NP"
    kb_w = 400
    s = kb_w / SHOT_W
    kb_h = round((SHOT_H - KEYBOARD_TOP) * s)

    def kb(shot, extra):
        return (f'<div class="kb" style="width:{kb_w}px;height:{kb_h}px;background-image:url(\'{shot_url(shot)}\');'
                f'background-size:{kb_w}px auto;background-position:0 -{round(KEYBOARD_TOP*s)}px;{extra}"></div>')

    css = f""".kb{{position:absolute;border-radius:26px;box-shadow:0 30px 60px rgba(0,0,0,.5),0 0 0 1.5px rgba(255,255,255,.18)}}"""
    body = f"""
{kb('akshar-romanized.jpg', 'left:598px;top:38px;transform:rotate(6deg);opacity:.5;filter:saturate(.8)')}
{kb('akshar-bakaman.jpg', 'left:556px;top:72px;transform:rotate(-4deg)')}
<div style="position:absolute;left:72px;top:0;bottom:0;width:470px;display:flex;flex-direction:column;justify-content:center">
  {logo_svg(112)}
  <div class="head" style="font-size:{86 if ne else 74}px;margin-top:22px;line-height:1">{html.escape(b['name'])}</div>
  <div style="font-size:{36 if ne else 31}px;font-weight:{600 if ne else 500};color:{ROSE};margin-top:{10 if ne else 12}px">{html.escape(b['kind'])}</div>
  <div class="sub" style="font-size:{25 if ne else 21}px;margin-top:18px">{html.escape(b['tagline'])}</div>
</div>"""
    return page(1024, 500, locale, body, css)


def app_icon():
    body = f'<div style="position:absolute;inset:0">{logo_svg(512, square=True)}</div>'
    return page(512, 512, "en-US", body, ".grain{display:none}")


# --------------------------------------------------------------------------
# Rendering
# --------------------------------------------------------------------------


def find_chrome():
    env = os.environ.get("CHROME")
    if env:
        return env
    for pat in ("~/.cache/ms-playwright/chromium_headless_shell-*/chrome-linux/headless_shell",
                "~/.cache/ms-playwright/chromium-*/chrome-linux/chrome"):
        hits = sorted(glob.glob(os.path.expanduser(pat)))
        if hits:
            return hits[-1]
    for name in ("chromium", "chromium-browser", "google-chrome"):
        if shutil.which(name):
            return shutil.which(name)
    sys.exit("Chromium not found: set CHROME=/path/to/chrome")


def png_rgb_to_rgba(path):
    """Rewrite an 8-bit RGB PNG as opaque 8-bit RGBA (used for the app icon)."""
    data = open(path, "rb").read()
    pos, idat, w = 8, b"", 0
    while pos < len(data):
        ln, typ = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + ln]
        if typ == b"IHDR":
            w, h, depth, ctype = struct.unpack(">IIBB", body[:10])
            if (depth, ctype) == (8, 6):
                return
            if (depth, ctype) != (8, 2):
                raise RuntimeError(f"unexpected PNG format in {path}")
        elif typ == b"IDAT":
            idat += body
        pos += 12 + ln
    raw, bpp, stride = zlib.decompress(idat), 3, w * 3
    prev, rows, i = bytearray(stride), [], 0
    while i < len(raw):
        f, line = raw[i], bytearray(raw[i + 1:i + 1 + stride])
        i += 1 + stride
        for x in range(stride):
            a = line[x - bpp] if x >= bpp else 0
            b = prev[x]
            c = prev[x - bpp] if x >= bpp else 0
            if f == 1:
                line[x] = (line[x] + a) & 255
            elif f == 2:
                line[x] = (line[x] + b) & 255
            elif f == 3:
                line[x] = (line[x] + ((a + b) >> 1)) & 255
            elif f == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append(line)
        prev = line
    out = bytearray()
    for line in rows:
        out.append(0)
        for x in range(0, stride, 3):
            out += line[x:x + 3] + b"\xff"

    def chunk(t, b):
        return struct.pack(">I", len(b)) + t + b + struct.pack(">I", zlib.crc32(t + b) & 0xFFFFFFFF)

    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, len(rows), 8, 6, 0, 0, 0))
           + chunk(b"IDAT", zlib.compress(bytes(out), 9)) + chunk(b"IEND", b""))
    with open(path, "wb") as f:
        f.write(png)


def png_size(path):
    with open(path, "rb") as f:
        head = f.read(24)
    return struct.unpack(">II", head[16:24])


class Renderer:
    def __init__(self):
        self.chrome = find_chrome()
        self.tmp = tempfile.mkdtemp(prefix="akshar-play-")
        self.count = 0

    def render(self, html_doc, w, h, out, rgba=False):
        self.count += 1
        src = os.path.join(self.tmp, f"a{self.count}.html")
        with open(src, "w", encoding="utf-8") as f:
            f.write(html_doc)
        os.makedirs(os.path.dirname(out), exist_ok=True)
        subprocess.run([self.chrome, "--headless", "--disable-gpu", "--no-sandbox", "--hide-scrollbars",
                        "--allow-file-access-from-files", "--force-device-scale-factor=1",
                        "--virtual-time-budget=1500", f"--window-size={w},{h}",
                        f"--screenshot={out}", "file://" + src],
                       check=True, capture_output=True)
        if rgba:
            png_rgb_to_rgba(out)
        got = png_size(out)
        if got != (w, h):
            raise RuntimeError(f"{out}: rendered {got}, expected {(w, h)}")
        kb = os.path.getsize(out) / 1024
        if kb > 8 * 1024:
            raise RuntimeError(f"{out}: {kb:.0f} KB is over Play's 8 MB limit")
        print(f"  {os.path.relpath(out, ROOT)}  {w}x{h}  {kb:.0f} KB")


def build_locale(r, locale, include_outdated):
    base = os.path.join(OUT, locale, "images")
    for sub in ("phoneScreenshots", "sevenInchScreenshots", "tenInchScreenshots", "foldableScreenshots"):
        d = os.path.join(base, sub)
        if os.path.isdir(d):
            shutil.rmtree(d)
    print(f"[{locale}]")
    r.render(app_icon(), 512, 512, os.path.join(base, "icon.png"), rgba=True)
    r.render(feature_graphic(locale), 1024, 500, os.path.join(base, "featureGraphic.png"))

    slides = [s for s in SLIDES if include_outdated or not s.get("outdated")]
    n = 0
    for s in slides:
        head, sub = s[locale]
        n += 1
        r.render(portrait_slide(1080, 1920, locale, head, sub, s["shot"]), 1080, 1920,
                 os.path.join(base, "phoneScreenshots", f"{n}_{locale}.png"))
    n += 1
    r.render(privacy_slide(1080, 1920, locale), 1080, 1920,
             os.path.join(base, "phoneScreenshots", f"{n}_{locale}.png"))

    # Tablets: 16:10 at 2560x1600 fits both the 7-inch and 10-inch sections.
    for i, key in enumerate(("layouts", "tools", "privacy"), 1):
        doc = large_slide(2560, 1600, locale, key, "left")
        for sub in ("sevenInchScreenshots", "tenInchScreenshots"):
            r.render(doc, 2560, 1600, os.path.join(base, sub, f"{i}_{locale}.png"))

    # Foldables: 1:1 and 4:3 unfolded inner screen, 10:16 outer screen.
    fold = os.path.join(base, "foldableScreenshots")
    r.render(large_slide(2160, 2160, locale, "layouts", "top"), 2160, 2160,
             os.path.join(fold, f"1_inner-1x1_{locale}.png"))
    r.render(large_slide(2560, 1920, locale, "tools", "top"), 2560, 1920,
             os.path.join(fold, f"2_inner-4x3_{locale}.png"))
    r.render(large_slide(2160, 2160, locale, "privacy", "top"), 2160, 2160,
             os.path.join(fold, f"3_inner-1x1_{locale}.png"))
    head, sub = SLIDES[1][locale]
    r.render(portrait_slide(1200, 1920, locale, head, sub, SLIDES[1]["shot"]), 1200, 1920,
             os.path.join(fold, f"4_outer-10x16_{locale}.png"))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--locale", choices=list(BRAND), action="append")
    ap.add_argument("--include-outdated", action="store_true",
                    help="also render slides whose capture predates a UI redesign (date, snippets)")
    args = ap.parse_args()
    r = Renderer()
    try:
        for locale in args.locale or list(BRAND):
            build_locale(r, locale, args.include_outdated)
    finally:
        shutil.rmtree(r.tmp, ignore_errors=True)


if __name__ == "__main__":
    main()
