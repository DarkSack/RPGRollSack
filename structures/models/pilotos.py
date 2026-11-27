"""
Definiciones de ítem de las tres mesas con piloto de estado. Se ejecuta tras construir mesas.py:

    python <skill>/scripts/build.py structures/models/mesas.py --out build/mesas --targets vanilla
    python structures/models/pilotos.py build/mesas/vanilla/rpgroll_structures-resourcepack/assets/rpgroll_structures

Sobrescribe items/workbench/<nivel>.json con un select por custom_model_data: WorkbenchDisplay pone en la
cadena 0 el estado de la mesa (BenchPilots.key) y el modelo base queda de fallback (el ítem en la mano, o un
display sin estado).
"""
import json
import os
import sys

TIERS = ('constructor', 'ingeniero', 'arquitecto')
# Mismos nombres que BenchPilots.key y que PILOTS en mesas.py
STATES = ('idle', 'waiting_materials', 'ready', 'building', 'paused', 'completed', 'error')


def definition(tier):
    model = lambda id: {'type': 'minecraft:model', 'model': 'rpgroll_structures:item/workbench/' + id}
    return {'model': {
        'type': 'minecraft:select',
        'property': 'minecraft:custom_model_data',
        'index': 0,
        'cases': [{'when': s, 'model': model('%s/%s' % (tier, s))} for s in STATES],
        'fallback': model(tier),
    }}


def main(assets):
    for tier in TIERS:
        with open(os.path.join(assets, 'items', 'workbench', tier + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(definition(tier), f, indent=1)
            f.write('\n')


if __name__ == '__main__':
    main(sys.argv[1])
