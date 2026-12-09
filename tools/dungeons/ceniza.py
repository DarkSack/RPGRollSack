"""Genera dungeons/src/main/resources/instances/templates/trial_of_ash.nbt (la Prueba de Ceniza, 25 x 12 x 41).

Es una plantilla de estructura de Minecraft (.nbt) para la mazmorra instanciada trial_of_ash: una antesala al norte
(donde aparece el grupo), un pasillo y la arena al sur (la sala de combate). Coincide con los bounds del YAML:
la esquina (0, 0, 0) del archivo es (min-x, min-y, min-z) = (-12, 60, 80). Lo que no se escribe queda vacío.

Se puede volver a correr: siempre da el mismo archivo.

    python tools/dungeons/ceniza.py
"""
import gzip
import pathlib
import struct

W, H, D = 25, 12, 41
DATA_VERSION = 4790  # Minecraft 26.1 (la del servidor del banco): el servidor la actualiza si hace falta.
OUT = pathlib.Path(__file__).resolve().parents[2] / "dungeons/src/main/resources/instances/templates/trial_of_ash.nbt"

# Puntos del YAML en coordenadas del archivo (x, y de los pies, z).
LOBBY = (12, 1, 5)
ARENA_ENTRY = (12, 1, 24)

AIR = "minecraft:air"
grid = {}  # (x, y, z) -> estado


def put(x, y, z, state):
    assert 0 <= x < W and 0 <= y < H and 0 <= z < D, (x, y, z)
    grid[(x, y, z)] = state


def wall(x, y, z):
    """Ladrillo de piedra negra con grietas repartidas sin azar, para que el archivo no cambie."""
    n = (x * 7 + y * 13 + z * 5) % 9
    return "minecraft:cracked_polished_blackstone_bricks" if n == 0 else "minecraft:polished_blackstone_bricks"


def room(x0, x1, z0, z1, y0, y1, floor, roof=None):
    """Caja hueca: paredes de ladrillo, suelo y techo propios; dentro, aire."""
    for y in range(y0, y1 + 1):
        for z in range(z0, z1 + 1):
            for x in range(x0, x1 + 1):
                if y == y0:
                    put(x, y, z, floor(x, z))
                elif y == y1:
                    put(x, y, z, roof(x, z) if roof else wall(x, y, z))
                elif x in (x0, x1) or z in (z0, z1):
                    put(x, y, z, wall(x, y, z))
                else:
                    put(x, y, z, AIR)


def hole(xs, ys, zs):
    for y in ys:
        for z in zs:
            for x in xs:
                put(x, y, z, AIR)


def lobby_floor(x, z):
    return "minecraft:polished_blackstone" if (x + z) % 2 == 0 else "minecraft:blackstone"


def arena_floor(x, z):
    dx, dz = x - 12, z - 29
    r = dx * dx + dz * dz
    if r <= 4:
        return "minecraft:gilded_blackstone"
    if r <= 20:
        return "minecraft:basalt[axis=y]"
    return "minecraft:nether_bricks" if (x + z) % 3 else "minecraft:red_nether_bricks"


def lit_roof(step):
    def roof(x, z):
        return "minecraft:shroomlight" if x % step == 0 and z % step == 0 else "minecraft:polished_blackstone_bricks"
    return roof


# Antesala (13 x 12), techo a y=6.
room(6, 18, 0, 11, 0, 6, lobby_floor, lit_roof(4))
# Arena (25 x 24), techo a y=11.
room(0, 24, 17, 40, 0, 11, arena_floor, lit_roof(6))
# Pasillo entre las dos, techo a y=4.
room(10, 14, 11, 17, 0, 4, lambda x, z: "minecraft:polished_blackstone")
hole(range(11, 14), range(1, 4), [11, 17])

# Cuatro columnas en la arena, con antorchas mirando al centro.
for cx, cz in ((5, 22), (19, 22), (5, 36), (19, 36)):
    for y in range(1, 11):
        put(cx, y, cz, "minecraft:red_nether_bricks")
    put(cx + (1 if cx < 12 else -1), 3, cz, f"minecraft:wall_torch[facing={'east' if cx < 12 else 'west'}]")
# Faroles colgando del techo de la arena.
for x, z in ((9, 26), (15, 26), (9, 32), (15, 32)):
    put(x, 10, z, "minecraft:soul_lantern[hanging=true]")
# Cofres decorativos: dos en la antesala y tres al fondo de la arena.
put(7, 1, 2, "minecraft:chest[facing=east]")
put(17, 1, 2, "minecraft:chest[facing=west]")
for x in (10, 12, 14):
    put(x, 1, 39, "minecraft:chest[facing=north]")
# Antorchas a los lados de la puerta de la antesala.
put(10, 2, 10, "minecraft:wall_torch[facing=north]")
put(14, 2, 10, "minecraft:wall_torch[facing=north]")

# Los puntos del YAML caen dentro y sobre suelo.
for x, y, z in (LOBBY, ARENA_ENTRY):
    assert grid.get((x, y, z)) == AIR and grid.get((x, y + 1, z)) == AIR, (x, y, z)
    assert grid.get((x, y - 1, z), AIR) != AIR, (x, y, z)


# ---- NBT ----
def s(text):
    raw = text.encode("utf-8")
    return struct.pack(">H", len(raw)) + raw


def tag(kind, name, payload):
    return bytes([kind]) + s(name) + payload


def compound(items):
    return b"".join(items) + b"\x00"


def int_list(values):
    return bytes([3]) + struct.pack(">i", len(values)) + b"".join(struct.pack(">i", v) for v in values)


def compound_list(payloads):
    return bytes([10 if payloads else 0]) + struct.pack(">i", len(payloads)) + b"".join(payloads)


def split(state):
    name, _, rest = state.partition("[")
    props = dict(p.split("=") for p in rest.rstrip("]").split(",")) if rest else {}
    return name, props


palette = sorted(set(grid.values()))
index = {state: i for i, state in enumerate(palette)}
palette_nbt = []
for state in palette:
    name, props = split(state)
    items = [tag(8, "Name", s(name))]
    if props:
        items.append(tag(10, "Properties", compound([tag(8, k, s(v)) for k, v in sorted(props.items())])))
    palette_nbt.append(compound(items))
blocks_nbt = [compound([tag(9, "pos", int_list([x, y, z])), tag(3, "state", struct.pack(">i", index[state]))])
              for (x, y, z), state in sorted(grid.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0]))]

root = tag(10, "", compound([
    tag(3, "DataVersion", struct.pack(">i", DATA_VERSION)),
    tag(9, "size", int_list([W, H, D])),
    tag(9, "palette", compound_list(palette_nbt)),
    tag(9, "blocks", compound_list(blocks_nbt)),
    tag(9, "entities", compound_list([])),
]))
OUT.parent.mkdir(parents=True, exist_ok=True)
OUT.write_bytes(gzip.compress(root, mtime=0))
print(OUT, len(grid), "bloques,", len(palette), "estados")
