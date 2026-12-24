"""Fondos dibujados de los menús de RPGRoll-Seasons, dentro del pack del jar (namespace rpgroll_seasons).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Ascension, con
una familia propia, «almanaque»: arriba, el paisaje de una estación; abajo, tras el inventario, su tierra. La placa del
título es oscura porque los títulos van en dorado. `menus.pack: auto` los usa donde haya SackResourcePack.

Por menú: contenido (huecos; el ítem real va encima) e iconos (placa con su dibujo; en Java el ítem pasa a «invisible»
con SeasonsMenus.button y conserva nombre y lore). Las casillas son las constantes *_SLOT de cada GUI: si cambias una
aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I tools/seasons/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import sys
from pathlib import Path

NS = 'rpgroll_seasons'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'seasons' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

LIST = list(range(36))
LIST_BUTTONS = {40: 'mas', 44: 'volver'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'hub': ('almanaque', 5, [], {10: 'calendario', 12: 'hojas', 14: 'cometa', 16: 'mapa', 40: 'cerrar'}, []),
    'calendars': ('almanaque', 5, LIST, LIST_BUTTONS, []),
    'calendar': ('almanaque', 6, list(range(18, 45)), {10: 'etiqueta', 11: 'pergamino', 49: 'mas', 53: 'volver'}, []),
    'seasons': ('almanaque', 5, LIST, LIST_BUTTONS, []),
    'season': ('almanaque', 6, [], {0: 'etiqueta', 1: 'cuadro', 2: 'paleta', 3: 'pergamino', 4: 'reloj', 9: 'nube',
                                    10: 'jefe', 11: 'dado', 12: 'libro', 13: 'termometro', 14: 'brote', 18: 'hojas',
                                    19: 'calavera', 20: 'cometa', 49: 'volver'}, []),
    'subseasons': ('almanaque', 5, LIST, LIST_BUTTONS, []),
    'mobs': ('almanaque', 5, LIST, LIST_BUTTONS, []),
    'events': ('almanaque', 5, LIST, LIST_BUTTONS, []),
    'event': ('almanaque', 5, [], {10: 'etiqueta', 11: 'cuadro', 12: 'pergamino', 13: 'reloj', 14: 'probar',
                                   22: 'engranaje', 40: 'volver'}, []),
    'components': ('almanaque', 6, list(range(45)), {49: 'mas', 53: 'volver'}, []),
    'regions': ('almanaque', 5, LIST, LIST_BUTTONS, []),
    'region': ('almanaque', 5, [], {10: 'mapa', 11: 'esquina_roja', 12: 'esquina_azul', 13: 'brujula', 14: 'hojas',
                                    15: 'calendario', 40: 'volver'}, []),
}

# Qué paisaje lleva cada menú; «todas» son las cuatro estaciones, de izquierda a derecha.
LANDSCAPE = {'hub': 'todas', 'seasons': 'todas', 'season': 'todas', 'calendars': 'primavera', 'calendar': 'primavera',
             'subseasons': 'otoño', 'mobs': 'invierno', 'events': 'noche', 'event': 'noche', 'components': 'noche',
             'regions': 'desierto', 'region': 'desierto'}
YEAR = ('primavera', 'verano', 'otoño', 'invierno')

# paisaje: cielo arriba, cielo abajo, suelo, suelo oscuro, tierra
COLORS = {
    'primavera': ((104, 178, 226), (206, 232, 236), (122, 196, 88), (80, 146, 62), (126, 90, 64)),
    'verano': ((56, 146, 220), (164, 216, 240), (92, 172, 66), (56, 124, 48), (118, 82, 54)),
    'otoño': ((214, 138, 92), (248, 216, 158), (190, 134, 62), (138, 90, 44), (104, 70, 50)),
    'invierno': ((126, 156, 194), (210, 224, 238), (240, 246, 252), (182, 202, 224), (92, 96, 116)),
    'noche': ((20, 26, 62), (56, 66, 128), (62, 104, 104), (36, 66, 76), (52, 50, 72)),
    'desierto': ((86, 172, 220), (250, 228, 176), (236, 206, 132), (196, 154, 84), (158, 108, 66)),
}

# Iconos y piezas a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'calendario': ['..g.....g....', '.rgrrrrrgrrr.', '.rgrrrrrgrrR.', '.rrrrrrrrrrR.', '.ccccccccccC.', '.cnncttcooCC.',
                   '.cnncttcooCC.', '.ccccccccccC.', '.cttcyycppCC.', '.cttcyycppCC.', '.ccccccccccC.', '.CCCCCCCCCCC.'],
    'hojas': ['...pp...nn...', '..pppp.nnnn..', '.ppwpp.nnwnn.', '.pppPP.nNnnn.', '..pPP...nNN..', '......b......',
              '..oo...b.t...', '.ooooo..twt..', '.oowoo.twtwt.', '.ooRoo..twt..', '..RR...t.t.t.', '.R......ttt..'],
    'cometa': ['..........o..', '.......o.oo..', '.....o..ooy..', '....oo.ooyy..', '......ooyy.o.', '..o..ooyyy...',
               '....wwyyy.o..', '...wwwwyo....', '..wyywwo.....', '..wyyyww..y..', '..YwyyyY.....', '...YYYY......'],
    'nube': ['.....yy......', '...yyyyy.....', '..yywwwyww...', '...wwwwwwww..', '.wwwwwwwwwww.', 'wwwwwwwwwwwwg',
             'gwwwwwwwwwwgg', '.ggggggggggg.', '..t..t..t....', '.tt.tt.tt..t.', '.t..t..t..tt.', '...........t.'],
    'dado': ['.....www.....', '...wwwwwww...', '.wwwwrrwwwww.', 'wwwwwrrwwwwww', 'gwwwwwwwwwwwG', 'gggwwwwwwwGGG',
             'gkggwwwwwGGkG', 'ggggggwGGGGGG', 'gggkgggGGkGGG', '.ggggggGGGGG.', '...ggkgGGG...', '.....ggG.....'],
    'termometro': ['....www......', '...w...w..r..', '...w.t.w.....', '...w.t.w..r..', '...w.r.w.....', '...w.r.w..r..',
                   '...w.r.w.....', '...w.r.w..r..', '..w.rrr.w....', '.w.rrwrr.w...', '.w.rrrrR.w...', '..w.rRR.w....',
                   '...wwwww.....'],
    'brote': ['.nnn.....nn..', 'nnwnn...nnnn.', 'nnnnnn.nnwnn.', '.NnnnN.nnnN..', '...NNn.nNN...', '......nn.....',
              '......n......', '......n......', '...bbbnbbb...', '.bbbBbbbBbbb.', 'bbBbbbBbbbbBb', '.BBBBBBBBBBB.'],
    'brujula': ['....YYYYY....', '..YYcccccYY..', '..YccctcccY..', '.YccctrcccCY.', '.YcccrrrccCY.', '.YcccrrcccCY.',
                '.YccggrcccCY.', '.YccggcccCCY.', '..YcgccccCY..', '..YYCCCCCYY..', '....YYYYY....'],
    # Piezas del suelo.
    'tulipan': ['r.r.r', 'rrrrr', 'rrwrR', '.rRR.', '..n..', 'n.n.n', 'nnnnn', '.nNn.'],
    'margarita': ['.w.w.w.', '..www..', 'wwyYyww', '..yyy..', 'wwyYyww', '..www..', '.w.w.w.', '...n...', '.nnn...',
                  '...n...'],
    'campanilla': ['.pp..', 'pppp.', 'pwpP.', '.PP..', '..n..', '..nn.', '.nn..', '..n..'],
    'seta': ['..rrrr..', '.rwrrrR.', 'rrrrwrRR', 'rwrrrrRR', '..cccC..', '..ccC...', '..ccC...'],
    'calabaza': ['.....n.....', '....nN.....', '.oooooooo..', 'oooRoooRoo.', 'ooRooooRooo', 'okkoookkoRo', 'ooRooooRooo',
                 'okkkkkkkoRo', '.ooRoooRoo.', '..RRRRRRR..'],
    'monton': ['.....o......', '..o.oyo.r...', '.ooroooorro.', 'oyoorroyooRo', 'orooooroooro'],
    'copo': ['....t....', '.t..w..t.', '..t.w.t..', '...www...', 'twwwwwwwt', '...www...', '..t.w.t..', '.t..w..t.',
             '....t....'],
    'muneco': ['...kkkk...', '...kkkk...', '..kkkkkk..', '...wwww...', '...wkwk...', '...wwoo...', '..rrrrrr..',
               'b.wwwwrw.b', '.bwwkwwrb..'.ljust(10)[:10], '..wwwwwg..', '.wwwkwwwg.', '.wwwwwwgg.', '..wwwwgg..'],
    'yeti': ['.t.......t.', '.tt.....tt.', '..wwwwwww..', '.wwwwwwwwg.', '.wkkwwkkwg.', '.wkrwwrkwg.', '.wwwwwwwwg.',
             'wwwkkkkwwgg', 'wwwkwwkwwgg', 'ww.wwwww.gg', 'w..wwwgg..g', '...ww.gg...', '...tt.tt...'],
    'lobo': ['g.g.........', 'gggg......gg', 'gkgg.....gG.', 'wwgggggggG..', '.wwggggggG..', '..wggggGG...', '..gG..gG....',
             '..gG..gG....', '..gG..gG....'],
    'nota': ['....ttttt', '....tTTTt', '....t...t', '....t...t', '....t...t', '.tttt...t', 'tttTt.ttt', 'tttT.tttT',
             '.tt..tttT', '......tt.'],
    'destello': ['....y....', '....y....', '...yyy...', '..yywyy..', 'yyywwwyyy', '..yywyy..', '...yyy...', '....y....',
                 '....y....'],
    'cartel': ['bbbbbbbbbbb', 'bcccccccccB', 'bckkkckkkcB', 'bcccccccccB', 'bckkckkkccB', 'bcccccccccB', 'BBBBBBBBBBB',
               '....bB.....', '....bB.....', '....bB.....'],
    'telescopio': ['.........YY', '......yyyYt', '...YYyyyyYt', '.bbYyyyYY..', 'bbbYYY.....', '.b..gG.....', '...gGgG....',
                   '..gG..gG...', '.gG....gG..', 'gG......gG.'],
    'roca': ['...ggg....', '..gwggGG..', '.gwggggGG.', 'ggggGggGGd', 'gGgggGGGdd'],
    'crater': ['......o.....', '..o..oyo..o.', '....oyyyo...', '...dyywyyd..', '..ddoyyoddd.', '.dddddddddd.'],
    'cactus': ['....nn....', '...nwnN...', '...nnnN...', 'nn.nwnN...', 'nN.nnnN.nn', 'nN.nwnN.nN', 'nnnnnnN.nN',
               '.NNnwnNnnN', '...nnnNNN.', '...nwnN...', '...nnnN...', '...nnnN...'],
    'craneo': ['w........w', 'gw......wg', '.gwwwwwwg.', '...wwwwg..', '...kwkwg..', '...wwwwg..', '....wwg...', '....kwk...'],
    'girasol': ['..yyy..', '.yyyyy.', 'yybBbyy', 'yyBbByy', 'yybBbyy', '.yyyyy.', '..yyy..', '...n...', '.nnn...',
                '...nnn.', '...n...'],
    'mojon': ['.rrrr..', '.rrrrr.', '.rrrr..', '.b.....', '.b.....', '.b.....', '.b.....', 'gggg...', 'gGGg...'],
}
SPRITES['mojon_azul'] = [r.replace('r', 't') for r in SPRITES['mojon']]
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}

# Lo que hay en el suelo de las listas: (pieza, x del centro). Los botones van en x 88 y x 160.
SHELF = {
    'calendars': (('tulipan', 12), ('calendario', 28), ('margarita', 44), ('campanilla', 54), ('reloj', 68),
                  ('tulipan', 107), ('margarita', 117), ('calendario', 133), ('campanilla', 147)),
    'calendar': (('margarita', 12), ('tulipan', 24), ('campanilla', 36), ('tulipan', 54), ('margarita', 66),
                 ('campanilla', 110), ('tulipan', 124), ('margarita', 138)),
    'seasons': (('tulipan', 11), ('margarita', 21), ('campanilla', 32), ('girasol', 54), ('girasol', 68),
                ('calabaza', 109), ('seta', 122), ('muneco', 142)),
    'subseasons': (('seta', 14), ('calabaza', 31), ('monton', 48), ('hojas', 67), ('calabaza', 111), ('seta', 126),
                   ('monton', 141)),
    'mobs': (('yeti', 17), ('lobo', 39), ('muneco', 62), ('lobo', 112), ('yeti', 137)),
    'events': (('telescopio', 16), ('roca', 36), ('crater', 58), ('roca', 108), ('telescopio', 126), ('crater', 142)),
    'components': (('destello', 15), ('nota', 33), ('frasco', 50), ('cartel', 68), ('rayo', 111), ('calavera', 134)),
    'regions': (('mojon', 13), ('cactus', 28), ('craneo', 47), ('cactus', 66), ('mojon_azul', 108), ('mapa', 123),
                ('cactus', 141)),
}


def almanac(m, mj, tools, effects):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width, pal = m.INK, m.WHITE, m.mix, m.W, tools.PALETTE
    wood, wood_light, wood_dark = (150, 98, 56), (194, 138, 84), (92, 58, 36)
    honey = (234, 192, 112)  # el filo de las placas: MenuArtTest lo busca, así que no se usa en nada más
    rows_by_name = {**tools.SPRITES, **effects.SPRITES, **SPRITES}
    icons = {name: tools.sprite(rows) for name, rows in rows_by_name.items()}
    icons['copo'] = tools.sprite(rows_by_name['copo'], (92, 142, 190))
    # Copa del árbol de cada estación: color, luz, sombra.
    crowns = {'primavera': ((246, 172, 206), (255, 216, 232), (216, 116, 166)),
              'verano': ((86, 168, 70), (138, 206, 98), (48, 114, 50)),
              'otoño': ((232, 128, 46), (250, 184, 84), (178, 70, 38))}

    class Almanaque(mj.Family):
        name = 'almanaque'
        base, light, dark, edge = (120, 160, 190), (176, 206, 224), (64, 82, 104), (30, 24, 30)
        slot_fill, slot_shadow, slot_light = (52, 48, 60), (30, 27, 36), (150, 142, 146)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = (232, 218, 184), (30, 24, 30), honey
        tile_face, tile_rim = (48, 40, 44), honey
        menu = ''

        def land(self, x):
            """El paisaje de la columna x: uno en todo el ancho o las cuatro estaciones."""
            kind = LANDSCAPE[self.menu]
            return YEAR[min(3, max(0, x - 4) * 4 // (width - 8))] if kind == 'todas' else kind

        def fill(self, d, x0, y0, x1, y1):
            if y0 > 1:
                return self.earth(d, x0, y0, x1, y1)
            for y in range(y0, y1 + 1):
                t = int((y - y0) / max(1, y1 - y0) * 7) / 7
                for x in range(x0, x1 + 1):
                    # Las estaciones se mezclan a cuadros en el borde.
                    top, bottom, *_ = COLORS[self.land(x + (2 if (x + y) % 2 else -2))]
                    d.point((x, y), fill=mix(top, bottom, t))
            if LANDSCAPE[self.menu] == 'noche':
                for k in range((x1 - x0) * (y1 - y0) // 130):
                    d.point((x0 + (k * 67 + 13) % (x1 - x0), y0 + (k * 41 + k * k * 7 + 5) % (y1 - y0)),
                            fill=(222, 230, 255) if k % 3 else (130, 146, 206))

        def earth(self, d, x0, y0, x1, y1):
            """La tierra bajo el paisaje: capas, piedras y raíces."""
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    soil = COLORS[self.land(x + (2 if (x + y) % 2 else -2))][4]
                    d.point((x, y), fill=mix(soil, ink, 0.1 + 0.08 * ((y - y0) // 16)))
            for k in range(46):
                x, y = x0 + (k * 53 + 9) % (x1 - x0 - 3), y0 + (k * 37 + k * k * 5) % (y1 - y0 - 2)
                soil = COLORS[self.land(x)][4]
                d.rectangle([x, y, x + 1 + k % 2, y + 1], fill=mix(soil, white if k % 3 else ink, 0.24))

        def pill(self, d, x1):
            face = (46, 34, 34)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            for k, color in enumerate(((246, 172, 206), (112, 208, 100), (244, 142, 50), (170, 226, 246))):
                d.rectangle([5, 5 + k * 5 // 2, 6, 7 + k * 5 // 2], fill=color)

        # ---- cielo

        def cloud(self, d, x, y, color=(250, 252, 255)):
            for box in ([x - 9, y - 1, x + 9, y + 4], [x - 6, y - 4, x + 1, y + 3], [x - 1, y - 6, x + 7, y + 3]):
                d.ellipse(box, fill=color)
            d.line([(x - 6, y + 4), (x + 6, y + 4)], fill=mix(color, (90, 110, 150), 0.35))

        def sun(self, d, x, y, r=6):
            for dx, dy in ((0, -1), (0, 1), (-1, 0), (1, 0), (-0.7, -0.7), (0.7, -0.7), (-0.7, 0.7), (0.7, 0.7)):
                d.line([(x + dx * (r + 2), y + dy * (r + 2)), (x + dx * (r + 4), y + dy * (r + 4))], fill=(255, 226, 110))
            d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 212, 84), outline=(224, 150, 48))
            d.point([(x - 2, y - 3), (x - 3, y - 2), (x - 3, y - 3)], fill=white)

        def moon(self, d, x, y):
            d.ellipse([x - 7, y - 7, x + 7, y + 7], fill=(240, 236, 212), outline=ink)
            for dx, dy in ((-3, -2), (2, 1), (-1, 4), (3, -4)):
                d.rectangle([x + dx, y + dy, x + dx + 1, y + dy + 1], fill=(200, 194, 168))

        def birds(self, d, points):
            for x, y in points:
                d.line([(x - 3, y - 1), (x - 1, y - 1), (x, y), (x + 1, y - 1), (x + 3, y - 1)], fill=(52, 60, 84))

        def flakes(self, d, x0, x1, y0, y1, color, n):
            for k in range(n):
                x, y = x0 + (k * 29 + 5) % (x1 - x0), y0 + (k * 17 + k * k * 3) % (y1 - y0)
                d.rectangle([x, y, x + k % 2, y + k % 2], fill=color)

        def leaves(self, d, points):
            for k, (x, y) in enumerate(points):
                d.line([(x, y + 1), (x + 2, y)], fill=((232, 128, 46), (196, 66, 44), (246, 200, 84))[k % 3])
                d.point((x + 1, y + 1), fill=(150, 60, 36))

        def aurora(self, d, y0, y1):
            """Cortinas de luz, a píxel, sobre el cielo que ya hay."""
            px = d._image.load()
            import math
            for band, (color, dy, phase) in enumerate((((96, 236, 170), 0, 0.0), ((170, 120, 240), 9, 1.7))):
                for x in range(4, width - 4):
                    top = y0 + dy + round(5 * math.sin(x / 13 + phase) + 3 * math.sin(x / 6 + phase * 2))
                    tall = 17 + round(6 * math.sin(x / 9 + phase))
                    for k in range(tall):
                        if y0 <= top + k <= y1:
                            fade = (1 - k / tall) * (0.62 if x % 4 < 2 else 0.46)
                            px[x, top + k] = (*mix(px[x, top + k][:3], color, fade), 255)

        def meteor(self, d, x, y, n=12):
            for k in range(n):
                t = 1 - k / n
                d.line([(x + k, y - k), (x + k, y - k - (2 if k < 4 else 1))], fill=mix((60, 60, 120), (255, 196, 92), t))
            d.ellipse([x - 3, y - 2, x + 2, y + 3], fill=(255, 238, 170), outline=(226, 116, 44))

        # ---- suelo

        def ground(self, d, y0, y1, bumps=3):
            """Lomas del color de cada estación, con su filo."""
            import math
            for x in range(4, width - 4):
                _, _, face, shade, _ = COLORS[self.land(x)]
                y = y0 + round(bumps * math.sin(x / 11) / 2 + bumps * math.sin(x / 27 + 1) / 2)
                d.line([(x, y), (x, y1)], fill=face)
                d.point((x, y), fill=mix(face, white, 0.45))
                d.line([(x, max(y + 1, y1 - 2)), (x, y1)], fill=shade)
                if (x * 7) % 11 < 2 and y + 3 < y1:
                    d.point((x, y + 3 + x % 3), fill=shade)

        def put(self, d, name, x, base):
            """Una pieza a píxel apoyada en `base`."""
            rows = rows_by_name[name]
            d.line([(x - len(rows[0]) // 2, base + 1), (x + len(rows[0]) // 2, base + 1)],
                   fill=COLORS[self.land(x)][3])
            icons[name](d, x, base - len(rows) + len(rows) // 2)

        def blobs(self, d, circles, colors):
            """Copa de árbol: círculos con contorno común, luz arriba a la izquierda y sombra abajo."""
            color, light, dark = colors
            for x, y, r in circles:
                d.ellipse([x - r - 1, y - r - 1, x + r + 1, y + r + 1], fill=ink)
            for x, y, r in circles:
                d.ellipse([x - r, y - r, x + r, y + r], fill=dark)
            for x, y, r in circles:
                d.ellipse([x - r, y - r, x + r - 1, y + r - 2], fill=color)
            for x, y, r in circles:
                d.ellipse([x - r + 1, y - r + 1, x + r // 3 - 1, y + r // 3 - 1], fill=light)
                d.ellipse([x - r + 2, y - r + 3, x + r // 3, y + r // 3 + 1], fill=color)

        def trunk(self, d, x, base, h, w=2):
            d.polygon([(x - w - 2, base), (x - w, base - 4), (x - w, base - h), (x + w, base - h), (x + w, base - 4),
                       (x + w + 2, base)], fill=wood, outline=ink)
            d.line([(x - w + 1, base - h), (x - w + 1, base - 3)], fill=wood_light)

        def tree(self, d, x, base, season, s=1.0):
            """El mismo árbol en cada estación."""
            h = round(20 * s)
            if season == 'invierno':
                # Ramas peladas con nieve.
                self.trunk(d, x, base, h)
                for dx, y0, y1 in ((-11, 14, 27), (11, 17, 30), (-5, 20, 36), (6, 22, 37)):
                    a, b = (x, base - round(y0 * s)), (x + round(dx * s), base - round(y1 * s))
                    d.line([a, b], fill=ink, width=4)
                    d.line([a, b], fill=wood, width=2)
                    d.line([(b[0] - 2, b[1] - 1), (b[0] + 2, b[1] - 1)], fill=white, width=2)
                    mid = ((a[0] + b[0]) // 2, (a[1] + b[1]) // 2)
                    d.line([(mid[0] - 1, mid[1] - 2), (mid[0] + 2, mid[1] - 2)], fill=white)
                d.rectangle([x - 4, base - 2, x + 4, base], fill=white)
                return
            self.trunk(d, x, base, h)
            circles = [(x + round(dx * s), base - round(dy * s), round(r * s))
                       for dx, dy, r in ((-9, 24, 8), (9, 24, 8), (0, 21, 8), (-5, 33, 8), (6, 33, 8), (0, 39, 6))]
            self.blobs(d, circles, crowns[season])
            for k, (cx, cy, r) in enumerate(circles[:5]):  # flores, manzanas u hojas sueltas
                color = {'primavera': white, 'verano': (222, 68, 60), 'otoño': (250, 208, 96)}[season]
                d.rectangle([cx + (k % 3) - 1, cy + k % 2, cx + (k % 3), cy + 1 + k % 2], fill=color)

        def pine(self, d, x, base, h=26):
            d.rectangle([x - 1, base - 4, x + 1, base], fill=wood, outline=ink)
            for k in range(3):
                y, w = base - 3 - k * h // 4, 9 - k * 2
                d.polygon([(x - w, y), (x + w, y), (x, y - h // 2 + 1)], fill=(58, 112, 98), outline=ink)
                d.polygon([(x - w // 2, y - h // 4), (x + w // 2, y - h // 4), (x, y - h // 2 + 2)], fill=(238, 246, 252))

        def palm(self, d, x, base, h=30, lean=6):
            points = [(x + lean * k * k // 36, base - h * k // 6) for k in range(7)]
            d.line(points, fill=ink, width=5)
            d.line(points, fill=wood_light, width=3)
            for px, py in points[1:-1]:
                d.line([(px - 1, py), (px + 1, py)], fill=wood_dark)
            tx, ty = points[-1]
            for dx, dy in ((-14, 5), (-11, -5), (14, 5), (11, -5), (-6, 11), (6, 11)):
                bend = (tx + dx // 2, ty + dy // 2 - 4)
                d.line([(tx, ty), bend, (tx + dx, ty + dy)], fill=ink, width=4)
            for dx, dy in ((-14, 5), (-11, -5), (14, 5), (11, -5), (-6, 11), (6, 11)):
                bend = (tx + dx // 2, ty + dy // 2 - 4)
                d.line([(tx, ty), bend, (tx + dx, ty + dy)], fill=(84, 170, 78), width=2)
            d.ellipse([tx - 3, ty, tx, ty + 3], fill=(120, 72, 40), outline=ink)
            d.ellipse([tx + 1, ty + 1, tx + 4, ty + 4], fill=(120, 72, 40), outline=ink)

        # ---- escenas de los menús sin lista

        def hub(self, d, base):
            """El mismo prado en las cuatro estaciones."""
            self.cloud(d, 24, 26)
            self.sun(d, 68, 27)
            self.cloud(d, 110, 25, (255, 238, 214))
            self.cloud(d, 150, 25, (228, 236, 246))
            self.flakes(d, 130, 168, 32, 94, white, 26)
            self.leaves(d, [(92, 60), (120, 66), (96, 78), (124, 84), (90, 90)])
            self.flakes(d, 8, 44, 56, 94, (255, 206, 226), 12)
            self.ground(d, 90, 106)
            for x, season in zip((25, 67, 109, 151), YEAR):
                self.tree(d, x, 95, season)
            for name, x, base in (('tulipan', 9, 101), ('margarita', 40, 103), ('girasol', 51, 102),
                                  ('calabaza', 121, 103), ('muneco', 138, 104)):
                self.put(d, name, x, base)

        def season(self, d, base):
            """Un solo árbol grande que pasa por las cuatro."""
            self.sun(d, 110, 27)
            self.cloud(d, 142, 27)
            self.birds(d, [(122, 45), (131, 41), (158, 46)])
            self.flakes(d, 132, 168, 56, 110, white, 24)
            self.leaves(d, [(116, 98), (122, 88), (98, 106), (126, 104)])
            self.flakes(d, 8, 46, 76, 108, (255, 206, 226), 14)
            self.ground(d, 109, 124)
            x, y = 88, 109
            d.polygon([(x - 10, y + 4), (x - 5, y - 4), (x - 5, y - 26), (x + 5, y - 26), (x + 5, y - 4), (x + 10, y + 4)],
                      fill=wood, outline=ink)
            d.line([(x - 3, y - 24), (x - 3, y - 2)], fill=wood_light, width=2)
            for (dx, dy), season in zip(((-24, 22), (-9, 34), (9, 34), (24, 22)), YEAR):
                a, b = (x, y - 14), (x + dx, y - dy)
                d.line([a, b], fill=ink, width=6)
                d.line([a, b], fill=wood, width=4)
                if season == 'invierno':
                    for ex, ey in ((8, 9), (13, 1), (2, 13), (10, -6)):
                        d.line([b, (b[0] + ex, b[1] - ey)], fill=ink, width=4)
                        d.line([b, (b[0] + ex, b[1] - ey)], fill=wood, width=2)
                        d.line([(b[0] + ex - 2, b[1] - ey - 1), (b[0] + ex + 2, b[1] - ey - 1)], fill=white, width=2)
                else:
                    self.blobs(d, [(b[0] - 7, b[1], 7), (b[0] + 5, b[1] + 1, 7), (b[0], b[1] - 7, 8)], crowns[season])
            for name, px, py in (('tulipan', 12, 118), ('margarita', 24, 120), ('campanilla', 35, 118), ('girasol', 53, 119),
                                 ('calabaza', 120, 119), ('muneco', 142, 118), ('copo', 160, 80)):
                self.put(d, name, px, py) if name != 'copo' else icons[name](d, px, py)

        def calendar(self, d, base):
            """Las estaciones en orden, unidas por flechas: el ciclo que recorre el calendario."""
            d.line([(74, 40), (158, 40)], fill=wood_dark, width=3)
            d.line([(74, 40), (158, 40)], fill=wood_light)
            for k, name in enumerate(('margarita', 'sol', 'hoja', 'copo')):
                x = 74 + k * 28
                d.ellipse([x - 10, 29, x + 10, 49], fill=COLORS[YEAR[k]][1], outline=ink)
                d.ellipse([x - 9, 30, x + 9, 48], outline=COLORS[YEAR[k]][3])
                if name == 'sol':
                    self.sun(d, x, 39, 4)
                elif name == 'hoja':
                    d.polygon([(x - 5, 43), (x - 5, 37), (x + 1, 33), (x + 6, 33), (x + 5, 39), (x, 44)],
                              fill=(232, 128, 46), outline=ink)
                    d.line([(x - 7, 46), (x + 4, 35)], fill=(150, 60, 36))
                else:
                    icons[name](d, x, 39)
            for x in (88, 116, 144):  # después de los círculos, que las taparían
                d.polygon([(x - 2, 36), (x + 2, 40), (x - 2, 44)], fill=(244, 236, 214), outline=ink)
            self.cloud(d, 22, 24)
            self.birds(d, [(46, 24), (55, 27)])

        def event(self, d, base):
            """Noche de aurora con meteoros sobre un lago."""
            self.aurora(d, 18, 66)
            self.moon(d, 156, 30)
            self.meteor(d, 128, 62, 14)
            self.meteor(d, 52, 74, 11)
            self.meteor(d, 146, 78, 9)
            self.ground(d, 88, 106)
            d.ellipse([92, 93, 156, 104], fill=(44, 74, 128), outline=(30, 48, 84))
            for x, y, n in ((102, 97, 10), (124, 96, 12), (112, 100, 18), (138, 99, 8)):
                d.line([(x, y), (x + n, y)], fill=(112, 214, 180))
            for x, y, h in ((14, 96, 30), (31, 99, 24), (165, 97, 26)):
                self.pine(d, x, y, h)
            self.put(d, 'telescopio', 54, 100)
            self.put(d, 'crater', 71, 103)

        def region(self, d, base):
            """Un oasis con su límite marcado de esquina a esquina."""
            self.sun(d, 154, 30, 7)
            self.cloud(d, 24, 25)
            self.birds(d, [(60, 25), (69, 22), (98, 27)])
            d.polygon([(4, 92), (30, 74), (58, 88), (92, 72), (128, 90), (171, 76), (171, 96), (4, 96)],
                      fill=(224, 186, 114))
            self.ground(d, 88, 106)
            d.ellipse([62, 92, 116, 103], fill=(64, 164, 206), outline=(38, 104, 150))
            for x, y, n in ((72, 95, 12), (92, 97, 14), (78, 99, 10)):
                d.line([(x, y), (x + n, y)], fill=(170, 226, 246))
            self.palm(d, 62, 97, 32, -7)
            self.palm(d, 116, 98, 34, 8)
            for x in range(20, 154, 6):  # el borde de la región
                d.line([(x, 68), (x + 2, 68)], fill=(226, 62, 56))
                if not 76 <= x <= 98:
                    d.line([(x, 104), (x + 2, 104)], fill=(226, 62, 56))
            for y in range(68, 104, 6):
                for x in (18, 156):
                    d.line([(x, y), (x, y + 2)], fill=(226, 62, 56))
            self.put(d, 'mojon', 19, 102)
            self.put(d, 'mojon_azul', 158, 76)
            self.put(d, 'cactus', 38, 100)
            self.put(d, 'craneo', 140, 101)

        # ---- montaje

        def decorate(self, d, rows, content):
            last = 17 + (rows - 1) * 18
            scene = getattr(self, self.menu, None)
            if scene:
                scene(d, last + 17)
            if self.menu in SHELF:
                self.ground(d, last + 11, last + 17, 1)
                for name, x in SHELF[self.menu]:
                    self.put(d, name, x, last + 14)

        def frame_border(self, d, h):
            """Marco de madera con una estación en cada esquina: flor, sol, hoja y copo."""
            w = width - 1
            for box in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
                d.rectangle(box, fill=wood, outline=ink)
            for a, b, c, e in ((1, 1, w - 1, 1), (1, h - 3, w - 1, h - 3), (1, 1, 1, h - 2), (w - 2, 1, w - 2, h - 2)):
                d.line([(a, b), (c, e)], fill=wood_light)
            for a, b, c, e in ((2, 2, w - 2, 2), (1, h - 2, w - 1, h - 2), (2, 2, 2, h - 3), (w - 1, 1, w - 1, h - 2)):
                d.line([(a, b), (c, e)], fill=wood_dark)
            corners = ((3, 3, (246, 172, 206), (250, 208, 96)), (w - 3, 3, (255, 212, 84), (255, 250, 214)),
                       (3, h - 4, (232, 128, 46), (150, 60, 36)), (w - 3, h - 4, (170, 226, 246), white))
            for x, y, color, heart in corners:
                d.rectangle([x - 3, y - 3, x + 3, y + 3], fill=ink)
                d.rectangle([x - 2, y - 2, x + 2, y + 2], fill=color)
                d.point([(x - 2, y - 2), (x + 2, y - 2), (x - 2, y + 2), (x + 2, y + 2)], fill=ink)
                d.point([(x, y), (x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], fill=heart)

    mj.FAMILIES['almanaque'] = Almanaque()
    mj.ICONS.update(icons)
    return mj.FAMILIES['almanaque']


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
    from PIL import Image
    tools = load('dungeons_menus', ROOT / 'tools' / 'dungeons' / 'menus.py')
    effects = load('effects_menus', ROOT / 'tools' / 'effects' / 'menus.py')
    tools.NS, tools.OUT = NS, OUT
    family = almanac(m, mj, tools, effects)
    mj.MENUS_JUGADOR.update(MENUS)
    images = []
    for menu_id, (_, rows, *_rest) in MENUS.items():
        family.menu = menu_id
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
        images.append((menu_id, im))
    tools.flat_item('invisible', Image.new('RGBA', (16, 16), (0, 0, 0, 0)))
    tools.preview(images, Path(preview_file), scale=2, cols=4)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'seasons' / 'arte' / 'menus.png')
