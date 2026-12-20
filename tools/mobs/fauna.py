"""
Los modelos de los animales de RPGRoll-Mobs (fase 5). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/mobs/fauna.py --out build/fauna --targets fmm

y los .bbmodel van a mobs/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque. Se dibujan
adultos: el plugin los encoge a la mitad mientras son crías. La lana de una oveja va en huesos aparte ("wool..."), que la
animación "sheared" encoge hasta que le vuelve a crecer.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from camuflaje import TINY, eyes, fixed, side
from creepers import skin, spike, twin
from familias import mob
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll fauna'


def fur(*stops):
    return material('fur', ramp(*stops))


def beast(name, mats, size, body, head, leg, neck, hips, spread, attack=None, extra=(), tracks=None, step=0.9, swing=28, walk=None):
    """
    Cuatro patas en diagonal. neck: pivote de la cabeza; hips: altura de las patas; spread: (x, z delante, z detrás);
    leg(x, z, s) da las piezas de cada una. extra: huesos que cuelgan del cuerpo, y tracks sus pistas en reposo. walk:
    (segundos, pistas) si no anda al paso.
    """
    x, front, back = spread
    bones = [Bone('body', (0, hips, 0), body, [
        Bone('h_head', neck, head), *extra, Bone('tag_name', (0, size[1] * 16 + 8, 0))])]
    for mark, s in (('r', 1), ('l', -1)):
        for end_, z in (('f', front), ('b', back)):
            bones.append(Bone(f'leg_{end_}{mark}', (x * s, hips, z), leg(x * s, z, s)))
    gait = {'leg_fr': 0.0, 'leg_bl': 0.0, 'leg_fl': 0.5, 'leg_br': 0.5}
    butt = {'h_head': {'rot': [(0, (0, 0, 0)), (0.15, (24, 0, 0)), (0.28, (-26, 0, 0)), (0.5, (0, 0, 0))]},
            'body': {'pos': [(0, (0, 0, 0)), (0.28, (0, 0.4, -3)), (0.5, (0, 0, 0))]}}
    return mob(name, bones, mats, size,
               idle=(4.0, {'body': {'pos': wave(4.0, (0, 0.2, 0))}, 'h_head': {'rot': wave(4.0, (3, 0, 0))}, **(tracks or {})}),
               walk=walk or (step, {**{b: {'rot': wave(step, (swing, 0, 0), phase=p)} for b, p in gait.items()},
                            'body': {'pos': wave(step, (0, 0.3, 0), times=2)}, 'h_head': {'rot': wave(step, (3, 0, 0), times=2)}}),
               attack=(0.5, attack or butt))


def shearable(creature, *wool):
    creature.anims['sheared'] = Anim(1.0, 'loop', {bone: {'scale': fixed(TINY, 1.0)} for bone in wool}, smooth=False)
    return creature


def highland_cow():
    mats = {'coat': fur('#6a300e', '#b4601e', '#e89a48'), 'fringe': fur('#86430f', '#d07c28', '#f8b862'), 'under': fur('#4a200a', '#82420f', '#b4682a'),
            'muzzle': skin('#b0806a', '#e0b8a0', '#f8dccc'), 'horn': material('bone', ramp('#8c7c5c', '#e0d4b4', '#fffaec')),
            'tip': material('bone', ramp('#2c2620', '#50463a', '#786a58')), 'hoof': skin('#241a14', '#42342a', '#64524a'), 'eyes': eyes('#180c06', '#5c3a20', glow=0)}
    head = [cube('skull', (0, 21, -12), (8, 8, 7), 'coat'), cube('muzzle', (0, 18.4, -16.4), (6.4, 4.6, 2.8), 'muzzle'),
            *twin(cube('nostril', (1.6, 19, -17.9), (1.2, 1.2, 0.4), 'hoof')), *twin(cube('eye', (4.1, 21.4, -13.8), (0.4, 1.6, 1.6), 'eyes')),
            cube('fringe', (0, 25, -12.6), (8.8, 1.8, 7.6), 'fringe'), cube('fringe', (0, 22.4, -15.8), (7, 5.4, 1), 'fringe'),
            *twin(cube('fringe', (2.6, 20.4, -16), (2, 3.2, 0.9), 'fringe')),
            *twin(cube('ear', (6.2, 21.6, -10.4), (5, 1.6, 2.6), 'fringe', axis='z', angle=-22)), *twin(cube('tuft', (7.4, 19.6, -10.4), (1.8, 3, 1), 'fringe')),
            *twin(cube('horn', (6.4, 24.6, -11), (6, 2.2, 2.2), 'horn')), *twin(limb('horn', (9, 24.6, -11), (12.6, 27.6, -11), 1.8, 'horn')),
            *twin(limb('horn_tip', (12.4, 27.4, -11), (13.2, 31, -11), 1.2, 'tip'))]
    body = [cube('barrel', (0, 17, 1), (12, 11, 19), 'coat'), cube('withers', (0, 23, -4), (9, 2.4, 8), 'fringe'), cube('spine', (0, 23, 4.6), (5, 1.2, 11), 'fringe'),
            cube('chest', (0, 16, -9.4), (9, 9, 2.6), 'fringe'), *twin(cube('skirt', (6.2, 12, -3), (1, 7, 9), 'fringe')), *twin(cube('skirt', (6.2, 12.6, 6), (1, 6, 8), 'under')),
            cube('belly', (0, 10.6, 1), (9, 2, 15), 'under')]
    tail = Bone('tail', (0, 21, 10.4), [cube('tail', (0, 16.4, 11.2), (1.6, 10, 1.6), 'coat'), cube('brush', (0, 10.4, 11.2), (2.8, 4.4, 2.8), 'fringe')])

    def leg(x, z, s):
        return [cube('leg', (x, 6.4, z), (4, 10, 4), 'coat'), cube('feather', (x, 4, z), (5, 4.6, 5), 'fringe'), cube('hoof', (x, 1, z), (4.4, 2, 4.4), 'hoof')]

    return beast('highland_cow', mats, (0.9, 1.4), body, head, leg, neck=(0, 20, -9), hips=11.5, spread=(3.8, -5.6, 7.4), extra=[tail],
                 tracks={'tail': {'rot': wave(4.0, (4, 0, 14), times=2)}})


def mountain_ram():
    mats = {'hide': fur('#4e3826', '#7e6046', '#ae8e6c'), 'wool': fur('#93846c', '#cfc2a8', '#f6eedc'), 'mane': fur('#6e5a42', '#a48c6c', '#d4c0a0'),
            'face': skin('#3c2c20', '#66503c', '#927860'), 'horn': material('bone', ramp('#5c4830', '#a48a60', '#dcc898')), 'ridge': material('bone', ramp('#3c2e1e', '#745e40', '#a89068')),
            'hoof': skin('#1c1612', '#3a3028', '#5a4e44'), 'eyes': eyes('#3c2404', '#e0a040', glow=0)}
    # Espiral de perfil: sale de la frente, baja por detrás de la oreja y vuelve hacia delante.
    coil = [(26.6, -11), (27.4, -7.6), (25.2, -4.8), (21.6, -4.6), (19, -7), (19, -10.4), (21, -12.6)]
    horns = []
    for i, ((y0, z0), (y1, z1)) in enumerate(zip(coil, coil[1:])):
        x = 4 + 0.5 * i
        horns += twin(limb('horn', (x, y0, z0), (x, y1, z1), 3 - 0.32 * i, 'horn' if i % 2 == 0 else 'ridge'))
    head = [cube('skull', (0, 21.6, -11), (6, 7, 7), 'face'), cube('snout', (0, 20, -15.6), (4.6, 4.6, 3.4), 'hide'), cube('nose', (0, 20.8, -17.4), (3, 1.4, 0.5), 'hoof'),
            *twin(cube('eye', (3.1, 22.6, -12.8), (0.4, 1.4, 1.4), 'eyes')), *twin(cube('ear', (4.6, 20.6, -8.6), (1, 1.4, 2.4), 'face')), *horns]
    body = [cube('barrel', (0, 15.6, 1), (8, 8, 15), 'hide'), cube('neck', (0, 18.6, -7.6), (5.6, 7.4, 4), 'hide', axis='x', angle=22.5), cube('tail', (0, 18, 9.2), (2, 3, 1.4), 'hide')]
    wool = [Bone('wool', (0, 15.6, 1), [cube('fleece', (0, 16.2, 1.2), (11, 9.8, 15.4), 'wool'), cube('tuft', (0, 21.6, 1.6), (8, 1.6, 12), 'wool'),
                                       *twin(cube('tuft', (5.6, 14, -1), (1.2, 6, 6), 'mane')), *twin(cube('tuft', (5.6, 15.4, 5.4), (1.2, 5, 5), 'mane'))]),
            Bone('wool_neck', (0, 18, -7.4), [cube('mane', (0, 17.4, -7.6), (8.4, 8.6, 4.4), 'mane'), cube('beard', (0, 12.6, -7.8), (5, 3.4, 3), 'mane')])]

    def leg(x, z, s):
        return [cube('leg', (x, 6.6, z), (3, 10.8, 3), 'hide'), cube('knee', (x, 6, z - 0.3), (3.4, 2, 3.2), 'face'), cube('hoof', (x, 1, z), (3.4, 2, 3.6), 'hoof')]

    rear = {'body': {'rot': [(0, (0, 0, 0)), (0.18, (-14, 0, 0)), (0.3, (10, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.18, (0, 1, 2)), (0.3, (0, 0, -5)), (0.5, (0, 0, 0))]},
            'h_head': {'rot': [(0, (0, 0, 0)), (0.18, (-10, 0, 0)), (0.3, (34, 0, 0)), (0.5, (0, 0, 0))]}}
    return shearable(beast('mountain_ram', mats, (0.9, 1.3), body, head, leg, neck=(0, 20, -8.6), hips=12, spread=(2.8, -4.6, 6.4), attack=rear, extra=wool), 'wool', 'wool_neck')


def bird(name, mats, size, body, head, leg, wing, neck, hips, shoulder, extra=(), tracks=None):
    """Dos patas y dos alas plegadas. leg(x, s) y wing(x, s) dan las piezas de cada lado; shoulder: (x, y, z) del ala."""
    sx, sy, sz = shoulder
    bones = [Bone('body', (0, hips, 0), body, [
        Bone('h_head', neck, head), *[Bone(f'wing_{m}', (sx * s, sy, sz), wing(sx * s, s)) for m, s in (('r', 1), ('l', -1))],
        *extra, Bone('tag_name', (0, size[1] * 16 + 8, 0))]),
        *[Bone(f'leg_{m}', (1.6 * s, hips, 0.4), leg(1.6 * s, s)) for m, s in (('r', 1), ('l', -1))]]

    def flap(angle):
        return {f'wing_{m}': {'rot': [(0, (0, 0, 0)), (0.12, (0, 0, -angle * s)), (0.24, (0, 0, -8 * s)), (0.36, (0, 0, -angle * s)), (0.5, (0, 0, 0))]}
                for m, s in (('r', 1), ('l', -1))}

    peck = [(0, (0, 0, 0)), (0.2, (40, 0, 0)), (0.3, (20, 0, 0)), (0.5, (0, 0, 0))]
    return mob(name, bones, mats, size, density=2.0,
               idle=(4.0, {'body': {'pos': wave(4.0, (0, 0.1, 0))}, 'h_head': {'rot': wave(4.0, (0, 14, 0))}, **(tracks or {})}),
               walk=(0.6, {'leg_r': {'rot': wave(0.6, (34, 0, 0))}, 'leg_l': {'rot': wave(0.6, (34, 0, 0), phase=0.5)},
                           'h_head': {'pos': wave(0.6, (0, 0, 0.6), times=2)}, 'body': {'rot': wave(0.6, (0, 0, 3))}}),
               attack=(0.5, {**flap(70), 'h_head': {'rot': peck}}))


def snow_grouse():
    mats = {'down': fur('#a8b4c4', '#e4ecf4', '#ffffff'), 'bar': fur('#4a4640', '#84786a', '#b8aa98'), 'shade': fur('#8494a8', '#bccad8', '#e8f0f6'),
            'comb': skin('#8c1410', '#d8342a', '#ff7a66'), 'beak': material('bone', ramp('#1c1a1c', '#3c383c', '#66606a')), 'eyes': eyes('#08080a', '#2c2c34', glow=0)}
    head = [cube('skull', (0, 11.6, -3.4), (3.6, 3.6, 3.6), 'down'), cube('beak', (0, 11.2, -5.7), (1.4, 1.2, 1.4), 'beak'), *twin(cube('eye', (1.85, 12, -4), (0.3, 0.9, 0.9), 'eyes')),
            *twin(cube('comb', (1.5, 13.3, -3.8), (0.8, 0.9, 1.8), 'comb')), cube('crest', (0, 13.5, -2.4), (2, 0.7, 2.4), 'shade'), cube('ruff', (0, 9.2, -3), (4.6, 2, 4), 'down')]
    body = [cube('barrel', (0, 6.6, 0.4), (6.4, 5.8, 8), 'down'), cube('breast', (0, 6.4, -3.4), (5.4, 4.8, 1.8), 'down'), cube('back', (0, 9.7, 0.8), (4.6, 0.8, 6), 'bar'),
            cube('rump', (0, 8, 4.6), (4.6, 3.4, 1.8), 'shade')]
    tail = Bone('tail', (0, 8.4, 4.8), [cube('fan', (0, 9.8, 6.4), (5.6, 0.8, 4), 'down', axis='x', angle=-30), *twin(cube('fan', (2.2, 9.9, 7), (1.2, 0.9, 4.2), 'bar', axis='x', angle=-30))])

    def wing(x, s):
        return [cube('wing', (x + 0.3 * s, 7, 0.6), (0.9, 4, 6.4), 'down'), cube('quill', (x + 0.8 * s, 6, 1.8), (0.5, 1.2, 5), 'bar'), cube('quill', (x + 0.8 * s, 7.8, 1), (0.5, 0.8, 4), 'shade')]

    def leg(x, s):
        return [cube('thigh', (x, 3.4, 0.4), (2.4, 2.6, 2.4), 'down'), cube('boot', (x, 1.6, 0.3), (1.8, 2, 1.8), 'down'), cube('foot', (x, 0.5, -0.4), (2.8, 1, 3.6), 'shade')]

    return bird('snow_grouse', mats, (0.4, 0.7), body, head, leg, wing, neck=(0, 9.4, -2.6), hips=4.2, shoulder=(3.4, 9, -1), extra=[tail], tracks={'tail': {'rot': wave(4.0, (6, 0, 0))}})


def jungle_fowl():
    mats = {'hackle': fur('#8c2c08', '#e8801c', '#ffd45c'), 'body': fur('#4a1408', '#a8341a', '#e0683c'), 'plume': fur('#04241c', '#0c6a4c', '#3cc48c'),
            'blue': fur('#0a1c4c', '#2450a8', '#6c9cf0'), 'comb': skin('#8c1010', '#e02a24', '#ff7c68'), 'beak': material('bone', ramp('#7c5414', '#d8a03c', '#f8dc8c')),
            'leg': skin('#8a6a18', '#d0a83c', '#f0d888'), 'eyes': eyes('#2c0c04', '#f09020', glow=0)}
    head = [cube('skull', (0, 12.6, -3.6), (3.2, 3.4, 3.2), 'hackle'), cube('beak', (0, 12.4, -5.8), (1.2, 1.1, 1.6), 'beak'), *twin(cube('eye', (1.65, 13, -4.2), (0.3, 0.9, 0.9), 'eyes')),
            *[cube('comb', (0, 14.3 + h / 2, z), (0.9, h, 1.3), 'comb') for z, h in ((-4.8, 1.6), (-3.5, 2.6), (-2.2, 1.9))], *twin(cube('wattle', (0.6, 10.6, -4.9), (0.8, 1.8, 0.9), 'comb')),
            cube('neck', (0, 10, -2.9), (3.6, 3.4, 3), 'hackle'), cube('cape', (0, 8.6, -2), (4.8, 1.8, 3.6), 'hackle')]
    body = [cube('barrel', (0, 6.6, 0.4), (5.4, 5, 7), 'body'), cube('breast', (0, 6, -3), (4.6, 4.2, 1.8), 'blue'), cube('saddle', (0, 9.2, 2), (4.4, 1, 4), 'hackle')]
    # Las plumas largas suben, se curvan y caen, cada par algo más abierto.
    plumes = [cube('root', (0, 8.6, 4.4), (3.2, 3.4, 2), 'plume')]
    for x, top, far, mat in ((0.6, 16.2, 9.6, 'plume'), (1.7, 14.4, 11, 'blue'), (2.5, 12, 9.4, 'plume')):
        for a, b, w in (((x, 9, 4.6), (x, top, 7), 1.3), ((x, top, 6.8), (x, top - 1, far), 1.2), ((x, top - 0.8, far - 0.2), (x, top - 6.6, far + 2.2), 1)):
            plumes += twin(limb('plume', a, b, w, mat))
    tail = Bone('tail', (0, 8.4, 3.8), plumes)

    def wing(x, s):
        return [cube('wing', (x + 0.3 * s, 7, 0.6), (0.9, 3.6, 5.8), 'body'), cube('quill', (x + 0.8 * s, 5.9, 1.4), (0.5, 1.4, 4.6), 'plume'), cube('quill', (x + 0.8 * s, 8, 0), (0.5, 1, 3.4), 'hackle')]

    def leg(x, s):
        return [cube('thigh', (x, 3.6, 0.4), (2, 2, 2.2), 'body'), cube('shank', (x, 1.8, 0.4), (0.9, 2.8, 0.9), 'leg'), cube('spur', (x, 2, 1.2), (0.7, 0.7, 1.2), 'beak'),
                cube('foot', (x, 0.4, -0.5), (2.2, 0.8, 2.8), 'leg')]

    return bird('jungle_fowl', mats, (0.4, 0.7), body, head, leg, wing, neck=(0, 9.4, -2.4), hips=4.2, shoulder=(2.9, 8.8, -1), extra=[tail], tracks={'tail': {'rot': wave(4.0, (5, 0, 0))}})


def zebu_cow():
    mats = {'coat': fur('#8c8478', '#d0c8b8', '#f6f0e4'), 'shade': fur('#5c554c', '#968c7e', '#c8beae'), 'dark': fur('#2c2824', '#544c44', '#80766a'), 'skin': skin('#a08474', '#d4b8a4', '#f0dccc'),
            'muzzle': skin('#201c1c', '#443c3c', '#6c6260'), 'horn': material('bone', ramp('#5c5448', '#a89c84', '#e4dcc4')), 'tip': material('bone', ramp('#1c1816', '#3c342c', '#625848')),
            'hoof': skin('#1c1612', '#3a3028', '#5a4e44'), 'eyes': eyes('#100a06', '#4c3018', glow=0)}
    head = [cube('skull', (0, 21.4, -12), (6.6, 7.6, 6), 'coat'), cube('face', (0, 19.8, -15.8), (5, 5.4, 3.6), 'shade'), cube('muzzle', (0, 18.8, -18), (5.4, 4, 2), 'muzzle'),
            *twin(cube('eye', (3.35, 22.4, -13.4), (0.4, 1.6, 1.6), 'eyes')), cube('poll', (0, 25.6, -11.6), (5, 1.6, 4.4), 'shade'),
            *twin(cube('ear', (5.2, 20.4, -10.2), (4.6, 1.2, 2.8), 'coat', axis='z', angle=-45)), *twin(cube('ear_in', (5, 20, -11.4), (3.6, 0.8, 0.8), 'skin', axis='z', angle=-45)),
            *twin(limb('horn', (2.8, 25, -10.8), (6, 28.6, -10.8), 2.2, 'horn')), *twin(limb('horn', (5.9, 28.2, -10.8), (5.9, 32, -10.8), 1.7, 'horn')), *twin(limb('tip', (5.9, 31.6, -10.8), (4.8, 34.4, -10.8), 1.2, 'tip'))]
    body = [cube('barrel', (0, 16.8, 1), (10.6, 10.4, 19), 'coat'), cube('rump', (0, 20.4, 7), (9, 4, 6), 'coat'), cube('neck', (0, 18, -8.6), (6.4, 8.6, 5), 'coat'),
            cube('hump', (0, 23.6, -4.4), (6.4, 5, 7.4), 'shade'), cube('hump_top', (0, 26.6, -3.8), (4.4, 2.6, 5), 'dark'), cube('stripe', (0, 22.4, 4), (1.8, 0.9, 11), 'dark'),
            cube('dewlap', (0, 12.6, -9.4), (1.6, 6.4, 5.4), 'skin'), cube('dewlap', (0, 10.6, -5.6), (1.4, 3.4, 5), 'skin'), cube('belly', (0, 11, 1.6), (8.4, 1.6, 14), 'shade')]
    tail = Bone('tail', (0, 21, 10.4), [cube('tail', (0, 15.8, 11), (1.2, 11.6, 1.2), 'shade'), cube('brush', (0, 9, 11), (2.4, 4.4, 2.4), 'dark')])

    def leg(x, z, s):
        return [cube('thigh', (x, 9.8, z), (4, 5, 4.6), 'coat'), cube('leg', (x, 5, z), (3, 7, 3.2), 'shade'), cube('knee', (x, 5.6, z - 0.4), (3.4, 2, 3.4), 'dark'), cube('hoof', (x, 1, z), (3.6, 2, 3.8), 'hoof')]

    return beast('zebu_cow', mats, (0.9, 1.4), body, head, leg, neck=(0, 20, -9), hips=11.5, spread=(3.2, -5.6, 7.4), extra=[tail],
                 tracks={'tail': {'rot': wave(4.0, (4, 0, 16), times=2)}})


def glow_mooshroom():
    mats = {'coat': fur('#141c3c', '#2c3c70', '#5670a8'), 'patch': fur('#4c6c8c', '#8cb4cc', '#d0ecf4'), 'muzzle': skin('#586c8c', '#94aac4', '#ccdcec'), 'horn': material('bone', ramp('#6c7c84', '#b4c8cc', '#f0fcfc')),
            'hoof': skin('#0c1020', '#20283c', '#3c485c'), 'eyes': eyes('#0c8cb0', '#b0ffff', glow=10), 'stem': skin('#8cb0a8', '#d0ece0', '#fafffa'),
            'cap': skin('#0c9478', '#2ce4b4', '#c8ffe8', glow=13), 'cap2': skin('#5c30b8', '#a06cf8', '#ecd8ff', glow=12), 'gill': material('flat', ramp('#d8fff0', '#f8fffc'), glow=13)}

    def shroom(x, y, z, h, w, cap):
        return [cube('stem', (x, y + h / 2, z), (w * 0.36, h, w * 0.36), 'stem'), cube('gill', (x, y + h, z), (w * 0.76, 0.8, w * 0.76), 'gill'), cube('cap', (x, y + h + 1, z), (w, 1.7, w), cap),
                cube('crown', (x, y + h + 2.2, z), (w * 0.6, 1.2, w * 0.6), cap)]

    head = [cube('skull', (0, 21, -12), (8, 8, 6.4), 'coat'), cube('blaze', (0, 22, -15.3), (3, 6, 0.5), 'patch'), cube('muzzle', (0, 18.6, -15.8), (6, 3.6, 1.8), 'muzzle'),
            *twin(cube('nostril', (1.6, 19, -16.8), (1, 1, 0.3), 'hoof')), *twin(cube('eye', (2.8, 21.8, -15.3), (1.4, 1.6, 0.5), 'eyes')), *twin(cube('ear', (5.2, 22, -10.6), (3, 1.4, 2.2), 'coat', axis='z', angle=-22)),
            *twin(cube('horn', (4.4, 25, -11.4), (1.4, 3, 1.4), 'horn')), *shroom(0, 24.8, -11.4, 2.4, 5, 'cap2')]
    body = [cube('barrel', (0, 17, 1), (12, 10, 18), 'coat'), *twin(cube('patch', (6.05, 17.6, 4.4), (0.5, 6, 6), 'patch')), *twin(cube('patch', (6.05, 15.6, -4.6), (0.5, 4.6, 4), 'patch')), cube('neck', (0, 18.6, -8.8), (7, 8, 3), 'coat'),
            cube('udder', (0, 11.6, 6), (5, 1.8, 5), 'muzzle'), *shroom(2.2, 21.8, -3.8, 4.4, 7, 'cap'), *shroom(-2.6, 21.8, 2.4, 3, 5.4, 'cap2'), *shroom(1.8, 21.8, 7, 2.2, 5, 'cap'),
            *twin(cube('shelf', (6.8, 13.6, 0.6), (2, 1, 3.4), 'cap'))]
    tail = Bone('tail', (0, 21, 10), [cube('tail', (0, 15.8, 10.6), (1.3, 10.4, 1.3), 'coat'), cube('tuft', (0, 10, 10.6), (2, 2.6, 2), 'cap')])

    def leg(x, z, s):
        return [cube('leg', (x, 6.6, z), (4, 11, 4), 'coat'), cube('sock', (x, 3.4, z), (4.3, 3, 4.3), 'patch'), cube('hoof', (x, 1, z), (4.3, 2, 4.3), 'hoof')]

    return beast('glow_mooshroom', mats, (0.9, 1.4), body, head, leg, neck=(0, 20, -9), hips=12, spread=(3.8, -5.6, 7.4), extra=[tail],
                 tracks={'tail': {'rot': wave(4.0, (4, 0, 14), times=2)}})


def swine(name, mats, head, body, leg, tail):
    """El lomo queda a 14, como el del cerdo vanilla: la silla que ve el jugador es la suya."""
    return beast(name, mats, (0.9, 0.9), [cube('barrel', (0, 10, 0), (10, 8, 16), 'hide'), *body], head, leg, neck=(0, 11, -7), hips=6.4, spread=(3, -5, 6), step=0.7,
                 extra=[Bone('tail', (0, 12, 8), tail)], tracks={'tail': {'rot': wave(4.0, (0, 0, 20), times=4)}})


def mud_pig():
    mats = {'hide': skin('#b4645c', '#e8a298', '#ffd0c4'), 'mud': skin('#3a2614', '#664628', '#94704a'), 'wet': skin('#24180c', '#46301a', '#6a4c2e'), 'snout': skin('#a04c4c', '#d88080', '#f8b0a8'),
            'reed': material('grip', ramp('#3c5c1c', '#74a03c', '#b8d878')), 'cattail': fur('#3c1c0c', '#744020', '#a86c3c'), 'tusk': material('bone', ramp('#a89c80', '#e4dcc4', '#fffcf0')), 'eyes': eyes('#0c0808', '#342420', glow=0)}

    def reed(x, z, dx, h):
        return [limb('reed', (x, 14, z), (x + dx, 14 + h, z), 0.9, 'reed'), limb('leaf', (x, 14, z + 0.7), (x - dx * 1.6, 14 + h * 0.6, z + 0.7), 0.7, 'reed'), cube('cattail', (x + dx, 14.8 + h, z), (1.6, 3, 1.6), 'cattail')]

    head = [cube('skull', (0, 12, -10.6), (8, 8, 7), 'hide'), cube('snout', (0, 10.6, -14.8), (4.6, 3.6, 2.2), 'snout'), *twin(cube('nostril', (1.1, 10.8, -16), (0.9, 1.3, 0.3), 'wet')), cube('mask', (0, 15.8, -10.8), (8.4, 1.4, 6), 'mud'),
            cube('drip', (2.4, 14.4, -14.2), (2, 2, 0.6), 'mud'), *twin(cube('eye', (3, 12.6, -14.15), (1.4, 1.4, 0.4), 'eyes')), *twin(cube('ear', (3.8, 15.4, -12.4), (3.2, 3.6, 1), 'hide', axis='x', angle=-22.5)), *twin(cube('tusk', (2.6, 9.8, -15), (0.8, 1.8, 0.8), 'tusk'))]
    body = [cube('mud', (0, 7, 0), (10.8, 3, 16.8), 'mud'), *twin(cube('splash', (5.2, 10, 4.4), (0.8, 4, 5), 'mud')), *twin(cube('splash', (5.2, 9.4, -3.4), (0.8, 3, 4), 'mud')), cube('crust', (0, 13.9, 5.6), (8.6, 1.6, 4.4), 'mud'),
            cube('crust', (1.4, 14.7, 5.8), (5, 0.9, 3), 'wet'), *reed(-2.4, 6.4, -0.9, 6), *reed(0.4, 5.2, 0.5, 4), *reed(2.8, 6.8, 1.2, 5)]

    def leg(x, z, s):
        return [cube('leg', (x, 3.8, z), (4, 6.4, 4), 'hide'), cube('sock', (x, 2.6, z), (4.4, 3.2, 4.4), 'mud'), cube('hoof', (x, 0.5, z), (4, 1, 4), 'wet')]

    return swine('mud_pig', mats, head, body, leg, [cube('tail', (0, 12.4, 8.8), (1, 1, 2), 'snout'), cube('curl', (0, 13.4, 9.6), (1, 2, 1), 'snout')])


def truffle_pig():
    mats = {'hide': fur('#2c1c14', '#5c4030', '#8c6850'), 'mane': fur('#14100e', '#302622', '#54463c'), 'belly': skin('#6c4c3c', '#a07c64', '#ccaa8c'), 'snout': skin('#885048', '#c08478', '#e8b8a8'),
            'hoof': skin('#100c0a', '#2a2420', '#484038'), 'truffle': skin('#14100c', '#3c3228', '#74644c', cell=1), 'stem': skin('#a89c84', '#e4dcc8', '#fffcf0'), 'cap': skin('#6c1410', '#c43028', '#f07860'),
            'cap2': skin('#5c3c20', '#a47848', '#dcb480'), 'dot': material('flat', ramp('#f4ecdc', '#fffaf0')), 'tusk': material('bone', ramp('#a89c80', '#e4dcc4', '#fffcf0')), 'eyes': eyes('#c8641c', '#f8c880', glow=0)}
    head = [cube('skull', (0, 12, -10), (7.6, 7.6, 6.4), 'hide'), cube('snout', (0, 10.6, -15.2), (4.4, 4.2, 4.8), 'hide'), cube('bridge', (0, 12.9, -14.6), (3, 0.9, 4), 'mane'), cube('disk', (0, 10.6, -17.9), (4.8, 4.6, 1), 'snout'),
            *twin(cube('nostril', (1.1, 10.8, -18.5), (0.9, 1.4, 0.3), 'hoof')), *twin(cube('eye', (3, 13.4, -13.3), (1.2, 1.2, 0.4), 'eyes')), *twin(cube('ear', (3.2, 16.6, -9.2), (2.6, 3.6, 1), 'hide', axis='z', angle=-14)),
            *twin(cube('tusk', (2.6, 10, -15.6), (0.9, 2.4, 0.9), 'tusk')), cube('crest', (0, 16.4, -9), (2.4, 1.8, 5), 'mane')]
    body = [cube('mane', (0, 14.7, -6.4), (2.8, 1.8, 3), 'mane'), cube('belly', (0, 6.4, 0), (8, 1.4, 14), 'belly'), *twin(cube('bristle', (5.1, 11.6, -4.6), (0.8, 4, 5.4), 'mane')), cube('moss', (0, 14.2, 5.6), (8, 0.8, 4), 'mane'),
            cube('stem', (-2, 15.8, 6), (1.5, 3, 1.5), 'stem'), cube('cap', (-2, 17.8, 6), (4.4, 1.8, 4.4), 'cap'), cube('crown', (-2, 19, 6), (2.8, 1, 2.8), 'cap'), cube('dot', (-3, 18, 3.8), (1, 1, 0.4), 'dot'), cube('dot', (-1.4, 19.5, 6.4), (1, 0.5, 1), 'dot'),
            cube('stem', (1.9, 15.4, 5), (1.2, 2.2, 1.2), 'stem'), cube('cap', (1.9, 16.8, 5), (3.2, 1.3, 3.2), 'cap2'), cube('truffle', (2.6, 15, 7.4), (2.4, 1.8, 2.2), 'truffle'), cube('truffle', (4.9, 10.6, 5), (1.6, 2.4, 2.4), 'truffle')]

    def leg(x, z, s):
        return [cube('ham', (x, 5.4, z), (4.2, 3.6, 4.6), 'hide'), cube('leg', (x, 3, z), (3.2, 5, 3.2), 'hide'), cube('hoof', (x, 0.8, z), (3.5, 1.6, 3.6), 'hoof')]

    return swine('truffle_pig', mats, head, body, leg, [cube('tail', (0, 11, 8.6), (1, 4, 1), 'hide'), cube('tuft', (0, 8.6, 8.6), (1.6, 1.8, 1.6), 'mane')])


def blossom_sheep():
    mats = {'hide': skin('#c8948c', '#ecc4b8', '#fff0e8'), 'wool': fur('#c4b4b4', '#ece2e0', '#ffffff'), 'face': skin('#7c5450', '#b48880', '#dcb8ac'), 'hoof': skin('#2c1c1c', '#50383a', '#785a5a'),
            'petal': skin('#d05c94', '#f49cc4', '#ffdcec'), 'heart': material('flat', ramp('#e8b83c', '#fce484')), 'leaf': skin('#3c7030', '#70ac50', '#b4dc88'), 'twig': material('wood', ramp('#3c2420', '#684440', '#946c64')), 'eyes': eyes('#180c10', '#5c3444', glow=0)}

    def flower(x, y, z, wide=3, flank=False):
        thin, slim = 0.7, wide * 0.42
        arms = ((thin, wide, slim), (thin, slim, wide)) if flank else ((wide, thin, slim), (slim, thin, wide))
        heart = (x + 0.3 * side(x), y, z) if flank else (x, y + 0.3, z)
        return [*[cube('petal', (x, y, z), arm, 'petal') for arm in arms], cube('heart', heart, (0.9, 0.9, 0.9), 'heart')]

    head = [cube('skull', (0, 20, -11), (6, 6.6, 7), 'face'), cube('muzzle', (0, 18.4, -14.9), (4.4, 3.4, 1.2), 'hide'), cube('nose', (0, 19.4, -15.6), (1.8, 0.9, 0.4), 'hoof'), *twin(cube('eye', (2, 21, -14.6), (1.2, 1.3, 0.4), 'eyes')),
            *twin(cube('ear', (4.6, 20.4, -9.6), (3.6, 1.6, 2), 'face', axis='z', angle=-22.5)), cube('crown', (0, 23.5, -11), (6.8, 1, 7.4), 'leaf'), *twin(limb('twig', (2.4, 23.4, -9.4), (4.6, 28, -9.4), 0.9, 'twig')),
            *flower(0, 24.3, -13.6), *flower(2.5, 24.3, -10.6, 2.4), *flower(-2.5, 24.3, -11, 2.4), *twin(cube('bud', (4.7, 28.2, -9.4), (1.9, 1.9, 1.9), 'petal'))]
    body = [cube('barrel', (0, 15, 1), (8, 7, 15), 'hide'), cube('neck', (0, 17.4, -7.4), (5, 6, 3.4), 'hide'), cube('tail', (0, 15.6, 9.4), (2, 3, 1.6), 'hide')]
    extra = [Bone('wool', (0, 15.4, 1), [cube('fleece', (0, 15.6, 1), (11.6, 10, 16), 'wool'), cube('puff', (0, 21, 1), (9, 1.6, 13), 'wool'), *twin(cube('puff', (6.2, 15.4, 1), (1.4, 7, 12), 'wool')), cube('puff', (0, 16, 9.4), (8, 7, 1.4), 'wool')]),
             Bone('wool_neck', (0, 18, -7.4), [cube('ruff', (0, 17.8, -7.4), (8.6, 8, 3.6), 'wool')]),
             Bone('petals', (0, 15.4, 1), [*flower(2.4, 22.1, -3), *flower(-2.8, 22.1, 1.4, 2.4), *flower(1.4, 22.1, 5), *flower(7.2, 16.8, -2.4, flank=True), *flower(7.2, 14, 4, 2.4, True), *flower(-7.2, 14.6, -1, 2.4, True), *flower(-7.2, 17, 4.6, flank=True),
                                         *[cube('leaf', at, (1.6, 0.7, 2), 'leaf') for at in ((4.2, 22, -1.2), (-0.8, 22, 3.4), (-3.4, 22, -2))]])]

    def leg(x, z, s):
        return [cube('leg', (x, 6.6, z), (3.2, 11, 3.2), 'hide'), cube('sock', (x, 3.4, z), (3.5, 3, 3.5), 'face'), cube('hoof', (x, 1, z), (3.6, 2, 3.7), 'hoof')]

    return shearable(beast('blossom_sheep', mats, (0.9, 1.3), body, head, leg, neck=(0, 19, -8.4), hips=12, spread=(2.8, -4.6, 6.4), extra=extra), 'wool', 'wool_neck', 'petals')


def ice_goat():
    mats = {'coat': fur('#8ca0b4', '#d0dce8', '#ffffff'), 'shade': fur('#64788c', '#a4b8c8', '#dce8f0'), 'face': skin('#7c8c9c', '#b8c8d4', '#e8f0f6'), 'ice': material('crystal', ramp('#2c84bc', '#84d0f4', '#f0fcff'), glow=6),
            'frost': material('crystal', ramp('#88c8e8', '#c8ecfc', '#ffffff'), glow=3), 'hoof': skin('#1c2630', '#3c4c5c', '#64788c'), 'eyes': eyes('#0c3c5c', '#70d0f8', glow=4)}
    curve_ = [(2, 24.4, -11), (2, 29.4, -9), (2, 32.6, -5.2), (2, 33.4, -1)]
    horns = [p for a, b, w in zip(curve_, curve_[1:], (2.3, 1.8, 1.2)) for p in twin(limb('horn', a, b, w, 'ice'))]
    head = [cube('skull', (0, 21.6, -11), (5.4, 6.4, 6.4), 'coat'), cube('snout', (0, 20, -15.2), (4, 4, 3), 'face'), cube('nose', (0, 21, -16.8), (2, 1, 0.4), 'hoof'), *twin(cube('eye', (2.8, 22.6, -12.8), (0.4, 1.3, 1.5), 'eyes')),
            *twin(cube('ear', (4.2, 22.6, -9.4), (3, 1.2, 1.8), 'coat', axis='z', angle=22.5)), cube('beard', (0, 16.4, -14.6), (2, 4.4, 1.6), 'shade'), cube('beard', (0, 13.9, -14.6), (1.1, 1.6, 1), 'frost'),
            *horns, *twin(cube('ring', (2, 25.4, -10.6), (2.8, 1, 2.8), 'frost', axis='x', angle=22.5))]
    body = [cube('barrel', (0, 16, 1), (9, 10, 15.6), 'coat'), cube('neck', (0, 19, -7.6), (6, 8, 4), 'coat', axis='x', angle=22.5), cube('withers', (0, 21.4, -2.6), (7, 2, 7), 'coat'),
            *twin(cube('skirt', (4.7, 11.4, 1), (1, 5.4, 13), 'shade')), cube('belly', (0, 10, 1), (7.4, 2.6, 13), 'shade'), *twin(cube('icicle', (4.7, 7.8, -3), (0.9, 2.4, 1.2), 'frost')), *twin(cube('icicle', (4.7, 8, 3.4), (0.9, 2, 1.2), 'frost')),
            *twin(cube('tuft', (4.8, 18, -4), (1, 5, 4), 'shade')), *spike('shard', (1.6, 21.4, -3.6), 4.4, 1.8, 'ice', 'z', -18), *spike('shard', (-1.4, 21.4, -1), 5.4, 2, 'ice', 'z', 14), *spike('shard', (0.6, 20.8, 2.6), 3.4, 1.6, 'ice', 'x', 18)]
    tail = Bone('tail', (0, 20, 8.6), [cube('tail', (0, 21.4, 9.4), (2.4, 4, 2), 'coat', axis='x', angle=-22.5)])

    def leg(x, z, s):
        return [cube('thigh', (x, 9, z), (3.8, 5, 4.2), 'coat'), cube('leg', (x, 4.6, z), (2.6, 7, 2.8), 'face'), cube('cuff', (x, 5.8, z), (3.4, 2, 3.6), 'shade'), cube('hoof', (x, 1, z), (3, 2, 3.4), 'hoof')]

    ram = {'h_head': {'rot': [(0, (0, 0, 0)), (0.2, (-20, 0, 0)), (0.32, (42, 0, 0)), (0.5, (0, 0, 0))]}, 'body': {'pos': [(0, (0, 0, 0)), (0.2, (0, 0, 2)), (0.32, (0, 0, -4)), (0.5, (0, 0, 0))]}}
    return beast('ice_goat', mats, (0.9, 1.3), body, head, leg, neck=(0, 20, -8.4), hips=10.6, spread=(2.8, -4.8, 6.4), attack=ram, extra=[tail], tracks={'tail': {'rot': wave(4.0, (10, 0, 0), times=3)}})


def hopper(name, mats, size, body, head, leg, neck, hips, spread, tail, leap):
    """Salta en vez de andar: las patas de atrás empujan a la vez y las de delante las esperan."""
    step = 0.5
    hop = (step, {**{f'leg_f{m}': {'rot': wave(step, (34, 0, 0), phase=0.5)} for m in 'rl'}, **{f'leg_b{m}': {'rot': wave(step, (40, 0, 0))} for m in 'rl'},
                  'body': {'pos': [(0, (0, 0, 0)), (0.2, (0, leap, 0)), (step, (0, 0, 0))], 'rot': wave(step, (8, 0, 0))}})
    return beast(name, mats, size, body, head, leg, neck, hips, spread, extra=[tail], tracks={tail.name: {'rot': wave(4.0, (8, 10, 0))}}, walk=hop)


def dune_jerboa():
    mats = {'fur': fur('#a06c34', '#dcac68', '#fce0ac'), 'belly': fur('#c8b494', '#f0e4cc', '#fffcf4'), 'ear': skin('#b46c5c', '#e8a894', '#ffdccc'), 'tuft': fur('#1c1410', '#3c2c24', '#644c40'), 'nose': skin('#a05048', '#d88478', '#f8b8a8'), 'eyes': eyes('#080406', '#2c1c1c', glow=0)}
    head = [cube('skull', (0, 8.6, -3.2), (4.2, 4, 4), 'fur'), cube('snout', (0, 7.7, -5.6), (2.4, 2, 1.4), 'belly'), cube('nose', (0, 8.3, -6.4), (0.9, 0.8, 0.4), 'nose'), *twin(cube('eye', (2.15, 9, -3.9), (0.4, 1.6, 1.6), 'eyes')),
            *twin(cube('ear', (2.2, 13.4, -2), (2.6, 7, 0.9), 'fur', axis='z', angle=-16)), *twin(cube('ear_in', (2.2, 13.3, -2.5), (1.6, 5.6, 0.4), 'ear', axis='z', angle=-16)), *twin(cube('whisker', (2, 7.4, -5.8), (2.4, 0.4, 0.4), 'belly'))]
    body = [cube('barrel', (0, 5.6, 0.6), (4.6, 4.8, 5.6), 'fur'), cube('belly', (0, 4.2, -0.2), (3.8, 2.6, 5), 'belly'), cube('rump', (0, 5.6, 3.4), (3.8, 3.8, 1.4), 'fur')]
    tail = Bone('tail', (0, 5, 3.8), [limb('tail', (0, 5, 3.8), (0, 3.4, 9), 0.9, 'fur'), limb('tail', (0, 3.4, 8.8), (0, 7, 13), 0.9, 'fur'), cube('tuft', (0, 7.6, 13.6), (2.2, 2.6, 2.2), 'tuft'), cube('tip', (0, 9.4, 14), (1.6, 1.8, 1.6), 'belly')])

    def leg(x, z, s):
        if z < 0:
            return [cube('arm', (x, 3.2, z - 0.4), (1, 2.6, 1), 'belly'), cube('paw', (x, 2, z - 0.8), (1, 0.8, 1.4), 'nose')]
        x += 0.5 * s
        return [cube('thigh', (x, 4.2, z - 0.2), (1.6, 3.6, 3.4), 'fur'), limb('shank', (x, 3, z + 0.8), (x, 0.6, z - 0.4), 0.9, 'belly'), cube('foot', (x, 0.4, z - 1.8), (1.4, 0.8, 5), 'belly')]

    return hopper('dune_jerboa', mats, (0.4, 0.5), body, head, leg, neck=(0, 7.4, -1.8), hips=4.4, spread=(1.6, -2, 2), tail=tail, leap=3.2)


def meadow_hare():
    mats = {'fur': fur('#5c3c20', '#a47848', '#dcb880'), 'ruff': fur('#8c6034', '#cc9c60', '#f4d4a0'), 'belly': fur('#b8a88c', '#ece0c8', '#fffcf0'), 'tip': fur('#100c0a', '#2c221c', '#4c3e34'), 'ear': skin('#a06c5c', '#d8a490', '#f8d4c4'),
            'nose': skin('#4c2c28', '#805048', '#b07c70'), 'eyes': eyes('#2c1404', '#e09434', glow=0)}
    head = [cube('skull', (0, 10, -4.6), (3.8, 4, 4.8), 'fur'), cube('muzzle', (0, 9.2, -7.4), (2.8, 2.4, 1.4), 'belly'), cube('nose', (0, 10, -8.2), (1, 0.8, 0.4), 'nose'), *twin(cube('eye', (1.95, 10.6, -5.4), (0.4, 1.3, 1.3), 'eyes')), *twin(cube('cheek', (1.7, 8.8, -5), (1, 1.6, 2.4), 'belly')),
            *twin(cube('ear', (1.4, 14.6, -2.6), (1.5, 6, 0.9), 'fur', axis='x', angle=16)), *twin(cube('ear_in', (1.4, 14.3, -3.2), (0.8, 4.8, 0.4), 'ear', axis='x', angle=16)), *twin(cube('ear_tip', (1.4, 18, -1.6), (1.6, 1.8, 1), 'tip', axis='x', angle=16))]
    body = [cube('barrel', (0, 6.6, 0.4), (4.2, 4.4, 8.4), 'fur'), cube('haunch', (0, 7, 3), (4.8, 5, 4.4), 'ruff'), cube('chest', (0, 7, -3.4), (4, 4.4, 2), 'ruff'), cube('neck', (0, 8.6, -3.2), (3, 3, 3), 'fur'), cube('belly', (0, 4.5, 0), (3.4, 0.9, 7), 'belly')]
    tail = Bone('tail', (0, 7.6, 5), [cube('tail', (0, 8.2, 5.8), (1.8, 2.4, 1.6), 'belly'), cube('back', (0, 8.8, 5.2), (1.6, 2, 0.8), 'tip')])

    def leg(x, z, s):
        if z < 0:
            return [cube('arm', (x, 2.9, z), (1.3, 5.4, 1.4), 'fur'), cube('paw', (x, 0.5, z - 0.5), (1.5, 1, 2.2), 'belly')]
        x += 0.6 * s
        return [cube('thigh', (x, 4.8, z - 0.2), (1.8, 4.4, 4), 'ruff'), limb('shank', (x, 3.2, z + 1.4), (x, 0.8, z + 0.4), 1.2, 'fur'), cube('foot', (x, 0.5, z - 1.4), (1.6, 1, 5.4), 'belly')]

    return hopper('meadow_hare', mats, (0.4, 0.5), body, head, leg, neck=(0, 8.6, -3), hips=5.4, spread=(1.4, -3, 3), tail=tail, leap=3)


def iceberg_bear():
    mats = {'coat': fur('#9cacbc', '#dce4ec', '#ffffff'), 'shade': fur('#748aa0', '#b0c4d4', '#e4eef4'), 'ice': material('crystal', ramp('#2478b4', '#78c8f0', '#f0fcff'), glow=5), 'floe': material('crystal', ramp('#70b4d8', '#b8e4f8', '#ffffff'), glow=2),
            'muzzle': skin('#a8b0b8', '#dce0e4', '#ffffff'), 'nose': skin('#101418', '#2c343c', '#505c68'), 'claw': material('bone', ramp('#2c343c', '#56646e', '#8c9ca8')), 'eyes': eyes('#040c14', '#1c3c54', glow=0)}
    head = [cube('skull', (0, 17.6, -15.4), (8, 7.6, 7), 'coat'), cube('muzzle', (0, 16, -20), (5, 4, 3.4), 'muzzle'), cube('nose', (0, 17.4, -21.9), (2.4, 1.6, 0.6), 'nose'), *twin(cube('eye', (2.4, 18.8, -19), (1.2, 1.2, 0.4), 'eyes')), *twin(cube('ear', (3.6, 22, -13), (2.4, 2.4, 1.4), 'shade')),
            cube('brow', (0, 21.4, -16.4), (6, 1, 4), 'floe'), *twin(cube('jowl', (4, 14.8, -14), (1.2, 3.4, 4), 'shade'))]
    body = [cube('shoulders', (0, 16, -5.6), (14, 13, 12), 'coat'), cube('rump', (0, 15.4, 6), (15, 13, 13), 'coat'), cube('neck', (0, 17, -11.8), (9, 9, 4), 'coat'), cube('belly', (0, 9, 1), (12, 2, 20), 'shade'),
            cube('floe', (0, 22.8, -6), (12.6, 1.6, 9.6), 'floe'), cube('floe', (0, 22.4, 6), (13.4, 1.6, 10.6), 'floe'), cube('slab', (1.6, 24.2, 5.4), (7.6, 1.8, 6.4), 'ice'), cube('slab', (-2, 24.4, -6.4), (6, 2, 5.4), 'ice'),
            *spike('berg', (3.6, 23.8, -5), 8, 3, 'ice', 'z', -16), *spike('berg', (-2, 25, -5.4), 7, 3.4, 'ice', 'z', 10), *spike('berg', (-4, 23, 4.4), 8.4, 3.4, 'ice', 'z', 18), *spike('berg', (1.6, 24.6, 6), 7.4, 3.6, 'ice', 'x', 14), *spike('berg', (4.6, 23, 9), 4.6, 2.4, 'ice', 'z', -22),
            *twin(cube('icicle', (7.4, 8.4, 2), (1, 3, 1.4), 'floe')), *twin(cube('icicle', (7.4, 8.8, 5), (1, 2.2, 1.2), 'floe')), *twin(cube('tuft', (7.3, 15, -5), (1, 7, 7), 'shade')), cube('tail', (0, 17.6, 13), (3, 3, 2), 'shade')]

    def leg(x, z, s):
        return [cube('leg', (x, 6, z), (5.6, 10, 6), 'coat'), cube('cuff', (x, 3.4, z - 0.2), (6.2, 3, 6.6), 'shade'), cube('paw', (x, 1, z - 0.8), (6, 2, 7), 'coat'), *[cube('claw', (x + d, 0.6, z - 4.6), (1, 1, 1.4), 'claw') for d in (-1.8, 0, 1.8)]]

    maul = {'body': {'rot': [(0, (0, 0, 0)), (0.2, (-24, 0, 0)), (0.32, (12, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.2, (0, 2, 2)), (0.32, (0, 0, -4)), (0.5, (0, 0, 0))]},
            **{f'leg_f{m}': {'rot': [(0, (0, 0, 0)), (0.2, (-70, 0, 0)), (0.32, (-10, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.2, (0, 5, 0)), (0.5, (0, 0, 0))]} for m in 'rl'},
            'h_head': {'rot': [(0, (0, 0, 0)), (0.2, (-10, 0, 0)), (0.32, (22, 0, 0)), (0.5, (0, 0, 0))]}}
    return beast('iceberg_bear', mats, (1.4, 1.4), body, head, leg, neck=(0, 17, -12), hips=10, spread=(4.4, -6.6, 8), attack=maul, step=1.2, swing=22)


def reef_turtle():
    mats = {'skin': skin('#2c5c50', '#5ca08c', '#a4d8c0'), 'shell': material('scales', ramp('#4c3014', '#94682c', '#d8ac5c'), size=4), 'rim': skin('#6c4c1c', '#b88c40', '#ecc880'), 'belly': skin('#a89058', '#e0cc90', '#fcf4cc'),
            'pink': skin('#b02c6c', '#f060a0', '#ffb4d4'), 'orange': skin('#b04410', '#f4842c', '#ffcc80'), 'blue': skin('#3c34a8', '#746cf0', '#c0bcff'), 'polyp': material('flat', ramp('#ffe8b0', '#fffce0'), glow=5), 'eyes': eyes('#040c0c', '#1c3c3c', glow=0)}
    head = [cube('skull', (0, 4.6, -12.6), (5.4, 4.6, 5.4), 'skin'), cube('beak', (0, 3.8, -15.6), (3.8, 2.6, 1.2), 'belly'), *twin(cube('eye', (2.75, 5.4, -13.8), (0.4, 1.4, 1.4), 'eyes')), cube('crest', (0, 7, -12.2), (3.4, 0.7, 3.6), 'rim')]

    def branch(x, z, h, mat, lean):
        y = 8.4
        return [cube('coral', (x, y + h / 2, z), (1.6, h, 1.6), mat), limb('coral', (x, y + h * 0.4, z), (x + lean, y + h * 0.95, z), 1.2, mat), limb('coral', (x, y + h * 0.55, z), (x, y + h * 1.1, z + abs(lean) * 0.8), 1.1, mat), cube('polyp', (x, y + h, z), (1, 0.9, 1), 'polyp')]

    body = [cube('neck', (0, 4, -9.6), (4.4, 3.4, 3), 'skin'), cube('plastron', (0, 2.4, 0.6), (14, 2, 17), 'belly'), cube('rim', (0, 4.2, 0.6), (18, 2, 19), 'rim'), cube('shell', (0, 6, 0.6), (15.6, 2.4, 16.6), 'shell'), cube('dome', (0, 7.8, 0.6), (11, 2, 12.6), 'shell'),
            *branch(-3, -2.4, 6, 'pink', -2.6), *branch(3.2, 2.8, 5, 'orange', 2.4), *branch(-1.6, 5, 3.8, 'blue', -1.8), cube('brain', (2.8, 9, -3), (3.6, 2.4, 3.4), 'blue'), cube('brain', (-4.4, 8, 3), (2.6, 2, 3), 'orange'), cube('fan', (5.4, 9.2, -0.4), (0.9, 5, 4.6), 'pink', axis='z', angle=-22.5),
            cube('tail', (0, 3, 10.4), (2, 1.4, 2.6), 'skin')]

    def leg(x, z, s):
        if z < 0:
            return [cube('flipper', (x + 4.4 * s, 2.6, z), (9, 1.2, 4), 'skin'), cube('blade', (x + 8.4 * s, 2.5, z + 1.8), (3.6, 1, 4.4), 'rim')]
        return [cube('flipper', (x + 1.2 * s, 2, z + 1.8), (3.6, 1.2, 5.2), 'skin'), cube('web', (x + 1.8 * s, 1.9, z + 4.6), (3.4, 1, 2), 'rim')]

    stroke = (1.2, {'leg_fr': {'rot': wave(1.2, (0, 24, 18))}, 'leg_fl': {'rot': wave(1.2, (0, -24, -18))}, 'leg_br': {'rot': wave(1.2, (0, 16, 0), phase=0.5)}, 'leg_bl': {'rot': wave(1.2, (0, -16, 0), phase=0.5)},
                    'body': {'pos': wave(1.2, (0, 0.4, 0))}, 'h_head': {'rot': wave(1.2, (6, 0, 0))}})
    return beast('reef_turtle', mats, (1.2, 0.4), body, head, leg, neck=(0, 4, -9.6), hips=3, spread=(6.4, -5.4, 7.4), walk=stroke)


def ember_frog():
    mats = {'hide': material('cracked', ramp('#140c0c', '#2c1c1a', '#4c3430'), energy=ramp('#b01c04', '#f4501c', '#ffc060'), every=70), 'red': skin('#8c140c', '#dc3420', '#ff8458'), 'belly': skin('#b85c18', '#f0a040', '#ffe0a0'),
            'black': skin('#100a0a', '#241a1a', '#40302e'), 'ember': material('orb', ramp('#c03408', '#ff8c24', '#fff0a0'), glow=12), 'eyes': eyes('#d05404', '#ffd850', glow=10)}
    head = [cube('jaw', (0, 3.4, -4), (7, 1.8, 5), 'belly'), cube('skull', (0, 5.2, -3.8), (7.2, 2.2, 5.2), 'red'), *twin(cube('bulge', (2.4, 7, -3.2), (2.2, 2, 2.4), 'black')), *twin(cube('eye', (2.7, 7.1, -4.3), (1.6, 1.4, 0.5), 'eyes')), cube('mouth', (0, 4.3, -6.5), (5.6, 0.5, 0.4), 'black')]
    body = [cube('barrel', (0, 4.2, 1.4), (6.6, 4, 6.6), 'red'), cube('back', (0, 6.4, 1.2), (5, 0.8, 6.4), 'hide'), *twin(cube('flank', (3.4, 4.6, 1.4), (0.6, 2.4, 5), 'hide')), cube('belly', (0, 2.2, 1.2), (5.4, 0.8, 6), 'belly'),
            cube('ember', (0, 6.9, 0), (1.6, 0.8, 1.6), 'ember'), cube('ember', (0, 6.9, 2.8), (1.2, 0.8, 1.2), 'ember')]
    throat = Bone('throat', (0, 3, -4.6), [cube('throat', (0, 2.5, -4.8), (4.2, 1.4, 3.2), 'ember')])

    def leg(x, z, s):
        if z < 0:
            return [cube('arm', (x + 0.4 * s, 2, z), (1.6, 3.4, 1.6), 'black'), cube('hand', (x + 0.8 * s, 0.3, z - 1), (3, 0.6, 3), 'red')]
        return [cube('thigh', (x + 1.2 * s, 2.8, z - 0.4), (2.2, 2.6, 4.2), 'hide'), cube('shin', (x + 1.6 * s, 1.2, z), (1.6, 1.4, 4.6), 'black'), cube('foot', (x + 2 * s, 0.3, z - 2), (3, 0.6, 4), 'red')]

    leap = (0.5, {**{f'leg_b{m}': {'rot': wave(0.5, (34, 0, 0))} for m in 'rl'}, **{f'leg_f{m}': {'rot': wave(0.5, (24, 0, 0), phase=0.5)} for m in 'rl'}, 'body': {'pos': [(0, (0, 0, 0)), (0.2, (0, 3, 0)), (0.5, (0, 0, 0))], 'rot': wave(0.5, (10, 0, 0))}})
    return beast('ember_frog', mats, (0.5, 0.5), body, head, leg, neck=(0, 4.4, -1.6), hips=3, spread=(2.6, -1.4, 3.6), extra=[throat], walk=leap,
                 tracks={'throat': {'scale': [(0, (1, 1, 1)), (0.5, (1.25, 1.5, 1.25)), (1, (1, 1, 1)), (1.5, (1.25, 1.5, 1.25)), (2, (1, 1, 1)), (4, (1, 1, 1))]}})


def geode_bat():
    """En reposo cuelga cabeza abajo: un murciélago despierto no para quieto. La cabeza no es un hueso h_: FMM lo orienta por su cuenta."""
    mats = {'fur': fur('#241838', '#4c3470', '#8464b0'), 'rock': skin('#343038', '#5c5864', '#8c8898'), 'arm': skin('#1c1428', '#3c2c54', '#644c84'), 'glass': material('crystal', ramp('#6c2cb4', '#b478f0', '#f8e8ff'), glow=8), 'ear': skin('#8c58a8', '#c894dc', '#f0d4fc'), 'eyes': eyes('#a03cf0', '#f4d0ff', glow=12)}
    head = [cube('skull', (0, 11, -0.6), (4.4, 3.8, 4), 'fur'), cube('snout', (0, 10.2, -2.9), (2, 1.6, 1), 'ear'), *twin(cube('eye', (1.2, 11.6, -2.7), (1, 1, 0.4), 'eyes')), *twin(cube('ear', (1.8, 14.2, -0.4), (2, 3.8, 0.9), 'fur', axis='z', angle=-16)), *twin(cube('ear_in', (1.8, 14, -0.9), (1.1, 2.6, 0.4), 'ear', axis='z', angle=-16))]
    body = [cube('chest', (0, 6.8, 0), (3.8, 5.4, 3), 'fur'), cube('geode', (0, 7, 1.6), (3.2, 4.2, 1.4), 'rock'), *spike('crystal', (0, 8, 2), 3, 1.4, 'glass', 'x', 62), *spike('crystal', (0.8, 6, 2), 2.2, 1.1, 'glass', 'x', 80),
            *twin(cube('foot', (0.9, 3.4, 0), (0.9, 1.6, 0.9), 'arm'))]
    sides = (('r', 1), ('l', -1))
    wings = []
    for m, s in sides:
        tip = Bone(f'tip_{m}', (7 * s, 9.6, 0.4), [cube('finger', (10 * s, 9.6, 0.4), (6.4, 0.9, 0.9), 'arm'), cube('pane', (9.4 * s, 7.2, 0.5), (4.6, 4.2, 0.5), 'glass'), cube('pane', (12 * s, 8, 0.5), (1.8, 2.6, 0.5), 'glass')])
        wings.append(Bone(f'wing_{m}', (1.8 * s, 9.2, 0.4), [cube('arm', (4.4 * s, 9.6, 0.4), (5.4, 1, 1), 'arm'), cube('pane', (4.4 * s, 6.6, 0.5), (5.2, 5.4, 0.5), 'glass'), cube('strut', (6.8 * s, 6.8, 0.5), (0.7, 5.4, 0.8), 'arm')], [tip]))
    bones = [Bone('body', (0, 7.2, 0), body, [Bone('head', (0, 9.4, 0), head), *wings, Bone('tag_name', (0, 20, 0))])]
    beat = 0.4
    flight = {'body': {'pos': wave(beat, (0, 1, 0)), 'rot': fixed((24, 0, 0), beat)}, **{f'wing_{m}': {'rot': wave(beat, (0, 0, 48 * s))} for m, s in sides},
              **{f'tip_{m}': {'rot': wave(beat, (0, 0, 34 * s), phase=0.2)} for m, s in sides}}
    roost = {'body': {'rot': wave(4.0, (2, 0, 2), base=(0, 0, 180))}, 'head': {'rot': wave(4.0, (0, 12, 0))},
             **{f'wing_{m}': {'rot': fixed((0, -82 * s, 0), 4.0), 'pos': fixed((0, 0, 2.4), 4.0)} for m, s in sides}, **{f'tip_{m}': {'rot': fixed((0, -158 * s, 0), 4.0)} for m, s in sides}}
    return mob('geode_bat', bones, mats, (0.5, 0.9), density=2.0, idle=(4.0, roost), walk=(beat, flight), attack=(0.4, {'head': {'rot': [(0, (0, 0, 0)), (0.15, (30, 0, 0)), (0.4, (0, 0, 0))]}}))


def squid(name, mats, mantle, arm, extra=(), tracks=None, idle=3.0, swim=1.2):
    """Ocho brazos en corona bajo el manto: se abren y se cierran para nadar. arm(x, z, i): sus piezas, hacia abajo desde y = 3."""
    bones, out = [], []
    for i in range(8):
        a = math.radians(45 * (i + 0.5))
        x, z = 4 * math.sin(a), -4 * math.cos(a)
        bones.append(Bone(f'arm_{i}', (x, 3, z), arm(x, z, i)))
        out.append((f'arm_{i}', math.cos(a), math.sin(a)))

    def pulse(length, base, amp):
        return {**{b: {'rot': wave(length, (-amp * z, 0, -amp * x), base=(-base * z, 0, -base * x))} for b, z, x in out}, 'body': {'pos': wave(length, (0, 0.6, 0))}, **(tracks or {})}

    snap = {b: {'rot': [(0, (0, 0, 0)), (0.2, (-60 * z, 0, -60 * x)), (0.5, (0, 0, 0))]} for b, z, x in out}
    return mob(name, [Bone('body', (0, 3, 0), mantle, [*bones, *extra, Bone('tag_name', (0, 26, 0))])], mats, (0.8, 0.8),
               idle=(idle, pulse(idle, 12, 5)), walk=(swim, pulse(swim, 22, 18)), attack=(0.5, snap))


def abyssal_squid():
    mats = {'mantle': skin('#1c0818', '#481838', '#8c3c64'), 'shade': skin('#100410', '#2c0c24', '#541c40'), 'sucker': skin('#8c5c6c', '#cc98a4', '#f4d0d4'), 'spot': material('orb', ramp('#2060b0', '#60c8ff', '#e8ffff'), glow=12), 'eyes': eyes('#8cb8c8', '#f4ffff', glow=10), 'pupil': material('flat', ramp('#08040a', '#140c18'))}
    mantle = [cube('mantle', (0, 9, 0), (10, 12, 10), 'mantle'), cube('crown', (0, 17, 0), (7.4, 5, 7.4), 'mantle'), cube('point', (0, 20.6, 0), (4, 3, 4), 'shade'), *twin(cube('fin', (5.6, 17.2, 0), (4.6, 5, 1), 'shade')), cube('collar', (0, 3.4, 0), (11, 1.8, 11), 'shade'),
              *twin(cube('eye', (5.1, 6.8, -1.6), (0.8, 4, 4), 'eyes')), *twin(cube('pupil', (5.55, 6.8, -1.8), (0.3, 1.4, 2.4), 'pupil')), *[cube('spot', (x, y, -5.1), (1, 1, 0.5), 'spot') for x, y in ((-2.6, 12.4), (0, 10), (2.6, 12.4), (-2.6, 7), (2.6, 7))]]

    def arm(x, z, i):
        long_ = i in (0, 7)
        n = 22 if long_ else 15
        out = [cube('arm', (x, 3 - n * 0.25, z), (2, n / 2, 2), 'mantle'), cube('arm', (x, 3 - n * 0.7, z), (1.4, n * 0.45, 1.4), 'shade'), cube('sucker', (x * 0.72, 3 - n * 0.35, z * 0.72), (0.8, n * 0.5, 0.8), 'sucker')]
        return out + ([cube('club', (x, 3 - n, z), (2.6, 4, 2.6), 'mantle'), cube('lure', (x, 1 - n, z), (1.2, 1, 1.2), 'spot')] if long_ else [])

    return squid('abyssal_squid', mats, mantle, arm)


def lantern_squid():
    mats = {'mantle': skin('#0c3c44', '#1c7c84', '#68c8c4'), 'shade': skin('#08242c', '#14505c', '#388c94'), 'glow': material('orb', ramp('#109078', '#48f0c8', '#e8fff8'), glow=14), 'brass': material('trim', ramp('#4c3410', '#a87c2c', '#f0d078')),
            'flame': material('orb', ramp('#d06810', '#ffc040', '#fffce0'), glow=15), 'eyes': eyes('#20b0a0', '#e0fff8', glow=12), 'stalk': skin('#0c3038', '#1c6068', '#48a0a0')}
    mantle = [cube('mantle', (0, 8.6, 0), (9.4, 11, 9.4), 'mantle'), cube('crown', (0, 15.4, 0), (7, 3.4, 7), 'mantle'), cube('cap', (0, 17.8, 0), (4.4, 2, 4.4), 'shade'), cube('collar', (0, 3.4, 0), (10.4, 1.6, 10.4), 'shade'), *twin(cube('fin', (5.4, 13.6, 0.6), (2.8, 4.6, 1), 'shade')),
              *twin(cube('eye', (2.4, 7.4, -4.8), (1.9, 2.4, 0.5), 'eyes')), *twin(cube('stripe', (4.8, 9, 0.6), (0.5, 7, 1.4), 'glow')), *[cube('freckle', (x, y, -4.8), (0.9, 0.9, 0.4), 'glow') for x, y in ((-2.8, 12), (0.4, 11), (2.9, 12.6))],
              limb('stalk', (0, 17.6, -1), (0, 21.6, -5), 1.2, 'stalk'), limb('stalk', (0, 21.5, -4.8), (0, 20.6, -9.8), 1, 'stalk')]
    lamp = Bone('lamp', (0, 20.4, -9.6), [cube('cord', (0, 19.2, -9.6), (0.7, 2.4, 0.7), 'stalk'), cube('lid', (0, 17.8, -9.6), (3.6, 1, 3.6), 'brass'), cube('flame', (0, 15.6, -9.6), (2.6, 3.4, 2.6), 'flame'), cube('base', (0, 13.5, -9.6), (3.6, 1, 3.6), 'brass'),
                                        *[cube('post', (dx, 15.6, -9.6 + dz), (0.6, 3.6, 0.6), 'brass') for dx in (-1.4, 1.4) for dz in (-1.4, 1.4)]])

    def arm(x, z, i):
        return [cube('arm', (x, -0.6, z), (1.8, 7, 1.8), 'mantle'), cube('arm', (x, -6, z), (1.3, 5, 1.3), 'shade'), cube('bulb', (x, -9, z), (1.8, 1.8, 1.8), 'glow')]

    return squid('lantern_squid', mats, mantle, arm, extra=[lamp], tracks={'lamp': {'rot': wave(1.5, (14, 0, 8))}}, swim=1.5)


def reef_dolphin():
    mats = {'back': skin('#14505c', '#2c8c98', '#74ccd0'), 'side': skin('#4c94a0', '#8cccd4', '#d0f4f4'), 'belly': skin('#b8ccc8', '#ecf4f0', '#ffffff'), 'spot': skin('#c8601c', '#f89c48', '#ffd8a0'), 'fin': skin('#0c343c', '#1c5c68', '#3c8894'), 'eyes': eyes('#040808', '#183038', glow=0)}
    head = [cube('melon', (0, 5.6, -9.6), (7, 6, 5.6), 'back'), cube('jowl', (0, 3.2, -9.6), (6.2, 2, 5.6), 'belly'), cube('beak', (0, 4.2, -14), (3, 1.4, 4.4), 'side'), cube('jaw', (0, 3, -13.8), (2.6, 1.1, 4), 'belly'), *twin(cube('eye', (3.6, 5, -10.4), (0.4, 1.2, 1.2), 'eyes')), cube('spot', (1.4, 8.7, -9.2), (2, 0.5, 2), 'spot')]
    spots = [((-2, 8.9, -4), (2, 0.5, 2.4), 'spot'), ((2.2, 8.9, -1.6), (1.6, 0.5, 1.6), 'spot'), ((-2.4, 8.9, 2.6), (1.6, 0.5, 2), 'spot'), ((2.4, 8.9, 3), (2, 0.5, 1.6), 'spot'),
             ((4.05, 7, -4.4), (0.5, 1.6, 2), 'spot'), ((4.05, 6.6, 1), (0.5, 1.4, 1.4), 'fin'), ((-4.05, 7, -2.4), (0.5, 1.6, 2), 'spot'), ((-4.05, 6.4, 2.4), (0.5, 1.4, 1.6), 'fin')]
    body = [cube('barrel', (0, 5.6, -1), (8, 6.4, 12.4), 'back'), *twin(cube('side', (4, 4.4, -1), (0.6, 2.4, 12), 'side')), cube('belly', (0, 2.4, -1), (6.8, 1.4, 12), 'belly'), *[cube('spot', *spot) for spot in spots],
            cube('fin', (0, 10.6, 0.4), (1.1, 5, 3.4), 'fin', axis='x', angle=32)]
    fluke = Bone('fluke', (0, 5.6, 12.6), [*twin(cube('fluke', (2.9, 5.6, 14.6), (5.6, 1, 3.4), 'fin', axis='y', angle=-22.5)), cube('notch', (0, 5.6, 13.4), (2.4, 1.1, 2.4), 'back')])
    tail = Bone('tail', (0, 5.6, 4.8), [cube('stock', (0, 5.6, 7.6), (5, 4.8, 6), 'back'), cube('under', (0, 3.5, 7.4), (4, 0.9, 5.6), 'belly'), cube('stock', (0, 5.6, 11.6), (3, 3, 3.4), 'back')], [fluke])
    fins = [Bone(f'fin_{m}', (3.8 * s, 3.4, -4), [cube('flipper', (6 * s, 2.6, -3), (5, 1, 2.8), 'fin', axis='z', angle=-22.5 * s)]) for m, s in (('r', 1), ('l', -1))]
    bones = [Bone('body', (0, 5.6, 0), body, [Bone('h_head', (0, 5.2, -7), head), tail, *fins, Bone('tag_name', (0, 18, 0))])]

    def swim(length, swing):
        return {'body': {'rot': wave(length, (swing / 4, 0, 0)), 'pos': wave(length, (0, 0.4, 0))}, 'tail': {'rot': wave(length, (swing, 0, 0), phase=0.2)}, 'fluke': {'rot': wave(length, (swing * 1.4, 0, 0), phase=0.4)},
                'fin_r': {'rot': wave(length, (0, 0, swing / 2))}, 'fin_l': {'rot': wave(length, (0, 0, -swing / 2))}}

    ram = {'h_head': {'rot': [(0, (0, 0, 0)), (0.15, (-18, 0, 0)), (0.3, (14, 0, 0)), (0.5, (0, 0, 0))]}, 'body': {'pos': [(0, (0, 0, 0)), (0.3, (0, 0, -4)), (0.5, (0, 0, 0))]}}
    return mob('reef_dolphin', bones, mats, (0.9, 0.6), idle=(3.0, swim(3.0, 8)), walk=(0.9, swim(0.9, 18)), attack=(0.5, ram))


def terracotta_armadillo():
    mats = {'red': skin('#6c2818', '#a8482c', '#d87c58'), 'orange': skin('#8c4818', '#c87c34', '#f0b470'), 'cream': skin('#a08060', '#d8bc98', '#f8e8d0'), 'brown': skin('#3c2418', '#6c4834', '#9c7458'), 'gold': skin('#98681c', '#d4a040', '#f8d888'),
            'hide': skin('#7c5044', '#b48474', '#dcb4a4'), 'claw': material('bone', ramp('#4c3c30', '#9c8874', '#dccebc')), 'eyes': eyes('#0c0606', '#3c2018', glow=0)}
    head = [cube('skull', (0, 5.2, -7.4), (4, 4, 4.4), 'hide'), cube('snout', (0, 4.4, -10.6), (2.2, 2.2, 2.6), 'hide'), cube('nose', (0, 5, -12), (1.2, 0.9, 0.5), 'claw'), cube('plate', (0, 7.4, -7.6), (3.6, 0.9, 4), 'red'), *twin(cube('eye', (2.05, 5.6, -8.6), (0.4, 1, 1), 'eyes')),
            *twin(cube('ear', (1.7, 8.6, -5.8), (1.4, 3, 0.8), 'hide', axis='z', angle=-14))]
    # Los estratos de las badlands: cada aro es más alto cuanto más cerca del centro.
    body = [cube('under', (0, 4, 0), (7, 3.4, 11), 'hide')]
    for z, w, h, mat in ((-5, 7.4, 6, 'red'), (-3, 8.6, 7.4, 'cream'), (-1, 9.2, 8.4, 'orange'), (1, 9.2, 8.6, 'brown'), (3, 8.8, 7.8, 'gold'), (5, 7.6, 6.2, 'red')):
        body += [cube('band', (0, 2.2 + h / 2, z), (w, h - 1.6, 2.3), mat), cube('ridge', (0, 2 + h, z), (w - 2, 1.6, 2.1), mat)]
    tail = Bone('tail', (0, 4.4, 5.8), [cube('tail', (0, 3.8, 7.6), (2, 2, 3.4), 'orange'), cube('tail', (0, 3.4, 10), (1.3, 1.3, 2.4), 'brown')])

    def leg(x, z, s):
        return [cube('leg', (x, 2, z), (2, 3.4, 2), 'hide'), cube('foot', (x, 0.5, z - 0.4), (2.2, 1, 2.8), 'hide'), cube('claw', (x, 0.4, z - 2), (1.6, 0.6, 0.8), 'claw')]

    creature = beast('terracotta_armadillo', mats, (0.7, 0.65), body, head, leg, neck=(0, 5, -5.4), hips=3.4, spread=(2.4, -3.4, 3.8), extra=[tail], step=0.5, swing=32, tracks={'tail': {'rot': wave(4.0, (4, 8, 0))}})
    tucked = {bone: {'scale': fixed(TINY, 1.0)} for bone in ('h_head', 'tail', 'leg_fr', 'leg_fl', 'leg_br', 'leg_bl')}
    creature.anims['rolled'] = Anim(1.0, 'loop', {**tucked, 'body': {'pos': fixed((0, -2.2, 0), 1.0)}}, smooth=False)
    return creature


def ash_fox():
    mats = {'coat': fur('#44464c', '#7c8088', '#b4b8c0'), 'ash': fur('#6c6e74', '#a8acb2', '#dcdfe4'), 'mask': fur('#100e10', '#28242a', '#48424c'), 'white': fur('#a8a8ac', '#e4e4e6', '#ffffff'), 'nose': skin('#08080a', '#1c1a1e', '#38343a'), 'eyes': eyes('#8c3404', '#ffa838', glow=3)}
    head = [cube('skull', (0, 8.6, -8), (7.4, 5.8, 5.6), 'coat'), cube('mask', (0, 8.9, -10.9), (7, 2.2, 0.5), 'mask'), *twin(cube('cheek', (3.4, 6.8, -8.6), (1.8, 2.8, 4), 'white')), cube('snout', (0, 6.9, -12.2), (3, 2.2, 3.2), 'white'), cube('bridge', (0, 8.1, -12), (1.8, 0.6, 3), 'mask'), cube('nose', (0, 7.9, -13.9), (1.2, 0.9, 0.5), 'nose'),
            *twin(cube('eye', (2.2, 9, -11.2), (1.2, 1.1, 0.4), 'eyes')), *twin(cube('ear', (2.6, 12.6, -7), (2.4, 3.6, 1.2), 'coat')), *twin(cube('ear_tip', (2.6, 14.4, -7), (1.6, 1.6, 1.3), 'mask')), *twin(cube('ear_in', (2.6, 12.2, -7.7), (1.2, 2.2, 0.3), 'white'))]
    body = [cube('barrel', (0, 7.4, 0), (5.6, 5.4, 11), 'coat'), cube('ruff', (0, 7.4, -5), (6.4, 6, 2.6), 'ash'), cube('chest', (0, 5.6, -5.4), (4, 3.4, 2.4), 'white'), cube('stripe', (0, 10.2, 0.8), (2.2, 0.7, 10), 'mask'), cube('belly', (0, 4.6, 0.6), (4.4, 0.8, 8.4), 'ash')]
    tail = Bone('tail', (0, 8, 5.2), [cube('tail', (0, 7.8, 7.4), (3, 3, 4.6), 'coat'), cube('brush', (0, 7.6, 11.6), (4.6, 4.6, 5), 'ash'), cube('ring', (0, 7.6, 14.4), (4, 4, 1.6), 'mask'), cube('tip', (0, 7.6, 16), (2.8, 2.8, 2.4), 'white')])

    def leg(x, z, s):
        return [cube('leg', (x, 3.2, z), (2, 5.4, 2.2), 'coat'), cube('sock', (x, 1.6, z - 0.1), (2.2, 2.6, 2.4), 'mask'), cube('paw', (x, 0.5, z - 0.6), (2.2, 1, 3), 'mask')]

    pounce = {'body': {'rot': [(0, (0, 0, 0)), (0.2, (-22, 0, 0)), (0.35, (18, 0, 0)), (0.5, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.2, (0, 3, 0)), (0.35, (0, 1, -4)), (0.5, (0, 0, 0))]}, 'h_head': {'rot': [(0, (0, 0, 0)), (0.2, (-12, 0, 0)), (0.35, (30, 0, 0)), (0.5, (0, 0, 0))]}}
    return beast('ash_fox', mats, (0.6, 0.7), body, head, leg, neck=(0, 8, -5.4), hips=5.6, spread=(1.8, -3.6, 4), attack=pounce, extra=[tail], step=0.6, swing=34, tracks={'tail': {'rot': wave(4.0, (6, 14, 0))}})


MODELS = [make() for make in (
    highland_cow, mountain_ram, snow_grouse, zebu_cow, glow_mooshroom, mud_pig, truffle_pig, blossom_sheep, jungle_fowl, ice_goat, dune_jerboa, meadow_hare,
    iceberg_bear, reef_turtle, ember_frog, geode_bat, abyssal_squid, lantern_squid, reef_dolphin, terracotta_armadillo, ash_fox)]
