"""Vistas previas de armas.py: iconos, tres cuartos y el arma en la mano, con las transformaciones del cliente 26.1.2.

La mano en primera persona copia ItemInHandRenderer (brazo quieto y guardia) y la de tercera, ItemInHandLayer.
"""
import math

from PIL import Image, ImageDraw

from mcmodel.geom import FACES
from mcmodel.paint import png_bytes, sheet
from mcmodel.render import render, three_quarter

LIGHT = (0.35, 0.8, 0.49)


def mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def move(x, y, z):
    return [[1, 0, 0, x], [0, 1, 0, y], [0, 0, 1, z], [0, 0, 0, 1]]


def grow(x, y, z):
    return [[x, 0, 0, 0], [0, y, 0, 0], [0, 0, z, 0], [0, 0, 0, 1]]


def turn(axis, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return {'x': [[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]],
            'y': [[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]],
            'z': [[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]}[axis]


def chain(*ms):
    out = ms[0]
    for m in ms[1:]:
        out = mul(out, m)
    return out


def at(m, p):
    return [sum(m[i][j] * v for j, v in enumerate((*p, 1))) for i in range(3)]


def display(d):
    (rx, ry, rz), t, s = d['rotation'], d['translation'], d['scale']
    return chain(move(*[v / 16 for v in t]), turn('x', rx), turn('y', ry), turn('z', rz), grow(*s), move(-0.5, -0.5, -0.5), grow(1 / 16, 1 / 16, 1 / 16))


def faces(it, m):
    """(esquinas en el mundo, color medio) de cada cara."""
    for i, p in enumerate(it.parts):
        for f in FACES:
            if f in p.hide or (i, f) not in it.uv:
                continue
            a, b, c = p.face_corners(f)
            quad = [a, b, [b[k] + c[k] - a[k] for k in range(3)], c]
            x, y, w, h = it.uv[(i, f)]
            px = [t for row in it.frames[0][y:y + h] for t in row[x:x + w] if t[3] > 127]
            if px:
                yield [at(m, v) for v in quad], [sum(t[k] for t in px) / len(px) for k in range(3)], bool(p.light)


def cuboid(m, lo, hi, color):
    c = [(x, y, z) for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])]
    for q in ((0, 1, 3, 2), (4, 5, 7, 6), (0, 1, 5, 4), (2, 3, 7, 6), (0, 2, 6, 4), (1, 3, 7, 5)):
        yield [at(m, [v / 16 for v in c[i]]) for i in q], color, False


def paint(quads, project, size, back):
    img = Image.new('RGB', (size[0] * 2, size[1] * 2), back)
    d = ImageDraw.Draw(img)
    for quad, color, glow in sorted(quads, key=lambda q: sum(v[2] for v in q[0])):
        u, v = ([quad[1][k] - quad[0][k] for k in range(3)], [quad[3][k] - quad[0][k] for k in range(3)])
        n = [u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]]
        norm = math.sqrt(sum(a * a for a in n)) or 1
        lum = 1.05 if glow else 0.5 + 0.55 * abs(sum(a * b for a, b in zip(n, LIGHT))) / norm
        points = [project(p) for p in quad]
        if all(points):
            d.polygon(points, fill=tuple(min(255, int(ch * lum)) for ch in color))
    return img.resize(size, Image.LANCZOS)


def first_person(it, pose, blocking, size=(264, 150)):
    w, h = size[0] * 2, size[1] * 2
    m = move(0.56, -0.52, -0.72)
    if blocking:  # la guardia de un arma que no es un escudo
        m = chain(m, move(-0.14142136, 0.08, 0.14142136), turn('x', -102.25), turn('y', 13.365), turn('z', 78.05))
    f = 1 / math.tan(math.radians(35))

    def project(p):
        return None if p[2] > -0.05 else (w / 2 + p[0] * f / -p[2] * h / 2, h / 2 - p[1] * f / -p[2] * h / 2)

    return paint(list(faces(it, chain(m, display(pose['firstperson_righthand'])))), project, size, (108, 140, 176))


ARMS = {'quieto': (-18, 0, 0), 'guardia': (-54, -30, 0), 'arco': (-90, -6, 0), 'ballesta': (-88, -18, 0)}


def third_person(it, pose, arm, yaw, side=150):
    """Un muñeco de Steve con el arma; el modelo del juego va cabeza abajo, de ahí el grow(-1, -1, 1)."""
    rx, ry, rz = ARMS[arm]
    world = chain(turn('x', 12), turn('y', yaw), grow(-1, -1, 1), move(0, -0.75, 0))
    a = chain(world, move(-5 / 16, 2 / 16, 0), turn('z', rz), turn('y', ry), turn('x', rx))
    skin, shirt, pants = (190, 140, 110), (60, 150, 160), (70, 70, 140)
    quads = [*cuboid(world, (-4, -8, -4), (4, 0, 4), skin), *cuboid(world, (-4, 0, -2), (4, 12, 2), shirt), *cuboid(world, (-4, 12, -2), (4, 24, 2), pants),
             *cuboid(world, (4, 0, -2), (8, 12, 2), skin), *cuboid(a, (-3, -2, -2), (1, 10, 2), skin), *cuboid(world, (-9, 24, -9), (9, 24.2, 9), (90, 120, 70))]
    hand = chain(a, turn('x', -90), turn('y', 180), move(1 / 16, 0.125, -0.625), display(pose['thirdperson_righthand']))
    quads += faces(it, hand)
    n = side * 2
    return paint(quads, lambda p: (n / 2 + p[0] * n / 4.2, n / 2 - p[1] * n / 4.2), (side, side), (150, 170, 190))


def row(images):
    out = Image.new('RGB', (sum(im.width + 4 for im in images), images[0].height + 4), (30, 30, 36))
    x = 0
    for im in images:
        out.paste(im, (x, 0))
        x += im.width + 4
    return out


def sheets(items, out, guards):
    """`guards`: las armas cuya familia bloquea."""
    out.mkdir(parents=True, exist_ok=True)
    (out / 'iconos.png').write_bytes(png_bytes(sheet([render(it, 64) for it in items], cols=10)))
    (out / 'modelos.png').write_bytes(png_bytes(sheet([three_quarter(it, 110) for it in items], cols=8)))
    hands(items, out, guards)


def hands(items, out, guards):
    """Por arma: primera persona, tercera de frente y de lado y, si bloquea, las dos en guardia."""
    rows = []
    for it in items:
        shield = bool(it.children)
        up = {**it.display, **next(iter(it.children.values()), {})}
        arm = 'ballesta' if 'crossbow' in it.id else 'arco' if 'pulling' in it.id else 'quieto'
        images = [first_person(it, it.display, False), third_person(it, it.display, arm, 145), third_person(it, it.display, arm, 90)]
        if shield or it.id in guards:
            images += [first_person(it, up, not shield), third_person(it, up, 'guardia', 145)]
        rows.append(row(images))
    for n in range(0, len(rows), 16):
        part = rows[n:n + 16]
        img = Image.new('RGB', (1000 * 2, 154 * 8), (30, 30, 36))
        for i, r in enumerate(part):
            img.paste(r, (i // 8 * 1000, i % 8 * 154))
        img.save(out / f'mano{n // 16 + 1}.png')
