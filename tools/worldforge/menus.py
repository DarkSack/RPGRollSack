"""Fondos dibujados de los menús de RPGRoll-WorldForge, dentro del pack del jar (namespace rpgroll_worldforge).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Dungeons, con
una familia propia, «estratos»: el menú entero es un corte del terreno, del cielo (título) a la roca madre (barra
rápida). Los menús de tres filas llevan su paisaje arriba y los de lista, una cueva en la última fila. La placa del
título es oscura porque los títulos van en aguamarina. `menus.pack: auto` los usa donde haya SackResourcePack.

A diferencia de Dungeons, el icono de un botón no va en el fondo: es el modelo del propio ítem (items/menus/<icono>.json),
porque la mitad de los botones de WorldForge solo salen según el estado del mundo, preset o trabajo. El fondo pone la
consola donde se apoyan; una casilla sin botón se ve como consola vacía.

Las casillas son las de Screens.java: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I tools/worldforge/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import math
import random
import sys
from pathlib import Path

NS = 'rpgroll_worldforge'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'worldforge' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

LIST = list(range(45))

# id: (filas, contenido, consolas [(primera, última)], {casilla: icono}). Los iconos solo se usan en la vista previa.
MENUS = {
    'principal': (3, [], [(4, 4), (10, 14), (16, 16)],
                  {10: 'mundo', 11: 'capas', 12: 'pico', 13: 'escudo', 14: 'brujula', 16: 'cerrar'}),
    'mundo': (3, [], [(4, 4), (10, 12), (14, 15), (22, 22)],
              {10: 'apagar', 11: 'lupa', 12: 'cambiar', 14: 'pico', 15: 'escudo', 22: 'volver'}),
    'mundo_dormido': (3, [], [(4, 4), (10, 12), (22, 22)],
                      {10: 'encender', 11: 'lupa', 12: 'cambiar', 22: 'volver'}),
    'preset': (3, [], [(4, 4), (10, 11), (14, 15), (22, 22)],
               {10: 'validar', 11: 'duplicar', 14: 'exportar', 15: 'crear_mundo', 22: 'volver'}),
    'borrador': (3, [], [(4, 4), (10, 13), (22, 22)],
                 {10: 'validar', 11: 'duplicar', 12: 'semilla', 13: 'publicar', 22: 'volver'}),
    'radio': (3, [], [(11, 15), (22, 22)],
              {11: 'radio_0', 12: 'radio_1', 13: 'radio_2', 14: 'radio_4', 15: 'radio_8', 22: 'volver'}),
    'trabajo': (3, [], [(4, 4), (10, 10), (12, 14), (22, 22)],
                {10: 'si', 12: 'no', 13: 'restaurar', 14: 'bandera', 22: 'volver'}),
    'plan': (3, [], [(4, 4), (11, 11), (15, 15)], {11: 'si', 15: 'no'}),
    'confirmar': (3, [], [(11, 11), (13, 13), (15, 15)], {11: 'si', 15: 'no'}),
    'zona': (3, [], [(4, 4), (11, 11), (22, 22)], {11: 'desproteger', 22: 'volver'}),
    'mundos': (6, LIST, [(49, 50)], {49: 'volver', 50: 'crear_mundo'}),
    'presets': (6, LIST, [(49, 50)], {49: 'volver', 50: 'crear'}),
    'elegir': (6, LIST, [(49, 49)], {49: 'volver'}),
    'trabajos': (6, LIST, [(49, 49)], {49: 'volver'}),
    'zonas': (6, LIST, [(45, 45), (49, 49)], {49: 'volver'}),
}

# Iconos a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'mundo': ['....ttttt....', '..ttnnttttt..', '.tnnnnnttttt.', '.nnnnnnttntT.', 'tnnnnntttnntT', 'ttnnntttnnnnT',
              'tttnntttnnnnT', 'ttttnttttnnNT', 'tttttttttnNTT', '.tttnntttNTT.', '.ttnnnnttTTT.', '..tnnNTTTTT..',
              '....TTTTT....'],
    'pico': ['...ttttt.....', '..twwwttt....', '..Tttttttt...', '.....TTbtt...', '......bBttt..', '.....bB.Ttt..',
             '....bB...Ttt.', '...bB....Ttt.', '..bB.....Ttt.', '.bB.......T..', 'bB...........', 'B............'],
    'escudo': ['.....ttt.....', '.ttttwwttttt.', '.twwwwttttTT.', '.twwtttyttTT.', '.twttttytttT.', '.twttyyyyytT.',
               '.tttttyyyttT.', '.tttttyttttT.', '..tttttttTT..', '..TttttttTT..', '...TttttTT...', '....TTTTT....',
               '......T......'],
    'brujula': ['....yyyyy....', '..yydddddYY..', '.yddddddddrY.', '.ydddddddrrY.', 'yddddddrrrddY', 'yddddrrrrdddY',
                'yddddrwrddddY', 'ydddwwwwddddY', 'yddwwwddddddY', '.ywwdddddddY.', '.ywddddddddY.', '..YYdddddYY..',
                '....YYYYY....'],
    'crear': ['....nnnnn....', '....nwwnn....', '....nwnnn....', '....nwnnn....', 'nnnnnwnnnnnnn', 'nwwwwwnnnnnnn',
              'nwnnnnnnnnnnN', 'nnnnnnnnnnnnN', 'nNNNNnnnNNNNN', '....nnnnN....', '....nnnnN....', '....nnnnN....',
              '....NNNNN....'],
    'encender': ['.....www.....', '.....wnn.....', '..nn.wnn.nn..', '.nnn.wnn.nnn.', 'nnn..wnn..nnn', 'nn...wnn...nn',
                 'nn...nnn...nn', 'nn.........nn', 'nnn.......nnN', '.nnn.....nnN.', '.nnnnnnnnnNN.', '..NnnnnnNNN..',
                 '....NNNNN....'],
    'apagar': ['.....www.....', '.....wrr.....', '..rr.wrr.rr..', '.rrr.wrr.rrr.', 'rrr..wrr..rrr', 'rr...wrr...rr',
               'rr...rrr...rr', 'rr.........rr', 'rrr.......rrR', '.rrr.....rrR.', '.rrrrrrrrrRR.', '..RrrrrrRRR..',
               '....RRRRR....'],
    'lupa': ['...ggggg.....', '..gtttttg....', '.gtwwttttg...', 'gtwwttttttG..', 'gtwtttttttG..', 'gttttttttTG..',
             'gttttttttTG..', '.gtttttTTG...', '..gttTTTGb...', '...GGGGGbbb..', '........Bbbb.', '.........Bbbb',
             '..........BB.'],
    'cambiar': ['...n.........', '..nn.........', '.nnnnnnnnnn..', 'nnnnnnnnnnnn.', '.NnnNNNNNnnn.', '..Nn.....nnN.',
                '...N.....NN..', '..tt.....t...', '.ttt.....tt..', '.tttttttttttt', '..ttttttttttT', '..TTTTTTTttT.',
                '.........tT..'],
    'validar': ['.ccccccccc...', '.cwwwwwwwCc..', '.cwBBBBwwCCc.', '.cwwwwwwwwwC.', '.cwBBBBBBwwC.', '.cwwwwwwwwnn.',
                '.cwBBBwwwnnn.', '.cwwwwwwnnN..', '.cnnwwwnnnC..', '.cnnnwnnnwC..', '.cwnnnnnwwC..', '.cwwnnnwwwC..',
                '.CCCCnCCCCC..'],
    'duplicar': ['ccccccccc....', 'cwwwwwwwC....', 'cwBBBBwwC....', 'cwwwwwwwC....', 'cwBBccccccccc', 'cwwwcwwwwwwwC',
                 'cwBBcwBBBBwwC', 'cwwwcwwwwwwwC', 'CCCCcwBBBBBwC', '....cwwwwwwwC', '....cwBBBwwwC', '....cwwwwwwwC',
                 '....CCCCCCCCC'],
    'semilla': ['.....nn......', '...nnnN.nnn..', '..nnnN.nnnnn.', '..nNN.nnnNNn.', '...N..nNN....', '....N.N......',
                '.....nN......', '.....nN......', '...cccccc....', '..cwccccCC...', '..cccccccC...', '..CccccCCC...',
                '....CCCC.....'],
    'publicar': ['......n......', '.....nnn.....', '....nnnnn....', '...nnnnnnn...', '..nnnnnnnnn..', '.....nnN.....',
                 '.....nnN.....', '.yy..nnN..yy.', '.yy..nnN..yY.', '.yy..NNN..yY.', '.yy.......yY.', '.yyyyyyyyyyY.',
                 '.YYYYYYYYYYY.'],
    'exportar': ['......y......', '.....yyy.....', '....yyyyy....', '.....yyY.....', '.....yyY.....', '.bbbbyyYbbbb.',
                 '.bbbbyyYbbbb.', '.BBBBBBBBBBB.', '.kkkkgggkkkk.', '.bbbbgGgbbbb.', '.bbbbgggbbbb.', '.bbbbbbbbbbb.',
                 '.BBBBBBBBBBB.'],
    'restaurar': ['....ttttt....', '..ttttttttt..', '.ttt.....ttt.', '.tt.......tT.', 'tttt......tT.', '.tt...bbbbbbb',
                  '..t...bbbbbbb', '......BBBBBBB', '......kkgggkk', '.tt...bbgGgbb', '.ttt..bbbbbbb', '..ttt.bbbbbbb',
                  '....t.BBBBBBB'],
    'bandera': ['.b...........', '.bwwww...ww..', '.bwwwwwwwwwg.', '.bwwwwwwwwwg.', '.bwwwwwwwwwg.', '.bgwwwwwwwgg.',
                '.bggggwwwgg..', '.b...gggg....', '.b...........', '.b...........', '.b...........', '.B...........',
                'GGG..........'],
    'si': ['...........nn', '..........nnn', '.........nnnN', '........nnnN.', '.......nnnN..', 'nn....nnnN...',
           'nnn..nnnN....', 'Nnnnnnnn.....', '.NnnnnN......', '..NnnN.......', '...NN........'],
    'no': ['rr.......rr..', 'rrr.....rrrR.', '.rrr...rrrR..', '..rrr.rrrR...', '...rrrrrR....', '....rrrR.....',
           '...rrrrrR....', '..rrrRrrrR...', '.rrrR.RrrrR..', 'rrrR...RrrrR.', 'RrR.....RrR..'],
}

EARTH = (122, 84, 56)
STONE = (118, 116, 118)
DEEP = (66, 68, 78)
BEDROCK = (40, 40, 46)
GRASS = (104, 172, 72)
TEAL = (84, 204, 184)
FACE = (24, 32, 40)
HOLE = (40, 40, 46)
NIGHT = {'mundo_dormido', 'confirmar'}


def cube():
    """Un bloque de terreno en perspectiva: hierba, tierra, piedra y roca profunda."""
    rows = [['.'] * 13 for _ in range(13)]
    for x in range(13):
        half = 3 - abs(x - 6) // 2
        for y in range(3 - half, 4 + half):
            rows[y][x] = 'n'
        for k, y in enumerate(range(4 + half, min(13, 10 + half))):
            rows[y][x] = ('Nbbggd' if x < 6 else 'NBBGGd')[k]
    return [''.join(r) for r in rows]


def radius(size):
    """Chunks alrededor del jugador: cuanto más radio, más cuadro."""
    rows = [['T' if (x + y) % 2 == 0 and x % 2 == 0 else 'd' for x in range(13)] for y in range(13)]
    a, b = 6 - size, 6 + size
    for y in range(a, b + 1):
        for x in range(a, b + 1):
            rows[y][x] = 'y' if x in (a, b) or y in (a, b) else 'n' if (x + y) % 2 else 'N'
    rows[6][6] = 'r'
    return [''.join(r) for r in rows]


def overlay(base, badge, x0, y0):
    """Una insignia encima de un icono, con un píxel de tinta alrededor."""
    rows = [list(r) for r in base]
    marks = {(x0 + c, y0 + r): ch for r, line in enumerate(badge) for c, ch in enumerate(line) if ch != '.'}
    for x, y in marks:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if 0 <= x + dx < 13 and 0 <= y + dy < 13:
                rows[y + dy][x + dx] = 'k'
    for (x, y), ch in marks.items():
        rows[y][x] = ch
    return [''.join(r) for r in rows]


SPRITES['capas'] = cube()
SPRITES['crear_mundo'] = overlay(SPRITES['mundo'], ['..n..', '..n..', 'nnnnn', '..n..', '..n..'], 8, 8)
SPRITES['desproteger'] = overlay(SPRITES['escudo'], ['r...r', '.r.r.', '..r..', '.r.r.', 'r...r'], 8, 8)
for chunks, half_side in ((0, 1), (1, 2), (2, 3), (4, 4), (8, 6)):
    SPRITES[f'radio_{chunks}'] = radius(half_side)


def strata(m, mj):
    """La familia. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W

    class Estratos(mj.Family):
        name = 'estratos'
        base, light, dark, edge = STONE, (150, 148, 150), (70, 68, 74), (18, 18, 24)
        slot_fill, slot_shadow = HOLE, (18, 18, 24)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = (186, 188, 194), (18, 18, 24), TEAL
        menu, rows, panels = '', 3, []

        # ---- terreno

        def layer(self, x, y):
            """Material de un píxel según su profundidad; las capas ondulan."""
            top, h = 17 + self.rows * 18, 114 + self.rows * 18
            wave = 1.6 * math.sin(x / 9) + 1.1 * math.sin(x / 4 + 2)
            ground = 34 if self.rows == 3 else 17
            if y < ground:
                return 'sky'
            if y < ground + 3 + (x * 7 % 5 == 0):
                return 'grass'
            if y < ground + (17 if self.rows == 3 else 26) + wave:
                return 'earth'
            if y < top + 1:
                return 'stone'
            return 'deep' if y < h - 11 + wave else 'bedrock'

        def fill(self, d, x0, y0, x1, y1):
            rnd = random.Random(f'{self.menu}{y0}')
            night = self.menu in NIGHT
            grass = (150, 172, 190) if self.menu == 'mundo_dormido' else (96, 74, 66) if self.menu == 'confirmar' \
                else (206, 170, 104) if self.menu == 'preset' else GRASS
            tones = {'earth': EARTH, 'stone': STONE, 'deep': DEEP, 'bedrock': BEDROCK, 'grass': grass}
            px = d._image.load()
            for y in range(y0, y1 + 1):
                x = x0
                while x <= x1:
                    kind, run = self.layer(x, y), rnd.choice((1, 2, 2, 3))
                    if kind == 'sky':
                        color, run = self.sky(y), 1
                    else:
                        tone = rnd.choice((-0.16, -0.08, 0, 0, 0, 0.07, 0.13))
                        color = mix(tones[kind], white if tone > 0 else ink, abs(tone))
                        if night and kind in ('earth', 'stone'):
                            color = mix(color, (30, 34, 60), 0.25)
                    for k in range(x, min(x + run, x1 + 1)):
                        px[k, y] = (*color, 255)
                    x += run

        def sky(self, y):
            top, low = {'mundo_dormido': ((14, 18, 44), (44, 58, 104)), 'confirmar': ((42, 14, 22), (150, 48, 34)),
                        'preset': ((86, 150, 196), (246, 214, 158))}.get(self.menu, ((74, 146, 208), (176, 222, 240)))
            return mix(top, low, min(1, y / 34))

        # ---- casillas y placas

        def slot(self, d, x, y):
            """El filo de luz de la casilla toma el color de su capa."""
            top = 17 + self.rows * 18
            tone = {'earth': EARTH, 'stone': STONE}.get(self.layer(width // 2, y + 9), (96, 100, 114))
            self.slot_light = mix(tone, white, 0.12) if y < top else (104, 108, 122)
            super().slot(d, x, y)

        def tile(self, d, cx, cy, color, size=9):
            """Las consolas se dibujan enteras en finish(), no casilla a casilla."""

        def console(self, d, first, last):
            (x0, y0), (x1, _) = m.slot_xy(first), m.slot_xy(last)
            x0, x1, y1 = x0 - 1, x1 + 19, y0 + 19
            y0 -= 1
            d.rectangle([x0, y0, x1, y1], fill=self.edge)
            d.rectangle([x0 + 1, y0 + 1, x1 - 1, y1 - 1], fill=TEAL)
            d.line([(x0 + 1, y0 + 1), (x1 - 1, y0 + 1)], fill=mix(TEAL, white, 0.45))
            d.line([(x0 + 1, y1 - 1), (x1 - 1, y1 - 1)], fill=mix(TEAL, ink, 0.45))
            d.rectangle([x0 + 3, y0 + 3, x1 - 3, y1 - 3], fill=FACE, outline=mix(TEAL, ink, 0.72))
            for i in range(first, last):
                x = m.slot_xy(i)[0] + 18
                for y in range(y0 + 6, y1 - 5, 3):
                    d.point((x, y), fill=mix(TEAL, ink, 0.6))

        def pill(self, d, x1):
            board = (22, 30, 42)
            d.rectangle([4, 4, x1, 15], fill=board, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(board, white, 0.18))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(board, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=TEAL)

        def frame_border(self, d, h):
            super().frame_border(d, h)
            d.rectangle([1, 1, width - 2, h - 2], outline=(52, 60, 70))
            d.rectangle([2, 2, width - 3, h - 3], outline=(96, 108, 120))
            for x, y, sx, sy in [(1, 1, 1, 1), (width - 2, 1, -1, 1), (1, h - 2, 1, -1), (width - 2, h - 2, -1, -1)]:
                d.polygon([(x, y), (x + 7 * sx, y), (x + 7 * sx, y + 2 * sy), (x + 2 * sx, y + 2 * sy),
                           (x + 2 * sx, y + 7 * sy), (x, y + 7 * sy)], fill=TEAL, outline=ink)
                d.point((x + sx, y + sy), fill=white)

        # ---- piezas del paisaje (la línea del suelo es y = 33)

        def ridge(self, d, points, fill, cap=None):
            """Sierra al fondo; points = [(x, y)] de las cumbres y valles."""
            d.polygon([(points[0][0], 33), *points, (points[-1][0], 33)], fill=fill)
            for (xa, ya), (xb, yb) in zip(points, points[1:]):
                d.line([(xa, ya), (xb, yb)], fill=mix(fill, white, 0.22))
            if cap:
                for (_, before), (x, y), (_, after) in zip(points, points[1:], points[2:]):
                    if y < before and y < after:
                        d.polygon([(x, y), (x - 3, y + 4), (x - 1, y + 3), (x, y + 5), (x + 2, y + 3), (x + 3, y + 4)], fill=cap)

        def tree(self, d, x, leaf=(66, 138, 60), base=33):
            d.rectangle([x, base - 4, x + 1, base], fill=(100, 66, 40))
            d.rectangle([x - 3, base - 8, x + 4, base - 5], fill=leaf)
            d.rectangle([x - 2, base - 10, x + 3, base - 8], fill=mix(leaf, white, 0.14))
            d.line([(x - 3, base - 5), (x + 4, base - 5)], fill=mix(leaf, ink, 0.3))

        def pine(self, d, x, leaf=(46, 104, 74), snow=None):
            d.line([(x, 31), (x, 33)], fill=(92, 60, 38))
            for k, half in enumerate((0, 1, 2, 1, 2, 3, 2, 3, 4)):
                d.line([(x - half, 22 + k), (x + half, 22 + k)], fill=leaf)
                if snow and k in (0, 1, 3, 6):
                    d.line([(x - half, 22 + k), (x, 22 + k)], fill=snow)

        def house(self, d, x, wall=(196, 164, 116), roof=(150, 72, 54), lit=(255, 226, 130)):
            d.rectangle([x, 27, x + 11, 33], fill=wall, outline=mix(wall, ink, 0.45))
            d.polygon([(x - 2, 27), (x + 5, 21), (x + 6, 21), (x + 13, 27)], fill=roof, outline=mix(roof, ink, 0.4))
            d.rectangle([x + 2, 29, x + 4, 31], fill=lit)
            d.rectangle([x + 7, 29, x + 9, 33], fill=(92, 58, 38))

        def cloud(self, d, x, y, color=(240, 248, 252)):
            d.rectangle([x, y + 1, x + 14, y + 2], fill=color)
            d.rectangle([x + 3, y, x + 10, y], fill=color)

        def sparkle(self, d, points, color):
            for x, y in points:
                d.point((x, y), fill=color)

        # ---- piezas del subsuelo

        def cave(self, d, x0, y0, x1, y1, dark=(26, 24, 32)):
            """Hueco irregular en la roca."""
            rnd = random.Random(f'{x0}{y0}{self.menu}')
            for x in range(x0, x1 + 1):
                edge = max(0, 4 - min(x - x0, x1 - x))
                a, b = y0 + edge + rnd.randint(0, 1), y1 - edge
                if a <= b:
                    d.line([(x, a), (x, b)], fill=dark)
                    d.point((x, a - 1), fill=mix(STONE, ink, 0.5))

        def lava(self, d, x0, x1, y0, y1):
            for y in range(y0, y1 + 1):
                d.line([(x0, y), (x1, y)], fill=mix((255, 178, 62), (206, 62, 26), (y - y0) / max(1, y1 - y0)))
            for x in range(x0 + 1, x1, 5):
                d.line([(x, y0), (x + 1, y0)], fill=(255, 232, 140))

        def ore(self, d, x, y, color):
            """Veta: pepitas con su brillo sobre la roca."""
            for dx, dy in ((0, 0), (3, -2), (5, 1), (1, 3), (-3, 2), (7, -1)):
                d.rectangle([x + dx, y + dy, x + dx + 1, y + dy + 1], fill=color)
                d.point((x + dx, y + dy), fill=mix(color, white, 0.55))
                d.point((x + dx + 1, y + dy + 1), fill=mix(color, ink, 0.4))

        def crystals(self, d, x, base, color, sizes=(5, 9, 6), step=5):
            for k, size in enumerate(sizes):
                cx = x + k * step
                d.polygon([(cx - 2, base), (cx - 2, base - size + 2), (cx, base - size), (cx + 2, base - size + 2),
                           (cx + 2, base)], fill=color, outline=mix(color, ink, 0.55))
                d.line([(cx - 1, base - 1), (cx - 1, base - size + 3)], fill=mix(color, white, 0.6))

        def fossil(self, d, x, y):
            bone = (226, 220, 200)
            d.line([(x, y), (x + 26, y)], fill=bone)
            for k in range(3, 20, 4):
                d.arc([x + k, y - 6, x + k + 4, y + 6], 90, 270, fill=bone)
            d.polygon([(x + 24, y - 4), (x + 29, y - 4), (x + 35, y - 1), (x + 35, y + 1), (x + 24, y + 1)], fill=bone)
            d.rectangle([x + 27, y - 2, x + 28, y - 1], fill=ink)
            d.line([(x + 25, y + 3), (x + 33, y + 3)], fill=bone)
            self.sparkle(d, [(x + 28, y + 2), (x + 30, y + 2), (x + 32, y + 2)], mix(bone, ink, 0.3))

        def glow(self, d, cx, cy, reach, box, color, strength=0.5):
            """Luz en tres anillos: a píxel, sin degradado fino."""
            px, (x0, y0, x1, y1) = d._image.load(), box
            for y in range(max(y0, cy - reach), min(y1, cy + reach) + 1):
                for x in range(max(x0, cx - reach), min(x1, cx + reach) + 1):
                    t = 1 - math.hypot(x - cx, y - cy) / reach
                    if t > 0:
                        px[x, y] = (*mix(px[x, y][:3], color, strength * (1 + int(t * 3)) / 3), 255)

        # ---- un paisaje por menú

        def banner(self, d, y0, y1):
            getattr(self, 'sky_' + self.menu)(d)
            self.under(d)

        def under(self, d):
            """Lo que hay bajo tierra, a los lados del botón de volver."""
            left, right = {'principal': ('lava', 'amatista'), 'mundo': ('agua', 'menas'), 'mundo_dormido': ('hielo', 'hierro'),
                           'preset': ('fosil', 'oro'), 'borrador': ('menas', 'fosil'), 'radio': ('hierro', 'menas'),
                           'trabajo': ('mina', 'oro'), 'plan': ('lava', 'agua'), 'confirmar': ('lava', 'lava'),
                           'zona': ('camara', 'amatista')}[self.menu]
            for x, kind in ((10, left), (104, right)):
                self.pocket(d, x, kind)

        def pocket(self, d, x, kind):
            y0, y1 = 55, 69
            if kind in ('lava', 'agua', 'amatista', 'hielo', 'mina', 'camara'):
                self.cave(d, x, y0, x + 60, y1)
            if kind == 'lava':
                self.lava(d, x + 5, x + 55, y1 - 4, y1)
                self.glow(d, x + 30, y1 - 4, 22, (x + 4, y0 + 2, x + 56, y1 - 5), (240, 110, 40), 0.45)
                for k in (14, 33, 44):
                    d.polygon([(x + k, y0 + 1), (x + k + 4, y0 + 1), (x + k + 2, y0 + 6)], fill=STONE)
            elif kind == 'agua':
                for y in range(y1 - 6, y1 + 1):
                    d.line([(x + 5, y), (x + 55, y)], fill=mix((92, 176, 226), (28, 74, 140), (y - y1 + 6) / 6))
                for k in (9, 24, 41):
                    d.line([(x + k, y1 - 6), (x + k + 6, y1 - 6)], fill=(190, 232, 250))
                self.sparkle(d, [(x + 18, y1 - 3), (x + 19, y1 - 3), (x + 37, y1 - 2), (x + 38, y1 - 2)], (246, 158, 70))
            elif kind == 'amatista':
                self.glow(d, x + 30, y1, 24, (x + 4, y0 + 2, x + 56, y1), (150, 90, 220), 0.4)
                self.crystals(d, x + 10, y1, (176, 116, 236), (6, 10, 7, 11, 8, 12, 7, 9, 5))
            elif kind == 'hielo':
                self.crystals(d, x + 10, y1, (142, 200, 232), (5, 8, 11, 7, 4, 7, 10, 6, 5))
            elif kind == 'mina':
                for k in (8, 30, 52):
                    d.rectangle([x + k, y0 + 2, x + k + 2, y1], fill=(132, 90, 52), outline=(74, 48, 30))
                d.rectangle([x + 5, y0 + 2, x + 57, y0 + 4], fill=(150, 104, 62), outline=(74, 48, 30))
                self.rails(d, x + 5, x + 55, y1)
                self.cart(d, x + 14, y1 - 2)
                self.torch(d, x + 41, y0 + 9, (x + 4, y0 + 5, x + 56, y1))
            elif kind == 'camara':
                d.rectangle([x + 6, y0 + 2, x + 54, y1], fill=(78, 82, 94), outline=ink)
                d.rectangle([x + 8, y0 + 4, x + 52, y1], fill=(34, 34, 44))
                for k in (14, 36):
                    d.rectangle([x + k, y1 - 6, x + k + 10, y1], fill=(158, 102, 52), outline=ink)
                    d.line([(x + k + 1, y1 - 4), (x + k + 9, y1 - 4)], fill=(80, 48, 26))
                    d.rectangle([x + k + 4, y1 - 5, x + k + 6, y1 - 3], fill=(248, 210, 98))
                self.torch(d, x + 30, y0 + 9, (x + 9, y0 + 5, x + 51, y1))
            elif kind == 'fosil':
                self.fossil(d, x + 14, 62)
            else:
                colors = {'menas': ((94, 226, 226), (222, 70, 62)), 'oro': ((250, 208, 86), (250, 208, 86)),
                          'hierro': ((226, 178, 146), (44, 44, 52))}[kind]
                self.ore(d, x + 13, 60, colors[0])
                self.ore(d, x + 40, 64, colors[1])

        def rails(self, d, x0, x1, y):
            for x in range(x0, x1, 4):
                d.line([(x, y), (x + 1, y)], fill=(118, 80, 48))
            d.line([(x0, y - 1), (x1, y - 1)], fill=(176, 180, 190))

        def cart(self, d, x, y):
            d.polygon([(x, y - 6), (x + 13, y - 6), (x + 11, y - 1), (x + 2, y - 1)], fill=(120, 124, 136), outline=ink)
            for k, color in ((2, (94, 226, 226)), (5, (250, 208, 86)), (8, (222, 70, 62))):
                d.rectangle([x + k, y - 8, x + k + 2, y - 6], fill=color, outline=mix(color, ink, 0.5))
            for k in (3, 9):
                d.rectangle([x + k, y - 1, x + k + 1, y], fill=(40, 40, 48))

        def torch(self, d, x, y, box):
            self.glow(d, x, y, 13, box, (255, 176, 80), 0.5)
            d.line([(x, y + 1), (x, y + 5)], fill=(132, 90, 52))
            d.rectangle([x - 1, y - 2, x + 1, y], fill=(255, 190, 72))
            d.point((x, y - 1), fill=(255, 244, 190))

        def sky_principal(self, d):
            d.ellipse([14, 17, 24, 27], fill=(255, 226, 120), outline=(255, 244, 190))
            self.cloud(d, 34, 18)
            self.cloud(d, 146, 19)
            self.ridge(d, [(28, 33), (40, 22), (48, 28), (58, 19), (76, 33)], (122, 150, 176), white)
            self.ridge(d, [(100, 33), (112, 24), (120, 29), (131, 20), (150, 33)], (122, 150, 176), white)
            for x in (30, 70, 106, 162):
                self.tree(d, x)
            self.house(d, 126)
            self.house(d, 144, roof=(70, 104, 150))

        def sky_mundo(self, d):
            self.cloud(d, 12, 19)
            self.cloud(d, 124, 18)
            self.ridge(d, [(4, 33), (18, 25), (28, 29), (44, 18), (62, 30), (70, 33)], (110, 142, 150), white)
            d.rectangle([98, 30, 140, 33], fill=(74, 158, 214))
            for x in (101, 114, 129):
                d.line([(x, 31), (x + 5, 31)], fill=(186, 230, 248))
            for x in (14, 26, 68, 146, 156):
                self.tree(d, x)
            self.tree(d, 165, (96, 158, 62))
            d.polygon([(110, 29), (124, 29), (121, 32), (113, 32)], fill=(132, 86, 50), outline=ink)
            d.line([(117, 21), (117, 29)], fill=(92, 60, 38))
            d.polygon([(118, 21), (124, 27), (118, 27)], fill=white)

        def sky_mundo_dormido(self, d):
            stars = [(12, 20), (24, 18), (37, 23), (51, 18), (66, 21), (104, 19), (117, 23), (128, 18), (158, 25), (166, 19)]
            self.sparkle(d, stars, (232, 238, 255))
            d.ellipse([136, 17, 147, 28], fill=(236, 238, 226))
            d.ellipse([140, 16, 150, 26], fill=self.sky(20))
            self.ridge(d, [(4, 33), (18, 25), (28, 29), (44, 19), (62, 30), (70, 33)], (62, 76, 116), (206, 220, 240))
            self.ridge(d, [(98, 33), (112, 27), (122, 31), (134, 25), (152, 33)], (54, 66, 104), (206, 220, 240))
            for x in (14, 28, 66, 104, 126, 158, 167):
                self.pine(d, x, (36, 62, 78), (212, 226, 242))

        def sky_preset(self, d):
            # Mesetas a franjas: un preset es la receta de las capas.
            bands = [(204, 112, 62), (226, 152, 88), (168, 78, 52), (236, 188, 126), (190, 96, 58)]
            for x0, x1, y0 in ((8, 34, 20), (40, 72, 24), (104, 128, 23), (136, 166, 19)):
                for k, y in enumerate(range(y0, 34)):
                    lean = (y - y0) // 4
                    d.line([(x0 - lean, y), (x1 + lean, y)], fill=bands[k // 2 % 5])
                    d.point((x1 + lean, y), fill=mix(bands[k // 2 % 5], ink, 0.35))
                d.line([(x0, y0), (x1, y0)], fill=(250, 220, 164))
            for x in (37, 131):
                d.rectangle([x, 26, x + 1, 33], fill=(74, 138, 66))
                d.line([(x - 2, 28), (x - 2, 30)], fill=(74, 138, 66))
                d.point((x - 1, 30), fill=(74, 138, 66))
                d.line([(x + 3, 27), (x + 3, 29)], fill=(74, 138, 66))
                d.point((x + 2, 29), fill=(74, 138, 66))

        def sheet(self, d):
            """Papel de plano con cuadrícula, para lo que aún no existe."""
            paper, grid = (30, 74, 128), (50, 98, 154)
            d.rectangle([4, 17, width - 5, 33], fill=paper)
            for x in range(8, width - 5, 8):
                d.line([(x, 17), (x, 33)], fill=grid)
            for y in (21, 29):
                d.line([(4, y), (width - 5, y)], fill=grid)

        def sky_borrador(self, d):
            self.sheet(d)
            chalk = (206, 230, 250)
            d.line([(8, 32), (22, 22), (30, 27), (44, 19), (62, 32), (74, 32)], fill=chalk)
            for x in range(8, 74, 4):
                d.line([(x, 32), (x + 1, 32)], fill=chalk)
            for x in (104, 118):
                d.rectangle([x, 20, x + 7, 26], outline=chalk)
                d.line([(x + 3, 26), (x + 3, 32)], fill=chalk)
            d.rectangle([134, 25, 146, 32], outline=chalk)
            d.line([(132, 25), (140, 19), (148, 25)], fill=chalk)
            # El lápiz que lo está dibujando.
            d.line([(155, 31), (166, 20)], fill=(250, 208, 86), width=3)
            d.line([(154, 32), (155, 31)], fill=ink)
            d.rectangle([165, 19, 167, 21], fill=(232, 120, 120))

        def sky_radio(self, d):
            # Mapa desde arriba, a chunks, con el jugador en medio y los cuadros del radio.
            rnd = random.Random('mapa')
            for gx in range(4, width - 4, 4):
                for gy in range(17, 34, 4):
                    river = abs(gx - 52 - gy * 0.6) < 5 or abs(gx - 122 + gy * 0.4) < 4
                    color = (74, 150, 210) if river else rnd.choice([(96, 164, 74), (84, 148, 66), (110, 176, 84), (70, 128, 62)])
                    d.rectangle([gx, gy, min(gx + 3, width - 5), min(gy + 3, 33)], fill=color)
            for half, color in ((34, (250, 208, 86)), (18, (250, 226, 150)), (6, white)):
                x0, x1 = 88 - half, 88 + half
                y0, y1 = max(17, 25 - half), min(33, 25 + half)
                if half < 8:
                    d.rectangle([x0, y0, x1, y1], outline=color)
                else:
                    for x in (x0, x1):
                        for y in range(17, 34, 3):
                            d.line([(x, y), (x, min(33, y + 1))], fill=color)
            d.rectangle([87, 24, 89, 26], fill=(222, 68, 60), outline=ink)

        def sky_trabajo(self, d):
            self.cloud(d, 16, 19)
            self.ridge(d, [(4, 33), (20, 25), (34, 31), (40, 33)], (122, 150, 176))
            self.tree(d, 12)
            # Andamio con la grúa que devuelve los bloques a su sitio.
            wood, dark = (176, 128, 76), (104, 70, 40)
            for x in (46, 58, 70):
                d.line([(x, 20), (x, 33)], fill=wood)
            for y in (20, 26, 32):
                d.line([(46, y), (70, y)], fill=dark)
            d.line([(46, 26), (58, 20)], fill=dark)
            d.line([(58, 32), (70, 26)], fill=dark)
            d.line([(108, 18), (108, 33)], fill=(250, 190, 60), width=2)
            d.line([(102, 18), (146, 18)], fill=(250, 190, 60), width=2)
            d.line([(138, 19), (138, 23)], fill=ink)
            d.rectangle([134, 23, 142, 29], fill=EARTH, outline=ink)
            d.rectangle([135, 24, 141, 25], fill=GRASS)
            d.rectangle([128, 31, 148, 33], fill=(84, 58, 40))
            self.tree(d, 156)
            self.tree(d, 165, (96, 158, 62))

        def sky_plan(self, d):
            # Antes y después, con el plan en medio.
            for y in range(17, 34):
                d.line([(4, y), (78, y)], fill=mix((108, 104, 112), (160, 146, 138), (y - 17) / 16))
            self.ridge(d, [(4, 33), (14, 24), (22, 30), (32, 26), (40, 33)], (94, 88, 92))
            d.rectangle([5, 32, 78, 33], fill=(104, 84, 66))
            d.ellipse([44, 29, 66, 37], fill=(66, 52, 44))
            for x in (22, 58):
                d.line([(x, 25), (x, 32)], fill=(70, 54, 44))
                d.line([(x, 27), (x + 3, 25)], fill=(70, 54, 44))
                d.line([(x, 29), (x - 3, 27)], fill=(70, 54, 44))
            self.ridge(d, [(98, 33), (112, 23), (122, 29), (134, 20), (150, 33)], (122, 150, 176), white)
            for x in (115, 126, 152, 165):
                self.tree(d, x)
            for cx in (71, 104):
                m_arrow = [(cx - 3, 21), (cx, 21), (cx, 19), (cx + 4, 22), (cx, 25), (cx, 23), (cx - 3, 23)]
                d.polygon(m_arrow, fill=(250, 208, 86), outline=ink)

        def sky_confirmar(self, d):
            self.sparkle(d, [(16, 20), (33, 23), (47, 18), (130, 19), (146, 24), (161, 20)], (255, 176, 80))
            self.ridge(d, [(4, 33), (16, 27), (30, 31), (44, 25), (58, 33)], (72, 34, 38))
            self.ridge(d, [(118, 33), (134, 26), (146, 31), (160, 24), (171, 30)], (72, 34, 38))
            self.glow(d, 88, 20, 34, (4, 17, width - 5, 33), (255, 150, 60), 0.55)
            d.polygon([(54, 33), (78, 21), (98, 21), (122, 33)], fill=(44, 30, 38), outline=(20, 14, 20))
            d.polygon([(79, 21), (97, 21), (93, 24), (83, 24)], fill=(255, 190, 70))
            for x, y in ((86, 17), (90, 18), (82, 18), (94, 17), (88, 19)):
                d.rectangle([x, y, x + 1, y + 2], fill=(255, 150, 50))
            for points in ([(84, 23), (80, 27), (82, 30), (76, 33)], [(92, 23), (96, 28), (94, 33)]):
                d.line(points, fill=(246, 112, 40), width=2)

        def sky_zona(self, d):
            self.cloud(d, 12, 19)
            self.ridge(d, [(4, 33), (18, 25), (30, 30), (40, 33)], (122, 150, 176))
            for x0, x1 in ((40, 76), (100, 160)):
                box = [x0, 18, x1, 48]
                self.glow(d, (x0 + x1) // 2, 32, (x1 - x0) // 2, (x0, 18, x1, 33), (150, 246, 232), 0.5)
                d.arc(box, 180, 360, fill=(212, 255, 248))
                d.arc([x0 + 1, 19, x1 - 1, 48], 180, 360, fill=TEAL)
            self.house(d, 52)
            self.house(d, 112, roof=(70, 104, 150))
            self.tree(d, 134)
            self.tree(d, 146, (96, 158, 62))
            for x in range(166, 171, 4):
                d.line([(x, 29), (x, 33)], fill=(150, 104, 62))
            d.line([(162, 31), (171, 31)], fill=(150, 104, 62))
            self.tree(d, 12)

        # ---- una cueva por lista, en la última fila

        def cavern(self, d, y0, y1):
            dark = (24, 24, 34)
            d.rectangle([4, y0, width - 5, y1], fill=dark, outline=self.edge)
            rnd = random.Random(self.menu)
            for x in range(5, width - 5):
                a = y0 + 1 + int(1.5 + 1.5 * math.sin(x / 5 + len(self.menu)) + rnd.random())
                d.line([(x, y0 + 1), (x, a)], fill=mix(STONE, ink, 0.45))
                d.point((x, a), fill=mix(STONE, ink, 0.2))
                d.line([(x, y1 - 1 - (x // 3 % 2)), (x, y1 - 1)], fill=mix(DEEP, ink, 0.2))
            box = (5, y0 + 1, width - 6, y1 - 1)
            getattr(self, 'cave_' + self.menu)(d, y0, y1 - 1, box)

        def cave_mundos(self, d, y0, base, box):
            portals = ((22, (170, 92, 236), (58, 40, 78)), (48, (84, 214, 160), (66, 96, 84)),
                       (128, (240, 128, 52), (96, 54, 44)), (154, (98, 176, 246), (58, 74, 104)))
            for x, light, frame in portals:
                self.glow(d, x, base - 6, 13, box, light, 0.45)
                d.rectangle([x - 6, y0 + 3, x + 6, base], fill=frame, outline=ink)
                d.rectangle([x - 4, y0 + 5, x + 4, base], fill=light)
                for k in range(4):
                    yy = y0 + 6 + k * 3
                    d.line([(x - 3 + k % 2 * 3, yy), (x - 1 + k % 2 * 3, yy)], fill=mix(light, white, 0.55))

        def cave_presets(self, d, y0, base, box):
            # Testigos de sondeo: cada tubo, una mezcla de capas.
            mixes = [(GRASS, EARTH, STONE, DEEP), ((236, 214, 150), (214, 176, 110), (176, 104, 66), STONE),
                     ((236, 244, 250), (150, 200, 232), STONE, DEEP), ((176, 60, 52), (112, 40, 42), (60, 30, 36), (250, 160, 60))]
            for k, x in enumerate((14, 32, 50, 124, 142, 160)):
                colors = mixes[k % 4]
                d.rectangle([x - 5, y0 + 3, x + 5, base], fill=(150, 160, 172), outline=ink)
                for n, color in enumerate(colors):
                    d.rectangle([x - 3, y0 + 5 + n * 3, x + 3, y0 + 7 + n * 3], fill=color)
                d.line([(x - 2, y0 + 5), (x - 2, base - 2)], fill=mix(colors[0], white, 0.7))
                d.rectangle([x - 5, y0 + 3, x + 5, y0 + 4], fill=TEAL)

        def cave_elegir(self, d, y0, base, box):
            # Cueva frondosa: lianas con bayas de luz y musgo.
            for x in range(10, width - 8, 9):
                if 74 < x < 102:
                    continue
                length = 5 + x * 5 % 6
                self.glow(d, x, y0 + 2 + length, 6, box, (255, 190, 80), 0.35)
                d.line([(x, y0 + 2), (x, y0 + 2 + length)], fill=(74, 132, 58))
                d.rectangle([x - 1, y0 + 2 + length, x, y0 + 3 + length], fill=(255, 188, 72))
            for x in range(6, width - 6, 3):
                d.line([(x, base - x % 2), (x + 2, base - x % 2)], fill=(92, 146, 62))
                d.line([(x, base), (x + 2, base)], fill=(66, 112, 50))
            for x in (24, 60, 118, 152):
                d.line([(x, base - 5), (x, base - 1)], fill=(74, 132, 58))
                d.rectangle([x - 1, base - 7, x + 1, base - 5], fill=(236, 130, 200))
                d.point((x, base - 6), fill=(255, 226, 120))

        def cave_trabajos(self, d, y0, base, box):
            for x in (12, 42, 68, 106, 134, 162):
                d.rectangle([x, y0 + 2, x + 2, base], fill=(132, 90, 52), outline=(74, 48, 30))
            for x0, x1 in ((9, 73), (103, 167)):
                d.rectangle([x0, y0 + 2, x1, y0 + 4], fill=(150, 104, 62), outline=(74, 48, 30))
            self.torch(d, 28, y0 + 8, box)
            self.torch(d, 149, y0 + 8, box)
            self.rails(d, 6, width - 7, base)
            self.cart(d, 49, base - 2)
            self.cart(d, 115, base - 2)

        def cave_zonas(self, d, y0, base, box):
            # Vetas valiosas bajo su cúpula.
            for x, color in ((48, (94, 226, 226)), (124, (176, 116, 236)), (153, (112, 220, 110))):
                self.glow(d, x, base, 16, box, (120, 236, 220), 0.5)
                self.crystals(d, x - 5, base, color, (5, 8, 6))
                d.arc([x - 13, y0 + 3, x + 13, base + 12], 180, 360, fill=(190, 250, 240))
            d.line([(30, base - 6), (30, base)], fill=(150, 104, 62))
            d.line([(66, base - 6), (66, base)], fill=(150, 104, 62))

        def finish(self, d, rows, content, icons, sockets):
            if rows == 6:
                self.cavern(d, 17 + 5 * 18, 17 + 6 * 18 - 1)
            for first, last in self.panels:
                self.console(d, first, last)

    mj.FAMILIES['estratos'] = Estratos()
    return mj.FAMILIES['estratos']


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def main(maquinas, preview_file):
    sys.dont_write_bytecode = True
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image, ImageDraw
    tools = load('dungeons_menus', ROOT / 'tools' / 'dungeons' / 'menus.py')
    tools.NS, tools.OUT = NS, OUT
    family = strata(m, mj)

    icons = {name: tools.sprite(rows) for name, rows in SPRITES.items()}
    icons.update(cerrar=m.icon_close, volver=m.icon_back)
    items = {}
    for name, draw in icons.items():
        items[name] = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        draw(ImageDraw.Draw(items[name]), 8, 8)
        tools.flat_item(name, items[name])

    images = []
    for menu_id, (rows, content, panels, buttons) in MENUS.items():
        sockets = [i for first, last in panels for i in range(first, last + 1)]
        family.menu, family.rows, family.panels = menu_id, rows, panels
        # Sin contenido en la fila de arriba, build_jugador pide el paisaje con banner().
        mj.MENUS_JUGADOR[menu_id] = ('estratos', rows, content, {}, sockets)
        im = mj.build_jugador(menu_id)
        assert im.size == (m.W, 114 + rows * 18), f'{menu_id}: {im.size}'
        tex = OUT / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        tools.write_json(OUT / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
            {'type': 'bitmap', 'file': f'{NS}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT,
             'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
        ]})
        shown = im.copy()
        for slot, name in buttons.items():
            x, y = m.slot_xy(slot)
            shown.alpha_composite(items[name], (x + 1, y + 1))
        images.append((menu_id, shown))
    tools.preview(images, Path(preview_file), cols=5)
    print(f'fondos: {len(images)} menús y {len(items)} iconos en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'worldforge' / 'arte' / 'menus.png')
