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

Desde la raíz del repo y siempre después de fase2/construir.py, que borra todo el pack antes de escribirlo:

    python -I utilities/art/fase3/fondos.py [ruta a sackito-network/infra/maquinas] [carpeta de la vista previa]
"""
import json
import sys
from pathlib import Path

NS = 'rpgroll_utilities'
OUT = Path(__file__).resolve().parents[2] / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS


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
    **{f'device_{r}': device(r) for r in range(1, 7)},
}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2), encoding='utf-8')


def main(maquinas, preview_dir):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    mj.MENUS_JUGADOR.update(MENUS)
    images = []
    for menu_id, (_, rows, *_rest) in MENUS.items():
        im = mj.build_jugador(menu_id)
        assert im.size == (m.W, 114 + rows * 18), f'{menu_id}: {im.size}'
        tex = OUT / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        write_json(OUT / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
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
    print(f'fondos: {len(images)} menús e invisible en {OUT}')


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
         sys.argv[2] if len(sys.argv) > 2 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase3')
