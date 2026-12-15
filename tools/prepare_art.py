"""Pack six original ImageGen originals for Android; no network or API credentials needed.

Usage: python prepare_art.py cover.png terrain.png pieces.png plates.png fronts.png icon.png
       python prepare_art.py --pieces pieces.png
       python prepare_art.py --commanders portraits.png troops.png
       python prepare_art.py --terrain silla.png sui.png tang.png
       python prepare_art.py --scenery scenery.png
       python prepare_art.py --ranks towers.png
       python prepare_art.py --guards spearmen.png
       python prepare_art.py --field-ui tablets.png
       python prepare_art.py --battlefields baekje.png silla.png sui.png tang.png
       python prepare_art.py --armies silla.png sui.png tang.png
       python prepare_art.py --hero-poses sword-orders.png bow-orders.png
Requires Pillow. Input originals remain untouched.
"""
from pathlib import Path
from sys import argv
from PIL import Image, ImageChops, ImageFilter


OUT = Path(__file__).resolve().parents[1] / "assets"
RESAMPLE = Image.Resampling.LANCZOS


def fit(image, size):
    image.thumbnail(size, RESAMPLE)
    return image


def jpeg(image, path, size):
    fit(image.convert("RGB"), size).save(path, "JPEG", quality=90, optimize=True)


def trim(image):
    bounds = image.getchannel("A").point(lambda a: 255 if a >= 36 else 0).getbbox()
    if not bounds:
        raise ValueError("Expected an illustrated object with a real alpha channel")
    x, y, right, bottom = bounds
    return image.crop((max(0, x-2), max(0, y-2),
                       min(image.width, right+2), min(image.height, bottom+2)))


def illustrated_components(alpha):
    """Group foreground scanline spans with 8-connectivity. Art can cross atlas grid lines."""
    mask = alpha.point(lambda a: 255 if a >= 40 else 0).tobytes()
    width, height = alpha.size
    previous = []
    spans, parents = [], []

    def root(label):
        while parents[label] != label:
            parents[label] = parents[parents[label]]
            label = parents[label]
        return label

    for y in range(height):
        offset = y * width
        line = mask[offset:offset+width]
        x, prev = 0, 0
        current = []
        while x < width:
            left = line.find(b"\xff", x)
            if left < 0:
                break
            right = line.find(b"\x00", left)
            if right < 0:
                right = width
            label = len(parents)
            parents.append(label)
            while prev < len(previous) and previous[prev][1] < left:
                prev += 1
            j = prev
            while j < len(previous) and previous[j][0] <= right:
                parents[root(previous[j][2])] = root(label)
                j += 1
            current.append((left, right, label))
            spans.append((y, left, right, label))
            x = right
        previous = current
    groups = {}
    for y, left, right, label in spans:
        groups.setdefault(root(label), []).append((y, left, right))
    return groups.values()


def pack_pieces(image, grid=3, names=("watchtower", "stone_thrower", "winch", "commander",
                                      "infantry", "cavalry", "armored", "boss", "gate")):
    alpha = image.getchannel("A")
    if not grid or len(names) % grid:
        raise ValueError("Expected a whole number of atlas rows")
    rows = len(names) // grid
    by_cell = [[] for _ in names]
    for spans in illustrated_components(alpha):
        size = sum(right-left for _, left, right in spans)
        if size < image.width*image.height // 450:
            continue
        left, right = min(s[1] for s in spans), max(s[2] for s in spans)
        top, bottom = spans[0][0], spans[-1][0]+1
        col = (right+left)*grid // (2*image.width)
        row = (top+bottom)*rows // (2*image.height)
        by_cell[row*grid+col].append((size, spans, left, top, right, bottom))
    (OUT/"pieces").mkdir(parents=True, exist_ok=True)
    for name, candidates in zip(names, by_cell):
        if not candidates:
            raise ValueError(f"No fully connected sprite in atlas for {name}")
        _, spans, left, top, right, bottom = max(candidates, key=lambda item: item[0])
        left, top = max(0, left-2), max(0, top-2)
        bounds = (left, top, min(image.width, right+2), min(image.height, bottom+2))
        tile = image.crop(bounds)
        mask_pixels = bytearray(tile.width*tile.height)
        for y, first, last in spans:
            start = (y-top)*tile.width + first-left
            mask_pixels[start:start+last-first] = b"\xff"*(last-first)
        # Add translucent pen edges, retaining the artist's own antialiasing rather than a hard cutout.
        solid = Image.frombytes("L", tile.size, bytes(mask_pixels)).filter(ImageFilter.MaxFilter(5))
        tile.putalpha(ImageChops.multiply(tile.getchannel("A"), solid))
        fit(tile, (320, 320)).save(OUT/"pieces"/(name+".png"), optimize=True)


def plate_rows(image):
    alpha = image.getchannel("A").point(lambda a: 255 if a > 100 else 0)
    spans = []
    start = None
    for y in range(image.height):
        bounds = alpha.crop((0, y, image.width, y+1)).getbbox()
        solid = bounds is not None and bounds[2]-bounds[0] > image.width * .32
        if solid and start is None:
            start = y
        if not solid and start is not None:
            if y-start > image.height * .05:
                spans.append((start, y))
            start = None
    if start is not None:
        spans.append((start, image.height))
    if len(spans) != 4:
        raise ValueError(f"Expected four separate painted plates; got {spans}")
    return spans


def main(paths):
    if len(paths) != 6:
        raise SystemExit(__doc__)
    cover, terrain, pieces, plates, fronts, icon = [Image.open(p).convert("RGBA") for p in paths]
    for folder in (OUT, OUT/"pieces", OUT/"ui", OUT/"fronts"):
        folder.mkdir(parents=True, exist_ok=True)
    jpeg(cover, OUT/"cover.jpg", (1680, 1000))
    jpeg(terrain, OUT/"terrain.jpg", (1600, 800))
    fit(icon, (512, 512)).save(OUT/"icon.png", optimize=True)
    pack_pieces(pieces)
    for (y, bottom), name in zip(plate_rows(plates), ("red", "jade", "iron", "paper")):
        tile = trim(plates.crop((0, max(y-4, 0), plates.width, min(bottom+4, plates.height))))
        fit(tile, (640, 144)).save(OUT/"ui"/(name+".png"), optimize=True)
    for i in range(4):
        row, col = divmod(i, 2)
        jpeg(fronts.crop((col*fronts.width//2, row*fronts.height//2,
                         (col+1)*fronts.width//2, (row+1)*fronts.height//2)),
             OUT/"fronts"/(str(i)+".jpg"), (900, 500))


if __name__ == "__main__":
    sheets = {
        "--scenery": (3, ("pavilion", "pine_crag", "watch_wall", "thatched_homes", "supply_camp",
                          "willow_bank", "beacon", "pine_cliff", "grain_cart")),
        "--ranks": (3, ("loam_site", "stone_site", "timber_site", "watchtower_2", "stone_thrower_2",
                        "winch_2", "watchtower_3", "stone_thrower_3", "winch_3")),
        "--guards": (2, ("guard_stand", "guard_thrust", "guard_walk", "guard_brace")),
    }
    if len(argv) == 4 and argv[1] == "--hero-poses":
        for names, path in zip((("sword_move", "sword_strike"), ("bow_ride", "bow_shoot")), argv[2:]):
            with Image.open(path) as sheet:
                pack_pieces(sheet.convert("RGBA"), 2, names)
    elif len(argv) == 5 and argv[1] == "--armies":
        for nation, path in zip(("silla", "sui", "tang"), argv[2:]):
            names = tuple(f"{nation}_{kind}" for kind in ("infantry", "cavalry", "armored"))
            with Image.open(path) as sheet:
                pack_pieces(sheet.convert("RGBA"), 3, names)
    elif len(argv) == 3 and argv[1] == "--field-ui":
        with Image.open(argv[2]) as original:
            sheet=original.convert("RGBA")
            for i,name in enumerate(("jade","red","iron","paper")):
                x,y=i%2,i//2
                tile=sheet.crop((x*sheet.width//2,y*sheet.height//2,
                                 (x+1)*sheet.width//2,(y+1)*sheet.height//2))
                fit(trim(tile),(400,164)).save(OUT/"ui"/("field_"+name+".png"),optimize=True)
    elif len(argv) == 3 and argv[1] in sheets:
        with Image.open(argv[2]) as sheet:
            pack_pieces(sheet.convert("RGBA"), *sheets[argv[1]])
    elif len(argv)==6 and argv[1]=="--battlefields":
        for i,path in enumerate(argv[2:]):
            with Image.open(path) as original:
                original.convert("RGB").resize((1800,840),RESAMPLE).save(
                    OUT/("terrain"+(str(i) if i else "")+".jpg"),quality=91,optimize=True)
    elif len(argv) == 5 and argv[1] == "--terrain":
        OUT.mkdir(parents=True,exist_ok=True)
        for index, path in enumerate(argv[2:], start=1):
            with Image.open(path) as landscape:
                jpeg(landscape, OUT/("terrain"+str(index)+".jpg"), (1600,800))
    elif len(argv) == 4 and argv[1] == "--commanders":
        (OUT/"heroes").mkdir(parents=True, exist_ok=True)
        with Image.open(argv[2]) as faces:
            for i in range(2):
                jpeg(faces.crop((faces.width*i//2, 0, faces.width*(i+1)//2, faces.height)),
                     OUT/"heroes"/(str(i)+".jpg"), (600, 900))
        with Image.open(argv[3]) as soldiers:
            pack_pieces(soldiers.convert("RGBA"), 2,
                        ("bow_hero", "shield_chief", "horse_chief", "drum_chief"))
    elif len(argv) == 3 and argv[1] == "--pieces":
        with Image.open(argv[2]) as original:
            pack_pieces(original.convert("RGBA"))
    else:
        main(argv[1:])
