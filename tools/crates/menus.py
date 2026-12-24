"""Fondos dibujados de los menús de RPGRoll-Crates, dentro del pack del jar (namespace rpgroll_crates).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-FX, con dos
familias propias: «tómbola», la caseta de feria de la ruleta y sus editores, y «tesoro», el cofre desenterrado por
dentro, de 1 a 6 filas. La placa del título es oscura en los editores, que lo llevan en dorado, y clara en la ruleta y
en el cofre: esos títulos los escribe cada servidor (&4, &8...) para el gris de un cofre normal. `menus.pack: auto` los
usa donde haya SackResourcePack.

Por menú: contenido (huecos; el ítem real va encima) e iconos (placa con su dibujo; en Java el ítem pasa a «invisible»
con CrateMenus.button y conserva nombre y lore). Las casillas son las constantes *_SLOT de cada GUI: si cambias una aquí,
cámbiala también allí (lo vigila MenuArtTest). Van en un ítem las flechas de página (previous, next), que no siempre
salen, y la luz de «requiere llave» (on, off).

Desde la raíz del repo:

    python -I tools/crates/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import sys
from pathlib import Path

NS = 'rpgroll_crates'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'crates' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS
KEY_TOGGLE_SLOT = 3
POINTERS = (4, 22)

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'crates': ('tombola', 5, list(range(36)), {40: 'mas', 44: 'cerrar'}, []),
    'crate': ('tombola', 6, [4, *range(9, 45)], {1: 'etiqueta', KEY_TOGGLE_SLOT: 'llavero', 6: 'holograma', 49: 'mas',
                                                 53: 'volver'}, []),
    # Conserva el nombre que ya tenía en el pack de Sackito.
    'cofre_premio': ('tombola', 3, list(range(9, 18)), {}, []),
    **{f'tesoro_{rows}': ('tesoro', rows, list(range(rows * 9)), {}, []) for rows in range(1, 7)},
}

# Iconos y piezas a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'llavero': ['..yyyy.......', '.yywwyy......', '.yw..yY......', '.yy..yY......', '.yyyyyY......', '..yyyyyy.....',
                '....YYyyy....', '......Yyyy...', '.......Yyyyy.', '........YyyY.', '.......yyYyy.', '........Y.YY.'],
    'holograma': ['ttttttttttttt', 'twwwwwwwwwwwt', 'ttttttttttttt', '.............', '..ttttttttt..', '..twwwwwwwt..',
                  '..ttttttttt..', '.............', '......y......', '.....yyy.....', '....yyyyy....', '...ggggggg...'],
    # Premios del mostrador, de 15 píxeles de ancho como mucho: caben tras una flecha de página.
    'regalo': ['..yy...yy..', '.yYYy.yYYy.', '..yyyyyyy..', 'ttttyyytttt', 'tTTTyYyTTTt', '.tttyYyttt.', '.tttyYyttt.',
               '.tttyYyttT.', '.tttyYyttT.', '.TTTyYyTTT.'],
    'oso': ['.bb.....bb.', 'bccb...bccb', 'bbbbbbbbbbb', '.bbbbbbbbb.', '.bkbbbbbkb.', '.bbbcccbbb.', '.bbbckcbbb.',
            '..bbbbbbb..', '.bbrrrrrbb.', 'bbbbcccbbbb', 'bBbcccccbBb', '..bbcccbb..', '.bbB...Bbb.'],
    'pato': ['...yyyy....', '..yyyyyy...', '..yykyyy...', 'oooyyyyy...', '.ooyyyy....', '...yyyy...y', '..yyyyyyyyy',
             '.yyyyYYYyyy', '.yyyyyyYyyy', '..yyyyyyyy.', '...YYYYYY..'],
    'piruleta': ['...rrrrr...', '..rwwwwrr..', '.rwrrrrwrr.', '.rwrwwrwrr.', '.rwrrwrwrr.', '.rrwwwrwrr.', '..rrrrwwr..',
                 '...rrrrr...', '.....c.....', '.....c.....', '.....c.....', '.....c.....', '.....c.....'],
    'copa': ['.yyyyyyyyy.', 'yyywyyyyYyy', 'y.ywyyyyY.y', 'y.ywyyyyY.y', '.yywyyyyYy.', '...yyyyY...', '....yyY....',
             '.....y.....', '.....y.....', '...yyyYY...', '..BBBBBBB..', '..BbbbbbB..'],
    'pelota': ['...rrwtt...', '..rrrwttt..', '.rrwrwtttt.', '.rwrrwtttt.', 'rrrrwwwtttt', 'wwwwwwwwwww', 'nnnnwwwpppp',
               '.nnnnwpppp.', '.nnnnwpppP.', '..NNnwppP..', '...NNwPP...'],
    'boletos': ['ooooooooo..', 'occcccccoo.', 'ocrcrrccooo', 'occcccccoco', 'ocrrcrccoco', 'occcccccoco', 'ooooooooooo',
                '..occccccco', '..ooooooooo'],
    'molinillo': ['..rr..yy...', '..rrr.yyy..', '..rrrryyy..', '.....wyy...', '..tttwnnn..', '.tttt.nnn..', '.ttt..nn...',
                  '.....b.....', '.....b.....', '.....b.....', '.....b.....', '.....b.....'],
    # El cofre: lo que asoma en la franja del inventario.
    'gema': ['..ttt..', '.twttT.', 'twttttT', '.tttTT.', '..tTT..', '...T...'],
    'rubi': ['.rrrrr.', 'rwrrrrR', 'rrrrrRR', '.rrrRR.', '..rRR..'],
    'moneda': ['.yyy.', 'ywyyY', 'yyYyY', 'yyyyY', '.YYY.'],
    'corona': ['y..y..y', 'yy.y.yy', 'yyyyyyy', 'yryyyty', 'YYYYYYY'],
}
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}

# Los premios del mostrador, por columna. None: allí va un botón.
COUNTERS = {
    'crates': ('oso', 'regalo', 'pelota', 'copa', None, 'pato', 'molinillo', 'piruleta', None),
    'crate': ('regalo', 'pato', 'copa', 'oso', None, 'molinillo', 'boletos', 'pelota', None),
    'cofre_premio': ('oso', 'regalo', 'pelota', 'piruleta', None, 'copa', 'molinillo', 'pato', 'regalo'),
}


def families(m, mj, tools, others):
    """Las familias y sus iconos. Va en una función porque heredan del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    mint = (84, 220, 180)  # el filo de las placas: MenuArtTest lo busca, así que no se usa en nada más
    gold, gold_light, gold_dark = (246, 196, 72), (255, 236, 160), (160, 102, 36)
    red, red_light, red_dark = (196, 50, 58), (232, 98, 92), (120, 26, 46)
    cream, cream_dark = (250, 234, 204), (206, 176, 146)
    wood, wood_light, wood_dark = (146, 88, 54), (194, 130, 82), (88, 48, 36)
    rows_by_name = {k: v for source in (*others, SPRITES) for k, v in source.items()}
    icons = {name: tools.sprite(rows) for name, rows in rows_by_name.items()}

    def title_plate(d, x1, face, edge, mark):
        d.rectangle([4, 4, x1, 15], fill=face, outline=edge)
        d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
        d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
        d.rectangle([5, 5, 6, 14], fill=mark)

    def boards(d, x0, y0, x1, y1, tones, seam, nail, step=8):
        """Tablas tumbadas, con sus juntas y clavos."""
        for y in range(y0, y1 + 1):
            tone = tones[(y - y0) // step % len(tones)]
            d.line([(x0, y), (x1, y)], fill=seam if (y - y0) % step == step - 1 else tone)
        for k, y in enumerate(range(y0, y1, step)):
            for x in range(x0 + 20 + k * 31 % 43, x1 - 3, 56):
                d.line([(x, y), (x, min(y1, y + step - 2))], fill=seam)
                d.point([(x - 3, y + 3), (x + 3, y + 3)], fill=nail)

    class Tombola(mj.Family):
        name = 'tombola'
        base, light, dark, edge = (112, 44, 66), (206, 120, 118), (62, 22, 42), (36, 14, 28)
        slot_fill, slot_shadow, slot_light = (66, 30, 48), (38, 16, 30), (190, 112, 112)
        plate, plate_edge, accent = cream, (36, 14, 28), mint
        tile_face, tile_rim = (52, 24, 42), mint
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            if y0 > 1:
                boards(d, x0, y0, x1, y1, ((132, 78, 52), (140, 84, 56), (124, 72, 48)), wood_dark, (196, 146, 104))
                return
            # La lona del fondo, a rayas anchas y apagadas para que manden los huecos.
            for x in range(x0, x1 + 1):
                stripe = (x - x0) // 11 % 2
                tone = (124, 48, 68) if stripe else (100, 38, 60)
                d.line([(x, y0), (x, y1)], fill=mix(tone, ink, 0.18) if (x - x0) % 11 == 10 else tone)

        def pill(self, d, x1):
            spin = self.menu == 'cofre_premio'
            title_plate(d, x1, cream if spin else (46, 20, 38), self.edge, red if spin else gold)

        # ---- piezas

        def put(self, d, name, x, base):
            rows = rows_by_name[name]
            half = len(rows[0]) // 2
            d.line([(x - half, base + 1), (x + half, base + 1)], fill=wood_dark)
            icons[name](d, x, base - len(rows) + len(rows) // 2)

        def bulbs(self, d, y, sag=2):
            """Guirnalda de bombillas de lado a lado, colgada en tres tramos."""
            colors = (gold, (112, 200, 250), red_light, (150, 226, 120))
            for x in range(4, width - 4):
                t = (x - 4) % 56 / 55
                d.point((x, round(y + sag * 4 * t * (1 - t))), fill=(44, 18, 34))
            for k, x in enumerate(range(10, width - 6, 13)):
                t = (x - 4) % 56 / 55
                cy = round(y + sag * 4 * t * (1 - t)) + 2
                color = colors[k % 4]
                d.rectangle([x - 1, cy - 1, x + 1, cy + 1], fill=color, outline=mix(color, ink, 0.35))
                d.point((x, cy), fill=mix(color, white, 0.75))

        def awning(self, d, y0):
            """Toldo a rayas con el borde en ondas."""
            for n, x0 in enumerate(range(4, width - 4, 12)):
                tone, shade = (red, red_dark) if n % 2 else (cream, cream_dark)
                x1 = min(width - 5, x0 + 11)
                d.rectangle([x0, y0, x1, y0 + 6], fill=tone)
                d.line([(x0, y0), (x1, y0)], fill=mix(tone, white, 0.4))
                d.line([(x0, y0 + 5), (x1, y0 + 5)], fill=shade)
                d.rectangle([x0 + 1, y0 + 7, x1 - 1, y0 + 8], fill=tone)
                d.rectangle([x0 + 3, y0 + 9, x1 - 3, y0 + 9], fill=shade)
                d.line([(x0, y0 + 7), (x0, y0 + 8)], fill=self.edge)
                d.line([(x0 + 1, y0 + 9), (x0 + 2, y0 + 9)], fill=self.edge)
                d.line([(x1 - 2, y0 + 9), (x1 - 1, y0 + 9)], fill=self.edge)
                d.line([(x0 + 3, y0 + 10), (x1 - 3, y0 + 10)], fill=self.edge)

        def counter(self, d, last):
            """El mostrador de los premios, en la fila que empieza en `last`."""
            y0, y1 = last + 12, last + 17
            d.rectangle([4, y0, width - 5, y1], fill=wood)
            d.line([(4, y0), (width - 5, y0)], fill=wood_light)
            d.line([(4, y1), (width - 5, y1)], fill=wood_dark)
            for col, name in enumerate(COUNTERS[self.menu]):
                if name:
                    self.put(d, name, 16 + col * 18, last + 14)

        def pointer(self, d, slot, down):
            """La flecha que marca el premio, apuntando a la fila de en medio."""
            cx, cy = m.center(slot)
            for k in range(7):
                y = cy + 7 - k if down else cy - 7 + k
                d.line([(cx - k - 1, y), (cx + k + 1, y)], fill=ink)
            base = cy + 1 if down else cy - 1
            for k in range(6):
                y = cy + 6 - k if down else cy - 6 + k
                d.line([(cx - k, y), (cx + k, y)], fill=gold_light if k > 3 else gold)
            far = base - 8 if down else base + 8
            d.rectangle([cx - 3, min(base, far), cx + 3, max(base, far)], fill=ink)
            d.rectangle([cx - 2, min(base, far) + 1, cx + 2, max(base, far) - 1], fill=gold)
            d.line([(cx - 2, min(base, far) + 1), (cx - 2, max(base, far) - 1)], fill=gold_light)
            d.line([(cx + 2, min(base, far) + 1), (cx + 2, max(base, far) - 1)], fill=gold_dark)

        # ---- montaje

        def decorate(self, d, rows, content):
            last = 17 + (rows - 1) * 18
            self.counter(d, last)
            if self.menu == 'crate':
                self.awning(d, 17)
                self.bulbs(d, 28, 1)
            elif self.menu == 'cofre_premio':
                self.awning(d, 17)
                self.bulbs(d, 28, 1)
            d.line([(4, last + 18), (width - 5, last + 18)], fill=self.edge)

        def finish(self, d, rows, content, icons_, sockets):
            if self.menu != 'cofre_premio':
                return
            self.pointer(d, POINTERS[0], True)
            self.pointer(d, POINTERS[1], False)
            # El hueco del premio, con marco dorado y bombillas.
            x, y = m.slot_xy(13)
            d.rectangle([x - 2, y - 1, x + 19, y + 18], outline=ink)
            d.rectangle([x - 1, y, x + 18, y + 17], outline=gold)
            d.line([(x - 1, y), (x + 18, y)], fill=gold_light)
            for bx in (x - 1, x + 18):
                for by in range(y + 1, y + 17, 4):
                    d.point((bx, by), fill=white)

        def frame_border(self, d, h):
            """Marco de bastón de caramelo, con un farolillo en cada esquina."""
            w = width - 1
            for box in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
                d.rectangle(box, fill=cream, outline=ink)
            for x in range(1, w):
                for y in (1, 2, h - 3, h - 2):
                    if (x + y) // 5 % 2:
                        d.point((x, y), fill=red if y in (1, h - 3) else red_dark)
                    elif y in (2, h - 2):
                        d.point((x, y), fill=cream_dark)
            for y in range(3, h - 3):
                for x in (1, 2, w - 2, w - 1):
                    if (x + y) // 5 % 2:
                        d.point((x, y), fill=red if x in (1, w - 2) else red_dark)
                    elif x in (2, w - 1):
                        d.point((x, y), fill=cream_dark)
            for x, y in ((4, 4), (w - 4, 4), (4, h - 5), (w - 4, h - 5)):
                d.rectangle([x - 4, y - 4, x + 4, y + 4], fill=gold_dark, outline=ink)
                d.rectangle([x - 3, y - 3, x + 3, y + 3], fill=gold)
                d.rectangle([x - 1, y - 1, x + 1, y + 1], fill=gold_light)
                d.point((x, y), fill=white)

    class Tesoro(mj.Family):
        name = 'tesoro'
        base, light, dark, edge = (92, 58, 38), (170, 116, 70), (48, 28, 22), (26, 16, 14)
        slot_fill, slot_shadow, slot_light = (50, 34, 28), (26, 16, 14), (160, 112, 70)
        plate, plate_edge, accent = (236, 218, 176), (26, 16, 14), gold
        tile_face, tile_rim = (40, 26, 22), gold
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            boards(d, x0, y0, x1, y1, ((100, 62, 40), (108, 68, 44), (92, 56, 36)), (54, 32, 24), (176, 128, 84), 9)
            if y0 > 1:
                self.hoard(d, y0 + 11)

        def hoard(self, d, base):
            """El montón de oro que asoma junto a «Inventario»."""
            tones = (gold, gold_dark, gold_light, gold, mix(gold, gold_dark, 0.5))
            for x in range(80, 169):
                t = (x - 80) / 88
                height = round(2 + 5 * 4 * t * (1 - t) + (x * 7 % 5) / 4)
                for k in range(height):
                    d.point((x, base - 1 - k), fill=ink if k == height - 1 else tones[(x * 3 + k * 7 + x // 4 + k * k) % 5])
            for name, x, up in (('moneda', 87, 3), ('rubi', 98, 5), ('corona', 113, 6), ('gema', 128, 6),
                                ('moneda', 141, 5), ('rubi', 152, 4), ('moneda', 163, 3)):
                icons[name](d, x, base - up)

        def pill(self, d, x1):
            title_plate(d, x1, self.plate, self.edge, gold_dark)

        def frame_border(self, d, h):
            """La madera del cofre, con herrajes de hierro, cantoneras doradas y la cerradura arriba."""
            w = width - 1
            iron, iron_light = (104, 108, 120), (166, 170, 182)
            for box in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
                d.rectangle(box, fill=wood, outline=ink)
            d.line([(1, 1), (w - 1, 1)], fill=wood_light)
            d.line([(1, 1), (1, h - 2)], fill=wood_light)
            d.line([(1, h - 2), (w - 1, h - 2)], fill=wood_dark)
            d.line([(w - 1, 1), (w - 1, h - 2)], fill=wood_dark)
            for x in (44, 128):
                for y in (0, h - 4):
                    d.rectangle([x - 4, y, x + 4, y + 3], fill=iron, outline=ink)
                    d.point([(x - 2, y + 1), (x + 2, y + 1)], fill=iron_light)
            for y in range(34, h - 16, 36):
                for x in (0, w - 3):
                    d.rectangle([x, y, x + 3, y + 8], fill=iron, outline=ink)
                    d.point([(x + 1, y + 2), (x + 1, y + 6)], fill=iron_light)
            for x, y, sx, sy in ((0, 0, 1, 1), (w, 0, -1, 1), (0, h - 1, 1, -1), (w, h - 1, -1, -1)):
                for k in range(13):
                    for t in range(4):
                        edge = t in (0, 3) or k == 12
                        tone = ink if edge else gold_light if t == 1 else gold_dark
                        d.point((x + sx * k, y + sy * t), fill=tone)
                        d.point((x + sx * t, y + sy * k), fill=tone)

    for family in (Tombola(), Tesoro()):
        mj.FAMILIES[family.name] = family
    mj.ICONS.update(icons)
    return mj.FAMILIES


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def arrow(m, draw):
    """Flecha con su placa entera: sale encima de lo que haya pintado debajo."""
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (52, 24, 42, 255))
    d = ImageDraw.Draw(image)
    d.rectangle([0, 0, 15, 15], outline=m.INK)
    d.rectangle([1, 1, 14, 14], outline=(84, 220, 180))
    draw(d, 8, 8)
    return image


def main(maquinas, preview_file):
    sys.dont_write_bytecode = True
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    tools = load('dungeons_menus', ROOT / 'tools' / 'dungeons' / 'menus.py')
    light = load('chat_menus', ROOT / 'tools' / 'chat' / 'menus.py').light
    tools.NS, tools.OUT = NS, OUT
    made = families(m, mj, tools, [tools.SPRITES])
    mj.MENUS_JUGADOR.update(MENUS)
    items = {'invisible': Image.new('RGBA', (16, 16), (0, 0, 0, 0)), 'previous': arrow(m, m.icon_back),
             'next': arrow(m, m.icon_next), 'on': light(m, (96, 224, 96)), 'off': light(m, (206, 60, 60))}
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
        if menu_id == 'crate':
            im.alpha_composite(items['on'], tuple(v + 1 for v in m.slot_xy(KEY_TOGGLE_SLOT)))
        images.append((menu_id, im))
    for name, image in items.items():
        tools.flat_item(name, image)
    tools.preview(images, Path(preview_file), scale=2, cols=5)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'crates' / 'arte' / 'menus.png')
