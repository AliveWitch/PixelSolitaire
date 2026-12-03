import re
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from svg_to_vectordrawable import convert_svg

src = Path(r"C:\Users\Дарья\Downloads\QD.svg")
svg = src.read_text(encoding="utf-8")
svg = re.sub(r'<rect[^>]*fill="url\(#pattern[^)]*\)"[^>]*/>', "", svg, count=1)
svg = re.sub(r"<defs>.*?</defs>", "", svg, flags=re.S)

tmp = Path(tempfile.gettempdir()) / "card_qh_frame.svg"
tmp.write_text(svg, encoding="utf-8")
out = Path(r"app\src\main\res\drawable\card_qh_frame.xml")
warnings = convert_svg(tmp, out, size_dp=(42, 58))
print("saved", out, "warnings:", warnings)
