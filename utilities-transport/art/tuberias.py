"""
Arte de RPGRoll-Utilities-Transport (Fases 5A y 5B). Desde la raíz del repo:

    python utilities-transport/art/tuberias.py [carpeta de vistas previas]

- La tubería y el interruptor van, como los cables, en un solo items/<id>.json de tipo minecraft:composite: un núcleo y seis
  brazos con condición sobre custom_model_data (N, S, E, W, UP, DOWN). El interruptor tiene dos núcleos, abierto
  (transport_switch_on) y cerrado (transport_switch), y los brazos de la tubería.
- Los conductos, igual: cada uno con su núcleo y sus brazos. El de fluidos es azul con abrazaderas; el de experiencia, fino y verde
  encendido; el universal, una canal negra con un hilo de cada color (objetos, fluidos, experiencia y energía). La válvula es un
  dado de latón con un volante: verde y levantado abierta, rojo y bajado cerrada.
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

mat('water_glass', 'crystal', ramp('#0a2c6a', '#2f7ae0', '#b4e0ff'), glow=4)
mat('xp_glow', 'energy', ramp('#2c7a06', '#8af02c', '#f0ffb0'), glow=13, cycles=1.0)
mat('xp_gem', 'gem', ramp('#1e6a04', '#7ee62a', '#f4ffc8'), glow=13)
mat('line_item', 'flat', ramp('#6a7784', '#c6d2dc', '#ffffff'), tone=3, glow=5)
mat('line_fluid', 'flat', ramp('#0c3c9c', '#3c8cff', '#b4dcff'), tone=3, glow=7)
mat('line_xp', 'flat', ramp('#2c7a06', '#86ec2c', '#eaffb0'), tone=3, glow=7)
mat('line_energy', 'flat', ramp('#8a1c04', '#ff5a20', '#ffd0a0'), tone=3, glow=7)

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


# ================================================================ conductos y válvula

def fluid_arm(n):
    """Tubo azul gordo con dos abrazaderas de hierro."""
    start = CORE / 2 - 0.4
    return _pipe('pipe', n, 2.7, start, 7.9, 'blue') + [_arm_box('clamp', n, 6.4, 7.0, 8, 'iron'), _arm_box('clamp', n, 6.2, 4.2, 5.0, 'iron')]


def fluid_core():
    """Un bulbo de cristal azul entre dos marcos de hierro."""
    c = 7.6
    return [box('bulb', (8, 8, 8), (c - 0.7,) * 3, 'water_glass')] + energia.cage(8 - c / 2, 8 + c / 2, 1.3, 'iron')


def xp_arm(n):
    """Hilo verde encendido por dentro de tres anillos oscuros."""
    return _pipe('pipe', n, 1.35, 2.4, 7.9, 'xp_glow') + [_arm_box('ring', n, 4.4, a, b, 'black_steel') for a, b in ((3.4, 4.1), (5.4, 6.1), (7.3, 8))]


def xp_core():
    """Un orbe: tres losas cruzadas, encendidas, con una cruz oscura en cada cara."""
    a, b = 6.0, 4.0
    parts = [box('orb', (8, 8, 8), size, 'xp_gem') for size in ((a, b, b), (b, a, b), (b, b, a), (5.2, 5.2, 5.2))]
    return parts + energia.cage(8 - 3.1, 8 + 3.1, 0.8, 'black_steel')


LINES = ('line_item', 'line_fluid', 'line_xp', 'line_energy')


def universal_arm(n):
    """Canal negra; por el centro de cada lado corre un hilo de un color y la junta es de acero."""
    start, w = CORE / 2 - 0.4, 5.0
    k = [i for i in range(3) if n[i]][0]
    others = [i for i in range(3) if i != k]
    out = [_arm_box('duct', n, w, start, 7.95, 'black_steel'), _arm_box('flange', n, 6.6, 7.1, 8, 'iron')]
    for (i, s), m in zip(((others[0], 1), (others[0], -1), (others[1], 1), (others[1], -1)), LINES):
        lo, hi = energia._span(n, 1.8, start, 7.1)
        lo[i], hi[i] = 8 + s * (w / 2) - 0.25, 8 + s * (w / 2) + 0.25
        out.append(Part('line', lo, hi, m))
    return out


def universal_core():
    """Dado negro con los cuatro colores en cada cara."""
    c = 8.0
    parts = [box('core', (8, 8, 8), (c - 0.6,) * 3, 'black_plate')] + energia.cage(8 - c / 2, 8 + c / 2, 1.1, 'iron')
    for k in range(3):
        a, b = [i for i in range(3) if i != k]
        for s in (-1, 1):
            for (u, v), m in zip(((-1.35, -1.35), (1.35, -1.35), (-1.35, 1.35), (1.35, 1.35)), LINES):
                at, size = [8.0] * 3, [1.9] * 3
                at[k] += s * (c / 2 - 0.15)
                at[a] += u
                at[b] += v
                size[k] = 0.6
                parts.append(box('lamp', at, size, m))
    return parts


def valve_arm(n):
    """Tubo de latón con una brida ancha: sirve para los dos conductos."""
    return _pipe('pipe', n, 2.5, CORE / 2 - 0.4, 7.9, 'brass') + [_arm_box('flange', n, 7.2, 6.8, 8, 'iron')]


def valve_core(opened):
    """Cuerpo de latón con un vástago y su volante: abierta, verde y arriba; cerrada, rojo, bajado y girado, con una placa que tapa."""
    c = 7.8
    m, lamp = ('green', 'lamp_open') if opened else ('red', 'lamp_closed')
    parts = [box('core', (8, 8, 8), (c - 0.6,) * 3, 'brass')] + energia.cage(8 - c / 2, 8 + c / 2, 1.2, 'iron')
    for k in range(3):
        for s in (-1, 1):
            if (k, s) == (1, 1):
                continue
            at, size = [8.0] * 3, [3.4] * 3
            at[k] += s * (c / 2 - 0.1)
            size[k] = 0.7
            parts.append(box('lamp', at, size, lamp))
    top = 8 + c / 2
    y = top + (3.0 if opened else 1.5)
    parts.append(box('stem', (8, (top + y) / 2, 8), (1.4, y - top + 0.4, 1.4), 'iron'))
    turn = 0 if opened else 45
    ring = [((8, y, 8 + d), (6.6, 1.1, 1.3)) for d in (-2.7, 2.7)] + [((8 + d, y, 8), (1.3, 1.1, 4.2)) for d in (-2.7, 2.7)]
    ring += [((8, y, 8), (4.2, 0.7, 1.0)), ((8, y + 0.02, 8), (1.0, 0.7, 4.2))]
    for at, size in ring:
        parts.append(Part('wheel', tuple(at[i] - size[i] / 2 for i in range(3)), tuple(at[i] + size[i] / 2 for i in range(3)), m,
                          r=(0, turn, 0), origin=(8, y, 8)))
    parts.append(box('hub', (8, y + 0.1, 8), (1.8, 1.4, 1.8), 'iron'))
    return parts


def valve_straight():
    return valve_arm((1, 0, 0)) + valve_arm((-1, 0, 0))


CONDUITS = (('conduit_fluid', 'Conducto de fluidos', fluid_core, fluid_arm), ('conduit_xp', 'Conducto de experiencia', xp_core, xp_arm),
            ('conduit_universal', 'Conducto universal', universal_core, universal_arm))


def conduits():
    out = []
    for ident, name, core, one in CONDUITS:
        out.append(piece(ident, core(), name))
        out += [piece('%s/arm_%s' % (ident, key), one(n), name) for key, n in ARMS]
        out.append(piece(ident + '/item', core() + one((1, 0, 0)) + one((-1, 0, 0)), name, 0.9))
    for ident, opened in (('valve', False), ('valve_on', True)):
        out.append(piece(ident, valve_core(opened), 'Válvula'))
    out += [piece('valve/arm_' + key, valve_arm(n), 'Válvula') for key, n in ARMS]
    out.append(piece('valve/item', valve_core(True) + valve_straight(), 'Válvula', 0.85))
    return out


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


def definition(core, item, arm='pipe_item'):
    """Como los cables: en el mundo (contexto none), el núcleo; en la mano y el inventario, la pieza recta."""
    first = {'type': 'minecraft:select', 'property': 'minecraft:display_context',
             'cases': [{'when': 'none', 'model': model(core)}], 'fallback': model(item)}
    arms = [{'type': 'minecraft:condition', 'property': 'minecraft:custom_model_data', 'index': i,
             'on_true': model(arm + '/arm_' + key), 'on_false': {'type': 'minecraft:empty'}}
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
    return pipes() + conduits() + ends() + handheld()


def junctions():
    """La tubería suelta, recta, en esquina, en T y con los seis; el interruptor abierto y cerrado en una recta."""
    arms = dict(ARMS)
    out = []
    for keys in ((), ('e', 'w'), ('n', 'up'), ('n', 's', 'e'), tuple(arms)):
        out.append(piece('vista_' + ('_'.join(keys) or 'sola'), pipe_core() + [p for k in keys for p in arm(arms[k])], 'v'))
    return out + [piece('vista_' + ('abierto' if o else 'cerrado'), switch_core(o) + straight(), 'v') for o in (True, False)]


def conduit_junctions():
    """Cada conducto con todos sus brazos y en esquina, y la válvula abierta y cerrada en una recta."""
    arms = dict(ARMS)
    out = [piece('vista_%s_%d' % (ident, len(keys)), core() + [p for k in keys for p in one(arms[k])], 'v')
           for ident, _, core, one in CONDUITS for keys in (tuple(arms), ('n', 'up'))]
    return out + [piece('vista_valve_' + ('abierta' if o else 'cerrada'), valve_core(o) + valve_straight(), 'v') for o in (True, False)]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase5a'
    for k, n in ARMS:  # el brazo llega al borde: si no, se vería un hueco entre dos tuberías
        axis = [a for a in range(3) if n[a]][0]
        for one in (arm, valve_arm, fluid_arm, xp_arm, universal_arm):
            assert any((p.to[axis] == 16) if n[axis] > 0 else (p.frm[axis] == 0) for p in one(n)), (one, k)
    for e in ends():
        mesas.check(e)
    own, base = pipes() + conduits() + ends(), handheld()
    mesas.build(own, __file__, OUT, PACK)
    mesas.copy_to(base, OUT, BASE)
    folder = os.path.join(PACK, 'assets', NAMESPACE, 'items')
    lines = [c[0] for c in CONDUITS]
    for sub in ['pipe_item', 'transport_switch', 'valve'] + lines:
        shutil.rmtree(os.path.join(folder, sub))
    for ident, item, own_arm in [('pipe_item', 'pipe_item/item', 'pipe_item'), ('transport_switch', 'transport_switch/item', 'pipe_item'),
                                 ('transport_switch_on', 'transport_switch/item', 'pipe_item'), ('valve', 'valve/item', 'valve'),
                                 ('valve_on', 'valve/item', 'valve')] + [(c, c + '/item', c) for c in lines]:
        with open(os.path.join(folder, ident + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(definition(ident, item, own_arm), f, indent=1)
            f.write('\n')
    with open(os.path.join(PACK, 'pack.yml'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(PACK_YML)
    with ProcessPoolExecutor(4) as pool:
        list(pool.map(mesas.previews, (ends(), junctions(), conduit_junctions(), base), [target] * 4, ('extremos', 'tuberias', 'conductos', 'mano')))
    print('Vistas previas en %s' % target)
