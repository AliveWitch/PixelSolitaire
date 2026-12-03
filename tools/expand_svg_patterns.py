"""Разворачивает <pattern> и <use> в явные фигуры для svg_to_vectordrawable.py.

Нужен только для фонов: шашечки 64x64, крапинки 192x192 и 4 декоративные
масти в pixel_solitaire_dark_green_bg.svg превращаются в обычные rect/path,
чтобы конвертер сохранил их в VectorDrawable.
"""

import copy
import math
import sys
from pathlib import Path

from lxml import etree

SVG = "http://www.w3.org/2000/svg"


def tag(name):
    return f"{{{SVG}}}{name}"


def num(value, default=0.0):
    import re
    m = re.search(r"-?(?:\d+\.?\d*|\.\d+)", str(value or ""))
    return float(m.group()) if m else default


def multiply_opacity(parent, child):
    p = num(parent.get("opacity", 1.0), 1.0)
    c = num(child.get("opacity", 1.0), 1.0)
    opacity = p * c
    if opacity != 1.0:
        child.set("opacity", str(round(opacity, 4)))
    elif "opacity" in child.attrib:
        del child.attrib["opacity"]


def _clipped_shape(shape, ox, oy, clip):
    """Возвращает копию фигуры, обрезанную по прямоугольнику заливки.

    Без этой обрезки текстура паттерна вылезает за пределы кнопки и портит
    её контур: VectorDrawable не умеет clipPath для таких групп.
    """
    cx, cy, cw, ch = clip
    x1, y1 = cx, cy
    x2, y2 = cx + cw, cy + ch

    if local_name(shape) == "rect":
        rx = num(shape.get("x")) + ox
        ry = num(shape.get("y")) + oy
        rw, rh = num(shape.get("width")), num(shape.get("height"))
        nx1, ny1 = max(rx, x1), max(ry, y1)
        nx2, ny2 = min(rx + rw, x2), min(ry + rh, y2)
        if nx2 <= nx1 or ny2 <= ny1:
            return None
        clone = copy.deepcopy(shape)
        clone.set("x", str(nx1 - ox))
        clone.set("y", str(ny1 - oy))
        clone.set("width", str(nx2 - nx1))
        clone.set("height", str(ny2 - ny1))
        return clone

    # Остальные фигуры оставляем только когда весь тайл внутри заливки.
    if ox >= x1 and oy >= y1 and ox + num(shape.get("width", 0)) <= x2 \
            and oy + num(shape.get("height", 0)) <= y2:
        return copy.deepcopy(shape)
    return None


def local_name(el):
    return etree.QName(el).localname if isinstance(el.tag, str) else ""


def expand_pattern(root):
    """Заменяет fill="url(#id)" на повторенное содержимое паттерна."""
    patterns = {}
    for pattern in root.findall(f".//{tag('pattern')}"):
        pid = pattern.get("id")
        w, h = num(pattern.get("width")), num(pattern.get("height"))
        if pid and w > 0 and h > 0:
            patterns[pid] = (pattern, w, h)

    if not patterns:
        return

    for parent in root.iter():
        children = list(parent)
        for el in children:
            fill = str(el.get("fill", ""))
            if not fill.startswith("url(#"):
                continue
            pid = fill[5:-1]
            info = patterns.get(pid)
            if info is None:
                continue
            pattern, pw, ph = info
            x, y = num(el.get("x")), num(el.get("y"))
            width, height = num(el.get("width")), num(el.get("height"))
            if width <= 0 or height <= 0:
                continue

            idx = parent.index(el)
            parent.remove(el)
            tile_x0 = math.floor(x / pw)
            tile_x1 = math.floor((x + width - 0.001) / pw)
            tile_y0 = math.floor(y / ph)
            tile_y1 = math.floor((y + height - 0.001) / ph)

            for ty in range(tile_y0, tile_y1 + 1):
                for tx in range(tile_x0, tile_x1 + 1):
                    ox, oy = tx * pw, ty * ph
                    tile = etree.Element(tag("g"))
                    tile.set("transform", f"translate({ox} {oy})")
                    for shape in pattern:
                        clone = _clipped_shape(shape, ox, oy, (x, y, width, height))
                        if clone is None:
                            continue
                        multiply_opacity(el, clone)
                        tile.append(clone)
                    if len(tile):
                        parent.insert(idx, tile)
                        idx += 1


def expand_use(root):
    symbols = {}
    for el in root.iter():
        sid = el.get("id")
        if sid and el.tag in (tag("g"), tag("symbol")):
            symbols[sid] = el

    changed = True
    while changed:
        changed = False
        for use in list(root.iter(tag("use"))):
            href = use.get("href") or use.get(f"{{http://www.w3.org/1999/xlink}}href")
            ref = symbols.get((href or "").lstrip("#"))
            if ref is None:
                continue
            parent = use.getparent()
            idx = parent.index(use)
            parent.remove(use)
            ox, oy = num(use.get("x")), num(use.get("y"))
            tile = etree.Element(tag("g"))
            tile.set("transform", f"translate({ox} {oy})")
            for shape in ref:
                clone = copy.deepcopy(shape)
                multiply_opacity(use, clone)
                tile.append(clone)
            if len(tile):
                parent.insert(idx, tile)
            changed = True


def main():
    if len(sys.argv) != 3:
        sys.exit("Использование: expand_svg_patterns.py input.svg output.svg")
    src, dst = Path(sys.argv[1]), Path(sys.argv[2])
    root = etree.parse(str(src)).getroot()
    expand_pattern(root)
    expand_use(root)
    for el in list(root.findall(f".//{tag('pattern')}")):
        el.getparent().remove(el)
    dst.write_bytes(
        etree.tostring(root, xml_declaration=True, encoding="UTF-8", pretty_print=True)
    )
    print(f"Готово: {dst} ({dst.stat().st_size} байт)")


if __name__ == "__main__":
    main()
