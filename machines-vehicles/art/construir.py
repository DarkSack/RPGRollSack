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

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR
MENUS = {
    'panel': ('forja', 3, [], {}, [10, 12, 13, 15, 16]),
    'cargo': ('forja', 6, list(range(45)), {45: 'volver'}, [49]),
    'modules': ('forja', 3, [11, 13, 15], {18: 'volver'}, [22]),
}


def digger(m, d, x, y, drill=None, wheels=None, crate=None):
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
    digger(m, d, 58, 18, RED, CYAN, (109, 74, 158))
    for slot, color, x in ((11, RED, 62), (13, CYAN, 88), (15, (109, 74, 158), 112)):
        cx, cy = m.center(slot)
        d.line([(x, 34), (x, 36), (cx, 36), (cx, cy - 9)], fill=color, width=1)
        sx, sy = m.slot_xy(slot)
        d.rectangle([sx - 1, sy - 1, sx + 18, sy + 18], outline=color)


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
    sheet.save(preview / 'menus.png')
    inv = OUT / 'textures' / 'item' / 'menus' / 'invisible.png'
    inv.parent.mkdir(parents=True, exist_ok=True)
    Image.new('RGBA', (16, 16), (0, 0, 0, 0)).save(inv)
    write_json(OUT / 'models' / 'menus' / 'invisible.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/menus/invisible'}})
    write_json(OUT / 'items' / 'menus' / 'invisible.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:menus/invisible'}})


if __name__ == '__main__':
    args = sys.argv[1:]
    skill = Path(args[0] if args else Path.home() / '.claude' / 'skills' / 'minecraft-models' / 'scripts')
    maquinas = Path(args[1] if len(args) > 1 else 'E:/Dev/sackito-network/infra/maquinas')
    preview = Path(args[2] if len(args) > 2 else HERE.parents[1] / 'docs' / 'vehicles' / 'arte')
    preview.mkdir(parents=True, exist_ok=True)
    models(skill, preview)
    menus(maquinas, preview)
