"""Las cinco estructuras de fábrica de RPGRoll-Structures (plan 4a).

Escribe structures/src/main/resources/fabrica/schematics/<id>.nbt (formato de estructura vanilla, como el bloque de
estructura) y fabrica/structures/<id>.yml. Los materiales salen de contar los bloques (un ítem por bloque; puertas y
camas cuentan una vez; tierra de cultivo = tierra; agua = cubo de agua; el spawner no se cobra como bloque).
Los asserts del final comprueban lo que el servidor no puede comprobar sin jugar: tamaños, la casilla del spawner,
la hidratación de la granja, la oscuridad de la sala del spawner y que el jugador quede a menos de 16 bloques de él.

Uso: python -I structures/models/estructuras.py
"""
import gzip
import math
import struct
from collections import Counter
from pathlib import Path

DATA_VERSION = 4790  # el mismo que los .nbt del banco (Paper 26.1)
OUT = Path(__file__).resolve().parents[1] / 'src' / 'main' / 'resources' / 'fabrica'
MAX = {1: 16, 2: 32}
LIGHT = {'torch', 'wall_torch', 'lantern', 'glowstone', 'sea_lantern', 'jack_o_lantern', 'shroomlight'}


# ---------------------------------------------------------------- NBT

def s(t):
    b = t.encode('utf-8')
    return struct.pack('>H', len(b)) + b


def tag(tid, name, payload):
    return bytes([tid]) + s(name) + payload


def p_int(v):
    return struct.pack('>i', v)


def p_compound(items):
    return b''.join(items) + b'\x00'


def p_list(tid, payloads):
    return bytes([tid]) + struct.pack('>i', len(payloads)) + b''.join(payloads)


def nbt(size, blocks):
    """blocks: {(x, y, z): (nombre, props|None)}. Cofres, tolvas y spawners llevan su block entity."""
    palette, keys, entries = [], {}, []
    tiles = {'chest': 'minecraft:chest', 'hopper': 'minecraft:hopper', 'spawner': 'minecraft:mob_spawner'}
    for (x, y, z), (name, props) in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
        key = (name, tuple(sorted((props or {}).items())))
        if key not in keys:
            keys[key] = len(palette)
            items = [tag(8, 'Name', s('minecraft:' + name))]
            if props:
                items.append(tag(10, 'Properties', p_compound([tag(8, k, s(v)) for k, v in sorted(props.items())])))
            palette.append(p_compound(items))
        items = [tag(9, 'pos', p_list(3, [p_int(x), p_int(y), p_int(z)])), tag(3, 'state', p_int(keys[key]))]
        if name in tiles:
            items.append(tag(10, 'nbt', p_compound([tag(8, 'id', s(tiles[name]))])))
        entries.append(p_compound(items))
    root = p_compound([
        tag(3, 'DataVersion', p_int(DATA_VERSION)),
        tag(9, 'size', p_list(3, [p_int(v) for v in size])),
        tag(9, 'palette', p_list(10, palette)),
        tag(9, 'blocks', p_list(10, entries)),
        tag(9, 'entities', p_list(10, [])),
    ])
    return gzip.compress(tag(10, '', root))


# ---------------------------------------------------------------- ayudas de construcción

class Build:
    def __init__(self, size):
        self.size = size
        self.b = {}

    def set(self, x, y, z, name, **props):
        assert 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2], (x, y, z, name)
        self.b[(x, y, z)] = (name, {k: str(v).lower() for k, v in props.items()} or None)

    def fill(self, x0, y0, z0, x1, y1, z1, name, **props):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, name, **props)

    def clear(self, x, y, z):
        self.b.pop((x, y, z), None)

    def ring(self, x0, z0, x1, z1, y, name, **props):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    self.set(x, y, z, name, **props)

    def door(self, x, y, z, facing, name='oak_door'):
        for half, dy in (('lower', 0), ('upper', 1)):
            self.set(x, y + dy, z, name, facing=facing, half=half, hinge='left', open=False, powered=False)

    def name(self, x, y, z):
        v = self.b.get((x, y, z))
        return v[0] if v else 'air'


def pane(axis):
    """Cristal en una pared que va por el eje x (une este-oeste) o z (norte-sur)."""
    on_x = axis == 'x'
    return dict(east=on_x, west=on_x, north=not on_x, south=not on_x, waterlogged=False)


def materials(build, extra=()):
    """Un ítem por bloque, con las equivalencias de bloque a ítem."""
    c = Counter()
    for (name, props) in build.b.values():
        props = props or {}
        if name == 'spawner':
            continue
        if name.endswith('_door') and props.get('half') == 'upper':
            continue
        if name.endswith('_bed') and props.get('part') == 'head':
            continue
        item = {'farmland': 'dirt', 'water': 'water_bucket', 'wall_torch': 'torch'}.get(name, name)
        c[item] += 1
    for item, n in extra:
        c[item] += n
    return sorted(c.items(), key=lambda kv: (-kv[1], kv[0]))


# ---------------------------------------------------------------- las cinco

def casa_madera():
    b = Build((9, 7, 9))
    b.fill(0, 0, 0, 8, 0, 8, 'cobblestone')
    for y in (1, 2, 3):
        b.ring(0, 0, 8, 8, y, 'oak_planks')
        for x, z in ((0, 0), (8, 0), (0, 8), (8, 8)):
            b.set(x, y, z, 'oak_log', axis='y')
    b.clear(4, 1, 0)
    b.clear(4, 2, 0)
    b.door(4, 1, 0, 'south')
    for x in (2, 6):
        b.set(x, 2, 0, 'glass_pane', **pane('x'))
        b.set(x, 2, 8, 'glass_pane', **pane('x'))
    for z in (3, 5):
        b.set(0, 2, z, 'glass_pane', **pane('z'))
        b.set(8, 2, z, 'glass_pane', **pane('z'))
    # Tejado escalonado: 9 x 9, 7 x 7 y losas de 5 x 5.
    b.fill(0, 4, 0, 8, 4, 8, 'spruce_planks')
    b.fill(1, 5, 1, 7, 5, 7, 'spruce_planks')
    b.fill(2, 6, 2, 6, 6, 6, 'spruce_slab', type='bottom', waterlogged=False)
    # Dentro: cama, cofre, mesa de crafteo y una antorcha.
    b.set(1, 1, 6, 'red_bed', facing='south', part='foot', occupied=False)
    b.set(1, 1, 7, 'red_bed', facing='south', part='head', occupied=False)
    b.set(7, 1, 7, 'chest', facing='west', type='single', waterlogged=False)
    b.set(7, 1, 6, 'crafting_table')
    b.set(4, 3, 7, 'wall_torch', facing='north')
    return b


def granja_cultivos():
    b = Build((11, 1, 11))
    b.ring(0, 0, 10, 10, 0, 'oak_log', axis='y')
    b.fill(1, 0, 1, 9, 0, 9, 'farmland', moisture=7)
    b.set(5, 0, 5, 'water', level=0)
    return b


def parcela():
    b = Build((16, 2, 16))
    n = 15
    for x in range(16):
        for z in range(16):
            if x in (0, n) or z in (0, n):
                b.set(x, 0, z, 'oak_fence', north=z > 0 and x in (0, n), south=z < n and x in (0, n),
                      west=x > 0 and z in (0, n), east=x < n and z in (0, n), waterlogged=False)
    b.set(8, 0, 0, 'oak_fence_gate', facing='south', in_wall=False, open=False, powered=False)
    for x, z in ((0, 0), (n, 0), (0, n), (n, n)):
        b.set(x, 1, z, 'lantern', hanging=False, waterlogged=False)
    return b


# Granja de zombis (11 x 17 x 12). Sala oscura de 9 x 9 (x 1..9, z 1..9) con el suelo en y = F; el spawner flota en
# el centro, dos por encima del suelo. Agua desde la fila z = 1 hasta z = 8; en z = 9 el suelo es un foso con agua
# desde los dos extremos hacia el centro (x = S), donde un cartel frena el agua y deja caer a los zombis por el pozo
# de 1 x 1 a la celda de muerte (y = K). El jugador está fuera (z = 11) y pega por el hueco de una losa de arriba.
# Probado en el banco (2026-11-26): con el pozo en x = 9 y el agua desde un solo lado, los zombis se atascaban al
# final de la corriente (el último bloque casi no empuja).
F, K, S = 12, 1, 5
SPAWNER = (5, F + 2, 5)
# El spawner mide la distancia desde los PIES del jugador (distanceToSqr de la entidad); el golpe sale de los ojos.
PLAYER = (S + 0.5, K, 11.5)
EYE_Y = K + 1.62


def granja_zombis():
    b = Build((11, 17, 12))
    sb = 'stone_bricks'
    b.fill(0, 0, 0, 10, 0, 11, sb)  # suelo del todo
    for x, z in ((0, 0), (10, 0), (0, 10), (10, 10)):  # pilares
        b.fill(x, 1, z, x, F - 1, z, sb)
    # Suelo de la sala, paredes y techo.
    b.fill(0, F, 0, 10, F, 10, sb)
    for y in range(F + 1, F + 4):
        b.ring(0, 0, 10, 10, y, sb)
    b.fill(0, F + 4, 0, 10, F + 4, 10, sb)
    # Foso de la fila z = 9: agujero en el suelo, agua en F - 1 y su suelo en F - 2.
    for x in range(1, 10):
        b.clear(x, F, 9)
        b.set(x, F - 2, 9, sb)
        b.set(x, F - 1, 8, sb)
        b.set(x, F - 1, 10, sb)
    for x in (0, 10):
        b.set(x, F - 1, 9, sb)
        b.set(x, F - 2, 9, sb)
    # Agua: fuentes en z = 1 (la corriente llega a z = 8) y en los extremos del foso (llegan fuertes al centro).
    for x in range(1, 10):
        b.set(x, F + 1, 1, 'water', level=0)
    b.set(1, F - 1, 9, 'water', level=0)
    b.set(9, F - 1, 9, 'water', level=0)
    b.set(S, F - 1, 9, 'oak_sign', rotation=0, waterlogged=False)  # frena el agua; los mobs lo atraviesan
    b.set(*SPAWNER, 'spawner')
    # Pozo en (S, y, 9) desde F - 2 hasta la celda.
    b.clear(S, F - 2, 9)
    for y in range(K + 2, F - 1):
        for x, z in ((S - 1, 9), (S + 1, 9), (S, 8), (S, 10)):
            b.set(x, y, z, sb)
    # Celda de muerte (S, K..K+1, 9). Delante: bloque entero abajo y losa de arriba encima, que deja un hueco de medio
    # bloque a la altura del pecho del zombi: el jugador pega por ahí y ningún zombi (ni bebé) cabe. Dos tolvas
    # llevan lo que sueltan al cofre de al lado (S - 1, K - 1, 10), que tiene aire encima para poder abrirlo.
    for x, z in ((S - 1, 9), (S + 1, 9), (S, 8)):
        b.fill(x, K, z, x, K + 1, z, sb)
    b.set(S, K, 10, sb)
    b.set(S, K + 1, 10, 'stone_brick_slab', type='top', waterlogged=False)
    b.set(S, K - 1, 9, 'hopper', facing='south', enabled=True)
    b.set(S, K - 1, 10, 'hopper', facing='west', enabled=True)
    b.set(S - 1, K - 1, 10, 'chest', facing='south', type='single', waterlogged=False)
    # Luz debajo de la sala y junto al jugador (no llega a la sala: el suelo de y = F la tapa), para que no salgan
    # mobs donde se espera.
    for x, z in ((2, 3), (8, 3), (2, 7), (8, 7), (2, 11), (8, 11)):
        b.set(x, K, z, 'lantern', hanging=False, waterlogged=False)
    return b


def torre_piedra():
    b = Build((7, 16, 7))
    sb = 'stone_bricks'
    b.fill(0, 0, 0, 6, 0, 6, sb)
    for y in range(1, 14):
        b.ring(0, 0, 6, 6, y, sb)
    b.clear(3, 1, 0)
    b.clear(3, 2, 0)
    b.door(3, 1, 0, 'south')
    for y in (4, 8, 12):
        b.set(3, y, 0, 'glass_pane', **pane('x'))
        b.set(0, y, 3, 'glass_pane', **pane('z'))
        b.set(6, y, 3, 'glass_pane', **pane('z'))
    for y in (3, 7, 11):
        b.set(1, y, 3, 'wall_torch', facing='east')
    b.fill(0, 14, 0, 6, 14, 6, sb)  # azotea, con hueco para la escalera
    for y in range(1, 15):
        b.set(3, y, 5, 'ladder', facing='north', waterlogged=False)
    for x in range(7):
        for z in range(7):
            if (x in (0, 6) or z in (0, 6)) and (x + z) % 2 == 0:
                b.set(x, 15, z, sb)  # almenas
    return b


# ---------------------------------------------------------------- YAML

DEFS = {
    'casa_madera': dict(build=casa_madera, tier=1, category='casas', icon='oak_door',
                        names=('Casa de madera', 'Wooden house', 'Casa de madeira'), order='bottom_up'),
    'granja_cultivos': dict(build=granja_cultivos, tier=1, category='granjas_auto', icon='wheat',
                            names=('Granja de cultivos', 'Crop farm', 'Fazenda de cultivos'), order='bottom_up',
                            module='  type: farm\n'),
    'parcela': dict(build=parcela, tier=1, category='parcelas', icon='oak_fence',
                    names=('Parcela', 'Plot', 'Lote'), order='bottom_up',
                    module='  type: parcel\n  # griefprevention, worldguard o none (solo la valla, sin terreno)\n'
                           '  claim: griefprevention\n'),
    'granja_zombis': dict(build=granja_zombis, tier=2, category='granjas_mobs', icon='spawner',
                          names=('Granja de zombis', 'Zombie farm', 'Fazenda de zumbis'), order='bottom_up',
                          extra=(('diamond', 8), ('rotten_flesh', 64)),
                          module='  type: mob_farm\n  spawner: [%d, %d, %d]\n  mob: zombie\n  max-entities: 12\n'
                                 % SPAWNER),
    'torre_piedra': dict(build=torre_piedra, tier=2, category='decoracion', icon='stone_bricks',
                         names=('Torre de piedra', 'Stone tower', 'Torre de pedra'), order='layers'),
}


def yaml(id_, d, build):
    es, en, pt = d['names']
    lines = [
        f'# Estructura de fábrica de RPGRoll-Structures (generada por structures/models/estructuras.py).',
        f'# Puedes editarla o borrarla: no se vuelve a copiar.',
        f'name: {{es: "{es}", en: "{en}", pt: "{pt}"}}',
        f'category: {d["category"]}',
        f'tier: {d["tier"]}',
        f'schematic: {id_}.nbt',
        f'icon: minecraft:{d["icon"]}',
        f'icon-model: rpgroll_structures:structure/{id_}',
        'materials:',
    ]
    lines += [f'  - {{item: {item}, amount: {n}}}' for item, n in materials(build, d.get('extra', ()))]
    lines += ['build:', '  mode: progressive', f'  order: {d["order"]}']
    if 'module' in d:
        lines += ['module:', d['module'].rstrip('\n')]
    return '\n'.join(lines) + '\n'


def checks(id_, d, b):
    assert all(v <= MAX[d['tier']] for v in b.size), f'{id_}: {b.size} no cabe en el nivel {d["tier"]}'
    if id_ == 'granja_cultivos':
        water = [p for p, (n, _) in b.b.items() if n == 'water']
        for (x, y, z), (n, _) in b.b.items():
            if n == 'farmland':
                assert any(abs(x - wx) <= 4 and abs(z - wz) <= 4 and wy in (y, y + 1) for wx, wy, wz in water), \
                    f'tierra sin agua en {(x, y, z)}'
    if id_ == 'granja_zombis':
        assert b.name(*SPAWNER) == 'spawner'
        for x in range(1, 10):
            for z in range(1, 10):
                for y in range(F + 1, F + 4):
                    assert b.name(x, y, z) not in LIGHT, f'luz en la sala del spawner {(x, y, z)}'
        dist = math.dist(PLAYER, tuple(c + 0.5 for c in SPAWNER))
        assert dist < 16, f'el jugador queda a {dist:.1f} del spawner'
        for y in range(K, F - 1):
            assert b.name(S, y, 9) == 'air', f'pozo tapado en y = {y}'
        assert b.name(S, F - 1, 9) == 'oak_sign', 'falta el cartel que frena el agua sobre el pozo'
        assert b.name(S, K - 1, 9) == 'hopper' and b.name(S, K - 1, 10) == 'hopper'
        assert b.name(S - 1, K - 1, 10) == 'chest' and b.name(S - 1, K, 10) == 'air', 'cofre tapado'
        # El agua de cada extremo llega al cartel con fuerza (nivel <= 4: a 4 bloques o menos).
        assert abs(S - 1) <= 4 and abs(9 - S) <= 4
        # El golpe: de los ojos del jugador al pecho del zombi (y = K + 1.1) pasa por el hueco (K + 1 .. K + 1.5).
        eye_y, target_y = EYE_Y, K + 1.1
        for z in (11.0, 10.0):  # caras de entrada y salida del bloque del hueco
            y = eye_y + (target_y - eye_y) * (PLAYER[2] - z) / (PLAYER[2] - 9.5)
            assert K + 1 <= y <= K + 1.5, f'el golpe choca en z = {z}, y = {y:.2f}'


def main():
    (OUT / 'schematics').mkdir(parents=True, exist_ok=True)
    (OUT / 'structures').mkdir(parents=True, exist_ok=True)
    for id_, d in DEFS.items():
        b = d['build']()
        checks(id_, d, b)
        (OUT / 'schematics' / f'{id_}.nbt').write_bytes(nbt(b.size, b.b))
        text = yaml(id_, d, b)
        (OUT / 'structures' / f'{id_}.yml').write_text(text, encoding='utf-8')
        mats = ', '.join(f'{n} {i}' for i, n in materials(b, d.get('extra', ())))
        print(f'{id_}: {b.size[0]}x{b.size[1]}x{b.size[2]}, {len(b.b)} bloques — {mats}')


if __name__ == '__main__':
    main()
