"""Превращает <text> в SVG в обычные <path> (контуры шрифта).

Нужно для кнопок из Pixel_Solitaire_Buttons_Icons_Centered.zip: VectorDrawable
не поддерживает текст, а надписи и иконки должны остаться точь-в-точь как в SVG.
"""

import re
import sys
from pathlib import Path

from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont
from lxml import etree

SVG = "http://www.w3.org/2000/svg"

FONTS = {
    "serif": r"C:\Windows\Fonts\DejaVuSerif.ttf",
    "serif_bold": r"C:\Windows\Fonts\DejaVuSerif-Bold.ttf",
    "monospace": r"C:\Windows\Fonts\DejaVuSansMono.ttf",
    "monospace_bold": r"C:\Windows\Fonts\DejaVuSansMono-Bold.ttf",
}

_font_cache = {}


def font_for(family, bold):
    key = ("serif" if "serif" in family else "monospace") + ("_bold" if bold else "")
    path = FONTS.get(key, FONTS["serif"])
    if path not in _font_cache:
        _font_cache[path] = TTFont(path)
    return _font_cache[path]


def num(value, default=0.0):
    m = re.search(r"-?(?:\d+\.?\d*|\.\d+)", str(value or ""))
    return float(m.group()) if m else default


def text_to_path(el):
    text = "".join(el.itertext()).strip()
    if not text:
        return None

    font_family = el.get("font-family", "serif").lower()
    bold = el.get("font-weight", "").lower() in ("bold", "700")
    font = font_for(font_family, bold)
    cmap = font.getBestCmap()
    hmtx = font["hmtx"]
    glyph_set = font.getGlyphSet()
    upem = font["head"].unitsPerEm

    x = num(el.get("x"))
    y = num(el.get("y"))
    size = num(el.get("font-size"), 16)
    spacing = num(el.get("letter-spacing"))
    scale = size / upem

    anchor = el.get("text-anchor", "start").lower()
    if anchor == "middle":
        x -= sum(hmtx[cmap.get(ord(c), ".notdef")][0] for c in text) * scale / 2
    elif anchor == "end":
        x -= sum(hmtx[cmap.get(ord(c), ".notdef")][0] for c in text) * scale

    baseline = y
    if el.get("dominant-baseline", "").lower() in ("middle", "central"):
        baseline += size * 0.35

    commands = []
    cursor = x
    for char in text:
        glyph_name = cmap.get(ord(char))
        if glyph_name is None:
            cursor += size * 0.6 + spacing
            continue
        pen = SVGPathPen(glyph_set)
        transform = TransformPen(
            pen, (scale, 0, 0, -scale, cursor, baseline)
        )
        glyph_set[glyph_name].draw(transform)
        d = pen.getCommands()
        if d:
            commands.append(d)
        cursor += hmtx[glyph_name][0] * scale + spacing

    if not commands:
        return None
    path = etree.Element(f"{{{SVG}}}path")
    path.set("d", " ".join(commands))
    fill = el.get("fill", "#FFFFFF")
    if fill:
        path.set("fill", fill)
    return path


def main():
    if len(sys.argv) != 3:
        sys.exit("Использование: svg_text_to_paths.py input.svg output.svg")
    src, dst = Path(sys.argv[1]), Path(sys.argv[2])
    root = etree.parse(str(src)).getroot()
    count = 0
    for el in list(root.iter(f"{{{SVG}}}text")):
        path = text_to_path(el)
        if path is not None:
            el.getparent().replace(el, path)
            count += 1
    dst.write_bytes(
        etree.tostring(root, xml_declaration=True, encoding="UTF-8", pretty_print=True)
    )
    print(f"{src.name}: заменено {count} текстовых элементов -> {dst.name}")


if __name__ == "__main__":
    main()
