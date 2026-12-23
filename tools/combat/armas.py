"""Modelos de las armas propias de RPGRoll-Combat, dentro del pack del jar (namespace rpgroll_combat).

Los pinta la skill minecraft-models. Cada arma se dibuja de pie, con la punta hacia +y y el filo hacia -x, y su id es el
de weapons/*.yml. Arcos, ballesta y escudos usan las poses del juego y cambian de modelo al usarse. Desde la raíz del repo:

    python tools/combat/armas.py <skill minecraft-models>/scripts [carpeta para las vistas previas [arma...]]
"""
import copy
import json
import re
import sys
import zlib
from pathlib import Path

sys.path.insert(0, sys.argv[1])

from mcmodel import *
from mcmodel.model import HANDS, _hand_offset
from mcmodel.paint import png_bytes

NS = 'rpgroll_combat'
ROOT = Path(__file__).resolve().parents[2]
RESOURCES = ROOT / 'combat' / 'src' / 'main' / 'resources'
OUT = RESOURCES / 'resourcepack' / 'assets' / NS

# ---------------------------------------------------------------- materiales

IRON = {
    'steel': material('metal', ramp('#2b303b', '#8a94a6', '#f2f6ff')),
    'edge': material('metal', ramp('#8492a8', '#dbe4f1', '#ffffff'), flat=True),
    'dark': material('metal', ramp('#14171e', '#434b59', '#8b97aa')),
    'grip': material('grip', ramp('#21120a', '#6d4327')),
    'wood': material('wood', ramp('#33200f', '#8a5f38')),
    'trim': material('trim', ramp('#3a2a12', '#a88246', '#f0dba0')),
    'cloth': material('cloth', ramp('#3c0d12', '#a3272c')),
    'string': material('flat', ramp('#9aa0a8', '#f4f4ee'), tone=6),
}


def special(**changes):
    return {**IRON, **changes}


IGNEOUS = special(
    steel=material('cracked', ramp('#180d0c', '#4a2a24', '#7d4a3c'), energy=ramp('#7a1400', '#ff6a12', '#ffe08a'), every=38, glow=7),
    edge=material('energy', ramp('#8a1c00', '#ff7a1c', '#fff0a8'), glow=13),
    trim=material('trim', ramp('#2a0e08', '#8a3418', '#ffb060')), grip=material('grip', ramp('#120a0a', '#4a2620')))
WIND = special(
    steel=material('metal', ramp('#3c6a66', '#a6ded0', '#f6fffb')), edge=material('energy', ramp('#62c4b0', '#c4fff0', '#ffffff'), glow=9),
    trim=material('trim', ramp('#1c4a48', '#5cb0a0', '#e0fff4')), grip=material('grip', ramp('#173c40', '#4c8f8c')),
    cloth=material('cloth', ramp('#3f8f88', '#d6fff2')))
SPECTRAL = special(
    steel=material('bone', ramp('#4c4a40', '#c9c3a8', '#fffbe6')), edge=material('energy', ramp('#0c5a4a', '#38e0b0', '#dcfff0'), glow=12),
    wood=material('bone', ramp('#241f2a', '#5c5266', '#978aa4')), trim=material('trim', ramp('#123a34', '#2f9a80', '#b4ffe4')),
    cloth=material('cloth', ramp('#0e2a2a', '#2a6a60'), torn=True))
SEISMIC = special(
    steel=material('rune', ramp('#2a2620', '#746a5c', '#b0a48e'), energy=ramp('#6a3a00', '#f0a020', '#fff0a0'), glow=5),
    edge=material('energy', ramp('#8a4a00', '#ffb02a', '#fff4b8'), glow=11), dark=material('plate', ramp('#1c1a18', '#4c463e', '#8a8070')),
    trim=material('trim', ramp('#4a2c08', '#c88a2a', '#ffe8a0')), wood=material('wood', ramp('#231811', '#5a4030')))
GLACIAL = special(
    steel=material('crystal', ramp('#1c4a78', '#6cc0ee', '#f0fcff'), glow=6), edge=material('energy', ramp('#4aa0dc', '#b8ecff', '#ffffff'), glow=10),
    wood=material('wood', ramp('#24384a', '#6a8ca4')), trim=material('trim', ramp('#24506e', '#7cc4e4', '#f0fcff')),
    cloth=material('cloth', ramp('#2a5a80', '#c4ecff')), grip=material('grip', ramp('#16283a', '#466a86')))
SHADOW = special(
    steel=material('metal', ramp('#07060c', '#2a2438', '#6a5c88')), edge=material('energy', ramp('#2c0a58', '#9438e8', '#e8c0ff'), glow=11),
    trim=material('trim', ramp('#120a20', '#4c2c78', '#b48ae8')), grip=material('grip', ramp('#0a0810', '#2c2438')),
    dark=material('gem', ramp('#2c0a58', '#a044f0', '#f0d0ff'), pulse=True, glow=10))
VOID = special(
    steel=material('crystal', ramp('#07020f', '#2a1050', '#7030b0')), edge=material('energy', ramp('#4a0a90', '#c050ff', '#ffe0ff'), glow=13),
    trim=material('trim', ramp('#100818', '#3a2458', '#9868d8')), grip=material('grip', ramp('#08060c', '#241a34')),
    dark=material('orb', ramp('#1c0440', '#9030f0', '#ffd8ff'), glow=15))
GUARDIAN = special(
    steel=material('scales', ramp('#123c3c', '#3f8f82', '#a8e4cc')), edge=material('metal', ramp('#a04a18', '#f09038', '#ffe0a8'), flat=True),
    dark=material('eye', ramp('#1a0a10', '#c83048', '#fff0e0'), glow=9), wood=material('wood', ramp('#143436', '#3c7a74')),
    trim=material('trim', ramp('#134444', '#58a898', '#d4fff0')), grip=material('grip', ramp('#10282c', '#366a6c')))
STORM = special(
    wood=material('metal', ramp('#141c3c', '#40559c', '#b0c4ff')), string=material('energy', ramp('#3a80e8', '#c0ecff', '#ffffff'), glow=14),
    steel=material('crystal', ramp('#1c2c78', '#5890f8', '#e8f6ff'), glow=8), edge=material('energy', ramp('#e8b010', '#fff080', '#ffffff'), glow=13),
    trim=material('trim', ramp('#5a3a08', '#e0b030', '#fff4b0')), grip=material('grip', ramp('#0e1226', '#323e6c')))
ANCESTRAL = special(
    steel=material('rune', ramp('#3c3420', '#8c7a4c', '#d8c890'), energy=ramp('#7a5a00', '#ffd84a', '#fffbd0'), glow=5),
    trim=material('trim', ramp('#5a3a08', '#dca830', '#fff4b0')), dark=material('gem', ramp('#0a4a3a', '#2ed0a0', '#dcfff0'), pulse=True, glow=11),
    wood=material('wood', ramp('#2c1c10', '#75502c')), edge=material('metal', ramp('#a07820', '#f4d878', '#fffbe0'), flat=True))

# ---------------------------------------------------------------- armas cuerpo a cuerpo


def hilt(grip, guard, thick=0.8, guard_h=1.3, pommel=2.0):
    """Pomo, puño y cruz; la hoja empieza en grip + 2,6."""
    y = grip + 2.1
    return [*bevel('pommel', (8, 0.9, 8), (pommel, 1.8, pommel), 'trim', edge=0.4),
            *tube('grip', (8, 1.7 + grip / 2, 8), grip + 0.4, thick, 'grip', axis='y'),
            box('guard', (8, y, 8), (guard, guard_h, 1.9), 'trim'),
            *[box('guard_end', (8 + s * guard / 2, y, 8), (1.2, guard_h + 0.7, 2.3), 'trim') for s in (-1, 1)]]


def straight(grip, guard, length, width, depth=1.2, taper=0.6, **hilt_args):
    y = grip + 2.6
    return [*hilt(grip, guard, **hilt_args),
            *blade('blade', (8, y), (8, y + length), width, depth, 'steel', 'edge', segments=3, taper=taper),
            box('fuller', (8, y + length * 0.36, 8), (width * 0.24, length * 0.6, depth + 0.2), 'dark')]


def curved(points, widths, depth, back='steel'):
    """Hoja de un solo filo: el lomo y, por el lado de -x, el filo."""
    edge = [(x - (widths[0] + (widths[1] - widths[0]) * i / (len(points) - 1)) / 2, y) for i, (x, y) in enumerate(points)]
    return [*curve('blade', points, widths, depth, back, overlap=0.5), *curve('edge', edge, [0.7, 0.5], depth * 0.45, 'edge', overlap=0.4)]


def katana():
    y, bend = 9.6, [(8 + 2.6 * t * t, 9.6 + 21 * t) for t in (0, 0.2, 0.4, 0.6, 0.8, 1)]
    return [box('cap', (8, 0.5, 8), (1.8, 1, 1.5), 'trim'), *tube('grip', (8, 4.7, 8), 8, 0.8, 'grip', axis='y'),
            *[box('wrap', (8, 2 + k * 1.8, 8), (1.75, 0.6, 1.75), 'cloth') for k in range(4)],
            *tube('tsuba', (8, y - 0.6, 8), 0.7, 2.1, 'trim', axis='y'), box('habaki', (8, y + 0.5, 8), (2, 1.4, 1.1), 'trim'),
            *curved(bend, [1.9, 1.5], 0.9), box('tip', (10.55, 30.9, 8), (1.1, 1.1, 0.6), 'edge', r=(0, 0, 30))]


def saber():
    bend = [(8 + 4.2 * t ** 2.2, 7.4 + 17 * t) for t in (0, 0.25, 0.5, 0.75, 1)]
    return [*hilt(4.4, 5), *curve('bow', [(5.6, 6.4), (4.6, 4.4), (5, 2), (7.4, 0.7)], [0.9, 0.9], 1.1, 'trim'),
            *curved(bend, [2.4, 1.7], 0.9), box('tip', (12.4, 24.7, 8), (1.2, 1.2, 0.6), 'edge', r=(0, 0, 25))]


def rapier():
    return [*hilt(5, 8, thick=0.7, guard_h=0.7), *ring('cup', (8, 7.9, 8), 1.9, 8, (0.6, 1.6, 1.5), 'steel'),
            *curve('bow', [(4.6, 7), (4.2, 4.4), (5, 1.8), (7.4, 0.8)], [0.6, 0.6], 0.7, 'trim'),
            *blade('blade', (8, 7.6), (8, 29), 1.3, 0.9, 'steel', 'edge', segments=2, taper=0.55)]


def shaft(length, thick=0.8, cap=True):
    parts = [*tube('shaft', (8, length / 2, 8), length, thick, 'wood', axis='y')]
    return parts + ([box('butt', (8, 0.7, 8), (2.1, 1.8, 2.1), 'dark')] if cap else [])


def wraps(y0, y1, thick=1.0):
    return tube('grip', (8, (y0 + y1) / 2, 8), y1 - y0, thick, 'grip', axis='y')


def spear():
    return [*shaft(30), *wraps(12, 18), *bevel('socket', (8, 30, 8), (2.4, 3, 2.4), 'dark', edge=0.4),
            box('tassel', (8, 27.9, 8), (2.6, 1.6, 2.6), 'cloth'), *[box('tail', (8 + s * 1.2, 26.3, 8), (0.8, 2.6, 0.8), 'cloth') for s in (-1, 1)],
            box('neck', (8, 32, 8), (1.6, 2, 1.4), 'steel'), *blade('head', (8, 32.4), (8, 41), 3.6, 1.3, 'steel', 'edge', segments=3, taper=0.5),
            *[bar('wing', (8 + s * 1, 31.6), (8 + s * 2.8, 33.4), 1.1, 1, 'steel') for s in (-1, 1)]]


def axe_bit(y, reach, half, depth):
    """Hacha hacia -x: cuerpo que se abre y filo en media luna."""
    x = 8 - reach
    return [box('cheek', (7, y, 8), (3, half * 0.9, depth + 0.7), 'dark'),
            box('bit', (8 - reach * 0.45, y, 8), (reach * 0.5, half * 1.15, depth), 'steel'),
            box('bit_wide', (8 - reach * 0.72, y, 8), (reach * 0.32, half * 1.65, depth * 0.85), 'steel'),
            *curve('edge', [(x + 2, y + half + 0.4), (x + 0.4, y + half * 0.5), (x, y), (x + 0.4, y - half * 0.5), (x + 2, y - half - 0.4)],
                   [1.5, 1.5], depth * 0.5, 'edge')]


def halberd():
    return [*shaft(31), *wraps(11, 18), *bevel('socket', (8, 30, 8), (2.6, 7, 2.6), 'dark', edge=0.4), *axe_bit(30, 7.6, 4.2, 1.4),
            *curve('hook', [(9, 31), (11.6, 30.6), (13.4, 28.6)], [2.2, 0.9], 1.1, 'steel'),
            *blade('spike', (8, 33), (8, 42), 2.2, 1.2, 'steel', 'edge', segments=2, taper=0.45)]


def scythe():
    arc_points = [(9.4, 33.2), (5.5, 34.3), (1.2, 33.8), (-3, 31.6), (-6.2, 28.2), (-7.8, 24.2)]
    under = [(x + 0.35 * i * 0.3, y - 1.75 + 0.22 * i) for i, (x, y) in enumerate(arc_points)]
    return [*shaft(33), *wraps(9, 13), *wraps(18, 22), *bevel('socket', (8, 32.6, 8), (3, 4.4, 2.6), 'dark', edge=0.4),
            box('peg', (10.4, 18, 8), (3.4, 1.1, 1.1), 'wood'), box('rag', (9.3, 29.4, 8), (0.9, 4, 2), 'cloth'),
            *curve('blade', arc_points, [3.6, 1], 1.1, 'steel', overlap=0.7), *curve('edge', under, [0.8, 0.6], 0.5, 'edge', overlap=0.6)]


def sickle():
    points = arc((6.6, 13.4), 5.6, -38, 176, 8)
    inner = arc((6.6, 13.4), 4.5, -34, 172, 8)
    return [box('cap', (8, 0.6, 8), (2, 1.2, 2), 'trim'), *tube('grip', (8, 4, 8), 6.4, 0.85, 'grip', axis='y'),
            box('collar', (8.6, 7.6, 8), (2.4, 1.4, 2.1), 'trim'), bar('neck', (8.4, 7.8), (11, 10.4), 1.6, 1.2, 'steel', overlap=0.8),
            *curve('blade', points, [2.1, 0.8], 1, 'steel', overlap=0.6), *curve('edge', inner, [0.6, 0.5], 0.45, 'edge', overlap=0.5)]


def mace():
    flanges = [box('flange', (8, 15.4, 8), (6.6, 6, 0.9), 'steel', r=(0, a, 0)) for a in (0, 45, 90, 135)]
    return [box('pommel', (8, 0.8, 8), (2.2, 1.6, 2.2), 'trim'), *tube('shaft', (8, 7.6, 8), 13, 0.8, 'wood', axis='y'), *wraps(1.4, 6.4),
            box('collar', (8, 11.6, 8), (2.8, 1.2, 2.8), 'trim'), *tube('core', (8, 15.4, 8), 6.6, 1.9, 'dark', axis='y'), *flanges,
            box('crown', (8, 19, 8), (2.4, 1, 2.4), 'trim'), box('point', (8, 20.1, 8), (1.2, 1.8, 1.2), 'edge')]


def guardian_mace():
    """Un guardián por cabeza: escamas, púas naranjas y su ojo."""
    c = (8, 15.6, 8)
    thorns = [box('thorn', (8 + x * 4.1, c[1] + y * 4.1, 8 + z * 4.1), (1 + abs(x) * 2.4, 1 + abs(y) * 2.4, 1 + abs(z) * 2.4), 'edge')
              for x, y, z in ((1, 0, 0), (-1, 0, 0), (0, 1, 0))]
    corners = [box('barb', (8 + x * 3, c[1] + y * 3, 8), (1, 3.2, 1), 'edge', r=(0, 0, -45 * x * y)) for x in (1, -1) for y in (1, -1)]
    return [box('pommel', (8, 0.8, 8), (2.2, 1.6, 2.2), 'trim'), *tube('shaft', (8, 7, 8), 11, 0.8, 'wood', axis='y'), *wraps(1.4, 6.4),
            box('collar', (8, 11.2, 8), (3.2, 1.2, 3.2), 'trim'), *bevel('body', c, (6.4, 6.4, 6.4), 'steel', edge=0.8), *thorns, *corners,
            *[box('eye', (8, c[1], 8 + s * 3.3), (2.8, 2.8, 0.5), 'dark') for s in (1, -1)]]


def warhammer():
    y = 23.6
    return [*shaft(21), *wraps(2, 9), *wraps(13, 16, 0.95), *bevel('head', (8, y, 8), (9.4, 5.6, 5.6), 'steel', edge=0.7),
            *[box('band', (8 + s * 3, y, 8), (1.2, 6.2, 6.2), 'trim') for s in (-1, 1)],
            *[box('face', (8 + s * 5.2, y, 8), (1.6, 6.4, 6.4), 'dark') for s in (-1, 1)],
            box('socket', (8, y - 3.4, 8), (2.8, 1.8, 2.8), 'dark'), box('top', (8, y + 3.4, 8), (2.4, 1.6, 2.4), 'edge')]


def battle_axe():
    return [box('butt', (8, 0.7, 8), (2.1, 1.6, 2.1), 'dark'), *tube('shaft', (8, 9, 8), 18, 0.85, 'wood', axis='y'), *wraps(1.6, 6.6),
            box('socket', (8, 15.4, 8), (2.6, 6, 2.5), 'dark'), *axe_bit(15.4, 7.6, 4.8, 1.5),
            bar('back', (9.2, 15.6), (12.2, 16.2), 1.9, 1.2, 'steel'), box('cap', (8, 18.7, 8), (1.8, 1.2, 1.8), 'trim')]


def fist(plated=True):
    """Guantelete de pie: el puño arriba, el antebrazo abajo. Envuelve la mano (4 × 4)."""
    parts = [*bevel('cuff', (8, 3.4, 8), (6, 5.4, 6), 'steel', edge=0.5), box('rim', (8, 0.8, 8), (6.8, 1.1, 6.8), 'trim'),
             box('strap', (8, 4.6, 8), (6.4, 1, 6.4), 'grip'), *bevel('hand', (8, 8.6, 8), (5.6, 5.2, 5.6), 'dark', edge=0.5),
             box('thumb', (5, 8, 9.4), (1.4, 3, 2), 'dark')]
    if plated:
        parts += [box('plate', (8, 8.8, 5), (5, 4.4, 0.9), 'steel')]
        parts += [box('knuckle', (8 + x, 11.4, 6.6), (1.1, 1.3, 2.2), 'edge') for x in (-2, -0.7, 0.7, 2)]
    return parts


def claws():
    parts = fist(False) + [box('plate', (8, 9, 4.8), (5.4, 4.6, 1.1), 'steel')]
    for x in (-2, 0, 2):
        parts += [box('root', (8 + x, 11, 4.6), (1, 2.2, 1.3), 'dark'), box('claw', (8 + x, 14.6, 4.6), (0.8, 6, 1.4), 'steel'),
                  box('claw_tip', (8 + x, 18.6, 5), (0.6, 3, 0.9), 'edge')]
    return parts


def staff():
    return [*shaft(38, 0.95, cap=False), *wraps(15, 23, 1.15), *[box('ring', (8, y, 8), (2.5, 0.8, 2.5), 'trim') for y in (5.6, 14.6, 23.4, 32.4)],
            *[x for y in (2.4, 35.6) for x in bevel('ferrule', (8, y, 8), (2.7, 5, 2.7), 'steel', edge=0.4)]]


def whip():
    big, small = arc((8, 13), 5.6, -80, 265, 16), arc((8.4, 12.6), 3.9, 250, -60, 12)
    return [box('cap', (8, 0.6, 8), (2, 1.2, 2), 'trim'), *tube('grip', (8, 3.8, 8), 6, 0.95, 'grip', axis='y'),
            box('collar', (8, 7.1, 8), (2.3, 1, 2.3), 'trim'), *curve('lash', big, [1.4, 1.1], 1.3, 'wood', z=7.5),
            *curve('lash2', small, [1.1, 0.8], 1, 'grip', z=8.6), *curve('tail', [(10, 9), (12, 6.6), (12.6, 3.6)], [0.8, 0.5], 0.7, 'wood', z=8.8),
            box('barb', (12.7, 2.6, 8.8), (1, 1.8, 1), 'edge')]


def chakram():
    c = (8, 8)
    spurs = [bar('spur', *[(8 + r * x, 8 + r * y) for r in (6.6, 8.6)], 1.5, 0.6, 'edge')
             for x, y in ((0.71, 0.71), (-0.71, 0.71), (0.71, -0.71), (-0.71, -0.71))]
    return [*curve('ring', arc(c, 5.7, 0, 360, 16), [1.9, 1.9], 1, 'steel', overlap=0.5),
            *curve('edge', arc(c, 6.9, 0, 360, 16), [0.8, 0.8], 0.45, 'edge', overlap=0.5),
            *curve('grip', arc(c, 5.7, 200, 250, 3), [2.3, 2.3], 1.5, 'grip'), *spurs]


# ---------------------------------------------------------------- escudos, alrededor del origen y de cara a +z, como el del juego

def shield_back():
    return [box('handle', (0, 0, -1.6), (1.8, 6, 2), 'grip'), *[box('arm', (0, y, -0.3), (2.2, 1.4, 2.4), 'dark') for y in (-3, 3)]]


def light_shield():
    return shield_back() + [box('board', (0, y, 1.3), (2 * (7.9 ** 2 - (abs(y) + 0.5) ** 2) ** 0.5, 1.04, 1), 'wood') for y in range(-7, 8)] + [
        *curve('rim', [(x, y) for x, y in arc((0, 0), 7.6, 0, 360, 16)], [1.4, 1.4], 1.6, 'steel', z=1.4, overlap=0.5),
        box('band', (0, 0, 1.9), (13.6, 1.4, 0.6), 'dark'), box('band_v', (0, 0, 1.9), (1.4, 13.6, 0.6), 'dark'),
        *bevel('boss', (0, 0, 2.6), (4.6, 4.6, 2.2), 'steel', edge=0.9), box('stud', (0, 0, 3.9), (1.6, 1.6, 0.8), 'trim')]


def heavy_shield():
    w, h = 14, 25
    return shield_back() + [
        box('board', (0, 0.6, 1.3), (w - 1, h - 2, 1.2), 'steel'), box('point', (0, -11.4, 1.3), (8.6, 8.6, 1.1), 'steel', r=(0, 0, 45)),
        *[box('side', (s * w / 2, 0.8, 1.5), (1.5, h - 1.6, 1.9), 'dark') for s in (-1, 1)], box('top', (0, h / 2, 1.5), (w + 1.5, 1.6, 1.9), 'dark'),
        *[bar('foot', (s * w / 2, -11.4), (0, -17.4), 1.5, 1.9, 'dark', z=1.5, overlap=0.8) for s in (-1, 1)],
        box('spine', (0, -1.4, 2.2), (2.2, h + 2, 0.9), 'trim'), box('cross', (0, 4.4, 2.2), (w - 1.4, 2, 0.8), 'trim'),
        *bevel('boss', (0, 4.4, 3), (5, 5, 1.8), 'dark', edge=0.8), *rivets('rivet', (-5.2, 10.4, 2.1), (5.2, 10.4, 2.1), 4, 'edge', size=0.9),
        *rivets('rivet', (-5.2, -6, 2.1), (5.2, -6, 2.1), 4, 'edge', size=0.9)]


def ancestral_shield():
    return heavy_shield() + [box('jewel', (0, 4.4, 4.2), (2.6, 2.6, 0.9), 'dark', r=(0, 0, 45)),
                             *[box('wing', (s * 8.4, 9.6, 1.5), (3.4, 1.6, 1.5), 'trim', r=(0, 0, 30 * s)) for s in (-1, 1)],
                             box('crest', (0, 14.2, 1.6), (4, 3, 1.4), 'trim'), box('crest_gem', (0, 14.4, 2.5), (1.6, 1.6, 0.7), 'dark')]


# ---------------------------------------------------------------- arcos y ballesta: disparan hacia -x

def bow(half, thick, pull, horns=False):
    """half = media altura; pull = cuánto se tensa la cuerda (0 en reposo)."""
    flex = pull * 0.16
    tip = (8.6 + flex * 1.5, half - flex)
    limb = [(4, 1.6), (4.6 + flex * 0.3, half * 0.5), (6.4 + flex, half * 0.82), tip]
    parts = [*tube('grip', (4, 8, 8), 4, thick * 0.62, 'grip', axis='y'), *[box('collar', (4, 8 + s * 2.2, 8), (thick + 0.5, 0.8, thick + 0.5), 'trim') for s in (-1, 1)]]
    nock = (tip[0] + pull, 8)
    for s in (-1, 1):
        parts += curve('limb', [(x, 8 + s * y) for x, y in limb], [thick, thick * 0.62], thick * 0.9, 'wood', overlap=0.5)
        parts += [box('nock', (tip[0], 8 + s * tip[1], 8), (1.2, 1.5, 1.3), 'trim'),
                  bar('string', (tip[0], 8 + s * tip[1]), nock, 0.4, 0.4, 'string', overlap=0.2)]
        if horns:
            parts += [bar('bolt', (4.2, 8 + s * half * 0.42), (1.6, 8 + s * half * 0.62), 1.2, 0.8, 'edge'),
                      bar('bolt2', (2.2, 8 + s * half * 0.56), (3.4, 8 + s * half * 0.86), 1, 0.7, 'edge'),
                      box('core', (4.5, 8 + s * half * 0.45, 8), (1.9, 2.6, 1.9), 'steel')]
    if pull:
        parts += arrow(nock[0], nock[0] - 13)
    return parts


def arrow(x0, x1, y=8, z=8):
    return [bar('arrow', (x0, y), (x1, y), 0.6, 0.6, 'wood', z=z), box('head', (x1 - 0.6, y, z), (1.5, 1.5, 0.7), 'edge', r=(0, 0, 45)),
            box('fletch', (x0 - 1.6, y, z), (2.2, 1.7, 0.3), 'string'), box('fletch2', (x0 - 1.6, y, z), (2.2, 0.3, 1.7), 'string')]


def crossbow(pull, load=None):
    flex = pull * 0.14
    limb = [(3.4, 1), (4 + flex * 0.4, 4.6), (6 + flex, 8.4), (7.4 + flex * 1.6, 9.8 - flex)]
    nock = (limb[-1][0] + pull, 8)
    parts = [box('stock', (10.4, 8, 7.6), (15.4, 2.6, 2.4), 'wood'), box('butt', (18.2, 8, 7.2), (3.4, 3.8, 3.2), 'wood'),
             box('plate', (20, 8, 7.2), (0.8, 4.2, 3.6), 'dark'), box('rail', (9, 8, 9), (11.4, 1.5, 0.6), 'steel'),
             *bevel('prod', (3.6, 8, 8), (2.6, 4.4, 3.4), 'dark', edge=0.5), box('trigger', (13.4, 8, 5.9), (2.6, 0.9, 1.2), 'trim'),
             *[bar('stirrup', (2.6, 8 + s * 1.6), (0.2, 8 + s * 1.6), 0.8, 0.9, 'dark') for s in (-1, 1)], box('stirrup', (0, 8, 8), (0.8, 4, 0.9), 'dark')]
    for s in (-1, 1):
        parts += curve('limb', [(x, 8 + s * y) for x, y in limb], [2.1, 1.2], 1.7, 'steel', overlap=0.5)
        parts += [box('nock', (limb[-1][0], 8 + s * limb[-1][1], 8.4), (1.1, 1.3, 1.6), 'trim'),
                  bar('string', (limb[-1][0], 8 + s * limb[-1][1]), nock, 0.45, 0.45, 'string', z=9.2, overlap=0.2)]
    if load == 'arrow':
        parts += arrow(nock[0], 1.4, z=9.5)
    if load == 'firework':
        parts += [box('rocket', (6.4, 8, 10), (8, 2, 2), 'cloth'), box('rocket_tip', (2.2, 8, 10), (1.2, 1.2, 1.2), 'string'), bar('stick', (10, 8), (13, 8), 0.5, 0.5, 'wood', z=10)]
    return parts


# ---------------------------------------------------------------- poses

def hands(right, left):
    return dict(zip(HANDS, ({'rotation': r, 'translation': t, 'scale': [s] * 3} for r, t, s in (right[0], left[0], right[1], left[1]))))


# Las del juego (item/bow, item/crossbow, item/shield y item/shield_blocking).
BOW = hands((([-80, 260, -40], [-1, -2, 2.5], 0.9), ([0, -90, 25], [1.13, 3.2, 1.13], 0.68)),
            (([-80, -280, 40], [-1, -2, 2.5], 0.9), ([0, 90, -25], [1.13, 3.2, 1.13], 0.68)))
CROSSBOW = hands((([-90, 0, -60], [2, 0.1, -3], 0.9), ([-90, 0, -55], [1.13, 3.2, 1.13], 0.68)),
                 (([-90, 0, 30], [2, 0.1, -3], 0.9), ([-90, 0, 35], [1.13, 3.2, 1.13], 0.68)))
SHIELD = hands((([0, 90, 0], [10, 6, -4], 1), ([0, 180, 5], [-10, 1.75, -10], 1.25)),
               (([0, 90, 0], [10, 6, 12], 1), ([0, 180, 5], [10, 0, -10], 1.25)))
SHIELD_UP = hands((([45, 155, 0], [-3.49, 11, -2], 1), ([0, 180, -5], [-15, 3.25, -11], 1.25)),
                  (([45, 155, 0], [11.51, 7, 2.5], 1), ([0, 180, -5], [5, 5, -11], 1.25)))


class Arma(Item):
    """Un modelo más cómo se define: `states` da la definición que cambia de modelo al usarse."""

    def __init__(self, ident, parts, mats=IRON, up=0.0, size=None, zoom=1.0, **kw):
        """up = unidades por encima del pomo donde se agarra; size = largo en la mano; zoom = icono ampliado hacia la punta."""
        lo, hi = min(v[1] for p in parts for v in p.vertices()), max(v[1] for p in parts for v in p.vertices())
        length = hi - lo
        kw.setdefault('hand_scale', (size or length) / min(length, 24.0))
        super().__init__(ident, parts, mats, style='handheld', **kw)
        self.definition, self.children = None, {}
        if up:
            self.slide(up, length)
        if zoom != 1:
            gui = self.display['gui']
            s = gui['scale'][0]
            # La esquina de la punta se queda donde está y el mango se sale por abajo: el hueco lo recorta.
            gui['translation'] = [round(t * zoom - 7.6 * (zoom - 1), 3) if i < 2 else 0 for i, t in enumerate(gui['translation'])]
            gui['scale'] = [round(s * zoom, 3)] * 3

    def slide(self, up, length):
        """Baja el arma por la mano: se agarra `up` unidades más arriba del pomo."""
        diag = [(v[0] + v[1]) / 2 ** 0.5 for p in self.parts for v in p.vertices()]
        along = up * (max(diag) - min(diag)) / length / 2 ** 0.5
        for view in HANDS:
            v = self.display[view]
            d = _hand_offset(view, v['rotation'], [along * v['scale'][0]] * 2 + [0])
            v['translation'] = [round(max(-80, min(80, t - o)), 3) for t, o in zip(v['translation'], d)]

    def pose(self, display):
        self.display.update(display)
        return self


def model(name):
    return {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}


def using(rest, busy):
    return {'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_false': rest, 'on_true': busy}


def pulling(ident, prop, steps, **extra):
    return {'type': 'minecraft:range_dispatch', 'property': prop, **extra, 'fallback': model(ident + '_pulling_0'),
            'entries': [{'threshold': t, 'model': model(f'{ident}_pulling_{i + 1}')} for i, t in enumerate(steps)]}


def draw_ticks(family):
    return int(re.search(r'draw-ticks:\s*(\d+)', (RESOURCES / 'combos' / f'{family}.yml').read_text('utf-8')).group(1))


def bows(ident, family, half, thick, mats=IRON, horns=False):
    """El arco y sus tres pasos de tensado, al ritmo de su familia y no al del arco del juego."""
    out = []
    for i, pull in enumerate((0, 1.6, 3.2, 4.6)):
        out.append(Arma(ident + (f'_pulling_{i - 1}' if i else ''), bow(half, thick, pull, horns), mats, seed=zlib.crc32(ident.encode()), hand_scale=1).pose(BOW))
    out[0].definition = using(model(ident), pulling(ident, 'minecraft:use_duration', (0.65, 0.9), scale=round(1 / draw_ticks(family), 5)))
    return out


def crossbows(ident, mats=IRON):
    states = {'': (0, None), '_pulling_0': (1.8, None), '_pulling_1': (3.6, None), '_pulling_2': (5, None), '_arrow': (5, 'arrow'), '_firework': (5, 'firework')}
    out = [Arma(ident + s, crossbow(*a), mats, seed=zlib.crc32(ident.encode()), hand_scale=1).pose(CROSSBOW) for s, a in states.items()]
    out[0].definition = {'type': 'minecraft:select', 'property': 'minecraft:charge_type',
                         'cases': [{'when': w, 'model': model(f'{ident}_{m}')} for w, m in (('arrow', 'arrow'), ('rocket', 'firework'))],
                         'fallback': using(model(ident), pulling(ident, 'minecraft:crossbow/pull', (0.58, 1.0)))}
    return out


def shield(ident, parts, mats=IRON, lift=0):
    """lift = cuánto sube en primera persona: el del juego llega a 11 unidades del asa."""
    it = Item(ident, parts, mats, style='object')
    r = [15, -25, -5]
    lo, hi = it.bounds()
    s = round(15 / (max(hi[1] - lo[1], hi[0] - lo[0]) * 1.04), 3)
    c = _hand_offset('gui', r, [((a + b) / 2 - 8) * s for a, b in zip(lo, hi)])
    it.display.update(copy.deepcopy(SHIELD), gui={'rotation': r, 'translation': [round(-v, 3) for v in c], 'scale': [s] * 3},
                      ground={'rotation': [0, 0, 0], 'translation': [2, 4, 2], 'scale': [0.25] * 3},
                      fixed={'rotation': [0, 180, 0], 'translation': [-4.5, 4.5, -5], 'scale': [0.55] * 3})
    up = copy.deepcopy(SHIELD_UP)
    for display in (it.display, up):
        for view in HANDS[2:]:
            display[view]['translation'][1] += lift
    it.children = {ident + '_blocking': up}
    it.definition = using(model(ident), model(ident + '_blocking'))
    return [it]


def glove(ident, parts, mats=IRON):
    """Se lleva puesto: el puño sigue al brazo en vez de apuntar hacia delante como una espada."""
    it = Item(ident, parts, mats, style='flat')
    third, first = ([-90, 180, 0], [0, -2, 2.1], 0.95), ([-62, 180, 10], [-1.5, 4.4, 0], 0.72)
    it.display.update(hands((third, first), (third, first)))
    it.definition, it.children = None, {}
    return [it]


def weapons():
    greatsword = dict(grip=8.6, guard=11, length=26, width=4.6, depth=1.6, thick=0.9, pommel=2.6)
    out = [
        Arma('iron_short_sword', straight(4.4, 6.4, 14, 3.2)),
        Arma('iron_longsword', straight(6, 9, 20, 2.8, taper=0.65)),
        Arma('iron_greatsword', straight(**greatsword), size=36),
        Arma('iron_dagger', straight(3.6, 4.6, 8.6, 2.3, depth=1, taper=0.5, pommel=1.8)),
        Arma('iron_katana', katana()), Arma('iron_saber', saber()), Arma('iron_rapier', rapier()),
        Arma('iron_spear', spear(), up=11, size=38, zoom=1.35), Arma('iron_halberd', halberd(), up=7, size=40, zoom=1.3),
        Arma('iron_scythe', scythe(), up=6, size=36, zoom=1.1), Arma('iron_sickle', sickle()),
        Arma('iron_mace', mace()), Arma('iron_warhammer', warhammer(), up=3, size=30), Arma('iron_battle_axe', battle_axe()),
        *glove('iron_gauntlets', fist()), *glove('iron_claws', claws()),
        Arma('iron_staff', staff(), up=10, size=36, zoom=1.15), Arma('iron_whip', whip()),
        Arma('iron_chakram', chakram(), hand_scale=0.9),
        *shield('iron_light_shield', light_shield(), lift=4), *shield('iron_heavy_shield', heavy_shield(), lift=-2),
        *bows('iron_long_bow', 'long_bow', 12.4, 1.9), *bows('iron_short_bow', 'short_bow', 7.6, 1.8), *crossbows('iron_heavy_crossbow'),
        Arma('igneous_sword', straight(6, 9.6, 20, 3.3, depth=1.4, taper=0.65) + spikes('thorn', (9.8, 12), (9.4, 24), 3, 1.8, 0.9, 'edge', side=-1, lean=25), IGNEOUS),
        Arma('wind_katana', katana() + [*curve('ribbon', [(8.6, 0.6), (10.6, 0), (12, 1.4), (13.8, 0.8)], [1, 0.6], 0.4, 'cloth'),
                                        *curve('gust', [(9.6, 12), (11.4, 14), (11.2, 17)], [0.7, 0.4], 0.4, 'edge')], WIND),
        Arma('spectral_scythe', scythe() + [box('skull', (8.4, 33.4, 8), (4, 3.6, 4), 'steel'), *[box('socket_eye', (8.4 + x, 33.6, 8 + z * 2.05), (1, 1, 0.3), 'edge')
                                                                                              for x in (-0.95, 0.95) for z in (-1, 1)]], SPECTRAL, up=6, size=36, zoom=1.1),
        Arma('seismic_hammer', warhammer() + [box('seam', (8, 23.6, 8 + s * 2.9), (5, 1, 0.4), 'edge') for s in (-1, 1)], SEISMIC, up=3, size=31),
        Arma('glacial_spear', spear() + [bar('shard', (8 + s * 1, 31), (8 + s * 3.6, 36.4), 1.4, 1, 'steel') for s in (-1, 1)], GLACIAL, up=11, size=38, zoom=1.35),
        Arma('shadow_daggers', straight(3.6, 5.4, 10, 2.5, depth=1, taper=0.45, pommel=1.8)
             + [bar('fang', (8 + s * 2.4, 6), (8 + s * 3.6, 8.8), 0.9, 0.8, 'edge') for s in (-1, 1)], SHADOW),
        Arma('void_greatsword', straight(**greatsword) + [*orb('eye', (8, 10.7, 8), 1.5, 'dark')]
             + [box('shard', (8 + s * (3.6 + k * 0.3), 15 + k * 6, 8), (1.1, 2.6, 0.8), 'edge', r=(0, 0, -12 * s)) for s in (-1, 1) for k in range(3)], VOID, size=37),
        Arma('guardian_mace', guardian_mace(), GUARDIAN),
        *bows('storm_bow', 'long_bow', 12.4, 2, STORM, horns=True), *shield('ancestral_shield', ancestral_shield(), ANCESTRAL, lift=-3),
    ]
    return out


def family(ident):
    ident = re.sub(r'_(pulling_\d|arrow|firework)$', '', ident)
    file = next(f for f in (RESOURCES / 'weapons').glob('*.yml') if re.search(rf'^id: {ident}$', f.read_text('utf-8'), re.M))
    return re.search(r'^family:\s*(\w+)', file.read_text('utf-8'), re.M).group(1)


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data if isinstance(data, bytes) else (json.dumps(data, separators=(',', ':')) + '\n').encode('utf-8'))


def compact(it):
    out = it.java_model(f'{NS}:item/{it.id}')
    for e in out['elements']:
        e.pop('name', None)
    return out


def main():
    items = weapons()
    for folder in ('items', 'models/item', 'textures/item'):
        for old in [*(OUT / folder).glob('*.json'), *(OUT / folder).glob('*.png*')]:
            old.unlink()
    for it in items:
        for w in it.warnings:
            if not w.startswith('NOTE'):
                print('AVISO', it.id, w)
        write(OUT / 'models' / 'item' / f'{it.id}.json', compact(it))
        write(OUT / 'textures' / 'item' / f'{it.id}.png', png_bytes(it.strip()))
        if it.animated:
            write(OUT / 'textures' / 'item' / f'{it.id}.png.mcmeta', it.mcmeta())
        for child, display in it.children.items():
            write(OUT / 'models' / 'item' / f'{child}.json', {'parent': f'{NS}:item/{it.id}', 'display': display})
        if not re.search(r'_(pulling_\d|arrow|firework)$', it.id):
            write(OUT / 'items' / f'{it.id}.json', {'model': it.definition or model(it.id)})
    print(len(list((OUT / 'items').glob('*.json'))), 'armas,', len(items), 'modelos,',
          sum(f.stat().st_size for f in OUT.rglob('*') if f.is_file()) // 1024, 'KB')
    if len(sys.argv) > 2:
        only = sys.argv[3:]
        import vista
        guards = {it.id for it in items if re.search(r'^guard:', (RESOURCES / 'combos' / f'{family(it.id)}.yml').read_text('utf-8'), re.M)}
        vista.sheets([it for it in items if not only or it.id in only], Path(sys.argv[2]), guards)


if __name__ == '__main__':
    main()
