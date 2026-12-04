"""
Arte de los fluidos de la base de RPGRoll-Utilities (Fase 4B-2): los tres tanques, la bomba y el generador de combustión,
los respaldos tank_generic y pump_generic de los bloques sin arte propio (todos con su _on) y el icono de los depósitos
en los menús (fluid y fluid_empty). Desde la raíz del repo, y siempre después de fase2/construir.py, que borra el pack:

    python utilities/art/fase4b/fluidos.py [carpeta de vistas previas]

Usa las piezas y los materiales de las máquinas (utilities-machines/art/maquinas.py). Un tanque está encendido cuando
tiene algo dentro: el líquido es de un azul pálido, porque el modelo no sabe cuál es. El del icono sí: es gris y toma el
color de custom_model_data (FluidIcons). Los cuatro lados son iguales y nada sale de la planta del bloque por arriba.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', '..', '..', 'utilities-machines', 'art'))
sys.dont_write_bytecode = True

import maquinas  # noqa: E402
from maquinas import *  # noqa: E402,F403
from maquinas import (ALL, AUTHOR, CORNERS, NAMESPACE, TITLE, collar, frame, glazed, lamp, machine, octo,  # noqa: E402,F401
                      rod, sides, slab)
from energia import valve_wheel  # noqa: E402
from mcmodel.paint import png_bytes, scale_img, sheet  # noqa: E402

MODULE = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(MODULE, 'build', 'arte-fase4b2')
PACK = os.path.join(MODULE, 'src', 'main', 'resources', 'resourcepack')

mat('tank_on', 'liquid', ramp('#2a5a78', '#74b4d2', '#eafaff'), glow=5, animate=True)

# ================================================================ bloques


def wheel(r, y):
    """Volante de válvula en el centro, con las piezas que se cruzan de distinto grosor para que no parpadeen."""
    parts = valve_wheel(8, 8, r, y=y)
    for p in parts[2::2]:
        p.frm[1] += 0.05
        p.to[1] -= 0.05
    return parts


def tank_basic(on):
    """Tonel de nogal con flejes de cobre y una ventana estrecha en cada lado."""
    face = ('walnut', [(6, 3, 10, 13, 'tank_on' if on else 'empty')])
    body = shell('copper', {**sides(face), 'up': 'walnut_end', 'down': 'walnut_end'})

    def front():
        out = glazed(6, 3, 10, 13, 'copper')
        out += [rel('strap', u, v, 3.0, 1.2, 0.5, 'iron') for u in (3.7, 12.3) for v in (4.6, 11.4)]
        out += bolts([(u, v) for u in (3.4, 12.6) for v in (4.6, 11.4)], d=0.8, s=0.7)
        return out + [rel('mark', 10.8, v, 1.0, 0.4, 1.02, 'brass') for v in (5.5, 8.0, 10.5)]

    parts = around(ALL, front) + corners('foot', 0.4, 2.3, 0.1, 2.0, 'iron')
    parts += [slab('lid', 8, 16, 8, 12, 0.8, 12, 'copper'), slab('lid', 8, 16.8, 8, 8, 0.7, 8, 'walnut')]
    parts += [box('handle', (8, 18.6, 8), (4.4, 0.7, 0.9), 'iron')]
    return body, parts + [slab('handle_post', x, 17.5, 8, 0.8, 0.8, 0.7, 'iron') for x in (6.3, 9.7)]


def tank_industrial(on):
    """Depósito de acero pavonado con esquinas de latón, dos ventanas por lado y manómetro."""
    fluid = 'tank_on' if on else 'empty'
    face = ('black_plate', [(3, 3, 6, 13, fluid), (10, 3, 13, 13, fluid)])
    body = shell('brass_trim', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        out = glazed(3, 3, 6, 13, 'brass', 0.7) + glazed(10, 3, 13, 13, 'brass', 0.7)
        out += [rel('spine', 8, 8, 1.6, 11, 0.5, 'iron')] + unstick(octo('gauge_rim', 8, 9.6, 2.5, 0.85, 'brass'))
        out += [rel('gauge', 8, 9.6, 1.5, 1.5, 0.95, 'cream_lit' if on else 'cream'),
                rel('needle', 8, 9.8, 0.4, 1.0, 1.03, 'needle', a=-30 if on else 40)]
        return out + [rel('tap', 8, 4.2, 1.4, 1.8, 0.95, 'copper'), rel('tap_handle', 8, 5.6, 2.4, 0.7, 0.8, 'red_wire')]

    parts = around(ALL, front) + corners('armor', 0.6, 2.4, 0.1, 2.6, 'black_steel') + corners('armor', 0.6, 2.4, 13.4, 16.2, 'black_steel')
    parts += [slab('dome', 8, 16, 8, 12.4, 0.9, 12.4, 'brass'), slab('dome', 8, 16.9, 8, 9.6, 0.9, 9.6, 'black_steel')]
    return body, parts + wheel(2.6, 17.8)


def tank_advanced(on):
    """Tanque avanzado: jaula de latón pulido y vidrio casi entero, con un anillo de éter arriba."""
    face = ('polished_engraved', [(3, 3, 13, 13, 'tank_on' if on else 'empty')])
    body = shell('polished', {**sides(face), 'up': 'polished_engraved', 'down': 'polished_engraved'})

    def front():
        out = glazed(3, 3, 13, 13, 'brass')
        out += [rel('bar', u, 8, 0.6, 10, 0.8, 'polished') for u in (6.3, 9.7)] + [rel('band', 8, 8, 10.2, 0.8, 0.9, 'polished')]
        return out + [rel('seal', 8, 8, 2.2, 2.2, 0.97, 'brass'), rel('seal_gem', 8, 8, 1.2, 1.2, 1.04, 'aether_gem' if on else 'bulb_off')]

    parts = around(ALL, front) + corners('corner', 0.5, 2.0, 0.1, 2.6, 'brass') + corners('corner', 0.5, 2.0, 13.4, 16.2, 'brass')
    parts += [slab('plate', 8, 16, 8, 12.4, 0.7, 12.4, 'polished')] + collar('ring', (8, 8), 5.4, 1.2, 16.7, 18.0, 'brass')
    parts += [slab('ether', 8, 16.7, 8, 8.2, 0.7, 8.2, 'aether' if on else 'empty'), slab('core', 8, 17.3, 8, 3.4, 1.2, 3.4, 'polished')]
    return body, parts + [slab('terminal', 2.6 + 10.8 * i, 16.7, 2.6 + 10.8 * k, 1.2, 1.4, 1.2, 'copper') for i, k in CORNERS]


def tank_generic(on):
    """Respaldo del tanque: la carcasa de machine_generic con una ventana de nivel."""
    face = ('iron_plate', [(5, 3, 11, 13, 'tank_on' if on else 'empty')])
    body = shell('copper', {**sides(face), 'up': 'iron_plate', 'down': 'black_plate'})

    def front():
        out = glazed(5, 3, 11, 13, 'copper') + [rel('bar', 8, v, 6, 0.6, 0.8, 'iron') for v in (6.3, 9.7)]
        return out + bolts([(u, v) for u in (3.0, 13.0) for v in (3.0, 13.0)], d=0.6, s=0.7)

    parts = around(ALL, front) + corners('foot', 0.4, 2.3, 0.1, 2.2, 'iron')
    parts += [slab('cap', 8, 16, 8, 12, 1.2, 12, 'iron_plate'), slab('cap_band', 8, 16.4, 8, 12.4, 0.5, 12.4, 'copper')]
    return body, parts + collar('mouth', (8, 8), 2.6, 0.8, 17.2, 18.2, 'brass') + [slab('mouth_dark', 8, 17.2, 8, 3.6, 0.3, 3.6, 'dark')]


def pump(on):
    """Bomba: cilindro de émbolo con su mirilla entre dos tuberías; arriba, motor, balancín y la columna de salida."""
    water = 'water_on' if on else 'empty'
    face = ('black_plate', [(6, 4, 10, 10, water)])
    body = shell('brass_trim', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        out = glazed(6, 4, 10, 10, 'brass')
        out += [rel('piston', 8, 8.6 if on else 5.6, 4, 1.2, 0.45, 'steel'), rel('rod', 8, 12.0, 1.1, 2.6, 0.7, 'rivet'),
                rel('gland', 8, 11.3, 2.6, 0.8, 0.97, 'steel')]
        for u in (3.6, 12.4):
            out += [rel('pipe', u, 7.6, 1.8, 11.2, 0.75, 'blue')] + [rel('flange', u, v, 2.6, 0.8, 0.95, 'brass') for v in (3.2, 8.0, 12.6)]
        return out + [rel('base', 8, 2.2, 6.6, 0.9, 0.8, 'iron')] + lamp(8, 14.5, on)

    parts = around(ALL, front) + corners('foot', 0.5, 2.3, 0.1, 2.2, 'black_steel')
    parts += [slab('deck', 8, 16, 8, 14, 0.8, 14, 'iron')]
    # Cilindro, motor y, entre los dos, el balancín: en marcha, con el émbolo arriba
    tilt, left, right = (-22.5, 23.9, 20.5) if on else (22.5, 20.5, 23.9)
    parts += rod('cylinder', 3.8, 8, 16.8, 18.6, 2.0, 'blue') + [slab('cylinder_cap', 3.8, 18.6, 8, 3.2, 0.7, 3.2, 'brass')]
    parts += [slab('motor', 12.2, 16.8, 8, 4.4, 2.2, 7.0, 'steel'), slab('motor_band', 12.2, 17.5, 8, 4.7, 0.7, 7.3, 'copper')]
    parts += [slab('ram', 3.9, 19.3, 8, 0.9, left - 19.3, 0.9, 'rivet'), slab('crank', 12.1, 19.0, 8, 0.9, right - 19.0, 0.9, 'rivet')]
    parts += [slab('post', 8, 16.8, z, 2.0, 6.0, 0.9, 'black_steel') for z in (6.2, 9.8)]
    parts += [box('axle', (8, 22.0, 8), (1.2, 1.2, 5.4), 'rivet'), box('beam', (8, 22.2, 8), (12.0, 1.4, 1.8), 'brass', r=(0, 0, tilt))]
    # La columna de salida
    parts += [slab('riser', 8, 16.8, 2.8, 1.8, 3.6, 1.8, 'blue'), slab('riser_cap', 8, 20.4, 2.8, 2.6, 0.8, 2.6, 'brass'),
              slab('riser', 8, 16.8, 13.2, 1.8, 3.6, 1.8, 'blue'), slab('riser_cap', 8, 20.4, 13.2, 2.6, 0.8, 2.6, 'brass')]
    return body, parts


def pump_generic(on):
    """Respaldo de la bomba: la carcasa de machine_generic con la mirilla redonda y el volante."""
    face = ('iron_plate', [(5, 4, 11, 10, 'water_on' if on else 'empty')])
    body = shell('copper', {**sides(face), 'up': 'iron_plate', 'down': 'black_plate'})

    def front():
        out = glazed(5, 4, 11, 10, 'copper')
        out += [rel('vane', 8, 7, 5.6, 0.9, 0.5, 'steel', a=45 if on else 0), rel('vane', 8, 7, 0.9, 5.6, 0.45, 'steel', a=45 if on else 0),
                rel('vane_hub', 8, 7, 1.6, 1.6, 0.6, 'brass')]
        return out + [rel('pipe', u, 8, 1.5, 11.6, 0.7, 'copper') for u in (3.0, 13.0)] + lamp(8, 13.0, on)

    parts = around(ALL, front) + corners('foot', 0.4, 1.9, 0.1, 2.0, 'iron')
    parts += [slab('cap', 8, 16, 8, 12, 1.0, 12, 'iron_plate')] + rod('stem', 8, 8, 17.0, 20.4, 1.6, 'copper')
    return body, parts + [slab('stem_band', 8, 18.0, 8, 3.8, 0.7, 3.8, 'brass')] + [slab('stem_cap', 8, 20.4, 8, 2.8, 0.5, 2.8, 'brass')] + wheel(3.0, 20.9)


def gen_combustion(on):
    """Generador de combustión: motor en V con aletas, la cámara a la vista, dos escapes y el volante."""
    fire, fuel = ('fire', 'fuel_on') if on else ('soot', 'empty')
    face = ('black_plate', [(4, 8, 12, 12, fire), (6, 3, 10, 5, fuel)])
    body = shell('brass_trim', {**sides(face), 'up': 'black_plate', 'down': 'black_plate'})

    def front():
        out = frame('chamber', 4, 8, 12, 12, 0.8, 0.9, 'brass') + [rel('grate', u, 10, 0.6, 4, 0.7, 'black_steel') for u in (6.0, 10.0)]
        out += [rel('piston', 8, 10.4 if on else 9.2, 2.4, 1.8, 0.8, 'steel'), rel('rod', 8, 8.6 if not on else 8.8, 0.9, 1.2, 0.6, 'rivet')]
        out += glazed(6, 3, 10, 5, 'copper', 0.7) + [rel('fuel_pipe', u, 5.4, 1.1, 5.0, 0.6, 'copper') for u in (3.6, 12.4)]
        return out + [rel('clamp', u, 4.6, 1.9, 0.7, 0.8, 'iron') for u in (3.6, 12.4)] + lamp(8, 14.1, on)

    parts = around(ALL, front) + corners('armor', 0.5, 2.3, 0.1, 2.4, 'black_steel') + [slab('crankcase', 8, 16, 8, 13.6, 1.2, 10.0, 'iron')]
    for x, a in ((4.8, 22.5), (11.2, -22.5)):  # los dos cilindros, con sus aletas
        for name, w, y0, y1, d, m in (('cylinder', 3.0, 16.7, 22.1, 4.6, 'steel'), ('fin', 4.2, 18.2, 18.8, 5.8, 'black_steel'),
                                      ('fin', 4.2, 19.5, 20.1, 5.8, 'black_steel'), ('fin', 4.2, 20.8, 21.4, 5.8, 'black_steel'),
                                      ('head', 3.6, 22.0, 22.9, 5.2, 'brass')):
            parts.append(Part(name, (x - w / 2, y0, 8 - d / 2), (x + w / 2, y1, 8 + d / 2), m, r=(0, 0, a), origin=(x, 17, 8)))
    for x, z in ((8, 2.4), (8, 13.6)):  # escapes
        parts += rod('exhaust', x, z, 16, 23.4, 1.0, 'copper') + collar('exhaust_lip', (x, z), 1.5, 0.6, 23.4, 24.2, 'iron')
        parts += [slab('exhaust_mouth', x, 23.4, z, 1.8, 0.4, 1.8, fire)]
    parts += [slab('belt', 8, 17.2, 8, 1.6, 2.4, 6.0, 'copper'), slab('belt_cap', 8, 19.6, 8, 2.2, 0.6, 3.0, 'brass')]
    return body, parts


BLOCKS = ((tank_basic, 'Tanque básico'), (tank_industrial, 'Tanque industrial'), (tank_advanced, 'Tanque avanzado'),
          (tank_generic, 'Tanque'), (pump, 'Bomba'), (pump_generic, 'Bomba'), (gen_combustion, 'Generador de combustión'))


def models():
    return [machine(make, on, name) for make, name in BLOCKS for on in (False, True)]


# ================================================================ icono del depósito: ítem plano de 16 x 16

# Frasco de vidrio con tapa y pie de latón. B = latón, b = su sombra, g = canto del vidrio, * = brillo, f = dentro.
ICON = ('................',
        '....bBBBBBBb....',
        '....bBBBBBBb....',
        '...bBBBBBBBBb...',
        '...gffffffffg...',
        '..gf*fffffffgg..',
        '..gf*ffffffffg..',
        '..gf*ffffffffg..',
        '..gffffffffffg..',
        '..gffffffffffg..',
        '..gffffffffffg..',
        '..gfffffffff*g..',
        '..ggffffffffgg..',
        '..bBBBBBBBBBBb..',
        '..bBBBBBBBBBBb..',
        '................')
GLASS = {'B': (222, 178, 74, 255), 'b': (120, 82, 22, 255), 'g': (150, 188, 196, 255), '*': (255, 255, 255, 200)}


def icon_layers():
    """El líquido, en grises para teñirlo (capa 0), el frasco (capa 1) y el fondo del frasco vacío."""
    glass = [[GLASS.get(c, (0, 0, 0, 0)) for c in row] for row in ICON]
    for x in range(5, 11):  # el brillo de los dos flejes
        for y in (2, 13):
            glass[y][x] = (255, 232, 150, 255)
    fluid, empty = [], []
    for y, row in enumerate(ICON):
        line, dark = [], []
        for x, c in enumerate(row):
            inside = c in 'f*'
            # La superficie, una onda clara debajo y el fondo algo más oscuro: el tinte multiplica.
            v = 255 if y == 5 else 236 - 9 * (y - 6) + (14 if (x + 2 * y) % 7 == 0 else 0)
            line.append((v, v, v, 255) if inside and y >= 5 else (0, 0, 0, 0))
            dark.append((28, 38, 42, 255) if inside else (0, 0, 0, 0))
        fluid.append(line)
        empty.append(dark)
    return fluid, glass, empty


def tinted(px, color):
    return [[tuple(c * k // 255 for c, k in zip(p[:3], color)) + (p[3],) for p in row] for row in px]


def over(*layers):
    out = [list(row) for row in layers[0]]
    for px in layers[1:]:
        for y, row in enumerate(px):
            for x, p in enumerate(row):
                if p[3]:
                    q, a = out[y][x], p[3] / 255.0
                    out[y][x] = tuple(int(round(c * a + d * (1 - a))) for c, d in zip(p[:3], q[:3])) + (max(p[3], q[3]),)
    return out


def write(path, data):
    path = os.path.join(PACK, 'assets', NAMESPACE, *path.split('/'))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:
        f.write(data if isinstance(data, bytes) else (json.dumps(data, indent=1) + '\n').encode('utf-8'))


def icons(target):
    """Los dos ítems del depósito y una vista previa con los colores de fluids.yml."""
    fluid, glass, empty = icon_layers()
    for name, px in (('fluid', fluid), ('fluid_glass', glass), ('fluid_empty', empty)):
        write('textures/item/%s.png' % name, png_bytes(px))
    for name in ('fluid', 'fluid_empty'):
        write('models/item/%s.json' % name, {'parent': 'minecraft:item/generated', 'textures': {
            'layer0': '%s:item/%s' % (NAMESPACE, name), 'layer1': '%s:item/fluid_glass' % NAMESPACE}})
    model = {'type': 'minecraft:model', 'model': NAMESPACE + ':item/fluid'}
    write('items/fluid.json', {'model': {**model, 'tints': [
        {'type': 'minecraft:custom_model_data', 'index': 0, 'default': 0x808080}]}})
    write('items/fluid_empty.json', {'model': {**model, 'model': NAMESPACE + ':item/fluid_empty'}})
    with open(os.path.join(MODULE, 'src', 'main', 'resources', 'fluids.yml'), encoding='utf-8') as f:
        colors = [line.split('"#')[1][:6] for line in f if line.strip().startswith('color: "#')]
    shown = [over(empty, glass)] + [over(tinted(fluid, bytes.fromhex(c)), glass) for c in colors]
    with open(os.path.join(target, 'fluidos_iconos.png'), 'wb') as f:
        f.write(png_bytes(sheet([scale_img(px, 8) for px in shown], cols=len(shown))))


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase4b2'
    items = models()
    for item in items:
        maquinas.mesas.check(item)
    maquinas.mesas.build(items, __file__, OUT, PACK)
    maquinas.mesas.previews(items, target, 'bloques')
    icons(target)
    print('Vistas previas: %d modelos en %s' % (len(items), target))
