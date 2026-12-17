"""
Los goblins de RPGRoll-Traders (FreeMinecraftModels). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/traders/goblins.py --out build/goblins --targets fmm

y los .bbmodel van a traders/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque.
"""
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll goblins'


def twin(part):
    return [part, mirror(part)]


def goblin(name, mats, head=(), body=(), hand=()):
    """Base común: bajo, cabezón, orejas largas y nariz grande. Mide 1,2 bloques."""
    skull = Bone('h_head', (0, 11.5, 0), [
        cube('skull', (0, 14.6, 0), (7.6, 6.2, 6.6), 'hide'),
        cube('jaw', (0, 12, -0.5), (6, 1.8, 6.2), 'hide'),
        cube('nose', (0, 13.9, -4.3), (1.7, 1.8, 2.4), 'nose'),
        cube('nose_tip', (0, 13.2, -5.3), (1.3, 1.3, 1), 'nose'),
        *twin(cube('eye', (1.95, 15, -3.35), (1.8, 1.5, 0.3), 'eyes')),
        *twin(cube('pupil', (1.6, 14.9, -3.5), (0.7, 1, 0.3), 'dark')),
        *twin(cube('brow', (2.1, 16.2, -3.5), (2.6, 0.7, 0.7), 'nose', axis='z', angle=-12)),
        cube('mouth', (0, 12.3, -3.7), (3.6, 0.5, 0.3), 'dark'),
        *twin(cube('tusk', (1.3, 12.8, -3.75), (0.6, 0.9, 0.4), 'bone')),
        *head])
    ears = pair('ear', (3.8, 14.6, 0.4), [
        cube('ear', (5.7, 15, 0.4), (4.4, 2.6, 1), 'hide', axis='z', angle=14),
        cube('ear_tip', (8.2, 15.9, 0.4), (2.6, 1.3, 0.8), 'hide', axis='z', angle=20),
        cube('ear_in', (5.8, 15, -0.2), (3, 1.2, 0.3), 'nose', axis='z', angle=14)])
    skull.children += ears

    arm_r, arm_l = pair('arm', (3.4, 10.4, 0), [
        cube('sleeve', (4.2, 9.4, 0), (2.2, 2.8, 2.6), 'shirt'),
        cube('arm', (4.2, 6.9, 0), (1.7, 3, 1.9), 'hide'),
        cube('fist', (4.2, 5, -0.1), (2.2, 1.8, 2.4), 'hide')])
    arm_r.children += hand
    trunk = Bone('body', (0, 4.6, 0), [
        cube('torso', (0, 8.2, 0), (5.8, 5.8, 4), 'shirt'),
        cube('belly', (0, 7.2, -2.1), (4.2, 3.2, 0.8), 'shirt'),
        cube('belt', (0, 5.5, -0.1), (6.2, 1.2, 4.8), 'leather'),
        cube('buckle', (0, 5.5, -2.65), (1.5, 1.3, 0.4), 'brass'),
        *body], [skull, arm_r, arm_l, Bone('tag_name', (0, 24, 0))])
    legs = pair('leg', (1.6, 4.8, 0), [
        cube('leg', (1.6, 3.4, 0), (2.3, 3.2, 2.5), 'trousers'),
        cube('boot', (1.7, 1.1, -0.4), (2.7, 2.2, 3.8), 'leather')])
    root = Bone('root', (0, 0, 0), [], [trunk, *legs])

    r, l = [b.name for b in (arm_r, arm_l)], [b.name for b in legs]
    ear = [b.name for b in ears]
    anims = {
        'idle': Anim(4.0, tracks={
            'body': {'pos': wave(4.0, (0, 0.2, 0), times=2)},
            'h_head': {'rot': [(0, (0, 0, 0)), (0.8, (2, 14, 3)), (1.7, (2, 14, 3)), (2.3, (0, -12, -3)),
                               (3.2, (0, -12, -3)), (4.0, (0, 0, 0))]},
            ear[0]: {'rot': [(0, (0, 0, 0)), (1.0, (0, 0, 0)), (1.1, (0, 0, 12)), (1.25, (0, 0, 0)), (4.0, (0, 0, 0))]},
            ear[1]: {'rot': [(0, (0, 0, 0)), (2.6, (0, 0, 0)), (2.7, (0, 0, -12)), (2.85, (0, 0, 0)), (4.0, (0, 0, 0))]},
            # La mano libre hace cuentas: llama sin soltar el pico.
            r[1]: {'rot': [(0, (0, 0, 0)), (0.5, (-55, 0, 0)), (0.8, (-40, 0, 0)), (1.1, (-55, 0, 0)),
                           (1.4, (-40, 0, 0)), (2.0, (0, 0, 0)), (4.0, (0, 0, 0))]}}),
        'walk': Anim(0.7, tracks={
            l[0]: {'rot': wave(0.7, (34, 0, 0))}, l[1]: {'rot': wave(0.7, (34, 0, 0), phase=0.5)},
            r[1]: {'rot': wave(0.7, (28, 0, 0))}, r[0]: {'rot': wave(0.7, (6, 0, 0), phase=0.5)},
            'body': {'pos': wave(0.7, (0, 0.4, 0), times=2), 'rot': wave(0.7, (0, 0, 3))}}),
    }
    return Creature(f'rpgroll_goblin_{name}', [root], mats, hitbox=(0.7, 1.35), anims=anims)


def veta():
    mats = {'hide': material('skin', ramp('#27401a', '#5f8f35', '#a9cf62')),
            'nose': material('skin', ramp('#4a4a1c', '#8c8f3a', '#c9c26a')),
            'eyes': material('flat', ramp('#d9a417', '#ffd84a', '#fff2a0')),
            'dark': material('flat', ramp('#0a0c08', '#15180f', '#232818')),
            'bone': material('bone', ramp('#8a7c58', '#e2d8b4', '#fffbe6')),
            'shirt': material('cloth', ramp('#262b52', '#50589a', '#8f97d4')),
            'trousers': material('cloth', ramp('#2b241c', '#5e5040', '#8f7d66')),
            'leather': material('skin', ramp('#23150a', '#54351a', '#8a6034')),
            'brass': material('metal', ramp('#5c3c08', '#c08a22', '#ffe08a')),
            'iron': material('metal', ramp('#23272f', '#727b8a', '#dde3ec')),
            'wood': material('wood', ramp('#33200f', '#71502a', '#a9814b')),
            'stone': material('skin', ramp('#2c2c30', '#5c5c64', '#8b8b94'), cell=2),
            'emerald': material('gem', ramp('#065a2a', '#17c964', '#b8ffd2')),
            'diamond': material('gem', ramp('#0c5a68', '#3fd6e0', '#e0ffff')),
            'gold': material('gem', ramp('#7a4a04', '#f2b01e', '#fff0a0')),
            'lamp': material('flat', ramp('#ffb52e', '#ffe27a', '#fffbe0'), glow=15)}
    head = [cube('helmet_rim', (0, 17.6, -0.2), (8.8, 0.9, 8.6), 'brass'),
            cube('helmet', (0, 18.9, 0), (7.8, 2, 7), 'iron'),
            cube('helmet_top', (0, 20.2, 0), (5.4, 1, 5), 'iron'),
            cube('helmet_ridge', (0, 20.2, 0), (1.4, 1.6, 6.4), 'brass'),
            cube('lamp_base', (0, 19, -3.8), (2.6, 2.6, 0.9), 'brass'),
            cube('lamp', (0, 19, -4.4), (1.7, 1.7, 0.6), 'lamp')]
    body = [*twin(cube('strap', (1.9, 8.8, -2.15), (0.9, 5, 0.5), 'leather')),
            cube('pack', (0, 8.6, 3.9), (6.4, 6.2, 3.8), 'leather'),
            cube('pack_rim', (0, 11.6, 3.9), (6.9, 0.9, 4.3), 'wood'),
            cube('pocket', (0, 7.2, 6), (3.6, 2.6, 0.8), 'leather'),
            cube('pocket_stud', (0, 7.4, 6.5), (0.8, 0.8, 0.3), 'brass'),
            cube('rock', (-1.6, 12.5, 4.4), (2.8, 1.9, 2.4), 'stone'),
            cube('emerald', (-1.8, 13.9, 4.2), (1.7, 2.2, 1.7), 'emerald', axis='z', angle=22.5),
            cube('diamond', (1.6, 13.4, 4.6), (1.8, 3, 1.8), 'diamond', axis='z', angle=-22.5),
            cube('gold', (1, 12.5, 3), (2, 1.4, 1.3), 'gold'),
            cube('pouch', (-3.2, 4.6, -1), (1.4, 2.2, 2), 'leather')]
    # El pico, en la mano y hacia fuera: por delante de la oreja, para que se vea de lejos.
    grip = (4.4, 5, -1.7)
    pick = Bone('pick', grip, rotate_parts([
        cube('handle', (4.4, 9.2, -1.7), (1, 13, 1), 'wood'),
        cube('pick_head', (4.4, 15.2, -1.7), (5.6, 1.6, 1.4), 'iron'),
        *[cube('pick_tip', (4.4 + d, 14.6, -1.7), (1.9, 1.2, 1), 'iron') for d in (-3.4, 3.4)],
        *[cube('pick_point', (4.4 + d, 13.9, -1.7), (1, 1, 0.8), 'iron') for d in (-4.4, 4.4)],
        cube('pick_band', (4.4, 13.8, -1.7), (1.5, 1, 1.5), 'brass')], rot(z=-22.5), grip))
    return goblin('veta', mats, head, body, [pick])


MODELS = [veta()]
