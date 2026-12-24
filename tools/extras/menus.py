"""Fondos dibujados de los menús de RPGRoll-Extras, dentro del pack del jar (namespace rpgroll_extras).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Furniture, con
cuatro familias propias: «ruta» (el menú del servidor y los warps: una carta náutica), «caja» (la cerradura y su teclado:
una caja fuerte), «mochila» (cuero cosido, de 2 a 6 filas) y «campamento» (el panel de necesidades: la noche al raso).
`menus.pack: auto` los usa donde haya SackResourcePack.

Los menús YAML del dueño (menus/) usan `menu_<filas>`, con hueco en todas las casillas, o el fondo que diga su
`background:`. La placa del título es del gris de un cofre salvo en la mochila, que es oscura: los nombres de los niveles
son blancos, amarillos o celestes.

Las casillas son las de cada menú de Java: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).
Lo que cambia con el menú abierto va en un ítem: flechas, interruptores, pestañas y las cifras del teclado.

Desde la raíz del repo:

    python -I tools/extras/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import sys
from pathlib import Path

NS = 'rpgroll_extras'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'extras' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

LIST = list(range(9, 45))
KEYS = {12: 'n1', 13: 'n2', 14: 'n3', 21: 'n4', 22: 'n5', 23: 'n6', 30: 'n7', 31: 'n8', 32: 'n9', 40: 'n0'}
EXIT = {45: 'volver', 53: 'cerrar'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'servidor': ('ruta', 5, [], {}, [4, 10, 11, 12, 14, 15, 16, *range(19, 26), *range(30, 34), 40]),
    'destinos': ('ruta', 3, [], {}, [11, 13, 15, 22]),
    'warps': ('ruta', 6, list(range(45)), {}, [49]),
    'cerradura': ('caja', 3, [], {11: 'candado_abierto', 15: 'volver'}, []),
    'cerradura_teclado': ('caja', 5, [2, 3, 5, 6], {**KEYS, 39: 'limpiar', 41: 'cerrar'}, [4]),
    'necesidades': ('campamento', 6, [], {53: 'cerrar'}, [4, *range(19, 26), 29, 31, 33, 40]),
    'necesidad': ('campamento', 6, [], EXIT, [4, 20, 22, 24]),
    'ausentes': ('campamento', 6, [], EXIT, [4, 20, 24]),
    'mundos': ('campamento', 6, LIST, EXIT, [4]),
    'jugadores': ('campamento', 6, LIST, EXIT, [4]),
    'jugador': ('campamento', 6, [row * 9 + col for row in range(5) for col in (0, 8)], EXIT, [47, 49, 51]),
    **{f'menu_{rows}': ('ruta', rows, list(range(rows * 9)), {}, []) for rows in range(1, 7)},
    **{f'mochila_{rows}': ('mochila', rows, list(range((rows - 1) * 9)), {}, []) for rows in range(2, 7)},
}

# Piezas a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    # Sobre el mar.
    'barco': ['......b......', '......br.....', '...wwwbrrr...', '..wwwwb......', '..wwwwbwww...', '.wwrwwbwwww..',
              '.wwwwwbwwww..', 'CCCCCCbCCCCC.', '......b....y.', 'bbbbbbbbbbbbb', '.bBbBbBbBbBb.', '..BBBBBBBBB..'],
    'isla': ['...nn...nn...', '..nnnn.nnnn..', '.nn.nnnnn.nn.', '.n..nnbnn..n.', '...nn.b.nn...', '...n..bB.n...',
             '......bB.....', '.....bB......', '...cccccccc..', '.ccccccccccc.', 'CCCCCCCCCCCCC', '.TTTTTTTTTTT.'],
    'ballena': ['...w.w.......', '....w........', '....t........', '..tttttt...t.', '.tttttttt.ttt', 'tkttttttttt..',
                'tttttttttT...', 'wwwwwttTT....', '.wwwwwT......'],
    'timon': ['.....bb.....', '.....bb.....', '.b.bbbbbb.b.', '..bB.bb.Bb..', '..b..bb..b..', 'bbbbbyybbbbb',
              'bbbbbyybbbbb', '..b..bb..b..', '..bB.bb.Bb..', '.b.bbbbbb.b.', '.....bb.....', '.....bb.....'],
    'ancla': ['....ggg....', '....g.g....', '....ggg....', '.....g.....', '..ggggggg..', '.....g.....', '.....g.....',
              'g....g....g', 'gg...g...gg', '.gg..g..gg.', '..ggggggG..', '....GGG....'],
    'luz': ['....rrr....', '...rrrrr...', 'yy..yyy..yy', '.yyywwyyyy.', 'yy..yyy..yy', '...ggggg...', '....www....', '....rrr....',
            '....www....', '...wwwww...', '...rrrrr...', '..cccccccc.', '.cccccccccC'],
    'boya': ['...y...', '..yyy..', '...d...', '..rrr..', '.rrrrR.', '.wwwwg.', '.rrrrR.', 'rrrrrRR', 'TTTTTTT'],
    # Lo que asoma en la franja del inventario: hasta 9 píxeles de alto.
    'barquito': ['....b....', '..wwbw...', '.wwwbww..', '.wwwbwww.', '....b....', 'bbbbbbbbb', '.BBBBBBB.'],
    'pez': ['.ooo...o', 'okooo.oo', 'ooooooo.', 'oowoo.oo', '.ooo...o'],
    'gaviota': ['ww.....ww', '..ww.ww..', '...wgw...'],
    'islote': ['..n.n..', '.nnnnn.', 'n..b..n', '...b...', '.cccccc', 'cccccCC'],
    'manzana': ['...b.nn', '...bn..', '.rr.rr.', 'rwrrrrR', 'rrrrrrR', 'rrrrrRR', '.rrrRR.'],
    'cuerda': ['.ccCcc.', 'cC...cC', 'c.ccC.c', 'c.c.c.c', 'cC.ccCc', '.ccCcc.'],
    'plano': ['ccccccccc', 'cnncccrcc', 'cnccccccc', 'ccrcrctcc', 'cccccttcc', 'CCCCCCCCC'],
    'frasca': ['..bb...', '..gg...', '.gggg..', 'gttttgG', 'gttttgG', 'gttttgG', '.gggGG.'],
    'rosa': ['..yyy..', '.ywrwy.', 'ywwrwwy', 'ywwkwwy', 'ywwgwwy', '.ywgwy.', '..yyy..'],
    'llavecita': ['.yy......', 'y..yyyyyy', 'y..Y.Y..Y', '.YY..Y..Y'],
    'monedita': ['.yyy.', 'yywyY', 'yyyyY', 'yyyYY', '.YYY.'],
    'lingote': ['..yyyyy..', '.ywyyyyy.', 'yyyyyyyyY', 'YYYYYYYYY'],
    # El campamento.
    'tienda': ['.......b.......', '......oro......', '.....oorro.....', '....ooorroo....', '...ooookrroo...',
               '..oooookkrroo..', '.ooooookkkrroo.', 'oooooookkkkrroo', 'RRRRRRRkkkkRRRR'],
    'hoguera': ['.....r.....', '....rr.....', '....ror.r..', '..r.rorrr..', '..rroyorr..', '..royyyor..', '..roywyor..',
                '...rywyr...', '.bb.bbb.bb.', '...BBbBB...', '.BB.....BB.'],
    'cantimplora': ['...dd...', '..bddb..', '.b.gg.b.', '.bnnnnb.', '.nnnnnnN', 'nnwnnnnN', 'nnwnnnnN', 'nnnnnnnN',
                    'nnnnnnnN', '.nnnnnN.', '..NNNN..'],
    'tronco': ['.bbbbbbbbbbb.', 'cCcbbBbbbbbbB', 'CcCbbbbbBbbbB', 'cCcbBbbbbbbbB', '.BBBBBBBBBBB.'],
    'pino': ['.....n.....', '....nnN....', '....nnN....', '...nnnNN...', '..nnnnNNN..', '....nnN....', '...nnnNN...',
             '..nnnnNNN..', '.nnnnnNNNN.', '...nnnNN...', '..nnnnNNN..', '.nnnnnNNNN.', 'nnnnnnNNNNN', '....bB.....'],
    'candil': ['..ddd..', '.d...d.', '..ddd..', '.ddddd.', '.yyyyy.', '.yywyy.', '.ywwwy.', '.yywyy.', '.ddddd.',
               'ddddddd'],
    'saco': ['..rrrrrrrrr..', '.rwrrrrrrrRR.', 'rwwrrrrrrrRRR', 'rwwrrrrrrrRRR', '.rwrrrrrrrRR.', '..RRRRRRRRR..'],
}
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}

# Adornos en casillas libres.
SEA = {
    'servidor': {0: 'isla', 1: 'pez', 2: 'barco', 6: 'luz', 7: 'boya', 8: 'ballena', 9: 'timon', 13: 'mapa', 17: 'boya',
                 18: 'pez', 26: 'ancla', 27: 'isla', 28: 'barquito', 34: 'ballena', 35: 'barco', 36: 'ancla', 37: 'pez',
                 38: 'boya', 42: 'barquito', 43: 'luz', 44: 'isla'},
    'destinos': {0: 'isla', 2: 'barco', 6: 'ballena', 8: 'luz', 9: 'timon', 17: 'ancla', 18: 'ballena', 20: 'boya',
                 24: 'barquito', 26: 'isla'},
}
CAMP = {
    'necesidades': (None, 'pino', 'tienda', 'hoguera', None, 'tronco', 'cantimplora', 'pino', None),
    'necesidad': (None, 'cantimplora', 'saco', 'hoguera', None, 'tronco', 'candil', 'pino', None),
    'ausentes': (None, 'candil', 'saco', 'tienda', None, 'hoguera', 'tronco', 'pino', None),
    'mundos': (None, 'pino', 'cantimplora', None, 'hoguera', None, 'candil', 'pino', None),
    'jugadores': (None, 'candil', 'tronco', None, 'hoguera', None, 'saco', 'pino', None),
    'jugador': (None, 'pino', None, 'hoguera', None, 'candil', None, 'pino', None),
}
SEGMENTS = {'0': 'abcdef', '1': 'bc', '2': 'abged', '3': 'abgcd', '4': 'fgbc', '5': 'afgcd', '6': 'afgedc', '7': 'abc',
            '8': 'abcdefg', '9': 'abcdfg'}


def families(m, mj, tools, others):
    """Las familias. Van en una función porque heredan del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    rim = (238, 198, 106)  # el filo de las placas: MenuArtTest lo busca, así que no se usa en nada más
    gold, gold_light, gold_dark = (230, 186, 92), (255, 232, 160), (150, 98, 40)
    steel_light, steel_dark = (196, 206, 218), (54, 60, 74)
    rows_by_name = {k: v for source in (*others, SPRITES) for k, v in source.items()}
    icons = {name: tools.sprite(rows) for name, rows in rows_by_name.items()}
    mj.ICONS.update({'limpiar': icons['limpiar']})

    def title_plate(d, x1, face, edge, mark):
        d.rectangle([4, 4, x1, 15], fill=face, outline=edge)
        d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.45))
        d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.25))
        d.rectangle([5, 5, 6, 14], fill=mark)

    def put(d, name, x, base, shadow):
        """Apoya la pieza en `base`."""
        rows = rows_by_name[name]
        half = len(rows[0]) // 2
        d.line([(x - half, base + 1), (x + half, base + 1)], fill=shadow)
        icons[name](d, x, base - len(rows) + len(rows) // 2)

    def strip(d, y0, pieces, shadow):
        """Piezas pequeñas a la derecha de la placa «Inventario»."""
        for name, x in pieces:
            put(d, name, x, y0 + 9, shadow)

    def box(d, h, face, light, dark):
        """Marco de 4 píxeles con su bisel."""
        w = width - 1
        for area in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
            d.rectangle(area, fill=face, outline=ink)
        d.line([(1, 1), (w - 1, 1)], fill=light)
        d.line([(1, 1), (1, h - 2)], fill=light)
        d.line([(1, h - 2), (w - 1, h - 2)], fill=dark)
        d.line([(w - 1, 1), (w - 1, h - 2)], fill=dark)

    def corners(d, h, size, light, dark):
        w = width - 1
        for x, y, sx, sy in ((0, 0, 1, 1), (w, 0, -1, 1), (0, h - 1, 1, -1), (w, h - 1, -1, -1)):
            for k in range(size):
                for t in range(4):
                    tone = ink if t in (0, 3) or k == size - 1 else light if t == 1 else dark
                    d.point((x + sx * k, y + sy * t), fill=tone)
                    d.point((x + sx * t, y + sy * k), fill=tone)

    class Ruta(mj.Family):
        name = 'ruta'
        base, light, dark, edge = (58, 114, 138), (118, 172, 190), (34, 74, 96), (18, 30, 44)
        slot_fill, slot_shadow, slot_light = (32, 66, 88), (18, 42, 60), (112, 164, 180)
        plate, plate_edge, accent = (206, 200, 184), (18, 30, 44), rim
        tile_face, tile_rim = (28, 50, 70), rim
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for x in range(x0 + 11, x1, 24):  # meridianos y paralelos
                d.line([(x, y0), (x, y1)], fill=(74, 132, 154))
            for y in range(y0 + 23, y1, 24):
                d.line([(x0, y), (x1, y)], fill=(74, 132, 154))
            for k, y in enumerate(range(y0 + 4, y1 - 2, 7)):  # olas
                for x in range(x0 + 5 + k * 29 % 37, x1 - 6, 37):
                    for dx, dy in ((0, 1), (1, 0), (2, 0), (3, 1), (4, 1), (5, 0)):
                        d.point((x + dx, y + dy), fill=self.light)
            if y0 > 1:
                strip(d, y0, (('islote', 86), ('barquito', 100), ('pez', 115), ('rosa', 129), ('barquito', 144),
                              ('islote', 160)), self.dark)

        def pill(self, d, x1):
            title_plate(d, x1, self.plate, self.edge, (196, 60, 52))

        def decorate(self, d, rows, content):
            free = SEA.get(self.menu, {})
            route = [m.center(slot) for slot in free if slot % 9 in (0, 2, 4, 6, 8)]
            for (ax, ay), (bx, by) in zip(route, route[1:]):  # la derrota, a trazos rojos
                steps = max(abs(bx - ax), abs(by - ay), 1)
                for k in range(steps):
                    if k % 6 < 3:
                        d.point((ax + (bx - ax) * k // steps, ay + (by - ay) * k // steps), fill=(222, 84, 70))
            for slot, name in free.items():
                icons[name](d, *m.center(slot))
            if self.menu == 'warps':
                for col, name in enumerate(('', 'isla', 'barco', 'boya', '', 'ancla', 'ballena', 'luz', '')):
                    if name:
                        put(d, name, 16 + col * 18, 122, self.dark)

        def frame_border(self, d, h):
            """Cabo trenzado con cantoneras de latón."""
            w = width - 1
            box(d, h, (206, 164, 104), (236, 204, 150), (142, 98, 56))
            for k in range(6, w - 4, 4):
                for y in (1, h - 3):
                    d.line([(k, y + 1), (k + 1, y)], fill=(142, 98, 56))
            for k in range(6, h - 4, 4):
                for x in (1, w - 2):
                    d.line([(x, k + 1), (x + 1, k)], fill=(142, 98, 56))
            corners(d, h, 10, gold_light, gold_dark)

    class Caja(mj.Family):
        name = 'caja'
        base, light, dark, edge = (104, 114, 130), (164, 176, 192), (62, 68, 84), (22, 24, 34)
        slot_fill, slot_shadow, slot_light = (26, 44, 40), (12, 24, 24), (150, 162, 178)
        plate, plate_edge, accent = (198, 202, 208), (22, 24, 34), rim
        tile_face, tile_rim = (44, 48, 62), rim
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            for y in range(y0, y1 + 1):
                k = (y * 7 + y // 3) % 5
                d.line([(x0, y), (x1, y)], fill=((104, 114, 130), (110, 120, 136), (100, 110, 126), (106, 116, 132),
                                                 (98, 108, 122))[k])
            if y0 > 1:
                strip(d, y0, (('monedita', 84), ('llavecita', 97), ('lingote', 113), ('monedita', 126), ('monedita', 133),
                              ('llavecita', 146), ('lingote', 162)), self.dark)

        def pill(self, d, x1):
            title_plate(d, x1, self.plate, self.edge, (70, 170, 120))

        def panel(self, d, x0, y0, x1, y1):
            d.rectangle([x0, y0, x1, y1], fill=(74, 82, 98), outline=self.edge)
            d.line([(x0 + 1, y1 - 1), (x1 - 1, y1 - 1)], fill=self.light)
            d.line([(x1 - 1, y0 + 1), (x1 - 1, y1 - 1)], fill=self.light)
            d.line([(x0 + 1, y0 + 1), (x1 - 1, y0 + 1)], fill=self.dark)

        def bolt(self, d, x, y):
            d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=(150, 160, 176), outline=self.edge)
            d.line([(x - 1, y - 2), (x, y - 2)], fill=white)
            d.line([(x - 1, y + 1), (x + 1, y - 1)], fill=self.dark)

        def wheel(self, d, cx, cy, r):
            """La rueda de la puerta, con sus cinco radios."""
            import math
            d.ellipse([cx - r - 3, cy - r - 3, cx + r + 3, cy + r + 3], fill=(74, 82, 98), outline=self.edge)
            for k in range(5):
                a = math.radians(-90 + k * 72)
                x, y = round(cx + math.cos(a) * r), round(cy + math.sin(a) * r)
                d.line([(cx, cy), (x, y)], fill=self.edge, width=5)
                d.line([(cx, cy), (x, y)], fill=gold, width=3)
                d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=gold_light, outline=self.edge)
            d.ellipse([cx - r + 5, cy - r + 5, cx + r - 5, cy + r - 5], outline=self.edge, width=3)
            d.ellipse([cx - r + 6, cy - r + 6, cx + r - 6, cy + r - 6], outline=gold)
            d.ellipse([cx - 5, cy - 5, cx + 5, cy + 5], fill=gold_dark, outline=self.edge)
            d.ellipse([cx - 3, cy - 3, cx + 2, cy + 2], fill=gold_light)

        def decorate(self, d, rows, content):
            last = 17 + rows * 18
            if self.menu == 'cerradura':
                self.panel(d, 7, 18, width - 8, last - 2)
                for x in (13, width - 14):
                    for y in (25, last - 9):
                        self.bolt(d, x, y)
                self.wheel(d, width // 2, 44, 20)
                return
            # La pantalla arriba y el teclado debajo, entre bisagras y cerrojos.
            self.panel(d, 40, 16, 135, 37)
            self.panel(d, 56, 34, 119, last)
            for y in (48, 84):
                d.rectangle([5, y, 15, y + 20], fill=(150, 160, 176), outline=self.edge)
                d.line([(6, y + 1), (14, y + 1)], fill=white)
                for k in (6, 13):
                    d.line([(6, y + k), (14, y + k)], fill=self.edge)
                d.rectangle([160, y + 4, 170, y + 15], fill=(150, 160, 176), outline=self.edge)
                d.line([(161, y + 5), (169, y + 5)], fill=white)
                d.rectangle([148, y + 7, 160, y + 12], fill=gold, outline=self.edge)
                d.line([(149, y + 8), (159, y + 8)], fill=gold_light)
            for x in (32, 142):
                for y in (24, last - 6):
                    self.bolt(d, x, y)
            icons['llave'](d, 34, 66)
            icons['llave'](d, 34, 80)

        def frame_border(self, d, h):
            """Puerta blindada: chapa gruesa con remaches."""
            box(d, h, (126, 136, 152), steel_light, steel_dark)
            for x in range(14, width - 10, 13):
                for y in (1, h - 3):
                    d.point((x, y), fill=white)
                    d.point((x, y + 1), fill=steel_dark)
            for y in range(18, h - 12, 13):
                for x in (1, width - 3):
                    d.point((x, y), fill=white)
                    d.point((x, y + 1), fill=steel_dark)
            corners(d, h, 9, gold_light, gold_dark)

    class Mochila(mj.Family):
        name = 'mochila'
        base, light, dark, edge = (146, 94, 58), (196, 138, 88), (92, 56, 36), (36, 22, 18)
        slot_fill, slot_shadow, slot_light = (66, 50, 44), (40, 28, 26), (190, 138, 92)
        plate, plate_edge, accent = (206, 184, 150), (36, 22, 18), rim
        tile_face, tile_rim = (54, 38, 32), rim
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for y in range(y0, y1 + 1):  # grano del cuero
                for x in range(x0 + y * 5 % 7, x1 + 1, 7):
                    d.point((x, y), fill=(130, 82, 50) if (x + y) % 2 else (158, 104, 66))
            if y0 > 1:
                strip(d, y0, (('manzana', 85), ('cuerda', 97), ('plano', 111), ('frasca', 126), ('rosa', 138),
                              ('cuerda', 150), ('manzana', 162)), self.dark)

        def pill(self, d, x1):
            title_plate(d, x1, (46, 32, 30), self.edge, (206, 140, 70))

        def decorate(self, d, rows, content):
            # La fila de los botones es la correa: más oscura, con doble pespunte y dos hebillas a los lados.
            y0 = 17 + (rows - 1) * 18
            d.rectangle([4, y0 + 1, width - 5, y0 + 17], fill=(104, 62, 40))
            d.line([(4, y0 + 1), (width - 5, y0 + 1)], fill=self.edge)
            d.line([(4, y0 + 2), (width - 5, y0 + 2)], fill=(136, 86, 54))
            d.line([(4, y0 + 17), (width - 5, y0 + 17)], fill=self.edge)
            for x in range(6, width - 7, 5):
                for y in (y0 + 4, y0 + 15):
                    d.line([(x, y), (x + 2, y)], fill=(232, 206, 160))

        def frame_border(self, d, h):
            """Ribete cosido, con una hebilla de latón arriba."""
            w = width - 1
            box(d, h, (112, 68, 44), (166, 110, 70), (70, 42, 30))
            for x in range(8, w - 8, 5):
                for y in (2, h - 3):
                    d.line([(x, y), (x + 2, y)], fill=(232, 206, 160))
            for y in range(8, h - 8, 5):
                for x in (2, w - 2):
                    d.line([(x, y), (x, y + 2)], fill=(232, 206, 160))
            for y in (0, h - 4):
                d.rectangle([width // 2 - 11, y, width // 2 + 11, y + 3], fill=gold, outline=ink)
                d.line([(width // 2 - 10, y + 1), (width // 2 + 10, y + 1)], fill=gold_light)
            corners(d, h, 8, gold_light, gold_dark)

    class Campamento(mj.Family):
        name = 'campamento'
        base, light, dark, edge = (58, 82, 66), (112, 142, 108), (30, 46, 42), (16, 20, 30)
        slot_fill, slot_shadow, slot_light = (32, 40, 54), (18, 22, 32), (122, 138, 146)
        plate, plate_edge, accent = (206, 200, 184), (16, 20, 30), rim
        tile_face, tile_rim = (40, 34, 38), rim
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            if y0 > 1:
                self.grass(d, x0, y0, x1, y1)
                strip(d, y0, (('manzana', 85), ('frasca', 97), ('cuerda', 109), ('plano', 123), ('rosa', 137),
                              ('manzana', 149), ('frasca', 161)), self.dark)
                return
            # Cielo del anochecer, montañas, bosque y la hierba del campamento.
            tones = ((34, 38, 74), (46, 48, 90), (64, 58, 104), (92, 72, 116), (134, 90, 118), (184, 116, 106))
            floor = y1 - 18
            for y in range(y0, floor + 1):
                k = (y - y0) * len(tones) / (floor - y0 + 1)
                tone = tones[int(k)]
                d.line([(x0, y), (x1, y)], fill=tone)
                if k % 1 > 0.7 and int(k) + 1 < len(tones):  # tramado entre tonos
                    for x in range(x0 + y % 2, x1 + 1, 2):
                        d.point((x, y), fill=tones[int(k) + 1])
            for k in range(34):
                d.point((x0 + 5 + k * 61 % 166, y0 + 16 + k * 23 % 52), fill=(232, 232, 250) if k % 3 else (170, 170, 210))
            d.ellipse([146, 22, 160, 36], fill=(248, 240, 206))
            d.ellipse([142, 20, 155, 33], fill=(46, 48, 90))
            for cx, top, tone in ((26, 62, (74, 66, 100)), (84, 54, (68, 60, 96)), (140, 60, (74, 66, 100)),
                                  (54, 72, (56, 54, 84)), (114, 70, (56, 54, 84)), (170, 68, (56, 54, 84))):
                for y in range(top, floor + 1):
                    half = (y - top) * 9 // 10
                    d.line([(max(x0, cx - half), y), (min(x1, cx + half), y)], fill=tone)
                for k in range(6):  # nieve
                    d.line([(cx - k, top + k), (cx + k - (k % 2), top + k)], fill=(206, 206, 226))
            for k, x in enumerate(range(x0 + 2, x1, 9)):  # pinar
                tall = 15 + k * 7 % 9
                for y in range(floor - tall, floor + 1):
                    half = (y - floor + tall) % 6 // 2 + (y - floor + tall) // 5
                    d.line([(max(x0, x - half), y), (min(x1, x + half), y)], fill=(30, 48, 50) if k % 2 else (36, 58, 56))
            self.grass(d, x0, floor, x1, y1)

        def grass(self, d, x0, y0, x1, y1):
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for k, y in enumerate(range(y0 + 1, y1, 3)):
                for x in range(x0 + 2 + k * 11 % 13, x1 - 1, 13):
                    d.line([(x, y), (x + 1, y - 1)], fill=(82, 112, 80) if k % 2 else (44, 64, 54))

        def pill(self, d, x1):
            title_plate(d, x1, self.plate, self.edge, (236, 128, 52))

        def decorate(self, d, rows, content):
            base = 17 + rows * 18 - 4
            for col, name in enumerate(CAMP[self.menu]):
                if name == 'hoguera':  # su resplandor en la hierba
                    x = 16 + col * 18
                    d.ellipse([x - 13, base - 5, x + 13, base + 3], fill=(104, 104, 62))
                if name:
                    put(d, name, 16 + col * 18, base, self.dark)

        def frame_border(self, d, h):
            """Troncos atados con cuerda en las esquinas."""
            w = width - 1
            box(d, h, (124, 82, 52), (172, 122, 78), (76, 48, 34))
            for k in range(12, w - 10, 19):
                for y in (2, h - 3):
                    d.line([(k, y), (k + 7, y)], fill=(94, 60, 40))
            for x, y, sx, sy in ((0, 0, 1, 1), (w, 0, -1, 1), (0, h - 1, 1, -1), (w, h - 1, -1, -1)):
                for k in range(5, 13):
                    for t in range(4):
                        tone = ink if t in (0, 3) else (232, 210, 160) if k % 2 else (176, 140, 92)
                        d.point((x + sx * k, y + sy * t), fill=tone)
                        d.point((x + sx * t, y + sy * k), fill=tone)

    for family in (Ruta(), Caja(), Mochila(), Campamento()):
        mj.FAMILIES[family.name] = family
    return mj.FAMILIES


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def canvas(face, rim, ink):
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (*face, 255))
    d = ImageDraw.Draw(image)
    d.rectangle([0, 0, 15, 15], outline=ink)
    d.rectangle([1, 1, 14, 14], outline=rim)
    return image, d


def button(m, draw, rim=(232, 186, 88)):
    """Botón con su placa entera: sale encima de lo que haya pintado debajo."""
    image, d = canvas((40, 38, 48), rim, m.INK)
    draw(d, 8, 8)
    return image


def bare(draw):
    """Sin placa: la pone el fondo."""
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    draw(ImageDraw.Draw(image), 8, 8)
    return image


def step(color, plus):
    def draw(d, cx, cy):
        d.rectangle([cx - 4, cy - 1, cx + 3, cy], fill=color)
        if plus:
            d.rectangle([cx - 1, cy - 4, cx, cy + 3], fill=color)
    return draw


def switch(on):
    """Palanca de encendido: verde a la derecha, roja a la izquierda."""
    def draw(d, cx, cy):
        d.rectangle([cx - 6, cy - 3, cx + 5, cy + 2], fill=(74, 190, 92) if on else (150, 52, 56), outline=(20, 20, 28))
        x = cx + 1 if on else cx - 6
        d.rectangle([x, cy - 4, x + 4, cy + 3], fill=(240, 240, 236), outline=(20, 20, 28))
        d.line([(x + 2, cy - 2), (x + 2, cy + 1)], fill=(150, 150, 156))
    return draw


def screen(m, segments='', dot=False):
    """Una cifra de la pantalla del teclado."""
    image, d = canvas((18, 34, 30), (18, 34, 30), (18, 34, 30))
    dim, lit = (30, 56, 48), (124, 255, 172)
    lines = {'a': [5, 1, 10, 2], 'b': [10, 2, 11, 7], 'c': [10, 8, 11, 13], 'd': [5, 13, 10, 14], 'e': [4, 8, 5, 13],
             'f': [4, 2, 5, 7], 'g': [5, 7, 10, 8]}
    for name in sorted(lines, key=lambda s: s in segments):
        d.rectangle(lines[name], fill=lit if name in segments else dim)
    if dot:
        d.rectangle([0, 0, 15, 15], fill=(18, 34, 30))
        d.ellipse([4, 4, 11, 11], fill=lit)
        d.point((6, 6), fill=(230, 255, 240))
    return image


def tab(m, face, light, mark):
    """Pestaña de cuero de la mochila; el número lo pone la cantidad del ítem."""
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(image)
    d.rectangle([1, 2, 14, 13], fill=face, outline=m.INK)
    d.line([(2, 3), (13, 3)], fill=light)
    for x in range(3, 13, 3):
        d.point((x, 5), fill=mark)
    return image


def locked(m, tools):
    """Bolsillo cosido: espacio que el nivel no tiene."""
    image, d = canvas((92, 58, 40), (112, 72, 48), (92, 58, 40))
    for k in range(2, 14):
        for x, y in ((k, k), (15 - k, k)):
            d.point((x, y), fill=(232, 206, 160) if k % 3 else (92, 58, 40))
    return image


def main(maquinas, preview_file):
    sys.dont_write_bytecode = True
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    tools = load('dungeons_menus', ROOT / 'tools' / 'dungeons' / 'menus.py')
    others = [tools.SPRITES, load('ascension_menus', ROOT / 'tools' / 'ascension' / 'menus.py').SPRITES]
    tools.NS, tools.OUT = NS, OUT
    made = families(m, mj, tools, others)
    mj.MENUS_JUGADOR.update(MENUS)
    items = {'invisible': Image.new('RGBA', (16, 16), (0, 0, 0, 0)), 'previous': button(m, m.icon_back),
             'next': button(m, m.icon_next), 'minus': button(m, step((236, 96, 88), False), (190, 70, 66)),
             'plus': button(m, step((120, 224, 116), True), (76, 160, 80)), 'on': bare(switch(True)),
             'off': bare(switch(False)), 'tab': tab(m, (158, 104, 64), (204, 148, 98), (232, 206, 160)),
             'tab_open': tab(m, (112, 190, 88), (182, 236, 150), (244, 255, 230)), 'locked': locked(m, tools),
             'hidden': screen(m, dot=True), 'empty': screen(m),
             **{f'digit_{n}': screen(m, on) for n, on in SEGMENTS.items()}}
    # Solo para la vista previa: los ítems que pone el menú.
    shown = {'warps': {45: 'previous', 53: 'next'}, 'cerradura_teclado': {2: 'digit_7', 3: 'digit_2', 5: 'hidden', 6: 'empty'},
             'necesidad': {20: 'on', 24: 'off'}, 'ausentes': {20: 'on', 23: 'minus', 25: 'plus'},
             'mundos': {48: 'previous', 50: 'next'}, 'jugadores': {48: 'previous', 50: 'next'},
             'jugador': {r * 9 + c: n for r in range(5) for c, n in ((2, 'minus'), (3, 'plus'))},
             'mochila_6': {47: 'tab', 48: 'tab_open', 49: 'tab', **{s: 'locked' for s in range(27, 45)}}}
    images = []
    for menu_id, (family, rows, *_rest) in MENUS.items():
        made[family].menu = menu_id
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
        for slot, name in shown.get(menu_id, {}).items():
            im.alpha_composite(items[name], tuple(v + 1 for v in m.slot_xy(slot)))
        images.append((menu_id, im))
    for name, image in items.items():
        tools.flat_item(name, image)
    tools.preview(images, Path(preview_file), scale=2, cols=6)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'extras' / 'arte' / 'menus.png')
