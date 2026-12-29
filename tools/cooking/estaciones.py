"""Las estaciones de RPGRoll-Cooking como modelos de bloque, apagadas (<id>) y en marcha (<id>_on).

El bloque de verdad es una rejilla de cobre y el modelo va encima en un ItemDisplay, así que cada uno tapa el cubo entero; lo que
sobresale va por arriba. Todas comparten una textura de losetas de 16 px (textures/item/station.png), menos las que se mueven
solas (llamas, agua...), que llevan la suya con sus fotogramas (station_<loseta>.png). La pieza que mueve el servidor mientras
cocina va aparte, en <id>_part: la mueve StationMotion.java.

Desde la raíz del repo:

    python tools/cooking/estaciones.py            escribe textura, modelos e items en cooking/src/main/resources
    python tools/cooking/estaciones.py --lamina   compone docs/cooking/arte/estaciones.png
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
from iconos import ART, INK, NS, OUT, mix, write_json  # noqa: E402

GRID = 8  # losetas por lado
SIZE = GRID * 16
TILES = {}
ANIMATED = {}  # loseta → (fotogramas, ticks por fotograma)
SAGE, CREAM, RED = (150, 182, 146), (246, 236, 208), (204, 62, 54)
WOOD, DARK = (178, 124, 74), (110, 70, 42)
IRON, COPPER, BRICK, STONE = (96, 98, 110), (206, 122, 72), (176, 88, 62), (150, 148, 146)
FIRE, GLOW, WATER = (246, 132, 48), (255, 224, 120), (74, 140, 214)


def tile(name):
    def add(paint):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
        paint(ImageDraw.Draw(im))
        TILES[name] = im
        return paint
    return add


def flat(d, color, seed, amount=0.1, box=(0, 0, 15, 15)):
    """Color con un grano leve."""
    rnd = random.Random(seed)
    for x in range(box[0], box[2] + 1):
        for y in range(box[1], box[3] + 1):
            d.point((x, y), fill=mix(color, INK if rnd.random() < 0.5 else (255, 255, 255), rnd.random() * amount))


def rim(d, box, light, dark):
    x0, y0, x1, y1 = box
    d.line([(x0, y0), (x1, y0)], fill=light)
    d.line([(x0, y0), (x0, y1)], fill=light)
    d.line([(x0, y1), (x1, y1)], fill=dark)
    d.line([(x1, y0), (x1, y1)], fill=dark)


def material(name, color, amount=0.1, lines=None):
    @tile(name)
    def _(d):
        flat(d, color, name, amount)
        if lines == 'planks':
            for y in (3, 7, 11, 15):
                d.line([(0, y), (15, y)], fill=mix(color, INK, 0.4))
            for x, y in ((5, 0), (12, 4), (3, 8), (10, 12)):
                d.line([(x, y), (x, y + 2)], fill=mix(color, INK, 0.4))
        if lines == 'bricks':
            bricks(d, (0, 0, 15, 15), color)


def bricks(d, box, color=BRICK):
    x0, y0, x1, y1 = box
    flat(d, color, 'bricks', 0.14, box)
    for k, y in enumerate(range(y0 + 3, y1 + 1, 4)):
        d.line([(x0, y), (x1, y)], fill=mix(color, INK, 0.45))
        for x in range(x0 + (k % 2) * 4, x1 + 1, 8):
            d.line([(x, y - 3), (x, y)], fill=mix(color, INK, 0.45))


def cabinet(d, name, door=True):
    """Mueble verde salvia con zócalo y encimera; la cara de casi todas las estaciones de trabajo."""
    flat(d, SAGE, name, 0.06)
    d.rectangle([0, 0, 15, 2], fill=WOOD)
    d.line([(0, 0), (15, 0)], fill=mix(WOOD, (255, 255, 255), 0.35))
    d.line([(0, 2), (15, 2)], fill=DARK)
    d.rectangle([0, 14, 15, 15], fill=DARK)
    if door:
        for x0, x1 in ((1, 7), (8, 14)):
            rim(d, (x0, 4, x1, 12), mix(SAGE, (255, 255, 255), 0.45), mix(SAGE, INK, 0.45))
        d.point([(6, 8), (9, 8)], fill=GLOW)


def flames(d, y, xs):
    for x, h in xs:
        d.polygon([(x - 2, y), (x, y - h), (x + 2, y)], fill=FIRE)
        d.line([(x, y - h // 2), (x, y)], fill=GLOW)


def animated(name, frames, ticks):
    """Loseta con fotogramas: paint(dibujo, n) pinta cada uno, y el último enlaza con el primero."""
    def add(paint):
        images = []
        for n in range(frames):
            im = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
            paint(ImageDraw.Draw(im), n)
            images.append(im)
        TILES[name], ANIMATED[name] = images[0], (images, ticks)
        return paint
    return add


def liquid(d, n, color, light, amount):
    """Ondas que avanzan y se repiten a los 8 fotogramas."""
    t = n / 8 * 2 * math.pi
    for x in range(16):
        for y in range(16):
            a, b = x / 16 * 2 * math.pi, y / 16 * 2 * math.pi
            v = math.sin(a + 2 * b + t) + math.sin(2 * a - b - t) + 0.6 * math.sin(3 * b + a + 2 * t)
            d.point((x, y), fill=mix(color, light if v > 0 else INK, min(1, abs(v) / 2.6) * amount))


def flicker(xs, n):
    """Las mismas llamas con otra altura en cada fotograma, cada una a su ritmo."""
    return [(x, max(2, h + round(1.6 * math.sin(2 * math.pi * (n / 8 + k * 0.37)) - (n + k) % 2 * 0.8))) for k, (x, h) in enumerate(xs)]


for _name, _color, _amount, _lines in (
        ('wood', WOOD, 0.12, 'planks'), ('dark', DARK, 0.12, 'planks'), ('iron', IRON, 0.1, None), ('copper', COPPER, 0.12, None),
        ('brick', BRICK, 0.12, 'bricks'), ('stone', STONE, 0.18, None), ('enamel', CREAM, 0.04, None), ('red', RED, 0.08, None),
        ('dough', (244, 222, 172), 0.08, None), ('green', (96, 164, 74), 0.25, None),
        ('steel', (196, 204, 216), 0.1, None), ('coal', (52, 46, 50), 0.25, None),
        ('leather', (150, 92, 54), 0.12, None), ('salt', (244, 246, 250), 0.06, None)):
    material(_name, _color, _amount, _lines)


@animated('water', 8, 4)
def _(d, n):
    liquid(d, n, WATER, (214, 238, 255), 0.45)


@animated('soup', 8, 4)
def _(d, n):
    liquid(d, n, (226, 104, 48), GLOW, 0.3)
    for k, (x, y) in enumerate(((3, 4), (11, 2), (7, 9), (13, 12), (3, 13))):  # burbujas: crecen y revientan
        age = (n + k * 3) % 8
        if age < 4:
            q = 1 if age else 0
            d.ellipse([x - q, y - q, x + q, y + q], fill=(250, 176, 104))
        elif age == 4:
            d.ellipse([x - 2, y - 2, x + 2, y + 2], outline=(250, 176, 104))


def coals(d, n, base, count, seed):
    """Brasas que laten cada una por su lado."""
    flat(d, base, 'ember', 0.2)
    rnd = random.Random(seed)
    for _ in range(count):
        at, phase = (rnd.randrange(16), rnd.randrange(16)), rnd.random()
        heat = 0.5 + 0.5 * math.sin(2 * math.pi * (n / 8 + phase))
        d.point(at, fill=mix((190, 56, 34), GLOW, heat))


@animated('ember', 8, 5)
def _(d, n):
    coals(d, n, (92, 40, 34), 40, 3)


@tile('grate')
def _(d):
    flat(d, (44, 38, 42), 'grate')
    for x in range(1, 16, 3):
        d.line([(x, 0), (x, 15)], fill=(140, 142, 154))
    d.rectangle([0, 0, 15, 15], outline=IRON)


@animated('grate_on', 8, 5)
def _(d, n):
    coals(d, n, (200, 70, 36), 70, 5)
    for x in range(1, 16, 3):
        d.line([(x, 0), (x, 15)], fill=(120, 80, 80))
    d.rectangle([0, 0, 15, 15], outline=IRON)


@tile('cloth')
def _(d):
    for x in range(16):
        for y in range(16):
            d.point((x, y), fill=((252, 244, 230), (234, 146, 134), RED)[x // 2 % 2 + y // 2 % 2])


@tile('cabinet')
def _(d):
    cabinet(d, 'cabinet')


@tile('cabinet_side')
def _(d):
    cabinet(d, 'cabinet_side', False)
    for x in (4, 8, 12):
        d.line([(x, 3), (x, 13)], fill=mix(SAGE, INK, 0.3))


@tile('drawers')
def _(d):
    cabinet(d, 'drawers', False)
    for y in (4, 9):
        rim(d, (1, y, 14, y + 4), mix(SAGE, (255, 255, 255), 0.45), mix(SAGE, INK, 0.45))
        d.line([(6, y + 2), (9, y + 2)], fill=GLOW)


@tile('towel')
def _(d):
    cabinet(d, 'towel')
    d.rectangle([4, 3, 11, 10], fill=(252, 244, 230))
    for y in (4, 7):
        d.line([(4, y), (11, y)], fill=RED)
    for x in (6, 9):
        d.line([(x, 3), (x, 10)], fill=(234, 146, 134))


def shelves(d, name, things):
    """Mueble abierto con dos baldas; things: (x, y de la base, ancho, alto, color)."""
    cabinet(d, name, False)
    d.rectangle([1, 3, 14, 13], fill=(66, 74, 60), outline=mix(SAGE, INK, 0.45))
    d.line([(2, 8), (13, 8)], fill=WOOD)
    for x, y, w, h, color in things:
        d.rectangle([x, y - h + 1, x + w - 1, y], fill=color)
        d.line([(x, y - h + 1), (x + w - 1, y - h + 1)], fill=mix(color, (255, 255, 255), 0.4))


@tile('vegetables')
def _(d):
    shelves(d, 'vegetables', ((2, 7, 3, 3, RED), (6, 7, 3, 2, (240, 132, 40)), (10, 7, 3, 3, (96, 164, 74)),
                              (3, 12, 4, 3, (244, 212, 130)), (9, 12, 4, 2, (150, 92, 160))))


@tile('bowls')
def _(d):
    shelves(d, 'bowls', ((2, 7, 5, 2, CREAM), (9, 7, 4, 3, (196, 204, 216)), (2, 12, 3, 4, (244, 222, 172)), (6, 12, 3, 4, COPPER),
                         (10, 12, 3, 3, CREAM)))


def stove(d, lit, n=0):
    bricks(d, (0, 0, 15, 15))
    d.rectangle([0, 0, 15, 1], fill=IRON)
    d.rectangle([3, 6, 12, 14], fill=(34, 22, 24), outline=(80, 40, 34))
    d.rectangle([4, 12, 11, 13], fill=DARK)
    if lit:
        flames(d, 13, flicker(((5, 5), (8, 6), (10, 5)), n))


def oven(d, lit, n=0):
    bricks(d, (0, 0, 15, 15))
    d.pieslice([2, 3, 13, 18], 180, 360, fill=(34, 22, 24), outline=(110, 104, 104))
    d.rectangle([2, 10, 13, 13], fill=(34, 22, 24))
    d.rectangle([1, 13, 14, 14], fill=STONE)
    if lit:
        flames(d, 12, flicker(((4, 4), (6, 5), (8, 7), (10, 5), (12, 4)), n))


def fridge(d, lit):
    flat(d, CREAM, 'fridge', 0.03)
    rim(d, (0, 0, 15, 15), (255, 255, 255), mix(CREAM, INK, 0.4))
    d.line([(1, 5), (14, 5)], fill=mix(CREAM, INK, 0.45))
    for y0, y1 in ((2, 3), (7, 11)):
        d.line([(12, y0), (12, y1)], fill=(120, 126, 140))
    d.rectangle([2, 2, 4, 3], fill=(96, 200, 250) if lit else (130, 134, 140))
    d.line([(1, 14), (14, 14)], fill=(120, 126, 140))


for _name, _paint in (('stove', stove), ('oven', oven), ('fridge', fridge)):
    tile(_name)(lambda d, p=_paint: p(d, False))
    if _name == 'fridge':
        tile('fridge_on')(lambda d: fridge(d, True))
    else:
        animated(_name + '_on', 8, 3)(lambda d, n, p=_paint: p(d, True, n))


@tile('fridge_side')
def _(d):
    flat(d, CREAM, 'fridge_side', 0.03)
    rim(d, (0, 0, 15, 15), (255, 255, 255), mix(CREAM, INK, 0.4))


@tile('stone_block')
def _(d):
    flat(d, STONE, 'stone_block', 0.16)
    rim(d, (0, 0, 15, 15), mix(STONE, (255, 255, 255), 0.35), mix(STONE, INK, 0.4))


@tile('stone_wheat')
def _(d):
    flat(d, STONE, 'stone_wheat', 0.16)
    rim(d, (0, 0, 15, 15), mix(STONE, (255, 255, 255), 0.35), mix(STONE, INK, 0.4))
    gold = (230, 184, 84)
    d.line([(8, 4), (8, 13)], fill=gold)
    for y in (4, 6, 8):
        d.point([(7, y), (6, y - 1), (9, y), (10, y - 1)], fill=gold)


@tile('basin')
def _(d):
    flat(d, STONE, 'basin', 0.16)
    rim(d, (0, 0, 15, 15), mix(STONE, (255, 255, 255), 0.35), mix(STONE, INK, 0.4))
    d.rectangle([5, 3, 10, 12], fill=mix(STONE, INK, 0.55))  # mirilla: agua arriba y la sal que ya cuajó abajo
    d.rectangle([6, 4, 9, 7], fill=WATER)
    d.line([(6, 4), (9, 4)], fill=(170, 216, 250))
    d.rectangle([6, 8, 9, 11], fill=(244, 246, 250))
    d.point([(7, 7), (9, 9), (6, 10)], fill=(206, 214, 226))


@tile('barrel')
def _(d):
    for x in range(16):
        d.line([(x, 0), (x, 15)], fill=mix(WOOD, INK, 0.12 if x % 4 else 0.4))
    for y in (2, 12):
        d.rectangle([0, y, 15, y + 1], fill=IRON)
        d.line([(0, y), (15, y)], fill=mix(IRON, (255, 255, 255), 0.3))


@tile('lattice')
def _(d):
    flat(d, (70, 46, 34), 'lattice')
    for k in range(-16, 16, 5):
        d.line([(k, 0), (k + 16, 16)], fill=WOOD)
        d.line([(k, 15), (k + 16, -1)], fill=mix(WOOD, INK, 0.25))
    d.rectangle([0, 0, 15, 15], outline=DARK)
    d.rectangle([1, 1, 14, 14], outline=WOOD)


def box(x0, y0, z0, x1, y1, z1, mat, up=None, north=None, glow=False):
    return dict(a=(x0, y0, z0), b=(x1, y1, z1), mat=mat, up=up or mat, north=north or mat, glow=glow)


def cube(side, front, top):
    return [box(0, 0, 0, 16, 16, 16, side, top, front)]


def vat(x0, z0, x1, z1, y0, y1, mat, fill, wall=1):
    """Recipiente abierto: cuatro paredes y su contenido algo por debajo del borde."""
    return [box(x0, y0, z0, x1, y1, z0 + wall, mat), box(x0, y0, z1 - wall, x1, y1, z1, mat),
            box(x0, y0, z0 + wall, x0 + wall, y1, z1 - wall, mat), box(x1 - wall, y0, z0 + wall, x1, y1, z1 - wall, mat),
            box(x0 + wall, y0, z0 + wall, x1 - wall, y1 - 1.5, z1 - wall, mat, fill)]


def tap():
    return [box(7, 16, 12, 9, 22, 14, 'steel'), box(7, 21, 7, 9, 22.5, 12, 'steel'), box(7, 19.5, 7, 9, 21, 8.5, 'steel'),
            box(4, 16, 12, 5.5, 18, 13.5, 'red'), box(10.5, 16, 12, 12, 18, 13.5, 'copper')]


def parts():
    """La pieza que se mueve mientras cocina, en la postura de partida. El modelo encendido no la lleva."""
    return {
        'mill': [box(7, 24, 1, 9, 25, 9, 'wood'), box(7, 25, 1, 9, 28, 3, 'dark')],
        'mortar': [box(7.25, 17.5, 7.25, 8.75, 24.5, 8.75, 'dark'), box(7, 17, 7, 9, 18.5, 9, 'stone')],
        'board': [box(5.25, 18.5, 3.5, 5.75, 21, 9.5, 'steel'), box(5, 19.5, 9.5, 6, 20.75, 13, 'dark')],
        'mixer': [box(7.6, 21, 5.6, 8.4, 24, 6.4, 'iron'), box(6, 18.5, 5.75, 10, 21.5, 6.25, 'steel'), box(7.75, 18.5, 4, 8.25, 21.5, 8, 'steel')],
        'prep': [box(3, 17.5, 7.5, 13, 19.5, 9.5, 'wood'), box(1.5, 18, 8, 3, 19, 9, 'red'), box(13, 18, 8, 14.5, 19, 9, 'red')],
        'press': [box(7.25, 23, 7.25, 8.75, 32, 8.75, 'steel'), box(4, 21, 4, 12, 23, 12, 'wood'), box(4.5, 31, 7.5, 11.5, 32, 8.5, 'iron')],
        'pot': [box(9.5, 21, 7.5, 10.5, 29, 8.5, 'wood')],
        'fermenter': [box(3.5, 23, 4.5, 5.5, 24.5, 6.5, 'dough')],
        'rack': [box(x, 21, 7, x + 2, 29, 9, m) for x, m in ((3, 'green'), (7, 'red'), (11, 'green'))],
    }


def models(on):
    """id → cajas. El norte (z = 0) mira al jugador que la puso."""
    fire = '_on' if on else ''
    return {
        'evaporator': cube('stone_block', 'basin', 'stone') + vat(0, 0, 16, 16, 16, 19, 'stone', 'salt' if on else 'water', 2),
        'mill': cube('stone_block', 'stone_wheat', 'stone') + [
            box(2, 16, 2, 14, 19, 14, 'stone'), box(3, 19, 3, 13, 22, 13, 'stone_block'), box(6.5, 22, 6.5, 9.5, 24, 9.5, 'dark'),
            *([box(7, 24, 7, 15, 25, 9, 'wood'), box(13, 25, 7, 15, 28, 9, 'dark')] if not on else [])],
        'mortar': cube('cabinet_side', 'drawers', 'wood') + vat(4, 4, 12, 12, 16, 21, 'stone', 'green' if on else 'stone', 1.5)
                  + ([] if on else [box(9, 18, 7, 10.5, 25, 8.5, 'dark')]),
        'board': cube('cabinet_side', 'vegetables', 'wood') + [
            box(2, 16, 3, 14, 17, 13, 'dough', 'wood'),
            *([box(3, 17, 5, 8, 18.5, 9, 'red'), box(9, 17, 5, 12, 18, 8, 'green')] if on else
              [box(11, 17, 4, 12, 17.5, 10, 'steel'), box(11, 17, 10, 12, 17.75, 13, 'dark')])],
        'mixer': cube('cabinet_side', 'bowls', 'enamel') + vat(4, 2, 12, 10, 16, 21, 'steel', 'dough' if on else 'steel') + [
            box(6, 16, 11, 10, 25, 14, 'red'), box(6, 24, 3, 10, 28, 14, 'red'), *([] if on else [box(7.5, 21, 5.5, 8.5, 24, 6.5, 'steel')])],
        'prep': cube('cabinet_side', 'towel', 'cloth') + [
            *([box(3.5, 16, 3, 12.5, 17.5, 14, 'dough')] if on else
              [box(3, 16, 4, 13, 18, 6, 'wood'), box(1.5, 16.5, 4.5, 3, 17.5, 5.5, 'red'), box(13, 16.5, 4.5, 14.5, 17.5, 5.5, 'red'),
               *vat(9, 9, 14, 14, 16, 19, 'wood', 'green')])],
        'press': cube('barrel', 'barrel', 'wood') + [
            box(1, 16, 7, 3, 28, 9, 'dark'), box(13, 16, 7, 15, 28, 9, 'dark'), box(1, 28, 6, 15, 30, 10, 'dark'),
            box(4, 16, 4, 12, 17, 12, 'soup' if on else 'copper'),
            *([] if on else [box(7.25, 23, 7.25, 8.75, 32, 8.75, 'steel'), box(4, 21, 4, 12, 23, 12, 'wood'),
                             box(4.5, 30.5, 7.5, 11.5, 31.5, 8.5, 'iron')])],
        'pan': cube('brick', 'stove' + fire, 'iron') + vat(3, 2, 13, 12, 16, 18.5, 'iron', 'soup' if on else 'coal')
               + [box(7, 17, 12, 9, 18, 16, 'dark')],
        'pot': cube('brick', 'stove' + fire, 'iron') + vat(3, 3, 13, 13, 16, 25, 'copper', 'soup' if on else 'water')
               + [box(1.5, 21, 7, 3, 22.5, 9, 'iron'), box(13, 21, 7, 14.5, 22.5, 9, 'iron')],
        'oven': cube('brick', 'oven' + fire, 'brick') + [
            box(1, 16, 1, 15, 18, 15, 'brick'), box(3, 18, 3, 13, 20, 13, 'brick'), box(9, 20, 9, 13, 26, 13, 'brick', 'ember' if on else 'coal'),
            box(8.5, 26, 8.5, 13.5, 27, 13.5, 'stone', 'ember' if on else 'coal')],
        'grill': cube('brick', 'stove' + fire, 'grate' + fire) + [
            box(0, 16, 0, 16, 17, 1, 'iron'), box(0, 16, 15, 16, 17, 16, 'iron'), box(0, 16, 1, 1, 17, 15, 'iron'), box(15, 16, 1, 16, 17, 15, 'iron'),
            *([box(3, 16.5, 3, 8, 18, 8, 'leather'), box(9, 16.5, 8, 13, 18, 13, 'red')] if on else [])],
        'fermenter': cube('barrel', 'barrel', 'wood') + [
            box(2, 16, 3, 7, 22, 8, 'enamel', 'cloth'), box(1.5, 22, 2.5, 7.5, 23, 8.5, 'cloth'), box(9, 16, 7, 14, 24, 12, 'copper'),
            box(8.5, 24, 6.5, 14.5, 25, 12.5, 'cloth')],
        'rack': cube('lattice', 'lattice', 'wood') + [
            box(0, 16, 7, 2, 30, 9, 'dark'), box(14, 16, 7, 16, 30, 9, 'dark'), box(0, 29, 7, 16, 31, 9, 'dark'),
            *([] if on else [box(x, 23, 7, x + 2, 29, 9, m) for x, m in ((3, 'green'), (7, 'red'), (11, 'dough'))])],
        'fridge': cube('fridge_side', 'fridge' + fire, 'enamel') + [
            box(0, 16, 0, 16, 28, 16, 'fridge_side', 'enamel', 'fridge_side'), box(12, 18, -1, 13, 25, 0, 'steel'),
            box(1, 28, 1, 15, 29, 15, 'red'), *([box(2, 24, -0.5, 5, 26, 0, 'water')] if on else [])],
        'smoker': cube('brick', 'firebox' + fire, 'brick') + [
            box(1, 16, 1, 15, 27, 15, 'dark', 'iron', 'smokehouse' + fire), box(0.5, 27, 0.5, 15.5, 28, 15.5, 'iron'),
            box(9.5, 28, 9.5, 12.5, 32, 12.5, 'iron', 'ember' if on else 'coal')],
        'barrel': cube('cask', 'cask_end', 'cask_top') + [
            box(3, 16, 0.5, 13, 18.5, 15.5, 'cask', 'cask_top', 'cask_end'),  # el lomo del barril
            *([box(7, 18.5, 7, 9, 20.5, 9, 'steel', 'water'), box(7.5, 20.5, 7.5, 8.5, 22, 8.5, 'copper')] if on else [box(6.8, 18.5, 6.8, 9.2, 19.5, 9.2, 'wood')])],
        'banquet': cube('drape', 'drape', 'cloth') + [
                    box(7, 16, 11, 9, 17, 13, 'gold'), box(7.5, 17, 11.5, 8.5, 21, 12.5, 'gold'),
                    box(4, 21, 11.5, 12, 22, 12.5, 'gold'), *[box(x, 22, 11.4, x + 1.2, 25, 12.6, 'enamel') for x in (3.9, 7.4, 10.9)],
                    *([box(x + 0.35, 25, 11.75, x + 0.85, 26.2, 12.25, 'flame') for x in (3.9, 7.4, 10.9)] if on else []),
                    *([box(2, 16, 2, 14, 16.8, 10, 'gold')] if on else
                      [box(5, 16, 3, 11, 16.6, 9, 'enamel'), box(6, 16.6, 4, 10, 17.1, 8, 'copper'), box(2.6, 16, 3, 3.2, 16.4, 9, 'steel'),
                       box(12.8, 16, 3, 13.4, 16.4, 9, 'steel')])],
        'pantry': cube('cabinet_side', 'cabinet', 'wood') + [
            box(0, 16, 1, 16, 27, 16, 'cabinet_side', 'wood', 'jars'), box(0, 27, 0, 16, 28.5, 16, 'dark', 'wood')],
        'counter': cube('cabinet_side', 'drawers', 'stone'),
        'table': cube('skirt', 'skirt', 'linen'),
        'planter': cube('planter', 'planter', 'earth'),
        'trellis': cube('vine', 'vine', 'green') + [box(x, 16, z, x + 2, 20, z + 2, 'wood') for x in (0, 14) for z in (0, 14)] + [
            box(0, 18, 0.5, 16, 19, 1.5, 'wood'), box(0, 18, 14.5, 16, 19, 15.5, 'wood')],
        'greenhouse': cube('cabinet_side', 'climate', 'steel') + [
            box(2, 16, 2, 14, 23, 14, 'pane'), box(1.5, 23, 1.5, 14.5, 24, 14.5, 'enamel'), box(4, 24, 4, 12, 26, 12, 'pane', 'enamel')],
        'sink': cube('cabinet_side', 'cabinet', 'enamel') + vat(1, 1, 15, 11, 16, 18, 'enamel', 'water') + tap()
                + ([box(7.5, 17, 7.25, 8.5, 19.5, 8.25, 'water')] if on else []),
    }


FACES = {  # cara: (esquina de la loseta en el modelo, ejes u y v)
    'north': (2, 0), 'south': (2, 1), 'west': (0, 0), 'east': (0, 1), 'down': (1, 0), 'up': (1, 1)}


def uv(face, b):
    """Recorte de la loseta que toca a esa cara, en píxeles de 0 a 16: la textura sigue al bloque y no se estira."""
    (x0, y0, z0), (x1, y1, z1) = b['a'], b['b']
    u0, u1 = {'north': (16 - x1, 16 - x0), 'south': (x0, x1), 'west': (z0, z1), 'east': (16 - z1, 16 - z0)}.get(face, (x0, x1))
    v0, v1 = (z0, z1) if face in ('up', 'down') else (32 - y1, 32 - y0) if y1 > 16 else (16 - y1, 16 - y0)
    out = []
    for lo, hi in ((u0, u1), (v0, v1)):
        size = min(16, hi - lo)
        lo = lo % 16
        out.append((min(lo, 16 - size), min(lo, 16 - size) + size))
    return out[0][0], out[1][0], out[0][1], out[1][1]


def tile_of(face, b):
    return b['up'] if face == 'up' else b['north'] if face == 'north' else b['mat']


def model(boxes, sheet_name='station'):
    names, k = list(TILES), 16 / SIZE
    elements, textures = [], {}
    for b in boxes:
        faces = {}
        for face in FACES:
            name = tile_of(face, b)
            n = names.index(name)
            u0, v0, u1, v1 = uv(face, b)
            if name in ANIMATED:
                textures[name] = f'{NS}:item/station_{name}'
                faces[face] = {'uv': [round(v, 4) for v in (u0, v0, u1, v1)], 'texture': '#' + name}
                continue
            ox, oy = n % GRID * 16, n // GRID * 16
            faces[face] = {'uv': [round(v, 4) for v in ((ox + u0) * k, (oy + v0) * k, (ox + u1) * k, (oy + v1) * k)], 'texture': '#0'}
        elements.append({'from': list(b['a']), 'to': list(b['b']), 'faces': faces})
    texture = f'{NS}:item/{sheet_name}'
    return {'textures': {'0': texture, 'particle': texture, **textures}, 'elements': elements, 'display': {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, -2, 0], 'scale': [0.5, 0.5, 0.5]},
        'ground': {'translation': [0, 3, 0], 'scale': [0.25, 0.25, 0.25]},
        'fixed': {'scale': [0.5, 0.5, 0.5]},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'scale': [0.4, 0.4, 0.4]},
        'firstperson_lefthand': {'rotation': [0, 225, 0], 'scale': [0.4, 0.4, 0.4]}}}


def firebox(d, lit, n=0):
    """La leñera del ahumador: boca baja con leños."""
    bricks(d, (0, 0, 15, 15))
    d.rectangle([2, 7, 13, 13], fill=(34, 22, 24), outline=IRON)
    for x in (4, 7, 10):
        d.rectangle([x, 11, x + 1, 12], fill=WOOD)
    if lit:
        flames(d, 12, flicker(((4, 3), (8, 4), (11, 3)), n))
    d.line([(1, 5), (14, 5)], fill=STONE)


tile('firebox')(lambda d: firebox(d, False))
animated('firebox_on', 8, 3)(lambda d, n: firebox(d, True, n))


def smokehouse(d, lit):
    """Puerta del armario, de la fila 5 abajo: por la ventana se ven las piezas colgadas."""
    flat(d, DARK, 'smokehouse', 0.12)
    for x in (4, 8, 12):
        d.line([(x, 0), (x, 15)], fill=mix(DARK, INK, 0.4))
    d.rectangle([2, 6, 13, 13], fill=(150, 84, 44) if lit else (40, 28, 28), outline=IRON)
    d.line([(3, 7), (12, 7)], fill=STONE)
    for x, y, color in ((4, 11, (190, 70, 52)), (7, 10, (222, 140, 96)), (10, 11, (176, 60, 46))):
        d.rectangle([x, 8, x + 1, y], fill=color)
        d.point((x, 8), fill=mix(color, (255, 255, 255), 0.4))


tile('smokehouse')(lambda d: smokehouse(d, False))
tile('smokehouse_on')(lambda d: smokehouse(d, True))


@tile('cask')
def _(d):
    """El costado de un barril tumbado: duelas a lo largo y aros de pie."""
    for y in range(16):
        d.line([(0, y), (15, y)], fill=mix(WOOD, INK, 0.12 if y % 4 else 0.4))
    for x in (2, 12):
        d.rectangle([x, 0, x + 1, 15], fill=COPPER)
        d.line([(x, 0), (x, 15)], fill=mix(COPPER, (255, 255, 255), 0.3))


@tile('cask_top')
def _(d):
    for x in range(16):
        d.line([(x, 0), (x, 15)], fill=mix(WOOD, INK, 0.12 if x % 4 else 0.4))
    for y in (2, 12):
        d.rectangle([0, y, 15, y + 1], fill=COPPER)
        d.line([(0, y), (15, y)], fill=mix(COPPER, (255, 255, 255), 0.3))


@tile('cask_end')
def _(d):
    flat(d, mix(WOOD, (255, 255, 255), 0.12), 'cask_end', 0.08)
    for x in range(3, 16, 3):
        d.line([(x, 0), (x, 15)], fill=mix(WOOD, INK, 0.35))
    d.rectangle([0, 0, 15, 15], outline=DARK)
    d.rectangle([1, 1, 14, 14], outline=COPPER)
    d.rectangle([4, 2, 11, 5], fill=(252, 244, 230), outline=RED)
    d.line([(6, 4), (9, 4)], fill=RED)
    d.rectangle([7, 8, 8, 9], fill=COPPER, outline=mix(COPPER, INK, 0.4))  # el grifo
    d.line([(6, 7), (9, 7)], fill=RED)


@tile('drape')
def _(d):
    """Mantel largo de gala: pliegues y fleco dorado."""
    for x in range(16):
        d.line([(x, 0), (x, 15)], fill=mix(RED, INK, (0.05, 0.2, 0.34, 0.16)[x % 4]))
    gold = (240, 194, 92)
    d.rectangle([0, 0, 15, 1], fill=gold)
    d.line([(0, 12), (15, 12)], fill=gold)
    for x in range(0, 16, 2):
        d.line([(x, 13), (x, 14)], fill=gold)
    d.polygon([(8, 4), (11, 7), (8, 10), (5, 7)], fill=gold)
    d.point((8, 7), fill=RED)


material('gold', (240, 194, 92), 0.12)
material('flame', (255, 206, 84), 0.1)


@tile('jars')
def _(d):
    shelves(d, 'jars', ((2, 7, 3, 4, (222, 60, 48)), (6, 7, 3, 3, (250, 214, 120)), (10, 7, 4, 4, (112, 176, 84)),
                        (2, 12, 4, 3, (232, 214, 180)), (7, 12, 2, 4, (186, 84, 140)), (10, 12, 4, 3, COPPER)))


@tile('skirt')
def _(d):
    """La mesa del restaurante: patas al aire bajo el mantel que cuelga."""
    d.rectangle([0, 0, 15, 15], fill=(58, 44, 36))
    for x in (1, 12):
        d.rectangle([x, 5, x + 2, 15], fill=DARK)
        d.line([(x, 5), (x, 15)], fill=WOOD)
    d.rectangle([0, 13, 15, 13], fill=mix(DARK, INK, 0.3))
    for x in range(16):
        drop = 6 if x % 4 in (1, 2) else 5
        d.line([(x, 0), (x, drop)], fill=(252, 244, 230) if x // 4 % 2 else (246, 232, 208))
        d.point((x, drop), fill=RED)
    d.line([(0, 0), (15, 0)], fill=(255, 255, 255))


@tile('linen')
def _(d):
    flat(d, (252, 244, 230), 'linen', 0.03)
    rim(d, (0, 0, 15, 15), RED, RED)
    d.rectangle([2, 2, 13, 13], outline=(240, 214, 190))


@tile('planter')
def _(d):
    """Jardinera de barro con su cenefa."""
    clay = (196, 106, 66)
    flat(d, clay, 'planter', 0.1)
    d.rectangle([0, 0, 15, 3], fill=mix(clay, (255, 255, 255), 0.18))
    d.line([(0, 4), (15, 4)], fill=mix(clay, INK, 0.45))
    for x in range(0, 16, 4):
        d.line([(x, 10), (x + 2, 8)], fill=CREAM)
        d.line([(x + 2, 8), (x + 4, 10)], fill=CREAM)
    d.line([(0, 15), (15, 15)], fill=mix(clay, INK, 0.45))


@tile('earth')
def _(d):
    clay = (196, 106, 66)
    flat(d, (92, 62, 42), 'earth', 0.22)
    d.rectangle([0, 0, 15, 15], outline=mix(clay, (255, 255, 255), 0.18))
    d.rectangle([1, 1, 14, 14], outline=clay)
    for y in (4, 8, 12):
        d.line([(3, y), (12, y)], fill=(64, 42, 30))


@tile('vine')
def _(d):
    """El enrejado, con una enredadera que sube."""
    flat(d, (52, 66, 44), 'vine')
    for k in range(-16, 16, 5):
        d.line([(k, 0), (k + 16, 16)], fill=(226, 206, 160))
        d.line([(k, 15), (k + 16, -1)], fill=(190, 166, 118))
    for x, y in ((3, 13), (4, 10), (6, 8), (9, 9), (11, 6), (9, 3), (5, 4), (12, 12)):
        d.rectangle([x, y, x + 2, y + 1], fill=(98, 168, 72))
        d.point((x, y), fill=(160, 214, 110))
    d.rectangle([0, 0, 15, 15], outline=(226, 206, 160))


@tile('climate')
def _(d):
    """El mando del invernadero: un brote tras su cristal y el termómetro."""
    flat(d, SAGE, 'climate', 0.06)
    rim(d, (0, 0, 15, 15), mix(SAGE, (255, 255, 255), 0.5), mix(SAGE, INK, 0.5))
    d.rectangle([2, 3, 9, 12], fill=(164, 212, 236), outline=IRON)
    d.line([(5, 11), (5, 6)], fill=(70, 136, 58))
    d.rectangle([3, 6, 4, 7], fill=(98, 168, 72))
    d.rectangle([6, 5, 8, 6], fill=(98, 168, 72))
    d.line([(3, 11), (8, 11)], fill=DARK)
    d.rectangle([11, 3, 13, 12], fill=(250, 246, 236), outline=IRON)
    d.line([(12, 6), (12, 11)], fill=RED)


@tile('pane')
def _(d):
    flat(d, (172, 220, 232), 'pane', 0.05)
    for x in (0, 8, 15):
        d.line([(x, 0), (x, 15)], fill=(244, 250, 250))
    d.line([(0, 0), (15, 0)], fill=(244, 250, 250))
    d.line([(0, 15), (15, 15)], fill=(120, 160, 170))
    for x in (3, 11):
        d.line([(x, 6), (x + 3, 3)], fill=(255, 255, 255))


def sheet():
    assert len(TILES) <= GRID * GRID, len(TILES)
    im = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    for n, t in enumerate(TILES.values()):
        im.paste(t, (n % GRID * 16, n // GRID * 16))
    return im


def main():
    tex = OUT / 'textures' / 'item' / 'station.png'
    tex.parent.mkdir(parents=True, exist_ok=True)
    sheet().save(tex)
    for name, (images, ticks) in ANIMATED.items():
        strip = Image.new('RGBA', (16, 16 * len(images)))
        for n, im in enumerate(images):
            strip.paste(im, (0, 16 * n))
        strip.save(tex.with_name(f'station_{name}.png'))
        write_json(tex.with_name(f'station_{name}.png.mcmeta'),
                   {'animation': {'frametime': ticks, 'interpolate': not name.endswith('_on') or name == 'grate_on'}})
    for sid, boxes in parts().items():
        write_json(OUT / 'models' / 'station' / f'{sid}_part.json', model(boxes))
        write_json(OUT / 'items' / 'station' / f'{sid}_part.json',
                   {'model': {'type': 'minecraft:model', 'model': f'{NS}:station/{sid}_part'}})
    for on in (False, True):
        for sid, boxes in models(on).items():
            name = 'station/' + sid + ('_on' if on else '')
            write_json(OUT / 'models' / f'{name}.json', model(boxes))
            item = {'model': {'type': 'minecraft:model', 'model': f'{NS}:{name}'}}
            write_json(OUT / 'items' / f'{name}.json', item)
            if not on:
                write_json(OUT / 'items' / f'{sid}.json', item)  # el que se lleva en la mano
    print(f'{len(models(False))} estaciones en {OUT}')


def render(boxes, scale=7):
    """Vista isométrica con búfer de profundidad, como el icono del inventario."""
    w, h = int(24 * scale), int(34 * scale)
    im, depth = Image.new('RGBA', (w, h), (0, 0, 0, 0)), {}
    s, c, a = math.sin(math.radians(45)), math.cos(math.radians(45)), math.radians(30)
    for b in boxes:
        (x0, y0, z0), (x1, y1, z1) = b['a'], b['b']
        for face, shade in (('up', 1.0), ('north', 0.82), ('west', 0.64)):
            t = TILES[tile_of(face, b)].load()
            u0, v0, u1, v1 = uv(face, b)
            du, dv = (x1 - x0, z1 - z0) if face == 'up' else (x1 - x0, y1 - y0) if face == 'north' else (z1 - z0, y1 - y0)
            nu, nv = max(1, int(du * scale * 1.3)), max(1, int(dv * scale * 1.3))
            for i in range(nu):
                for j in range(nv):
                    p, q = (i + 0.5) / nu, (j + 0.5) / nv
                    if face == 'up':
                        x, y, z = x0 + p * du, y1, z0 + q * dv
                    elif face == 'north':
                        x, y, z = x1 - p * du, y1 - q * dv, z0
                    else:
                        x, y, z = x0, y1 - q * dv, z0 + p * du
                    rx, rz = -(x - 8) * c + (z - 8) * s, (x - 8) * s + (z - 8) * c
                    sx, sy = int(w / 2 + rx * scale), int(h - 8 * scale - (y * math.cos(a) + rz * math.sin(a)) * scale)
                    near = rz * math.cos(a) - y * math.sin(a)
                    if 0 <= sx < w and 0 <= sy < h and near < depth.get((sx, sy), 1e9) - 1e-6:
                        depth[sx, sy] = near
                        r, g, bl, _ = t[min(15, int(u0 + p * (u1 - u0))), min(15, int(v0 + q * (v1 - v0)))]
                        im.putpixel((sx, sy), (int(r * shade), int(g * shade), int(bl * shade), 255))
    return im


def lamina():
    off, moving = models(False), parts()
    on = {sid: boxes + moving.get(sid, []) for sid, boxes in models(True).items()}
    cells = [(sid + suffix, boxes) for sid in off for suffix, boxes in (('', off[sid]), ('_on', on[sid]))]
    images = [(n, render(b, 5)) for n, b in cells]
    w, h = images[0][1].size
    out = Image.new('RGBA', (10 * (w + 4), math.ceil(len(images) / 10) * (h + 16)), (139, 160, 139, 255))
    d = ImageDraw.Draw(out)
    for k, (n, im) in enumerate(images):
        x, y = k % 10 * (w + 4), k // 10 * (h + 16)
        out.alpha_composite(im, (x, y))
        d.text((x + 20, y + h), n, fill=(20, 24, 20))
    return out


if __name__ == '__main__':
    if '--lamina' in sys.argv:
        lamina().save(ART / 'estaciones.png')
    else:
        main()
