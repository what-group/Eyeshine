import sys
from pathlib import Path

from PIL import Image, ImageOps

PAPER = (233, 230, 220)
INK = (22, 22, 24)


def duotone(src: Path, dst: Path) -> None:
    grey = ImageOps.grayscale(Image.open(src))
    lo, _ = grey.getextrema()
    paper = sorted(grey.get_flattened_data())[int(grey.width * grey.height * 0.6)]

    def level(v: int) -> int:
        t = max(0.0, min(1.0, (paper - v) / max(1, paper - lo)))
        t = max(0.0, (t - 0.22) / 0.78) ** 0.8
        return int(t * 255)

    mask = grey.point(level)
    out = Image.composite(Image.new("RGB", grey.size, INK), Image.new("RGB", grey.size, PAPER), mask)
    out.save(dst, optimize=True)
    print("wrote", dst)


src_dir, dst_dir = Path(sys.argv[1]), Path(sys.argv[2])
dst_dir.mkdir(parents=True, exist_ok=True)
for photo in sorted(src_dir.glob("*.jpg")):
    duotone(photo, dst_dir / f"{photo.stem}.png")
