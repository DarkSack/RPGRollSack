"""Fondos dibujados de los menús de RPGRoll-Mobs, dentro del pack del jar (namespace rpgroll_mobs).

Tres familias: «cuaderno» (el bestiario y la lista de criaturas: el álbum de un cazador), «guarida» (los editores: el
laboratorio donde se hacen los monstruos) y «altar» (/altares: piedra labrada de noche y un círculo de runas). Lo común
está en tools/menus_comunes.py. Las casillas son las constantes de cada GUI: si cambias una aquí, cámbiala también allí
(lo vigilan MenuArtTest y AltarsGUITest).

Desde la raíz del repo:

    python -I -B tools/mobs/menus.py
"""
import importlib.util
import math
from pathlib import Path

ROWS = 6
LIST = [row * 9 + col for row in range(1, 5) for col in range(4)]
ALTAR = [row * 9 + col for row in range(1, 4) for col in range(5, 8)]
OFFERING = 42


def altar_family(m, mj):
    ink, mix, width = m.INK, m.mix, m.W
    stone, moss, rune, gold = (58, 66, 72), (74, 104, 72), (96, 214, 190), (214, 172, 84)

    class Altar(mj.Family):
        name = 'altar'
        base, light, dark, edge = stone, (98, 110, 116), (34, 40, 46), (12, 14, 18)
        slot_fill, slot_shadow, slot_light = (28, 33, 38), (12, 14, 18), (92, 104, 110)
        plate, plate_edge, accent = (172, 180, 178), (12, 14, 18), rune
        tile_face, tile_rim = (24, 28, 32), gold

        def fill(self, d, x0, y0, x1, y1):
            d.rectangle([x0, y0, x1, y1], fill=(36, 42, 48))
            for k, y in enumerate(range(y0, y1 + 1, 12)):
                for n, x in enumerate(range(x0 - (k % 2) * 11, x1 + 1, 22)):
                    xa, xb, yb = max(x, x0), min(x + 20, x1), min(y + 10, y1)
                    if xb <= xa or yb <= y:
                        continue
                    seed = (k * 5 + n * 11 + y0) % 13
                    tone = mix(stone, (44, 50, 56), (seed % 4) / 4)
                    d.rectangle([xa, y, xb, yb], fill=tone)
                    d.line([(xa, y), (xb, y)], fill=mix(tone, (255, 255, 255), 0.14))
                    d.line([(xa, yb), (xb, yb)], fill=mix(tone, ink, 0.35))
                    if seed in (2, 7, 11) and xb - xa > 12 and yb - y > 8:
                        for mx in range(8):
                            d.point((xa + 2 + mx + seed % 4, yb - (mx * seed) % 3), fill=moss)

        def pill(self, d, x1):
            slab = (30, 36, 40)
            d.rectangle([4, 4, x1, 15], fill=slab, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(slab, (255, 255, 255), 0.2))
            d.rectangle([5, 5, 6, 14], fill=rune)

        def candle(self, d, cx, base, tall):
            """Vela con su luz; `base` es el suelo."""
            px = d._image.load()
            for y in range(base - tall - 14, base + 4):
                for x in range(cx - 13, cx + 14):
                    t = 1 - math.hypot(x - cx, y - (base - tall - 2)) / 13
                    if t > 0 and 3 < x < width - 4:
                        px[x, y] = (*mix(px[x, y][:3], (255, 190, 96), 0.45 * (1 + int(t * 3)) / 3), 255)
            d.rectangle([cx - 2, base - tall, cx + 2, base], fill=(226, 212, 178), outline=ink)
            d.line([(cx - 1, base - tall + 1), (cx - 1, base - 1)], fill=(248, 240, 214))
            d.polygon([(cx - 1, base - tall - 2), (cx, base - tall - 6), (cx + 1, base - tall - 2)], fill=(255, 176, 64))
            d.point((cx, base - tall - 3), fill=(255, 240, 180))

        def banner(self, d, y0, y1):
            """Noche con luna, copas de árboles y piedras en pie."""
            for y in range(y0, y1 + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((18, 24, 44), (44, 70, 78), (y - y0) / (y1 - y0)))
            for n in range(26):
                d.point((8 + (n * 37) % (width - 16), y0 + 1 + (n * 5) % 9), fill=(170, 190, 210))
            cx = width // 2
            d.ellipse([cx - 7, y0 + 1, cx + 7, y0 + 15], fill=(232, 236, 214))
            d.point([(cx - 3, y0 + 6), (cx + 2, y0 + 10), (cx + 3, y0 + 5)], fill=(196, 202, 180))
            for x in range(2, width - 2, 9):
                h = 5 + (x * 7) % 5
                if abs(x - cx) > 16:
                    d.polygon([(x, y1), (x + 5, y1 - h), (x + 10, y1)], fill=(16, 30, 32))
            for x, h in ((cx - 24, 10), (cx - 14, 7), (cx + 11, 7), (cx + 21, 10)):
                d.rectangle([x, y1 - h, x + 4, y1], fill=(70, 80, 88), outline=ink)
                d.point((x + 2, y1 - h + 3), fill=rune)
            d.rectangle([4, y0, width - 5, y1], outline=self.edge)

        def decorate(self, d, rows, content):
            """Losa del altar con su círculo de runas, y la rama que baja a la ofrenda."""
            cx, cy = m.center(24)
            ox, oy = m.center(OFFERING)
            d.rectangle([cx - 37, cy - 28, cx + 37, cy + 28], fill=(42, 49, 55), outline=ink)
            d.line([(cx, cy + 28), (cx, oy)], fill=rune)
            for step in range(120):
                a = math.tau * step / 120
                x, y = round(cx + 34 * math.cos(a)), round(cy + 34 * math.sin(a))
                if abs(y - cy) < 28:
                    d.point((x, y), fill=rune if step % 10 < 7 else mix(rune, ink, 0.5))
            for sx in (-1, 1):
                for sy in (-1, 1):
                    x, y = cx + sx * 34, cy + sy * 25
                    d.line([(x - 2, y), (x + 2, y)], fill=gold)
                    d.line([(x, y - 2), (x, y + 2)], fill=gold)

        def finish(self, d, rows, content, icons, sockets):
            top = 17 + rows * 18
            d.rectangle([4, top - 18, width - 5, top - 1], fill=(34, 40, 46), outline=self.edge)
            d.line([(5, top - 17), (width - 6, top - 17)], fill=self.light)
            for x, tall in ((98, 6), (107, 9), (151, 9), (160, 6)):
                self.candle(d, x, top - 3, tall)
            ox, oy = m.center(OFFERING)
            self.tile(d, ox, oy, rune)

    mj.FAMILIES['altar'] = Altar()


LIST36, LIST45 = list(range(36)), list(range(45))
ADMIN = {40: 'mas', 44: 'volver'}

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'bestiario': ('cuaderno', 6, LIST45, {49: 'libro'}, []),
    'criaturas': ('cuaderno', 6, LIST45, {46: 'mas', 48: 'lupa', 50: 'limpiar'}, [49]),
    'criatura': ('guarida', 6, [], {10: 'etiqueta', 11: 'maniqui', 12: 'barras', 13: 'escudo', 14: 'cerebro', 15: 'garra', 16: 'rayo', 19: 'jefe', 20: 'cofre', 21: 'corona',
                                    22: 'dialogo', 23: 'huevo_monstruo', 24: 'archivo', 48: 'si', 50: 'cerrar'}, [4]),
    'identidad': ('guarida', 4, list(range(18, 26)), {10: 'etiqueta', 11: 'paleta', 12: 'estandarte', 13: 'nivel', 14: 'estrella', 15: 'pergamino', 26: 'mas', 31: 'volver'}, []),
    'modelo': ('guarida', 4, list(range(18, 24)), {10: 'huevo_monstruo', 11: 'escala', 14: 'maniqui', 15: 'espejo', 31: 'volver'}, [12, 13]),
    'estadisticas': ('guarida', 5, LIST36, ADMIN, []),
    'resistencias': ('guarida', 5, [slot for slot in range(35) if slot != 17], {17: 'escudo', 35: 'corazon_roto', 44: 'volver'}, []),
    'ia': ('guarida', 5, list(range(7)) + list(range(18, 26)), {9: 'catalejo', 10: 'corazon_roto', 11: 'bota_alada', 12: 'valla', 26: 'bandera', 44: 'volver'}, []),
    'habilidades': ('guarida', 5, LIST36, ADMIN, []),
    'habilidad': ('guarida', 4, [], {10: 'etiqueta', 11: 'numeral', 12: 'rayo', 13: 'reloj', 14: 'dado', 15: 'pergamino', 16: 'engranaje', 31: 'volver'}, []),
    'disparadores': ('guarida', 3, list(range(21)), {26: 'volver'}, []),
    'acciones': ('guarida', 5, LIST36, ADMIN, []),
    'fases': ('guarida', 5, LIST36, ADMIN, []),
    'fase': ('guarida', 5, list(range(18, 26)) + list(range(27, 35)), {9: 'numeral', 10: 'corazon', 11: 'paleta', 12: 'etiqueta', 13: 'dialogo', 14: 'chispas', 26: 'barras',
                                                                      35: 'garra', 44: 'volver'}, []),
    'botin': ('guarida', 5, LIST36, ADMIN, []),
    'barra_jefe': ('guarida', 3, [], {12: 'segmentos', 13: 'etiqueta', 22: 'volver'}, [10, 11]),
    'dialogos': ('guarida', 5, LIST36, ADMIN, []),
    'aparicion': ('guarida', 5, [18, 19, 20, 21, 23, 24, 25] + list(range(27, 35)), {10: 'bajar', 11: 'subir', 12: 'reloj', 13: 'gotas', 14: 'regla', 15: 'pesa', 22: 'arbolito',
                                                                                  26: 'mundo', 35: 'valla', 44: 'volver'}, [9]),
    'datos': ('guarida', 5, LIST36, ADMIN, []),
    'aspectos': ('guarida', 5, LIST36, ADMIN, []),
}
# Los interruptores: el menú pone <nombre>_on o <nombre>_off (MobMenus.lamp).
LAMPS = {'todas': 'libros', 'brillo': 'orbe', 'invisible': 'fantasma', 'barra': 'corona', 'natural': 'huevo_monstruo'}

SPRITES = {
    # Los monstruos.
    'zombi': ['..nnnn...', '..nnnn...', '..knnk...', '..nNNn...', '.TTTTTnnn', '.TtTtTnnn', '.TTTTT...', '.nTTTT...', '.nPPPP...', '..PPPP...', '..PP.PP..', '..dd.dd..'],
    'esqueleto': ['..wwww..b', '..wwww.b.', '..kwwk.bg', '..wkkw.bg', '...ww..bg', '.wwgwwwwg', '.w.ww..bg', '.wwgww.bg', '...ww..b.', '..wwww..b', '..w..w...', '..w..w...',
                  '.ww..ww..'],
    'creeper': ['nnnnnn', 'nknnkn', 'nknnkn', 'nnkknn', 'nkkkkn', 'nknnkn', '.nNnn.', '.nnnN.', '.Nnnn.', '.nnNn.', 'nnnnnn', 'nN..Nn', 'kk..kk'],
    'arana': ['..d......d..', '.d.d.dd.d.d.', 'd..dddddd..d', '..ddrddrdd..', '.dddrddrddd.', 'd.dddddddd.d', 'd..drrrrd..d', '..d.d..d.d..', '.d..d..d..d.'],
    'fantasma': ['..wwwww..', '.wwwwwww.', 'wwkwwkwwg', 'wwkwwkwwg', 'wwwwwwwwg', 'wwwkkwwwg', 'wwwkkwwwg', 'wwwwwwwgg', 'w.wwgww.g', '...w..g..'],
    'slime': ['.nnnnnnn.', 'nwnnnnnnn', 'nnkknkknN', 'nnkknkknN', 'nnnnnnnnN', 'nnnnkknnN', 'NnnnnnnNN', '.NNNNNNN.'],
    'murcielago': ['p.........p', 'pp..k.k..pp', 'pPp.PPP.pPp', 'pPPPrPrPPPp', '.pPPPPPPPp.', '..p.PwP.p..', '.....P.....'],
    'dragoncito': ['.......y..y', '.......ppp.', '..pp..pprpp', '.pPPp.ppppp', 'pPPPPppp...', 'pP.PPppp...', 'p...pppyy..', '...ppppyy..', 'p.pppppyy..', 'pppp.pp.pp.', '.....yy.yy.'],
    'golem': ['...ggg...', '...rgr...', '...gGg...', 'gggggggGG', 'ggGgngGGG', 'gg.gggGGG', 'gg.gnG.GG', 'gg.ggG.GG', 'GG.ggG.GG', '...g.G...', '..gg.GG..'],
    # El laboratorio.
    'barras': ['r..........', 'rrrrrrrrr..', 'r..........', '...........', 'y..........', 'yyyyyy.....', 'y..........', '...........', 't..........', 'tttttttttt.', 't..........'],
    'cerebro': ['...ssssss..', '.sssSssSsss', 'ssSsssSssSs', 'sSssSssssss', 'sssSssSSsSs', 'sSssssSsssq', '.ssSSsssSqq', '..sssSssqq.', '....qqSqq..', '......qq...', '......qq...'],
    'segmentos': ['rrrrrrrrrrr', '...........', 'yyyyy.yyyyy', '...........', 'ttt.ttt.ttt', '...........', 'n.n.n.n.n.n'],
    'garra': ['w..w..w..', 'wg.wg.wg.', 'wg.wg.wg.', '.wg.wg.wg', '.rg.rg.rg', '.rr.rr.rr', '..rr.rr.r', '..rr.rr.r', '...r..r..'],
    'huevo_monstruo': ['...nnn...', '..nnnnn..', '.nwnNNnn.', '.nnnNNnN.', 'nnnnnnnnN', 'nNNnnnNnN', 'nNNnnnnnN', 'nnnnNNnnN', '.nnnNNnN.', '..NNNNN..'],
    'matraz_ojo': ['..bbb..', '..www..', '.t...t.', 't.www.t', 'twwwwwt', 'twTkwwT', 'twkkwwT', 't.www.T', 'tttttTT', 'ddddddd'],
    'matraz_slime': ['..bbb..', '..www..', '.t...t.', 't.....t', 't.nnn.t', 'tnknknT', 'tnnnnnT', 'tnnnnnT', 'tnnnnTT', 'ddddddd'],
    'matraz_murci': ['..bbb..', '..www..', '.t...t.', 'tp...pt', 'tppPppt', 't.rPr.T', 't..P..T', 't.....T', 'tttttTT', 'ddddddd'],
    'bobina': ['..ttt..', '.twwwt.', '..ttt..', '...g...', '.ooooo.', '...g...', '.ooooo.', '...g...', '.ooooo.', '..ggg..', 'ddddddd'],
    'doctora': ['..pppp...', '.pppppp..', '.ptctcp..', '.pccccp..', '.wwrrww..', 'wwwwwwww.', 'cwwggwwcn', '.wwwwww.n', '.wwwwww..', '.wwwwww..', '..d..d...', '.kk..kk..'],
    'ayudante': ['...NNN...', '..NnnnN..', '..knnk...', '.nnnnnn..', '..bbbb...', '.bbBbbb..', 'nbbBbbbn.', 'n.bbbb.n.', '..bbbb...', '..B..B...', '.BB..BB..'],
    'mesa_corte': ['.........gg.', '.nnnnnnnngg.', 'bbbbbbbbbbbb', 'gGGGGGGGGGGg', '.g........g.', '.g..gggg..g.', '.g........g.', 'gg........gg'],
    # El cuaderno.
    'cazador': ['...NNNN...', '..NNNNNN..', '.NNNNNNNN.', '...ckck...', '...cccc..b', '..bbbbbb.b', '.cbbYbbbcb', '..bbYbbb.b', '..bBBBBb.b', '..NNNNNN.b', '..NN..NN.b', '..BB..BB.b'],
    'huella': ['.B..B..', '.B..B.B', '......B', 'B.BBB..', '.BBBBB.', '.BBBBB.', '..BBB..'],
    'pluma_cazador': ['......ww', '....wwwg', '...wwwg.', '..wwwg..', '.wwwg...', '.wgg....', 'b.......', 'k.......'],
    'colmillo': ['yyyyy', 'wwwwg', 'wwwwg', '.wwwg', '.wwg.', '..wg.', '..g..'],
}

SHELF = {
    'bestiario': (('huella', 34), ('zombi', 50), ('murcielago', 68), ('colmillo', 107), ('cazador', 122), ('huella', 139)),
    'criaturas': (('huella', 52), ('colmillo', 140)),
    'estadisticas': (('matraz_ojo', 33), ('golem', 49), ('matraz_slime', 66), ('doctora', 106), ('matraz_murci', 120)),
    'habilidades': (('dragoncito', 34), ('bobina', 50), ('arana', 67), ('matraz_ojo', 105), ('dragoncito', 119)),
    'acciones': (('bobina', 33), ('ayudante', 49), ('bobina', 65), ('mesa_corte', 109)),
    'fases': (('slime', 33), ('zombi', 49), ('golem', 66), ('dragoncito', 106), ('matraz_slime', 120)),
    'botin': (('slime', 33), ('calaverita', 48), ('esqueleto', 65), ('lingotillos', 105), ('copa_oro', 118)),
    'dialogos': (('fantasma', 33), ('zombi', 50), ('esqueleto', 67), ('doctora', 106), ('fantasma', 120)),
    'datos': (('librote', 32), ('matraz_murci', 47), ('librote', 61), ('matraz_ojo', 104), ('librote', 117)),
    'aspectos': (('zombi', 33), ('esqueleto', 49), ('creeper', 65), ('fantasma', 105), ('slime', 119)),
    'disparadores': (('bobina', 86), ('matraz_ojo', 101), ('ayudante', 116), ('bobina', 131)),
}
# El rosa del cerebro no está en la paleta común.
PINKS = {'s': (246, 170, 178), 'S': (222, 134, 150), 'q': (204, 112, 132)}
STRIP = {
    'cuaderno': (('huella', 86), ('colmillo', 99), ('pluma_cazador', 112), ('huella', 126), ('colmillo', 139), ('huella', 153)),
    'guarida': (('slime', 87), ('velon', 101), ('matraz_ojo', 114), ('velon', 128), ('matraz_slime', 141), ('velon', 155)),
}


def families(kit, Base):
    ink, white, mix, width = kit.ink, kit.white, kit.mix, kit.width

    class Cuaderno(Base):
        name = 'cuaderno'
        base, light, dark, edge = (226, 204, 158), (250, 236, 200), (182, 152, 106), (64, 40, 28)
        slot_fill, slot_shadow, slot_light = (204, 178, 130), (150, 120, 80), (250, 238, 206)
        plate, plate_edge = (250, 240, 212), (64, 40, 28)
        tile_face = (92, 58, 40)
        mark = (188, 62, 50)
        ground, shadow = (150, 104, 66), (100, 68, 44)

        def material(self, d, x0, y0, x1, y1):
            """Papel viejo con motas y alguna mancha."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            w, h = x1 - x0 + 1, y1 - y0 + 1
            for k in range(w * h // 34):
                d.point((x0 + (k * 7919 >> 3) % w, y0 + (k * 6151 >> 4) % h), fill=((206, 182, 134), (240, 222, 180))[k % 2])
            for k in range(w * h // 2600):
                x, y = x0 + 8 + (k * 53) % max(1, w - 18), y0 + 3 + (k * 29) % max(1, h - 9)
                if x + 7 <= x1 and y + 5 <= y1:
                    d.arc([x, y, x + 7, y + 5], 20, 300, fill=(202, 172, 122))

        def wall(self, d, y0, y1):
            self.material(d, 4, y0, width - 5, y1)

        def frame_border(self, d, h):
            """Tapas de cuero con pespunte y cantoneras de latón."""
            kit.box(d, h, (122, 66, 44), (176, 106, 72), (78, 40, 32))
            for k in range(14, width - 13, 6):
                for y in (1, h - 3):
                    d.line([(k, y + 1), (k + 2, y + 1)], fill=(236, 204, 146))
            for k in range(14, h - 13, 6):
                for x in (1, width - 3):
                    d.line([(x + 1, k), (x + 1, k + 2)], fill=(236, 204, 146))
            kit.corners(d, h, 12, (250, 214, 112), (178, 128, 54))

    class Guarida(Base):
        name = 'guarida'
        base, light, dark, edge = (82, 72, 104), (124, 110, 150), (54, 46, 74), (22, 18, 32)
        slot_fill, slot_shadow, slot_light = (42, 36, 58), (24, 20, 36), (122, 108, 150)
        plate, plate_edge = (214, 206, 228), (22, 18, 32)
        tile_face = (34, 28, 48)
        mark = (112, 208, 100)
        ground, shadow = (112, 92, 84), (40, 32, 48)

        def material(self, d, x0, y0, x1, y1):
            """Sillares morados con moho en las juntas."""
            d.rectangle([x0, y0, x1, y1], fill=self.base)
            for r, y in enumerate(range(y0, y1 + 1, 9)):
                d.line([(x0, y), (x1, y)], fill=self.dark)
                for n, x in enumerate(range(x0 + (r % 2) * 10, x1 + 1, 20)):
                    e, b = min(x + 19, x1), min(y + 8, y1)
                    d.line([(x, y), (x, b)], fill=self.dark)
                    seed = (r * 5 + n * 11 + y0) % 13
                    if e - x > 4 and b - y > 2:
                        if seed % 4 == 1:
                            d.rectangle([x + 1, y + 1, e, b], fill=(92, 80, 114))
                        d.line([(x + 1, y + 1), (e, y + 1)], fill=(102, 90, 126))
                        if seed in (2, 7) and e - x > 12:
                            for k in range(7):
                                d.point((x + 3 + k, b - (k * seed) % 3), fill=(92, 148, 84))

        def wall(self, d, y0, y1):
            self.material(d, 4, y0, width - 5, y1)

        def torch(self, d, x, y):
            """Antorcha de fuego verde."""
            for r, tone in ((9, (84, 88, 108)), (6, (92, 124, 108))):
                d.ellipse([x - r, y - r, x + r, y + r], fill=tone)
            d.polygon([(x - 2, y + 2), (x, y - 5), (x + 2, y + 2)], fill=(112, 208, 100))
            d.rectangle([x - 1, y - 1, x, y + 2], fill=(226, 255, 200))
            d.rectangle([x - 1, y + 3, x + 1, y + 9], fill=(90, 58, 44), outline=ink)

        def tank(self, d, x, y0, y1, piece, tone):
            """Un tanque de cristal con su criatura dentro."""
            x0, x1 = x - 11, x + 11
            d.rectangle([x0, y0, x1, y1], fill=mix(tone, ink, 0.45), outline=ink)
            for y in range(y0 + 5, y1 - 3):
                d.line([(x0 + 1, y), (x1 - 1, y)], fill=mix(tone, ink, 0.18 + 0.35 * (y - y0) / (y1 - y0)))
            d.line([(x0 + 1, y0 + 5), (x1 - 1, y0 + 5)], fill=mix(tone, white, 0.5))
            kit.icons[piece](d, x, (y0 + y1) // 2 + 1)
            for k in range(5):
                d.point((x0 + 3 + (k * 7) % 17, y0 + 8 + (k * 11) % max(1, y1 - y0 - 14)), fill=mix(tone, white, 0.7))
            d.line([(x0 + 2, y0 + 7), (x0 + 2, y1 - 6)], fill=mix(tone, white, 0.6))
            for a, b in ((y0 - 2, y0 + 2), (y1 - 2, y1 + 2)):
                d.rectangle([x0 - 2, a, x1 + 2, b], fill=(142, 148, 158), outline=ink)
                d.line([(x0 - 1, a + 1), (x1 + 1, a + 1)], fill=(206, 210, 218))

        def pipe(self, d, y):
            d.rectangle([4, y, width - 5, y + 3], fill=(150, 106, 70), outline=ink)
            d.line([(5, y + 1), (width - 6, y + 1)], fill=(214, 160, 108))
            for x in range(16, width - 10, 29):
                d.rectangle([x, y - 1, x + 3, y + 4], fill=(190, 138, 88), outline=ink)

        def floor(self, d, y, bottom):
            d.rectangle([4, y, width - 5, bottom], fill=self.ground)
            d.line([(4, y), (width - 5, y)], fill=(158, 134, 116))
            for k, x in enumerate(range(10, width - 6, 17)):
                d.line([(x, y + 1), (x - 4 + k % 3, bottom)], fill=(86, 68, 70))

        def lab(self, d, bottom, cast, pipe=None, torches=(), floor=8):
            if pipe:
                self.pipe(d, pipe)
            for x, y in torches:
                self.torch(d, x, y)
            self.floor(d, bottom - floor, bottom)
            for name, x in cast:
                self.put(d, name, x, bottom - 2)

        def scene_criatura(self, d, bottom):
            """El laboratorio entero: los tanques, las bobinas y la mesa."""
            self.pipe(d, 74)
            for x in (52, 122):
                self.torch(d, x, 26)
            for x, piece, tone in ((22, 'zombi', (110, 220, 130)), (50, 'dragoncito', (190, 130, 244)), (126, 'fantasma', (110, 210, 236)), (154, 'creeper', (110, 220, 130))):
                self.tank(d, x, 80, 108, piece, tone)
            self.put(d, 'golem', 88, 100)
            d.rectangle([74, 101, 102, 104], fill=(142, 148, 158), outline=ink)
            for x in (69, 107):
                self.put(d, 'bobina', x, 103)
            self.lab(d, bottom, (('matraz_ojo', 13), ('ayudante', 29), ('mesa_corte', 47), ('doctora', 124), ('matraz_slime', 139), ('slime', 155)), floor=11)

        def scene_identidad(self, d, bottom):
            self.lab(d, bottom, (('librote', 14), ('matraz_ojo', 28), ('doctora', 43), ('zombi', 58), ('golem', 107), ('esqueleto', 124), ('creeper', 139), ('matraz_murci', 155)),
                     pipe=26, torches=((30, 24), (146, 24)))

        def scene_modelo(self, d, bottom):
            self.lab(d, bottom, (('ayudante', 14), ('mesa_corte', 32), ('doctora', 50), ('bobina', 64), ('creeper', 106), ('slime', 121), ('fantasma', 137), ('matraz_slime', 155)),
                     pipe=26, torches=((30, 24), (146, 24)))

        def scene_habilidad(self, d, bottom):
            """El dragón, a prueba entre dos bobinas."""
            for x, piece, tone in ((50, 'arana', (240, 150, 90)), (126, 'dragoncito', (190, 130, 244))):
                self.tank(d, x, 57, 80, piece, tone)
            self.lab(d, bottom, (('bobina', 14), ('doctora', 28), ('matraz_ojo', 71), ('matraz_murci', 106), ('ayudante', 148), ('bobina', 162)), pipe=26,
                     torches=((30, 24), (146, 24)))

        def scene_barra_jefe(self, d, bottom):
            """El jefe y su barra, colgada de la pared."""
            self.torch(d, 14, 26)
            self.torch(d, 161, 26)
            d.rectangle([102, 36, 164, 43], fill=(40, 32, 48), outline=ink)
            d.rectangle([104, 38, 146, 41], fill=(222, 68, 60))
            d.line([(104, 38), (146, 38)], fill=(250, 140, 124))
            for x in range(114, 164, 10):
                d.line([(x, 37), (x, 42)], fill=ink)
            self.lab(d, bottom, (('esqueleto', 14), ('zombi', 30), ('slime', 46), ('bobina', 62), ('golem', 112), ('dragoncito', 133), ('jefe', 155)))

        def scene_ia(self, d, bottom):
            """El laberinto del ratón, pero con slimes."""
            for x, piece, tone in ((20, 'cerebro', (110, 220, 130)), (48, 'zombi', (110, 210, 236)), (76, 'cerebro', (190, 130, 244)), (104, 'esqueleto', (110, 220, 130)),
                                   (132, 'cerebro', (240, 150, 90))):
                self.tank(d, x, 74, 94, piece, tone)
            self.lab(d, bottom, (('ayudante', 34), ('bobina', 62), ('doctora', 90), ('slime', 118)), floor=9)

        def scene_resistencias(self, d, bottom):
            self.row(d, bottom, (('golem', 13), ('caldero', 29), ('creeper', 44), ('matraz_slime', 58), ('zombi', 73), ('mesa_corte', 91), ('doctora', 109), ('bobina', 123),
                                 ('dragoncito', 139)))

        def scene_fase(self, d, bottom):
            self.row(d, bottom, (('slime', 13), ('zombi', 29), ('bobina', 43), ('golem', 58), ('bobina', 73), ('dragoncito', 90), ('doctora', 109), ('matraz_ojo', 124), ('jefe', 140)))

        def scene_aparicion(self, d, bottom):
            """Fuera, de noche."""
            for y in range(bottom - 17, bottom - 5):
                d.line([(4, y), (width - 5, y)], fill=mix((22, 26, 56), (66, 84, 120), (y - bottom + 17) / 12))
            for k in range(14):
                d.point((8 + (k * 37) % (width - 40), bottom - 16 + (k * 5) % 8), fill=(214, 224, 240))
            d.rectangle([4, bottom - 5, width - 5, bottom], fill=(62, 104, 70))
            d.line([(4, bottom - 5), (width - 5, bottom - 5)], fill=(104, 158, 98))
            for name, x in (('arbolito', 13), ('zombi', 28), ('arbolito', 42), ('arana', 58), ('esqueleto', 76), ('arbolito', 90), ('creeper', 104), ('murcielago', 119),
                            ('slime', 137)):
                self.put(d, name, x, bottom - 2)

        def row(self, d, bottom, cast):
            self.wall(d, bottom - 17, bottom)
            self.floor(d, bottom - 5, bottom)
            for name, x in cast:
                self.put(d, name, x, bottom - 2)

        def frame_border(self, d, h):
            """Hierro remachado con tubos de limo."""
            kit.box(d, h, (100, 104, 118), (158, 162, 176), (62, 64, 78))
            for k in range(20, width - 18, 22):
                for y in (1, h - 3):
                    d.rectangle([k, y, k + 7, y + 1], fill=(112, 208, 100))
                    d.point([(k + 1, y), (k + 2, y)], fill=(206, 250, 180))
            for k in range(20, h - 18, 22):
                for x in (1, width - 3):
                    d.rectangle([x, k, x + 1, k + 7], fill=(112, 208, 100))
                    d.point((x, k + 1), fill=(206, 250, 180))
            kit.corners(d, h, 12, (190, 194, 206), (92, 94, 110))

    return Cuaderno(), Guarida()


def main():
    spec = importlib.util.spec_from_file_location('menus_comunes', Path(__file__).resolve().parents[1] / 'menus_comunes.py')
    comunes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(comunes)
    kit = comunes.Kit('mobs', SPRITES, rim=(158, 242, 110))
    kit.tools.PALETTE.update(PINKS)
    altar_family(kit.m, kit.mj)
    menus = {**MENUS, 'altares': ('altar', ROWS, LIST + ALTAR, {}, [OFFERING])}
    items = {f'{name}_{state}': kit.lamp(icon, state == 'on') for name, icon in LAMPS.items() for state in ('on', 'off')}
    pages = {36: 'previous', 43: 'next'}
    # El pack.yml no lo escribe el generador: su id es el de siempre.
    kit.write(menus, (*families(kit, kit.base((), STRIP, SHELF)), kit.mj.FAMILIES['altar']), items, {
        'bestiario': {45: 'previous', 53: 'next'}, 'altares': {45: 'previous', 48: 'next'},
        'criaturas': {44: 'next', 45: 'previous', 49: 'todas_on', 53: 'next'},
        'modelo': {12: 'brillo_on', 13: 'invisible_off'}, 'barra_jefe': {10: 'barra_on'}, 'aparicion': {9: 'natural_on'},
        **{menu: pages for menu, spec in MENUS.items() if spec[3] is ADMIN}}, pack=False)


if __name__ == '__main__':
    main()
