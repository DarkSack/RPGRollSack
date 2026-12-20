"""
Los modelos de las criaturas originales de RPGRoll-Mobs (1.6.0). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/mobs/originales.py --out build/originales --targets fmm

y los .bbmodel van a mobs/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque. La caja es la del
modelo, no la de su base: el clic y el golpe llegan a lo que se ve.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from camuflaje import eyes, fixed
from creepers import skin, spike, twin
from familias import mob
from fauna import beast, fur
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll originales'


def deer():
    mats = {'coat': fur('#6a3c1c', '#a8683a', '#d49a66'), 'back': fur('#4a2812', '#7c4a26', '#a8703e'), 'cream': fur('#b8a488', '#e8dcc4', '#fffaf0'), 'leg': fur('#4c2c16', '#7a4c2a', '#a0703e'),
            'nose': skin('#141010', '#2e2624', '#54484a'), 'antler': material('bone', ramp('#6c5236', '#b09468', '#e8d8b4')), 'hoof': skin('#16100c', '#342a22', '#544638'), 'eyes': eyes('#0c0604', '#3c2412', glow=0)}
    head = [limb('neck', (0, 19.4, -7), (0, 26.4, -10.4), 4.4, 'coat'), limb('throat', (0, 18, -8.6), (0, 24.4, -12), 2.6, 'cream'),
            cube('skull', (0, 28, -11.6), (5, 5, 5.6), 'coat'), cube('crown', (0, 30.6, -11.2), (4, 0.7, 4.6), 'back'), cube('snout', (0, 26.8, -15.6), (3.2, 3, 3.6), 'coat'),
            cube('chin', (0, 25.4, -15.2), (2.6, 1, 3), 'cream'), cube('nose', (0, 27.6, -17.6), (2, 1.4, 0.6), 'nose'), *twin(cube('eye', (2.6, 28.8, -12.8), (0.4, 1.5, 1.5), 'eyes')),
            *twin(cube('ear', (4.6, 29.8, -9.8), (4, 2.2, 1), 'coat', axis='z', angle=22.5)), *twin(cube('ear_in', (4.7, 29.7, -10.4), (2.8, 1.2, 0.3), 'cream', axis='z', angle=22.5)),
            # Vara principal, y las puntas hacia delante y hacia arriba.
            *twin(limb('beam', (1.6, 30.4, -10.4), (4.4, 35, -10.4), 1.4, 'antler')), *twin(limb('beam', (4.3, 34.8, -10.4), (7, 38, -10.4), 1.2, 'antler')), *twin(limb('beam', (6.9, 37.8, -10.4), (6.5, 42.6, -10.4), 1, 'antler')),
            *twin(limb('tine', (2.4, 32, -10.4), (2.4, 34, -14.4), 1, 'antler')), *twin(limb('tine', (4.4, 35, -10.4), (4.4, 39.4, -12), 1, 'antler')), *twin(limb('tine', (7, 38, -10.4), (9.4, 40.8, -10.4), 0.9, 'antler'))]
    body = [cube('barrel', (0, 17.4, 0.6), (7.2, 7, 15.6), 'coat'), cube('chest', (0, 16.8, -6.6), (6.2, 7.2, 3), 'coat'), cube('back', (0, 21.1, 0.8), (4.6, 0.8, 14.4), 'back'), cube('rump', (0, 18.4, 7.4), (7.8, 6.4, 4), 'coat'),
            cube('belly', (0, 13.8, 0.6), (5.4, 0.8, 12.4), 'cream'), cube('patch', (0, 18, 9.6), (5.4, 5, 0.6), 'cream')]
    tail = Bone('tail', (0, 20.4, 9.4), [cube('tail', (0, 18.8, 10.4), (2.2, 4, 1.4), 'back'), cube('under', (0, 18.4, 10), (1.6, 3.8, 0.7), 'cream')])

    def leg(x, z, s):
        return [cube('thigh', (x, 12, z), (2.8, 5.4, 3.8 if z > 0 else 3.2), 'coat'), cube('shank', (x, 6, z + 0.2), (1.8, 8.4, 2), 'leg'), cube('joint', (x, 6.4, z + 0.2), (2.2, 1.8, 2.4), 'leg'), cube('hoof', (x, 0.9, z), (2.2, 1.8, 2.8), 'hoof')]

    return beast('deer', mats, (0.9, 1.7), body, head, leg, neck=(0, 19, -6.6), hips=14, spread=(2.3, -5.4, 6.6), extra=[tail], step=0.8, swing=30,
                 tracks={'tail': {'rot': wave(4.0, (0, 0, 14), times=2)}, 'h_head': {'rot': wave(4.0, (4, 10, 0))}})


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
    bones = [Bone('body', (0, 5, 0), body, [Bone('h_head', (0, 6, -8), head, [jaw]), tail, Bone('tag_name', (0, 20, 0))])]
    for mark, s in (('r', 1), ('l', -1)):
        for end_, z in (('f', -4.4), ('b', 4)):
            bones.append(Bone(f'leg_{end_}{mark}', (4.8 * s, 5, z), [
                cube('thigh', (6 * s, 4.6, z), (3.6, 3.2, 3.6), 'scale'), cube('shin', (7.2 * s, 2.2, z), (2.4, 3, 2.6), 'scale'), cube('foot', (7.6 * s, 0.6, z - 0.8), (3.2, 1.2, 4), 'plate'),
                *[cube('claw', (x * s, 0.4, z - 3), (0.6, 0.6, 0.9), 'claw') for x in (6.6, 7.6, 8.6)]]))

    def sway(length, angle):
        return {bone: {'rot': wave(length, (0, angle * k, 0), phase=-0.14 * i)} for i, (bone, k) in enumerate((('tail_a', 0.7), ('tail_b', 1), ('tail_c', 1.2)))}

    step = 1.0
    gait = {'leg_fr': 0.0, 'leg_bl': 0.0, 'leg_fl': 0.5, 'leg_br': 0.5}
    return mob('crocodile', bones, mats, (1.3, 0.8),
               idle=(5.0, {**sway(5.0, 5), 'body': {'pos': wave(5.0, (0, 0.2, 0))}, 'jaw': {'rot': [(0, (0, 0, 0)), (3.4, (0, 0, 0)), (4.0, (14, 0, 0)), (4.6, (14, 0, 0)), (5.0, (0, 0, 0))]}}),
               walk=(step, {**sway(step, 16), **{b: {'rot': wave(step, (24, 0, 0), phase=p)} for b, p in gait.items()}, 'body': {'rot': wave(step, (0, 4, 0))}}),
               attack=(0.5, {'jaw': {'rot': [(0, (0, 0, 0)), (0.18, (38, 0, 0)), (0.28, (0, 0, 0)), (0.5, (0, 0, 0))]}, 'h_head': {'rot': [(0, (0, 0, 0)), (0.18, (-18, 0, 0)), (0.28, (4, 0, 0)), (0.5, (0, 0, 0))]},
                             'body': {'pos': [(0, (0, 0, 0)), (0.18, (0, 0, 1.5)), (0.28, (0, 0.6, -5)), (0.5, (0, 0, 0))]}, 'tail_a': {'rot': [(0, (0, 0, 0)), (0.28, (0, 20, 0)), (0.5, (0, 0, 0))]}}))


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

    bones = [Bone('body', (0, 5, 0), body, [Bone('h_head', (0, 9.8, 0), head), wing(1), wing(-1), tail, Bone('tag_name', (0, 22, 0))]),
             *[Bone(f'leg_{m}', (1.7 * s, 3, 0), [cube('boot', (1.7 * s, 1.8, 0), (2, 2.4, 2.2), 'breast'), cube('foot', (1.7 * s, 0.4, -0.5), (2, 0.8, 2.6), 'talon')]) for m, s in (('r', 1), ('l', -1))]]

    # Abiertas miden el doble que plegadas.
    def beat(length, low, high, reach=1.9):
        return {f'wing_{m}': {'rot': [(0, (0, 0, high * s)), (length / 2, (0, 0, low * s)), (length, (0, 0, high * s))], 'scale': fixed((1, reach, 1), length)} for m, s in (('r', 1), ('l', -1))}

    flight = {**beat(0.6, 62, 118), 'body': {'rot': fixed((32, 0, 0), 0.6), 'pos': wave(0.6, (0, 0.5, 0))}, 'h_head': {'rot': fixed((-26, 0, 0), 0.6)},
              **{f'leg_{m}': {'rot': fixed((50, 0, 0), 0.6), 'pos': fixed((0, 1, 0.6), 0.6)} for m in 'rl'}}
    look = [(0, (0, 0, 0)), (1.6, (0, 0, 0)), (2.0, (0, 70, 0)), (3.2, (0, 70, 0)), (3.5, (0, 70, 16)), (4.2, (0, 70, 16)), (4.8, (0, 0, 0)), (6.0, (0, 0, 0))]
    claws = {**{f'wing_{m}': {'rot': [(0, (0, 0, 0)), (0.15, (0, 0, 110 * s)), (0.35, (0, 0, 60 * s)), (0.5, (0, 0, 0))]} for m, s in (('r', 1), ('l', -1))},
             'body': {'rot': [(0, (0, 0, 0)), (0.2, (-24, 0, 0)), (0.5, (0, 0, 0))]}, **{f'leg_{m}': {'rot': [(0, (0, 0, 0)), (0.2, (-60, 0, 0)), (0.5, (0, 0, 0))]} for m in 'rl'}}
    return mob('owl', bones, mats, (0.6, 1.0), density=2.0, idle=(6.0, {'body': {'pos': wave(6.0, (0, 0.12, 0), times=2)}, 'h_head': {'rot': look}}), walk=(0.6, flight), attack=(0.5, claws))


MODELS = [make() for make in (deer, crocodile, owl)]
