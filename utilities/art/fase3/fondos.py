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
un bloque de blocks/ que no trae el suyo (Fase 4B-1). Los de las tuberías van al de RPGRoll-Utilities-Transport y los de los
almacenes, al de RPGRoll-Utilities-Storage.

Los de la 4B-2 llevan fluidos. Las máquinas tienen sus ranuras de serie, los depósitos que usan (con tubo y marco del
color de la máquina) y los dos huecos de cubo, con la silueta de un cubo lleno y la de uno vacío: se ven mientras no hay
nada encima. machine_generic_fluid es su respaldo. FluidDeviceMenu tiene el de los tanques (tank_generic), el de la bomba
(pump_generic) y el del generador de combustión (fluid_device).

Desde la raíz del repo y siempre después de fase2/construir.py, que borra todo el pack antes de escribirlo:

    python -I utilities/art/fase3/fondos.py [ruta a sackito-network/infra/maquinas] [carpeta de las vistas previas]

Las vistas previas son menus.png de fase4, el de fase4b2 (con los de fluidos), el de fase4c2, el de fase4d1, el de fase4d2, el de fase4e, el de fase5a, el de fase5b, el de fase5c, el de fase5d, el de fase6a, el de fase6b y el de fase6c.
"""
import json
import sys
from functools import partial
from pathlib import Path

NS = 'rpgroll_utilities'
ASSETS = Path('src') / 'main' / 'resources' / 'resourcepack' / 'assets' / NS
OUT = Path(__file__).resolve().parents[2] / ASSETS
OUT_MACHINES = Path(__file__).resolve().parents[3] / 'utilities-machines' / ASSETS
OUT_TRANSPORT = Path(__file__).resolve().parents[3] / 'utilities-transport' / ASSETS
OUT_STORAGE = Path(__file__).resolve().parents[3] / 'utilities-storage' / ASSETS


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
    # El patrón de 3×3 del fabricador y las caras del clasificador: cada fila, su modo y ocho marcas.
    'pattern': ('forja', 5, [10, 11, 12, 19, 20, 21, 28, 29, 30], {36: 'volver', 44: 'cerrar'}, [24]),
    'sorter': ('forja', 6, [r * 9 + c for r in range(6) for c in range(1, 9)], {}, [r * 9 for r in range(6)]),
    # Las nueve marcas del recolector de objetos, y lo que cuenta un detector (respaldo del que no trae el suyo).
    'filter': ('forja', 3, rng(9, 17), {18: 'volver'}, [22]),
    'detector': ('forja', 3, [], {}, [10, 12, 14, 16, 18, 20, 22, 26]),
    **{f'device_{r}': device(r) for r in range(1, 7)},
}

# Tres entradas, seis salidas y cuatro mejoras; progreso, estado, dueño, info, caras y acceso.
MACHINE = ('forja', 6, [10, 11, 12] + [14, 15, 16, 23, 24, 25] + rng(37, 40), {}, [22, 45, 46, 47, 49, 51, 52, 53])  # 46 y 52, los pedidos
# El color de cada una es el de su modelo (utilities-machines/art/maquinas.py).
MACHINES = {'furnace_electric': (206, 92, 56), 'crusher': (74, 158, 88), 'alloy_smelter': (240, 158, 46),
            'compactor': (64, 130, 204), 'press_industrial': (134, 96, 190)}
# El de los bloques sin fondo propio: gris, como el hierro del modelo genérico (fase4b/generico.py).
GENERIC = (128, 130, 136)

INPUTS, OUTPUTS, UPGRADES = [10, 11, 12, 19, 20, 21], [14, 15, 16, 23, 24, 25], rng(37, 40)  # MachineMenu.SLOTS
TANKS, BUCKETS = [28, 29, 33, 34], [42, 43]  # dos depósitos de entrada y dos de salida; cubo de entrada y de salida
# id: (color, ranuras de entrada y de salida, depósitos que usa), como en utilities-machines/.../blocks/<id>.yml
FLUID_MACHINES = {'ore_washer': ((52, 152, 142), 3, 6, [28]), 'purifier': ((206, 216, 224), 3, 6, [28]),
                  'distiller': ((150, 96, 58), 1, 1, [28, 33]), 'extruder': ((164, 44, 34), 1, 6, [28, 29]),
                  'liquefier': ((226, 190, 44), 3, 1, [33, 34]), 'solidifier': ((132, 206, 236), 1, 6, [28, 29]),
                  'refinery': ((66, 84, 160), 1, 1, [28, 33]), 'crystallizer': ((206, 146, 226), 3, 6, [28])}
# Las de la 4C-2, con y sin fluidos.
LATE_MACHINES = {'pulverizer': ((224, 104, 122), 3, 6, []), 'decompactor': ((52, 176, 200), 3, 6, []),
                 'cutter': ((200, 164, 104), 3, 6, []), 'separator': ((148, 152, 66), 3, 6, []),
                 'centrifuge': ((172, 62, 150), 3, 6, [28, 33]), 'enricher': ((112, 208, 160), 3, 6, [28]),
                 'assembler': ((228, 214, 168), 6, 6, []), 'recycler': ((34, 116, 70), 3, 6, []),
                 'molecular_fabricator': ((70, 50, 108), 6, 6, [])}
# Las de la 4D-1. El depósito de las de experiencia va sin huecos de cubo; marks: la casilla de lo que se marca (31).
INSIDE_MACHINES = {'auto_crafter': ((232, 132, 84), 6, 6, [], True), 'auto_enchanter': ((92, 76, 236), 6, 6, [28], False),
                   'disenchanter': ((20, 92, 104), 6, 6, [28], False), 'repairer': ((128, 34, 48), 4, 6, [], False),
                   'brewery_auto': ((236, 96, 184), 6, 6, [28], False), 'auto_sorter': ((160, 212, 40), 6, 0, [], True),
                   'block_generator': ((112, 78, 44), 1, 6, [28], False)}
XP_MACHINES = ('auto_enchanter', 'disenchanter')
# Las de la 4D-2: color, entradas, salidas, depósitos, si lleva marcas (31) y si tiene cara de trabajo (48). Todas, redstone (50).
WORLD_MACHINES = {'mechanical_miner': ((184, 84, 42), 0, 6, [], False, True), 'block_placer': ((96, 150, 220), 6, 0, [], False, True),
                  'mechanical_user': ((124, 60, 112), 6, 6, [], False, True), 'auto_fisher': ((56, 188, 184), 0, 6, [], False, True),
                  'item_collector': ((240, 188, 80), 0, 6, [], True, False), 'xp_collector': ((92, 200, 60), 0, 0, [33], False, False),
                  'auto_feeder': ((212, 180, 84), 6, 0, [], False, False)}
# Las de varios bloques: color, entradas, salidas y depósitos. En la casilla de la cara de trabajo (48) va el plano.
BIG_MACHINES = {'furnace_industrial': ((184, 84, 42), 6, 6, []), 'multiblock_refinery': ((56, 74, 144), 1, 6, TANKS),
                'multiblock_processor': ((88, 184, 140), 6, 6, [28]), 'multiblock_assembler': ((207, 192, 152), 6, 6, [])}
DETECTOR = (212, 44, 48)
# Los de Transport (EndMenu y NetMenu), con el color de su modelo: arriba, lo de la marca elegida; tres filas de marcas; abajo, cómo
# reparte (38), con qué prioridad recibe (39), la tarjeta (41), redstone (43) y frente (44).
ENDS = {'end_extractor': ((216, 104, 28), [38]), 'end_inserter': ((44, 120, 200), [39]), 'end_node': ((109, 74, 158), [38, 39])}
CARD = (150, 96, 214)
PIPES = (147, 161, 173)
# Un solo depósito (FluidDeviceMenu): cubo, depósito y cubo; estado, dueño, info, caras y acceso.
FLUID_DEVICE = ('forja', 3, [11, 13, 15], {}, [18, 20, 22, 24, 26])
FLUID_DEVICES = {'pump_generic': (64, 130, 204), 'fluid_device': (226, 150, 40)}

# El tanque, además, elige arriba (4) a qué líquido está fijado.
TANK_COLOR = (96, 168, 204)
TANK = ('forja', 3, [11, 13, 15], {}, [4, 18, 20, 22, 24, 26])
# La válvula (ValveMenu): redstone, abrir o cerrar, qué líquido y cuánto; estado, dueño, info y acceso.
VALVE = ('forja', 3, [], {}, [10, 13, 15, 16, 18, 20, 22, 26])
VALVE_COLOR = (200, 152, 60)

# Los enlaces y el puente (CrossingMenu): qué pasa (1, 3, 5, 7), nueve marcas, su modo, redstone, frente o modo y receptores.
CROSSING = ('forja', 4, rng(9, 17), {}, [1, 3, 5, 7, 18, 20, 24, 27, 29, 31, 35])
KINDS = {1: (168, 116, 60), 3: (47, 106, 168), 5: (112, 196, 60), 7: (204, 52, 48)}
LINK, BRIDGE, RECEIVER = (124, 84, 208), (212, 124, 48), (44, 168, 160)
INDEXER = (60, 192, 104)
DISKS, IN = (60, 146, 224), (240, 168, 48)  # los de la 6B, y lo que entra
# Los de Storage (ChestMenu, DrawerMenu, IndexerMenu con un controlador, TrashMenu y FluidDeviceMenu con el tanque de experiencia).
CHEST, DRAWER, CONTROLLER, TRASH, XP = (176, 124, 60), (156, 108, 60), (204, 116, 72), (196, 60, 48), (112, 196, 60)
# los de pedir, el verde y el oro de la placa del procesador
ORDERS = (72, 176, 104)
GOLD = (206, 164, 60)


def fluid_machine(inputs, outputs, tanks, buckets=True, marks=False, orders=True):
    return ('forja', 6, INPUTS[:inputs] + OUTPUTS[:outputs] + UPGRADES + tanks + (BUCKETS if tanks and buckets else []), {},
            [22, 45, 47, 49, 51, 53] + ([31] if marks else []) + ([46, 52] if orders else []))


def band(m, color, im):
    """La banda de color de la primera fila y el filo del título."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([4, 17, m.W - 5, 33], fill=color, outline=m.OUT)
    d.line([(5, 18), (m.W - 6, 18)], fill=m.mix(color, (255, 255, 255), 0.45))
    d.line([(5, 32), (m.W - 6, 32)], fill=m.mix(color, m.INK, 0.4))
    for x in (10, m.W - 11):
        m.bolt(d, x, 25, m.PLATE)
    d.rectangle([5, 5, 6, 14], fill=color)
    return d


def arrow(m, d, slot, color):
    x, y = m.center(slot)
    d.polygon([(x - 7, y - 2), (x, y - 2), (x, y - 6), (x + 7, y), (x, y + 6), (x, y + 2), (x - 7, y + 2)], fill=color,
              outline=m.OUT)


def tank(m, d, slot, color):
    """Marco de depósito, del color de la máquina."""
    x, y = m.slot_xy(slot)
    d.rectangle([x - 1, y - 1, x + 18, y + 18], outline=m.OUT)
    d.rectangle([x, y, x + 17, y + 17], outline=color)
    d.line([(x, y), (x + 17, y)], fill=m.mix(color, (255, 255, 255), 0.45))
    d.line([(x, y + 17), (x + 17, y + 17)], fill=m.mix(color, m.INK, 0.4))


def bucket(m, d, slot, full):
    """La silueta de un cubo en el hueco; lleno, con agua en la boca."""
    x, y = m.center(slot)
    dim, rim = (72, 77, 84), (100, 106, 114)
    d.polygon([(x - 6, y - 3), (x + 5, y - 3), (x + 2, y + 6), (x - 3, y + 6)], fill=dim, outline=rim)
    d.rectangle([x - 6, y - 5, x + 5, y - 2], fill=(74, 108, 150) if full else (30, 32, 36), outline=rim)
    if full:
        d.line([(x - 4, y - 4), (x + 1, y - 4)], fill=(110, 150, 196))


def wet(m, color, tanks, im, buckets=True):
    """La máquina con sus depósitos y el tubo que los une a cada lado."""
    machine(m, color, im)
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    pipe, light = m.mix(color, m.INK, 0.45), m.mix(color, (255, 255, 255), 0.15)
    runs = [(slot, 30) for slot in tanks if slot < 31] + [(slot, 32) for slot in tanks if slot > 31]
    for slot, mid in runs:  # del depósito al centro, y de ahí al progreso
        (x0, y), (x1, _) = m.center(slot), m.center(31)
        a, b = sorted((x0, x1))
        d.rectangle([a, y - 2, b, y + 1], fill=pipe, outline=m.OUT)
        d.line([(a + 1, y - 1), (b - 1, y - 1)], fill=light)
    x, y = m.center(31)
    d.rectangle([x - 2, y - 8, x + 1, y + 1], fill=pipe, outline=m.OUT)
    d.rectangle([x - 3, y - 3, x + 2, y + 2], fill=light, outline=m.OUT)
    for slot in tanks:
        sx, sy = m.slot_xy(slot)
        d.rectangle([sx + 1, sy + 1, sx + 16, sy + 16], fill=m.SLOT_IN)
        tank(m, d, slot, color)
    if buckets:
        bucket(m, d, 42, True)
        bucket(m, d, 43, False)


def one_tank(m, color, im):
    """Un depósito entre sus dos cubos."""
    d = band(m, color, im)
    for slot in (12, 14):
        arrow(m, d, slot, color)
    tank(m, d, 13, color)
    bucket(m, d, 11, True)
    bucket(m, d, 15, False)


def hole(m, d, slot, color):
    """Un hueco sobre algo ya dibujado."""
    x, y = m.slot_xy(slot)
    d.rectangle([x + 1, y + 1, x + 16, y + 16], fill=m.SLOT_IN)
    tank(m, d, slot, color)


def fixed_tank(m, color, im):
    from PIL import ImageDraw
    one_tank(m, color, im)
    hole(m, ImageDraw.Draw(im), 4, color)


def valve(m, color, im):
    """Un tubo que entra azul por un lado y sale por el otro, cortado por la llave del centro."""
    d = band(m, color, im)
    (x0, y), (x1, _) = m.center(9), m.center(17)
    pipe = (47, 106, 168)
    d.rectangle([x0 - 8, y - 5, x1 + 8, y + 4], fill=pipe, outline=m.OUT)
    d.line([(x0 - 7, y - 4), (x1 + 7, y - 4)], fill=m.mix(pipe, (255, 255, 255), 0.45))
    for slot in (9, 12, 14, 17):
        x, _ = m.center(slot)
        d.rectangle([x - 2, y - 7, x + 1, y + 6], fill=(128, 132, 140), outline=m.OUT)
    x, _ = m.center(13)
    d.rectangle([x - 13, y - 11, x + 12, y + 10], fill=color, outline=m.OUT)
    d.line([(x - 12, y - 10), (x + 11, y - 10)], fill=m.mix(color, (255, 255, 255), 0.45))
    for slot in (10, 13, 15, 16):
        hole(m, d, slot, color)


def machine(m, color, im):
    """Encima del fondo: la banda de color, el filo del título y la flecha de las entradas a las salidas."""
    arrow(m, band(m, color, im), 13, color)


def plan(m, base, color, im):
    """Encima de lo de su máquina, tres bloques montados en la banda: de lejos se ve que es de las grandes."""
    base(im)
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    light, dark = m.mix(color, (255, 255, 255), 0.45), m.mix(color, m.INK, 0.4)
    for x, y in ((m.W // 2 - 8, 25), (m.W // 2, 25), (m.W // 2 - 4, 19)):
        d.rectangle([x, y, x + 7, y + 5], fill=light, outline=dark)


def detector(m, color, im):
    """Lo que cuenta, contra qué número y lo que ve: de izquierda a derecha."""
    d = band(m, color, im)
    for slot in (11, 13, 15):
        arrow(m, d, slot, color)


def pipe_end(m, color, im):
    """Las nueve marcas de siempre, con marco de su color; las dieciocho de la tarjeta y su hueco, en violeta."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([5, 5, 6, 14], fill=color)
    for slot in rng(9, 35) + [41]:
        tank(m, d, slot, color if slot < 18 else CARD if slot == 41 else m.mix(CARD, m.INK, 0.45))
    for a, b in ((1, 1), (5, 5), (7, 8)):  # lo que queda libre de la fila de arriba, de su color y sin las rayas de la familia
        (x0, y), (x1, _) = m.slot_xy(a), m.slot_xy(b)
        d.rectangle([x0 + 1, y - 2, x1 + (20 if b == 8 else 16), y + 18], fill=m.mix(color, m.INK, 0.6), outline=m.OUT)
        d.line([(x0 + 2, y - 1), (x1 + (19 if b == 8 else 15), y - 1)], fill=m.mix(color, m.INK, 0.2))
    arrow(m, d, 1, color)
    arrow(m, d, 5, color)


def network(m, im):
    """Un tramo de tubería entre los dos botones de página."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([5, 5, 6, 14], fill=PIPES)
    for a, b in ((46, 48), (50, 52)):
        (x0, y), (x1, _) = m.center(a), m.center(b)
        d.rectangle([x0 - 7, y - 3, x1 + 6, y + 2], fill=PIPES, outline=m.OUT)
        d.line([(x0 - 6, y - 2), (x1 + 5, y - 2)], fill=m.mix(PIPES, (255, 255, 255), 0.5))
        for x in (x0 - 8, (x0 + x1) // 2 - 1, x1 + 5):
            d.rectangle([x, y - 5, x + 2, y + 4], fill=(184, 134, 42), outline=m.OUT)


def waves(m, d, slot, color, out=True):
    """Tres ondas que salen (o llegan) de una antena."""
    x, y = m.center(slot)
    x += -7 if out else 6
    d.rectangle([x - 1, y - 2, x + 1, y + 1], fill=color, outline=m.OUT)
    for n in (5, 8, 11):
        d.arc([x - n, y - n, x + n, y + n], *((-40, 40) if out else (140, 220)), fill=color, width=2)


def crossing(m, color, bridge, im):
    """Los cuatro botones de lo que pasa sobre la banda, las marcas con su marco y, abajo, hacia dónde va."""
    d = band(m, color, im)
    for slot, kind in KINDS.items():
        hole(m, d, slot, kind)
    for slot in rng(9, 17):
        tank(m, d, slot, color)
    if bridge:
        arrow(m, d, 22, color)
    else:
        waves(m, d, 22, color)


def receiver(m, color, im):
    """De los que envían a lo que llegó."""
    d = band(m, color, im)
    waves(m, d, 11, color, out=False)
    arrow(m, d, 12, color)


def receivers(m, color, im):
    """Una antena a cada lado del botón de volver."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([5, 5, 6, 14], fill=color)
    waves(m, d, 47, color)
    waves(m, d, 51, color, out=False)


def indexer(m, color, im, chests=False):
    """Una lupa en el filo del título y, a los lados de los botones, el color de su modelo."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([5, 5, 6, 14], fill=color)
    light = m.mix(color, (255, 255, 255), 0.45)
    if chests:  # dos cofres vistos de frente, a los lados del botón de volver
        for slot in (47, 51):
            x, y = m.center(slot)
            d.rectangle([x - 7, y - 6, x + 6, y + 5], fill=(138, 96, 42), outline=m.OUT)
            d.line([(x - 6, y - 5), (x + 5, y - 5)], fill=(186, 136, 66))
            d.line([(x - 6, y - 1), (x + 5, y - 1)], fill=m.OUT)
            d.rectangle([x - 2, y - 3, x + 1, y + 1], fill=light, outline=m.OUT)
        return
    x, y = m.center(49)  # el botón de buscar: la lupa de sus caras
    d.ellipse([x - 7, y - 8, x + 3, y + 2], fill=m.mix(color, m.INK, 0.55), outline=m.OUT)
    d.ellipse([x - 6, y - 7, x + 2, y + 1], outline=(200, 208, 216))
    d.rectangle([x - 3, y - 4, x - 1, y - 2], fill=light)
    d.line([(x + 2, y + 1), (x + 6, y + 5)], fill=(216, 104, 28), width=3)


def chest(m, color, im):
    """El filo del título y un cofre en el hueco libre de la fila de botones."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([5, 5, 6, 14], fill=color)
    x, y = m.center(52)
    d.rectangle([x - 7, y - 6, x + 6, y + 5], fill=color, outline=m.OUT)
    d.line([(x - 6, y - 5), (x + 5, y - 5)], fill=m.mix(color, (255, 255, 255), 0.45))
    d.line([(x - 6, y - 1), (x + 5, y - 1)], fill=m.OUT)
    d.rectangle([x - 2, y - 3, x + 1, y + 1], fill=(206, 212, 220), outline=m.OUT)


def drawer(m, color, im):
    """Los cuatro compartimentos sobre la banda, cada uno con el tirador de su cajón."""
    d = band(m, color, im)
    for slot in (1, 3, 5, 7):
        hole(m, d, slot, color)
    for slot in (2, 4, 6):
        x, y = m.center(slot)
        d.rectangle([x - 5, y - 2, x + 4, y + 1], fill=(206, 212, 220), outline=m.OUT)


def trash_item(m, color, im):
    """Una franja de aviso entre lo que se mete y las marcas, y un aspa a cada lado del botón de borrar."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([5, 5, 6, 14], fill=color)
    (x0, y), (x1, _) = m.slot_xy(18), m.slot_xy(26)
    d.rectangle([x0, y + 3, x1 + 17, y + 14], fill=(30, 32, 36), outline=m.OUT)
    for x in range(x0 + 1, x1 + 12, 12):
        d.polygon([(x + 5, y + 4), (x + 10, y + 4), (x + 5, y + 13), (x, y + 13)], fill=(230, 180, 34))
    for slot in rng(27, 35):
        tank(m, d, slot, color)
    for slot in (39, 41):
        aspa(m, d, slot, color)


def aspa(m, d, slot, color):
    x, y = m.center(slot)
    for a, b in (((x - 5, y - 5), (x + 4, y + 4)), ((x - 5, y + 4), (x + 4, y - 5))):
        d.line([a, b], fill=m.OUT, width=5)
        d.line([a, b], fill=color, width=3)


def trash(m, color, im):
    """Lo que llega por los dos lados y lo que se borra, en el centro."""
    d = band(m, color, im)
    arrow(m, d, 11, color)
    aspa(m, d, 12, color)
    aspa(m, d, 14, color)
    x, y = m.center(15)
    d.polygon([(x + 6, y - 2), (x - 1, y - 2), (x - 1, y - 6), (x - 8, y), (x - 1, y + 6), (x - 1, y + 2), (x + 6, y + 2)], fill=color, outline=m.OUT)
    tank(m, d, 13, color)


def xp_tank(m, color, im):
    """El depósito entre orbes de experiencia, cada vez más grandes hacia él."""
    d = band(m, color, im)
    for slot, r in ((10, 2), (11, 4), (12, 5), (14, 5), (15, 4), (16, 2)):
        x, y = m.center(slot)
        d.ellipse([x - r, y - r, x + r, y + r], fill=color, outline=m.OUT)
        d.ellipse([x - r // 2 - 1, y - r // 2 - 1, x, y], fill=m.mix(color, (255, 255, 255), 0.6))
    tank(m, d, 13, color)


def drive(m, color, im):
    """Los ocho huecos en su bastidor y, entre ellos y el total, un hilo de luz."""
    d = band(m, color, im)
    for slot in (1, 2, 3, 4, 10, 11, 12, 13):
        hole(m, d, slot, color)
    for slot in (5, 14):
        x, y = m.center(slot)
        d.rectangle([x - 8, y - 1, x + 7, y], fill=color, outline=m.OUT)
    for slot in (7, 8, 16, 17):  # rejilla
        x, y = m.center(slot)
        for k in (-5, -1, 3):
            d.rectangle([x - 6, y + k, x + 5, y + k + 1], fill=m.mix(color, m.INK, 0.5), outline=m.OUT)


def circuit(m, color, slots, im):
    """El filo del título y, en los huecos libres de los botones, una pista de la placa del procesador con su chip."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([5, 5, 6, 14], fill=color)
    for slot in slots:
        x, y = m.center(slot)
        d.line([(x - 8, y), (x + 7, y)], fill=GOLD)
        for k in (-3, 2):
            d.line([(x + k, y - 7), (x + k, y + 6)], fill=GOLD)
        d.rectangle([x - 5, y - 5, x + 4, y + 4], fill=m.mix(color, m.INK, 0.6), outline=m.OUT)
        d.rectangle([x - 2, y - 2, x + 1, y + 1], fill=color)


def people(m, color, im):
    """Cada fila, una persona: su cara, lo que puede y el aspa de quitarla."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(im)
    d.rectangle([5, 5, 6, 14], fill=color)
    for slot in (0, 2, 8):  # la primera fila, lisa como las demás
        x, y = m.slot_xy(slot)
        left, right = x - (4 if slot == 0 else 1), x + (21 if slot == 8 else 17)
        im.paste(im.crop((left, y + 17, right, y + 35)), (left, y - 1))
    for row in range(5):
        tank(m, d, row * 9 + 1, color)
        aspa(m, d, row * 9 + 8, TRASH)
        x, y = m.center(row * 9)
        d.ellipse([x - 3, y - 6, x + 2, y - 1], fill=color, outline=m.OUT)
        d.rectangle([x - 5, y + 1, x + 4, y + 5], fill=color, outline=m.OUT)


def monitor(m, color, im):
    """De lo que se cuenta a la cifra, y de la cifra a la señal."""
    d = band(m, color, im)
    for slot in (11, 13, 15):
        arrow(m, d, slot, IN if slot > 11 else color)
    tank(m, d, 10, color)


def pattern(m, im):
    """La flecha del patrón a lo que se fabrica."""
    from PIL import ImageDraw
    arrow(m, ImageDraw.Draw(im), 22, (240, 158, 46))


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2), encoding='utf-8')


def main(maquinas, preview_dir):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image
    menus = {k: (v, OUT, partial(pattern, m) if k == 'pattern' else lambda im: None) for k, v in MENUS.items()}
    menus.update({f'machine_{k}': (MACHINE, OUT_MACHINES, partial(machine, m, color)) for k, color in MACHINES.items()})
    menus['machine_generic'] = (MACHINE, OUT, partial(machine, m, GENERIC))
    fluids = {f'machine_{k}': (fluid_machine(i, o, tanks), OUT_MACHINES, partial(wet, m, color, tanks))
              for k, (color, i, o, tanks) in FLUID_MACHINES.items()}
    late = {f'machine_{k}': (fluid_machine(i, o, tanks), OUT_MACHINES, partial(wet, m, color, tanks) if tanks else partial(machine, m, color))
            for k, (color, i, o, tanks) in LATE_MACHINES.items()}
    fluids['machine_generic_fluid'] = (fluid_machine(3, 6, TANKS), OUT, partial(wet, m, GENERIC, TANKS))
    fluids.update({k: (FLUID_DEVICE, OUT, partial(one_tank, m, color)) for k, color in FLUID_DEVICES.items()})
    fluids['tank_generic'] = (TANK, OUT, partial(fixed_tank, m, TANK_COLOR))
    menus.update(fluids)
    menus.update(late)
    inside = {f'machine_{k}': (fluid_machine(i, o, tanks, k not in XP_MACHINES, marks, k in ('brewery_auto', 'block_generator')), OUT_MACHINES,
                               partial(wet, m, color, tanks, buckets=k not in XP_MACHINES) if tanks else partial(machine, m, color))
              for k, (color, i, o, tanks, marks) in INSIDE_MACHINES.items()}
    inside.update({k: menus[k] for k in ('pattern', 'sorter')})
    menus.update(inside)
    world = {}
    for k, (color, i, o, tanks, marks, front) in WORLD_MACHINES.items():
        kind, rows, content, icons, slots = fluid_machine(i, o, tanks, False, marks, False)
        world[f'machine_{k}'] = ((kind, rows, content, icons, slots + ([48] if front else []) + [50]), OUT_MACHINES,
                                 partial(wet, m, color, tanks, buckets=False) if tanks else partial(machine, m, color))
    world['detector'] = (MENUS['detector'], OUT, partial(detector, m, GENERIC))
    world['machine_industrial_detector'] = (MENUS['detector'], OUT_MACHINES, partial(detector, m, DETECTOR))
    world['filter'] = menus['filter']
    menus.update(world)
    big = {}
    for k, (color, i, o, tanks) in BIG_MACHINES.items():
        kind, rows, content, icons, slots = fluid_machine(i, o, tanks)
        big[f'machine_{k}'] = ((kind, rows, content, icons, slots + [48]), OUT_MACHINES,
                               partial(plan, m, partial(wet, m, color, tanks) if tanks else partial(machine, m, color), color))
    menus.update(big)
    pipes = {k: (('forja', 6, rng(9, 35), {}, [0, 2, 3, 4, 6, 36, 41, 43, 44, 45, 47, 49, 53] + own), OUT_TRANSPORT, partial(pipe_end, m, color))
             for k, (color, own) in ENDS.items()}
    pipes['pipe_network'] = (('forja', 6, rng(0, 44), {}, [45, 49, 53]), OUT_TRANSPORT, partial(network, m))
    menus.update(pipes)
    conduits = {'valve': (VALVE, OUT_TRANSPORT, partial(valve, m, VALVE_COLOR)), 'tank_generic': menus['tank_generic']}
    menus.update(conduits)
    kind, rows, content, icons, slots = CROSSING
    links = {'crossing_link': ((kind, rows, content, icons, slots + [26]), OUT_TRANSPORT, partial(crossing, m, LINK, False)),
             'crossing_bridge': (CROSSING, OUT_TRANSPORT, partial(crossing, m, BRIDGE, True)),
             'receiver': (('forja', 3, [], {}, [10, 13, 16, 20, 22, 26]), OUT_TRANSPORT, partial(receiver, m, RECEIVER)),
             'receivers': (('forja', 6, rng(0, 44), {}, [45, 49, 53]), OUT_TRANSPORT, partial(receivers, m, LINK))}
    menus.update(links)
    index = {'indexer': (('forja', 6, rng(0, 44), {}, [45, 47, 49, 50, 51, 53]), OUT_TRANSPORT, partial(indexer, m, INDEXER)),
             'indexer_chests': (('forja', 6, rng(0, 44), {}, [45, 49, 53]), OUT_TRANSPORT, partial(indexer, m, INDEXER, chests=True))}
    menus.update(index)
    stores = {'chest': (('forja', 6, rng(0, 44), {}, rng(45, 51) + [53]), OUT_STORAGE, partial(chest, m, CHEST)),
              'drawer': (('forja', 3, [], {}, [1, 3, 5, 7, 10, 12, 14, 16, 20, 22, 26]), OUT_STORAGE, partial(drawer, m, DRAWER)),
              'drawer_controller': (index['indexer'][0], OUT_STORAGE, partial(indexer, m, CONTROLLER)),
              'trash_item': (('forja', 5, rng(0, 17) + rng(27, 35), {}, [36, 38, 40, 44]), OUT_STORAGE, partial(trash_item, m, TRASH)),
              'trash': (('forja', 3, [13], {}, [18, 20, 26]), OUT_STORAGE, partial(trash, m, TRASH)),
              'machine_tank_xp': (('forja', 3, [13], {}, [18, 20, 22, 24, 26]), OUT_STORAGE, partial(xp_tank, m, XP))}
    menus.update(stores)
    disks = {'drive': (('forja', 3, [1, 2, 3, 4, 10, 11, 12, 13], {}, [6, 15, 18, 19, 20, 22, 23, 26]), OUT_STORAGE, partial(drive, m, DISKS)),
             'terminal': (('forja', 6, rng(0, 44), {}, rng(45, 53)), OUT_STORAGE, partial(indexer, m, DISKS)),
             'people': (('forja', 6, [], {}, [r * 9 + c for r in range(5) for c in (1, 3, 4, 5, 6, 7)] + [45, 46, 49, 53]), OUT_STORAGE, partial(people, m, DISKS)),
             'monitor': (('forja', 3, [10], {}, [12, 14, 16, 20, 22, 26]), OUT_STORAGE, partial(monitor, m, DISKS))}
    menus.update(disks)
    orders = {k: (('forja', 6, rng(0, 44), {}, own), OUT_STORAGE, partial(circuit, m, ORDERS, [x for x in rng(45, 53) if x not in own]))
              for k, own in {'craftables': [45, 46, 49, 52, 53], 'plan': rng(45, 53), 'ways': [46, 49], 'orders': [46], 'processor': rng(45, 53)}.items()}
    menus.update(orders)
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
    for phase, own in (('fase4', menus.keys() - fluids.keys() - late.keys() - inside.keys() - world.keys() - big.keys() - pipes.keys() - links.keys() - index.keys() - stores.keys() - disks.keys() - orders.keys() - {'valve'}), ('fase4b2', fluids.keys()),
                       ('fase4c2', late.keys()), ('fase4d1', inside.keys()), ('fase4d2', world.keys()), ('fase4e', big.keys()),
                       ('fase5a', pipes.keys()), ('fase5b', conduits.keys()), ('fase5c', links.keys()), ('fase5d', index.keys()), ('fase6a', stores.keys()), ('fase6b', disks.keys()), ('fase6c', orders.keys() | {'terminal', 'people'})):
        preview([x for x in images if x[0] in own], Path(preview_dir) / phase / 'menus.png')
    print(f'fondos: {len(images)} menús e invisible en {OUT}, {OUT_MACHINES}, {OUT_TRANSPORT} y {OUT_STORAGE}')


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
         sys.argv[2] if len(sys.argv) > 2 else 'E:/Dev/RPGRoll/docs/utilities/arte')
