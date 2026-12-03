"""Fondos dibujados de los menús de RPGRoll-Utilities dentro del pack del jar (namespace rpgroll_utilities).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py) con la familia «forja»: chapa
cepillada con remaches, la misma de las máquinas y del editor de Structures. Aquí solo va la tabla de Utilities y se
escriben con el namespace del jar, para que `menus.pack: auto` los use en cualquier servidor con SackResourcePack.

Mismo formato que menus.py: una fuente por menú (font/menus/<id>.json) con el glifo U+E000 y dos espacios (U+F801
lleva el dibujo al borde del menú, U+F802 devuelve el cursor al título), y el ítem invisible items/menus/invisible.json
para el relleno y los botones pintados.

Por menú: contenido (huecos del material; el ítem real va encima), iconos (placa con su dibujo; en Java el ítem pasa a
«invisible» con skin.button y conserva nombre y lore) y huecos (placa con marco y sin icono; el ítem se queda visible:
botones que cambian o que no siempre salen). Los ids son los de cada menú (MenuIdsTest): si cambias una casilla aquí,
cámbiala también en el menú. El de los dispositivos va por número de filas (DeviceMenu.background).

Los de las máquinas (machine_<id>) van al pack de RPGRoll-Utilities-Machines: la misma distribución para todas
(MachineMenu) y una banda del color de cada una. machine_generic, con la banda gris, va en el de la base: es el fondo de
un bloque de blocks/ que no trae el suyo (Fase 4B-1).

Desde la raíz del repo y siempre después de fase2/construir.py, que borra todo el pack antes de escribirlo:

    python -I utilities/art/fase3/fondos.py [ruta a sackito-network/infra/maquinas] [carpeta de la vista previa]
"""
import json
import sys
from functools import partial
from pathlib import Path

NS = 'rpgroll_utilities'
ASSETS = Path('src') / 'main' / 'resources' / 'resourcepack' / 'assets' / NS
OUT = Path(__file__).resolve().parents[2] / ASSETS
OUT_MACHINES = Path(__file__).resolve().parents[3] / 'utilities-machines' / ASSETS


def rng(a, b):
    return list(range(a, b + 1))


def grid(first_row, rows):
    """Columnas 1 a 7 de `rows` filas desde `first_row` (como MainMenu.GRID)."""
    return [r * 9 + c for r in range(first_row, first_row + rows) for c in range(1, 8)]


def device(rows):
    """El menú de un dispositivo: sus ranuras arriba y, en la última fila, estado, dueño, info, modo y acceso."""
    base = (rows - 1) * 9
    return ('forja', rows, rng(0, base - 1), {}, [base, base + 2, base + 4, base + 6, base + 8])


# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'main': ('forja', 6, grid(1, 4), {}, []),
    'confirm': ('forja', 3, [], {11: 'si', 15: 'cerrar'}, [13]),
    'access': ('forja', 3, [], {22: 'volver'}, [11, 13]),
    'admin_devices': ('forja', 6, rng(0, 44), {45: 'buscar', 49: 'volver'}, [48, 50]),
    'table': ('forja', 6, rng(0, 44), {48: 'buscar'}, [45, 49, 52, 53]),
    # Catálogo y ficha comparten inventario (y título): la ficha usa las casillas del catálogo.
    'recipes': ('forja', 6, rng(0, 44), {}, [45, 49, 53]),
    'faces': ('forja', 3, [10, 11, 12, 14, 15, 16], {22: 'volver'}, []),
    **{f'device_{r}': device(r) for r in range(1, 7)},
}

# Tres entradas, seis salidas y cuatro mejoras; progreso, estado, dueño, info, caras y acceso.
MACHINE = ('forja', 6, [10, 11, 12] + [14, 15, 16, 23, 24, 25] + rng(37, 40), {}, [22, 45, 47, 49, 51, 53])
# El color de cada una es el de su modelo (utilities-machines/art/maquinas.py).
MACHINES = {'furnace_electric': (206, 92, 56), 'crusher': (74, 158, 88), 'alloy_smelter': (240, 158, 46),
            'compactor': (64, 130, 204), 'press_industrial': (134, 96, 190)}
# El de los bloques sin fondo propio: gris, como el hierro del modelo genérico (fase4b/generico.py).
GENERIC = (128, 130, 136)


def machine(m, color, im):
    """Encima del fondo: la banda de color, el filo del título y la flecha de las entradas a las salidas."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([4, 17, m.W - 5, 33], fill=color, outline=m.OUT)
    d.line([(5, 18), (m.W - 6, 18)], fill=m.mix(color, (255, 255, 255), 0.45))
    d.line([(5, 32), (m.W - 6, 32)], fill=m.mix(color, m.INK, 0.4))
    for x in (10, m.W - 11):
        m.bolt(d, x, 25, m.PLATE)
    d.rectangle([5, 5, 6, 14], fill=color)
    x, y = m.center(13)
    arrow = [(x - 7, y - 2), (x, y - 2), (x, y - 6), (x + 7, y), (x, y + 6), (x, y + 2), (x - 7, y + 2)]
    d.polygon(arrow, fill=color, outline=m.OUT)


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2), encoding='utf-8')


def main(maquinas, preview_dir):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    menus = {k: (v, OUT, lambda im: None) for k, v in MENUS.items()}
    menus.update({f'machine_{k}': (MACHINE, OUT_MACHINES, partial(machine, m, color)) for k, color in MACHINES.items()})
    menus['machine_generic'] = (MACHINE, OUT, partial(machine, m, GENERIC))
    mj.MENUS_JUGADOR.update({k: v[0] for k, v in menus.items()})
    images = []
    for menu_id, ((_, rows, *_rest), out, finish) in menus.items():
        im = mj.build_jugador(menu_id)
        finish(im)
        assert im.size == (m.W, 114 + rows * 18), f'{menu_id}: {im.size}'
        tex = out / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        write_json(out / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
            {'type': 'bitmap', 'file': f'{NS}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT,
             'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
        ]})
        images.append((menu_id, im))
    # Ítem invisible: textura bajo textures/item/ (las de ítem pasan por el atlas de bloques e ítems).
    inv = OUT / 'textures' / 'item' / 'menus' / 'invisible.png'
    inv.parent.mkdir(parents=True, exist_ok=True)
    Image.new('RGBA', (16, 16), (0, 0, 0, 0)).save(inv)
    write_json(OUT / 'models' / 'menus' / 'invisible.json',
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/menus/invisible'}})
    write_json(OUT / 'items' / 'menus' / 'invisible.json',
               {'model': {'type': 'minecraft:model', 'model': f'{NS}:menus/invisible'}})
    preview(images, Path(preview_dir) / 'menus.png')
    print(f'fondos: {len(images)} menús e invisible en {OUT} y {OUT_MACHINES}')


def preview(images, out):
    """Hoja con todos los fondos a doble tamaño y su id debajo, para que Sack los mire."""
    from PIL import Image, ImageDraw
    scale, cols, pad, label = 2, 4, 12, 16
    cell_w = max(im.width for _, im in images) * scale + pad
    cell_h = max(im.height for _, im in images) * scale + pad + label
    rows = (len(images) + cols - 1) // cols
    sheet = Image.new('RGBA', (cols * cell_w + pad, rows * cell_h + pad), (40, 40, 44, 255))
    d = ImageDraw.Draw(sheet)
    for n, (menu_id, im) in enumerate(images):
        x, y = pad + (n % cols) * cell_w, pad + (n // cols) * cell_h
        sheet.alpha_composite(im.resize((im.width * scale, im.height * scale), Image.NEAREST), (x, y))
        d.text((x, y + im.height * scale + 2), menu_id, fill=(235, 235, 235, 255))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    print(f'vista previa: {out}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase4')
