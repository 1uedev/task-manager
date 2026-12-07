"""Reduces the screenshots of a folder to 256 colors without dithering (needs Pillow): python3 reduce.py FOLDER"""
import pathlib
import sys

from PIL import Image

for path in sorted(pathlib.Path(sys.argv[1]).glob("*.png")):
    picture = Image.open(path).convert("RGB")
    picture.quantize(colors=256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).save(path, optimize=True)
    print(path.name, path.stat().st_size)
