"""Modelos de RPGRoll-Vehicles. Frente = +z, 16 = un bloque; el pivote de cada pieza queda en (8, 8, 8).

Las piezas se montan sueltas: la posición de cada una va en vehicles/*.yml y modules/*.yml (campo at, en bloques). Desde la raíz del
repo, con la skill minecraft-models:

    python -I machines-vehicles/art/construir.py [ruta a minecraft-models/scripts]
"""
import math
import random

from mcmodel import *

NAMESPACE = 'rpgroll_vehicles'
TITLE = 'RPGRoll-Vehicles'
YELLOW = ('#5a3a00', '#d8941a', '#ffd873')
CHASSIS = 6  # altura del chasis de la ligera


def mats(paint):
    return {
        'body': material('plate', ramp(*paint), panel=14),
        'body2': material('metal', ramp(*paint)),
        'frame': material('plate', ramp('#15171b', '#3b4149', '#7d8792'), panel=10),
        'steel': material('metal', ramp('#22262d', '#77818d', '#dfe6ee')),
        'bright': material('metal', ramp('#5d6671', '#b9c3ce', '#ffffff')),
        'copper': material('metal', ramp('#4a2110', '#b8683a', '#f3b98a')),
        'rubber': material('flat', ramp('#0d0e10', '#1e2023', '#34373c')),
        'black': material('flat', ramp('#0b0b0d', '#17181b', '#2a2c30')),
        'yellow': material('flat', ramp('#a86f00', '#f2b21a', '#ffd95c')),
        'glass': material('metal', ramp('#0f2c3a', '#2f7d9c', '#a9ecff')),
        'lamp': material('flat', ramp('#fff0b0', '#fffbe0', '#ffffff'), glow=15),
        'cell': material('energy', ramp('#003a4a', '#12c8e8', '#c8fbff'), glow=13),
        'hot': material('energy', ramp('#4a0a00', '#ff6a18', '#ffe6a0'), glow=12),
        'violet': material('energy', ramp('#2a0050', '#a040ff', '#f0d0ff'), glow=14),
    }


def both(parts):
    return list(parts) + [mirror(p) for p in parts]


def wheel(x, z, r, w):
    p = tube('tire', (x, r, z), w, r, 'rubber', axis='x', round=True)
    for i in range(10):
        a = i * 36
        p.append(box('lug', (x, r + (r + .1) * math.cos(math.radians(a)), z + (r + .1) * math.sin(math.radians(a))),
                     (w + .5, 1.3, 1.9), 'black', r=(a, 0, 0)))
    s = 1 if x > 0 else -1
    p += tube('hub', (x + s * .6, r, z), w, r * .56, 'body2', axis='x', round=True)
    p += tube('axle', (x + s * 1.1, r, z), w, r * .24, 'bright', axis='x', round=True)
    return p


def wheels(xs, zs, r, w):
    return [q for z in zs for x in (xs, -xs) for q in wheel(x, z, r, w)]


def track(x, z0, z1, h, w):
    L, zc = z1 - z0, (z0 + z1) / 2
    p = [box('t', (x, h / 2, zc), (w - 1, h - 2.4, L - h), 'frame')]
    for z in (z0 + h / 2, z1 - h / 2):
        p += tube('sprocket', (x, h / 2, z), w - .6, h / 2 - 1, 'steel', axis='x', round=True)
    n = int((L - h) / 3.2)
    for i in range(n + 1):
        z = z0 + h / 2 + (L - h) * i / n
        for y in (.7, h - .7):
            p.append(box('link', (x, y, z), (w, 1.4, 2.5), 'black'))
    for z, s in ((z1 - h / 2, 1), (z0 + h / 2, -1)):
        for a in (30, 60, 90, 120, 150):
            c, d = math.cos(math.radians(a)), math.sin(math.radians(a))
            p.append(box('link', (x, h / 2 + (h / 2 - .7) * c, z + s * (h / 2 - .7) * d), (w, 1.4, 2.5), 'black', r=(s * a, 0, 0)))
    k = max(2, int((L - h) / (h * .75)))
    o = 1 if x > 0 else -1
    for i in range(k):
        z = z0 + h * .75 + (L - 1.5 * h) * i / max(1, k - 1)
        p += tube('road', (x + o * .6, h * .42, z), w - .4, h * .27, 'body2', axis='x', round=True)
    return p


def tracks(x, z0, z1, h, w):
    return track(x, z0, z1, h, w) + track(-x, z0, z1, h, w)


def drill(x, y, z, r, L, mat='bright', groove='steel', ring_mat='yellow', steps=7):
    p = tube('collar', (x, y, z + 1.5), 3, r * 1.1, 'frame', axis='z')
    p += tube('ring', (x, y, z + 3.4), 1.2, r * 1.14, ring_mat, axis='z')
    for i in range(steps):
        t = i / steps
        rr = r * (1 - t) ** .85
        p += tube('cone', (x, y, z + 4 + L * (t + .5 / steps)), L / steps + .3, max(.5, rr * .86), groove, axis='z', round=True)
    m = steps * 5
    for i in range(m):
        t = i / m
        rr = r * (1 - t) ** .85
        for q in (0, 180):
            a = t * 900 + q
            ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
            p.append(box('flute', (x + rr * .9 * ca, y + rr * .9 * sa, z + 4 + L * t), (max(.9, rr * .42), max(1, rr * .5), max(1.1, L / m * 1.9)), mat, r=(0, 0, a)))
    p.append(box('tip', (x, y, z + 4 + L), (1, 1, 2.4), mat, r=(0, 0, 45)))
    return p


def hazard(y, z, half, h=1.6):
    n = int(half * 2 / 2)
    return [box('hz', (-half + 1 + 2 * i, y, z), (2, h, .8), 'yellow' if i % 2 else 'black') for i in range(n)]


def cab(z, y, w, h, d, roof='body', lamps=4):
    p = [box('floor', (0, y + 1, z), (w, 2, d), 'frame'),
         box('glass', (0, y + h * .5 + 1, z), (w - 1.6, h - 3, d - 1.6), 'glass'),
         box('sill', (0, y + h * .28, z), (w + .2, h * .3, d + .2), 'body')]
    for sx in (-1, 1):
        for sz in (-1, 1):
            p.append(box('pillar', (sx * (w / 2 - .7), y + h / 2, z + sz * (d / 2 - .7)), (1.5, h, 1.5), 'frame'))
    p += bevel('roof', (0, y + h + .8, z), (w + 2, 2.2, d + 2.4), roof, edge=.6)
    for i in range(lamps):
        x = (i - (lamps - 1) / 2) * (w / lamps)
        p += [box('lh', (x, y + h + 2.8, z + d / 2 - .4), (2.6, 2.4, 1.8), 'black'),
              box('l', (x, y + h + 2.8, z + d / 2 + .7), (1.9, 1.7, .6), 'lamp')]
    return p


def grille(x, y, z, w, h, n=5):
    p = [box('gr', (x, y, z), (w, h, .6), 'black')]
    return p + [box('bar', (x, y - h / 2 + h * (i + .5) / n, z - .4), (w - .8, h / n * .45, .6), 'steel') for i in range(n)]


def exhaust(x, y, z, h):
    return both(tube('ex', (x, y + h / 2, z), h, 1.1, 'steel', axis='y', round=True) + tube('cap', (x, y + h, z), 1.4, 1.5, 'copper', axis='y', round=True))


def crate(z, y, w, h, d, ore=True):
    p = bevel('box', (0, y + h / 2, z), (w, h, d), 'body', edge=.6)
    for sx in (-1, 1):
        p += [box('rib', (sx * w / 2, y + h / 2, z + k * d / 3), (1.2, h + .4, 1.6), 'frame') for k in (-1, 0, 1)]
    p.append(box('rim', (0, y + h, z), (w + 1, 1.2, d + 1), 'frame'))
    if ore:
        rnd = random.Random(4)
        for i in range(16):
            s = rnd.uniform(2.2, 4)
            p.append(box('ore', (rnd.uniform(-w / 2 + 2.5, w / 2 - 2.5), y + h + .8, z + rnd.uniform(-d / 2 + 2.5, d / 2 - 2.5)), (s, s, s),
                         rnd.choice(['steel', 'copper', 'frame', 'cell', 'copper']), r=(rnd.uniform(0, 45), rnd.uniform(0, 45), 0)))
    return p


def nitro(x=8.8):
    """Dos botellas tumbadas a los lados del motor, con la tobera hacia atrás."""
    p = tube('bottle', (x, 0, 0), 10, 1.8, 'cell', axis='z', round=True)
    for z in (-3.6, 3.6):
        p += tube('strap', (x, 0, z), 1.2, 2.1, 'frame', axis='z', round=True)
    p += tube('neck', (x, 0, 5.6), 1.6, 1, 'copper', axis='z', round=True)
    p += tube('nozzle', (x, 0, -5.8), 2, 1.5, 'steel', axis='z', round=True) + tube('fire', (x, 0, -6.6), .8, 1, 'hot', axis='z', round=True)
    p.append(box('arm', (x - 1.8, 0, 0), (2, 1.4, 3), 'frame'))
    return both(p)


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


def whole():
    """El ítem: el vehículo montado."""
    y = CHASSIS
    p = body() + wheels(9.6, (-10, 10), 5.6, 4.6) + drill(0, y + 6.5, 15.5, 5.2, 14)
    return scale_parts(p, .8, (0, 14, 8))  # entera pasa de los tres bloques que admite un modelo


MODELS = [
    piece('light_drill', whole(), (0, 14, 8)),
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
