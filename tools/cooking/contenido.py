"""Escribe los YAML de contenido a partir de catalogo.py y de los cultivos de aquí. Después mandan los YAML.

    python tools/cooking/contenido.py [--force]     sin --force solo escribe los archivos que faltan
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from catalogo import BYN, CAT, CROPS, R, SEC, ST, TAG, closure, crops, foods  # noqa: E402

RES = Path(__file__).resolve().parents[2] / 'cooking' / 'src' / 'main' / 'resources'
# Los cultivos de la primera tanda de platos; los demás se siembran, y sus platos llegan con la segunda.
C1 = set('tomato onion garlic corn chili lemon olive basil oregano peppercorn strawberry cilantro bean cinnamon_bark'.split())
S1 = [s for s in ST if s not in ('smoker', 'barrel', 'banquet')]
VESSEL = {'bowl': 'minecraft:bowl', 'bottle': 'minecraft:glass_bottle'}

# id|inglés|portugués|material de reserva
NAMES = """
tomato|Tomato|Tomate|APPLE
onion|Onion|Cebola|BEETROOT
corn|Corn|Milho|GOLDEN_CARROT
garlic|Garlic|Alho|GHAST_TEAR
chili|Chili Pepper|Pimenta|RED_DYE
strawberry|Strawberry|Morango|SWEET_BERRIES
bean|Bean|Feijão|COCOA_BEANS
lemon|Lemon|Limão|GOLDEN_APPLE
cinnamon_bark|Cinnamon|Canela|STICK
cilantro|Cilantro|Coentro|FERN
basil|Basil|Manjericão|OAK_LEAVES
oregano|Oregano|Orégano|SHORT_GRASS
peppercorn|Peppercorn|Pimenta-do-reino|MELON_SEEDS
olive|Olive|Azeitona|LIME_DYE
rice|Rice|Arroz|WHEAT
cabbage|Cabbage|Repolho|MELON
grape|Grapes|Uva|SWEET_BERRIES
lettuce|Lettuce|Alface|LILY_PAD
cucumber|Cucumber|Pepino|SEA_PICKLE
bell_pepper|Bell Pepper|Pimentão|BEETROOT
coffee_cherry|Coffee Cherry|Fruto de Café|SWEET_BERRIES
tea_leaf|Tea Leaves|Folhas de Chá|OAK_LEAVES
pineapple|Pineapple|Abacaxi|GOLDEN_APPLE
zucchini|Zucchini|Abobrinha|SEA_PICKLE
spinach|Spinach|Espinafre|OAK_LEAVES
eggplant|Eggplant|Berinjela|CHORUS_FRUIT
orange|Orange|Laranja|ORANGE_DYE
golden_pippin|Golden Pippin|Maçã Dourada Rara|GOLDEN_APPLE
vanilla_pod|Vanilla Pod|Fava de Baunilha|STICK
cumin|Cumin|Cominho|BEETROOT_SEEDS
ginger|Ginger|Gengibre|POTATO
shiitake|Shiitake|Shiitake|BROWN_MUSHROOM
moon_lotus|Moon Lotus|Lótus Lunar|BLUE_ORCHID
ember_root|Ember Root|Raiz de Brasa|NETHER_WART
oat|Oats|Aveia em Grãos|WHEAT
avocado|Avocado|Abacate|SLIME_BALL
soybean|Soybeans|Soja|GREEN_DYE
bran|Bran|Farelo|WHEAT_SEEDS
corn_husk|Corn Husk|Palha de Milho|DRIED_KELP
salt|Salt|Sal|SUGAR
lime_powder|Lime|Cal|BONE_MEAL
flour|Flour|Farinha|SUGAR
starter|Sourdough Starter|Fermento Natural|HONEY_BOTTLE
bread_dough|Bread Dough|Massa de Pão|CLAY_BALL
proofed_dough|Proofed Dough|Massa Fermentada|CLAY_BALL
loaf|Loaf|Pão Caseiro|BREAD
bread_slice|Bread Slice|Fatia de Pão|BREAD
enriched_dough|Enriched Dough|Massa Enriquecida|CLAY_BALL
proofed_enriched|Proofed Enriched Dough|Massa Enriquecida Fermentada|CLAY_BALL
flour_dough|Wheat Dough|Massa de Trigo|CLAY_BALL
pasta_dough|Pasta Dough|Massa Fresca|CLAY_BALL
noodles|Noodles|Macarrão|STRING
corn_kernels|Corn Kernels|Grãos de Milho|PUMPKIN_SEEDS
nixtamal|Nixtamal|Nixtamal|PUMPKIN_SEEDS
corn_dough|Corn Dough|Massa de Milho|GLOWSTONE_DUST
corn_tortilla|Corn Tortilla|Tortilha de Milho|COOKIE
tortilla_chips|Tortilla Chips|Totopos|GOLD_NUGGET
cream|Cream|Creme de Leite|MILK_BUCKET
butter|Butter|Manteiga|GOLD_INGOT
curd|Curd|Coalhada|WHITE_DYE
fresh_cheese|Fresh Cheese|Queijo Fresco|SPONGE
oil|Olive Oil|Azeite|HONEY_BOTTLE
refined_sugar|Refined Sugar|Açúcar Refinado|SUGAR
caramel|Caramel|Caramelo|HONEYCOMB
cinnamon_powder|Ground Cinnamon|Canela em Pó|BROWN_DYE
ground_pepper|Ground Pepper|Pimenta Moída|GUNPOWDER
dried_herbs|Dried Herbs|Ervas Secas|DEAD_BUSH
vegetable_stock|Vegetable Stock|Caldo de Legumes|HONEY_BOTTLE
chicken_stock|Chicken Stock|Caldo de Galinha|HONEY_BOTTLE
beef_stock|Beef Stock|Caldo de Carne|HONEY_BOTTLE
seafood_stock|Fish Stock|Caldo de Peixe|HONEY_BOTTLE
chopped_vegetables|Chopped Vegetables|Legumes Picados|CARROT
chopped_onion|Chopped Onion|Cebola Picada|BEETROOT
minced_garlic|Minced Garlic|Alho Picado|GHAST_TEAR
beef_fillet|Beef Fillet|Filé de Carne|BEEF
chicken_cut|Diced Chicken|Frango em Cubos|CHICKEN
fish_fillet|Fish Fillet|Filé de Peixe|COD
tomato_paste|Tomato Paste|Extrato de Tomate|RED_DYE
tomato_sauce|Tomato Sauce|Molho de Tomate|HONEY_BOTTLE
roasted_tomato|Roasted Tomato|Tomate Assado|APPLE
roasted_chili|Roasted Chili|Pimenta Assada|RED_DYE
red_salsa|Red Salsa|Molho Vermelho|HONEY_BOTTLE
cooked_beans|Cooked Beans|Feijão Cozido|COCOA_BEANS
fermented_cocoa|Fermented Cocoa|Cacau Fermentado|COCOA_BEANS
roasted_cocoa|Roasted Cocoa|Cacau Torrado|COCOA_BEANS
cocoa_paste|Cocoa Paste|Pasta de Cacau|BROWN_DYE
chocolate|Chocolate|Chocolate|BRICK
fruit_jam|Jam|Geleia|HONEY_BOTTLE
whipped_cream|Whipped Cream|Chantili|SNOWBALL
cake_batter|Cake Batter|Massa de Bolo|MUSHROOM_STEW
sponge|Sponge Cake|Pão de Ló|SPONGE
fried_eggs|Fried Eggs|Ovos Fritos|EGG
scrambled_eggs|Scrambled Eggs|Ovos Mexidos|EGG
toast|Toast|Torrada|BREAD
pancakes|Pancakes|Panquecas|COOKIE
fruit_and_cream|Fruit and Cream|Fruta com Creme|RABBIT_STEW
tomato_soup|Tomato Soup|Sopa de Tomate|BEETROOT_SOUP
mushroom_soup|Mushroom Soup|Sopa de Cogumelos|MUSHROOM_STEW
chicken_soup|Chicken Soup|Sopa de Frango|RABBIT_STEW
fish_soup|Fish Soup|Sopa de Peixe|RABBIT_STEW
vegetable_soup|Vegetable Soup|Sopa de Legumes|SUSPICIOUS_STEW
beef_stew|Beef Stew|Ensopado de Carne|RABBIT_STEW
lamb_stew|Lamb Stew|Ensopado de Cordeiro|RABBIT_STEW
grilled_steak|Grilled Steak|Filé Grelhado|COOKED_BEEF
roast_chicken|Roast Chicken|Frango Assado|COOKED_CHICKEN
skewers|Skewers|Espetinhos|COOKED_MUTTON
grilled_fish|Grilled Fish|Peixe Grelhado|COOKED_COD
beef_taco|Beef Tacos|Tacos de Carne|BREAD
quesadilla|Quesadillas|Quesadilhas|PUMPKIN_PIE
chilaquiles|Chilaquiles|Chilaquiles|PUMPKIN_PIE
refried_beans|Refried Beans|Feijão Refrito|MUSHROOM_STEW
cookies|Cookies|Biscoitos|COOKIE
cake|Cake|Bolo|CAKE
brownie|Brownies|Brownies|BROWN_DYE
sweet_bread|Sweet Bread|Pão Doce|BREAD
churros|Churros|Churros|STICK
caramel_fruit|Caramel Fruit|Fruta Caramelizada|APPLE
hot_chocolate|Hot Chocolate|Chocolate Quente|MUSHROOM_STEW
lemonade|Lemonade|Limonada|HONEY_BOTTLE
juice|Juice|Suco|HONEY_BOTTLE
smoothie|Smoothie|Vitamina|DRAGON_BREATH
fruit_water|Fruit Water|Água de Frutas|HONEY_BOTTLE"""
NAMES = {l.split('|')[0]: l.split('|')[1:] for l in NAMES.strip().split('\n')}
SPANISH = {'cilantro': 'Cilantro', 'basil': 'Albahaca', 'oregano': 'Orégano', 'peppercorn': 'Pimienta en grano', 'olive': 'Aceituna',
           'coffee_cherry': 'Cereza de café', 'tea_leaf': 'Hojas de té', 'golden_pippin': 'Reineta dorada', 'vanilla_pod': 'Vaina de vainilla',
           'cumin': 'Comino', 'ginger': 'Jengibre', 'shiitake': 'Shiitake', 'moon_lotus': 'Loto lunar', 'ember_root': 'Raíz de brasa',
           'oat': 'Avena en grano', 'avocado': 'Aguacate', 'soybean': 'Soja'}

W, C_, S_ = 'minecraft:oak_planks', 'minecraft:copper_ingot', 'minecraft:stone'
IRON, STICK, BRICK, SLAB = 'minecraft:iron_ingot', 'minecraft:stick', 'minecraft:brick', 'minecraft:oak_slab'
BRICKS, BARREL, GLASS = 'minecraft:bricks', 'minecraft:barrel', 'minecraft:glass'
# id: (es, en, pt, reserva, forma, materiales)
STATIONS = {
    'evaporator': ('Pila de evaporación', 'Evaporation Basin', 'Tanque de Evaporação', 'CAULDRON', ('S S', 'SBS', 'SSS'), dict(S=S_, B='minecraft:bucket')),
    'mill': ('Molino', 'Mill', 'Moinho', 'GRINDSTONE', (' T ', 'SSS', 'WWW'), dict(T=STICK, S='minecraft:smooth_stone', W=S_)),
    'mortar': ('Mortero', 'Mortar', 'Pilão', 'BOWL', (' T ', 'SSS', 'WWW'), dict(T=STICK, S=S_, W=W)),
    'board': ('Tabla de cortar', 'Cutting Board', 'Tábua de Corte', 'OAK_PRESSURE_PLATE', ('LLL', 'WWW', 'W W'), dict(L=SLAB, W=W)),
    'mixer': ('Batidora', 'Mixer', 'Batedeira', 'CAULDRON', ('CC ', ' I ', 'WWW'), dict(C=C_, I=IRON, W=W)),
    'prep': ('Mesa de preparación', 'Preparation Table', 'Mesa de Preparo', 'CRAFTING_TABLE', ('NNN', 'WWW', 'W W'), dict(N='minecraft:red_carpet', W=W)),
    'press': ('Prensa', 'Press', 'Prensa', 'PISTON', ('WIW', 'WCW', 'WBW'), dict(W=W, I=IRON, C=C_, B=BARREL)),
    'pan': ('Sartén', 'Frying Pan', 'Frigideira', 'HEAVY_WEIGHTED_PRESSURE_PLATE', ('  T', 'III', 'BBB'), dict(T=STICK, I=IRON, B=BRICKS)),
    'pot': ('Olla', 'Cooking Pot', 'Panela', 'CAULDRON', ('C C', 'CCC', 'BBB'), dict(C=C_, B=BRICKS)),
    'oven': ('Horno culinario', 'Kitchen Oven', 'Forno Culinário', 'FURNACE', ('BBB', 'BFB', 'BBB'), dict(B=BRICKS, F='minecraft:furnace')),
    'grill': ('Parrilla', 'Grill', 'Grelha', 'IRON_BARS', ('RRR', 'BKB', 'BBB'), dict(R='minecraft:iron_bars', B=BRICKS, K='minecraft:charcoal')),
    'fermenter': ('Fermentador', 'Fermenter', 'Fermentador', 'BARREL', ('NNN', 'GBG', 'WWW'), dict(N='minecraft:white_carpet', G=GLASS, B=BARREL, W=W)),
    'rack': ('Secadero', 'Drying Rack', 'Secador', 'LADDER', ('TTT', 'SSS', 'W W'), dict(T=STICK, S='minecraft:string', W=W)),
    'fridge': ('Refrigerador', 'Refrigerator', 'Geladeira', 'IRON_BLOCK', ('III', 'IPI', 'IRI'), dict(I=IRON, P='minecraft:packed_ice', R='minecraft:redstone')),
    'sink': ('Fregadero', 'Sink', 'Pia', 'CAULDRON', ('CC ', 'QBQ', 'WWW'), dict(C=C_, Q='minecraft:quartz', B='minecraft:bucket', W=W)),
}
KNIVES = [  # material, es, en, pt, usos, velocidad, ingrediente, reserva
    ('stone', 'piedra', 'Stone', 'Pedra', 96, 1, 'minecraft:cobblestone', 'STONE_SWORD'),
    ('copper', 'cobre', 'Copper', 'Cobre', 160, 1.1, C_, 'COPPER_SWORD'),
    ('iron', 'hierro', 'Iron', 'Ferro', 250, 1.2, IRON, 'IRON_SWORD'),
    ('diamond', 'diamante', 'Diamond', 'Diamante', 900, 1.35, 'minecraft:diamond', 'DIAMOND_SWORD'),
    ('netherite', 'netherita', 'Netherite', 'Netherita', 1600, 1.5, 'minecraft:netherite_ingot', 'NETHERITE_SWORD')]
TOOLS = {
    'ladle': ('Cucharón', 'Ladle', 'Concha', 'IRON_SHOVEL', ('  T', ' T ', 'C  '), dict(T=STICK, C=C_)),
    'spatula': ('Espátula', 'Spatula', 'Espátula', 'IRON_SHOVEL', ('  T', ' I ', 'I  '), dict(T=STICK, I=IRON)),
    'roller': ('Rodillo', 'Rolling Pin', 'Rolo de Massa', 'STICK', ('  T', ' W ', 'T  '), dict(T=STICK, W=W)),
    'mold': ('Molde', 'Mold', 'Forma', 'BUCKET', ('C C', 'CCC'), dict(C=C_)),
    'tray': ('Bandeja', 'Baking Tray', 'Assadeira', 'LIGHT_WEIGHTED_PRESSURE_PLATE', ('I I', 'III'), dict(I=IRON)),
    'skewer': ('Brocheta', 'Skewer', 'Espeto', 'ARROW', ('  N', ' T ', 'T  '), dict(N='minecraft:iron_nugget', T=STICK))}
VESSELS = {
    'jar': ('Tarro', 'Jar', 'Pote', 'GLASS_BOTTLE', ('L', 'G', 'G'), dict(L=SLAB, G=GLASS), 4),
    'plate': ('Plato', 'Plate', 'Prato', 'BOWL', ('BBB',), dict(B=BRICK), 4),
    'cup': ('Taza', 'Cup', 'Xícara', 'FLOWER_POT', ('B B', ' B '), dict(B='minecraft:clay_ball'), 4),
    'glass': ('Vaso', 'Glass', 'Copo', 'GLASS_BOTTLE', ('G G', 'G G'), dict(G='minecraft:glass_pane'), 4)}

# efecto de effects.yml: los platos que lo dan
EFFECTS = {
    'morning': 'fried_eggs scrambled_eggs toast pancakes',
    'homely': 'tomato_soup mushroom_soup chicken_soup fish_soup vegetable_soup beef_stew lamb_stew refried_beans',
    'brawny': 'grilled_steak roast_chicken skewers',
    'spicy': 'beef_taco quesadilla chilaquiles',
    'tide': 'grilled_fish',
    'sweet': 'cookies cake brownie sweet_bread churros caramel_fruit fruit_and_cream',
    'refreshed': 'lemonade juice smoothie fruit_water',
    'cozy': 'hot_chocolate',
}
EFFECT = {dish: e for e, dishes in EFFECTS.items() for dish in dishes.split()}


def q(text):
    return '"' + text + '"'


def head(es, en, pt, fallback):
    return [f'  name: {{es: {q(es)}, en: {q(en)}, pt_BR: {q(pt)}}}', f'  fallback: {fallback}']


def ref(i):
    return 'minecraft:' + i[3:] if i.startswith('mc:') else 'rpgcooking:' + i


def craft(shape, keys, amount=1):
    out = ['  craft:', f'    shape: [{", ".join(q(s) for s in shape)}]',
           f'    keys: {{{", ".join(f"{k}: {q(v)}" for k, v in keys.items())}}}']
    return out + ([f'    amount: {amount}'] if amount > 1 else [])


def cooked(i):
    r = R[i]
    out = [f'{i}:', *head(r['name'], *NAMES[i])]
    if CAT[i] == 'Bebidas':
        out.append('  kind: drink')
    if r['ves']:
        out.append(f'  vessel: {q(VESSEL.get(r["ves"], "rpgcooking:" + r["ves"]))}')
    if i in EFFECT:
        out.append(f'  effect: {EFFECT[i]}')
    if i.endswith(('_soup', '_stew')):
        out.append('  hydration: 15')
    out += ['  recipe:', f'    station: {r["st"]}']
    solid = [(a, n) for a, n in r['ing'] if a not in ('water', 'milk')]
    if solid:
        out.append('    ingredients:')
        for a, n in solid:
            key = f'tag: {a[1:]}' if a in TAG else f'item: {q(ref(a))}'
            out.append(f'      - {{{key}{f", amount: {n}" if n > 1 else ""}}}')
    out += [f'    {a}: {n}' for a, n in r['ing'] if a in ('water', 'milk')]
    out += [f'    amount: {r["n"]}', f'    duration_ticks: {SEC[r["st"]] * 20}']
    if r['tool']:
        out.append(f'    utensil: {r["tool"]}')
    if r['by']:
        out.append(f'    byproduct: {{item: {q("rpgcooking:" + r["by"])}, amount: 1}}')
    return out


# id|semilla (es, en, pt)|reserva|forma|temperatura|humedad|minutos por etapa|da|vuelve a la etapa|dónde sale la semilla
# (bloques, temperatura, humedad, biomas y, si no es el 2 %, la probabilidad; o los cofres y la suya)
GRASS = 'short_grass tall_grass fern large_fern'
PLAINS = (GRASS, 'temperate', '', '')
FOREST = (GRASS, 'temperate', '', 'forest grove')
SAVANNA = (GRASS, 'warm', 'dry', '')
TAIGA = (GRASS, '', '', 'taiga')
JUNGLE = (GRASS, '', '', 'jungle')
# Donde ya salen varias, a la mitad: si no, una de cada cinco hierbas daría semilla.
RARE_PLAINS, RARE_SAVANNA = ((*PLAINS, 0.01), (*SAVANNA, 0.01))
JUNGLE_LEAVES = ('jungle_leaves', '', '', '', 0.01)
CROP_ROWS = {
    'tomato': ('Semillas de tomate|Tomato Seeds|Sementes de Tomate|PUMPKIN_SEEDS', 'plant', 'temperate warm', '', 4, (2, 3), 3, PLAINS),
    'onion': ('Semillas de cebolla|Onion Seeds|Sementes de Cebola|WHEAT_SEEDS', 'plant', '', '', 3.5, (2, 3), None, PLAINS),
    'corn': ('Semillas de maíz|Corn Seeds|Sementes de Milho|PUMPKIN_SEEDS', 'tall', 'temperate warm', '', 5, (2, 3), None, PLAINS),
    'garlic': ('Semillas de ajo|Garlic Seeds|Sementes de Alho|GHAST_TEAR', 'plant', 'cold temperate', '', 3.5, (2, 3), None, FOREST),
    'chili': ('Semillas de chile|Chili Seeds|Sementes de Pimenta|MELON_SEEDS', 'plant', 'warm', '', 4, (2, 3), 3, SAVANNA),
    'strawberry': ('Semillas de fresa|Strawberry Seeds|Sementes de Morango|BEETROOT_SEEDS', 'plant', 'temperate', '', 4, (2, 4), 3, FOREST),
    'bean': ('Semillas de frijol|Bean Seeds|Sementes de Feijão|COCOA_BEANS', 'plant', 'temperate warm', '', 4, (2, 4), 3, PLAINS),
    'cilantro': ('Semillas de cilantro|Cilantro Seeds|Sementes de Coentro|WHEAT_SEEDS', 'plant', 'temperate', '', 2.5, (2, 3), 2, PLAINS),
    'basil': ('Semillas de albahaca|Basil Seeds|Sementes de Manjericão|WHEAT_SEEDS', 'plant', 'warm', '', 2.5, (2, 3), 2, SAVANNA),
    'oregano': ('Semillas de orégano|Oregano Seeds|Sementes de Orégano|WHEAT_SEEDS', 'plant', 'warm', 'dry', 2.5, (2, 3), 2, SAVANNA),
    'peppercorn': ('Semillas de pimentero|Pepper Vine Seeds|Sementes de Pimenteira|MELON_SEEDS', 'plant', 'warm', 'humid', 5, (3, 4), 3,
                   ('jungle_leaves', '', '', '')),
    'lemon': ('Semillas de limón|Lemon Seeds|Sementes de Limão|MELON_SEEDS', 'tree', 'warm', '', 8, (1, 2), None, ('acacia_leaves', '', '', '')),
    'olive': ('Semillas de olivo|Olive Seeds|Sementes de Oliveira|BEETROOT_SEEDS', 'tree', 'warm', 'dry', 8, (2, 3), None, ('dark_oak_leaves', '', '', '')),
    'cinnamon': ('Semillas de canelo|Cinnamon Tree Seeds|Sementes de Caneleira|PUMPKIN_SEEDS', 'tree', 'warm', 'humid', 8, (1, 2), None,
                 ('jungle_leaves', '', '', '')),
    'rice': ('Semillas de arroz|Rice Seeds|Sementes de Arroz|WHEAT_SEEDS', 'plant', '', 'humid', 4, (2, 4), None, (GRASS, '', '', 'swamp')),
    'cabbage': ('Semillas de repollo|Cabbage Seeds|Sementes de Repolho|BEETROOT_SEEDS', 'plant', 'cold temperate', '', 5, (1, 2), None, TAIGA),
    'grape': ('Semillas de uva|Grape Seeds|Sementes de Uva|MELON_SEEDS', 'plant', 'temperate warm', '', 5, (2, 4), 3, ('oak_leaves', '', '', '', 0.01)),
    'lettuce': ('Semillas de lechuga|Lettuce Seeds|Sementes de Alface|WHEAT_SEEDS', 'plant', 'cold temperate', '', 3, (1, 2), None, RARE_PLAINS),
    'cucumber': ('Semillas de pepino|Cucumber Seeds|Sementes de Pepino|MELON_SEEDS', 'plant', 'temperate', '', 4, (2, 3), 3, RARE_PLAINS),
    'bell_pepper': ('Semillas de pimiento|Bell Pepper Seeds|Sementes de Pimentão|MELON_SEEDS', 'plant', 'warm', '', 4, (2, 3), 3, RARE_SAVANNA),
    'coffee': ('Semillas de cafeto|Coffee Plant Seeds|Sementes de Cafeeiro|COCOA_BEANS', 'tall', 'warm', 'humid', 6, (3, 5), 3, JUNGLE_LEAVES),
    'tea': ('Semillas de té|Tea Plant Seeds|Sementes de Chá|BEETROOT_SEEDS', 'plant', '', 'humid', 4, (3, 4), 2, ('cherry_leaves', '', '', '')),
    'pineapple': ('Semillas de piña|Pineapple Seeds|Sementes de Abacaxi|MELON_SEEDS', 'plant', 'warm', 'humid', 6, (1, 2), None, JUNGLE),
    'zucchini': ('Semillas de calabacín|Zucchini Seeds|Sementes de Abobrinha|PUMPKIN_SEEDS', 'plant', 'temperate', '', 4, (2, 3), 3, RARE_PLAINS),
    'spinach': ('Semillas de espinaca|Spinach Seeds|Sementes de Espinafre|WHEAT_SEEDS', 'plant', 'cold temperate', '', 3, (2, 3), None, TAIGA),
    'eggplant': ('Semillas de berenjena|Eggplant Seeds|Sementes de Berinjela|MELON_SEEDS', 'plant', 'warm', '', 4, (2, 3), 3, RARE_SAVANNA),
    'orange': ('Semillas de naranja|Orange Seeds|Sementes de Laranja|MELON_SEEDS', 'tree', 'warm', '', 8, (1, 2), None, ('acacia_leaves', '', '', '', 0.01)),
    'apple_tree': ('Semillas de reineta dorada|Golden Pippin Seeds|Sementes de Maçã Dourada Rara|MELON_SEEDS', 'tree', 'temperate', '', 12, (1, 1), None,
                   ('oak_leaves', '', '', '', 0.003)),
    'vanilla': ('Semillas de vainilla|Vanilla Seeds|Sementes de Baunilha|BEETROOT_SEEDS', 'plant', 'warm', 'humid', 6, (1, 3), 3, JUNGLE_LEAVES),
    'cumin': ('Semillas de comino|Cumin Seeds|Sementes de Cominho|WHEAT_SEEDS', 'plant', 'warm', 'dry', 3.5, (2, 3), None, RARE_SAVANNA),
    'ginger': ('Brotes de jengibre|Ginger Sprouts|Brotos de Gengibre|BEETROOT_SEEDS', 'plant', '', 'humid', 5, (2, 3), None, JUNGLE),
    'shiitake': ('Esporas de shiitake|Shiitake Spores|Esporos de Shiitake|BROWN_DYE', 'plant', '', 'humid', 5, (2, 3), 2,
                 ('brown_mushroom', '', '', 'dark_forest', 0.1)),
    'moon_lotus': ('Semillas de loto lunar|Moon Lotus Seeds|Sementes de Lótus Lunar|LAPIS_LAZULI', 'plant', '', '', 8, (1, 2), 2,
                   ('shipwreck_treasure underwater_ruin_big jungle_temple ancient_city', 0.2)),
    'ember_root': ('Brotes de raíz de brasa|Ember Root Sprouts|Brotos de Raiz de Brasa|BLAZE_POWDER', 'plant', 'warm', 'dry', 8, (1, 2), None,
                   ('nether_bridge bastion_bridge bastion_other bastion_hoglin_stable bastion_treasure ruined_portal', 0.2)),
    'oat': ('Semillas de avena|Oat Seeds|Sementes de Aveia|WHEAT_SEEDS', 'plant', 'cold temperate', '', 3.5, (2, 4), None, RARE_PLAINS),
    'avocado': ('Semillas de aguacate|Avocado Seeds|Sementes de Abacate|COCOA_BEANS', 'tree', 'warm', 'humid', 8, (1, 2), None, JUNGLE_LEAVES),
    'soybean': ('Semillas de soja|Soybean Seeds|Sementes de Soja|MELON_SEEDS', 'plant', 'temperate', '', 3.5, (2, 4), None, RARE_PLAINS),
}
ITEMS = {'cinnamon': 'cinnamon_bark', 'coffee': 'coffee_cherry', 'tea': 'tea_leaf', 'vanilla': 'vanilla_pod', 'apple_tree': 'golden_pippin'}
PLACE = {'rice': ('water', 'sun'), 'moon_lotus': ('water', 'night'), 'shiitake': ('log', 'dark'), 'ember_root': ('soul', 'any')}
TREES = {'orange': 'acacia', 'apple_tree': 'oak', 'avocado': 'jungle', 'lemon': 'acacia', 'olive': 'dark_oak', 'cinnamon': 'jungle'}


def words(text):
    return '[' + ', '.join(text.split()) + ']'


def garden():
    """Cultivos, semillas y abonos."""
    files = {}
    seeds = ['# Semillas. Qué sale de cada una está en crops/. Este archivo sí se carga, como _raw.yml.', '']
    for k, (names, form, heat, damp, minutes, (low, high), regrow, source) in CROP_ROWS.items():
        seeds += [f'{k}_seeds:', '  kind: seed', *head(*names.split('|'))]
        crop = [f'# Qué hace cada clave: crops/_reference_full.yml', f'{k}:', f'  item: {q("rpgcooking:" + (ITEMS.get(k, k)))}',
                f'  seed: {q(f"rpgcooking:{k}_seeds")}', f'  form: {form}', f'  climate: {{heat: {words(heat)}, damp: {words(damp)}}}',
                f'  stage_ticks: {int(minutes * 1200)}']
        if k in PLACE:
            crop.insert(5, f'  soil: {PLACE[k][0]}\n  light: {PLACE[k][1]}')
        if form == 'tree':
            crop += ['  fruit_ticks: 12000', f'  tree: {{log: {TREES[k]}_log, leaves: {TREES[k]}_leaves}}']
        crop.append(f'  harvest: {{min: {low}, max: {high}{"" if regrow is None else f", regrow: {regrow}"}}}')
        if len(source) == 2:
            crop.append(f'  seed_from: {{chests: {words(source[0])}, chest_chance: {source[1]}}}')
        else:
            blocks, sheat, sdamp, biomes, chance = (*source, 0.02)[:5]
            crop.append(f'  seed_from: {{blocks: {words(blocks)}, heat: {words(sheat)}, damp: {words(sdamp)}, biomes: {words(biomes)}, chance: {chance}}}')
        files[f'crops/{k}.yml'] = crop
    files['ingredients/_seeds.yml'] = seeds
    rows = [('compost', 'Compost', 'Compost', 'Composto', 'COARSE_DIRT', 'fermenter', '- {tag: compostable, amount: 4}', '- {item: "minecraft:dirt"}'),
            ('growth_fertilizer', 'Abono de crecimiento', 'Growth Fertilizer', 'Adubo de Crescimento', 'LIME_DYE', 'mortar',
             '- {item: "rpgcooking:compost"}', '- {item: "minecraft:bone_meal", amount: 2}'),
            ('yield_fertilizer', 'Abono de rendimiento', 'Yield Fertilizer', 'Adubo de Rendimento', 'ORANGE_DYE', 'mortar',
             '- {item: "rpgcooking:compost"}', '- {item: "minecraft:dried_kelp", amount: 2}')]
    out = ['# Compost y abonos: se usan con un clic sobre un cultivo.', '']
    for k, es, en, pt, fb, st, *parts in rows:
        out += [f'{k}:', '  kind: fertilizer', *head(es, en, pt, fb), '  recipe:', f'    station: {st}', '    ingredients:',
                *('      ' + p for p in parts), '    amount: 2', f'    duration_ticks: {SEC[st] * 20}', '']
    files['ingredients/fertilizers.yml'] = out[:-1]
    return files


def main():
    files = {}
    dishes = [k for k in foods if crops(k) <= C1 and {R[i]['st'] for i in closure(k)} <= set(S1)]
    need = set().union(*(closure(k) for k in dishes))
    for k in dishes:
        files[f'foods/{k}.yml'] = cooked(k)
    for st in S1:
        block = [line for k in R if k in need and k not in dishes and R[k]['st'] == st for line in (*cooked(k), '')]
        if block:
            files[f'ingredients/{st}.yml'] = [f'# Preparaciones de: {STATIONS[st][0].lower()}. Las claves, en recipes/_reference_full.yml', '', *block[:-1]]
    raw = ['# Lo que se cosecha o sobra de otra receta: no tiene receta propia.', '']
    for k in [*(c for c in CROPS if c in C1), *(c for c in CROPS if c not in C1), *BYN]:
        raw += [f'{k}:', '  kind: raw', *head(SPANISH.get(k) or CROPS.get(k) or BYN[k], *NAMES[k])]
    files['ingredients/_raw.yml'] = raw
    known = set(CROPS) | need
    files['ingredients/_tags.yml'] = [
        '# Listas para «tag:» en las recetas: vale cualquiera. Puedes añadir ítems de Minecraft o de otros módulos (tipo:id).', '',
        *(line for t, (n, members) in TAG.items() if t != '#stock' for line in (
            f'# {n}', f'{t[1:]}:', *(f'  - {q(ref(a))}' for a in members if a.startswith('mc:') or a in known))),
        '# Lo que sirve para compost', 'compostable:', '  - "rpgcooking:bran"', '  - "rpgcooking:corn_husk"',
        *(f'  - "minecraft:{i}"' for i in 'wheat_seeds rotten_flesh poisonous_potato short_grass kelp'.split())]
    for k, (es, en, pt, fb, shape, keys) in STATIONS.items():
        files[f'stations/{k}.yml'] = [f'{k}:', *head(es, en, pt, fb), *craft(shape, keys)]
    files['stations/_heat.yml'] = [
        '# Calor que da el bloque de debajo de una estación. Si se puede apagar (fogata, horno), solo calienta encendido.', '',
        'low:', '  - campfire', 'medium:', '  - furnace', '  - smoker', '  - blast_furnace', '  - magma_block', 'high:', '  - lava', '  - soul_campfire']
    files['stations/_fuel.yml'] = [
        '# Combustible del horno culinario: ticks de fuego por unidad (20 = 1 segundo). «#» es una lista de Minecraft.', '',
        'coal: 1600', 'charcoal: 1600', 'coal_block: 16000', 'blaze_rod: 2400', q('#logs') + ': 300', q('#planks') + ': 300']
    tools = ['# speed divide el tiempo de la receta; durability son los usos. Una receta pide el tipo de «utensil», de cualquier material.', '']
    for m, es, en, pt, uses, speed, item, fb in KNIVES:
        tools += [f'knife_{m}:', *head(f'Cuchillo de {es}', f'{en} Knife', f'Faca de {pt}', fb), '  utensil: knife', f'  durability: {uses}',
                  f'  speed: {speed}', *craft((' M', 'T '), dict(M=item, T=STICK)), '']
    for k, (es, en, pt, fb, shape, keys) in TOOLS.items():
        tools += [f'{k}:', *head(es, en, pt, fb), f'  utensil: {k}', '  durability: 200', *craft(shape, keys), '']
    files['utensils/utensils.yml'] = tools[:-1]
    vessels = ['# Recipientes: una receta gasta uno por unidad que sale, y vuelve al comerla o usarla.', '']
    for k, (es, en, pt, fb, shape, keys, n) in VESSELS.items():
        vessels += [f'{k}:', '  kind: vessel', *head(es, en, pt, fb), *craft(shape, keys, n), '']
    files['utensils/vessels.yml'] = vessels[:-1]
    files['utensils/book.yml'] = ['recipe_book:', '  kind: book', *head('Recetario', 'Cookbook', 'Livro de Receitas', 'BOOK'), '  max-stack: 1',
                                  *craft(('BW',), dict(B='minecraft:book', W='minecraft:wheat'))]
    files.update(garden())
    if '--force' not in sys.argv:
        files = {name: lines for name, lines in files.items() if not (RES / name).exists()}
    for name, lines in files.items():
        path = RES / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text('\n'.join(lines) + '\n', encoding='utf-8', newline='\n')
    print(len(files), 'archivos;', len(dishes), 'alimentos y', len(need) - len(dishes), 'preparaciones')


if __name__ == '__main__':
    main()
