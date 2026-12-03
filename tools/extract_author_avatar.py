import base64
import re
from io import BytesIO

from PIL import Image

svg_path = r"C:\Users\Дарья\Downloads\07.svg"
out_path = r"app\src\main\res\drawable-nodpi\author_avatar.png"

svg = open(svg_path, encoding="utf-8").read()
match = re.search(r'xlink:href="data:image/png;base64,([^"]+)"', svg)
data = base64.b64decode(match.group(1))
image = Image.open(BytesIO(data)).convert("RGBA")
image = image.resize((232, 232), Image.Resampling.NEAREST)
image.save(out_path, optimize=True)
print("saved", out_path, image.size)
