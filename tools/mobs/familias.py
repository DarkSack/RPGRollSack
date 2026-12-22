"""
Los modelos de la fase 4 de RPGRoll-Mobs: las familias que faltaban (blaze, ghast, slime, phantom, illagers…). Se
generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/mobs/familias.py --out build/familias --targets fmm

y los .bbmodel van a mobs/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque. Los de slime y
cubo de magma se dibujan al tamaño 2 (un bloque): el plugin los agranda o encoge con el de verdad.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from camuflaje import DARK, ambusher, biped, enderman, eyes, side, spider, stride, zombie
from creepers import skin, spike, twin
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll familias'

IRON = material('metal', ramp('#3a3e46', '#8a929e', '#dfe6ee'))
GOLD = material('metal', ramp('#7a4a08', '#e0a424', '#fff2a0'))
HAFT = material('wood', ramp('#3a2614', '#6e4a28', '#a0744a'))
RAG = ('#6a7474', '#98a4a2', '#c6d0cc')


def plain(creature):
    """Estas no se esconden: fuera las animaciones de la emboscada."""
    del creature.anims['hide'], creature.anims['reveal']
    return creature


def mob(name, bones, mats, hitbox, idle, walk, attack, pose=None, density=1.0):
    creature = plain(ambusher(name, bones, {'dark': DARK, **mats}, hitbox, idle, walk, attack, pose))
    creature.density = density
    return creature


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


# ============ Nether ============

def blaze(name, mats, head=(), core=()):
    """Materiales: hide, rod, tip y eyes. Tres coronas de varas que giran en sentidos alternos."""
    skull = [cube('skull', (0, 24, 0), (8, 8, 8), 'hide'), *twin(cube('eye', (2, 24.4, -4.1), (2.2, 1.6, 0.5), 'eyes')),
             cube('brow', (0, 26.2, -4.2), (7.4, 1.2, 0.8), 'tip'), cube('jaw', (0, 21, -0.6), (6, 2, 6.6), 'tip')]
    rings = []
    for i, (y, r, length, turn) in enumerate(((15.5, 8.4, 9, 0), (9.5, 6.4, 8, 45), (3.8, 4, 7, 20))):
        parts = []
        for k in range(4):
            a = math.radians(turn + 90 * k)
            x, z = r * math.cos(a), r * math.sin(a)
            parts += [cube('rod', (x, y, z), (2.2, length, 2.2), 'rod'), cube('tip', (x, y + length / 2, z), (2.8, 1.4, 2.8), 'tip')]
        rings.append(Bone(f'ring_{i}', (0, y, 0), parts))
    bones = [Bone('body', (0, 12, 0), list(core), [
        Bone('h_head', (0, 20, 0), [*skull, *head]), *rings, Bone('tag_name', (0, 33, 0))])]

    def turning(length):
        return {'ring_0': {'rot': spin(length)}, 'ring_1': {'rot': [(t, (0, -r[1], 0)) for t, r in spin(length)]},
                'ring_2': {'rot': spin(length)}, 'body': {'pos': wave(length, (0, 0.8, 0))}}

    return mob(name, bones, mats, (0.6, 1.8), idle=(3.0, turning(3.0)), walk=(1.6, turning(1.6)), attack=(0.6, {
        'h_head': {'rot': [(0, (0, 0, 0)), (0.15, (-22, 0, 0)), (0.3, (16, 0, 0)), (0.6, (0, 0, 0))]},
        'ring_0': {'rot': [(0, (0, 0, 0)), (0.6, (0, 90, 0))], 'scale': [(0, (1, 1, 1)), (0.25, (1.3, 1, 1.3)), (0.6, (1, 1, 1))]}}))


def soul_blaze():
    mats = {'hide': skin('#12343c', '#1f6a78', '#5cc0cc'), 'rod': material('crystal', ramp('#0c5a78', '#28b8dc', '#d4fbff'), glow=10),
            'tip': skin('#2c1f18', '#4f3a2e', '#7a6152'), 'eyes': eyes('#0ca0c8', '#a0ffff', glow=15),
            'flame': material('orb', ramp('#0c70c0', '#40e0ff', '#f0ffff'), glow=15)}
    return blaze('soul_blaze', mats, head=[
        *spike('flame', (0, 28, 0.6), 8, 3, 'flame'), *spike('flame', (2.2, 27.6, 0), 5.6, 2.2, 'flame', 'z', -18),
        *spike('flame', (-2.2, 27.6, 0.8), 6.4, 2.2, 'flame', 'z', 16)],
        core=[cube('heart', (0, 14, 0), (3.4, 5, 3.4), 'flame'), cube('wisp', (0, 8.4, 0), (2, 4, 2), 'flame')])


def basalt_blaze():
    mats = {'hide': material('cracked', ramp('#1c1c22', '#3c3c46', '#70707c'), energy=ramp('#a02404', '#ff7a1c', '#fff0a0'), every=90),
            'rod': skin('#26262c', '#4c4c56', '#86868f'), 'tip': skin('#17171b', '#303036', '#56565e'),
            'eyes': eyes('#d04c04', '#ffc040', glow=15), 'flame': material('orb', ramp('#b02c04', '#ff8c20', '#fff4b0'), glow=15)}
    return blaze('basalt_blaze', mats, head=[
        cube('helm', (0, 28.6, 0.2), (9.2, 1.8, 9.2), 'tip'), *twin(cube('plate', (4.5, 23.6, 0.6), (1.2, 7, 6.4), 'rod')),
        *twin(cube('column', (3, 31, 1.6), (2.2, 5, 2.2), 'rod')), cube('column', (0, 32.2, 2.6), (2.4, 7, 2.4), 'rod')],
        core=[cube('heart', (0, 14, 0), (4, 4.4, 4), 'flame'), cube('cage', (0, 16.8, 0), (6, 1.4, 6), 'tip'),
              cube('cage', (0, 11.2, 0), (6, 1.4, 6), 'tip')])


def ghast(name, mats, extra=(), tentacle='hide'):
    """Cuatro bloques de lado: el cuerpo son ocho cubos para no pasar del tamaño que admite un modelo."""
    body = [cube('body', (16 * x, 34 + 14 * y, 16 * z), (32, 28, 32), 'hide') for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]
    face = [*twin(cube('eye', (14, 38, -32.6), (12, 5, 2), 'eyes')), *twin(cube('lid', (14, 42, -33), (14, 4, 3), 'lid')),
            *twin(cube('tear', (14, 29, -32.4), (4, 12, 1.4), 'lid')), cube('mouth', (0, 20, -32.6), (14, 6, 2), 'dark')]
    bones, phases = [], {}
    for i, (x, z, length) in enumerate(((-20, -20, 22), (2, -22, 30), (21, -17, 18), (-22, 3, 28), (0, 2, 20), (22, 5, 32),
                                        (-17, 21, 18), (4, 22, 26), (20, 23, 20))):
        bones.append(Bone(f'arm_{i}', (x, 7, z), [cube('arm', (x, 7 - length / 4, z), (7, length / 2, 7), tentacle),
                                                  cube('arm_tip', (x, 7 - length * 0.72, z), (5, length / 2, 5), 'lid')]))
        phases[f'arm_{i}'] = i / 9

    def sway(length, swing):
        return {**{b: {'rot': wave(length, (swing, 0, swing / 2), phase=p)} for b, p in phases.items()},
                'body': {'pos': wave(length, (0, 1.6, 0))}}

    gape = [(0, (1, 1, 1)), (0.2, (1.1, 0.92, 1.1)), (0.4, (0.95, 1.08, 0.95)), (0.7, (1, 1, 1))]
    return mob(name, [Bone('body', (0, 20, 0), [*body, *face, *extra], [*bones, Bone('tag_name', (0, 74, 0))])], mats, (4.0, 4.0),
               density=0.5, idle=(4.0, sway(4.0, 9)), walk=(2.4, sway(2.4, 16)), attack=(0.7, {'body': {'scale': gape}}))


def soul_ghast():
    mats = {'hide': skin('#3a2e28', '#66544a', '#93807a', cell=4), 'lid': skin('#241a16', '#42332c', '#665248', cell=4),
            'eyes': eyes('#0c90b8', '#8cfcff', glow=14), 'soul': material('orb', ramp('#0c6cb0', '#3cd8f8', '#eaffff'), glow=12),
            'bone': material('bone', ramp('#8a8470', '#d4ceb6', '#faf6e4'))}
    return ghast('soul_ghast', mats, tentacle='bone', extra=[
        *twin(cube('soul', (32.6, 40, 6), (2, 12, 10), 'soul')), cube('soul', (-6, 62.6, 4), (14, 2, 10), 'soul'),
        *twin(cube('rib', (33, 24, -8), (3, 4, 36), 'bone')), *twin(cube('rib', (33, 14, -8), (3, 4, 30), 'bone')),
        *twin(cube('horn', (24, 66, -18), (7, 12, 7), 'bone')), *twin(cube('horn_tip', (26, 75, -18), (4, 8, 4), 'bone'))])


def magma_ghast():
    mats = {'hide': material('cracked', ramp('#1e1a1e', '#3c363c', '#685e64'), energy=ramp('#a82804', '#ff841c', '#fff2a8'), every=160),
            'lid': skin('#141216', '#2a262c', '#48424a', cell=4), 'eyes': eyes('#d84c04', '#ffd060', glow=15),
            'lava': material('orb', ramp('#b02c04', '#ff8a1c', '#fff4b4'), glow=15), 'basalt': skin('#26262c', '#4c4c56', '#86868f', cell=4)}
    return ghast('magma_ghast', mats, tentacle='basalt', extra=[
        *[cube('column', (x, 62 + h / 2, z), (9, h, 9), 'basalt') for x, z, h in ((-16, 8, 18), (-6, 14, 12), (14, -4, 14), (6, 4, 22))],
        cube('pool', (2, 62.6, -14), (16, 2, 12), 'lava'), *twin(cube('crust', (32.8, 30, 4), (3, 20, 24), 'basalt')),
        *twin(cube('vein', (33, 46, 6), (3, 5, 18), 'lava'))])


def jelly(name, body, mats, idle=0.04, walk=0.16, attack=0.22):
    """Slime o cubo de magma: se aplasta y se estira."""
    def squash(length, k):
        return {'body': {'scale': [(0, (1, 1, 1)), (length * 0.25, (1 + k, 1 - k, 1 + k)), (length * 0.6, (1 - k / 2, 1 + k, 1 - k / 2)),
                                   (length, (1, 1, 1))]}}

    return mob(name, [Bone('body', (0, 0, 0), body, [Bone('tag_name', (0, 24, 0))])], mats, (1.04, 1.04),
               idle=(2.4, squash(2.4, idle)), walk=(0.9, squash(0.9, walk)), attack=(0.4, squash(0.4, attack)))


SLIME = [cube('jelly', (0, 8, 0), (16, 16, 16), 'hide'), *twin(cube('eye', (3.8, 10.4, -8.1), (3.4, 3.4, 0.6), 'eyes')),
         cube('mouth', (1, 5.4, -8.1), (3, 1.6, 0.6), 'dark')]


def toxic_slime():
    mats = {'hide': skin('#2e4a0c', '#5c8a1a', '#9ccc3c', cell=3), 'eyes': eyes('#c8d010', '#ffff90', glow=10),
            'boil': material('orb', ramp('#5a8c0c', '#b8f03c', '#f8ffd0'), glow=9), 'mud': skin('#2a2416', '#4a402a', '#6e6244')}
    boils = (((4, 16.4, 3), (5, 2, 5)), ((-5, 16.2, -3), (3.6, 1.6, 3.6)), ((8.2, 9, 3), (1.6, 4, 4)), ((-8.2, 5.4, -2), (1.6, 3.4, 3.4)),
             ((-3, 8, 8.2), (4.4, 4.4, 1.6)), ((-5.6, 4.6, -8.2), (1.6, 4, 0.8)))
    return jelly('toxic_slime', [*SLIME, cube('mud', (0, 1, 0), (17, 2, 17), 'mud'), *[cube('boil', at, size, 'boil') for at, size in boils],
                                 cube('reed', (-3, 19, 4), (0.9, 6, 0.9), 'mud'), cube('reed', (-1.6, 18.4, 5), (0.9, 5, 0.9), 'mud')], mats)


def moss_slime():
    mats = {'hide': skin('#3a6a34', '#62a24e', '#a6dc84', cell=3), 'eyes': eyes('#b06c08', '#ffd060', glow=9),
            'moss': skin('#35481a', '#5c7430', '#8ba64c'), 'berry': material('orb', ramp('#b85c08', '#ffae34', '#fff0b0'), glow=12),
            'petal': skin('#a04c84', '#e48cc4', '#ffd4ee')}
    fringe = (((8.3, 13, 3), (1, 6, 5)), ((-8.3, 12, -2), (1, 7.6, 6)), ((-4, 12.6, 8.3), (6, 6.6, 1)), ((-6.4, 14, -8.3), (3, 3.6, 1)))
    return jelly('moss_slime', [
        *SLIME, cube('cap', (0, 16.6, 0), (17.4, 2.4, 17.4), 'moss'), cube('cap', (-1, 18.4, 1), (11, 1.6, 10), 'moss'),
        *[cube('fringe', at, size, 'moss') for at, size in fringe], *[cube('petal', (3, 20, z), (3.4, 1, 1.6), 'petal') for z in (1.4, 4.2)],
        cube('petal', (3, 20, 2.8), (1.6, 1.2, 4.6), 'petal'), cube('pistil', (3, 20.9, 2.8), (1.4, 1, 1.4), 'berry'),
        cube('berry', (-5, 20, -2), (2.2, 2.2, 2.2), 'berry'), cube('berry', (8.8, 9, 3), (1.8, 1.8, 1.8), 'berry')], mats)


def basalt_magma_cube():
    mats = {'hide': skin('#26262c', '#4c4c56', '#86868f', cell=3), 'lava': material('orb', ramp('#b02c04', '#ff8a1c', '#fff4b4'), glow=15),
            'eyes': eyes('#e06004', '#ffe070', glow=15)}
    return jelly('basalt_magma_cube', [
        *[cube('glow', (0, 4 + 4 * i, 0), (13.6, 1.4, 13.6), 'lava') for i in range(3)],
        *[cube('plate', (0, 2 + 4 * i, 0), (16 - i % 2, 3, 16 - i % 2), 'hide') for i in range(4)],
        *twin(cube('eye', (3.8, 10, -7.9), (3.8, 2, 0.8), 'eyes')), *twin(cube('brow', (3.8, 11.8, -8), (4.6, 1.2, 1), 'dark', axis='z', angle=-10)),
        *[cube('column', (x, 15 + h / 2, z), (3.4, h, 3.4), 'hide') for x, z, h in ((-4, 2, 6), (0, 4.6, 4), (4, 0, 5))]],
        mats, idle=0.03, walk=0.2, attack=0.28)


def piglin(name, mats, head=(), body=(), arm=None, leg=None, weapon=()):
    """Materiales: hide, cloth, trim, snout y eyes."""
    mats = {'tusk': material('bone', ramp('#a89a78', '#e8dcbc', '#fffbea')), 'haft': HAFT, **mats}
    skull = [cube('skull', (0, 28, 0), (10, 8, 8), 'hide'), cube('snout', (0, 26.2, -4.8), (4.6, 4, 2), 'snout'),
             *twin(cube('nostril', (1.1, 26.4, -5.9), (0.9, 1.2, 0.3), 'dark')), *twin(cube('tusk', (3, 25.6, -4.6), (1.2, 2.6, 1.2), 'tusk')),
             *twin(cube('eye', (3, 29.2, -4.1), (1.8, 1.4, 0.5), 'eyes')), *twin(cube('ear', (6, 27.6, 0.4), (1.4, 5.4, 4), 'snout', axis='z', angle=24))]
    trunk = [cube('torso', (0, 18, 0), (8.4, 12, 4.6), 'hide'), cube('vest', (0, 18.6, 0), (9, 8, 5.2), 'cloth'),
             cube('belt', (0, 13.4, 0), (9.2, 1.8, 5.4), 'trim'), cube('skirt', (0, 11.4, 0), (8.8, 3, 5), 'cloth')]

    def arms(x):
        return [cube('arm', (x, 17.6, 0), (3.8, 11.6, 3.8), 'hide'), cube('cuff', (x, 13.4, 0), (4.4, 2, 4.4), 'trim'), *(arm(x, side(x)) if arm else ())]

    def legs(x):
        return [cube('leg', (x, 6.4, 0), (3.9, 11.4, 3.9), 'cloth'), cube('hoof', (x, 1.2, -0.4), (4.4, 2.4, 4.8), 'dark'), *(leg(x, side(x)) if leg else ())]

    rest = {'arm_r': (-20, 0, 0)}
    return mob(name, biped([*skull, *head], [*trunk, *body], [*arms(6), *weapon], arms(-6), legs), mats, (0.6, 1.95), pose=rest,
               idle=(3.0, {'h_head': {'rot': wave(3.0, (0, 0, 3))}, 'arm_r': {'rot': wave(3.0, (3, 0, 0), base=rest['arm_r'])},
                           'arm_l': {'rot': wave(3.0, (3, 0, 0), phase=0.5)}}),
               walk=(0.9, {**stride(0.9, 34), 'arm_r': {'rot': wave(0.9, (14, 0, 0), base=rest['arm_r'], phase=0.5)},
                           'arm_l': {'rot': wave(0.9, (28, 0, 0))}}),
               attack=(0.5, swing(rest['arm_r'])))


def swing(rest):
    """Golpe de arriba abajo con el brazo derecho."""
    return {'arm_r': {'rot': [(0, rest), (0.15, (-150, 0, 0)), (0.3, (-30, 0, 0)), (0.5, rest)]},
            'body': {'rot': [(0, (0, 0, 0)), (0.15, (-6, 0, 0)), (0.3, (14, 0, 0)), (0.5, (0, 0, 0))]}}


def sword(x, mat):
    """Sale de la mano hacia delante."""
    return [cube('haft', (x, 11.4, -0.6), (1.4, 1.4, 5), 'haft'), cube('guard', (x, 11.4, -3.4), (1.6, 4.6, 1.2), mat),
            cube('blade', (x, 11.4, -10.2), (0.9, 2.8, 12.6), mat), cube('point', (x, 11.4, -17), (0.8, 1.6, 2), mat)]


def axe(x, mat, edge):
    return [cube('haft', (x, 11.4, -5), (1.5, 1.5, 17), 'haft'), cube('head', (x, 10.2, -11.4), (1.8, 5.6, 4.6), mat),
            cube('edge', (x, 6.8, -11.4), (1.1, 2.4, 6.6), edge), cube('spur', (x, 13.6, -11.4), (1.4, 2.4, 2.2), mat)]


def gilded_piglin():
    mats = {'hide': skin('#a85a48', '#dc8e74', '#f8c0a4'), 'snout': skin('#b8685a', '#eca48c', '#ffd2c0'),
            'cloth': material('cloth', ramp('#3a1a3c', '#6c3470', '#a460a8'), hem=ramp('#8a5408', '#f0b830')), 'trim': GOLD,
            'eyes': eyes('#3a2408', '#d8a040', glow=4), 'gem': material('gem', ramp('#7a0c1c', '#e83448', '#ffc0c8'), glow=5)}
    return piglin('gilded_piglin', mats, weapon=sword(6, 'trim'), head=[
        cube('crown', (0, 32.6, 0), (10.8, 1.8, 8.8), 'trim'), *[cube('point', (x, 34.6, -4), (1.8, 2.6, 1), 'trim') for x in (-4, 0, 4)],
        cube('ruby', (0, 32.8, -4.6), (1.8, 1.6, 0.7), 'gem'), cube('ring', (0, 24, -5.8), (2.4, 1.4, 0.6), 'trim'),
        cube('earring', (-7, 24.8, 0.4), (0.8, 2, 2), 'trim')],
        body=[cube('gorget', (0, 23.4, -0.2), (10, 2.2, 6.4), 'trim'), cube('plate', (0, 19.4, -2.9), (6.8, 5.4, 0.9), 'trim'),
              cube('ruby', (0, 19.8, -3.5), (1.8, 1.8, 0.6), 'gem'), cube('cape', (0, 14.4, 3.2), (8.6, 17, 0.8), 'cloth', axis='x', angle=-5)],
        arm=lambda x, s: [cube('pauldron', (x + 0.5 * s, 23, 0), (5.4, 3, 5.4), 'trim')],
        leg=lambda x, s: [cube('greave', (x, 4.8, -1.9), (4.2, 4.6, 0.8), 'trim')])


def molten_brute():
    mats = {'hide': skin('#5a1e14', '#94402c', '#cc7450'), 'snout': skin('#6a2a1c', '#a8523a', '#dc8c68'), 'cloth': skin('#18161a', '#322e34', '#5a545c'),
            'trim': material('cracked', ramp('#26201e', '#4a3e38', '#7c6c60'), energy=ramp('#b02c04', '#ff8a1c', '#fff4b4'), every=70),
            'eyes': eyes('#d84c04', '#ffd060', glow=14), 'lava': material('orb', ramp('#b02c04', '#ff8a1c', '#fff4b4'), glow=15)}
    return piglin('molten_brute', mats, weapon=axe(6, 'trim', 'lava'), head=[
        cube('crest', (0, 33, 1), (2.6, 3.4, 8), 'trim'), *twin(cube('plate', (4.6, 31.6, 0), (2.4, 2, 8.4), 'cloth')),
        cube('scar', (3, 27, -4.2), (0.9, 4, 0.4), 'lava'), *twin(cube('tusk_big', (3.2, 27.6, -5.2), (1.2, 3.4, 1.2), 'tusk'))],
        body=[cube('strap', (0, 19, -2.8), (2.6, 10, 0.8), 'trim', axis='z', angle=34), cube('forge', (0, 19, 3), (6.4, 7, 1.6), 'trim'),
              cube('vent', (0, 19, 3.9), (3.4, 4, 0.6), 'lava')],
        arm=lambda x, s: [cube('pauldron', (x + 0.8 * s, 23.4, 0), (6, 3.6, 6), 'trim'), *spike('stud', (x + 1.4 * s, 25, 0), 4, 1.8, 'cloth', 'z', -26 * s),
                          cube('vein', (x, 18, -2), (1, 5, 0.4), 'lava')],
        leg=lambda x, s: [cube('knee', (x, 7.4, -2), (4, 2.6, 1), 'trim')])


def fungal_hoglin():
    mats = {'hide': skin('#6a2c28', '#a0544a', '#d08a78'), 'mane': skin('#5c0c14', '#9c1c24', '#dc4a44'), 'snout': skin('#8a463c', '#c47c6a', '#eeb4a0'),
            'tusk': material('bone', ramp('#a89a78', '#e8dcbc', '#fffbea')), 'stalk': skin('#8c7a70', '#cabab0', '#f8ece4'),
            'lamp': material('orb', ramp('#b8640c', '#ffb850', '#fff4d0'), glow=13), 'eyes': eyes('#c05c04', '#ffc860', glow=8)}

    def shroom(x, y, z, r):
        return [cube('stalk', (x, y + r * 0.5, z), (r * 0.5, r, r * 0.5), 'stalk'), cube('cap', (x, y + r * 1.2, z), (r * 1.8, r * 0.7, r * 1.8), 'mane'),
                cube('spot', (x + r * 0.3, y + r * 1.6, z - r * 0.2), (r * 0.5, 0.5, r * 0.5), 'lamp')]

    head = [cube('skull', (0, 14, -17), (13, 8, 12), 'hide'), cube('snout', (0, 11.6, -25), (10, 6, 6), 'snout'),
            *twin(cube('nostril', (2, 12.4, -28.1), (1.6, 1.8, 0.4), 'dark')), *twin(cube('tusk', (6.2, 13.4, -24), (2, 8, 2), 'tusk')),
            *twin(cube('eye', (4.6, 16.4, -23.1), (2, 1.4, 0.5), 'eyes')), *twin(cube('ear', (8.4, 17, -14), (5.4, 1.4, 4), 'hide', axis='z', angle=-24)),
            cube('mane', (0, 19.4, -15), (4, 4, 9), 'mane'), *shroom(-3.6, 18, -19, 2.4)]
    body = [cube('chest', (0, 17, -4), (16, 14, 14), 'hide'), cube('rump', (0, 15.6, 8), (14, 12, 12), 'hide'), cube('mane', (0, 25.4, -3), (5, 5, 16), 'mane'),
            cube('mane', (0, 22.4, 9), (4, 3.6, 10), 'mane'), cube('tail', (0, 18, 15), (1.6, 6, 1.6), 'mane', axis='x', angle=-24),
            *shroom(5, 23.6, -5, 4.2), *shroom(-5.4, 23.6, 0, 3.4), *shroom(4, 21, 8, 3), cube('shelf', (8.6, 17, -2), (2.4, 1.6, 6), 'mane'),
            cube('shelf', (-8.6, 14.4, -6), (2.4, 1.6, 5), 'mane')]
    bones = [Bone('body', (0, 12, 0), body, [Bone('h_head', (0, 17, -11), head), Bone('tag_name', (0, 36, 0))])]
    for mark, x in (('r', 5), ('l', -5)):
        for end_, z in (('f', -7), ('b', 9)):
            bones.append(Bone(f'leg_{end_}{mark}', (x, 12, z), [cube('leg', (x, 6.6, z), (5, 11, 5), 'hide'), cube('hoof', (x, 1.2, z), (5.4, 2.4, 5.4), 'dark')]))
    gait = {'leg_fr': 0.0, 'leg_bl': 0.0, 'leg_fl': 0.5, 'leg_br': 0.5}
    return mob('fungal_hoglin', bones, mats, (1.4, 1.4),
               idle=(3.0, {'body': {'pos': wave(3.0, (0, 0.3, 0))}, 'h_head': {'rot': wave(3.0, (3, 0, 0))}}),
               walk=(0.8, {**{b: {'rot': wave(0.8, (30, 0, 0), phase=p)} for b, p in gait.items()}, 'h_head': {'rot': wave(0.8, (4, 0, 0), times=2)}}),
               attack=(0.5, {'h_head': {'rot': [(0, (0, 0, 0)), (0.15, (26, 0, 0)), (0.28, (-34, 0, 0)), (0.5, (0, 0, 0))]},
                             'body': {'pos': [(0, (0, 0, 0)), (0.28, (0, 0.6, -4)), (0.5, (0, 0, 0))]}}))


# ============ Cielo, agua y End ============

def phantom(name, mats, head=(), body=(), wing=None):
    """Materiales: hide, web y eyes. La cabeza tapa los ojos del phantom vanilla, que brillan aunque sea invisible."""
    mats = {'bone': material('bone', ramp('#6a6a78', '#b4b4c4', '#eeeef8')), **mats}
    skull = [cube('skull', (0, 4, -9.4), (8, 4.4, 6.6), 'hide'), cube('beak', (0, 2.8, -13.4), (5, 2, 2.4), 'bone'),
             *twin(cube('eye', (2.4, 4.6, -12.9), (2, 1.4, 0.5), 'eyes'))]
    trunk = [cube('torso', (0, 4, 0), (5.6, 3.6, 12), 'hide'), cube('spine', (0, 6, 0), (1.6, 1, 11), 'bone')]
    wings = []
    for mark, s in (('r', 1), ('l', -1)):
        inner = [cube('bone_in', (7.6 * s, 4.6, -3.4), (10, 1.8, 1.8), 'bone'), cube('web_in', (7.6 * s, 4.2, 1.2), (10, 0.8, 8.4), 'web'),
                 *(wing(s) if wing else ())]
        outer = [cube('bone_out', (18.4 * s, 4.6, -3.2), (11.6, 1.4, 1.4), 'bone'), cube('web_out', (18 * s, 4.2, 0.8), (11, 0.6, 7), 'web'),
                 cube('claw', (24.6 * s, 4.6, -2.4), (1.2, 1.2, 3), 'bone')]
        wings.append(Bone(f'wing_{mark}', (2.8 * s, 4.6, 0), inner, [Bone(f'tip_{mark}', (12.6 * s, 4.6, 0), outer)]))
    tail = Bone('tail', (0, 4, 6), [cube('tail', (0, 4, 9.4), (3, 2, 7), 'hide'), cube('tail_tip', (0, 4, 15), (1.6, 1.4, 6), 'bone')])
    bones = [Bone('body', (0, 4, 0), [*trunk, *body], [Bone('h_head', (0, 4, -6), [*skull, *head]), *wings, tail, Bone('tag_name', (0, 14, 0))])]

    def flap(length, angle):
        out = {'tail': {'rot': wave(length, (6, 0, 0), phase=0.3)}, 'body': {'pos': wave(length, (0, 0.8, 0), phase=0.5)}}
        for mark, s in (('r', 1), ('l', -1)):
            out[f'wing_{mark}'] = {'rot': wave(length, (0, 0, angle * s))}
            out[f'tip_{mark}'] = {'rot': wave(length, (0, 0, angle * 1.2 * s), phase=0.15)}
        return out

    return mob(name, bones, mats, (0.9, 0.5), idle=(1.8, flap(1.8, 16)), walk=(1.2, flap(1.2, 22)), attack=(0.5, {
        'h_head': {'rot': [(0, (0, 0, 0)), (0.15, (-28, 0, 0)), (0.3, (20, 0, 0)), (0.5, (0, 0, 0))]},
        'body': {'rot': [(0, (0, 0, 0)), (0.2, (24, 0, 0)), (0.5, (0, 0, 0))]}}))


def storm_phantom():
    mats = {'hide': skin('#20243a', '#3c4464', '#6c789e'), 'web': skin('#2c3458', '#5464a0', '#94a8e0'), 'eyes': eyes('#d0a80c', '#fff48c', glow=15),
            'bolt': material('crystal', ramp('#c89408', '#ffe440', '#fffff0'), glow=15)}
    return phantom('storm_phantom', mats, head=[
        *spike('horn', (2.6, 5.8, -8), 6, 1.4, 'bolt', 'z', -30), *spike('horn', (-2.6, 5.8, -8), 6, 1.4, 'bolt', 'z', 30)],
        body=[cube('rod', (0, 7.6, z), (1.2, 2.6, 1.2), 'bolt') for z in (-4, 0, 4)],
        wing=lambda s: [cube('bolt', (6 * s, 4.9, 0), (1, 0.8, 5), 'bolt', axis='y', angle=30 * s),
                        cube('bolt', (8.4 * s, 4.9, 2.2), (1, 0.8, 5), 'bolt', axis='y', angle=-30 * s)])


def frost_phantom():
    mats = {'hide': skin('#5c88a8', '#9cc8e0', '#e4f8ff'), 'web': material('crystal', ramp('#4c8cc0', '#a4dcf8', '#ffffff')),
            'eyes': eyes('#0c70c8', '#80e8ff', glow=14), 'ice': material('gem', ramp('#3a88c8', '#a0e4ff', '#ffffff'), glow=6),
            'snow': skin('#b8ccd8', '#eaf4fa', '#ffffff')}
    return phantom('frost_phantom', mats, head=[
        cube('snow', (0, 6.6, -9.2), (7, 1.2, 6), 'snow'), *twin(cube('icicle', (2, 0.8, -11.6), (1.2, 3, 1.2), 'ice'))],
        body=[cube('snow', (0, 6.8, 0), (4.8, 1.2, 8), 'snow'), *spike('shard', (0, 6.6, -2), 5, 1.8, 'ice', 'x', 30),
              *spike('shard', (0, 6.6, 2.4), 4, 1.6, 'ice', 'x', 30)],
        wing=lambda s: [cube('icicle', (5 * s, 2.4, 4.6), (1.2, 3.4, 1.2), 'ice'), cube('icicle', (9 * s, 2.8, 4.6), (1, 2.6, 1), 'ice')])


def abyssal_guardian():
    mats = {'hide': material('scales', ramp('#081426', '#142c4c', '#2c5078'), size=3), 'belly': skin('#1c2c3c', '#34506a', '#5c80a0'),
            'spine': skin('#2a0c34', '#5a2070', '#a050b8'), 'eyes': eyes('#7a0cb0', '#f07cff', glow=14), 'white': skin('#8c90a8', '#ccd0e0', '#ffffff'),
            'lure': material('orb', ramp('#0c8ab0', '#4cf0ff', '#f0ffff'), glow=15)}
    body = [cube('body', (0, 8, 0), (12, 12, 14), 'hide'), *twin(cube('side', (6.4, 8, 0), (1.6, 9, 11), 'belly')), cube('back', (0, 14.4, 0), (9, 1.4, 11), 'hide'),
            cube('belly', (0, 1.6, 0), (9, 1.4, 11), 'belly'), cube('white', (0, 8.6, -7.2), (6, 5, 0.8), 'white'), cube('pupil', (0, 8.6, -7.8), (2.8, 3.4, 0.6), 'eyes'),
            cube('lid', (0, 12, -7.4), (8, 2, 1.6), 'spine'), *[cube('tooth', (x, 4.4, -7.2), (1, 2, 0.8), 'white') for x in (-3.4, -1.2, 1.2, 3.4)]]
    lure = Bone('lure', (0, 15, -4), [cube('stalk', (0, 17.6, -5.6), (0.9, 6.4, 0.9), 'spine', axis='x', angle=-30), cube('stalk', (0, 20.2, -9.4), (0.8, 0.8, 6), 'spine'),
                                      cube('lamp', (0, 18.8, -12.6), (2.4, 2.4, 2.4), 'lure')])
    spines = []
    for i, (x, y, a) in enumerate(((5, 14, -45), (-5, 14, 45), (6.6, 8, -90), (-6.6, 8, 90), (5, 2, -135), (-5, 2, 135))):
        spines += [Bone(f'spine_{i}{k}', (x, y, z), spike('spine', (x, y, z), 7, 1.6, 'spine', 'z', a)) for k, z in enumerate((-4, 4))]
    tail = Bone('tail_0', (0, 8, 7), [cube('tail', (0, 8, 10), (5, 5, 7), 'hide')], [
        Bone('tail_1', (0, 8, 13), [cube('tail', (0, 8, 16), (3.4, 3.4, 7), 'belly'), cube('fin', (0, 8, 21), (1, 9, 5), 'spine')])])

    def swim(length, a):
        return {'tail_0': {'rot': wave(length, (0, a, 0))}, 'tail_1': {'rot': wave(length, (0, a * 1.4, 0), phase=0.2)},
                'lure': {'rot': wave(length, (6, 0, 0))}, 'body': {'pos': wave(length, (0, 0.5, 0))}}

    puff = [(0, (1, 1, 1)), (0.3, (1.5, 1.5, 1.5)), (0.8, (1, 1, 1))]
    return mob('abyssal_guardian', [Bone('body', (0, 8, 0), body, [*spines, tail, lure, Bone('tag_name', (0, 26, 0))])], mats, (0.85, 0.85),
               idle=(2.6, swim(2.6, 12)), walk=(1.0, swim(1.0, 24)), attack=(0.8, {bone.name: {'scale': puff} for bone in spines}))


def chorus_shulker():
    """Igual por arriba que por abajo: también se pega a paredes y techos, y el modelo no se da la vuelta."""
    mats = {'hide': skin('#5c3a66', '#92689c', '#c8a0d0', cell=3), 'trim': skin('#3c2440', '#63406a', '#8f6a96'), 'flower': skin('#8a6a92', '#c8a8d0', '#f4e4f8'),
            'skin': skin('#8c8a54', '#ccca8c', '#f4f2c4'), 'fruit': material('orb', ramp('#5a1c8a', '#b45cf0', '#f4d8ff'), glow=11), 'eyes': eyes('#8a0cc8', '#e07cff', glow=14)}

    def half(s):
        parts = [cube('shell', (0, 8 + 5 * s, 0), (16, 6, 16), 'hide'), cube('lip', (0, 8 + 1.4 * s, 0), (16.8, 1.6, 16.8), 'trim'), cube('cap', (0, 8 + 8.2 * s, 0), (11, 1, 11), 'trim')]
        for x, z in ((6.6, 6.6), (-6.6, 6.6), (6.6, -6.6), (-6.6, -6.6)):
            parts += [cube('bud', (x, 8 + 6.6 * s, z), (4, 3.6, 4), 'flower'), cube('heart', (x * 1.32, 8 + 6.6 * s, z), (0.8, 1.8, 1.8), 'fruit')]
        return parts

    def opening(keys):
        return {'top': {'pos': [(t, (0, v, 0)) for t, v in keys]}, 'bottom': {'pos': [(t, (0, -v, 0)) for t, v in keys]}}

    core = [cube('head', (0, 8, 0), (7, 7, 7), 'skin'), *twin(cube('eye', (1.8, 8.4, -3.6), (1.6, 1.4, 0.5), 'eyes')), cube('glow', (0, 8, 0), (12, 0.8, 12), 'fruit')]
    peek = opening([(0, 0), (1.4, 0), (1.8, 1), (2.6, 1), (3.0, 0), (4.0, 0)])
    return mob('chorus_shulker', [Bone('core', (0, 8, 0), core), Bone('top', (0, 8, 0), half(1)), Bone('bottom', (0, 8, 0), half(-1)), Bone('tag_name', (0, 24, 0))],
               mats, (1.0, 1.0), idle=(4.0, peek), walk=(4.0, peek), attack=(0.9, opening([(0, 0), (0.2, 4), (0.6, 4), (0.9, 0)])))


# ============ Oscuridad y saqueadores ============

def resonant_warden():
    mats = {'hide': skin('#04141c', '#0c3040', '#1c5a68', cell=4), 'rib': material('bone', ramp('#6c6a5c', '#b8b49c', '#ece8d0')),
            'crystal': material('gem', ramp('#4c1c94', '#b070f4', '#f8e4ff'), glow=10), 'heart': material('orb', ramp('#6a18b0', '#d87cff', '#ffffff'), glow=15),
            'dark': skin('#020a10', '#071c26', '#103844', cell=4)}
    head = [cube('skull', (0, 37, 0), (16, 15, 10), 'hide'), cube('maw', (0, 32.4, -5.2), (10, 4.4, 0.8), 'dark'),
            *[cube('tooth', (x, 34, -5.5), (1.2, 1.8, 0.6), 'rib') for x in (-3.6, -1.2, 1.2, 3.6)], *twin(cube('tendril', (10.4, 42, 0), (5, 2, 1.6), 'hide')),
            *twin(cube('tendril', (12.8, 46, 0), (2.4, 9, 1.6), 'crystal')), *twin(cube('tendril_tip', (15, 47.6, 0), (2, 4, 1.4), 'crystal')),
            *spike('gem', (0, 44, 1), 9, 3.2, 'crystal'), *spike('gem', (4, 44, 1.6), 6, 2.4, 'crystal', 'z', -24), *spike('gem', (-4, 44, 0.6), 6.6, 2.4, 'crystal', 'z', 22)]
    body = [cube('torso', (0, 20.4, 0), (17, 18, 10), 'hide'), cube('hollow', (0, 21, -5), (11, 12, 0.8), 'dark'), cube('heart', (0, 22, -5.6), (4.6, 4.6, 1.2), 'heart'),
            *[cube('rib', (s * 4.6, h, -5.8), (5, 1.6, 1.6), 'rib') for s in (1, -1) for h in (26, 22, 18)], *spike('back', (4, 24, 5), 9, 3, 'crystal', 'x', 56),
            *spike('back', (-4, 21, 5), 8, 2.8, 'crystal', 'x', 62), *spike('back', (0, 28, 5), 8, 2.6, 'crystal', 'x', 40)]

    def arm(x, s):
        return [cube('arm', (x, 16, 0), (7, 26, 7), 'hide'), cube('fist', (x, 4.4, 0), (8, 5, 8), 'dark'), cube('growth', (x + 3.6 * s, 22, 0), (2, 7, 5), 'crystal'),
                *[cube('claw', (x + d, 1.6, -3), (1.6, 2.6, 1.6), 'rib') for d in (-2.6, 0, 2.6)]]

    def leg(x):
        return [cube('leg', (x, 6.4, 0), (6, 12, 6), 'hide'), cube('foot', (x, 1, -0.8), (6.8, 2, 7.6), 'dark')]

    bones = [Bone('body', (0, 12, 0), body, [Bone('h_head', (0, 29.6, 0), head), Bone('arm_r', (12, 27, 0), arm(12, 1)), Bone('arm_l', (-12, 27, 0), arm(-12, -1)),
                                             Bone('tag_name', (0, 58, 0))]),
             Bone('leg_r', (4.6, 12, 0), leg(4.6)), Bone('leg_l', (-4.6, 12, 0), leg(-4.6))]
    slam = [(0, (0, 0, 0)), (0.2, (-130, 0, 0)), (0.4, (-30, 0, 0)), (0.7, (0, 0, 0))]
    return mob('resonant_warden', bones, mats, (0.9, 2.9),
               idle=(3.2, {'h_head': {'rot': wave(3.2, (3, 0, 4))}, 'body': {'pos': wave(3.2, (0, 0.4, 0))}, 'arm_r': {'rot': wave(3.2, (4, 0, 0))},
                           'arm_l': {'rot': wave(3.2, (4, 0, 0), phase=0.5)}}),
               walk=(1.4, {**stride(1.4, 30), 'arm_r': {'rot': wave(1.4, (26, 0, 0), phase=0.5)}, 'arm_l': {'rot': wave(1.4, (26, 0, 0))}, 'h_head': {'rot': wave(1.4, (0, 0, 6))}}),
               attack=(0.7, {'arm_r': {'rot': slam}, 'arm_l': {'rot': slam}, 'body': {'rot': [(0, (0, 0, 0)), (0.2, (-12, 0, 0)), (0.4, (22, 0, 0)), (0.7, (0, 0, 0))]}}))


def robed(name, mats, head=(), body=(), weapon=(), arm=None, robe=False, pose=None, attack=None):
    """Illagers y brujas. Materiales: skin, coat, trim, eyes y, sin túnica, legs."""
    mats = {'haft': HAFT, **mats}
    skull = [cube('skull', (0, 28.6, 0), (8, 9.4, 8), 'skin'), cube('nose', (0, 26, -4.9), (2, 4, 2), 'skin'), cube('brow', (0, 30.2, -4.2), (7, 1.2, 0.8), 'dark'),
             *twin(cube('eye', (2, 28.8, -4.1), (1.8, 1.3, 0.5), 'eyes'))]
    trunk = [cube('torso', (0, 18, 0), (8, 12, 5.4), 'coat'), cube('belt', (0, 13.6, 0), (8.6, 1.6, 6), 'trim')]
    trunk += [cube('robe', (0, 7.4, 0), (8.8, 11, 6.6), 'coat'), cube('hem', (0, 2.2, 0), (9.6, 1.8, 7.4), 'trim')] if robe else [cube('skirt', (0, 10.6, 0), (8.6, 4.6, 6), 'coat')]

    def arms(x):
        return [cube('sleeve', (x, 18.4, 0), (3.8, 9.4, 3.8), 'coat'), cube('cuff', (x, 14, 0), (4.4, 1.6, 4.4), 'trim'), cube('hand', (x, 12, 0), (3, 2.6, 3), 'skin'),
                *(arm(x, side(x)) if arm else ())]

    def legs(x):
        if robe:
            return [cube('foot', (x, 1, -0.8), (3.6, 2, 5), 'dark')]
        return [cube('leg', (x, 6.4, 0), (3.8, 11, 3.8), 'legs'), cube('boot', (x, 2, -0.5), (4.3, 4, 5), 'dark')]

    rest = {'arm_r': (0, 0, 0), 'arm_l': (0, 0, 0), **(pose or {})}
    return mob(name, biped([*skull, *head], [*trunk, *body], [*arms(5.8), *weapon], arms(-5.8), legs), mats, (0.6, 1.95), pose=rest,
               idle=(3.0, {'h_head': {'rot': wave(3.0, (0, 0, 2.5))}, 'arm_r': {'rot': wave(3.0, (3, 0, 0), base=rest['arm_r'])},
                           'arm_l': {'rot': wave(3.0, (3, 0, 0), base=rest['arm_l'], phase=0.5)}}),
               walk=(0.9, {**stride(0.9, 14 if robe else 32), 'arm_r': {'rot': wave(0.9, (8, 0, 0), base=rest['arm_r'], phase=0.5)},
                           'arm_l': {'rot': wave(0.9, (12, 0, 0), base=rest['arm_l'])}}),
               attack=attack or (0.5, swing(rest['arm_r'])))


def headsman_vindicator():
    mats = {'skin': skin(*RAG), 'hood': material('cloth', ramp('#140c0e', '#2e1c20', '#543438')), 'coat': material('cloth', ramp('#3a0c10', '#701a20', '#a83c40')),
            'trim': skin('#1c1412', '#3a2a24', '#624a3e'), 'legs': skin('#1c1c22', '#36363e', '#585862'), 'iron': IRON,
            'edge': material('metal', ramp('#8a1414', '#d8dce4', '#ffffff')), 'eyes': eyes('#b00c0c', '#ff6450', glow=12)}
    return robed('headsman_vindicator', mats, pose={'arm_r': (-28, 0, 0)}, weapon=axe(5.8, 'iron', 'edge'), head=[
        cube('hood', (0, 33.2, 0.2), (9, 1.8, 8.8), 'hood'), cube('hood_tip', (0, 35.2, 1), (5.4, 2.8, 5.4), 'hood'), cube('hood_back', (0, 28.6, 4.3), (9, 10, 1), 'hood'),
        *twin(cube('hood_side', (4.3, 28.6, 0), (1, 10, 8.4), 'hood')), cube('mask', (0, 31.8, -4.25), (8.2, 3, 0.7), 'hood'), cube('mask', (0, 25.8, -4.25), (8.2, 4.4, 0.7), 'hood')],
        body=[cube('mantle', (0, 23.4, 0.2), (11, 2.4, 7), 'hood'), cube('apron', (0, 15, -3), (6, 11, 0.8), 'trim'), cube('buckle', (0, 13.6, -3.5), (2, 1.8, 0.7), 'iron'),
              cube('chain', (2.6, 18.6, -3.2), (1, 8, 0.7), 'iron', axis='z', angle=24)],
        arm=lambda x, s: [cube('bracer', (x, 15.8, 0), (4.5, 3, 4.5), 'iron')])


def storm_evoker():
    mats = {'skin': skin(*RAG), 'coat': material('cloth', ramp('#141a34', '#2c3868', '#5468a8'), hem=ramp('#a87c0c', '#f8d850')), 'trim': GOLD,
            'bolt': material('crystal', ramp('#c89408', '#ffe440', '#fffff0'), glow=15), 'copper': skin('#2c6a58', '#58ac90', '#a0e0c4'), 'eyes': eyes('#c89c0c', '#fff880', glow=14)}
    rest = {'arm_r': (-30, 0, 18), 'arm_l': (-30, 0, -18)}
    raised = {b: {'rot': [(0, rest[b]), (0.25, (-165, 0, 22 * s)), (0.8, (-165, 0, 22 * s)), (1.1, rest[b])]} for b, s in (('arm_r', 1), ('arm_l', -1))}
    return robed('storm_evoker', mats, robe=True, pose=rest, attack=(1.1, raised), head=[
        cube('circlet', (0, 31.8, 0), (8.8, 1.4, 8.8), 'trim'), cube('rod', (0, 36, 0), (1.4, 7, 1.4), 'copper'), cube('rod_tip', (0, 40, 0), (2.8, 2.6, 2.8), 'copper'),
        cube('spark', (0, 42, 0), (1.4, 1.8, 1.4), 'bolt'), *twin(cube('wing', (5, 33.6, 0.6), (1, 5, 3.4), 'trim', axis='z', angle=-18))],
        body=[cube('mantle', (0, 23.4, 0), (12, 2.4, 7.4), 'coat'), cube('stole', (0, 14.4, -3.6), (3, 15, 0.8), 'trim'),
              cube('bolt', (0.7, 19, -4.2), (1.4, 4, 0.6), 'bolt', axis='z', angle=-24), cube('bolt', (-0.5, 15.6, -4.2), (1.4, 4, 0.6), 'bolt', axis='z', angle=-24),
              cube('cape', (0, 13.4, 3.7), (9.6, 19, 0.8), 'coat')],
        arm=lambda x, s: [cube('orb', (x, 9.6, 0), (2.2, 2.2, 2.2), 'bolt')])


def hunter_pillager():
    mats = {'skin': skin(*RAG), 'coat': material('cloth', ramp('#26301a', '#48582e', '#788a50')), 'fur': material('fur', ramp('#4a2e18', '#8a5c34', '#c89c68')),
            'trim': skin('#33200f', '#5e3d20', '#8e643a'), 'legs': skin('#2a2620', '#4c453a', '#74695a'), 'iron': IRON, 'string': material('flat', ramp('#c9c9c2', '#efefe8')),
            'bone': material('bone', ramp('#8a8470', '#d4ceb6', '#faf6e4')), 'eyes': eyes('#5c3c0c', '#f0b040', glow=5)}
    # A lo largo del brazo, que va levantado: lo que aquí baja, en el juego apunta al frente.
    bow = [cube('stock', (5.8, 6, -1.4), (1.8, 13, 2), 'haft'), cube('bolt', (5.8, 4, -2.8), (0.7, 11, 0.7), 'bone'),
           *[cube('limb', (5.8 + 4 * s, 1.6, -1.6), (7, 1.4, 1.2), 'iron', axis='z', angle=18 * s) for s in (1, -1)], cube('string', (5.8, 3.4, -1.8), (13, 0.4, 0.4), 'string')]
    rest = {'arm_r': (-74, 0, 0), 'arm_l': (-66, -34, 0)}
    recoil = {'arm_r': {'rot': [(0, rest['arm_r']), (0.08, (-92, 0, 0)), (0.5, rest['arm_r'])]}, 'body': {'rot': [(0, (0, 0, 0)), (0.08, (-8, 0, 0)), (0.5, (0, 0, 0))]}}
    return robed('hunter_pillager', mats, pose=rest, weapon=bow, attack=(0.5, recoil), head=[
        cube('pelt', (0, 34, 0.6), (9.4, 2.6, 9.6), 'fur'), cube('muzzle', (0, 33.6, -5.4), (4.4, 2.2, 3.4), 'fur'), *twin(cube('ear', (3.2, 36.4, 1), (2.2, 2.8, 1.2), 'fur')),
        cube('pelt_back', (0, 27, 4.8), (9, 12, 1.4), 'fur'), *twin(cube('tooth', (1.4, 32.2, -6.4), (0.7, 1.4, 0.7), 'bone'))],
        body=[cube('mantle', (0, 23, 0.4), (11, 3, 7.4), 'fur'), cube('strap', (0, 18.4, -2.9), (1.8, 12, 0.7), 'trim', axis='z', angle=-36),
              cube('quiver', (-2, 19, 4.4), (3.6, 10, 3), 'trim', axis='z', angle=-14), *[cube('fletch', (-3.6 + d, 25.2, 4.4), (0.8, 3, 0.8), 'bone') for d in (-0.9, 0.3, 1.4)]])


# ============ Los que ya tenían familia ============

def jungle_spider():
    mats = {'shell': skin('#1e3a10', '#3c6a20', '#74a844'), 'dark': skin('#14240c', '#2a4418', '#4c7030'), 'joint': skin('#8a6c0c', '#d8b424', '#fff07c'),
            'eyes': eyes('#c8300c', '#ff9040', glow=12), 'leaf': skin('#2a5c14', '#58a02c', '#a0dc5c'), 'flower': skin('#8a1c5c', '#e04ca0', '#ffb0dc'), 'vine': skin('#2c4a14', '#4c7824', '#80ac48')}
    return plain(spider('jungle_spider', mats, thorax=twin(cube('leaf', (3.6, 9.6, 1), (4, 0.7, 5), 'leaf', axis='z', angle=-20)), abdomen=[
        cube('abdomen', (0, 8, 10), (11, 9, 12), 'shell'), cube('stripe', (0, 12.8, 5.4), (8, 0.9, 1.6), 'joint'), *twin(cube('leaf', (5.4, 12.6, 10), (6, 0.8, 8), 'leaf', axis='z', angle=-18)),
        cube('leaf', (0, 13.4, 15), (5, 0.8, 6), 'leaf'), *[cube('petal', (x, 14, z), (2.6, 0.9, 2.6), 'flower') for x, z in ((1.8, 10), (-1.8, 10), (0, 8.2), (0, 11.8))],
        cube('pistil', (0, 14.6, 10), (1.6, 1, 1.6), 'joint'), *twin(cube('vine', (5.9, 5, 13), (0.8, 7, 0.8), 'vine')), cube('vine', (0, 5, 16.3), (0.8, 8, 0.8), 'vine')]))


def frozen_drowned():
    mats = {'hide': skin('#3c6c84', '#6ca4b8', '#b0dce8'), 'rag': material('cloth', ramp('#1c2c44', '#34506e', '#6484a4')), 'ice': material('gem', ramp('#3a88c8', '#a0e4ff', '#ffffff'), glow=5),
            'snow': skin('#b8ccd8', '#eaf4fa', '#ffffff'), 'eyes': eyes('#0c80d0', '#90f0ff', glow=14)}
    return plain(zombie('frozen_drowned', mats, foot='ice', head=[
        cube('frost', (0, 32.4, 0.2), (8.8, 1.6, 8.6), 'snow'), *spike('shard', (2.4, 32.6, 0), 7, 2, 'ice', 'z', -18), *spike('shard', (-2, 32.6, 1.4), 9, 2.2, 'ice', 'z', 12),
        *spike('shard', (0.4, 32.6, 2.8), 6, 1.8, 'ice', 'x', 26), *[cube('icicle', (x, 23.2, -4), (0.9, l, 0.9), 'ice') for x, l in ((-2, 3), (0, 4.2), (2, 2.6))]],
        body=[cube('block', (0, 19, 3.4), (8.6, 9, 3), 'ice'), cube('snow', (0, 24, 2.8), (9, 1.4, 4), 'snow'), *spike('back', (2, 22, 4), 7, 2, 'ice', 'x', 48),
              *spike('back', (-2, 19, 4), 6, 1.8, 'ice', 'x', 58), cube('plate', (-2, 19.6, -2.6), (3.4, 5, 0.9), 'ice')],
        arm=lambda x, s: [cube('snow', (x + 0.4 * s, 23.3, 0), (4.8, 2, 4.8), 'snow'), *spike('shoulder', (x + s, 23.6, 0), 5, 1.8, 'ice', 'z', -34 * s), cube('cuff', (x, 14, 0), (4.4, 3.4, 4.4), 'ice')],
        leg=lambda x, s: [cube('icicle', (x + 1.4 * s, 4.4, -1.8), (1, 4, 1), 'ice')]))


def swamp_witch():
    mats = {'skin': skin('#3c5a30', '#648a4c', '#9cbc7c'), 'coat': material('cloth', ramp('#221c2c', '#403450', '#6c5a80')), 'trim': skin('#2a2416', '#4a402a', '#6e6244'),
            'hat': material('cloth', ramp('#16201c', '#2c403a', '#4c6a60')), 'pad': skin('#1e4a1c', '#3c7c34', '#78b860'), 'lily': skin('#b06c94', '#f0b4d4', '#ffffff'),
            'frog': skin('#8a4c10', '#d8842c', '#ffc880'), 'eyes': eyes('#8ab00c', '#ecff60', glow=11), 'brew': material('orb', ramp('#2c7a0c', '#84f03c', '#f0ffd0'), glow=13)}
    rest = {'arm_r': (-48, 18, 0), 'arm_l': (-48, -18, 0)}
    throw = {'arm_r': {'rot': [(0, rest['arm_r']), (0.18, (-165, 0, 0)), (0.32, (-60, 0, 0)), (0.6, rest['arm_r'])]}}
    return robed('swamp_witch', mats, robe=True, pose=rest, attack=(0.6, throw), head=[
        cube('wart', (0.9, 24.8, -6), (0.9, 0.9, 0.5), 'pad'), cube('brim', (0, 33.6, 0), (14, 1.2, 14), 'hat'), cube('crown', (0, 36.4, 0.4), (8, 4.6, 8), 'hat'),
        cube('crown', (0.8, 40, 1), (5, 3.6, 5), 'hat'), cube('crown', (2.2, 42.8, 2), (2.8, 3, 2.8), 'hat', axis='z', angle=-24), cube('band', (0, 34.8, 0.4), (8.6, 1.4, 8.6), 'pad'),
        cube('pad', (-5, 34.5, -4), (5, 0.8, 5), 'pad'), cube('lily', (-5, 35.4, -4), (2.4, 1.4, 2.4), 'lily'), cube('frog', (4.6, 35.4, -4.4), (3, 2.2, 3), 'frog'),
        *[cube('frog_eye', (4.6 + d, 36.8, -5.4), (0.8, 0.8, 0.8), 'dark') for d in (-1, 1)], *twin(cube('hair', (4.3, 26.6, 1), (1, 11, 3), 'pad')), cube('hair', (0, 26, 4.3), (7.6, 12, 1), 'pad')],
        body=[cube('shawl', (0, 23, 0), (10.4, 2.8, 7), 'pad'), *twin(cube('weed', (3.6, 17, -3.1), (1, 9, 0.7), 'pad')), cube('flask', (2.6, 11.4, -4), (2.2, 3, 1.8), 'brew'),
              cube('flask', (-3, 11.8, -3.9), (1.8, 2.2, 1.6), 'brew')],
        arm=lambda x, s: [cube('fringe', (x, 12.6, 1.6), (3, 3, 0.7), 'pad')])


def soul_enderman():
    mats = {'flesh': skin('#1c1614', '#352b28', '#5a4c48'), 'trim': skin('#2c211c', '#4e3d34', '#78624f'), 'soul': material('orb', ramp('#0c6cb0', '#3cd8f8', '#eaffff'), glow=13),
            'bone': material('bone', ramp('#8a8470', '#d4ceb6', '#faf6e4')), 'eyes': eyes('#0c90c8', '#a0ffff', glow=15)}
    return plain(enderman('soul_enderman', mats, head=[
        *[q for s in (1, -1) for q in spike('horn', (3.4 * s, 47.8, 0), 9, 2, 'bone', 'z', -24 * s)], cube('skullcap', (0, 48.6, 0.4), (7, 1.2, 7), 'bone'), *spike('flame', (0, 49, 0.6), 7, 2.4, 'soul')],
        body=[cube('cage', (0, 33, -2.4), (5, 6, 0.8), 'soul'), *[cube('rib', (0, h, -2.8), (7.8, 1, 0.9), 'bone') for h in (35.6, 33, 30.4)], cube('spine', (0, 32, 2.6), (1.8, 11, 1.2), 'bone')],
        arm=lambda x, s: [cube('shoulder', (x + 0.6 * s, 36.8, 0), (4, 2.4, 4), 'bone'), cube('vein', (x, 22, -1.3), (0.9, 12, 0.5), 'soul')],
        leg=lambda x, s: [cube('sand', (x, 5, 0), (3.6, 4, 3.6), 'trim'), cube('vein', (x, 16, -1.4), (0.9, 8, 0.5), 'soul')]))


MODELS = [make() for make in (
    soul_blaze, basalt_blaze, soul_ghast, magma_ghast, toxic_slime, moss_slime, basalt_magma_cube, storm_phantom,
    frost_phantom, abyssal_guardian, chorus_shulker, resonant_warden, headsman_vindicator, storm_evoker, hunter_pillager,
    gilded_piglin, molten_brute, fungal_hoglin, jungle_spider, frozen_drowned, swamp_witch, soul_enderman)]
