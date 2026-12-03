"""Готовит кнопки и иконки из Pixel_Solitaire_Buttons_Icons_Centered.zip.

Текст внутри SVG переводится в контуры шрифта (VectorDrawable не поддерживает
<text>), pattern разворачивается в прямоугольники. Итог — готовые drawable
с надписями и иконками ровно такими, как в SVG.
"""

import subprocess
import sys
from pathlib import Path


def convert(name, width_dp, height_dp):
    base = Path(__file__).parent
    src_dir = base / "buttons_icons_centered"
    out_dir = base / "button_frames_expanded"
    out_dir.mkdir(exist_ok=True)

    src = src_dir / f"{name}.svg"
    with_paths = out_dir / f"{name}_paths.svg"
    expanded = out_dir / f"{name}_expanded.svg"
    target = base.parent / "app/src/main/res/drawable" / f"{name}_frame.xml"

    for script, args in (
        ("svg_text_to_paths.py", [str(src), str(with_paths)]),
        ("expand_svg_patterns.py", [str(with_paths), str(expanded)]),
        (
            "svg_to_vectordrawable.py",
            [
                str(expanded),
                str(target),
                "--width-dp",
                str(width_dp),
                "--height-dp",
                str(height_dp),
            ],
        ),
    ):
        subprocess.run([sys.executable, str(base / script), *args], check=True)

    print(f"{src.name} -> {target.name}")


def main():
    for name in (
        "btn_author",
        "btn_continue",
        "btn_menu",
        "btn_new_game",
        "btn_rules",
        "btn_undo",
    ):
        convert(name, 130, 29)
    convert("icon_home", 32, 29)
    convert("icon_undo", 32, 29)


if __name__ == "__main__":
    main()
