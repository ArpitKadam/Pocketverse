"""Builds the launcher icon resources of the app from the logo (docs/design/assets/pocketverse-logo.png).

The logo is a wide wordmark on white. It is cropped to its ink and centred, scaled into the adaptive-icon safe zone
(about 60 % of the 108 dp canvas), on the white background colour. Writes app/src/main/res/mipmap-*/ic_launcher_foreground.png.
Run from the repository root: python -I tools/make_launcher_icon.py
"""
from pathlib import Path

from PIL import Image, ImageChops

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "docs/design/assets/pocketverse-logo.png"
RES = ROOT / "app/src/main/res"
DENSITIES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
SAFE = 0.60

logo = Image.open(SRC).convert("RGB")
ink = ImageChops.difference(logo, Image.new("RGB", logo.size, (255, 255, 255))).convert("L").point(lambda v: 255 if v > 24 else 0)
logo = logo.crop(ink.getbbox())

for name, size in DENSITIES.items():
    width = round(size * SAFE)
    scaled = logo.resize((width, round(logo.height * width / logo.width)), Image.LANCZOS)
    canvas = Image.new("RGB", (size, size), (255, 255, 255))
    canvas.paste(scaled, ((size - scaled.width) // 2, (size - scaled.height) // 2))
    out = RES / f"mipmap-{name}"
    out.mkdir(parents=True, exist_ok=True)
    canvas.save(out / "ic_launcher_foreground.png", optimize=True)
