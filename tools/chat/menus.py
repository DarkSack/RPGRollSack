"""Fondos dibujados de los menús de RPGRoll-Chat, dentro del pack del jar (namespace rpgroll_chat).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Seasons, con
una familia propia, «plaza»: el pueblo al anochecer para los canales, el salón de los estandartes para los roles, el
teatro para los emotes y la sala de las tablillas para los idiomas. La placa del título es oscura porque los títulos van
en dorado. `menus.pack: auto` los usa donde haya SackResourcePack.

Por menú: contenido (huecos; el ítem real va encima), iconos (placa con su dibujo; en Java el ítem pasa a «invisible»
con ChatMenus.button y conserva nombre y lore) y huecos (placa sin icono; el ítem se ve porque cambia). Las casillas son
las constantes *_SLOT de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Lo que cambia con el menú abierto va en un ítem: las flechas de página (previous, next), que no siempre salen, y la luz
de los interruptores (on, off), encima de su icono.

Desde la raíz del repo:

    python -I tools/chat/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import sys
from pathlib import Path

NS = 'rpgroll_chat'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'chat' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

LIST = list(range(36))
LIST_BUTTONS = {40: 'mas', 44: 'cerrar'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'channels': ('plaza', 6, list(range(45)), {49: 'mas'}, []),
    'channel': ('plaza', 6, [], {10: 'etiqueta', 12: 'paleta', 13: 'escalera', 14: 'ondas', 15: 'catalejo', 16: 'ojo',
                                 19: 'hablar', 20: 'reloj', 21: 'pluma', 22: 'letras', 23: 'nota', 28: 'censura',
                                 29: 'mayusculas', 30: 'enlace', 31: 'puerta', 32: 'mundos', 33: 'barra',
                                 49: 'volver'}, [11]),
    'roles': ('plaza', 5, LIST, LIST_BUTTONS, []),
    'role': ('plaza', 3, [], {9: 'prefijo', 10: 'sufijo', 11: 'paleta', 13: 'escalera', 14: 'llave', 26: 'volver'},
             [12]),
    'emotes': ('plaza', 5, LIST, LIST_BUTTONS, []),
    'emote': ('plaza', 3, [], {10: 'gesto', 11: 'gesto_a_otro', 12: 'ondas', 26: 'volver'}, []),
    'languages': ('plaza', 5, LIST, LIST_BUTTONS, []),
    'language': ('plaza', 3, [], {10: 'etiqueta', 11: 'cifrado', 12: 'razas', 26: 'volver'}, []),
}

# Casillas con la luz de encendido: solo para la vista previa, que en el juego la pone el ítem.
TOGGLES = {'channel': (28, 29, 30, 31, 32, 33)}

PLACE = {'channels': 'pueblo', 'channel': 'pueblo', 'roles': 'salon', 'role': 'salon', 'emotes': 'teatro',
         'emote': 'teatro', 'languages': 'archivo', 'language': 'archivo'}

# Iconos y piezas a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'ondas': ['....ttttt....', '..tt.....tt..', '.t..ttttt..t.', '.t.t.....t.t.', 't.t..yyy..t.t', 't.t.yywyy.t.t',
              't.t.yyyyY.t.t', 't.t..yyY..t.t', '.t.t.....t.t.', '.t..ttttt..t.', '..tt.....tt..', '....ttttt....'],
    'catalejo': ['..........YYy', '.......bbYyyy', '......bbbYywt', '....yybbbbYtt', '...yyybbbB.t.', '..bbyYbBB....',
                 '.bbbbYB......', 'YbbbBB.......', 'YYbBB........', '.YY..........'],
    'hablar': ['.wwwwwwwwwww.', 'wwwwwwwwwwwww', 'wwwwwwwwwwwwg', 'wwTTwwTTwwTTg', 'wwTTwwTTwwTTg', 'wwwwwwwwwwwwg',
               'wwwwwwwwwwwwg', '.gwwwwggggggg', '..wwwg.......', '..wwg........', '..wg.........'],
    'letras': ['....rr.......', '...rrrr......', '...rRrr......', '..rr..rr.....', '..rr..rr.tttt', '.rrrrrrrr...t',
               '.rrRRRRrr.ttt', 'rr......rrT.t', 'rR......rRTtt'],
    'censura': ['.wwwwwwwwwww.', 'wwwwwwwwwwwwg', 'wkwkwwkwwkkwg', 'kkkkkwkwkwwkg', 'wkwkwwkwkwkkg', 'kkkkkwwwkwkkg',
                'wkwkwwkwwkkwg', 'wwwwwwwwwwwwg', '.gwwwwggggggg', '..wwwg.......', '..wwg........'],
    'mayusculas': ['.....oo......', '....oooo.....', '....oooo.....', '...oo..oo....', '...oo..oo..r.', '..oo....oorrr',
                   '..oooooooo.r.', '.ooRRRRRRooR.', '.oo......oo..', 'oo........oo.', 'RR........RR.'],
    'enlace': ['.......gggg..', '......gwwwgg.', '.....gww..ggG', '.....gg...gGG', '...gggg..ggG.', '..gwwgGgggG..',
               '.gwwggGggG...', 'ggw..gGG.....', 'gg...gG......', 'ggg.ggG......', '.ggggG.......', '..GGG........'],
    'mundos': ['....tttt.....', '..ttnnttt....', '.ttnnnnttT...', '.tnnnnttnT...', 'ttnnnttnnTrr.', 'tttnttttTrroor',
               'tttnntttTroorr', '.ttnnttTroorrR', '.tttntTTrrrroR', '..TTTTT.rroorR', '.........rrRR.'],
    'barra': ['ddddddddddddd', 'dTTTTTTTTTTTd', 'dTTTTTTTTTTTd', 'dTTTTTTTTTTTd', 'dTTTTTTTTTTTd', 'dTTwwwwwwwTTd',
              'dTTTTTTTTTTTd', 'dTggggggggwTd', 'dNNNNNNNNNNNd', 'ddddddddddddd'],
    'prefijo': ['yyyyyyy......', 'yoooooY......', 'yowowoY.wwwww', 'yoowooY......', 'yowowoY.gggg.', 'yoooooY......',
                'YYYYYYY......', '.............', '.GGGG.GGGGGG.'],
    'gesto': ['..........cc.', '....bbb...cc.', '...bbbbb..rr.', '...bcccb.rr..', '...ckckc.rr..', '...cccccrr...',
              '....ccc.rr...', '...rrrrrr....', '..rrrrrr.....', '..rrrrR......', '..c.rrR......', '...TT.TT.....',
              '...TT.TT.....'],
    'gesto_a_otro': ['.bbb.....yyy.', 'bbbbb...yyyyy', 'bcccb.r.ycccy', 'ckckcrrrckckc', 'cccccrrrccccc', '.ccc..r..ccc.',
                     'rrrrr...ttttt', 'rrrrrrctttttt', 'rrrrRcctttttT', '.rrrR...tttT.', '.TT.TT.bb.bb.', '.TT.TT.bb.bb.'],
    'cifrado': ['ccccccccccccC', 'ckckkcckckkcC', 'ccccccccccccC', 'ckkckkkcckccC', 'cccccccccpppC', 'cccccccppwwpp',
                'cpcppcpppwPPp', 'ccpcpcppcPwPp', 'cpcppcpppPwPp', 'cccccccpppPpp', 'CCCCCCCCppwpp', '.........ppp.'],
    'razas': ['....n...n....', '....nnnnn....', '...nnnnnnn...', 'n.nnknnnknn.n', '.nnnnnnnnnnn.', '...nnwkwnN...',
              '.bb.nnnnN.yy.', 'bbbb.NNN.yyyy', 'bccb.....yccy', 'ckkc.....ckkc', 'ccccb...yyccc', 'bbbbb...yyyyy',
              '.bbb.....yyy.'],
    # Piezas del suelo, de 15 píxeles de ancho como mucho: caben tras una flecha de página.
    'paloma': ['..........ww..', '.........wkwo.', 'g........www..', 'ggg....gwww...', '.gggwwwwwww...', '..GwwggwwwG...',
               '...wwwwwwG....', '....GGGG......', '.....o.o......', '....oo.oo.....'],
    'sobre': ['wwwwwwwwwwwww', 'wgwwwwwwwwwgw', 'wwgwwwwwwwgww', 'wwwgwwrwwgwww', 'wwwwgrrrgwwww', 'wwwgwrrRwgwww',
              'wwgwwwRwwwgww', 'wgwwwwwwwwwgg', 'ggggggggggggg'],
    'buzon': ['..rrrrrr...y.', '.rrrrrrrr..yy', '.rrrrrrrrr.yy', '.rrkkkkrRR.y.', '.rrrrrrrRR.y.', '.rrrrrrrRRyy.',
              '.RRRRRRRRR...', '....bB.......', '....bB.......', '....bB.......', '....bB.......', '...bbBB......'],
    'farola': ['....d....', '...ddd...', '..ddddd..', '..dyyyd..', '..dywyd..', '..dyyyd..', '...ddd...', '....d....',
               '....d....', '....d....', '....d....', '....d....', '..ddddd..'],
    'campana': ['.....yy.....', '....y..y....', '....yyyy....', '...yywyyY...', '..yywyyyyY..', '..yywyyyyY..',
                '..yyyyyyyY..', '.yyyyyyyyyY.', '.YYYYYYYYYY.', '....oooo....', '.....oo.....'],
    'charla': ['.tttttttt.....', 'tttttttttt....', 'twttwttwtt....', 'tttttttttT....', '.tttTTTTT.yyy.', '.tt...yyyyyyyy',
               '.t...yyyyyyyyy', '.....ykyykyykY', '.....yyyyyyyyY', '......YYYYyyY.', '..........yyY.', '...........y..'],
    'mascara_feliz': ['yyyyyyyyyyyy', 'yywyyyyyyyyY', 'yykkyyyykkyY', 'ykyykyykyykY', 'yyyyyyyyyyyY', 'yyyyyyyyyyyY',
                      'ykyyyyyyyykY', 'yykkkkkkkkyY', '.yykwwwwkyY.', '..yykkkkyY..', '....YYYY....'],
    'mascara_triste': ['tttttttttttt', 'ttwttttttttT', 'tkttktttkttT', 'ttkkttttkktT', 'ttttttttttwT', 'tttttttttTwT',
                       'tttkkkkkttTT', 'ttkrrrrrkttT', '.tkttttttkT.', '..tttttttT..', '....TTTT....'],
    'ramo': ['..rr..pp....', '.rrrr.ppp.y.', '.rRrrppPpyyy', '..RRnnPP.yoy', '..n.rrn.nyy.', '..nnrrrnnn..', '...ncRccn...',
             '...cccccc...', '....cccC....', '....rrrr....', '....cccC....', '.....cC.....'],
    'foco': ['.....dddd....', '....dGGGdd...', '...dGGGGGdd..', '..yydGGGGGd..', '.yyyydGGGd...', '.ywwyydGd....',
             '..yyyyyd.....', '...yyy.d.....', '......ddd....', '.....d.d.d...', '....d..d..d..'],
    'tablilla': ['..gggggggg..', '.gwgggggggG.', '.gtgttgtggG.', '.gttgtgttgG.', '.ggggggggGG.', '.gyygygyygG.',
                 '.ggyyggygGG.', '.ggggggggGG.', '.gpgppgpggG.', '.gppgpggpGG.', '.gggggggGGG.', 'GGGGGGGGGGGG'],
}
SPRITES['sufijo'] = [row[7:] + row[:7] for row in SPRITES['prefijo'][:-1]] + ['.GGGGGG.GGGG.']
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}

# Lo que hay en el suelo de las listas, por columna. Las columnas 4 y 8 son de los botones (en «channels», solo la 4).
SHELF = {
    'channels': ('buzon', 'charla', 'farola', 'paloma', None, 'sobre', 'farola', 'charla', 'campana'),
    'roles': ('escudo', 'medalla', 'estandarte', 'corona', None, 'laurel', 'estandarte', 'estrella', None),
    'emotes': ('mascara_feliz', 'nota', 'ramo', 'mascara_triste', None, 'mascara_feliz', 'foco', 'ramo', None),
    'languages': ('tablilla', 'libros', 'vela', 'pergamino', None, 'pluma', 'vela', 'tablilla', None),
}


def plaza(m, mj, tools, others):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    mint = (134, 214, 190)  # el filo de las placas: MenuArtTest lo busca, así que no se usa en nada más
    gold, gold_dark = (236, 190, 88), (168, 112, 44)
    wood, wood_light, wood_dark = (132, 84, 60), (178, 122, 84), (84, 50, 42)
    red, red_light, red_dark = (168, 40, 52), (208, 66, 70), (108, 22, 42)
    rows_by_name = {k: v for source in (*others, SPRITES) for k, v in source.items()}
    icons = {name: tools.sprite(rows) for name, rows in rows_by_name.items()}

    class Plaza(mj.Family):
        name = 'plaza'
        base, light, dark, edge = (92, 74, 104), (190, 160, 180), (48, 36, 60), (26, 20, 34)
        slot_fill, slot_shadow, slot_light = (50, 42, 60), (28, 22, 36), (146, 130, 156)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = (224, 212, 220), (26, 20, 34), mint
        tile_face, tile_rim = (42, 34, 52), mint
        menu = ''

        # ---- paredes y suelos

        def fill(self, d, x0, y0, x1, y1):
            getattr(self, PLACE[self.menu] + ('_pared' if y0 <= 1 else '_bajo'))(d, x0, y0, x1, y1)

        def bands(self, d, x0, y0, x1, y1, colors):
            """Cielo en franjas, con el borde a cuadros."""
            n = len(colors)
            for y in range(y0, y1 + 1):
                t = (y - y0) / max(1, y1 - y0) * n
                for x in range(x0, x1 + 1):
                    k = min(n - 1, int(t + (0.12 if (x + y) % 2 else 0)))
                    d.point((x, y), fill=colors[k])

        def pueblo_pared(self, d, x0, y0, x1, y1):
            self.bands(d, x0, y0, x1, y1, [(44, 40, 92), (62, 50, 112), (92, 62, 128), (136, 78, 134), (188, 98, 126),
                                           (232, 132, 114), (248, 176, 116)])
            for k in range(26):
                d.point((x0 + (k * 67 + 13) % (x1 - x0), y0 + 16 + (k * 23 + k * k * 7) % ((y1 - y0) // 2)),
                        fill=(250, 240, 214) if k % 3 else (170, 150, 206))

        def pueblo_bajo(self, d, x0, y0, x1, y1):
            """Adoquines."""
            d.rectangle([x0, y0, x1, y1], fill=(58, 50, 70))
            for k, y in enumerate(range(y0, y1 + 1, 7)):
                for n, x in enumerate(range(x0 - k % 2 * 5, x1 + 1, 11)):
                    tone = ((86, 76, 98), (94, 84, 108), (80, 70, 92))[(k * 5 + n * 3) % 3]
                    d.rectangle([max(x0, x), y, min(x1, x + 9), min(y1, y + 5)], fill=tone)
                    d.line([(max(x0, x + 1), y), (min(x1, x + 8), y)], fill=mix(tone, white, 0.16))

        def salon_pared(self, d, x0, y0, x1, y1):
            """Sillares claros, a la luz de las velas."""
            d.rectangle([x0, y0, x1, y1], fill=(74, 60, 84))
            for k, y in enumerate(range(y0, y1 + 1, 10)):
                for n, x in enumerate(range(x0 - k % 2 * 11, x1 + 1, 22)):
                    tone = ((108, 90, 118), (116, 97, 125), (101, 84, 111))[(k * 5 + n * 7) % 3]
                    d.rectangle([max(x0, x), y, min(x1, x + 20), min(y1, y + 8)], fill=tone)
                    d.line([(max(x0, x), y), (min(x1, x + 20), y)], fill=mix(tone, white, 0.14))

        def salon_bajo(self, d, x0, y0, x1, y1):
            """Alfombra con cenefa dorada."""
            d.rectangle([x0, y0, x1, y1], fill=(112, 34, 56))
            for y in range(y0 + 4, y1 + 1, 9):
                for x in range(x0 + 4 + (y - y0) // 9 % 2 * 7, x1 + 1, 14):
                    d.polygon([(x, y - 2), (x + 2, y), (x, y + 2), (x - 2, y)], fill=(142, 50, 70))
            for x in (x0 + 2, x1 - 2):
                d.line([(x, y0), (x, y1)], fill=gold_dark)

        def curtain(self, d, x0, y0, x1, y1):
            """Telón en pliegues de 9 píxeles."""
            for x in range(x0, x1 + 1):
                color = (red_dark, mix(red_dark, red, 0.5), red, red, red_light, red, red, mix(red_dark, red, 0.5),
                         red_dark)[(x - x0) % 9]
                d.line([(x, y0), (x, y1)], fill=color)

        def teatro_pared(self, d, x0, y0, x1, y1):
            self.curtain(d, x0, y0, x1, y1)

        def teatro_bajo(self, d, x0, y0, x1, y1):
            """Tablas del escenario."""
            for y in range(y0, y1 + 1):
                k = (y - y0) // 7
                tone = ((116, 72, 54), (124, 78, 58), (108, 66, 50))[k % 3]
                d.line([(x0, y), (x1, y)], fill=mix(tone, ink, 0.45) if (y - y0) % 7 == 6 else tone)
            for k, y in enumerate(range(y0, y1, 7)):
                for x in range(x0 + 18 + k * 31 % 47, x1, 58):
                    d.line([(x, y), (x, min(y1, y + 5))], fill=(66, 38, 34))

        def archivo_pared(self, d, x0, y0, x1, y1):
            """Piedra azulada con runas apagadas."""
            d.rectangle([x0, y0, x1, y1], fill=(24, 48, 62))
            for k, y in enumerate(range(y0, y1 + 1, 12)):
                for n, x in enumerate(range(x0 - k % 2 * 14, x1 + 1, 28)):
                    tone = ((38, 74, 88), (42, 80, 94), (34, 68, 82))[(k * 5 + n * 7) % 3]
                    d.rectangle([max(x0, x), y, min(x1, x + 26), min(y1, y + 10)], fill=tone)
                    d.line([(max(x0, x), y), (min(x1, x + 26), y)], fill=mix(tone, white, 0.12))
                    if (k * 3 + n) % 4 == 0 and x > x0:
                        self.rune(d, x + 10, y + 3, k * 7 + n, mix(tone, (120, 240, 230), 0.35))

        def archivo_bajo(self, d, x0, y0, x1, y1):
            self.archivo_pared(d, x0, y0, x1, y1)

        def rune(self, d, x, y, seed, color):
            """Un signo de 4x5 que no es de ningún alfabeto."""
            strokes = (((0, 0), (0, 4)), ((3, 0), (3, 4)), ((0, 0), (3, 0)), ((0, 2), (3, 2)), ((0, 4), (3, 4)),
                       ((0, 4), (3, 1)), ((0, 0), (3, 3)))
            for k in {seed % 7, seed * 3 % 7, (seed * 5 + 2) % 7}:
                (ax, ay), (bx, by) = strokes[k]
                d.line([(x + ax, y + ay), (x + bx, y + by)], fill=color)

        def pill(self, d, x1):
            face = (40, 30, 48)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=(240, 128, 104))

        # ---- piezas

        def put(self, d, name, x, base):
            rows = rows_by_name[name]
            half = len(rows[0]) // 2
            d.line([(x - half, base + 1), (x + half, base + 1)], fill=mix(ink, (90, 70, 90), 0.4))
            icons[name](d, x, base - len(rows) + len(rows) // 2)

        def bubble(self, d, x0, y0, x1, y1, tail):
            """Bocadillo; tail = x de la punta, hacia abajo."""
            color, shade = white, mix(white, (70, 60, 110), 0.28)
            d.rectangle([x0 + 1, y0, x1 - 1, y1], fill=color, outline=ink)
            d.rectangle([x0, y0 + 1, x1, y1 - 1], fill=color, outline=ink)
            d.rectangle([x0 + 1, y0 + 1, x1 - 1, y1 - 1], fill=color)
            d.line([(x0 + 1, y1 - 1), (x1 - 1, y1 - 1)], fill=shade)
            d.polygon([(tail - 3, y1), (tail + 2, y1), (tail - 1, y1 + 4)], fill=color, outline=ink)
            d.line([(tail - 2, y1), (tail + 1, y1)], fill=color)

        def person(self, d, x, base, shirt, hair, arms='abajo', skin=(240, 200, 164), pants=(60, 62, 104)):
            """Un vecino de 20 píxeles de alto."""
            skin_dark = mix(skin, (150, 70, 60), 0.35)

            def box(x0, y0, x1, y1, color):
                d.rectangle([x + x0 - 1, base + y0 - 1, x + x1 + 1, base + y1 + 1], fill=ink)
                d.rectangle([x + x0, base + y0, x + x1, base + y1], fill=color)
            reach = {'abajo': ((-6, -11, -5, -5), (4, -11, 5, -5)), 'saluda': ((-6, -11, -5, -5), (5, -18, 6, -10)),
                     'arriba': ((-7, -18, -6, -10), (5, -18, 6, -10)), 'cruz': ((-10, -11, -5, -10), (4, -11, 9, -10))}
            for arm in reach[arms]:
                box(*arm, shirt)
                hand = arm[1] if arm[1] < -12 else arm[3]
                if arms == 'cruz':
                    hx = arm[0] if arm[0] < 0 else arm[2]
                    d.rectangle([x + hx, base + arm[1], x + hx, base + arm[3]], fill=skin)
                else:
                    d.rectangle([x + arm[0], base + hand, x + arm[2], base + hand], fill=skin)
            box(-3, -4, -1, 0, pants)
            box(0, -4, 2, 0, pants)
            box(-4, -11, 3, -5, shirt)
            d.line([(x + 3, base - 11), (x + 3, base - 5)], fill=mix(shirt, ink, 0.3))
            box(-4, -19, 3, -12, skin)
            d.rectangle([x - 4, base - 19, x + 3, base - 17], fill=hair)
            d.line([(x - 4, base - 19), (x - 4, base - 15)], fill=hair)
            d.point([(x - 2, base - 15), (x + 1, base - 15)], fill=ink)
            d.line([(x - 1, base - 13), (x + 1, base - 13)], fill=skin_dark)

        def house(self, d, x0, x1, top, base, wall, roof, windows, chimney=None):
            """Casa con tejado a dos aguas y ventanas encendidas."""
            cx, eave = (x0 + x1) // 2, top + (x1 - x0) // 3
            if chimney:
                d.rectangle([chimney, top, chimney + 4, eave], fill=(120, 74, 74), outline=ink)
                for k, (dx, dy) in enumerate(((1, -4), (3, -8), (2, -13))):
                    d.ellipse([chimney + dx, top + dy, chimney + dx + 3 + k, top + dy + 3], fill=(206, 184, 206))
            d.rectangle([x0 + 1, eave, x1 - 1, base], fill=wall, outline=ink)
            d.line([(x1 - 2, eave), (x1 - 2, base - 1)], fill=mix(wall, ink, 0.25))
            d.polygon([(x0 - 2, eave + 1), (cx, top), (x1 + 2, eave + 1)], fill=roof, outline=ink)
            d.line([(x0 + 1, eave - 1), (cx, top + 2)], fill=mix(roof, white, 0.35))
            for wx, wy in windows:
                d.rectangle([wx, wy, wx + 5, wy + 6], fill=(255, 214, 112), outline=ink)
                d.line([(wx + 1, wy + 1), (wx + 1, wy + 4)], fill=(255, 244, 190))
                d.line([(wx + 3, wy + 1), (wx + 3, wy + 5)], fill=wood_dark)

        def door(self, d, x, base):
            d.rectangle([x, base - 10, x + 6, base], fill=wood, outline=ink)
            d.line([(x + 2, base - 8), (x + 2, base - 1)], fill=wood_light)
            d.point((x + 5, base - 4), fill=gold)

        def banner_flag(self, d, x, y, color, w=11, h=20):
            """Estandarte colgado, con cola de golondrina."""
            d.line([(x - w // 2 - 2, y), (x + w // 2 + 2, y)], fill=ink, width=3)
            d.line([(x - w // 2 - 1, y), (x + w // 2 + 1, y)], fill=gold)
            d.polygon([(x - w // 2, y + 2), (x + w // 2, y + 2), (x + w // 2, y + h), (x, y + h - 5), (x - w // 2, y + h)],
                      fill=color, outline=ink)
            d.line([(x - w // 2 + 1, y + 3), (x - w // 2 + 1, y + h - 3)], fill=mix(color, white, 0.4))

        def glow(self, d, cx, cy, radius, color, strength=0.4, y0=17, y1=999):
            px = d._image.load()
            for y in range(max(y0, cy - radius), min(y1, d._image.height - 1, cy + radius) + 1):
                for x in range(max(4, cx - radius), min(width - 5, cx + radius) + 1):
                    t = 1 - ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5 / radius
                    if t > 0:
                        px[x, y] = (*mix(px[x, y][:3], color, strength * (1 + int(t * 3)) / 3), 255)

        # ---- escenas de los editores

        def channel(self, d, base):
            """La plaza: cada casa habla, y la campana de la torre llega a todas."""
            d.ellipse([12, 19, 27, 34], fill=(250, 238, 206), outline=ink)
            for x, y in ((17, 23), (22, 28), (16, 29)):
                d.rectangle([x, y, x + 1, y + 1], fill=(214, 194, 170))
            for x, y in ((58, 26), (100, 24), (128, 28)):
                icons['paloma'](d, x, y)
                d.rectangle([x + 7, y + 1, x + 13, y + 5], fill=white, outline=ink)
                d.point((x + 10, y + 3), fill=(222, 68, 60))
            hill = (74, 52, 98)
            d.polygon([(4, 100), (40, 82), (84, 98), (120, 80), (171, 96), (171, base), (4, base)], fill=hill)
            d.rectangle([4, 115, width - 5, base], fill=(104, 90, 112))
            for k, y in enumerate((117, 121)):
                for x in range(6 + k * 5, width - 6, 10):
                    d.line([(x, y), (x + 6, y)], fill=(130, 114, 136))
            # Torre de la campana.
            d.rectangle([148, 66, 169, 116], fill=(150, 132, 156), outline=ink)
            d.line([(167, 67), (167, 115)], fill=(112, 94, 122))
            for k, y in enumerate(range(94, 114, 6)):
                for x in (151 + k % 2 * 5, 160 + k % 2 * 3):
                    d.line([(x, y), (x + 3, y)], fill=(122, 104, 130))
            d.pieslice([151, 70, 166, 92], 180, 360, fill=(38, 28, 54), outline=ink)
            d.rectangle([151, 81, 166, 90], fill=(38, 28, 54))
            d.rectangle([148, 90, 169, 92], fill=(176, 156, 180), outline=ink)
            icons['campana'](d, 159, 82)
            d.polygon([(145, 67), (158, 54), (160, 54), (171, 67)], fill=(196, 80, 84), outline=ink)
            d.line([(149, 65), (158, 56)], fill=(236, 130, 120))
            self.door(d, 156, 116)
            # Casas.
            self.house(d, 6, 23, 84, 116, (214, 184, 160), (92, 88, 150), [(12, 95)], 17)
            self.door(d, 12, 116)
            self.house(d, 27, 49, 91, 116, (236, 208, 170), (184, 92, 72), [(30, 102)])
            self.door(d, 40, 116)
            self.house(d, 54, 74, 94, 116, (190, 176, 200), (76, 120, 124), [(66, 104)])
            self.door(d, 57, 116)
            self.house(d, 103, 123, 92, 116, (226, 190, 156), (148, 84, 120), [(106, 102)])
            self.door(d, 114, 116)
            self.house(d, 126, 143, 94, 116, (208, 196, 190), (184, 92, 72), [(129, 104)])
            self.door(d, 136, 116)
            self.put(d, 'farola', 76, 119)
            self.put(d, 'farola', 101, 119)

        def role(self, d, base):
            """El salón: un caballero con su prefijo encima, entre los estandartes de cada rol."""
            for x, color in ((14, (196, 58, 64)), (34, (76, 134, 214)), (54, (236, 176, 60)), (74, (98, 178, 92)),
                             (94, (158, 104, 214))):
                self.banner_flag(d, x, 19, color, h=15)
            d.rectangle([4, 57, width - 5, base], fill=(112, 34, 56))
            d.line([(4, 56), (width - 5, 56)], fill=ink)
            d.line([(4, 57), (width - 5, 57)], fill=gold)
            d.line([(4, 59), (width - 5, 59)], fill=gold_dark)
            self.glow(d, 142, 42, 26, (255, 206, 120), 0.45, 17, 55)
            d.rectangle([126, 56, 149, 66], fill=(168, 152, 176), outline=ink)
            d.line([(127, 57), (148, 57)], fill=(220, 208, 224))
            self.person(d, 138, 55, (76, 134, 214), (190, 194, 202), 'cruz', pants=(92, 96, 110))
            icons['corona'](d, 138, 33)
            d.rectangle([113, 18, 169, 27], fill=(40, 30, 48), outline=ink)
            d.rectangle([115, 20, 133, 25], fill=(236, 176, 60))
            for x in (118, 122, 126, 130):
                d.line([(x, 21), (x, 24)], fill=(120, 74, 30))
            d.line([(136, 22), (158, 22)], fill=white)
            d.line([(136, 24), (152, 24)], fill=(170, 160, 184))
            for name, x in (('escudo', 18), ('medalla', 38), ('estrella', 58), ('laurel', 78), ('escudo', 104)):
                self.put(d, name, x, base - 3)

        def emote(self, d, base):
            """El escenario: uno saluda, otro llora y otro baila."""
            d.rectangle([22, 17, 153, 58], fill=(52, 38, 72))
            self.glow(d, 116, 40, 38, (255, 232, 160), 0.6, 17, 58)
            for y in range(56, base + 1):
                d.line([(4, y), (width - 5, y)], fill=(150, 96, 66) if (y - 56) % 5 else (102, 60, 48))
            d.line([(4, 56), (width - 5, 56)], fill=(206, 146, 100))
            for cx, w in ((95, 13), (118, 13), (141, 11)):
                d.ellipse([cx - w, 59, cx + w - 2, 65], fill=(196, 138, 88))
            self.person(d, 94, 62, (222, 68, 60), (100, 60, 40), 'saluda')
            self.person(d, 118, 62, (100, 176, 222), (240, 200, 90))
            d.line([(116, 49), (116, 51)], fill=(150, 226, 250))
            d.line([(119, 49), (119, 51)], fill=(150, 226, 250))
            self.person(d, 140, 62, (176, 112, 226), (50, 40, 60), 'arriba')
            self.bubble(d, 86, 18, 104, 35, tail=96)
            icons['corazon'](d, 95, 26)
            self.bubble(d, 130, 18, 148, 35, tail=140)
            icons['nota'](d, 139, 26)
            # El telón, recogido a los lados, y la bambalina.
            self.curtain(d, 4, 17, 21, base)
            self.curtain(d, 152, 17, 171, 54)
            for x in (22, 151):
                d.line([(x, 17), (x, base if x == 22 else 54)], fill=ink)
            d.rectangle([4, 46, 21, 48], fill=gold, outline=gold_dark)
            d.rectangle([152, 44, 171, 46], fill=gold, outline=gold_dark)
            for x in range(26, 78):
                fold = (red_dark, red, red_light, red)[(x // 2) % 4]
                d.line([(x - 2, 17), (x - 2, 24 + ((x * 5) % 26 > 13) + (3 if (x // 13) % 2 else 1))], fill=fold)
            for name, x in (('mascara_feliz', 36), ('mascara_triste', 54)):
                self.put(d, name, x, base - 2)

        def language(self, d, base):
            """La piedra con el mismo texto en tres alfabetos."""
            d.rectangle([4, 60, width - 5, base], fill=(62, 50, 64))
            d.line([(4, 60), (width - 5, 60)], fill=(134, 108, 112))
            self.glow(d, 116, 40, 44, (110, 236, 226), 0.36, 17, 59)
            stone, shade = (156, 166, 180), (108, 118, 136)
            d.polygon([(92, 66), (92, 26), (97, 20), (132, 18), (141, 24), (141, 66)], fill=stone, outline=ink)
            d.line([(139, 26), (139, 65)], fill=shade)
            d.line([(94, 27), (98, 22), (130, 20)], fill=(214, 222, 232))
            for band, (y, color) in enumerate(((24, (44, 150, 160)), (39, (190, 120, 36)), (53, (130, 72, 190)))):
                for row in range(2 if band != 2 else 1):
                    for k in range(7 if row else 6):
                        self.rune(d, 96 + k * 6, y + row * 6, band * 17 + row * 5 + k * 3 + 1, color)
                if band:
                    d.line([(95, y - 3), (137, y - 3)], fill=shade)
            d.rectangle([88, 65, 145, base], fill=(122, 130, 148), outline=ink)
            d.line([(89, 66), (144, 66)], fill=(180, 190, 204))
            for name, x in (('libros', 16), ('vela', 34), ('pergamino', 52), ('pluma', 72)):
                self.put(d, name, x, base - 2)
            for x, y, seed, color in ((82, 24, 86, (120, 240, 230)), (152, 24, 155, (250, 208, 96)),
                                      (159, 38, 158, (196, 150, 74)), (150, 47, 89, (190, 130, 240))):
                self.rune(d, x, y, seed, color)

        # ---- montaje

        def shelf(self, d, last):
            """El suelo de la fila de botones de las listas."""
            place, y0, y1 = PLACE[self.menu], last + 11, last + 17
            face, top = {'pueblo': ((104, 90, 112), (150, 132, 156)), 'salon': ((112, 34, 56), gold),
                         'teatro': ((150, 96, 66), (206, 146, 100)), 'archivo': ((62, 50, 64), (134, 108, 112))}[place]
            if place == 'teatro':
                d.rectangle([4, last, width - 5, y0], fill=(52, 38, 72))
            d.rectangle([4, y0, width - 5, y1], fill=face)
            d.line([(4, y0), (width - 5, y0)], fill=top)
            d.line([(4, y1), (width - 5, y1)], fill=mix(face, ink, 0.4))
            for col, name in enumerate(SHELF[self.menu]):
                if name:
                    self.put(d, name, 16 + col * 18, last + 14)

        def decorate(self, d, rows, content):
            last = 17 + (rows - 1) * 18
            if self.menu in SHELF:
                self.shelf(d, last)
            else:
                getattr(self, self.menu)(d, last + 17)
            d.line([(4, last + 18), (width - 5, last + 18)], fill=self.edge)

        def frame_border(self, d, h):
            """Marco de madera con un bocadillo en cada esquina."""
            w = width - 1
            for box in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
                d.rectangle(box, fill=wood, outline=ink)
            for a, b, c, e in ((1, 1, w - 1, 1), (1, h - 3, w - 1, h - 3), (1, 1, 1, h - 2), (w - 2, 1, w - 2, h - 2)):
                d.line([(a, b), (c, e)], fill=wood_light)
            for a, b, c, e in ((2, 2, w - 2, 2), (1, h - 2, w - 1, h - 2), (2, 2, 2, h - 3), (w - 1, 1, w - 1, h - 2)):
                d.line([(a, b), (c, e)], fill=wood_dark)
            corners = ((0, 0, (240, 128, 104)), (w - 8, 0, (100, 220, 228)), (0, h - 7, (250, 208, 96)),
                       (w - 8, h - 7, (182, 118, 240)))
            for x, y, color in corners:
                d.rectangle([x, y, x + 8, y + 6], fill=color, outline=ink)
                d.line([(x + 1, y + 1), (x + 7, y + 1)], fill=mix(color, white, 0.5))
                d.point([(x + 2, y + 3), (x + 4, y + 3), (x + 6, y + 3)], fill=ink)

    mj.FAMILIES['plaza'] = Plaza()
    mj.ICONS.update(icons)
    return mj.FAMILIES['plaza']


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def arrow(m, draw):
    """Flecha con su placa entera: sale encima de lo que haya pintado en el suelo de la lista."""
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (42, 34, 52, 255))
    d = ImageDraw.Draw(image)
    d.rectangle([0, 0, 15, 15], outline=m.INK)
    d.rectangle([1, 1, 14, 14], outline=(134, 214, 190))
    draw(d, 8, 8)
    return image


def light(m, color):
    """Bombilla en la esquina de abajo a la derecha; el resto deja ver el icono del interruptor."""
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(image)
    d.rectangle([10, 11, 15, 14], fill=m.INK)
    d.rectangle([11, 10, 14, 15], fill=m.INK)
    d.rectangle([11, 11, 14, 14], fill=color)
    d.rectangle([11, 11, 12, 12], fill=m.mix(color, m.WHITE, 0.6))
    return image


def main(maquinas, preview_file):
    sys.dont_write_bytecode = True
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    tools = load('dungeons_menus', ROOT / 'tools' / 'dungeons' / 'menus.py')
    others = [tools.SPRITES] + [load(f'{name}_menus', ROOT / 'tools' / name / 'menus.py').SPRITES
                                for name in ('effects', 'ascension', 'seasons')]
    tools.NS, tools.OUT = NS, OUT
    family = plaza(m, mj, tools, others)
    mj.MENUS_JUGADOR.update(MENUS)
    items = {'invisible': Image.new('RGBA', (16, 16), (0, 0, 0, 0)), 'previous': arrow(m, m.icon_back),
             'next': arrow(m, m.icon_next), 'on': light(m, (96, 224, 96)), 'off': light(m, (206, 60, 60))}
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
        for k, slot in enumerate(TOGGLES.get(menu_id, ())):
            x, y = m.slot_xy(slot)
            im.alpha_composite(items['off' if k == 2 else 'on'], (x + 1, y + 1))
        images.append((menu_id, im))
    for name, image in items.items():
        tools.flat_item(name, image)
    tools.preview(images, Path(preview_file), scale=2, cols=4)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'chat' / 'arte' / 'menus.png')
