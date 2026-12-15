"""Cut the original 3 × 2 transparent emblem sheet into square Android HUD artwork.

python tools/prepare_hud_marks.py design/art-sources/hud-emblems.png
Optional: --proof out/qa/hud-emblems-scale.png
"""
import argparse
from pathlib import Path

from PIL import Image
from prepare_art import illustrated_components


NAMES = ("gate", "stores", "wave", "signal", "guard", "scout")
OUT = Path(__file__).resolve().parents[1] / "assets" / "ui" / "marks"


def prepare(sheet):
    if "A" not in sheet.getbands():
        raise ValueError("The emblem sheet must have an alpha channel")
    alpha = sheet.getchannel("A")
    minimum, maximum = alpha.getextrema()
    if minimum > 1 or maximum < 240:
        raise ValueError("The emblem sheet must have transparent space and opaque foreground")
    # An icon may cross an ideal grid line. Find its continuous ink silhouette first.
    boxes = {}
    for spans in illustrated_components(alpha):
        area = sum(right - left for _, left, right in spans)
        if area < sheet.width * sheet.height // 500:
            continue
        l = min(s[1] for s in spans)
        r = max(s[2] for s in spans)
        t, b = spans[0][0], spans[-1][0] + 1
        cell = ((l + r) * 3 // (2 * sheet.width)) + 3 * ((t + b) * 2 // (2 * sheet.height))
        if cell in boxes or min(l, t, sheet.width - r, sheet.height - b) < 2:
            raise ValueError(f"Ambiguous or clipped emblem at {(l,t,r,b)}")
        boxes[cell] = (l-2, t-2, r+2, b+2)
    if set(boxes) != set(range(6)):
        raise ValueError("Expected one substantial isolated silhouette per emblem")
    marks = []
    for i in range(len(NAMES)):
        cut = sheet.crop(boxes[i])
        # Drop sub-visible matte noise; keep the antialiased ink contour.
        cut.putalpha(cut.getchannel("A").point(lambda a: 0 if a < 8 else a))
        cut.thumbnail((148, 148), Image.Resampling.LANCZOS)
        icon = Image.new("RGBA", (160, 160))
        icon.alpha_composite(cut, ((160 - cut.width) // 2, (160 - cut.height) // 2))
        marks.append(icon)
    return marks


def proof(marks, dest):
    sheet = Image.new("RGB", (6 * 37, 72), (15, 33, 39))
    for i, icon in enumerate(marks):
        for y, size in ((6, 18), (38, 25)):
            small = icon.resize((size, size), Image.Resampling.LANCZOS)
            sheet.paste(small, (i * 37 + (37 - size) // 2, y), small)
    dest.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(dest)


if __name__ == "__main__":
    args = argparse.ArgumentParser()
    args.add_argument("sheet", type=Path)
    args.add_argument("--proof", type=Path)
    opts = args.parse_args()
    with Image.open(opts.sheet) as sheet:
        marks = prepare(sheet)
    OUT.mkdir(parents=True, exist_ok=True)
    for name, mark in zip(NAMES, marks):
        mark.save(OUT / (name + ".png"), optimize=True)
    if opts.proof:
        proof(marks, opts.proof)
