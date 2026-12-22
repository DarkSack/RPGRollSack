"""
Los modelos de los jefes de altar de RPGRoll-Mobs (1.8.0). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/mobs/jefes.py --out build/jefes --targets fmm

y los .bbmodel van a mobs/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque, y el juego los
agranda con el model.scale de su YAML. En la animación de cada ataque el golpe cae cuando acaba su aviso (warn): si
cambias uno, cambia el otro (lo vigila BundledContentTest). Lo que sigue es el gesto de volver.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from camuflaje import eyes
from creepers import skin, spike, twin
from familias import lit, mob
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll jefes'

REST = (0, 0, 0)
BACK = 0.35


def strike(warn, **bones):
    """Cada hueso: (carga, golpe) o (carga, golpe, 'pos'). Carga despacio, aguanta, golpea al acabar el aviso y vuelve."""
    tracks = {}
    for bone, moves in bones.items():
        tracks[bone] = {kind: [(0, REST), (warn * 0.55, load), (warn - 0.12, load), (warn, hit), (warn + BACK, REST)]
                        for kind, (load, hit) in moves.items()}
    return Anim(warn + BACK, 'once', tracks)


def collapse():
    """Cae de rodillas y se vence hacia delante."""
    return Anim(0.95, 'hold', {
        'body': {'rot': [(0, REST), (0.3, (-10, 0, 0)), (0.6, (30, 0, 0)), (0.95, (62, 0, 0))], 'pos': [(0, REST), (0.4, (0, -3, 0)), (0.95, (0, -9, 0))]},
        **{f'leg_{m}': {'rot': [(0, REST), (0.5, (50, 0, 0)), (0.95, (74, 0, 0))], 'pos': [(0, REST), (0.4, (0, -3, 0)), (0.95, (0, -9, 0))]} for m in 'rl'},
        'arm_r': {'rot': [(0, REST), (0.95, (-40, 0, 22))]}, 'arm_l': {'rot': [(0, REST), (0.95, (-40, 0, -22))]},
        'h_head': {'rot': [(0, REST), (0.95, (26, 0, 0))]}})


def forest_guardian():
    mats = {'bark': material('wood', ramp('#2a1c12', '#5a4028', '#8a6a44')), 'dark': skin('#1a120c', '#36261a', '#544030'),
            'moss': skin('#22401a', '#47752c', '#82b248'), 'leaf': skin('#1e5218', '#3c8a2a', '#7cc850'),
            'heart': material('orb', ramp('#2a8c10', '#90f040', '#f0ffb0'), glow=14), 'eyes': eyes('#5cc010', '#e4ff80', glow=15),
            'cap': skin('#8c2418', '#cc4830', '#f09070'), 'horn': material('wood', ramp('#4a3826', '#8a7050', '#c8b088'))}
    antlers = [p for part in (
        limb('beam', (2.6, 39, -5), (7, 43.4, -5), 1.9, 'horn'), limb('beam', (6.8, 43.2, -5), (12, 45, -5), 1.6, 'horn'),
        limb('beam', (11.8, 44.8, -5), (13.4, 50, -5), 1.3, 'horn'), limb('tine', (7, 43.4, -5), (6, 49, -5), 1.3, 'horn'),
        limb('tine', (4.6, 41, -5), (4.6, 42.6, -9.6), 1.2, 'horn'), cube('leaves', (13.2, 50, -5), (3.6, 2.4, 3.6), 'leaf'),
        cube('leaves', (6, 49, -5), (3.4, 2.2, 3.4), 'leaf'), cube('vine', (11, 42, -5), (0.7, 5, 0.7), 'leaf')) for p in twin(part)]
    head = [cube('skull', (0, 35, -6), (8, 8, 7), 'bark'), cube('brow', (0, 37.4, -9.8), (8.6, 1.8, 1.6), 'dark'),
            cube('hollow', (0, 35.4, -9.55), (6.6, 2.4, 0.5), 'dark'), *twin(cube('eye', (2, 35.4, -9.9), (1.7, 1.3, 0.4), 'eyes')),
            cube('nose', (0, 34, -10), (1.6, 3.4, 1.4), 'bark'), cube('mouth', (0, 31.9, -9.6), (4.6, 0.9, 0.5), 'dark'),
            cube('beard', (0, 29.6, -8.8), (6, 4.4, 1.8), 'moss'), cube('beard', (0, 26.4, -8.6), (3.4, 3.6, 1.4), 'leaf'),
            cube('crown', (0, 39.4, -5.6), (7, 1.4, 6.4), 'moss'), *antlers]
    body = [cube('chest', (0, 27, 0), (17, 12, 11), 'bark'), cube('waist', (0, 18, 0), (11.6, 8, 8.4), 'bark'),
            cube('hip', (0, 14, 0), (13, 3.4, 9), 'dark'), cube('hollow', (0, 26.6, -5.5), (6.4, 6.8, 0.6), 'dark'),
            cube('heart', (0, 26.6, -5.75), (3.6, 4, 0.8), 'heart'), *twin(cube('rib', (4.6, 26.4, -5.7), (1.6, 8.6, 1.2), 'horn')),
            *twin(cube('plate', (7.6, 19, -2), (1.2, 7, 5), 'dark')), cube('mantle', (0, 33.4, 1.4), (15.4, 1.6, 9.6), 'moss'),
            cube('drape', (0, 28.4, 6), (12, 9.6, 1.2), 'moss'), cube('drape', (0, 21.6, 5), (7, 6, 1), 'leaf'),
            cube('stem', (-4, 35.6, 3), (1.2, 3, 1.2), 'horn'), cube('cap', (-4, 37.4, 3), (4.4, 1.6, 4.4), 'cap'),
            cube('stem', (2.4, 35, 4), (1, 2, 1), 'horn'), cube('cap', (2.4, 36.3, 4), (3, 1.2, 3), 'cap'),
            *[p for x in (-5, 0, 5) for p in spike('thorn', (x, 29, 5.4), 5.4, 1.7, 'horn', 'x', 62)]]

    def arm(s):
        side = -1 if s > 0 else 1
        fingers = [cube('finger', ((11.4 + d) * s, 5.2, -1.6 + (0.6 if d else 0)), (1.7, 4.2, 2), 'horn') for d in (-2.4, 0, 2.4)]
        return Bone('arm_r' if s > 0 else 'arm_l', (9 * s, 31, 0), [
            cube('shoulder', (11.4 * s, 30.6, 0), (7.4, 7, 8), 'bark'), cube('moss', (11.6 * s, 34.6, 0), (7.8, 1.6, 8.4), 'moss'),
            *spike('thorn', (13 * s, 34.6, 1), 5, 1.8, 'horn', 'z', 22.5 * side), cube('upper', (11.4 * s, 24, 0), (5, 8, 5.4), 'dark')],
            [Bone('fore_r' if s > 0 else 'fore_l', (11.4 * s, 20.6, 0), [
                cube('fore', (11.4 * s, 15, 0), (7, 11, 7.4), 'bark'), cube('cuff', (11.4 * s, 18.6, 0), (7.6, 2.2, 8), 'moss'),
                cube('vine', (15 * s, 13, 0), (0.7, 7, 3), 'leaf'), cube('fist', (11.4 * s, 8.6, 0), (7.6, 4.4, 7.6), 'dark'), *fingers])])

    def leg(s):
        return Bone('leg_r' if s > 0 else 'leg_l', (4 * s, 14, 0), [
            cube('thigh', (4.2 * s, 10.4, 0), (5.6, 7.6, 6.4), 'bark'), cube('shin', (4.4 * s, 4.4, 0), (6.6, 6.6, 7), 'dark'),
            cube('knee', (4.4 * s, 7.8, -3.4), (4, 3, 1), 'moss'), cube('foot', (4.6 * s, 1.2, -0.8), (7.6, 2.4, 9), 'bark'),
            *[cube('root', ((4.6 + d) * s, 0.8, -6), (1.5, 1.6, 3), 'horn') for d in (-2.5, 0, 2.5)]])

    bones = [Bone('body', (0, 14, 0), body, [Bone('h_head', (0, 32, -4), head), arm(1), arm(-1), Bone('tag_name', (0, 54, 0))]),
             leg(1), leg(-1)]
    idle = (4.0, {'body': {'rot': wave(4.0, (1.6, 0, 0)), 'pos': wave(4.0, (0, 0.3, 0))}, 'h_head': {'rot': wave(4.0, (2, 7, 0))},
                  'arm_r': {'rot': wave(4.0, (3, 0, 2), base=(0, 0, 3))}, 'arm_l': {'rot': wave(4.0, (3, 0, 2), base=(0, 0, -3), phase=0.5)}})
    walk = (1.4, {'leg_r': {'rot': wave(1.4, (26, 0, 0))}, 'leg_l': {'rot': wave(1.4, (26, 0, 0), phase=0.5)},
                  'arm_r': {'rot': wave(1.4, (20, 0, 0), phase=0.5)}, 'arm_l': {'rot': wave(1.4, (20, 0, 0))},
                  'body': {'rot': wave(1.4, (0, 0, 3), base=(5, 0, 0)), 'pos': wave(1.4, (0, 0.6, 0), times=2)}})
    punch = (0.6, {'arm_r': {'rot': [(0, REST), (0.22, (-125, 0, 0)), (0.36, (-35, 0, 0)), (0.6, REST)]},
                   'body': {'rot': [(0, REST), (0.22, (-6, -12, 0)), (0.36, (14, 10, 0)), (0.6, REST)]}})
    guardian = mob('forest_guardian', bones, mats, (1.4, 2.6), idle, walk, punch, density=1.5)
    guardian.anims.update({
        # Los dos puños arriba y al suelo.
        'slam': strike(1.3, arm_r={'rot': ((-165, 0, -8), (-48, 0, 6))}, arm_l={'rot': ((-165, 0, 8), (-48, 0, -6))},
                       body={'rot': ((-12, 0, 0), (32, 0, 0)), 'pos': ((0, 1, 0), (0, -1, -2))}, h_head={'rot': ((-14, 0, 0), (-10, 0, 0))}),
        # Clava una mano y las raíces salen donde estén los demás.
        'roots': strike(1.4, arm_r={'rot': ((-60, 0, 0), (-75, 0, 0))}, arm_l={'rot': ((20, 0, -28), (-10, 0, -40))},
                        body={'rot': ((24, -10, 0), (40, -10, 0)), 'pos': ((0, -2, 0), (0, -4, 0))}, h_head={'rot': ((-22, 0, 0), (-34, 0, 0))},
                        leg_r={'rot': ((-20, 0, 0), (-34, 0, 0)), 'pos': ((0, -2, 0), (0, -4, 0))}, leg_l={'rot': ((18, 0, 0), (34, 0, 0)), 'pos': ((0, -2, 0), (0, -4, 0))}),
        # Brazo atrás y barrido de lado a lado.
        'sweep': strike(1.1, arm_r={'rot': ((-70, 0, 62), (-80, 0, -34))}, arm_l={'rot': ((10, 0, -16), (24, 0, -20))},
                        body={'rot': ((4, 38, 0), (10, -40, 0))}, h_head={'rot': ((0, -30, 0), (0, 30, 0))}),
        # Se encoge y abre los brazos de golpe.
        'thorns': strike(1.5, arm_r={'rot': ((-50, 0, -30), (-20, 0, 95))}, arm_l={'rot': ((-50, 0, 30), (-20, 0, -95))},
                         body={'rot': ((34, 0, 0), (-14, 0, 0)), 'pos': ((0, -2, 0), (0, 1.5, 0))}, h_head={'rot': ((20, 0, 0), (-26, 0, 0))}),
        'death': collapse(),
    })
    return guardian


def crypt_king():
    mats = {'bone': material('bone', ramp('#7a6f58', '#b8ab8a', '#e8dfc2')), 'dark': skin('#14121a', '#2a2634', '#443e52'),
            'robe': material('cloth', ramp('#241430', '#46285e', '#6e4490')), 'trim': material('metal', ramp('#6e4a10', '#c8962a', '#ffe08a')),
            'steel': material('metal', ramp('#2c3440', '#5c6a7c', '#a8b8c8')), 'eyes': eyes('#1080c0', '#a0f0ff', glow=15),
            'soul': material('orb', ramp('#0c5a8c', '#38b8e8', '#d0f8ff'), glow=14)}
    crown = [cube('band', (0, 42.6, -3), (9.2, 2, 9.2), 'trim'), *twin(cube('point', (3.9, 45, -7), (1.4, 3.4, 1.4), 'trim')),
             *twin(cube('point', (3.9, 45, 1), (1.4, 3.4, 1.4), 'trim')), cube('point', (0, 45.8, -7), (1.8, 5, 1.4), 'trim'),
             cube('gem', (0, 43.2, -7.8), (1.8, 2, 0.6), 'soul'), cube('point', (0, 45.2, 1), (1.6, 4, 1.4), 'trim')]
    head = [cube('skull', (0, 38.4, -3), (8.4, 7.2, 8.4), 'bone'), cube('jaw', (0, 33.6, -4), (6, 2, 6), 'bone'),
            *twin(cube('socket', (2, 38.4, -7.25), (2.6, 2.4, 0.4), 'dark')), *twin(cube('eye', (2, 38.4, -7.5), (1.3, 1.2, 0.3), 'eyes')),
            cube('nose', (0, 36.4, -7.25), (1, 1.4, 0.4), 'dark'), *[cube('tooth', (x, 34.9, -6.8), (0.8, 1, 0.6), 'bone') for x in (-1.8, -0.6, 0.6, 1.8)],
            *crown]
    body = [cube('spine', (0, 24, 0.6), (3, 14, 3), 'bone'), cube('soul', (0, 26.6, -0.8), (3.4, 4, 2.6), 'soul'),
            *[p for y, w in ((30, 6), (27, 5.6), (24, 4.8)) for p in twin(cube('rib', (w / 2 + 0.6, y, -3), (w, 1.3, 1.4), 'bone'))],
            *[p for y in (30, 27, 24) for p in twin(cube('rib', (6, y, 0), (1.2, 1.3, 6), 'bone'))],
            cube('collar', (0, 32.6, 0.4), (15, 2.4, 8.6), 'trim'), cube('ruff', (0, 34, 2.4), (11, 3, 4), 'robe'),
            cube('belt', (0, 17, 0), (10.4, 2.6, 7), 'trim'), cube('buckle', (0, 17, -3.8), (3, 3, 0.8), 'soul'),
            cube('tabard', (0, 11, -3.6), (5, 10, 0.8), 'robe'), cube('hem', (0, 6.2, -3.7), (5.4, 1, 0.9), 'trim'),
            *twin(cube('skirt', (5, 11.6, 0.4), (1, 9, 6.6), 'robe'))]
    cape = Bone('cape', (0, 33, 4.6), [cube('cape', (0, 24, 5.2), (14, 18, 1), 'robe'), cube('cape', (-3.8, 11.4, 5.4), (6, 7.6, 0.9), 'robe'),
                                       cube('cape', (3.4, 12.4, 5.4), (6.4, 5.6, 0.9), 'robe'), cube('stripe', (0, 24, 5.85), (2, 16, 0.4), 'trim')])
    sword = Bone('sword', (9.4, 11.4, -0.4), [cube('grip', (9.4, 11.4, 0.6), (1.5, 1.5, 6), 'dark'), cube('pommel', (9.4, 11.4, 4.4), (2.4, 2.4, 1.8), 'soul'),
        cube('guard', (9.4, 11.4, -3), (1.8, 8, 1.6), 'trim'), cube('blade', (9.4, 11.4, -14), (0.9, 3.8, 20.6), 'steel'),
        cube('fuller', (9.4, 11.4, -13), (1.2, 1, 17), 'soul'), cube('tip', (9.4, 11.4, -25.2), (0.8, 2.2, 2.2), 'steel')])

    def arm(s):
        fore = [cube('fore', (9.4 * s, 17, 0), (2.4, 9, 2.6), 'bone'), cube('bracer', (9.4 * s, 18, 0), (4.2, 5, 4.4), 'steel'),
                cube('band', (9.4 * s, 15.2, 0), (4.6, 1, 4.8), 'trim'), cube('hand', (9.4 * s, 11.6, -0.4), (3.2, 3, 3.4), 'bone')]
        return Bone('arm_r' if s > 0 else 'arm_l', (8.6 * s, 31, 0), [
            cube('pad', (9.8 * s, 32.4, 0), (6.4, 4, 7.4), 'steel'), cube('rim', (9.8 * s, 30.2, 0), (6.8, 1, 7.8), 'trim'),
            *spike('spike', (11.6 * s, 34, 0), 4.6, 1.6, 'bone', 'z', -22.5 * s), cube('upper', (9.4 * s, 26, 0), (2.4, 8, 2.6), 'bone')],
            [Bone('fore_r' if s > 0 else 'fore_l', (9.4 * s, 22, 0), fore, [sword] if s > 0 else [])])

    def leg(s):
        return Bone('leg_r' if s > 0 else 'leg_l', (3 * s, 16, 0), [
            cube('thigh', (3 * s, 12, 0), (2.8, 8, 3), 'bone'), cube('greave', (3 * s, 5, 0), (4.4, 7.4, 4.8), 'steel'),
            cube('knee', (3 * s, 9, -2.2), (3.8, 2.8, 1.6), 'trim'), cube('foot', (3 * s, 1, -1.2), (4.6, 2, 7.4), 'steel')])

    bones = [Bone('body', (0, 16, 0), body, [Bone('h_head', (0, 33, -1), head), arm(1), arm(-1), cape, Bone('tag_name', (0, 55, 0))]),
             leg(1), leg(-1)]
    held = [(0, (22, 0, 0)), (4.0, (22, 0, 0))]
    idle = (4.0, {'body': {'rot': wave(4.0, (1.4, 0, 0)), 'pos': wave(4.0, (0, 0.3, 0))}, 'h_head': {'rot': wave(4.0, (1.5, 8, 0))},
                  'arm_r': {'rot': wave(4.0, (2, 0, 1.5), base=(0, 0, 4))}, 'arm_l': {'rot': wave(4.0, (3, 0, 2), base=(0, 0, -5), phase=0.5)},
                  'cape': {'rot': wave(4.0, (3, 0, 1), base=(5, 0, 0))}, 'sword': {'rot': held}})
    walk = (1.2, {'leg_r': {'rot': wave(1.2, (26, 0, 0))}, 'leg_l': {'rot': wave(1.2, (26, 0, 0), phase=0.5)},
                  'arm_r': {'rot': wave(1.2, (10, 0, 0), phase=0.5)}, 'arm_l': {'rot': wave(1.2, (22, 0, 0))},
                  'cape': {'rot': wave(1.2, (5, 0, 0), base=(20, 0, 0), times=2)}, 'sword': {'rot': [(0, (22, 0, 0)), (1.2, (22, 0, 0))]},
                  'body': {'rot': wave(1.2, (0, 0, 2), base=(4, 0, 0)), 'pos': wave(1.2, (0, 0.4, 0), times=2)}})
    cut = (0.6, {'arm_r': {'rot': [(0, REST), (0.22, (-140, 0, 0)), (0.36, (-40, 0, 0)), (0.6, REST)]},
                 'body': {'rot': [(0, REST), (0.22, (-6, -14, 0)), (0.36, (12, 12, 0)), (0.6, REST)]}})
    king = mob('crypt_king', bones, mats, (1.2, 2.8), idle, walk, cut, density=1.5)
    king.anims.update({
        # La espada atrás, apuntando, y a fondo.
        'lunge': strike(1.1, arm_r={'rot': ((-55, 0, 24), (-92, 0, 0))}, sword={'rot': ((55, 0, 0), (92, 0, 0))},
                        body={'rot': ((-4, -34, 0), (20, 16, 0)), 'pos': ((0, -1, 3), (0, -2, -5))}, arm_l={'rot': ((-50, 0, -10), (30, 0, -30))},
                        h_head={'rot': ((0, 30, 0), (-14, -14, 0))}, cape={'rot': ((6, 0, 0), (38, 0, 0))}),
        # Brazo abierto y tajo de lado a lado.
        'slash': strike(1.0, arm_r={'rot': ((-74, 0, 74), (-78, 0, -36))}, sword={'rot': ((64, 0, 0), (78, 0, 0))},
                        body={'rot': ((2, 36, 0), (8, -40, 0))}, h_head={'rot': ((0, -28, 0), (0, 30, 0))}, arm_l={'rot': ((12, 0, -18), (24, 0, -34))},
                        cape={'rot': ((8, 0, 0), (26, 0, 0))}),
        # La espada al cielo: la guardia acude.
        'call_guard': strike(1.6, arm_r={'rot': ((-168, 0, 0), (-176, 0, 0))}, sword={'rot': ((-20, 0, 0), (-14, 0, 0))},
                             arm_l={'rot': ((-120, 0, -30), (-150, 0, -40))}, h_head={'rot': ((-18, 0, 0), (-30, 0, 0))},
                             body={'rot': ((-6, 0, 0), (-10, 0, 0)), 'pos': ((0, 0, 0), (0, 1.5, 0))}),
        # La clava en el suelo y se abren las tumbas.
        'grave': strike(1.4, arm_r={'rot': ((-130, 0, 0), (-58, 0, -8))}, sword={'rot': ((40, 0, 0), (118, 0, 0))},
                        arm_l={'rot': ((-130, 0, 8), (-56, 0, 14))}, h_head={'rot': ((-12, 0, 0), (12, 0, 0))},
                        body={'rot': ((-10, 0, 0), (26, 0, 0)), 'pos': ((0, 1, 0), (0, -2, -1))}),
        'death': collapse()})
    return king


def infernal_lord():
    mats = {'rock': material('cracked', ramp('#120e12', '#2c242a', '#4e424a'), energy=ramp('#8a2408', '#e86410', '#ffc050')), 'dark': skin('#0c080a', '#1c1416', '#332628'),
            'lava': material('orb', ramp('#c83808', '#ff8c18', '#ffe880'), glow=15), 'ember': skin('#7a1a08', '#c83c10', '#ff8030'),
            'gold': material('metal', ramp('#6a3c0c', '#c08020', '#ffd468')), 'eyes': eyes('#ff9010', '#fff0a0', glow=15),
            'horn': material('bone', ramp('#3a2a24', '#7a6050', '#c0a890'))}
    horns = [p for part in (
        limb('horn', (3.6, 41, -4), (8.6, 43, -4), 3, 'horn'), limb('horn', (8.4, 42.8, -4), (11.8, 47.4, -4), 2.4, 'horn'),
        limb('horn', (11.6, 47.2, -4), (10.8, 52, -4), 1.7, 'horn'), cube('ring', (6.4, 42.1, -4.6), (1.4, 3.6, 3.6), 'gold')) for p in twin(part)]
    head = [cube('skull', (0, 38, -6), (8.4, 8, 8), 'rock'), cube('brow', (0, 40.2, -10.2), (8.8, 1.8, 1.4), 'dark'),
            *twin(cube('eye', (2.1, 38.4, -10.2), (2, 1.2, 0.5), 'eyes')), cube('jaw', (0, 33.8, -7), (7, 2.2, 7), 'dark'),
            cube('maw', (0, 35.1, -9.6), (5.4, 1, 1.2), 'lava'), *twin(cube('fang', (2.4, 35.6, -10.7), (1, 2.6, 0.9), 'horn')),
            *[p for i, x in enumerate((-2.6, 0, 2.6)) for p in spike('mane', (x, 41.6, -3 + 0.6 * i), 6.4, 2, 'lava', 'x', 22.5)], *horns]
    body = [cube('chest', (0, 28, 0), (19, 12, 12), 'rock'), cube('waist', (0, 19, 0), (11.6, 7.4, 8.6), 'dark'),
            cube('core', (0, 27.4, -6), (4.4, 5.4, 0.9), 'lava'), *twin(cube('crack', (4.8, 30, -6.15), (4.6, 1, 0.5), 'lava')),
            *twin(cube('crack', (5.4, 25, -6.15), (1, 4.6, 0.5), 'lava')), *twin(cube('pec', (5.2, 32, -5.9), (7, 2, 1), 'dark')),
            cube('seam', (0, 19.6, -4.4), (1.2, 5.4, 0.6), 'lava'), cube('belt', (0, 15.4, 0), (13, 2.6, 9.4), 'gold'),
            cube('buckle', (0, 15.4, -5), (4, 3.4, 1), 'horn'), cube('loin', (0, 10.4, -4.4), (5.4, 8, 0.9), 'ember'),
            cube('loin', (0, 10.4, 4.4), (6.4, 8, 0.9), 'ember'), cube('neck', (0, 34, -1.6), (9, 2.6, 7), 'dark'),
            *[p for y, h in ((33, 7), (28.4, 6), (24, 4.6)) for p in spike('back', (0, y, 5.6), h, 2.4, 'lava', 'x', 45)]]

    def arm(s):
        claws = [cube('claw', ((12.8 + d) * s, 6.4, -1.8), (1.5, 4.4, 1.7), 'horn') for d in (-2.3, 0, 2.3)]
        return Bone('arm_r' if s > 0 else 'arm_l', (10 * s, 32, 0), [
            cube('shoulder', (12.8 * s, 32, 0), (8, 7.4, 8.8), 'rock'), cube('plate', (13 * s, 36, 0), (8.4, 1.6, 9.2), 'gold'),
            *spike('spine', (15 * s, 36.4, -2), 5.4, 2, 'horn', 'z', -22.5 * s), *spike('spine', (15 * s, 36.4, 2.4), 4.4, 1.8, 'horn', 'z', -22.5 * s),
            cube('upper', (12.8 * s, 25.4, 0), (5.4, 7, 5.8), 'dark')],
            [Bone('fore_r' if s > 0 else 'fore_l', (12.8 * s, 22, 0), [
                cube('fore', (12.8 * s, 16.4, 0), (7.4, 11, 7.6), 'rock'), cube('crack', (12.8 * s, 17, -3.9), (1.2, 8, 0.5), 'lava'),
                cube('crack', (16.6 * s, 16.6, 0), (0.5, 1.2, 5.4), 'lava'), cube('cuff', (12.8 * s, 20.6, 0), (8, 1.8, 8.2), 'gold'),
                cube('fist', (12.8 * s, 9.8, 0), (7, 4, 7), 'lava'), *claws])])

    def leg(s):
        return Bone('leg_r' if s > 0 else 'leg_l', (4.4 * s, 15, 0), [
            cube('thigh', (4.6 * s, 11, 0.4), (6.2, 8, 7), 'rock'), cube('shin', (4.8 * s, 5, 1), (5, 6.4, 5.4), 'dark'),
            cube('crack', (4.8 * s, 5, -1.9), (1, 5, 0.5), 'lava'), cube('hoof', (4.8 * s, 1.2, 0), (6.6, 2.4, 8), 'horn'),
            cube('knee', (4.6 * s, 8.4, -3.2), (4.6, 3, 1.4), 'gold')])

    tail = Bone('tail', (0, 16, 4.6), [limb('tail', (0, 16, 4.6), (0, 11, 11), 3, 'dark')],
                [Bone('tail_2', (0, 11, 11), [limb('tail', (0, 11, 11), (0, 9.4, 18), 2.2, 'dark'), cube('barb', (0, 9.6, 19.4), (4, 2.4, 4), 'lava')])])
    bones = [Bone('body', (0, 15, 0), body, [Bone('h_head', (0, 34, -4), head), arm(1), arm(-1), tail, Bone('tag_name', (0, 58, 0))]),
             leg(1), leg(-1)]
    idle = (3.6, {'body': {'rot': wave(3.6, (2, 0, 0)), 'pos': wave(3.6, (0, 0.4, 0))}, 'h_head': {'rot': wave(3.6, (2, 7, 0))},
                  'arm_r': {'rot': wave(3.6, (4, 0, 2), base=(0, 0, 4))}, 'arm_l': {'rot': wave(3.6, (4, 0, 2), base=(0, 0, -4), phase=0.5)},
                  'tail': {'rot': wave(3.6, (0, 14, 0))}, 'tail_2': {'rot': wave(3.6, (6, 18, 0), phase=0.25)}})
    walk = (1.3, {'leg_r': {'rot': wave(1.3, (28, 0, 0))}, 'leg_l': {'rot': wave(1.3, (28, 0, 0), phase=0.5)},
                  'arm_r': {'rot': wave(1.3, (20, 0, 0), phase=0.5)}, 'arm_l': {'rot': wave(1.3, (20, 0, 0))},
                  'tail': {'rot': wave(1.3, (0, 16, 0))}, 'body': {'rot': wave(1.3, (0, 0, 3), base=(7, 0, 0)), 'pos': wave(1.3, (0, 0.6, 0), times=2)}})
    claw = (0.6, {'arm_l': {'rot': [(0, REST), (0.22, (-125, 0, 0)), (0.36, (-35, 0, 0)), (0.6, REST)]},
                  'body': {'rot': [(0, REST), (0.22, (-6, 12, 0)), (0.36, (14, -10, 0)), (0.6, REST)]}})
    lord = mob('infernal_lord', bones, mats, (1.5, 2.8), idle, walk, claw, density=1.5)
    lord.anims.update({
        # Lleva la mano atrás, como quien lanza, y suelta el fuego en línea.
        'fire_lance': strike(1.3, arm_r={'rot': ((40, 0, 34), (-96, 0, -4))}, arm_l={'rot': ((-84, 0, 10), (24, 0, -22))},
                             body={'rot': ((-8, -36, 0), (18, 24, 0)), 'pos': ((0, 0, 2), (0, -1, -3))}, h_head={'rot': ((4, 30, 0), (-10, -20, 0))}),
        # Los dos brazos arriba y los baja: llueve.
        'ember_rain': strike(1.6, arm_r={'rot': ((-160, 0, 26), (-60, 0, 30))}, arm_l={'rot': ((-160, 0, -26), (-60, 0, -30))},
                             body={'rot': ((-14, 0, 0), (12, 0, 0)), 'pos': ((0, 1.4, 0), (0, -1, 0))}, h_head={'rot': ((-34, 0, 0), (10, 0, 0))}),
        # Una pata arriba y pisotón.
        'shockwave': strike(1.4, leg_r={'rot': ((-62, 0, 0), (-4, 0, 0)), 'pos': ((0, 5, 0), (0, 0, 0))}, arm_r={'rot': ((-30, 0, 50), (-20, 0, 16))},
                            arm_l={'rot': ((-30, 0, -50), (-20, 0, -16))}, body={'rot': ((-10, 0, 8), (18, 0, 0)), 'pos': ((0, 0.6, 0), (0, -2, 0))}),
        # Se encoge en el aire y cae con los puños.
        'leap': strike(1.2, arm_r={'rot': ((-170, 0, -10), (-46, 0, 6))}, arm_l={'rot': ((-170, 0, 10), (-46, 0, -6))},
                       leg_r={'rot': ((-48, 0, 0), (-10, 0, 0))}, leg_l={'rot': ((30, 0, 0), (10, 0, 0))},
                       body={'rot': ((-10, 0, 0), (34, 0, 0)), 'pos': ((0, 1, 0), (0, -2, -2))}, tail={'rot': ((-30, 0, 0), (20, 0, 0))}),
        'death': collapse()})
    return lord


MODELS = [lit(make()) for make in (forest_guardian, crypt_king, infernal_lord)]
