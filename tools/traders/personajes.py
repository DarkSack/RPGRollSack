"""
Los comerciantes especiales con cuerpo propio de RPGRoll-Traders (FreeMinecraftModels). Se generan, no se editan a mano:

    python <skill minecraft-models>/scripts/build.py tools/traders/personajes.py --out build/personajes --targets fmm

y los .bbmodel van a traders/src/main/resources/models/. Miran a -z, pies en y = 0, 16 unidades = 1 bloque.
"""
from mcmodel import *

NAMESPACE = 'rpgroll'
TITLE = 'RPGRoll traders'


def twin(part):
    return [part, mirror(part)]


def figure(name, mats, head, body, right, left, legs, tag, breath=0.25):
    """Tronco, cabeza y brazos de una persona de 2 bloques. `legs`: lo que va debajo, que cada quien anda a su manera."""
    skull = Bone('h_head', (0, 24, 0), [
        cube('skull', (0, 27.8, 0), (7.6, 7.6, 7.4), 'hide'),
        cube('nose', (0, 27, -4.2), (1.5, 2, 1.5), 'hide'),
        *twin(cube('eye', (1.9, 28.3, -3.75), (1.7, 1.3, 0.3), 'eyes')),
        *twin(cube('pupil', (1.6, 28.2, -3.9), (0.8, 1.1, 0.3), 'dark')),
        *head])
    arm_r, arm_l = pair('arm', (5, 22.6, 0), [
        cube('shoulder', (6, 21.4, 0), (3.8, 4.4, 4.2), 'coat'),
        cube('sleeve', (6, 17.4, 0), (3.2, 4.4, 3.6), 'coat'),
        cube('cuff', (6, 14.7, 0), (3.8, 1.4, 4.2), 'trim'),
        cube('hand', (6, 12.8, -0.1), (2.8, 2.6, 3), 'glove')])
    arm_r.children += right
    arm_l.children += left
    trunk = Bone('body', (0, 12, 0), [
        cube('torso', (0, 18, 0), (8.4, 12, 4.8), 'coat'), *body], [skull, arm_r, arm_l, Bone('tag_name', (0, tag, 0))])
    root = Bone('root', (0, 0, 0), [], [trunk, *legs])
    r, l = arm_r.name, arm_l.name
    idle = {'body': {'pos': wave(4.0, (0, breath, 0), times=2)},
            'h_head': {'rot': [(0, (0, 0, 0)), (0.9, (3, 16, 0)), (1.8, (3, 16, 0)), (2.5, (0, -14, 0)), (3.3, (0, -14, 0)),
                               (4.0, (0, 0, 0))]},
            r: {'rot': wave(4.0, (3, 0, 2))}, l: {'rot': wave(4.0, (-3, 0, -2))}}
    walk = {r: {'rot': wave(0.9, (10, 0, 0), phase=0.5)}, l: {'rot': wave(0.9, (24, 0, 0))},
            'body': {'pos': wave(0.9, (0, 0.4, 0), times=2)}}
    return root, idle, walk


def feet(trousers='trousers', boot='leather'):
    legs = pair('leg', (2.1, 12, 0), [
        cube('leg', (2.1, 8.4, 0), (3.8, 7.6, 4), trousers),
        cube('boot', (2.1, 3.2, 0), (4.2, 3.6, 4.4), boot),
        cube('toe', (2.1, 0.9, -0.7), (4.2, 1.8, 5.8), boot)])
    return legs, {legs[0].name: {'rot': wave(0.9, (26, 0, 0))}, legs[1].name: {'rot': wave(0.9, (26, 0, 0), phase=0.5)}}


def coleccionista():
    """Chistera, monóculo, bigote y una mochila que es una vitrina de tres pisos."""
    mats = {'hide': material('skin', ramp('#8a5a40', '#d8a47c', '#f6d2ae')),
            'eyes': material('flat', ramp('#d8dce0', '#f2f2ee', '#ffffff')),
            'dark': material('flat', ramp('#1a1216', '#2a1e22', '#3c2c30')),
            'hair': material('cloth', ramp('#7c7884', '#c8c4cc', '#f6f4f6')),
            'coat': material('cloth', ramp('#3c1424', '#7c2c44', '#b45a68')),
            'trim': material('metal', ramp('#6a4408', '#d09a2c', '#ffe69a')),
            'vest': material('cloth', ramp('#1c3a34', '#3c7a68', '#7cbc9c')),
            'glove': material('cloth', ramp('#a8a090', '#e8e2d2', '#ffffff')),
            'trousers': material('cloth', ramp('#221e2c', '#4a4458', '#746c84')),
            'leather': material('skin', ramp('#1c100c', '#4a2c20', '#7c5238')),
            'wood': material('wood', ramp('#3c1e10', '#83492a', '#bc7c4c')),
            'velvet': material('cloth', ramp('#180c24', '#38204c', '#5c3c74')),
            'sea': material('gem', ramp('#0c4a7c', '#2ca4dc', '#c8f4ff'), glow=8),
            'egg': material('skin', ramp('#5c1c18', '#b8483c', '#ec9474')),
            'disc': material('flat', ramp('#141014', '#2c2228', '#4c3c44')),
            'bone': material('bone', ramp('#1c1c20', '#3c3c44', '#6c6c78')),
            'gold': material('gem', ramp('#8a5608', '#f4b828', '#fff4b0'))}
    head = [cube('hair_back', (0, 27, 3.4), (8.2, 5, 1.6), 'hair'),
            *twin(cube('sideburn', (3.8, 26.6, -0.6), (0.9, 4, 3), 'hair')),
            *twin(cube('moustache', (1.7, 25.7, -4.2), (3.2, 1, 1), 'hair', axis='z', angle=-22.5)),
            *twin(cube('brow', (1.9, 29.6, -3.9), (2.4, 0.7, 0.6), 'hair')),
            cube('monocle', (-1.9, 28.2, -4.3), (2.7, 2.7, 0.4), 'trim'),
            cube('monocle_glass', (-1.9, 28.2, -4.55), (1.7, 1.7, 0.3), 'sea'),
            cube('brim', (0, 31.4, 0), (11.4, 0.9, 11.4), 'velvet'),
            cube('crown', (0, 35, 0), (7.2, 6.6, 7.2), 'velvet'),
            cube('crown_top', (0, 38.4, 0), (8, 0.9, 8), 'velvet'),
            cube('ribbon', (0, 32.6, 0), (7.6, 1.5, 7.6), 'trim'),
            cube('hat_gem', (0, 32.8, -4), (1.8, 1.8, 0.7), 'gold')]
    body = [cube('vest', (0, 17.6, -2.5), (4.6, 10.4, 0.7), 'vest'),
            *twin(cube('lapel', (2.7, 19.6, -2.7), (1.3, 7, 0.8), 'trim')),
            cube('bow', (0, 22.9, -3), (3.4, 1.5, 0.9), 'glove'),
            cube('belly', (0, 15, -3), (4.2, 4, 0.8), 'vest'),
            cube('chain', (0.9, 15.4, -3.6), (2.6, 0.5, 0.3), 'gold'),
            cube('watch', (2, 14.4, -3.6), (1.3, 1.3, 0.5), 'gold'),
            *twin(cube('tail', (2.4, 9.6, 2.4), (3.4, 6.4, 1), 'coat')),
            # La vitrina: un mueble de tres pisos abierto por detrás, con una rareza en cada hueco.
            cube('case_back', (0, 21.4, 3.5), (12, 18, 1), 'velvet'),
            *twin(cube('case_side', (6, 21.4, 6.2), (1, 18.6, 6), 'wood')),
            *[cube('shelf', (0, y, 6.2), (12.6, 1, 6), 'wood') for y in (12.4, 18.4, 24.4, 30.4)],
            cube('case_mid', (0, 21.4, 6), (0.8, 5.6, 5), 'wood'),
            cube('case_crest', (0, 31.6, 6.2), (6, 1.6, 4), 'trim'),
            cube('heart', (-3, 21.2, 6.6), (3, 3, 3), 'sea', axis='z', angle=45),
            cube('egg', (3, 20.8, 6.4), (3, 3.8, 3), 'egg'),
            cube('egg_spot', (3, 21.2, 8), (1.2, 1.4, 0.4), 'vest'),
            cube('skull_shelf', (-2.6, 26.9, 6.2), (4, 3.8, 3.8), 'bone'),
            *[cube('skull_eye', (-2.6 + d, 27, 8.2), (1, 1, 0.3), 'dark') for d in (-1, 1)],
            cube('trophy', (3, 26.6, 6.4), (2, 3, 2), 'gold'),
            cube('trophy_base', (3, 25.2, 6.4), (3, 0.8, 2.6), 'leather'),
            cube('disc', (-2.6, 15.3, 6.6), (4.6, 4.6, 0.7), 'disc'),
            cube('disc_label', (-2.6, 15.3, 7.05), (1.6, 1.6, 0.4), 'egg'),
            cube('box', (3, 14.4, 6.4), (3.6, 2.8, 3.4), 'trim'),
            *twin(cube('strap', (3.4, 19, -2.6), (0.9, 9.6, 0.7), 'leather'))]
    cane = Bone('cane', (6, 12.8, -0.8), [
        cube('cane', (6, 6.8, -1.9), (0.9, 12.8, 0.9), 'wood'), cube('cane_top', (6, 13.8, -1.9), (1.9, 1.9, 1.9), 'gold'),
        cube('cane_tip', (6, 0.7, -1.9), (1.2, 1.2, 1.2), 'trim')])
    legs, steps = feet()
    root, idle, walk = figure('coleccionista', mats, head, body, [cane], [], legs, 43)
    return Creature('rpgroll_coleccionista', [root], mats, hitbox=(0.8, 2.4),
                    anims={'idle': Anim(4.0, tracks=idle), 'walk': Anim(0.9, tracks={**walk, **steps})})


def profundidades():
    """Armadura vieja y desparejada, yelmo abierto, barba, un farol encendido y el petate con armas de otros."""
    mats = {'hide': material('skin', ramp('#4c4440', '#94867c', '#c8bcb0')),
            'eyes': material('flat', ramp('#ffb83c', '#ffdc7c', '#fff6cc'), glow=12),
            'dark': material('flat', ramp('#100e10', '#1c181a', '#2c2628')),
            'hair': material('cloth', ramp('#403c40', '#787278', '#b0aab0')),
            'coat': material('cloth', ramp('#20242c', '#424a58', '#6c7688')),
            'trim': material('skin', ramp('#2a1810', '#5c3c28', '#8c6444')),
            'glove': material('skin', ramp('#24160e', '#54382a', '#84604a')),
            'trousers': material('cloth', ramp('#201c18', '#463e34', '#6e6454')),
            'leather': material('skin', ramp('#1a100a', '#422a1c', '#70503a')),
            'steel': material('metal', ramp('#282c34', '#6c7480', '#b8c0cc')),
            'rust': material('metal', ramp('#40200f', '#8c4c28', '#cc8450'), cell=2),
            'cape': material('cloth', ramp('#34100e', '#6c2820', '#9c4a38')),
            'wood': material('wood', ramp('#2c1a0e', '#62432a', '#947048')),
            'iron': material('metal', ramp('#14161a', '#363a44', '#6c7280')),
            'flame': material('flat', ramp('#ff9a24', '#ffd45c', '#fffbd8'), glow=15)}
    head = [cube('helm', (0, 31, 0.2), (8.8, 3, 8.8), 'steel'),
            cube('helm_top', (0, 32.9, 0.2), (6.4, 1.4, 6.6), 'steel'),
            cube('helm_ridge', (0, 33.2, 0.2), (1.2, 2.2, 8), 'rust'),
            cube('helm_back', (0, 27.6, 4), (8.6, 4.6, 1.2), 'steel'),
            *twin(cube('cheek', (4.1, 27.2, -0.4), (1, 5.2, 6.4), 'rust')),
            cube('nasal', (0, 28.6, -4.5), (1.1, 3.6, 0.6), 'rust'),
            cube('horn', (4.9, 32, 0), (2.4, 1.6, 1.6), 'hide', axis='z', angle=22.5),
            cube('horn_tip', (6.3, 33.4, 0), (1.1, 2.4, 1.1), 'hide'),
            cube('horn_broken', (-4.7, 31.8, 0), (1.6, 1.6, 1.6), 'hide'),
            cube('beard', (0, 23.9, -3.6), (6.4, 3.8, 1.6), 'hair'),
            cube('beard_tip', (0, 21.4, -3.7), (3.6, 2.6, 1.3), 'hair')]
    body = [cube('plate', (0, 19.4, -0.1), (9.2, 7.6, 5.8), 'steel'),
            cube('plate_patch', (-2.2, 18, -3.1), (3.2, 3, 0.5), 'rust'),
            cube('plate_dent', (2.4, 20.8, -3.1), (2.4, 1.4, 0.5), 'iron'),
            cube('belt', (0, 13.6, 0), (9, 1.8, 5.6), 'leather'),
            cube('buckle', (0, 13.6, -3), (2, 2, 0.5), 'rust'),
            cube('skirt', (0, 11, -2.4), (5.4, 4, 0.8), 'cape'),
            *twin(cube('tasset', (3.7, 11, -1.2), (2.2, 4.2, 3.8), 'steel')),
            cube('pauldron', (6.4, 23, 0), (5.2, 2.6, 5.8), 'steel'),
            cube('pauldron_spike', (7.6, 24.8, 0), (1.4, 1.8, 1.4), 'rust'),
            cube('pauldron_old', (-6.1, 22.8, 0), (4.6, 2.2, 5.2), 'rust'),
            cube('cape', (0, 14.6, 3), (9.4, 17, 0.9), 'cape'),
            *[cube('cape_rag', (x, 5, 3), (2, h, 0.8), 'cape') for x, h in ((-3.4, 4), (-0.6, 2.6), (2.6, 5))],
            cube('pack', (0, 18, 5.6), (7.4, 8, 4.6), 'leather'),
            cube('pack_flap', (0, 21.6, 5.8), (7.9, 1.6, 5.2), 'trim'),
            cube('bedroll', (0, 24, 5.6), (10.4, 3, 3.2), 'coat'),
            *[cube('bedroll_tie', (x, 24, 5.6), (0.9, 3.4, 3.6), 'leather') for x in (-3.2, 3.2)],
            cube('sword', (-2.6, 28.6, 5.4), (0.8, 5.4, 2), 'steel'), cube('sword_guard', (-2.6, 31, 5.4), (1.2, 0.9, 4.4), 'rust'),
            cube('sword_grip', (-2.6, 32.6, 5.4), (0.9, 2.6, 0.9), 'leather'),
            cube('axe_handle', (2.6, 29.6, 5.4), (0.9, 9, 0.9), 'wood'),
            cube('axe_head', (3.4, 32.6, 5.4), (3, 3.2, 0.9), 'steel')]
    lantern = Bone('lantern', (6, 12.4, -1.6), [
        cube('ring', (6, 11, -1.6), (0.6, 2, 2.2), 'iron'), cube('lid', (6, 9.6, -1.6), (4.2, 1, 4.2), 'iron'),
        cube('lid_top', (6, 10.3, -1.6), (2.4, 0.8, 2.4), 'rust'), cube('flame', (6, 7, -1.6), (2.6, 4.4, 2.6), 'flame'),
        *[cube('bar', (6 + x, 7, -1.6 + z), (0.7, 4.6, 0.7), 'iron') for x in (-1.6, 1.6) for z in (-1.6, 1.6)],
        cube('base', (6, 4.4, -1.6), (4.2, 1, 4.2), 'iron')])
    legs, steps = feet()
    for leg, x, metal in ((legs[0], 2.1, 'steel'), (legs[1], -2.1, 'rust')):
        leg.parts.append(cube('greave', (x, 6.2, -2.3), (3.4, 4.4, 0.8), metal))
    root, idle, walk = figure('profundidades', mats, head, body, [lantern], [], legs, 38)
    arm = root.children[0].children[1].name
    # Lleva el farol por delante, para ver dónde pisa.
    idle[arm] = {'rot': wave(4.0, (4, 0, 2))}
    idle['lantern'] = {'rot': wave(4.0, (7, 0, 5), times=2)}
    walk['lantern'] = {'rot': wave(0.9, (14, 0, 6))}
    return Creature('rpgroll_mercader_profundidades', [root], mats, hitbox=(0.8, 2.1),
                    anims={'idle': Anim(4.0, tracks=idle), 'walk': Anim(0.9, tracks={**walk, **steps})})


def vacio():
    """Flota y no tiene pies: la túnica se deshace en jirones. Capucha sin cara, un ojo del End en el pecho y monedas en órbita."""
    mats = {'hide': material('flat', ramp('#06040c', '#0c0818', '#181028')),
            'eyes': material('flat', ramp('#c84cf4', '#f0a4ff', '#ffecff'), glow=15),
            'dark': material('flat', ramp('#c84cf4', '#f0a4ff', '#ffecff'), glow=15),
            'coat': material('cloth', ramp('#140c28', '#342058', '#5c4088')),
            'trim': material('metal', ramp('#4c3a18', '#a88c4c', '#f0dc9c')),
            'glove': material('bone', ramp('#6c6480', '#b8b0c8', '#f0ecf8')),
            'hood': material('cloth', ramp('#0c0818', '#22143c', '#442c68')),
            'shell': material('skin', ramp('#5c3c5c', '#986c98', '#d0a8cc'), cell=2),
            'pearl': material('gem', ramp('#0c6a5a', '#3ce0b8', '#e4fff4'), glow=15),
            'coin': material('metal', ramp('#3a1c64', '#8c50cc', '#e0b4ff'), glow=8),
            'mist': material('cloth', ramp('#2c1454', '#6434a4', '#a878e0'), glow=6)}
    head = [cube('hood_top', (0, 32, 0.6), (9.6, 1.6, 9.4), 'hood'),
            cube('hood_back', (0, 27.6, 4.6), (9.6, 8.6, 1.4), 'hood'),
            *twin(cube('hood_side', (4.5, 27.6, 0.4), (1.1, 8.6, 8.4), 'hood')),
            cube('hood_peak', (0, 32.2, 4.8), (5.4, 3, 3), 'hood'),
            cube('hood_tail', (0, 30.6, 7), (3, 2.6, 2.6), 'hood'),
            cube('rim_top', (0, 32, -4.4), (10, 1, 0.9), 'trim'),
            *twin(cube('rim_side', (4.7, 27.6, -4.2), (0.9, 8.4, 0.9), 'trim')),
            # Una corona de conchas de shulker, partida.
            *twin(cube('crown', (3, 34, 0.4), (2.4, 2.6, 5), 'shell', axis='z', angle=-22.5)),
            cube('crown_pearl', (0, 34.2, -2), (2, 2, 2), 'pearl', axis='y', angle=45)]
    body = [cube('mantle', (0, 23, 0), (11, 2.8, 7), 'hood'),
            cube('mantle_trim', (0, 21.4, 0), (11.4, 0.8, 7.4), 'trim'),
            cube('eye_ring', (0, 18.4, -2.8), (4, 4, 0.8), 'trim', axis='z', angle=45),
            cube('eye_core', (0, 18.4, -3.3), (2.4, 2.4, 0.6), 'pearl', axis='z', angle=45),
            cube('sash', (0, 13.4, 0), (9, 1.8, 5.4), 'trim'),
            cube('cloak', (0, 15.6, 3.3), (9.6, 13, 1), 'hood'),
            cube('robe', (0, 10.6, 0), (8.8, 4.4, 5.4), 'coat')]
    # Los jirones: cada uno se mece por su cuenta y ninguno toca el suelo.
    rags = [Bone(f'rag{i}', (x, 9, z), [cube('rag', (x, 9 - h / 2, z), (w, h, 1.8), 'coat'),
                                        cube('rag_tip', (x, 8.4 - h, z), (w * 0.6, 2.2, 1.2), 'mist')])
            for i, (x, z, w, h) in enumerate(((-2.9, -1.6, 2.8, 4.2), (0, -1.9, 2.8, 5.4), (2.9, -1.6, 2.8, 3.8),
                                              (-2.8, 1.6, 2.8, 5), (0.2, 1.8, 2.8, 4), (2.9, 1.6, 2.8, 5.6)))]
    core = Bone('core', (0, 9, 0), [cube('core', (0, 6.6, 0), (4, 4.6, 2.4), 'mist')])
    ring = Bone('coins', (0, 17, 0), [
        cube('coin', (0, 17, -11), (2.6, 2.6, 0.7), 'coin'), cube('coin_eye', (0, 17, -11), (1, 1, 1), 'pearl'),
        cube('coin', (11, 19, 0), (0.7, 2.6, 2.6), 'coin'), cube('coin_eye', (11, 19, 0), (1, 1, 1), 'pearl'),
        cube('coin', (0, 15, 11), (2.6, 2.6, 0.7), 'coin'), cube('coin_eye', (0, 15, 11), (1, 1, 1), 'pearl'),
        cube('coin', (-11, 18, 0), (0.7, 2.6, 2.6), 'coin'), cube('coin_eye', (-11, 18, 0), (1, 1, 1), 'pearl')])
    root, idle, walk = figure('vacio', mats, head, body, [], [], [ring], 40)
    trunk = root.children[0]
    trunk.children += [core, *rags]
    r, l = trunk.children[1].name, trunk.children[2].name

    def float_anim(length, lean, reach, sway):
        tracks = {'body': {'pos': wave(length, (0, 1, 0), base=(0, 4, 0)), 'rot': [(0, (lean, 0, 0)), (length, (lean, 0, 0))]},
                  'h_head': {'rot': idle['h_head']['rot'] if length == 4.0 else [(0, (-lean, 0, 0)), (length, (-lean, 0, 0))]},
                  r: {'rot': [(0, (-reach, 0, 6)), (length / 2, (-reach - 8, 0, 10)), (length, (-reach, 0, 6))]},
                  l: {'rot': [(0, (-reach - 8, 0, -10)), (length / 2, (-reach, 0, -6)), (length, (-reach - 8, 0, -10))]}}
        for i, rag in enumerate(rags):
            tracks[rag.name] = {'rot': wave(length, (sway, 0, sway / 2), phase=i / 6)}
        return tracks

    float_idle, glide = float_anim(4.0, 0, 28, 9), float_anim(1.6, 12, 14, 16)
    up = [(0, (0, 4, 0))]
    float_idle['coins'] = {'rot': spin(4.0), 'pos': up}
    glide['coins'] = {'rot': spin(1.6), 'pos': up}
    return Creature('rpgroll_mercader_vacio', [root], mats, hitbox=(0.8, 2.3),
                    anims={'idle': Anim(4.0, tracks=float_idle), 'walk': Anim(1.6, tracks=glide)})


MODELS = [coleccionista(), profundidades(), vacio()]
