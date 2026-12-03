"""
Arte genérico de máquina de RPGRoll-Utilities (Fase 4B-1): machine_generic (parada) y machine_generic_on (en marcha).
Es el respaldo de un bloque de blocks/ sin modelo propio ni arte en su jar, así que va en el pack de la base y no dice
qué máquina es: carcasa de hierro con aristas de cobre, una ventana gris apagada y, en marcha, luz ámbar. Desde la raíz
del repo:

    python utilities/art/fase4b/generico.py [carpeta de vistas previas]

Usa las piezas y los materiales de las máquinas de la 4A (utilities-machines/art/maquinas.py) y el constructor de las
mesas, que solo copia al pack los archivos de estos dos modelos. El fondo de su menú (machine_generic) lo hace
utilities/art/fase3/fondos.py. Los cuatro lados son iguales y nada sale de la planta del bloque por arriba.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', '..', '..', 'utilities-machines', 'art'))
sys.dont_write_bytecode = True

import maquinas  # noqa: E402
from maquinas import *  # noqa: E402,F403
from maquinas import ALL, CORNERS, collar, frame, lamp, slab  # noqa: E402

MODULE = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(MODULE, 'build', 'arte-fase4b')
PACK = os.path.join(MODULE, 'src', 'main', 'resources', 'resourcepack')

mat('window_off', 'flat', ramp('#16171a', '#3c3f45', '#6a6e76'), tone=4)
mat('window_on', 'energy', ramp('#5a2a00', '#ffa030', '#fff2c0'), glow=12, cycles=1.0)


def machine_generic(on):
    """Caja de hierro con aristas de cobre, ventana enmarcada y piloto en cada lado; tapa con respiradero."""
    window = 'window_on' if on else 'window_off'
    face = ('iron_plate', [(4, 5, 12, 11, 'dark')])
    body = shell('copper', {**sides(face), 'up': 'iron_plate', 'down': 'black_plate'})

    def front():
        out = frame('window_rim', 4.5, 5.5, 11.5, 10.5, 0.9, 0.9, 'copper')
        out += [rel('window', 8, 8, 7, 5, 0.5, window), rel('window_bar', 8, 8, 0.6, 5, 0.75, 'iron')]
        out += lamp(8, 13.2, on)
        return out + bolts([(3.0, 3.0), (13.0, 3.0), (3.0, 13.0), (13.0, 13.0)], d=1.0, s=0.6)

    parts = around(ALL, front) + corners('foot', 0.4, 2.3, 0.1, 2.2, 'iron')
    parts += [slab('cap', 8, 16, 8, 12, 1.2, 12, 'iron_plate'), slab('cap_band', 8, 16.8, 8, 12.4, 0.5, 12.4, 'copper')]
    parts += collar('vent', (8, 8), 2.6, 0.8, 17.2, 19.0, 'brass')
    parts += [slab('vent_glow', 8, 17.2, 8, 3.6, 0.5, 3.6, window)]
    for i, k in CORNERS:
        parts += [slab('cap_bolt', 3.0 + 10 * i, 17.2, 3.0 + 10 * k, 1.0, 0.4, 1.0, 'rivet')]
    return body, parts


def models():
    items = []
    for on in (False, True):
        body, parts = machine_generic(on)
        items.append(table('machine_generic' + ('_on' if on else ''), bury(body, parts), 'Máquina', 4, 5))
    return items


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase4b'
    items = models()
    for item in items:
        maquinas.mesas.check(item)
    maquinas.mesas.build(items, __file__, OUT, PACK)
    maquinas.mesas.previews(items, target, 'generico')
    print('Vistas previas: %d modelos en %s' % (len(items), target))
