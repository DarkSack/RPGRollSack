"""
Arte de RPGRoll-Cooking-Industrial: las cuatro máquinas, cada una parada (<id>) y en marcha (<id>_on), y sus fondos de menú. Desde la
raíz del repo:

    python cooking-industrial/art/industrial.py [carpeta de vistas previas]

Usa los materiales, las piezas y las comprobaciones de las máquinas de Utilities (utilities-machines/art/maquinas.py), y para los
fondos los de utilities/art/fase3/fondos.py: va todo en el namespace rpgroll_utilities, que es donde la base busca el menú de máquina.
"""
import os
import sys

_ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
sys.path.insert(0, os.path.join(_ROOT, 'utilities-machines', 'art'))
sys.dont_write_bytecode = True

import maquinas  # noqa: E402  (pone en la ruta la carpeta de mesas y de fondos)
import mesas  # noqa: E402
from maquinas import *  # noqa: E402,F403
from mesas import AUTHOR, NAMESPACE, TITLE  # noqa: E402,F401

MODULE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(MODULE, 'build', 'arte')
PACK = os.path.join(MODULE, 'src', 'main', 'resources', 'resourcepack')
PACK_YML = """# Modelos y menús de RPGRoll-Cooking-Industrial, generados con cooking-industrial/art/industrial.py.
id: rpgroll-cooking-industrial
name: rpgroll-cooking-industrial
version: '1.0'
author: 'RPGRoll'
namespace: rpgroll_utilities
priority: 28
description: 'Modelos de RPGRoll-Cooking-Industrial'
"""

mat('tomato', 'metal', ramp('#4a0e08', '#d6452c', '#ffb09a'))
mat('tomato_plate', 'plate', ramp('#4a0e08', '#bf3c26', '#f29078'), panel=6)
mat('grape', 'metal', ramp('#260a34', '#7c3a94', '#dca4ec'))
mat('grape_plate', 'plate', ramp('#260a34', '#6c3282', '#c08ad0'), panel=6)
mat('soup_off', 'liquid', ramp('#5a1c08', '#a8401c', '#d87848'), still=True)
mat('soup_on', 'liquid', ramp('#7a2408', '#f0682c', '#ffd49a'), glow=5, animate=True)
mat('juice_off', 'liquid', ramp('#2c0a30', '#5c2468', '#94589c'), still=True)
mat('juice_on', 'liquid', ramp('#4a1054', '#b04cc8', '#f4c4ff'), glow=5, animate=True)
mat('crust', 'skin', ramp('#6a3408', '#c87c2c', '#f4c46c'), cell=2)
mat('flame', 'energy', ramp('#0c3ca0', '#3c9cff', '#e0f6ff'), glow=15, cycles=1.0)


def kitchen_industrial(on):
    """Cocina industrial: acero claro y rojo tomate, horno con ventana, mandos, y arriba una olla y una sartén al fuego."""
    fire = 'flame' if on else 'dark'
    face = ('white_plate', [(3.5, 2.6, 12.5, 9.4, 'oven_on' if on else 'oven')])
    body = shell('white', {**sides(face), 'up': 'black_plate', 'down': 'iron_plate'})

    def front():
        out = glazed(3.5, 2.6, 12.5, 9.4, 'polished')
        out += [rel('handle', 8, 10.9, 9.0, 0.8, 1.05, 'polished'), rel('panel', 8, 13.3, 12.4, 2.6, 0.5, 'tomato_plate')]
        out += [rel('knob', u, 13.3, 1.5, 1.5, 0.95, 'polished', a=45 if on else 0) for u in (3.6, 6.0, 10.0)]
        return out + [rel('lamp', 12.5, 13.3, 1.2, 1.0, 1.0, 'bulb_amber' if on else 'bulb_off')]

    parts = around(ALL, front) + corners('foot', 0.4, 2.1, 0.1, 2.2, 'iron')
    parts += [slab('top', 8, 16, 8, 15.0, 0.8, 15.0, 'polished')]
    for x, z in ((4.7, 4.9), (11.6, 11.6)):
        parts += [slab('burner', x, 16.8, z, 5.0, 0.5, 5.0, 'black_steel'), slab('fire', x, 17.3, z, 3.8, 0.7, 3.8, fire)]
    # Olla con asas y lo que hierve dentro
    parts += collar('pot', (4.7, 4.9), 3.3, 0.7, 18.0, 22.4, 'tomato') + collar('pot_rim', (4.7, 4.9), 3.6, 0.9, 22.4, 23.0, 'polished')
    parts += [slab('soup', 4.7, 18.1, 4.9, 5.2, 3.8, 5.2, 'soup_on' if on else 'soup_off')]
    parts += [slab('ear', 4.7, 20.6, z, 2.2, 0.8, 1.0, 'black_steel') for z in (1.2, 8.6)]
    # Sartén con el mango hacia atrás
    parts += collar('pan', (11.6, 11.6), 3.1, 0.6, 18.0, 19.4, 'black_steel') + [slab('pan_base', 11.6, 18.05, 11.6, 5.1, 0.6, 5.1, 'crust')]
    parts += [box('pan_handle', (11.6, 18.9, 6.4), (1.1, 0.7, 4.2), 'walnut')]
    if on:  # burbujas
        parts += [box('bubble', p, (1.2, 1.2, 1.2), 'soup_on', r=(0, 45, 0)) for p in ((4.0, 22.7, 4.4), (6.2, 23.3, 6.2))]
    return body, parts


def mill_electric(on):
    """Molino eléctrico: tolva de grano, dos muelas de piedra a la vista y la harina que cae."""
    face = ('hay_plate', [(3, 6.4, 13, 13, 'dark')])
    body = shell('oak_dark', {**sides(face), 'up': 'planks', 'down': 'oak_dark'})

    def front():
        out = frame('bezel', 3, 6.4, 13, 13, 0.8, 0.9, 'oak')
        out += [rel('stone_top', 8, 11.3, 8.6, 2.2, 0.85, 'stone'), rel('stone_low', 8, 8.2, 8.6, 2.2, 0.85, 'stone_dark'),
                rel('grain', 8, 9.75, 7.6, 0.8, 0.6, 'page' if on else 'straw'), rel('axle', 8, 11.3, 1.4, 1.4, 1.05, 'brass', a=45 if on else 0)]
        # Cajón de la harina
        out += [rel('drawer', 8, 3.4, 8.4, 3.6, 0.6, 'planks'), rel('pull', 8, 3.4, 2.4, 0.9, 1.0, 'brass')]
        return out + lamp(13.2, 3.4, on)

    parts = around(ALL, front) + corners('post', 0.4, 2.0, 0.1, 16.2, 'oak')
    for half, y0, y1 in ((4.6, 16, 17.8), (5.6, 17.8, 19.8), (6.6, 19.8, 21.8)):
        parts += collar('hopper', (8, 8), half, 1.0, y0, y1, 'hay_plate')
    parts += collar('hopper_rim', (8, 8), 7.2, 1.7, 21.8, 22.7, 'oak')
    parts += [slab('grain', 8, 16.2, 8, 7.0 if on else 9.0, 1.0 if on else 3.0, 7.0 if on else 9.0, 'straw')]
    parts += [box('axis', (8, 22.0, 8), (11.4, 0.8, 1.2) if on else (1.2, 0.8, 11.4), 'brass'), slab('hub', 8, 19.4 if on else 21.2, 8, 1.8, 3.8 if on else 2.0, 1.8, 'brass')]
    return body, parts


def press_electric(on):
    """Prensa eléctrica: un husillo que baja sobre la fruta y el jugo en las ventanas."""
    face = ('grape_plate', [(3, 3, 13, 10, 'juice_on' if on else 'juice_off')])
    body = shell('grape', {**sides(face), 'up': 'grape_plate', 'down': 'iron_plate'})

    def front():
        out = glazed(3, 3, 13, 10, 'brass')
        out += [rel('spout', 8, 12.6, 3.0, 1.8, 0.9, 'brass'), rel('tap', 8, 12.6, 1.2, 2.8, 1.05, 'polished')]
        return out + lamp(12.4, 12.8, on) + bolts([(2.4, 13.4), (2.4, 2.4), (13.6, 2.4)], d=0.9, s=0.6)

    low = 18.6 if on else 21.2
    parts = around(ALL, front) + corners('foot', 0.4, 2.1, 0.1, 2.2, 'brass')
    parts += collar('basket', (8, 8), 5.6, 0.9, 16, 20.0, 'planks') + collar('hoop', (8, 8), 5.9, 0.7, 17.4, 18.2, 'brass')
    parts += [slab('fruit', 8, 16, 8, 9.2, 2.4 if on else 3.4, 9.2, 'petals')]
    parts += [slab('plate', 8, low, 8, 8.4, 1.2, 8.4, 'polished')] + rod('screw', 8, 8, low + 1.2, 25.6, 0.9, 'polished')
    parts += [slab('post', x, 16, 8, 1.4, 7.6, 2.4, 'grape') for x in (1.5, 14.5)]
    parts += [slab('beam', 8, 23.6, 8, 14.8, 1.4, 2.8, 'grape'), slab('nut', 8, 25.0, 8, 2.8, 0.9, 2.8, 'brass')]
    return body, parts


def oven_electric(on):
    """Horno de cocina: porcelana crema, puerta ancha con el pan dentro y chimenea."""
    face = ('ivory_plate', [(2.6, 3.2, 13.4, 11, 'oven_on' if on else 'oven')])
    body = shell('ivory', {**sides(face), 'up': 'ivory_plate', 'down': 'iron_plate'})

    def front():
        out = glazed(2.6, 3.2, 13.4, 11, 'copper')
        out += [rel('element', 8, v, 9.6, 0.7, 0.35, 'element_on' if on else 'element') for v in (4.2, 10.0)]
        out += [rel('loaf', u, 6.2, 3.0, 2.0, 0.55, 'crust') for u in (5.6, 10.4)] + [rel('rack', 8, 4.95, 10.2, 0.5, 0.6, 'polished')]
        out += [rel('handle', 8, 12.6, 8.4, 0.8, 1.05, 'copper')]
        return out + [rel('knob', u, 14.4, 1.3, 1.3, 0.8, 'copper', a=45 if on else 0) for u in (4.4, 6.6)] + lamp(11.4, 14.3, on)

    parts = around(ALL, front) + corners('foot', 0.4, 2.1, 0.1, 2.0, 'copper')
    parts += [slab('lid', 8, 16, 8, 13.6, 1.2, 13.6, 'ivory_plate'), slab('lid_band', 8, 17.2, 8, 12.4, 0.6, 12.4, 'copper'), slab('hob', 8, 17.8, 8, 10.6, 0.5, 10.6, 'black_plate')]
    parts += collar('flue', (11, 11), 1.9, 0.7, 18.3, 24.6, 'copper') + collar('flue_cap', (11, 11), 2.4, 1.0, 24.6, 25.4, 'copper')
    parts += [slab('flue_fire', 11, 18.3, 11, 2.4, 5.4, 2.4, 'element_on' if on else 'soot')]
    parts += [slab('tray', 6, 18.3, 6, 5.6, 0.5, 5.6, 'polished'), slab('bread', 6, 18.8, 6, 4.4, 2.0, 2.8, 'crust'), slab('bread_top', 6, 20.8, 6, 3.4, 0.6, 2.0, 'crust')]
    return body, parts


MACHINES = ((kitchen_industrial, 'Cocina industrial'), (mill_electric, 'Molino eléctrico'), (press_electric, 'Prensa eléctrica'),
            (oven_electric, 'Horno de cocina eléctrico'))
# id: color de la banda, depósitos (28 y 29, los de entrada)
MENUS = {'kitchen_industrial': ((214, 69, 44), [28, 29]), 'mill_electric': ((212, 180, 84), []), 'press_electric': ((124, 58, 148), []),
         'oven_electric': ((207, 192, 152), [])}


def models():
    return maquinas.models(MACHINES)


def fondos(menus_dir, target):
    """Los cuatro fondos, con el mismo dibujo que las máquinas de Utilities."""
    from functools import partial
    from pathlib import Path
    import fondos as f
    sys.path.insert(0, menus_dir)
    import menus as m
    import menus_jugador as mj
    out, images = Path(PACK) / 'assets' / 'rpgroll_utilities', []
    for k, (color, tanks) in MENUS.items():
        name = 'machine_' + k
        spec = f.fluid_machine(6, 6, tanks)
        mj.MENUS_JUGADOR[name] = spec
        im = mj.build_jugador(name)
        (partial(f.wet, m, color, tanks) if tanks else partial(f.machine, m, color))(im)
        (out / 'textures' / 'menus').mkdir(parents=True, exist_ok=True)
        im.save(out / 'textures' / 'menus' / (name + '.png'))
        f.write_json(out / 'font' / 'menus' / (name + '.json'), {'providers': [
            {'type': 'bitmap', 'file': 'rpgroll_utilities:menus/%s.png' % name, 'height': im.height, 'ascent': m.ASCENT, 'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}}]})
        images.append((name, im))
    f.preview(images, Path(target) / 'menus.png')


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else os.path.join(_ROOT, 'docs', 'cooking', 'arte', '0.9.0')
    items = models()
    for item in items:
        mesas.check(item)
    mesas.build(items, __file__, OUT, PACK)
    with open(os.path.join(PACK, 'pack.yml'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(PACK_YML)
    mesas.previews(items, target, 'maquinas')
    fondos('E:/Dev/sackito-network/infra/maquinas', target)
