"""Etapas de los cultivos de RPGRoll-Cooking: texturas de 16 x 16, modelos y los estados de bloque que las enseñan.

    python tools/cooking/cultivos.py <jar del cliente de Minecraft>     escribe todo y la lámina docs/cooking/arte/cultivos.png

El jar solo hace falta para copiar qué modelos llevan el hilo y la alfombra de musgo pálido normales, que se quedan como en Minecraft.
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


# ---- los de la 0.5.0

def stalks(c, g, tops):
    """Tallos finos que salen de abajo: (x de abajo, x de arriba, y de arriba)."""
    for x, x1, y1 in tops[:2 * g + 1]:
        c.line(x, 15, x1, y1, 'g')


def rice(g):
    c = Grid(g=(126, 184, 74) if g < 4 else (170, 178, 74), r=(232, 206, 116))
    top = {2: 7, 3: 4, 4: 4}[g]
    stalks(c, g, [(3, 2, top), (8, 9, top - 1), (13, 14, top), (5, 6, top + 2), (11, 11, top + 1), (1, 0, top + 4), (15, 15, top + 4)])
    if g >= 3:
        for x, y, f in ((1, 0, 0), (8, 0, 1), (12, 1, 1), (4, 3, 0), (10, 4, 1), (0, 5, 0), (14, 5, 1)):
            c.put(x - 1, top - 2 + y, '.rr r.r r.. r.r .r.' if g == 4 else '.gg g..', f)
    return c


def oat(g):
    c = Grid(g=(142, 178, 86) if g < 4 else (206, 176, 92), r=(238, 214, 146), t=(176, 136, 66))
    top = {2: 8, 3: 4, 4: 3}[g]
    stalks(c, g, [(4, 4, top), (9, 9, top + 1), (13, 13, top), (2, 1, top + 3), (7, 6, top + 2), (11, 11, top + 3), (15, 15, top + 2)])
    if g >= 3:
        for x, y in ((4, top), (9, top + 1), (13, top)):
            c.put(x - 2, y - 2, '..r.. r.t.r .rtr. r.t.r .rtr.' if g == 4 else '..g.. .g.g. ..g..')
    return c


def cabbage(g):
    c = Grid(g=(98, 166, 92), a=(150, 206, 128), V=(196, 230, 176))
    if g == 2:
        for x, y, f in ((2, 11, 0), (9, 11, 1), (5, 8, 0)):
            c.put(x, y, '.ggg. ggggg ggggg .ggg.', f)
        c.line(7, 12, 7, 9, 'V')
        return c
    c.put(0, 9, 'ggg.......... .gggg........ .ggggg....... ..ggggg...... ...ggggg..... ....gggg.....')
    c.put(3, 9, '..........ggg ........gggg. .......ggggg. ......ggggg.. .....ggggg... .....gggg....')
    if g == 3:
        c.put(5, 8, '..aa.. .aaaa. aaaaaa aaaaaa aaaaaa .aaaa. .aaaa.')
    else:
        c.put(3, 5, '...aaaa... .aaaaaaaa. aaaaaaaaaa aaaaaaaaaa aaaaaaaaaa aaaaaaaaaa aaaaaaaaaa .aaaaaaaa. .aaaaaaaa. ...aaaa...')
        c.line(8, 14, 8, 7, 'V')
        c.line(8, 11, 5, 8, 'V')
        c.line(8, 11, 11, 8, 'V')
    return c


def lettuce(g):
    c = Grid(g=(126, 194, 70), a=(174, 222, 100), V=(224, 244, 170))
    leaf = '.g.g. ggggg ggggg .ggg. .ggg.'
    for x, y, f in [(1, 10, 0), (10, 10, 1), (3, 7, 0), (8, 7, 1)]:
        c.put(x, y, leaf, f)
    if g >= 4:
        c.put(5, 4, '.a.aa. aaaaaa aaaaaa .aaaa. aaaaaa .aaaa.')
        c.put(3, 9, 'a.a.aa.a.a aaaaaaaaaa .aaaaaaaa. .aaaaaaaa. ..aaaaaa.. ...aaaa...')
        for x in (6, 9):
            c.line(x, 13, x, 7, 'V')
    else:
        c.put(5, 8, '.a.a.. aaaaaa aaaaaa .aaaa. .aaaa. ..aa..')
    return c


def spinach(g):
    c = Grid(g=(44, 118, 54), V=(120, 184, 96))
    spots = [(0, 9), (10, 9), (5, 8), (1, 5), (9, 5), (5, 3)][:{2: 3, 3: 5, 4: 6}[g]]
    for x, y in spots:
        c.line(x + 2, y + 4, 8, 15, 'V')
    for x, y in spots:
        c.put(x, y, '..g.. .ggg. ggggg ggggg gg.gg')
        c.line(x + 2, y + 2, x + 2, y + 5, 'V')
    return c


def trellis(c):
    c.line(3, 1, 3, 15, 'k')
    c.line(12, 1, 12, 15, 'k')
    for y in (3, 9):
        c.line(1, y, 14, y, 'k')


def grape(g):
    c = Grid(g=(104, 158, 62), r=(122, 58, 142), k=(150, 108, 70))
    trellis(c)
    c.line(7, 15, 7, 8 if g == 2 else 2, 'K')
    for x, y, f in [(3, 8, 0), (8, 8, 1), (4, 4, 0), (9, 3, 1), (1, 1, 0), (10, 0, 1), (5, 0, 0)][:2 * g - 1]:
        c.put(x, y, 'g.gg ggggg ggggg .ggg ..g', f)
    if g >= 3:
        for x, y in ((1, 5), (6, 7), (10, 5)):
            c.put(x, y, 'rrrr rrrr rrrr .rr. .rr. ..r.' if g == 4 else '.gg. gggg .gg. ..g.')
            if g == 4:
                c.dot(x + 1, y + 1, 'P')
                c.dot(x + 2, y + 3, 'P')
    return c


def vanilla(g):
    c = Grid(g=(78, 148, 66), r=(108, 74, 40), k=(150, 108, 70), a=(244, 234, 170))
    c.line(8, 0, 8, 15, 'k')
    c.line(7, 0, 7, 15, 'k')
    for i, (x, y, f) in enumerate([(2, 11, 0), (9, 9, 1), (2, 7, 0), (9, 5, 1), (2, 3, 0), (9, 1, 1)][:g + 2]):
        c.put(x, y, '.gggg ggggg .ggg.', f)
    if g == 3:
        for x, y in ((3, 5), (10, 7), (4, 1)):
            c.put(x, y, 'a.a .Y. a.a')
    if g == 4:
        for x, y in ((3, 6), (5, 6), (10, 8), (12, 8), (3, 0)):
            c.line(x, y, x, y + 6, 'r')
            c.dot(x, y + 1, 'k')
    return c


def cucumber(g):
    c = Grid(g=(128, 186, 84), r=(38, 106, 48), H=(150, 204, 110))
    c.line(4, 1, 4, 15, 'k')
    c.line(11, 1, 11, 15, 'k')
    c.line(3, 4, 12, 4, 'k')
    for x, y, f in [(1, 11, 0), (10, 10, 1), (5, 8, 0), (1, 6, 0), (10, 5, 1), (6, 2, 0), (1, 1, 0), (10, 1, 1)][:2 * g]:
        c.put(x, y, '.ggg ggggg ggggg ..g.', f)
    if g == 3:
        for x, y in ((3, 9), (10, 8), (7, 5)):
            c.put(x, y, STAR)
    if g == 4:
        for x, y in ((2, 8), (7, 5), (11, 7)):
            c.put(x, y, '.r. rrr rrr rrr rrr rrr .r.')
            c.line(x + 1, y + 2, x + 1, y + 4, 'H')
    return c


def bell_pepper(g):
    c = Grid(g=(70, 146, 62), r=(228, 60, 40), y=(248, 184, 44))
    c.line(8, 15, 8, {2: 8, 3: 5, 4: 4}[g], 'K')
    c.line(8, 12, 4, 8, 'K')
    c.line(8, 12, 12, 8, 'K')
    for x, y, f in [(2, 6, 0), (10, 6, 1), (6, 4, 0), (4, 9, 0), (9, 9, 1), (3, 3, 0), (9, 2, 1), (6, 1, 0)][:2 * g]:
        c.put(x, y, '.ggg gggg ggg.', f)
    if g == 3:
        for x, y in ((2, 9), (11, 9), (7, 6)):
            c.put(x, y, '.W. WYW .W.')
    if g == 4:
        for x, y, m in ((1, 9, 'r'), (6, 7, 'y'), (11, 9, 'r')):
            c.put(x, y, '.G.. mmmm mmmm mmmm mmmm .mm.', swap={'m': m})
            c.dot(x + 1, y + 2, 'W')
    return c


def eggplant(g):
    c = Grid(g=(98, 142, 84), r=(104, 52, 128), H=(188, 132, 206))
    c.line(8, 15, 8, {2: 7, 3: 4, 4: 3}[g], 'P')
    c.line(8, 11, 4, 7, 'P')
    c.line(8, 11, 12, 7, 'P')
    for x, y, f in [(1, 6, 0), (10, 6, 1), (5, 4, 0), (1, 10, 0), (10, 10, 1), (3, 1, 0), (9, 1, 1), (6, 2, 0)][:2 * g]:
        c.put(x, y, '.ggg. ggggg ggggg .gg..', f)
    c.colors['P'] = (120, 84, 110)
    if g == 3:
        for x, y in ((3, 9), (11, 8), (7, 6)):
            c.put(x, y, '.H. HYH .H.')
    if g == 4:
        for x, y in ((2, 7), (7, 8), (12, 7)):
            c.put(x, y, 'GG. rrr rrr rrr rrr rrr .r.')
            c.line(x, y + 2, x, y + 3, 'H')
    return c


def zucchini(g):
    c = Grid(g=(104, 170, 80), r=(40, 98, 44), H=(152, 200, 104), o=(250, 168, 40))
    leaf = '..ggg. .ggggg gggggg .gggg. ..g...'
    for x, y, f in [(1, 8, 0), (9, 8, 1), (5, 5, 0), (0, 3, 0)][:min(g + 1, 4)] if g < 4 else [(0, 4, 0), (10, 4, 1), (5, 1, 0)]:
        c.line(x + 3, y + 4, 8, 15, 'G')
        c.put(x, y, leaf, f)
    if g == 3:
        for x, y in ((3, 11), (10, 11)):
            c.put(x, y, 'o.o ooo .o.')
    if g == 4:
        for x, y, f in ((0, 11, 0), (8, 10, 1)):
            c.put(x, y, 'rr..... rrrr... .rrrrr. ..rrrrr ....rr.', f)
            c.line(x + (5 if f else 2), y + 1, x + (3 if f else 4), y + 2, 'H')
        c.put(7, 7, 'o.o ooo .o.')
    return c


def coffee(g):
    c = Grid(g=(42, 112, 56), r=(204, 40, 40))
    c.line(8, 15, 8, 0, 'K')
    for y, f in ((12, 0), (12, 1), (7, 0), (7, 1), (2, 0), (2, 1)):
        if g > 2 or y > 2:
            c.put(8 if f else 2, y - 1, '..gggg ggggg. .ggg..', f)
    if g >= 3:
        for x, y in ((5, 10), (10, 10), (4, 5), (11, 5), (6, 5)):
            c.put(x, y, 'rr rr' if g == 4 else 'W. .W')
    return c


def coffee_top(g):
    c = Grid(g=(42, 112, 56), r=(204, 40, 40))
    top = {2: 10, 3: 4, 4: 3}[g]
    c.line(8, 15, 8, top, 'K')
    for y in range(12, top - 1, -4):
        for f in (0, 1):
            c.put(8 if f else 2, y, '..gggg ggggg. .ggg..', f)
    c.put(6, top - 2, '.ggg. ggggg .ggg.')
    if g >= 3:
        for x, y in ((5, 14), (10, 14), (4, 10), (11, 10), (6, 6)):
            c.put(x, y, 'rr rr' if g == 4 else 'W. .W')
    return c


def tea(g):
    c = Grid(g=(60, 128, 58), a=(158, 214, 92))
    top = {2: 9, 3: 5, 4: 4}[g]
    c.line(5, 15, 5, 12, 'K')
    c.line(10, 15, 10, 12, 'K')
    for y in range(12, top - 1, -1):
        pad = 1 + (y == top) * 2 + (y == 12)
        c.line(pad, y, 15 - pad, y, 'g')
    for x, y in ((3, 11), (7, 10), (11, 11), (5, 8), (9, 7), (12, 8), (3, 7)):
        if y >= top:
            c.put(x, y, 'GG .G')
    if g >= 3:
        for x in (2, 6, 10) if g == 3 else (1, 4, 7, 10, 13):
            c.put(x, top - 2, 'a.a .a.' if g == 3 else 'a.a aaa .a.')
    if g == 4:
        for x, y in ((2, 8), (8, 9), (12, 9)):
            c.put(x, y, 'a.a .a.')
    return c


def pineapple(g):
    c = Grid(g=(82, 146, 96), r=(236, 170, 44), H=(168, 104, 28))
    tops = [(7, 1, 7), (8, 14, 7), (7, 0, 11), (8, 15, 11), (7, 4, 5), (8, 11, 5)] if g > 2 else [(7, 3, 9), (8, 12, 9), (7, 1, 12), (8, 14, 12), (7, 6, 7)]
    for x, x1, y1 in tops:
        c.line(x, 15, x1, y1, 'g')
        c.line(x, 14, x1, y1 + 1, 'g')
    if g == 3:
        c.put(5, 6, '..gg.. .gggg. .PgPg. .gPgP. .PgPg. ..gg..')
        c.colors['P'] = (214, 90, 110)
    if g == 4:
        c.put(4, 0, '.g..g..g .gg.gg.g ..gggggg ...gggg.')
        c.put(4, 4, '.rrrrrr. rrrrrrrr rrrrrrrr rrrrrrrr rrrrrrrr rrrrrrrr rrrrrrrr .rrrrrr.')
        for y in range(4, 12):
            for x in range(4 + y % 2, 12, 3):
                if (x, y) in c.px and c.px[x, y] == 'r':
                    c.dot(x, y, 'H')
    return c


def cumin(g):
    c = Grid(g=(122, 170, 96), r=(176, 130, 62))
    top = {2: 7, 3: 4, 4: 3}[g]
    for x, x1, y1 in [(7, 7, top), (8, 12, top + 2), (7, 3, top + 2), (8, 14, top + 6), (7, 1, top + 6)][:g + 1]:
        c.line(x, 15, x1, y1, 'g')
        c.put(x1 - 1, y1 + 4, 'g.g .g.')
        c.put(x1 - 2, y1 - 1, {2: '..g.. .g.g.', 3: 'P.P.P .PPP.', 4: 'r.r.r rrrrr .r.r.'}[g])
    return c


def ginger(g):
    c = Grid(g=(92, 166, 76), r=(222, 178, 110), a=(240, 122, 92))
    top = {2: 5, 3: 2, 4: 2}[g]
    for x, h in ((7, top), (3, top + 4), (12, top + 3))[:g]:
        c.line(x, 15, x, h, 'g')
        for i, y in enumerate(range(h, 13, 3)):
            c.put(x - 3 if i % 2 else x + 1, y, '..g .gg gg.' if not i % 2 else 'g.. gg. .gg')
    if g >= 3:
        c.put(4, 13, '.rrrrr. rrrrrrrr' if g == 3 else '')
    if g == 4:
        c.put(1, 11, '..rr...rr.... .rrrrrrrrr.rr rrrrrrrrrrrrr .rrrr.rrrrrr.')
        c.put(5, 10, '.rr. rrrr')
        c.dot(4, 12, 'K')
        c.dot(9, 13, 'K')
    return c


def soybean(g):
    c = Grid(g=(74, 144, 62), r=(222, 196, 104))
    c.line(8, 15, 8, {2: 7, 3: 3, 4: 3}[g], 'g')
    for x, y, f in [(2, 9, 0), (9, 9, 1), (3, 5, 0), (9, 5, 1), (5, 2, 0), (8, 1, 1), (1, 6, 0), (11, 7, 1)][:2 * g]:
        c.put(x, y, '.gg.. gggg. ggggg .gg..', f)
    if g == 3:
        for x, y in ((6, 8), (9, 5), (7, 11)):
            c.put(x, y, '.P PW')
    if g == 4:
        for x, y, f in ((4, 8, 0), (9, 10, 1), (6, 4, 0), (10, 4, 1), (5, 12, 0)):
            c.put(x, y, 'rr. rrr .rr ..r', f)
    return c


def shiitake(g):
    """En un tronco: sin tierra que lo tape, llega hasta abajo."""
    c = Grid(r=(150, 94, 54), w=(238, 222, 194), H=(214, 166, 116))
    caps = {1: [(7, 13, 1)], 2: [(3, 12, 1), (9, 11, 2)], 3: [(1, 11, 2), (8, 8, 3), (12, 13, 1)], 4: [(0, 10, 3), (7, 5, 4), (11, 11, 2), (4, 13, 1)]}[g]
    for x, y, n in caps:
        width = 2 * n + 1
        c.put(x + n - (n > 2), y + n - 1, ' '.join(['w' * (1 + 2 * (n > 2))] * (16 - y - n + 1)))
        for i in range(n):
            c.line(x + n - 1 - i, y + i, x + width - n + i, y + i, 'r')
        c.line(x + 1, y + n - 1, x + width - 2, y + n - 1, 'r')
        for i in range(0, width, 3):
            c.dot(x + i + (n > 2), y + n - 1 - (i % 2 and n > 1), 'H')
    return c


def moon_lotus(g):
    """Las doce filas de arriba son la flor; las de abajo, la hoja de perfil, que solo se ve en el icono: en el mundo va tumbada."""
    c = Grid(g=(56, 110, 130), a=(150, 176, 244), w=(222, 232, 255))
    width = {1: 6, 2: 10, 3: 14, 4: 16}[g]
    c.line(8 - width // 2, 13, 7 + width // 2, 13, 'g')
    c.line(9 - width // 2, 14, 6 + width // 2, 14, 'g')
    if g == 3:
        c.line(8, 11, 8, 9, 'G')
        c.put(6, 4, '..a.. .aaa. .awa. aawaa .aaa.')
    if g == 4:
        c.put(1, 3, '......ww...... .aa..wwww..aa. .aaa.wwww.aaa. aaaa.wwww.aaaa .aaaawwwwaaaa. ..aaaaYYaaaa.. ..aaaaYYaaaa.. ...aaaaaaaa... .....aaaa.....')
    return c


def ember_root(g):
    c = Grid(g=(120, 58, 58), r=(212, 84, 36), o=(255, 186, 70))
    top = {1: 11, 2: 8, 3: 5, 4: 3}[g]
    for x, x1, y1 in [(7, 7, top), (8, 12, top + 3), (7, 3, top + 2), (8, 14, top + 6), (6, 1, top + 6)][:g + 1]:
        c.line(x, 15, x1, min(y1, 14), 'g')
        c.put(x1 - 1, min(y1, 14) - 2, '.o. oro' if g == 4 else '.r. rgr' if g > 1 else '.r.')
    if g >= 3:
        c.put(4, 12, '..rrrr.. .rrrrrr. .rrrrrr. ..rrrr..' if g == 3 else '')
    if g == 4:
        c.put(3, 9, '...rrrr... .rrrrrrrr. rrrrrrrrrr rrrrrrrrrr rrrrrrrrrr .rrrrrrrr. ...rrrr...')
        for a in ((5, 11, 7, 13), (7, 13, 9, 11), (9, 11, 11, 13), (6, 10, 7, 9)):
            c.line(*a, 'O')
    c.colors['O'] = (255, 214, 96)
    return c


def orange_fruit(ripe):
    c = Grid(y=(250, 146, 34) if ripe else (128, 170, 60))
    c.line(8, 0, 8, 2, 'K')
    c.put(9, 0, '.gg ggg gg.')
    c.put(4, 3, '..yyyy.. .yyyyyy. yyyyyyyy yyyyyyyy yyyyyyyy yyyyyyyy .yyyyyy. ..yyyy..' if ripe else '........ ..yyyy.. .yyyyyy. .yyyyyy. .yyyyyy. ..yyyy..')
    if ripe:
        c.put(6, 5, 'WW W.')
    return c


def apple_fruit(ripe):
    c = Grid(y=(252, 204, 62) if ripe else (150, 180, 72), R=(236, 120, 60))
    c.line(8, 0, 8, 4, 'K')
    c.put(9, 0, '.gg ggg gg.')
    c.put(4, 3, '.yy..yy. yyyyyyyy yyyyyyyy yyyyyyyy yyyyyyyy .yyyyyy. .yyyyyy. ..y..y..' if ripe else '........ ..y..y.. .yyyyyy. .yyyyyy. .yyyyyy. ..yyyy..')
    if ripe:
        c.put(9, 6, '.R RR RR R.')
        c.put(5, 5, 'WW W.')
    return c


def avocado_fruit(ripe):
    c = Grid(y=(58, 84, 46) if ripe else (128, 176, 72), H=(136, 170, 92))
    c.line(8, 0, 8, 3, 'K')
    c.put(9, 0, '.gg ggg gg.')
    c.put(5, 2, '..yy.. ..yy.. .yyyy. .yyyy. yyyyyy yyyyyy yyyyyy yyyyyy .yyyy.' if ripe else '...... ..yy.. ..yy.. .yyyy. .yyyy. .yyyy. ..yy..')
    if ripe:
        c.put(6, 6, '.H H.')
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

NEW = dict(rice=rice, cabbage=cabbage, grape=grape, lettuce=lettuce, cucumber=cucumber, bell_pepper=bell_pepper, coffee=coffee, tea=tea,
           pineapple=pineapple, zucchini=zucchini, spinach=spinach, eggplant=eggplant, vanilla=vanilla, cumin=cumin, ginger=ginger,
           shiitake=shiitake, moon_lotus=moon_lotus, ember_root=ember_root, oat=oat, soybean=soybean)
NEW_FRUITS = dict(orange=orange_fruit, apple_tree=apple_fruit, avocado=avocado_fruit)
# Pequeña se parece a otra: usa su dibujo, que los estados no dan para todas.
SHARED = {'rice_1': 'onion_1', 'oat_1': 'onion_1', 'cabbage_1': 'strawberry_1', 'lettuce_1': 'strawberry_1', 'spinach_1': 'strawberry_1',
          'grape_1': 'bean_1', 'cucumber_1': 'bean_1', 'bell_pepper_1': 'chili_1', 'eggplant_1': 'chili_1', 'coffee_1': 'basil_1', 'tea_1': 'basil_1',
          'pineapple_1': 'garlic_1', 'zucchini_1': 'strawberry_1', 'vanilla_1': 'peppercorn_1', 'cumin_1': 'cilantro_1', 'ginger_1': 'corn_1',
          'soybean_1': 'basil_1', 'lettuce_2': 'cabbage_2', 'bell_pepper_2': 'chili_2', 'cumin_2': 'cilantro_2',
          'shiitake_0': 'shiitake_1', 'moon_lotus_0': 'moon_lotus_1', 'ember_root_0': 'ember_root_1',
          'orange_young': 'lemon_young', 'avocado_young': 'cinnamon_young'}
# Los seis últimos del hilo son para la fruta: colgada sobre una alfombra de verdad, la alfombra la tomaría por su mitad de arriba.
LOOKS.update({f'{k}_{e}': (NEW_FRUITS[k], e == 'ripe') for k in NEW_FRUITS for e in ('ripe', 'fruit')})
# Y desde aquí, la alfombra de musgo pálido. También en orden fijo.
LOOKS.update({f'{k}_{g}': (NEW[k], g) for g in (4, 3) for k in NEW})
LOOKS.update({f'coffee_{g}_top': (coffee_top, g) for g in (4, 3, 2)})
LOOKS.update({f'{k}_{g}': (NEW[k], g) for g in (2, 1) for k in NEW if f'{k}_{g}' not in SHARED})
LOOKS['apple_tree_young'] = (young((104, 164, 62), (124, 92, 66), ROUND), 0)
ROWS = ('sprout_thin', 'onion', 'garlic', 'cilantro', 'oregano', 'cumin', 'oat')  # cuatro planos, como el trigo; los demás, en cruz


def state(n):
    """El estado del hilo número n: siempre desarmado, que el juego no deja puesto en uno normal."""
    bits = dict(zip(('east', 'north', 'powered', 'south', 'west'), ((n >> b) & 1 for b in range(5))))
    bits.update(attached=n >> 5, disarmed=1)
    return ','.join(f'{k}={"true" if bits[k] else "false"}' for k in sorted(bits))


SIDES = ('east', 'north', 'south', 'west')
# Los estados de la mitad de arriba con algún lado levantado del todo, que el juego nunca pone. Primero los de más lados: se pulsan mejor.
CARPETS = sorted((c for c in product(('none', 'low', 'tall'), repeat=4) if 'tall' in c), key=lambda c: (c.count('none'), -c.count('tall'), c))


def carpet(n):
    return dict(zip(SIDES, CARPETS[n]))


def carpet_blockstate(vanilla, looks):
    """El del juego, sin que toque nuestros estados, y los nuestros."""
    out = []
    for part in vanilla:
        when = part['when']
        if when.get('bottom'):
            out.append(part)
            continue
        (side, height), = when.items()
        cases = [{'bottom': 'true', side: height}]
        if height == 'low':
            cases.append({'bottom': 'false', **{s: 'none|low' for s in SIDES}, side: height})
        out += [{'when': case, 'apply': part['apply']} for case in cases]
    out += [{'when': {'bottom': 'false', **carpet(n)}, 'apply': {'model': f'{NS}:crop/{look}'}} for n, look in enumerate(looks)]
    return {'multipart': out}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + '\n', encoding='utf-8', newline='\n')


def plane(axis):
    """Un plano de la cruz, un píxel hundido: la tierra labrada es más baja que un bloque."""
    a, b, faces = ([0.8, -1, 8], [15.2, 15, 8], ('north', 'south')) if axis == 'z' else ([8, -1, 0.8], [8, 15, 15.2], ('west', 'east'))
    return {'from': a, 'to': b, 'shade': False, 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45, 'rescale': True},
            'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '#cross'} for f in faces}}


def standing(planes, low, glow=0):
    """Los planos de una planta, desde esa altura."""
    out = []
    for p in planes:
        p = json.loads(json.dumps(p))
        p['from'][1], p['to'][1] = low, low + p['to'][1] - p['from'][1]
        if glow:
            p['light_emission'] = glow
        out.append(p)
    return {'ambientocclusion': False, 'textures': {'particle': '#cross'}, 'elements': out}


def rows():
    """Cuatro planos, como el trigo."""
    out = []
    for at in (4, 12):
        for a, b, faces in (([at, 0, 0], [at, 16, 16], ('west', 'east')), ([0, 0, at], [16, 16, at], ('north', 'south'))):
            out.append({'from': a, 'to': b, 'shade': False, 'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '#cross'} for f in faces}})
    return out


def lotus(g):
    """La hoja tumbada sobre el agua y, encima, la flor."""
    r = {1: 3, 2: 5, 3: 7, 4: 8}[g]
    face = {'uv': [0, 0, 16, 16], 'texture': '#pad'}
    pad = {'from': [8 - r, -1.6, 8 - r], 'to': [8 + r, -1.6, 8 + r], 'shade': False, 'faces': {'up': face, 'down': face}}
    flower = standing([plane('z'), plane('x')], -1.6, 9)['elements'] if g > 2 else []
    for p in flower:
        p['to'][1] = p['from'][1] + 12
        for f in p['faces'].values():
            f['uv'] = [0, 0, 16, 12]
    return {'ambientocclusion': False, 'textures': {'particle': '#pad', 'pad': f'{NS}:block/crop/moon_lotus_pad'}, 'elements': [pad, *flower]}


def lotus_pad():
    c = Grid(g=(56, 110, 130), V=(104, 164, 184))
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            if dx * dx + dy * dy < 62 and not (dy < 0 and abs(dx) < -dy * 0.35):
                c.dot(x, y, 'g')
    for x, y in ((2, 11), (13, 11), (1, 6), (14, 6), (8, 15)):
        c.line(8, 8, x, y, 'V')
    return c


# Los que no salen de la tierra labrada: dónde empiezan y si brillan.
BASE = {'shiitake': (0, 0), 'ember_root': (0, 8)}


def model(look):
    crop = look.rsplit('_', 1)[0]
    art = f'{NS}:block/crop/{look}'
    if crop == 'moon_lotus':
        data = lotus(int(look[-1]))
        data['textures']['cross'] = art
        return data
    if crop == 'rice':
        return {'parent': f'{NS}:crop/paddy', 'textures': {'cross': art}}
    if crop in BASE:
        return {'parent': f'{NS}:crop/{crop}', 'textures': {'cross': art}}
    if look.startswith(ROWS):
        return {'parent': 'minecraft:block/crop', 'textures': {'crop': art}}
    return {'parent': 'minecraft:block/cross' if look.endswith(('_ripe', '_fruit')) else f'{NS}:crop/cross', 'textures': {'cross': art}}


def main(jar):
    own = ASSETS / NS
    write_json(own / 'models/crop/paddy.json', standing(rows(), -3))
    for crop, (low, glow) in BASE.items():
        write_json(own / f'models/crop/{crop}.json', standing([plane('z'), plane('x')], low, glow))
    (own / 'textures/block/crop').mkdir(parents=True, exist_ok=True)
    lotus_pad().image().save(own / 'textures/block/crop/moon_lotus_pad.png')
    write_json(own / 'models/crop/cross.json', {'ambientocclusion': False, 'textures': {'particle': '#cross'},
                                                'elements': [plane('z'), plane('x')]})
    states, images = {}, {}
    for n, (look, (paint, g)) in enumerate(LOOKS.items()):
        images[look] = paint(g).image()
        path = own / f'textures/block/crop/{look}.png'
        path.parent.mkdir(parents=True, exist_ok=True)
        images[look].save(path)
        write_json(own / f'models/crop/{look}.json', model(look))
        write_json(own / f'items/crop/{look}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:crop/{look}'}})
        write_json(own / f'models/crop/icon/{look}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:block/crop/{look}'}})
        write_json(own / f'items/crop/icon/{look}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:crop/icon/{look}'}})
        states[look] = state(n) if n < 64 else f'pale_moss_carpet[bottom=false,{",".join(f"{k}={v}" for k, v in carpet(n - 64).items())}]'
    for look, other in SHARED.items():
        states[look] = states[other]
        for kind in ('', 'icon/'):
            write_json(own / f'items/crop/{kind}{look}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:crop/{kind}{other}'}})
    vanilla = json.loads(zipfile.ZipFile(jar).read('assets/minecraft/blockstates/tripwire.json'))['variants']
    variants = {}
    for values in product(('false', 'true'), repeat=7):
        s = dict(zip(('attached', 'disarmed', 'east', 'north', 'powered', 'south', 'west'), values))
        key = ','.join(f'{k}={v}' for k, v in s.items())
        variants[key] = next(m for k, m in vanilla.items() if all(s[p.split('=')[0]] == p.split('=')[1] for p in k.split(',')))
    variants.update({key: {'model': f'{NS}:crop/{look}'} for look, key in states.items() if '[' not in key and look not in SHARED})
    write_json(ASSETS / 'minecraft/blockstates/tripwire.json', {'variants': variants})
    moss = json.loads(zipfile.ZipFile(jar).read('assets/minecraft/blockstates/pale_moss_carpet.json'))['multipart']
    write_json(ASSETS / 'minecraft/blockstates/pale_moss_carpet.json', carpet_blockstate(moss, list(LOOKS)[64:]))
    write_json(RES / 'crop_states.json', states)
    sheet(images).save(ART / 'cultivos.png')
    print(len(LOOKS), 'dibujos;', 64 + len(CARPETS) - len(LOOKS), 'estados libres')


def sheet(images, scale=6):
    """Por filas: cada cultivo con sus etapas, sobre tierra y cielo."""
    cell = 16 * scale + 8
    rows = [[f'{"sprout_thin" if k in ROWS or k == "corn" else "sprout_broad"}', *(f'{k}_{g}' for g in (1, 2, 3, 4))] for k in PLANTS]
    rows += [['sprout_broad', f'{k}_young', f'{k}_fruit', f'{k}_ripe'] for k in FRUITS] + [['corn_2_top', 'corn_3_top', 'corn_4_top']]
    rows += [[f'{k}_{g}' for g in range(5) if f'{k}_{g}' in {**LOOKS, **SHARED}] for k in NEW] + [['coffee_2_top', 'coffee_3_top', 'coffee_4_top']]
    rows += [[f'{k}_young', f'{k}_fruit', f'{k}_ripe'] for k in NEW_FRUITS]
    half = (len(rows) + 1) // 2
    im = Image.new('RGBA', (10 * cell + 20, half * (cell + 14)), (150, 196, 230, 255))
    d = ImageDraw.Draw(im)
    for r, looks in enumerate(rows):
        x0, y = r // half * (5 * cell + 20), r % half * (cell + 14)
        d.rectangle([x0, y + 16 * scale - 2, x0 + 5 * cell, y + cell + 12], fill=(112, 76, 48))
        for i, look in enumerate(looks):
            im.alpha_composite(images[SHARED.get(look, look)].resize((16 * scale,) * 2, Image.NEAREST), (x0 + i * cell + 4, y))
            d.text((x0 + i * cell + 6, y + 16 * scale), look, fill=(255, 240, 210))
    return im


if __name__ == '__main__':
    main(sys.argv[1])
