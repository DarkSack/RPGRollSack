"""
Los modelos de los animales de RPGRoll-Mobs (fase 5). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/mobs/fauna.py --out build/fauna --targets fmm

y los .bbmodel van a mobs/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque. Se dibujan
adultos: el plugin los encoge a la mitad mientras son crías. La lana de una oveja va en huesos aparte ("wool..."), que la
animación "sheared" encoge hasta que le vuelve a crecer.
"""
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


def beast(name, mats, size, body, head, leg, neck, hips, spread, attack=None, extra=(), tracks=None, step=0.9, swing=28):
    """
    Cuatro patas en diagonal. neck: pivote de la cabeza; hips: altura de las patas; spread: (x, z delante, z detrás);
    leg(x, z, s) da las piezas de cada una. extra: huesos que cuelgan del cuerpo, y tracks sus pistas en reposo.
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
               walk=(step, {**{b: {'rot': wave(step, (swing, 0, 0), phase=p)} for b, p in gait.items()},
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


MODELS = [make() for make in (highland_cow, mountain_ram, snow_grouse)]
