"""Iconos 2D de RPGRoll-Cooking, dentro del pack del jar (namespace rpgroll_cooking).

Cada icono es una rejilla de letras, de hasta 16 x 16, que se centra sola; puede llevar sus propios colores. Minúscula = material con volumen: el contorno, la luz (arriba a la izquierda)
y la sombra (abajo a la derecha) salen solos de su forma, y por fuera un borde claro. Mayúscula = color plano, para detalles. Punto = transparente.
La paleta P es común, para que la harina sea del mismo color en todos los iconos.

Desde la raíz del repo:

    python tools/cooking/iconos.py            escribe texturas, modelos e items en cooking/src/main/resources
    python tools/cooking/iconos.py --lamina   solo compone docs/cooking/arte/iconos.png, con todos
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

NS = 'rpgroll_cooking'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'cooking' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS
ART = ROOT / 'docs' / 'cooking' / 'arte'
INK = (46, 28, 30)

P = {
    # materiales con volumen
    'b': (214, 138, 62), 'c': (240, 222, 178), 'f': (246, 240, 226), 'g': (96, 160, 62), 'h': (146, 92, 54),
    'k': (198, 162, 112), 'l': (150, 82, 42), 'm': (236, 188, 84), 'r': (212, 52, 42), 's': (178, 186, 198), 't': (236, 200, 96),
    'v': (186, 214, 222), 'w': (232, 236, 244), 'o': (224, 104, 48),
    # detalles planos
    'B': (150, 82, 36), 'C': (255, 244, 212), 'D': (120, 58, 30), 'E': (124, 74, 40), 'F': (255, 255, 250), 'G': (76, 138, 52),
    'H': (132, 198, 84), 'K': (150, 112, 70), 'L': (206, 236, 242), 'M': (250, 216, 126), 'N': (92, 52, 34), 'O': (250, 160, 92),
    'R': (176, 34, 34), 'S': (240, 110, 88), 'T': (196, 140, 52), 'V': (132, 168, 180), 'W': (255, 255, 255), 'Y': (252, 224, 110),
    'X': (46, 28, 30), 'Z': (108, 118, 134),
}

ICONS = {
    'flour': """
................
.....ff.fff.....
....ffffffff....
...kfFfffffkk...
...kkffffffkk...
....kkkkkkkk....
.....NNNNNN.....
....kkkkkkkk....
...kkkkkTkkkk...
..kkkkTkTkTkkk..
..kkkkkTTTkkkk..
..kkkkTkTkTkkk..
..kkkkkTTTkkkk..
..kkkkkkTkkkkk..
...kkkkkkkkkk...
................""",
    'salt': """
................
................
.......W........
......www.......
.....wwWww......
....wwwwwww..W..
...wwWwwwVww....
..wwwwwwwwwww...
.wwwVwwWwwwwww..
.hhhhhhhhhhhhhh.
.hhhEhhhhhEhhhh.
..hhhhhhhhhhhh..
...hhhEhhhhhh...
.....hhhhhh.....
................
................""",
    'starter': """
................
....kkkkkkkk....
...kkKkkkkKkk...
...RRRRRRRRRR...
....kLvvvvkk....
...vvvvvvvvvv...
..vLccccccccvv..
..vLcCccccCcVv..
..vccccCccccVv..
..vcCccccccCVv..
..vccccccCccVv..
..vccCccccccVv..
..vcccccCcccVv..
...vcccccccvv...
....vvvvvvvv....
................""",
    'bread_dough': """
................
................
................
.....cccccc.....
...cccCCccccc...
..ccCCcccccccc..
.ccCccccccccccc.
.ccCcccccKcccKc.
.cccccccKKccccK.
.cccKccccccccKc.
.ccKKKcccccccKc.
..cccKKKKKKKcc..
...cccccccccc...
.WFFWWFFFWWFFFW.
...FFFWWFFFW....
................""",
    'loaf': """
................
................
..........bbbb..
.......bbbbbbbb.
.....bbbMCbbbbb.
....bbbbbMCbbBb.
...bbMCbbbMMbBb.
..bbbbMCbbbbBBb.
.bbbbbbMMbbbBb..
.bMCbbbbMbbBb...
.bbMCbbbbbBb....
.bbbMMbbBBb.....
.bbbbbBBbb......
..bbbbbb........
................
................""",
    'corn_tortilla': """
................
................
................
.....tttttt.....
...ttYYttttttt..
..tYYtttttBtttt.
.ttYttttttttttt.
.tttttBBtttttTt.
.tttttttttttTTt.
.tTtttttttTTTtt.
.TttTTTTTTTTttT.
.tTttttttttttTt.
..ttTTTTTTTTtt..
....tttttttt....
................
................""",
    'red_salsa': """
................
....hhhhhhhh....
....hEhhhhEh....
.....vvvvvv.....
....vvvvvvvv....
...vLrrrrrrVv...
..vLrrSrrrrrVv..
..vLrrrrGrrrVv..
..vrrGrrrrYrVv..
..vrrrrRrrrrVv..
..vrYrrrrGrrVv..
..vrrrRrrrrrVv..
..vrrrrrYrrrVv..
...vrrrrrrrvv...
....vvvvvvvv....
................""",
    'beef_taco': """
................
................
......H.HS......
....HlSlFlHl....
...SlHlSlHlFS...
..HlFlllllSlHl..
..ttttttttlHlSl.
.tttttttttttlFl.
.ttYtttttttttlH.
.tttttttBtttttt.
.ttttttttttttTt.
.ttttBttttBttTt.
..ttttttttttTt..
...tttttttttt...
................
................""",
    'tomato': """
................
.......G........
.....G.GG.G.....
......GHHG......
...rrGGHGGGrr...
..rrGrrGrrrGrr..
.rrSSrrrrrrrrrr.
.rrSrrrrrrrrrrr.
.rSSrrrrrrrrrRr.
.rrrrrrrrrrrrRr.
.rrrrrrrrrrrRRr.
.rrrrrrrrrrrRr..
..rrrrrrrrRRrr..
...rrrrrrrrrr...
.....rrrrrr.....
................""",
    'tomato_soup': """
................
.....W...W......
....W...W.......
.....W...W......
................
...hhhhhhhhhh...
.hhooooooooohhh.
.hoOoooCCooooGh.
.hhoooCCoooGohh.
.hhhooooooohhhh.
.hhhhhhhhhhhhEh.
..hhhhhhhhhhEh..
..hhhhhhhhhEhh..
...hhhhhhhhhh...
....hhhhhhhh....
................""",
    'knife_iron': """
................
............ss..
...........sWs..
..........sWWs..
.........sWWss..
........sWWsss..
.......sWWsss...
......sWWsss....
.....sWWsss.....
.....sWsss......
.....ssss.......
....hhss........
...hhYh.........
..hhEh..........
..hhh...........
................""",
    'jar': """
................
....hhhhhhhh....
....hEhhhhEh....
.....vvvvvv.....
....vvvvvvvv....
...vL......Vv...
..vL........Vv..
..vL.......W.v..
..v........W.v..
..v........W.v..
..v..........v..
..vL........Vv..
..vL........Vv..
...vv......vv...
....vvvvvvvv....
................""",
}


def bowl(r1, r2, r3, r4, top=('.....W...W', '....W...W', '.....W...W', ''), **colors):
    """Cuenco de madera con su contenido (9, 12, 10 y 7 letras) y, encima, vapor o lo que sobresale."""
    rows = [*top, '...hhhhhhhhhh' if top[-1] == '' else top[-1], f'.hh{r1:c<9}hhh', f'.h{r2:c<12}h', f'.hh{r3:c<10}hh', f'.hhh{r4:c<7}hhhh',
            '.hhhhhhhhhhhhEh', '..hhhhhhhhhhEh', '..hhhhhhhhhEhh', '...hhhhhhhhhh', '....hhhhhhhh']
    return '\n'.join(rows if top[-1] == '' else [*top[:-1], *rows[len(top):]]), colors


def jar(specks, lid='h', **colors):
    """Tarro lleno: 8 filas de 8 letras."""
    a = specks.split()
    head = ['...hhhhhhhh', '...hEhhhhEh', '....vvvvvv', '...vvvvvvvv'] if lid == 'h' else \
        ['...kkkkkkkk', '..kkKkkkkKkk', '..RRRRRRRRRR', '...kLvvvvkk']
    return '\n'.join([*head, f'..vL{a[0][:6]}Vv', *(f'.vL{r}Vv' for r in a[1:8]), '..vv' + a[0][:6] + 'vv', '...vvvvvvvv']), colors


def bottle(label, **colors):
    """Botella con corcho; la etiqueta son 4 filas de 6 letras."""
    a = label.split()
    return '\n'.join(['....hhhh', '....hEEh', '....vLvv', '....vLvv', '...vvLvvv', '..vLnnnnVv', '.vLnnnnnnVv', *(f'.vL{r}Vv' for r in a),
                      '.vLnnnnnnVv', '.vvnnnnnnvv', '..vvvvvvvv']), colors


def glass(rows, top=(), **colors):
    """Vaso alto: 7 filas de 6 letras y, encima, el adorno."""
    a = rows.split()
    return '\n'.join([*top, '.vvvvvvvvvv', '.vL' + a[0] + 'Vv', '.vL' + a[1] + 'Vv', *('..v' + r + 'v' for r in a[2:]), '..vv' + a[-1][:4] + 'vv',
                      '...vvvvvv']), colors


def plate(*food, **colors):
    """Comida de lado sobre un plato azul."""
    return '\n'.join([*food, 'qqqqqqqqqqqqqq', '.qPPPPPPPPPPq', '...qqqqqqqq']), {'q': (120, 168, 206), 'P': (168, 206, 232), **colors}


def dish(*heap, **colors):
    """Montoncito en un platillo de madera."""
    return '\n'.join([*heap, 'hhhhhhhhhhhhhh', 'hhhEhhhhhEhhhh', '.hhhhhhhhhhhh', '...hhhhhhhh']), colors


KNIFE = """
..........ss
.........sWs
........sWWs
.......sWWss
......sWWsss
.....sWWsss
....sWWsss
...sWWsss
...sWsss
...ssss
..hhss
.hhYh
hhEh
hhh"""
DOUGH = """
.....cccccc
...cccCCccccc
..ccCCcccccccc
.ccCccccccccccc
.ccCcccccKcccKc
.cccccccKKccccK
.cccKccccccccKc
.ccKKKcccccccKc
..cccKKKKKKKcc
...cccccccccc"""
RISEN = """
.....cccccc
...cccCCccccc
..ccCCcccccccc
.ccCcccccKccccc
.cccccccccccKcc
hhhhhhhhhhhhhhhh
.hRRhhRRhhRRhhh
.hhhhhhhhhhhhhh
..hhhhhhhhhhEh
...hhhhhhhhhh
....hhhhhhhh"""

ICONS.update({
    # ---------------------------------------------------------------- cultivos
    'onion': ("""
......G
....G.GG
.....GG
.....nn
....nnnn
..nnnNnNnnn
.nnnNnnnNnnn
.nMnNnnnNnnn
.nMnNnnnNnnn
.nnnNnnnNnnn
..nnnNnNnnn
...nnnnnnn
.....KK
....K..K""", dict(n=(206, 126, 60), N=(158, 84, 42), M=(244, 186, 122))),
    'garlic': ("""
......nn
......nn
.....nnn
....nnnnn
...nnNnNnn
..nnNnnnNnn
.nnnNnnnNnnn
.nWnNnnnNnnn
.nWnNnnnNnnn
.nnnNnnnNnnn
..nnnNnNnnn
...nnnnnnn
....K.K.K""", dict(n=(236, 226, 232), N=(186, 152, 194))),
    'corn': ("""
......ee
.....eYee
....eeBeee
....eYeeBe
....eeBeee
....eYeeBe
.g..eeBeee..g
.gg.eYeeBe.gg
.gHg.eeBe.gHg
..gHg.ee.gHg
..ggHg..gHgg
...ggHggHgg
....gggggg
......gg""", dict(e=(250, 206, 70), Y=(255, 238, 150), B=(222, 160, 40))),
    'chili': ("""
G
.GG
..gg
..rrrr
..rSrrr
..rSrrrr
..rrSrrrr
...rrSrrrr
....rrSrrrr
.....rrrrrrrr
.......rrrrrrr
..........rrrr""", {}),
    'lemon': ("""
.........GG
.......GGHG
......yyyG
....yyyyyyy
...yFFyyyyyy
..yFFyyyyyyyy
..yFyyyyyyyyy
.yyyyyyyyyyTy
.yyyyyyyyyTTy
.yyyyyyyTTyy
yyyyyyyyyyy
yy..yyyyy""", dict(y=(250, 220, 62), T=(216, 172, 34))),
    'olive': ("""
......EE
...GG.E
..GHHGE.GG
...GGEEGHHG
.....E.EGG
..nnn...E
.nnWnn.nnn
nnWnnnnnWnnn
nnnnnnnWnnnnn
nnnnnnnnnnnnn
.nnnnn.nnnnn
..nnn...nnn""", dict(n=(124, 138, 54))),
    'basil': ("""
......gg
.....gHgg
....ggHggg
....ggHggg
.ggg.gHg.ggg
ggHggggggHggg
gggHgggggHggg
.gggHgggHggg
...ggggggg
.....GG
.....GG
......G""", dict(g=(66, 156, 62), H=(140, 214, 104))),
    'oregano': ("""
.....SSS
....SSWSS
..gg.SES.gg
..gggSEgggg
....gEEg
.gg...E...gg
.gggggEggggg
....gEEg
gg....E....gg
gggggHEHggggg
.....gEg
......E
......E""", dict(g=(120, 154, 84), S=(222, 150, 206))),
    'cilantro': ("""
..gg..gg..gg
.gHgggHggHgg
gggHgggHgggHg
.ggHggHgggHgg
gggggggggggg
..gGgggGgGg
....G.GG.G
....G.G.G
.....RRR
.....GGG
....G.GG
....G..G""", dict(g=(104, 184, 72), H=(176, 230, 116))),
    'peppercorn': ("""
.....GG
...GGEGG
...nnEnn
..nWnEnWn
..nnnEnnn
...nnEnn
..nWnEnnn
..nnnEnWn
....nEnn
.nn..E
nWnn...nn
nnnn..nWnn
.nn...nnnn
.......nn""", dict(n=(82, 66, 64), W=(150, 128, 120))),
    'strawberry': ("""
...G..G..G
....GGGGG
...rGGHGGr
..rrrGGGrrr
.rrYrrrrYrrr
.rrrrrYrrrrr
.rSrrrrrrYrr
..rSYrrYrrr
..rrrrrrrrr
...rrYrYrr
....rrrrr
.....rrr""", {}),
    'bean': ("""
..nnnn
.nWWnnn
.nWnnnnn
.nnnnnn.nnn
..nnn.nnWWnn
.....nnWnnnn
..nnnnnnnnnn
.nWWnnn.nnn
.nWnnnnn
.nnnnnnn
..nnnnn""", dict(n=(140, 54, 46), W=(224, 134, 116))),
    'cinnamon_bark': ("""
.lll.lll.lll
.lDl.lDl.lDl
.lMl.lMl.lMl
.lMl.lMl.lMl
.lMl.lMl.lMl
RRRRRRRRRRRRR
RSRRRSRRRSRRR
.lMl.lMl.lMl
.lMl.lMl.lMl
.lMl.lMl.lMl
.lll.lll.lll""", dict(l=(158, 88, 46), M=(196, 124, 72))),
    # ---------------------------------------------------------- preparaciones
    'lime_powder': ("""
......nnn
.....nnWnn
....nnWnnnn
...nnnnnnNnn
..nnWnnnnnnnn
.nnnnnNnnnnNnn
kkkkkkkkkkkkkkk
.kKkkkkkkkkkKk
...kkkkkkkkk""", dict(n=(214, 218, 206), N=(168, 176, 164))),
    'proofed_dough': (RISEN, {}),
    'enriched_dough': (DOUGH, dict(c=(246, 212, 130), C=(255, 236, 176), K=(200, 150, 74))),
    'proofed_enriched': (RISEN, dict(c=(246, 212, 130), C=(255, 236, 176), K=(200, 150, 74), R=(52, 104, 176))),
    'flour_dough': ("""
......hhhhh
....hh.....
...cccccccccc
.ccCCCccccccccc
ccCccccccccccccc
cccccccccccccKcc
.cccccccccccKcc
...cccccccccc""", {}),
    'pasta_dough': ("""
.eeeeeeeeeeeee
eeYYYeeeeeeeeee
eYeeeeeeeeeeBee
eeeeeeeeeeeeBee
.eeeeeeeeeeeee
eeBBBBBBBBBBBee
eYYeeeeeeeeeeee
eeeeeeeeeeeeBee
.eeeeeeeeeeeee""", dict(e=(244, 214, 118), Y=(255, 240, 180), B=(204, 160, 66))),
    'noodles': ("""
....eeeeeee
..eeYeeYeeeee
.eYeeBeeBeeYee
eeeBeeYeeBeeBee
eYBeeBeeYeeBeee
eeBeYeeBeeYeBee
eeeBeeYeeBeeBee
.eYeBeeeBeeYee
..eeeYeeeYeee
....eeeeeee""", dict(e=(248, 222, 136), Y=(255, 244, 196), B=(212, 164, 74))),
    'corn_kernels': ("""
.....ee.ee
..ee.eYeeYe
.eYeeeeeeeeee
.eeeeYe.eeeYe
..eeeeeeYeeee
ee.eYeeeeeee
eYeeeeeYe.ee
eeeeeeeeeeeYe
.ee.eYeeeeeee
....eee.eYee
.........ee""", dict(e=(250, 206, 70), Y=(255, 240, 160))),
    'nixtamal': bowl('eYeeYeeeY', 'eeYeeeWeeYee', 'eYeeeYeeeY', 'eeYeeYe', e=(244, 226, 162), Y=(255, 246, 214), W=(255, 255, 255)),
    'corn_dough': (DOUGH, dict(c=(250, 208, 88), C=(255, 234, 150), K=(210, 150, 44))),
    'tortilla_chips': ("""
......ttt
.....tYtttt
....tYtttBttt
...ttttttttt
..tttt.tttt.tt
.tttBttttt.tYt
tYtttttttttttt
.ttttttYttttBtt
...tttYttttttt
.....ttttttt
.......tBtt
.........t""", {}),
    'cream': ("""
...ssssss
..sWsssssZ
...sssssZ
...sFFFfsss
..sWfffsss.s
.sWssssssZ.s
.sWssssssZss
.sWssssssZ
.sWssssssZ
.sWssssssZ
.ssssssssZ
..ssssssZ""", dict(s=(170, 190, 204))),
    'butter': ("""
......jjjjjjjj
....jjFjjjjjjj
..jjFjjjjjjjTj
jjjjjjjjjjjTTj
jFFjjjjjjTTTjj
jFjjjjjjjTTjj
jjjjjjjjjTj
uuuuuuuuuuuuuu
.uuuuuuuuuuuu""", dict(j=(252, 222, 104), T=(226, 178, 58), u=(190, 206, 220))),
    'curd': bowl('ffFfffFff', 'fFffKffFfffK', 'ffKfFfffKf', 'fffFfff', ('....fff', '..ffFfffff', '..fffffFff', '...hhhhhhhhhh'), f=(248, 244, 226), K=(214, 206, 176)),
    'fresh_cheese': ("""
...ffffffff
.fffFFFFffffff
ffFFfffffffffff
fffffffffffffff
fKfffffffffffKf
ffKffKffKffKfff
fKffKffKffKffKf
.ffffffffffffff
...ffffffffff""", dict(f=(250, 246, 230), K=(216, 206, 172))),
    'oil': bottle('nWnnnn nWGGnn nnGGnn nnnnnn', n=(214, 198, 58), W=(250, 240, 150)),
    'refined_sugar': ("""
.......wwwww
......wWWWwwV
......wWwwwVV
......wwwwwVV
...wwwwwwwwwwww
..wWWWwwVwWWwwV
..wWwwwVVwWwwVV
..wwwwwVVwwwwVV
...VVVVV..VVVV""", dict(w=(238, 240, 248), V=(176, 188, 214))),
    'caramel': ("""
.nnnnn.nnnnn
nnMMnnnnMMnnn
nMnnnnnMnnnnn
nnnnnTnnnnnTn
.nnnn...nnnn
...nnnnnnnn
..nMMnnnnnnn
..nMnnnnnnTn
..nnnnnnnTTn
...nnnnnnnn""", dict(n=(206, 116, 40), M=(255, 200, 110), T=(150, 74, 24))),
    'cinnamon_powder': dish('......nn....ll', '....nnMnn..lMl', '...nMnnnnnlMl', '..nnnnnnnlMlnn', '.nnMnnnnnnlnnnn', n=(178, 100, 52), M=(216, 144, 88), l=(134, 70, 36)),
    'ground_pepper': dish('......nn', '....nnNnnn', '...nNnnnnNnn', '..nnnnNnnnnnn', '.nNnnnnnNnnnNn', n=(140, 128, 118), N=(64, 56, 56)),
    'dried_herbs': ("""
.g..gg..g..gg
.gHggg.ggg.gg
..ggHgggHggg
.gggHggHgggg
..ggggHggHgg
....ggggggg
.....RRRR
.....RSRR
.....KKKK
....KKK.KK
....K.K..K""", dict(g=(142, 142, 78), H=(184, 184, 112))),
    'vegetable_stock': bottle('FFFGFF FFGHGF FFOGFF FFOFFF', n=(196, 150, 54), O=(240, 130, 40)),
    'chicken_stock': bottle('FFFOFF FFOOOF FFOOFF FWFFFF', n=(240, 206, 92), O=(206, 130, 60), W=(190, 170, 140)),
    'beef_stock': bottle('FFFFFF FKFFKF FFKKFF FKFFKF', n=(132, 68, 36), K=(150, 60, 50)),
    'seafood_stock': bottle('FFFFFF FBBFBF BWBBFF FBBFBF', n=(236, 160, 108), B=(60, 120, 180)),
    'chopped_vegetables': ("""
......ooo
..ggg.oOoo
.ggHggoooo
.gHHgg.rrr
..ggg.rrSrr
.ooo..rSrrr.
oOOooo.rrr.gg
oOoooooo..gHg
.ooooeee.gggg
..ooeYeeegHg
....eYeeeggg
.....eee.gg""", dict(e=(252, 204, 70), o=(240, 134, 44), O=(255, 180, 96))),
    'chopped_onion': ("""
....nnnn
..nnPPPnn
.nPPnnPPnn.nn
.nPnPPnPnnnPPn
.nPnPPnPnnPnPn
.nPPnnPPnnnPPn
..nnPPPnn..nn
.nnnnnn.nnnn
nPPPnnnnPPPnn
nnnPPnnPPnnPn
..nnnnnnnnnn""", dict(n=(250, 240, 246), P=(212, 168, 206))),
    'minced_garlic': ("""
......nn
...nnnNnn.nn
..nNnnnnnnNnn
...nnnnNnnnn
.nnn.nnnnn.nn
nnNnnnnNnnnNnn
.nnnnNnnnnnnnnn
nnNnnnnnnNnnNnn
.nnnnnNnnnnnnn""", dict(n=(246, 236, 212), N=(206, 184, 140))),
    'beef_fillet': ("""
....iiiiii
..iiiiiSiiii
.iiSSiiiiSiiW
.iSiiiiiiiSiWW
iiiiiSSiiiiiWW
iiSiiiiSiiiiW
iiiSiiiiiSiWW
.iiiiiSiiiWW
.WiiiiiiiWW
..WWWWWWW""", dict(i=(204, 62, 60), S=(240, 142, 136))),
    'chicken_cut': ("""
...nnnnn
..nMMnnnn
.nMnnnnnnn
.nnnnnTnnnnn
..nnnTnnMMnnn
....nnnMnnnnnn
.nnnnnnnnnTnn
nMMnnnnnnTnn
nMnnnnTnnnn
.nnnnTnn
...nnn""", dict(n=(246, 190, 172), M=(255, 224, 212), T=(216, 146, 130))),
    'fish_fillet': ("""
.........nnnnn
......nnnnnnnn
....nnnMnnMnnn
..nnnMnnMnnnn
.nnMnnMnnMnnn
nnMnnMnnnnnn
nnnMnnnnnnn
.nnnnnnnZZ
..ssssZZZ""", dict(n=(248, 168, 128), M=(255, 222, 200), Z=(122, 150, 176), s=(150, 178, 200))),
    'tomato_paste': dish('.....rrrr', '...rrSSrrrr', '..rrSrrrrRrr', '..rrrrrRRrrr', '.rrrRRRrrrrrr', r=(178, 36, 30), S=(228, 92, 74), R=(130, 22, 24)),
    'tomato_sauce': jar('rrrrrr rrrrrrrr rFFFFFFr rFrrrFFr rFrRrFFr rFFGFFFr rrrrrrrr rrSrrrrr', r=(216, 62, 40)),
    'roasted_tomato': ("""
......GG
....G.GG.G
...rrGGGGrr
..rrrrGGrrrr
.rrSrrrrrXrrr
.rSrrXXrrrXrr
.rrrXrrrXrrrr
.rrrrrrXXrrXr
.rrXXrrrrrXXr
..rrrXrrrrrr
...rrrrrrrr
....rrrrrr""", dict(r=(186, 54, 38), X=(70, 34, 30))),
    'roasted_chili': ("""
G
.GG
..gg
..rrrr
..rXrrr
..rrXrrr
..rrrrXrr
...rXrrXrr
....rrXrrrr
.....rrrXrrrr
.......rrrXrrr
..........rrrr""", dict(r=(146, 40, 32), X=(60, 28, 28))),
    'cooked_beans': bowl('nNnnnNnnn', 'nnnNnnnWnnNn', 'nNnnnnNnnn', 'nnNnnnn', n=(138, 62, 48), N=(196, 116, 94)),
    'fermented_cocoa': ("""
...nnn
..nMnnn..nnn
..nnnnn.nMnnn
...nnn..nnnnn
.nnn.nnn.nnn
nMnnnnMnnn.nnn
nnnnnnnnnnnMnnn
.nnn..nnn.nnnnn
...........nnn""", dict(n=(166, 92, 96), M=(222, 156, 150))),
    'roasted_cocoa': ("""
...nnn
..nMNnn..nnn
..nnNnn.nMNnn
...nnn..nnNnn
.nnn.nnn.nnn
nMNnnnMNnn.nnn
nnNnnnnNnnnMNnn
.nnn..nnn.nnNnn
...........nnn""", dict(n=(98, 54, 34), M=(166, 104, 66), N=(60, 32, 24))),
    'cocoa_paste': dish('......dd', '.....dMdd', '....dMdddd', '..dddddddddd', '.ddMMdddddNddd', d=(100, 54, 32), M=(160, 96, 60), N=(66, 34, 24)),
    'chocolate': ("""
dddddddddddd
dMMdNMMdNMMdN
dMddNMddNMddN
ddddNddddddNN
dNNNNNNNNNNNN
dMMdNMMdNMMdN
RRRRRRRRRRRRR
RSSSSSSSSSSSR
RRRRRYYYRRRRR
RSRRRRRRRRRSR
RRRRRRRRRRRRR""", dict(d=(112, 62, 36), M=(164, 100, 62), N=(72, 38, 26))),
    'fruit_jam': jar('nnnnnn nnMnnnnn nFFFFFFn nFFRFFFn nFRSRFFn nFFRFFFn nnnnnnnn nMnnnnMn', 'k', n=(174, 36, 86), M=(236, 110, 150)),
    'whipped_cream': bowl('fffFffKff', 'ffFfffKfffff', 'ffffKffffK', 'fffffff', ('......ff', '.....fFff', '....ffffff', '...ffFfffKff'), f=(255, 248, 238), K=(222, 206, 190)),
    'cake_batter': bowl('jjFFjjjjj', 'jjFjjjTjjjjj', 'jjjjTTjjjj', 'jjjjjjj', ('..........ss', '.........sss', '........sWs', '...hhhhhhhhhh'), j=(250, 222, 140), T=(222, 178, 84)),
    'sponge': ("""
...nnnnnnnnn
.nnMMMnnnnnnnn
nnMnnnnnnnnnnnn
nnnnnnnnnnnnnnn
nTTTTTTTTTTTTTn
jjjNjjjjjNjjjjj
jNjjjjNjjjjNjjj
jjjjNjjjjjjjjNj
.jjjjjjjjjjjjj
...jjjjjjjjj""", dict(n=(214, 146, 70), M=(248, 200, 128), T=(166, 98, 44), j=(250, 222, 140), N=(216, 172, 88))),
    'bread_slice': ("""
...bbbbbbbb
..bccccccccb
.bccCCccccccb
.bcCcccKccccb
.bccccccccccb
..bcccccccKb
..bcKccccccb
..bcccccccKb
..bccccKcccb
..bccccccccb
..bbbbbbbbbb""", {}),
    # -------------------------------------------------------------- alimentos
    'fried_eggs': ("""
....qqqqqq
..qqqqqqqqqq
.qqFFFFqqqqqq
qqFFFFFFFFFqqq
qFFOOFFFFFFFqq
qFOYOOFFOOFFqq
qFOOOOFOYOOFqq
qqFOOFFOOOOFqq
qqqFFFFFOOFFqq
.qqqFFFFFFFqq
..qqqqqqqqqq
....qqqqqq""", dict(q=(120, 168, 206), O=(252, 180, 44), Y=(255, 230, 130))),
    'scrambled_eggs': plate('.....eee', '...eeYeeee.H', '..eYeeeBeeeee', '.eeeBeeYeeeBee', '.eBeeeeeeBeeee', '..eeeXeeeeXee', e=(252, 210, 84), Y=(255, 238, 160), B=(222, 164, 44), X=(110, 84, 60)),
    'toast': ("""
...bbbbbbbb
..bnnnnnnnnb
.bnnMMnnnnnnb
.bnMnnTnnTnnb
.bnnnTnnTnnnb
..bnTnnTnnTb
..bnnnjjjnnb
..bnTjFjjjnb
..bnnjjjjnTb
..bnnnnTnnnb
..bbbbbbbbbb""", dict(n=(222, 160, 84), M=(248, 208, 140), T=(158, 92, 40), b=(144, 82, 40), j=(255, 226, 96))),
    'pancakes': plate('.....jjj', '...nnjFjnnn', '.nnTTjjjTTnnn', '.nnnnnTTnnnnn', '.MMMMMTTMMMMM', '.nnnnnTnnnnnn', '.MMMMMTMMMMMM', '.nnnnnnnnnnnn', n=(216, 144, 66), M=(250, 214, 140), T=(150, 70, 20), j=(255, 230, 110)),
    'fruit_and_cream': bowl('fFfffKfff', 'fffRffffKfff', 'ffKfffffff', 'fffffff', ('...rr...oo', '..rYrffoOoo', '..rrrfFfooo', '...rfffffooG'), f=(255, 248, 238), K=(224, 208, 190), o=(236, 130, 60), O=(255, 180, 100)),
    'mushroom_soup': bowl('nnMMnnnnn', 'nMTTMnnnMMnn', 'nnTnnnMTTM', 'nnnnnTn', n=(206, 176, 134), M=(150, 98, 62), T=(240, 224, 196)),
    'chicken_soup': bowl('nnTnnOnnn', 'nMMMnnnTnnGn', 'nMMnOnnTTn', 'nnnTnnn', n=(246, 206, 96), M=(232, 160, 110), T=(255, 244, 190), O=(240, 124, 40)),
    'fish_soup': bowl('nnMnnnGnn', 'nMMMnTTnnnGn', 'nnMnnTTnMn', 'nnGnnnn', n=(244, 214, 176), M=(240, 136, 100), T=(250, 232, 140)),
    'vegetable_soup': bowl('nOnnGnnnn', 'nnnGHnnROnnn', 'nROnnnnRRn', 'nnnOOnn', n=(210, 150, 50), O=(248, 140, 44), R=(206, 52, 44)),
    'beef_stew': bowl('nMMnnOnnn', 'nMMMnTTnMMnn', 'nnOnnTTMMn', 'nnnnnnn', n=(140, 66, 38), M=(96, 46, 32), T=(248, 220, 130), O=(244, 130, 40)),
    'lamb_stew': bowl('nnGnMMnnn', 'nWWnMMMnnRnn', 'nnMMnnGnWn', 'nnnnnnn', ('......WW', '.....WKW', '.....nW', '...hhhhnhhhhh'), n=(172, 92, 48), M=(120, 58, 44), W=(248, 236, 214), R=(210, 60, 44)),
    'grilled_steak': plate('....aaaaaaa', '..aaMMaaaaaaa', '.aaMaXaaaXaaajj', '.aMaXaaaXaaajFj', '.aaXaaaXaaaaajG', '..aTTTTTTTTaGG',
                           a=(172, 92, 56), M=(222, 146, 100), X=(84, 44, 34), T=(226, 128, 108), j=(255, 226, 96)),
    'roast_chicken': plate('.....nnnnn', '...nnMMnnnnn', '..nMMnnnnnnnn.', '.nMnnnnTnnnnnnW', 'nnnnnTTnnnTnnWW', '.nnnTnnnnTnnnn', 'GHgnnnnnnnnngHG', n=(208, 124, 48), M=(248, 188, 104), T=(150, 78, 30), W=(250, 244, 230)),
    'skewers': ("""
............kk
...........kk
..........gg
.......aagHg
......aMaag
......aaao
.....r.oOo
....rSroo
...aarr
..aMaa
..aaa
..gg
.kk
kk""", dict(a=(150, 78, 46), M=(204, 124, 78), o=(240, 134, 44), O=(255, 186, 104))),
    'grilled_fish': plate('.....ssssss...s', '...ssMMMsssss.ss', '..sXMsZssZsssss', '..ssssZssZsssss', '...sssssssss.ss', '.G...sssss.yyys', '.GG.G.....yFFFy',
                          s=(128, 164, 186), M=(202, 226, 238), Z=(70, 74, 92), y=(250, 220, 62), F=(255, 246, 170)),
    'quesadilla': plate('......tt', '.....tYtt', '....tYttBtt', '...tYBtttttt', '..ttttttBttttt', '.tBttttttttBttt', '.jjFjjjjFjjjjjj', '.ttttttttttttt', j=(255, 236, 170)),
    'chilaquiles': plate('.....tt..tt', '...ttYtFFttt', '..tRRRtFRRtYt', '.tYRRFFRRRRttt', '.ttRFRRtGRFFtt', '..tRRtttRRRtt', R=(206, 50, 40)),
    'refried_beans': bowl('nnMnnnnnn', 'nMMnnnFFnnnn', 'nnnnFnnFnn', 'nnnnnnn', ('', '......tt', '.....tYt', '...hhhhtthhhh'), n=(148, 90, 64), M=(188, 128, 96)),
    'cookies': ("""
......nnnnn
.....nMnDnnn
....nMnnnnnDn
....nDnnDnnnn
....nnnnnnnnn
.nnnnnDnnDnn
nMnDnnnnnnn
nnnnnDnnnn
nDnnnnnnn
nnnDnnDnn
.nnnnnnn""", dict(n=(220, 158, 84), M=(250, 208, 142), D=(92, 48, 30))),
    'cake': plate('......rr', '.....rYrr', '..ffffRRfffff', '.ffFffffffFfff', '.fffffffffffff', '.jfjjfjjjfjjjf', '.jjjjjjjjjjjjj', '.RSRRRSRRRRSRR', '.jjjjNjjjjNjjj', f=(255, 246, 240), j=(250, 214, 130), N=(214, 166, 80), R=(190, 34, 80)),
    'brownie': ("""
......dddddddd
....ddMMdddMddd
..ddMdddddNddNN
ddddddMdddddNNN
dMMdddddddNNNNN
NNNNNNNNNNNNNNN
nTnnnnTnnnNNNNN
nnnnTnnnnnNNNN
nnTnnnnTnnNN
nnnnnnnnnnN""", dict(d=(118, 64, 38), M=(172, 108, 68), N=(76, 40, 28), n=(96, 50, 32), T=(140, 80, 50))),
    'sweet_bread': ("""
....pppppp
..ppPPpppppp
.ppPpNpppNppp
.pPppNppNpppp
ppNpppNNpppNpp
pppNNpppNNNppp
nppppNppNppppn
nnppppNNppppnn
nnnnppppppnnnn
.nnTnnnnnnTnn
...nnnnnnnn""", dict(p=(250, 176, 176), P=(255, 220, 216), N=(212, 116, 124), n=(214, 144, 70), T=(166, 100, 44))),
    'churros': ("""
...nnn...nnn
..nMTnn.nMTnn
..nTMnn.nTMnn
..nMTnnnnMTnn
..nTMnMTnTMnn
..nMTnTMnMTnn
..nTMnMTnTMnn
..FRRRRRRRRF
..FFRFFRFFRF
...RFFRFFRF
...FFRFFRFF
...FRFFRFFR
....FFFFFF""", dict(n=(200, 124, 52), M=(250, 206, 130), T=(152, 84, 34), R=(214, 62, 54), F=(255, 250, 240))),
    'caramel_fruit': ("""
........kk
........kk
.....rrrkr
....rYMrrrr
...rYrrrrrrr
...rMrrrrrRr
...rrrrrrrRr
...nrrrrnrrn
....nrrnnrn
....nnnnnnn
.....n.nn
.....n""", dict(n=(222, 140, 48), M=(255, 210, 190), Y=(255, 240, 220))),
    'hot_chocolate': ("""
....W...W
.....W...W
....W...W
..uuuuuuuuu
.uuNFFNFFNuu
.uNFFFNNFFNuuu
.uuNNNNNNNuu.u
.uuuuuuuuuuu.u
.uuRRuRRuRRuuu
.uuuuuuuuuuu
..uuuuuuuuu
...uuuuuuu""", dict(u=(236, 226, 206), N=(108, 58, 36))),
    'lemonade': glass('nnnnnn nWnnnn nWnnWn nnnWWn nWnnnn nnnnnn', ('.......yyy', '......yFFFy', '......yFyFy'), n=(250, 234, 120), y=(250, 214, 50), F=(255, 248, 190)),
    'juice': glass('nnnnnn nMnnnn nMnnnn nMnnnn nnnnnn nnnnnn', ('.........R', '........F', '.......R', '.......F'), n=(246, 142, 40), M=(255, 200, 110)),
    'smoothie': glass('PPPPPP nPPPPn nMnnnn nMnnnn nnnnnn nnnnnn', ('....r....B', '...rYrppB', '..prrrppBp', '..pppFpppp'), n=(222, 74, 116), M=(255, 150, 176), p=(250, 170, 190), P=(250, 170, 190), B=(70, 130, 200)),
    'fruit_water': glass('nnnnnn nRRnWn nRSnnn nnnnOO nWnnOO nnRnnn', ('........GG', '.......GHG', '........G'), n=(250, 176, 190), O=(250, 170, 60)),
    # ------------------------------------------- subproductos, útiles y vajilla
    'bran': ("""
.....nn.nn
..nn.nMnnnnn
.nMnnnn.nMnn
.nnnnMnnnnn
nn.nnnnnMnnnn
nMnnnMnnnnnMn
nnnMnnnnMnnnn
.nnnnnMnnnnMn
..nnnnnnnnnn""", dict(n=(196, 146, 84), M=(236, 200, 140))),
    'corn_husk': ("""
......nn
.....nMnn
....nMnnn.n
....nMnnnnnn
.nn.nnMnnnMn
nMnn.nMnnnMn
nnMnnnnMnMnn
.nnMnnnMnMn
..nnMnnMMnn
...nnMnMnn
....nnMnn
.....nnn""", dict(n=(196, 200, 112), M=(236, 232, 172))),
    'knife_stone': (KNIFE, dict(s=(132, 132, 134), W=(172, 172, 172))),
    'knife_copper': (KNIFE, dict(s=(204, 112, 72), W=(248, 176, 132))),
    'knife_diamond': (KNIFE, dict(s=(68, 196, 190), W=(186, 250, 240))),
    'knife_netherite': (KNIFE, dict(s=(82, 70, 78), W=(128, 112, 118), Y=(226, 150, 60))),
    'ladle': ("""
...........hh
..........hEh
.........sss
........sWs
.......sWs
......sWs
.sssssWs
sWWWWsss
sWOOOOss
sOOOOOZs
.sOOOZss
.ssZZss
..ssss""", dict(O=(226, 104, 48))),
    'spatula': ("""
...........hh
..........hEh
.........hEh
........ss
.......sWs
...ssssWs
..sWZWWss
.sWZWZWWs
.sZWZWZWs
.sWZWZWZs
.sZWZWZss
.sWZWZss
.sssssss""", {}),
    'roller': ("""
...........EE
..........EMh
........kkkh
.......kCkkk
......kCkkkKk
.....kCkkkKk
....kCkkkKk
...kCkkkKk
..kCkkkKk
..kkkkKk
...kkKk
.hMkkk
hMh
hh""", dict(E=(146, 92, 54), M=(190, 130, 80))),
    'mold': ("""
.ssssssssssss
ssWWWWWWWWWWss
sWNNNNNNNNNNZs
ssNNNNNNNNNNss
sWsssssssssZZs
.sWssZssZssZs
.sWssZssZssZs
..sWsZssZsZs
..ssssssssss""", dict(N=(88, 92, 106))),
    'tray': ("""
...sssssssssss
..sWWWWWWWWWWWs
..sWnnnnnnnnnZs
.sWnnWnnnWnnnZs
.sWnnnnnnnnnnZs
sWnnWnnnWnnnnZs
sWnnnnnnnnnnnZs
sWWZZZZZZZZZZZs
ssssssssssssss
.ZZZZZZZZZZZZ""", dict(n=(126, 130, 146), W=(224, 230, 240), Z=(92, 96, 112))),
    'skewer': ("""
.............k
............kk
...........kC
.........kkk
........kCk
.......kCk
......kCk
.....kCk
....kCk
...kCk
.nnkk
nMnk
nnn""", dict(n=(200, 62, 54), M=(250, 150, 130))),
    'plate': ("""
....qqqqqq
..qqPPPPPPqq
.qPPPPPPPPPPq
.qPPqqqqqqPPq
qPPqPPPPPPqPPq
qPPqPPPPPPqPPq
qPPqPPPPPPqPPq
qPPqPPPPPPqPPq
.qPPqqqqqqPPq
.qPPPPPPPPPPq
..qqPPPPPPqq
....qqqqqq""", dict(q=(120, 168, 206), P=(214, 234, 246))),
    'cup': ("""
..uuuuuuuuu
.uuNNNNNNNuu
.uNNNNNNNNNuuu
.uuNNNNNNNuu.u
.uuuuuuuuuuu.u
.uuRRuRRuRRu.u
.uuuuuuuuuuuuu
.uuuuuuuuuuu
..uuuuuuuuu
...uuuuuuu""", dict(u=(236, 226, 206), N=(180, 164, 138))),
    'glass': ("""
vvvvvvvvvv
vL......Wv
vL......Wv
.vL....Wv
.vL....Vv
.vL....Vv
.vL....Vv
.vL....Vv
.vL....Vv
.vvVVVVvv
..vvvvvv""", {}),
    'recipe_book': ("""
.rrrrrrrrrrr
rRrrrrrrrrrrF
rRrYYYYYYYrrF
rRrYrrrrrYrrF
rRrrrFFFrrrrF
rRrrFFFFFrrrF
rRrrFFFFFrrrF
rRrrrFFFrrrrF
rRrrrMMMrrrrF
rRrYrrrrrYrrF
rRrYYYYYYYrrF
rRrrrrrrrrrrF
.rFFFFFFFFFFF
..rrrrrrrrrr""", dict(r=(190, 54, 46), R=(132, 30, 32), M=(206, 206, 214))),
})


# ---------------------------------------------------------------- las cosechas de la 0.5.0
ICONS.update({
    'rice': ("""
...........aa
....a.....aaT
...aaT...aaT
..aaT...aaTaa
..aT.aa.aTaaT
.aaTaaTaaTaT
.aTaaTaaTaaT
..aaTaaTaaT
..ggaTaaTg
...ggggTg
....ggHg
....RRRR
....gHgg
...gg.ggg
..gg...gg""", dict(a=(240, 220, 142), T=(200, 158, 74), g=(134, 170, 74), H=(178, 206, 110), R=(188, 60, 46))),
    'cabbage': ("""
.....gggg
...ggaaaagg
..gaaaVaaaag
.gaaVaVaVaaag
.gaaaVVVaaaag
gaaaaaVaaaaaag
gaVaaaVaaaVaag
gaaVaaVaaVaaag
gaaaVaVaVaaaGg
.gaaaVVVaaaGg
.ggaaaVaaaGGg
..gggaVaGGgg
....ggggg""", dict(g=(96, 162, 88), a=(158, 212, 132), V=(222, 242, 202), G=(112, 176, 98))),
    'grape': ("""
......BB
.ggg..B.ggg
gHggg.BgHggg
.ggggBBgggg
..pppppppp
.pLpppLpppp
.pppppppppp
..pLppLppPp
..ppppppppp
...ppLpppP
...pppppP
....ppPp
....pppp
.....pp""", dict(p=(132, 62, 158), L=(202, 142, 224), P=(94, 40, 116), H=(140, 200, 88))),
    'lettuce': ("""
...g..gg..g
.ggaggaaggagg
gaaHaaHaaHaaag
gaHaaHHaaHaaag
.gaHaaVaaHaag
gaaHaaVaHaaaag
gaaaHaVaHaaGag
.gaaaHVHaaGag
.ggaaHVHaaGgg
..ggaaVaaGgg
...ggaVaGgg
....gVVVg
.....vvv""", dict(g=(104, 176, 56), a=(160, 216, 88), H=(204, 238, 136), V=(240, 248, 208), G=(120, 188, 66), v=(226, 238, 190))),
    'cucumber': ("""
..........gE
........gggg
......gggGgg
.....ggHgggg
....ggHgGggg
...ggHgggGg
..ggHggGggg
.ggHggggGg
.gHgGgggg
ggHggggg
gHggGgg
gggggg
.gggg""", dict(g=(66, 144, 60), H=(154, 212, 106), G=(40, 104, 42))),
    'bell_pepper': ("""
......G
.....GG
..rrrGGrrr
.rrrGGGGrrr
rrSrrGrrrrrr
rSSrrRrrrRrr
rSrrrRrrrRrr
rSrrrRrrrRrr
rrrrrRrrrRrr
.rrrrRrrRrr
.rrrrRrrRrr
..rrrRrRrr
..rrrrrrr
...rr.rr""", dict(r=(226, 52, 38))),
    'coffee_cherry': ("""
.......BB
...ggg.B
..gHgggB
.ggHggBBrrr
...gggBrrSrr
..rrr.rrSrrrr
.rrSrrrrrrrRr
rrSrrrrrrrRRr
rrrrrRrrrrRr
rrrrrRr.rrr
.rrrRRrrrr
..rrrrrSrrr
.....rrrrrr
......rrrr""", dict(r=(206, 44, 40), H=(136, 196, 96), g=(56, 122, 60))),
    'tea_leaf': ("""
......g
.....ggg
.....gHg
.gg.ggHgg
gHgggHgg.ggg
gHHggHggggHgg
ggHHgHggHHHgg
.gggHHgHHgggg
..ggGHHHggg
....gGHgg
.....gHg
......B
......B
.....BB""", dict(g=(112, 184, 74), H=(186, 230, 124), G=(76, 140, 52))),
    'pineapple': ("""
..g..g..g
..gg.gg.gg
...ggHggg
..gggHgggg
....gggg
...yyyyyy
..yYTyyTyy
.yYyyTTyyyy
.yTyyTTyyTy
.yyTTyyTTyy
.yyTTyyTTDy
.yTyyTTyyDy
..yyyTTyDy
...yyyyyy""", dict(y=(240, 176, 48), Y=(255, 224, 120), T=(188, 118, 34), D=(206, 136, 36), H=(150, 206, 110), g=(74, 146, 78))),
    'zucchini': ("""
.........YOY
........YOOO
........gYOY
.......gHggY
......gHgGgg
.....gHgggGg
....gHgGgggg
...gHgggGgg
..gHgGgggg
.ggHgggGg
.gHgGggg
.ggggGg
..gggg""", dict(g=(56, 122, 52), H=(168, 214, 122), G=(112, 172, 80), Y=(255, 206, 70), O=(244, 146, 36))),
    'spinach': ("""
.....ggg
....ggHgg
....gHgHgg
...ggHHgggg
...gggHgggg
.ggggHHggggg
gggHgHgggHggg
gHgHHHggHHgHg
ggHHgHHHHgHgg
.ggggHHggggg
...ggHgggg
.....HH
.....RH
.....RR""", dict(g=(44, 126, 56), H=(140, 202, 106), R=(204, 96, 116))),
    'eggplant': ("""
.........GG
......ggGG
.....ggggg
....pgpggpg
...pppppgpp
..ppLpppppp
.ppLLpppppp
.pLLppppppP
ppLppppppPp
ppLppppppPp
pppppppppP
.pppppppPp
..ppppPpp
...ppppp""", dict(p=(98, 44, 124), L=(184, 124, 208), P=(66, 28, 88), G=(92, 148, 66), g=(110, 166, 78))),
    'orange': ("""
.......B.ggg
......BBgHgg
...ooooBggg
..ooooooooo
.ooYYoooooooo
.oYYooooooooo
ooYoooooTooooo
oooooToooooooo
oooooooooooDoo
ooToooooooDDoo
.ooooooToooDo
.oooooooooDoo
..oooooooooo
....oooooo""", dict(o=(250, 142, 30), Y=(255, 206, 130), T=(226, 112, 16), D=(222, 108, 20), H=(140, 200, 88))),
    'golden_pippin': ("""
......B
......B.gg
..yyy.BgHgg
.yyyyyByyyg
yyWWyyyyyyyy
yWWyyyyyRyyy
yWyyyyyRRRyy
yyyyyyyyRRyy
yyyyyyyRRRyy
yyyyyyyyRTyy
.yyyyyyyTyy
.yyyyyyTTyy
..yyyyyyyy
...yy.yyy""", dict(y=(252, 200, 58), R=(244, 138, 62), T=(218, 150, 34), H=(150, 206, 96))),
    'vanilla_pod': ("""
.ww..ww
.wYwwYw....d
..wYYw....dd
.wwYYww..ddd
.wYwwYw.ddLd
.ww..ww.dLdd
.......ddLd
......ddLdd
..d..ddLdd
.dd.ddLdd
.dLddLdd
ddLdLdd
dLddddd
dddddd
.dddd""", dict(d=(94, 58, 40), L=(158, 108, 70), w=(250, 244, 214), Y=(240, 200, 80))),
    'cumin': ("""
.......cc
.cc...cDcc
cDcc..cDc
.cDc.ccc.cc
..cc.cDcccDc
.cc..cDc.cDcc
cDcccccc..cc
cDDcccDcc
.ccccDDc.cc
..cDcccccDcc
.ccDc..ccDDc
.cDcc...cccc
.ccc""", dict(c=(196, 148, 82), D=(128, 86, 42))),
    'ginger': ("""
.........cc
........cCcc
..cc...ccCcc
.cCcc..cCcc
.cCcccccccc.cc
..ccCCCccccccCc
..cCCcccKccccc
.cCCccccKcccc
ccCccKccccKc
cCcccKccccKcc
ccccccccccccCc
.ccc.cccc.cccc
......cc""", dict(c=(222, 178, 114), C=(250, 222, 164), K=(170, 122, 70))),
    'shiitake': ("""
.....hhhhh
...hhMMhhhh
..hhMMhhhhhh
.hhMhhhMhhhhh
hhMhhMhhhhMhhh
hhhhhhhhhhhhEh
hEhhMhhhMhhEEh
.hhhhhhhhhhhh
...FcFcFcFc
....cccccc
.....cccc
.....cCcc
.....cccK
....ccccc""", dict(h=(150, 92, 50), M=(218, 170, 118), E=(112, 64, 34), c=(240, 224, 196), K=(202, 178, 144), F=(214, 190, 156))),
    'moon_lotus': ("""
......ww
.....wWWw
.a..wWWWWw..a
aAa.wWWWWw.aAa
aAAawWWWWwaAAa
aAAAaWWWWaAAAa
.aAAAaYYaAAAa
.aaAAAYYAAAaa
..aaaAAAAaaa
...aaaaaaaa
tttttttttttttt
.tHHtttttHHtt
...tttttttt""", dict(a=(118, 146, 230), A=(172, 194, 252), w=(208, 220, 250), Y=(255, 224, 120), t=(48, 104, 126), H=(96, 162, 182))),
    'ember_root': ("""
......R...R
...R..Rg.R
....RgRgR
.....ggg
....eeeee
..eeeYOeeee
.eeOYYeeeeee
.eOYYeeeOeee
.eeOOeeOYOee
.eeeeeeOYYee
..eeOeeeOOe
...eOYeeee
....eeOe
.....eee
......e""", dict(e=(176, 58, 32), O=(250, 142, 44), Y=(255, 224, 118), g=(120, 52, 52), R=(238, 108, 46))),
    'oat': ("""
......t
.....tTt
.t...tTt...t
tTt.t.t.t.tTt
tTttTttTttTTt
.t.tTttTt.t
.tt.t.t.tt
tTTt.K.tTTt
.tTtKKKtTt
..ttKKKtt
....KKK
....RRR
....KKK
...KK.KK
..KK...KK""", dict(t=(232, 202, 124), T=(190, 142, 66), K=(214, 178, 98), R=(96, 146, 62))),
    'avocado': ("""
.....ddd
....dcCcd
...dcCCCcd
...dcCCCcd
..dcCCYYccd
..dcCYYYccd
.dcCYhhhYccd
.dcCYhMhhccd
.dcCYhhhhccd
.dccYhhhYccd
.dcccYYYcccd
..dcccccccd
...ddcccdd
.....ddd""", dict(d=(52, 86, 44), c=(168, 202, 90), C=(208, 226, 126), Y=(236, 238, 160), h=(140, 84, 44), M=(206, 150, 94))),
    'soybean': ("""
..........gg
........gggg
......ggaagg
.....gaHaag
....ggaaagg
...gaagggg.gg
...gHaag.ggg
..ggaag.gaagg
..ggggggHaag
...ggggaaagg
....gaaggg
...gHaag
...gaag
...ggg""", dict(g=(120, 160, 64), a=(214, 208, 118), H=(246, 240, 180))),
})


def packet(emblem, band, **colors):
    """Sobre de semillas: la cosecha en 6 filas de 6 (1 a 4, colores planos) y una franja de color."""
    a = emblem.split()
    return '\n'.join(['pppppppppp', 'pppppppppp', 'pKKKKKKKKp', 'pppppppppp', *(f'pp{r.replace("_", "p")}pp' for r in a), 'pppppppppp',
                      'uuuuuuuuuu', 'uuYuYYuYuu', 'pppppppppp']), {'p': (238, 222, 184), 'K': (188, 164, 120), 'u': band, **colors}


GREEN = (82, 150, 60)
SEEDS = {
    'tomato': ('__22__ _1221_ 113111 131111 111111 _1111_', (206, 60, 48), {'1': (216, 50, 40), '2': GREEN, '3': (250, 150, 120)}),
    'onion': ('__22__ __11__ _1311_ 131141 131141 _1111_', (176, 88, 130), {'1': (196, 104, 148), '2': GREEN, '3': (242, 196, 218), '4': (150, 66, 110)}),
    'corn': ('___11_ __1311 _13112 211312 _2112_ __22__', (228, 172, 44), {'1': (246, 200, 60), '2': GREEN, '3': (255, 236, 150)}),
    'garlic': ('___2__ __11__ _1131_ 113131 113131 _1111_', (150, 126, 178), {'1': (250, 246, 250), '2': GREEN, '3': (186, 152, 194)}),
    'chili': ('____22 ___211 ___131 __131_ 1131__ _11___', (188, 36, 30), {'1': (212, 36, 30), '2': GREEN, '3': (255, 140, 110)}),
    'strawberry': ('_2222_ 112211 113131 131111 _1131_ __11__', (226, 74, 96), {'1': (226, 46, 70), '2': GREEN, '3': (255, 224, 140)}),
    'bean': ('__11__ _131__ _11___ _11_3_ __1111 ___11_', (140, 66, 44), {'1': (150, 58, 42), '3': (226, 150, 120)}),
    'lemon': ('____2_ _1112_ 131111 131111 111111 _111__', (240, 206, 52), {'1': (252, 218, 58), '2': GREEN, '3': (255, 250, 190)}),
    'cinnamon': ('_1__1_ 1313_1 131311 131311 131311 _1_11_', (160, 92, 48), {'1': (164, 90, 44), '3': (222, 156, 98)}),
    'cilantro': ('_11_11 113111 _1131_ __22__ __2___ __2___', (92, 170, 84), {'1': (104, 188, 84), '2': GREEN, '3': (182, 232, 140)}),
    'basil': ('__11__ _1311_ 113111 113111 _1311_ __2___', (46, 124, 62), {'1': (50, 138, 58), '2': (36, 98, 46), '3': (134, 206, 110)}),
    'oregano': ('_33_3_ 3113_3 _11311 __112_ _112__ __2___', (150, 104, 168), {'1': (120, 158, 96), '2': (92, 120, 70), '3': (206, 150, 214)}),
    'peppercorn': ('2_11__ _23111 _1111_ _13111 __111_ ___1__', (60, 60, 70), {'1': (56, 44, 48), '2': GREEN, '3': (150, 130, 132)}),
    'olive': ('___22_ 22_2__ _112__ 13111_ 11111_ _111__', (126, 146, 62), {'1': (128, 142, 50), '2': GREEN, '3': (212, 222, 130)}),
    'rice': ('___11_ _11_31 31_112 _112__ __2___ __2___', (196, 164, 86), {'1': (228, 200, 110), '2': GREEN, '3': (250, 236, 170)}),
    'cabbage': ('_1111_ 113311 131131 131131 113311 _1111_', (104, 168, 96), {'1': (116, 184, 100), '3': (206, 236, 180)}),
    'grape': ('___2__ _1122_ 131131 111111 _1311_ __11__', (122, 58, 146), {'1': (132, 62, 158), '2': GREEN, '3': (204, 146, 226)}),
    'lettuce': ('1_11_1 131131 113311 _1331_ _1331_ __33__', (138, 200, 74), {'1': (136, 202, 74), '3': (224, 246, 160)}),
    'cucumber': ('____11 ___131 __131_ _131__ 131___ 11____', (60, 140, 60), {'1': (60, 138, 56), '3': (160, 216, 112)}),
    'bell_pepper': ('___2__ __22__ 113111 131111 111111 _1__1_', (222, 58, 42), {'1': (222, 52, 38), '2': GREEN, '3': (255, 150, 126)}),
    'coffee': ('_2222_ 22__22 11__11 31__31 11__11 ______', (118, 74, 46), {'1': (208, 46, 42), '2': (56, 122, 60), '3': (255, 150, 130)}),
    'tea': ('__1___ _131__ _13_11 __3131 __331_ ___3__', (120, 180, 84), {'1': (110, 182, 74), '3': (64, 128, 48)}),
    'pineapple': ('2_22_2 _2222_ _1311_ 131131 113111 _1311_', (236, 168, 48), {'1': (242, 180, 52), '2': GREEN, '3': (184, 112, 32)}),
    'zucchini': ('___4_4 ____4_ __1111 _13311 13311_ 1111__', (58, 124, 56), {'1': (52, 116, 48), '3': (150, 202, 108), '4': (250, 164, 40)}),
    'spinach': ('__11__ _1311_ 113111 113111 1_3_11 __3___', (40, 112, 54), {'1': (40, 116, 52), '3': (138, 200, 104)}),
    'eggplant': ('___22_ __22__ _1111_ 131111 131111 _1111_', (108, 54, 134), {'1': (104, 48, 130), '2': GREEN, '3': (190, 132, 212)}),
    'orange': ('____2_ _1112_ 131111 131111 111111 _1111_', (246, 142, 40), {'1': (250, 144, 34), '2': GREEN, '3': (255, 212, 140)}),
    'apple_tree': ('___2__ 11_211 131111 131141 111141 _1111_', (232, 184, 60), {'1': (250, 202, 64), '2': GREEN, '3': (255, 246, 190), '4': (240, 128, 60)}),
    'avocado': ('__11__ _1331_ _1331_ 134431 134431 _1111_', (60, 96, 50), {'1': (56, 92, 48), '3': (206, 224, 124), '4': (146, 88, 46)}),
    'vanilla': ('33__1_ 343_1_ 33_1_1 __1_1_ _1_1__ 1_1___', (222, 206, 150), {'1': (98, 60, 42), '3': (244, 236, 200), '4': (236, 190, 60)}),
    'cumin': ('_1__1_ 13_13_ _1_11_ __1__1 _13_13 __1__1', (178, 134, 74), {'1': (150, 104, 54), '3': (222, 180, 116)}),
    'ginger': ('___11_ 11_13_ 131111 _11311 1311_1 _1____', (216, 170, 104), {'1': (206, 158, 94), '3': (248, 218, 160)}),
    'shiitake': ('__11__ _1311_ 111131 131111 __44__ __44__', (142, 92, 58), {'1': (150, 92, 50), '3': (220, 172, 120), '4': (232, 214, 184)}),
    'moon_lotus': ('__33__ 1_33_1 113311 _1441_ __11__ 222222', (92, 112, 196), {'1': (124, 150, 236), '2': (48, 104, 126), '3': (196, 210, 248), '4': (250, 206, 90)}),
    'ember_root': ('__1_1_ __11__ _1331_ 134431 _1331_ __11__', (188, 66, 36), {'1': (166, 56, 34), '3': (240, 122, 40), '4': (255, 218, 110)}),
    'oat': ('_1_1__ 131131 _1_13_ 1313__ _122__ __2___', (206, 168, 92), {'1': (214, 176, 92), '2': (150, 130, 62), '3': (248, 228, 160)}),
    'soybean': ('____11 __1131 _1311_ _1131_ 1311__ 11____', (150, 172, 82), {'1': (128, 160, 64), '3': (232, 222, 136)}),
}
ICONS.update({f'{k}_seeds': packet(emblem, band, **colors) for k, (emblem, band, colors) in SEEDS.items()})
ICONS.update({
    'compost': ("""
.....GG
....GHG..H
...eeGeeHG
..eeeeeGeee
.eeYeeeeeeee
.eeeeeNeeeRe
eeeNeeeeeeeee
eeeeeeeYeeNee
eRNeeeeeeeeee
.eeeeeeeeeee""", dict(e=(112, 76, 48), N=(76, 48, 32), Y=(222, 206, 160), R=(206, 96, 56))),
    'growth_fertilizer': ("""
....kkkkkk
.....RRRR
...kkkkkkkk
..kkkkkkkkkk
.kkkkkHHkkkkk
.kkkkHHHHkkkk
.kkkHHGGHHkkk
.kkkkkGGkkkkk
.kkkkkGGkkkkk
.kkkkkGGkkkkk
..kkkkkkkkkk
...kkkkkkkk""", dict(R=(70, 146, 60), G=(58, 128, 48), H=(110, 196, 76))),
    'yield_fertilizer': ("""
....kkkkkk
.....RRRR
...kkkkkkkk
..kkkkkkkkkk
.kkkkkkkkkkkk
.kkkkkMMkkkkk
.kkkkkMMkkkkk
.kkMMMMMMMMkk
.kkMMMMMMMMkk
.kkkkkMMkkkkk
..kkkkMMkkkk
...kkkkkkkk""", dict(R=(214, 120, 40), M=(236, 140, 44))),
    'quality_fertilizer': ("""
....kkkkkk
.....RRRR
...kkkkkkkk
..kkkkkkkkkk
.kkkkkMMkkkkk
.kkkkkMMkkkkk
.kMMMMMMMMMMk
.kkkMMMMMMkkk
.kkkMMMMMMkkk
.kkMMMkkMMMkk
..kMMkkkkMMk
...kkkkkkkk""", dict(R=(216, 170, 40), M=(246, 200, 60))),
})


# ---------------------------------------------------------------- lo que lleva encima quien cocina (0.6.0)
ICONS.update({
    'recipe_page': ("""
..eeeeeeeeee
.eeeeeeeeeeEe
.eeRReeeeeeEE
.eRRRRZZZZZee
.eRRRReeeeeee
.eeRReZZZZeee
.eeeeeeeeeeee
.eZZZZZZZZeee
.eeeeeeeeeeee
.eZZZZZZeeeee
.eeeeeeeeRRee
.eZZZZZeRRRRe
.eeeeeeeeRRee
..eeeeeeeeee""", dict(e=(250, 238, 206), Z=(168, 142, 112), R=(212, 60, 50), E=(214, 194, 150))),
    'portable_mortar': ("""
..........hhh
.........hhhh
........hhhh
.......hhhh
.sssshhhssss
ssZZZhhZZZsss
sssGGGHGGssss
.sssssssssss
.sWssssssssZ
.sWsssssssZZ
..ssssssssZ
...sssssZZ
..ssssssssss
..ssssssssss""", dict(s=(176, 176, 184), Z=(120, 120, 132), W=(224, 224, 232))),
    'ingredient_bag': ("""
...rr.gg.oo
..rrrrGggooo
..rrrgggoooo
.TTTTTTTTTTT
..kkkkkkkkk
.RRRRRRRRRRR
.kkkkkkkkkkk
kkkCkkkkkCkkk
kkkkkkkkkkkkk
kkkkkHHkkkkkk
kkkkHGGHkkkkk
kkkkkGGkkkkkk
kkkkkkkkkkKkk
.kkkkkkkkKkk""", dict(k=(196, 148, 92), T=(150, 104, 60), R=(204, 62, 54), C=(232, 194, 140))),
    'cooking_apron': ("""
...R......R
...R......R
..RwwwwwwwwR
...wwwwwwww
...wwwSSwww
RRRwwSSSSwwRRR
..wwwwSSwwww
.wwwwwwwwwwww
.wRRRRRRRRRRw
.wwRwwwwwwRww
.wwRwwwwwwRww
.wwRRRRRRRRww
.wwwwwwwwwwww
..wwwwwwwwww""", dict(w=(248, 242, 230), R=(204, 62, 54), S=(240, 140, 60))),
    'cooking_gloves': ("""
....rrrr
...rrrrrr
...rSrrrr.rr
...rSrrrrrrrr
...rrrrrrrrrr
...rrWrWrrrrr
...rrWWWrrrr
...rrrWrrrr
...rrrrrrrr
...rrrrrrr
...CCCCCCC
...ccccccc
...cccccccc
...CCCCCCC""", dict(r=(214, 58, 48), S=(250, 132, 112), c=(250, 238, 214), C=(236, 210, 168))),
})


# ---------------------------------------------------------------- los platos de la 0.5.0
def cup(r1, r2, r3, band='RRuRRuRR', top=('....W...W', '.....W...W', '....W...W'), **colors):
    """Taza de barro: lo de dentro (7, 9 y 7 letras), la franja y el vapor."""
    return '\n'.join([*top, '..uuuuuuuuu', f'.uu{r1}uu', f'.u{r2}uuu', f'.uu{r3}uu.u', '.uuuuuuuuuuu.u', f'.uu{band}uuuu'[:14], '.uuuuuuuuuuu',
                      '..uuuuuuuuu', '...uuuuuuu']), {'u': (236, 226, 206), **colors}


def taco(*filling, **colors):
    """Tortilla doblada de maíz con su relleno asomando por arriba."""
    return '\n'.join([*filling, '..ttttttttlHlSl', '.tttttttttttlFl', '.ttYtttttttttlH', '.tttttttBtttttt', '.ttttttttttttTt', '.ttttBttttBttTt',
                      '..ttttttttttTt', '...tttttttttt']), colors


MEAT, FAT = (178, 74, 62), (250, 214, 196)
RICE = dict(f=(252, 250, 240), K=(214, 208, 196))
SHEET = """
...eeeeeeeeee
..eYYYeeeeeee
..eYeeeeeeeBe
.eeeeeeeeeeBe
.eeeeeeeeeBee
.eYeeeeeeeBee
.eeeeeeeeeBe
eeeeeeeeeeBe
eeBBBBBBBBee
eeeeeeeeeee"""

ICONS.update({
    # ---------------------------------------------------------- preparaciones
    'breadcrumbs': dish('......n', '....nMnnn', '...nnnMnnnT', '..nMnTnnnMnn', '.nnnnMnnTnnnnn', n=(226, 168, 92), M=(252, 220, 156), T=(172, 108, 48)),
    'bun': ("""
....nnnnnn
..nnMFnnFnnn
.nMMnnFnnnFnn
.nMnFnnnFnnnn
nnnnnnFnnnnnnn
nnnnnnnnnnnnTn
CCCCCCCCCCCCCC
.cccccccccccc
nnnnnnnnnnnnnn
nnnnnnnnnnnTTn
.nTTTTTTTTTTn
..nnnnnnnnnn""", dict(n=(220, 142, 62), M=(250, 196, 120), T=(176, 98, 40))),
    'flour_tortilla': ("""
.....cccccc
...ccCCccccccc
..cCCcccccKcccc
.ccCccccccccccc
.cccccKKccccccc
.ccccccccccccKc
cKccccccccccKKcc
ccKKcccccKKKKccc
.ccKKKKKKKKcccc
..cccccccccccc
....cccccccc""", dict(c=(250, 236, 206), C=(255, 252, 236), K=(208, 168, 116))),
    'lasagna_sheet': ("""
eeeeeeeeeeeee
eYYYYYYYYYYYe
eeeeeeeeeeeBe
.BBBBBBBBBBBB
eeeeeeeeeeeee
eYYYYYYYYYYYe
eeeeeeeeeeeBe
.BBBBBBBBBBBB
eeeeeeeeeeeee
eYYYYYYYYYYYe
eeeeeeeeeeeBe""", dict(e=(248, 218, 126), Y=(255, 242, 188), B=(204, 156, 66))),
    'pastry_dough': (DOUGH, dict(c=(238, 206, 160), C=(255, 234, 200), K=(196, 150, 102), F=(255, 232, 130), W=(255, 244, 180))),
    'batter': bowl('jjFjjjjjj', 'jFjjjjTjjjjj', 'jjjTTTjjjj', 'jjjjjjj', ('.........ss', '........sWs', '........jjs', '...hhhhhjhhhh'), j=(252, 238, 190), T=(226, 200, 136)),
    'oat_flakes': bowl('nMnnnMnnn', 'nnnMnnnTnMnn', 'nTnnMnnnnT', 'nnMnnnT', ('....nnnn', '...nMnnnMnn', '..nnnTnnnnnn', '..hnnMnnnTnnh'), n=(232, 206, 154), M=(254, 240, 206), T=(184, 146, 90)),
    'cheese': ("""
..........eee
.......eeeeee
....eeeeYYeee
.eeeeYYeeeeee
RRRRRRRRRRRRRR
eeeeeeeBBeeeee
eBBeeeeBBeeeee
eBBeeeeeeeBeee
eeeeeBeeeeeeee
eeeeeeeeeBBeee
eeeBeeeeeBBeee
RRRRRRRRRRRRRR""", dict(e=(250, 200, 74), Y=(255, 232, 142), B=(206, 148, 38), R=(196, 72, 44))),
    'vinegar': bottle('CCCCCC CnMnnC CnnMnC CCCCCC', n=(150, 48, 84), M=(214, 112, 146), C=(252, 240, 214)),
    'vanilla_extract': bottle('CCCCCC CYFYCC CFYFGC CCCCCC', n=(112, 62, 34), C=(252, 240, 214), Y=(236, 196, 70)),
    'dried_chili': ("""
kk
.kk
..rrr
..rRrr.kk
..rrRr..kk
...rRrr..rrr
...rrRrr.rRrr
....rrRrrrrRr
.....rrRrrrRrr
......rrrrrrRrr
........rr.rrRrr
............rrrr
..............rr""", dict(r=(126, 34, 32), R=(82, 20, 24), k=(150, 122, 70))),
    'chili_powder': dish('......r', '.....rSrr', '....rSrrRr', '..rrrrrrrrrr', '.rrSrrrRrrrRrr', r=(204, 58, 34), S=(248, 134, 88), R=(146, 32, 24)),
    'curry_powder': dish('......n', '.....nMnn', '....nMnnTn', '..nnnnnTnnnn', '.nnMnnnnnnTnnn', n=(228, 162, 36), M=(255, 214, 104), T=(172, 108, 24)),
    'ground_beef': ("""
....aaa.aaa
..aaMaaaMaaaa
.aMaaFaaaaFMaa
.aaaMaaaMaaaaa
aaFaaaaMaaFaaMa
aMaaaMaaaaaMaaa
aaaaFaaaMaaaaFa
.aMaaaaFaaaMaa
CCCCCCCCCCCCCCC
.CCCCCCCCCCCCC""", dict(a=MEAT, M=(222, 116, 100), F=FAT, C=(250, 244, 230))),
    'cured_pork': ("""
......KK
.....KKKK
......KK
...aaaKKaaa
..aaMaaaaaaaa
.aFFFFFFFFFFaa
.KKKKKKKKKKKKK
.aaMaaaaaaaaaa
.aFFFFFFFFFFFa
.KKKKKKKKKKKKK
.aaaaaMaaaaaaa
..aFFFFFFFFaa
...aaaaaaaaa""", dict(a=(190, 84, 80), M=(232, 140, 130), F=(252, 224, 208), K=(236, 214, 164))),
    'bacon': ("""
..aaa...aaa
.aFFaa.aFFaa
.aFaaaaaFaaaa
..aFFaaaaFFaa
..aaFFa..aaFFa
...aaFFa.aaaFFa
..aaFFa..aaFFa
.aaFFa..aaFFa
.aFFaa..aFFaa
.aFFaaa.aFFaaa
..aaFFaa.aaFFaa
...aaFFa..aaFFa
....aaaa...aaaa""", dict(a=(170, 58, 46), F=(248, 192, 150))),
    'smoked_salmon': ("""
.........nnnn
.....nnnnnMnnn
..nnnnMnnnMnnnn
.nnMnnnMnnnMnnn
nnnnMnnnMnnnMnn
nMnnnMnnnMnnnn
nnMnnnMnnnnnn
.nnMnnnnnn.GG
..nnnnnn..GHG
...kkkkkkkkGG
..kkkkkkkkkkkk""", dict(n=(232, 104, 66), M=(255, 188, 150))),
    'smoke_brine': jar('nnnnnn nnnWnnnn nWnnnnnn nnnnGnnn nnnGGGnn nWnnGnnn nnnnnnWn FFnFFFnF', 'k', n=(164, 206, 206), W=(236, 250, 250), F=(255, 255, 255)),
    'cooked_rice': bowl('fffKfffKf', 'fKfffKfffffK', 'fffKffffKf', 'fKfffff', ('...W....W', '.....ffff', '...fffKffff', '..ffKffffKffh'), **RICE),
    'sushi_rice': bowl('fffKfffKf', 'fKfffKfffffK', 'fffKffffKf', 'fKfffff', ('.........kk', '.....fffkk', '...ffffkkff', '..ffKffkkffhh'), **RICE),
    'nori': ("""
...nnnnnnnnnnn
...nNnnnnNnnnn
...nnnnNnnnnNn
..nnnMnnnnnnnn
..nNnnnnnNnnn
..nnnnnMnnnnn
.nnnMnnnnnnNn
.nnnnnnNnnnnn
.nNnnnnnnMnn
nnnnnNnnnnnn
nnMnnnnnNnnn
nnnnnnnnnnnn""", dict(n=(38, 74, 56), N=(24, 48, 40), M=(76, 124, 86))),
    'adobo': jar('rrrrrr rSrrrRrr rrrrrrrr rrRrrYrr rSrrrrrr rrrYrrRr rRrrrrrr rrrrSrrr', r=(166, 44, 28), S=(222, 98, 58), R=(110, 24, 20)),
    'soy_sauce': bottle('CCCCCC CRRRRC CRFFRC CCCCCC', n=(66, 36, 30), C=(252, 240, 214)),
    'soy_mash': dish('.....nnnn', '...nnMnnTnn', '..nMnnTnnMnn', '..nnTnnMnnnnn', '.nnMnnnnnTnnMn', n=(176, 120, 66), M=(232, 190, 124), T=(122, 76, 40)),
    'mayonnaise': jar('ffffff fFFfffff fFffffff fffffffK ffffffKK fffffffK fFffffff ffffKfff', 'k', f=(255, 246, 206), K=(228, 208, 146)),
    'dressing': bottle('nGnnMn nnnGnn GnMnnG nnGnnn', n=(222, 204, 82), M=(255, 244, 170), G=(84, 140, 50)),
    'dried_fruit': bowl('oOornrrno', 'rRoSonMnrRoo', 'nMnooOorRn', 'orRnnoo', ('.....oo', '....oOSo.rr', '..nnoSoorRrr', '..hMnnoorrrhh'), o=(236, 142, 42), O=(255, 204, 116), S=(190, 96, 24), n=(110, 54, 74), M=(176, 108, 130), r=(178, 48, 44), R=(110, 24, 30)),
    'custard': bowl('jjFjjjjjj', 'jFFjjjjTjjjj', 'jjjjjTTTjj', 'jjjjjjj', ('', '......jj', '.....jFjj', '...hhjjjjjhhh'), j=(252, 216, 96), F=(255, 244, 178), T=(220, 168, 52)),
    'dried_coffee': dish('.....nnn', '...nnMnNnn', '..nMnNnnMnn', '..nnnnMnNnnnn', '.nNnMnnNnnnMnn', n=(122, 58, 44), M=(184, 106, 82), N=(74, 32, 28)),
    'roasted_coffee': ("""
....nnn
...nMnNn..nnn
..nMnNnn.nMnNn
..nnNnn.nMnNnn
...nnn..nnNnn
.nnn..nnnnnn
nMnNn.nMnNn.nnn
nnNnnnMnNnnnMnNn
.nnn.nnNnnnMnNnn
......nnn.nnNnn
...........nnn""", dict(n=(98, 54, 32), M=(168, 108, 68), N=(48, 26, 20))),
    'ground_coffee': ("""
...kkkkkkkk
..kkCkkkkkkk
...kkkkkkkk
....RRRRRR
...kkkkkkkkk
..kkCkkkkkkKk
..kCkkNNkkkKk
..kkkNMnNkkKk
..kkkNnMNkkKk
..kkkkNNkkkKk
..kkkkkkkkKKk
..kNnNNnNNnNk
...nnnnnnnnn""", dict(n=(98, 54, 32), M=(168, 108, 68), N=(66, 36, 24))),
    'withered_tea': ("""
........gg
......ggHgg
.gg...gHggg
gHgg.ggGgg
ggHggGGgg..gg
.ggGGGgg.ggHgg
..gg.Eg.ggHggg
.gg..EggGGggg
gHgg.EGGgg
ggHggEg
.ggGGE
...gE
....E""", dict(g=(142, 138, 70), H=(196, 188, 108), G=(100, 92, 48))),
    'roasted_tea': dish('.....g..g', '...ggHggGgg', '..gHgGgggHgg', '..ggGggHgGggg', '.gHggGgggGgHgg', g=(84, 74, 44), H=(140, 122, 70), G=(48, 42, 30)),
    'arcane_syrup': bottle('nMnnnn nnFnMn nFWFnn nnFnnn', n=(120, 86, 214), M=(180, 150, 250), F=(206, 226, 255)),
    'ember_paste': dish('......r', '....rYrrr', '...rrrOYrrX', '..rOrrXrrOrr', '.rrYrrOrrrXrrr', r=(214, 74, 26), O=(255, 168, 60), X=(92, 34, 30)),
    'raisin_bran': bowl('nMnRnnMnn', 'nRnnYnnnRnnM', 'nnMnRnnMnR', 'nRnnMnn', ('', '....nnnn', '...nMRnnYnn', '..hnnnMnnRnnh'), n=(204, 158, 92), M=(242, 210, 152), R=(112, 40, 62)),
    'beef_patty': ("""
....aaaaaa
..aaMMaaaaaaa
.aMXaaaXaaaXaa
.aaaXaaaXaaaXa
aaXaaXaaaXaaaaa
aaaXaaXaaaXaaTa
aaaaXaaXaaaXTTa
.aaaaaaaaaaTTa
.aTTTTTTTTTTaa
...aaaaaaaaa""", dict(a=(138, 74, 46), M=(198, 126, 86), X=(68, 34, 28), T=(100, 50, 34))),
    'pizza_base': ("""
.....cccccc
...cccCCccccc
..ccCKKKKKKccc
.ccKmmmmmmmKcc
.cCKmMmmmmmKcc
ccKmmmmmMmmmKcc
ccKmmmmmmmmmKcc
.ccKmmMmmmmKcc
.cccKKKKKKKccc
..ccccccccccc
....ccccccc""", dict(c=(244, 214, 150), C=(255, 240, 200), K=(210, 164, 96), m=(252, 232, 184), M=(236, 204, 120))),
    'meat_ragu': jar('rrrrrr rarrrarr rrrarrrr raarrGra rrrrarrr rarrrrar rrGarrrr rarrrarr', r=(196, 56, 36), a=(120, 54, 40)),
    'adobo_chicken': ("""
......nnnn
....nnMMnnn
...nMnnnnnnn.nn
...nnnRnnnTnnMnn
.nnn.nnnnnTnnnnn
nMMnnn.nnnnnRnn
nMnnnnnnnnnnnnn
nnnRnnnMMnn.TT
.nnnnnMnnnnnn
..TTnnnnRnnTn
.....nnnnTTn
......nnnnn""", dict(n=(200, 82, 40), M=(246, 148, 88), T=(142, 48, 28), R=(110, 32, 26))),
    'fried_fish': ("""
.........nnnn
......nnnMnnnn
....nnMnnnnTnnn
..nnMnnnTnnnnnn
.nMnnnnnnnnMnnn
nMnnTnnMnnnnTn
nnnnnnnnnTnnn
nnTnnMnnnnn.yy
.nnnnnnnnn.yFFy
..nnTnnn...yFy
...nnnn.....y""", dict(n=(232, 172, 74), M=(255, 224, 144), T=(182, 114, 38), y=(250, 220, 62), F=(255, 248, 190))),
    'ground_beef_cooked': bowl('aMaaaTaaa', 'aaTaPaaMaaTa', 'aPaaaTaaMa', 'aaMaaaP', ('....W...W', '.....aaa', '...aaMaTaa', '..haPaaaaMahh'), a=(134, 72, 44), M=(194, 126, 82), T=(88, 44, 32), P=(240, 214, 230)),
    'dumpling_wrapper': ("""
.....cccccc
...ccCCCcccccc
..cCCccccccccKc
..cCcccccccccKc
..ccccccccccKKc
.ccKKKKKKKKKKcc
ccCCccccccccccc
cCcccccccccccKc
.cccccccccccKKc
..ccKKKKKKKKcc
....cccccccc""", dict(c=(246, 232, 200), C=(255, 252, 238), K=(206, 178, 132))),
    'potato_hash': bowl('tTttYttTt', 'tYttTtttYttG', 'ttTttYttTt', 'tGttTtt', ('...ttt.tt', '..tYtttYttt', '.ttTttGttTtt', '..httYtttTthh'), t=(240, 188, 80), T=(186, 116, 40), Y=(255, 230, 144)),
    # -------------------------------------------------------------- alimentos
    'oatmeal': bowl('nMnnNnnnn', 'nnnRnnNNnMnn', 'nMnnnoOnnn', 'nnRnnnM', n=(232, 208, 164), M=(252, 238, 210), N=(150, 88, 48), R=(140, 44, 60), o=(238, 148, 48), O=(255, 204, 120)),
    'breakfast_sandwich': ("""
...bbbbbbbbb
..bccCCccccccb
..bcccccccccKb
...bbbbbbbbbbb
.GGHGGHGGHGGG
.FFFFOOYFFFFFF
..FFFOOOFFFF
.RSRRRSRRRSRR
.eeeeeeeeeeee
..bbbbbbbbbbb
..bcccccccccKb
..bccccccccKKb
...bbbbbbbbbb""", dict(O=(252, 176, 40), Y=(255, 230, 130), e=(250, 206, 84), R=(178, 58, 46), S=(250, 190, 150))),
    'seafood_broth': bowl('nnMnnnGnn', 'nMMMnnnSSnnG', 'nnMnnNnSnn', 'nGnnNNn', ('....W...W', '.....SSS', '....SSnSS', '...hhhSnhhhhh'), n=(238, 178, 108), M=(248, 236, 220), S=(240, 110, 78), G=(60, 120, 70), N=(40, 84, 62)),
    'ribs': plate('..F..F..F..F', '..F..F..F..F', '.aFaaFaaFaaFa', 'aMMaaMMaaMMaaa', 'aMaaaMaaaMaaaa', 'aaTaaaTaaaTaaa', 'aaaTaaaTaaaTaa', '.aaaaaaaaaaaaT', '..TTaTTaTTaTT', a=(158, 60, 34), M=(224, 122, 68), T=(100, 34, 26), F=(250, 240, 218)),
    'burger': ("""
....nnnnnn
..nnMFnnFnnn
.nMMnnFnnnFnn
nnMnFnnnFnnnnn
nnnnnnnnnnnnTn
GHGGHHGGHGGHHG
eeeeeeeeeeeeee
aaaMaaaaMaaaaa
aaaaaaXaaaaXaa
.FFFfFFFFfFFF
nnnnnnnnnnnnnn
nnnnnnnnnnnTTn
.nnTTTTTTTTnn""", dict(n=(220, 142, 62), M=(250, 196, 120), T=(176, 98, 40), e=(252, 196, 62), a=(124, 66, 42), X=(70, 36, 28), f=(255, 246, 220))),
    'pizza': ("""
bbbbbbbbbbbbb
bMMbbbbMMbbbbb
bbbbbbbbbbbbb
.eeRReeeeeee
.eeRReGGeeRe
..eeeeeGeeRR
..eeYeeeeee
...eeRReee
...eGRRee
....eeeee
....eeYe
.....eee
.....ee
......e""", dict(e=(252, 206, 92), Y=(255, 236, 160), R=(206, 48, 38), M=(246, 186, 104))),
    'pasta': plate('.....rrr', '....rSrGr', '...rrrrGGr', '..eeRrrrRee', '.eYeeRRReeYee', '.eeBeeYeeBeeee', 'eYeeBeeeBeeYee', e=(250, 218, 118), Y=(255, 242, 188), B=(212, 160, 66), r=(214, 58, 38)),
    'lasagna': plate('..mmFmmmmmFmm', '.mmmmTmmmFmmmm', '.eeeeeeeeeeeee', '.rrRrrrRrrrRrr', '.FFFFFFFFFFFFF', '.eeeeeeeeeeeee', '.rRrrrRrrrRrrr', '.FFFFFFFFFFFFF', '.eeeeeeeeeeeee',
                     m=(250, 204, 96), T=(196, 122, 48), F=(255, 246, 214), e=(244, 206, 108), r=(200, 56, 36)),
    'chicken_taco': taco('......H.HS', '....HlSlOlHl', '...SlHlSlHlOS', '..OlOllllSlHl', l=(224, 142, 84), O=(244, 236, 246), S=(214, 58, 40)),
    'fish_taco': taco('.....llll', '....lMlllT.PF', '..FPllMllTlPlP', '..PlFPllllFlPl', l=(238, 176, 78), M=(255, 230, 150), T=(182, 114, 38), P=(150, 200, 110), S=(255, 248, 220), H=(150, 200, 110)),
    'burrito': ("""
.........cccc
.......cccCccc
......cKcccccc
.....ccccKcccGr
....cCccccccaGr
...cCcccKccfaar
..ssscccccfaar
..sWsscccfaGr
.ssWWssccaar
.sssWWsscrr
sssssWWsss
.sssssWWs
..sssssss
....sss""", dict(c=(248, 230, 196), C=(255, 250, 232), K=(210, 166, 110), a=(130, 70, 44), f=(252, 250, 240))),
    'tamales': ("""
........nnn
......nnMnnn
.....nMnnnnnn
....nMnnnnNnn
...nnnnnnNnn
..tttKKKKKK
.ttYtttNnn.nnn
.tYttttnnnnMnnn
.tttttnnnnMnnnn
..ttt..KKKKKKK
......tttnNnn
.....tYttnnn
.....ttttnn
......ttt""", dict(t=(250, 210, 104), n=(206, 204, 124), M=(240, 236, 180), N=(160, 156, 82), K=(188, 58, 44))),
    'enchiladas': plate('...F.FF..F', '..rrFrrrrFrr', '.rSrrrFrrrrrr', '.trrrtrrrrtrrr', 'tYtttYtttttYtt', 'ttBttttBttttBt', '.tttttttttttt', r=(178, 44, 30), S=(232, 104, 70), F=(255, 250, 236)),
    'pozole': bowl('nnFFnnRnn', 'nFWFnMMnnFFn', 'nFFnMMnFWn', 'nGnnnFn', ('.....PPP', '....PRPPP', '...PPPPRP', '...hPPhhhhhhh'), n=(190, 62, 40), F=(252, 240, 206), M=(176, 104, 78), R=(230, 90, 70), P=(186, 222, 130)),
    'guacamole': bowl('gHggRgggP', 'ggPggHgggRgg', 'gRgggPggHg', 'gggHggg', ('.........tt', '....ggg.tYt', '..ggHggRtYtt', '..hggPggttthh'), g=(134, 178, 66), H=(196, 224, 118), P=(246, 236, 246)),
    'mexican_rice': bowl('nMnGnnMnn', 'nnMnnOnnGnMn', 'nGnnMnnnOn', 'nnMnnGn', ('....W...W', '.....nnn', '...nnMnGnn', '..hnOnnnMnnhh'), n=(226, 104, 46), M=(252, 168, 100), O=(252, 196, 60)),
    'sushi': plate('..............kk', '............kkk', '..NNNN...kkkNNN', '.NffffNkkkNffffN'[:15], 'NffnnffNNffnGff', 'NfnMMnfNNfnnnGf', 'NffnnffNNffnnff', '.NffffN..NffffN', '..NNNN....NNNN',
                   N=(34, 66, 52), n=(244, 112, 72), M=(255, 200, 166), **RICE),
    'ramen': bowl('eYenFFFnN', 'eeYnFOOFnaaN', 'nYennFFnaTa', 'neYennn', ('.........kk', '........kk', '...NNe.kk.e', '..hNNYekkehhh'), n=(196, 118, 52), e=(250, 222, 132), Y=(255, 244, 196), O=(252, 170, 40), a=(214, 124, 96), T=(250, 206, 180), N=(36, 70, 54)),
    'fried_rice': bowl('fGffOffef', 'feffGffffOff', 'fOffeffGff', 'ffGfffe', ('.....W...W', '....ffef', '..ffGfffOff', '..hfffeffGfhh'), f=(240, 206, 142), K=(200, 156, 90), O=(240, 124, 40), e=(255, 222, 80)),
    'dumplings': plate('.....cc', '....cKcc...cc', '...cCcKcc.cKcc', '..cCcccKcccKccc', '..ccccccccCcKcc', '.cc.cccccccccc', 'cKKc.TTcTTccTT', 'cCcKcccTcccc', 'ccccKcc.cccccc', c=(248, 226, 178), C=(255, 250, 226), K=(206, 162, 100), T=(214, 146, 72)),
    'stir_fried_noodles': bowl('eYeGeeOee', 'eaaeeYeGeeYe', 'eOeeaaeeRe', 'eeYeeGe', ('.........kk', '....eee.kk', '..eYeGekkee', '..heeaekkeehh'), e=(222, 156, 72), Y=(250, 206, 122), a=(236, 178, 128), O=(244, 130, 40)),
    'tempura': plate('......nn', '..nn.nMnn..GG', '.nMnnnnnTn.gg', '.nnTnnTnnnngTn', '..nnnnnMnnnnnn', '.pnTnnnnnTnMnn', 'nMnnpnnTnnnnn', '.nnnnnnnnpnnn', n=(248, 206, 116), M=(255, 240, 186), T=(208, 146, 56), p=(130, 74, 142)),
    'rice_balls': ("""
.....fff
....ffFff
...ffFffff
...fFfffKf
..ffffffKff.fff
..ffNNNNffffFff
.fffNNNNfffFfff
.ffKNNNNfffffKff
.fffNNNNffNNNNff
..fffffffKNNNNKf
.........fNNNNff
..........fffff""", dict(N=(34, 66, 52), **RICE)),
    'curry': bowl('fffKfnnOn', 'fKffffnnntnn', 'fffKfnanOn', 'ffffnnn', ('....W...W', '...fff', '..ffKfff.G', '..hffffnnOnhh'), n=(212, 142, 34), O=(244, 116, 36), t=(250, 220, 130), a=(232, 170, 116), **RICE),
    'tart': plate('....rr...oo', '...rYrruuoOo', '..rrrruuuuooo', '.jjrrjjuujoojj', 'njFjjjjjjjjjjn', 'nnnnnnnnnnnnnnn', '.nMnTnMnTnMnTn', '..nnnnnnnnnnn', n=(216, 150, 74), M=(250, 204, 132), T=(172, 104, 46), j=(252, 222, 120), o=(246, 150, 40), O=(255, 208, 120), u=(104, 60, 140)),
    'ice_cream': bowl('fFfppPpdd', 'ffffppppdddd', 'fffpppddMd', 'ffppddd', ('....fff', '..ffFfffpp.n', '..fFffppPpnn', '..ffffpppddhh'), f=(255, 246, 214), p=(250, 166, 186), P=(255, 220, 228), d=(118, 66, 42), M=(172, 108, 70), n=(222, 160, 84)),
    'pudding': plate('....DDDDDD', '..DDSDDDDDDD', '..DSDDDDDDDD', '.jjDjjDDjjDjj', '.jFjjjjDjjjjj', '.jFjjjjjjjjTj', 'jjjjjjjjjjjTjj', 'DjjjjjjjjjTTjD', D=(164, 74, 26), S=(236, 150, 70), j=(252, 216, 110), F=(255, 246, 190), T=(222, 170, 64)),
    'coffee': cup('NNMMNNN', 'NNMNNMNNN', 'NNNMMNN', N=(70, 38, 28), M=(176, 116, 70)),
    'tea': cup('nMnnnnn', 'nMMnnGnnn', 'nnnnGnn', 'GGuGGuGG', n=(206, 122, 44), M=(246, 186, 104), G=(110, 160, 66)),
    'spark_tonic': bottle('YYYYYY YYXXYY YXXYYY YYYYYY', n=(250, 104, 40), Y=(255, 222, 70)),
    'moon_infusion': cup('nWnnFnn', 'nnnFMFnWn', 'nnWnFnn', 'nnunnunn', ('....F...F', '.....F', '....F...F'), n=(74, 86, 176), M=(255, 255, 255), F=(178, 206, 255)),
    'explorer_ration': ("""
......KK
.....KKKK
..KK..KK..KK
...KKKKKKKK
.gggggKKggggg
.gHgggKKgggGg
ggggggKKggggGg
gHggKKKKKKggGg
KKKKKKRRKKKKKK
KKKKKKRRKKKKKK
ggggKKKKKKggGg
gHggggKKggggGg
.gggggKKgggGg
..ggggKKgggg""", dict(g=(112, 138, 78), H=(166, 188, 120), G=(74, 98, 54), K=(222, 190, 130))),
    'miner_ration': ("""
.....sssss
....sW...Ws
....s.....s
.sssssssssssss
sWWWWWWWWWWWZZs
ssssssssssssss
sOOsssssssOOZs
sOYsssYYssYOZs
ssssssYYsssssZs
sWsssssssssssZs
sWssssssssssZZs
sssZZZZZZZZZZs
.ssssssssssss""", dict(s=(116, 128, 146), W=(178, 190, 206), Z=(78, 86, 104), O=(222, 124, 60))),
    'warrior_meal': plate('.........FFFF', '...aaaaaFFOYFF', '..aMXaaaFFOOFF', '.aMaaXaaaFFFFt', '.aXaaaXaaattYtt', '.aaXaaaXatYtTtt', '..aaaaaaarttttT', '...TTTTTrrrT', a=(150, 74, 46), M=(214, 132, 90), X=(74, 36, 30), O=(252, 176, 40), t=(242, 192, 84), r=(230, 84, 30)),
    'revitalizing_soup': bowl('nnTTnnGnn', 'nGnTYTnnnGGn', 'nGGnnnTTnn', 'nnnGnnn', ('.....S.S', '....SSSSS', '.....SSS', '...hhhShhhhhh'), n=(246, 206, 88), T=(244, 150, 34), G=(70, 146, 60), S=(240, 92, 104)),
    'focus_infusion': cup('nnFFFnn', 'nFFMFFnnn', 'nnFFFnn', 'YYuYYuYY', n=(176, 146, 60), F=(150, 170, 250), M=(255, 236, 150), Y=(236, 178, 50)),
    'endurance_meal': bowl('fKffsssgH', 'ffFFssZsgHgg', 'fFOFsssggg', 'fFFffKf', ('.......s', '...fffsMss', '..ffKfsssZgg', '..hfffsZssghh'), s=(136, 166, 186), M=(210, 230, 240), Z=(76, 84, 104), g=(162, 196, 82), H=(220, 236, 150), O=(252, 176, 40), **RICE),
    'arcane_meal': plate('......F', '.....FWF..n', '..F...F..nnn', '....ppppnpp', '..ppuYppppYppp', '.pYpppuWppppupp', 'nnnnnnnnnnnnnnn', '.nMnTnMnTnMnTn', '..nnnnnnnnnnn', n=(216, 150, 74), M=(250, 204, 132), T=(172, 104, 46), p=(118, 82, 206), u=(180, 150, 250), F=(206, 226, 255), Y=(255, 212, 90)),
})


def platter(*food, **colors):
    """Bandeja dorada de banquete, con lo que lleva encima (16 letras de ancho)."""
    return '\n'.join([*food, 'mmmmmmmmmmmmmmmm', '.mMMMMMMMMMMMTm.', '...mmTTTTTTmm...']), {'m': (232, 178, 70), 'M': (255, 230, 146), 'T': (176, 116, 40), **colors}


ICONS.update({
    'tray_large': ('\n'.join(['....mmmmmmmm....', '..mmMMMMMMMMmm..', '.mMMttttttttTTm.', 'mmMttttttttttTmm', 'm.mtttYtttttttm.m'[:16], 'mmMttYttttttttmm', '.mTttttttttttTm.',
                              '..mmTTTTTTTTmm..', '....mmmmmmmm....']), {'m': (214, 156, 56), 'M': (255, 232, 150), 'T': (176, 116, 40), 't': (240, 196, 92), 'Y': (255, 246, 196)}),
    'spoiled_food': ('\n'.join(['....G.....G.....', '...G...G...G....', '....G...G...G...', '................', '.....eegge......', '...eeegHgeee....', '..eeXeeggeeeee..', '..eggeeeeeXeee..',
                                '.eegHgeeeeeegge.', '.eeggeeXeeegHgee', '.eeeeeeeeeeeggee', '..kkkkkkkkkkkkk.', '...kkkkkkkkkkk..']), {'e': (134, 112, 74), 'g': (120, 150, 74), 'H': (176, 200, 110), 'G': (120, 150, 74), 'X': (74, 58, 44)}),
    'golden_cider': glass('YnnnnY nnYnnn nYnnnn nnnnYn nnYnnn nnnnnn nYnnnn', ('.........E', '.WWWW...EE', '.WFWWWWEE'), n=(240, 170, 44), Y=(255, 226, 120)),
    'garden_salad': bowl('gHrrgHggg', 'gHgrFgHgnngg', 'ggHggnNngg', 'gHggrrg', ('....gg..gg', '..ggHgrrgHg', '.gHggrFrggHg', '.hhgHgrrgghhh'), n=(196, 226, 150), N=(240, 250, 214)),
    'meat_feast': platter('....bbbbb.......', '...bMCbbbbb..ff.', '..bMCbbbbbbbffF.', '..bCbbbbbbbBbf..', '.bbbbbbbbbBBb...', '.bbbbbbbbbBblll.', 'gbbBbbbBBBblSlll',
                          'ggbbBBBbbblSlXll', 'gHgbbbbbgglllXlg'),
    'veggie_feast': platter('......gg........', '....ggHgg.......', '...gHgggHgg.....', '..ggGrrgggHg.ooo', '..gHrSrrgGgooOoo', '.ggGrrrgHgoOoooT', '.gHggGggggoooTT.', 'rrgHgggGgHgooggr', 'rSrgGgHggGggrSrr'),
    'seafood_feast': platter('..ooo...........', '.oOoooo.....sss.', '.oX.oOoo..ssLsss', 'oo...oOo.sLssssX', '.....ooosLsssVss', '...ooooosssVsss.', 'YYyyoossssVssyyY', 'yYYyssssssyyYYyy', 'fFfgyyssyyygfFff',
                             s=(126, 156, 182), y=(250, 220, 76), Y=(255, 244, 170)),
    'festive_feast': platter('...R...R...R....', '..YY..YY..YY....', '...F...F...F....', '..fffffffffff...', '.fpFfffpFffpff..', '.pppppppppppppkk', '.ccCccccCcccckKk', '.rrrrrrrrrrrrKkk', '.ccccCccccccckKk',
                             p=(244, 142, 170), Y=(255, 214, 80)),
    'adventurer_feast': platter('.........tttt...', '........tYttttt.', '..W..W.ttYttTtt.', '.W..W..tttttttt.', '.nnGnnn.bbbbbbb.', 'hnnnOnnhbMbMbMbb', 'hhnnnnhhbbbbbbbb', 'hEhhhhhhbBBBBBb.', '.hhhhhh.rrSrrgg.', n=(150, 80, 42)),
    'legendary_feast': platter('.......YY.......', '......YWWY......', '..YYYYYWWYYYYY..', '...YyWWWWWWyY...', '....YyWWWWyY....', '..p.YyWyyWyYbb..', '.pup.YY..YYbMCb.', 'ppuppp.rrbbCbbbb', 'pupppurrSrbbbbBb',
                               y=(250, 190, 56), Y=(255, 222, 96), p=(118, 82, 206), u=(190, 160, 252)),
    'expedition_feast': platter('.....sss........', '....s...s.......', '....sssss.......', '....sYYYs..nnnn.', '....sYWYs.nNnnnn', '..ssssYYs.nnnXnn', '.sLsssssstttttnn', '.ssVssssstTttTnn', '.sssssss.nnnnnnn',
                                n=(112, 138, 78), N=(168, 194, 120), Y=(255, 214, 90), t=(218, 184, 122)),
})

LAMINA = ['flour', 'salt', 'starter', 'bread_dough', 'loaf', 'corn_tortilla', 'red_salsa', 'beef_taco', 'tomato', 'tomato_soup',
          'knife_iron', 'jar']


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def grid(icon_id):
    """Las filas del icono centradas en 16 x 16, y su paleta."""
    icon = ICONS[icon_id]
    text, colors = icon if isinstance(icon, tuple) else (icon, {})
    rows = [r.rstrip('. ') for r in text.split('\n')]
    while rows and not rows[0]:
        rows.pop(0)
    while rows and not rows[-1]:
        rows.pop()
    left = min(len(r) - len(r.lstrip('.')) for r in rows if r)
    rows = [r[left:] for r in rows]
    width, height = max(map(len, rows)), len(rows)
    assert width <= 16 and height <= 16, (icon_id, width, height)
    x, y = (16 - width) // 2, (17 - height) // 2
    rows = [''] * y + ['.' * x + r for r in rows]
    return [f'{r:.<16}' for r in rows] + ['.' * 16] * (16 - len(rows)), {**P, **colors}


def draw(icon_id):
    """El icono en 16 x 16, con contorno, luz y sombra."""
    rows, palette = grid(icon_id)

    def at(x, y):
        return rows[y][x] if 0 <= x < 16 and 0 <= y < 16 else '.'

    def border(x, y):
        """Pega con lo transparente, sin contar las diagonales."""
        return at(x, y) != '.' and '.' in (at(x - 1, y), at(x + 1, y), at(x, y - 1), at(x, y + 1))

    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            c = at(x, y)
            if c == '.':
                continue
            color = palette[c]
            if c.islower():
                if border(x, y):
                    color = mix(color, INK, 0.62)
                elif border(x, y - 1) or border(x - 1, y):
                    color = mix(color, (255, 255, 255), 0.3)
                elif border(x, y + 1) or border(x + 1, y):
                    color = mix(color, INK, 0.22)
            im.putpixel((x, y), (*vivid(color), 255))
    return sticker(im, rows)


def vivid(color):
    gray = sum(color) / 3
    return tuple(max(0, min(255, round((v - gray) * 1.18 + gray + 10))) for v in color)


def sticker(im, rows):
    """Borde claro por fuera, como una pegatina. Ni el hueco de un tarro ni el vapor (W suelta) lo llevan."""
    outside, todo = set(), [(x, y) for x in range(-1, 17) for y in (-1, 16)]
    while todo:
        x, y = todo.pop()
        if (x, y) in outside or not (-1 <= x <= 16 and -1 <= y <= 16):
            continue
        if 0 <= x < 16 and 0 <= y < 16 and rows[y][x] not in '.W':
            continue
        outside.add((x, y))
        todo += [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]
    for x, y in outside:
        if 0 <= x < 16 and 0 <= y < 16 and rows[y][x] == '.' and any(
                0 <= i < 16 and 0 <= j < 16 and rows[j][i] not in '.W'
                for i, j in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1))):
            im.putpixel((x, y), (255, 252, 240, 255))
    return im


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8', newline='\n')


def apron():
    """El delantal puesto: solo la caja del cuerpo de la textura de armadura (64 x 32), con peto, faldón, bolsillo y tiras."""
    im = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    cloth, shade, red, dark = (248, 242, 230, 255), (222, 212, 194, 255), (204, 62, 54, 255), (150, 40, 38, 255)
    d.rectangle([21, 22, 26, 25], fill=cloth)  # delante: peto con sus tirantes
    d.line([(21, 20), (21, 21)], fill=red); d.line([(26, 20), (26, 21)], fill=red)
    d.rectangle([20, 26, 27, 31], fill=cloth)
    d.line([(20, 26), (27, 26)], fill=red)
    d.rectangle([22, 28, 25, 30], fill=shade); d.line([(22, 28), (25, 28)], fill=red)
    d.line([(20, 31), (27, 31)], fill=shade)
    d.point([(23, 23), (24, 23), (23, 24), (24, 24)], fill=(240, 140, 60, 255))
    d.point([(21, 16), (21, 17), (21, 18), (21, 19), (26, 16), (26, 17), (26, 18), (26, 19)], fill=red)  # hombros
    for x0 in (16, 28):  # costados
        d.rectangle([x0, 26, x0 + 3, 31], fill=cloth); d.line([(x0, 26), (x0 + 3, 26)], fill=red); d.line([(x0, 31), (x0 + 3, 31)], fill=shade)
    d.line([(33, 20), (38, 25)], fill=red); d.line([(38, 20), (33, 25)], fill=red)  # espalda: tiras cruzadas y lazo
    d.line([(32, 26), (39, 26)], fill=red)
    d.rectangle([34, 25, 37, 27], fill=red); d.point([(35, 28), (34, 29), (36, 28), (37, 29)], fill=dark)
    d.rectangle([32, 27, 32, 31], fill=cloth); d.rectangle([39, 27, 39, 31], fill=cloth)
    return im


def main():
    worn = OUT / 'textures' / 'entity' / 'equipment' / 'humanoid' / 'apron.png'
    worn.parent.mkdir(parents=True, exist_ok=True)
    apron().save(worn)
    write_json(OUT / 'equipment' / 'apron.json', {'layers': {'humanoid': [{'texture': f'{NS}:apron'}]}})
    for icon_id in ICONS:
        tex = OUT / 'textures' / 'item' / f'{icon_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        draw(icon_id).save(tex)
        write_json(OUT / 'models' / f'{icon_id}.json',
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{icon_id}'}})
        write_json(OUT / 'items' / f'{icon_id}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:{icon_id}'}})
    print(f'{len(ICONS)} iconos en {OUT}')


def lamina(scale=6):
    """Los iconos de muestra sobre fondo claro y oscuro, a tamaño real y ampliados."""
    cell = 16 * scale + 12
    sheet = Image.new('RGBA', (6 * cell, 4 * cell + 60), (139, 139, 139, 255))
    ImageDraw.Draw(sheet).rectangle([0, 2 * cell, sheet.width, 4 * cell], fill=(44, 32, 34))
    for n, icon_id in enumerate(LAMINA):
        im = draw(icon_id)
        for half in (0, 1):
            sheet.alpha_composite(im.resize((16 * scale,) * 2, Image.NEAREST), ((n % 6) * cell + 6, (n // 6 + half * 2) * cell + 6))
        sheet.alpha_composite(im.resize((32, 32), Image.NEAREST), (10 + n * 50, 4 * cell + 14))
    return sheet


def todos(scale=5, columns=16):
    """Todos los iconos con su id, sobre el color de casilla de los menús."""
    cell, ids = 16 * scale + 10, list(ICONS)
    sheet = Image.new('RGBA', (columns * cell, (len(ids) + columns - 1) // columns * (cell + 12)), (222, 194, 148, 255))
    d = ImageDraw.Draw(sheet)
    for n, icon_id in enumerate(ids):
        x, y = n % columns * cell + 5, n // columns * (cell + 12) + 5
        sheet.alpha_composite(draw(icon_id).resize((16 * scale,) * 2, Image.NEAREST), (x, y))
        d.text((x, y + 16 * scale), icon_id[:15], fill=(60, 40, 30))
    return sheet


if __name__ == '__main__':
    if '--lamina' in sys.argv:
        ART.mkdir(parents=True, exist_ok=True)
        todos().save(ART / 'iconos.png')
    else:
        main()
