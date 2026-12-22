"""Fondos dibujados de los menús de RPGRoll-Cooking, dentro del pack del jar (namespace rpgroll_cooking).

Usa el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como Traders y Utilities, con una familia
propia, «campo», que eligió Sack el 2026-12-21: tablas verde salvia, mantel rojo a cuadros bajo los botones, horno de ladrillo
con llamas altas y, donde cabe, la repisa con ventana, macetas y horno. Cada menú de estación lleva en la fila de abajo de las recetas su propia escena.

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
    'station_fire': ('campo_fuego', *STATION),
    'book': ('campo', 6, list(range(45)), {49: 'volver', 52: 'puedo'}, [45, 47, 53]),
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

    def flames(d, y, xs, heights):
        """Llamas con base en y: lengua naranja, corazón amarillo y punta blanca."""
        for x, h in zip(xs, heights):
            d.polygon([(x - 3, y), (x - 3, y - h // 3), (x, y - h), (x + 1, y - h // 2), (x + 3, y - h // 3), (x + 3, y)], fill=(232, 84, 36))
            d.polygon([(x - 2, y), (x - 1, y - h * 2 // 3), (x + 2, y - h // 4), (x + 2, y)], fill=FIRE)
            d.polygon([(x - 1, y), (x, y - h // 2), (x + 1, y)], fill=GLOW)

    def bricks(d, x0, y0, x1, y1):
        R(d, x0, y0, x1, y1, (176, 88, 62))
        for k, y in enumerate(range(y0, y1 + 1, 4)):
            L(d, x0, y, x1, y, (128, 58, 44))
            for x in range(x0 + (k % 2) * 4, x1 + 1, 8):
                L(d, x, y, x, min(y + 3, y1), (128, 58, 44))
        R(d, x0, y0, x1, y1, None, INK)

    class Campo(mj.Family):
        """Cocina de campo: tablas verde salvia, mantel rojo a cuadros, madera clara y placas rojas."""
        name = 'campo'
        base, light, dark, edge = (150, 182, 146), (190, 214, 180), (110, 144, 112), (54, 52, 44)
        slot_fill, slot_shadow, slot_light = (222, 194, 148), (160, 124, 82), (250, 232, 196)
        plate, plate_edge, accent = (255, 250, 236), (92, 74, 54), (204, 62, 54)
        tile_face, tile_rim = (58, 84, 68), (204, 62, 54)
        red, pink, cloth = (204, 62, 54), (234, 146, 134), (252, 244, 230)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for x in range(x0, x1 + 1, 14):
                L(d, x, y0, x, y1, self.dark)
                if x + 1 <= x1:
                    L(d, x + 1, y0, x + 1, y1, self.light)

        def frame_border(self, d, h):
            super().frame_border(d, h)
            R(d, 1, 1, W - 2, h - 2, None, (246, 238, 214))

        def gingham(self, d, y0, y1):
            for y in range(y0, y1 + 1, 4):
                for x in range(2, W - 2, 4):
                    n = (x - 2) // 4 % 2 + (y - y0) // 4 % 2
                    R(d, x, y, min(x + 3, W - 3), min(y + 3, y1), (self.cloth, self.pink, self.red)[n])
            L(d, 2, y0, W - 3, y0, WHITE)
            L(d, 2, y1, W - 3, y1, (150, 40, 38))

        def decorate(self, d, rows, content):
            if rows == 6: self.gingham(d, 107, 124)

        def banner(self, d, y0, y1):
            """Repisa con macetas y pan, ventana con toldo y horno de ladrillo encendido."""
            x0, x1 = 4, W - 5
            brown = (150, 110, 70)
            R(d, x0, y0, x1, y1, (246, 232, 200))
            R(d, x0, y1 - 3, x1, y1, (196, 148, 92))
            L(d, x0, y1 - 3, x1, y1 - 3, (232, 192, 136))
            for x, color in ((10, (112, 176, 84)), (23, (236, 120, 130))):
                d.ellipse([x - 1, y0 + 3, x + 7, y0 + 9], fill=color, outline=mix(color, INK, 0.5))
                d.polygon([(x, y1 - 8), (x + 6, y1 - 8), (x + 5, y1 - 4), (x + 1, y1 - 4)], fill=(204, 112, 66), outline=(120, 60, 36))
            R(d, 38, y0 + 1, 82, y1 - 4, (146, 208, 236), brown)
            d.ellipse([67, y0 + 5, 73, y0 + 11], fill=(255, 232, 120))
            d.polygon([(39, y1 - 5), (48, y1 - 9), (58, y1 - 6), (70, y1 - 8), (81, y1 - 6), (81, y1 - 5)], fill=(112, 176, 84))
            L(d, 60, y0 + 1, 60, y1 - 4, brown)
            for k, x in enumerate(range(38, 80, 6)):
                d.polygon([(x, y0 + 1), (x + 6, y0 + 1), (x + 3, y0 + 5)], fill=(self.red, self.cloth)[k % 2])
            d.pieslice([89, y0 + 3, 111, y1 + 4], 180, 360, fill=(222, 146, 70), outline=(120, 70, 34))
            for x in (95, 100, 105):
                L(d, x, y0 + 6, x + 1, y0 + 8, (252, 220, 160))
            bricks(d, 118, y0, 167, y1)
            d.pieslice([125, y0 + 1, 160, y1 + 14], 180, 360, fill=(40, 22, 22), outline=INK)
            flames(d, y1 - 1, (131, 137, 143, 149, 155), (6, 9, 12, 9, 6))
            R(d, 129, y1 - 1, 156, y1, (112, 66, 38))
            R(d, x0, y0, x1, y1, None, self.edge)

    class Fuego(Campo):
        """Olla, sartén y parrilla: la fila de estado es la boca de un horno de ladrillo, con leña y llamas altas."""
        name = 'campo_fuego'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            bricks(d, 2, 71, W - 3, 88)
            R(d, 2, 74, W - 3, 88, (40, 22, 22))
            for x in range(4, W - 6, 14):
                R(d, x, 84, x + 10, 88, (112, 66, 38), INK)
                R(d, x + 9, 85, x + 10, 87, (196, 140, 84))

        def tile(self, d, cx, cy, color, size=9):
            """Las placas del horno son de hierro, para que las llamas destaquen; las del mantel, rojas."""
            iron = 71 <= cy <= 88
            self.tile_face, self.tile_rim = ((44, 36, 36), (134, 130, 134)) if iron else (Campo.tile_face, Campo.tile_rim)
            super().tile(d, cx, cy, (84, 80, 86) if iron else color, size)

        def finish(self, d, rows, content, icons, sockets):
            flames(d, 88, [6 + 18 * k for k in range(10)], (12, 15) * 5)
            flames(d, 88, (147, 155), (13, 10))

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

    for family in (Campo(), Fuego()):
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
    MENUS['muestra'] = ('campo', 3, [], {11: 'libro', 13: 'puedo', 15: 'recoger', 22: 'cerrar'}, [])  # solo en la lámina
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
