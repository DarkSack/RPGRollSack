"""Los menús dibujados de Machines, Recipes, Pass, Emotes y Tab, dentro del jar de cada uno.

    python -X utf8 tools/menus_sackito.py <repositorio sackito-network>

El arte es propio y se dibuja con infra/maquinas/{menus,menus_jugador}.py de ese repositorio; aquí se elige qué lleva
cada módulo, se cambia el espacio de nombres (rpgroll_<módulo>) y se dibujan las escenas del horno y del generador.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(Path(sys.argv[1]) / 'infra' / 'maquinas'))
import menus as m  # noqa: E402
import menus_jugador as mj  # noqa: E402
from PIL import Image, ImageDraw  # noqa: E402

FIRE = (255, 138, 40)
SOUL = (168, 92, 236)


def bricks(d, box, base, joint):
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=base)
    for i, y in enumerate(range(y0, y1 + 1, 5)):
        d.line([(x0, y), (x1, y)], fill=joint)
        for x in range(x0 + (i % 2) * 6, x1, 12):
            d.line([(x, y), (x, min(y1, y + 4))], fill=joint)


def furnace(d, x, y, lit):
    """Un horno de 15x15 con la boca encendida o apagada."""
    m.bevel_box(d, x, y, x + 14, y + 14, (124, 124, 128), (170, 170, 174), (78, 78, 84))
    d.line([(x + 2, y + 6), (x + 12, y + 6)], fill=(78, 78, 84))
    d.rectangle([x + 3, y + 8, x + 11, y + 12], fill=(255, 206, 84) if lit else (30, 28, 32), outline=m.INK)
    if lit:
        for k in range(3):
            d.line([(x + 5 + k * 2, y + 12), (x + 5 + k * 2, y + 10 - k % 2)], fill=(232, 78, 32))


def scene_furnace(d, box):
    """La fundición: ladrillo con el resplandor del fuego, hornos encendidos, humo y lingotes."""
    x0, y0, x1, y1 = box
    bricks(d, box, (96, 58, 46), (66, 38, 32))
    for x in range(x0, x1 + 1):
        glow = max(0, 1 - min(abs(x - c) for c in (36, 88, 140)) / 30)
        for y in range(y0 + 12, y1 + 1):
            if (x + y) % 2 == 0 and glow * (y - y0) > 9:
                d.point((x, y), fill=(176, 84, 40))
    for x, lit in ((13, False), (29, True), (81, True), (133, True), (149, False)):
        furnace(d, x, y1 - 15, lit)
    for x, metal in ((52, (226, 226, 232)), (64, (250, 208, 74)), (103, (222, 130, 92)), (115, (92, 226, 222))):
        d.polygon([(x, y1 - 1), (x + 2, y1 - 6), (x + 8, y1 - 6), (x + 10, y1 - 1)], fill=metal, outline=m.INK)
        d.line([(x + 3, y1 - 5), (x + 7, y1 - 5)], fill=m.WHITE)


def cage(d, x, y, eyes):
    """La jaula de un generador, con lo que lleva dentro mirando."""
    d.rectangle([x, y, x + 15, y + 15], fill=(16, 22, 32), outline=m.INK)
    d.rectangle([x + 5, y + 5, x + 10, y + 11], fill=m.mix(eyes, m.INK, 0.6))
    d.point([(x + 6, y + 7), (x + 9, y + 7)], fill=m.WHITE)
    for k in (1, 5, 10, 14):
        d.line([(x + k, y + 1), (x + k, y + 14)], fill=(66, 92, 112))
        d.line([(x + 1, y + k), (x + 14, y + k)], fill=(66, 92, 112))
    d.rectangle([x + 5, y + 6, x + 10, y + 9], fill=m.mix(eyes, m.INK, 0.35))
    d.rectangle([x + 6, y + 7, x + 7, y + 8], fill=m.WHITE)
    d.rectangle([x + 9, y + 7, x + 10, y + 8], fill=m.WHITE)


def scene_spawner(d, box):
    """La mazmorra: piedra con musgo, jaulas con ojos dentro, antorchas y huesos."""
    x0, y0, x1, y1 = box
    bricks(d, box, (62, 66, 74), (40, 42, 50))
    for x, y in ((18, 20), (47, 27), (72, 18), (104, 25), (126, 19), (158, 28)):
        d.line([(x0 + x, y), (x0 + x + 4, y)], fill=(84, 128, 70))
        d.point((x0 + x + 2, y + 1), fill=(84, 128, 70))
    for x, eyes in ((16, (108, 176, 84)), (80, SOUL), (144, (214, 74, 64))):
        cage(d, x, y1 - 16, eyes)
    for x in (47, 125):
        d.rectangle([x, y1 - 9, x + 2, y1 - 1], fill=(134, 92, 50), outline=m.INK)
        d.rectangle([x, y1 - 13, x + 2, y1 - 9], fill=(255, 206, 84), outline=(232, 98, 40))
    for x in (60, 107):
        d.line([(x, y1 - 2), (x + 8, y1 - 2)], fill=(228, 222, 204), width=2)
        d.point([(x - 1, y1 - 4), (x - 1, y1 - 1), (x + 9, y1 - 4), (x + 9, y1 - 1)], fill=(228, 222, 204))


def machine(scene, accent, tiles, sockets, cables):
    """Un menú de tres filas con el aire de la cantera: escena arriba y los botones en la chapa."""
    image, d, _ = m.frame(3, m.PLATE)
    scene(d, m.banner_box(d))
    m.pill(d, m.PLATE, x1=m.W - 5, accent=accent)
    m.panel(d, 4, 34, m.W - 5, 70)
    for a, b in cables:
        m.cable(d, m.center(a)[0] + 12, m.center(b)[0] - 12, m.center(a)[1], accent)
    for slot in tiles:
        m.big_tile(d, *m.center(slot), accent, size=9)
    for slot in sockets:
        m.socket(d, slot, m.SLOT_IN)
    return image


AREAS = ('pescadora', 'granja', 'lenadora')
LEVELS = {f'nivel_{n}': m.tier(n, False) for n in range(1, 6)} | {f'nivel_ok_{n}': m.tier(n, True) for n in range(1, 6)}
MODULES = {
    'machines': ('Machines', {
        **{menu: m.build(menu) for menu in ('cantera', 'cantera_mejoras', 'cantera_modulos')},
        **{menu: m.build(menu) for art in AREAS for menu in (art, art + '_mejoras')},
        'horno': machine(scene_furnace, FIRE, (11, 13, 15), (), ((11, 13), (13, 15))),
        'generador': machine(scene_spawner, SOUL, (11, 13, 15), (22,), ((11, 13), (13, 15))),
    }, {
        **LEVELS, 'nivel_bloqueado': m.tier_locked(), 'interruptor_on': m.toggle(True), 'interruptor_off': m.toggle(False),
        **{f'cantera_profundidad_{n}': m.gauge(n) for n in range(9)},
        **{f'{art}_indicador_{n}': m.gauge(n, art) for art in AREAS for n in range(9)},
    }),
    'recipes': ('Recipes', {menu: mj.build_jugador(menu) for menu in
                            ('recetario_categorias', 'recetario_plugins', 'recetario_catalogo', 'recetario_receta')}, {}),
    'pass': ('Pass', {menu: mj.build_jugador(menu) for menu in ('pase', 'pase_misiones', 'pase_diaria')}, {}),
    'emotes': ('Emotes', {'emotes_menu': mj.build_jugador('emotes_menu')}, {}),
    'tab': ('Tab', {f'tab_opciones_{rows}': mj.build_jugador(f'tab_opciones_{rows}') for rows in range(3, 7)}, {}),
}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=True) + '\n', encoding='utf-8', newline='\n')


def save(image, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def main():
    for module, (name, menus, items) in MODULES.items():
        ns = f'rpgroll_{module}'
        pack = ROOT / module / 'src' / 'main' / 'resources' / 'resourcepack'
        out = pack / 'assets' / ns
        for menu, image in menus.items():
            save(image, out / 'textures' / 'menus' / f'{menu}.png')
            write_json(out / 'font' / 'menus' / f'{menu}.json', {'providers': [
                {'type': 'bitmap', 'file': f'{ns}:menus/{menu}.png', 'height': image.height, 'ascent': m.ASCENT,
                 'chars': ['\ue000']},
                {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}}]})
        for item, image in {'invisible': Image.new('RGBA', (16, 16)), **items}.items():
            save(image, out / 'textures' / 'item' / 'menus' / f'{item}.png')
            write_json(out / 'models' / 'menus' / f'{item}.json',
                       {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{ns}:item/menus/{item}'}})
            write_json(out / 'items' / 'menus' / f'{item}.json',
                       {'model': {'type': 'minecraft:model', 'model': f'{ns}:menus/{item}'}})
        (pack / 'pack.yml').write_text(
            f"# Fondos de los menús de RPGRoll-{name}, generados con tools/menus_sackito.py.\nid: rpgroll-{module}\n"
            f"name: rpgroll-{module}\nversion: '1.0'\nauthor: 'RPGRoll'\nnamespace: {ns}\npriority: 25\n"
            f"description: 'Menús de RPGRoll-{name}'\n", encoding='utf-8', newline='\n')
        cols = min(4, len(menus))
        high = max(image.height for image in menus.values()) + 8
        sheet = Image.new('RGB', (cols * 184 + 8, -(-len(menus) // cols) * high + 8), (40, 40, 46))
        for n, image in enumerate(menus.values()):
            sheet.paste(image, (8 + n % cols * 184, 8 + n // cols * high), image)
        save(sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST), ROOT / 'docs' / module / 'arte' / 'menus.png')
        print(module, len(menus), 'menús', len(items) + 1, 'ítems')


if __name__ == '__main__':
    main()
