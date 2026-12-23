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


FAN = (34, 12, -12, -34)


def arachnid_queen():
    """Araña enorme con el tórax en alto, corona de púas y el abdomen lleno de huevos."""
    mats = {'shell': skin('#1c0f22', '#3a2144', '#5e3a6c'), 'dark': skin('#0c070f', '#1c1022', '#30203a'), 'mark': skin('#6a0f2c', '#b8204a', '#f0607c'),
            'joint': skin('#4a1030', '#862048', '#c04a70'), 'silk': skin('#a8a29c', '#d8d4cc', '#ffffff'), 'eyes': eyes('#e01848', '#ffb0c0', glow=15),
            'horn': material('bone', ramp('#5a4a54', '#a8949c', '#f0e0e4'))}
    crown = [p for x, z, h, a in ((-4.6, -13, 6, 22.5), (-2.4, -12, 8.4, 22.5), (0, -11.6, 10.4, 0), (2.4, -12, 8.4, -22.5), (4.6, -13, 6, -22.5))
             for p in spike('crown', (x, 27.4, z), h, 1.9, 'horn', 'z', a)]
    head = [cube('skull', (0, 23, -13.6), (11, 9, 10), 'shell'), cube('brow', (0, 27.2, -14), (12, 1.8, 9), 'dark'),
            *twin(cube('eye', (2.4, 23.6, -18.8), (2.6, 2.6, 0.6), 'eyes')), *twin(cube('eye', (4.7, 25.2, -18.7), (1.4, 1.4, 0.5), 'eyes')),
            *twin(cube('eye', (1.1, 20.8, -18.8), (1.2, 1.2, 0.5), 'eyes')), cube('cheek', (0, 18.8, -17.4), (8, 2.4, 3), 'dark'), *crown]
    body = [cube('thorax', (0, 17, -4), (11, 10, 13), 'dark'), cube('plate', (0, 22.4, -4), (8.4, 1.8, 10.4), 'shell'),
            cube('stripe', (0, 23.4, -4), (2.4, 0.8, 9), 'mark'), cube('collar', (0, 18.4, -10), (9, 8, 2.4), 'joint')]
    abdomen = [cube('waist', (0, 17, 3.4), (6, 6, 4), 'joint'), cube('abdomen', (0, 20, 13), (18, 15, 17), 'shell'), cube('top', (0, 28, 13), (13, 2.4, 13), 'dark'),
               cube('tail', (0, 18.6, 22.4), (11, 10, 3), 'dark'), cube('spinner', (0, 17, 24.8), (4, 4, 3), 'silk'),
               cube('mark', (0, 29.4, 10), (5, 0.8, 5), 'mark'), cube('mark', (0, 29.4, 14), (2, 0.8, 3), 'mark'), cube('mark', (0, 29.4, 17.4), (6, 0.8, 3.4), 'mark'),
               *twin(cube('band', (9.1, 20, 9), (0.6, 10, 2), 'mark')), *twin(cube('band', (9.1, 20, 16), (0.6, 8, 2), 'mark')),
               *[cube('egg', p, (3.6, 3.6, 3.6), 'silk') for p in ((-5, 12.4, 10), (0, 11.8, 13), (5, 12.4, 10), (-3.4, 12.2, 17), (3.8, 12.2, 17))]]
    legs, pose = [], {}
    for i, z in enumerate((-8.6, -5.4, -2.4, 0.6)):
        for mark, s in (('r', 1), ('l', -1)):
            legs.append(Bone(f'leg_{mark}{i}', (5 * s, 16, z), [
                limb('femur', (5 * s, 16, z), (15 * s, 27, z), 3, 'shell'), cube('knee', (15.4 * s, 27, z), (4, 4, 4), 'joint'),
                limb('tibia', (15.4 * s, 27, z), (24 * s, 1, z), 2.4, 'dark'), cube('claw', (24 * s, 1.4, z), (2, 2.8, 2), 'horn')]))
            pose[f'leg_{mark}{i}'] = (0, -FAN[i] * s, 0)

    def fang(s):
        return Bone('fang_r' if s > 0 else 'fang_l', (2.8 * s, 19, -18), [cube('base', (2.8 * s, 17.6, -18.6), (2.8, 3.6, 2.8), 'joint'), cube('fang', (2.8 * s, 14, -18.8), (1.6, 4.4, 1.6), 'horn')])

    bones = [Bone('body', (0, 16, 0), body, [Bone('h_head', (0, 20, -9), head, [fang(1), fang(-1)]), Bone('abdomen', (0, 17, 3), abdomen),
                                            Bone('tag_name', (0, 44, 0)), *legs])]

    def gait(length, swing, lift):
        # Dos grupos de cuatro patas que se turnan, como una araña de verdad.
        out = {}
        for bone, (_, turn, _) in pose.items():
            s, phase = (1 if bone[4] == 'r' else -1), 0.5 * ((int(bone[5]) + (bone[4] == 'l')) % 2)
            turns, lifts = wave(length, (0, swing, 0), phase=phase), wave(length, (0, 0, lift), phase=phase + 0.25)
            out[bone] = {'rot': [(t, (0, turn + r[1], max(0, l[2]) * s)) for (t, r), (_, l) in zip(turns, lifts)]}
        return out

    def posed(anim):
        """Las patas que un gesto no mueve se quedan abiertas en abanico; las que mueve, parten de ahí."""
        for bone, base in pose.items():
            keys = anim.tracks.get(bone, {}).get('rot', [(0, REST), (anim.length, REST)])
            anim.tracks[bone] = {**anim.tracks.get(bone, {}), 'rot': [(t, tuple(a + b for a, b in zip(base, r))) for t, r in keys]}
        return anim

    def front(load, hit):
        """Las dos patas delanteras; z positivo levanta la derecha."""
        return {f'leg_{m}0': {'rot': tuple((x, y * s, z * s) for x, y, z in (load, hit))} for m, s in (('r', 1), ('l', -1))}

    idle = (3.0, {'body': {'pos': wave(3.0, (0, 0.6, 0))}, 'abdomen': {'rot': wave(3.0, (3, 0, 0))}, 'h_head': {'rot': wave(3.0, (2, 6, 0))},
                  'fang_r': {'rot': wave(1.5, (0, 0, 6))}, 'fang_l': {'rot': wave(1.5, (0, 0, -6))}})
    walk = (0.8, {**gait(0.8, 15, 14), 'body': {'pos': wave(0.8, (0, 0.5, 0), times=2)}, 'abdomen': {'rot': wave(0.8, (2, 4, 0))}})
    nip = (0.6, {'body': {'pos': [(0, REST), (0.22, (0, 1, 3)), (0.36, (0, 0, -6)), (0.6, REST)], 'rot': [(0, REST), (0.22, (-12, 0, 0)), (0.36, (8, 0, 0)), (0.6, REST)]}})
    queen = mob('arachnid_queen', bones, mats, (1.9, 1.9), idle, walk, nip, pose=pose, density=1.5)
    wide = {'fang_r': {'rot': ((0, 0, 30), (0, 0, -14))}, 'fang_l': {'rot': ((0, 0, -30), (0, 0, 14))}}
    queen.anims.update({name: posed(anim) for name, anim in {
        # Se echa atrás con los colmillos abiertos y muerde.
        'bite': strike(0.9, body={'rot': ((-16, 0, 0), (12, 0, 0)), 'pos': ((0, 2, 5), (0, -1, -8))}, h_head={'rot': ((-14, 0, 0), (20, 0, 0))}, **wide, **front((0, 0, 24), (0, 0, -6))),
        # Pasa el abdomen por encima, como un escorpión, y escupe la seda.
        'web': strike(1.3, abdomen={'rot': ((46, 0, 0), (66, 0, 0))}, body={'rot': ((12, 0, 0), (18, 0, 0)), 'pos': ((0, -2, 0), (0, -3, 0))}, h_head={'rot': ((-10, 0, 0), (-18, 0, 0))}),
        # Se agazapa y salta con las patas delanteras por delante.
        'pounce': strike(1.1, body={'rot': ((-20, 0, 0), (16, 0, 0)), 'pos': ((0, 5, 3), (0, -3, -4))}, h_head={'rot': ((-8, 0, 0), (12, 0, 0))}, **wide, **front((0, 24, 40), (0, 10, -8))),
        # Baja el abdomen hasta el suelo y empuja.
        'lay': strike(1.2, abdomen={'rot': ((-22, 0, 0), (-8, 0, 0)), 'pos': ((0, -2, 0), (0, 1, 0))}, body={'rot': ((-10, 0, 0), (-4, 0, 0)), 'pos': ((0, -1, 0), (0, 1, 0))}, h_head={'rot': ((-16, 0, 0), (-26, 0, 0))}),
        # Se desploma y encoge las patas.
        'death': Anim(0.95, 'hold', {'body': {'rot': [(0, REST), (0.3, (-10, 0, 0)), (0.95, (6, 0, 8))], 'pos': [(0, REST), (0.3, (0, 3, 0)), (0.95, (0, -9, 0))]},
                                     **{b: {'rot': [(0, REST), (0.3, (0, 0, 14 * (1 if b[4] == 'r' else -1))), (0.95, (0, 0, 32 * (1 if b[4] == 'r' else -1)))]} for b in pose}}),
    }.items()})
    return queen


def spectral_knight():
    """Una armadura vacía: dentro solo hay llama. Capa rota y un mandoble en la derecha."""
    mats = {'steel': material('metal', ramp('#2a3440', '#5c6c7c', '#a8bccc')), 'dark': skin('#0c1218', '#1c2630', '#303e4a'), 'trim': material('trim', ramp('#5a7488', '#a0c0d0', '#e8f8ff')),
            'flame': material('orb', ramp('#0c6c9c', '#30c8f0', '#d0ffff'), glow=15), 'eyes': eyes('#30c8ff', '#f0ffff', glow=15),
            'cape': material('cloth', ramp('#101c30', '#243c5c', '#40648c'), torn=True), 'edge': material('crystal', ramp('#3890b8', '#90e0f8', '#f4ffff'), animate=False, glow=9)}
    plume = [cube('plume', (0, 42.6 - 1.2 * i, -2.4 + 3 * i), (1.6, 5 - 0.6 * i, 3.2), 'flame') for i in range(4)]
    head = [cube('fire', (0, 36.4, -1), (6, 6.4, 6), 'flame'), cube('helm', (0, 38.4, -0.4), (8.6, 4.6, 8.8), 'steel'), cube('back', (0, 35, 2.4), (8.6, 4, 3.4), 'steel'),
            *twin(cube('cheek', (3.4, 34.4, -2.4), (1.9, 4.8, 5.6), 'steel')), cube('nasal', (0, 35.8, -4.8), (1.4, 5, 0.9), 'trim'), cube('brow', (0, 37.6, -4.9), (8.8, 1.2, 0.9), 'trim'),
            *twin(cube('eye', (1.9, 36.2, -4.4), (2, 1.2, 0.6), 'eyes')), cube('crest', (0, 41.2, 0), (2, 1.6, 9), 'trim'), *plume]
    body = [cube('fire', (0, 24, 0), (8, 14, 4.4), 'flame'), cube('chest', (0, 27.4, 0), (13, 8, 7.4), 'steel'), cube('ridge', (0, 27.4, -3.9), (2, 7.6, 0.9), 'trim'),
            *twin(cube('gap', (3.6, 25.4, -3.9), (2.6, 0.9, 0.5), 'flame')), *twin(cube('gap', (3.6, 27.6, -3.9), (2.6, 0.9, 0.5), 'flame')),
            cube('gorget', (0, 32, 0), (8.6, 2, 6.8), 'trim'), cube('belt', (0, 17.4, 0), (10.6, 2.6, 6.6), 'dark'), cube('buckle', (0, 17.4, -3.5), (2.8, 2.8, 0.8), 'trim'),
            *twin(cube('tasset', (3.8, 13.8, -2.4), (4.4, 5.6, 1.6), 'steel')), *twin(cube('hip', (5.8, 14, 0.4), (1.4, 5, 5), 'steel'))]
    cape = Bone('cape', (0, 31, 4), [cube('mantle', (0, 30.4, 4.4), (13.4, 3, 1.6), 'trim'), cube('cape', (0, 22.6, 4.7), (12.6, 13, 0.9), 'cape')],
                [Bone('cape_2', (0, 16.4, 4.7), [cube('rag', (x, 16.4 - h / 2, 4.7), (2.8, h, 0.8), 'cape') for x, h in ((-4.7, 11), (-1.6, 14), (1.6, 9.4), (4.7, 12.6))])])

    def arm(s, hand=()):
        return Bone('arm_r' if s > 0 else 'arm_l', (7 * s, 30, 0), [
            cube('shoulder', (9 * s, 30.4, 0), (6.4, 5.4, 7), 'steel'), cube('rim', (9 * s, 33.4, 0), (6.8, 1, 7.4), 'trim'),
            *spike('spine', (10.6 * s, 33.6, 0), 4.4, 1.8, 'trim', 'z', -22.5 * s), cube('upper', (8.8 * s, 24.8, 0), (3, 7, 3), 'flame')],
            [Bone('fore_r' if s > 0 else 'fore_l', (8.8 * s, 22, 0), [
                cube('fore', (8.8 * s, 18.4, 0), (4.8, 7.4, 5), 'steel'), cube('cuff', (8.8 * s, 21.8, 0), (5.4, 1.4, 5.6), 'trim'), cube('fist', (8.8 * s, 13.6, 0), (4.4, 3.4, 4.8), 'dark'), *hand])])

    # El mandoble sale del puño hacia delante.
    sword = [cube('grip', (8.8, 13.6, -0.6), (1.4, 1.4, 10), 'dark'), cube('pommel', (8.8, 13.6, 5), (2.2, 2.2, 1.8), 'trim'), cube('guard', (8.8, 13.6, -5.8), (1.8, 8.4, 1.6), 'trim'),
             cube('blade', (8.8, 13.6, -17), (1, 3.8, 21), 'steel'), cube('edge', (8.8, 15.8, -17), (0.5, 0.9, 20), 'edge'), cube('edge', (8.8, 11.4, -17), (0.5, 0.9, 20), 'edge'),
             cube('tip', (8.8, 13.6, -29), (0.8, 2.4, 3.6), 'edge')]

    def leg(s):
        return Bone('leg_r' if s > 0 else 'leg_l', (3 * s, 15, 0), [
            cube('thigh', (3.1 * s, 11.8, 0), (3, 6.4, 3), 'flame'), cube('greave', (3.1 * s, 5.4, 0), (4.8, 7.6, 5), 'steel'), cube('knee', (3.1 * s, 9.6, -2.6), (4, 3, 1.6), 'trim'),
            cube('boot', (3.1 * s, 1.2, -1), (5, 2.4, 7), 'dark')])

    bones = [Bone('body', (0, 16, 0), body, [Bone('h_head', (0, 32.6, 0), head), arm(1, sword), arm(-1), cape, Bone('tag_name', (0, 56, 0))]), leg(1), leg(-1)]
    drape = {'cape': {'rot': wave(3.4, (4, 0, 0), base=(8, 0, 0))}, 'cape_2': {'rot': wave(3.4, (7, 0, 0), base=(6, 0, 0), phase=0.25)}}
    idle = (3.4, {'body': {'pos': wave(3.4, (0, 0.6, 0))}, 'h_head': {'rot': wave(3.4, (2, 6, 0))}, **drape,
                  'arm_r': {'rot': wave(3.4, (3, 0, 1), base=(24, 0, 6))}, 'arm_l': {'rot': wave(3.4, (3, 0, 2), base=(0, 0, -5), phase=0.5)}})
    walk = (1.0, {'leg_r': {'rot': wave(1.0, (32, 0, 0))}, 'leg_l': {'rot': wave(1.0, (32, 0, 0), phase=0.5)}, 'arm_r': {'rot': wave(1.0, (10, 0, 0), phase=0.5, base=(20, 0, 8))},
                  'arm_l': {'rot': wave(1.0, (26, 0, 0))}, 'body': {'rot': wave(1.0, (0, 0, 2), base=(8, 0, 0)), 'pos': wave(1.0, (0, 0.5, 0), times=2)},
                  'cape': {'rot': wave(1.0, (6, 0, 0), base=(26, 0, 0))}, 'cape_2': {'rot': wave(1.0, (9, 0, 0), base=(12, 0, 0), phase=0.25)}})
    cut = (0.6, {'arm_r': {'rot': [(0, REST), (0.22, (-80, 0, 20)), (0.36, (20, 0, -20)), (0.6, REST)]}, 'body': {'rot': [(0, REST), (0.22, (-4, -14, 0)), (0.36, (12, 16, 0)), (0.6, REST)]}})
    knight = mob('spectral_knight', bones, mats, (1.0, 2.6), idle, walk, cut, density=1.5)
    knight.anims.update({
        # Codo atrás, hoja al frente, y estocada.
        'lunge': strike(0.8, arm_r={'rot': ((48, 0, 0), (-68, 0, 0))}, fore_r={'rot': ((-52, 0, 0), (62, 0, 0))}, arm_l={'rot': ((-50, 0, -10), (36, 0, -20))},
                        body={'rot': ((-4, -30, 0), (20, 24, 0)), 'pos': ((0, -1, 3), (0, -2, -6))}, leg_r={'rot': ((24, 0, 0), (-38, 0, 0))}, leg_l={'rot': ((-14, 0, 0), (34, 0, 0))}),
        # Hoja extendida al costado y una vuelta entera.
        'whirl': Anim(1.35, 'once', {'body': {'rot': [(0, REST), (0.55, (6, -40, 0)), (0.86, (6, -40, 0)), (1.0, (6, 150, 0)), (1.12, (4, 320, 0)), (1.35, (0, 360, 0))]},
                                     'arm_r': {'rot': [(0, REST), (0.55, (-30, 0, 74)), (0.86, (-30, 0, 74)), (1.12, (-20, 0, 82)), (1.35, REST)]},
                                     'arm_l': {'rot': [(0, REST), (0.55, (0, 0, -40)), (1.12, (0, 0, -64)), (1.35, REST)]}, 'cape': {'rot': [(0, REST), (0.86, (10, 0, 0)), (1.0, (56, 0, 0)), (1.35, REST)]}}),
        # Aparece encogido, con la hoja en alto, y la baja con las dos manos.
        'vanish': strike(1.0, arm_r={'rot': ((-150, 0, -8), (-22, 0, -8))}, arm_l={'rot': ((-150, 0, 14), (-30, 0, 18))}, body={'rot': ((-14, 0, 0), (26, 0, 0)), 'pos': ((0, 2, 2), (0, -3, -3))},
                         h_head={'rot': ((6, 0, 0), (-14, 0, 0))}, cape={'rot': ((40, 0, 0), (10, 0, 0))}),
        # Carga la hoja de lado a lado: la onda sale del tajo.
        'spectral_wave': strike(1.1, arm_r={'rot': ((-60, 0, 78), (-70, 0, -40))}, arm_l={'rot': ((10, 0, -30), (20, 0, -44))}, body={'rot': ((-4, -44, 0), (12, 44, 0)), 'pos': ((0, 0, 2), (0, -1, -3))},
                                h_head={'rot': ((0, 36, 0), (0, -34, 0))}, cape={'rot': ((12, 0, 0), (44, 0, 0))}),
        # La hoja al cielo, y a tierra: caen las otras.
        'sword_rain': strike(1.4, arm_r={'rot': ((-150, 0, 0), (-14, 0, 0))}, fore_r={'rot': ((62, 0, 0), (76, 0, 0))}, arm_l={'rot': ((-30, 0, -50), (10, 0, -30))}, body={'rot': ((-10, 0, 0), (18, 0, 0)), 'pos': ((0, 1.6, 0), (0, -3, 0))},
                             h_head={'rot': ((-30, 0, 0), (8, 0, 0))}, leg_r={'rot': ((0, 0, 0), (-34, 0, 0))}, leg_l={'rot': ((0, 0, 0), (30, 0, 0))}),
        'death': collapse()})
    return knight


def stone_colossus():
    """Bloques apilados con musgo en las juntas. Los puños le llegan al suelo."""
    mats = {'stone': material('cracked', ramp('#3c3e40', '#6c7072', '#9ca0a0'), energy=ramp('#1c1e1e', '#2a2c2c', '#383a3a')), 'slab': skin('#54585a', '#83888a', '#b0b4b2'),
            'dark': skin('#1e2022', '#35383a', '#505456'), 'moss': skin('#2c421c', '#527434', '#84a852'), 'rune': eyes('#e08020', '#ffe0a0', glow=15),
            'gem': material('orb', ramp('#a84c10', '#f09830', '#fff0b0'), glow=13)}
    head = [cube('block', (0, 36, -8), (10, 8, 9), 'stone'), cube('brow', (0, 39.4, -9), (12, 2.4, 9), 'slab'), cube('jaw', (0, 31.6, -8.6), (8, 2.6, 8), 'dark'),
            *twin(cube('eye', (2.6, 36.8, -12.7), (2.4, 1.2, 0.6), 'rune')), cube('nose', (0, 35, -12.8), (2, 3.6, 1.2), 'slab'), cube('moss', (-1, 41, -7), (8, 1.2, 7), 'moss'), cube('tuft', (-4.6, 38.6, -11), (3, 4, 2), 'moss')]
    body = [cube('chest', (0, 27, 0), (22, 12, 15), 'stone'), cube('yoke', (0, 34.4, 1.6), (25, 4, 13), 'slab'), cube('waist', (0, 18.4, 0), (14, 6.4, 11), 'dark'), cube('hip', (0, 14.4, 0), (17, 4, 12), 'slab'),
            cube('niche', (0, 27, -7.6), (8, 8, 0.8), 'dark'), cube('gem', (0, 27, -8), (4, 4, 1.4), 'gem', axis='z', angle=45), *twin(cube('rune', (6.6, 28.6, -7.7), (1, 5, 0.5), 'rune')), *twin(cube('rune', (7.8, 30.6, -7.7), (3, 1, 0.5), 'rune')),
            cube('moss', (4, 37, 2), (14, 1.4, 11), 'moss'), cube('drape', (8.6, 32.4, -5.4), (5, 6, 1.4), 'moss'), cube('drape', (-6, 22.6, 7.4), (7, 9, 1.2), 'moss'),
            cube('boulder', (-6, 38.4, 4), (8, 5, 8), 'stone', axis='y', angle=22.5), cube('boulder', (5, 39.4, 5), (5, 4.4, 5), 'slab', axis='y', angle=-22.5)]

    def arm(s):
        return Bone('arm_r' if s > 0 else 'arm_l', (12 * s, 33, 0), [
            cube('shoulder', (16 * s, 32.4, 0), (10, 9, 11), 'stone'), cube('cap', (16 * s, 37.4, 0), (11, 2, 12), 'slab' if s > 0 else 'moss'), cube('upper', (16 * s, 24.4, 0), (6.4, 8, 7), 'dark')],
            [Bone('fore_r' if s > 0 else 'fore_l', (16 * s, 21, 0), [
                cube('fore', (16 * s, 15, 0), (10.4, 10, 11), 'stone'), cube('band', (16 * s, 19, 0), (11, 2, 11.6), 'slab'), cube('rune', (16 * s, 15, -5.7), (1, 5, 0.5), 'rune'),
                cube('fist', (16 * s, 5.6, 0), (12, 9, 12), 'slab'), *[cube('knuckle', ((16 + d) * s, 5, -6.4), (3, 5, 1.6), 'dark') for d in (-3.8, 0, 3.8)]])])

    def leg(s):
        return Bone('leg_r' if s > 0 else 'leg_l', (5.4 * s, 14, 0), [cube('thigh', (5.4 * s, 10.6, 0), (7, 6, 8), 'dark'), cube('shin', (5.6 * s, 5, 0), (9, 7, 10), 'stone'), cube('foot', (5.6 * s, 1.2, -1), (10.4, 2.4, 12), 'slab')])

    bones = [Bone('body', (0, 15, 0), body, [Bone('h_head', (0, 33, -5), head), arm(1), arm(-1), Bone('tag_name', (0, 56, 0))]), leg(1), leg(-1)]
    idle = (5.0, {'body': {'rot': wave(5.0, (1.2, 0, 0)), 'pos': wave(5.0, (0, 0.3, 0))}, 'h_head': {'rot': wave(5.0, (1, 8, 0))},
                  'arm_r': {'rot': wave(5.0, (2, 0, 1), base=(0, 0, 2))}, 'arm_l': {'rot': wave(5.0, (2, 0, 1), base=(0, 0, -2), phase=0.5)}})
    walk = (2.0, {'leg_r': {'rot': wave(2.0, (22, 0, 0))}, 'leg_l': {'rot': wave(2.0, (22, 0, 0), phase=0.5)}, 'arm_r': {'rot': wave(2.0, (16, 0, 0), phase=0.5, base=(-4, 0, 3))},
                  'arm_l': {'rot': wave(2.0, (16, 0, 0), base=(-4, 0, -3))}, 'body': {'rot': wave(2.0, (0, 0, 5), base=(5, 0, 0)), 'pos': wave(2.0, (0, 1, 0), times=2)}})
    punch = (0.7, {'arm_r': {'rot': [(0, REST), (0.26, (50, 0, 14)), (0.42, (-84, 0, -6)), (0.7, REST)]}, 'body': {'rot': [(0, REST), (0.26, (-2, -18, 0)), (0.42, (12, 16, 0)), (0.7, REST)]}})
    colossus = mob('stone_colossus', bones, mats, (1.9, 2.7), idle, walk, punch, density=1.5)
    colossus.anims.update({
        # Los dos puños muy arriba, aguanta, y al suelo.
        'slam': strike(1.8, arm_r={'rot': ((-172, 0, -8), (-40, 0, 6))}, arm_l={'rot': ((-172, 0, 8), (-40, 0, -6))}, body={'rot': ((-16, 0, 0), (34, 0, 0)), 'pos': ((0, 1, 1), (0, -2, -3))}, h_head={'rot': ((-18, 0, 0), (-12, 0, 0))}),
        # Pisa con todo el peso: el suelo salta lejos de él.
        'quake': strike(1.6, leg_r={'rot': ((-64, 0, 0), (-4, 0, 0)), 'pos': ((0, 6, -1), (0, 0, 0))}, arm_r={'rot': ((-16, 0, 52), (-10, 0, 16))}, arm_l={'rot': ((-16, 0, -52), (-10, 0, -16))},
                        body={'rot': ((-10, 0, 9), (18, 0, 0)), 'pos': ((0, 0.8, 0), (0, -2, 0))}),
        # Arranca una roca del suelo y la lanza hacia arriba.
        'boulders': strike(1.7, arm_r={'rot': ((24, 0, 10), (-168, 0, 8))}, arm_l={'rot': ((24, 0, -10), (-168, 0, -8))}, body={'rot': ((40, 0, 0), (-18, 0, 0)), 'pos': ((0, -3, -2), (0, 1.4, 1))}, h_head={'rot': ((-20, 0, 0), (-24, 0, 0))}),
        # Brazo derecho atrás y barrido a ras de suelo.
        'sweep': strike(1.4, arm_r={'rot': ((-50, 0, 74), (-74, 0, -40))}, arm_l={'rot': ((10, 0, -14), (26, 0, -20))}, body={'rot': ((6, 44, 0), (12, -46, 0))}, h_head={'rot': ((0, -36, 0), (0, 36, 0))}),
        'death': collapse()})
    return colossus


def void_devourer():
    """Una masa oscura que flota, abierta por una boca vertical, con anillos que giran y ojos por todas partes."""
    mats = {'void': skin('#07040c', '#150c22', '#2a1a40'), 'flesh': skin('#1c0c2c', '#3a1c56', '#603488'), 'maw': material('orb', ramp('#5a0c8c', '#b038f0', '#f0b8ff'), glow=15), 'eyes': eyes('#b040ff', '#ffe0ff', glow=15),
            'tooth': material('bone', ramp('#6c6480', '#b4a8c8', '#f0e8fc')), 'ring': material('rune', ramp('#141020', '#2c2442', '#4c4068'), energy=ramp('#5a18a0', '#a848f0', '#e8b0ff'), glow=9)}
    core = [cube('mass', (0, 27, 1), (18, 22, 15), 'void'), cube('crown', (0, 39.4, 1.6), (12, 4, 11), 'flesh'), cube('belly', (0, 14.6, 1), (12, 5, 11), 'flesh'), cube('hump', (0, 29, 9.4), (13, 15, 3.4), 'flesh'),
            cube('throat', (0, 27, -6.6), (6, 18, 0.8), 'maw'), *[cube('eye', p, (z, z, 0.7), 'eyes') for p, z in (((-7, 34.4, -6.8), 2.6), ((-6.4, 21, -6.8), 1.8), ((6.8, 31.6, -6.8), 2), ((7, 23.6, -6.8), 2.8), ((-7.4, 27.4, -6.8), 1.4))],
            *[p for x, h, a in ((-4, 8, 22.5), (0, 11, 0), (4, 8, -22.5)) for p in spike('horn', (x, 40.4, 1), h, 2.6, 'flesh', 'z', a)]]

    def lip(s):
        """Media boca: se abre girando hacia su lado."""
        return Bone('lip_r' if s > 0 else 'lip_l', (5 * s, 27, -6), [cube('lip', (3.8 * s, 27, -7.8), (3, 20, 2.8), 'flesh'),
                    *[cube('tooth', (1.6 * s, 19.6 + 3.6 * i + (0.9 if s > 0 else 0), -8.4), (2.6, 1.4, 1.2), 'tooth') for i in range(5)]])

    def arm(s):
        x = 10 * s
        return Bone('arm_r' if s > 0 else 'arm_l', (x, 31, 0), [limb('upper', (x, 31, 0), (19 * s, 24, 0), 4, 'flesh'), cube('elbow', (19 * s, 24, 0), (5, 5, 5), 'void')],
                    [Bone('fore_r' if s > 0 else 'fore_l', (19 * s, 24, 0), [limb('fore', (19 * s, 24, 0), (19 * s, 13, -7), 3.4, 'void'), cube('palm', (19 * s, 12, -7.6), (5, 3.4, 5), 'flesh'), cube('orb', (19 * s, 10, -8), (2.4, 2.4, 2.4), 'maw'),
                          *[limb('claw', ((19 + d) * s, 11, -8.6), ((19 + d) * s, 5, -11), 1.3, 'tooth') for d in (-1.9, 0, 1.9)]])])

    tails = [Bone(f'tail_{i}', (x, 13, z), [cube('root', (x, 9.6, z), (3.6, 7, 3.6), 'flesh'), cube('tip', (x, 4, z), (2, 6, 2), 'void')]) for i, (x, z) in enumerate(((-4, -2), (4, -2), (-3, 5), (3, 5)))]
    # Los anillos no cuelgan de la cabeza: giran solos alrededor del cuerpo.
    halo = Bone('ring_a', (0, 27, 1), [Part('shard', (x - w / 2, 25.4, z - d / 2), (x + w / 2, 28.6, z + d / 2), 'ring') for x, z, w, d in ((0, -20, 14, 2.4), (0, 22, 14, 2.4), (-21, 1, 2.4, 14), (21, 1, 2.4, 14))])
    crown = Bone('ring_b', (0, 47, 1), [Part('shard', (x - 1.4, 45, z - 1.4), (x + 1.4, 49, z + 1.4), 'ring') for x, z in ((0, -10), (0, 12), (-11, 1), (11, 1))])
    bones = [Bone('body', (0, 20, 0), core, [lip(1), lip(-1), arm(1), arm(-1), *tails, Bone('tag_name', (0, 62, 0))]), halo, crown]

    def rings(length, turns=1):
        """Vuelta entera en cada bucle, y los huesos que flotan."""
        return {'ring_a': {'rot': spin(length)}, 'ring_b': {'rot': spin(length, direction=-1)},
                **{f'tail_{i}': {'rot': wave(length, (12, 0, 6), phase=i / 4, times=turns)} for i in range(4)}}

    idle = (4.0, {**rings(4.0), 'body': {'pos': wave(4.0, (0, 1.4, 0))}, 'lip_r': {'rot': wave(4.0, (0, 6, 0))}, 'lip_l': {'rot': wave(4.0, (0, -6, 0))},
                  'arm_r': {'rot': wave(4.0, (4, 0, 4))}, 'arm_l': {'rot': wave(4.0, (4, 0, -4), phase=0.25)}})
    walk = (2.0, {**rings(2.0), 'body': {'pos': wave(2.0, (0, 1.4, 0)), 'rot': wave(2.0, (0, 0, 3), base=(12, 0, 0))}, 'arm_r': {'rot': wave(2.0, (10, 0, 4), base=(14, 0, 0))}, 'arm_l': {'rot': wave(2.0, (10, 0, -4), base=(14, 0, 0), phase=0.5)}})
    claw = (0.6, {'arm_r': {'rot': [(0, REST), (0.22, (-110, 0, 20)), (0.36, (-20, 0, -20)), (0.6, REST)]}, 'body': {'rot': [(0, REST), (0.22, (-6, -14, 0)), (0.36, (14, 14, 0)), (0.6, REST)]}})
    devourer = mob('void_devourer', bones, mats, (1.7, 2.9), idle, walk, claw, density=1.5)

    def gape(load, hit):
        return {'lip_r': {'rot': ((0, load, 0), (0, hit, 0))}, 'lip_l': {'rot': ((0, -load, 0), (0, -hit, 0))}}

    devourer.anims.update({
        # Las dos garras rasgan el aire hacia los lados.
        'rift': strike(1.2, arm_r={'rot': ((-90, 0, -50), (-80, 0, 60))}, arm_l={'rot': ((-90, 0, 50), (-80, 0, -60))}, body={'rot': ((14, 0, 0), (-12, 0, 0)), 'pos': ((0, -1, 0), (0, 3, 0))}, ring_b={'rot': ((0, 90, 0), (0, 200, 0))}, **gape(6, 40)),
        # Abre los brazos y la boca, y tira de todo hacia dentro.
        'drag': strike(1.3, arm_r={'rot': ((-60, 0, 60), (-70, 0, -50))}, arm_l={'rot': ((-60, 0, -60), (-70, 0, 50))}, body={'rot': ((-18, 0, 0), (12, 0, 0)), 'pos': ((0, 3, -2), (0, 0, 3))}, ring_a={'rot': ((0, 120, 0), (0, 240, 0))}, **gape(50, 30)),
        # Se echa atrás con la boca abierta y muerde.
        'maw': strike(1.1, body={'rot': ((-22, 0, 0), (26, 0, 0)), 'pos': ((0, 2, 6), (0, -2, -9))}, arm_r={'rot': ((30, 0, 30), (-40, 0, -10))}, arm_l={'rot': ((30, 0, -30), (-40, 0, 10))}, **gape(64, -6)),
        # Se abre de par en par y el rayo sale de la garganta.
        'ray': strike(1.2, body={'rot': ((12, 0, 0), (-8, 0, 0)), 'pos': ((0, -1, 2), (0, 1, 3))}, arm_r={'rot': ((-30, 0, -20), (24, 0, 40))}, arm_l={'rot': ((-30, 0, 20), (24, 0, -40))}, ring_a={'rot': ((0, 90, 0), (0, 180, 0))}, **gape(4, 72)),
        # Sale de la nada encogido y golpea con las dos garras.
        'swap': strike(1.2, arm_r={'rot': ((-160, 0, 10), (-30, 0, -14))}, arm_l={'rot': ((-160, 0, -10), (-30, 0, 14))}, body={'rot': ((-14, 0, 0), (30, 0, 0)), 'pos': ((0, 5, 2), (0, -3, -4))}, **gape(10, 46)),
        # Se hunde sobre sí mismo.
        'death': Anim(0.95, 'hold', {'body': {'rot': [(0, REST), (0.4, (-20, 0, 0)), (0.95, (40, 0, 20))], 'pos': [(0, REST), (0.3, (0, 4, 0)), (0.95, (0, -12, 0))]}, 'arm_r': {'rot': [(0, REST), (0.95, (-30, 0, -30))]}, 'arm_l': {'rot': [(0, REST), (0.95, (-30, 0, 30))]},
                                     'lip_r': {'rot': [(0, REST), (0.95, (0, 60, 0))]}, 'lip_l': {'rot': [(0, REST), (0.95, (0, -60, 0))]}, 'ring_a': {'pos': [(0, REST), (0.95, (0, -24, 0))], 'rot': [(0, REST), (0.95, (0, 60, 0))]}, 'ring_b': {'pos': [(0, REST), (0.95, (0, -44, 0))]}})})
    return devourer


MODELS = [lit(make()) for make in (glacial_titan, arachnid_queen, spectral_knight, stone_colossus, void_devourer)]
