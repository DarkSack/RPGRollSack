"""Fondos dibujados de los menús de RPGRoll-Crafting, dentro del pack del jar (namespace rpgroll_crafting).

Tres familias: «carpinteria» (el Crafting Studio: estaciones, recetas y mesa de crafteo), «calle» (la calle de los
oficios: yunque, pociones, amoladora, mapas, telar, combustibles y aldeanos) y «plano» (lo del jugador: el recetario y
la ventana de cada estación). Lo común está en tools/menus_comunes.py. Las casillas son las constantes de cada GUI: si
cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

La ventana de una estación tiene sus casillas donde diga su YAML, así que su fondo lleva todas iguales y tres marcas
sueltas (ingrediente, combustible y salida) que StationMenus coloca encima, casilla a casilla.

Desde la raíz del repo:

    python -I -B tools/crafting/menus.py
"""
import importlib.util
import json
from pathlib import Path

LIST36 = list(range(36))
PARTS = {40: 'mas', 44: 'volver'}
RESULT = ('cambiar', 'cofre', 'numeral')

MENUS = {
    'recetario': ('plano', 6, list(range(45)), {}, []),
    **{f'estacion_{rows}': ('plano', rows, list(range(rows * 9)), {}, []) for rows in range(1, 7)},
    'taller': ('carpinteria', 5, [], {11: 'engranaje', 12: 'mesa_crafteo', 13: 'llama', 14: 'horno', 15: 'yunque', 20: 'alambique',
                                      21: 'amoladora', 22: 'mapa', 23: 'pendon', 24: 'cara_aldeano', 40: 'cerrar'}, []),
    'estaciones_admin': ('carpinteria', 5, LIST36, PARTS, []),
    'recetas_admin': ('carpinteria', 5, LIST36, PARTS, []),
    'vanilla_admin': ('carpinteria', 5, LIST36, PARTS, []),
    'ingredientes': ('carpinteria', 5, LIST36, PARTS, []),
    'condiciones': ('carpinteria', 5, LIST36, PARTS, []),
    'combustibles_admin': ('calle', 5, LIST36, PARTS, []),
    'yunque_admin': ('calle', 5, LIST36, PARTS, []),
    'pociones_admin': ('calle', 5, LIST36, PARTS, []),
    'amoladora_admin': ('calle', 5, LIST36, PARTS, []),
    'cartografia_admin': ('calle', 5, LIST36, PARTS, []),
    'telar_admin': ('calle', 5, LIST36, PARTS, []),
    'aldeanos_admin': ('calle', 5, LIST36, PARTS, []),
    'estacion_editor': ('carpinteria', 5, [], {10: 'etiqueta', 13: 'cofre_abierto', 14: 'nivel', 15: 'rayo', 16: 'escudo', 19: 'llama', 20: 'embudo',
                                               22: 'cartel', 23: 'tomo', 40: 'volver', 44: 'papelera'}, [11, 12, 21, 24]),
    'receta_editor': ('carpinteria', 5, [], {10: 'etiqueta', 12: 'engranaje', 13: 'reloj', 14: 'llama', 19: 'experiencia', 20: 'monedas', 21: 'cambio',
                                             22: 'dado', 28: 'cambiar', 29: 'cofre', 30: 'numeral', 32: 'cesta', 33: 'candado', 40: 'volver',
                                             44: 'papelera'}, [11, 23]),
    'vanilla_editor': ('carpinteria', 6, [], {10: 'horno', 11: 'plano', 12: 'llave', 13: 'cesta', 14: 'pergamino', 15: 'lingote', 19: 'reloj',
                                              20: 'experiencia', 21: 'cambiar', 22: 'cofre', 23: 'numeral', 24: 'candado', 49: 'volver',
                                              53: 'papelera'}, []),
    'combustible_editor': ('calle', 5, [], {10: 'etiqueta', 12: 'saco_carbon', 15: 'reloj', 16: 'numeral', 40: 'volver', 44: 'papelera'}, [11, 13]),
    'yunque_editor': ('calle', 5, [], {11: 'yunque', 12: 'lingote', 14: 'cambiar', 15: 'cofre', 16: 'numeral', 21: 'experiencia', 23: 'candado',
                                       40: 'volver', 44: 'papelera'}, []),
    'pocion_editor': ('calle', 5, [], {11: 'frasco', 13: 'cambiar', 14: 'cofre', 15: 'numeral', 22: 'candado', 40: 'volver', 44: 'papelera'}, []),
    'amoladora_editor': ('calle', 5, [], {11: 'espada', 12: 'escudo', 14: 'cambiar', 15: 'cofre', 16: 'numeral', 22: 'candado', 40: 'volver',
                                          44: 'papelera'}, []),
    'cartografia_editor': ('calle', 5, [], {11: 'mapa', 12: 'rollos_mapa', 14: 'cambiar', 15: 'cofre', 16: 'numeral', 22: 'candado', 40: 'volver',
                                            44: 'papelera'}, []),
    'telar_editor': ('calle', 5, [], {10: 'pendon', 11: 'gotas', 12: 'emblema', 14: 'cambiar', 15: 'cofre', 16: 'numeral', 22: 'candado', 40: 'volver',
                                      44: 'papelera'}, []),
    'aldeano_editor': ('calle', 6, [], {10: 'etiqueta', 13: 'reintento', 14: 'experiencia', 19: 'cambiar', 20: 'gema', 21: 'numeral', 28: 'cambiar',
                                        29: 'cofre', 30: 'numeral', 31: 'candado', 32: 'estrella', 33: 'cambio', 34: 'monedas', 49: 'volver',
                                        53: 'papelera'}, [11, 15, 16, 22]),
}
DARK_TITLE = set(MENUS)

SPRITES = {
    # La gente de la calle.
    'carpintero': ['..rrrr...', '.rrrrrr..', '..ckck...', '..cbbc...', '.TTbbTT..', 'TTbbbbTTg', 'cTbyybTcg', '..bbbb..b', '..bbbb..b', '..BBBB...', '..B..B...', '.kk..kk..'],
    'tejedora': ['..PPPP...', '.PPPPPP..', '.PccccP..', '.Pckck...', '..cccc...', '.wrrrrw..', 'wwrwrwww.', 'cwrrrrwcp', '..rwrw.pp', '.rrrrrrpp', '.rwrwrwr.', 'rrrrrrrr.'],
    'cartografa': ['..NNNN...', 'NNNNNNNN.', '..occo...', '..kckc...', '..cccc...', '.NNyyNN..', 'NNNNNNNcc', 'cNNNNN.cr', '..NNNN.cc', '..NNNN...', '..B..B...', '..B..B...'],
    'carbonero': ['..dddd...', '.dddddd..', '..CkCk...', '..CddC...', '.rrddrr..', 'rrddddrrg', 'CrddddrCg', '..dddd..b', '..dddd..b', '..dddd...', '..k..k...', '.kk..kk..'],
    'aldeano': ['..cccc...', '..cccc...', '.kkkkkk..', '..nccn...', '..cCCc...', '..cCCc...', '.bbCCbb..', 'bbbBBbbb.', 'bBccccBb.', '.bBBBBb..', '.bbbbbb..', '.bbbbbb..', '.B....B..'],
    'cara_aldeano': ['.ccccccc.', 'ccccccccc', 'ckkkkkkkc', 'cwncccnwc', 'cccCCCccc', 'cccCCCccc', 'cccCCCccc', '.crCCCrc.', '...CCC...'],
    # La carpintería.
    'banco': ['.g..........y..', 'ggg..bb....yyy.', 'bbbbbbbbbbbbbbb', 'BbbBbbbbBbbbbBb', 'BBBBBBBBBBBBBBB', '.bB...bbb...bB.', '.bB...bYb...bB.', '.bB...bbb...bB.', '.bB.........bB.'],
    'tablones': ['...bbbbbbbbbb.', '..CBbbbbbbbbbB', '.CcCBBBBBBBBBB', '.bbbbbbbbbbbb.', 'CBbbbbbbbbbbbB', 'cCBBBBBBBBBBBB'],
    'serrucho': ['bb..........', 'bbbgggggggg.', 'b.bgwwwwwwgg', 'bbbggggggggg', '.b.d.d.d.d.d'],
    'garlopa': ['..bb....b...', '..bbb.gbb...', '.bbbbbgbbbb.', 'bbbbbbgbbbbb', 'BBBBBBBBBBBB'],
    'escuadra_t': ['ggggggggggg', 'gdgdgdgdgdg', '....ggg....', '....gdg....', '....ggg....', '....gdg....', '....ggg....', '....gdg....'],
    'taburete': ['bbbbbbb', 'BBBBBBB', '.b...b.', '.bBBBb.', '.b...b.', 'b.....b'],
    'prensa_banco': ['...g...', 'g..g..g', 'ggggggg', 'gG.d.Gg', 'gG.d.Gg', '.ddddd.', 'bbbbbbb'],
    # Los puestos.
    'telar_pie': ['b...........b', 'bbbbbbbbbbbbb', 'b.wcwcwcwcw.b', 'b.wcwcwcwcw.b', 'b.wcwcwcwcw.b', 'bbbbbbbbbbbbb', 'b.prprprprp.b', 'b.yyyyyyyyy.b', 'b.prprprprp.b', 'bbbbbbbbbbbbb',
                  'bB.........Bb', 'bB.........Bb'],
    'rollos_tela': ['.rrr.ttt.yyy.', 'rRrrttTtyYyyy', 'rrRrtTttyyYyy', 'rRrrttTtyYyyy', 'rrRrtTttyyYyy', 'rRrrttTtyYyyy', '.rrr.ttt.yyy.'],
    'ovillo': ['..rrrr..', '.rRrrRr.', 'rrrRRrrr', 'rRrrrrRr', 'rrRRRRrr', '.rrrrrr.', '..rrrr.w', '......w.'],
    'tapiz': ['bbbbbbbbb', '.rrrrrrr.', '.ryrrryr.', '.rryryrr.', '.rrryrrr.', '.rryryrr.', '.ryrrryr.', '.rrrrrrr.', '.r.r.r.r.'],
    'tapiz_azul': ['bbbbbbbbb', '.TTTTTTT.', '.TTTtTTT.', '.TTtwtTT.', '.TtwwwtT.', '.TTtwtTT.', '.TTTtTTT.', '.TTTTTTT.', '.T.T.T.T.'],
    'mapa_pared': ['bbbbbbbbbbbbbbb', '.ccccccccccccc.', '.cnncccccttttc.', '.cnnnncctttttc.', '.ccnnccttnnttc.', '.cccCrccnnnntc.', '.cCcccrcnnnccc.', '.ccctccrrcccrc.', '.ccctttccccrcc.',
                   '.ccccccccccccc.', 'bbbbbbbbbbbbbbb'],
    'rollos_mapa': ['.cc...cc.', 'cCCc.cCCc', '.ccccccc.', 'bccrccrcb', 'bccccccc' + 'b', 'bbbbbbbbb', 'bBbbbbbBb', 'bbbbbbbbb'],
    'saco_carbon': ['..dkd.kd..', '.kddkkddk.', '.cdkddkdc.', '.cccccccc.', 'ccccccccCC', 'cccdddccCC', 'cccdddccCC', 'cccccccCCC', '.CCCCCCCC.'],
    'carbon': ['.....dd....', '...dkkgd...', '..dgkddkd..', '.dkkdkkddk.', 'dkdgkddkgdk', 'kkkdkkkkdkk'],
    'brasero': ['...y..o...', '..oyo.yo..', '.oyyooyyo.', '.royyyyor.', 'dddddddddd', '.dGdddGdd.', '..dddddd..', '..d....d..', '.d......d.'],
    'puesto_gemas': ['nnccnnccnncc', 'nnccnnccnncc', '.n.c.n.c.n.c', '.b........b.', '.b.nn..y..b.', '.bnnnnrry.b.', 'bbbbbbbbbbbb', 'bBBBBBBBBBBb', 'bbbbbbbbbbbb'],
    'balda_pociones': ['.b..b...b..b.', '.c..c...c..c.', 'rrrttt.nnnppp', 'rwrtwt.nwnpwp', 'rrrttt.nnnppp', 'bbbbbbbbbbbbb', 'B...........B'],
}

SHELF = {
    'recetario': (('plano', 16), ('escuadra_t', 34), ('engranaje', 52), ('carpintero', 88), ('compas', 124), ('rollos_mapa', 141)),
    'estaciones_admin': (('tablones', 34), ('banco', 54), ('prensa_banco', 71), ('carpintero', 104), ('engranaje', 119)),
    'recetas_admin': (('banco', 35), ('garlopa', 53), ('tablones', 71), ('carpintero', 104), ('taburete', 119)),
    'vanilla_admin': (('mesa_crafteo', 32), ('horno', 47), ('tablones', 65), ('banco', 106), ('taburete', 122)),
    'ingredientes': (('cesta', 16), ('tablones', 33), ('lingotes', 50), ('saco_carbon', 66), ('carpintero', 104), ('cesta', 119)),
    'condiciones': (('candado', 14), ('pila_libros', 29), ('balanza', 46), ('escuadra_t', 65), ('carpintero', 104), ('reloj', 119)),
    'combustibles_admin': (('saco_carbon', 32), ('carbon', 48), ('brasero', 65), ('carbonero', 104), ('saco_carbon', 119)),
    'yunque_admin': (('yunquito', 33), ('lingotes', 49), ('barril_armas', 66), ('herrero', 104), ('yunquito', 119)),
    'pociones_admin': (('balda_pociones', 34), ('caldero', 53), ('matraz', 68), ('alquimista', 104), ('caldero', 119)),
    'amoladora_admin': (('amoladora', 33), ('barril_armas', 49), ('escudo_dragon', 65), ('guerrero', 104), ('amoladora', 120)),
    'cartografia_admin': (('globo', 32), ('rollos_mapa', 47), ('telescopio', 64), ('cartografa', 104), ('globo', 119)),
    'telar_admin': (('telar_pie', 34), ('rollos_tela', 53), ('ovillo', 69), ('tejedora', 104), ('rollos_tela', 121)),
    'aldeanos_admin': (('puesto_gemas', 34), ('barril', 51), ('cofre_joyas', 66), ('aldeano', 104), ('puesto_granja', 121)),
}
STRIP = {
    'carpinteria': (('garlopa', 86), ('taburete', 100), ('prensa_banco', 113), ('tablones', 128), ('garlopa', 144), ('taburete', 157)),
    'calle': (('barril', 85), ('saco_carbon', 98), ('farol', 111), ('barril', 124), ('rollos_mapa', 138), ('farol', 153)),
    'plano': (('engranaje', 86), ('compas', 100), ('lapiz', 113), ('engranaje', 127), ('compas', 141), ('lapiz', 155)),
}
# menú: (toldo, su otra raya, lo que cuelga de la pared, quién está abajo)
STALLS = {
    'combustible_editor': ((214, 104, 58), (246, 214, 160), (('farol', 15), ('horquilla', 161)),
                           (('saco_carbon', 15), ('carbon', 32), ('brasero', 49), ('carbonero', 65), ('carbon', 107), ('saco_carbon', 124), ('barril', 138))),
    'yunque_editor': ((92, 104, 132), (214, 220, 228), (('hacha_doble', 15), ('martillo', 161)),
                      (('barril_armas', 14), ('yunquito', 30), ('lingotes', 47), ('herrero', 63), ('fuelle', 107), ('escudo_dragon', 123), ('armadura_pie', 138))),
    'pocion_editor': ((126, 72, 172), (226, 206, 246), (('balda_pociones', 15), ('balda_pociones', 161)),
                      (('caldero', 15), ('pocion_verde', 31), ('alambique', 46), ('alquimista', 62), ('matraz', 106), ('barril', 121), ('caldero', 138))),
    'amoladora_editor': ((72, 142, 122), (220, 240, 216), (('espada_runica', 15), ('hacha_doble', 161)),
                         (('amoladora', 16), ('escudo_dragon', 32), ('armadura_pie', 47), ('guerrero', 62), ('barril_armas', 107), ('amoladora', 124), ('yelmo', 139))),
    'cartografia_editor': ((58, 124, 168), (234, 226, 196), (('mapa_pared', 15), ('mapa_pared', 161)),
                           (('globo', 15), ('rollos_mapa', 31), ('telescopio', 47), ('cartografa', 63), ('pila_libros', 107), ('globo', 122), ('rollos_mapa', 138))),
    'telar_editor': ((206, 74, 110), (250, 224, 214), (('tapiz', 15), ('tapiz_azul', 161)),
                     (('telar_pie', 16), ('ovillo', 33), ('rollos_tela', 49), ('tejedora', 65), ('ovillo', 104), ('rollos_tela', 120), ('taburete', 137))),
    'aldeano_editor': ((88, 156, 74), (246, 236, 196), (('farol', 15), ('campana', 161)),
                       (('puesto_gemas', 16), ('barril', 33), ('aldeano', 48), ('cofre_joyas', 63), ('gallina', 106), ('aldeano', 121), ('puesto_granja', 138))),
}


def families(kit, Base):
    ink, mix, width = kit.ink, kit.mix, kit.width

    class Carpinteria(Base):
        name = 'carpinteria'
        base, light, dark, edge = (190, 138, 88), (226, 178, 122), (140, 96, 60), (52, 32, 24)
        slot_fill, slot_shadow, slot_light = (92, 60, 42), (62, 40, 32), (232, 188, 136)
        plate, plate_edge = (246, 230, 200), (52, 32, 24)
        tile_face = (54, 36, 32)
        mark = (232, 126, 62)
        ground, shadow = (120, 78, 48), (62, 40, 30)

        def material(self, d, x0, y0, x1, y1):
            """Tablas de pino con su veta y sus nudos."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for r, y in enumerate(range(y0, y1 + 1, 9)):
                e = min(y + 8, y1)
                d.rectangle([x0, y, x1, e], fill=((190, 138, 88), (182, 130, 82), (198, 146, 95))[r % 3])
                d.line([(x0, y), (x1, y)], fill=self.dark)
                if e - y < 4:
                    continue
                for x in range(x0 + (r * 31) % 47, x1, 58):
                    d.line([(x, y), (x, e)], fill=self.dark)
                    d.point([(x - 2, y + 3), (min(x + 2, x1), y + 3)], fill=(110, 74, 48))
                for x in range(x0 + 6 + (r * 17) % 23, x1 - 12, 37):
                    d.line([(x, y + 3), (x + 9, y + 3)], fill=(172, 121, 75))
                    d.line([(x + 5, y + 6), (min(x + 13, x1), y + 6)], fill=(206, 156, 104))
                if r % 2 and e - y > 6:
                    k = x0 + (r * 53) % (x1 - x0 - 8)
                    d.rectangle([k, y + 3, k + 3, y + 5], fill=(150, 102, 62))
                    d.point([(k + 1, y + 4), (k + 2, y + 4)], fill=(108, 70, 44))

        def window(self, d, x0, y0, x1, y1):
            """La ventana del taller, con la mañana detrás."""
            d.rectangle([x0, y0, x1, y1], fill=(120, 78, 48), outline=ink)
            for y in range(y0 + 2, y1 - 1):
                d.line([(x0 + 2, y), (x1 - 2, y)], fill=mix((126, 196, 230), (250, 226, 176), (y - y0) / (y1 - y0)))
            d.polygon([(x0 + 2, y1 - 2), (x0 + 2, y1 - 6), (x0 + 8, y1 - 9), (x0 + 14, y1 - 5), (x1 - 2, y1 - 8), (x1 - 2, y1 - 2)], fill=(96, 158, 92))
            mx, my = (x0 + x1) // 2, (y0 + y1) // 2
            d.line([(mx, y0 + 1), (mx, y1 - 1)], fill=(120, 78, 48))
            d.line([(x0 + 1, my), (x1 - 1, my)], fill=(120, 78, 48))
            d.rectangle([x0 - 2, y1, x1 + 2, y1 + 2], fill=(160, 108, 66), outline=ink)

        def pegboard(self, d, x0, y0, x1, y1, tools):
            """El tablero con las herramientas colgadas."""
            d.rectangle([x0, y0, x1, y1], fill=(98, 132, 122), outline=ink)
            d.line([(x0 + 1, y0 + 1), (x1 - 1, y0 + 1)], fill=(134, 168, 154))
            for y in range(y0 + 4, y1 - 1, 4):
                for x in range(x0 + 4, x1 - 1, 4):
                    d.point((x, y), fill=(66, 96, 90))
            for name, x, y in tools:
                kit.icons[name](d, x, y)

        def floor(self, d, bottom, cast):
            y = bottom - 6
            d.rectangle([4, y, width - 5, bottom], fill=(134, 90, 56), outline=ink)
            d.line([(5, y + 1), (width - 6, y + 1)], fill=(186, 134, 88))
            for k in range(26):
                x = 6 + (k * 47) % (width - 14)
                d.line([(x, y + 3 + k % 3), (x + 1 + k % 2, y + 3 + k % 3)], fill=((236, 196, 140), (216, 168, 112))[k % 2])
            for name, x in cast:
                self.put(d, name, x, y + 1)

        def scene_taller(self, d, bottom):
            """El taller entero: ventana a un lado, herramientas al otro y el banco delante."""
            self.material(d, 4, 16, width - 5, bottom)
            self.window(d, 9, 21, 37, 50)
            self.pegboard(d, 138, 20, 167, 66, (('serrucho', 152, 28), ('martillo', 146, 42), ('escuadra_t', 159, 43), ('garlopa', 152, 58)))
            d.rectangle([8, 58, 38, 60], fill=(120, 78, 48), outline=ink)
            for name, x in (('tarro', 14), ('pila_libros', 23), ('tarro', 32)):
                self.put(d, name, x, 57)
            self.floor(d, bottom, (('tablones', 16), ('banco', 38), ('carpintero', 56), ('taburete', 69), ('prensa_banco', 106), ('engranaje', 119),
                                   ('horno', 134), ('yunquito', 154)))

        def scene_estacion_editor(self, d, bottom):
            self.material(d, 4, 16, width - 5, bottom)
            self.pegboard(d, 9, 18, 78, 34, (('serrucho', 20, 26), ('martillo', 38, 26), ('tenaza', 52, 26), ('garlopa', 67, 26)))
            self.window(d, 142, 36, 166, 66)
            self.blueprint(d, 12, 76, 60, 98)
            self.blueprint(d, 112, 76, 166, 98)
            self.floor(d, bottom, (('tablones', 16), ('prensa_banco', 32), ('engranaje', 46), ('carpintero', 62), ('banco', 110), ('taburete', 126)))

        def scene_receta_editor(self, d, bottom):
            self.material(d, 4, 16, width - 5, bottom)
            self.pegboard(d, 9, 18, 166, 33, (('serrucho', 22, 26), ('martillo', 40, 26), ('garlopa', 57, 26), ('tenaza', 74, 26), ('serrucho', 92, 26),
                                             ('garlopa', 112, 26), ('martillo', 129, 26), ('serrucho', 148, 26)))
            self.window(d, 118, 38, 164, 66)
            self.floor(d, bottom, (('banco', 17), ('tablones', 36), ('cesta', 52), ('carpintero', 66), ('lingotes', 106), ('taburete', 121), ('saco_carbon', 136)))

        def scene_vanilla_editor(self, d, bottom):
            self.material(d, 4, 16, width - 5, bottom)
            self.pegboard(d, 9, 18, 166, 33, (('garlopa', 22, 26), ('serrucho', 41, 26), ('tenaza', 58, 26), ('martillo', 74, 26), ('garlopa', 93, 26),
                                             ('serrucho', 112, 26), ('tenaza', 129, 26), ('garlopa', 146, 26)))
            self.window(d, 14, 76, 46, 104)
            self.window(d, 128, 76, 160, 104)
            self.blueprint(d, 56, 74, 118, 102)
            self.floor(d, bottom, (('mesa_crafteo', 14), ('horno', 29), ('banco', 47), ('carpintero', 66), ('tablones', 108), ('yunquito', 125), ('taburete', 139)))

        def blueprint(self, d, x0, y0, x1, y1):
            """Un plano clavado en la pared."""
            d.rectangle([x0, y0, x1, y1], fill=(46, 92, 148), outline=ink)
            for x in range(x0 + 5, x1, 6):
                d.line([(x, y0 + 1), (x, y1 - 1)], fill=(58, 108, 166))
            for y in range(y0 + 5, y1, 6):
                d.line([(x0 + 1, y), (x1 - 1, y)], fill=(58, 108, 166))
            mx, my = (x0 + x1) // 2, (y0 + y1) // 2
            pale = (214, 234, 246)
            d.rectangle([mx - 9, my - 5, mx + 9, my + 1], outline=pale)
            d.line([(mx - 8, my + 1), (mx - 8, my + 7)], fill=pale)
            d.line([(mx + 8, my + 1), (mx + 8, my + 7)], fill=pale)
            d.line([(mx - 9, my - 8), (mx + 9, my - 8)], fill=(250, 208, 96))
            for x, y in ((x0 + 1, y0 + 1), (x1 - 1, y0 + 1)):
                d.point((x, y), fill=(222, 68, 60))

        def wall(self, d, y0, y1):
            self.material(d, 4, y0, width - 5, y1)

        def frame_border(self, d, h):
            """Nogal ensamblado a cola de milano, con cantoneras de cobre viejo."""
            kit.box(d, h, (110, 68, 46), (166, 112, 76), (72, 42, 32))
            for k in range(16, width - 16, 10):
                for y in (1, h - 3):
                    d.rectangle([k, y, k + 3, y + 1], fill=(206, 154, 100))
            for k in range(16, h - 16, 10):
                for x in (1, width - 3):
                    d.rectangle([x, k, x + 1, k + 3], fill=(206, 154, 100))
            kit.corners(d, h, 14, (126, 206, 178), (62, 136, 122))

    class Calle(Base):
        name = 'calle'
        base, light, dark, edge = (222, 198, 160), (244, 226, 192), (176, 146, 112), (48, 32, 34)
        slot_fill, slot_shadow, slot_light = (82, 60, 62), (54, 38, 44), (240, 218, 180)
        plate, plate_edge = (248, 236, 212), (48, 32, 34)
        tile_face = (50, 34, 42)
        mark = (206, 74, 110)
        ground, shadow = (122, 116, 128), (58, 52, 66)

        def material(self, d, x0, y0, x1, y1):
            """Fachada encalada con entramado de vigas."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for k in range((x1 - x0) * (y1 - y0) // 26):
                x, y = x0 + (k * 7919 >> 3) % (x1 - x0 + 1), y0 + (k * 6151 >> 4) % (y1 - y0 + 1)
                d.point((x, y), fill=((206, 180, 142), (236, 214, 178))[k % 2])
            for x in range(x0 + 12, x1, 48):
                d.rectangle([x, y0, min(x + 4, x1), y1], fill=(112, 74, 56))
                d.line([(x, y0), (x, y1)], fill=(150, 104, 76))
                d.line([(min(x + 4, x1), y0), (min(x + 4, x1), y1)], fill=(74, 46, 42))

        def awning(self, d, y, one, two):
            """El toldo a rayas, con su fleco."""
            d.rectangle([4, y, width - 5, y + 2], fill=(112, 74, 56), outline=ink)
            for k, x in enumerate(range(5, width - 5, 8)):
                tone, e = (one, two)[k % 2], min(x + 7, width - 6)
                d.rectangle([x, y + 3, e, y + 12], fill=tone)
                d.line([(x, y + 3), (e, y + 3)], fill=mix(tone, kit.white, 0.35))
                d.line([(x, y + 10), (e, y + 10)], fill=mix(tone, ink, 0.25))
                if e - x > 3:
                    d.line([(x + 1, y + 13), (e - 1, y + 13)], fill=tone)
                    d.line([(x + 2, y + 14), (e - 2, y + 14)], fill=mix(tone, ink, 0.25))

        def cobbles(self, d, y0, y1):
            d.rectangle([4, y0, width - 5, y1], fill=self.ground, outline=self.shadow)
            for r, y in enumerate(range(y0 + 1, y1, 4)):
                for x in range(5 + (r % 2) * 4, width - 11, 8):
                    d.rectangle([x, y, x + 6, min(y + 2, y1 - 1)], fill=((142, 136, 146), (130, 124, 136), (152, 146, 152))[(x + r) % 3])
                    d.line([(x + 1, y), (x + 5, y)], fill=(170, 164, 168))

        def stall(self, d, bottom):
            """El puesto del menú: su toldo, lo que cuelga y quien atiende."""
            one, two, hung, cast = STALLS[self.menu]
            self.material(d, 4, 16, width - 5, bottom)
            self.awning(d, 16, one, two)
            top = bottom - 41
            d.rectangle([10, top, width - 11, top + 20], fill=(74, 50, 52), outline=ink)
            d.rectangle([12, top + 2, width - 13, top + 18], fill=mix(one, ink, 0.55))
            for y in range(top + 3, top + 18, 3):
                d.line([(13, y), (width - 14, y)], fill=mix(one, ink, 0.62))
            d.rectangle([8, top + 19, width - 9, top + 22], fill=(150, 104, 76), outline=ink)
            d.line([(9, top + 20), (width - 10, top + 20)], fill=(196, 146, 108))
            for name, x in hung:
                kit.icons[name](d, x, 52)
            goods = [name for name, _ in cast if len(kit.rows[name]) <= 12 and name not in PEOPLE]
            for k, x in enumerate((22, 40, 58, 118, 136, 154) if self.menu != 'aldeano_editor' else (46, 64, 88, 112, 130)):
                self.put(d, goods[(k * 2 + 1) % len(goods)], x, top + 18)
            self.cobbles(d, bottom - 7, bottom)
            for name, x in cast:
                self.put(d, name, x, bottom - 5)

        def decorate(self, d, rows, content):
            if self.menu in STALLS:
                self.stall(d, 17 + rows * 18 - 1)
                return
            super().decorate(d, rows, content)

        def wall(self, d, y0, y1):
            self.material(d, 4, y0, width - 5, y1)

        def frame_border(self, d, h):
            """Piedra de sillería con farolillos en las esquinas."""
            kit.box(d, h, (132, 126, 138), (178, 172, 180), (88, 82, 98))
            for k in range(14, width - 12, 12):
                for a, b in ((0, 3), (h - 4, h - 1)):
                    d.line([(k, a), (k, b)], fill=(70, 64, 80))
            for k in range(14, h - 12, 12):
                for a, b in ((0, 3), (width - 4, width - 1)):
                    d.line([(a, k), (b, k)], fill=(70, 64, 80))
            kit.corners(d, h, 13, (244, 178, 96), (170, 100, 56))

    class Plano(Base):
        name = 'plano'
        base, light, dark, edge = (44, 88, 146), (92, 146, 200), (30, 62, 112), (16, 26, 54)
        slot_fill, slot_shadow, slot_light = (28, 54, 98), (18, 36, 72), (110, 164, 212)
        plate, plate_edge = (226, 236, 242), (16, 26, 54)
        tile_face = (20, 38, 74)
        mark = (250, 208, 96)
        ground, shadow = (150, 100, 62), (22, 32, 58)

        def material(self, d, x0, y0, x1, y1):
            """Papel de plano: cuadrícula fina, y una línea más clara cada cinco."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for k, x in enumerate(range(x0 + 3, x1 + 1, 6)):
                d.line([(x, y0), (x, y1)], fill=(66, 116, 174) if k % 5 == 0 else (52, 99, 158))
            for k, y in enumerate(range(y0 + 3, y1 + 1, 6)):
                d.line([(x0, y), (x1, y)], fill=(66, 116, 174) if k % 5 == 0 else (52, 99, 158))

        def wall(self, d, y0, y1):
            self.material(d, 4, y0, width - 5, y1)

        def decorate(self, d, rows, content):
            if self.menu == 'recetario':
                super().decorate(d, rows, content)

        def frame_border(self, d, h):
            """Regla de latón con sus marcas."""
            kit.box(d, h, (206, 160, 84), (248, 216, 140), (142, 98, 50))
            for k in range(15, width - 13, 4):
                long = (k - 15) % 20 == 0
                d.line([(k, 1), (k, 2 if long else 1)], fill=(92, 60, 36))
                d.line([(k, h - 2), (k, h - 3 if long else h - 2)], fill=(92, 60, 36))
            for k in range(15, h - 13, 4):
                long = (k - 15) % 20 == 0
                d.line([(1, k), (2 if long else 1, k)], fill=(92, 60, 36))
                d.line([(width - 2, k), (width - 3 if long else width - 2, k)], fill=(92, 60, 36))
            kit.corners(d, h, 13, (222, 126, 82), (142, 68, 48))

    return Carpinteria(), Calle(), Plano()


PEOPLE = ('carbonero', 'herrero', 'alquimista', 'guerrero', 'cartografa', 'tejedora', 'aldeano', 'gallina')

# Las marcas de la ventana de una estación: (carácter base, filo, fondo, dibujo a media luz).
MARKS = {'ingrediente': (0xe010, (214, 234, 246), (36, 82, 122), 'cesta'), 'combustible': (0xe020, (244, 142, 50), (92, 50, 58), 'llama'),
         'salida': (0xe030, (250, 208, 96), (92, 84, 62), 'estrella')}


def marks(kit):
    """Una casilla de 18x18 por marca, y en cada fuente estacion_N un carácter por marca y fila y los saltos por columna."""
    from PIL import Image, ImageDraw
    tiles = {}
    for name, (_, edge, face, icon) in MARKS.items():
        tile = Image.new('RGBA', (18, 18), (*face, 255))
        d = ImageDraw.Draw(tile)
        ghost = kit.bare(kit.icons[icon])
        for x in range(16):
            for y in range(16):
                r, g, b, a = ghost.getpixel((x, y))
                if a:
                    tile.putpixel((x + 1, y + 1), (*kit.mix(face, (r, g, b), 0.4), 255))
        d.rectangle([0, 0, 17, 17], outline=edge)
        for k in range(5, 13):
            if name == 'ingrediente' and k % 4 < 2:
                d.point([(k, 0), (k, 17), (0, k), (17, k)], fill=face)
        d.rectangle([1, 1, 16, 16], outline=kit.mix(face, kit.ink, 0.45))
        tile.save(kit.out / 'textures' / 'menus' / f'marca_{name}.png')
        tiles[name] = tile
    for rows in range(1, 7):
        path = kit.out / 'font' / 'menus' / f'estacion_{rows}.json'
        font = json.loads(path.read_text(encoding='utf-8'))
        for name, (char, *_rest) in MARKS.items():
            for row in range(rows):
                font['providers'].append({'type': 'bitmap', 'file': f'{kit.ns}:menus/marca_{name}.png', 'height': 18,
                                          'ascent': kit.m.ASCENT - 17 - row * 18, 'chars': [chr(char + row)]})
        # Con el cursor en el título (x=8): ir a la columna y, tras dibujar 18 píxeles y su separación, volver.
        font['providers'].append({'type': 'space', 'advances': {
            **{chr(0xf810 + col): 7 + col * 18 - 8 for col in range(9)}, **{chr(0xf820 + col): -(7 + col * 18 - 8 + 19) for col in range(9)}}})
        kit.tools.write_json(path, font)
    return tiles


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)
    kit = comunes.Kit('crafting', SPRITES, rim=(104, 232, 214))
    # El segundo coste de un comercio a veces no está: sus tres botones van en el ítem, con su placa.
    items = {'coste_tipo': kit.plated('cambiar'), 'coste_valor': kit.plated('lingote'), 'coste_cantidad': kit.plated('numeral')}
    kit.write(MENUS, families(kit, kit.base(DARK_TITLE, STRIP, SHELF)), items, {
        'recetario': {45: 'previous', 53: 'next'}, 'estacion_editor': {21: 'on', 24: 'off'}, 'receta_editor': {23: 'on'},
        'combustible_editor': {13: 'off'}, 'aldeano_editor': {15: 'on', 16: 'off', 22: 'on', 23: 'coste_tipo', 24: 'coste_valor', 25: 'coste_cantidad'},
        **{menu: {36: 'previous', 43: 'next'} for menu in MENUS if menu.endswith('_admin')}})
    tiles = marks(kit)
    # La forja de hierro de fábrica, como la ve el jugador.
    from PIL import Image
    forge = Image.open(kit.out / 'textures' / 'menus' / 'estacion_3.png').convert('RGBA')
    for slot, name in {0: 'ingrediente', 1: 'ingrediente', 2: 'ingrediente', 3: 'ingrediente', 9: 'combustible', 26: 'salida'}.items():
        forge.alpha_composite(tiles[name], (7 + slot % 9 * 18, 17 + slot // 9 * 18))
    forge.resize((forge.width * 3, forge.height * 3), Image.NEAREST).save(comunes.ROOT / 'docs' / 'crafting' / 'arte' / 'forja.png')


if __name__ == '__main__':
    main()
