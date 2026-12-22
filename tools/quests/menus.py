"""Fondos dibujados de los menús de RPGRoll-Quests, dentro del pack del jar (namespace rpgroll_quests).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Dungeons, con
una familia propia, «tablón»: el corcho del tablón de anuncios de la taberna, con encargos clavados con chinchetas,
cordel rojo entre ellos y un mostrador de madera abajo. La placa del título es oscura porque los títulos van en dorado.
`menus.pack: auto` los usa donde haya SackResourcePack.

Por menú: contenido (huecos; el ítem real va encima), iconos (placa con su dibujo; en Java el ítem pasa a «invisible» con
QuestsMenus.button y conserva nombre y lore) y huecos (placa sin icono; el ítem se ve porque cambia). Las casillas son las
constantes *_SLOT de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I tools/quests/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import random
import sys
from pathlib import Path

NS = 'rpgroll_quests'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'quests' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

LIST = list(range(36))

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'browser': ('tablon', 5, LIST, {40: 'mas', 44: 'cerrar'}, []),
    'editor': ('tablon', 5, list(range(27, 36)),
               {10: 'etiqueta', 11: 'libro', 12: 'diana', 14: 'reloj', 15: 'nivel', 19: 'monedas', 20: 'experiencia',
                40: 'mas', 44: 'volver'}, [13]),
    'regions': ('tablon', 5, LIST, {40: 'mas', 44: 'cerrar'}, []),
    'region': ('tablon', 3, [], {10: 'mundo', 11: 'minimo', 12: 'maximo', 13: 'volumen', 26: 'volver'}, []),
}

# Iconos a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'nivel': ['......y......', '.....yyy.....', '....yyyyy....', '...yyyYyyy...', '..yyyY.Yyyy..', '.yyyY...Yyyy.',
              '.YYY..n..YYY.', '.....nnn.....', '....nnnnn....', '...nnnNnnn...', '..nnnN.Nnnn..', '.NNN.....NNN.'],
    'experiencia': ['.....bbb.....', '.....BBB.....', '.....gwg.....', '....gwwng....', '...gwnnnNg...', '..gwnnynnNg..',
                    '..gnnyyynNg..', '..gnyywyyNg..', '..gnnyyynNg..', '..gNnnynnNg..', '...gNNNNNg...', '....ggggg....'],
    'volumen': ['......t......', '....ttttt....', '..ttttttttt..', 'ttttttttttttt', 'tTttttttttTTT', 'tttTtttTTTTTT',
                'tttttTTTTTTTT', 'ttttttTTTTTTT', 'ttttttTTTTTTT', 'ttttttTTTTTTT', '..ttttTTTTT..', '....ttTTT....'],
}


def pin(color, shade):
    """Una chincheta de color clavada en la esquina de una región a trazos."""
    rows = [['.'] * 13 for _ in range(13)]
    for i in range(3, 13, 2):
        for r, c in ((i, 3), (3, i), (12, i), (i, 12)):
            rows[r][c] = 'G'
    for r, line in enumerate(['.xxx.', 'xwwxX', 'xwxxX', 'xxxXX', '.XXX.']):
        for c, ch in enumerate(line):
            if ch != '.':
                rows[r][c] = {'x': color, 'X': shade, 'w': 'w'}[ch]
    return [''.join(r) for r in rows]


SPRITES['minimo'] = pin('r', 'R')
SPRITES['maximo'] = [row[::-1] for row in reversed(pin('n', 'N'))]


def board(m, mj, tools):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width, pal = m.INK, m.WHITE, m.mix, m.W, tools.PALETTE
    cork, wood, brass, string = (184, 138, 90), (112, 72, 44), (222, 172, 78), (196, 48, 48)
    icons = {name: tools.sprite(rows) for name, rows in {**tools.SPRITES, **SPRITES}.items()}

    class Tablon(mj.Family):
        name = 'tablon'
        base, light, dark, edge = cork, (172, 118, 74), (70, 42, 26), (30, 20, 18)
        slot_fill, slot_shadow, slot_light = (54, 40, 34), (28, 20, 18), (222, 182, 132)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = pal['c'], (30, 20, 18), brass
        tile_face, tile_rim = (44, 32, 30), brass
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            """Corcho: motas claras y oscuras sobre un tono cálido."""
            d.rectangle([x0, y0, x1, y1], fill=cork)
            rnd = random.Random(f'{self.menu}{y0}')
            px = d._image.load()
            for _ in range((x1 - x0) * (y1 - y0) // 7):
                x, y = rnd.randint(x0, x1), rnd.randint(y0, y1)
                tone = mix(cork, *rnd.choice(((white, 0.16), (ink, 0.14), (ink, 0.26), ((214, 120, 60), 0.3))))
                for k in range(rnd.choice((1, 1, 2))):
                    if x + k <= x1:
                        px[x + k, y] = (*tone, 255)

        def pill(self, d, x1):
            face = (52, 34, 30)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=brass)

        # ---- piezas del tablón

        def tack(self, d, x, y, color=pal['r']):
            d.rectangle([x - 1, y - 1, x + 1, y + 1], fill=color, outline=mix(color, ink, 0.55))
            d.point((x, y), fill=mix(color, white, 0.6))

        def note(self, d, x0, y0, x1, y1, paper=pal['c'], lines=()):
            """Papel clavado, con sombra y una esquina doblada; lines = largos de los renglones."""
            d.rectangle([x0 + 1, y0 + 1, x1 + 1, y1 + 1], fill=mix(cork, ink, 0.45))
            d.rectangle([x0, y0, x1, y1], fill=paper, outline=mix(paper, ink, 0.45))
            d.polygon([(x1, y1), (x1 - 3, y1), (x1, y1 - 3)], fill=mix(paper, ink, 0.3))
            for k, length in enumerate(lines):
                y = y0 + 4 + k * 3
                d.line([(x0 + 3, y), (x0 + 3 + length, y)], fill=mix(paper, ink, 0.45))

        def thread(self, d, points, sag=0):
            for a, b in zip(points, points[1:]):
                if sag:
                    self.thread(d, [a, ((a[0] + b[0]) // 2, (a[1] + b[1]) // 2 + sag), b])
                    continue
                d.line([(a[0], a[1] + 1), (b[0], b[1] + 1)], fill=mix(cork, ink, 0.4))
                d.line([a, b], fill=string)

        def seal(self, d, cx, cy):
            d.polygon([(cx - 4, cy + 2), (cx - 5, cy + 8), (cx - 2, cy + 6), (cx, cy + 8), (cx, cy + 2)], fill=(150, 34, 40))
            d.polygon([(cx + 4, cy + 2), (cx + 5, cy + 8), (cx + 2, cy + 6), (cx, cy + 8), (cx, cy + 2)], fill=(176, 42, 46))
            d.ellipse([cx - 5, cy - 5, cx + 5, cy + 5], fill=pal['r'], outline=pal['R'])
            d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], outline=mix(pal['r'], white, 0.35))
            d.point([(cx, cy - 1), (cx, cy), (cx - 1, cy), (cx + 1, cy)], fill=pal['c'])

        def banner(self, d, y0, y1):
            """Fila de encargos clavados y unidos con cordel; la región lleva trozos de mapa."""
            if self.menu == 'region':
                self.map_strip(d, y0, y1)
                return
            self.note(d, 8, y0 + 1, 30, y1 - 2, lines=(14, 10, 13))
            self.note(d, 38, y0 + 2, 54, y1 - 1, (226, 206, 160))
            icons['calavera'](d, 46, y0 + 9)
            self.note(d, 62, y0 + 1, 88, y1 - 3, (214, 226, 220), (18, 20, 9))
            self.note(d, 97, y0 + 2, 113, y1 - 1, (226, 206, 160))
            icons['espada'](d, 105, y0 + 9)
            self.note(d, 121, y0 + 1, 141, y1 - 2, (244, 222, 170), (13, 9, 12))
            self.note(d, 149, y0 + 2, 167, y1 - 1)
            self.seal(d, 159, y0 + 8)
            tacks = [(19, y0 + 2), (46, y0 + 2), (75, y0 + 2), (105, y0 + 2), (131, y0 + 2), (151, y0 + 4)]
            self.thread(d, tacks, 3)
            for k, (x, y) in enumerate(tacks):
                self.tack(d, x, y, (pal['r'], pal['y'], pal['t'])[k % 3])

        def map_strip(self, d, y0, y1):
            """Mapa largo desenrollado: costa, río, bosque y montañas."""
            x0, x1 = 9, width - 10
            self.note(d, x0, y0 + 1, x1, y1 - 1)
            sea = (122, 178, 190)
            d.polygon([(x0 + 2, y0 + 3), (44, y0 + 3), (38, y0 + 7), (43, y0 + 11), (36, y1 - 3), (x0 + 2, y1 - 3)], fill=sea,
                      outline=mix(sea, ink, 0.4))
            for x, y in ((16, 5), (26, 8), (18, 11), (31, 5)):
                d.line([(x, y0 + y), (x + 2, y0 + y)], fill=mix(sea, white, 0.5))
            for x in (52, 57, 62, 55, 60):
                y = y0 + (10 if x in (55, 60) else 6)
                d.polygon([(x, y - 3), (x + 2, y + 1), (x - 2, y + 1)], fill=pal['N'])
            d.line([(76, y0 + 2), (79, y0 + 6), (74, y0 + 9), (78, y1 - 2)], fill=sea, width=2)
            for x, h in ((98, 6), (105, 9), (113, 7)):
                d.polygon([(x - h, y0 + 12), (x, y0 + 12 - h), (x + h, y0 + 12)], fill=pal['C'], outline=pal['B'])
                d.line([(x, y0 + 13 - h), (x + 1, y0 + 14 - h)], fill=white)
            d.rectangle([130, y0 + 7, 138, y0 + 12], fill=pal['G'], outline=pal['d'])
            for x in (130, 134, 138):
                d.point((x, y0 + 6), fill=pal['d'])
            d.point([(134, y0 + 11), (134, y0 + 12)], fill=ink)
            for x in range(84, 128, 4):
                d.point((x, y0 + 13), fill=pal['r'])
            cx, cy = 156, y0 + 8
            d.polygon([(cx, cy - 5), (cx + 2, cy), (cx, cy + 5), (cx - 2, cy)], fill=pal['r'], outline=pal['R'])
            d.polygon([(cx - 5, cy), (cx, cy - 1), (cx + 5, cy), (cx, cy + 1)], fill=pal['B'])
            for x, color in ((12, pal['r']), (width - 13, pal['n'])):
                self.tack(d, x, y0 + 3, color)

        # ---- mostrador

        def counter(self, d, y0):
            """Tablero de madera de la última fila."""
            y1 = y0 + 17
            d.rectangle([4, y0, width - 5, y1], fill=wood, outline=self.edge)
            d.line([(5, y0 + 1), (width - 6, y0 + 1)], fill=mix(wood, white, 0.28))
            d.line([(5, y1 - 1), (width - 6, y1 - 1)], fill=mix(wood, ink, 0.45))
            rnd = random.Random(self.menu)
            for y in (y0 + 6, y0 + 11):
                d.line([(5, y), (width - 6, y)], fill=mix(wood, ink, 0.22))
            for _ in range(26):
                x, y = rnd.randint(6, width - 16), y0 + rnd.choice((3, 4, 8, 9, 13, 14))
                d.line([(x, y), (x + rnd.randint(3, 8), y)], fill=mix(wood, ink, 0.12))

        def shadow(self, d, x0, x1, y):
            d.line([(x0, y), (x1, y)], fill=mix(wood, ink, 0.5))

        def quill(self, d, x, base):
            """Tintero con pluma."""
            self.shadow(d, x - 5, x + 6, base)
            d.rectangle([x - 4, base - 6, x + 3, base - 1], fill=(56, 70, 116), outline=ink)
            d.rectangle([x - 2, base - 8, x + 1, base - 6], fill=(96, 114, 168), outline=ink)
            d.point((x - 3, base - 4), fill=(150, 168, 214))
            for k in range(7):
                d.line([(x + 1 + k, base - 8 - k), (x + 3 + k, base - 7 - k)], fill=pal['w'] if k % 3 else pal['g'])

        def scrolls(self, d, x, base):
            """Rollos apilados, con su cinta."""
            self.shadow(d, x - 12, x + 12, base)
            for cx, cy in ((x - 6, base - 3), (x + 6, base - 3), (x, base - 8)):
                d.rectangle([cx - 6, cy - 2, cx + 5, cy + 2], fill=pal['c'], outline=mix(pal['C'], ink, 0.5))
                d.line([(cx - 5, cy + 1), (cx + 4, cy + 1)], fill=pal['C'])
                d.rectangle([cx + 3, cy - 2, cx + 6, cy + 2], fill=pal['C'], outline=mix(pal['C'], ink, 0.5))
                d.line([(cx - 2, cy - 1), (cx - 2, cy + 1)], fill=pal['r'])

        def candle(self, d, x, base):
            px = d._image.load()
            for y in range(base - 15, base):
                for xx in range(x - 11, x + 12):
                    t = 1 - ((xx - x) ** 2 + (y - base + 11) ** 2) ** 0.5 / 11
                    if t > 0:
                        px[xx, y] = (*mix(px[xx, y][:3], (255, 190, 96), 0.5 * (1 + int(t * 3)) / 3), 255)
            d.rectangle([x - 4, base - 2, x + 4, base - 1], fill=brass, outline=ink)
            d.rectangle([x - 2, base - 8, x + 1, base - 2], fill=pal['c'], outline=mix(pal['C'], ink, 0.5))
            d.polygon([(x - 2, base - 10), (x, base - 14), (x + 1, base - 10)], fill=(255, 226, 120), outline=(226, 110, 40))

        def compass(self, d, x, base):
            self.shadow(d, x - 6, x + 6, base)
            d.ellipse([x - 7, base - 14, x + 7, base], fill=brass, outline=ink)
            d.ellipse([x - 5, base - 12, x + 5, base - 2], fill=pal['c'], outline=mix(brass, ink, 0.5))
            d.line([(x, base - 7), (x + 3, base - 10)], fill=pal['r'], width=2)
            d.line([(x, base - 7), (x - 3, base - 4)], fill=pal['d'])

        def spyglass(self, d, x, base):
            self.shadow(d, x - 13, x + 12, base)
            for a, b, h, color in ((-13, -5, 2, brass), (-5, 4, 3, wood), (4, 12, 4, brass)):
                tone = mix(color, white, 0.12)
                d.rectangle([x + a, base - 5 - h, x + b, base - 5 + h], fill=tone, outline=ink)
                d.line([(x + a + 1, base - 4 - h), (x + b - 1, base - 4 - h)], fill=mix(tone, white, 0.5))
            d.line([(x + 12, base - 8), (x + 12, base - 2)], fill=pal['t'])

        def tacks(self, d, x, base):
            """Cajita de chinchetas."""
            self.shadow(d, x - 9, x + 9, base)
            for k, color in enumerate((pal['r'], pal['y'], pal['t'], pal['n'])):
                self.tack(d, x - 6 + k * 4, base - 8 + k % 2, color)
            d.rectangle([x - 9, base - 6, x + 9, base - 1], fill=mix(wood, white, 0.2), outline=ink)
            d.line([(x - 8, base - 5), (x + 8, base - 5)], fill=mix(wood, white, 0.45))

        # ---- piezas propias de cada menú

        def route(self, d, x0, y0, x1, y1):
            """Tira de papel con el camino de la misión: de la aldea a la recompensa, etapa a etapa."""
            self.note(d, x0, y0, x1, y1)
            cy = (y0 + y1) // 2
            stops = [('casa', x0 + 12), ('espada', x0 + 38), ('cueva', x0 + 65), ('cofre', x1 - 11)]
            for (_, a), (_, b) in zip(stops, stops[1:]):
                for n, x in enumerate(range(a + 9, b - 7, 3)):
                    d.point((x, cy + (0, 1, 1, 0, -1, -1)[n % 6]), fill=pal['r'])
            x = stops[0][1]
            d.rectangle([x - 5, cy, x + 5, cy + 5], fill=pal['b'], outline=pal['B'])
            d.polygon([(x - 7, cy), (x, cy - 6), (x + 7, cy)], fill=pal['r'], outline=pal['R'])
            d.rectangle([x - 1, cy + 2, x + 1, cy + 5], fill=pal['B'])
            icons['espada'](d, stops[1][1], cy)
            x = stops[2][1]
            d.pieslice([x - 8, cy - 6, x + 8, cy + 17], 180, 360, fill=pal['G'], outline=pal['d'])
            d.pieslice([x - 4, cy - 1, x + 4, cy + 11], 180, 360, fill=ink)
            icons['cofre'](d, stops[3][1], cy)

        def terrain(self, d, x0, y0, x1, y1):
            """La región sobre un mapa: dos chinchetas y el cordel que cierra el recinto."""
            self.note(d, x0, y0, x1, y1, (178, 196, 128))
            rnd = random.Random('region')
            for _ in range(26):
                x, y = rnd.randint(x0 + 2, x1 - 3), rnd.randint(y0 + 2, y1 - 3)
                d.point((x, y), fill=(146, 170, 104))
            d.line([(x0 + 1, y1 - 9), (x0 + 12, y1 - 7), (x0 + 20, y1 - 10), (x0 + 30, y1 - 5), (x0 + 32, y1 - 1)],
                   fill=(110, 170, 196), width=2)
            a, b, c, e = x0 + 9, y0 + 6, x1 - 9, y1 - 6
            self.thread(d, [(a, b), (c, b), (c, e), (a, e), (a, b)])
            cx = (a + c) // 2 + 4
            d.rectangle([cx - 4, b + 7, cx + 5, e - 3], fill=pal['c'], outline=pal['B'])
            d.polygon([(cx - 6, b + 7), (cx, b + 2), (cx + 1, b + 2), (cx + 7, b + 7)], fill=pal['r'], outline=pal['R'])
            for x in (a + 5, a + 10):
                d.polygon([(x, b + 3), (x + 3, b + 9), (x - 3, b + 9)], fill=pal['N'], outline=(36, 84, 44))
            self.tack(d, a, b, pal['r'])
            self.tack(d, c, e, pal['n'])

        def redraw(self, d, icons_here, first):
            """El mostrador tapa las placas de su fila: se vuelven a dibujar encima."""
            for i, kind in icons_here.items():
                if i >= first:
                    cx, cy = m.center(i)
                    self.tile(d, cx, cy, mj.ICON_COLORS.get(kind) or self.accent)
                    mj.ICONS[kind](d, cx, cy)

        def finish(self, d, rows, content, icons_here, sockets):
            if rows == 5:
                y0 = 17 + 4 * 18
                base = y0 + 15
                self.counter(d, y0)
                self.redraw(d, icons_here, 36)
                if self.menu == 'regions':
                    self.compass(d, 18, base)
                    self.spyglass(d, 50, base)
                    self.tacks(d, 110, base)
                    self.scrolls(d, 135, base)
                else:
                    self.quill(d, 16, base)
                    self.scrolls(d, 47, base)
                    self.candle(d, 115, base)
                    self.tacks(d, 137, base)
            if self.menu == 'editor':
                self.route(d, 65, 17 + 2 * 18 + 1, width - 9, 17 + 3 * 18 - 3)
                self.note(d, 137, 17 + 18 + 1, width - 9, 17 + 2 * 18 - 3, (244, 222, 170), (10, 7, 9))
                d.rectangle([157, 17 + 18 + 3, 160, 17 + 18 + 9], fill=pal['r'], outline=pal['R'])
                d.rectangle([157, 17 + 18 + 11, 160, 17 + 18 + 13], fill=pal['r'], outline=pal['R'])
                self.tack(d, 140, 17 + 18 + 2, pal['t'])
            elif self.menu == 'region':
                self.terrain(d, 7 + 5 * 18 + 2, 17 + 18 + 1, 7 + 8 * 18 - 4, 17 + 3 * 18 - 3)
                self.note(d, 14, 17 + 2 * 18 + 3, 44, 17 + 3 * 18 - 3, lines=(22, 16, 20))
                self.tack(d, 29, 17 + 2 * 18 + 4, pal['y'])
                self.note(d, 52, 17 + 2 * 18 + 4, 76, 17 + 3 * 18 - 3, (214, 226, 220), (15, 11, 13))
                self.tack(d, 64, 17 + 2 * 18 + 5, pal['t'])
                self.thread(d, [(30, 17 + 2 * 18 + 4), (63, 17 + 2 * 18 + 5)], 3)

        def frame_border(self, d, h):
            """Marco de madera con cantoneras de latón."""
            for k, tone in enumerate((ink, mix(wood, white, 0.22), wood, mix(wood, ink, 0.4))):
                d.rectangle([k, k, width - 1 - k, h - 1 - k], outline=tone)
            for x, y, sx, sy in ((1, 1, 1, 1), (width - 2, 1, -1, 1), (1, h - 2, 1, -1), (width - 2, h - 2, -1, -1)):
                d.polygon([(x, y), (x + 8 * sx, y), (x + 8 * sx, y + 2 * sy), (x + 2 * sx, y + 2 * sy),
                           (x + 2 * sx, y + 8 * sy), (x, y + 8 * sy)], fill=mix(brass, ink, 0.12))
                d.point((x + sx, y + sy), fill=white)

    mj.FAMILIES['tablon'] = Tablon()
    mj.ICONS.update(icons)
    return mj.FAMILIES['tablon']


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
    tools.SPRITES['mundo'] = load('worldforge_menus', ROOT / 'tools' / 'worldforge' / 'menus.py').SPRITES['mundo']
    family = board(m, mj, tools)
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
    tools.preview(images, Path(preview_file), scale=3, cols=2)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'quests' / 'arte' / 'menus.png')
