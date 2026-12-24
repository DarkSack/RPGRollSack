"""Iconos de los objetos propios de RPGRoll-Traders (items.yml), dentro del pack del jar (namespace rpgroll_traders).

Uno por id de items.yml, más «contrato» (el papel de los encargos). La luz viene de arriba a la izquierda y el contorno es
el color más oscuro de cada material, como los ítems de Minecraft. El mapa, al señalar a alguien, usa la aguja del juego.

Desde la raíz del repo:

    python -I tools/traders/items.py [vista previa .png]
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

NS = 'rpgroll_traders'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'traders' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

CREAM, CREAM_DARK, INK = (244, 228, 190), (212, 184, 136), (70, 48, 38)
TEAL, TEAL_DARK, TEAL_LIGHT = (44, 140, 136), (24, 84, 88), (108, 204, 188)
RED, RED_DARK = (200, 56, 52), (120, 28, 36)
WOOD, WOOD_DARK, WOOD_LIGHT = (150, 98, 60), (84, 50, 34), (190, 136, 84)
BRASS, BRASS_DARK, BRASS_LIGHT = (216, 164, 72), (120, 80, 32), (252, 220, 132)


def coin(light, base, dark, outline):
    """Moneda con una lona de mercader acuñada."""
    def draw(d):
        d.ellipse([2, 2, 13, 13], fill=base, outline=outline)
        d.arc([3, 3, 12, 12], 150, 290, fill=light)
        d.arc([3, 3, 12, 12], 330, 110, fill=dark)
        d.polygon([(7, 4), (8, 4), (11, 7), (4, 7)], fill=light)
        d.line([(4, 8), (11, 8)], fill=dark)
        d.line([(5, 9), (5, 11)], fill=dark)
        d.line([(10, 9), (10, 11)], fill=dark)
        d.line([(7, 9), (8, 9)], fill=light)
        d.point((5, 4), fill=(255, 255, 255))
    return draw


def void_coin(d):
    """Moneda oscura con un ojo del End y un borde partido."""
    d.ellipse([2, 2, 13, 13], fill=(58, 34, 92), outline=(20, 10, 36))
    d.arc([3, 3, 12, 12], 150, 290, fill=(168, 110, 224))
    d.arc([3, 3, 12, 12], 330, 110, fill=(38, 20, 62))
    d.polygon([(4, 8), (7, 5), (8, 5), (11, 8), (8, 10), (7, 10)], fill=(126, 226, 178), outline=(30, 92, 84))
    d.rectangle([7, 6, 8, 9], fill=(20, 10, 36))
    d.point((6, 6), fill=(224, 255, 236))
    for x, y in ((13, 5), (12, 4), (13, 6)):
        d.point((x, y), fill=(0, 0, 0, 0))
    d.point((15, 3), fill=(168, 110, 224))
    d.point((14, 2), fill=(58, 34, 92))


def seal(d):
    """Lacre verde con un pico, en su cordón."""
    d.line([(5, 1), (7, 4)], fill=BRASS_DARK)
    d.line([(10, 1), (8, 4)], fill=BRASS)
    d.ellipse([2, 3, 13, 14], fill=(58, 132, 62), outline=(22, 60, 38))
    for x, y in ((2, 5), (13, 11), (4, 14), (12, 4)):
        d.point((x, y), fill=(22, 60, 38))
    d.arc([3, 4, 12, 13], 150, 290, fill=(122, 196, 98))
    d.arc([5, 6, 10, 12], 190, 350, fill=(206, 232, 160), width=1)
    d.line([(8, 7), (7, 11)], fill=(206, 232, 160))


def coupon(d):
    """Vale troquelado con un tanto por ciento."""
    d.rectangle([1, 4, 14, 12], fill=CREAM, outline=(38, 92, 48))
    d.rectangle([2, 5, 4, 11], fill=(92, 184, 92))
    d.line([(5, 5), (5, 11)], fill=CREAM_DARK)
    for x in (1, 14):
        d.point((x, 8), fill=(0, 0, 0, 0))
        d.point((2 if x == 1 else 13, 8), fill=(38, 92, 48))
    d.line([(7, 10), (11, 6)], fill=RED)
    d.rectangle([7, 6, 8, 7], fill=RED)
    d.rectangle([11, 9, 12, 10], fill=RED)
    d.line([(6, 5), (12, 5)], fill=(255, 250, 230))


def compass(d):
    """Mapa plegado con una brújula encima."""
    d.polygon([(1, 3), (5, 2), (10, 3), (14, 2), (14, 12), (10, 13), (5, 12), (1, 13)], fill=CREAM, outline=INK)
    d.line([(5, 3), (5, 11)], fill=CREAM_DARK)
    d.line([(10, 4), (10, 12)], fill=CREAM_DARK)
    for p in ((2, 10), (3, 9), (4, 9)):
        d.point(p, fill=RED)
    d.line([(2, 5), (3, 5)], fill=TEAL)
    d.ellipse([6, 5, 14, 13], fill=(84, 60, 104), outline=BRASS_DARK)
    d.arc([6, 5, 14, 13], 140, 300, fill=BRASS_LIGHT)
    d.line([(10, 9), (12, 7)], fill=(240, 112, 220))
    d.line([(10, 9), (8, 11)], fill=(206, 198, 224))


def bag(d):
    """Saco de cuero atado con un cordón turquesa."""
    d.polygon([(5, 1), (7, 2), (9, 1), (11, 2), (10, 5), (5, 5)], fill=(190, 130, 76), outline=WOOD_DARK)
    d.polygon([(5, 6), (10, 6), (13, 10), (13, 13), (11, 14), (4, 14), (2, 13), (2, 10)], fill=(170, 110, 62), outline=WOOD_DARK)
    d.line([(4, 5), (11, 5)], fill=TEAL_LIGHT)
    d.line([(11, 6), (12, 8)], fill=TEAL)
    d.line([(4, 9), (4, 12)], fill=(212, 154, 96))
    d.line([(5, 8), (6, 7)], fill=(212, 154, 96))
    d.line([(11, 10), (11, 13)], fill=(126, 78, 46))
    d.rectangle([6, 9, 9, 12], fill=BRASS, outline=BRASS_DARK)
    d.point((7, 10), fill=BRASS_LIGHT)


def book(d):
    """Libro turquesa con una tienda en la tapa."""
    d.rectangle([2, 1, 13, 14], fill=TEAL, outline=(14, 48, 54))
    d.rectangle([2, 1, 4, 14], fill=TEAL_DARK, outline=(14, 48, 54))
    d.line([(5, 2), (12, 2)], fill=TEAL_LIGHT)
    d.rectangle([4, 12, 13, 13], fill=CREAM)
    d.line([(4, 13), (13, 13)], fill=CREAM_DARK)
    d.polygon([(8, 4), (9, 4), (12, 8), (5, 8)], fill=CREAM)
    for x in (6, 9, 11):
        d.point((x, 8), fill=RED)
    d.line([(8, 5), (8, 7)], fill=RED)
    d.line([(6, 9), (6, 10)], fill=BRASS)
    d.line([(11, 9), (11, 10)], fill=BRASS)


def notice_board(roof, roof_dark, roof_light):
    """Tablón con notas bajo un tejadillo del color de su tablero."""
    def draw(d):
        d.rectangle([2, 4, 3, 15], fill=WOOD, outline=WOOD_DARK)
        d.rectangle([12, 4, 13, 15], fill=WOOD, outline=WOOD_DARK)
        d.rectangle([2, 4, 13, 12], fill=WOOD, outline=WOOD_DARK)
        d.line([(3, 8), (12, 8)], fill=(120, 76, 46))
        d.polygon([(0, 4), (3, 1), (12, 1), (15, 4)], fill=roof, outline=roof_dark)
        d.line([(4, 2), (11, 2)], fill=roof_light)
        d.rectangle([4, 6, 6, 10], fill=CREAM)
        d.rectangle([9, 6, 11, 8], fill=CREAM)
        d.rectangle([8, 9, 10, 11], fill=CREAM_DARK)
        for x, y in ((5, 6), (10, 6), (9, 9)):
            d.point((x, y), fill=RED)
        for x, y in ((5, 8), (10, 8)):
            d.point((x, y), fill=INK)
    return draw


def camp(d):
    """Tienda de lona a rayas con un farol."""
    d.polygon([(8, 1), (15, 13), (0, 13)], fill=TEAL, outline=(14, 48, 54))
    d.polygon([(7, 3), (4, 12), (2, 12)], fill=CREAM)
    d.polygon([(8, 3), (11, 12), (13, 12)], fill=CREAM_DARK)
    d.polygon([(7, 6), (8, 6), (10, 13), (5, 13)], fill=(44, 28, 34))
    d.rectangle([7, 9, 8, 11], fill=(255, 196, 84))
    d.point((7, 9), fill=(255, 240, 180))
    d.line([(8, 0), (8, 2)], fill=BRASS)
    d.line([(9, 0), (10, 1)], fill=RED)
    d.line([(0, 14), (15, 14)], fill=WOOD_DARK)


def contract(d):
    """Pergamino con lacre."""
    d.rectangle([3, 2, 12, 13], fill=CREAM, outline=INK)
    d.rectangle([1, 1, 14, 3], fill=CREAM_DARK, outline=INK)
    d.rectangle([1, 12, 14, 14], fill=CREAM_DARK, outline=INK)
    d.line([(2, 2), (12, 2)], fill=(255, 244, 214))
    for y, x1 in ((5, 10), (7, 10), (9, 7)):
        d.line([(5, y), (x1, y)], fill=(150, 112, 80))
    d.ellipse([8, 8, 12, 12], fill=RED, outline=RED_DARK)
    d.point((9, 9), fill=(248, 132, 112))


def stand(d):
    """Mostrador con toldo a rayas y mercancía encima."""
    for x in (2, 13):
        d.line([(x, 5), (x, 10)], fill=WOOD_DARK)
    for n, x in enumerate(range(1, 14, 3)):
        color, shade = (TEAL, TEAL_DARK) if n % 2 == 0 else (CREAM, CREAM_DARK)
        d.rectangle([x, 1, min(x + 2, 14), 4], fill=color)
        d.line([(x, 5), (min(x + 2, 14), 5)], fill=shade)
    d.line([(1, 0), (14, 0)], fill=WOOD_DARK)
    d.line([(1, 1), (14, 1)], fill=TEAL_LIGHT)
    for x, light, base in ((4, BRASS_LIGHT, BRASS), (7, (248, 132, 112), RED), (10, (168, 216, 104), (104, 168, 66))):
        d.rectangle([x, 8, x + 1, 9], fill=base)
        d.point((x, 8), fill=light)
    d.rectangle([1, 10, 14, 15], fill=WOOD, outline=WOOD_DARK)
    d.line([(2, 11), (13, 11)], fill=WOOD_LIGHT)
    d.line([(2, 13), (13, 13)], fill=(120, 76, 46))
    for x in (5, 10):
        d.line([(x, 12), (x, 14)], fill=(120, 76, 46))


def chest(d):
    """Barril visto de frente, con aros de latón y una etiqueta con flecha."""
    d.rectangle([2, 1, 13, 14], fill=WOOD, outline=WOOD_DARK)
    for x in (5, 8, 10):
        d.line([(x, 2), (x, 13)], fill=(120, 76, 46))
    d.line([(3, 2), (3, 13)], fill=WOOD_LIGHT)
    for y in (3, 12):
        d.line([(2, y), (13, y)], fill=BRASS)
        d.point((3, y), fill=BRASS_LIGHT)
        d.point((13, y), fill=BRASS_DARK)
    d.rectangle([5, 5, 10, 10], fill=CREAM, outline=INK)
    d.line([(7, 6), (7, 9)], fill=TEAL)
    d.line([(8, 6), (8, 9)], fill=TEAL)
    d.point([(6, 7), (9, 7)], fill=TEAL_DARK)


def license(d):
    """Documento con orla turquesa, una balanza y un sello de latón."""
    d.rectangle([2, 1, 13, 14], fill=CREAM, outline=INK)
    d.rectangle([3, 2, 12, 13], outline=TEAL)
    d.line([(5, 4), (10, 4)], fill=INK)
    d.line([(5, 6), (10, 6)], fill=CREAM_DARK)
    d.line([(5, 8), (8, 8)], fill=CREAM_DARK)
    d.polygon([(9, 12), (8, 15), (10, 14)], fill=RED_DARK)
    d.polygon([(11, 12), (13, 15), (11, 14)], fill=RED)
    d.ellipse([8, 8, 13, 13], fill=BRASS, outline=BRASS_DARK)
    d.point([(10, 9), (9, 10)], fill=BRASS_LIGHT)


def whistle(d):
    """Silbato de hueso con anilla y cordón rojo."""
    d.line([(11, 1), (14, 4)], fill=RED)
    d.line([(14, 5), (13, 8)], fill=RED_DARK)
    d.arc([8, 1, 12, 5], 0, 360, fill=BRASS)
    d.point((9, 2), fill=BRASS_LIGHT)
    d.polygon([(1, 5), (10, 5), (13, 8), (13, 11), (10, 14), (7, 14), (4, 11), (4, 9), (1, 9)], fill=CREAM, outline=INK)
    d.line([(2, 6), (9, 6)], fill=(255, 250, 230))
    d.line([(8, 13), (10, 13)], fill=CREAM_DARK)
    d.line([(12, 9), (12, 11)], fill=CREAM_DARK)
    d.rectangle([5, 5, 6, 7], fill=INK)
    d.ellipse([7, 8, 11, 12], fill=CREAM_DARK, outline=(150, 112, 80))
    d.point((9, 10), fill=INK)


ITEMS = {
    'moneda_cobre': coin((250, 178, 130), (212, 118, 76), (156, 74, 48), (88, 38, 30)),
    'moneda_plata': coin((250, 252, 255), (196, 204, 214), (138, 148, 164), (66, 72, 88)),
    'moneda_oro': coin((255, 244, 160), (246, 200, 62), (202, 138, 36), (110, 66, 22)),
    'moneda_vacio': void_coin,
    'sello_gremio': seal,
    'cupon': coupon,
    'mapa': compass,
    'bolsa': bag,
    'catalogo': book,
    'tablero_campo': notice_board((104, 168, 66), (40, 78, 36), (168, 216, 104)),
    'tablero_mina': notice_board((118, 124, 138), (52, 54, 66), (176, 184, 196)),
    'tablero_cocina': notice_board((226, 132, 52), (122, 62, 28), (252, 190, 110)),
    'tablero_caza': notice_board((166, 58, 50), (78, 26, 32), (222, 112, 92)),
    'silbato': whistle,
    'campamento': camp,
    'puesto_comercial': stand,
    'licencia': license,
    'cofre_comercial': chest,
    'contrato': contract,
}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8', newline='\n')


def definition(name):
    own = {'type': 'minecraft:model', 'model': f'{NS}:{name}'}
    if name != 'mapa':
        return {'model': own}
    # Orientado: la aguja del juego, con los mismos cortes que items/compass.json de Minecraft.
    needle = lambda n: {'type': 'minecraft:model', 'model': f'minecraft:item/compass_{n % 32:02d}'}
    return {'model': {
        'type': 'minecraft:condition', 'property': 'minecraft:has_component', 'component': 'minecraft:lodestone_tracker',
        'on_true': {'type': 'minecraft:range_dispatch', 'property': 'minecraft:compass', 'target': 'lodestone', 'scale': 32.0,
                    'entries': [{'threshold': 0.0 if n == 0 else n - 0.5, 'model': needle(16 + n)} for n in range(33)]},
        'on_false': own}}


def main(preview_file):
    sheet = Image.new('RGBA', (6 * 76 + 12, (len(ITEMS) + 5) // 6 * 76 + 12), (54, 54, 60, 255))
    for n, (name, draw) in enumerate(ITEMS.items()):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        draw(ImageDraw.Draw(im))
        tex = OUT / 'textures' / 'item' / f'{name}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        write_json(OUT / 'models' / f'{name}.json',
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}})
        write_json(OUT / 'items' / f'{name}.json', definition(name))
        sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), (12 + n % 6 * 76, 12 + n // 6 * 76))
    preview_file.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(preview_file)
    print(f'{len(ITEMS)} iconos en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'docs' / 'traders' / 'arte' / 'objetos.png')
