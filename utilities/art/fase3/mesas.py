"""
Arte de las mesas de la Fase 3 de RPGRoll-Utilities: spec para la skill minecraft-models y su constructor. Desde la raíz
del repo, y siempre después de fase2/construir.py, que borra todo el pack antes de escribirlo:

    python utilities/art/fase3/mesas.py [carpeta de vistas previas]

1. Revisa cada modelo: tamaño, piezas y textura (table); cara exterior del bloque entera y opaca, piezas sin huecos y
   caras que parpadeen (check).
2. build.py (skill minecraft-models) con este archivo, en utilities/build/arte-fase3.
3. Copia al pack embebido solo los archivos de las mesas. No toca los de la Fase 2 ni pack.yml.
4. Una vista previa PNG por mesa (icono, 3/4 de frente y 3/4 de espaldas) y hoja.png con las tres, por defecto en
   E:/Dev/RPGRoll/docs/utilities/arte/fase3.

Los materiales, pintores y piezas comunes salen de fase2/energia.py; ahí se explica cómo se ven en el mundo. Aquí
cambian dos cosas: el portador es una rejilla, así que la cara exterior del cubo tiene que ir entera y opaca (el vidrio
va por fuera, delante de ella), y la silueta sube hasta 10.5 unidades por encima del bloque.
"""
import copy
import math
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'fase2'))
sys.dont_write_bytecode = True

from construir import MODULE, NS, PACK, SKILL, views  # noqa: E402
from energia import (AUTHOR, BRASS, COPPER, DENSITY, FACE_KEYS, M, NAMESPACE, POLISHED, TITLE,  # noqa: E402,F401
                     _at, bolts, cog_z, dial, mat, on_side, rel, shell)
from mcmodel import *  # noqa: E402,F403
from mcmodel.geom import apply, display_rot  # noqa: E402
from mcmodel.paint import png_bytes, sheet  # noqa: E402

OUT = os.path.join(MODULE, 'build', 'arte-fase3')

# ================================================================ materiales propios

# Vista desde fuera de una cara, del píxel 2 al 13: b = latón, c = cobre, o = borne, . = placa.
TRACKS = ('............',
          '.obbb.o...o.',
          '....b.c.o.b.',
          '..o.b.c...b.',
          '........bbb.',
          '.occ........',
          '........cco.',
          '.bbb........',
          '.b...c.b.o..',
          '.b.o.c.b....',
          '.o...o.bbbo.',
          '............')


def circuit(m, f, w, h, rnd, p, phase, i):
    """Placa pavonada con pistas grabadas de latón y cobre. El dibujo sigue de una loseta a otra de la misma cara."""
    r = m['ramp']
    u0 = {'north': 16 - p.to[0], 'south': p.frm[0], 'east': 16 - p.to[2], 'west': p.frm[2]}.get(f, p.frm[0])
    v0 = 16 - p.to[1] if f in ('north', 'south', 'east', 'west') else p.frm[2]
    px = []
    for y in range(h):
        row = []
        for x in range(w):
            a, b = int(v0) + y - 2, int(u0) + x - 2
            t = TRACKS[a][b] if 0 <= a < 12 and 0 <= b < 12 else '.'
            above = TRACKS[a - 1][b] if 1 <= a < 12 and 0 <= b < 12 else '.'
            if t in m['tracks']:
                row.append(_at(m['tracks'][t], (6.6 if t == 'o' else 5.0) + rnd.uniform(-0.5, 0.5)))
            else:  # bajo cada pista, la sombra del grabado
                row.append(_at(r, (1 if above != '.' else 3.2) + rnd.uniform(-0.5, 0.5)))
        px.append(row)
    return px


def riveted(m, f, w, h, rnd, p, phase, i):
    """Metal oscuro y liso con una fila de remaches a lo largo de la pieza."""
    px = PAINTERS['flat'](m, f, w, h, rnd, p, phase, i)
    for k in range(1, max(w, h) - 1, 4):
        for d, c in ((0, -3), (1, 1)):  # el remache y su sombra
            x, y = (k + d, h // 2) if w >= h else (w // 2, k + d)
            px[y][x] = m['ramp'][c]
    return px


PAINTERS.update({'circuit': circuit, 'riveted': riveted})

STEEL = ramp('#1f242b', '#66717e', '#c6d0da')
mat('oak', 'wood', ramp('#3e2510', '#9c6b3a', '#e0b478'))
mat('oak_dark', 'wood', ramp('#2c1a0c', '#75502c', '#b08450'))
mat('stone', 'skin', ramp('#37393e', '#82868c', '#c8ccd0'), cell=2)
mat('stone_dark', 'skin', ramp('#2a2c30', '#666a70', '#a4a8ae'), cell=2)
mat('steel', 'metal', STEEL)
mat('steel_plate', 'plate', STEEL, panel=6)
mat('riveted', 'riveted', ramp('#14171c', '#353b46', '#98a2b0'), tone=3)
mat('circuit', 'circuit', ramp('#0a1214', '#1c3032', '#3c5a58'), tracks={'b': BRASS, 'c': COPPER, 'o': POLISHED})

# ================================================================ piezas comunes

# Eje de cada cara y si mira hacia el lado positivo.
AXIS = {'west': (0, False), 'east': (0, True), 'down': (1, False), 'up': (1, True), 'north': (2, False),
        'south': (2, True)}


def around(names, make):
    """`make()` (piezas sobre la cara sur) en cada cara de `names`."""
    return [p for s in names for p in on_side(s, make())]


def corners(name, a, b, y0, y1, m):
    """Un bloque en cada esquina vertical, de `a` unidades por fuera de la cara a `b` por dentro."""
    xs = ((-a, b), (16 - b, 16 + a))
    return [Part(name, (x0, y0, z0), (x1, y1, z1), m) for x0, x1 in xs for z0, z1 in xs]


def unstick(parts, step=0.05, back=False):
    """
    Escalona el grosor de las piezas de un engranaje o un manómetro (plano xy): las que se cruzan quedarían con la cara
    en el mismo plano y parpadearían. `back`: también por detrás, para las que se ven por los dos lados.
    """
    for i, p in enumerate(parts):
        p.to[2] -= step * (i % 4)
        if back:
            p.frm[2] += step * (i % 4)
    return parts


def bury(body, parts, block=True):
    """Quita a `parts` las caras que quedan dentro del bloque (si lo hay) o de otra pieza: no se ven y gastan textura."""
    cubes = ([([0.0] * 3, [16.0] * 3)] if block else []) + [(p.frm, p.to) for p in parts if not any(p.angles()) and p.mat != 'glass']
    for p in parts:
        for f in FACE_KEYS:
            k, up = AXIS[f]
            lo, hi = list(p.frm), list(p.to)
            lo[k] = hi[k] = hi[k] + 0.001 if up else lo[k] - 0.001
            if not any(p.angles()) and any(all(a[j] <= lo[j] + 1e-6 and hi[j] <= b[j] + 1e-6 for j in range(3))
                                           for a, b in cubes):
                p.hide.add(f)
    return body + parts


def pinion(u, v, r, d, m, hub):
    """Piñón macizo en la cara sur: cuatro barras que asoman como ocho dientes bajo un disco y su cubo."""
    parts = [rel('pinion_tooth', u, v, 2 * r, r * 0.42, d, m, a=a) for a in (0, 45, 90, 135)]
    parts += [rel('pinion_disc', u, v, 1.5 * r, 1.5 * r, d + 0.15, m),
              rel('pinion_disc', u, v, 1.24 * r, 1.24 * r, d + 0.2, m, a=45),
              rel('pinion_hub', u, v, 0.7 * r, 0.7 * r, d + 0.4, hub)]
    return parts


# ================================================================ mesas

def station_tech_basic():
    """T1: banco de carpintero con zócalo de piedra, patas con flejes de cobre, tornillo de banco y herramientas."""
    front = ('walnut', [(3, 5, 13, 9, 'dark')])
    body = shell('walnut', {'north': front, 'south': front, 'east': 'walnut', 'west': 'walnut', 'up': 'oak_dark',
                             'down': 'stone_dark'})

    def plinth():
        return [rel('stone', 5.1, 1.2, 4.1, 2.2, 0.6, 'stone'), rel('stone', 10.1, 1.2, 5.7, 2.2, 0.45, 'stone_dark'),
                rel('stone', 4.6, 3.5, 3.1, 2.2, 0.4, 'stone_dark'), rel('stone', 8.2, 3.5, 3.9, 2.2, 0.65, 'stone'),
                rel('stone', 11.6, 3.5, 2.7, 2.2, 0.5, 'stone')]

    def cabinet():
        out = [rel('shelf', 8, v, 10.8, 0.7, 0.85, 'oak') for v in (5.0, 9.3)]
        for u in (5.4, 10.6):
            out += [rel('drawer', u, 11.5, 4.8, 3.2, 0.55, 'oak'), rel('drawer_pull', u, 11.4, 2, 0.8, 1.0, 'copper')]
        out += [rel('ingot', 4.9, 6.0, 3, 1.3, 0.8, 'copper'), rel('ingot', 4.9, 7.2, 2, 1.1, 0.7, 'copper'),
                rel('bottle', 8.1, 6.6, 1.8, 2.5, 0.7, 'patina'), rel('bottle_neck', 8.1, 8.2, 0.8, 0.8, 0.5, 'brass'),
                rel('roll', 11.2, 6.4, 2.4, 2.1, 0.8, 'coil')]
        return out

    def door():
        out = [rel('brace', 8, v, 10.4, 1.2, 0.6, 'oak') for v in (6.0, 12.0)]
        out += [rel('brace', 8, 9, 9.4, 1.1, 0.5, 'oak', a=33)]
        out += [rel('hinge', 5.5, v, 5.2, 0.7, 0.8, 'copper') for v in (6.0, 12.0)]
        out += bolts([(u, v) for u in (4.0, 7.2) for v in (6.0, 12.0)], d=1.0, s=0.6)
        return out + [rel('latch', 12.3, 9, 1.2, 1.8, 0.8, 'brass')]

    parts = around(('north', 'south', 'east', 'west'), plinth) + corners('corner_stone', 0.8, 3, 0.1, 4.7, 'stone')
    parts += around(('north', 'south'), cabinet) + around(('east', 'west'), door)
    parts += corners('leg', 0.6, 2.5, 4.6, 13.5, 'oak')
    parts += corners('strap', 0.85, 2.7, 6.6, 7.6, 'copper') + corners('strap', 0.85, 2.7, 11, 12, 'copper')
    # Tablero: canto saliente y cuatro tablones a distinta altura
    parts += [Part('rim', (-1, 13.4, z), (17, 16.4, z + 2), 'oak') for z in (-1, 15)]
    parts += [Part('rim', (x, 13.4, 1), (x + 2, 16.4, 15), 'oak', hide=('north', 'south')) for x in (-1, 15)]
    parts += [Part('plank', (1, 16, z0), (15, y, z1), m, hide=('down',)) for z0, z1, y, m in (
        (1, 4.4, 16.8, 'oak'), (4.4, 8.1, 16.6, 'oak_dark'), (8.1, 11.4, 16.85, 'oak'), (11.4, 15, 16.65, 'oak_dark'))]
    # Losa de piedra con el martillo
    parts += [box('slab_frame', (4.8, 16.8, 6), (7.4, 1.0, 8), 'copper', hide=('down',)),
              box('slab', (4.8, 17.6, 6), (6.6, 1.4, 7.2), 'stone', hide=('down',)),
              Part('hammer_head', (6.2, 18.3, 4.1), (8.4, 20.3, 7.9), 'steel', r=(0, 22.5, 0), origin=(4.8, 19, 6)),
              Part('hammer_handle', (0.6, 18.8, 5.5), (6.4, 19.8, 6.5), 'oak', r=(0, 22.5, 0), origin=(4.8, 19, 6)),
              Part('hammer_grip', (0.4, 18.3, 5.3), (2.2, 20.0, 6.7), 'red_wire', r=(0, 22.5, 0), origin=(4.8, 19, 6))]
    # Tornillo de banco con una chapa sujeta
    parts += [box('vise_base', (12.2, 17.0, 4.6), (4.2, 1.2, 4.6), 'iron', hide=('down',)),
              box('vise_slide', (12.2, 18.1, 3.8), (1.6, 1.2, 6.4), 'patina'),
              box('vise_jaw', (12.2, 19.2, 6.0), (4.6, 2.4, 1.4), 'patina'),
              box('vise_jaw', (12.2, 19.2, 3.2), (4.6, 2.4, 1.4), 'patina'),
              box('vise_work', (12.2, 20.0, 4.6), (3.0, 3.2, 1.4), 'polished'),
              box('vise_screw', (12.2, 18.1, 0.1), (0.9, 0.9, 1.4), 'rivet'),
              box('vise_handle', (12.2, 18.1, -0.5), (4, 0.6, 0.6), 'brass')]
    parts += [box('ingot', (10.2, 17.2, 10.6), (2.2, 1.4, 4), 'copper', hide=('down',)),
              box('ingot', (12.9, 17.2, 10.6), (2.2, 1.4, 4), 'copper', hide=('down',)),
              box('ingot', (11.6, 18.4, 10.6), (2.2, 1.1, 3.6), 'copper')]
    # Percha con las herramientas colgadas; se ve por los dos lados
    z = 14.2
    for x in (1.3, 14.7):
        parts += [box('post', (x, 20.1, z), (1.4, 7.4, 1.4), 'oak', hide=('down',)),
                  box('post_foot', (x, 17.0, z), (2, 1.4, 2), 'copper', hide=('down',)),
                  box('post_cap', (x, 24.0, z), (2, 0.8, 2), 'copper')]
    parts += [box('rail', (8, 23.0, z), (12, 1.0, 1.0), 'oak')]
    parts += [box('hook', (x, 22.3, z), (0.5, 0.8, 0.5), 'rivet') for x in (4, 8, 12)]
    parts += [box('mallet_head', (4, 21.1, z), (3.8, 1.9, 1.8), 'stone'),
              box('mallet_handle', (4, 18.8, z), (1.0, 3.0, 1.0), 'oak'),
              box('saw_handle', (8, 21.3, z), (2.2, 1.4, 1.2), 'red_wire'),
              box('saw_blade', (8, 19.6, z), (2.0, 2.2, 0.6), 'rivet'),
              box('saw_blade', (7.8, 18.0, z), (1.4, 1.4, 0.5), 'rivet'),
              *[box('saw_tooth', (9.2, y, z), (0.6, 0.5, 0.5), 'rivet') for y in (18.8, 19.6, 20.3)],
              box('wrench_head', (12, 21.2, z), (2.4, 1.6, 1.0), 'brass'),
              box('wrench_shaft', (12, 19.6, z), (1.0, 2.0, 0.8), 'brass'),
              box('wrench_jaw', (11.2, 18.0, z), (0.8, 1.8, 1.0), 'brass'),
              box('wrench_jaw', (12.8, 18.0, z), (0.8, 1.8, 1.0), 'brass'),
              box('wrench_jaw', (12, 18.5, z), (0.8, 0.8, 1.0), 'brass', hide=('east', 'west'))]
    return table('station_tech_basic', bury(body, parts), 'Mesa técnica básica')


def station_industrial():
    """T2: bloque de acero remachado con el tren de engranajes a la vista y una prensa de columnas con su volante."""
    gears = ('steel_plate', [(2, 4, 14, 12, 'dark')])
    body = shell('riveted', {'north': gears, 'south': gears, 'east': 'steel_plate', 'west': 'steel_plate',
                             'up': 'steel_plate', 'down': 'black_plate'})

    def train():
        out = [rel('bezel', 8, v, 11, 0.8, 0.9, 'brass') for v in (3.6, 12.4)]
        out += [rel('bezel', u, 8, 0.8, 8, 0.9, 'brass') for u in (2.9, 13.1)]
        out += unstick(cog_z((6.9, 8, 16.4), 3.5, 0.8, 'brass', hub='steel'))
        return out + pinion(11.0, 9.8, 1.9, 0.4, 'copper', 'steel')

    def hydraulics():
        gauge = unstick(dial(8, 10, 4.4, True, d=0.9), 0.03)
        gauge[4].frm[2] = 16  # la aguja, sin hueco por detrás
        out = []
        for u in (4.4, 11.6):
            out += [rel('cylinder', u, 8, 2.2, 10, 0.9, 'steel'), rel('flange', u, 3.6, 3.2, 1.0, 1.0, 'brass'),
                    rel('flange', u, 12.4, 3.2, 1.0, 1.0, 'brass')]
        return out + [rel('pipe', 8, 5, 5, 1.2, 0.6, 'copper')] + gauge

    parts = around(('north', 'south'), train) + around(('east', 'west'), hydraulics)
    parts += corners('armor', 0.6, 2.4, 0.1, 3, 'black_steel') + corners('armor', 0.6, 2.4, 13, 16.5, 'black_steel')
    # Prensa de husillo: bancada, dos columnas, travesaño, émbolo sobre una pieza al rojo y el engranaje que lo baja
    parts += [box('bed', (8, 16.3, 8), (13.6, 0.6, 8), 'black_steel', hide=('down',)),
              box('anvil', (8, 17.0, 8), (5.4, 0.8, 5.4), 'steel', hide=('down',)),
              box('billet', (8, 17.8, 8), (3.4, 0.8, 2.2), 'conductive_bar', hide=('down',))]
    for x in (2.6, 13.4):
        parts += tube('column', (x, 19.6, 8), 6.4, 0.9, 'rivet', axis='y')
        parts += [box('collar', (x, 17.0, 8), (2.6, 0.8, 2.8), 'brass', hide=('down',)),
                  box('nut', (x, 24.2, 8), (1.6, 0.6, 1.6), 'rivet', hide=('down',))]
    parts += [box('crosshead', (8, 22.9, 8), (13, 2.0, 3.6), 'steel'),
              box('crosshead_plate', (8, 22.9, 8), (6.4, 1.4, 4.4), 'brass_trim'),
              box('screw', (8, 24.9, 8), (1.6, 2.4, 1.6), 'rivet', hide=('down',))]
    parts += tube('ram', (8, 21.2, 8), 1.8, 1.1, 'rivet', axis='y')
    parts += [box('platen', (8, 19.8, 8), (5.4, 1.2, 4.6), 'steel'),
              box('platen_band', (8, 19.8, 8), (5.9, 0.5, 5.1), 'brass')]
    wheel = unstick(cog_z((8, 25.3, 8), 4.4, 0.8, 'brass', hub='steel'), back=True)
    parts += rotate_parts(wheel, rot(x=90), (8, 25.3, 8))
    parts += [box('lever', (1.4, 19.9, 8), (0.9, 5, 0.9), 'steel', r=(0, 0, 22.5)),
              box('lever_knob', (0.3, 22.6, 8), (1.6, 1.6, 1.6), 'red_wire')]
    return table('station_industrial', bury(body, parts), 'Mesa industrial')


def station_advanced():
    """T3: placas de circuitos grabados, ventanas de vidrio sobre el éter y un cristal animado entre bobinas."""
    window = ('circuit', [(5, 4, 11, 12, 'aether_crystal')])
    body = shell('polished', {'north': window, 'south': window, 'east': 'circuit', 'west': 'circuit', 'up': 'circuit',
                               'down': 'polished_engraved'})

    def glazed():
        out = [rel('bezel', 8, v, 7.6, 0.8, 0.95, 'brass') for v in (3.6, 12.4)]
        out += [rel('bezel', u, 8, 0.8, 8, 0.95, 'brass') for u in (4.6, 11.4)]
        # El canto del vidrio, casi opaco, queda bajo el marco.
        out += [Part('pane', (4.2, 3.2, 16), (11.8, 12.8, 16.6), 'glass', hide=[f for f in FACE_KEYS if f != 'south'])]
        return out + bolts([(4.6, 3.6), (11.4, 3.6), (4.6, 12.4), (11.4, 12.4)], d=1.05, s=0.6)

    def chip():
        out = [rel('leg', 8, v, 5.8, 0.8, 0.4, 'polished') for v in (7, 9)]
        out += [rel('leg', u, 8, 0.8, 5.8, 0.35, 'polished') for u in (7, 9)]
        return out + [rel('chip', 8, 8, 4.6, 4.6, 0.7, 'black_steel'), rel('chip_rim', 8, 8, 3.4, 3.4, 0.85, 'brass'),
                      rel('chip_core', 8, 8, 2.2, 2.2, 1.0, 'aether_gem')]

    parts = around(('north', 'south'), glazed) + around(('east', 'west'), chip)
    parts += corners('corner', 0.4, 2.2, 0.1, 2.4, 'brass')
    # Pedestal, vaso de vidrio y cristal
    parts += [box('pedestal', (8, 16.8, 8), (9.8, 1.6, 9.8), 'polished_engraved', hide=('down',)),
              box('cup', (8, 19.1, 8), (8.2, 5, 8.2), 'glass', hide=('up', 'down'))]
    parts += [box('cup_post', (x, 19.3, z), (0.9, 3.4, 0.9), 'polished', hide=('up', 'down'))
              for x in (3.9, 12.1) for z in (3.9, 12.1)]
    parts += [box('cup_rim', (8, 21.4, z), (9.1, 0.8, 0.9), 'brass') for z in (3.9, 12.1)]
    parts += [box('cup_rim', (x, 21.4, 8), (0.9, 0.8, 7.3), 'brass', hide=('north', 'south')) for x in (3.9, 12.1)]
    parts += [box('crystal', (8, 21.0, 8), (3.4, 7.6, 3.4), 'aether_crystal', r=(0, 45, 0), hide=('down',)),
              box('crystal_tip', (8, 25.2, 8), (2.4, 0.8, 2.4), 'aether_crystal', r=(0, 45, 0), hide=('down',)),
              box('crystal_tip', (8, 26.0, 8), (1.2, 0.8, 1.2), 'aether_crystal', r=(0, 45, 0), hide=('down',)),
              box('shard', (5.8, 19.6, 8.8), (1.9, 5.8, 1.9), 'aether_crystal', r=(0, 0, 22.5)),
              box('shard', (10.2, 19.2, 7.2), (1.9, 5, 1.9), 'aether_crystal', r=(0, 0, -22.5)),
              box('shard', (7.2, 18.9, 5.8), (1.7, 4.4, 1.7), 'aether_crystal', r=(-22.5, 0, 0)),
              box('shard', (8.8, 19.3, 10.2), (1.7, 5.2, 1.7), 'aether_crystal', r=(22.5, 0, 0))]
    for x in (1.6, 14.4):
        parts += [box('bus', (x, 16.2, 8), (0.9, 0.4, 10.4), 'copper', hide=('down', 'north', 'south')),
                  box('bus', (8, 16.2, x), (10.4, 0.4, 0.9), 'copper', hide=('down', 'east', 'west'))]
        for z in (1.6, 14.4):
            parts += [box('coil_base', (x, 16.4, z), (2.4, 0.8, 2.4), 'black_steel', hide=('down',)),
                      box('coil', (x, 17.5, z), (1.6, 1.4, 1.6), 'coil', hide=('down',)),
                      box('coil_ball', (x, 18.7, z), (2.0, 1.0, 2.0), 'polished')]
    return table('station_advanced', bury(body, parts), 'Mesa avanzada')


def models():
    return [station_tech_basic(), station_industrial(), station_advanced()]


# ================================================================ comprobaciones

# Lados, como en la Fase 2; arriba va la silueta. El tope de piezas (battery_bank) y el de píxeles de textura (un modelo
# animado, 64 x 1024) son los de la Fase 2: una mesa fija cabe en 128 x 128 y gasta la cuarta parte que una animada.
LIMITS = ((-1.05, 17.05), (0.0, 26.5), (-1.05, 17.05))
MAX_PARTS, MAX_PIXELS = 171, 64 * 1024


def table(ident, parts, name, frames=None, frametime=2):
    it = Item(ident, parts, M, style='furniture', base='paper', name=name, density=DENSITY)
    if frames and it.animated:
        it.paint(frames=frames)
        it.frametime = frametime
    lo, hi = it.bounds()
    for k in range(3):
        assert LIMITS[k][0] <= lo[k] + 1e-6 and hi[k] <= LIMITS[k][1] + 1e-6, \
            '%s se sale de los límites en %s: %s..%s' % (ident, 'xyz'[k], lo[k], hi[k])
    pixels = it.side * it.side * len(it.frames)
    assert len(it.parts) <= MAX_PARTS and pixels <= MAX_PIXELS and it.density == DENSITY, \
        '%s pesa más que la Fase 2: %d piezas, %d píxeles, densidad %s' % (ident, len(it.parts), pixels, it.density)
    # La skill encoge el icono según la altura del modelo; se ajusta a lo que ocupa de verdad en la ranura.
    gui = it.display['gui']
    vs = [apply(display_rot(gui['rotation']), [c - 8 for c in v]) for p in it.parts for v in p.vertices()]
    lo, hi = ([fn(v[k] for v in vs) for k in (0, 1)] for fn in (min, max))
    s = round(min(15.4 / (b - a) for a, b in zip(lo, hi)), 4)
    gui['scale'] = [s] * 3
    gui['translation'] = [round(-s * (a + b) / 2.0, 3) for a, b in zip(lo, hi)] + [0]
    return it


GAP = 0.016  # lo que separa de la rejilla la escala 1.002 del display
NORMAL = {f: [(1 if up else -1) if j == k else 0 for j in range(3)] for f, (k, up) in AXIS.items()}


def inside(p, q):
    """El punto `q` está dentro de la pieza `p`."""
    d = [a - b for a, b in zip(q, p.origin)]
    local = [sum(p.m[j][k] * d[j] for j in range(3)) + p.origin[k] for k in range(3)]
    return all(a < c < b for a, b, c in zip(p.frm, p.to, local))


def overlap(qa, qb, n):
    """Puntos repartidos por la zona común de dos caras en el plano de normal `n`; ninguno si solo se rozan."""
    poly = list(qb)  # recorte de Sutherland-Hodgman; las esquinas de qa van en sentido antihorario
    for a, b in zip(qa, qa[1:] + qa[:1]):
        e = [y - x for x, y in zip(a, b)]
        w = [n[1] * e[2] - n[2] * e[1], n[2] * e[0] - n[0] * e[2], n[0] * e[1] - n[1] * e[0]]
        side = [sum((x - y) * z for x, y, z in zip(v, a, w)) for v in poly]
        out = []
        for v, u, sv, su in zip(poly, poly[1:] + poly[:1], side, side[1:] + side[:1]):
            if sv >= 0:
                out.append(v)
            if sv * su < 0:
                out.append([x + (y - x) * sv / (sv - su) for x, y in zip(v, u)])
        poly = out
    points = []
    for b, c in zip(poly[1:], poly[2:]):
        e, g = ([y - x for x, y in zip(poly[0], v)] for v in (b, c))
        if math.hypot(e[1] * g[2] - e[2] * g[1], e[2] * g[0] - e[0] * g[2], e[0] * g[1] - e[1] * g[0]) > 0.01:
            points += [[x + (u + 0.5) / 8 * y + (v + 0.5) / 8 * z for x, y, z in zip(poly[0], e, g)]
                       for u in range(8) for v in range(7 - u)]
    return points


def check(it, block=True):
    """Lo que en el juego saldría mal y en las vistas previas no se nota. `block=False`: no hay ningún bloque dentro."""
    def alpha(i, f):
        x, y, w, h = it.uv[i, f]
        return min(px[3] for fr in it.frames for row in fr[y:y + h] for px in row[x:x + w])

    # Cada punto de las seis caras del bloque lo tapa una sola cara: con cero se vería la rejilla y con dos parpadearía.
    for f in FACE_KEYS if block else ():
        k, up = AXIS[f]
        rects = []
        for i, p in enumerate(it.parts):
            if f not in p.hide and not any(p.angles()) and abs((p.to[k] - 16) if up else p.frm[k]) < GAP:
                a, b = ([max(0.0, min(16.0, c[j])) for j in range(3) if j != k] for c in (p.frm, p.to))
                if a[0] < b[0] and a[1] < b[1]:
                    assert alpha(i, f) == 255, '%s: %s no es opaca en la cara %s' % (it.id, p.name, f)
                    rects.append((a, b))
        us, vs = (sorted({0.0, 16.0, *[c[j] for q in rects for c in q]}) for j in (0, 1))
        for u, v in ((u, v) for u in zip(us, us[1:]) for v in zip(vs, vs[1:])):
            n = sum(a[0] <= u[0] and u[1] <= b[0] and a[1] <= v[0] and v[1] <= b[1] for a, b in rects)
            assert n == 1, '%s: cara %s, zona %s x %s tapada por %d caras' % (it.id, f, u, v, n)

    # Detrás de una cara quitada hay otra pieza o el bloque; si no, se ve el interior hueco.
    own = [p for p in it.parts if p.mat != 'glass']
    solids = own + ([Part('block', (0, 0, 0), (16, 16, 16), 'dark')] if block else [])
    for p in own:
        for f in p.hide:
            a, b, c = p.face_corners(f)
            n = apply(p.m, NORMAL[f])
            for u, v in ((u, v) for u in range(8) for v in range(8)):
                q = [x + (u + 0.5) / 8 * (y - x) + (v + 0.5) / 8 * (z - x) + 0.004 * w
                     for x, y, z, w in zip(a, b, c, n)]
                assert any(inside(s, q) for s in solids if s is not p), '%s: %s está hueco por %s en %s' % (
                    it.id, p.name, f, [round(x, 2) for x in q])

    # Dos caras visibles que miran al mismo lado, casi en el mismo plano y solapadas parpadean.
    faces = []
    for i, f in it.uv:
        a, b, c = it.parts[i].face_corners(f)
        d = [y + z - x for x, y, z in zip(a, b, c)]
        faces.append((i, [a, c, d, b], apply(it.parts[i].m, NORMAL[f])))
    for n, (i, qa, na) in enumerate(faces):
        for j, qb, nb in faces[n + 1:]:
            if i == j or sum(x * y for x, y in zip(na, nb)) < 0.9999:
                continue
            if abs(sum((x - y) * z for x, y, z in zip(qa[0], qb[0], na))) >= GAP:
                continue
            for spot in overlap(qa, qb, na):
                q = [c + 2 * GAP * x for c, x in zip(spot, na)]
                assert any(inside(p, q) for p in it.parts if p.mat != 'glass'), '%s: %s y %s parpadean en %s' % (
                    it.id, it.parts[i].name, it.parts[j].name, [round(c, 2) for c in spot])


# ================================================================ construcción y vistas previas

def build(items, spec=__file__, out=OUT, pack=PACK):
    """Construye `spec` en `out` y copia a `pack` solo los archivos de `items`. Lo usa también la Fase 4."""
    subprocess.run([sys.executable, os.path.join(SKILL, 'build.py'), os.path.abspath(spec), '--out', out,
                    '--targets', 'vanilla'], check=True)
    copy_to(items, out, pack)


def copy_to(items, out, pack):
    """Copia a `pack` los archivos de `items`, ya construidos en `out`."""
    src = os.path.join(out, 'vanilla', NS + '-resourcepack', 'assets', NS)
    dst = os.path.join(pack, 'assets', NS)
    for it in items:
        files = ['items/%s.json', 'models/item/%s.json', 'textures/item/%s.png']
        mcmeta = 'textures/item/%s.png.mcmeta'
        if it.animated:
            files.append(mcmeta)
        elif os.path.exists(os.path.join(dst, mcmeta % it.id)):
            os.remove(os.path.join(dst, mcmeta % it.id))  # de cuando era animada
        for f in files:
            os.makedirs(os.path.dirname(os.path.join(dst, f % it.id)), exist_ok=True)
            shutil.copyfile(os.path.join(src, f % it.id), os.path.join(dst, f % it.id))


def blended(it, side):
    """
    Las vistas de la Fase 2 con el vidrio translúcido. El render solo distingue entre opaco e invisible, así que se
    promedia uno por cada nivel de opacidad de la textura, con los píxeles que llegan a ese nivel como opacos.
    """
    levels = sorted({0, 255, *[px[3] for row in it.px for px in row]})
    out = None
    for lo, hi in zip(levels, levels[1:]):
        cut = copy.copy(it)
        cut.frames = [[[px[:3] + (255 if px[3] >= hi else 0,) for px in row] for row in it.px]]
        shots = views(cut, side)
        if out is None:
            out = [[[(0, 0, 0, 0)] * side for _ in range(side)] for _ in shots]
        k = (hi - lo) / 255.0
        # El color pesa según su opacidad: si no, el vidrio sin nada detrás saldría oscuro.
        out = [[[tuple(a + k * b for a, b in zip(p, [c * q[3] for c in q[:3]] + [q[3]])) for p, q in zip(*rows)]
                for rows in zip(*pair)] for pair in zip(out, shots)]
    return [[[tuple(int(round(c / (p[3] or 1))) for c in p[:3]) + (int(round(p[3])),) for p in row] for row in img]
            for img in out]


def previews(items, out, page='hoja'):
    os.makedirs(out, exist_ok=True)
    shots = [blended(it, 320) for it in items]
    pages = {it.id: sheet(v, cols=3) for it, v in zip(items, shots)}
    pages[page] = sheet([v[k] for k in range(3) for v in shots], cols=len(shots))
    for name, img in pages.items():
        with open(os.path.join(out, name + '.png'), 'wb') as f:
            f.write(png_bytes(img))


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase3'
    tables = models()
    for table_item in tables:
        check(table_item)
    build(tables)
    previews(tables, target)
    print('Vistas previas: %d mesas en %s' % (len(tables), target))
