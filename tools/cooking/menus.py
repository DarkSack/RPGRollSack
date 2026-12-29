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

# Las barras de nutrición, por id de Nutrient.
BARS = {'protein': (214, 74, 60), 'carbs': (226, 150, 62), 'fat': (246, 214, 98), 'fruit': (236, 96, 150), 'vegetable': (112, 184, 84)}

STATION = (6, [*range(27), *range(36, 45)], {45: 'recoger', 49: 'cerrar', 53: 'libro'}, [27, *range(28, 34), 35])

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'station_hand': ('campo_mano', *STATION),
    'station_fire': ('campo_fuego', *STATION),
    'station_oven': ('campo_horno', *STATION),
    'station_time': ('campo_tiempo', *STATION),
    'station_press': ('campo_prensa', *STATION),
    'station_banquet': ('campo_banquete', *STATION),
    'amount': ('campo', 3, [], {10: 'x1', 11: 'x4', 12: 'x16', 13: 'maximo', 15: 'volver'}, [4]),
    'hub': ('campo', 3, [], {9: 'libro', 11: 'puedo', 13: 'cultivos', 15: 'nutricion'}, [17]),
    'book': ('campo', 6, list(range(45)), {49: 'volver', 52: 'puedo'}, [45, 47, 53]),
    'recipe': ('campo_receta', 6, list(range(27, 45)), {45: 'volver', 47: 'pasos'}, [4, 11, 13, 15]),
    'steps': ('campo', 6, list(range(45)), {49: 'volver'}, [45, 47, 53]),
    'admin': ('campo', 6, list(range(45)), {47: 'problemas', 49: 'volver'}, [45, 51, 53]),
    'crops': ('campo_huerto', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'crop': ('campo_huerto', 6, [*range(19, 24), *range(37, 44)], {45: 'volver'}, [4, 28, 30, 32, 34]),
    'plant': ('campo_tierra', 3, [], {22: 'ficha'}, [4, 10, 12, 14, 16]),
    'nutrition': ('campo_mesa', 6, [r * 9 + c for r in range(5) for c in range(7)], {45: 'volver', 47: 'historial', 51: 'coleccion'},
                  [8, 17, 26, 35, 44]),
    'history': ('campo_cuaderno', 4, list(range(27)), {31: 'volver'}, [29]),
    'collection': ('campo_alacena', 6, list(range(45)), {49: 'volver'}, [45, 47, 53]),
    'problems': ('campo', 6, list(range(45)), {47: 'validar', 49: 'volver'}, [45, 53]),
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
            self.gingham(d, 107, 124) if rows == 6 else self.gingham(d, 53, 70)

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
            Campo.tile(self, d, cx, cy, (84, 80, 86) if iron else color, size)

        def finish(self, d, rows, content, icons, sockets):
            flames(d, 88, [6 + 18 * k for k in range(10)], (12, 15) * 5)
            flames(d, 88, (147, 155), (13, 10))

    def bread(d, x, y):
        d.ellipse([x, y - 8, x + 14, y + 2], fill=(222, 146, 70), outline=(120, 70, 34))
        for k in (3, 7, 11):
            L(d, x + k, y - 6, x + k - 1, y - 3, (252, 220, 160))

    def jar(d, x, y, color):
        R(d, x, y - 9, x + 7, y, color, INK)
        R(d, x + 1, y - 12, x + 6, y - 10, (214, 178, 120), INK)
        L(d, x + 2, y - 8, x + 2, y - 3, mix(color, WHITE, 0.6))

    class Mano(Campo):
        """Tabla, mortero, batidora y mesa: encimera de carnicero con cuchillos colgados y verduras a medio cortar."""
        name = 'campo_mano'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            R(d, 2, 71, W - 3, 88, (206, 158, 98), INK)
            for k, x in enumerate(range(3, W - 4, 9)):
                R(d, x, 72, min(x + 8, W - 4), 87, ((214, 168, 106), (192, 142, 84), (224, 182, 122))[k % 3])
                L(d, x, 72, x, 87, (150, 104, 60))
            # Entre los botones: tabla con tomate y cebolla, y el cuchillo clavado.
            R(d, 29, 119, 75, 122, (224, 182, 122), INK)
            for x, c in ((34, (222, 60, 48)), (44, (222, 60, 48))):
                d.ellipse([x, 111, x + 8, 119], fill=c, outline=INK)
                R(d, x + 3, 110, x + 5, 111, green)
            d.polygon([(60, 119), (60, 109), (71, 109), (71, 116)], fill=(214, 220, 228), outline=INK)
            R(d, 71, 108, 75, 111, (112, 66, 38), INK)
            d.ellipse([104, 110, 118, 122], fill=(168, 160, 152), outline=INK)
            R(d, 103, 109, 119, 113, (196, 190, 182), INK)
            L(d, 112, 110, 119, 105, (150, 104, 60))
            for x in (126, 134, 142):
                d.ellipse([x, 114, x + 6, 121], fill=(240, 160, 60), outline=INK)
                L(d, x + 3, 113, x + 4, 111, green)

    class Horno(Campo):
        """Horno culinario: bóveda de ladrillo con brasas detrás y hogazas recién hechas sobre el mantel."""
        name = 'campo_horno'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            bricks(d, 2, 71, W - 3, 88)
            for x in range(4, W - 20, 42):
                d.pieslice([x, 72, x + 40, 106], 180, 360, fill=(52, 26, 24), outline=INK)
            R(d, 2, 86, W - 3, 88, (232, 84, 36))
            for x in range(4, W - 4, 5):
                L(d, x, 86, x + 2, 86, GLOW)
            for x in (30, 46, 62, 102, 118, 134):
                bread(d, x, 119)
            for x0 in (28, 100):
                R(d, x0, 120, x0 + 50, 122, (150, 156, 166), INK)

        tile = Fuego.tile

    class Tiempo(Campo):
        """Molino, pila, fermentador, secadero y refrigerador: despensa de piedra con tinajas, hierbas colgadas y conservas."""
        name = 'campo_tiempo'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            R(d, 2, 71, W - 3, 88, (124, 128, 138), INK)
            for k, y in enumerate((72, 80)):
                for x in range(3 - k * 8, W - 4, 16):
                    R(d, max(3, x), y, min(x + 14, W - 4), y + 6, (150, 154, 164), None)
                    L(d, max(3, x), y, min(x + 14, W - 4), y, (182, 186, 194))
            for x, c in ((29, (222, 60, 48)), (40, (250, 226, 130)), (51, (112, 176, 84)), (62, (186, 84, 140))):
                jar(d, x, 122, c)
            for x in (101, 117, 133):
                R(d, x, 109, x + 14, 122, (172, 118, 68), INK)
                L(d, x + 5, 110, x + 5, 121, (128, 84, 46)); L(d, x + 10, 110, x + 10, 121, (128, 84, 46))
                for y in (112, 119):
                    L(d, x, y, x + 14, y, (92, 96, 106))

    class Prensa(Campo):
        """Prensa de husillo: vigas oscuras con su rosca y botellas de aceite."""
        name = 'campo_prensa'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            R(d, 2, 71, W - 3, 88, (118, 76, 46), INK)
            for y in (76, 82):
                L(d, 3, y, W - 4, y, (90, 56, 34))
            for x in range(4, W - 6, 6):  # la rosca
                d.polygon([(x, 74), (x + 3, 71), (x + 5, 71), (x + 2, 74)], fill=(206, 210, 216))
                d.polygon([(x, 88), (x + 3, 85), (x + 5, 85), (x + 2, 88)], fill=(206, 210, 216))
            # Una prensa pequeña con aceitunas y tres botellas.
            R(d, 34, 108, 70, 111, (150, 104, 60), INK)
            R(d, 50, 105, 54, 115, (206, 210, 216), INK)
            R(d, 42, 115, 62, 117, (150, 104, 60), INK)
            R(d, 40, 118, 64, 122, (172, 118, 68), INK)
            for x in (28, 33, 68, 73):
                d.ellipse([x, 117, x + 5, 122], fill=(122, 140, 60), outline=INK)
            for x in (104, 120, 136):
                R(d, x, 112, x + 7, 122, (226, 200, 60), INK)
                R(d, x + 2, 107, x + 5, 111, (190, 214, 190), INK)
                L(d, x + 2, 114, x + 2, 119, (250, 240, 170))

    class Banquete(Campo):
        """Mesa de banquetes: mantel de gala con guirnalda y, entre los botones, campanas de plata, copas y un candelabro."""
        name = 'campo_banquete'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            gold, wine = (240, 194, 92), (150, 34, 50)
            R(d, 2, 71, W - 3, 88, wine, INK)
            for x in range(3, W - 3, 4):
                L(d, x, 72, x, 87, mix(wine, INK, 0.25))
            R(d, 3, 72, W - 4, 73, gold)
            for x in range(4, W - 18, 20):
                d.arc([x, 66, x + 20, 84], 10, 170, fill=gold, width=2)
                d.ellipse([x - 2, 74, x + 2, 78], fill=(252, 226, 140), outline=INK)
            for x in (28, 54):  # campanas
                d.pieslice([x, 108, x + 20, 132], 180, 360, fill=(206, 210, 216), outline=INK)
                R(d, x - 1, 120, x + 21, 122, gold, INK)
                R(d, x + 9, 105, x + 11, 108, gold, INK)
                L(d, x + 5, 116, x + 8, 111, WHITE)
            for x in (102, 138):  # copas
                d.polygon([(x, 107), (x + 9, 107), (x + 7, 114), (x + 2, 114)], fill=(196, 54, 74), outline=INK)
                L(d, x + 4, 114, x + 4, 120, INK)
                R(d, x + 1, 120, x + 8, 122, (206, 210, 216), INK)
            R(d, 124, 112, 127, 120, gold, INK)
            R(d, 116, 111, 135, 113, gold, INK)
            R(d, 120, 120, 131, 122, gold, INK)
            for x in (116, 124, 132):
                R(d, x, 106, x + 3, 111, cream, INK)
                R(d, x + 1, 103, x + 2, 105, FIRE)

    class Receta(Campo):
        """Una receta: los ingredientes, abajo, suben por una flecha hasta el plato."""
        name = 'campo_receta'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            cx = W // 2
            d.polygon([(cx - 40, 69), (cx + 40, 69), (cx + 26, 60), (cx + 14, 60), (cx, 54), (cx - 14, 60), (cx - 26, 60)],
                      fill=self.red, outline=INK)
            d.polygon([(cx - 32, 67), (cx + 32, 67), (cx + 22, 62), (cx + 12, 62), (cx, 57), (cx - 12, 62), (cx - 22, 62)],
                      fill=self.cloth)

    def sky(d, x0, y0, x1, y1):
        R(d, x0, y0, x1, y1, (164, 212, 236))
        for x, y in ((14, y0 + 3), (118, y0 + 5)):
            for dx, r in ((0, 3), (6, 5), (13, 3)):
                d.ellipse([x + dx - r, y + 4 - r, x + dx + r, y + 4 + r // 2], fill=(244, 250, 252))

    def tuft(d, x, y, color=(98, 168, 72)):
        for dx in (-2, 0, 2):
            L(d, x, y, x + dx, y - 4 + abs(dx) // 2, color)

    class Huerto(Campo):
        """Cultivos: un huerto con surcos bajo el cielo, y una valla blanca donde los demás llevan el mantel."""
        name = 'campo_huerto'
        base, light, dark = (136, 96, 62), (164, 120, 80), (100, 68, 44)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            sky(d, x0, y0, x1, y0 + 26)
            for x in range(x0 - 10, x1, 36):
                d.ellipse([x, y0 + 16, x + 50, y0 + 44], fill=(120, 184, 88))
            R(d, x0, y0 + 27, x1, y0 + 31, (98, 160, 72))
            for y in range(y0 + 32, y1 + 1, 6):
                L(d, x0, y, x1, y, self.light)
                L(d, x0, y + 3, x1, y + 3, self.dark)
                for x in range(x0 + 5 + y % 4 * 3, x1, 17):
                    tuft(d, x, y + 2)

        def banner(self, d, y0, y1):
            """El cielo del huerto, con su granero, girasoles y un espantapájaros."""
            R(d, 4, y0, W - 5, y1, (164, 212, 236))
            d.ellipse([146, y0 + 1, 158, y0 + 13], fill=(255, 228, 110), outline=(236, 178, 66))
            for x, y in ((40, y0 + 5), (112, y0 + 3)):
                d.ellipse([x, y, x + 16, y + 6], fill=(246, 252, 254))
                d.ellipse([x + 4, y - 3, x + 12, y + 4], fill=(246, 252, 254))
            d.polygon([(12, y1), (12, y0 + 7), (20, y0 + 1), (28, y0 + 7), (28, y1)], fill=(190, 62, 52), outline=INK)
            R(d, 17, y0 + 9, 23, y1, (120, 40, 36), WHITE)
            for x in range(64, 104, 9):  # girasoles
                L(d, x, y1, x, y0 + 7, (70, 136, 58))
                d.ellipse([x - 3, y0 + 3, x + 3, y0 + 9], fill=(250, 200, 60), outline=(196, 130, 36))
                R(d, x - 1, y0 + 5, x + 1, y0 + 7, (112, 66, 38))
            L(d, 128, y1, 128, y0 + 4, (112, 76, 48)); L(d, 121, y0 + 8, 135, y0 + 8, (112, 76, 48))  # espantapájaros
            R(d, 124, y0 + 7, 132, y0 + 12, (86, 120, 180), INK)
            d.ellipse([125, y0 + 1, 131, y0 + 7], fill=(236, 200, 140), outline=INK)
            L(d, 123, y0 + 1, 133, y0 + 1, (160, 110, 50))
            for x in range(5, W - 6, 5):
                tuft(d, x, y1, (112, 176, 84))
            R(d, 4, y0, W - 5, y1, None, self.edge)

        def decorate(self, d, rows, content):
            R(d, 2, 107, W - 3, 124, (112, 176, 84))
            for y in (111, 118):
                R(d, 2, y, W - 3, y + 2, (238, 232, 216), (150, 140, 124))
            for x in range(5, W - 8, 9):
                d.polygon([(x, 123), (x, 110), (x + 2, 107), (x + 4, 110), (x + 4, 123)], fill=(252, 248, 236), outline=(150, 140, 124))
            for x in range(4, W - 4, 11):
                tuft(d, x, 124, (70, 136, 58))

    class Tierra(Campo):
        """Una planta: cielo y hierba arriba y, debajo, la tierra en corte, con raíces, piedras y una lombriz."""
        name = 'campo_tierra'
        base, light, dark = (136, 96, 62), (164, 120, 80), (100, 68, 44)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            sky(d, x0, y0, x1, y0 + 30)

        def banner(self, d, y0, y1):
            """Solo cielo: la planta es la protagonista."""
            R(d, 4, y0, W - 5, y1, (164, 212, 236))
            d.ellipse([146, y0 + 1, 158, y0 + 13], fill=(255, 228, 110), outline=(236, 178, 66))
            for x, y in ((40, y0 + 5), (112, y0 + 3)):
                d.ellipse([x, y, x + 16, y + 6], fill=(246, 252, 254))
                d.ellipse([x + 4, y - 3, x + 12, y + 4], fill=(246, 252, 254))
            R(d, 4, y0, W - 5, y1, None, self.edge)

        def decorate(self, d, rows, content):
            R(d, 2, 32, W - 3, 36, (98, 160, 72))
            for x in range(5, W - 5, 7):
                tuft(d, x, 33)
            R(d, 2, 37, W - 3, 70, self.base)
            R(d, 2, 56, W - 3, 70, self.dark)
            for x0, y in ((2, 55), (2, 62)):
                for x in range(x0 + y % 5, W - 8, 12):
                    L(d, x, y, x + 6, y, self.light)
            for x, y, r in ((12, 62, 4), (44, 64, 3), (118, 63, 5), (158, 61, 3)):
                d.ellipse([x - r, y - r + 1, x + r, y + r - 1], fill=(160, 158, 156), outline=INK)
            for dx, dy in ((-34, 14), (-18, 18), (0, 20), (18, 18), (34, 14)):
                d.line([(W // 2, 36), (W // 2 + dx // 2, 36 + dy // 2), (W // 2 + dx, 36 + dy)], fill=(214, 188, 142))
            for k in range(6):
                d.ellipse([134 + k * 3, 64 + (k % 3), 137 + k * 3, 67 + (k % 3)], fill=(232, 140, 140))

    FOOD = tuple(BARS.values())

    def divided(d, x0, y0, x1, y1):
        """Plato dividido en cinco, uno por nutriente."""
        d.ellipse([x0, y0, x1, y1], fill=cream, outline=INK)
        for k, color in enumerate(FOOD):
            d.pieslice([x0 + 2, y0 + 2, x1 - 2, y1 - 2], k * 72 - 90, k * 72 - 18, fill=color, outline=cream)

    class Mesa(Campo):
        """Nutrición: utensilios colgados junto a las barras y, abajo, la mesa puesta con un plato dividido."""
        name = 'campo_mesa'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            steel, wood = (206, 210, 216), (150, 104, 60)
            R(d, 134, 18, 149, 106, (226, 208, 168), INK)  # tabla de donde cuelgan
            for y in (36, 54, 72, 90):
                L(d, 135, y, 148, y, (198, 172, 126))
            for k, y in enumerate((20, 38, 56, 74, 92)):
                R(d, 141, y, 142, y + 1, INK)
                L(d, 141, y + 2, 141, y + 7, wood if k % 2 else steel)
                L(d, 142, y + 2, 142, y + 7, INK)
                if k == 0:  # cazo
                    d.pieslice([137, y + 4, 146, y + 14], 0, 180, fill=steel, outline=INK)
                elif k == 1:  # cuchara de palo
                    d.ellipse([138, y + 7, 145, y + 14], fill=(196, 148, 92), outline=INK)
                elif k == 2:  # sartén
                    d.ellipse([137, y + 6, 146, y + 15], fill=(70, 70, 78), outline=INK)
                    d.ellipse([139, y + 8, 144, y + 13], fill=(104, 104, 114))
                elif k == 3:  # rodillo
                    R(d, 138, y + 6, 145, y + 14, (224, 182, 122), INK)
                else:  # espátula
                    R(d, 138, y + 6, 145, y + 13, steel, INK)
                    L(d, 140, y + 8, 140, y + 11, INK); L(d, 143, y + 8, 143, y + 11, INK)
            divided(d, 80, 107, 96, 123)
            L(d, 74, 109, 74, 122, INK); L(d, 75, 109, 75, 122, steel)  # tenedor
            for x in (73, 75, 77):
                L(d, x, 108, x, 112, steel)
            L(d, 102, 108, 102, 122, INK); R(d, 100, 108, 101, 116, steel); R(d, 100, 117, 101, 122, wood)  # cuchillo
            for x in (32, 124, 134, 144):
                d.ellipse([x, 112, x + 7, 119], fill=(236, 120, 130) if x == 32 else (112, 176, 84) if x == 134 else (240, 190, 60), outline=INK)

    class Cuaderno(Campo):
        """Historial: hojas rayadas con su margen, anillas y un lápiz."""
        name = 'campo_cuaderno'
        base, light, dark = (250, 246, 230), (255, 252, 242), (214, 206, 180)
        slot_fill, slot_shadow, slot_light = (244, 236, 208), (190, 180, 150), (255, 252, 240)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for y in range(y0 + 5, y1 + 1, 6):
                L(d, x0, y, x1, y, (178, 206, 226))
            L(d, 4, y0, 4, y1, (226, 120, 116))
            L(d, W - 5, y0, W - 5, y1, (226, 120, 116))

        def decorate(self, d, rows, content):
            R(d, 2, 71, W - 3, 88, (150, 40, 38), INK)  # tapa, con sus anillas
            R(d, 3, 72, W - 4, 73, (204, 62, 54))
            for x in range(8, W - 8, 9):
                d.ellipse([x, 69, x + 4, 76], outline=(120, 124, 134))
                L(d, x + 1, 69, x + 3, 69, (230, 232, 238))
            for y, x0, x1 in ((79, 6, 24), (83, 6, 18), (79, 104, 118), (83, 104, 112)):
                L(d, x0, y, x1, y, (234, 146, 134))
            d.polygon([(122, 78), (156, 78), (164, 81), (156, 84), (122, 84)], fill=(250, 200, 60), outline=INK)  # lápiz
            d.polygon([(156, 78), (164, 81), (156, 84)], fill=(236, 206, 160), outline=INK)
            R(d, 122, 78, 126, 84, (236, 120, 130), INK)
            L(d, 128, 81, 155, 81, (214, 150, 40))

    class Alacena(Campo):
        """Colección: un armario de madera con estantes, y la vajilla en la balda de abajo."""
        name = 'campo_alacena'
        base, light, dark, edge = (150, 100, 60), (190, 134, 84), (104, 64, 36), (54, 34, 22)
        slot_fill, slot_shadow, slot_light = (112, 72, 44), (70, 42, 26), (190, 134, 84)

        def decorate(self, d, rows, content):
            R(d, 2, 107, W - 3, 124, (92, 56, 32), INK)
            R(d, 2, 121, W - 3, 124, (206, 158, 98), INK)
            for x in (30, 64):  # pilas de platos
                for k in range(4):
                    d.ellipse([x, 116 - k * 2, x + 13, 121 - k * 2], fill=cream, outline=INK)
            for x, c in ((103, self.red), (118, (86, 120, 180)), (133, (112, 176, 84))):  # tazas
                R(d, x, 112, x + 8, 120, c, INK)
                d.arc([x + 6, 113, x + 12, 119], 270, 90, fill=INK)
                L(d, x + 2, 113, x + 2, 118, mix(c, WHITE, 0.5))

    def plate(d, cx, cy):
        divided(d, cx - 8, cy - 8, cx + 8, cy + 8)

    def notebook(d, cx, cy):
        """Hoja con anillas y un plato apuntado."""
        d.rectangle([cx - 6, cy - 6, cx + 6, cy + 8], fill=cream, outline=ink)
        for x in (cx - 4, cx, cx + 4):
            d.line([(x, cy - 8), (x, cy - 5)], fill=(150, 156, 166))
        for y, c in ((cy - 2, red), (cy + 1, green), (cy + 4, copper)):
            d.rectangle([cx - 4, y, cx - 3, y + 1], fill=c)
            d.line([(cx - 1, y), (cx + 4, y)], fill=(120, 96, 80))

    def cloche(d, cx, cy, dome=(206, 210, 216), base=(160, 164, 174), shine=(250, 250, 252)):
        """Campana sobre su bandeja."""
        d.pieslice([cx - 7, cy - 5, cx + 6, cy + 9], 180, 360, fill=dome, outline=ink)
        d.rectangle([cx - 1, cy - 7, cx, cy - 5], fill=base, outline=ink)
        d.rectangle([cx - 8, cy + 3, cx + 7, cy + 5], fill=base, outline=ink)
        d.line([(cx - 4, cy), (cx - 2, cy - 2)], fill=shine)

    BAR_ITEMS['untried'] = lambda d: cloche(d, 8, 9, (58, 44, 38), (44, 32, 28), (92, 74, 64))

    def piece(color, quarters):
        """Un tramo de barra; a cuartos llenos."""
        def draw(d):
            d.rectangle([0, 3, 15, 12], fill=(58, 44, 40), outline=ink)
            if quarters:
                x1 = quarters * 4 - 2 if quarters == 4 else quarters * 4 - 1
                d.rectangle([1, 4, x1, 11], fill=color)
                d.line([(1, 4), (x1, 4)], fill=mix(color, white, 0.6))
                d.line([(1, 5), (x1, 5)], fill=mix(color, white, 0.3))
                d.line([(1, 11), (x1, 11)], fill=mix(color, ink, 0.35))
        return draw

    for nutrient, color in BARS.items():
        for quarters in range(5):
            BAR_ITEMS[f'bar_{nutrient}_{quarters}'] = piece(color, quarters)

    GLYPHS = {'x': ('000', '101', '010', '101', '000'), '1': ('010', '110', '010', '010', '111'),
              '4': ('101', '101', '111', '001', '001'), '6': ('111', '100', '111', '101', '111')}

    def number(text):
        """Plato con la cantidad encima."""
        def draw(d, cx, cy):
            d.ellipse([cx - 8, cy + 1, cx + 7, cy + 7], fill=cream, outline=ink)
            x0 = cx - (len(text) * 4 - 1) // 2
            for outline in (True, False):
                for n, ch in enumerate(text):
                    for y, row in enumerate(GLYPHS[ch]):
                        for x, bit in enumerate(row):
                            if bit == '1':
                                px, py = x0 + n * 4 + x, cy - 5 + y
                                if outline:
                                    d.rectangle([px - 1, py - 1, px + 1, py + 1], fill=ink)
                                else:
                                    d.point((px, py), fill=white)
        return draw

    def heap(d, cx, cy):
        """Pila de platos: todas las que se pueda."""
        for k in range(4):
            d.ellipse([cx - 8, cy + 2 - k * 3, cx + 7, cy + 7 - k * 3], fill=cream, outline=ink)
        d.ellipse([cx - 4, cy - 6, cx + 3, cy - 4], fill=copper_light)

    def stairs(d, cx, cy):
        """Lista de pasos con sus marcas."""
        d.rectangle([cx - 7, cy - 7, cx + 7, cy + 7], fill=cream, outline=ink)
        for k, color in enumerate((green, green, (240, 190, 60))):
            y = cy - 4 + k * 4
            d.rectangle([cx - 5, y - 1, cx - 3, y + 1], fill=color)
            d.line([(cx - 1, y), (cx + 5, y)], fill=(120, 96, 80))

    def warning(d, cx, cy):
        d.polygon([(cx, cy - 7), (cx + 8, cy + 6), (cx - 8, cy + 6)], fill=(248, 200, 64), outline=ink)
        d.line([(cx, cy - 3), (cx, cy + 1)], fill=ink, width=2)
        d.rectangle([cx - 1, cy + 3, cx, cy + 4], fill=ink)

    def validate(d, cx, cy):
        """Lupa sobre una hoja."""
        d.rectangle([cx - 7, cy - 7, cx + 3, cy + 6], fill=cream, outline=ink)
        for y in (cy - 4, cy - 1, cy + 2):
            d.line([(cx - 5, y), (cx + 1, y)], fill=(150, 130, 120))
        d.line([(cx + 4, cy + 4), (cx + 8, cy + 8)], fill=ink, width=3)
        d.ellipse([cx - 2, cy - 3, cx + 6, cy + 5], fill=(170, 220, 240), outline=ink)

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

    def sprout(d, cx, cy):
        """Brote en su montoncito de tierra."""
        d.pieslice([cx - 8, cy + 1, cx + 8, cy + 13], 180, 360, fill=(128, 84, 50), outline=ink)
        d.line([(cx, cy + 1), (cx, cy - 4)], fill=(70, 136, 58), width=2)
        d.ellipse([cx - 8, cy - 7, cx - 1, cy - 2], fill=(124, 200, 92), outline=ink)
        d.ellipse([cx, cy - 8, cx + 7, cy - 3], fill=(124, 200, 92), outline=ink)

    def page(d, cx, cy):
        """Ficha con un brote."""
        d.rectangle([cx - 6, cy - 8, cx + 6, cy + 7], fill=cream, outline=ink)
        d.line([(cx, cy), (cx, cy - 4)], fill=(70, 136, 58))
        d.rectangle([cx - 4, cy - 6, cx - 1, cy - 4], fill=green)
        d.rectangle([cx + 1, cy - 6, cx + 4, cy - 4], fill=green)
        for y in (cy + 2, cy + 4):
            d.line([(cx - 4, y), (cx + 4, y)], fill=(150, 130, 120))

    def ready(d, cx, cy):
        """Olla con la marca de «lo puedo hacer ya»."""
        d.rectangle([cx - 7, cy - 1, cx + 3, cy + 6], fill=copper, outline=ink)
        d.line([(cx - 8, cy - 2), (cx + 4, cy - 2)], fill=copper_light, width=2)
        d.line([(cx - 2, cy - 4), (cx - 2, cy - 5)], fill=ink)
        check = [(cx - 1, cy + 2), (cx + 2, cy + 5), (cx + 8, cy - 4)]
        d.line(check, fill=ink, width=4)
        d.line(check, fill=(120, 240, 130), width=2)

    for family in (Campo(), Fuego(), Mano(), Horno(), Tiempo(), Prensa(), Banquete(), Receta(), Huerto(), Tierra(), Mesa(), Cuaderno(), Alacena()):
        mj.FAMILIES[family.name] = family
    mj.ICONS.update(recoger=take, libro=book, puedo=ready, x1=number('x1'), x4=number('x4'), x16=number('x16'), maximo=heap,
                    pasos=stairs, nutricion=plate, historial=notebook, coleccion=cloche, cultivos=sprout, ficha=page, problemas=warning, validar=validate)


# Ítems sueltos: nombre → cómo se dibuja. Lo llena kitchen().
BAR_ITEMS = {}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8', newline='\n')


def flat_item(name, image):
    """Modelo plano de un ítem. Su textura va en textures/item/: es la carpeta que junta el atlas de ítems."""
    tex = OUT / 'textures' / 'item' / 'menus' / f'{name}.png'
    tex.parent.mkdir(parents=True, exist_ok=True)
    image.save(tex)
    write_json(OUT / 'models' / 'menus' / f'{name}.json',
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/menus/{name}'}})
    write_json(OUT / 'items' / 'menus' / f'{name}.json',
               {'model': {'type': 'minecraft:model', 'model': f'{NS}:menus/{name}'}})


def sample(m, menu_id, image):
    """El fondo con iconos reales encima, para juzgarlo como se ve en el juego."""
    im = image.copy()
    _, _, content, _, sockets = MENUS[menu_id]
    shown = iconos.LAMINA
    if menu_id == 'nutrition':  # las barras, a distintas alturas
        from PIL import Image
        for row, (nutrient, steps) in enumerate(zip(BARS, (17, 9, 22, 3, 24))):
            for col in range(7):
                x, y = m.slot_xy(row * 9 + col)
                icon = iconos.draw(('beef_taco', 'loaf', 'butter', 'tomato', 'chopped_onion')[row]) if col == 0 else Image.open(
                    OUT / 'textures' / 'item' / 'menus' / f'bar_{nutrient}_{min(max(steps - (col - 1) * 4, 0), 4)}.png').convert('RGBA')
                im.alpha_composite(icon, (x + 1, y + 1))
        content = []
    if menu_id == 'collection':
        from PIL import Image
        for slot in range(22, 45):
            x, y = m.slot_xy(slot)
            im.alpha_composite(Image.open(OUT / 'textures' / 'item' / 'menus' / 'untried.png').convert('RGBA'), (x + 1, y + 1))
        content = list(range(22))
    cells = [s for s in content if s < 27][:22] + [s for s in content if s >= 27][:7]
    for n, slot in enumerate(cells):
        x, y = m.slot_xy(slot)
        im.alpha_composite(iconos.draw(shown[n % len(shown)]), (x + 1, y + 1))
    for slot, icon in zip(sockets, ('previous', 'knife_iron', 'jar', 'cup', 'tomato_soup') if len(sockets) > 4 else ('beef_taco', 'plate', 'knife_iron', 'cup')):
        if icon != 'previous':
            x, y = m.slot_xy(slot)
            im.alpha_composite(iconos.draw(icon), (x + 1, y + 1))
    return im


def main(maquinas, preview_file):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image, ImageDraw
    kitchen(m, mj)
    mj.MENUS_JUGADOR.update(MENUS)
    for name, draw in (('invisible', None), ('previous', m.icon_back), ('next', m.icon_next)):
        item = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        if draw:
            draw(ImageDraw.Draw(item), 8, 8)
        flat_item(name, item)
    for name, draw in BAR_ITEMS.items():
        item = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        draw(ImageDraw.Draw(item))
        flat_item(name, item)
    shots = []
    for menu_id, (_, rows, *_rest) in MENUS.items():
        im = mj.build_jugador(menu_id)
        assert im.size == (m.W, 114 + rows * 18), f'{menu_id}: {im.size}'
        tex = OUT / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        write_json(OUT / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
            {'type': 'bitmap', 'file': f'{NS}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT, 'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}}]})
        shots.append(sample(m, menu_id, im))
    (ROOT / 'cooking' / 'src' / 'test' / 'resources' / 'menus.json').write_text(json.dumps(
        {k: {'rows': rows, 'content': content, 'buttons': sorted(icons), 'sockets': sockets}
         for k, (_, rows, content, icons, sockets) in MENUS.items()}, indent=1) + '\n', encoding='utf-8', newline='\n')

    cols, scale, pad = 4, 2, 12
    w, h = max(i.width for i in shots) * scale + pad, max(i.height for i in shots) * scale + pad
    sheet = Image.new('RGBA', (cols * w + pad, -(-len(shots) // cols) * h + pad), (40, 40, 44, 255))
    for n, im in enumerate(shots):
        sheet.alpha_composite(im.resize((im.width * scale, im.height * scale), Image.NEAREST), (pad + n % cols * w, pad + n // cols * h))
    preview_file.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(preview_file)
    print(f'{len(MENUS)} menús en {OUT}')


if __name__ == '__main__':
    sys.path.insert(0, str(Path(__file__).parent))
    import iconos
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         Path(sys.argv[2]) if len(sys.argv) > 2 else ROOT / 'docs' / 'cooking' / 'arte' / 'menus.png')
