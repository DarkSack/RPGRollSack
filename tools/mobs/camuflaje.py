"""
Los modelos de las criaturas camufladas de RPGRoll-Mobs (FreeMinecraftModels). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/mobs/camuflaje.py --out build/camuflaje --targets fmm

y los .bbmodel van a mobs/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque.

Todas cuelgan de dos huesos: "frame" (la criatura) y "disguise" (aquello por lo que se hace pasar). FMM no mezcla
animaciones ni guarda la anterior, así que CADA animación dice a qué tamaño va el disfraz: casi nada, salvo en "hide",
donde es la criatura la que se queda en casi nada. idle, walk y death las lanza FMM; attack, hide y reveal, RPGRoll-Mobs.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from creepers import skin, spike, twin
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll camuflaje'

TINY, FULL = (0.01, 0.01, 0.01), (1, 1, 1)


def block(*stops, cell=1):
    """Textura de bloque: sin bisel, que es lo que delataría al disfraz."""
    return material('skin', ramp(*stops), cell=cell, flat=True)


def fixed(value, length):
    return [(0, value), (length, value)]


def ambusher(name, bones, disguise, mats, hitbox, idle, walk, attack, pose=None, middle=(0, 14, 0)):
    """
    idle, walk y attack: (segundos, pistas). pose: giros que el cuerpo lleva siempre, también al salir y al morir.
    middle: un punto dentro del cuerpo, donde el disfraz encogido no se ve.
    """
    pose = pose or {}

    def anim(length, loop, tracks, disguise_scale=None, smooth=True):
        full = {bone: {'rot': fixed(rot, length)} for bone, rot in pose.items()}
        for bone, track in tracks.items():
            full[bone] = {**full.get(bone, {}), **track}
        full['disguise'] = {'scale': disguise_scale or fixed(TINY, length)}
        return Anim(length, loop, full, smooth=smooth)

    root = Bone('root', (0, 0, 0), [], [Bone('frame', (0, 6, 0), [], bones), Bone('disguise', middle, disguise)])
    return Creature(f'rpgroll_{name}', [root], mats, hitbox=hitbox, density=1.0, anims={
        'idle': anim(idle[0], 'loop', idle[1]),
        'walk': anim(walk[0], 'loop', walk[1]),
        'attack': anim(attack[0], 'once', attack[1]),
        'hide': anim(1.0, 'loop', {'frame': {'scale': fixed(TINY, 1.0)}}, fixed(FULL, 1.0), smooth=False),
        # Primero crece el cuerpo dentro del disfraz y luego se cae el disfraz: nunca se ve la criatura vanilla.
        'reveal': anim(0.6, 'once', {'frame': {'scale': [(0, TINY), (0.25, (1.08, 1.08, 1.08)), (0.4, FULL), (0.6, FULL)]}},
                       [(0, FULL), (0.12, (1.06, 0.94, 1.06)), (0.3, FULL), (0.5, TINY), (0.6, TINY)], smooth=False),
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


# ============ Zombi de musgo ============

def moss_zombie():
    mats = {'hide': skin('#26331c', '#4d6338', '#7f9660'), 'rag': material('cloth', ramp('#2a2a22', '#4d4a38', '#757052')),
            'stone': skin('#4c4f4c', '#747874', '#9ba09a'), 'moss': skin('#35481a', '#5c7430', '#8ba64c'),
            'nail': material('bone', ramp('#4a4636', '#8b866a', '#c6c09c')), 'dark': material('flat', ramp('#0b0f08', '#1a2212')),
            'eyes': material('eye', ramp('#6a7a10', '#d8e650', '#fbffc8'), glow=9),
            'berry': material('orb', ramp('#b85c08', '#ffae34', '#fff0b0'), glow=12),
            'rock': block('#66686a', '#7a7c7c', '#8d8f8d'), 'mossy': block('#4e6226', '#5f7630', '#71893c')}
    head = [cube('skull', (0, 28, 0), (8, 7.6, 8), 'hide'), cube('jaw', (0, 24.6, -0.8), (6.4, 2, 7.2), 'hide'),
            *twin(cube('eye', (2, 28.4, -4.1), (2, 1.6, 0.5), 'eyes')), cube('mouth', (0, 25.6, -4.1), (4, 1, 0.5), 'dark'),
            cube('brow', (0, 30, -4.2), (8.4, 1.4, 1.2), 'moss'), cube('cap', (0, 32.2, 0.2), (9, 1.8, 8.8), 'moss'),
            cube('cap', (-0.8, 33.6, 0.8), (6, 1.4, 5.6), 'moss'), cube('fringe', (4.3, 29.4, 0.8), (0.9, 5, 5), 'moss'),
            cube('fringe', (-4.3, 30, -0.6), (0.9, 3.8, 4.4), 'moss'),
            cube('vine', (3.4, 27.6, 4.4), (0.8, 8, 0.8), 'moss'), cube('berry', (3.4, 23.2, 4.4), (1.6, 1.6, 1.6), 'berry'),
            cube('vine', (-2.6, 28.6, 4.4), (0.8, 6, 0.8), 'moss'), cube('berry', (-2.6, 25.2, 4.4), (1.4, 1.4, 1.4), 'berry')]
    body = [cube('hips', (0, 12.8, 0), (7.6, 3, 4.2), 'rag'), cube('torso', (0, 18.6, 0), (8, 10.4, 4.4), 'hide'),
            cube('rag', (0, 15.6, -2.3), (6.4, 4.4, 0.6), 'rag'), cube('plate', (1.2, 20.6, -2.4), (4.6, 4.6, 1), 'stone'),
            cube('plate_moss', (1.6, 22.4, -2.7), (3.4, 1.6, 1), 'moss'),
            cube('boulder', (0, 19.4, 4.4), (9.4, 9.4, 5), 'stone'), cube('boulder_moss', (0, 24, 4.2), (9.8, 1.8, 5.6), 'moss'),
            cube('boulder_moss', (-2.4, 21.6, 6.8), (4, 4.4, 0.8), 'moss')]

    def arm(x):
        s = 1 if x > 0 else -1
        return [cube('arm', (x, 17.4, 0), (3.6, 11.4, 3.6), 'hide'), cube('cuff', (x, 14.6, 0), (4.1, 2.2, 4.1), 'stone'),
                cube('pad', (x + 0.3 * s, 23, 0), (4.8, 2.6, 5), 'moss'),
                *[cube('claw', (x + d, 11, -0.9), (0.9, 2.4, 1), 'nail') for d in (-1.2, 0, 1.2)]]

    def leg(x):
        return [cube('leg', (x, 6.4, 0), (3.8, 11.2, 3.8), 'rag'), cube('foot', (x, 1.4, -0.5), (4.2, 2.8, 5), 'stone'),
                cube('knee', (x, 6.8, -2), (2.8, 2.6, 0.8), 'moss')]

    # Una roca de un bloque con el musgo encima, a ras de los bloques de al lado.
    disguise = [cube('rock', (0, 7.9, 0), (15.8, 15.8, 15.8), 'rock'), cube('top', (0, 14.2, 0), (16, 3.8, 16), 'mossy'),
                cube('hang', (-4.5, 11, -7.9), (5, 4, 0.4), 'mossy'), cube('hang', (4, 10, -7.9), (3, 6, 0.4), 'mossy'),
                cube('hang', (3.5, 11, 7.9), (6, 4, 0.4), 'mossy'), cube('hang', (-5.5, 9.5, 7.9), (3, 7, 0.4), 'mossy'),
                cube('hang', (7.9, 10.5, 2), (0.4, 5, 6), 'mossy'), cube('hang', (-7.9, 11, -2.5), (0.4, 4, 5), 'mossy'),
                cube('hang', (-7.9, 9, 4.5), (0.4, 8, 3), 'mossy'), cube('patch', (5.5, 2, -7.9), (4, 4, 0.4), 'mossy')]
    arms = {'arm_r': (-78, 0, 0), 'arm_l': (-72, 0, 0)}
    return ambusher('moss_zombie', biped(head, body, arm(5.9), arm(-5.9), leg), disguise, mats, (0.6, 1.95),
                    idle=(3.0, {'body': {'rot': wave(3.0, (1.5, 0, 0), base=(6, 0, 0))}, 'h_head': {'rot': wave(3.0, (0, 0, 4))},
                                'arm_r': {'rot': wave(3.0, (3, 0, 0), base=arms['arm_r'])},
                                'arm_l': {'rot': wave(3.0, (3, 0, 0), base=arms['arm_l'], phase=0.4)}}),
                    walk=(1.1, {**stride(1.1, 32), 'h_head': {'rot': wave(1.1, (0, 0, 4))},
                                'arm_r': {'rot': wave(1.1, (6, 0, 0), base=arms['arm_r'])},
                                'arm_l': {'rot': wave(1.1, (6, 0, 0), base=arms['arm_l'], phase=0.5)}}),
                    attack=(0.5, {'arm_r': {'rot': [(0, (-78, 0, 0)), (0.15, (-140, 0, 0)), (0.3, (-35, 0, 0)), (0.5, (-78, 0, 0))]},
                                  'arm_l': {'rot': [(0, (-72, 0, 0)), (0.18, (-132, 0, 0)), (0.33, (-35, 0, 0)), (0.5, (-72, 0, 0))]},
                                  'body': {'rot': [(0, (6, 0, 0)), (0.15, (-6, 0, 0)), (0.3, (18, 0, 0)), (0.5, (6, 0, 0))]}}),
                    pose={**arms, 'body': (6, 0, 0)})


# ============ Esqueleto de abedul ============

def birch_skeleton():
    mats = {'bone': material('bone', ramp('#7d7a68', '#cfcab2', '#f6f2de')), 'bark': skin('#9d9d92', '#dcdcd2', '#f7f7f0'),
            'mark': material('flat', ramp('#26241f', '#3d3a33')), 'dark': material('flat', ramp('#0c0b09', '#1c1a16')),
            'wood': material('wood', ramp('#8a7144', '#c8b077', '#ead9a6')), 'leaf': skin('#4c6a26', '#7c9c46', '#b0ca72'),
            'eyes': material('eye', ramp('#4a8a1c', '#b6f060', '#f4ffd8'), glow=10),
            'string': material('flat', ramp('#c9c9c2', '#efefe8')),
            'log': block('#cfcfc6', '#dedfd7', '#ecece5'), 'stripe': material('flat', ramp('#3a3833', '#4c4942')),
            'rings': material('wood', ramp('#a8925e', '#c3ad78', '#d8c592'))}
    head = [cube('skull', (0, 28.4, 0), (7.6, 7, 7.6), 'bone'), cube('jaw', (0, 24.9, -0.6), (5.6, 1.6, 6), 'bone'),
            *twin(cube('socket', (1.9, 28.4, -3.85), (2.2, 2.2, 0.4), 'dark')), *twin(cube('eye', (1.9, 28.4, -4), (1, 1, 0.4), 'eyes')),
            cube('nose', (0, 26.8, -3.85), (1, 1.2, 0.4), 'dark'),
            cube('bark_cap', (0, 32, 0.2), (8.4, 1.6, 8.2), 'bark'), cube('bark_back', (0, 29.4, 4), (8, 5.6, 1), 'bark'),
            cube('mark', (1.6, 30.4, 4.5), (3, 0.8, 0.3), 'mark'), cube('mark', (-2, 28, 4.5), (2.4, 0.8, 0.3), 'mark'),
            *spike('twig', (2.4, 32.4, 1), 6, 1.2, 'wood', 'z', -26), *spike('twig', (-2.4, 32.4, 1.4), 5, 1.1, 'wood', 'z', 32),
            cube('leaf', (5, 37.2, 1), (4, 3, 4), 'leaf'), cube('leaf', (-5, 36.4, 1.4), (3.6, 2.8, 3.6), 'leaf'),
            cube('leaf', (0.2, 34, 2), (4, 2.4, 3.6), 'leaf')]
    body = [cube('spine', (0, 17.6, 1), (1.8, 11.6, 1.8), 'bone'), cube('pelvis', (0, 12.6, 0.2), (6.4, 2, 3), 'bone'),
            *[cube('rib', (0, h, -0.1), (w, 1.1, 3.8), 'bone') for h, w in ((21.6, 7), (19.5, 6.8), (17.4, 6))],
            cube('collar', (0, 23.2, 0.2), (8.6, 1.4, 3), 'bone'),
            cube('bark_back', (0, 18.4, 2.6), (7.6, 9.6, 1.4), 'bark'), cube('bark_side', (3.7, 18.4, 1.1), (0.9, 9, 3), 'bark'),
            cube('bark_side', (-3.7, 18.4, 1.1), (0.9, 9, 3), 'bark'),
            *[cube('mark', (x, h, 3.35), (w, 0.8, 0.3), 'mark') for x, h, w in ((1.6, 21.4, 3), (-1.8, 19, 2.6), (0.8, 16, 3.4))],
            cube('leaf', (-3.4, 24, 1), (3, 1.6, 3.4), 'leaf')]

    def arm(x):
        return [cube('arm', (x, 17, 0), (1.9, 11.6, 1.9), 'bone'), cube('guard', (x, 15.4, 0), (2.8, 4.4, 2.8), 'bark'),
                cube('mark', (x, 16.2, -1.4), (1.6, 0.7, 0.3), 'mark'), cube('shoulder', (x, 22.4, 0), (3.4, 2.4, 3.6), 'bark')]

    # Arco propio: el de verdad va oculto. Perpendicular al antebrazo, con las puntas hacia quien dispara.
    bow = [cube('grip', (5.4, 11.4, 0), (1.3, 1.5, 4.4), 'wood'),
           cube('limb', (5.4, 12.2, -4.4), (1.1, 1.1, 5.4), 'bark', axis='x', angle=20),
           cube('limb', (5.4, 12.2, 4.4), (1.1, 1.1, 5.4), 'bark', axis='x', angle=-20),
           cube('tip', (5.4, 13.8, -7.2), (0.9, 1.4, 1), 'wood'), cube('tip', (5.4, 13.8, 7.2), (0.9, 1.4, 1), 'wood'),
           cube('string', (5.4, 14.2, 0), (0.3, 0.3, 14.4), 'string')]

    def leg(x):
        return [cube('leg', (x, 6.4, 0), (2, 11.6, 2), 'bone'), cube('foot', (x, 0.7, -0.6), (2.6, 1.4, 4), 'bone'),
                cube('shin', (x, 4.4, 0), (2.9, 4.6, 2.9), 'bark'), cube('mark', (x, 5.2, -1.5), (1.8, 0.7, 0.3), 'mark')]

    # Tronco de 1x3: corteza clara y las vetas oscuras en relieve de casi nada.
    stripes = ((-4, 5, 6), (3.5, 9, 5), (-2, 14, 4), (5, 19, 4), (-4.5, 22, 5), (1, 27, 6), (-5, 31, 4), (4, 35, 5), (-1, 40, 5),
               (5, 44, 4))
    disguise = [cube('log', (0, 24, 0), (15.8, 47.8, 15.8), 'log'), cube('top', (0, 47.7, 0), (13, 0.8, 13), 'rings')]
    for i, (a, h, w) in enumerate(stripes):
        lift = (0, 5, 2, 7)
        disguise += [cube('stripe', (a, (h + lift[0]) % 46 + 1, -7.85), (w, 1, 0.3), 'stripe'),
                     cube('stripe', (-a, (h + lift[1]) % 46 + 1, 7.85), (w, 1, 0.3), 'stripe'),
                     cube('stripe', (7.85, (h + lift[2]) % 46 + 1, a), (0.3, 1, w), 'stripe'),
                     cube('stripe', (-7.85, (h + lift[3]) % 46 + 1, -a), (0.3, 1, w), 'stripe')]
    arms = {'arm_r': (-24, 0, 0), 'arm_l': (-14, 0, 0)}
    draw = [(0, arms['arm_r']), (0.12, (-92, 0, 0)), (0.5, (-92, 0, 0)), (0.7, arms['arm_r'])]
    pull = [(0, arms['arm_l']), (0.12, (-88, -34, 0)), (0.35, (-88, -10, 0)), (0.5, (-88, -10, 0)), (0.7, arms['arm_l'])]
    return ambusher('birch_skeleton', biped(head, body, arm(5.4) + bow, arm(-5.4), leg, shoulder=5.4), disguise, mats, (0.6, 1.99),
                    idle=(3.0, {'body': {'pos': wave(3.0, (0, 0.2, 0))}, 'h_head': {'rot': wave(3.0, (0, 0, 2.5))},
                                'arm_r': {'rot': wave(3.0, (3, 0, 0), base=arms['arm_r'])},
                                'arm_l': {'rot': wave(3.0, (3, 0, 0), base=arms['arm_l'], phase=0.4)}}),
                    walk=(0.9, {**stride(0.9, 34), 'arm_r': {'rot': wave(0.9, (10, 0, 0), base=arms['arm_r'], phase=0.5)},
                                'arm_l': {'rot': wave(0.9, (26, 0, 0), base=arms['arm_l'])}}),
                    attack=(0.7, {'arm_r': {'rot': draw}, 'arm_l': {'rot': pull}}), pose=arms)


# ============ Araña de roca ============

def rock_spider():
    mats = {'stone': skin('#4b4b4d', '#78787a', '#a6a6a6'), 'dark': skin('#2a2a2d', '#454549', '#68686c'),
            'gravel': skin('#544f4c', '#857d78', '#b0a8a2', cell=1), 'fang': material('bone', ramp('#5a5248', '#a89c88', '#e0d6c0')),
            'eyes': material('eye', ramp('#b03c08', '#ff9a2c', '#ffeab0'), glow=12),
            'rock': block('#6c6c6c', '#7f7f7f', '#8e8e8e'), 'grit': block('#4f4a47', '#837c78', '#aea7a1')}
    # La cabeza tapa entera la de la araña vanilla a escala 0,7: sus ojos se dibujan aunque sea invisible.
    head = [cube('skull', (0, 6.4, -5.2), (7.6, 7, 7.4), 'stone'), cube('brow', (0, 9.8, -6), (8.2, 1.6, 5.6), 'dark'),
            cube('crest', (-0.8, 11, -4), (4.4, 1.8, 4), 'gravel'),
            *twin(cube('eye', (1.7, 7.4, -9), (1.7, 1.7, 0.5), 'eyes')), *twin(cube('eye', (3.2, 8.4, -8.9), (1, 1, 0.5), 'eyes')),
            *twin(cube('eye', (0.8, 5.6, -9), (0.9, 0.9, 0.5), 'eyes')),
            *twin(cube('fang', (1.8, 3, -8.4), (1.4, 3, 1.4), 'fang')), cube('cheek', (0, 4, -8.6), (5, 1.6, 1), 'dark')]
    abdomen = [cube('rock', (0, 8, 8.4), (10.4, 8.6, 10.6), 'stone'), cube('rock_top', (-0.8, 12.6, 8), (7.6, 2, 7.6), 'stone'),
               cube('gravel', (2.6, 12.6, 10.4), (4, 2.6, 4), 'gravel'), cube('gravel', (-4.6, 9.6, 9.6), (2.4, 4.4, 5), 'gravel'),
               cube('rock_side', (5, 7.4, 7), (2, 5, 6), 'dark'), cube('rock_back', (0.6, 8.4, 13.6), (6, 5, 2), 'dark'),
               cube('pebble', (-2.4, 14, 6.4), (2.4, 1.6, 2.4), 'gravel')]
    thorax = [cube('thorax', (0, 6.4, 1), (6.6, 5.4, 7), 'dark'), cube('thorax_top', (0, 9.2, 1), (4.8, 1.4, 5), 'stone')]
    fan = (34, 12, -12, -34)
    legs, pose = [], {}
    for i, z in enumerate((-1.6, 0.2, 1.8, 3.4)):
        for side, s in (('r', 1), ('l', -1)):
            legs.append(Bone(f'leg_{side}{i}', (2.8 * s, 6.4, z), [
                limb('femur', (2.8 * s, 6.4, z), (8.2 * s, 11, z), 2, 'stone'), cube('knee', (8.4 * s, 11, z), (2.8, 2.8, 2.8), 'gravel'),
                limb('tibia', (8.4 * s, 11, z), (12.6 * s, 0.4, z), 1.7, 'dark')]))
            pose[f'leg_{side}{i}'] = (0, -fan[i] * s, 0)
    bones = [Bone('body', (0, 6.4, 1), thorax, [Bone('h_head', (0, 6.4, -1.8), head), Bone('abdomen', (0, 7, 4), abdomen),
                                                Bone('tag_name', (0, 20, 0)), *legs])]

    def gait(length, swing, lift):
        out = {}
        for bone, (_, turn, _) in pose.items():
            s, i = (1 if bone[4] == 'r' else -1), int(bone[5])
            phase = 0.5 * ((i + (bone[4] == 'l')) % 2)
            turns, lifts = wave(length, (0, swing, 0), phase=phase), wave(length, (0, 0, lift), phase=phase + 0.25)
            out[bone] = {'rot': [(t, (0, turn + r[1], max(0, l[2]) * s)) for (t, r), (_, l) in zip(turns, lifts)]}
        return out

    # Roca de bloque y medio, irregular, con grava en lo alto y al pie.
    disguise = [cube('boulder', (0, 7, 0), (22, 14, 20), 'rock'), cube('boulder', (-1, 8, 0.5), (18, 16, 23.6), 'rock'),
                cube('shoulder', (2, 16.6, -1), (14, 5, 13), 'rock'), cube('peak', (-1, 20, 0.5), (8, 3, 8), 'rock'),
                cube('grit', (6, 15, 5), (8, 2.6, 8), 'grit'), cube('grit', (-8, 14.4, -4), (6, 2, 9), 'grit'),
                cube('foot', (10, 2.5, -6), (5, 5, 8), 'rock'), cube('foot', (-10, 2, 6), (5, 4, 9), 'grit'),
                cube('foot', (5, 1.5, 10.6), (8, 3, 4), 'grit'), cube('foot', (-4, 2, -10.4), (9, 4, 4), 'rock')]
    return ambusher('rock_spider', bones, disguise, mats, (1.0, 0.65), middle=(0, 6.5, 2), pose=pose,
                    idle=(2.6, {'body': {'pos': wave(2.6, (0, 0.35, 0))}, 'abdomen': {'rot': wave(2.6, (3, 0, 0))}}),
                    walk=(0.6, {**gait(0.6, 16, 12), 'body': {'pos': wave(0.6, (0, 0.3, 0), times=2)},
                                'abdomen': {'rot': wave(0.6, (2, 4, 0))}}),
                    attack=(0.45, {'body': {'pos': [(0, (0, 0, 0)), (0.12, (0, 1, 2)), (0.25, (0, 0.6, -5)), (0.45, (0, 0, 0))],
                                            'rot': [(0, (0, 0, 0)), (0.12, (-14, 0, 0)), (0.25, (8, 0, 0)), (0.45, (0, 0, 0))]}}))


MODELS = [make() for make in (moss_zombie, birch_skeleton, rock_spider)]
