"""
Los modelos de las criaturas originales de RPGRoll-Mobs (1.6.0). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/mobs/originales.py --out build/originales --targets fmm

y los .bbmodel van a mobs/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque. La caja es la del
modelo, no la de su base: el clic y el golpe llegan a lo que se ve.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from camuflaje import eyes, fixed
from creepers import skin, spike, twin
from familias import mob
from fauna import beast, fur, squid
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll originales'


def cervid(name, mats, antlers, on_head=(), on_body=(), extra=()):
    """Materiales: coat, back, cream, leg, nose, hoof, eyes y los de las astas."""
    head = [limb('neck', (0, 19.4, -7), (0, 26.4, -10.4), 4.4, 'coat'), limb('throat', (0, 18, -8.6), (0, 24.4, -12), 2.6, 'cream'),
            cube('skull', (0, 28, -11.6), (5, 5, 5.6), 'coat'), cube('crown', (0, 30.6, -11.2), (4, 0.7, 4.6), 'back'), cube('snout', (0, 26.8, -15.6), (3.2, 3, 3.6), 'coat'),
            cube('chin', (0, 25.4, -15.2), (2.6, 1, 3), 'cream'), cube('nose', (0, 27.6, -17.6), (2, 1.4, 0.6), 'nose'), *twin(cube('eye', (2.6, 28.8, -12.8), (0.4, 1.5, 1.5), 'eyes')),
            *twin(cube('ear', (4.6, 29.8, -9.8), (4, 2.2, 1), 'coat', axis='z', angle=22.5)), *twin(cube('ear_in', (4.7, 29.7, -10.4), (2.8, 1.2, 0.3), 'cream', axis='z', angle=22.5)),
            *antlers, *on_head]
    body = [cube('barrel', (0, 17.4, 0.6), (7.2, 7, 15.6), 'coat'), cube('chest', (0, 16.8, -6.6), (6.2, 7.2, 3), 'coat'), cube('back', (0, 21.1, 0.8), (4.6, 0.8, 14.4), 'back'), cube('rump', (0, 18.4, 7.4), (7.8, 6.4, 4), 'coat'),
            cube('belly', (0, 13.8, 0.6), (5.4, 0.8, 12.4), 'cream'), cube('patch', (0, 18, 9.6), (5.4, 5, 0.6), 'cream'), *on_body]
    tail = Bone('tail', (0, 20.4, 9.4), [cube('tail', (0, 18.8, 10.4), (2.2, 4, 1.4), 'back'), cube('under', (0, 18.4, 10), (1.6, 3.8, 0.7), 'cream')])

    def leg(x, z, s):
        return [cube('thigh', (x, 12, z), (2.8, 5.4, 3.8 if z > 0 else 3.2), 'coat'), cube('shank', (x, 6, z + 0.2), (1.8, 8.4, 2), 'leg'), cube('joint', (x, 6.4, z + 0.2), (2.2, 1.8, 2.4), 'leg'), cube('hoof', (x, 0.9, z), (2.2, 1.8, 2.8), 'hoof')]

    return beast(name, mats, (0.9, 1.7), body, head, leg, neck=(0, 19, -6.6), hips=14, spread=(2.3, -5.4, 6.6), extra=[tail, *extra], step=0.8, swing=30,
                 tracks={'tail': {'rot': wave(4.0, (0, 0, 14), times=2)}, 'h_head': {'rot': wave(4.0, (4, 10, 0))}})


def deer():
    mats = {'coat': fur('#6a3c1c', '#a8683a', '#d49a66'), 'back': fur('#4a2812', '#7c4a26', '#a8703e'), 'cream': fur('#b8a488', '#e8dcc4', '#fffaf0'), 'leg': fur('#4c2c16', '#7a4c2a', '#a0703e'),
            'nose': skin('#141010', '#2e2624', '#54484a'), 'antler': material('bone', ramp('#6c5236', '#b09468', '#e8d8b4')), 'hoof': skin('#16100c', '#342a22', '#544638'), 'eyes': eyes('#0c0604', '#3c2412', glow=0)}
    # Vara principal, y las puntas hacia delante y hacia arriba.
    return cervid('deer', mats, [*twin(limb('beam', (1.6, 30.4, -10.4), (4.4, 35, -10.4), 1.4, 'antler')), *twin(limb('beam', (4.3, 34.8, -10.4), (7, 38, -10.4), 1.2, 'antler')), *twin(limb('beam', (6.9, 37.8, -10.4), (6.5, 42.6, -10.4), 1, 'antler')),
                                 *twin(limb('tine', (2.4, 32, -10.4), (2.4, 34, -14.4), 1, 'antler')), *twin(limb('tine', (4.4, 35, -10.4), (4.4, 39.4, -12), 1, 'antler')), *twin(limb('tine', (7, 38, -10.4), (9.4, 40.8, -10.4), 0.9, 'antler'))])


def crawler(name, mats, size, body, head, jaw, tail, leg, neck, hips, rows, step=1.0, extra=(), tracks=None):
    """Cuatro patas abiertas y cola larga: huesos jaw, tail_a, tail_b y tail_c. hips: (x, y); rows: z de cada par; leg(z, s) da sus piezas."""
    bones = [Bone('body', (0, 5, 0), body, [Bone('h_head', neck, head, [jaw]), tail, *extra, Bone('tag_name', (0, 20, 0))])]
    for mark, s in (('r', 1), ('l', -1)):
        for end_, z in zip('fb', rows):
            bones.append(Bone(f'leg_{end_}{mark}', (hips[0] * s, hips[1], z), leg(z, s)))

    def sway(length, angle):
        return {bone: {'rot': wave(length, (0, angle * k, 0), phase=-0.14 * i)} for i, (bone, k) in enumerate((('tail_a', 0.7), ('tail_b', 1), ('tail_c', 1.2)))}

    gait = {'leg_fr': 0.0, 'leg_bl': 0.0, 'leg_fl': 0.5, 'leg_br': 0.5}
    return mob(name, bones, mats, size,
               idle=(5.0, {**sway(5.0, 5), 'body': {'pos': wave(5.0, (0, 0.2, 0))}, 'jaw': {'rot': [(0, (0, 0, 0)), (3.4, (0, 0, 0)), (4.0, (14, 0, 0)), (4.6, (14, 0, 0)), (5.0, (0, 0, 0))]}, **(tracks or {})}),
               walk=(step, {**sway(step, 16), **{b: {'rot': wave(step, (24, 0, 0), phase=p)} for b, p in gait.items()}, 'body': {'rot': wave(step, (0, 4, 0))}}),
               attack=(0.5, {'jaw': {'rot': [(0, (0, 0, 0)), (0.18, (38, 0, 0)), (0.28, (0, 0, 0)), (0.5, (0, 0, 0))]}, 'h_head': {'rot': [(0, (0, 0, 0)), (0.18, (-18, 0, 0)), (0.28, (4, 0, 0)), (0.5, (0, 0, 0))]},
                             'body': {'pos': [(0, (0, 0, 0)), (0.18, (0, 0, 1.5)), (0.28, (0, 0.6, -5)), (0.5, (0, 0, 0))]}, 'tail_a': {'rot': [(0, (0, 0, 0)), (0.28, (0, 20, 0)), (0.5, (0, 0, 0))]}}))


def crocodile():
    mats = {'scale': skin('#26341a', '#465a2c', '#74864a'), 'plate': skin('#182412', '#324420', '#566838'), 'belly': skin('#8c8458', '#c4bc88', '#ece4b8'), 'gum': skin('#6c3434', '#a85c54', '#d89080'),
            'tooth': material('bone', ramp('#a89c78', '#e8e0c4', '#ffffff')), 'claw': material('bone', ramp('#1c1a14', '#403a2c', '#6c6450')), 'eyes': eyes('#7c5c04', '#f4c820', glow=6)}
    z_teeth = (-19.6, -17.4, -15.2, -13)
    head = [cube('skull', (0, 6.6, -10.4), (8, 4.4, 5.6), 'scale'), cube('snout', (0, 6, -16.6), (5.2, 2.6, 7.6), 'scale'), cube('nostrils', (0, 7.6, -19.4), (3, 0.9, 1.6), 'plate'), cube('ridge', (0, 7.5, -15), (1.6, 0.6, 5.6), 'plate'),
            cube('palate', (0, 4.6, -15), (4.4, 0.4, 9), 'gum'), *twin(cube('socket', (2.6, 9, -10.8), (2.2, 1.8, 2.8), 'plate')), *twin(cube('eye', (3.75, 9, -11), (0.3, 1.2, 1.4), 'eyes')),
            *[t for i, z in enumerate(z_teeth) for t in twin(cube('tooth', (2.5, 4.3, z), (0.5, 1.5 if i % 2 == 0 else 1, 0.6), 'tooth'))]]
    jaw = Bone('jaw', (0, 4.4, -8.6), [cube('jaw', (0, 3.5, -14.2), (4.8, 1.4, 11.4), 'belly'), cube('tongue', (0, 4.3, -13.4), (3, 0.3, 7), 'gum'),
                                      *[t for z in (-18.5, -16.3, -14.1) for t in twin(cube('tooth', (2.1, 4.6, z), (0.5, 1, 0.5), 'tooth'))]])
    body = [cube('barrel', (0, 5.8, -0.4), (10.4, 5.4, 13.4), 'scale'), cube('neck', (0, 6, -7.2), (8.6, 4.6, 3), 'scale'), cube('belly', (0, 2.8, -0.6), (8.6, 1, 13), 'belly'),
            *[p for z in (-6, -3.2, -0.4, 2.4, 5) for p in twin(cube('scute', (2, 9, z), (1.6, 1.2, 1.8), 'plate'))], *[p for z in (-4.6, -1, 2.6) for p in twin(cube('scute', (4.6, 8.6, z), (1.2, 0.8, 1.6), 'plate'))]]
    tail = Bone('tail_a', (0, 5.8, 6), [cube('tail', (0, 5.6, 9.2), (7, 4.4, 7), 'scale'), *[p for z in (8, 11) for p in twin(cube('crest', (1.6, 8.4, z), (0.9, 1.7, 1.8), 'plate'))]], [
        Bone('tail_b', (0, 5.4, 12.4), [cube('tail', (0, 5.2, 15.4), (4.4, 3.6, 6.4), 'scale'), *[cube('crest', (0, 7.9, z), (0.9, 2, 1.9), 'plate') for z in (14, 16.8)]], [
            Bone('tail_c', (0, 5, 18.2), [cube('tail', (0, 4.9, 21), (2.2, 2.8, 6), 'scale'), *[cube('crest', (0, 7, z), (0.8, 1.8, 1.7), 'plate') for z in (19.4, 22)]])])])

    def leg(z, s):
        return [cube('thigh', (6 * s, 4.6, z), (3.6, 3.2, 3.6), 'scale'), cube('shin', (7.2 * s, 2.2, z), (2.4, 3, 2.6), 'scale'), cube('foot', (7.6 * s, 0.6, z - 0.8), (3.2, 1.2, 4), 'plate'),
                *[cube('claw', (x * s, 0.4, z - 3), (0.6, 0.6, 0.9), 'claw') for x in (6.6, 7.6, 8.6)]]

    return crawler('crocodile', mats, (1.3, 0.8), body, head, jaw, tail, leg, neck=(0, 6, -8), hips=(4.8, 5), rows=(-4.4, 4))


def fowl(name, mats, size, body, head, tail, wing, leg, neck, hips, look, reach=1.9, beat=0.6, pitch=32, tag=22):
    """Ave que se posa y vuela: wing(s) es el hueso wing_r o wing_l, plegado hacia abajo, y leg(s) las piezas de cada pata."""
    sides = (('r', 1), ('l', -1))
    bones = [Bone('body', (0, 5, 0), body, [Bone('h_head', neck, head), wing(1), wing(-1), tail, Bone('tag_name', (0, tag, 0))]),
             *[Bone(f'leg_{m}', (hips[0] * s, *hips[1:]), leg(s)) for m, s in sides]]

    # Abiertas miden reach veces lo que plegadas.
    def flap(length, low, high):
        return {f'wing_{m}': {'rot': [(0, (0, 0, high * s)), (length / 2, (0, 0, low * s)), (length, (0, 0, high * s))], 'scale': fixed((1, reach, 1), length)} for m, s in sides}

    flight = {**flap(beat, 62, 118), 'body': {'rot': fixed((pitch, 0, 0), beat), 'pos': wave(beat, (0, 0.5, 0))}, 'h_head': {'rot': fixed((6 - pitch, 0, 0), beat)},
              **{f'leg_{m}': {'rot': fixed((50, 0, 0), beat), 'pos': fixed((0, 1, 0.6), beat)} for m in 'rl'}}
    claws = {**{f'wing_{m}': {'rot': [(0, (0, 0, 0)), (0.15, (0, 0, 110 * s)), (0.35, (0, 0, 60 * s)), (0.5, (0, 0, 0))]} for m, s in sides},
             'body': {'rot': [(0, (0, 0, 0)), (0.2, (-24, 0, 0)), (0.5, (0, 0, 0))]}, **{f'leg_{m}': {'rot': [(0, (0, 0, 0)), (0.2, (-60, 0, 0)), (0.5, (0, 0, 0))]} for m in 'rl'}}
    return mob(name, bones, mats, size, density=2.0, idle=(6.0, {'body': {'pos': wave(6.0, (0, 0.12, 0), times=2)}, 'h_head': {'rot': look}}), walk=(beat, flight), attack=(0.5, claws))


def owl():
    mats = {'plume': fur('#4a3826', '#80664a', '#b49a78'), 'dark': fur('#2c2018', '#54402e', '#7c644a'), 'breast': fur('#94805e', '#d0bc94', '#f4e8cc'), 'disc': fur('#a89878', '#e4d8bc', '#fffaec'),
            'beak': material('bone', ramp('#2c2418', '#5c4e34', '#948058')), 'talon': material('bone', ramp('#1c1814', '#443a2c', '#70624a')), 'eyes': eyes('#b04c04', '#ffac1c', glow=9), 'pupil': material('flat', ramp('#080604', '#181210'))}
    head = [cube('skull', (0, 12.4, 0), (8, 6.2, 6.4), 'plume'), cube('crown', (0, 15.7, 0.4), (6, 0.8, 5), 'dark'), *twin(cube('disc', (1.95, 12.4, -3.4), (3.7, 4.8, 0.7), 'disc')), *twin(cube('rim', (4, 12.4, -3.1), (0.7, 5.2, 0.8), 'dark')),
            cube('brow', (0, 14.6, -3.9), (1.2, 2, 0.5), 'dark'), *twin(cube('brow', (2, 15.1, -3.8), (3.2, 0.8, 0.6), 'dark')), *twin(cube('eye', (1.9, 12.8, -3.85), (2, 2, 0.3), 'eyes')), *twin(cube('pupil', (1.9, 12.8, -4.05), (0.9, 1.1, 0.2), 'pupil')),
            cube('beak', (0, 11.4, -4.1), (0.9, 1.6, 0.9), 'beak'), *[p for s in (1, -1) for p in spike('tuft', (3 * s, 15.2, -1), 3, 1.3, 'dark', 'z', -20 * s)]]
    body = [cube('barrel', (0, 6.2, 0.4), (6.6, 7.2, 5.8), 'plume'), cube('breast', (0, 6, -2.7), (5.4, 6.4, 0.8), 'breast'), *[cube('bar', (x, y, -3.15), (1.3, 0.6, 0.3), 'dark') for x, y in ((-1.5, 7.8), (1.5, 7.8), (0, 6.4), (-1.5, 5), (1.5, 5))],
            cube('rump', (0, 3.2, 1), (5, 1.6, 4.4), 'plume')]
    tail = Bone('tail', (0, 4, 2.8), [cube('fan', (0, 2.6, 4.2), (4.6, 0.8, 4.6), 'dark', axis='x', angle=-30), cube('fan', (0, 3.1, 4), (3.2, 0.7, 4), 'plume', axis='x', angle=-30)])

    def wing(s):
        return Bone('wing_r' if s > 0 else 'wing_l', (3.4 * s, 9.2, 0.4), [
            cube('wing', (3.9 * s, 6.6, 0.4), (1, 5.6, 5.4), 'plume'), cube('quill', (4 * s, 3.4, 1), (0.8, 2.4, 4.4), 'dark'), cube('bar', (4.5 * s, 5.4, 0.6), (0.3, 0.8, 4.8), 'breast'), cube('bar', (4.5 * s, 7.4, 0.6), (0.3, 0.8, 4.8), 'dark')])

    def leg(s):
        return [cube('boot', (1.7 * s, 1.8, 0), (2, 2.4, 2.2), 'breast'), cube('foot', (1.7 * s, 0.4, -0.5), (2, 0.8, 2.6), 'talon')]

    look = [(0, (0, 0, 0)), (1.6, (0, 0, 0)), (2.0, (0, 70, 0)), (3.2, (0, 70, 0)), (3.5, (0, 70, 16)), (4.2, (0, 70, 16)), (4.8, (0, 0, 0)), (6.0, (0, 0, 0))]
    return fowl('owl', mats, (0.6, 1.0), body, head, tail, wing, leg, neck=(0, 9.8, 0), hips=(1.7, 3, 0), look=look)


def boar():
    mats = {'coat': fur('#2c2018', '#55402e', '#86684a'), 'bristle': fur('#140e0a', '#2e221a', '#54422f'), 'under': fur('#4a3828', '#7c624a', '#a88c6c'), 'snout': skin('#5c4038', '#8c6658', '#bc9484'),
            'tusk': material('bone', ramp('#a89870', '#ece0c0', '#ffffff')), 'hoof': skin('#100c0a', '#2a2220', '#4a3e38'), 'eyes': eyes('#1c0804', '#7c3010', glow=0)}
    head = [cube('skull', (0, 14.6, -12.4), (8, 8.4, 6.4), 'coat'), cube('bridge', (0, 14.6, -16.6), (5.2, 5, 4), 'coat'), cube('snout', (0, 12.6, -19), (4.6, 4.4, 5), 'under'), cube('disc', (0, 12.6, -21.8), (5.2, 4.2, 0.9), 'snout'),
            *twin(cube('nostril', (1.2, 12.8, -22.3), (1, 1.4, 0.3), 'hoof')), cube('chin', (0, 10.2, -16.6), (4, 1.4, 6.4), 'under'), *twin(cube('jowl', (4, 12.8, -12.6), (1.4, 4.6, 4.6), 'bristle')),
            *twin(limb('tusk', (2.2, 10.8, -19), (4.2, 11.2, -19), 1.2, 'tusk')), *twin(limb('tusk', (4, 10.9, -19), (4.6, 14.6, -19), 0.9, 'tusk')),
            *twin(cube('eye', (4.05, 16, -13.8), (0.4, 1.2, 1.2), 'eyes')), *twin(cube('ear', (3.6, 20, -10.8), (2.6, 3.8, 1.2), 'bristle', axis='z', angle=-22.5)), *spike('mane', (0, 18, -12.6), 4, 1.8, 'bristle', 'x', 22.5)]
    body = [cube('shoulders', (0, 15, -4.8), (11.4, 12, 10.4), 'coat'), cube('hump', (0, 21.4, -5), (6.4, 1.6, 9), 'bristle'), cube('barrel', (0, 13.6, 4), (10, 10, 11), 'coat'), cube('rump', (0, 13.4, 9.6), (8.8, 8.4, 3), 'coat'),
            cube('belly', (0, 8.4, 1), (8, 1.2, 16), 'under'), cube('spine', (0, 18.9, 5), (4, 1, 10), 'bristle'), *[p for z, y, h in ((-9, 21.4, 4.4), (-6, 21.8, 5), (-3, 21.8, 4.8), (0, 20.6, 4.6), (3, 19, 4), (6, 18.8, 3.4)) for p in spike('mane', (0, y, z), h, 2, 'bristle', 'x', 22.5)],
            *twin(cube('tuft', (5.9, 12.4, -5), (0.8, 6, 7), 'bristle'))]
    tail = Bone('tail', (0, 16, 11), [cube('tail', (0, 13.4, 11.6), (1, 5.4, 1), 'coat'), cube('brush', (0, 10.2, 11.6), (1.8, 2.2, 1.8), 'bristle')])

    def leg(x, z, s):
        return [cube('thigh', (x, 8.2, z), (4.4, 6, 5), 'coat'), cube('shank', (x, 3.8, z), (2.8, 5, 3), 'bristle'), cube('hoof', (x, 0.9, z - 0.2), (3, 1.8, 3.6), 'hoof')]

    gore = {'h_head': {'rot': [(0, (0, 0, 0)), (0.18, (26, 0, 0)), (0.3, (-34, 0, 0)), (0.5, (0, 0, 0))]}, 'body': {'pos': [(0, (0, 0, 0)), (0.3, (0, 0.6, -5)), (0.5, (0, 0, 0))]}}
    return beast('boar', mats, (1.4, 1.4), body, head, leg, neck=(0, 15.6, -9.6), hips=9.6, spread=(3.6, -6.2, 7.2), attack=gore, extra=[tail], step=0.7, swing=32, tracks={'tail': {'rot': wave(4.0, (0, 0, 22), times=3)}})


def raccoon():
    mats = {'coat': fur('#3c3a3a', '#6c6866', '#a09a94'), 'back': fur('#242222', '#464342', '#6c6866'), 'mask': fur('#0c0a0c', '#201c20', '#3c363c'), 'white': fur('#a4a09a', '#e0dcd4', '#ffffff'), 'nose': skin('#08080a', '#1c1a1e', '#38343a'), 'eyes': eyes('#0c0808', '#d8a040', glow=4)}
    head = [cube('skull', (0, 9.6, -7.4), (7.8, 6, 5.2), 'coat'), *twin(cube('cheek', (3.9, 8, -7.4), (1.4, 3.4, 3.6), 'white')), *twin(cube('mask', (2.3, 9.2, -10.2), (3.4, 2.2, 0.5), 'mask')), *twin(cube('brow', (2.4, 10.9, -10.2), (3, 0.9, 0.5), 'white')), cube('stripe', (0, 10.8, -10.2), (1.2, 3, 0.5), 'mask'),
            cube('snout', (0, 7.8, -10.9), (3.2, 2.4, 1.8), 'white'), cube('bridge', (0, 9.1, -10.8), (1.6, 0.6, 1.6), 'mask'), cube('nose', (0, 8.7, -11.9), (1.4, 1, 0.5), 'nose'), *twin(cube('eye', (2, 9.4, -10.5), (1.1, 1.1, 0.3), 'eyes')),
            *twin(cube('ear', (2.9, 13, -6.8), (2.4, 2.4, 1.1), 'back')), *twin(cube('ear_in', (2.9, 13, -7.5), (1.4, 1.5, 0.3), 'white'))]
    body = [cube('barrel', (0, 7.6, 0), (6.6, 6.2, 10), 'coat'), cube('rump', (0, 8, 4), (7.6, 7, 5.4), 'coat'), cube('back', (0, 11.2, 2), (4, 1, 8.4), 'back'), cube('chest', (0, 6.8, -4.8), (5, 4.4, 1.6), 'white'), cube('belly', (0, 4.4, 1), (5.2, 0.8, 8.6), 'back')]
    rings = [Bone('brush', (0, 8.4, 11), [cube('ring', (0, 8.2, 12 + 2.1 * i), (w, w, 2.2), m) for i, (w, m) in enumerate(((4.4, 'coat'), (4.4, 'mask'), (4, 'coat'), (3, 'mask')))])]
    tail = Bone('tail', (0, 8.6, 6.2), [cube('ring', (0, 8.4, 7.6), (3.2, 3.2, 2.4), 'coat'), cube('ring', (0, 8.3, 9.9), (4, 4, 2.2), 'mask')], rings)

    def leg(x, z, s):
        return [cube('leg', (x, 3.4, z), (2.2, 4.6, 2.4), 'coat'), cube('sock', (x, 1.6, z - 0.1), (2.3, 2, 2.5), 'mask'), cube('paw', (x, 0.5, z - 0.8), (2.4, 1, 3.4), 'mask')]

    grab = {'body': {'rot': [(0, (0, 0, 0)), (0.18, (-26, 0, 0)), (0.32, (8, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.18, (0, 1, 1)), (0.32, (0, 0, -3)), (0.5, (0, 0, 0))]},
            **{f'leg_f{m}': {'rot': [(0, (0, 0, 0)), (0.18, (-70, 0, 0)), (0.32, (-20, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.18, (0, 2.4, 0)), (0.5, (0, 0, 0))]} for m in 'rl'}}
    return beast('raccoon', mats, (0.6, 0.8), body, head, leg, neck=(0, 9, -4.8), hips=5.4, spread=(2.2, -3.2, 4.4), attack=grab, extra=[tail], step=0.6, swing=30, tracks={'tail': {'rot': wave(4.0, (8, 12, 0))}, 'brush': {'rot': wave(4.0, (6, 14, 0), phase=0.15)}})


def crow():
    mats = {'plume': fur('#0e0f16', '#282c3a', '#525c78'), 'gloss': skin('#0c1428', '#1e2e58', '#46609c'), 'wing': fur('#040406', '#10121a', '#282c3c'), 'beak': material('bone', ramp('#0c0c10', '#26262e', '#54545e')), 'talon': material('bone', ramp('#101014', '#2a2a32', '#4c4c56')), 'eyes': eyes('#180e08', '#8c6c4c', glow=0)}
    head = [cube('skull', (0, 11.4, -3.4), (4, 4, 4.4), 'plume'), cube('crown', (0, 13.5, -3), (3, 0.6, 3.6), 'gloss'), cube('beak', (0, 11.4, -7), (1.5, 1.5, 3.2), 'beak'), cube('beak', (0, 10.6, -6.6), (1.1, 0.7, 2.4), 'beak'), cube('hook', (0, 11, -8.6), (0.9, 1.4, 0.7), 'beak'),
            cube('bristle', (0, 12.3, -5.9), (1.7, 0.5, 1.4), 'wing'), *twin(cube('eye', (2.05, 12, -4.4), (0.3, 1, 1), 'eyes')), cube('beard', (0, 9.2, -3.6), (2.8, 1.8, 2.4), 'wing')]
    body = [cube('barrel', (0, 6.8, 0.4), (4.8, 4.8, 7.6), 'plume', axis='x', angle=22.5), cube('mantle', (0, 9.2, 1), (3.8, 0.8, 6), 'gloss', axis='x', angle=22.5), cube('neck', (0, 9.2, -2.2), (3.6, 3, 3.2), 'plume')]
    tail = Bone('tail', (0, 5.4, 3.8), [cube('fan', (0, 4.4, 7), (3.4, 0.7, 6.4), 'wing', axis='x', angle=22.5), *twin(cube('fan', (1.7, 4.6, 6.4), (1.2, 0.6, 5.2), 'gloss', axis='x', angle=22.5))])

    def wing(s):
        return Bone('wing_r' if s > 0 else 'wing_l', (2.3 * s, 8.8, 0), [cube('wing', (2.7 * s, 7, 1.4), (0.8, 3.8, 6.6), 'wing'), cube('sheen', (3 * s, 7.8, 0.6), (0.4, 1.4, 4.6), 'gloss'), *[cube('quill', (2.7 * s, 4.7, z), (0.6, 1.4, 1.5), 'plume') for z in (-0.6, 1.4, 3.4)]])

    def leg(s):
        return [cube('thigh', (1.3 * s, 3.8, 0.4), (1.5, 1.8, 1.8), 'plume'), cube('shank', (1.3 * s, 2, 0.4), (0.7, 2.6, 0.7), 'talon'), cube('foot', (1.3 * s, 0.4, -0.3), (1.8, 0.8, 3), 'talon')]

    look = [(0, (0, 0, 0)), (1, (0, 0, 0)), (1.15, (0, 40, 0)), (2.2, (0, 40, 0)), (2.35, (0, -36, 12)), (3.4, (0, -36, 12)), (3.6, (0, 0, 0)), (4.6, (0, 0, 0)), (4.8, (28, 0, 0)), (5.1, (-6, 0, 0)), (5.4, (0, 0, 0)), (6.0, (0, 0, 0))]
    return fowl('crow', mats, (0.5, 0.9), body, head, tail, wing, leg, neck=(0, 9.6, -2.4), hips=(1.3, 4, 0.4), look=look, reach=2.4, beat=0.5, pitch=20, tag=20)


def eagle():
    mats = {'plume': fur('#2c1c10', '#583a22', '#8c6640'), 'nape': fur('#8c5c24', '#d09a4c', '#f8d48c'), 'wing': fur('#1c120a', '#3c2818', '#64482e'), 'pale': fur('#988468', '#d4c4a4', '#fff4dc'),
            'beak': material('bone', ramp('#9c6c0c', '#f0b42c', '#fff08c')), 'tip': material('bone', ramp('#14141a', '#34343e', '#5c5c68')), 'talon': material('bone', ramp('#a06c10', '#e8ac30', '#ffe07c')), 'eyes': eyes('#b06c04', '#ffd844', glow=6)}
    head = [cube('skull', (0, 13.8, -2.4), (4.4, 4.2, 4.8), 'nape'), cube('brow', (0, 15.4, -3.6), (4.8, 0.9, 3.2), 'plume'), cube('beak', (0, 13.6, -5.6), (1.9, 2, 2), 'beak'), cube('hook', (0, 12.8, -6.8), (1.3, 2.2, 1), 'tip'), *twin(cube('eye', (2.25, 14.3, -3.8), (0.3, 1.1, 1.2), 'eyes')),
            *twin(cube('crest', (1.2, 13, 0.4), (1.2, 2.6, 1.2), 'plume'))]
    body = [cube('barrel', (0, 7.4, 0.4), (6, 7.4, 6), 'plume', axis='x', angle=22.5), cube('breast', (0, 7, -2.9), (4.8, 6, 1), 'pale', axis='x', angle=22.5), *[cube('bar', (x, y, z), (1.2, 0.8, 0.5), 'plume', axis='x', angle=22.5) for x, y, z in ((-1.2, 8.6, -4), (1.2, 7.6, -3.6), (-1.2, 6.4, -3.2), (1.2, 5.4, -2.8))],
            cube('neck', (0, 11.2, -1.6), (4, 3, 4.2), 'nape')]
    tail = Bone('tail', (0, 4.6, 3), [cube('fan', (0, 3.2, 5.6), (4.8, 0.8, 5.4), 'wing', axis='x', angle=30), cube('band', (0, 2.2, 7.4), (5, 0.9, 1.4), 'pale', axis='x', angle=30)])

    def wing(s):
        return Bone('wing_r' if s > 0 else 'wing_l', (3 * s, 10.6, 0.6), [cube('wing', (3.5 * s, 8.4, 1.2), (1, 4.6, 6.4), 'plume'), cube('coverts', (3.8 * s, 9.4, 0.8), (0.7, 2, 5.4), 'nape'), cube('band', (3.6 * s, 6.4, 1.4), (0.9, 0.8, 6.2), 'pale'), *[cube('quill', (3.5 * s, 4.8 + 0.2 * i, z), (0.7, 2.8, 1.3), 'wing') for i, z in enumerate((-1.2, 0.5, 2.2, 3.9))]])

    def leg(s):
        return [cube('thigh', (1.7 * s, 3.4, 0), (2.4, 3, 2.6), 'plume'), cube('shank', (1.7 * s, 1.6, 0), (1.1, 1.6, 1.1), 'talon'), cube('foot', (1.7 * s, 0.5, -0.6), (2.2, 1, 3), 'talon'), *[cube('claw', ((1.7 + d) * s, 0.35, -2.5), (0.5, 0.7, 0.9), 'tip') for d in (-0.7, 0, 0.7)]]

    look = [(0, (0, 0, 0)), (1.4, (0, 0, 0)), (1.8, (0, 50, 0)), (3.2, (0, 50, 0)), (3.7, (0, -50, 0)), (5.2, (0, -50, 0)), (5.6, (0, 0, 0)), (6.0, (0, 0, 0))]
    return fowl('eagle', mats, (0.7, 1.0), body, head, tail, wing, leg, neck=(0, 11.8, -1.4), hips=(1.7, 4, 0), look=look, reach=2.7, beat=1.0, pitch=62, tag=24)


def bear():
    mats = {'coat': fur('#3c2414', '#6c452a', '#a07248'), 'shade': fur('#22140a', '#442a18', '#6c4a2e'), 'pale': fur('#7c5834', '#b08a5c', '#dcbc90'), 'muzzle': skin('#8c6844', '#c09c70', '#e8cca4'), 'nose': skin('#0c0808', '#241c1a', '#443834'), 'claw': material('bone', ramp('#1c1814', '#4a4238', '#7c7264')), 'eyes': eyes('#0c0604', '#4c2c14', glow=0)}
    head = [cube('skull', (0, 18, -15), (9, 8, 7.4), 'coat'), cube('forehead', (0, 21.6, -16.4), (6, 1.6, 4.4), 'coat'), cube('muzzle', (0, 16.2, -19.8), (4.8, 4, 4), 'muzzle'), cube('nose', (0, 17.8, -21.9), (2.4, 1.5, 0.7), 'nose'), cube('mouth', (0, 14.9, -20.6), (3.4, 0.5, 3), 'nose'),
            *twin(cube('eye', (2.6, 19.2, -18.75), (1.2, 1.2, 0.4), 'eyes')), *twin(cube('cheek', (4.6, 16, -14.2), (1.4, 5, 5), 'shade')), *twin(cube('ear', (4, 22.8, -13), (3, 3, 1.4), 'shade')), *twin(cube('ear_in', (4, 22.6, -13.8), (1.6, 1.6, 0.3), 'pale'))]
    body = [cube('shoulders', (0, 16.4, -5.4), (14, 13.4, 12), 'coat'), cube('hump', (0, 23.6, -5.6), (8.6, 2.6, 8), 'coat'), cube('rump', (0, 15.2, 6.4), (15, 13, 12.6), 'coat'), cube('spine', (0, 22, 5.6), (7, 1.2, 11), 'shade'), cube('neck', (0, 17.6, -11.4), (9.6, 10, 4), 'coat'), cube('chest', (0, 12.4, -11.6), (7, 2, 1), 'pale'),
            cube('belly', (0, 8.8, 1), (12, 1.6, 20), 'shade'), *twin(cube('fur', (7.3, 14, -5), (1, 7, 8), 'shade')), *twin(cube('fur', (7.8, 13, 7), (0.8, 7, 8), 'shade')), cube('tail', (0, 18, 13), (3, 3, 1.8), 'shade')]

    def leg(x, z, s):
        return [cube('leg', (x, 6, z), (5.8, 10, 6.2), 'coat'), cube('cuff', (x, 3.2, z), (6.2, 3.4, 6.6), 'shade'), cube('paw', (x, 1, z - 0.8), (6, 2, 7.2), 'shade'), *[cube('claw', (x + d, 0.6, z - 5), (0.9, 1, 2), 'claw') for d in (-1.9, 0, 1.9)]]

    maul = {'body': {'rot': [(0, (0, 0, 0)), (0.2, (-30, 0, 0)), (0.34, (12, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.2, (0, 3, 2)), (0.34, (0, 0, -4)), (0.5, (0, 0, 0))]},
            **{f'leg_f{m}': {'rot': [(0, (0, 0, 0)), (0.2, (-80, 0, 0)), (0.34, (-10, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.2, (0, 6, 0)), (0.5, (0, 0, 0))]} for m in 'rl'},
            'h_head': {'rot': [(0, (0, 0, 0)), (0.2, (-10, 0, 0)), (0.34, (22, 0, 0)), (0.5, (0, 0, 0))]}}
    return beast('bear', mats, (1.4, 1.5), body, head, leg, neck=(0, 18, -12), hips=10, spread=(4.4, -6.4, 8), attack=maul, step=1.2, swing=22)


def puma():
    mats = {'coat': fur('#8c5c30', '#c08c54', '#e8c08c'), 'back': fur('#6c4422', '#a06e3e', '#cc9c64'), 'cream': fur('#b8a48c', '#ecdfcc', '#fffcf4'), 'dark': fur('#1c120c', '#382619', '#5c4430'), 'nose': skin('#8c4c40', '#c08074', '#e8b4a8'), 'eyes': eyes('#8c6c0c', '#e8dc60', glow=5)}
    head = [cube('neck', (0, 11.8, -7.6), (4.4, 4.6, 3.6), 'coat'), cube('skull', (0, 13.6, -10), (5.4, 4.6, 4.8), 'coat'), cube('brow', (0, 15.9, -10.4), (3.6, 0.6, 3.4), 'back'), cube('muzzle', (0, 12.4, -12.9), (3.4, 2.4, 1.6), 'cream'), *twin(cube('pad', (1.7, 12.6, -13.3), (0.9, 1.4, 1), 'dark')),
            cube('bridge', (0, 14, -12.6), (1.6, 1.4, 1.4), 'coat'), cube('nose', (0, 13.4, -13.8), (1.4, 0.9, 0.4), 'nose'), *twin(cube('eye', (1.7, 14.3, -12.45), (1.1, 0.9, 0.3), 'eyes')), *twin(cube('tear', (1, 13.5, -12.5), (0.5, 1.4, 0.3), 'dark')), *twin(cube('ear', (2.1, 16.6, -9.2), (1.9, 2, 1), 'dark')), *twin(cube('ear_in', (2, 16.4, -9.8), (1.1, 1.3, 0.3), 'cream'))]
    body = [cube('barrel', (0, 10.6, 0), (5.6, 6, 13), 'coat'), cube('shoulders', (0, 11, -4.2), (6.4, 6.8, 5), 'coat'), cube('haunch', (0, 10.8, 5), (6.6, 7, 5.4), 'coat'), cube('back', (0, 13.9, 0.4), (3, 0.8, 13), 'back'), cube('belly', (0, 7.4, 0), (4.4, 0.8, 11), 'cream'), cube('chest', (0, 9.6, -7), (4, 4, 1), 'cream')]
    tail = Bone('tail', (0, 12.6, 7.4), [limb('tail', (0, 12.4, 7), (0, 8.4, 12), 1.9, 'coat')], [Bone('tail_tip', (0, 8.6, 11.8), [limb('tail', (0, 8.6, 11.6), (0, 7.2, 15.6), 1.8, 'coat'), limb('tip', (0, 7.2, 15.4), (0, 8.8, 18.2), 2, 'dark')])])

    def leg(x, z, s):
        back = z > 0
        return [cube('thigh', (x, 7, z), (2.8, 5, 4.4 if back else 3.2), 'coat'), cube('shank', (x, 3.2, z + (0.6 if back else 0)), (2, 4.6, 2.2), 'coat'), cube('paw', (x, 0.7, z - 0.5), (2.8, 1.4, 3.6), 'cream')]

    pounce = {'body': {'rot': [(0, (0, 0, 0)), (0.18, (-24, 0, 0)), (0.32, (16, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.18, (0, 3, 0)), (0.32, (0, 1, -5)), (0.5, (0, 0, 0))]},
              **{f'leg_f{m}': {'rot': [(0, (0, 0, 0)), (0.18, (-80, 0, 0)), (0.32, (-30, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.18, (0, 4, -1)), (0.5, (0, 0, 0))]} for m in 'rl'}}
    return beast('puma', mats, (0.8, 1.0), body, head, leg, neck=(0, 12, -6.4), hips=8.6, spread=(2, -4.6, 5.4), attack=pounce, extra=[tail], step=0.7, swing=32, tracks={'tail': {'rot': wave(4.0, (0, 14, 0))}, 'tail_tip': {'rot': wave(4.0, (0, 22, 0), phase=0.2)}})


def snake():
    mats = {'scale': material('scales', ramp('#3c3c14', '#74702c', '#a8a454'), size=3), 'mark': skin('#2c1c0c', '#5c3c1c', '#8c6434'), 'belly': skin('#a89c60', '#dcd09c', '#fcf4cc'), 'tongue': skin('#6c0c14', '#c4242c', '#ff6c64'), 'eyes': eyes('#a03c04', '#ffb82c', glow=8)}
    widths = (3.2, 3.4, 3.2, 2.8, 2.2, 1.4)

    def ring(i):
        z, w = 0.4 + 3.4 * i, widths[i]
        return [cube('coil', (0, w * 0.42, z), (w, w * 0.8, 3.8), 'scale'), cube('mark', (0, w * 0.84, z), (w * 0.62, 0.4, 2), 'mark'), cube('belly', (0, 0.15, z), (w * 0.7, 0.3, 3.4), 'belly')]

    chain = []
    for i in range(5, 0, -1):
        chain = [Bone(f'coil_{i}', (0, 1.2, 3.4 * i - 1.3), ring(i), chain)]
    head = [limb('neck', (0, 1.4, -1.2), (0, 4.8, -3.2), 2.6, 'scale'), limb('throat', (0, 1, -2.4), (0, 4, -4.2), 1.6, 'belly'), cube('skull', (0, 5.6, -5), (3.8, 2, 4), 'scale'), cube('snout', (0, 5.4, -7.6), (2.6, 1.5, 1.8), 'scale'), cube('jaw', (0, 4.4, -5.8), (2.8, 0.6, 4.4), 'belly'), cube('mark', (0, 6.7, -4.8), (1.8, 0.4, 3.2), 'mark'),
            *twin(cube('eye', (1.75, 6, -6.4), (0.4, 0.9, 0.9), 'eyes'))]
    tongue = Bone('tongue', (0, 4.9, -8), [cube('tongue', (0, 4.9, -9.2), (0.5, 0.2, 2.4), 'tongue'), *twin(cube('fork', (0.4, 4.9, -10.6), (0.35, 0.2, 1), 'tongue'))])
    bones = [Bone('body', (0, 1.2, 0), ring(0), [Bone('h_head', (0, 1.6, -1), head, [tongue]), *chain, Bone('tag_name', (0, 14, 0))])]

    def slither(length, swing):
        return {**{f'coil_{i}': {'rot': wave(length, (0, swing, 0), phase=-0.17 * i)} for i in range(1, 6)}, 'body': {'rot': wave(length, (0, swing * 0.5, 0))}}

    flick = {'scale': [(0, (1, 1, 0.05)), (1.4, (1, 1, 0.05)), (1.5, (1, 1, 1)), (1.65, (1, 1, 0.3)), (1.8, (1, 1, 1)), (1.95, (1, 1, 0.05)), (4.0, (1, 1, 0.05))]}
    strike = {'h_head': {'rot': [(0, (0, 0, 0)), (0.15, (-30, 0, 0)), (0.28, (28, 0, 0)), (0.45, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.15, (0, 0, 1)), (0.28, (0, 0, -4)), (0.45, (0, 0, 0))]}, 'tongue': {'scale': fixed((1, 1, 0.05), 0.45)}}
    return mob('snake', bones, mats, (0.6, 0.5), density=2.0, idle=(4.0, {**slither(4.0, 16), 'tongue': flick, 'h_head': {'rot': wave(4.0, (3, 12, 0))}}), walk=(0.8, {**slither(0.8, 30), 'tongue': {'scale': fixed((1, 1, 0.05), 0.8)}}), attack=(0.45, strike))


def skitter(rows, length, swing, lift):
    """Paso de las patas leg_r0, leg_l0… de un bicho: una sí y otra no."""
    out = {}
    for m, s in (('r', 1), ('l', -1)):
        for i in range(rows):
            phase = 0.5 * ((i + (m == 'l')) % 2)
            turns, lifts = wave(length, (0, swing, 0), phase=phase), wave(length, (0, 0, lift), phase=phase + 0.25)
            out[f'leg_{m}{i}'] = {'rot': [(t, (0, r[1], max(0, l[2]) * s)) for (t, r), (_, l) in zip(turns, lifts)]}
    return out


def scorpion():
    mats = {'shell': skin('#5c3010', '#a0602c', '#dc9c58'), 'plate': skin('#3c1c08', '#74401a', '#ac6c38'), 'leg': skin('#8c5c24', '#cc9850', '#f4d090'), 'claw': skin('#4c2008', '#8c4c1c', '#cc8444'), 'sting': material('orb', ramp('#5c1450', '#c03ca4', '#ffb4f4'), glow=9), 'eyes': eyes('#080404', '#2c1410', glow=0)}
    body = [cube('carapace', (0, 3, -2), (5.4, 2.2, 5), 'shell'), cube('front', (0, 3, -4.8), (4, 1.6, 1), 'plate'), *twin(cube('eye', (0.8, 4.3, -3.4), (0.7, 0.5, 0.8), 'eyes')), *twin(cube('fang', (0.8, 2.5, -5.6), (0.9, 1, 1.2), 'claw')),
            *[cube('segment', (0, 3.1, z), (w, 2.5, 1.9), 'plate' if i % 2 else 'shell') for i, (z, w) in enumerate(((1.2, 5.8), (2.9, 5.4), (4.6, 4.6)))], cube('belly', (0, 1.7, 0.6), (4, 0.5, 8.6), 'leg')]
    sting = Bone('tail_c', (0, 11.4, 7.6), [limb('joint', (0, 11.4, 7.8), (0, 13, 4.4), 1.9, 'shell'), cube('bulb', (0, 13, 2.8), (2.4, 2.2, 2.6), 'sting'), limb('barb', (0, 12.6, 1.8), (0, 10.6, 0.2), 1, 'claw')])
    tail = Bone('tail_a', (0, 3.4, 5.4), [limb('joint', (0, 3.4, 5.2), (0, 6.6, 8), 2.4, 'plate')], [Bone('tail_b', (0, 6.6, 8), [limb('joint', (0, 6.4, 8), (0, 9.2, 8.6), 2.2, 'shell'), limb('joint', (0, 9, 8.6), (0, 11.6, 7.6), 2, 'plate')], [sting])])
    arms, legs = [], []
    for m, s in (('r', 1), ('l', -1)):
        arms.append(Bone(f'arm_{m}', (2 * s, 3, -4), [limb('arm', (2 * s, 3, -4), (4.8 * s, 3, -6.4), 1.3, 'leg'), limb('arm', (4.7 * s, 3, -6.2), (4.2 * s, 3, -8.6), 1.3, 'leg'), cube('palm', (4 * s, 3.1, -10), (3, 2.2, 3.2), 'claw'), cube('finger', (5 * s, 3.1, -12.6), (0.9, 1.4, 2.8), 'plate')],
                         [Bone(f'pinch_{m}', (3 * s, 3.1, -11.4), [cube('finger', (3 * s, 3.1, -12.6), (0.9, 1.3, 2.8), 'plate')])]))
        for i, z in enumerate((-3, -1.4, 0.2, 1.8)):
            legs.append(Bone(f'leg_{m}{i}', (2.6 * s, 2.8, z), [limb('femur', (2.6 * s, 2.8, z), (5.6 * s, 4.4, z), 0.9, 'leg'), limb('tibia', (5.5 * s, 4.5, z), (7.4 * s, 0.2, z), 0.8, 'plate')]))
    bones = [Bone('body', (0, 3, 0), body, [tail, *arms, *legs, Bone('tag_name', (0, 22, 0))])]
    snap = {f'pinch_{m}': {'rot': [(0, (0, 0, 0)), (1.2, (0, 0, 0)), (1.4, (0, 24 * s, 0)), (1.6, (0, 0, 0)), (1.8, (0, 24 * s, 0)), (2.0, (0, 0, 0)), (3.0, (0, 0, 0))]} for m, s in (('r', 1), ('l', -1))}
    sting_ = {'tail_a': {'rot': [(0, (0, 0, 0)), (0.15, (-16, 0, 0)), (0.27, (34, 0, 0)), (0.45, (0, 0, 0))]}, 'tail_b': {'rot': [(0, (0, 0, 0)), (0.15, (-14, 0, 0)), (0.27, (36, 0, 0)), (0.45, (0, 0, 0))]}, 'tail_c': {'rot': [(0, (0, 0, 0)), (0.27, (-26, 0, 0)), (0.45, (0, 0, 0))]},
              'body': {'pos': [(0, (0, 0, 0)), (0.27, (0, 0.4, -2)), (0.45, (0, 0, 0))]}}
    return mob('scorpion', bones, mats, (0.7, 0.8), density=2.0, idle=(3.0, {**snap, 'body': {'pos': wave(3.0, (0, 0.15, 0))}, 'tail_a': {'rot': wave(3.0, (4, 0, 4))}, 'tail_b': {'rot': wave(3.0, (4, 0, 0), phase=0.2)}}),
               walk=(0.5, {**skitter(4, 0.5, 20, 16), 'tail_a': {'rot': wave(0.5, (3, 0, 3))}}), attack=(0.45, sting_))


def shark():
    mats = {'back': skin('#2c3c48', '#50687a', '#8098a8'), 'belly': skin('#a8b4b8', '#e4ecec', '#ffffff'), 'fin': skin('#1c2830', '#364854', '#5c7280'), 'gill': skin('#141c22', '#24303a', '#3c4c58'), 'gum': skin('#6c2830', '#a84c50', '#d88480'), 'tooth': material('bone', ramp('#b0b0a4', '#f0f0e8', '#ffffff')), 'eyes': eyes('#040406', '#14161c', glow=0)}
    head = [cube('skull', (0, 6.4, -9.6), (7.2, 5.6, 6), 'back'), cube('snout', (0, 7, -14.2), (5.6, 3.6, 4.4), 'back'), cube('tip', (0, 7.2, -17), (3.4, 2.4, 1.8), 'back'), cube('under', (0, 5.1, -14.4), (4.6, 0.7, 3.8), 'belly'), cube('gum', (0, 4.7, -11.6), (4.8, 0.5, 5), 'gum'), *twin(cube('eye', (2.95, 7.4, -13.2), (0.4, 1.1, 1.1), 'eyes')),
            *[cube('tooth', (x, 4.2, -13.9), (0.7, 1, 0.5), 'tooth') for x in (-1.8, -0.6, 0.6, 1.8)], *twin(cube('tooth', (2.3, 4.2, -12.4), (0.5, 1, 0.7), 'tooth'))]
    jaw = Bone('jaw', (0, 3.8, -7.4), [cube('jaw', (0, 2.9, -10.4), (5, 1.3, 6), 'belly'), *[cube('tooth', (x, 3.8, -13), (0.6, 0.8, 0.5), 'tooth') for x in (-1.2, 0, 1.2)]])
    body = [cube('barrel', (0, 6.2, -1), (8, 7.2, 12.6), 'back'), cube('belly', (0, 2.6, -1), (6.6, 1.2, 12.4), 'belly'), *twin(cube('flank', (4, 4, -1), (0.6, 1.8, 12), 'belly')), *[p for z in (-6, -4.9, -3.8) for p in twin(cube('gill', (4.05, 6.2, z), (0.4, 3, 0.5), 'gill'))],
            cube('dorsal', (0, 11.2, 0.6), (1.1, 5, 4.8), 'fin', axis='x', angle=22.5), cube('dorsal', (0, 14, 2.4), (0.9, 3, 2.6), 'fin', axis='x', angle=22.5)]
    fluke = Bone('fluke', (0, 6.4, 14.6), [cube('lobe', (0, 10, 16.8), (0.9, 8, 3), 'fin', axis='x', angle=30), cube('lobe', (0, 3.8, 16.2), (0.9, 5, 2.4), 'fin', axis='x', angle=-30), cube('keel', (0, 6.4, 15), (1.6, 2.6, 2.4), 'back')])
    tail = Bone('tail', (0, 6.2, 5), [cube('stock', (0, 6.2, 8), (5.4, 5.4, 6.4), 'back'), cube('under', (0, 3.4, 8), (4.2, 0.6, 6), 'belly'), cube('stock', (0, 6.4, 12.6), (3, 3.4, 4.2), 'back'), cube('finlet', (0, 9.4, 10), (0.7, 1.8, 1.8), 'fin', axis='x', angle=22.5)], [fluke])
    fins = [Bone(f'fin_{m}', (3.6 * s, 3.6, -3), [cube('pectoral', (6.6 * s, 2.4, -1.8), (6.4, 0.9, 3.4), 'fin', axis='z', angle=-22.5 * s)]) for m, s in (('r', 1), ('l', -1))]
    bones = [Bone('body', (0, 6.2, 0), body, [Bone('h_head', (0, 6.2, -6.8), head, [jaw]), tail, *fins, Bone('tag_name', (0, 22, 0))])]

    def swim(length, swing):
        return {'body': {'rot': wave(length, (0, swing / 4, 0))}, 'tail': {'rot': wave(length, (0, swing, 0), phase=-0.2)}, 'fluke': {'rot': wave(length, (0, swing * 1.4, 0), phase=-0.4)}, 'fin_r': {'rot': wave(length, (0, 0, 5))}, 'fin_l': {'rot': wave(length, (0, 0, -5))}}

    bite = {'jaw': {'rot': [(0, (0, 0, 0)), (0.16, (40, 0, 0)), (0.28, (-4, 0, 0)), (0.5, (0, 0, 0))]}, 'h_head': {'rot': [(0, (0, 0, 0)), (0.16, (-20, 0, 0)), (0.28, (8, 0, 0)), (0.5, (0, 0, 0))]}, 'body': {'pos': [(0, (0, 0, 0)), (0.28, (0, 0, -5)), (0.5, (0, 0, 0))]}, 'tail': {'rot': [(0, (0, 0, 0)), (0.2, (0, 26, 0)), (0.5, (0, 0, 0))]}}
    return mob('shark', bones, mats, (1.0, 0.7), idle=(3.0, swim(3.0, 9)), walk=(1.0, swim(1.0, 20)), attack=(0.5, bite))


def jellyfish():
    mats = {'bell': skin('#7c4cb4', '#c08ce8', '#f4dcff', glow=5), 'rim': skin('#b03c8c', '#f07cc4', '#ffd0ec', glow=6), 'heart': material('orb', ramp('#c0409c', '#ff9cdc', '#fff4fc'), glow=12), 'thread': skin('#6c4ca8', '#a884dc', '#e4d0ff', glow=4), 'frill': skin('#c070b8', '#f4b4e8', '#ffecfc', glow=5)}
    bell = Bone('bell', (0, 7, 0), [cube('bell', (0, 7.4, 0), (12, 4.6, 12), 'bell'), cube('dome', (0, 10.6, 0), (10, 2.4, 10), 'bell'), cube('crown', (0, 12.4, 0), (6.6, 1.6, 6.6), 'bell'), *[cube('lobe', (x, 11.9, z), (2.4, 0.8, 2.4), 'heart') for x, z in ((2.6, 2.6), (-2.6, 2.6), (2.6, -2.6), (-2.6, -2.6))],
                                    *[cube('rim', (x, 4.8, z), (w, 1.6, d), 'rim') for x, z, w, d in ((0, 6, 11, 1), (0, -6, 11, 1), (6, 0, 1, 11), (-6, 0, 1, 11))], *[cube('spot', (x, 8, z), (w, 1.4, d), 'heart') for x, z, w, d in ((3, -6.05, 1.4, 0.4), (-3, -6.05, 1.4, 0.4), (3, 6.05, 1.4, 0.4), (-3, 6.05, 1.4, 0.4), (6.05, 3, 0.4, 1.4), (6.05, -3, 0.4, 1.4), (-6.05, 3, 0.4, 1.4), (-6.05, -3, 0.4, 1.4))]])
    frills = Bone('frills', (0, 5, 0), [cube('frill', (x, -1.6 - i % 2, z), (2, 10 + 2 * (i % 2), 2), 'frill') for i, (x, z) in enumerate(((1.6, 0), (0, 1.6), (-1.6, 0), (0, -1.6)))])

    def arm(x, z, i):
        n = (15, 11, 17, 13)[i % 4]
        return [cube('thread', (x, 3 - n * 0.25, z), (1, n / 2, 1), 'thread'), cube('thread', (x, 3 - n * 0.7, z), (0.7, n * 0.45, 0.7), 'thread'), cube('sting', (x, 3 - n * 0.94, z), (1.2, 1.2, 1.2), 'heart')]

    creature = squid('jellyfish', mats, [], arm, extra=[bell, frills], idle=3.0, swim=1.5)
    for name, length, k in (('idle', 3.0, 0.05), ('walk', 1.5, 0.12)):
        creature.anims[name].tracks.update(bell={'scale': wave(length, (k, -k, k), base=(1, 1, 1))}, frills={'rot': wave(length, (5, 0, 5))})
    return creature


def crab():
    mats = {'shell': skin('#8c2010', '#d04c28', '#ff8c5c'), 'dark': skin('#4c1008', '#8c2c18', '#c05434'), 'pale': skin('#c88c5c', '#f0c898', '#fff0d4'), 'claw': skin('#a02c14', '#e4602c', '#ffa468'), 'eyes': eyes('#040404', '#242020', glow=0)}
    body = [cube('shell', (0, 6, 0), (15, 4, 10.4), 'shell'), cube('top', (0, 8.4, 0.4), (12, 1.4, 8), 'shell'), cube('ridge', (0, 9.3, 1), (7, 0.7, 4.6), 'dark'), cube('belly', (0, 3.8, 0.2), (11.6, 0.9, 8.4), 'pale'), *twin(cube('spine', (7.9, 6.6, -2.6), (1.2, 1.2, 1.4), 'dark')), *twin(cube('spine', (7.9, 6.6, 0), (1.2, 1.2, 1.4), 'dark')),
            *[cube('tooth', (x, 7.4, -5.5), (1.2, 1, 0.8), 'dark') for x in (-5, 0, 5)], *twin(cube('barnacle', (4, 9.3, 2.6), (1.6, 0.8, 1.6), 'pale')), cube('mouth', (0, 5, -5.5), (4, 1.8, 0.7), 'pale'), *twin(cube('palp', (1.1, 4.6, -6), (0.9, 1.8, 0.6), 'dark'))]
    kids, sides = [], (('r', 1), ('l', -1))
    for m, s in sides:
        kids.append(Bone(f'stalk_{m}', (2.4 * s, 8, -5), [cube('stalk', (2.4 * s, 9.6, -5), (0.9, 3.2, 0.9), 'claw'), cube('eye', (2.4 * s, 11.6, -5), (1.7, 1.7, 1.7), 'eyes')]))
        big = 1.0 if s > 0 else 0.78
        x, z = 9.6 * s, -10.6
        kids.append(Bone(f'arm_{m}', (6.4 * s, 5.4, -4), [limb('arm', (6.4 * s, 5.4, -4), (10 * s, 5.4, -7.4), 2.2, 'dark'), cube('palm', (x, 5.8, z), (4.6 * big, 4.8 * big, 5.2), 'claw'), cube('lower', (x, 4.4, z - 4.2), (2.8 * big, 1.6 * big, 4), 'pale')],
                         [Bone(f'pinch_{m}', (x, 7, z - 2), [cube('upper', (x, 7.2, z - 4.2), (3 * big, 2 * big, 4.8), 'claw'), cube('tip', (x, 6.4, z - 6.6), (1.8 * big, 1.4, 1), 'pale')])]))
        for i, z_ in enumerate((-2.4, 0.4, 3.2)):
            kids.append(Bone(f'leg_{m}{i}', (6.6 * s, 5, z_), [limb('femur', (6.6 * s, 5, z_), (11.4 * s, 7.6, z_), 1.7, 'shell'), limb('tibia', (11.2 * s, 7.8, z_), (14.2 * s, 0.3, z_), 1.3, 'dark')]))
    bones = [Bone('body', (0, 5, 0), body, [*kids, Bone('tag_name', (0, 24, 0))])]
    wary = {**{f'stalk_{m}': {'rot': wave(4.0, (10, 0, 8 * s), times=2)} for m, s in sides}, **{f'pinch_{m}': {'rot': [(0, (0, 0, 0)), (2 + d, (0, 0, 0)), (2.2 + d, (-24, 0, 0)), (2.4 + d, (0, 0, 0)), (4.0, (0, 0, 0))]} for m, d in (('r', 0), ('l', 0.8))}}
    snap = {**{f'arm_{m}': {'rot': [(0, (0, 0, 0)), (0.18, (-24, -14 * s, 0)), (0.3, (6, 10 * s, 0)), (0.5, (0, 0, 0))]} for m, s in sides}, **{f'pinch_{m}': {'rot': [(0, (0, 0, 0)), (0.18, (-36, 0, 0)), (0.3, (0, 0, 0)), (0.5, (0, 0, 0))]} for m, _ in sides}}
    return mob('crab', bones, mats, (1.2, 0.7), idle=(4.0, {**wary, 'body': {'pos': wave(4.0, (0, 0.3, 0))}}), walk=(0.5, {**skitter(3, 0.5, 14, 22), 'body': {'pos': wave(0.5, (0, 0.4, 0), times=2)}}), attack=(0.5, snap))


def flutterer(name, mats, size, body, head, wing, joint, hover, dart, extra=(), tracks=None):
    """Insecto que nunca se posa: wing(s) son las piezas de cada ala, extendida en horizontal desde joint."""
    sides = (('r', 1), ('l', -1))
    bones = [Bone('body', (0, joint[1], 0), body, [Bone('h_head', (0, joint[1], -2), head), *[Bone(f'wing_{m}', (joint[0] * s, joint[1], joint[2]), wing(s)) for m, s in sides], *extra, Bone('tag_name', (0, size[1] * 16 + 8, 0))])]

    def flap(length, low, high):
        return {f'wing_{m}': {'rot': [(0, (0, 0, low * s)), (length / 2, (0, 0, high * s)), (length, (0, 0, low * s))]} for m, s in sides}

    return mob(name, bones, mats, size, density=2.0, idle=(hover, {**flap(hover, -12, 58), 'body': {'pos': wave(hover, (0, 0.7, 0))}, **(tracks or {})}), walk=(dart, {**flap(dart, -26, 66), 'body': {'pos': wave(dart, (0, 1, 0)), 'rot': fixed((14, 0, 0), dart)}}),
               attack=(0.4, {'body': {'pos': [(0, (0, 0, 0)), (0.2, (0, 0, -3)), (0.4, (0, 0, 0))]}, **flap(0.4, -30, 60)}))


def butterfly():
    mats = {'wing': skin('#c04c04', '#ff9420', '#ffd880'), 'edge': skin('#0c0810', '#221a28', '#443850'), 'blue': skin('#1c50b0', '#4ca0f8', '#c0ecff', glow=3), 'fur': fur('#141018', '#342a38', '#5c4c60'), 'dot': material('flat', ramp('#fff4d0', '#ffffff')), 'eyes': eyes('#0c0408', '#4c2028', glow=0)}
    body = [cube('thorax', (0, 6, -0.4), (1.8, 1.8, 3), 'fur'), cube('abdomen', (0, 5.7, 3), (1.3, 1.3, 4.4), 'edge')]
    head = [cube('skull', (0, 6.2, -2.6), (1.7, 1.7, 1.5), 'fur'), *twin(cube('eye', (0.75, 6.4, -3), (0.6, 0.9, 0.9), 'eyes')), *twin(limb('antenna', (0.4, 7, -3), (0.4, 9, -5.6), 0.35, 'edge')), *twin(cube('knob', (0.4, 9.1, -5.7), (0.7, 0.7, 0.7), 'wing'))]

    def wing(s):
        return [cube('fore', (4.4 * s, 6, -2.4), (7, 0.4, 5.4), 'wing'), cube('fore', (8.4 * s, 6, -3.6), (3, 0.4, 4.6), 'wing'), cube('edge', (10 * s, 6, -3.4), (1.2, 0.5, 5.4), 'edge'), cube('edge', (6 * s, 6, -5.6), (8.4, 0.5, 1), 'edge'), cube('vein', (5 * s, 6, -2.2), (6.6, 0.55, 0.4), 'edge'),
                cube('hind', (3.8 * s, 5.95, 2.6), (6, 0.4, 5), 'wing'), cube('edge', (6.6 * s, 5.95, 3), (1.2, 0.5, 4.6), 'edge'), cube('edge', (4 * s, 5.95, 5.2), (5.4, 0.5, 0.9), 'edge'), cube('spot', (4.6 * s, 5.95, 3), (1.8, 0.6, 1.8), 'blue'), cube('tail', (4.8 * s, 5.95, 6.4), (0.9, 0.4, 2), 'edge'), *[cube('dot', (x * s, 6, z), (0.6, 0.6, 0.6), 'dot') for x, z in ((10, -5), (10, -3.4), (10, -1.8))]]

    return flutterer('butterfly', mats, (0.7, 0.7), body, head, wing, joint=(0.8, 6, 0), hover=0.7, dart=0.4)


def void_moth():
    mats = {'fur': fur('#241c38', '#54447c', '#9c88c4'), 'pale': fur('#8c80a8', '#ccc0e0', '#fcf8ff'), 'wing': skin('#1c1030', '#40286c', '#7850b0'), 'edge': skin('#0c0818', '#1c1230', '#382858'), 'eye_spot': material('orb', ramp('#1c8c9c', '#60ecf0', '#f0ffff'), glow=13), 'ring': skin('#b03cb8', '#f088f4', '#ffd8ff', glow=8), 'eyes': eyes('#1c9cac', '#c8ffff', glow=14)}
    body = [cube('ruff', (0, 8, -1.4), (5, 4.6, 2.6), 'pale'), cube('thorax', (0, 7.8, 0.8), (4, 4, 4), 'fur'), *[cube('abdomen', (0, 7.4 - 0.3 * i, 3.6 + 2 * i), (3.4 - 0.6 * i, 3.2 - 0.5 * i, 2.1), 'pale' if i % 2 else 'fur') for i in range(4)], *[p for z in (-1, 0.6, 2.2) for p in twin(limb('leg', (1, 6.4, z), (2.2, 3.8, z), 0.5, 'edge'))]]
    head = [cube('skull', (0, 8.4, -3.8), (3.6, 3.2, 2.6), 'fur'), *twin(cube('eye', (1.6, 8.6, -4.5), (1.4, 1.8, 1.8), 'eyes')), *[p for i in range(4) for p in twin(cube('feather', (1.2 + 0.8 * i, 10.6 + 1.1 * i, -4.6), (0.8, 1.4, 2.6 - 0.4 * i), 'ring'))]]

    def wing(s):
        return [cube('fore', (6 * s, 8, -2), (9, 0.5, 7), 'wing'), cube('fore', (12.4 * s, 8, -3.4), (5, 0.5, 6), 'wing'), cube('tip', (15.4 * s, 8, -4.6), (2.4, 0.6, 4), 'edge'), cube('edge', (8.4 * s, 8, -6), (13, 0.6, 1.2), 'edge'), cube('ring', (9.4 * s, 8, -2.2), (3.8, 0.7, 3.8), 'ring'), cube('spot', (9.4 * s, 8, -2.2), (2, 0.9, 2), 'eye_spot'),
                cube('hind', (5.4 * s, 7.9, 4.4), (8, 0.5, 6.4), 'wing'), cube('hind', (7.4 * s, 7.9, 8), (4.6, 0.5, 3), 'edge'), cube('train', (8 * s, 7.9, 11), (1.6, 0.5, 4.4), 'edge'), cube('ring', (5.6 * s, 7.9, 4.8), (2.6, 0.7, 2.6), 'ring'), cube('spot', (5.6 * s, 7.9, 4.8), (1.4, 0.9, 1.4), 'eye_spot'), *[cube('mote', (x * s, 8, z), (0.8, 0.7, 0.8), 'eye_spot') for x, z in ((13.4, -1.6), (12, -5), (8, 11.8))]]

    return flutterer('void_moth', mats, (1.0, 0.9), body, head, wing, joint=(1.8, 8, 0), hover=1.4, dart=0.7)


def firefly():
    """Un enjambre: cada una da vueltas en su corona. Sin hueso h_, que el murciélago mira a todas partes."""
    mats = {'dark': skin('#100c0c', '#2c2420', '#50443a'), 'glow': material('orb', ramp('#8cb80c', '#e4ff50', '#ffffe0'), glow=15), 'wing': skin('#5c6470', '#a0acb8', '#e0ecf4')}

    def fly(x, y, z):
        return [cube('fly', (x, y, z - 0.7), (0.9, 0.9, 1.3), 'dark'), cube('lamp', (x, y - 0.1, z + 0.6), (1.2, 1.2, 1.5), 'glow'), *[cube('wing', (x + 0.9 * s, y + 0.6, z - 0.2), (1.3, 0.2, 0.9), 'wing') for s in (1, -1)]]

    rings, turns = [], {}
    for k, (y, r, n, way) in enumerate(((4, 6, 3, 1), (8.4, 4, 2, -1), (12, 5.4, 3, 1))):
        kids = []
        for i in range(n):
            a = 2 * math.pi * i / n + k
            x, z, h = r * math.cos(a), r * math.sin(a), y + (i % 2) * 1.4
            kids.append(Bone(f'fly_{k}{i}', (x, h, z), fly(x, h, z)))
            turns[f'fly_{k}{i}'] = lambda length, i=i, k=k: {'pos': wave(length, (0.8, 1.6, 0.8), phase=0.3 * i + 0.2 * k)}
        rings.append(Bone(f'ring_{k}', (0, y, 0), [], kids))
        turns[f'ring_{k}'] = lambda length, way=way: {'rot': [(t, (0, way * r[1], 0)) for t, r in spin(length)]}
    bones = [Bone('body', (0, 8, 0), fly(0, 8, 0), [*rings, Bone('tag_name', (0, 24, 0))])]
    swarm = lambda length: {**{bone: track(length) for bone, track in turns.items()}, 'body': {'pos': wave(length, (0, 0.8, 0))}}
    return mob('firefly', bones, mats, (0.8, 0.9), density=2.0, idle=(6.0, swarm(6.0)), walk=(4.0, swarm(4.0)), attack=(0.4, {'body': {'scale': [(0, (1, 1, 1)), (0.2, (1.3, 1.3, 1.3)), (0.4, (1, 1, 1))]}}))


def beetle():
    mats = {'elytra': material('metal', ramp('#043c2c', '#0c8c5c', '#5cf0a0', '#e0ffc0')), 'violet': material('metal', ramp('#280c4c', '#6428a0', '#c080f0')), 'dark': skin('#0c0a10', '#241e2c', '#443a50'), 'horn': material('bone', ramp('#100c14', '#30263a', '#6c5c7c')), 'eyes': eyes('#40100c', '#e05c34', glow=4)}
    head = [cube('skull', (0, 5.4, -9.2), (5.6, 3.6, 3.6), 'dark'), *twin(cube('eye', (2.8, 5.8, -10), (0.7, 1.4, 1.4), 'eyes')), limb('horn', (0, 6.6, -10), (0, 10.4, -13.4), 1.8, 'horn'), limb('horn', (0, 10.2, -13.2), (0, 14, -12.6), 1.5, 'horn'), *twin(limb('fork', (0.2, 13.6, -12.6), (2.4, 15.2, -12.6), 1, 'horn')), *twin(cube('jaw', (1.3, 3.8, -11.4), (0.9, 0.9, 1.8), 'horn')),
            *twin(limb('feeler', (2, 6.4, -10.8), (4.6, 6.4, -13.2), 0.5, 'dark')), *twin(cube('club', (4.8, 6.4, -13.4), (1.1, 1.1, 1.1), 'violet'))]
    body = [cube('under', (0, 4, 1), (10, 2, 13), 'dark'), cube('thorax', (0, 6.4, -5.4), (10, 4.6, 4.2), 'violet'), cube('knob', (0, 9, -5.4), (5, 1.2, 2.8), 'violet'), cube('seam', (0, 9, 2.2), (0.9, 1.2, 11.4), 'dark')]
    kids = []
    for m, s in (('r', 1), ('l', -1)):
        kids.append(Bone(f'elytron_{m}', (1 * s, 9, -3.2), [cube('elytron', (3 * s, 6.8, 2.2), (5.6, 4.6, 11), 'elytra'), cube('crest', (2.6 * s, 9.3, 2), (4, 0.9, 9), 'elytra'), cube('stripe', (4 * s, 9.2, 2), (0.6, 0.9, 8), 'violet'), cube('end', (2.4 * s, 6.4, 8.2), (4, 3.4, 1.4), 'elytra')]))
        for i, z in enumerate((-5, 0, 4.6)):
            kids.append(Bone(f'leg_{m}{i}', (4.6 * s, 4, z), [limb('femur', (4.4 * s, 4, z), (8 * s, 5.4, z), 1.4, 'dark'), limb('tibia', (7.9 * s, 5.5, z), (9.8 * s, 0.3, z), 1.1, 'horn')]))
    bones = [Bone('body', (0, 5, 0), body, [Bone('h_head', (0, 6, -7.4), head), *kids, Bone('tag_name', (0, 24, 0))])]
    fan = {f'elytron_{m}': {'rot': [(0, (0, 0, 0)), (3.0, (0, 0, 0)), (3.2, (0, 26 * s, 14 * s)), (3.6, (0, 26 * s, 14 * s)), (3.9, (0, 0, 0)), (5.0, (0, 0, 0))]} for m, s in (('r', 1), ('l', -1))}
    toss = {'h_head': {'rot': [(0, (0, 0, 0)), (0.18, (18, 0, 0)), (0.3, (-32, 0, 0)), (0.5, (0, 0, 0))]}, 'body': {'pos': [(0, (0, 0, 0)), (0.3, (0, 0, -3)), (0.5, (0, 0, 0))]}}
    return mob('beetle', bones, mats, (0.9, 0.8), idle=(5.0, {**fan, 'h_head': {'rot': wave(5.0, (4, 8, 0))}}), walk=(0.6, {**skitter(3, 0.6, 20, 18), 'body': {'pos': wave(0.6, (0, 0.3, 0), times=2)}}), attack=(0.5, toss))


def moss_stag():
    mats = {'coat': fur('#2c3a20', '#54703a', '#8cac5c'), 'back': fur('#1c3c14', '#3c7424', '#74b43c'), 'cream': fur('#7c8c5c', '#b8c890', '#ecf4cc'), 'leg': skin('#34281c', '#5c4a34', '#8c7454'), 'nose': skin('#141810', '#2c3424', '#505c40'), 'wood': material('wood', ramp('#3c2818', '#745234', '#ac8458')), 'hoof': skin('#141410', '#30302a', '#54544a'),
            'leaf': skin('#2c6c1c', '#58ac34', '#a8e868'), 'bloom': skin('#b03c94', '#f084cc', '#ffd4f0', glow=3), 'berry': material('orb', ramp('#d07808', '#ffc038', '#fff8c0'), glow=13), 'eyes': eyes('#d08c0c', '#fff0a0', glow=11)}
    antlers = [*twin(limb('branch', (1.6, 30.4, -10.4), (5, 35, -10.4), 1.8, 'wood')), *twin(limb('branch', (4.8, 34.8, -10.4), (9, 37.4, -10.4), 1.5, 'wood')), *twin(limb('branch', (8.8, 37.2, -10.4), (10, 42.4, -10.4), 1.2, 'wood')), *twin(limb('twig', (5, 35, -10.4), (4.4, 40.4, -10.4), 1.2, 'wood')), *twin(limb('twig', (3.2, 32.6, -10.4), (3.2, 34.6, -14.6), 1.1, 'wood')),
               *twin(cube('leaves', (9.8, 42.4, -10.4), (3.4, 2.4, 3.4), 'leaf')), *twin(cube('leaves', (4.2, 40.6, -10.4), (3.2, 2.2, 3.2), 'leaf')), *twin(cube('leaves', (7, 37.6, -10.4), (3, 1.4, 2.6), 'leaf')), *twin(cube('bloom', (9.8, 43.9, -10.4), (1.8, 0.9, 1.8), 'bloom')), *twin(cube('bloom', (3.2, 35, -14.8), (1.8, 1.6, 1.4), 'bloom')),
               *twin(cube('vine', (9, 34.4, -10.4), (0.6, 4.4, 0.6), 'leaf')), *twin(cube('berry', (9, 31.8, -10.4), (1.5, 1.6, 1.5), 'berry'))]
    moss = [cube('moss', (0, 21.8, -2), (7.6, 1.4, 8), 'back'), cube('moss', (0, 22, 5.4), (6.6, 1.2, 6), 'leaf'), *twin(cube('drape', (3.9, 18.4, -1), (0.7, 5.6, 5.4), 'back')), *twin(cube('drape', (4.1, 19, 6), (0.7, 5, 4), 'leaf')), cube('bloom', (1.8, 23, -3.4), (2, 1.2, 2), 'bloom'), cube('bloom', (-2, 23, 4.8), (2, 1.2, 2), 'bloom'),
            *twin(cube('vine', (4, 13.4, 2), (0.6, 4.4, 0.6), 'leaf')), *twin(cube('berry', (4, 10.8, 2), (1.3, 1.5, 1.3), 'berry'))]
    beard = [cube('beard', (0, 22.8, -10.8), (2.4, 5, 1.6), 'back'), cube('beard', (0, 19.4, -10), (1.6, 3.4, 1.2), 'leaf')]
    return cervid('moss_stag', mats, antlers, on_head=beard, on_body=moss)


def ember_lizard():
    mats = {'scale': material('cracked', ramp('#100c10', '#28222a', '#4a424c'), energy=ramp('#a02004', '#ff6414', '#ffe070'), every=60), 'plate': skin('#1c161a', '#3a3036', '#605258'), 'belly': skin('#a03408', '#f07820', '#ffd070', glow=7), 'gum': skin('#b03008', '#ff8020', '#ffe080', glow=11), 'tooth': material('bone', ramp('#6c605c', '#b0a49c', '#ece4dc')),
            'claw': material('bone', ramp('#0c0a0c', '#2c262a', '#504850')), 'flame': material('orb', ramp('#d03804', '#ff9c1c', '#fff4a8'), glow=15), 'eyes': eyes('#e06c04', '#fff068', glow=13)}
    head = [cube('skull', (0, 7, -9.4), (7, 4.6, 6), 'scale'), cube('snout', (0, 6.4, -13.6), (5.4, 3, 3.4), 'scale'), cube('nose', (0, 7.8, -14.6), (3, 0.8, 1.2), 'plate'), cube('palate', (0, 4.9, -12), (4.4, 0.4, 5.6), 'gum'), *twin(cube('brow', (3, 9.6, -10.4), (2, 1, 3), 'plate')), *twin(cube('eye', (3.55, 8.2, -10.8), (0.4, 1.4, 1.6), 'eyes')),
            *twin(limb('horn', (2.6, 9, -7.2), (2.6, 11.6, -3.4), 1.5, 'plate')), *twin(cube('cheek', (3.9, 5.6, -7.4), (1, 2, 2.4), 'plate')), *[t for z in (-14.6, -12.8) for t in twin(cube('tooth', (2.4, 4.6, z), (0.5, 0.9, 0.5), 'tooth'))]]
    jaw = Bone('jaw', (0, 4.8, -7.2), [cube('jaw', (0, 4, -11), (4.8, 1.2, 7.4), 'plate'), cube('tongue', (0, 4.7, -10.6), (2.6, 0.3, 5), 'gum')])
    body = [cube('barrel', (0, 6, 0), (8, 5.4, 12.6), 'scale'), cube('neck', (0, 6.4, -6.6), (6.4, 4.6, 2.4), 'scale'), cube('belly', (0, 3.2, 0), (6.4, 0.8, 12), 'belly'), *twin(cube('flank', (4.1, 5, 0), (0.5, 1.6, 9), 'belly'))]
    crest = Bone('crest', (0, 8.6, 0), [p for z, h in ((-5.6, 3.4), (-3, 4.6), (-0.4, 5.4), (2.2, 4.8), (4.8, 3.6)) for p in spike('flame', (0, 8.4, z), h, 1.8, 'flame', 'x', 22.5)])
    tail = Bone('tail_a', (0, 6, 6), [cube('tail', (0, 5.8, 8.8), (5.4, 4, 6), 'scale'), *spike('flame', (0, 7.6, 8), 3.4, 1.6, 'flame', 'x', 22.5)], [
        Bone('tail_b', (0, 5.6, 11.6), [cube('tail', (0, 5.4, 14.2), (3.6, 3, 5.6), 'scale'), *spike('flame', (0, 6.8, 13.4), 2.8, 1.4, 'flame', 'x', 22.5)], [
            Bone('tail_c', (0, 5.2, 16.8), [cube('tail', (0, 5, 19), (2, 2, 5), 'scale'), *spike('flame', (0, 5, 20.6), 6, 2.6, 'flame', 'x', 62)])])])

    def leg(z, s):
        return [cube('thigh', (5.2 * s, 5, z), (3.4, 3, 3.4), 'scale'), cube('shin', (6.6 * s, 2.4, z), (2.2, 3.4, 2.4), 'scale'), cube('foot', (7 * s, 0.6, z - 0.8), (3.2, 1.2, 4), 'plate'), *[cube('claw', (x * s, 0.4, z - 3.1), (0.7, 0.7, 1.2), 'claw') for x in (6, 7, 8)]]

    return crawler('ember_lizard', mats, (1.0, 0.9), body, head, jaw, tail, leg, neck=(0, 6.6, -7), hips=(4, 5.4), rows=(-4.4, 4.2), step=0.8, extra=[crest], tracks={'crest': {'scale': wave(5.0, (0.04, 0.14, 0.04), base=(1, 1, 1), times=5)}})


def lit(creature):
    """FMM lee light_emission de cada cubo, y el exportador de criaturas no lo escribe: sin esto nada brilla de noche."""
    plain = creature.bbmodel

    def bbmodel():
        out = plain()
        for element, (part, _) in zip(out['elements'], creature.cubes):
            if part.light:
                element['light_emission'] = part.light
        return out

    creature.bbmodel = bbmodel
    return creature


MODELS = [lit(make()) for make in (
    deer, crocodile, owl, boar, raccoon, crow, eagle, bear, puma, snake, scorpion, shark, jellyfish, crab, butterfly, firefly, beetle, moss_stag,
    ember_lizard, void_moth)]
