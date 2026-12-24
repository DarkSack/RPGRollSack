"""Fondos dibujados de los menús de administrador de RPGRoll-Enchantments, dentro del pack del jar (rpgroll_enchantments).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-FX, con una
familia propia, «biblioteca»: estanterías de noche, velas y la mesa de encantamientos soltando runas. La placa del
título es oscura porque los títulos van en dorado. `menus.pack: auto` los usa donde haya SackResourcePack.

Las estaciones (Infusor, Súper encantador y Desencantador) no están aquí: su fondo es la clave menu-background.

Por menú: contenido (huecos; el ítem real va encima) e iconos (placa con su dibujo; en Java el ítem pasa a «invisible»
con EnchantMenus.button y conserva nombre y lore). Las casillas son las constantes *_SLOT de cada GUI: si cambias una
aquí, cámbiala también allí (lo vigila MenuArtTest). Las flechas de página van en un ítem (previous, next): no siempre
salen.

Desde la raíz del repo:

    python -I tools/enchantments/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import math
import sys
from pathlib import Path

NS = 'rpgroll_enchantments'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'enchantments' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS
RIM = (178, 128, 246)  # el filo de las placas: MenuArtTest lo busca, así que no se usa en nada más

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'enchantments': ('biblioteca', 5, list(range(36)), {40: 'mas', 44: 'cerrar'}, []),
    'enchantment': ('biblioteca', 6, [*range(9, 17), *range(18, 26), *range(27, 35)],
                    {0: 'etiqueta', 1: 'gema', 2: 'yunque', 3: 'dado', 4: 'conflicto', 5: 'pergamino', 44: 'mas',
                     53: 'volver'}, []),
}

# Runas del alfabeto de la mesa, a píxel.
RUNES = (('x.x', '.x.', 'xx.'), ('xxx', '..x', 'x..'), ('x..', 'xxx', '..x'), ('.x.', 'x.x', 'x..'), ('xx.', '.xx', 'x..'),
         ('x.x', 'xxx', '.x.'))
BOOKS = ((166, 58, 74), (72, 104, 176), (66, 138, 104), (196, 148, 70), (126, 84, 176), (64, 142, 164), (176, 96, 60))


def biblioteca(m, mj, tools, others):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    gold, gold_dark = (244, 204, 112), (162, 108, 48)
    violet, violet_dark = (112, 70, 168), (62, 38, 104)
    rune = (206, 176, 255)
    wood, wood_light, wood_dark = (98, 62, 50), (142, 96, 70), (56, 34, 34)
    icons = {name: tools.sprite(rows) for source in others for name, rows in source.items()}

    class Biblioteca(mj.Family):
        name = 'biblioteca'
        base, light, dark, edge = (62, 46, 92), (146, 118, 186), (30, 20, 52), (16, 10, 28)
        slot_fill, slot_shadow, slot_light = (44, 34, 68), (20, 14, 36), (124, 100, 160)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = (226, 216, 236), (16, 10, 28), RIM
        tile_face, tile_rim = (36, 24, 58), RIM
        menu = ''

        # ---- paredes y suelos

        def fill(self, d, x0, y0, x1, y1):
            if y0 <= 1:
                d.rectangle([x0, y0, x1, y1], fill=(28, 20, 46))
            else:
                self.planks(d, x0, y0, x1, y1)

        def planks(self, d, x0, y0, x1, y1):
            """Tarima oscura."""
            for y in range(y0, y1 + 1):
                k = (y - y0) // 8
                tone = ((72, 50, 58), (78, 54, 62), (66, 46, 54))[k % 3]
                d.line([(x0, y), (x1, y)], fill=mix(tone, ink, 0.5) if (y - y0) % 8 == 7 else tone)
            for k, y in enumerate(range(y0, y1, 8)):
                for x in range(x0 + 14 + k * 29 % 41, x1, 52):
                    d.line([(x, y), (x, min(y1, y + 6))], fill=(42, 28, 36))

        def pill(self, d, x1):
            face = (30, 20, 50)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=rune)

        # ---- piezas

        def shelf(self, d, x0, y0, x1, y1, seed=0):
            """Un estante de x0 a x1 con la balda en y1: libros de altos y colores distintos."""
            d.rectangle([x0, y0, x1, y1], fill=(34, 22, 36))
            d.line([(x0, y0), (x1, y0)], fill=(20, 12, 24))
            x, k = x0 + 1, seed
            while x + 2 < x1:
                k += 1
                thick = 3 + (k * 7 % 3 == 0)
                if k * 5 % 11 == 0:
                    x += 2
                    continue
                if x + thick > x1:
                    break
                color = BOOKS[(k * 3 + k // 4) % len(BOOKS)]
                top = y0 + 2 + k * 5 % 4
                d.rectangle([x, top, x + thick - 1, y1 - 2], fill=color)
                d.line([(x, top), (x, y1 - 2)], fill=mix(color, white, 0.3))
                d.line([(x + thick - 1, top), (x + thick - 1, y1 - 2)], fill=mix(color, ink, 0.45))
                if y1 - top > 7:
                    d.line([(x, top + 2), (x + thick - 1, top + 2)], fill=gold if k % 2 else mix(color, white, 0.55))
                x += thick
            d.rectangle([x0, y1 - 1, x1, y1], fill=wood)
            d.line([(x0, y1 - 1), (x1, y1 - 1)], fill=wood_light)

        def glow(self, d, cx, cy, radius, color, strength=0.4, box=None):
            x0, y0, x1, y1 = box or (4, 17, width - 5, 400)
            px = d._image.load()
            for y in range(max(y0, cy - radius), min(y1, cy + radius) + 1):
                for x in range(max(x0, cx - radius), min(x1, cx + radius) + 1):
                    t = 1 - math.hypot(x - cx, y - cy) / radius
                    if t > 0:
                        px[x, y] = (*mix(px[x, y][:3], color, strength * (1 + int(t * 4)) / 4), 255)

        def glyph(self, d, x, y, k, color=rune):
            for dy, row in enumerate(RUNES[k % len(RUNES)]):
                for dx, c in enumerate(row):
                    if c == 'x':
                        d.point((x + dx, y + dy), fill=color)

        def candle(self, d, x, base, tall=5):
            d.rectangle([x - 1, base - tall, x + 1, base], fill=(238, 226, 204), outline=None)
            d.line([(x + 1, base - tall), (x + 1, base)], fill=(186, 166, 150))
            d.line([(x - 2, base + 1), (x + 2, base + 1)], fill=gold_dark)
            d.point((x, base - tall - 1), fill=ink)
            d.point([(x, base - tall - 2), (x, base - tall - 3)], fill=(255, 226, 120))
            d.point((x, base - tall - 4), fill=(250, 150, 70))

        def pile(self, d, x, base, seed):
            """Libros tumbados."""
            for k in range(3):
                color = BOOKS[(seed + k * 2) % len(BOOKS)]
                shift = (seed + k) % 2
                y = base - k * 3
                d.rectangle([x - 6 + shift, y - 2, x + 5 + shift, y], fill=color)
                d.line([(x - 6 + shift, y - 2), (x + 5 + shift, y - 2)], fill=mix(color, white, 0.35))
                d.line([(x - 5 + shift, y - 1), (x + 5 + shift, y - 1)], fill=(232, 222, 202))

        def table(self, d, cx, base):
            """La mesa de encantamientos: obsidiana, paño rojo, diamantes y el libro abierto en el aire."""
            d.rectangle([cx - 15, base - 13, cx + 15, base], fill=(32, 24, 50), outline=ink)
            for k in range(12):
                d.point((cx - 13 + k * 17 % 27, base - 9 + k * 5 % 9), fill=(74, 54, 112))
            d.rectangle([cx - 16, base - 15, cx + 16, base - 11], fill=(166, 40, 58), outline=ink)
            d.line([(cx - 15, base - 14), (cx + 15, base - 14)], fill=(224, 88, 96))
            for x in (cx - 13, cx + 11):
                d.rectangle([x, base - 13, x + 2, base - 10], fill=(110, 226, 226))
                d.point((x, base - 13), fill=white)
            y = base - 22
            for side in (-1, 1):
                a, b = cx + side, cx + side * 10
                d.polygon([(a, y + 2), (b, y - 1), (b, y + 3), (a, y + 6)], fill=(240, 232, 212), outline=violet_dark)
                for line in (1, 3):
                    d.line([(cx + side * 3, y + line + 1), (cx + side * 8, y + line - 1)], fill=(160, 136, 170))
            d.line([(cx, y + 1), (cx, y + 7)], fill=gold)

        # ---- escenas

        def editor(self, d, last):
            # Cabecera: lo que dejan libre los seis botones es un estante con una vela.
            self.shelf(d, 116, 17, width - 5, 34, 5)
            # La novena columna, donde a veces sale la flecha de página: más estantes.
            for k, y in enumerate((35, 53, 71)):
                self.shelf(d, 151, y, width - 5, y + 17, 11 + k * 4)
            for k, y in enumerate((35, 53, 71)):
                self.shelf(d, 4, y, 6, y + 17, 3)
            top, floor, base = 89, last + 8, last + 17
            d.rectangle([4, top, width - 5, floor], fill=(40, 28, 62))
            for y0, seed in ((top, 2), (top + 13, 9)):
                self.shelf(d, 4, y0, 47, y0 + 12, seed)
                self.shelf(d, 104, y0, 149, y0 + 12, seed + 6)
            for x in (48, 103):  # los postes de las estanterías
                d.rectangle([x - 1, top, x, floor], fill=wood, outline=None)
                d.line([(x - 1, top), (x - 1, floor)], fill=wood_light)
            self.planks(d, 4, floor, width - 5, base)
            d.line([(4, floor), (width - 5, floor)], fill=wood_light)
            # Alfombra, resplandor y mesa.
            d.ellipse([46, floor + 2, 106, base], fill=violet_dark, outline=gold_dark)
            self.glow(d, 76, top + 12, 27, (168, 120, 255), 0.55, (50, top, 101, floor - 1))
            self.table(d, 76, last + 13)
            for k, (x, y) in enumerate(((54, 3), (63, 1), (87, 2), (95, 7), (58, 12), (92, 17), (52, 20), (73, 0), (98, 24))):
                self.glyph(d, x, top + y, k, white if k % 4 == 0 else rune)
            # Runas que salen de los libros hacia la mesa.
            for k, (x, y) in enumerate(((40, 7), (30, 16), (110, 12), (124, 4), (138, 17))):
                self.glyph(d, x, top + y, k + 2, mix(rune, violet, 0.25))
            self.pile(d, 14, last + 14, 1)
            self.candle(d, 30, last + 13, 6)
            self.candle(d, 118, last + 13, 5)
            self.pile(d, 136, last + 14, 4)
            for x in (30, 118):
                self.glow(d, x, last + 5, 9, (255, 190, 90), 0.4, (4, top, width - 5, base))

        def desk(self, d, last):
            """El escritorio de la lista, en la fila de los botones."""
            d.rectangle([4, last, width - 5, last + 12], fill=(40, 28, 62))
            for k, x in enumerate((9, 27, 48, 64, 100, 118, 134, 146)):
                self.glyph(d, x, last + 1 + k * 5 % 4, k, mix(rune, violet, 0.35 * (k % 2)))
            for y, fill in ((12, wood_light), (13, wood), (14, wood), (15, wood), (16, wood), (17, wood_dark)):
                d.line([(4, last + y), (width - 5, last + y)], fill=fill)
            self.pile(d, 34, last + 12, 1)
            self.pile(d, 52, last + 12, 3)
            self.candle(d, 68, last + 11, 5)
            self.candle(d, 102, last + 11, 4)
            icons_y = last + 12
            # Tintero con su pluma y una bola de cristal.
            d.rectangle([109, icons_y - 5, 115, icons_y], fill=(54, 70, 140), outline=ink)
            d.line([(112, icons_y - 6), (118, icons_y - 11)], fill=white)
            d.line([(113, icons_y - 6), (119, icons_y - 10)], fill=(180, 170, 210))
            d.ellipse([124, icons_y - 10, 133, icons_y - 1], fill=(120, 90, 200), outline=ink)
            d.point([(126, icons_y - 8), (127, icons_y - 8), (126, icons_y - 7)], fill=white)
            d.rectangle([125, icons_y - 1, 132, icons_y], fill=gold_dark)
            for x in (68, 102):
                self.glow(d, x, last + 4, 8, (255, 190, 90), 0.4, (4, last, width - 5, last + 17))

        # ---- montaje

        def decorate(self, d, rows, content):
            last = 17 + (rows - 1) * 18
            if self.menu == 'enchantments':
                self.desk(d, last)
            else:
                self.editor(d, last)
            d.line([(4, last + 18), (width - 5, last + 18)], fill=self.edge)

        def frame_border(self, d, h):
            """Tapa de libro: cuero violeta con pespunte dorado y cantoneras con una gema."""
            w = width - 1
            for box in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
                d.rectangle(box, fill=violet, outline=ink)
            for a, b, c, e in ((2, 2, w - 2, 2), (1, h - 2, w - 1, h - 2), (2, 2, 2, h - 3), (w - 1, 1, w - 1, h - 2)):
                d.line([(a, b), (c, e)], fill=violet_dark)
            for x in range(14, w - 12, 5):
                for y in (1, h - 3):
                    d.line([(x, y), (x + 2, y)], fill=gold)
            for y in range(12, h - 10, 5):
                for x in (1, w - 2):
                    d.line([(x, y), (x, y + 2)], fill=gold)
            for x, y, sx, sy in ((0, 0, 1, 1), (w, 0, -1, 1), (0, h - 1, 1, -1), (w, h - 1, -1, -1)):
                d.polygon([(x, y), (x + sx * 10, y), (x, y + sy * 10)], fill=gold, outline=ink)
                d.line([(x + sx, y + sy), (x + sx * 7, y + sy)], fill=mix(gold, white, 0.5))
                d.rectangle(sorted_box(x + sx * 2, y + sy * 2, x + sx * 3, y + sy * 3), fill=(110, 226, 226))

    def sorted_box(a, b, c, e):
        return [min(a, c), min(b, e), max(a, c), max(b, e)]

    mj.FAMILIES['biblioteca'] = Biblioteca()
    mj.ICONS.update(icons)
    return mj.FAMILIES['biblioteca']


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def arrow(m, draw):
    """Flecha con su placa entera: sale encima de lo que haya pintado debajo."""
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (36, 24, 58, 255))
    d = ImageDraw.Draw(image)
    d.rectangle([0, 0, 15, 15], outline=m.INK)
    d.rectangle([1, 1, 14, 14], outline=RIM)
    draw(d, 8, 8)
    return image


def main(maquinas, preview_file):
    sys.dont_write_bytecode = True
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    tools = load('dungeons_menus', ROOT / 'tools' / 'dungeons' / 'menus.py')
    others = [tools.SPRITES] + [load(f'{t}_menus', ROOT / 'tools' / t / 'menus.py').SPRITES for t in
                                ('effects', 'seasons', 'ascension')]
    tools.NS, tools.OUT = NS, OUT
    family = biblioteca(m, mj, tools, others)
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
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'enchantments' / 'arte' / 'menus.png')
