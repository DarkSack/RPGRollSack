"""
Arte de RPGRoll-Utilities-Storage (Fase 6A). Desde la raíz del repo:

    python utilities-storage/art/almacenes.py [carpeta de vistas previas]

- Los cuatro cofres tienen tapa, correas y cerradura al sur, y se distinguen de lejos por el color y por lo que llevan en la tapa: nada,
  un sello de oro, un diamante o un anillo violeta encendido.
- En los cajones y el barril, el objeto y la cifra los pone el plugin sobre el frente (store/BukkitFronts): ahí el modelo va liso, sin
  relieve, y solo sobresale lo que queda alrededor. Si cambias esos sitios, cámbialos en los dos.
- El controlador enseña nueve cajoncitos, uno encendido. El tanque de experiencia y las papeleras tienen apagado y encendido.

Los materiales, las piezas comunes y las comprobaciones son las de las máquinas y las tuberías.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', '..', 'utilities-transport', 'art'))
sys.dont_write_bytecode = True

import tuberias  # noqa: E402
from tuberias import *  # noqa: E402,F403
from tuberias import ALL, disc, mesas  # noqa: E402
import maquinas  # noqa: E402
from maquinas import collar, corners, frame, glazed, lamp, pointer, slab  # noqa: E402
from energia import AUTHOR, NAMESPACE, TITLE, bolts, on_side, rel, shell, sides  # noqa: E402,F401
from mesas import around, bury, table  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, '..', 'src', 'main', 'resources', 'resourcepack')
OUT = os.path.join(HERE, '..', 'build', 'arte-fase6a')
PACK_YML = """# Modelos de RPGRoll-Utilities-Storage, generados con utilities-storage/art/almacenes.py (skill minecraft-models).
id: rpgroll-utilities-storage
name: rpgroll-utilities-storage
version: '1.0'
author: 'RPGRoll'
namespace: rpgroll_utilities
priority: 28
description: 'Modelos de RPGRoll-Utilities-Storage'
"""

mat('gold', 'metal', ramp('#6a4404', '#eeb824', '#fff4b0'))
mat('gold_plate', 'plate', ramp('#6a4404', '#dca41c', '#ffe88c'), panel=6)
mat('gem_cyan', 'gem', ramp('#0c5c6c', '#4ce4ec', '#f0ffff'), glow=6)
mat('cyan', 'metal', ramp('#0c4450', '#38b8c4', '#c8fcff'))
mat('cyan_plate', 'plate', ramp('#0c4450', '#2ca4b0', '#98ecf0'), panel=6)
mat('ring_violet', 'energy', ramp('#3c1484', '#a45cff', '#f4e4ff'), glow=13, cycles=1.0)
mat('label', 'flat', ramp('#1c140c', '#2e2216', '#44342a'), tone=3)
mat('label_steel', 'flat', ramp('#14181c', '#232a30', '#343e46'), tone=3)
mat('stave', 'wood', ramp('#3a200c', '#8c5828', '#cc9858'))
mat('stave_dark', 'wood', ramp('#241206', '#5c3616', '#94683c'))
mat('bin', 'metal', ramp('#22282c', '#5c686e', '#a8b6bc'))
mat('bin_plate', 'plate', ramp('#22282c', '#525e64', '#94a2a8'), panel=8)


# ================================================================ cofres

# frente, tapa y caras, correas, cerradura
CHESTS = {'chest_iron': ('iron', 'stave', 'tin', 'iron'), 'chest_gold': ('gold', 'stave_dark', 'gold', 'gold_plate'),
          'chest_diamond': ('cyan', 'cyan_plate', 'polished', 'cyan'), 'chest_advanced': ('black_steel', 'violet_plate', 'black_steel', 'black_plate')}


def chest(ident):
    edge, face, strap, lock = CHESTS[ident]
    body = shell(edge, {s: face for s in ('north', 'south', 'east', 'west', 'up', 'down')})

    def side():
        out = [rel('seam', 8, 10.5, 11.8, 0.9, 0.12, 'dark'), rel('lip', 8, 9.6, 11.8, 0.9, 0.55, edge), rel('lip', 8, 11.4, 11.8, 0.9, 0.65, edge)]
        for u in (4.4, 11.6):
            out += [rel('strap', u, 4.7, 1.6, 8.9, 0.4, strap), rel('strap', u, 13.6, 1.6, 3.4, 0.4, strap)]
        return out

    parts = around(ALL, side) + corners('corner', 0.6, 2.1, 0.1, 9.9, edge) + corners('corner', 0.75, 2.1, 11.0, 16.6, edge)
    glow = {'chest_diamond': 'gem_cyan', 'chest_advanced': 'ring_violet'}.get(ident, 'mouth')
    parts += on_side('south', [rel('lock', 8, 10.2, 3.8, 4.6, 0.9, lock), rel('key', 8, 10.4, 1.4, 1.8, 1.0, glow)])
    parts += on_side('north', [rel('hinge', u, 10.5, 2.4, 2.4, 0.9, strap) for u in (4.4, 11.6)])
    for x in (4.4, 11.6):
        parts.append(slab('top_strap', x, 16, 8, 1.6, 0.45, 11.8, strap))
    if ident == 'chest_gold':
        parts += [slab('seal', 8, 16, 8, 4.4, 0.8, 4.4, 'gold_plate'), slab('seal_top', 8, 16.8, 8, 2.2, 0.4, 2.2, 'gold')]
    elif ident == 'chest_diamond':
        parts += [box('setting', (8, 16.3, 8), (4.6, 0.6, 4.6), 'polished', r=(0, 45, 0)), box('gem', (8, 16.8, 8), (3.0, 1.3, 3.0), 'gem_cyan', r=(0, 45, 0))]
    elif ident == 'chest_advanced':
        parts += collar('ring', (8, 8), 2.9, 0.9, 16, 16.8, 'ring_violet') + [slab('core', 8, 16, 8, 2.2, 1.1, 2.2, 'polished')]
        parts += around(ALL, lambda: [rel('line', u, 5.0, 0.6, 7.0, 0.3, 'ring_violet') for u in (6.9, 9.1)])
    return body, parts


# ================================================================ cajones

def drawer(edge, face, panel, front, extra=None, top='planks'):
    """Un mueble con el frente al sur: el hueco, liso y oscuro para que resalten el objeto y la cifra."""
    body = shell(edge, {'south': panel, **{s: face for s in ('north', 'east', 'west')}, 'up': top, 'down': face})
    parts = on_side('south', front)
    # por fuera del hueco y de la cifra: los dos lados y arriba
    parts += on_side('south', [rel('rail', u, 8, 1.0, 15.6, 0.9, edge) for u in (0.75, 15.25)] + [rel('rail', 8, 15.25, 13.4, 1.1, 0.9, edge)])
    parts += on_side('north', bolts([(u, v) for u in (3.2, 12.8) for v in (3.2, 12.8)], d=0.5, s=0.9))
    return body, parts + (extra or [])


def drawer_single():
    trim = around(('east', 'west'), lambda: frame('panel', 4, 4, 12, 12, 0.9, 0.4, 'oak_dark'))
    return drawer('oak_dark', 'planks', 'label', [rel('handle', 8, 13.9, 4.6, 0.9, 1.0, 'iron')], trim)


def drawer_multi():
    cross = [rel('divider', 8, 7.6, 0.9, 13.6, 0.8, 'oak_dark'), rel('divider', 8, 7.4, 12.2, 0.8, 0.7, 'oak_dark'), rel('boss', 8, 7.4, 1.6, 1.6, 1.0, 'brass')]
    trim = around(('east', 'west'), lambda: [rel('band', 8, 8, 11.8, 0.9, 0.4, 'oak_dark'), rel('band', 8, 8, 0.9, 11.8, 0.45, 'oak_dark')])
    return drawer('copper', 'planks', 'label', cross, trim)


def drawer_compacting():
    split = [rel('divider', 8, 7.2, 12.2, 0.8, 0.8, 'steel'), rel('divider', 8, 4.0, 0.9, 5.6, 0.7, 'steel')]
    split += [rel('piston', u, 11.8, 1.6, 4.2, 0.75, 'steel') for u in (3.4, 12.6)]

    def press():  # dos platos que aprietan un bloque
        out = [rel('cube', 8, 8, 3.4, 3.4, 0.7, 'cobble')]
        for k in (-1, 1):
            out += [rel('plate', 8, 8 + k * 2.8, 6.4, 1.2, 0.8, 'green'), rel('ram', 8, 8 + k * 4.4, 1.8, 2.0, 0.6, 'polished')]
        return out
    return drawer('steel', 'steel_plate', 'label_steel', split, around(('east', 'west'), press), 'steel_plate')


def barrel_mass():
    """Barril de duelas con tres aros gruesos; el frente queda libre entre los aros de los lados."""
    body = shell('black_steel', {'south': 'label', **{s: 'stave' for s in ('north', 'east', 'west')}, 'up': 'walnut_end', 'down': 'walnut_end'})
    hoops = around(('north', 'east', 'west'), lambda: [rel('hoop', 8, v, 15.4, 1.6, 0.7, 'black_steel') for v in (3.2, 8.0, 12.8)]
                   + bolts([(u, v) for u in (3.4, 12.6) for v in (3.2, 8.0, 12.8)], d=1.0, s=0.8))
    front = [rel('hoop', u, v, 2.2, 1.6, 0.9, 'black_steel') for u in (1.6, 14.4) for v in (3.2, 8.0, 12.8)] + [rel('rim', 8, 14.6, 11.6, 1.4, 0.9, 'black_steel')]
    parts = hoops + on_side('south', front) + collar('lid', (8, 8), 7.2, 1.4, 16, 17.0, 'black_steel') + [slab('bung', 8, 16, 8, 3.2, 1.0, 3.2, 'oak_dark')]
    return body, parts


def drawer_controller():
    """Nueve cajoncitos con tirador; el del centro, encendido."""
    def face():
        out = []
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                lit = i == j == 0
                out += [rel('small', 8 + i * 3.8, 8 + j * 3.8, 3.2, 3.2, 0.5, 'cell_lit' if lit else 'planks'),
                        rel('knob', 8 + i * 3.8, 8 + j * 3.8, 1.2, 0.8, 0.85, 'polished' if lit else 'brass')]
        return out
    body = shell('black_steel', {s: 'mouth' for s in ALL + ('up', 'down')} if isinstance(ALL, tuple) else {s: 'mouth' for s in list(ALL) + ['up', 'down']})
    parts = around(list(ALL) + ['up'], face) + corners('corner', 0.6, 2.0, 0.1, 2.2, 'copper') + corners('corner', 0.6, 2.0, 13.8, 16.6, 'copper')
    return body, parts


mat('cell_lit', 'energy', ramp('#0c6424', '#3ce070', '#e4ffe8'), glow=13, cycles=1.0)


# ================================================================ tanque de experiencia y papeleras

def tank_xp(on):
    """Vidrio casi entero en marco de latón, con el líquido verde, y un orbe en la tapa."""
    xp = 'xp_on' if on else 'xp_off'
    face = ('black_plate', [(3, 3, 13, 13, xp)])
    body = shell('brass', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        return glazed(3, 3, 13, 13, 'brass') + [rel('mark', 11.6, v, 1.6, 0.5, 0.9, 'polished') for v in (5.0, 8.0, 11.0)]
    parts = around(ALL, front) + corners('corner', 0.5, 2.0, 0.1, 2.6, 'black_steel') + corners('corner', 0.5, 2.0, 13.4, 16.2, 'black_steel')
    parts += [slab('dais', 8, 16, 8, 10.0, 0.8, 10.0, 'brass')] + collar('bowl', (8, 8), 3.6, 0.9, 16.8, 18.0, 'black_steel')
    y = 19.4
    return body, parts + [box('orb', (8, y, 8), s, xp) for s in ((4.4, 2.8, 2.7), (2.8, 4.4, 2.9), (2.6, 2.7, 4.4), (3.6, 3.6, 3.5))]


def trash(kind, on):
    """Cubo de chapa con nervios y la boca arriba. Dentro del marco de cada lado, qué se traga."""
    light = {'item': ('red', 'lamp_closed'), 'fluid': ('blue', 'line_fluid'), 'energy': ('element', 'element_on')}[kind][on]
    body = shell('bin', {**sides('bin_plate'), 'up': 'mouth', 'down': 'bin_plate'})

    def side():
        out = [rel('rib', u, 7.0, 1.0, 9.6, 0.5, 'bin') for u in (3.0, 13.0)] + [rel('brow', 8, 13.0, 11.8, 1.6, 0.8, 'hazard')]
        out.append(rel('sign', 8, 6.8, 7.4, 7.8, 0.25, 'mouth'))
        if kind == 'item':  # un aspa
            return out + [rel('cross', 8, 6.8, 7.0, 1.6, 0.6, light, a=45), rel('cross', 8, 6.8, 7.0, 1.6, 0.66, light, a=-45)]
        if kind == 'fluid':  # una gota, a píxeles
            return out + [rel('drop', 8, 5.6, 4.2, 3.0, 0.6, light), rel('drop', 8, 5.6, 2.8, 4.4, 0.65, light), rel('drop', 8, 8.0, 1.8, 2.6, 0.62, light),
                          rel('drop', 8, 9.6, 0.9, 1.4, 0.58, light)]
        return out + [rel('coil', 8, v, 6.0, 0.9, 0.6, light) for v in (4.2, 5.9, 7.6, 9.3)] + [rel('rod', u, 6.8, 0.7, 6.8, 0.75, 'polished') for u in (5.4, 10.6)]
    parts = around(ALL, side) + corners('corner', 0.5, 2.0, 0.1, 15.0, 'bin')
    parts += collar('mouth_rim', (8, 8), 8.0, 1.8, 16, 17.4, 'bin')
    if kind == 'item':  # la tapa, abierta hacia atrás
        parts += [box('lid', (8, 18.4, 2.6), (12.4, 0.9, 5.4), 'bin_plate', r=(45, 0, 0)), box('lid_grip', (8, 19.6, 2.4), (4.0, 0.8, 0.9), 'red', r=(45, 0, 0))]
    elif kind == 'fluid':  # una rejilla de desagüe
        parts += [slab('grate', x, 16, 8, 0.9, 0.9, 12.4, 'polished') for x in (4.0, 6.7, 9.3, 12.0)] + [slab('grate_bar', 8, 16, 8, 12.4, 0.6, 1.0, 'blue')]
    else:  # tres resistencias
        parts += [slab('heater', 8, 16.2, z, 12.0, 1.0, 1.4, light) for z in (4.6, 8.0, 11.4)] + [slab('holder', x, 16, 8, 0.9, 1.4, 9.6, 'polished') for x in (3.4, 12.6)]
    return body, parts


NAMES = {'chest_iron': 'Cofre de hierro', 'chest_gold': 'Cofre de oro', 'chest_diamond': 'Cofre de diamante', 'chest_advanced': 'Cofre avanzado',
         'drawer_single': 'Cajón', 'drawer_multi': 'Cajón de cuatro', 'drawer_compacting': 'Cajón compactador', 'barrel_mass': 'Barril',
         'drawer_controller': 'Controlador de cajones', 'tank_xp': 'Tanque de experiencia', 'trash_item': 'Papelera de objetos',
         'trash_fluid': 'Papelera de fluidos', 'trash_energy': 'Papelera de energía'}


def make(ident):
    name = ident.replace('_on', '')
    on = ident != name
    if name in CHESTS:
        made = chest(name)
    elif name == 'tank_xp':
        made = tank_xp(on)
    elif name.startswith('trash_'):
        made = trash(name[6:], on)
    else:
        made = globals()[name]()
    it = table(ident, bury(*made), NAMES[name], 4, 5)
    if name.startswith(('chest', 'drawer', 'barrel')):  # en la ranura, el frente y no la espalda
        x, y, z = it.display['gui']['rotation']
        it.display['gui']['rotation'] = [x, (y + 180) % 360, z]
    return it


def models():
    return [make(i) for i in NAMES] + [make(i + '_on') for i in ('tank_xp', 'trash_item', 'trash_fluid', 'trash_energy')]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase6a'
    all_ = models()
    for b in all_:
        mesas.check(b)
    mesas.build(all_, __file__, OUT, PACK)
    with open(os.path.join(PACK, 'pack.yml'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(PACK_YML)
    if '--sin-vistas' not in sys.argv:
        mesas.previews(all_, target, 'almacenes')
        print('Vistas previas en %s' % target)
