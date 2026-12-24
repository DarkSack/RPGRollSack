"""Fondos dibujados de los menús de RPGRoll-Magic, dentro del pack del jar (namespace rpgroll_magic).

Dos familias: «torre» (el Magic Studio y sus editores: la torre del mago, de noche) y «tomo» (los grimorios, el libro de
hechizos del jugador y el engarce de runas: cuero y pergamino). Lo común está en tools/menus_comunes.py. Las casillas
son las constantes de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I -B tools/magic/menus.py
"""
import importlib.util
import math
from pathlib import Path

LIST = list(range(36))
EDIT_LIST = {40: 'mas', 44: 'volver'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'estudio': ('torre', 5, [], {10: 'emblema', 12: 'bola_fuego', 14: 'tomo', 16: 'piedra_runa', 22: 'varita', 40: 'cerrar'},
                []),
    'escuelas': ('torre', 5, LIST, EDIT_LIST, []),
    'escuela': ('torre', 5, [], {10: 'etiqueta', 11: 'paleta', 13: 'pergamino', 19: 'nota', 20: 'chispas', 22: 'cara_elfo',
                                 23: 'espada', 40: 'volver'}, [12]),
    'hechizos': ('torre', 5, LIST, EDIT_LIST, []),
    'hechizo': ('torre', 6, [], {0: 'etiqueta', 2: 'paleta', 3: 'emblema', 4: 'gema', 5: 'nivel', 6: 'pergamino',
                                 9: 'gota_mana', 10: 'corazon', 11: 'experiencia', 12: 'seta', 18: 'reloj',
                                 19: 'reintento', 20: 'cambiar', 21: 'eslabones', 22: 'escalera', 31: 'capas',
                                 49: 'volver'}, [1]),
    'componentes': ('torre', 6, list(range(45)), {49: 'mas', 53: 'volver'}, []),
    'runas': ('torre', 5, LIST, EDIT_LIST, []),
    'runa': ('torre', 5, [], {10: 'etiqueta', 12: 'pergamino', 13: 'cambiar', 14: 'engranaje', 40: 'volver'}, [11]),
    'catalizadores': ('torre', 5, LIST, EDIT_LIST, []),
    'catalizador': ('torre', 5, [], {10: 'etiqueta', 12: 'pergamino', 13: 'espada', 14: 'gota_mana', 15: 'telescopio',
                                     22: 'cofre', 40: 'volver'}, [11]),
    'grimorios': ('tomo', 5, LIST, EDIT_LIST, []),
    'grimorio': ('tomo', 6, list(range(18, 45)), {10: 'etiqueta', 12: 'pergamino', 13: 'emblema', 14: 'nivel', 48: 'cofre',
                                                  49: 'mas', 53: 'volver'}, [11]),
    'libro': ('tomo', 6, list(range(45)), {49: 'cerrar'}, []),
    'engarce': ('tomo', 3, [], {22: 'mas', 26: 'volver'}, [10, 11, 12]),
}
# Los títulos van en dorado: sobre el gris de un cofre no se leen.
DARK_TITLE = set(MENUS)

SPRITES = {
    'emblema': ['....ppppp....', '..pp..y..pp..', '.p...yyy...p.', '.p..yyyyy..p.', 'p.yyywwwyyy.p', 'p..yywpwyy..p',
                'p.yyywwwyyy.p', '.p..yyyyy..p.', '.p...yyy...p.', '..pp..y..pp..', '....ppppp....'],
    'bola_fuego': ['..........oo.', '.....rr..oor.', '...rrooroor..', '..roooyooor..', '.rooyyyyoor..', '.royywwyyor..',
                   '.royywwyyor..', '.rooyyyyoor..', '..rooyyoor...', '...rroorr....', '.....rr......'],
    'tomo': ['.PPPPPPPPPP..', 'PppppppppppY.', 'PpyppppppypY.', 'PpppyyyyppwY.'.replace('wY', 'pY'), 'PppyyppyyppY.', 'PppyptppyppY.',
             'PppyyppyyppY.', 'PpppyyyypppY.', 'PpyppppppypY.', 'PppppppppppY.', '.PcccccccccC.', '..PPPPPPPPP..'],
    'piedra_runa': ['...gggggg...', '..gggggggG..', '.gggtggggGG.', '.ggttggtgGG.', '.gggtgttgGG.', '.gggtttggGG.', '.ggttggggGG.',
                    '.gtgtggggGG.', '.gggtggggGG.', '.ggggggggGG.', '.GGGGGGGGGG.'],
    'varita': ['.......p.w...', '......ppp..p.', '.....pptpp...', '......ppp.w..', '......yp.....', '.....bY......', '....bB.......',
               '...bB........', '..bB.........', '.yB..........', 'yY...........'],
    'chispas': ['.....y.......', '.....y....p..', '....yyy..ppp.', '..yyywyyy.p..', '....yyy......', '.t...y.......', 'ttt..y...t...',
                '.t......ttt..', '...p.....t...', '..ppp........', '...p.........'],
    'cara_elfo': ['...yyyyyy....', '..yyyyyyyY...', '..ycccccyY...', 'c.cccccccc.c.', 'ccckncnkccCc.'.replace('ckncnkcc', 'cnkccnkc'),
                  '.cccccccccC..', '..cccBccc....', '..ccrrrcC....', '...cccCC.....', '..nnnnnnn....', '.nnnnnnnnN...'],
    'gota_mana': ['.....t.....', '.....t.....', '....ttt....', '....ttt....', '...twttt...', '..twttttT..', '..twttttT..', '.ttttttttT.',
                  '.tttttttTT.', '..ttttTTT..', '...TTTTT...'],
    # La torre.
    'mago': ['.....P....', '....PP....', '....Ppp...', '...Pppp...', '..PyyyyP..', '.PPPPPPPP.', '...ckck...', '...cwwc...',
             '..Pwwwwp..', '..PpwwppP.', '.cPpppppPc', '..PppppP..', '..PppppP..', '..PPPPPP..'],
    'caldero': ['..n..n...', '.nnn.nn..', '..nnnnnn.', 'dddddddddd', 'dkkkkkkkkd'.replace('k', 'n'), '.dgdddddk.', '.ddddddk..', '.ddddddk..',
                '..dddkk...', '..d...d...'],
    'pocion_roja': ['.bb.', '.cc.', '.cc.', 'crrc', 'rwrr', 'rrrR', '.RR.'],
    'pocion_azul': ['.bb.', '.cc.', 'cttc', 'twtt', 'tttT', 'tttT', '.TT.'],
    'pocion_verde': ['.b.', '.c.', '.c.', 'nwn', 'nnN', 'nnN', 'nNN'],
    'librillos': ['rr.tt..', 'rrpttnn', 'ryptynn', 'rrpttny', 'rrpttnn', 'RRPTTNN'],
    'bola': ['..pppp..', '.pwpppp.', 'pwptpppP', 'ppttpppP', 'pppttpPP', '.ppppPP.', '..PPPP..', '.yYyyYy.', 'yyyyyyyy'],
    'velita': ['.o.', '.y.', 'www', 'wwg', 'wwg', 'wwg'],
    'buho': ['b......b', 'bbbbbbbb', 'byybbyyb', 'bykbbkyb', 'bbbyybbb', 'BbcbcbbB', 'BbbcbcbB', 'BBbbbbBB', '.BBBBBB.', '..y..y..'],
    'cristal': ['...t....', '..ttt...', '..twt.p.', '..twt.pp', 'p.ttt.pP', 'pptttTpP', 'pPttTTPP'],
    'estrellita': ['..y..', '.yyy.', 'yywyy', '.yyy.', '..y..'],
    'lunita': ['..yyy', '.yyY.', 'yyY..', 'yyY..', '.yyYy', '..yyy'],
    'menhir': ['..gggg..', '.gggggG.', '.ggtggG.', 'ggttgtGG', 'gggttgGG', 'ggttggGG', 'gtgtggGG', 'gggtggGG', 'gggggGGG', 'GGGGGGGG'],
    'baculo': ['.ppp.', 'pwppP', 'ppppP', '.pPP.', 'y.b.y', '.yby.', '..b..', '..b..', '..b..', '..B..', '..b..', '..b..', '..B..', '..b..', '..b..',
               '..B..'],
    'baculo_brasa': ['..o..', '.oyo.', 'oywyo', '.oyo.', 'g.b.g', '.gbg.', '..b..', '..b..', '..b..', '..B..', '..b..', '..b..', '..B..', '..b..', '..b..',
                     '..B..'],
    'varitilla': ['t......', '.bb....', '...bb..', '.....yy'],
    # El tomo.
    'pluma_tinta': ['......ww', '.....wwg', '....wwg.', '...wwg..', '..wwg...', '..wg....', 'ddkdd...', 'dtttd...', 'ddddd...'],
    'lacre': ['.rrr.', 'rrRrr', 'rRrRr', 'rrRrr', '.rrr.'],
    'marcapaginas': ['rrr', 'rrr', 'rrr', 'rrr', 'rrr', 'r.r'],
    'tomo_verde': ['NNNNNNN', 'NnnnnnY', 'NnynynY', 'NnnnnnY', 'NcccccC', 'NNNNNNN'],
    'tomo_rojo': ['RRRRRRRR', 'RrrrrrrY', 'RryrryrY', 'RrrrrrrY', 'RccccccC', 'RRRRRRRR'],
}

SHELF = {
    'escuelas': (('librillos', 13), ('bola', 28), ('pocion_roja', 42), ('velita', 53), ('librillos', 66), ('buho', 107),
                 ('cristal', 123), ('librillos', 140)),
    'hechizos': (('caldero', 14), ('pocion_verde', 28), ('pocion_roja', 37), ('librillos', 50), ('velita', 65), ('librillos', 107),
                 ('pocion_azul', 120), ('caldero', 138)),
    'componentes': (('cristal', 13), ('caldero', 29), ('pocion_azul', 43), ('librillos', 56), ('velita', 69), ('pocion_roja', 108),
                    ('bola', 121), ('librillos', 136), ('velita', 151)),
    'runas': (('menhir', 13), ('cristal', 29), ('menhir', 45), ('velita', 58), ('pocion_azul', 68), ('menhir', 107), ('cristal', 123),
              ('menhir', 140)),
    'catalizadores': (('varitilla', 13), ('cristal', 28), ('velita', 41), ('varitilla', 53), ('pocion_azul', 67), ('cristal', 108),
                      ('varitilla', 124), ('buho', 141)),
    'grimorios': (('tomo_rojo', 14), ('tomo_verde', 28), ('velita', 40), ('pluma_tinta', 53), ('lacre', 67), ('tomo_verde', 107),
                  ('tomo_rojo', 122), ('velita', 137)),
    'grimorio': (('tomo_rojo', 14), ('velita', 28), ('pluma_tinta', 42), ('tomo_verde', 57), ('lacre', 70), ('tomo_verde', 108),
                 ('velita', 122), ('tomo_rojo', 137), ('lacre', 151)),
    'libro': (('tomo_rojo', 14), ('velita', 28), ('tomo_verde', 42), ('pluma_tinta', 57), ('lacre', 71), ('lacre', 108), ('tomo_verde', 121),
              ('velita', 134), ('tomo_rojo', 148), ('pluma_tinta', 163)),
}
STRIP = {
    'torre': (('estrellita', 84), ('lunita', 97), ('cristal', 111), ('estrellita', 126), ('lunita', 139), ('cristal', 155)),
    'tomo': (('tomo_rojo', 86), ('lacre', 100), ('tomo_verde', 113), ('lacre', 126), ('tomo_rojo', 140), ('lacre', 155)),
}


def families(kit, Base):
    ink, white, mix, width = kit.ink, kit.white, kit.mix, kit.width

    def glow(d, cx, cy, radii, tones):
        for r, tone in zip(radii, tones):
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=tone)

    def star(d, x, y, tone=(250, 240, 200)):
        d.point([(x, y), (x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], fill=tone)

    class Torre(Base):
        name = 'torre'
        base, light, dark, edge = (92, 84, 128), (136, 126, 178), (58, 50, 88), (22, 16, 36)
        slot_fill, slot_shadow, slot_light = (44, 36, 70), (26, 20, 46), (124, 112, 168)
        plate, plate_edge = (224, 216, 240), (22, 16, 36)
        tile_face = (36, 28, 58)
        mark = (250, 208, 96)
        ground, shadow = (120, 78, 52), (62, 38, 34)

        def material(self, d, x0, y0, x1, y1):
            """Piedra violeta con vetas y estrellas incrustadas."""
            d.rectangle([x0, y0, x1, y1], fill=self.dark)
            tones = ((92, 84, 128), (84, 76, 120), (100, 92, 138))
            for r, y in enumerate(range(y0, y1 + 1, 10)):
                for c, x in enumerate(range(x0 - (11 if r % 2 else 0), x1 + 1, 22)):
                    a, b = max(x, x0), min(x + 20, x1)
                    if a <= b:
                        k = r * 5 + c * 3
                        d.rectangle([a, y, b, min(y + 8, y1)], fill=tones[k % 3])
                        d.line([(a, y), (b, y)], fill=mix(tones[k % 3], white, 0.16))
                        if k % 8 == 0 and b - a > 12 and y + 6 <= y1:
                            star(d, a + 9, y + 4, (190, 160, 236))

        def night(self, d, y0, y1):
            for y in range(y0, y1 + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((26, 20, 58), (112, 72, 150), (y - y0) / max(1, y1 - y0)))
            for k in range((y1 - y0) // 2 + 14):
                x, y = 6 + (k * k * 37 + k * 53) % (width - 13), y0 + 2 + (k * k * 11 + k * 29) % max(1, y1 - y0 - 4)
                if k % 6 == 0:
                    star(d, x, y)
                else:
                    d.point((x, y), fill=((230, 220, 250), (180, 160, 220))[k % 2])

        def wall(self, d, y0, y1):
            self.night(d, y0, y1)

        def floor(self, d, y, bottom):
            d.rectangle([4, y, width - 5, bottom], fill=(90, 80, 122))
            d.line([(4, y), (width - 5, y)], fill=(156, 144, 200))
            for x in range(14, width - 6, 20):
                d.line([(x, y + 1), (x - 3, bottom)], fill=(62, 52, 92))

        def moon(self, d, x, y, r):
            d.ellipse([x - r - 3, y - r - 3, x + r + 3, y + r + 3], fill=(84, 66, 124))
            d.ellipse([x - r, y - r, x + r, y + r], fill=(250, 240, 200))
            for dx, dy, q in ((-r // 3, -r // 4, 2), (r // 3, r // 3, 1)):
                d.ellipse([x + dx - q, y + dy - q, x + dx + q, y + dy + q], fill=(224, 206, 156))

        def hills(self, d, y, bottom):
            for x, r, tone in ((18, 26, (58, 44, 92)), (84, 34, (50, 38, 82)), (150, 28, (58, 44, 92))):
                d.pieslice([x - r * 2, y, x + r * 2, y + r * 2], 180, 360, fill=tone)
            d.rectangle([4, bottom - 1, width - 5, bottom], fill=(50, 38, 82))

        def scene_estudio(self, d, bottom):
            """El estudio de la torre: el ventanal, la estantería, el caldero y el mago."""
            d.rectangle([4, 16, width - 5, bottom], fill=(70, 60, 104))
            for y in range(18, bottom - 14, 9):
                for x in range(4 + (y // 9 % 2) * 9, width - 5, 18):
                    d.line([(x, y), (min(x + 15, width - 6), y)], fill=(82, 72, 118))
            # El ventanal.
            d.rectangle([58, 18, 118, 88], fill=(150, 116, 70), outline=ink)
            d.rectangle([61, 21, 115, 85], fill=(26, 20, 58), outline=ink)
            for y in range(22, 85):
                d.line([(62, y), (114, y)], fill=mix((26, 20, 58), (150, 92, 160), (y - 22) / 63))
            for k in range(20):
                d.point((64 + (k * 23) % 49, 24 + (k * 17) % 42), fill=(240, 232, 250))
            self.moon(d, 103, 32, 6)
            for x in range(62, 115):
                d.line([(x, 78 - round(5 * math.sin((x - 62) / 12))), (x, 84)], fill=(50, 38, 82))
            d.line([(88, 21), (88, 85)], fill=(150, 116, 70), width=2)
            d.line([(61, 66), (115, 66)], fill=(150, 116, 70), width=2)
            # Las estanterías.
            for x0 in (6, 128):
                for y in (62, 78):
                    d.rectangle([x0, y, x0 + 41, y + 2], fill=(150, 98, 60), outline=ink)
                for k, name in enumerate(('librillos', 'pocion_roja', 'librillos') if x0 == 6 else ('pocion_azul', 'librillos', 'pocion_verde')):
                    self.put(d, name, x0 + (7, 21, 34)[k], 61)
                for k, name in enumerate(('bola', 'librillos', 'pocion_azul') if x0 == 6 else ('librillos', 'cristal', 'velita')):
                    self.put(d, name, x0 + (7, 22, 36)[k], 77)
            self.floor(d, bottom - 11, bottom)
            for name, x in (('mago', 58), ('caldero', 38), ('librillos', 18), ('caldero', 116), ('buho', 136), ('cristal', 156)):
                self.put(d, name, x, bottom - 5)
            for x, y in ((30, 82), (124, 88), (112, 84)):
                star(d, x, y, (112, 208, 100))

        def scene_escuela(self, d, bottom):
            """Las tres escuelas —fuego, hielo y vacío— girando sobre el altar."""
            self.night(d, 16, bottom)
            cx, cy = 139, 50
            for r in (28, 21):
                d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(150, 112, 208))
            for k in range(12):
                a = k * math.pi / 6
                d.line([(cx + 23 * math.cos(a), cy + 23 * math.sin(a)), (cx + 26 * math.cos(a), cy + 26 * math.sin(a))], fill=(216, 186, 250))
            pts = [(cx + 21 * math.cos(a), cy + 21 * math.sin(a)) for a in (-math.pi / 2, math.pi / 6, 5 * math.pi / 6)]
            d.polygon(pts, outline=(250, 208, 96))
            glow(d, cx, cy, (9, 6, 3), ((112, 72, 168), (182, 118, 240), (250, 240, 252)))
            for (x, y), tones in zip(pts, (((142, 34, 42), (244, 142, 50), (255, 236, 160)), ((38, 90, 148), (100, 200, 236), (240, 252, 255)),
                                           ((36, 20, 60), (106, 60, 168), (222, 190, 255)))):
                glow(d, round(x), round(y), (8, 6, 3), (ink, tones[0], tones[1]))
                d.rectangle([round(x) - 1, round(y) - 2, round(x), round(y) - 1], fill=tones[2])
            self.floor(d, bottom - 11, bottom)
            d.polygon([(118, bottom - 5), (124, 86), (154, 86), (160, bottom - 5)], fill=(120, 110, 158), outline=ink)
            d.rectangle([120, 83, 158, 88], fill=(156, 144, 200), outline=ink)
            for name, x in (('mago', 16), ('librillos', 34), ('velita', 47), ('cristal', 60), ('librillos', 108)):
                self.put(d, name, x, bottom - 5)
            for k in range(7):
                star(d, 18 + k * 13, 76 + (k * 5) % 9, ((250, 208, 96), (182, 118, 240), (100, 220, 228))[k % 3])

        def scene_hechizo(self, d, bottom):
            """El lanzamiento: del bastón del mago a la diana, componente a componente."""
            self.night(d, 16, bottom)
            self.moon(d, 153, 32, 9)
            self.hills(d, 82, bottom)
            self.floor(d, bottom - 12, bottom)
            for y in (99, 100, 101):
                d.line([(40, y), (126, y)], fill=((120, 72, 170), (222, 190, 255), (120, 72, 170))[y - 99])
            for k in range(44):
                x = 40 + k * 2
                y = 100 + round(5 * math.sin(k * 0.75))
                d.point([(x, y), (x + 1, y)], fill=(250, 208, 96) if k % 3 else white)
            glow(d, 124, 100, (11, 8, 5, 2), ((142, 34, 42), (244, 142, 50), (250, 208, 96), (255, 250, 230)))
            for a in range(8):
                r = 14 + a % 2 * 3
                d.line([(124 + 11 * math.cos(a * 0.785), 100 + 11 * math.sin(a * 0.785)), (124 + r * math.cos(a * 0.785), 100 + r * math.sin(a * 0.785))],
                       fill=(250, 208, 96))
            self.put(d, 'mago', 22, bottom - 6)
            self.put(d, 'baculo', 35, bottom - 5)
            d.ellipse([146, 90, 166, 110], fill=(244, 244, 240), outline=ink)
            d.ellipse([149, 93, 163, 107], fill=(222, 68, 60))
            d.ellipse([152, 96, 160, 104], fill=(244, 244, 240))
            d.ellipse([155, 99, 157, 101], fill=(222, 68, 60))
            d.rectangle([154, 110, 158, bottom - 5], fill=(156, 102, 58), outline=ink)
            for name, x in (('cristal', 54), ('librillos', 70), ('cristal', 106), ('velita', 130)):
                self.put(d, name, x, bottom - 4)
            for x, y, name in ((112, 62, 'estrellita'), (130, 48, 'estrellita'), (112, 40, 'estrellita')):
                kit.icons[name](d, x, y)

        def scene_runa(self, d, bottom):
            """El círculo de piedras, despierto."""
            self.night(d, 16, bottom)
            self.moon(d, 146, 32, 9)
            self.hills(d, 68, bottom)
            d.rectangle([4, 88, width - 5, bottom], fill=(56, 92, 80))
            d.line([(4, 88), (width - 5, 88)], fill=(98, 146, 110))
            for x in range(6, width - 6, 5):
                d.line([(x, 90 + x * 7 % 13), (x, 92 + x * 7 % 13)], fill=(76, 120, 96))
            for r, tone in ((40, (72, 104, 118)), (32, (80, 128, 146)), (24, (92, 160, 180))):
                d.ellipse([88 - r * 2, 92 - r // 4, 88 + r * 2, 92 + r // 4], outline=tone)
            for x, top, base in ((18, 60, 92), (46, 56, 86), (122, 56, 86), (152, 58, 92)):
                d.polygon([(x - 8, base), (x - 7, top + 4), (x - 3, top), (x + 5, top + 1), (x + 8, top + 6), (x + 8, base)], fill=(150, 152, 172), outline=ink)
                d.line([(x + 6, top + 7), (x + 6, base - 1)], fill=(104, 106, 128), width=2)
                for dx, dy in ((0, 0), (0, 1), (0, 2), (0, 3), (0, 4), (0, 5), (0, 6), (0, 7), (0, 8), (-1, 1), (-2, 2), (1, 3), (2, 4), (-1, 6), (-2, 7), (1, 8)):
                    d.rectangle([x - 1 + dx, top + 10 + dy * 2 - dy // 3 * 2, x - 1 + dx, top + 11 + dy * 2 - dy // 3 * 2], fill=(140, 246, 250))
            for x, y in ((32, 66), (66, 62), (88, 58), (104, 66), (138, 68), (88, 72)):
                star(d, x, y, (140, 246, 250))
            for name, x in (('cristal', 24), ('mago', 56), ('cristal', 118), ('velita', 140), ('velita', 158)):
                self.put(d, name, x, bottom - 4)

        def scene_catalizador(self, d, bottom):
            """La mesa del artesano, con los báculos en su soporte."""
            d.rectangle([4, 16, width - 5, bottom], fill=(70, 60, 104))
            for y in range(18, bottom - 14, 9):
                for x in range(4 + (y // 9 % 2) * 9, width - 5, 18):
                    d.line([(x, y), (min(x + 15, width - 6), y)], fill=(82, 72, 118))
            for x0, x1 in ((6, 74), (102, 169)):
                d.rectangle([x0, 80, x1, 83], fill=(150, 98, 60), outline=ink)
                d.line([(x0 + 1, 81), (x1 - 1, 81)], fill=(196, 138, 86))
            for k, x in enumerate((14, 30, 46, 62, 112, 128, 144, 160)):
                tone = ((244, 142, 50), (182, 118, 240), (100, 220, 228), (112, 208, 100))[k % 4]
                glow(d, x, 62, (7, 5), (mix((70, 60, 104), tone, 0.3), mix((70, 60, 104), tone, 0.55)))
                self.put(d, 'baculo' if k % 2 else 'baculo_brasa', x, 79)
            d.rectangle([140, 17, 168, 45], fill=(150, 116, 70), outline=ink)
            d.rectangle([143, 20, 165, 42], fill=(26, 20, 58), outline=ink)
            for k in range(8):
                d.point((145 + (k * 13) % 19, 22 + (k * 7) % 18), fill=(240, 232, 250))
            kit.icons['lunita'](d, 157, 30)
            self.floor(d, bottom - 11, bottom)
            for name, x in (('mago', 18), ('varitilla', 36), ('cristal', 52), ('caldero', 116), ('varitilla', 134), ('buho', 154)):
                self.put(d, name, x, bottom - 5)

        def frame_border(self, d, h):
            """Marco violeta con filo de oro y lunas en las esquinas."""
            kit.box(d, h, (62, 50, 96), (118, 100, 164), (36, 26, 60))
            for k in range(14, width - 12, 9):
                for y in (1, h - 3):
                    d.point([(k, y), (k + 1, y), (k, y + 1), (k + 1, y + 1)], fill=(214, 168, 84))
            for k in range(14, h - 12, 9):
                for x in (1, width - 3):
                    d.point([(x, k), (x + 1, k), (x, k + 1), (x + 1, k + 1)], fill=(214, 168, 84))
            kit.corners(d, h, 10, (250, 216, 122), (176, 122, 52))

    class Tomo(Base):
        name = 'tomo'
        base, light, dark, edge = (124, 62, 58), (170, 96, 82), (82, 36, 40), (36, 16, 20)
        slot_fill, slot_shadow, slot_light = (222, 200, 156), (160, 128, 88), (250, 236, 202)
        plate, plate_edge = (240, 226, 190), (36, 16, 20)
        tile_face = (62, 30, 36)
        mark = (250, 208, 96)
        ground, shadow = (108, 68, 44), (60, 34, 28)

        def material(self, d, x0, y0, x1, y1):
            """Cuero repujado."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for y in range(y0, y1 + 1, 4):
                for x in range(x0 + (y // 4 * 5) % 9, x1 + 1, 9):
                    d.point((x, y), fill=(140, 76, 68))
                    if x + 3 <= x1 and y + 2 <= y1:
                        d.point((x + 3, y + 2), fill=(106, 50, 50))

        def wall(self, d, y0, y1):
            d.rectangle([4, y0, width - 5, y1], fill=(74, 42, 44))
            for x in range(16, width - 6, 26):
                d.rectangle([x, y0, x + 2, y1], fill=(96, 58, 50))

        def page(self, d, x0, y0, x1, y1):
            d.rectangle([x0, y0, x1, y1], fill=(240, 226, 190), outline=(160, 128, 88))
            for k in range(4):
                d.line([(x0 + 1 + k, y1 - 1 - k // 2), (x1 - 1 - k, y1 - 1 - k // 2)], fill=(224, 206, 164))

        def scene_grimorio(self, d, bottom):
            """Arriba, el grimorio abierto; abajo, la balda."""
            d.rectangle([4, 16, width - 5, 52], fill=(74, 42, 44))
            self.page(d, 6, 17, 87, 52)
            self.page(d, 89, 17, width - 7, 52)
            d.line([(88, 17), (88, 52)], fill=(120, 84, 56))
            for y in range(21, 33, 3):
                d.line([(12, y), (76 - y % 4 * 5, y)], fill=(176, 146, 104))
            for y in range(21, 52, 3):
                if y < 33:
                    d.line([(96, y), (118 - y % 4 * 3, y)], fill=(176, 146, 104))
            cx, cy = 144, 34
            for r in (15, 11):
                d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(150, 60, 70))
            pts = [(cx + 11 * math.sin(k * 4 * math.pi / 5), cy - 11 * math.cos(k * 4 * math.pi / 5)) for k in range(5)]
            d.line(pts + pts[:1], fill=(150, 60, 70))
            d.rectangle([20, 17, 22, 26], fill=(222, 68, 60))
            last = 17 + 5 * 18
            self.wall(d, last, last + 17)
            d.rectangle([4, last + 14, width - 5, last + 17], fill=self.ground)
            d.line([(4, last + 14), (width - 5, last + 14)], fill=mix(self.ground, white, 0.3))
            for name, x in SHELF['grimorio']:
                self.put(d, name, x, last + 14)

        def scene_engarce(self, d, bottom):
            """La página de las runas: tres engarces unidos al hechizo."""
            d.rectangle([4, 16, width - 5, bottom], fill=(74, 42, 44))
            self.page(d, 6, 17, width - 7, bottom - 1)
            red = (150, 60, 70)
            cx, cy = 118, 42
            for r in (22, 18):
                d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=red)
            for k in range(16):
                a = k * math.pi / 8
                d.line([(cx + 18 * math.cos(a), cy + 18 * math.sin(a)), (cx + 21 * math.cos(a), cy + 21 * math.sin(a))], fill=red)
            for q in (0, 1):
                pts = [(cx + 17 * math.sin(k * 2 * math.pi / 3 + q * math.pi), cy - 17 * math.cos(k * 2 * math.pi / 3 + q * math.pi)) for k in range(3)]
                d.polygon(pts, outline=red)
            kit.icons['bola_fuego'](d, cx, cy)
            for k, x in enumerate((34, 52, 70)):
                d.line([(x, 30), (x, 24 - k * 2), (cx - 12 + k * 3, 24 - k * 2)], fill=(202, 150, 60))
            for y in (57, 60, 63):
                d.line([(12, y), (62 - y % 4 * 6, y)], fill=(176, 146, 104))
            for x, y in ((148, 24), (160, 34), (152, 44)):
                star(d, x, y, red)
            d.rectangle([14, 17, 17, 30], fill=(222, 68, 60))
            d.point([(15, 30), (16, 30)], fill=(240, 226, 190))

        def frame_border(self, d, h):
            """Cuero cosido con cantoneras de latón."""
            kit.box(d, h, (96, 44, 46), (150, 80, 70), (58, 24, 28))
            for k in range(14, width - 14, 6):
                for y in (1, h - 3):
                    d.line([(k, y + 1), (k + 2, y + 1)], fill=(222, 186, 120))
            for k in range(14, h - 14, 6):
                for x in (1, width - 3):
                    d.line([(x + 1, k), (x + 1, k + 2)], fill=(222, 186, 120))
            kit.corners(d, h, 12, (250, 216, 122), (176, 122, 52))

    return Torre(), Tomo()


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)
    kit = comunes.Kit('magic', SPRITES, rim=(202, 156, 248))
    kit.write(MENUS, families(kit, kit.base(DARK_TITLE, STRIP, SHELF)), {}, {})


if __name__ == '__main__':
    main()
