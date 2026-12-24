"""Fondos dibujados de los menús de SackResourcePack, dentro de su jar (namespace sackresourcepack).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-FX, con una
familia propia, «fábrica»: la planta que empaqueta, con las máquinas en el panel y la cinta de cajas en el explorador.
La placa del título es oscura porque los títulos van en dorado. `menus.pack: auto` los usa quien tenga el paquete.

Por menú: contenido (huecos; el ítem real va encima) e iconos (placa con su dibujo; en Java el ítem pasa a «invisible»
con SrpMenus.button y conserva nombre y lore). Las casillas son las constantes *_SLOT de cada GUI: si cambias una aquí,
cámbiala también allí (lo vigila MenuArtTest). Las flechas de página y la luz del modo desarrollo van en un ítem.

Desde la raíz del repo:

    python -I tools/sackresourcepack/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import sys
from pathlib import Path

NS = 'sackresourcepack'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'sackresourcepack' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'dashboard': ('fabrica', 5, list(range(9, 36)), {4: 'tablilla', 36: 'yunque', 37: 'validar', 38: 'publicar',
                                                     39: 'ojo', 40: 'lupa', 44: 'cerrar'}, []),
    'assets': ('fabrica', 5, list(range(36)), {40: 'embudo', 44: 'volver'}, []),
}
DEV_MODE_SLOT = 39  # solo para la vista previa

# Piezas a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'caja': ['bbbbbbbbbbb', 'bBBByyBBBBb', 'bbbbbyybbbb', 'bbbbByybbbb', 'bbbbbyybbbB', 'bbbbbbbbbBB', 'bccbbbbbbbB',
             'bccbbbbbbBB', 'BBBBBBBBBBB'],
    'caja_abierta': ['b....r....b', '.b..rrr..b.', '..b.rrr.b..', 'bbbbbbbbbBB', 'bBBBBBBBBBB', 'bbbbbbbbbbB', 'bccbbbbbbbB',
                     'bccbbbbbbBB', 'BBBBBBBBBBB'],
    'caja_azul': ['ttttttttttt', 'tTTTwwTTTTt', 'tttttwwtttt', 'tttttwwtttT', 'tttttttttTT', 'twwtttttttT', 'twwttttttTT',
                  'TTTTTTTTTTT'],
    'prensa': ['.ggggggggg.', '.gGGGGGGGg.', '....dGd....', '....dGd....', '....dGd....', '..ddddddd..', '..dGGGGGd..',
               '...........', '...ttttT...', '...ttTtT...', 'ggggggggggg', 'dGGGGGGGGGd', 'ddddddddddd'],
    'caldera': ['.....g.....', '....ggg....', '..ggggggG..', '.gwgggggGG.', '.ggwwwwgGG.', '.ggwrkwgGG.', '.ggwwkwgGG.',
                '.ggggggGGG.', '.GooyyooGG.', '.GoyyyyoGG.', '..GGGGGGG..', '..d.....d..'],
    'brazo': ['...ooo.....', '..oyyyoo...', '..ooo.ooo..', '..oo....oo.', '..oo....g.g', '..oo....g.g', '.oooo......',
              '.oyyo......', 'ddddddd....', 'dGGGGGd....'],
    'torre_control': ['...r...r...', '...g...g...', 'ddddddddddd', 'dTTTwTTTTTd', 'dTTwTTyTTTd', 'dTwTTyyyTTd', 'dTTTTTTTTTd',
                      'ddddddddddd', 'dgrgygggggd', 'dGGGGGGGGGd', 'ddddddddddd'],
}
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}

# Qué hay sobre la cinta, por columna. Las que faltan son de los botones.
WALL = {0: 'caldera', 1: 'prensa', 2: 'caja', 6: 'caja_azul', 7: 'brazo', 8: 'torre_control'}
BELTS = {'dashboard': {5: 'caja', 6: 'caja_abierta', 7: 'caja_azul'},
         'assets': {0: 'caja', 1: 'caja_azul', 2: 'caja_abierta', 3: 'caja', 5: 'caja_abierta', 6: 'caja', 7: 'caja_azul'}}


def fabrica(m, mj, tools, others):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    cyan = (104, 212, 232)  # el filo de las placas: MenuArtTest lo busca, así que no se usa en nada más
    steel, steel_light, steel_dark = (72, 90, 102), (120, 142, 152), (40, 52, 62)
    yellow, yellow_dark = (240, 190, 60), (166, 116, 36)
    rows_by_name = {k: v for source in (*others, SPRITES) for k, v in source.items()}
    icons = {name: tools.sprite(rows) for name, rows in rows_by_name.items()}

    class Fabrica(mj.Family):
        name = 'fabrica'
        base, light, dark, edge = (66, 82, 92), (142, 164, 172), (34, 44, 54), (16, 20, 26)
        slot_fill, slot_shadow, slot_light = (46, 58, 68), (24, 32, 40), (124, 148, 156)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = (222, 230, 232), (16, 20, 26), cyan
        tile_face, tile_rim = (28, 40, 50), cyan
        menu = ''

        # ---- paredes y suelos

        def fill(self, d, x0, y0, x1, y1):
            if y0 <= 1:
                self.panels(d, x0, y0, x1, y1)
            else:
                self.floor(d, x0, y0, x1, y1)

        def panels(self, d, x0, y0, x1, y1):
            """Pared de chapas remachadas."""
            for y in range(y0, y1 + 1):
                d.line([(x0, y), (x1, y)], fill=mix(steel, steel_dark, (y - y0) / max(1, y1 - y0) * 0.6))
            for x in range(x0, x1 + 1, 22):
                d.line([(x, y0), (x, y1)], fill=steel_dark)
                d.line([(x + 1, y0), (x + 1, y1)], fill=mix(steel, steel_light, 0.45))
                for y in range(y0 + 4, y1, 9):
                    d.point([(x + 4, y), (x + 18, y)], fill=steel_light)
                    d.point([(x + 4, y + 1), (x + 18, y + 1)], fill=steel_dark)

        def floor(self, d, x0, y0, x1, y1):
            """Suelo de rejilla."""
            d.rectangle([x0, y0, x1, y1], fill=(52, 60, 68))
            for y in range(y0, y1 + 1, 4):
                for x in range(x0 + (y // 4 % 2) * 4, x1, 8):
                    d.line([(x, y), (min(x1, x + 3), y)], fill=(78, 88, 96))
                    if y < y1:
                        d.line([(x, y + 1), (min(x1, x + 3), y + 1)], fill=(34, 42, 48))

        def pill(self, d, x1):
            face = (22, 32, 40)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=yellow)

        # ---- piezas

        def put(self, d, name, x, base):
            rows = rows_by_name[name]
            icons[name](d, x, base - len(rows) + len(rows) // 2)

        def lamp(self, d, x, y):
            """Foco del techo con su cono de luz."""
            px = d._image.load()
            for dy in range(1, 14):
                for cx in range(max(4, x - 3 - dy // 2), min(width - 5, x + 3 + dy // 2) + 1):
                    px[cx, y + dy] = (*mix(px[cx, y + dy][:3], (255, 226, 150), 0.34 - dy * 0.022), 255)
            d.rectangle([x - 3, y - 1, x + 3, y], fill=yellow, outline=ink)

        def pipe(self, d, y, x0, x1):
            d.rectangle([x0, y, x1, y + 3], fill=(176, 104, 66), outline=ink)
            d.line([(x0 + 1, y + 1), (x1 - 1, y + 1)], fill=(226, 156, 104))
            for x in range(x0 + 9, x1 - 4, 24):
                d.rectangle([x, y - 1, x + 3, y + 4], fill=(138, 78, 54), outline=ink)

        def belt(self, d, y):
            """Cinta transportadora de lado a lado."""
            d.rectangle([4, y, width - 5, y + 5], fill=(34, 36, 42), outline=ink)
            for x in range(6, width - 6, 6):
                d.line([(x, y + 1), (x + 2, y + 1)], fill=(96, 102, 110))
            for x in range(8, width - 6, 9):
                d.rectangle([x, y + 2, x + 2, y + 4], fill=steel_light)
                d.point((x + 1, y + 3), fill=ink)

        # ---- montaje

        def decorate(self, d, rows, content):
            last = 17 + (rows - 1) * 18
            self.panels(d, 4, last, width - 5, last + 17)
            for x in (50, 126):
                self.lamp(d, x, last + 1)
            self.belt(d, last + 12)
            for col, name in BELTS[self.menu].items():
                self.put(d, name, 16 + col * 18, last + 11)
            if self.menu == 'dashboard':
                self.pipe(d, 18, 4, width - 5)
                d.rectangle([4, 32, width - 5, 34], fill=(34, 36, 42))
                d.line([(4, 32), (width - 5, 32)], fill=steel_light)
                for col, name in WALL.items():
                    self.put(d, name, 16 + col * 18, 31)
            d.line([(4, last + 18), (width - 5, last + 18)], fill=self.edge)

        def frame_border(self, d, h):
            """Marco de franjas de aviso, amarillo y negro, con una tuerca en cada esquina."""
            w = width - 1
            for y in range(h):
                for x in range(w + 1):
                    if min(x, y, w - x, h - 1 - y) in (1, 2):
                        stripe = (x + y) // 5 % 2
                        d.point((x, y), fill=(yellow if min(x, y) == 1 else mix(yellow, yellow_dark, 0.45)) if stripe
                                else (40, 42, 48))
            for i in (0, 3):
                d.rectangle([i, i, w - i, h - 1 - i], outline=ink)
            for x, y in ((4, 3), (w - 4, 3), (4, h - 4), (w - 4, h - 4)):
                d.rectangle([x - 4, y - 3, x + 4, y + 3], fill=steel, outline=ink)
                d.line([(x - 3, y - 2), (x + 3, y - 2)], fill=steel_light)
                d.rectangle([x - 1, y - 1, x + 1, y + 1], fill=steel_dark)
                d.point((x, y), fill=steel_light)

    mj.FAMILIES['fabrica'] = Fabrica()
    mj.ICONS.update(icons)
    return mj.FAMILIES['fabrica']


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def arrow(m, draw):
    """Flecha con su placa entera: sale encima de lo que haya pintado debajo."""
    from PIL import Image, ImageDraw
    image = Image.new('RGBA', (16, 16), (28, 40, 50, 255))
    d = ImageDraw.Draw(image)
    d.rectangle([0, 0, 15, 15], outline=m.INK)
    d.rectangle([1, 1, 14, 14], outline=(104, 212, 232))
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
    others = [tools.SPRITES, *(load(f'{mod}_menus', ROOT / 'tools' / mod / 'menus.py').SPRITES
                                 for mod in ('effects', 'ascension', 'worldforge', 'chat'))]
    tools.NS, tools.OUT = NS, OUT
    family = fabrica(m, mj, tools, others)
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
        if menu_id == 'dashboard':
            im.alpha_composite(items['on'], tuple(v + 1 for v in m.slot_xy(DEV_MODE_SLOT)))
        images.append((menu_id, im))
    for name, image in items.items():
        tools.flat_item(name, image)
    tools.preview(images, Path(preview_file), scale=3, cols=2)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'sackresourcepack' / 'arte' / 'menus.png')
