"""Modelos de RPGRoll-Vehicles. Frente = +z, 16 = un bloque; el pivote de cada pieza queda en (8, 8, 8).

Las piezas se montan sueltas: la posición de cada una va en vehicles/*.yml y modules/*.yml (campo at, en bloques). Desde la raíz del
repo, con la skill minecraft-models:

    python -I machines-vehicles/art/construir.py [ruta a minecraft-models/scripts]
"""
import copy
import os
import re
import sys
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from maquinas import RAW, assemble
from mcmodel.geom import apply, display_rot
from piezas import *

NAMESPACE = 'rpgroll_vehicles'
TITLE = 'RPGRoll-Vehicles'
M = mats(YELLOW)


def piece(ident, parts, pivot, density=2):
    move_parts(parts, [8 - v for v in pivot])
    used = {p.mat for p in parts}
    return Item(ident, parts, {k: v for k, v in M.items() if k in used}, style='furniture', name=ident, density=density)


def body():
    y = CHASSIS
    p = bevel('chassis', (0, y + 3, 0), (15, 5, 32), 'frame', edge=.6) + bevel('hood', (0, y + 8, 10), (14, 7, 11), 'body', edge=.8)
    p += cab(-2, y + 5, 14, 14, 12, lamps=2) + hazard(y + 1.6, 16.2, 7)
    return p + bevel('engine', (0, y + 9, -12), (13, 8, 8), 'body', edge=.6) + grille(0, y + 9, -16.2, 9, 5) + exhaust(5, y + 12, -12, 7)


def track_pair(moved):
    p = tracks(10.8, -19, 18, 11, 6)
    for q in p:
        if q.name == 'link' and abs(q.m[1][1] - 1) < 1e-6 and moved:
            q.move((0, 0, 1.6))
    return p


def dock(on):
    """Ocupa el bloque entero: tapa la rejilla que lo sostiene. Igual por los cuatro lados."""
    p = [box('core', (0, 8, 0), (15.6, 15.6, 15.6), 'frame')]
    for sx in (-1, 1):
        for sz in (-1, 1):
            p.append(box('post', (sx * 7, 8, sz * 7), (2, 16, 2), 'body2'))
    for turn in range(4):
        side = [box('sill', (0, 1.2, 7.8), (12, 2.4, .6), 'black')] + hazard(1.2, 7.9, 6, 2)
        side += [box('contact', (x, 9.4, 7.9), (2.6, 8, .5), 'copper') for x in (-3.6, 3.6)]
        side += [box('gauge', (0, 9.4, 7.9), (2, 8, .5), 'cell' if on else 'black'), box('lintel', (0, 14.8, 7.8), (12, 1.6, .6), 'body')]
        p += rotate_parts(side, rot(y=turn * 90), (0, 8, 0))
    p += [box('hatch', (0, 15.9, 0), (11, .5, 11), 'steel'), box('lid', (0, 16.1, 0), (6, .4, 6), 'cell' if on else 'black')]
    return p


MODELS = [
    piece('body_light', body(), (0, 16, 0)),
    piece('wheels_light', wheels(9.6, (0,), 5.6, 4.6), (0, 5.6, 0)),
    piece('tracks_light', track_pair(False), (0, 5.5, 0)),
    piece('tracks_light_on', track_pair(True), (0, 5.5, 0)),
    piece('drill_light', drill(0, 0, 0, 5.2, 14), (0, 0, 9)),
    piece('drill_industrial', drill(0, 0, 0, 8.6, 22, ring_mat='hot'), (0, 0, 13)),
    piece('crate_small', crate(0, 0, 12, 6, 7, ore=False), (0, 5, 0)),
    piece('crate_large', crate(0, 0, 15, 10, 9), (0, 5, 0)),
    piece('nitro', nitro(2.4), (0, 0, 0)),  # el ítem: las dos botellas juntas, que se vean en el inventario
    piece('nitro_pair', nitro(), (0, 0, 0)),
    piece('vehicle_dock', dock(False), (0, 8, 0)),
    piece('vehicle_dock_on', dock(True), (0, 8, 0)),
]


def centre(parts):
    """El centro y el lado mayor de lo que ocupan."""
    points = [v for p in parts for v in p.vertices()]
    low, high = ([f(v[i] for v in points) for i in range(3)] for f in (min, max))
    return [(a + b) / 2 for a, b in zip(low, high)], max(b - a for a, b in zip(low, high))


def fitted(ident, parts, most=44, density=2):
    """Un ítem que cabe en un modelo: centrado y a la escala que haga falta."""
    c, side = centre(parts)
    try:
        return piece(ident, scale_parts(copy.deepcopy(parts), min(1, most / side), c), c, density)
    except ValueError:  # una pieza inclinada mide más, sin girar, que lo que ocupa
        if most < 30:
            raise
        return fitted(ident, parts, most - 5, density)


# Lo que ya se ve en los modelos de arriba, para montar las máquinas enteras
for _m in MODELS:
    RAW.setdefault(_m.id, (move_parts(copy.deepcopy(_m.parts), (-8, -8, -8)), 1, 2))
for _id, (_parts, _k, _density) in list(RAW.items()):
    if _id not in {m.id for m in MODELS}:
        MODELS.append(piece(_id, scale_parts(copy.deepcopy(_parts), 1 / _k, (0, 0, 0)), (0, 0, 0), _density))


def yaml_files(folder):
    return {f.stem: yaml.safe_load(f.read_text(encoding='utf-8')) for f in sorted((HERE.parent / 'src' / 'main' / 'resources' / folder).glob('*.yml'))}


VEHICLES, MODULES = yaml_files('vehicles'), yaml_files('modules')
M.update({'shell' + _v['paint']: shell(_v['paint']) for _v in VEHICLES.values() if 'paint' in _v})
MODELS += [fitted(_id, assemble(_v, MODULES), density=1.4) for _id, _v in VEHICLES.items()]
# Los módulos que no tienen un modelo con su nombre (los de varias piezas) llevan el ítem montado
_known = {m.id for m in MODELS}
for _id, _m in MODULES.items():
    if _id not in _known:
        _bench = {'body': [], 'default-modules': {_m['slot']: _id}, 'slots': {_m['slot']: {'at': (0, 0, 0)}}}
        MODELS.append(fitted(_id, assemble(_bench, MODULES), 30))

MODELS = [m for m in MODELS if m.id != 'road_roller'] + [fitted('road_roller', RAW['road_roller'][0])]

# En el inventario se ven por detrás: a los que tienen la cara delante se les da media vuelta
for _m in MODELS:
    if MODULES.get(_m.id, {}).get('slot') in ('lights_front', 'lights_rear', 'cooling', 'battery', 'engine', 'accessory'):
        _gui, _turn = _m.display['gui'], [30, 45, 0]
        _low, _high = _m.bounds()
        _c = [(a + b) / 2 - 8 for a, b in zip(_low, _high)]
        _m.display['gui'] = {**_gui, 'rotation': _turn, 'translation': [round(-v * _gui['scale'][0], 3) for v in apply(display_rot(_turn), _c)]}

# SOLO='coche|asphalt': dibuja solo esos, en segundos; los demás se quedan como estén
if os.environ.get('SOLO'):
    MODELS = [m for m in MODELS if re.search(os.environ['SOLO'], m.id)]
