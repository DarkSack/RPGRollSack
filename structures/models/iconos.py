"""Iconos de RPGRoll-Structures (8 categorías + 5 estructuras de fábrica) para el pack del jar.

Escribe, para cada icono, textures/item/<grupo>/<id>.png (16 x 16), models/<grupo>/<id>.json (item/generated) e
items/<grupo>/<id>.json en structures/src/main/resources/resourcepack/assets/rpgroll_structures, y una hoja de
contacto en structures/models/vistas/iconos.png. Ids de modelo: rpgroll_structures:category/<id> y
rpgroll_structures:structure/<id> (los que leen categories.yml y el icon-model de cada estructura).

Uso: python -I structures/models/iconos.py
"""
import json
from pathlib import Path

from PIL import Image, ImageDraw

NS = 'rpgroll_structures'
HERE = Path(__file__).resolve().parent
OUT = HERE.parent / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

INK = (24, 20, 28, 255)
WOOD, WOOD_D = (176, 124, 70, 255), (120, 80, 44, 255)
ROOF, ROOF_D = (196, 64, 52, 255), (132, 40, 36, 255)
STONE, STONE_D, STONE_L = (150, 150, 156, 255), (98, 98, 106, 255), (196, 196, 202, 255)
GREEN, GREEN_D = (92, 176, 72, 255), (52, 112, 44, 255)
WHEAT, WHEAT_D = (232, 196, 82, 255), (170, 132, 44, 255)
WATER = (64, 120, 230, 255)
DIRT, DIRT_D = (122, 84, 56, 255), (84, 56, 36, 255)
IRON, IRON_D = (196, 200, 208, 255), (110, 116, 128, 255)
RED, RED_L = (200, 20, 20, 255), (255, 90, 70, 255)
GOLD, GOLD_L = (240, 196, 50, 255), (255, 236, 140, 255)


def canvas():
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)


def box(d, x0, y0, x1, y1, fill, outline=INK):
    d.rectangle([x0, y0, x1, y1], fill=fill, outline=outline)


def house(d, wall, wall_d):
    d.polygon([(1, 8), (8, 1), (15, 8)], fill=ROOF, outline=INK)
    d.line([(4, 7), (8, 3), (12, 7)], fill=ROOF_D)
    box(d, 3, 8, 13, 15, wall)
    d.line([(4, 11), (12, 11)], fill=wall_d)
    box(d, 7, 11, 9, 15, WOOD_D)
    box(d, 4, 9, 5, 10, WATER, None)
    box(d, 11, 9, 12, 10, WATER, None)


def cat_casas():
    im, d = canvas()
    house(d, STONE_L, STONE)
    return im


def cage(d):
    box(d, 1, 1, 14, 14, (40, 44, 56, 255))
    for x in (4, 7, 10):
        d.line([(x, 2), (x, 13)], fill=IRON_D)
    for y in (4, 7, 10):
        d.line([(2, y), (13, y)], fill=IRON_D)


def zombie_head(d, x, y):
    box(d, x, y, x + 6, y + 6, GREEN)
    d.rectangle([x + 1, y + 2, x + 2, y + 3], fill=INK)
    d.rectangle([x + 4, y + 2, x + 5, y + 3], fill=INK)
    d.line([(x + 2, y + 5), (x + 4, y + 5)], fill=GREEN_D)


def cat_granjas_mobs():
    im, d = canvas()
    cage(d)
    zombie_head(d, 4, 4)
    return im


def cat_granjas_auto():
    im, d = canvas()
    for x in (4, 7, 10):
        d.line([(x + 1, 15), (x + 1, 6)], fill=GREEN_D)
        box(d, x, 2, x + 2, 7, WHEAT, WHEAT_D)
    d.line([(3, 11), (13, 11)], fill=WHEAT_D, width=2)
    return im


def fence(d, y0=3):
    for x in (2, 7, 12):
        box(d, x, y0, x + 2, 15, WOOD, WOOD_D)
    for y in (y0 + 3, y0 + 8):
        box(d, 1, y, 14, y + 1, WOOD, INK)


def cat_parcelas():
    im, d = canvas()
    fence(d)
    return im


def cat_decoracion():
    im, d = canvas()
    d.polygon([(4, 9), (12, 9), (11, 15), (5, 15)], fill=(176, 90, 60, 255), outline=INK)
    d.line([(8, 9), (8, 5)], fill=GREEN_D)
    d.ellipse([5, 1, 11, 7], fill=(236, 92, 160, 255), outline=INK)
    d.point((8, 4), fill=GOLD)
    d.line([(5, 7), (8, 6)], fill=GREEN)
    return im


def cat_infraestructura():
    im, d = canvas()
    for y in (2, 6, 10, 14):
        box(d, 1, y - 1, 14, y, WOOD, WOOD_D)
    for x in (4, 11):
        d.line([(x, 0), (x, 15)], fill=INK, width=2)
        d.line([(x, 0), (x, 15)], fill=IRON)
    return im


def cat_redstone():
    im, d = canvas()
    d.line([(7, 6), (7, 14)], fill=WOOD_D, width=2)
    box(d, 5, 2, 9, 6, RED, INK)
    d.point((6, 3), fill=RED_L)
    for x, y in ((2, 12), (11, 13), (12, 9), (3, 15)):
        box(d, x, y, x + 1, y + 1, RED, None)
    return im


def star(d):
    pts = [(8, 0), (10, 6), (15, 6), (11, 9), (13, 15), (8, 11), (3, 15), (5, 9), (1, 6), (6, 6)]
    d.polygon(pts, fill=GOLD, outline=INK)
    d.line([(8, 3), (7, 7)], fill=GOLD_L)


def cat_especiales():
    im, d = canvas()
    star(d)
    return im


def st_casa_madera():
    im, d = canvas()
    house(d, WOOD, WOOD_D)
    return im


def st_granja_cultivos():
    im, d = canvas()
    box(d, 0, 0, 15, 15, WOOD_D)
    box(d, 2, 2, 13, 13, DIRT, DIRT_D)
    for y in (3, 6, 9, 12):
        d.line([(3, y), (12, y)], fill=DIRT_D)
        for x in range(3, 13, 2):
            d.point((x, y - 1), fill=GREEN)
    box(d, 7, 7, 8, 8, WATER, None)
    return im


def st_parcela():
    im, d = canvas()
    d.rectangle([1, 1, 14, 14], fill=(108, 168, 72, 255))
    d.rectangle([1, 1, 14, 14], outline=WOOD_D, width=2)
    d.line([(6, 14), (9, 14)], fill=(108, 168, 72, 255), width=2)
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        box(d, x, y, x + 1, y + 1, GOLD, INK)
    return im


def st_granja_zombis():
    im, d = canvas()
    cage(d)
    zombie_head(d, 4, 3)
    box(d, 5, 11, 10, 14, IRON_D, INK)
    d.line([(7, 10), (7, 11)], fill=INK)
    return im


def st_torre_piedra():
    im, d = canvas()
    box(d, 4, 3, 11, 15, STONE)
    for y in (6, 9, 12):
        d.line([(5, y), (10, y)], fill=STONE_D)
    for x in (3, 6, 9, 12):
        box(d, x, 0, x + 1, 3, STONE_L)
    box(d, 7, 7, 8, 9, INK, None)
    box(d, 7, 12, 8, 15, WOOD_D, INK)
    return im


ICONS = {
    'category': {'casas': cat_casas, 'granjas_mobs': cat_granjas_mobs, 'granjas_auto': cat_granjas_auto,
                 'parcelas': cat_parcelas, 'decoracion': cat_decoracion, 'infraestructura': cat_infraestructura,
                 'redstone': cat_redstone, 'especiales': cat_especiales},
    'structure': {'casa_madera': st_casa_madera, 'granja_cultivos': st_granja_cultivos, 'parcela': st_parcela,
                  'granja_zombis': st_granja_zombis, 'torre_piedra': st_torre_piedra},
}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2), encoding='utf-8')


def main():
    done = []
    for group, icons in ICONS.items():
        for name, draw in icons.items():
            im = draw()
            assert im.size == (16, 16), f'{group}/{name}: {im.size}'
            tex = OUT / 'textures' / 'item' / group / f'{name}.png'
            tex.parent.mkdir(parents=True, exist_ok=True)
            im.save(tex)
            write_json(OUT / 'models' / group / f'{name}.json',
                       {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{group}/{name}'}})
            write_json(OUT / 'items' / group / f'{name}.json',
                       {'model': {'type': 'minecraft:model', 'model': f'{NS}:{group}/{name}'}})
            done.append(im)
    assert len(done) == 13, len(done)
    sheet = Image.new('RGBA', (len(done) * 72 + 8, 80), (48, 48, 56, 255))
    for k, im in enumerate(done):
        sheet.alpha_composite(im.resize((64, 64), Image.NEAREST), (8 + k * 72, 8))
    (HERE / 'vistas').mkdir(exist_ok=True)
    sheet.save(HERE / 'vistas' / 'iconos.png')
    print(f'iconos: {len(done)} en {OUT}')


if __name__ == '__main__':
    main()
