"""Fondos dibujados de los menús de RPGRoll-Effects, dentro del pack del jar (namespace rpgroll_effects).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-NPCs, con una
familia propia, «botica»: un efecto es un brebaje que se formula, se destila y se prueba. Azulejo color vino, mesa de
mármol, matraces y morteros, y un tubo de cobre por marco. La placa del título es oscura porque los títulos van en
dorado. `menus.pack: auto` los usa donde haya SackResourcePack.

Por menú: contenido (huecos; el ítem real va encima), iconos (placa con su dibujo; en Java el ítem pasa a «invisible» con
EffectsMenus.button y conserva nombre y lore) y huecos (placa sin icono; el ítem se ve porque cambia). Las casillas son
las constantes *_SLOT de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I tools/effects/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import sys
from pathlib import Path

NS = 'rpgroll_effects'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'effects' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'browser': ('botica', 6, list(range(45)), {45: 'buscar', 46: 'embudo', 49: 'mas', 53: 'cerrar'}, []),
    'editor': ('botica', 6, [], {1: 'paleta', 2: 'embudo', 3: 'gema', 4: 'etiqueta', 5: 'libro', 6: 'reloj', 7: 'escalera',
                                 19: 'pergamino', 20: 'matraz', 21: 'pila', 49: 'probar', 53: 'volver'}, [0, 8]),
    'components': ('botica', 6, list(range(45)), {49: 'mas', 53: 'volver'}, []),
    'conditions': ('botica', 5, list(range(36)), {40: 'mas', 44: 'volver'}, []),
    'stacking': ('botica', 5, [], {11: 'reintento', 12: 'gotas', 13: 'transformar', 20: 'etiqueta', 21: 'conflicto',
                                   44: 'volver'}, []),
}

# Iconos a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'embudo': ['ggggggggggggg', 'gwtttttttttTg', '.gwtttttttTg.', '..gwtttttTg..', '...gwtttTg...', '....gwtTg....',
               '.....gtg.....', '.....gtg.....', '.....gGg.....', '.............', '......t......', '......T......'],
    'paleta': ['....bbbbbb...', '..bbbbbbbbbb.', '.bbrrbbttbbbb', '.bbrrbbttbnnb', 'bbbbbbbbbbnnb', 'byybbbbbbbbbb',
               'byybbbbbbbbB.', 'bbbbbbkkbbB..', 'bbppbbkkbB...', '.bppbbbbbbB..', '..bbbbbbbbB..', '...BBBBBBB...'],
    'gema': ['...ppppppp...', '..pwwppppPp..', '.pwwpppppPPp.', 'pwwpppppppPPp', 'PPPPPPPPPPPPP', '.pwpppppppPP.',
             '..pwpppppPP..', '...pwpppPP...', '....pwpPP....', '.....pPP.....', '......P......'],
    'escalera': ['..bb.....bb..', '..bB.....bB..', '..bbbbbbbbB..', '..bBBBBBBbB..', '..bB.....bB..', '..bbbbbbbbB..',
                 '..bBBBBBBbB..', '..bB.....bB..', '..bbbbbbbbB..', '..bBBBBBBbB..', '..bB.....bB..', '..BB.....BB..'],
    'pergamino': ['.ccccccccccc.', 'cCccccccccccC', '.CCccccccccC.', '..cnccBBBBc..', '..nNccccccc..', '..ccccccccc..',
                  '..cnccBBBcc..', '..nNccccccc..', '..ccccccccc..', '..crcrBBBBc..', '..ccrcccccC..', '.CcrcrccccCc.',
                  '.CCCCCCCCCCC.'],
    'matraz': ['....bbbbb....', '.....gwg.....', '.....gwg..y..', '..y..gwg.....', '....gwwwg....', '...gwooowg...',
               '..gwoooyoog..', '..goyooooog..', '.gwoooooyoRg.', '.goooyooooRg.', '.gRoooooRRRg.', '..ggggggggg..'],
    'pila': ['....ppppp....', '....pwppP....', '....ppppP....', '....PPPPP....', '..ttttttttt..', '..twttttttT..',
             '..ttttttttT..', '..TTTTTTTTT..', 'rrrrrrrrrrrrr', 'rwrrrrrrrrrrR', 'rrrrrrrrrrrrR', 'RRRRRRRRRRRRR'],
    'probar': ['.......rrrr..', '......rrrrR..', '.....cccrrR..', '....cctccrR..', '...cctttccR..', '..rcccttccc..',
               '.rrRccccccC..', '.rR.ccccCRR..', '....yoCCRRr..', '...yyoo.Rr...', '..yyo........', '.yo..........'],
    'gotas': ['......n......', '.....nnn.....', '....nwnnn....', '....nnnnN....', '.....NNN.....', '..n.......n..',
              '.nnn.....nnn.', 'nwnnn...nwnnn', 'nnnnn...nnnnn', 'nnnnN...nnnnN', '.NNN.....NNN.'],
    'transformar': ['.b...........', 'gtg....w.....', 'gtg....ww....', 'gtg.wwwwww...', 'gTg.wwwwwww..', 'ggg.wwwwww...',
                    '.......ww.b..', '.......w.gpg.', '.........gpg.', '.........gpg.', '.........gPg.', '.........ggg.'],
    'conflicto': ['....rrrrr....', '..rrrrrrrrr..', '.rrr.....rrr.', '.rrrr.....rr.', 'rr.rrr.....rr', 'rr..rrr....rr',
                  'rr...rrr...rR', 'rr....rrr..rR', 'rr.....rrr.rR', '.rr.....rrrR.', '.rrr.....rRR.', '..rrrrrrRRR..',
                  '....RRRRR....'],
}
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}


def apothecary(m, mj, tools):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width, pal = m.INK, m.WHITE, m.mix, m.W, tools.PALETTE
    tile, marble, copper = (104, 52, 74), (206, 200, 206), (214, 128, 76)
    wood, glass, steel, cream = (112, 70, 50), (178, 214, 220), (170, 178, 190), pal['c']
    tube = (190, 108, 62)  # cobre de los adornos: MenuArtTest reconoce las placas por el suyo
    icons = {name: tools.sprite(rows) for name, rows in {**tools.SPRITES, **SPRITES}.items()}

    class Botica(mj.Family):
        name = 'botica'
        base, light, dark, edge = tile, (146, 84, 108), (62, 28, 46), (24, 16, 26)
        slot_fill, slot_shadow, slot_light = (46, 30, 48), (24, 14, 28), (160, 106, 132)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = cream, (24, 16, 26), copper
        tile_face, tile_rim = (40, 28, 42), copper
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            """Azulejos de 9 px con brillo; uno de cada tantos lleva un rombo."""
            d.rectangle([x0, y0, x1, y1], fill=mix(tile, ink, 0.42))
            for r, y in enumerate(range(y0, y1 + 1, 9)):
                for c, x in enumerate(range(x0, x1 + 1, 9)):
                    xb, yb = min(x + 7, x1), min(y + 7, y1)
                    tone = mix(tile, white if (r * 5 + c * 3) % 7 < 2 else ink, 0.05 + 0.03 * ((r + c) % 2))
                    d.rectangle([x, y, xb, yb], fill=tone)
                    d.line([(x, y), (xb, y)], fill=mix(tone, white, 0.16))
                    if xb - x == 7 and yb - y == 7 and (r + c * 2) % 5 == 0:
                        d.polygon([(x + 3, y + 1), (x + 6, y + 4), (x + 3, y + 7), (x, y + 4)], fill=mix(tone, ink, 0.2))

        def pill(self, d, x1):
            face = (42, 28, 40)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=pal['n'])

        # ---- vidrio y herramientas; base = línea en la que se apoyan

        def shadow(self, d, x0, x1, y):
            d.line([(x0, y), (x1, y)], fill=mix(marble, ink, 0.5))

        def flask(self, d, x, base, color, r=5, neck=5):
            """Matraz redondo: líquido hasta la mitad, brillo y corcho."""
            cy = base - r - 1
            d.rectangle([x - 2, cy - r - neck, x + 2, cy - r + 2], fill=glass, outline=ink)
            d.ellipse([x - r, cy - r, x + r, cy + r], fill=glass, outline=ink)
            d.chord([x - r + 1, cy - r + 1, x + r - 1, cy + r - 1], 0, 180, fill=color)
            d.line([(x - r + 1, cy), (x + r - 1, cy)], fill=mix(color, white, 0.45))
            d.line([(x - 1, cy - r - neck + 1), (x - 1, cy - r + 2)], fill=white)
            d.line([(x - r + 2, cy - 2), (x - r + 3, cy - r // 2 - 1)], fill=white)
            d.rectangle([x - 2, cy - r - neck - 2, x + 2, cy - r - neck], fill=pal['b'], outline=ink)

        def cone(self, d, x, base, color):
            """Matraz cónico, de 13 × 14."""
            d.polygon([(x - 2, base - 13), (x + 2, base - 13), (x + 2, base - 9), (x + 6, base - 1), (x - 6, base - 1),
                       (x - 2, base - 9)], fill=glass, outline=ink)
            d.polygon([(x - 3, base - 6), (x + 3, base - 6), (x + 5, base - 2), (x - 5, base - 2)], fill=color)
            d.line([(x - 3, base - 6), (x + 3, base - 6)], fill=mix(color, white, 0.45))
            d.line([(x - 3, base - 14), (x + 3, base - 14)], fill=ink)
            d.point([(x - 1, base - 11), (x - 1, base - 10), (x + 1, base - 4)], fill=white)

        def jar(self, d, x, base, color, h=12):
            """Tarro de botica con etiqueta, de 11 de ancho."""
            d.rectangle([x - 5, base - h + 2, x + 5, base - 1], fill=color, outline=ink)
            d.line([(x - 4, base - h + 3), (x - 4, base - 2)], fill=mix(color, white, 0.5))
            d.rectangle([x - 3, base - h + 5, x + 4, base - 4], fill=cream)
            d.line([(x - 1, base - h + 7), (x + 2, base - h + 7)], fill=pal['B'])
            d.rectangle([x - 4, base - h, x + 4, base - h + 2], fill=pal['b'], outline=ink)

        def mortar(self, d, x, base):
            """Mortero con su mano y unas hierbas."""
            self.shadow(d, x - 8, x + 8, base)
            d.line([(x + 1, base - 7), (x + 8, base - 14)], fill=ink, width=4)
            d.line([(x + 1, base - 7), (x + 8, base - 14)], fill=steel, width=2)
            for dx in (-5, -2, 1):
                d.line([(x + dx, base - 8), (x + dx - 1, base - 11)], fill=pal['n'])
            d.pieslice([x - 8, base - 17, x + 8, base - 1], 0, 180, fill=(118, 122, 134), outline=ink)
            d.rectangle([x - 9, base - 10, x + 9, base - 8], fill=(150, 154, 166), outline=ink)
            d.rectangle([x - 5, base - 3, x + 5, base - 1], fill=(92, 96, 108), outline=ink)
            d.line([(x - 5, base - 6), (x - 3, base - 4)], fill=(172, 176, 188))

        def rack(self, d, x, base, colors, h, w, levels):
            """Gradilla con tubos de ensayo; levels = cuánto lleva cada uno, de 0 a 1."""
            step = w + 4
            end = x + step * len(colors) + 1
            for k, color in enumerate(colors):
                tx = x + 3 + k * step
                d.rectangle([tx, base - h, tx + w - 1, base - 3], fill=glass, outline=ink)
                top = base - 4 - round((h - 5) * levels[k])
                d.rectangle([tx + 1, top, tx + w - 2, base - 4], fill=pal[color])
                d.line([(tx + 1, top), (tx + w - 2, top)], fill=mix(pal[color], white, 0.5))
                d.line([(tx + 1, base - h + 1), (tx + 1, top - 1)], fill=white)
                d.line([(tx - 1, base - h), (tx + w, base - h)], fill=ink)
            for y in (base - h // 2 - 1, base - 3):
                d.rectangle([x, y, end, y + 2], fill=wood, outline=ink)
                d.line([(x + 1, y + 1), (end - 1, y + 1)], fill=mix(wood, white, 0.25))

        def scales(self, d, x, base):
            """Balanza de platillos: pesa si se cumplen los requisitos."""
            self.shadow(d, x - 7, x + 7, base)
            d.rectangle([x - 6, base - 2, x + 6, base - 1], fill=tube, outline=ink)
            d.line([(x, base - 14), (x, base - 2)], fill=ink, width=3)
            d.line([(x, base - 13), (x, base - 3)], fill=tube)
            d.line([(x - 13, base - 14), (x + 13, base - 12)], fill=ink, width=3)
            d.line([(x - 12, base - 14), (x + 12, base - 12)], fill=(240, 176, 110))
            for sx, dy, color in ((-12, 0, 'n'), (12, 2, 'r')):
                px, py = x + sx, base - 13 + dy
                d.line([(px, py), (px - 5, py + 7)], fill=steel)
                d.line([(px, py), (px + 5, py + 7)], fill=steel)
                d.ellipse([px - 2, py + 3, px + 2, py + 7], fill=pal[color], outline=ink)
                d.chord([px - 6, py + 2, px + 6, py + 10], 0, 180, fill=tube, outline=ink)

        def tome(self, d, x, base):
            """Recetario abierto."""
            self.shadow(d, x - 12, x + 12, base)
            d.polygon([(x - 13, base - 8), (x, base - 6), (x + 13, base - 8), (x + 13, base - 1), (x - 13, base - 1)],
                      fill=pal['R'], outline=ink)
            for s in (-1, 1):
                d.polygon([(x, base - 7), (x + 11 * s, base - 10), (x + 11 * s, base - 4), (x, base - 2)], fill=cream,
                          outline=mix(cream, ink, 0.5))
                for y in (7, 5):
                    d.line([(x + 3 * s, base - y), (x + 9 * s, base - y - 1)], fill=pal['C'])
            d.point([(x - 6, base - 6), (x - 5, base - 7), (x + 6, base - 6)], fill=pal['p'])

        def herbs(self, d, x, y, color):
            """Manojo de hierbas colgado."""
            d.line([(x, y), (x, y + 4)], fill=pal['C'])
            for dx in (-3, -1, 1, 3):
                d.line([(x, y + 5), (x + dx, y + 13)], fill=pal['N'])
                d.point([(x + dx - 1, y + 9), (x + dx + 1, y + 11), (x + dx, y + 12)], fill=pal['n'])
                d.rectangle([x + dx, y + 13, x + dx + 1, y + 14], fill=pal[color])
            d.rectangle([x - 1, y + 4, x + 1, y + 6], fill=pal['r'])

        def burner(self, d, x, base):
            """Mechero con su llama."""
            d.rectangle([x - 4, base - 4, x + 4, base - 1], fill=(92, 96, 108), outline=ink)
            d.polygon([(x - 4, base - 5), (x - 3, base - 9), (x, base - 13), (x + 3, base - 9), (x + 4, base - 5)],
                      fill=pal['o'], outline=pal['R'])
            d.polygon([(x - 1, base - 5), (x, base - 9), (x + 1, base - 5)], fill=(255, 232, 140))

        def still(self, d, x, base):
            """Alambique: retorta al fuego, capitel de cobre y serpentín hasta el matraz que recoge; 72 × 60."""
            pipe = [(x + 4, base - 53), (x + 20, base - 53), (x + 42, base - 34), (x + 42, base - 21)]
            for color, w in ((ink, 6), (tube, 4)):
                d.line(pipe, fill=color, width=w, joint='curve')
            d.line([(x + 5, base - 54), (x + 20, base - 54), (x + 41, base - 36)], fill=(240, 176, 110))
            for px, py in ((x + 20, base - 53), (x + 42, base - 33)):
                d.ellipse([px - 4, py - 4, px + 4, py + 4], fill=tube, outline=ink)
                d.point((px - 1, py - 1), fill=(250, 206, 150))
            self.flask(d, x + 42, base, pal['n'], 9, 6)
            self.burner(d, x, base)
            for s in (-1, 1):
                d.line([(x + 11 * s, base - 17), (x + 14 * s, base - 1)], fill=ink, width=2)
            d.ellipse([x - 15, base - 44, x + 15, base - 14], fill=glass, outline=ink)
            d.chord([x - 14, base - 43, x + 14, base - 15], 0, 180, fill=pal['p'])
            d.line([(x - 13, base - 29), (x + 13, base - 29)], fill=mix(pal['p'], white, 0.5))
            for bx, by, r in ((-6, 23, 1), (3, 20, 2), (8, 25, 1), (-2, 26, 1), (-9, 32, 1), (5, 34, 1)):
                d.ellipse([x + bx - r, base - by - r, x + bx + r, base - by + r], fill=mix(pal['p'], white, 0.6))
            d.arc([x - 11, base - 40, x + 6, base - 20], 165, 245, fill=white)
            d.line([(x - 15, base - 16), (x + 15, base - 16)], fill=ink, width=2)
            d.rectangle([x - 4, base - 49, x + 4, base - 42], fill=glass, outline=ink)
            d.pieslice([x - 8, base - 60, x + 8, base - 42], 180, 360, fill=tube, outline=ink)
            d.rectangle([x - 8, base - 51, x + 8, base - 49], fill=(240, 176, 110), outline=ink)
            d.line([(x - 5, base - 55), (x - 3, base - 57)], fill=(250, 206, 150))

        # ---- muebles

        def counter(self, d, y0, y1):
            """Mesa de mármol veteado, con canto de cobre."""
            d.rectangle([4, y0, width - 5, y1], fill=marble, outline=self.edge)
            d.line([(5, y0 + 1), (width - 6, y0 + 1)], fill=mix(marble, white, 0.7))
            for k, x in enumerate(range(10, width - 20, 23)):
                y = y0 + 4 + (k * 5) % 9
                d.line([(x, y), (x + 5, y + 2), (x + 9, y + 1), (x + 14, y + 3)], fill=mix(marble, ink, 0.14))
            d.line([(5, y1 - 1), (width - 6, y1 - 1)], fill=tube)

        def shelf(self, d, x0, x1, y):
            """Balda de madera; y = donde se apoyan las cosas."""
            d.rectangle([x0, y, x1, y + 2], fill=wood, outline=self.edge)
            d.line([(x0 + 1, y + 1), (x1 - 1, y + 1)], fill=mix(wood, white, 0.3))
            for x in (x0 + 3, x1 - 3):
                d.line([(x, y + 3), (x, y + 5)], fill=self.edge)

        def redraw(self, d, icons_here, first):
            """La mesa tapa las placas de su fila: se vuelven a dibujar encima."""
            for i, kind in icons_here.items():
                if i >= first:
                    cx, cy = m.center(i)
                    self.tile(d, cx, cy, mj.ICON_COLORS.get(kind) or self.accent)
                    mj.ICONS[kind](d, cx, cy)

        # ---- escenas

        def banner(self, d, y0, y1):
            base = y1 - 2
            self.shelf(d, 6, width - 7, base)
            for k, color in enumerate(('R', 'T', 'Y')):
                self.jar(d, 15 + k * 13, base, pal[color], 13)
            self.flask(d, 56, base, pal['n'], 4, 3)
            self.cone(d, 70, base, pal['o'])
            self.jar(d, 86, base, pal['P'], 11)
            self.jar(d, 99, base, pal['N'], 13)
            self.flask(d, 114, base, pal['r'], 4, 3)
            self.cone(d, 128, base, pal['t'])
            for k, color in enumerate(('b', 'R')):
                self.jar(d, 145 + k * 13, base, pal[color], 11 + k * 2)

        def finish(self, d, rows, content, icons_here, sockets):
            last = 17 + (rows - 1) * 18
            base = last + 15
            self.counter(d, last, last + 17)
            self.redraw(d, icons_here, (rows - 1) * 9)
            if self.menu == 'browser':
                self.flask(d, 53, base, pal['t'], 5, 2)
                self.cone(d, 69, base, pal['r'])
                self.mortar(d, 108, base)
                self.jar(d, 126, base, pal['T'], 13)
                self.flask(d, 141, base, pal['p'], 5, 2)
            elif self.menu == 'editor':
                self.shelf(d, 8, 84, last - 58)
                for k, color in enumerate(('T', 'R')):
                    self.jar(d, 17 + k * 13, last - 58, pal[color], 12)
                self.flask(d, 46, last - 58, pal['y'], 4, 2)
                self.cone(d, 60, last - 58, pal['n'])
                self.jar(d, 76, last - 58, pal['P'], 12)
                self.redraw(d, icons_here, 9)
                self.still(d, 112, last + 1)
                self.herbs(d, 12, last - 35, 'p')
                self.rack(d, 21, last + 1, 'rynt', 24, 7, (0.7, 0.45, 0.8, 0.55))
                self.mortar(d, 77, last + 1)
                self.tome(d, 23, base)
                self.jar(d, 47, base, pal['N'], 13)
                self.cone(d, 62, base, pal['o'])
                self.flask(d, 111, base, pal['r'], 5, 2)
                self.rack(d, 122, base, 'pt', 14, 5, (0.5, 0.8))
            elif self.menu == 'components':
                self.mortar(d, 16, base)
                self.rack(d, 27, base, 'royn', 14, 5, (0.8, 0.5, 0.7, 0.4))
                self.flask(d, 71, base, pal['p'], 5, 2)
                self.tome(d, 113, base)
                self.cone(d, 138, base, pal['t'])
            elif self.menu == 'conditions':
                self.scales(d, 26, base)
                self.jar(d, 54, base, pal['T'], 13)
                self.flask(d, 69, base, pal['y'], 5, 2)
                self.tome(d, 113, base)
                self.jar(d, 137, base, pal['R'], 13)
            elif self.menu == 'stacking':
                # Cuatro tubos cada vez más llenos: las cargas que se acumulan.
                self.rack(d, 105, last + 1, 'nnyr', 46, 11, (0.25, 0.5, 0.75, 1))
                self.herbs(d, 14, last - 52, 'y')
                self.herbs(d, 28, last - 52, 'p')
                self.mortar(d, 19, last + 1)
                self.cone(d, 82, last + 1, pal['o'])
                self.flask(d, 52, last + 1, pal['t'], 6, 3)
                self.tome(d, 24, base)
                self.jar(d, 52, base, pal['P'], 13)
                self.flask(d, 68, base, pal['r'], 5, 2)
                self.scales(d, 104, base)
                self.jar(d, 134, base, pal['N'], 13)

        def frame_border(self, d, h):
            """Tubo de cobre alrededor, con abrazaderas y codos."""
            w = width - 1
            shine, shade = (242, 178, 116), (132, 68, 42)
            for box, (a, b), (c, e) in (
                    ([0, 0, w, 3], (1, 1), (2, 2)), ([0, h - 4, w, h - 1], (h - 3, h - 3), (h - 2, h - 2))):
                d.rectangle(box, fill=tube, outline=ink)
                d.line([(1, a), (w - 1, b)], fill=shine)
                d.line([(1, c), (w - 1, e)], fill=shade)
            for x0 in (0, w - 3):
                d.rectangle([x0, 0, x0 + 3, h - 1], fill=tube, outline=ink)
                d.line([(x0 + 1, 1), (x0 + 1, h - 2)], fill=shine)
                d.line([(x0 + 2, 1), (x0 + 2, h - 2)], fill=shade)
            for x in range(30, w - 20, 29):
                for y in (0, h - 4):
                    d.rectangle([x, y, x + 3, y + 3], fill=steel, outline=ink)
            for y in range(34, h - 24, 34):
                for x in (0, w - 3):
                    d.rectangle([x, y, x + 3, y + 3], fill=steel, outline=ink)
            for x, y in ((0, 0), (w - 6, 0), (0, h - 7), (w - 6, h - 7)):
                d.rectangle([x, y, x + 6, y + 6], fill=tube, outline=ink)
                d.rectangle([x + 2, y + 2, x + 4, y + 4], fill=steel, outline=ink)
                d.line([(x + 1, y + 1), (x + 5, y + 1)], fill=shine)

    mj.FAMILIES['botica'] = Botica()
    mj.ICONS.update(icons)
    return mj.FAMILIES['botica']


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
    family = apothecary(m, mj, tools)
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
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'effects' / 'arte' / 'menus.png')
