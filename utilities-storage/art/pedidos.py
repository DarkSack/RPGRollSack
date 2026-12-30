"""
Arte de la Fase 6C de RPGRoll-Utilities-Storage: el procesador de fabricación. Desde la raíz del repo:

    python utilities-storage/art/pedidos.py [carpeta de vistas previas]

Una placa de circuito verde con patas de oro y, en cada cara, la rejilla de tres por tres de la mesa: de lejos no se confunde con la
terminal ni con la unidad, que son azules. Tres estados: parado, trabajando (verde) y detenido (rojo).
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.dont_write_bytecode = True

from discos import *  # noqa: E402,F403
from discos import ALL, PACK, around, bury, corners, frame, mesas, rel, shell, slab, table  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'build', 'arte-fase6c')

mat('core_off', 'metal', ramp('#10301c', '#2c6c40', '#74b088'))
mat('core_on', 'energy', ramp('#0c8038', '#48f080', '#f0fff4'), glow=14, cycles=1.0)
mat('core_stop', 'energy', ramp('#80100c', '#ff4c34', '#ffe0d0'), glow=14, cycles=1.0)


def crafting_processor(state):
    light = {'': 'core_off', '_on': 'core_on', '_stop': 'core_stop'}[state]
    body = shell('black_steel', {**{s: 'board' for s in ('north', 'south', 'east', 'west', 'up')}, 'down': 'black_plate'})

    def side():
        # las patas salen del chip hacia el borde de la placa
        pins = [rel('pin', 8 + k * 5.6, v, 1.6, 0.9, 0.3, 'gold') for k in (-1, 1) for v in (5.0, 8.0, 11.0)]
        pins += [rel('pin', u, 8 + k * 5.6, 0.9, 1.6, 0.3, 'gold') for k in (-1, 1) for u in (5.0, 8.0, 11.0)]
        chip = [rel('chip', 8, 8, 9.6, 9.6, 0.7, 'black_plate')]
        cells = [rel('cell', 8 + 2.9 * i, 8 + 2.9 * j, 2.2, 2.2, 1.0, light if (i, j) != (0, 0) else 'gold') for i in (-1, 0, 1) for j in (-1, 0, 1)]
        return pins + chip + cells
    parts = around(('north', 'south', 'east', 'west'), side) + corners('corner', 0.35, 2.0, 0.1, 2.2, 'gold') + corners('corner', 0.35, 2.0, 13.8, 16.2, 'gold')
    # arriba, el disipador: aletas y, entre ellas, la luz
    parts += [slab('base', 8, 16, 8, 11.0, 0.7, 11.0, 'black_steel'), slab('heart', 8, 16.7, 8, 9.4, 0.5, 9.4, light)]
    parts += [slab('fin', 8 + 2.3 * i, 16.7, 8, 0.9, 2.2, 10.0, 'polished') for i in (-2, -1, 0, 1, 2)]
    return body, parts


def models():
    return [table('crafting_processor' + s, bury(*crafting_processor(s)), 'Procesador de fabricación', 4, 5) for s in ('', '_on', '_stop')]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase6c'
    all_ = models()
    for b in all_:
        mesas.check(b)
    mesas.build(all_, __file__, OUT, PACK)
    mesas.previews(all_, target, 'pedidos')
    print('Vistas previas en %s' % target)
