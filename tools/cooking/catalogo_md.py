import sys;from pathlib import Path;sys.path.insert(0,str(Path(__file__).parent));sys.stdout.reconfigure(encoding='utf-8')
from catalogo import *
C1=set("tomato onion garlic corn chili lemon olive basil oregano peppercorn strawberry cilantro bean cinnamon_bark".split())
S1=set("evaporator mill mortar board mixer prep press pan pot oven grill fermenter rack fridge".split())
ok=[k for k in foods if crops(k)<=C1 and {R[i]['st'] for i in closure(k)}<=S1]
# forma, clima, estación del año, semilla
CR="""tomato|planta con enrejado|templado, cálido|verano|hierba de llanura
onion|raíz|cualquiera|primavera|hierba de llanura
rice|acuático (1 de agua)|húmedo|verano|hierba de pantano
cabbage|suelo|frío, templado|otoño|hierba de taiga
corn|alto (2 bloques)|templado, cálido|verano|hierba de llanura
garlic|raíz|frío, templado|otoño|hierba de bosque
chili|suelo|cálido|verano|hierba de sabana
strawberry|suelo, no se arranca|templado|primavera|hierba de bosque
grape|enrejado, no se arranca|templado, cálido|otoño|hojas de roble
lettuce|suelo|frío, templado|primavera|hierba de llanura
cucumber|planta con enrejado|templado|verano|hierba de llanura
bell_pepper|suelo|cálido|verano|hierba de sabana
coffee_cherry|arbusto (2 bloques)|cálido, húmedo|todo el año|hojas de jungla
tea_leaf|arbusto|húmedo|primavera|hojas de cerezo
pineapple|suelo|cálido, húmedo|verano|hierba de jungla
bean|planta con enrejado|templado, cálido|verano|hierba de llanura
zucchini|suelo|templado|verano|hierba de llanura
spinach|suelo|frío, templado|primavera|hierba de taiga
eggplant|suelo|cálido|verano|hierba de sabana
lemon|árbol frutal|cálido|invierno|hojas de acacia
orange|árbol frutal|cálido|invierno|hojas de acacia
golden_pippin|árbol frutal|templado|otoño|hojas de roble, muy rara
vanilla_pod|enrejado|cálido, húmedo|verano|hojas de jungla
cinnamon_bark|árbol: se descorteza|cálido, húmedo|todo el año|hojas de jungla
cilantro|maceta o suelo|templado|primavera|hierba de llanura
basil|maceta o suelo|cálido|verano|hierba de sabana
oregano|maceta o suelo|cálido, seco|verano|hierba de meseta
peppercorn|enrejado|cálido, húmedo|verano|hojas de jungla
cumin|suelo|cálido, seco|primavera|hierba de sabana
ginger|raíz|húmedo|otoño|hierba de jungla
shiitake|tronco a oscuras|húmedo|otoño|hongos de bosque oscuro
moon_lotus|acuático, crece de noche|cualquiera|todo el año|cofres y Traders
ember_root|raíz en arena de almas|Nether|todo el año|cofres del Nether
oat|suelo|frío, templado|otoño|hierba de llanura
avocado|árbol frutal|cálido, húmedo|primavera|hojas de jungla
olive|árbol frutal|cálido, seco|otoño|hojas de roble oscuro
soybean|suelo|templado|verano|hierba de llanura"""
CR={l.split('|')[0]:l.split('|')[1:] for l in CR.split('\n')};assert set(CR)==set(CROPS)
VE=dict(jar='tarro',bottle='botella',bowl='cuenco',plate='plato',cup='taza',glass='vaso',tray_large='bandeja de banquete')
TO=dict(roller='rodillo',mold='molde',knife='cuchillo',tray='bandeja',spatula='espátula',ladle='cucharón',skewer='brocheta')
def row(k,food):
    r=R[k];i=', '.join((f'{n} ' if n>1 else '')+name(a) for a,n in r['ing'])
    x=[v for v in(VE.get(r['ves']),TO.get(r['tool'])) if v];
    if r['by']:x.append('sobra: '+BYN[r['by']].lower())
    t='1' if k in need else ''
    s=f"| `{k}` | {r['name']} | {r['n']} | {ST[r['st']]} | {i} | {', '.join(x) or '—'} | "
    return s+(f"{len(closure(k))} | {max(1,round(path(k)/60))} | " if food else '')+f"{t} |"
need=set()
for k in ok: need|=closure(k)
print(len(ok),ok,len(need),len(need-set(foods)),file=sys.stderr)
print(f"""# RPGRoll Cooking: catálogo de recetas y cultivos (2026-12-21)

Anexo de `2026-12-21-cooking-design.md`. Lo generó un script a partir de una sola lista, que comprobó que cada ingrediente
existe, que ninguna cadena se muerde la cola, que nada queda sin uso y que ninguna receta pide más de 6 ingredientes. Las
cantidades y los tiempos son el punto de partida del balance, no cifras probadas en juego.

- {len(R)} recetas: {len(foods)} alimentos y {len(R)-len(foods)} preparaciones. {len(CROPS)} cultivos. {len(ST)} estaciones con receta.
- «Da» es lo que sale de una tanda. «Pasos» cuenta las preparaciones distintas desde cero, incluida la última.
- «Min» es la espera mínima si nada está preparado y las ramas van a la vez, sin contar cultivar ni moverse.
- «Agua» y «Leche» son medidas: un cubo da 3 y una botella de agua, 1. Los recipientes vuelven al vaciarlos.
- «Tanda» 1 es la primera entrega. Vacío: tandas siguientes.
- «Cualquier fruta» y similares aceptan toda su lista; está al final.

## 1. Cultivos

Semilla: probabilidad al romper lo que se indica, además de Traders. Las plantas vanilla (trigo, papa, zanahoria, cacao…) se usan tal cual.

| ID | Cultivo | Forma | Clima | Mejor estación | Semilla | Tanda |
|---|---|---|---|---|---|---|""")
for k,v in CROPS.items(): print(f"| `{k}` | {v} | {' | '.join(CR[k])} | {'1' if k in C1 else ''} |")
print("\n## 2. Preparaciones\n\n| ID | Nombre | Da | Estación | Ingredientes | Recipiente, utensilio | Tanda |\n|---|---|---|---|---|---|---|")
for k in R:
    if k not in foods: print(row(k,0))
print("\n## 3. Alimentos")
last=None
for k in foods:
    if CAT[k]!=last:
        last=CAT[k];print(f"\n### {last}\n\n| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |\n|---|---|---|---|---|---|---|---|---|")
    print(row(k,1))
print("\n## 4. Listas de ingredientes\n\n| Lista | Acepta |\n|---|---|")
for t,(n,l) in TAG.items(): print(f"| {n} | {', '.join(name(a) for a in l)} |")
