#!/usr/bin/env python3
"""
Конвертер SVG (экспорт из Figma) -> Android VectorDrawable XML.

Использование:
    python tools/svg_to_vectordrawable.py <input.svg> [<output.xml>]

Если output не указан, файл будет записан рядом с input с расширением .xml.
Для пакетной конвертации:
    python tools/svg_to_vectordrawable.py --dir tools/figma_svg --out-dir app/src/main/res/drawable

Ограничения VectorDrawable (по сравнению с SVG):
  - нет текста  -> в Figma включи "Outline text" перед экспортом;
  - нет фильтров/теней/масок/clipPath (скрываются с предупреждением);
  - градиенты только линейные/радиальные, до 3Stop (middleColor, API 24+);
  - произвольный skew в transform не поддерживается (аппроксимируется).
"""

import argparse
import math
import re
import sys
from pathlib import Path

try:
    from lxml import etree
except ImportError:
    sys.exit("Нужен lxml: pip install lxml")

ANDROID_NS = "http://schemas.android.com/apk/res/android"
SVG_NS = "http://www.w3.org/2000/svg"


def local(tag):
    return etree.QName(tag).localname if isinstance(tag, str) else ""


def num(value, default=0.0):
    if value is None:
        return default
    m = re.search(r"-?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?", str(value))
    return float(m.group()) if m else default


def fmt(v):
    v = round(float(v), 2)
    if abs(v) < 0.005:
        v = 0.0
    return str(int(v)) if v.is_integer() else str(v)


# ---------- цвета ----------

NAMED_COLORS = {
    "black": "#FF000000", "white": "#FFFFFFFF", "red": "#FFFF0000",
    "green": "#FF008000", "blue": "#FF0000FF", "yellow": "#FFFFFF00",
    "gray": "#FF808080", "grey": "#FF808080", "transparent": "#00000000",
}


def parse_color(value, default_alpha=1.0):
    """Возвращает #AARRGGBB или None."""
    if not value:
        return None
    v = value.strip()
    if v in ("none", "transparent"):
        return None if v == "none" else "#00000000"
    if v in NAMED_COLORS:
        return NAMED_COLORS[v]
    if v.startswith("#"):
        h = v[1:]
        if len(h) == 3:
            r, g, b = (int(c * 2, 16) for c in h)
            a = int(default_alpha * 255)
            return f"#{a:02X}{r:02X}{g:02X}{b:02X}"
        if len(h) == 4:
            r, g, b, a = (int(c, 16) for c in h)
            return f"#{a:02X}{r:02X}{g:02X}{b:02X}"
        if len(h) == 6:
            r, g, b = int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)
            a = int(default_alpha * 255)
            return f"#{a:02X}{r:02X}{g:02X}{b:02X}"
        if len(h) == 8:
            return "#" + h.upper()
    m = re.match(r"rgba?\(([^)]+)\)", v, re.I)
    if m:
        parts = [p.strip() for p in m.group(1).split(",")]
        r, g, b = (int(float(p)) for p in parts[:3])
        a = float(parts[3]) if len(parts) > 3 else default_alpha
        if a > 1:
            a /= 255.0
        return f"#{int(a * 255):02X}{r:02X}{g:02X}{b:02X}"
    return None


def with_alpha(color, alpha):
    """Домножает альфу цвета #AARRGGBB."""
    if not color or not color.startswith("#") or len(color) != 9:
        return color
    a = int(color[1:3], 16)
    a = max(0, min(255, int(a * alpha)))
    return "#" + f"{a:02X}" + color[3:]


# ---------- трансформы ----------

def parse_transform(raw):
    """Возвращает dict rotation/pivot/scale/translate для группы."""
    result = {"rotation": 0.0, "pivotX": 0.0, "pivotY": 0.0,
              "scaleX": 1.0, "scaleY": 1.0, "translateX": 0.0, "translateY": 0.0}
    if not raw:
        return result
    for name, args in re.findall(r"(translate|scale|rotate|matrix)\s*\(([^)]*)\)", raw, re.I):
        vals = [num(v) for v in re.split(r"[,\s]+", args.strip()) if v.strip()]
        if name.lower() == "translate":
            result["translateX"] += vals[0] if len(vals) > 0 else 0
            result["translateY"] += vals[1] if len(vals) > 1 else 0
        elif name.lower() == "scale":
            sx = vals[0] if len(vals) > 0 else 1
            sy = vals[1] if len(vals) > 1 else sx
            result["scaleX"] *= sx
            result["scaleY"] *= sy
        elif name.lower() == "rotate":
            ang = vals[0] if len(vals) > 0 else 0
            cx = vals[1] if len(vals) > 1 else 0
            cy = vals[2] if len(vals) > 2 else 0
            result["rotation"] += ang
            result["pivotX"] += cx
            result["pivotY"] += cy
        elif name.lower() == "matrix" and len(vals) >= 6:
            a, b, c, d, e, f = vals[:6]
            sx = math.hypot(a, b)
            sy = math.hypot(c, d) * (1 if (a * d - b * c) >= 0 else -1)
            rot = math.degrees(math.atan2(b, a))
            result["scaleX"] *= sx
            result["scaleY"] *= sy
            result["rotation"] += rot
            result["translateX"] += e
            result["translateY"] += f
    return result


# ---------- градиенты ----------

def collect_gradients(root):
    gradients = {}
    for el in root.iter():
        if local(el.tag) not in ("linearGradient", "radialGradient"):
            continue
        gid = el.get("id")
        if not gid:
            continue
        stops = []
        for stop in el:
            if local(stop.tag) != "stop":
                continue
            color = parse_color(stop.get("stop-color"), num(stop.get("stop-opacity"), 1.0))
            if color is None:
                color = "#FF000000"
            stops.append((num(stop.get("offset"), 0.0), color))
        stops.sort(key=lambda s: s[0])
        gradients[gid] = {
            "type": "linear" if local(el.tag) == "linearGradient" else "radial",
            "x1": num(el.get("x1"), 0), "y1": num(el.get("y1"), 0),
            "x2": num(el.get("x2"), 1), "y2": num(el.get("y2"), 0),
            "cx": num(el.get("cx"), 0.5), "cy": num(el.get("cy"), 0.5),
            "r": num(el.get("r"), 0.5),
            "units": el.get("gradientUnits", "objectBoundingBox"),
            "stops": stops,
        }
    return gradients


# ---------- фигуры -> pathData ----------

def shape_to_path(el):
    tag = local(el.tag)
    if tag == "path":
        return re.sub(r"\s+", " ", (el.get("d") or "").strip())
    if tag == "rect":
        x, y = num(el.get("x")), num(el.get("y"))
        w, h = num(el.get("width")), num(el.get("height"))
        rx = num(el.get("rx"), num(el.get("ry"), 0))
        ry = num(el.get("ry"), rx)
        if rx <= 0 or ry <= 0:
            return f"M{fmt(x)},{fmt(y)} h{fmt(w)} v{fmt(h)} h{fmt(-w)} Z"
        return (f"M{fmt(x + rx)},{fmt(y)} "
                f"H{fmt(x + w - rx)} A{fmt(rx)},{fmt(ry)} 0 0 1 {fmt(x + w)},{fmt(y + ry)} "
                f"V{fmt(y + h - ry)} A{fmt(rx)},{fmt(ry)} 0 0 1 {fmt(x + w - rx)},{fmt(y + h)} "
                f"H{fmt(x + rx)} A{fmt(rx)},{fmt(ry)} 0 0 1 {fmt(x)},{fmt(y + h - ry)} "
                f"V{fmt(y + ry)} A{fmt(rx)},{fmt(ry)} 0 0 1 {fmt(x + rx)},{fmt(y)} Z")
    if tag == "circle":
        cx, cy, r = num(el.get("cx")), num(el.get("cy")), num(el.get("r"))
        return (f"M{fmt(cx - r)},{fmt(cy)} a{fmt(r)},{fmt(r)} 0 1,0 {fmt(2 * r)},0 "
                f"a{fmt(r)},{fmt(r)} 0 1,0 {fmt(-2 * r)},0 Z")
    if tag == "ellipse":
        cx, cy = num(el.get("cx")), num(el.get("cy"))
        rx, ry = num(el.get("rx")), num(el.get("ry"))
        return (f"M{fmt(cx - rx)},{fmt(cy)} a{fmt(rx)},{fmt(ry)} 0 1,0 {fmt(2 * rx)},0 "
                f"a{fmt(rx)},{fmt(ry)} 0 1,0 {fmt(-2 * rx)},0 Z")
    if tag == "line":
        return f"M{fmt(num(el.get('x1')))},{fmt(num(el.get('y1')))} L{fmt(num(el.get('x2')))},{fmt(num(el.get('y2')))}"
    if tag in ("polyline", "polygon"):
        pts = []
        for pair in re.findall(r"-?\d+(?:\.\d+)?[eE]?[+-]?\d*\s*[,\s]\s*-?\d+(?:\.\d+)?[eE]?[+-]?\d*", el.get("points") or ""):
            vals = re.split(r"[,\s]+", pair.strip())
            if len(vals) >= 2:
                pts.append((num(vals[0]), num(vals[1])))
        if not pts:
            return None
        d = "M" + ",".join(fmt(p) for p in pts[0]) + " " + " L".join(
            f"{fmt(x)},{fmt(y)}" for x, y in pts[1:])
        return d + (" Z" if tag == "polygon" else "")
    return None


# ---------- конвертация ----------

class Converter:
    def __init__(self, warnings):
        self.warnings = warnings
        self.gradients = {}

    def attrs(self, el, tag, inherit=None):
        """Собирает атрибуты стиля: fill/stroke/opacity + наследование."""
        inherit = inherit or {}
        style = {}
        if el.get("style"):
            for part in el.get("style").split(";"):
                if ":" in part:
                    k, v = part.split(":", 1)
                    style[k.strip()] = v.strip()

        def get(key, fallback=None):
            return el.get(key, style.get(key, inherit.get(key, fallback)))

        group_op = num(get("opacity", 1.0), 1.0)
        parent_op = num(inherit.get("_opacity", 1.0), 1.0)
        opacity = group_op * parent_op

        result = {"_opacity": opacity}
        result["fill_color"] = parse_color(get("fill", inherit.get("fill", "#000000")), opacity)
        result["fill_ref"] = self._gradient_ref(get("fill"))
        result["stroke_color"] = parse_color(get("stroke"), opacity)
        result["stroke_ref"] = self._gradient_ref(get("stroke"))
        result["stroke_width"] = num(get("stroke-width", 1), 1)
        result["stroke_cap"] = self._enum(get("stroke-linecap"), ("butt", "round", "square"))
        result["stroke_join"] = self._enum(get("stroke-linejoin"), ("miter", "round", "bevel"))
        result["fill_type"] = "evenOdd" if str(get("fill-rule", "")).lower() == "evenodd" else None
        return result

    @staticmethod
    def _enum(value, allowed):
        v = str(value or "").lower()
        return v if v in allowed else None

    @staticmethod
    def _gradient_ref(value):
        m = re.match(r"url\(#([^)]+)\)", str(value or "").strip())
        return m.group(1) if m else None

    def add_gradient(self, parent, gid, vp_w, vp_h):
        g = self.gradients.get(gid)
        if not g or not g["stops"]:
            return
        stops = g["stops"]
        if len(stops) < 2:
            return
        node = etree.SubElement(parent, f"{{{ANDROID_NS}}}gradient")
        node.set(f"{{{ANDROID_NS}}}type", g["type"])
        for i, stop in enumerate(stops[:3]):
            key = ("startColor", "middleColor", "endColor")[i]
            node.set(f"{{{ANDROID_NS}}}{key}", stop[1])
        if g["type"] == "linear":
            if g["units"] == "userSpaceOnUse":
                x1, y1, x2, y2 = g["x1"], g["y1"], g["x2"], g["y2"]
            else:
                x1, y1 = g["x1"] * vp_w, g["y1"] * vp_h
                x2, y2 = g["x2"] * vp_w, g["y2"] * vp_h
            node.set(f"{{{ANDROID_NS}}}startX", fmt(x1))
            node.set(f"{{{ANDROID_NS}}}startY", fmt(y1))
            node.set(f"{{{ANDROID_NS}}}endX", fmt(x2))
            node.set(f"{{{ANDROID_NS}}}endY", fmt(y2))
        else:
            if g["units"] == "userSpaceOnUse":
                cx, cy, r = g["cx"], g["cy"], g["r"]
            else:
                cx, cy, r = g["cx"] * vp_w, g["cy"] * vp_h, g["r"] * max(vp_w, vp_h)
            node.set(f"{{{ANDROID_NS}}}centerX", fmt(cx))
            node.set(f"{{{ANDROID_NS}}}centerY", fmt(cy))
            node.set(f"{{{ANDROID_NS}}}radius", fmt(r))

    def convert_node(self, parent, el, inherited, vp_w, vp_h):
        tag = local(el.tag)
        if tag in ("defs", "clipPath", "mask", "filter", "style", "title", "desc", "metadata"):
            if tag in ("clipPath", "mask", "filter"):
                self.warnings.append(f"Неподдерживаемый элемент <{tag}> пропущен")
            return

        if tag == "g":
            group = etree.SubElement(parent, "group")
            tr = parse_transform(el.get("transform"))
            for k, v in tr.items():
                if v != (0.0 if k in ("rotation", "pivotX", "pivotY", "translateX", "translateY") else 1.0):
                    group.set(f"{{{ANDROID_NS}}}{k}", fmt(v))
            child_inherit = self.attrs(el, tag, inherited)
            for child in el:
                self.convert_node(group, child, child_inherit, vp_w, vp_h)
            if len(group) == 0 and not group.attrib:
                parent.remove(group)
            return

        if tag in ("linearGradient", "radialGradient"):
            return

        if tag == "text":
            self.warnings.append("<text> не поддерживается VectorDrawable — включи Outline text в Figma")
            return

        if tag == "use":
            self.warnings.append("<use> не поддерживается — разгруппируй символы в Figma")
            return

        d = shape_to_path(el)
        if not d:
            return

        style = self.attrs(el, tag, inherited)
        path = etree.SubElement(parent, "path")
        path.set(f"{{{ANDROID_NS}}}pathData", d)

        fill_ref = style["fill_ref"]
        fill_color = style["fill_color"]
        if fill_ref:
            self.add_gradient(path, fill_ref, vp_w, vp_h)
            path.set(f"{{{ANDROID_NS}}}fillColor", fill_color or "#FF000000")
        elif fill_color:
            path.set(f"{{{ANDROID_NS}}}fillColor", fill_color)

        stroke_ref = style["stroke_ref"]
        stroke_color = style["stroke_color"]
        if stroke_ref:
            self.add_gradient(path, stroke_ref, vp_w, vp_h)
            path.set(f"{{{ANDROID_NS}}}strokeColor", stroke_color or "#FF000000")
        elif stroke_color:
            path.set(f"{{{ANDROID_NS}}}strokeColor", stroke_color)
            sw = style["stroke_width"]
            if sw:
                path.set(f"{{{ANDROID_NS}}}strokeWidth", fmt(sw))
            if style["stroke_cap"]:
                path.set(f"{{{ANDROID_NS}}}strokeLineCap", style["stroke_cap"])
            if style["stroke_join"]:
                path.set(f"{{{ANDROID_NS}}}strokeLineJoin", style["stroke_join"])

        if style["fill_type"]:
            path.set(f"{{{ANDROID_NS}}}fillType", style["fill_type"])


def convert_svg(svg_path, out_path, size_dp=None, drop_fills=None):
    warnings = []
    tree = etree.parse(str(svg_path))
    root = tree.getroot()
    if local(root.tag) != "svg":
        raise ValueError("Корневой элемент не <svg>")

    # Набор Pixel Cards рисует «полосатый» диагональный оверлей настройкой
    # прямоугольников #DCE2F0. При масштабировании он даёт заметные полосы —
    # опционально выкидываем такие элементы.
    drop = {c.strip().lower() for c in (drop_fills or [])}
    if drop:
        for el in list(root.iter()):
            fill = el.get("fill")
            if fill and fill.strip().lower() in drop:
                parent = el.getparent()
                if parent is not None:
                    parent.remove(el)

    vb = root.get("viewBox")
    if vb:
        vals = [num(v) for v in re.split(r"[\s,]+", vb.strip()) if v]
        vp_w, vp_h = (vals[2], vals[3]) if len(vals) >= 4 else (num(root.get("width")), num(root.get("height")))
    else:
        vp_w, vp_h = num(root.get("width"), 24), num(root.get("height"), 24)

    vector = etree.Element("vector", nsmap={"android": ANDROID_NS})
    out_w, out_h = size_dp if size_dp else (vp_w, vp_h)
    vector.set(f"{{{ANDROID_NS}}}width", fmt(out_w) + "dp")
    vector.set(f"{{{ANDROID_NS}}}height", fmt(out_h) + "dp")
    vector.set(f"{{{ANDROID_NS}}}viewportWidth", fmt(vp_w))
    vector.set(f"{{{ANDROID_NS}}}viewportHeight", fmt(vp_h))

    conv = Converter(warnings)
    conv.gradients = collect_gradients(root)
    inherited = conv.attrs(root, "svg")
    for child in root:
        conv.convert_node(vector, child, inherited, vp_w, vp_h)

    etree.ElementTree(vector).write(
        str(out_path), pretty_print=True, xml_declaration=True, encoding="utf-8"
    )
    return warnings


def main():
    ap = argparse.ArgumentParser(description="SVG (Figma) -> Android VectorDrawable")
    ap.add_argument("input", nargs="?", help="входной .svg")
    ap.add_argument("output", nargs="?", help="выходной .xml")
    ap.add_argument("--dir", help="папка с .svg для пакетной конвертации")
    ap.add_argument("--out-dir", help="папка для готовых .xml (по умолчанию та же, что --dir)")
    ap.add_argument("--prefix", default="", help="префикс к имени файла, например card_")
    ap.add_argument("--width-dp", type=float, help="intrinsic width drawable (по умолчанию = viewport)")
    ap.add_argument("--height-dp", type=float, help="intrinsic height drawable (по умолчанию = viewport)")
    ap.add_argument("--drop-fill", action="append", default=[],
                    help="удалить элементы с этим fill (например #DCE2F0), можно повторять")
    args = ap.parse_args()
    size_dp = None
    if args.width_dp or args.height_dp:
        size_dp = (args.width_dp or 68, args.height_dp or 94)

    if args.dir:
        src = Path(args.dir)
        dst = Path(args.out_dir) if args.out_dir else src
        dst.mkdir(parents=True, exist_ok=True)
        files = sorted(src.glob("*.svg"))
        if not files:
            sys.exit(f"В {src} нет .svg файлов")
        total_warnings = []
        for svg in files:
            name = svg.stem.lower()
            name = re.sub(r"[^a-z0-9_]", "_", name)
            if args.prefix:
                name = args.prefix + name
            elif not name or name[0].isdigit():
                name = "card_" + name
            out = dst / f"{name}.xml"
            warns = convert_svg(svg, out, size_dp, args.drop_fill)
            total_warnings.extend(f"{svg.name}: {w}" for w in warns)
            print(f"{svg.name} -> {out.name}")
        for w in total_warnings:
            print("ПРЕДУПРЕЖДЕНИЕ:", w, file=sys.stderr)
        return

    if not args.input:
        ap.error("укажите input.svg или --dir")

    src = Path(args.input)
    dst = Path(args.output) if args.output else src.with_suffix(".xml")
    warns = convert_svg(src, dst, size_dp, args.drop_fill)
    print(f"{src} -> {dst}")
    for w in warns:
        print("ПРЕДУПРЕЖДЕНИЕ:", w, file=sys.stderr)


if __name__ == "__main__":
    main()
