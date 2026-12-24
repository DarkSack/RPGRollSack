"""Fondos dibujados de los menús de RPGRoll-Furniture, dentro del pack del jar (namespace rpgroll_furniture).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Crates, con
cuatro familias propias: «sala» (el catálogo), «taller» (el carpintero), «cajonera» (los muebles que guardan, de 1 a 6
filas) y «papelera» (de 1 a 6 filas). La placa del título es clara en todas: los títulos de los almacenes los escribe cada
servidor (&8, &6...) para el gris de un cofre normal. `menus.pack: auto` los usa donde haya SackResourcePack.

Los botones de abajo (previous, next, back, help) van en un ítem con su placa: cambian con el menú abierto.

Desde la raíz del repo:

    python -I tools/furniture/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]

infra/muebles/construir.py regenera el resto del pack y no toca las carpetas menus/.
"""
import importlib.util
import sys
from pathlib import Path

NS = 'rpgroll_furniture'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'furniture' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS
NAV_SLOTS = (45, 49, 53)

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'catalogo': ('sala', 6, list(range(45)), {}, []),
    'carpintero': ('taller', 6, list(range(45)), {}, []),
    **{f'almacen_{rows}': ('cajonera', rows, list(range(rows * 9)), {}, []) for rows in range(1, 7)},
    **{f'papelera_{rows}': ('papelera', rows, list(range(rows * 9)), {}, []) for rows in range(1, 7)},
}

# Piezas a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    # Muebles, sobre el suelo del catálogo.
    'sillon': ['...rrrrrrr...', '..rrrrrrrrr..', '..rrRrrrRrr..', '..rrrrrrrrr..', 'rrrrrrrrrrrrr', 'rrRrrrrrrrRrr',
               'rrRcccccccRrr', 'rrRcccccccRrr', 'rrRRRRRRRRRrr', 'RRRRRRRRRRRRR', '.bB.......bB.'],
    'lampara': ['...yyyyy...', '..yywwwyy..', '..ywwwwwy..', '.yywwwwwyy.', '.YYYYYYYYY.', '.....G.....', '.....G.....',
                '.....G.....', '.....G.....', '.....G.....', '.....G.....', '...GGGGG...'],
    'mesa': ['....nrn......', '....rnr......', '.....t.......', 'bbbbbbbbbbbbb', 'bccccccccccbb', 'BBBBBBBBBBBBB', '.bB.......bB.',
             '.bB.......bB.', '.bB.......bB.', '.bB.......bB.'],
    'planta': ['....n...n..', '.nn.nn.nN..', '..nnnnnN.n.', 'nn.nnNnnnn.', '.nnnnNnnN..', '..NnnNnN...', '....NN.....',
               '.ooooooooo.', '..rrrrrrr..', '..rrrrrrR..', '...rrrrR...'],
    'estante': ['bbbbbbbbbbb', 'brtyrntrpyb', 'brtyrntrpyb', 'brtyrntrpyb', 'bBBBBBBBBBb', 'bnypr..tynb', 'bnyprtr.ynb',
                'bnyprtryynb', 'bBBBBBBBBBb', 'bwwbrtynprb', 'bwwbrtynprb', 'bBBBBBBBBBb', 'bB.......Bb'],
    'reloj': ['...bbbbb...', '..bbbbbbb..', '.bbwwwwwbb.', '.bbwwkwwbb.', '.bbwwkkwbb.', '.bbwwwwwbb.', '..bbbbbbb..',
              '..bB.y.Bb..', '..bB.y.Bb..', '..bByyyBb..', '..bB.y.Bb..', '.bbbbbbbbb.', '.BBBBBBBBB.'],
    'silla': ['.bb.......', '.bB.......', '.bbb......', '.bB.......', '.bbb......', '.bB.......', '.ttttttttt', '.bbbbbbbbb',
              '.bB.....bB', '.bB.....bB', '.bB.....bB', '.bB.....bB'],
    'comoda': ['....ppp......', '...pPpPp.....', '....www......', 'bbbbbbbbbbbbb', 'bCCCCCbCCCCCb', 'bCCyCCbCCyCCb',
               'bbbbbbbbbbbbb', 'bCCCCCCCCCCCb', 'bCCCCyyyCCCCb', 'bbbbbbbbbbbbb', '.B.........B.'],
    # Herramientas, sobre el banco del carpintero.
    'sierra': ['bbb..........', 'b.bgg........', 'b.bggggg.....', 'b.bgggggggg..', 'bbbgggggggggg', '.bBGGGGGGGGGG',
               '...k.k.k.k.k.'],
    'martillo': ['..GGGGGGG..', '.gggggggGGG', '.gggggggG..', '....bB.....', '....bB.....', '....bB.....', '....bB.....',
                 '....bB.....', '....bB.....', '....bB.....', '....BB.....'],
    'cepillo': ['.........bb..', '..bb....bbb..', '.bbbb..gGbb..', '..bb..gG.bb..', 'bbbbbbbbbbbbb', 'bCCCCCCCCCCCb',
                'ggggggggggggg'],
    'escuadra': ['gG..........', 'gG..........', 'gG..........', 'gG..........', 'gG..........', 'gG..........', 'bbb.........',
                 'bbbggggggggg', 'bbbGkGGkGGkG', 'BBB.........'],
    'tablas': ['.CccccccccccC', '.CCCCCCCCCCCC', 'CccccccccccC.', 'CCCCCCCCCCCC.', '.bbbbbbbbbbbb', '.BBBBBBBBBBBB', 'CccccccccccC.',
               'CCCCCCCCCCCC.'],
    'bote': ['...ggggg...', '..g.....g..', '.ggtttttgg.', '.gttttttGg.', '.wwwwwwwww.', '.wtwwwwtww.', '.wwtttwwww.', '.wwwwwwwww.',
             '.ggggggggG.', '.GGGGGGGGG.'],
    'cinceles': ['.g...g...g.', '.g...g...g.', '.gG..gG..gG', '.gG..gG..gG', '.yY..yY..yY', '.rR..tT..nN', '.rR..tT..nN',
                 '.rR..tT..nN', '.rR..tT..nN', 'bbbbbbbbbbb', 'BBBBBBBBBBB'],
    'clavos': ['..ggg...ggg.', '...G.....G..', '...G.ggg.G..', '...G..G..G..', '.CCCCCCCCCC.', '.CccccccccC.', '.CcrrrrrrcC.',
               '.CccccccccC.', '.CCCCCCCCCC.'],
    # Lo que asoma en la franja del inventario.
    'ovillo': ['..ppp..', '.pPppp.', 'ppPpPpp', 'pPppPpp', '.pPppP.', '..ppp..'],
    'libros': ['rr.....', 'rRtt.nn', 'rRtTynN', 'rRtTynN', 'rRtTynN', 'rRtTynN'],
    'jarron': ['..nrn..', '...n...', '..www..', '.wtwtw.', '.twtwt.', '..www..'],
    'pano': ['.wwwwwwww.', 'wttttttttw', 'wwwwwwwwww', 'crrrrrrrrc', 'cccccccccc'],
    'corazon': ['.rR.B..', '.rrrcc.', '..rcc..', '...ck..', '..ccr..', '.rrrrr.'],
    'espina': ['w..w.w.w..ww.', 'ww.w.w.w.wkww', '.wwwwwwwwwwww', 'ww.w.w.w.wwww', 'w..w.w.w..ww.'],
    'papel': ['..ww.w.', '.wgwwww', 'wwwgwgw', 'wgwwgww', '.wwgww.', '..ww...'],
    'lata': ['.ggg...', 'gGGGg..', 'rrrrr..', 'rwwwr..', 'rrrrr..', 'ggGgg..'],
    'platano': ['....B....', '...yYy...', '..yyYyy..', '.yy.y.yy.', 'yy..y..yy', 'y..yy...y'],
}
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}
HELP = ['..yyyyy..', '.yyYYYyy.', '.yy...yy.', '......yy.', '.....yy..', '....yy...', '....yy...', '.........', '....yy...',
        '....yy...']

# Lo que hay en la fila de abajo, por columna. Las flechas y el botón de en medio tapan el suyo.
SHELVES = {
    'catalogo': ('sillon', 'lampara', 'mesa', 'reloj', None, 'estante', 'silla', 'comoda', 'planta'),
    'carpintero': ('tablas', 'martillo', 'sierra', 'cinceles', None, 'escuadra', 'bote', 'cepillo', 'clavos'),
}


def families(m, mj, tools, others):
    """Las familias. Van en una función porque heredan del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    gold, gold_light, gold_dark = (232, 186, 88), (255, 232, 160), (150, 98, 40)
    cream, cream_dark = (246, 234, 208), (204, 182, 148)
    steel, steel_light, steel_dark = (140, 148, 156), (202, 210, 216), (78, 84, 94)
    rows_by_name = {k: v for source in (*others, SPRITES) for k, v in source.items()}
    icons = {name: tools.sprite(rows) for name, rows in rows_by_name.items()}

    def title_plate(d, x1, face, edge, mark):
        d.rectangle([4, 4, x1, 15], fill=face, outline=edge)
        d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.5))
        d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.25))
        d.rectangle([5, 5, 6, 14], fill=mark)

    def boards(d, x0, y0, x1, y1, tones, seam, step=8):
        """Tablas tumbadas, con sus juntas."""
        for y in range(y0, y1 + 1):
            tone = tones[(y - y0) // step % len(tones)]
            d.line([(x0, y), (x1, y)], fill=seam if (y - y0) % step == step - 1 else tone)
        for k, y in enumerate(range(y0, y1, step)):
            for x in range(x0 + 14 + k * 37 % 41, x1 - 3, 46):
                d.line([(x, y), (x, min(y1, y + step - 2))], fill=seam)

    def put(d, name, x, base, shadow):
        """Apoya la pieza en `base`."""
        rows = rows_by_name[name]
        half = len(rows[0]) // 2
        d.line([(x - half, base + 1), (x + half, base + 1)], fill=shadow)
        icons[name](d, x, base - len(rows) + len(rows) // 2)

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

    class Sala(mj.Family):
        name = 'sala'
        base, light, dark, edge = (84, 112, 146), (150, 178, 206), (40, 54, 80), (22, 28, 44)
        slot_fill, slot_shadow, slot_light = (42, 54, 78), (24, 32, 50), (124, 152, 184)
        plate, plate_edge, accent = cream, (22, 28, 44), gold
        tile_face, tile_rim = (30, 40, 60), gold
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            if y0 > 1:
                self.floor(d, x0, y0, x1, y1)
                return
            # Papel pintado: rayas anchas con un hilo claro.
            for x in range(x0, x1 + 1):
                k = (x - x0) % 12
                d.line([(x, y0), (x, y1)], fill=(110, 138, 170) if k == 6 else (78, 104, 138) if k < 6 else self.base)

        def floor(self, d, x0, y0, x1, y1):
            boards(d, x0, y0, x1, y1, ((168, 112, 68), (178, 120, 74), (158, 104, 62)), (108, 66, 42))

        def pill(self, d, x1):
            title_plate(d, x1, self.plate, self.edge, (74, 110, 160))

        def decorate(self, d, rows, content):
            last = 17 + (rows - 1) * 18
            d.rectangle([4, last + 1, width - 5, last + 11], fill=self.base)
            d.line([(4, last + 9), (width - 5, last + 9)], fill=cream)
            d.line([(4, last + 10), (width - 5, last + 10)], fill=cream_dark)
            self.floor(d, 4, last + 11, width - 5, last + 17)
            for col, name in enumerate(SHELVES[self.menu]):
                if name:
                    put(d, name, 16 + col * 18, last + 15, (104, 62, 40))

        def frame_border(self, d, h):
            """Marco de cuadro: moldura crema con cantoneras doradas."""
            box(d, h, cream, white, cream_dark)
            for x in range(16, width - 14, 8):
                for y in (1, h - 3):
                    d.line([(x, y + 1), (x + 3, y + 1)], fill=cream_dark)
            corners(d, h, 14, gold_light, gold_dark)

    class Taller(mj.Family):
        name = 'taller'
        base, light, dark, edge = (178, 130, 82), (222, 178, 124), (104, 68, 42), (40, 26, 20)
        slot_fill, slot_shadow, slot_light = (74, 52, 40), (44, 30, 24), (206, 158, 106)
        plate, plate_edge, accent = cream, (40, 26, 20), gold
        tile_face, tile_rim = (52, 36, 28), gold
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            if y0 > 1:
                boards(d, x0, y0, x1, y1, ((138, 90, 54), (146, 96, 58), (130, 84, 50)), (84, 52, 34))
                return
            # Panel perforado para colgar herramientas.
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for y in range(y0 + 2, y1, 4):
                for x in range(x0 + 3, x1, 4):
                    d.point((x, y), fill=(118, 80, 50))

        def pill(self, d, x1):
            title_plate(d, x1, self.plate, self.edge, (196, 84, 48))

        def decorate(self, d, rows, content):
            last = 17 + (rows - 1) * 18
            d.rectangle([4, last + 13, width - 5, last + 17], fill=(150, 98, 58))
            d.line([(4, last + 13), (width - 5, last + 13)], fill=(214, 160, 104))
            d.line([(4, last + 17), (width - 5, last + 17)], fill=(84, 52, 34))
            for x in range(6, width - 6, 7):  # virutas
                d.point((x + x * 5 % 4, last + 15), fill=(240, 208, 150))
            for col, name in enumerate(SHELVES[self.menu]):
                if name:
                    put(d, name, 16 + col * 18, last + 14, (92, 58, 38))

        def frame_border(self, d, h):
            """Listones con escuadras de hierro, y una cinta métrica en el borde de arriba."""
            box(d, h, (150, 98, 58), (206, 150, 96), (92, 58, 38))
            d.rectangle([0, 0, width - 1, 3], fill=(248, 208, 76), outline=ink)
            for x in range(4, width - 2, 3):
                n = (x - 4) // 3
                d.line([(x, 1), (x, 2 if n % 5 == 0 else 1)], fill=(190, 50, 40) if n % 10 == 0 else ink)
            corners(d, h, 12, steel_light, steel_dark)

    class Cajonera(mj.Family):
        name = 'cajonera'
        base, light, dark, edge = (196, 142, 88), (236, 192, 134), (126, 82, 48), (46, 30, 22)
        slot_fill, slot_shadow, slot_light = (48, 76, 66), (28, 48, 42), (120, 156, 134)
        plate, plate_edge, accent = cream, (46, 30, 22), gold
        tile_face, tile_rim = (36, 56, 48), gold

        def fill(self, d, x0, y0, x1, y1):
            for y in range(y0, y1 + 1):
                d.line([(x0, y), (x1, y)], fill=(188, 134, 82) if (y - y0) % 9 in (3, 4) else self.base)
            for k, y in enumerate(range(y0 + 1, y1, 5)):  # vetas
                x = x0 + 6 + k * 47 % 120
                d.line([(x, y), (min(x1, x + 22), y)], fill=(170, 118, 70))
            if y0 > 1:
                for name, x in (('libros', 88), ('jarron', 104), ('pano', 122), ('ovillo', 141), ('libros', 158)):
                    put(d, name, x, y0 + 9, self.dark)

        def pill(self, d, x1):
            title_plate(d, x1, self.plate, self.edge, (92, 140, 104))

        def frame_border(self, d, h):
            """Frente del cajón, con su tirador de latón abajo y los embellecedores en las esquinas."""
            box(d, h, (166, 112, 66), self.light, self.dark)
            for x in range(20, width - 18, 4):
                d.point((x, 2), fill=self.dark)
                d.point((x, h - 3), fill=self.light)
            d.rectangle([width // 2 - 15, h - 4, width // 2 + 15, h - 1], fill=gold, outline=ink)
            d.line([(width // 2 - 14, h - 3), (width // 2 + 14, h - 3)], fill=gold_light)
            corners(d, h, 9, gold_light, gold_dark)

    class Papelera(mj.Family):
        name = 'papelera'
        base, light, dark, edge = (122, 130, 134), (184, 192, 196), (66, 72, 80), (28, 30, 38)
        slot_fill, slot_shadow, slot_light = (54, 58, 64), (32, 34, 40), (150, 158, 164)
        plate, plate_edge, accent = (222, 226, 226), (28, 30, 38), (118, 176, 84)
        tile_face, tile_rim = (40, 44, 50), steel

        def fill(self, d, x0, y0, x1, y1):
            # Chapa acanalada.
            for x in range(x0, x1 + 1):
                k = (x - x0) % 8
                d.line([(x, y0), (x, y1)], fill=(150, 158, 162) if k == 0 else (96, 104, 110) if k == 7 else self.base)
            if y0 > 1:
                for name, x in (('papel', 86), ('corazon', 98), ('lata', 111), ('espina', 125), ('papel', 139),
                                ('platano', 150), ('corazon', 163)):
                    put(d, name, x, y0 + 9, self.dark)

        def pill(self, d, x1):
            title_plate(d, x1, self.plate, self.edge, self.accent)

        def frame_border(self, d, h):
            """Chapa con el borde remachado y el asa de la tapa."""
            box(d, h, steel, steel_light, steel_dark)
            for x in range(14, width - 10, 14):
                for y in (1, h - 3):
                    d.point((x, y + 1), fill=steel_dark)
                    d.point((x, y), fill=white)
            for y in range(18, h - 12, 14):
                for x in (1, width - 3):
                    d.point((x, y), fill=white)
                    d.point((x, y + 1), fill=steel_dark)
            d.rectangle([width // 2 - 12, 0, width // 2 + 12, 3], fill=(118, 176, 84), outline=ink)
            d.line([(width // 2 - 11, 1), (width // 2 + 11, 1)], fill=(180, 222, 140))
            corners(d, h, 8, steel_light, steel_dark)

    for family in (Sala(), Taller(), Cajonera(), Papelera()):
        mj.FAMILIES[family.name] = family
    return mj.FAMILIES


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def button(m, draw):
    """Botón con su placa entera: sale encima de lo que haya pintado debajo."""
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (44, 34, 34, 255))
    d = ImageDraw.Draw(image)
    d.rectangle([0, 0, 15, 15], outline=m.INK)
    d.rectangle([1, 1, 14, 14], outline=(232, 186, 88))
    draw(d, 8, 8)
    return image


def main(maquinas, preview_file):
    sys.dont_write_bytecode = True
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    tools = load('dungeons_menus', ROOT / 'tools' / 'dungeons' / 'menus.py')
    tools.NS, tools.OUT = NS, OUT
    made = families(m, mj, tools, [tools.SPRITES])
    mj.MENUS_JUGADOR.update(MENUS)
    door = [row[1:-1] for row in tools.SPRITES['puerta'][:3] + tools.SPRITES['puerta'][5:12]]
    items = {'invisible': Image.new('RGBA', (16, 16), (0, 0, 0, 0)), 'previous': button(m, m.icon_back),
             'next': button(m, m.icon_next), 'back': button(m, tools.sprite(door)), 'help': button(m, tools.sprite(HELP))}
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
        if menu_id in SHELVES:
            shown = {'catalogo': ('help', 'next'), 'carpintero': ('back', 'next')}[menu_id]
            for slot, name in zip(NAV_SLOTS[1:], shown):
                im.alpha_composite(items[name], tuple(v + 1 for v in m.slot_xy(slot)))
        images.append((menu_id, im))
    for name, image in items.items():
        tools.flat_item(name, image)
    tools.preview(images, Path(preview_file), scale=2, cols=5)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'furniture' / 'arte' / 'menus.png')
