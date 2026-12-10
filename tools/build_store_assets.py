#!/usr/bin/env python3
# Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.
"""Rebuild Play artwork from the app's vector mark and the public policy from Android strings.

Requires librsvg, Cairo and ImageMagick. Artwork extends the app's existing vector design.
"""

from html import escape
import ctypes
import ctypes.util
from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
STORE = ROOT / "play-store"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def render_svg(source, output, width, height, png_format):
    # librsvg handles SVG text and transforms consistently; ImageMagick's internal
    # SVG renderer does not support all of them. ImageMagick only normalizes PNG type.
    rsvg = ctypes.CDLL(ctypes.util.find_library("rsvg-2"))
    cairo = ctypes.CDLL(ctypes.util.find_library("cairo"))
    gobject = ctypes.CDLL(ctypes.util.find_library("gobject-2.0"))
    pointer = ctypes.c_void_p
    rsvg.rsvg_handle_new_from_file.argtypes = [ctypes.c_char_p, pointer]
    rsvg.rsvg_handle_new_from_file.restype = pointer
    cairo.cairo_image_surface_create.argtypes = [ctypes.c_int, ctypes.c_int, ctypes.c_int]
    cairo.cairo_image_surface_create.restype = pointer
    cairo.cairo_create.argtypes = [pointer]
    cairo.cairo_create.restype = pointer
    class Rectangle(ctypes.Structure):
        _fields_ = [(name, ctypes.c_double) for name in ("x", "y", "width", "height")]
    rsvg.rsvg_handle_render_document.argtypes = [pointer, pointer, ctypes.POINTER(Rectangle), pointer]
    rsvg.rsvg_handle_render_document.restype = ctypes.c_int
    cairo.cairo_surface_write_to_png.argtypes = [pointer, ctypes.c_char_p]
    cairo.cairo_destroy.argtypes = [pointer]
    cairo.cairo_surface_destroy.argtypes = [pointer]
    gobject.g_object_unref.argtypes = [pointer]
    handle = rsvg.rsvg_handle_new_from_file(str(source).encode(), None)
    if not handle:
        raise RuntimeError(f"Could not load {source}")
    surface = cairo.cairo_image_surface_create(0, width, height)
    context = cairo.cairo_create(surface)
    try:
        if not rsvg.rsvg_handle_render_document(handle, context, ctypes.byref(Rectangle(0, 0, width, height)), None):
            raise RuntimeError(f"Could not render {source}")
        if cairo.cairo_surface_write_to_png(surface, str(output).encode()):
            raise RuntimeError(f"Could not write {output}")
    finally:
        cairo.cairo_destroy(context)
        cairo.cairo_surface_destroy(surface)
        gobject.g_object_unref(handle)
    subprocess.run(["magick", str(output), "-strip", f"{png_format}:{output}"], check=True)


def vector_svg(name):
    """Translate an Android vector drawable, including its groups and strokes, into SVG markup."""
    attributes = {
        "fillColor": "fill",
        "strokeColor": "stroke",
        "strokeWidth": "stroke-width",
        "strokeLineCap": "stroke-linecap",
        "strokeLineJoin": "stroke-linejoin",
        "fillType": "fill-rule",
    }

    def convert(node):
        parts = []
        for child in node:
            if child.tag == "group":
                value = lambda key, default="0": child.get(ANDROID + key, default)
                # Android applies the pivoted rotation first and the translation last.
                transform = (
                    f'translate({value("translateX")} {value("translateY")}) '
                    f'rotate({value("rotation")} {value("pivotX")} {value("pivotY")})'
                )
                parts.append(f'<g transform="{transform}">{convert(child)}</g>')
            elif child.tag == "path":
                styles = {"fill": "none"}
                for key, svg_key in attributes.items():
                    if child.get(ANDROID + key):
                        styles[svg_key] = child.get(ANDROID + key).replace("evenOdd", "evenodd")
                style = " ".join(f'{key}="{value}"' for key, value in styles.items())
                parts.append(f'<path {style} d="{child.get(ANDROID + "pathData")}"/>')
        return "".join(parts)

    return convert(ET.parse(ROOT / f"KritzelGuess/src/main/res/drawable/{name}.xml").getroot())


# Brand colours from KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/ui/theme/Palette.kt and Theme.kt.
INK, PAPER, SKY, SENF, PRIMARY, MUTED = "#1C2740", "#FBF6EA", "#2F8FDB", "#FFC93C", "#0B62AD", "#5A5243"


def lozenges(width, height, w=28, h=20):
    """White-blue Bavarian lozenges as one SVG path, matching the launcher background's proportions."""
    return "".join(
        f"M{x - w / 2:g} {y:g}l{w / 2:g} {-h / 2:g}l{w / 2:g} {h / 2:g}l{-w / 2:g} {h / 2:g}z"
        for y in range(0, height + h, h)
        for x in range(0, width + w, w)
    )


def write_artwork():
    target = STORE / "graphics"
    target.mkdir(parents=True, exist_ok=True)
    mark = vector_svg("ic_launcher_background") + vector_svg("ic_launcher_foreground")
    icon = f"""<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 108 108">
<g transform="translate(-13.5,-13.5) scale(1.25)">{mark}</g>
</svg>"""
    grid = "".join(f"M0 {y}H700" for y in range(20, 500, 30)) + "".join(f"M{x} 0V500" for x in range(20, 700, 30))
    feature = f"""<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="500" viewBox="0 0 1024 500">
<defs><clipPath id="hill"><path d="M700 0H1024V500H785Q625 410 696 280Q765 150 700 0"/></clipPath></defs>
<rect width="1024" height="500" fill="{PAPER}"/>
<path d="{grid}" stroke="#DCE7F3" stroke-width="1.2"/>
<g clip-path="url(#hill)"><rect x="600" width="424" height="500" fill="#F6FAFF"/>
<path d="{lozenges(1024, 500)}" fill="{SKY}"/></g>
<path d="M700 0Q765 150 696 280Q625 410 785 500" fill="none" stroke="{INK}" stroke-width="5"/>
<g transform="rotate(-2 214 89)">
<rect x="59" y="76" width="318" height="38" rx="10" fill="{INK}"/>
<rect x="55" y="72" width="318" height="38" rx="10" fill="{SENF}" stroke="{INK}" stroke-width="3"/>
<text x="72" y="98" font-family="DejaVu Sans" font-size="17" font-weight="bold" fill="{INK}">THE OFFLINE DRAWING GAME</text>
</g>
<path d="M58 216Q300 236 540 200" fill="none" stroke="{SENF}" stroke-width="17" stroke-linecap="round"/>
<text x="52" y="208" font-family="DejaVu Sans" font-size="76" font-weight="bold" letter-spacing="-4" fill="{INK}">KritzelGuess</text>
<text x="58" y="300" font-family="DejaVu Sans" font-size="30" fill="{PRIMARY}">Draw. Let the AI guess.</text>
<text x="58" y="344" font-family="DejaVu Sans" font-size="30" fill="{INK}">Play solo or compete nearby.</text>
<text x="58" y="440" font-family="DejaVu Sans" font-size="18" fill="{MUTED}">1–4 players · Phones &amp; tablets · Works offline</text>
<g transform="translate(713 67) rotate(7 110 175)">
<rect x="9" y="9" width="230" height="345" rx="20" fill="{INK}"/>
<rect width="230" height="345" rx="20" fill="#FFFDF7" stroke="{INK}" stroke-width="4"/>
<path d="M28 52H200M28 94H200M28 136H200M28 178H200M28 220H200M28 262H200M28 304H200" stroke="#DCE7F3"/>
<g fill="none" stroke="{INK}" stroke-width="5" stroke-linecap="round" stroke-linejoin="round">
<path d="M50 153L49 76L82 100Q113 87 143 100L177 73L177 151Q172 195 113 198Q56 194 50 153Z"/>
<path d="M79 133l1 1M145 133l1 1M104 152L117 161L129 151M117 161L117 174M117 174Q101 182 91 172M117 174Q134 183 145 171"/>
<path d="M40 143L16 139M42 157L15 163M183 143L209 137M182 157L209 163"/>
<path d="M59 276Q77 233 116 242Q159 247 165 279Q142 309 107 306Q74 304 59 276Z"/>
<path d="M41 292Q70 263 177 255Q197 252 192 263Q178 285 91 297Q38 308 41 292Z" stroke="{SKY}"/>
</g>
</g>
<g transform="translate(598 300) rotate(-12 55 48)">
<path transform="translate(4 4)" d="M55 18C55 6 41 0 28 0C11 0 0 11 0 28C0 53 29 71 55 92C81 71 110 53 110 28C110 11 99 0 82 0C69 0 55 6 55 18Z" fill="{INK}"/>
<path d="M55 18C55 6 41 0 28 0C11 0 0 11 0 28C0 53 29 71 55 92C81 71 110 53 110 28C110 11 99 0 82 0C69 0 55 6 55 18Z" fill="#A6532A"/>
<path transform="translate(8.8 7.4) scale(0.84)" d="M55 18C55 6 41 0 28 0C11 0 0 11 0 28C0 53 29 71 55 92C81 71 110 53 110 28C110 11 99 0 82 0C69 0 55 6 55 18Z" fill="none" stroke="#FFF7EC" stroke-width="3.5" stroke-dasharray="8 6" stroke-linecap="round"/>
<text x="55" y="44" text-anchor="middle" font-family="DejaVu Sans" font-size="17" font-weight="bold" fill="#FFF7EC">Servus!</text>
</g>
<path d="M926 31L933 49L953 53L936 64L937 85L921 72L902 80L909 60L895 45L916 45Z" fill="{SENF}" stroke="{INK}" stroke-width="3" stroke-linejoin="round"/>
</svg>"""
    for name, svg, png_format, width, height in (
        ("icon-512", icon, "PNG32", 512, 512),
        ("feature-1024x500", feature, "PNG24", 1024, 500),
    ):
        source = target / f"{name}.svg"
        source.write_text(svg + "\n", encoding="utf-8")
        render_svg(source, target / (name + ".png"), width, height, png_format)


def write_privacy():
    resource = ET.parse(ROOT / "KritzelGuess/src/main/res/values/privacy.xml").getroot()
    policy = resource.find("string[@name='privacy_policy']").text.replace("\\n", "\n")
    sections = []
    for index, paragraph in enumerate(policy.split("\n\n")):
        if index > 1 and "\n" in paragraph:
            heading, body = paragraph.split("\n", 1)
            sections.append(f"<h2>{escape(heading)}</h2><p>{escape(body)}</p>")
        else:
            sections.append(f"<p>{escape(paragraph)}</p>")
    target = STORE / "privacy"
    target.mkdir(parents=True, exist_ok=True)
    target.joinpath("index.html").write_text(
        '''<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>KritzelGuess privacy policy</title>
<meta name="description" content="How KritzelGuess handles drawings, player nicknames and scores on your device.">
<style>
body{margin:0;background:#fbf6ea;color:#1c2740;font:18px/1.65 system-ui,sans-serif}
main{max-width:760px;margin:0 auto;padding:48px 24px 80px}
.brand{color:#0b62ad;font-weight:800;letter-spacing:-.03em;font-size:26px}
h1{font-size:clamp(32px,6vw,48px);line-height:1.15;letter-spacing:-.04em;margin:28px 0}
h2{font-size:23px;margin:36px 0 8px}p{margin:12px 0;overflow-wrap:anywhere}
footer{border-top:1px solid #d8ceb9;margin-top:40px;padding-top:20px;font-size:15px}
a{color:#0b62ad}
</style></head><body><main><div class="brand">KritzelGuess</div><h1>Privacy policy</h1>
'''
        + "\n".join(sections)
        + '''
<h2>Official Google information</h2>
<p>For details of Google's own services, see
<a href="https://developers.google.com/nearby/connections/overview#data_collection">Nearby data collection</a>,
<a href="https://support.google.com/accounts/answer/6078260?hl=en">Usage and diagnostics controls</a>,
<a href="https://developer.android.com/google/play/age-signals/overview#data-safety">Play Age Signals</a>, and
<a href="https://policies.google.com/privacy?hl=en">Google's Privacy Policy</a>.
These references supplement the KritzelGuess processing notice above.
Opening an external link loads that provider's website in your browser.</p>
<footer>Contact: <a href="mailto:anliegen.jk@koehler-speyer.de">anliegen.jk@koehler-speyer.de</a><br>
Provider information: Koehler, Jens, c/o Impressumservice Dein-Impressum,
Stettiner Str. 41, 35410 Hungen.<br>
<a href="../legal/imprint-de.html">Imprint (German)</a>
<p>This game and its pages were created using OpenAI Codex and Anthropic Claude.</p></footer>
</main></body></html>
''', encoding="utf-8",
    )


if __name__ == "__main__":
    write_artwork()
    write_privacy()
    print("Updated play-store/graphics/ and play-store/privacy/index.html.")
