# Desenha um modelo de ilha (modelos/*.yml) em isométrico, em PNG.
#   python3 scripts/render-ilha.py src/main/resources/modelos/padrao.yml docs/ilha-padrao.png
# Requer Pillow (pip install pillow).
import sys, random, re
from PIL import Image, ImageDraw, ImageFilter
src, out = sys.argv[1], sys.argv[2]
text = open(src, encoding='utf8').read()
palette = dict(re.findall(r"^  '(.)': ([A-Z_]+)", text, re.M))
body = text[text.index('camadas:'):]
layers = []
for block in re.split(r"\n    - \|\n", body)[1:]:
    rows = []
    for line in block.split('\n'):
        if line.startswith('      ') and re.fullmatch(r"[.\w@]+", line.strip()):
            rows.append(line.strip())
        elif rows:
            break
    layers.append(rows)
surface = int(re.search(r"^superficie: (\d+)", text, re.M).group(1))
blocks = []
for li, rows in enumerate(layers):
    for z, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in palette:
                blocks.append((x, li - surface, z, palette[ch]))
COL = {
 'GRASS': ((106,170,64),(134,96,67),(110,78,54)), 'DIRT': ((134,96,67),(120,85,58),(100,70,48)),
 'SAND': ((219,207,163),(200,188,145),(180,168,128)), 'STONE': ((125,125,125),(110,110,110),(92,92,92)),
 'COBBLESTONE': ((122,122,122),(104,104,104),(86,86,86)), 'MOSSY_COBBLESTONE': ((100,125,90),(90,108,80),(74,90,66)),
 'BEDROCK': ((60,60,60),(50,50,50),(40,40,40)), 'LOG': ((154,125,77),(102,81,50),(84,66,40)),
 'LEAVES': ((72,140,40),(60,118,34),(48,98,28)), 'CHEST': ((160,110,40),(140,95,32),(118,80,26)),
}
S = 22  # meia largura do cubo
H = 26  # altura do cubo
random.seed(7)
def proj(x, y, z):
    return (x - z) * S, (x + z) * S // 2 - y * H
pts = [proj(x, y, z) for x, y, z, _ in blocks]
minx = min(p[0] for p in pts) - S - 40; maxx = max(p[0] for p in pts) + S + 40
miny = min(p[1] for p in pts) - H - 40; maxy = max(p[1] for p in pts) + S + 40
W, Hh = maxx - minx, maxy - miny
img = Image.new('RGB', (W, Hh))
bg = ImageDraw.Draw(img)
for i in range(Hh):
    t = i / Hh
    c = (int(120 + 70 * t), int(220 - 80 * t), int(255 - 10 * t))
    bg.line([(0, i), (W, i)], fill=c)
d = ImageDraw.Draw(img)
def jitter(c, k=10):
    v = random.randint(-k, k); return tuple(max(0, min(255, a + v)) for a in c)
def face(poly, color, grid=4):
    d.polygon(poly, fill=color)
    (ax, ay), (bx, by), (cx, cy), (dx, dy) = poly
    for i in range(grid):
        for j in range(grid):
            u0, u1, v0, v1 = i / grid, (i + 1) / grid, j / grid, (j + 1) / grid
            def lerp(u, v):
                px = ax + (bx - ax) * u + (dx - ax) * v; py = ay + (by - ay) * u + (dy - ay) * v; return (px, py)
            d.polygon([lerp(u0, v0), lerp(u1, v0), lerp(u1, v1), lerp(u0, v1)], fill=jitter(color))
def cube(x, y, z, kind):
    px, py = proj(x, y, z); px -= minx; py -= miny
    top = [(px, py - S // 2 - H), (px + S, py - H), (px, py + S // 2 - H), (px - S, py - H)]
    left = [(px - S, py - H), (px, py + S // 2 - H), (px, py + S // 2), (px - S, py)]
    right = [(px, py + S // 2 - H), (px + S, py - H), (px + S, py), (px, py + S // 2)]
    t, l, r = COL[kind]
    if kind == 'GRASS':
        face(left, l); face(right, r)
        d.polygon([left[0], left[1], (left[1][0], left[1][1] + 5), (left[0][0], left[0][1] + 5)], fill=(96,150,56))
        d.polygon([right[0], right[1], (right[1][0], right[1][1] + 5), (right[0][0], right[0][1] + 5)], fill=(84,134,50))
    else:
        face(left, l); face(right, r)
    face(top, t)
    if kind == 'CHEST':
        d.line([left[0][0], left[0][1] + 9, left[1][0], left[1][1] + 9], fill=(70,45,15), width=2)
        d.line([right[0][0], right[0][1] + 9, right[1][0], right[1][1] + 9], fill=(70,45,15), width=2)
        d.rectangle([px + S // 2 - 2, py - H + 10, px + S // 2 + 2, py - H + 15], fill=(200,200,200))
    for poly, base in ((top, t), (left, l), (right, r)):
        edge = tuple(int(c * 0.72) for c in base)
        d.line(poly + [poly[0]], fill=edge, width=1)
def plant(x, y, z, kind):
    px, py = proj(x, y, z); px -= minx; py -= miny
    base = py - 2
    stem = (70, 140, 40)
    if kind == 'LONG_GRASS':
        for dx in (-8, -3, 2, 7):
            d.line([px + dx, base, px + dx + random.randint(-3, 3), base - random.randint(12, 18)], fill=stem, width=2)
    else:
        d.line([px, base, px, base - 14], fill=stem, width=2)
        color = (220, 40, 40) if kind == 'RED_ROSE' else (250, 220, 40)
        d.ellipse([px - 5, base - 20, px + 5, base - 10], fill=color)
for x, y, z, kind in sorted(blocks, key=lambda b: (b[0] + b[1] + b[2], b[1])):
    if kind in COL:
        cube(x, y, z, kind)
    else:
        plant(x, y, z, kind)
img = img.resize((W * 2, Hh * 2), Image.NEAREST)
img.save(out)
print(out, img.size, len(blocks), 'blocos')
