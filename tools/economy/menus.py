"""Fondos dibujados de los menús de RPGRoll-Economy, dentro del pack del jar (namespace rpgroll_economy).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Extras, con
cinco familias propias: «bazar» (la tienda del servidor, las de jugadores y el comprador), «sala» (la Casa de Subastas),
«banco», «empresa» y «ceca» (el Economy Studio: papel de billete). `menus.pack: auto` los usa donde haya
SackResourcePack.

La placa del título es oscura donde el título va en dorado y del gris de un cofre en los demás (DARK_TITLE).
Las casillas son las constantes de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).
Lo que cambia con el menú abierto va en un ítem: flechas, interruptores, la caja de recogida y el botón de vender.

Desde la raíz del repo:

    python -I tools/economy/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import math
import sys
from pathlib import Path

NS = 'rpgroll_economy'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'economy' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

PAGE = list(range(45))
LIST = list(range(36))
EDIT_LIST = {40: 'mas', 44: 'volver'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'tienda': ('bazar', 6, PAGE, {49: 'monedas', 53: 'cerrar'}, []),
    'tienda_categoria': ('bazar', 6, PAGE, {45: 'volver', 49: 'monedas', 53: 'cerrar'}, []),
    'tiendas_lista': ('bazar', 5, LIST, {40: 'puesto', 44: 'cerrar'}, []),
    'tienda_jugador': ('bazar', 5, LIST, {44: 'volver'}, []),
    'tienda_gestion': ('bazar', 5, LIST, {39: 'surtir', 40: 'etiqueta', 44: 'volver'}, [41]),
    'comprador': ('bazar', 6, PAGE, {45: 'cerrar', 53: 'ayuda'}, [49]),
    'subastas': ('sala', 6, PAGE, {47: 'orden', 48: 'lupa', 49: 'mazo', 50: 'libro', 52: 'cerrar'}, [46, 51]),
    'subastas_mias': ('sala', 6, PAGE, {49: 'volver'}, []),
    'subastas_cobrar': ('sala', 6, PAGE, {48: 'volver', 50: 'recoger'}, []),
    'subastas_confirmar': ('sala', 3, [], {11: 'si', 15: 'cerrar'}, [13]),
    'banco': ('banco', 5, LIST, {40: 'mas', 44: 'cerrar'}, []),
    'banco_cuenta': ('banco', 3, [], {10: 'ingresar', 11: 'sacar', 13: 'pagare', 14: 'pagar', 16: 'etiqueta',
                                      22: 'volver'}, []),
    'empresas': ('empresa', 5, LIST, {40: 'mas', 44: 'cerrar'}, []),
    'empresa': ('empresa', 3, [], {10: 'ingresar', 11: 'sacar', 13: 'contratar', 14: 'despedir', 15: 'nomina',
                                   21: 'dinamita', 22: 'volver'}, []),
    'estudio': ('ceca', 3, [], {11: 'monedas', 13: 'grafica', 15: 'impuesto', 22: 'cerrar'}, []),
    'monedas': ('ceca', 5, LIST, EDIT_LIST, []),
    'moneda': ('ceca', 5, [], {10: 'etiqueta', 11: 'simbolo', 12: 'decimales', 14: 'paleta', 19: 'minimo', 20: 'maximo',
                               21: 'llave', 22: 'cambio', 31: 'papelera', 40: 'volver'}, [13, 23]),
    'mercado': ('ceca', 5, LIST, EDIT_LIST, []),
    'producto': ('ceca', 5, [], {10: 'etiqueta', 12: 'monedas', 13: 'carpeta', 19: 'precio', 20: 'minimo',
                                 21: 'maximo', 22: 'oferta', 23: 'demanda', 24: 'rayo', 25: 'reintento', 31: 'papelera',
                                 40: 'volver'}, [11]),
    'impuestos': ('ceca', 5, LIST, EDIT_LIST, []),
    'impuesto': ('ceca', 5, [], {10: 'etiqueta', 11: 'cambio', 12: 'porciento', 13: 'pergamino', 31: 'papelera',
                                 40: 'volver'}, [14]),
}

# Títulos en dorado: sobre el gris de un cofre no se leen.
DARK_TITLE = {'tiendas_lista', 'subastas', 'subastas_mias', 'subastas_cobrar', 'banco', 'empresas', 'estudio', 'monedas',
              'moneda', 'mercado', 'producto', 'impuestos', 'impuesto'}

# Piezas a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    # Botones.
    'puesto': ['.rrwwrrwwrr..', 'rrrwwrrwwrrr.', 'rrrwwrrwwrrr.', 'RR.gg.RR.ggR.', '.b.........b.', '.b..oo.n...b.',
               '.b.oooonnn.b.', 'bbbbbbbbbbbbb', 'bBBbBBBbBBBbB', 'bBBbBBBbBBBbB', 'bbbbbbbbbbbbb', '.B.........B.'],
    'surtir': ['.....nnn.....', '.....nnn.....', '.....nnn.....', '...nnnnnnn...', '....nnnnn....', '.....nnn.....',
               'b.....n.....b', 'bb.........bb', 'bcbbbbbbbbbcb', 'bbBBBBBBBBBbb', 'bcbbbbbbbbbcb', '.BBBBBBBBBBB.'],
    'orden': ['...t.........', '..ttt..wwwwww', '.ttttt.......', '...t...wwwww.', '...t.........', '...t...wwww..',
              '...t.........', '...t...www...', '.TTTTT.......', '..TTT..ww....', '...T.........'],
    'mazo': ['....bb.......', '...bbbb......', '..bbbbYy.....', '.YbbbYybb....', '.yYbYybbbb...', '..yYybbbbB...',
             '...YbbbbBB...', '....bbbBcc...', '.....BB.ccc..', '.........ccc.', 'BBBBBBB...ccc', 'bbbbbbbb...cC'],
    'recoger': ['.....y.y.....', '......y......', '.....nnn.....', '...nnnnnnn...', '....nnnnn....', '.b...nnn...b.',
                '.bb...n...bb.', '.bbbbb.bbbbb.', '.byYbbbbbyYb.', '.BBBBBBBBBBB.', '.byYbbbbbyYb.', '.BBBBBBBBBBB.'],
    'ingresar': ['.....nnn.....', '.....nnn.....', '...nnnnnnn...', '....nnnnn....', '.....nnn.....', '......n......',
                 '...yyyyyyy...', '..ywyyyyyyY..', '..yyyyyyyyY..', '..YYYYYYYYY..', '..ywyyyyyyY..', '...YYYYYYY...'],
    'sacar': ['......r......', '.....rrr.....', '....rrrrr....', '...rrrrrrr...', '.....rrr.....', '.....RRR.....',
              '...yyyyyyy...', '..ywyyyyyyY..', '..yyyyyyyyY..', '..YYYYYYYYY..', '..ywyyyyyyY..', '...YYYYYYY...'],
    'pagare': ['ccccccccc....', 'cBBBBBBcC....', 'cccccccccC...', 'cBBBBcccc....', 'ccccccccc....', 'cBBBcyyyyy...',
               'cccccywyyyY..', 'cBBcyyyYyyyY.', 'ccccyyYYYyyY.', 'CCCCyyyYyyyY.', '.....yyyyyY..', '......YYYY...'],
    'pagar': ['..nnnnnnnnnn.', '.nNNNNNNNNNn.', '.nNwwnnnwwNn.', '.nNwnyyynwNn.', '.nNnnyYynnNn.', '.nNwnyyynwNn.',
              '.nNwwnnnwwNn.', '.nNNNNNNNNNn.', '..nnnnnnnnnn.', 'cc.........cc', '.cccccccccc..', '..CCCCCCC....'],
    'contratar': ['...bbbb......', '..bbbbbb.....', '..bcccccb....', '..ckcckc.....', '..cccccc.....', '...cccc...n..',
                  '..tttttt..n..', '.ttttttttnnnn', '.ttttttttnnnn', '.ct tttc..n..'.replace(' ', 't'), '..TTTTT...n..',
                  '..T...T......'],
    'despedir': ['...bbbb......', '..bbbbbb.....', '..bcccccb....', '..ckcckc.....', '..cccccc.....', '...cccc......',
                 '..GGGGGG.r..r', '.GGGGGGGGrrrr', '.GGGGGGGG.rr.', '.cGGGGGc.rrrr', '..ddddd..r..r', '..d...d......'],
    'nomina': ['....b..b.....', '.....bb......', '....BBBB.....', '...cccccc....', '..cccyyccc...', '.cccycccccc..',
               '.ccccyycccc..', '.cccccyyccC..', '.ccccyycccC..', '.cccccccccC..', '..CCCCCCCC...'],
    'dinamita': ['.........yo..', '........y.o..', '.......b.....', '......b......', '.rrrRrrrRrrr.', '.rwrRrwrRrwr.',
                 '.cccccccccccc'[:13], '.ckkkckkckkc.', '.cckcckkkkc..', '.rwrRrwrRrwr.', '.rrrRrrrRrrr.', '.RRRRRRRRRRR.'],
    'grafica': ['g............', 'g.........nn.', 'g........nnn.', 'g..r....n.nn.', 'g.rrr..n..n..', 'g.rRr.nn.....',
                'g..R..nn..tt.', 'g....tt...tt.', 'g.tt.tt...tt.', 'g.tt.tt...tt.', 'ggggggggggggg'],
    'impuesto': ['.ccccccccc...', '.cBBBBBBBcC..', '.ccccccccc...', '.cBBBBBccc...', '.ccccccccc...', '.cBBBcrrrrr..',
                 '.ccccrwrrwr..', '.cBBcrrrwrr..', '.ccccrrwrrr..', '.CCCCrwrrwr..', '.....rrrrr...', '.....R...R...'],
    'simbolo': ['....YYYYY....', '..YYyyyyyYY..', '..YyywwwyyY..', '.YyywywyyyyY.', '.YyywywyyyyY.', '.YyyywwwyyyY.',
                '.YyyyywywyyY.', '.YyyyywywyyY.', '..YywwwwyyY..', '..YYyywyyYY..', '....YYYYY....'],
    'decimales': ['.............', '.............', '....www..www.', '....w.w..w.w.', '....w.w..w.w.', '....w.w..w.w.',
                  '....w.w..w.w.', 'yy..www..www.', 'yy...........', '....tttttttt.', '.............'],
    'cambio': ['.......yyy...', '......ywyyY..', '.nn...yyyyY..', 'nnnnn.YyyYY..', '.nn....YYY...', '.............',
               '...ggg....rr.', '..gwggG.rrrrr', '..ggggG...rr.', '..GggGG......', '...GGG.......'],
    'papelera': ['....ggggg....', '.ggggggggggg.', '.GGGGGGGGGGG.', '..wgggggggG..', '..wgGgGgGgG..', '..wgGgGgGgG..',
                 '..wgGgGgGgG..', '..wgGgGgGgG..', '..wgGgGgGgG..', '..wgggggggG..', '...GGGGGGG...'],
    'precio': ['.......nnnnn.', '......nnnnn..'.ljust(13, '.'), '.....nnnnn.n.', '....nnnnn..n.', '...nnnyn.nnn.',
               '..nnnyynnnn..', '.nnnynnnnn...', 'nnnnnynnn....', '.nnyynnn.....', '..nynnn......', '...nnn.......',
               '....N........'],
    'oferta': ['..y..y..y....', '.yyy.y.yyy...', '..yy.y.yy....', '.y.yyyyy.y...', '..yyyyyyy....', '....yYy......',
               '..CcccccccC..', '.cccccccccC..', '.ccbbbbbccC..', '.ccbcccbccC..', '.ccbbbbbccC..', '..CCCCCCCC...'],
    'demanda': ['gg...........', '..g..........', '..gttttttttt.', '..gtwtwtwtwt.', '..gttttttttt.', '...gtwtwtwt..',
                '...gttttttt..', '....g........', '...ggggggggg.', '....G.....G..', '...GkG...GkG.', '....G.....G..'],
    'porciento': ['.yyy......y..', 'yyyyy....yy..', 'yy.yy...yy...', 'yyyyy..yy....', '.yyy..yy.....', '.....yy......',
                  '....yy..YYY..', '...yy..YYYYY.', '..yy...YY.YY.', '.yy....YYYYY.', '.y......YYY..'],
    'emerald_on': ['.....nnn.....', '....nwnnn....', '...nwwnnnn...', '..nwwnnnnnN..', '..nwnnnnnnN..', '..nnnnnnnNN..',
                   '..nnnnnnNNN..', '..nnnnnnNNN..', '...nnnnNNN...', '....nnNNN....', '.....NNN.....'],
    # El bazar.
    'manzanas': ['..rr..rr..rr..', '.rwrRrwrRrwrR.', '.rrrRrrrRrrrR.', 'bbbbbbbbbbbbbb', 'BbBBBbBBBBbBBB', 'bbbbbbbbbbbbbb',
                 'BbBBBbBBBBbBBB'],
    'naranjas': ['..oo..oo..oo..', '.owoRowoRowoR.', '.oooRoooRoooR.', 'bbbbbbbbbbbbbb', 'BbBBBbBBBBbBBB', 'bbbbbbbbbbbbbb',
                 'BbBBBbBBBBbBBB'],
    'barril': ['..bbbbbb..', '.bbBbbBbb.', 'GGGGGGGGGG', 'bbbBbbBbbB', 'bbbBbbBbbB', 'bbbBbbBbbB', 'GGGGGGGGGG', '.bbBbbBbB.',
               '..BBBBBB..'],
    'vasija': ['..ttttt..', '...ttt...', '..ttttt..', '.ttwttTT.', 'ttwtttTTT', 'cccccccCC', 'ttttttTTT', '.tttttTT.', '..TTTTT..'],
    'pan': ['....oooooo..', '..oocoocooR.', '.ooocoocoooR', 'ooooooooooRR', 'RRRRRRRRRRR.'],
    'queso': ['......yyy..', '...yyyyyyy.', 'yyyyyyyyyyY', 'yyYyyyyYyyY', 'yyyyyYyyyyY', 'YYYYYYYYYYY'],
    'pescado': ['..tttt...t', '.tttttt.tt', 'tkttTttTt.', 'twttttt.tt', '.wwwww...t'],
    'balanza': ['.....y.....', '..yyyyyyy..', '.y...y...y.', 'y.y..y..y.y', 'y.y..y..y.y', 'yyy..y..yyy', '.Y...y...Y.',
                '.....y.....', '...YYYYY...', '..YYYYYYY..'],
    'farol': ['...dd...', '..dddd..', '.dyyyyd.', '.dywwyd.', '.dywwyd.', '.dyyyyd.', '..dddd..'],
    'saco_grano': ['...bb....', '..cccc...', '.yyyyyy..', 'cyyyyyyC.', 'ccccccccC', 'ccBBBBccC', 'ccccccccC', '.CCCCCCC.'],
    # La sala de subastas.
    'busto': ['...www...', '..wwwwg..', '..wkwkg..', '..wwwwg..', '...wwg...', '..wwwwg..', '.wwwwwgg.', '..GGGGG..', '...gGg...',
              '...gGg...', '..ggGGG..'],
    'jarron': ['...pp...', '...pp...', '..pppP..', '.pywypP.', 'ppyyypPP', 'pppppppP', '.ppppPP.', '..pppP..', '..YYYY..'],
    'lienzo': ['YyyyyyyyyyY', 'yttttttwwty', 'yttyyttttty', 'yttyyttgtty', 'yttttggggty', 'ytnnnnnnnny', 'yNnnNnnnNny',
               'YyyyyyyyyyY', '...b...b...', '..b.....b..', '.b.......b.'],
    'atril': ['...bb.....', '..bbYb....', '...Bbcc...', '.....bcc..', '.bbbbbbbb.', 'bbbbbbbbbB', '.bBBBBBB..', '.bByyBBB..',
              '.bByyBBB..', '.bBBBBBB..', 'bbbbbbbbbB'],
    'candelabro': ['y..y..y', 'o..o..o', 'c..c..c', 'c..c..c', 'YYYYYYY', '...Y...', '...Y...', '...Y...', '...Y...', '.YYYYY.'],
    # El banco.
    'pila': ['.yyyyy.', 'ywyyyyY', 'YYYYYYY', 'ywyyyyY', 'YYYYYYY', 'ywyyyyY', 'YYYYYYY', 'ywyyyyY', '.YYYYY.'],
    'pilita': ['.yyyyy.', 'ywyyyyY', 'YYYYYYY', 'ywyyyyY', '.YYYYY.'],
    'caja_fuerte': ['ddddddddddddd', 'dGGGGGGGGGGGd', 'dGgggggggggGd', 'dGggggYYgggGd', 'dGgggYyyYggGd', 'dGgggYyyYgkGd',
                    'dGggggYYggkGd', 'dGgggggggggGd', 'dGGGGGGGGGGGd', 'ddddddddddddd', '.dd.......dd.'],
    'oro': ['....yyyyyy...', '...ywyyyyyY..', '..yyyyyyyyyY.', '.yyyyyyYyyyyy', 'ywyyyyYywyyyy', 'YYYYYYYYYYYYY'],
    'moneda': ['.yyy.', 'yywyY', 'yyyyY', 'yyyYY', '.YYY.'],
    'llavecilla': ['.yy......', 'y..yyyyyy', 'y..Y.Y..Y', '.YY..Y..Y'],
    'billetito': ['nnnnnnnnn', 'nwnyyynwn', 'nnnyyynnn', 'NNNNNNNNN'],
    # La empresa.
    'maletin': ['....ddd....', '....d.d....', 'bbbbbbbbbbb', 'bbbbbbbbbbB', 'BBBByyBBBBB', 'bbbbyybbbbB', 'bbbbbbbbbbB',
                'BBBBBBBBBBB'],
    'sello': ['..bbb..', '..bbb..', '...b...', '...b...', '.bbbbb.', 'BBBBBBB', 'rrrrrrr'],
    'archivo': ['gggggggg', 'gGGGGGGg', 'gGGwwGGg', 'gggggggg', 'gGGGGGGg', 'gGGwwGGg', 'gggggggg', 'gGGGGGGg', 'gGGwwGGg',
                'gggggggg'],
    'maceta': ['..n...n..', '.nnn.nnn.', 'nnNnnnNnn', '.nnnNnnn.', '..nnnnn..', '...nNn...', '.ooooooR.', '..oooRR..', '..oooRR..'],
    'papeles': ['.wwwwwww.', 'wBBBBBwg.', 'wwwwwwwwg', 'wwwwwwwwg', '.gggggggg'],
    'taza': ['..g.g..', '.g.g...', 'wwwwww.', 'wwwwwgw', 'wwwwwgw', 'wwwwgw.', '.wwgg..'],
    # La ceca.
    'troquel': ['...ddd...', '...dgd...', '..ddddd..', '.gggggggG'[:9], '...dGd...', '...dGd...', '...yyy...', '.GGGGGGG.',
                'dddddddddd'[:9]],
    'tintero': ['.....ww.', '....www.', '...www..', '...ww...', '..kw....', '.kkkkk..', 'kpppppk.', 'kPPPPPk.', '.kkkkk..'],
    'plancha': ['GGGGGGGGGGG', 'GgggggggggG', 'GgnnnnnnngG', 'GgnwnynwngG', 'GgnnnnnnngG', 'GgggggggggG', 'GGGGGGGGGGG'],
    'fajo': ['.nnnnnnnnn.', 'nnnncccnnnN', 'nwnncccnnwN', 'nnnncccnnnN', 'NNNNCCCNNNN', '.NNNCCCNNN.'],
    'sellito': ['..rrr..', '.rwrwr.', 'rrrwrrR', 'rrwrrrR', '.wrrwR.', '..RRR..'],
    'hucha': ['....y......', '..pppppp...', '.pppppppp.p', 'ppkppppppp.', 'pppppppppP.', '.ppppppppP.', '..pppppPP..', '..p.p.P.P..'],
}
SPRITES['hucha'] = [r.replace('p', 'r').replace('P', 'R') for r in SPRITES['hucha']]
SPRITES['caja'] = ['.............', '.bbbbbbbbbbb.', 'bbbbbbbbbbbbb', 'bYbbbbbbbbbYb', 'BBBBBBBBBBBBB', 'kkkkkyyykkkkk',
                   'bbbbbyYybbbbb', 'bYbbbyyybbbYb', 'bYbbbbbbbbbYb', 'bYbbbbbbbbbYb', 'BBBBBBBBBBBBB']
SPRITES['caja_llena'] = ['...t..y...n..', '..ttt.yy.nnn.', '.bttbbyybnnb.', 'bbttbyyybnnbb', 'kkkkkkkkkkkkk', 'bbbbbyyybbbbb',
                         'bYbbbyYybbbYb', 'bYbbbyyybbbYb', 'bYbbbbbbbbbYb', 'bYbbbbbbbbbYb', 'BBBBBBBBBBBBB']
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}

# Lo que hay en la fila de los botones: (pieza, x del centro). Las casillas con botón o flecha se dejan libres.
SHELF = {
    'tienda': (('barril', 13), ('manzanas', 29), ('pan', 47), ('vasija', 66), ('naranjas', 107), ('queso', 125),
               ('saco_grano', 141)),
    'tienda_categoria': (('manzanas', 36), ('barril', 53), ('vasija', 124), ('naranjas', 141)),
    'tiendas_lista': (('manzanas', 16), ('balanza', 34), ('vasija', 50), ('barril', 66), ('naranjas', 109), ('pan', 127),
                      ('saco_grano', 143)),
    'tienda_jugador': (('barril', 13), ('manzanas', 29), ('pan', 47), ('vasija', 63), ('balanza', 80), ('naranjas', 98),
                       ('queso', 116), ('saco_grano', 130), ('barril', 143)),
    'tienda_gestion': (('barril', 13), ('manzanas', 30), ('vasija', 48), ('naranjas', 126), ('saco_grano', 143)),
    'comprador': (('balanza', 35), ('saco_grano', 51), ('pila', 66), ('pila', 107), ('cofre', 124), ('oro', 142)),
    'subastas_mias': (('candelabro', 32), ('lienzo', 48), ('busto', 66), ('jarron', 108), ('lienzo', 125),
                      ('candelabro', 142)),
    'subastas_cobrar': (('jarron', 34), ('lienzo', 52), ('atril', 88), ('busto', 125), ('candelabro', 142)),
    'banco': (('caja_fuerte', 16), ('pila', 32), ('pilita', 41), ('oro', 57), ('moneda', 71), ('balanza', 107),
              ('pila', 121), ('pila', 131), ('pilita', 142)),
    'empresas': (('archivo', 13), ('maceta', 26), ('maletin', 41), ('papeles', 56), ('taza', 69), ('sello', 105),
                 ('papeles', 116), ('maletin', 129), ('maceta', 143)),
    'monedas': (('troquel', 14), ('pila', 27), ('pilita', 36), ('moneda', 45), ('plancha', 60), ('tintero', 108),
                ('fajo', 123), ('pila', 140)),
    'mercado': (('saco_grano', 14), ('pescado', 29), ('manzanas', 47), ('balanza', 67), ('barril', 109),
                ('naranjas', 125), ('queso', 142)),
    'impuestos': (('sellito', 13), ('papeles', 26), ('fajo', 42), ('hucha', 60), ('tintero', 108), ('cofre', 123),
                  ('sellito', 141)),
}
# Lo que asoma a la derecha de «Inventario», hasta 9 píxeles de alto.
STRIP = {
    'bazar': (('pescado', 86), ('moneda', 100), ('farol', 113), ('pescado', 128), ('moneda', 142), ('farol', 155)),
    'sala': (('moneda', 84), ('llavecilla', 97), ('billetito', 112), ('moneda', 125), ('llavecilla', 138), ('billetito', 153)),
    'banco': (('pilita', 85), ('billetito', 99), ('llavecilla', 114), ('pilita', 128), ('billetito', 142), ('llavecilla', 157)),
    'empresa': (('papeles', 86), ('sello', 101), ('taza', 114), ('papeles', 128), ('sello', 143), ('taza', 156)),
    'ceca': (('moneda', 84), ('fajo', 98), ('sellito', 113), ('moneda', 125), ('fajo', 139), ('sellito', 154)),
}


def families(m, mj, tools, others):
    """Las familias. Van en una función porque heredan del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    rim = (238, 198, 106)  # el filo de las placas: MenuArtTest lo busca, así que no se usa en nada más
    gold, gold_light, gold_dark = (230, 186, 92), (255, 232, 160), (150, 98, 40)
    rows_by_name = {k: v for source in (*others, SPRITES) for k, v in source.items()}
    icons = {name: tools.sprite(rows) for name, rows in rows_by_name.items()}
    mj.ICONS.update({name: icons[name] for _, _, _, buttons, _ in MENUS.values() for name in buttons.values()
                     if name in icons})
    mj.ICON_COLORS.update({'papelera': (232, 64, 64), 'dinamita': (232, 64, 64)})

    def box(d, h, face, light, dark):
        """Marco de 4 píxeles con su bisel."""
        w = width - 1
        for area in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
            d.rectangle(area, fill=face, outline=ink)
        d.line([(1, 1), (w - 1, 1)], fill=light)
        d.line([(1, 1), (1, h - 2)], fill=light)
        d.line([(1, h - 2), (w - 1, h - 2)], fill=dark)
        d.line([(w - 1, 1), (w - 1, h - 2)], fill=dark)

    def corners(d, h, size, light, dark):
        w = width - 1
        for x, y, sx, sy in ((0, 0, 1, 1), (w, 0, -1, 1), (0, h - 1, 1, -1), (w, h - 1, -1, -1)):
            for k in range(size):
                for t in range(4):
                    tone = ink if t in (0, 3) or k == size - 1 else light if t == 1 else dark
                    d.point((x + sx * k, y + sy * t), fill=tone)
                    d.point((x + sx * t, y + sy * k), fill=tone)

    class Base(mj.Family):
        menu = ''
        accent = tile_rim = rim
        mark = (222, 68, 60)       # el filo de la placa del título
        ground = (90, 60, 40)      # la balda de la fila de botones
        shadow = (50, 34, 26)

        def pill(self, d, x1):
            face = (44, 34, 36) if self.menu in DARK_TITLE else (200, 198, 194)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.35))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.3))
            d.rectangle([5, 5, 6, 14], fill=self.mark)

        def put(self, d, name, x, base):
            """Apoya la pieza en `base`."""
            rows = rows_by_name[name]
            half = len(rows[0]) // 2
            d.line([(x - half, base + 1), (x + half, base + 1)], fill=self.shadow)
            icons[name](d, x, base - len(rows) + len(rows) // 2)

        def fill(self, d, x0, y0, x1, y1):
            self.material(d, x0, y0, x1, y1)
            if y0 > 1:
                for name, x in STRIP[self.name]:
                    self.put(d, name, x, y0 + 9)

        def wall(self, d, y0, y1):
            """La pared de la fila de botones."""

        def decorate(self, d, rows, content):
            last = 17 + (rows - 1) * 18
            scene = getattr(self, 'scene_' + self.menu, None)
            if scene:
                scene(d, last + 17)
                return
            self.wall(d, last, last + 17)
            d.rectangle([4, last + 14, width - 5, last + 17], fill=self.ground)
            d.line([(4, last + 14), (width - 5, last + 14)], fill=mix(self.ground, white, 0.3))
            d.line([(4, last + 17), (width - 5, last + 17)], fill=self.shadow)
            for name, x in SHELF.get(self.menu, ()):
                self.put(d, name, x, last + 14)

    class Bazar(Base):
        name = 'bazar'
        base, light, dark, edge = (176, 124, 78), (214, 164, 108), (122, 80, 48), (44, 26, 22)
        slot_fill, slot_shadow, slot_light = (70, 46, 40), (44, 28, 26), (190, 142, 96)
        plate, plate_edge = (238, 220, 178), (44, 26, 22)
        tile_face = (58, 38, 36)
        ground, shadow = (142, 92, 54), (84, 52, 32)

        def material(self, d, x0, y0, x1, y1):
            for y in range(y0, y1 + 1):
                k = (y - y0) // 8
                face = ((176, 124, 78), (168, 116, 72), (182, 130, 84))[k % 3]
                d.line([(x0, y), (x1, y)], fill=self.dark if (y - y0) % 8 == 7 else face)
            for k, y in enumerate(range(y0, y1 - 6, 8)):
                for x in range(x0 + 17 + k * 31 % 59, x1 - 2, 59):
                    d.line([(x, y), (x, y + 6)], fill=self.dark)
                    d.point([(x - 2, y + 1), (x + 2, y + 1), (x - 2, y + 5), (x + 2, y + 5)], fill=(96, 62, 40))

        def wall(self, d, y0, y1):
            """Un puesto: tela al fondo y el toldo a rayas asomando arriba."""
            d.rectangle([4, y0, width - 5, y1], fill=(238, 214, 164))
            for k in range(60):
                d.point((5 + (k * 53) % (width - 11), y0 + 6 + (k * 7) % 8), fill=(222, 194, 142))
            for x in range(4, width - 4):
                stripe = (x - 4) // 7
                face = (216, 62, 56) if stripe % 2 == 0 else (250, 244, 232)
                drop = (3, 4, 5, 5, 5, 4, 3)[(x - 4) % 7]
                d.line([(x, y0), (x, y0 + drop - 1)], fill=face)
                d.point((x, y0 + drop), fill=mix(face, ink, 0.45))

        def frame_border(self, d, h):
            """Marco de madera con el toldo a rayas por arriba y por abajo."""
            box(d, h, (150, 98, 58), (206, 152, 98), (98, 62, 38))
            for x in range(9, width - 9):
                for y in (1, 2, h - 3, h - 2):
                    face = (216, 62, 56) if (x - 9) // 7 % 2 == 0 else (250, 244, 232)
                    d.point((x, y), fill=face if y in (1, h - 3) else mix(face, ink, 0.2))
            corners(d, h, 9, gold_light, gold_dark)

    class Sala(Base):
        name = 'sala'
        base, light, dark, edge = (132, 36, 50), (178, 62, 70), (88, 20, 38), (34, 14, 24)
        slot_fill, slot_shadow, slot_light = (62, 26, 40), (36, 14, 26), (164, 82, 88)
        plate, plate_edge = (240, 222, 186), (34, 14, 24)
        tile_face = (50, 24, 36)
        mark = gold
        ground, shadow = (152, 98, 60), (74, 40, 34)

        def material(self, d, x0, y0, x1, y1):
            """Terciopelo: pliegues verticales."""
            folds = [mix(self.dark, self.light, (1 + math.sin(k / 12 * 2 * math.pi)) / 2) for k in range(12)]
            for x in range(x0, x1 + 1):
                d.line([(x, y0), (x, y1)], fill=folds[(x + x // 37) % 12])

        def swag(self, d, y, tall):
            """El bambalinón: guirnaldas de tela con fleco dorado."""
            for k in range(6):
                left = 4 + k * 28
                for x in range(left, min(left + 28, width - 4)):
                    t = (x - left) / 27
                    drop = round(tall * (0.55 + 0.45 * math.sin(math.pi * t)))
                    face = mix((190, 54, 64), (112, 24, 42), abs(t - 0.4))
                    d.line([(x, y), (x, y + drop)], fill=face)
                    d.point((x, y + drop), fill=gold if x % 2 else gold_dark)
                    if drop > 5:
                        d.point((x, y + drop // 2), fill=mix(face, ink, 0.25))

        def wall(self, d, y0, y1):
            d.rectangle([4, y0, width - 5, y1], fill=(98, 42, 52))
            for x in range(4, width - 4, 8):  # papel pintado
                d.line([(x, y0), (x, y1)], fill=(112, 50, 60))
                for y in range(y0 + 8, y1 - 3, 6):
                    d.point([(x + 4, y), (x + 3, y + 1), (x + 5, y + 1), (x + 4, y + 2)], fill=(160, 92, 74))
            self.swag(d, y0, 5)

        def scene_subastas_confirmar(self, d, bottom):
            """El escenario: focos sobre la pieza que se vende y las paletas del público."""
            d.rectangle([4, 16, width - 5, bottom], fill=(64, 26, 44))
            for y in range(17, bottom - 9):  # el foco
                half = 8 + (y - 17) * 26 // 40
                for x in range(88 - half, 88 + half + 1):
                    if (x + y) % 2 or abs(x - 88) < half - 4:
                        d.point((x, y), fill=mix((64, 26, 44), (255, 226, 150), 0.42 - (y - 17) * 0.004))
            for side, x0 in ((1, 4), (-1, width - 5)):  # el telón, recogido a los lados
                for k in range(26):
                    x = x0 + side * k
                    face = mix(self.dark, (206, 62, 70), (1 + math.sin(k / 7 * 2 * math.pi)) / 2)
                    pinch = round(9 * math.sin(max(0, k - 12) / 14 * math.pi / 2))
                    if k > 16:
                        d.line([(x, 16), (x, 46 - pinch * 2)], fill=face)
                    else:
                        d.line([(x, 16), (x, bottom)], fill=face)
                d.rectangle([min(x0 + side, x0 + side * 17), 44, max(x0 + side, x0 + side * 17), 47], fill=gold, outline=ink)
            self.swag(d, 16, 9)
            d.rectangle([4, bottom - 9, width - 5, bottom], fill=self.ground)
            d.line([(4, bottom - 9), (width - 5, bottom - 9)], fill=mix(self.ground, white, 0.35))
            for x in range(12, width - 6, 16):
                d.line([(x, bottom - 8), (x, bottom)], fill=(122, 76, 48))
            for k, (dx, y) in enumerate(((19, bottom - 9), (15, bottom - 14))):  # la tarima
                d.rectangle([88 - dx, y - 5, 88 + dx, y], fill=((196, 60, 62), (226, 92, 84))[k], outline=ink)
                d.line([(88 - dx + 1, y - 4), (88 + dx - 1, y - 4)], fill=gold_light)
            self.put(d, 'atril', 146, bottom - 8)
            self.put(d, 'jarron', 31, bottom - 8)
            for k, x in enumerate((32, 46, 78, 98, 133, 146)):  # público
                y = bottom - 3 - k % 2
                d.ellipse([x - 4, y - 3, x + 4, y + 5], fill=((82, 56, 44), (52, 44, 66), (122, 82, 48))[k % 3], outline=ink)
                if k in (1, 4):
                    d.line([(x + 6, y - 1), (x + 6, y + 3)], fill=(196, 150, 96))
                    d.ellipse([x + 3, y - 8, x + 9, y - 2], fill=(250, 240, 214), outline=ink)
            d.rectangle([4, bottom, width - 5, bottom + 4], fill=self.ground)

        def frame_border(self, d, h):
            """Moldura dorada de cuadro."""
            box(d, h, gold, gold_light, gold_dark)
            for k in range(12, width - 10, 6):
                for y in (1, h - 3):
                    d.point([(k, y + 1), (k + 1, y), (k + 2, y + 1)], fill=gold_dark)
            for k in range(12, h - 10, 6):
                for x in (1, width - 3):
                    d.point([(x + 1, k), (x, k + 1), (x + 1, k + 2)], fill=gold_dark)
            corners(d, h, 11, (252, 220, 140), (176, 58, 62))

    class Banco(Base):
        name = 'banco'
        base, light, dark, edge = (206, 208, 200), (242, 242, 234), (142, 150, 148), (26, 34, 40)
        slot_fill, slot_shadow, slot_light = (38, 66, 62), (22, 42, 42), (168, 190, 178)
        plate, plate_edge = (244, 238, 216), (26, 34, 40)
        tile_face = (30, 52, 52)
        mark = (70, 170, 120)
        ground, shadow = (126, 138, 136), (78, 92, 94)

        def material(self, d, x0, y0, x1, y1):
            """Mármol con vetas, en losas."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for k in range(9):
                x, y = x0 + (k * 47 + 9) % (x1 - x0), y0
                while y < y1:
                    d.line([(x, y), (x + (k % 3) - 1, y + 3)], fill=(184, 190, 184))
                    d.point((x + 1, y), fill=(224, 226, 218))
                    x, y = x + ((y * 7 + k * 5) % 5) - 2, y + 3
                    x = min(max(x, x0), x1)
            for y in range(y0 + 17, y1, 18):
                d.line([(x0, y), (x1, y)], fill=self.dark)

        def wall(self, d, y0, y1):
            d.rectangle([4, y0, width - 5, y1], fill=(62, 104, 94))
            for x in range(8, width - 6, 12):  # friso de paneles
                d.rectangle([x, y0 + 4, x + 8, y1 - 5], outline=(82, 128, 114))
            d.rectangle([4, y0, width - 5, y0 + 2], fill=(226, 224, 212))
            for x in range(5, width - 5, 4):
                d.point((x, y0 + 3), fill=(226, 224, 212))
            d.line([(4, y0 + 2), (width - 5, y0 + 2)], fill=self.dark)

        def column(self, d, x, y0, y1):
            """Columna estriada con su capitel y su basa."""
            d.rectangle([x - 5, y0 + 4, x + 5, y1 - 4], fill=(236, 234, 224), outline=ink)
            for dx, tone in ((-3, (250, 250, 244)), (-1, (196, 198, 190)), (2, (196, 198, 190)), (4, (166, 172, 168))):
                d.line([(x + dx, y0 + 5), (x + dx, y1 - 5)], fill=tone)
            for y in (y0, y1 - 4):
                d.rectangle([x - 7, y, x + 7, y + 4], fill=(246, 244, 234), outline=ink)
                d.line([(x - 6, y + 3), (x + 6, y + 3)], fill=(176, 180, 174))
            for dx in (-6, 6):
                d.rectangle([x + dx - 1, y0 + 4, x + dx + 1, y0 + 6], fill=(230, 196, 120), outline=ink)

        def scene_banco_cuenta(self, d, bottom):
            """La fachada: frontón, columnas entre los botones y la escalinata."""
            for y in range(16, bottom + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((92, 164, 206), (196, 224, 226), (y - 16) / 54))
            d.rectangle([10, 33, width - 11, bottom - 10], fill=(58, 92, 86))
            for x in range(18, width - 18, 9):  # sillares en penumbra
                d.line([(x, 34), (x, bottom - 11)], fill=(66, 104, 96))
            d.polygon([(8, 31), (88, 14), (width - 9, 31)], fill=(232, 230, 218), outline=ink)
            d.polygon([(26, 29), (88, 17), (width - 27, 29)], fill=(196, 200, 192))
            for x in (68, 78, 98, 108):
                d.ellipse([x - 2, 24, x + 2, 28], fill=(214, 176, 92), outline=ink)
            d.ellipse([82, 18, 94, 30], fill=(236, 194, 100), outline=ink)
            d.line([(88, 20), (88, 28)], fill=gold_dark)
            d.line([(86, 22), (90, 22), (86, 25), (90, 25), (86, 27)], fill=gold_dark)
            d.rectangle([8, 31, width - 9, 35], fill=(244, 242, 232), outline=ink)
            for x in range(12, width - 12, 5):
                d.point((x, 33), fill=(166, 172, 168))
            for x in (16, 70, 124, 160):
                self.column(d, x, 36, bottom - 10)
            for k in range(3):
                d.rectangle([9 - k * 2, bottom - 10 + k * 4, width - 10 + k * 2, bottom - 6 + k * 4],
                            fill=((236, 234, 224), (214, 214, 204), (192, 196, 188))[k], outline=ink)
            for name, x in (('caja_fuerte', 26), ('pila', 42), ('pilita', 52), ('oro', 116), ('pila', 134), ('pilita', 144)):
                self.put(d, name, x, bottom - 2)

        def frame_border(self, d, h):
            box(d, h, (62, 104, 94), (126, 176, 156), (32, 62, 60))
            for k in range(12, width - 10, 8):
                for y in (1, h - 2):
                    d.line([(k, y), (k + 3, y)], fill=(214, 180, 104))
            corners(d, h, 11, gold_light, gold_dark)

    class Empresa(Base):
        name = 'empresa'
        base, light, dark, edge = (156, 84, 66), (202, 128, 100), (104, 52, 46), (28, 24, 34)
        slot_fill, slot_shadow, slot_light = (44, 48, 70), (26, 28, 44), (176, 150, 146)
        plate, plate_edge = (238, 226, 200), (28, 24, 34)
        tile_face = (38, 40, 58)
        mark = (96, 160, 222)
        ground, shadow = (134, 88, 58), (78, 50, 40)

        def material(self, d, x0, y0, x1, y1):
            """Ladrillo visto."""
            d.rectangle([x0, y0, x1, y1], fill=(196, 156, 134))
            tones = ((156, 84, 66), (166, 92, 70), (146, 76, 62), (160, 86, 72))
            for r, y in enumerate(range(y0, y1 + 1, 5)):
                for c, x in enumerate(range(x0 - (5 if r % 2 else 0), x1 + 1, 10)):
                    a, b = max(x, x0), min(x + 8, x1)
                    if a <= b:
                        d.rectangle([a, y, b, min(y + 3, y1)], fill=tones[(r * 5 + c * 3 + c // 4) % 4])

        def wall(self, d, y0, y1):
            """La oficina: persianas con la ciudad detrás."""
            d.rectangle([4, y0, width - 5, y1], fill=(206, 214, 206))
            for x in range(8, width - 30, 40):
                d.rectangle([x, y0 + 1, x + 32, y1 - 6], fill=(132, 190, 222), outline=(92, 72, 62))
                for k, tall in enumerate((5, 8, 4, 7)):
                    d.rectangle([x + 3 + k * 7, y1 - 7 - tall, x + 8 + k * 7, y1 - 7], fill=(96, 128, 166))
                for y in (y0 + 3, y0 + 5):
                    d.line([(x + 1, y), (x + 31, y)], fill=(240, 240, 230))

        def tower(self, d, x0, x1, y0, y1, face, step=5):
            """Un edificio con sus ventanas, unas encendidas y otras no."""
            d.rectangle([x0, y0, x1, y1], fill=face, outline=ink)
            d.line([(x0 + 1, y0 + 1), (x0 + 1, y1 - 1)], fill=mix(face, white, 0.35))
            for r, y in enumerate(range(y0 + 4, y1 - 4, 6)):
                for c, x in enumerate(range(x0 + 3, x1 - 3, step)):
                    lit = (r * 5 + c * 3 + x0) % 7 < 4
                    d.rectangle([x, y, x + 1, y + 2], fill=(255, 224, 138) if lit else mix(face, ink, 0.45))

        def scene_empresa(self, d, bottom):
            """La sede al atardecer, entre las torres de la ciudad."""
            for y in range(16, bottom + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((94, 108, 178), (252, 186, 130), min(1, (y - 16) / 44)))
            d.ellipse([124, 20, 140, 36], fill=(255, 232, 170))
            for x, tall in ((4, 30), (17, 40), (33, 26), (47, 36), (62, 44), (110, 34), (124, 26), (138, 42), (152, 30), (163, 38)):
                d.rectangle([x, bottom - tall, x + 13, bottom], fill=(150, 120, 164))
            for x0, x1, tall, face in ((6, 24, 47, (74, 104, 152)), (26, 42, 34, (122, 82, 118)), (45, 60, 42, (86, 122, 146)),
                                       (117, 131, 38, (128, 92, 112)), (134, 149, 47, (82, 110, 160)),
                                       (152, 169, 36, (110, 84, 128))):
                self.tower(d, x0, x1, bottom - tall, bottom - 5, face)
            self.tower(d, 62, 114, 27, bottom - 5, (186, 108, 80), 6)  # la sede
            d.rectangle([59, 24, 117, 28], fill=(238, 214, 172), outline=ink)
            d.line([(88, 24), (88, 16)], fill=ink)
            d.rectangle([89, 16, 99, 21], fill=(222, 68, 60), outline=ink)
            for x in (70, 106):
                d.line([(x, 24), (x, 20)], fill=ink)
                d.point((x, 19), fill=(255, 224, 138))
            d.rectangle([4, bottom - 5, width - 5, bottom], fill=(78, 80, 98))
            d.line([(4, bottom - 5), (width - 5, bottom - 5)], fill=(150, 150, 166))
            for x in range(8, width - 8, 12):
                d.line([(x, bottom - 2), (x + 5, bottom - 2)], fill=(240, 214, 120))
            for name, x in (('maletin', 18), ('maceta', 36), ('maceta', 108), ('maletin', 128), ('papeles', 146)):
                self.put(d, name, x, bottom - 5)

        def frame_border(self, d, h):
            """Acero azulado con remaches."""
            box(d, h, (92, 112, 146), (156, 180, 210), (54, 68, 98))
            for k in range(16, width - 12, 12):
                for y in (1, h - 3):
                    d.point((k, y), fill=(216, 230, 244))
                    d.point((k, y + 1), fill=(44, 54, 80))
            for k in range(18, h - 12, 12):
                for x in (1, width - 3):
                    d.point((x, k), fill=(216, 230, 244))
                    d.point((x, k + 1), fill=(44, 54, 80))
            corners(d, h, 9, gold_light, gold_dark)

    class Ceca(Base):
        name = 'ceca'
        base, light, dark, edge = (196, 216, 184), (232, 242, 220), (112, 146, 112), (22, 36, 34)
        slot_fill, slot_shadow, slot_light = (42, 66, 58), (24, 42, 38), (152, 182, 150)
        plate, plate_edge = (240, 240, 218), (22, 36, 34)
        tile_face = (34, 54, 50)
        mark = (112, 208, 100)
        ground, shadow = (104, 126, 104), (62, 86, 72)

        def material(self, d, x0, y0, x1, y1):
            """Papel de billete: ondas finas cruzadas."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for k in range((y1 - y0) // 6 + 3):
                for x in range(x0, x1 + 1):
                    for phase, tone in ((0, (170, 198, 164)), (math.pi, (182, 206, 188))):
                        y = y0 + k * 6 - 3 + round(4 * math.sin(x / 9 + phase))
                        if y0 <= y <= y1:
                            d.point((x, y), fill=tone)

        def wall(self, d, y0, y1):
            for x in range(4, width - 4):
                d.point([(x, y0 + 1 + round(1.4 + 1.4 * math.sin(x / 2.6))), (x, y0 + 1 + round(1.4 - 1.4 * math.sin(x / 2.6)))],
                        fill=(92, 134, 100))

        def rosette(self, d, cx, cy, r, tone, petals=9):
            """Roseta de guilloque."""
            for phase in (0, 0.5, 1):
                last = None
                for k in range(181):
                    a = k * 2 * math.pi / 180
                    q = r * (0.78 + 0.22 * math.sin(petals * a + phase * math.pi))
                    point = (round(cx + q * math.cos(a)), round(cy + q * math.sin(a)))
                    if last and last != point:
                        d.line([last, point], fill=tone)
                    last = point

        def counter(self, d, bottom):
            d.rectangle([4, bottom - 5, width - 5, bottom], fill=self.ground)
            d.line([(4, bottom - 5), (width - 5, bottom - 5)], fill=mix(self.ground, white, 0.35))
            d.line([(4, bottom), (width - 5, bottom)], fill=self.shadow)

        def scene_estudio(self, d, bottom):
            """Un billete entero, con una roseta detrás de cada botón."""
            d.rectangle([7, 18, width - 8, bottom - 1], outline=(72, 112, 84))
            d.rectangle([9, 20, width - 10, bottom - 3], outline=(112, 152, 116))
            for x in (52, 88, 124):
                self.rosette(d, x, 44, 21 if x == 88 else 17, (92, 142, 104) if x == 88 else (130, 168, 128), 11)
                d.ellipse([x - 12, 32, x + 12, 56], fill=(222, 234, 210), outline=(72, 112, 84))
            for x, y in ((20, 27), (155, 27), (20, bottom - 10), (155, bottom - 10)):
                d.rectangle([x - 8, y - 5, x + 8, y + 5], fill=(72, 112, 84), outline=ink)
                for dx, shape in ((-5, '010110010010111'), (-1, '111101101101111'), (3, '111101101101111')):
                    for k, on in enumerate(shape):
                        if on == '1':
                            d.point((x + dx + k % 3, y - 2 + k // 3), fill=(240, 246, 224))
            icons['sellito'](d, 20, 44)
            icons['moneda'](d, 155, 44)
            for y in (38, 42, 46, 50):
                d.line([(27, y), (33, y)], fill=(130, 168, 128))
                d.line([(143, y), (149, y)], fill=(130, 168, 128))
            for x in (45, 118):
                for y in (62, 65):
                    d.line([(x - 6, y), (x + 18, y)], fill=(112, 152, 116))

        def scene_moneda(self, d, bottom):
            """La prensa de acuñar y lo que sale de ella."""
            self.rosette(d, 142, 58, 32, (166, 196, 160), 13)
            for k in range(9):
                icons['moneda'](d, 16 + k * 11, 26 + (k % 2) * 2)
            self.counter(d, bottom)
            steel, steel_light, steel_dark = (124, 134, 150), (192, 202, 214), (72, 80, 98)
            d.rectangle([118, bottom - 14, 166, bottom - 5], fill=steel_dark, outline=ink)  # bancada
            d.line([(119, bottom - 13), (165, bottom - 13)], fill=steel)
            for x in (121, 155):  # montantes
                d.rectangle([x, 38, x + 8, bottom - 14], fill=steel, outline=ink)
                d.line([(x + 1, 39), (x + 1, bottom - 15)], fill=steel_light)
            d.rectangle([116, 32, 168, 43], fill=(74, 146, 112), outline=ink)
            d.line([(117, 33), (167, 33)], fill=(132, 204, 160))
            for x in (122, 162):
                d.rectangle([x - 1, 37, x, 38], fill=gold_light)
            d.rectangle([138, 22, 146, 60], fill=steel_light, outline=ink)  # husillo
            for y in range(24, 59, 4):
                d.line([(139, y + 1), (145, y)], fill=steel_dark)
            d.rectangle([120, 19, 164, 23], fill=(222, 68, 60), outline=ink)
            d.line([(121, 20), (163, 20)], fill=(248, 142, 122))
            for x in (120, 164):
                d.ellipse([x - 4, 17, x + 4, 25], fill=steel, outline=ink)
                d.point((x - 1, 19), fill=white)
            d.rectangle([132, 60, 152, 67], fill=steel, outline=ink)  # el cuño
            d.line([(133, 61), (151, 61)], fill=steel_light)
            d.rectangle([137, 68, 147, 71], fill=steel_dark, outline=ink)
            d.ellipse([133, 80, 151, 86], fill=(196, 146, 60), outline=ink)
            d.ellipse([133, 78, 151, 84], fill=gold, outline=ink)
            d.line([(138, 80), (146, 80)], fill=gold_light)
            d.rectangle([129, 86, 155, 93], fill=steel, outline=ink)
            for x, y in ((130, 76), (154, 76), (127, 81), (157, 81)):
                d.point([(x, y), (x + (1 if x > 142 else -1), y - 1)], fill=(255, 190, 80))
            for name, x in (('oro', 16), ('pila', 33), ('pila', 42), ('pilita', 51), ('moneda', 60), ('plancha', 72),
                            ('pilita', 104)):
                self.put(d, name, x, bottom - 5)

        def scene_producto(self, d, bottom):
            """La pizarra de cotizaciones sobre el almacén."""
            d.rectangle([98, 18, 168, 51], fill=(36, 56, 58), outline=ink)
            d.rectangle([99, 19, 167, 50], outline=(122, 92, 62))
            for y in (27, 35, 43):
                d.line([(101, y), (165, y)], fill=(54, 80, 80))
            level = (42, 38, 40, 34, 36, 30, 33, 27, 29, 24)
            for k, y in enumerate(level):
                x, prev = 104 + k * 6 + k // 2, level[k - 1] if k else 45
                tone = (112, 208, 100) if y <= prev else (222, 68, 60)
                d.line([(x + 1, min(y, prev) - 2), (x + 1, max(y, prev) + 2)], fill=tone)
                d.rectangle([x, min(y, prev), x + 2, max(y, prev)], fill=tone)
            d.rectangle([7, 21, 92, 31], fill=(36, 56, 58), outline=ink)  # la cinta de precios
            for k, up in enumerate((1, 0, 1, 1, 0, 1)):
                x, tone = 14 + k * 14, (112, 208, 100) if up else (222, 68, 60)
                d.polygon([(x - 2, 28), (x + 2, 28), (x, 24)] if up else [(x - 2, 24), (x + 2, 24), (x, 28)], fill=tone)
                d.line([(x + 4, 25), (x + 7, 25)], fill=(220, 226, 200))
                d.line([(x + 4, 27), (x + 6, 27)], fill=(146, 160, 146))
            self.counter(d, bottom)
            for name, x, base in (('saco_grano', 14, 0), ('saco_grano', 26, 0), ('saco_grano', 20, 8), ('manzanas', 43, 0),
                                  ('naranjas', 60, 0), ('manzanas', 52, 7), ('barril', 107, 0),
                                  ('barril', 119, 0), ('barril', 113, 10), ('balanza', 134, 0), ('queso', 148, 0),
                                  ('pan', 161, 0)):
                self.put(d, name, x, bottom - 5 - base)

        def scene_impuesto(self, d, bottom):
            """La mesa del recaudador: el pliego sellado, la hucha y el arca."""
            self.rosette(d, 142, 46, 27, (166, 196, 160), 12)
            d.ellipse([124, 28, 160, 64], fill=(236, 194, 100), outline=ink)
            d.ellipse([127, 31, 157, 61], outline=gold_dark)
            d.line([(134, 55), (150, 37)], fill=gold_dark, width=3)
            for x, y in ((135, 39), (149, 53)):
                d.ellipse([x - 4, y - 4, x + 4, y + 4], fill=gold_dark)
                d.ellipse([x - 1, y - 1, x + 1, y + 1], fill=(236, 194, 100))
            d.line([(130, 41), (134, 34)], fill=gold_light)
            for k in range(9):
                icons['moneda'](d, 16 + k * 11, 26 + (k % 2) * 2)
            self.counter(d, bottom)
            d.polygon([(12, 58), (62, 55), (66, 94), (16, 97)], fill=(244, 234, 206), outline=ink)
            d.line([(13, 60), (17, 95)], fill=(214, 196, 158))
            for k in range(5):
                d.line([(19 + k // 2, 63 + k * 6), (56 + k // 2 - (k * 7) % 16, 61 + k * 6)], fill=(140, 116, 88))
            d.ellipse([49, 80, 63, 94], fill=(206, 56, 56), outline=ink)
            d.ellipse([52, 83, 60, 91], outline=(250, 160, 140))
            d.line([(54, 94), (52, 100)], fill=(206, 56, 56), width=2)
            d.line([(59, 94), (61, 100)], fill=(206, 56, 56), width=2)
            for name, x in (('tintero', 73), ('hucha', 107), ('pilita', 119), ('cofre', 133), ('fajo', 150), ('pila', 163)):
                self.put(d, name, x, bottom - 5)

        def frame_border(self, d, h):
            """Orla de billete: cadeneta clara sobre verde."""
            box(d, h, (72, 112, 84), (124, 168, 130), (40, 72, 58))
            for k in range(12, width - 11):
                tone = (226, 238, 208)
                if k % 6 < 3:
                    for y in (1 + (k % 6 == 1), h - 2 - (k % 6 == 1)):
                        d.point((k, y), fill=tone)
            for k in range(12, h - 11):
                if k % 6 < 3:
                    for x in (1 + (k % 6 == 1), width - 2 - (k % 6 == 1)):
                        d.point((x, k), fill=(226, 238, 208))
            corners(d, h, 11, gold_light, gold_dark)

    for family in (Bazar(), Sala(), Banco(), Empresa(), Ceca()):
        mj.FAMILIES[family.name] = family
    return mj.FAMILIES, icons


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def main(maquinas, preview_file):
    sys.dont_write_bytecode = True
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image, ImageDraw
    tools, *sources = (load(f'{name}_menus', ROOT / 'tools' / name / 'menus.py')
                       for name in ('dungeons', 'ascension', 'effects', 'quests', 'worldforge'))
    extras = load('extras_menus', ROOT / 'tools' / 'extras' / 'menus.py')
    tools.NS, tools.OUT = NS, OUT
    made, icons = families(m, mj, tools, [tools.SPRITES, *(s.SPRITES for s in sources)])
    mj.MENUS_JUGADOR.update(MENUS)

    def bare(draw):
        """Sin placa: la pone el fondo."""
        image = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        draw(ImageDraw.Draw(image), 8, 8)
        return image

    grey = tools.sprite([row.translate(str.maketrans('wnN', 'ggG')) for row in SPRITES['emerald_on']])
    items = {'invisible': Image.new('RGBA', (16, 16), (0, 0, 0, 0)), 'previous': extras.button(m, m.icon_back),
             'next': extras.button(m, m.icon_next), 'on': bare(extras.switch(True)), 'off': bare(extras.switch(False)),
             'box': bare(icons['caja']), 'box_full': bare(icons['caja_llena']), 'sell': bare(icons['emerald_on']),
             'sell_off': bare(grey)}
    # Solo para la vista previa: los ítems que pone el menú.
    pages = {45: 'previous', 53: 'next'}
    shown = {'tienda_categoria': {48: 'previous', 50: 'next'}, 'tienda_gestion': {41: 'on'}, 'comprador': {49: 'sell'},
             'subastas': {**pages, 51: 'box_full'}, 'subastas_mias': pages, 'subastas_cobrar': pages, 'moneda': {23: 'on'},
             'impuesto': {14: 'off'}}
    images = []
    for menu_id, (family, rows, *_rest) in MENUS.items():
        made[family].menu = menu_id
        im = mj.build_jugador(menu_id)
        assert im.size == (m.W, 114 + rows * 18), f'{menu_id}: {im.size}'
        tex = OUT / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        tools.write_json(OUT / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
            {'type': 'bitmap', 'file': f'{NS}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT,
             'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
        ]})
        for slot, name in shown.get(menu_id, {}).items():
            im.alpha_composite(items[name], tuple(v + 1 for v in m.slot_xy(slot)))
        images.append((menu_id, im))
    for name, image in items.items():
        tools.flat_item(name, image)
    tools.preview(images, Path(preview_file), scale=2, cols=6)
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'economy' / 'arte' / 'menus.png')
