"""Fondos dibujados de los menús de RPGRoll-Cooking, dentro del pack del jar (namespace rpgroll_cooking).

Usa el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como Traders y Utilities, con una familia
propia, «fogon»: azulejo crema con cenefas azules, encimera de madera oscura y filo de cobre. Cada menú de estación lleva en
la fila de abajo de las recetas su propia escena.

Formato: una fuente por menú (font/menus/<id>.json) con el glifo U+E000 y dos espacios (U+F801 lleva el dibujo al borde del
menú, U+F802 devuelve el cursor al título), y los ítems sueltos items/menus/<nombre>.json.

Por menú: contenido (huecos; el ítem real va encima), iconos (placa con su dibujo; en Java el ítem pasa a «invisible» con
skin.button y conserva nombre y lore) y huecos (placa sin icono; el ítem se ve). Los ids y las casillas son los de las clases
*Menu del paquete gui; el script los escribe en src/test/resources/menus.json y MenuArtTest los compara.

Desde la raíz del repo:

    python tools/cooking/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import json
import sys
from pathlib import Path

NS = 'rpgroll_cooking'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'cooking' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

STATION = (6, [*range(27), *range(36, 45)], {45: 'recoger', 49: 'cerrar', 53: 'libro'}, [27, *range(28, 34), 35])

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'station_fire': ('fogon_fuego', *STATION),
    'book': ('fogon', 6, list(range(45)), {49: 'volver', 52: 'puedo'}, [45, 47, 53]),
}


def kitchen(m, mj):
    """La familia, sus variantes por estación y sus iconos. En una función porque hereda del generador, importado por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    cream, blue, blue_light = (238, 226, 198), (52, 92, 148), (120, 160, 204)
    copper, copper_light, wood, wood_dark = (206, 122, 72), (244, 178, 124), (96, 60, 42), (56, 34, 28)
    fire, fire_light, red, green = (246, 132, 48), (255, 224, 120), (190, 54, 46), (96, 164, 74)

    class Fogon(mj.Family):
        name = 'fogon'
        base, light, dark, edge = cream, (255, 248, 226), (180, 158, 126), (50, 32, 30)
        slot_fill, slot_shadow, slot_light = (112, 72, 50), (64, 40, 32), (176, 122, 82)
        plate, plate_edge, accent = (252, 242, 216), (50, 32, 30), copper
        tile_face, tile_rim = (62, 40, 36), copper

        def fill(self, d, x0, y0, x1, y1):
            """Azulejos de 12 px; uno de cada pocos lleva una flor azul."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for r, y in enumerate(range(y0, y1 + 1, 12)):
                for c, x in enumerate(range(x0, x1 + 1, 12)):
                    ex, ey = min(x + 11, x1), min(y + 11, y1)
                    d.line([(x, ey), (ex, ey)], fill=self.dark)
                    d.line([(ex, y), (ex, ey)], fill=self.dark)
                    d.line([(x, y), (ex, y)], fill=self.light)
                    if (r * 3 + c * 2) % 5 == 0 and ex - x == 11 and ey - y == 11:
                        d.rectangle([x + 5, y + 2, x + 6, y + 8], fill=blue_light)
                        d.rectangle([x + 2, y + 5, x + 9, y + 6], fill=blue_light)
                        d.rectangle([x + 5, y + 5, x + 6, y + 6], fill=blue)
                        for px, py in ((3, 3), (8, 3), (3, 8), (8, 8)):
                            d.point((x + px, y + py), fill=blue)

        def frame_border(self, d, h):
            super().frame_border(d, h)
            d.rectangle([1, 1, width - 2, h - 2], outline=copper)
            d.line([(1, 1), (width - 2, 1)], fill=copper_light)
            d.line([(1, 1), (1, h - 2)], fill=copper_light)
            for x in (2, width - 3):
                for y in (2, h - 3):
                    d.point((x, y), fill=copper_light)

        def counter(self, d, row):
            """Encimera de madera de lado a lado bajo una fila."""
            y = 17 + row * 18
            d.rectangle([2, y, width - 3, y + 17], fill=wood)
            d.line([(2, y), (width - 3, y)], fill=copper_light)
            d.line([(2, y + 1), (width - 3, y + 1)], fill=copper)
            for k in range(3):
                d.line([(6 + k * 47, y + 6 + k * 4), (40 + k * 47, y + 6 + k * 4)], fill=mix(wood, ink, 0.3))
            d.line([(2, y + 17), (width - 3, y + 17)], fill=wood_dark)

        def decorate(self, d, rows, content):
            if rows == 6:
                self.counter(d, 5)

        def banner(self, d, y0, y1):
            """Cocina encendida: ventana, estante con ollas de cobre, ristra de ajos y horno."""
            x0, x1 = 4, width - 5
            d.rectangle([x0, y0, x1, y1], fill=(92, 58, 48))
            for y in range(y0 + 3, y1, 5):
                d.line([(x0, y), (x1, y)], fill=(74, 46, 40))
            d.rectangle([12, y0 + 2, 34, y1 - 3], fill=(150, 206, 232), outline=wood_dark)
            d.line([(23, y0 + 2), (23, y1 - 3)], fill=wood_dark)
            d.polygon([(13, y1 - 4), (20, y1 - 9), (27, y1 - 6), (33, y1 - 8), (33, y1 - 4)], fill=green)
            d.rectangle([42, y0 + 9, 92, y0 + 10], fill=wood_dark)
            for x, w, color in ((45, 10, copper), (59, 12, copper), (76, 9, blue)):
                d.rectangle([x, y0 + 4, x + w, y0 + 8], fill=color, outline=ink)
                d.line([(x + 1, y0 + 5), (x + 2, y0 + 7)], fill=mix(color, white, 0.6))
            for k in range(4):
                d.ellipse([100 + (k % 2) * 3, y0 + 1 + k * 3, 103 + (k % 2) * 3, y0 + 4 + k * 3], fill=white, outline=(170, 150, 130))
            d.rectangle([116, y0 + 3, 158, y1], fill=(132, 70, 54), outline=ink)
            d.pieslice([124, y0 + 4, 150, y1 + 8], 180, 360, fill=(38, 22, 22))
            for fx, fh in ((130, 6), (136, 9), (142, 6)):
                d.polygon([(fx - 3, y1 - 1), (fx, y1 - 1 - fh), (fx + 3, y1 - 1)], fill=fire)
                d.polygon([(fx - 1, y1 - 1), (fx, y1 - fh + 3), (fx + 1, y1 - 1)], fill=fire_light)
            d.rectangle([x0, y0, x1, y1], outline=self.edge)

        def tile(self, d, cx, cy, color, size=9):
            super().tile(d, cx, cy, copper, size)

    class Fuego(Fogon):
        """Olla, sartén y parrilla: la fila de estado es un fogón de ladrillo con brasas."""
        name = 'fogon_fuego'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            y0, y1 = 17 + 3 * 18, 17 + 4 * 18 - 1
            d.rectangle([2, y0, width - 3, y1], fill=(124, 62, 48))
            for k, y in enumerate(range(y0, y1 + 1, 6)):
                d.line([(2, y), (width - 3, y)], fill=(86, 42, 36))
                for x in range(8 + (k % 2) * 8, width - 3, 16):
                    d.line([(x, y), (x, min(y + 5, y1))], fill=(86, 42, 36))
            d.rectangle([2, y1 - 2, width - 3, y1], fill=(60, 26, 24))
            for x in range(4, width - 5, 7):
                d.rectangle([x, y1 - 1, x + 3, y1], fill=fire if x % 2 else red)
                d.point((x + 1, y1 - 2), fill=fire_light)

        def finish(self, d, rows, content, icons, sockets):
            """Lenguas de fuego entre la fila de estado y los resultados."""
            y = 17 + 4 * 18
            for i in range(10):
                x = 6 + i * 18
                d.polygon([(x - 2, y), (x, y - 7), (x + 2, y)], fill=fire)
                d.line([(x, y - 3), (x, y)], fill=fire_light)

    def take(d, cx, cy):
        """Plato servido con una flecha hacia arriba: recoger todo."""
        d.ellipse([cx - 8, cy + 1, cx + 7, cy + 7], fill=cream, outline=ink)
        d.ellipse([cx - 5, cy + 2, cx + 4, cy + 5], fill=copper_light)
        d.polygon([(cx, cy - 8), (cx + 5, cy - 3), (cx + 2, cy - 3), (cx + 2, cy + 3), (cx - 2, cy + 3), (cx - 2, cy - 3), (cx - 5, cy - 3)],
                  fill=(120, 220, 120), outline=ink)

    def book(d, cx, cy):
        """Recetario abierto con un tomate en la página."""
        d.rectangle([cx - 8, cy - 5, cx + 8, cy + 6], fill=red, outline=ink)
        for x0, x1 in ((cx - 7, cx - 1), (cx + 1, cx + 7)):
            d.rectangle([x0, cy - 6, x1, cy + 4], fill=white)
        for y in (cy - 4, cy - 2, cy, cy + 2):
            d.line([(cx + 2, y), (cx + 6, y)], fill=(150, 130, 120))
        d.rectangle([cx - 6, cy - 2, cx - 3, cy + 1], fill=red)
        d.point([(cx - 5, cy - 3), (cx - 4, cy - 4)], fill=green)

    def ready(d, cx, cy):
        """Olla con la marca de «lo puedo hacer ya»."""
        d.rectangle([cx - 7, cy - 1, cx + 3, cy + 6], fill=copper, outline=ink)
        d.line([(cx - 8, cy - 2), (cx + 4, cy - 2)], fill=copper_light, width=2)
        d.line([(cx - 2, cy - 4), (cx - 2, cy - 5)], fill=ink)
        check = [(cx - 1, cy + 2), (cx + 2, cy + 5), (cx + 8, cy - 4)]
        d.line(check, fill=ink, width=4)
        d.line(check, fill=(120, 240, 130), width=2)

    for family in (Fogon(), Fuego()):
        mj.FAMILIES[family.name] = family
    mj.ICONS.update(recoger=take, libro=book, puedo=ready)
    return {}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8', newline='\n')


def build(maquinas):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    loose = kitchen(m, mj)
    mj.MENUS_JUGADOR.update(MENUS)
    return m, {menu_id: mj.build_jugador(menu_id) for menu_id in MENUS}, loose


def sample(m, menu_id, image):
    """El fondo con iconos reales encima, para juzgarlo como se ve en el juego."""
    import iconos
    im = image.copy()
    _, rows, content, _, sockets = MENUS[menu_id]
    for n, slot in enumerate([s for s in content if s < 27][:22] + [36, 37]):
        x, y = m.slot_xy(slot)
        im.alpha_composite(iconos.draw(iconos.LAMINA[n % 12]), (x + 1, y + 1))
    for slot, icon in zip(sockets, ('knife_iron', 'jar', 'tomato_soup')):
        x, y = m.slot_xy(slot)
        im.alpha_composite(iconos.draw(icon), (x + 1, y + 1))
    return im


if __name__ == '__main__':
    sys.path.insert(0, str(Path(__file__).parent))
    from PIL import Image
    import iconos
    m, images, _ = build(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'))
    icons = iconos.lamina()
    shots = [sample(m, k, v).resize((v.width * 3, v.height * 3), Image.NEAREST) for k, v in images.items()]
    sheet = Image.new('RGBA', (sum(s.width for s in shots) + 40, icons.height + shots[0].height + 20), (139, 139, 139, 255))
    sheet.alpha_composite(icons, (10, 0))
    x = 10
    for s in shots:
        sheet.alpha_composite(s, (x, icons.height + 10))
        x += s.width + 20
    sheet.save(ROOT / 'docs' / 'cooking' / 'arte' / 'lamina.png')
