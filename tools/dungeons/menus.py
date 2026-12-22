"""Fondos dibujados de los menús de RPGRoll-Dungeons, dentro del pack del jar (namespace rpgroll_dungeons).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Traders, con
una familia propia, «mazmorra»: sillares con musgo a la luz de las antorchas, herrajes de hierro y placas de bronce. La
placa del título es oscura porque los títulos de Dungeons van en dorado. `menus.pack: auto` los usa en cualquier
servidor con SackResourcePack.

Formato: una fuente por menú (font/menus/<id>.json) con el glifo U+E000 y dos espacios (U+F801 lleva el dibujo al borde
del menú, U+F802 devuelve el cursor al título), el ítem invisible items/menus/invisible.json para el relleno y los
botones pintados, y las flechas de página (previous, next), que no siempre salen.

Por menú: contenido (huecos; el ítem real va encima), iconos (placa con su dibujo; en Java el ítem pasa a «invisible» con
DungeonsMenus.button y conserva nombre y lore) y huecos (placa sin icono; el ítem se ve porque cambia). Las casillas son
las constantes *_SLOT de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I tools/dungeons/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import json
import sys
from pathlib import Path

NS = 'rpgroll_dungeons'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'dungeons' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

LIST = list(range(36))

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'browser': ('mazmorra', 6, list(range(44)), {48: 'buscar', 50: 'limpiar'}, [49]),
    'entry': ('mazmorra', 3, list(range(10, 17)), {}, [4]),
    'structures': ('mazmorra', 6, LIST, {49: 'cerrar'}, []),
    'paste': ('mazmorra', 3, [], {11: 'girar', 13: 'espejo', 15: 'si', 22: 'volver'}, [4]),
    'hub': ('mazmorra', 5, [], {10: 'etiqueta', 11: 'mapa', 12: 'puerta', 13: 'calavera', 14: 'cofre', 15: 'palanca',
                                16: 'estandarte', 39: 'si', 41: 'cerrar'}, [4]),
    'info': ('mazmorra', 4, list(range(20, 26)),
             {9: 'etiqueta', 10: 'carpeta', 11: 'cuadro', 12: 'libro', 13: 'frasco', 14: 'uno', 15: 'varios', 16: 'reloj',
              17: 'arena', 26: 'mas', 31: 'volver'}, [18]),
    'difficulties': ('mazmorra', 3, list(range(18)), {22: 'mas', 26: 'volver'}, []),
    'difficulty': ('mazmorra', 4, [], {9: 'etiqueta', 10: 'corazon', 11: 'espada', 12: 'monedas', 31: 'volver'},
                   list(range(18, 23))),
    'rooms': ('mazmorra', 5, LIST, {40: 'mas', 42: 'subir', 43: 'bajar', 44: 'volver'}, []),
    'room': ('mazmorra', 4, [], {10: 'etiqueta', 11: 'engranaje', 12: 'pisada', 13: 'jefe', 19: 'diana', 20: 'jaula',
                                 21: 'rayo', 31: 'volver'}, []),
    'triggers': ('mazmorra', 3, list(range(12)), {26: 'volver'}, []),
    'checkpoints': ('mazmorra', 3, [], {9: 'estandarte', 11: 'reintento', 12: 'reloj', 14: 'corazon', 15: 'arena',
                                        16: 'totem', 22: 'volver'}, [10]),
    'loot': ('mazmorra', 5, LIST, {40: 'mas', 44: 'volver'}, []),
    'waves': ('mazmorra', 5, LIST, {40: 'mas', 44: 'volver'}, []),
    'objectives': ('mazmorra', 5, LIST, {40: 'mas', 44: 'volver'}, []),
    'actions': ('mazmorra', 5, LIST, {40: 'mas', 44: 'volver'}, []),
    'region': ('mazmorra', 3, [], {10: 'esquina_roja', 12: 'esquina_azul', 14: 'faro', 22: 'volver'}, []),
}

# Emblema de los menús de lista, que comparten casillas: dice de qué es la lista sin leer el título.
EMBLEMS = {'loot': 'cofre', 'waves': 'jaula', 'objectives': 'diana', 'actions': 'rayo', 'rooms': 'puerta',
           'structures': 'torre', 'triggers': 'palanca', 'difficulties': 'calavera'}

PALETTE = {
    'w': (244, 244, 240), 'g': (190, 194, 202), 'G': (128, 132, 142), 'd': (78, 80, 90), 'k': (24, 22, 30),
    'y': (250, 208, 96), 'Y': (190, 134, 48), 'o': (244, 142, 50), 'r': (222, 68, 60), 'R': (142, 34, 42),
    'b': (156, 102, 58), 'B': (100, 64, 38), 'c': (240, 226, 190), 'C': (198, 172, 126), 'n': (112, 208, 100),
    'N': (58, 130, 64), 't': (100, 220, 228), 'T': (38, 130, 148), 'p': (182, 118, 240), 'P': (106, 60, 168),
}

# Iconos a píxel. El contorno de tinta lo pone sprite().
SPRITES = {
    'etiqueta': ['.....Y.......', '....Y.Y......', '....Y.Y......', '...ccccc.....', '..ccckccc....', '..cckYkcc....',
                 '..ccckccc....', '..ccccccc....', '..cBBBBBc....', '..ccccccc....', '..cBBBBcc....', '..CCCCCCC....'],
    'mapa': ['cc...cccc..cc', 'cccccccccCccc', 'cnncccCcccccc', 'cnnnccCcrcrcc', 'ccnnccCccrccc', 'ccccBcCcrcrcc',
             'cttccBCcccccc', 'ctttccCBccncc', 'ccttccCcBnnnc', 'ccccccCccnncc', 'cc..ccCCCc.cc'],
    'puerta': ['...ggggggg...', '..gbBbbbBbg..', '.gbbBbbbBbbg.', '.gbbBbbbBbbg.', '.gGGGGGGGGGg.', '.gbbBbbbBbbg.',
               '.gbbBbbbBybg.', '.gbbBbbbByYg.', '.gbbBbbbBbbg.', '.gGGGGGGGGGg.', '.gbbBbbbBbbg.', '.gbbBbbbBbbg.'],
    'calavera': ['...wwwwwww...', '..wwwwwwwww..', '.wwwwwwwwwwg.', '.wwwwwwwwwwg.', '.wkkkwwkkkwg.', '.wkrkwwkrkwg.',
                 '.wkkkwwkkkwg.', '.wwwwkkwwwwg.', '..wwwwwwwwg..', '...wkwkwkg...', '...wkwkwkg...', '....ggggg....'],
    'cofre': ['..bbbbbbbbb..', '.bbbbbbbbbbb.', '.byYbbbbbyYb.', '.byYbbbbbyYb.', '.BBBBBBBBBBB.', '.kkkkyyykkkk.',
              '.bbbbyYybbbb.', '.byYbyyybyYb.', '.byYbbbbbyYb.', '.byYbbbbbyYb.', '.BBBBBBBBBBB.'],
    'palanca': ['.........rr..', '........rrR..', '........bR...', '.......bB....', '......bB.....', '.....bB......',
                '....bB.......', '..gggggggg...', '.gGGGGGGGGg..', '.gGdGGGGdGg..', '.GGGGGGGGGG..'],
    'estandarte': ['.y...........', '.Yrrrrrrrr...', '.Yrrrrrrrrr..', '.Yrryrryrrr..', '.Yrrryyrrr...', '.Yrryrryrr...',
                   '.Yrrrrrrrrr..', '.YRRRRRRRRR..', '.Y...........', '.Y...........', '.Y...........', 'gGGg.........'],
    'carpeta': ['.BBBBBBBBBBB.', '.BrrBtBnnByB.', '.BrrBtBnnByB.', '.BrRBTBnNByB.', '.BBBBBBBBBBB.', '.BybBppBcBrB.',
                '.BybBppBcBrB.', '.BYBBPPBCBRB.', '.BBBBBBBBBBB.', '.B.........B.'],
    'cuadro': ['bbbbbbbbbbbbb', 'bBBBBBBBBBBBb', 'bBtttttttyyBb', 'bBtttttttyyBb', 'bBttwttttttBb', 'bBtwwwttnttBb',
               'bBwggwwnnntBb', 'bBggGgnnnnnBb', 'bBNNNNNNNNNBb', 'bBBBBBBBBBBBb', 'bbbbbbbbbbbbb'],
    'libro': ['..RRRRRRRRR..', '.RrrrrrrrrrR.', '.RryyyyyyyrR.', '.RryrrrrryrR.', '.RryrryrryrR.', '.RryryyyryrR.',
              '.RryrryrryrR.', '.RryyyyyyyrR.', '.RrrrrrrrrrR.', '.RccccccccccR', '.RCCCCCCCCCCR', '..RRRRRRRRRR.'],
    'frasco': ['.....bbb.....', '.....gwg.....', '.....gwg.....', '....gwwwg....', '...gwnnnng...', '..gwnnnnnng..',
               '..gnnwnnnng..', '..gnnnnnnng..', '..gNnnwnnNg..', '...gNNNNNg...', '....ggggg....'],
    'uno': ['....ccccc....', '....BBBBB....', '....cckck....', '....ccccc....', '....ttttt....', '...ttttttt...',
            '..ctttttttc..', '..cttttttTc..', '....tttTT....', '....PP.PP....', '....PP.PP....', '....dd.dd....'],
    'varios': ['..BBB...BBB..', '..ccc...ccc..', '..ccBBBBBcc..', '.nnnBBBBBrrr.', '.nnncckckrrr.', '.nnncccccrrr.',
               '.nNnttttttrR.', '.nNtttttttrR.', '..Ntttttttr..', '..Pctttttcd..', '..PPPP.PPPd..', '..ddPP.PPdd..',
               '....dd.dd....'],
    'reloj': ['....YYYYY....', '..YYcccccYY..', '..YccckcccY..', '.YcccckccccY.', '.YcccckccccY.', '.YcccckkkccY.',
              '.YcccccccccY.', '.YcccccccccY.', '..YcccccccY..', '..YYcccccYY..', '....YYYYY....'],
    'arena': ['.YYYYYYYYYYY.', '..gwwwwwwwg..', '..gyyyyyyyg..', '...gyyyyyg...', '....gyyyg....', '.....gyg.....',
              '....gwywg....', '...gwwywwg...', '..gwwyyywwg..', '..gyyyyyyyg..', '.YYYYYYYYYYY.'],
    'mas': ['....nnnnn....', '....nwwnn....', '....nwnnn....', '....nwnnn....', 'nnnnnwnnnnnnn', 'nwwwwwnnnnnnn',
            'nwnnnnnnnnnnN', 'nnnnnnnnnnnnN', 'nNNNNnnnNNNNN', '....nnnnN....', '....nnnnN....', '....nnnnN....',
            '....NNNNN....'],
    'corazon': ['..rrr...rrr..', '.rrrrr.rrrrr.', 'rrwwrrrrrrrrR', 'rrwrrrrrrrrrR', 'rrrrrrrrrrrrR', '.rrrrrrrrrrR.',
                '..rrrrrrrrR..', '...rrrrrrR...', '....rrrrR....', '.....rrR.....', '......R......'],
    'espada': ['..........www', '.........wgwG', '........wgwG.', '.......wgwG..', '......wgwG...', '.....wgwG....',
               '.Y..wgwG.....', '.yYwgwG......', '..yYwG.......', '..byYY.......', '.bB.yYY......', 'bB...........',
               'yy...........'],
    'monedas': ['.......yyy...', '......yyyyY..', '......YyyYY..', '......yYYYY..', '..yyy.YyyYY..', '.yyyyYyYYYY..',
                '.YyyYYYyyYY..', '.yYYYYyYYYY..', '.YyyYYYyyYY..', '..YYY..YYY...'],
    'subir': ['......w......', '.....www.....', '....wwwww....', '...wwwwwww...', '..wwwwwwwww..', '.....wwg.....',
              '.....wwg.....', '.....wwg.....', '.....wwg.....', '.....ggg.....'],
    'bajar': ['.....www.....', '.....wwg.....', '.....wwg.....', '.....wwg.....', '.....wwg.....', '..wwwwwwwwg..',
              '...wwwwwwg...', '....wwwwg....', '.....wwg.....', '......g......'],
    'engranaje': ['.....ggg.....', '.gg..gGg..gg.', '.gggggGggggg.', '..gGGGGGGGg..', '..gGG...GGg..', 'gggG.....Gggg',
                  'gGGG.....GGGg', 'gggG.....Gggg', '..gGG...GGg..', '..gGGGGGGGg..', '.gggggGggggg.', '.gg..gGg..gg.',
                  '.....ggg.....'],
    'pisada': ['....rrrrr....', '...rrwwrrr...', '..rrwkkwrrr..', '..rrwkkwrrR..', '..rrrwwrrrR..', '...rrrrrrR...',
               '....rrrrR....', '.....rrR.....', '......R......', '..GG..R..GG..', '.GG...R...GG.', '..GGGGGGGGG..'],
    'jefe': ['.y...yyy...y.', '.yy.yyyyy.yy.', '.yyyyryryyyy.', '.YYYYYYYYYYY.', '.wwwwwwwwwwg.', '.wkkkwwkkkwg.',
             '.wkpkwwkpkwg.', '.wkkkwwkkkwg.', '.wwwwkkwwwwg.', '..wwwwwwwwg..', '...wkwkwkg...', '...gkgkgkg...'],
    'diana': ['....rrrrr....', '..rrwwwwwrr..', '.rwwwwwwwwwr.', '.rwwrrrrrwwr.', 'rwwrrwwwrrwwr', 'rwwrwwrwwrwwr',
              'rwwrwrrrwrwwr', 'rwwrwwrwwrwwr', 'rwwrrwwwrrwwr', '.rwwrrrrrwwr.', '.rwwwwwwwwwr.', '..rrwwwwwrr..',
              '....rrrrr....'],
    'jaula': ['TTTTTTTTTTTTT', 'TtkkTkkkTkktT', 'TkkkTkkkTkkkT', 'TkkkTkokTkkkT', 'TTTTTTTTTTTTT', 'TkkoTooyTokkT',
              'TkkoToyyTokkT', 'TkkkToyoTkkkT', 'TTTTTTTTTTTTT', 'TkkkTkokTkkkT', 'TkkkTkkkTkkkT', 'TtkkTkkkTkktT',
              'TTTTTTTTTTTTT'],
    'rayo': ['......yyyyy..', '.....yyyyY...', '....yyyyY....', '...yyyyY.....', '..yyyyyyyyy..', '..YYyyyyyY...',
             '....yyyyY....', '....yyyY.....', '...yyyY......', '...yyY.......', '..yyY........', '..yY.........'],
    'reintento': ['.....ttttt...', '...tttttttt..', '..ttt....ttt.', '.ttt......tt.', '.tt..........', '.tt.....ttttt',
                  '.tt......tttT', '.ttt.....tTT.', '..ttt...tttT.', '...ttttttTT..', '....TTTTT....'],
    'totem': ['....yyyyy....', '...yyyyyyy...', '...ynnynnY...', '...yynynyY...', '...yyyYyyY...', '.yyyyyyyyyyY.',
              '.yYyynnnyyYY.', '....yyyyY....', '....yYyYY....', '....yyyyY....', '.....yyY.....', '.....YYY.....'],
    'espejo': ['......w......', '......w......', '..tt..w..TT..', '.ttt..w..TTT.', 'tttt.....TTTT', '.ttt..w..TTT.',
               '..tt..w..TT..', '......w......', '......w......', '.............', '......w......', '......w......'],
    'limpiar': ['...gggg......', '..gttttg.....', '.gtwtttt.....', '.gtttttrr..rr', '.gttttt.rrrr.', '..gtttt..rr..',
                '...gggg.rrrr.', '....bb.rr..rr', '...bb........', '..bb.........', '.bb..........'],
    'faro': ['.....www.....', '.....wtw.....', '......t......', '......t......', '..ggggggggg..', '..gttttttTg..',
             '..gtwttttTg..', '..gttwwwtTg..', '..gttwwwtTg..', '..gttttttTg..', '..gPPPPPPPg..', '..ggggggggg..'],
    'torre': ['.g.gg.gg.gg..', '.ggggggggGG..', '..gggggggG...', '..ggkkgggG...', '..ggkkgggG...', '..gGgggGgG...',
              '..gggggggG...', '..gggGggGG...', '..ggBBBggG...', '..ggBbBggG...', '.gggBbBgGGG..', '.gggBbBgGGG..'],
}


def corner(color, shade):
    """Dos esquinas de una región a píxel: la que se marca, en color, y el resto en gris."""
    rows = [['.'] * 13 for _ in range(13)]
    for i in range(13):
        if i % 2 == 0:
            for r, c in ((0, i), (12, i), (i, 0), (i, 12)):
                rows[r][c] = 'G'
    for i in range(6):
        for t in range(3):
            if color == 'r':
                rows[t][i] = rows[i][t] = shade if t == 2 else color
            else:
                rows[12 - t][12 - i] = rows[12 - i][12 - t] = shade if t == 2 else color
    return [''.join(r) for r in rows]


SPRITES['esquina_roja'] = corner('r', 'R')
SPRITES['esquina_azul'] = corner('t', 'T')


def sprite(rows, ink=PALETTE['k']):
    """Dibuja un icono centrado en (cx, cy), con contorno de tinta."""
    width = len(rows[0])
    assert all(len(r) == width for r in rows), rows
    solid = {(c, r): ch for r, line in enumerate(rows) for c, ch in enumerate(line) if ch != '.'}

    def draw(d, cx, cy):
        x0, y0 = cx - width // 2, cy - len(rows) // 2
        for c, r in solid:
            for dc, dr in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if (c + dc, r + dr) not in solid:
                    d.point((x0 + c + dc, y0 + r + dr), fill=ink)
        for (c, r), ch in solid.items():
            d.point((x0 + c, y0 + r), fill=PALETTE[ch])
    return draw


def dungeon(m, mj):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    bronze, iron, iron_dark = (206, 142, 66), (142, 148, 158), (72, 76, 86)
    moss, moss_dark, flame = (92, 132, 70), (62, 94, 54), (255, 172, 72)
    joint = (42, 44, 52)
    icons_by_name = {name: sprite(rows) for name, rows in SPRITES.items()}

    class Mazmorra(mj.Family):
        name = 'mazmorra'
        base, light, dark, edge = (84, 87, 96), (124, 128, 138), (52, 54, 62), (18, 18, 24)
        slot_fill, slot_shadow, slot_light = (40, 41, 49), (20, 20, 26), (118, 122, 132)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = (176, 178, 184), (18, 18, 24), bronze
        tile_face, tile_rim = (36, 32, 36), bronze
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            # Sillares a soga con luz arriba, sombra abajo, grietas y musgo en las juntas.
            d.rectangle([x0, y0, x1, y1], fill=joint)
            tones = [self.base, (78, 81, 90), (90, 93, 102), (81, 84, 92)]
            for k, y in enumerate(range(y0, y1 + 1, 9)):
                yb = min(y + 7, y1)
                for n, x in enumerate(range(x0 - (k % 2) * 9, x1 + 1, 18)):
                    xa, xb = max(x, x0), min(x + 16, x1)
                    if xb <= xa or yb <= y:
                        continue
                    seed = (k * 7 + n * 13 + y0) % 17
                    tone = tones[seed % 4]
                    d.rectangle([xa, y, xb, yb], fill=tone)
                    d.line([(xa, y), (xb, y)], fill=mix(tone, white, 0.16))
                    d.line([(xa, yb), (xb, yb)], fill=mix(tone, ink, 0.28))
                    if xb - xa < 12 or yb - y < 6:
                        continue
                    if seed in (3, 11):
                        d.line([(xa + 5, y + 1), (xa + 7, y + 3), (xa + 6, y + 5)], fill=mix(tone, ink, 0.4))
                    if seed in (1, 6, 14):
                        for mx, my in ((1, 7), (2, 7), (3, 6), (3, 7), (4, 7), (5, 7), (6, 6), (7, 7)):
                            d.point((xa + mx + seed % 5, y + my), fill=moss if (mx + my) % 2 else moss_dark)

        def pill(self, d, x1):
            wood = (50, 38, 34)
            d.rectangle([4, 4, x1, 15], fill=wood, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(wood, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(wood, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=bronze)

        def slot(self, d, x, y):
            super().slot(d, x, y)
            if self.menu == 'browser' and y == 17 + 4 * 18:
                # Las categorías son pestañas, no mazmorras: marco de bronce.
                d.rectangle([x, y, x + 17, y + 17], fill=(52, 42, 40), outline=mix(bronze, ink, 0.35))

        def free_torches(self, rows, used):
            """Columnas 2 y 6 de la última fila, si no las ocupa un botón ni el mapa de la región."""
            cols = (2,) if self.menu == 'region' else (2, 6)
            return [i for i in ((rows - 1) * 9 + c for c in cols) if i not in used]

        def glow(self, d, cx, cy, radius, y0, y1, strength=0.42):
            """Luz de antorcha en tres anillos: a píxel, sin degradado fino."""
            px = d._image.load()
            for y in range(max(y0, cy - radius), min(y1, cy + radius) + 1):
                for x in range(max(3, cx - radius), min(width - 4, cx + radius) + 1):
                    t = 1 - ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5 / radius
                    if t > 0:
                        px[x, y] = (*mix(px[x, y][:3], flame, strength * (1 + int(t * 3)) / 3), 255)

        def torch(self, d, cx, cy):
            """Antorcha de pared; (cx, cy) es el centro de la llama."""
            d.rectangle([cx - 1, cy + 3, cx + 1, cy + 8], fill=(124, 82, 46), outline=ink)
            d.rectangle([cx - 2, cy + 3, cx + 2, cy + 4], fill=iron, outline=ink)
            d.polygon([(cx - 3, cy + 2), (cx - 3, cy - 1), (cx, cy - 5), (cx + 3, cy - 1), (cx + 3, cy + 2)],
                      fill=(240, 112, 40), outline=(150, 48, 28))
            d.polygon([(cx - 1, cy + 2), (cx - 1, cy), (cx, cy - 2), (cx + 1, cy), (cx + 1, cy + 2)], fill=(255, 226, 120))

        def chain(self, d, x, y0, y1):
            for k, y in enumerate(range(y0, y1, 3)):
                d.line([(x, y), (x, y + 1)], fill=iron)
                if k % 2 == 0:
                    d.point((x - 1, y + 1), fill=iron_dark)
                    d.point((x + 1, y + 1), fill=iron_dark)

        def gate(self, d, cx, y0, y1):
            """Arco con rastrillo."""
            d.rectangle([cx - 11, y0 + 3, cx + 11, y1], fill=(108, 112, 122), outline=ink)
            d.pieslice([cx - 11, y0 - 2, cx + 11, y0 + 14], 180, 360, fill=(108, 112, 122), outline=ink)
            d.pieslice([cx - 8, y0 + 1, cx + 8, y0 + 15], 180, 360, fill=(14, 13, 20))
            d.rectangle([cx - 8, y0 + 8, cx + 8, y1], fill=(14, 13, 20))
            for x in range(cx - 6, cx + 7, 4):
                d.line([(x, y0 + 4), (x, y1 - 1)], fill=iron)
            d.line([(cx - 7, y0 + 8), (cx + 7, y0 + 8)], fill=iron)
            d.line([(cx - 7, y1 - 4), (cx + 7, y1 - 4)], fill=iron_dark)

        def banner(self, d, y0, y1):
            """Pasillo: dos rastrillos, antorchas con su luz, estandartes y cadenas."""
            for y in range(y0, y1 + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((40, 40, 50), (62, 62, 72), (y - y0) / (y1 - y0)))
            for k, y in enumerate(range(y0 + 3, y1, 5)):
                d.line([(4, y), (width - 5, y)], fill=(34, 34, 42))
                for x in range(10 + (k % 2) * 7, width - 5, 14):
                    d.line([(x, y - 4), (x, y - 1)], fill=(34, 34, 42))
            for cx in (52, width - 53):
                self.glow(d, cx, y0 + 7, 22, y0, y1, 0.6)
            for cx in (24, width - 25):
                self.gate(d, cx, y0, y1)
            for cx in (52, width - 53):
                self.torch(d, cx, y0 + 7)
            for cx, color in ((67, (150, 38, 46)), (width - 68, (150, 38, 46))):
                d.polygon([(cx - 4, y0 + 1), (cx + 4, y0 + 1), (cx + 4, y1 - 2), (cx, y1 - 5), (cx - 4, y1 - 2)], fill=color,
                          outline=ink)
                d.line([(cx - 4, y0 + 1), (cx + 4, y0 + 1)], fill=bronze)
                d.rectangle([cx - 1, y0 + 5, cx + 1, y0 + 7], fill=bronze)
            for x in (8, 40, width - 41, width - 9):
                self.chain(d, x, y0 + 1, y0 + 11)
            d.rectangle([4, y0, width - 5, y1], outline=self.edge)

        def decorate(self, d, rows, content):
            top = 17 + rows * 18
            if self.menu in EMBLEMS or self.menu == 'browser':
                return  # la luz de sus antorchas va en finish(), con el mostrador de abajo
            for i in self.free_torches(rows, set(content)):
                cx, cy = m.center(i)
                self.glow(d, cx, cy - 2, 30, 35, top, 0.36)

        def shelf(self, d, y0):
            """Zócalo de hierro de la última fila de los menús de lista."""
            y1 = y0 + 17
            d.rectangle([4, y0, width - 5, y1], fill=(46, 46, 55), outline=self.edge)
            for y in (y0 + 1, y1 - 1):
                d.line([(5, y), (width - 6, y)], fill=iron_dark)
            for x in range(9, width - 5, 18):
                for y in (y0 + 2, y1 - 2):
                    d.point((x, y), fill=iron)

        def redraw(self, d, slots, icons, sockets):
            """El zócalo tapa las placas de su fila: se vuelven a dibujar encima."""
            for i in slots:
                cx, cy = m.center(i)
                if i in icons:
                    self.tile(d, cx, cy, mj.ICON_COLORS.get(icons[i]) or self.accent)
                    mj.ICONS[icons[i]](d, cx, cy)
                elif i in sockets:
                    self.tile(d, cx, cy, self.accent)

        def finish(self, d, rows, content, icons, sockets):
            top = 17 + rows * 18
            if self.menu in EMBLEMS or self.menu == 'browser':
                y0 = top - 18
                self.shelf(d, y0)
                used = set(content) | set(icons) | set(sockets)
                first = (rows - 1) * 9
                torches = [c for c in (2, 6) if first + c not in used]
                for col in torches:
                    self.glow(d, 7 + col * 18 + 9, y0 + 7, 20, y0 + 1, top - 2, 0.5)
                self.redraw(d, range(first, first + 9), icons, sockets)
                for col in torches:
                    self.torch(d, 7 + col * 18 + 9, y0 + 6)
                if self.menu in EMBLEMS:
                    # Estructuras lleva la flecha de página en la esquina: el emblema va una casilla más allá.
                    cx, cy = m.center(first + (1 if self.menu == 'structures' else 0))
                    d.rectangle([cx - 9, cy - 8, cx + 8, cy + 7], fill=(30, 30, 37))
                    icons_by_name[EMBLEMS[self.menu]](d, cx, cy)
                if self.menu == 'structures':
                    self.frieze(d, 17 + 4 * 18)
            if self.menu == 'triggers':
                self.frieze(d, 17 + 18, 7 + 3 * 18 + 3)
            elif self.menu == 'hub':
                self.floor_plan(d, 17 + 2 * 18 + 2, 17 + 4 * 18 - 1)
            elif self.menu == 'difficulty':
                self.beast(d, 7 + 5 * 18 + 4, 17 + 18 + 1, width - 8, 17 + 3 * 18 - 2)
            elif self.menu == 'room':
                self.hall(d, 7 + 5 * 18 + 5, 17 + 18 + 1, width - 26, 17 + 3 * 18 - 2)
            elif self.menu == 'region':
                self.scroll_map(d, 7 + 6 * 18 + 2, 17 + 18 - 1, width - 10, 17 + 3 * 18 - 3)
            if self.menu not in EMBLEMS and self.menu != 'browser':
                for i in self.free_torches(rows, set(icons) | set(sockets) | set(content)):
                    cx, cy = m.center(i)
                    self.torch(d, cx, cy - 2)

        def frieze(self, d, y0, x0=4):
            """Friso de piedra labrada para una fila sin casillas."""
            y1, x1 = y0 + 17, width - 5
            d.rectangle([x0, y0 + 1, x1, y1 - 1], fill=(66, 68, 78), outline=ink)
            d.line([(x0 + 1, y0 + 2), (x1 - 1, y0 + 2)], fill=self.light)
            d.line([(x0 + 1, y1 - 2), (x1 - 1, y1 - 2)], fill=joint)
            cy = y0 + 8
            for n, cx in enumerate(range(x0 + 12, x1 - 8, 18)):
                if n % 2 == 0:
                    d.polygon([(cx, cy - 4), (cx + 4, cy), (cx, cy + 4), (cx - 4, cy)], fill=(48, 50, 58), outline=bronze)
                    d.point((cx, cy), fill=flame)
                else:
                    d.rectangle([cx - 4, cy - 3, cx + 4, cy + 3], outline=(98, 102, 112))
                    d.rectangle([cx - 2, cy - 1, cx + 2, cy + 1], outline=(48, 50, 58))

        def parchment(self, d, x0, y0, x1, y1):
            cream, shade = PALETTE['c'], PALETTE['C']
            d.rectangle([x0, y0, x1, y1], fill=cream, outline=ink)
            d.rectangle([x0 + 1, y0 + 1, x1 - 1, y1 - 1], outline=shade)
            for x, y in ((x0, y0), (x1, y0), (x0, y1), (x1, y1)):
                d.point((x, y), fill=self.base)

        def floor_plan(self, d, y0, y1):
            """El plano de la mazmorra sobre un pergamino: de la entrada al jefe, sala a sala."""
            x0, x1 = 8, width - 9
            self.parchment(d, x0, y0, x1, y1)
            line, floor = PALETTE['B'], PALETTE['C']
            cy = (y0 + y1) // 2
            rooms = [(16, 32, 'puerta'), (46, 62, 'espada'), (76, 92, 'jaula'), (106, 122, 'cofre'), (136, 158, 'jefe')]
            for (_, a, _n), (b, _, _m) in zip(rooms, rooms[1:]):
                d.rectangle([a, cy - 2, b, cy + 2], fill=floor, outline=line)
                for x in range(a + 3, b - 1, 4):
                    d.line([(x, cy), (x + 1, cy)], fill=PALETTE['r'])
            for a, b, icon in rooms:
                half = 10 if icon != 'jefe' else 12
                d.rectangle([a - 1, cy - half, b + 1, cy + half], fill=floor, outline=line)
                d.rectangle([a, cy - half + 1, b, cy + half - 1], outline=mix(line, floor, 0.5))
                icons_by_name[icon](d, (a + b) // 2, cy)

        def beast(self, d, x0, y0, x1, y1):
            """Una puerta a oscuras con ojos dentro: lo que cambia con la dificultad."""
            d.rectangle([x0, y0, x1, y1], fill=(108, 112, 122), outline=ink)
            d.rectangle([x0 + 1, y0 + 1, x1 - 1, y0 + 1], fill=self.light)
            d.rectangle([x0 + 3, y0 + 4, x1 - 3, y1], fill=(14, 12, 18))
            for n, (ex, ey) in enumerate(((13, 10), (33, 17), (52, 9))):
                color = ((222, 68, 60), (250, 208, 96), (182, 118, 240))[n]
                for dx in (0, 6):
                    d.rectangle([x0 + ex + dx, y0 + ey, x0 + ex + dx + 1, y0 + ey + 1], fill=color)
                    d.point((x0 + ex + dx + (dx == 0) * 2 - (dx > 0), y0 + ey + 1), fill=mix(color, ink, 0.5))
            for x in range(x0 + 6, x1 - 3, 6):
                d.polygon([(x, y0 + 4), (x + 2, y0 + 8), (x + 4, y0 + 4)], fill=iron, outline=iron_dark)
                d.polygon([(x, y1), (x + 2, y1 - 4), (x + 4, y1)], fill=iron, outline=iron_dark)

        def hall(self, d, x0, y0, x1, y1):
            """Una sala en perspectiva con su puerta al fondo."""
            d.rectangle([x0, y0, x1, y1], fill=(56, 58, 67), outline=ink)
            mx, bw, bt, bb = (x0 + x1) // 2, 11, y0 + 7, y1 - 9
            d.polygon([(x0 + 1, y1 - 1), (mx - bw, bb), (mx + bw, bb), (x1 - 1, y1 - 1)], fill=(92, 88, 86))
            d.polygon([(x0 + 1, y0 + 1), (mx - bw, bt), (mx + bw, bt), (x1 - 1, y0 + 1)], fill=(36, 36, 44))
            d.rectangle([mx - bw, bt, mx + bw, bb], fill=(74, 77, 86), outline=ink)
            for sx in (-1, 1):
                edge = x0 + 1 if sx < 0 else x1 - 1
                d.line([(mx + sx * bw, bt), (edge, y0 + 1)], fill=ink)
                d.line([(mx + sx * bw, bb), (edge, y1 - 1)], fill=ink)
            d.rectangle([mx - 5, bt + 4, mx + 5, bb], fill=(14, 13, 20), outline=(124, 82, 46))
            d.polygon([(mx - 4, bb), (mx + 4, bb), (mx + 9, y1 - 1), (mx - 9, y1 - 1)], fill=(150, 38, 46))
            for cx in (x0 + 9, x1 - 9):
                self.glow(d, cx, y0 + 13, 12, y0 + 1, y1 - 1, 0.55)
                self.torch(d, cx, y0 + 12)

        def scroll_map(self, d, x0, y0, x1, y1):
            """Pergamino con el recinto marcado de esquina a esquina."""
            self.parchment(d, x0, y0, x1, y1)
            a, b, c, e = x0 + 6, y0 + 6, x1 - 6, y1 - 6
            for x in range(a, c, 3):
                d.point([(x, b), (x, e)], fill=PALETTE['B'])
            for y in range(b, e, 3):
                d.point([(a, y), (c, y)], fill=PALETTE['B'])
            d.rectangle([a - 1, b - 1, a + 1, b + 1], fill=PALETTE['r'], outline=ink)
            d.rectangle([c - 1, e - 1, c + 1, e + 1], fill=PALETTE['t'], outline=ink)
            cx, cy = (a + c) // 2, (b + e) // 2
            d.rectangle([cx - 4, cy - 3, cx + 3, cy + 4], fill=PALETTE['G'], outline=ink)
            d.rectangle([cx - 1, cy + 1, cx, cy + 4], fill=ink)

        def frame_border(self, d, h):
            super().frame_border(d, h)
            d.rectangle([2, 2, width - 3, h - 3], outline=iron_dark)
            for x, y, sx, sy in [(2, 2, 1, 1), (width - 3, 2, -1, 1), (2, h - 3, 1, -1), (width - 3, h - 3, -1, -1)]:
                # Escuadra de hierro con dos remaches.
                d.polygon([(x, y), (x + 9 * sx, y), (x + 9 * sx, y + 2 * sy), (x + 2 * sx, y + 2 * sy),
                           (x + 2 * sx, y + 9 * sy), (x, y + 9 * sy)], fill=iron, outline=ink)
                d.point((x + 7 * sx, y + sy), fill=white)
                d.point((x + sx, y + 7 * sy), fill=white)

    mj.FAMILIES['mazmorra'] = Mazmorra()
    mj.ICONS.update(icons_by_name)
    return mj.FAMILIES['mazmorra']


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8', newline='\n')


def flat_item(name, image):
    """Modelo plano de un ítem. Su textura va en textures/item/: es la carpeta que junta el atlas de ítems."""
    tex = OUT / 'textures' / 'item' / 'menus' / f'{name}.png'
    tex.parent.mkdir(parents=True, exist_ok=True)
    image.save(tex)
    write_json(OUT / 'models' / 'menus' / f'{name}.json',
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/menus/{name}'}})
    write_json(OUT / 'items' / 'menus' / f'{name}.json',
               {'model': {'type': 'minecraft:model', 'model': f'{NS}:menus/{name}'}})


def main(maquinas, preview_file):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image, ImageDraw
    family = dungeon(m, mj)
    mj.MENUS_JUGADOR.update(MENUS)
    images = []
    for menu_id, (_, rows, *_rest) in MENUS.items():
        family.menu = menu_id
        im = mj.build_jugador(menu_id)
        assert im.size == (m.W, 114 + rows * 18), f'{menu_id}: {im.size}'
        tex = OUT / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        write_json(OUT / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
            {'type': 'bitmap', 'file': f'{NS}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT,
             'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
        ]})
        images.append((menu_id, im))
    for name, draw in (('invisible', None), ('previous', m.icon_back), ('next', m.icon_next)):
        item = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        if draw:
            draw(ImageDraw.Draw(item), 8, 8)
        flat_item(name, item)
    preview(images, Path(preview_file))
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


def preview(images, out, scale=2, pad=14, cols=4):
    """Los fondos juntos, de mayor a menor, para mirarlos."""
    from PIL import Image
    order = sorted(images, key=lambda x: -x[1].height)
    cell_w = images[0][1].width * scale + pad
    heights = [im.height * scale + pad for _, im in order[::cols]]
    sheet = Image.new('RGBA', (cols * cell_w + pad, sum(heights) + pad), (30, 30, 34, 255))
    for n, (_, im) in enumerate(order):
        sheet.alpha_composite(im.resize((im.width * scale, im.height * scale), Image.NEAREST),
                              (pad + (n % cols) * cell_w, pad + sum(heights[:n // cols])))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'dungeons' / 'arte' / 'menus.png')
