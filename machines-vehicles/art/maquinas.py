"""Carrocerías, herramientas y módulos de las máquinas. Medidas a tamaño real (16 = un bloque), frente = +z.

Cada pieza se dibuja alrededor de su punto de montaje (0, 0, 0); las carrocerías, desde el suelo. Lo que no cabe en los tres bloques de un
modelo se exporta a la mitad (k = 2) y su YAML lo enseña con scale: 2.
"""
import copy
import math
import random

from mcmodel import *
from mcmodel.geom import rot
from piezas import *

RAW = {}


def raw(ident, parts, pivot=(0, 0, 0), k=1, density=2):
    move_parts(parts, [-v for v in pivot])
    RAW[ident] = (parts, k, density)


def paint(parts, color):
    """Cambia la pintura amarilla por otra."""
    for p in parts:
        if p.mat in ('body', 'body2'):
            p.mat += '_' + color
    return parts


def ram(p0, p1, r=1.1):
    """Un cilindro hidráulico entre dos puntos del plano yz (x igual)."""
    (x, y0, z0), (_, y1, z1) = p0, p1
    L, a = math.hypot(y1 - y0, z1 - z0), -math.degrees(math.atan2(y1 - y0, z1 - z0))
    at = lambda t: (x, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t)
    return [box('cyl', at(.32), (r * 2, r * 2, L * .62), 'frame', r=(a, 0, 0)), box('rod', at(.72), (r * 1.1, r * 1.1, L * .56), 'bright', r=(a, 0, 0))]


def beam(x, y0, z0, y1, z1, w, h, mat='body'):
    L, a = math.hypot(y1 - y0, z1 - z0), -math.degrees(math.atan2(y1 - y0, z1 - z0))
    return box('beam', (x, (y0 + y1) / 2, (z0 + z1) / 2), (w, h, L), mat, r=(a, 0, 0))


def grill_side(x, y, z, h, d, n=4):
    return both([box('vent', (x, y, z), (.8, h, d), 'black')] + [box('slat', (x + .3, y - h / 2 + h * (i + .5) / n, z), (.8, h / n * .4, d - 1), 'steel') for i in range(n)])


def handrail(x, y, z0, z1):
    return both([box('rail', (x, y + 5, (z0 + z1) / 2), (.8, .8, abs(z1 - z0)), 'yellow')] + [box('post', (x, y + 2.5, z), (.8, 5, .8), 'yellow') for z in (z0, z1)])


# ------------------------------------------------------------------ carrocerías

def bulldozer():
    p = bevel('chassis', (0, 13, 0), (22, 9, 50), 'frame', edge=.8) + bevel('hood', (0, 24, 13), (20, 14, 26), 'body', edge=1.2)
    p += grille(0, 23, 26.3, 15, 10, 6) + grill_side(10.1, 24, 14, 8, 14) + cab(-2, 17, 23, 25, 20, lamps=0)
    p += bevel('tank', (0, 24, -20), (24, 13, 15), 'body', edge=1) + hazard(18.5, -27.8, 11, 2)
    p += both([box('fender', (14, 18.3, -2), (9, 1.6, 40), 'body'), beam(20.8, 8, -8, 6, 32, 3, 5, 'body2')]) + both(ram((7, 24, 24), (7, 10, 32)))
    p += [box('ripper', (0, 12, -29), (16, 5, 5), 'frame')] + both([box('tooth', (5, 5, -31), (2, 12, 2.6), 'steel', r=(-12, 0, 0))])
    return p + handrail(11, 30.5, -13, -26)


def house(color, w=36, y=19, cabw=17, cabh=26, back=-28, front=14, cabz=2, tall=16):
    """La casa giratoria de una excavadora: el motor detrás, la cabina en el centro y la pluma a un lado."""
    p = bevel('deck', (0, y + 2, (front + back) / 2), (w, 5, front - back), 'frame', edge=.7)
    p += bevel('counter', (0, y + 4 + tall * .45, back + 5), (w + 1, tall, 11), 'body', edge=1.6) + hazard(y + 7, back - .7, w / 2 - 3, 2.4)
    p += bevel('engine', (0, y + 4 + tall * .42, back + 17), (w - 2, tall - 2, 16), 'body', edge=1) + grill_side(w / 2 - .8, y + 5 + tall * .42, back + 17, tall - 8, 11)
    p += cab(cabz, y + 3, cabw, cabh, 18, lamps=0)
    p += [box('tool', (-w / 2 + 4.5, y + 8, 4), (8, 8, 16), 'body')] + [box('mount', (w / 2 - 6.5 + s * 3.4, y + 7, 11), (1.6, 9, 8), 'frame') for s in (-1, 1)]
    return paint(p, color) if color else p


def carriage(L=30):
    p = bevel('frame', (0, 0, 0), (22, 7, L), 'frame', edge=.8) + tube('ring', (0, 4.6, 0), 3, 12, 'steel', axis='y', round=True)
    return p + both([box('arm', (8, -1, z), (12, 5, 6), 'frame') for z in (-L * .34, L * .34)])


def mini():
    p = bevel('deck', (0, 12.5, -2), (21, 4, 25), 'frame', edge=.6) + bevel('counter', (0, 19, -11), (21, 10, 7), 'body', edge=1.6)
    p += [box('seat', (0, 16, -4), (9, 3, 8), 'black'), box('backrest', (0, 21, -7.6), (9, 9, 1.6), 'black')] + hazard(16.2, -14.8, 9, 1.6)
    for sx in (-1, 1):
        p += [box('pillar', (sx * 9, 25.5, z), (1.4, 23, 1.4), 'frame') for z in (-8, 7.5)] + [box('lever', (sx * 5, 19, 5), (.8, 6, .8), 'steel'), box('knob', (sx * 5, 22.3, 5), (1.6, 1.4, 1.6), 'black')]
        p.append(box('mount', (6.7 + sx * 2.2, 14.5, 8.5), (1.2, 6, 6), 'frame'))
    return paint(p + bevel('roof', (0, 38, -.3), (21, 2, 19), 'body', edge=.6), 'blue')


def loader():
    p = bevel('rear', (0, 15, -14), (18, 8, 34), 'frame', edge=.8) + bevel('engine', (0, 25, -19), (20, 14, 22), 'body', edge=1.4)
    p += grille(0, 25, -30.4, 14, 9, 6) + grill_side(10.1, 25, -19, 8, 14) + cab(-1, 18, 20, 25, 19, lamps=0)
    p += bevel('nose', (0, 16, 15), (15, 10, 20), 'frame', edge=.8) + tube('pivot', (0, 14, 4), 12, 3, 'steel', axis='y', round=True)
    p += both([beam(9.6, 26, 9, 9, 33, 2.6, 5), box('link', (9.6, 24, 12), (2, 8, 3), 'body2')] + ram((6, 20, 10), (6, 12, 32)))
    p += both([box('fender', (14, 23.5, z), (9, 1.4, 17), 'body') for z in (18.4, -18.4)])
    return p + hazard(12, -31.2, 8, 2)


def backhoe():
    p = bevel('chassis', (0, 13, 0), (15, 7, 50), 'frame', edge=.8) + bevel('hood', (0, 22, 15), (15, 12, 22), 'body', edge=1.2)
    p += grille(0, 21, 26.3, 11, 8, 5) + cab(-4, 17, 21, 26, 21, lamps=0) + both([beam(9.4, 24, 6, 9, 32, 2.4, 4.6)] + ram((9.4, 17, 4), (9.4, 13, 26), 1))
    p += bevel('back', (0, 15, -21), (22, 14, 7), 'body', edge=.8) + both([box('leg', (13, 11, -21), (3, 14, 3), 'frame', r=(0, 0, 14)), box('pad', (15, 3, -21), (7, 1.6, 6), 'steel')])
    p += both([box('fender', (13.5, 23, -15.5), (8, 1.4, 17), 'body')])
    return paint(p, 'white')


def grader():
    p = bevel('rear', (0, 14, -20), (17, 7, 34), 'frame', edge=.8) + bevel('engine', (0, 24, -24), (18, 13, 25), 'body', edge=1.3) + grille(0, 24, -37.2, 12, 8, 5)
    p += grill_side(9.1, 24, -25, 7, 15) + cab(-1, 18, 19, 25, 18, lamps=0)
    p += [beam(0, 27, 6, 24, 34, 8, 7), box('head', (0, 18, 33), (12, 15, 7), 'body2'), box('axle', (0, 7.5, 27), (22, 3, 4), 'frame'), box('kingpin', (0, 11, 27), (4, 8, 4), 'frame')]
    p += tube('circle', (0, 11, 11), 2, 9, 'steel', axis='y', round=True) + both(ram((5, 24, 14), (7, 11, 12), .9) + [beam(4, 11, 14, 17, 31, 2, 2.4, 'body2')])
    return p + hazard(12, -37.6, 8, 2)


def yoked(color, y, wide):
    """Un rodillo: motor detrás, puesto en el centro y el bastidor del tambor delante."""
    p = bevel('rear', (0, y - 2, -14), (20, 7, 26), 'frame', edge=.8) + bevel('engine', (0, y + 7, -18), (wide, 13, 18), 'body', edge=1.4)
    p += grille(0, y + 7, -27.4, 13, 8, 5) + [box('deck', (0, y + 2.4, 0), (20, 2, 20), 'frame')]
    p += [box('seat', (0, y + 7, -3), (9, 3, 8), 'black'), box('backrest', (0, y + 12, -6.6), (9, 9, 1.6), 'black'), box('dash', (0, y + 8, 7.5), (12, 9, 2.6), 'body')]
    for sx in (-1, 1):
        p += [box('pillar', (sx * 9, y + 14, z), (1.4, 24, 1.4), 'frame') for z in (-7.5, 7.5)]
    p += bevel('roof', (0, y + 27, 0), (22, 2.4, 20), 'body', edge=.7)
    return paint(p + bevel('neck', (0, y, 11), (10, 6, 9), 'frame', edge=.6), color)


def trencher_body():
    p = bevel('chassis', (0, 13, 0), (17, 7, 42), 'frame', edge=.8) + bevel('hood', (0, 20, 14), (17, 10, 17), 'body', edge=1.2) + grille(0, 19, 23, 12, 6, 4)
    p += [box('seat', (0, 17.5, -4), (9, 3, 8), 'black'), box('backrest', (0, 23, -7.6), (9, 9, 1.6), 'black'), box('dash', (0, 22, 4.6), (11, 6, 2), 'body')]
    for sx in (-1, 1):
        p += [box('pillar', (sx * 8.4, 27, z), (1.4, 24, 1.4), 'frame') for z in (-9, 5)]
    p += bevel('roof', (0, 39.4, -2), (20, 2.2, 18), 'body', edge=.6) + bevel('drive', (0, 14, -20), (14, 10, 6), 'body2', edge=.8)
    return paint(p, 'orange')


def dragline():
    y = 27
    p = bevel('deck', (0, y, -9), (46, 5, 62), 'frame', edge=1) + bevel('hall', (0, y + 16, -17), (44, 28, 44), 'body', edge=1.4)
    p += grill_side(22.1, y + 16, -22, 16, 22, 6) + hazard(y + 4.5, -39.6, 20, 3) + bevel('hatch', (0, y + 31, -20), (26, 3, 24), 'frame', edge=.6)
    p += cab(6, y + 9, 19, 26, 18, lamps=0) + [box('stand', (0, y + 6, 6), (19, 8, 18), 'body')]
    p += both([beam(14, y + 30, -4, y + 40, 12, 2.4, 2.4, 'frame'), beam(14, y + 40, 12, y + 4, 21, 2.4, 2.4, 'frame')]) + [box('gantry', (0, y + 40, 12), (30, 2, 2), 'frame')]
    p += [box('foot', (14.4 + s * 4, y + 4, 22), (2, 9, 9), 'frame') for s in (-1, 1)]
    return paint(p, 'blue')


def side_cab(x, z, y, w, h, d):
    """Una cabina que no va en el centro."""
    return move_parts(cab(z, y, w, h, d, lamps=0), (x, 0, 0))


def mining_truck():
    p = bevel('chassis', (0, 27, 0), (28, 9, 82), 'frame', edge=.8) + bevel('hood', (0, 33, 34), (34, 17, 17), 'body', edge=1.2) + grille(0, 33, 42.8, 26, 13, 7)
    p += [box('deck', (0, 42.6, 28), (57, 2, 31), 'body')] + cab(24, 43, 24, 20, 19, lamps=0) + handrail(27.4, 43.6, 42, 14) + hazard(24, 43.4, 14, 2.4)
    p += both([box('fender', (22, 38, 26), (13, 8, 26), 'body2'), box('ladder', (20, 20, 43), (6, 1.2, 1.4), 'yellow'), box('ladder', (20, 26, 43), (6, 1.2, 1.4), 'yellow'), box('ladder', (20, 32, 43), (6, 1.2, 1.4), 'yellow')])
    return p + both([box('hoist', (9, 33, -4), (3.4, 7, 14), 'steel')] + tube('axle', (12, 16, -24), 9, 5, 'frame', axis='x', round=True)) + hazard(27, -41.4, 13, 2.4)


def dumper():
    """Articulado: el tractor delante, la junta y el bastidor de la caja."""
    p = bevel('front', (0, 18, 30), (22, 9, 34), 'frame', edge=.8) + bevel('hood', (0, 28, 37), (22, 13, 17), 'body', edge=1.4) + grille(0, 27, 45.8, 15, 9, 6) + grill_side(11.1, 28, 37, 7, 11)
    p += cab(19, 23, 24, 26, 18, lamps=0) + tube('joint', (0, 18, 9), 10, 6, 'steel', axis='y', round=True) + [box('frame', (0, 18, -20), (17, 7, 54), 'frame')]
    p += both([box('fender', (18, 27, 30), (9, 1.8, 20), 'body'), box('beam', (10, 15, -18), (3, 5, 34), 'body2')] + ram((6, 20, 14), (6, 20, 2)))
    return paint(p + hazard(17, -47.4, 8, 2), 'orange')


def loader_low():
    """Bajo, para galerías: la cabina casi no sobresale."""
    p = bevel('chassis', (0, 13, 0), (24, 9, 64), 'frame', edge=.8) + bevel('nose', (0, 21, 24), (26, 11, 16), 'body', edge=1.2) + side_cab(0, 8, 16, 25, 19, 17)
    p += bevel('motor', (0, 20, -22), (27, 10, 24), 'body', edge=1.2) + grille(0, 20, -34.4, 18, 7, 4) + grill_side(13.6, 20, -22, 6, 15)
    p += both([box('fender', (15.4, 19, z), (8, 1.6, 17), 'body') for z in (19, -19)] + ram((7, 22, 26), (7, 12, 36)))
    return paint(p + hazard(26, 32.2, 11, 2) + hazard(13, -32.4, 11, 2), 'red')


def hauler_low():
    p = bevel('chassis', (0, 12, 0), (22, 8, 74), 'frame', edge=.8) + bevel('nose', (0, 18, 34), (32, 13, 9), 'body', edge=1.4) + grille(0, 17, 38.8, 20, 7, 4) + side_cab(0, 24, 15, 30, 20, 16)
    p += both([box('fender', (15.6, 19.6, z), (8, 1.6, 17), 'body') for z in (25, )] + [box('rail', (11.6, 16, -14), (2, 4, 44), 'body2')])
    return paint(p + hazard(12, -37.4, 10, 2) + hazard(25.6, 34, 13, 2), 'orange')


def tank_truck():
    p = bevel('chassis', (0, 14, 0), (18, 6, 76), 'frame', edge=.8) + cab(25, 16, 30, 28, 19, lamps=0) + bevel('nose', (0, 21, 36), (28, 10, 5), 'body', edge=1) + grille(0, 21, 38.7, 18, 7, 5)
    p += both([box('saddle', (9, 18.4, z), (6, 5, 4), 'body2') for z in (8, -10, -28)] + [box('step', (14, 13, 6), (6, 2, 12), 'steel'), box('fender', (13.6, 20, -20), (7, 1.4, 34), 'body')])
    return paint(p + exhaust(16, 30, 12.6, 16) + hazard(14, -38.4, 9, 2), 'blue')


def tractor():
    p = bevel('chassis', (0, 15, 0), (14, 8, 48), 'frame', edge=.8) + bevel('hood', (0, 25, 14), (15, 15, 25), 'body', edge=1.6) + grille(0, 24, 26.9, 11, 10, 6) + grill_side(7.6, 25, 14, 8, 15)
    p += cab(-9, 18, 21, 28, 19, lamps=0) + both([box('fender', (13.4, 27, -14), (9, 1.8, 22), 'body'), box('fender', (13.4, 24, 16), (8, 1.4, 14), 'body')]) + exhaust(5, 32, 16, 11)
    return paint(p + [box('weight', (0, 13, 26), (18, 7, 4), 'frame')], 'green')


def cargo_truck():
    p = bevel('chassis', (0, 14, -2), (18, 6, 98), 'frame', edge=.8) + cab(38, 16, 34, 30, 19, lamps=0) + bevel('nose', (0, 21, 48.4), (32, 10, 4), 'body', edge=1) + grille(0, 21, 50.7, 20, 7, 5)
    p += [box('bed', (0, 18.4, -13), (38, 2.8, 74), 'frame'), box('wall', (0, 28, 25), (38, 18, 1.6), 'body')] + both([box('edge', (19, 18.6, -13), (1.6, 3.6, 75), 'body')] + [box('stake', (19, 24, z), (1.4, 10, 2), 'steel') for z in (18, 0, -18, -36, -49)])
    return paint(p + exhaust(15, 32, 26.4, 14) + hazard(18.4, -51, 18, 2.6), 'white')


def forklift():
    p = bevel('chassis', (0, 9, 0), (18, 9, 33), 'body', edge=1.2) + bevel('weight', (0, 16, -12.4), (19, 14, 11), 'body', edge=2) + grille(0, 15, -18, 12, 6, 4)
    p += [box('seat', (0, 16, -3.4), (9, 4, 8), 'black'), box('backrest', (0, 22, -7), (9, 9, 1.6), 'black'), box('dash', (0, 20, 8.6), (13, 7, 2), 'frame')]
    p += both([box('post', (8, 27, 9.4), (1.4, 22, 1.4), 'frame', r=(-6, 0, 0)), box('post', (8, 27, -10), (1.4, 22, 1.4), 'frame')]) + bevel('roof', (0, 38.4, -.4), (19, 1.8, 23), 'frame', edge=.5)
    return p + [box('slat', (x, 39.6, -.4), (1.2, .8, 21), 'steel') for x in (-6, -2, 2, 6)] + hazard(10, -18.2, 8, 2)


def telehandler():
    """La cabina a un lado y el brazo largo al otro."""
    p = bevel('chassis', (0, 14, 0), (22, 8, 60), 'frame', edge=.8) + side_cab(-7, 2, 16, 17, 25, 20) + bevel('motor', (-6, 21, -20), (18, 10, 19), 'body', edge=1.2) + grille(-6, 21, -29.8, 12, 6, 4)
    p += bevel('nose', (-6, 20, 20), (18, 8, 14), 'body', edge=1.2) + [box('pivot', (9.6, 24, -24), (10, 18, 9), 'body2'), box('cradle', (9.6, 18, 22), (9, 2, 8), 'frame')]
    return paint(p + both([box('fender', (14.6, 21, z), (8, 1.4, 16), 'body') for z in (19, -19)]) + hazard(14, -30.4, 11, 2), 'orange')


def locomotive():
    p = bevel('chassis', (0, 7, 0), (20, 7, 42), 'frame', edge=.8) + bevel('hood', (0, 16, 7), (17, 12, 25), 'body', edge=1.4) + grille(0, 15, 19.9, 11, 7, 5) + grill_side(8.6, 16, 7, 6, 16)
    p += [box('seat', (0, 12, -13), (9, 3, 7), 'black'), box('backrest', (0, 17, -17), (9, 8, 1.6), 'black'), box('wall', (0, 14, -19.4), (20, 11, 1.6), 'body'), box('window', (0, 26, -4.6), (17, 8, .8), 'glass')]
    p += both([box('post', (8.6, 22, -4.6), (1.4, 18, 1.4), 'frame'), box('post', (8.6, 22, -19), (1.4, 18, 1.4), 'frame'), box('side', (9.4, 13, -12), (1.4, 8, 15), 'body')]) + bevel('roof', (0, 31.6, -12), (21, 2, 18), 'body', edge=.6)
    return p + tube('buffer', (0, 7, 21.6), 3, 4, 'steel', axis='z', round=True) + hazard(6, -21.4, 10, 2)


def wagon():
    p = bevel('chassis', (0, 6, 0), (18, 5, 38), 'frame', edge=.8) + [box('floor', (0, 9.4, 0), (17, 2, 33), 'body2')]
    p += both([box('side', (10, 17, 0), (1.8, 15, 35), 'body', r=(0, 0, -9)), box('rib', (11.4, 17, -10), (1.4, 14, 2), 'frame', r=(0, 0, -9)), box('rib', (11.4, 17, 10), (1.4, 14, 2), 'frame', r=(0, 0, -9)), box('lip', (11.4, 24.6, 0), (2.4, 1.6, 37), 'body2')])
    return p + [box('end', (0, 17, s * 17.4), (21, 15, 1.8), 'body') for s in (-1, 1)] + [q for s in (-1, 1) for q in tube('buffer', (0, 7, s * 20), 3, 3, 'steel', axis='z', round=True)]


def bed(w, L, h, canopy=0):
    """La caja, desde su bisagra: se extiende hacia -z y al volcar se levanta por delante."""
    p = [box('floor', (0, 1.4, -L / 2 + 1), (w, 2.8, L + 2), 'body'), box('head', (0, h / 2 + 1, -L), (w, h + 2, 2), 'body')]
    p += both([box('side', (w / 2 - 1, h / 2 + 1, -L / 2 + 1), (2, h + 2, L + 2), 'body'), box('lip', (w / 2 - .6, h + 1.6, -L / 2 + 1), (3.4, 1.8, L + 3), 'body2')] + [box('rib', (w / 2 + .5, h / 2 + .6, -L * (i + .5) / 5), (1.6, h, 2.4), 'frame') for i in range(5)])
    p += both([box('beam', (w * .26, -1.4, -L / 2), (3.4, 2.6, L), 'frame')])
    if canopy:
        p += [box('board', (0, h + (canopy - h) / 2, -L), (w, canopy - h + 2, 2), 'body'), box('canopy', (0, canopy + 1, -L - 11), (w, 2, 24), 'body')] + both([box('canopy_rib', (w * .3, canopy + 2.4, -L - 11), (2, 1.2, 23), 'frame')])
    return p


def heap(w, L, h):
    """Lo que lleva la caja: escombro con algo de mineral. Llena, asoma un poco."""
    p = [box('low', (0, h * .2, 0), (w, h * .4, L), 'rock'), box('mid', (0, h * .52, 0), (w * .86, h * .34, L * .84), 'rubble'), box('top', (0, h * .82, 0), (w * .52, h * .32, L * .54), 'rock')]
    for i in range(14):
        x, z = ((i * 37) % 17 / 16 - .5) * w * .8, ((i * 23) % 19 / 18 - .5) * L * .8
        y = h * (.72 if abs(x) < w * .28 and abs(z) < L * .28 else .5) + h * .16
        p.append(box('stone', (x, y, z), (w * .12, h * .16, w * .12), ('rubble', 'rock', 'copper', 'steel')[i % 4], r=(i * 31 % 50 - 25, i * 47 % 90, 0)))
    return p


def tank_drum(L, r):
    p = tube('tank', (0, 0, 0), L, r, 'white_paint', axis='z', round=True) + [q for z in (-L * .36, 0, L * .36) for q in tube('band', (0, 0, z), 2, r + .5, 'frame', axis='z', round=True)]
    p += [q for s in (-1, 1) for q in tube('cap', (0, 0, s * L / 2), 1.6, r * .8, 'steel', axis='z', round=True)] + tube('hatch', (0, r + .4, 0), 2, 3.4, 'steel', axis='y', round=True)
    return p + [box('walk', (0, r + .2, z), (6, .8, L * .26), 'yellow') for z in (-L * .24, L * .24)] + both([box('gauge', (r - .1, 0, L * .2), (.9, r, 2), 'cell')])


def pump_set():
    p = bevel('case', (0, 3, 2), (15, 11, 7), 'body2', edge=.8) + tube('wheel', (0, 3, 6.4), 2, 4, 'copper', axis='z', round=True) + tube('port', (0, 3, 8), 3, 2, 'steel', axis='z', round=True)
    p += both(tube('reel', (9.6, 2, 2), 3, 5, 'black', axis='x', round=True) + tube('core', (9.6, 2, 2), 3.4, 2, 'yellow', axis='x', round=True))
    return p + [box('hose', (0, -2, 8.6), (2.4, 9, 2.4), 'black'), box('nozzle', (0, -7.4, 8.6), (3.2, 2.4, 3.2), 'copper'), box('dial', (-4.4, 7.4, 5.7), (2.6, 2.6, .6), 'cell'), box('dial', (4.4, 7.4, 5.7), (2.6, 2.6, .6), 'green')]


def tow_hook(heavy):
    w = 12 if heavy else 7
    p = [box('plate', (0, 0, .8), (w, 6, 1.6), 'frame'), box('bar', (0, -.4, 4), (3 if heavy else 2, 2.4, 6), 'steel')] + tube('ring', (0, -.4, 8), 2.6, 2.6, 'steel', axis='y', round=True) + tube('pin', (0, .6, 8), 5, 1.1, 'yellow', axis='y', round=True)
    return p + (both([beam(4.4, -2, 1, -.6, 7, 1.6, 1.6, 'body2'), box('bolt', (4.6, 1.8, 1.8), (1.4, 1.4, 1), 'bright')]) if heavy else [])


def mast_frame(H):
    p = both([box('rail', (6.4, H / 2, 0), (2.2, H, 3.2), 'frame'), box('chain', (3.6, H / 2, .6), (.8, H - 2, .8), 'steel')])
    return p + [box('cross', (0, y, -.6), (13, 2, 1.6), 'body2') for y in (2, H - 1.4)] + both(tube('cylinder', (8.6, H * .4, -.4), H * .8, .9, 'bright', axis='y', round=True))  # a los lados: en medio tapaba lo que se mira


def mast_inner(H):
    return both([box('rail', (4.8, H / 2, .4), (1.4, H, 2.2), 'steel')]) + [box('cross', (0, H - 1, .4), (11, 1.6, 1.6), 'steel')]


def forks():
    """Planas: la carga se apoya en y = 0."""
    p = [box('back', (0, 4, .2), (15, 1.8, 1.6), 'frame'), box('back', (0, 9, .2), (15, 1.8, 1.6), 'frame')] + both([box('rest', (6.6, 8, .2), (1.4, 13, 1.4), 'body2'), box('heel', (4, 3, 1.2), (2.6, 8, 1.4), 'steel'), box('tine', (4, -.6, 9.4), (2.6, 1.2, 17), 'steel'), box('tip', (4, -.7, 18.4), (2, .8, 1.8), 'bright')])
    return p + [box('rest', (x, 9, .2), (1, 9, 1), 'body2') for x in (-2.4, 2.4)]


def telescope_boom(L):
    p = [box('outer', (0, 0, 0), (8.4, 10, L), 'body'), box('mouth', (0, 0, L / 2 - 1), (9.6, 11.2, 3), 'frame'), box('foot', (0, 0, -L / 2 + 1.6), (10, 9, 4), 'frame')]
    return p + both([box('hose', (4.6, 2, 0), (1, 1.4, L * .9), 'black')]) + ram((0, -7, -L * .26), (0, -5, L * .2), 1.6) + hazard(3.4, L / 2 + .6, 4, 2)


def telescope_stick(L):
    return [box('inner', (0, 0, 0), (6.2, 7.4, L), 'steel'), box('head', (0, -1.4, L / 2 - 1.4), (7.4, 8.6, 3.4), 'body2')]


def container():
    p = bevel('box', (0, 11, 0), (34, 22, 60), 'body_blue', edge=.8) + [box('door', (0, 11, -30.4), (30, 19, .8), 'body2_blue'), box('bar', (-3, 11, -31), (1, 18, .8), 'steel'), box('bar', (3, 11, -31), (1, 18, .8), 'steel')]
    return p + both([box('groove', (17.2, 11, -25 + 5.6 * i), (.8, 18, 2.4), 'body2_blue') for i in range(10)]) + both([box('corner', (16.6, y, s * 29.4), (2.4, 2.4, 2.4), 'frame') for y in (1, 21) for s in (-1, 1)])


def rail_wheels():
    p = [q for x in (6.6, -6.6) for q in tube('rim', (x, 3.6, 0), 2.2, 3.6, 'steel', axis='x', round=True) + tube('hub', (x * 1.18, 3.6, 0), 1, 1.6, 'body2', axis='x', round=True) + tube('flange', (x * .84, 3.6, 0), .8, 4.3, 'frame', axis='x', round=True)]
    return p + tube('axle', (0, 3.6, 0), 12, 1, 'frame', axis='x', round=True) + [box('mark', (sx * 7.8, 5.6, 0), (.6, 1.6, .9), 'yellow') for sx in (-1, 1)]


def crane_house(color, y, w, back, cabw):
    """La casa giratoria de una grúa: contrapeso por losas, el tambor del cable y la cabina en el centro. La pluma va a un lado."""
    p = bevel('deck', (0, y + 2, (back + 20) / 2), (w, 5, 20 - back), 'frame', edge=.8) + bevel('hall', (0, y + 12, back + 24), (w - 4, 16, 22), 'body', edge=1.2) + grill_side(w / 2 - 1.8, y + 12, back + 24, 9, 14)
    p += [box('slab', (0, y + 5.4 + 6 * i, back + 5), (w + 2 - i, 5.4, 12), 'body2' if i % 2 else 'body') for i in range(4)] + hazard(y + 5.4, back - 1.4, w / 2 - 3, 3)
    p += cab(4, y + 9, cabw, 26, 18, lamps=0, crane=1) + [box('stand', (0, y + 6, 4), (cabw, 8, 18), 'body')]
    p += tube('drum', (0, y + 24, back + 26), w * .5, 5, 'steel', axis='x', round=True) + both([box('cheek', (w * .27, y + 23, back + 26), (1.6, 13, 13), 'frame')])
    p += both([beam(w / 2 - 5, y + 20, back + 18, y + 40, back + 30, 2.2, 2.2, 'frame'), beam(w / 2 - 5, y + 40, back + 30, y + 4, 18, 2, 2, 'frame')]) + [box('bar', (0, y + 40, back + 30), (w - 8, 2.2, 2.2), 'frame')]
    p += [box('foot', (14.4 + s * 4, y + 6, 15), (2, 9, 9), 'frame') for s in (-1, 1)]
    return paint(p, color) if color else p


def crane_carrier():
    """El camión de una grúa móvil, con las patas recogidas."""
    p = bevel('chassis', (0, 15, 0), (22, 8, 100), 'frame', edge=.8) + bevel('nose', (0, 18, 45), (40, 12, 9), 'body', edge=1.2) + grille(0, 18, 49.8, 24, 7, 6) + tube('ring', (0, 20, 0), 4, 13, 'steel', axis='y', round=True)
    p += both([box('deck', (16, 20, z), (12, 2, 24), 'body') for z in (34, -30)] + [box('outrigger', (18, 13, z), (8, 5, 5), 'body2') for z in (18, -46)] + [box('leg', (21, 9, z), (3, 9, 3), 'steel') for z in (18, -46)] + [box('foot', (21, 4.4, z), (6, 1.4, 6), 'yellow') for z in (18, -46)])
    return p + hazard(15, -50.4, 16, 3) + hazard(12.6, 49.8, 16, 2.4)


def upright(L, w):
    """Un tramo de torre, de pie, con su escalera."""
    p = rotate_parts(lattice(L, w)[:-len(tube('sheave', (0, 1, L / 2), 3, 4, 'steel', axis='x', round=True))], rot(x=90), (0, 0, 0))
    return p + [box('rung', (0, -L / 2 + 4 + 6 * i, -w / 2 + 2), (7, 1, 1), 'steel') for i in range(int(L // 6))] + both([box('stile', (3.4, 0, -w / 2 + 2), (.9, L, .9), 'steel')])


def tower_top():
    """Lo que gira en lo alto: la corona, la cabina, la contrapluma con su lastre y el tirante."""
    p = tube('ring', (0, 1, 0), 5, 15, 'steel', axis='y', round=True) + cab(0, 4, 26, 30, 24, lamps=0, crane=1) + bevel('head', (0, 40, 0), (24, 7, 24), 'body', edge=1)
    p += move_parts(lattice(84, 16)[:-2], (0, 42, -52)) + [box('floor', (0, 51, -52), (15, 1.2, 84), 'frame')] + [box('slab', (0, 36, -86 + 7 * i), (26, 26, 6.4), 'frame' if i % 2 else 'body2') for i in range(3)] + hazard(27, -89.6, 12, 3)
    p += bevel('winch', (0, 55, -58), (14, 8, 16), 'body', edge=1) + tube('drum', (0, 57, -42), 13, 4.6, 'steel', axis='x', round=True)
    p += both([beam(7, 44, -9, 86, 0, 2, 2), beam(7, 44, 9, 86, 0, 2, 2)]) + [box('peak', (0, 86, 0), (17, 3, 4), 'body2'), beam(0, 86, 0, 50, -88, 1, 1, 'black'), box('light', (0, 89, 0), (3, 3, 3), 'red_on')]
    return p


def anchor():
    p = bevel('slab', (0, 3, 0), (46, 6, 46), 'dull', edge=.8) + bevel('plate', (0, 7, 0), (36, 2.4, 36), 'steel', edge=.5)
    return p + both([box('bolt', (15, 9, z), (3, 2.4, 3), 'bright') for z in (15, -15)] + [box('mark', (19.6, 6.2, 0), (3, .5, 40), 'yellow')])


def gantry_side():
    """Un costado del pórtico: dos patas, el carril de arriba y el pie."""
    p = bevel('rail', (0, 134, 0), (14, 13, 144), 'body', edge=1) + [box('track', (0, 141.4, 0), (5, 2, 144), 'steel'), box('sill', (0, 6, 0), (14, 9, 144), 'frame')]
    for z in (-64, 64):
        p += bevel('leg', (0, 70, z), (13, 118, 13), 'body', edge=1) + [box('shoe', (0, 2, z), (16, 4, 18), 'steel'), box('collar', (0, 24, z), (14.4, 3, 14.4), 'body2'), box('mark', (0, 14, z), (13.8, 4, 13.8), 'yellow')]
        p += [beam(0, 124, z * .92, 100, z * .92, 4, 4), beam(0, 128, z * .55, 98, z * .9, 5, 5, 'body2')]
    return p


def gantry_front():
    """Las dos traviesas y, por fuera, la cabina con su escalera hasta el suelo."""
    p = [box('beam', (0, 134, z), (150, 11, 9), 'body') for z in (-66, 66)] + cab(86, 88, 28, 32, 26, lamps=0, crane=-1) + [box('hanger', (x, 128, 78), (4, 16, 20), 'frame') for x in (-10, 10)] + [box('floor', (0, 87, 93), (30, 3, 16), 'frame')]
    return p + both([box('stile', (5, 43, 101), (1.4, 86, 1.4), 'yellow')]) + [box('rung', (0, 5 + 8 * i, 101), (10, 1.2, 1.2), 'yellow') for i in range(11)]


def bridge():
    """El puente, de lado a lado, con hueco para el cable."""
    p = [box('girder', (0, 0, s * 9), (158, 13, 4), 'body_orange') for s in (-1, 1)] + [box('rail', (0, 7, s * 9), (158, 1.4, 2), 'steel') for s in (-1, 1)]
    return p + both([box('truck', (76, 0, 0), (9, 10, 26), 'frame')] + [q for z in (-9, 9) for q in tube('wheel', (76, -5, z), 5, 3, 'steel', axis='x', round=True)]) + [box('mark', (x, 0, 11.4), (8, 6, .6), 'yellow') for x in (-48, -16, 16, 48)]


def trolley(w):
    p = bevel('case', (0, 1, 0), (w, 5, 14), 'frame', edge=.8) + tube('drum', (0, 4, 0), w * .6, 4, 'steel', axis='x', round=True) + [box('motor', (w * .3, 6, 5), (6, 5, 6), 'body2')]
    return p + both(tube('wheel', (w / 2, 0, 4.6), 2, 2.4, 'steel', axis='x', round=True) + tube('wheel', (w / 2, 0, -4.6), 2, 2.4, 'steel', axis='x', round=True))


def ropes(L, gap):
    return both([box('cable', (gap, 0, 0), (.9, .9, L), 'black')])


def hook(heavy):
    """La punta, abajo del todo, toca lo que coge."""
    w = 11 if heavy else 7
    p = bevel('block', (0, 15, 0), (w, 9, 6), 'yellow' if not heavy else 'body2', edge=.8) + both(tube('sheave', (w / 2 - .4, 15.6, 0), 1.6, 3.4, 'steel', axis='x', round=True)) + [box('band', (0, 12, 0), (w + .6, 1.6, 6.6), 'black'), box('shank', (0, 9, 0), (2.4, 4, 2.4), 'steel')]
    p += [box('hook', (0, 6.4, 0), (2.2, 2.6, 2.2), 'bright'), box('hook', (-1.8, 4.2, 0), (2, 4, 2.2), 'bright', r=(0, 0, 30)), box('hook', (0, 1.6, 0), (5, 2, 2.2), 'bright'), box('hook', (2.8, 3.4, 0), (1.8, 3.6, 2), 'bright', r=(0, 0, -14))]
    return p + ([q for s in (-1, 1) for q in (beam(0, 7, 0, 0, s * 9, 1, 1, 'steel'), box('eye', (0, .8, s * 9), (2.6, 1.6, 2.6), 'steel'))] if heavy else [])


def claw():
    """Cuatro dedos que abrazan la carga por fuera."""
    p = bevel('head', (0, 12, 0), (14, 8, 14), 'body', edge=1) + tube('rotor', (0, 18, 0), 5, 4, 'steel', axis='y', round=True) + tube('ring', (0, 7, 0), 2, 6, 'frame', axis='y', round=True)
    for turn in (0, 90, 180, 270):
        p += rotate_parts([box('arm', (0, 9, 14), (4, 3.4, 18), 'body2', r=(12, 0, 0)), box('finger', (0, 0, 23.4), (3.4, 16, 2.6), 'frame'), box('nail', (0, -8.6, 22.6), (3, 3, 2.4), 'bright', r=(24, 0, 0))] + ram((0, 14, 5), (0, 8, 20), .9), rot(y=turn), (0, 0, 0))
    return p


def winch_drum(heavy):
    w = 20 if heavy else 14
    p = [box('bed', (0, -5, 3), (w + 6, 2.4, 13), 'frame')] + both([box('cheek', (w / 2 + 1, 0, 3), (2, 11, 12), 'body2')]) + tube('drum', (0, 0, 3), w, 4.6, 'steel', axis='x', round=True)
    p += [q for i in range(int(w / 2.4)) for q in tube('turn', (-w / 2 + 1.6 + 2.4 * i, 0, 3), 1.6, 5.1, 'black' if i % 2 else 'frame', axis='x', round=True)] + [box('motor', (w / 2 + 5, 0, 2), (6, 7, 8), 'body'), box('guide', (0, -1, 10), (6, 5, 2), 'steel'), box('hole', (0, -1, 11.1), (2.6, 2.6, .6), 'black')]
    return p


def winch_truck():
    p = bevel('chassis', (0, 14, 0), (20, 7, 70), 'frame', edge=.8) + bevel('hood', (0, 23, 22), (22, 13, 21), 'body', edge=1.4) + grille(0, 23, 32.8, 15, 9, 6) + cab(1, 17, 28, 27, 20, lamps=0) + exhaust(12.6, 28, 14, 12)
    p += [box('bed', (0, 18.6, -23), (30, 2.4, 27), 'steel'), box('bumper', (0, 12, 35.6), (31, 6, 3), 'frame')] + both([box('side', (15, 22, -23), (1.6, 6, 27), 'body'), box('fender', (14, 20.6, 23), (8, 1.6, 20), 'body'), beam(9, 20, -34, 42, -30, 2.4, 2.4, 'body2'), beam(9, 42, -30, 20, -12, 2.2, 2.2, 'frame')])
    return paint(p + [box('bar', (0, 42, -30), (21, 2.4, 2.4), 'body2')] + hazard(14, -35.4, 10, 2.4), 'red')


def lift_base():
    p = bevel('chassis', (0, 9.5, 0), (24, 9, 50), 'body', edge=1.2) + [box('tray', (0, 15, 0), (26, 2, 46), 'frame')] + hazard(9, -25.4, 11, 3) + hazard(9, 25.4, 11, 3)
    return paint(p + grill_side(12.1, 9.6, 0, 4, 14) + both([box('box', (13.4, 12, 0), (3, 6, 14), 'body2')]), 'orange')


def scissor(stages, h):
    """Plegada: al subir se estira a lo alto, así que los barrotes son finísimos."""
    p, tall = [], h / stages
    a = math.degrees(math.atan2(tall, 38))
    for i in range(stages):
        y = -h / 2 + tall * (i + .5)
        for s in (-1, 1):
            p += both([box('bar', (9 + s * 1.2, y, 0), (2, .34, 38), 'body' if s > 0 else 'body2', r=(s * a, 0, 0))])
        p += [box('axle', (0, y, 0), (20, .3, 1.6), 'steel')]
    return p


def lift_deck():
    """La plataforma, con su barandilla y un taburete para el piloto."""
    p = [box('floor', (0, 1, 0), (28, 2, 48), 'steel'), box('edge', (0, 1.6, 0), (29, 1.6, 49), 'frame')] + tube('post', (0, 5, 0), 6, 1.4, 'frame', axis='y') + [box('seat', (0, 8, 0), (9, 2, 9), 'black')]
    for y in (11, 19):
        p += both([box('rail', (13.6, y, 0), (1.2, 1.2, 48), 'yellow')]) + [box('rail', (0, y, s * 23.6), (28, 1.2, 1.2), 'yellow') for s in (-1, 1)]
    return p + both([box('post', (13.6, 10, z), (1.4, 18, 1.4), 'yellow') for z in (-23.6, 0, 23.6)]) + bevel('panel', (0, 17, 21.4), (10, 6, 3), 'body2', edge=.5) + [box('lever', (x, 21, 21), (1, 3, 1), 'black') for x in (-3, 0, 3)]


def knuckle_house():
    """La base que gira de un brazo articulado: puesto de mando y contrapeso."""
    p = bevel('deck', (0, 22, -2), (34, 5, 40), 'frame', edge=.8) + cab(0, 25, 19, 26, 19, lamps=0) + bevel('weight', (0, 32, -17), (34, 16, 11), 'body', edge=1.4) + hazard(28, -22.8, 14, 2.4)
    return paint(p + [box('mount', (12.4 + s * 3.4, 29, 12), (1.6, 10, 9), 'frame') for s in (-1, 1)] + [box('tool', (-13, 28, 6), (8, 8, 16), 'body')], 'white')


def burner():
    p = bevel('block', (0, 2.4, 0), (12, 6, 8), 'body2', edge=.6) + both(tube('can', (3.4, 6.4, 0), 6, 1.9, 'copper', axis='z', round=True)) + tube('pipe', (0, 7.6, -2.6), 6, 1.2, 'steel', axis='y', round=True)
    return p + [box('window', (0, 2.4, 4.2), (6, 2.4, .5), 'hot')] + both([box('line', (6.3, 3, 1), (.8, .8, 6), 'copper')])


def cage(z, y, w, h, d):
    """La reja que protege una cabina de lo que cae: barrotes delante y un techo encima."""
    p = [box('bar', (x, y + h * .56, z + d / 2 + 1.4), (.9, h * .84, .9), 'steel') for x in (-w * .3, -w * .1, w * .1, w * .3)] + [box('brow', (0, y + h * .97, z + d / 2 + 1.4), (w + 1, 1.6, 1.6), 'frame')]
    p += [box('guard', (0, y + h + 3.2, z), (w + 4, 1.2, d + 5), 'frame')] + [box('slat', (x, y + h + 4.1, z), (1.4, .8, d + 4), 'steel') for x in (-w * .36, -w * .12, w * .12, w * .36)]
    return p + both([box('post', (w / 2 + 1.4, y + h * .5, z - d / 2 - .6), (1.4, h + 5, 1.4), 'frame')])


def feller():
    p = bevel('chassis', (0, 13, 0), (22, 9, 48), 'frame', edge=.8) + bevel('engine', (0, 26, -14), (24, 17, 22), 'body', edge=1.4)
    p += grille(0, 26, -25.4, 16, 10, 6) + grill_side(12.1, 26, -14, 9, 14) + cab(8, 17, 21, 26, 19, lamps=0) + cage(8, 17, 21, 26, 19)
    p += both([beam(12.4, 24, 6, 9, 27, 3, 5, 'body2')] + ram((7, 17, 20), (7, 9, 29)) + [box('fender', (14.6, 18.6, -3), (9, 1.6, 40), 'body')])
    return paint(p + hazard(18.4, -24.6, 10, 2), 'green')


def forwarder():
    """La cabina delante, la grúa detrás de ella y la caja para los troncos."""
    p = bevel('chassis', (0, 15, -2), (17, 6, 66), 'frame', edge=.8) + bevel('hood', (0, 22, 27), (19, 13, 12), 'body', edge=1.2) + grille(0, 21, 33.3, 13, 8, 5)
    p += cab(14, 17, 21, 25, 16, lamps=0) + cage(14, 17, 21, 25, 16) + [box('column', (0, 23, 1.6), (9, 14, 6), 'body2')]
    p += [box('floor', (0, 19, -18), (27, 2, 34), 'frame'), box('head', (0, 27, -2.6), (27, 16, 1.4), 'body')] + [box('mesh', (x, 27, -3.6), (1, 15, .8), 'steel') for x in (-10, -5, 0, 5, 10)]
    p += both([box('stake', (13.2, 28, z), (2, 18, 2), 'body') for z in (-10, -20, -32)] + [box('fender', (13.6, 20.6, 22), (7, 1.4, 16), 'body')])
    return paint(p + hazard(17, -35.4, 11, 2), 'green')


def skidder():
    p = bevel('chassis', (0, 15, 0), (18, 8, 50), 'frame', edge=.8) + bevel('hood', (0, 26, 14), (17, 14, 22), 'body', edge=1.2) + grille(0, 25, 25.4, 12, 9, 6) + grill_side(8.6, 26, 15, 8, 13)
    p += cab(-5, 18, 21, 26, 17, lamps=0) + cage(-5, 18, 21, 26, 17) + [box('arch', (0, 22, -20), (10, 14, 8), 'body2')] + both([box('leg', (7, 24, -19), (2.4, 18, 4), 'frame', r=(0, 0, 12))])
    return p + both([box('fender', (13.4, 26, z), (9, 1.4, 17), 'body') for z in (16, -16)] + ram((6, 18, 20), (6, 9, 29), 1)) + hazard(15, -25.6, 8, 2)


def chipper():
    """La cabina delante y detrás la tolva, con el caño por donde salen las astillas."""
    p = bevel('chassis', (0, 13, 0), (22, 8, 52), 'frame', edge=.8) + bevel('hall', (0, 26, -14), (25, 18, 26), 'body', edge=1.4) + grille(0, 24, -27.4, 16, 9, 6) + grill_side(12.6, 25, -14, 9, 16)
    p += cab(11, 17, 21, 24, 17, lamps=0) + cage(11, 17, 21, 24, 17)
    p += both([box('hopper', (9, 39, -16), (1.6, 9, 18), 'body2', r=(0, 0, -16))]) + [box('hopper', (0, 39, -16 + s * 8.4), (17, 9, 1.6), 'body2', r=(s * 16, 0, 0)) for s in (-1, 1)] + [box('chips', (0, 36, -16), (15, 3, 15), 'woodcut')]
    p += tube('spout', (-9, 40, -25), 16, 2, 'steel', axis='y', round=True) + [box('spout', (-9, 48.4, -29), (4.4, 3.4, 13), 'steel', r=(-14, 0, 0))]
    return paint(p + hazard(18, -27.8, 11, 2), 'red')


def brush():
    p = bevel('chassis', (0, 11, 0), (15, 6, 36), 'frame', edge=.6) + bevel('engine', (0, 19, -11.5), (18, 12, 13), 'body', edge=1.2) + grille(0, 19, -18.2, 12, 7, 5) + bevel('nose', (0, 15, 13), (14, 7, 9), 'body', edge=1)
    p += [box('seat', (0, 15.5, -1), (9, 3, 8), 'black'), box('backrest', (0, 20.5, -4.2), (9, 9, 1.6), 'black'), box('dash', (0, 20, 7.6), (11, 6, 2), 'body')]
    for sx in (-1, 1):
        p += [box('pillar', (sx * 8.4, 26, z), (1.4, 24, 1.4), 'frame') for z in (-5, 8)]
    p += bevel('roof', (0, 38.4, 1.5), (20, 2.2, 18), 'body', edge=.6) + [box('screen', (0, 27, 8.6), (15.4, 9, .6), 'glass')]
    return paint(p, 'orange')


def cutter():
    """Baja y pesada, con el depósito de agua que enfría el disco."""
    p = bevel('chassis', (0, 11, 0), (17, 7, 38), 'frame', edge=.6) + bevel('hood', (0, 19, 12), (17, 11, 14), 'body', edge=1.2) + grille(0, 18, 19.2, 12, 7, 5)
    p += [box('seat', (0, 15.5, -2), (9, 3, 8), 'black'), box('backrest', (0, 20.5, -5.6), (9, 9, 1.6), 'black'), box('dash', (0, 24, 5.4), (11, 5, 2), 'frame')]
    p += tube('water', (0, 19, -12.5), 17, 5.4, 'cell', axis='x', round=True) + both(tube('strap', (5, 19, -12.5), 1.4, 5.9, 'frame', axis='x', round=True) + [box('pillar', (8.4, 26, -7), (1.4, 24, 1.4), 'frame'), box('pillar', (8.4, 29, 6), (1.4, 18, 1.4), 'frame')])
    return paint(p + bevel('roof', (0, 38.4, -.5), (20, 2.2, 18), 'body', edge=.6) + hazard(12, -19.4, 8, 2), 'white')


# ------------------------------------------------------------------ herramientas

def felling_head():
    """Una torre con dos brazos que abrazan el tronco; el disco va aparte, porque gira."""
    p = [box('tower', (0, 20, 5), (20, 36, 4), 'frame'), box('cap', (0, 38.6, 6), (21, 3, 7), 'body'), box('base', (0, 5, 9), (27, 3, 13), 'body')] + hazard(5, 15.8, 13, 2.4)
    for y in (15, 30):
        p += both([box('hinge', (10.6, y, 6), (4, 6, 5), 'steel'), box('claw', (13, y, 13), (2.4, 4, 13), 'body', r=(0, -10, 0)), box('claw', (9.4, y, 21), (9, 3.4, 2.4), 'body2', r=(0, 24, 0))])
    return p + both(ram((6, 34, 2), (6, 12, 2), 1.2))


def saw_disc(r, axis, thick=1.4, teeth=16, mat='bright'):
    p = tube('disc', (0, 0, 0), thick, r, mat, axis=axis, round=True) + tube('hub', (0, 0, 0), thick + 1.4, r * .3, 'body2', axis=axis, round=True)
    for i in range(teeth):
        a = i * 360 / teeth
        c, s = (r + .4) * math.cos(math.radians(a)), (r + .4) * math.sin(math.radians(a))
        p.append(box('tooth', (0, c, s) if axis == 'x' else (s, 0, c), (thick + .8, 2.2, 1.6) if axis == 'x' else (1.6, thick + .8, 2.2), 'yellow' if i % 4 == 0 else 'steel', r=(a + 20, 0, 0) if axis == 'x' else (0, a + 20, 0)))
    return p


def harvester_head():
    """Procesador: agarra el tronco, lo pasa entre los rodillos y lo corta con la espada."""
    p = bevel('head', (0, 0, 3.4), (10, 8, 7), 'body', edge=.8) + tube('rotor', (0, 0, 7.6), 2, 3.2, 'steel', axis='z', round=True) + [box('spine', (0, 4, 18), (9, 4, 21), 'body'), box('plate', (0, 6.4, 18), (6, 1, 16), 'frame')]
    p += both(tube('roller', (5.6, -1, 17), 7, 3, 'black', axis='y', round=True) + [box('spike', (5.6 + 3 * math.cos(a), -1, 17 + 3 * math.sin(a)), (1.2, 6, 1.2), 'yellow') for a in (0, 1.57, 3.14, 4.71)])
    for z in (11, 24.5):
        p += both([box('knife', (5.4, 0, z), (1.6, 9, 1.8), 'frame', r=(0, 0, 14)), box('knife', (3, -5.4, z), (6, 1.4, 1.8), 'bright', r=(0, 0, -20))])
    return p + [box('sawbox', (5, 4, 28.6), (5, 5, 4), 'body2'), box('blade', (0, -1, 29.4), (1.2, 13, 3), 'bright', r=(0, 0, 24)), box('gauge', (-3.2, 5, 27.8), (2, 2, 2), 'cell')]


def saw_grapple():
    return grapple() + [box('sawbox', (6.2, 0, 9), (4.4, 7, 7), 'body2'), box('rail', (6.2, 0, 19), (1.6, 3.4, 15), 'frame'), box('chain', (6.2, 1.9, 19), (1, .8, 15), 'bright'), box('chain', (6.2, -1.9, 19), (1, .8, 15), 'bright'), box('nose', (6.2, 0, 26.8), (1.2, 2.4, 1.4), 'yellow')]


def crusher():
    p = bevel('head', (0, 0, 5), (14, 13, 10), 'body', edge=1.2) + tube('rotor', (0, 0, 11), 3, 5, 'steel', axis='z', round=True)
    for s in (-1, 1):
        p += [box('jaw', (0, s * 6.4, 18), (8, 6, 15), 'frame', r=(-s * 14, 0, 0)), box('jaw', (0, s * 5.4, 29), (6.4, 5, 10), 'body2', r=(s * 16, 0, 0)), box('tip', (0, s * 2.6, 34.4), (4, 3, 3.4), 'bright', r=(s * 30, 0, 0))]
        p += [box('tooth', (x, s * 3.6, z), (1.8, 2, 2.4), 'bright', r=(0, 0, 45)) for z in (17, 21, 25) for x in (-2, 2)]
    return p + both(ram((5.4, 5, 8), (5.4, 9, 20), 1.1) + ram((5.4, -5, 8), (5.4, -9, 20), 1.1))


def hood(length, r):
    """La carcasa de un tambor: lo tapa por arriba y por detrás."""
    p = [box('top', (0, r + 2.4, -1), (length + 3, 1.8, r * 1.8), 'body', r=(-8, 0, 0)), box('back', (0, r * .3, -r - 1.6), (length + 3, r * 1.9, 1.8), 'body')]
    p += both([box('cheek', (length / 2 + 1.8, r * .4, -.6), (1.6, r * 1.9, r * 2), 'frame'), box('push', (6, r * .4, -r - 5), (3, 4, 6), 'frame')])
    return p + hazard(r + 1.6, r * .9, length / 2, 2) + [box('flap', (-length / 2 + (i + .5) * length / 8, r * .2, r + 1), (length / 8 - .6, r * .8, .5), 'black') for i in range(8)]


def saw_guard():
    p = [box('arm', (0, 8, -13), (5, 5, 16), 'body2')] + both([box('plate', (2.4, 8, 0), (1.2, 12, 25), 'body')])
    return p + [box('top', (0, 14.6, 0), (6, 1.8, 26), 'body'), box('hose', (3.6, 10, 3), (1, 1, 16), 'cell'), box('nozzle', (3.4, 5.6, 11), (1.4, 5, 1.4), 'copper')] + hazard(14.6, 13.4, 3, 1.6)


def log_pile():
    p = [box('bunk', (0, .6, 0), (24, 1.2, 30), 'frame')]
    for i, (x, y) in enumerate(((-8.4, 5), (0, 5), (8.4, 5), (-4.2, 12), (4.2, 12), (0, 19))):
        z = (i * 5 % 3 - 1) * 1.2
        p += tube('log', (x, y, z), 32, 4, 'wood', axis='z', round=True) + tube('cut', (x, y, z), 32.6, 3, 'woodcut', axis='z', round=True)
    return p


def sawmill():
    p = bevel('case', (0, 2.6, 0), (8, 5, 9), 'body2', edge=.6) + [box('table', (0, 5.4, 0), (9, .8, 10), 'steel'), box('plank', (2.4, 6.4, 0), (2.6, 1.2, 12), 'woodcut')]
    return p + move_parts(saw_disc(3.4, 'x', .7, 10), (-1.4, 6, 0))


def biomass():
    p = bevel('boiler', (0, 2.4, 0), (12, 5, 7), 'body2', edge=.6) + [box('door', (0, 2, 3.7), (4, 2.6, .5), 'hot')] + tube('pipe', (4, 8, -1.4), 8, 1.3, 'steel', axis='y', round=True) + tube('cap', (4, 12.2, -1.4), 1.4, 1.8, 'black', axis='y', round=True)
    return p + [q for x in (-4, -1.4) for q in tube('log', (x, 6.4, 0), 6, 1.3, 'wood', axis='z', round=True) + tube('cut', (x, 6.4, 0), 6.3, .9, 'woodcut', axis='z', round=True)]


def chained():
    p = [q for x in (10.6, -10.6) for q in wheel(x, 0, 8, 8)]
    for sx in (-1, 1):
        for i in range(12):
            a = math.radians(i * 30)
            p.append(box('chain', (sx * 10.6, 8 + 8.5 * math.cos(a), 8.5 * math.sin(a)), (9, .8, 1.1), 'steel', r=(i * 30, 0, 0)))
    return p



def dozer_blade(w, h, mat='body', teeth=False):
    p = [box('low', (0, h * .17, 9.5), (w, h * .4, 2), mat, r=(-20, 0, 0)), box('mid', (0, h * .5, 8), (w, h * .42, 2), mat), box('high', (0, h * .83, 9), (w, h * .4, 2), mat, r=(18, 0, 0)),
         box('edge', (0, 1, 11), (w + .4, 2, 1.6), 'bright', r=(-30, 0, 0))]
    p += both([box('cheek', (w / 2 - .6, h * .5, 9.4), (1.4, h * .94, 4), 'frame'), box('rib', (w * .24, h * .5, 6.4), (2.4, h * .8, 2), 'frame'), box('push', (w * .24, h * .32, 2.6), (3, 4, 7), 'frame')])
    if teeth:
        p += [box('tooth', (-w / 2 + (i + .5) * w / 9, 1.2, 12.6), (2.4, 1.8, 4), 'bright') for i in range(9)]
    return p


def loader_bucket(w, mat='body', teeth=True):
    p = [box('floor', (0, 2, 11), (w, 1.8, 15), mat, r=(-4, 0, 0)), box('back', (0, 9, 3.6), (w, 15, 1.8), mat, r=(12, 0, 0)), box('lip', (0, 1.3, 19), (w + .6, 1.4, 2.6), 'bright')]
    p += both([box('cheek', (w / 2, 6.5, 9.6), (1.6, 10, 13), mat, r=(-22, 0, 0)), box('ear', (9.5, 9, 1), (2.6, 7, 5), 'frame')])
    if teeth:
        p += [box('tooth', (-w / 2 + (i + .5) * w / 7, 1.3, 21.4), (1.8, 1.4, 3.6), 'steel') for i in range(7)]
    return p


def drum(length, r, pads):
    # dieciséis lados: con los ocho de tube, a este tamaño se ve cuadrado
    p = [box('drum', (0, 0, 0), (length - i * .02, 2 * r, 2 * r * math.tan(math.pi / 16)), 'steel', r=(i * 22.5, 0, 0)) for i in range(8)] + both(tube('rim', (length / 2, 0, 0), 1, r * .72, 'frame', axis='x', round=True))
    if pads:
        for i in range(5):
            for j in range(10):
                a = math.radians(j * 36 + (i % 2) * 18)
                p.append(box('pad', (-length / 2 + (i + .5) * length / 5, (r + .8) * math.cos(a), (r + .8) * math.sin(a)), (4, 2.4, 3.2), 'body2', r=(math.degrees(a), 0, 0)))
    else:  # unas marcas para que se vea girar
        p += [box('seam', (0, r * math.cos(a), r * math.sin(a)), (length - 1, .5, 1.4), 'frame', r=(math.degrees(a), 0, 0)) for a in (0, math.pi / 2, math.pi, -math.pi / 2)]
    return p


def yoke(length=40, r=14):
    p = both([box('side', (length / 2 + 2, 1, -4), (2.6, 6, 24), 'body'), box('hub', (length / 2 + 2, 0, 0), (3.4, 7, 7), 'frame')])
    return p + [box('cross', (0, 2, -r - 4), (length + 7, 7, 4), 'body')] + hazard(2, r + 6, length / 2, 2) + [box('bumper', (0, 2, r + 5), (length + 7, 4, 2), 'body')] + both([box('front', (length / 2 + 2, 1.6, r - 2), (2.6, 4.6, 15), 'body')])


def boom(L, w, heavy=False):
    """La pluma, centrada en su mitad y algo acodada hacia arriba."""
    h = w * 1.35
    p = [beam(0, 0, -L / 2, h * .9, -L * .05, w, h), beam(0, h * .9, -L * .1, 0, L / 2, w, h * .8), box('knee', (0, h * .8, -L * .07), (w + .4, h * .95, h), 'body2')]
    p += [box('pin', (0, 0, s * L / 2), (w + 2.4, 3, 3), 'steel') for s in (-1, 1)] + both(ram((w / 2 + 1, -h * .7, -L * .42), (w / 2 + 1, h * .25, L * .02)))
    p += ram((0, h * 1.6, -L * .1), (0, h * .9, L * .44))
    return p + ([box('plate', (0, h * .45, L * .22), (w + 1, h * .5, L * .2), 'frame')] if heavy else [])


def stick(L, w):
    p = [box('stick', (0, 0, 0), (w, w * 1.25, L), 'body'), box('heel', (0, w * .7, -L * .36), (w, w, L * .2), 'body2')]
    p += [box('pin', (0, 0, s * L / 2), (w + 2, 2.4, 2.4), 'steel') for s in (-1, 1)]
    return p + ram((0, w * 1.1, -L * .3), (0, w * .8, L * .42), .9)


def lattice(L, w=9):
    p = [q for x in (-1, 1) for y in (-1, 1) for q in [box('chord', (x * w / 2, y * w / 2, 0), (1.4, 1.4, L), 'body')]]
    n = int(L / w)
    for i in range(n):
        z, s = -L / 2 + (i + .5) * L / n, 1 if i % 2 else -1
        p += both([box('lace', (w / 2, 0, z), (.8, .8, w * 1.4), 'body2', r=(45 * s, 0, 0))]) + [box('lace', (0, y * w / 2, z), (.8, .8, w * 1.4), 'body2', r=(0, 45 * s, 0)) for y in (-1, 1)]
    return p + tube('sheave', (0, 1, L / 2), 3, 4, 'steel', axis='x', round=True)


def bucket(w, L, mat='frame', teeth=5):
    """Colgado de (0, 0, 0): se abre hacia el conductor y los dientes quedan en la punta."""
    p = [box('back', (0, L * .36, L * .5), (w, 1.6, L * .9), mat, r=(10, 0, 0)), box('floor', (0, 0, L * .96), (w, L * .74, 1.6), mat, r=(12, 0, 0)), box('ear', (0, L * .22, 0), (w * .5, L * .4, 3), 'steel')]
    p += both([box('cheek', (w / 2, 0, L * .52), (1.2, L * .66, L * .84), mat)])
    return p + [box('tooth', (-w / 2 + (i + .5) * w / teeth, -L * .44, L * .9), (w / teeth * .55, L * .3, 1.6), 'bright', r=(12, 0, 0)) for i in range(teeth)]


def hammer():
    p = bevel('case', (0, 0, 8), (8, 8, 16), 'body', edge=1) + tube('neck', (0, 0, 17), 4, 3, 'frame', axis='z', round=True) + tube('chisel', (0, 0, 24), 11, 1.7, 'bright', axis='z', round=True)
    return p + [box('tip', (0, 0, 30), (1.4, 1.4, 3), 'steel', r=(0, 0, 45)), box('band', (0, 0, 4), (8.6, 8.6, 2), 'frame'), box('band', (0, 0, 13), (8.6, 8.6, 2), 'yellow')]


def auger():
    p = bevel('motor', (0, 0, 4), (7, 7, 8), 'body', edge=1) + tube('shaft', (0, 0, 20), 26, 1.2, 'steel', axis='z', round=True)
    for i in range(22):
        a = i * 40
        p.append(box('flight', (2.6 * math.cos(math.radians(a)), 2.6 * math.sin(math.radians(a)), 9 + i), (5.4, 3.4, .9), 'bright', r=(0, 0, a)))
    return p + [box('tip', (0, 0, 33), (1.4, 1.4, 3), 'hot', r=(0, 0, 45))]


def grapple():
    p = bevel('head', (0, 0, 4), (7, 7, 7), 'body', edge=.8) + tube('rotor', (0, 0, 8.6), 2.4, 3, 'steel', axis='z', round=True)
    for x in (-3, 0, 3):
        for s in (-1, 1):
            p += [box('claw', (x, s * 5, 13), (1.5, 2, 10), 'frame', r=(-s * 38, 0, 0)), box('claw', (x, s * 6.6, 20), (1.5, 1.8, 8), 'frame', r=(s * 22, 0, 0)), box('claw', (x, s * 3.4, 24.6), (1.5, 1.5, 6), 'bright', r=(s * 58, 0, 0))]
    return p


def trench_chain(moved):
    """Una espada con cadena, hacia abajo y hacia atrás."""
    L, a = 62, 48
    p = [box('bar', (0, 0, L / 2), (4, 9, L), 'frame')] + tube('nose', (0, 0, L), 4.4, 5, 'steel', axis='x', round=True) + tube('heel', (0, 0, 0), 5, 5.4, 'body2', axis='x', round=True)
    n, off = 13, (L / 13 / 2 if moved else 0)
    for i in range(n):
        z = i * L / n + off
        for s in (-1, 1):
            p.append(box('link', (0, s * 5.4, z if s < 0 else L - z), (6.4, 1.4, 3), 'black'))
            p.append(box('pick', ((i % 3 - 1) * 2.6, s * 7.2, z if s < 0 else L - z), (1.8, 2.8, 1.6), 'bright'))
    rotate_parts(p, rot(x=a), (0, 0, 0))
    return p + bevel('mount', (0, 0, -1), (13, 11, 8), 'body', edge=.8)


def trench_wheel():
    p = tube('disc', (0, 0, 0), 7, 18, 'frame', axis='x', round=True) + tube('hub', (0, 0, 0), 9, 7, 'body2', axis='x', round=True)
    for i in range(12):
        a = math.radians(i * 30)
        p.append(box('scoop', (0, 19.6 * math.cos(a), 19.6 * math.sin(a)), (10, 5, 3), 'bright' if i % 2 else 'yellow', r=(math.degrees(a) + 20, 0, 0)))
    return p


# ------------------------------------------------------------------ ruedas y orugas

def offroad():
    p = [q for x in (10, -10) for q in wheel(x, 0, 7, 6)]
    for sx in (-1, 1):
        for i in range(12):
            a = math.radians(i * 30 + 15)
            p.append(box('lug', (sx * 10, 7 + 7.3 * math.cos(a), 7.3 * math.sin(a)), (6.6, 1.6, 1.5), 'black', r=(i * 30 + 15, 14 * sx, 0)))
    return p


def rubber_tracks(moved):
    p = tracks(10.8, -19, 18, 11, 6)
    for q in p:
        if q.name == 'link':
            q.mat = 'rubber'
            if moved and abs(q.m[1][1] - 1) < 1e-6:
                q.move((0, 0, 1.6))
        elif q.name == 'road':
            q.mat = 'bright'
    return p


def heavy_tracks(moved):
    p = tracks(12.2, -21, 21, 12, 8)
    for q in p:
        if q.name == 'link' and moved and abs(q.m[1][1] - 1) < 1e-6:
            q.move((0, 0, 1.6))
        if q.name == 'link':
            q.mat = 'steel'
    return p + both([box('skirt', (16.4, 8.4, 0), (1, 4, 27), 'body')] + [box('bolt', (17, 8.4, z), (.6, 1.4, 1.4), 'bright') for z in (-11, -4, 4, 11)])


# ------------------------------------------------------------------ módulos

def stacks(n, mat='steel', glow=None, h=8):
    p = []
    for i in range(n):
        x = 4 if n == 2 else -4 + 8 * i / max(1, n - 1)
        for sx in ((1, -1) if n == 2 and i == 0 else (1,) if n != 2 else ()):
            p += tube('pipe', (x * sx, h / 2, 0), h, 1.2, mat, axis='y', round=True) + tube('cap', (x * sx, h, 0), 1.4, 1.6, glow or 'copper', axis='y', round=True)
    return p + bevel('base', (0, .6, 0), (12, 2, 6), 'frame', edge=.4)


def engine(kind):
    if kind == 'electric':
        p = bevel('case', (0, 2, 0), (12, 4, 7), 'body2', edge=.6) + [box('fin', (-4.5 + 1.5 * i, 4.4, 0), (.7, 1.6, 6), 'bright') for i in range(7)] + [box('gauge', (0, 2, 3.8), (6, 1.4, .5), 'cell')]
    elif kind == 'diesel':
        p = stacks(2, 'steel', 'black', 10)
    elif kind == 'torque':
        p = stacks(3, 'copper', 'steel', 7) + [box('block', (0, 2.6, 0), (13, 3, 5), 'body2')]
    elif kind == 'turbo':
        p = stacks(2, 'bright', 'hot', 6) + tube('turbine', (0, 3.4, 0), 7, 2.6, 'steel', axis='x', round=True) + tube('fan', (0, 3.4, 0), 7.4, 1.2, 'hot', axis='x', round=True)
    else:
        p = bevel('case', (0, 1.4, 0), (12, 3, 8), 'frame', edge=.6) + tube('core', (0, 4.6, 0), 8, 2.6, 'violet', axis='x', round=True) + both(tube('ring', (3.4, 4.6, 0), 1.2, 3.2, 'bright', axis='x', round=True))
    return p


def battery(cells, mat, case='frame'):
    p = bevel('case', (0, 0, 0), (13, 6, 8), case, edge=.6)
    for i in range(cells):
        x = -5 + 10 * (i + .5) / cells
        p += [box('cell', (x, .4, 4), (8 / cells, 3.6, .7), mat), box('cell', (x, 3.1, 0), (8 / cells, .6, 5), mat)]
    return p + both([box('handle', (6.8, 1, 0), (.8, 2, 4), 'steel'), box('pole', (4, 3.6, -3), (1.2, 1.4, 1.2), 'copper')])


def bottles(n, mat, tip, x=8.8, r=1.8):
    p = []
    for i in range(n):
        y = 0 if n == 1 else -2 + 4 * i
        p += tube('bottle', (x, y, 0), 10, r, mat, axis='z', round=True) + tube('neck', (x, y, 5.6), 1.6, 1, 'copper', axis='z', round=True)
        p += [q for z in (-3.6, 3.6) for q in tube('strap', (x, y, z), 1.2, r + .3, 'frame', axis='z', round=True)]
        p += tube('nozzle', (x, y, -5.8), 2, r - .3, 'steel', axis='z', round=True) + tube('fire', (x, y, -6.6), .8, r - .8, tip, axis='z', round=True)
    return both(p + [box('arm', (x - 1.8, 0, 0), (2, 1.4, 3), 'frame')])


def thruster(x=8.8):
    p = tube('body', (x, 0, 0), 9, 2.4, 'bright', axis='z', round=True) + tube('bell', (x, 0, -6), 3.4, 3, 'frame', axis='z', round=True) + tube('glow', (x, 0, -7.8), .8, 2.2, 'violet', axis='z', round=True)
    return both(p + [q for z in (-2.6, 0, 2.6) for q in tube('coil', (x, 0, z), 1, 2.8, 'violet', axis='z', round=True)] + [box('arm', (x - 2.2, 0, 0), (2.4, 1.4, 3), 'frame')])


def cooler(kind):
    p = [box('frame', (0, 0, 0), (14, 9, 1.6), 'frame')]
    if kind == 'radiator':
        p += [box('fin', (-5.8 + 1.45 * i, 0, 1), (.7, 7.4, .8), 'bright') for i in range(9)]
    elif kind == 'fans':
        p += both(tube('shroud', (3.5, 0, .9), 1.2, 3.4, 'steel', axis='z', round=True) + tube('hole', (3.5, 0, 1.1), 1.2, 2.8, 'black', axis='z', round=True))
    elif kind == 'liquid':
        p += [box('panel', (0, 0, .9), (12, 7, .8), 'steel')] + [box('tube', (0, -2.7 + 1.8 * i, 1.6), (11, .9, .9), 'cell') for i in range(4)] + both([box('hose', (6.2, 0, 1.4), (1.2, 7.4, 1.2), 'copper')])
    else:
        p += [box('panel', (0, 0, .9), (12.6, 7.6, 1), 'bright')] + tube('tank', (0, 1, 2.6), 11, 2.2, 'cell', axis='x', round=True) + [box('frost', (-4.8 + 2.4 * i, -3, 2), (1.6, 1.4, 1.2), 'bright', r=(0, 0, 45)) for i in range(5)]
    return p


def fan_blades():
    return tube('hub', (0, 0, 0), .8, .8, 'yellow', axis='z', round=True) + [box('blade', (1.6 * math.cos(a), 1.6 * math.sin(a), 0), (2, 1, .4), 'bright', r=(18, 0, math.degrees(a))) for a in (0, math.pi / 2, math.pi, -math.pi / 2)]


def lamps(kind, lit, x=5):
    """Dos faros, a los lados."""
    glass = 'lamp' if lit else 'dull'
    if kind == 'halogen':
        p = bevel('case', (x, 0, 0), (4.4, 4.4, 2.2), 'black', edge=.8) + bevel('rim', (x, 0, .9), (4.8, 4.8, .8), 'steel', edge=.9) + bevel('glass', (x, 0, 1.3), (3.6, 3.6, .8), glass, edge=.7)
    elif kind == 'led':
        p = [box('case', (x, 0, 0), (6, 2.6, 2), 'black')] + [box('led', (x - 2 + 1.35 * i, 0, 1.1), (1, 1.6, .5), 'white' if lit else 'dull') for i in range(4)] + [box('brow', (x, 1.6, .5), (6.4, .7, 2.4), 'steel')]
    else:
        p = bevel('case', (x, 0, 0), (5.6, 5.6, 4), 'frame', edge=1) + bevel('rim', (x, 0, 1.9), (6.2, 6.2, .8), 'yellow', edge=1.1) + bevel('glass', (x, 0, 2.3), (4.8, 4.8, .8), 'white' if lit else 'dull', edge=.9)
        p += [box('guard', (x, 0, 2.9), (.5, 5.6, .5), 'steel'), box('foot', (x, -3.2, 0), (2, 1.4, 2), 'frame')]
    return both(p)


def tail(kind, state, x=5):
    red = {'': 'red_off', '_on': 'red_dim', '_brake': 'red_on'}[state]
    amber, clear = 'yellow' if state != '_brake' else 'lamp', 'lamp' if state == '_brake' else 'dull'
    if kind == 'led':
        p = [box('case', (x, 0, 0), (3, 6, 1.4), 'black')] + [box('led', (x, -2.2 + 1.45 * i, .8), (2.2, 1, .5), (red, red, red, clear)[i]) for i in range(4)]
    else:
        p = [box('case', (x, 0, 0), (5, 2.8, 1.4), 'black'), box('red', (x - .9, 0, .8), (2.4, 2, .5), red), box('amber', (x + 1.4, .5, .8), (1.4, 1, .5), amber), box('clear', (x + 1.4, -.6, .8), (1.4, .9, .5), clear)]
    return both(p)


def tower(lit):
    p = tube('mast', (0, -1.5, 0), 11, .9, 'steel', axis='y', round=True) + bevel('base', (0, -6.4, 0), (6, 1.2, 6), 'frame', edge=.3) + [box('bar', (0, 4, 0), (13, 1.2, 1.2), 'frame')]
    for x in (-4.6, 0, 4.6):
        p += [box('case', (x, 5.2, .4), (3.6, 3, 1.6), 'black'), box('glass', (x, 5.2, 1.4), (2.9, 2.3, .5), 'white' if lit else 'dull'), box('glass', (x, 5.2, -.6), (2.9, 2.3, .5), 'white' if lit else 'dull')]
    return p


def dish(kind):
    if kind == 'basic':
        return [box('dish', (0, 0, .6), (8, 5, 1.2), 'frame', r=(-14, 0, 0)), box('face', (0, .1, 1.3), (6.6, 3.7, .7), 'cell', r=(-14, 0, 0))]
    if kind == 'industrial':
        return [box('bar', (0, 0, 0), (13, 2.4, 2.4), 'frame'), box('face', (0, 0, 1.4), (12, 1.6, .6), 'cell'), box('back', (0, 0, -1.4), (5, 1.8, .8), 'yellow')]
    return tube('dish', (0, .6, .6), 1.4, 4.6, 'bright', axis='z', round=True) + tube('face', (0, .6, 1.2), .9, 3.6, 'violet', axis='z', round=True) + [box('horn', (0, .6, 3.4), (.8, .8, 4), 'steel'), box('tip', (0, .6, 5.4), (1.4, 1.4, 1), 'violet')]


def solar():
    p = [box('frame', (0, 1.4, 0), (17, 1, 13), 'steel', r=(6, 0, 0))] + [box('cell', (-6 + 4 * i, 2, -3.9 + 3.9 * j), (3.5, .6, 3.4), 'solar', r=(6, 0, 0)) for i in range(4) for j in range(3)]
    return p + both([box('leg', (6, .5, 0), (1, 1.6, 6), 'frame')])


def side(kind, lit=False, x=8.6):
    if kind == 'tanks':
        p = tube('tank', (x + 1.4, 0, 0), 14, 2.3, 'body2', axis='z', round=True) + [q for z in (-4.5, 4.5) for q in tube('strap', (x + 1.4, 0, z), 1.2, 2.6, 'frame', axis='z', round=True)] + [box('gauge', (x + 3.6, 0, 0), (.6, 1.6, 5), 'cell')]
    elif kind == 'lamps':
        p = [q for z in (-4.5, 4.5) for q in [box('case', (x + .4, 0, z), (1.6, 3, 5), 'black'), box('glass', (x + 1.4, 0, z), (.5, 2.2, 4), 'lamp' if lit else 'dull')]]
    else:
        thick, h, mat = (1, 6, 'steel') if kind == 'light' else (2, 8, 'frame')
        p = [box('plate', (x + thick / 2, 0, z), (thick, h, 7.4), mat, r=(0, 0, 6)) for z in (-7.8, 0, 7.8)] + [box('bolt', (x + thick + .2, y, z), (.7, .9, .9), 'bright') for z in (-10, -5.6, -2.2, 2.2, 5.6, 10) for y in (-h * .3, h * .3)]
        if kind == 'heavy':
            p += [box('stripe', (x + 2.2, 0, z), (.5, 1.4, 6), 'yellow', r=(0, 0, 6)) for z in (-7.8, 0, 7.8)]
    return both(p)


def chassis(kind, x=7.4):
    if kind == 'suspension':
        p = [q for z in (-5, 5) for q in tube('rod', (x, 0, z), 7, .7, 'bright', axis='y', round=True) + [box('coil', (x, -2.4 + 1.6 * i, z), (2.6, .7, 2.6), 'hot' if i % 2 else 'yellow') for i in range(4)]]
    elif kind == 'bullbar':
        p = [box('rail', (x + 1, y, 0), (1.2, 1.2, 20), 'steel') for y in (-1.6, 1.6)] + [box('spike', (x + 2.4, 0, z), (2.4, 1.2, 1.2), 'bright', r=(0, 0, 45)) for z in (-8, -4, 0, 4, 8)]
    elif kind == 'reinforced':
        p = [box('beam', (x + .6, 0, 0), (1.8, 4, 22), 'steel')] + [box('gusset', (x + 1.6, 0, z), (1, 3, 2.4), 'yellow') for z in (-9, -3, 3, 9)]
    else:
        p = [box('weight', (x + .8, 0, z), (2.6, 5, 4.4), 'black') for z in (-5, 0, 5)] + [box('mark', (x + 2.2, 0, z), (.4, 1.4, 2.4), 'yellow') for z in (-5, 0, 5)]
    return both(p)


def gadget(kind):
    p = bevel('case', (0, 2.6, 0), (7, 5, 7), 'body2' if kind in ('smelter', 'trash_filter') else 'frame', edge=.6)
    if kind == 'smelter':
        p += [box('mouth', (0, 2.4, 3.5), (4, 2.4, .6), 'hot')] + tube('flue', (2, 6.4, -2), 3, .9, 'steel', axis='y', round=True)
    elif kind == 'trash_filter':
        p += [box('grid', (-2 + 1.3 * i, 5.3, 0), (.5, .6, 5.6), 'steel') for i in range(4)] + [box('chute', (0, 1.6, -4), (3.4, 2, 2), 'black')]
    elif kind == 'torch_layer':
        p += [box('stick', (x, 6.4, 0), (.9, 3, .9), 'copper') for x in (-2, 0, 2)] + [box('flame', (x, 8.3, 0), (1.2, 1.2, 1.2), 'lamp') for x in (-2, 0, 2)]
    elif kind == 'life_support':
        p += tube('tank', (0, 6.2, 0), 7, 1.7, 'white_paint', axis='x', round=True) + [box('cross', (0, 2.8, 3.6), (3, 1, .5), 'red_on'), box('cross', (0, 2.8, 3.6), (1, 3, .5), 'red_on')]
    elif kind == 'night_visor':
        p += both(tube('lens', (1.8, 3, 4), 2, 1.5, 'black', axis='z', round=True) + tube('eye', (1.8, 3, 5), .6, 1.1, 'green', axis='z', round=True))
    else:
        p += tube('can', (0, 6.4, 0), 3.4, 2, 'yellow', axis='y', round=True) + tube('spout', (0, 8.6, 0), 1.6, .7, 'steel', axis='y', round=True) + [box('drop', (0, 2.8, 3.6), (1.6, 1.6, .5), 'yellow', r=(0, 0, 45))]
    return p


# ------------------------------------------------------------------ lo que se exporta

for ident, parts, pivot in (('body_bulldozer', bulldozer(), 20), ('body_excavator', house('orange'), 30.4), ('body_loader', loader(), 20), ('body_backhoe', backhoe(), 20),
                            ('body_grader', grader(), 20), ('body_compactor', yoked('green', 15, 22), 20), ('body_roller', yoked('red', 17, 24), 20),
                            ('body_trencher', trencher_body(), 20), ('body_dragline', dragline(), 41.6), ('body_wheeled', house('white', y=21), 32),
                            ('body_crawler', house('red', w=48, y=27, cabw=20, cabh=30, back=-37, front=19, cabz=3, tall=21), 40)):
    raw(ident, parts, (0, pivot, 0), 2)
def cab_rim():
    """Lo que ve de la cabina quien conduce: el salpicadero y los dos costados, todo a unos 25° o más por debajo de sus ojos, que están en el origen."""
    p = [box('sill', (s * 12, -11.4, 1), (2, 2.4, 20), 'frame') for s in (-1, 1)] + [box('trim', (s * 12, -10, 1), (1, .5, 19), 'steel') for s in (-1, 1)]
    dash = [box('dash', (0, 0, 0), (26, 2, 6), 'frame'), box('lip', (0, .9, 2.6), (24, .8, .8), 'steel'), box('screen', (0, 1.05, -.2), (6, .3, 3), 'black'), box('map', (0, 1.25, -.2), (5, .2, 2.2), 'cell')]
    for x, mat in ((-9.6, 'copper'), (-6.6, 'steel'), (6.6, 'steel'), (9.6, 'copper')):
        dash += [box('gauge', (x, 1.05, -.2), (2.2, .3, 2.2), 'black'), box('needle', (x, 1.25, -.2), (.5, .2, 1.6), mat)]
    return p + move_parts(rotate_parts(dash, rot(x=-20), (0, 0, 0)), (0, -10.4, 13))


raw('cab_rim', cab_rim())

# ------------------------------------------------------------------ coches

R = 6.4  # el radio de sus ruedas


def pane(z0, y0, z1, y1, w):
    """Un parabrisas o una luneta: un cristal inclinado entre dos alturas, con su marco."""
    L, a = math.hypot(y1 - y0, z1 - z0), -math.degrees(math.atan2(y1 - y0, z1 - z0))
    p = [box('glass', (0, (y0 + y1) / 2, (z0 + z1) / 2), (w - 3, .5, L - 1), 'clear', r=(a, 0, 0))]
    return p + both([beam(w / 2 - 1, y0, z0, y1, z1, 1.8, 1.6)])


def car_seat(x, z, back=13):
    p = bevel('cushion', (x, 6.6, z + 1), (10, 3.6, 11), 'leather', edge=.6) + bevel('back', (x, 8 + back / 2, z - 5.6), (10, back, 2.8), 'leather', edge=.6)
    return p + [box('head', (x, 9.6 + back, z - 5.8), (5.4, 3, 2.2), 'leather'), box('stripe', (x, 8 + back / 2, z - 4.1), (3, back - 2, .3), 'body2')]


def car(front, back, axles, glass, roof, belt=17, hood=17, tail=17, top=30, w=37, seats=((7.6, 3),), bed=False, windows=2, blind=0):
    """De morro (front) a cola (back). axles: las ruedas; glass: la base del parabrisas y de la luneta; roof: de dónde a dónde va el techo;
    blind: cuántas ventanas de atrás son de chapa."""
    x, arch, low = w / 2, R + 1.4, 2 * R + .8
    f, r = axles
    p = [box('floor', (0, 4.6, (front + back) / 2), (w - 14, 2.4, front - back - 6), 'frame')]
    # Los bajos entre ruedas y en las puntas, y encima de las ruedas las aletas
    for z0, z1 in ((r + arch, f - arch), (f + arch, front - 1.5), (back + 1.5, r - arch)):
        if z1 - z0 > .5:
            p += both([box('sill', (x - 1.2, 5.4, (z0 + z1) / 2), (2.6, 4.4, z1 - z0), 'black'), box('door', (x - 1, (7.4 + belt) / 2, (z0 + z1) / 2), (2, belt - 7.4, z1 - z0), 'body')])
    p += both([box('arch', (x - 1, (low + belt) / 2, z), (2, belt - low, arch * 2), 'body') for z in (f, r)] + [box('lip', (x + .1, low + .2, z), (.6, 1.2, arch * 2), 'black') for z in (f, r)] + [box('well', (x - 6.2, (3.6 + low) / 2, z), (1, low - 3.6, arch * 2), 'black') for z in (f, r)])
    g1, g0 = glass
    # Morro: capó, faldón, parrilla y matrícula
    p += bevel('hood', (0, hood - 2, (g1 + front) / 2), (w - 1, 4.4, front - g1), 'body', edge=1.2) + [box('bay', (0, (4 + hood) / 2 - 1, (g1 + front) / 2 - 1), (w - 13, hood - 6, front - g1 - 3), 'frame')]
    p += bevel('bumper', (0, 7.6, front - .4), (w, 5.4, 3.4), 'black', edge=1) + bevel('nose', (0, 12, front - 1.6), (w - 1, 5, 3), 'body', edge=.8) + grille(0, 12, front + .1, w * .42, 3.6, 4)
    p += both([box('crease', (x * .45, hood + .3, (g1 + front) / 2), (1.2, .5, (front - g1) * .8), 'body2')])
    # Cola
    p += bevel('bumper', (0, 7.6, back + .4), (w, 5.4, 3.4), 'black', edge=1) + [box('plate', (0, 9, back - 1.4), (9, 3, .4), 'white_paint')]
    if bed:
        p += [box('bedfloor', (0, low + .4, (g0 + back) / 2 + .5), (w - 3, 1.4, g0 - back - 3), 'frame'), box('gate', (0, (belt + 9) / 2, back + 1), (w - 1, belt - 9, 2), 'body'), box('wall', (0, (low + belt) / 2 + 1, g0 - 1), (w - 3, belt - low + 2, 2), 'body')]
        p += both([box('rail', (x - 1, belt + .5, (g0 + back) / 2), (2.6, 1, g0 - back), 'black')]) + [box('rib', (0, low + 1.3, (g0 + back) / 2 + k), (w - 5, .5, 1), 'steel') for k in (-8, -4, 0, 4, 8)]
    else:
        p += bevel('trunk', (0, tail - 2, (g0 + back) / 2), (w - 1, 4.4, g0 - back), 'body', edge=1.2) if g0 - back > 3 else []
        p += [box('back', (0, (9 + max(tail, belt)) / 2, back + 1.2), (w - 1, max(tail, belt) - 9, 2.4), 'body')]
    # Habitáculo
    r1, r0 = roof
    p += pane(g1, belt, r1, top - .8, w - 2) + (pane(g0, belt if not bed else belt + 1, r0, top - .8, w - 2) if not blind else [box('doors', (0, (belt + top) / 2, g0 + .6), (w - 3, top - belt, 1.4), 'body'), box('seam', (0, (belt + top) / 2 - 4, g0 - .2), (.6, top - belt + 6, .4), 'black')] + both([box('window', (8, belt + 13, g0 - .2), (10, 8, .5), 'glass')])) + bevel('roof', (0, top, (r1 + r0) / 2), (w - 3, 2, r1 - r0 + 2), 'body', edge=.8)
    n = windows
    for i in range(n):
        z1, z0 = r1 - (r1 - r0) * i / n, r1 - (r1 - r0) * (i + 1) / n
        p += both([box('window', (x - 1.9, (belt + top) / 2 - .4, (z0 + z1) / 2), (.5, top - belt - 1, z1 - z0 - 1.4), 'clear' if i < n - blind else 'body'), box('pillar', (x - 1.9, (belt + top) / 2, z0), (1.6, top - belt, 1.8), 'black' if i < n - 1 else 'body')])
        p += both([box('handle', (x + .2, belt - 2.4, z0 + 3.4), (.6, 1, 3.4), 'bright'), box('seam', (x + .05, (8 + belt) / 2, z0), (.3, belt - 8.6, .5), 'black')])
    p += both([box('belt', (x - 1, belt + .3, (g1 + g0) / 2), (2.2, .8, g1 - g0), 'black')] + bevel('mirror', (x + 1.8, belt + 2.4, g1 - 3.4), (3.4, 3, 2), 'body', edge=.5))
    p += [box('dash', (0, belt - 3.4, g1 - 3.2), (w - 5, 5.6, 5), 'frame'), box('screen', (0, belt - .2, g1 - 5.4), (7, 3.6, .6), 'cell'), box('tunnel', (0, 7.4, (seats[0][1] + g1) / 2 - 3), (3.4, 3.4, 14), 'frame')]
    wx, wy, wz = seats[0][0], belt - 1.4, g1 - 8.4
    p += [box('rim', (wx + 3.4 * math.cos(math.radians(a)), wy + 3.4 * math.sin(math.radians(a)), wz), (1.1, 3, 1), 'black', r=(0, 0, a)) for a in range(0, 360, 45)] + [box('spoke', (wx, wy, wz), (6, 1.2, .8), 'black')]
    p += [box('column', (seats[0][0], belt - 2, g1 - 6.6), (1.4, 1.4, 4), 'frame')]
    for sx, sz in seats:
        p += both(car_seat(sx, sz))
    return p


def spoiler():
    return bevel('wing', (0, 5, 0), (34, 1.2, 6), 'body', edge=.4) + both([box('strut', (10, 2.4, .6), (1.2, 5, 3), 'black'), box('end', (17, 5.2, 0), (.8, 4, 7), 'body2')])


def painted(ident, parts, pivot, k):
    """Parte el modelo en dos: lo que se tiñe va en ident_paint, y construir.py los junta en un solo ítem."""
    skin = [q for q in parts if q.mat in ('body', 'body2')]
    for q in skin:
        q.mat = 'shell'
    raw(ident, [q for q in parts if q.mat != 'shell'], pivot, k)
    raw(ident + '_paint', skin, pivot, k)


def line_painter():
    """Una tolva de pintura sobre ruedas, con su asiento."""
    p = bevel('chassis', (0, 11, 0), (17, 7, 38), 'frame', edge=.6) + bevel('hood', (0, 18, 12), (16, 9, 14), 'body', edge=1.2) + grille(0, 17.4, 19.2, 11, 6, 4)
    p += [box('seat', (0, 15.5, -1), (9, 3, 8), 'black'), box('backrest', (0, 20.5, -4.6), (9, 9, 1.6), 'black'), box('dash', (0, 23, 5.4), (11, 5, 2), 'frame')]
    for x, mat in ((-4.4, 'white_paint'), (4.4, 'yellow')):  # los dos bidones, uno de cada color
        p += tube('can', (x, 20, -12), 11, 3.8, 'steel', axis='y', round=True) + tube('band', (x, 20, -12), 5, 4.1, mat, axis='y', round=True) + tube('lid', (x, 26, -12), 1.2, 4, 'frame', axis='y', round=True)
    p += both([box('pillar', (8.4, 26, -6.4), (1.4, 24, 1.4), 'frame'), box('pillar', (8.4, 29, 6), (1.4, 18, 1.4), 'frame')])
    return paint(p + bevel('roof', (0, 38.4, -.5), (20, 2.2, 18), 'body', edge=.6) + hazard(11, -19.4, 8, 2), 'orange')


def line_sprayer():
    """El carrito de la boquilla, que va rozando el suelo."""
    p = [box('arm', (0, 4, -1), (2.4, 2, 7), 'frame'), box('cross', (0, 4, 2), (13, 2, 2), 'steel'), box('gun', (0, 2.2, 2), (3, 4.6, 3), 'copper'), box('tip', (0, -.6, 2), (1.4, 1.4, 1.4), 'black')]
    return p + both([box('shield', (3.4, .2, 2), (.6, 5, 7), 'body2'), box('hose', (2, 5.4, -2), (1, 1, 7), 'black')] + tube('wheel', (6, -.6, 2), 1.6, 2.6, 'rubber', axis='x', round=True))


def road_roller():
    """El rulo hacia atrás: así, en la mano, es lo que se ve."""
    p = tube('roll', (0, 0, -7), 13, 3.6, 'white_paint', axis='x', round=True) + both(tube('cap', (6.8, 0, -7), .8, 2.4, 'frame', axis='x', round=True))
    return p + [box('axle', (8, 0, -4), (1, 1, 7), 'steel'), box('bar', (4, 0, -.6), (9, 1, 1), 'steel'), box('stem', (0, 0, 4), (1.2, 1.2, 9), 'steel'), box('grip', (0, 0, 13), (3, 3, 11), 'body'), box('ring', (0, 0, 7.6), (3.4, 3.4, 1), 'frame')]


def road_wheels(x, w, spokes, rim, mat):
    p = []
    for s in (1, -1):
        p += tube('tire', (s * x, R, 0), w, R, 'rubber', axis='x', round=True) + tube('well', (s * (x + .15), R, 0), w, R * .74, 'black', axis='x', round=True)
        p += tube('hub', (s * (x + .5), R, 0), w, R * .2, 'bright', axis='x', round=True)
        for i in range(spokes):
            a = i * 360 / spokes
            c, d = math.cos(math.radians(a)), math.sin(math.radians(a))
            p.append(box('spoke', (s * (x + w / 2 + .3), R + R * .4 * c, R * .4 * d), (.7, R * .66, rim), mat, r=(a, 0, 0)))
    return p


painted('body_sedan', car(37, -36, (24, -23), (17, -22), (8, -15), seats=((7.6, 3), (7.6, -13.4))), (0, 16, 0), 2)
painted('body_sports', car(38, -35, (24, -22), (14, -19), (3, -9), belt=15, hood=14.6, tail=16, top=28, seats=((7.6, 0),), windows=1), (0, 16, 0), 2)
painted('body_pickup', car(39, -41, (26, -26), (19, -9), (11, -7), belt=20, hood=20, top=33, w=39, seats=((8, 4),), bed=True, windows=1), (0, 16, 0), 2)
painted('body_van', car(36, -42, (25, -26), (26, -41), (17, -41), belt=20, hood=20, top=41, w=39, seats=((8, 9),), windows=3, blind=2), (0, 16, 0), 2)
raw('wheels_street', road_wheels(15.6, 5, 5, 1.6, 'steel'), (0, R, 0), 1)
raw('body_line_painter', line_painter(), (0, 20, 0), 2)
raw('line_sprayer', line_sprayer())
raw('road_roller', road_roller())
raw('wheels_rally', road_wheels(15.6, 5.4, 6, 2.2, 'frame') + both([box('lug', (15.6, R + R * 1.04 * math.cos(math.radians(a)), R * 1.04 * math.sin(math.radians(a))), (5.8, 1, 1.5), 'black', r=(a, 0, 0)) for a in range(0, 360, 30)]), (0, R, 0), 1)
raw('wheels_sport', road_wheels(15.4, 5.6, 10, .9, 'yellow'), (0, R, 0), 1)
painted('spoiler', spoiler(), (0, 0, 0), 1)
raw('body_mini', mini(), (0, 22.4, 0), 2)
for ident, parts, pivot in (('body_feller', feller(), 24), ('body_harvester', house('green', y=21) + cage(2, 24, 17, 26, 18), 32), ('body_forwarder', forwarder(), 24), ('body_skidder', skidder(), 24),
                            ('body_chipper', chipper(), 24), ('body_brush', brush(), 20), ('body_cutter', cutter(), 20),
                            ('body_forestry', house('orange', w=44, y=25, cabw=18, cabh=28, back=-34, front=17, cabz=3, tall=19) + cage(3, 28, 18, 28, 18), 38),
                            ('body_demolition', house('white', w=52, y=29, cabw=20, cabh=30, back=-42, front=21, cabz=5, tall=25) + cage(5, 32, 20, 30, 18), 44)):
    raw(ident, parts, (0, pivot, 0), 3 if ident in ('body_demolition', 'body_forwarder') else 2)
raw('carriage', carriage(), density=1)
raw('carriage_long', carriage(46), k=2)

raw('drill_heavy', drill(0, 0, 0, 9.6, 22, groove='frame', ring_mat='red_on', steps=8), (0, 0, 14))
raw('drill_crystal', drill(0, 0, 0, 8, 22, mat='violet', groove='frame', ring_mat='violet', steps=8), (0, 0, 13))
raw('drill_precision', drill(0, 0, 0, 4, 16, mat='cell', groove='bright', ring_mat='cell', steps=6), (0, 0, 10))
raw('blade_dozer', dozer_blade(56, 22), k=2)
raw('blade_rock', dozer_blade(56, 24, 'frame', True), k=2)
raw('blade_grader', dozer_blade(66, 11), k=2)
raw('bucket_loader', loader_bucket(42), k=2)
raw('bucket_loader_rock', loader_bucket(42, 'frame'), k=2)
raw('roller_padfoot', drum(38, 13, True), k=2)
raw('roller_vibratory', drum(40, 14, False), k=2)
raw('roller_yoke', yoke(), k=2)
for ident, b, s, w in (('arm_mini', 2.4, 1.9, 4), ('arm_standard', 3.6, 2.8, 6.4), ('arm_long', 4.8, 3.8, 5.6), ('arm_heavy', 4.2, 3.2, 9), ('arm_backhoe', 2.8, 2.2, 5)):
    raw(ident + '_boom', boom(b * 16, w, ident == 'arm_heavy'), k=2)
    raw(ident + '_stick', stick(s * 16, w * .82), k=2)
raw('arm_dragline_boom', lattice(128), k=4)
raw('arm_dragline_stick', both([box('cable', (2, 0, 0), (.9, .9, 128), 'black')]), k=4, density=1)
raw('trencher_chain', trench_chain(False), k=3)
raw('trencher_chain_on', trench_chain(True), k=3)
raw('trencher_wheel', trench_wheel(), k=2)
raw('bucket_precise', bucket(9, 11, teeth=3), (0, 0, 5.6))
raw('bucket_standard', bucket(17, 14), (0, 0, 5.6), 2)
raw('bucket_wide', bucket(30, 11, 'body', 0 or 1), (0, 0, 5.6), 2)
raw('bucket_rock', bucket(22, 17, 'body2', 5), (0, 0, 5.6), 2)
raw('bucket_dragline', bucket(26, 22, 'body2', 6), (0, 0, 5.6), 2)
raw('hammer', hammer(), (0, 0, 5.6), 2)
raw('auger', auger(), (0, 0, 5.6), 2)
raw('grapple', grapple(), (0, 0, 5.6), 2)

for ident, parts, pivot, k in (('mining_truck', mining_truck(), 40, 4), ('dumper', dumper(), 28, 3), ('mine_loader', loader_low(), 22, 3), ('hauler_low', hauler_low(), 20, 3), ('tank_truck', tank_truck(), 26, 3), ('tractor', tractor(), 26, 2),
                                ('cargo_truck', cargo_truck(), 28, 4), ('forklift', forklift(), 20, 2), ('telehandler', telehandler(), 24, 2), ('locomotive', locomotive(), 16, 2), ('wagon', wagon(), 14, 2)):
    raw('body_' + ident, parts, (0, pivot, 0), k)
raw('dump_bed', bed(40, 48, 15), (0, 8, -24), 2)
raw('dump_heap', heap(35, 43, 17), (0, 8.5, 0), 2)
raw('dump_bed_rock', bed(52, 56, 18, 36), (0, 18, -36), 3)
raw('dump_heap_rock', heap(47, 51, 22), (0, 11, 0), 3)
raw('wagon_heap', heap(16.4, 31, 14), (0, 7, 0))
raw('tank_steel', tank_drum(40, 11), k=2)
raw('tank_large', tank_drum(46, 14), k=2)
raw('fluid_pump', pump_set())
raw('hitch', tow_hook(False))
raw('hitch_heavy', tow_hook(True))
raw('mast_frame', mast_frame(34), (0, 17, 0))
raw('mast_inner', mast_inner(26), (0, 13, 0))
raw('forks', forks())
raw('arm_telescopic_boom', telescope_boom(48), k=2)
raw('arm_telescopic_stick', telescope_stick(72), k=2)
raw('container', container(), (0, 11, 0), 2)
raw('wheels_rail', rail_wheels(), (0, 3.6, 0))
raw('engine_fuel', burner())
raw('crane_carrier', crane_carrier(), (0, 16, 0), 4)
raw('body_mobile_crane', crane_house('', 22, 40, -44, 18), (0, 42, 0), 3)
raw('body_crawler_crane', crane_house('red', 27, 48, -56, 20), (0, 47, 0), 3)
raw('body_knuckle', knuckle_house(), (0, 32, 0), 2)
raw('body_manipulator', house('orange', w=40, y=23, cabw=18, cabh=27, back=-32, front=16, cabz=3, tall=17), (0, 34, 0), 2)
raw('body_winch', winch_truck(), (0, 26, 0), 3)
raw('body_lift', lift_base(), (0, 9, 0), 2)
raw('tower_section', upright(112, 26), k=3)
raw('body_tower_top', tower_top(), (0, 44, -36), 4)
raw('gantry_side', gantry_side(), (0, 70, 0), 4)
raw('gantry_front', gantry_front(), (0, 70, 16), 5)
raw('arm_crane_boom', lattice(160, 10), k=4)
raw('arm_crane_stick', ropes(224, 1.6), k=5, density=1)
raw('arm_crane_heavy_boom', lattice(224, 14), k=6)
raw('arm_crane_heavy_stick', ropes(288, 2.6), k=7, density=1)
raw('arm_jib_boom', lattice(144, 16)[:-2], k=4)
raw('arm_jib_stick', ropes(272, 2.2), k=6, density=1)
raw('arm_gantry_boom', bridge(), k=4)
raw('arm_gantry_stick', ropes(128, 2.2), k=3, density=1)
raw('crane_trolley', trolley(16))
raw('hook_light', hook(False))
raw('hook_heavy', hook(True))
raw('claw', claw(), k=2)
raw('winch_drum', winch_drum(False))
raw('winch_drum_heavy', winch_drum(True))
raw('winch_cable', [box('cable', (0, 0, 0), (.9, .9, 16), 'black')])
raw('lift_scissor', scissor(4, 9.6), k=2)
raw('lift_scissor_tall', scissor(6, 9.6), k=2)
raw('lift_deck', lift_deck(), k=2)
raw('anchor_base', anchor(), k=2)
raw('felling_head', felling_head(), k=2)
raw('felling_disc', saw_disc(12, 'y'), k=1)
raw('harvester_head', harvester_head(), (0, 0, 5.6), 2)
raw('saw_grapple', saw_grapple(), (0, 0, 5.6), 2)
raw('crusher_jaws', crusher(), (0, 0, 5.6), 2)
raw('chipper_drum', drum(38, 11, True), k=2)
raw('chipper_hood', hood(38, 11), k=2)
raw('mulcher_drum', drum(38, 7, True), k=2)
raw('mulcher_hood', hood(38, 7), k=2)
raw('blade_stacker', dozer_blade(42, 13), k=2)
raw('concrete_saw_disc', saw_disc(14, 'x', 1.2, 20))
raw('concrete_saw_guard', saw_guard(), k=2)
raw('arm_demolition_boom', boom(7 * 16, 8), k=3)
raw('arm_demolition_stick', stick(4.8 * 16, 6.4), k=2)
raw('log_bunk', log_pile())
raw('sawmill', sawmill())
raw('engine_biomass', biomass())
raw('wheels_forestry', chained(), (0, 8, 0))
raw('wheels_offroad', offroad(), (0, 7, 0))
raw('wheels_heavy', [q for x in (10.2, -10.2) for q in wheel(x, 0, 7.5, 7)], (0, 7.5, 0))
raw('tracks_rubber', rubber_tracks(False), (0, 5.5, 0))
raw('tracks_rubber_on', rubber_tracks(True), (0, 5.5, 0))
raw('tracks_heavy', heavy_tracks(False), (0, 6, 0))
raw('tracks_heavy_on', heavy_tracks(True), (0, 6, 0))

for kind in ('electric', 'diesel', 'torque', 'turbo', 'quantum'):
    raw('engine_' + kind, engine(kind))
for ident, cells, mat, case in (('lithium', 2, 'green', 'frame'), ('industrial', 3, 'yellow', 'body'), ('advanced', 4, 'cell', 'steel'), ('quantum', 5, 'violet', 'frame')):
    raw('battery_' + ident, battery(cells, mat, case))
raw('nitro_double_pair', bottles(2, 'hot', 'hot'))
raw('nitro_double', bottles(2, 'hot', 'hot', 2.4))
raw('ion_thruster_pair', thruster())
raw('ion_thruster', thruster(3.2))
for ident, kind in (('radiator', 'radiator'), ('cooling_fans', 'fans'), ('cooling_liquid', 'liquid'), ('cooling_cryo', 'cryo')):
    raw(ident, cooler(kind))
raw('fan_blades', fan_blades())
raw('crate_double', crate(0, 0, 19, 12, 12), (0, 6, 0))
for kind in ('halogen', 'led', 'projector'):
    raw('headlights_' + kind, lamps(kind, False))
    raw(f'headlights_{kind}_on', lamps(kind, True))
for state in ('', '_on', '_brake'):
    raw('taillights' + state, tail('halogen', state))
    raw('taillights_led' + state, tail('led', state))
raw('light_tower', tower(False))
raw('light_tower_on', tower(True))
raw('beacon_base', bevel('base', (0, 0, 0), (5, 2, 5), 'frame', edge=.4))
raw('beacon_lamp', tube('dome', (0, 0, 0), 3.4, 2, 'amber_on', axis='y', round=True) + [box('mirror', (0, 0, 1.3), (2.6, 2.6, 1.8), 'white')])
raw('beacon', bevel('base', (0, -2, 0), (5, 2, 5), 'frame', edge=.4) + tube('dome', (0, .8, 0), 3.4, 2, 'amber_on', axis='y', round=True))
raw('solar_roof', solar())
raw('scanner_mast', tube('mast', (0, 0, 0), 6, .8, 'steel', axis='y') + bevel('base', (0, -2.4, 0), (5, 1.2, 5), 'frame', edge=.3))
for kind in ('basic', 'industrial', 'advanced'):
    raw('scanner_' + kind, dish(kind))
raw('armor_light', side('light'))
raw('armor_heavy', side('heavy'))
raw('side_tanks', side('tanks'))
raw('side_lamps', side('lamps'))
raw('side_lamps_on', side('lamps', True))
for ident, kind in (('suspension', 'suspension'), ('bullbar', 'bullbar'), ('chassis_reinforced', 'reinforced'), ('counterweight', 'counterweight')):
    raw(ident, chassis(kind))
for kind in ('smelter', 'trash_filter', 'torch_layer', 'life_support', 'night_visor', 'lubricator'):
    raw(kind, gadget(kind))


# ------------------------------------------------------------------ infraestructura

def paver():
    """Tolva abierta delante, motor en medio y el puesto con su toldo detrás."""
    p = bevel('chassis', (0, 13, 0), (22, 8, 60), 'frame', edge=.8) + bevel('hood', (0, 24, -2), (30, 15, 20), 'body', edge=1.4) + grill_side(15.1, 24, -2, 8, 14)
    p += [box('hopper', (0, 14.6, 21), (38, 2, 22), 'steel'), box('wall', (0, 21, 10.4), (38, 14, 1.8), 'body2'), box('apron', (0, 16.4, 32), (38, 5, 1.6), 'body2')] + [box('flight', (0, 15.9, 13 + i * 4), (24, 1, 1.4), 'black') for i in range(5)]
    p += both([box('wing', (20.4, 21.4, 21), (1.8, 15, 22), 'body', r=(0, 0, -16)), box('hinge', (18.6, 15, 21), (2.4, 2.4, 20), 'frame'), box('step', (17, 14, -20), (6, 2, 14), 'steel')])
    p += [box('deck', (0, 18, -20), (34, 2, 18), 'frame'), box('seat', (0, 21.5, -20), (9, 3, 8), 'black'), box('backrest', (0, 27, -23.6), (9, 9, 1.6), 'black'), box('dash', (0, 27, -12), (24, 6, 2.6), 'body2')]
    p += both([box('pillar', (15.6, 31, z), (1.4, 26, 1.4), 'frame') for z in (-27.4, -11.4)]) + bevel('roof', (0, 44.6, -19.4), (36, 2.4, 22), 'body', edge=.7)
    return paint(p + hazard(16.4, 33.2, 18, 3) + hazard(13, -30.4, 10, 2.4) + exhaust(12, 30, 4, 9), 'orange')


def screed(w):
    """La regla que extiende y alisa: ancha como la calzada."""
    p = [box('plate', (0, 1.4, 9), (w, 2, 11), 'bright'), box('beam', (0, 6, 9), (w - 1, 7, 8), 'body2_orange'), box('walk', (0, 10, 12), (w - 2, 1.2, 8), 'steel')]
    p += both([box('end', (w / 2, 5, 7), (1.6, 10, 16), 'frame'), box('arm', (12, 7, 0), (3, 4, 14), 'frame')] + [box('post', (w / 2 - 4 - i * 14, 14, 15.4), (1, 8, 1), 'yellow') for i in range(int(w / 28))])
    p += tube('auger', (0, 4, 1.6), w - 3, 2.2, 'steel', axis='x', round=True) + [box('vane', (-w / 2 + 3 + i * 5, 4, 1.6), (1, 6, 6), 'bright', r=(i * 45, 0, 0)) for i in range(int((w - 4) / 5))]
    return p + [box('rail', (0, 18, 15.4), (w - 8, 1, 1), 'yellow')] + [box('hz', (-w / 2 + 2 + 4 * i, 6, 13.3), (4, 4, .8), 'yellow' if i % 2 else 'black') for i in range(int(w / 4))]


def bricks(x, z, y, n):
    """Un palé cargado."""
    p = [box('pallet', (x, y + 1, z), (13, 2, 13), 'wood')]
    for i in range(n):
        p += [box('brick', (x + (j % 2 - .5) * 6.3, y + 4.2 + i * 4.2, z + (j // 2 - .5) * 6.3), (6, 4, 6), 'body2_red' if (i + j) % 2 else 'body_red') for j in range(4)]
    return p + [box('strap', (x, y + 2.2 + n * 2.1, z), (12.9, n * 4.2 + .4, 1), 'black')]


def block_truck():
    p = bevel('chassis', (0, 14, 0), (20, 7, 68), 'frame', edge=.8) + cab(23, 16, 28, 27, 18, lamps=0) + bevel('nose', (0, 21, 33), (27, 10, 4.6), 'body', edge=1) + grille(0, 21, 35.5, 18, 7, 5)
    p += [box('bed', (0, 18.6, -10), (32, 2.4, 44), 'steel'), box('rack', (0, 30, 11), (32, 22, 1.6), 'body2')] + both([box('side', (16, 21, -10), (1.4, 4, 44), 'body'), box('fender', (14, 20, 22), (7, 1.6, 18), 'body')])
    p += bricks(-7.6, 2, 19.8, 3) + bricks(7.6, 2, 19.8, 2) + bricks(-7.6, -13, 19.8, 1) + bricks(7.6, -13, 19.8, 3)
    return paint(p + hazard(14, -34.4, 10, 2.4), 'white')


def layer_mast(h):
    """Un mástil con la pinza que sube y baja poniendo hiladas."""
    p = both([box('rail', (5, h / 2 + 2, 3), (2, h, 3), 'body2_orange')]) + [box('tie', (0, 4 + i * 12, 3), (9, 1.6, 2), 'frame') for i in range(int(h / 12) + 1)] + [box('base', (0, 6, 0), (16, 9, 5), 'frame')]
    y = h * .55
    p += [box('carriage', (0, y, 6), (13, 9, 3), 'body_orange'), box('head', (0, y, 10), (15, 4, 6), 'steel')] + both([box('jaw', (7.4, y - 3, 14), (1.4, 9, 9), 'bright')]) + [box('block', (0, y - 3, 14.6), (12.6, 8, 8), 'body_red')]
    return p + both(ram((3, 6, 5), (3, y - 4, 5), .9))


def layer_deck(w, front=False):
    """Un carril con su carro, que reparte el piso a lo ancho; {@code front}: por debajo de lo que pisa, para un puente."""
    y = 9 if front else 14
    p = [box('beam', (0, y, 10), (w, 4, 4), 'body_orange'), box('rail', (0, y - 2.6, 10), (w - 2, 1.2, 5), 'steel'), box('trolley', (w * .18, y - 4, 10), (9, 4, 8), 'frame')] + both([box('arm', (9, y, 3), (3, 4, 14), 'frame'), box('stop', (w / 2, y - 1, 10), (1.6, 7, 6), 'body2_orange')])
    return p + [box('brick', (w * .18, y - 7.4, 10), (8, 3, 7), 'body_red')] + [box('hz', (-w / 2 + 2 + 4 * i, y, 12.3), (4, 3, .8), 'yellow' if i % 2 else 'black') for i in range(int(w / 4))]


def pipe_run(x, y, z, L, r, mat='copper'):
    return tube('pipe', (x, y, z), L, r, mat, axis='z', round=True) + [q for e in (-1, 1) for q in tube('flange', (x, y, z + e * (L / 2 - 1)), 2, r + .8, 'steel', axis='z', round=True)]


def pipe_layer():
    """Un tractor de orugas con la pluma a un lado, el contrapeso al otro y los tubos encima."""
    p = bevel('chassis', (0, 13, 0), (22, 9, 52), 'frame', edge=.8) + bevel('hood', (0, 23, 16), (18, 12, 22), 'body', edge=1.2) + grille(0, 22, 27.3, 13, 9, 6) + cab(-4, 17, 20, 25, 18, lamps=0)
    p += bevel('weight', (-19, 21, -2), (9, 14, 22), 'body2', edge=1) + [box('rail', (-13, 20, -2), (6, 3, 14), 'frame'), box('foot', (15, 19, 0), (6, 4, 26), 'frame')]
    p += [beam(17, 20, z, 58, 0, 2.6, 2.6, 'body') for z in (-11, 11)] + [box('tie', (17, 34, 0), (2, 2, 14), 'body2'), box('sheave', (17, 57, 0), (4, 5, 5), 'steel'), box('rope', (17, 44, 0), (.8, 26, .8), 'black'), box('sling', (17, 30, 0), (5, 1.6, 2), 'yellow')]
    p += pipe_run(17, 27, 0, 46, 2.4) + [q for i in range(3) for q in pipe_run(-5 + i * 5, 23, -20, 18, 2.2)] + [box('cradle', (0, 19, -20), (20, 3, 14), 'frame')]
    return paint(p + hazard(13, -26.4, 10, 2.4), 'green')


def pipe_guide(deep):
    """Los rodillos que dejan el tubo en el suelo, o en el fondo de la zanja."""
    d = 40 if deep else 0
    p = [box('mount', (0, 4, 1), (16, 7, 5), 'body2_green'), box('boom', (0, 5, 8), (5, 4, 14), 'body_green')] + both([box('leg', (4, 2 - d / 2, 13), (1.8, 8 + d, 3), 'frame'), box('cheek', (4.6, -5 - d, 13), (1.6, 7, 9), 'steel')])
    p += [q for z in (10, 16) for q in tube('roller', (0, -8 - d, z), 9, 1.8, 'bright', axis='x', round=True)]
    return p + pipe_run(0, -3.6 - d, 14, 18, 2.4)


def pipe_plow():
    """Una cuchilla que abre, mete el tubo y vuelve a tapar."""
    p = [box('mount', (0, 4, 1), (18, 8, 6), 'body2_green'), box('beam', (0, 7, 10), (6, 5, 18), 'body_green'), box('blade', (0, -14, 14), (2.4, 38, 8), 'frame'), box('edge', (0, -14, 9.4), (1.2, 38, 2), 'bright'), box('shoe', (0, -32, 15), (4, 3, 14), 'bright')]
    p += tube('reel', (0, 20, 12), 7, 9, 'copper', axis='x', round=True) + both(tube('rim', (4.4, 20, 12), 1.4, 11, 'body2_green', axis='x', round=True) + [beam(4.6, 8, 6, 20, 12, 1.6, 2.4, 'frame')])
    return p + tube('guide', (0, -8, 19.4), 48, 1.6, 'copper', axis='y', round=True)


def laser_mast(x, z, y, h):
    p = tube('mast', (x, y + h / 2, z), h, .9, 'steel', axis='y') + bevel('eye', (x, y + h + 2, z), (4, 5, 4), 'body2', edge=.5) + [box('band', (x, y + h + 2, z), (4.3, 1.6, 4.3), 'red_on')]
    return p + [box('cap', (x, y + h + 5, z), (3, 1, 3), 'black')]


def laser_blade(w):
    """Una hoja con cajón y un receptor en cada punta."""
    p = dozer_blade(w, 13) + both(laser_mast(w / 2 - 5, 5, 11, 26) + [box('box', (w / 2 + .8, 6, 14), (1.6, 11, 14), 'frame')])
    return paint(p, 'white')


def pump_house():
    """El puesto que gira de la bomba, con la tolva detrás."""
    p = crane_house('green', 22, 40, -44, 18)
    p += [box('hopper', (0, 21, -46), (26, 2, 11), 'steel'), box('front', (0, 27, -40.6), (26, 12, 1.6), 'body2_green'), box('back', (0, 25.6, -51), (28, 9, 1.6), 'body2_green', r=(-14, 0, 0))] + both([box('side', (13.4, 26, -46), (1.6, 11, 11), 'body2_green')])
    return p + [box('mix', (0, 27.6, -46), (24, 1.4, 9), 'dull')] + [box('grid', (-10 + i * 4, 29, -46), (.9, .9, 10), 'frame') for i in range(6)]


def pump_boom(L, w, last=False):
    """La pluma con la tubería por encima."""
    p = (stick if last else boom)(L, w)
    y = w * 1.55
    p += tube('line', (w * .75, y if last else y + 2, 0), L - 4, 1.7, 'red_off', axis='z', round=True)
    return paint(p + [box('clamp', (w * .6, y * .7 + (0 if last else 2), z), (4, y * .7 + 3, 2), 'frame') for z in (-L * .36, -L * .12, L * .12, L * .36)], 'green')


def hose(wide):
    """La manguera del final, que cuelga."""
    r = 3.4 if wide else 2.4
    p = [box('elbow', (0, 0, 2), (r * 2 + 3, r * 2 + 3, 6), 'steel')] + tube('hose', (0, 0, 14), 20, r, 'rubber', axis='z', round=True) + [q for i in range(5) for q in tube('ring', (0, 0, 6 + i * 4), 1, r + .5, 'frame', axis='z', round=True)]
    return p + tube('mouth', (0, 0, 25), 3, r + 1.1, 'yellow', axis='z', round=True) + tube('drip', (0, 0, 27), 1.4, r - .2, 'dull', axis='z', round=True)


def mixer_truck():
    p = bevel('chassis', (0, 14, 0), (18, 6, 84), 'frame', edge=.8) + cab(29, 16, 30, 28, 19, lamps=0) + bevel('nose', (0, 21, 40), (28, 10, 5), 'body', edge=1) + grille(0, 21, 42.7, 18, 7, 5)
    p += tube('water', (0, 22, 14.6), 26, 4.6, 'body2', axis='x', round=True) + both([box('stand', (8, 21, 9), (3, 10, 4), 'frame'), box('stand', (10, 22, -30), (3, 16, 5), 'frame'), box('fender', (13.6, 20, -20), (7, 1.4, 34), 'body'), box('step', (14, 13, 9), (6, 2, 12), 'steel')])
    p += both([box('ladder', (13, 26, -40), (1.2, 24, 1.2), 'yellow')]) + [box('rung', (13, 17 + 5 * i, -40), (5, .8, .8), 'yellow') for i in range(5)] + exhaust(16, 30, 16.6, 16)
    return paint(p + hazard(14, -42.4, 9, 2), 'blue')


def mixer_drum(L, r):
    """El tambor, sobre el eje z: dos conos y las espiras que lo delatan al girar."""
    p, n = [], 8
    for i in range(n):
        t = (i + .5) / n
        rr = r * (.62 + .38 * min(1, t / .3) if t < .3 else 1 if t < .62 else 1 - (t - .62) * 1.35)
        p += tube('drum', (0, 0, L / 2 - t * L), L / n + .4, rr, 'white_paint' if i % 3 else 'body2_orange', axis='z', round=True)
    for i in range(22):
        t = i / 22
        rr = r * (.62 + .38 * min(1, t / .3) if t < .3 else 1 if t < .62 else 1 - (t - .62) * 1.35)
        a = t * 720
        p.append(box('fin', ((rr + .1) * math.cos(math.radians(a)), (rr + .1) * math.sin(math.radians(a)), L / 2 - t * L), (1.8, 5, L / 22 + 1.6), 'body_orange', r=(0, 0, a)))
    return p + tube('mouth', (0, 0, -L / 2 - 1.4), 3, r * .52, 'dull', axis='z', round=True)


def chute():
    """La tolva de salida y la canaleta."""
    p = [box('hopper', (0, 24, 3), (18, 9, 2), 'body2_orange', r=(16, 0, 0))] + both([box('cheek', (9, 23, 5), (1.4, 10, 8), 'body2_orange')])
    p += [box('trough', (0, 12, 13), (9, 1.4, 26), 'steel', r=(38, 0, 0))] + both([box('lip', (4.6, 13.6, 13), (1.2, 4.6, 26), 'body_orange', r=(38, 0, 0)), box('strut', (3, 8, 4), (1.6, 14, 1.6), 'frame', r=(-24, 0, 0))])
    return p + [box('slurry', (0, 13, 12.4), (7, 1, 22), 'dull', r=(38, 0, 0))]


def pile_mast(h, r, moved):
    """Un mástil con la barrena de pie; {@code moved}: media espira más arriba."""
    p = both([box('chord', (6, h / 2, 1), (2.4, h, 2.4), 'body_red')]) + [box('lace', (0, 6 + 12 * i, 1), (13, 1.8, 1.8), 'body2_red') for i in range(int(h / 12))] + [box('foot', (0, 4, 0), (20, 8, 8), 'frame'), box('crown', (0, h, 5), (15, 5, 14), 'body2_red')]
    z, top = 6 + r, h * .82
    p += bevel('motor', (0, top + 5, z), (12, 10, 11), 'body_red', edge=1) + [box('guide', (0, top + 5, 3), (17, 7, 3), 'frame')] + tube('shaft', (0, top / 2 + 1, z), top - 2, r * .3, 'steel', axis='y', round=True)
    for i in range(int(top / 2.2) - 2):
        a = i * 40 + (180 if moved else 0)
        p.append(box('flight', (r * .55 * math.cos(math.radians(a)), 4 + i * 2.2, z - r * .55 * math.sin(math.radians(a))), (r * 1.05, 1, r * .9), 'bright', r=(0, a, 0)))
    return p + [box('bit', (0, 2, z), (r * 1.3, 2, 2), 'hot', r=(0, 90 if moved else 0, 0))]


def pile_driver():
    p = house('red', w=38, y=21, cabw=17, cabh=26, back=-34, front=14, cabz=2, tall=17)
    return p + both([beam(14, 38, -20, 62, 12, 2.4, 2.4, 'body2_red')]) + [box('winch', (0, 41, -20), (24, 6, 8), 'frame')]


def big_trencher():
    """Largo y pesado: motor delante, cabina en medio y el cabezal de tiro detrás."""
    p = bevel('chassis', (0, 18, 0), (26, 12, 84), 'frame', edge=1) + bevel('hood', (0, 34, 24), (32, 20, 34), 'body', edge=1.6) + grille(0, 33, 41.4, 24, 13, 7) + grill_side(16.1, 34, 24, 11, 24, 6)
    p += cab(-6, 25, 28, 28, 22, lamps=0) + bevel('drive', (0, 30, -32), (30, 16, 18), 'body2', edge=1.4) + tube('motor', (0, 30, -32), 38, 6, 'steel', axis='x', round=True)
    p += both([box('fender', (21, 26, 0), (13, 2, 70), 'body')] + ram((9, 38, -30), (9, 26, -44), 1.5)) + handrail(25, 27, -4, -36)
    return paint(p + hazard(18, -42.6, 12, 3) + hazard(18, 42.6, 12, 3), 'red')


def big_chain(moved):
    """La espada de una zanja de cinco bloques de hondo, con cuchillas de lado a lado."""
    L, a = 104, 56
    p = both([box('bar', (7, 0, L / 2), (3, 12, L), 'frame')]) + [box('web', (0, 0, L * .3), (12, 5, L * .5), 'body2_red')] + tube('nose', (0, 0, L), 22, 8, 'steel', axis='x', round=True) + tube('heel', (0, 0, 0), 26, 9, 'body2_red', axis='x', round=True)
    n, off = 15, (L / 15 / 2 if moved else 0)
    for i in range(n):
        z = i * L / n + off
        for s in (-1, 1):
            zz = z if s < 0 else L - z
            p += [box('bar', (0, s * 8, zz), (42, 1.8, 3), 'black')] + [box('pick', (((i % 4) - 1.5) * 4 + k * 16, s * 10, zz), (2.6, 3.4, 2), 'bright') for k in (-1, 0, 1)]
    rotate_parts(p, rot(x=a), (0, 0, 0))
    return p + bevel('mount', (0, 1, -2), (30, 16, 11), 'body_red', edge=1.2)


raw('body_paver', paver(), (0, 24, 0), 2)
raw('paver_screed', screed(78), (0, 6, 0), 2)
raw('paver_screed_wide', screed(110), (0, 6, 0), 3)
raw('body_block_layer', block_truck(), (0, 26, 0), 2)
raw('layer_wall', layer_mast(50), (0, 24, 0), 2)
raw('layer_wall_tall', layer_mast(98), (0, 48, 0), 3)
raw('layer_floor', layer_deck(78), (0, 10, 0), 2)
raw('layer_bridge', layer_deck(46, True), (0, 6, 0))
raw('body_pipe_layer', pipe_layer(), (0, 32, 0), 2)
raw('pipe_guide', pipe_guide(False))
raw('pipe_guide_deep', pipe_guide(True), (0, -20, 0), 2)
raw('pipe_plow', pipe_plow(), (0, 0, 0), 2)
raw('body_laser_grader', paint(grader(), 'white') + paint(laser_mast(0, -30, 30, 26), 'white'), (0, 30, 0), 2)
raw('blade_laser', laser_blade(78), (0, 20, 0), 2)
raw('blade_laser_wide', laser_blade(110), (0, 20, 0), 3)
raw('body_concrete_pump', pump_house(), (0, 42, 0), 3)
raw('arm_pump_boom', pump_boom(8 * 16, 7), k=3)
raw('arm_pump_stick', pump_boom(7 * 16, 5.6, True), k=3)
raw('pour_hose', hose(False), (0, 0, 10))
raw('pour_hose_wide', hose(True), (0, 0, 10))
raw('body_concrete_mixer', mixer_truck(), (0, 28, 0), 2)
raw('mixer_drum', mixer_drum(46, 13), k=2)
_hot = mixer_drum(46, 13)
for _q in _hot:
    _q.mat = {'white_paint': 'frame', 'body2_orange': 'copper', 'body_orange': 'steel'}.get(_q.mat, _q.mat)
raw('asphalt_drum', _hot, k=2)
raw('mixer_drum_large', mixer_drum(50, 16), k=2)
raw('concrete_chute', chute(), (0, 14, 8))
raw('body_pile_driver', pile_driver(), (0, 38, 0), 2)
for heavy, h, r in (('', 100, 5), ('_heavy', 124, 9)):
    for on in (False, True):
        raw('pile_auger' + heavy + ('_on' if on else ''), pile_mast(h, r, on), (0, h / 2, 0), 3)
raw('body_industrial_trencher', big_trencher(), (0, 32, 0), 2)
raw('trencher_boom', big_chain(False), (0, 0, 0), 5)
raw('trencher_boom_on', big_chain(True), (0, 0, 0), 5)


# ------------------------------------------------------------------ procesamiento

def tracked_plant(color):
    """Planta sobre orugas: el módulo que procesa delante, el puesto en medio y el motor detrás."""
    p = bevel('chassis', (0, 18, 0), (26, 12, 88), 'frame', edge=1) + bevel('hood', (0, 35, -31), (32, 20, 27), 'body', edge=1.6) + grille(0, 35, -45, 22, 12, 6) + grill_side(16.1, 35, -31, 11, 20, 6)
    p += cab(-6, 25, 26, 28, 20, lamps=0) + both([box('fender', (21, 26, 0), (13, 2, 74), 'body')]) + handrail(26, 27, 34, 12) + exhaust(12, 45, -22, 8)
    p += [box('deck', (0, 24.6, 25), (28, 1.6, 38), 'steel')] + both([box('ladder', (26, 17, -40), (1.2, 18, 1.2), 'yellow'), box('ladder', (26, 17, -34), (1.2, 18, 1.2), 'yellow')] + [box('rung', (26, 11 + 4 * i, -37), (.9, .9, 6), 'yellow') for i in range(4)])
    return paint(p + hazard(18, 44.6, 12, 3) + hazard(18, -44.6, 12, 3), color)


def truck_plant(color):
    """Planta sobre camión: cabina delante y la plataforma con el módulo detrás."""
    p = bevel('chassis', (0, 14, 0), (18, 6, 84), 'frame', edge=.8) + cab(29, 16, 30, 28, 19, lamps=0) + bevel('nose', (0, 21, 40), (28, 10, 5), 'body', edge=1) + grille(0, 21, 42.7, 18, 7, 5)
    p += [box('bed', (0, 18, -13), (32, 2, 58), 'steel'), box('wall', (0, 26, 16.6), (30, 16, 1.6), 'body2')] + both([box('side', (16, 18.4, -13), (1.6, 4, 58), 'body'), box('fender', (13.6, 15.6, -20), (6, 1.4, 34), 'body2'), box('leg', (15, 9, 6), (3, 10, 3), 'bright'), box('foot', (15, 3.6, 6), (6, 1.4, 6), 'frame')])
    return paint(p + hazard(14, -42.4, 9, 2) + exhaust(16, 30, 16.6, 14), color)


def hopper(w, d, y, z, mat, h=12):
    """Una tolva abierta: cuatro paredes inclinadas."""
    p = both([box('wall', (w / 2, y, z), (1.6, h, d), mat, r=(0, 0, -18))])
    return p + [box('wall', (0, y, z + s * d / 2), (w + 3, h, 1.6), mat, r=(s * 14, 0, 0)) for s in (-1, 1)]


def gravel(w, d, y, z, seed, n=12, mats_=('rock', 'rubble', 'dull', 'copper')):
    rnd = random.Random(seed)
    return [box('stone', (rnd.uniform(-w / 2, w / 2), y + rnd.uniform(-.6, .6), z + rnd.uniform(-d / 2, d / 2)), (s, s, s), rnd.choice(mats_), r=(rnd.uniform(0, 45), rnd.uniform(0, 45), 0)) for s in [rnd.uniform(2.4, 4.6) for _ in range(n)]]


def flywheel(x, y, z, r, turn, mat='steel'):
    p = tube('rim', (x, y, z), 3, r, mat, axis='x', round=True) + tube('hub', (x, y, z), 4.4, r * .34, 'bright', axis='x', round=True)
    s = 1 if x > 0 else -1
    return p + [box('spoke', (x + s * 1.7, y, z), (.8, r * 1.7, 2), 'yellow', r=(turn + 90 * i, 0, 0)) for i in range(2)]


def jaw_module(heavy, moved):
    """Dos mandíbulas en V bajo la tolva, con sus volantes."""
    w, k = (28, 1.12) if heavy else (24, 1)
    p = both([box('cheek', (w / 2, 13, 0), (3, 26, 30), 'body2')] + [box('rib', (w / 2 + 1.8, 13, z), (1.4, 26, 2.4), 'frame') for z in (-12, 0, 12)])
    p += [box('fixed', (0, 13, 9), (w - 3, 24, 3), 'steel', r=(-14, 0, 0)), box('moving', (0, 13, -6 + (2 if moved else 0)), (w - 3, 24, 3.4), 'bright', r=(12, 0, 0))]
    p += [box('tooth', (-w / 2 + 3.4 + 3.4 * i, 13, 7.2), (1.6, 23, 1.8), 'frame', r=(-14, 0, 0)) for i in range(int((w - 4) / 3.4))]
    p += hopper(w, 24, 31, 0, 'body', 12) + gravel(w - 8, 16, 29, 1, 5, 14) + flywheel(w / 2 + 4, 20, -9, 9 * k, 22 if moved else 0) + flywheel(-w / 2 - 4, 20, -9, 9 * k, 22 if moved else 0)
    return p + ([box('plate', (0, 38, 0), (w + 6, 1.4, 3), 'hot')] if heavy else [])


def impact_module(heavy, moved):
    """Un rotor de barras dentro de una carcasa abierta por delante."""
    w = 28 if heavy else 24
    p = bevel('housing', (0, 14, -9), (w, 28, 14), 'body2_red', edge=2) + both([box('cheek', (w / 2, 13, 2), (2.6, 26, 28), 'body_red')]) + [box('roof', (0, 27, 2), (w, 3, 26), 'body2_red')]
    p += tube('rotor', (0, 12, 5), w - 4, 7.4, 'steel', axis='x', round=True)
    n = 6 if heavy else 4
    for i in range(n):
        a = i * 360 / n + (180 / n if moved else 0)
        p.append(box('bar', (0, 12 + 9 * math.cos(math.radians(a)), 5 + 9 * math.sin(math.radians(a))), (w - 5, 5, 2.6), 'bright', r=(a, 0, 0)))
    p += both(tube('motor', (w / 2 + 4, 13, -6), 6, 5, 'frame', axis='x', round=True)) + hopper(w - 2, 18, 34, 2, 'body_red', 11) + gravel(w - 9, 12, 32, 2, 8, 12)
    return p + [box('curtain', (-w / 2 + 3 + 3 * i, 20, 15), (2, 9, .8), 'black') for i in range(int((w - 4) / 3))]


def mill_module(fine, moved):
    """Dos rodillos que se tocan, bajo una tolva de polvo."""
    w, r, a = 26, (9 if fine else 7.6), (15 if moved else 0)
    p = [box('base', (0, 2.4, 0), (w + 4, 5, 34), 'frame')] + both([box('stand', (w / 2 + 1, 13, 0), (3, 20, 30), 'body2_white')])
    for z, s in ((r + .4, 1), (-r - .4, -1)):
        p += tube('roll', (0, 13, z), w - 3, r, 'steel', axis='x', round=True) + [box('groove', (0, 13 + r * math.cos(math.radians(30 * i + s * a)), z + r * math.sin(math.radians(30 * i + s * a))), (w - 4, 1.4, 1.4), 'bright' if i % 2 else 'copper', r=(30 * i + s * a, 0, 0)) for i in range(12)]
    p += hopper(w - 2, 20, 31, 0, 'body_white', 13) + both(tube('gear', (w / 2 + 3.4, 13, 0), 2.4, 6, 'copper', axis='x', round=True))
    return p + [box('dust', (0, 32, 0), (w - 5, 2, 14), 'dull')] + (both(tube('filter', (9, 42, 0), 12, 3.4, 'white_paint', axis='y', round=True)) if fine else [])


def screen_module(double, moved):
    """Cribas inclinadas sobre muelles; vibran al moverse las dos imágenes."""
    d, p = (1.3 if moved else 0), []
    for x in (-12, 12):
        for z in (-14, 14):
            p += tube('spring', (x, 7 + (z < 0) * 4, z), 9, 2, 'copper', axis='y', round=True) + [box('foot', (x, 1.4, z), (6, 3, 6), 'frame')]
    for level in range(2 if double else 1):
        y = 18 + level * 11 + d
        p += both([box('side', (14, y + 2, d), (2, 9, 40), 'body2_green', r=(8, 0, 0))]) + [box('mesh', (0, y, d), (27, 1, 39), 'black', r=(8, 0, 0))]
        p += [box('wire', (-12 + 4 * i, y + .7, d), (1, .7, 38), 'bright', r=(8, 0, 0)) for i in range(7)] + [box('cross', (0, y + .8 - (z * math.tan(math.radians(8))), z + d), (26, .6, 1), 'steel') for z in range(-16, 17, 8)]
        p += [box('bar', (0, y + 6, z), (28, 2, 2), 'frame') for z in (-15, 15)] + gravel(20, 26, y + 2.4, 0, 3 + level, 9)
    return p + tube('shaker', (0, 13, 0), 30, 3.4, 'body_green', axis='x', round=True)


def magnet_module(double, moved):
    """Un tambor imantado sobre una cinta: el hierro se pega arriba y lo demás sigue."""
    a, p = (20 if moved else 0), [box('base', (0, 3, 0), (28, 6, 38), 'frame'), box('belt', (0, 8, 0), (22, 3, 38), 'rubber')]
    for z in ((-9, 10) if double else (0,)):
        r = 8 if double else 11
        p += tube('drum', (0, 12 + r, z), 24, r, 'body2_blue', axis='x', round=True) + both(tube('cap', (12.6, 12 + r, z), 2, r + 1, 'bright', axis='x', round=True) + [box('stand', (15, 10 + r / 2, z), (3, r + 12, 7), 'body_blue')])
        for i in range(8):
            t = math.radians(45 * i + a)
            p += [box('pole', (0, 12 + r + (r - .2) * math.cos(t), z + (r - .2) * math.sin(t)), (22, 1.2, 3), 'cell' if i % 2 else 'copper', r=(45 * i + a, 0, 0))]
    rnd = random.Random(6)
    return p + [box('ore', (rnd.uniform(-9, 9), 10.4, -16 + 2.6 * i), (2.4, 2, 2.4), rnd.choice(['copper', 'rock', 'rubble', 'steel'])) for i in range(13)] + both([box('coil', (9, 14, 17), (5, 8, 5), 'copper')])


def wash_module(pure):
    """El tambor de lavado, sobre el eje z: agujeros, espiras y agua."""
    p, L, r = [], 46, 13
    skin = 'white_paint' if pure else 'body2_blue'
    for i in range(6):
        p += tube('drum', (0, 0, -L / 2 + (i + .5) * L / 6), L / 6 + .3, r, skin if i % 2 == 0 else 'steel', axis='z', round=True)
    for i in range(24):
        a = math.radians(i * 40)
        p.append(box('fin', ((r + .3) * math.cos(a), (r + .3) * math.sin(a), -L / 2 + 1.5 + i * (L - 3) / 23), (2, 5, 3), 'cell' if pure else 'body_white', r=(0, 0, i * 40)))
    return p + tube('mouth', (0, 0, L / 2 + 1), 2.4, r * .7, 'cell', axis='z', round=True) + tube('mouth', (0, 0, -L / 2 - 1), 2.4, r * .7, 'dull', axis='z', round=True)


def wash_stand(color='blue'):
    """Lo que no gira: rodillos, cuba y la tubería de riego."""
    p = [box('tub', (0, 3, 0), (30, 5, 48), 'body2_' + color), box('water', (0, 5.8, 0), (27, .8, 45), 'cell')] + both([box('roller', (11, 7, z), (4, 5, 6), 'black') for z in (-16, 16)])
    return p + tube('pipe', (14, 31, 0), 46, 1.6, 'copper', axis='z', round=True) + [box('post', (15.4, 18, z), (1.6, 26, 1.6), 'frame') for z in (-20, 20)] + [box('tap', (12, 30, z), (4, 1.4, 1.4), 'copper') for z in (-12, 0, 12)]


def rotor_module(L, r):
    """Un tambor de centrífuga tumbado: cónico y con espiral."""
    p, n = [], 7
    for i in range(n):
        rr = r * (1 if i < 4 else 1 - (i - 3) * .15)
        p += tube('bowl', (0, 0, L / 2 - (i + .5) * L / n), L / n + .3, rr, 'bright' if i % 2 else 'steel', axis='z', round=True)
    for i in range(18):
        t, a = i / 17, i * 45
        rr = r * (1 if t < .57 else 1 - (t - .5) * .9)
        p.append(box('scroll', (rr * math.cos(math.radians(a)), rr * math.sin(math.radians(a)), L / 2 - 1.4 - t * (L - 3)), (1.8, 4, 3), 'hot' if i % 3 == 0 else 'copper', r=(0, 0, a)))
    return p


def rotor_stand(twin):
    p = [box('base', (0, 2, 0), (30, 4, 50), 'frame')]
    for x in ((-8, 8) if twin else (0,)):
        w = 13 if twin else 24
        p += [box('end', (x, 11, z), (w, 18, 4), 'body2_white') for z in (-22, 22)] + tube('motor', (x, 12, -27), 7, 4.4, 'body_red', axis='z', round=True)
    return p + [box('guard', (0, 22 if twin else 27, 0), (30, 1.4, 5), 'yellow')] + both([box('rail', (15, 12, 0), (1.4, 2, 44), 'yellow')])


def furnace_module(alloy, hot):
    """Un horno con su boca al rojo; {@code hot}: la otra mitad del parpadeo."""
    fire = 'hot' if hot else 'amber_on'
    p = bevel('furnace', (0, 14, 2), (28, 26, 30), 'body2_orange', edge=2) + [box('band', (0, y, 2), (29, 2, 31), 'frame') for y in (5, 23)]
    p += both([box('window', (14.2, 14, z), (.8, 8, 7), fire) for z in (-6, 8)] + [box('bar', (14.8, 14, z + k), (.6, 8, .9), 'black') for z in (-6, 8) for k in (-2, 0, 2)]) + [box('mouth', (0, 12, -13.4), (14, 9, .8), fire), box('spout', (0, 5, -16), (8, 2, 8), 'steel'), box('melt', (0, 6.2, -16), (5, 1, 8), 'hot')]
    if alloy:
        for x in (-7.5, 7.5):
            p += tube('crucible', (x, 32, 2), 11, 6, 'steel', axis='y', round=True) + tube('melt', (x, 37.6, 2), .8, 5, fire, axis='y', round=True)
        return p + [box('arch', (0, 41, 2), (28, 2.4, 3), 'frame')] + both([box('leg', (13, 34, 2), (2.4, 14, 3), 'frame')])
    return p + tube('chimney', (7, 35, 8), 18, 4, 'frame', axis='y', round=True) + tube('cap', (7, 44.4, 8), 2, 5, 'copper', axis='y', round=True) + hopper(14, 14, 31, -3, 'body_orange', 9) + [box('coal', (0, 32, -3), (11, 1.4, 11), 'black')]


def column_module(still, lit):
    """Torres con anillos y pasarelas: una alta y otra baja, o el alambique de cobre."""
    p, skin = [box('base', (0, 2, 0), (30, 4, 48), 'frame')], 'copper' if still else 'white_paint'
    for z, r, h in ((-12, 7, 40), (8, 8.5, 24)):
        p += tube('tower', (0, 4 + h / 2, z), h, r, skin, axis='y', round=True) + [q for i in range(1, int(h / 8)) for q in tube('ring', (0, 4 + 8 * i, z), 1.4, r + .7, 'steel' if still else 'body2_green', axis='y', round=True)] + tube('dome', (0, 5 + h, z), 2.4, r * .7, 'bright', axis='y', round=True)
    p += both(tube('drum', (10.5, 10, 8), 24, 4.4, 'body2_green' if not still else 'steel', axis='z', round=True)) + tube('link', (0, 34, -2), 18, 1.5, 'copper', axis='z', round=True) + tube('down', (0, 30, 8), 8, 1.5, 'copper', axis='y', round=True)
    p += [box('gauge', (0, 18, 16.6), (4, 9, .8), 'cell'), box('walk', (0, 26, -20), (18, 1.2, 5), 'yellow')]
    return p + (tube('flare', (11, 22, -20), 36, 1.1, 'steel', axis='y', round=True) + [box('flame', (11, 42 + (1 if lit else 0), -20), (3, 5 if lit else 3.4, 3), 'hot' if lit else 'amber_on', r=(0, 45 if lit else 0, 0))] if not still else [box('coil', (0, 8 + 4 * i, 20), (14, 1.6, 6), 'copper') for i in range(4)])


def sorter_module(wide, moved):
    """Una cinta con pórticos que miran lo que pasa y cajones de colores a los lados."""
    p, off = [box('base', (0, 3, 0), (22, 6, 50), 'frame'), box('belt', (0, 8, 0), (14, 3, 50), 'rubber')], (2.5 if moved else 0)
    p += [box('cleat', (0, 9.8, -23 + 5 * i + off), (13, .6, 1), 'dull') for i in range(10 if not moved else 9)]
    for i, m in enumerate(('body_red', 'body_blue', 'body_green', 'body')):
        z = -18 + 12 * i
        p += both(bevel('bin', (12.4, 9, z), (8, 9, 10), m, edge=.6) + [box('dark', (12.4, 13.6, z), (6, .6, 8), 'black')])
    for z in ((-12, 0, 12) if wide else (0,)):
        p += both([box('leg', (8, 18, z), (1.6, 18, 3), 'white_paint')]) + [box('gantry', (0, 28, z), (18, 5, 7), 'white_paint'), box('eye', (0, 25.2, z), (9, .8, 3), 'cell'), box('beam', (0, 17, z), (.8, 15, .8), 'red_on')]
    return p + [box('item', (-3 + 6 * (i % 2), 11.6, -19 + 9 * i + off), (4, 4, 4), m) for i, m in enumerate(('copper', 'rock', 'wood', 'steel', 'cell'))]


def conveyor(fast, moved):
    """La cinta de salida: sale del vehículo hacia +z y sube."""
    w, L, a, p = (15 if fast else 10), 27, 24, []
    at = lambda t, up=0: (-7 + t * L * math.sin(math.radians(a)) + up, t * L * math.cos(math.radians(a)))
    y, z = at(.5)
    p += [box('belt', (0, y, z), (w, 2, L), 'rubber', r=(-a, 0, 0))] + both([box('rail', (w / 2 + .8, y + .6, z), (1.4, 4, L), 'body', r=(-a, 0, 0)), box('strut', (w / 2 - 1, -7, 8), (1.6, 14, 1.6), 'frame', r=(52, 0, 0))])
    for i in range(6):
        cy, cz = at((i + (.5 if moved else 0) + .3) / 6.6, 1.4)
        p.append(box('cleat', (0, cy, cz), (w - 1, 1, 1), 'dull', r=(-a, 0, 0)))
    for t in (0, 1):
        y, z = at(t)
        p += tube('roll', (0, y, z), w + 1, 2, 'steel', axis='x', round=True)
    return p + [box('ore', (w * .2 * (1 if i % 2 else -1), at(.2 + .22 * i, 2.8)[0], at(.2 + .22 * i)[1]), (3, 2.6, 3), m, r=(-a, 20 * i, 0)) for i, m in enumerate(('copper', 'rock', 'steel', 'rubble'))] + (both([box('lamp', (w / 2 + 1.7, at(.8)[0] + 1, at(.8)[1]), (.6, 2, 5), 'cell')]) if fast else [])


def feed_belt(fast, moved):
    """La cinta de entrada: baja desde la máquina hasta una pala a ras de suelo."""
    w, L, a = (16 if fast else 11), 17, 28
    y, z = -L / 2 * math.sin(math.radians(a)), L / 2 * math.cos(math.radians(a))
    p = [box('belt', (0, y, z), (w, 2, L), 'rubber', r=(a, 0, 0))] + both([box('rail', (w / 2 + .7, y + .6, z), (1.2, 4, L), 'body2', r=(a, 0, 0))])
    p += tube('roll', (0, 0, 0), w + 1, 2, 'steel', axis='x', round=True) + tube('roll', (0, 2 * y, 2 * z), w + 1, 2, 'steel', axis='x', round=True) + [box('scoop', (0, 2 * y - 1, 2 * z + 2), (w + 3, 1.2, 4), 'bright')]
    return p + [box('cleat', (0, (.2 + .25 * i + (.12 if moved else 0)) * 2 * y + 1.4, (.2 + .25 * i + (.12 if moved else 0)) * 2 * z + .6), (w - 1, 1, 1), 'cell' if fast else 'dull', r=(a, 0, 0)) for i in range(3)]


for ident, color in (('jaw_crusher', 'yellow'), ('impact_crusher', 'red'), ('industrial_mill', 'white'), ('vibrating_screen', 'green'), ('magnetic_separator', 'blue')):
    raw('body_' + ident, tracked_plant(color) if color != 'yellow' else [q for q in tracked_plant('x') if not setattr(q, 'mat', q.mat.replace('_x', ''))], (0, 32, 0), 2)
for ident, color in (('mobile_washer', 'blue'), ('centrifugal_separator', 'white'), ('mobile_smelter', 'orange'), ('refining_plant', 'green'), ('sorting_plant', 'yellow')):
    raw('body_' + ident, truck_plant(color) if color != 'yellow' else [q for q in truck_plant('x') if not setattr(q, 'mat', q.mat.replace('_x', ''))], (0, 28, 0), 2)
for on in (False, True):
    tail = '_on' if on else ''
    for ident, make in (('jaw_plates', jaw_module), ('impact_rotor', impact_module)):
        raw(ident + tail, make(False, on), k=2)
        raw(ident + '_heavy' + tail, make(True, on), k=2)
    raw('mill_rollers' + tail, mill_module(False, on), k=2)
    raw('mill_rollers_fine' + tail, mill_module(True, on), k=2)
    for ident, make in (('screen_deck', screen_module), ('magnet_drum', magnet_module)):
        raw(ident + tail, make(False, on), k=2)
        raw(ident + '_double' + tail, make(True, on), k=2)
    raw('smelter_furnace' + tail, furnace_module(False, on), k=2)
    raw('smelter_alloy' + tail, furnace_module(True, on), k=2)
    raw('refinery_column' + tail, column_module(False, on), k=2)
    raw('sorter_belt' + tail, sorter_module(False, on), k=2)
    raw('sorter_belt_wide' + tail, sorter_module(True, on), k=2)
    for fast in ('', '_fast'):
        raw('conveyor_out' + fast + tail, conveyor(bool(fast), on), (0, 0, 10))
        raw('conveyor_feed' + fast + tail, feed_belt(bool(fast), on))
raw('distiller_column', column_module(True, False), k=2)
raw('wash_drum', wash_module(False), k=2)
raw('wash_drum_pure', wash_module(True), k=2)
raw('wash_stand', wash_stand(), k=2)
raw('centrifuge_rotor', rotor_module(40, 11), k=2)
raw('centrifuge_rotor_small', rotor_module(40, 6.6), k=2)
raw('centrifuge_stand', rotor_stand(False), k=2)
raw('centrifuge_stand_twin', rotor_stand(True), k=2)


# ------------------------------------------------------------------ máquinas enteras, montadas con sus YAML

def arm_pose(work, k, cable, foot=0):
    b, s = work['boom'] * k, work['stick'] * k
    if work.get('shape') == 'mast':
        return 0, 0, 0, .05, 0, .1, 1
    if work.get('shape') == 'telescopic':
        r, h = b + .1, .5 - foot
        a, d = math.atan2(h, r), max(b + .1, math.hypot(r, h))
        return a, a, b * math.cos(a), b * math.sin(a), d * math.cos(a), d * math.sin(a), (d - b) / s
    if work.get('shape') == 'crane':
        return math.radians(60), -math.pi / 2, .5 * b, .866 * b, .5 * b, .866 * b - 1.5, 1.5 / s
    if work.get('shape') in ('jib', 'gantry'):
        r = .5 * b if work['shape'] == 'jib' else 0
        return 0, -math.pi / 2, r, 0, r, -1.5, 1.5 / s
    r, h = .6 * b + .25 * s, 0 if cable else .15 * b
    if cable:
        a = math.radians(42)
        er, eh = b * math.cos(a), b * math.sin(a)
        return a, math.atan2(h - eh, r - er), er, eh, r, h, math.hypot(r - er, h - eh) / s
    d = math.hypot(r, h)
    a = math.atan2(h, r) + math.acos(max(-1, min(1, (b * b + d * d - s * s) / (2 * b * d))))
    er, eh = b * math.cos(a), b * math.sin(a)
    return a, math.atan2(h - eh, r - er), er, eh, r, h, 1


def assemble(vehicle, modules, extra=None):
    """Las piezas de un vehículo con sus módulos de serie (y los de {@code extra}), en unidades reales: lo mismo que hace VehicleBody."""
    out = []
    fitted = {**vehicle['default-modules'], **(extra or {})}
    arm = next((s for s in ('front', 'rear') if s in fitted and modules[fitted[s]].get('work', {}).get('type') == 'arm'), None)
    pose = None
    if arm:
        work = modules[fitted[arm]]['work']
        pose = arm_pose(work, vehicle['slots'][arm].get('scale', 1), work.get('cable'), vehicle['slots'][arm]['at'][1])
    level = modules[fitted.get('tool')]['work'].get('lift') if fitted.get('tool') else False

    def put(part, at, k, yaw=0, axle=0, joint=None):
        ident = part['model'].split(':')[1]
        parts, export, _ = RAW[ident]
        parts = copy.deepcopy(parts)
        for q in copy.deepcopy(RAW[ident + '_paint'][0]) if ident + '_paint' in RAW else ():
            q.mat = 'shell' + vehicle.get('paint', '')
            parts.append(q)
        offset = [v * k * 16 for v in part.get('at', (0, 0, 0))]
        scale_parts(parts, k * part.get('scale', 1) / export, (0, 0, 0))
        move_parts(parts, offset)
        if joint:
            angle, y, z, stretch = joint
            if stretch != 1:
                for q in parts:
                    q.frm[2], q.to[2], q.origin[2] = (v * stretch for v in (q.frm[2], q.to[2], q.origin[2]))
            rotate_parts(parts, rot(x=-math.degrees(angle)), (0, 0, 0))
            move_parts(parts, (0, y * 16, z * 16))
        if yaw:
            rotate_parts(parts, rot(y=-yaw), (0, 0, 0))
        out.extend(move_parts(parts, (at[0] * 16, at[1] * 16, (at[2] + axle) * 16)))

    for part in vehicle['body']:
        put({**part, 'at': (0, 0, 0)}, part['at'], 1)
    for slot, module in fitted.items():
        s = vehicle['slots'][slot]
        for part in modules[module].get('parts') or ():
            k, spin = s.get('scale', 1), part.get('spin')
            if spin == 'cable':  # recogido no se ve
                continue
            if spin in ('boom', 'stick', 'bucket', 'trolley') and pose:
                a = vehicle['slots'][arm]
                joint = {'trolley': (0, pose[3], pose[2], 1), 'boom': (pose[0], 0, 0, 1), 'stick': (pose[1], pose[3], pose[2], pose[6]), 'bucket': (0 if level else pose[1] - .9, pose[5], pose[4], 1)}[spin]
                put(part, a['at'], k, a.get('yaw', 0), joint=joint)
            else:
                for axle in (s.get('axles') or [0]) if spin == 'wheel' else [0]:
                    put(part, s['at'], k, s.get('yaw', 0), axle)
    return out
