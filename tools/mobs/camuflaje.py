"""
Los modelos de las criaturas camufladas de RPGRoll-Mobs (FreeMinecraftModels). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/mobs/camuflaje.py --out build/camuflaje --targets fmm

y los .bbmodel van a mobs/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque.

Todas cuelgan del hueso "frame". En "hide" se queda en casi nada, dentro de los bloques de verdad con los que la tapa el
plugin ("disguise" en su YAML), y en "reveal" crece. idle, walk y death las lanza FMM; attack, hide y reveal, RPGRoll-Mobs.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from creepers import skin, spike, twin
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll camuflaje'

TINY, FULL = (0.01, 0.01, 0.01), (1, 1, 1)


def fixed(value, length):
    return [(0, value), (length, value)]


def ambusher(name, bones, mats, hitbox, idle, walk, attack, pose=None, scale=1.0):
    """idle, walk y attack: (segundos, pistas). pose: giros que el cuerpo lleva siempre, también al salir y al morir."""
    pose = pose or {}

    def anim(length, loop, tracks, smooth=True):
        full = {bone: {'rot': fixed(rot, length)} for bone, rot in pose.items()}
        for bone, track in tracks.items():
            full[bone] = {**full.get(bone, {}), **track}
        return Anim(length, loop, full, smooth=smooth)

    root = Bone('root', (0, 0, 0), [], [Bone('frame', (0, 6, 0), [], bones)])
    return Creature(f'rpgroll_{name}', [root], mats, hitbox=hitbox, density=1.0, scale=scale, anims={
        'idle': anim(idle[0], 'loop', idle[1]),
        'walk': anim(walk[0], 'loop', walk[1]),
        'attack': anim(attack[0], 'once', attack[1]),
        'hide': anim(1.0, 'loop', {'frame': {'scale': fixed(TINY, 1.0)}}, smooth=False),
        'reveal': anim(0.6, 'once', {'frame': {'scale': [(0, TINY), (0.2, (1.08, 1.08, 1.08)), (0.35, FULL), (0.6, FULL)]}},
                       smooth=False),
        'death': anim(0.9, 'hold', {'root': {'rot': [(0, (0, 0, 0)), (0.7, (0, 0, 90)), (0.9, (0, 0, 88))],
                                             'pos': [(0, (0, 0, 0)), (0.7, (0, 2, 0))]}}),
    })


def biped(head, body, arm_r, arm_l, leg, shoulder=5.6):
    """Humanoide: cadera a 12, hombros a 22, cuello a 24. leg(x) da las piezas de cada pierna."""
    return [Bone('body', (0, 12, 0), body, [
                Bone('h_head', (0, 24, 0), head), Bone('arm_r', (shoulder, 22, 0), arm_r),
                Bone('arm_l', (-shoulder, 22, 0), arm_l), Bone('tag_name', (0, 36, 0))]),
            Bone('leg_r', (2.1, 12, 0), leg(2.1)), Bone('leg_l', (-2.1, 12, 0), leg(-2.1))]


def stride(length, swing):
    return {'leg_r': {'rot': wave(length, (swing, 0, 0))}, 'leg_l': {'rot': wave(length, (swing, 0, 0), phase=0.5)},
            'body': {'pos': wave(length, (0, 0.3, 0), times=2)}}


# ============ Cuerpos comunes ============
# Cada criatura pone sus materiales y las piezas que la distinguen; el cuerpo y las animaciones son los mismos.

DARK = material('flat', ramp('#0b0b0c', '#1c1b1e'))
BONE = material('bone', ramp('#7d7a68', '#cfcab2', '#f6f2de'))
NAIL = material('bone', ramp('#4a4636', '#8b866a', '#c6c09c'))
STRING = material('flat', ramp('#c9c9c2', '#efefe8'))
WOOD = material('wood', ramp('#4a3218', '#86602f', '#bd9356'))


def eyes(*stops, glow=10):
    return material('eye', ramp(*stops), glow=glow)


def side(x):
    return 1 if x > 0 else -1


def zombie(name, mats, head=(), body=(), arm=None, leg=None, foot='rag', size=(0.6, 1.95)):
    """Materiales: hide, rag y eyes. arm(x, s) y leg(x, s) dan las piezas propias de cada brazo y pierna."""
    mats = {'nail': NAIL, 'dark': DARK, **mats}
    skull = [cube('skull', (0, 28, 0), (8, 7.6, 8), 'hide'), cube('jaw', (0, 24.6, -0.8), (6.4, 2, 7.2), 'hide'),
             *twin(cube('eye', (2, 28.4, -4.1), (2, 1.6, 0.5), 'eyes')), cube('mouth', (0, 25.6, -4.1), (4, 1, 0.5), 'dark')]
    trunk = [cube('hips', (0, 12.8, 0), (7.6, 3, 4.2), 'rag'), cube('torso', (0, 18.6, 0), (8, 10.4, 4.4), 'hide'),
             cube('rag', (0, 15.6, -2.3), (6.4, 4.4, 0.6), 'rag')]

    def arms(x):
        return [cube('arm', (x, 17.4, 0), (3.6, 11.4, 3.6), 'hide'),
                *[cube('claw', (x + d, 11, -0.9), (0.9, 2.4, 1), 'nail') for d in (-1.2, 0, 1.2)],
                *(arm(x, side(x)) if arm else ())]

    def legs(x):
        return [cube('leg', (x, 6.4, 0), (3.8, 11.2, 3.8), 'rag'), cube('foot', (x, 1.4, -0.5), (4.2, 2.8, 5), foot),
                *(leg(x, side(x)) if leg else ())]

    up = {'arm_r': (-78, 0, 0), 'arm_l': (-72, 0, 0)}
    return ambusher(name, biped([*skull, *head], [*trunk, *body], arms(5.9), arms(-5.9), legs), mats, size,
                    idle=(3.0, {'body': {'rot': wave(3.0, (1.5, 0, 0), base=(6, 0, 0))}, 'h_head': {'rot': wave(3.0, (0, 0, 4))},
                                'arm_r': {'rot': wave(3.0, (3, 0, 0), base=up['arm_r'])},
                                'arm_l': {'rot': wave(3.0, (3, 0, 0), base=up['arm_l'], phase=0.4)}}),
                    walk=(1.1, {**stride(1.1, 32), 'h_head': {'rot': wave(1.1, (0, 0, 4))},
                                'arm_r': {'rot': wave(1.1, (6, 0, 0), base=up['arm_r'])},
                                'arm_l': {'rot': wave(1.1, (6, 0, 0), base=up['arm_l'], phase=0.5)}}),
                    attack=(0.5, {'arm_r': {'rot': [(0, (-78, 0, 0)), (0.15, (-140, 0, 0)), (0.3, (-35, 0, 0)), (0.5, (-78, 0, 0))]},
                                  'arm_l': {'rot': [(0, (-72, 0, 0)), (0.18, (-132, 0, 0)), (0.33, (-35, 0, 0)), (0.5, (-72, 0, 0))]},
                                  'body': {'rot': [(0, (6, 0, 0)), (0.15, (-6, 0, 0)), (0.3, (18, 0, 0)), (0.5, (6, 0, 0))]}}),
                    pose={**up, 'body': (6, 0, 0)})


def skeleton(name, mats, head=(), body=(), arm=None, leg=None, size=(0.6, 1.99)):
    """Materiales: bark (brazales, hombreras, espinilleras y palas del arco) y eyes; bone, wood y string, si cambian."""
    mats = {'bone': BONE, 'dark': DARK, 'wood': WOOD, 'string': STRING, **mats}
    skull = [cube('skull', (0, 28.4, 0), (7.6, 7, 7.6), 'bone'), cube('jaw', (0, 24.9, -0.6), (5.6, 1.6, 6), 'bone'),
             *twin(cube('socket', (1.9, 28.4, -3.85), (2.2, 2.2, 0.4), 'dark')), *twin(cube('eye', (1.9, 28.4, -4), (1, 1, 0.4), 'eyes')),
             cube('nose', (0, 26.8, -3.85), (1, 1.2, 0.4), 'dark')]
    trunk = [cube('spine', (0, 17.6, 1), (1.8, 11.6, 1.8), 'bone'), cube('pelvis', (0, 12.6, 0.2), (6.4, 2, 3), 'bone'),
             *[cube('rib', (0, h, -0.1), (w, 1.1, 3.8), 'bone') for h, w in ((21.6, 7), (19.5, 6.8), (17.4, 6))],
             cube('collar', (0, 23.2, 0.2), (8.6, 1.4, 3), 'bone')]

    def arms(x):
        return [cube('arm', (x, 17, 0), (1.9, 11.6, 1.9), 'bone'), cube('guard', (x, 15.4, 0), (2.8, 4.4, 2.8), 'bark'),
                cube('shoulder', (x, 22.4, 0), (3.4, 2.4, 3.6), 'bark'), *(arm(x, side(x)) if arm else ())]

    # Arco propio: el de verdad va oculto. Perpendicular al antebrazo, con las puntas hacia quien dispara.
    bow = [cube('grip', (5.4, 11.4, 0), (1.3, 1.5, 4.4), 'wood'),
           cube('limb', (5.4, 12.2, -4.4), (1.1, 1.1, 5.4), 'bark', axis='x', angle=20),
           cube('limb', (5.4, 12.2, 4.4), (1.1, 1.1, 5.4), 'bark', axis='x', angle=-20),
           cube('tip', (5.4, 13.8, -7.2), (0.9, 1.4, 1), 'wood'), cube('tip', (5.4, 13.8, 7.2), (0.9, 1.4, 1), 'wood'),
           cube('string', (5.4, 14.2, 0), (0.3, 0.3, 14.4), 'string')]

    def legs(x):
        return [cube('leg', (x, 6.4, 0), (2, 11.6, 2), 'bone'), cube('foot', (x, 0.7, -0.6), (2.6, 1.4, 4), 'bone'),
                cube('shin', (x, 4.4, 0), (2.9, 4.6, 2.9), 'bark'), *(leg(x, side(x)) if leg else ())]

    rest = {'arm_r': (-24, 0, 0), 'arm_l': (-14, 0, 0)}
    draw = [(0, rest['arm_r']), (0.12, (-92, 0, 0)), (0.5, (-92, 0, 0)), (0.7, rest['arm_r'])]
    pull = [(0, rest['arm_l']), (0.12, (-88, -34, 0)), (0.35, (-88, -10, 0)), (0.5, (-88, -10, 0)), (0.7, rest['arm_l'])]
    return ambusher(name, biped([*skull, *head], [*trunk, *body], arms(5.4) + bow, arms(-5.4), legs, shoulder=5.4), mats, size,
                    idle=(3.0, {'body': {'pos': wave(3.0, (0, 0.2, 0))}, 'h_head': {'rot': wave(3.0, (0, 0, 2.5))},
                                'arm_r': {'rot': wave(3.0, (3, 0, 0), base=rest['arm_r'])},
                                'arm_l': {'rot': wave(3.0, (3, 0, 0), base=rest['arm_l'], phase=0.4)}}),
                    walk=(0.9, {**stride(0.9, 34), 'arm_r': {'rot': wave(0.9, (10, 0, 0), base=rest['arm_r'], phase=0.5)},
                                'arm_l': {'rot': wave(0.9, (26, 0, 0), base=rest['arm_l'])}}),
                    attack=(0.7, {'arm_r': {'rot': draw}, 'arm_l': {'rot': pull}}), pose=rest)


def spider(name, mats, head=(), abdomen=(), thorax=(), moving=(), bite=None):
    """Materiales: shell, dark, joint y eyes. moving: huesos que cuelgan del abdomen; bite: sus pistas al morder."""
    mats = {'fang': material('bone', ramp('#5a5248', '#a89c88', '#e0d6c0')), **mats}
    # Dibujada para una araña a 0,7 y agrandada al final: FMM encoge el modelo con la criatura, y la cabeza tiene que
    # tapar la vanilla a cualquier escala, porque sus ojos se ven aunque sea invisible.
    skull = [cube('skull', (0, 6.4, -5.2), (7.6, 7, 7.4), 'shell'), cube('brow', (0, 9.8, -6), (8.2, 1.6, 5.6), 'dark'),
             *twin(cube('eye', (1.7, 7.4, -9), (1.7, 1.7, 0.5), 'eyes')), *twin(cube('eye', (3.2, 8.4, -8.9), (1, 1, 0.5), 'eyes')),
             *twin(cube('eye', (0.8, 5.6, -9), (0.9, 0.9, 0.5), 'eyes')),
             *twin(cube('fang', (1.8, 3, -8.4), (1.4, 3, 1.4), 'fang')), cube('cheek', (0, 4, -8.6), (5, 1.6, 1), 'dark')]
    middle = [cube('thorax', (0, 6.4, 1), (6.6, 5.4, 7), 'dark'), cube('thorax_top', (0, 9.2, 1), (4.8, 1.4, 5), 'shell')]
    fan = (34, 12, -12, -34)
    legs, pose = [], {}
    for i, z in enumerate((-1.6, 0.2, 1.8, 3.4)):
        for mark, s in (('r', 1), ('l', -1)):
            legs.append(Bone(f'leg_{mark}{i}', (2.8 * s, 6.4, z), [
                limb('femur', (2.8 * s, 6.4, z), (8.2 * s, 11, z), 2, 'shell'), cube('knee', (8.4 * s, 11, z), (2.8, 2.8, 2.8), 'joint'),
                limb('tibia', (8.4 * s, 11, z), (12.6 * s, 0.4, z), 1.7, 'dark')]))
            pose[f'leg_{mark}{i}'] = (0, -fan[i] * s, 0)
    bones = [Bone('body', (0, 6.4, 1), [*middle, *thorax], [
        Bone('h_head', (0, 6.4, -1.8), [*skull, *head]), Bone('abdomen', (0, 7, 4), list(abdomen), list(moving)),
        Bone('tag_name', (0, 20, 0)), *legs])]

    def gait(length, swing, lift):
        out = {}
        for bone, (_, turn, _) in pose.items():
            s, i = (1 if bone[4] == 'r' else -1), int(bone[5])
            phase = 0.5 * ((i + (bone[4] == 'l')) % 2)
            turns, lifts = wave(length, (0, swing, 0), phase=phase), wave(length, (0, 0, lift), phase=phase + 0.25)
            out[bone] = {'rot': [(t, (0, turn + r[1], max(0, l[2]) * s)) for (t, r), (_, l) in zip(turns, lifts)]}
        return out

    return ambusher(name, bones, mats, (1.0, 0.65), pose=pose, scale=1 / 0.7,
                    idle=(2.6, {'body': {'pos': wave(2.6, (0, 0.35, 0))}, 'abdomen': {'rot': wave(2.6, (3, 0, 0))}}),
                    walk=(0.6, {**gait(0.6, 16, 12), 'body': {'pos': wave(0.6, (0, 0.3, 0), times=2)},
                                'abdomen': {'rot': wave(0.6, (2, 4, 0))}}),
                    attack=(0.45, {'body': {'pos': [(0, (0, 0, 0)), (0.12, (0, 1, 2)), (0.25, (0, 0.6, -5)), (0.45, (0, 0, 0))],
                                            'rot': [(0, (0, 0, 0)), (0.12, (-14, 0, 0)), (0.25, (8, 0, 0)), (0.45, (0, 0, 0))]},
                                   **(bite or {})}))


# ============ Zombis ============

def moss_zombie():
    mats = {'hide': skin('#26331c', '#4d6338', '#7f9660'), 'rag': material('cloth', ramp('#2a2a22', '#4d4a38', '#757052')),
            'stone': skin('#4c4f4c', '#747874', '#9ba09a'), 'moss': skin('#35481a', '#5c7430', '#8ba64c'),
            'eyes': eyes('#6a7a10', '#d8e650', glow=9),
            'berry': material('orb', ramp('#b85c08', '#ffae34', '#fff0b0'), glow=12)}
    return zombie('moss_zombie', mats, foot='stone', head=[
        cube('brow', (0, 30, -4.2), (8.4, 1.4, 1.2), 'moss'), cube('cap', (0, 32.2, 0.2), (9, 1.8, 8.8), 'moss'),
        cube('cap', (-0.8, 33.6, 0.8), (6, 1.4, 5.6), 'moss'), cube('fringe', (4.3, 29.4, 0.8), (0.9, 5, 5), 'moss'),
        cube('fringe', (-4.3, 30, -0.6), (0.9, 3.8, 4.4), 'moss'),
        cube('vine', (3.4, 27.6, 4.4), (0.8, 8, 0.8), 'moss'), cube('berry', (3.4, 23.2, 4.4), (1.6, 1.6, 1.6), 'berry'),
        cube('vine', (-2.6, 28.6, 4.4), (0.8, 6, 0.8), 'moss'), cube('berry', (-2.6, 25.2, 4.4), (1.4, 1.4, 1.4), 'berry')],
        body=[
        cube('plate', (1.2, 20.6, -2.4), (4.6, 4.6, 1), 'stone'), cube('plate_moss', (1.6, 22.4, -2.7), (3.4, 1.6, 1), 'moss'),
        cube('boulder', (0, 19.4, 4.4), (9.4, 9.4, 5), 'stone'), cube('boulder_moss', (0, 24, 4.2), (9.8, 1.8, 5.6), 'moss'),
        cube('boulder_moss', (-2.4, 21.6, 6.8), (4, 4.4, 0.8), 'moss')],
        arm=lambda x, s: [cube('cuff', (x, 14.6, 0), (4.1, 2.2, 4.1), 'stone'), cube('pad', (x + 0.3 * s, 23, 0), (4.8, 2.6, 5), 'moss')],
        leg=lambda x, s: [cube('knee', (x, 6.8, -2), (2.8, 2.6, 0.8), 'moss')])


def forest_zombie():
    mats = {'hide': skin('#33301c', '#635d38', '#8f8858'), 'rag': material('cloth', ramp('#3a2a16', '#6b4f2c', '#97754a')),
            'leaf': skin('#2a4f1a', '#4a8230', '#7cb552'), 'dry': skin('#6b3a12', '#b06a26', '#e0a04c'), 'wood': WOOD,
            'eyes': eyes('#7a5a08', '#ffc23c')}
    return zombie('forest_zombie', mats, head=[
        cube('bush', (0, 32.6, 0.4), (11, 4.4, 10.6), 'leaf'), cube('bush', (-1.4, 35.6, 0.6), (7.4, 2.6, 7), 'leaf'),
        cube('bush', (5, 29.6, 1.4), (2.4, 4.4, 6), 'leaf'), cube('bush', (-5, 30.4, 0.2), (2.2, 3.4, 5.4), 'leaf'),
        cube('dry', (3.4, 34.8, -2.8), (3.6, 2, 3.4), 'dry'), cube('dry', (-4.2, 33.4, -3.8), (3, 2.2, 2.4), 'dry'),
        *spike('twig', (2, 35, 2.4), 5, 1, 'wood', 'z', -24), *spike('twig', (-3, 36, 2), 4, 0.9, 'wood', 'z', 30)],
        body=[
        cube('cloak', (0, 23, 0.4), (10.6, 3, 6.8), 'leaf'), cube('cloak_back', (0, 18.6, 3), (9.6, 8.4, 2), 'leaf'),
        cube('dry', (-2.4, 21.4, 4.4), (3.4, 3, 1), 'dry'), cube('dry', (2.6, 16.4, 4.2), (2.8, 2.6, 1), 'dry'),
        cube('hem', (0, 13, 0), (9, 2.4, 5.6), 'dry'), cube('chest_leaf', (2, 20.4, -2.6), (3, 3, 0.8), 'leaf')],
        arm=lambda x, s: [cube('cuff', (x, 14.8, 0), (4.6, 3, 4.6), 'leaf'), cube('pad', (x + 0.5 * s, 22.8, 0), (5, 3, 5.2), 'dry')],
        leg=lambda x, s: [cube('ruff', (x, 4, 0), (4.7, 2.4, 4.7), 'leaf')])


def dune_husk():
    mats = {'hide': skin('#7c5c30', '#bf9a5e', '#e6cd96'), 'rag': material('cloth', ramp('#7d6c48', '#c2b184', '#ece0bd')),
            'sand': skin('#b39a5e', '#dccb92', '#f6ecc4', cell=1), 'wood': material('wood', ramp('#4a2f14', '#80582b', '#b3854a')),
            'gold': material('metal', ramp('#8a5a10', '#e0a832', '#fff0a8')), 'eyes': eyes('#0a6a6a', '#3cf0dc')}
    return zombie('dune_husk', mats, foot='sand', head=[
        cube('wrap', (0, 30.6, 0), (8.6, 2, 8.6), 'rag'), cube('wrap', (0.2, 26, 0), (8.5, 1.4, 8.5), 'rag', axis='z', angle=6),
        cube('dune', (0, 32.8, 0.2), (9, 2.2, 8.8), 'sand'), cube('dune', (0.6, 34.4, 0.6), (5.8, 1.6, 5.6), 'sand'),
        *spike('bush', (0, 34.6, 0.6), 7, 1, 'wood'), *spike('bush', (0.8, 34.6, 0.4), 6.4, 0.9, 'wood', 'z', -34),
        *spike('bush', (-0.6, 34.6, 0.8), 6, 0.9, 'wood', 'z', 36), *spike('bush', (0, 34.6, 1.4), 5, 0.9, 'wood', 'x', 34),
        cube('tail', (1.6, 24.4, 4.5), (1.6, 6.4, 0.7), 'rag', axis='z', angle=10)],
        body=[
        *[cube('wrap', (0, h, 0), (8.5, 1.5, 4.9), 'rag', axis='z', angle=a) for h, a in ((22.4, 5), (19.4, -6), (16.6, 4))],
        cube('collar', (0, 23.8, 0), (7.6, 1.4, 5.4), 'gold'), cube('amulet', (0, 21.4, -2.9), (2.2, 2.6, 0.8), 'gold'),
        cube('dune', (0, 21, 3.8), (8.8, 6.4, 3.6), 'sand'), cube('dune', (0.6, 24.6, 3.4), (6.4, 1.8, 3.4), 'sand')],
        arm=lambda x, s: [cube('wrap', (x, 18, 0), (4.1, 1.4, 4.1), 'rag'), cube('wrap', (x, 15, 0), (4.1, 1.6, 4.1), 'rag'),
                          cube('pad', (x + 0.4 * s, 23, 0), (4.8, 2.2, 5), 'sand'), cube('band', (x, 13, 0), (4.2, 1, 4.2), 'gold')],
        leg=lambda x, s: [cube('wrap', (x, 8, 0), (4.3, 1.4, 4.3), 'rag'), cube('wrap', (x, 5, 0), (4.3, 1.4, 4.3), 'rag')])


def badlands_zombie():
    mats = {'hide': skin('#7a3520', '#b05a38', '#d58258'), 'rag': skin('#5e2a1c', '#8a4028', '#ad5f3f'),
            'white': skin('#9c7c6c', '#cfae9c', '#ecd6c8'), 'amber': skin('#9a5a16', '#cf8a34', '#f0b863'),
            'brown': skin('#3c2218', '#5f3a28', '#805440'), 'eyes': eyes('#8a1608', '#ff5a2c', glow=12)}
    return zombie('badlands_zombie', mats, foot='brown', head=[
        cube('layer', (0, 30.4, 0), (8.5, 1.4, 8.5), 'white'), cube('mesa', (0, 32.8, 0), (10.4, 3.4, 10), 'hide'),
        cube('layer', (0, 34.9, 0), (10.8, 1, 10.4), 'amber'), cube('mesa_top', (-0.6, 36.4, 0.4), (8, 2.2, 7.6), 'rag'),
        cube('ledge', (5.2, 31.6, -2), (2, 2, 4), 'amber'), cube('layer', (0, 25.4, 0.4), (8.4, 1, 8), 'amber')],
        body=[
        *[cube('layer', (0, h, 0), (w, 1.8, 5.2), m)
          for h, w, m in ((23, 9.4, 'white'), (20.4, 8.8, 'amber'), (17.8, 8.6, 'brown'), (15.2, 8.8, 'white'))],
        cube('butte', (0, 19, 4.2), (8, 9, 4), 'rag'), cube('butte_layer', (0, 21.4, 4.4), (8.4, 1.6, 4.4), 'amber'),
        cube('butte_layer', (0, 17.4, 4.4), (8.4, 1.6, 4.4), 'white')],
        arm=lambda x, s: [cube('slab', (x + 0.6 * s, 23.4, 0), (5.8, 3, 5.8), 'hide'),
                          cube('slab_top', (x + 0.6 * s, 25.3, 0), (6.2, 1, 6.2), 'amber'),
                          cube('layer', (x, 18.6, 0), (4.2, 1.6, 4.2), 'white'), cube('fist', (x, 13, 0), (4.8, 3.6, 4.8), 'rag')],
        leg=lambda x, s: [cube('layer', (x, 8, 0), (4.3, 1.6, 4.3), 'amber'), cube('layer', (x, 4.6, 0), (4.3, 1.6, 4.3), 'white')])


def snow_zombie():
    mats = {'hide': skin('#4f6a80', '#86a3b8', '#bcd2e0'), 'rag': material('cloth', ramp('#2c3a4c', '#4c6078', '#7489a2')),
            'snow': skin('#bccfdd', '#e8f1f7', '#ffffff'), 'ice': material('crystal', ramp('#5a92cc', '#a4d4f6', '#eefaff')),
            'carrot': skin('#a8480a', '#ee8224', '#ffb562'), 'eyes': eyes('#1c6ac8', '#6cd0ff')}
    return zombie('snow_zombie', mats, foot='snow', head=[
        cube('drift', (0, 32.4, 0.2), (10, 2.8, 9.8), 'snow'), cube('drift', (-0.4, 34.6, 0.4), (7.4, 2.2, 7.2), 'snow'),
        cube('drift', (0.4, 36.2, 0.2), (4.2, 1.4, 4), 'snow'), cube('cheek', (4.4, 28.6, 0.6), (1.4, 5.4, 5.6), 'snow'),
        cube('cheek', (-4.4, 29.4, 0), (1.4, 3.8, 5), 'snow'), cube('carrot', (0, 27.2, -5.2), (1.4, 1.4, 2.6), 'carrot'),
        cube('carrot_tip', (0, 27.1, -7), (0.8, 0.8, 1.6), 'carrot')],
        body=[
        cube('mantle', (0, 22.8, 0.2), (10, 3.4, 6.6), 'snow'), cube('pack', (0, 18.4, 3.6), (8.8, 7.4, 3.4), 'snow'),
        cube('belly', (0, 18, -2.5), (4.6, 4.6, 0.8), 'snow'),
        *[cube('icicle', (x, h, -2.9), (1, l, 0.9), 'ice') for x, h, l in ((-3.4, 20, 3.2), (3.2, 19.6, 4), (1.4, 20.6, 2))]],
        arm=lambda x, s: [cube('pad', (x + 0.5 * s, 23.2, 0), (5.2, 3, 5.4), 'snow'), cube('cuff', (x, 13.6, 0), (4.4, 2.8, 4.4), 'snow'),
                          cube('icicle', (x + 1.2 * s, 18.6, -2), (0.9, 3.6, 0.9), 'ice'),
                          cube('icicle', (x - 0.4 * s, 18, 2), (0.9, 2.8, 0.9), 'ice')],
        leg=lambda x, s: [cube('drift', (x, 3.8, 0), (4.6, 2.4, 4.6), 'snow')])


def swamp_zombie():
    mats = {'hide': skin('#2c2a20', '#4d4a38', '#726e54'), 'rag': skin('#241c16', '#3f332a', '#5d4e42'),
            'mud': skin('#2a2422', '#463d3a', '#665b56'), 'grass': skin('#36481c', '#5f7a34', '#8fae56'),
            'lily': skin('#1c4a1e', '#34803a', '#66b45c'), 'bloom': skin('#b0568a', '#ee9cc8', '#ffe2f2'),
            'eyes': eyes('#6a7008', '#dcf03c')}
    return zombie('swamp_zombie', mats, foot='mud', head=[
        cube('mud', (0, 32, 0.2), (9.2, 2.2, 9), 'mud'), cube('lily', (0.6, 33.6, -0.4), (11, 0.9, 10.4), 'lily'),
        cube('bloom', (2.6, 34.8, -1.6), (2.8, 1.8, 2.8), 'bloom'), cube('drip', (4.2, 29.4, -2), (1, 4.4, 2), 'mud'),
        cube('drip', (-4.2, 28.6, 1.4), (1, 6, 2.4), 'mud'), cube('drip', (-2.4, 30.4, -4.2), (1.8, 2.4, 0.9), 'mud'),
        *spike('reed', (-3, 33.8, 2.4), 7, 1, 'grass', 'z', 12), *spike('reed', (-1.6, 33.8, 3), 8.4, 1, 'grass'),
        *spike('reed', (-3.4, 33.8, 3.8), 6, 0.9, 'grass', 'z', 26)],
        body=[
        cube('mound', (0, 20.4, 3.6), (10, 8, 4.6), 'mud'), cube('mound', (0, 24.6, 2.4), (8, 2, 5.4), 'mud'),
        cube('belly', (0, 15.6, -2.5), (7, 4.6, 1.2), 'mud'),
        *[q for x, z, a in ((-3, 4.4, 14), (-0.6, 5, -6), (2.4, 4.2, -18)) for q in spike('reed', (x, 25, z), 5.4, 1, 'grass', 'z', a)],
        cube('weed', (-2.8, 18.8, -2.6), (1, 7, 0.7), 'grass'), cube('weed', (1.8, 20.4, -2.6), (1, 5, 0.7), 'grass')],
        arm=lambda x, s: [cube('clod', (x + 0.4 * s, 22.8, 0), (5, 3.4, 5), 'mud'), cube('sleeve', (x, 14, 0), (4.6, 3.6, 4.6), 'mud'),
                          cube('drip', (x + 1.2 * s, 11.4, 1), (1.2, 3, 1.2), 'mud')],
        leg=lambda x, s: [cube('clod', (x, 4.4, 0), (4.8, 3.4, 4.8), 'mud')])


def mushroom_zombie():
    mats = {'hide': skin('#8f8168', '#cfc2a4', '#f1e8d2'), 'rag': skin('#6a5c46', '#a2927a', '#cfc1a8'),
            'cap': skin('#6e0f0c', '#bb2a22', '#ec5c48'), 'spot': skin('#c2b49c', '#f2ebdc', '#ffffff'),
            'gill': skin('#8c6f58', '#c8a88c', '#ecd2b8', cell=1), 'eyes': eyes('#8a0f3a', '#ff4c8c')}
    spots = (((3.4, 34.4, -7.4), (3, 2.2, 0.7)), ((-4, 33.8, -7.4), (2.2, 1.8, 0.7)), ((7.4, 34.2, 2), (0.7, 2, 3)),
             ((-7.4, 34.4, -1.6), (0.7, 2.2, 3)), ((1.6, 39, 1), (3, 0.7, 3)), ((-3.8, 37.9, -3.4), (2.4, 0.7, 2.4)),
             ((4.2, 37.9, 3.6), (2.2, 0.7, 2.2)), ((0, 34, 7.4), (3, 2, 0.7)))
    return zombie('mushroom_zombie', mats, head=[
        cube('gills', (0, 31.8, 0), (12.4, 1.2, 12.4), 'gill'), cube('cap', (0, 34, 0), (15, 3.6, 15), 'cap'),
        cube('cap', (0, 36.8, 0), (11.6, 2.4, 11.6), 'cap'), cube('cap', (0, 38.4, 0), (7, 1.4, 7), 'cap'),
        *[cube('spot', at, size, 'spot') for at, size in spots]],
        body=[
        cube('ring', (0, 22.6, 0), (9.2, 1.4, 5.8), 'gill'), cube('stalk', (3, 24.6, 2.6), (1.4, 3, 1.4), 'spot'),
        cube('button', (3, 26.6, 2.6), (3.6, 1.8, 3.6), 'cap'), cube('stalk', (-2.6, 21, 3), (1.2, 2.4, 2), 'spot'),
        cube('button', (-2.6, 22.6, 4.2), (3, 1.6, 3), 'cap'), cube('skirt', (0, 13.4, 0), (9, 2, 5.6), 'gill')],
        arm=lambda x, s: [cube('button', (x + 0.6 * s, 23.6, 0), (5.2, 2, 5.2), 'cap'), cube('cuff', (x, 14.4, 0), (4.3, 1.6, 4.3), 'gill')],
        leg=lambda x, s: [cube('bulb', (x, 2.4, 0), (4.8, 3.6, 4.8), 'hide')])


def hay_zombie():
    mats = {'hide': material('cloth', ramp('#6e5430', '#a88654', '#d8bb88')), 'rag': material('cloth', ramp('#27384e', '#476080', '#7590b0')),
            'hay': material('fur', ramp('#8a6810', '#d0a526', '#f6dc6c')), 'band': material('cloth', ramp('#5a1710', '#a8352a', '#d8685a')),
            'eyes': eyes('#a03c00', '#ff9420', glow=12)}
    return zombie('hay_zombie', mats, head=[
        cube('brim', (0, 31.6, 0), (14, 1, 14), 'hay'), cube('crown', (0, 33.8, 0.2), (8.4, 3.6, 8.4), 'hay'),
        cube('band', (0, 32.7, 0.2), (8.8, 1.1, 8.8), 'band'), cube('crown', (0.4, 36.2, 0.4), (6, 1.6, 6), 'hay'),
        cube('stitch', (1.2, 25.6, -4.25), (0.6, 1.8, 0.4), 'band'), cube('stitch', (-1.2, 25.6, -4.25), (0.6, 1.8, 0.4), 'band'),
        cube('ruff', (0, 23.8, 0), (8.8, 1.8, 7), 'hay')],
        body=[
        cube('bale', (0, 18.6, 0.8), (11, 9.6, 8), 'hay'), *[cube('band', (x, 18.6, 0.8), (1.2, 10, 8.4), 'band') for x in (-2.8, 2.8)],
        cube('straw', (4.4, 24, -1), (2.6, 1.6, 4), 'hay', axis='z', angle=20),
        cube('straw', (-4.4, 24, 1.4), (2.6, 1.6, 4), 'hay', axis='z', angle=-20)],
        arm=lambda x, s: [cube('tuft', (x, 12.4, 0), (4.8, 2.2, 4.8), 'hay'), cube('cuff', (x, 14, 0), (4.1, 1, 4.1), 'band'),
                          cube('tuft', (x + 0.5 * s, 23, 0), (5, 2.6, 5), 'hay')],
        leg=lambda x, s: [cube('tuft', (x, 3.6, 0), (4.9, 2, 4.9), 'hay'), cube('patch', (x, 7.6, -2), (2.4, 2.4, 0.6), 'band')])


def ore_zombie():
    mats = {'hide': skin('#474749', '#737375', '#9c9c9e'), 'rag': skin('#333335', '#525256', '#737378'),
            'ore': material('gem', ramp('#8a5a40', '#d8a78a', '#ffe6d2')), 'iron': material('metal', ramp('#6c6c70', '#c2c2c6', '#ffffff')),
            'eyes': eyes('#a8580c', '#ffbe70', glow=12)}
    return zombie('ore_zombie', mats, foot='hide', head=[
        cube('brow', (0, 30.4, -4.2), (8.8, 2, 1.4), 'rag'), cube('slab', (0.6, 32.8, 0.4), (9.4, 2.6, 9), 'hide'),
        cube('slab', (-1.4, 34.8, 1), (6, 2, 6), 'rag'), cube('ore', (3, 33.6, -4), (2.4, 2, 1.4), 'ore'),
        cube('ore', (-4.3, 29, 1), (1.2, 2.4, 2.4), 'ore'), cube('ore', (1.2, 35.4, 1.6), (2.2, 2.2, 2.2), 'ore')],
        body=[
        cube('chest', (0, 20.4, -1.8), (9, 6, 2.4), 'hide'), cube('ore', (-2.2, 21, -3), (2.6, 2.2, 1), 'ore'),
        cube('ore', (2.4, 18.8, -3), (1.8, 2.8, 1), 'ore'), cube('crag', (0, 20, 4), (10, 8.6, 4.4), 'hide'),
        cube('crag', (2, 25, 3.6), (5, 3, 4), 'rag'), cube('ore', (-2.6, 22, 6.2), (3, 3, 1.2), 'ore'),
        cube('ore', (2.8, 17.8, 6.2), (2, 2.4, 1.2), 'ore'), cube('belt', (0, 13.6, 0), (8.4, 1.6, 5), 'iron')],
        arm=lambda x, s: [cube('rock', (x + 0.6 * s, 22.8, 0), (6, 4.6, 6), 'hide'), cube('ore', (x + 2 * s, 24.8, -1.4), (2, 2, 2), 'ore'),
                          cube('fist', (x, 13.4, 0), (5.2, 4.6, 5.2), 'rag'), cube('ore', (x + 0.8 * s, 14.4, -2.6), (1.8, 1.8, 0.9), 'ore')],
        leg=lambda x, s: [cube('rock', (x, 4, 0), (4.8, 4.4, 4.8), 'hide')])


def jungle_zombie():
    mats = {'hide': skin('#2f5a18', '#5a9030', '#96c45a'), 'rag': material('cloth', ramp('#3e2c16', '#6c5030', '#9a7a50')),
            'melon': skin('#4a7a18', '#86b434', '#c2de70'), 'rind': skin('#1f4a14', '#35701f', '#559a38'),
            'pulp': skin('#8a1a16', '#dc4038', '#ff8a78'), 'eyes': eyes('#c8a000', '#fff04c')}
    return zombie('jungle_zombie', mats, head=[
        cube('melon', (0, 29, 0.6), (11, 9.6, 9.4), 'melon'), cube('melon', (0, 34.4, 0.6), (8.4, 1.6, 7.4), 'melon'),
        *[cube('stripe', (x, 29.2, 0.6), (1.3, 10, 9.9), 'rind') for x in (-4, 4)],
        cube('stripe', (0, 31.8, 0.8), (1.3, 5.4, 9.9), 'rind'),
        *twin(cube('socket', (2.1, 29.2, -4.3), (2.8, 2.6, 0.6), 'dark')), *twin(cube('glow', (2.1, 29.2, -4.6), (1.6, 1.5, 0.5), 'eyes')),
        cube('bite', (0, 25.8, -4.3), (6.4, 2.2, 0.7), 'pulp'), *[cube('seed', (x, 25.8, -4.7), (0.7, 1, 0.4), 'dark') for x in (-2, 0, 2)],
        *spike('stem', (0, 35, 0.6), 3.4, 1.4, 'rind', 'z', -20), cube('leaf', (2.6, 35.8, 0.6), (4, 0.9, 3.4), 'rind')],
        body=[
        cube('slice', (0, 19.4, -2.6), (5.6, 4.6, 1), 'pulp'), cube('slice_rind', (0, 16.8, -2.6), (6, 1, 1.3), 'melon'),
        *[cube('seed', (x, h, -3.2), (0.7, 1, 0.4), 'dark') for x, h in ((-1.4, 20), (1.2, 20.4), (0.2, 18.4))],
        cube('vine', (3.2, 19, 2.6), (1, 10, 0.9), 'rind'), cube('vine', (-2.4, 18, 2.6), (1, 12, 0.9), 'rind'),
        cube('half', (0, 20, 3.6), (7.4, 7, 3), 'melon'), cube('mantle', (0, 23.6, 0), (9.2, 1.6, 5.8), 'rind')],
        arm=lambda x, s: [cube('half', (x + 0.6 * s, 23, 0), (5.2, 3.2, 5.2), 'melon'), cube('vine', (x, 17.6, 0), (4.1, 1, 4.1), 'rind'),
                          cube('vine', (x, 14.8, 0), (4.1, 1, 4.1), 'rind')],
        leg=lambda x, s: [cube('vine', (x, 5.6, 0), (4.3, 1.2, 4.3), 'rind')])


# ============ Esqueletos ============

def birch_skeleton():
    mats = {'bark': skin('#9d9d92', '#dcdcd2', '#f7f7f0'), 'mark': material('flat', ramp('#26241f', '#3d3a33')),
            'wood': material('wood', ramp('#8a7144', '#c8b077', '#ead9a6')), 'leaf': skin('#4c6a26', '#7c9c46', '#b0ca72'),
            'eyes': eyes('#4a8a1c', '#b6f060')}
    return skeleton('birch_skeleton', mats, head=[
        cube('bark_cap', (0, 32, 0.2), (8.4, 1.6, 8.2), 'bark'), cube('bark_back', (0, 29.4, 4), (8, 5.6, 1), 'bark'),
        cube('mark', (1.6, 30.4, 4.5), (3, 0.8, 0.3), 'mark'), cube('mark', (-2, 28, 4.5), (2.4, 0.8, 0.3), 'mark'),
        *spike('twig', (2.4, 32.4, 1), 6, 1.2, 'wood', 'z', -26), *spike('twig', (-2.4, 32.4, 1.4), 5, 1.1, 'wood', 'z', 32),
        cube('leaf', (5, 37.2, 1), (4, 3, 4), 'leaf'), cube('leaf', (-5, 36.4, 1.4), (3.6, 2.8, 3.6), 'leaf'),
        cube('leaf', (0.2, 34, 2), (4, 2.4, 3.6), 'leaf')],
        body=[
        cube('bark_back', (0, 18.4, 2.6), (7.6, 9.6, 1.4), 'bark'), cube('bark_side', (3.7, 18.4, 1.1), (0.9, 9, 3), 'bark'),
        cube('bark_side', (-3.7, 18.4, 1.1), (0.9, 9, 3), 'bark'),
        *[cube('mark', (x, h, 3.35), (w, 0.8, 0.3), 'mark') for x, h, w in ((1.6, 21.4, 3), (-1.8, 19, 2.6), (0.8, 16, 3.4))],
        cube('leaf', (-3.4, 24, 1), (3, 1.6, 3.4), 'leaf')],
        arm=lambda x, s: [cube('mark', (x, 16.2, -1.4), (1.6, 0.7, 0.3), 'mark')],
        leg=lambda x, s: [cube('mark', (x, 5.2, -1.5), (1.8, 0.7, 0.3), 'mark')])


def spruce_skeleton():
    mats = {'bark': skin('#241810', '#452f1c', '#6b4c30'), 'leaf': skin('#16301f', '#2f553a', '#547f58'),
            'tip': skin('#2c5038', '#4c7c54', '#83ad7c'), 'eyes': eyes('#0c6a4a', '#48f0b0')}
    return skeleton('spruce_skeleton', mats, head=[
        *[cube('tier', (0, h, 0.2), (w, 2, w), m)
          for h, w, m in ((32, 12, 'leaf'), (34, 9.4, 'tip'), (36, 7, 'leaf'), (38, 4.6, 'tip'), (40, 2.4, 'leaf'))],
        cube('needles', (4.4, 29.8, 1), (1, 3, 5), 'leaf'), cube('needles', (-4.4, 29.4, 0.4), (1, 3.8, 4.4), 'leaf')],
        body=[
        cube('trunk', (0, 18.2, 2.8), (7.4, 10.4, 2), 'bark'), cube('mantle', (0, 23.6, 0.8), (11, 2, 6.4), 'leaf'),
        cube('mantle', (0, 21.8, 2), (9.4, 1.8, 5.6), 'tip'), cube('cone', (3, 17.6, 4.4), (1.8, 3.2, 1.8), 'wood'),
        *spike('branch', (-2.6, 20.6, 3.8), 5, 1.2, 'bark', 'x', 60), cube('skirt', (0, 12.8, 0.4), (8.4, 2.2, 5), 'leaf')],
        arm=lambda x, s: [cube('needles', (x + 0.5 * s, 23.8, 0), (4.8, 1.4, 5), 'leaf'), cube('needles', (x, 13.2, 0), (3.8, 1.4, 3.8), 'tip')],
        leg=lambda x, s: [cube('needles', (x, 7, 0), (3.9, 1.4, 3.9), 'leaf')])


def bamboo_skeleton():
    mats = {'bark': skin('#4c6a14', '#86ac34', '#c0da6e'), 'node': skin('#8a9a3a', '#cdd884', '#f2f6c4'),
            'leaf': skin('#2f5c12', '#57922a', '#92c454'), 'wood': material('wood', ramp('#6a6a20', '#b4b04a', '#e6e08e')),
            'straw': material('fur', ramp('#8a743a', '#ccb46c', '#f0e0a4')), 'eyes': eyes('#8a5a00', '#ffcc38')}

    def pole(x, top, z, angle):
        lean = dict(axis='z', angle=angle, origin=(x, 14, z))
        return [cube('pole', (x, top - 10, z), (2.2, 20, 2.2), 'bark', **lean),
                *[cube('node', (x, top - d, z), (2.7, 0.8, 2.7), 'node', **lean) for d in (4, 9, 14)],
                cube('leaf', (x + 1.6, top - 1, z), (4.4, 0.8, 1.8), 'leaf', **lean),
                cube('leaf', (x - 1.8, top - 5, z), (4, 0.8, 1.8), 'leaf', **lean)]

    return skeleton('bamboo_skeleton', mats, head=[
        *[cube('hat', (0, h, 0), (w, 1.2, w), 'straw') for h, w in ((32, 14), (33.2, 10.6), (34.4, 7.2), (35.6, 4))],
        cube('leaf', (3.4, 33.8, -4), (4.6, 0.8, 2), 'leaf', axis='z', angle=18)],
        body=[
        *pole(0, 34, 4.4, 0), *pole(2.9, 31, 3.8, -8), *pole(-2.9, 32, 3.8, 8), cube('strap', (0, 20.4, 0.6), (7.6, 1.4, 5.4), 'straw'),
        cube('strap', (0, 16, 0.8), (6.8, 1.2, 5.2), 'straw')],
        arm=lambda x, s: [cube('node', (x, 15.4, 0), (3.2, 0.8, 3.2), 'node'), cube('node', (x, 22.4, 0), (3.8, 0.8, 4), 'node')],
        leg=lambda x, s: [cube('node', (x, 4.4, 0), (3.3, 0.8, 3.3), 'node')])


def cactus_skeleton():
    mats = {'bark': skin('#1f4a1e', '#417a30', '#7cac50'), 'thorn': material('flat', ramp('#b8b48c', '#f0ecc8')),
            'bloom': skin('#a8306a', '#ee6ca4', '#ffc6de'), 'bone': material('bone', ramp('#8a744c', '#d2bc8c', '#f4e6c0')),
            'wood': material('wood', ramp('#5a3c18', '#987038', '#cca460')), 'eyes': eyes('#a83c08', '#ff8c34')}

    def thorns(points, size=(0.5, 0.5, 1.4)):
        return [cube('thorn', at, size, 'thorn') for at in points]

    return skeleton('cactus_skeleton', mats, head=[
        cube('cactus', (0, 32.4, 0.2), (9, 2.6, 9), 'bark'), cube('cactus_back', (0, 28.8, 4.2), (8.6, 6.6, 1.6), 'bark'),
        cube('bloom', (1.6, 34.6, -0.4), (4, 2, 4), 'bloom'), cube('pistil', (1.6, 36, -0.4), (2, 1.2, 2), 'thorn'),
        *thorns([(x, h, 5.6) for x, h in ((-2.6, 30.6), (0, 28.4), (2.8, 30), (-2.4, 27))]),
        *thorns([(-3, 32.6, -4.8), (0, 32.2, -4.8), (3, 32.8, -4.8)])],
        body=[
        cube('cactus', (0, 18.4, 3.2), (8, 11, 2.6), 'bark'), cube('cactus_side', (4, 18.2, 1.2), (1.4, 9, 4), 'bark'),
        cube('cactus_side', (-4, 18.2, 1.2), (1.4, 9, 4), 'bark'),
        cube('branch', (-5.4, 25, 4), (2.6, 2.4, 2.6), 'bark'), cube('branch', (-6.2, 28.6, 4), (2.6, 6, 2.6), 'bark'),
        cube('bloom', (-6.2, 32, 4), (2, 1.2, 2), 'bloom'),
        *thorns([(x, h, 5) for x, h in ((-2.4, 22), (1, 20.4), (2.8, 22.6), (-1.6, 17.4), (2.2, 16.2), (0, 14.4))]),
        *thorns([(s * 5, h, 1.2) for s in (1, -1) for h in (20.6, 16.4)], (1.4, 0.5, 0.5))],
        arm=lambda x, s: [cube('pad', (x + 0.4 * s, 23, 0), (4.4, 3.2, 4.6), 'bark'),
                          *thorns([(x + 3.2 * s, 23.4, 0), (x + 1.8 * s, 15.6, 0)], (1.6, 0.5, 0.5))],
        leg=lambda x, s: thorns([(x + 1.8 * s, 4.6, 0)], (1.4, 0.5, 0.5)))


def dripstone_skeleton():
    mats = {'bark': skin('#463630', '#7d6558', '#ab9182'), 'pale': skin('#6a5448', '#a58b7b', '#d2bcac'),
            'wood': skin('#3a2c26', '#68544a', '#927a6c'), 'eyes': eyes('#0c5a8a', '#4cc4ff')}

    def hang(x, top, z, length, width):
        """Estalactita: la púa de spike(), hacia abajo."""
        return [cube('hang', (x, top - length * 0.31, z), (width, length * 0.62, width), 'pale'),
                cube('hang_tip', (x, top - length * 0.78, z), (width * 0.55, length * 0.45, width * 0.55), 'pale')]

    return skeleton('dripstone_skeleton', mats, head=[
        cube('rock', (0, 32.2, 0.2), (9, 2.2, 8.8), 'bark'), cube('rock_back', (0, 29, 4.2), (8.2, 5.6, 1.4), 'bark'),
        *spike('drip', (0, 32.8, 0.4), 10, 3.2, 'pale'), *spike('drip', (2.8, 32.8, 1), 6.4, 2.4, 'pale', 'z', -10),
        *spike('drip', (-2.8, 32.8, 0.8), 7.4, 2.4, 'pale', 'z', 10), *spike('drip', (0.6, 32.8, 3), 5.4, 2, 'pale')],
        body=[
        cube('slab', (0, 19.4, 3), (8.4, 8.4, 2.6), 'bark'), cube('slab', (0, 23.8, 1.6), (9.8, 2, 5), 'bark'),
        *[q for x, h, l in ((-2.6, 22.6, 6), (0.2, 20.6, 7.4), (2.8, 22.2, 5.4)) for q in spike('drip', (x, h, 4), l, 2, 'pale', 'x', 48)],
        *[q for x, l in ((-2.4, 4), (0, 5.4), (2.4, 3.6)) for q in hang(x, 12.4, 1.2, l, 1.6)]],
        arm=lambda x, s: [*spike('drip', (x + 0.4 * s, 23, 0), 6, 2.4, 'pale', 'z', -26 * s), *hang(x, 13.4, 0.8, 3.6, 1.4)],
        leg=lambda x, s: spike('drip', (x, 5.4, -1.2), 3.4, 1.4, 'pale', 'x', -24))


def ice_skeleton():
    mats = {'bark': material('crystal', ramp('#3f78bc', '#86bcf0', '#e6f6ff')), 'frost': skin('#b4cfe4', '#e2f0fa', '#ffffff'),
            'bone': material('bone', ramp('#6c8298', '#b8cbdc', '#f0f8ff')), 'wood': skin('#4a82b8', '#8cc0ea', '#daf0ff'),
            'eyes': eyes('#2858e0', '#78b4ff', glow=12)}
    crown = ((0, -2.6, 8.6, 2.2, None, 0), (3, -1.4, 6.8, 2, 'z', -14), (-3, -1.4, 7.4, 2, 'z', 14),
             (2.4, 3, 9.6, 2.2, 'z', -8), (-2.4, 3, 8.6, 2.2, 'z', 8), (0, 3.4, 11.4, 2.4, None, 0))
    return skeleton('ice_skeleton', mats, head=[
        cube('frost', (0, 32, 0.2), (8.8, 1.6, 8.6), 'frost'),
        *[q for x, z, h, w, axis, a in crown for q in spike('crown', (x, 32.4, z), h, w, 'bark', axis, a)]],
        body=[
        cube('mantle', (0, 23.8, 0.6), (10, 2, 5.8), 'frost'), cube('plate', (0, 18.6, 2.8), (7, 9, 1.8), 'bark'),
        *[q for x, h, l in ((-2.6, 21, 7), (0, 19, 8.6), (2.6, 21.4, 6.4)) for q in spike('shard', (x, h, 3.4), l, 1.9, 'bark', 'x', 44)],
        cube('core', (0, 19.4, -0.4), (2.4, 2.8, 2.4), 'eyes'),
        *[cube('icicle', (x, 10.8, 0), (1.1, 2.8, 1.1), 'bark') for x in (-2, 0.4, 2.4)]],
        arm=lambda x, s: [*spike('shard', (x + 0.6 * s, 23, 0), 6.4, 2.2, 'bark', 'z', -34 * s), cube('frost', (x, 17.8, 0), (3.2, 1, 3.2), 'frost')],
        leg=lambda x, s: [cube('frost', (x, 1.6, -0.4), (3.2, 1.4, 4.2), 'frost')])


def mangrove_skeleton():
    mats = {'bark': skin('#38261c', '#634632', '#8e6a50'), 'red': skin('#4c1c16', '#7c3428', '#a85844'), 'mud': skin('#2a2422', '#463d3a', '#665b56'),
            'leaf': skin('#3a5a1c', '#658c30', '#9cbc58'), 'bone': material('bone', ramp('#5c6040', '#a2a678', '#d8dcb0')),
            'eyes': eyes('#5a7a08', '#b4f02c')}
    return skeleton('mangrove_skeleton', mats, head=[
        cube('canopy', (0, 33, 0.4), (10.4, 3.2, 10), 'leaf'), cube('canopy', (1.2, 35.4, 0.8), (6.6, 2, 6.4), 'leaf'),
        cube('root', (4.2, 28.4, 1.4), (1.2, 8, 1.2), 'bark'), cube('root', (-4.2, 27.8, 2.2), (1.2, 9, 1.2), 'bark'),
        cube('propagule', (3.2, 29.8, -4.6), (0.9, 4.4, 0.9), 'leaf'), cube('propagule', (-3.4, 30.4, 4.6), (0.9, 4, 0.9), 'leaf')],
        body=[
        cube('trunk', (0, 19, 2.8), (6.4, 9, 2.2), 'red'), cube('moss', (0, 23.8, 0.8), (9, 1.6, 5.4), 'leaf'),
        cube('root', (2.8, 15, 4.2), (1.5, 14, 1.5), 'bark', axis='z', angle=14), cube('root', (-2.8, 15, 4.2), (1.5, 14, 1.5), 'bark', axis='z', angle=-14),
        cube('root', (0, 14, 5.4), (1.6, 13, 1.6), 'bark', axis='x', angle=-16), cube('mud', (0, 12.8, 0.4), (7.4, 2.4, 4.2), 'mud')],
        arm=lambda x, s: [cube('root', (x, 19.2, 0), (2.7, 1, 2.7), 'bark'), cube('tendril', (x + 1.3 * s, 11.6, 0.6), (0.9, 4.4, 0.9), 'bark')],
        leg=lambda x, s: [cube('mud', (x, 1.6, -0.4), (3.6, 2.6, 4.6), 'mud'), cube('root', (x + 1.7 * s, 4, 0.6), (1.1, 6.6, 1.1), 'bark', axis='z', angle=14 * s)])


def pale_skeleton():
    mats = {'bark': skin('#3f3a38', '#6c6562', '#9c9490'), 'leaf': skin('#6c766c', '#9ea89e', '#ced6cc'), 'moss': skin('#7d867c', '#b0b8ae', '#dce2da'),
            'bone': material('bone', ramp('#8c8a84', '#d4d2cc', '#fafaf6')), 'wood': skin('#8d8782', '#cdc6c0', '#f4f0ec'),
            'eyes': eyes('#c04c04', '#ff9a2c', glow=13), 'resin': eyes('#b83c04', '#ff7c1c', glow=8)}

    def strand(x, top, z, length, size):
        return cube('strand', (x, top - length / 2, z), (size[0], length, size[1]), 'moss')

    return skeleton('pale_skeleton', mats, head=[
        cube('canopy', (0, 32.8, 0.4), (10.2, 2.8, 10), 'leaf'), cube('canopy', (-1, 34.8, 0.8), (6.8, 1.8, 6.4), 'leaf'),
        *[strand(x, 32, z, l, (0.8, 1.6)) for x, z, l in ((4.7, -2, 6), (4.7, 2, 9), (-4.7, -1.4, 8), (-4.7, 2.6, 6))],
        strand(2, 32, 5, 11, (1.6, 0.8)), strand(-2, 32, 5, 8, (1.6, 0.8)),
        *spike('horn', (2.8, 33.4, -1), 6, 1.3, 'bark', 'z', -28), *spike('horn', (-2.8, 33.4, -1), 7, 1.3, 'bark', 'z', 28)],
        body=[
        cube('trunk', (0, 18.6, 2.8), (7.6, 10, 2), 'bark'), cube('heart', (0, 19.4, -0.6), (2.6, 3, 2.4), 'resin'),
        cube('resin', (2, 21, 4), (1.8, 3, 0.8), 'resin'), cube('mantle', (0, 23.8, 0.6), (10, 1.6, 5.6), 'moss'),
        *[strand(x, 23, z, l, (1.4, 0.8)) for x, z, l in ((-3.6, 4, 9), (-1, 4.2, 12), (3, 4.2, 7), (-3.8, -2.2, 6), (3.6, -2.2, 8))]],
        arm=lambda x, s: [strand(x + 1.4 * s, 21.6, 0, 6.4, (0.8, 1.4)), strand(x, 13.8, 1.5, 4, (1.2, 0.7))],
        leg=lambda x, s: [strand(x + 0.8 * s, 9.6, -1.5, 4.4, (1.1, 0.7))])


def cherry_skeleton():
    mats = {'bark': skin('#26161e', '#452b38', '#6c4a5a'), 'petal': skin('#b8608c', '#eea4c8', '#ffe0ee'), 'bloom': skin('#d484ac', '#fbc8de', '#ffffff'),
            'wood': material('wood', ramp('#8a4c50', '#cf9092', '#f0c4c0')), 'eyes': eyes('#a81464', '#ff64b4')}
    return skeleton('cherry_skeleton', mats, head=[
        *spike('branch', (2.4, 31.6, 0.6), 7, 1.4, 'bark', 'z', -30), *spike('branch', (-2.4, 31.6, 1), 6, 1.3, 'bark', 'z', 34),
        cube('blossom', (0, 33.2, 0.6), (9.6, 3, 9.2), 'petal'), cube('blossom', (5, 36.2, 0.8), (6, 4, 6), 'petal'),
        cube('blossom', (-4.8, 35.8, 1.2), (5.4, 3.8, 5.4), 'petal'), cube('bud', (4.2, 38.6, -0.6), (3, 1.4, 3), 'bloom'),
        cube('bud', (-3.8, 38, 2), (3, 1.2, 3), 'bloom'), cube('bud', (0.6, 35.2, -2.8), (2.8, 1.4, 2.8), 'bloom'),
        cube('petal', (4.4, 29.6, 2.6), (1, 4, 3), 'petal')],
        body=[
        cube('trunk', (0, 18.4, 2.8), (7.4, 10, 1.8), 'bark'), cube('sash', (0, 13, 0.2), (7.4, 1.8, 4.4), 'petal'),
        cube('sash_tail', (2.4, 10, -2), (1.6, 4.6, 0.6), 'petal'), cube('mantle', (0, 23.8, 0.8), (9.6, 1.8, 5.6), 'petal'),
        cube('bud', (-2.8, 25, -0.8), (2.4, 1.4, 2.4), 'bloom'), cube('bud', (2, 20.6, 4), (2.4, 2.4, 1), 'bloom'),
        cube('bud', (-1.8, 16.8, 4), (2, 2, 0.9), 'petal')],
        arm=lambda x, s: [cube('blossom', (x + 0.5 * s, 24, 0), (4.6, 1.8, 4.6), 'petal'), cube('petal', (x, 13, 0), (3.3, 1, 3.3), 'petal')],
        leg=lambda x, s: [cube('petal', (x, 7, 0), (3.2, 1, 3.2), 'petal')])


def fossil_skeleton():
    mats = {'bone': material('bone', ramp('#6c6450', '#b4aa8c', '#e6dec2')), 'bark': material('bone', ramp('#544c3c', '#93896c', '#c8be9e')),
            'soul': skin('#2c211a', '#4c3a2e', '#6c5646'), 'wood': material('bone', ramp('#5c543f', '#a0967a', '#d8ceb0')),
            'eyes': eyes('#0a7a8a', '#34f0f4', glow=13)}
    ribs = [part for h, reach in ((22.6, 7.4), (19.4, 7), (16.2, 6)) for part in (
        *twin(cube('great_rib', (reach / 2 + 0.6, h, 1.6), (reach - 0.6, 1.5, 1.5), 'bark')),
        *twin(cube('great_rib_side', (reach, h - 0.5, -0.8), (1.4, 1.5, 5.4), 'bark')),
        *twin(cube('great_rib_tip', (reach - 1.4, h - 1.2, -3.6), (2.8, 1.2, 1.2), 'bone')))]
    return skeleton('fossil_skeleton', mats, head=[
        cube('crest', (0, 32.4, 0.4), (6.4, 1.8, 8), 'bark'), cube('snout', (0, 26.4, -4.6), (4.6, 2.6, 2.4), 'bone'),
        *twin(cube('horn', (5, 30.6, 0.6), (3, 2, 2), 'bark')), *twin(cube('horn_up', (6.8, 32.6, 0), (1.8, 4, 1.8), 'bark')),
        *twin(cube('horn_tip', (7, 35.4, -0.8), (1.2, 2.4, 1.2), 'bone')), cube('soul', (0, 29.6, 4), (6, 3, 1), 'soul')],
        body=[
        *ribs, cube('heart', (0, 19, -0.4), (2, 2.6, 2), 'eyes'),
        *[cube('vertebra', (0, h, 3), (2.6, 1.8, 2.4), 'bark') for h in (22.6, 19.6, 16.6, 13.6)], cube('soul', (0, 23.8, 1), (7, 1.4, 4.4), 'soul')],
        arm=lambda x, s: [cube('soul', (x, 18.4, 0), (2.5, 1.8, 2.5), 'soul')],
        leg=lambda x, s: [cube('soul', (x, 1.4, -0.5), (3.2, 1.6, 4.2), 'soul')])


# ============ Arañas ============

def rock_spider():
    mats = {'shell': skin('#4b4b4d', '#78787a', '#a6a6a6'), 'dark': skin('#2a2a2d', '#454549', '#68686c'),
            'joint': skin('#544f4c', '#857d78', '#b0a8a2', cell=1), 'eyes': eyes('#b03c08', '#ff9a2c', glow=12)}
    return spider('rock_spider', mats, head=[cube('crest', (-0.8, 11, -4), (4.4, 1.8, 4), 'joint')], abdomen=[
        cube('rock', (0, 8, 8.4), (10.4, 8.6, 10.6), 'shell'), cube('rock_top', (-0.8, 12.6, 8), (7.6, 2, 7.6), 'shell'),
        cube('gravel', (2.6, 12.6, 10.4), (4, 2.6, 4), 'joint'), cube('gravel', (-4.6, 9.6, 9.6), (2.4, 4.4, 5), 'joint'),
        cube('rock_side', (5, 7.4, 7), (2, 5, 6), 'dark'), cube('rock_back', (0.6, 8.4, 13.6), (6, 5, 2), 'dark'),
        cube('pebble', (-2.4, 14, 6.4), (2.4, 1.6, 2.4), 'joint')])


def flower_spider():
    mats = {'shell': skin('#2f5a1c', '#578a34', '#8fbc5c'), 'dark': skin('#23401a', '#3c6428', '#5f8a40'), 'joint': skin('#4a7a24', '#7cb040', '#b4dc78'),
            'pink': skin('#b8487c', '#f08cb8', '#ffd4e6'), 'blue': skin('#3a50b0', '#7090ee', '#c0d0ff'), 'white': skin('#b8b8c4', '#ececf4', '#ffffff'),
            'core': skin('#a87408', '#f4c430', '#fff0a0'), 'eyes': eyes('#7a1ca0', '#d470ff')}

    def bloom(x, y, z, mat, r=2.2):
        """Flor de cuatro pétalos mirando arriba."""
        return [*[cube('petal', (x + dx * r * 0.8, y, z + dz * r * 0.8), (r, 0.9, r), mat) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))],
                cube('core', (x, y + 0.5, z), (r * 0.8, 0.9, r * 0.8), 'core')]

    return spider('flower_spider', mats, head=[*bloom(0, 11.4, -4.4, 'pink', 2), cube('leaf', (3.4, 10.6, -3), (3, 0.8, 2), 'joint')], abdomen=[
        cube('mound', (0, 8, 8.4), (10, 8, 10), 'shell'), cube('mound_top', (0, 12.4, 8.4), (7.4, 1.6, 7.4), 'joint'),
        *bloom(-2, 14, 6.6, 'white', 2.6), *bloom(2.4, 14, 9.6, 'pink', 2.6), *bloom(-2.4, 13.8, 11.4, 'blue', 2),
        *[part for x, z, mat in ((4.4, 6, 'blue'), (-5, 9.4, 'pink')) for part in (
            cube('stem', (x, 13.4, z), (0.8, 4, 0.8), 'joint'), cube('tulip', (x, 16.4, z), (2.2, 2.6, 2.2), mat))],
        cube('leaf', (5.4, 9, 10), (1, 3.4, 4), 'joint'), cube('leaf', (-5.4, 8.4, 5.6), (1, 3, 3.6), 'joint'), cube('tail', (0, 8, 13.8), (5, 4.4, 1.6), 'dark')])


def savanna_spider():
    mats = {'shell': skin('#6e4226', '#a56c42', '#cf9a6c'), 'dark': skin('#4a2c1a', '#744a2e', '#9a6c48'), 'joint': skin('#84542e', '#bc8550', '#e2b480'),
            'grass': material('fur', ramp('#8a7024', '#c8ac4c', '#ecd98c')), 'eyes': eyes('#8a1c04', '#ff6a20')}
    towers = ((0, 8.4, 11, 5), (2.8, 5.6, 7.4, 3.6), (-3, 10.6, 8, 3.8), (-2.4, 5, 5.6, 3), (2.8, 11.4, 5, 3))
    return spider('savanna_spider', mats, head=[cube('crust', (0.6, 11, -4.4), (5, 1.6, 4.4), 'joint'), *spike('spire', (-1.6, 10.8, -3.6), 4, 1.8, 'shell')],
                  abdomen=[
        cube('mound', (0, 7.8, 8.4), (10.6, 8, 10.6), 'shell'), cube('mound_low', (0, 5.4, 8.4), (11.6, 3, 11.6), 'dark'),
        *[q for x, z, h, w in towers for q in spike('spire', (x, 11, z), h, w, 'shell')],
        *[cube('hole', (x, h, z), (1.4, 1.6, 0.6), 'dark') for x, h, z in ((1, 15, 5.9), (-2.6, 14, 8.6), (3, 13.4, 3.7))],
        *[cube('grass', (x, 12.6, z), (0.8, 5, 0.8), 'grass', axis='z', angle=a) for x, z, a in ((4.6, 8.6, -16), (5, 10, -30), (-5, 7, 22), (-4.6, 5.6, 12), (0.6, 13, 0))]])


def abyssal_spider():
    mats = {'shell': skin('#26262c', '#42424b', '#62626e'), 'dark': skin('#151519', '#29292f', '#404049'), 'joint': skin('#34343c', '#56565f', '#7c7c88'),
            'red': material('gem', ramp('#7a0404', '#f01c10', '#ff9a84'), glow=11), 'eyes': eyes('#a00404', '#ff2c1c', glow=14)}
    return spider('abyssal_spider', mats, head=[
        *spike('horn', (2.4, 10, -5), 5, 1.6, 'joint', 'x', -34), *spike('horn', (-2.4, 10, -5), 5, 1.6, 'joint', 'x', -34), cube('vein', (0, 10.8, -6.6), (2, 0.9, 3), 'red')],
                  abdomen=[
        cube('rock', (0, 8, 8.6), (10.6, 8.4, 11), 'shell'), cube('rock_top', (0.6, 12.6, 8), (7.6, 1.8, 8), 'joint'),
        *[cube('vein', at, size, 'red') for at, size in (((2, 13.6, 6.4), (2, 1, 2.4)), ((-1.8, 13.6, 10), (2.6, 1, 1.6)), ((5.4, 8.6, 6.6), (0.8, 2.4, 2)),
                                                         ((5.4, 6.6, 10.8), (0.8, 1.6, 2.6)), ((-5.4, 9.4, 9), (0.8, 2, 3)), ((-5.4, 6.2, 5.6), (0.8, 1.8, 1.8)), ((1, 9, 14.2), (3, 2.4, 0.8)))],
        *[q for x, z, h in ((0, 5.4, 6), (-2.8, 7.6, 5), (3, 9.6, 5.6), (0, 12, 4.4)) for q in spike('spine', (x, 12.6, z), h, 1.8, 'joint', 'x', 22)]],
                  thorax=[cube('vein', (0, 10.1, 1), (1.4, 0.8, 4), 'red')])


def mimic_spider():
    mats = {'shell': material('wood', ramp('#5a3c18', '#9a6c30', '#c8964e')), 'dark': material('wood', ramp('#2c1c0c', '#4c3418', '#6c4c28')),
            'joint': material('metal', ramp('#4a4a50', '#8c8c94', '#d8d8de')), 'iron': material('metal', ramp('#5a5a60', '#a8a8b0', '#f0f0f6')),
            'gold': material('metal', ramp('#8a5a10', '#f0b83c', '#fff4b8')), 'gum': skin('#5a1020', '#a82c44', '#e06c80'),
            'tooth': material('bone', ramp('#a89c7c', '#e6dec0', '#ffffff')), 'eyes': eyes('#8a6a00', '#ffd43c', glow=13)}
    # La tapa es un hueso aparte: se abre al morder.
    lid = Bone('lid', (0, 11, 14.4), [
        cube('lid', (0, 13, 8.4), (12, 4, 12), 'shell'), cube('lid_rim', (0, 11.4, 8.4), (12.6, 1.2, 12.6), 'dark'),
        *[cube('lid_band', (x, 13.1, 8.4), (1.4, 4.4, 12.5), 'iron') for x in (-4.4, 4.4)], cube('latch', (0, 11.4, 1.9), (2.2, 3.2, 1.2), 'gold'),
        *[cube('tooth', (x, 10.2, 2.7), (1, 1.6, 0.8), 'tooth') for x in (-4, -2, 2, 4)]])
    return spider('mimic_spider', mats, head=[
        cube('plate', (0, 10.8, -5.6), (4.4, 1, 5), 'iron'), *[cube('tooth', (x, 2.8, -8.9), (0.9, 2, 0.8), 'tooth') for x in (-0.8, 0.8)]],
                  abdomen=[
        cube('box', (0, 6.8, 8.4), (12, 7.6, 12), 'shell'), cube('box_rim', (0, 3.4, 8.4), (12.6, 1.4, 12.6), 'dark'),
        *[cube('band', (x, 6.8, 8.4), (1.4, 8, 12.5), 'iron') for x in (-4.4, 4.4)], cube('gum', (0, 10.5, 8.4), (10.6, 0.8, 10.6), 'gum'),
        *[cube('tooth', (x, 11, 3.2), (1, 1.6, 0.8), 'tooth') for x in (-3, -1, 1, 3)], cube('coin', (1.6, 11.2, 8), (3.6, 0.9, 3.6), 'gold'),
        cube('coin', (-2.4, 11.1, 10), (2.6, 0.8, 2.6), 'gold')],
                  moving=[lid], bite={'lid': {'rot': [(0, (0, 0, 0)), (0.12, (-52, 0, 0)), (0.28, (4, 0, 0)), (0.45, (0, 0, 0))]}})


# ============ Ahogados, bruja y endermans ============

def coral_drowned():
    mats = {'hide': skin('#1c5a5c', '#38908c', '#78c4b8'), 'rag': material('cloth', ramp('#22384e', '#3e5c78', '#6c8ca8')),
            'brain': skin('#a83c74', '#e070a4', '#ffb0d0'), 'tube': skin('#1c30a0', '#3c5ce0', '#8ca4ff'), 'fire': skin('#8a1420', '#d8303c', '#ff7c78'),
            'horn': skin('#a88c10', '#ecd034', '#fff694'), 'shell': material('bone', ramp('#a88a78', '#ecd4c4', '#ffffff')), 'eyes': eyes('#0c8a8a', '#4cfff0', glow=13)}
    return zombie('coral_drowned', mats, head=[
        cube('brain', (0, 32.8, 0.4), (9.6, 3.6, 9.2), 'brain'), cube('brain', (0, 35, 0.4), (6.6, 1.6, 6.4), 'brain'),
        *[q for x, z, h, a in ((3.2, -1.6, 7, -16), (4, 1.6, 5.6, -30)) for q in spike('fire', (x, 33.4, z), h, 1.6, 'fire', 'z', a)],
        *[part for x, z, h in ((-3.2, -1, 6), (-4.2, 1.8, 4.6), (-2, 2.8, 7.4)) for part in (
            cube('tube', (x, 34 + h / 2, z), (1.9, h, 1.9), 'tube'), cube('tube_mouth', (x, 34.2 + h, z), (2.4, 0.8, 2.4), 'tube'))],
        cube('fin', (4.6, 28.4, 1), (1, 4.6, 4), 'fire'), cube('fin', (-4.6, 28.4, 1), (1, 4.6, 4), 'fire')],
        body=[
        cube('reef', (0, 19.6, 3.8), (9, 8.6, 4), 'brain'), cube('horn', (3, 23.4, 4.4), (1.8, 7, 1.8), 'horn'), cube('horn', (4.6, 24.8, 4.4), (2.4, 1.6, 1.6), 'horn'),
        cube('horn', (-2.4, 23, 5), (1.6, 5.4, 1.6), 'horn'), cube('shell', (-1.8, 20.8, -2.8), (3.2, 2.8, 1), 'shell'), cube('tube', (0.4, 17, 6), (2, 3, 1.4), 'tube'),
        cube('weed', (2.6, 19, -2.6), (1, 7, 0.7), 'hide')],
        arm=lambda x, s: [cube('reef', (x + 0.5 * s, 23.2, 0), (5.2, 3.2, 5.2), 'horn' if s > 0 else 'tube'), cube('fan', (x + 2.2 * s, 17, 0), (0.8, 5, 4), 'fire'),
                          cube('cuff', (x, 14, 0), (4.2, 1.8, 4.2), 'brain')],
        leg=lambda x, s: [cube('barnacle', (x + 1.6 * s, 6, -1.4), (1.8, 1.8, 1.8), 'shell'), cube('fin', (x, 1.2, -3.6), (4.6, 1, 2.6), 'fire')])


def kelp_drowned():
    mats = {'hide': skin('#2c4a44', '#4c766a', '#86a896'), 'rag': material('cloth', ramp('#2a2c24', '#4a4c3a', '#70725a')),
            'kelp': skin('#2a4a12', '#4c7c22', '#8ab448'), 'tip': skin('#5a7c1c', '#94b83c', '#cfe484'), 'berry': material('orb', ramp('#1c8a78', '#5cf0d0', '#e8fff8'), glow=11),
            'eyes': eyes('#0c6a9a', '#48c8ff', glow=13)}

    def frond(x, top, z, length, turn=0):
        """Tira de alga: cinta con hojas a los lados."""
        wide, deep = ((1.2, 0.8), (0.8, 1.2))[turn]
        out = [cube('frond', (x, top - length / 2, z), (wide, length, deep), 'kelp')]
        for i in range(int(length // 2.6)):
            d = (1 if i % 2 else -1) * 1.2
            out.append(cube('blade', (x + (0 if turn else d), top - 1.6 - 2.6 * i, z + (d if turn else 0)), (0.6 if turn else 2, 1.1, 2 if turn else 0.6), 'tip' if i % 2 else 'kelp'))
        return out

    return zombie('kelp_drowned', mats, head=[
        cube('mat', (0, 32.4, 0.2), (9.4, 2, 9.2), 'kelp'), *spike('shoot', (1.6, 33, 0), 8, 1.4, 'tip', 'z', -10), *spike('shoot', (-1.8, 33, 1), 10, 1.4, 'kelp', 'z', 12),
        *spike('shoot', (0, 33, 2.4), 7, 1.2, 'tip', 'x', 20), *frond(4.6, 32, -1.6, 11, 1), *frond(4.6, 32, 2.6, 14, 1), *frond(-4.6, 32, -0.6, 13, 1), *frond(-4.6, 32, 3, 9, 1),
        *frond(2, 32, 4.7, 15), *frond(-2, 32, 4.7, 12), *frond(-3, 32, -4.6, 5)],
        body=[
        cube('mantle', (0, 23.6, 0), (9.6, 1.8, 5.8), 'kelp'), *frond(2.6, 23, -2.7, 10), *frond(-1.4, 23, -2.7, 7), *frond(0, 22, 2.8, 14), *frond(3, 22, 2.8, 10),
        cube('lamp', (-2.8, 16.4, -3), (1.8, 1.8, 1.4), 'berry'), cube('lamp', (3, 14.4, 3.4), (1.8, 1.8, 1.4), 'berry')],
        arm=lambda x, s: [*frond(x + 2.1 * s, 22, 0, 9, 1), cube('wrap', (x, 14.8, 0), (4.1, 1.4, 4.1), 'kelp'), cube('wrap', (x, 18.4, 0), (4.1, 1.2, 4.1), 'tip')],
        leg=lambda x, s: [cube('wrap', (x, 7, 0), (4.3, 1.4, 4.3), 'kelp'), cube('fin', (x, 1, -3.4), (4.6, 1, 2.4), 'tip')])


def stump_witch():
    mats = {'skin': skin('#5a6040', '#8e966c', '#bcc29c'), 'bark': skin('#2e2014', '#54391f', '#7c5832'), 'ring': material('wood', ramp('#8a6434', '#c89c5c', '#ecd09a')),
            'robe': material('cloth', ramp('#1e2a18', '#384c2c', '#5c7648')), 'moss': skin('#35481a', '#5c7430', '#8ba64c'), 'cap': skin('#7a1410', '#c83428', '#f47460'),
            'stalk': skin('#a89a7c', '#e0d6bc', '#fffaf0'), 'dark': DARK, 'eyes': eyes('#5a1c9a', '#b864ff', glow=11), 'brew': material('orb', ramp('#2c7a0c', '#84f03c', '#f0ffd0'), glow=12)}

    def shroom(x, y, z, r):
        return [cube('stalk', (x, y + r * 0.5, z), (r * 0.5, r, r * 0.5), 'stalk'), cube('cap', (x, y + r * 1.15, z), (r * 1.6, r * 0.6, r * 1.6), 'cap')]

    head = [cube('skull', (0, 28, 0), (8, 8, 8), 'skin'), cube('nose', (0, 25.8, -4.9), (2, 4.4, 2), 'skin'), cube('wart', (0.8, 24.4, -6), (0.9, 0.9, 0.5), 'moss'),
            *twin(cube('eye', (2, 28.4, -4.1), (1.8, 1.4, 0.5), 'eyes')), cube('brow', (0, 29.8, -4.2), (7, 1, 0.8), 'dark'),
            *[cube('hair', (x, 26.4, z), (1, 8, 2.4), 'moss') for x, z in ((4.3, 1.6), (-4.3, 1.6), (4.3, -1.6), (-4.3, -1.6))], cube('hair', (0, 26, 4.3), (7.6, 9, 1), 'moss'),
            cube('roots', (0, 32.2, 0), (12.6, 1.6, 12.6), 'bark'), *[cube('root', (x, 31.8, z), (3, 1.6, 3), 'bark') for x, z in ((6.4, -4), (-6.4, 3), (3, 6.4), (-4, -6.4))],
            cube('stump', (0, 36, 0), (9, 6.4, 9), 'bark'), cube('rings', (0, 39.4, 0), (8, 0.8, 8), 'ring'), cube('ring_core', (0, 39.9, 0), (3.4, 0.5, 3.4), 'bark'),
            *shroom(4.8, 34, -3.4, 2.6), *shroom(-5, 35.4, 1.4, 2.2), *shroom(1.8, 39.6, 2, 2.4)]
    body = [cube('torso', (0, 18, 0), (8, 12, 5.6), 'robe'), cube('robe', (0, 8.6, 0), (9, 9.4, 6.8), 'robe'), cube('hem', (0, 3.2, 0), (9.8, 2.6, 7.6), 'bark'),
            cube('belt', (0, 13.4, 0), (8.6, 1.6, 6.2), 'bark'), cube('flask', (2.6, 11.6, -3.9), (2, 2.8, 1.6), 'brew'), cube('shawl', (0, 22.8, 0), (10, 2.8, 6.8), 'moss'),
            *shroom(-3.4, 24, 2, 2)]
    arm = lambda x: [cube('sleeve', (x, 18.6, 0), (3.8, 9, 3.8), 'robe'), cube('cuff', (x, 14, 0), (4.4, 1.6, 4.4), 'bark'), cube('hand', (x, 12.2, 0), (2.6, 2.4, 2.6), 'skin')]
    rest = {'arm_r': (-48, 18, 0), 'arm_l': (-48, -18, 0)}
    return ambusher('stump_witch', biped(head, body, arm(5.8), arm(-5.8), lambda x: [cube('foot', (x, 1, -0.8), (3.4, 2, 5), 'dark')]), mats, (0.6, 1.95), pose=rest,
                    idle=(3.2, {'h_head': {'rot': wave(3.2, (2, 0, 3))}, 'body': {'pos': wave(3.2, (0, 0.2, 0))}}),
                    walk=(1.0, {'leg_r': {'rot': wave(1.0, (18, 0, 0))}, 'leg_l': {'rot': wave(1.0, (18, 0, 0), phase=0.5)}, 'body': {'rot': wave(1.0, (0, 0, 3))}}),
                    attack=(0.6, {'arm_r': {'rot': [(0, rest['arm_r']), (0.18, (-165, 0, 0)), (0.32, (-60, 0, 0)), (0.6, rest['arm_r'])]},
                                  'body': {'rot': [(0, (0, 0, 0)), (0.18, (-8, 0, 0)), (0.32, (10, 0, 0)), (0.6, (0, 0, 0))]}}))


def enderman(name, mats, head=(), body=(), arm=None, leg=None):
    """Materiales: flesh, trim y eyes. La cabeza tapa los ojos del enderman vanilla, que también brillan invisibles."""
    skull = [cube('skull', (0, 43.1, 0), (9, 10.6, 9), 'flesh'), *twin(cube('eye', (2.4, 42.2, -4.7), (3, 1.2, 0.5), 'eyes')),
             cube('mouth', (0, 39, -4.7), (4.4, 0.8, 0.4), 'trim')]
    trunk = [cube('torso', (0, 32, 0), (7.6, 12, 4.2), 'flesh'), cube('hips', (0, 26.4, 0), (7, 2.4, 4.4), 'trim')]

    def arms(x):
        return [cube('arm', (x, 22.6, 0), (2.4, 29.6, 2.4), 'flesh'), cube('hand', (x, 8, 0), (3, 3, 3), 'trim'), *(arm(x, side(x)) if arm else ())]

    def legs(x):
        return [cube('leg', (x, 13, 0), (2.6, 26, 2.6), 'flesh'), cube('foot', (x, 1, -0.6), (3.4, 2, 4), 'trim'), *(leg(x, side(x)) if leg else ())]

    bones = [Bone('body', (0, 26, 0), [*trunk, *body], [
                Bone('h_head', (0, 38, 0), [*skull, *head]), Bone('arm_r', (5, 36.6, 0), arms(5)), Bone('arm_l', (-5, 36.6, 0), arms(-5)),
                Bone('tag_name', (0, 54, 0))]),
             Bone('leg_r', (2.1, 26, 0), legs(2.1)), Bone('leg_l', (-2.1, 26, 0), legs(-2.1))]
    hit = [(0, (0, 0, 0)), (0.15, (-70, 0, 0)), (0.3, (-20, 0, 0)), (0.5, (0, 0, 0))]
    return ambusher(name, bones, mats, (0.6, 2.9),
                    idle=(3.4, {'h_head': {'rot': wave(3.4, (0, 0, 3))}, 'arm_r': {'rot': wave(3.4, (3, 0, 0))}, 'arm_l': {'rot': wave(3.4, (3, 0, 0), phase=0.5)}}),
                    walk=(1.2, {**stride(1.2, 24), 'arm_r': {'rot': wave(1.2, (14, 0, 0), phase=0.5)}, 'arm_l': {'rot': wave(1.2, (14, 0, 0))}}),
                    attack=(0.5, {'arm_r': {'rot': hit}, 'arm_l': {'rot': hit}}))


def chorus_enderman():
    mats = {'flesh': skin('#3c2440', '#63406a', '#8f6a96'), 'trim': skin('#261628', '#42294a', '#62446c'), 'flower': skin('#8a6a92', '#c8a8d0', '#f4e4f8'),
            'fruit': material('orb', ramp('#5a1c8a', '#b45cf0', '#f4d8ff'), glow=9), 'stone': skin('#a8a470', '#dcd8a4', '#f8f6d4'), 'eyes': eyes('#8a0cc8', '#e07cff', glow=14)}

    def bud(x, y, z, r):
        return [cube('bud', (x, y, z), (r, r, r), 'flower'), cube('heart', (x, y + r * 0.45, z), (r * 0.6, r * 0.4, r * 0.6), 'fruit')]

    return enderman('chorus_enderman', mats, head=[
        cube('stem', (0, 49, 0), (3.4, 4, 3.4), 'flesh'), *bud(0, 53, 0, 5.4), cube('branch', (3.6, 48.6, 0), (4, 2.4, 2.4), 'flesh'), *bud(6.6, 50.6, 0, 4),
        cube('branch', (-3.6, 48, 1), (4, 2.4, 2.4), 'flesh'), *bud(-6.4, 49.6, 1, 3.6)],
        body=[
        cube('node', (0, 36.8, 0), (9.4, 2.6, 5.6), 'trim'), cube('node', (0, 31, 0), (8.4, 1.8, 5), 'trim'), cube('branch', (2, 34, 3.6), (2.2, 2.2, 4), 'flesh'), *bud(2, 35.6, 6, 3.6),
        cube('branch', (-2, 29.4, 3.4), (2, 2, 3.4), 'flesh'), *bud(-2, 30.6, 5.6, 3), cube('crust', (0, 33, -2.4), (3.4, 4, 0.8), 'stone')],
        arm=lambda x, s: [*[cube('node', (x, h, 0), (3.4, 1.8, 3.4), 'trim') for h in (34, 25, 16)], cube('twig', (x + 1.8 * s, 28, 0), (2.4, 1.4, 1.4), 'flesh'), *bud(x + 3.4 * s, 29, 0, 2.4)],
        leg=lambda x, s: [*[cube('node', (x, h, 0), (3.6, 1.8, 3.6), 'trim') for h in (20, 12)], cube('crust', (x, 3.2, 0), (3.8, 2, 3.8), 'stone')])


def warped_enderman():
    mats = {'flesh': skin('#14403e', '#23706a', '#4aa89c'), 'trim': skin('#0c2828', '#1a4a48', '#2f6c68'), 'wart': skin('#0c5a58', '#189490', '#54cfc4'),
            'lamp': material('orb', ramp('#b8640c', '#ffb850', '#fff4d0'), glow=14), 'vine': skin('#0a6a5c', '#20b09a', '#84ecd8'), 'eyes': eyes('#c8500c', '#ffa03c', glow=14)}
    return enderman('warped_enderman', mats, head=[
        cube('gills', (0, 47.6, 0), (12, 1.2, 12), 'trim'), cube('cap', (0, 50, 0), (15, 4, 15), 'wart'), cube('cap', (0, 53, 0), (11, 2.4, 11), 'wart'), cube('cap', (0.6, 54.8, 0.4), (6.4, 1.6, 6.4), 'wart'),
        *[cube('lamp', at, size, 'lamp') for at, size in (((4, 49.6, -7.5), (3, 2.4, 0.8)), ((-7.5, 50.2, 2), (0.8, 2.4, 3)), ((-3.4, 54.4, -3.2), (2.6, 0.9, 2.6)), ((7.5, 49.4, 3.4), (0.8, 2, 2.6)))],
        *[cube('vine', (x, 47 - l / 2, z), (0.9, l, 0.9), 'vine') for x, z, l in ((6, -5, 7), (-6, -4.6, 10), (5.4, 5.6, 12), (-5.6, 5.4, 8))]],
        body=[
        cube('shelf', (0, 37, 0.6), (10, 2, 6.4), 'wart'), cube('shelf', (2.4, 33, 3), (5, 1.4, 3), 'wart'), cube('shelf', (-2.2, 29.8, 3), (4.4, 1.4, 2.6), 'wart'), cube('lamp', (0, 33, -2.3), (2.6, 3, 0.9), 'lamp'),
        cube('vine', (-3, 31, -2.5), (0.9, 9, 0.8), 'vine'), cube('vine', (3, 32, -2.5), (0.9, 6, 0.8), 'vine')],
        arm=lambda x, s: [cube('shelf', (x + 0.8 * s, 36.6, 0), (4.6, 1.8, 4.6), 'wart'), cube('vine', (x + 1.4 * s, 28, 0), (0.8, 12, 1), 'vine'), cube('vine', (x, 16, -1.4), (1, 7, 0.7), 'vine')],
        leg=lambda x, s: [cube('shelf', (x + 0.6 * s, 18, 0), (4.4, 1.4, 4.4), 'wart'), cube('moss', (x, 3.4, 0), (3.6, 2.6, 3.6), 'vine')])


MODELS = [make() for make in (
    moss_zombie, forest_zombie, dune_husk, badlands_zombie, snow_zombie, swamp_zombie, mushroom_zombie, hay_zombie,
    ore_zombie, jungle_zombie, birch_skeleton, spruce_skeleton, bamboo_skeleton, cactus_skeleton, dripstone_skeleton,
    ice_skeleton, mangrove_skeleton, pale_skeleton, cherry_skeleton, fossil_skeleton, rock_spider, flower_spider,
    savanna_spider, abyssal_spider, mimic_spider, coral_drowned, kelp_drowned, stump_witch, chorus_enderman,
    warped_enderman)]
