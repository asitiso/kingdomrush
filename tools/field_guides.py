"""Export each original battlefield's no-obstruction zones for its illustration brief."""
import math
import re
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src/kr/sanseong/game/Battle.java"
OUTPUT = ROOT / "build/field-guides"
WORLD_LEFT, WORLD_TOP = -120, -40


def pixel(point):
    return (round((point[0]-WORLD_LEFT)*1.5), round((point[1]-WORLD_TOP)*1.5))


def route_points(points):
    route = [points[0]]
    for a, b, c in zip(points, points[1:], points[2:]):
        near = min(.4, 44/math.dist(a,b))
        far = min(.4, 44/math.dist(b,c))
        start = [v+(p-v)*near for v,p in zip(b,a)]
        end = [v+(p-v)*far for v,p in zip(b,c)]
        for step in range(7):
            t = step/6
            route.append(tuple((1-t)**2*p+2*(1-t)*t*q+t*t*r for p,q,r in zip(start,b,end)))
    return route+[points[-1]]


def main():
    grids = re.findall(r'new float\[\]\[\] (\{\{\d+[^\n]+?\}\})',SOURCE.read_text("utf-8"))
    if len(grids) != 60:
        raise ValueError("Expected twelve road/site pairs and twelve road/road/site triples")
    OUTPUT.mkdir(parents=True, exist_ok=True)
    offset=0
    for index in range(24):
        count=2 if index//4 in (0,1,4) else 3
        *roads, sites = [[tuple(map(int,p)) for p in re.findall(r'\{(\d+),(\d+)\}',grid)]
                         for grid in grids[offset:offset+count]]
        offset+=count
        canvas = Image.new("RGB",(1800,840),"#53664d")
        draw = ImageDraw.Draw(canvas)
        for route in roads:
            entry=1080 if route[0][0]>480 else -120
            path = [pixel(p) for p in [(entry,route[0][1]),*route_points(route)]]
            if index//4!=3:
                path.append(pixel((1080,route[-1][1])))
            draw.line(path,fill="#b0bb7a",width=106,joint="curve")
        if index//4==3:
            x,y=roads[0][-1]
            draw.ellipse([pixel((x-75,y-104)),pixel((x+75,y+25))],fill="#adb778")
        for x,y in sites:
            draw.ellipse([pixel((x-33,y-39)),pixel((x+32,y+17))],fill="#adb778")
        kind=("chapter","chapter","fork","ring","convoy","watch")[index//4]
        filename=f"{kind}-{index if index<8 else index%4}.png"
        canvas.save(OUTPUT/filename)
        if index==2:
            river=[(494,-46),(500,-25),(533,85),(538,160),(553,243),(604,350),(625,415),(662,527)]
            draw.line([pixel(p) for p in river],fill="#39aaa9",width=57,joint="curve")
            canvas.save(OUTPUT/"salsu-water.png")
        if index==6:
            for river in [[(349,-45),(372,127),(359,265),(371,521)],
                          [(705,-45),(658,156),(657,336),(682,521)]]:
                draw.line([pixel(p) for p in river],fill="#39aaa9",width=64,joint="curve")
            canvas.save(OUTPUT/"island-water.png")


if __name__=="__main__":
    main()
