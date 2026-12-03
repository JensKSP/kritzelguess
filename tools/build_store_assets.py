#!/usr/bin/env python3
# Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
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


def icon_paths():
    vector = ET.parse(ROOT / "TurboDoodle/src/main/res/drawable/ic_launcher_foreground.xml")
    return "\n".join(
        f'<path fill="{p.get(ANDROID + "fillColor")}" d="{p.get(ANDROID + "pathData")}"/>'
        for p in vector.getroot().findall("path")
    )


def write_artwork():
    target = STORE / "graphics"
    target.mkdir(parents=True, exist_ok=True)
    mark = icon_paths()
    icon = f'''<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 108 108">
<rect width="108" height="108" fill="#254EDB"/>
<g transform="translate(-13.5,-13.5) scale(1.25)">{mark}</g>
</svg>'''
    feature = '''<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="500" viewBox="0 0 1024 500">
<rect width="1024" height="500" fill="#F7F8F2"/>
<path d="M700 0H1024V500H785Q625 410 696 280Q765 150 700 0" fill="#254EDB"/>
<g stroke="#D8DEEA" stroke-width="1" opacity="0.7">
<path d="M0 80H660M0 120H660M0 160H660M0 200H660M0 240H660M0 280H660M0 320H660M0 360H660M0 400H660M0 440H660"/>
</g>
<rect x="55" y="72" width="318" height="35" rx="17" fill="#D8F568"/>
<text x="72" y="96" font-family="DejaVu Sans" font-size="17" font-weight="bold" fill="#17213C">THE OFFLINE DRAWING GAME</text>
<text x="52" y="208" font-family="DejaVu Sans" font-size="76" font-weight="bold" letter-spacing="-4" fill="#17213C">TurboDoodle</text>
<text x="57" y="269" font-family="DejaVu Sans" font-size="31" fill="#254EDB">Big ideas. Wobbly lines.</text>
<text x="58" y="351" font-family="DejaVu Sans" font-size="24" fill="#17213C">Draw. Let the AI guess.</text>
<text x="58" y="387" font-family="DejaVu Sans" font-size="24" fill="#17213C">Pass it on to the next player.</text>
<text x="58" y="452" font-family="DejaVu Sans" font-size="18" fill="#525C72">1–4 players · One device · Works offline</text>
<g transform="translate(713 67) rotate(7 110 175)">
<rect x="8" y="10" width="230" height="345" rx="20" fill="#17213C" opacity="0.2"/>
<rect width="230" height="345" rx="20" fill="#FFFFFF"/>
<path d="M28 52H200M28 94H200M28 136H200M28 178H200M28 220H200M28 262H200M28 304H200" stroke="#E6E9F0"/>
<g fill="none" stroke="#17213C" stroke-width="5" stroke-linecap="round" stroke-linejoin="round">
<path d="M50 153L49 76L82 100Q113 87 143 100L177 73L177 151Q172 195 113 198Q56 194 50 153Z"/>
<path d="M79 133l1 1M145 133l1 1M104 152L117 161L129 151M117 161L117 174M117 174Q101 182 91 172M117 174Q134 183 145 171"/>
<path d="M40 143L16 139M42 157L15 163M183 143L209 137M182 157L209 163"/>
<path d="M59 276Q77 233 116 242Q159 247 165 279Q142 309 107 306Q74 304 59 276Z"/>
<path d="M41 292Q70 263 177 255Q197 252 192 263Q178 285 91 297Q38 308 41 292Z" stroke="#254EDB"/>
</g>
</g>
<path d="M926 31L933 49L953 53L936 64L937 85L921 72L902 80L909 60L895 45L916 45Z" fill="#D8F568"/>
<path d="M704 403L709 420L726 426L710 433L706 452L699 434L680 431L697 421Z" fill="#D8F568"/>
</svg>'''
    for name, svg, png_format, width, height in (
        ("icon-512", icon, "PNG32", 512, 512),
        ("feature-1024x500", feature, "PNG24", 1024, 500),
    ):
        source = target / f"{name}.svg"
        source.write_text(svg + "\n", encoding="utf-8")
        render_svg(source, target / (name + ".png"), width, height, png_format)


def write_privacy():
    resource = ET.parse(ROOT / "TurboDoodle/src/main/res/values/privacy.xml").getroot()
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
<title>TurboDoodle privacy policy</title>
<meta name="description" content="How TurboDoodle handles drawings, player nicknames and scores on your device.">
<style>
body{margin:0;background:#f7f8f2;color:#17213c;font:18px/1.65 system-ui,sans-serif}
main{max-width:760px;margin:0 auto;padding:48px 24px 80px}
.brand{color:#254edb;font-weight:800;letter-spacing:-.03em;font-size:26px}
h1{font-size:clamp(32px,6vw,48px);line-height:1.15;letter-spacing:-.04em;margin:28px 0}
h2{font-size:23px;margin:36px 0 8px}p{margin:12px 0;overflow-wrap:anywhere}
footer{border-top:1px solid #d0d7e5;margin-top:40px;padding-top:20px;font-size:15px}
a{color:#254edb}
</style></head><body><main><div class="brand">TurboDoodle</div><h1>Privacy policy</h1>
'''
        + "\n".join(sections)
        + '''
<footer>Contact: <a href="mailto:jens+turbodoodle@koehler-speyer.de">jens+turbodoodle@koehler-speyer.de</a></footer>
</main></body></html>
''', encoding="utf-8",
    )


if __name__ == "__main__":
    write_artwork()
    write_privacy()
    print("Updated play-store/graphics/ and play-store/privacy/index.html.")
