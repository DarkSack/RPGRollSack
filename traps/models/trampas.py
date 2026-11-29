"""
Modelos de las trampas colocables de RPGRoll-Traps 1.2.0, para la skill minecraft-models.

    python <skill>/scripts/build.py traps/models/trampas.py --out build/trampas --targets vanilla

Se ven sobre un ItemDisplay sin transformación encima del bloque de la trampa (TrapDetailDisplays):
el bloque va de 0 a 16 y el suelo está en y = 0. El ítem de la trampa usa el mismo modelo. Diseño
propio, texturas pintadas por código.

    bear_trap       cepo abierto: aro con dientes, plato de presión y cadena
    flame_vent      rejilla de hierro oscuro sobre brasas que brillan
    frost_rune      losa con runas heladas y cristales de hielo en las esquinas
    tripwire_alarm  dos ganchos con la cuerda tendida y una campanilla
    tesla_coil      columna de cobre con anillos y una esfera cargada arriba
    *_spikes        racimo de pirámides cuadradas sobre una placa fina, una por material

Tras el build se copian a traps/src/main/resources: models/item/trap, textures/item/trap,
items/trap y blockbench/trap (ver el informe de la tarea 9).
"""
from mcmodel import *

NAMESPACE = 'rpgroll_traps'
TITLE = 'RPGRoll-Traps'
AUTHOR = 'RPGRoll'

iron = material('metal', ramp('#2b2f36', '#7d858f', '#e6ebf0'))
dark_iron = material('plate', ramp('#141518', '#34373d', '#5d626b'), panel=8)
rust = material('metal', ramp('#3a1d10', '#7a4326', '#b9784a'), tone=0.4)
chain = material('trim', ramp('#25282d', '#6a7078', '#c7ccd2'))
ember = material('energy', ramp('#4a0800', '#e0480c', '#ffd27a'), glow=12, cycles=1.0)
rune = material('rune', ramp('#141a26', '#2c3a52', '#51678a'), energy=ramp('#0e4a66', '#5fd0ff', '#e6fbff'))
ice = material('crystal', ramp('#2a5f86', '#8fd3f5', '#f2fdff'), glow=6)
glyph = material('flat', ramp('#3fb8e8', '#8fe6ff', '#e6fbff'), glow=10)
wood = material('wood', ramp('#3a2414', '#7a5230', '#b2814e'))
string = material('flat', ramp('#bdb6a8', '#e8e3d8', '#ffffff'))
brass = material('trim', ramp('#4a3208', '#c9971f', '#fff0a6'))
copper = material('metal', ramp('#4a2412', '#c46c3c', '#ffc29a'))
copper_trim = material('trim', ramp('#3a1a0c', '#a3562c', '#f0a676'))
charge = material('orb', ramp('#0b3a5a', '#4fc3ff', '#f0fbff'), glow=15)
stone_plate = material('plate', ramp('#1f2125', '#4a4e55', '#7b8089'), panel=8)

SPIKE_MATS = {
    'iron_spikes': material('metal', ramp('#30343b', '#8d959f', '#f2f5f8')),
    'gold_spikes': material('metal', ramp('#5a3a06', '#d8a521', '#fff3b0')),
    'diamond_spikes': material('crystal', ramp('#0d5560', '#4fe0e8', '#f0ffff')),
}

MATS = {'iron': iron, 'dark_iron': dark_iron, 'rust': rust, 'chain': chain, 'ember': ember, 'rune': rune,
        'ice': ice, 'glyph': glyph, 'wood': wood, 'string': string, 'brass': brass, 'copper': copper,
        'copper_trim': copper_trim, 'charge': charge, 'stone_plate': stone_plate,
        **{k: m for k, m in SPIKE_MATS.items()}}


def bear_trap():
    p = []
    # Aro de la base, ocho tramos a 45 grados.
    # Largo en z: girado por ring() queda tangente al círculo.
    p += ring('frame', (8, 0.6, 8), 6.2, 8, (1.2, 1.2, 5.0), 'rust')
    # Mandíbulas abiertas: dos arcos con dientes hacia arriba, a cada lado.
    for z in (3.0, 13.0):
        p.append(box('jaw', (8, 1.6, z), (9, 1.0, 1.2), 'iron'))
        for x in (4.6, 6.3, 8.0, 9.7, 11.4):
            p.append(box('tooth', (x, 2.9, z), (0.9, 1.8, 0.9), 'iron'))
            p.append(box('tooth_tip', (x, 4.1, z), (0.45, 0.7, 0.45), 'iron'))
    # Muelles a los lados y el plato de presión en el centro.
    for x in (1.6, 14.4):
        p.append(box('spring', (x, 1.0, 8), (1.6, 1.6, 4.4), 'dark_iron'))
    p.append(box('pan', (8, 0.9, 8), (4.6, 0.6, 4.6), 'dark_iron'))
    p.append(box('pan_pin', (8, 1.4, 8), (1.2, 0.6, 1.2), 'iron'))
    # Cadena que sale hacia atrás.
    for i, x in enumerate((15.0, 15.6)):
        p.append(box('chain', (x, 0.4, 10.4 + i * 1.6), (0.7, 0.7, 1.8), 'chain', r=(0, 45 * (i % 2), 0)))
    return Item('trap/bear_trap', p, MATS, style='furniture', name='Bear Trap')


def flame_vent():
    p = [box('ember_bed', (8, 0.65, 8), (11, 1.3, 11), 'ember', hide={'down'})]
    # Marco y barrotes de la rejilla.
    for z in (2.0, 14.0):
        p.append(box('frame', (8, 1.2, z), (14, 2.4, 1.6), 'dark_iron'))
    for x in (2.0, 14.0):
        p.append(box('frame', (x, 1.2, 8), (1.6, 2.4, 10.4), 'dark_iron'))
    for x in (4.6, 7.0, 9.0, 11.4):
        p.append(box('bar', (x, 1.6, 8), (0.9, 0.8, 10.4), 'iron'))
    p.append(box('crossbar', (8, 1.9, 8), (10.4, 0.6, 0.9), 'iron'))
    for x in (2.0, 14.0):
        for z in (2.0, 14.0):
            p.append(box('bolt', (x, 2.6, z), (1.0, 0.5, 1.0), 'iron'))
    return Item('trap/flame_vent', p, MATS, style='furniture', name='Flame Vent')


def frost_rune():
    p = bevel('slab', (8, 0.8, 8), (13, 1.6, 13), 'rune', edge=0.6) + [
        box('center_gem', (8, 1.9, 8), (2.4, 0.8, 2.4), 'ice', r=(0, 45, 0))]
    # Copo grabado en la cara de arriba: cuatro brazos y sus ramitas.
    for a in (0, 45, 90, 135):
        p.append(box('glyph', (8, 1.62, 8), (9.0, 0.1, 0.7), 'glyph', r=(0, a, 0)))
    for x, z in ((4.6, 8), (11.4, 8), (8, 4.6), (8, 11.4)):
        p.append(box('glyph_twig', (x, 1.62, z), (1.8, 0.1, 1.8), 'glyph', r=(0, 45, 0)))
    # Cristales de hielo en las esquinas, inclinados hacia fuera.
    for x, z, a in ((2.6, 2.6, 22.5), (13.4, 2.6, -22.5), (2.6, 13.4, -22.5), (13.4, 13.4, 22.5)):
        p.append(box('shard', (x, 3.0, z), (1.4, 4.2, 1.4), 'ice', r=(0, 0, a)))
        p.append(box('shard_small', (x + (1.2 if x > 8 else -1.2), 2.0, z), (0.9, 2.4, 0.9), 'ice', r=(a, 0, 0)))
    return Item('trap/frost_rune', p, MATS, style='furniture', name='Frost Rune')


def tripwire_alarm():
    p = []
    for x in (2.6, 13.4):
        p.append(box('post', (x, 3.4, 8), (1.4, 6.8, 1.4), 'wood'))
        p.append(box('stake', (x, 0.3, 8), (2.6, 0.6, 2.6), 'wood'))
        p.append(box('hook', (x, 4.6, 8), (0.6, 1.4, 2.2), 'iron'))
    p.append(box('wire', (8, 4.6, 8), (10.2, 0.3, 0.3), 'string'))
    # Campanilla colgada del poste de la derecha.
    p.append(box('arm', (13.4, 6.3, 9.6), (0.6, 0.6, 3.0), 'iron'))
    p.append(box('bell', (13.4, 4.85, 10.8), (2.0, 2.3, 2.0), 'brass'))
    p.append(box('bell_lip', (13.4, 3.75, 10.8), (2.6, 0.5, 2.6), 'brass'))
    p.append(box('clapper', (13.4, 3.2, 10.8), (0.6, 0.6, 0.6), 'iron'))
    return Item('trap/tripwire_alarm', p, MATS, style='furniture', name='Tripwire Alarm')


def tesla_coil():
    p = bevel('base', (8, 1.0, 8), (9, 2.0, 9), 'dark_iron', edge=0.5)
    p += tube('column', (8, 6.6, 8), 9.2, 1.2, 'copper', axis='y')
    for y in (3.4, 5.2, 7.0, 8.8, 10.6):
        p += tube('coil', (8, y, 8), 0.6, 2.3, 'copper_trim', axis='y')
    p.append(box('collar', (8, 11.6, 8), (4.2, 0.8, 4.2), 'dark_iron'))
    p += orb('sphere', (8, 13.6, 8), 2.2, 'charge')
    return Item('trap/tesla_coil', p, MATS, style='furniture', name='Tesla Coil')


def pyramid(name, cx, cz, width, height, mat, y0, steps=7):
    """Pirámide cuadrada escalonada: cada capa más estrecha, con una punta fina arriba."""
    out = []
    layer = height / (steps + 1)
    for k in range(steps):
        w = width * (1 - k / float(steps + 0.6))
        out.append(box(name, (cx, y0 + layer * (k + 0.5), cz), (w, layer, w), mat, hide={'down'}))
    out.append(box(name + '_tip', (cx, y0 + layer * (steps + 0.5), cz), (width * 0.12, layer, width * 0.12), mat))
    return out


def spikes_model(id, mat):
    p = bevel('plate', (8, 0.5, 8), (16, 1.0, 16), 'stone_plate', edge=0.4)
    # Rejilla de 3 x 3: las esquinas más bajas, la del centro la más alta.
    for x in (3.0, 8.0, 13.0):
        for z in (3.0, 8.0, 13.0):
            edges = (x != 8.0) + (z != 8.0)
            height = (7.6, 6.4, 5.4)[edges]
            p += pyramid('spike', x, z, 4.8, height, mat, 1.0)
    names = {'iron_spikes': 'Iron Spikes', 'gold_spikes': 'Gold Spikes', 'diamond_spikes': 'Diamond Spikes'}
    return Item('trap/' + id, p, MATS, style='furniture', name=names[id])


MODELS = [bear_trap(), flame_vent(), frost_rune(), tripwire_alarm(), tesla_coil()] + [
    spikes_model(id, id) for id in SPIKE_MATS]
