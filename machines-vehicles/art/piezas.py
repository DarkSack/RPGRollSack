"""Materiales y piezas sueltas con las que se arman los vehículos. Frente = +z, 16 = un bloque."""
import math
import random

from mcmodel import *

YELLOW = ('#5a3a00', '#d8941a', '#ffd873')
PAINTS = {'orange': ('#4a1c00', '#cf5a16', '#ffb077'), 'red': ('#3d0a0a', '#a82a22', '#f08a70'), 'green': ('#12301c', '#3f8a52', '#a8e0ac'),
          'blue': ('#0c2238', '#2f6aa0', '#a8d6f4'), 'white': ('#3a3f4a', '#aab4c2', '#ffffff')}
CHASSIS = 6  # altura del chasis de la ligera


_tube = tube


def tube(name, center, length, radius, mat, axis='x', light=None, round=False):
    """Como el de mcmodel, pero lo redondo y grande es un octógono: con dos cuadrados girados se ve una estrella."""
    if not round or radius < 2:
        return _tube(name, center, length, radius, mat, axis, light, round)
    i = 'xyz'.index(axis)
    out = []
    for n, (angle, tall) in enumerate(((0, 0), (0, 1), (45, 0), (45, 1))):
        size = [2 * radius * (math.cos if (j - i) % 3 == 1 + tall else math.sin)(math.pi / 8) for j in range(3)]
        size[i] = length - n * .02  # las tapas no pueden coincidir: parpadean
        out.append(box(name, center, size, mat, r=tuple(angle if j == i else 0 for j in range(3)), light=light))
    return out


def mats(paint):
    out = {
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
        'clear': material('flat', ramp((120, 190, 215, 60), (160, 215, 235, 70), (225, 245, 255, 90))),
        'leather': material('flat', ramp('#1a1512', '#3b2f28', '#6b574a')),
        'lamp': material('flat', ramp('#fff0b0', '#fffbe0', '#ffffff'), glow=15),
        'cell': material('energy', ramp('#003a4a', '#12c8e8', '#c8fbff'), glow=13),
        'hot': material('energy', ramp('#4a0a00', '#ff6a18', '#ffe6a0'), glow=12),
        'white': material('flat', ramp('#d8ecff', '#ffffff', '#ffffff'), glow=15),
        'dull': material('flat', ramp('#5a5f66', '#8b929b', '#b9c0c8')),
        'red_off': material('flat', ramp('#2a0606', '#5a1210', '#7c201c')),
        'red_dim': material('flat', ramp('#7a0c0a', '#c42018', '#ff5a48'), glow=7),
        'red_on': material('flat', ramp('#ff3020', '#ff5a40', '#ffb0a0'), glow=15),
        'amber_on': material('flat', ramp('#ff9a10', '#ffc040', '#fff0b0'), glow=14),
        'green': material('energy', ramp('#04351a', '#28c860', '#c8ffd8'), glow=11),
        'solar': material('metal', ramp('#081430', '#1c3f8a', '#6aa0f0')),
        'white_paint': material('metal', ramp('#6a727c', '#cdd4dc', '#ffffff')),
        'rock': material('flat', ramp('#2f2a26', '#6b5f54', '#9a8b7a')),
        'rubble': material('flat', ramp('#3a3230', '#857563', '#b8a58c')),
        'wood': material('metal', ramp('#3b2612', '#7a5230', '#b98a55')),
        'woodcut': material('flat', ramp('#8a6a3c', '#caa56a', '#ecd3a0')),
        'violet': material('energy', ramp('#2a0050', '#a040ff', '#f0d0ff'), glow=14),
    }
    out['shell'] = shell('#d4d4d4')
    for name, colors in PAINTS.items():
        out['body_' + name] = material('plate', ramp(*colors), panel=14)
        out['body2_' + name] = material('metal', ramp(*colors))
    return out


def shell(color):
    """La chapa de un coche. En el juego va en gris y la tiñe el servidor (paint, en su YAML); en los iconos ya lleva su color."""
    c = [int(color[i:i + 2], 16) for i in (1, 3, 5)]
    return material('metal', ramp('#8c8c8c', '#d4d4d4', '#ffffff') if color == '#d4d4d4' else ramp(*('#%02x%02x%02x' % tuple(min(255, int(v * k)) for v in c) for k in (.55, .83, 1))))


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


def cab(z, y, w, h, d, roof='body', lamps=4, crane=0):
    """crane: 1 o -1, hacia donde trabaja; por ahí va sin faldón y con el suelo de cristal, que desde ahí se trabaja mirando abajo."""
    p = [box('floor', (0, y + 1, z - crane * d / 4), (w, 2, d / 2 if crane else d), 'frame'),
         box('glass', (0, y + h * .5 + 1, z), (w - 1.6, h - 3, d - 1.6), 'glass'),
         box('sill', (0, y + h * .28, z - crane * (d / 4 + .1)), (w + .2, h * .3, d / 2 if crane else d + .2), 'body')]
    if crane: p.append(box('bar', (0, y + 1, z + crane * (d / 2 - .7)), (w, 1.6, 1.5), 'body'))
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
