"""
Los modelos de los jefes de altar de la 1.9.0. Igual que jefes.py (mismas reglas y mismo tamaño):

    python <skill minecraft-models>/scripts/build.py tools/mobs/jefes_magia.py --out build/jefes_magia --targets fmm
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
TITLE = 'RPGRoll jefes 1.9.0'


def glacial_titan():
    """Placas de hielo sin rostro, un núcleo en el pecho y una lanza por mano derecha."""
    mats = {'ice': material('crystal', ramp('#2c5f9e', '#6fa8dc', '#d4ecff'), animate=False), 'deep': skin('#173a6b', '#2c5f9e', '#4f86c4'),
            'snow': skin('#c4d6e6', '#e8f2fa', '#ffffff'), 'pack': skin('#7ba4d8', '#9cc0ea', '#c6defa'),
            'core': material('orb', ramp('#1890e0', '#70e0ff', '#f0ffff'), glow=15), 'slit': eyes('#50c8ff', '#f0ffff', glow=15)}
    crown = [p for x, h, a in ((-4.2, 8, 22.5), (-1.6, 11, 0), (1.8, 9.4, 0), (4.4, 7, -22.5)) for p in spike('crown', (x, 41, -4), h, 3, 'ice', 'z', a)]
    head = [cube('block', (0, 37.6, -5), (9.4, 8.6, 8.6), 'ice'), cube('brow', (0, 41, -5.4), (10.4, 2, 9.6), 'pack'),
            cube('slit', (0, 37.4, -9.5), (1.1, 6, 0.6), 'slit'), cube('jaw', (0, 33.4, -5.6), (7, 2, 7), 'deep'),
            *twin(cube('cheek', (4.9, 36.4, -6.6), (1.6, 6.6, 6), 'pack')), *crown]
    body = [cube('chest', (0, 28, 0), (21, 12, 13), 'ice'), cube('waist', (0, 18.8, 0), (12, 8, 9), 'deep'), cube('hip', (0, 14.6, 0), (15, 3.6, 10), 'pack'),
            cube('socket', (0, 28, -6.6), (8, 8, 0.8), 'deep'), cube('core', (0, 28, -7), (4.6, 4.6, 1.4), 'core', axis='z', angle=45),
            *twin(cube('plate', (7, 30.6, -6.9), (6, 6.4, 1.6), 'pack', axis='z', angle=-22.5)), *twin(cube('rib', (4.4, 20.4, -4.9), (3, 5, 1.2), 'ice')),
            cube('snow', (0, 34.6, 0.6), (18, 1.8, 11.4), 'snow'), cube('drift', (0, 36, 3), (10, 1.6, 6), 'snow'),
            *[p for x, h in ((-7, 8), (-2.6, 11), (2.6, 10), (7, 7.4)) for p in spike('back', (x, 31, 5.8), h, 3, 'ice', 'x', 45)]]

    def leg(s):
        return Bone('leg_r' if s > 0 else 'leg_l', (5 * s, 15, 0), [
            cube('thigh', (5 * s, 11, 0), (7.4, 8, 8), 'pack'), cube('shin', (5.2 * s, 4.6, 0), (8.6, 7, 9), 'ice'),
            cube('knee', (5 * s, 8.4, -4.4), (5, 4, 1.8), 'deep'), cube('foot', (5.2 * s, 1.2, -1), (9.6, 2.4, 11), 'snow')])

    # La mano derecha es la lanza; la izquierda, un puño.
    lance = [cube('collar', (13.6, 14.6, 0), (8.6, 3, 8.6), 'deep'), cube('shaft', (13.6, 10.4, 0), (5.4, 7, 5.4), 'ice'),
             cube('blade', (13.6, 5, 0), (3.6, 5.4, 3.6), 'pack'), cube('point', (13.6, 1.6, 0), (1.8, 3, 1.8), 'core')]
    fist = [cube('fist', (-13.6, 9.2, 0), (9, 6, 9), 'deep'), *[cube('finger', (-13.6 + d, 5.4, -2), (2.2, 3.4, 3), 'ice') for d in (-3, 0, 3)]]

    def arm(s, hand):
        return Bone('arm_r' if s > 0 else 'arm_l', (11 * s, 32, 0), [
            cube('shoulder', (13.8 * s, 32, 0), (9, 8.4, 9.6), 'ice'), cube('cap', (13.8 * s, 36.6, 0), (9.4, 1.6, 10), 'snow'),
            *spike('spine', (16 * s, 36.6, 0), 7, 2.8, 'ice', 'z', -22.5 * s), cube('upper', (13.4 * s, 25, 0), (6, 7, 6.4), 'deep')],
            [Bone('fore_r' if s > 0 else 'fore_l', (13.6 * s, 22, 0), [cube('fore', (13.6 * s, 17.6, 0), (8.6, 8, 8.8), 'pack'), *hand])])

    bones = [Bone('body', (0, 15, 0), body, [Bone('h_head', (0, 34, -3), head), arm(1, lance), arm(-1, fist), Bone('tag_name', (0, 60, 0))]),
             leg(1), leg(-1)]
    idle = (4.4, {'body': {'rot': wave(4.4, (1.4, 0, 0)), 'pos': wave(4.4, (0, 0.3, 0))}, 'h_head': {'rot': wave(4.4, (1.4, 6, 0))},
                  'arm_r': {'rot': wave(4.4, (3, 0, 2), base=(-6, 0, 4))}, 'arm_l': {'rot': wave(4.4, (3, 0, 2), base=(0, 0, -4), phase=0.5)}})
    walk = (1.6, {'leg_r': {'rot': wave(1.6, (24, 0, 0))}, 'leg_l': {'rot': wave(1.6, (24, 0, 0), phase=0.5)},
                  'arm_r': {'rot': wave(1.6, (12, 0, 0), phase=0.5, base=(-10, 0, 4))}, 'arm_l': {'rot': wave(1.6, (20, 0, 0))},
                  'body': {'rot': wave(1.6, (0, 0, 4), base=(4, 0, 0)), 'pos': wave(1.6, (0, 0.8, 0), times=2)}})
    stab = (0.6, {'arm_r': {'rot': [(0, REST), (0.22, (30, 0, 14)), (0.36, (-80, 0, -4)), (0.6, REST)]},
                  'body': {'rot': [(0, REST), (0.22, (-4, -16, 0)), (0.36, (12, 14, 0)), (0.6, REST)]}})
    titan = mob('glacial_titan', bones, mats, (1.6, 2.9), idle, walk, stab, density=1.5)
    titan.anims.update({
        # Lleva la lanza atrás y la apunta al frente: el hechizo sale de ella.
        'ice_spear': strike(1.1, arm_r={'rot': ((52, 0, 22), (-92, 0, -6))}, arm_l={'rot': ((-70, 0, 12), (30, 0, -24))},
                            body={'rot': ((-6, -34, 0), (14, 26, 0)), 'pos': ((0, 0, 2), (0, -1, -3))}, h_head={'rot': ((2, 28, 0), (-8, -22, 0))}),
        # Rodilla al pecho y pisotón.
        'stomp': strike(1.3, leg_r={'rot': ((-70, 0, 0), (-4, 0, 0)), 'pos': ((0, 6, -1), (0, 0, 0))}, arm_r={'rot': ((-20, 0, 46), (-12, 0, 14))},
                        arm_l={'rot': ((-20, 0, -46), (-12, 0, -14))}, body={'rot': ((-12, 0, 8), (20, 0, 0)), 'pos': ((0, 0.8, 0), (0, -2, 0))}),
        # Encoge el pecho y lo abre: el frío sale del núcleo.
        'blizzard': strike(1.4, arm_r={'rot': ((-60, 0, -34), (16, 0, 70))}, arm_l={'rot': ((-60, 0, 34), (16, 0, -70))},
                           body={'rot': ((30, 0, 0), (-16, 0, 0)), 'pos': ((0, -2, 0), (0, 1, -2))}, h_head={'rot': ((22, 0, 0), (-20, 0, 0))}),
        # La lanza al cielo y abajo: caen los carámbanos.
        'icicles': strike(1.5, arm_r={'rot': ((-176, 0, 0), (-50, 0, 10))}, arm_l={'rot': ((20, 0, -30), (-20, 0, -30))},
                          body={'rot': ((-12, 0, 0), (14, 0, 0)), 'pos': ((0, 1.2, 0), (0, -1, 0))}, h_head={'rot': ((-30, 0, 0), (6, 0, 0))}),
        # Puño y lanza al suelo a la vez.
        'frost_ring': strike(1.4, arm_r={'rot': ((-160, 0, 20), (-44, 0, 10))}, arm_l={'rot': ((-160, 0, -20), (-44, 0, -10))},
                             body={'rot': ((-14, 0, 0), (36, 0, 0)), 'pos': ((0, 1, 0), (0, -2, -2))}, h_head={'rot': ((-14, 0, 0), (-16, 0, 0))}),
        'death': collapse()})
    return titan


MODELS = [lit(make()) for make in (glacial_titan,)]
