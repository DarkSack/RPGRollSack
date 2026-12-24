"""
Los modelos de los jefes de altar de la 1.11.0. Igual que jefes.py (mismas reglas y mismo tamaño):

    python <skill minecraft-models>/scripts/build.py tools/mobs/jefes_1110.py --out build/jefes_1110 --targets fmm

Las partes sueltas (cuerpo y cola de la serpiente, cola del dragón, cristal del gólem) son modelos aparte: las pone parts: en su
YAML, cada spacing bloques, así que lo largo de una se mide con su scale.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from camuflaje import eyes
from creepers import skin, spike, twin
from familias import lit, mob
from jefes import REST, collapse, strike
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll jefes 1.11.0'

STILL = (3.0, {})


def piece(name, parts, mats, hitbox=(0.6, 1.95), sway=(0, 2, 0)):
    """Una parte: un solo hueso que respira."""
    idle = (3.0, {'body': {'rot': wave(3.0, sway)}})
    return mob(name, [Bone('body', (0, 6, 0), parts)], mats, hitbox, idle, idle, (0.4, {}), density=1.5)


# ============ Serpiente abisal ============

def serpent_mats():
    return {'scale': material('scales', ramp('#0a2a34', '#14606a', '#38a8a0'), size=3), 'dark': skin('#06161e', '#0e303a', '#1c5058'),
            'belly': skin('#7a9a88', '#b8d0b4', '#e8f4dc'), 'fin': skin('#38207a', '#7048c8', '#b89cff'), 'glow': material('orb', ramp('#1090a8', '#50f0e0', '#e8fffa'), glow=14),
            'eyes': eyes('#f0d020', '#ffffc0', glow=15), 'fang': material('bone', ramp('#a09880', '#d8d0b8', '#ffffff')), 'maw': skin('#5a1030', '#a02850', '#e06080')}


def abyssal_serpent():
    """Cabeza y cuello erguidos, como una cobra de mar; el resto del cuerpo son partes."""
    frill = [p for y, z, h, a in ((36, -6, 13, 45), (31, -5, 12, 67.5), (26, -3.4, 9, 67.5)) for p in twin(cube('frill', (5 + h * 0.45, y, z), (h, 0.7, 7), 'fin', axis='z', angle=90 - a))]
    head = [cube('skull', (0, 34, -13), (11, 7, 13), 'scale'), cube('snout', (0, 33, -22.4), (8.4, 4.8, 7), 'scale'), cube('brow', (0, 38, -13.6), (9, 1.6, 12), 'dark'),
            *twin(cube('ridge', (3.8, 37, -19.6), (2.4, 1.8, 6), 'dark', axis='x', angle=22.5)), *twin(cube('eye', (5.5, 35, -17.4), (0.8, 2.2, 3), 'eyes')),
            *twin(cube('nostril', (2.2, 35.2, -25.8), (1.2, 0.9, 0.6), 'dark')), cube('palate', (0, 30.4, -18), (7, 0.9, 13), 'maw'),
            *twin(cube('fang', (3, 28.4, -24.4), (1.3, 4.6, 1.3), 'fang')), *twin(cube('tooth', (3.6, 29.4, -20), (0.9, 2.4, 0.9), 'fang')),
            *[p for i, h in enumerate((9, 7, 5)) for p in spike('crest', (0, 38, -16 + 5 * i), h, 1.8, 'fin', 'x', 45)], *frill]
    jaw = [cube('jaw', (0, 28.4, -16.4), (8, 2.4, 15), 'dark'), cube('tongue', (0, 29.8, -17), (3, 0.7, 13), 'maw'), *twin(cube('tusk', (3.2, 30.6, -22.6), (1, 2.6, 1), 'fang'))]
    neck_2 = [limb('neck', (0, 19, 1), (0, 33, -8), 10, 'scale'), limb('belly', (0, 18.4, -4.2), (0, 29, -10.6), 7, 'belly'),
              *twin(cube('lamp', (5.2, 26, -3), (0.6, 2.4, 2.4), 'glow'))]
    neck_1 = [limb('neck', (0, 7, 8), (0, 21, 0), 12, 'scale'), limb('belly', (0, 5.4, 1), (0, 19, -5), 8.4, 'belly'), *twin(cube('lamp', (6.2, 14, 3.4), (0.6, 2.8, 2.8), 'glow')),
              *[p for y, z in ((14, 11), (20, 7)) for p in spike('fin', (0, y, z), 6, 1.6, 'fin', 'x', 67.5)]]
    base = [cube('coil', (0, 6.6, 11), (13.4, 12.4, 14), 'scale'), cube('under', (0, 1.6, 10), (10, 2.6, 15), 'belly'), *spike('fin', (0, 12, 13), 6, 1.6, 'fin', 'x', 45)]
    bones = [Bone('body', (0, 6, 10), base, [Bone('neck', (0, 9, 7), neck_1, [Bone('neck_2', (0, 20, 0), neck_2, [
        Bone('h_head', (0, 33, -8), head, [Bone('jaw', (0, 29.4, -9.4), jaw)]), Bone('tag_name', (0, 52, -8))])])])]
    idle = (3.2, {'neck': {'rot': wave(3.2, (3, 0, 4))}, 'neck_2': {'rot': wave(3.2, (3, 0, 4), phase=0.25)}, 'h_head': {'rot': wave(3.2, (3, 6, 0), phase=0.5)}, 'jaw': {'rot': wave(1.6, (3, 0, 0), base=(4, 0, 0))}})
    walk = (1.1, {'body': {'rot': wave(1.1, (0, 6, 0))}, 'neck': {'rot': wave(1.1, (0, 8, 3), base=(16, 0, 0), phase=0.25)}, 'neck_2': {'rot': wave(1.1, (0, 7, 2), base=(-8, 0, 0), phase=0.5)},
                  'h_head': {'rot': wave(1.1, (0, 8, 0), base=(-8, 0, 0), phase=0.75)}, 'jaw': {'rot': wave(1.1, (3, 0, 0), base=(6, 0, 0))}})
    nip = (0.6, {'neck': {'rot': [(0, REST), (0.22, (-16, 0, 0)), (0.36, (28, 0, 0)), (0.6, REST)]}, 'jaw': {'rot': [(0, REST), (0.22, (34, 0, 0)), (0.36, REST), (0.6, REST)]}})
    snake = mob('abyssal_serpent', bones, serpent_mats(), (1.0, 2.4), idle, walk, nip, density=1.5)
    snake.anims.update({
        # Se arquea hacia atrás con la boca abierta y cae sobre lo que tiene delante.
        'bite': strike(0.9, neck={'rot': ((-24, 0, 0), (44, 0, 0))}, neck_2={'rot': ((-20, 0, 0), (20, 0, 0))}, h_head={'rot': ((-6, 0, 0), (-40, 0, 0))}, jaw={'rot': ((48, 0, 0), (0, 0, 0))}),
        # Se enrosca hacia un lado y suelta el latigazo.
        'tail_sweep': strike(1.1, body={'rot': ((0, -50, 0), (0, 70, 0))}, neck={'rot': ((14, -20, 10), (4, 30, -14))}, neck_2={'rot': ((6, -16, 0), (-4, 24, 0))}, h_head={'rot': ((-10, -20, 0), (-6, 30, 0))}),
        # Hincha el cuello y escupe hacia arriba.
        'venom': strike(1.3, neck={'rot': ((-12, 0, 0), (12, 0, 0))}, neck_2={'rot': ((16, 0, 0), (-26, 0, 0))}, h_head={'rot': ((24, 0, 0), (-30, 0, 0))}, jaw={'rot': ((4, 0, 0), (52, 0, 0))}),
        # Se alza todo lo alta que es y golpea el suelo con el pecho.
        'tide': strike(1.4, body={'pos': ((0, 5, 0), (0, -2, 0))}, neck={'rot': ((-30, 0, 0), (34, 0, 0))}, neck_2={'rot': ((16, 0, 0), (12, 0, 0))}, h_head={'rot': ((-14, 0, 0), (-44, 0, 0))}, jaw={'rot': ((10, 0, 0), (44, 0, 0))}),
        # Sale del suelo de golpe.
        'emerge': Anim(0.7, 'once', {'body': {'pos': [(0, (0, -26, 0)), (0.18, (0, 9, 0)), (0.45, (0, -1, 0)), (0.7, REST)]}, 'neck': {'rot': [(0, (-26, 0, 0)), (0.18, (-34, 0, 0)), (0.45, (14, 0, 0)), (0.7, REST)]},
                                     'jaw': {'rot': [(0, (50, 0, 0)), (0.3, (50, 0, 0)), (0.7, REST)]}}),
        'death': Anim(0.95, 'hold', {'neck': {'rot': [(0, REST), (0.35, (-30, 0, 12)), (0.95, (64, 0, 20))]}, 'neck_2': {'rot': [(0, REST), (0.35, (-16, 0, 0)), (0.95, (30, 0, 10))]},
                                     'h_head': {'rot': [(0, REST), (0.95, (-10, 0, 30))]}, 'jaw': {'rot': [(0, REST), (0.35, (46, 0, 0)), (0.95, (26, 0, 0))]}})})
    return snake


def abyssal_serpent_body():
    """Un tramo de cuerpo: se solapa con el siguiente para que las curvas no abran huecos."""
    return piece('abyssal_serpent_body', [
        cube('tube', (0, 7, 0), (13, 12, 20), 'scale'), cube('under', (0, 1.4, 0), (9.6, 2.4, 20.4), 'belly'), cube('back', (0, 13.4, 0), (6, 1.4, 19), 'dark'),
        *twin(cube('lamp', (6.6, 7.4, -4), (0.6, 2.6, 2.6), 'glow')), *twin(cube('lamp', (6.6, 7.4, 4), (0.6, 1.8, 1.8), 'glow')),
        *[p for z, h in ((-7, 6), (0, 7.4), (7, 6)) for p in spike('fin', (0, 13, z), h, 1.6, 'fin', 'x', 45)]], serpent_mats())


def abyssal_serpent_tail():
    return piece('abyssal_serpent_tail', [
        cube('tube', (0, 6, -6), (10.6, 10, 10), 'scale'), cube('tube', (0, 5, 2.6), (7.6, 7.6, 9), 'scale'), cube('tip', (0, 4.4, 10), (4.6, 5, 8), 'dark'), cube('under', (0, 1.2, -3), (7, 2, 14), 'belly'),
        *twin(cube('fluke', (4.6, 5, 16), (9, 0.8, 7), 'fin', axis='y', angle=22.5)), cube('blade', (0, 8.4, 14), (0.8, 8, 10), 'fin'), *spike('fin', (0, 10.6, -5), 6, 1.6, 'fin', 'x', 45)],
        serpent_mats(), sway=(0, 9, 0))


# ============ Dragón elemental ============

ELEMENTS = {
    '': {'plate': skin('#4a1408', '#a03010', '#f07028'), 'web': skin('#5a1406', '#a8300c', '#f0701c'), 'glow': material('orb', ramp('#c83808', '#ff9420', '#fff0a0'), glow=15), 'eyes': eyes('#ff9010', '#fff4b0', glow=15)},
    '_ice': {'plate': skin('#285a90', '#6aa8dc', '#dcf2ff'), 'web': skin('#2a5c98', '#64a4e0', '#c4e8ff'), 'glow': material('orb', ramp('#1890e0', '#80e8ff', '#ffffff'), glow=15), 'eyes': eyes('#50c8ff', '#ffffff', glow=15)},
    '_storm': {'plate': skin('#38206c', '#7848c0', '#d0a8ff'), 'web': skin('#2e1a60', '#6a3cb4', '#b888f8'), 'glow': material('orb', ramp('#b89810', '#fff050', '#ffffff'), glow=15), 'eyes': eyes('#fff040', '#ffffff', glow=15)}}


def dragon_mats(element):
    return {'scale': material('scales', ramp('#141216', '#2e2a34', '#565060'), size=3), 'dark': skin('#0a090c', '#1a181e', '#302c36'),
            'horn': material('bone', ramp('#4a4038', '#8c8070', '#d8ccb4')), 'maw': skin('#4a1018', '#8c2430', '#d05858'), **ELEMENTS[element]}


def elemental_dragon(element=''):
    """Escamas de obsidiana en las tres fases; lo que cambia de color es el elemento: placas, alas y lo que arde por dentro."""
    head = [cube('skull', (0, 38, -24), (10, 8, 11), 'scale'), cube('snout', (0, 37, -33), (7.6, 5, 9), 'scale'), cube('nose', (0, 40, -34.4), (4.4, 1.6, 5), 'plate'), cube('brow', (0, 42.2, -25), (9, 1.4, 9), 'plate'),
            *twin(cube('eye', (4.4, 39.6, -28.6), (1.8, 1.6, 2.4), 'eyes')), *twin(cube('nostril', (2.4, 38.6, -37.4), (1.3, 1, 0.6), 'glow')), *twin(cube('fang', (2.9, 33.6, -36), (1.1, 3, 1.1), 'horn')),
            *[cube('tooth', (x * 3.2, 34, z), (0.8, 1.8, 0.8), 'horn') for x in (-1, 1) for z in (-32.6, -29.6)],
            *twin(limb('horn', (4.4, 41, -21), (4.4, 47, -14), 2.6, 'horn')), *twin(limb('horn', (4.4, 46.8, -14.2), (4.4, 49.6, -7), 1.7, 'horn')), *twin(cube('cheek', (5.6, 36, -21), (1.4, 5, 6), 'plate', axis='y', angle=22.5))]
    jaw = [cube('jaw', (0, 32.8, -29.6), (6.8, 2.2, 14), 'dark'), cube('throat', (0, 34.2, -27), (4.4, 0.8, 9), 'glow'), *twin(cube('tusk', (2.8, 34.8, -35), (1, 2.4, 1), 'horn'))]
    neck = [limb('neck', (0, 25, -10), (0, 37, -20), 9, 'scale'), limb('throat', (0, 21.4, -13.4), (0, 32.4, -22.4), 5, 'glow'), *[p for y, z in ((33, -11), (38.4, -15.4)) for p in spike('spine', (0, y, z), 6, 2, 'plate', 'x', 45)]]
    body = [cube('chest', (0, 21, -4), (17, 14, 16), 'scale'), cube('hips', (0, 20, 10), (13.4, 12, 14), 'scale'), cube('keel', (0, 13.6, -5), (10, 2.4, 14), 'plate'), cube('belly', (0, 13.4, 8), (8, 2, 13), 'plate'),
            cube('core', (0, 19, -12.2), (6, 6, 1), 'glow', axis='z', angle=45), *twin(cube('rib', (8.7, 20, -4), (0.7, 7, 1.4), 'glow')), *twin(cube('rib', (8.7, 20, -0.4), (0.7, 5, 1.4), 'glow')),
            *[p for z, h in ((-8, 8), (-2, 9), (4, 8), (10, 7)) for p in spike('spine', (0, 27, z), h, 2.2, 'plate', 'x', 45)]]
    stump = [cube('root', (0, 18, 20), (9.4, 9, 10), 'scale'), *spike('spine', (0, 22, 19), 6, 2, 'plate', 'x', 45)]

    def wing(s):
        side = 'r' if s > 0 else 'l'
        return Bone(f'wing_{side}', (8 * s, 27, -5), [
            limb('arm', (7 * s, 27, -6), (27 * s, 36, -6), 3.6, 'scale'), cube('web', (18 * s, 30.4, 4), (21, 0.7, 20), 'web', axis='z', angle=22.5 * s), limb('finger', (24 * s, 34.4, -5), (24 * s, 33, 15), 1.6, 'dark')],
            [Bone(f'tip_{side}', (27 * s, 36, -7), [
                limb('hand', (26.6 * s, 36, -6), (47 * s, 28, -6), 2.8, 'scale'), cube('web', (36 * s, 31.6, 4), (19, 0.7, 16), 'web', axis='z', angle=-22.5 * s), cube('web', (43.6 * s, 28.4, 3.4), (7, 0.6, 9), 'web', axis='z', angle=-22.5 * s),
                limb('finger', (36 * s, 32.4, -5), (36 * s, 31.6, 14), 1.4, 'dark'), *spike('claw', (27 * s, 36.6, -8), 5, 1.8, 'horn')])])

    def leg(name, s, x, y, z, big):
        side = 'r' if s > 0 else 'l'
        return Bone(f'{name}_{side}', (x * s, y, z), [
            cube('thigh', (x * s, y - 3, z), (5 + big, 9, 6 + big), 'scale'), cube('shin', (x * s, 6, z + 1.4), (3.8 + big / 2, 9, 4), 'dark'), cube('guard', (x * s, 8.6, z - 1.2), (3 + big / 2, 4, 1.2), 'plate'),
            cube('foot', (x * s, 1.3, z - 1), (6 + big / 2, 2.6, 7), 'scale'), *[cube('claw', ((x + d) * s, 1, z - 5.2), (1.2, 1.8, 2.2), 'horn') for d in (-2, 0, 2)]])

    bones = [Bone('body', (0, 18, 2), body, [
        Bone('neck', (0, 25, -10), neck, [Bone('h_head', (0, 37, -20), head, [Bone('jaw', (0, 34.4, -22.6), jaw)]), Bone('tag_name', (0, 58, -14))]),
        Bone('tail', (0, 19, 15), stump), wing(1), wing(-1), leg('fore', 1, 8.6, 15, -9, 0), leg('fore', -1, 8.6, 15, -9, 0), leg('hind', 1, 7.4, 16, 11, 1.6), leg('hind', -1, 7.4, 16, 11, 1.6)])]

    def flap(length, amp, base=0, times=1):
        return {'wing_r': {'rot': wave(length, (0, 0, amp), base=(0, 0, base), times=times)}, 'wing_l': {'rot': wave(length, (0, 0, -amp), base=(0, 0, -base), times=times)},
                'tip_r': {'rot': wave(length, (0, 0, amp * 0.8), phase=0.75, times=times)}, 'tip_l': {'rot': wave(length, (0, 0, -amp * 0.8), phase=0.75, times=times)}}

    def spread(load, hit):
        """Las dos alas a la vez; positivo, arriba."""
        return {f'wing_{m}': {'rot': ((0, 0, load * s), (0, 0, hit * s))} for m, s in (('r', 1), ('l', -1))}

    def forepaws(load, hit):
        return {f'fore_{m}': {'rot': ((load, 0, 0), (hit, 0, 0))} for m in 'rl'}

    idle = (3.6, {'body': {'pos': wave(3.6, (0, 0.6, 0))}, 'neck': {'rot': wave(3.6, (3, 4, 0))}, 'h_head': {'rot': wave(3.6, (3, 5, 0), phase=0.25)}, 'tail': {'rot': wave(3.6, (0, 8, 0))}, 'jaw': {'rot': wave(3.6, (2, 0, 0), base=(3, 0, 0))}, **flap(3.6, 7, 6)})
    walk = (1.2, {'fore_r': {'rot': wave(1.2, (22, 0, 0))}, 'hind_l': {'rot': wave(1.2, (22, 0, 0), phase=0.1)}, 'fore_l': {'rot': wave(1.2, (22, 0, 0), phase=0.5)}, 'hind_r': {'rot': wave(1.2, (22, 0, 0), phase=0.6)},
                  'body': {'pos': wave(1.2, (0, 0.8, 0), times=2)}, 'neck': {'rot': wave(1.2, (3, 0, 0), base=(8, 0, 0), times=2)}, 'tail': {'rot': wave(1.2, (0, 10, 0))}, **flap(1.2, 28, 6)})
    claw = (0.6, {'fore_r': {'rot': [(0, REST), (0.22, (-60, 0, 10)), (0.36, (30, 0, -6)), (0.6, REST)]}, 'body': {'rot': [(0, REST), (0.22, (-10, 0, 0)), (0.36, (6, 0, 0)), (0.6, REST)]}})
    dragon = mob('elemental_dragon' + element, bones, dragon_mats(element), (2.2, 2.8), idle, walk, claw, density=1.25)
    dragon.anims.update({
        # Echa el cuello atrás, se le enciende la garganta, y lo suelta al frente.
        'breath': strike(1.2, neck={'rot': ((-30, 0, 0), (34, 0, 0))}, h_head={'rot': ((22, 0, 0), (-18, 0, 0))}, jaw={'rot': ((6, 0, 0), (40, 0, 0))}, body={'rot': ((-6, 0, 0), (4, 0, 0)), 'pos': ((0, 1, 3), (0, -1, -3))}, **spread(24, -6)),
        # Clava las patas y gira entero: lo de atrás llega antes que él.
        'tail_lash': strike(1.0, body={'rot': ((0, -36, 0), (0, 60, 0)), 'pos': ((0, -1, 0), (0, 0, 0))}, tail={'rot': ((0, -40, 0), (0, 56, 0))}, neck={'rot': ((0, 24, 0), (0, -36, 0))}, **spread(20, 30)),
        # Lo que cae del cielo: alza la cabeza, ruge y las alas bajan de golpe.
        'rain': strike(1.3, neck={'rot': ((-44, 0, 0), (10, 0, 0))}, h_head={'rot': ((-26, 0, 0), (4, 0, 0))}, jaw={'rot': ((36, 0, 0), (20, 0, 0))}, body={'rot': ((-12, 0, 0), (6, 0, 0)), 'pos': ((0, 2, 0), (0, -1, 0))}, **spread(46, -26), **forepaws(-30, 6)),
        # Pliega las alas y cae con las cuatro patas por delante.
        'stoop': strike(1.2, body={'rot': ((-24, 0, 0), (20, 0, 0)), 'pos': ((0, 5, 4), (0, -4, 0))}, neck={'rot': ((-10, 0, 0), (20, 0, 0))}, jaw={'rot': ((30, 0, 0), (30, 0, 0))}, **spread(58, 10), **forepaws(-64, 14)),
        # Se empina y planta las patas: la onda sale de debajo.
        'discharge': strike(1.5, body={'rot': ((-30, 0, 0), (10, 0, 0)), 'pos': ((0, 6, 3), (0, -3, 0))}, neck={'rot': ((14, 0, 0), (16, 0, 0))}, h_head={'rot': ((10, 0, 0), (-20, 0, 0))}, jaw={'rot': ((10, 0, 0), (40, 0, 0))}, **spread(50, 34), **forepaws(-50, 20)),
        'death': Anim(0.95, 'hold', {'body': {'rot': [(0, REST), (0.35, (-14, 0, 0)), (0.95, (4, 0, 24))], 'pos': [(0, REST), (0.35, (0, 3, 0)), (0.95, (0, -11, 0))]}, 'neck': {'rot': [(0, REST), (0.35, (-30, 0, 0)), (0.95, (56, 0, 0))]},
                                     'h_head': {'rot': [(0, REST), (0.95, (-20, 0, 14))]}, 'jaw': {'rot': [(0, REST), (0.35, (44, 0, 0)), (0.95, (20, 0, 0))]}, 'wing_r': {'rot': [(0, REST), (0.35, (0, 0, 40)), (0.95, (0, 0, -30))]},
                                     'wing_l': {'rot': [(0, REST), (0.35, (0, 0, -40)), (0.95, (0, 0, 30))]}, **{f'{n}_{m}': {'rot': [(0, REST), (0.95, (-40, 0, 0))]} for n in ('fore', 'hind') for m in 'rl'}})})
    return dragon


def elemental_dragon_tail():
    """A la altura de la grupa: el dragón la lleva en alto."""
    return piece('elemental_dragon_tail', [
        cube('tube', (0, 13, 0), (8, 8, 17), 'scale'), cube('under', (0, 9, 0), (5, 1.4, 15), 'dark'), *[p for z in (-4.4, 3.6) for p in spike('spine', (0, 16.6, z), 5.4, 1.8, 'horn', 'x', 45)]],
        {k: v for k, v in dragon_mats('').items() if k in ('scale', 'dark', 'horn')}, sway=(0, 5, 0))


MODELS = [lit(make()) for make in (abyssal_serpent, abyssal_serpent_body, abyssal_serpent_tail, elemental_dragon, lambda: elemental_dragon('_ice'), lambda: elemental_dragon('_storm'),
                                   elemental_dragon_tail)]
