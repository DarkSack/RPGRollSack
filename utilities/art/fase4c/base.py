"""
Arte de la Fase 4C-1 de RPGRoll-Utilities (niveles 4 y 5 en la base): spec para la skill minecraft-models y su
constructor. Desde la raíz del repo:

    python utilities/art/fase4c/base.py [carpeta de vistas previas]

Hace los cables T4 y T5, los acumuladores cuántico (T4) y estabilizado (T5), la mesa cuántica (T4) y los 14 materiales
de la 4C. Usa los materiales, pintores y piezas de fase2/energia.py y fase3/mesas.py, y copia al pack embebido solo
sus propios archivos: no hay que volver a correr fase2/construir.py, que borra el pack entero.

Estilo por nivel (diseño general), sobre la base steampunk de T1-T3:
    T4  acero del vacío casi negro con luz violeta: energía cuántica en ventanas, vetas y gemas
    T5  piedra de runas con glifos dorados y cristales estabilizados, blancos y dorados

Cada cable queda, como los de la Fase 2, en un solo items/energy_cable_t<n>.json compuesto (cable_definition).
Las vistas previas van por defecto a utilities/build/vistas-4c1 (no se copian al pack).
"""
import json
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'fase2'))
sys.path.insert(0, os.path.join(HERE, '..', 'fase3'))
sys.dont_write_bytecode = True

import construir  # noqa: E402
import energia  # noqa: E402
import mesas  # noqa: E402
from construir import MODULE, NS, PACK, SKILL, cable_definition, views  # noqa: E402
from energia import (ARMS, AUTHOR, DENSITY, M, NAMESPACE, TITLE, _arm_box, _pipe, bolts, cage, copy_part,  # noqa: E402,F401
                     device, flat_item, ingot, mat, obj_item, on_side, processor, rel, shell, sides)
from mcmodel import *  # noqa: E402,F403
from mcmodel.paint import png_bytes, sheet  # noqa: E402
from mcmodel.render import render  # noqa: E402

OUT = os.path.join(MODULE, 'build', 'arte-fase4c1')
PREVIEWS = sys.argv[1] if __name__ == '__main__' and len(sys.argv) > 1 else os.path.join(MODULE, 'build', 'vistas-4c1')

# ================================================================ materiales T4 y T5

VIOLET = ramp('#12042a', '#7a34ff', '#efe0ff')
GOLD_LIGHT = ramp('#2a2000', '#ffd860', '#ffffff')

mat('void_metal', 'metal', ramp('#040507', '#161a22', '#3a4252'))
mat('void_plate', 'plate', ramp('#040507', '#121620', '#2c3240'), panel=8)
mat('void_engraved', 'engraved', ramp('#040507', '#121620', '#2c3240'))
mat('quantum', 'energy', VIOLET, glow=14, cycles=1.0)
mat('quantum_gem', 'gem', VIOLET, pulse=True, glow=12)
mat('quantum_crystal', 'crystal', VIOLET, glow=13)
mat('quantum_orb', 'orb', VIOLET, glow=13)
mat('quantum_glass', 'glass', ramp('#1a1030', '#6a58a0', '#e0d8ff'))
mat('rune_stone', 'rune', ramp('#05040a', '#181226', '#342a48'), energy=ramp('#3a2a00', '#ffc838', '#fffbe0'), glow=5)
mat('obsidian', 'skin', ramp('#05040a', '#140f20', '#2e2440'), cell=2)
mat('gold_trim', 'trim', ramp('#3a2600', '#d4a020', '#fff0a0'))
mat('stab_crystal', 'crystal', GOLD_LIGHT, glow=14)
mat('stab_gem', 'gem', GOLD_LIGHT, pulse=True, glow=13)
# Materiales de los intermedios
mat('silicon', 'metal', ramp('#1a1e26', '#5a6478', '#c8d2e6'))
mat('wafer', 'metal', ramp('#141a2a', '#3a4a7a', '#b8c8ff'))
mat('graphite', 'metal', ramp('#0a0a0c', '#2a2a30', '#6a6a74'))
mat('enriched_iron', 'skin', ramp('#3a3c44', '#b8bcc8', '#ffffff'), cell=2)
mat('enriched_gold', 'skin', ramp('#5a3a06', '#f0c030', '#fff8c0'), cell=2)
mat('enriched_copper', 'skin', ramp('#4a1a08', '#e07838', '#ffd8b0'), cell=2)
mat('spark', 'gem', ramp('#3a3a3a', '#e8e8ff', '#ffffff'), glow=9)

# ================================================================ acumuladores


def _accumulator(ident, name, shell_m, face_m, window_m, frame_m, coil_m, dome_m, tip_m):
    """El acumulador industrial (fase2) con los materiales de otro nivel: ventana, marco, bobinas y cúpula."""
    window = (face_m, [(5, 3, 11, 13, window_m)])
    body = shell(shell_m, {'north': window, 'south': window, 'east': face_m, 'west': face_m, 'up': face_m,
                           'down': face_m})
    frame = [rel('bezel', 8, 13.4, 7.6, 0.8, 0.9, frame_m), rel('bezel', 8, 2.6, 7.6, 0.8, 0.9, frame_m),
             rel('bezel', 4.6, 8, 0.8, 11.6, 0.9, frame_m), rel('bezel', 11.4, 8, 0.8, 11.6, 0.9, frame_m)]
    frame += [rel('bar', 8, y, 6, 0.4, 0.5, frame_m) for y in (6, 10)]
    frame += bolts([(4.6, 13.4), (11.4, 13.4), (4.6, 2.6), (11.4, 2.6)], d=1.0, s=0.6)
    coil = [rel('coil_core', 8, 8, 2.2, 11, 0.5, shell_m)]
    coil += [rel('coil', 8, y, 4.2, 0.7, 0.9, coil_m) for y in (3.6, 4.8, 6.0, 7.2, 8.4, 9.6, 10.8, 12.0)]
    coil += [rel('coil_cap', 8, y, 5.2, 0.8, 1.0, frame_m) for y in (2.4, 13.4)]
    parts = body + on_side('south', frame) + on_side('north', [copy_part(p) for p in frame])
    parts += on_side('east', coil) + on_side('west', [copy_part(p) for p in coil])
    parts += [box('collar', (8, 16.4, 8), (4.4, 0.8, 4.4), frame_m, hide=('down',)),
              box('dome', (8, 17.2, 8), (3, 1.0, 3), dome_m),
              box('tip', (8, 17.95, 8), (1, 0.4, 1), tip_m)]
    parts += [box('terminal', (x, 16.6, z), (1, 1.2, 1), frame_m, hide=('down',))
              for x in (3.2, 12.8) for z in (3.2, 12.8)]
    return device(ident, parts, name)


def accumulator_quantum():
    """T4: acero del vacío con la ventana de cristal cuántico y bobinas de luz violeta."""
    return _accumulator('accumulator_quantum', 'Acumulador cuántico', 'void_plate', 'void_engraved',
                        'quantum_crystal', 'void_metal', 'quantum', 'quantum_gem', 'void_metal')


def accumulator_stabilized():
    """T5: piedra de runas con el cristal estabilizado, marco dorado y bobinas de oro."""
    return _accumulator('accumulator_stabilized', 'Acumulador estabilizado', 'obsidian', 'rune_stone',
                        'stab_crystal', 'gold_trim', 'gold_trim', 'stab_gem', 'stab_crystal')

# ================================================================ cables T4 y T5


CORE = {4: 5.2, 5: 5.4}


def cable_arm(tier, n):
    """Un brazo, del núcleo al borde del bloque. El primer elemento es el que llega al borde."""
    start = CORE[tier] / 2.0 - 0.3
    if tier == 4:  # tubo de acero del vacío con anillos de luz violeta
        return _pipe('pipe', n, 1.5, start, 8, 'void_metal') + [_arm_box('glow', n, 3.4, 7.2, 8, 'quantum'),
                                                                _arm_box('glow', n, 3.4, 4.4, 5.0, 'quantum')]
    # T5: un hilo de cristal estabilizado entre collares de runas y de oro
    return [_arm_box('crystal', n, 1.4, start, 8, 'stab_crystal'), _arm_box('collar', n, 3.6, 7.2, 8, 'rune_stone'),
            _arm_box('collar', n, 3.6, 4.4, 5.2, 'gold_trim')]


def cable_core(tier):
    c = CORE[tier]
    if tier == 4:
        return [box('core', (8, 8, 8), (2.8, 2.8, 2.8), 'quantum_gem')] + cage(8 - c / 2.0, 8 + c / 2.0, 0.7,
                                                                              'void_metal')
    return [box('core', (8, 8, 8), (2.6, 2.6, 2.6), 'stab_gem', r=(45, 45, 0))] + cage(8 - c / 2.0, 8 + c / 2.0, 0.7,
                                                                                    'gold_trim')


def cable_models(tier):
    """El núcleo (lo que se ve en el mundo), los seis brazos y la pieza recta del inventario, como en la Fase 2."""
    base = 'energy_cable_t%d' % tier
    name = 'Cable de energía T%d' % tier
    dev = lambda i, p: Item(i, p, M, style='furniture', base='paper', name=name, density=DENSITY)
    out = [dev(base, cable_core(tier))]
    out += [dev('%s/arm_%s' % (base, key), cable_arm(tier, n)) for key, n in ARMS]
    item = dev(base + '/item', cable_core(tier) + cable_arm(tier, (1, 0, 0)) + cable_arm(tier, (-1, 0, 0)))
    item.display['gui']['scale'] = [0.95] * 3
    out.append(item)
    return out


def check_arms():
    """El brazo i llega al borde del bloque en la dirección de ARMS[i] (la que espera CableDisplays)."""
    for t in CORE:
        for key, n in ARMS:
            arm = cable_arm(t, n)[0]
            k = [a for a in range(3) if n[a]][0]
            reach = arm.to[k] if n[k] > 0 else arm.frm[k]
            assert reach == (16 if n[k] > 0 else 0), 'T%d brazo %s no llega al borde' % (t, key)

# ================================================================ mesa cuántica


def station_quantum():
    """T4: placas del vacío con ventanas de luz violeta, pilares con gemas y un cristal cuántico en un anillo."""
    window = ('void_engraved', [(5, 4, 11, 12, 'quantum_crystal')])
    body = shell('void_plate', {'north': window, 'south': window, 'east': window, 'west': window,
                                'up': 'void_engraved', 'down': 'void_engraved'})

    def glazed():
        out = [rel('bezel', 8, v, 7.6, 0.8, 0.95, 'void_metal') for v in (3.6, 12.4)]
        out += [rel('bezel', u, 8, 0.8, 8, 0.95, 'void_metal') for u in (4.6, 11.4)]
        out += [rel('strip', 8, 2.0, 6.0, 0.5, 0.6, 'quantum')]
        return out + bolts([(4.6, 3.6), (11.4, 3.6), (4.6, 12.4), (11.4, 12.4)], d=1.05, s=0.6)

    parts = mesas.around(('north', 'south', 'east', 'west'), glazed)
    parts += mesas.corners('corner', 0.4, 2.2, 0.1, 2.4, 'void_metal')
    parts += [box('pedestal', (8, 16.8, 8), (9.8, 1.6, 9.8), 'void_engraved', hide=('down',))]
    for x in (2.6, 13.4):
        for z in (2.6, 13.4):
            parts += [box('pillar', (x, 18.6, z), (1.4, 5.2, 1.4), 'void_metal', hide=('down',)),
                      box('pillar_gem', (x, 21.7, z), (1.6, 1.0, 1.6), 'quantum_gem')]
    parts += [box('ring', (8, 20.6, z), (9.2, 0.6, 0.8), 'quantum') for z in (3.8, 12.2)]
    parts += [box('ring', (x, 20.6, 8), (0.8, 0.6, 7.6), 'quantum', hide=('north', 'south')) for x in (3.8, 12.2)]
    parts += [box('crystal', (8, 21.2, 8), (3.2, 6.4, 3.2), 'quantum_crystal', r=(0, 45, 0)),
              box('crystal_tip', (8, 24.8, 8), (2.0, 0.8, 2.0), 'quantum_crystal', r=(0, 45, 0)),
              box('crystal_base', (8, 18.0, 8), (4.0, 0.8, 4.0), 'void_metal')]
    return mesas.table('station_quantum', mesas.bury(body, parts), 'Mesa cuántica')

# ================================================================ materiales


def _pile(ident, m):
    """Montón de polvo como los de la Fase 2, con chispas que lo marcan como enriquecido."""
    return flat_item(ident, [
        box('pile', (8, 3.0, 8), (12, 2.0, 5), m), box('pile', (8.4, 4.8, 8), (9, 1.8, 4.4), m),
        box('pile', (7.8, 6.4, 8), (6, 1.6, 3.8), m), box('pile', (8.2, 7.8, 8), (3.2, 1.4, 3.2), m),
        box('grain', (2.6, 2.2, 9), (1, 1, 1), m), box('grain', (13.6, 2.4, 8.6), (1, 1, 1), m),
        box('spark', (5.4, 6.0, 10.4), (0.8, 0.8, 0.8), 'spark'), box('spark', (10.6, 4.2, 10.6), (0.8, 0.8, 0.8), 'spark'),
        box('spark', (8.6, 9.4, 9.8), (0.6, 0.6, 0.6), 'spark'),
    ])


def silicon():
    """Trozos de silicio cristalino, gris azulado."""
    return obj_item('silicon', [box('chunk', (7, 6, 8), (6, 5, 5), 'silicon', r=(0, 20, 10)),
                                box('chunk', (11, 5, 8), (4, 4, 4), 'silicon', r=(10, -30, 0)),
                                box('chunk', (8, 10, 8), (4, 3.6, 4), 'silicon', r=(0, 45, 20))])


def wafer_silicon():
    """Oblea: disco fino (dos cuadrados girados) con pistas de circuito."""
    parts = [box('disc', (8, 8, 8), (11, 11, 0.8), 'wafer'), box('disc', (8, 8, 8), (11, 11, 0.8), 'wafer',
                                                                  r=(0, 0, 45))]
    parts += [box('trace', (8, y, 8.5), (7, 0.4, 0.2), 'brass') for y in (6, 8, 10)]
    return flat_item('wafer_silicon', parts)


def graphite():
    """Láminas de grafito apiladas."""
    return obj_item('graphite', [box('flake', (8, 4 + 1.4 * k, 8), (10 - k, 1.2, 6 - 0.6 * k), 'graphite',
                                     r=(0, 12 * k, 0)) for k in range(4)])


def scrap():
    """Chatarra: placas dobladas, un engranaje roto y remaches sueltos."""
    parts = [box('plate', (7, 5, 8), (8, 1, 6), 'iron_plate', r=(0, 15, 20)),
             box('plate', (10, 7, 8), (6, 1, 4), 'copper_plate', r=(30, -20, 0)),
             box('bar', (6, 8, 8), (1, 6, 1), 'black_steel', r=(0, 0, 40))]
    parts += [box('rivet', (x, 3, 9), (0.8, 0.8, 0.8), 'rivet') for x in (3.5, 12.5)]
    return obj_item('scrap', parts)


def circuit_quantum():
    """Placa del vacío con pistas violetas y un chip cuántico en el centro."""
    parts = [box('board', (8, 8, 8), (12, 12, 1), 'void_plate')]
    parts += [box('trace', (8, y, 8.6), (10, 0.5, 0.2), 'quantum') for y in (3.5, 12.5)]
    parts += [box('trace', (x, 8, 8.6), (0.5, 10, 0.2), 'quantum') for x in (3.5, 12.5)]
    parts += [box('chip', (8, 8, 8.9), (4, 4, 0.8), 'void_metal'), box('chip_core', (8, 8, 9.4), (2, 2, 0.4),
                                                                       'quantum_gem')]
    return flat_item('circuit_quantum', parts)


def core_advanced():
    """Núcleo: un torbellino de energía cuántica en una jaula de acero del vacío."""
    return obj_item('core_advanced', [box('orb', (8, 8, 8), (5, 5, 5), 'quantum_orb')] + cage(4.5, 11.5, 0.8,
                                                                                              'void_metal'))


def component_dimensional():
    """Dos cubos de cristal cuántico girados uno dentro del otro, en un marco dorado."""
    parts = [box('outer', (8, 8, 8), (6, 6, 6), 'quantum_crystal', r=(45, 0, 45)),
             box('inner', (8, 8, 8), (3, 3, 3), 'stab_gem', r=(0, 45, 0))]
    return obj_item('component_dimensional', parts + cage(3.5, 12.5, 0.6, 'void_metal'))


def crystal_stabilized():
    """El cristal de energía (fase2) en blanco y oro, sobre una base de obsidiana."""
    parts = [box('shard', (8, 9, 8), (3.4, 9, 3.4), 'stab_crystal', r=(0, 45, 0)),
             box('shard', (8, 14, 8), (2.4, 2.4, 2.4), 'stab_crystal', r=(45, 0, 0)),
             box('shard', (5, 7, 8), (2.2, 6, 2.2), 'stab_crystal', r=(0, 0, 22.5)),
             box('shard', (11, 6.6, 8), (2, 5, 2), 'stab_crystal', r=(0, 0, -22.5)),
             box('base', (8, 2.4, 8), (8, 1.4, 5), 'gold_trim'), box('base', (8, 1.4, 8), (6, 0.8, 4), 'obsidian')]
    parts += [box('claw', (x, 5, 8), (0.8, 4, 1), 'gold_trim', r=(0, 0, 22.5 if x > 8 else -22.5)) for x in (4.6, 11.4)]
    return flat_item('crystal_stabilized', parts)


def materials():
    stamp = lambda m: [box('stamp', (8, 9.25, 8), (3, 0.2, 1.6), m)]
    return [
        silicon(), wafer_silicon(), graphite(),
        _pile('dust_enriched_iron', 'enriched_iron'), _pile('dust_enriched_gold', 'enriched_gold'),
        _pile('dust_enriched_copper', 'enriched_copper'), scrap(),
        ingot('material_dense', 'void_plate', top='void_metal',
              extra=[box('band', (x, 6, 8), (1, 3.6, 6.4), 'void_metal') for x in (3.6, 12.4)] + stamp('quantum')),
        circuit_quantum(), core_advanced(),
        processor('processor_quantum', 'quantum_gem', 'void_engraved', 'void_metal'),
        component_dimensional(), crystal_stabilized(),
        ingot('material_transcendent', 'rune_stone', top='gold_trim',
              extra=[box('vein', (8, 6, 11.05), (9, 0.6, 0.2), 'stab_crystal'),
                     box('vein', (8, 9.25, 8), (6, 0.2, 0.6), 'stab_crystal')]),
    ]

# ================================================================ lista y construcción


def models():
    out = [accumulator_quantum(), accumulator_stabilized(), station_quantum()]
    for t in CORE:
        out += cable_models(t)
    return out + materials()


def build(items):
    """Construye esta spec y copia al pack solo sus archivos; los cables, como un composite cada uno."""
    subprocess.run([sys.executable, os.path.join(SKILL, 'build.py'), os.path.abspath(__file__), '--out', OUT,
                    '--targets', 'vanilla'], check=True)
    src = os.path.join(OUT, 'vanilla', NS + '-resourcepack', 'assets', NS)
    dst = os.path.join(PACK, 'assets', NS)
    cables = {'energy_cable_t%d' % t for t in CORE}
    for it in items:
        files = ['models/item/%s.json', 'textures/item/%s.png']
        if '/' not in it.id and it.id not in cables:
            files.append('items/%s.json')
        mcmeta = 'textures/item/%s.png.mcmeta'
        if os.path.exists(os.path.join(src, mcmeta % it.id)):
            files.append(mcmeta)
        elif os.path.exists(os.path.join(dst, mcmeta % it.id)):
            os.remove(os.path.join(dst, mcmeta % it.id))  # de cuando era animada
        for f in files:
            os.makedirs(os.path.dirname(os.path.join(dst, f % it.id)), exist_ok=True)
            shutil.copyfile(os.path.join(src, f % it.id), os.path.join(dst, f % it.id))
    for t in CORE:
        with open(os.path.join(dst, 'items', 'energy_cable_t%d.json' % t), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(cable_definition(t), f, indent=1)
            f.write('\n')


def junctions(tier):
    """Cómo queda el cable en el mundo: suelto, recto, esquina, cruce en T y los seis brazos."""
    arms = dict(ARMS)
    out = []
    for keys in ((), ('e', 'w'), ('n', 'up'), ('n', 's', 'e'), tuple(arms)):
        parts = cable_core(tier) + [p for k in keys for p in cable_arm(tier, arms[k])]
        out.append(Item('vista/t%d_%s' % (tier, '_'.join(keys) or 'core'), parts, M, style='furniture'))
    return out


def previews(items):
    os.makedirs(PREVIEWS, exist_ok=True)

    def write(name, img):
        with open(os.path.join(PREVIEWS, name + '.png'), 'wb') as f:
            f.write(png_bytes(img))
    shipped = [it for it in items if '/arm_' not in it.id and not it.id.endswith('/item')]
    icons = []
    for it in shipped:
        write(it.id.replace('/', '_'), sheet(views(it), cols=3))
        icons.append(render(it, 64))
    world = []
    for t in CORE:
        js = junctions(t)
        write('energy_cable_t%d_mundo' % t, sheet([v for j in js for v in views(j)[1:2]], cols=5))
        world += [views(j, 64)[1] for j in js]
    write('hoja', sheet(icons + world, cols=10))
    return len(shipped)


if __name__ == '__main__':
    check_arms()
    items = models()
    mesas.check(next(it for it in items if it.id == 'station_quantum'))
    build(items)
    print('Vistas previas: %d piezas en %s' % (previews(items), PREVIEWS))
