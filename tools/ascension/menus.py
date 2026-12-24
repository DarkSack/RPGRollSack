"""Fondos dibujados de los menús de RPGRoll-Ascension, dentro del pack del jar (namespace rpgroll_ascension).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Effects, con
una familia propia, «firmamento»: cielo de noche con constelaciones, suelo de mármol y marco dorado. Cada categoría
tiene su emblema. La placa del título es oscura porque los títulos van en dorado. `menus.pack: auto` los usa donde haya
SackResourcePack.

Por menú: contenido (huecos; el ítem real va encima) e iconos (placa con su dibujo; en Java el ítem pasa a «invisible»
con AscensionMenus.button y conserva nombre y lore). Las casillas son las constantes *_SLOT de cada GUI: si cambias una
aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I tools/ascension/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import math
import sys
from pathlib import Path

NS = 'rpgroll_ascension'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'ascension' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

# categoría: (menú de lista, menú de edición, filas del editor, {casilla: icono} del editor)
CATEGORIES = {
    'evolution': ('evolutions', 4, {9: 'uno', 10: 'etiqueta', 11: 'pergamino', 12: 'espada', 13: 'gema', 14: 'libro',
                                    15: 'llama', 16: 'escudo', 17: 'escudo_roto', 18: 'pico'}),
    'specialization': ('specializations', 4, {9: 'yelmo', 10: 'etiqueta', 11: 'pergamino', 12: 'espada',
                                              13: 'conflicto', 14: 'peto', 15: 'arbol', 16: 'podar'}),
    'prestige': ('prestiges', 3, {10: 'nivel', 12: 'estrella', 14: 'libro'}),
    'affinity': ('affinities', 3, {10: 'etiqueta', 12: 'opuestas', 14: 'escudo'}),
    'job': ('jobs', 3, {9: 'pico', 10: 'etiqueta', 11: 'nivel', 12: 'receta', 13: 'azada', 14: 'pergamino'}),
    'secret': ('secrets', 3, {10: 'ojo', 12: 'diana', 14: 'pergamino'}),
    'faction': ('factions', 3, {11: 'etiqueta'}),
    'achievement': ('achievements', 3, {10: 'etiqueta', 16: 'pergamino'}),
    'title': ('titles', 3, {11: 'etiqueta'}),
    'legacy': ('legacies', 3, {11: 'estrella', 13: 'nivel', 15: 'monedas'}),
}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {}
for _editor, (_browser, _rows, _icons) in CATEGORIES.items():
    MENUS[_browser] = ('firmamento', 5, list(range(36)), {40: 'mas', 44: 'cerrar'}, [])
    MENUS[_editor] = ('firmamento', _rows, [], {**_icons, _rows * 9 - 1: 'volver'}, [])

# Dónde va el emblema en cada editor: x del centro, donde no hay botones.
EMBLEM_X = {'evolution': (62, 118), 'specialization': (50, 118), 'prestige': (133,), 'affinity': (134,), 'job': (137,),
            'secret': (133,), 'faction': (92, 134), 'achievement': (88,), 'title': (112,), 'legacy': (24, 146)}

# Iconos a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'llama': ['......o......', '.....oo......', '.....ooo.....', '..o.oooo.....', '..ooooooo.o..', '.ooooyoooooo.',
              '.oooyyyooooo.', '.ooyyyyyoooR.', '.ooywwyyyooR.', '.RoywwwyyoRR.', '..RoywwyoRR..', '...RRooRRR...'],
    'escudo': ['.ggggggggggg.', '.gtttttTTTTg.', '.gtwtttTTTTg.', '.gtwttyyTTTg.', '.gttyyyyyyTg.', '.gtttyyyyTTg.',
               '.gttyyyyyyTg.', '.gtttyyTTTTg.', '..gttttTTTg..', '...gtttTTg...', '....gttTg....', '.....ggg.....'],
    'escudo_roto': ['.ggggg..gggg.', '.grrrg.gRRRg.', '.grwrrg.gRRg.', '.grwrg.gRRRg.', '.grrrrg.gRRg.', '.grrrg.gRRRg.',
                    '.grrg.gRRRRg.', '.grrrg.gRRRg.', '..grg.gRRRg..', '...grg.gRg...', '....g.gRg....', '.......g.....'],
    'pico': ['...ggggggg...', '.gwwwwwgggGG.', '.gG.....bbgG.', '.......bbBgG.', '......bbB.gG.', '.....bbB..gG.',
             '....bbB...G..', '...bbB.......', '..bbB........', '.bbB.........', 'bbB..........', 'bB...........'],
    'yelmo': ['.....rrr.....', '....rrrRr....', '....ggrgg....', '..ggwgGgggg..', '..gwggGgggG..', '.ggwggGgggGg.',
              '.gkkkkGkkkkg.', '.gggggGggggG.', '.ggwkgGgkggG.', '.gggkgGgkgGG.', '..ggkgGgkGG..', '...gggGgGG...'],
    'peto': ['.ggg.....ggg.', 'ggwgg...ggggG', 'gwggggggggggG', 'gwgggyyygggGG', '.gggyyYyygGG.', '..gggyYygGG..',
             '..gwgggggGG..', '..gwgGGGgGG..', '..gwgggggGG..', '..ggGGGGgGG..', '..gggggggGG..', '...GGGGGGG...'],
    'arbol': ['.....ttt.....', '.....twt.....', '.....ttt.....', '......g......', '..gggggggggg.', '..g...g...g..',
              '.nnn.yyy.ppp.', '.nwn.ywy.pwp.', '.nnn.yyy.ppp.', '..g.......g..', '.ttt.....ooo.', '.twt.....owo.',
              '.ttt.....ooo.'],
    'podar': ['.....ttt.....', '.....twt.....', '.....ttt.....', '......g......', '..ggggg......', '..g..........',
              '.nnn..rr...rr', '.nwn..rrr.rrr', '.nnn...rrrrr.', '..g.....rrr..', '.ttt...rrrrr.', '.twt..rrr.rrR',
              '.ttt..rR...rR'],
    'nivel': ['......n......', '.....nwn.....', '....nwnnn....', '...nwnnnnN...', '..nwnnNnnnN..', '.nnnnN.NnnnN.',
              '.nNN..n..NNN.', '.....nwn.....', '....nwnnn....', '...nwnNnnN...', '..nnnN.NnnN..', '..NNN...NNN..'],
    'estrella': ['......y......', '.....ywy.....', '.....ywy.....', '....yywyy....', 'yyyyywwyyyyyy', '.ywwwwwyyyyY.',
                 '..yywwyyyyY..', '...ywyyyyY...', '...yyyyyyY...', '..yyyyYyyyY..', '..yyYY.YYyY..', '.YYY.....YYY.'],
    'opuestas': ['....ooooo....', '..ooooooooo..', '.ooooyooooot.', '.ooyyyyooott.', 'ooooyyoootttt', 'oooooooottttt',
                 'ooooooottttttt'[:13], 'oooottttttttt', 'oootttttwtttt', '.oottttwwwtt.', '.ottttttwttT.',
                 '..ttttttttT..', '....tttTT....'],
    'receta': ['bbbbbbbbbbbbb', 'bccccccccccCb', 'bcgkgkgkgcccb', 'bckgkgkgkctcb', 'bcgkgkgkgtttb', 'bckgkgkgkctcb',
               'bcgkgkgkgcccb', 'bccccccccccCb', 'bBBBBBBBBBBBb', '.bB.......bB.', '.bB.......bB.', '.bB.......bB.'],
    'azada': ['..gggggg.....', '.gwwwwwgb....', '.gwGGGGbbB...', '.gG...bbB....', '.gG...bbB....', '......bbB....',
              '.....bbB.....', '.....bbB.....', '.....bbB.....', '....bbB......', '....bbB......', '....bB.......'],
    'ojo': ['.............', '....ppppp....', '..ppwwwwwpp..', '.pwwwtttwwwp.', 'pwwwttkttwwwp', 'pwwwtkkktwwwP',
            'pwwwtkwktwwwP', '.pwwwtktwwwP.', '..PPwwwwwPP..', '....PPPPP....', '..y...y...y..', '.y....y....y.'],
    # Piezas pequeñas para el mármol de las listas.
    'capullo': ['.....bb.....', '......b.....', '.....nn.....', '....nwnN....', '...nwnnnN...', '...nwnnNN...',
                '...nnnnnN...', '...nnNnNN...', '....nnnN....', '....nNNN....', '.....NN.....'],
    'mariposa': ['pp.......pp', 'pppp.k.pppp', 'pwppp.pppwp', 'pptppkpptpp', '.ppppkpppp.', '..PPPkPPP..',
                 '..PyPkPyP..', '..PPP.PPP..', '...P...P...'],
    'huevo': ['....cc....', '...cccc...', '..cwcccC..', '..cwctcC..', '.cwcttccC.', '.cccctccC.', '.ctccccCC.', '.cttccCC..',
              '..cccCC...', 'YYYYYYYYYY', '.YyYyYyYY.'],
    'espadas': ['ww.........ww', 'wgw.......wgg', '.wgw.....wgg.', '..wgw...wgg..', '...wgw.wgg...', '....wgwgg....',
                '.....wgg.....', '....wggwg....', 'y..wgg.wgg..y', '.ywgg...wggy.', '..yy.....yy..', '.bByy...yybB.',
                'bB..y...y..bB'],
    'laurel': ['..n.......n..', '.nn.......nn.', 'nN.n.....n.Nn', 'n.nn.....nn.n', 'nnN.......Nnn', '.n.nn...nn.n.',
               '.nnN.....Nnn.', '..n.nn.nn.n..', '..nnN...Nnn..', '...nnnynnn...', '.....yYy.....'],
    'medalla': ['rr.....RR', 'rrr...RRR', '.rrr.RRR.', '..rrRRR..', '...yyy...', '..yyyyY..', '.yywyyyY.', '.ywyyyyY.',
                '.yyyyyYY.', '..yyyYY..', '...YYY...'],
    'yunque': ['.gggggggggggg', 'wwwwwwwwwwwwG', '..ggggggggGGG', '....gggggG...', '.....gggG....', '.....gggG....',
               '....ggggGG...', '...ggggggGG..', '..dddddddddd.'],
    'lingotes': ['....yyyyy....', '...ywyyyyY...', '...YYYYYYY...', '.ooooo.ooooo.', 'owooooRwooooR', 'RRRRRRRRRRRRR'],
    'vela': ['..o..', '.oyo.', '.oyo.', '..k..', '.ccC.', '.ccC.', '.ccC.', '.ccC.', '.ccC.', 'YyyyY', '.YYY.'],
    'llave': ['.yyy.........', 'yy.yy........', 'y...yyyyyyyyy', 'y...YYYYyYyYy', 'yy.yy...y.y.y', '.YYY.....Y...'],
    'castillo': ['g.g.g.....g.g.g', 'ggggg.....ggggG', '.gkg..g.g..gkG.', '.gggggggggggGG.', '.gggGgggGgggGG.',
                 '.ggggbbbbbgggG.', '.gGgbbBbbBbgGG.', '.gggbbBbbBbggG.', '.gggbbBbbBbggG.'],
    'copa': ['.yyyyyyyyy.', 'y.ywyyyyY.Y', 'y.ywyyyyY.Y', 'yyywyyyyYYY', '..yywyyYY..', '...yyyYY...', '....yYY....',
             '.....yY....', '....yyYY...', '..bbbbbBB..', '..bBBBBBB..'],
    'corona': ['r.....t.....r', 'y.....y.....y', 'yy...yyy...yY', 'yyy.yywyy.yyY', 'yywyywyyyyyYY', 'yywyyyyyyyyYY',
               'yyrryyttyyrYY', 'YYYYYYYYYYYYY'],
    'pluma': ['.......ww', '......wwg', '.....wwgg', '....wwgg.', '...wwgg..', '...wgg...', '..bgg....', '..b......',
              'dkddd....', 'dtttd....', 'ddddd....'],
    'urna': ['..ggggg..', '...ggG...', '..ggggG..', '.gwggggG.', 'gwgggggGG', 'gwyyyyyGG', 'ggggggGGG', '.gggggGG.', '..gggGG..',
             '...gGG...', '..ggGGG..'],
    'libros': ['..rrrrrrrrr..', '..rcccccccR..', '..RRRRRRRRR..', '.tttttttttt..', '.tcccccccTT..', '.TTTTTTTTTT..',
               'pppppppppppp.', 'pccccccccccP.', 'PPPPPPPPPPPP.'],
}
# Tres copas y tres banderines, cambiando las letras de color.
SPRITES['copa_plata'] = [r.replace('y', 'g').replace('Y', 'G') for r in SPRITES['copa']]
SPRITES['copa_bronce'] = [r.replace('y', 'o').replace('Y', 'b') for r in SPRITES['copa']]
for _name, _a, _b in (('rojo', 'r', 'R'), ('azul', 't', 'T'), ('verde', 'n', 'N')):
    SPRITES['banderin_' + _name] = [r.replace('1', _a).replace('2', _b) for r in (
        'y.......', 'b1111111', 'b1111112', 'b11yy12.', 'b11yy12.', 'b1111112', 'b2222222', 'b.......', 'b.......',
        'b.......', 'b.......', 'BB......')]
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}

# Lo que hay sobre el mármol: (pieza, x del centro). En las listas, los botones van en x 88 y x 160.
SHELF = {
    'evolutions': (('huevo', 16), ('capullo', 38), ('mariposa', 62), ('mariposa', 112), ('huevo', 138)),
    'specializations': (('espadas', 18), ('yelmo', 42), ('peto', 65), ('espadas', 112), ('yelmo', 137)),
    'prestiges': (('laurel', 18), ('estrella', 41), ('medalla', 63), ('laurel', 112), ('medalla', 136)),
    'affinities': (),
    'jobs': (('yunque', 18), ('pico', 42), ('lingotes', 65), ('yunque', 112), ('azada', 137)),
    'secrets': (('vela', 13), ('cofre', 30), ('llave', 50), ('vela', 68), ('ojo', 112), ('vela', 137)),
    'factions': (('banderin_rojo', 14), ('castillo', 34), ('banderin_azul', 57), ('banderin_verde', 70),
                 ('castillo', 114), ('banderin_rojo', 138)),
    'achievements': (('copa', 18), ('copa_plata', 40), ('copa_bronce', 62), ('copa', 112), ('copa_plata', 136)),
    'titles': (('corona', 19), ('pluma', 41), ('pergamino', 62), ('corona', 113), ('pluma', 137)),
    'legacies': (('arena', 18), ('urna', 40), ('libros', 63), ('urna', 111), ('arena', 136)),
    # Y en el de los editores, donde no estorba al emblema.
    'evolution': (('huevo', 20), ('mariposa', 88)),
    'specialization': (('espadas', 18), ('peto', 78)),
    'prestige': (('laurel', 18), ('medalla', 42), ('estrella', 65), ('medalla', 88)),
    'affinity': (('vela', 14), ('libros', 35), ('frasco', 58), ('vela', 80)),
    'job': (('lingotes', 20), ('receta', 45), ('lingotes', 72)),
    'secret': (('vela', 14), ('cofre', 34), ('llave', 58), ('vela', 80)),
    'faction': (('castillo', 20), ('banderin_verde', 42), ('banderin_rojo', 56)),
    'achievement': (('medalla', 18), ('laurel', 40), ('medalla', 138)),
    'title': (('pluma', 18), ('pergamino', 40), ('libros', 66)),
    'legacy': (('libros', 58), ('urna', 82), ('libros', 106)),
}


def firmament(m, mj, tools, effects):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width, pal = m.INK, m.WHITE, m.mix, m.W, tools.PALETTE
    night, marble, gold = (34, 40, 84), (198, 206, 226), (226, 180, 86)
    trim, trim_light, trim_dark = (208, 160, 70), (250, 220, 140), (136, 94, 40)  # adornos: MenuArtTest mira `gold`
    glow = (190, 214, 255)
    rows_by_name = {**tools.SPRITES, **effects.SPRITES, **SPRITES}
    icons = {name: tools.sprite(rows) for name, rows in rows_by_name.items()}

    class Firmamento(mj.Family):
        name = 'firmamento'
        base, light, dark, edge = night, (86, 98, 164), (18, 20, 46), (12, 12, 28)
        slot_fill, slot_shadow, slot_light = (24, 28, 60), (12, 14, 34), (98, 112, 178)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = marble, (12, 12, 28), gold
        tile_face, tile_rim = (26, 26, 52), gold
        menu = ''
        ground = 0  # donde empieza el mármol

        def fill(self, d, x0, y0, x1, y1):
            """Cielo en franjas, más claro hacia abajo, con estrellas sueltas."""
            for y in range(y0, y1 + 1):
                t = int((y - y0) / max(1, y1 - y0) * 6) / 6
                d.line([(x0, y), (x1, y)], fill=mix((26, 30, 68), (58, 58, 118), t))
            for k in range((x1 - x0) * (y1 - y0) // 150):
                x, y = x0 + (k * 67 + 13) % (x1 - x0), y0 + (k * 41 + k * k * 7 + 5) % (y1 - y0)
                d.point((x, y), fill=glow if k % 3 else mix(night, glow, 0.5))

        def pill(self, d, x1):
            face = (22, 22, 46)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=pal['t'])

        # ---- cielo

        def star(self, d, x, y, r=2, color=(255, 244, 200)):
            d.line([(x - r, y), (x + r, y)], fill=mix(night, color, 0.6))
            d.line([(x, y - r), (x, y + r)], fill=mix(night, color, 0.6))
            d.point([(x, y), (x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], fill=color)

        def constellation(self, d, points, color=(120, 140, 210)):
            d.line(points, fill=color)
            for k, (x, y) in enumerate(points):
                self.star(d, x, y, 2 + (k % 3 == 0))

        def banner(self, d, y0, y1):
            """Constelaciones y una luna sobre las casillas de arriba."""
            self.constellation(d, [(12, y0 + 11), (24, y0 + 4), (37, y0 + 9), (50, y0 + 3), (63, y0 + 8)])
            if self.menu in ('prestige', 'affinity', 'job', 'secret', 'evolution', 'specialization'):
                self.constellation(d, [(78, y0 + 4), (90, y0 + 11), (104, y0 + 5)])
            if self.menu in ('evolution', 'specialization'):
                self.constellation(d, [(118, y0 + 9), (131, y0 + 3), (143, y0 + 10)])
                self.moon(d, 160, y0 + 8)

        def moon(self, d, x, y):
            d.ellipse([x - 6, y - 6, x + 6, y + 6], fill=(236, 232, 208), outline=ink)
            d.ellipse([x - 2, y - 6, x + 8, y + 4], fill=(30, 34, 76))
            d.point([(x - 4, y + 1), (x - 3, y + 3), (x - 4, y - 2)], fill=(190, 184, 160))

        # ---- mármol

        def floor(self, d, y0, y1):
            """Escalón de mármol con filo dorado."""
            d.rectangle([4, y0, width - 5, y1], fill=marble, outline=self.edge)
            d.line([(5, y0 + 1), (width - 6, y0 + 1)], fill=mix(marble, white, 0.8))
            for x in range(9, width - 6, 27):
                d.line([(x, y0 + 2), (x, y1 - 3)], fill=mix(marble, ink, 0.16))
                d.line([(x + 6, y0 + 5), (x + 11, y0 + 8), (x + 17, y0 + 7)], fill=mix(marble, ink, 0.1))
            d.line([(5, y1 - 2), (width - 6, y1 - 2)], fill=trim_light)
            d.line([(5, y1 - 1), (width - 6, y1 - 1)], fill=trim)

        def put(self, d, name, x, base):
            """Una pieza a píxel apoyada en `base`."""
            rows = rows_by_name[name]
            w = len(rows[0])
            d.line([(x - w // 2, base), (x + w // 2, base)], fill=mix(marble, ink, 0.4))
            icons[name](d, x, base - len(rows) + len(rows) // 2)

        def plinth(self, d, x, base, w, h=6):
            """Pedestal; devuelve dónde se apoya lo que lleva encima."""
            top = base - h
            d.rectangle([x - w, top, x + w, base - 1], fill=(170, 178, 204), outline=ink)
            d.line([(x - w + 1, top + 1), (x + w - 1, top + 1)], fill=white)
            d.rectangle([x - w + 3, top + 3, x + w - 3, base - 2], fill=(136, 144, 176))
            d.line([(x - 2, top + 4), (x + 2, top + 4)], fill=trim_light)
            return top

        def halo(self, d, x, y, r, color=glow, strength=0.34):
            """Luz en tres anillos, a píxel, detrás de un emblema."""
            px = d._image.load()
            for yy in range(max(17, y - r), min(self.ground, y + r + 1)):
                for xx in range(max(4, x - r), min(width - 5, x + r) + 1):
                    t = 1 - math.hypot(xx - x, yy - y) / r
                    if t > 0:
                        px[xx, yy] = (*mix(px[xx, yy][:3], color, strength * (1 + int(t * 3)) / 3), 255)

        def orb(self, d, x, y, r, color):
            """Esfera de un elemento, con brillo."""
            d.ellipse([x - r, y - r, x + r, y + r], fill=color, outline=ink)
            d.arc([x - r + 1, y - r + 1, x + r - 1, y + r - 1], 0, 100, fill=mix(color, ink, 0.4))
            d.point([(x - r // 2, y - r // 2), (x - r // 2 + 1, y - r // 2), (x - r // 2, y - r // 2 + 1)], fill=white)

        # ---- emblemas: x del centro y línea en la que se apoyan; alto hasta 48

        def evolution(self, d, x, base, n=0):
            """La crisálida, y lo que sale de ella."""
            if n == 0:
                self.halo(d, x, base - 16, 20, pal['n'], 0.3)
                d.line([(x - 15, base - 1), (x - 14, base - 25), (x - 3, base - 29), (x + 8, base - 28)], fill=ink, width=4)
                d.line([(x - 15, base - 1), (x - 14, base - 25), (x - 3, base - 29), (x + 8, base - 28)], fill=pal['b'],
                       width=2)
                d.line([(x + 2, base - 27), (x + 2, base - 25)], fill=pal['c'])
                d.polygon([(x + 2, base - 26), (x + 8, base - 20), (x + 9, base - 13), (x + 6, base - 7), (x + 2, base - 3),
                           (x - 2, base - 7), (x - 5, base - 13), (x - 4, base - 20)], fill=pal['n'], outline=ink)
                d.line([(x - 1, base - 21), (x - 2, base - 13)], fill=(214, 250, 206))
                for y in (20, 15, 10):
                    d.line([(x + 1, base - y), (x + 7, base - y + 2)], fill=pal['N'])
                return
            y = base - 15
            self.halo(d, x, y, 24, pal['p'], 0.4)
            for s in (-1, 1):
                d.polygon([(x + s, y - 2), (x + 7 * s, y - 14), (x + 18 * s, y - 15), (x + 21 * s, y - 8), (x + 15 * s, y),
                           (x + 4 * s, y + 2)], fill=pal['p'], outline=ink)
                d.polygon([(x + s, y + 2), (x + 12 * s, y + 2), (x + 15 * s, y + 8), (x + 9 * s, y + 14), (x + 4 * s, y + 9)],
                          fill=pal['P'], outline=ink)
                d.polygon([(x + 8 * s, y - 10), (x + 15 * s, y - 11), (x + 14 * s, y - 5), (x + 8 * s, y - 3)], fill=pal['t'])
                d.ellipse([x + 9 * s - 2, y + 5, x + 9 * s + 2, y + 9], fill=pal['y'])
                d.line([(x + s, y - 6), (x + 5 * s, y - 16)], fill=ink)
                d.point((x + 5 * s, y - 17), fill=pal['y'])
            d.rectangle([x - 1, y - 6, x + 1, y + 10], fill=pal['B'], outline=ink)

        def specialization(self, d, x, base, n=0):
            if n == 0:
                # Yelmo con penacho.
                top = self.plinth(d, x, base, 13, 5)
                self.halo(d, x, top - 11, 20, glow, 0.3)
                d.polygon([(x - 2, top - 19), (x + 4, top - 26), (x + 14, top - 25), (x + 18, top - 17), (x + 16, top - 7),
                           (x + 11, top - 16), (x + 4, top - 20)], fill=pal['r'], outline=ink)
                d.line([(x + 5, top - 24), (x + 12, top - 23), (x + 15, top - 17)], fill=(250, 130, 120))
                d.pieslice([x - 10, top - 23, x + 10, top - 3], 180, 360, fill=pal['g'], outline=ink)
                d.polygon([(x - 10, top - 13), (x + 10, top - 13), (x + 9, top - 5), (x + 5, top - 1), (x - 5, top - 1),
                           (x - 9, top - 5)], fill=pal['g'], outline=ink)
                d.polygon([(x + 3, top - 20), (x + 9, top - 14), (x + 8, top - 5), (x + 5, top - 2), (x + 3, top - 2)],
                          fill=pal['G'])
                d.rectangle([x - 8, top - 13, x + 8, top - 11], fill=ink)
                d.line([(x, top - 22), (x, top - 2)], fill=trim, width=2)
                for y in (8, 5):
                    d.point([(x - 6, top - y), (x - 4, top - y), (x + 4, top - y), (x + 6, top - y)], fill=ink)
                d.line([(x - 6, top - 19), (x - 8, top - 15)], fill=white)
                return
            # El árbol de talentos: nodos unidos, encendidos los de abajo.
            nodes = [(0, 4), (-16, 14), (0, 15), (16, 14), (-26, 24), (-9, 25), (9, 25), (26, 24)]
            self.halo(d, x, base - 14, 30, glow, 0.25)
            for a, b in ((0, 1), (0, 2), (0, 3), (1, 4), (1, 5), (2, 5), (2, 6), (3, 6), (3, 7)):
                pa, pb = [(x + nodes[i][0], base - nodes[i][1] - 1) for i in (a, b)]
                d.line([pa, pb], fill=ink, width=3)
                d.line([pa, pb], fill=trim_light if b < 4 else (120, 132, 180))
            for k, (nx, ny) in enumerate(nodes):
                color = pal['y'] if k == 0 else pal['otn'[(k - 1) % 3]] if k < 4 else (92, 100, 150)
                self.orb(d, x + nx, base - ny - 1, 4, color)

        def prestige(self, d, x, base, n=0):
            top = self.plinth(d, x, base, 15)
            cy = top - 18
            self.halo(d, x, cy, 25, pal['y'], 0.4)
            for s in (-1, 1):
                d.arc([x - 17, cy - 14, x + 17, cy + 17], 95 if s < 0 else -30, 210 if s < 0 else 85, fill=pal['N'], width=2)
                for a in range(100, 215, 16):
                    t = math.radians(a if s < 0 else 180 - a)
                    px, py = x + round(17 * math.cos(t)), cy + 2 + round(15 * math.sin(t))
                    d.ellipse([px - 2, py - 2, px + 2, py + 1], fill=pal['n'], outline=pal['N'])
            points = [(x + (14 if k % 2 == 0 else 6) * math.sin(k * math.pi / 5),
                       cy - (14 if k % 2 == 0 else 6) * math.cos(k * math.pi / 5)) for k in range(10)]
            d.polygon(points, fill=pal['y'], outline=ink)
            for k in range(0, 10, 2):  # facetas: media punta en sombra
                d.polygon([(x, cy), points[k], points[(k + 1) % 10]], fill=pal['Y'] if k in (2, 4) else (255, 232, 150))
            d.polygon(points, outline=ink)

        def affinity(self, d, x, base, n=0):
            """Los ocho elementos alrededor de su prisma."""
            top = self.plinth(d, x, base, 10, 5)
            cy = top - 21
            self.halo(d, x, cy, 25, glow, 0.35)
            d.ellipse([x - 14, cy - 16, x + 14, cy + 16], outline=trim)
            d.polygon([(x, cy - 9), (x + 6, cy), (x, cy + 9), (x - 6, cy)], fill=(226, 238, 255), outline=ink)
            d.polygon([(x, cy - 8), (x, cy + 8), (x + 5, cy)], fill=(160, 180, 226))
            for k, color in enumerate(ELEMENTS):
                a = k * math.pi / 4
                self.orb(d, x + round(14 * math.sin(a)), cy - round(16 * math.cos(a)), 3, color)

        def job(self, d, x, base, n=0):
            """Yunque con una pieza al rojo y el martillo encima."""
            self.halo(d, x, base - 24, 24, pal['o'], 0.45)
            d.rectangle([x - 12, base - 8, x + 12, base - 1], fill=pal['b'], outline=ink)
            for y in (6, 3):
                d.line([(x - 11, base - y), (x + 11, base - y)], fill=pal['B'])
            d.polygon([(x - 9, base - 9), (x - 5, base - 14), (x - 6, base - 17), (x + 6, base - 17), (x + 5, base - 14),
                       (x + 9, base - 9)], fill=pal['d'], outline=ink)
            d.polygon([(x - 20, base - 23), (x + 16, base - 23), (x + 16, base - 18), (x - 10, base - 17)], fill=pal['G'],
                      outline=ink)
            d.line([(x - 17, base - 22), (x + 15, base - 22)], fill=white)
            d.rectangle([x - 6, base - 26, x + 11, base - 24], fill=pal['o'], outline=pal['R'])
            d.line([(x - 4, base - 25), (x + 7, base - 25)], fill=(255, 236, 150))
            d.line([(x + 4, base - 31), (x + 20, base - 41)], fill=ink, width=5)
            d.line([(x + 4, base - 31), (x + 20, base - 41)], fill=pal['b'], width=3)
            d.polygon([(x - 7, base - 34), (x + 2, base - 40), (x + 8, base - 31), (x - 1, base - 26)], fill=pal['g'],
                      outline=ink)
            d.line([(x - 5, base - 34), (x + 2, base - 38)], fill=white)
            for sx, sy in ((-14, 30), (-18, 36), (-11, 38), (14, 29), (19, 27), (-20, 28)):
                d.point([(x + sx, base - sy), (x + sx + 1, base - sy)], fill=pal['y'])

        def secret(self, d, x, base, n=0):
            """Puerta entornada con luz dentro y un ojo en el dintel."""
            self.halo(d, x, base - 20, 26, pal['p'], 0.35)
            d.rectangle([x - 17, base - 32, x + 17, base - 1], fill=(122, 128, 158), outline=ink)
            d.pieslice([x - 17, base - 47, x + 17, base - 17], 180, 360, fill=(122, 128, 158), outline=ink)
            for y in range(28, 2, -7):
                d.line([(x - 16, base - y), (x - 13, base - y)], fill=(84, 88, 118))
                d.line([(x + 13, base - y), (x + 16, base - y)], fill=(84, 88, 118))
            d.rectangle([x - 12, base - 30, x + 12, base - 1], fill=(250, 238, 170), outline=ink)
            d.polygon([(x - 11, base - 29), (x + 5, base - 26), (x + 5, base - 1), (x - 11, base - 1)], fill=pal['P'],
                      outline=ink)
            d.line([(x - 9, base - 24), (x + 2, base - 22), (x + 2, base - 5), (x - 9, base - 4), (x - 9, base - 24)],
                   fill=pal['p'])
            d.rectangle([x + 1, base - 15, x + 3, base - 12], fill=trim_light, outline=ink)
            d.line([(x + 8, base - 27), (x + 8, base - 2)], fill=white)
            d.polygon([(x - 9, base - 37), (x, base - 42), (x + 9, base - 37), (x, base - 32)], fill=white, outline=ink)
            d.ellipse([x - 3, base - 40, x + 3, base - 34], fill=pal['t'], outline=ink)
            d.point((x, base - 37), fill=ink)

        def faction(self, d, x, base, n=0):
            """Dos estandartes enfrentados, cada uno con su escudo."""
            color, shade = ((214, 62, 62), pal['R']) if n == 0 else ((70, 132, 222), (36, 72, 146))
            self.halo(d, x, base - 24, 22, color, 0.3)
            d.rectangle([x - 1, base - 47, x + 1, base - 1], fill=pal['b'], outline=ink)
            d.rectangle([x - 5, base - 3, x + 5, base - 1], fill=pal['B'], outline=ink)
            d.rectangle([x - 15, base - 43, x + 15, base - 41], fill=trim, outline=ink)
            d.polygon([(x - 13, base - 40), (x + 13, base - 40), (x + 13, base - 13), (x + 7, base - 8), (x, base - 13),
                       (x - 7, base - 8), (x - 13, base - 13)], fill=color, outline=ink)
            d.line([(x + 11, base - 39), (x + 11, base - 13)], fill=shade, width=2)
            d.line([(x - 11, base - 39), (x - 11, base - 14)], fill=mix(color, white, 0.35))
            d.polygon([(x - 7, base - 35), (x + 7, base - 35), (x + 7, base - 25), (x, base - 18), (x - 7, base - 25)],
                      fill=pal['c'], outline=ink)
            if n == 0:
                d.polygon([(x - 4, base - 28), (x - 4, base - 33), (x - 2, base - 30), (x, base - 34), (x + 2, base - 30),
                           (x + 4, base - 33), (x + 4, base - 28)], fill=trim)
                d.line([(x - 4, base - 26), (x + 4, base - 26)], fill=trim_dark)
            else:
                d.polygon([(x, base - 34), (x + 4, base - 28), (x, base - 21), (x - 4, base - 28)], fill=pal['p'])
                d.line([(x, base - 33), (x - 3, base - 28)], fill=white)

        def achievement(self, d, x, base, n=0):
            """Podio con la copa en lo alto."""
            for dx, h, w, digit in ((-20, 9, 10, 2), (20, 6, 10, 3), (0, 14, 10, 1)):
                d.rectangle([x + dx - w, base - h, x + dx + w, base - 1], fill=(170, 178, 204), outline=ink)
                d.line([(x + dx - w + 1, base - h + 1), (x + dx + w - 1, base - h + 1)], fill=white)
                for k in range(digit):
                    d.line([(x + dx - digit + 1 + k * 2, base - h + 3), (x + dx - digit + 1 + k * 2, base - h + 4)],
                           fill=trim_dark)
            icons['copa_plata'](d, x - 21, base - 16)
            icons['copa_bronce'](d, x + 21, base - 13)
            y = base - 14
            self.halo(d, x, y - 16, 18, pal['y'], 0.45)
            for s in (-1, 1):
                d.ellipse([x + 9 * s - 5, y - 27, x + 9 * s + 5, y - 15], outline=ink, width=3)
                d.ellipse([x + 9 * s - 4, y - 26, x + 9 * s + 4, y - 16], outline=pal['Y'])
            d.rectangle([x - 6, y - 4, x + 6, y - 1], fill=pal['b'], outline=ink)
            d.rectangle([x - 1, y - 10, x + 1, y - 4], fill=pal['Y'], outline=ink)
            d.pieslice([x - 10, y - 43, x + 10, y - 8], 0, 180, fill=pal['y'], outline=ink)
            d.pieslice([x - 1, y - 41, x + 9, y - 10], 0, 90, fill=pal['Y'])
            d.rectangle([x - 11, y - 28, x + 11, y - 25], fill=(255, 232, 150), outline=ink)
            d.line([(x - 6, y - 23), (x - 5, y - 16)], fill=white)

        def title(self, d, x, base, n=0):
            """Corona sobre su cojín, con una cinta debajo."""
            top = self.plinth(d, x, base, 22, 7)
            self.halo(d, x, top - 18, 28, pal['y'], 0.35)
            d.rounded_rectangle([x - 20, top - 9, x + 20, top - 1], 4, fill=pal['r'], outline=ink)
            d.line([(x - 16, top - 7), (x + 16, top - 7)], fill=(250, 130, 120))
            for s in (-1, 1):
                d.rectangle([x + 21 * s - 1, top - 4, x + 21 * s + 1, top], fill=trim_light, outline=ink)
            y = top - 9
            d.polygon([(x - 15, y - 1), (x - 18, y - 19), (x - 9, y - 11), (x, y - 25), (x + 9, y - 11), (x + 18, y - 19),
                       (x + 15, y - 1)], fill=pal['y'], outline=ink)
            d.polygon([(x + 2, y - 7), (x + 9, y - 10), (x + 16, y - 16), (x + 14, y - 7)], fill=pal['Y'])
            d.rectangle([x - 15, y - 6, x + 15, y - 1], fill=pal['Y'], outline=ink)
            for k, color in enumerate('rtntr'):
                d.rectangle([x - 12 + k * 6, y - 5, x - 11 + k * 6, y - 3], fill=pal[color])
            for px, py, color in ((-18, 20, 'r'), (0, 27, 't'), (18, 20, 'r')):
                self.orb(d, x + px, y - py, 2, pal[color])
            d.line([(x - 13, y - 9), (x - 14, y - 13)], fill=white)

        def legacy(self, d, x, base, n=0):
            if n == 0:
                # Reloj de arena: lo que se gana en una vida pasa a la siguiente.
                self.halo(d, x, base - 20, 20, pal['y'], 0.35)
                for y in (base - 38, base - 4):
                    d.rectangle([x - 13, y, x + 13, y + 3], fill=trim, outline=ink)
                    d.line([(x - 12, y + 1), (x + 12, y + 1)], fill=trim_light)
                for s in (-1, 1):
                    d.line([(x + 11 * s, base - 34), (x + 11 * s, base - 5)], fill=ink, width=3)
                    d.line([(x + 11 * s, base - 34), (x + 11 * s, base - 5)], fill=trim)
                d.polygon([(x - 8, base - 34), (x + 8, base - 34), (x + 7, base - 27), (x + 1, base - 20), (x + 7, base - 12),
                           (x + 8, base - 5), (x - 8, base - 5), (x - 7, base - 12), (x - 1, base - 20), (x - 7, base - 27)],
                          fill=(196, 220, 240), outline=ink)
                d.polygon([(x - 6, base - 28), (x + 6, base - 28), (x, base - 21)], fill=pal['y'])
                d.line([(x, base - 21), (x, base - 11)], fill=pal['y'])
                d.polygon([(x, base - 13), (x + 6, base - 6), (x - 6, base - 6)], fill=pal['Y'])
                d.line([(x - 6, base - 33), (x - 5, base - 28)], fill=white)
                return
            # Busto de un antepasado.
            top = self.plinth(d, x, base - 13, 11, 8)
            stone, shade = (214, 220, 236), (150, 158, 190)
            d.polygon([(x - 10, top - 1), (x - 8, top - 6), (x - 3, top - 8), (x + 3, top - 8), (x + 8, top - 6),
                       (x + 10, top - 1)], fill=stone, outline=ink)
            d.ellipse([x - 5, top - 21, x + 5, top - 8], fill=stone, outline=ink)
            d.polygon([(x - 4, top - 11), (x + 4, top - 11), (x, top - 5)], fill=shade)
            d.line([(x + 3, top - 18), (x + 3, top - 12)], fill=shade)
            d.point([(x - 2, top - 15), (x + 2, top - 15)], fill=ink)
            d.line([(x - 5, top - 18), (x + 5, top - 18)], fill=pal['n'])
            d.point([(x - 5, top - 19), (x - 2, top - 19), (x + 2, top - 19), (x + 5, top - 19)], fill=pal['N'])

        # ---- montaje

        def finish(self, d, rows, content, icons_here, sockets):
            last = 17 + (rows - 1) * 18
            base = last + 15
            self.ground = last
            self.floor(d, last, last + 17)
            for name, x in SHELF[self.menu]:
                self.put(d, name, x, base)
            if self.menu == 'affinities':
                for k, x in enumerate((13, 27, 41, 55, 69, 107, 123, 139)):
                    d.rectangle([x - 3, base - 3, x + 3, base - 1], fill=trim, outline=ink)
                    self.orb(d, x, base - 8, 4, ELEMENTS[k])
            for n, x in enumerate(EMBLEM_X.get(self.menu, ())):
                getattr(self, self.menu)(d, x, base, n)
            # El mármol y los emblemas pueden pisar una placa: se vuelven a dibujar encima.
            for i, kind in icons_here.items():
                cx, cy = m.center(i)
                self.tile(d, cx, cy, mj.ICON_COLORS.get(kind) or self.accent)
                mj.ICONS[kind](d, cx, cy)

        def frame_border(self, d, h):
            """Marco dorado con una estrella en cada esquina."""
            w = width - 1
            for box in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
                d.rectangle(box, fill=trim, outline=ink)
            for a, b, c, e in ((1, 1, w - 1, 1), (1, h - 3, w - 1, h - 3), (1, 1, 1, h - 2), (w - 2, 1, w - 2, h - 2)):
                d.line([(a, b), (c, e)], fill=trim_light)
            for a, b, c, e in ((2, 2, w - 2, 2), (1, h - 2, w - 1, h - 2), (2, 2, 2, h - 3), (w - 1, 1, w - 1, h - 2)):
                d.line([(a, b), (c, e)], fill=trim_dark)
            for x, y in ((3, 3), (w - 3, 3), (3, h - 4), (w - 3, h - 4)):
                d.polygon([(x - 3, y), (x, y - 3), (x + 3, y), (x, y + 3)], fill=(60, 72, 140), outline=ink)
                d.point([(x, y), (x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], fill=(255, 244, 200))
            for x in (w // 2, w // 2 + 1):
                for y in (1, h - 3):
                    d.point([(x - 2, y), (x + 2, y), (x, y), (x, y + 1)], fill=pal['t'])

    ELEMENTS = (pal['o'], pal['y'], (246, 246, 224), pal['n'], (74, 128, 232), (170, 232, 246), (92, 60, 140),
                (132, 190, 60))
    mj.FAMILIES['firmamento'] = Firmamento()
    mj.ICONS.update(icons)
    return mj.FAMILIES['firmamento']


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
    family = firmament(m, mj, tools, effects)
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
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'ascension' / 'arte' / 'menus.png')
