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


def veta(name='veta', **palette):
    """El minero. Con otra paleta (piel, nariz, camisa, pantalón) es el de otro bioma."""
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
    mats.update(palette)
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
    return goblin(name, mats, head, body, [pick])


def arena():
    """Desierto y badlands: piel tostada y lona clara."""
    return veta('veta_arena', hide=material('skin', ramp('#6e4a20', '#bd8a44', '#ecc988')),
                nose=material('skin', ramp('#7a3c20', '#b86a3e', '#e6a474')),
                shirt=material('cloth', ramp('#8a7448', '#d8c490', '#fff2cc')),
                trousers=material('cloth', ramp('#5c2c1c', '#a0543a', '#d48a66')),
                stone=material('skin', ramp('#6a3a24', '#b0683e', '#dc9c6c'), cell=2))


def escarcha():
    """Biomas nevados: piel azulada y abrigo de lana."""
    return veta('veta_escarcha', hide=material('skin', ramp('#2c5468', '#6aa4b8', '#bfe6ee')),
                nose=material('skin', ramp('#3c4a78', '#7c8cc0', '#bcc8ee')),
                shirt=material('cloth', ramp('#8c96a4', '#dfe6ee', '#ffffff')),
                trousers=material('cloth', ramp('#1c2c48', '#3c5a88', '#7a9cc8')),
                stone=material('skin', ramp('#5a8cae', '#9cd0ea', '#e6faff'), cell=2))


def brasas():
    """Herrero del Nether: delantal de cuero, gafas en la frente, fragua a la espalda y tenazas con una brasa."""
    mats = {'hide': material('skin', ramp('#5a1c16', '#b04a32', '#ec8c5c')),
            'nose': material('skin', ramp('#4a1414', '#8c2e28', '#c85c48')),
            'eyes': material('flat', ramp('#ff8a1e', '#ffd45a', '#fff6c0'), glow=15),
            'dark': material('flat', ramp('#0e0606', '#1c0c0a', '#2c1612')),
            'bone': material('bone', ramp('#7a6a5c', '#d8c8b0', '#fff4dc')),
            'shirt': material('cloth', ramp('#2a2024', '#54444a', '#84707a')),
            'trousers': material('cloth', ramp('#1c1418', '#3a2c32', '#5e4a52')),
            'leather': material('skin', ramp('#2e170c', '#6a3c20', '#a26a3c')),
            'brass': material('metal', ramp('#5c3408', '#c8842a', '#ffd88a')),
            'iron': material('metal', ramp('#1c1c24', '#4c505c', '#a4aab8')),
            'basalt': material('skin', ramp('#17161c', '#38363f', '#5f5c68'), cell=2),
            'glass': material('gem', ramp('#7a2404', '#f07a1e', '#ffe08a')),
            'ember': material('flat', ramp('#ff5a14', '#ffa62e', '#fff0a0'), glow=15)}
    head = [cube('strap', (0, 17.2, 0), (8, 1, 7), 'leather'),
            *twin(cube('goggle', (1.9, 17.6, -3.7), (2.8, 2.4, 1), 'brass')),
            *twin(cube('lens', (1.9, 17.6, -4.3), (1.7, 1.4, 0.4), 'glass')),
            cube('tuft', (0, 18.4, 0.6), (2.2, 1.8, 3.8), 'basalt'),
            cube('tuft_hot', (0, 19.7, 0.9), (1.2, 1.2, 2.2), 'ember')]
    body = [cube('apron', (0, 7, -2.7), (5, 5.4, 0.5), 'leather'),
            cube('apron_skirt', (0, 3.5, -2.8), (5.4, 2.8, 0.5), 'leather'),
            cube('apron_pocket', (0, 6.2, -3.1), (2.8, 1.6, 0.4), 'brass'),
            *twin(cube('apron_strap', (1.9, 10, -2.15), (0.8, 2.2, 0.5), 'leather')),
            cube('forge', (0, 8.4, 3.9), (6, 6.4, 3.8), 'basalt'),
            cube('forge_band', (0, 10.9, 3.9), (6.5, 0.9, 4.3), 'brass'),
            cube('forge_mouth', (0, 7.8, 5.9), (3.4, 2.6, 0.5), 'ember'),
            *[cube('forge_bar', (d, 7.8, 6.2), (0.5, 3, 0.4), 'iron') for d in (-1, 1)],
            cube('chimney', (1.7, 13.4, 4.4), (1.8, 4.4, 1.8), 'iron'),
            cube('chimney_rim', (1.7, 15.6, 4.4), (2.4, 0.8, 2.4), 'brass'),
            cube('coals', (-1.3, 12, 3.9), (2.6, 1.4, 2.6), 'ember')]
    grip = (4.4, 5, -1.7)
    tongs = Bone('tongs', grip, rotate_parts([
        *[cube('handle', (4.4 + d, 4.4, -1.7), (0.7, 5.4, 0.8), 'iron') for d in (-0.7, 0.7)],
        cube('rivet', (4.4, 7.6, -1.7), (1.8, 1.4, 1.4), 'brass'),
        *[cube('jaw', (4.4 + d, 11, -1.7), (0.8, 5.8, 1), 'iron') for d in (-1.3, 1.3)],
        cube('hot', (4.4, 13.4, -1.7), (1.9, 2.6, 1.9), 'ember')], rot(z=-22.5), grip))
    return goblin('brasas', mats, head, body, [tongs])


def grieta():
    """Viajero del End: capucha y capa, mochila con fruta de coro y un farol con una perla dentro."""
    mats = {'hide': material('skin', ramp('#34204e', '#7a52a6', '#bc98dc')),
            'nose': material('skin', ramp('#2a1840', '#5c3a82', '#946cba')),
            'eyes': material('flat', ramp('#d84cf0', '#f49cff', '#ffe6ff'), glow=15),
            'dark': material('flat', ramp('#08060c', '#120c1a', '#22182e')),
            'bone': material('bone', ramp('#8a8a6a', '#e0e0b0', '#fffff0')),
            'shirt': material('cloth', ramp('#8c8a5c', '#d6d49a', '#fbfad4')),
            'trousers': material('cloth', ramp('#241c30', '#463a5a', '#6e6086')),
            'leather': material('skin', ramp('#1c1420', '#44324c', '#72587c')),
            'brass': material('metal', ramp('#4c3a5c', '#a88cc0', '#f2dcff')),
            'cloak': material('cloth', ramp('#101826', '#1e3a4a', '#3c6c78')),
            'trim': material('metal', ramp('#0c5448', '#2cb898', '#b4ffe6')),
            'chorus': material('skin', ramp('#5a3a60', '#9c6ca4', '#dcb4e0'), cell=2),
            'iron': material('metal', ramp('#17151f', '#3c3850', '#7c7698')),
            'pearl': material('gem', ramp('#0c6a5a', '#3ce0b8', '#e4fff4'), glow=15)}
    head = [cube('hood_top', (0, 18.2, 0.6), (8.6, 1.4, 7.8), 'cloak'),
            cube('hood_back', (0, 14.6, 3.9), (8.4, 6.4, 1.2), 'cloak'),
            cube('hood_tip', (0, 18.2, 4.8), (4, 2.4, 2.2), 'cloak'),
            cube('hood_rim', (0, 18, -3.3), (8.8, 1, 0.8), 'trim')]
    body = [cube('collar', (0, 11, 0), (7, 1.4, 5.4), 'cloak'),
            cube('clasp', (0, 10.9, -2.9), (1.6, 1.6, 0.5), 'pearl'),
            cube('cape', (0, 6.6, 2.7), (7.4, 8.4, 0.8), 'cloak'),
            cube('cape_trim', (0, 2.6, 2.75), (7.8, 0.9, 1), 'trim'),
            cube('pack', (0, 8.2, 4.6), (4.8, 4.8, 3), 'leather'),
            cube('pack_flap', (0, 10.3, 4.7), (5.2, 1, 3.5), 'brass'),
            cube('fruit', (-1.2, 11.8, 4.7), (2.2, 2.2, 2.2), 'chorus'),
            cube('fruit_small', (1.3, 11.6, 4.4), (1.7, 1.7, 1.7), 'chorus', axis='z', angle=22.5)]
    # El farol cuelga de un bastón, por fuera de la oreja.
    grip = (4.4, 5, -1.7)
    staff = Bone('staff', grip, [
        *rotate_parts([cube('staff', (4.4, 8.6, -1.7), (0.9, 14, 0.9), 'iron')], rot(z=-22.5), grip),
        cube('hook', (9, 15, -1.7), (3.6, 0.8, 0.8), 'iron'),
        cube('chain', (10.2, 14, -1.7), (0.4, 1.4, 0.4), 'brass'),
        cube('cap', (10.2, 13, -1.7), (3, 0.8, 3), 'brass'),
        cube('pearl', (10.2, 11.2, -1.7), (1.8, 1.8, 1.8), 'pearl'),
        *[cube('bar', (10.2 + x, 11.2, -1.7 + z), (0.4, 2.8, 0.4), 'iron') for x in (-1.2, 1.2) for z in (-1.2, 1.2)],
        cube('base', (10.2, 9.5, -1.7), (3, 0.8, 3), 'brass')])
    return goblin('grieta', mats, head, body, [staff])


MODELS = [veta(), arena(), escarcha(), brasas(), grieta()]
