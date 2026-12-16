"""
Los 15 modelos de creeper de RPGRoll-Mobs (FreeMinecraftModels). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/mobs/creepers.py --out build/creepers --targets fmm

y los .bbmodel van a mobs/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque.
Animaciones: idle, walk y death las lanza FMM; fuse (mecha) y burrow (enterrado) las pide RPGRoll-Mobs.
"""
import math

from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll creepers'

BLACK = ramp('#050507', '#16161c', '#2c2c36')


def skin(*stops, cell=2, **options):
    return material('skin', ramp(*stops), cell=cell, **options)


def twin(part):
    return [part, mirror(part)]


def spike(name, base, height, width, mat, axis=None, angle=0):
    """Púa de dos tramos; inclinada, los dos siguen la misma línea desde la base."""
    x, y, z = base
    a = math.radians(angle)
    out = []
    for i, (start, length, w) in enumerate(((0, 0.62, 1.0), (0.55, 0.45, 0.55))):
        d = height * (start + length / 2)
        dx, dy, dz = 0, d, 0
        if axis == 'x':
            dy, dz = d * math.cos(a), d * math.sin(a)
        elif axis == 'z':
            dx, dy = -d * math.sin(a), d * math.cos(a)
        out.append(cube(f'{name}{i}', (x + dx, y + dy, z + dz), (width * w, height * length, width * w), mat,
                        axis=axis, angle=angle))
    return out


# Hinchazón de la mecha (30 ticks): latidos cada vez más seguidos y más grandes.
FUSE = [(0, 1), (0.25, 1.08), (0.35, 1.03), (0.55, 1.14), (0.65, 1.07), (0.8, 1.20), (0.88, 1.12), (1.0, 1.25),
        (1.07, 1.17), (1.2, 1.31), (1.26, 1.22), (1.36, 1.36), (1.5, 1.42)]


def creeper(name, mats, head=(), body=(), legs=None, extra=(), loop=None, own=None, face='face', eyes='eyes',
            lift=0.0, brow=True, eye_parts=None, crown=()):
    """Base común: cuatro patas con pezuña, cadera, torso con peto, cuello y cabeza con ceño."""
    y = lift
    mats = dict({'face': material('flat', BLACK), 'eyes': material('flat', BLACK)}, **mats)

    head_parts = [cube('skull', (0, 22 + y, 0), (8, 7.6, 8), 'hide'),
                  cube('mouth', (0, 20.5 + y, -4.05), (2, 2.4, 0.4), face),
                  *twin(cube('fang', (1.7, 19.6 + y, -4.05), (1.4, 2.6, 0.4), face))]
    head_parts += eye_parts or twin(cube('eye', (2.2, 22.9 + y, -4.05), (2.2, 1.9, 0.4), eyes))
    if brow:
        head_parts += twin(cube('brow', (2.3, 24.5 + y, -4.1), (3.8, 1.1, 1.0), 'dark', axis='z', angle=-14))
    head_parts += head

    body_parts = [cube('hips', (0, 8, 0), (7.2, 4.6, 5), 'hide'),
                  cube('torso', (0, 13.6, 0), (8, 8.4, 4.6), 'hide'),
                  cube('belly', (0, 13, -2.45), (5, 7.4, 0.7), 'belly'),
                  cube('collar', (0, 17.6, 0), (6.6, 1.6, 5.2), 'dark'), *body]

    bones = []
    for side, x in (('r', 2.2), ('l', -2.2)):
        for end_, z in (('f', -2.9), ('b', 2.9)):
            parts = [cube('leg', (x, 3.2, z), (3.8, 6.4, 3.8), 'hide'),
                     cube('hoof', (x, 0.9, z - 0.2), (4.3, 1.8, 4.5), 'dark')]
            if legs:
                parts += legs(x, z)
            bones.append(Bone(f'leg_{end_}{side}', (x, 6.4, z), parts))

    trunk = Bone('body', (0, 6.4, 0), body_parts,
                 [Bone('h_head', (0, 18.2 + y, 0), head_parts, list(crown)), Bone('tag_name', (0, 33 + y, 0)), *extra])
    root = Bone('root', (0, 0, 0), [], [trunk, *bones])

    step = {'leg_fr': 0.0, 'leg_bl': 0.0, 'leg_fl': 0.5, 'leg_br': 0.5}
    shake = [(t / 10, (0, 0, (3 if t % 2 else -3) if 0 < t < 15 else 0)) for t in range(16)]
    anims = {
        'idle': Anim(3.0, tracks={'body': {'pos': wave(3.0, (0, 0.2, 0))},
                                  'h_head': {'rot': wave(3.0, (0, 0, 2.5))}, **(loop or {})}),
        'walk': Anim(0.9, tracks={**{leg: {'rot': wave(0.9, (30, 0, 0), phase=p)} for leg, p in step.items()},
                                  'body': {'pos': wave(0.9, (0, 0.35, 0), times=2)},
                                  'h_head': {'rot': wave(0.9, (0, 0, 2))}}),
        'fuse': Anim(1.5, 'hold', {'root': {'scale': [(t, (s, s, s)) for t, s in FUSE]}, 'h_head': {'rot': shake}}),
        'death': Anim(0.9, 'hold', {'root': {'rot': [(0, (0, 0, 0)), (0.7, (0, 0, 90)), (0.9, (0, 0, 88))],
                                             'pos': [(0, (0, 0, 0)), (0.7, (0, 2.5, 0))]}}),
        **(own or {}),
    }
    return Creature(f'rpgroll_{name}_creeper', [root], mats, hitbox=(0.6, 1.7), anims=anims)


# ============ Variantes ============

def desert():
    mats = {'hide': skin('#7a5a2e', '#cfa96a', '#f1dca6'), 'dark': skin('#5a3d1c', '#a67b42', '#d9b377'),
            'belly': skin('#9a7a48', '#e3c88f', '#fff0c8'),
            'cloth': material('cloth', ramp('#5c180d', '#b5482a', '#ec9460'), hem=ramp('#7a5208', '#e0ae3c')),
            'cactus': skin('#1d4a1e', '#4b8f3a', '#a3cf6a')}
    # Hueso aparte: FMM ilumina cada hueso según el bloque de su pivote, y enterrado solo este queda fuera.
    wrap = Bone('wrap', (0, 25, 0), [
        cube('wrap', (0, 25.4, 0.2), (9.2, 2.4, 9), 'cloth'),
        cube('wrap_top', (0.6, 27, 0.6), (6.6, 1.4, 6.6), 'cloth'),
        cube('knot', (0, 24.8, 5), (2.6, 2.6, 1.6), 'cloth')])
    head = [cube('tail', (1.1, 20.8, 5.2), (1.8, 6.6, 0.7), 'cloth', axis='z', angle=8),
            cube('tail', (-1.3, 21.8, 5.2), (1.6, 4.8, 0.7), 'cloth', axis='z', angle=-10)]
    body = [*twin(cube('slab', (4.3, 17.4, 0), (2.8, 1.6, 5.8), 'dark')),
            cube('cactus', (-2, 14.6, 3.4), (2.6, 6, 2.6), 'cactus'),
            cube('cactus_arm', (-3.9, 15.8, 3.4), (1.6, 2.8, 1.6), 'cactus'),
            cube('cactus', (1.8, 13, 3.1), (2.2, 3.6, 2), 'cactus')]
    # Enterrado: solo asoma la coronilla; lo pide el rasgo BURROW.
    burrow = {'burrow': Anim(2.0, tracks={'root': {'pos': wave(2.0, (0, 0.4, 0), base=(0, -23.5, 0))}})}
    return creeper('desert', mats, head, body, own=burrow, crown=[wrap])


def jungle():
    mats = {'hide': skin('#17351a', '#3c7a2c', '#83c455'),
            'dark': material('wood', ramp('#2a1c0e', '#5c4324', '#8e6d3e')),
            'belly': skin('#4a5f20', '#86ab3e', '#cfe583'), 'leaf': skin('#0d3a14', '#2c9838', '#9bec6a'),
            'petal': skin('#7a0f4c', '#e2479a', '#ffb7dc'), 'pollen': skin('#a86a08', '#ffd23c', '#fff3a8')}
    head = [cube('canopy', (0, 26, 0), (8.8, 1.2, 8.8), 'leaf'),
            *[cube('leaf', (x, 26.8, z), (3, 0.7, 7), 'leaf', axis='x', angle=a) for x, z, a in
              ((-2.6, -3.8, 24), (1.2, -4.4, 20), (2.8, 4.2, -24), (-1.4, 4.4, -20))],
            *[cube('leaf', (x, 26.8, z), (7, 0.7, 3), 'leaf', axis='z', angle=a) for x, z, a in
              ((4.4, -1, -24), (-4.4, 1.4, 24))],
            *[cube('petal', (4.4, 23.6, z), (0.7, 1.8, 1.8), 'petal') for z in (-1.8, 1.2)],
            *[cube('petal', (4.4, h, -0.3), (0.7, 1.8, 1.8), 'petal') for h in (22.1, 25.1)],
            cube('pollen', (4.7, 23.6, -0.3), (0.8, 1.4, 1.4), 'pollen')]
    vines = [(4.3, 18.4, -1.4, 7), (4.3, 18.4, 1.4, 10), (-4.3, 18.4, 0, 9), (-4.3, 18.4, 2, 5.5),
             (2, 18, 2.7, 8), (-1.6, 18, 2.7, 11)]
    body = [*[cube('vine', (x, top - n / 2, z), (0.8, n, 0.8), 'leaf') for x, top, z, n in vines],
            *[cube('vine_leaf', (x, top - n + 0.6, z), (1.8, 1.6, 1.8), 'leaf') for x, top, z, n in vines],
            *twin(cube('root', (3.4, 17.8, 0), (3, 1.4, 5.8), 'dark'))]
    return creeper('jungle', mats, head, body)


def bamboo():
    mats = {'hide': skin('#4a5a18', '#96a93c', '#dbe07e'), 'dark': skin('#34430f', '#6b8426', '#aac250'),
            'belly': skin('#8f8a3c', '#d6d280', '#f8f4ba'), 'cane': skin('#2f5a14', '#6fa52e', '#c3e070', cell=4),
            'straw': material('wood', ramp('#7a5a22', '#cfa850', '#f6e09a')),
            'leaf': skin('#1d4f16', '#4e9c2c', '#a8dc66')}
    head = [cube('hat_rim', (0, 25.9, 0), (14, 1, 14), 'straw'), cube('hat_mid', (0, 26.8, 0), (10.4, 1, 10.4), 'straw'),
            cube('hat_mid', (0, 27.7, 0), (6.8, 1, 6.8), 'straw'), cube('hat_top', (0, 28.6, 0), (3.2, 1, 3.2), 'straw')]
    body = [cube('strap', (0, 15, 0), (8.4, 1, 5), 'straw'), cube('strap', (0, 11.6, 0), (8.4, 1, 5), 'straw')]
    for x, z, low, high in ((-2.7, 3.5, 8, 20), (0.3, 3.9, 10, 21.5), (3, 3.4, 7, 18)):
        body += tube('cane', (x, (low + high) / 2, z), high - low, 0.95, 'cane', axis='y')
        body += [cube('joint', (x, h, z), (2.4, 0.6, 2.4), 'dark')
                 for h in (low + 2.6, low + 6, low + 9.4) if h < high - 0.5]
        body += [cube('leaf', (x + 1.4, high - 1.5, z + 1.2), (3.4, 0.5, 1.4), 'leaf', axis='z', angle=25),
                 cube('leaf', (x - 1.4, high - 4, z + 1.2), (3.2, 0.5, 1.4), 'leaf', axis='z', angle=-25)]
    return creeper('bamboo', mats, head, body)


def snow():
    mats = {'hide': material('fur', ramp('#93abc2', '#dce8f2', '#ffffff')), 'dark': skin('#4f6a86', '#8cabc6', '#c6dcec'),
            'belly': material('fur', ramp('#b8cada', '#f0f6fb', '#ffffff')),
            'snow': skin('#c4d8e8', '#f4f9fd', '#ffffff', cell=4),
            'ice': material('gem', ramp('#3c86b8', '#9adcf4', '#f0fdff')),
            'scarf': material('cloth', ramp('#12306a', '#2f6cc8', '#8ab8f4'), hem=ramp('#c8d8ea', '#ffffff'))}
    icicles = ((-3.9, -4.4, 1.8), (3.8, -4.4, 2.6), (4.4, -1, 3.2), (-4.4, 1, 2.6), (4.4, 2.8, 2), (-2.2, 4.4, 3),
               (1.8, 4.4, 2.2))
    head = [cube('cap', (0, 26.2, 0), (9.2, 1.6, 9.2), 'snow'), cube('cap', (0.5, 27.4, 0.5), (6.4, 1.4, 6.4), 'snow'),
            cube('cap', (1, 28.4, 0.8), (3.4, 1, 3.4), 'snow'),
            *[cube('icicle', (x, 25.4 - n / 2, z), (0.9, n, 0.9), 'ice') for x, z, n in icicles]]
    body = [cube('scarf', (0, 17.9, 0), (9, 2.2, 6.4), 'scarf'), cube('scarf_tail', (2.4, 14.2, -3.2), (2, 6.4, 0.9), 'scarf'),
            *twin(cube('drift', (3.3, 19.1, 0.6), (2.2, 0.8, 4.4), 'snow')),
            cube('ridge', (0, 15, 2.7), (4.6, 3, 1.4), 'snow'), cube('ridge', (0, 11.4, 2.7), (3.2, 2.4, 1.2), 'snow')]
    return creeper('snow', mats, head, body)


def ice():
    mats = {'hide': skin('#1f5c94', '#62b6e2', '#c8f2ff', cell=4), 'dark': skin('#123a66', '#2c74ae', '#6fb8e4', cell=3),
            'belly': skin('#6ab4da', '#b4e8fa', '#f4feff', cell=4),
            'ice': material('gem', ramp('#2f8ac4', '#a4ecff', '#ffffff'), glow=5),
            'eyes': material('eye', ramp('#1a7ac0', '#b8f6ff', '#ffffff'), glow=10)}
    head = [*spike('crown', (0, 25.2, -1.6), 7, 2.4, 'ice'), *spike('crown', (2.4, 25, -0.4), 5.4, 2, 'ice', 'z', -18),
            *spike('crown', (-2.4, 25, -0.4), 5.4, 2, 'ice', 'z', 18), *spike('crown', (3.4, 24.4, 2), 4, 1.7, 'ice', 'z', -36),
            *spike('crown', (-3.4, 24.4, 2), 4, 1.7, 'ice', 'z', 36), *spike('crown', (0, 25, 2.2), 5, 2, 'ice', 'x', 24)]
    body = [*spike('back', (0, 16.6, 1.8), 5, 2.2, 'ice', 'x', 50), *spike('back', (1.6, 13, 1.8), 4.2, 1.9, 'ice', 'x', 62),
            *spike('back', (-1.6, 10.6, 1.8), 3.6, 1.7, 'ice', 'x', 70),
            *spike('shoulder', (3.2, 16.8, 0), 4.4, 2, 'ice', 'z', -55),
            *spike('shoulder', (-3.2, 16.8, 0), 4.4, 2, 'ice', 'z', 55)]
    return creeper('ice', mats, head, body, legs=lambda x, z: [cube('frost', (x, 4.6, z), (4.4, 1.2, 4.4), 'ice')])


def swamp():
    mats = {'hide': skin('#202c17', '#4a6030', '#8a9c5a'), 'dark': skin('#1c140b', '#48361e', '#7c6238'),
            'belly': skin('#4a5226', '#8d9650', '#c9cd88'), 'pad': skin('#12401a', '#2f8a38', '#84d060', cell=3),
            'slime': material('gem', ramp('#2a5c16', '#76b83a', '#d4f88a')), 'petal': skin('#b85a86', '#ffc6de', '#ffffff'),
            'shroom': skin('#4a2c18', '#946040', '#cfa07a')}
    head = [cube('pad', (0, 26.1, 0), (10.4, 0.7, 9), 'pad'), cube('pad', (0, 26.15, 0), (8, 0.65, 11), 'pad'),
            *[cube('petal', (-2 + dx, 27, 1.4 + dz), (1.6, 1.4, 1.6), 'petal')
              for dx, dz in ((1.1, 0), (-1.1, 0), (0, 1.1), (0, -1.1))],
            cube('bud', (-2, 27.7, 1.4), (1.3, 1.4, 1.3), 'slime'),
            *[cube('drip', (x, 25.9 - n / 2, z), (1.2, n, 1.2), 'slime') for x, z, n in
              ((4.4, -3.2, 3.4), (-4.4, -1, 5), (4.4, 2.6, 2.4), (-2.6, 4.6, 4), (2.2, 4.6, 5.4))]]
    body = [cube('mud', (0, 9, 0), (8, 3, 5.8), 'dark'), cube('moss', (0, 18.1, 1), (8.8, 1.2, 5), 'pad'),
            *[cube('drip', (x, 17.6 - n / 2, z), (1.2, n, 1.2), 'slime') for x, z, n in ((4.2, -1.2, 4.4), (-4.2, 0.8, 6))],
            cube('stem', (3.2, 19.4, 1.2), (1.1, 2, 1.1), 'belly'), cube('cap', (3.2, 20.6, 1.2), (3, 1, 3), 'shroom'),
            cube('root', (-1.6, 13, 2.8), (1.2, 8, 1.2), 'dark', axis='z', angle=14),
            cube('root', (1.4, 12, 2.8), (1.2, 7, 1.2), 'dark', axis='z', angle=-18)]
    return creeper('swamp', mats, head, body)


def mushroom():
    mats = {'hide': skin('#514050', '#94808f', '#d2c3cd'), 'dark': skin('#452e1e', '#7b583a', '#b78f64'),
            'belly': skin('#b3a288', '#e8dec8', '#fffaf0'), 'cap': skin('#64090c', '#cb211d', '#ff705a', cell=4),
            'gill': skin('#a8937a', '#e6d8c0', '#fff6e6'), 'brown': skin('#54341e', '#a0724c', '#d8ac84')}
    head = [cube('gill', (0, 25.7, 0), (11, 0.8, 11), 'gill'), cube('cap', (0, 27.3, 0), (14, 2.8, 14), 'cap'),
            cube('cap', (0, 29.3, 0), (10, 1.6, 10), 'cap'), cube('cap', (0, 30.5, 0), (5.6, 1, 5.6), 'cap'),
            cube('dot', (-3, 30, -2.6), (2.8, 0.7, 2.6), 'gill'), cube('dot', (3, 30, 2.4), (2.4, 0.7, 2.8), 'gill'),
            cube('dot', (2.6, 27.4, -7), (3, 1.8, 0.7), 'gill'), cube('dot', (-4.2, 27.2, -7), (1.8, 1.4, 0.7), 'gill'),
            cube('dot', (7, 27.5, 1), (0.7, 1.8, 3), 'gill'), cube('dot', (-7, 27.3, -2), (0.7, 1.6, 2.4), 'gill'),
            cube('dot', (-1.6, 27.4, 7), (3, 1.8, 0.7), 'gill')]
    body = []
    for x, h, z, s in ((3, 18.2, 1.6, 1.0), (-3.2, 18.2, 0.6, 0.75), (0.6, 14.4, 3.2, 0.9), (-2, 11, 3, 0.7)):
        cap = 'cap' if s > 0.8 else 'brown'
        body += [cube('stem', (x, h + 0.8 * s, z), (1.2 * s, 2 * s, 1.2 * s), 'gill'),
                 cube('small_cap', (x, h + 2.1 * s, z), (3.6 * s, 1.3 * s, 3.6 * s), cap)]
    return creeper('mushroom', mats, head, body, brow=False)


def cave():
    mats = {'hide': skin('#2a2a30', '#5a5a64', '#94949f'), 'dark': skin('#131318', '#32323c', '#5c5c6a'),
            'belly': skin('#463026', '#886752', '#c19d82'), 'drip': material('trim', ramp('#3e2a20', '#8c6a54', '#cfae92')),
            'ore': material('gem', ramp('#7a3c08', '#f09a34', '#ffe9b0'), glow=6),
            'eyes': material('eye', ramp('#8a8a80', '#f0f0dc', '#ffffff'), glow=6)}
    head = [*spike('stalag', (-2, 25.2, -1.4), 5.4, 2.4, 'drip'), *spike('stalag', (2, 25.2, 0.6), 7.4, 2.8, 'drip'),
            *spike('stalag', (-1.2, 25.2, 2.4), 4, 2, 'drip'), cube('ore', (4, 21.6, 1.6), (0.7, 1.8, 1.8), 'ore'),
            cube('ore', (-4, 23.4, -0.6), (0.7, 1.4, 1.6), 'ore'), cube('plate', (0, 22.6, 4), (6, 4.6, 0.9), 'dark')]
    body = [*spike('back', (1.8, 15.8, 1.6), 4.6, 2.2, 'drip', 'x', 40),
            *spike('back', (-1.8, 12.6, 1.6), 4, 2, 'drip', 'x', 55),
            *twin(cube('pauldron', (4, 17.2, 0), (3, 2.6, 5.6), 'dark')),
            *spike('shoulder', (4, 18, 0), 3.2, 1.6, 'drip'), *spike('shoulder', (-4, 18, 0), 2.4, 1.6, 'drip'),
            cube('ore', (2.6, 10.8, -2.5), (1.6, 1.6, 0.7), 'ore'), cube('ore', (-3.9, 13, -0.6), (0.7, 2, 1.6), 'ore'),
            cube('ore', (3.9, 10, 0.8), (0.7, 1.4, 1.8), 'ore')]
    return creeper('cave', mats, head, body)


def ocean():
    mats = {'hide': material('scales', ramp('#0a3a48', '#1f8a94', '#84e4d4'), size=3),
            'dark': skin('#06222f', '#11506a', '#3092aa'), 'belly': skin('#74ab9c', '#c6ecd9', '#f6fff6'),
            'fin': material('cloth', ramp('#0c4a78', '#2aa6d0', '#a6f2f4')),
            'coral': skin('#8a1c4c', '#f0568e', '#ffb8d0'), 'coral2': skin('#8c3a08', '#f48a2c', '#ffd69a'),
            'eyes': material('eye', ramp('#0a5a5a', '#9ff8e4', '#ffffff'), glow=8)}
    head = [cube('crest', (0, 27, 0.6), (0.9, 4, 8), 'fin'),
            cube('crest', (0, 28.6, 2.4), (0.8, 3, 5), 'fin', axis='x', angle=-22),
            *twin(cube('ear', (5.2, 23, 1), (0.8, 5.4, 4.6), 'fin', axis='y', angle=30)),
            *twin(cube('ear_tip', (6.6, 24.4, 2.8), (0.7, 3.6, 2.6), 'fin', axis='y', angle=30)),
            cube('barnacle', (-2.4, 26, 1), (1.8, 1, 1.8), 'belly'), cube('barnacle', (-3, 26, -1.6), (1.3, 0.8, 1.3), 'belly')]
    body = [cube('dorsal', (0, 14.6, 3.8), (0.9, 7.4, 3), 'fin'), cube('dorsal', (0, 10, 3.2), (0.8, 3.6, 2), 'fin'),
            cube('coral', (3.6, 19.6, 1.6), (1.1, 4, 1.1), 'coral'), cube('coral', (4.8, 20.6, 1.6), (2, 1, 1), 'coral'),
            cube('coral', (5.4, 21.6, 1.6), (1, 2, 1), 'coral'), cube('coral', (3.4, 18.8, 2.8), (1, 2.6, 1), 'coral2'),
            cube('coral', (-3.6, 19, 1.6), (1.1, 2.8, 1.1), 'coral2'), cube('coral', (-4.6, 19.6, 1.6), (1.8, 0.9, 0.9), 'coral2'),
            *twin(cube('side_fin', (4.6, 12, 0.6), (0.7, 4.6, 3.6), 'fin', axis='y', angle=22))]
    return creeper('ocean', mats, head, body,
                   legs=lambda x, z: [cube('web', (x + (2.2 if x > 0 else -2.2), 3.4, z), (0.6, 3.4, 3), 'fin')])


def lava():
    hot = ramp('#8a1800', '#ff7414', '#ffe68a')
    mats = {'hide': material('cracked', ramp('#141014', '#3a2e30', '#665650'), energy=hot, every=130),
            'dark': skin('#17171d', '#3a3a44', '#6a6a74'), 'belly': skin('#20181a', '#46383a', '#70605c'),
            'core': material('orb', hot, glow=15), 'flame': material('energy', hot, glow=15)}
    horn = [cube('horn', (4.6, 25.4, -0.6), (3, 2, 2), 'dark'), cube('horn', (6, 27, -0.6), (1.7, 3.2, 1.7), 'dark'),
            cube('horn_tip', (6, 29, -0.8), (1, 1.6, 1), 'flame')]
    head = [*[p for part in horn for p in twin(part)], cube('crater', (0, 26, 0.6), (5.4, 1, 5.4), 'dark'),
            cube('pool', (0, 26.3, 0.6), (3.6, 0.9, 3.6), 'core')]
    body = [cube('heart', (0, 13.6, -2.7), (3.4, 4.4, 0.9), 'core'), cube('rib', (0, 15, -3), (4.6, 0.8, 0.7), 'dark'),
            cube('rib', (0, 12.4, -3), (4.6, 0.8, 0.7), 'dark'),
            *twin(cube('pauldron', (4.2, 17.2, 0), (3.2, 2.4, 5.8), 'dark'))]
    for x, h in ((-2, 16), (2, 16), (0, 12.6)):
        body += [cube('vent', (x, h, 3), (2.2, 2.4, 2.2), 'dark'), cube('vent_fire', (x, h + 1.6, 3.2), (1.2, 1.6, 1.2), 'flame')]
    return creeper('lava', mats, head, body, face='core', eyes='core')


def soul():
    mats = {'hide': skin('#271b14', '#57402f', '#8d6e57'), 'dark': skin('#160e0a', '#382820', '#5f4838'),
            'belly': skin('#33241b', '#694e3b', '#98785f'), 'bone': material('bone', ramp('#7a7058', '#d8cfb4', '#fbf6e4')),
            'flame': material('energy', ramp('#03505e', '#1fd0e6', '#d8ffff'), glow=14),
            'glow': material('flat', ramp('#0f9fb4', '#6ff2ff', '#e6ffff'), glow=14)}
    fire = Bone('flame', (0, 25.4, 0.4), [
        cube('fire', (0, 27, 0.4), (5.4, 3.4, 5.4), 'flame'), cube('fire', (0.6, 29.6, 0.6), (3.4, 3, 3.4), 'flame'),
        cube('fire', (-0.4, 31.8, 0.2), (1.6, 2.4, 1.6), 'flame'), cube('fire', (2.6, 28, -1.4), (1.5, 3, 1.5), 'flame'),
        cube('fire', (-2.6, 28.4, 1.4), (1.5, 3.4, 1.5), 'flame')])
    body = [*[cube('rib', (0, h, -2.9), (w, 0.9, 0.8), 'bone') for h, w in ((15.8, 6.4), (13.9, 5.6), (12, 4.6))],
            cube('sternum', (0, 13.8, -3.1), (1.1, 5.6, 0.8), 'bone'),
            *[cube('spine', (0, h, 2.7), (2, 1.3, 1.5), 'bone') for h in (16.4, 14.2, 12, 9.8)],
            *twin(cube('pauldron', (4.2, 17.4, 0), (2.4, 2, 4.4), 'bone'))]
    flicker = {'flame': {'scale': [(0, (1, 1, 1)), (0.5, (0.94, 1.14, 0.94)), (1.1, (1.05, 0.92, 1.05)),
                                   (1.7, (0.96, 1.1, 0.96)), (2.4, (1.04, 0.95, 1.04)), (3.0, (1, 1, 1))]}}
    return creeper('soul', mats, [cube('scorch', (0, 25.9, 0.4), (6.4, 0.8, 6.4), 'dark')], body, extra=[fire],
                   face='glow', eyes='glow', loop=flicker)


def end():
    mats = {'hide': skin('#86834e', '#d8d596', '#fcfcd6'), 'dark': skin('#0b0712', '#2a1c3e', '#573f78', cell=3),
            'belly': skin('#5a355f', '#a274a6', '#dcb6de'), 'stalk': skin('#3f2a4a', '#7a5488', '#b48cc0'),
            'bloom': skin('#8c5a9c', '#e2b6ee', '#ffffff'), 'eyes': material('eye', ramp('#7a10a0', '#f07cff', '#ffffff'), glow=14),
            'shard': material('gem', ramp('#3c0c6a', '#a848e8', '#f4d0ff'), glow=8)}
    head = [cube('stalk', (1.6, 28.6, 0.6), (1.6, 4.6, 1.6), 'stalk'), cube('stalk', (3, 30, 0.6), (3, 1.4, 1.4), 'stalk'),
            cube('bloom', (4.8, 31, 0.6), (2.8, 2.8, 2.8), 'bloom'), cube('bloom', (1.6, 32, 0.6), (3, 2.6, 3), 'bloom'),
            cube('stalk', (-2.2, 28.4, -0.8), (1.4, 3, 1.4), 'stalk'), cube('bloom', (-2.2, 30.4, -0.8), (2.2, 2, 2.2), 'bloom')]
    orbit = Bone('orbit', (0, 13, 0), [
        cube('shard', (7.6, 14.6, 0), (1.4, 3.2, 1.4), 'shard'), cube('shard', (-7.6, 12, 0), (1.4, 2.8, 1.4), 'shard'),
        cube('shard', (0, 16.4, 7.4), (1.6, 2.4, 1.6), 'dark'), cube('shard', (0, 10.4, -7.4), (1.4, 2.2, 1.4), 'dark')])
    body = [cube('neck_glow', (0, 18.8, 0), (2.6, 1.6, 2.6), 'shard'),
            *twin(cube('slab', (4, 17.4, 0), (2.6, 1.6, 5.4), 'dark')),
            *[cube('plate', (0, h, 2.6), (5 - i, 1.8, 1), 'dark') for i, h in enumerate((16, 13.4, 10.8))]]
    return creeper('end', mats, head, body, extra=[orbit], lift=1.4,
                   loop={'orbit': {'rot': spin(3.0)},
                         'h_head': {'pos': wave(3.0, (0, 0.5, 0)), 'rot': wave(3.0, (0, 0, 2.5))}})


def crystal():
    mats = {'hide': skin('#33244f', '#66499c', '#a587dc'), 'dark': skin('#8e8e8a', '#d6d6d0', '#ffffff'),
            'belly': skin('#8a6cc0', '#c4a8f0', '#f2e6ff'),
            'crystal': material('gem', ramp('#5c2a9e', '#be80fa', '#fdeaff'), glow=7),
            'eyes': material('eye', ramp('#7a30c0', '#f4c8ff', '#ffffff'), glow=10)}
    head = [*spike('gem', (0, 25.2, 0.8), 8.4, 3, 'crystal'), *spike('gem', (2.4, 25, -0.6), 5.6, 2.2, 'crystal', 'z', -26),
            *spike('gem', (-2.6, 25, 0.4), 6.2, 2.4, 'crystal', 'z', 22),
            *spike('gem', (0.4, 25, -2.2), 4, 1.8, 'crystal', 'x', -24),
            *spike('gem', (-0.6, 25, 3), 4.6, 2, 'crystal', 'x', 34), cube('geode', (0, 25.9, 0.4), (7.2, 0.9, 7), 'dark')]
    body = [cube('geode', (0, 14.2, 2.6), (6, 6.4, 1.2), 'dark'), *spike('back', (0, 15.8, 2.4), 6, 2.4, 'crystal', 'x', 42),
            *spike('back', (2, 13.4, 2.4), 4.4, 1.9, 'crystal', 'x', 60),
            *spike('back', (-2, 12.4, 2.4), 4.8, 2, 'crystal', 'x', 66),
            *spike('shoulder', (3.4, 17, 0.4), 5, 2.2, 'crystal', 'z', -42),
            *spike('shoulder', (-3.4, 17, -0.4), 4, 1.9, 'crystal', 'z', 50)]
    return creeper('crystal', mats, head, body, legs=lambda x, z: [cube('chip', (x * 1.75, 3.6, z), (1, 2.2, 1.6), 'crystal')])


def arcane():
    mats = {'hide': skin('#121848', '#2d3b98', '#6f86ea', cell=3), 'dark': material('trim', ramp('#5c3c08', '#d8a62c', '#fff0ac')),
            'belly': material('rune', ramp('#0c1030', '#222c6c', '#3c4ca0'), energy=ramp('#1a6ae0', '#7ad8ff', '#ffffff')),
            'robe': material('cloth', ramp('#1c0c3c', '#4a2390', '#8a5ee0'), hem=ramp('#7a5410', '#f0c040')),
            'orb': material('orb', ramp('#1a48d0', '#62c0ff', '#f0fcff'), glow=15),
            'eyes': material('eye', ramp('#2a80f0', '#c0f0ff', '#ffffff'), glow=15)}
    head = [cube('hood_top', (0, 26, 0.8), (9.4, 1.4, 9.2), 'robe'), cube('hood_back', (0, 22, 4.6), (9.4, 8, 1.4), 'robe'),
            *twin(cube('hood_side', (4.4, 22.4, 1), (1.2, 7.4, 8), 'robe')),
            cube('hood_tip', (0, 26.4, 5.4), (5, 3, 3), 'robe', axis='x', angle=24),
            cube('hood_tip', (0, 26.6, 8), (2.6, 2, 3), 'robe', axis='x', angle=36),
            cube('circlet', (0, 25, -4.4), (8.8, 1, 0.8), 'dark'), cube('gem', (0, 25.2, -4.8), (1.8, 1.8, 0.9), 'orb')]
    orbit = Bone('orbit', (0, 14, 0), [
        cube('orb', (8, 15, 0), (2.2, 2.2, 2.2), 'orb'), cube('orb', (-4.2, 13.4, 7), (1.8, 1.8, 1.8), 'orb'),
        cube('orb', (-4.2, 16, -7), (1.6, 1.6, 1.6), 'orb')])
    body = [cube('mantle', (0, 17.4, 0), (9.6, 2, 6.4), 'robe'), *twin(cube('trim', (3, 12.6, -2.6), (0.8, 8, 0.8), 'dark')),
            cube('belt', (0, 9.6, 0), (8, 1.4, 5.6), 'dark'), cube('cape', (0, 12.2, 3), (7.6, 10, 0.9), 'robe', axis='x', angle=-6)]
    return creeper('arcane', mats, head, body, extra=[orbit], brow=False,
                   loop={'orbit': {'rot': spin(3.0), 'pos': wave(3.0, (0, 0.8, 0))}})


def corrupted():
    blight = ramp('#4a0060', '#d020d8', '#ffc0ff')
    mats = {'hide': material('cracked', ramp('#0a0812', '#251d3a', '#4e3e70'), energy=blight, every=150),
            'dark': skin('#031116', '#0b3944', '#1f8894', cell=3), 'belly': skin('#140c20', '#3a2650', '#6a4c88'),
            'sore': material('orb', blight, glow=13), 'teeth': material('bone', ramp('#6a6070', '#cfc4d4', '#ffffff')),
            'eyes': material('eye', ramp('#8a00a0', '#ff70ff', '#ffffff'), glow=15)}
    eyes = [cube('eye_big', (-2, 23, -4.1), (3.2, 3, 0.5), 'eyes'), cube('eye', (2.4, 22.8, -4.05), (1.6, 1.4, 0.4), 'eyes'),
            cube('eye', (2.8, 24.8, -4.05), (1, 1, 0.4), 'eyes')]
    head = [cube('growth', (-3, 26, 1.2), (5, 2.6, 5.6), 'dark'), cube('sore', (-3.6, 27.2, 0.4), (2, 1.2, 2), 'sore'),
            *spike('horn', (2.6, 25, -0.6), 6, 2, 'dark', 'z', -20), cube('horn_stub', (-4.6, 24.4, -2), (2, 1.8, 1.8), 'dark'),
            *[cube('tooth', (x, 19.4, -4.4), (0.6, 1.2, 0.5), 'teeth') for x in (-2, -0.6, 0.7, 2)]]
    body = [cube('tumor', (-4.6, 16.4, 0.4), (4.6, 5, 5.4), 'dark'), cube('sore', (-6.2, 17.2, -0.4), (1.8, 2, 2), 'sore'),
            cube('sore', (-4.4, 19, 0.8), (2, 0.9, 2), 'sore'), cube('wound', (1.4, 13, -2.7), (2, 3.6, 0.8), 'sore'),
            cube('growth', (2.6, 11, 2.6), (3, 4, 1.8), 'dark'), cube('growth', (4, 8.4, 0), (1.6, 3.4, 4), 'dark')]

    def tentacle(side, x, h):
        return Bone(f'tentacle_{side}', (x, h, 2.4), [
            cube('arm', (x, h + 1.2, 4), (1.6, 1.6, 4.8), 'dark', axis='x', angle=-35),
            cube('arm', (x, h + 4.2, 5.6), (1.3, 4.6, 1.3), 'dark'), cube('tip', (x, h + 7, 5.4), (0.9, 1.8, 0.9), 'sore')])

    roots = (('a', 2.6, 14.6, 0.0), ('b', -1.4, 12.6, 0.35), ('c', 0.8, 9, 0.7))
    return creeper('corrupted', mats, head, body, extra=[tentacle(s, x, h) for s, x, h, _ in roots], brow=False,
                   eye_parts=eyes, face='sore',
                   loop={f'tentacle_{s}': {'rot': wave(3.0, (10, 0, 7), phase=p)} for s, _, _, p in roots})


MODELS = [make() for make in (desert, jungle, bamboo, snow, ice, swamp, mushroom, cave, ocean, lava, soul, end, crystal,
                              arcane, corrupted)]
