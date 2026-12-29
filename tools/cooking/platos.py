"""Los platos de RPGRoll-Cooking servidos en una mesa, en 3D: uno por comida y bebida, y los recipientes vacíos.

Se ven en un ItemDisplay encima del bloque, así que el modelo empieza en y = 0 y cabe en 14 x 14 x 9 píxeles. Todos comparten una
textura de losetas de 16 px (textures/item/served.png). En la mano y en los menús sigue el icono de iconos.py.

Desde la raíz del repo:

    python tools/cooking/platos.py            escribe textura, modelos e items en cooking/src/main/resources
    python tools/cooking/platos.py --lamina   compone docs/cooking/arte/platos.png
"""
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import estaciones as e  # noqa: E402
from estaciones import box  # noqa: E402
from iconos import ART, INK, NS, OUT, write_json  # noqa: E402

e.GRID, e.SIZE = 16, 256  # más losetas que las estaciones
e.TILES.clear()
e.ANIMATED.clear()

for _name, _color, _grain in (
        ('china', (214, 228, 244), 0.03), ('rim', (134, 178, 226), 0.06), ('wood', (166, 106, 62), 0.14), ('wood_dark', (120, 74, 44), 0.14),
        ('glass', (206, 230, 242), 0.05), ('mug', (246, 232, 204), 0.04), ('red', (206, 56, 48), 0.12), ('white', (252, 250, 242), 0.04),
        ('yolk', (252, 186, 42), 0.08), ('egg', (252, 222, 104), 0.12), ('crust', (192, 116, 52), 0.14), ('crumb', (250, 224, 164), 0.08),
        ('butter', (255, 232, 122), 0.05), ('honey', (232, 146, 34), 0.1), ('pancake', (236, 176, 92), 0.1), ('cream', (252, 244, 224), 0.04),
        ('green', (92, 166, 66), 0.2), ('herb', (52, 118, 50), 0.2), ('carrot', (240, 132, 40), 0.1), ('potato', (244, 212, 130), 0.1),
        ('onion', (226, 190, 226), 0.12), ('noodle', (252, 226, 128), 0.1), ('chicken', (234, 190, 138), 0.1), ('beef', (124, 66, 44), 0.18),
        ('char', (62, 34, 30), 0.15), ('roast', (208, 120, 46), 0.14), ('bone', (244, 236, 214), 0.05), ('lamb', (152, 88, 66), 0.14),
        ('mushroom', (176, 134, 98), 0.14), ('bean', (128, 66, 52), 0.18), ('broth', (238, 190, 88), 0.1), ('fish_broth', (240, 214, 176), 0.08),
        ('tomato', (222, 74, 40), 0.1), ('veg_broth', (236, 150, 54), 0.1), ('stew', (146, 78, 40), 0.12), ('lamb_stew', (164, 72, 46), 0.12),
        ('mush_soup', (218, 188, 150), 0.08), ('salmon', (246, 156, 122), 0.12), ('fish', (122, 148, 172), 0.14), ('belly', (208, 218, 224), 0.08),
        ('ink', (34, 30, 40), 0.0), ('lemon', (252, 226, 62), 0.08), ('tortilla', (248, 206, 104), 0.1), ('chip', (236, 178, 70), 0.14),
        ('salsa', (200, 44, 34), 0.14), ('cheese', (255, 240, 190), 0.05), ('cookie', (218, 154, 84), 0.12), ('choco', (84, 46, 32), 0.12),
        ('brownie', (106, 58, 38), 0.16), ('sponge', (248, 208, 118), 0.1), ('jam', (196, 32, 76), 0.1), ('berry', (230, 48, 62), 0.12),
        ('pink', (250, 172, 184), 0.06), ('bun', (232, 160, 76), 0.12), ('churro', (208, 134, 62), 0.16), ('sugar', (255, 250, 246), 0.03),
        ('caramel', (184, 74, 26), 0.14), ('stick', (222, 184, 124), 0.1), ('orange', (250, 154, 34), 0.08), ('lemonade', (252, 240, 140), 0.05),
        ('smoothie', (240, 106, 150), 0.07), ('water', (150, 212, 244), 0.06),
        ('rice', (250, 248, 238), 0.1), ('nori', (38, 72, 56), 0.2), ('avocado', (156, 196, 82), 0.12), ('purple', (112, 66, 132), 0.12),
        ('coffee', (78, 44, 32), 0.1), ('tea', (206, 122, 44), 0.06), ('soy_broth', (178, 104, 50), 0.1), ('curry', (222, 150, 38), 0.1),
        ('red_broth', (194, 62, 40), 0.1), ('sea_broth', (238, 178, 108), 0.08), ('cheddar', (252, 196, 62), 0.08), ('bacon', (176, 62, 48), 0.22),
        ('husk', (206, 204, 124), 0.14), ('tin', (124, 136, 154), 0.08), ('leaf', (106, 134, 74), 0.16), ('twine', (222, 190, 130), 0.1),
        ('batter', (248, 208, 118), 0.16), ('oat', (232, 208, 164), 0.14), ('moon', (92, 104, 200), 0.1), ('lilac', (126, 90, 214), 0.12),
        ('spark', (255, 200, 60), 0.08), ('ember', (232, 92, 30), 0.2), ('soba', (222, 156, 72), 0.12), ('ribs', (164, 62, 34), 0.18),
        ('spinach', (62, 126, 58), 0.18), ('ice_pink', (250, 170, 188), 0.06), ('wrap', (248, 230, 196), 0.08), ('foil', (204, 210, 220), 0.12),
        ('gold', (240, 194, 92), 0.08), ('gold_rim', (204, 142, 48), 0.1), ('wax', (252, 246, 226), 0.03)):
    e.material(_name, _color, _grain)


@e.tile('napkin')
def _(d):
    for x in range(16):
        for y in range(16):
            d.point((x, y), fill=((252, 244, 230), (240, 168, 156), (214, 80, 70))[x // 2 % 2 + y // 2 % 2])


def ring(x0, z0, x1, z1, y0, y1, mat, wall=1.0):
    return e.vat(x0, z0, x1, z1, y0, y1, mat, mat, wall)[:4]


def plate():
    return [box(3, 0, 3, 13, 0.6, 13, 'china'), *ring(2, 2, 14, 14, 0.3, 1.2, 'rim')]


def bowl(fill=None):
    """Lleno, el caldo llega a 4,2; vacío se ve el fondo."""
    out = [box(5, 0, 5, 11, 1, 11, 'wood_dark'), box(3.5, 1, 3.5, 12.5, 1.6, 12.5, 'wood'), *ring(3, 3, 13, 13, 1.6, 5, 'wood')]
    return out + ([box(4, 1.6, 4, 12, 4.2, 12, fill)] if fill else [])


def cup(fill=None):
    out = [box(5, 0, 5, 11, 0.6, 11, 'mug'), *ring(4.5, 4.5, 11.5, 11.5, 0.6, 6, 'mug'), *ring(4.4, 4.4, 11.6, 11.6, 2.6, 3.6, 'red', 0.2),
           box(11.6, 4.4, 7.4, 13.6, 5.2, 8.6, 'mug'), box(12.8, 2.2, 7.4, 13.6, 4.4, 8.6, 'mug'),
           box(11.6, 1.4, 7.4, 13.6, 2.2, 8.6, 'mug')]
    return out + ([box(5.5, 0.6, 5.5, 10.5, 5.2, 10.5, fill)] if fill else [])


def glass(fill=None):
    """El cristal son las aristas: dentro se ve la bebida."""
    a, b = 5.2, 10.8
    out = [box(a, 0, a, b, 0.6, b, 'glass'), *ring(a, a, b, b, 6.4, 7, 'glass', 0.5)]
    out += [box(x, 0.6, z, x + 0.5, 6.4, z + 0.5, 'glass') for x in (a, b - 0.5) for z in (a, b - 0.5)]
    return out + ([box(a + 0.2, 0.6, a + 0.2, b - 0.2, 5.8, b - 0.2, fill)] if fill else [])


def napkin():
    return [box(2, 0, 2, 14, 0.25, 14, 'napkin')]


def pile(seed, mats, n, x0, z0, x1, z1, y, size=1.5, tall=(0.6, 1.3)):
    """Trocitos en celdas distintas, para que ninguna cara coincida con otra."""
    rnd = random.Random(seed)
    cells = [(i, k) for i in range(int((x1 - x0) / size)) for k in range(int((z1 - z0) / size))]
    out = []
    for at, (i, k) in enumerate(rnd.sample(cells, min(n, len(cells)))):
        gap = rnd.uniform(0, 0.2) * size
        x, z = x0 + i * size + gap, z0 + k * size + gap
        w = size * 0.8
        out.append(box(round(x, 2), y, round(z, 2), round(x + w, 2), round(y + rnd.uniform(*tall), 2), round(z + w, 2), mats[at % len(mats)]))
    return out


def soup(broth, seed, mats, n=12, size=1.5):
    return bowl(broth) + pile(seed, mats, n, 4.2, 4.2, 11.8, 11.8, 4.2, size, (0.3, 0.9))


def taco(z):
    return [box(3, 0.25, z, 13, 0.8, z + 3.4, 'tortilla'), box(3, 0.8, z, 13, 3, z + 0.6, 'tortilla'), box(4, 3, z, 12, 4.2, z + 0.6, 'tortilla'),
            box(3, 0.8, z + 2.8, 13, 3, z + 3.4, 'tortilla'), box(4, 3, z + 2.8, 12, 4.2, z + 3.4, 'tortilla'),
            box(3.4, 0.8, z + 0.6, 12.6, 3.2, z + 2.8, 'beef'), *pile(f'taco{z}', ['green', 'red', 'onion', 'beef', 'green'], 6, 4, z + 0.7, 12, z + 2.3,
                                                                     3.2, 1.3, (0.9, 1.7))]


def layer_cake():
    """Tres cuartos de pastel: la porción que falta enseña las capas."""
    out = []
    for x0, z0, x1, z1 in ((3.8, 8, 8, 12.2), (8, 8, 12.2, 12.2), (8, 3.8, 12.2, 8)):
        for y0, y1, mat in ((0.6, 2, 'sponge'), (2, 2.5, 'jam'), (2.5, 3.9, 'sponge'), (3.9, 4.8, 'cream')):
            out.append(box(x0, y0, z0, x1, y1, z1, mat))
    return out + [box(x, 4.8, z, x + 1.4, 6, z + 1.4, 'berry') for x, z in ((5, 10), (9.4, 10), (9.4, 5))] \
        + [box(x + 0.4, 6, z + 0.4, x + 1, 6.4, z + 1, 'green') for x, z in ((5, 10), (9.4, 10), (9.4, 5))]


def cookie(x, y, z, seed):
    return [box(x, y, z + 0.6, x + 4.6, y + 1, z + 4, 'cookie'), box(x + 0.6, y, z, x + 4, y + 0.98, z + 4.6, 'cookie'),
            *pile(seed, ['choco'], 4, x + 0.8, z + 0.8, x + 4, z + 4, y + 0.9, 1.0, (0.3, 0.5))]


def concha(x, z, top):
    return [box(x, 0.25, z, x + 6, 2, z + 6, 'bun'), box(x + 0.5, 2, z + 0.5, x + 5.5, 3.2, z + 5.5, top), box(x + 1.4, 3.2, z + 1.4, x + 4.6, 3.9, z + 4.6, top),
            *[box(x + 0.4, 2.2, z + k, x + 5.6, 3.3, z + k + 0.3, 'bun') for k in (1.6, 2.85, 4.1)]]


def candied(x, z):
    return [box(x, 0.25, z, x + 4.4, 1, z + 4.4, 'caramel'), box(x + 0.4, 1, z + 0.4, x + 4, 4.4, z + 4, 'berry'), box(x + 0.2, 1, z + 0.2, x + 4.2, 2.6, z + 4.2, 'caramel'),
            box(x + 0.9, 4.4, z + 0.9, x + 3.5, 4.9, z + 3.5, 'berry'), box(x + 1.9, 4.9, z + 1.9, x + 2.5, 8.6, z + 2.5, 'stick')]


def skewer(z, y=0.25):
    mats = ('beef', 'green', 'onion', 'beef', 'red', 'beef')
    return [box(1.4, y + 0.7, z + 0.7, 14.6, y + 1.1, z + 1.1, 'stick'),
            *[box(round(2.8 + k * 1.75, 2), y, z, round(4.3 + k * 1.75, 2), y + 1.8, z + 1.8, m) for k, m in enumerate(mats)]]


def straw(x, z, mat='red'):
    return [box(x, 5.8, z, x + 0.6, 9, z + 0.6, mat)]


def rice(seed, n=14, x0=4.2, z0=4.2, x1=11.8, z1=11.8):
    return pile(seed, ['rice', 'white', 'rice'], n, x0, z0, x1, z1, 4.2, 1.5, (0.7, 1.5))


def stuffed(z, meat, seed, mats):
    """Un taco con otro relleno."""
    return [b if b['mat'] != 'beef' else {**b, 'mat': meat, 'up': meat, 'north': meat} for b in taco(z)[:5]] + [
        box(3.4, 0.8, z + 0.6, 12.6, 3.2, z + 2.8, meat), *pile(f'{seed}{z}', mats, 6, 4, z + 0.7, 12, z + 2.3, 3.2, 1.3, (0.9, 1.7))]


def maki(x, z, y=0.6, core='salmon'):
    return [box(x, y, z, x + 3, y + 2.2, z + 3, 'nori'), box(x + 0.4, y + 0.1, z + 0.4, x + 2.6, y + 2.4, z + 2.6, 'rice'),
            box(x + 1, y + 0.2, z + 1, x + 2, y + 2.6, z + 2, core)]


def nigiri(x, z):
    return [box(x, 0.6, z, x + 2, 1.8, z + 4, 'rice'), box(x - 0.2, 1.8, z - 0.2, x + 2.2, 2.5, z + 4.2, 'salmon'), box(x - 0.1, 1.9, z + 1.6, x + 2.1, 2.7, z + 2.3, 'cream')]


def dumpling(x, z, y=0.6):
    return [box(x, y, z, x + 3.6, y + 1.4, z + 2.6, 'wrap'), box(x + 0.5, y + 1.4, z + 0.7, x + 3.1, y + 2.2, z + 1.9, 'wrap'),
            box(x + 0.2, y, z - 0.1, x + 3.4, y + 0.4, z + 2.7, 'roast')]


def bun_top(y):
    return [box(4, y, 4, 12, y + 1.4, 12, 'bun'), box(4.8, y + 1.4, 4.8, 11.2, y + 2.1, 11.2, 'bun'),
            *pile('sesamo', ['cream'], 6, 5, 5, 11, 11, y + 2.1, 1.2, (0.1, 0.2))]


def slab(layers, x0, z0, x1, z1):
    """Capas (grosor, material) una sobre otra, desde el fondo del plato."""
    out, y = [], 0.6
    for tall, mat in layers:
        out.append(box(x0, round(y, 2), z0, x1, round(y + tall, 2), z1, mat))
        y += tall
    return out


def tart(fill, tops):
    return plate() + [box(3.4, 0.6, 3.4, 12.6, 1.4, 12.6, 'crust'), *ring(3, 3, 13, 13, 1.2, 3, 'crust'), box(4, 1.4, 4, 12, 2.5, 12, fill), *tops]


def bottle():
    return [box(6, 0, 6, 10, 0.5, 10, 'glass'), *ring(6, 6, 10, 10, 0.5, 1, 'glass', 0.5), *[box(x, 1, z, x + 0.5, 4.6, z + 0.5, 'glass') for x in (6, 9.5) for z in (6, 9.5)],
            *ring(6, 6, 10, 10, 4.6, 5.2, 'glass', 0.5), *ring(7, 7, 9, 9, 5.2, 7.2, 'glass', 0.5)]


def tray():
    """Bandeja dorada de banquete: ocupa el bloque entero."""
    return [box(1, 0, 1, 15, 0.7, 15, 'gold'), *ring(0.4, 0.4, 15.6, 15.6, 0.3, 1.5, 'gold_rim', 0.8), box(0, 0.7, 6, 0.4, 1.9, 10, 'gold'),
            box(15.6, 0.7, 6, 16, 1.9, 10, 'gold')]


def feasts(d):
    """
    Los banquetes: sus propios platos en miniatura sobre la bandeja. Entero, a medias (faltan los últimos) y restos.
    """
    def mini(sid, x, z, k, skip=0):
        """Un plato ya hecho, a escala k y centrado en x, z; skip le quita las primeras cajas, como la servilleta."""
        return [{**b, 'a': (x + (b['a'][0] - 8) * k, 0.7 + b['a'][1] * k, z + (b['a'][2] - 8) * k),
                 'b': (x + (b['b'][0] - 8) * k, 0.7 + b['b'][1] * k, z + (b['b'][2] - 8) * k)} for b in d[sid][skip:]]

    def bread(x, z):
        return [box(x, 0.7, z, x + 5.6, 2.6, z + 2.6, 'crust'), box(x + 0.5, 2.6, z + 0.4, x + 5.1, 3.2, z + 2.2, 'crust'),
                *[box(x + 1 + 1.4 * i, 3.2, z + 0.3, x + 1.5 + 1.4 * i, 3.35, z + 2.3, 'crumb') for i in range(3)]]

    def cheese(x, z):
        return [box(x, 0.7, z, x + 4, 2.7, z + 3.6, 'cheddar'), box(x + 0.8, 2.7, z + 1, x + 1.6, 2.8, z + 1.8, 'honey'), box(x + 2.3, 2.7, z + 2, x + 3.1, 2.8, z + 2.8, 'honey')]

    def candle(x, z):
        return [box(x, 0.7, z, x + 1.2, 1.4, z + 1.2, 'gold_rim'), box(x + 0.3, 1.4, z + 0.3, x + 0.9, 5.4, z + 0.9, 'wax'), box(x + 0.45, 5.4, z + 0.45, x + 0.75, 6.3, z + 0.75, 'spark')]

    def star():
        return [box(6.6, 0.7, 6.6, 9.4, 3.2, 9.4, 'gold_rim'), box(7.4, 3.2, 7.4, 8.6, 4.4, 8.6, 'gold'), box(6, 4.4, 7.5, 10, 5.6, 8.5, 'spark'), box(7.4, 4.41, 7.4, 8.6, 7.6, 8.6, 'spark'),
                box(7.5, 4.6, 6, 8.5, 5.5, 10, 'spark')]

    def lantern():
        return [box(6.8, 0.7, 6.8, 9.2, 1.2, 9.2, 'tin'), box(7.1, 1.2, 7.1, 8.9, 3.8, 8.9, 'spark'), box(6.8, 3.8, 6.8, 9.2, 4.4, 9.2, 'tin'), box(7.7, 4.4, 7.7, 8.3, 5.4, 8.3, 'tin')]

    spots = ((4.5, 4.4), (11.5, 4.5), (4.6, 11.5), (11.4, 11.4))

    def around(*ids):
        return [mini(sid, x, z, k, skip) for (sid, k, skip), (x, z) in zip(ids, spots) if k]

    made = {  # lo que se acaba antes, al final; y de qué son las migas
        'meat_feast': ([mini('roast_chicken', 5, 5.4, 0.62, 5), mini('ribs', 11, 11.2, 0.56, 5), mini('grilled_steak', 11.2, 5, 0.56, 5), bread(2.2, 10.4)], ['bone', 'crust', 'green']),
        'veggie_feast': ([*around(('pasta', 0.48, 0), ('vegetable_soup', 0.52, 0), ('guacamole', 0.5, 0), ('vegetable_soup', 0.52, 0)),
                          pile('lechuga', ['green', 'red', 'herb', 'green'], 9, 6, 6, 10, 10, 0.7, 1.3, (0.9, 2.2))], ['green', 'carrot', 'herb']),
        'seafood_feast': ([mini('grilled_fish', 5.4, 5, 0.66, 5), mini('sushi', 11, 11, 0.56, 0), mini('seafood_broth', 4.6, 11.4, 0.5), mini('lemonade', 12, 5, 0.6)], ['rice', 'fish', 'lemon']),
        'festive_feast': ([mini('cake', 8, 7.6, 0.72), mini('tamales', 3.9, 12, 0.4, 1), mini('pozole', 12, 12, 0.42), mini('hot_chocolate', 3, 3.6, 0.5), mini('hot_chocolate', 13, 3.6, 0.5), candle(7.4, 12.6)],
                          ['jam', 'husk', 'sponge']),
        'adventurer_feast': ([mini('beef_stew', 5, 5.2, 0.62), bread(8.4, 11), mini('beef_stew', 11.6, 5, 0.5), cheese(2.6, 9.8), mini('juice', 8.2, 8.6, 0.42)], ['crust', 'cheddar', 'carrot']),
        'legendary_feast': ([mini('lasagna', 4.5, 4.4, 0.5), star(), *around(('roast_chicken', 0, 0), ('arcane_meal', 0.5, 0), ('cake', 0.5, 0), ('roast_chicken', 0.52, 0)), candle(7.4, 1.6), candle(7.4, 13)], ['spark', 'crust', 'lilac']),
        'expedition_feast': ([mini('miner_ration', 4.5, 4.4, 0.48, 1), lantern(), *around(('coffee', 0, 0), ('explorer_ration', 0.5, 1), ('endurance_meal', 0.5, 0), ('coffee', 0.5, 0))], ['twine', 'crust', 'leaf']),
    }
    out = {'tray_large': tray()}
    for sid, (groups, bits) in made.items():
        crumbs = pile(sid, bits, 10, 2, 2, 14, 14, 0.7, 1.7, (0.2, 0.5))
        for stage, left in (('', groups), ('_half', groups[:(len(groups) + 1) // 2]), ('_crumbs', groups[:1])):
            food = [b for group in left for b in group]
            out[sid + stage] = tray() + food + ([b for b in crumbs if not any(all(g['a'][k] < b['b'][k] and g['b'][k] > b['a'][k] for k in (0, 2)) for g in food)] if stage else [])
    return out


def dishes():
    """id → cajas. El norte (z = 0) mira a quien lo sirvió."""
    return {
        'plate': plate(), 'bowl': bowl(), 'cup': cup(), 'glass': glass(),
        # plato
        'fried_eggs': plate() + [
            box(3.4, 0.6, 4, 7.6, 1, 9, 'white'), box(4.2, 0.6, 3.4, 6.8, 0.96, 9.8, 'white'), box(4.6, 1, 5.4, 6.6, 1.9, 7.4, 'yolk'),
            box(8, 0.6, 6.6, 12.6, 1, 11.4, 'white'), box(8.8, 0.6, 6, 11.8, 0.96, 12.2, 'white'), box(9.3, 1, 8, 11.3, 1.9, 10, 'yolk'),
            *pile('huevos', ['herb', 'char'], 5, 9, 3.4, 12.5, 5.6, 0.6, 1.0, (0.2, 0.4))],
        'scrambled_eggs': plate() + pile('rev1', ['egg', 'yolk', 'egg', 'cream'], 18, 3.6, 3.6, 12.6, 12.6, 0.6, 1.7, (0.9, 1.7))
                          + pile('rev2', ['egg', 'egg', 'yolk'], 7, 5, 5, 11, 11, 1.4, 1.9, (1, 1.7)) + pile('rev3', ['herb'], 4, 5, 5, 11, 11, 2.9, 0.9, (0.1, 0.3)),
        'pancakes': plate() + [
            box(3.6, 0.6, 4.2, 12.2, 1.6, 12.4, 'pancake', 'crust'), box(4, 1.6, 3.8, 12.6, 2.6, 12, 'pancake', 'crust'),
            box(3.8, 2.6, 4, 12.4, 3.6, 12.2, 'pancake', 'crust'), box(5, 3.6, 5, 11, 3.9, 11, 'honey'), box(6, 1.8, 3.7, 7.4, 3.8, 5, 'honey'),
            box(9.4, 2.5, 3.7, 10.4, 3.8, 5, 'honey'), box(12, 1.5, 7, 12.7, 3.8, 8.6, 'honey'), box(7, 3.9, 7, 9.2, 4.9, 9.2, 'butter')],
        'grilled_steak': plate() + [
            box(3.6, 0.6, 5, 11, 2.4, 11.6, 'beef'), box(4.6, 0.6, 4.2, 10, 2.36, 12.4, 'beef'), *[box(x, 2.3, 5.2, x + 0.6, 2.55, 11.4, 'char') for x in (4.4, 6.2, 8, 9.8)],
            box(6.4, 2.55, 7.4, 8.4, 3.5, 9.4, 'butter'), *pile('filete', ['green', 'herb', 'tomato'], 7, 10.2, 3.2, 13, 6.4, 0.6, 1.0, (0.7, 1.4))],
        'roast_chicken': plate() + [
            box(4.4, 0.6, 5, 11.6, 4, 12, 'roast'), box(5.2, 4, 5.8, 10.8, 5.2, 11.2, 'roast'), box(3.4, 1, 4, 5.4, 2.8, 8, 'roast'), box(10.6, 1, 4, 12.6, 2.8, 8, 'roast'),
            box(3.9, 1.5, 2.4, 4.9, 2.3, 4, 'bone'), box(11.1, 1.5, 2.4, 12.1, 2.3, 4, 'bone'), box(3.7, 2, 8.6, 4.4, 3.6, 11.4, 'roast'), box(11.6, 2, 8.6, 12.3, 3.6, 11.4, 'roast'),
            box(6.6, 0.6, 3.2, 8, 1.6, 4.6, 'lemon'), box(8.6, 0.6, 3.4, 9.8, 1.4, 4.6, 'lemon'), *pile('pollo', ['herb'], 4, 5.6, 6.2, 10.4, 10.8, 5.2, 1.0, (0.1, 0.4))],
        'grilled_fish': plate() + [
            box(4, 0.6, 6.4, 10.6, 2.6, 10, 'fish', 'fish', 'belly'), box(3, 0.6, 7, 4, 2.2, 9.4, 'fish'), box(3.4, 2.2, 7.4, 4, 2.5, 8, 'ink'), box(5, 2.6, 7.6, 8.6, 3.2, 8.6, 'fish'),
            box(10.6, 0.8, 7.4, 11.8, 2.2, 9, 'fish'), box(11.8, 0.7, 6, 13, 1.8, 10.6, 'fish'), *[box(x, 2.5, 6.3, x + 0.5, 2.8, 7.4, 'char') for x in (5, 6.6, 8.2, 9.6)],
            box(5, 0.6, 3.4, 7.2, 1.2, 5.6, 'lemon'), box(7.8, 0.6, 3.6, 9.8, 1.1, 5.4, 'lemon'), *pile('pescado', ['herb', 'green'], 5, 5, 10.6, 11, 12.8, 0.6, 1.0, (0.4, 0.9))],
        'quesadilla': plate() + [
            box(3.4, 0.6, 5, 12.6, 1.3, 9, 'tortilla'), box(4.6, 0.6, 9, 11.4, 1.3, 11.4, 'tortilla'), box(3.2, 1.3, 4.8, 12.8, 1.9, 9, 'cheese'), box(4.4, 1.3, 9, 11.6, 1.9, 11.6, 'cheese'),
            box(3.4, 1.9, 5, 12.6, 2.6, 9, 'tortilla'), box(4.6, 1.9, 9, 11.4, 2.6, 11.4, 'tortilla'), *pile('quesadilla', ['roast'], 6, 4.6, 5.4, 11.6, 11, 2.6, 1.4, (0.06, 0.12)),
            box(8, 0.6, 3.2, 10.4, 1.4, 4.6, 'salsa'), box(5, 0.6, 3.2, 7, 1.3, 4.6, 'green')],
        'chilaquiles': plate() + pile('chil1', ['chip', 'salsa', 'chip', 'tortilla'], 17, 3.6, 3.6, 12.6, 12.6, 0.6, 1.8, (0.7, 1.5))
                       + pile('chil2', ['chip', 'salsa', 'cheese'], 8, 5, 5, 11, 11, 1.7, 1.9, (0.8, 1.5)) + pile('chil3', ['cheese', 'onion', 'herb'], 6, 5.4, 5.4, 10.6, 10.6, 3.1, 1.2, (0.2, 0.5)),
        'cake': plate() + layer_cake(),
        # cuenco
        'tomato_soup': bowl('tomato') + [box(6, 4.2, 6, 10, 4.4, 6.8, 'cream'), box(9.2, 4.2, 6.8, 10, 4.4, 9.6, 'cream'), box(6.8, 4.2, 8.8, 9.2, 4.4, 9.6, 'cream'),
                                         box(7.2, 4.2, 7.4, 8.6, 4.7, 8.2, 'herb'), box(5, 4.2, 9.8, 6, 4.6, 11, 'herb')],
        'mushroom_soup': bowl('mush_soup') + [b for x, z in ((4.8, 5), (8.4, 4.8), (6.4, 8.4), (9.4, 8.8)) for b in (
            box(x, 4.2, z, x + 2, 5, z + 1.6, 'mushroom'), box(x + 0.6, 4.2, z + 1.6, x + 1.4, 4.7, z + 2.4, 'bone'))] + pile('hongos', ['herb', 'char'], 3, 4.3, 10.8, 11.7, 11.8, 4.2, 1.0, (0.1, 0.3)),
        'chicken_soup': soup('broth', 'pollo', ['chicken', 'carrot', 'noodle', 'green', 'noodle']) + [box(4.4, 4.2, 4.1, 9, 4.5, 4.3, 'noodle')],
        'fish_soup': soup('fish_broth', 'pescado', ['salmon', 'potato', 'salmon', 'onion', 'herb'], 11),
        'vegetable_soup': soup('veg_broth', 'verdura', ['green', 'carrot', 'red', 'potato', 'herb', 'egg'], 15),
        'beef_stew': soup('stew', 'res', ['beef', 'potato', 'carrot', 'beef'], 9, 1.9),
        'lamb_stew': soup('lamb_stew', 'cordero', ['lamb', 'green', 'carrot', 'lamb'], 8, 1.9) + [box(5, 5, 7.6, 10.6, 5.9, 8.5, 'bone'), box(10.6, 4.8, 7.2, 11.6, 6.2, 8.9, 'bone'), box(5.6, 4.2, 6.8, 8.6, 5.6, 9.3, 'lamb')],
        'refried_beans': bowl('bean') + [box(5, 4.2, 5, 11, 5.2, 11, 'bean'), box(6.2, 5.2, 6.2, 9.8, 5.9, 9.8, 'bean'), *pile('frijol', ['cheese'], 7, 5.4, 5.4, 10.8, 10.8, 5.2, 1.2, (0.8, 1.1)),
                                         box(9.6, 4.4, 4.4, 10.2, 8, 7.4, 'chip'), box(10.6, 4.4, 5.6, 11.2, 7.4, 8.4, 'chip')],
        'fruit_and_cream': bowl('cream') + [box(5, 4.2, 5, 11, 5.2, 11, 'white'), box(6.2, 5.2, 6.2, 9.8, 6.2, 9.8, 'white'), *[b for x, z, y in ((4.6, 4.6, 4.9), (9.4, 5, 5.2), (7.2, 7.2, 6.2), (5, 9.2, 5))
                                            for b in (box(x, y - 0.4, z, x + 1.6, y + 1.2, z + 1.6, 'berry'), box(x + 0.5, y + 1.2, z + 0.5, x + 1.1, y + 1.6, z + 1.1, 'green'))],
                                            box(8.8, 5.1, 9.4, 10.4, 5.6, 10.6, 'honey')],
        # vaso y taza
        'lemonade': glass('lemonade') + [box(9.4, 5.4, 6.4, 12, 8, 7, 'lemon'), box(9.8, 5.8, 6.3, 11.6, 7.6, 7.1, 'lemonade'), box(6, 5.8, 8, 7.8, 6.3, 9.8, 'white'), *straw(7.4, 6.4, 'green')],
        'juice': glass('orange') + [box(4, 5.4, 8.6, 6.6, 8, 9.2, 'orange'), box(4.4, 5.8, 8.5, 6.2, 7.6, 9.3, 'lemon'), *straw(8.6, 7)],
        'smoothie': glass('smoothie') + [box(5.8, 5.8, 5.8, 10.2, 7.4, 10.2, 'pink'), box(6.8, 7.4, 6.8, 9.2, 8, 9.2, 'white'), box(7.4, 8, 7.4, 8.6, 9, 8.6, 'berry'), box(9.4, 7.4, 6.2, 10, 9, 6.8, 'rim')],
        'fruit_water': glass('water') + [box(5.3, 1.4, 5.3, 7, 3, 7, 'berry'), box(8.8, 3, 5.3, 10.7, 4.6, 6.6, 'lemon'), box(5.3, 3.8, 8.4, 6.6, 5.2, 10, 'orange'), box(9.3, 1, 8.4, 10.7, 2.4, 10, 'berry'),
                                         box(7, 5.8, 7, 9, 6.3, 9, 'white'), box(8.4, 6.3, 6, 9.8, 8, 6.4, 'green'), box(7, 5.8, 6, 8.4, 7.2, 6.4, 'herb')],
        'hot_chocolate': cup('choco') + [box(6, 5.2, 6, 7.8, 6.3, 7.8, 'white'), box(8.4, 5.2, 7.6, 10, 6.1, 9.2, 'pink'), box(6.4, 5.2, 8.6, 7.8, 6, 10, 'white'), box(8.8, 5.2, 5.8, 9.4, 8.6, 6.4, 'caramel')],
        # servilleta
        'toast': napkin() + [box(3, 0.25, 3.4, 10, 1.7, 11, 'crust'), box(3.6, 1.7, 4, 9.4, 1.8, 10.4, 'crumb'), box(6, 1.8, 5, 13, 3.2, 12.6, 'crust'), box(6.6, 3.2, 5.6, 12.4, 3.35, 12, 'crumb'),
                             box(8, 3.35, 7, 10.8, 4, 9.6, 'butter'), box(10, 3.35, 9.2, 11.6, 3.5, 11, 'butter')],
        'beef_taco': napkin() + taco(3) + taco(8.8),
        'skewers': napkin() + skewer(3) + skewer(7) + skewer(11),
        'cookies': napkin() + cookie(2.6, 0.25, 2.8, 'g1') + cookie(8.4, 0.25, 3.4, 'g2') + cookie(5, 0.25, 8.8, 'g3') + cookie(5.6, 1.6, 4.6, 'g4'),
        'brownie': napkin() + [b for x, y, z in ((2.8, 0.25, 3), (8.6, 0.25, 4), (5.4, 0.25, 9), (5.8, 3.25, 4.8)) for b in (
            box(x, y, z, x + 4.6, y + 2.4, z + 4.6, 'brownie'), box(x, y + 2.4, z, x + 4.6, y + 3, z + 4.6, 'choco'), box(x + 1.2, y + 3, z + 1.2, x + 2.4, y + 3.4, z + 2.2, 'crumb'))],
        'sweet_bread': napkin() + concha(2.2, 2.4, 'pink') + concha(7.6, 7.6, 'cream'),
        'churros': napkin() + [box(3 + k * 2.4, 0.25, 2.6, 4.7 + k * 2.4, 1.95, 12.6, 'churro') for k in range(4)] + [box(2.6, 1.95, 4 + k * 2.6, 12, 3.6, 5.7 + k * 2.6, 'churro') for k in range(3)]
                   + pile('churro', ['sugar'], 11, 3, 4, 12, 11, 3.55, 1.0, (0.1, 0.2)),
        'caramel_fruit': napkin() + candied(2.8, 3.2) + candied(8.4, 7.6),
        # -------------------------------------------------- la segunda tanda (0.5.0)
        'oatmeal': bowl('oat') + pile('avena', ['oat', 'cream', 'brownie', 'oat'], 12, 4.2, 4.2, 11.8, 11.8, 4.2, 1.5, (0.2, 0.5))
                   + [box(6, 4.2, 6, 7.4, 5.2, 7.4, 'orange'), box(8.6, 4.2, 7.8, 9.8, 5.1, 9, 'jam'), box(6.8, 4.2, 9.2, 8, 5, 10.4, 'berry')],
        'breakfast_sandwich': napkin() + [
            box(3.6, 0.25, 4, 12.4, 1.5, 12, 'crust', 'crumb'), box(3.2, 1.5, 3.6, 12.8, 1.9, 12.4, 'cheddar'), box(3.4, 1.9, 4.4, 12.6, 2.5, 6.2, 'bacon'),
            box(3.4, 1.9, 7, 12.6, 2.5, 8.8, 'bacon'), box(3.4, 1.9, 9.6, 12.6, 2.5, 11.4, 'bacon'), box(3.3, 2.5, 3.5, 12.5, 3, 12.2, 'white'),
            box(6.4, 3, 3.4, 9.6, 3.6, 6, 'yolk'), box(3.6, 3.6, 4, 12.4, 4.9, 12, 'crust'), box(4.2, 4.9, 4.6, 11.8, 5, 11.4, 'crumb'), box(7.7, 5, 7.7, 8.3, 8, 8.3, 'stick'),
            box(7.4, 8, 7.4, 8.6, 8.8, 8.6, 'green')],
        'seafood_broth': soup('sea_broth', 'marisco', ['nori', 'cream', 'herb', 'salmon'], 9) + [
            box(5, 4.2, 6, 8.4, 5.4, 7.2, 'salmon'), box(8.4, 4.4, 6, 9.4, 6.4, 7.2, 'salmon'), box(9.2, 6.4, 6.2, 10.4, 7, 7, 'red'),
            box(6.4, 4.2, 8.8, 9.4, 5.2, 10.2, 'salmon'), box(5.4, 4.4, 8.8, 6.4, 6, 10.2, 'salmon')],
        'ribs': plate() + [box(3.4, 0.6, 5, 12.6, 2.8, 11, 'ribs'), box(3.8, 2.8, 5.4, 12.2, 3.2, 10.6, 'honey', 'ribs'),
                           *[box(x, 1.3, 2.8, x + 0.9, 2.2, 5, 'bone') for x in (4, 6.2, 8.4, 10.6)], *[box(x, 2.9, 5.2, x + 0.4, 3.4, 10.8, 'char') for x in (5.3, 7.5, 9.7)],
                           *pile('costillas', ['green', 'herb'], 4, 5, 11.2, 11.6, 12.8, 0.6, 1.0, (0.4, 0.9))],
        'burger': plate() + [box(4, 0.6, 4, 12, 1.8, 12, 'bun'), box(3.6, 1.8, 3.6, 12.4, 2.3, 12.4, 'green'), box(4, 2.3, 4, 12, 3.7, 12, 'beef'),
                             box(3.8, 3.7, 3.8, 12.2, 4.1, 12.2, 'cheddar'), box(5, 3, 3.7, 7, 3.8, 4.1, 'cheddar'), box(9, 3.2, 3.7, 10.4, 3.8, 4.1, 'cheddar'),
                             box(4.2, 4.1, 4.2, 11.8, 4.5, 11.8, 'white')] + bun_top(4.5),
        'pizza': napkin() + [box(2.6, 0.25, 4, 13.4, 1, 12, 'crust'), box(4, 0.25, 2.6, 12, 0.98, 13.4, 'crust'), box(3.4, 1, 4.4, 12.6, 1.4, 11.6, 'cheddar'),
                             box(4.4, 1, 3.4, 11.6, 1.38, 12.6, 'cheddar'), *[box(x, 1.3, z, x + 1.8, 1.7, z + 1.8, 'red') for x, z in ((4.6, 5), (8.8, 4.4), (6.6, 7.4), (10, 8), (5, 9.8), (8.4, 10.2))],
                             *pile('pizza', ['herb', 'green'], 6, 4.4, 4.4, 11.6, 11.6, 1.4, 1.2, (0.15, 0.3)), *[box(7.8, 1.4, z, 8.1, 1.5, z + 2, 'crust') for z in (3.6, 10.4)]],
        'pasta': plate() + pile('pasta1', ['noodle', 'butter', 'noodle'], 18, 3.6, 3.6, 12.6, 12.6, 0.6, 1.7, (0.9, 1.7)) + pile('pasta2', ['noodle', 'butter'], 6, 5, 5, 11, 11, 1.8, 1.9, (0.8, 1.3))
                 + [box(6, 3, 6, 10, 3.9, 10, 'tomato'), box(6.8, 3.9, 6.8, 9.2, 4.5, 9.2, 'tomato'), box(7.4, 4.5, 7.4, 8.8, 4.8, 8, 'herb'), box(8, 4.5, 8.1, 8.8, 5, 8.9, 'green')],
        'lasagna': plate() + slab([(0.7, 'noodle'), (0.7, 'salsa'), (0.4, 'cream'), (0.7, 'noodle'), (0.7, 'salsa'), (0.4, 'cream'), (0.7, 'noodle')], 4, 4.4, 12, 11.6)
                   + [box(3.8, 4.9, 4.2, 12.2, 5.4, 11.8, 'cheddar'), box(5, 3.8, 4.1, 6.4, 5, 4.4, 'cheddar'), box(9, 4.2, 4.1, 10, 5, 4.4, 'cheddar'),
                      *pile('lasana', ['roast', 'crust'], 5, 4.6, 5, 11.4, 11.2, 5.4, 1.5, (0.05, 0.12)), box(7.4, 5.4, 7.4, 8.8, 5.8, 8.6, 'herb')],
        'chicken_taco': napkin() + stuffed(3, 'roast', 'tp', ['roast', 'onion', 'green', 'salsa', 'onion']) + stuffed(8.8, 'roast', 'tp', ['roast', 'onion', 'green', 'salsa', 'onion']),
        'fish_taco': napkin() + stuffed(3, 'batter', 'tf', ['batter', 'avocado', 'white', 'avocado']) + stuffed(8.8, 'batter', 'tf', ['batter', 'avocado', 'white', 'avocado']),
        'burrito': napkin() + [
            box(2.4, 0.25, 4, 13, 3.4, 7.2, 'wrap'), box(2.4, 0.6, 3.7, 12.8, 3, 7.5, 'wrap'), box(2, 0.2, 3.6, 7, 3.6, 7.6, 'foil'), box(13, 0.8, 4.4, 13.3, 2.9, 6.8, 'beef'), box(13, 1.2, 4.8, 13.4, 2.1, 5.8, 'bean'),
            box(3, 0.25, 9, 13.6, 3.4, 12.2, 'wrap'), box(3.2, 0.6, 8.7, 13.4, 3, 12.5, 'wrap'), box(8.6, 0.2, 8.6, 13.8, 3.6, 12.6, 'foil'), box(2.7, 0.8, 9.4, 3, 2.9, 11.8, 'beef'), box(2.6, 1.4, 10, 3, 2.3, 11, 'rice')],
        'tamales': napkin() + [b for x, z, open_ in ((2.6, 3, True), (6.6, 4, False), (10.2, 3, False)) for b in (
            box(x, 0.25, z, x + 3, 2.4, z + 8.4, 'husk'), box(x + 0.4, 2.4, z + 0.4, x + 2.6, 2.9, z + 8, 'chip' if open_ else 'husk'),
            box(x + 0.6, 0.6, z - 1, x + 2.4, 1.6, z, 'husk'), box(x - 0.1, 0.4, z + 2 + 0.1, x + 3.1, 3, z + 2.7, 'twine'), *([] if open_ else [box(x - 0.1, 0.4, z + 5.6, x + 3.1, 3, z + 6.2, 'twine')]))],
        'enchiladas': plate() + [b for k in range(3) for b in (box(3.4, 0.6, 3.6 + k * 3.1, 12.6, 2.6, 6.3 + k * 3.1, 'tortilla'), box(4.4, 2.6, 3.5 + k * 3.1, 11.6, 3, 6.4 + k * 3.1, 'salsa'))]
                      + pile('enchiladas', ['white', 'onion', 'white', 'green'], 9, 4.6, 4, 11.4, 12, 3, 1.4, (0.2, 0.6)),
        'pozole': soup('red_broth', 'pozole', ['rice', 'cream', 'rice', 'lamb', 'red'], 12) + [box(5, 4.4, 8.6, 8.2, 5.8, 11, 'avocado'), box(5.6, 5.8, 9, 7.6, 6.3, 10.6, 'green'), box(9.4, 4.4, 5, 11, 5.4, 6.6, 'red'), box(9.7, 5.4, 5.3, 10.7, 5.5, 6.3, 'white')],
        'guacamole': bowl('avocado') + pile('guaca', ['avocado', 'green', 'avocado', 'tomato', 'onion'], 15, 4.2, 4.2, 11.8, 11.8, 4.2, 1.5, (0.5, 1.2))
                     + [box(9.8, 4.4, 4.4, 10.4, 8, 7.6, 'chip'), box(10.8, 4.4, 5.8, 11.4, 7.4, 8.8, 'chip'), box(5, 4.4, 10.6, 8, 7.2, 11.2, 'chip')],
        'mexican_rice': bowl('carrot') + pile('arroz1', ['carrot', 'orange', 'carrot', 'yolk'], 18, 4.2, 4.2, 11.8, 11.8, 4.2, 1.5, (0.5, 1.1)) + pile('arroz2', ['orange', 'green', 'carrot', 'herb'], 6, 5.4, 5.4, 10.6, 10.6, 5.1, 1.7, (0.5, 1)),
        'sushi': plate() + maki(3.4, 3.6) + maki(6.8, 3.4, core='avocado') + maki(10, 4) + nigiri(4, 7.8) + nigiri(7.4, 7.6) + [box(10.6, 0.6, 8.4, 12.4, 1.6, 10.2, 'rim'), box(10.9, 1.6, 8.7, 12.1, 1.7, 9.9, 'ink')],
        'ramen': soup('soy_broth', 'ramen', ['noodle', 'butter', 'noodle', 'green'], 10) + [
            box(4.6, 4.3, 4.6, 7.4, 5.2, 6.8, 'white'), box(5.2, 5.2, 5, 6.8, 5.5, 6.4, 'yolk'), box(8, 4.3, 4.4, 11.4, 5, 7, 'lamb'), box(8.6, 4.4, 9.8, 11.4, 7.8, 10.4, 'nori'),
            box(5, 4.3, 9, 6.6, 5.1, 10.6, 'mushroom'), box(3, 5.3, 7.7, 13.4, 5.8, 8.2, 'red'), box(3, 5.3, 8.6, 13.4, 5.8, 9.1, 'red')],
        'fried_rice': bowl('oat') + pile('frito1', ['oat', 'crumb', 'oat', 'egg'], 17, 4.2, 4.2, 11.8, 11.8, 4.2, 1.5, (0.5, 1.2)) + pile('frito2', ['crumb', 'carrot', 'green', 'egg', 'oat'], 8, 5.2, 5.2, 10.8, 10.8, 5.2, 1.6, (0.5, 1)),
        'dumplings': plate() + dumpling(3.6, 3.8) + dumpling(8.4, 4) + dumpling(3.8, 7.4) + dumpling(8.6, 7.6) + dumpling(6, 5.8, 2.6) + [box(6, 0.6, 10.8, 9, 1.4, 12.6, 'rim'), box(6.4, 1.4, 11.2, 8.6, 1.5, 12.2, 'ink')],
        'stir_fried_noodles': bowl('soba') + pile('wok1', ['soba', 'soba', 'honey'], 16, 4.2, 4.2, 11.8, 11.8, 4.2, 1.5, (0.5, 1.3)) + pile('wok2', ['chicken', 'green', 'carrot', 'soba'], 8, 5, 5, 11, 11, 5.2, 1.7, (0.5, 1.1))
                              + [box(4, 6.4, 6.8, 14, 6.9, 7.3, 'red'), box(4, 6.4, 8.2, 14, 6.9, 8.7, 'red')],
        'tempura': plate() + [b for x, z, y, tip in ((3.6, 4, 0.6, 'purple'), (6.4, 3.6, 0.6, 'green'), (9.4, 4, 0.6, 'purple'), (5, 4.6, 2.2, 'green'), (8, 4.4, 2.2, 'purple')) for b in (
            box(x, y, z, x + 2.2, y + 1.6, z + 6, 'batter'), box(x + 0.3, y + 0.3, z + 6, x + 1.9, y + 1.3, z + 7, tip))] + [box(10, 0.6, 11, 12, 1.4, 12.6, 'rim'), box(10.4, 1.4, 11.3, 11.6, 1.5, 12.3, 'ink')],
        'rice_balls': napkin() + [b for x, z in ((2.8, 3), (8.2, 4), (5.2, 8.6)) for b in (
            box(x, 0.25, z, x + 4.8, 2, z + 2.8, 'rice'), box(x + 0.7, 2, z + 0.1, x + 4.1, 3.6, z + 2.7, 'rice'), box(x + 1.5, 3.6, z + 0.3, x + 3.3, 4.8, z + 2.5, 'rice'),
            box(x + 1.4, 0.25, z - 0.2, x + 3.4, 2.4, z + 3, 'nori'))],
        'curry': bowl('curry') + [box(4.1, 4.2, 4.1, 7.8, 5.2, 11.9, 'rice')] + pile('curry1', ['rice', 'white'], 7, 4.2, 4.6, 7.6, 11.6, 5.2, 1.6, (0.3, 0.9))
                 + pile('curry2', ['chicken', 'potato', 'carrot', 'chicken', 'green'], 7, 8.2, 4.4, 11.8, 11.6, 4.2, 1.7, (0.5, 1)),
        'tart': tart('egg', [b for x, z, m in ((4.6, 4.6, 'berry'), (7.2, 4.4, 'orange'), (9.8, 4.6, 'purple'), (4.4, 7.2, 'orange'), (7.1, 7.1, 'berry'), (9.9, 7.2, 'berry'), (4.6, 9.8, 'purple'), (7.2, 9.9, 'berry'), (9.8, 9.8, 'orange'))
                             for b in (box(x, 2.5, z, x + 1.7, 3.6, z + 1.7, m),)]),
        'ice_cream': bowl('cream') + [box(4.4, 4.2, 4.6, 8, 7, 8.2, 'cream'), box(4.9, 7, 5.1, 7.5, 7.7, 7.7, 'cream'), box(8.2, 4.2, 4.8, 11.6, 6.8, 8.2, 'ice_pink'), box(8.7, 6.8, 5.3, 11.1, 7.5, 7.7, 'ice_pink'),
                                      box(6.2, 4.2, 8.3, 9.8, 6.8, 11.8, 'choco'), box(6.7, 6.8, 8.8, 9.3, 7.5, 11.3, 'choco'), box(10.2, 5, 9, 10.9, 9, 11.4, 'cookie'), box(5.6, 7.7, 5.8, 6.8, 8.7, 7, 'berry')],
        'pudding': plate() + [box(3.6, 0.6, 3.6, 12.4, 0.9, 12.4, 'caramel'), box(4.4, 0.9, 4.4, 11.6, 2.6, 11.6, 'egg'), box(4.8, 2.6, 4.8, 11.2, 4.2, 11.2, 'egg'), box(5, 4.2, 5, 11, 4.9, 11, 'caramel'),
                              box(5.6, 3, 4.6, 6.4, 4.4, 4.9, 'caramel'), box(8.8, 2.4, 4.3, 9.6, 4.4, 4.9, 'caramel'), box(11.1, 3.2, 6.6, 11.4, 4.4, 7.6, 'caramel'), box(7.2, 4.9, 7.2, 8.8, 5.8, 8.8, 'white')],
        'coffee': cup('coffee') + [box(6.4, 5.2, 6.8, 9.6, 5.4, 9.2, 'crumb'), box(7.2, 5.4, 7.4, 8.8, 5.5, 8.6, 'coffee')],
        'tea': cup('tea') + [box(6.4, 5.2, 7, 8, 5.4, 8, 'green'), box(8.2, 5.2, 8.2, 9.4, 5.35, 9.4, 'lemon'), box(4, 4, 6.4, 4.3, 6.3, 6.6, 'white'), box(3.6, 2.6, 5.8, 4.1, 4.2, 7.2, 'green')],
        'spark_tonic': glass('spark') + [box(5.6, 1.4, 5.3, 6.6, 3, 6.3, 'ember'), box(8.6, 3, 9.4, 9.8, 4.4, 10.7, 'ember'), box(7.2, 2, 5.3, 8, 4.4, 5.9, 'white'), box(7, 5.8, 7, 9, 6.4, 9, 'orange'), box(9.4, 5.4, 6.4, 12, 8, 7, 'orange'), *straw(6.4, 8.6)],
        'moon_infusion': cup('moon') + [box(6.6, 5.2, 6.6, 9.4, 5.6, 9.4, 'water'), box(7.2, 5.6, 7.2, 8.8, 6.2, 8.8, 'white'), box(7.7, 6.2, 7.7, 8.3, 6.7, 8.3, 'spark')],
        'explorer_ration': napkin() + [box(3, 0.25, 4, 13, 4, 12, 'leaf'), box(3.4, 4, 4.4, 12.6, 4.6, 11.6, 'leaf'), box(2.8, 0.25, 7.2, 13.2, 4.8, 8.8, 'twine'), box(7.2, 0.25, 3.8, 8.8, 4.8, 12.2, 'twine'),
                                       box(5.6, 4.8, 7.4, 7.6, 6, 8.6, 'twine'), box(8.4, 4.8, 7.4, 10.4, 6, 8.6, 'twine'), box(7.5, 4.8, 7.5, 8.5, 5.6, 8.5, 'red')],
        'miner_ration': napkin() + [box(2.6, 0.25, 4, 13.4, 3.6, 12, 'tin'), box(2.4, 3.6, 3.8, 13.6, 4.4, 12.2, 'foil'), box(2.6, 4.4, 4, 13.4, 5.2, 12, 'tin'), box(6, 5.2, 7.4, 6.8, 7, 8.6, 'tin'), box(9.2, 5.2, 7.4, 10, 7, 8.6, 'tin'),
                                    box(6, 7, 7.4, 10, 7.8, 8.6, 'stick'), box(4, 2.6, 3.6, 5.4, 4.6, 4, 'butter'), box(10.6, 2.6, 3.6, 12, 4.6, 4, 'butter')],
        'warrior_meal': plate() + [box(3.4, 0.6, 4.4, 9.4, 2.4, 9.6, 'beef'), *[box(x, 2.3, 4.6, x + 0.6, 2.55, 9.4, 'char') for x in (4.2, 6, 7.8)], box(5, 2.5, 5.4, 9, 2.9, 9, 'white'), box(6, 2.9, 6.2, 8, 3.8, 8.2, 'yolk'),
                                   *pile('papas', ['potato', 'roast', 'potato'], 10, 3.6, 10, 12.4, 12.8, 0.6, 1.4, (0.8, 1.6)), box(10, 0.6, 4.6, 12.6, 1.4, 7.4, 'ember'), box(10.5, 1.4, 5.1, 12.1, 2, 6.9, 'ember')],
        'revitalizing_soup': soup('broth', 'vida', ['spinach', 'yolk', 'green', 'butter'], 12) + [box(6, 4.3, 6, 8, 5.6, 8, 'yolk'), box(8.6, 4.3, 8.4, 10.2, 5.4, 10, 'yolk'), box(5, 4.3, 9, 7, 5, 11, 'spinach')],
        'focus_infusion': cup('honey') + [box(6, 5.2, 7.4, 10, 5.5, 8.6, 'moon'), box(7.4, 5.2, 6, 8.6, 5.48, 10, 'moon'), box(7.3, 5.5, 7.3, 8.7, 6.1, 8.7, 'cream'), box(9.4, 5.2, 5.8, 9.9, 8.8, 6.3, 'stick')],
        'endurance_meal': bowl('rice') + rice('aguante', 10, 4.2, 4.2, 8, 11.8) + [
            box(8.2, 4.3, 4.6, 10.6, 5.6, 9, 'fish', 'fish', 'belly'), box(8.8, 5.4, 5.2, 9.2, 5.8, 8.4, 'char'), box(8.4, 4.3, 9, 10.2, 5.2, 10.2, 'fish'),
            box(5, 5.4, 5, 7.4, 6, 7.2, 'white'), box(5.6, 6, 5.6, 6.8, 6.5, 6.6, 'yolk'), box(4.8, 5.4, 9, 7.8, 6.1, 9.8, 'avocado'), box(4.8, 5.4, 10.2, 7.8, 6, 11, 'avocado')],
        'arcane_meal': tart('lilac', [*pile('arcano', ['lilac', 'moon', 'mushroom', 'lilac'], 9, 4.2, 4.2, 11.8, 11.8, 2.5, 1.7, (0.4, 1.1)), box(7, 3, 7, 9, 5, 9, 'water'), box(7.5, 5, 7.5, 8.5, 6.4, 8.5, 'white'),
                                      box(5, 3, 9.6, 6, 4.6, 10.6, 'spark'), box(10, 3, 5.4, 11, 4.4, 6.4, 'spark')]),
    }


def everything():
    plain = dishes()
    return {**plain, 'bottle': bottle(), **feasts(plain)}


def main():
    texture = OUT / 'textures' / 'item' / 'served.png'
    e.sheet().save(texture)
    made = everything()
    for sid, boxes in made.items():
        for b in boxes:
            b['a'], b['b'] = (tuple(round(v, 2) for v in b[corner]) for corner in 'ab')
        model = e.model(boxes, 'served')
        del model['display']  # solo se ve en un ItemDisplay, que no usa ninguna postura
        write_json(OUT / 'models' / 'served' / f'{sid}.json', model)
        write_json(OUT / 'items' / 'served' / f'{sid}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:served/{sid}'}})
    print(f'{len(made)} platos en {OUT}')


def lamina():
    images = [(sid, e.render(boxes, 9)) for sid, boxes in everything().items()]
    w, full = images[0][1].size
    top = full - 200  # el render deja sitio para una estación entera
    rows = (len(images) + 9) // 10
    out = Image.new('RGBA', (10 * w, rows * 200), (222, 192, 146, 255))
    d = ImageDraw.Draw(out)
    for k, (sid, im) in enumerate(images):
        x, y = k % 10 * w, k // 10 * 200
        out.alpha_composite(im.crop((0, top, w, full)), (x, y))
        d.text((x + 8, y + 184), sid, fill=INK)
    return out


if __name__ == '__main__':
    if '--lamina' in sys.argv:
        lamina().save(ART / 'platos.png')
    else:
        main()
