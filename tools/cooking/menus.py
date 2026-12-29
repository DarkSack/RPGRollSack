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
    'amount': ('campo', 3, [], {10: 'x1', 11: 'x4', 12: 'x16', 13: 'maximo', 15: 'volver', 16: 'calidad'}, [4]),
    'hub': ('campo', 3, [], {9: 'libro', 11: 'puedo', 13: 'cultivos', 15: 'nutricion', 20: 'fogones', 22: 'cocinero', 24: 'desafios'}, [17]),
    'book': ('campo', 6, list(range(45)), {49: 'volver', 52: 'puedo'}, [45, 47, 53]),
    'recipe': ('campo_receta', 6, list(range(27, 45)), {45: 'volver', 47: 'pasos', 51: 'preparar'}, [4, 11, 13, 15]),
    'steps': ('campo', 6, list(range(45)), {49: 'volver'}, [45, 47, 53]),
    'admin': ('campo', 6, list(range(45)), {47: 'problemas', 49: 'volver'}, [45, 51, 53]),
    'crops': ('campo_huerto', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'crop': ('campo_huerto', 6, [*range(19, 24), *range(37, 44)], {45: 'volver'}, [4, 28, 30, 32, 34]),
    'plant': ('campo_tierra', 3, [], {22: 'ficha'}, [4, 10, 12, 14, 16]),
    'greenhouse': ('campo_invernadero', 3, [], {22: 'cerrar'}, [4, 10, 12, 14, 16]),
    'nutrition': ('campo_mesa', 6, [r * 9 + c for r in range(5) for c in range(7)], {45: 'volver', 47: 'historial', 51: 'coleccion'},
                  [8, 17, 26, 35, 44]),
    'history': ('campo_cuaderno', 4, list(range(27)), {31: 'volver'}, [29]),
    'collection': ('campo_alacena', 6, list(range(45)), {49: 'volver'}, [45, 47, 53]),
    'profile': ('campo_perfil', 3, list(range(7)), {10: 'maestria', 13: 'especialidad', 16: 'desafios', 22: 'volver'}, [8]),
    'mastery': ('campo_vitrina', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'specialty': ('campo_pizarra', 3, [], {22: 'volver'}, [10, 11, 12, 14, 15, 16]),
    'challenges': ('campo_concurso', 4, list(range(27)), {31: 'volver'}, []),
    'quality': ('campo_balanza', 3, [], {22: 'volver'}, [4, 10, 12, 14, 16]),
    'mortar': ('campo_mortero', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'bag': ('campo_bolsa', 3, list(range(9, 18)), {22: 'cerrar'}, []),
    'pantry': ('campo_despensa', 4, list(range(27)), {29: 'gente', 31: 'fogones', 33: 'campanilla', 35: 'cerrar'}, [27]),
    'trust': ('campo_llavero', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'pick': ('campo_azulejo', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'kitchen': ('campo_cocina', 6, [*range(27), *range(36, 45)], {45: 'volver', 47: 'preparar', 49: 'tarros', 53: 'libro'}, []),
    'chain': ('campo_comanda', 6, list(range(36)), {45: 'volver'}, [38, 40, 42, 49]),
    'restaurant': ('campo_restaurante', 6, [*range(27), *range(36, 45)], {45: 'volver', 47: 'anadir'}, [49, 51, 53]),
    'card': ('campo_carta', 6, [*range(27), *range(36, 45)], {49: 'cerrar'}, [45]),
    'order': ('campo_velas', 3, [], {11: 'monedas', 15: 'volver'}, [4]),
    'price': ('campo_caja', 3, [], {10: 'entre10', 11: 'menos10', 12: 'menos1', 14: 'mas1', 15: 'mas10', 16: 'por10', 18: 'volver', 22: 'guardar',
                                    26: 'quitar'}, [4, 13]),
    'contest': ('campo_carpa', 4, list(range(9, 18)), {27: 'volver', 31: 'entregar'}, [4, 22, 35]),
    'contest_new': ('campo_reloj', 3, [], {10: 'plazo1', 11: 'plazo2', 13: 'plazo3', 15: 'plazo4', 16: 'plazo5', 22: 'volver'}, [4]),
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

    class Invernadero(Campo):
        """El invernadero: la cristalera blanca, con la selva dentro y las macetas en su repisa."""
        name = 'campo_invernadero'
        base, light, dark, edge = (186, 226, 222), (232, 250, 246), (140, 190, 184), (36, 66, 58)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for k, x in enumerate(range(x0 + 2, x1, 16)):
                tuft(d, x + 4, y1 - 2, (98, 168, 72)); tuft(d, x + 11, y1 - 2, (70, 136, 58))
                L(d, x + 3, y0 + 14, x + 8, y0 + 9, self.light)
            for x in range(x0, x1 + 1, 16):
                L(d, x, y0, x, y1, WHITE)
                if x + 1 <= x1:
                    L(d, x + 1, y0, x + 1, y1, self.dark)
            for y in range(y0 + 20, y1, 28):
                L(d, x0, y, x1, y, WHITE); L(d, x0, y + 1, x1, y + 1, self.dark)

        def banner(self, d, y0, y1):
            """El tejado a dos aguas, con hojas asomando."""
            R(d, 4, y0, W - 5, y1, (164, 212, 236))
            for x0 in range(4, W - 30, 42):
                d.polygon([(x0, y1), (x0 + 21, y0 + 1), (x0 + 41, y1)], fill=self.light, outline=(120, 160, 170))
                L(d, x0 + 21, y0 + 1, x0 + 21, y1, WHITE); L(d, x0 + 11, y0 + 8, x0 + 11, y1, WHITE); L(d, x0 + 31, y0 + 8, x0 + 31, y1, WHITE)
                for x in (x0 + 7, x0 + 15, x0 + 26, x0 + 35):
                    tuft(d, x, y1, (98, 168, 72))
            R(d, 4, y0, W - 5, y1, None, self.edge)

        def decorate(self, d, rows, content):
            R(d, 2, 53, W - 3, 70, (98, 160, 72))
            for x in range(5, W - 5, 6):
                tuft(d, x, 58 + x % 3, (70, 136, 58))
            R(d, 2, 66, W - 3, 70, (178, 124, 74), INK)
            for k, x in enumerate((14, 34, 54, 121, 141, 161)):
                c = ((236, 96, 110), (250, 200, 60), (186, 84, 180))[k % 3]
                for dx in (-4, 0, 4):
                    L(d, x, 61, x + dx, 57, (70, 136, 58))
                    d.ellipse([x + dx - 2, 54 + abs(dx) // 2, x + dx + 2, 58 + abs(dx) // 2], fill=c, outline=INK)
                d.polygon([(x - 5, 60), (x + 5, 60), (x + 3, 67), (x - 3, 67)], fill=(196, 106, 66), outline=INK)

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

    GOLD, GOLD_LIGHT = (240, 190, 72), (255, 236, 150)

    def star(d, cx, cy, r, fill, outline=INK):
        from math import cos, pi, sin
        d.polygon([(cx + (r if k % 2 == 0 else r * 0.45) * sin(k * pi / 5), cy - (r if k % 2 == 0 else r * 0.45) * cos(k * pi / 5))
                   for k in range(10)], fill=fill, outline=outline)

    def medal(d, cx, cy, face=GOLD, shine=GOLD_LIGHT, ribbon=(204, 62, 54)):
        """Medalla con su cinta."""
        d.polygon([(cx - 5, cy - 8), (cx - 1, cy - 8), (cx + 2, cy - 1), (cx - 2, cy - 1)], fill=ribbon, outline=INK)
        d.polygon([(cx + 5, cy - 8), (cx + 1, cy - 8), (cx - 2, cy - 1), (cx + 2, cy - 1)], fill=mix(ribbon, WHITE, 0.25), outline=INK)
        d.ellipse([cx - 5, cy - 2, cx + 5, cy + 8], fill=face, outline=INK)
        d.ellipse([cx - 3, cy, cx + 3, cy + 6], outline=shine)
        d.point((cx, cy + 3), fill=shine)

    def hat(d, cx, cy):
        """Gorro de cocinero."""
        for dx, dy, q in ((-5, -2, 4), (5, -2, 4), (0, -4, 5)):
            d.ellipse([cx + dx - q, cy + dy - q + 1, cx + dx + q, cy + dy + q + 1], fill=WHITE, outline=INK)
        R(d, cx - 6, cy - 2, cx + 6, cy + 2, WHITE)
        R(d, cx - 6, cy + 2, cx + 6, cy + 7, (244, 240, 230), INK)
        for x in (cx - 3, cx, cx + 3):
            L(d, x, cy - 3, x, cy + 1, (206, 206, 214))
        L(d, cx - 5, cy + 6, cx + 5, cy + 6, (204, 62, 54))

    def trophy(d, cx, cy):
        d.arc([cx - 9, cy - 7, cx - 2, cy + 1], 90, 270, fill=INK, width=2)
        d.arc([cx + 2, cy - 7, cx + 9, cy + 1], 270, 90, fill=INK, width=2)
        d.polygon([(cx - 5, cy - 8), (cx + 5, cy - 8), (cx + 4, cy - 1), (cx + 1, cy + 2), (cx - 1, cy + 2), (cx - 4, cy - 1)], fill=GOLD, outline=INK)
        L(d, cx - 3, cy - 6, cx - 3, cy - 2, GOLD_LIGHT)
        R(d, cx - 1, cy + 2, cx + 1, cy + 4, GOLD, INK)
        R(d, cx - 5, cy + 5, cx + 5, cy + 7, (112, 66, 38), INK)

    class Perfil(Campo):
        """El cocinero: perchero con su gorro, el delantal, un cazo y dos medallas."""
        name = 'campo_perfil'

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            R(d, 2, 53, W - 3, 70, (206, 158, 98), INK)
            for y in (58, 64):
                L(d, 3, y, W - 4, y, (176, 128, 74))
            hat(d, 18, 62)
            d.polygon([(33, 55), (45, 55), (48, 69), (30, 69)], fill=(204, 62, 54), outline=INK)
            R(d, 35, 61, 43, 66, (252, 244, 230), INK)
            medal(d, 60, 62); medal(d, 74, 62, (206, 210, 216), WHITE, (86, 120, 180))
            star(d, 104, 62, 7, GOLD)
            for x, c in ((118, (96, 164, 74)), (131, (240, 160, 60)), (144, (186, 84, 140))):
                R(d, x, 57, x + 9, 69, c, INK)
                L(d, x + 2, 59, x + 2, 67, mix(c, WHITE, 0.5))
                R(d, x + 4, 60, x + 7, 62, (252, 244, 230))
            L(d, 163, 55, 163, 63, INK); d.ellipse([159, 61, 167, 69], fill=(150, 156, 166), outline=INK)

    class Vitrina(Campo):
        """Maestría: vitrina de roble oscuro con luz dorada y, abajo, la balda de las medallas."""
        name = 'campo_vitrina'
        base, light, dark, edge = (196, 158, 96), (228, 196, 132), (156, 118, 64), (66, 40, 22)
        slot_fill, slot_shadow, slot_light = (250, 232, 186), (186, 146, 84), (255, 250, 226)

        def decorate(self, d, rows, content):
            R(d, 2, 107, W - 3, 124, (104, 62, 36), INK)
            R(d, 2, 121, W - 3, 124, (196, 140, 84), INK)
            for x in range(4, W - 5, 4):
                d.point((x, 109), fill=GOLD)
            for x, face, ribbon in ((36, (206, 138, 84), (96, 164, 74)), (54, (206, 210, 216), (86, 120, 180)), (72, GOLD, (204, 62, 54)),
                                    (104, GOLD, (204, 62, 54)), (122, (206, 210, 216), (86, 120, 180)), (140, (206, 138, 84), (96, 164, 74))):
                medal(d, x, 114, face, mix(face, WHITE, 0.6), ribbon)

    class Pizarra(Campo):
        """Especialidad: la pizarra del restaurante, con dibujos de tiza y seis casillas enmarcadas."""
        name = 'campo_pizarra'
        base, light, dark = (52, 78, 66), (64, 94, 80), (42, 64, 54)
        slot_fill, slot_shadow, slot_light = (226, 206, 166), (120, 84, 50), (250, 238, 208)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for y in range(y0 + 3, y1, 7):
                for x in range(x0 + y * 5 % 23, x1 - 9, 31):
                    L(d, x, y, x + 8, y - 1, self.light)

        def banner(self, d, y0, y1):
            chalk = (214, 228, 216)
            for x in (22, 88, 154):  # tenedor, plato y cuchillo de tiza
                d.ellipse([x - 7, 20, x + 7, 33], outline=chalk)
                d.ellipse([x - 4, 23, x + 4, 30], outline=chalk)
                L(d, x - 11, 20, x - 11, 33, chalk); L(d, x - 13, 20, x - 13, 24, chalk); L(d, x - 9, 20, x - 9, 24, chalk)
                L(d, x + 11, 20, x + 11, 33, chalk); L(d, x + 12, 20, x + 12, 26, chalk)
            for x in (46, 118):
                star(d, x + 6, 27, 5, None, chalk)

        def decorate(self, d, rows, content):
            R(d, 2, 53, W - 3, 70, (150, 104, 60), INK)  # el marco, con sus tizas
            L(d, 3, 54, W - 4, 54, (206, 158, 98))
            for x, c in ((10, WHITE), (26, (250, 214, 110)), (42, (240, 150, 150)), (110, (150, 200, 240)), (126, WHITE), (142, (170, 226, 150))):
                R(d, x, 62, x + 11, 65, c, INK)
            R(d, 58, 58, 74, 66, (92, 92, 104), INK); R(d, 58, 64, 74, 66, (240, 230, 206), INK)

    class Concurso(Campo):
        """Desafíos: carpa a rayas, banderines y el podio con sus copas."""
        name = 'campo_concurso'
        base, light, dark = (238, 222, 190), (252, 244, 226), (222, 128, 116)

        def fill(self, d, x0, y0, x1, y1):
            for k, x in enumerate(range(x0, x1 + 1, 11)):
                R(d, x, y0, min(x + 10, x1), y1, ((250, 240, 216), (232, 176, 160))[k % 2])

        def decorate(self, d, rows, content):
            R(d, 2, 71, W - 3, 88, (86, 120, 180), INK)
            L(d, 3, 72, W - 4, 72, (150, 184, 232))
            for k, x in enumerate(range(3, W - 10, 10)):
                d.polygon([(x, 72), (x + 9, 72), (x + 4, 78)], fill=((250, 200, 60), (204, 62, 54), (252, 244, 230), (96, 164, 74))[k % 4], outline=INK)
            for x, h in ((22, 82), (44, 80), (66, 82), (110, 82), (132, 80), (154, 82)):
                R(d, x - 8, h + 4, x + 8, 88, (252, 244, 230), INK)
            for x, c in ((22, (206, 210, 216)), (66, (206, 138, 84)), (110, (206, 210, 216)), (154, (206, 138, 84))):
                d.polygon([(x - 4, 77), (x + 4, 77), (x + 2, 83), (x - 2, 83)], fill=c, outline=INK)
                R(d, x - 1, 83, x + 1, 85, c, INK)
            for x in (44, 132):
                star(d, x, 79, 5, GOLD)

    class Balanza(Campo):
        """Calidad: una báscula de cocina con su esfera y cinco estrellas."""
        name = 'campo_balanza'

        def banner(self, d, y0, y1):
            """Una balda con estrellas: el plato va en el centro."""
            R(d, 4, y0, W - 5, y1, (246, 232, 200), self.edge)
            R(d, 5, y1 - 3, W - 6, y1 - 1, (196, 148, 92))
            for x in (14, 30, 46, 62, 113, 129, 145, 161):
                star(d, x, (y0 + y1) // 2 - 1, 6, GOLD)

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            for x in (24, 118):  # básculas
                R(d, x, 60, x + 32, 69, (204, 62, 54), INK)
                d.pieslice([x + 6, 53, x + 26, 73], 180, 360, fill=(252, 244, 230), outline=INK)
                L(d, x + 16, 62, x + 21, 57, (204, 62, 54))
                R(d, x - 2, 55, x + 4, 57, (206, 210, 216), INK); R(d, x + 28, 55, x + 34, 57, (206, 210, 216), INK)

    class Mortero(Campo):
        """Mortero portátil: mantel de viaje sobre la hierba, con hierbas, especias y el mortero."""
        name = 'campo_mortero'
        base, light, dark = (134, 178, 96), (168, 208, 124), (100, 146, 72)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for y in range(y0 + 4, y1, 7):
                for x in range(x0 + 3 + y * 3 % 13, x1 - 3, 17):
                    tuft(d, x, y, self.dark if (x + y) % 2 else self.light)

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            for x in (36, 136):  # morteros
                L(d, x + 4, 116, x + 10, 107, (146, 92, 54)); L(d, x + 5, 116, x + 11, 107, (146, 92, 54))
                d.pieslice([x - 9, 105, x + 9, 123], 0, 180, fill=(168, 166, 176), outline=INK)
                R(d, x - 10, 112, x + 10, 114, (206, 206, 214), INK)
            for x, c in ((54, (214, 60, 48)), (66, (236, 176, 60)), (104, (112, 176, 84)), (116, (150, 92, 54))):
                d.polygon([(x - 5, 122), (x, 113), (x + 5, 122)], fill=c, outline=INK)

    class Bolsa(Campo):
        """La bolsa por dentro: lona con costuras, hebilla y un parche."""
        name = 'campo_bolsa'
        base, light, dark, edge = (196, 152, 98), (222, 184, 132), (166, 122, 72), (70, 44, 26)
        slot_fill, slot_shadow, slot_light = (150, 108, 66), (108, 72, 42), (226, 190, 140)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for y in range(y0, y1 + 1, 3):
                for x in range(x0 + y % 2 * 2, x1, 4):
                    d.point((x, y), fill=self.dark if (x + y) % 3 else self.light)

        def decorate(self, d, rows, content):
            R(d, 2, 18, W - 3, 33, (130, 84, 48), INK)  # la solapa, con su costura
            for y in (20, 31):
                for x in range(5, W - 6, 6):
                    L(d, x, y, x + 3, y, (240, 206, 150))
            R(d, 78, 20, 97, 33, (206, 210, 216), INK); R(d, 82, 24, 93, 29, (130, 84, 48), INK)
            for x, c in ((14, (214, 60, 48)), (32, (240, 160, 60)), (50, (112, 176, 84)), (108, (250, 214, 110)), (126, (186, 84, 140)), (144, (214, 60, 48))):
                d.ellipse([x, 22, x + 8, 30], fill=c, outline=INK)
                L(d, x + 4, 21, x + 6, 20, (70, 136, 58))
            for y in (55, 68):
                for x in range(5, W - 6, 6):
                    L(d, x, y, x + 3, y, (240, 206, 150))
            R(d, 20, 57, 42, 66, (204, 62, 54), INK)
            for x in (24, 30, 36):
                d.point((x, 61), fill=WHITE)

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

    BAR_ITEMS['medal'] = lambda d: medal(d, 8, 7)
    BAR_ITEMS['medal_off'] = lambda d: medal(d, 8, 7, (150, 146, 140), (190, 186, 178), (120, 116, 112))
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

    def write(d, cx, y0, text):
        """Letras de 3 × 5 en blanco con borde; y0 es la fila de arriba."""
        x0 = cx - (len(text) * 4 - 1) // 2
        for outline in (True, False):
            for n, ch in enumerate(text):
                for y, row in enumerate(GLYPHS[ch]):
                    for x, bit in enumerate(row):
                        if bit == '1':
                            px, py = x0 + n * 4 + x, y0 + y
                            if outline:
                                d.rectangle([px - 1, py - 1, px + 1, py + 1], fill=ink)
                            else:
                                d.point((px, py), fill=white)

    def number(text):
        """Plato con la cantidad encima."""
        def draw(d, cx, cy):
            d.ellipse([cx - 8, cy + 1, cx + 7, cy + 7], fill=cream, outline=ink)
            write(d, cx, cy - 5, text)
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

    def quality(d, cx, cy):
        star(d, cx, cy, 8, GOLD)
        L(d, cx - 2, cy - 1, cx, cy - 4, GOLD_LIGHT)

    def badge(d, cx, cy):
        """Escudo con una espiga."""
        d.polygon([(cx - 7, cy - 7), (cx + 7, cy - 7), (cx + 7, cy + 1), (cx, cy + 8), (cx - 7, cy + 1)], fill=(186, 84, 140), outline=INK)
        d.polygon([(cx - 5, cy - 5), (cx, cy - 5), (cx, cy + 5), (cx - 5, cy)], fill=(222, 130, 176))
        L(d, cx, cy + 4, cx, cy - 4, GOLD)
        for y in (cy - 3, cy, cy + 3):
            d.point([(cx - 2, y - 1), (cx + 2, y - 1), (cx - 1, y), (cx + 1, y)], fill=GOLD_LIGHT)

    def conserve(d, cx, y, color, lid=(204, 62, 54)):
        """Tarro con su tapa; y es la base."""
        R(d, cx - 4, y - 9, cx + 4, y, mix(color, WHITE, 0.15), INK)
        R(d, cx - 3, y - 6, cx + 3, y - 1, color)
        L(d, cx - 2, y - 7, cx - 2, y - 2, mix(color, WHITE, 0.6))
        R(d, cx - 5, y - 12, cx + 5, y - 9, lid, INK)

    def sack(d, cx, y, color=(214, 186, 136), spill=(246, 236, 210)):
        d.polygon([(cx - 6, y), (cx - 7, y - 6), (cx - 4, y - 11), (cx + 4, y - 11), (cx + 7, y - 6), (cx + 6, y)], fill=color, outline=INK)
        d.ellipse([cx - 5, y - 13, cx + 5, y - 9], fill=spill, outline=INK)
        L(d, cx - 4, y - 5, cx + 4, y - 5, mix(color, INK, 0.25))

    def crate(d, cx, y, fruit):
        for dx in (-5, 0, 5):
            d.ellipse([cx + dx - 3, y - 12, cx + dx + 3, y - 6], fill=fruit, outline=INK)
        R(d, cx - 8, y - 7, cx + 8, y, (196, 148, 92), INK)
        L(d, cx - 7, y - 4, cx + 7, y - 4, (120, 80, 46))

    def key(d, cx, y0, metal):
        """Llave colgada de su gancho."""
        R(d, cx, y0, cx + 1, y0 + 1, INK)
        d.ellipse([cx - 3, y0 + 1, cx + 4, y0 + 7], fill=metal, outline=INK)
        d.point((cx, y0 + 4), fill=INK)
        L(d, cx, y0 + 7, cx, y0 + 14, metal); L(d, cx + 1, y0 + 7, cx + 1, y0 + 14, INK)
        L(d, cx + 2, y0 + 11, cx + 4, y0 + 11, metal); L(d, cx + 2, y0 + 14, cx + 4, y0 + 14, metal)

    def candle(d, cx, y):
        R(d, cx - 2, y - 7, cx + 2, y, (250, 246, 230), INK)
        d.polygon([(cx - 2, y - 9), (cx, y - 14), (cx + 2, y - 9)], fill=FIRE)
        d.point((cx, y - 10), fill=GLOW)

    def coin(d, cx, cy, r=4):
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=GOLD, outline=INK)
        L(d, cx - r + 2, cy - 1, cx - r + 2, cy + 1, GOLD_LIGHT)

    class Despensa(Campo):
        """La despensa: pared de cal, ristras colgadas y, entre los botones, tarros, sacos y cajas."""
        name = 'campo_despensa'
        base, light, dark = (226, 214, 190), (244, 236, 216), (196, 180, 150)
        slot_fill, slot_shadow, slot_light = (176, 128, 80), (116, 78, 46), (222, 178, 124)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for y in range(y0 + 3, y1, 6):
                for x in range(x0 + 4 + y * 5 % 17, x1 - 4, 19):
                    L(d, x, y, x + 3, y, self.light if (x + y) % 2 else self.dark)

        def decorate(self, d, rows, content):
            R(d, 2, 71, W - 3, 88, (150, 100, 60), INK)
            R(d, 2, 85, W - 3, 88, (206, 158, 98), INK)
            conserve(d, 29, 84, (226, 90, 70)); conserve(d, 41, 84, (240, 190, 60), (86, 120, 180))
            sack(d, 70, 84)
            crate(d, 106, 84, (214, 60, 48))
            conserve(d, 137, 84, (112, 176, 84)); conserve(d, 149, 84, (186, 84, 140), (250, 200, 60))

    class Llavero(Campo):
        """Personas de confianza: una puerta azul y el tablero de las llaves."""
        name = 'campo_llavero'
        base, light, dark, edge = (96, 138, 172), (136, 178, 208), (66, 102, 134), (30, 44, 62)
        slot_fill, slot_shadow, slot_light = (214, 226, 234), (140, 160, 178), (244, 250, 252)

        def decorate(self, d, rows, content):
            for x0, x1 in ((27, 77), (99, 149)):
                R(d, x0, 108, x1, 123, (196, 148, 92), INK)
                L(d, x0 + 1, 109, x1 - 1, 109, (232, 192, 136))
            for k, x in enumerate((34, 46, 58, 70, 106, 118, 130, 142)):
                key(d, x, 108, (GOLD, (206, 210, 216), (206, 138, 84))[k % 3])

    class Azulejo(Campo):
        """Elegir un plato: azulejos amarillos y la vajilla en fila."""
        name = 'campo_azulejo'
        base, light, dark = (246, 206, 106), (255, 230, 156), (218, 168, 66)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for y in range(y0, y1 + 1, 12):
                L(d, x0, y, x1, y, self.dark)
            for x in range(x0, x1 + 1, 12):
                L(d, x, y0, x, y1, self.dark)
            for y in range(y0 + 6, y1 - 3, 24):
                for x in range(x0 + 6, x1 - 3, 24):
                    d.polygon([(x, y - 3), (x + 3, y), (x, y + 3), (x - 3, y)], fill=(230, 120, 70))

        def decorate(self, d, rows, content):
            R(d, 2, 120, W - 3, 124, (150, 100, 60), INK)
            for k, x in enumerate((34, 52, 70, 106, 124, 142)):
                if k % 3 == 1:
                    cloche(d, x, 114)
                else:
                    d.ellipse([x - 7, 107, x + 7, 121], fill=cream, outline=INK)
                    d.ellipse([x - 4, 110, x + 4, 118], outline=(self.red, (86, 120, 180))[k % 2])

    class Cocina(Campo):
        """La cocina conectada: azulejo blanco y, a media altura, la línea de fogones, horno y encimeras."""
        name = 'campo_cocina'
        base, light, dark = (222, 234, 236), (246, 252, 252), (176, 198, 204)
        slot_fill, slot_shadow, slot_light = (206, 180, 138), (150, 118, 80), (244, 224, 188)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for k, y in enumerate(range(y0, y1 + 1, 6)):
                L(d, x0, y, x1, y, self.dark)
                for x in range(x0 + (k % 2) * 6, x1 + 1, 12):
                    L(d, x, y, x, min(y + 5, y1), self.dark)

        def decorate(self, d, rows, content):
            self.gingham(d, 107, 124)
            steel = (206, 210, 216)
            R(d, 2, 78, W - 3, 88, (150, 104, 60), INK)  # muebles bajos y encimera
            R(d, 2, 76, W - 3, 79, (244, 236, 216), INK)
            for x in range(8, W - 8, 18):
                R(d, x, 81, x + 13, 87, (178, 126, 76), (104, 66, 38))
                R(d, x + 5, 83, x + 8, 83, steel)
            R(d, 22, 80, 46, 88, (70, 70, 78), INK)  # fogón con su olla
            flames(d, 87, (27, 33, 39), (5, 6, 5))
            R(d, 27, 71, 41, 76, copper, INK); L(d, 26, 70, 42, 70, copper_light)
            R(d, 94, 80, 122, 88, (176, 88, 62), INK)  # horno
            d.pieslice([99, 80, 117, 96], 180, 360, fill=(40, 22, 22), outline=INK)
            flames(d, 87, (105, 111), (5, 4))
            d.pieslice([62, 70, 78, 82], 180, 360, fill=(222, 146, 70), outline=INK)  # pan, fregadero, tabla
            R(d, 132, 73, 156, 77, steel, INK); L(d, 144, 72, 144, 70, INK); L(d, 144, 70, 149, 70, INK)

    class Comanda(Campo):
        """Preparar todo: papel de comanda grapado al riel, con sus marcas y un reloj."""
        name = 'campo_comanda'
        base, light, dark = (246, 238, 214), (255, 250, 236), (206, 194, 160)
        slot_fill, slot_shadow, slot_light = (232, 218, 182), (172, 154, 114), (255, 250, 232)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for y in range(y0 + 5, y1 + 1, 6):
                for x in range(x0 + 3, x1 - 2, 6):
                    L(d, x, y, x + 2, y, self.dark)

        def decorate(self, d, rows, content):
            R(d, 2, 89, W - 3, 106, (58, 84, 68), INK)
            for x in (14, 24, 70, 106, 152, 162):  # comandas en el riel
                R(d, x - 5, 93, x + 5, 104, cream, INK)
                for y in (97, 100):
                    L(d, x - 3, y, x + 3, y, (150, 130, 120))
            R(d, 2, 90, W - 3, 93, (206, 210, 216), INK)
            self.gingham(d, 107, 124)
            for x in (52, 124):  # relojes de cocina
                d.ellipse([x - 8, 108, x + 8, 123], fill=WHITE, outline=INK)
                L(d, x, 115, x, 110, INK); L(d, x, 115, x + 4, 117, self.red)
            for x in (34, 70, 106, 142, 160):
                d.line([(x - 4, 116), (x - 1, 119), (x + 5, 111)], fill=INK, width=4)
                d.line([(x - 4, 116), (x - 1, 119), (x + 5, 111)], fill=(120, 220, 120), width=2)

    class Restaurante(Campo):
        """La gestión: empapelado granate y la fachada con su toldo a rayas."""
        name = 'campo_restaurante'
        base, light, dark, edge = (150, 58, 62), (186, 88, 86), (116, 40, 46), (54, 18, 24)
        slot_fill, slot_shadow, slot_light = (236, 214, 176), (150, 104, 70), (255, 240, 210)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for k, x in enumerate(range(x0 + 4, x1 - 2, 9)):
                for y in range(y0 + 4 + k % 2 * 5, y1 - 2, 10):
                    d.polygon([(x, y - 2), (x + 2, y), (x, y + 2), (x - 2, y)], fill=self.light)

        def decorate(self, d, rows, content):
            R(d, 2, 71, W - 3, 88, (236, 214, 176), INK)
            for x in (12, 54, 106, 148):  # ventanas con cortina
                R(d, x, 77, x + 15, 86, (146, 208, 236), INK)
                d.polygon([(x + 1, 78), (x + 6, 78), (x + 1, 85)], fill=WHITE); d.polygon([(x + 14, 78), (x + 9, 78), (x + 14, 85)], fill=WHITE)
            R(d, 80, 76, 95, 88, (112, 66, 38), INK); R(d, 83, 79, 92, 88, (178, 126, 76)); d.point((90, 84), fill=GOLD)
            for k, x in enumerate(range(3, W - 10, 10)):
                d.polygon([(x, 71), (x + 10, 71), (x + 10, 75), (x + 5, 78), (x, 75)], fill=(self.red, self.cloth)[k % 2], outline=INK)
            self.gingham(d, 107, 124)

    class Carta(Campo):
        """La carta del cliente: noche azul, farolillos y las mesas puestas."""
        name = 'campo_carta'
        base, light, dark, edge = (52, 66, 104), (84, 102, 148), (38, 48, 80), (18, 22, 40)
        slot_fill, slot_shadow, slot_light = (240, 230, 206), (150, 136, 110), (255, 250, 236)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for y in range(y0 + 3, y1 - 1, 7):
                for x in range(x0 + 2 + y * 11 % 23, x1 - 1, 23):
                    d.point((x, y), fill=GOLD_LIGHT)

        def decorate(self, d, rows, content):
            R(d, 2, 71, W - 3, 88, self.dark, INK)
            for x0 in range(3, W - 20, 28):  # guirnalda
                d.arc([x0, 62, x0 + 28, 76], 0, 180, fill=(206, 158, 98))
            for k, x in enumerate(range(17, W - 6, 28)):
                d.ellipse([x - 3, 75, x + 3, 81], fill=((255, 224, 120), (240, 130, 110), (160, 220, 150))[k % 3], outline=INK)
            for x in (31, 87, 143):  # mesas con vela
                d.ellipse([x - 13, 82, x + 13, 90], fill=WHITE, outline=INK)
                candle(d, x, 85)
            R(d, 2, 87, W - 3, 88, (112, 66, 38))
            R(d, 2, 107, W - 3, 124, (112, 66, 38), INK)
            L(d, 3, 108, W - 4, 108, (178, 126, 76))
            for x in (38, 66, 110, 138, 158):
                d.ellipse([x - 7, 109, x + 7, 122], fill=cream, outline=INK)
                d.ellipse([x - 4, 112, x + 4, 119], outline=GOLD)

    class Velas(Campo):
        """Confirmar el pedido: mantel blanco, velas y flores."""
        name = 'campo_velas'
        base, light, dark = (250, 242, 226), (255, 252, 244), (226, 208, 180)

        def fill(self, d, x0, y0, x1, y1):
            R(d, x0, y0, x1, y1, self.base)
            for y in range(y0 + 4, y1 - 1, 8):
                for x in range(x0 + 4 + y // 8 % 2 * 4, x1 - 2, 8):
                    d.point([(x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], fill=self.dark)

        def banner(self, d, y0, y1):
            R(d, 4, y0, W - 5, y1, (52, 66, 104), self.edge)
            R(d, 5, y1 - 3, W - 6, y1 - 1, (196, 148, 92))
            for x in (16, 60, 115, 159):
                candle(d, x, y1 - 4)
            for x, c in ((38, (236, 120, 130)), (137, (250, 200, 60))):
                R(d, x - 3, y1 - 8, x + 3, y1 - 4, (146, 208, 236), INK)
                for dx in (-4, 0, 4):
                    d.ellipse([x + dx - 2, y1 - 14 + abs(dx) // 2, x + dx + 2, y1 - 10 + abs(dx) // 2], fill=c, outline=INK)

        def decorate(self, d, rows, content):
            self.gingham(d, 53, 70)
            for x in (30, 88, 146):
                L(d, x - 13, 56, x - 13, 68, INK); L(d, x + 13, 56, x + 13, 68, INK)
                d.ellipse([x - 9, 54, x + 9, 69], fill=cream, outline=INK)
                d.ellipse([x - 5, 57, x + 5, 66], outline=(204, 62, 54))

    class Caja(Campo):
        """El precio: la caja registradora, con monedas y tiques."""
        name = 'campo_caja'
        base, light, dark = (92, 142, 122), (130, 178, 156), (64, 106, 92)

        def banner(self, d, y0, y1):
            R(d, 4, y0, W - 5, y1, (70, 70, 78), self.edge)
            for x in (10, 118):  # pantallas
                R(d, x, y0 + 3, x + 46, y1 - 3, (40, 62, 48), INK)
                for k in range(5):
                    R(d, x + 5 + k * 8, y0 + 6, x + 9 + k * 8, y1 - 6, None, (120, 220, 120))

        def decorate(self, d, rows, content):
            R(d, 2, 53, W - 3, 70, (150, 104, 60), INK)  # cajón con monedas
            for x0, x1 in ((27, 77), (99, 149)):
                R(d, x0, 55, x1, 68, (92, 56, 32), INK)
            for k, x in enumerate((34, 44, 54, 64, 72, 106, 116, 126, 136, 144)):
                coin(d, x, 62 - k % 3 * 2)

    class Carpa(Campo):
        """El concurso: la carpa de feria con focos, cintas y el podio."""
        name = 'campo_carpa'
        base, light, dark, edge = (120, 82, 150), (158, 118, 186), (92, 58, 120), (40, 22, 56)
        slot_fill, slot_shadow, slot_light = (244, 228, 180), (160, 124, 82), (255, 246, 214)

        def fill(self, d, x0, y0, x1, y1):
            for k, x in enumerate(range(x0, x1 + 1, 11)):
                R(d, x, y0, min(x + 10, x1), y1, (self.base, self.dark)[k % 2])

        def banner(self, d, y0, y1):
            R(d, 4, y0, W - 5, y1, (40, 22, 56), self.edge)
            for x in (22, 48, 127, 153):  # focos
                d.polygon([(x - 3, y0 + 3), (x + 3, y0 + 3), (x + 9, y1 - 1), (x - 9, y1 - 1)], fill=(150, 128, 120))
                star(d, x, y0 + 9, 5, GOLD)

        def decorate(self, d, rows, content):
            for x, h, c in ((56, 8, (206, 210, 216)), (36, 5, (206, 138, 84)), (120, 8, (206, 210, 216)), (140, 5, (206, 138, 84))):
                R(d, x - 9, 88 - h, x + 9, 88, (252, 244, 230), INK)
                d.polygon([(x - 4, 74), (x + 4, 74), (x + 2, 80), (x - 2, 80)], fill=c, outline=INK)
                L(d, x, 80, x, 88 - h, INK)
            for k, x in enumerate(range(8, W - 12, 12)):
                if not 74 < x < 96:
                    d.polygon([(x, 54), (x + 10, 54), (x + 5, 62)], fill=((250, 200, 60), (236, 96, 150), (252, 244, 230), (112, 200, 190))[k % 4], outline=INK)

    class Reloj(Campo):
        """El plazo: hojas de calendario y relojes de arena."""
        name = 'campo_reloj'
        base, light, dark = (196, 168, 214), (222, 200, 234), (160, 130, 182)

        def banner(self, d, y0, y1):
            R(d, 4, y0, W - 5, y1, (246, 232, 200), self.edge)
            for x in (14, 34, 54, 121, 141, 161):  # hojas de calendario
                R(d, x - 6, y0 + 2, x + 6, y1 - 2, WHITE, INK)
                R(d, x - 5, y0 + 3, x + 5, y0 + 5, self.red)
                for y in (y0 + 8, y0 + 11):
                    for dx in (-3, 0, 3):
                        d.point((x + dx, y), fill=(120, 96, 80))

        def decorate(self, d, rows, content):
            super().decorate(d, rows, content)
            for x in (22, 52, 124, 154):  # relojes de arena
                d.polygon([(x - 5, 56), (x + 5, 56), (x + 1, 62), (x + 5, 68), (x - 5, 68), (x - 1, 62)], fill=(214, 240, 248), outline=INK)
                d.polygon([(x - 3, 67), (x + 3, 67), (x, 64)], fill=GOLD)
                L(d, x - 6, 55, x + 6, 55, (112, 66, 38)); L(d, x - 6, 69, x + 6, 69, (112, 66, 38))

    def people(d, cx, cy):
        for dx, c in ((-4, (86, 120, 180)), (4, red)):
            d.pieslice([cx + dx - 5, cy, cx + dx + 5, cy + 12], 180, 360, fill=c, outline=ink)
            d.ellipse([cx + dx - 3, cy - 7, cx + dx + 3, cy], fill=(240, 200, 160), outline=ink)

    def stove(d, cx, cy):
        """Fogón con una olla encima."""
        R(d, cx - 8, cy + 2, cx + 7, cy + 7, (70, 70, 78), ink)
        flames(d, cy + 6, (cx - 4, cx + 3), (5, 5))
        R(d, cx - 6, cy - 5, cx + 5, cy + 1, copper, ink)
        L(d, cx - 7, cy - 6, cx + 6, cy - 6, copper_light)

    def bell(d, cx, cy):
        """Campanilla de mostrador."""
        d.pieslice([cx - 7, cy - 5, cx + 6, cy + 9], 180, 360, fill=GOLD, outline=ink)
        R(d, cx - 1, cy - 8, cx, cy - 6, GOLD_LIGHT, ink)
        R(d, cx - 8, cy + 3, cx + 7, cy + 5, (112, 66, 38), ink)
        L(d, cx - 4, cy, cx - 2, cy - 2, GOLD_LIGHT)

    def prepare(d, cx, cy):
        """Reloj con la marca de hecho."""
        d.ellipse([cx - 8, cy - 7, cx + 5, cy + 6], fill=white, outline=ink)
        L(d, cx - 2, cy, cx - 2, cy - 4, ink); L(d, cx - 2, cy, cx + 1, cy, ink)
        check = [(cx - 1, cy + 3), (cx + 2, cy + 6), (cx + 8, cy - 2)]
        d.line(check, fill=ink, width=4)
        d.line(check, fill=(120, 240, 130), width=2)

    def jars(d, cx, cy):
        conserve(d, cx - 4, cy + 6, (226, 90, 70)); conserve(d, cx + 5, cy + 6, (240, 190, 60), (86, 120, 180))

    def add(d, cx, cy):
        cloche(d, cx - 1, cy)
        for w_, c in ((4, ink), (2, (120, 240, 130))):
            d.line([(cx + 5, cy - 7), (cx + 5, cy)], fill=c, width=w_)
            d.line([(cx + 2, cy - 3), (cx + 9, cy - 3)], fill=c, width=w_)

    def coins(d, cx, cy):
        for dx, dy in ((-4, 4), (4, 4), (-4, 1), (4, 1), (0, -4)):
            coin(d, cx + dx, cy + dy)

    def save(d, cx, cy):
        page_ = [cx - 6, cy - 8, cx + 5, cy + 7]
        d.rectangle(page_, fill=cream, outline=ink)
        for y in (cy - 5, cy - 2):
            L(d, cx - 4, y, cx + 3, y, (150, 130, 120))
        check = [(cx - 3, cy + 2), (cx, cy + 5), (cx + 7, cy - 3)]
        d.line(check, fill=ink, width=4)
        d.line(check, fill=(120, 240, 130), width=2)

    def remove(d, cx, cy):
        cloche(d, cx, cy)
        d.line([(cx - 7, cy + 6), (cx + 6, cy - 7)], fill=ink, width=5)
        d.line([(cx - 7, cy + 6), (cx + 6, cy - 7)], fill=(236, 74, 60), width=2)

    def hand_in(d, cx, cy):
        """Campana con una flecha hacia abajo: entregar al jurado."""
        cloche(d, cx, cy + 2)
        d.polygon([(cx, cy + 3), (cx - 5, cy - 2), (cx - 2, cy - 2), (cx - 2, cy - 8), (cx + 2, cy - 8), (cx + 2, cy - 2), (cx + 5, cy - 2)],
                  fill=(120, 220, 120), outline=ink)

    GLYPHS.update({'0': ('111', '101', '101', '101', '111'), '+': ('000', '010', '111', '010', '000'), '-': ('000', '000', '111', '000', '000'),
                   '/': ('001', '001', '010', '100', '100'), '3': ('111', '001', '111', '001', '111'), '7': ('111', '001', '010', '010', '010'),
                   'h': ('100', '100', '110', '101', '101'), 'd': ('001', '001', '011', '101', '011')})

    def sign(text, color):
        """Moneda con la cuenta encima."""
        def draw(d, cx, cy):
            d.ellipse([cx - 8, cy - 8, cx + 7, cy + 7], fill=color, outline=ink)
            write(d, cx, cy - 2, text)
        return draw

    def deadline(text):
        """Hoja de calendario con el plazo."""
        def draw(d, cx, cy):
            R(d, cx - 8, cy - 8, cx + 7, cy + 7, white, ink)
            R(d, cx - 7, cy - 7, cx + 6, cy - 4, red)
            write(d, cx, cy, text)
        return draw

    for family in (Despensa(), Llavero(), Azulejo(), Cocina(), Comanda(), Restaurante(), Carta(), Velas(), Caja(), Carpa(), Reloj(), Perfil(), Vitrina(), Pizarra(), Concurso(), Balanza(), Mortero(), Bolsa(), Campo(), Fuego(), Mano(), Horno(), Tiempo(), Prensa(), Banquete(), Receta(), Huerto(), Tierra(), Invernadero(), Mesa(), Cuaderno(), Alacena()):
        mj.FAMILIES[family.name] = family
    mj.ICONS.update(recoger=take, libro=book, puedo=ready, x1=number('x1'), x4=number('x4'), x16=number('x16'), maximo=heap,
                    pasos=stairs, nutricion=plate, historial=notebook, coleccion=cloche, cultivos=sprout, ficha=page, problemas=warning, validar=validate,
                    cocinero=hat, calidad=quality, maestria=medal, especialidad=badge, desafios=trophy,
                    gente=people, fogones=stove, campanilla=bell, preparar=prepare, tarros=jars, anadir=add, monedas=coins, guardar=save, quitar=remove,
                    entregar=hand_in, entre10=sign('/10', (236, 110, 90)), menos10=sign('-10', (236, 110, 90)), menos1=sign('-1', (236, 110, 90)),
                    mas1=sign('+1', (112, 184, 84)), mas10=sign('+10', (112, 184, 84)), por10=sign('x10', (112, 184, 84)),
                    plazo1=deadline('1h'), plazo2=deadline('6h'), plazo3=deadline('1d'), plazo4=deadline('3d'), plazo5=deadline('7d'))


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
    if menu_id == 'profile':
        from PIL import Image
        for col in range(1, 7):
            x, y = m.slot_xy(col)
            im.alpha_composite(Image.open(OUT / 'textures' / 'item' / 'menus' / f'bar_fat_{4 if col < 5 else 0}.png').convert('RGBA'), (x + 1, y + 1))
        content = [0]
    if menu_id == 'challenges':
        from PIL import Image
        for slot in range(12):
            x, y = m.slot_xy(slot)
            im.alpha_composite(Image.open(OUT / 'textures' / 'item' / 'menus' / f'{"medal" if slot < 5 else "medal_off"}.png').convert('RGBA'), (x + 1, y + 1))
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
    for slot, icon in zip(sockets, ('previous', 'knife_iron', 'jar', 'cup', 'tomato_soup', 'loaf') if len(sockets) > 4 else ('beef_taco', 'plate', 'knife_iron', 'cup')):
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
