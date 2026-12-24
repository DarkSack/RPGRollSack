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


# ============ Mímico ancestral ============

def ancient_mimic():
    """Un cofre tan viejo que le han salido patas y musgo. La tapa es la cabeza; dentro no hay botín, hay boca."""
    mats = {'wood': material('wood', ramp('#3a2410', '#7a5226', '#b08444')), 'dark': skin('#1e120a', '#3a2614', '#5a4022'), 'iron': material('metal', ramp('#33383c', '#62686c', '#a4aaae')),
            'gold': material('metal', ramp('#7a4c08', '#d8a020', '#fff0a0')), 'tooth': material('bone', ramp('#a89878', '#e0d4b4', '#ffffff')), 'maw': skin('#4a0c1c', '#8c2038', '#c84860'),
            'tongue': skin('#a02848', '#d85078', '#ff90a8'), 'eyes': eyes('#ffb010', '#fff8c0', glow=15), 'moss': skin('#22401a', '#47752c', '#82b248')}
    box = [cube('chest', (0, 15, 0), (28, 14, 22), 'wood'), cube('floor', (0, 21.6, 0), (24, 1, 18), 'maw'), cube('band', (0, 8.8, 0), (29, 2, 23), 'iron'), *twin(cube('band', (10.6, 15, 0), (3, 14.8, 23), 'iron')),
           *[cube('tooth', (x, 24.2, -9.6), (2.2, 5, 1.8), 'tooth') for x in (-10.4, -6.2, 6.2, 10.4)], *[cube('tooth', (x, 23.4, -9.4), (1.8, 3.4, 1.6), 'tooth') for x in (-2, 2)],
           *twin(cube('tooth', (12, 23.8, -4), (1.8, 4, 1.8), 'tooth')), *twin(cube('tooth', (12, 23.4, 2), (1.6, 3.2, 1.6), 'tooth')), *[cube('coin', p, (3, 1, 3), 'gold') for p in ((-5, 22.4, 5), (3, 22.6, 6), (7, 22.4, 2), (-8, 22.4, 1))],
           cube('moss', (-8, 13, -11.4), (8, 9, 1), 'moss'), cube('moss', (14.4, 11, 4), (1, 7, 9), 'moss')]
    lid = [cube('lid', (0, 27.1, 0), (28, 8, 22), 'wood'), cube('roof', (0, 32.1, 0), (24, 3, 18), 'wood'), cube('palate', (0, 22.7, 0), (24, 1, 18), 'maw'), *twin(cube('band', (10.6, 28.1, 0), (3, 10.4, 23), 'iron')),
           cube('lock', (0, 25.3, -11.8), (6, 7, 2), 'gold'), cube('hole', (0, 24.7, -13), (1.8, 3, 0.6), 'dark'), *twin(cube('eye', (6.4, 28.7, -11.3), (4.4, 3, 0.9), 'eyes')), *twin(cube('brow', (6.4, 30.9, -11.6), (6, 1.4, 1.6), 'dark', axis='z', angle=-22.5)),
           *[cube('tooth', (x, 20.7, -9.8), (2.2, 5, 1.8), 'tooth') for x in (-8.4, -4, 4, 8.4)], *[cube('tooth', (x, 21.1, -9.8), (1.6, 3.6, 1.6), 'tooth') for x in (-0.01, 11.4, -11.4)], cube('moss', (5, 33.9, 3), (12, 1.2, 10), 'moss'), cube('tuft', (-13, 32.3, -4), (3.4, 3, 6), 'moss')]
    tongue = Bone('tongue', (0, 22.4, 4), [cube('root', (0, 23, -1), (7, 2, 12), 'tongue')], [Bone('tongue_2', (0, 23, -6.6), [cube('tip', (0, 22.6, -12), (6, 1.8, 12), 'tongue')])])

    def leg(name, s, z):
        side = 'r' if s > 0 else 'l'
        return Bone(f'{name}_{side}', (11 * s, 9, z), [limb('thigh', (11 * s, 9, z), (16 * s, 6, z), 4.4, 'dark'), cube('foot', (16 * s, 2.6, z), (6, 5.2, 6.4), 'wood'), *[cube('claw', ((16 + d) * s, 1, z - 3.8), (1.4, 2, 2), 'tooth') for d in (-2, 0, 2)]])

    bones = [Bone('body', (0, 12, 0), box, [Bone('lid', (0, 22.4, 10.6), lid), tongue, Bone('tag_name', (0, 54, 0))]), leg('fore', 1, -8), leg('fore', -1, -8), leg('hind', 1, 8), leg('hind', -1, 8)]
    legs = [f'{n}_{m}' for n in ('fore', 'hind') for m in 'rl']

    def gape(load, hit):
        """La tapa: negativo abre."""
        return {'lid': {'rot': ((-load, 0, 0), (-hit, 0, 0))}}

    def braced(load, hit):
        return {b: {'rot': ((load, 0, 0), (hit, 0, 0))} for b in legs}

    idle = (3.2, {'lid': {'rot': wave(3.2, (5, 0, 0), base=(-7, 0, 0))}, 'tongue_2': {'rot': wave(3.2, (6, 14, 0))}, 'body': {'pos': wave(3.2, (0, 0.5, 0))}})
    walk = (0.9, {'fore_r': {'rot': wave(0.9, (26, 0, 0))}, 'hind_l': {'rot': wave(0.9, (26, 0, 0))}, 'fore_l': {'rot': wave(0.9, (26, 0, 0), phase=0.5)}, 'hind_r': {'rot': wave(0.9, (26, 0, 0), phase=0.5)},
                  'body': {'rot': wave(0.9, (0, 0, 4)), 'pos': wave(0.9, (0, 1.2, 0), times=2)}, 'lid': {'rot': wave(0.9, (8, 0, 0), base=(-12, 0, 0), times=2)}, 'tongue': {'rot': wave(0.9, (0, 10, 0))}})
    snap = (0.6, {'lid': {'rot': [(0, REST), (0.22, (-46, 0, 0)), (0.36, REST), (0.6, REST)]}, 'body': {'pos': [(0, REST), (0.22, (0, 1, 2)), (0.36, (0, 0, -4)), (0.6, REST)]}})
    mimic = mob('ancient_mimic', bones, mats, (1.8, 2.4), idle, walk, snap, density=1.5)
    mimic.anims.update({
        # Se abre de par en par y cierra de golpe.
        'bite': strike(0.9, body={'rot': ((-12, 0, 0), (12, 0, 0)), 'pos': ((0, 2, 4), (0, 0, -7))}, **gape(70, 0), **braced(10, -10)),
        # La lengua se encoge y sale recta.
        'tongue': strike(1.1, body={'rot': ((-6, 0, 0), (4, 0, 0)), 'pos': ((0, 0, 3), (0, 0, -2))}, tongue={'rot': ((-30, 0, 0), (4, 0, 0)), 'pos': ((0, 1, 5), (0, 1, -12))}, tongue_2={'rot': ((70, 0, 0), (0, 0, 0)), 'pos': ((0, 0, 0), (0, 0, -9))}, **gape(40, 54)),
        # Aspira con la boca abierta y engulle.
        'swallow': strike(1.3, body={'rot': ((16, 0, 0), (-22, 0, 0)), 'pos': ((0, -2, -2), (0, 3, 2))}, tongue={'rot': ((20, 0, 0), (-40, 0, 0)), 'pos': ((0, 0, -4), (0, 0, 4))}, **gape(86, 8), **braced(-12, 14)),
        # Se sacude y escupe hacia arriba todo lo que ha tragado.
        'coins': strike(1.3, body={'rot': ((14, 0, 0), (-26, 0, 0)), 'pos': ((0, -3, 0), (0, 4, 0))}, **gape(4, 80), **braced(0, 16)),
        # Se agacha, salta y cae con todo el peso.
        'leap': strike(1.2, body={'pos': ((0, -5, 0), (0, -3, 0)), 'rot': ((10, 0, 0), (0, 0, 0))}, **gape(0, 46), **braced(24, -6)),
        'death': Anim(0.95, 'hold', {'body': {'rot': [(0, REST), (0.4, (-14, 0, 6)), (0.95, (0, 0, 14))], 'pos': [(0, REST), (0.4, (0, 2, 0)), (0.95, (0, -7, 0))]}, 'lid': {'rot': [(0, REST), (0.4, (-60, 0, 0)), (0.95, (-112, 0, 0))]},
                                     'tongue_2': {'rot': [(0, REST), (0.95, (50, 0, 0))]}, **{b: {'rot': [(0, REST), (0.95, (0, 0, 40 if b[-1] == 'r' else -40))]} for b in legs}})})
    return mimic


# ============ Guardián celestial ============

def celestial_guardian():
    """Mármol y oro, sin cara, con cuatro alas y un halo. No tiene piernas: flota sobre la túnica."""
    mats = {'marble': skin('#a8a8b8', '#dcdce6', '#ffffff'), 'shade': skin('#5c6480', '#8c94b0', '#bcc4d8'), 'gold': material('metal', ramp('#8a5a10', '#e0ac30', '#fff4b0')), 'light': material('orb', ramp('#e0a020', '#fff080', '#ffffff'), glow=15),
            'robe': material('cloth', ramp('#8890b0', '#c8cee4', '#f4f6ff')), 'sash': material('cloth', ramp('#a04878', '#e088b0', '#ffc8e0'), torn=True), 'feather': skin('#c8b8c8', '#f0e4ee', '#ffffff'), 'tip': skin('#c86894', '#f0a0c4', '#ffd4e6')}
    ring = [cube('halo', (0, 49, 4), (15, 1.4, 1.4), 'light'), cube('halo', (0, 37, 4), (15, 1.4, 1.4), 'light'), *twin(cube('halo', (8.2, 43, 4), (1.4, 11, 1.4), 'light')), *twin(cube('ray', (10.6, 43, 4), (3.6, 1.2, 1), 'gold')), cube('ray', (0, 51.6, 4), (1.2, 4, 1), 'gold'),
            *twin(cube('ray', (6.8, 49.6, 4), (1.2, 4.4, 1), 'gold', axis='z', angle=-45))]
    head = [cube('head', (0, 42.6, -1), (8, 9, 8), 'marble'), cube('veil', (0, 42.4, -5.3), (6, 6.6, 0.7), 'shade'), cube('slit', (0, 43.4, -5.8), (0.9, 5, 0.5), 'light'), cube('slit', (0, 44, -5.8), (4.4, 0.9, 0.5), 'light'), cube('circlet', (0, 46, -1), (8.8, 1.6, 8.8), 'gold'),
            *twin(cube('hood', (4.4, 41.6, 0.6), (1, 9, 7), 'robe')), cube('hood', (0, 42, 3.6), (8.8, 10, 1.4), 'robe')]
    body = [cube('chest', (0, 31, 0), (13, 11, 8), 'marble'), cube('plate', (0, 32.4, -4.3), (9, 6, 1), 'gold'), cube('core', (0, 32.4, -5), (3.4, 3.4, 1), 'light', axis='z', angle=45), cube('waist', (0, 24, 0), (9, 4, 6.6), 'robe'), cube('belt', (0, 24.6, 0), (10, 1.6, 7.6), 'gold'),
            cube('neck', (0, 37, 0), (4, 2.4, 4), 'marble')]
    skirt = [cube('robe', (0, 17.6, 0), (12, 9, 9), 'robe'), cube('front', (0, 15.4, -4.8), (5, 13, 0.9), 'sash'), cube('trim', (0, 21.6, 0), (12.6, 1.2, 9.6), 'gold')]
    hem = [cube('robe', (0, 9, 0.6), (9.4, 9, 7.4), 'robe'), cube('tail', (0, 3.4, 1.4), (5.4, 5, 4.6), 'sash'), *twin(cube('rag', (3.6, 3.6, 0.6), (2, 5.4, 4), 'robe'))]

    def arm(s, hand=()):
        return Bone('arm_r' if s > 0 else 'arm_l', (6.6 * s, 35, 0), [cube('pauldron', (9 * s, 35, 0), (6.4, 4.4, 7), 'gold'), cube('upper', (8.8 * s, 29.6, 0), (4, 8, 4.4), 'marble')], [
            Bone('fore_r' if s > 0 else 'fore_l', (8.8 * s, 26, 0), [cube('sleeve', (8.8 * s, 22, 0), (5.4, 8, 5.6), 'robe'), cube('cuff', (8.8 * s, 18.4, 0), (6, 1.2, 6.2), 'gold'), cube('hand', (8.8 * s, 16.6, 0), (3.4, 3, 3.6), 'marble'), *hand])])

    # La lanza, en la derecha, hacia delante.
    lance = [cube('shaft', (8.8, 16.6, -6), (1.4, 1.4, 30), 'gold'), cube('guard', (8.8, 16.6, -20), (5, 1.6, 1.6), 'gold'), cube('blade', (8.8, 16.6, -26), (1.2, 3.6, 11), 'light'), cube('tip', (8.8, 16.6, -32.6), (0.9, 1.8, 3), 'light')]

    def wing(name, s, y, reach, lift):
        side = 'r' if s > 0 else 'l'
        plumes = [cube('plume', ((5 + reach * (i + 0.5) / 5) * s, y + lift * (i + 0.5) / 5 - (5 + 1.6 * i) / 2, 6.4 + 0.3 * i), (reach / 5 + 0.6, 7 + 2.4 * i, 1), 'feather') for i in range(5)]
        ends = [cube('end', ((5 + reach * (i + 0.5) / 5) * s, y + lift * (i + 0.5) / 5 - 7.2 - 2 * i, 6.4 + 0.3 * i), (reach / 5 - 0.4, 3, 0.8), 'tip') for i in range(5)]
        return Bone(f'{name}_{side}', (4 * s, y, 5), [limb('arm', (4 * s, y, 5.6), ((5 + reach) * s, y + lift, 5.6), 2.6, 'gold'), *plumes, *ends])

    bones = [Bone('body', (0, 24, 0), body, [Bone('h_head', (0, 38, 0), head), Bone('halo', (0, 43, 4), ring), arm(1, lance), arm(-1), wing('wing', 1, 35, 27, 13), wing('wing', -1, 35, 27, 13), wing('low', 1, 28, 18, -3), wing('low', -1, 28, 18, -3),
                                            Bone('skirt', (0, 22, 0), skirt, [Bone('hem', (0, 13.4, 0), hem)]), Bone('tag_name', (0, 62, 0))])]

    def flap(length, amp, base=0):
        return {**{f'wing_{m}': {'rot': wave(length, (0, 0, amp * s), base=(0, 0, base * s))} for m, s in (('r', 1), ('l', -1))}, **{f'low_{m}': {'rot': wave(length, (0, 0, amp * 0.8 * s), phase=0.8)} for m, s in (('r', 1), ('l', -1))}}

    def spread(load, hit):
        return {f'{n}_{m}': {'rot': ((0, 0, load * k * s), (0, 0, hit * k * s))} for n, k in (('wing', 1), ('low', 0.8)) for m, s in (('r', 1), ('l', -1))}

    def arms(load, hit):
        """Los dos a la vez: x y z del derecho."""
        return {f'arm_{m}': {'rot': tuple((x, 0, z * s) for x, z in (load, hit))} for m, s in (('r', 1), ('l', -1))}

    idle = (3.0, {'body': {'pos': wave(3.0, (0, 1.4, 0), base=(0, 2, 0))}, 'halo': {'rot': wave(3.0, (0, 0, 4))}, 'h_head': {'rot': wave(3.0, (2, 5, 0))}, 'skirt': {'rot': wave(3.0, (4, 0, 0), base=(4, 0, 0))}, 'hem': {'rot': wave(3.0, (7, 0, 0), base=(6, 0, 0), phase=0.25)},
                  'arm_r': {'rot': wave(3.0, (3, 0, 1), base=(0, 0, 8))}, 'arm_l': {'rot': wave(3.0, (3, 0, 1), base=(-10, 0, -10), phase=0.5)}, **flap(3.0, 8)})
    walk = (1.2, {'body': {'pos': wave(1.2, (0, 1, 0), base=(0, 3, 0)), 'rot': wave(1.2, (1, 0, 0), base=(12, 0, 0))}, 'skirt': {'rot': wave(1.2, (5, 0, 0), base=(22, 0, 0))}, 'hem': {'rot': wave(1.2, (8, 0, 0), base=(18, 0, 0), phase=0.25)},
                  'arm_r': {'rot': wave(1.2, (3, 0, 0), base=(-8, 0, 8))}, 'arm_l': {'rot': wave(1.2, (3, 0, 0), base=(20, 0, -10))}, **flap(1.2, 24, 6)})
    poke = (0.6, {'arm_r': {'rot': [(0, REST), (0.22, (34, 0, 10)), (0.36, (-50, 0, 0)), (0.6, REST)]}, 'body': {'rot': [(0, REST), (0.22, (-4, -14, 0)), (0.36, (10, 12, 0)), (0.6, REST)]}})
    angel = mob('celestial_guardian', bones, mats, (1.2, 2.9), idle, walk, poke, density=1.5)
    angel.anims.update({
        # Lanza atrás, y la luz sale recta.
        'light_lance': strike(1.1, arm_r={'rot': ((50, 0, 16), (-74, 0, 0))}, arm_l={'rot': ((-60, 0, -10), (30, 0, -24))}, body={'rot': ((-6, -26, 0), (12, 22, 0)), 'pos': ((0, 2, 2), (0, 1, -4))}, **spread(14, -10)),
        # Abre los brazos, el halo crece, y cierra las cuatro alas de golpe.
        'judgement': strike(3.0, body={'rot': ((-14, 0, 0), (16, 0, 0)), 'pos': ((0, 8, 0), (0, -1, 0))}, h_head={'rot': ((-26, 0, 0), (20, 0, 0))}, halo={'rot': ((0, 0, 135), (0, 0, 180)), 'pos': ((0, 6, 0), (0, 0, 0))}, **arms((-20, 100), (-60, 20)), **spread(34, -40)),
        # Mano al cielo y abajo: bajan las columnas.
        'pillars': strike(1.3, arm_l={'rot': ((-170, 0, -8), (-30, 0, -10))}, arm_r={'rot': ((0, 0, 24), (-10, 0, 14))}, body={'rot': ((-8, 0, 0), (10, 0, 0)), 'pos': ((0, 4, 0), (0, 0, 0))}, h_head={'rot': ((-24, 0, 0), (8, 0, 0))}, **spread(26, -14)),
        # Recoge las alas delante y las abre.
        'wingbeat': strike(1.1, body={'rot': ((14, 0, 0), (-10, 0, 0)), 'pos': ((0, 0, 0), (0, 6, 0))}, **arms((-40, -20), (10, 60)), **spread(-44, 40)),
        # Lanza por delante y en picado.
        'stoop': strike(1.2, arm_r={'rot': ((-130, 0, 0), (-40, 0, 0))}, arm_l={'rot': ((-120, 0, 10), (-30, 0, 10))}, body={'rot': ((-20, 0, 0), (34, 0, 0)), 'pos': ((0, 6, 3), (0, -4, 0))}, skirt={'rot': ((30, 0, 0), (-10, 0, 0))}, **spread(50, 16)),
        'death': Anim(0.95, 'hold', {'body': {'rot': [(0, REST), (0.4, (-16, 0, 0)), (0.95, (70, 0, 0))], 'pos': [(0, REST), (0.4, (0, 4, 0)), (0.95, (0, -17, 0))]}, 'halo': {'pos': [(0, REST), (0.5, (0, 4, 0)), (0.95, (0, -30, 0))], 'rot': [(0, REST), (0.95, (80, 0, 0))]},
                                     **{f'{n}_{m}': {'rot': [(0, REST), (0.4, (0, 0, 30 * s)), (0.95, (0, 0, -46 * s))]} for n in ('wing', 'low') for m, s in (('r', 1), ('l', -1))}})})
    return angel


# ============ Gólem cristalino ============

def crystal_golem(cracked=False):
    """Roca de geoda. Entero lleva los cristales aparte (son partes que se rompen); agrietado, solo quedan los muñones."""
    mats = {'rock': material('cracked', ramp('#2a2430', '#544a60', '#80748c'), energy=ramp('#7a1c9c', '#e060ff', '#ffd0ff') if cracked else ramp('#1a1620', '#262030', '#342c40')), 'slab': skin('#3c3446', '#6a5e78', '#988ca8'), 'dark': skin('#141018', '#282030', '#403650'),
            'geode': material('crystal', ramp('#5a2890', '#a460e0', '#f0c8ff'), animate=False, glow=9), 'gem': material('orb', ramp('#9030d0', '#e890ff', '#ffffff'), glow=15), 'eyes': eyes('#d050ff', '#ffe8ff', glow=15), 'quartz': skin('#b0a0b8', '#dcd0e2', '#fff8ff')}
    head = [cube('block', (0, 36, -7), (10, 8, 9), 'rock'), cube('brow', (0, 39.6, -8), (11.6, 2.2, 9), 'slab'), cube('jaw', (0, 31.8, -7.6), (8, 2.4, 8), 'dark'), cube('visor', (0, 36.6, -11.7), (7.4, 1.8, 0.7), 'eyes'),
            *[p for x, h, a in ((-3, 5, 22.5), (0.4, 7, 0), (3.4, 4.4, -22.5)) for p in spike('shard', (x, 40.4, -6), h, 2, 'geode', 'z', a)]]
    body = [cube('chest', (0, 27, 0), (22, 13, 14), 'rock'), cube('yoke', (0, 34, 1), (24, 3.6, 12), 'slab'), cube('waist', (0, 18, 0), (13, 6, 10), 'dark'), cube('hip', (0, 14, 0), (16, 4, 11), 'slab'), cube('hollow', (0, 27, -7.2), (12, 9, 0.8), 'dark'),
            cube('gem', (0, 27, -7.6), (4.6, 4.6, 1.6), 'gem', axis='z', angle=45), *[cube('tooth', (x, 30.4, -7.8), (1.6, 3, 1.4), 'geode') for x in (-4, -1.4, 1.4, 4)], *[cube('tooth', (x, 23.8, -7.8), (1.6, 2.6, 1.4), 'geode') for x in (-4, 0, 4)],
            cube('rim', (0, 32.2, -7.6), (13, 1.2, 1.2), 'quartz'), cube('rim', (0, 21.8, -7.6), (13, 1.2, 1.2), 'quartz')]
    if cracked:
        body += [p for x, z, a in ((-12, 0, 22.5), (12, 0, -22.5), (0, 8, 0)) for p in spike('stump', (x, 35, z), 4, 4, 'geode', 'z', a)]
        body += [cube('crack', (5, 27, -7.3), (1, 11, 0.6), 'gem', axis='z', angle=22.5), cube('crack', (-7.4, 26, -7.3), (0.9, 9, 0.6), 'gem', axis='z', angle=-22.5)]

    def arm(s):
        return Bone('arm_r' if s > 0 else 'arm_l', (12 * s, 32, 0), [cube('shoulder', (15.4 * s, 31.4, 0), (9, 8, 10), 'rock'), cube('upper', (15.4 * s, 24, 0), (6, 8, 6.6), 'dark')], [
            Bone('fore_r' if s > 0 else 'fore_l', (15.4 * s, 20.6, 0), [cube('fore', (15.4 * s, 15, 0), (9.6, 10, 10), 'rock'), cube('band', (15.4 * s, 19.6, 0), (10.4, 1.6, 10.8), 'quartz'), cube('fist', (15.4 * s, 6, 0), (11, 8.4, 11), 'slab'),
                *[p for z in (-3, 3) for p in spike('shard', (20 * s, 14, z), 6, 2.2, 'geode', 'z', -67.5 * s)], *[cube('knuckle', ((15.4 + d) * s, 5.4, -6), (2.6, 4, 1.8), 'geode') for d in (-3.4, 0, 3.4)]])])

    def leg(s):
        return Bone('leg_r' if s > 0 else 'leg_l', (5 * s, 14, 0), [cube('thigh', (5 * s, 10.6, 0), (6.6, 6, 7.4), 'dark'), cube('shin', (5.2 * s, 5, 0), (8.6, 7, 9.4), 'rock'), cube('foot', (5.2 * s, 1.2, -1), (10, 2.4, 11.6), 'slab')])

    bones = [Bone('body', (0, 15, 0), body, [Bone('h_head', (0, 33, -4), head), arm(1), arm(-1), Bone('tag_name', (0, 60, 0))]), leg(1), leg(-1)]
    pace = 1.3 if cracked else 1.9
    idle = (4.4, {'body': {'rot': wave(4.4, (1.4, 0, 0)), 'pos': wave(4.4, (0, 0.4, 0))}, 'h_head': {'rot': wave(4.4, (1, 8, 0))}, 'arm_r': {'rot': wave(4.4, (2, 0, 1), base=(0, 0, 2))}, 'arm_l': {'rot': wave(4.4, (2, 0, 1), base=(0, 0, -2), phase=0.5)}})
    walk = (pace, {'leg_r': {'rot': wave(pace, (24, 0, 0))}, 'leg_l': {'rot': wave(pace, (24, 0, 0), phase=0.5)}, 'arm_r': {'rot': wave(pace, (18, 0, 0), phase=0.5, base=(-4, 0, 3))}, 'arm_l': {'rot': wave(pace, (18, 0, 0), base=(-4, 0, -3))},
                   'body': {'rot': wave(pace, (0, 0, 5), base=(12 if cracked else 5, 0, 0)), 'pos': wave(pace, (0, 1, 0), times=2)}})
    punch = (0.7, {'arm_r': {'rot': [(0, REST), (0.26, (50, 0, 14)), (0.42, (-84, 0, -6)), (0.7, REST)]}, 'body': {'rot': [(0, REST), (0.26, (-2, -18, 0)), (0.42, (12, 16, 0)), (0.7, REST)]}})
    golem = mob('crystal_golem' + ('_cracked' if cracked else ''), bones, mats, (1.8, 2.6), idle, walk, punch, density=1.5)
    golem.anims.update({
        # Los dos puños por encima de la cabeza, y al suelo.
        'smash': strike(1.2, arm_r={'rot': ((-168, 0, -10), (-52, 0, -8))}, arm_l={'rot': ((-168, 0, 10), (-52, 0, 8))}, body={'rot': ((-16, 0, 0), (34, 0, 0)), 'pos': ((0, 2, 2), (0, -3, -4))}, h_head={'rot': ((-10, 0, 0), (-18, 0, 0))}),
        # Cruza el brazo y barre: las esquirlas salen de los nudillos.
        'shards': strike(1.1, arm_r={'rot': ((-70, 50, 0), (-80, -50, 0))}, arm_l={'rot': ((16, 0, -14), (-10, 0, -20))}, body={'rot': ((0, 40, 0), (6, -36, 0))}, h_head={'rot': ((0, -30, 0), (0, 26, 0))}),
        # Hunde los puños y tira hacia arriba.
        'spikes': strike(1.4, arm_r={'rot': ((-44, 0, 8), (-130, 0, 14))}, arm_l={'rot': ((-44, 0, -8), (-130, 0, -14))}, body={'rot': ((38, 0, 0), (-14, 0, 0)), 'pos': ((0, -4, -3), (0, 1, 0))}, h_head={'rot': ((-20, 0, 0), (-8, 0, 0))}),
        # Se golpea el pecho: la gema resuena.
        'resonance': strike(1.4, arm_r={'rot': ((-30, 0, 70), (-64, 0, -46))}, arm_l={'rot': ((-30, 0, -70), (-64, 0, 46))}, body={'rot': ((-12, 0, 0), (10, 0, 0)), 'pos': ((0, 1, 0), (0, -1, 0))}, h_head={'rot': ((-16, 0, 0), (10, 0, 0))}),
        'death': collapse()})
    return golem


def crystal_golem_crystal():
    """El racimo que lleva en los hombros y la espalda."""
    parts = [p for x, z, h, w, a in ((0, 0, 17, 5, 0), (-3.4, 1, 11, 3.6, 22.5), (3.4, -1, 12, 3.6, -22.5)) for p in spike('shard', (x, 1, z), h, w, 'geode', 'z', a)]
    parts += [p for z, h, a in ((-3, 9, -22.5), (3, 10, 22.5)) for p in spike('shard', (0, 1, z), h, 3.2, 'geode', 'x', a)]
    return piece('crystal_golem_crystal', [cube('base', (0, 1.6, 0), (9, 3.2, 9), 'rock'), cube('core', (0, 6, -2.7), (1.6, 4, 0.6), 'gem'), *parts],
                 {'rock': skin('#2a2430', '#544a60', '#80748c'), 'geode': material('crystal', ramp('#5a2890', '#a460e0', '#f0c8ff'), animate=False, glow=11), 'gem': material('orb', ramp('#9030d0', '#e890ff', '#ffffff'), glow=15)}, sway=(0, 0, 0.6))


# ============ Bestia corrupta ============

def corrupted_beast():
    """Un hoglin que el bosque carmesí terminó de comerse: cuatro patas, media calavera al aire y hongos en el lomo."""
    mats = {'hide': skin('#3a1418', '#74282c', '#a84a44'), 'flesh': skin('#5c0c1c', '#a82038', '#e85060'), 'dark': skin('#140a0c', '#2a1416', '#442428'), 'bone': material('bone', ramp('#8a7860', '#ccbc9c', '#fff4dc')), 'wart': skin('#6a0a10', '#a8181c', '#d83c30'),
            'pus': material('orb', ramp('#c86010', '#ffb030', '#fff4a0'), glow=13), 'eyes': eyes('#ff6010', '#ffe080', glow=15), 'stem': skin('#6a2038', '#9c3454', '#cc6080')}
    head = [cube('skull', (0, 23, -19), (12, 10, 13), 'hide'), cube('bone', (3.2, 25, -20), (6.8, 8, 13), 'bone'), cube('snout', (0, 20.4, -28), (9, 6, 7), 'hide'), cube('nose', (0, 21.4, -31.7), (6, 3, 0.9), 'flesh'), cube('eye', (-4.4, 25, -25.7), (2.2, 1.6, 0.6), 'eyes'), cube('eye', (4, 25.4, -26.7), (2.6, 2.4, 0.6), 'eyes'),
            *twin(limb('tusk', (5.6, 18.6, -27), (5.6, 23, -32), 2, 'bone')), *twin(limb('tusk', (5.6, 22.8, -31.8), (5.6, 28, -32), 1.5, 'bone')), *twin(cube('ear', (7.4, 26.4, -15), (4, 1.4, 5), 'dark', axis='z', angle=-22.5)), *[p for i, h in enumerate((7, 6)) for p in spike('mane', (0, 27.6, -18 + 5 * i), h, 2, 'bone', 'x', 45)]]
    jaw = [cube('jaw', (0, 16.6, -25), (8, 2.4, 12), 'dark'), *[cube('tooth', (x, 18.4, -30), (1.2, 2, 1.2), 'bone') for x in (-2.6, 0, 2.6)]]
    body = [cube('chest', (0, 22, -6), (18, 16, 15), 'hide'), cube('back', (0, 20, 8), (14, 13, 15), 'hide'), cube('hump', (0, 31, -6), (13, 4, 12), 'dark'), cube('belly', (0, 13.6, 0), (12, 2, 20), 'flesh'), *[cube('rib', (9.2, 20, z), (0.9, 9, 1.8), 'bone') for z in (-9, -5.4, -1.8)], cube('wound', (8.9, 20, -5.4), (0.6, 11, 11), 'flesh'),
            *[cube('pustule', p, (w, w, w), 'pus') for p, w in (((-8.4, 26, -8), 4.4), ((-7, 22, 3), 3.4), ((5, 27, 6), 4), ((-3, 27, 11), 3))], *[part for (x, z, h) in ((-3, -3, 8), (4, -8, 6), (1, 6, 6)) for part in (cube('stem', (x, 32 + h / 2 - 3, z), (2, h, 2), 'stem'), cube('cap', (x, 32 + h - 3, z), (6, 2.6, 6), 'wart'), cube('spot', (x + 1, 32 + h - 1.5, z), (2, 0.6, 2), 'pus'))]]

    def leg(name, s, x, y, z, big):
        side = 'r' if s > 0 else 'l'
        return Bone(f'{name}_{side}', (x * s, y, z), [cube('thigh', (x * s, y - 4, z), (6 + big, 10, 7 + big), 'hide'), cube('shin', (x * s, 5.4, z + 0.6), (4.6 + big / 2, 8, 5), 'dark'), cube('hoof', (x * s, 1.4, z - 0.4), (6 + big / 2, 2.8, 6.6), 'bone'), *[cube('claw', ((x + d) * s, 1.2, z - 4.6), (1.4, 2, 2.6), 'bone') for d in (-1.8, 1.8)]])

    bones = [Bone('body', (0, 18, 4), body, [Bone('h_head', (0, 23, -13), head, [Bone('jaw', (0, 18, -19), jaw)]), Bone('tail', (0, 24, 15), [limb('tail', (0, 24, 15), (0, 18, 22), 2.4, 'dark'), cube('tuft', (0, 16.6, 22.6), (3.4, 4, 3.4), 'wart')]), Bone('tag_name', (0, 52, -4))]),
             leg('fore', 1, 7.4, 16, -8, 1.6), leg('fore', -1, 7.4, 16, -8, 1.6), leg('hind', 1, 6, 16, 11, 0.4), leg('hind', -1, 6, 16, 11, 0.4)]

    def paws(load, hit):
        return {f'fore_{m}': {'rot': ((load, 0, 0), (hit, 0, 0))} for m in 'rl'}

    def gallop(length, swing):
        return {'fore_r': {'rot': wave(length, (swing, 0, 0))}, 'fore_l': {'rot': wave(length, (swing, 0, 0), phase=0.4)}, 'hind_r': {'rot': wave(length, (swing, 0, 0), phase=0.6)}, 'hind_l': {'rot': wave(length, (swing, 0, 0), phase=0.1)}}

    idle = (2.6, {'body': {'pos': wave(2.6, (0, 0.6, 0)), 'rot': wave(2.6, (1, 0, 1))}, 'h_head': {'rot': wave(2.6, (3, 6, 0))}, 'jaw': {'rot': wave(1.3, (4, 0, 0), base=(6, 0, 0))}, 'tail': {'rot': wave(1.3, (0, 16, 0))}})
    walk = (0.8, {**gallop(0.8, 34), 'body': {'rot': wave(0.8, (4, 0, 0)), 'pos': wave(0.8, (0, 1.4, 0), times=2)}, 'h_head': {'rot': wave(0.8, (6, 0, 0), base=(6, 0, 0), phase=0.5)}, 'jaw': {'rot': wave(0.8, (6, 0, 0), base=(10, 0, 0))}, 'tail': {'rot': wave(0.8, (8, 14, 0), base=(-30, 0, 0))}})
    gore = (0.6, {'h_head': {'rot': [(0, REST), (0.22, (26, 0, 0)), (0.36, (-28, 0, 0)), (0.6, REST)]}, 'body': {'pos': [(0, REST), (0.22, (0, 0, 3)), (0.36, (0, 0, -4)), (0.6, REST)]}})
    beast = mob('corrupted_beast', bones, mats, (1.8, 2.2), idle, walk, gore, density=1.5)
    swipe = {'body': {'rot': ((-10, -16, 0), (8, 18, 0)), 'pos': ((0, 2, 3), (0, 0, -6))}, 'h_head': {'rot': ((-10, 10, 0), (12, -12, 0))}, 'fore_r': {'rot': ((-96, 0, 24), (26, 0, -20))}, 'jaw': {'rot': ((24, 0, 0), (6, 0, 0))}}
    other = {'body': {'rot': ((-10, 16, 0), (8, -18, 0)), 'pos': ((0, 2, 3), (0, 0, -6))}, 'h_head': {'rot': ((-10, -10, 0), (12, 12, 0))}, 'fore_l': {'rot': ((-96, 0, -24), (26, 0, 20))}, 'jaw': {'rot': ((24, 0, 0), (6, 0, 0))}}
    beast.anims.update({
        'claw': strike(0.9, **swipe),
        # Los tres del frenesí: derecha, izquierda y las dos a la vez.
        'frenzy_2': strike(0.6, **other),
        'frenzy_3': strike(0.7, body={'rot': ((-30, 0, 0), (12, 0, 0)), 'pos': ((0, 5, 3), (0, -2, -7))}, h_head={'rot': ((-10, 0, 0), (10, 0, 0))}, jaw={'rot': ((36, 0, 0), (0, 0, 0))}, **paws(-90, 20)),
        # Escarba, baja la cabeza y arranca.
        'charge': strike(1.1, body={'rot': ((10, 0, 0), (-4, 0, 0)), 'pos': ((0, -2, 5), (0, 0, -8))}, h_head={'rot': ((30, 0, 0), (-16, 0, 0))}, fore_r={'rot': ((36, 0, 0), (-40, 0, 0))}, hind_r={'rot': ((-20, 0, 0), (36, 0, 0))}, hind_l={'rot': ((-10, 0, 0), (30, 0, 0))}),
        # Coge aire y ruge.
        'roar': strike(1.3, body={'rot': ((8, 0, 0), (-14, 0, 0)), 'pos': ((0, -1, 2), (0, 2, 0))}, h_head={'rot': ((24, 0, 0), (-30, 0, 0))}, jaw={'rot': ((0, 0, 0), (46, 0, 0))}, tail={'rot': ((0, 0, 0), (-50, 0, 0))}, **paws(6, -16)),
        # Se sacude y revientan las del lomo.
        'pustules': strike(1.3, body={'rot': ((16, 0, 0), (-10, 0, 0)), 'pos': ((0, -4, 0), (0, 4, 0))}, h_head={'rot': ((20, 0, 0), (-20, 0, 0))}, jaw={'rot': ((4, 0, 0), (30, 0, 0))}),
        'death': Anim(0.95, 'hold', {'body': {'rot': [(0, REST), (0.35, (-14, 0, 0)), (0.95, (0, 0, 70))], 'pos': [(0, REST), (0.35, (0, 3, 0)), (0.95, (0, -8, 0))]}, 'jaw': {'rot': [(0, REST), (0.35, (40, 0, 0)), (0.95, (20, 0, 0))]}, **{f'{n}_{m}': {'rot': [(0, REST), (0.95, (-30, 0, 60))], 'pos': [(0, REST), (0.95, (0, -4, 0))]} for n in ('fore', 'hind') for m in 'rl'}})})
    return beast


MODELS = [lit(make()) for make in (abyssal_serpent, abyssal_serpent_body, abyssal_serpent_tail, elemental_dragon, lambda: elemental_dragon('_ice'), lambda: elemental_dragon('_storm'),
                                   elemental_dragon_tail, ancient_mimic, celestial_guardian, crystal_golem, lambda: crystal_golem(True), crystal_golem_crystal, corrupted_beast)]
