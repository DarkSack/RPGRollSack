"""
Arte de las máquinas de varios bloques de RPGRoll-Utilities (Fase 4E). Desde la raíz del repo:

    python utilities/art/fase4e/multibloques.py [carpeta de vistas previas]

- Las dos carcasas (frame_industrial y frame_quantum) van al pack de la base: son también el respaldo de un type: frame
  sin modelo propio.
- Por máquina, tres modelos en el pack de Machines: <id>, el controlador suelto, de un bloque; <id>_whole, el conjunto
  montado y parado; <id>_on, el conjunto en marcha.

El modelo de un conjunto se hace en la caja de -16 a 32 de un modelo de ítem, que son tres bloques, centrado en (8, 8, 8) y
con el frente al sur. Su medida mayor llena la caja, así que en una máquina de cinco bloques cada uno mide 9.6 unidades. El
display lo agranda y lo lleva al centro del cuerpo (DeviceDisplays.shape). Dentro no hay ningún bloque que se vea: lo que
no tape otra pieza queda hueco.

Los materiales, las piezas comunes y las comprobaciones son las de las mesas y las de utilities-machines/art/maquinas.py.
"""
import os
import sys
from concurrent.futures import ProcessPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..', '..'))
sys.path.insert(0, os.path.join(ROOT, 'utilities-machines', 'art'))
sys.dont_write_bytecode = True

import maquinas  # noqa: E402
from maquinas import *  # noqa: E402,F403
from maquinas import ALL, disc, frame, mesas, slab  # noqa: E402
from mcmodel import tube as mcmodel_tube  # noqa: E402

BASE = os.path.join(ROOT, 'utilities', 'src', 'main', 'resources', 'resourcepack')
MACHINES_PACK = maquinas.PACK
OUT = os.path.join(ROOT, 'utilities', 'build', 'arte-fase4e')

mat('gold_plate', 'plate', ramp('#3a2600', '#b88818', '#f4dc88'), panel=6)
mat('screen_off', 'flat', ramp('#05080a', '#0e161a', '#1c2a30'), tone=3)
mat('screen_on', 'energy', ramp('#04302c', '#20c8b0', '#d8fff4'), glow=11, cycles=1.0)
mat('belt', 'grip', ramp('#0c0d10', '#2a2d34', '#4c525e'))
mat('hologram', 'crystal', ramp('#0a5a70', '#40d8f0', '#e8ffff'), glow=13)

# ================================================================ carcasas y controladores sueltos


def frame_industrial():
    """Carcasa T3: caja de acero con aristas de latón, una cruz de refuerzo y un tornillo en cada esquina."""
    body = shell('brass', {**sides('steel_plate'), 'up': 'steel_plate', 'down': 'steel_plate'})

    def face():
        out = [rel('brace', 8, 8, 13.6, 1.8, 0.3, 'riveted', a=45), rel('brace', 8, 8, 13.6, 1.8, 0.36, 'riveted', a=-45)]
        return out + disc('boss', 8, 8, 4.4, 0.45, 'black_steel') + [rel('boss_core', 8, 8, 1.8, 1.8, 0.6, 'copper')]
    return body, around(ALL + ('up',), face)


def frame_quantum():
    """Carcasa T4: obsidiana con aristas de oro y, en cada cara, un nudo de luz entre cuatro runas."""
    body = shell('gold_trim', {**sides('obsidian'), 'up': 'obsidian', 'down': 'obsidian'})

    def face():
        out = [rel('rail', 8, 8, 11.6, 1.0, 0.25, 'gold_trim'), rel('rail', 8, 8, 1.0, 11.6, 0.3, 'gold_trim')]
        out += [rel('rune', u, v, 3.0, 3.0, 0.35, 'runes_on') for u in (4.6, 11.4) for v in (4.6, 11.4)]
        return out + disc('ring', 8, 8, 5.0, 0.42, 'black_steel') + [rel('core', 8, 8, 2.6, 2.6, 0.7, 'aether_gem', a=45)]
    return body, around(ALL + ('up',), face)


def controller(color, icon, trim):
    """Controlador suelto: consola con pantalla apagada y el dibujo de su máquina; los demás lados, chapa de su color."""
    plate = color + '_plate'
    body = shell(trim, {**sides(plate), 'south': ('black_plate', [(3, 6, 13, 13, 'screen_off')]), 'up': plate, 'down': 'black_plate'})
    parts = frame('bezel', 3.5, 6.5, 12.5, 12.5, 1.0, 0.8, trim) + icon
    parts += [rel('button', u, 3.8, 1.3, 1.3, 0.7, m) for u, m in ((4.2, 'bulb_off'), (6.2, 'red_wire'), (8.2, 'brass'))]
    parts += disc('knob', 11.6, 3.8, 2.4, 0.8, 'polished') + [rel('knob_mark', 11.6, 4.3, 0.5, 1.3, 1.0, 'needle')]
    for s in ('east', 'west', 'north', 'up'):
        parts += on_side(s, disc('hub', 8, 8, 7.0, 0.4, 'black_steel') + disc('hub_ring', 8, 8, 4.6, 0.6, trim) + [rel('hub_core', 8, 8, 1.8, 1.8, 0.8, color)])
    return body, parts


def icon_furnace():
    return [rel('flame', 8, 8.6, 3.0, 3.0, 0.4, 'brick', a=45), rel('flame', 8, 10.2, 1.6, 2.6, 0.5, 'copper'), rel('base', 8, 7.2, 5.0, 0.6, 0.6, 'ivory')]


def icon_refinery():
    return [rel('tower', 8, 9.4, 1.8, 5.2, 0.4, 'white'), rel('tray', 8, 8.4, 4.0, 0.6, 0.5, 'navy'), rel('tray', 8, 10.4, 3.4, 0.6, 0.5, 'navy'),
            rel('drum', 5.0, 7.8, 1.6, 2.2, 0.4, 'copper'), rel('drum', 11.0, 7.8, 1.6, 2.2, 0.4, 'copper')]


def icon_processor():
    return [rel('belt', 8, 7.4, 8.0, 0.8, 0.4, 'ivory')] + [rel('piece', u, 8.6, 1.4, 1.4, 0.4, m) for u, m in ((5.2, 'rubble'), (8.0, 'mint'), (10.8, 'sun'))] \
        + [rel('head', 8, 11.0, 4.0, 1.4, 0.5, 'mint')]


def icon_assembler():
    return [rel('table', 8, 7.4, 7.0, 0.7, 0.6, 'ivory'), rel('arm', 6.0, 9.4, 0.8, 3.6, 0.4, 'sun', a=-22.5), rel('arm', 10.0, 9.4, 0.8, 3.6, 0.45, 'sun', a=22.5),
            rel('piece', 8, 8.6, 1.4, 1.4, 0.5, 'signal')]


# ================================================================ conjuntos


def tube(name, center, length, radius, m, axis='y'):
    """El de la skill con las tapas a distinta altura: sus dos cajas acaban en el mismo plano y parpadearían."""
    out, k = mcmodel_tube(name, center, length, radius, m, axis=axis), 'xyz'.index(axis)
    out[1].frm[k] += 0.05
    out[1].to[k] -= 0.05
    return out


def rod(name, x, z, y0, y1, r, m):
    return tube(name, (x, (y0 + y1) / 2.0, z), y1 - y0, r, m)


def wall(face, side, parts):
    """`parts`, hechas con `rel` sobre la cara sur, en la pared `side` que está a `face` unidades del centro."""
    for p in parts:
        p.move((0, 0, face - 8))
    return on_side(side, parts)


def cuboid(name, x0, x1, y0, y1, z0, z1, m):
    return Part(name, (x0, y0, z0), (x1, y1, z1), m)


def feet(half_x, half_z, s, y0, y1, m):
    return [cuboid('foot', 8 + a * half_x - s, 8 + a * half_x + s, y0, y1, 8 + b * half_z - s, 8 + b * half_z + s, m) for a in (-1, 1) for b in (-1, 1)]


def furnace_industrial(on):
    """Horno industrial: nave de ladrillo con pilares de cobre, una boca que ocupa medio frente, cúpula y cuatro aisladores."""
    heat, oven, light = ('element_on', 'oven_on', 'fire') if on else ('element', 'oven', 'soot')
    out = [cuboid('plinth', -16, 32, -16, -11.5, -16, 32, 'black_plate'), cuboid('kerb', -14.6, 30.6, -11.5, -9.8, -14.6, 30.6, 'riveted'),
           cuboid('walls', -13, 29, -9.8, 16, -13, 29, 'brick'), cuboid('cornice', -14.4, 30.4, 16, 18.4, -14.4, 30.4, 'copper_plate')]
    out += [cuboid('pillar', 8 + a * 20 - 2.6, 8 + a * 20 + 2.6, -9.8, 16, 8 + b * 20 - 2.6, 8 + b * 20 + 2.6, 'copper') for a in (-1, 1) for b in (-1, 1)]
    # La boca: fondo, resistencias, sujeciones, marco y umbral
    mouth = [rel('oven', 8, 1.6, 25, 17, 0.3, oven)]
    mouth += [rel('element', 8, v, 24.6, 1.5, 1.1, heat) for v in (-4.4, -0.8, 2.8, 6.4)]
    mouth += [rel('holder', u, 1.6, 1.3, 16.8, 1.5, 'porcelain') for u in (0.6, 8, 15.4)]
    mouth += frame('jamb', -4.5, -6.9, 20.5, 10.1, 2.0, 2.4, 'copper')
    mouth += [rel('sill', 8, -9.0, 31, 1.3, 2.8, 'hazard')]
    mouth += bolts([(u, v) for u in (-5.5, 21.5) for v in (-7.9, 11.1)], d=2.7, s=1.2)
    mouth += [rel('sign', 8, 13.9, 11, 2.0, 0.8, 'black_steel'), rel('sign_light', 4.8, 13.9, 1.4, 1.0, 1.1, 'bulb_amber' if on else 'bulb_off'),
              rel('sign_light', 8, 13.9, 1.4, 1.0, 1.1, 'bulb_amber' if on else 'bulb_off'), rel('sign_light', 11.2, 13.9, 1.4, 1.0, 1.1, 'bulb_amber' if on else 'bulb_off')]
    out += wall(21, 'south', mouth)
    for side in ('east', 'west'):  # dos bobinas y tres mirillas
        coils = []
        for u in (-3, 19):
            coils += [rel('coil_back', u, 1.6, 7.0, 17, 0.8, 'black_steel'), rel('coil', u, 1.6, 4.6, 13.4, 2.0, 'coil')]
            coils += [rel('coil_cap', u, v, 6.0, 1.8, 2.4, 'porcelain') for v in (-5.6, 8.8)]
        for v in (-4.6, 1.6, 7.8):
            coils += [rel('peep_rim', 8, v, 9.0, 4.0, 0.8, 'iron'), rel('peep', 8, v, 6.6, 2.0, 1.0, oven)]
        out += wall(21, side, coils)
    back = [rel('panel', 8, 1.6, 26, 16, 0.6, 'steel_plate')] + [q for u in (0, 16) for q in disc('fan', u, 3.4, 9.4, 1.0, 'black_steel') + [
        rel('blade', u, 3.4, 8.0, 1.5, 1.3 + 0.05 * n, 'polished', a=a) for n, a in enumerate((22.5, -67.5) if on else (0, 90))] + [rel('axle', u, 3.4, 1.8, 1.8, 1.6, 'brass')]]
    out += wall(21, 'north', back + [rel('socket', 8, -4.0, 7.6, 2.6, 1.1, 'black_steel'), rel('plug', 6.2, -4.0, 1.4, 1.4, 1.5, 'brass'), rel('plug', 9.8, -4.0, 1.4, 1.4, 1.5, 'brass')])
    # Cubierta, cúpula y chimenea
    out += [cuboid('roof', -8, 24, 18.4, 22, -8, 24, 'brick'), cuboid('roof_band', -8.8, 24.8, 21.2, 22.6, -8.8, 24.8, 'copper'),
            cuboid('dome', -3, 19, 22.6, 26, -3, 19, 'brick'), cuboid('dome_band', -3.7, 19.7, 25.4, 26.6, -3.7, 19.7, 'copper')]
    out += maquinas.collar('flue', (8, 8), 6, 1.8, 26.6, 32, 'iron') + [slab('flue_fire', 8, 26.6, 8, 8.4, 3.4, 8.4, light)]
    for a in (-1, 1):
        for b in (-1, 1):
            x, z = 8 + a * 19.4, 8 + b * 19.4
            out += [slab('post', x, 18.4, z, 1.8, 11.0, 1.8, 'copper'), slab('post_ball', x, 29.4, z, 3.0, 2.2, 3.0, 'copper')]
            out += [slab('shed', x, 19.4 + 3.2 * n, z, 4.8, 1.7, 4.8, 'porcelain') for n in range(3)]
    return out


def multiblock_refinery(on):
    """Refinería: torre blanca de cinco bloques con bandejas azules, dos columnas de cobre, pasarelas y la antorcha arriba."""
    lamp_on, level, fire = ('bulb_amber', 'fuel_on', 'flare') if on else ('bulb_off', 'distilled_off', 'soot')
    out = [cuboid('plinth', -6.4, 22.4, -16, -13.6, -6.4, 22.4, 'black_plate'), cuboid('hall', -4.6, 20.6, -13.6, -5.6, -4.6, 20.6, 'navy_plate'),
           cuboid('hall_roof', -5.4, 21.4, -5.6, -4.4, -5.4, 21.4, 'steel')]
    desk = [rel('screen', 8, -8.6, 7.6, 4.0, 0.3, 'screen_on' if on else 'screen_off')] + frame('screen_rim', 4.2, -10.6, 11.8, -6.6, 0.7, 0.8, 'brass')
    desk += [rel('desk', 8, -12.2, 9.4, 1.5, 1.4, 'steel')] + [rel('key', u, -12.2, 0.9, 0.7, 1.7, m) for u, m in ((5, 'signal'), (7, lamp_on), (9, 'ivory'), (11, 'brass'))]
    for u in (-1.2, 17.2):
        desk += [rel('pump', u, -9.6, 5.0, 6.0, 0.7, 'black_steel')] + disc('dial', u, -8.4, 3.0, 1.0, 'brass') + [rel('needle', u, -8.4, 0.5, 2.0, 1.3, 'needle', a=45 if on else -45)]
        desk += [rel('pump_valve', u, -11.6, 2.6, 0.8, 1.2, 'signal')]
    out += wall(12.6, 'south', desk)
    for side in ('east', 'west', 'north'):
        out += wall(12.6, side, [rel('duct', u, -9.6, 1.8, 7.6, 1.2, 'copper') for u in (0.4, 15.6)]
                    + [rel('grille', 8, -9.6, 8.6, 5.0, 0.4, 'black_steel')] + [rel('slat', 8, v, 7.6, 0.6, 0.7, 'navy') for v in (-11.2, -9.6, -8.0)])
    # La torre, sus aros y el nivel a la vista en los cuatro lados
    out += tube('tower', (8, 9.3, 8), 27.4, 8.6, 'white_plate', axis='y')
    out += [q for y in (0.6, 9.4, 18.2) for q in tube('tray', (8, y, 8), 1.6, 9.5, 'navy', axis='y')]
    for side in ALL:
        gauge_parts = []
        for v0, v1 in ((2.0, 8.0), (10.8, 16.8)):
            gauge_parts += [rel('gauge', 8, (v0 + v1) / 2, 2.4, v1 - v0, 0.3, level)] + frame('gauge_rim', 6.8, v0, 9.2, v1, 0.6, 0.7, 'brass')
        out += wall(8.6, side, gauge_parts)
    # Cuatro bajantes de cobre en las esquinas y las pasarelas amarillas que las sujetan
    for a in (-1, 1):
        for b in (-1, 1):
            x, z = 8 + a * 10.6, 8 + b * 10.6
            top = 21 if a == b else 14
            out += rod('pipe', x, z, -4.4, top, 1.5, 'copper') + [slab('pipe_cap', x, top, z, 3.8, 1.0, 3.8, 'brass'), slab('pipe_foot', x, -4.4, z, 4.0, 1.0, 4.0, 'brass')]
            out += [slab('elbow', x - a * 1.6, top - 2.4, z, 5.0, 1.7, 1.7, 'copper')] if a == b else [slab('elbow', x, top - 2.4, z - b * 1.6, 1.7, 1.7, 5.0, 'copper')]
    for y in (4.4, 12.6):
        out += maquinas.collar('walkway', (8, 8), 13.2, 3.4, y, y + 0.8, 'yellow_plate')
        out += maquinas.collar('rail', (8, 8), 13.4, 0.6, y + 2.8, y + 3.4, 'yellow')
        out += [slab('rail_post', 8 + a * 13.1, y + 0.8, 8 + b * 13.1, 0.55, 2.0, 0.55, 'yellow') for a, b in ((-1, -1), (-1, 1), (1, -1), (1, 1), (0, 1), (0, -1), (1, 0), (-1, 0))]
    # Cabeza y antorcha
    out += tube('head', (8, 24.0, 8), 2.0, 6.0, 'steel', axis='y') + rod('stack', 8, 8, 25.0, 29.4, 1.8, 'black_steel')
    out += [slab('burner', 8, 29.4, 8, 4.8, 0.9, 4.8, 'brass')]
    out += [slab('flame', 8, 30.3, 8, 3.0, 1.0, 3.0, fire), slab('flame_tip', 8, 31.3, 8, 1.6, 0.7, 1.6, fire)] if on else [slab('pilot', 8, 30.3, 8, 1.4, 1.7, 1.4, fire)]
    return out


def multiblock_processor(on):
    """Procesador de minerales: una cinta que cruza una trituradora de rodillos, un baño y un horno."""
    lamp_on, water, hot = ('bulb_amber', 'water_on', 'fire') if on else ('bulb_off', 'water_off', 'soot')
    out = [cuboid('plinth', -16, 32, -6.4, -4.2, -6.4, 22.4, 'black_plate'), cuboid('bed', -14.8, 30.8, -4.2, 2.6, -4.6, 20.6, 'steel_plate'),
           cuboid('bed_rim', -15.4, 31.4, 2.6, 3.6, -5.2, 21.2, 'gold_trim'), cuboid('belt', -15.8, 31.8, 3.6, 4.8, 2.6, 13.4, 'belt')]
    out += [cuboid('guard', -15.6, 31.6, 3.6, 5.8, z, z + 0.8, 'hazard') for z in (1.8, 13.4)]
    front = [rel('screen', 8, -0.7, 7.0, 4.4, 0.3, 'screen_on' if on else 'screen_off')] + frame('screen_rim', 4.5, -2.9, 11.5, 1.5, 0.7, 0.9, 'gold_trim')
    for u in (-9.5, 25.5):
        front += [rel('hatch', u, -0.7, 8.0, 5.0, 0.6, 'mint_plate'), rel('hatch_bar', u, -0.7, 5.0, 0.9, 1.1, 'polished')]
    for u in (-2.4, 18.4):
        front += disc('wheel', u, -0.7, 4.4, 0.7, 'black_steel') + [rel('spoke', u, -0.7, 3.6, 0.8, 1.0 + 0.05 * n, 'brass', a=a) for n, a in enumerate((22.5, -67.5) if on else (0, 90))]
    out += wall(12.6, 'south', front)
    out += wall(12.6, 'north', [rel('vent', u, -0.7, 9.0, 4.6, 0.5, 'black_steel') for u in (-6, 8, 22)] + [rel('slat', u, v, 8.0, 0.7, 0.8, 'mint') for u in (-6, 8, 22) for v in (-2.0, -0.6, 0.8)])
    # Trituradora: dos bastidores, tolva y dos rodillos dentados a la vista por delante
    out += [cuboid('crush_side', -14.6, -2.6, 3.6, 16, z0, z1, 'mint_plate') for z0, z1 in ((-3.4, 1.8), (14.2, 19.4))]
    out += [cuboid('crush_top', -15.2, -2.0, 16, 18, -4.0, 20.0, 'mint')] + maquinas.collar('hopper', (-8.6, 8), 6.2, 1.2, 18, 22.4, 'steel')
    out += [slab('ore_heap', -8.6, 18, 8, 9.8, 2.8, 9.8, 'rubble'), slab('ore_heap', -7.8, 20.8, 7.4, 5.4, 1.0, 5.4, 'rubble')]
    for x, m in ((-11.4, 'teeth_fwd' if on else 'teeth'), (-5.8, 'teeth_back' if on else 'teeth')):
        out += [box('roller', (x, 11, 8), (4.4, 4.4, 12.4), m), box('roller', (x, 11, 8), (4.2, 4.2, 12.36), m, r=(0, 0, 45))]
    for s, z in (('south', 19.4), ('north', 19.4)):
        out += wall(11.4, s, [q for u in ((-11.4, -5.8) if s == 'south' else (21.8, 27.4)) for q in disc('gear', u, 10.4, 4.6, 0.7, 'brass') + [rel('gear_pin', u, 10.4, 1.4, 1.4, 1.2, 'polished')]])
    # Baño: cuba de vidrio con arcos
    out += [cuboid('tub', 1.0, 15.0, 4.8, 13.6, 2.6, 13.4, water), cuboid('tub_glass', 0.4, 15.6, 4.8, 14.2, 1.9, 14.1, 'glass')]
    out += [cuboid('arch', x, x + 1.6, 3.6, 17.2, z0, z1, 'gold_trim') for x in (-0.6, 7.2, 15.0) for z0, z1 in ((-1.0, 1.6), (14.4, 17.0))]
    out += [cuboid('arch_top', x, x + 1.6, 17.2, 19.0, -1.0, 17.0, 'gold_trim') for x in (-0.6, 7.2, 15.0)]
    out += [cuboid('spray', 1.0, 15.0, 15.0, 16.6, 6.9, 9.1, 'copper')] + [slab('nozzle', x, 14.2, 8, 1.2, 0.8, 1.2, 'brass') for x in (3.4, 5.6, 10.6, 12.8)]
    # Horno: ladrillo con boca y chimenea doble
    out += [cuboid('kiln', 18.6, 30.6, 4.8, 17, -3.4, 19.4, 'brick'), cuboid('kiln_foot', 18.6, 30.6, 3.6, 4.8, 14.2, 19.4, 'brick'), cuboid('kiln_foot', 18.6, 30.6, 3.6, 4.8, -3.4, 1.8, 'brick'),
            cuboid('kiln_roof', 18.0, 31.2, 17, 18.6, -4.0, 20.0, 'copper_plate')]
    for z in (3, 13):
        out += maquinas.collar('flue', (24.6, z), 2.8, 0.9, 18.6, 22.4, 'iron') + [slab('flue_fire', 24.6, 18.6, z, 3.8, 1.6, 3.8, hot)]
    glow = [rel('mouth', 24.6, 10.8, 7.0, 6.0, 0.3, 'oven_on' if on else 'oven')] + [rel('bar', 24.6, v, 7.0, 0.9, 0.7, 'element_on' if on else 'element') for v in (9.2, 10.8, 12.4)] \
        + frame('mouth_rim', 21.1, 7.8, 28.1, 13.8, 0.9, 1.0, 'copper')
    out += wall(11.4, 'south', glow + [rel('lamp', 24.6, 15.8, 2.4, 1.0, 0.7, lamp_on)])
    out += wall(23.8 - 1.2, 'east', [rel('exit', 8, 6.6, 9.8, 3.4, 0.3, 'oven_on' if on else 'oven'), rel('exit_lip', 8, 9.0, 11.4, 1.2, 0.9, 'copper')])
    # Lo que va por la cinta
    out += [slab('chunk', x, 4.8, z, s, s * 0.8, s, 'rubble') for x, z, s in ((-14.0, 5.6, 2.2), (-13.2, 9.8, 2.6), (-0.9, 6.6, 1.4))]
    out += [slab('ingot', 31.0, 4.8, z, 1.4, 1.1, 3.4, m) for z, m in ((5.4, 'copper'), (10.2, 'sun'))]
    return out


def arm(x, z, side, on):
    """Brazo articulado de la mesa: base, dos tramos y pinza, inclinado hacia el centro."""
    reach = (-side) * 1.0
    a1, a2 = (22.5, 67.5) if on else (22.5, 45)
    out = tube('arm_base', (x, 7.2, z), 1.6, 2.6, 'black_steel', axis='y') + [slab('arm_turret', x, 8.0, z, 3.6, 1.6, 3.6, 'sun')]
    # Los tramos giran alrededor de z; el segundo empieza donde acaba el primero
    long1, long2 = 5.0, 5.6
    t1, t2 = math.radians(a1), math.radians(a2)
    x1, y1 = x + reach * long1 * math.sin(t1), 9.2 + long1 * math.cos(t1)
    x2, y2 = x1 + reach * long2 * math.sin(t2), y1 + long2 * math.cos(t2) * (0.35 if on else 0.2)
    out += [box('arm_low', ((x + x1) / 2, (9.2 + y1) / 2, z), (1.7, long1 + 0.8, 1.9), 'sun', r=(0, 0, -reach * a1)),
            box('elbow', (x1, y1, z), (2.6, 2.6, 2.5), 'black_steel'), box('elbow_pin', (x1, y1, z), (1.2, 1.2, 3.1), 'polished')]
    mid = ((x1 + x2) / 2, y1)
    out += [box('arm_high', (mid[0], mid[1], z), (abs(x2 - x1) + 0.6, 1.5, 1.6), 'sun'), box('wrist', (x2, y1, z), (2.0, 2.2, 2.2), 'black_steel')]
    drop = 2.6 if on else 1.4
    return out + [slab('tool', x2, y1 - 1.1 - drop, z, 0.9, drop, 0.9, 'polished'), slab('tip', x2, y1 - 1.7 - drop, z, 0.5, 0.6, 0.5, 'weld' if on else 'brass')]


def multiblock_assembler(on):
    """Ensambladora industrial: mesa larga con bandejas, cuatro brazos y la pieza a medio hacer en el centro."""
    lamp_on = 'bulb_amber' if on else 'bulb_off'
    out = [cuboid('plinth', -16, 32, -1.6, 0.2, -6.4, 22.4, 'black_plate'), cuboid('cabinet', -14.6, 30.6, 0.2, 5.0, -5.0, 21.0, 'ivory_plate'),
           cuboid('top', -15.6, 31.6, 5.0, 6.4, -6.0, 22.0, 'steel_plate')]
    front = [rel('screen', 8, 2.6, 7.0, 3.4, 0.3, 'screen_on' if on else 'screen_off')] + frame('screen_rim', 4.5, 0.9, 11.5, 4.3, 0.5, 0.7, 'gold_trim')
    for u in (-11, -4.4, 20.4, 27):
        front += [rel('drawer', u, 2.6, 5.6, 3.8, 0.5, 'ivory'), rel('handle', u, 3.4, 2.6, 0.7, 0.9, 'brass')]
    out += wall(13, 'south', front)
    out += wall(13, 'north', [rel('duct', 8, 2.6, 40, 1.6, 0.7, 'copper')] + [rel('clamp', u, 2.6, 1.2, 2.6, 0.95, 'black_steel') for u in (-8, 0, 8, 16, 24)])
    for side in ('east', 'west'):
        out += wall(22.6, side, [rel('vent', 8, 2.6, 16, 3.6, 0.4, 'black_steel')] + [rel('slat', 8, v, 14, 0.7, 0.7, 'ivory') for v in (1.6, 3.4)])
    # La pieza, en su plato, y las franjas que marcan la zona de los brazos
    out += [slab('zone', 8, 6.4, 8, 17, 0.3, 17, 'hazard'), slab('pad', 8, 6.7, 8, 12.6, 0.9, 12.6, 'black_steel'), slab('pad_ring', 8, 7.6, 8, 9.0, 0.5, 9.0, 'gold_trim')]
    out += [slab('work', 8, 8.1, 8, 5.6, 1.6, 5.6, 'void_box'), slab('work_core', 8, 9.7, 8, 3.2, 1.2, 3.2, 'hologram' if on else 'silicon')]
    for x, side in ((-3.4, -1), (19.4, 1)):
        for z in (3.4, 12.6):
            out += arm(x, z, side, on)
    # Bandejas con piezas y dos torres de alimentación con piloto
    for x, m1, m2 in ((-12.0, 'copper', 'board'), (28.0, 'board', 'silicon')):
        out += maquinas.collar('tray', (x, 8), 3.0, 0.5, 6.4, 7.8, 'polished')
        out += [slab('part', x - 1.0, 6.4, 6.8, 1.8, 1.0, 2.4, m1), slab('part', x + 1.1, 6.4, 9.2, 1.6, 0.8, 2.0, m2)]
        for z in (-2.4, 18.4):
            out += [slab('tower', x, 6.4, z, 4.2, 9.2, 4.2, 'ivory_plate'), slab('tower_band', x, 9.8, z, 4.6, 0.9, 4.6, 'signal'), slab('tower_cap', x, 15.6, z, 4.8, 0.8, 4.8, 'steel'),
                    slab('beacon', x, 16.4, z, 2.0, 1.2, 2.0, lamp_on)]
    return out


mat('void_box', 'plate', ramp('#101318', '#3e4652', '#9aa4b2'), panel=4)

# id: (nombre, color, moldura, dibujo de la consola, conjunto, bloques de ancho, alto y fondo)
BIG = {'furnace_industrial': ('Horno industrial', 'rust', 'copper', icon_furnace, furnace_industrial, (3, 3, 3)),
       'multiblock_refinery': ('Refinería', 'navy', 'gold_trim', icon_refinery, multiblock_refinery, (3, 5, 3)),
       'multiblock_processor': ('Procesador de minerales', 'mint', 'gold_trim', icon_processor, multiblock_processor, (5, 3, 3)),
       'multiblock_assembler': ('Ensambladora industrial', 'ivory', 'gold_trim', icon_assembler, multiblock_assembler, (5, 2, 3))}
FRAMES = {'frame_industrial': ('Carcasa industrial', frame_industrial), 'frame_quantum': ('Carcasa cuántica', frame_quantum)}


def one_block(ident, name, made):
    body, parts = made
    it = table(ident, bury(body, parts), name)
    mesas.check(it)
    return it


def whole(ident, on):
    """El conjunto: 16 píxeles por bloque, y ninguna pieza fuera de su sitio."""
    name, _, _, _, make, size = BIG[ident]
    unit = 48.0 / max(size)
    it = Item(ident + ('_on' if on else '_whole'), bury([], make(on), block=False), M, style='furniture', base='paper', name=name, density=16 / unit)
    if it.animated:
        it.paint(frames=4)
        it.frametime = 4
    lo, hi = it.bounds()
    for k in range(3):
        half = size[k] * unit / 2
        assert 8 - half <= lo[k] + 1e-6 and hi[k] <= 8 + half + 1e-6, '%s se sale en %s: %s..%s' % (it.id, 'xyz'[k], lo[k], hi[k])
    mesas.check(it, block=False)
    return it


def job(key):
    """Un modelo por clave; en procesos aparte, porque comprobarlos cuesta."""
    kind, ident = key
    if kind == 'frame':
        return one_block(ident, FRAMES[ident][0], FRAMES[ident][1]())
    if kind == 'loose':
        name, color, trim, icon, _, _ = BIG[ident]
        it = one_block(ident, name, controller(color, icon(), trim))
        x, y, z = it.display['gui']['rotation']  # en la ranura, el frente y no la espalda
        it.display['gui']['rotation'] = [x, (y + 180) % 360, z]
        return it
    return whole(ident, kind == 'on')


JOBS = [('frame', i) for i in FRAMES] + [(kind, i) for i in BIG for kind in ('loose', 'whole', 'on')]


def models():
    return [job(k) for k in JOBS]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase4e'
    with ProcessPoolExecutor(5) as ex:
        items = list(ex.map(job, JOBS))
    mesas.build(items[:2], __file__, OUT, BASE)
    mesas.copy_to(items[2:], OUT, MACHINES_PACK)
    with ProcessPoolExecutor(5) as ex:
        list(ex.map(mesas.previews, [items[:2]] + [items[i:i + 3] for i in range(2, len(items), 3)], [target] * 5, ['hoja_carcasas'] + ['hoja_' + i for i in BIG]))
    print('Vistas previas: %d modelos en %s' % (len(items), target))
