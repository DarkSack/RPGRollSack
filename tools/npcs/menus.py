"""Fondos dibujados de los menús de RPGRoll-NPCs, dentro del pack del jar (namespace rpgroll_npcs).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Quests, con una
familia propia, «sastrería»: un NPC es un maniquí al que se le pone ropa, postura y papel. Paño verde azulado con
espigas, mesa de corte, carretes, y una cinta métrica por marco. La placa del título es oscura porque los títulos van en
dorado. `menus.pack: auto` los usa donde haya SackResourcePack.

Por menú: contenido (huecos; el ítem real va encima), iconos (placa con su dibujo; en Java el ítem pasa a «invisible» con
NpcsMenus.button y conserva nombre y lore) y huecos (placa sin icono; el ítem se ve porque cambia). Las casillas son las
constantes *_SLOT de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I tools/npcs/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import sys
from pathlib import Path

NS = 'rpgroll_npcs'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'npcs' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'menus': ('sastreria', 5, list(range(36)), {40: 'mas', 44: 'cerrar'}, []),
    'menu': ('sastreria', 6, list(range(9, 45)), {0: 'etiqueta', 1: 'filas', 49: 'mas', 53: 'volver'}, []),
    'actions': ('sastreria', 4, list(range(18)), {22: 'mas', 26: 'volver'}, []),
    'admin': ('sastreria', 3, [], {10: 'etiqueta', 12: 'maniqui', 13: 'brujula', 14: 'dialogo', 21: 'si', 23: 'cerrar'},
              [11]),
    'poses': ('sastreria', 3, [], {22: 'volver'}, [10, 11, 12, 13, 14]),
}

# Iconos y figuras a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'maniqui': ['.....ccc.....', '....ccccC....', '....ccccC....', '.....cCC.....', '...bbbbbbb...', '..cbbbbbbBc..',
                '..cbbbbbbBc..', '..c.bbbbB.c..', '....bbbbB....', '....cc.cC....', '....cc.cC....', '....cc.cC....',
                '...BBBBBBB...'],
    'brujula': ['....YYYYY....', '..YYcccccYY..', '..YccckcccY..', '.YccccrccccY.', '.YcccrrccccY.', '.YkccrRcckcY.',
                '.YccccGGcccY.', '.YccccGcccCY.', '..YccckccCY..', '..YYcccCCYY..', '....YYYYY....'],
    'dialogo': ['.wwwwwwwwwww.', 'wwwwwwwwwwwwg', 'wwBBBBBBBBwwg', 'wwwwwwwwwwwwg', 'wwBBBBBBwwwwg', 'wwwwwwwwwwwwg',
                'wwBBBBwwwwwwg', 'wwwwwwwwwwwwg', '.ggwwwggggggg', '...wwg.......', '...wg........', '...g.........'],
    'filas': ['bbbbbbbbbbbbb', 'bkkkkkkkkkkkb', 'brrkttkyykknb', 'brRkttkyYknnb', 'bbbbbbbbbbbbb', 'bkkkkkkkkkkkb',
              'bkppkkrrkttkb', 'bkpPkkrRktTkb', 'bbbbbbbbbbbbb', 'bkkkkkkkkkkkb', 'bnnkyykkkrrkb', 'bnNkyYkkkrRkb',
              'BBBBBBBBBBBBB'],
    # Las cinco posturas que admite el Mannequin, en el orden de NpcPoseSelectGUI.
    'de_pie': ['....ccc....', '...ccccC...', '...ckckC...', '....cCC....', '..bbbbbbB..', '.cbbbbbbBc.', '.cbbbbbbBc.',
               '.c.bbbbB.c.', '...bbbbB...', '...tt.tT...', '...tt.tT...', '...tt.tT...', '...BB.BB...'],
    'agachado': ['......ccc..', '.....ccccC.', '.....ckckC.', '......cCC..', '..bbbbbbb..', '.bbbbbbbBc.', '.bbbbbB..c.',
                 '..ttT....c.', '..tttT.....', '...ttT.....', '...tt......', '...BBB.....'],
    'nadando': ['............ccc', '..........ccccC', '.tttttbbbbbckkC', 'BttttbbbbbbbcC.', '.TTTTBBBBBBccccc', '................'],
    'dormido': ['.ccc..........', 'ccccC.........', 'wwkkCrrrrrrrrr', 'wwwwwrrrrrrrrr', 'BBBBBRRRRRRRRR', 'BB..........BB'],
    'planeando': ['......GG......', '.....gGGG.....', '....ggGG......', '...gggGG...ccc', '..ggggGG..ccccC', '.tttbbbbbbbckkC',
                  'BtttbbbbbbbbcC.', '.TTTBBBBBBcccc.'],
}
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}


def tailor(m, mj, tools):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width, pal = m.INK, m.WHITE, m.mix, m.W, tools.PALETTE
    cloth, wood, brass, tape = (62, 112, 116), (126, 80, 52), (222, 172, 78), (244, 206, 96)
    cream, steel = pal['c'], (176, 186, 196)
    gilt = (232, 186, 98)  # latón de los adornos: MenuArtTest reconoce las placas por el suyo
    icons = {name: tools.sprite(rows) for name, rows in {**tools.SPRITES, **SPRITES}.items()}

    class Sastreria(mj.Family):
        name = 'sastreria'
        base, light, dark, edge = cloth, (96, 150, 152), (34, 66, 72), (20, 26, 32)
        slot_fill, slot_shadow, slot_light = (32, 46, 54), (18, 26, 32), (126, 176, 174)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = cream, (20, 26, 32), brass
        tile_face, tile_rim = (28, 38, 46), brass
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            """Paño en espiga: zigzag de dos tonos por columnas."""
            d.rectangle([x0, y0, x1, y1], fill=cloth)
            up, down = mix(cloth, white, 0.1), mix(cloth, ink, 0.16)
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    col, k = divmod(x, 8)
                    step = (y + (k if col % 2 else 7 - k)) % 6
                    if step < 2:
                        d.point((x, y), fill=up if step else down)

        def pill(self, d, x1):
            face = (36, 34, 46)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=pal['r'])

        # ---- género y herramientas; base = línea en la que se apoyan

        def shadow(self, d, x0, x1, y):
            d.line([(x0, y), (x1, y)], fill=mix(wood, ink, 0.5))

        def spool(self, d, x, base, color, h=9):
            """Carrete de hilo, de 9 de ancho."""
            d.rectangle([x - 3, base - h + 2, x + 3, base - 2], fill=color, outline=ink)
            for y in range(base - h + 4, base - 2, 2):
                d.line([(x - 2, y), (x + 2, y)], fill=mix(color, ink, 0.3))
            d.line([(x - 2, base - h + 3), (x - 2, base - 3)], fill=mix(color, white, 0.45))
            for y in (base - h, base - 2):
                d.rectangle([x - 4, y, x + 4, y + 1], fill=pal['C'], outline=None)
                d.line([(x - 4, y + 1), (x + 4, y + 1)], fill=mix(pal['C'], ink, 0.35))

        def bolts(self, d, x, base, colors):
            """Piezas de tela dobladas, una sobre otra."""
            for k, color in enumerate(colors):
                y, inset = base - 1 - k * 4, k % 2
                d.rectangle([x - 11 + inset, y - 4, x + 11 - inset, y], fill=color, outline=ink)
                d.line([(x - 9, y - 2), (x + 8, y - 2)], fill=mix(color, ink, 0.25))
                d.arc([x + 6 - inset, y - 4, x + 11 - inset, y], 270, 90, fill=mix(color, white, 0.5))

        def bust(self, d, x, base, color, sash):
            """Busto de modista en su pie, con prenda; 11 × 16."""
            d.line([(x, base - 5), (x, base - 1)], fill=wood, width=2)
            d.line([(x - 4, base - 1), (x + 4, base - 1)], fill=ink)
            d.polygon([(x - 5, base - 13), (x + 5, base - 13), (x + 3, base - 9), (x + 5, base - 5), (x - 5, base - 5),
                       (x - 3, base - 9)], fill=color, outline=ink)
            d.line([(x - 2, base - 9), (x + 2, base - 9)], fill=sash)
            d.line([(x - 3, base - 12), (x - 2, base - 10)], fill=mix(color, white, 0.45))
            d.rectangle([x - 1, base - 16, x + 1, base - 14], fill=pal['C'], outline=ink)

        def scissors(self, d, x, base):
            d.line([(x - 3, base - 7), (x + 11, base - 12)], fill=ink, width=4)
            d.line([(x - 3, base - 5), (x + 11, base)], fill=ink, width=4)
            d.line([(x - 3, base - 7), (x + 11, base - 12)], fill=steel, width=2)
            d.line([(x - 3, base - 5), (x + 11, base)], fill=mix(steel, white, 0.4), width=2)
            for y in (base - 13, base - 6):
                d.ellipse([x - 11, y, x - 3, y + 6], outline=ink, width=3)
                d.ellipse([x - 10, y + 1, x - 4, y + 5], outline=pal['r'])
            d.point((x + 2, base - 6), fill=ink)

        def pins(self, d, x, base):
            """Alfiletero: el tomate rojo con sus alfileres."""
            self.shadow(d, x - 7, x + 7, base)
            for dx, dy, color in ((-4, 12, pal['t']), (0, 14, pal['y']), (4, 12, pal['w'])):
                d.line([(x + dx, base - dy + 1), (x + dx // 2, base - 7)], fill=steel)
                d.rectangle([x + dx - 1, base - dy - 1, x + dx, base - dy], fill=color)
            d.ellipse([x - 7, base - 9, x + 7, base - 1], fill=pal['r'], outline=ink)
            d.line([(x, base - 8), (x, base - 2)], fill=pal['R'])
            d.arc([x - 4, base - 9, x + 4, base - 1], 100, 260, fill=pal['R'])
            d.polygon([(x - 3, base - 8), (x, base - 6), (x + 3, base - 8), (x, base - 9)], fill=pal['N'])

        def buttons(self, d, x, base, colors=('y', 't', 'p', 'c')):
            """Botones de cuatro agujeros sueltos sobre la mesa."""
            for k, color in enumerate(colors):
                cx, cy, tone = x + k * 8, base - 4 - (k % 2) * 5, pal[color]
                d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=tone, outline=ink)
                d.point([(cx - 1, cy - 1), (cx + 1, cy - 1), (cx - 1, cy + 1), (cx + 1, cy + 1)], fill=ink)

        def machine(self, d, x, base):
            """Máquina de coser de manivela, 40 × 27."""
            black, shine = (44, 46, 58), (104, 108, 128)
            self.shadow(d, x - 20, x + 20, base)
            d.rectangle([x - 20, base - 5, x + 19, base - 1], fill=pal['b'], outline=ink)
            d.line([(x - 19, base - 4), (x + 18, base - 4)], fill=mix(pal['b'], white, 0.35))
            d.rectangle([x + 5, base - 21, x + 13, base - 5], fill=black, outline=ink)
            d.rectangle([x - 15, base - 23, x + 13, base - 16], fill=black, outline=ink)
            d.rectangle([x - 15, base - 20, x - 8, base - 11], fill=black, outline=ink)
            d.line([(x - 13, base - 22), (x + 11, base - 22)], fill=shine)
            d.line([(x - 12, base - 10), (x - 12, base - 6)], fill=steel)
            d.line([(x - 14, base - 7), (x - 9, base - 7)], fill=steel)
            for a in (-4, 0, 4):
                d.point([(x + a, base - 19), (x + a + 1, base - 20), (x + a + 2, base - 19)], fill=gilt)
            d.ellipse([x + 12, base - 23, x + 20, base - 11], fill=steel, outline=ink)
            d.ellipse([x + 14, base - 20, x + 18, base - 14], fill=mix(steel, ink, 0.45))
            self.spool(d, x + 1, base - 23, pal['r'], 6)
            d.line([(x - 1, base - 27), (x - 12, base - 23), (x - 12, base - 11)], fill=pal['r'])
            # La tela que está cosiendo cae por el borde.
            d.polygon([(x - 20, base - 7), (x - 3, base - 7), (x - 3, base - 6), (x - 17, base - 6), (x - 17, base - 1),
                       (x - 20, base - 1)], fill=pal['p'])

        def paper(self, d, x0, y0, x1, y1):
            """Patrón de papel: manga y delantero a trazos."""
            d.rectangle([x0 + 1, y0 + 1, x1 + 1, y1 + 1], fill=mix(wood, ink, 0.45))
            d.rectangle([x0, y0, x1, y1], fill=cream, outline=mix(cream, ink, 0.5))
            def dashed(points):
                for (ax, ay), (bx, by) in zip(points, points[1:] + points[:1]):
                    n = max(abs(bx - ax), abs(by - ay))
                    for k in range(n):
                        if k % 3 != 2:
                            d.point((round(ax + (bx - ax) * k / n), round(ay + (by - ay) * k / n)), fill=(66, 104, 168))
            h = y1 - y0
            dashed([(x0 + 4, y0 + 3), (x0 + 9, y0 + 5), (x0 + 14, y0 + 3), (x0 + 17, y0 + 7), (x0 + 15, y0 + h - 3),
                    (x0 + 3, y0 + h - 3), (x0 + 1, y0 + 7)])
            if x1 - x0 > 30:
                dashed([(x0 + 23, y0 + 5), (x0 + 28, y0 + 3), (x0 + 33, y0 + 5), (x0 + 31, y0 + h - 3), (x0 + 25, y0 + h - 3)])

        def iron(self, d, x, base):
            """Plancha con una voluta de vapor."""
            self.shadow(d, x - 10, x + 9, base)
            d.polygon([(x - 10, base - 1), (x - 5, base - 7), (x + 8, base - 7), (x + 8, base - 1)], fill=steel, outline=ink)
            d.line([(x - 8, base - 2), (x + 7, base - 2)], fill=mix(steel, white, 0.5))
            d.arc([x - 4, base - 13, x + 7, base - 3], 180, 0, fill=ink, width=3)
            d.arc([x - 3, base - 12, x + 6, base - 4], 180, 0, fill=pal['r'])
            for k, dx in enumerate((0, 1, 1, 0, -1)):
                d.point((x - 9 + dx, base - 9 - k), fill=mix(cloth, white, 0.55))

        def till(self, d, x, base):
            """Caja registradora del mostrador."""
            self.shadow(d, x - 9, x + 9, base)
            d.rectangle([x - 9, base - 4, x + 9, base - 1], fill=pal['Y'], outline=ink)
            d.polygon([(x - 7, base - 5), (x - 5, base - 9), (x + 7, base - 9), (x + 8, base - 5)], fill=gilt, outline=ink)
            d.rectangle([x - 3, base - 13, x + 6, base - 9], fill=(40, 58, 52), outline=ink)
            d.line([(x - 1, base - 11), (x + 3, base - 11)], fill=pal['n'])
            d.point([(x - 4, base - 7), (x - 1, base - 7), (x + 2, base - 7), (x + 5, base - 7)], fill=cream)

        def bell(self, d, x, base):
            self.shadow(d, x - 6, x + 6, base)
            d.rectangle([x - 6, base - 2, x + 6, base - 1], fill=pal['B'], outline=ink)
            d.pieslice([x - 5, base - 9, x + 5, base + 3], 180, 360, fill=gilt, outline=ink)
            d.line([(x - 2, base - 7), (x - 3, base - 5)], fill=white)
            d.rectangle([x, base - 11, x, base - 9], fill=ink)

        # ---- muebles

        def counter(self, d, y0, y1):
            """Mesa de corte: tablero claro y regla grabada en el canto."""
            d.rectangle([4, y0, width - 5, y1], fill=wood, outline=self.edge)
            d.line([(5, y0 + 1), (width - 6, y0 + 1)], fill=mix(wood, white, 0.3))
            for y in range(y0 + 6, y1 - 2, 6):
                d.line([(5, y), (width - 6, y)], fill=mix(wood, ink, 0.18))
                for x in range(9 + (y * 13) % 31, width - 14, 41):
                    d.line([(x, y - 3), (x + 9, y - 3)], fill=mix(wood, ink, 0.1))
            d.line([(5, y1 - 1), (width - 6, y1 - 1)], fill=mix(wood, ink, 0.4))

        def shelf(self, d, x0, x1, y):
            """Balda de madera; y = donde se apoyan las cosas."""
            d.rectangle([x0, y, x1, y + 2], fill=wood, outline=self.edge)
            d.line([(x0 + 1, y), (x1 - 1, y)], fill=mix(wood, white, 0.3))

        def redraw(self, d, icons_here, first):
            """La mesa tapa las placas de su fila: se vuelven a dibujar encima."""
            for i, kind in icons_here.items():
                if i >= first:
                    cx, cy = m.center(i)
                    self.tile(d, cx, cy, mj.ICON_COLORS.get(kind) or self.accent)
                    mj.ICONS[kind](d, cx, cy)

        # ---- escenas

        def banner(self, d, y0, y1):
            if self.menu == 'poses':
                # Un maniquí en cada postura, encima de su casilla.
                d.rectangle([4, y0, width - 5, y1], fill=(44, 60, 78), outline=self.edge)
                for x in range(9, width - 8, 6):
                    d.line([(x, y0 + 1), (x, y1 - 1)], fill=(50, 68, 88))
                for slot, pose in zip(range(10, 15), ('de_pie', 'agachado', 'nadando', 'dormido', 'planeando')):
                    icons[pose](d, m.center(slot)[0], y0 + 8)
                return
            self.shelf(d, 6, width - 7, y1 - 2)
            base = y1 - 2
            for k, color in enumerate(('r', 'y', 'n', 't', 'p')):
                self.spool(d, 13 + k * 10, base, pal[color], 9 + k % 2 * 3)
            self.bust(d, 70, base, pal['R'], gilt)
            self.bust(d, 86, base, pal['T'], cream)
            self.bust(d, 102, base, pal['P'], gilt)
            self.bolts(d, 125, base, ((196, 96, 60), (92, 132, 176), (214, 190, 120)))
            self.spool(d, 145, base, pal['o'], 12)
            self.spool(d, 155, base, pal['w'], 9)
            self.spool(d, 164, base, pal['b'], 12)

        def mirror(self, d, x0, y0, x1, y1):
            """Espejo de cuerpo entero con el maniquí ya vestido."""
            glass = (150, 196, 206)
            d.rectangle([x0, y0, x1, y1], fill=gilt, outline=ink)
            d.rectangle([x0 + 2, y0 + 2, x1 - 2, y1 - 2], fill=glass, outline=mix(gilt, ink, 0.5))
            d.line([(x0 + 5, y0 + 11), (x0 + 12, y0 + 4)], fill=white)
            d.line([(x0 + 5, y0 + 14), (x0 + 9, y0 + 10)], fill=white)
            icons['de_pie'](d, (x0 + x1) // 2 + 1, (y0 + y1) // 2 + 1)
            d.line([(x0 - 2, y1 + 1), (x1 + 2, y1 + 1)], fill=ink)

        def curtain(self, d, x0, y0, x1, y1, color):
            """Cortina de probador recogida, con su barra."""
            d.rectangle([x0, y0 + 2, x1, y1], fill=color, outline=ink)
            for x in range(x0 + 3, x1, 4):
                d.line([(x, y0 + 3), (x, y1 - 1)], fill=mix(color, ink, 0.35))
                d.line([(x + 1, y0 + 3), (x + 1, y1 - 1)], fill=mix(color, white, 0.2))
            d.rectangle([x0 - 1, y0, x1 + 1, y0 + 2], fill=gilt, outline=ink)

        def awning(self, d, x0, y0, stripes):
            """Toldo a rayas de la tienda que se está montando: sus casillas de abajo son el escaparate."""
            end = x0 + stripes * 9 - 1
            d.rectangle([x0 - 1, y0 - 1, end + 1, y0 + 1], fill=wood, outline=ink)
            for k in range(stripes):
                x, color = x0 + k * 9, pal['r'] if k % 2 == 0 else cream
                d.pieslice([x, y0 + 5, x + 8, y0 + 13], 0, 180, fill=mix(color, ink, 0.2), outline=mix(color, ink, 0.6))
                d.rectangle([x, y0 + 2, x + 8, y0 + 8], fill=color)
                d.line([(x, y0 + 2), (x, y0 + 8)], fill=mix(color, white, 0.35))
                d.line([(x, y0 + 8), (x + 8, y0 + 8)], fill=mix(color, ink, 0.2))

        def finish(self, d, rows, content, icons_here, sockets):
            last = 17 + (rows - 1) * 18
            base = last + 15
            if self.menu == 'menus':
                self.counter(d, last, last + 17)
                self.redraw(d, icons_here, 36)
                self.till(d, 18, base)
                self.bell(d, 38, base)
                self.bolts(d, 62, base, (pal['T'], pal['Y'], pal['R']))
                self.pins(d, 109, base)
                for k, color in enumerate(('r', 'y', 'p')):
                    self.spool(d, 124 + k * 9, base, pal[color], 9 + k % 2 * 3)
            elif self.menu == 'menu':
                self.awning(d, 49, 19, 13)
                self.counter(d, last, last + 17)
                self.redraw(d, icons_here, 45)
                self.iron(d, 20, base)
                self.buttons(d, 37, base, ('y', 't'))
                self.scissors(d, 63, base)
                self.bolts(d, 111, base, (pal['P'], pal['C'], pal['T']))
                self.spool(d, 131, base, pal['n'], 12)
                self.spool(d, 142, base, pal['o'], 9)
            elif self.menu == 'actions':
                self.counter(d, last - 18, last + 17)
                self.redraw(d, icons_here, 18)
                self.paper(d, 9, last - 14, 47, last + 13)
                self.pins(d, 63, last - 2)
                self.scissors(d, 66, base)
                self.buttons(d, 86, base - 1, ('y', 't', 'p'))
                self.machine(d, 128, base)
            elif self.menu == 'admin':
                self.counter(d, last, last + 17)
                self.redraw(d, icons_here, 18)
                self.bolts(d, 20, base, (pal['T'], pal['Y'], pal['R']))
                self.pins(d, 45, base)
                self.machine(d, 142, base)
            elif self.menu == 'poses':
                self.counter(d, last, last + 17)
                self.redraw(d, icons_here, 18)
                self.curtain(d, 120, 36, 134, base, pal['R'])
                self.mirror(d, 141, 36, 163, base - 1)
                self.iron(d, 22, base)
                for k, color in enumerate(('y', 't', 'r')):
                    self.spool(d, 43 + k * 10, base, pal[color], 9 + k % 2 * 3)

        def frame_border(self, d, h):
            """Cinta métrica alrededor: marcas cada 4 píxeles, larga la de cada 5, y puntas de metal."""
            w = width - 1
            for box in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
                d.rectangle(box, fill=tape, outline=ink)
            for n, x in enumerate(range(12, w - 10, 4)):
                long = n % 5 == 0
                d.line([(x, 1), (x, 2 if long else 1)], fill=ink)
                d.line([(x, h - 2), (x, h - 3 if long else h - 2)], fill=ink)
            for n, y in enumerate(range(12, h - 10, 4)):
                long = n % 5 == 0
                d.line([(1, y), (2 if long else 1, y)], fill=ink)
                d.line([(w - 1, y), (w - (2 if long else 1), y)], fill=ink)
            for x, y, sx, sy in ((0, 0, 1, 1), (w, 0, -1, 1), (0, h - 1, 1, -1), (w, h - 1, -1, -1)):
                d.polygon([(x, y), (x + 8 * sx, y), (x + 8 * sx, y + 3 * sy), (x + 3 * sx, y + 3 * sy),
                           (x + 3 * sx, y + 8 * sy), (x, y + 8 * sy)], fill=steel, outline=ink)
                d.point((x + 1 * sx, y + 1 * sy), fill=white)

    mj.FAMILIES['sastreria'] = Sastreria()
    mj.ICONS.update(icons)
    return mj.FAMILIES['sastreria']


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
    tools.NS, tools.OUT = NS, OUT
    family = tailor(m, mj, tools)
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
    tools.preview(images, Path(preview_file), scale=3, cols=3)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'npcs' / 'arte' / 'menus.png')
