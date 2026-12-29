"""Genera resourcepack/ de RPGRoll-Vehicles: los modelos (modelos.py, con la skill minecraft-models) y los fondos de los menús.

Desde la raíz del repo:

    python -I machines-vehicles/art/construir.py [minecraft-models/scripts] [sackito-network/infra/maquinas] [carpeta de vistas previas]

Los fondos usan el generador y la familia «forja» de Sackito, como los de RPGRoll-Utilities (utilities/art/fase3/fondos.py). Las casillas
son las de PanelMenu, CargoMenu y ModulesMenu: si cambias una aquí, cámbiala también allí.
"""
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
NS = 'rpgroll_vehicles'
OUT = HERE.parent / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS
YELLOW, CYAN, BLACK, RED = (216, 148, 26), (18, 200, 232), (24, 24, 27), (255, 106, 24)
VIOLET, GREEN = (109, 74, 158), (90, 220, 120)

# Las tres filas de ModulesMenu.SLOTS: color y casillas
SLOTS = [(RED, range(11, 16)), (CYAN, range(20, 25)), (GREEN, range(29, 34))]

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR
MENUS = {
    'panel': ('forja', 3, [], {}, [10, 11, 12, 13, 14, 15, 16, 21, 22, 23]),
    'mine': ('forja', 3, [], {18: 'volver'}, [10, 11, 12, 14, 16]),
    'fell': ('forja', 3, [], {18: 'volver'}, [10, 11, 12, 14, 16]),
    'dig': ('forja', 3, [], {18: 'volver'}, [10, 11, 12, 13, 14, 16]),
    'cargo': ('forja', 6, list(range(45)), {45: 'volver'}, [49]),
    'plant': ('forja', 6, [s for s in range(45) if s % 9 != 4], {45: 'volver'}, [4, 22, 31, 40, 49]),
    'car': ('forja', 3, [], {}, [10, 11, 12, 13, 14, 15, 16, 21, 22, 23]),
    'roller': ('forja', 3, [], {}, [10, 11, 12, 13, 14, 15, 16, 21, 23]),
    'modules': ('forja', 5, [s for row in SLOTS for s in row[1]], {36: 'volver'}, [40]),
}


def digger(m, d, x, y, drill=None, wheels=None, crate=None, nitro=None):
    """La Ligera de perfil, de 60×15, mirando a la izquierda. Los colores marcan cada módulo."""
    paint, dark, light = YELLOW, m.mix(YELLOW, m.INK, 0.45), m.mix(YELLOW, (255, 255, 255), 0.5)
    d.polygon([(x, y + 8), (x + 12, y + 4), (x + 12, y + 12)], fill=drill or (185, 195, 206), outline=m.OUT)
    for i in (4, 8):
        d.line([(x + i, y + 7 - i // 4), (x + i + 1, y + 9 + i // 4)], fill=(119, 129, 141))
    d.rectangle([x + 13, y + 3, x + 24, y + 11], fill=paint, outline=m.OUT)
    d.rectangle([x + 25, y - 1, x + 38, y + 11], fill=dark, outline=m.OUT)
    d.rectangle([x + 27, y + 1, x + 36, y + 6], fill=(47, 125, 156))
    d.rectangle([x + 24, y - 3, x + 39, y - 1], fill=paint, outline=m.OUT)
    d.rectangle([x + 39, y + 4, x + 46, y + 11], fill=paint, outline=m.OUT)
    d.line([(x + 14, y + 4), (x + 23, y + 4)], fill=light)
    d.rectangle([x + 47, y + 3, x + 59, y + 11], fill=crate or dark, outline=m.OUT)
    if nitro:
        d.rectangle([x + 40, y, x + 47, y + 3], fill=nitro, outline=m.OUT)
    for cx in (x + 20, x + 40):
        d.ellipse([cx - 4, y + 8, cx + 4, y + 16], fill=BLACK, outline=wheels or m.OUT)
        d.ellipse([cx - 1, y + 11, cx + 1, y + 13], fill=wheels or paint)


def strip(m, im):
    """La fila de arriba lisa y con franjas de aviso, para dibujar encima."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([4, 17, m.W - 5, 34], fill=(38, 41, 46), outline=m.OUT)
    for x0, x1 in ((6, 40), (m.W - 41, m.W - 7)):
        for x in range(x0, x1, 8):
            d.polygon([(x, 33), (x + 4, 33), (x + 7, 30), (x + 3, 30)], fill=YELLOW)
    d.rectangle([5, 5, 6, 14], fill=YELLOW)
    return d


def panel(m, im):
    digger(m, strip(m, im), 58, 18)


def road(m, d):
    """La calzada de los menús de carretera, con su raya discontinua."""
    d.rectangle([43, 25, 128, 33], fill=(54, 55, 59), outline=m.OUT)
    for x in range(48, 124, 12):
        d.rectangle([x, 29, x + 5, 29], fill=(240, 240, 236))


def car(m, im):
    """El utilitario por la carretera."""
    d = strip(m, im)
    road(m, d)
    blue, light = (47, 106, 160), (120, 190, 215)
    d.polygon([(76, 24), (80, 18), (96, 18), (101, 24)], fill=light, outline=m.OUT)
    d.line([(88, 18), (88, 24)], fill=m.OUT)
    d.rectangle([64, 23, 110, 28], fill=blue, outline=m.OUT)
    d.line([(65, 24), (109, 24)], fill=m.mix(blue, (255, 255, 255), .4))
    d.rectangle([64, 25, 65, 26], fill=YELLOW)
    d.rectangle([109, 25, 110, 26], fill=(200, 40, 30))
    for x in (73, 101):
        d.ellipse([x - 4, 24, x + 4, 32], fill=BLACK, outline=m.OUT)
        d.ellipse([x - 1, 27, x + 1, 29], fill=(205, 211, 218))


def roller(m, im):
    """El rodillo sobre la calzada, dejando su raya."""
    d = strip(m, im)
    road(m, d)
    d.rectangle([44, 28, 84, 30], fill=(240, 240, 236))
    d.rectangle([80, 24, 92, 31], fill=(240, 240, 236), outline=m.OUT)
    d.line([(94, 27), (99, 27), (99, 22), (106, 22)], fill=(205, 211, 218), width=2)
    d.rectangle([106, 20, 118, 24], fill=YELLOW, outline=m.OUT)


def mine(m, im):
    """La perforadora saliendo a sus galerías: a su izquierda, la roca y los túneles que abre."""
    d = strip(m, im)
    d.rectangle([43, 18, 90, 33], fill=(74, 78, 86), outline=m.OUT)
    for x, y in ((49, 21), (61, 30), (72, 20), (83, 31), (55, 26), (78, 25)):  # menas
        d.rectangle([x, y, x + 1, y + 1], fill=CYAN if x % 2 else YELLOW)
    for y in (20, 25, 30):
        d.line([(47, y), (76, y), (90, 26)], fill=BLACK, width=2)
    digger(m, d, 92, 18)


def fell(m, im):
    """La taladora ante su bosque: árboles en pie, un tocón y el brote que deja."""
    d = strip(m, im)
    d.line([(43, 33), (128, 33)], fill=(96, 72, 48))
    for x, h, leaf in ((50, 15, (58, 128, 66)), (63, 12, (76, 160, 82)), (75, 14, (58, 128, 66))):
        d.rectangle([x - 1, 33 - h // 2, x, 32], fill=(134, 96, 67))
        for i in range(3):  # tres pisos de ramas
            d.polygon([(x - 1, 33 - h + i * 3), (x, 33 - h + i * 3), (x + 3 + i, 33 - h + i * 3 + 4), (x - 4 - i, 33 - h + i * 3 + 4)], fill=leaf, outline=m.OUT)
    d.rectangle([84, 30, 87, 32], fill=(176, 132, 90), outline=m.OUT)  # el tocón
    d.line([(92, 32), (92, 30)], fill=(134, 96, 67))
    d.polygon([(90, 29), (92, 26), (94, 29)], fill=GREEN)
    # ella, mirando a los árboles: garra y disco, cabina y motor sobre las orugas
    d.rectangle([98, 20, 100, 31], fill=(110, 117, 126), outline=m.OUT)
    for y in (21, 26):
        d.line([(94, y), (99, y)], fill=YELLOW, width=2)
    d.line([(93, 32), (100, 32)], fill=(205, 211, 218))
    d.rectangle([101, 18, 111, 28], fill=(62, 128, 84), outline=m.OUT)
    d.rectangle([103, 20, 109, 24], fill=CYAN)
    d.rectangle([111, 22, 124, 28], fill=(62, 128, 84), outline=m.OUT)
    for x in range(114, 123, 3):
        d.line([(x, 24), (x, 26)], fill=(205, 211, 218))
    d.rectangle([101, 28, 125, 33], fill=BLACK, outline=m.OUT)
    for x in (104, 111, 118):
        d.rectangle([x, 29, x + 3, 32], fill=YELLOW)


def dig(m, im):
    """La excavadora en el borde de su hoyo: las capas en escalones, la rampa y el cucharón cargado."""
    d = strip(m, im)
    d.rectangle([43, 25, 128, 33], fill=(74, 78, 86), outline=m.OUT)
    d.line([(44, 25), (128, 25)], fill=(96, 130, 62))  # la hierba
    d.polygon([(48, 24), (92, 24), (92, 26), (88, 26), (88, 28), (84, 28), (84, 30), (80, 30), (80, 32), (56, 32), (56, 29), (52, 29), (52, 27), (48, 27)], fill=BLACK)
    for x, y in ((46, 30), (87, 31), (95, 29), (104, 31), (117, 29)):  # menas
        d.rectangle([x, y, x + 1, y + 1], fill=CYAN if x % 2 else YELLOW)
    # ella, mirando al hoyo: pluma, balancín y cucharón; cabina y motor sobre las orugas
    d.line([(104, 19), (90, 18), (76, 25)], fill=m.OUT, width=4)
    d.line([(104, 19), (90, 18), (76, 25)], fill=YELLOW, width=2)
    d.polygon([(70, 24), (79, 24), (77, 30), (71, 30)], fill=(110, 117, 126), outline=m.OUT)
    d.rectangle([72, 23, 77, 24], fill=(134, 96, 67))
    d.rectangle([100, 17, 109, 23], fill=YELLOW, outline=m.OUT)
    d.rectangle([102, 18, 107, 21], fill=CYAN)
    d.rectangle([109, 18, 120, 23], fill=YELLOW, outline=m.OUT)
    d.rectangle([99, 23, 121, 26], fill=BLACK, outline=m.OUT)
    for x in range(102, 119, 5):
        d.rectangle([x, 24, x + 2, 25], fill=YELLOW)


def cargo(m, im):
    from PIL import ImageDraw
    ImageDraw.Draw(im).rectangle([5, 5, 6, 14], fill=YELLOW)


def plant(m, im):
    """La bodega partida: lo que entra en cian, lo hecho en verde y, en medio, la cinta que lleva de un lado al otro."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([5, 5, 6, 14], fill=YELLOW)
    for first, last, color in ((0, 39, CYAN), (5, 44, GREEN)):
        (x0, y0), (x1, y1) = m.slot_xy(first), m.slot_xy(last)
        d.rectangle([x0 - (1 if first else 2), y0 - 2, x1 + (17 if color == CYAN else 19), y1 + 19], outline=color)  # sin pisar la columna de en medio
    x, y = m.slot_xy(13)
    d.polygon([(x + 5, y + 4), (x + 9, y + 9), (x + 5, y + 14)], fill=CYAN)
    d.polygon([(x + 10, y + 4), (x + 14, y + 9), (x + 10, y + 14)], fill=GREEN)


def modules(m, im):
    """Arriba la máquina con cada parte de un color; debajo, una fila por color: herramientas y chasis, máquina, y luces y accesorios."""
    d = strip(m, im)
    digger(m, d, 58, 18, RED, CYAN, VIOLET, GREEN)
    for color, slots in SLOTS:
        x0, y0 = m.slot_xy(slots[0])
        d.rectangle([x0 - 30, y0 + 6, x0 - 6, y0 + 11], fill=color, outline=m.OUT)
        d.line([(x0 - 5, y0 + 8), (x0 - 2, y0 + 8)], fill=color)
        for slot in slots:
            sx, sy = m.slot_xy(slot)
            d.rectangle([sx - 1, sy - 1, sx + 18, sy + 18], outline=color)


def icons():
    """Los botones y las casillas de los menús, de 16×16. Los que cambian de estado van en dos dibujos."""
    from PIL import Image, ImageDraw
    ink, white, steel, dim = (17, 17, 19), (245, 245, 245), (185, 195, 206), (92, 99, 108)
    green, off = (90, 220, 120), (128, 134, 142)
    out = {}

    def new(name):
        out[name] = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        return ImageDraw.Draw(out[name])

    d = new('energy')  # rayo
    d.polygon([(9, 0), (3, 9), (7, 9), (6, 15), (13, 6), (9, 6), (11, 0)], fill=(255, 217, 92), outline=ink)
    d = new('cargo')  # cajón con mineral
    for x, c in ((3, steel), (6, CYAN), (10, RED)):
        d.rectangle([x, 3, x + 3, 6], fill=c, outline=ink)
    d.rectangle([1, 6, 14, 14], fill=YELLOW, outline=ink)
    d.line([(2, 7), (13, 7)], fill=(255, 217, 92))
    for x in (5, 10):
        d.line([(x, 7), (x, 13)], fill=(122, 82, 14))
    d = new('modules')  # engranaje
    for x0, y0, x1, y1 in ((6, 0, 9, 15), (0, 6, 15, 9), (2, 2, 13, 13)):
        d.rectangle([x0, y0, x1, y1], fill=steel, outline=ink)
    d.rectangle([3, 3, 12, 12], fill=steel)
    d.rectangle([6, 1, 9, 14], fill=steel)
    d.rectangle([1, 6, 14, 9], fill=steel)
    d.rectangle([5, 5, 10, 10], fill=ink)
    d.rectangle([6, 6, 9, 9], fill=YELLOW)
    d = new('look_on')  # ojo
    d.polygon([(0, 8), (5, 3), (10, 3), (15, 8), (10, 13), (5, 13)], fill=white, outline=ink)
    d.rectangle([5, 5, 10, 11], fill=CYAN, outline=ink)
    d.rectangle([7, 7, 8, 9], fill=ink)
    # la máquina de perfil: lo que se ve, pintado; lo que no, en silueta
    for name, seen in (('cab', 'MAR'), ('clear', 'MA'), ('tool', 'A'), ('rim', 'R'), ('none', ''), ('full', 'BMA')):
        d = new('view_' + name)
        d.rectangle([1, 2, 8, 9], outline=YELLOW if 'B' in seen else off, fill=(150, 98, 20) if 'B' in seen else None)
        if 'B' in seen:
            d.rectangle([3, 4, 7, 7], fill=CYAN)
        d.rectangle([0, 11, 10, 14], outline=steel if 'M' in seen else off, fill=dim if 'M' in seen else None)
        d.line([(9, 7), (12, 3), (14, 8)], fill=YELLOW if 'A' in seen else off, width=2 if 'A' in seen else 1)
        d.rectangle([12, 9, 15, 11], outline=white if 'A' in seen else off, fill=steel if 'A' in seen else None)
        if 'R' in seen:
            d.rectangle([1, 8, 8, 9], fill=CYAN)
        if not seen:
            d.line([(1, 14), (14, 1)], fill=RED, width=2)
    d = new('staff')  # el maquinista, con su casco
    d.rectangle([3, 11, 12, 15], fill=(38, 92, 106), outline=ink)
    d.rectangle([4, 5, 11, 11], fill=(214, 160, 120), outline=ink)
    d.rectangle([7, 8, 8, 11], fill=(176, 120, 86))
    d.point([(5, 8), (10, 8)], fill=ink)
    d.pieslice([2, 0, 13, 11], 180, 360, fill=YELLOW, outline=ink)
    d.rectangle([1, 5, 14, 6], fill=YELLOW, outline=ink)
    d.rectangle([7, 1, 8, 4], fill=white)
    d = new('mine')  # el casco y un pico
    d.line([(3, 14), (12, 5)], fill=(134, 96, 67), width=2)
    d.arc([1, 1, 15, 15], 250, 20, fill=steel, width=3)
    d.pieslice([0, 6, 9, 15], 180, 360, fill=YELLOW, outline=ink)
    d.rectangle([0, 10, 10, 11], fill=YELLOW, outline=ink)
    d = new('fell')  # el casco y un hacha
    d.line([(4, 14), (12, 3)], fill=(134, 96, 67), width=2)
    d.polygon([(9, 0), (15, 4), (15, 9), (11, 7), (8, 3)], fill=steel, outline=ink)
    d.pieslice([0, 6, 9, 15], 180, 360, fill=YELLOW, outline=ink)
    d.rectangle([0, 10, 10, 11], fill=YELLOW, outline=ink)
    d = new('fell_lanes')  # dos árboles y el ancho que abarcan
    for x in (0, 8):
        d.rectangle([x + 3, 7, x + 4, 11], fill=(134, 96, 67))
        d.polygon([(x + 3, 0), (x + 4, 0), (x + 7, 8), (x, 8)], fill=(76, 160, 82), outline=ink)
    d.line([(1, 13), (14, 13)], fill=YELLOW)
    for x, a in ((0, 1), (15, -1)):
        d.line([(x, 13), (x + a * 2, 11)], fill=YELLOW)
        d.line([(x, 13), (x + a * 2, 15)], fill=YELLOW)
    d = new('dig')  # el casco y una pala
    d.line([(4, 14), (11, 6)], fill=(134, 96, 67), width=2)
    d.polygon([(9, 4), (12, 1), (15, 0), (15, 4), (12, 7)], fill=steel, outline=ink)
    d.pieslice([0, 6, 9, 15], 180, 360, fill=YELLOW, outline=ink)
    d.rectangle([0, 10, 10, 11], fill=YELLOW, outline=ink)
    d = new('dig_lanes')  # el hoyo de lado a lado
    d.polygon([(0, 2), (3, 2), (3, 5), (5, 5), (5, 9), (10, 9), (10, 5), (12, 5), (12, 2), (15, 2), (15, 11), (0, 11)], fill=(134, 96, 67), outline=ink)
    d.line([(1, 13), (14, 13)], fill=YELLOW)
    for x, a in ((0, 1), (15, -1)):
        d.line([(x, 13), (x + a * 2, 11)], fill=YELLOW)
        d.line([(x, 13), (x + a * 2, 15)], fill=YELLOW)
    d = new('dig_depth')  # las capas y hasta cuál baja
    for i, c in enumerate(((96, 150, 62), (134, 96, 67), (110, 117, 126), (74, 78, 86))):
        d.rectangle([0, 1 + i * 4, 8, 4 + i * 4], fill=c)
    d.rectangle([0, 0, 9, 15], outline=ink)
    d.line([(12, 1), (12, 13)], fill=YELLOW)
    d.polygon([(10, 11), (14, 11), (12, 15)], fill=YELLOW)
    d = new('mine_length')  # una galería y hasta dónde llega
    d.rectangle([0, 5, 15, 10], fill=BLACK, outline=steel)
    d.polygon([(1, 8), (5, 5), (5, 11)], fill=YELLOW)
    d.polygon([(14, 8), (10, 5), (10, 11)], fill=YELLOW)
    d.line([(4, 8), (11, 8)], fill=YELLOW)
    d = new('mine_lanes')  # tres galerías que salen del mismo sitio
    for x in (2, 8, 13):
        d.line([(8, 15), (x, 9), (x, 0)], fill=steel, width=3)
        d.line([(8, 15), (x, 9), (x, 0)], fill=BLACK)
    d.ellipse([6, 12, 10, 15], fill=YELLOW, outline=ink)
    d = new('mine_zone')  # las esquinas de la zona
    d.rectangle([3, 3, 12, 12], fill=(74, 78, 86))
    for x, y, a, b in ((0, 0, 1, 1), (15, 0, -1, 1), (0, 15, 1, -1), (15, 15, -1, -1)):
        d.line([(x + a * 4, y), (x, y), (x, y + b * 4)], fill=YELLOW, width=1)
    d.rectangle([7, 7, 8, 8], fill=CYAN)
    d = new('look_off')  # las dos teclas
    for x, bits in ((0, ('010', '101', '111', '101', '101')), (8, ('110', '101', '101', '101', '110'))):
        d.rectangle([x, 3, x + 7, 12], fill=(68, 73, 80), outline=ink)
        d.line([(x + 1, 4), (x + 6, 4)], fill=(150, 156, 165))
        for r, row in enumerate(bits):
            for c, bit in enumerate(row):
                if bit == '1':
                    d.point((x + 2 + c, 6 + r), fill=white)
    for name, light, tip in (('drill_on', green, steel), ('drill_off', off, dim)):  # el taladro y su piloto
        d = new(name)
        d.rectangle([0, 4, 3, 13], fill=YELLOW if light is green else off, outline=ink)
        d.polygon([(3, 3), (15, 8), (15, 9), (3, 14)], fill=tip, outline=ink)
        for x, h in ((6, 3), (9, 2), (12, 1)):
            d.line([(x, 8 - h), (x + 1, 9 + h)], fill=ink)
        d.rectangle([11, 0, 15, 4], fill=light, outline=ink)
    d = new('help')
    for c, o in ((ink, 1), (white, 0)):
        for x, y in ((5, 3), (6, 2), (7, 2), (8, 2), (9, 2), (10, 3), (10, 4), (10, 5), (9, 6), (8, 7), (7, 8), (7, 9), (7, 12)):
            d.rectangle([x + o, y + o, x + 1 + o, y + 1 + o], fill=c)
    d = new('closed')  # reja
    d.rectangle([0, 0, 15, 15], fill=(34, 37, 42))
    for i in range(-15, 16, 5):
        d.line([(i, 15), (i + 15, 0)], fill=(58, 62, 69))
    for name, beam_, lamp in (('lights_on', (255, 217, 92), white), ('lights_off', None, off), ('lights_auto', (255, 217, 92), white)):  # un faro
        d = new(name)
        d.polygon([(1, 5), (5, 3), (8, 3), (8, 12), (5, 12), (1, 10)], fill=steel, outline=ink)
        d.rectangle([8, 3, 9, 12], fill=lamp, outline=ink)
        if beam_:
            for y0, y1 in ((4, 2), (7, 7), (11, 13)):
                d.line([(11, y0), (15, y1)], fill=beam_)
        if name == 'lights_auto':  # con una luna
            d.ellipse([9, 8, 15, 14], fill=(150, 190, 255), outline=ink)
            d.ellipse([11, 7, 16, 12], fill=(0, 0, 0, 0))
    for name, c, dot in (('scan', CYAN, RED), ('scan_none', dim, dim)):  # un radar
        d = new(name)
        d.ellipse([0, 0, 15, 15], fill=(20, 34, 40), outline=c)
        d.ellipse([4, 4, 11, 11], outline=c)
        d.line([(8, 8), (13, 3)], fill=c)
        d.rectangle([4, 9, 5, 10], fill=dot)
    def boom(q):  # un brazo con su cucharón
        q.line([(2, 14), (5, 4), (11, 3)], fill=(242, 178, 26), width=2)
        q.polygon([(9, 4), (14, 4), (13, 9), (9, 8)], fill=steel, outline=ink)
    d = new('arm_bite')  # una flecha abajo: una vez
    boom(d)
    d.polygon([(8, 11), (14, 11), (11, 15)], fill=GREEN)
    d = new('arm_hold')  # la barra espaciadora hundida
    boom(d)
    d.rectangle([5, 12, 15, 15], fill=GREEN, outline=ink)
    d = new('arm_levers')  # dos palancas
    for x, top in ((4, (2, 3)), (11, (13, 3))):
        d.line([(x, 12), top], fill=steel, width=2)
        d.ellipse([top[0] - 2, top[1] - 2, top[0] + 2, top[1] + 2], fill=RED, outline=ink)
    d.rectangle([0, 12, 15, 15], fill=(242, 178, 26), outline=ink)
    d = new('arm_haul')  # el cucharón soltando tierra
    d.polygon([(1, 3), (10, 1), (12, 6), (5, 9)], fill=steel, outline=ink)
    for x, y in ((9, 9), (12, 10), (10, 12), (13, 13), (8, 14), (11, 15)):
        d.rectangle([x, y, x + 1, y + 1], fill=(134, 96, 67))
    for name, tip in (('pump_in', [(8, 13), (4, 8), (12, 8)]), ('pump_out', [(8, 2), (4, 7), (12, 7)])):  # el depósito y hacia dónde va
        d = new(name)
        d.rectangle([1, 1, 14, 14], outline=steel, fill=(24, 40, 52))
        d.rectangle([2, 9 if name == 'pump_in' else 5, 13, 13], fill=(63, 118, 228))
        d.polygon(tip, fill=GREEN, outline=ink)
        d.rectangle([7, 3 if name == 'pump_in' else 7, 9, 8 if name == 'pump_in' else 12], fill=GREEN)
    for step in range(7):  # la flecha de una planta, que se llena; la 0, parada
        d = new(f'plant_{step}')
        d.rectangle([0, 0, 15, 15], fill=(24, 28, 34), outline=GREEN if step else dim)
        arrow = [(2, 6), (8, 6), (8, 2), (14, 8), (8, 14), (8, 10), (2, 10)]
        d.polygon(arrow, fill=(58, 62, 69), outline=off)
        if step:
            for x in range(3, 2 + step * 2):
                half = 1 if x < 8 else 13 - x
                if half >= 0:
                    d.line([(x, 8 - half), (x, 8 + half)], fill=GREEN)
    for name, points in (('previous', [(11, 2), (4, 8), (11, 14)]), ('next', [(5, 2), (12, 8), (5, 14)])):
        d = new(name)
        d.rectangle([0, 0, 15, 15], outline=(242, 178, 26), fill=(24, 28, 34))
        d.polygon(points, fill=(255, 255, 255), outline=ink)
    # Las rayas de la pintalíneas y las marcas del rodillo, sobre asfalto
    white, yellow, tar = (240, 240, 236), (242, 185, 28), (54, 55, 59)
    for tail, color in (('', white), ('_yellow', yellow)):
        for kind, bars in (('solid', [(7, 1, 8, 14)]), ('dash', [(7, 1, 8, 4), (7, 7, 8, 10), (7, 13, 8, 14)]), ('double', [(5, 1, 6, 14), (9, 1, 10, 14)])):
            d = new(f'line_{kind}{tail}')
            d.rectangle([0, 0, 15, 15], fill=tar, outline=ink)
            for bar in bars:
                d.rectangle(bar, fill=color)
    for name, color in (('white', white), ('yellow', yellow), ('blue', (47, 127, 214))):
        d = new(f'paint_{name}')
        d.rectangle([3, 5, 12, 14], fill=(150, 158, 168), outline=ink)
        d.rectangle([4, 7, 11, 11], fill=color)
        d.ellipse([3, 2, 12, 7], fill=color, outline=ink)
    for name, image in stamps().items():
        d = new(f'mark_{name}')
        d.rectangle([0, 0, 15, 15], fill=tar, outline=ink)
        small = image.copy()
        small.thumbnail((12, 14), Image.LANCZOS)
        out[f'mark_{name}'].alpha_composite(small, ((16 - small.width) // 2, (16 - small.height) // 2))
    d = new('mark_erase')
    d.polygon([(2, 10), (9, 3), (14, 8), (7, 14), (5, 14)], fill=(236, 150, 160), outline=ink)
    d.polygon([(2, 10), (5, 7), (10, 12), (7, 14), (5, 14)], fill=(240, 240, 236), outline=ink)
    # Quién sube de acompañante: uno con su visto bueno, tres, o uno tachado
    for name, heads in (('trusted', [6]), ('all', [2, 11, 6]), ('nobody', [6])):
        d = new(f'riders_{name}')
        for x in heads:
            y = 2 if x == 6 else 4
            d.rectangle([x - 2, y + 6, x + 5, y + 11], fill=(58, 110, 170), outline=ink)
            d.rectangle([x, y, x + 3, y + 4], fill=(224, 172, 126), outline=ink)
        if name == 'trusted':
            d.line([(9, 11), (11, 13), (15, 8)], fill=GREEN, width=2)
        if name == 'nobody':
            d.line([(2, 2), (13, 14)], fill=(226, 60, 48), width=2)
            d.line([(13, 2), (2, 14)], fill=(226, 60, 48), width=2)
    # Las ranuras vacías: la silueta de lo que va dentro
    def shape(name, *lines):
        q = new('empty_' + name)
        for kind, *points in lines:
            getattr(q, kind)(points if kind != 'polygon' else points[0], outline=dim) if kind in ('rectangle', 'ellipse', 'polygon') else q.line(points, fill=dim)
    shape('front', ('polygon', [(2, 3), (14, 8), (2, 13)]))
    shape('rear', ('polygon', [(14, 3), (2, 8), (14, 13)]))
    shape('tool', ('polygon', [(2, 3), (13, 3), (11, 12), (4, 12)]), ('line', 5, 12, 5, 14), ('line', 8, 12, 8, 14), ('line', 11, 12, 11, 14))
    shape('motion', ('ellipse', 2, 2, 13, 13), ('ellipse', 6, 6, 9, 9))
    shape('chassis', ('rectangle', 1, 6, 14, 9), ('line', 4, 4, 4, 11), ('line', 11, 4, 11, 11))
    shape('engine', ('rectangle', 2, 6, 13, 13), ('rectangle', 4, 2, 6, 6), ('rectangle', 9, 2, 11, 6))
    shape('battery', ('rectangle', 2, 4, 13, 13), ('line', 4, 2, 6, 2), ('line', 9, 2, 11, 2), ('line', 6, 8, 9, 8))
    shape('boost', ('rectangle', 5, 4, 10, 14), ('rectangle', 7, 1, 8, 4))
    shape('cooling', ('line', 8, 1, 8, 14), ('line', 1, 8, 14, 8), ('line', 3, 3, 12, 12), ('line', 12, 3, 3, 12))
    shape('storage', ('rectangle', 2, 4, 13, 13), ('line', 2, 7, 13, 7))
    shape('lights_front', ('ellipse', 1, 4, 8, 11), ('line', 10, 5, 14, 3), ('line', 10, 8, 14, 8), ('line', 10, 10, 14, 12))
    shape('lights_rear', ('rectangle', 3, 3, 12, 12), ('line', 3, 6, 12, 6), ('line', 3, 9, 12, 9))
    shape('top', ('line', 8, 6, 8, 14), ('ellipse', 3, 1, 12, 7), ('line', 5, 14, 11, 14))
    shape('side', ('polygon', [(3, 2), (12, 2), (12, 9), (8, 14), (3, 9)]))
    shape('accessory', ('rectangle', 3, 5, 12, 13), ('rectangle', 6, 2, 9, 5), ('line', 7, 8, 8, 10))
    return out


def write_item(name, image):
    """Un ítem plano del menú; la textura va bajo textures/item/, que es lo que pasa por el atlas."""
    tex = OUT / 'textures' / 'item' / 'menus' / f'{name}.png'
    tex.parent.mkdir(parents=True, exist_ok=True)
    image.save(tex)
    write_json(OUT / 'models' / 'menus' / f'{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/menus/{name}'}})
    write_json(OUT / 'items' / 'menus' / f'{name}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:menus/{name}'}})


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2), encoding='utf-8')


def models(skill, preview):
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run([sys.executable, str(skill / 'build.py'), str(HERE / 'modelos.py'), '--out', tmp, '--targets', 'vanilla', '--formats', '84-97'], check=True)
        made = next(Path(tmp).glob(f'vanilla/*/assets/{NS}'))
        for sub in ('items', 'models', 'textures'):
            shutil.copytree(made / sub, OUT / sub, dirs_exist_ok=True)
        tinted()
        for png in (Path(tmp) / 'preview').glob('*.png'):
            shutil.copy(png, preview / png.name)


def tinted():
    """Junta cada modelo con su parte teñida en un ítem de un solo dibujo; el color lo pone el servidor en los datos del ítem."""
    for item in (OUT / 'items').glob('*_paint.json'):
        skin = OUT / 'models' / 'item' / item.name
        model = json.loads(skin.read_text(encoding='utf-8'))
        for element in model['elements']:
            for face in element['faces'].values():
                face['tintindex'] = 0
        skin.write_text(json.dumps(model, separators=(',', ':')), encoding='utf-8')
        whole = item.with_name(item.name.replace('_paint', ''))
        write_json(whole, {'model': {'type': 'minecraft:composite', 'models': [
            {'type': 'minecraft:model', 'model': f'{NS}:item/{whole.stem}'},
            {'type': 'minecraft:model', 'model': f'{NS}:item/{item.stem}', 'tints': [{'type': 'minecraft:custom_model_data', 'index': 0, 'default': 0xD4D4D4}]}]}})
        item.unlink()


def stamps():
    """Las marcas de rodillo, en blanco, a 16 por bloque y con el frente arriba. Los tamaños son los de Marks.Stamp."""
    from PIL import Image, ImageDraw
    out, w = {}, (255, 255, 255, 255)

    def new(name, width, length):
        out[name] = Image.new('RGBA', (width * 16, length * 16))
        return ImageDraw.Draw(out[name])
    d = new('arrow', 1, 3)
    d.rectangle([6, 14, 9, 45], fill=w)
    d.polygon([(7, 1), (8, 1), (14, 15), (1, 15)], fill=w)
    for name, flip in (('left', False), ('right', True)):
        d = new(name, 1, 3)
        d.rectangle([9, 12, 12, 45], fill=w)
        d.rectangle([6, 9, 12, 12], fill=w)
        d.polygon([(0, 10), (0, 11), (7, 17), (7, 4)], fill=w)
        if flip:
            out[name] = out[name].transpose(Image.FLIP_LEFT_RIGHT)
    d = new('split', 1, 3)
    d.rectangle([3, 12, 6, 45], fill=w)
    d.polygon([(4, 1), (5, 1), (9, 13), (0, 13)], fill=w)
    d.rectangle([6, 24, 10, 27], fill=w)
    d.polygon([(15, 25), (15, 26), (10, 31), (10, 20)], fill=w)
    d = new('crossing', 3, 3)
    for x in (4, 20, 36):
        d.rectangle([x, 0, x + 7, 47], fill=w)
    new('stop', 3, 1).rectangle([0, 4, 47, 11], fill=w)
    d = new('parking', 3, 5)
    d.rectangle([0, 0, 47, 1], fill=w)
    d.rectangle([0, 0, 1, 79], fill=w)
    d.rectangle([46, 0, 47, 79], fill=w)
    d.rectangle([17, 26, 21, 53], fill=w)
    d.rectangle([17, 26, 28, 30], fill=w)
    d.rectangle([17, 38, 28, 42], fill=w)
    d.rectangle([27, 28, 31, 40], fill=w)
    return out


def marks():
    """Lo pintado en la carretera: piezas planas de un bloque de lado que el servidor estira y tiñe."""
    import random
    from PIL import Image
    rnd = random.Random(3)

    def worn(image):  # la pintura no es lisa: unos puntos más grises
        for x in range(image.width):
            for y in range(image.height):
                if image.getpixel((x, y))[3]:
                    k = rnd.choice((255, 255, 255, 246, 236))
                    image.putpixel((x, y), (k, k, k, 255))
        return image

    def write(name, texture, elements):
        write_json(OUT / 'models' / 'mark' / f'{name}.json', {'textures': {'0': f'{NS}:item/mark/{texture}', 'particle': f'{NS}:item/mark/{texture}'}, 'elements': elements})
        write_json(OUT / 'items' / 'mark' / f'{name}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:mark/{name}', 'tints': [{'type': 'minecraft:custom_model_data', 'index': 0, 'default': 0xF0F0EC}]}})

    def flat(x0, x1, z0, z1, uv):  # el suelo de la pieza está en el centro del modelo, a 8 de alto; se queda a dos centésimas de bloque
        return {'from': [x0, 8, z0], 'to': [x1, 8.3, z1], 'shade': False, 'faces': {'up': {'uv': uv, 'texture': '#0', 'tintindex': 0}}}
    folder = OUT / 'textures' / 'item' / 'mark'
    folder.mkdir(parents=True, exist_ok=True)
    worn(Image.new('RGBA', (16, 16), (255, 255, 255, 255))).save(folder / 'line.png')
    strip = lambda x, z0, z1: flat(x - 1.2, x + 1.2, z0, z1, [6, 0, 8, 16])
    write('solid', 'line', [strip(8, 0, 16)])
    write('double', 'line', [strip(5.8, 0, 16), strip(10.2, 0, 16)])
    for n in range(1, 5):
        each = 16 / n
        write(f'dash_{n}', 'line', [strip(8, i * each + each / 4, i * each + each * 3 / 4) for i in range(n)])
    for name, image in stamps().items():
        worn(image).save(folder / f'{name}.png')
        write(name, name, [flat(0, 16, 0, 16, [16, 16, 0, 0])])


def asphalt():
    """El asfalto: la losa de roble petrificada, con otra cara y otro nombre."""
    import random
    from PIL import Image
    rnd, mc = random.Random(7), OUT.parent / 'minecraft'
    top = Image.new('RGBA', (16, 16))
    for x in range(16):
        for y in range(16):
            k = rnd.choice((0, 0, 0, 3, 3, -4, -4, 7, 12 if rnd.random() < .3 else 0))
            top.putpixel((x, y), (54 + k, 55 + k, 59 + k, 255))
    side = top.copy()
    for x in range(16):  # la base de grava, por debajo de cada media altura
        for y in (6, 7, 14, 15):
            k = rnd.choice((0, 8, 16, -8)) + (0 if y % 2 else -10)
            side.putpixel((x, y), (92 + k, 88 + k, 84 + k, 255))
    for name, image in (('asphalt', top), ('asphalt_side', side)):
        path = OUT / 'textures' / 'block' / f'{name}.png'
        path.parent.mkdir(parents=True, exist_ok=True)
        image.save(path)
    faces = {'top': f'{NS}:block/asphalt', 'bottom': f'{NS}:block/asphalt', 'side': f'{NS}:block/asphalt_side'}
    for name, parent in (('asphalt_slab', 'slab'), ('asphalt_slab_top', 'slab_top'), ('asphalt', 'cube_bottom_top')):
        write_json(OUT / 'models' / 'block' / f'{name}.json', {'parent': f'minecraft:block/{parent}', 'textures': faces})
    write_json(mc / 'blockstates' / 'petrified_oak_slab.json', {'variants': {f'type={t}': {'model': f'{NS}:block/{m}'} for t, m in (('bottom', 'asphalt_slab'), ('top', 'asphalt_slab_top'), ('double', 'asphalt'))}})
    write_json(mc / 'items' / 'petrified_oak_slab.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/asphalt_slab'}})
    for word, langs in (('Asphalt', 'en_us en_gb en_au en_ca en_nz'), ('Asfalto', 'es_es es_mx es_ar es_cl es_ec es_uy es_ve pt_br pt_pt')):
        for lang in langs.split():
            write_json(mc / 'lang' / f'{lang}.json', {'block.minecraft.petrified_oak_slab': word})


def menus(maquinas, preview):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    mj.MENUS_JUGADOR.update(MENUS)
    sheet = Image.new('RGBA', (9 * (m.W * 2 + 12), 460), (40, 40, 44, 255))
    for n, (menu_id, finish) in enumerate({'panel': panel, 'cargo': cargo, 'modules': modules, 'plant': plant, 'mine': mine, 'fell': fell, 'dig': dig, 'roller': roller, 'car': car}.items()):
        im = mj.build_jugador(menu_id)
        finish(m, im)
        tex = OUT / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        write_json(OUT / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
            {'type': 'bitmap', 'file': f'{NS}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT, 'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
        ]})
        sheet.alpha_composite(im.resize((im.width * 2, im.height * 2), Image.NEAREST), (6 + n * (m.W * 2 + 12), 6))
    drawn = icons()
    # En la vista previa, cada icono en su casilla
    shown = [(0, 10, 'energy'), (0, 11, 'lights_auto'), (0, 12, 'cargo'), (0, 13, 'modules'), (0, 14, 'scan'), (0, 15, 'look_on'), (0, 16, 'drill_on'), (0, 22, 'arm_bite'), (0, 23, 'view_cab'), (0, 18, 'riders_trusted'), (0, 19, 'riders_all'), (0, 20, 'riders_nobody'), (1, 49, 'help'), (2, 40, 'help')]
    names = ('front', 'tool', 'rear', 'motion', 'chassis', 'engine', 'battery', 'boost', 'cooling', 'storage', 'lights_front', 'lights_rear', 'top', 'side', 'accessory')
    shown += [(2, slot, 'empty_' + name) for slot, name in zip([s for row in SLOTS for s in row[1]], names)] + [(1, i, 'closed') for i in range(27, 45)] + [(3, 4, 'pump_in'), (3, 22, 'plant_4'), (3, 31, 'energy'), (3, 40, 'pump_out'), (3, 49, 'help'), (3, 53, 'staff')]
    shown += [(7, 10 + i, 'mark_' + k) for i, k in enumerate(stamps())] + [(7, 21, 'mark_erase'), (7, 23, 'paint_white'), (8, 10, 'line_solid'), (8, 11, 'line_dash'), (8, 12, 'line_double'), (8, 13, 'line_dash_yellow'), (8, 14, 'paint_yellow'), (8, 15, 'paint_blue')]
    shown += [(0, 21, 'mine'), (4, 10, 'mine_length'), (4, 11, 'mine_lanes'), (4, 12, 'mine_zone'), (4, 14, 'cargo'), (4, 16, 'drill_off')]
    shown += [(5, 10, 'mine_length'), (5, 11, 'fell_lanes'), (5, 12, 'mine_zone'), (5, 14, 'cargo'), (5, 16, 'drill_off')]
    shown += [(6, 10, 'mine_length'), (6, 11, 'dig_lanes'), (6, 12, 'mine_zone'), (6, 13, 'dig_depth'), (6, 14, 'cargo'), (6, 16, 'drill_off')]
    for n, slot, name in shown:
        x, y = m.slot_xy(slot)
        sheet.alpha_composite(drawn[name].resize((32, 32), Image.NEAREST), (6 + n * (m.W * 2 + 12) + (x + 1) * 2, 6 + (y + 1) * 2))
    sheet.save(preview / 'menus.png')
    drawn['invisible'] = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for name, image in drawn.items():
        write_item(name, image)


if __name__ == '__main__':
    args = sys.argv[1:]
    skill = Path(args[0] if args else Path.home() / '.claude' / 'skills' / 'minecraft-models' / 'scripts')
    maquinas = Path(args[1] if len(args) > 1 else 'E:/Dev/sackito-network/infra/maquinas')
    preview = Path(args[2] if len(args) > 2 else HERE.parents[1] / 'docs' / 'vehicles' / 'arte')
    preview.mkdir(parents=True, exist_ok=True)
    models(skill, preview)
    asphalt()
    marks()
    menus(maquinas, preview)
