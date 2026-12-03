import re
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from svg_to_vectordrawable import convert_svg

TARGET_X, TARGET_Y, TARGET_W, TARGET_H = 29, 21, 70, 74
TILE = 24
OFFSET_X, OFFSET_Y = 4, 10

PATTERN_RECT = re.compile(r'<rect[^>]*fill="url\(#btnTexture\)"[^>]*/>')


def expand_pattern(svg_text: str) -> str:
    rects = [
        f'<rect x="{TARGET_X}" y="{TARGET_Y}" width="{TARGET_W}" '
        f'height="{TARGET_H}" fill="#246344"/>'
    ]
    k_min = (TARGET_X - OFFSET_X) // TILE - 1
    k_max = (TARGET_X + TARGET_W - OFFSET_X) // TILE + 1
    m_min = (TARGET_Y - OFFSET_Y) // TILE - 1
    m_max = (TARGET_Y + TARGET_H - OFFSET_Y) // TILE + 1

    for k in range(k_min, k_max + 1):
        for m in range(m_min, m_max + 1):
            ox = OFFSET_X + TILE * k
            oy = OFFSET_Y + TILE * m
            for sx, sy in ((ox, oy), (ox + 12, oy + 12)):
                x1, y1 = max(sx, TARGET_X), max(sy, TARGET_Y)
                x2 = min(sx + 12, TARGET_X + TARGET_W)
                y2 = min(sy + 12, TARGET_Y + TARGET_H)
                if x2 > x1 and y2 > y1:
                    rects.append(
                        f'<rect x="{x1}" y="{y1}" width="{x2 - x1}" '
                        f'height="{y2 - y1}" fill="#2D7650" opacity="0.55"/>'
                    )

    return PATTERN_RECT.sub(lambda _: "\n    ".join(rects), svg_text, count=1)


for name in ("undo", "home"):
    src = Path(rf"C:\Users\Дарья\Downloads\icon_{name}.svg")
    expanded = expand_pattern(src.read_text(encoding="utf-8"))
    tmp = Path(tempfile.gettempdir()) / f"icon_{name}_expanded.svg"
    tmp.write_text(expanded, encoding="utf-8")
    out = Path(rf"app\src\main\res\drawable\icon_{name}_frame.xml")
    warnings = convert_svg(tmp, out, size_dp=(44, 40))
    print(name, "->", out, "warnings:", warnings)
