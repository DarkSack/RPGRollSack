"""
Arte de RPGRoll-Utilities-Machines: las cinco máquinas de la Fase 4A, cada una parada (<id>) y en marcha (<id>_on).
Desde la raíz del repo:

    python utilities-machines/art/maquinas.py [carpeta de vistas previas]

Usa los materiales, las comprobaciones y el constructor de las mesas (utilities/art/fase3/mesas.py), porque el portador
es la misma rejilla de cobre. Escribe los modelos y pack.yml en el pack embebido de este módulo, y una vista previa por
máquina más maquinas.png con todas, por defecto en E:/Dev/RPGRoll/docs/utilities/arte/fase4. Los fondos de los menús los
hace utilities/art/fase3/fondos.py.

Los cuatro lados de cada máquina son iguales: sus caras se configuran en el menú y no miran a ningún sitio. Lo que sube
por encima del bloque no se sale de su planta, así que otra máquina puesta encima lo tapa entero.
"""
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'utilities', 'art', 'fase3'))
sys.dont_write_bytecode = True

import mesas  # noqa: E402
from mesas import *  # noqa: E402,F403
from mesas import AUTHOR, NAMESPACE, TITLE, _at  # noqa: E402,F401
from energia import CREAM, octo, sides  # noqa: E402

# Después de importar: las mesas traen sus propios HERE, MODULE, OUT y PACK.
MODULE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(MODULE, 'build', 'arte-fase4')
PACK = os.path.join(MODULE, 'src', 'main', 'resources', 'resourcepack')
PACK_YML = """# Modelos de RPGRoll-Utilities-Machines, generados con utilities-machines/art/maquinas.py (skill minecraft-models).
id: rpgroll-utilities-machines
name: rpgroll-utilities-machines
version: '1.0'
author: 'RPGRoll'
namespace: rpgroll_utilities
priority: 26
description: 'Modelos de RPGRoll-Utilities-Machines'
"""
ALL = ('north', 'south', 'east', 'west')

# ================================================================ materiales propios


def origin(p, f):
    """Esquina de arriba a la izquierda de la cara en el bloque: el dibujo sigue de una pieza a otra."""
    u = {'north': 16 - p.to[0], 'south': p.frm[0], 'east': 16 - p.to[2], 'west': p.frm[2]}.get(f, p.frm[0])
    return int(round(u)), int(round(32 - p.to[1] if f in ALL else p.frm[2]))


def bricks(m, f, w, h, rnd, p, phase, i):
    """Ladrillo de 6 x 3 píxeles con la junta oscura y cada ladrillo en su tono."""
    r, (u0, v0) = m['ramp'], origin(p, f)
    px = []
    for y in range(h):
        row = []
        for x in range(w):
            a, b = y + v0, x + u0
            b += 3 * (a // 3 % 2)
            tone = ((a // 3) * 7 + (b // 6) * 5) % 4 * 0.5
            joint = a % 3 == 2 or b % 6 == 5
            row.append(_at(r, (1.0 if joint else 3.6 + tone) + rnd.uniform(-0.4, 0.4)))
        px.append(row)
    return px


def teeth(m, f, w, h, rnd, p, phase, i):
    """Rodillo dentado: dientes al tresbolillo que corren a lo largo del giro (option spin=1/-1; 0, parado)."""
    r = m['ramp']
    shift = int(round(phase * 4)) * m['spin']
    px = []
    for y in range(h):
        row = []
        for x in range(w):
            k = (y - shift + 2 * (x // 2 % 2)) % 4
            row.append(_at(r, (6.6, 4.6, 1.6, 0.4)[k] + rnd.uniform(-0.2, 0.2)))
        px.append(row)
    return px


def hazard(m, f, w, h, rnd, p, phase, i):
    """Franjas diagonales amarillas y negras, gastadas."""
    r, e = m['ramp'], m['dark']
    return [[_at(r if (x + y) // 3 % 2 else e, 4.4 + rnd.uniform(-0.8, 0.8)) for x in range(w)] for y in range(h)]


PAINTERS.update({'bricks': bricks, 'teeth': teeth, 'hazard': hazard})

TOOTH = ramp('#101216', '#59616c', '#d4dce4')
HOT = ramp('#7a1200', '#ff5a1e', '#ffe29a')
mat('brick', 'bricks', ramp('#3c2018', '#95503a', '#c88466'))
mat('brick_dark', 'bricks', ramp('#17181c', '#4a4c55', '#83868f'))
mat('porcelain', 'flat', CREAM, tone=5)
mat('element', 'grip', ramp('#24201f', '#6a5a54', '#a8948a'))
mat('element_on', 'energy', HOT, glow=15, cycles=1.0)
mat('oven', 'flat', ramp('#0c0706', '#1d1210', '#2c1c18'), tone=3)
mat('oven_on', 'energy', ramp('#3a0600', '#a82408', '#ff7a2c'), glow=10, cycles=1.0)
mat('teeth', 'teeth', TOOTH, spin=0)
mat('teeth_fwd', 'teeth', TOOTH, spin=1, animate=True)
mat('teeth_back', 'teeth', TOOTH, spin=-1, animate=True)
mat('green', 'metal', ramp('#12301a', '#3f8a4c', '#a6e0a0'))
mat('green_plate', 'plate', ramp('#12301a', '#3a7c46', '#8ccf8c'), panel=6)
mat('blue', 'metal', ramp('#0c2038', '#2f6aa8', '#9ccaf2'))
mat('violet', 'metal', ramp('#22143a', '#6d4a9e', '#c8a8ee'))
mat('violet_plate', 'plate', ramp('#22143a', '#5f4090', '#b090dc'), panel=6)
mat('hazard', 'hazard', ramp('#6a4a06', '#e6b422', '#fff0a0'), dark=ramp('#08080a', '#1c1c20', '#303038'))
mat('rubble', 'cobble', ramp('#3a3b3f', '#7d7f85', '#b4b6bb'), cell=2.6)
mat('dense', 'cobble', ramp('#26272b', '#565960', '#8c9098'), cell=2)
mat('slag', 'cracked', ramp('#0e0c0d', '#2c2728', '#4c4546'), energy=ramp('#180a06', '#381810', '#4a2418'), every=12)
mat('melt_copper', 'energy', ramp('#8a1c00', '#ff6a26', '#ffd08a'), glow=15, cycles=1.0)
mat('melt_gold', 'energy', ramp('#a04a00', '#ffb21e', '#fff6b0'), glow=15, cycles=1.0)
mat('melt_silver', 'energy', ramp('#8a4a30', '#ffd8b0', '#ffffff'), glow=15, cycles=1.0)
mat('billet_off', 'metal', ramp('#20242a', '#7a848e', '#d0d8e0'))
mat('billet_on', 'energy', HOT, glow=13, cycles=1.0)

# ================================================================ piezas comunes


def collar(name, c, half, t, y0, y1, m):
    """Marco cuadrado hueco, visto desde arriba: medio lado `half` y pared de `t`."""
    (x, z), i = c, half - t
    return [Part(name, (x - half, y0, z - half), (x + half, y1, z - i), m),
            Part(name, (x - half, y0, z + i), (x + half, y1, z + half), m),
            Part(name, (x - half, y0, z - i), (x - i, y1, z + i), m, hide=('north', 'south')),
            Part(name, (x + i, y0, z - i), (x + half, y1, z + i), m, hide=('north', 'south'))]


def frame(name, u0, v0, u1, v1, w, d, m):
    """Marco en relieve por fuera del rectángulo."""
    cu, cv = (u0 + u1) / 2.0, (v0 + v1) / 2.0
    return [rel(name, cu, v1 + w / 2, u1 - u0 + 2 * w, w, d, m), rel(name, cu, v0 - w / 2, u1 - u0 + 2 * w, w, d, m),
            rel(name, u0 - w / 2, cv, w, v1 - v0, d, m), rel(name, u1 + w / 2, cv, w, v1 - v0, d, m)]


def slab(name, x, y0, z, sx, h, sz, m):
    """Caja apoyada en y0."""
    return box(name, (x, y0 + h / 2.0, z), (sx, h, sz), m)


def rod(name, x, z, y0, y1, r, m):
    return tube(name, (x, (y0 + y1) / 2.0, z), y1 - y0, r, m, axis='y')


def lamp(u, v, on):
    """Piloto: en las máquinas sin fuego dice de lejos si están en marcha."""
    return [rel('lamp_rim', u, v, 2.2, 1.6, 1.0, 'brass'), rel('lamp', u, v, 1.2, 1.0, 1.04, 'bulb_amber' if on else 'bulb_off')]


CORNERS = [(x, z) for x in (0, 1) for z in (0, 1)]

# ================================================================ máquinas


def furnace_electric(on):
    """Horno eléctrico: ladrillo con aristas de cobre, resistencias a la vista, cúpula y aisladores de porcelana."""
    heat, oven = ('element_on', 'oven_on') if on else ('element', 'oven')
    face = ('brick', [(4, 4, 12, 11, oven)])
    body = shell('copper', {**sides(face), 'up': 'brick', 'down': 'brick_dark'})

    def front():
        out = frame('door', 4, 4, 12, 11, 0.9, 0.9, 'copper')
        out += [rel('element', 8, v, 8, 1.1, 0.6, heat) for v in (5.3, 7.5, 9.7)]
        out += [rel('holder', u, 7.5, 0.7, 7, 0.75, 'porcelain') for u in (6.0, 10.0)]
        out += bolts([(3.55, 3.55), (12.45, 3.55), (3.55, 11.45), (12.45, 11.45)], d=1.0, s=0.6)
        for u in (5.2, 10.8):
            out += [rel('insulator', u, 13.0, 2.0, 1.4, 0.7, 'porcelain'), rel('terminal', u, 13.0, 0.9, 0.9, 1.0, 'copper')]
        return out

    parts = around(ALL, front) + corners('foot', 0.4, 2.3, 0.1, 2.2, 'iron')
    parts += [slab('dome', 8, 16, 8, 11, 2.6, 11, 'brick'), slab('dome', 8, 18.6, 8, 8.6, 2.2, 8.6, 'brick'),
              slab('dome_band', 8, 18.2, 8, 11.5, 0.8, 11.5, 'copper'), slab('dome_band', 8, 20.4, 8, 9.1, 0.7, 9.1, 'copper'),
              slab('dome', 8, 21.1, 8, 5.6, 1.4, 5.6, 'brick')]
    parts += collar('vent', (8, 8), 3.1, 0.9, 22.5, 23.9, 'copper')
    parts += [slab('vent_fire', 8, 22.5, 8, 4.4, 0.4, 4.4, heat)]
    for s in ALL:  # mirillas de la cúpula
        parts += on_side(s, [box('peep', (8, 19.55, 12.35), (3.4, 1.1, 0.3), oven, hide=('north',)),
                             box('peep_rim', (8, 19.55, 12.3), (4.4, 1.7, 0.2), 'iron', hide=('north',))])
    for i, k in CORNERS:
        x, z = 1.5 + 13 * i, 1.5 + 13 * k
        parts += [slab('post', x, 16, z, 1.0, 5.6, 1.0, 'copper'), slab('post_cap', x, 21.4, z, 1.5, 1.0, 1.5, 'copper')]
        parts += [slab('shed', x, 16.4 + 1.6 * n, z, 2.4, 0.9, 2.4, 'porcelain') for n in range(3)]
    return body, parts


def crusher(on):
    """Trituradora: tolva de chapa verde y dos rodillos dentados, en la tolva y en cada lado."""
    a, b = ('teeth_fwd', 'teeth_back') if on else ('teeth', 'teeth')
    face = ('steel_plate', [(3, 3, 13, 13, 'dark')])
    body = shell('black_steel', {**sides(face), 'up': ('steel_plate', [(4, 4, 12, 12, 'dark')]), 'down': 'black_plate'})

    def rollers():
        out = frame('bezel', 3, 3, 13, 13, 0.9, 0.95, 'green')
        for v, m in ((10.4, a), (5.6, b)):
            out += [rel('roller', 8, v, 8.4, 4.2, 0.45, m), rel('roller', 8, v, 8.2, 3.0, 0.75, m),
                    rel('roller', 8, v, 8.0, 1.6, 0.98, m)]
            out += [rel('bearing', u, v, 0.8, 2.4, 0.85, 'brass') for u in (3.4, 12.6)]
        return out + lamp(8, 13.5, on) + bolts([(2.55, 2.55), (13.45, 2.55), (2.55, 13.45), (13.45, 13.45)], d=1.03, s=0.6)

    parts = around(ALL, rollers)
    # Tolva: tres tramos que se abren hacia arriba y el borde
    for n, (half, y0, y1) in enumerate(((5.4, 16, 18), (6.3, 18, 20.2), (7.2, 20.2, 22.4))):
        parts += collar('hopper', (8, 8), half, 1.2, y0, y1, 'green_plate')
    parts += collar('hopper_rim', (8, 8), 7.8, 1.9, 22.4, 23.4, 'brass')
    for i, k in CORNERS:
        parts += [slab('strut', 2.0 + 12 * i, 16, 2.0 + 12 * k, 1.0, 4.0, 1.0, 'black_steel')]
    for z, m in ((6.0, a), (10.0, b)):
        parts += tube('drum', (8, 16.7, z), 8.4, 1.9, m, axis='x')
    if on:  # piedra cayendo a los rodillos
        parts += [box('rock', (5.6, 18.9, 8.0), (2.6, 2.2, 2.4), 'rubble', r=(0, 22.5, 0)),
                  box('rock', (9.7, 19.1, 6.2), (2.8, 2.4, 2.6), 'rubble', r=(0, -22.5, 0)),
                  box('rock', (9.4, 18.8, 10.2), (2.2, 2.0, 2.2), 'rubble', r=(0, 45, 0)),
                  box('rock', (7.4, 20.8, 8.6), (2.4, 1.8, 2.2), 'rubble', r=(22.5, 0, 0))]
    return body, parts


def alloy_smelter(on):
    """Fundidora: tres bocas que vierten en un crisol, sobre un cuerpo de ladrillo refractario."""
    melts = ('melt_copper', 'melt_gold', 'melt_silver') if on else ('slag',) * 3
    pool = 'melt_gold' if on else 'slag'
    body = shell('black_steel', {**sides('brick_dark'), 'up': 'brick_dark', 'down': 'black_plate'})

    def front():
        out = []
        for u, m in zip((3.9, 8.0, 12.1), melts):  # las tres bocas y su caño
            out += unstick(octo('mouth_rim', u, 12.0, 3.4, 0.6, 'brass')) + [rel('mouth', u, 12.0, 1.8, 1.8, 0.85, m)]
            out += [rel('spout', u, 9.4, 1.2, 1.9, 0.5, 'copper')]
        # Crisol en escalones, con el metal a ras del labio y el chorro
        out += [rel('lip', 8, 8.0, 11.6, 1.0, 0.95, 'iron'), rel('pool', 8, 8.65, 10.4, 0.5, 0.7, pool),
                rel('crucible', 8, 6.5, 10.4, 2.0, 0.8, 'iron'), rel('crucible', 8, 4.8, 8.8, 1.6, 0.7, 'iron'),
                rel('crucible', 8, 3.5, 6.6, 1.2, 0.6, 'iron'), rel('gate', 8, 5.6, 2.8, 2.8, 0.95, 'brass'),
                rel('gate_melt', 8, 5.6, 1.4, 1.4, 1.02, pool)]
        return out + bolts([(4.2, 6.5), (11.8, 6.5)], d=1.0, s=0.7)

    parts = around(ALL, front) + corners('armor', 0.5, 2.3, 0.1, 2.6, 'black_steel')
    parts += [slab('plinth', 8, 16, 8, 14.6, 1.0, 14.6, 'brick_dark')]
    for (x, z), h, m in zip(((4.5, 4.5), (11.5, 4.5), (8.0, 11.4)), (4.6, 6.0, 7.4), melts):
        y = 17 + h
        parts += collar('stack', (x, z), 2.7, 0.8, 17, y, 'iron') + collar('stack_lip', (x, z), 3.2, 1.2, y, y + 1.0, 'brass')
        parts += collar('stack_band', (x, z), 2.95, 0.4, 18.2, 19.0, 'copper')
        parts += [slab('melt', x, 17, z, 3.8, h + 0.2, 3.8, m)]
    return body, parts


def compactor(on):
    """Compactadora: cuatro pistones en las esquinas bajan un yugo sobre el bloque del centro."""
    stone = 'dense' if on else 'rubble'
    face = ('black_plate', [(3, 3, 13, 13, 'dark')])
    body = shell('brass_trim', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        s = 4.0 if on else 4.8  # lado del bloque
        reach = (s / 2 + 0.5) if on else s / 2 + 1.5  # del centro a la mitad de la cabeza del pistón
        out = [rel('block', 8, 8, s, s, 0.5, stone)]
        for side in range(4):
            horiz, sign = side % 2 == 0, 1 if side < 2 else -1

            def at(name, dist, along, across, d, m):
                u, v = (8 + sign * dist, 8) if horiz else (8, 8 + sign * dist)
                return rel(name, u, v, *((along, across) if horiz else (across, along)), d, m)
            out += [at('cylinder', 5.4, 1.6, 3.4, 0.95, 'blue'), at('rod', (reach + 4.6) / 2, 4.6 - reach, 1.2, 0.55, 'rivet'),
                    at('head', reach, 1.0, 3.8, 0.8, 'steel')]
        return out + [rel('corner', u, v, 2.0, 2.0, 0.6, 'hazard') for u in (3.6, 12.4) for v in (3.6, 12.4)] + lamp(8, 14.6, on)

    parts = around(ALL, front)
    top = 20.4 if on else 23.6  # cara de abajo del yugo
    parts += [slab('bed', 8, 16, 8, 8.6, 0.8, 8.6, 'steel'),
              slab('block', 8, 16.8, 8, 6.6, 2.4, 6.6, stone) if on else slab('block', 8, 16.8, 8, 5.6, 4.0, 5.6, stone),
              slab('ram', 8, 19.2 if on else 22.2, 8, 7.2, 1.2 if on else 1.4, 7.2, 'steel')]
    for i, k in CORNERS:
        x, z = 2.6 + 10.8 * i, 2.6 + 10.8 * k
        parts += [slab('flange', x, 16, z, 3.8, 0.7, 3.8, 'brass')] + rod('cylinder', x, z, 16.7, 19.6, 1.5, 'blue')
        parts += [slab('gland', x, 19.6, z, 2.6, 0.5, 2.6, 'brass')] + rod('rod', x, z, 20.1, top + 0.1, 0.8, 'rivet')
        parts += [slab('nut', x, top + 1.9, z, 2.0, 0.7, 2.0, 'brass')]
    parts += [slab('yoke', 8, top, 8, 15.2, 1.9, 15.2, 'hazard'), slab('yoke_plate', 8, top + 1.9, 8, 7.6, 0.6, 7.6, 'blue')]
    return body, parts


def press_industrial(on):
    """Prensa industrial: columna con brazo, husillo, plancha ancha y un volante vertical al costado."""
    billet = 'billet_on' if on else 'billet_off'
    face = ('riveted', [(3, 3, 13, 13, 'dark')])
    body = shell('steel', {**sides(face), 'up': 'steel_plate', 'down': 'black_plate'})

    def front():
        v = 5.9 if on else 7.6  # plancha
        out = [rel('guide', u, 8, 1.0, 10, 0.5, 'rivet') for u in (3.9, 12.1)]
        out += [rel('screw', 8, (v + 12.6) / 2, 1.4, 12.6 - v, 0.4, 'rivet'), rel('platen', 8, v, 9.8, 1.5, 0.98, 'violet'),
                rel('anvil', 8, 3.5, 7.6, 0.8, 0.8, 'steel'), rel('billet', 8, 4.5, 5.6, 1.4, 0.7, billet)]
        return out + pinion(8, 11.0, 2.4, 0.55, 'brass', 'steel')

    parts = around(ALL, front) + corners('armor', 0.6, 2.3, 0.1, 2.6, 'black_steel') + corners('armor', 0.6, 2.3, 13.4, 16.3, 'black_steel')
    y = 18.4 if on else 20.6  # cara de abajo de la plancha
    parts += [slab('bed', 7.2, 16, 6.2, 11.6, 0.9, 9.6, 'black_steel'), slab('anvil', 7.2, 16.9, 5.4, 7.0, 0.7, 5.4, 'steel'),
              slab('billet', 7.2, 17.6, 5.4, 5.0, 0.8, 3.6, billet)]
    parts += [slab('column', 7.2, 16, 13.2, 6.6, 9.4, 4.2, 'violet_plate'), slab('column_foot', 7.2, 16, 13.0, 8.4, 1.6, 5.4, 'violet'),
              slab('arm', 7.2, 22.8, 7.0, 5.0, 2.8, 12.0, 'violet_plate'), slab('arm_cap', 7.2, 25.4, 7.2, 5.6, 0.7, 12.8, 'brass')]
    parts += rod('screw', 7.2, 5.4, y + 1.2, 22.9, 1.0, 'rivet')
    parts += [slab('screw_nut', 7.2, 22.0, 5.4, 3.4, 0.9, 3.4, 'brass'), slab('platen', 7.2, y, 5.4, 9.8, 1.2, 8.0, 'steel'),
              slab('platen_band', 7.2, y + 0.35, 5.4, 10.4, 0.5, 8.6, 'brass')]
    wheel = unstick(cog_z((13.0, 20.9, 11.0), 4.3, 1.2, 'brass', hub='steel'), back=True)
    if on:
        rotate_parts(wheel, rot(z=18), (13.0, 20.9, 11.0))
    parts += rotate_parts(wheel, rot(y=90), (13.0, 20.9, 11.0))
    parts += [box('axle', (11.6, 20.9, 11.0), (3.6, 1.3, 1.3), 'rivet')]
    return body, parts


MACHINES = ((furnace_electric, 'Horno eléctrico'), (crusher, 'Trituradora'), (alloy_smelter, 'Fundidora de aleaciones'),
            (compactor, 'Compactadora'), (press_industrial, 'Prensa industrial'))


def machine(make, on, name):
    body, parts = make(on)
    it = table(make.__name__ + ('_on' if on else ''), bury(body, parts), name, 4, 2 if make is crusher else 5)
    for p in it.parts:
        assert p.to[1] <= 17 or all(-0.01 <= v[k] <= 16.01 for v in p.vertices() for k in (0, 2) if v[1] > 17), \
            '%s: %s asoma de la planta del bloque por arriba' % (it.id, p.name)
    return it


def models():
    return [machine(make, on, name) for make, name in MACHINES for on in (False, True)]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase4'
    items = models()
    for item in items:
        mesas.check(item)
    mesas.build(items, __file__, OUT, PACK)
    with open(os.path.join(PACK, 'pack.yml'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(PACK_YML)
    mesas.previews(items, target, 'maquinas')
    print('Vistas previas: %d modelos en %s' % (len(items), target))
