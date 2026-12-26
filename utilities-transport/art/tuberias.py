"""
Arte de RPGRoll-Utilities-Transport (Fase 5A). Desde la raíz del repo:

    python utilities-transport/art/tuberias.py [carpeta de vistas previas]

- La tubería y el interruptor van, como los cables, en un solo items/<id>.json de tipo minecraft:composite: un núcleo y seis
  brazos con condición sobre custom_model_data (N, S, E, W, UP, DOWN). El interruptor tiene dos núcleos, abierto
  (transport_switch_on) y cerrado (transport_switch), y los brazos de la tubería.
- Extractor, insertador y nodo son de un bloque con el frente (su cofre) al sur; el display los gira. Las flechas de los lados
  dicen el sentido: naranjas, del cofre a la red; azules, de la red al cofre. En marcha se encienden.
- La tarjeta del filtro y el medidor de flujo son ítems de la base y van a su pack.

Los materiales, las piezas comunes y las comprobaciones son las de las máquinas.
"""
import json
import os
import shutil
import sys
from concurrent.futures import ProcessPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..'))
sys.path.insert(0, os.path.join(ROOT, 'utilities-machines', 'art'))
sys.path.insert(0, os.path.join(ROOT, 'utilities', 'art', 'fase4'))
sys.dont_write_bytecode = True

import maquinas  # noqa: E402
from maquinas import *  # noqa: E402,F403
from maquinas import ALL, disc, mesas  # noqa: E402
import mejoras  # noqa: E402
import energia  # noqa: E402
from energia import ARMS, AUTHOR, NAMESPACE, TITLE, _arm_box, _pipe, energy_meter, flat_item  # noqa: E402,F401

# Después de importar: las máquinas traen sus propios HERE, MODULE, OUT y PACK.
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..'))
BASE = os.path.join(ROOT, 'utilities', 'src', 'main', 'resources', 'resourcepack')
PACK = os.path.join(HERE, '..', 'src', 'main', 'resources', 'resourcepack')
OUT = os.path.join(HERE, '..', 'build', 'arte-fase5a')
PACK_YML = """# Modelos de RPGRoll-Utilities-Transport, generados con utilities-transport/art/tuberias.py (skill minecraft-models).
id: rpgroll-utilities-transport
name: rpgroll-utilities-transport
version: '1.0'
author: 'RPGRoll'
namespace: rpgroll_utilities
priority: 27
description: 'Modelos de RPGRoll-Utilities-Transport'
"""

mat('tin', 'metal', ramp('#39434c', '#93a1ad', '#eef5fa'))
mat('tin_plate', 'plate', ramp('#39434c', '#8593a0', '#d6e2ea'), panel=6)
mat('orange', 'metal', ramp('#4a1a04', '#d8681c', '#ffc08a'))
mat('orange_on', 'energy', ramp('#a03c00', '#ff9a30', '#fff0c0'), glow=13, cycles=1.0)
mat('sky', 'metal', ramp('#08244a', '#2c78c8', '#a4d4ff'))
mat('sky_on', 'energy', ramp('#0c4a9c', '#4cb8ff', '#ecfaff'), glow=13, cycles=1.0)
mat('mouth', 'flat', ramp('#040405', '#0b0c0f', '#17191d'), tone=3)
mat('lamp_open', 'gem', ramp('#0c4a14', '#40e060', '#eaffea'), glow=13)
mat('lamp_closed', 'gem', ramp('#4a0606', '#e03028', '#ffd0c0'), glow=11)
mat('enamel_violet', 'flat', ramp('#22103c', '#6a3ca8', '#c4a0f4'), tone=3)
mat('symbol_violet', 'metal', ramp('#7a4ac0', '#dcb8ff', '#fcf4ff'), glow=6)

CORE = 7.0
RADIUS = 2.3


# ================================================================ tubería e interruptor

def arm(n):
    """Un brazo, del núcleo al borde: tubo de estaño con una brida de latón en la junta."""
    start = CORE / 2 - 0.4
    return _pipe('pipe', n, RADIUS, start, 7.9, 'tin') + [_arm_box('flange', n, 6.0, 7.1, 8, 'brass')]


def pipe_core():
    """Dado de estaño con un aro de latón en cada arista."""
    parts = [box('core', (8, 8, 8), (CORE - 0.6,) * 3, 'tin_plate')]
    return parts + energia.cage(8 - CORE / 2, 8 + CORE / 2, 1.1, 'brass')


def switch_core(opened):
    """Un dado más ancho con una lámpara por cara, verde o roja, y encima una palanca que se tumba al cerrar."""
    c = 8.4
    parts = [box('core', (8, 8, 8), (c - 0.6,) * 3, 'black_steel')] + energia.cage(8 - c / 2, 8 + c / 2, 1.2, 'iron')
    lamp = 'lamp_open' if opened else 'lamp_closed'
    for k in range(3):
        for s in (-1, 1):
            at, size = [8.0, 8.0, 8.0], [3.0, 3.0, 3.0]
            at[k] += s * (c / 2 - 0.1)
            size[k] = 0.7
            if (k, s) != (1, 1):
                parts.append(box('lamp', at, size, lamp))
    top = 8 + c / 2
    parts += [box('mount', (8, top + 0.2, 8), (4.2, 0.9, 4.2), 'iron'), box('pivot', (8, top + 0.9, 8), (3.4, 1.0, 1.4), 'brass')]
    tilt = 0 if opened else 67.5
    parts.append(Part('lever', (7.5, top + 0.9, 7.55), (8.5, top + 4.4 - (0 if opened else 0.6), 8.45), 'iron', r=(0, 0, tilt),
                      origin=(8, top + 0.9, 8)))
    parts.append(Part('knob', (7.0, top + 3.0, 7.05), (9.0, top + 4.8 - (0 if opened else 0.6), 8.95), 'red', r=(0, 0, tilt),
                      origin=(8, top + 0.9, 8)))
    return parts


def piece(ident, parts, name, gui=None):
    it = Item(ident, parts, M, style='furniture', base='paper', name=name, density=1)
    if gui:
        it.display['gui']['scale'] = [gui] * 3
    return it


def straight():
    return arm((1, 0, 0)) + arm((-1, 0, 0))


def pipes():
    name = 'Tubería de objetos'
    out = [piece('pipe_item', pipe_core(), name)]
    out += [piece('pipe_item/arm_' + key, arm(n), name) for key, n in ARMS]
    out.append(piece('pipe_item/item', pipe_core() + straight(), name, 0.9))
    for ident, opened in (('transport_switch', False), ('transport_switch_on', True)):
        out.append(piece(ident, switch_core(opened), 'Interruptor'))
    out.append(piece('transport_switch/item', switch_core(True) + straight(), 'Interruptor', 0.85))
    return out


def model(path):
    return {'type': 'minecraft:model', 'model': '%s:item/%s' % (NAMESPACE, path)}


def definition(core, item):
    """Como los cables: en el mundo (contexto none), el núcleo; en la mano y el inventario, la pieza recta."""
    first = {'type': 'minecraft:select', 'property': 'minecraft:display_context',
             'cases': [{'when': 'none', 'model': model(core)}], 'fallback': model(item)}
    arms = [{'type': 'minecraft:condition', 'property': 'minecraft:custom_model_data', 'index': i,
             'on_true': model('pipe_item/arm_' + key), 'on_false': {'type': 'minecraft:empty'}}
            for i, (key, _) in enumerate(ARMS)]
    return {'model': {'type': 'minecraft:composite', 'models': [first] + arms}}


# ================================================================ extractor, insertador y nodo

def arrow(u, v, up, m, s=1.0, base=0.0):
    """Punta de flecha en la cara sur, hacia +v si `up`: dos barras a 45 grados."""
    d = 1 if up else -1
    return [rel('arrow', u + k * 1.35 * s, v - d * 0.1, 4.4 * s, 1.5 * s, 0.7 + 0.05 * (k > 0), m, base, -45 * k * d) for k in (-1, 1)]


def flow(kind, on):
    """Dos flechas por dibujo. v va del frente del bloque (0) al fondo (16): naranjas hacia el fondo, azules hacia el frente."""
    out, back = ('orange_on' if on else 'orange'), ('sky_on' if on else 'sky')
    if kind == 'extractor':
        return arrow(8, 9.6, True, out) + arrow(8, 5.4, True, out)
    if kind == 'inserter':
        return arrow(8, 10.6, False, back) + arrow(8, 6.4, False, back)
    return arrow(5.0, 8, True, out, 0.85) + arrow(11.0, 8, False, back, 0.85)


# De la cara sur a cada lado, con +v del dibujo hacia el fondo del bloque (-z)
TO_BACK = {'up': rot(x=-90), 'down': matmul(rot(z=180), rot(x=-90)), 'east': matmul(rot(z=-90), rot(x=-90)), 'west': matmul(rot(z=90), rot(x=-90))}


def end(kind, on):
    """Caja de estaño: delante, una boca con embudo; detrás, la brida de la tubería; a los lados, el sentido."""
    color = {'extractor': 'orange', 'inserter': 'sky', 'transfer_node': 'violet'}[kind]
    parts = shell('tin', {**sides('tin_plate'), 'up': 'tin_plate', 'down': 'tin_plate', 'south': 'mouth'})
    for side, turn in TO_BACK.items():
        parts += _turned(flow(kind, on), turn)
    # El frente: marco de su color y un embudo que se cierra hacia dentro
    parts += [rel('rim', 8, v, 14.4, 1.8, 0.8, color) for v in (1.7, 14.3)]
    parts += [rel('rim', u, 8, 1.8, 10.8, 0.75, color) for u in (1.7, 14.3)]
    parts += [rel('hopper', 8, v, 9.4, 1.5, 0.4, 'iron') for v in (4.0, 12.0)]
    parts += [rel('hopper', u, 8, 1.5, 6.5, 0.35, 'iron') for u in (4.0, 12.0)]
    if on:
        parts.append(rel('glow', 8, 8, 4.6, 4.6, 0.2, {'extractor': 'orange_on', 'inserter': 'sky_on', 'transfer_node': 'sky_on'}[kind]))
    # Detrás, la junta con la red
    back = disc('flange', 8, 8, 7.4, 0.8, 'brass') + disc('hole', 8, 8, 4.4, 0.95, 'mouth')
    parts += on_side('north', back)
    names = {'extractor': 'Extractor', 'inserter': 'Insertador', 'transfer_node': 'Nodo de transferencia'}
    # Gira hacia los seis lados: el relieve es el mismo en todos, también abajo, donde queda dentro del suelo
    it = piece(kind + ('_on' if on else ''), parts, names[kind])
    lo, hi = it.bounds()
    assert min(lo) >= -1.05 and max(hi) <= 17.05, '%s se mete en el bloque de al lado: %s..%s' % (it.id, lo, hi)
    x, y, z = it.display['gui']['rotation']
    it.display['gui']['rotation'] = [x, (y + 180) % 360, z]  # el icono enseña la boca
    return it


def _turned(parts, turn):
    rotate_parts(parts, turn, (8, 8, 8))
    return parts


# ================================================================ ítems de la base

def filter_advanced():
    """La placa de las mejoras, en violeta, con un embudo."""
    rows = [((8, 11.6, 9.2), (7.6, 1.5, 0.7), None), ((8, 10.0, 9.22), (5.4, 1.5, 0.7), None), ((8, 8.4, 9.24), (3.2, 1.5, 0.7), None),
            ((8, 6.2, 9.2), (1.5, 3.4, 0.7), None)]
    return mejoras.plate('filter_advanced', 'violet', rows)


def flow_meter():
    """El medidor de energía con la caja de estaño y, en vez de aguja, dos flechas."""
    it = energy_meter()
    swap = {'polished': 'tin', 'red_wire': 'sky', 'coil': 'orange'}
    parts = [p for p in it.parts if p.name not in ('needle', 'pin', 'tick')]
    for p in parts:
        p.mat = swap.get(p.mat, p.mat)
    for x, up, m in ((6.4, True, 'sky'), (9.6, False, 'orange')):
        d = 1 if up else -1
        parts.append(box('shaft', (x, 7 - d * 0.4, 9.85), (0.9, 3.4, 0.2), m))
        parts += [box('tip', (x + k * 0.55, 7 + d * 1.5, 9.9 + 0.03 * k), (1.9, 0.8, 0.2), m, r=(0, 0, -45 * k * d)) for k in (-1, 1)]
    return flat_item('flow_meter', parts, 'Medidor de flujo')


def ends():
    return [end(k, on) for k in ('extractor', 'inserter', 'transfer_node') for on in (False, True)]


def handheld():
    return [filter_advanced(), flow_meter()]


def models():
    return pipes() + ends() + handheld()


def junctions():
    """La tubería suelta, recta, en esquina, en T y con los seis; el interruptor abierto y cerrado en una recta."""
    arms = dict(ARMS)
    out = []
    for keys in ((), ('e', 'w'), ('n', 'up'), ('n', 's', 'e'), tuple(arms)):
        out.append(piece('vista_' + ('_'.join(keys) or 'sola'), pipe_core() + [p for k in keys for p in arm(arms[k])], 'v'))
    return out + [piece('vista_' + ('abierto' if o else 'cerrado'), switch_core(o) + straight(), 'v') for o in (True, False)]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase5a'
    for k, n in ARMS:  # el brazo llega al borde: si no, se vería un hueco entre dos tuberías
        axis = [a for a in range(3) if n[a]][0]
        assert any((p.to[axis] == 16) if n[axis] > 0 else (p.frm[axis] == 0) for p in arm(n)), k
    for e in ends():
        mesas.check(e)
    own, base = pipes() + ends(), handheld()
    mesas.build(own, __file__, OUT, PACK)
    mesas.copy_to(base, OUT, BASE)
    folder = os.path.join(PACK, 'assets', NAMESPACE, 'items')
    for sub in ('pipe_item', 'transport_switch'):
        shutil.rmtree(os.path.join(folder, sub))
    for ident, item in (('pipe_item', 'pipe_item/item'), ('transport_switch', 'transport_switch/item'),
                        ('transport_switch_on', 'transport_switch/item')):
        with open(os.path.join(folder, ident + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(definition(ident, item), f, indent=1)
            f.write('\n')
    with open(os.path.join(PACK, 'pack.yml'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(PACK_YML)
    with ProcessPoolExecutor(3) as pool:
        list(pool.map(mesas.previews, (ends(), junctions(), base), [target] * 3, ('extremos', 'tuberias', 'mano')))
    print('Vistas previas en %s' % target)
