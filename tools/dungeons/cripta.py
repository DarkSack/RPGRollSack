"""Genera dungeons/src/main/resources/structures/forgotten_crypt.yml (la Cripta olvidada, 21 x 12 x 21).

Se puede volver a correr: siempre da el mismo archivo. y=0 es el suelo de la sala; con sink 6 la sala queda bajo
tierra (y 0-5) y la entrada asoma por el sur (y 6-9). Un espacio deja el terreno como esté.

    python tools/dungeons/cripta.py
"""
import pathlib

W, H, D = 21, 12, 21
OUT = pathlib.Path(__file__).resolve().parents[2] / "dungeons/src/main/resources/structures/forgotten_crypt.yml"

PALETTE = {
    "#": "minecraft:stone_bricks",
    "c": "minecraft:cracked_stone_bricks",
    "m": "minecraft:mossy_stone_bricks",
    "p": "minecraft:chiseled_stone_bricks",
    "s": "minecraft:stone_brick_stairs[facing=south]",
    "w": "minecraft:cobweb",
    "e": "minecraft:wall_torch[facing=east]",
    "o": "minecraft:wall_torch[facing=west]",
    "E": "minecraft:chest[facing=east]",
    "V": "minecraft:chest[facing=west]",
    "S": "minecraft:chest[facing=south]",
}

grid = [[[" "] * W for _ in range(D)] for _ in range(H)]  # grid[y][z][x]


def put(x, y, z, ch):
    grid[y][z][x] = ch


def brick(x, y, z):
    """Ladrillo con musgo o grietas repartidos sin azar, para que el archivo no cambie."""
    n = (x * 7 + y * 13 + z * 5) % 11
    return "c" if n == 0 else "m" if n in (3, 7) else "#"


def room(x0, x1, z0, z1, y0, y1):
    """Caja hueca: paredes, suelo y techo de ladrillo; dentro, aire."""
    for y in range(y0, y1 + 1):
        for z in range(z0, z1 + 1):
            for x in range(x0, x1 + 1):
                edge = x in (x0, x1) or z in (z0, z1) or y in (y0, y1)
                put(x, y, z, brick(x, y, z) if edge else ".")


def hole(xs, ys, zs):
    for y in ys:
        for z in zs:
            for x in xs:
                put(x, y, z, ".")


# Sala central 11 x 11 (dentro 9 x 9), techo a y=5.
room(5, 15, 5, 15, 0, 5)
# Nichos al oeste, al este y al norte, con un cofre mirando a la sala.
room(1, 5, 8, 12, 0, 4)
room(15, 19, 8, 12, 0, 4)
room(8, 12, 1, 5, 0, 4)
hole([5], range(1, 4), range(9, 12))
hole([15], range(1, 4), range(9, 12))
hole(range(9, 12), range(1, 4), [5])
put(2, 1, 10, "E")
put(18, 1, 10, "V")
put(10, 1, 2, "S")
# Cuatro columnas y dos antorchas en ellas.
for cx, cz in ((8, 8), (8, 12), (12, 8), (12, 12)):
    for y in range(1, 5):
        put(cx, y, cz, "p")
put(9, 2, 8, "e")
put(11, 2, 12, "o")
# Telarañas en las esquinas del techo y en los nichos.
for x, y, z in ((6, 4, 6), (14, 4, 6), (6, 4, 14), (14, 4, 14), (2, 3, 9), (18, 3, 11), (9, 3, 2)):
    put(x, y, z, "w")
# Escalera hacia el sur: el suelo sube de y=2 (z=16) a y=6 (z=20), que es la superficie.
hole(range(9, 12), range(1, 4), [15])
for z in range(16, 21):
    h = z - 14
    for x in range(8, 13):
        for y in range(0, h - 1):
            put(x, y, z, brick(x, y, z))
        if x in (8, 12):
            for y in range(h - 1, h + 3):
                put(x, y, z, "m" if y >= 6 else brick(x, y, z))
        else:
            put(x, h - 1, z, "s")
            for y in range(h, h + 3):
                put(x, y, z, ".")
        put(x, h + 3, z, "m" if h + 3 >= 6 else brick(x, h + 3, z))

assert len(grid) == H and all(len(rows) == D and all(len(r) == W for r in rows) for rows in grid)

out = [
    "# Generado por tools/dungeons/cripta.py: no se edita a mano.",
    "# Cripta olvidada, 21 x 12 x 21 (X·Y·Z). La sala queda bajo tierra y la entrada asoma al sur.",
    "# '.' vacía el terreno; un espacio lo deja como esté.",
    "id: forgotten_crypt",
    'display-name: "&7Cripta olvidada"',
    'description: "Sala de columnas bajo tierra con tres nichos y un cofre en cada uno."',
    "icon: MOSSY_STONE_BRICKS",
    "source: CUSTOM",
    "",
    "anchor: { x: 10, y: 0, z: 10 }",
    "",
    "palette:",
]
out += [f"  '{k}': \"{v}\"" for k, v in PALETTE.items()]
out += ["", "layers:"]
for y, rows in enumerate(grid):
    out.append(f"  - # y={y}")
    out += [f'    - "{"".join(r)}"' for r in rows]
OUT.write_text("\n".join(out) + "\n", encoding="utf-8")
print(OUT)
