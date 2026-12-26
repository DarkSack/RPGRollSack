"""Genera resourcepack/ de RPGRoll-Vehicles: los modelos (modelos.py, con la skill minecraft-models) y los fondos de los tres menús.

Desde la raíz del repo:

    python -I machines-vehicles/art/construir.py [minecraft-models/scripts] [sackito-network/infra/maquinas] [carpeta de vistas previas]

Los fondos usan el generador y la familia «forja» de Sackito, como los de RPGRoll-Utilities (utilities/art/fase3/fondos.py). Las casillas
son las de PanelMenu, CargoMenu y ModulesMenu: si cambias una aquí, cámbiala también allí.
"""
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
NS = 'rpgroll_vehicles'
OUT = HERE.parent / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS
YELLOW, CYAN, BLACK, RED = (216, 148, 26), (18, 200, 232), (24, 24, 27), (255, 106, 24)
VIOLET, GREEN = (109, 74, 158), (90, 220, 120)

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR
MENUS = {
    'panel': ('forja', 3, [], {}, [10, 12, 13, 15, 16]),
    'cargo': ('forja', 6, list(range(45)), {45: 'volver'}, [49]),
    'modules': ('forja', 3, [10, 12, 14, 16], {18: 'volver'}, [22]),
}


def digger(m, d, x, y, drill=None, wheels=None, crate=None, nitro=None):
    """La Ligera de perfil, de 60×15, mirando a la izquierda. Los colores marcan cada módulo."""
    paint, dark, light = YELLOW, m.mix(YELLOW, m.INK, 0.45), m.mix(YELLOW, (255, 255, 255), 0.5)
    d.polygon([(x, y + 8), (x + 12, y + 4), (x + 12, y + 12)], fill=drill or (185, 195, 206), outline=m.OUT)
    for i in (4, 8):
        d.line([(x + i, y + 7 - i // 4), (x + i + 1, y + 9 + i // 4)], fill=(119, 129, 141))
    d.rectangle([x + 13, y + 3, x + 24, y + 11], fill=paint, outline=m.OUT)
    d.rectangle([x + 25, y - 1, x + 38, y + 11], fill=dark, outline=m.OUT)
    d.rectangle([x + 27, y + 1, x + 36, y + 6], fill=(47, 125, 156))
    d.rectangle([x + 24, y - 3, x + 39, y - 1], fill=paint, outline=m.OUT)
    d.rectangle([x + 39, y + 4, x + 46, y + 11], fill=paint, outline=m.OUT)
    d.line([(x + 14, y + 4), (x + 23, y + 4)], fill=light)
    d.rectangle([x + 47, y + 3, x + 59, y + 11], fill=crate or dark, outline=m.OUT)
    if nitro:
        d.rectangle([x + 40, y, x + 47, y + 3], fill=nitro, outline=m.OUT)
    for cx in (x + 20, x + 40):
        d.ellipse([cx - 4, y + 8, cx + 4, y + 16], fill=BLACK, outline=wheels or m.OUT)
        d.ellipse([cx - 1, y + 11, cx + 1, y + 13], fill=wheels or paint)


def strip(m, im):
    """La fila de arriba lisa y con franjas de aviso, para dibujar encima."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([4, 17, m.W - 5, 34], fill=(38, 41, 46), outline=m.OUT)
    for x0, x1 in ((6, 40), (m.W - 41, m.W - 7)):
        for x in range(x0, x1, 8):
            d.polygon([(x, 33), (x + 4, 33), (x + 7, 30), (x + 3, 30)], fill=YELLOW)
    d.rectangle([5, 5, 6, 14], fill=YELLOW)
    return d


def panel(m, im):
    digger(m, strip(m, im), 58, 18)


def cargo(m, im):
    from PIL import ImageDraw
    ImageDraw.Draw(im).rectangle([5, 5, 6, 14], fill=YELLOW)


def modules(m, im):
    """Cada módulo con su color, unido por un cable a su ranura."""
    d = strip(m, im)
    digger(m, d, 58, 18, RED, CYAN, VIOLET, GREEN)
    # x, y: de qué pieza sale el cable; el del nitro pasa por detrás de la rueda
    for slot, color, x, y in ((10, RED, 62, 31), (12, CYAN, 78, 35), (14, GREEN, 104, 30), (16, VIOLET, 117, 30)):
        sx, sy = m.slot_xy(slot)
        d.rectangle([sx - 1, sy - 1, sx + 18, sy + 18], outline=color)
        to = min(max(x, sx + 2), sx + 15)
        d.line([(x, y), (x, 33), (to, 33), (to, sy - 1)], fill=color)


def icons():
    """Los botones y las casillas de los menús, de 16×16. Los que cambian de estado van en dos dibujos."""
    from PIL import Image, ImageDraw
    ink, white, steel, dim = (17, 17, 19), (245, 245, 245), (185, 195, 206), (92, 99, 108)
    green, off = (90, 220, 120), (128, 134, 142)
    out = {}

    def new(name):
        out[name] = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        return ImageDraw.Draw(out[name])

    d = new('energy')  # rayo
    d.polygon([(9, 0), (3, 9), (7, 9), (6, 15), (13, 6), (9, 6), (11, 0)], fill=(255, 217, 92), outline=ink)
    d = new('cargo')  # cajón con mineral
    for x, c in ((3, steel), (6, CYAN), (10, RED)):
        d.rectangle([x, 3, x + 3, 6], fill=c, outline=ink)
    d.rectangle([1, 6, 14, 14], fill=YELLOW, outline=ink)
    d.line([(2, 7), (13, 7)], fill=(255, 217, 92))
    for x in (5, 10):
        d.line([(x, 7), (x, 13)], fill=(122, 82, 14))
    d = new('modules')  # engranaje
    for x0, y0, x1, y1 in ((6, 0, 9, 15), (0, 6, 15, 9), (2, 2, 13, 13)):
        d.rectangle([x0, y0, x1, y1], fill=steel, outline=ink)
    d.rectangle([3, 3, 12, 12], fill=steel)
    d.rectangle([6, 1, 9, 14], fill=steel)
    d.rectangle([1, 6, 14, 9], fill=steel)
    d.rectangle([5, 5, 10, 10], fill=ink)
    d.rectangle([6, 6, 9, 9], fill=YELLOW)
    d = new('look_on')  # ojo
    d.polygon([(0, 8), (5, 3), (10, 3), (15, 8), (10, 13), (5, 13)], fill=white, outline=ink)
    d.rectangle([5, 5, 10, 11], fill=CYAN, outline=ink)
    d.rectangle([7, 7, 8, 9], fill=ink)
    d = new('look_off')  # las dos teclas
    for x, bits in ((0, ('010', '101', '111', '101', '101')), (8, ('110', '101', '101', '101', '110'))):
        d.rectangle([x, 3, x + 7, 12], fill=(68, 73, 80), outline=ink)
        d.line([(x + 1, 4), (x + 6, 4)], fill=(150, 156, 165))
        for r, row in enumerate(bits):
            for c, bit in enumerate(row):
                if bit == '1':
                    d.point((x + 2 + c, 6 + r), fill=white)
    for name, light, tip in (('drill_on', green, steel), ('drill_off', off, dim)):  # el taladro y su piloto
        d = new(name)
        d.rectangle([0, 4, 3, 13], fill=YELLOW if light is green else off, outline=ink)
        d.polygon([(3, 3), (15, 8), (15, 9), (3, 14)], fill=tip, outline=ink)
        for x, h in ((6, 3), (9, 2), (12, 1)):
            d.line([(x, 8 - h), (x + 1, 9 + h)], fill=ink)
        d.rectangle([11, 0, 15, 4], fill=light, outline=ink)
    d = new('help')
    for c, o in ((ink, 1), (white, 0)):
        for x, y in ((5, 3), (6, 2), (7, 2), (8, 2), (9, 2), (10, 3), (10, 4), (10, 5), (9, 6), (8, 7), (7, 8), (7, 9), (7, 12)):
            d.rectangle([x + o, y + o, x + 1 + o, y + 1 + o], fill=c)
    d = new('closed')  # reja
    d.rectangle([0, 0, 15, 15], fill=(34, 37, 42))
    for i in range(-15, 16, 5):
        d.line([(i, 15), (i + 15, 0)], fill=(58, 62, 69))
    d = new('empty_front')
    d.polygon([(2, 3), (14, 8), (2, 13)], outline=dim)
    d = new('empty_motion')
    d.ellipse([2, 2, 13, 13], outline=dim)
    d.ellipse([6, 6, 9, 9], outline=dim)
    d = new('empty_boost')  # botella
    d.rectangle([5, 4, 10, 14], outline=dim)
    d.rectangle([7, 1, 8, 4], outline=dim)
    d = new('empty_storage')
    d.rectangle([2, 4, 13, 13], outline=dim)
    d.line([(2, 7), (13, 7)], fill=dim)
    return out


def write_item(name, image):
    """Un ítem plano del menú; la textura va bajo textures/item/, que es lo que pasa por el atlas."""
    tex = OUT / 'textures' / 'item' / 'menus' / f'{name}.png'
    tex.parent.mkdir(parents=True, exist_ok=True)
    image.save(tex)
    write_json(OUT / 'models' / 'menus' / f'{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/menus/{name}'}})
    write_json(OUT / 'items' / 'menus' / f'{name}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:menus/{name}'}})


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2), encoding='utf-8')


def models(skill, preview):
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run([sys.executable, str(skill / 'build.py'), str(HERE / 'modelos.py'), '--out', tmp, '--targets', 'vanilla', '--formats', '84-97'], check=True)
        made = next(Path(tmp).glob(f'vanilla/*/assets/{NS}'))
        for sub in ('items', 'models', 'textures'):
            shutil.copytree(made / sub, OUT / sub, dirs_exist_ok=True)
        for png in (Path(tmp) / 'preview').glob('*.png'):
            shutil.copy(png, preview / png.name)


def menus(maquinas, preview):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    mj.MENUS_JUGADOR.update(MENUS)
    sheet = Image.new('RGBA', (3 * (m.W * 2 + 12), 460), (40, 40, 44, 255))
    for n, (menu_id, finish) in enumerate({'panel': panel, 'cargo': cargo, 'modules': modules}.items()):
        im = mj.build_jugador(menu_id)
        finish(m, im)
        tex = OUT / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        write_json(OUT / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
            {'type': 'bitmap', 'file': f'{NS}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT, 'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
        ]})
        sheet.alpha_composite(im.resize((im.width * 2, im.height * 2), Image.NEAREST), (6 + n * (m.W * 2 + 12), 6))
    drawn = icons()
    # En la vista previa, cada icono en su casilla
    shown = [(0, 10, 'energy'), (0, 12, 'cargo'), (0, 13, 'modules'), (0, 15, 'look_on'), (0, 16, 'drill_on'), (1, 49, 'help'), (2, 22, 'help'),
             (2, 10, 'empty_front'), (2, 12, 'empty_motion'), (2, 14, 'empty_boost'), (2, 16, 'empty_storage')] + [(1, i, 'closed') for i in range(27, 45)]
    for n, slot, name in shown:
        x, y = m.slot_xy(slot)
        sheet.alpha_composite(drawn[name].resize((32, 32), Image.NEAREST), (6 + n * (m.W * 2 + 12) + (x + 1) * 2, 6 + (y + 1) * 2))
    sheet.save(preview / 'menus.png')
    drawn['invisible'] = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for name, image in drawn.items():
        write_item(name, image)


if __name__ == '__main__':
    args = sys.argv[1:]
    skill = Path(args[0] if args else Path.home() / '.claude' / 'skills' / 'minecraft-models' / 'scripts')
    maquinas = Path(args[1] if len(args) > 1 else 'E:/Dev/sackito-network/infra/maquinas')
    preview = Path(args[2] if len(args) > 2 else HERE.parents[1] / 'docs' / 'vehicles' / 'arte')
    preview.mkdir(parents=True, exist_ok=True)
    models(skill, preview)
    menus(maquinas, preview)
