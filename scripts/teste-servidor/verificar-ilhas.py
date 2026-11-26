# Confere, direto nos arquivos .mca do mundo, se as ilhas construídas são idênticas ao modelo e se o baú foi
# preenchido. Rodar com o servidor parado (o Minecraft só grava os chunks ao salvar).
#
#   python3 -I verificar-ilhas.py <mundo>/hoshieky_ilhas/region <modelo.yml> 400,0 400,400 ...
#
# Os pares são os centros (x,z) das ilhas, como mostra /hoshiekyblock info <jogador>. Altura: 100.
import os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from region import World

IDS = {'GRASS': 2, 'DIRT': 3, 'SAND': 12, 'STONE': 1, 'COBBLESTONE': 4, 'MOSSY_COBBLESTONE': 48, 'BEDROCK': 7,
       'LOG': 17, 'LEAVES': 18, 'CHEST': 54, 'LONG_GRASS': 31, 'RED_ROSE': 38, 'YELLOW_FLOWER': 37}

region, model = sys.argv[1], sys.argv[2]
text = open(model, encoding='utf8').read()
palette = {k: v.split(':') for k, v in re.findall(r"^  '(.)': ([A-Z_:0-9]+)", text, re.M)}
center = re.search(r"centro: \{ x: (\d+), z: (\d+) \}", text)
mx, mz = int(center.group(1)), int(center.group(2))
surface = int(re.search(r"^superficie: (\d+)", text, re.M).group(1))
layers = []
for block in re.split(r"\n    - \|\n", text[text.index('camadas:'):])[1:]:
    rows = []
    for line in block.split('\n'):
        if line.startswith('      ') and re.fullmatch(r"[.\w@]+", line.strip()):
            rows.append(line.strip())
        elif rows:
            break
    layers.append(rows)

w = World(region)
ok = True
for pair in sys.argv[3:]:
    cx, cz = map(int, pair.split(','))
    wrong = 0
    for li, rows in enumerate(layers):
        for r, row in enumerate(rows):
            for c, ch in enumerate(row):
                x, y, z = cx + c - mx, 100 + li - surface, cz + r - mz
                want = (0, 0) if ch in '.@' else (IDS[palette[ch][0]], int(palette[ch][1]) if len(palette[ch]) > 1 else 0)
                got = w.block(x, y, z)
                if got != want:
                    wrong += 1
                    print(f'  ({x},{y},{z}): esperado {want}, encontrado {got}')
    chests = [t for t in w.tiles(cx >> 4, cz >> 4) + w.tiles((cx - 5) >> 4, (cz - 5) >> 4) if t.get('id') == 'Chest']
    items = len(chests[0]['Items']) if chests else 0
    print(f'ilha ({cx},{cz}): {"idêntica ao modelo" if wrong == 0 else f"{wrong} blocos diferentes"}, baú com {items} itens')
    ok = ok and wrong == 0 and items > 0
sys.exit(0 if ok else 1)
