"""
Arte de los enlaces, el puente y el cable de señales de RPGRoll-Utilities-Transport (Fase 5C). Desde la raíz del repo, y después de
tuberias.py si se rehace todo:

    python utilities-transport/art/enlaces.py [carpeta de vistas previas]

- El transmisor es violeta con ondas que salen de su centro; el receptor, verde azulado con cuatro flechas hacia el suyo. El conector
  dimensional es de obsidiana con un portal en cada cara: apagado, violeta si envía y verde azulado si recibe.
- El puente es de acero y tiene el frente (por donde sale) al sur; el display lo gira. Flechas hacia el frente en los cuatro lados, una
  punta de flecha vista de cara delante y su cola en aspa detrás.
- El cable de señales es el más fino: dos hilos trenzados, rojo y negro, que se encienden enteros.
"""
import json
import os
import shutil
import sys
from concurrent.futures import ThreadPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.dont_write_bytecode = True

import tuberias  # noqa: E402
from tuberias import *  # noqa: E402,F403
from tuberias import ALL, disc, energia, mesas  # noqa: E402,F401
from energia import ARMS, AUTHOR, NAMESPACE, TITLE, _arm_box, _pipe, octo  # noqa: E402,F401

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, '..', 'src', 'main', 'resources', 'resourcepack')
OUT = os.path.join(HERE, '..', 'build', 'arte-fase5c')

mat('send', 'metal', ramp('#22103c', '#7a4cc0', '#d0b0ff'))
mat('send_on', 'energy', ramp('#4c1c9c', '#b070ff', '#f6e8ff'), glow=14, cycles=1.0)
mat('take', 'metal', ramp('#06302e', '#249088', '#98ece0'))
mat('take_on', 'energy', ramp('#0a6058', '#34ecd4', '#e8fffa'), glow=14, cycles=1.0)
mat('void', 'skin', ramp('#07060e', '#17122a', '#33285a'), cell=2)
mat('signal_red', 'metal', ramp('#2c0606', '#7c1a16', '#c4605c'))
mat('signal_red_on', 'energy', ramp('#a00c04', '#ff3c28', '#ffe0c8'), glow=14, cycles=1.0)

ALL_SIDES = ('north', 'south', 'east', 'west', 'up', 'down')


def everywhere(design):
    """Un dibujo de la cara sur en las seis."""
    return [p for side in ALL_SIDES for p in (tuberias._turned(design(), rot(x=90)) if side == 'down' else on_side(side, design()))]


def casing(frame, face):
    return shell(frame, {s: face for s in ALL_SIDES})


def block(ident, parts, name):
    it = piece(ident, parts, name)
    lo, hi = it.bounds()
    assert min(lo) >= -1.05 and max(hi) <= 17.05, '%s se mete en el bloque de al lado: %s..%s' % (it.id, lo, hi)
    return it


# ================================================================ transmisor y receptor

def transmitter(on):
    """Tres ondas cuadradas, cada una más baja que la de dentro, alrededor de una lámpara: algo que sale."""
    def face():
        wave, lamp = ('send_on', 'send_on') if on else ('send', 'mouth')
        out = []
        for s, d in ((11.6, 0.3), (8.4, 0.5)):
            for k in (-1, 1):
                out.append(rel('wave', 8, 8 + k * (s / 2 - 0.5), s, 1.0, d, wave))
                out.append(rel('wave', 8 + k * (s / 2 - 0.5), 8, 1.0, s - 2.0, d, wave))
        return out + disc('mast', 8, 8, 4.4, 0.7, 'polished') + disc('lamp', 8, 8, 2.6, 0.9, lamp)
    return block('wireless_transmitter' + ('_on' if on else ''), casing('black_steel', 'violet_plate') + everywhere(face), 'Transmisor inalámbrico')


def receiver(on):
    """Cuatro puntas que miran a un plato hondo: algo que llega."""
    def face():
        tip, dish = ('take_on', 'take_on') if on else ('take', 'take')
        out = disc('rim', 8, 8, 6.4, 0.7, 'polished') + disc('dish', 8, 8, 4.4, 0.85, 'mouth') + disc('lamp', 8, 8, 2.0, 1.0, dish)
        for u, v, a in ((3.6, 3.6, 45), (12.4, 3.6, -45), (3.6, 12.4, -45), (12.4, 12.4, 45)):
            out.append(rel('shaft', u, v, 3.6, 1.1, 0.45, tip, a=a))
        for u, v in ((4.6, 4.6), (11.4, 4.6), (4.6, 11.4), (11.4, 11.4)):  # cada punta, dos barras rectas en ele
            su, sv = (1 if u > 8 else -1), (1 if v > 8 else -1)
            out.append(rel('tip', u + su * 0.6, v - sv * 0.5, 2.6, 1.0, 0.6, tip))
            out.append(rel('tip', u - su * 0.5, v + sv * 1.1, 1.0, 2.2, 0.6, tip))
        return out
    return block('wireless_receiver' + ('_on' if on else ''), casing('black_steel', 'teal_plate') + everywhere(face), 'Receptor inalámbrico')


# ================================================================ conector dimensional

def portal(state):
    """Un marco de oro con un remolino dentro: apagado, violeta (envía) o verde azulado (recibe)."""
    def face():
        glow = {'': 'void', '_on': 'send_on', '_receive': 'take_on'}[state]
        out = []
        for k in (-1, 1):
            out.append(rel('trim', 8, 8 + k * 5.2, 11.6, 1.2, 0.6, 'gold_trim'))
            out.append(rel('trim', 8 + k * 5.2, 8, 1.2, 9.2, 0.6, 'gold_trim'))
        out.append(rel('portal', 8, 8, 9.2, 9.2, 0.15, glow))
        # el remolino: cuatro brazos en molinete, hacia fuera al enviar y hacia dentro al recibir
        turn = -1 if state == '_receive' else 1
        arm_mat = {'': 'obsidian', '_on': 'violet', '_receive': 'teal'}[state]
        for u, v, su, sv in ((turn * 1.6, 2.6, 5.0, 1.0), (-turn * 1.6, -2.6, 5.0, 1.0), (2.6, -turn * 1.6, 1.0, 5.0), (-2.6, turn * 1.6, 1.0, 5.0)):
            out.append(rel('swirl', 8 + u, 8 + v, su, sv, 0.35 if su > sv else 0.4, arm_mat))
        return out + disc('eye', 8, 8, 2.4, 0.7, 'gold_trim')
    return block('dimensional_connector' + state, casing('obsidian', 'obsidian') + everywhere(face), 'Conector dimensional')


# ================================================================ puente

def bridge(on):
    """Flechas hacia el frente en los cuatro lados; delante, la punta vista de cara; detrás, la cola en aspa."""
    out = 'orange_on' if on else 'orange'
    parts = casing('iron', 'tin_plate')
    for side, turn in tuberias.TO_BACK.items():
        shaft = [rel('shaft', 8, 9.4, 2.0, 8.6, 0.65, out)]
        parts += tuberias._turned(arrow(8, 5.0, False, out, 1.5) + shaft, turn)
    front = disc('rim', 8, 8, 11.0, 0.5, 'orange') + disc('mouth', 8, 8, 8.4, 0.65, 'mouth') + disc('point', 8, 8, 4.0, 0.9, out)
    back = disc('rim', 8, 8, 11.0, 0.5, 'black_steel') + disc('mouth', 8, 8, 8.4, 0.65, 'mouth')
    back += [rel('tail', 8, 8, 7.0, 1.6, 0.85 + 0.05 * (a > 0), out, a=a) for a in (45, -45)]
    it = block('network_bridge' + ('_on' if on else ''), parts + front + on_side('north', back), 'Puente de red')
    x, y, z = it.display['gui']['rotation']
    it.display['gui']['rotation'] = [x, (y + 180) % 360, z]  # el icono enseña el frente
    return it


# ================================================================ cable de señales

def signal_arm(n, on):
    """Dos hilos, uno al lado del otro, sujetos por una grapa."""
    k = [i for i in range(3) if n[i]][0]
    side = [i for i in range(3) if i != k][0]
    out = []
    for s, m in ((-1, 'signal_red_on' if on else 'signal_red'), (1, 'signal_red_on' if on else 'black_steel')):
        lo, hi = energia._span(n, 1.0, 1.2, 8.0)
        lo[side], hi[side] = 8 + s * 0.65 - 0.5, 8 + s * 0.65 + 0.5
        out.append(Part('wire', lo, hi, m))
    return out + [_arm_box('clip', n, 3.0, 4.6, 5.4, 'polished'), _arm_box('clip', n, 3.0, 7.4, 8, 'polished')]


def signal_core(on):
    """Un botón de cristal rojo en una jaula de hierro."""
    return [box('gem', (8, 8, 8), (2.9,) * 3, 'lamp_closed' if on else 'signal_red')] + energia.cage(8 - 2.0, 8 + 2.0, 0.7, 'iron')


def signals():
    name = 'Cable de señales'
    out = []
    for ident, on in (('signal_cable', False), ('signal_cable_on', True)):
        out.append(piece(ident, signal_core(on), name))
        out += [piece('%s/arm_%s' % (ident, key), signal_arm(n, on), name) for key, n in ARMS]
    out.append(piece('signal_cable/item', signal_core(True) + signal_arm((1, 0, 0), True) + signal_arm((-1, 0, 0), True), name, 1.15))
    return out


def blocks():
    return [f(on) for f in (transmitter, receiver, bridge) for on in (False, True)] + [portal(s) for s in ('', '_on', '_receive')]


def models():
    return blocks() + signals()


def junctions():
    arms = dict(ARMS)
    return [piece('vista_%s_%d' % ('on' if on else 'off', len(keys)), signal_core(on) + [p for k in keys for p in signal_arm(arms[k], on)], 'v')
            for on in (False, True) for keys in (('e', 'w'), ('n', 'up'), tuple(arms))]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase5c'
    for k, n in ARMS:
        axis = [a for a in range(3) if n[a]][0]
        assert any((p.to[axis] == 16) if n[axis] > 0 else (p.frm[axis] == 0) for p in signal_arm(n, False)), k
    for b in blocks():
        mesas.check(b)
    mesas.build(models(), __file__, OUT, PACK)
    folder = os.path.join(PACK, 'assets', NAMESPACE, 'items')
    for ident in ('signal_cable', 'signal_cable_on'):
        shutil.rmtree(os.path.join(folder, ident))
        with open(os.path.join(folder, ident + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(definition(ident, 'signal_cable/item', ident), f, indent=1)
            f.write('\n')
    if '--sin-vistas' not in sys.argv:
        bs = blocks()
        jobs = ((bs[:4], 'inalambricos'), (bs[4:6], 'puente'), (bs[6:], 'conector'), (junctions(), 'senales'))
        with ThreadPoolExecutor(4) as pool:
            list(pool.map(lambda j: mesas.previews(j[0], target, j[1]), jobs))
        print('Vistas previas en %s' % target)
