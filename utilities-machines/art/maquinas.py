"""
Arte de RPGRoll-Utilities-Machines: las cinco máquinas de la Fase 4A, las ocho de fluidos de la 4B-2, las nueve de la 4C-2, las siete de la
4D-1 y las ocho de la 4D-2, cada una parada (<id>) y en marcha (<id>_on).
Desde la raíz del repo:

    python utilities-machines/art/maquinas.py [carpeta de vistas previas]

Usa los materiales, las comprobaciones y el constructor de las mesas (utilities/art/fase3/mesas.py), porque el portador
es la misma rejilla de cobre. Escribe los modelos y pack.yml en el pack embebido de este módulo, y una vista previa por
máquina más maquinas.png con las de su fase, por defecto en fase4, fase4b2, fase4c2, fase4d1 y fase4d2 de E:/Dev/RPGRoll/docs/utilities/arte. Los
fondos de los menús los hace utilities/art/fase3/fondos.py.

Los cuatro lados de cada máquina son iguales: sus caras se configuran en el menú y no miran a ningún sitio. Lo que sube
por encima del bloque no se sale de su planta, así que otra máquina puesta encima lo tapa entero.

Cuatro de la 4D-2 trabajan por una cara (fronted): su frente es el sur y el display lo gira hacia los seis lados, así que no
suben por encima del bloque: tumbadas, se meterían en el de al lado. Arriba y a los costados, una flecha señala el frente.
"""
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'utilities', 'art', 'fase3'))
sys.dont_write_bytecode = True

import mesas  # noqa: E402
from mesas import *  # noqa: E402,F403
from mesas import AUTHOR, NAMESPACE, TITLE, _at  # noqa: E402,F401
from energia import CREAM, octo, sides  # noqa: E402

# Después de importar: las mesas traen sus propios HERE, MODULE, OUT y PACK.
MODULE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(MODULE, 'build', 'arte-fase4')
PACK = os.path.join(MODULE, 'src', 'main', 'resources', 'resourcepack')
PACK_YML = """# Modelos de RPGRoll-Utilities-Machines, generados con utilities-machines/art/maquinas.py (skill minecraft-models).
id: rpgroll-utilities-machines
name: rpgroll-utilities-machines
version: '1.0'
author: 'RPGRoll'
namespace: rpgroll_utilities
priority: 26
description: 'Modelos de RPGRoll-Utilities-Machines'
"""
ALL = ('north', 'south', 'east', 'west')

# ================================================================ materiales propios


def origin(p, f):
    """Esquina de arriba a la izquierda de la cara en el bloque: el dibujo sigue de una pieza a otra."""
    u = {'north': 16 - p.to[0], 'south': p.frm[0], 'east': 16 - p.to[2], 'west': p.frm[2]}.get(f, p.frm[0])
    return int(round(u)), int(round(32 - p.to[1] if f in ALL else p.frm[2]))


def bricks(m, f, w, h, rnd, p, phase, i):
    """Ladrillo de 6 x 3 píxeles con la junta oscura y cada ladrillo en su tono."""
    r, (u0, v0) = m['ramp'], origin(p, f)
    px = []
    for y in range(h):
        row = []
        for x in range(w):
            a, b = y + v0, x + u0
            b += 3 * (a // 3 % 2)
            tone = ((a // 3) * 7 + (b // 6) * 5) % 4 * 0.5
            joint = a % 3 == 2 or b % 6 == 5
            row.append(_at(r, (1.0 if joint else 3.6 + tone) + rnd.uniform(-0.4, 0.4)))
        px.append(row)
    return px


def teeth(m, f, w, h, rnd, p, phase, i):
    """Rodillo dentado: dientes al tresbolillo que corren a lo largo del giro (option spin=1/-1; 0, parado)."""
    r = m['ramp']
    shift = int(round(phase * 4)) * m['spin']
    px = []
    for y in range(h):
        row = []
        for x in range(w):
            k = (y - shift + 2 * (x // 2 % 2)) % 4
            row.append(_at(r, (6.6, 4.6, 1.6, 0.4)[k] + rnd.uniform(-0.2, 0.2)))
        px.append(row)
    return px


def hazard(m, f, w, h, rnd, p, phase, i):
    """Franjas diagonales amarillas y negras, gastadas."""
    r, e = m['ramp'], m['dark']
    return [[_at(r if (x + y) // 3 % 2 else e, 4.4 + rnd.uniform(-0.8, 0.8)) for x in range(w)] for y in range(h)]


def liquid(m, f, w, h, rnd, p, phase, i):
    """Líquido tras un vidrio: más claro arriba, con burbujas que suben; por arriba, ondas (still=True: quieto)."""
    r, t, n = m['ramp'], 2 * math.pi * phase, len(m['ramp'])
    if f in ('up', 'down'):
        return [[_at(r, n * 0.5 + 1.1 * math.sin(x * 0.9 + t) + 1.1 * math.sin(y * 0.8 - t + x * 0.3)) for x in range(w)]
                for y in range(h)]
    px = [[_at(r, n * 0.62 - 2.2 * y / float(max(1, h - 1)) + 0.5 * math.sin(x * 1.1 + y * 0.5 + t)) for x in range(w)]
          for y in range(h)]
    px[0] = [r[-2]] * w  # la superficie
    if not m.get('still') and h > 2:
        for _ in range(max(1, w * h // 14)):
            x, y = rnd.randrange(w), rnd.randrange(h - 1)
            px[1 + int(y - phase * (h - 1)) % (h - 1)][x] = r[-1]
    return px


def sieve(m, f, w, h, rnd, p, phase, i):
    """Chapa perforada; gira con spin=1 y está parada con 0."""
    r, shift = m['ramp'], int(round(phase * 4)) * m['spin']
    return [[_at(r, 0.6 if (y - shift) % 4 in (0, 1) and x % 3 != 2 else 5.4 - 0.4 * ((y - shift) % 4)) for x in range(w)]
            for y in range(h)]


PAINTERS.update({'bricks': bricks, 'teeth': teeth, 'hazard': hazard, 'liquid': liquid, 'sieve': sieve})

TOOTH = ramp('#101216', '#59616c', '#d4dce4')
HOT = ramp('#7a1200', '#ff5a1e', '#ffe29a')
mat('brick', 'bricks', ramp('#3c2018', '#95503a', '#c88466'))
mat('brick_dark', 'bricks', ramp('#17181c', '#4a4c55', '#83868f'))
mat('porcelain', 'flat', CREAM, tone=5)
mat('element', 'grip', ramp('#24201f', '#6a5a54', '#a8948a'))
mat('element_on', 'energy', HOT, glow=15, cycles=1.0)
mat('oven', 'flat', ramp('#0c0706', '#1d1210', '#2c1c18'), tone=3)
mat('oven_on', 'energy', ramp('#3a0600', '#a82408', '#ff7a2c'), glow=10, cycles=1.0)
mat('teeth', 'teeth', TOOTH, spin=0)
mat('teeth_fwd', 'teeth', TOOTH, spin=1, animate=True)
mat('teeth_back', 'teeth', TOOTH, spin=-1, animate=True)
mat('green', 'metal', ramp('#12301a', '#3f8a4c', '#a6e0a0'))
mat('green_plate', 'plate', ramp('#12301a', '#3a7c46', '#8ccf8c'), panel=6)
mat('blue', 'metal', ramp('#0c2038', '#2f6aa8', '#9ccaf2'))
mat('violet', 'metal', ramp('#22143a', '#6d4a9e', '#c8a8ee'))
mat('violet_plate', 'plate', ramp('#22143a', '#5f4090', '#b090dc'), panel=6)
mat('hazard', 'hazard', ramp('#6a4a06', '#e6b422', '#fff0a0'), dark=ramp('#08080a', '#1c1c20', '#303038'))
mat('rubble', 'cobble', ramp('#3a3b3f', '#7d7f85', '#b4b6bb'), cell=2.6)
mat('dense', 'cobble', ramp('#26272b', '#565960', '#8c9098'), cell=2)
mat('slag', 'cracked', ramp('#0e0c0d', '#2c2728', '#4c4546'), energy=ramp('#180a06', '#381810', '#4a2418'), every=12)
mat('melt_copper', 'energy', ramp('#8a1c00', '#ff6a26', '#ffd08a'), glow=15, cycles=1.0)
mat('melt_gold', 'energy', ramp('#a04a00', '#ffb21e', '#fff6b0'), glow=15, cycles=1.0)
mat('melt_silver', 'energy', ramp('#8a4a30', '#ffd8b0', '#ffffff'), glow=15, cycles=1.0)
mat('billet_off', 'metal', ramp('#20242a', '#7a848e', '#d0d8e0'))
mat('billet_on', 'energy', HOT, glow=13, cycles=1.0)
# Las de fluidos
mat('empty', 'flat', ramp('#0c1214', '#1c2a2e', '#34484c'), tone=3)
mat('water_off', 'liquid', ramp('#0a1c34', '#1e4470', '#5a8cbc'), still=True)
mat('water_on', 'liquid', ramp('#143c86', '#3f80ea', '#d4ecff'), glow=4, animate=True)
mat('distilled_off', 'liquid', ramp('#2c4a58', '#5c8798', '#a4c8d4'), still=True)
mat('distilled_on', 'liquid', ramp('#2a86b8', '#7cd0f4', '#f4feff'), glow=7, animate=True)
mat('fuel_on', 'liquid', ramp('#6a4604', '#e6b430', '#fff6c0'), glow=8, animate=True)
mat('crude', 'liquid', ramp('#060504', '#2b2118', '#6a543c'), still=True)
mat('crude_on', 'liquid', ramp('#060504', '#2b2118', '#8a6e4c'), animate=True)
mat('sieve', 'sieve', ramp('#12181a', '#6c7a7c', '#d6e2e2'), spin=0)
mat('sieve_on', 'sieve', ramp('#12181a', '#6c7a7c', '#d6e2e2'), spin=1, animate=True)
mat('teal', 'metal', ramp('#0a302e', '#2f8a80', '#9ce4d6'))
mat('teal_plate', 'plate', ramp('#0a302e', '#2a7a72', '#84ccc0'), panel=6)
mat('white', 'metal', ramp('#6a727a', '#ccd4da', '#ffffff'))
mat('white_plate', 'plate', ramp('#5c646c', '#bac4cc', '#f6fafc'), panel=6)
mat('red', 'metal', ramp('#300808', '#9c2c22', '#f08c74'))
mat('red_plate', 'plate', ramp('#300808', '#86281e', '#d8705c'), panel=6)
mat('yellow', 'metal', ramp('#4a3404', '#dca820', '#fff0a4'))
mat('yellow_plate', 'plate', ramp('#4a3404', '#c4961c', '#f4d878'), panel=6)
mat('frost', 'metal', ramp('#2c5a74', '#82c0dc', '#f0fcff'))
mat('frost_plate', 'plate', ramp('#24485e', '#6aa6c2', '#d4f0fa'), panel=6)
mat('ice', 'skin', ramp('#6aa8d0', '#b0dcf4', '#ffffff'), cell=3)
mat('navy', 'metal', ramp('#0c1230', '#384a90', '#a0b2ec'))
mat('navy_plate', 'plate', ramp('#0c1230', '#30407c', '#8092cc'), panel=6)
mat('lilac', 'metal', ramp('#3a1c4a', '#b07ac8', '#f6dcff'))
mat('crystal_off', 'skin', ramp('#2c2236', '#5e4c70', '#9484a8'), cell=2)
mat('crystal_on', 'crystal', ramp('#8a2c9c', '#f08cf0', '#ffffff'), glow=12)
mat('flare', 'energy', ramp('#a02c00', '#ff8a1e', '#fff2b0'), glow=15, cycles=1.0)
mat('cobble', 'cobble', ramp('#3a3b3f', '#7d7f85', '#c0c2c6'), cell=2.6)
# Las de la 4C-2
for _name, _dark, _mid, _light in (('coral', '#40101c', '#cc5468', '#ffb8c0'), ('cyan', '#06303a', '#28a0b8', '#a0eef8'),
                                   ('tan', '#3c2c14', '#b8925a', '#f0dcae'), ('olive', '#24260a', '#84883a', '#d8dc90'),
                                   ('magenta', '#30082a', '#983484', '#eca0dc'), ('mint', '#103a2a', '#58b88c', '#ccf8e0'),
                                   ('ivory', '#4c4430', '#cfc098', '#fffae6'), ('forest', '#06200f', '#1f6a40', '#84c89c')):
    mat(_name, 'metal', ramp(_dark, _mid, _light))
    mat(_name + '_plate', 'plate', ramp(_dark, _mid, _light), panel=6)
mat('petals', 'cobble', ramp('#7a1c4c', '#e0609c', '#ffd0e4'), cell=2)
mat('dye', 'skin', ramp('#7a1c5c', '#e858b4', '#ffc0ea'), cell=2)
mat('sand', 'skin', ramp('#8a7440', '#d8c48a', '#fff2c8'), cell=2)
mat('silicon', 'metal', ramp('#1a1e26', '#5a6478', '#c8d2e6'))
mat('blade', 'metal', ramp('#4a5058', '#b4bcc4', '#ffffff'))
mat('split_on', 'energy', ramp('#0a5a70', '#40d8f0', '#e8ffff'), glow=13, cycles=1.0)
mat('ore_on', 'crystal', ramp('#2c8a5c', '#a0ffd0', '#ffffff'), glow=12)
mat('weld', 'energy', ramp('#3a70c8', '#b8e0ff', '#ffffff'), glow=15, cycles=1.0)
mat('board', 'plate', ramp('#0c2a14', '#2c7a3c', '#80c880'), panel=4)
mat('arrow_on', 'energy', ramp('#1c7a34', '#6cf07c', '#e8ffe0'), glow=10, cycles=1.0)
mat('obsidian', 'skin', ramp('#05040a', '#140f20', '#2e2440'), cell=2)
mat('runes', 'rune', ramp('#05040a', '#181226', '#342a48'), energy=ramp('#1a1408', '#4a3a18', '#7a6430'))
mat('runes_on', 'rune', ramp('#05040a', '#181226', '#342a48'), energy=ramp('#3a2a00', '#ffc838', '#fffbe0'), glow=6)
mat('gold_trim', 'trim', ramp('#3a2600', '#d4a020', '#fff0a0'))
mat('stab_off', 'skin', ramp('#3a3222', '#7c7050', '#b8ac84'), cell=2)
mat('stab_on', 'crystal', ramp('#8a6400', '#ffd860', '#ffffff'), glow=14)
mat('stab_ring', 'energy', ramp('#7a5200', '#ffc838', '#fffbe0'), glow=14, cycles=1.0)

# Las de la 4D-1
for _name, _dark, _mid, _light in (('indigo', '#14103c', '#5648d0', '#b8b0ff'), ('petrol', '#04242a', '#1c6a78', '#84ccd8'),
                                   ('maroon', '#2c060c', '#8a2636', '#e08c98'), ('pink', '#48103a', '#d85cb0', '#ffc4ec'),
                                   ('lime', '#26340a', '#94c42c', '#e8ffa0'), ('umber', '#241406', '#7c5630', '#ccA070')):
    mat(_name, 'metal', ramp(_dark, _mid, _light))
    mat(_name + '_plate', 'plate', ramp(_dark, _mid, _light), panel=6)
mat('planks', 'wood', ramp('#4a2c10', '#b07c44', '#ecc48c'))
mat('page', 'flat', ramp('#a89468', '#ece0bc', '#fffdf0'), tone=5)
mat('leather', 'skin', ramp('#3a0c10', '#982c34', '#e08078'), cell=2)
mat('leather_blue', 'skin', ramp('#0c1a48', '#3458b0', '#98b8f4'), cell=2)
mat('xp_off', 'liquid', ramp('#16300a', '#3c6a1c', '#80a850'), still=True)
mat('xp_on', 'liquid', ramp('#2c7a08', '#7efc20', '#f0ffc8'), glow=10, animate=True)
mat('glyph', 'rune', ramp('#0c0820', '#1c1640', '#342c68'), energy=ramp('#1c1840', '#3a3478', '#5c54a4'))
mat('glyph_on', 'rune', ramp('#0c0820', '#1c1640', '#342c68'), energy=ramp('#3a28b0', '#a090ff', '#ffffff'), glow=9)
mat('grit', 'skin', ramp('#4c4844', '#9a948c', '#d8d2c8'), cell=2)
mat('soil', 'cobble', ramp('#2c1a0c', '#7a5230', '#b48858'), cell=2)
mat('turf', 'skin', ramp('#1c3c0c', '#5c9a34', '#a8dc70'), cell=2)
mat('brew_red', 'liquid', ramp('#5c0c1c', '#e03454', '#ffc0c8'), glow=7, animate=True)
mat('brew_blue', 'liquid', ramp('#0c2c6c', '#3c8cf0', '#d0ecff'), glow=7, animate=True)
mat('brew_green', 'liquid', ramp('#0c4c1c', '#3cd064', '#d0ffd8'), glow=7, animate=True)

# Las de la 4D-2
for _name, _dark, _mid, _light in (('rust', '#32100a', '#b8542a', '#ffb48c'), ('sky', '#10244c', '#6096dc', '#d4e8ff'),
                                   ('plum', '#2a0c28', '#7c3c70', '#e0a4d4'), ('aqua', '#063434', '#38bcb8', '#c0fff8'),
                                   ('sun', '#4c3408', '#f0bc50', '#fff4c4'), ('neon', '#123408', '#5cc83c', '#dcffc4'),
                                   ('hay', '#4a380c', '#d4b454', '#fff0b4'), ('signal', '#340408', '#d42c30', '#ffa8a0')):
    mat(_name, 'metal', ramp(_dark, _mid, _light))
    mat(_name + '_plate', 'plate', ramp(_dark, _mid, _light), panel=6)
mat('straw', 'wood', ramp('#7a5a14', '#dcb648', '#fff0a8'))
mat('lens_off', 'gem', ramp('#1c0404', '#641414', '#b04444'))
mat('lens_on', 'gem', ramp('#8a0000', '#ff3424', '#ffe4c8'), pulse=True, glow=14)

# ================================================================ piezas comunes


def collar(name, c, half, t, y0, y1, m):
    """Marco cuadrado hueco, visto desde arriba: medio lado `half` y pared de `t`."""
    (x, z), i = c, half - t
    return [Part(name, (x - half, y0, z - half), (x + half, y1, z - i), m),
            Part(name, (x - half, y0, z + i), (x + half, y1, z + half), m),
            Part(name, (x - half, y0, z - i), (x - i, y1, z + i), m, hide=('north', 'south')),
            Part(name, (x + i, y0, z - i), (x + half, y1, z + i), m, hide=('north', 'south'))]


def frame(name, u0, v0, u1, v1, w, d, m):
    """Marco en relieve por fuera del rectángulo."""
    cu, cv = (u0 + u1) / 2.0, (v0 + v1) / 2.0
    return [rel(name, cu, v1 + w / 2, u1 - u0 + 2 * w, w, d, m), rel(name, cu, v0 - w / 2, u1 - u0 + 2 * w, w, d, m),
            rel(name, u0 - w / 2, cv, w, v1 - v0, d, m), rel(name, u1 + w / 2, cv, w, v1 - v0, d, m)]


def slab(name, x, y0, z, sx, h, sz, m):
    """Caja apoyada en y0."""
    return box(name, (x, y0 + h / 2.0, z), (sx, h, sz), m)


def rod(name, x, z, y0, y1, r, m):
    return tube(name, (x, (y0 + y1) / 2.0, z), y1 - y0, r, m, axis='y')


def lamp(u, v, on):
    """Piloto: en las máquinas sin fuego dice de lejos si están en marcha."""
    return [rel('lamp_rim', u, v, 2.2, 1.6, 1.0, 'brass'), rel('lamp', u, v, 1.2, 1.0, 1.04, 'bulb_amber' if on else 'bulb_off')]


def glazed(u0, v0, u1, v1, m, w=0.8):
    """Ventana con marco y vidrio; el canto del vidrio, casi opaco, queda bajo el marco. Las estrechas van sin él."""
    e, out = w / 2.0, frame('bezel', u0, v0, u1, v1, w, 0.95, m)
    if u1 - u0 < 5:
        return out
    return out + [
        Part('pane', (u0 - e, v0 - e, 16), (u1 + e, v1 + e, 16.65), 'glass', hide=[f for f in FACE_KEYS if f != 'south'])]


CORNERS = [(x, z) for x in (0, 1) for z in (0, 1)]

# ================================================================ máquinas


def furnace_electric(on):
    """Horno eléctrico: ladrillo con aristas de cobre, resistencias a la vista, cúpula y aisladores de porcelana."""
    heat, oven = ('element_on', 'oven_on') if on else ('element', 'oven')
    face = ('brick', [(4, 4, 12, 11, oven)])
    body = shell('copper', {**sides(face), 'up': 'brick', 'down': 'brick_dark'})

    def front():
        out = frame('door', 4, 4, 12, 11, 0.9, 0.9, 'copper')
        out += [rel('element', 8, v, 8, 1.1, 0.6, heat) for v in (5.3, 7.5, 9.7)]
        out += [rel('holder', u, 7.5, 0.7, 7, 0.75, 'porcelain') for u in (6.0, 10.0)]
        out += bolts([(3.55, 3.55), (12.45, 3.55), (3.55, 11.45), (12.45, 11.45)], d=1.0, s=0.6)
        for u in (5.2, 10.8):
            out += [rel('insulator', u, 13.0, 2.0, 1.4, 0.7, 'porcelain'), rel('terminal', u, 13.0, 0.9, 0.9, 1.0, 'copper')]
        return out

    parts = around(ALL, front) + corners('foot', 0.4, 2.3, 0.1, 2.2, 'iron')
    parts += [slab('dome', 8, 16, 8, 11, 2.6, 11, 'brick'), slab('dome', 8, 18.6, 8, 8.6, 2.2, 8.6, 'brick'),
              slab('dome_band', 8, 18.2, 8, 11.5, 0.8, 11.5, 'copper'), slab('dome_band', 8, 20.4, 8, 9.1, 0.7, 9.1, 'copper'),
              slab('dome', 8, 21.1, 8, 5.6, 1.4, 5.6, 'brick')]
    parts += collar('vent', (8, 8), 3.1, 0.9, 22.5, 23.9, 'copper')
    parts += [slab('vent_fire', 8, 22.5, 8, 4.4, 0.4, 4.4, heat)]
    for s in ALL:  # mirillas de la cúpula
        parts += on_side(s, [box('peep', (8, 19.55, 12.35), (3.4, 1.1, 0.3), oven, hide=('north',)),
                             box('peep_rim', (8, 19.55, 12.3), (4.4, 1.7, 0.2), 'iron', hide=('north',))])
    for i, k in CORNERS:
        x, z = 1.5 + 13 * i, 1.5 + 13 * k
        parts += [slab('post', x, 16, z, 1.0, 5.6, 1.0, 'copper'), slab('post_cap', x, 21.4, z, 1.5, 1.0, 1.5, 'copper')]
        parts += [slab('shed', x, 16.4 + 1.6 * n, z, 2.4, 0.9, 2.4, 'porcelain') for n in range(3)]
    return body, parts


def crusher(on):
    """Trituradora: tolva de chapa verde y dos rodillos dentados, en la tolva y en cada lado."""
    a, b = ('teeth_fwd', 'teeth_back') if on else ('teeth', 'teeth')
    face = ('steel_plate', [(3, 3, 13, 13, 'dark')])
    body = shell('black_steel', {**sides(face), 'up': ('steel_plate', [(4, 4, 12, 12, 'dark')]), 'down': 'black_plate'})

    def rollers():
        out = frame('bezel', 3, 3, 13, 13, 0.9, 0.95, 'green')
        for v, m in ((10.4, a), (5.6, b)):
            out += [rel('roller', 8, v, 8.4, 4.2, 0.45, m), rel('roller', 8, v, 8.2, 3.0, 0.75, m),
                    rel('roller', 8, v, 8.0, 1.6, 0.98, m)]
            out += [rel('bearing', u, v, 0.8, 2.4, 0.85, 'brass') for u in (3.4, 12.6)]
        return out + lamp(8, 13.5, on) + bolts([(2.55, 2.55), (13.45, 2.55), (2.55, 13.45), (13.45, 13.45)], d=1.03, s=0.6)

    parts = around(ALL, rollers)
    # Tolva: tres tramos que se abren hacia arriba y el borde
    for n, (half, y0, y1) in enumerate(((5.4, 16, 18), (6.3, 18, 20.2), (7.2, 20.2, 22.4))):
        parts += collar('hopper', (8, 8), half, 1.2, y0, y1, 'green_plate')
    parts += collar('hopper_rim', (8, 8), 7.8, 1.9, 22.4, 23.4, 'brass')
    for i, k in CORNERS:
        parts += [slab('strut', 2.0 + 12 * i, 16, 2.0 + 12 * k, 1.0, 4.0, 1.0, 'black_steel')]
    for z, m in ((6.0, a), (10.0, b)):
        parts += tube('drum', (8, 16.7, z), 8.4, 1.9, m, axis='x')
    if on:  # piedra cayendo a los rodillos
        parts += [box('rock', (5.6, 18.9, 8.0), (2.6, 2.2, 2.4), 'rubble', r=(0, 22.5, 0)),
                  box('rock', (9.7, 19.1, 6.2), (2.8, 2.4, 2.6), 'rubble', r=(0, -22.5, 0)),
                  box('rock', (9.4, 18.8, 10.2), (2.2, 2.0, 2.2), 'rubble', r=(0, 45, 0)),
                  box('rock', (7.4, 20.8, 8.6), (2.4, 1.8, 2.2), 'rubble', r=(22.5, 0, 0))]
    return body, parts


def alloy_smelter(on):
    """Fundidora: tres bocas que vierten en un crisol, sobre un cuerpo de ladrillo refractario."""
    melts = ('melt_copper', 'melt_gold', 'melt_silver') if on else ('slag',) * 3
    pool = 'melt_gold' if on else 'slag'
    body = shell('black_steel', {**sides('brick_dark'), 'up': 'brick_dark', 'down': 'black_plate'})

    def front():
        out = []
        for u, m in zip((3.9, 8.0, 12.1), melts):  # las tres bocas y su caño
            out += unstick(octo('mouth_rim', u, 12.0, 3.4, 0.6, 'brass')) + [rel('mouth', u, 12.0, 1.8, 1.8, 0.85, m)]
            out += [rel('spout', u, 9.4, 1.2, 1.9, 0.5, 'copper')]
        # Crisol en escalones, con el metal a ras del labio y el chorro
        out += [rel('lip', 8, 8.0, 11.6, 1.0, 0.95, 'iron'), rel('pool', 8, 8.65, 10.4, 0.5, 0.7, pool),
                rel('crucible', 8, 6.5, 10.4, 2.0, 0.8, 'iron'), rel('crucible', 8, 4.8, 8.8, 1.6, 0.7, 'iron'),
                rel('crucible', 8, 3.5, 6.6, 1.2, 0.6, 'iron'), rel('gate', 8, 5.6, 2.8, 2.8, 0.95, 'brass'),
                rel('gate_melt', 8, 5.6, 1.4, 1.4, 1.02, pool)]
        return out + bolts([(4.2, 6.5), (11.8, 6.5)], d=1.0, s=0.7)

    parts = around(ALL, front) + corners('armor', 0.5, 2.3, 0.1, 2.6, 'black_steel')
    parts += [slab('plinth', 8, 16, 8, 14.6, 1.0, 14.6, 'brick_dark')]
    for (x, z), h, m in zip(((4.5, 4.5), (11.5, 4.5), (8.0, 11.4)), (4.6, 6.0, 7.4), melts):
        y = 17 + h
        parts += collar('stack', (x, z), 2.7, 0.8, 17, y, 'iron') + collar('stack_lip', (x, z), 3.2, 1.2, y, y + 1.0, 'brass')
        parts += collar('stack_band', (x, z), 2.95, 0.4, 18.2, 19.0, 'copper')
        parts += [slab('melt', x, 17, z, 3.8, h + 0.2, 3.8, m)]
    return body, parts


def compactor(on):
    """Compactadora: cuatro pistones en las esquinas bajan un yugo sobre el bloque del centro."""
    stone = 'dense' if on else 'rubble'
    face = ('black_plate', [(3, 3, 13, 13, 'dark')])
    body = shell('brass_trim', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        s = 4.0 if on else 4.8  # lado del bloque
        reach = (s / 2 + 0.5) if on else s / 2 + 1.5  # del centro a la mitad de la cabeza del pistón
        out = [rel('block', 8, 8, s, s, 0.5, stone)]
        for side in range(4):
            horiz, sign = side % 2 == 0, 1 if side < 2 else -1

            def at(name, dist, along, across, d, m):
                u, v = (8 + sign * dist, 8) if horiz else (8, 8 + sign * dist)
                return rel(name, u, v, *((along, across) if horiz else (across, along)), d, m)
            out += [at('cylinder', 5.4, 1.6, 3.4, 0.95, 'blue'), at('rod', (reach + 4.6) / 2, 4.6 - reach, 1.2, 0.55, 'rivet'),
                    at('head', reach, 1.0, 3.8, 0.8, 'steel')]
        return out + [rel('corner', u, v, 2.0, 2.0, 0.6, 'hazard') for u in (3.6, 12.4) for v in (3.6, 12.4)] + lamp(8, 14.6, on)

    parts = around(ALL, front)
    top = 20.4 if on else 23.6  # cara de abajo del yugo
    parts += [slab('bed', 8, 16, 8, 8.6, 0.8, 8.6, 'steel'),
              slab('block', 8, 16.8, 8, 6.6, 2.4, 6.6, stone) if on else slab('block', 8, 16.8, 8, 5.6, 4.0, 5.6, stone),
              slab('ram', 8, 19.2 if on else 22.2, 8, 7.2, 1.2 if on else 1.4, 7.2, 'steel')]
    for i, k in CORNERS:
        x, z = 2.6 + 10.8 * i, 2.6 + 10.8 * k
        parts += [slab('flange', x, 16, z, 3.8, 0.7, 3.8, 'brass')] + rod('cylinder', x, z, 16.7, 19.6, 1.5, 'blue')
        parts += [slab('gland', x, 19.6, z, 2.6, 0.5, 2.6, 'brass')] + rod('rod', x, z, 20.1, top + 0.1, 0.8, 'rivet')
        parts += [slab('nut', x, top + 1.9, z, 2.0, 0.7, 2.0, 'brass')]
    parts += [slab('yoke', 8, top, 8, 15.2, 1.9, 15.2, 'hazard'), slab('yoke_plate', 8, top + 1.9, 8, 7.6, 0.6, 7.6, 'blue')]
    return body, parts


def press_industrial(on):
    """Prensa industrial: columna con brazo, husillo, plancha ancha y un volante vertical al costado."""
    billet = 'billet_on' if on else 'billet_off'
    face = ('riveted', [(3, 3, 13, 13, 'dark')])
    body = shell('steel', {**sides(face), 'up': 'steel_plate', 'down': 'black_plate'})

    def front():
        v = 5.9 if on else 7.6  # plancha
        out = [rel('guide', u, 8, 1.0, 10, 0.5, 'rivet') for u in (3.9, 12.1)]
        out += [rel('screw', 8, (v + 12.6) / 2, 1.4, 12.6 - v, 0.4, 'rivet'), rel('platen', 8, v, 9.8, 1.5, 0.98, 'violet'),
                rel('anvil', 8, 3.5, 7.6, 0.8, 0.8, 'steel'), rel('billet', 8, 4.5, 5.6, 1.4, 0.7, billet)]
        return out + pinion(8, 11.0, 2.4, 0.55, 'brass', 'steel')

    parts = around(ALL, front) + corners('armor', 0.6, 2.3, 0.1, 2.6, 'black_steel') + corners('armor', 0.6, 2.3, 13.4, 16.3, 'black_steel')
    y = 18.4 if on else 20.6  # cara de abajo de la plancha
    parts += [slab('bed', 7.2, 16, 6.2, 11.6, 0.9, 9.6, 'black_steel'), slab('anvil', 7.2, 16.9, 5.4, 7.0, 0.7, 5.4, 'steel'),
              slab('billet', 7.2, 17.6, 5.4, 5.0, 0.8, 3.6, billet)]
    parts += [slab('column', 7.2, 16, 13.2, 6.6, 9.4, 4.2, 'violet_plate'), slab('column_foot', 7.2, 16, 13.0, 8.4, 1.6, 5.4, 'violet'),
              slab('arm', 7.2, 22.8, 7.0, 5.0, 2.8, 12.0, 'violet_plate'), slab('arm_cap', 7.2, 25.4, 7.2, 5.6, 0.7, 12.8, 'brass')]
    parts += rod('screw', 7.2, 5.4, y + 1.2, 22.9, 1.0, 'rivet')
    parts += [slab('screw_nut', 7.2, 22.0, 5.4, 3.4, 0.9, 3.4, 'brass'), slab('platen', 7.2, y, 5.4, 9.8, 1.2, 8.0, 'steel'),
              slab('platen_band', 7.2, y + 0.35, 5.4, 10.4, 0.5, 8.6, 'brass')]
    wheel = unstick(cog_z((13.0, 20.9, 11.0), 4.3, 1.2, 'brass', hub='steel'), back=True)
    if on:
        rotate_parts(wheel, rot(z=18), (13.0, 20.9, 11.0))
    parts += rotate_parts(wheel, rot(y=90), (13.0, 20.9, 11.0))
    parts += [box('axle', (11.6, 20.9, 11.0), (3.6, 1.3, 1.3), 'rivet')]
    return body, parts


def ore_washer(on):
    """Lavadora: cuba abierta de chapa verde azulada con un tambor perforado que gira medio hundido en el agua."""
    water, drum = ('water_on', 'sieve_on') if on else ('water_off', 'sieve')
    face = ('teal_plate', [(3, 4, 13, 11, water)])
    body = shell('teal', {**sides(face), 'up': 'teal_plate', 'down': 'black_plate'})

    def front():
        out = glazed(3, 4, 13, 11, 'brass')
        out += [rel('drum', 8, 7.1, 8.0, 3.6, 0.25, drum), rel('drum', 8, 7.1, 7.8, 2.2, 0.45, drum)]
        out += [rel('drum_cap', u, 7.1, 0.9, 4.2, 0.55, 'copper') for u in (4.3, 11.7)]
        return out + lamp(8, 13.6, on) + bolts([(2.6, 3.6), (13.4, 3.6), (2.6, 11.4), (13.4, 11.4)], d=1.03, s=0.6)

    parts = around(ALL, front) + corners('foot', 0.4, 2.3, 0.1, 2.2, 'iron')
    parts += collar('tub', (8, 8), 7.2, 1.2, 16, 20.0, 'teal_plate') + collar('tub_rim', (8, 8), 7.8, 1.9, 20.0, 21.0, 'brass')
    parts += [slab('bath', 8, 16, 8, 12, 3.4, 12, water)] + tube('drum', (8, 20.2, 8), 8.4, 2.6, drum, axis='x')
    parts += [box('drum_end', (x, 20.2, 8), (0.9, 4.4, 4.4), 'copper') for x in (3.7, 12.3)]
    parts += [box('axle', (8, 20.2, 8), (13.4, 1.2, 1.2), 'rivet')]
    parts += [slab('bearing', x, 21.0, 8, 1.8, 1.2, 3.0, 'iron') for x in (1.2, 14.8)]
    # Caño que riega el tambor
    parts += [slab('riser', 13.6, 21.0, 13.6, 1.5, 4.0, 1.5, 'copper'), box('spout', (10.6, 24.6, 13.6), (7.4, 1.2, 1.2), 'copper'),
              box('spout', (7.4, 24.65, 11.6), (1.3, 1.2, 5.0), 'copper'), slab('nozzle', 7.4, 23.5, 9.0, 1.8, 1.0, 1.8, 'brass')]
    if on:
        parts += [box('rock', (5.2, 19.5, 3.4), (1.8, 1.6, 1.6), 'rubble', r=(0, 22.5, 0)),
                  box('rock', (10.4, 19.4, 12.4), (2.0, 1.6, 1.6), 'rubble', r=(0, -22.5, 0)),
                  box('rock', (10.8, 19.5, 3.6), (1.4, 1.4, 1.4), 'cobble', r=(0, 45, 0))]
    return body, parts


def purifier(on):
    """Purificadora: chapa blanca, tres columnas de vidrio por lado y una torre de filtros con su cúpula."""
    water, gem = ('distilled_on', 'aether_gem') if on else ('empty', 'bulb_off')
    face = ('white_plate', [(u - 1, 4, u + 1, 12, 'dark') for u in (4, 8, 12)])
    body = shell('white', {**sides(face), 'up': 'white_plate', 'down': 'iron_plate'})

    def front():
        out = []
        for u in (4, 8, 12):
            out += [rel('tube', u, 8, 1.9, 8.2, 0.6, water)]
            out += [rel('cap', u, v, 3.0, 1.0, 0.95, 'polished') for v in (3.4, 12.6)]
            out += [rel('band', u, 8, 2.7, 0.6, 0.85, 'polished')]
        return out + [rel('manifold', 8, v, 11.4, 1.0, 0.7, 'blue') for v in (14.4, 1.8)]

    parts = around(ALL, front) + corners('corner', 0.4, 1.8, 0.1, 2.0, 'polished')
    parts += [slab('plinth', 8, 16, 8, 14, 0.8, 14, 'white'), slab('core', 8, 16.8, 8, 4.6, 6.6, 4.6, water),
              box('cup', (8, 20.1, 8), (6.2, 6.6, 6.2), 'glass', hide=('up', 'down'))]
    parts += collar('cup_foot', (8, 8), 3.7, 1.0, 16.8, 17.8, 'polished')
    parts += [slab('crown', 8, 23.4, 8, 7.4, 1.0, 7.4, 'polished'), slab('crown', 8, 24.4, 8, 5.0, 0.8, 5.0, 'white'),
              slab('gem', 8, 25.2, 8, 2.4, 1.0, 2.4, gem)]
    for i, k in CORNERS:
        x, z = 2.8 + 10.4 * i, 2.8 + 10.4 * k
        parts += rod('filter', x, z, 16.8, 21.4, 1.7, 'white') + [slab('filter_band', x, 18.2, z, 3.6, 1.0, 3.6, 'blue'),
                                                                 slab('filter_cap', x, 21.4, z, 2.4, 0.7, 2.4, 'polished')]
    return body, parts


def distiller(on):
    """Destilador: armario de roble con hogar y serpentín; arriba, alambique de cobre y cuello hasta el condensador."""
    heat, drop = ('element_on', 'distilled_on') if on else ('element', 'empty')
    face = ('oak', [(4, 3, 12, 8, 'oven_on' if on else 'oven')])
    body = shell('iron', {**sides(face), 'up': 'oak_dark', 'down': 'oak_dark'})

    def front():
        out = frame('door', 4, 3, 12, 8, 0.8, 0.9, 'iron')
        out += [rel('coil', 8, v, 8, 1.0, 0.55, heat) for v in (4.2, 6.6)]
        out += unstick(octo('gauge_rim', 8, 11.6, 4.0, 0.6, 'brass'))
        out += [rel('gauge', 8, 11.6, 2.6, 2.6, 0.8, 'cream_lit' if on else 'cream'),
                rel('needle', 8.4 if on else 7.6, 11.9, 0.4, 1.6, 0.9, 'needle', a=-30 if on else 40)]
        out += [rel('pipe', u, 11.6, 1.1, 4.2, 0.6, 'copper') for u in (3.8, 12.2)]
        return out + [rel('clamp', u, v, 1.9, 0.7, 0.8, 'brass') for u in (3.8, 12.2) for v in (10.0, 13.2)]

    parts = around(ALL, front) + corners('foot', 0.4, 2.2, 0.1, 2.0, 'iron')
    # Caldera en escalones, cuello de cisne y condensador de vidrio con el serpentín
    x, z = 5.6, 8
    parts += [slab('ring', x, 16, z, 9.6, 0.8, 9.6, 'brass'), slab('pot', x, 16.8, z, 9.0, 3.2, 7.0, 'copper'),
              slab('pot', x, 16.8, z, 7.0, 3.2, 9.0, 'copper'), slab('pot', x, 20.0, z, 7.4, 1.6, 7.4, 'copper'),
              slab('pot_band', x, 19.5, z, 9.3, 0.6, 9.3, 'brass'), slab('head', x, 21.6, z, 4.6, 2.6, 4.6, 'copper'),
              slab('head', x, 24.2, z, 3.0, 1.2, 3.0, 'copper')]
    parts += [box('neck', (9.4, 24.65, z), (5.0, 1.3, 1.5), 'copper'), box('neck', (12.6, 24.2, z), (1.8, 2.4, 1.8), 'copper')]
    parts += [slab('cond_foot', 12.7, 16, z, 5.0, 1.0, 5.0, 'brass'), slab('cond_cap', 12.7, 22.4, z, 5.0, 0.8, 5.0, 'brass'),
              slab('cond', 12.7, 17, z, 2.2, 5.4, 2.2, drop), box('cond_glass', (12.7, 19.7, z), (4.0, 5.4, 4.0), 'glass', hide=('up', 'down'))]
    for y in (18.0, 20.2):
        parts += collar('cond_coil', (12.7, 8), 1.6, 0.4, y, y + 0.6, 'copper')
    return body, parts


def extruder(on):
    """Extrusora: agua y lava a cada lado de la boca, que empuja piedra; arriba, los dos depósitos y el pistón."""
    water, lava = ('water_on', 'lava_on') if on else ('water_off', 'lava_off')
    face = ('black_plate', [(2, 4, 5, 12, water), (11, 4, 14, 12, lava), (6, 6, 10, 10, 'dark')])
    body = shell('red', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        out = glazed(2.6, 4, 4.6, 12, 'steel', 0.5) + glazed(11.4, 4, 13.4, 12, 'steel', 0.5)
        out += frame('die', 6, 6, 10, 10, 0.9, 0.8, 'brass') + [rel('stone', 8, 8, 4, 4, 0.98 if on else 0.3, 'cobble')]
        return out + lamp(8, 13.4, on) + [rel('chute', 8, 2.8, 6.0, 1.4, 0.8, 'red')]

    parts = around(ALL, front) + corners('armor', 0.5, 2.3, 0.1, 2.4, 'black_steel')
    for x, m in ((4.0, water), (12.0, lava)):
        parts += [Part('vat', (a, 16, 1.0), (a + 1.0, 20.8, 15.0), 'red_plate') for a in (x - 3.6, x + 2.6)]
        parts += [Part('vat', (x - 2.6, 16, b), (x + 2.6, 20.8, b + 1.0), 'red_plate') for b in (1.0, 14.0)]
        parts += [slab('fluid', x, 16, 8, 5.2, 3.8, 12, m)]
        parts += [Part('lip', (x - 3.8, 20.8, b), (x + 3.8, 21.5, b + 1.4), 'steel') for b in (0.8, 13.8)]
    top = 22.0 if on else 24.4  # la cabeza del pistón
    parts += [slab('press', 8, 16, 8, 3.8, 5.4, 6.4, 'steel'), slab('press_cap', 8, 21.4, 8, 4.6, 0.6, 7.2, 'brass')]
    parts += rod('ram', 8, 8, 21.9, top, 1.0, 'rivet') if top > 22.4 else []
    parts += [slab('head', 8, top, 8, 5.0, 1.4, 5.0, 'red')]
    return body, parts


def liquefier(on):
    """Licuadora: caldero amarillo con batidor de aspas; en cada lado, el crisol entre dos bobinas."""
    melt, coil = ('melt_gold', 'element_on') if on else ('slag', 'element')
    face = ('black_plate', [(4, 4, 12, 10, 'oven_on' if on else 'oven')])
    body = shell('yellow', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        out = frame('door', 4, 4, 12, 10, 0.9, 0.95, 'yellow')
        out += [rel('pot', 8, 6.4, 4.4, 3.4, 0.7, 'iron'), rel('pot_lip', 8, 8.3, 5.2, 0.7, 0.85, 'iron'),
                rel('pot_melt', 8, 8.95, 4.2, 0.6, 0.6, melt), rel('pot_foot', 8, 4.4, 3.0, 0.8, 0.55, 'iron')]
        for u in (4.75, 11.25):
            out += [rel('coil', u, v, 1.3, 0.9, 0.7, coil) for v in (4.8, 6.3, 7.8, 9.3)]
        out += [rel('stripe', 8, 12.9, 9.6, 1.9, 0.5, 'hazard')]
        return out + bolts([(3.55, 3.55), (12.45, 3.55), (3.55, 10.45), (12.45, 10.45)], d=1.0, s=0.6) + lamp(8, 12.9, on)

    parts = around(ALL, front) + corners('foot', 0.5, 2.3, 0.1, 2.2, 'black_steel')
    # Caldero: dos cajas cruzadas y una tercera, más baja, en las esquinas
    parts += [slab('seat', 8, 16, 8, 13.6, 0.8, 13.6, 'black_steel'), slab('kettle', 8, 16.8, 8, 13.0, 3.6, 9.0, 'yellow_plate'),
              slab('kettle', 8, 16.8, 8, 9.0, 3.6, 13.0, 'yellow_plate'), slab('kettle', 8, 16.8, 8, 11.4, 3.5, 11.4, 'yellow_plate')]
    parts += collar('kettle_rim', (8, 8), 6.4, 1.4, 20.4, 21.6, 'iron') + [slab('melt', 8, 20.4, 8, 10.0, 0.6, 10.0, melt)]
    parts += [slab('post', x, 21.6, 8, 1.4, 2.7, 2.6, 'black_steel') for x in (2.3, 13.7)]
    parts += [box('bridge', (8, 24.9, 8), (13.4, 1.2, 3.0), 'yellow'), slab('motor', 8, 25.5, 8, 4.2, 0.9, 4.2, 'iron')]
    parts += rod('shaft', 8, 8, 20.8, 24.4, 0.7, 'rivet')
    a = 45 if on else 0
    return body, parts + [box('paddle', (8, 21.5, 8), (7.4, 1.0, 0.9), 'steel', r=(0, a, 0)),
                          box('paddle', (8, 21.4, 8), (0.9, 1.0, 7.4), 'steel', r=(0, a, 0))]


def solidifier(on):
    """Solidificadora: moldes a la vista, carámbanos y un ventilador entre bloques de hielo."""
    face = ('frost_plate', [(3, 4, 13, 12, 'dark')])
    body = shell('frost', {**sides(face), 'up': 'steel_plate', 'down': 'iron_plate'})

    def front():
        out = frame('tray', 3, 4, 13, 12, 0.9, 0.9, 'steel')
        for n, (u, v) in enumerate(((5.5, 10.0), (10.5, 10.0), (5.5, 6.0), (10.5, 6.0))):  # moldes: dos llenos y dos ya fríos
            out += [rel('mold', u, v, 4.2, 2.8, 0.5, 'iron'), rel('ingot', u, v, 3.0, 1.6, 0.75, 'dark' if not on else 'billet_off' if n in (1, 2) else 'billet_on')]
        out += [rel('rib', 8, 8, 9.8, 0.7, 0.6, 'blue'), rel('cold', 8, 8, 1.4, 1.4, 0.95, 'aether_gem' if on else 'bulb_off')]
        return out + [rel('icicle', u, 14.0 - h / 2, 0.9, h, 0.96 + 0.01 * k, 'ice') for k, (u, h) in
                      enumerate(((3.4, 2.6), (4.9, 1.6), (6.4, 3.0), (9.2, 1.9), (10.8, 3.2), (12.6, 1.8)))]

    parts = around(ALL, front) + corners('foot', 0.4, 2.2, 0.1, 2.2, 'steel')
    parts += [slab('deck', 8, 16, 8, 14.4, 0.8, 14.4, 'steel')] + collar('shroud', (8, 8), 5.6, 0.9, 16.8, 20.6, 'frost')
    parts += collar('shroud_rim', (8, 8), 6.1, 1.4, 20.6, 21.4, 'steel')
    parts += [slab('pit', 8, 16.8, 8, 9.4, 0.4, 9.4, 'ice' if on else 'dark')]
    # En marcha, las aspas están giradas
    parts += [box('blade', (8, 19.2 + 0.06 * n, 8), (8.6, 0.6, 1.8) if n % 2 else (1.8, 0.6, 8.6), 'blue', r=(0, a, 0))
              for n, a in enumerate((22.5, 22.5, -22.5, -22.5) if on else (0, 0, 45, 45))]
    parts += [slab('hub', 8, 18.4, 8, 2.4, 2.0, 2.4, 'brass')] + rod('hub_post', 8, 8, 17.2, 18.4, 0.7, 'rivet')
    for i, k in CORNERS:
        x, z, h = 1.9 + 12.2 * i, 1.9 + 12.2 * k, (5.4, 3.4, 4.2, 6.2)[2 * i + k]
        parts += [slab('ice_block', x, 16.8, z, 2.9, h, 2.9, 'ice'), slab('ice_block', x, 16.8 + h, z, 1.7, 1.0, 1.7, 'ice')]
    return body, parts


def refinery(on):
    """Refinadora: dos columnas de fraccionado con sus anillos y la antorcha, sobre un nudo de tuberías."""
    crude, fuel = ('crude_on', 'fuel_on') if on else ('crude', 'empty')
    face = ('navy_plate', [(3, 5, 6, 12, crude), (10, 5, 13, 12, fuel)])
    body = shell('black_steel', {**sides(face), 'up': 'navy_plate', 'down': 'black_plate'})

    def front():
        out = glazed(3, 5, 6, 12, 'brass', 0.7) + glazed(10, 5, 13, 12, 'brass', 0.7)
        out += [rel('pipe', 8, 8.5, 1.4, 9.4, 0.6, 'copper'), rel('flange', 8, 4.9, 2.2, 0.8, 0.8, 'brass'),
                rel('flange', 8, 12.1, 2.2, 0.8, 0.8, 'brass')]
        out += unstick(octo('valve', 8, 8.5, 2.2, 0.95, 'red_wire')) + [rel('valve_pin', 8, 8.5, 0.7, 0.7, 1.02, 'brass')]
        out += [rel('main', 8, 2.9, 11.4, 1.3, 0.7, 'copper')] + [rel('clamp', u, 2.9, 0.8, 1.9, 0.95, 'iron') for u in (4.4, 11.6)]
        return out + lamp(8, 14.3, on)

    parts = around(ALL, front) + corners('armor', 0.5, 2.2, 0.1, 2.4, 'navy') + [slab('deck', 8, 16, 8, 14.6, 0.7, 14.6, 'black_steel')]
    for (x, z), rad, top in (((5.2, 5.2), 2.9, 25.0), ((11.4, 10.8), 2.3, 22.6)):
        parts += rod('column', x, z, 16.7, top, rad, 'navy') + [slab('column_cap', x, top, z, 1.5 * rad, 0.9, 1.5 * rad, 'brass')]
        for n in range(int((top - 18) / 2.6) + 1):
            parts += collar('ring', (x, z), rad + 0.45, 0.8, 17.6 + 2.6 * n, 18.2 + 2.6 * n, 'brass')
    parts += [box('link', (9.4, 23.8, 5.2), (4.6, 1.0, 1.0), 'copper'), box('link', (11.4, 23.85, 7.7), (1.1, 1.2, 5.8), 'copper')]
    # Antorcha y tambor de recogida
    parts += rod('flare_stack', 3.2, 12.8, 16.7, 22.2, 0.8, 'iron') + [slab('flare_tip', 3.2, 22.2, 12.8, 2.4, 0.9, 2.4, 'black_steel')]
    if on:
        parts += [slab('flame', 3.2, 23.1, 12.8, 1.8, 1.6, 1.8, 'flare'), slab('flame', 3.2, 24.7, 12.8, 1.0, 1.4, 1.0, 'flare')]
    parts += [slab('drum_foot', 12.6, 16.7, 3.2, 3.4, 1.0, 3.4, 'iron'), slab('drum', 12.6, 17.7, 3.2, 3.8, 2.6, 3.8, 'copper'),
              slab('drum_cap', 12.6, 20.3, 3.2, 2.2, 0.6, 2.2, 'brass')]
    return body, parts


def crystallizer(on):
    """Cristalizadora: urna de vidrio con cristales que crecen sobre la solución, y una ventana igual en cada lado."""
    bath, gem = ('distilled_on', 'crystal_on') if on else ('distilled_off', 'crystal_off')
    face = ('black_plate', [(3, 3, 13, 6, bath), (3, 6, 13, 12, 'dark')])
    body = shell('lilac', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})
    k = 1.0 if on else 0.55  # lo que han crecido

    def front():
        out = glazed(3, 3, 13, 12, 'polished')
        out += [rel('crystal', 8, 5.8 + 2.4 * k, 1.8, 4.8 * k, 0.55, gem), rel('crystal', 5.8, 5.6 + 1.6 * k, 1.4, 3.6 * k, 0.45, gem, a=22.5),
                rel('crystal', 10.2, 5.6 + 1.6 * k, 1.4, 3.6 * k, 0.4, gem, a=-22.5), rel('bed', 8, 5.7, 8.6, 0.9, 0.6, 'cobble')]
        return out + lamp(8, 14.0, on) + bolts([(2.6, 2.6), (13.4, 2.6), (2.6, 12.4), (13.4, 12.4)], d=1.03, s=0.6)

    parts = around(ALL, front) + corners('corner', 0.4, 1.8, 13.6, 16.3, 'polished') + corners('foot', 0.4, 1.8, 0.1, 2.0, 'polished')
    parts += [slab('deck', 8, 16, 8, 13.6, 0.8, 13.6, 'lilac'), slab('bath', 8, 16.8, 8, 10.0, 1.0, 10.0, bath),
              slab('bed', 8, 17.8, 8, 5.4, 0.7, 5.4, 'cobble'), box('urn', (8, 20.6, 8), (10.8, 7.6, 10.8), 'glass', hide=('up', 'down'))]
    parts += collar('urn_foot', (8, 8), 6.2, 1.0, 16.8, 17.6, 'polished') + collar('urn_rim', (8, 8), 6.2, 1.4, 24.0, 24.8, 'polished')
    parts += [slab('urn_post', 2.5 + 11.0 * i, 17.6, 2.5 + 11.0 * j, 1.0, 6.4, 1.0, 'polished') for i, j in CORNERS]
    parts += [box('crystal', (8, 18.2 + 3.2 * k, 8), (2.8, 6.4 * k, 2.8), gem, r=(0, 45, 0)),
              box('crystal_tip', (8, 18.2 + 6.4 * k + 0.4, 8), (1.6, 0.9, 1.6), gem, r=(0, 45, 0)),
              box('shard', (5.9, 18.1 + 2.2 * k, 8.6), (1.7, 4.6 * k, 1.7), gem, r=(0, 0, 22.5)),
              box('shard', (10.1, 18.1 + 2.0 * k, 7.4), (1.7, 4.2 * k, 1.7), gem, r=(0, 0, -22.5)),
              box('shard', (7.4, 18.1 + 1.8 * k, 5.8), (1.5, 3.8 * k, 1.5), gem, r=(-22.5, 0, 0)),
              box('shard', (8.6, 18.1 + 2.1 * k, 10.2), (1.5, 4.4 * k, 1.5), gem, r=(22.5, 0, 0))]
    return body, parts


def pulverizer(on):
    """Pulverizadora: mortero de latón con su mano encima y, en cada lado, dos muelas que sueltan polvo de color."""
    powder = 'dye' if on else 'petals'
    face = ('coral_plate', [(4, 3, 12, 13, 'dark')])
    body = shell('black_steel', {**sides(face), 'up': 'coral_plate', 'down': 'black_plate'})

    def front():
        out = frame('bezel', 4, 3, 12, 13, 0.9, 0.95, 'coral')
        for v, a in ((10.2, 22.5 if on else 0), (6.4, 0 if on else 22.5)):  # las dos muelas
            out += unstick(octo('stone', 8, v, 3.2, 0.7, 'cobble')) + [rel('slot', 8, v, 2.8, 0.6, 0.85, 'dark', a=a + 45),
                                                                     rel('pin', 8, v, 1.0, 1.0, 0.95, 'brass')]
        out += [rel('powder', 8, 3.7, 7.6, 1.3, 0.6, powder), rel('powder', 8, 4.6, 4.2, 0.8, 0.5, powder)]
        return out + lamp(8, 14.6, on) + bolts([(3.55, 2.55), (12.45, 2.55), (3.55, 13.45), (12.45, 13.45)], d=1.03, s=0.6)

    parts = around(ALL, front) + corners('foot', 0.4, 2.3, 0.1, 2.2, 'iron') + [slab('foot_ring', 8, 16, 8, 8.4, 0.9, 8.4, 'brass')]
    for half, y0, y1 in ((4.6, 16.9, 18.4), (5.8, 18.4, 20.2), (6.6, 20.2, 22.0)):
        parts += collar('mortar', (8, 8), half, 1.3, y0, y1, 'coral_plate')
    parts += collar('mortar_rim', (8, 8), 7.1, 1.7, 22.0, 22.9, 'brass')
    parts += [slab('fill', 8, 17.0, 8, 7.0, 1.3, 7.0, powder), slab('fill', 8, 17.8, 8, 8.9, 2.2 if on else 1.5, 8.9, powder)]
    a = -22.5 if on else 22.5  # la mano cambia de lado al moler
    parts += [box('pestle', (8, 22.0, 8), (1.8, 7.0, 1.8), 'oak', r=(0, 0, a)), box('pestle_head', (8 + a / 22.5 * 1.1, 19.9, 8), (3.4, 2.2, 3.4), 'cobble', r=(0, 0, a)),
              box('pestle_cap', (8 - a / 22.5 * 1.35, 25.2, 8), (2.6, 1.0, 2.6), 'brass', r=(0, 0, a))]
    if not on:  # flores enteras, sin moler
        parts += [box('flower', c, (2.0, 1.6, 2.0), m, r=(0, 45, 0)) for c, m in (((4.9, 20.0, 5.2), 'yellow'), ((11.0, 20.0, 11.2), 'petals'), ((5.4, 20.0, 11.0), 'blue'))]
    return body, parts


def decompactor(on):
    """Descompactadora: dos mordazas con tornillo separan el bloque en cuartos."""
    stone, gap = 'dense', 1.9 if on else 0.35  # media separación
    face = ('cyan_plate', [(3, 3, 13, 13, 'dark')])
    body = shell('steel', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        out = frame('bezel', 3, 3, 13, 13, 0.8, 0.9, 'cyan')
        for i in (-1, 1):
            for k in (-1, 1):
                out += [rel('quarter', 8 + i * (gap + 1.3), 8 + k * (gap + 1.3), 2.6, 2.6, 0.7, stone)]
            out += [rel('pull', 8 + i * 4.4, 8, 0.8, 3.6 + 2 * gap, 0.5, 'hazard'), rel('pull', 8, 8 + i * 4.4, 3.6 + 2 * gap, 0.8, 0.45, 'hazard')]
        out += [rel('core', 8, 8, 1.6, 9.0, 0.3, 'split_on'), rel('core', 8, 8, 9.0, 1.6, 0.35, 'split_on')] if on else []
        return out + lamp(8, 14.5, on)

    parts = around(ALL, front) + corners('armor', 0.5, 2.3, 0.1, 2.6, 'black_steel') + corners('armor', 0.5, 2.3, 13.4, 16.3, 'black_steel')
    parts += [slab('bed', 8, 16, 8, 14.6, 0.8, 9.6, 'steel')] + [slab('rail', 8, 16.8, z, 14.6, 0.7, 1.0, 'rivet') for z in (4.4, 11.6)]
    for i in (-1, 1):
        x = 8 + i * (3.0 + gap)
        parts += [slab('half', 8 + i * (gap + 1.45), 17.0, 8, 2.9, 5.2, 5.8, stone), slab('jaw', x + i * 0.9, 16.9, 8, 1.8, 6.0, 7.0, 'cyan_plate'),
                  slab('jaw_top', x + i * 0.9, 22.9, 8, 2.4, 0.8, 7.6, 'hazard'), slab('post', 8 + i * 7.2, 16.8, 8, 1.4, 6.6, 6.0, 'black_steel'),
                  slab('post_cap', 8 + i * 7.1, 23.4, 8, 1.8, 0.7, 6.6, 'brass')]
        reach = 6.5 - (3.0 + gap + 1.8)  # del poste a la mordaza
        if not on:  # abierta del todo, la mordaza toca el poste
            parts += [box('screw', (8 + i * (6.5 - reach / 2), 20.0, 8), (reach + 0.4, 1.5, 1.5), 'rivet')]
    parts += [slab('glow', 8, 17.0, 8, 2 * gap, 4.4, 4.6, 'split_on')] if on else []
    return body, parts


def cutter(on):
    """Cortadora: disco dentado que asoma por la mesa y una guía; en cada lado, una sierra tras su reja."""
    face = ('black_plate', [(3, 4, 13, 12, 'dark')])
    body = shell('tan', {**sides(face), 'up': 'steel_plate', 'down': 'black_plate'})

    def front():
        out = frame('bezel', 3, 4, 13, 12, 0.9, 0.95, 'tan')
        out += pinion(8, 8, 3.3, 0.4, 'blade', 'brass')
        out += [rel('grille', 8, v, 10, 0.5, 0.9, 'steel') for v in (5.7, 10.3)]
        return out + lamp(8, 13.9, on) + [rel('tray', 8, 2.2, 8.4, 1.0, 0.8, 'tan')] + bolts([(2.55, 3.55), (13.45, 3.55), (2.55, 12.45), (13.45, 12.45)], d=1.0, s=0.6)

    parts = around(ALL, front) + corners('foot', 0.5, 2.3, 0.1, 2.2, 'black_steel')
    parts += [slab('table', 8, 16, z, 15.0, 1.4, 6.4, 'tan_plate') for z in (4.2, 11.8)] + [slab('slot', 8, 16, 8, 15.0, 0.9, 1.2, 'dark')]
    parts += [slab('fence', 8, 17.4, 13.8, 14.6, 1.6, 1.0, 'brass'), slab('fence_bar', 8, 19.0, 13.8, 14.6, 0.5, 1.5, 'steel')]
    c = (8, 18.4, 8)
    saw = unstick(tube('disc', c, 0.8, 4.3, 'blade', axis='z'), back=True) + ring('tooth', c, 4.6, 12, (1.3, 1.1, 0.34), 'blade', axis='z')
    saw += [box('saw_hub', c, (2.0, 2.0, 1.4), 'brass')]
    if on:
        rotate_parts(saw, rot(z=15), c)
    parts += saw
    # Protector: dos brazos y la capota sobre el disco
    parts += [slab('arm', 14.2, 17.4, 8, 1.4, 7.4, 2.4, 'black_steel'), box('hood', (9.8, 24.9, 8), (10.6, 1.2, 2.8), 'tan'),
              box('hood_band', (9.8, 25.7, 8), (8.0, 0.5, 1.6), 'hazard')]
    x = 5.0 if on else 3.4
    parts += [slab('stone', x, 17.4, 3.9, 5.0, 2.4, 4.4, 'cobble'), slab('stone', x, 17.4, 9.9, 5.0, 2.4, 2.2, 'cobble')]
    parts += [slab('chip', *c, 1.0, 0.8, 1.0, 'cobble') for c in ((11.6, 17.4, 5.0), (12.6, 17.4, 2.6), (10.4, 17.4, 3.2))] if on else []
    return body, parts


def separator(on):
    """Separadora: tres cribas en escalera que vibran; en cada lado, dos cajones con lo que cae."""
    k = 0.7 if on else 0.0  # lo que se corre cada criba
    mesh = 'sieve_on' if on else 'sieve'
    face = ('olive_plate', [(3, 3, 7.4, 9, 'dark'), (8.6, 3, 13, 9, 'dark')])
    body = shell('olive', {**sides(face), 'up': 'olive_plate', 'down': 'black_plate'})

    def front():
        out = frame('bin', 3, 3, 7.4, 9, 0.6, 0.9, 'iron') + frame('bin', 8.6, 3, 13, 9, 0.6, 0.85, 'iron')
        for u, m, n in ((5.2, 'sand', 0), (10.8, 'silicon' if on else 'sand', 1)):
            h = 3.2 if on else 1.4
            out += [rel('heap', u, 3 + h / 2, 4.2, h, 0.5 + 0.02 * n, m), rel('heap', u, 3 + h + 0.4, 2.4, 0.9, 0.4, m)]
        out += [rel('chute', 8, 11.6, 8.6, 2.0, 0.6, mesh), rel('chute_lip', 8, 10.3, 9.6, 0.7, 0.9, 'brass')]
        return out + lamp(8, 13.9, on)

    parts = around(ALL, front) + corners('foot', 0.4, 2.3, 0.1, 2.2, 'iron')
    for n, (half, y) in enumerate(((7.0, 17.2), (5.8, 20.2), (4.6, 23.2))):
        x = 8 + (k if n % 2 else -k)
        parts += collar('tray', (x, 8), half, 0.9, y, y + 1.5, 'olive_plate') + [slab('mesh', x, y + 0.2, 8, 2 * half - 1.8, 0.5, 2 * half - 1.8, mesh)]
        parts += [slab('grit', x, y + 0.7, 8, half * (1.1 if on else 0.9), 0.7 + 0.2 * (2 - n), half * 0.9, 'silicon' if n == 0 else 'sand')]
        if n < 2:  # muelles hasta la criba de arriba
            h = half - 1.9
            parts += [slab('spring', 8 + h * i, y + 1.4, 8 + h * j, 0.9, 1.7, 0.9, 'copper') for i in (-1, 1) for j in (-1, 1)]
    parts += [slab('skid', 8, 16, z, 13.0, 1.2, 1.4, 'black_steel') for z in (2.6, 13.4)]
    parts += [slab('motor', 14.3, 18.8, 8, 2.4, 2.6, 3.6, 'iron'), slab('motor_cap', 14.3, 21.4, 8, 1.8, 0.6, 2.8, 'brass')]
    return body, parts


def centrifuge(on):
    """Centrifugadora: rotor con cuatro tubos dentro de una cuba; en marcha, los tubos salen hacia fuera."""
    tube_m = 'fuel_on' if on else 'crude'
    face = 'magenta_plate'
    body = shell('magenta', {**sides(face), 'up': 'magenta_plate', 'down': 'black_plate'})

    def front():
        out = unstick(octo('port_rim', 8, 8, 9.6, 0.8, 'polished')) + unstick(octo('port', 8, 8, 7.4, 0.9, 'dark'))
        for n, a in enumerate((0, 90) if not on else (45, -45)):  # el rotor, visto de lado
            out += [rel('rotor', 8, 8, 6.6, 1.3, 0.97 + 0.03 * n, tube_m, a=a)]
        out += [rel('hub', 8, 8, 1.9, 1.9, 1.05, 'brass')]
        return out + lamp(8, 14.2, on) + bolts([(3.2, 3.2), (12.8, 3.2), (3.2, 12.8), (12.8, 12.8)], d=0.7, s=0.9)

    parts = around(ALL, front) + corners('foot', 0.5, 2.3, 0.1, 2.2, 'black_steel')
    parts += collar('tub', (8, 8), 7.6, 1.0, 16, 21.6, 'magenta_plate') + collar('tub_rim', (8, 8), 7.9, 1.6, 21.6, 22.6, 'polished')
    parts += [slab('floor', 8, 16, 8, 13.2, 0.5, 13.2, 'dark')] + rod('axle', 8, 8, 16.5, 23.4, 1.3, 'iron')
    parts += [slab('hub', 8, 21.0, 8, 4.0, 1.8, 4.0, 'brass'), slab('hub_cap', 8, 23.4, 8, 2.2, 1.2, 2.2, 'magenta')]
    tubes = []
    for s in ALL:
        d = 5.0 if on else 3.9
        tubes += on_side(s, [box('arm', (8, 21.5, 8 + d / 2), (1.2, 0.9, d), 'polished'),
                             box('vial', (8, 19.6 if on else 19.0, 8 + d), (2.2, 3.6, 2.2), tube_m, r=(-22.5 if on else 0, 0, 0)),
                             box('vial_cap', (8, 21.7 if on else 21.3, 8 + d - (0.8 if on else 0)), (2.7, 0.9, 2.7), 'iron', r=(-22.5 if on else 0, 0, 0))])
    return body, parts + tubes


def enricher(on):
    """Enriquecedora: el mineral flota entre dos anillos de bobinas sobre agua destilada."""
    water, ore, coil = ('distilled_on', 'ore_on', 'split_on') if on else ('distilled_off', 'cobble', 'copper')
    face = ('mint_plate', [(4, 3, 12, 12, water)])
    body = shell('white', {**sides(face), 'up': 'mint_plate', 'down': 'iron_plate'})

    def front():
        out = glazed(4, 3, 12, 12, 'mint')
        v = 8.6 if on else 5.4
        out += [rel('ore', 8, v, 3.2, 3.2, 0.5, ore, a=22.5), rel('ore', 8, v, 2.0, 2.0, 0.6, ore, a=-22.5)]
        out += [rel('coil', u, 7.5, 1.1, 9.4, 0.85, coil) for u in (2.3, 13.7)]
        out += [rel('coil_cap', u, y, 1.8, 0.9, 1.0, 'brass') for u in (2.3, 13.7) for y in (2.6, 12.4)]
        return out + lamp(8, 14.2, on)

    parts = around(ALL, front) + corners('corner', 0.4, 1.6, 0.1, 1.8, 'polished')
    parts += collar('pool', (8, 8), 6.8, 1.2, 16, 18.4, 'mint_plate') + collar('pool_rim', (8, 8), 7.2, 1.7, 18.4, 19.1, 'polished')
    parts += [slab('water', 8, 16, 8, 11.2, 1.9, 11.2, water)]
    for i, j in CORNERS:
        x, z = 1.7 + 12.6 * i, 1.7 + 12.6 * j
        parts += [slab('post', x, 16, z, 1.6, 8.4, 1.6, 'polished'), slab('post_cap', x, 24.4, z, 2.2, 0.9, 2.2, 'brass')]
    for y, half in ((20.4, 5.8), (23.4, 5.8)):
        parts += collar('coil', (8, 8), half, 1.0, y, y + 0.9, coil)
    y = 21.9 if on else 19.4
    return body, parts + [box('ore', (8, y, 8), (3.8, 3.8, 3.8), ore, r=(0, 45, 0)), box('ore', (8, y, 8), (4.6, 2.2, 2.4), ore, r=(0, 0, 22.5)),
                          box('ore', (8, y + 0.1, 8), (2.2, 2.4, 4.8), ore, r=(22.5, 0, 0))]


def assembler(on):
    """Ensambladora: un brazo suelda chips en una placa; en cada lado, la cinta con las placas."""
    face = ('ivory_plate', [(2.6, 4, 13.4, 10, 'dark')])
    body = shell('black_steel', {**sides(face), 'up': 'ivory_plate', 'down': 'black_plate'})

    def front():
        out = frame('bezel', 2.6, 4, 13.4, 10, 0.8, 0.9, 'ivory') + [rel('belt', 8, 4.9, 10.8, 1.5, 0.6, 'element')]
        for n, u in enumerate((4.6, 8.0, 11.4)):
            u += 0.8 if on else 0
            out += [rel('card', min(u, 11.9), 6.4, 2.4, 1.2, 0.7 + 0.01 * n, 'board'), rel('chip', min(u, 11.9), 7.3, 1.1, 0.8, 0.65, 'black_steel')]
        out += [rel('tool', 8, 9.0, 1.0, 2.0, 0.8, 'polished')] + ([rel('spark', 8, 7.9, 0.9, 0.7, 0.88, 'weld')] if on else [])
        out += [rel('panel', 8, 12.8, 8.4, 2.4, 0.5, 'steel')]
        out += [rel('key', u, 12.8, 1.1, 1.1, 0.75, ('bulb_amber' if on else 'bulb_off') if n == 1 else 'brass') for n, u in enumerate((5.4, 8.0, 10.6))]
        return out

    parts = around(ALL, front) + corners('armor', 0.5, 2.2, 0.1, 2.4, 'black_steel')
    parts += [slab('deck', 8, 16, 8, 14.6, 0.8, 14.6, 'ivory'), slab('bench', 5.6, 16.8, 8, 8.4, 1.0, 9.4, 'steel'),
              slab('board', 5.6, 17.8, 8, 6.4, 0.5, 7.4, 'board')]
    parts += [slab('chip', x, 18.3, z, 1.6, 0.8, 1.6, m) for x, z, m in ((3.8, 5.8, 'black_steel'), (7.4, 10.4, 'black_steel'), (3.8, 10.2, 'brass'))]
    # Brazo: base, columna, codo, antebrazo y herramienta sobre la placa
    tip = 19.3 if on else 21.4
    parts += [slab('arm_base', 12.6, 16.8, 8, 4.6, 1.4, 4.6, 'black_steel'), slab('arm_neck', 12.6, 18.2, 8, 3.0, 1.2, 3.0, 'yellow'),
              slab('column', 12.6, 19.4, 8, 2.2, 5.0, 2.2, 'yellow_plate'), box('elbow', (12.6, 24.9, 8), (3.2, 2.2, 3.2), 'black_steel'),
              box('forearm', (8.9, 24.9, 8), (5.4, 1.7, 2.0), 'yellow_plate'), box('wrist', (5.6, 24.7, 8), (2.4, 2.3, 2.4), 'black_steel')]
    parts += rod('tool', 5.6, 8, tip, 23.8, 0.7, 'polished') + [slab('nozzle', 5.6, tip - 0.5, 8, 0.9, 0.6, 0.9, 'brass')]
    return body, parts + ([slab('spark', 5.6, 18.3, 8, 1.4, 0.6, 1.4, 'weld')] if on else [])


def recycler(on):
    """Recicladora: tolva con dos rodillos y chatarra; en cada lado, las tres flechas."""
    a, b = ('teeth_fwd', 'teeth_back') if on else ('teeth', 'teeth')
    sign = 'arrow_on' if on else 'ivory'
    face = ('forest_plate', [(3, 3, 13, 13, 'black_plate')])
    body = shell('forest', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        out = frame('bezel', 3, 3, 13, 13, 0.7, 0.8, 'forest')
        for n in range(3):  # cada flecha: un lado del triángulo y su punta
            t = math.radians(120 * n)
            c, s = math.cos(t), math.sin(t)
            at = lambda x, y: (8 + x * c - y * s, 7.5 + x * s + y * c)  # noqa: E731
            u, v = at(-0.5, -2.3)
            out += [rel('arrow', u, v, 4.0, 1.3, 0.5 + 0.03 * n, sign, a=120 * n if n < 2 else -120)]
            u, v = at(2.1, -2.3)
            out += [rel('head', u, v, 1.9, 1.9, 0.6 + 0.03 * n, sign, a=(120 * n + 45) if n < 1 else 120 * n + 45 - 180)]
        return out + lamp(8, 14.6, on)

    parts = around(ALL, front) + corners('armor', 0.5, 2.3, 0.1, 2.6, 'black_steel')
    parts += collar('bin', (8, 8), 6.4, 1.2, 16, 18.6, 'forest_plate') + collar('bin', (8, 8), 7.2, 1.3, 18.6, 21.4, 'forest_plate')
    parts += collar('bin_rim', (8, 8), 7.8, 1.9, 21.4, 22.3, 'hazard')
    for z, m in ((5.6, a), (10.4, b)):
        parts += tube('drum', (8, 17.6, z), 11.2, 1.9, m, axis='x')
    y = 20.2 if on else 20.9
    parts += [box('scrap', (5.4, y, 6.2), (3.8, 0.8, 3.0), 'copper', r=(0, 0, 22.5)), box('scrap', (10.2, y + 0.3, 9.6), (3.4, 0.8, 3.6), 'billet_off', r=(22.5, 0, 0)),
              box('scrap', (10.6, y + 0.2, 5.4), (1.0, 3.6, 1.0), 'brass', r=(0, 0, -45)), box('scrap', (5.6, y + 0.4, 10.6), (2.4, 2.4, 0.8), 'board', r=(0, 22.5, 0))]
    return body, parts


def molecular_fabricator(on):
    """Fabricadora molecular (T5): runas y oro, cuatro pilones y un cristal estabilizado entre dos anillos."""
    gem, ring_m, rune = ('stab_on', 'stab_ring', 'runes_on') if on else ('stab_off', 'gold_trim', 'runes')
    face = (rune, [(5, 4, 11, 12, gem)])
    body = shell('obsidian', {**sides(face), 'up': rune, 'down': 'obsidian'})

    def front():
        out = frame('bezel', 5, 4, 11, 12, 0.9, 0.9, 'gold_trim')
        out += [rel('bar', 8, v, 6, 0.6, 0.55, 'gold_trim') for v in (6.6, 9.4)] + [rel('eye', 8, 8, 1.9, 1.9, 0.95, gem, a=45)]
        out += [rel('strip', u, 8, 0.7, 9.6, 0.6, ring_m) for u in (2.9, 13.1)]
        return out + [rel('stud', u, v, 1.3, 1.3, 0.8, 'gold_trim', a=45) for u in (2.9, 13.1) for v in (2.4, 13.6)]

    parts = around(ALL, front) + corners('corner', 0.5, 2.0, 0.1, 2.6, 'gold_trim') + corners('corner', 0.5, 2.0, 13.4, 16.3, 'gold_trim')
    parts += [slab('dais', 8, 16, 8, 11.0, 1.0, 11.0, 'obsidian'), slab('dais', 8, 17.0, 8, 7.4, 0.8, 7.4, rune), slab('seat', 8, 17.8, 8, 3.6, 0.6, 3.6, 'gold_trim')]
    for i, j in CORNERS:
        x, z = 2.3 + 11.4 * i, 2.3 + 11.4 * j
        parts += [slab('pylon', x, 16.3, z, 2.6, 4.4, 2.6, 'obsidian'), slab('pylon_band', x, 20.7, z, 3.0, 0.7, 3.0, 'gold_trim'),
                  slab('pylon', x, 21.4, z, 1.8, 2.6, 1.8, 'obsidian'), slab('pylon_gem', x, 24.0, z, 1.4, 1.5, 1.4, gem)]
    lift = 1.0 if on else 0.0
    for y, half in ((20.0 + lift, 4.4), (22.6 + lift, 3.7)):
        parts += collar('ring', (8, 8), half, 0.8, y, y + 0.7, ring_m)
    y = 21.6 + lift
    return body, parts + [box('crystal', (8, y, 8), (2.8, 5.0, 2.8), gem, r=(0, 45, 0)), box('crystal_tip', (8, y + 2.9, 8), (1.7, 0.9, 1.7), gem, r=(0, 45, 0)),
                          box('crystal_tip', (8, y - 2.8, 8), (1.7, 0.7, 1.7), gem, r=(0, 45, 0))]


def auto_crafter(on):
    """Fabricador automático: mesa de madera con su cuadrícula de 3×3 y un puente que baja la mano sobre ella."""
    face = ('planks', [(3.5, 3, 12.5, 12, 'dark')])
    body = shell('copper', {**sides(face), 'up': 'planks', 'down': 'iron_plate'})
    cell = 'bulb_amber' if on else 'planks'

    def front():
        out = frame('bezel', 3.5, 3, 12.5, 12, 0.8, 0.9, 'copper')
        for r in range(3):
            for c in range(3):
                out += [rel('cell', 5.2 + 2.8 * c, 4.7 + 2.8 * r, 2.1, 2.1, 0.5, cell if (r, c) in ((0, 1), (1, 0), (1, 1), (1, 2), (2, 1)) else 'copper_plate')]
        return out + lamp(8, 14.2, on)

    parts = around(ALL, front) + corners('foot', 0.4, 2.0, 0.1, 2.2, 'copper')
    parts += [slab('top', 8, 16, 8, 14.4, 1.4, 14.4, 'walnut'), slab('mat', 8, 17.4, 8, 9.6, 0.5, 9.6, 'copper_plate')]
    for r in range(3):
        for c in range(3):
            parts += [slab('slot', 5.0 + 3 * c, 17.9, 5.0 + 3 * r, 2.4, 0.4, 2.4, 'planks' if (r + c) % 2 else 'dark')]
    for x in (1.7, 14.3):
        parts += [slab('post', x, 17.4, 8, 1.6, 8.0, 2.4, 'steel'), slab('post_cap', x, 25.4, 8, 2.2, 0.8, 3.0, 'copper')]
    parts += [box('beam', (8, 24.4, 8), (11.0, 1.5, 1.7), 'steel_plate')]
    low = 19.4 if on else 21.6
    x = 8 if on else 5
    parts += [box('cart', (x, 24.4, 8), (3.4, 2.4, 3.0), 'copper')] + rod('arm', x, 8, low + 1.0, 23.2, 0.7, 'polished')
    parts += [slab('palm', x, low, 8, 2.8, 1.0, 2.8, 'black_steel')]
    parts += [slab('finger', x + 1.1 * i, low - 0.9, 8 + 1.1 * j, 0.7, 0.9, 0.7, 'polished') for i in (-1, 1) for j in (-1, 1)]
    return body, parts + ([slab('made', 8, 18.3, 8, 2.0, 0.6, 2.0, 'weld')] if on else [])


def book(name, y, cover, open_by, z=8):
    """Libro abierto en V sobre y: dos tapas y sus páginas."""
    out = []
    for s in (-1, 1):
        a = s * open_by
        out += [box(name + '_cover', (8 + s * 2.5, y, z), (5.0, 0.5, 6.4), cover, r=(0, 0, a)),
                box(name + '_page', (8 + s * 2.3, y + 0.55, z), (4.4, 0.7, 5.6), 'page', r=(0, 0, a))]
    return out


def auto_enchanter(on):
    """Encantador automático: un libro abierto flota sobre un altar de runas; la experiencia, en sus ventanas."""
    xp, glyph = ('xp_on', 'glyph_on') if on else ('xp_off', 'glyph')
    face = (glyph, [(5.5, 3, 10.5, 11, xp)])
    body = shell('indigo', {**sides(face), 'up': 'obsidian', 'down': 'obsidian'})

    def front():
        out = glazed(5.5, 3, 10.5, 11, 'gold_trim')
        out += [rel('strip', u, 7.2, 1.0, 9.0, 0.6, 'gold_trim') for u in (2.9, 13.1)]
        return out + lamp(8, 13.6, on)

    parts = around(ALL, front) + corners('corner', 0.4, 2.0, 0.1, 2.4, 'gold_trim') + corners('corner', 0.4, 2.0, 13.6, 16.3, 'gold_trim')
    parts += [slab('altar', 8, 16, 8, 12.4, 1.0, 12.4, 'obsidian'), slab('altar', 8, 17.0, 8, 9.4, 1.6, 9.4, glyph),
              slab('altar_top', 8, 18.6, 8, 10.6, 0.7, 10.6, 'gold_trim'), slab('cloth', 8, 19.3, 8, 6.0, 0.4, 6.0, 'leather')]
    for i, j in CORNERS:
        x, z = 1.9 + 12.2 * i, 1.9 + 12.2 * j
        parts += [slab('candle', x, 16.3, z, 1.6, 3.6, 1.6, 'indigo'), slab('gem', x, 19.9, z, 1.1, 1.3, 1.1, 'aether_gem' if on else 'crystal_off')]
    y = 23.6 if on else 20.6
    parts += book('book', y, 'leather', 22.5 if on else 0)
    if on:
        parts += [box('mote', p, (0.8, 0.8, 0.8), 'xp_on', r=(0, 45, 0)) for p in ((4.0, 22.4, 4.4), (12.2, 21.6, 11.6), (11.8, 24.6, 4.0), (4.4, 25.2, 11.8))]
    return body, parts


def disenchanter(on):
    """Desencantador: la muela gira sobre la mesa y arranca las runas, que caen en el libro de al lado."""
    xp, glyph = ('xp_on', 'glyph_on') if on else ('xp_off', 'glyph')
    face = ('petrol_plate', [(3, 3.4, 7, 11.4, xp), (9, 3.4, 13, 11.4, glyph)])
    body = shell('petrol', {**sides(face), 'up': 'petrol_plate', 'down': 'black_plate'})

    def front():
        out = glazed(3, 3.4, 7, 11.4, 'polished', 0.7) + frame('bezel', 9, 3.4, 13, 11.4, 0.7, 0.9, 'polished')
        return out + lamp(8, 13.8, on)

    parts = around(ALL, front) + corners('armor', 0.4, 2.2, 0.1, 2.4, 'black_steel')
    parts += [slab('bench', 8, 16, 8, 14.2, 1.0, 14.2, 'stone_dark')]
    # Muela con su eje y sus dos soportes, atrás
    for x in (2.2, 13.8):
        parts += [slab('stand', x, 17, 5.2, 1.6, 6.4, 2.6, 'walnut'), box('bearing', (x, 22.6, 5.2), (2.0, 2.2, 3.4), 'petrol')]
    parts += tube('wheel', (8, 22.4, 5.2), 6.6, 3.6, 'grit', axis='x') + [box('axle', (8, 22.4, 5.2), (13.0, 1.0, 1.0), 'polished')]
    parts += [box('hoop', (x, 22.4, 5.2), (0.7, 5.2, 5.2), 'petrol') for x in (4.5, 11.5)]
    parts += book('book', 17.9, 'leather_blue', 0, z=11.6)
    if on:
        parts += [box('spark', p, (0.9, 0.9, 0.9), 'glyph_on', r=(0, 0, 45)) for p in ((6.4, 20.4, 9.4), (9.6, 21.2, 9.8), (8.0, 19.6, 10.8))]
        parts += [slab('shine', 8, 18.8, 11.6, 6.4, 0.3, 3.6, 'aether')]
    return body, parts


def repairer(on):
    """Reparadora: un yunque bajo un martillo hidráulico, con la pieza al rojo cuando trabaja."""
    work = 'billet_on' if on else 'billet_off'
    face = ('maroon_plate', [(3.4, 3.4, 12.6, 9.4, 'black_plate')])
    body = shell('black_steel', {**sides(face), 'up': 'iron_plate', 'down': 'black_plate'})

    def front():
        out = frame('bezel', 3.4, 3.4, 12.6, 9.4, 0.8, 0.9, 'maroon')
        # Martillo y llave en cruz
        out += [rel('handle', 7.6, 6.2, 1.0, 5.0, 0.5, 'oak', a=45), rel('head', 9.5, 8.1, 3.2, 1.7, 0.7, 'polished', a=45)]
        out += [rel('wrench', 8.2, 6.2, 1.0, 5.0, 0.62, 'brass', a=-45), rel('jaw', 6.3, 8.1, 1.9, 1.9, 0.75, 'brass', a=-45)]
        return out + lamp(8, 13.0, on) + bolts([(2.4, 2.4), (13.6, 2.4), (2.4, 13.6), (13.6, 13.6)], d=1.03, s=0.8)

    parts = around(ALL, front) + corners('foot', 0.4, 2.4, 0.1, 2.6, 'maroon')
    parts += [slab('anvil_foot', 8, 16, 8, 7.4, 1.0, 6.4, 'black_steel'), slab('anvil_neck', 8, 17.0, 8, 4.0, 1.6, 3.6, 'black_steel'),
              slab('anvil', 8, 18.6, 8, 9.8, 2.0, 5.2, 'steel'), slab('horn', 13.4, 19.0, 8, 1.6, 1.2, 2.8, 'steel'), slab('piece', 7.6, 20.6, 8, 5.0, 0.6, 1.8, work)]
    for z in (1.7, 14.3):
        parts += [slab('post', 8, 16, z, 2.4, 9.0, 1.8, 'maroon'), slab('post_foot', 8, 16, z, 4.0, 1.2, 2.4, 'maroon_plate')]
    parts += [box('yoke', (8, 25.5, 8), (3.6, 1.8, 14.6), 'maroon_plate')]
    low = 21.3 if on else 22.3
    parts += rod('piston', 8, 8, low + 1.8, 25.2, 0.9, 'polished') + [slab('hammer', 8, low, 8, 4.4, 1.9, 4.0, 'steel_plate')]
    return body, parts + ([box('spark', p, (0.7, 0.7, 0.7), 'weld', r=(0, 45, 0)) for p in ((4.2, 21.6, 6.2), (11.6, 22.0, 9.8), (5.0, 22.6, 10.4))] if on else [])


def brewery_auto(on):
    """Cervecería: tres botellas alrededor del serpentín y el agua en las ventanas."""
    water = 'water_on' if on else 'water_off'
    face = ('pink_plate', [(3, 3, 13, 10, water)])
    body = shell('white', {**sides(face), 'up': 'pink_plate', 'down': 'iron_plate'})

    def front():
        out = glazed(3, 3, 13, 10, 'pink')
        out += [rel('gauge', u, 12.6, 1.6, 1.6, 0.8, 'brass', a=45) for u in (4.4, 11.6)]
        return out + lamp(8, 12.8, on)

    parts = around(ALL, front) + corners('foot', 0.4, 2.1, 0.1, 2.2, 'polished')
    parts += [slab('tray', 8, 16, 8, 14.0, 0.9, 14.0, 'polished'), slab('base', 8, 16.9, 8, 5.4, 1.0, 5.4, 'brass')]
    parts += rod('column', 8, 8, 17.9, 25.2, 0.8, 'fire' if on else 'brass')
    parts += [slab('knob', 8, 24.9, 8, 2.4, 1.0, 2.4, 'pink'), slab('knob_top', 8, 25.9, 8, 1.2, 0.6, 1.2, 'brass')]
    for (x, z), brew in zip(((8, 3.2), (3.4, 11.6), (12.6, 11.6)), ('brew_red', 'brew_blue', 'brew_green')):
        juice = brew if on else 'empty'
        parts += [slab('bottle', x, 16.9, z, 4.0, 3.6, 4.0, juice), slab('shoulder', x, 20.5, z, 2.6, 0.8, 2.6, 'jar_glass'),
                  slab('neck', x, 21.3, z, 1.5, 1.6, 1.5, 'jar_glass'), slab('lip', x, 22.9, z, 2.1, 0.6, 2.1, 'polished')]
        parts += [slab('drop', x, 23.5, z, 1.3, 0.8, 1.3, 'copper')]
    # Del serpentín a las bocas, en T
    parts += [box('pipe', (8, 24.4, 7.4), (0.9, 0.9, 9.3), 'copper'), box('pipe_bar', (8, 24.4, 11.6), (10.3, 1.1, 1.1), 'copper')]
    return body, parts


def auto_sorter(on):
    """Clasificador: una tolva arriba y, en cada lado, una compuerta con su flecha."""
    sign = 'arrow_on' if on else 'ivory'
    face = ('lime_plate', [(4, 3.4, 12, 11.4, 'dark')])
    body = shell('black_steel', {**sides(face), 'up': 'black_plate', 'down': 'lime_plate'})

    def front():
        out = frame('gate', 4, 3.4, 12, 11.4, 1.1, 1.0, 'lime')
        # Flecha hacia fuera (abajo): asta y punta
        out += [rel('shaft', 8, 8.7, 1.8, 3.8, 0.5, sign), rel('tip', 6.95, 6.2, 1.5, 3.8, 0.6, sign, a=45), rel('tip', 9.05, 6.2, 1.5, 3.8, 0.66, sign, a=-45)]
        return out + lamp(8, 14.0, on) + [rel('hinge', u, v, 1.0, 1.6, 1.05, 'polished') for u in (3.25, 12.75) for v in (5.0, 9.8)]

    parts = around(ALL, front) + corners('armor', 0.4, 2.2, 0.1, 16.2, 'black_steel')
    parts += collar('throat', (8, 8), 3.6, 1.0, 16, 18.4, 'black_plate') + collar('hopper', (8, 8), 5.6, 1.1, 18.4, 20.8, 'lime_plate')
    parts += collar('hopper', (8, 8), 7.2, 1.2, 20.8, 23.6, 'lime_plate') + collar('rim', (8, 8), 7.8, 1.9, 23.6, 24.5, 'polished')
    y = 21.0 if on else 19.2
    parts += [box('item', (6.2, y + 1.2, 6.4), (2.6, 2.6, 2.6), 'copper', r=(0, 22.5, 0)), box('item', (10.0, y + 0.8, 9.6), (2.4, 2.4, 2.4), 'soil', r=(0, -22.5, 0)),
              box('item', (9.8, y + 1.6, 5.8), (1.9, 1.9, 1.9), 'cyan', r=(0, 45, 0)), box('item', (6.2, y + 0.9, 10.2), (2.0, 2.0, 2.0), 'coral', r=(0, 45, 0))]
    return body, parts


def block_generator(on):
    """Generador de bloques: el agua sube por dentro y un bloque de tierra se forma en la jaula de arriba."""
    water = 'water_on' if on else 'water_off'
    face = ('umber_plate', [(3, 3, 13, 11, water)])
    body = shell('umber', {**sides(face), 'up': 'iron_plate', 'down': 'iron_plate'})

    def front():
        out = glazed(3, 3, 13, 11, 'iron')
        for n, m in enumerate(('soil', 'grit', 'sand')):
            out += [rel('sample', 5.0 + 3 * n, 5.0, 2.2, 2.2, 0.35, m)]
        return out + lamp(8, 13.4, on)

    parts = around(ALL, front) + corners('foot', 0.4, 2.3, 0.1, 2.2, 'iron')
    parts += [slab('plate', 8, 16, 8, 14.0, 1.0, 14.0, 'steel'), slab('pad', 8, 17.0, 8, 8.4, 0.6, 8.4, 'bulb_amber' if on else 'black_plate')]
    for i, j in CORNERS:
        x, z = 2.2 + 11.6 * i, 2.2 + 11.6 * j
        parts += [slab('post', x, 17.0, z, 1.4, 8.2, 1.4, 'umber'), slab('nozzle', x + (1.2 if i == 0 else -1.2), 21.4, z + (1.2 if j == 0 else -1.2), 1.4, 1.2, 1.4, 'brass')]
    parts += collar('cage', (8, 8), 7.0, 1.6, 25.2, 26.3, 'iron')
    size, y = (6.0, 18.6) if on else (3.4, 17.6)
    parts += [slab('block', 8, y, 8, size, size * 0.72, size, 'soil'), slab('turf', 8, y + size * 0.72, 8, size + 0.3, size * 0.24, size + 0.3, 'turf')]
    if on:
        parts += [box('jet', (8 + 3.9 * i, 22.0, 8 + 3.9 * j), (0.8, 0.8, 0.8), 'water_on', r=(0, 45, 0)) for i in (-1, 1) for j in (-1, 1)]
    return body, parts


def disc(name, u, v, s, d, m):
    """Disco octogonal en relieve, con los dos cuadrados a distinta altura: iguales, parpadearían."""
    return [rel(name, u, v, s, s, d, m), rel(name, u, v, s * 0.83, s * 0.83, d + 0.03, m, a=45)]


def pointer(m, turn):
    """Flecha en la cara sur que mira hacia abajo, girada `turn` grados (0, 90 a la derecha o -90 a la izquierda)."""
    c, s = (1, 0) if turn == 0 else (0, turn // 90)
    at = lambda x, y: (8 + x * c - y * s, 8 + x * s + y * c)  # noqa: E731
    shaft = (1.9, 4.6) if turn == 0 else (4.6, 1.9)
    side = 45 if turn == 0 else -45
    return [rel('arrow_shaft', *at(0, 1.6), *shaft, 0.45, m), rel('arrow_tip', *at(-1.35, -1.7), 1.7, 5.0, 0.55, m, a=side),
            rel('arrow_tip', *at(1.35, -1.7), 1.7, 5.0, 0.62, m, a=-side)]


def fronted(name, face, front, on):
    """Lo común de las que trabajan por una cara: chapa de su color, el frente al sur, la flecha en tres lados y la toma detrás."""
    sign, plate = 'arrow_on' if on else 'ivory', name + '_plate'
    body = shell(name, {'south': face, **{f: plate for f in ('north', 'east', 'west', 'up')}, 'down': 'black_plate'})
    parts = front + frame('brow', 2.4, 2.4, 13.6, 13.6, 1.5, 1.0, 'hazard')
    for side, turn in (('up', 0), ('west', 90), ('east', -90)):
        parts += on_side(side, pointer(sign, turn))
    socket = disc('socket', 8, 8.6, 6.4, 0.5, 'black_steel') + [rel('plug', 8, 8.6, 2.6, 2.6, 0.9, 'brass')] + lamp(8, 3.6, on)
    return body, parts + on_side('north', socket) + [p for p in corners('corner', 0.35, 1.8, 0.1, 2.0, 'black_steel') if p.to[2] < 8]


def mechanical_miner(on):
    """Minero mecánico: una cabeza de corte con sus dientes."""
    base = 22.5 if on else 0
    out = disc('disc', 8, 8, 9.6, 0.4, 'steel')
    for n in range(4):
        out += [rel('cutter', 8, 8, 9.0, 1.7, 0.55 + 0.04 * n, 'blade', a=base + 45 * n)]
    for n in range(8):
        t = math.radians(base + 45 * n)
        out += [rel('bit', 8 + 4.4 * math.cos(t), 8 + 4.4 * math.sin(t), 1.7, 1.7, 0.85 + 0.02 * (n % 2), 'polished', a=45 + (base + 45 * n) % 90)]
    out += disc('hub', 8, 8, 3.6, 0.8, 'rust') + [rel('core', 8, 8, 1.6, 1.6, 1.0, 'fire' if on else 'black_steel', a=45)]
    return fronted('rust', ('black_plate', [(3, 3, 13, 13, 'dark')]), out, on)


def block_placer(on):
    """Colocador: cuatro garras alrededor de un bloque, que sale cuando trabaja."""
    size, depth, far = (6.6, 1.0, 5.1) if on else (4.6, 0.5, 3.9)
    out = [rel('block', 8, 8, size, size, depth, 'cobble')]
    for u, v in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        long, wide = (1.6, 3.4) if u else (3.4, 1.6)
        out += [rel('jaw', 8 + far * u, 8 + far * v, long, wide, 0.85, 'sky'), rel('claw', 8 + (far - 0.5) * u, 8 + (far - 0.5) * v, long * 0.7, wide * 0.6, 0.97, 'polished')]
    return fronted('sky', ('black_plate', [(3, 3, 13, 13, 'dark')]), out, on)


def mechanical_user(on):
    """Usuario mecánico: una mano de metal, abierta o cerrada."""
    out = [rel('palm', 7.6, 5.6, 6.6, 4.2, 0.6, 'steel_plate'), rel('wrist', 7.6, 3.5, 4.2, 1.2, 0.5, 'black_steel')]
    out += disc('eye', 7.6, 5.5, 2.2, 0.85, 'weld' if on else 'black_steel')
    for n, u in enumerate((5.0, 6.75, 8.5, 10.25)):
        top = 11.0 + (0.7 if n in (1, 2) else 0)
        out += [rel('knuckle', u, 8.0, 1.5, 0.9, 0.95, 'brass')]
        if on:
            out += [rel('finger', u, 9.2, 1.3, 1.8, 0.8, 'polished'), rel('fingertip', u, 9.0, 1.2, 1.4, 1.02, 'plum')]
        else:
            out += [rel('finger', u, (8.4 + top) / 2, 1.3, top - 8.4, 0.7, 'polished'), rel('fingertip', u, top + 0.7, 1.2, 1.5, 0.85, 'plum')]
    out += [rel('thumb', 11.6, 6.6, 1.4, 3.6, 0.72, 'polished', a=45 if on else -45)]
    return fronted('plum', ('black_plate', [(3, 3, 13, 13, 'dark')]), out, on)


def auto_fisher(on):
    """Pescador: un ojo de buey con el sedal, el corcho y un pez que pica."""
    v = 7.4 if on else 9.6
    out = glazed(3, 3, 13, 13, 'aqua')
    out += [rel('line', 9.8, (12.8 + v) / 2, 0.5, 12.8 - v, 0.3, 'ivory'), rel('float', 9.8, v, 2.0, 1.1, 0.45, 'needle'), rel('float', 9.8, v - 1.0, 2.0, 0.9, 0.4, 'ivory'),
            rel('leader', 9.8, v - 2.2, 0.5, 1.6, 0.3, 'ivory'), rel('hook', 9.2, v - 3.1, 1.5, 0.5, 0.35, 'polished')]
    x, y = (7.0, v - 3.0) if on else (5.8, 5.4)
    out += [rel('fish', x, y, 3.4, 1.9, 0.5, 'coral'), rel('fish_tail', x - 2.2, y, 1.4, 1.4, 0.42, 'coral', a=45), rel('fish_eye', x + 1.0, y + 0.3, 0.6, 0.6, 0.56, 'dark')]
    return fronted('aqua', ('aqua_plate', [(3, 3, 13, 13, 'water_on' if on else 'water_off')]), out, on)


def item_collector(on):
    """Recolector de objetos (T1): un imán de herradura que atrae lo que flota a su alrededor."""
    face = ('sun_plate', [(3.6, 3, 12.4, 10, 'dark')])
    body = shell('copper', {**sides(face), 'up': 'copper_plate', 'down': 'iron_plate'})

    def front():
        out = frame('bezel', 3.6, 3, 12.4, 10, 0.8, 0.9, 'copper') + [rel('slat', 8, v, 8.8, 0.9, 0.5, 'sun') for v in (4.6, 6.5, 8.4)]
        return out + lamp(8, 13.0, on)

    parts = around(ALL, front) + corners('foot', 0.4, 2.1, 0.1, 2.2, 'copper')
    parts += [slab('plate', 8, 16, 8, 11.0, 0.9, 11.0, 'sun_plate'), slab('stem', 8, 16.9, 8, 3.4, 1.4, 3.4, 'brass'), slab('bow', 8, 18.3, 8, 9.4, 2.4, 3.2, 'signal')]
    for x in (4.6, 11.4):
        parts += [slab('arm', x, 20.7, 8, 2.6, 2.8, 3.2, 'signal'), slab('pole', x, 23.5, 8, 2.6, 2.2, 3.2, 'blade')]
    y = 23.6 if on else 21.6
    parts += [box('item', (8, y, 8), (2.4, 2.4, 2.4), 'soil', r=(0, 45, 0))]
    near = 0.0 if on else 1.4
    for x, z, m, s in ((3.4, 3.0, 'cyan', 1.8), (12.4, 3.4, 'coral', 2.0), (4.0, 13.0, 'gold_trim', 1.7), (12.2, 12.6, 'silicon', 1.9)):
        parts += [box('item', (x, 21.6 - 2 * near, z), (s, s, s), m, r=(0, 45, 0))]
    return body, parts + ([slab('field', x, 25.7, 8, 1.6, 0.5, 2.2, 'weld') for x in (4.6, 11.4)] if on else [])


def xp_collector(on):
    """Recolector de experiencia: un orbe verde sobre un cuenco y el depósito en sus ventanas."""
    xp = 'xp_on' if on else 'xp_off'
    face = ('neon_plate', [(5, 3, 11, 11, xp)])
    body = shell('black_steel', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        out = glazed(5, 3, 11, 11, 'neon') + [rel('pipe', u, 7, 1.1, 8.4, 0.6, 'polished') for u in (2.9, 13.1)]
        return out + lamp(8, 13.6, on)

    parts = around(ALL, front) + corners('armor', 0.4, 2.0, 0.1, 2.3, 'neon') + corners('armor', 0.4, 2.0, 13.7, 16.3, 'neon')
    parts += [slab('dais', 8, 16, 8, 10.4, 0.9, 10.4, 'black_steel'), slab('stem', 8, 16.9, 8, 4.4, 1.2, 4.4, 'polished')]
    parts += collar('bowl', (8, 8), 4.6, 1.0, 18.1, 19.6, 'neon') + [slab('bowl_floor', 8, 18.1, 8, 7.2, 0.5, 7.2, 'neon_plate')]
    y = 23.0 if on else 21.4
    parts += [box('orb', (8, y, 8), (5.6, 3.5, 3.4), xp), box('orb', (8, y, 8), (3.5, 5.6, 3.6), xp), box('orb', (8, y, 8), (3.3, 3.3, 5.6), xp),
              box('orb', (8, y, 8), (4.5, 4.5, 4.4), xp)]
    for i, j in CORNERS:
        x, z = 1.9 + 12.2 * i, 1.9 + 12.2 * j
        parts += [slab('prong', x, 16.3, z, 1.4, 4.2, 1.4, 'black_steel'), slab('prong_gem', x, 20.5, z, 1.0, 1.0, 1.0, 'arrow_on' if on else 'ivory')]
    if on:
        parts += [box('mote', p, (0.9, 0.9, 0.9), 'xp_on', r=(0, 45, 0)) for p in ((3.6, 22.6, 5.0), (12.4, 21.8, 10.6), (10.6, 25.4, 3.8), (4.8, 25.0, 12.0))]
    return body, parts


def auto_feeder(on):
    """Alimentador: un comedero de madera con paja y el silo que lo llena."""
    face = ('planks', [(3, 3, 13, 11, 'oak_dark')])
    body = shell('walnut', {**sides(face), 'up': 'planks', 'down': 'walnut'})

    def front():
        out = frame('rail', 3, 3, 13, 11, 1.0, 0.9, 'oak')
        out += [rel('brace', 8, 7, 11.4, 1.3, 0.5, 'oak', a=33), rel('brace', 8, 7, 11.4, 1.3, 0.58, 'oak', a=-33)]
        return out + lamp(8, 13.8, on) + [rel('ear', u, 13.8, 1.2, 1.2, 0.6, 'straw', a=45) for u in (4.4, 11.6)]

    parts = around(ALL, front) + corners('post', 0.5, 2.2, 0.1, 16.3, 'oak')
    parts += collar('trough', (8, 8), 7.8, 1.3, 16, 19.4, 'planks') + collar('trough_rim', (8, 8), 7.95, 1.7, 19.4, 20.1, 'walnut')
    fill = 2.6 if on else 1.2
    parts += [slab('feed', 8, 16, 8, 13.0, fill, 13.0, 'straw')]
    parts += [slab('silo', 8, 16, 8, 5.6, 6.6, 5.6, 'hay_plate'), slab('silo_band', 8, 19.0, 8, 6.0, 0.7, 6.0, 'black_steel'), slab('roof', 8, 22.6, 8, 7.2, 1.0, 7.2, 'signal'),
              slab('roof', 8, 23.6, 8, 5.2, 1.0, 5.2, 'signal'), slab('roof', 8, 24.6, 8, 2.8, 0.9, 2.8, 'signal')]
    for x, z in ((8, 4.4), (8, 11.6), (4.4, 8), (11.6, 8)):
        parts += [slab('chute', x, 16.8, z, 1.8, 2.7, 1.8, 'black_steel')]
    top = 16 + fill
    parts += [box('stalk', (x, top + 0.9, z), (0.7, 2.6, 0.7), 'straw', r=(0, 0, a)) for x, z, a in ((3.2, 3.4, 22.5), (12.6, 3.8, -22.5), (3.8, 12.4, -22.5), (12.2, 12.8, 22.5))]
    return body, parts + ([box('carrot', (x, top + 0.5, z), (2.6, 1.0, 1.0), 'fire', r=(0, 45, 0)) for x, z in ((3.6, 11.0), (12.2, 5.6))] if on else [])


def industrial_detector(on):
    """Detector: un ojo en cada lado y un radar arriba. Su bloque es una diana, opaca: la cara exterior va entera."""
    lens = 'lens_on' if on else 'lens_off'
    body = shell('black_steel', {**sides('signal_plate'), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        out = disc('rim', 8, 8, 9.6, 0.5, 'black_steel') + disc('ring', 8, 8, 7.4, 0.7, 'polished') + disc('lens', 8, 8, 5.2, 0.85, lens)
        out += [rel('glint', 6.9, 9.2, 1.2, 1.2, 0.95, 'ivory')]
        return out + bolts([(3.2, 3.2), (12.8, 3.2), (3.2, 12.8), (12.8, 12.8)], d=0.6, s=1.0)

    parts = around(ALL, front) + corners('armor', 0.4, 2.0, 0.1, 16.2, 'black_steel')
    parts += [slab('base', 8, 16, 8, 9.0, 1.0, 9.0, 'black_steel'), slab('turret', 8, 17.0, 8, 5.4, 1.4, 5.4, 'signal')] + rod('mast', 8, 8, 18.4, 21.0, 0.8, 'polished')
    # El plato mira al sur parado y al este en marcha
    r, wide = ((0, 0, 22.5), lambda a, b: (b, a)) if on else ((-22.5, 0, 0), lambda a, b: (a, b))

    def plate(name, su, sv, d, off, m):
        x, z = wide(su, d)
        dx, dz = wide(0, off)
        return Part(name, (8 + dx - x / 2, 22.2 - sv / 2, 8 + dz - z / 2), (8 + dx + x / 2, 22.2 + sv / 2, 8 + dz + z / 2), m, r=r, origin=(8, 22.2, 8))
    parts += [plate('dish', 9.0, 5.6, 0.9, 0, 'white_plate'), plate('dish_rim', 7.0, 6.6, 0.7, 0, 'white'), plate('dish_back', 3.4, 3.0, 1.2, -0.8, 'black_steel'),
              plate('horn', 0.9, 0.9, 2.8, 1.8, 'polished'), plate('horn_tip', 1.5, 1.5, 0.9, 3.4, lens)]
    return body, parts


MACHINES = ((furnace_electric, 'Horno eléctrico'), (crusher, 'Trituradora'), (alloy_smelter, 'Fundidora de aleaciones'),
            (compactor, 'Compactadora'), (press_industrial, 'Prensa industrial'))
FLUID_MACHINES = ((ore_washer, 'Lavadora de minerales'), (purifier, 'Purificadora'), (distiller, 'Destilador'),
                  (extruder, 'Extrusora'), (liquefier, 'Licuadora'), (solidifier, 'Solidificadora'), (refinery, 'Refinadora'),
                  (crystallizer, 'Cristalizadora'))
LATE_MACHINES = ((pulverizer, 'Pulverizadora'), (decompactor, 'Descompactadora'), (cutter, 'Cortadora'), (separator, 'Separadora'),
                 (centrifuge, 'Centrifugadora'), (enricher, 'Enriquecedora'), (assembler, 'Ensambladora'), (recycler, 'Recicladora'),
                 (molecular_fabricator, 'Fabricadora molecular'))
INSIDE_MACHINES = ((auto_crafter, 'Fabricador automático'), (auto_enchanter, 'Encantador automático'), (disenchanter, 'Desencantador'),
                   (repairer, 'Reparadora'), (brewery_auto, 'Cervecería automática'), (auto_sorter, 'Clasificador'),
                   (block_generator, 'Generador de bloques'))
WORLD_MACHINES = ((mechanical_miner, 'Minero mecánico'), (block_placer, 'Colocador de bloques'), (mechanical_user, 'Usuario mecánico'),
                  (auto_fisher, 'Pescador automático'), (item_collector, 'Recolector de objetos'), (xp_collector, 'Recolector de experiencia'),
                  (auto_feeder, 'Alimentador automático'), (industrial_detector, 'Detector industrial'))


def machine(make, on, name):
    body, parts = make(on)
    it = table(make.__name__ + ('_on' if on else ''), bury(body, parts), name, 4, 2 if make in (crusher, ore_washer, separator, recycler) else 5)
    for p in it.parts:
        assert p.to[1] <= 17 or all(-0.01 <= v[k] <= 16.01 for v in p.vertices() for k in (0, 2) if v[1] > 17), \
            '%s: %s asoma de la planta del bloque por arriba' % (it.id, p.name)
    if make in (mechanical_miner, block_placer, mechanical_user, auto_fisher):  # en la ranura, el frente y no la espalda
        x, y, z = it.display['gui']['rotation']
        it.display['gui']['rotation'] = [x, (y + 180) % 360, z]
    return it


def models(machines=MACHINES + FLUID_MACHINES + LATE_MACHINES + INSIDE_MACHINES + WORLD_MACHINES):
    return [machine(make, on, name) for make, name in machines for on in (False, True)]


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte'
    phases = {'fase4': models(MACHINES), 'fase4b2': models(FLUID_MACHINES), 'fase4c2': models(LATE_MACHINES),
              'fase4d1': models(INSIDE_MACHINES), 'fase4d2': models(WORLD_MACHINES)}
    items = [item for group in phases.values() for item in group]
    for item in items:
        mesas.check(item)
    mesas.build(items, __file__, OUT, PACK)
    with open(os.path.join(PACK, 'pack.yml'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(PACK_YML)
    for phase, group in phases.items():
        mesas.previews(group, os.path.join(target, phase), 'maquinas')
    print('Vistas previas: %d modelos en %s' % (len(items), target))
