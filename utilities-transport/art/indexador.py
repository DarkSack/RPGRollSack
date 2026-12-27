"""
Arte del indexador de RPGRoll-Utilities-Transport (Fase 5D). Desde la raíz del repo, y después de enlaces.py si se rehace todo:

    python utilities-transport/art/indexador.py [carpeta de vistas previas]

Una caja de acero y latón con la misma cara en los seis lados: una pantalla con dieciséis casillas, como un cofre visto por dentro, y una
lupa encima. Parado, las casillas son de latón apagado; con alguien mirándolo, la pantalla se enciende en verde y la lupa enseña una
casilla más clara.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.dont_write_bytecode = True

import enlaces  # noqa: E402
from enlaces import *  # noqa: E402,F403
from enlaces import block, casing, everywhere, mesas  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, '..', 'src', 'main', 'resources', 'resourcepack')
OUT = os.path.join(HERE, '..', 'build', 'arte-fase5d')

mat('brass', 'metal', ramp('#4a3208', '#b88c30', '#f8e4a0'))
mat('cell', 'metal', ramp('#2a2412', '#6a5a30', '#a89460'))
mat('cell_on', 'energy', ramp('#0c6424', '#3ce070', '#e4ffe8'), glow=13, cycles=1.0)
mat('found', 'gem', ramp('#7a5a08', '#ffd84c', '#fffbe0'), glow=14)


def indexer(on):
    def face():
        out = [rel('screen', 8, 8, 11.6, 11.6, 0.2, 'mouth')]
        for k in (-1, 1):
            out.append(rel('trim', 8, 8 + k * 5.7, 12.6, 1.2, 0.7, 'brass'))
            out.append(rel('trim', 8 + k * 5.7, 8, 1.2, 10.2, 0.7, 'brass'))
        for i in range(4):
            for j in range(4):
                out.append(rel('cell', 8 + (i - 1.5) * 2.6, 8 + (j - 1.5) * 2.6, 1.9, 1.9, 0.4, 'cell_on' if on else 'cell'))
        # la lupa, a píxeles: un aro de siete, su cristal con lo encontrado dentro y el mango en escalera
        c = 6.8
        out.append(rel('glass', c, c, 5.0, 5.0, 0.55, 'mouth'))
        out.append(rel('found', c, c, 2.6, 2.6, 0.75, 'found' if on else 'cell'))
        for k in (-1, 1):
            out.append(rel('rim', c, c + k * 3, 3.0, 1.0, 1.0, 'tin'))
            out.append(rel('rim', c + k * 3, c, 1.0, 3.0, 1.0, 'tin'))
            for q in (-1, 1):
                out.append(rel('rim', c + k * 2, c + q * 2, 1.2, 1.2, 0.95, 'tin'))
        for n in (3.1, 4.1, 5.1):
            out.append(rel('handle', c + n, c + n, 1.5, 1.5, 0.9 - 0.05 * (n > 4) - 0.05 * (n > 5), 'orange'))
        return out
    return block('indexer' + ('_on' if on else ''), casing('black_steel', 'iron') + everywhere(face), 'Indexador')


def models():
    return [indexer(False), indexer(True)]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase5d'
    all_ = models()
    for b in all_:
        mesas.check(b)
    mesas.build(all_, __file__, OUT, PACK)
    if '--sin-vistas' not in sys.argv:
        mesas.previews(all_, target, 'indexador')
        print('Vistas previas en %s' % target)
