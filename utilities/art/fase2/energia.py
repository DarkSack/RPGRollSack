"""
Modelos de la Fase 2 de RPGRoll-Utilities (energía y materiales), estilo steampunk, para la skill minecraft-models.

No se construye a mano: construir.py llama a build.py con esta spec, copia el pack al jar, escribe los cables como
`minecraft:composite` y deja las vistas previas en docs/utilities/arte/fase2.

Cómo se ven en el mundo (DeviceDisplays): un ItemDisplay sin transformación, centrado en el bloque, a escala 1.002
sobre un bloque portador vanilla opaco. El portador tapa todo lo que quede dentro del bloque, así que una máquina es
una cáscara del tamaño del bloque (aristas y losetas pegadas al borde) y su volumen sale hacia fuera en relieve:
manómetros, tuberías, bridas, remaches, engranajes. El relieve se limita a 1 unidad en los lados y 2 arriba (chimeneas,
válvulas, válvulas de vacío), para no meterse en el bloque de al lado; abajo no sale nada. RELIEF lo comprueba.
Los cables van sobre una barrera (invisible, escala 1.0): ahí la forma es libre dentro del bloque.

El ItemDisplay gira el modelo 180 grados en Y (el renderer del cliente lo hace siempre): el +z del modelo queda al
norte del mundo y el +x al oeste. Por eso el brazo norte (índice 0) se construye hacia +z. Hay que confirmarlo con el
cliente real; si salieran cruzados basta con cambiar ARMS.

Densidad 1 (16 píxeles por cara de bloque, como vanilla). Estilo por nivel, en clave steampunk:
    T1  nogal oscuro, cobre, flejes de hierro y remaches
    T2  latón y acero pavonado, engranajes a la vista, manómetros con aguja, tuberías y válvulas
    T3  latón pulido y vidrio con éter luminoso (aire de bobina Tesla y válvula de vacío)
"""
import math

from mcmodel import *

NAMESPACE = 'rpgroll_utilities'
TITLE = 'RPGRoll-Utilities'
AUTHOR = 'RPGRoll'
DENSITY = 1

# ================================================================ pintores propios


def _at(r, i):
    return r[max(0, min(len(r) - 1, int(round(i))))]


def gauge(mat, f, w, h, rnd, p, phase, i):
    """Ventana de carga: segmentos encendidos de abajo arriba (option fill=0..1)."""
    r = mat['ramp']
    fill = mat.get('fill', 0.7)
    px = []
    for y in range(h):
        row = []
        for x in range(w):
            lit = (h - 1 - y) / float(max(1, h - 1)) <= fill
            if h > 3 and y % 3 == 2:
                row.append(r[1])
            elif lit:
                row.append(_at(r, len(r) - 2 + rnd.uniform(-0.6, 0.6)))
            else:
                row.append(r[2])
        px.append(row)
    return px


def cells(mat, f, w, h, rnd, p, phase, i):
    """Celdas de vidrio azul con un brillo diagonal."""
    r = mat['ramp']
    return [[_at(r, len(r) * 0.4 + (2.2 if (x + y) % 5 == 0 else 0) + rnd.uniform(-0.5, 0.5)) for x in range(w)]
            for y in range(h)]


def glass(mat, f, w, h, rnd, p, phase, i):
    """Vidrio translúcido: centro casi transparente, canto y una veta de brillo más opacos."""
    r = mat['ramp']
    out = []
    for y in range(h):
        row = []
        for x in range(w):
            edge = x in (0, w - 1) or y in (0, h - 1)
            streak = (x - y) % 7 == 0
            c = r[-2] if edge else r[-1] if streak else r[len(r) // 2]
            row.append(c[:3] + ((210 if edge else 160 if streak else mat.get('alpha', 70)),))
        out.append(row)
    return out


def engraved(mat, f, w, h, rnd, p, phase, i):
    """Latón grabado: una línea hundida a un píxel del borde y el brillo arriba a la izquierda."""
    r = mat['ramp']
    px = []
    for y in range(h):
        row = []
        for x in range(w):
            v = len(r) * 0.55 + rnd.uniform(-0.3, 0.3) - 0.6 * (x + y) / float(max(1, w + h))
            if w > 4 and h > 4 and ((x in (1, w - 2) and 0 < y < h - 1) or (y in (1, h - 2) and 0 < x < w - 1)):
                v -= 2.2
            row.append(_at(r, v))
        px.append(row)
    for y in range(h):
        for x in range(w):
            if y == 0 or x == 0:
                px[y][x] = mix(px[y][x], r[-1], 0.45)
            elif y == h - 1 or x == w - 1:
                px[y][x] = mix(px[y][x], r[0], 0.45)
    return px


def cobble(mat, f, w, h, rnd, p, phase, i):
    """Piedras sueltas: celdas de Voronoi con su propio tono y juntas oscuras (option cell, spread)."""
    r = mat['ramp']
    cell = mat.get('cell', 4)
    spread = mat.get('spread', 1.2)
    seeds = [(rnd.uniform(0, w), rnd.uniform(0, h), rnd.uniform(-spread, spread))
             for _ in range(max(3, int(w * h / float(cell * cell))))]
    px = []
    for y in range(h):
        row = []
        for x in range(w):
            ds = sorted((math.hypot(x + 0.5 - sx, y + 0.5 - sy), t, sx, sy) for sx, sy, t in seeds)
            d0, t0, sx, sy = ds[0]
            joint = ds[1][0] - d0 < 0.7
            light = -0.25 * ((x - sx) + (y - sy))
            row.append(_at(r, len(r) * 0.5 + t0 + light + rnd.uniform(-0.3, 0.3) - (2.4 if joint else 0)))
        px.append(row)
    return px


PAINTERS.update({'gauge': gauge, 'cells': cells, 'glass': glass, 'engraved': engraved, 'cobble': cobble})

# ================================================================ paletas y materiales

WALNUT = ramp('#1e130b', '#4a2f1c', '#7a5236')
COPPER = ramp('#3a1a0c', '#b0603a', '#ffbe96')
PATINA = ramp('#123029', '#2f7a68', '#86d6bc')
IRON = ramp('#141518', '#4a4d54', '#9ca2aa')
BRASS = ramp('#3a2606', '#b8862a', '#ffe9a0')
POLISHED = ramp('#4a3208', '#dcac3c', '#fff8dc')
BLACK_STEEL = ramp('#08090b', '#24262c', '#565a64')
CREAM = ramp('#7a6c50', '#e4d8bc', '#fffaf0')
AETHER = ramp('#062a3a', '#3ad6ee', '#f0ffff')

M = {}


def mat(key, kind, rmp, **kw):
    M[key] = material(kind, rmp, **kw)
    return key


mat('walnut', 'wood', WALNUT)
mat('walnut_end', 'wood', WALNUT, tone=0.35)
mat('copper', 'metal', COPPER)
mat('copper_plate', 'plate', COPPER, panel=8)
mat('patina', 'skin', PATINA, cell=2)
mat('iron', 'metal', IRON)
mat('iron_plate', 'plate', IRON, panel=8)
mat('rivet', 'metal', ramp('#30333a', '#8a909a', '#e6eaee'), flat=True)
mat('brass', 'metal', BRASS)
mat('brass_trim', 'trim', BRASS)
mat('brass_engraved', 'engraved', BRASS)
mat('polished', 'metal', POLISHED)
mat('polished_engraved', 'engraved', POLISHED)
mat('black_steel', 'metal', BLACK_STEEL)
mat('black_plate', 'plate', BLACK_STEEL, panel=8)
mat('cream', 'flat', CREAM, tone=5)
mat('cream_lit', 'flat', ramp('#8a6a30', '#ffe6a8', '#fffbe8'), tone=6, glow=7)
mat('needle', 'flat', ramp('#2a0404', '#b01818', '#ff7060'), tone=4)
mat('dark', 'flat', ramp('#060607', '#101114', '#1c1d21'), tone=3)
mat('soot', 'skin', ramp('#0a0908', '#221d1a', '#3a322c'), cell=2)
mat('fire', 'energy', ramp('#3a0a00', '#ff6a1a', '#ffe48a'), glow=14, cycles=1.0)
mat('lava_off', 'cracked', ramp('#0e0b0c', '#2a2224', '#4a3e3f'), energy=ramp('#2a0a04', '#6a1a08', '#8a3412'),
    every=12)
mat('lava_on', 'energy', ramp('#5a0a00', '#ff5a00', '#ffe066'), glow=15, cycles=1.0)
mat('ferment_off', 'skin', ramp('#141308', '#33361a', '#55602c'), cell=2)
mat('ferment_on', 'energy', ramp('#0a2a05', '#5ec22a', '#e4ff9e'), glow=11, cycles=1.5)
mat('cells_off', 'cells', ramp('#06102a', '#18306a', '#5a84cc'))
mat('cells_on', 'cells', ramp('#0c1e4a', '#2c5cc4', '#c8e6ff'), glow=6)
mat('bulb_off', 'gem', ramp('#16120c', '#3a3226', '#6a5e4a'))
mat('bulb_amber', 'gem', ramp('#5a2a00', '#ffa030', '#fff2c0'), glow=13)
mat('aether', 'energy', AETHER, glow=14, cycles=1.0)
mat('aether_crystal', 'crystal', AETHER, glow=13)
mat('aether_gem', 'gem', AETHER, pulse=True, glow=12)
mat('glass', 'glass', ramp('#3a5a60', '#a8d8dc', '#f0ffff'))
mat('jar_glass', 'crystal', ramp('#0e1c1e', '#2a4a50', '#7aa8ae'))
mat('charge_t1', 'gauge', ramp('#120c06', '#2e2214', '#4a3a22', '#ff9a2a', '#ffe0a0'), glow=8)
mat('charge_t2', 'gauge', ramp('#06120a', '#142a18', '#24442a', '#7ad04a', '#e8ffc0'), glow=8)
mat('charge_t3', 'gauge', ramp('#061420', '#0e2a3a', '#16404e', '#3ad6ee', '#f0ffff'), glow=10)
mat('coil', 'grip', COPPER)
mat('red_wire', 'grip', ramp('#2a0606', '#a02020', '#ff8a7a'))

# ================================================================ geometría común

FACE_KEYS = ('north', 'south', 'east', 'west', 'up', 'down')
INNER = {'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east', 'up': 'down', 'down': 'up'}
TO_SIDE = {'south': None, 'north': rot(y=180), 'east': rot(y=90), 'west': rot(y=-90), 'up': rot(x=-90)}


def on_side(side, parts):
    """Piezas diseñadas sobre la cara sur (+z, u = x, v = y, relieve hacia +z) llevadas a `side`."""
    if TO_SIDE[side] is not None:
        rotate_parts(parts, TO_SIDE[side], (8, 8, 8))
    return parts


def rel(name, u, v, su, sv, d, m, base=0.0, a=0.0):
    """Relieve en la cara sur: centro (u, v), tamaño (su, sv), de `base` a `base + d` por fuera del bloque."""
    return box(name, (u, v, 16 + base + d / 2.0), (su, sv, d), m, r=(0, 0, a) if a else None, hide=('north',))


def octo(name, u, v, s, d, m, base=0.0):
    """Disco octogonal en relieve (dos cuadrados, uno girado 45 grados)."""
    return [rel(name, u, v, s, s, d, m, base), rel(name, u, v, s * 0.83, s * 0.83, d, m, base, 45)]


def dial(u, v, s, lit, d=0.8, rim='brass'):
    """Manómetro: aro de latón, esfera crema (encendida si `lit`), aguja roja que gira sobre el eje."""
    parts = octo('gauge_rim', u, v, s, d * 0.6, rim) + octo('gauge_face', u, v, s - 1.2, d * 0.75,
                                                            'cream_lit' if lit else 'cream')
    n = s * 0.36
    ang = 30 if lit else -50
    parts.append(Part('gauge_needle', (u - 0.25, v, 16 + d * 0.75), (u + 0.25, v + n, 16 + d * 0.9), 'needle',
                      r=(0, 0, -ang), origin=(u, v, 16), hide=('north',)))
    parts.append(rel('gauge_pin', u, v, 0.6, 0.6, d, 'brass'))
    return parts


def bolts(points, m='rivet', d=0.35, s=0.7):
    return [rel('bolt', u, v, s, s, d, m) for u, v in points]


def cog_z(c, r, thick, m, teeth=10, hub='brass', z=None):
    """Engranaje en el plano xy alrededor de `c`: llanta, dientes, cuatro radios y cubo."""
    parts = ring('rim', c, r * 0.8, 10, (r * 0.24, 2 * math.pi * r * 0.8 / 10 * 1.15, thick), m, axis='z')
    parts += ring('tooth', c, r, teeth, (r * 0.3, max(0.8, r * 0.32), thick), m, axis='z')
    parts += [box('spoke', c, (r * 1.5, max(0.6, r * 0.18), thick * 0.8), m),
              box('spoke', c, (max(0.6, r * 0.18), r * 1.5, thick * 0.8), m)]
    parts += [box('hub', c, (r * 0.5, r * 0.5, thick * 1.3), hub),
              box('hub', c, (r * 0.4, r * 0.4, thick * 1.3), hub, r=(0, 0, 45))]
    return parts


def _face_box(side, u0, v0, u1, v1, lo, hi, d):
    return {'south': ((u0, v0, hi - d), (u1, v1, hi)), 'north': ((u0, v0, lo), (u1, v1, lo + d)),
            'east': ((hi - d, v0, u0), (hi, v1, u1)), 'west': ((lo, v0, u0), (lo + d, v1, u1)),
            'up': ((u0, hi - d, v0), (u1, hi, v1)), 'down': ((u0, lo, v0), (u1, lo + d, v1))}[side]


def _tiles(lo, hi, features):
    """Cubre el cuadrado [lo, hi]² con los rectángulos de `features` y franjas de fondo (mat None) en lo que sobra."""
    us = sorted({lo, hi, *[c for f in features for c in (f[0], f[2])]})
    vs = sorted({lo, hi, *[c for f in features for c in (f[1], f[3])]})
    out = list(features)
    for v0, v1 in zip(vs, vs[1:]):
        run = None
        for u0, u1 in zip(us, us[1:]):
            if any(f[0] <= u0 and u1 <= f[2] and f[1] <= v0 and v1 <= f[3] for f in features):
                if run:
                    out.append(run)
                run = None
            else:
                run = (run[0], v0, u1, v1, None) if run else (u0, v0, u1, v1, None)
        if run:
            out.append(run)
    area = sum((t[2] - t[0]) * (t[3] - t[1]) for t in out)
    assert abs(area - (hi - lo) ** 2) < 1e-6, 'las losetas no cubren la cara: %s' % out
    return out


def shell(frame, faces, lo=0.0, hi=16.0, bar=2.0, d=0.5):
    """
    Cubo hueco de `lo` a `hi`: doce aristas de `frame` y una cara por lado. `faces[side]` es el material de fondo o
    (fondo, [(u0, v0, u1, v1, material), ...]) con losetas a ras en coordenadas de la cara.
    """
    a, b = lo + bar, hi - bar
    lows, highs = (lo, a), (b, hi)
    parts = []
    for y0, y1 in (lows, highs):
        for z0, z1 in (lows, highs):
            parts.append(Part('edge_x', (lo, y0, z0), (hi, y1, z1), frame,
                              hide=['up' if y0 == lo else 'down', 'south' if z0 == lo else 'north']))
    for x0, x1 in (lows, highs):
        for z0, z1 in (lows, highs):
            parts.append(Part('edge_y', (x0, a, z0), (x1, b, z1), frame,
                              hide=['east' if x0 == lo else 'west', 'south' if z0 == lo else 'north', 'up', 'down']))
        for y0, y1 in (lows, highs):
            parts.append(Part('edge_z', (x0, y0, a), (x1, y1, b), frame,
                              hide=['east' if x0 == lo else 'west', 'up' if y0 == lo else 'down', 'north', 'south']))
    for side in FACE_KEYS:
        spec = faces[side]
        bg, feats = (spec, []) if isinstance(spec, str) else spec
        for u0, v0, u1, v1, m in _tiles(a, b, feats):
            frm, to = _face_box(side, u0, v0, u1, v1, lo, hi, d)
            parts.append(Part('%s_%s' % (side, 'panel' if m is None else m), frm, to, m or bg,
                              hide=[f for f in FACE_KEYS if f != side]))
    return parts


def sides(m, **extra):
    out = {s: m for s in ('north', 'south', 'east', 'west')}
    out.update(extra)
    return out


def bands(ys, m='iron', d=0.4, w=0.9, faces=('north', 'south', 'east', 'west')):
    """Flejes horizontales en las caras laterales `faces`, con un remache en cada extremo de cara."""
    parts = []
    for side in faces:
        ps = []
        for y in ys:
            # Norte y sur cierran la esquina; este y oeste quedan a tope para no solaparse con ellos.
            ps.append(rel('band', 8, y, 16 + 2 * d if side in ('north', 'south') and len(faces) == 4 else 16, w, d, m))
            ps += bolts([(2.2, y), (13.8, y)], d=d + 0.25, s=0.6)
        parts += on_side(side, ps)
    return parts


# Relieve permitido fuera del bloque: lados 1, arriba 2.1, abajo 0 (ver el docstring).
RELIEF = ((-1.05, 17.05), (0.0, 18.15), (-1.05, 17.05))


def device(ident, parts, name):
    it = Item(ident, parts, M, style='furniture', base='paper', name=name, density=DENSITY)
    lo, hi = it.bounds()
    for k in range(3):
        assert RELIEF[k][0] <= lo[k] + 1e-6 and hi[k] <= RELIEF[k][1] + 1e-6, \
            '%s se sale del relieve permitido en %s: %s..%s' % (ident, 'xyz'[k], lo[k], hi[k])
    return it


def chimney(u, v, on, h=2.0, r=1.3, m='copper'):
    """Chimenea corta arriba con la boca encendida o con hollín."""
    parts = tube('chimney', (u, 16 + h / 2.0, v), h, r, m, axis='y')
    parts.append(box('chimney_cap', (u, 16 + h - 0.3, v), (2 * r + 0.8, 0.6, 2 * r + 0.8), 'iron'))
    parts.append(box('chimney_mouth', (u, 16 + h + 0.03, v), (2 * r - 0.6, 0.1, 2 * r - 0.6), 'fire' if on else 'soot'))
    return parts


def tube_light(u, v, on, glow='bulb_amber'):
    """Válvula de vacío arriba: zócalo de latón y ampolla que se enciende."""
    return [box('tube_socket', (u, 16.35, v), (2.2, 0.7, 2.2), 'brass'),
            box('tube_bulb', (u, 17.3, v), (1.4, 1.6, 1.4), glow if on else 'bulb_off'),
            box('tube_tip', (u, 18.1, v), (0.6, 0.1, 0.6), 'brass')]


def valve_wheel(u, v, r=2.2, m='brass', y=16.0):
    parts = [box('valve_stem', (u, y + 0.5, v), (0.8, 1.0, 0.8), 'iron')]
    parts += ring('valve_rim', (u, y + 1.4, v), r, 8, (0.6, 0.6, 1.9 * r * math.sin(math.pi / 8) + 0.3), m)
    parts += [box('valve_spoke', (u, y + 1.4, v), (2 * r, 0.4, 0.5), m),
              box('valve_spoke', (u, y + 1.4, v), (0.5, 0.4, 2 * r), m)]
    return parts


# ================================================================ generadores (T1), cada uno con su estado _on

def gen_coal(on):
    """Caldera de carbón: armario de nogal con flejes, puerta de hierro con rejilla sobre el fuego y chimenea."""
    door = ('walnut', [(4, 3, 12, 10, 'fire' if on else 'soot')])
    body = shell('copper', {'north': door, 'south': door, 'east': 'walnut', 'west': 'walnut',
                            'up': 'iron_plate', 'down': 'walnut_end'})
    front = [rel('door_frame', 8, 10.4, 9.4, 0.8, 0.6, 'iron'), rel('door_frame', 8, 2.6, 9.4, 0.8, 0.6, 'iron'),
             rel('door_frame', 3.6, 6.5, 0.8, 7, 0.6, 'iron'), rel('door_frame', 12.4, 6.5, 0.8, 7, 0.6, 'iron')]
    front += [rel('grate', x, 6.5, 0.7, 7, 0.8, 'black_steel') for x in (5.6, 8.0, 10.4)]
    front += [rel('hinge', 3.6, y, 1.2, 1.2, 0.9, 'brass') for y in (4.2, 8.8)]
    front += bolts([(3.6, 2.6), (12.4, 2.6), (3.6, 10.4), (12.4, 10.4)], d=0.85)
    front += dial(8, 12.6, 3.4, on, d=0.9)
    parts = body + on_side('south', [p for p in front]) + on_side('north', [copy_part(p) for p in front])
    parts += bands((5.0, 11.0), faces=('east', 'west'))
    parts += on_side('east', [rel('pipe', 11.5, 8, 1.6, 12, 0.9, 'copper'), rel('pipe_clamp', 11.5, 5, 2.2, 0.8, 1.0, 'iron'),
                              rel('pipe_clamp', 11.5, 11, 2.2, 0.8, 1.0, 'iron')])
    parts += chimney(11, 5, on, r=1.7) + bolts_up([(4, 4), (4, 12), (12, 12)])
    return device('gen_coal' + ('_on' if on else ''), parts, 'Generador de carbón')


def copy_part(p):
    import copy as _c
    return _c.deepcopy(p)


def bolts_up(points, m='rivet'):
    return [box('bolt', (u, 16.2, v), (0.7, 0.4, 0.7), m, hide=('down',)) for u, v in points]


def solar_panel(on):
    """Colector solar: caja de nogal con flejes, celdas en un marco de cobre con remaches y lente en el centro."""
    body = shell('copper', {**sides('walnut'), 'up': 'cells_on' if on else 'cells_off', 'down': 'walnut_end'})
    grid = [box('frame', (8, 16.2, z), (12, 0.4, 0.6), 'copper', hide=('down',)) for z in (5.4, 10.6)]
    grid += [box('frame', (x, 16.2, 8), (0.6, 0.4, 12), 'copper', hide=('down',)) for x in (5.4, 10.6)]
    grid += [box('lens_mount', (8, 16.4, 8), (2.4, 0.8, 2.4), 'brass', hide=('down',)),
             box('lens', (8, 17.0, 8), (1.4, 0.6, 1.4), 'bulb_amber' if on else 'jar_glass', hide=('down',))]
    side = dial(8, 7.5, 4.2, on, d=0.9) + [rel('pipe', 8, 12.6, 12, 1.2, 0.7, 'copper')]
    parts = body + grid + bands((3.2,)) + on_side('south', side) + on_side('north', [copy_part(p) for p in side])
    return device('solar_panel' + ('_on' if on else ''), parts, 'Panel solar')


def gen_lava(on):
    """Horno de magma: casco de hierro remachado, ojo de buey de latón sobre la lava y tuberías de cobre."""
    port = ('iron_plate', [(4, 4, 12, 12, 'lava_on' if on else 'lava_off')])
    body = shell('copper', {'north': port, 'south': port, 'east': 'iron_plate', 'west': 'iron_plate',
                            'up': 'iron_plate', 'down': 'iron_plate'})
    bezel = [rel('bezel', 8, 12.4, 9.2, 0.8, 0.9, 'brass'), rel('bezel', 8, 3.6, 9.2, 0.8, 0.9, 'brass'),
             rel('bezel', 3.6, 8, 0.8, 9.2, 0.9, 'brass'), rel('bezel', 12.4, 8, 0.8, 9.2, 0.9, 'brass')]
    bezel += [rel('bezel_corner', u, v, 1.6, 1.6, 0.95, 'brass', a=45) for u in (4.4, 11.6) for v in (4.4, 11.6)]
    bezel += bolts([(8, 12.4), (8, 3.6), (3.6, 8), (12.4, 8)], d=1.0, s=0.6)
    pipes = []
    for u in (5, 11):
        pipes += [rel('pipe', u, 8, 1.8, 13, 0.9, 'copper'), rel('flange', u, 3.2, 2.6, 0.7, 1.0, 'brass'),
                  rel('flange', u, 12.8, 2.6, 0.7, 1.0, 'brass')]
    parts = body + on_side('south', bezel) + on_side('north', [copy_part(p) for p in bezel])
    parts += on_side('east', pipes) + on_side('west', [copy_part(p) for p in pipes])
    parts += valve_wheel(8, 8, 2.6) + bolts_up([(3.5, 3.5), (12.5, 3.5), (3.5, 12.5), (12.5, 12.5)])
    if on:
        parts.append(box('vent_glow', (8, 16.05, 8), (1.6, 0.1, 1.6), 'lava_on'))
    return device('gen_lava' + ('_on' if on else ''), parts, 'Generador de lava')


def gen_biomass(on):
    """Digestor de biomasa: tonel de nogal con tres aros, ventana del fermento y una válvula de vacío que avisa."""
    tank = ('walnut', [(5, 4, 11, 11, 'ferment_on' if on else 'ferment_off')])
    body = shell('iron', {'north': tank, 'south': tank, 'east': 'walnut', 'west': 'walnut', 'up': 'copper_plate',
                          'down': 'walnut_end'})
    window = [rel('rim', 8, 11.4, 7.2, 0.8, 0.8, 'copper'), rel('rim', 8, 3.6, 7.2, 0.8, 0.8, 'copper'),
              rel('rim', 4.6, 7.5, 0.8, 7.2, 0.8, 'copper'), rel('rim', 11.4, 7.5, 0.8, 7.2, 0.8, 'copper')]
    window += bolts([(4.6, 11.4), (11.4, 11.4), (4.6, 3.6), (11.4, 3.6)], d=0.9, s=0.6)
    window += [rel('spigot', 8, 1.8, 1.4, 1.4, 1.0, 'brass'), rel('spigot', 8, 13.4, 3, 1, 0.6, 'patina')]
    parts = body + on_side('south', window) + on_side('north', [copy_part(p) for p in window])
    parts += bands((2.6, 8.0, 13.4), m='iron')
    parts += [box('dome', (8, 16.5, 8), (8, 1.0, 8), 'copper', hide=('down',)),
              box('dome', (8, 17.3, 8), (5, 0.6, 5), 'copper', hide=('down',))]
    parts += tube_light(8, 8, on, glow='ferment_on')
    for x in (3.4, 12.6):
        parts += [box('pipe_up', (x, 16.7, 3.4), (1.2, 1.4, 1.2), 'patina', hide=('down',))]
    return device('gen_biomass' + ('_on' if on else ''), parts, 'Generador de biomasa')


# ================================================================ baterías y estación de carga

def energy_cell():
    """Celda T1 (botella de Leyden en su armario): frasco a la vista, ventana de carga y dos bornes con un arco."""
    front = ('walnut', [(4, 3, 9, 13, 'jar_glass'), (10, 4, 12, 12, 'charge_t1')])
    body = shell('copper', {'north': front, 'south': front, 'east': 'walnut', 'west': 'walnut', 'up': 'walnut_end',
                            'down': 'walnut_end'})
    trim = [rel('foil', 6.5, 5.2, 5, 4.2, 0.4, 'copper'), rel('jar_neck', 6.5, 12.4, 2.4, 1.2, 0.5, 'brass'),
            rel('jar_rim', 6.5, 13.4, 5.6, 0.7, 0.7, 'brass')]
    trim += [rel('charge_rim', 11, 12.4, 2.8, 0.8, 0.7, 'brass'), rel('charge_rim', 11, 3.6, 2.8, 0.8, 0.7, 'brass')]
    parts = body + on_side('south', trim) + on_side('north', [copy_part(p) for p in trim])
    parts += bands((4.0, 12.0), faces=('east', 'west'))
    for x in (4.5, 11.5):
        parts += [box('post', (x, 16.6, 8), (1.4, 1.2, 1.4), 'iron', hide=('down',)),
                  box('knob', (x, 17.6, 8), (1.8, 0.9, 1.8), 'brass')]
    parts.append(box('arc', (8, 17.8, 8), (6.2, 0.5, 0.5), 'coil'))
    return device('energy_cell', parts, 'Celda de energía')


def battery_bank():
    """Banco T2: acero pavonado con aristas de latón, dos manómetros, ventana de carga y engranajes a la vista."""
    front = ('black_plate', [(5, 3, 11, 7, 'charge_t2')])
    body = shell('brass_trim', {'north': front, 'south': front, 'east': 'black_plate', 'west': 'black_plate',
                                'up': 'black_plate', 'down': 'black_plate'})
    face = dial(5, 11, 3.6, True) + dial(11, 11, 3.6, True)
    face += [rel('window_rim', 8, 7.4, 7.2, 0.8, 0.7, 'brass'), rel('window_rim', 8, 2.6, 7.2, 0.8, 0.7, 'brass')]
    parts = body + on_side('south', face) + on_side('north', [copy_part(p) for p in face])
    gears = cog_z((7, 9, 16.4), 3.4, 0.7, 'brass') + cog_z((11.6, 4.6, 16.4), 2.2, 0.7, 'copper')
    gears += bolts([(2.4, 2.4), (13.6, 2.4), (2.4, 13.6), (13.6, 13.6)], d=0.5)
    parts += on_side('east', gears) + on_side('west', [copy_part(p) for p in gears])
    parts += valve_wheel(8, 8, 2.4) + [box('pipe', (3.4, 16.5, 8), (1.4, 1.0, 11), 'brass', hide=('down',)),
                                         box('pipe', (12.6, 16.5, 8), (1.4, 1.0, 11), 'brass', hide=('down',))]
    return device('battery_bank', parts, 'Banco de baterías')


def accumulator_industrial():
    """Acumulador T3: latón pulido, gran ventana con el cristal de éter, bobinas de cobre y una ampolla arriba."""
    window = ('polished_engraved', [(5, 3, 11, 13, 'aether_crystal')])
    body = shell('polished', {'north': window, 'south': window, 'east': 'polished_engraved',
                              'west': 'polished_engraved', 'up': 'polished_engraved', 'down': 'polished_engraved'})
    frame = [rel('bezel', 8, 13.4, 7.6, 0.8, 0.9, 'brass'), rel('bezel', 8, 2.6, 7.6, 0.8, 0.9, 'brass'),
             rel('bezel', 4.6, 8, 0.8, 11.6, 0.9, 'brass'), rel('bezel', 11.4, 8, 0.8, 11.6, 0.9, 'brass')]
    frame += [rel('bar', 8, y, 6, 0.4, 0.5, 'brass') for y in (6, 10)]
    frame += bolts([(4.6, 13.4), (11.4, 13.4), (4.6, 2.6), (11.4, 2.6)], d=1.0, s=0.6)
    coil = [rel('coil_core', 8, 8, 2.2, 11, 0.5, 'black_steel')]
    coil += [rel('coil', 8, y, 4.2, 0.7, 0.9, 'coil') for y in (3.6, 4.8, 6.0, 7.2, 8.4, 9.6, 10.8, 12.0)]
    coil += [rel('coil_cap', 8, y, 5.2, 0.8, 1.0, 'polished') for y in (2.4, 13.4)]
    parts = body + on_side('south', frame) + on_side('north', [copy_part(p) for p in frame])
    parts += on_side('east', coil) + on_side('west', [copy_part(p) for p in coil])
    parts += [box('collar', (8, 16.4, 8), (4.4, 0.8, 4.4), 'brass', hide=('down',)),
              box('dome', (8, 17.2, 8), (3, 1.0, 3), 'aether_gem'),
              box('tip', (8, 17.95, 8), (1, 0.4, 1), 'polished')]
    parts += [box('terminal', (x, 16.6, z), (1, 1.2, 1), 'polished', hide=('down',))
              for x in (3.2, 12.8) for z in (3.2, 12.8)]
    return device('accumulator_industrial', parts, 'Acumulador industrial')


def charging_station():
    """Estación de carga: base de nogal con flejes y una cuna de latón entre dos bobinas Tesla."""
    front = ('walnut', [(9, 4, 12, 12, 'charge_t1')])
    body = shell('copper', {'north': front, 'south': front, 'east': 'walnut', 'west': 'walnut',
                            'up': 'copper_plate', 'down': 'walnut_end'})
    face = dial(5.6, 8.6, 4.4, True) + [rel('charge_rim', 10.5, 12.4, 3.6, 0.8, 0.7, 'brass'),
                                        rel('charge_rim', 10.5, 3.6, 3.6, 0.8, 0.7, 'brass')]
    parts = body + on_side('south', face) + on_side('north', [copy_part(p) for p in face]) + bands((2.6,))
    parts += [box('cradle', (8, 16.3, 8), (7, 0.6, 5), 'brass', hide=('down',)),
              box('cradle_arm', (4.8, 17.1, 8), (0.8, 1.6, 5), 'brass'),
              box('cradle_arm', (11.2, 17.1, 8), (0.8, 1.6, 5), 'brass'),
              box('pad', (8, 16.7, 8), (3, 0.2, 3), 'aether_gem')]
    for x in (2.6, 13.4):
        parts += [box('coil_post', (x, 16.9, 13), (1.4, 1.8, 1.4), 'coil', hide=('down',)),
                  box('coil_ball', (x, 17.9, 13), (1.2, 0.5, 1.2), 'polished')]
    return device('charging_station', parts, 'Estación de carga')


# ================================================================ cables T1-T3
# Orden de los flags de CableDisplays: N, S, E, W, UP, DOWN. Dirección en el modelo (girado 180 en Y, ver arriba).
ARMS = (('n', (0, 0, 1)), ('s', (0, 0, -1)), ('e', (-1, 0, 0)), ('w', (1, 0, 0)), ('up', (0, 1, 0)),
        ('down', (0, -1, 0)))
CORE = {1: 4.6, 2: 5.6, 3: 5.0}


def _span(n, w, a, b):
    """Caja de un brazo de ancho `w` entre las distancias `a` y `b` del centro, en la dirección `n`."""
    lo, hi = [], []
    for k in range(3):
        if n[k]:
            p, q = 8 + n[k] * a, 8 + n[k] * b
            lo.append(min(p, q))
            hi.append(max(p, q))
        else:
            lo.append(8 - w / 2.0)
            hi.append(8 + w / 2.0)
    return lo, hi


def _arm_box(name, n, w, a, b, m):
    lo, hi = _span(n, w, a, b)
    return Part(name, lo, hi, m)


def _pipe(name, n, r, a, b, m):
    """Tubo octogonal (dos cajas cruzadas) a lo largo de `n`."""
    s, c = 2 * r, 2 * r * 0.586
    k = [i for i in range(3) if n[i]][0]
    out = []
    for w1, w2 in ((s, c), (c, s)):
        lo, hi = _span(n, 0, a, b)
        others = [i for i in range(3) if i != k]
        for i, w in zip(others, (w1, w2)):
            lo[i], hi[i] = 8 - w / 2.0, 8 + w / 2.0
        out.append(Part(name, lo, hi, m))
    return out


def cable_arm(tier, n):
    """Un brazo, del núcleo al borde del bloque. El primer elemento es el que llega al borde."""
    start = CORE[tier] / 2.0 - 0.3
    if tier == 1:  # tubería de cobre con un fleje de hierro remachado
        return _pipe('pipe', n, 1.3, start, 8, 'copper') + [_arm_box('band', n, 3.2, 5.0, 5.8, 'iron')]
    if tier == 2:  # tubería de latón con brida de acero pavonado en la junta
        return (_pipe('pipe', n, 1.6, start, 8, 'brass') + [_arm_box('flange', n, 4.4, 7.2, 8, 'black_steel'),
                                                              _arm_box('collar', n, 3.8, start, start + 1.0,
                                                                       'black_steel')])
    # T3: núcleo de éter dentro de un tubo de vidrio, con anillos de latón pulido
    return ([_arm_box('aether', n, 1.2, start, 8, 'aether')] + _pipe('glass', n, 1.5, start, 8, 'glass')
            + [_arm_box('ring', n, 3.6, 7.2, 8, 'polished'), _arm_box('ring', n, 3.6, 4.6, 5.2, 'polished')])


def cable_core(tier):
    c = CORE[tier]
    if tier == 1:
        parts = [box('core', (8, 8, 8), (c, c, c), 'copper')]
        parts += [box('rivet', (8 + sx * c / 2, 8 + sy * c / 2, 8 + sz * c / 2), (0.9, 0.9, 0.9), 'iron')
                  for sx in (-1, 1) for sy in (-1, 1) for sz in (-1, 1)]
        return parts
    if tier == 2:
        parts = [box('core', (8, 8, 8), (c, c, c), 'black_steel')]
        parts += [box('corner', (8 + sx * c / 2, 8 + sy * c / 2, 8 + sz * c / 2), (1.2, 1.2, 1.2), 'brass')
                  for sx in (-1, 1) for sy in (-1, 1) for sz in (-1, 1)]
        return parts
    parts = [box('aether', (8, 8, 8), (2.8, 2.8, 2.8), 'aether_gem')]
    return parts + cage(8 - c / 2.0, 8 + c / 2.0, 0.7, 'polished')


def cage(lo, hi, b, m):
    """Las doce aristas de un cubo, sin caras ocultas: por los huecos se ve el interior."""
    parts = []
    for p0 in (lo, hi - b):
        for p1 in (lo, hi - b):
            parts += [Part('cage', (lo, p0, p1), (hi, p0 + b, p1 + b), m),
                      Part('cage', (p0, lo + b, p1), (p0 + b, hi - b, p1 + b), m),
                      Part('cage', (p0, p1, lo + b), (p0 + b, p1 + b, hi - b), m)]
    return parts


def cable_models(tier):
    """El núcleo (lo que se ve en el mundo), los seis brazos y la pieza recta del inventario."""
    base = 'energy_cable_t%d' % tier
    name = 'Cable de energía T%d' % tier
    dev = lambda i, p: Item(i, p, M, style='furniture', base='paper', name=name, density=DENSITY)
    out = [dev(base, cable_core(tier))]
    out += [dev('%s/arm_%s' % (base, key), cable_arm(tier, n)) for key, n in ARMS]
    item = dev(base + '/item', cable_core(tier) + cable_arm(tier, (1, 0, 0)) + cable_arm(tier, (-1, 0, 0)))
    # Es fino: a la escala de un bloque se perdería en la ranura del inventario.
    item.display['gui']['scale'] = [0.95] * 3
    out.append(item)
    return out


# ================================================================ ítems de mano

def flat_item(ident, parts, name=None):
    return Item(ident, parts, M, style='flat', base='paper', name=name, density=DENSITY)


def obj_item(ident, parts):
    return Item(ident, parts, M, style='object', base='paper', density=DENSITY)


def energy_meter():
    """Medidor de bolsillo: caja de latón como un reloj, esfera crema con escala, aguja roja y dos sondas."""
    c = (8, 7, 8)
    parts = [box('case', c, (11, 11, 2.4), 'polished'), box('case', c, (9.2, 9.2, 2.4), 'polished', r=(0, 0, 45)),
             box('bezel', (8, 7, 9.35), (9, 9, 0.3), 'brass'), box('bezel', (8, 7, 9.35), (7.4, 7.4, 0.3), 'brass',
                                                                     r=(0, 0, 45)),
             box('face', (8, 7, 9.55), (7.4, 7.4, 0.3), 'cream'), box('face', (8, 7, 9.55), (6, 6, 0.3), 'cream',
                                                                      r=(0, 0, 45))]
    for a in (-60, -30, 0, 30, 60):
        t = math.radians(a)
        parts.append(box('tick', (8 + 2.8 * math.sin(t), 7 + 2.8 * math.cos(t), 9.75), (0.5, 0.9, 0.2), 'dark',
                         r=(0, 0, -a) if a else None))
    parts.append(Part('needle', (7.75, 7, 9.8), (8.25, 10, 10.0), 'needle', r=(0, 0, -22.5), origin=(8, 7, 9.8)))
    parts += [box('pin', (8, 7, 10.0), (0.8, 0.8, 0.3), 'brass'),
              box('stem', (8, 13.2, 8), (1.6, 1.6, 1.6), 'brass'), box('crown', (8, 14.4, 8), (2.4, 1, 2.4), 'polished'),
              box('loop', (8, 15.6, 8), (3, 0.6, 0.8), 'brass'), box('loop', (6.8, 15.1, 8), (0.6, 1.4, 0.8), 'brass'),
              box('loop', (9.2, 15.1, 8), (0.6, 1.4, 0.8), 'brass'),
              box('probe', (2.6, 2.4, 8), (0.8, 4, 0.8), 'red_wire', r=(0, 0, 22.5)),
              box('probe', (13.4, 2.4, 8), (0.8, 4, 0.8), 'coil', r=(0, 0, -22.5))]
    return flat_item('energy_meter', parts, 'Medidor de energía')


def battery_portable():
    """Batería portátil: frasco de latón con aros de cobre, ventana de carga, tapón con borne y asa."""
    parts = tube('body', (8, 7, 8), 10, 3.2, 'brass', axis='y')
    parts += [box('window', (8, 7, 11.2), (2.6, 6.4, 0.4), 'charge_t1'),
              box('window_rim', (8, 10.6, 11.25), (3.6, 0.7, 0.4), 'polished'),
              box('window_rim', (8, 3.4, 11.25), (3.6, 0.7, 0.4), 'polished'),
              box('hoop', (8, 11.6, 8), (6.8, 0.8, 6.8), 'copper'), box('hoop', (8, 2.4, 8), (6.8, 0.8, 6.8), 'copper'),
              box('neck', (8, 12.8, 8), (3.4, 1.2, 3.4), 'brass'),
              box('stopper', (8, 13.9, 8), (4.2, 1, 4.2), 'walnut'),
              box('terminal', (8, 15, 8), (1.4, 1.2, 1.4), 'copper'),
              box('handle', (3.6, 7, 8), (0.8, 6, 0.8), 'iron'),
              box('handle', (4.2, 10, 8), (1.6, 0.8, 0.8), 'iron'), box('handle', (4.2, 4, 8), (1.6, 0.8, 0.8), 'iron')]
    return flat_item('battery_portable', parts, 'Batería portátil')


# ================================================================ materiales

DUSTS = {
    'dust_iron': ramp('#3a3d44', '#9aa0aa', '#eef2f6'),
    'dust_gold': ramp('#5a3a05', '#e0b028', '#fff4b0'),
    'dust_copper': ramp('#4a2010', '#c86a38', '#ffc8a0'),
    'dust_coal': ramp('#060608', '#22222a', '#4a4a54'),
    'dust_diamond': ramp('#0a4a52', '#4ad8d8', '#e8ffff'),
    'dust_obsidian': ramp('#08040e', '#2a1a40', '#6a4a9a'),
}
for _k, _r in DUSTS.items():
    mat(_k, 'skin', _r, cell=2)


def dust(ident):
    """Un montón de polvo con algún grano suelto."""
    m = ident
    return flat_item(ident, [
        box('pile', (8, 3.0, 8), (12, 2.0, 5), m), box('pile', (8.4, 4.8, 8), (9, 1.8, 4.4), m),
        box('pile', (7.8, 6.4, 8), (6, 1.6, 3.8), m), box('pile', (8.2, 7.8, 8), (3.2, 1.4, 3.2), m),
        box('grain', (2.6, 2.2, 9), (1, 1, 1), m), box('grain', (13.6, 2.4, 8.6), (1, 1, 1), m),
        box('grain', (12.4, 4.6, 9), (1, 1, 1), m),
    ])


def plate_metal():
    """Chapa de hierro remachada con una esquina doblada."""
    parts = [box('plate', (8, 8, 8), (12, 12, 1), 'iron_plate'),
             box('dog_ear', (12.6, 12.6, 8.8), (2.4, 2.4, 0.6), 'iron', r=(0, 0, 45))]
    parts += [box('rivet', (x, y, 8.7), (1, 1, 0.5), 'copper') for x in (3.4, 12.6) for y in (3.4, 9.4)]
    parts += [box('rivet', (3.4, 12.6, 8.7), (1, 1, 0.5), 'copper')]
    return flat_item('plate_metal', parts)


def gear():
    return flat_item('gear', cog_z((8, 8, 8), 6.2, 1.4, 'brass', teeth=12, hub='iron'))


def screw():
    """Perno de hierro con cabeza hexagonal de latón y tuerca."""
    parts = [box('head', (8, 13, 8), (4.6, 2, 2.4), 'brass'), box('head', (8, 13, 8), (3.2, 2, 3.6), 'brass'),
             box('shaft', (8, 7, 8), (1.8, 10, 1.8), 'iron'),
             box('nut', (8, 5, 8), (3.6, 1.6, 2.6), 'black_steel')]
    parts += [box('thread', (8, y, 8), (2.4, 0.5, 2.0), 'iron', r=(0, 0, 22.5)) for y in (3.0, 7.4, 9.0, 10.6)]
    return flat_item('screw', rotate_parts(parts, rot(z=-45), (8, 8, 8)))


def rod():
    """Varilla de hierro con virolas de latón y un moleteado en el centro."""
    parts = [box('rod', (8, 8, 8), (1.6, 15, 1.6), 'iron'), box('ferrule', (8, 15, 8), (2.4, 1.4, 2.4), 'brass'),
             box('ferrule', (8, 1, 8), (2.4, 1.4, 2.4), 'brass'), box('knurl', (8, 8, 8), (2.2, 3, 2.2), 'black_steel')]
    return flat_item('rod', rotate_parts(parts, rot(z=-45), (8, 8, 8)))


def wire():
    """Bobina de hilo de cobre en un carrete de nogal con cubo de hierro."""
    return flat_item('wire', [
        box('flange', (8, 13.4, 8), (12, 1.6, 5), 'walnut'), box('flange', (8, 2.6, 8), (12, 1.6, 5), 'walnut'),
        box('windings', (8, 8, 8), (9, 9.2, 4.2), 'coil'),
        *[box('turn', (8, y, 8), (9.4, 0.7, 4.6), 'copper') for y in (4.6, 6.8, 9.2, 11.4)],
        box('hub', (8, 8, 10.5), (2.2, 2.2, 0.6), 'iron'),
        box('loose', (13.4, 5.2, 9), (3.4, 0.7, 0.7), 'copper', r=(0, 0, -22.5)),
        box('loose', (14.8, 3.6, 9), (0.7, 2, 0.7), 'copper'),
    ])


def coil():
    """Bobina de cobre sobre núcleo de hierro, con tapas de latón y bornes."""
    parts = [box('core', (8, 8, 8), (14, 2.4, 2.4), 'iron'),
             box('cap', (3.2, 8, 8), (1, 6.4, 5), 'brass'), box('cap', (12.8, 8, 8), (1, 6.4, 5), 'brass')]
    parts += [box('turn', (x, 8, 8), (0.8, 5.2, 4.2), 'coil') for x in (4.4, 5.6, 6.8, 8.0, 9.2, 10.4, 11.6)]
    parts += [box('lead', (3.2, 12, 8), (0.6, 1.8, 0.6), 'copper'), box('lead', (12.8, 12, 8), (0.6, 1.8, 0.6), 'copper')]
    return flat_item('coil', parts)


def circuit_basic():
    """Módulo de relojería: placa de latón grabado con dos engranajes engranados y un hilo de cobre."""
    parts = [box('plate', (8, 8, 8), (13, 11, 1), 'brass_engraved')]
    parts += cog_z((6, 8.6, 9.0), 3.0, 0.8, 'copper', teeth=8, hub='iron')
    parts += cog_z((10.6, 6.4, 9.0), 2.0, 0.8, 'iron', teeth=8, hub='brass')
    parts += [box('wire', (10.8, 11.6, 8.7), (4.4, 0.6, 0.4), 'copper'),
              box('wire', (13, 9.4, 8.7), (0.6, 4.4, 0.4), 'copper')]
    parts += bolts_z([(2.2, 3.2), (13.8, 3.2), (2.2, 12.8), (13.8, 12.8)])
    return flat_item('circuit_basic', parts)


def bolts_z(points, z=8.75):
    return [box('bolt', (u, v, z), (0.8, 0.8, 0.5), 'rivet') for u, v in points]


def circuit_advanced():
    """Escape de relojería: placa de acero pavonado, tren de engranajes de latón y una válvula de vacío."""
    parts = [box('plate', (8, 8, 8), (13, 11, 1), 'black_plate')]
    parts += cog_z((5.4, 8.6, 9.0), 2.6, 0.8, 'brass', teeth=8, hub='polished')
    parts += cog_z((9.4, 6.0, 9.0), 1.8, 0.8, 'polished', teeth=8, hub='brass')
    parts += [box('tube_socket', (11.2, 10.4, 9.0), (2.4, 1.2, 1.6), 'brass'),
              box('tube_bulb', (11.2, 12.2, 9.0), (1.8, 2.6, 1.6), 'bulb_amber'),
              box('tube_tip', (11.2, 13.7, 9.0), (0.6, 0.4, 0.6), 'brass')]
    parts += bolts_z([(2.2, 3.2), (13.8, 3.2), (2.2, 12.8)])
    return flat_item('circuit_advanced', parts)


def casing(ident, frame, faces, extra=()):
    """Carcasa: la cáscara de las máquinas en pequeño, con cantoneras."""
    parts = shell(frame, faces, lo=3, hi=13, bar=1.4)
    parts += [box('corner', (x, y, z), (1.8, 1.8, 1.8), 'rivet') for x in (3, 13) for y in (3, 13) for z in (3, 13)]
    return obj_item(ident, parts + list(extra))


def casing_basic():
    return casing('casing_basic', 'iron', {**sides('walnut'), 'up': 'walnut_end', 'down': 'walnut_end'})


def casing_industrial():
    gear_face = [p for p in cog_z((8, 8, 13.3), 2.6, 0.6, 'brass', teeth=8, hub='polished')]
    return casing('casing_industrial', 'brass_trim', {**sides('black_plate'), 'up': 'black_plate',
                                                       'down': 'black_plate'}, gear_face)


def casing_advanced():
    window = ('polished_engraved', [(6, 5, 10, 11, 'aether_crystal')])
    return casing('casing_advanced', 'polished', {**sides(window), 'up': 'polished_engraved',
                                                  'down': 'polished_engraved'})


def ingot(ident, m, top=None, extra=()):
    """Lingote en 3/4: base ancha y tapa más estrecha, con su sello."""
    parts = [box('base', (8, 6, 8), (13, 3.2, 6), m), box('top', (8, 8.4, 8), (10.4, 1.6, 4.2), top or m)]
    return obj_item(ident, parts + list(extra))


mat('steel_bar', 'metal', ramp('#16191f', '#4c5462', '#b8c2ce'))
mat('bronze_bar', 'metal', ramp('#3a2008', '#a8742e', '#f6d29a'))
mat('conductive_bar', 'metal', ramp('#4a1406', '#d0582a', '#ffd0a0'))
mat('reinforced_bar', 'plate', ramp('#101318', '#3e4652', '#9aa4b2'), panel=6)
mat('ender_bar', 'metal', ramp('#04201c', '#127a68', '#7af0d0'))


def materials():
    stamp = lambda m: [box('stamp', (8, 9.25, 8), (3, 0.2, 1.6), m)]
    return [dust(k) for k in DUSTS] + [
        plate_metal(), gear(), screw(), rod(), wire(), coil(), circuit_basic(), casing_basic(),
        ingot('ingot_steel', 'steel_bar', extra=stamp('brass')),
        ingot('ingot_bronze', 'bronze_bar', extra=stamp('copper')),
        ingot('alloy_conductive', 'conductive_bar', extra=[box('wrap', (x, 6.2, 8), (0.7, 3.6, 6.4), 'brass')
                                                           for x in (4.6, 11.4)]),
        ingot('alloy_reinforced', 'reinforced_bar', top='black_steel',
              extra=[box('band', (x, 6, 8), (1, 3.6, 6.4), 'iron') for x in (3.6, 12.4)]
              + [box('rivet', (x, 6, 11.15), (0.7, 0.7, 0.3), 'rivet') for x in (3.6, 12.4)]),
        plate_industrial(), circuit_advanced(), motor(), piston_industrial(), cell_component(), electronic_component(),
        casing_industrial(),
        processor('processor', 'bulb_amber', 'brass_engraved', 'copper'),
        processor('processor_advanced', 'aether_gem', 'polished_engraved', 'brass'), casing_advanced(),
        crystal_energy(),
        ingot('alloy_ender', 'ender_bar', extra=[box('vein', (8, 6, 11.05), (9, 0.6, 0.2), 'aether'),
                                                 box('vein', (8, 9.25, 8), (6, 0.2, 0.6), 'aether')]),
    ]


def plate_industrial():
    """Plancha de acero pavonado con marco de latón grabado y pernos."""
    parts = [box('plate', (8, 8, 8), (12.4, 12.4, 1.4), 'black_plate')]
    parts += [box('frame', (8, y, 8.85), (12.4, 1, 0.3), 'brass_trim') for y in (2.3, 13.7)]
    parts += [box('frame', (x, 8, 8.85), (1, 10.4, 0.3), 'brass_trim') for x in (2.3, 13.7)]
    parts += [box('bolt', (x, y, 9.1), (1.2, 1.2, 0.5), 'polished') for x in (2.3, 13.7) for y in (2.3, 13.7)]
    return flat_item('plate_industrial', parts)


def motor():
    """Motor de vapor: cilindro de acero pavonado con aros de latón, volante de inercia y biela."""
    parts = tube('cylinder', (6.6, 7.6, 8), 8, 3.2, 'black_steel', axis='x')
    parts += [box('hoop', (x, 7.6, 8), (0.8, 6.8, 6.8), 'brass') for x in (3.4, 9.8)]
    parts += [box('foot', (6.6, 3.6, 8), (9, 1, 6), 'iron'), box('shaft', (11.4, 7.6, 8), (2.4, 1.2, 1.2), 'iron')]
    wheel = cog_z((13, 7.6, 8), 3.4, 1.0, 'brass', teeth=10, hub='iron')
    parts += rotate_parts(wheel, rot(y=90), (13, 7.6, 8))
    return obj_item('motor', parts)


def piston_industrial():
    """Pistón: cilindro de latón con bridas pavonadas, vástago y cabeza remachada."""
    parts = tube('cylinder', (8, 5.4, 8), 6.4, 3.6, 'brass', axis='y')
    parts += [box('flange', (8, y, 8), (8.6, 0.8, 8.6), 'black_steel') for y in (2.4, 8.4)]
    parts += [box('rod', (8, 10.4, 8), (1.8, 3.6, 1.8), 'iron'), box('head', (8, 12.8, 8), (8, 1.4, 8), 'black_steel')]
    parts += [box('bolt', (x, 13.6, z), (0.8, 0.4, 0.8), 'brass') for x in (5, 11) for z in (5, 11)]
    return obj_item('piston_industrial', parts)


def cell_component():
    """Botella de Leyden: tarro de vidrio con lámina de cobre, tapa de latón y la varilla con su bola."""
    parts = tube('jar', (8, 6.4, 8), 9, 3.2, 'jar_glass', axis='y')
    parts += [box('foil', (8, 4.4, 8), (6.8, 4.4, 6.8), 'copper'),
              box('lid', (8, 11.2, 8), (6.4, 0.8, 6.4), 'brass'),
              box('rod', (8, 12.8, 8), (0.7, 2.6, 0.7), 'brass'), box('ball', (8, 14.6, 8), (1.8, 1.8, 1.8), 'polished')]
    return obj_item('cell_component', parts)


def electronic_component():
    """Válvula de vacío: ampolla de vidrio con filamento encendido sobre un zócalo de latón con patas."""
    parts = [box('filament', (8, 9.4, 8), (1, 4.4, 1), 'bulb_amber'),
             box('plate', (8, 9.4, 8), (3, 3.6, 0.4), 'iron')]
    parts += tube('bulb', (8, 9.6, 8), 7, 2.4, 'glass', axis='y')
    parts += [box('dome', (8, 13.5, 8), (2.8, 0.8, 2.8), 'glass'),
              box('base', (8, 5.2, 8), (5.6, 1.6, 5.6), 'brass'), box('base', (8, 4.2, 8), (4.4, 0.6, 4.4), 'black_steel')]
    parts += [box('pin', (x, 2.6, 8), (0.5, 2.6, 0.5), 'iron') for x in (6.4, 8, 9.6)]
    return flat_item('electronic_component', parts)


def processor(ident, core, plate, cog):
    """Procesador de relojería: placa grabada con patas de latón, un engranaje grande y su núcleo en el cubo."""
    parts = [box('plate', (8, 8, 8), (11, 11, 1.2), plate)]
    for k in range(4):
        c = 4.4 + 2.4 * k
        parts += [box('leg', (c, 1.9, 8), (0.8, 1.6, 0.6), 'brass'), box('leg', (c, 14.1, 8), (0.8, 1.6, 0.6), 'brass'),
                  box('leg', (1.9, c, 8), (1.6, 0.8, 0.6), 'brass'), box('leg', (14.1, c, 8), (1.6, 0.8, 0.6), 'brass')]
    parts += cog_z((8, 8, 9.0), 4.4, 0.8, cog, teeth=12, hub='black_steel')
    parts += [box('core', (8, 8, 9.5), (2.2, 2.2, 0.6), core), box('core', (8, 8, 9.5), (1.8, 1.8, 0.6), core,
                                                                  r=(0, 0, 45))]
    parts += bolts_z([(3.6, 3.6), (12.4, 3.6), (3.6, 12.4), (12.4, 12.4)], z=8.85)
    return flat_item(ident, parts)


def crystal_energy():
    """Cristal de éter en una garra de latón."""
    parts = [box('shard', (8, 9, 8), (3.4, 9, 3.4), 'aether_crystal', r=(0, 45, 0)),
             box('shard', (8, 14, 8), (2.4, 2.4, 2.4), 'aether_crystal', r=(45, 0, 0)),
             box('shard', (5, 7, 8), (2.2, 6, 2.2), 'aether_crystal', r=(0, 0, 22.5)),
             box('shard', (11, 6.6, 8), (2, 5, 2), 'aether_crystal', r=(0, 0, -22.5)),
             box('base', (8, 2.4, 8), (8, 1.4, 5), 'brass'), box('base', (8, 1.4, 8), (6, 0.8, 4), 'walnut')]
    parts += [box('claw', (x, 5, 8), (0.8, 4, 1), 'polished', r=(0, 0, 22.5 if x > 8 else -22.5)) for x in (4.6, 11.4)]
    return flat_item('crystal_energy', parts)


# ================================================================ bloques comprimidos
# Una textura pintada por base y un marco remachado que se oscurece con el nivel: latón pulido, latón, bronce,
# hierro y acero pavonado.

BASES = {
    'cobblestone': ('cobble', ramp('#3a3b3f', '#7d7f85', '#b4b6bb'), {'cell': 4}),
    'dirt': ('skin', ramp('#3a2414', '#7a5232', '#a8784e'), {'cell': 2}),
    'gravel': ('cobble', ramp('#4a4446', '#857c7c', '#bcb4b2'), {'cell': 2.6, 'spread': 1.8}),
    'sand': ('skin', ramp('#a89058', '#dccb92', '#f4ead0'), {'cell': 2}),
    'netherrack': ('cobble', ramp('#3a0e0e', '#7a2626', '#b04a44'), {'cell': 3, 'spread': 1.6}),
    'cobbled_deepslate': ('cobble', ramp('#16161a', '#3e3e46', '#6a6a74'), {'cell': 3.4}),
}
FRAME_LEVELS = (POLISHED, BRASS, ramp('#2e1a08', '#8a5a2a', '#d4a070'), IRON, BLACK_STEEL)
for _b, (_kind, _r, _kw) in BASES.items():
    mat('base_' + _b, _kind, _r, **_kw)
for _n, _r in enumerate(FRAME_LEVELS, 1):
    mat('frame_x%d' % _n, 'metal', _r)


def compressed(base, n):
    m, fm = 'base_' + base, 'frame_x%d' % n
    parts = shell(fm, {**sides(m), 'up': m, 'down': m})
    for side in ('north', 'south', 'east', 'west', 'up'):
        parts += on_side(side, [rel('rivet', u, v, 0.8, 0.8, 0.3, 'rivet') for u in (1, 15) for v in (1, 8, 15)])
    return Item('compressed_%s_x%d' % (base, n), parts, M, style='furniture', base=base, density=DENSITY)


# ================================================================ lista

def devices():
    out = []
    for gen in (gen_coal, solar_panel, gen_lava, gen_biomass):
        out += [gen(False), gen(True)]
    out += [energy_cell(), battery_bank(), accumulator_industrial(), charging_station()]
    for t in (1, 2, 3):
        out += cable_models(t)
    return out


def models():
    return devices() + [energy_meter(), battery_portable()] + materials() + [compressed(b, n) for b in BASES
                                                                              for n in range(1, 6)]
