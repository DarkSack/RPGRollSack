"""Fondos dibujados de los menús de RPGRoll-Workers, dentro del pack del jar (namespace rpgroll_workers).

Dos familias: «obra» (el Worker Studio, la lista y la ficha de un trabajador: madera de andamio) y «plano» (los
editores: papel azul de arquitecto). Lo común está en tools/menus_comunes.py. Las casillas son las constantes de cada
GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I -B tools/workers/menus.py
"""
import importlib.util
import math
from pathlib import Path

LIST = list(range(36))
EDIT_LIST = {40: 'mas', 44: 'volver'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'estudio': ('obra', 5, [], {11: 'casco', 13: 'libros', 15: 'reloj', 17: 'dado', 31: 'cuadrilla', 40: 'cerrar'}, []),
    'trabajadores': ('obra', 5, LIST, {44: 'volver'}, []),
    'trabajador': ('obra', 5, [], {12: 'corazon', 14: 'libros', 16: 'pagare', 28: 'etiqueta', 30: 'contratar',
                                   31: 'despedir', 32: 'casa', 40: 'volver'}, [10]),
    'profesiones': ('plano', 5, LIST, EDIT_LIST, []),
    'profesion': ('plano', 5, [], {9: 'etiqueta', 11: 'huevo', 12: 'pergamino', 13: 'libros', 14: 'engranaje',
                                   15: 'limpiar', 16: 'reloj', 19: 'monedas', 20: 'nomina', 21: 'pico', 22: 'paleta',
                                   23: 'decimales', 24: 'escala', 40: 'volver'}, [10]),
    'habilidades': ('plano', 5, LIST, EDIT_LIST, []),
    'habilidad': ('plano', 5, [], {10: 'etiqueta', 11: 'casco', 12: 'pergamino', 13: 'llave', 14: 'nivel',
                                   15: 'estrella', 40: 'volver'}, []),
    'horarios': ('plano', 5, LIST, EDIT_LIST, []),
    'horario': ('plano', 5, [], {10: 'etiqueta', 11: 'pergamino', 13: 'reloj', 14: 'limpiar', 40: 'volver'}, []),
    'eventos': ('plano', 5, LIST, EDIT_LIST, []),
    'evento': ('plano', 5, [], {9: 'etiqueta', 10: 'pergamino', 11: 'cambiar', 12: 'dado', 13: 'reloj', 14: 'cara',
                                15: 'rayo', 16: 'corazon', 17: 'pluma', 40: 'volver'}, []),
}
# Los títulos van en dorado: sobre el gris de un cofre no se leen.
DARK_TITLE = set(MENUS)

SPRITES = {
    'casco': ['....yyyyy....', '...yywyyyY...', '..yyywyyyyY..', '.yyyyyyyyyyY.', '..bcccccccb..', '..ccwkcwkcc..',
              '..ccccBcccc..', '..ccBBBBBcc..', '..ttcccccTT..', '.ttttccctttT.', '.tttttttttTT.'],
    'cuadrilla': ['.....nnn.....', '....nwnnN....', '.yy.nnnnN.oo.', 'ywyy.ccc.owoo', 'yyyY.ccc.oooR', '.cc.ggggg.cc.',
                  '.cctgggggrcc.', 'ttttgggggrrrr', 'tttTgggggRrrr', 'tttTgggggRrrR', '.TT.GGGGG.RR.'],
    'casa': ['......r......', '.....rrr.bb..', '....rrrrrbb..', '...rrrrrrrb..', '..rrrrrrrrr..', '.rRrrrrrrrRr.',
             '..cccccccccC.', '..cttcccbbcC.', '..cttcccbBcC.', '..cccccbbbcC.', '..cccccbbBcC.', '..CCCCCCCCCC.'],
    'cara': ['...yyyyyy...', '..yywyyyyyY.', '.yywyyyyyyyY', '.yykkyykkyyY', '.yykkyykkyyY', '.yyyyyyyyyyY', '.yryyyyyyryY',
             '.yykyyyykyyY', '..yykkkkyyY.', '...yyyyyYY..'],
    'escala': ['tttttt.......', 'twwt.........', 'twtt.......n.', 'tttt......nnn', 'tttTt....n.n.', '........n....',
               '.......n.....', '......n..tttt', '..n..n...twwt', '.nnnn....twtt', '..n....tttttt', '.......tttttT',
               '.......TTTTTT'],
    'aspecto': ['..bbbbbbbbb..', '.bbbbbbbbbbB.', '.bcccccccbbB.', '.ccccccccccB.', '.cwtccctwccB.', '.ccccBcccccB.',
                '.cccrrrccccB.', '.ccccccccccB.', '..BBBBBBBBB..'],
    # La obra.
    'peon': ['..yyyy..', '.yyyyyY.', '..cccc..', '..ckck..', '..cccc..', '.tttttt.', 'cttttttc', 'c.tttt.c', '..TTTT..',
             '..d..d..', '..d..d..'],
    'carretilla': ['..gg.gg.gg....', '.gGggGggGgg..b', 'tttttttttttbb.', '.tttttttttT...', '..ttttttTT....', '..g..TT..b....',
                   '.gkg......b...', '..g.......b...'],
    'ladrillos': ['..rrrRrr..', '..RRRRRR..', '.rrRrrrRr.', '.RRRRRRRR.', 'rrrrRrrrrR', 'RRRRRRRRRR'],
    'tablas': ['bbbbbbbbbbbc', 'BBBBBBBBBBBC', '.cbbbbbbbbbb', '.CBBBBBBBBBB', 'bbbbbbbbbbbc', 'BBBBBBBBBBBC'],
    'cubo': ['..ggg..', '.g...g.', 'ggggggG', 'gwggggG', '.gwgGG.', '.gggGG.', '..GGG..'],
    'martillo': ['.GGGGg.', 'GGGGGgg', '.GGGGg.', '...b...', '...b...', '...b...', '...B...'],
    'pala': ['..bbb..', '...b...', '...b...', '...b...', '..ggg..', '..gwG..', '..ggG..', '...G...'],
    'casquito': ['..yyy..', '.ywyyY.', '.yyyyY.', 'yyyyyyY'],
    'tornillo': ['ggggg', '.gGg.', '..g..', '.gG..', '..g..'],
    # La mesa de dibujo.
    'regla': ['yyyyyyyyyyyyyy', 'yYyyYyyYyyYyyY', 'yyyyYyyyyyYyyY', 'YYYYYYYYYYYYYY'],
    'lapiz': ['........rr', '.......oor', '......yoo.', '.....yoy..', '....yoy...', '...yoy....', '..coy.....', '.cc.......', 'kc........'],
    'compas': ['...y...', '...y...', '..yyy..', '..gyg..', '..g.g..', '.g...g.', '.g...g.', 'g.....g', 'g.....b'],
    'rollo': ['twwwwwwwwwwt', 'twttttttttwt', 'twwwwwwwwwwt', '.tttttttttt.'],
    'escuadra': ['y..........', 'yy.........', 'yyy........', 'yyyy.......', 'yy.yy......', 'yy..yy.....', 'yy...yy....', 'yyyyyyyy...',
                 'yYyYyYyYy..'],
    'goma': ['.ppppww.', 'ppppwwwg', 'PPPPgggg', 'PPPPgggG'],
}

SHELF = {
    'trabajadores': (('peon', 12), ('carretilla', 29), ('ladrillos', 70), ('peon', 84), ('tablas', 98), ('cubo', 110),
                     ('peon', 142)),
    'profesiones': (('casquito', 12), ('rollo', 27), ('regla', 46), ('lapiz', 64), ('escuadra', 108), ('goma', 122),
                    ('compas', 134), ('casquito', 146)),
    'habilidades': (('libros', 14), ('compas', 30), ('lapiz', 43), ('rollo', 60), ('regla', 111), ('escuadra', 128),
                    ('goma', 143)),
    'horarios': (('reloj', 14), ('regla', 32), ('rollo', 51), ('lapiz', 67), ('compas', 107), ('goma', 119),
                 ('reloj', 141)),
    'eventos': (('dado', 14), ('rollo', 31), ('escuadra', 47), ('compas', 62), ('lapiz', 108), ('regla', 124),
                ('goma', 142)),
}
STRIP = {
    'obra': (('casquito', 84), ('martillo', 97), ('tornillo', 109), ('casquito', 122), ('martillo', 135), ('tornillo', 147),
             ('casquito', 159)),
    'plano': (('regla', 88), ('goma', 104), ('rollo', 118), ('regla', 135), ('goma', 151)),
}


def families(kit, Base):
    ink, white, mix, width = kit.ink, kit.white, kit.mix, kit.width

    class Obra(Base):
        name = 'obra'
        base, light, dark, edge = (190, 146, 92), (226, 188, 130), (136, 94, 56), (46, 32, 26)
        slot_fill, slot_shadow, slot_light = (76, 56, 46), (48, 34, 30), (204, 164, 110)
        plate, plate_edge = (242, 226, 184), (46, 32, 26)
        tile_face = (60, 44, 38)
        mark = (248, 176, 48)
        ground, shadow = (150, 112, 74), (92, 64, 44)

        def material(self, d, x0, y0, x1, y1):
            """Tablones con clavos."""
            for y in range(y0, y1 + 1):
                k = (y - y0) // 9
                d.line([(x0, y), (x1, y)], fill=self.dark if (y - y0) % 9 == 8 else
                       ((190, 146, 92), (182, 138, 84), (198, 154, 100))[k % 3])
            for k, y in enumerate(range(y0, y1 - 7, 9)):
                for x in range(x0 + 9 + k * 37 % 47, x1 - 2, 47):
                    d.line([(x, y), (x, y + 7)], fill=self.dark)
                    d.point([(x - 2, y + 2), (x + 2, y + 2), (x - 2, y + 5), (x + 2, y + 5)], fill=(110, 78, 50))
                    d.line([(x + 8, y + 4), (x + 21, y + 4)], fill=(170, 126, 76))

        def sky(self, d, y0, y1):
            for y in range(y0, y1 + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((112, 186, 232), (240, 236, 206), (y - y0) / max(1, y1 - y0)))

        def cloud(self, d, x, y):
            for dx, dy, r in ((0, 0, 4), (6, -2, 5), (13, 0, 4)):
                d.ellipse([x + dx - r, y + dy - r, x + dx + r, y + dy + r], fill=(250, 252, 252))
            d.rectangle([x - 3, y + 1, x + 16, y + 4], fill=(250, 252, 252))
            d.line([(x - 2, y + 4), (x + 15, y + 4)], fill=(206, 224, 234))

        def dirt(self, d, y0, y1):
            d.rectangle([4, y0, width - 5, y1], fill=self.ground)
            d.line([(4, y0), (width - 5, y0)], fill=(196, 156, 106))
            for k in range(70):
                x, y = 5 + (k * 47) % (width - 11), y0 + 2 + (k * 13) % max(1, y1 - y0 - 2)
                d.point((x, y), fill=((120, 86, 56), (178, 138, 94))[k % 2])

        def scaffold(self, d, x0, x1, y0, y1, floors):
            """Un andamio de madera: postes, pisos y aspas."""
            step = (y1 - y0) / floors
            for k in range(floors):
                a, b = round(y0 + k * step), round(y0 + (k + 1) * step)
                d.line([(x0, b), (x1, a)], fill=(150, 106, 62))
            for x in (x0, x1):
                d.rectangle([x - 1, y0 - 3, x + 1, y1], fill=(172, 124, 74), outline=ink)
            for k in range(floors):
                y = round(y0 + k * step)
                d.rectangle([x0 - 3, y, x1 + 3, y + 2], fill=(214, 168, 106), outline=ink)

        def wall(self, d, y0, y1):
            self.sky(d, y0, y1)
            for x, r in ((20, 12), (62, 16), (108, 13), (150, 17)):  # las lomas del fondo
                d.pieslice([x - r * 2, y0 + 8, x + r * 2, y0 + 8 + r * 2], 180, 360, fill=(146, 190, 118))

        def scene_estudio(self, d, bottom):
            """La casa a medio levantar, entre el andamio y la grúa de madera."""
            self.sky(d, 16, bottom)
            self.cloud(d, 14, 26)
            self.cloud(d, 148, 24)
            for x, r in ((16, 22), (64, 28), (122, 24), (164, 26)):
                d.pieslice([x - r * 2, bottom - 26, x + r * 2, bottom - 26 + r * 2], 180, 360, fill=(140, 188, 116))
            self.dirt(d, bottom - 10, bottom)
            # La casa: muro de ladrillo a dos alturas, vigas del tejado y la puerta.
            top, floor = 56, bottom - 10
            for y in range(top, floor):
                limit = 118 if y > 74 else 104 if y > 64 else 92
                d.line([(56, y), (limit, y)], fill=(182, 96, 72) if (y - top) % 5 < 4 else (222, 188, 164))
                for x in range(56 + (4 if (y - top) // 5 % 2 else 0), limit, 9):
                    if (y - top) % 5 < 4:
                        d.point((x, y), fill=(222, 188, 164))
            d.line([(55, top), (55, floor)], fill=ink)
            for a, b in ((((55, top - 1)), (92, top - 1)), ((92, top), (92, 64)), ((92, 64), (104, 64)), ((104, 64), (104, 74)),
                         ((104, 74), (118, 74)), ((118, 74), (118, floor))):
                d.line([a, b], fill=ink)
            for a, b in (((50, top), (84, 24)), ((84, 24), (118, top)), ((62, top), (84, 36)), ((84, 24), (84, top))):
                d.line([a, b], fill=ink, width=4)
                d.line([a, b], fill=(206, 158, 98), width=2)
            d.rectangle([60, 78, 71, floor - 1], fill=(92, 58, 40), outline=ink)
            d.rectangle([62, 80, 69, floor - 1], fill=(134, 88, 54))
            d.point((68, 88), fill=(250, 208, 96))
            self.scaffold(d, 120, 144, 48, floor, 3)
            # La grúa: mástil, brazo y una carga de tablones.
            d.rectangle([24, 30, 28, floor], fill=(168, 120, 72), outline=ink)
            d.line([(8, 34), (52, 22)], fill=ink, width=5)
            d.line([(8, 34), (52, 22)], fill=(214, 168, 106), width=3)
            d.line([(26, 48), (42, 26)], fill=ink, width=3)
            d.line([(26, 48), (42, 26)], fill=(168, 120, 72))
            d.line([(10, 36), (10, 66)], fill=(70, 56, 50))
            d.line([(10, 66), (6, 70)], fill=(70, 56, 50))
            d.line([(10, 66), (15, 70)], fill=(70, 56, 50))
            self.put(d, 'tablas', 11, 76)
            for name, x in (('peon', 42), ('carretilla', 18), ('ladrillos', 130), ('cubo', 144), ('peon', 157)):
                self.put(d, name, x, bottom - 4)
            self.put(d, 'peon', 132, 47)

        def scene_trabajador(self, d, bottom):
            """La cantera al amanecer: la caseta, la boca de la mina con su raíl y el almacén."""
            self.sky(d, 16, bottom)
            self.cloud(d, 60, 24)
            self.cloud(d, 132, 26)
            for pts, tone in (([(4, 60), (26, 26), (48, 52), (70, 30), (100, 62), (100, 80), (4, 80)], (158, 164, 182)),
                              ([(76, 66), (112, 28), (138, 54), (156, 36), (171, 56), (171, 80), (76, 80)], (138, 146, 168))):
                d.polygon(pts, fill=tone)
            for pts in ([(26, 26), (20, 36), (27, 33), (33, 38), (34, 35)], [(112, 28), (103, 38), (111, 36), (119, 41), (121, 37)],
                        [(156, 36), (150, 43), (156, 42), (162, 46)]):
                d.polygon(pts, fill=(244, 248, 250))
            d.rectangle([4, 72, width - 5, bottom], fill=(126, 178, 98))
            d.line([(4, 72), (width - 5, 72)], fill=(166, 212, 128))
            self.dirt(d, bottom - 12, bottom)
            # La caseta.
            d.rectangle([10, 54, 40, 86], fill=(206, 158, 98), outline=ink)
            for y in range(58, 86, 5):
                d.line([(11, y), (39, y)], fill=(166, 120, 70))
            d.polygon([(5, 55), (25, 36), (45, 55)], fill=(206, 74, 60), outline=ink)
            d.line([(10, 53), (25, 39)], fill=(240, 126, 100))
            # La boca de la mina, con su entibado y el raíl.
            d.pieslice([116, 42, 168, 108], 180, 360, fill=(112, 104, 106), outline=ink)
            for k in range(26):
                a = math.pi * (0.08 + 0.84 * ((k * 7) % 26) / 26)
                r = 17 + (k * 5) % 8
                d.point((142 + round(r * math.cos(a)), 75 - round(r * 1.1 * math.sin(a))), fill=(146, 138, 138))
            d.pieslice([128, 54, 156, 100], 180, 360, fill=(30, 26, 34))
            d.rectangle([128, 76, 156, bottom - 12], fill=(30, 26, 34))
            for x in (127, 155):
                d.rectangle([x, 60, x + 3, bottom - 12], fill=(172, 124, 74), outline=ink)
            d.rectangle([124, 57, 161, 61], fill=(214, 168, 106), outline=ink)
            for x in range(98, 168, 7):
                d.rectangle([x, bottom - 8, x + 3, bottom - 3], fill=(108, 72, 46))
            for y in (bottom - 7, bottom - 4):
                d.line([(96, y), (width - 5, y)], fill=(196, 200, 208))
            for name, x, base in (('carretilla', 112, bottom - 9), ('tablas', 16, bottom - 3), ('peon', 33, bottom - 4),
                                  ('ladrillos', 50, bottom - 3), ('cubo', 63, bottom - 4), ('pala', 73, bottom - 3)):
                self.put(d, name, x, base)

        def frame_border(self, d, h):
            """Vigas con la cinta amarilla y negra de obra en las esquinas."""
            kit.box(d, h, (166, 118, 70), (218, 170, 108), (110, 74, 44))
            for k in range(12, width - 12, 16):
                for y in (1, h - 3):
                    d.line([(k, y + 1), (k + 9, y + 1)], fill=(140, 96, 56))
            for k in range(24):
                tone = (250, 200, 60) if k // 4 % 2 == 0 else (44, 38, 42)
                for t in (1, 2):
                    for x, y in ((k + t, t), (width - 1 - k - t, t), (k + t, h - 1 - t), (width - 1 - k - t, h - 1 - t),
                                 (t, k + t), (width - 1 - t, k + t), (t, h - 1 - k - t), (width - 1 - t, h - 1 - k - t)):
                        d.point((x, y), fill=tone)

    class Plano(Base):
        name = 'plano'
        base, light, dark, edge = (52, 98, 164), (110, 158, 214), (30, 62, 118), (18, 30, 58)
        slot_fill, slot_shadow, slot_light = (28, 50, 92), (16, 30, 60), (118, 166, 220)
        plate, plate_edge = (236, 242, 248), (18, 30, 58)
        tile_face = (30, 44, 78)
        mark = (250, 208, 96)
        ground, shadow = (196, 150, 98), (118, 84, 54)
        line = (206, 226, 246)     # el trazo del plano
        faint = (120, 164, 214)

        def material(self, d, x0, y0, x1, y1):
            """Papel azul cuadriculado."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for x in range(x0, x1 + 1, 6):
                d.line([(x, y0), (x, y1)], fill=(60, 108, 176) if (x - x0) % 24 else (78, 126, 192))
            for y in range(y0, y1 + 1, 6):
                d.line([(x0, y), (x1, y)], fill=(60, 108, 176) if (y - y0) % 24 else (78, 126, 192))

        def wall(self, d, y0, y1):
            """El corcho detrás de la mesa, con notas clavadas."""
            d.rectangle([4, y0, width - 5, y1], fill=(214, 178, 128))
            for k in range(90):
                d.point((5 + (k * 53) % (width - 11), y0 + 1 + (k * 7) % 13), fill=((190, 150, 100), (232, 200, 152))[k % 2])
            for k, x in enumerate(range(20, width - 20, 27)):
                d.rectangle([x, y0 + 1, x + 9, y0 + 7], fill=((250, 236, 150), (190, 226, 246), (250, 196, 186))[k % 3])
                d.point((x + 4, y0 + 1), fill=(214, 58, 54))
                d.line([(x + 2, y0 + 4), (x + 7, y0 + 4)], fill=(120, 104, 92))

        def sheet(self, d, bottom):
            self.material(d, 4, 16, width - 5, bottom)
            d.rectangle([7, 19, width - 8, bottom - 3], outline=self.faint)

        def measure(self, d, x0, x1, y):
            """Una cota: la línea con sus topes y flechas."""
            d.line([(x0, y), (x1, y)], fill=self.faint)
            for x, s in ((x0, 1), (x1, -1)):
                d.line([(x, y - 2), (x, y + 2)], fill=self.line)
                d.point([(x + s, y - 1), (x + s, y + 1), (x + 2 * s, y - 2), (x + 2 * s, y + 2)], fill=self.faint)

        def scene_profesion(self, d, bottom):
            """El despiece de un pico y un engranaje, con sus cotas."""
            self.sheet(d, bottom)
            d.arc([14, 72, 72, 112], 205, 335, fill=self.line, width=2)
            d.arc([14, 77, 72, 117], 208, 332, fill=self.line)
            d.rectangle([40, 73, 46, 101], outline=self.line)
            d.line([(43, 77), (43, 99)], fill=self.faint)
            self.measure(d, 17, 69, 102)
            cx, cy = 126, 87
            for k in range(10):
                a = k * math.pi / 5
                x, y = cx + 14 * math.cos(a), cy + 14 * math.sin(a)
                d.rectangle([x - 2, y - 2, x + 2, y + 2], outline=self.line)
            d.ellipse([cx - 12, cy - 12, cx + 12, cy + 12], fill=self.base, outline=self.line)
            d.ellipse([cx - 4, cy - 4, cx + 4, cy + 4], outline=self.line)
            d.line([(cx - 19, cy), (cx + 19, cy)], fill=self.faint)
            d.line([(cx, cy - 16), (cx, cy + 16)], fill=self.faint)
            for y in range(76, 101, 5):
                d.line([(150, y), (165 - (y * 3) % 7, y)], fill=self.faint)
            for x in range(12, width - 14, 14):
                d.line([(x, 25), (x + 8, 25)], fill=self.faint)

        def scene_habilidad(self, d, bottom):
            """La curva de aprendizaje y la rueda de aptitudes."""
            self.sheet(d, bottom)
            d.line([(16, 60), (16, 101), (72, 101)], fill=self.line, width=2)
            for k in range(6):
                x, tall = 21 + k * 8, 5 + k * k + 2 * k // 3
                d.rectangle([x, 100 - min(tall, 38), x + 5, 100], outline=self.faint)
            curve = [(18 + k, 98 - round(38 * (k / 52) ** 1.7)) for k in range(53)]
            d.line(curve, fill=(250, 208, 96), width=2)
            cx, cy = 132, 79
            for r in (8, 15, 22):
                d.polygon([(cx + r * math.sin(k * math.pi / 3), cy - r * math.cos(k * math.pi / 3)) for k in range(6)],
                          outline=self.faint)
            for k in range(6):
                d.line([(cx, cy), (cx + 22 * math.sin(k * math.pi / 3), cy - 22 * math.cos(k * math.pi / 3))], fill=self.faint)
            d.polygon([(cx + r * math.sin(k * math.pi / 3), cy - r * math.cos(k * math.pi / 3))
                       for k, r in enumerate((19, 12, 21, 9, 16, 20))], fill=(96, 150, 206), outline=(250, 208, 96))
            for x in range(12, width - 14, 14):
                d.line([(x, 25), (x + 8, 25)], fill=self.faint)

        def scene_horario(self, d, bottom):
            """La jornada: del amanecer a la noche sobre la esfera de un reloj."""
            self.sheet(d, bottom)
            for k in range(4, width - 4):
                y = 62 - round(10 * math.sin(math.pi * (k - 4) / (width - 9)))
                if k % 4 < 2:
                    d.point((k, y), fill=self.line)
            d.ellipse([12, 56, 28, 72], fill=(250, 208, 96), outline=ink)
            for k in range(8):
                a = k * math.pi / 4
                d.line([(20 + 11 * math.cos(a), 64 + 11 * math.sin(a)), (20 + 14 * math.cos(a), 64 + 14 * math.sin(a))],
                       fill=(250, 208, 96))
            d.ellipse([147, 56, 163, 72], fill=(226, 234, 246), outline=ink)
            d.ellipse([152, 54, 166, 68], fill=self.base)
            for x, y in ((140, 78), (160, 80), (150, 90), (164, 94), (136, 96)):
                d.point([(x, y), (x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], fill=(244, 248, 252))
            cx, cy = 88, 71
            d.ellipse([cx - 15, cy - 15, cx + 15, cy + 15], fill=(236, 242, 248), outline=ink)
            d.ellipse([cx - 12, cy - 12, cx + 12, cy + 12], outline=(150, 176, 210))
            for k in range(12):
                a = k * math.pi / 6
                d.point((cx + round(10 * math.sin(a)), cy - round(10 * math.cos(a))), fill=(30, 44, 78))
            d.line([(cx, cy), (cx, cy - 9)], fill=(30, 44, 78), width=2)
            d.line([(cx, cy), (cx + 6, cy + 3)], fill=(214, 58, 54), width=2)
            for k, (tone, wide) in enumerate((((250, 208, 96), 15), ((112, 208, 100), 28), ((244, 142, 50), 14))):
                x = 12 + (0, 17, 47)[k]
                d.rectangle([x, 92, x + wide, 98], fill=tone, outline=ink)
            for k, (tone, wide) in enumerate((((112, 208, 100), 16), ((150, 120, 210), 12))):
                x = 101 + (0, 18)[k]
                d.rectangle([x, 92, x + wide, 98], fill=tone, outline=ink)

        def scene_evento(self, d, bottom):
            """El parte del día: la nube con su rayo y la gráfica del ánimo."""
            self.sheet(d, bottom)
            for dx, dy, r in ((22, 70, 9), (34, 65, 12), (48, 68, 10), (57, 73, 7)):
                d.ellipse([dx - r, dy - r, dx + r, dy + r], fill=(226, 236, 248), outline=ink)
            d.rectangle([20, 70, 58, 78], fill=(226, 236, 248))
            for dx, dy, r in ((22, 70, 7), (34, 65, 10), (48, 68, 8), (57, 73, 5)):
                d.ellipse([dx - r, dy - r, dx + r, dy + r], fill=(226, 236, 248))
            d.line([(17, 79), (62, 79)], fill=ink)
            d.polygon([(40, 80), (32, 91), (38, 91), (34, 101), (47, 87), (41, 87), (45, 80)], fill=(250, 208, 96), outline=ink)
            for x in (20, 26, 52, 58):
                d.line([(x, 83), (x - 3, 90)], fill=(150, 200, 240))
            d.line([(104, 56), (104, 100), (163, 100)], fill=self.line, width=2)
            points = [(107, 72), (114, 66), (121, 70), (128, 84), (135, 92), (142, 86), (149, 74), (156, 66), (162, 60)]
            d.line(points, fill=(250, 208, 96), width=2)
            for x, y in points[::2]:
                d.rectangle([x - 1, y - 1, x + 1, y + 1], fill=(222, 68, 60))
            for y in (64, 76, 88):
                for x in range(107, 162, 5):
                    d.point((x, y), fill=self.faint)
            for x in range(12, width - 14, 14):
                d.line([(x, 25), (x + 8, 25)], fill=self.faint)

        def frame_border(self, d, h):
            """Regla de madera clara con sus marcas y cinta en las esquinas."""
            kit.box(d, h, (226, 184, 120), (250, 222, 168), (162, 116, 66))
            for k in range(10, width - 9, 4):
                long = (k - 10) % 20 == 0
                for y, s in ((0, 1), (h - 1, -1)):
                    d.line([(k, y + s), (k, y + s * (2 if long else 1))], fill=(110, 74, 44))
            for k in range(10, h - 9, 4):
                long = (k - 10) % 20 == 0
                for x, s in ((0, 1), (width - 1, -1)):
                    d.line([(x + s, k), (x + s * (2 if long else 1), k)], fill=(110, 74, 44))
            kit.corners(d, h, 8, (250, 232, 150), (206, 170, 80))

    return Obra(), Plano()


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)
    kit = comunes.Kit('workers', SPRITES, rim=(250, 212, 104))
    kit.write(MENUS, families(kit, kit.base(DARK_TITLE, STRIP, SHELF)), {'aspecto': kit.plated('aspecto')},
              {'trabajadores': {38: 'previous', 42: 'next'}, 'trabajador': {34: 'aspecto'}},
              {'limpiar': (232, 64, 64), 'despedir': (232, 64, 64)})


if __name__ == '__main__':
    main()
