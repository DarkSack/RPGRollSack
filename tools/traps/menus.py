"""Fondos dibujados de los menús de RPGRoll-Traps, dentro del pack del jar (namespace rpgroll_traps).

Dos familias: «foso» (las trampas: piedra de mazmorra) y «bateria» (torretas, munición y cámaras: chapa remachada).
Lo común está en tools/menus_comunes.py. Las casillas son las constantes de cada GUI: si cambias una aquí, cámbiala
también allí (lo vigila MenuArtTest). El pack.yml y los modelos de los objetos los pone sackito-network, no este guion.

Desde la raíz del repo:

    python -I -B tools/traps/menus.py
"""
import importlib.util
import math
from pathlib import Path

LIST = list(range(36))

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'trampas': ('foso', 5, LIST, {40: 'mas', 44: 'cerrar'}, []),
    'trampa_acciones': ('foso', 5, LIST, {40: 'mas', 44: 'volver'}, []),
    'trampa_lista': ('foso', 5, LIST, {40: 'mas', 44: 'volver'}, []),
    'trampa': ('foso', 3, [], {10: 'pergamino', 11: 'engranaje', 12: 'balanza', 13: 'muro', 14: 'mascara',
                               15: 'eslabones', 22: 'volver'}, []),
    'trampa_info': ('foso', 3, [], {10: 'etiqueta', 12: 'placa', 13: 'alcance', 14: 'reloj', 15: 'cargas', 22: 'volver'},
                    [11]),
    'trampa_bloque': ('foso', 3, [], {12: 'llave', 13: 'reloj', 22: 'volver'}, [10, 11, 14, 15]),
    'trampa_camuflaje': ('foso', 3, [], {11: 'mascara', 22: 'volver'}, [13, 15]),
    'trampa_zona': ('foso', 3, [], {10: 'esquina_roja', 12: 'esquina_azul', 14: 'si', 22: 'volver'}, []),
    'torretas': ('bateria', 5, LIST, {40: 'mas', 44: 'cerrar'}, []),
    'torreta': ('bateria', 3, [], {9: 'etiqueta', 11: 'alcance', 14: 'reloj', 15: 'ballesta', 16: 'balanza', 22: 'volver'},
                [10, 12, 13]),
    'torretas_catalogo': ('bateria', 6, list(range(27)) + list(range(36, 45)), {31: 'saetas', 49: 'cerrar'}, []),
    'torreta_municion': ('bateria', 3, list(range(18)), {}, [20, 21, 23, 24]),
    'camaras': ('bateria', 6, list(range(54)), {}, []),
}
# Títulos en dorado: sobre el gris de un cofre no se leen. El del monitor es gris oscuro.
DARK_TITLE = set(MENUS) - {'camaras'}

SPRITES = {
    'muro': ['ggGgggGgg..', 'ggGgggGgg..', 'GGGGGGGGG..', 'GgggGgggG..', 'GgggGgggG..', 'GGGGGyyyyy.', 'ggGggy...y.', 'ggGgyyyyyyy',
             'GGGGyyykyyy', 'GgggyyykyyY', 'GgggYYYYYYY'],
    'mascara': ['.nn.......NN.', 'nnnn.nnn.NNNN', '.nnnnnnnNNNN.', '..ncccccccN..', '.ncccccccccN.', '.ckkccccckkC.',
                '.ckwkcccckwC.'.replace('cccckwC', 'ccckwkC'), '.cckccccckcC.', '..ccccBcccC..', '..cccBBBccC..', '...cccccCC...',
                '....CCCC.....'],
    'eslabones': ['.gggg........', 'gG..gG.......', 'g....g.......', 'gG..ggggg....', '.gggG...gG...', '....g...g....',
                  '....gG..ggggg', '.....gggG...G', '.......g....g', '.......gG..gG', '........gggg.'],
    'placa': ['.....rrr.....', '.....rrr.....', '.....rrr.....', '...rrrrrrr...', '....rrrrr....', '.....rrr.....', '......r......',
              '.............', '..ggggggggg..', '..GGGGGGGGG..', 'ddddddddddddd', 'dkdkdkdkdkdkd'],
    'alcance': ['....tttt....', '..tt....tt..', '.t...tt...t.', '.t.tt..tt.t.', 't..t....t..t', 't.t..rr..t.t', 't.t..rr..t.t',
                't..t....t..t', '.t.tt..tt.t.', '.t...tt...t.', '..tt....tt..', '....tttt....'],
    'cargas': ['..ggggggg....', '.GGGGGGGGG...', '.dyyydyyyd.G.', '.dywydywydGG.', '.dyyydyyyd.G.', '.ddddddddd...', '.dyyydyyyd...',
               '.dywydywyd...', '.dyyydyyyd...', '.GGGGGGGGG...', '..GGGGGGG....'],
    'ballesta': ['bb.........bb', '.bB..ggg..Bb.', '.wbB.gGg.Bbw.', '.w.bBbbbBb.w.', '..w..bBb..w..', '...w.bBb.w...', '....wbBbw....',
                 '.....bBb.....', '.....bBb.....', '....YbBbY....', '.....bBb.....', '.....BBB.....'],
    'saetas': ['g...g...g..', 'gg..gg..gg.', 'gGg.gGg.gGg', '.b...b...b.', '.b...b...b.', '.b...b...b.', 'BBBBBBBBBBB', 'yYyyyYyyyYy',
               'BBBBBBBBBBB', '.b...b...b.', 'rbr.rbr.rbr', 'r.r.r.r.r.r'],
    'oveja': ['..wwwwwww....', '.wwwwwwwwwcc.', 'wwwwwwwwwckcc', 'wwwwwwwwwcccp', 'wwwwwwwwwgcc.', '.wwwwwwwwg...', '..GggggG.....',
              '..d....d.....', '..d....d.....'],
    'persona': ['..bbbbbbb..', '.bbbbbbbbB.', '.bcccccbbB.', '.cccccccccB'.replace('ccccccB', 'ccccccC'), '.cwtccwtccC', '.ccccBccccC',
                '.ccrrrcccC.', '..cccccCC..', '.tttttttTT.', 'ttttttttttT'],
    # El foso.
    'pinchos': ['.w...w...w..', '.g...g...g..', '.gG..gG..gG.', '.gG..gG..gG.', 'ggG.ggG.ggG.', 'ddddddddddd.'],
    'antorcha': ['..y..', '.yoy.', 'yowoy', '.ooo.', '.bbB.', '..bB.', '..bB.', '..bB.'],
    'calaverita': ['.wwww.', 'wwwwwg', 'wkwkwg', 'wwkwwg', '.wgwg.'],
    'lanzador': ['ggggggg', 'gGGGGGd', 'gGkkkGd', 'gGkrkGd', 'gGkkkGd', 'gGGGGGd', 'ddddddd'],
    'hueso': ['w......w', 'wwwwwwww', 'w......w'],
    'musgo': ['.nnn..n.', 'nNnnnnNn', '.N..N..N'],
    'bomba': ['......yo', '.....b.y', '...dd...', '.dddddd.', '.dwdddd.', 'ddwddddk', 'dddddddk', '.dddddk.', '..dkkk..'],
    'piston': ['bbbbbbbbb', 'bBBBBBBBb', '...ggG...', '...ggG...', 'ggggggggg', 'gGGGGGGGd', 'gGdddddGd', 'gGGGGGGGd', 'ddddddddd'],
    'piquito': ['.ggggg..', 'g...gGg.', '....b.Gg', '...b...g', '..b....g', '.b......', 'b.......'],
    # La batería.
    'torretita': ['.....gg....', 'ggggggGG...', 'GGGGGGGGd..', '....dGGGd..', '.....dGd...', '...ggggggg.', '...gGGGGGd.', '..ggggggggg',
                  '..gGGGGGGGd', '..ddddddddd'],
    'caja_saetas': ['.g..g..g..', '.gg.gg.gg.', '.b..b..b..', 'bbbbbbbbbb', 'bBBBBBBBBb', 'bBrBrBrBrb', 'bBBBBBBBBb', 'bbbbbbbbbb'],
    'camarita': ['ddddddd...', 'dgggggdkk.', 'dgrgggdttk', 'dgggggdttk', 'dddddddkk.', '..dd......', 'dddd......'],
    'saetita': ['r.......g.', 'rbbbbbbbgg', 'r.......g.'],
    'llave_inglesa': ['g..g..', 'gg.gg.', '.gggg.', '..gG..', '..gG..', '..gG..', '..gG..', '..GG..'],
    'bidon': ['.rrrrrr.', 'rrrrrrrR', 'rwrrrrrR', 'RRRRRRRR', 'rwyyyrrR', 'rwyyyrrR', 'RRRRRRRR', 'rwrrrrrR', '.RRRRRR.'],
    'tuerca': ['.ggg.', 'gG.Gg', 'g...g', 'gG.Gg', '.ggg.'],
}

SHELF = {
    'trampas': (('calaverita', 11), ('pinchos', 27), ('lanzador', 45), ('hueso', 60), ('pinchos', 109), ('calaverita', 126),
                ('lanzador', 141)),
    'trampa_acciones': (('bomba', 12), ('lanzador', 27), ('pinchos', 45), ('calaverita', 62), ('bomba', 107), ('piston', 122),
                        ('hueso', 140)),
    'trampa_lista': (('hueso', 12), ('calaverita', 26), ('piston', 42), ('pinchos', 61), ('lanzador', 107), ('bomba', 122),
                     ('calaverita', 140)),
    'torretas': (('torretita', 13), ('caja_saetas', 31), ('llave_inglesa', 45), ('torretita', 61), ('bidon', 107),
                 ('caja_saetas', 122), ('torretita', 140)),
    'torretas_catalogo': (('torretita', 14), ('bidon', 30), ('caja_saetas', 46), ('torretita', 66), ('torretita', 110),
                          ('caja_saetas', 127), ('bidon', 143), ('torretita', 159)),
    'torreta_municion': (('caja_saetas', 13), ('bidon', 30), ('llave_inglesa', 88), ('caja_saetas', 146), ('bidon', 162)),
}
STRIP = {
    'foso': (('calaverita', 84), ('hueso', 98), ('musgo', 112), ('calaverita', 126), ('hueso', 140), ('musgo', 155)),
    'bateria': (('saetita', 86), ('tuerca', 100), ('camarita', 113), ('saetita', 128), ('tuerca', 142), ('camarita', 155)),
}


def families(kit, Base):
    ink, white, mix, width = kit.ink, kit.white, kit.mix, kit.width

    class Foso(Base):
        name = 'foso'
        base, light, dark, edge = (116, 118, 132), (158, 162, 178), (76, 78, 92), (26, 26, 36)
        slot_fill, slot_shadow, slot_light = (48, 48, 62), (28, 28, 40), (146, 150, 168)
        plate, plate_edge = (222, 224, 230), (26, 26, 36)
        tile_face = (42, 42, 56)
        mark = (222, 68, 60)
        ground, shadow = (92, 94, 108), (44, 44, 58)

        def material(self, d, x0, y0, x1, y1):
            """Sillares con musgo."""
            d.rectangle([x0, y0, x1, y1], fill=self.dark)
            tones = ((116, 118, 132), (106, 108, 122), (126, 128, 142), (110, 114, 126))
            for r, y in enumerate(range(y0, y1 + 1, 9)):
                for c, x in enumerate(range(x0 - (9 if r % 2 else 0), x1 + 1, 18)):
                    a, b = max(x, x0), min(x + 16, x1)
                    if a <= b:
                        k = r * 5 + c * 3
                        d.rectangle([a, y, b, min(y + 7, y1)], fill=tones[k % 4])
                        d.line([(a, y), (b, y)], fill=mix(tones[k % 4], white, 0.2))
                        if k % 7 == 0 and b - a > 6 and y + 7 <= y1:
                            d.line([(a + 2, y + 7), (a + 7, y + 7)], fill=(86, 146, 84))
                            d.point([(a + 3, y + 6), (a + 5, y + 6)], fill=(116, 182, 104))

        def wall(self, d, y0, y1):
            """El pasillo en penumbra, con las antorchas."""
            self.dusk(d, y0, y1)
            for x in range(20, width - 10, 36):
                d.line([(x, y0), (x, y1 - 4)], fill=(38, 34, 50), width=3)

        def dusk(self, d, y0, y1):
            for y in range(y0, y1 + 1):
                for x in range(4, width - 4):
                    brick = (y - y0) % 8 == 7 or (x + ((y - y0) // 8 % 2) * 9) % 18 == 0
                    d.point((x, y), fill=(52, 48, 66) if brick else (72, 68, 90))

        def torch(self, d, x, y):
            for r, tone in ((15, (92, 80, 88)), (10, (124, 100, 88)), (6, (170, 132, 92))):
                d.ellipse([x - r, y - r - 2, x + r, y + r - 2], fill=tone)
            kit.icons['antorcha'](d, x, y)

        def floor(self, d, y, bottom, pit=None):
            d.rectangle([4, y, width - 5, bottom], fill=(104, 104, 120))
            d.line([(4, y), (width - 5, y)], fill=(156, 158, 176))
            for x in range(16, width - 6, 22):
                d.line([(x, y + 1), (x - 4, bottom)], fill=(76, 76, 92))
            if pit:
                x0, x1 = pit
                d.rectangle([x0, y, x1, bottom], fill=(24, 22, 32))
                d.line([(x0, y), (x0, bottom)], fill=(60, 58, 74))
                for x in range(x0 + 4, x1 - 2, 8):
                    d.polygon([(x - 2, bottom), (x + 2, bottom), (x, y - 5)], fill=(190, 194, 206), outline=ink)
                    d.line([(x, y - 4), (x, bottom)], fill=(244, 244, 240))

        def scene_trampa(self, d, bottom):
            """El pasillo: el foso de pinchos, los lanzadardos y las antorchas."""
            self.dusk(d, 16, bottom)
            for x in (14, 162):
                self.torch(d, x, 28)
            self.floor(d, bottom - 10, bottom, (98, 146))
            self.put(d, 'lanzador', 34, 31)
            for x in range(42, 104, 16):
                d.line([(x, 28), (x + 7, 28)], fill=(200, 160, 100))
                d.polygon([(x + 7, 26), (x + 7, 30), (x + 11, 28)], fill=(222, 226, 234))
            self.put(d, 'lanzador', 140, 31)
            for name, x in (('calaverita', 18), ('hueso', 33), ('pinchos', 52), ('musgo', 69), ('calaverita', 157)):
                self.put(d, name, x, bottom - 6)

        def scene_trampa_info(self, d, bottom):
            """La placa de presión con su radio, y los pinchos esperando arriba."""
            self.dusk(d, 16, bottom)
            for x in range(10, width - 8, 12):
                d.polygon([(x - 3, 16), (x + 3, 16), (x, 29)], fill=(190, 194, 206), outline=ink)
                d.line([(x, 17), (x, 26)], fill=(244, 244, 240))
            self.floor(d, bottom - 9, bottom)
            for r in (22, 32, 42):
                d.arc([36 - r, bottom - 6 - r // 2, 36 + r, bottom - 6 + r // 2], 180, 360, fill=(222, 68, 60))
            d.rectangle([22, bottom - 9, 50, bottom - 6], fill=(190, 194, 206), outline=ink)
            d.line([(24, bottom - 8), (48, bottom - 8)], fill=(244, 244, 240))
            for name, x in (('calaverita', 112), ('hueso', 126), ('pinchos', 146), ('musgo', 163)):
                self.put(d, name, x, bottom - 5)

        def scene_trampa_bloque(self, d, bottom):
            """La puerta reforzada. Encima de cada interruptor, lo que resiste."""
            self.dusk(d, 16, bottom)
            self.floor(d, bottom - 7, bottom)
            for name, x in (('piquito', 34), ('bomba', 88), ('piston', 106)):
                col = {'piquito': 2, 'bomba': 5, 'piston': 6}[name]
                x = 7 + col * 18 + 9
                d.rectangle([x - 8, 18, x + 8, 32], fill=(48, 44, 60), outline=(150, 152, 170))
                kit.icons[name](d, x, 25)
            d.rectangle([128, 20, 164, bottom - 7], fill=(150, 152, 168), outline=ink)
            d.rectangle([131, 23, 161, bottom - 7], fill=(112, 116, 134), outline=(70, 72, 90))
            for y in (28, 42, 56):
                d.rectangle([131, y, 161, y + 3], fill=(176, 180, 196), outline=(70, 72, 90))
                for x in range(134, 161, 6):
                    d.point((x, y + 1), fill=(56, 58, 74))
            d.rectangle([143, 45, 150, 53], fill=(230, 186, 92), outline=ink)
            d.line([(146, 48), (146, 51)], fill=ink, width=2)
            for name, x in (('calaverita', 16), ('hueso', 32), ('musgo', 52), ('calaverita', 112)):
                self.put(d, name, x, bottom - 3)

        def scene_trampa_camuflaje(self, d, bottom):
            """Lo que se ve y lo que hay: el prado a la izquierda, el foso a la derecha."""
            for y in range(16, bottom + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((120, 194, 236), (222, 240, 236), (y - 16) / (bottom - 16)))
            for x, r in ((24, 16), (70, 20), (120, 17), (158, 15)):
                d.pieslice([x - r * 2, 44, x + r * 2, 44 + r * 2], 180, 360, fill=(136, 190, 116))
            y = bottom - 14
            d.rectangle([4, y, width - 5, bottom], fill=(150, 104, 64))
            d.rectangle([4, y, width - 5, y + 3], fill=(104, 186, 88))
            for x in range(5, width - 5, 5):
                d.line([(x, y + 4), (x, y + 4 + x * 7 % 3)], fill=(104, 186, 88))
                d.point((x + 2, y - 1), fill=(142, 218, 116))
            for k in range(40):
                d.point((6 + (k * 41) % (width - 12), y + 7 + (k * 11) % 7), fill=(118, 78, 48))
            d.rectangle([106, y, 152, bottom], fill=(28, 24, 34))
            for x in range(111, 152, 8):
                d.polygon([(x - 3, bottom), (x + 3, bottom), (x, y + 1)], fill=(190, 194, 206), outline=ink)
                d.line([(x, y + 3), (x, bottom)], fill=(244, 244, 240))
            d.polygon([(106, y), (106, y + 3), (124, y - 3), (122, y - 6)], fill=(104, 186, 88), outline=ink)
            d.polygon([(152, y), (152, y + 3), (135, y - 3), (137, y - 6)], fill=(104, 186, 88), outline=ink)
            for x in (22, 46, 60):
                d.line([(x, y - 1), (x, y - 5)], fill=(60, 140, 64))
                d.ellipse([x - 2, y - 9, x + 2, y - 5], fill=((222, 68, 60), (250, 208, 96), (240, 150, 200))[x % 3], outline=ink)

        def scene_trampa_zona(self, d, bottom):
            """La planta del castillo, con la zona marcada de esquina a esquina."""
            d.rectangle([4, 16, width - 5, bottom], fill=(232, 214, 172))
            for k in range(150):
                d.point((5 + (k * 61) % (width - 11), 17 + (k * 17) % (bottom - 18)), fill=((214, 192, 146), (244, 230, 194))[k % 2])
            brown = (134, 98, 62)
            for area in ([12, 20, 60, 66], [60, 20, 122, 46], [122, 20, 163, 66], [60, 46, 122, 66]):
                d.rectangle(area, outline=brown, width=2)
            for area in ([57, 52, 63, 59], [84, 44, 92, 48], [119, 28, 125, 35], [119, 52, 125, 59]):
                d.rectangle(area, fill=(232, 214, 172))
            for x, y in ((130, 28), (142, 28), (154, 28), (130, 40), (142, 40), (154, 40)):
                d.rectangle([x, y, x + 3, y + 3], fill=brown)
            d.ellipse([140, 51, 152, 63], outline=brown, width=2)
            d.rectangle([13, 21, 103, 65], fill=None)
            for x in range(20, 108):
                if x % 6 < 4:
                    for y in (27, 60):
                        d.point([(x, y), (x, y + 1)], fill=(206, 52, 48))
            for y in range(27, 62):
                if y % 6 < 4:
                    for x in (20, 107):
                        d.point([(x, y), (x + 1, y)], fill=(206, 52, 48))

        def frame_border(self, d, h):
            """Reja de hierro con púas."""
            kit.box(d, h, (82, 84, 100), (150, 154, 172), (48, 48, 62))
            for k in range(14, width - 12, 10):
                for y in (1, h - 3):
                    d.rectangle([k, y, k + 1, y + 1], fill=(196, 200, 214))
            for k in range(14, h - 12, 10):
                for x in (1, width - 3):
                    d.rectangle([x, k, x + 1, k + 1], fill=(196, 200, 214))
            kit.corners(d, h, 10, (196, 200, 214), (118, 40, 44))

    class Bateria(Base):
        name = 'bateria'
        base, light, dark, edge = (104, 126, 136), (152, 176, 186), (66, 84, 94), (22, 30, 38)
        slot_fill, slot_shadow, slot_light = (36, 52, 62), (20, 32, 40), (136, 162, 174)
        plate, plate_edge = (214, 226, 228), (22, 30, 38)
        tile_face = (30, 42, 52)
        mark = (248, 150, 48)
        ground, shadow = (150, 112, 74), (78, 56, 42)

        def material(self, d, x0, y0, x1, y1):
            """Chapa remachada."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for y in range(y0, y1 + 1, 3):
                for x in range(x0 + y % 6, x1 + 1, 11):
                    d.line([(x, y), (min(x + 4, x1), y)], fill=(110, 133, 143))
            for x in range(x0 + 34, x1, 38):
                d.line([(x, y0), (x, y1)], fill=self.dark)
                d.line([(x + 1, y0), (x + 1, y1)], fill=self.light)
                for y in range(y0 + 3, y1, 10):
                    for dx in (-4, 5):
                        d.rectangle([x + dx, y, x + dx + 1, y + 1], fill=(170, 192, 200))
                        d.point((x + dx + 1, y + 1), fill=self.dark)

        def wall(self, d, y0, y1):
            """El taller: panel de herramientas con sus siluetas."""
            d.rectangle([4, y0, width - 5, y1], fill=(66, 88, 98))
            for y in range(y0 + 2, y1 - 3, 4):
                for x in range(7, width - 6, 6):
                    d.point((x, y), fill=(42, 58, 68))

        def scene_torretas_catalogo(self, d, bottom):
            """La cinta de munición separa las torretas de las saetas; abajo, el taller."""
            y0, y1 = 17 + 3 * 18, 17 + 4 * 18 - 1
            d.rectangle([4, y0, width - 5, y1], fill=(52, 70, 80))
            d.rectangle([4, y0 + 3, width - 5, y1 - 3], fill=(44, 40, 46), outline=ink)
            for x in range(9, width - 8, 7):
                d.rectangle([x, y0 + 5, x + 3, y1 - 5], fill=(214, 164, 72), outline=ink)
                d.point((x + 1, y0 + 6), fill=(255, 232, 160))
                d.line([(x + 1, y0 + 9), (x + 1, y1 - 6)], fill=(244, 206, 120))
            last = 17 + 5 * 18
            self.wall(d, last, last + 17)
            d.rectangle([4, last + 14, width - 5, last + 17], fill=self.ground)
            d.line([(4, last + 14), (width - 5, last + 14)], fill=mix(self.ground, white, 0.3))
            for name, x in SHELF['torretas_catalogo']:
                self.put(d, name, x, last + 14)

        def scene_torreta(self, d, bottom):
            """La torreta en la almena, apuntando a lo que asoma por el prado."""
            for y in range(16, bottom + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((76, 92, 150), (250, 176, 118), min(1, (y - 16) / 38)))
            d.ellipse([84, 20, 98, 34], fill=(255, 230, 168))
            for x, r in ((96, 18), (136, 22), (166, 16)):
                d.pieslice([x - r * 2, 50, x + r * 2, 50 + r * 2], 180, 360, fill=(108, 116, 128))
            d.rectangle([64, bottom - 8, width - 5, bottom], fill=(92, 134, 86))
            d.line([(64, bottom - 8), (width - 5, bottom - 8)], fill=(140, 186, 112))
            # La almena.
            d.rectangle([4, 53, 62, bottom], fill=(150, 156, 170), outline=ink)
            for x in (4, 24, 44):
                d.rectangle([x, 46, x + 11, 56], fill=(150, 156, 170), outline=ink)
                d.rectangle([x + 1, 53, x + 10, 57], fill=(150, 156, 170))
            for y in range(58, bottom, 5):
                d.line([(5, y), (61, y)], fill=(112, 118, 136))
                for x in range(10 + y % 2 * 6, 60, 13):
                    d.line([(x, y - 4), (x, y - 1)], fill=(112, 118, 136))
            # El disparo.
            for k, x in enumerate(range(52, 150, 14)):
                y = 27 + k * k // 5
                d.line([(x, y), (x + 6, y + k // 2)], fill=(255, 236, 170) if k % 2 else (248, 150, 48), width=2)
            d.rectangle([10, 21, 34, 32], fill=(104, 126, 136), outline=ink)
            d.line([(12, 23), (32, 23)], fill=(170, 192, 200))
            d.rectangle([34, 23, 50, 28], fill=(66, 84, 94), outline=ink)
            d.line([(35, 24), (49, 24)], fill=(136, 162, 174))
            d.rectangle([14, 26, 18, 29], fill=(222, 68, 60), outline=ink)
            d.rectangle([18, 32, 26, 34], fill=(66, 84, 94), outline=ink)
            for name, x in (('calavera', 150), ('caja_saetas', 122)):
                self.put(d, name, x, bottom - 4)

        def frame_border(self, d, h):
            """Acero con franjas de aviso y tornillos."""
            kit.box(d, h, (84, 104, 114), (156, 180, 190), (48, 62, 72))
            for k in range(12, width - 12):
                if k % 12 < 6:
                    for y in (1, h - 3):
                        t = (k % 12) < 6
                        d.point([(k, y), (min(k + 1, width - 12), y + 1)], fill=(248, 150, 48) if t else ink)
            for k in range(16, h - 12, 14):
                for x in (1, width - 3):
                    d.rectangle([x, k, x + 1, k + 1], fill=(196, 214, 220))
            kit.corners(d, h, 9, (214, 226, 228), (98, 118, 128))

    return Foso(), Bateria()


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)
    kit = comunes.Kit('traps', SPRITES, rim=(246, 170, 78))
    targets = {'aliados': 'escudo', 'enemigos': 'espadas', 'hostiles': 'calavera', 'pasivos': 'oveja', 'jugadores': 'persona'}
    items = {f'{name}_{state}': kit.lamp(icon, state == 'on') for name, icon in targets.items() for state in ('on', 'off')}
    kit.write(MENUS, families(kit, kit.base(DARK_TITLE, STRIP, SHELF)), items,
              {'trampa_bloque': {11: 'on', 14: 'off', 15: 'on'}, 'torreta': {12: 'jugadores_on', 13: 'hostiles_off'},
               'torreta_municion': {20: 'aliados_off', 21: 'enemigos_on', 23: 'hostiles_on', 24: 'pasivos_off'}},
              pack=False)


if __name__ == '__main__':
    main()
