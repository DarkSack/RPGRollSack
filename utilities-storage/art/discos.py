"""
Arte de la Fase 6B de RPGRoll-Utilities-Storage: discos y su unidad, terminales, transmisor y monitor. Desde la raíz del repo:

    python utilities-storage/art/discos.py [carpeta de vistas previas]

- La unidad tiene cuatro huecos por fila y dos filas, lisos: los discos que lleva puestos los pone el plugin encima (store/BukkitFronts).
  Si cambias esos sitios, cámbialos en los dos. El disco se dibuja de pie y mide la mitad de ancho que de alto por lo mismo.
- Los ocho discos se distinguen por el color y por sus rayas: de una a cuatro, y los cuatro grandes con filo de oro y una gema.
- El monitor deja lisa la pantalla, donde van el objeto y la cifra.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.dont_write_bytecode = True

import almacenes  # noqa: E402,F401
import enlaces  # noqa: E402
import tuberias  # noqa: E402
from almacenes import *  # noqa: E402,F403
from almacenes import ALL, NAMESPACE, TITLE, AUTHOR, around, bolts, bury, collar, corners, disc, frame, mesas, on_side, rel, shell, slab, table  # noqa: E402,F401
from energia import flat_item  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, '..', 'src', 'main', 'resources', 'resourcepack')
OUT = os.path.join(HERE, '..', 'build', 'arte-fase6b')

mat('bay', 'flat', ramp('#0a0c10', '#12161c', '#1e242c'), tone=2)
mat('screen', 'flat', ramp('#0a1420', '#101e30', '#1c3048'), tone=2)
mat('blue_off', 'metal', ramp('#142030', '#34506c', '#7c9cbc'))
mat('blue_on', 'energy', ramp('#0c48a0', '#3ca8ff', '#eaf8ff'), glow=14, cycles=1.0)
mat('in_off', 'metal', ramp('#3a2408', '#7c5624', '#b8925c'))
mat('in_on', 'energy', ramp('#b05800', '#ffb030', '#fff4d0'), glow=14, cycles=1.0)
mat('frame_blue', 'metal', ramp('#10243c', '#2c5c94', '#8cc0f0'))
mat('wave_on', 'energy', ramp('#7c1ca0', '#e070ff', '#fcecff'), glow=14, cycles=1.0)

# el color de cada disco
DISKS = {'disk_1k': ('#3a4046', '#a4aeb6', '#eef4f8'), 'disk_4k': ('#4c1c08', '#cc6430', '#ffc09c'), 'disk_16k': ('#5c4004', '#e8b828', '#fff2a8'),
         'disk_64k': ('#0c3c14', '#3cb450', '#b8f8c0'), 'disk_256k': ('#063c44', '#28b8cc', '#b4f8ff'), 'disk_1m': ('#0c1c5c', '#3c64e4', '#b4ccff'),
         'disk_4m': ('#30105c', '#8c44e0', '#dcbcff'), 'disk_16m': ('#5c0824', '#e03468', '#ffbcd0')}
for ident, (dark, mid, light) in DISKS.items():
    mat(ident, 'flat', ramp(dark, mid, light), tone=3)
    mat(ident + '_gem', 'gem', ramp(dark, mid, light), glow=8)


def disk(ident):
    """Un cartucho de pie: contactos abajo, el color entero y sus rayas."""
    n = list(DISKS).index(ident)
    big, bars = n > 3, n % 4 + 1
    edge = 'gold' if big else 'black_steel'
    parts = [box('case', (8, 8, 8), (8.0, 14.6, 1.6), 'black_plate'), box('face', (8, 8.6, 8.9), (6.6, 12.0, 0.3), ident)]
    parts += [box('side', (x, 8, 8.7), (0.9, 14.6, 0.9), edge) for x in (4.35, 11.65)] + [box('top', (8, 14.9, 8.75), (6.6, 0.8, 0.8), edge)]
    parts += [box('pin', (x, 1.5, 8.95), (0.9, 1.4, 0.4), 'gold') for x in (5.75, 7.25, 8.75, 10.25)]
    parts += [box('bar', (8, 4.2 + 1.7 * i, 9.2), (5.0, 0.9, 0.4), 'ivory') for i in range(bars)]
    if big:
        parts += [box('mount', (8, 12.4, 9.1), (3.4, 3.4, 0.5), 'black_steel'), box('gem', (8, 12.4, 9.4), (2.2, 2.2, 0.6), ident + '_gem')]
    else:
        parts += [box('window', (8, 12.6, 9.1), (4.6, 2.0, 0.4), 'bay')]
    return flat_item(ident, parts, NAMES[ident])


def disk_drive(on):
    """Armario de acero azulado: delante, ocho huecos con su reja; detrás y a los lados, ranuras de ventilación."""
    light = 'blue_on' if on else 'blue_off'
    body = shell('black_steel', {'south': 'bay', **{s: 'bin_plate' for s in ('north', 'east', 'west', 'up')}, 'down': 'black_plate'})
    front = [rel('rail', u, 8.3, 0.36, 11.6, 0.5, 'frame_blue') for u in (4.8, 8.0, 11.2)] + [rel('rail', 8, 8.3, 12.9, 0.5, 0.55, 'frame_blue')]
    front += [rel('side', u, 8.0, 1.3, 15.8, 0.9, 'frame_blue') for u in (0.85, 15.15)] + [rel('top', 8, 15.05, 13.0, 1.6, 0.85, 'frame_blue')]
    front += [rel('foot', 8, 1.2, 13.0, 2.2, 0.85, 'black_steel')] + [rel('light', 3.4 + 1.31 * i, 1.2, 0.8, 0.8, 1.05, light) for i in range(8)]

    def vent():
        return [rel('slot', 8, v, 9.6, 1.0, 0.25, 'bay') for v in (4.4, 6.8, 9.2, 11.6)] + frame('panel', 2.6, 2.6, 13.4, 13.4, 0.7, 0.4, 'frame_blue')
    parts = on_side('south', front) + around(('north', 'east', 'west'), vent)
    parts += [slab('lid', 8, 16, 8, 11.0, 0.5, 11.0, 'black_steel')] + [slab('strip', x, 16.5, 8, 0.9, 0.3, 9.0, light) for x in (4.6, 11.4)]
    return body, parts


def terminal_storage(on):
    """La misma cara en los seis lados, como el indexador: nueve casillas y dos flechas, lo que sale y lo que entra."""
    cell, out, inn = ('blue_on', 'blue_on', 'in_on') if on else ('blue_off', 'blue_off', 'in_off')
    body = shell('black_steel', {s: 'black_plate' for s in ('north', 'south', 'east', 'west', 'up', 'down')})

    def face():
        parts = [rel('screen', 8, 8, 12.0, 11.2, 0.2, 'screen')] + frame('bezel', 2.2, 2.6, 13.8, 13.4, 0.9, 0.7, 'frame_blue')
        parts += [rel('cell', 4.1 + 2.2 * i, 5.4 + 2.6 * j, 1.6, 1.9, 0.4, cell) for i in range(3) for j in range(3)]
        # a la derecha, la flecha de sacar sobre la de guardar
        for v, s, m in ((10.7, 1, out), (5.3, -1, inn)):
            parts += [rel('arrow', 11.7, v - s * 1.4, 1.2, 1.8, 0.5, m)]  # el asta y la punta, en escalera
            parts += [rel('arrow', 11.7, v + s * 0.8 * k, 3.8 - 1.3 * k, 0.8, 0.56, m) for k in range(3)]
        return parts
    parts = []
    for s in ('north', 'south', 'east', 'west', 'up'):
        parts += on_side(s, face())
    parts += tuberias._turned(face(), rot(x=90))
    return body, parts


def terminal_wireless():
    """Una tableta con su antena: la misma pantalla, en pequeño."""
    parts = [box('case', (8, 7.2, 8), (11.0, 13.4, 1.8), 'black_plate'), box('screen', (8, 8.2, 8.95), (8.6, 8.8, 0.3), 'screen')]
    parts += [box('bezel', (x, 7.2, 8.9), (1.0, 13.4, 0.7), 'frame_blue') for x in (2.9, 13.1)] + [box('bezel', (8, y, 8.92), (9.4, 1.0, 0.7), 'frame_blue') for y in (1.0, 13.3)]
    parts += [box('cell', (5.4 + 2.6 * i, 5.8 + 2.4 * j, 9.2), (1.8, 1.6, 0.4), 'in_on' if (i, j) == (2, 0) else 'blue_on') for i in range(3) for j in range(3)]
    parts += [box('key', (x, 2.7, 9.1), (1.8, 1.0, 0.5), m) for x, m in ((5.4, 'blue_off'), (8.0, 'polished'), (10.6, 'in_off'))]
    return flat_item('terminal_wireless', parts + [box('mast', (11.6, 14.6, 8.0), (0.9, 1.8, 0.9), 'polished'), box('tip', (11.6, 15.6, 8.0), (1.6, 0.8, 1.4), 'wave_on')], NAMES['terminal_wireless'])


def range_transmitter(_on):
    """No gasta ni se apaga: siempre encendido. Una base con ondas a los lados y, arriba, una antena de tres aros cada vez más pequeños."""
    wave = 'wave_on'
    body = shell('black_steel', {s: 'violet_plate' for s in ('north', 'south', 'east', 'west', 'up', 'down')})

    def side():
        out = [rel('panel', 8, 8, 11.6, 11.6, 0.2, 'mouth')]
        for s, d in ((10.4, 0.35), (7.0, 0.45)):  # medias ondas, abiertas hacia abajo
            out += [rel('wave', 8, 4.4 + s * 0.72, s, 1.0, d, wave)] + [rel('wave', 8 + k * (s / 2 - 0.5), 4.0 + s * 0.36, 1.0, s * 0.72 - 0.2, d, wave) for k in (-1, 1)]
        return out + [rel('mast', 8, 4.4, 1.4, 3.4, 0.6, 'polished'), rel('dot', 8, 6.4, 2.4, 2.0, 0.8, wave)]
    parts = around(ALL, side) + corners('corner', 0.5, 2.0, 0.1, 2.4, 'polished') + corners('corner', 0.5, 2.0, 13.6, 16.3, 'polished')
    parts += [slab('dais', 8, 16, 8, 9.0, 0.9, 9.0, 'black_steel'), slab('mast', 8, 16.9, 8, 1.4, 6.6, 1.4, 'polished')]
    for half, y in ((3.6, 17.8), (2.7, 19.6), (1.8, 21.4)):
        parts += collar('ring', (8, 8), half, 0.8, y, y + 0.8, wave)
        parts += [slab('spoke', 8, y + 0.2, 8, half * 2 - 1.7, 0.4, 0.6, 'polished')]
    return body, parts + [box('tip', (8, 23.8, 8), (2.0, 1.4, 2.0), wave)]


def storage_monitor(on):
    """Una pantalla lisa con marco delante; detrás, la toma. Encendido, la franja de abajo da la señal."""
    lit = 'in_on' if on else 'in_off'
    body = shell('black_steel', {'south': 'screen', **{s: 'bin_plate' for s in ('north', 'east', 'west', 'up')}, 'down': 'black_plate'})
    front = [rel('side', u, 8, 1.4, 15.8, 0.9, 'frame_blue') for u in (0.9, 15.1)] + [rel('top', 8, 15.0, 12.9, 1.7, 0.85, 'frame_blue')]
    front += [rel('foot', 8, 0.95, 12.9, 1.6, 0.85, 'black_steel'), rel('light', 8, 0.95, 7.0, 0.7, 1.05, lit)]
    back = disc('socket', 8, 8, 7.0, 0.5, 'black_steel') + [rel('plug', 8, 8, 3.0, 3.0, 0.9, 'brass')]
    sides_ = around(('east', 'west'), lambda: frame('panel', 3, 3, 13, 13, 0.8, 0.4, 'frame_blue') + [rel('bar', 5.2 + 2.8 * i, 4.6 + h / 2, 1.6, h, 0.35, 'blue_on' if on else 'blue_off')
                                                                                                   for i, h in enumerate((2.6, 6.2, 4.4))])
    parts = on_side('south', front) + on_side('north', back) + sides_
    return body, parts + [slab('lamp_rim', 8, 16, 8, 4.4, 0.8, 4.4, 'black_steel'), slab('lamp', 8, 16.8, 8, 2.8, 1.0, 2.8, lit)]


NAMES = {**{d: 'Disco de %s' % d[5:].upper() for d in DISKS}, 'disk_drive': 'Unidad de discos', 'terminal_storage': 'Terminal de almacén',
         'terminal_wireless': 'Terminal inalámbrica', 'range_transmitter': 'Transmisor de alcance', 'storage_monitor': 'Monitor de almacén'}
STATES = ('disk_drive', 'terminal_storage', 'storage_monitor')


def block(ident, on):
    make = enlaces.block if ident == 'terminal_storage' else lambda *a: table(*a, 4, 5)
    it = make(ident + ('_on' if on else ''), bury(*globals()[ident](on)), NAMES[ident])
    if ident in ('disk_drive', 'storage_monitor'):  # en la ranura, el frente y no la espalda
        x, y, z = it.display['gui']['rotation']
        it.display['gui']['rotation'] = [x, (y + 180) % 360, z]
    return it


def held(it):
    """En la mano: son planos y dan la cara, así que al tamaño de siempre tapan la esquina de la pantalla."""
    for hand in ('firstperson_righthand', 'firstperson_lefthand'):
        it.display[hand].update(scale=[0.42] * 3, translation=[1.13, 5.0, 1.13])
    return it


def models():
    return [held(i) for i in [disk(d) for d in DISKS] + [terminal_wireless()]] + [block('range_transmitter', False)] + [block(i, on) for i in STATES for on in (False, True)]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase6b'
    all_ = models()
    for b in all_:
        if not b.id.startswith(('disk_1', 'disk_4', 'disk_6', 'disk_2', 'terminal_wireless')):
            mesas.check(b)
    mesas.build(all_, __file__, OUT, PACK)
    if '--sin-vistas' not in sys.argv:
        mesas.previews(all_, target, 'discos')
        print('Vistas previas en %s' % target)
