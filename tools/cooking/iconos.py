"""Iconos 2D de RPGRoll-Cooking, dentro del pack del jar (namespace rpgroll_cooking).

Cada icono es una rejilla de 16 x 16 letras. Minúscula = material con volumen: el contorno, la luz (arriba a la izquierda)
y la sombra (abajo a la derecha) salen solos de su forma, y por fuera un borde claro. Mayúscula = color plano, para detalles. Punto = transparente.
La paleta P es común, para que la harina sea del mismo color en todos los iconos.

Desde la raíz del repo:

    python tools/cooking/iconos.py            escribe texturas, modelos e items en cooking/src/main/resources
    python tools/cooking/iconos.py --lamina   solo compone docs/cooking/arte/lamina.png
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

NS = 'rpgroll_cooking'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'cooking' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS
ART = ROOT / 'docs' / 'cooking' / 'arte'
INK = (46, 28, 30)

P = {
    # materiales con volumen
    'b': (214, 138, 62), 'c': (240, 222, 178), 'f': (246, 240, 226), 'g': (96, 160, 62), 'h': (146, 92, 54),
    'k': (198, 162, 112), 'l': (150, 82, 42), 'm': (236, 188, 84), 'r': (212, 52, 42), 's': (178, 186, 198), 't': (236, 200, 96),
    'v': (186, 214, 222), 'w': (232, 236, 244), 'o': (224, 104, 48),
    # detalles planos
    'B': (150, 82, 36), 'C': (255, 244, 212), 'D': (120, 58, 30), 'E': (124, 74, 40), 'F': (255, 255, 250), 'G': (76, 138, 52),
    'H': (132, 198, 84), 'K': (150, 112, 70), 'L': (206, 236, 242), 'M': (250, 216, 126), 'N': (92, 52, 34), 'O': (250, 160, 92),
    'R': (176, 34, 34), 'S': (240, 110, 88), 'T': (196, 140, 52), 'V': (132, 168, 180), 'W': (255, 255, 255), 'Y': (252, 224, 110),
    'X': (46, 28, 30), 'Z': (108, 118, 134),
}

ICONS = {
    'flour': """
................
.....ff.fff.....
....ffffffff....
...kfFfffffkk...
...kkffffffkk...
....kkkkkkkk....
.....NNNNNN.....
....kkkkkkkk....
...kkkkkTkkkk...
..kkkkTkTkTkkk..
..kkkkkTTTkkkk..
..kkkkTkTkTkkk..
..kkkkkTTTkkkk..
..kkkkkkTkkkkk..
...kkkkkkkkkk...
................""",
    'salt': """
................
................
.......W........
......www.......
.....wwWww......
....wwwwwww..W..
...wwWwwwVww....
..wwwwwwwwwww...
.wwwVwwWwwwwww..
.hhhhhhhhhhhhhh.
.hhhEhhhhhEhhhh.
..hhhhhhhhhhhh..
...hhhEhhhhhh...
.....hhhhhh.....
................
................""",
    'starter': """
................
....kkkkkkkk....
...kkKkkkkKkk...
...RRRRRRRRRR...
....kLvvvvkk....
...vvvvvvvvvv...
..vLccccccccvv..
..vLcCccccCcVv..
..vccccCccccVv..
..vcCccccccCVv..
..vccccccCccVv..
..vccCccccccVv..
..vcccccCcccVv..
...vcccccccvv...
....vvvvvvvv....
................""",
    'bread_dough': """
................
................
................
.....cccccc.....
...cccCCccccc...
..ccCCcccccccc..
.ccCccccccccccc.
.ccCcccccKcccKc.
.cccccccKKccccK.
.cccKccccccccKc.
.ccKKKcccccccKc.
..cccKKKKKKKcc..
...cccccccccc...
.WFFWWFFFWWFFFW.
...FFFWWFFFW....
................""",
    'loaf': """
................
................
..........bbbb..
.......bbbbbbbb.
.....bbbMCbbbbb.
....bbbbbMCbbBb.
...bbMCbbbMMbBb.
..bbbbMCbbbbBBb.
.bbbbbbMMbbbBb..
.bMCbbbbMbbBb...
.bbMCbbbbbBb....
.bbbMMbbBBb.....
.bbbbbBBbb......
..bbbbbb........
................
................""",
    'corn_tortilla': """
................
................
................
.....tttttt.....
...ttYYttttttt..
..tYYtttttBtttt.
.ttYttttttttttt.
.tttttBBtttttTt.
.tttttttttttTTt.
.tTtttttttTTTtt.
.TttTTTTTTTTttT.
.tTttttttttttTt.
..ttTTTTTTTTtt..
....tttttttt....
................
................""",
    'red_salsa': """
................
....hhhhhhhh....
....hEhhhhEh....
.....vvvvvv.....
....vvvvvvvv....
...vLrrrrrrVv...
..vLrrSrrrrrVv..
..vLrrrrGrrrVv..
..vrrGrrrrYrVv..
..vrrrrRrrrrVv..
..vrYrrrrGrrVv..
..vrrrRrrrrrVv..
..vrrrrrYrrrVv..
...vrrrrrrrvv...
....vvvvvvvv....
................""",
    'beef_taco': """
................
................
......H.HS......
....HlSlFlHl....
...SlHlSlHlFS...
..HlFlllllSlHl..
..ttttttttlHlSl.
.tttttttttttlFl.
.ttYtttttttttlH.
.tttttttBtttttt.
.ttttttttttttTt.
.ttttBttttBttTt.
..ttttttttttTt..
...tttttttttt...
................
................""",
    'tomato': """
................
.......G........
.....G.GG.G.....
......GHHG......
...rrGGHGGGrr...
..rrGrrGrrrGrr..
.rrSSrrrrrrrrrr.
.rrSrrrrrrrrrrr.
.rSSrrrrrrrrrRr.
.rrrrrrrrrrrrRr.
.rrrrrrrrrrrRRr.
.rrrrrrrrrrrRr..
..rrrrrrrrRRrr..
...rrrrrrrrrr...
.....rrrrrr.....
................""",
    'tomato_soup': """
................
.....W...W......
....W...W.......
.....W...W......
................
...hhhhhhhhhh...
.hhooooooooohhh.
.hoOoooCCooooGh.
.hhoooCCoooGohh.
.hhhooooooohhhh.
.hhhhhhhhhhhhEh.
..hhhhhhhhhhEh..
..hhhhhhhhhEhh..
...hhhhhhhhhh...
....hhhhhhhh....
................""",
    'knife_iron': """
................
............ss..
...........sWs..
..........sWWs..
.........sWWss..
........sWWsss..
.......sWWsss...
......sWWsss....
.....sWWsss.....
.....sWsss......
.....ssss.......
....hhss........
...hhYh.........
..hhEh..........
..hhh...........
................""",
    'jar': """
................
....hhhhhhhh....
....hEhhhhEh....
.....vvvvvv.....
....vvvvvvvv....
...vL......Vv...
..vL........Vv..
..vL.......W.v..
..v........W.v..
..v........W.v..
..v..........v..
..vL........Vv..
..vL........Vv..
...vv......vv...
....vvvvvvvv....
................""",
}
LAMINA = ['flour', 'salt', 'starter', 'bread_dough', 'loaf', 'corn_tortilla', 'red_salsa', 'beef_taco', 'tomato', 'tomato_soup',
          'knife_iron', 'jar']


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def grid(icon_id):
    rows = ICONS[icon_id].strip('\n').split('\n')
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (icon_id, len(rows), [len(r) for r in rows])
    return rows


def draw(icon_id):
    """El icono en 16 x 16, con contorno, luz y sombra."""
    rows = grid(icon_id)

    def at(x, y):
        return rows[y][x] if 0 <= x < 16 and 0 <= y < 16 else '.'

    def border(x, y):
        """Pega con lo transparente, sin contar las diagonales."""
        return at(x, y) != '.' and '.' in (at(x - 1, y), at(x + 1, y), at(x, y - 1), at(x, y + 1))

    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            c = at(x, y)
            if c == '.':
                continue
            color = P[c]
            if c.islower():
                if border(x, y):
                    color = mix(color, INK, 0.62)
                elif border(x, y - 1) or border(x - 1, y):
                    color = mix(color, (255, 255, 255), 0.3)
                elif border(x, y + 1) or border(x + 1, y):
                    color = mix(color, INK, 0.22)
            im.putpixel((x, y), (*vivid(color), 255))
    return sticker(im, rows)


def vivid(color):
    gray = sum(color) / 3
    return tuple(max(0, min(255, round((v - gray) * 1.18 + gray + 10))) for v in color)


def sticker(im, rows):
    """Borde claro por fuera, como una pegatina. Ni el hueco de un tarro ni el vapor (W suelta) lo llevan."""
    outside, todo = set(), [(x, y) for x in range(-1, 17) for y in (-1, 16)]
    while todo:
        x, y = todo.pop()
        if (x, y) in outside or not (-1 <= x <= 16 and -1 <= y <= 16):
            continue
        if 0 <= x < 16 and 0 <= y < 16 and rows[y][x] not in '.W':
            continue
        outside.add((x, y))
        todo += [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]
    for x, y in outside:
        if 0 <= x < 16 and 0 <= y < 16 and rows[y][x] == '.' and any(
                0 <= i < 16 and 0 <= j < 16 and rows[j][i] not in '.W'
                for i, j in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1))):
            im.putpixel((x, y), (255, 252, 240, 255))
    return im


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8', newline='\n')


def main():
    for icon_id in ICONS:
        tex = OUT / 'textures' / 'item' / f'{icon_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        draw(icon_id).save(tex)
        write_json(OUT / 'models' / f'{icon_id}.json',
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{icon_id}'}})
        write_json(OUT / 'items' / f'{icon_id}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:{icon_id}'}})
    print(f'{len(ICONS)} iconos en {OUT}')


def lamina(scale=6):
    """Los iconos de muestra sobre fondo claro y oscuro, a tamaño real y ampliados."""
    cell = 16 * scale + 12
    sheet = Image.new('RGBA', (6 * cell, 4 * cell + 60), (139, 139, 139, 255))
    ImageDraw.Draw(sheet).rectangle([0, 2 * cell, sheet.width, 4 * cell], fill=(44, 32, 34))
    for n, icon_id in enumerate(LAMINA):
        im = draw(icon_id)
        for half in (0, 1):
            sheet.alpha_composite(im.resize((16 * scale,) * 2, Image.NEAREST), ((n % 6) * cell + 6, (n // 6 + half * 2) * cell + 6))
        sheet.alpha_composite(im.resize((32, 32), Image.NEAREST), (10 + n * 50, 4 * cell + 14))
    return sheet


if __name__ == '__main__':
    if '--lamina' in sys.argv:
        ART.mkdir(parents=True, exist_ok=True)
        lamina().save(ART / 'lamina-iconos.png')
    else:
        main()
