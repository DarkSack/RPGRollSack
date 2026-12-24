"""Fondos dibujados de los menús de RPGRoll-Ranching, dentro del pack del jar (namespace rpgroll_ranching).

Dos familias: «prado» (los animales: los tuyos, el mercado, la cría y la veterinaria, al aire libre) y «establo» (los
editores de administración, dentro del granero). Lo común está en tools/menus_comunes.py. Las casillas son las constantes
de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I -B tools/ranching/menus.py
"""
import importlib.util
from pathlib import Path

LIST36 = list(range(36))
LIST45 = list(range(45))
ADMIN = {40: 'mas', 44: 'volver'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'rancho': ('prado', 5, [], {10: 'vaca', 11: 'etiqueta', 12: 'adn', 13: 'saco_pienso', 14: 'bacilo', 15: 'jeringa', 16: 'jarabe', 28: 'rebano', 30: 'pareja',
                                32: 'maletin_vet', 40: 'cerrar'}, []),
    'mis_animales': ('prado', 6, LIST45, {47: 'cuerno', 48: 'al_corral', 49: 'valla'}, []),
    'animal': ('prado', 5, [], {12: 'adn', 14: 'arbol_familia', 16: 'corazon', 40: 'volver'}, [10]),
    'mercado_animales': ('prado', 6, LIST45, {47: 'ganadera', 48: 'puesto_granja', 49: 'moneda', 51: 'vaca'}, []),
    'cria': ('prado', 5, list(range(9, 36)), {4: 'lupa', 8: 'pareja', 44: 'volver'}, [2, 6]),
    'confirmar': ('prado', 3, [], {11: 'si', 15: 'cerrar'}, [13]),
    'veterinaria': ('prado', 5, LIST36, {44: 'volver'}, []),
    'animales': ('prado', 5, LIST36, {44: 'volver'}, []),
    'especies_admin': ('establo', 5, LIST36, ADMIN, []),
    'razas_admin': ('establo', 5, LIST36, ADMIN, []),
    'genes_admin': ('establo', 5, LIST36, ADMIN, []),
    'alimentos_admin': ('establo', 5, LIST36, ADMIN, []),
    'enfermedades_admin': ('establo', 5, LIST36, ADMIN, []),
    'vacunas_admin': ('establo', 5, LIST36, ADMIN, []),
    'medicinas_admin': ('establo', 5, LIST36, ADMIN, []),
    'especie_editor': ('establo', 5, [], {9: 'etiqueta', 11: 'vaca', 12: 'pergamino', 13: 'lechera', 14: 'pesa_ligera', 15: 'pesa', 16: 'ternero', 17: 'cabra', 18: 'reloj',
                                          19: 'biberon', 20: 'n1', 21: 'camada', 22: 'corazon', 23: 'saco_pienso', 24: 'cubo_leche', 40: 'volver'}, [10]),
    'raza_editor': ('establo', 5, [], {10: 'etiqueta', 11: 'vaca', 12: 'pergamino', 13: 'cubo_leche', 14: 'pesa', 15: 'corazon', 16: 'escudo', 19: 'mascara_feliz', 20: 'maniqui',
                                       21: 'numeral', 22: 'escala', 40: 'volver'}, []),
    'gen_editor': ('establo', 5, [], {9: 'etiqueta', 10: 'brujula', 11: 'pergamino', 12: 'balanza', 13: 'bajar', 14: 'subir', 15: 'vaca', 16: 'adn', 17: 'papelera', 40: 'volver'},
                   []),
    'alimento_editor': ('establo', 5, [], {10: 'etiqueta', 12: 'pergamino', 13: 'estrella', 14: 'marcas', 15: 'zanahoria', 16: 'corazon', 19: 'mascara_feliz', 20: 'cubo_leche',
                                           22: 'cofre', 40: 'volver'}, [11]),
    'enfermedad_editor': ('establo', 5, [], {9: 'etiqueta', 10: 'pergamino', 11: 'termometro', 12: 'reloj', 13: 'bacilo', 14: 'corazon_roto', 15: 'mascara_triste',
                                             16: 'cubo_volcado', 40: 'volver'}, []),
    'vacuna_editor': ('establo', 5, [], {10: 'etiqueta', 12: 'pergamino', 13: 'bacilo', 14: 'escudo', 15: 'reloj', 16: 'cofre', 40: 'volver'}, [11]),
    'medicina_editor': ('establo', 5, [], {9: 'etiqueta', 11: 'pergamino', 12: 'jarabe', 13: 'bacilo', 14: 'jeringa', 15: 'reloj', 16: 'corazon', 19: 'mascara_feliz',
                                           20: 'cofre', 40: 'volver'}, [10]),
}
# Los títulos van en dorado: sobre el gris de un cofre no se leen.
DARK_TITLE = set(MENUS)

SPRITES = {
    # El rebaño.
    'vaca': ['.C.......C.', '.cwwwwwwwc.', 'dwkkwwwkkwd', '.wkkwwwkkw.', '.wwkwwwkww.', '..wwwwwww..', '..ooooooo..', '..okoooko..', '..ooooooo..', '...ooooo...'],
    'vaca_pie': ['...........c.c', '...........www', '.wwkkwwwkkwkwk', 'wwkkkkwwkkwwoo', 'wwwkkwwwwwwwoo', 'k.wwwwwkkwww..', 'k.wwwwwwkwww..', '..wooww.www...', '..w..w..w.w...',
                 '..k..k..k.k...'],
    'jersey_pie': ['...........c.c', '...........bbb', '.bbbbbbbbbbkbk', 'bbbbbccbbbbbcc', 'bbbbccccbbbbcc', 'B.bbbccbbbbb..', 'B.bbbbbbbbbb..', '..boobb.bbb...', '..b..b..b.b...',
                   '..k..k..k.k...'],
    'ternero': ['c.....c', '.bbbbb.', 'bkbbbkb', 'bbbbbbb', '.cccccb', '.ckckc.', '..ccc..'],
    'ternero_pie': ['.......bb', '.bbbbbbkb', 'bbbwwbbcc', 'b.bbbbb..', '..b.b.b..', '..k.k.k..'],
    'oveja': ['..wwwwww...', '.wwwwwwww..', 'wwgwwwgwdd.', 'wwwwwwwwdkd', 'wgwwwgwwddd', '.wwwwwwwdd.', '..wwwwww...', '..d.d.d.d..', '..d.d.d.d..'],
    'gallina': ['.....rr.', '.....www', 'w....wko', 'ww..wwrr', 'wwwwwww.', '.wwgwww.', '..wwww..', '...oo...', '..o.o...'],
    'gallina_roja': ['.....rr.', '.....ooo', 'B....oky', 'BB..oorr', 'BooooOo.'.replace('O', 'o'), '.ooYooo.', '..oooo..', '...yy...', '..y.y...'],
    'pollito': ['..yy.', '..yko', 'yyyy.', '.yYy.', '.o.o.'],
    'cerdo': ['..........ss', '.sssssssssss', 'ssssssssskss', 'ssssSssssssq', 's.sssssssssq', '..sssssssss.', '..ss.s..s.s.', '..q..q..q.q.'],
    'conejo': ['....cc.', '....cc.', '....ccc', '.ccccck', 'ccccccc', 'wcCcccc', '.ccc.cc'],
    'pato': ['....yy..', '....yko.', 'y...yyoo', 'yyyyyy..', 'yyYYyy..', '.yyyyy..', '...oo...'],
    'cabra': ['.......Y.Y', '.......YY.', '.......www', '.wwwwwwwkw', 'wwwwgwwwww', '.wwwwwww.g', '.ww.w.ww..', '.w..w.w...', '.d..d.d...'],
    'rebano': ['..wwww.....', '.wwwwdd....', '.wwwwdk....', '..d.d......', '......bbb..', '.....bbbkb.', '.rr..bwbbc.', '.wko..b.b..', 'wwrr..k.k..', '.ww........', '.oo........'],
    'camada': ['..yy...yy..', '..yko..yko.', 'yyyy.yyyy..', '.yYy..yYy..', '.o.o..o.o..', '....yy.....', '....yko....', '..yyyy.....', '...yYy.....', '...o.o.....'],
    'pareja': ['...r...r...', '..rrr.rrr..', '..rrrrrrr..', '...rrrrr...', '....rrr....', '.....r.....', 'wwd.....bbc', 'wwwk...kbbb', 'wwwd...cbbb', '.w.w...b.b.'],
    # Lo del rancho.
    'ganadero': ['..yyyy...', '.yyyyyy..', 'yyyyyyyyy', '..ckck...', '..cbbc...', '.rrwrrr..', 'rrTrrTrr.', 'crTTTTrc.', '..TTTT..b', '..TTTT.bb', '..T..T.b.', '.BB..BB..'],
    'ganadera': ['..yyyy...', 'yyyyyyyyy', '.oockcko.', '.oocccco.', '.o.rrr.o.', '.nrrrrrn.', '.nnTTTnn.', '.cTTTTTc.', '..TTTTT..', '..T...T..', '..B...B..'],
    'veterinario': ['..bbbb...', '.bbbbbb..', '..ckck...', '..cccc...', '.wwtwww..', 'wwtwwtww.', 'cwwtttwc.', '.wwwgwww.', '.wwwwww..', '.wwwwww..', '..T..T...', '.kk..kk..'],
    'cuerno': ['.........yy', '........ybb', '.......bbby', '......bbBb.', 'y...bbbBb..', 'yy.bbbBbb..', '.ybbBBbb...', '..bbbbb....', '...bb......'],
    'valla': ['.b...b...b.', 'bbb.bbb.bbb', 'bBbbbBbbbBb', 'bbbbbbbbbbb', 'bBb.bBb.bBb', 'bBbbbBbbbBb', 'bbbbbbbbbbb', 'bBb.bBb.bBb', 'bBb.bBb.bBb'],
    'al_corral': ['....nnn....', '....nnn....', '..nnnnnnn..', '...nnnnn...', '....nnn....', 'b....n....b', 'bbbb...bbbb', 'bB.......Bb', 'bbbbbbbbbbb', 'bB.......Bb'],
    'fardo': ['.yyyyyyyyy.', 'yYyyYyyYyyY', 'rrrrrrrrrrr', 'yyYyyYyyYyy', 'yYyyYyyYyyY', 'rrrrrrrrrrr', 'yyYyyYyyYyY'],
    'fardo_rollo': ['...yyyyy...', '.yyYYYYyyy.', '.yYyyyyYyyY', 'yYyYYYyyYyY', 'yYyYyYyyYyY', 'yYyyYYyyYyY', '.yYYyyyYyyY', '.yyyYYYyyY.', '...yyyyYY..'],
    'saco_pienso': ['...bb.b....', '...cccc....', '..yyoyyy...', '.yoyyyoyy..', '.cccccccc..', 'cccrrrcccC.', 'cccrrrcccC.', 'cccccccccC.', '.CCCCCCCC..'],
    'comedero': ['.yyYyyyYyyy.', 'yyyyYyyyyYyy', 'bbbbbbbbbbbb', '.bBbbbbbbBb.', '..bbbbbbbb..', '..B......B..'],
    'abrevadero': ['gggggggggggg', 'gttwtttttwtg', 'gTtttttTtttg', '.gGGGGGGGGg.', '..g......g..'],
    'lechera': ['...gggg...', '...GGGG...', '...gggg...', '..gggggg..', '.gwggggGg.', 'ggwggggGgg', 'g.wggggG.g', '..wggggG..', '..gggggG..', '..GGGGGG..'],
    'cubo_leche': ['..ddddd..', '.d.....d.', 'ggggggggg', 'gwwwwwwwG', 'gwwwwwwwG', '.ggggggG.', '.ggggggG.', '..ggggG..', '..GGGGG..'],
    'cubo_volcado': ['....ggggg.', '...gggggGg', '..wwgggGGg', '.wwwgggGGg', 'wwwwwggGg.', 'wwwwwwww..', '.wwwwwwwww'],
    'horquilla': ['g.g.g', 'g.g.g', 'g.g.g', 'ggggg', '..b..', '..b..', '..b..', '..b..', '..b..', '..b..', '..b..'],
    'herradura': ['.gg...gg.', 'gdg...gdg', 'ggg...ggg', 'gdg...gdg', 'ggg...ggg', 'gdgg.ggdg', '.ggggggg.', '..gdgdg..', '...ggg...'],
    'nido': ['..cc.cC..', '.cwccwcC.', '.cccCccC.', 'yYyyYyyYy', '.yYyyYyY.', '..YyYyY..'],
    'granero': ['......RrrR......', '....RrrrrrrR....', '..RrrrrwwrrrrR..', '.RrrrrwBBwrrrrR.', 'RrrrrrwBBwrrrrrR', '.rrrrrrwwrrrrrr.', '.rrrrrrrrrrrrrr.', '.rrwwwwwwwwwwrr.',
                '.rrwBwBBBBwBwrr.', '.rrwBBwBBwBBwrr.', '.rrwBBBwwBBBwrr.', '.rrwBBwBBwBBwrr.', '.rrwBwBBBBwBwrr.', '.rrwwwwwwwwwwrr.'],
    'molino_agua': ['w...g...w', '.w..g..w.', '..w.g.w..', 'ggggrgggg', '..w.g.w..', '.w.bgb.w.', 'w..bbb..w', '...b.b...', '..bbBbb..', '..b.B.b..', '..bbBbb..', '.b..B..b.', '.bbbBbbb.',
                    '.b..B..b.'],
    'puesto_granja': ['rrwwrrwwrrww', 'rrwwrrwwrrww', '.r.w.r.w.r.w', '.b........b.', '.b.nn.yy..b.', '.booooyyyrb.', 'bbbbbbbbbbbb', 'bBBBBBBBBBBb', 'bbbbbbbbbbbb'],
    # La ficha.
    'adn': ['r.......t', 'rrpppttt.', '.rr...tt.', '..rpttt..', '...ttr...', '..ttprr..', '.tt...rr.', '.ttpppprr', 't.......r', 'ttpppprrr', '.tt..rrr.', '..tttrr..'],
    'arbol_familia': ['..nnnnn..', '.nnrnnnn.', 'nnnnnnrnn', 'nrnnnNnnN', 'nnnNnnnNN', '.nnnNrnN.', '..nNbNN..', '...bbB...', '...bbB...', '..bbbBB..'],
    'biberon': ['...ss...', '...ss...', '..rrrr..', '..cccc..', '.cwwwwC.', '.cwwgwC.', '.cwwwwC.', '.cwwgwC.', '.cwwwwC.', '..CCCC..'],
    'pesa': ['....ddd....', '...d...d...', '....ddd....', '..ddddddd..', '.dwddddddd.', '.dwdddddkd.', 'dwddddddkdd', 'dddddddkkdd', 'ddddddddddd'],
    'pesa_ligera': ['...yy...', '..y..y..', '...yy...', '.yyyyyy.', '.ywyyyY.', '.ywyyyY.', '.yyyyYY.'],
    'numeral': ['...g..g..', '...g..g..', '.ggggggg.', '..g..g...', '..g..g...', 'ggggggg..', '.g..g....', '.g..g....'],
    'marcas': ['rrrr......', 'rwrrr.....', 'rrrrrr....', '.rrttttt..', '..rtwtttt.', '..rtttttt.', '...ttnnnnn', '...ttnwnnn', '....tnnnnn'],
    'zanahoria': ['.......n.n', '......n.nn', '......nnn.', '....ooonn.', '...oooo...', '..ooYoo...', '.oooooo...', '.oYoo.....', 'oooo......', 'oo........'],
    # La clínica.
    'bacilo': ['.n..n..n.', '..n.n.n..', '..nnnnn..', 'nnnNnnnnn', '.nnnnkn..', 'nnknnnnnn', '..nnNnn..', '..nnnnn..', '.n.n.n.n.'],
    'jeringa': ['........gg.', '.......gg..', '...g..g.g..', '....gwgg...', '...gwtwg...', '..gwttwg...', '..gttwg....', '..gtwg.g...', '...gg......', '..g........', '.g.........', 'g..........'],
    'jarabe': ['...bbb...', '...bbb...', '...ccc...', '..rrrrr..', '.rrrrrrR.', '.rwwwwwR.', '.rwwrwwR.', '.rwrrrwR.', '.rwwrwwR.', '.rwwwwwR.', '.RRRRRRR.'],
    'maletin_vet': ['...ddddd...', '...d...d...', 'rrrrrrrrrrr', 'rrrrwwwrrrR', 'rrrrwwwrrrR', 'rrwwwwwwwrR', 'rrwwwwwwwrR', 'rrrrwwwrrrR', 'rrrrwwwrrrR', '.RRRRRRRRR.'],
    'corazon_roto': ['.rrr..rrr.', 'rrrrr.rrrr', 'rwrr.rrrrR', 'rrrrr.rrrR', '.rrr.rrrR.', '..rrr.rR..', '...r.rR...', '....r.....'],
    'frasquitos': ['.b...b...b.', '.c...c...c.', 'rrr.nnn.ppp', 'rwr.nwn.pwp', 'rrr.nnn.ppp', 'RRR.NNN.PPP'],
}
# Los rosas del cerdo no están en la paleta común.
PINKS = {'s': (246, 170, 178), 'S': (222, 134, 150), 'q': (204, 112, 132)}

SHELF = {
    'mis_animales': (('fardo', 142), ),
    'veterinaria': (('maletin_vet', 16), ('veterinario', 33), ('oveja', 88), ('frasquitos', 105), ('jarabe', 137)),
    'animales': (('oveja', 16), ('gallina', 33), ('fardo', 71), ('cerdo', 88), ('conejo', 104), ('pato', 137)),
    'cria': (('ternero_pie', 16), ('nido', 33), ('pollito', 71), ('fardo', 88), ('pollito', 104), ('conejo', 137)),
    'especies_admin': (('vaca_pie', 34), ('oveja', 50), ('gallina', 66), ('cabra', 104), ('cerdo', 119)),
    'razas_admin': (('jersey_pie', 34), ('vaca_pie', 51), ('fardo', 68), ('oveja', 104), ('gallina_roja', 119)),
    'genes_admin': (('adn', 32), ('ternero_pie', 47), ('arbol_familia', 64), ('adn', 104), ('nido', 119)),
    'alimentos_admin': (('saco_pienso', 32), ('fardo', 48), ('comedero', 66), ('saco_grano', 104), ('fardo_rollo', 119)),
    'enfermedades_admin': (('frasquitos', 32), ('bacilo', 48), ('oveja', 65), ('veterinario', 104), ('bacilo', 119)),
    'vacunas_admin': (('maletin_vet', 32), ('jeringa', 48), ('frasquitos', 65), ('veterinario', 104), ('jeringa', 119)),
    'medicinas_admin': (('jarabe', 32), ('frasquitos', 48), ('maletin_vet', 65), ('veterinario', 104), ('jarabe', 119)),
}
STRIP = {
    'prado': (('gallina', 86), ('arbolito', 100), ('oveja', 114), ('girasol', 128), ('conejo', 141), ('arbolito', 155)),
    'establo': (('herradura', 86), ('lechera', 100), ('farol', 113), ('fardo', 127), ('farol', 141), ('herradura', 155)),
}


def families(kit, Base):
    ink, white, mix, width = kit.ink, kit.white, kit.mix, kit.width

    class Prado(Base):
        name = 'prado'
        base, light, dark, edge = (122, 184, 92), (176, 222, 132), (78, 132, 66), (30, 52, 34)
        slot_fill, slot_shadow, slot_light = (62, 98, 58), (40, 68, 42), (166, 214, 128)
        plate, plate_edge = (250, 240, 208), (30, 52, 34)
        tile_face = (40, 66, 42)
        mark = (222, 68, 60)
        ground, shadow = (150, 104, 62), (46, 74, 42)

        def material(self, d, x0, y0, x1, y1):
            """Hierba con matas y florecillas."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for k in range((x1 - x0) * (y1 - y0) // 26):
                x, y = x0 + (k * 7919 >> 3) % (x1 - x0 + 1), y0 + (k * 6151 >> 4) % (y1 - y0 + 1)
                tone = ((96, 156, 76), (150, 206, 112))[k % 2]
                d.point((x, y), fill=tone)
                if y - 1 >= y0 and x + 1 <= x1:
                    d.point((x + 1, y - 1), fill=tone)
                if k % 19 == 0 and x + 1 <= x1 and y + 1 <= y1:
                    d.point([(x, y), (x + 1, y + 1)], fill=((255, 250, 236), (250, 208, 96), (244, 150, 170))[k // 19 % 3])

        def sky(self, d, y0, y1, top=(112, 190, 236), low=(214, 238, 240)):
            for y in range(y0, y1 + 1):
                d.line([(4, y), (width - 5, y)], fill=mix(top, low, (y - y0) / max(1, y1 - y0)))

        def cloud(self, d, x, y):
            for dx, dy, rx, ry in ((0, 0, 6, 3), (6, -2, 5, 4), (12, 0, 6, 3)):
                d.ellipse([x + dx - rx, y + dy - ry, x + dx + rx, y + dy + ry], fill=(250, 252, 252))
            d.line([(x - 5, y + 3), (x + 16, y + 3)], fill=(198, 222, 234))

        def sun(self, d, x, y, r=7, tone=(255, 226, 118)):
            d.ellipse([x - r - 3, y - r - 3, x + r + 3, y + r + 3], fill=mix(tone, (214, 238, 240), 0.6))
            d.ellipse([x - r, y - r, x + r, y + r], fill=tone)

        def hill(self, d, cx, top, half, bottom, tone):
            """Una loma: media elipse recortada al marco."""
            for x in range(max(4, cx - half), min(width - 5, cx + half) + 1):
                y = bottom - int((bottom - top) * (1 - ((x - cx) / half) ** 2) ** 0.5)
                d.line([(x, y), (x, bottom)], fill=tone)
                d.point((x, y), fill=mix(tone, white, 0.35))

        def fence(self, d, y, x0=4, x1=None):
            """La cerca, con la base en `y`."""
            x1 = x1 or width - 5
            for dy in (-8, -4):
                d.rectangle([x0, y + dy, x1, y + dy + 1], fill=(188, 132, 82))
                d.line([(x0, y + dy + 2), (x1, y + dy + 2)], fill=(104, 68, 44))
            for x in range(x0 + 5, x1 - 1, 15):
                d.rectangle([x, y - 11, x + 3, y], fill=(168, 112, 68), outline=ink)
                d.line([(x + 1, y - 10), (x + 1, y - 1)], fill=(212, 156, 102))

        def meadow(self, d, y, bottom):
            self.material(d, 4, y, width - 5, bottom)
            d.line([(4, y), (width - 5, y)], fill=self.light)

        def landscape(self, d, y0, horizon, bottom):
            """Cielo, lomas y prado: `horizon` es donde empieza la hierba."""
            self.sky(d, y0, horizon)
            self.hill(d, 34, horizon - 15, 52, horizon, (150, 200, 128))
            self.hill(d, 138, horizon - 18, 60, horizon, (136, 190, 118))
            self.hill(d, 88, horizon - 9, 50, horizon, (120, 178, 104))
            self.meadow(d, horizon, bottom)

        def cast(self, d, *pieces):
            for name, x, y in pieces:
                self.put(d, name, x, y)

        def scene_rancho(self, d, bottom):
            """El rancho entero, a media mañana."""
            self.landscape(d, 16, 60, bottom)
            self.sun(d, 158, 26)
            self.cloud(d, 24, 24)
            self.cloud(d, 98, 22)
            self.cast(d, ('granero', 18, 66), ('molino_agua', 162, 64), ('arbolito', 36, 62), ('arbolito', 146, 62))
            self.fence(d, 74)
            self.cast(d, ('vaca_pie', 16, 88), ('ganadero', 53, 90), ('oveja', 90, 86), ('jersey_pie', 128, 90), ('fardo_rollo', 160, 90),
                      ('gallina', 18, bottom - 2), ('pollito', 30, bottom - 2), ('pollito', 38, bottom - 2), ('comedero', 56, bottom - 2), ('cerdo', 112, bottom - 2),
                      ('pato', 130, bottom - 2), ('abrevadero', 150, bottom - 2))

        def scene_animal(self, d, bottom):
            """El corral de uno, al caer la tarde."""
            self.sky(d, 16, 58, (246, 168, 112), (255, 226, 170))
            self.sun(d, 88, 30, 9, (255, 236, 150))
            self.hill(d, 34, 42, 52, 58, (176, 176, 110))
            self.hill(d, 142, 40, 56, 58, (158, 168, 104))
            self.hill(d, 88, 48, 50, 58, (140, 176, 104))
            self.meadow(d, 58, bottom)
            self.fence(d, 70)
            self.cast(d, ('granero', 18, 90), ('ternero_pie', 44, 88), ('vaca_pie', 72, 90), ('jersey_pie', 106, 90), ('arbolito', 134, 86), ('fardo_rollo', 158, 90),
                      ('nido', 18, bottom - 2), ('gallina_roja', 34, bottom - 2), ('ganadera', 54, bottom - 2), ('lechera', 68, bottom - 2), ('abrevadero', 112, bottom - 2),
                      ('oveja', 134, bottom - 2), ('girasol', 154, bottom - 2))

        def scene_confirmar(self, d, bottom):
            """El trato, en la puerta del corral."""
            self.landscape(d, 16, 44, bottom)
            self.sun(d, 20, 25, 5)
            self.cloud(d, 60, 23)
            self.cloud(d, 136, 24)
            self.fence(d, 56)
            self.cast(d, ('ganadero', 14, bottom - 2), ('oveja', 30, bottom - 2), ('fardo', 88, bottom - 2), ('vaca_pie', 146, bottom - 2), ('ganadera', 163, bottom - 2))

        def scene_mis_animales(self, d, bottom):
            self.pen_row(d, bottom)
            self.cast(d, ('gallina', 34, bottom - 2), ('conejo', 122, bottom - 2), ('oveja', 139, bottom - 2))

        def scene_mercado_animales(self, d, bottom):
            self.pen_row(d, bottom)
            self.cast(d, ('gallina', 34, bottom - 2), ('oveja', 106, bottom - 2), ('saco_grano', 140, bottom - 2))

        def pen_row(self, d, bottom):
            """La fila de botones es la cerca del corral."""
            self.material(d, 4, bottom - 17, width - 5, bottom)
            self.fence(d, bottom - 3)

        def wall(self, d, y0, y1):
            self.material(d, 4, y0, width - 5, y1)
            self.fence(d, y1 - 4)

        def frame_border(self, d, h):
            """Troncos atados con cuerda."""
            kit.box(d, h, (164, 108, 64), (214, 160, 104), (104, 64, 40))
            for k in range(20, width - 16, 26):
                for y in (1, h - 3):
                    d.rectangle([k, y, k + 2, y + 1], fill=(240, 222, 170))
            for k in range(20, h - 16, 26):
                for x in (1, width - 3):
                    d.rectangle([x, k, x + 1, k + 2], fill=(240, 222, 170))
            kit.corners(d, h, 10, (240, 222, 170), (186, 158, 104))

    class Establo(Base):
        name = 'establo'
        base, light, dark, edge = (168, 74, 62), (214, 118, 96), (118, 46, 44), (52, 22, 26)
        slot_fill, slot_shadow, slot_light = (92, 42, 40), (62, 28, 30), (214, 126, 102)
        plate, plate_edge = (250, 238, 210), (52, 22, 26)
        tile_face = (72, 32, 34)
        mark = (250, 208, 96)
        ground, shadow = (214, 170, 84), (84, 40, 36)

        def material(self, d, x0, y0, x1, y1):
            """Tablones verticales de granero."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for k, x in enumerate(range(x0, x1 + 1, 11)):
                d.line([(x, y0), (x, y1)], fill=self.dark)
                if x + 1 <= x1:
                    d.line([(x + 1, y0), (x + 1, y1)], fill=(190, 92, 76))
                for y in range(y0 + 5 + (k * 13) % 23, y1 - 3, 34):
                    if x + 6 <= x1:
                        d.line([(x + 5, y), (x + 5, y + 3)], fill=(140, 58, 52))
                        d.point((x + 6, y + 1), fill=(140, 58, 52))

        def straw(self, d, y, bottom):
            """El suelo de paja."""
            d.rectangle([4, y, width - 5, bottom], fill=(214, 170, 84))
            d.line([(4, y), (width - 5, y)], fill=(246, 214, 130))
            for k in range((bottom - y) * 9):
                x, q = 6 + (k * 41) % (width - 16), y + 1 + (k * 7 + k // 11) % max(1, bottom - y)
                d.line([(x, q), (x + 3, q - (k % 2 if q - 1 > y else 0))], fill=((184, 136, 60), (238, 200, 112))[k % 2])

        def window(self, d, x, y, w=22, h=16):
            """Una ventana al prado."""
            d.rectangle([x, y, x + w, y + h], fill=(150, 212, 240), outline=ink)
            d.rectangle([x + 1, y + h - 5, x + w - 1, y + h - 1], fill=(128, 190, 96))
            d.rectangle([x + 4, y + 3, x + 9, y + 4], fill=white)
            for area in ([x - 2, y - 2, x + w + 2, y], [x - 2, y + h, x + w + 2, y + h + 2]):
                d.rectangle(area, fill=(246, 232, 200), outline=ink)
            d.line([(x + w // 2, y + 1), (x + w // 2, y + h - 1)], fill=(246, 232, 200))

        def beam(self, d, y):
            d.rectangle([4, y, width - 5, y + 3], fill=(134, 88, 56), outline=ink)
            d.line([(5, y + 1), (width - 6, y + 1)], fill=(186, 132, 84))

        def lamp(self, d, x, y):
            for r, tone in ((9, (186, 92, 66)), (6, (222, 138, 76))):
                d.ellipse([x - r, y - r, x + r, y + r], fill=tone)
            d.line([(x, y - 9), (x, y - 4)], fill=ink)
            kit.icons['farol'](d, x, y)

        def stall(self, d, x0, x1, y0, y1):
            """Una cuadra: media puerta de tablas con su aspa."""
            d.rectangle([x0, y0 - 16, x1, y1], fill=(58, 28, 32), outline=ink)
            d.rectangle([x0, y0, x1, y1], fill=(186, 128, 78), outline=ink)
            d.line([(x0 + 2, y0 + 2), (x1 - 2, y1 - 2)], fill=(228, 176, 116))
            d.line([(x0 + 2, y1 - 2), (x1 - 2, y0 + 2)], fill=(228, 176, 116))
            d.line([(x0 + 1, y0 + 1), (x1 - 1, y0 + 1)], fill=(228, 176, 116))

        def barn(self, d, bottom, faces, cast):
            """El granero por dentro: cuadras al fondo y lo de cada editor delante."""
            self.beam(d, 28)
            for x in (30, 146):
                self.lamp(d, x, 25)
            floor = bottom - 12
            for x, name in zip((8, 46, 101, 139), faces):
                kit.icons[name](d, x + 15, floor - 19) if name else None
                x1 = x + 29
                d.rectangle([x, floor - 26, x1, floor], outline=ink)
                self.stall(d, x, x1, floor - 11, floor)
                if name:
                    kit.icons[name](d, x + 15, floor - 16)
                    d.rectangle([x, floor - 11, x1, floor], fill=(186, 128, 78), outline=ink)
                    for a, b in (((x + 2, floor - 9), (x1 - 2, floor - 2)), ((x + 2, floor - 2), (x1 - 2, floor - 9)), ((x + 1, floor - 10), (x1 - 1, floor - 10))):
                        d.line([a, b], fill=(228, 176, 116))
            self.straw(d, floor + 1, bottom)
            for name, x in cast:
                self.put(d, name, x, bottom - 2)

        def scene_especie_editor(self, d, bottom):
            self.barn(d, bottom, ('vaca', 'cabra', 'oveja', 'cerdo'), (('gallina', 14), ('ganadero', 32), ('horquilla', 46), ('fardo', 60), ('comedero', 116), ('pato', 134),
                                                                       ('conejo', 148), ('lechera', 162)))

        def scene_raza_editor(self, d, bottom):
            self.barn(d, bottom, ('vaca', 'ternero', 'vaca', 'ternero'), (('herradura', 14), ('ganadera', 32), ('gallina', 47), ('gallina_roja', 60), ('lechera', 114),
                                                                          ('jersey_pie', 132), ('fardo', 154)))

        def scene_gen_editor(self, d, bottom):
            self.barn(d, bottom, ('ternero', 'adn', 'adn', 'vaca'), (('nido', 14), ('veterinario', 32), ('frasquitos', 48), ('pollito', 62), ('ternero_pie', 114),
                                                                     ('conejo', 131), ('conejo', 144), ('fardo', 160)))

        def scene_alimento_editor(self, d, bottom):
            self.barn(d, bottom, ('vaca', 'saco_pienso', 'zanahoria', 'ternero'), (('saco_grano', 14), ('ganadero', 32), ('horquilla', 46), ('comedero', 60), ('fardo_rollo', 114),
                                                                                   ('fardo', 130), ('gallina', 146), ('saco_grano', 160)))

        def scene_enfermedad_editor(self, d, bottom):
            self.barn(d, bottom, ('oveja', 'bacilo', 'bacilo', 'vaca'), (('frasquitos', 15), ('veterinario', 34), ('maletin_vet', 50), ('cubo_volcado', 64), ('fardo', 114),
                                                                         ('gallina', 131), ('bacilo', 145), ('jarabe', 160)))

        def scene_vacuna_editor(self, d, bottom):
            self.barn(d, bottom, ('vaca', 'jeringa', 'jeringa', 'oveja'), (('maletin_vet', 15), ('veterinario', 32), ('frasquitos', 48), ('conejo', 63), ('ternero_pie', 114),
                                                                           ('fardo', 130), ('jeringa', 146), ('jarabe', 160)))

        def scene_medicina_editor(self, d, bottom):
            self.barn(d, bottom, ('ternero', 'jarabe', 'maletin_vet', 'cabra'), (('jarabe', 14), ('veterinario', 30), ('oveja', 46), ('frasquitos', 63), ('biberon', 112),
                                                                                 ('ternero_pie', 126), ('fardo', 143), ('jarabe', 160)))

        def wall(self, d, y0, y1):
            self.material(d, 4, y0, width - 5, y1)

        def frame_border(self, d, h):
            """Madera blanca de granero con herrajes."""
            kit.box(d, h, (232, 218, 188), (252, 246, 228), (176, 156, 122))
            for k in range(18, width - 16, 20):
                for y in (1, h - 3):
                    d.rectangle([k, y, k + 1, y + 1], fill=(118, 110, 106))
            for k in range(18, h - 16, 20):
                for x in (1, width - 3):
                    d.rectangle([x, k, x + 1, k + 1], fill=(118, 110, 106))
            kit.corners(d, h, 12, (150, 146, 150), (92, 88, 96))

    return Prado(), Establo()


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)

    kit = comunes.Kit('ranching', {}, rim=(176, 236, 112))
    kit.tools.PALETTE.update(PINKS)
    rows = comunes.even(SPRITES)
    kit.rows.update(rows)
    kit.icons.update({name: kit.tools.sprite(piece) for name, piece in rows.items()})

    from PIL import Image, ImageDraw
    chosen = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(chosen)
    d.rectangle([0, 0, 15, 15], outline=(88, 222, 96))
    d.rectangle([1, 1, 14, 14], outline=(40, 120, 52))
    d.rectangle([11, 11, 15, 15], fill=(88, 222, 96), outline=kit.ink)
    items = {'elegida': chosen, 'mercado': kit.plated('puesto_granja')}
    pages = {36: 'previous', 43: 'next'}
    # El pack.yml es el de los modelos del módulo.
    kit.write(MENUS, families(kit, kit.base(DARK_TITLE, STRIP, SHELF)), items, {
        'mis_animales': {45: 'previous', 50: 'mercado', 53: 'next'}, 'mercado_animales': {45: 'previous', 47: 'elegida', 53: 'next'},
        **{menu: {38: 'previous', 42: 'next'} for menu in ('cria', 'veterinaria', 'animales')},
        **{menu: pages for menu in MENUS if menu.endswith('_admin')}}, pack=False)


if __name__ == '__main__':
    main()
