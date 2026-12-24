"""Fondos dibujados de los menús de RPGRoll-FX, dentro del pack del jar (namespace rpgroll_fx).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Chat, con una
familia propia, «pirotecnia»: la noche de los fuegos artificiales, con el taller de los cohetes en la lista y la barcaza
que los lanza en el editor. La placa del título es oscura porque los títulos van en dorado. `menus.pack: auto` los usa
donde haya SackResourcePack.

Por menú: contenido (huecos; el ítem real va encima) e iconos (placa con su dibujo; en Java el ítem pasa a «invisible»
con FxMenus.button y conserva nombre y lore). Las casillas son las constantes *_SLOT de cada GUI: si cambias una aquí,
cámbiala también allí (lo vigila MenuArtTest). Las flechas de página van en un ítem (previous, next): no siempre salen.

Desde la raíz del repo:

    python -I tools/fx/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import math
import sys
from pathlib import Path

NS = 'rpgroll_fx'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'fx' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'effects': ('pirotecnia', 5, list(range(36)), {40: 'mas', 44: 'cerrar'}, []),
    'effect': ('pirotecnia', 6, list(range(18, 36)), {10: 'etiqueta', 11: 'pergamino', 13: 'detonador', 40: 'mas',
                                                      49: 'volver'}, []),
}

# Iconos y piezas a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'detonador': ['..bbbbbbbbb..', '..bBBBBBBBB..', '......g......', '......g......', '......g......', '.rrrrrrrrrrr.',
                  '.rwrrrrrrrrR.', '.rrryyyyyrrR.', '.rrryoooyrrR.', '.rrryyyyyrrR.', '.rrrrrrrrrrR.', '.RRRRRRRRRRR.'],
    # Piezas del suelo, de 15 píxeles de ancho como mucho: caben tras una flecha de página.
    'cohete': ['.....r.....', '....rrr....', '...rrrrR...', '..rrrrrrR..', '...wwwwg...', '...tttTg...', '...wwwwg...',
               '...tttTg...', '...wwwwg...', '...yyyYY...', '.....b.....', '.....b.....', '.....b.....'],
    'cohete_azul': ['.....y.....', '....yyy....', '...yyyyY...', '..yyyyyyY..', '...ppppP...', '...pwwpP...',
                    '...pwwpP...', '...ppppP...', '...cccCC...', '.....b.....', '.....b.....', '.....b.....'],
    'mortero': ['ddddddddddd', 'dkkkkkkkkkd', 'ddddddddddd', '.dGGGGGddd.', '.dGddddddd.', '.dGddddddd.', '.yyyyyyyYY.',
                '.dGddddddd.', '.dGddddddd.', '.dGddddddd.', 'dddddddddddd'],
    'petardos': ['......y....', '.....g.....', '..rr.g.rr..', '..rR.g.rR..', '..rRgggrR..', '..rR.g.rR..', '.....g.....',
                 '..rr.g.rr..', '..rR.g.rR..', '..rRgggrR..', '..rR...rR..'],
    'fuente': ['..y..w..y..', 'y...yoy...y', '..y.ywy.y..', '...yywyy...', '....ywy....', '....ooo....', '....ttT....',
               '...tttTT...', '...yyyYY...', '..tttttTT..', '..tttttTT..'],
    'bengala': ['...y..y..y..', '....y.w.y...', '..y..www..y.', '...wwwwwww..', '..y..www..y.', '....y.w.y...',
                '...y..g..y..', '......g.....', '......g.....', '......g.....', '......g.....', '......G.....'],
    'polvora': ['...bbbbbb...', '..bBbbbbBb..', '.gGGGGGGGGg.', '.bbBbbbbBbB.', '.bbBcccbBbB.', '.bbBckcbBbB.',
                '.bbBcccbBbB.', '.gGGGGGGGGg.', '..bBbbbbBB..', '...BBBBBB...'],
    'rueda': ['...rr.yy...', '..rrr.yyy..', '.rrrrkyyyy.', '.....k.....', 'ttttkwkpppp', '.....k.....', '.ppppkttt..',
              '..ppp.ttt..', '...pp.tt...', '.....b.....', '.....b.....', '.....b.....'],
}
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}

# Lo que hay en el suelo de la lista, por columna. Las columnas 4 y 8 son de los botones.
SHELF = ('mortero', 'cohete', 'petardos', 'bengala', None, 'fuente', 'cohete_azul', 'polvora', None)


def pirotecnia(m, mj, tools, others):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    amber = (246, 178, 84)  # el filo de las placas: MenuArtTest lo busca, así que no se usa en nada más
    gold, gold_dark = (250, 214, 120), (170, 110, 48)
    red, red_light, red_dark = (176, 44, 54), (222, 84, 78), (104, 24, 44)
    night, night_light = (20, 24, 56), (42, 46, 96)
    wood, wood_light, wood_dark = (118, 76, 60), (166, 116, 84), (72, 44, 44)
    rows_by_name = {k: v for source in (*others, SPRITES) for k, v in source.items()}
    icons = {name: tools.sprite(rows) for name, rows in rows_by_name.items()}

    class Pirotecnia(mj.Family):
        name = 'pirotecnia'
        base, light, dark, edge = (52, 54, 96), (132, 130, 184), (28, 28, 60), (14, 14, 32)
        slot_fill, slot_shadow, slot_light = (38, 38, 72), (18, 18, 42), (120, 118, 168)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = (222, 220, 236), (14, 14, 32), amber
        tile_face, tile_rim = (30, 28, 58), amber
        menu = ''

        # ---- paredes y suelos

        def fill(self, d, x0, y0, x1, y1):
            if y0 <= 1:
                self.sky(d, x0, y0, x1, y1)
            else:
                self.planks(d, x0, y0, x1, y1)

        def sky(self, d, x0, y0, x1, y1):
            """Noche en franjas, con el borde a cuadros, y estrellas."""
            colors = ((16, 18, 46), night, (28, 30, 70), (36, 38, 84), night_light, (58, 54, 110), (84, 66, 124))
            for y in range(y0, y1 + 1):
                t = (y - y0) / max(1, y1 - y0) * len(colors)
                for x in range(x0, x1 + 1):
                    d.point((x, y), fill=colors[min(len(colors) - 1, int(t + (0.12 if (x + y) % 2 else 0)))])
            for k in range(30):
                d.point((x0 + (k * 67 + 13) % (x1 - x0), y0 + 16 + (k * 23 + k * k * 7) % (y1 - y0 - 16)),
                        fill=(236, 232, 250) if k % 3 else (140, 140, 200))

        def planks(self, d, x0, y0, x1, y1):
            """Tablas del muelle, de noche."""
            for y in range(y0, y1 + 1):
                k = (y - y0) // 8
                tone = ((66, 52, 72), (72, 56, 78), (60, 48, 68))[k % 3]
                d.line([(x0, y), (x1, y)], fill=mix(tone, ink, 0.5) if (y - y0) % 8 == 7 else tone)
            for k, y in enumerate(range(y0, y1, 8)):
                for x in range(x0 + 14 + k * 29 % 41, x1, 52):
                    d.line([(x, y), (x, min(y1, y + 6))], fill=(38, 30, 48))
                    d.point([(x - 3, y + 3), (x + 3, y + 3)], fill=(126, 110, 130))

        def pill(self, d, x1):
            face = (26, 24, 50)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=red_light)

        # ---- piezas

        def put(self, d, name, x, base):
            rows = rows_by_name[name]
            half = len(rows[0]) // 2
            d.line([(x - half, base + 1), (x + half, base + 1)], fill=mix(ink, (90, 70, 110), 0.4))
            icons[name](d, x, base - len(rows) + len(rows) // 2)

        def burst(self, d, cx, cy, radius, color, y0=17, y1=52, rays=12):
            """Un fuego abierto: resplandor, rayos que se apagan hacia fuera y su chispa en la punta."""
            px = d._image.load()
            for y in range(max(y0, cy - radius), min(y1, cy + radius) + 1):
                for x in range(max(4, cx - radius), min(width - 5, cx + radius) + 1):
                    t = 1 - math.hypot(x - cx, y - cy) / radius
                    if t > 0:
                        px[x, y] = (*mix(px[x, y][:3], color, 0.34 * (1 + int(t * 3)) / 3), 255)

            def dot(r, a, fill):
                x, y = round(cx + r * math.cos(a)), round(cy + r * math.sin(a))
                if 4 <= x <= width - 5 and y0 <= y <= y1:
                    d.point((x, y), fill=fill)
            for k in range(rays):
                a = math.tau * k / rays + 0.13
                for r in range(3, radius):
                    if r % 4 != 3:
                        dot(r, a, mix(white, color, min(1, r / radius * 1.6)))
                for step in (0, 1):
                    dot(radius + step, a, white if step == 0 else color)
                dot(radius * 0.62, a + math.pi / rays, mix(color, white, 0.35))
            d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=white)

        def trail(self, d, x, y0, y1, bend, color):
            """La estela de un cohete que sube."""
            for y in range(y0, y1 + 1):
                t = (y - y0) / max(1, y1 - y0)
                if y % 3 or t < 0.3:
                    d.point((round(x + bend * t * t), y), fill=mix(white, color, min(1, t * 1.5)))

        # ---- escenas

        def effect(self, d, last):
            """Arriba, los fuegos; abajo, la barcaza que los lanza y su reflejo en el agua."""
            for cx, cy, radius, color in ((26, 27, 10, (240, 92, 84)), (62, 24, 7, (120, 226, 150)),
                                          (96, 28, 11, (252, 200, 90)), (118, 47, 6, (120, 226, 150)),
                                          (146, 35, 16, (110, 196, 250)), (166, 22, 6, (232, 120, 226))):
                self.burst(d, cx, cy, radius, color)
            top, base = 89, last + 17
            for y in range(top, base + 1):
                tone = mix((26, 30, 72), (14, 16, 42), (y - top) / (base - top))
                d.line([(4, y), (width - 5, y)], fill=tone)
            # La otra orilla, con las ventanas encendidas.
            for x0, x1, h in ((4, 14, 6), (15, 23, 9), (24, 38, 5), (120, 131, 6), (132, 140, 10), (141, 156, 7),
                              (157, 171, 5)):
                d.rectangle([x0, top + 11 - h, x1, top + 11], fill=(16, 16, 38))
                for k, x in enumerate(range(x0 + 2, x1 - 1, 3)):
                    if (x + h) % 2:
                        d.point((x, top + 14 - h + k % 2 * 2), fill=(250, 206, 110))
            d.line([(4, top + 12), (width - 5, top + 12)], fill=(74, 74, 134))
            # Reflejos de los fuegos.
            for cx, color in ((22, (240, 92, 84)), (46, (120, 226, 150)), (96, (252, 200, 90)), (134, (110, 196, 250)),
                              (160, (232, 120, 226))):
                for k, y in enumerate(range(top + 15, base, 3)):
                    half = 3 + k * 5 % 6
                    d.line([(max(5, cx - half), y), (min(width - 6, cx + half), y)], fill=mix((22, 26, 62), color, 0.42))
            # Barcaza con los morteros; dos cohetes ya han salido.
            deck = last + 5
            for x, bend, color in ((30, -4, (252, 200, 90)), (58, 5, (240, 92, 84))):
                self.trail(d, x, top + 1, deck - 12, bend, color)
            d.polygon([(8, deck), (76, deck), (69, deck + 9), (15, deck + 9)], fill=wood, outline=ink)
            d.line([(9, deck + 1), (75, deck + 1)], fill=wood_light)
            d.line([(13, deck + 5), (71, deck + 5)], fill=wood_dark)
            for x in range(20, 70, 10):
                d.rectangle([x, deck + 2, x + 3, deck + 4], fill=red_light if x // 10 % 2 else gold)
            for name, x in (('mortero', 21), ('mortero', 63), ('fuente', 42)):
                self.put(d, name, x, deck - 1)
            # Muelle de la derecha, con quien mira.
            d.rectangle([104, deck + 4, width - 5, deck + 8], fill=wood, outline=ink)
            d.line([(105, deck + 5), (width - 6, deck + 5)], fill=wood_light)
            for x in (110, 134, 158):
                d.rectangle([x, deck + 8, x + 3, base], fill=wood_dark, outline=ink)
            for name, x in (('polvora', 113), ('cohete', 130), ('rueda', 148), ('petardos', 164)):
                self.put(d, name, x, deck + 3)

        # ---- montaje

        def shelf(self, d, last):
            """La mesa del taller, en la fila de botones de la lista."""
            y0, y1 = last + 11, last + 17
            self.sky(d, 4, last, width - 5, y0)
            d.rectangle([4, y0, width - 5, y1], fill=wood)
            d.line([(4, y0), (width - 5, y0)], fill=wood_light)
            d.line([(4, y1), (width - 5, y1)], fill=wood_dark)
            for col, name in enumerate(SHELF):
                if name:
                    self.put(d, name, 16 + col * 18, last + 14)

        def decorate(self, d, rows, content):
            last = 17 + (rows - 1) * 18
            if self.menu == 'effects':
                self.shelf(d, last)
            else:
                self.effect(d, last)
            d.line([(4, last + 18), (width - 5, last + 18)], fill=self.edge)

        def frame_border(self, d, h):
            """Marco de cartón rojo con tiras doradas, como el tubo de un cohete, y una chispa en cada esquina."""
            w = width - 1
            for box in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
                d.rectangle(box, fill=red, outline=ink)
            for a, b, c, e in ((1, 1, w - 1, 1), (1, h - 3, w - 1, h - 3), (1, 1, 1, h - 2), (w - 2, 1, w - 2, h - 2)):
                d.line([(a, b), (c, e)], fill=red_light)
            for a, b, c, e in ((2, 2, w - 2, 2), (1, h - 2, w - 1, h - 2), (2, 2, 2, h - 3), (w - 1, 1, w - 1, h - 2)):
                d.line([(a, b), (c, e)], fill=red_dark)
            for x in range(18, w - 14, 14):
                for y in (1, h - 3):
                    d.rectangle([x, y, x + 3, y + 1], fill=gold)
                    d.line([(x, y + 1), (x + 3, y + 1)], fill=gold_dark)
            for y in range(20, h - 14, 14):
                for x in (1, w - 2):
                    d.rectangle([x, y, x + 1, y + 3], fill=gold)
                    d.line([(x + 1, y), (x + 1, y + 3)], fill=gold_dark)
            corners = ((4, 3, (110, 196, 250)), (w - 4, 3, gold), (4, h - 4, (120, 226, 150)),
                       (w - 4, h - 4, (232, 120, 226)))
            for x, y, color in corners:
                d.rectangle([x - 4, y - 3, x + 4, y + 3], fill=(26, 24, 50), outline=ink)
                d.line([(x - 3, y), (x + 3, y)], fill=color)
                d.line([(x, y - 2), (x, y + 2)], fill=color)
                d.point([(x - 2, y - 1), (x + 2, y - 1), (x - 2, y + 1), (x + 2, y + 1)], fill=mix(color, ink, 0.35))
                d.point((x, y), fill=white)

    mj.FAMILIES['pirotecnia'] = Pirotecnia()
    mj.ICONS.update(icons)
    return mj.FAMILIES['pirotecnia']


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def arrow(m, draw):
    """Flecha con su placa entera: sale encima de lo que haya pintado debajo."""
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (30, 28, 58, 255))
    d = ImageDraw.Draw(image)
    d.rectangle([0, 0, 15, 15], outline=m.INK)
    d.rectangle([1, 1, 14, 14], outline=(246, 178, 84))
    draw(d, 8, 8)
    return image


def main(maquinas, preview_file):
    sys.dont_write_bytecode = True
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    tools = load('dungeons_menus', ROOT / 'tools' / 'dungeons' / 'menus.py')
    others = [tools.SPRITES, load('effects_menus', ROOT / 'tools' / 'effects' / 'menus.py').SPRITES]
    tools.NS, tools.OUT = NS, OUT
    family = pirotecnia(m, mj, tools, others)
    mj.MENUS_JUGADOR.update(MENUS)
    items = {'invisible': Image.new('RGBA', (16, 16), (0, 0, 0, 0)), 'previous': arrow(m, m.icon_back),
             'next': arrow(m, m.icon_next)}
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
    for name, image in items.items():
        tools.flat_item(name, image)
    tools.preview(images, Path(preview_file), scale=3, cols=2)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'fx' / 'arte' / 'menus.png')
