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


def hair(s, color, dark, light, fringe=1, sides=3, back=6):
    """Pelo corto o media melena: cuánto baja por la frente, los lados y la nuca."""
    s.cap('head', 'top', color, noise=0.06)
    s.rect('head', 'top', 2, 1, 2, 6, dark)
    s.rect('head', 'top', 5, 1, 5, 6, light)
    s.rect('head', 'front', 0, 0, 7, fringe, color, noise=0.07)
    s.dot('head', 'front', 0, fringe + 1, dark)
    s.dot('head', 'front', 7, fringe + 1, dark)
    s.rect('head', 'back', 0, 0, 7, back, color, noise=0.07)
    s.rect('head', 'back', 0, back, 7, back, dark)
    for side, step in (('right', 0), ('left', 7)):
        s.rect('head', side, 0, 0, 7, sides, color, noise=0.07)
        for u in range(4):
            s.rect('head', side, abs(step - u), sides, abs(step - u), max(sides, back - u // 2), dark if u % 2 else color)


def beard(s, color, dark, long=False):
    s.rect('head', 'front', 0, 5, 7, 7, color, noise=0.07)
    s.rect('head', 'front', 3, 5, 4, 5, dark)
    s.rect('head', 'front', 3, 6, 4, 6, dark)
    s.rect('head', 'front', 1, 6, 6, 7, color, over=True, noise=0.07)
    s.rect('head', 'front', 3, 6, 4, 6, dark, over=True)
    s.rect('head', 'right', 5, 4, 7, 7, color, noise=0.07)
    s.rect('head', 'left', 0, 4, 2, 7, color, noise=0.07)
    if long:
        s.rect('body', 'front', 2, 0, 5, 3, color, over=True, noise=0.07)
        s.rect('body', 'front', 3, 4, 4, 5, dark, over=True)


def hat(s, color, dark, light, band):
    """Sombrero en la segunda capa: copa, cinta y ala."""
    s.cap('head', 'top', color, over=True, noise=0.06)
    s.rect('head', 'top', 2, 2, 5, 5, light, over=True)
    s.band('head', 0, 0, color, over=True, noise=0.06)
    s.band('head', 1, 1, band, over=True)
    s.band('head', 2, 2, light, over=True)
    s.band('head', 3, 3, dark, over=True, sides=('right', 'left', 'back'))


def hood(s, color, dark, light):
    for side in ('top', 'back'):
        s.cap('head', side, color, over=True, noise=0.05)
    s.rect('head', 'top', 3, 0, 4, 7, light, over=True)
    s.rect('head', 'back', 0, 7, 7, 7, dark, over=True)
    for side, edge in (('right', 7), ('left', 0)):
        s.cap('head', side, color, over=True, noise=0.05)
        s.rect('head', side, edge, 0, edge, 7, light, over=True)
    s.rect('head', 'front', 0, 0, 7, 0, light, over=True)
    s.rect('head', 'front', 1, 1, 6, 1, dark, over=True)
    for u in (0, 7):
        s.rect('head', 'front', u, 1, u, 7, light, over=True)


def shirt(s, color, dark, sleeve=11, cuff=None):
    s.band('body', 0, 11, color)
    s.cap('body', 'top', color)
    s.cap('body', 'bottom', dark)
    s.rect('body', 'back', 3, 2, 4, 9, dark)
    for arm in ARMS:
        s.cap(arm, 'top', color)
        s.band(arm, 0, sleeve, color)
        s.band(arm, sleeve, sleeve, cuff or dark)


def trousers(s, color, dark, boot, boot_dark, top=8):
    for leg in LEGS:
        s.cap(leg, 'top', color)
        s.band(leg, 0, top - 1, color)
        s.rect(leg, 'back', 0, 3, 3, 3, dark)
        s.band(leg, top, 11, boot)
        s.band(leg, 11, 11, boot_dark)
        s.cap(leg, 'bottom', boot_dark)


def skirt(s, color, dark, to=8):
    """Faldón de una túnica o un abrigo, por encima de las piernas."""
    for leg in LEGS:
        s.band(leg, 0, to, color, over=True)
        s.band(leg, to, to, dark, over=True)


def belt(s, color, buckle=BRASS, row=9):
    s.band('body', row, row, color, over=True)
    s.rect('body', 'front', 3, row, 4, row, buckle, over=True, noise=0)


def gloves(s, color, dark, top=9):
    for arm in ARMS:
        s.band(arm, top, 11, color)
        s.band(arm, top, top, dark, over=True)
        s.cap(arm, 'bottom', dark)


STEEL, STEEL_DARK, STEEL_LIGHT = (150, 158, 172), (92, 98, 114), (212, 220, 230)
RED, RED_DARK, RED_LIGHT = (184, 52, 46), (118, 30, 38), (226, 96, 76)


def armorer(s):
    """Calvo, barba gris, peto de acero y hombreras."""
    person(s, (204, 146, 108), (168, 112, 82), (72, 96, 128), (112, 108, 112), (150, 84, 70))
    beard(s, (148, 146, 152), (104, 102, 112))
    s.rect('head', 'back', 0, 4, 7, 6, (148, 146, 152), noise=0.07)
    s.dot('head', 'top', 2, 5, (226, 176, 138))
    shirt(s, RED_DARK, (84, 22, 30), sleeve=6)
    trousers(s, (70, 58, 56), (50, 40, 42), LEATHER_DARK, (46, 32, 28))
    gloves(s, STEEL, STEEL_DARK, top=8)
    s.rect('body', 'front', 0, 1, 7, 8, STEEL, over=True)
    s.rect('body', 'back', 0, 1, 7, 8, STEEL, over=True)
    for side in ('right', 'left'):
        s.rect('body', side, 0, 4, 3, 8, STEEL_DARK, over=True)
    s.rect('body', 'front', 1, 1, 2, 3, STEEL_LIGHT, over=True)
    s.rect('body', 'front', 3, 1, 4, 1, RED, over=True)
    s.rect('body', 'front', 3, 2, 3, 8, STEEL_LIGHT, over=True)
    s.rect('body', 'front', 4, 2, 4, 8, STEEL_DARK, over=True)
    s.rect('body', 'front', 0, 6, 7, 6, STEEL_DARK, over=True)
    for u in (0, 7):
        s.dot('body', 'front', u, 2, BRASS_LIGHT, over=True)
        s.dot('body', 'front', u, 7, BRASS, over=True)
    belt(s, LEATHER_DARK)
    for arm in ARMS:
        s.cap(arm, 'top', STEEL_LIGHT, over=True)
        s.band(arm, 0, 2, STEEL, over=True)
        s.band(arm, 3, 3, STEEL_DARK, over=True)
        s.dot(arm, 'front', 1, 1, BRASS_LIGHT, over=True)
    for leg in LEGS:
        s.rect(leg, 'front', 0, 0, 3, 2, STEEL, over=True)
        s.rect(leg, 'front', 0, 3, 3, 3, STEEL_DARK, over=True)
        s.rect(leg, 'front', 1, 6, 2, 7, STEEL_DARK, over=True)


def alchemist(s):
    """Pelo blanco disparado, gafas verdes, bata morada manchada y frascos al cinto."""
    robe, dark, light = (126, 66, 150), (82, 40, 108), (172, 108, 190)
    green, green_dark = (120, 230, 96), (52, 140, 62)
    person(s, (232, 188, 156), (200, 150, 120), (92, 60, 40), (222, 220, 230), (184, 104, 92))
    hair(s, (226, 224, 234), (178, 176, 194), WHITE, fringe=0, sides=3, back=6)
    for u, v in ((0, 0), (2, 1), (5, 0), (7, 1), (1, 3), (6, 4), (3, 6), (4, 3)):
        s.rect('head', 'top', u, v, u, v + 1, WHITE, over=True)
    for side in ('right', 'left', 'back'):
        for u in (0, 2, 5, 7):
            s.rect('head', side, u, 0, u, 1 + u % 3, (226, 224, 234), over=True)
    s.band('head', 4, 4, LEATHER_DARK, over=True, sides=('right', 'left', 'back'))
    s.rect('head', 'front', 0, 4, 7, 4, LEATHER_DARK, over=True, noise=0)
    for u in (1, 5):
        s.rect('head', 'front', u, 3, u + 1, 3, BRASS, over=True, noise=0)
        s.dot('head', 'front', u, 4, (206, 255, 180), over=True)
        s.dot('head', 'front', u + 1, 4, green, over=True)
        s.rect('head', 'front', u, 5, u + 1, 5, BRASS_DARK, over=True, noise=0)
    shirt(s, robe, dark, cuff=light)
    trousers(s, dark, (62, 30, 84), (58, 48, 60), (38, 30, 42))
    skirt(s, robe, light, to=9)
    gloves(s, (92, 78, 66), (62, 50, 44))
    s.rect('body', 'front', 3, 0, 4, 11, light)
    s.rect('body', 'front', 2, 0, 2, 2, light, over=True)
    s.rect('body', 'front', 5, 0, 5, 2, light, over=True)
    for u, v in ((1, 5), (6, 3), (5, 10)):
        s.dot('body', 'front', u, v, green_dark)
    belt(s, LEATHER_DARK, row=7)
    for u, c, d in ((0, green, green_dark), (2, (92, 200, 240), (40, 112, 170)), (5, (250, 132, 190), (170, 60, 120)),
                    (7, (255, 196, 84), (190, 116, 30))):
        s.dot('body', 'front', u, 8, WHITE, over=True)
        s.dot('body', 'front', u, 9, c, over=True)
        s.dot('body', 'front', u, 10, d, over=True)


def sorcerer(s):
    """Capucha y túnica de noche con estrellas, y barba blanca larga."""
    robe, dark, light = (44, 52, 118), (26, 30, 76), (92, 112, 196)
    star = (255, 226, 130)
    person(s, (214, 170, 140), (176, 128, 104), (120, 200, 255), (222, 222, 232), (150, 90, 84))
    hair(s, (222, 222, 232), (176, 178, 198), WHITE, fringe=0)
    hood(s, robe, dark, light)
    shirt(s, robe, dark, cuff=star)
    trousers(s, dark, (20, 22, 58), (52, 38, 62), (32, 22, 42))
    skirt(s, robe, star, to=10)
    beard(s, (226, 226, 236), (180, 182, 202), long=True)
    for part, side, u, v in (('body', 'front', 1, 6), ('body', 'front', 6, 8), ('body', 'back', 1, 3), ('body', 'back', 6, 5),
                             ('body', 'back', 2, 9), ('right_arm', 'front', 1, 3), ('left_arm', 'front', 2, 5),
                             ('right_arm', 'right', 2, 6), ('left_arm', 'left', 1, 2)):
        s.dot(part, side, u, v, star)
    for leg, u, v in (('right_leg', 1, 4), ('left_leg', 2, 7), ('left_leg', 1, 2)):
        s.dot(leg, 'front', u, v, star, over=True)
    s.rect('head', 'back', 3, 3, 4, 4, star, over=True)
    for u, v in ((2, 3), (5, 4), (3, 2), (4, 5)):
        s.dot('head', 'back', u, v, light, over=True)
    belt(s, light, buckle=(126, 226, 255), row=7)
    for arm in ARMS:
        s.band(arm, 8, 10, robe, over=True)
        s.band(arm, 10, 10, star, over=True)
        s.band(arm, 11, 11, (214, 170, 140))
        s.cap(arm, 'bottom', (176, 128, 104))


def engineer(s):
    """Pelo negro, pañuelo rojo, peto naranja con franjas y brazos con redstone."""
    orange, dark, light = (226, 122, 36), (164, 76, 26), (252, 176, 84)
    person(s, (150, 98, 68), (116, 72, 50), (60, 40, 28), (32, 26, 30), (120, 60, 54))
    hair(s, (40, 34, 42), (24, 20, 28), (76, 66, 84), sides=4, back=7)
    s.band('head', 1, 2, RED, over=True)
    s.cap('head', 'top', RED, over=True)
    s.rect('head', 'top', 1, 1, 6, 6, RED_LIGHT, over=True)
    s.band('head', 2, 2, RED_DARK, over=True)
    s.rect('head', 'front', 5, 0, 6, 1, RED_LIGHT, over=True)
    s.rect('head', 'back', 3, 3, 4, 5, RED, over=True)
    s.dot('head', 'front', 1, 5, (70, 48, 40))
    shirt(s, (206, 206, 214), (158, 160, 174), sleeve=5)
    trousers(s, orange, dark, (66, 62, 70), (40, 38, 46), top=9)
    s.rect('body', 'front', 1, 3, 6, 11, orange)
    s.rect('body', 'back', 1, 5, 6, 11, orange)
    for side in ('right', 'left'):
        s.rect('body', side, 0, 7, 3, 11, orange)
    for u in (1, 6):
        s.rect('body', 'front', u, 0, u, 3, dark, over=True)
        s.rect('body', 'back', u, 0, u, 5, dark, over=True)
        s.dot('body', 'front', u, 3, BRASS_LIGHT, over=True)
    s.rect('body', 'front', 2, 5, 5, 7, dark, over=True)
    s.rect('body', 'front', 2, 5, 5, 5, light, over=True)
    s.dot('body', 'front', 3, 4, (255, 60, 48), over=True)  # una antorcha de redstone en el bolsillo
    s.dot('body', 'front', 3, 5, LEATHER_LIGHT, over=True)
    s.rect('body', 'front', 5, 3, 5, 5, STEEL_LIGHT, over=True)
    belt(s, (58, 50, 54))
    for leg in LEGS:
        s.band(leg, 5, 5, (250, 226, 90))
        s.band(leg, 6, 6, STEEL_LIGHT)
    gloves(s, (66, 62, 70), (44, 40, 48))
    s.band('left_arm', 6, 7, STEEL_DARK, over=True)
    s.band('left_arm', 7, 7, (232, 48, 40), over=True)


def farmer(s):
    """Sombrero de paja, camisa verde y peto azul."""
    straw, straw_dark, straw_light = (226, 190, 96), (172, 130, 54), (250, 224, 142)
    blue, blue_dark = (72, 104, 164), (46, 68, 118)
    person(s, (226, 170, 128), (194, 134, 98), (84, 120, 60), (142, 96, 48), (186, 98, 82))
    hair(s, (168, 114, 56), (124, 80, 40), (204, 150, 82), fringe=2)
    hat(s, straw, straw_dark, straw_light, (92, 140, 60))
    s.dot('head', 'front', 5, 6, straw_light, over=True)  # la espiga
    s.dot('head', 'front', 6, 7, straw, over=True)
    shirt(s, (104, 156, 68), (72, 114, 50), sleeve=6)
    for arm in ARMS:
        s.band(arm, 3, 3, (146, 196, 96))
    trousers(s, blue, blue_dark, LEATHER, LEATHER_DARK, top=9)
    s.rect('body', 'front', 1, 3, 6, 11, blue)
    s.band('body', 8, 11, blue)
    s.rect('body', 'back', 2, 5, 5, 11, blue)
    for u in (1, 6):
        s.rect('body', 'front', u, 0, u, 3, blue_dark, over=True)
        s.rect('body', 'back', u, 0, u, 7, blue_dark, over=True)
        s.dot('body', 'front', u, 3, BRASS_LIGHT, over=True)
    s.rect('body', 'front', 2, 5, 5, 7, blue_dark)
    s.rect('body', 'front', 3, 4, 3, 5, (246, 138, 46), over=True)  # una zanahoria en el bolsillo
    s.dot('body', 'front', 3, 3, (92, 180, 60), over=True)
    s.rect('right_leg', 'front', 1, 4, 2, 5, (196, 86, 70), over=True)  # remiendo


def cook(s):
    """Gorro alto, chaquetilla blanca, pañuelo rojo y delantal de cuadros."""
    cream, shade = (244, 240, 230), (206, 200, 192)
    person(s, (238, 186, 150), (206, 146, 114), (96, 66, 40), (110, 62, 36), (206, 92, 86))
    hair(s, (128, 72, 40), (92, 48, 30), (168, 102, 60), sides=4, back=7)
    s.dot('head', 'front', 1, 5, (240, 150, 128))
    s.dot('head', 'front', 6, 5, (240, 150, 128))
    s.cap('head', 'top', cream, over=True, noise=0.02)
    for u, v in ((1, 2), (2, 5), (5, 1), (5, 6), (3, 3)):
        s.dot('head', 'top', u, v, shade, over=True)
    s.band('head', 0, 0, cream, over=True)
    s.band('head', 1, 1, shade, over=True)
    s.band('head', 2, 2, cream, over=True)
    shirt(s, cream, shade, sleeve=8)
    trousers(s, (84, 78, 92), (58, 54, 66), (62, 44, 38), (40, 28, 26), top=9)
    s.band('body', 0, 0, RED, over=True)
    s.rect('body', 'front', 2, 1, 5, 1, RED, over=True)
    s.rect('body', 'front', 3, 2, 4, 2, RED_DARK, over=True)
    for v in (4, 6):
        s.dot('body', 'front', 2, v, BRASS)
        s.dot('body', 'front', 5, v, BRASS)
    for v in range(7, 12):
        for u in range(1, 7):
            s.dot('body', 'front', u, v, (RED, RED_LIGHT, cream)[(u // 2 % 2) + (v // 2 % 2)], over=True)
    for leg in LEGS:
        for v in range(6):
            for u in range(4):
                s.dot(leg, 'front', u, v, (RED, RED_LIGHT, cream)[(u // 2 % 2) + ((v + 1) // 2 % 2)], over=True)
    s.band('body', 7, 7, RED_DARK, over=True)
    s.rect('body', 'back', 3, 8, 4, 10, RED, over=True)
    s.rect('body', 'front', 6, 3, 6, 6, STEEL_LIGHT, over=True)  # el cucharón


def hunter(s):
    """Capucha verde de bosque, cuero, barba corta y carcaj a la espalda."""
    green, dark, light = (62, 96, 52), (38, 62, 38), (100, 140, 74)
    person(s, (206, 154, 116), (170, 118, 86), (150, 120, 50), (72, 50, 34), (150, 88, 72))
    hair(s, (84, 58, 38), (56, 38, 28), (116, 82, 54))
    beard(s, (92, 64, 42), (62, 42, 30))
    s.rect('head', 'front', 1, 5, 2, 5, (44, 60, 40))  # pintura de caza
    s.rect('head', 'front', 5, 5, 6, 5, (44, 60, 40))
    hood(s, green, dark, light)
    shirt(s, LEATHER, LEATHER_DARK, sleeve=7)
    trousers(s, (92, 76, 54), (66, 54, 40), LEATHER_DARK, (46, 32, 28), top=7)
    s.band('body', 0, 2, green, over=True)
    s.band('body', 3, 3, dark, over=True)
    s.dot('body', 'front', 3, 1, BRASS_LIGHT, over=True)
    s.dot('body', 'front', 4, 1, BRASS, over=True)
    s.rect('body', 'back', 0, 3, 7, 11, green, over=True)
    s.rect('body', 'back', 0, 11, 7, 11, dark, over=True)
    for v in range(8):  # bandolera
        s.dot('body', 'front', min(7, v), 3 + v, (196, 150, 90), over=True)
    s.rect('body', 'back', 4, 2, 6, 9, LEATHER_DARK, over=True)
    s.rect('body', 'back', 4, 4, 6, 4, BRASS_DARK, over=True)
    for u, c in ((4, WHITE), (5, RED_LIGHT), (6, WHITE)):
        s.rect('body', 'back', u, 0, u, 1, c, over=True)
    belt(s, LEATHER_DARK)
    for arm in ARMS:
        s.cap(arm, 'top', green, over=True)
        s.band(arm, 0, 2, green, over=True)
        s.band(arm, 3, 3, dark, over=True)
    gloves(s, LEATHER_DARK, (56, 34, 24), top=7)
    skirt(s, (112, 90, 60), (78, 60, 42), to=2)


def fisher(s):
    """Impermeable y gorro amarillos, jersey de rayas y botas altas."""
    yellow, dark, light = (244, 196, 48), (190, 136, 28), (255, 230, 120)
    navy = (44, 62, 104)
    person(s, (218, 160, 122), (184, 124, 92), (70, 140, 170), (190, 110, 60), (186, 96, 84))
    hair(s, (206, 118, 62), (154, 80, 44), (236, 158, 92), sides=5, back=7)
    hat(s, yellow, dark, light, dark)
    shirt(s, yellow, dark, cuff=light)
    trousers(s, navy, (30, 42, 76), (46, 92, 84), (28, 58, 58), top=5)
    for v in range(12):
        s.rect('body', 'front', 2, v, 5, v, WHITE if v % 2 else navy)
    s.rect('body', 'front', 1, 0, 1, 11, light, over=True)
    s.rect('body', 'front', 6, 0, 6, 11, light, over=True)
    s.rect('body', 'front', 0, 0, 0, 11, yellow, over=True)
    s.rect('body', 'front', 7, 0, 7, 11, yellow, over=True)
    for v in (3, 7):
        s.dot('body', 'front', 1, v, (90, 60, 40), over=True)
    skirt(s, yellow, dark, to=3)
    for leg, u in (('right_leg', 3), ('left_leg', 0)):
        s.rect(leg, 'front', u, 0, u, 3, navy, over=True)
    for leg in LEGS:
        s.band(leg, 5, 5, (74, 132, 118), over=True)
    for v in range(3, 10):  # la red al hombro
        for u in range(8):
            if (u + v) % 3 == 0 or (u - v) % 3 == 0:
                s.dot('body', 'back', u, v, (226, 216, 190), over=True)
    s.rect('body', 'back', 2, 9, 3, 10, (240, 110, 70), over=True)
    for arm in ARMS:
        s.band(arm, 11, 11, (218, 160, 122))
        s.cap(arm, 'bottom', (184, 124, 92))


def archaeologist(s):
    """Sombrero de ala, bigote, camisa caqui con bolsillos y zurrón."""
    khaki, dark, light = (200, 172, 118), (152, 124, 80), (228, 206, 156)
    brown, brown_dark, brown_light = (116, 80, 52), (78, 52, 38), (150, 108, 72)
    person(s, (196, 138, 98), (160, 106, 74), (80, 60, 40), (86, 70, 60), (150, 86, 70))
    hair(s, (108, 90, 80), (78, 64, 58), (142, 122, 108), fringe=2)
    s.rect('head', 'front', 2, 5, 5, 5, (108, 90, 80), over=True)
    s.dot('head', 'front', 1, 6, (86, 70, 60), over=True)
    s.dot('head', 'front', 6, 6, (86, 70, 60), over=True)
    hat(s, brown, brown_dark, brown_light, (42, 32, 30))
    shirt(s, khaki, dark, sleeve=6)
    trousers(s, (132, 106, 72), (98, 78, 54), brown_dark, (44, 30, 26), top=7)
    s.rect('body', 'front', 3, 0, 4, 1, (196, 138, 98))
    s.rect('body', 'front', 2, 0, 5, 0, (70, 128, 130), over=True)
    s.rect('body', 'front', 3, 1, 4, 2, TEAL_DARK, over=True)
    for u in (1, 5):
        s.rect('body', 'front', u, 4, u + 1, 6, light, over=True)
        s.rect('body', 'front', u, 4, u + 1, 4, dark, over=True)
    s.rect('body', 'front', 2, 3, 2, 4, (240, 226, 190), over=True)  # la brocha en el bolsillo
    s.dot('body', 'front', 2, 5, RED, over=True)
    for v in range(9):
        s.dot('body', 'front', 7 - min(7, v), v, brown_dark, over=True)
        s.dot('body', 'back', min(7, v), v, brown_dark, over=True)
    belt(s, brown_dark)
    s.rect('right_leg', 'right', 0, 0, 3, 4, brown, over=True)  # el zurrón
    s.rect('right_leg', 'right', 0, 0, 3, 1, brown_light, over=True)
    s.dot('right_leg', 'right', 1, 2, BRASS_LIGHT, over=True)
    s.rect('right_leg', 'front', 0, 0, 0, 4, brown, over=True)


def cartographer(s):
    """Boina, casaca azul verdosa con vueltas doradas, trenza y mapas a la espalda."""
    coat, dark, light = (32, 112, 122), (18, 70, 84), (78, 168, 170)
    paper, ink = (238, 222, 178), (170, 128, 80)
    person(s, (244, 204, 176), (214, 164, 136), (70, 90, 60), (180, 140, 60), (208, 110, 104))
    hair(s, (232, 194, 104), (186, 142, 66), (252, 226, 154), sides=5, back=7)
    s.cap('head', 'top', (146, 44, 66), over=True)
    s.rect('head', 'top', 2, 2, 5, 5, (184, 70, 92), over=True)
    s.band('head', 0, 0, (146, 44, 66), over=True)
    s.band('head', 1, 1, (104, 28, 50), over=True)
    s.rect('head', 'left', 0, 1, 7, 2, (146, 44, 66), over=True)  # caída a un lado
    s.dot('head', 'front', 6, 1, BRASS_LIGHT, over=True)
    s.rect('head', 'front', 5, 4, 5, 4, (226, 240, 255), over=True)  # monóculo
    s.dot('head', 'front', 6, 4, BRASS, over=True)
    s.dot('head', 'front', 6, 5, BRASS, over=True)
    shirt(s, coat, dark, cuff=BRASS)
    trousers(s, (226, 216, 196), (186, 174, 154), (66, 46, 44), (42, 28, 30), top=6)
    skirt(s, coat, BRASS, to=5)
    s.rect('body', 'front', 3, 0, 4, 8, WHITE)
    s.rect('body', 'front', 3, 1, 4, 3, (232, 226, 214), over=True)
    for u in (2, 5):
        s.rect('body', 'front', u, 0, u, 8, BRASS, over=True)
    for v in (4, 6):
        s.dot('body', 'front', 1, v, BRASS_LIGHT, over=True)
        s.dot('body', 'front', 6, v, BRASS_LIGHT, over=True)
    belt(s, dark)
    for leg, u in (('right_leg', 3), ('left_leg', 0)):
        s.rect(leg, 'front', u, 0, u, 5, (226, 216, 196), over=True)
    for u, c in ((1, paper), (3, light), (5, paper)):  # rollos de mapa
        s.rect('body', 'back', u, 1, u + 1, 9, c, over=True)
        s.rect('body', 'back', u, 1, u + 1, 1, ink, over=True)
        s.rect('body', 'back', u, 5, u + 1, 5, RED, over=True)
    s.rect('body', 'front', 0, 0, 0, 5, (232, 194, 104), over=True, noise=0.07)
    s.dot('body', 'front', 0, 6, RED, over=True)
    for arm in ARMS:
        s.band(arm, 8, 9, light, over=True)
        s.band(arm, 11, 11, (244, 204, 176))
        s.cap(arm, 'bottom', (214, 164, 136))


def smuggler(s):
    """Capucha y abrigo casi negros, media cara tapada y monedas en el forro."""
    coat, dark, light = (52, 50, 62), (30, 28, 38), (84, 82, 100)
    person(s, (188, 150, 126), (150, 114, 96), (236, 206, 90), (36, 30, 34), (120, 70, 64))
    hair(s, (38, 32, 38), (24, 20, 26), (60, 52, 62), fringe=1)
    s.rect('head', 'front', 0, 5, 7, 7, RED_DARK, over=True)
    s.rect('head', 'front', 0, 5, 7, 5, RED, over=True)
    s.rect('head', 'front', 5, 2, 5, 5, (150, 92, 80))  # cicatriz
    s.dot('head', 'front', 5, 4, (236, 206, 90))
    hood(s, coat, dark, light)
    s.rect('head', 'front', 1, 5, 6, 5, RED, over=True)
    s.rect('head', 'front', 1, 6, 6, 7, RED_DARK, over=True)
    shirt(s, coat, dark, cuff=light)
    trousers(s, (40, 38, 48), (28, 26, 34), (58, 44, 40), (30, 22, 22), top=7)
    skirt(s, coat, light, to=8)
    gloves(s, (30, 26, 30), light)
    s.rect('body', 'front', 2, 0, 5, 11, (110, 30, 48))  # el forro
    s.rect('body', 'front', 3, 0, 4, 11, (74, 66, 70))
    for u, v, c in ((2, 3, BRASS_LIGHT), (2, 5, STEEL_LIGHT), (2, 7, BRASS_LIGHT), (5, 4, (126, 226, 178)), (5, 6, BRASS_LIGHT),
                    (5, 8, (210, 110, 230))):
        s.dot('body', 'front', u, v, c)
    for u in (1, 6):
        s.rect('body', 'front', u, 0, u, 11, light, over=True)
    for u in (0, 7):
        s.rect('body', 'front', u, 0, u, 11, coat, over=True)
    s.band('body', 0, 0, RED_DARK, over=True)
    for leg, u in (('right_leg', 3), ('left_leg', 0)):
        s.rect(leg, 'front', u, 0, u, 7, (110, 30, 48), over=True)


def peddler(s):
    """Sombrero de hojas, poncho de retales y una planta que asoma por la mochila."""
    leaf, leaf_dark, leaf_light = (86, 164, 72), (46, 104, 50), (148, 214, 100)
    patches = ((214, 92, 64), (236, 182, 72), (70, 150, 160), (146, 92, 160))
    person(s, (172, 116, 80), (138, 88, 60), (54, 100, 60), (90, 60, 38), (140, 74, 62))
    hair(s, (100, 66, 42), (70, 46, 32), (136, 94, 60), fringe=2, back=7)
    beard(s, (112, 74, 46), (78, 50, 34))
    hat(s, leaf, leaf_dark, leaf_light, leaf_dark)
    for side, u in (('front', 5), ('left', 3), ('back', 2), ('right', 5)):
        s.dot('head', side, u, 1, (255, 150, 190), over=True)
        s.dot('head', side, u + 1, 1, (255, 226, 130), over=True)
    shirt(s, (222, 204, 164), (176, 156, 118))
    trousers(s, (108, 92, 66), (80, 66, 50), LEATHER, LEATHER_DARK, top=8)
    for side in ('right', 'front', 'left', 'back'):
        for v in range(9):
            for u in range(s.face('body', side)[2]):
                s.dot('body', side, u, v, patches[(u // 2 + v // 3 * 3 + len(side)) % 4], over=True, noise=0.05)
        s.rect('body', side, 0, 9, s.face('body', side)[2] - 1, 9, (246, 226, 170), over=True)
    for arm in ARMS:
        s.cap(arm, 'top', patches[1], over=True)
        for side in ('right', 'front', 'left', 'back'):
            for v in range(6):
                for u in range(4):
                    s.dot(arm, side, u, v, patches[(u // 2 + v // 3 * 3 + len(side) + 1) % 4], over=True, noise=0.05)
        s.band(arm, 6, 6, (246, 226, 170), over=True)
        s.band(arm, 11, 11, (172, 116, 80))
        s.cap(arm, 'bottom', (138, 88, 60))
    s.rect('body', 'back', 1, 2, 6, 9, LEATHER, over=True)
    s.rect('body', 'back', 1, 4, 6, 4, LEATHER_DARK, over=True)
    s.rect('body', 'back', 3, 4, 4, 5, BRASS, over=True)
    for u, v in ((1, 1), (2, 0), (3, 1), (4, 0), (5, 1), (6, 0), (2, 1), (5, 0)):
        s.dot('body', 'back', u, v, leaf_light if v else leaf, over=True)


def season_vendor(s):
    """Un cuarto de cada estación: rosa, verde, naranja y azul, con corona de flores."""
    spring, summer, autumn, winter = (244, 156, 188), (112, 186, 84), (230, 132, 52), (128, 186, 232)
    dim = lambda c: tuple(round(x * 0.74) for x in c)
    person(s, (236, 190, 154), (202, 150, 118), (110, 80, 150), (120, 84, 56), (206, 106, 98))
    hair(s, (142, 100, 66), (104, 70, 48), (182, 136, 92), fringe=1, sides=4, back=7)
    crown = (spring, WHITE, summer, (255, 220, 100), autumn, summer, winter, WHITE)
    for side in ('right', 'front', 'left', 'back'):
        for u in range(8):
            s.dot('head', side, u, 1, crown[u], over=True)
            if u % 2 == 0:
                s.dot('head', side, u, 0, crown[(u + 3) % 8], over=True)
            else:
                s.dot('head', side, u, 2, (66, 130, 60), over=True)
    shirt(s, WHITE, (204, 200, 196))
    for side in ('front', 'back'):
        a, b, c, d = (spring, summer, winter, autumn) if side == 'front' else (summer, spring, autumn, winter)
        s.rect('body', side, 0, 0, 3, 5, a, over=True)
        s.rect('body', side, 4, 0, 7, 5, b, over=True)
        s.rect('body', side, 0, 6, 3, 11, c, over=True)
        s.rect('body', side, 4, 6, 7, 11, d, over=True)
    for side, up, down in (('right', spring, winter), ('left', summer, autumn)):
        s.rect('body', side, 0, 0, 3, 5, up, over=True)
        s.rect('body', side, 0, 6, 3, 11, down, over=True)
    trousers(s, (92, 74, 96), (66, 52, 72), LEATHER, LEATHER_DARK, top=9)
    for arm, c in (('right_arm', spring), ('left_arm', summer)):
        s.cap(arm, 'top', c, over=True)
        s.band(arm, 0, 4, c, over=True)
        s.band(arm, 5, 5, dim(c), over=True)
        s.band(arm, 11, 11, (236, 190, 154))
        s.cap(arm, 'bottom', (202, 150, 118))
    for leg, c in (('right_leg', winter), ('left_leg', autumn)):
        s.band(leg, 0, 3, c, over=True)
        s.band(leg, 4, 4, dim(c), over=True)
    belt(s, LEATHER_DARK, row=6)
    s.dot('body', 'front', 1, 2, (255, 236, 150), over=True)  # flor, sol, hoja y copo
    s.rect('body', 'front', 5, 2, 6, 3, (255, 226, 92), over=True)
    s.dot('body', 'front', 1, 9, WHITE, over=True)
    s.dot('body', 'front', 6, 9, (150, 60, 36), over=True)
    for du, dv in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        s.dot('body', 'front', 1 + du, 2 + dv, WHITE, over=True)
        s.dot('body', 'front', 1 + du, 9 + dv, (222, 240, 255), over=True)


SKINS = {'herrera': smith, 'armero': armorer, 'alquimista': alchemist, 'hechicero': sorcerer, 'ingeniera': engineer,
         'granjero': farmer, 'cocinera': cook, 'cazador': hunter, 'pescadora': fisher, 'arqueologo': archaeologist,
         'cartografa': cartographer, 'contrabandista': smuggler, 'buhonero': peddler, 'temporada': season_vendor}


def preview(skins, path, zoom=6, columns=3):
    """De frente, de un lado y de espaldas, con las dos capas; al final, todas juntas y pequeñas, como de lejos."""
    views = {
        'front': (('head', 4, 0), ('body', 4, 8), ('right_arm', 0, 8), ('left_arm', 12, 8), ('right_leg', 4, 20),
                  ('left_leg', 8, 20)),
        'right': (('head', 4, 0), ('body', 6, 8), ('right_leg', 6, 20), ('right_arm', 6, 8)),
        'back': (('head', 4, 0), ('body', 4, 8), ('left_arm', 0, 8), ('right_arm', 12, 8), ('left_leg', 4, 20),
                 ('right_leg', 8, 20)),
    }
    cell, rows = 20 * len(views) + 8, -(-len(skins) // columns)
    sheet = Image.new('RGBA', (cell * columns, 36 * rows), (58, 62, 72, 255))
    fronts = Image.new('RGBA', (20 * len(skins), 36), (58, 62, 72, 255))
    for i, s in enumerate(skins):
        for col, (side, parts) in enumerate(views.items()):
            for part, x, y in parts:
                for over in (False, True):
                    u, v, w, h = s.face(part, side, over)
                    tile = s.img.crop((u, v, u + w, v + h))
                    sheet.alpha_composite(tile, (4 + cell * (i % columns) + 20 * col + x, 36 * (i // columns) + 2 + y))
                    if col == 0:
                        fronts.alpha_composite(tile, (2 + 20 * i + x, 2 + y))
    sheet = sheet.resize((sheet.width * zoom, sheet.height * zoom), Image.NEAREST)
    small = fronts.resize((fronts.width * 2, fronts.height * 2), Image.NEAREST)
    out = Image.new('RGBA', (sheet.width, sheet.height + small.height), (58, 62, 72, 255))
    out.paste(sheet, (0, 0))
    out.paste(small, ((out.width - small.width) // 2, sheet.height))
    out.save(path, optimize=True)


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
