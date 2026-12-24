"""Fondos dibujados de los menús de RPGRoll-Fishing, dentro del pack del jar (namespace rpgroll_fishing).

Dos familias: «muelle» (el Fishing Studio, las cañas, las carnadas y las regiones: el lago al atardecer) y «fondo» (las
especies, los tesoros, la basura y la enciclopedia: bajo el agua). Lo común está en tools/menus_comunes.py. Las casillas
son las constantes de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I -B tools/fishing/menus.py
"""
import importlib.util
import math
from pathlib import Path

LIST = list(range(36))
EDIT_LIST = {40: 'mas', 44: 'volver'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'estudio': ('muelle', 5, [], {10: 'pez_azul', 12: 'cana_pesca', 14: 'gusano', 16: 'cofre', 28: 'bota', 30: 'mapa', 40: 'cerrar'}, []),
    'especies': ('fondo', 5, LIST, EDIT_LIST, []),
    'especie': ('fondo', 6, [], {0: 'etiqueta', 2: 'cubo', 3: 'pergamino', 4: 'cambiar', 5: 'gema', 9: 'cubo_agua', 10: 'pino',
                                 11: 'ancla', 12: 'balanza', 13: 'regla', 14: 'moneda', 15: 'experiencia', 16: 'aleta',
                                 18: 'hojas', 19: 'nube', 20: 'reloj', 21: 'gusano', 23: 'nivel', 25: 'anzuelo', 27: 'destellos',
                                 28: 'gotas', 49: 'volver'}, [1, 22, 24]),
    'canas': ('muelle', 5, LIST, EDIT_LIST, []),
    'cana': ('muelle', 5, [], {10: 'etiqueta', 12: 'pergamino', 13: 'yunque', 14: 'cana_pesca', 15: 'carrete', 16: 'diana',
                               19: 'escudo', 20: 'trebol', 21: 'pez_azul', 22: 'cofre', 40: 'volver'}, [11]),
    'carnadas': ('muelle', 5, LIST, EDIT_LIST, []),
    'carnada': ('muelle', 5, [], {10: 'etiqueta', 12: 'pergamino', 13: 'gusano', 14: 'estrella', 15: 'corona', 22: 'cofre',
                                  40: 'volver'}, [11]),
    'tesoros': ('fondo', 5, LIST, EDIT_LIST, []),
    'tesoro': ('fondo', 5, [], {10: 'etiqueta', 12: 'pergamino', 13: 'gema', 15: 'balanza', 40: 'volver'}, [11, 14]),
    'basuras': ('fondo', 5, LIST, EDIT_LIST, []),
    'basura': ('fondo', 5, [], {10: 'etiqueta', 12: 'pergamino', 13: 'balanza', 40: 'volver'}, [11]),
    'regiones': ('muelle', 5, LIST, EDIT_LIST, []),
    'region': ('muelle', 5, [], {10: 'mapa', 11: 'banderin_rojo', 12: 'banderin_azul', 13: 'cubo_agua', 40: 'volver'}, []),
    'enciclopedia': ('fondo', 6, list(range(45)), {49: 'cerrar'}, []),
}
# Los títulos van en dorado: sobre el gris de un cofre no se leen.
DARK_TITLE = set(MENUS)
# Lo que cambia con el menú abierto: el menú pone <nombre>_on o <nombre>_off (FishingMenus.lamp).
LAMPS = {'legendario': 'corona', 'luna_llena': 'luna_llena'}

SPRITES = {
    'pez_azul': ['....tttt.....', '...tTTTTt....', '..tttttttt..t', '.twkttttttttT', 'tttttttttttT.', '.tCCttttttttT', '..cccccccc..T',
                 '...TcccT.....', '....TT.......'],
    'pez_naranja': ['...ooo....', '..oOOOo...'.replace('O', 'r'), '.okoowoo.o', 'ooooowoooo', '.oooowoo.o', '..rooor...'],
    'pez_rosa': ['..pp....', '.pkppp.p', 'pppppppp', '.PPPPP.P', '..PP....'],
    'pez_verde': ['...nn.....', '.nknnnn..n', 'nnynynnnnN', '.NNNNNN..N', '...NN.....'],
    'cana_pesca': ['..........bb.', '.........bBw.', '........bB.w.', '.......bB..w.', '......bB...w.', '.....bB....w.', '..ggbB.....w.',
                   '.gddB......w.', '.gdgg.....g..', '..gg.....g.g.', '.bB......g...', 'bB........gg.'],
    'gusano': ['.........pp..', '........pkpp.', '........pppp.', '.ppp....ppP..', 'ppPpp..ppP...', 'pP.PpppppP...', 'p...PpppP....',
               'p............', '.p...........'],
    'bota': ['..BBBBB......', '..BbbbB......', '..BbbbB......', '..BbbbB......', '..BbybB......', '..BbbbBBB....', '..BbybbbbBB..',
             '..BbbbbbbbbB.', '..BBBBBBBBBB.', '..kkkkk..kkk.'],
    'cubo_agua': ['...ggggg....', '..g.....g...', '.g.......g..', '.gtttttttg..', '.gtwttttTg..', '..gttttTg...', '..gddddGg...',
                  '..gddddGg...', '...gddGg....', '...ggggg....'],
    'aleta': ['......d......', '.....dd......', '....dgd......', '...dggd......', '..dgggd......', '..dgggd......', '.dggggd......',
              'dgggggd......', 'ttwtttttwttt.', '.ttttwttttttt', 'tttttttttwtt.'],
    'anzuelo': ['....gg...', '...g..g..', '....gg...', '.....g...', '.....g...', '.....g...', 'g....g...', 'gg...g...', 'gg...g...', '.g..Gg...',
                '..gGG....'],
    'destellos': ['.....y.......', '.....y....t..', '....yyy..ttt.', '..yyywyyy.t..', '....yyy......', '.o...y.......', 'ooo..y...y...',
                  '.o......yyy..', '...t.....y...', '..ttt........', '...t.........'],
    'carrete': ['...ddddd...', '..dgggggd..', '.dgrrrrrgd.', '.dgrwrrrgd.', '.dgrrkrrgddd', '.dgrrrrrgd.d', '.dgrrrrrgdbb', '..dgggggd..',
                '...ddddd...', '....dd.....', '..dddddd...'],
    'trebol': ['...nn.nn...', '..nnnnnnn..', '..nwnnnnn..', '...nnnnn...', '.nn.nnn.nn.', 'nnnnnnnnnnn', 'nwnnnNnnnnn', '.nnn.N.nnn.', '..n..N..n..',
               '....NN.....', '...NN......'],
    'banderin_rojo': ['..b.........', '..brrrr.....', '..brrrrrrr..', '..brrrrrrrr.', '..brrrrrr...', '..bRRR......', '..b.........',
                      '..b.........', '..b.........', '.nbnn.......', 'nnbnnnn.....'],
    'banderin_azul': ['.........b..', '.....ttttb..', '..tttttttb..', '.ttttttttb..', '...ttttttb..', '......TTTb..', '.........b..',
                      '.........b..', '.........b..', '.......nnbn.', '.....nnnnbnn'],
    'luna_llena': ['...ccccc...', '..cwwwwcc..', '.cwwwwwwcc.', 'cwwCwwwwwcc', 'cwwwwwCwwcc', 'cwwwwCCCwcc', 'cwCwwwCwwcc', 'cwwwwwwwwcC',
                   '.cwwCwwwcC.', '..ccccccC..', '...CCCCC...'],
    # El muelle.
    'pescador': ['...yyyy.....', '..yyyyyy....', '.YYYYYYYY...', '...cckc.....', '...cccc.....', '..rrrr......', '.rrrrrrcc...', '.rrRrrr.....',
                 '.rrrrr......', '.TTTTTTT....', '..TTTTTTT...', '.......TT...', '.......bb...'],
    'cesta': ['..bbbb..', '.b....b.', 'b..tt..b', 'bytyoyyb', 'ByByByyB', 'yByByByB', '.ByByBy.'],
    'nenufar': ['...pp...', '..pwpp..', 'nnnppnnn', '.NNNNNN.'],
    'juncos': ['b..b...', 'b..b.b.', 'b..b.b.', 'n..n.b.', 'n.nn.n.', 'nnnnnn.', '.nnnnn.'],
    'rana': ['.n..n.', 'nknnkn', 'nnnnnn', '.nccn.', 'nn..nn'],
    'tarro': ['.gggg.', 'gwttwg', 'gtpttg', 'gttptg', 'gtpptg', '.gggg.'],
    'corcho': ['..b..', '..b..', '.rrr.', 'rrwrr', 'wwwww', '.www.', '..b..'],
    'red_mano': ['.....bb', '....bb.', 'ggggb..', 'gw.wg..', 'g.w.g..', 'gw.wg..', '.g.g...', '..g....'],
    'mosca_pesca': ['.oo...', 'oroo..', 'ryrogg', '.oo..g', '....gg'],
    'cana_apoyada': ['.....b', '.....b', '....bw', '....bw', '...b.w', '...b.w', '..b..w', '..b..w', '.gb..r', '.bg...', '.b....', 'bb....'],
    # El fondo.
    'coral_rojo': ['r..r...r', 'r.rr.r.r', 'rrr..rrr', '.rr.rr..', '..rrr.r.', 'r..rrrr.', 'rrrrr...', '..RRR...', '..RR....'],
    'coral_rosa': ['.pp..pp.', 'pwppppwp', 'pppPpppp', '.pPppPp.', '..pPPp..', '...PP...', '...PP...'],
    'alga': ['..n...', '.nn..n', '.n..nn', '.nn.n.', '..nnn.', '..nn..', '.nn...', '.nnn..', '..nn..', '.NNN..'],
    'medusa': ['..ppp..', '.pwppp.', 'pwppppp', 'PPPPPPP', 'p.p.p.p', '.p.p.p.', 'p.p.p..', '..p.p..', '.p.....'],
    'pulpo': ['...rrrr...', '..rwrrrr..', '..rrrrrr..', '..kwrrkw..'.replace('kwrrkw', 'rkwkwr'), '..rrrrrr..', '.rrrrrrrr.', 'rr.rr.r.rr', 'r.rr..rr.r',
              '.rR....Rr.'],
    'concha': ['..ccc..', '.cpcpc.', 'cpcpcpc', 'cpcpcpc', '.ccccc.', '..CCC..'],
    'estrella_mar': ['...o...', '..ooo..', 'ooowooo', '.ooooo.', '.oo.oo.', 'oo...oo'],
    'cangrejo': ['r......r', 'rr.kk.rr', '.rrrrrr.', '..rwrr..', '.rRrrRr.', 'r.r..r.r'],
    'cofre_hundido': ['.bbbbbbbb.', 'bBBBBBBBBb', 'yyyyyyyyyy', 'bbbbyybbbb', 'bBBByyBBBb', 'bBBBBBBBBb', 'yyyyyyyyyy', 'bbbbbbbbbb'],
    'cofre_abierto': ['bbbbbbbbbb', 'bBBBBBBBBb', 'bkkkkkkkkb', '.yywyyryy.', 'yyyyyywyyy', 'bbbbyybbbb', 'bBBByyBBBb', 'yyyyyyyyyy'],
    'lata_vieja': ['.gggg.', 'gGGGGg', 'grrrrg', 'grwwrG', 'grrrrG', 'gGGGGG', '.GGGG.'],
    'botella_rota': ['...n..', '...nn.', '...n..', '..nnn.', '.nwnnN', '.nwnnN', '.nnnnN', '.NNNN.'],
    'bota_hundida': ['.BBB...', '.BbB...', '.BbB...', '.BbbBB.', '.BbbbbB', '.kkkkkk'],
    'raspa': ['ww.....ww', '.wk.w.w.w', 'wwwwwwww.', '.w..w.w.w', '.......ww'],
    'neumatico': ['..dddd..', '.dkkkkd.', 'dkk..kkd', 'dk....kd', 'dk....kd', 'dkk..kkd', '.dkkkkd.', '..dddd..'],
    'anfora': ['..ooo..', '.o.o.o.', '..ooo..', '.ooooo.', 'oyoyoyo', 'ooooorr'.replace('rr', 'oo'), '.ooooo.', '..ooo..', '..rrr..'],
    'burbujas': ['..t..', '.t.t.', '..t..', 't....', '...tt', '...tt'],
}

SHELF = {
    'especies': (('coral_rojo', 14), ('pez_naranja', 28), ('alga', 41), ('concha', 54), ('pez_rosa', 68), ('medusa', 107), ('coral_rosa', 122),
                 ('estrella_mar', 137), ('alga', 149)),
    'canas': (('cana_apoyada', 13), ('carrete', 27), ('cana_apoyada', 41), ('cesta', 54), ('cana_apoyada', 68), ('cana_apoyada', 108),
              ('corcho', 121), ('cana_apoyada', 133), ('red_mano', 146)),
    'carnadas': (('tarro', 13), ('mosca_pesca', 26), ('tarro', 39), ('corcho', 51), ('mosca_pesca', 63), ('tarro', 107), ('corcho', 120),
                 ('mosca_pesca', 132), ('tarro', 145)),
    'tesoros': (('cofre_hundido', 15), ('anfora', 31), ('coral_rosa', 45), ('cofre_abierto', 61), ('anfora', 108), ('cofre_hundido', 123),
                ('estrella_mar', 140)),
    'basuras': (('bota_hundida', 13), ('lata_vieja', 27), ('raspa', 41), ('botella_rota', 55), ('neumatico', 68), ('lata_vieja', 107),
                ('bota_hundida', 120), ('neumatico', 135), ('botella_rota', 149)),
    'regiones': (('juncos', 13), ('nenufar', 27), ('banderin_rojo', 43), ('rana', 56), ('nenufar', 69), ('nenufar', 108), ('banderin_azul', 122),
                 ('juncos', 137), ('rana', 150)),
    'enciclopedia': (('coral_rojo', 14), ('pez_naranja', 28), ('concha', 42), ('alga', 54), ('medusa', 67), ('coral_rosa', 108), ('pez_rosa', 122),
                     ('estrella_mar', 135), ('pez_verde', 149), ('cangrejo', 163)),
}
STRIP = {
    'muelle': (('corcho', 85), ('nenufar', 98), ('juncos', 112), ('rana', 125), ('corcho', 137), ('nenufar', 153)),
    'fondo': (('concha', 85), ('pez_rosa', 98), ('estrella_mar', 112), ('cangrejo', 126), ('pez_naranja', 140), ('concha', 155)),
}


def families(kit, Base):
    ink, white, mix, width = kit.ink, kit.white, kit.mix, kit.width

    def sky(d, y0, y1, top, low):
        for y in range(y0, y1 + 1):
            d.line([(4, y), (width - 5, y)], fill=mix(top, low, (y - y0) / max(1, y1 - y0)))

    class Muelle(Base):
        name = 'muelle'
        base, light, dark, edge = (150, 106, 70), (194, 148, 100), (104, 68, 46), (40, 24, 20)
        slot_fill, slot_shadow, slot_light = (74, 48, 38), (46, 28, 24), (196, 152, 106)
        plate, plate_edge = (240, 226, 192), (40, 24, 20)
        tile_face = (28, 62, 80)
        mark = (100, 210, 222)
        ground, shadow = (124, 82, 54), (62, 38, 30)

        def material(self, d, x0, y0, x1, y1):
            """Tablones del muelle, con sus clavos."""
            tones = ((150, 106, 70), (142, 98, 64), (158, 114, 76))
            for r, y in enumerate(range(y0, y1 + 1, 9)):
                end = min(y + 8, y1)
                d.rectangle([x0, y, x1, end], fill=tones[r % 3])
                d.line([(x0, y), (x1, y)], fill=mix(tones[r % 3], white, 0.2))
                if end == y + 8:
                    d.line([(x0, end), (x1, end)], fill=self.dark)
                for x in range(x0 + 18 + (r * 31) % 40, x1, 58):
                    d.line([(x, y), (x, end)], fill=self.dark)
                    if end >= y + 4:
                        d.point([(x - 2, y + 4), (x + 2, y + 4)], fill=(70, 50, 44))
                for x in range(x0 + 6 + (r * 17) % 23, x1 - 8, 37):
                    if end >= y + 5:
                        d.line([(x, y + 5), (x + 6, y + 5)], fill=mix(tones[r % 3], self.dark, 0.4))

        def water(self, d, y0, y1):
            for y in range(y0, y1 + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((92, 172, 188), (30, 88, 118), (y - y0) / max(1, y1 - y0)))
            for k, y in enumerate(range(y0 + 2, y1, 4)):
                for x in range(8 + (k * 13) % 21, width - 14, 25):
                    d.line([(x, y), (x + 4 + k % 3, y)], fill=(150, 216, 218) if k % 2 else (236, 196, 150))

        def wall(self, d, y0, y1):
            self.water(d, y0, y1)

        def shore(self, d, y):
            """La orilla de enfrente, con pinos."""
            for x in range(4, width - 4):
                h = 5 + round(3 * math.sin(x / 13) + 2 * math.sin(x / 5))
                d.line([(x, y - h), (x, y)], fill=(74, 96, 104))
            for k, x in enumerate(range(9, width - 6, 11)):
                h = 9 + (k * 5) % 7
                for q in range(h):
                    d.line([(x - q // 3, y - 4 - h + q), (x + q // 3, y - 4 - h + q)], fill=((46, 78, 84), (54, 88, 90))[k % 2])

        def lake(self, d, bottom, horizon=62, sun=(136, 40)):
            sky(d, 16, horizon, (96, 128, 176), (250, 196, 140))
            x, y = sun
            for r, tone in ((13, (240, 200, 160)), (9, (252, 226, 170)), (7, (255, 244, 208))):
                d.ellipse([x - r, y - r, x + r, y + r], fill=tone)
            for cx, cy, w in ((34, 27, 12), (92, 23, 9), (66, 38, 8)):
                d.ellipse([cx - w, cy - 2, cx + w, cy + 3], fill=(248, 220, 196))
                d.ellipse([cx - w // 2, cy - 5, cx + w // 2, cy + 2], fill=(252, 234, 214))
            self.shore(d, horizon)
            self.water(d, horizon, bottom)
            for k, q in enumerate(range(horizon + 2, min(bottom - 4, horizon + 30), 3)):
                d.line([(x - 9 + k % 3 * 3, q), (x + 7 - k % 2 * 4, q)], fill=(255, 226, 170))

        def pier(self, d, x0, x1, y, bottom):
            for x in range(x0 + 5, x1, 22):
                d.rectangle([x, y + 4, x + 4, bottom], fill=(104, 68, 46), outline=ink)
            d.rectangle([x0, y, x1, y + 5], fill=(166, 118, 78), outline=ink)
            d.line([(x0 + 1, y + 1), (x1 - 1, y + 1)], fill=(210, 164, 112))
            for x in range(x0 + 9, x1, 12):
                d.line([(x, y + 1), (x, y + 4)], fill=(104, 68, 46))

        def line(self, d, x0, y0, x1, y1):
            """La caña y su sedal, hasta el corcho."""
            d.line([(x0, y0), (x1, y1)], fill=(196, 148, 92), width=1)

        def scene_estudio(self, d, bottom):
            """El lago al atardecer: el pescador en el muelle, la barca y la gaviota."""
            self.lake(d, bottom, 66, (140, 42))
            self.pier(d, 4, 76, bottom - 9, bottom)
            self.pier(d, 98, 140, bottom - 14, bottom)
            self.put(d, 'pescador', 124, bottom - 13)
            d.line([(129, bottom - 19), (150, bottom - 36)], fill=(110, 70, 44))
            d.line([(150, bottom - 36), (157, bottom - 8)], fill=(240, 240, 240))
            kit.icons['corcho'](d, 157, bottom - 7)
            for r in (6, 10):
                d.arc([157 - r, bottom - 6, 157 + r, bottom - 2], 0, 360, fill=(180, 232, 232))
            for name, x, y in (('cesta', 106, 13), ('cubo_agua', 66, 8), ('cana_apoyada', 50, 8), ('carrete', 14, 8), ('cesta', 32, 8)):
                self.put(d, name, x, bottom - y)
            for name, x, y in (('gaviota', 104, 30), ('gaviota', 72, 50), ('barquito', 100, 74), ('nenufar', 162, bottom - 26), ('rana', 146, bottom - 5)):
                kit.icons[name](d, x, y)

        def scene_cana(self, d, bottom):
            """El taller del armador: las cañas en su percha, sobre el agua."""
            self.lake(d, bottom, 58, (150, 34))
            d.rectangle([4, 74, width - 5, 79], fill=(166, 118, 78), outline=ink)
            d.line([(5, 75), (width - 6, 75)], fill=(210, 164, 112))
            for x in (10, 60, 110, 160):
                d.rectangle([x, 79, x + 5, bottom], fill=(104, 68, 46), outline=ink)
            for k, x in enumerate((20, 34, 48, 74, 88, 102, 124, 138, 152)):
                self.put(d, 'cana_apoyada', x, 74)
            self.pier(d, 4, width - 5, bottom - 6, bottom)
            for name, x in (('carrete', 26), ('cesta', 42), ('corcho', 56), ('red_mano', 74), ('tarro', 110), ('pescador', 126), ('carrete', 146),
                            ('cubo_agua', 162)):
                self.put(d, name, x, bottom - 6)

        def scene_carnada(self, d, bottom):
            """El anzuelo cebado y los peces que se acercan."""
            self.lake(d, 36, 32, (28, 24))
            for y in range(36, bottom + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((66, 150, 172), (20, 58, 92), (y - 36) / max(1, bottom - 36)))
            d.line([(4, 36), (width - 5, 36)], fill=(190, 236, 232))
            for x in (46, 84, 126):
                d.polygon([(x, 37), (x + 14, 37), (x - 6, bottom), (x - 30, bottom)], fill=(58, 138, 162))
            d.line([(140, 16), (140, 74)], fill=(240, 240, 240))
            kit.icons['corcho'](d, 140, 35)
            kit.icons['anzuelo'](d, 139, 79)
            kit.icons['gusano'](d, 139, 90)
            for name, x, y in (('pez_naranja', 120, 82), ('pez_rosa', 158, 78), ('pez_verde', 116, 62), ('pez_naranja', 62, 72), ('pez_verde', 26, 76),
                               ('burbujas', 108, 74), ('burbujas', 158, 60), ('burbujas', 40, 82)):
                kit.icons[name](d, x, y)
            d.rectangle([4, bottom - 5, width - 5, bottom], fill=(206, 184, 130))
            d.line([(4, bottom - 5), (width - 5, bottom - 5)], fill=(236, 220, 170))
            for name, x in (('alga', 14), ('coral_rojo', 30), ('concha', 46), ('alga', 60), ('coral_rosa', 112), ('estrella_mar', 128), ('alga', 146),
                            ('cangrejo', 160)):
                self.put(d, name, x, bottom - 4)

        def scene_region(self, d, bottom):
            """El coto visto desde la loma: la poza mágica entre sus dos banderines."""
            sky(d, 16, 56, (96, 128, 176), (250, 196, 140))
            self.shore(d, 56)
            d.rectangle([4, 56, width - 5, bottom], fill=(96, 148, 90))
            d.line([(4, 56), (width - 5, 56)], fill=(140, 190, 116))
            for k in range(46):
                x, y = 7 + (k * 37) % (width - 14), 59 + (k * 23) % max(1, bottom - 62)
                d.line([(x, y), (x, y + 2)], fill=((74, 124, 78), (126, 178, 104))[k % 2])
            d.ellipse([34, 64, 150, bottom - 6], fill=(74, 104, 70))
            d.ellipse([36, 65, 148, bottom - 8], fill=(112, 82, 176))
            d.ellipse([42, 68, 142, bottom - 12], fill=(146, 112, 214))
            for k in range(12):
                x, y = 52 + (k * 29) % 82, 72 + (k * 7) % 18
                d.line([(x, y), (x + 5, y)], fill=(214, 190, 250) if k % 2 else (140, 236, 240))
            for x0, y0, x1, y1 in ((20, 62, 164, 62), (20, bottom - 5, 164, bottom - 5), (20, 62, 20, bottom - 5), (164, 62, 164, bottom - 5)):
                for k in range(0, max(x1 - x0, y1 - y0), 6):
                    a, b = (x0 + k, y0) if x1 > x0 else (x0, y0 + k)
                    d.line([(a, b), (a + 3, b) if x1 > x0 else (a, b + 3)], fill=(255, 236, 150))
            for name, x, base in (('banderin_rojo', 22, 64), ('banderin_azul', 161, bottom - 3), ('juncos', 38, bottom - 8), ('rana', 52, bottom - 3),
                                  ('pescador', 128, bottom - 3), ('pino', 12, bottom - 4)):
                self.put(d, name, x, base)
            for x, y in ((112, 76), (72, 74), (122, 86)):
                kit.icons['nenufar'](d, x, y)

        def frame_border(self, d, h):
            """Marco de madera con cabo enrollado y cantoneras de latón."""
            kit.box(d, h, (116, 76, 50), (176, 126, 82), (74, 46, 34))
            for k in range(14, width - 12, 5):
                for y in (1, h - 3):
                    d.line([(k, y + 1), (k + 2, y)], fill=(232, 212, 160))
            for k in range(14, h - 12, 5):
                for x in (1, width - 3):
                    d.line([(x, k + 2), (x + 1, k)], fill=(232, 212, 160))
            kit.corners(d, h, 10, (250, 216, 122), (176, 122, 52))

    class Fondo(Base):
        name = 'fondo'
        base, light, dark, edge = (52, 118, 140), (96, 172, 186), (30, 78, 104), (12, 32, 48)
        slot_fill, slot_shadow, slot_light = (20, 56, 80), (10, 34, 54), (98, 176, 190)
        plate, plate_edge = (222, 240, 236), (12, 32, 48)
        tile_face = (16, 44, 68)
        mark = (250, 208, 96)
        ground, shadow = (206, 184, 130), (150, 126, 84)

        def material(self, d, x0, y0, x1, y1):
            """Agua con reflejos y burbujas."""
            for y in range(y0, y1 + 1):
                d.line([(x0, y), (x1, y)], fill=mix((60, 130, 150), (40, 98, 124), ((y - y0) % 40) / 40 if (y - y0) // 40 % 2 == 0 else 1 - ((y - y0) % 40) / 40))
            for k, y in enumerate(range(y0 + 3, y1 - 1, 7)):
                for x in range(x0 + 5 + (k * 19) % 31, x1 - 9, 34):
                    d.line([(x, y), (x + 3, y)], fill=(88, 162, 178))
                    d.line([(x + 4, y + 1), (x + 6, y + 1)], fill=(88, 162, 178))
                if k % 3 == 1:
                    x = x0 + 12 + (k * 41) % max(1, x1 - x0 - 24)
                    d.ellipse([x, y, x + 2, y + 2], outline=(136, 204, 212))

        def sea(self, d, y0, y1):
            for y in range(y0, y1 + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((70, 160, 180), (18, 54, 90), (y - y0) / max(1, y1 - y0)))

        def wall(self, d, y0, y1):
            self.sea(d, y0 - 10, y1)

        def deep(self, d, bottom, rays=(30, 78, 128)):
            self.sea(d, 16, bottom)
            for x in rays:
                d.polygon([(x, 16), (x + 16, 16), (x - 4, bottom - 8), (x - 34, bottom - 8)], fill=(56, 134, 158))
            for x in range(4, width - 4):
                h = 16 + round(7 * math.sin(x / 17) + 4 * math.sin(x / 7))
                d.line([(x, bottom - h), (x, bottom)], fill=(26, 70, 98))

        def sand(self, d, bottom, high=9):
            for x in range(4, width - 4):
                h = high + round(1.5 * math.sin(x / 11))
                d.line([(x, bottom - h), (x, bottom)], fill=(206, 184, 130))
                d.point((x, bottom - h), fill=(240, 224, 176))
            for k in range(24):
                d.point((7 + (k * 43) % (width - 14), bottom - 1 - (k * 5) % (high - 3)), fill=(170, 146, 98))

        def scatter(self, d, pieces):
            for name, x, y in pieces:
                kit.icons[name](d, x, y)

        def scene_especie(self, d, bottom):
            """El arrecife: los bancos de peces que se editan."""
            self.deep(d, bottom)
            self.sand(d, bottom, 11)
            for name, x in (('coral_rojo', 14), ('alga', 28), ('coral_rosa', 42), ('concha', 56), ('pulpo', 70), ('coral_rojo', 112), ('cangrejo', 126),
                            ('alga', 139), ('coral_rosa', 151), ('estrella_mar', 164)):
                self.put(d, name, x, bottom - 6)
            self.scatter(d, (('pez_naranja', 122, 26), ('pez_naranja', 138, 23), ('pez_naranja', 136, 31), ('pez_rosa', 156, 28), ('medusa', 74, 80),
                             ('pez_azul', 96, 76), ('pez_verde', 122, 80), ('pez_rosa', 142, 76), ('burbujas', 110, 84), ('medusa', 160, 84),
                             ('burbujas', 84, 92), ('pez_naranja', 26, 92), ('pez_verde', 50, 90)))

        def scene_tesoro(self, d, bottom):
            """El pecio, con el cofre abierto."""
            self.deep(d, bottom, (24, 70, 150))
            hull = (112, 74, 50)
            d.polygon([(96, 60), (166, 52), (160, bottom - 8), (112, bottom - 6)], fill=hull, outline=ink)
            for k, y in enumerate(range(64, bottom - 12, 7)):
                d.line([(100 + k * 2, y + 2), (163 - k, y - 5)], fill=(78, 48, 38))
            d.rectangle([126, 20, 130, 58], fill=hull, outline=ink)
            d.polygon([(131, 24), (158, 30), (150, 46), (131, 44)], fill=(214, 206, 180), outline=ink)
            d.line([(142, 31), (138, 40)], fill=(150, 140, 120))
            for x, y in ((122, 76), (138, 73), (152, 71)):
                d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=(18, 40, 60), outline=(196, 150, 70))
            self.sand(d, bottom, 12)
            for name, x in (('anfora', 14), ('cofre_abierto', 34), ('coral_rosa', 54), ('cofre_hundido', 70), ('alga', 108), ('anfora', 124), ('cofre_hundido', 142),
                            ('coral_rojo', 160)):
                self.put(d, name, x, bottom - 6)
            for k in range(12):
                x, y = 22 + (k * 11) % 27, bottom - 3 - k % 3
                d.rectangle([x, y, x + 1, y], fill=(250, 208, 96))
            self.scatter(d, (('pez_rosa', 24, 74), ('pez_naranja', 58, 68), ('medusa', 84, 72), ('burbujas', 40, 80), ('pez_verde', 74, 84), ('burbujas', 104, 40)))

        def scene_basura(self, d, bottom):
            """Lo que nadie quería pescar."""
            self.deep(d, bottom, (40, 96, 160))
            self.sand(d, bottom, 12)
            for name, x in (('bota_hundida', 14), ('lata_vieja', 28), ('neumatico', 43), ('raspa', 58), ('botella_rota', 72), ('lata_vieja', 108),
                            ('neumatico', 122), ('bota_hundida', 137), ('raspa', 151), ('botella_rota', 165)):
                self.put(d, name, x, bottom - 6)
            d.line([(116, 16), (116, 66)], fill=(240, 240, 240))
            kit.icons['anzuelo'](d, 115, 71)
            kit.icons['bota'](d, 115, 82)
            self.scatter(d, (('burbujas', 98, 84), ('pez_verde', 142, 70), ('burbujas', 132, 54), ('lata_vieja', 66, 72), ('burbujas', 74, 60),
                             ('botella_rota', 24, 72), ('pez_rosa', 44, 78), ('medusa', 160, 46)))

        def frame_border(self, d, h):
            """Marco de roca marina con perlas y conchas."""
            kit.box(d, h, (30, 74, 100), (82, 146, 166), (16, 44, 66))
            for k in range(14, width - 12, 8):
                for y in (1, h - 3):
                    d.point([(k, y), (k + 1, y), (k, y + 1), (k + 1, y + 1)], fill=(238, 236, 222))
                    d.point((k + 1, y + 1), fill=(178, 186, 190))
            for k in range(14, h - 12, 8):
                for x in (1, width - 3):
                    d.point([(x, k), (x + 1, k), (x, k + 1), (x + 1, k + 1)], fill=(238, 236, 222))
                    d.point((x + 1, k + 1), fill=(178, 186, 190))
            kit.corners(d, h, 10, (255, 170, 140), (206, 96, 92))

    return Muelle(), Fondo()


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)
    kit = comunes.Kit('fishing', SPRITES, rim=(124, 232, 226))
    lamps = {f'{name}_{state}': kit.lamp(icon, state == 'on') for name, icon in LAMPS.items() for state in ('on', 'off')}
    # El pack.yml es el de los modelos del módulo.
    kit.write(MENUS, families(kit, kit.base(DARK_TITLE, STRIP, SHELF)), lamps,
              {'especie': {22: 'legendario_on', 24: 'luna_llena_off'}}, pack=False)


if __name__ == '__main__':
    main()
