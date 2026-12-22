"""Skins de los comerciantes humanos de RPGRoll-Traders, dentro del pack del jar (namespace rpgroll_traders).

Cada una es una skin de jugador de 64x64 con brazos normales (CLASSIC): una base común de cuerpo y cara, y encima la ropa del
oficio, con la segunda capa para lo que tiene volumen (pelo, delantal, puños). La luz viene de arriba.

Desde la raíz del repo:

    python -I tools/traders/skins.py [vista previa .png]
"""
import random
import sys
from pathlib import Path

from PIL import Image

NS = 'rpgroll_traders'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'traders' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS / 'textures' / 'entity' / 'skins'

TEAL, TEAL_DARK, TEAL_LIGHT = (44, 140, 136), (24, 84, 88), (108, 204, 188)
BRASS, BRASS_DARK, BRASS_LIGHT = (216, 164, 72), (120, 80, 32), (252, 220, 132)
LEATHER, LEATHER_DARK, LEATHER_LIGHT = (128, 78, 46), (82, 48, 32), (164, 108, 66)
WHITE = (240, 238, 232)

# Parte: (x, y, ancho, alto, fondo) de su desplegado, y el de la segunda capa.
PARTS = {
    'head': ((0, 0, 8, 8, 8), (32, 0)),
    'body': ((16, 16, 8, 12, 4), (16, 32)),
    'right_arm': ((40, 16, 4, 12, 4), (40, 32)),
    'left_arm': ((32, 48, 4, 12, 4), (48, 48)),
    'right_leg': ((0, 16, 4, 12, 4), (0, 32)),
    'left_leg': ((16, 48, 4, 12, 4), (0, 48)),
}
ARMS, LEGS = ('right_arm', 'left_arm'), ('right_leg', 'left_leg')
LIGHT = {'front': 1.0, 'right': 0.92, 'left': 0.92, 'back': 0.88, 'top': 1.06, 'bottom': 0.72}


class Skin:
    def __init__(self, seed):
        self.img = Image.new('RGBA', (64, 64))
        self.rnd = random.Random(seed)

    def face(self, part, side, over=False):
        """Esquina y tamaño de una cara en la imagen."""
        (x, y, w, h, d), second = PARTS[part]
        if over:
            x, y = second
        return {'top': (x + d, y, w, d), 'bottom': (x + d + w, y, w, d), 'right': (x, y + d, d, h),
                'front': (x + d, y + d, w, h), 'left': (x + d + w, y + d, d, h), 'back': (x + 2 * d + w, y + d, w, h)}[side]

    def dot(self, part, side, u, v, color, over=False, noise=0):
        x, y, w, h = self.face(part, side, over)
        assert 0 <= u < w and 0 <= v < h, (part, side, u, v)
        k = LIGHT[side] + self.rnd.uniform(-noise, noise)
        self.img.putpixel((x + u, y + v), tuple(max(0, min(255, round(c * k))) for c in color) + (255,))

    def rect(self, part, side, u0, v0, u1, v1, color, over=False, noise=0.03):
        for v in range(v0, v1 + 1):
            for u in range(u0, u1 + 1):
                self.dot(part, side, u, v, color, over, noise)

    def band(self, part, v0, v1, color, over=False, noise=0.03, sides=('right', 'front', 'left', 'back')):
        """Filas v0 a v1 alrededor de la parte."""
        for side in sides:
            self.rect(part, side, 0, v0, self.face(part, side)[2] - 1, v1, color, over, noise)

    def cap(self, part, side, color, over=False, noise=0.03):
        _, _, w, h = self.face(part, side)
        self.rect(part, side, 0, 0, w - 1, h - 1, color, over, noise)


def person(s, skin, skin_dark, iris, brow, lips):
    """La base: la piel de todo el cuerpo y la cara."""
    for part, ((_, _, _, h, _), _) in PARTS.items():
        s.band(part, 0, h - 1, skin, noise=0.02)
        s.cap(part, 'top', skin)
        s.cap(part, 'bottom', skin_dark)
    for white, pupil in ((1, 2), (6, 5)):
        s.dot('head', 'front', white, 4, WHITE)
        s.dot('head', 'front', pupil, 4, iris)
        s.rect('head', 'front', min(white, pupil), 3, max(white, pupil), 3, brow, noise=0)
    s.rect('head', 'front', 3, 5, 4, 5, skin_dark, noise=0)
    s.rect('head', 'front', 3, 6, 4, 6, lips, noise=0)
    s.rect('head', 'front', 1, 7, 6, 7, tuple(round(c * 0.93) for c in skin), noise=0)


def smith(s):
    """La herrera: pelo cobrizo recogido, gafas de fragua en la frente, delantal de cuero y guantes."""
    skin, skin_dark = (222, 164, 124), (190, 128, 94)
    hair, hair_dark, hair_light = (142, 62, 34), (98, 38, 26), (184, 92, 46)
    shirt, shirt_dark = (222, 206, 172), (188, 168, 130)
    trousers, trousers_dark = (66, 68, 84), (48, 48, 62)
    person(s, skin, skin_dark, (52, 112, 96), hair_dark, (176, 92, 78))
    s.dot('head', 'front', 6, 6, (150, 104, 80))  # hollín
    s.dot('head', 'front', 5, 5, (176, 124, 94))
    s.dot('head', 'front', 1, 5, (232, 146, 112))  # el calor de la fragua

    # Pelo: raya al lado, patillas y la nuca hacia el moño.
    s.cap('head', 'top', hair, noise=0.06)
    s.rect('head', 'top', 2, 0, 2, 7, hair_dark)
    s.rect('head', 'top', 5, 1, 5, 6, hair_light)
    s.rect('head', 'front', 0, 0, 7, 1, hair, noise=0.06)
    s.dot('head', 'front', 0, 2, hair)
    s.dot('head', 'front', 7, 2, hair)
    s.dot('head', 'front', 7, 3, hair_dark)
    s.band('head', 0, 6, hair, noise=0.07, sides=('back',))
    s.rect('head', 'back', 0, 7, 7, 7, skin_dark)
    for side, front in (('right', 7), ('left', 0)):
        s.rect('head', side, 0, 0, 7, 3, hair, noise=0.07)
        back = 7 - front
        for u in range(4):
            x = back + u if front == 7 else back - u
            s.rect('head', side, x, 4, x, 6 - u // 2, hair_dark if u % 2 else hair, noise=0.05)
        ear = 4 if front == 7 else 3
        s.dot('head', side, ear, 4, skin_dark)
        s.dot('head', side, front, 4, hair)  # patilla
    # El moño, en la segunda capa, con una cinta turquesa.
    s.rect('head', 'back', 2, 1, 5, 4, hair, over=True, noise=0.07)
    s.rect('head', 'back', 3, 1, 4, 1, hair_light, over=True)
    s.rect('head', 'back', 2, 4, 5, 4, hair_dark, over=True)
    s.rect('head', 'back', 3, 5, 4, 5, TEAL, over=True)
    s.dot('head', 'back', 2, 6, TEAL_DARK, over=True)
    s.dot('head', 'back', 5, 6, TEAL_DARK, over=True)
    # Las gafas, subidas a la frente.
    s.band('head', 1, 1, LEATHER_DARK, over=True, sides=('right', 'left', 'back'))
    s.rect('head', 'front', 0, 1, 7, 1, LEATHER_DARK, over=True, noise=0)
    for u in (1, 5):
        s.rect('head', 'front', u, 0, u + 1, 0, BRASS, over=True, noise=0)
        s.dot('head', 'front', u, 1, TEAL_LIGHT, over=True)
        s.dot('head', 'front', u + 1, 1, TEAL, over=True)
        s.rect('head', 'front', u, 2, u + 1, 2, BRASS_DARK, over=True, noise=0)

    # Camisa remangada.
    s.band('body', 0, 11, shirt)
    s.cap('body', 'top', shirt)
    s.cap('body', 'bottom', trousers_dark)
    s.rect('body', 'front', 3, 0, 4, 0, skin)
    s.dot('body', 'front', 3, 1, skin_dark)
    s.dot('body', 'front', 4, 1, shirt_dark)
    for v in (3, 6):
        s.dot('body', 'back', 2, v, shirt_dark)
        s.dot('body', 'back', 5, v + 1, shirt_dark)
    for arm in ARMS:
        s.cap(arm, 'top', shirt)
        s.band(arm, 0, 4, shirt)
        s.band(arm, 4, 4, shirt_dark)
        s.band(arm, 3, 4, shirt, over=True)
        s.band(arm, 5, 5, skin_dark, noise=0.02)
        s.band(arm, 9, 11, LEATHER)
        s.band(arm, 11, 11, LEATHER_DARK)
        s.cap(arm, 'bottom', LEATHER_DARK)
        s.band(arm, 8, 9, LEATHER_LIGHT, over=True)
        s.band(arm, 9, 9, LEATHER, over=True)
        s.dot(arm, 'front', 1, 8, BRASS, over=True)

    # Pantalón y botas.
    for leg in LEGS:
        s.cap(leg, 'top', trousers)
        s.band(leg, 0, 7, trousers)
        s.rect(leg, 'back', 0, 3, 3, 3, trousers_dark)
        s.band(leg, 8, 11, LEATHER_DARK)
        s.band(leg, 11, 11, (46, 32, 28))
        s.cap(leg, 'bottom', (46, 32, 28))
        s.band(leg, 7, 8, LEATHER, over=True)
        s.dot(leg, 'front', 1, 9, BRASS)
        s.dot(leg, 'front', 2, 9, BRASS_DARK)

    # Delantal: peto, cinturón con el martillo y faldón hasta la rodilla.
    s.rect('body', 'front', 1, 2, 6, 11, LEATHER, over=True, noise=0.05)
    s.rect('body', 'front', 1, 2, 6, 2, LEATHER_LIGHT, over=True)
    for u in (1, 6):
        s.rect('body', 'front', u, 0, u, 1, LEATHER_DARK, over=True)
        s.dot('body', 'front', u, 2, BRASS_LIGHT, over=True)
        s.dot('body', 'top', u, 3, LEATHER_DARK, over=True)
        s.rect('body', 'top', u, 0, u, 2, LEATHER_DARK, over=True)
    s.dot('body', 'front', 2, 5, LEATHER_DARK, over=True)  # quemaduras
    s.dot('body', 'front', 4, 4, LEATHER_DARK, over=True)
    s.band('body', 8, 8, LEATHER_DARK, over=True)
    s.rect('body', 'front', 3, 8, 4, 8, BRASS, over=True, noise=0)
    s.rect('body', 'front', 5, 6, 6, 6, (176, 180, 188), over=True)  # cabeza del martillo, en el bolsillo
    s.rect('body', 'front', 5, 7, 6, 7, (126, 130, 142), over=True)
    s.rect('body', 'front', 5, 9, 6, 10, LEATHER_LIGHT, over=True)
    for v in range(8):  # tirantes cruzados
        s.dot('body', 'back', min(6, 1 + v * 5 // 7), v, LEATHER_DARK, over=True)
        s.dot('body', 'back', max(1, 6 - v * 5 // 7), v, LEATHER_DARK, over=True)
    s.rect('body', 'back', 3, 8, 4, 8, LEATHER_LIGHT, over=True)
    s.dot('body', 'back', 3, 9, LEATHER, over=True)
    s.dot('body', 'back', 4, 10, LEATHER, over=True)
    s.rect('body', 'right', 3, 9, 3, 11, LEATHER, over=True)
    s.rect('body', 'left', 0, 9, 0, 11, LEATHER, over=True)
    for leg in LEGS:
        s.rect(leg, 'front', 0, 0, 3, 4, LEATHER, over=True, noise=0.05)
        s.rect(leg, 'front', 0, 5, 3, 5, LEATHER_DARK, over=True)
    s.rect('right_leg', 'right', 3, 0, 3, 5, LEATHER_DARK, over=True)
    s.rect('left_leg', 'left', 0, 0, 0, 5, LEATHER_DARK, over=True)


SKINS = {'herrera': smith}


def preview(skins, path, zoom=12):
    """De frente, de un lado y de espaldas, con las dos capas."""
    views = {
        'front': (('head', 4, 0), ('body', 4, 8), ('right_arm', 0, 8), ('left_arm', 12, 8), ('right_leg', 4, 20),
                  ('left_leg', 8, 20)),
        'right': (('head', 4, 0), ('body', 6, 8), ('right_leg', 6, 20), ('right_arm', 6, 8)),
        'back': (('head', 4, 0), ('body', 4, 8), ('left_arm', 0, 8), ('right_arm', 12, 8), ('left_leg', 4, 20),
                 ('right_leg', 8, 20)),
    }
    sheet = Image.new('RGBA', (20 * len(views) + 4, 36 * len(skins)), (58, 62, 72, 255))
    for row, s in enumerate(skins):
        for col, (side, parts) in enumerate(views.items()):
            for part, x, y in parts:
                for over in (False, True):
                    u, v, w, h = s.face(part, side, over)
                    tile = s.img.crop((u, v, u + w, v + h))
                    sheet.alpha_composite(tile, (4 + 20 * col + x, 36 * row + 2 + y))
    sheet.resize((sheet.width * zoom, sheet.height * zoom), Image.NEAREST).save(path)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    drawn = []
    for name, draw in SKINS.items():
        s = Skin(name)
        draw(s)
        s.img.save(OUT / f'{name}.png', optimize=True)
        drawn.append(s)
    print(f'{len(drawn)} skins en {OUT}')
    if len(sys.argv) > 1:
        preview(drawn, sys.argv[1])


if __name__ == '__main__':
    main()
