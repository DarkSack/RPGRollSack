"""
Construye el arte de la Fase 2 y lo deja donde lo usa el plugin. Desde la raíz del repo:

    python utilities/art/fase2/construir.py [carpeta de vistas previas]

1. build.py (skill minecraft-models) con energia.py, en utilities/build/arte-fase2.
2. Copia assets/rpgroll_utilities al pack embebido (utilities/src/main/resources/resourcepack) y escribe su pack.yml.
3. Cada cable queda en un solo items/energy_cable_t<n>.json de tipo minecraft:composite: el núcleo (o la pieza recta
   fuera del mundo) y seis brazos con condición sobre el flag 0..5 de custom_model_data, en el orden de
   CableDisplays (N, S, E, W, UP, DOWN). Las definiciones sueltas de brazos se borran: solo existen sus modelos.
4. Una vista previa PNG por pieza (icono, 3/4 de frente y 3/4 de espaldas) y hoja.png con todas, por defecto en
   E:/Dev/RPGRoll/docs/utilities/arte/fase2.

Borra el pack entero antes de copiar: después hay que correr fase3/mesas.py, fase3/fondos.py y fase4/mejoras.py,
o se pierden las mesas, los fondos de los menús y las mejoras.

La skill se busca en MINECRAFT_MODELS (carpeta scripts/) o en ~/.claude/skills/minecraft-models/scripts.
"""
import json
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
MODULE = os.path.normpath(os.path.join(HERE, '..', '..'))
SKILL = os.environ.get('MINECRAFT_MODELS') or os.path.expanduser('~/.claude/skills/minecraft-models/scripts')
OUT = os.path.join(MODULE, 'build', 'arte-fase2')
PACK = os.path.join(MODULE, 'src', 'main', 'resources', 'resourcepack')
NS = 'rpgroll_utilities'
PREVIEWS = sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/RPGRoll/docs/utilities/arte/fase2'

sys.path.insert(0, SKILL)
sys.path.insert(0, HERE)
sys.dont_write_bytecode = True

import energia  # noqa: E402
from mcmodel import Item  # noqa: E402
from mcmodel.geom import matmul, rot  # noqa: E402
from mcmodel.paint import png_bytes, sheet  # noqa: E402
from mcmodel.render import centered, render  # noqa: E402

PACK_YML = """# Modelos de RPGRoll-Utilities, generados con utilities/art/fase2/construir.py (skill minecraft-models).
id: rpgroll-utilities
name: rpgroll-utilities
version: '1.0'
author: 'RPGRoll'
namespace: rpgroll_utilities
priority: 25
description: 'Modelos de RPGRoll-Utilities'
"""


def model(path):
    return {'type': 'minecraft:model', 'model': '%s:item/%s' % (NS, path)}


def cable_definition(tier):
    base = 'energy_cable_t%d' % tier
    # Solo el ItemDisplay del mundo (contexto none) lleva el núcleo; en la mano y el inventario, la pieza recta.
    core = {'type': 'minecraft:select', 'property': 'minecraft:display_context',
            'cases': [{'when': 'none', 'model': model(base)}], 'fallback': model(base + '/item')}
    arms = [{'type': 'minecraft:condition', 'property': 'minecraft:custom_model_data', 'index': i,
             'on_true': model('%s/arm_%s' % (base, key)), 'on_false': {'type': 'minecraft:empty'}}
            for i, (key, _) in enumerate(energia.ARMS)]
    return {'model': {'type': 'minecraft:composite', 'models': [core] + arms}}


def check_arms():
    """El brazo i llega al borde del bloque en la dirección de ARMS[i] (la que espera CableDisplays)."""
    for t in energia.CORE:
        for key, n in energia.ARMS:
            arm = energia.cable_arm(t, n)[0]
            k = [a for a in range(3) if n[a]][0]
            reach = arm.to[k] if n[k] > 0 else arm.frm[k]
            assert reach == (16 if n[k] > 0 else 0), 'T%d brazo %s no llega al borde' % (t, key)


def build():
    spec = os.path.join(HERE, 'energia.py')
    subprocess.run([sys.executable, os.path.join(SKILL, 'build.py'), spec, '--out', OUT, '--targets', 'vanilla'],
                   check=True)
    src = os.path.join(OUT, 'vanilla', NS + '-resourcepack', 'assets', NS)
    dst = os.path.join(PACK, 'assets', NS)
    shutil.rmtree(dst, ignore_errors=True)
    shutil.copytree(src, dst)
    for t in energia.CORE:
        shutil.rmtree(os.path.join(dst, 'items', 'energy_cable_t%d' % t))
        with open(os.path.join(dst, 'items', 'energy_cable_t%d.json' % t), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(cable_definition(t), f, indent=1)
            f.write('\n')
    with open(os.path.join(PACK, 'pack.yml'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(PACK_YML)


FRONT = matmul(rot(x=22), rot(y=-35))
BACK = matmul(rot(x=22), rot(y=145))


def views(it, side=128):
    m, w = centered(it)
    return [render(it, side), render(m, side, view=FRONT, window=w, use_gui=False),
            render(m, side, view=BACK, window=w, use_gui=False)]


def write_png(name, img):
    with open(os.path.join(PREVIEWS, name + '.png'), 'wb') as f:
        f.write(png_bytes(img))


def junctions(tier):
    """Cómo queda el cable en el mundo con brazos encendidos: suelto, recto, esquina, cruce en T y los seis."""
    arms = dict(energia.ARMS)
    out = []
    for keys in ((), ('e', 'w'), ('n', 'up'), ('n', 's', 'e'), tuple(arms)):
        parts = energia.cable_core(tier) + [p for k in keys for p in energia.cable_arm(tier, arms[k])]
        out.append(Item('vista/t%d_%s' % (tier, '_'.join(keys) or 'core'), parts, energia.M, style='furniture'))
    return out


def previews():
    os.makedirs(PREVIEWS, exist_ok=True)
    shipped = [it for it in energia.models() if '/arm_' not in it.id]
    icons = []
    for it in shipped:
        write_png(it.id.replace('/', '_'), sheet(views(it), cols=3))
        icons.append(render(it, 64))
    world = []
    for t in energia.CORE:
        js = junctions(t)
        write_png('energy_cable_t%d_mundo' % t, sheet([v for j in js for v in views(j)[1:2]], cols=5))
        world += [views(j, 64)[1] for j in js]
    write_png('hoja', sheet(icons + world, cols=10))
    return len(shipped)


if __name__ == '__main__':
    check_arms()
    build()
    print('Vistas previas: %d piezas en %s' % (previews(), PREVIEWS))
