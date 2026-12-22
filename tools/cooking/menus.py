"""Fondos dibujados de los menús de RPGRoll-Cooking, dentro del pack del jar (namespace rpgroll_cooking).

Usa el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como Traders y Utilities, con una familia
propia, «taberna», que eligió Sack el 2026-12-21: muro de piedra con hierro, mantel rojo a cuadros bajo los botones, hogar de leña
y, donde cabe, la cocina con ventana, ollas, ajos y horno. Cada menú de estación lleva en la fila de abajo de las recetas su propia escena.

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
    'station_fire': ('taberna_fuego', *STATION),
    'book': ('taberna', 6, list(range(45)), {49: 'volver', 52: 'puedo'}, [45, 47, 53]),
}


def kitchen(m, mj):
    """La familia, sus variantes por estación y sus iconos. En una función porque hereda del generador, importado por ruta."""
    ink, white, mix = m.INK, m.WHITE, m.mix
    cream, copper, copper_light, red, green = (238, 226, 198), (206, 122, 72), (244, 178, 124), (190, 54, 46), (96, 164, 74)
    W, INK, WHITE = m.W, m.INK, m.WHITE
    FIRE, GLOW = (246, 132, 48), (255, 224, 120)

    def R(d, x0, y0, x1, y1, fill, outline=None):
        d.rectangle([x0, y0, x1, y1], fill=fill, outline=outline)

    def L(d, x0, y0, x1, y1, fill):
        d.line([(x0, y0), (x1, y1)], fill=fill)

    def flames(d, y, xs, h=7):
        for x in xs:
            d.polygon([(x - 2, y), (x, y - h), (x + 2, y)], fill=FIRE)
            L(d, x, y - h // 2, x, y, GLOW)

    class Taberna(mj.Family):
        """Muro de piedra, hierro negro, pergamino y mantel rojo a cuadros."""
        name = 'taberna'
        base, light, dark, edge = (104, 100, 100), (138, 134, 130), (66, 62, 66), (26, 20, 22)
        slot_fill, slot_shadow, slot_light = (62, 46, 38), (32, 22, 20), (112, 84, 62)
        plate, plate_edge, accent = (226, 200, 150), (40, 26, 20), (150, 100, 50)
        tile_face, tile_rim = (58, 84, 68), (204, 62, 54)
        red, pink, cloth = (204, 62, 54), (234, 146, 134), (252, 244, 230)
        wood, wood_l, wood_d = (110, 70, 40), (150, 100, 58), (66, 40, 26)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for r, y in enumerate(range(y0, y1 + 1, 9)):
                L(d, x0, y, x1, y, self.dark)
                for c, x in enumerate(range(x0 - (r % 2) * 9, x1 + 1, 18)):
                    w, e = max(x, x0), min(x + 17, x1)
                    if w > x1 or e <= w: continue
                    tone = ((104, 100, 100), (114, 108, 104), (94, 92, 96))[(r * 2 + c) % 3]
                    R(d, w, min(y + 1, y1), e, min(y + 8, y1), tone)
                    L(d, w, min(y + 1, y1), e, min(y + 1, y1), self.light)
                    L(d, e, y, e, min(y + 8, y1), self.dark)

        def gingham(self, d, y0, y1):
            """Mantel rojo a cuadros, bajo los botones."""
            for y in range(y0, y1 + 1, 4):
                for x in range(2, W - 2, 4):
                    n = (x - 2) // 4 % 2 + (y - y0) // 4 % 2
                    R(d, x, y, min(x + 3, W - 3), min(y + 3, y1), (self.cloth, self.pink, self.red)[n])
            L(d, 2, y0, W - 3, y0, WHITE); L(d, 2, y1, W - 3, y1, (150, 40, 38))

        def frame_border(self, d, h):
            super().frame_border(d, h)
            R(d, 1, 1, W - 2, h - 2, None, self.wood_l)
            for x in (1, W - 8):
                for y in (1, h - 8):
                    R(d, x, y, x + 6, y + 6, (56, 52, 58), INK)
                    R(d, x + 2, y + 2, x + 3, y + 3, (186, 182, 188))

        def decorate(self, d, rows, content):
            if rows == 6:
                self.gingham(d, 107, 124)

        def banner(self, d, y0, y1):
            """Cocina encendida: ventana, estante con ollas de cobre, ristra de ajos y horno."""
            x0, x1 = 4, W - 5
            d.rectangle([x0, y0, x1, y1], fill=(92, 58, 48))
            for y in range(y0 + 3, y1, 5):
                d.line([(x0, y), (x1, y)], fill=(74, 46, 40))
            d.rectangle([12, y0 + 2, 34, y1 - 3], fill=(150, 206, 232), outline=self.wood_d)
            d.line([(23, y0 + 2), (23, y1 - 3)], fill=self.wood_d)
            d.polygon([(13, y1 - 4), (20, y1 - 9), (27, y1 - 6), (33, y1 - 8), (33, y1 - 4)], fill=green)
            d.rectangle([42, y0 + 9, 92, y0 + 10], fill=self.wood_d)
            for x, w, color in ((45, 10, copper), (59, 12, copper), (76, 9, (52, 92, 148))):
                d.rectangle([x, y0 + 4, x + w, y0 + 8], fill=color, outline=INK)
                d.line([(x + 1, y0 + 5), (x + 2, y0 + 7)], fill=mix(color, WHITE, 0.6))
            for k in range(4):
                d.ellipse([100 + (k % 2) * 3, y0 + 1 + k * 3, 103 + (k % 2) * 3, y0 + 4 + k * 3], fill=WHITE, outline=(170, 150, 130))
            d.rectangle([116, y0 + 3, 158, y1], fill=(132, 70, 54), outline=INK)
            d.pieslice([124, y0 + 4, 150, y1 + 8], 180, 360, fill=(38, 22, 22))
            for fx, fh in ((130, 6), (136, 9), (142, 6)):
                d.polygon([(fx - 3, y1 - 1), (fx, y1 - 1 - fh), (fx + 3, y1 - 1)], fill=FIRE)
                d.polygon([(fx - 1, y1 - 1), (fx, y1 - fh + 3), (fx + 1, y1 - 1)], fill=GLOW)
            d.rectangle([x0, y0, x1, y1], outline=self.edge)

    class Fuego(Taberna):
        """Olla, sartén y parrilla: la fila de estado es el hogar, con leña, brasas y llamas."""
        name = 'taberna_fuego'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            R(d, 2, 71, W - 3, 88, (30, 24, 28))
            for x in range(4, W - 6, 14):
                R(d, x, 83, x + 10, 87, self.wood_d, INK); R(d, x + 9, 84, x + 10, 86, self.wood_l)
            for x in range(3, W - 4, 5): R(d, x, 86, x + 1, 87, FIRE if x % 2 else (190, 50, 36))

        def tile(self, d, cx, cy, color, size=9):
            """Las placas del hogar son de hierro; las del mantel, rojas."""
            hearth = 71 <= cy <= 88
            self.tile_face, self.tile_rim = ((44, 36, 36), (134, 130, 134)) if hearth else (type(self).tile_face, type(self).tile_rim)
            super().tile(d, cx, cy, color, size)

        def finish(self, d, rows, content, icons, sockets):
            flames(d, 89, range(6, W, 18), 9)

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

    for family in (Taberna(), Fuego()):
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
    for n, slot in enumerate([s for s in content if s < 27][:22] + [s for s in (36, 37) if s in content]):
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
    MENUS['muestra'] = ('taberna', 3, [], {11: 'libro', 13: 'puedo', 15: 'recoger', 22: 'cerrar'}, [])  # solo en la lámina
    m, images, _ = build(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'))
    icons = iconos.lamina()
    shots = [sample(m, k, v).resize((v.width * 3, v.height * 3), Image.NEAREST) for k, v in images.items()]
    icons = icons.crop((0, 0, icons.width, icons.height - 60))
    sheet = Image.new('RGBA', (shots[0].width * 2 + 30, icons.height + shots[0].height + shots[2].height + 40), (139, 139, 139, 255))
    x, y = 10, icons.height + 20
    sheet.alpha_composite(icons, (10, 10))
    sheet.alpha_composite(shots[0], (x, y))
    sheet.alpha_composite(shots[1], (x + shots[0].width + 10, y))
    sheet.alpha_composite(shots[2], (x, y + shots[0].height + 10))
    sheet.save(ROOT / 'docs' / 'cooking' / 'arte' / 'lamina.png')
