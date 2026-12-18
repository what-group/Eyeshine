import json
import sys

from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.ttLib import TTFont

font = TTFont(sys.argv[1])
glyphs = font.getGlyphSet()
cmap = font.getBestCmap()
upm = font["head"].unitsPerEm
ascent = font["hhea"].ascent
letters = []
x = 0
for char in "EYESHINE":
    name = cmap[ord(char)]
    pen = SVGPathPen(glyphs)
    glyphs[name].draw(pen)
    letters.append({"d": pen.getCommands(), "x": x})
    x += glyphs[name].width
box = {"width": x, "ascent": ascent, "capHeight": font["OS/2"].sCapHeight, "upm": upm}
json.dump({"box": box, "letters": letters}, open(sys.argv[2], "w"))
print(box)
