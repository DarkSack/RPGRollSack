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
        'death': Anim(0.95, 'hold', {
            'body': {'rot': [(0, REST), (0.3, (-10, 0, 0)), (0.6, (30, 0, 0)), (0.95, (62, 0, 0))], 'pos': [(0, REST), (0.4, (0, -3, 0)), (0.95, (0, -9, 0))]},
            **{f'leg_{m}': {'rot': [(0, REST), (0.5, (50, 0, 0)), (0.95, (74, 0, 0))], 'pos': [(0, REST), (0.4, (0, -3, 0)), (0.95, (0, -9, 0))]} for m in 'rl'},
            'arm_r': {'rot': [(0, REST), (0.95, (-40, 0, 22))]}, 'arm_l': {'rot': [(0, REST), (0.95, (-40, 0, -22))]},
            'h_head': {'rot': [(0, REST), (0.95, (26, 0, 0))]}}),
    })
    return guardian


MODELS = [lit(make()) for make in (forest_guardian,)]
