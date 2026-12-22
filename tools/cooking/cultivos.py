"""Etapas de los cultivos de RPGRoll-Cooking: texturas de 16 x 16, modelos y los estados del hilo que las enseñan.

    python tools/cooking/cultivos.py <jar del cliente de Minecraft>     escribe todo y la lámina docs/cooking/arte/cultivos.png

El jar solo hace falta para copiar qué modelo lleva el hilo normal, que se queda como en Minecraft.
Cada planta es una función que pinta letras en una rejilla: minúscula = material, y la luz (arriba a la izquierda) y la sombra
(abajo a la derecha) salen solas; mayúscula = color plano.
"""
import json
import sys
import zipfile
from itertools import product
from pathlib import Path

from PIL import Image, ImageDraw

NS = 'rpgroll_cooking'
ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / 'cooking' / 'src' / 'main' / 'resources'
ASSETS = RES / 'resourcepack' / 'assets'
ART = ROOT / 'docs' / 'cooking' / 'arte'

COLORS = {
    'g': (84, 152, 58), 'k': (164, 116, 70), 'r': (214, 48, 40), 'y': (246, 200, 62), 'w': (246, 240, 236), 'p': (190, 92, 140),
    'b': (60, 42, 44), 'W': (255, 255, 255), 'Y': (252, 220, 80), 'R': (176, 30, 30), 'G': (58, 116, 44), 'P': (214, 150, 218), 'K': (120, 80, 48),
}


class Grid:
    def __init__(self, **colors):
        self.px, self.colors = {}, {**COLORS, **colors}

    def dot(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.px[x, y] = c

    def put(self, x, y, art, flip=False, swap=None):
        """Un dibujo pequeño con su esquina de arriba a la izquierda en x, y."""
        for j, row in enumerate(art.split()):
            for i, c in enumerate(row[::-1] if flip else row):
                if c != '.':
                    self.dot(x + i, y + j, (swap or {}).get(c, c))

    def line(self, x0, y0, x1, y1, c):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(n + 1):
            self.dot(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), c)

    def image(self):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        for (x, y), c in self.px.items():
            color = self.colors[c]
            if c.islower():
                same = [self.px.get(p) == c for p in ((x, y - 1), (x - 1, y), (x, y + 1), (x + 1, y))]
                if not same[0]:
                    color = mix(color, (255, 255, 220), 0.28)
                elif not same[2]:
                    color = mix(color, (24, 30, 40), 0.34)
                elif not same[3]:
                    color = mix(color, (24, 30, 40), 0.18)
            im.putpixel((x, y), (*color, 255))
        return im


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


LEAF = '.gg. gggg .ggg ..gg'          # a la izquierda del tallo
SMALL = 'gg. ggg .gg'
FLOWER = '.W. WYW .W.'
STAR = '.Y. YYY .Y.'
BALL = '.rr. rrrr rrrr .rr.'


def tomato(g):
    c = Grid()
    c.line(8, 1, 8, 15, 'k')
    c.line(7, 15, 7, 15 - 3 * g, 'g')
    spots = [(3, 11, 0), (9, 10, 1), (3, 7, 0), (9, 6, 1), (4, 3, 0), (9, 2, 1), (3, 5, 0), (9, 12, 1)][:2 * g]
    for x, y, f in spots:
        c.put(x, y, LEAF, f)
    if g == 3:
        for x, y in ((2, 9), (11, 8), (5, 3)):
            c.put(x, y, STAR)
    if g == 4:
        for x, y in ((2, 9), (10, 7), (4, 3), (10, 12)):
            c.put(x, y, BALL)
            c.dot(x + 1, y, 'G')
            c.dot(x + 1, y + 1, 'S')
    c.colors['S'] = (255, 150, 120)
    return c


def bean(g):
    c = Grid(g=(98, 164, 72), r=(206, 96, 84))
    c.line(3, 15, 8, 1, 'k')
    c.line(13, 15, 8, 1, 'k')
    if g >= 2:
        c.line(5, 9, 11, 9, 'k')
    for x, y, f in [(1, 11, 0), (12, 11, 1), (2, 8, 0), (11, 7, 1), (4, 5, 0), (9, 4, 1), (6, 1, 0), (7, 8, 1)][:2 * g]:
        c.put(x, y, SMALL, f)
    if g == 3:
        for x, y in ((4, 11), (10, 5), (5, 3)):
            c.put(x, y, '.W WP')
    if g == 4:
        for x, y in ((3, 10), (7, 3), (11, 8), (7, 10)):
            c.put(x, y, 'r. rr rR rr .r')
    return c


def peppercorn(g):
    c = Grid(g=(48, 118, 62), b=(74, 50, 52), a=(122, 170, 70))
    c.line(5, 1, 5, 15, 'k')
    c.line(11, 1, 11, 15, 'k')
    for y in (3, 8, 13):
        c.line(3, y, 13, y, 'k')
    for x, y, f in [(2, 11, 0), (10, 11, 1), (6, 9, 0), (2, 6, 0), (10, 6, 1), (6, 4, 1), (2, 1, 0), (10, 1, 1)][:2 * g]:
        c.put(x, y, '.gg. gggg .gg. ..g.', f)
    if g >= 3:
        for x, y in ((4, 9), (9, 8), (12, 4), (7, 2)):
            c.put(x, y, 'a a a a a' if g == 3 else 'R b R b b')
            c.put(x + 1, y + 1, 'a a a' if g == 3 else 'b R b')
    return c


def onion(g):
    c = Grid(g=(92, 164, 82))
    top = {1: 8, 2: 5, 3: 3, 4: 2}[g]
    for n, (x, dx) in enumerate([(8, 0), (7, -1), (9, 1), (6, -3), (10, 3)][:2 * g + 1]):
        c.line(x, 14, x + dx, top + n % 3 * 2, 'g')
        if g > 2 and dx >= 0:
            c.line(x - 1, 14, x + dx - 1, top + n % 3 * 2 + 3, 'g')
    if g >= 3:
        c.put(5, 12, '..ppp.. .ppppp. .ppppp. ..ppp..' if g == 3 else '..ppp..')
    if g == 4:
        c.put(4, 10, '...pp... ..pppp.. .pppppp. .pppppp. .pppppp. ..pppp..')
        c.line(6, 12, 6, 14, 'H')
    c.colors['H'] = (236, 176, 208)
    return c


def garlic(g):
    c = Grid(g=(118, 172, 108))
    top = {1: 8, 2: 6, 3: 4, 4: 3}[g]
    for x, x1, y1 in [(8, 8, top), (7, 4, top + 2), (9, 12, top + 2), (7, 2, top + 5), (9, 14, top + 5)][:2 * g + 1]:
        y1 = min(y1, 13)
        c.line(x, 14, x1, y1, 'g')
        c.line(x, 13, x1 + (x1 < 8) - (x1 > 8), min(y1 + 2, 14), 'g')
        if g == 4:
            c.dot(x1, y1, 'Y')
    if g == 3:
        c.put(6, 13, '.www. wwwww')
    if g == 4:
        c.put(4, 10, '...ww... ..wwww.. .wwwwww. wwwwwwww wwwwwwww .wwwwww.')
        for x in (6, 9):
            c.line(x, 12, x, 14, 'L')
    c.colors['L'] = (196, 164, 204)
    return c


def corn(g):
    c = Grid(g=(96, 162, 58))
    top = {1: 7, 2: 0, 3: 0, 4: 0}[g]
    c.line(7, 15, 7, top, 'g')
    if g > 1:
        c.line(8, 15, 8, top, 'g')
    blade = '..gg. .gggg gg..g g....'
    for x, y, f in [(3, 9, 0), (8, 8, 1), (3, 4, 0), (9, 11, 1), (8, 2, 1), (3, 12, 0)][:g + 2]:
        c.put(x, y, blade, f)
    if g == 4:
        c.put(9, 3, '.yy yyy yyy yyy .yy')
        c.put(9, 6, 'g.. gg. .gg')
        c.dot(10, 2, 'B')
    c.colors['B'] = (150, 80, 40)
    return c


def corn_top(g):
    c = Grid(g=(96, 162, 58), t=(226, 190, 100))
    top = {2: 9, 3: 4, 4: 3}[g]
    c.line(7, 15, 7, top, 'g')
    c.line(8, 15, 8, top, 'g')
    blade = '..gg. .gggg gg..g g....'
    for x, y, f in [(3, 11, 0), (8, 9, 1), (3, 6, 0), (8, 4, 1)][:g]:
        c.put(x, y, blade, f)
    if g >= 3:
        c.line(7, 4, 7, 1, 't')
        c.line(8, 4, 10, 1, 't')
        c.line(7, 4, 5, 1, 't')
    if g == 4:
        c.line(8, 3, 12, 2, 't')
        c.line(7, 3, 3, 2, 't')
        c.put(4, 9, '.yy yyy yyy yyy .yy')
        c.put(4, 12, '..g .gg gg.')
        c.dot(5, 8, 'B')
    c.colors['B'] = (150, 80, 40)
    return c


def chili(g):
    c = Grid(g=(64, 136, 54), r=(224, 40, 30))
    h = {1: 10, 2: 7, 3: 4, 4: 3}[g]
    c.line(8, 15, 8, h, 'K')
    if g > 1:
        c.line(8, 11, 4, 7, 'K')
        c.line(8, 12, 12, 8, 'K')
    for x, y, f in [(5, 9, 0), (8, 9, 1), (2, 6, 0), (11, 6, 1), (5, 4, 0), (8, 3, 1), (2, 9, 0), (11, 10, 1)][:2 * g]:
        c.put(x, y, SMALL, f)
    if g == 3:
        for x, y in ((3, 10), (11, 9), (7, 3)):
            c.put(x, y, 'W.W .Y. W.W')
    if g == 4:
        for x, y, f in ((3, 9, 0), (6, 7, 1), (10, 9, 1), (12, 6, 0), (7, 11, 0)):
            c.put(x, y, 'G. rr rr r. r.' if not f else '.G rr rr .r .r')
    return c


def strawberry(g):
    c = Grid(g=(76, 156, 62), r=(228, 40, 62))
    leaf = '.ggg. ggggg ggggg .g.g.'
    for x, y in [(5, 10), (1, 11), (10, 11), (3, 7), (8, 7)][:g + 1]:
        c.line(x + 2, y + 3, 8, 15, 'G')
        c.put(x, y, leaf)
    if g == 3:
        for x, y in ((2, 8), (11, 9), (7, 5)):
            c.put(x, y, FLOWER)
    if g == 4:
        for x, y in ((1, 11), (6, 11), (11, 10)):
            c.put(x, y, 'GGGG rrrr rYrr .rr.')
    return c


def cilantro(g):
    c = Grid(g=(104, 184, 76))
    h = {1: 9, 2: 6, 3: 3, 4: 3}[g]
    for x, x1, y1 in [(7, 6, h), (8, 10, h + 1), (7, 3, h + 3), (8, 13, h + 3)][:g + 1]:
        c.line(x, 15, x1, y1, 'G')
        c.put(x1 - 2, y1 - 1, '.g.g. ggggg .ggg. g.g.g')
        if g > 2:
            c.put(x1 - 1, y1 + 4, 'g.g ggg .g.')
        if g == 4:
            c.put(x1 - 2, y1 - 2, 'W.W.W .WWW.')
    return c


def basil(g):
    c = Grid(g=(56, 146, 60))
    h = {1: 10, 2: 7, 3: 4, 4: 2}[g]
    c.line(8, 15, 8, h, 'G')
    leaf = '.ggg. ggggg ggggg .ggg.'
    for x, y in [(3, 10), (8, 10), (5, 7), (1, 6), (10, 6), (5, 3), (3, 1), (8, 1)][:2 * g]:
        c.put(x, y, leaf)
        c.line(x + 1, y + 2, x + 3, y + 1, 'V')
    c.colors['V'] = (122, 200, 98)
    return c


def oregano(g):
    c = Grid(g=(112, 154, 88))
    h = {1: 10, 2: 7, 3: 5, 4: 4}[g]
    for x, x1, y1 in [(7, 7, h), (8, 11, h + 2), (7, 3, h + 2), (8, 14, h + 5), (7, 1, h + 5)][:g + 1]:
        c.line(x, 15, x1, y1, 'K')
        for i in range(y1, 14, 3):
            at = round(x1 + (x - x1) * (i - y1) / (15 - y1))
            c.put(at - 2, i, '.gg gg.')
            c.put(at + 1, i + 1, 'gg. .gg')
        if g >= 3:
            c.put(x1 - 1, y1 - 2, '.P. PPP PWP' if g == 4 else '.P. .g.')
    return c


def sprout_broad(_):
    c = Grid(g=(106, 180, 74))
    c.line(8, 15, 8, 11, 'g')
    c.put(4, 9, 'ggg. gggg ..gg')
    c.put(9, 9, '.ggg gggg gg..')
    return c


def sprout_thin(_):
    c = Grid(g=(120, 188, 88))
    for x, x1, y in ((7, 6, 9), (8, 9, 10), (4, 3, 12), (12, 13, 12)):
        c.line(x, 15, x1, y, 'g')
    return c


def young(green, bark, crown):
    def paint(_):
        c = Grid(g=green, k=bark)
        c.line(8, 15, 8, 7, 'k')
        c.line(7, 15, 7, 9, 'k')
        c.line(8, 11, 11, 8, 'k')
        c.put(1, 0, crown)
        for x, y in ((4, 3), (9, 2), (7, 6), (12, 5)):
            c.put(x, y, 'LL. .L.')
        c.colors['L'] = mix(green, (255, 255, 200), 0.38)
        return c
    return paint


ROUND = '....gggggg.... ..gggggggggg.. .gggggggggggg. .gggggggggggg. gggggggggggggg gggggggggggggg .gggg..ggggg.. ..gg....ggg...'
LOOSE = '.....gg.gg.... ..gggggggggg.. .ggg.ggggg.gg. gggggggg.ggggg .gg.ggggggggg. gggggg..ggg.gg ..ggg....gg... ...g.....g....'
TALL = '......ggg..... ....ggggggg... ...ggggggggg.. ..ggggggggggg. ..gggggggggg.. .gggggggggggg. ...ggggggggg.. ....gg..gg....'


def lemon_fruit(ripe):
    c = Grid(y=(250, 214, 50) if ripe else (128, 178, 66))
    c.line(8, 0, 8, 3, 'K')
    c.put(9, 1, '.gg ggg gg.')
    if ripe:
        c.put(4, 3, '...yyy.. ..yyyyy. .yyyyyyy .yyyyyyy .yyyyyyy .yyyyyyy ..yyyyy. ...yyy.. ....y...')
        c.put(7, 5, 'WW W.')
    else:
        c.put(6, 4, '.yyy. yyyyy yyyyy yyyyy .yyy. ..y..')
    return c


def olive_fruit(ripe):
    c = Grid(o=(104, 78, 118) if ripe else (158, 176, 84), g=(120, 142, 92))
    c.line(8, 0, 7, 8, 'K')
    for x, y, f in ((3, 0, 0), (9, 1, 1), (3, 4, 0), (9, 6, 1)):
        c.put(x, y, 'gg... .gggg ..gg.', f)
    for x, y in ((4, 6), (8, 4), (6, 9), (10, 8)) if ripe else ((5, 6), (9, 5), (7, 9)):
        c.put(x, y, '.oo. oooo oooo .oo.' if ripe else '.o. ooo .o.')
        if ripe:
            c.dot(x + 1, y + 1, 'P')
    return c


def cinnamon_fruit(ripe):
    c = Grid(c=(184, 102, 52) if ripe else (134, 138, 78))
    c.colors.update(D=(112, 56, 30), O=(224, 156, 94))
    for x, n in ((3, 9), (7, 13), (11, 10)) if ripe else ((5, 6), (9, 8)):
        for y in range(n):
            c.put(x, y, 'ccc')
            if ripe:
                c.dot(x + 1, y, 'D')
        if ripe:
            c.put(x - 1, n, 'cOOcc .ccc.')
    return c


# Orden fijo: su puesto es su estado. Uno nuevo va AL FINAL, o las plantas ya puestas cambiarían de dibujo.
# Los 32 primeros tienen la caja de medio bloque, más fácil de pulsar; los demás, una de dedo y medio.
PLANTS = dict(tomato=tomato, onion=onion, corn=corn, garlic=garlic, chili=chili, strawberry=strawberry, bean=bean, cilantro=cilantro, basil=basil,
              oregano=oregano, peppercorn=peppercorn)
FRUITS = dict(lemon=lemon_fruit, olive=olive_fruit, cinnamon=cinnamon_fruit)
YOUNG = {'lemon': young((92, 172, 60), (138, 100, 66), ROUND), 'olive': young((132, 152, 104), (128, 116, 100), LOOSE),
         'cinnamon': young((52, 130, 62), (166, 96, 60), TALL)}
LOOKS = {
    'sprout_broad': (sprout_broad, 0), 'sprout_thin': (sprout_thin, 0),
    **{f'{k}_{g}': (PLANTS[k], g) for g in (4, 3) for k in PLANTS},
    'corn_4_top': (corn_top, 4), 'corn_3_top': (corn_top, 3),
    **{f'{k}_ripe': (FRUITS[k], True) for k in FRUITS},
    **{f'{k}_young': (YOUNG[k], 0) for k in YOUNG},
    **{f'{k}_{g}': (PLANTS[k], g) for g in (2, 1) for k in PLANTS},
    'corn_2_top': (corn_top, 2),
    **{f'{k}_fruit': (FRUITS[k], False) for k in FRUITS},
}
ROWS = ('sprout_thin', 'onion', 'garlic', 'cilantro', 'oregano')  # cuatro planos, como el trigo; los demás, en cruz


def state(n):
    """El estado del hilo número n: siempre desarmado, que el juego no deja puesto en uno normal."""
    bits = dict(zip(('east', 'north', 'powered', 'south', 'west'), ((n >> b) & 1 for b in range(5))))
    bits.update(attached=n >> 5, disarmed=1)
    return ','.join(f'{k}={"true" if bits[k] else "false"}' for k in sorted(bits))


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + '\n', encoding='utf-8', newline='\n')


def plane(axis):
    """Un plano de la cruz, un píxel hundido: la tierra labrada es más baja que un bloque."""
    a, b, faces = ([0.8, -1, 8], [15.2, 15, 8], ('north', 'south')) if axis == 'z' else ([8, -1, 0.8], [8, 15, 15.2], ('west', 'east'))
    return {'from': a, 'to': b, 'shade': False, 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45, 'rescale': True},
            'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '#cross'} for f in faces}}


def main(jar):
    own = ASSETS / NS
    write_json(own / 'models/crop/cross.json', {'ambientocclusion': False, 'textures': {'particle': '#cross'},
                                                'elements': [plane('z'), plane('x')]})
    states, images = {}, {}
    for n, (look, (paint, g)) in enumerate(LOOKS.items()):
        images[look] = paint(g).image()
        path = own / f'textures/block/crop/{look}.png'
        path.parent.mkdir(parents=True, exist_ok=True)
        images[look].save(path)
        rows, hangs = look.startswith(ROWS), look.endswith(('_ripe', '_fruit'))
        parent = 'minecraft:block/crop' if rows else 'minecraft:block/cross' if hangs else f'{NS}:crop/cross'
        write_json(own / f'models/crop/{look}.json', {'parent': parent, 'textures': {'crop' if rows else 'cross': f'{NS}:block/crop/{look}'}})
        write_json(own / f'items/crop/{look}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:crop/{look}'}})
        write_json(own / f'models/crop/icon/{look}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:block/crop/{look}'}})
        write_json(own / f'items/crop/icon/{look}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:crop/icon/{look}'}})
        states[look] = state(n)
    vanilla = json.loads(zipfile.ZipFile(jar).read('assets/minecraft/blockstates/tripwire.json'))['variants']
    variants = {}
    for values in product(('false', 'true'), repeat=7):
        s = dict(zip(('attached', 'disarmed', 'east', 'north', 'powered', 'south', 'west'), values))
        key = ','.join(f'{k}={v}' for k, v in s.items())
        variants[key] = next(m for k, m in vanilla.items() if all(s[p.split('=')[0]] == p.split('=')[1] for p in k.split(',')))
    variants.update({key: {'model': f'{NS}:crop/{look}'} for look, key in states.items()})
    write_json(ASSETS / 'minecraft/blockstates/tripwire.json', {'variants': variants})
    write_json(RES / 'crop_states.json', states)
    sheet(images).save(ART / 'cultivos.png')
    print(len(LOOKS), 'dibujos;', 64 - len(LOOKS), 'estados libres')


def sheet(images, scale=6):
    """Por filas: cada cultivo con sus etapas, sobre tierra y cielo."""
    cell = 16 * scale + 8
    rows = [[f'{"sprout_thin" if k in ROWS or k == "corn" else "sprout_broad"}', *(f'{k}_{g}' for g in (1, 2, 3, 4))] for k in PLANTS]
    rows += [['sprout_broad', f'{k}_young', f'{k}_fruit', f'{k}_ripe'] for k in FRUITS] + [['corn_2_top', 'corn_3_top', 'corn_4_top']]
    half = (len(rows) + 1) // 2
    im = Image.new('RGBA', (10 * cell + 20, half * (cell + 14)), (150, 196, 230, 255))
    d = ImageDraw.Draw(im)
    for r, looks in enumerate(rows):
        x0, y = r // half * (5 * cell + 20), r % half * (cell + 14)
        d.rectangle([x0, y + 16 * scale - 2, x0 + 5 * cell, y + cell + 12], fill=(112, 76, 48))
        for i, look in enumerate(looks):
            im.alpha_composite(images[look].resize((16 * scale,) * 2, Image.NEAREST), (x0 + i * cell + 4, y))
            d.text((x0 + i * cell + 6, y + 16 * scale), look, fill=(255, 240, 210))
    return im


if __name__ == '__main__':
    main(sys.argv[1])
