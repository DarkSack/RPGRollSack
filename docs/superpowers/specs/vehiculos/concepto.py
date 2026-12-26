"""Lámina de concepto: vehículos mineros montados por piezas. Frente = +z, suelo y = 0, 16 = un bloque."""
import sys, math, os
from concurrent.futures import ProcessPoolExecutor
sys.dont_write_bytecode = True
sys.path.insert(0, 'C:/Users/Sack/.claude/skills/minecraft-models/scripts')
from mcmodel import *
from mcmodel.model import Model
from mcmodel.geom import rot, matmul
from mcmodel.render import render, centered
from PIL import Image, ImageDraw, ImageFont

def mats(paint):
    return {
        'body': material('plate', ramp(*paint), panel=14),
        'body2': material('metal', ramp(*paint)),
        'frame': material('plate', ramp('#15171b', '#3b4149', '#7d8792'), panel=10),
        'steel': material('metal', ramp('#22262d', '#77818d', '#dfe6ee')),
        'bright': material('metal', ramp('#5d6671', '#b9c3ce', '#ffffff')),
        'copper': material('metal', ramp('#4a2110', '#b8683a', '#f3b98a')),
        'rubber': material('flat', ramp('#0d0e10', '#1e2023', '#34373c')),
        'black': material('flat', ramp('#0b0b0d', '#17181b', '#2a2c30')),
        'yellow': material('flat', ramp('#a86f00', '#f2b21a', '#ffd95c')),
        'glass': material('metal', ramp('#0f2c3a', '#2f7d9c', '#a9ecff')),
        'lamp': material('flat', ramp('#fff0b0', '#fffbe0', '#ffffff'), glow=15),
        'cell': material('energy', ramp('#003a4a', '#12c8e8', '#c8fbff'), glow=13),
        'hot': material('energy', ramp('#4a0a00', '#ff6a18', '#ffe6a0'), glow=12),
        'violet': material('energy', ramp('#2a0050', '#a040ff', '#f0d0ff'), glow=14),
    }

def both(parts):
    return list(parts) + [mirror(p) for p in parts]

def wheel(x, z, r, w):
    p = tube('tire', (x, r, z), w, r, 'rubber', axis='x', round=True)
    for i in range(10):
        a = i * 36
        p.append(box('lug', (x, r + (r + .1) * math.cos(math.radians(a)), z + (r + .1) * math.sin(math.radians(a))),
                     (w + .5, 1.3, 1.9), 'black', r=(a, 0, 0)))
    s = 1 if x > 0 else -1
    p += tube('hub', (x + s * .6, r, z), w, r * .56, 'body2', axis='x', round=True)
    p += tube('axle', (x + s * 1.1, r, z), w, r * .24, 'bright', axis='x', round=True)
    return p

def wheels(xs, zs, r, w):
    return [q for z in zs for x in (xs, -xs) for q in wheel(x, z, r, w)]

def track(x, z0, z1, h, w):
    L, zc = z1 - z0, (z0 + z1) / 2
    p = [box('t', (x, h / 2, zc), (w - 1, h - 2.4, L - h), 'frame')]
    for z in (z0 + h / 2, z1 - h / 2):
        p += tube('sprocket', (x, h / 2, z), w - .6, h / 2 - 1, 'steel', axis='x', round=True)
    n = int((L - h) / 3.2)
    for i in range(n + 1):
        z = z0 + h / 2 + (L - h) * i / n
        for y in (.7, h - .7):
            p.append(box('link', (x, y, z), (w, 1.4, 2.5), 'black'))
    for z, s in ((z1 - h / 2, 1), (z0 + h / 2, -1)):
        for a in (30, 60, 90, 120, 150):
            c, d = math.cos(math.radians(a)), math.sin(math.radians(a))
            p.append(box('link', (x, h / 2 + (h / 2 - .7) * c, z + s * (h / 2 - .7) * d), (w, 1.4, 2.5), 'black', r=(s * a, 0, 0)))
    k = max(2, int((L - h) / (h * .75)))
    o = 1 if x > 0 else -1
    for i in range(k):
        z = z0 + h * .75 + (L - 1.5 * h) * i / max(1, k - 1)
        p += tube('road', (x + o * .6, h * .42, z), w - .4, h * .27, 'body2', axis='x', round=True)
    return p

def tracks(x, z0, z1, h, w):
    return track(x, z0, z1, h, w) + track(-x, z0, z1, h, w)

def drill(x, y, z, r, L, mat='bright', groove='steel', ring_mat='yellow', steps=7):
    p = tube('collar', (x, y, z + 1.5), 3, r * 1.1, 'frame', axis='z')
    p += tube('ring', (x, y, z + 3.4), 1.2, r * 1.14, ring_mat, axis='z')
    for i in range(steps):
        t = i / steps
        rr = r * (1 - t) ** .85
        p += tube('cone', (x, y, z + 4 + L * (t + .5 / steps)), L / steps + .3, max(.5, rr * .86), groove, axis='z', round=True)
    m = steps * 5
    for i in range(m):
        t = i / m
        rr = r * (1 - t) ** .85
        for q in (0, 180):
            a = t * 900 + q
            ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
            p.append(box('flute', (x + rr * .9 * ca, y + rr * .9 * sa, z + 4 + L * t), (max(.9, rr * .42), max(1, rr * .5), max(1.1, L / m * 1.9)), mat, r=(0, 0, a)))
    p.append(box('tip', (x, y, z + 4 + L), (1, 1, 2.4), mat, r=(0, 0, 45)))
    return p

def hazard(y, z, half, h=1.6):
    n = int(half * 2 / 2)
    return [box('hz', (-half + 1 + 2 * i, y, z), (2, h, .8), 'yellow' if i % 2 else 'black') for i in range(n)]

def cab(z, y, w, h, d, roof='body', lamps=4):
    p = [box('floor', (0, y + 1, z), (w, 2, d), 'frame'),
         box('glass', (0, y + h * .5 + 1, z), (w - 1.6, h - 3, d - 1.6), 'glass'),
         box('sill', (0, y + h * .28, z), (w + .2, h * .3, d + .2), 'body')]
    for sx in (-1, 1):
        for sz in (-1, 1):
            p.append(box('pillar', (sx * (w / 2 - .7), y + h / 2, z + sz * (d / 2 - .7)), (1.5, h, 1.5), 'frame'))
    p += bevel('roof', (0, y + h + .8, z), (w + 2, 2.2, d + 2.4), roof, edge=.6)
    for i in range(lamps):
        x = (i - (lamps - 1) / 2) * (w / lamps)
        p += [box('lh', (x, y + h + 2.8, z + d / 2 - .4), (2.6, 2.4, 1.8), 'black'),
              box('l', (x, y + h + 2.8, z + d / 2 + .7), (1.9, 1.7, .6), 'lamp')]
    return p

def grille(x, y, z, w, h, n=5):
    p = [box('gr', (x, y, z), (w, h, .6), 'black')]
    return p + [box('bar', (x, y - h / 2 + h * (i + .5) / n, z - .4), (w - .8, h / n * .45, .6), 'steel') for i in range(n)]

def exhaust(x, y, z, h):
    return both(tube('ex', (x, y + h / 2, z), h, 1.1, 'steel', axis='y', round=True) + tube('cap', (x, y + h, z), 1.4, 1.5, 'copper', axis='y', round=True))

def tank(x, y, z, L, r, cap='cell'):
    p = tube('tank', (x, y, z), L, r, 'body2', axis='z', round=True)
    for dz in (-L * .32, L * .32):
        p += tube('strap', (x, y, z + dz), 1.2, r * 1.09, 'frame', axis='z', round=True)
    return both(p + [box('gauge', (x + r, y, z), (.7, r * .7, L * .36), cap)])

def crate(z, y, w, h, d, ore=True):
    p = bevel('box', (0, y + h / 2, z), (w, h, d), 'body', edge=.6)
    for sx in (-1, 1):
        p += [box('rib', (sx * w / 2, y + h / 2, z + k * d / 3), (1.2, h + .4, 1.6), 'frame') for k in (-1, 0, 1)]
    p.append(box('rim', (0, y + h, z), (w + 1, 1.2, d + 1), 'frame'))
    if ore:
        import random
        rnd = random.Random(4)
        for i in range(16):
            s = rnd.uniform(2.2, 4)
            p.append(box('ore', (rnd.uniform(-w / 2 + 2.5, w / 2 - 2.5), y + h + .8, z + rnd.uniform(-d / 2 + 2.5, d / 2 - 2.5)), (s, s, s),
                         rnd.choice(['steel', 'copper', 'frame', 'cell', 'copper']), r=(rnd.uniform(0, 45), rnd.uniform(0, 45), 0)))
    return p

def scanner(x, y, z, k=1.0):
    return (tube('mast', (x, y + 3 * k, z), 6 * k, .8 * k, 'steel', axis='y')
            + [box('dish', (x, y + 7 * k, z + .6), (8 * k, 5 * k, 1.2), 'frame', r=(-18, 25, 0)),
               box('dish2', (x + .4, y + 7 * k, z + 1.3), (6.6 * k, 3.7 * k, .8), 'cell', r=(-18, 25, 0))])

def armor(x, y, z0, z1, h):
    n = max(2, int((z1 - z0) / 11))
    p = []
    for i in range(n):
        d = (z1 - z0) / n
        z = z0 + d * (i + .5)
        p += [box('pl', (x, y, z), (1.6, h, d - .8), 'steel', r=(0, 0, 8))] + rivets('rv', (x + .9, y + h * .3, z - d * .3), (x + .9, y + h * .3, z + d * .3), 3, 'bright', size=.8)
    return both(p)

# ------------------------------------------------------------------ los vehículos
YEL = ('#5a3a00', '#d8941a', '#ffd873'); ORA = ('#4a1c00', '#cf5a16', '#ffb077'); RED = ('#3d0a0a', '#a82a22', '#f08a70')
GRN = ('#12301c', '#3f8a52', '#a8e0ac'); BLU = ('#0c2238', '#2f6aa0', '#a8d6f4'); WHT = ('#3a3f4a', '#aab4c2', '#ffffff')

def light(big=False):
    y = 6
    p = bevel('chassis', (0, y + 3, 0), (15, 5, 32), 'frame', edge=.6)
    p += bevel('hood', (0, y + 8, 10), (14, 7, 11), 'body', edge=.8)
    p += cab(-2, y + 5, 14, 14, 12, lamps=4 if big else 2) + hazard(y + 1.6, 16.2, 7)
    p += bevel('engine', (0, y + 9, -12), (13, 8, 8), 'body', edge=.6) + grille(0, y + 9, -16.2, 9, 5)
    if not big:
        p += wheels(9.6, (-10, 10), 5.6, 4.6) + drill(0, y + 6.5, 15.5, 5.2, 14)
        p += exhaust(5, y + 12, -12, 7)
        return p
    p += tracks(10.8, -19, 18, 11, 6) + drill(0, y + 7, 16, 8.6, 22, ring_mat='hot')
    p += tank(9.4, y + 11.5, -3, 14, 2.5) + crate(-20.5, y + 3, 15, 10, 9) + scanner(-3, y + 21.5, -3) + exhaust(6, y + 12, -13, 11)
    p += armor(8, y + 8, 5, 16, 6)
    return p

def industrial():
    y = 8
    p = bevel('chassis', (0, y + 3.5, 0), (20, 6, 50), 'frame', edge=.8) + bevel('nose', (0, y + 11, 17), (19, 11, 15), 'body', edge=1)
    p += cab(3, y + 7, 18, 17, 13) + bevel('engine', (0, y + 12, -9), (18, 11, 11), 'body', edge=.8)
    p += crate(-20.5, y + 6, 20, 11, 12) + wheels(13, (-18, 0, 18), 7.6, 6)
    p += drill(0, y + 10, 24, 9, 24) + hazard(y + 2.5, 25.3, 10, 2) + exhaust(7, y + 17, -9, 10) + tank(11, y + 11.5, 9.5, 13, 2.3)
    return p

def heavy():
    y = 9
    p = bevel('chassis', (0, y + 5, -2), (26, 9, 62), 'frame', edge=1) + bevel('nose', (0, y + 16, 19), (28, 17, 20), 'body', edge=1.4)
    p += cab(1, y + 10, 21, 20, 14) + bevel('engine', (0, y + 17, -16), (27, 15, 19), 'body', edge=1.2) + grille(0, y + 16, -26, 19, 10, 7)
    p += tracks(18.5, -35, 30, 17, 9.5) + drill(0, y + 14, 29, 15.5, 36, steps=9) + armor(14.8, y + 17, 9, 29, 13) + armor(14.2, y + 17, -26, -7, 11)
    p += exhaust(9, y + 24, -13, 14) + exhaust(9, y + 24, -20, 11) + hazard(y + 3, 29.4, 13, 3)
    p += both([box('hose', (11, y + 24, 6), (1.8, 1.8, 26), 'copper'), box('heat', (13.7, y + 17, -16.5), (.8, 5, 9), 'hot')])
    return p

def excavator():
    y = 11
    p = bevel('chassis', (0, y + 5, -6), (30, 9, 64), 'frame', edge=1) + tracks(21, -42, 26, 18, 11)
    p += bevel('house', (0, y + 17, -8), (30, 15, 26), 'body', edge=1.2) + crate(-31, y + 9, 30, 18, 20)
    p += [q for q in move_parts(cab(8, y + 10, 14, 17, 13, lamps=3), (-7, 0, 6))]
    # Cabezal ancho: tambor de corte con púas y cinta
    for s in (-1, 1):
        p += [box('arm', (s * 11, y + 7, 30), (4, 5, 30), 'body2', r=(14, 0, 0)), box('ram', (s * 11, y + 13, 24), (2, 2, 18), 'bright', r=(24, 0, 0))]
    p += tube('drum', (0, 11, 46), 46, 8.4, 'steel', axis='x', round=True)
    for i in range(15):
        x = -21 + 3 * i
        for q in range(5):
            a = math.radians(q * 72 + i * 24)
            p.append(box('pick', (x, 11 + 9.6 * math.cos(a), 46 + 9.6 * math.sin(a)), (1.6, 3.6, 1.6), 'yellow' if q % 2 else 'bright', r=(math.degrees(a), 0, 0)))
    p += [box('shield', (0, 20.5, 40), (48, 1.6, 15), 'body', r=(20, 0, 0))] + [mirror(q) if s else q for s in (0, 1) for q in tube('capd', (23.8, 11, 46), 1.8, 9.4, 'frame', axis='x', round=True)]
    p += [box('belt', (9, y + 13, 14), (9, 2, 34), 'black', r=(-16, 0, 0))] + exhaust(11, y + 24, -16, 12) + hazard(y + 2, 26.4, 15, 3)
    return p

def explorer():
    y = 11
    p = bevel('chassis', (0, y + 2.5, 0), (17, 4.5, 46), 'frame', edge=.6) + bevel('hood', (0, y + 8, 17), (18, 8, 13), 'body', edge=1)
    p += cab(1, y + 4, 19, 15, 19, lamps=5) + bevel('rear', (0, y + 9, -16), (19, 10, 13), 'body', edge=1)
    p += wheels(15, (-15, 15), 9.6, 8) + scanner(0, y + 21.5, -4, 1.35)
    for s in (-1, 1):
        p += [box('fend', (s * 14, y + 8.8, z), (10, 1.5, 17), 'body2') for z in (-15, 15)]
        p += [box('susp', (s * 9.5, y + 1, z), (2, 9, 2), 'copper', r=(0, 0, s * 35)) for z in (-15, 15)]
        p += [box('headh', (s * 6, y + 8.5, 23.8), (4, 4, 1.2), 'black'), box('head', (s * 6, y + 8.5, 24.5), (3, 3, .7), 'lamp')]
    p += tube('bull', (0, y + 3.5, 25.5), 18, 1.2, 'steel', axis='x') + [box('kit', (0, y + 16, -16), (14, 5, 10), 'frame'), box('cells', (0, y + 18.8, -16), (10, .8, 6), 'cell')]
    p += tube('winch', (0, y + 1, 25), 8, 1.9, 'copper', axis='x', round=True)
    return p

def special():
    y = 10
    p = bevel('chassis', (0, y + 4, -2), (22, 7, 54), 'frame', edge=1) + bevel('nose', (0, y + 13, 16), (22, 13, 17), 'body', edge=1.6)
    p += cab(0, y + 8, 18, 15, 13, lamps=2) + tracks(15.5, -29, 25, 14, 8)
    p += drill(0, y + 12, 24, 10.5, 28, mat='violet', groove='frame', ring_mat='violet', steps=8)
    p += drill(14.5, y + 15, 17, 3.8, 14, ring_mat='cell', steps=5) + drill(-14.5, y + 15, 17, 3.8, 14, ring_mat='cell', steps=5)
    p += both([box('pod', (14, y + 15, 12), (6, 7, 12), 'body2')])
    p += tube('reactor', (0, y + 16, -16), 20, 8, 'body2', axis='z', round=True)
    for z in (-23, -18.5, -14, -9.5):
        p += tube('coil', (0, y + 16, z), 1.8, 8.8, 'cell', axis='z', round=True)
    p += scanner(6, y + 24, 1, 1.1)
    for s in (-1, 1):
        p += [box('fin', (s * (11 + .1 * i), y + 17, -24 + 3.2 * i), (4.5, 13, .9), 'bright') for i in range(6)]
    return p

SHEET = [('1 · Perforadora ligera', 'T1 · ruedas · túnel 2×2', light(), YEL), ('2 · Perforadora industrial', 'T2 · 6 ruedas · túnel 3×3', industrial(), ORA),
         ('3 · Perforadora pesada', 'T3 · orugas · túnel 5×5', heavy(), RED), ('4 · Excavadora minera', 'T3 · tambor · galería 7×5', excavator(), GRN),
         ('5 · Explorador subterráneo', 'T2 · conducción libre · escáner', explorer(), BLU), ('6 · Perforadora especializada', 'T4 · tres taladros · refrigerada', special(), WHT)]
MOD = [('De serie', 'Ruedas y taladro pequeño', light(), YEL), ('Con módulos', 'Orugas, taladro industrial, depósitos, contenedor, escáner y blindaje', light(True), YEL)]

def draw(job):
    parts, paint, side, yaw = job
    m = Model('v', parts, mats(paint), 1.5)
    m.finish(max_side=1024)
    c, w = centered(m)
    k = w[2] * .80
    img = render(c, side, view=matmul(rot(x=24), rot(y=yaw)), window=(8 - k / 2, 8 - k / 2, k), use_gui=False, ss=2)
    flat = bytes(v for row in img for p in row for v in p)
    return side, flat, len(parts)

if __name__ == '__main__':
    F = lambda s, b=False: ImageFont.truetype('C:/Windows/Fonts/' + ('segoeuib.ttf' if b else 'segoeui.ttf'), s)
    side = int(sys.argv[1]) if len(sys.argv) > 1 else 300
    jobs = [(p, c, side, -38) for _, _, p, c in SHEET] + [(p, c, side, -38) for _, _, p, c in MOD]
    with ProcessPoolExecutor(4) as ex:
        out = list(ex.map(draw, jobs))
    ims = [Image.frombytes('RGBA', (s, s), b) for s, b, _ in out]
    print('cubos', [n for _, _, n in out])
    def page(items, imgs, cols, title, path):
        pad, top, cap = 24, 70, 62
        rows = (len(items) + cols - 1) // cols
        W, H = pad + cols * (side + pad), top + rows * (side + cap + pad)
        im = Image.new('RGB', (W, H), '#1b1e24'); d = ImageDraw.Draw(im)
        d.text((pad, 18), title, font=F(26, True), fill='#f2b21a')
        for i, ((n, s, _, _), g) in enumerate(zip(items, imgs)):
            x, y = pad + (i % cols) * (side + pad), top + (i // cols) * (side + cap + pad)
            d.rounded_rectangle((x, y, x + side, y + side + cap), 10, fill='#272b33')
            im.paste(g, (x, y), g)
            d.text((x + 14, y + side + 4), n, font=F(18, True), fill='#ffffff')
            f = F(14)
            while d.textlength(s, font=f) > side - 24: f = F(f.size - 1)
            d.text((x + 14, y + side + 32), s, font=f, fill='#aab4c2')
        im.save(path)
    page(SHEET, ims[:6], 3, 'RPGRoll Machines · vehículos industriales (concepto)', 'catalogo.png')
    page(MOD, ims[6:], 2, 'El mismo vehículo con otras piezas (concepto)', 'modular.png')
