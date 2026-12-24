"""Fondos dibujados de los menús de RPGRoll-Items, dentro del pack del jar (namespace rpgroll_items).

Tres familias: «joyero» (los amuletos del jugador), «forja» (los editores de un ítem: el taller donde se hace) y
«armeria» (las listas: la sala donde se guarda). Lo común está en tools/menus_comunes.py. Las casillas son las
constantes de cada GUI: si cambias una aquí, cámbiala también allí (lo vigila MenuArtTest).

Desde la raíz del repo:

    python -I -B tools/items/menus.py
"""
import importlib.util
from pathlib import Path

LIST36 = list(range(36))
PARTS = {40: 'mas', 44: 'volver'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'accesorios': ('joyero', 3, [], {}, [11, 13, 15]),
    'items_admin': ('armeria', 6, list(range(44)), {46: 'mas', 48: 'lupa', 49: 'cofre', 50: 'limpiar'}, []),
    'materiales': ('armeria', 6, list(range(45)), {48: 'volver', 49: 'lupa', 50: 'limpiar'}, []),
    'rarezas': ('armeria', 6, list(range(45)), {49: 'volver'}, []),
    'paquetes': ('armeria', 5, LIST36, {40: 'mas', 44: 'cerrar'}, []),
    'item_editor': ('forja', 6, [], {10: 'etiqueta', 11: 'grafica', 12: 'pergamino', 19: 'tomo', 20: 'pocion_azul', 21: 'gema', 22: 'maniqui',
                                     28: 'yunque', 29: 'rayo', 30: 'chispas', 37: 'mesa_crafteo', 38: 'archivo', 48: 'si', 50: 'cerrar'}, [4]),
    'apariencia': ('forja', 6, list(range(28, 36)), {11: 'etiqueta', 12: 'pergamino', 13: 'simbolo', 14: 'estrella', 15: 'foco', 16: 'escudo',
                                                    22: 'paleta', 49: 'volver'}, [4, 10]),
    'extras_material': ('forja', 3, [], {22: 'volver'}, [4]),
    'estadisticas': ('armeria', 6, list(range(27)) + list(range(36, 44)), {27: 'mas', 44: 'mas', 49: 'volver'}, []),
    'reglas': ('forja', 6, [], {10: 'nivel', 11: 'razas', 12: 'casco', 13: 'pico', 14: 'libro', 15: 'emblema', 16: 'llave', 17: 'monedas', 19: 'mapa',
                                28: 'yunque', 29: 'corazon', 30: 'martillo', 31: 'escudo_roto', 32: 'reloj', 37: 'vender', 38: 'comprar',
                                49: 'volver'}, []),
    'encantamientos': ('armeria', 6, list(range(18)) + list(range(27, 44)), {26: 'mas', 44: 'mas', 49: 'volver'}, []),
    'efectos': ('armeria', 5, LIST36, PARTS, []),
    'engarces': ('armeria', 5, LIST36, PARTS, []),
    'aspectos': ('armeria', 5, LIST36, PARTS, []),
    'mejoras': ('armeria', 5, LIST36, PARTS, []),
    'habilidades': ('armeria', 5, LIST36, PARTS, []),
    'habilidad': ('forja', 4, [], {10: 'etiqueta', 11: 'cambiar', 12: 'rayo', 13: 'reloj', 14: 'diana', 15: 'engranaje', 31: 'volver'}, []),
    'acciones': ('armeria', 5, LIST36, PARTS, []),
    'disparadores': ('armeria', 5, LIST36, {44: 'volver'}, []),
    'recetas': ('armeria', 5, LIST36, {38: 'sin_forma', 39: 'mesa_crafteo', 40: 'horno', 41: 'cortapiedras', 44: 'volver'}, []),
    'datos': ('armeria', 5, LIST36, PARTS, []),
}
# Los títulos van en dorado: sobre el gris de un cofre no se leen. El de los amuletos es el gris de Minecraft.
DARK_TITLE = set(MENUS) - {'accesorios'}

SPRITES = {
    # La gente del taller.
    'herrero': ['..kkkk...', '.kkkkkk..', '..ckck...', '..cBBc...', '.bBBBBb..', 'cdddddcgg', 'c.dddd.gG', '..dddd.b.', '..dYYd.b.', '..dddd...', '..b..b...',
                '.kk..kk..'],
    'encantadora': ['..pppp...', '.pppppp.t', '.yccccy.t', '..ckck..b', '..cccc..b', '.PPPPPP.b', 'PPpyypPcb', 'cPpppp..b', '.Ppppp..b', '.pppppp.b', '.pppppp..',
                    'PPPPPPPP.'],
    'joyera': ['..oooo...', '.oooooo..', '.occcco..', '.ockcko..', '..cccc...', '.ttyytt..', 'tttrtttc.', 'cTtttt.y.', '..tttt.p.', '..tttt...', '.tttttt..',
               'TTTTTTTT.'],
    # El taller.
    'yunque_espada': ['..........oyw', '........ooyy.', '......rroo...', '.dddYrrrddddd', 'GggggggggggGG', '.GGggggggGG..', '...GgggG.....', '...GgggG.....',
                      '..GGgggGG....', '.bbbbbbbbb...', '.BBBBBBBBB...'],
    'fuelle': ['..bbbbb...', '.bBBBBBb..', 'bBrrrrrBgg', '.bBBBBBb..', '..bbbbb...', '...Y.Y....'],
    'barril_armas': ['.w...w..g.', '.w.g.w.gg.', '.w.g.w..b.', 'YyYbYyY.b.', 'bbbbbbbbbb', 'BggggggggB', 'bbbbbbbbbb', 'bBbBbBbBbb', 'BggggggggB', '.bbbbbbbb.'],
    'amoladora': ['...ggg...', '..gGGGg..', '.gGGdGGg.', '.gGdYdGgb', '.gGGdGGgb', '..gGGGg.b', '.bbgggbb.', '.b.....b.', 'bb.....bb'],
    'espada_runica': ['...w...', '..wtw..', '..wtw..', '..wTw..', '..wtw..', '..wtw..', '..wTw..', 'YyyyyyY', '...b...', '...b...', '...y...'],
    'hacha_doble': ['gg.y.gg', 'gggbggg', 'GggbggG', 'gggbggg', 'gg.b.gg', '...b...', '...B...', '...b...', '...b...', '...y...'],
    'escudo_dragon': ['.yyyyyyyy.', 'yrrrrrrrry', 'yrroyyorry', 'yrrroorrry', 'yryyrryyry', 'yrrooorrry', '.yrroorry.', '.yrrrrrry.', '..yrrrry..', '...yyyy...'],
    'armadura_pie': ['...rr...', '..gggg..', '..gkkg..', 'GggggggG', 'gGgyygGg', 'g.gggg.g', '..gGGg..', '..g..g..', '..G..G..', '.bbbbbb.'],
    'tenaza': ['g...g', 'gg.gg', '.ggg.', '..Y..', '.g.g.', '.g.g.', '.b.b.', '.b.b.'],
    # Botones.
    'mesa_crafteo': ['BBBBBBBBBB', 'BccBccBccB', 'BccBccBccB', 'BBBBBBBBBB', 'BccByyBccB', 'BccBYYBccB', 'BBBBBBBBBB', 'BccBccBccB', 'BccBccBccB', 'BBBBBBBBBB'],
    'sin_forma': ['yy.....cc.', 'yy.....cc.', '....tt....', '....tt....', '.........r', 'bb......rr', 'bb...gg.r.', '.....gg...'],
    'horno': ['gggggggggg', 'gGGGGGGGGg', 'gGkkkkkkGg', 'gGkkkkkkGg', 'gGGGGGGGGg', 'gGkkrrkkGg', 'gGkroorkGg', 'gGroyyorGg', 'gggggggggg'],
    'cortapiedras': ['...w..w...', '..wggggw..', '.wggGGggw.', '..gGddGg..', '.wgGddGgw.', 'GGGGGGGGGG', 'gggggggggg', 'gGgggGgggG', 'GGGGGGGGGG'],
    'vender': ['....yyyy.', '...yYYYYy', '...yYyyYy', '...yYYYYy', 'n...yyyy.', 'nn.......', 'nnnnnn...', 'nn.......', 'n........'],
    'comprar': ['....yyyy.', '...yYYYYy', '...yYyyYy', '...yYYYYy', '...ryyyy.', '...rr....', 'rrrrrr...', '...rr....', '...r.....'],
    # El joyero.
    'busto_collar': ['...PPP...', '...PPP...', '..yPPPy..', '.PPyPyPP.', 'PPPPyPPPP', 'PPPPtPPPP', '.PPtTtPP.', '..PPtPP..', '...PPP...', '..YYYYY..'],
    'cofre_joyas': ['.RRRRRRRRR.', 'RrrrrrrrrrR', 'RryrrtrryrR', 'RRRRRRRRRRR', '.y.t.p.y.r.', 'YyYyYyYyYyY', 'rrrrrrrrrrr', 'rrryyyyyrrr', 'rrrryYyrrrr',
                    'RRRRRRRRRRR'],
    'amuleto_sol': ['.Y.....Y.', '..Y...Y..', '...Y.Y...', '..yyyyy..', '.yyoooyy.', '.yoowooy.', '.yyoooyy.', '..yyyyy..', '...y.y...'],
    'amuleto_luna': ['.g.....g.', '..g...g..', '...g.g...', '..tttt...', '.ttww....', '.twt.....', '.ttww..t.', '..ttttt..', '...ttt...'],
    'amuleto_hoja': ['.b.....b.', '..b...b..', '...b.b...', '....N....', '...nnN...', '..nnNnn..', '..nNnnn..', '...nnn...', '....N....'],
    'rubi': ['.rrrrr.', 'rwrrrrR', 'rrrrrRR', '.rrrRR.', '..rRR..'],
    'zafiro': ['..ttt..', '.twttT.', 'twttttT', '.tttTT.', '..tTT..', '...T...'],
    'anillo': ['...ttt...', '..ttwtt..', '...ttt...', '..yyYyy..', '.yy...yy.', '.y.....y.', '.yy...yy.', '..yyyyy..'],
}

SHELF = {
    'items_admin': (('barril_armas', 52), ('armadura_pie', 124), ('escudo_dragon', 142)),
    'materiales': (('pila_libros', 34), ('yunquito', 52), ('barril_armas', 124), ('herrero', 142)),
    'rarezas': (('zafiro', 16), ('amuleto_sol', 32), ('cofre_joyas', 48), ('anillo', 64), ('joyera', 112), ('rubi', 127), ('amuleto_luna', 142), ('zafiro', 158)),
    'paquetes': (('barril', 14), ('cofre', 30), ('barril_armas', 46), ('mochila', 60), ('herrero', 107), ('armadura_pie', 122), ('escudo_dragon', 138)),
    'estadisticas': (('escudo_dragon', 28), ('hacha_doble', 43), ('armadura_pie', 58), ('herrero', 112), ('globo', 128), ('orbe', 143)),
    'encantamientos': (('velon', 14), ('pila_libros', 28), ('espada_runica', 43), ('orbe', 57), ('encantadora', 112), ('tomo_verde', 128), ('caldero', 144), ('velon', 160)),
    'efectos': (('pocion_roja', 14), ('pocion_azul', 29), ('caldero', 45), ('pocion_verde', 61), ('encantadora', 107), ('pocion_roja', 122), ('matraz', 138)),
    'engarces': (('zafiro', 14), ('anillo', 30), ('cofre_joyas', 46), ('rubi', 62), ('joyera', 107), ('busto_collar', 122), ('amuleto_luna', 138)),
    'aspectos': (('armadura_pie', 14), ('espada_runica', 28), ('maniqui', 42), ('yelmo', 58), ('joyera', 107), ('armadura_pie', 122), ('escudo_dragon', 138)),
    'mejoras': (('velon', 14), ('amoladora', 28), ('lingotes', 44), ('yunquito', 60), ('herrero', 107), ('barril_armas', 122), ('hacha_doble', 138)),
    'habilidades': (('orbe', 14), ('pila_libros', 29), ('encantadora', 45), ('baculo', 60), ('espada_runica', 107), ('caldero', 122), ('velon', 138)),
    'acciones': (('bomba', 14), ('campana', 29), ('pocion_azul', 45), ('baculo_brasa', 60), ('encantadora', 107), ('orbe', 122), ('pocion_roja', 138)),
    'disparadores': (('diana', 14), ('espada_runica', 30), ('escudo_dragon', 45), ('hacha_doble', 60), ('palanca', 76), ('herrero', 92), ('barril_armas', 107), ('bomba', 122),
                     ('campana', 138)),
    'recetas': (('herrero', 14), ('lingotes', 32), ('barril_armas', 124), ('amoladora', 141)),
    'datos': (('velon', 14), ('pila_libros', 29), ('archivo', 44), ('cronista', 60), ('pila_libros', 107), ('globo', 122), ('velon', 138)),
}
STRIP = {
    'joyero': (('zafiro', 85), ('anillo', 99), ('amuleto_luna', 113), ('rubi', 127), ('amuleto_sol', 140), ('zafiro', 154)),
    'forja': (('velon', 85), ('tenaza', 98), ('yunquito', 112), ('tenaza', 126), ('lingotes', 139), ('velon', 153)),
    'armeria': (('velon', 85), ('espada_runica', 98), ('escudo_dragon', 112), ('hacha_doble', 126), ('orbe', 139), ('velon', 153)),
}


def families(kit, Base):
    ink, mix, width = kit.ink, kit.mix, kit.width

    class Joyero(Base):
        name = 'joyero'
        base, light, dark, edge = (126, 52, 96), (178, 92, 140), (84, 32, 68), (36, 12, 32)
        slot_fill, slot_shadow, slot_light = (62, 24, 54), (38, 14, 36), (188, 110, 152)
        plate, plate_edge = (244, 226, 222), (36, 12, 32)
        tile_face = (52, 20, 46)
        mark = (250, 208, 96)
        ground, shadow = (150, 92, 58), (44, 16, 36)

        def material(self, d, x0, y0, x1, y1):
            """Terciopelo acolchado con botones de oro."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    a, b = (x + y) % 16, (x - y) % 16
                    if a == 0 or b == 0:
                        d.point((x, y), fill=(98, 38, 78))
                    elif a == 1 or b == 15:
                        d.point((x, y), fill=(150, 68, 116))
                    if a == 0 and b == 0:
                        d.point((x, y), fill=(250, 214, 120))

        def scene_accesorios(self, d, bottom):
            """El tocador de la joyera: la ventana, el espejo y los collares colgados."""
            self.material(d, 4, 16, width - 5, bottom)
            d.rectangle([8, 18, 40, 48], fill=(166, 108, 62), outline=ink)
            for y in range(20, 47):
                d.line([(10, y), (38, y)], fill=mix((26, 22, 66), (128, 88, 160), (y - 20) / 27))
            for k in range(14):
                d.point((11 + (k * 11) % 27, 21 + (k * 7) % 24), fill=(255, 246, 206))
            d.ellipse([25, 22, 35, 32], fill=(246, 240, 214))
            d.line([(24, 20), (24, 46)], fill=(166, 108, 62))
            d.line([(10, 33), (38, 33)], fill=(166, 108, 62))
            d.ellipse([137, 17, 167, 49], fill=(222, 176, 88), outline=ink)
            d.ellipse([140, 20, 164, 46], fill=(150, 190, 214), outline=ink)
            for k in range(3):
                d.line([(146 + k * 4, 38 - k), (155 + k * 3, 24 + k * 2)], fill=(214, 236, 246))
            d.rectangle([46, 19, 131, 20], fill=(222, 176, 88), outline=ink)
            for name, x in (('amuleto_sol', 54), ('anillo', 72), ('amuleto_luna', 88), ('amuleto_hoja', 105), ('amuleto_sol', 122)):
                kit.icons[name](d, x, 26)
            y = bottom - 5
            d.rectangle([4, y, width - 5, bottom], fill=(150, 92, 58), outline=ink)
            d.line([(5, y + 1), (width - 6, y + 1)], fill=(206, 144, 92))
            for name, x in (('velon', 13), ('busto_collar', 28), ('cofre_joyas', 52), ('joyera', 71), ('busto_collar', 88), ('rubi', 104), ('cofre_joyas', 122),
                            ('busto_collar', 148), ('velon', 163)):
                self.put(d, name, x, y)

        def frame_border(self, d, h):
            """Caja de caoba con filo de oro y perlas."""
            kit.box(d, h, (112, 50, 40), (176, 96, 72), (68, 26, 28))
            for k in range(15, width - 13, 8):
                for y in (1, h - 3):
                    d.point([(k, y), (k + 1, y), (k, y + 1), (k + 1, y + 1)], fill=(250, 238, 226))
            for k in range(15, h - 13, 8):
                for x in (1, width - 3):
                    d.point([(x, k), (x + 1, k), (x, k + 1), (x + 1, k + 1)], fill=(250, 238, 226))
            kit.corners(d, h, 13, (252, 218, 124), (178, 126, 54))

    class Forja(Base):
        name = 'forja'
        base, light, dark, edge = (96, 82, 84), (140, 120, 116), (62, 50, 56), (24, 16, 22)
        slot_fill, slot_shadow, slot_light = (48, 38, 44), (28, 20, 28), (146, 124, 116)
        plate, plate_edge = (232, 214, 196), (24, 16, 22)
        tile_face = (40, 28, 34)
        mark = (244, 142, 50)
        ground, shadow = (112, 78, 62), (34, 22, 26)

        def material(self, d, x0, y0, x1, y1):
            """Piedra ahumada, con alguna junta al rojo."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for r, y in enumerate(range(y0, y1 + 1, 8)):
                d.line([(x0, y), (x1, y)], fill=self.dark)
                for k, x in enumerate(range(x0 + (r % 2) * 8, x1 + 1, 16)):
                    e = min(y + 7, y1)
                    d.line([(x, y), (x, e)], fill=self.dark)
                    if (k * 7 + r * 3) % 5 == 0 and y < e and x < x1:
                        d.rectangle([x + 1, y + 1, min(x + 15, x1), e], fill=(106, 90, 90))
                    if y < e and x < x1:
                        d.line([(x + 1, y + 1), (min(x + 14, x1), y + 1)], fill=(116, 100, 98))
                    if (k * 5 + r * 11) % 13 == 0 and x + 12 < x1 and y + 1 <= y1:
                        d.line([(x + 6, y), (x + 12, y)], fill=(222, 104, 48))

        def big(self, d, name, x, base, k):
            """La pieza a `k` píxeles por punto, apoyada en `base`."""
            from PIL import Image, ImageDraw
            rows = kit.rows[name]
            w, h = len(rows[0]) + 2, len(rows) + 2
            small = Image.new('RGBA', (w, h))
            kit.icons[name](ImageDraw.Draw(small), len(rows[0]) // 2 + 1, len(rows) // 2 + 1)
            for py in range(h):
                for px in range(w):
                    color = small.getpixel((px, py))
                    if color[3]:
                        cx, cy = x - w * k // 2 + px * k, base - h * k + py * k
                        d.rectangle([cx, cy, cx + k - 1, cy + k - 1], fill=color[:3])

        def hearth(self, d, x0, y0, x1, y1):
            """El hogar encendido, con su campana hasta el techo."""
            mid = (x0 + x1) // 2
            d.polygon([(mid - 9, 16), (mid + 9, 16), (x1 + 2, y0), (x0 - 2, y0)], fill=(82, 66, 68), outline=ink)
            d.line([(mid - 8, 17), (x0, y0 - 1)], fill=(134, 112, 108))
            d.rectangle([x0 - 3, y0, x1 + 3, y0 + 4], fill=(150, 122, 108), outline=ink)
            d.rectangle([x0, y0 + 5, x1, y1], fill=(110, 88, 84), outline=ink)
            for k, y in enumerate(range(y0 + 10, y1, 6)):
                for x in range(x0 + 2 + (k % 2) * 5, x1 - 5, 10):
                    d.rectangle([x, y, x + 6, y + 3], outline=(80, 62, 64))
            a, b, c = x0 + 6, x1 - 6, y0 + 11
            d.rectangle([a, c, b, y1], fill=(34, 14, 18), outline=ink)
            half = (b - a) // 2
            for k, tone in enumerate(((142, 34, 42), (222, 68, 60), (244, 142, 50), (250, 208, 96), (255, 246, 206))):
                w, top = half - 2 - k * max(2, half // 5), c + 4 + k * (y1 - c - 6) // 5
                if w > 0:
                    d.chord([mid - w, top, mid + w, 2 * y1 - top], 180, 360, fill=tone)
            d.rectangle([x0, y1 + 1, x1, y1 + 3], fill=(150, 122, 108), outline=ink)
            for k in range(9):
                d.point((a + 2 + (k * 7) % max(1, b - a - 3), c + 1 + (k * 5) % 9), fill=(255, 190, 90))

        def rail(self, d, x0, x1, tools):
            """La barra de la pared con las herramientas colgadas."""
            d.rectangle([x0, 18, x1, 19], fill=(168, 114, 70), outline=ink)
            step = (x1 - x0) // max(1, len(tools))
            for k, name in enumerate(tools):
                kit.icons[name](d, x0 + step // 2 + k * step, 20 + len(kit.rows[name]) // 2)

        def floor(self, d, bottom, cast, y=None):
            y = y or bottom - 5
            d.rectangle([4, y, width - 5, bottom], fill=(120, 84, 62), outline=ink)
            d.line([(5, y + 1), (width - 6, y + 1)], fill=(176, 126, 88))
            for name, x in cast:
                self.put(d, name, x, y)

        def workshop(self, d, bottom, left, right, cast):
            """El taller de cada editor: herramientas a los lados de la muestra y el banco abajo."""
            self.material(d, 4, 16, width - 5, bottom)
            for x, y in ((18, 40), (158, 40)):
                for r, tone in ((26, 0.1), (18, 0.2), (10, 0.32)):
                    for dy in range(-r, r + 1):
                        for dx in range(-r, r + 1):
                            if dx * dx + dy * dy <= r * r and (dx + dy) % 2 == 0 and 4 <= x + dx <= width - 5 and 16 <= y + dy < bottom:
                                d.point((x + dx, y + dy), fill=mix(self.base, (255, 150, 70), tone))
            self.rail(d, 9, 75, left)
            self.rail(d, 101, 167, right)
            self.floor(d, bottom, cast)

        def scene_item_editor(self, d, bottom):
            """La gran fragua, con una espada recién sacada del fuego."""
            self.material(d, 4, 16, width - 5, bottom)
            self.rail(d, 9, 75, ('martillo', 'tenaza', 'hacha_doble', 'tenaza'))
            for r, tone in ((44, 0.1), (32, 0.2)):
                for dy in range(-r // 2, r // 2 + 1):
                    for dx in range(-r, r + 1):
                        if dx * dx + 4 * dy * dy <= r * r and (dx + dy) % 2 == 0 and 4 <= 136 + dx <= width - 5:
                            d.point((136 + dx, 100 + dy), fill=mix(self.base, (255, 150, 70), tone))
            self.hearth(d, 108, 44, 164, 92)
            self.floor(d, bottom, (('barril_armas', 14), ('escudo_dragon', 31), ('lingotes', 47), ('fuelle', 62), ('herrero', 88)), bottom - 5)
            d.rectangle([102, 108, width - 5, 111], fill=(120, 84, 62), outline=ink)
            self.big(d, 'yunque_espada', 136, 109, 2)
            for name, x in (('velon', 111), ('armadura_pie', 126), ('amoladora', 143), ('espada_runica', 160)):
                self.put(d, name, x, bottom - 5)

        def scene_apariencia(self, d, bottom):
            self.workshop(d, bottom, ('espada_runica', 'hacha_doble', 'paleta'), ('tenaza', 'martillo', 'espada_runica'),
                          (('velon', 13), ('armadura_pie', 27), ('maniqui', 42), ('escudo_dragon', 57), ('zafiro', 71), ('joyera', 107), ('yelmo', 122), ('armadura_pie', 138),
                           ('barril_armas', 153)))

        def scene_extras_material(self, d, bottom):
            self.workshop(d, bottom, ('paleta', 'tenaza', 'martillo'), ('hacha_doble', 'tenaza', 'espada_runica'),
                          (('armadura_pie', 14), ('pocion_roja', 29), ('pocion_azul', 43), ('calavera', 59), ('joyera', 107), ('yelmo', 122), ('armadura_pie', 138), ('velon', 153)))

        def scene_reglas(self, d, bottom):
            self.workshop(d, bottom, ('martillo', 'tenaza', 'hacha_doble'), ('espada_runica', 'tenaza', 'martillo'),
                          (('velon', 13), ('guerrero', 27), ('mago', 42), ('elfo', 57), ('pila_libros', 72), ('cronista', 106), ('balanza', 121), ('barril_armas', 138),
                           ('velon', 154)))

        def scene_habilidad(self, d, bottom):
            self.workshop(d, bottom, ('espada_runica', 'baculo', 'hacha_doble'), ('baculo_brasa', 'espada_runica', 'tenaza'),
                          (('velon', 13), ('orbe', 27), ('pila_libros', 41), ('caldero', 57), ('orbe', 72), ('encantadora', 107), ('espada_runica', 122), ('baculo', 136),
                           ('pila_libros', 151)))

        def frame_border(self, d, h):
            """Hierro remachado."""
            kit.box(d, h, (78, 76, 88), (134, 132, 146), (44, 42, 54))
            for k in range(18, width - 14, 14):
                for y in (1, h - 3):
                    d.rectangle([k, y, k + 1, y + 1], fill=(206, 142, 66))
            for k in range(18, h - 14, 14):
                for x in (1, width - 3):
                    d.rectangle([x, k, x + 1, k + 1], fill=(206, 142, 66))
            kit.corners(d, h, 14, (244, 168, 88), (158, 84, 44))

    class Armeria(Base):
        name = 'armeria'
        base, light, dark, edge = (62, 94, 74), (108, 148, 112), (38, 62, 54), (16, 28, 26)
        slot_fill, slot_shadow, slot_light = (34, 52, 46), (20, 32, 30), (116, 152, 116)
        plate, plate_edge = (232, 222, 192), (16, 28, 26)
        tile_face = (26, 40, 38)
        mark = (244, 190, 84)
        ground, shadow = (150, 100, 62), (30, 30, 28)

        def material(self, d, x0, y0, x1, y1):
            """Fieltro verde entre listones de roble."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for y in range(y0, y1 + 1):
                for x in range(x0 + y % 2, x1 + 1, 4):
                    d.point((x, y), fill=(56, 86, 68) if (x + y) % 3 else (72, 106, 84))
            for x in range(x0 + 14, x1, 36):
                d.rectangle([x, y0, min(x + 3, x1), y1], fill=(126, 82, 52))
                d.line([(x, y0), (x, y1)], fill=(172, 118, 76))
                d.line([(min(x + 3, x1), y0), (min(x + 3, x1), y1)], fill=(76, 48, 36))

        def wall(self, d, y0, y1):
            self.material(d, 4, y0, width - 5, y1)

        def frame_border(self, d, h):
            """Roble con flejes de latón."""
            kit.box(d, h, (134, 86, 54), (194, 136, 88), (82, 50, 38))
            for k in range(14, width - 12, 9):
                for y in (1, h - 2):
                    d.line([(k, y), (k + 4, y)], fill=(108, 68, 44))
            for k in range(14, h - 12, 9):
                for x in (1, width - 2):
                    d.line([(x, k), (x, k + 4)], fill=(108, 68, 44))
            kit.corners(d, h, 13, (250, 214, 122), (172, 124, 54))

    return Joyero(), Forja(), Armeria()


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)
    kit = comunes.Kit('items', SPRITES, rim=(255, 158, 122))
    # Los extras que no admite el material no se enseñan: van en el ítem, con su placa.
    items = {'color': kit.plated('gotas'), 'cabeza': kit.plated('calavera'), 'adorno': kit.plated('peto')}
    kit.write(MENUS, families(kit, kit.base(DARK_TITLE, STRIP, SHELF)), items, {
        'items_admin': {44: 'next', 45: 'previous', 53: 'next'}, 'materiales': {45: 'previous', 53: 'next'},
        'estadisticas': {45: 'previous', 53: 'next'}, 'extras_material': {11: 'color', 13: 'cabeza', 15: 'adorno'},
        'apariencia': {slot: 'on' if slot % 3 else 'off' for slot in range(28, 36)}})


if __name__ == '__main__':
    main()
