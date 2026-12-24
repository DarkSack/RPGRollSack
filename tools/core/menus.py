"""Fondos dibujados de los menús de RPGRoll (el core), dentro del pack del jar (namespace rpgroll_core).

Dos familias: «destino» (lo que ve el jugador: el templo donde elige raza, clase y oficio, de noche) y «archivo» (los
editores de administración: la biblioteca del cronista). Lo común está en tools/menus_comunes.py. Las casillas son las
constantes de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I -B tools/core/menus.py
"""
import importlib.util
from pathlib import Path

LIST36 = list(range(36))
CENTER = list(range(10, 17)) + list(range(19, 26))
ADMIN = {40: 'mas', 44: 'cerrar'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'raza': ('destino', 4, CENTER, {}, []),
    'clase': ('destino', 4, CENTER, {4: 'pergamino'}, []),
    'trabajos': ('destino', 5, CENTER, {4: 'libro'}, []),
    'trabajo_abandonar': ('destino', 3, list(range(9, 18)), {4: 'pergamino', 22: 'cerrar'}, []),
    'confirmar': ('destino', 3, [], {11: 'si', 15: 'volver'}, [13]),
    # Los botones de este invierten el color, así que solo llevan hueco: se ven tal cual.
    'confirmar_peligro': ('destino', 3, [], {}, [11, 13, 15]),
    'razas_admin': ('archivo', 5, LIST36, ADMIN, []),
    'clases_admin': ('archivo', 5, LIST36, ADMIN, []),
    'oficios_admin': ('archivo', 5, LIST36, ADMIN, []),
    'habilidades_admin': ('archivo', 5, LIST36, ADMIN, []),
    'rasgos_admin': ('archivo', 5, LIST36, ADMIN, []),
    'raza_editor': ('archivo', 3, [], {9: 'etiqueta', 10: 'pergamino', 11: 'grafica', 12: 'estrella', 13: 'libro', 14: 'escala', 15: 'bota_alada',
                                       26: 'volver'}, []),
    'clase_editor': ('archivo', 3, [], {9: 'etiqueta', 10: 'pergamino', 11: 'grafica', 12: 'estrella', 13: 'libro', 26: 'volver'}, []),
    'oficio_editor': ('archivo', 3, [], {9: 'etiqueta', 10: 'pergamino', 11: 'nivel', 12: 'experiencia', 13: 'grafica', 14: 'cofre', 15: 'mapa',
                                         26: 'volver'}, []),
    'habilidad_editor': ('archivo', 3, [], {9: 'etiqueta', 10: 'pergamino', 11: 'nivel', 12: 'gota_mana', 13: 'reloj', 14: 'espadas', 26: 'volver'}, []),
    'rasgo_editor': ('archivo', 3, [], {9: 'etiqueta', 10: 'pergamino', 11: 'nivel', 12: 'destellos', 26: 'volver'}, []),
}
# Los títulos van en dorado: sobre el gris de un cofre no se leen.
DARK_TITLE = set(MENUS)

SPRITES = {
    # Las razas.
    'humano': ['..bbbb..', '.bbbbbb.', '.bcccc..', '..ckck..', '..cccc..', '.rttttr.', 'rrttttrr', 'rcttttcr', 'rrBYYBrr', '.rttttr.', '..B..B..', '.BB..BB.'],
    'elfo': ['..yyyy...', '.yyyyyy.b', 'cyccccc.b', '.yckck.gb', '..cccc.gb', '.nnnnn.gb', 'nnnnnnccb', 'cnnnnn.gb', '.NYYNN.gb', '.nnnnn..b', '..b.b....',
             '.bb.bb...'],
    'enano': ['..gggg...', '.gggggg..', '.gckckg.g', '..cooc.gg', '.oooooogg', 'bbooooobb', 'bBoooobcb', 'c.booob.b', '..bBBb..b', '.kk..kk.b'],
    'orco': ['..NNNN...', '.nnnnnn..', 'nnknnknn.', '.nnnnnn..', '.nwnnwn..', 'bbbBBbbb.', 'nnbbbbnn.', 'nnBbbBnnd', 'nNbbbbNnd', '.nBBBBn.d', '..nn.nn.d', '..NN.NN..',
             '.dd..dd..'],
    'felino': ['.o....o..', '.oo..oo..', '.oooooo..', '.okooko.o', '.owrrwo.o', '..owwo.oo', '.pppppoo.', 'opppppo..', 'o.pPPp...', '..pppp...', '..o..o...',
               '.oo..oo..'],
    'draconido': ['y.....y..', 'yy...yy..', '.rrrrr...', '.rkrkr.rr', '.rrrrrrrr', '..rwwr.rr', 'RrcccrRr.', 'rrcccrrr.', 'r.cccr.rr', '..rrrr..r', '..r..r...',
                  '.RR..RR..'],
    'hada': ['..pppp...', '.pppppp..', 't.ckck.t.', 'tt.cc.tt.', 'twtpptwt.', '.ttppttc.', '.twpptwyy', '..pppp...', '..pppp...', '...cc....', '...cc....'],
    'gigante': ['..GGGG...', '.GggggG..', '.gkggkg..', '.gggggg..', '..gddg...', 'GggggggG.', 'gggggggg.', 'ggBBBBgg.', 'ggbbbbgg.', 'G.bbbb.G.', '..gggg...', '..gggg...',
                '..gg.gg..', '..gg.gg..', '.GGg.GGg.'],
    # Las clases.
    'guerrero': ['...rr....', '..gggg..w', '.gggggg.w', '.gkkkkg.w', '..cccc..w', '.gggggg.w', 'gGggggGyy', 'g.gyyg.c.', 'tt.gg...y', 'ttgggg...', 't.g..g...',
                 '..d..d...', '.dd..dd..'],
    'arquera': ['..NNNN...', '.NNNNNN.b', '.NccccN..', '..ckck.w.', '..cccc.w.', '.nnnnn.w.', 'Nnnnnnccc', 'cnnnnn.w.', '..BYBB.w.', '..bbbb..b', '..b..b...',
                '.BB..BB..'],
    'bardo': ['r........', '.rppppp..', '.ppppppp.', '..ckck...', '..cccc...', '.pyyyyp..', 'ppyYYobbb', 'pcooooc..', '.pooop...', '.pPPPp...', '..y..y...', '.BB..BB..'],
    'clerigo': ['..wwww..y', '.wyyyyw.y', '.wckckwyy', '..cccc..y', '.wwwwww.y', 'wwwyywwcc', 'cwyyyyw.b', '.wwyyww.b', '.wwyyww.b', '.wwwwww.b', '.gwwwwg.b',
                '.gggggg.b'],
    'picaro': ['..dddd...', '.dddddd..', '.dkkkkd..', '..ckck...', '..rrrr...', '.dddddd..', 'dddddddd.', 'c.dYYd.c.', 'w.dddd.w.', 'w.d..d.w.', '..d..d...', '.kk..kk..'],
    # Los oficios.
    'minero': ['...yy....', '..yyyy...', '.YyyyyY..', '..ckck...', '..cbbc.gg', '.tttttgg.', 'ttTttTcg.', 'c.tttt.b.', '..TTTT.b.', '..dddd.b.', '..d..d...', '.kk..kk..'],
    'granjera': ['..yyyy...', '.yyyyyy..', 'yyyyyyyyy', '..ckck..y', '.occcco.y', '.orrrro.y', '.rrwwrrc.', 'rcwwww.b.', '..wwww.b.', '.rrwwrrb.', '..c..c.b.',
                 '.bb..bb..'],
    'alquimista': ['..pppp...', '.pppppp..', '.pckck...', '..wwww...', '.pwwwwp..', 'ppPwwPpp.', 'pc.PP.cn.', '.pppppnnn', '.pPPPpnwn', '.ppppp.n.', '.pppppp..',
                   'pppppppp.'],
    'exploradora': ['..bbbb...', '.bbbbbb..', 'bbbbbbbbb', '..ckck...', '..cccc.y.', '.NbNNbNY.', 'NNbNNbcy.', 'c.NNNN...', '..BYBB...', '..CCCC...', '..C..C...',
                    '.BB..BB..'],
    'columna': ['wwwwwwwwwwwww', 'cccccccccccccc'[:13], '.cwccwccwccC.', '.cwCcwCcwCcC.', '..wccwccwcC..', '..wCcwCcwCC..', '..wccwccwcC..', '..wCcwCcwCC..'],
    'yunquito': ['.ddddddd.', 'ggggggggg', '.ddddddd.', '...ddd...', '..ddddd..', '.bbbbbbb.'],
    'vagoneta': ['.t..y.r..', '.tt.yyrr.', 'ggggggggg', 'GgggggggG', '.GggggGG.', '..d...d..'],
    'alambique': ['...g.....', '..ggg....', '.gg.ggg..', '.nn...gg.', 'nnnn...g.', 'nNnn..nn.', '.nn..nnnn', '.oo...nn.'],
    'trigal': ['y..y..y..y', 'yy.yy.yy.y', '.yyY.yyYyy', '.yY.yyYyY.', '..n.nN.nN.', '..n..n..n.', '..N..N..N.'],
    'poste': ['...bb....', 'bbbbbbbr.', 'bccccccbr', 'bbbbbbbr.', '...bB....', '.gbbbbbbb', 'gbccccccb', '.gbbbbbbb', '...bB....', '...bB....', '...bB....'],
    # El archivo.
    'cronista': ['..wwww...', '.wwwwww..', '.wckckw..', '..wwww..w', '.Twwwt.w.', 'TTtwwtcw.', 'ct.tt.cc.', '.tttttccc', '.tTTTt...', '.tttttt..', '.TttttT..',
                 'TTTTTTTT.'],
    'globo': ['..tnnt...', '.tnnnntY.', 'ttnnttnnY', 'tntttnntY', 'ttttnnntY', '.ttttnt.Y', '..tttt.Y.', '...YYYY..', '....Y....', '..YYYYY..'],
    'pila_libros': ['.rrrrrrr.', '.wwwwwwr.', 'ttttttttt', 'twwwwwwww', '.yyyyyyy.', '.wwwwwwy.', 'pppppppp.', 'pwwwwwww.'],
    'figura_raza': ['..yyy..', '..yyy..', '.yyyyy.', 'y.yyy.y', '..yYy..', '..y.y..', '..y.y..', '.YYYYY.', 'bbbbbbb'],
    'busto_yelmo': ['...rr...', '..gggg..', '.gggggg.', '.gkkkkg.', '.ggkkgg.', '..gggg..', '.GggggG.', 'bbbbbbbb', '.BBBBBB.'],
    'orbe': ['..pppp..', '.pwwppp.', 'pwwppppP', 'pwppppPP', 'ppppppPP', '.pppPPP.', '..PPPP..', '.YYYYYY.', 'yyyyyyyy'],
}

SHELF = {
    'razas_admin': (('humano', 32), ('elfo', 46), ('enano', 60), ('orco', 73), ('cronista', 107), ('hada', 121)),
    'clases_admin': (('guerrero', 32), ('mago', 46), ('arquera', 60), ('bardo', 73), ('cronista', 107), ('clerigo', 121)),
    'oficios_admin': (('minero', 32), ('vagoneta', 46), ('granjera', 60), ('trigal', 73), ('cronista', 107), ('alquimista', 121)),
    'habilidades_admin': (('orbe', 32), ('pila_libros', 46), ('mago', 60), ('velon', 73), ('cronista', 107), ('orbe', 121)),
    'rasgos_admin': (('figura_raza', 32), ('pila_libros', 46), ('busto_yelmo', 60), ('estrellita', 73), ('cronista', 107), ('globo', 121)),
}
STRIP = {
    'destino': (('estrellita', 85), ('orbe', 99), ('estrellita', 113), ('figura_raza', 127), ('estrellita', 140), ('orbe', 154)),
    'archivo': (('velon', 85), ('pila_libros', 98), ('orbe', 112), ('pila_libros', 126), ('velon', 139), ('globo', 153)),
}


def families(kit, Base):
    ink, white, mix, width = kit.ink, kit.white, kit.mix, kit.width

    class Destino(Base):
        name = 'destino'
        base, light, dark, edge = (92, 98, 150), (146, 154, 206), (60, 62, 108), (20, 20, 44)
        slot_fill, slot_shadow, slot_light = (38, 40, 76), (22, 24, 50), (128, 136, 192)
        plate, plate_edge = (228, 230, 244), (20, 20, 44)
        tile_face = (30, 30, 66)
        mark = (182, 118, 240)
        ground, shadow = (108, 112, 158), (28, 28, 58)

        def material(self, d, x0, y0, x1, y1):
            """Losas de mármol azul, con vetas."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for r, y in enumerate(range(y0, y1 + 1, 18)):
                d.line([(x0, y), (x1, y)], fill=self.dark)
                for x in range(x0 + (r % 2) * 14, x1 + 1, 28):
                    e = min(y + 17, y1)
                    d.line([(x, y), (x, e)], fill=self.dark)
                    if y + 1 <= e:
                        d.line([(x + 1, y + 1), (min(x + 26, x1), y + 1)], fill=(108, 114, 168))
                    for k in range(0, 9):
                        if x + 6 + k < x1 and y + 4 + k // 2 < e:
                            d.point((x + 6 + k, y + 4 + k // 2 + (k * 5 + r) % 2), fill=(120, 126, 180))

        def night(self, d, y0, bottom, top=(26, 22, 66), low=(128, 88, 160)):
            for y in range(y0, bottom + 1):
                d.line([(4, y), (width - 5, y)], fill=mix(top, low, (y - y0) / max(1, bottom - y0)))
            for k in range(46):
                x, y = 6 + (k * 53) % (width - 12), y0 + 1 + (k * 31) % max(1, (bottom - y0) * 3 // 4)
                d.point((x, y), fill=((255, 246, 206), (190, 196, 250), (236, 240, 255))[k % 3])
                if k % 9 == 0:
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        d.point((x + dx, y + dy), fill=(150, 146, 214))

        def moon(self, d, x, y, r):
            d.ellipse([x - r - 2, y - r - 2, x + r + 2, y + r + 2], fill=(86, 76, 138))
            d.ellipse([x - r, y - r, x + r, y + r], fill=(246, 240, 214))
            for dx, dy, q in ((-2, -2, 2), (3, 1, 1), (-1, 4, 1)):
                d.ellipse([x + dx - q, y + dy - q, x + dx + q, y + dy + q], fill=(214, 204, 176))

        def pillar(self, d, x, y0, y1):
            """Columna acanalada, de y0 a y1."""
            d.rectangle([x - 7, y0, x + 7, y0 + 3], fill=(214, 216, 236), outline=ink)
            d.rectangle([x - 5, y0 + 4, x + 5, y1 - 4], fill=(176, 180, 212), outline=ink)
            for k, tone in ((-3, (222, 224, 242)), (0, (146, 150, 188)), (3, (130, 134, 174))):
                d.line([(x + k, y0 + 5), (x + k, y1 - 5)], fill=tone)
            d.rectangle([x - 7, y1 - 4, x + 7, y1], fill=(196, 200, 226), outline=ink)

        def dais(self, d, y, bottom):
            """El suelo del templo."""
            d.rectangle([4, y, width - 5, bottom], fill=(112, 116, 164))
            d.line([(4, y), (width - 5, y)], fill=(178, 182, 220))
            for k, x in enumerate(range(10, width - 6, 22)):
                d.line([(x, y + 1), (x - 4, bottom)], fill=(80, 82, 128))

        def constellation(self, d, points):
            d.line(points, fill=(132, 128, 200))
            for x, y in points:
                d.rectangle([x - 1, y - 1, x + 1, y + 1], fill=(255, 246, 206))

        def temple(self, d, bottom, cast):
            self.night(d, 16, bottom)
            self.moon(d, 156, 27, 7)
            self.constellation(d, [(30, 30), (40, 22), (52, 26), (62, 20)])
            self.constellation(d, [(108, 21), (118, 29), (131, 24), (140, 31)])
            for x in (15, 160):
                self.pillar(d, x, 38, bottom - 5)
            self.dais(d, bottom - 5, bottom)
            for name, x in cast:
                self.put(d, name, x, bottom - 2)

        def scene_raza(self, d, bottom):
            """El templo del destino, con las razas esperando."""
            self.temple(d, bottom, (('humano', 32), ('elfo', 47), ('enano', 61), ('orco', 73), ('felino', 104), ('hada', 118), ('draconido', 131), ('gigante', 145)))

        def scene_clase(self, d, bottom):
            """El mismo templo, ahora con las clases."""
            self.temple(d, bottom, (('guerrero', 31), ('arquera', 46), ('bardo', 60), ('orbe', 73), ('clerigo', 104), ('mago', 118), ('picaro', 132), ('guardia', 145)))

        def house(self, d, x, y, w, h, wall, roof):
            d.rectangle([x, y, x + w, y + h], fill=wall, outline=ink)
            d.polygon([(x - 3, y), (x + w // 2, y - 10), (x + w + 3, y)], fill=roof, outline=ink)
            d.rectangle([x + 4, y + 4, x + 8, y + 8], fill=(255, 214, 110), outline=ink)
            d.rectangle([x + w - 9, y + h - 9, x + w - 4, y + h], fill=(86, 56, 46), outline=ink)

        def scene_trabajos(self, d, bottom):
            """La calle de los oficios al anochecer."""
            self.night(d, 16, bottom, low=(214, 124, 130))
            self.moon(d, 22, 28, 6)
            self.constellation(d, [(108, 22), (120, 28), (134, 21), (150, 27)])
            floor = bottom - 9
            for x, y, w, wall, roof in ((10, floor - 19, 25, (168, 132, 108), (150, 62, 66)), (43, floor - 15, 22, (142, 136, 152), (70, 84, 140)),
                                        (74, floor - 20, 27, (176, 144, 112), (92, 124, 82)), (110, floor - 15, 22, (150, 126, 120), (156, 98, 52)),
                                        (139, floor - 19, 24, (142, 136, 152), (120, 70, 130))):
                self.house(d, x, y, w, floor - y, wall, roof)
            d.rectangle([4, floor, width - 5, bottom], fill=(104, 92, 116))
            d.line([(4, floor), (width - 5, floor)], fill=(160, 142, 160))
            for k in range(34):
                x, y = 6 + (k * 29) % (width - 14), floor + 2 + (k * 5) % 7
                d.line([(x, y), (x + 2, y)], fill=(84, 74, 98) if k % 2 else (128, 114, 138))
            for name, x in (('minero', 14), ('vagoneta', 28), ('granjera', 43), ('trigal', 58), ('pescador', 74), ('yunquito', 90), ('alquimista', 105), ('alambique', 119),
                            ('exploradora', 134), ('poste', 150), ('arquera', 163)):
                self.put(d, name, x, bottom - 3)

        def scene_trabajo_abandonar(self, d, bottom):
            """El cruce de caminos."""
            self.night(d, 16, bottom, low=(214, 124, 130))
            self.moon(d, 150, 26, 6)
            self.constellation(d, [(24, 29), (36, 22), (49, 28), (60, 21)])
            d.rectangle([4, bottom - 7, width - 5, bottom], fill=(72, 96, 92))
            d.line([(4, bottom - 7), (width - 5, bottom - 7)], fill=(120, 146, 122))
            d.polygon([(66, bottom), (80, bottom - 7), (96, bottom - 7), (110, bottom)], fill=(176, 146, 128))
            for name, x in (('arbolito', 13), ('minero', 28), ('vagoneta', 42), ('fogata', 56), ('poste', 108), ('exploradora', 123), ('mochila', 137), ('arbolito', 151),
                            ('arbolito', 164)):
                self.put(d, name, x, bottom - 3)

        def altar(self, d, bottom, glow, tone):
            """La luz que cae sobre lo que se decide."""
            for k, half in ((0.22, 34), (0.4, 24), (0.6, 14)):
                for y in range(16, bottom - 8):
                    w = half * (y + 30) // (bottom + 20)
                    for x in range(88 - w, 88 + w + 1):
                        if (x + y) % 2 == 0:
                            d.point((x, y), fill=mix(tone, glow, k))
            for x in (13, 163):
                self.pillar(d, x, 17, bottom - 6)
            self.dais(d, bottom - 6, bottom)
            for k, half in enumerate((30, 24, 18)):
                y = bottom - 4 - k * 4
                d.rectangle([88 - half, y, 88 + half, y + 4], fill=(190 - k * 8, 194 - k * 8, 224 - k * 6), outline=ink)

        def scene_confirmar(self, d, bottom):
            self.night(d, 16, bottom)
            self.constellation(d, [(30, 28), (40, 21), (52, 26), (64, 20)])
            self.constellation(d, [(110, 21), (122, 28), (134, 22), (146, 29)])
            self.altar(d, bottom, (255, 244, 196), (70, 58, 122))
            for name, x in (('humano', 32), ('velon', 47), ('velon', 129), ('mago', 144)):
                self.put(d, name, x, bottom - 3)

        def scene_confirmar_peligro(self, d, bottom):
            self.night(d, 16, bottom, top=(44, 14, 40), low=(170, 60, 70))
            self.altar(d, bottom, (255, 170, 120), (110, 36, 58))
            for name, x in (('calavera', 32), ('fogata', 48), ('fogata', 129), ('calavera', 145)):
                self.put(d, name, x, bottom - 3)

        def frame_border(self, d, h):
            """Marco de noche con estrellas de plata."""
            kit.box(d, h, (62, 52, 118), (122, 108, 186), (38, 30, 80))
            for k in range(16, width - 14, 14):
                for y in (1, h - 3):
                    d.point([(k, y), (k + 1, y), (k, y + 1), (k + 1, y + 1)], fill=(222, 226, 246))
            for k in range(16, h - 14, 14):
                for x in (1, width - 3):
                    d.point([(x, k), (x + 1, k), (x, k + 1), (x + 1, k + 1)], fill=(222, 226, 246))
            kit.corners(d, h, 13, (226, 230, 250), (142, 146, 190))

    class Archivo(Base):
        name = 'archivo'
        base, light, dark, edge = (66, 110, 112), (112, 162, 156), (40, 72, 80), (16, 32, 40)
        slot_fill, slot_shadow, slot_light = (34, 58, 64), (20, 38, 44), (112, 160, 152)
        plate, plate_edge = (236, 228, 200), (16, 32, 40)
        tile_face = (24, 46, 54)
        mark = (250, 208, 96)
        ground, shadow = (140, 92, 62), (30, 34, 40)

        def material(self, d, x0, y0, x1, y1):
            """Papel pintado con rombos."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    a, b = (x + y) % 14, (x - y) % 14
                    if a == 0 or b == 0:
                        d.point((x, y), fill=(56, 96, 100))
                    elif a == 7 and b == 7:
                        d.point((x, y), fill=(196, 170, 98))

        def books(self, d, x0, x1, y0, base, seed):
            """Una balda llena: lomos de alto y color distintos, algunos tumbados."""
            tones = ((178, 58, 58), (52, 132, 148), (208, 160, 70), (120, 82, 170), (86, 142, 88), (214, 200, 168), (70, 84, 140))
            x, k = x0, seed
            while x < x1 - 2:
                w = 2 + (k * 7) % 3
                h = min(base - y0, 7 + (k * 5) % 5)
                tone = tones[(k * 3 + seed) % len(tones)]
                if k % 6 != 5:
                    d.rectangle([x, base - h, min(x + w, x1), base], fill=tone, outline=ink)
                    d.point((min(x + w // 2, x1), base - h + 2), fill=(250, 220, 130))
                x, k = x + w + 1, k + 1

        def library(self, d, y0, bottom, seed=1):
            """La pared de estanterías."""
            d.rectangle([4, y0, width - 5, bottom], fill=(62, 42, 40))
            shelf = 15
            for r, base in enumerate(range(bottom - 7, y0 + 8, -shelf)):
                top = max(y0, base - shelf + 3)
                for c, x in enumerate(range(6, width - 8, 41)):
                    self.books(d, x, min(x + 38, width - 7), top, base, seed + r * 5 + c * 3)
                d.rectangle([4, base + 1, width - 5, base + 2], fill=(150, 100, 66))
                d.line([(4, base + 3), (width - 5, base + 3)], fill=(40, 26, 28))
            for x in range(4, width - 4, 41):
                d.rectangle([x, y0, x + 1, bottom], fill=(126, 82, 56))
                d.line([(x + 2, y0), (x + 2, bottom)], fill=(40, 26, 28))

        def wall(self, d, y0, y1):
            self.material(d, 4, y0, width - 5, y1)

        def lampara(self, d, x, y):
            for r, tone in ((8, (104, 84, 62)), (5, (166, 128, 74))):
                d.ellipse([x - r, y - r, x + r, y + r], fill=tone)
            kit.icons['velon'](d, x, y)

        def desk(self, d, bottom, seed, cast):
            """La mesa del cronista delante de su biblioteca."""
            self.library(d, 16, bottom, seed)
            y = bottom - 5
            d.rectangle([4, y, width - 5, bottom], fill=(158, 104, 66), outline=ink)
            d.line([(5, y + 1), (width - 6, y + 1)], fill=(212, 154, 100))
            for name, x in cast:
                self.put(d, name, x, y)

        def scene_raza_editor(self, d, bottom):
            self.desk(d, bottom, 1, (('velon', 13), ('humano', 27), ('elfo', 42), ('enano', 56), ('pila_libros', 71), ('cronista', 87), ('orco', 103), ('felino', 118),
                                     ('hada', 132), ('globo', 146)))

        def scene_clase_editor(self, d, bottom):
            self.desk(d, bottom, 4, (('velon', 13), ('guerrero', 27), ('arquera', 42), ('busto_yelmo', 57), ('pila_libros', 71), ('cronista', 87), ('mago', 103),
                                     ('clerigo', 118), ('bardo', 132), ('orbe', 146)))

        def scene_oficio_editor(self, d, bottom):
            self.desk(d, bottom, 2, (('velon', 13), ('minero', 27), ('vagoneta', 42), ('yunquito', 57), ('pila_libros', 71), ('cronista', 87), ('granjera', 103),
                                     ('trigal', 118), ('alambique', 132), ('globo', 146)))

        def scene_habilidad_editor(self, d, bottom):
            self.desk(d, bottom, 6, (('velon', 13), ('orbe', 27), ('pila_libros', 41), ('mago', 56), ('orbe', 71), ('cronista', 87), ('pila_libros', 103), ('orbe', 117),
                                     ('busto_yelmo', 131), ('velon', 146)))

        def scene_rasgo_editor(self, d, bottom):
            self.desk(d, bottom, 3, (('velon', 13), ('figura_raza', 27), ('pila_libros', 41), ('estrellita', 56), ('globo', 71), ('cronista', 87), ('busto_yelmo', 103),
                                     ('figura_raza', 117), ('pila_libros', 131), ('velon', 146)))

        def frame_border(self, d, h):
            """Encuadernación de cuero con cantoneras de latón."""
            kit.box(d, h, (112, 66, 48), (170, 110, 78), (70, 38, 34))
            for k in range(14, width - 12, 6):
                for y in (1, h - 2):
                    d.line([(k, y), (k + 2, y)], fill=(226, 190, 120))
            for k in range(14, h - 12, 6):
                for x in (1, width - 2):
                    d.line([(x, k), (x, k + 2)], fill=(226, 190, 120))
            kit.corners(d, h, 12, (244, 208, 118), (166, 118, 52))

    return Destino(), Archivo()


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)
    kit = comunes.Kit('core', SPRITES, rim=(140, 232, 160))
    # Los botones que no siempre están: con su placa, para que el fondo no enseñe uno que no hace nada.
    items = {'paso': kit.plated('pergamino'), 'volver': kit.plated(kit.m.icon_back), 'cancelar': kit.plated(kit.mj.ICONS['cerrar'])}
    # pack=False: el jar ya trae su pack.yml, el de los efectos S.P.E.C.I.A.L.
    kit.write(MENUS, families(kit, kit.base(DARK_TITLE, STRIP, SHELF)), items, {
        'raza': {4: 'paso', 31: 'cancelar'}, 'clase': {31: 'volver'},
        **{menu: {36: 'previous', 43: 'next'} for menu in MENUS if menu.endswith('_admin')}}, pack=False)


if __name__ == '__main__':
    main()
