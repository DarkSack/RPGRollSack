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
        ('smoothie', (240, 106, 150), 0.07), ('water', (150, 212, 244), 0.06)):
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
    out = [box(5, 0, 5, 11, 0.6, 11, 'mug'), *ring(4.5, 4.5, 11.5, 11.5, 0.6, 2.6, 'mug'), *ring(4.4, 4.4, 11.6, 11.6, 2.6, 3.6, 'red', 0.9),
           *ring(4.5, 4.5, 11.5, 11.5, 3.6, 6, 'mug'), box(11.6, 4.4, 7.4, 13.6, 5.2, 8.6, 'mug'), box(12.8, 2.2, 7.4, 13.6, 4.4, 8.6, 'mug'),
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
    }


def main():
    texture = OUT / 'textures' / 'item' / 'served.png'
    e.sheet().save(texture)
    made = dishes()
    for sid, boxes in made.items():
        for b in boxes:
            b['a'], b['b'] = (tuple(round(v, 2) for v in b[corner]) for corner in 'ab')
        model = e.model(boxes, 'served')
        del model['display']  # solo se ve en un ItemDisplay, que no usa ninguna postura
        write_json(OUT / 'models' / 'served' / f'{sid}.json', model)
        write_json(OUT / 'items' / 'served' / f'{sid}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:served/{sid}'}})
    print(f'{len(made)} platos en {OUT}')


def lamina():
    images = [(sid, e.render(boxes, 9)) for sid, boxes in dishes().items()]
    w, full = images[0][1].size
    top = full - 200  # el render deja sitio para una estación entera
    out = Image.new('RGBA', (7 * w, 5 * 200), (222, 192, 146, 255))
    d = ImageDraw.Draw(out)
    for k, (sid, im) in enumerate(images):
        x, y = k % 7 * w, k // 7 * 200
        out.alpha_composite(im.crop((0, top, w, full)), (x, y))
        d.text((x + 8, y + 184), sid, fill=INK)
    return out


if __name__ == '__main__':
    if '--lamina' in sys.argv:
        lamina().save(ART / 'platos.png')
    else:
        main()
