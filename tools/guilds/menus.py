"""Fondos dibujados de los menús de RPGRoll-Guilds, dentro del pack del jar (namespace rpgroll_guilds).

Dos familias: «salon» (el gremio por dentro: el gran salón de roble, con sus pendones) y «campana» (lo de fuera: el
territorio, la diplomacia, el calendario y el equipo, en el campamento). Lo común está en tools/menus_comunes.py. Las
casillas son las constantes de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I -B tools/guilds/menus.py
"""
import importlib.util
import math
from pathlib import Path

LIST36, LIST45 = list(range(36)), list(range(45))

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'gremios_lista': ('salon', 6, LIST45, {53: 'cerrar'}, []),
    'gremio': ('salon', 5, [], {10: 'cuadrilla', 11: 'cofre', 12: 'castillo', 13: 'subir', 14: 'paloma', 15: 'mapa', 16: 'laurel',
                                20: 'calendario', 21: 'paleta', 40: 'puerta', 44: 'cerrar'}, [4]),
    'gremio_miembros': ('salon', 6, LIST45, {49: 'mas', 53: 'volver'}, []),
    'gremio_cofre': ('salon', 6, LIST45, {45: 'ingresar', 46: 'sacar', 48: 'libro', 49: 'monedas', 53: 'volver'}, []),
    'gremio_mejoras': ('salon', 3, [], {0: 'cofre', 1: 'monedas', 2: 'cuadrilla', 3: 'estrella', 4: 'castillo', 5: 'calendario', 26: 'volver'}, []),
    'gremio_logros': ('salon', 3, list(range(18)), {26: 'volver'}, []),
    'gremio_personalizar': ('salon', 3, [], {10: 'paleta', 12: 'estandarte', 13: 'pergamino', 14: 'etiqueta', 26: 'volver'}, [11]),
    'gremio_misiones': ('salon', 6, LIST36, {53: 'volver'}, []),
    'quests_admin': ('salon', 5, LIST36, {40: 'mas', 44: 'cerrar'}, []),
    'quest_editor': ('salon', 3, [], {9: 'etiqueta', 10: 'cambiar', 11: 'lupa', 12: 'diana', 13: 'monedas', 14: 'experiencia', 15: 'nivel',
                                      16: 'pergamino', 26: 'volver'}, []),
    'gremio_territorio': ('campana', 5, LIST36, {40: 'bandera', 44: 'volver'}, []),
    'gremio_diplomacia': ('campana', 6, LIST45, {53: 'volver'}, []),
    'gremio_calendario': ('campana', 5, LIST36, {40: 'mas', 44: 'volver'}, []),
    'equipo': ('campana', 6, list(range(9)), {10: 'mas', 11: 'etiqueta', 12: 'paleta', 13: 'cuadrilla', 14: 'nivel', 49: 'puerta', 53: 'cerrar'},
               [19, 20, 21, 28, 29, 30, 31]),
    'sin_equipo': ('campana', 6, [], {53: 'cerrar'}, [22]),
}
# Los títulos van en dorado: sobre el gris de un cofre no se leen.
DARK_TITLE = set(MENUS)
# Los interruptores del equipo: el menú pone <nombre>_on o <nombre>_off (GuildMenus.lamp).
LAMPS = {'comparte_xp': 'experiencia', 'comparte_loot': 'cofre', 'comparte_oro': 'monedas', 'buff_xp': 'estrella', 'buff_damage': 'espadas',
         'buff_regen': 'corazon', 'buff_speed': 'bota_alada'}

SPRITES = {
    'bota_alada': ['.......bbbb..', 'w......bbbb..', 'wwg....bbbb..', '.wwwg..bbBb..', 'w.wwwg.bbBb..', '.wwwwwgbbBb..', '..wwwwgbbbbb.',
                   '...wwg.bbbbbb', '......bbbbbbb', '......BBBBBBB', '......kkk.kkk'],
    'candado': ['...gggg...', '..g....g..', '..g....g..', '..g....g..', '.yyyyyyyy.', '.yYYYYYYy.', '.yYYkkYYy.', '.yYYkkYYy.', '.yYYYkYYy.', '.yYYYYYYy.',
                '.yyyyyyyy.'],
    # El salón.
    'maestro': ['..y.y.y..', '..yyyyy..', '..cccc...', '..ckck...', '..wwww...', '.rrwwrr..', 'rrryyrrr.', 'crrrrrrc.', '.rrrrrr..', '.rryyrr..', '.rrrrrr..',
                '.RRRRRR..'],
    'guardia': ['...r....', '..gggg..', '.gggggg.', '.gkkkkg.', '..cccc.y', '.gtttggy', 'gGtttGgy', 'g.ttt.cy', '..gGg..y', '..g.g..y', '..G.G..y', '.dd.dd.y'],
    'pendon': ['yyyyyyy', '.rrrrr.', '.rryrr.', '.ryyyr.', '.rryrr.', '.rrrrr.', '.rr.rr.', '.r...r.'],
    'pendon_azul': ['yyyyyyy', '.ttttt.', '.ttwtt.', '.twwwt.', '.ttwtt.', '.ttttt.', '.tt.tt.', '.t...t.'],
    'jarra': ['.www...', 'wwwwww.', 'byybbyb', 'byybb.b', 'byybbyb', 'byybb..', 'bbbbb..'],
    'asado': ['...bb....', '..bbob...', '.bobbbbw.', '.bbbobbww', 'ggggggg..', '.GGGGG...'],
    'copa_oro': ['yyyyy', 'yywyy', '.yyy.', '..y..', '.YYY.'],
    'armadura': ['...gg...', '..gggg..', '..gkkg..', '..gggg..', '.gggggg.', 'gGggggGg', 'g.gGGg.g', 'd.gggg.d', '..g..g..', '..g..g..', '..d..d..', '.dd..dd.'],
    'baul_hierro': ['.dddddddd.', 'dggggggggd', 'dddddddddd', 'dgggyygggd', 'dgggyygggd', 'dggggggggd', 'dddddddddd'],
    'lingotillos': ['...yyy...', '..yyyyY..', '.yyyYyyY.', 'yyyyYyyyY', 'YYYYYYYYY'],
    'trofeo': ['.yyyyy.', 'yyyyyyy', 'y.ywy.y', '.yyyyy.', '..yyy..', '...y...', '..bbb..', '.bbbbb.'],
    'velon': ['..o..', '..y..', '.www.', '.wwg.', '.wwg.', 'yyyyy', '..Y..', '.YYY.'],
    'librote': ['tttttttt', 'tTTTTTTw', 'tyTTTyTw', 'tTTTTTTw', 'ttttttww'],
    # La campaña.
    'tienda_roja': ['......y......', '.....rwr.....', '....rrwrr....', '...wrrwrrw...', '..rwrrkrrwr..', '.rrwrkkkrwrr.', 'rrwrrkkkrrwrr', 'rrwrkkkkkrwrr'],
    'tienda_azul': ['......y......', '.....twt.....', '....ttwtt....', '...wttwttw...', '..twttkttwt..', '.ttwtkkktwtt.', 'ttwttkkkttwtt', 'ttwtkkkkktwtt'],
    'fogata': ['...o...', '..oro..', '.oyoo..', '.oyyoo.', 'ooywyoo', '.oywyo.', 'bBbBbBb', '.bBbBb.'],
    'heraldo': ['..rr.....', '.rrrr....', '..cc.....', '.ckck.yyy', '..cccyyyy', '.tttt.yyy', 'tttttc...', 'cttt.....', '.tttt....', '.b..b....', '.b..b....',
                'bb..bb...'],
    'espantapajaros': ['..yyyy..', '.yyyyyy.', '..bbbb..', '..bkbk..', 'bbrrrrbb', '..rrrr..', '..rRrr..', '...bb...', '...bb...', '...bb...'],
    'mojon_bandera': ['b.....', 'brrr..', 'brrrrr', 'brrr..', 'b.....', 'b.....', 'gggg..', 'GGGGG.'],
    'mojon_azul': ['b.....', 'bttt..', 'bttttt', 'bttt..', 'b.....', 'b.....', 'gggg..', 'GGGGG.'],
    'paloma_vuelo': ['w.....w..', 'ww...ww..', '.wwwwwwo.', '..wwwww..', 'gwwwww...', 'gg.......'],
    'mochila': ['..bbbb..', '.brrrrb.', '.bbbbbb.', 'bbyBByBb', 'bbBBBBbb', 'bbbyybbb', '.BBBBBB.'],
    'espada_clavada': ['..y..', '..b..', 'yyyyy', '..w..', '..wg.', '..wg.', '..wg.', '..w..', '.ggg.'],
    'arbolito': ['..nn..', '.nnnn.', 'nnwnnN', 'nnnnnN', '.nnNN.', '..bb..', '..bb..'],
}

SHELF = {
    'gremios_lista': (('trofeo', 31), ('jarra', 41), ('pendon_azul', 55), ('guardia', 69), ('maestro', 86), ('copa_oro', 101), ('pendon', 115),
                      ('armadura', 129), ('jarra', 143)),
    'gremio_miembros': (('jarra', 13), ('asado', 27), ('jarra', 41), ('guardia', 55), ('copa_oro', 69), ('maestro', 108), ('asado', 124), ('jarra', 138), ('velon', 150)),
    'gremio_cofre': (('lingotillos', 54), ('baul_hierro', 109), ('copa_oro', 123), ('lingotillos', 137), ('velon', 150)),
    'quests_admin': (('librote', 30), ('velon', 43), ('librote', 57), ('pendon', 70), ('librote', 108), ('trofeo', 121)),
    'gremio_territorio': (('mojon_bandera', 13), ('arbolito', 27), ('tienda_roja', 43), ('espantapajaros', 59), ('arbolito', 71), ('mojon_azul', 107), ('arbolito', 120),
                          ('tienda_azul', 135), ('mojon_bandera', 150)),
    'gremio_diplomacia': (('tienda_roja', 34), ('heraldo', 51), ('paloma_vuelo', 66), ('espada_clavada', 80), ('espada_clavada', 91), ('paloma_vuelo', 104), ('heraldo', 119)),
    'gremio_calendario': (('fogata', 13), ('mochila', 27), ('tienda_azul', 43), ('heraldo', 59), ('arbolito', 71), ('fogata', 107), ('heraldo', 121), ('tienda_roja', 137),
                          ('mochila', 151)),
}
STRIP = {
    'salon': (('copa_oro', 85), ('jarra', 98), ('velon', 112), ('asado', 126), ('copa_oro', 139), ('librote', 154)),
    'campana': (('mochila', 85), ('fogata', 99), ('arbolito', 113), ('mojon_bandera', 126), ('fogata', 139), ('mochila', 154)),
}


def families(kit, Base):
    ink, white, mix, width = kit.ink, kit.white, kit.mix, kit.width

    class Salon(Base):
        name = 'salon'
        base, light, dark, edge = (128, 84, 60), (176, 124, 86), (86, 54, 44), (34, 20, 20)
        slot_fill, slot_shadow, slot_light = (60, 38, 38), (36, 22, 26), (174, 126, 90)
        plate, plate_edge = (242, 228, 196), (34, 20, 20)
        tile_face = (64, 26, 34)
        mark = (250, 208, 96)
        ground, shadow = (112, 72, 50), (54, 32, 28)

        def material(self, d, x0, y0, x1, y1):
            """Panel de roble con molduras."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for x in range(x0, x1 + 1, 24):
                e = min(x + 23, x1)
                d.line([(x, y0), (x, y1)], fill=self.dark)
                d.line([(x + 1, y0), (x + 1, y1)], fill=mix(self.base, white, 0.18))
                for y in range(y0 + 3 + (x // 24 * 7) % 11, y1 - 5, 13):
                    if x + 14 <= e:
                        d.line([(x + 8, y), (x + 8, y + 5)], fill=(112, 72, 52))
                        d.line([(x + 14, y + 4), (x + 14, y + 8 if y + 8 <= y1 else y1)], fill=(142, 96, 68))

        def stone(self, d, y0, y1):
            d.rectangle([4, y0, width - 5, y1], fill=(84, 78, 88))
            for r, y in enumerate(range(y0, y1 + 1, 8)):
                d.line([(4, y), (width - 5, y)], fill=(66, 60, 72))
                for x in range(4 + (r % 2) * 9, width - 5, 18):
                    d.line([(x, y), (x, min(y + 7, y1))], fill=(66, 60, 72))
                    if (x * 3 + r * 5) % 7 == 0 and x + 14 < width - 5 and y + 6 <= y1:
                        d.rectangle([x + 2, y + 2, x + 14, y + 6], fill=(96, 90, 100))

        def wall(self, d, y0, y1):
            self.stone(d, y0, y1)

        def floor(self, d, y, bottom):
            d.rectangle([4, y, width - 5, bottom], fill=(124, 80, 54))
            d.line([(4, y), (width - 5, y)], fill=(176, 126, 84))
            for k, x in enumerate(range(12, width - 6, 19)):
                d.line([(x, y + 1), (x - 3, bottom)], fill=(90, 56, 42))

        def window(self, d, x, y, w, h, tone):
            """Vidriera en arco."""
            d.pieslice([x, y, x + w, y + w], 180, 360, fill=ink)
            d.rectangle([x, y + w // 2, x + w, y + h], fill=ink)
            d.pieslice([x + 1, y + 1, x + w - 1, y + w - 1], 180, 360, fill=tone)
            d.rectangle([x + 1, y + w // 2, x + w - 1, y + h - 1], fill=tone)
            for k in range(3, w - 1, 4):
                for q in range(w // 2, h - 2, 4):
                    d.rectangle([x + k, y + q, x + k + 1, y + q + 1], fill=mix(tone, white, 0.25 + (k * 7 + q) % 4 * 0.12))
            d.line([(x + w // 2, y + 1), (x + w // 2, y + h - 1)], fill=ink)
            d.line([(x + 1, y + h // 2 + 2), (x + w - 1, y + h // 2 + 2)], fill=ink)

        def hang(self, d, x, y, h, face, dark, sign):
            d.rectangle([x - 9, y, x + 9, y + 1], fill=(214, 168, 84))
            d.polygon([(x - 7, y + 2), (x + 7, y + 2), (x + 7, y + h), (x, y + h - 5), (x - 7, y + h)], fill=face, outline=ink)
            d.line([(x + 6, y + 3), (x + 6, y + h - 1)], fill=dark)
            kit.icons[sign](d, x, y + h // 2 - 1)

        def torch(self, d, x, y):
            for r, tone in ((8, (108, 88, 84)), (5, (156, 112, 78))):
                d.ellipse([x - r, y - r, x + r, y + r], fill=tone)
            d.polygon([(x - 2, y + 2), (x, y - 5), (x + 2, y + 2)], fill=(244, 142, 50))
            d.rectangle([x - 1, y - 1, x, y + 2], fill=(255, 236, 160))
            d.rectangle([x - 1, y + 3, x + 1, y + 9], fill=(90, 58, 44), outline=ink)

        def scene_gremio(self, d, bottom):
            """El gran salón: vidrieras, pendones, la mesa larga y el maestro."""
            self.stone(d, 16, bottom)
            for x in (22, 144):
                self.window(d, x, 58, 20, 34, (70, 130, 170))
            for x, face, dark, sign in ((62, (190, 50, 56), (130, 30, 44), 'corona'), (114, (52, 104, 168), (32, 66, 116), 'escudo')):
                self.hang(d, x, 56, 36, face, dark, sign)
            for y in (52,):
                d.rectangle([4, y, width - 5, y + 2], fill=(150, 98, 60), outline=ink)
            for x in (51, 88, 126):
                self.torch(d, x, 64)
            self.floor(d, bottom - 12, bottom)
            d.polygon([(74, bottom), (80, bottom - 12), (96, bottom - 12), (102, bottom)], fill=(170, 44, 52))
            d.rectangle([14, bottom - 10, 70, bottom - 7], fill=(166, 112, 70), outline=ink)
            for x in (18, 64):
                d.rectangle([x, bottom - 7, x + 2, bottom], fill=(104, 66, 46))
            for name, x in (('jarra', 22), ('asado', 34), ('copa_oro', 46), ('jarra', 58)):
                self.put(d, name, x, bottom - 11)
            for name, x in (('guardia', 108), ('maestro', 122), ('armadura', 137), ('guardia', 150)):
                self.put(d, name, x, bottom - 4)

        def scene_gremio_mejoras(self, d, bottom):
            """La torre del gremio, con el andamio puesto."""
            self.stone(d, 16, bottom)
            d.rectangle([4, 36, width - 5, bottom], fill=(118, 168, 206))
            for x, y, w in ((24, 42, 9), (150, 40, 0), (60, 45, 7)):
                if w:
                    d.ellipse([x - w, y - 2, x + w, y + 3], fill=(236, 242, 246))
            d.rectangle([4, bottom - 6, width - 5, bottom], fill=(96, 148, 90))
            d.line([(4, bottom - 6), (width - 5, bottom - 6)], fill=(140, 190, 116))
            for k, (x, top) in enumerate(((18, 58), (42, 52), (66, 46), (92, 40))):
                d.rectangle([x, top, x + 18, bottom - 6], fill=(168, 164, 172), outline=ink)
                d.line([(x + 16, top + 2), (x + 16, bottom - 7)], fill=(120, 116, 128), width=2)
                for q in range(0, 18, 6):
                    d.rectangle([x + q, top - 3, x + q + 3, top], fill=(168, 164, 172), outline=ink)
                d.rectangle([x + 7, bottom - 13, x + 11, bottom - 6], fill=(90, 58, 44), outline=ink)
                if bottom - top > 24:
                    d.rectangle([x + 7, top + 5, x + 10, top + 9], fill=(250, 208, 96), outline=ink)
            d.line([(101, 37), (101, 24)], fill=(90, 58, 44))
            d.polygon([(102, 24), (113, 27), (102, 30)], fill=(222, 68, 60), outline=ink)
            for name, x in (('maestro', 120), ('lingotillos', 134), ('guardia', 147)):
                self.put(d, name, x, bottom - 4)

        def scene_gremio_personalizar(self, d, bottom):
            """El taller del heraldo: los pendones puestos a secar."""
            self.stone(d, 16, bottom)
            for x, face, dark, sign in ((22, (190, 50, 56), (130, 30, 44), 'corona'), (118, (52, 104, 168), (32, 66, 116), 'paloma'),
                                        (140, (74, 150, 78), (44, 100, 58), 'escudo'), (161, (150, 84, 190), (100, 50, 140), 'estrella')):
                self.hang(d, x, 18, 38, face, dark, sign)
            self.floor(d, bottom - 9, bottom)
            for name, x in (('velon', 14), ('librote', 32), ('copa_oro', 46), ('librote', 62), ('maestro', 82), ('jarra', 100), ('librote', 116), ('velon', 130), ('trofeo', 144)):
                self.put(d, name, x, bottom - 4)

        def scene_gremio_logros(self, d, bottom):
            """La vitrina, debajo de los logros."""
            y = bottom - 17
            self.stone(d, y, bottom)
            d.rectangle([4, bottom - 3, width - 5, bottom], fill=self.ground)
            d.line([(4, bottom - 3), (width - 5, bottom - 3)], fill=mix(self.ground, white, 0.3))
            for name, x in (('trofeo', 14), ('copa_oro', 28), ('armadura', 42), ('trofeo', 56), ('pendon', 70), ('maestro', 85), ('pendon_azul', 100), ('trofeo', 114),
                            ('armadura', 128), ('copa_oro', 142)):
                self.put(d, name, x, bottom - 4)

        def scene_gremio_misiones(self, d, bottom):
            """Arriba, las activas; en medio, las que se pueden empezar; abajo, el tablón."""
            y = 17 + 4 * 18
            self.stone(d, y, bottom)
            d.rectangle([14, y + 3, 118, bottom - 5], fill=(166, 112, 70), outline=ink)
            d.rectangle([17, y + 6, 115, bottom - 8], fill=(196, 146, 94))
            for k, (x, w, h) in enumerate(((21, 16, 17), (40, 13, 15), (57, 18, 16), (79, 14, 18), (96, 15, 14))):
                top = y + 8 + k % 2 * 2
                d.rectangle([x, top, x + w, top + h], fill=(242, 228, 196), outline=(150, 112, 74))
                for q in range(top + 5, top + h - 1, 3):
                    d.line([(x + 3, q), (x + w - 3 - q % 2 * 3, q)], fill=(170, 134, 96))
                d.rectangle([x + w // 2, top - 1, x + w // 2 + 1, top + 1], fill=(222, 68, 60) if k % 2 else (52, 132, 196))
            self.torch(d, 129, y + 12)
            for name, x in (('guardia', 129), ('maestro', 144)):
                self.put(d, name, x, bottom - 3)
            d.line([(4, bottom - 2), (width - 5, bottom - 2)], fill=(176, 126, 84))
            d.rectangle([4, bottom - 1, width - 5, bottom], fill=self.ground)

        def scene_quest_editor(self, d, bottom):
            """La mesa del escribano."""
            self.stone(d, 16, bottom)
            self.hang(d, 164, 18, 34, (190, 50, 56), (130, 30, 44), 'corona')
            for x in (16, 144):
                self.torch(d, x, 24)
            d.rectangle([4, bottom - 6, width - 5, bottom], fill=(150, 98, 60), outline=ink)
            d.line([(5, bottom - 5), (width - 6, bottom - 5)], fill=(204, 148, 96))
            for name, x in (('velon', 14), ('librote', 30), ('jarra', 44), ('librote', 60), ('trofeo', 76), ('maestro', 92), ('librote', 108), ('velon', 122), ('copa_oro', 135)):
                self.put(d, name, x, bottom - 5)

        def frame_border(self, d, h):
            """Marco de caoba con remaches de oro."""
            kit.box(d, h, (100, 40, 46), (158, 74, 72), (62, 22, 32))
            for k in range(14, width - 12, 10):
                for y in (1, h - 3):
                    d.rectangle([k, y, k + 1, y + 1], fill=(250, 208, 96))
                    d.point((k + 1, y + 1), fill=(176, 122, 52))
            for k in range(14, h - 12, 10):
                for x in (1, width - 3):
                    d.rectangle([x, k, x + 1, k + 1], fill=(250, 208, 96))
                    d.point((x + 1, k + 1), fill=(176, 122, 52))
            kit.corners(d, h, 12, (250, 216, 122), (176, 122, 52))

    class Campana(Base):
        name = 'campana'
        base, light, dark, edge = (176, 150, 108), (216, 194, 150), (126, 100, 70), (44, 34, 26)
        slot_fill, slot_shadow, slot_light = (92, 74, 54), (62, 48, 38), (222, 200, 154)
        plate, plate_edge = (244, 234, 206), (44, 34, 26)
        tile_face = (40, 62, 52)
        mark = (112, 200, 104)
        ground, shadow = (96, 148, 90), (56, 92, 62)

        def material(self, d, x0, y0, x1, y1):
            """Lona cosida."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for y in range(y0, y1 + 1, 3):
                for x in range(x0 + (y // 3 % 2) * 2, x1 + 1, 4):
                    d.point((x, y), fill=(188, 162, 120))
            for x in range(x0 + 28, x1 - 4, 46):
                d.line([(x, y0), (x, y1)], fill=(148, 122, 84))
                for y in range(y0 + 1, y1 - 1, 5):
                    d.line([(x - 1, y), (x + 1, y + 1)], fill=(236, 218, 176))

        def meadow(self, d, y0, bottom, horizon):
            for y in range(y0, horizon + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((112, 168, 214), (222, 236, 232), (y - y0) / max(1, horizon - y0)))
            for x, r, tone in ((20, 20, (120, 168, 142)), (78, 28, (106, 154, 128)), (146, 24, (120, 168, 142))):
                d.pieslice([x - r * 2, horizon - r // 2, x + r * 2, horizon + r], 180, 360, fill=tone)
            d.rectangle([4, horizon, width - 5, bottom], fill=(96, 148, 90))
            d.line([(4, horizon), (width - 5, horizon)], fill=(140, 190, 116))
            for k in range((bottom - horizon) * 2):
                x, y = 6 + (k * 37) % (width - 13), horizon + 2 + (k * 19) % max(1, bottom - horizon - 3)
                d.point([(x, y), (x, y + 1)], fill=((74, 124, 78), (126, 178, 104))[k % 2])

        def wall(self, d, y0, y1):
            self.meadow(d, y0, y1, y0 + 9)

        def scene_equipo(self, d, bottom):
            """El campamento del equipo, alrededor de la hoguera."""
            y0 = 35
            self.meadow(d, y0, bottom, 76)
            for x, y, w in ((128, 44, 11), (156, 56, 8), (112, 58, 7)):
                d.ellipse([x - w, y - 2, x + w, y + 3], fill=(244, 248, 248))
                d.ellipse([x - w // 2, y - 5, x + w // 2, y + 2], fill=(252, 254, 254))
            for x in (108, 122, 160, 168):
                self.put(d, 'arbolito', x, 78)
            for name, x, y in (('tienda_roja', 116, 98), ('tienda_azul', 158, 98), ('fogata', 138, 104), ('mochila', 126, 110), ('espada_clavada', 150, 110),
                               ('heraldo', 14, bottom - 4), ('mochila', 32, bottom - 4), ('fogata', 48, bottom - 4), ('guardia', 64, bottom - 4), ('guardia', 108, bottom - 4),
                               ('espada_clavada', 124, bottom - 4), ('mojon_bandera', 140, bottom - 4), ('arbolito', 14, 96), ('mojon_azul', 98, 100)):
                self.put(d, name, x, y)

        def scene_sin_equipo(self, d, bottom):
            """El camino, y nadie más que tú."""
            self.meadow(d, 16, bottom, 66)
            d.ellipse([128, 22, 146, 40], fill=(255, 240, 180))
            for x, y, w in ((34, 30, 13), (92, 24, 10), (112, 42, 9), (62, 46, 8)):
                d.ellipse([x - w, y - 2, x + w, y + 3], fill=(244, 248, 248))
                d.ellipse([x - w // 2, y - 5, x + w // 2, y + 2], fill=(252, 254, 254))
            for y in range(66, bottom + 1):
                t = (y - 66) / (bottom - 66)
                cx = 88 + 26 * math.sin(t * 3.4) * (1 - t)
                d.line([(cx - 3 - 18 * t, y), (cx + 3 + 18 * t, y)], fill=(206, 178, 124) if y % 5 else (188, 158, 106))
            for name, x, y in (('arbolito', 16, 78), ('arbolito', 30, 74), ('arbolito', 146, 76), ('arbolito', 162, 82), ('tienda_roja', 34, 112), ('fogata', 56, 118),
                               ('mochila', 20, 120), ('espantapajaros', 142, 106), ('mojon_bandera', 118, 100), ('heraldo', 88, bottom - 6), ('espada_clavada', 126, 120)):
                self.put(d, name, x, y)

        def frame_border(self, d, h):
            """Palos atados con cuerda."""
            kit.box(d, h, (122, 84, 54), (176, 130, 86), (80, 52, 38))
            for k in range(20, width - 16, 26):
                for y in (0, h - 4):
                    d.rectangle([k, y, k + 5, y + 3], fill=(232, 216, 170), outline=ink)
                    d.line([(k + 2, y + 1), (k + 3, y + 2)], fill=(166, 142, 96))
            for k in range(22, h - 16, 26):
                for x in (0, width - 4):
                    d.rectangle([x, k, x + 3, k + 5], fill=(232, 216, 170), outline=ink)
                    d.line([(x + 1, k + 2), (x + 2, k + 3)], fill=(166, 142, 96))
            kit.corners(d, h, 9, (160, 216, 132), (70, 130, 78))

    return Salon(), Campana()


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)
    kit = comunes.Kit('guilds', SPRITES, rim=(255, 206, 110))
    items = {f'{name}_{state}': kit.lamp(icon, state == 'on') for name, icon in LAMPS.items() for state in ('on', 'off')}
    items['candado'] = kit.bare(kit.icons['candado'])
    arrows = {45: 'previous', 52: 'next'}
    kit.write(MENUS, families(kit, kit.base(DARK_TITLE, STRIP, SHELF)), items, {
        'gremios_lista': arrows, 'gremio_diplomacia': arrows, 'quests_admin': {36: 'previous', 43: 'next'},
        'gremio_cofre': {slot: 'candado' for slot in range(27, 45)},
        'equipo': {19: 'comparte_xp_on', 20: 'comparte_loot_off', 21: 'comparte_oro_on', 28: 'buff_xp_on', 29: 'buff_damage_off', 30: 'buff_regen_on',
                   31: 'buff_speed_off'}})


if __name__ == '__main__':
    main()
