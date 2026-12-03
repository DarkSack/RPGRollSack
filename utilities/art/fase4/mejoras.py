"""
Arte de las mejoras de las máquinas (Fase 4A): tres placas iguales que se distinguen por el color y el símbolo.
Desde la raíz del repo, y siempre después de fase2/construir.py, que borra todo el pack antes de escribirlo:

    python utilities/art/fase4/mejoras.py [carpeta de vistas previas]

Escribe los modelos en el pack de la base y una vista previa por mejora más mejoras.png, por defecto en
E:/Dev/RPGRoll/docs/utilities/arte/fase4.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
MODULE = os.path.normpath(os.path.join(HERE, '..', '..'))
sys.path.insert(0, os.path.join(HERE, '..', 'fase3'))
sys.dont_write_bytecode = True

import mesas  # noqa: E402
from mcmodel import *  # noqa: E402,F403
from energia import AUTHOR, NAMESPACE, TITLE, flat_item, mat  # noqa: E402,F401

mat('enamel_red', 'flat', ramp('#4a0c08', '#b8321e', '#ff8a5a'), tone=3)
mat('enamel_green', 'flat', ramp('#0c2e12', '#2e7a3a', '#8ad07e'), tone=3)
mat('enamel_blue', 'flat', ramp('#0a1c40', '#2a58a8', '#86b4f4'), tone=3)
mat('symbol_red', 'metal', ramp('#a05a10', '#ffc24a', '#fff6cc'), glow=6)
mat('symbol_green', 'metal', ramp('#3a7a20', '#a8f07a', '#f4ffdc'), glow=6)
mat('symbol_blue', 'metal', ramp('#2a6aa0', '#8ae0ff', '#f2feff'), glow=6)


def plate(ident, color, symbol):
    """Placa de acero con marco de latón, contactos abajo y el símbolo en relieve sobre el esmalte."""
    parts = [box('plate', (8, 8.6, 8), (13, 12.6, 1.2), 'black_steel'),
             box('enamel', (8, 8.6, 8.75), (10.4, 10, 0.3), 'enamel_' + color)]
    parts += [box('frame', (8, y, 8.8), (13, 1.2, 0.8), 'brass') for y in (2.9, 14.3)]
    parts += [box('frame', (x, 8.6, 8.8), (1.2, 10.2, 0.8), 'brass') for x in (2.1, 13.9)]
    parts += [box('bolt', (x, y, 9.3), (1.0, 1.0, 0.4), 'rivet') for x in (2.1, 13.9) for y in (2.9, 14.3)]
    parts += [box('pin', (x, 1.6, 8), (1.2, 1.6, 0.8), 'copper') for x in (4.4, 6.8, 9.2, 11.6)]
    return flat_item(ident, parts + [box('symbol', c, s, 'symbol_' + color, r=r) for c, s, r in symbol])


def upgrade_speed():
    """Dos flechas hacia arriba, una sobre otra."""
    chevron = []
    for k, y in enumerate((11.0, 7.0)):
        chevron += [((8 + s * 1.95, y - 0.2, 9.2 + 0.05 * (k + (s > 0))), (5.6, 1.7, 0.7), (0, 0, -45 * s)) for s in (-1, 1)]
    return plate('upgrade_speed', 'red', chevron)


def upgrade_efficiency():
    """Una hoja inclinada con su nervio."""
    leaf = [((8.4, 9.0, 9.1), (w, h, 0.6 + 0.04 * k), (0, 0, -45)) for k, (w, h) in
            enumerate(((2.0, 8.6), (3.8, 6.6), (5.2, 4.2)))]
    it = plate('upgrade_efficiency', 'green', leaf + [((5.0, 5.6, 9.1), (0.9, 2.6, 0.6), (0, 0, -45))])
    vein = box('vein', (8.1, 8.7, 9.5), (0.7, 6.6, 0.3), 'enamel_green', r=(0, 0, -45))
    return flat_item(it.id, it.parts + [vein])


def upgrade_parallel():
    """Tres barras iguales, una al lado de otra."""
    return plate('upgrade_parallel', 'blue', [((x, 8.6, 9.2), (1.9, 7.4, 0.7), None) for x in (5.0, 8.0, 11.0)])


def models():
    return [upgrade_speed(), upgrade_efficiency(), upgrade_parallel()]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase4'
    items = models()
    mesas.build(items, __file__, os.path.join(MODULE, 'build', 'arte-fase4'))
    mesas.previews(items, target, 'mejoras')
    print('Vistas previas: %d mejoras en %s' % (len(items), target))
