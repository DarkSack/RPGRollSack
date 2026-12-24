"""Fondos dibujados de los menús de RPGRoll-Combat, dentro del pack del jar (namespace rpgroll_combat).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Effects, con una
familia propia, «armería»: pared de tablas con armas colgadas, yunque, fragua y muñeco de entrenamiento, y un marco de
acero remachado. La placa del título es oscura porque los títulos van en dorado. `menus.pack: auto` los usa donde haya
SackResourcePack.

Por menú: contenido (huecos; el ítem real va encima), iconos (placa con su dibujo; en Java el ítem pasa a «invisible» con
CombatMenus.button y conserva nombre y lore) y huecos (placa sin icono; el ítem se ve porque cambia). Las casillas son
las constantes *_SLOT de cada menú: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Lo que cambia con el jugador son modelos de ítem (items/menus/): cada nodo del árbol en gris, abierto y completo, las
ramas, los puntos, el velo de lo que una familia no tiene, el candado y las flechas de página.

Desde la raíz del repo:

    python -I tools/combat/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import importlib.util
import sys
from pathlib import Path

NS = 'rpgroll_combat'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'combat' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

LIST = list(range(45))
# Las filas del árbol: la casilla de la rama y las de sus nodos de fábrica (cuatro, una sí y una no).
TREE_ROWS = (9, 18, 27)
NODES = {9: 3, 18: 3, 27: 4}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'hub': ('armeria', 5, [], {20: 'armas', 22: 'arsenal', 24: 'raton', 40: 'cerrar'}, [4]),
    'families': ('armeria', 6, LIST, {49: 'volver'}, []),
    'family': ('armeria', 6, list(range(37, 44)),
               {10: 'combo', 11: 'doble', 12: 'pesado', 13: 'carrera', 14: 'salto', 15: 'caida', 16: 'lanzar',
                20: 'guardia', 21: 'contra', 23: 'tecnica', 24: 'arco', 49: 'arbol', 53: 'volver'}, [4]),
    'tree': ('armeria', 6, [], {8: 'barras', 45: 'reintento', 53: 'volver'},
             [0, 4] + [row + col for row in TREE_ROWS for col in [0] + [2 + 2 * n for n in range(NODES[row])]]),
    'arsenal': ('armeria', 6, LIST, {49: 'volver'}, []),
    'weapon': ('armeria', 5, [10, 11, 12, 19, 20, 21, 28, 29, 30], {40: 'volver'}, [23, 25]),
    'controls': ('armeria', 5, [], {10: 'combo', 11: 'doble', 12: 'pesado', 13: 'carrera', 14: 'salto', 15: 'caida',
                                    16: 'lanzar', 19: 'guardia', 20: 'parry', 21: 'esquiva', 22: 'contra',
                                    23: 'tecnica', 24: 'arco', 25: 'magia', 40: 'volver'}, []),
}

# Iconos a píxel, con las letras de la paleta de tools/dungeons/menus.py. El contorno lo pone sprite().
SPRITES = {
    'combo': ['...........ww', '.........www.', '.......wwwt..', '.....wwwt..ww', '...wwwt..www.', '..wwt..wwwt..',
              '.wt..wwwt..ww', '...wwwt..www.', '..wwt..wwwt..', '.wt..wwwt....', '...wwwt......', '..wwt........',
              '.wt..........'],
    'doble': ['ww.........ww', 'wgw.......wgw', '.wgw.....wgw.', '..wgw...wgw..', '...wgw.wgw...', '....wgwgw....',
              '.....wgw.....', '....wgwgw....', '.y.wgw.wgw.y.', '.yygw...wgyy.', '..yy.....yy..', '.bByy...yyBb.',
              'bB..y...y..Bb'],
    'pesado': ['..ggggggg....', '.gwwwwwwgG...', '.gwggggggGG..', '.gwggggggGG..', '.gwggggggGG..', '.gGGGGGGGGG..',
               '..GGGbBGGG...', '.....bB......', '.....bB......', '.....bB......', '.....bB......', '.....rR......',
               '.....rR......'],
    'carrera': ['......bbbb...', 'w.....bbbB...', '......bbbB...', 'www...bbbB...', '......bbbB...', '.ww..bbbbB...',
                '....bbbbbBbb.', 'www.bbbbbbbbb', '....bbbbbbbbB', '.ww.BBBBBBBBB', '....yyyyyyyyy', '....YYY..YYYY'],
    'salto': ['......w......', '.....www.....', '....wwwww....', '...wwwwwww...', '.....www.....', '.....wgw.....',
              '.....wgw.....', '.....wgw.....', '...yyyyyyy...', '......b......', '......b......', '..n.......n..',
              '.nnn.....nnn.'],
    'caida': ['..o...y...o..', '..o..yyy..o..', '......b......', '......b......', '...yyyyyyy...', '.....wgw.....',
              '.....wgw.....', '.....wgw.....', '.....wgw.....', '......w......', 'o..o.....o..o', '.oo.ooooo.oo.',
              '..RRRRRRRRR..'],
    'lanzar': ['....wwww.....', '..wwggggww...', '.wgg....ggw..', '.wg......gw..', 'wg........gw.', 'wg........gw.',
               'wg........gw.', '.wg......gw..', '.wgg....ggw..', '..wwggggww.tt', '....wwww..tt.', '..tt...tttt..',
               '....ttt......'],
    'guardia': ['.ggggggggggg.', 'gwrrrrwrrrrRg', 'gwrrrrwrrrrRg', 'gwrrrrwrrrrRg', 'gwwwwwwwwwwRg', 'gwrrrrwrrrrRg',
                'gwrrrrwrrrrRg', '.grrrrwrrrRg.', '.grrrrwrrrRg.', '..grrrwrrRg..', '...grrwrRg...', '....ggwgg....',
                '......g......'],
    'parry': ['......y......', '..y...y...y..', '...y..y..y...', '....ywwwy....', '..yywwwwwyy..', 'yyywwwwwwwyyy',
              '..yywwwwwyy..', '....ywwwy....', '...yBywyBy...', '..yBB.y.BBy..', '..BB..y..BB..', '.BB.......BB.',
              'BB.........BB'],
    'esquiva': ['.......yy....', '.......yyy...', '.tt.tttttyy..', '.......yyy...', 't.t....yy....', '.............',
                '.......bbb...', '.t.t..bbbbB..', '......bbbbB..', 'tt.t...bbbB..', '......bbbbBB.', '.t.t..bbbbbbB',
                '......BBBBBBB'],
    'contra': ['..........ww.', '.........wgw.', '..rrr...wgw..', '.rr.rr.wgw...', 'rr...rwgw....', 'r....wgw.....',
               'r.y.wgw......', '..yygw..r....', '...yy...rr...', '..byyy.rrrrr.', '.bB..rrrrrrrr', 'bB......rrRR.',
               '........rR...'],
    'tecnica': ['......y......', '......y......', '.....yoy.....', '.....yoy.....', '...yyoooyy...', 'yyyooowoooyyy',
                '..YooowwooY..', '...YoowooY...', '..Yooo.oooY..', '..YoY...YoY..', '.YoY.....YoY.', '.YY.......YY.',
                '.Y.........Y.'],
    'arco': ['...bbb.......', '...w.bbb.....', '...w...bb....', '...w....bb...', '...w.....b...', 'g..w.....bw..',
             'gGBBBBBBBBBww', 'g..w.....bw..', '...w.....b...', '...w....bb...', '...w...bb....', '...w.bbb.....',
             '...bbb.......'],
    'magia': ['....ppppp....', '...pwwpppP...', '..ppwpppppP..', '..pppppppPP..', '..ppppppPPP..', '...pppPPPP...',
              '.y..PPPPP..y.', '.yy.YYYYY.yy.', '..yyyYYYyyy..', '.....bB......', '.....bB......', '.....bB......',
              '.....bB......'],
    'armas': ['.w.........gg', 'wgw.......gwG', 'wgw..ggg..gGG', 'wgw.grrrg..b.', 'wgw.rryrr..b.', 'wgw.ryyyr..b.',
              'wgw.rryrr..b.', 'wgw.grrrg..b.', 'yyy..ggg...b.', '.b.........b.', '.b.bbbbbbb.b.', 'BBBBBBBBBBBBB',
              'BbbbbbbbbbbbB'],
    'arsenal': ['..ggggggggg..', '.gwwwwwwwwwGG', 'gwwggggggggGG', '.GGggggggGG..', '...GggggG....', '....GggG.....',
                '....GggG.....', '...GgggGG....', '..GggggggG...', '.GGGGGGGGGG..', '..bBbbbbBb...', '..bBbbbbBb...',
                '..BBBBBBBB...'],
    'raton': ['......dd.....', '......d......', '...ggggggg...', '..gyyydwwwg..', '.gyyyydwwwwg.', '.gyyyydwwwwg.',
              '.gyyyydwwwwg.', '.gdddddddddg.', '.gwwwwwwwwGg.', '.gwwwwwwwwGg.', '.gwwwwwwwGGg.', '..gwwwwwGGg..',
              '...ggggggg...'],
    'arbol': ['.....yyy.....', '.....yoy.....', '.....yyy.....', '......g......', '..gggggggg...',
              '..g...g...g..', '.ttt.rrr.nnn.', '.twt.rwr.nwn.', '.ttt.rrr.nnn.', '..g...g...g..', '.ttt.rrr.nnn.',
              '.tTt.rRr.nNn.', '.ttt.rrr.nnn.'],
    'barras': ['..........nn.', '.........nnnn', '..........nN.', '..........nN.', '......yy..nN.', '......yY..nN.',
               '......yY..nN.', '..rr..yY..nN.', '..rR..yY..nN.', '..rR..yY..nN.', '..rR..yY..nN.', 'ggggggggggggg',
               'GGGGGGGGGGGGG'],
    'candado': ['....ggggg....', '...gg...gg...', '...g.....g...', '...g.....g...', '...g.....g...', '.yyyyyyyyyyy.',
                '.ywyyyyyyyyY.', '.yyyykkkyyyY.', '.yyyykkkyyyY.', '.yyyyykyyyyY.', '.yyyyykyyyyY.', '.YYYYYYYYYYY.'],
    'puntos': ['......y......', '.....yyy.....', '.....ywy.....', '....yywyy....', 'yyyyywwyyyyyY', '.yywwwwyyyyY.',
               '..yywwyyyyY..', '...yyyyyyY...', '...yyyyyyY...', '..yyyyYyyyY..', '..yyYY.YYyY..', '.yYY.....YYY.',
               '.Y.........Y.'],
    # Nodos del árbol, de 11 × 11: van dentro de un rombo.
    'n_edge': ['........ww.', '.......wgw.', '......wgw..', '.....wgw...', '....wgw....', '.y.wgw.....', '.yygw......',
               '..yy.......', '.byyy......', 'bB.........'],
    'n_ferocity': ['r...r...r..', 'rr..rr..rr.', '.rr..rr..rr', '.rrr.rrr.rr', '..rr..rr..r', '..rrr.rrr.r', '...rr..rr..',
                   '...rR..rR..', '....R...R..'],
    'n_berserk': ['.....o.....', '....oo..o..', '.o..ooo.o..', '.oo.oyoooo.', '.oooyyyooo.', 'ooyyywyyoo.', 'ooyywwwyyoo',
                  '.oyywwwyyo.', '.ooyywyyoo.', '..RooooooR.', '...RRRRR...'],
    'n_bulwark': ['ggggggggg..', 'gtttwtttg..', 'gtttwtttg..', 'gwwwwwwwg..', 'gtttwtttg..', 'gtttwtttg..', '.gttwttg...',
                  '..gtwtg....', '...ggg.....'],
    'n_timing': ['...yyyyy...', '..ycccccy..', '.yccckcccy.', 'ycccckccccy', 'ycccckccccy', 'ycccckkkccy', 'ycccccccccy',
                 '.ycccccccy.', '..ycccccy..', '...yyyyy...'],
    'n_fortress': ['gg.ggg.gg..', 'ggggggggg..', '.gwggggG...', '.gwgkgGG...', '.gwgkgGG...', '.gwggggG...', '.gwggggG...',
                   'ggwBBBgGG..', 'ggwBbBgGG..', 'GGGBbBGGG..'],
    'n_endurance': ['.rrr...rrr.', 'rwwrr.rrrrr', 'rwrrrrrrrrr', 'rrrrrwrrrrr', 'wwwrwrwrwww', '.rrwrrrwrR.', '..rrrrrrR..',
                    '...rrrrR...', '....rrR....', '.....R.....'],
    'n_evasion': ['....wwwwt..', '..wwtttt...', '.wtt...wwt.', '.wt..wwtt..', '..wwwtt....', '....tt..wt.', '.wwwwwwwt..',
                  '..tttttt...', '......wwt..', '.....wtt...'],
    'n_focus': ['....ppp....', '..pp...pp..', '.p..ppp..p.', '.p.p...p.p.', 'p..p.w.p..p', 'p.p.www.p.p', 'p..p.w.p..p',
                '.p.p...p.p.', '.p..ppp..p.', '..pp...pp..', '....ppp....'],
    'n_flow': ['...tttt....', '.ttwwwwtt..', 'ttw....wtt.', 'tw..tt..wt.', 'tw.tw.t.wt.', 'tw.t..wwtt.', 'ttw.ttttT..',
               '.tw......T.', '.ttwwwwwwtT', '...tttttTT.'],
}
SPRITES = {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in SPRITES.items()}

NODE_ICONS = ('edge', 'ferocity', 'berserk', 'bulwark', 'timing', 'fortress', 'endurance', 'evasion', 'focus', 'flow')
BRANCHES = {'offense': 'r', 'defense': 't', 'mobility': 'n'}


def armoury(m, mj, tools):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width, pal = m.INK, m.WHITE, m.mix, m.W, tools.PALETTE
    wood, steel, ember, cream = (92, 62, 46), (150, 158, 172), (240, 158, 66), pal['c']
    icons = {name: tools.sprite(rows) for name, rows in {**tools.SPRITES, **SPRITES}.items()}

    class Armeria(mj.Family):
        name = 'armeria'
        base, light, dark, edge = wood, (134, 96, 70), (54, 36, 30), (22, 18, 22)
        slot_fill, slot_shadow, slot_light = (38, 32, 38), (18, 14, 20), (140, 112, 92)
        # Placa clara para «Inventario», que el juego escribe en gris oscuro; la del título va aparte, en pill().
        plate, plate_edge, accent = cream, (22, 18, 22), ember
        tile_face, tile_rim = (34, 30, 38), (128, 136, 152)
        menu = ''

        def fill(self, d, x0, y0, x1, y1):
            """Tablas verticales de 14 px con su veta y algún nudo."""
            d.rectangle([x0, y0, x1, y1], fill=mix(wood, ink, 0.5))
            for k, x in enumerate(range(x0, x1 + 1, 14)):
                right = min(x + 12, x1)
                tone = mix(wood, white if k % 3 == 1 else ink, (0.05, 0.03, 0.1)[k % 3])
                d.rectangle([x, y0, right, y1], fill=tone)
                d.line([(x, y0), (x, y1)], fill=mix(tone, white, 0.14))
                for j, y in enumerate(range(y0 + 5 + (k * 23) % 31, y1 - 6, 37)):
                    gx = min(x + 3 + (k * 5 + j * 3) % 7, right)
                    d.line([(gx, y), (gx, min(y + 13, y1))], fill=mix(tone, ink, 0.2))
                    if (k + j) % 4 == 0 and gx + 3 <= right:
                        d.ellipse([gx, y + 15, gx + 3, y + 19], outline=mix(tone, ink, 0.3))

        def pill(self, d, x1):
            face = (40, 32, 38)
            d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.2))
            d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.4))
            d.rectangle([5, 5, 6, 14], fill=pal['r'])

        # ---- lo que hay en la armería; base = línea en la que se apoya, x = centro

        def pole(self, d, x, y0, y1, color):
            d.rectangle([x - 1, y0, x + 1, y1], fill=color, outline=ink)
            d.line([(x, y0 + 1), (x, y1 - 1)], fill=mix(color, white, 0.25))

        def sword(self, d, x, y, h=30, hilt='y'):
            """Espada colgada, con la punta hacia abajo; y = pomo."""
            d.rectangle([x - 1, y, x + 1, y + 6], fill=pal['R'], outline=ink)
            d.rectangle([x - 4, y + 6, x + 4, y + 8], fill=pal[hilt], outline=ink)
            d.polygon([(x - 2, y + 9), (x + 2, y + 9), (x + 2, y + h - 4), (x, y + h), (x - 2, y + h - 4)], fill=pal['g'],
                      outline=ink)
            d.line([(x, y + 9), (x, y + h - 3)], fill=white)

        def shield(self, d, x, y, color='r', r=9):
            """Escudo redondo con tachón."""
            d.ellipse([x - r, y - r, x + r, y + r], fill=steel, outline=ink)
            d.ellipse([x - r + 2, y - r + 2, x + r - 2, y + r - 2], fill=pal[color], outline=mix(pal[color], ink, 0.4))
            d.pieslice([x - r + 3, y - r + 3, x + r - 3, y + r - 3], 180, 270, fill=mix(pal[color], white, 0.25))
            d.pieslice([x - r + 3, y - r + 3, x + r - 3, y + r - 3], 0, 90, fill=mix(pal[color], ink, 0.25))
            d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=pal['y'], outline=ink)
            d.point((x - 1, y - 1), fill=white)

        def axe(self, d, x, y, h=30):
            """Hacha doble colgada por el mango."""
            self.pole(d, x, y, y + h, pal['b'])
            for s in (-1, 1):
                d.polygon([(x + 2 * s, y + 3), (x + 8 * s, y), (x + 9 * s, y + 6), (x + 8 * s, y + 12), (x + 2 * s, y + 9)],
                          fill=pal['g'], outline=ink)
                d.line([(x + 8 * s, y + 2), (x + 8 * s, y + 10)], fill=white)

        def anvil(self, d, x, base):
            """Yunque sobre un tocón, de 30 × 26."""
            d.rectangle([x - 9, base - 10, x + 9, base - 1], fill=pal['b'], outline=ink)
            for dx in (-5, 0, 5):
                d.line([(x + dx, base - 8), (x + dx, base - 2)], fill=pal['B'])
            d.polygon([(x - 6, base - 11), (x + 6, base - 11), (x + 3, base - 16), (x - 3, base - 16)], fill=pal['G'],
                      outline=ink)
            d.polygon([(x - 15, base - 24), (x - 9, base - 25), (x + 11, base - 25), (x + 11, base - 18), (x - 5, base - 17),
                       (x - 10, base - 20)], fill=(112, 118, 132), outline=ink)
            d.line([(x - 9, base - 24), (x + 10, base - 24)], fill=pal['w'])

        def furnace(self, d, x, base, h=34):
            """Fragua de ladrillo con brasas, de 30 de ancho."""
            brick = (150, 84, 66)
            d.rectangle([x - 15, base - h, x + 15, base - 1], fill=brick, outline=ink)
            for r, y in enumerate(range(base - h + 5, base - 2, 5)):
                d.line([(x - 14, y), (x + 14, y)], fill=mix(brick, ink, 0.45))
                for bx in range(x - 14 + (r % 2) * 5, x + 14, 10):
                    d.line([(bx, y - 4), (bx, y - 1)], fill=mix(brick, ink, 0.45))
            d.rectangle([x - 10, base - 20, x + 10, base - 3], fill=(38, 22, 24), outline=ink)
            for fx, fh, color in ((-6, 9, 'o'), (6, 8, 'o'), (0, 14, 'o'), (-3, 7, 'y'), (4, 6, 'y'), (0, 8, 'w')):
                d.polygon([(x + fx - 3, base - 4), (x + fx, base - 4 - fh), (x + fx + 3, base - 4)], fill=pal[color])
            d.line([(x - 9, base - 4), (x + 9, base - 4)], fill=pal['r'])
            d.rectangle([x - 17, base - h - 3, x + 17, base - h], fill=pal['G'], outline=ink)

        def dummy(self, d, x, base, leg=11):
            """Muñeco de paja para entrenar, de 26 × (27 + leg)."""
            self.pole(d, x, base - leg - 1, base - 1, pal['b'])
            d.rectangle([x - 7, base - 2, x + 7, base], fill=pal['B'], outline=ink)
            base += 11 - leg
            d.rectangle([x - 13, base - 25, x + 13, base - 21], fill=pal['b'], outline=ink)
            d.rectangle([x - 6, base - 27, x + 6, base - 11], fill=pal['C'], outline=ink)
            for y in (base - 23, base - 17):
                d.line([(x - 5, y), (x + 5, y)], fill=pal['B'])
            d.ellipse([x - 3, base - 22, x + 3, base - 16], fill=pal['r'], outline=pal['w'])
            d.ellipse([x - 5, base - 38, x + 5, base - 28], fill=cream, outline=ink)
            d.line([(x - 4, base - 29), (x + 4, base - 29)], fill=pal['R'])
            for ex in (-2, 2):
                d.point([(x + ex, base - 34), (x + ex, base - 33)], fill=ink)

        def barrel(self, d, x, base, cut=0):
            """Barril con lanzas y espadas, de 20 × (38 - cut)."""
            for dx, top, color in ((-5, 34 - cut, 'g'), (0, 38 - cut, 'y'), (5, 32 - cut, 'g')):
                self.pole(d, x + dx, base - top + 6, base - 14, pal['b'])
                d.polygon([(x + dx - 2, base - top + 6), (x + dx, base - top), (x + dx + 2, base - top + 6)], fill=pal[color],
                          outline=ink)
            d.polygon([(x - 9, base - 16), (x + 9, base - 16), (x + 10, base - 8), (x + 9, base - 1), (x - 9, base - 1),
                       (x - 10, base - 8)], fill=pal['b'], outline=ink)
            for dx in (-5, 0, 5):
                d.line([(x + dx, base - 15), (x + dx, base - 2)], fill=pal['B'])
            for y in (base - 13, base - 4):
                d.line([(x - 9, y), (x + 9, y)], fill=steel, width=2)

        def helmet(self, d, x, base, plume='r'):
            """Yelmo con penacho, de 13 × 15."""
            d.arc([x - 5, base - 17, x + 8, base - 5], 190, 330, fill=pal[plume], width=3)
            d.pieslice([x - 6, base - 13, x + 6, base - 1], 180, 360, fill=pal['g'], outline=ink)
            d.rectangle([x - 6, base - 7, x + 6, base - 1], fill=pal['G'], outline=ink)
            d.line([(x - 4, base - 5), (x + 4, base - 5)], fill=ink)
            d.line([(x, base - 7), (x, base - 2)], fill=pal['y'])
            d.line([(x - 4, base - 10), (x - 2, base - 11)], fill=white)

        def flag(self, d, x, y, h, color):
            """Pendón colgado con una espada bordada, de 15 de ancho."""
            shade = mix(pal[color], ink, 0.3)
            d.rectangle([x - 8, y, x + 8, y + 2], fill=pal['y'], outline=ink)
            d.polygon([(x - 7, y + 3), (x + 7, y + 3), (x + 7, y + h), (x, y + h - 6), (x - 7, y + h)], fill=pal[color],
                      outline=ink)
            d.line([(x + 6, y + 4), (x + 6, y + h - 2)], fill=shade)
            d.line([(x, y + 7), (x, y + h - 12)], fill=pal['y'])
            d.line([(x - 3, y + h - 15), (x + 3, y + h - 15)], fill=pal['y'])

        def torch(self, d, x, y):
            d.rectangle([x - 1, y + 7, x + 1, y + 15], fill=pal['b'], outline=ink)
            d.rectangle([x - 3, y + 6, x + 3, y + 8], fill=steel, outline=ink)
            d.polygon([(x - 3, y + 5), (x - 2, y + 1), (x, y - 4), (x + 2, y + 1), (x + 3, y + 5)], fill=pal['o'],
                      outline=pal['R'])
            d.line([(x, y), (x, y + 4)], fill=(255, 236, 150))

        def ingots(self, d, x, base, color=(196, 202, 214)):
            """Tres lingotes apilados, de 21 × 11."""
            for dx, dy in ((-5, 0), (5, 0), (0, 5)):
                d.polygon([(x + dx - 5, base - dy), (x + dx - 3, base - dy - 5), (x + dx + 3, base - dy - 5),
                           (x + dx + 5, base - dy)], fill=color, outline=ink)
                d.line([(x + dx - 2, base - dy - 4), (x + dx + 2, base - dy - 4)], fill=white)

        def floor(self, d, y0, y1):
            """Suelo de losas con un listón de acero."""
            stone = (104, 100, 108)
            d.rectangle([4, y0, width - 5, y1], fill=stone, outline=self.edge)
            d.line([(5, y0 + 1), (width - 6, y0 + 1)], fill=mix(stone, white, 0.4))
            for x in range(24, width - 8, 22):
                d.line([(x, y0 + 2), (x - 3, y1 - 1)], fill=mix(stone, ink, 0.35))

        def beam(self, d, x0, x1, y):
            """Viga de la que cuelgan las armas."""
            d.rectangle([x0, y, x1, y + 3], fill=(66, 44, 34), outline=ink)
            d.line([(x0 + 1, y + 1), (x1 - 1, y + 1)], fill=(120, 84, 60))

        def rail(self, d, x0, x1, y, color):
            """Lo que une los nodos de una rama."""
            d.rectangle([x0, y - 2, x1, y + 2], fill=ink)
            d.rectangle([x0, y - 1, x1, y + 1], fill=mix(pal[color], ink, 0.25))
            d.line([(x0, y - 1), (x1, y - 1)], fill=mix(pal[color], white, 0.35))

        def arrow(self, d, x, y):
            """Flecha del ingrediente al arma, de 13 × 11."""
            shape = [(x - 6, y - 2), (x, y - 2), (x, y - 6), (x + 6, y), (x, y + 6), (x, y + 2), (x - 6, y + 2)]
            d.polygon(shape, fill=ember, outline=ink)
            d.line([(x - 5, y - 1), (x + 1, y - 1)], fill=(255, 214, 140))

        def redraw(self, d, icons_here, first):
            """El suelo tapa las placas de su fila: se vuelven a dibujar encima."""
            for i, kind in icons_here.items():
                if i >= first:
                    cx, cy = m.center(i)
                    self.tile(d, cx, cy, mj.ICON_COLORS.get(kind) or self.accent)
                    mj.ICONS[kind](d, cx, cy)

        # ---- escenas

        def decorate(self, d, rows, content):
            if self.menu != 'tree':
                return
            for row, color in zip(TREE_ROWS, BRANCHES.values()):
                y = m.center(row)[1]
                self.rail(d, m.center(row)[0], m.center(row + 2 * NODES[row])[0], y, color)

        def finish(self, d, rows, content, icons_here, sockets):
            last = 17 + (rows - 1) * 18
            base = last + 16
            self.floor(d, last, last + 17)
            if self.menu == 'hub':
                self.beam(d, 6, 74, 20)
                self.beam(d, 101, width - 7, 20)
                self.sword(d, 14, 23, 34)
                self.axe(d, 32, 23, 32)
                self.shield(d, 58, 37, 'r', 10)
                self.shield(d, 118, 37, 'T', 10)
                self.axe(d, 144, 23, 32)
                self.sword(d, 162, 23, 32, 'g')
                self.furnace(d, 23, last + 6, 30)
                self.barrel(d, 70, base, 4)
                self.helmet(d, 48, base)
                self.anvil(d, 119, base)
                self.dummy(d, 152, base)
            elif self.menu == 'family':
                self.beam(d, 6, 74, 18)
                self.beam(d, 101, width - 7, 18)
                for k, x in enumerate((14, 161)):
                    self.flag(d, x, 20, 32, 'RT'[k])
                    self.shield(d, x + 2 * k, last - 9, 'rT'[k], 8)
                for x in (34, 60, 115, 141):
                    self.torch(d, x, 21)
                shelf = last - 21
                for k, x in enumerate((30, 48, 127, 145)):
                    self.helmet(d, x, shelf, 'rynp'[k])
                self.ingots(d, 72, shelf - 1)
                self.ingots(d, 103, shelf - 1, (232, 190, 92))
                self.beam(d, 14, width - 15, shelf)
                self.helmet(d, 18, base)
                self.ingots(d, 40, base - 2)
                self.shield(d, 64, last + 9, 'n', 7)
                self.shield(d, 112, last + 9, 'P', 7)
                self.ingots(d, 136, base - 2, (232, 190, 92))
            elif self.menu == 'tree':
                for x in (34, 68, 108, 142):
                    self.torch(d, x, 21)
                self.shield(d, 143, m.center(9)[1], 'r', 8)
                self.shield(d, 143, m.center(18)[1], 'T', 8)
                self.helmet(d, 40, base)
                self.furnace(d, 66, base, 29)
                self.anvil(d, 104, base)
                self.barrel(d, 132, base, 6)
            elif self.menu == 'weapon':
                self.beam(d, 82, width - 7, 18)
                self.sword(d, 90, 21, 28)
                self.shield(d, 124, 32, 'T', 9)
                self.axe(d, 160, 21, 28)
                self.arrow(d, *m.center(22))
                self.arrow(d, *m.center(24))
                self.furnace(d, 122, base, 27)
                self.anvil(d, 157, base)
                self.ingots(d, 20, base - 2)
                self.ingots(d, 52, base - 2, (232, 190, 92))
            elif self.menu == 'controls':
                self.beam(d, 6, width - 7, 19)
                for k, x in enumerate((14, 162)):
                    self.sword(d, x, 22, 34, 'yg'[k])
                self.dummy(d, 24, base, 5)
                self.barrel(d, 60, base, 6)
                self.helmet(d, 116, base)
                self.dummy(d, 152, base, 5)
            elif self.menu == 'families':
                self.helmet(d, 34, base, 'y')
                self.helmet(d, 52, base)
                self.ingots(d, 70, base - 2)
                self.ingots(d, 106, base - 2, (232, 190, 92))
                self.helmet(d, 124, base, 'n')
                self.helmet(d, 142, base, 'p')
            elif self.menu == 'arsenal':
                for k, x in enumerate((34, 52, 124, 142)):
                    self.shield(d, x, last + 9, 'rTnP'[k], 7)
                self.ingots(d, 70, base - 2)
                self.ingots(d, 106, base - 2, (232, 190, 92))
            self.redraw(d, icons_here, (rows - 1) * 9)

        def frame_border(self, d, h):
            """Pletina de acero con remaches y cantoneras de latón."""
            w = width - 1
            shine, shade = (214, 220, 232), (88, 94, 108)
            for box, y0, y1 in (([0, 0, w, 3], 1, 2), ([0, h - 4, w, h - 1], h - 3, h - 2)):
                d.rectangle(box, fill=steel, outline=ink)
                d.line([(1, y0), (w - 1, y0)], fill=shine)
                d.line([(1, y1), (w - 1, y1)], fill=shade)
            for x0 in (0, w - 3):
                d.rectangle([x0, 0, x0 + 3, h - 1], fill=steel, outline=ink)
                d.line([(x0 + 1, 1), (x0 + 1, h - 2)], fill=shine)
                d.line([(x0 + 2, 1), (x0 + 2, h - 2)], fill=shade)
            for x in range(26, w - 16, 25):
                for y in (1, h - 3):
                    d.rectangle([x, y, x + 1, y + 1], fill=ink)
                    d.point((x, y), fill=white)
            for y in range(28, h - 18, 25):
                for x in (1, w - 2):
                    d.rectangle([x, y, x + 1, y + 1], fill=ink)
                    d.point((x, y), fill=white)
            for x, y in ((0, 0), (w - 7, 0), (0, h - 8), (w - 7, h - 8)):
                d.rectangle([x, y, x + 7, y + 7], fill=(206, 150, 74), outline=ink)
                d.line([(x + 1, y + 1), (x + 6, y + 1)], fill=(250, 214, 140))
                d.rectangle([x + 3, y + 3, x + 4, y + 4], fill=ink)

    mj.FAMILIES['armeria'] = Armeria()
    mj.ICONS.update(icons)
    return mj.FAMILIES['armeria']


def node(tools, m, name, state):
    """Un nodo del árbol: rombo con su dibujo. Gris si está cerrado, con filo de brasa si se puede subir, de oro si está completo."""
    from PIL import Image, ImageDraw, ImageEnhance
    face, rim = {'locked': ((46, 44, 52), (104, 106, 118)), 'open': ((70, 40, 34), (240, 158, 66)),
                 'started': ((32, 62, 40), (122, 204, 96)), 'max': ((92, 62, 20), (255, 224, 116))}[state]
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, 15, 15], 3, fill=face, outline=rim)
    d.line([(3, 14), (12, 14)], fill=m.mix(rim, m.INK, 0.35))
    icon = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    rows = SPRITES['n_' + name]
    tools.sprite(rows)(ImageDraw.Draw(icon), 8 - (1 - len(rows[0]) % 2), 8)
    if state == 'locked':
        icon = ImageEnhance.Brightness(ImageEnhance.Color(icon).enhance(0)).enhance(0.6)
    im.alpha_composite(icon)
    return im


def branch(m, color):
    """Emblema de una rama: gema de su color engastada en acero."""
    from PIL import Image, ImageDraw
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.polygon([(8, 0), (15, 7), (15, 8), (8, 15), (7, 15), (0, 8), (0, 7), (7, 0)], fill=(150, 158, 172), outline=m.INK)
    d.polygon([(8, 3), (12, 7), (12, 8), (8, 12), (7, 12), (3, 8), (3, 7), (7, 3)], fill=color, outline=m.INK)
    d.line([(5, 7), (7, 5)], fill=m.mix(color, m.WHITE, 0.7))
    return im


def veil(tools, icon):
    """Lo que una familia no tiene: tapa el icono de debajo. Con icono, el candado de lo que pide más maestría."""
    from PIL import Image, ImageDraw
    im = Image.new('RGBA', (16, 16), (30, 26, 34, 255))
    d = ImageDraw.Draw(im)
    if icon:
        tools.sprite(SPRITES[icon])(d, 8, 8)
    else:
        d.line([(5, 8), (10, 8)], fill=(92, 88, 102), width=2)
    return im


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
    tools = load('dungeons_menus', ROOT / 'tools' / 'dungeons' / 'menus.py')
    tools.NS, tools.OUT = NS, OUT
    family = armoury(m, mj, tools)
    mj.MENUS_JUGADOR.update(MENUS)
    images = []
    for menu_id, (_, rows, *_rest) in MENUS.items():
        family.menu = menu_id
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
        images.append((menu_id, im))

    items = {'invisible': Image.new('RGBA', (16, 16), (0, 0, 0, 0)), 'absent': veil(tools, None),
             'locked': veil(tools, 'candado')}
    for name, draw in (('previous', m.icon_back), ('next', m.icon_next), ('points', tools.sprite(SPRITES['puntos']))):
        items[name] = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        draw(ImageDraw.Draw(items[name]), 8, 8)
    for name, color in BRANCHES.items():
        items[f'branch_{name}'] = branch(m, tools.PALETTE[color])
    for name in NODE_ICONS:
        for state in ('locked', 'open', 'started', 'max'):
            items[f'node_{name}_{state}'] = node(tools, m, name, state)
    for name, image in items.items():
        tools.flat_item(name, image)

    # En la vista previa, el árbol lleva sus ítems puestos y la ficha, un par de velos.
    shown = dict(images)
    sample = shown['tree'] = shown['tree'].copy()

    def put(image, slot, name):
        x, y = m.slot_xy(slot)
        image.alpha_composite(items[name], (x + 1, y + 1))
    put(sample, 0, 'points')
    nodes = iter(NODE_ICONS)
    for row, name in zip(TREE_ROWS, BRANCHES):
        put(sample, row, f'branch_{name}')
        for n in range(NODES[row]):
            put(sample, row + 2 + 2 * n, f'node_{next(nodes)}_{("max", "started", "open", "locked")[n]}')
    card = shown['family'] = shown['family'].copy()
    for slot, name in ((11, 'absent'), (16, 'absent'), (24, 'absent'), (23, 'locked')):
        put(card, slot, name)
    tools.preview(list(shown.items()), Path(preview_file), scale=3, cols=4)
    print(f'fondos: {len(images)} menús y {len(items)} modelos en {OUT}\nvista previa: {preview_file}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'combat' / 'arte' / 'menus.png')
