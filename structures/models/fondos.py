"""Fondos de los menús de RPGRoll-Structures dentro del pack del jar (namespace rpgroll_structures).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py, tabla de Structures) y aquí
solo se escriben con el namespace del jar, para que `menus.pack: auto` los use en cualquier servidor con
SackResourcePack. Mismo formato que menus.py: una fuente por menú (font/menus/<id>.json) con el glifo U+E000 y dos
espacios (U+F801 lleva el dibujo al borde del menú, U+F802 devuelve el cursor al título), y el ítem invisible
items/menus/invisible.json para el relleno y los botones pintados.

Los tres del editor de admin (plan 4b) van con la familia forja y un solo fondo por menú (sin nivel de mesa); su tabla
está aquí (ADMIN) y se añade a la de menus_jugador antes de dibujar. Copia de StructuresMenus.ADMIN_*.

Uso: python -I structures/models/fondos.py [ruta a sackito-network/infra/maquinas]
"""
import json
import sys
from pathlib import Path

NS = 'rpgroll_structures'
MENUS = ('centro', 'mejoras', 'acceso', 'ayuda', 'confirmar', 'categorias', 'lista', 'ficha', 'materiales', 'vista',
         'obra', 'construcciones')
FAMILIES = ('taller', 'ingenio', 'arcano')


def grid(first_row, rows):
    """Columnas 1 a 7 de `rows` filas desde `first_row` (como StructuresMenus.grid)."""
    return [r * 9 + c for r in range(first_row, first_row + rows) for c in range(1, 8)]


# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
ADMIN = {
    'admin_lista': ('forja', 6, grid(1, 4), {49: 'cerrar'}, [45, 53]),
    'admin_editor': ('forja', 6, [], {49: 'volver'}, [4] + list(range(19, 26)) + list(range(29, 33)) + [47, 51]),
    'admin_materiales': ('forja', 6, grid(1, 4), {49: 'volver'}, [4, 45, 47, 53]),
}
OUT = Path(__file__).resolve().parents[1] / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2), encoding='utf-8')


def main(maquinas):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    mj.MENUS_JUGADOR.update(ADMIN)
    count = 0
    ids = [f'{menu}_{fam}' for menu in MENUS for fam in FAMILIES] + list(ADMIN)
    for menu_id in ids:
        rows = mj.MENUS_JUGADOR[menu_id][1]
        im = mj.build_jugador(menu_id)
        assert im.height == 114 + rows * 18, f'{menu_id}: alto {im.height} != {114 + rows * 18}'
        tex = OUT / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        write_json(OUT / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
            {'type': 'bitmap', 'file': f'{NS}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT,
             'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
        ]})
        count += 1
    # Ítem invisible: textura bajo textures/item/ (las de ítem pasan por el atlas de bloques e ítems).
    inv = OUT / 'textures' / 'item' / 'menus' / 'invisible.png'
    inv.parent.mkdir(parents=True, exist_ok=True)
    Image.new('RGBA', (16, 16), (0, 0, 0, 0)).save(inv)
    write_json(OUT / 'models' / 'menus' / 'invisible.json',
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/menus/invisible'}})
    write_json(OUT / 'items' / 'menus' / 'invisible.json',
               {'model': {'type': 'minecraft:model', 'model': f'{NS}:menus/invisible'}})
    assert count == len(MENUS) * len(FAMILIES) + len(ADMIN)
    print(f'fondos: {count} menús e invisible en {OUT}')


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'))
