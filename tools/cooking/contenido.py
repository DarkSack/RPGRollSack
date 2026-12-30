"""Escribe los YAML de contenido a partir de catalogo.py y de los cultivos de aquí. Después mandan los YAML.

    python tools/cooking/contenido.py [--force]     sin --force solo escribe los archivos que faltan
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from catalogo import BYN, CAT, CROPS, R, SEC, ST, TAG, closure, crops, foods  # noqa: E402

RES = Path(__file__).resolve().parents[2] / 'cooking' / 'src' / 'main' / 'resources'
# Los cultivos de la 0.2.0, que van primero en _raw.yml.
C1 = set('tomato onion garlic corn chili lemon olive basil oregano peppercorn strawberry cilantro bean cinnamon_bark'.split())
S1 = list(ST)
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
fruit_water|Fruit Water|Água de Frutas|HONEY_BOTTLE
breadcrumbs|Breadcrumbs|Farinha de Rosca|GLOWSTONE_DUST
bun|Burger Bun|Pão de Hambúrguer|BREAD
flour_tortilla|Flour Tortilla|Tortilha de Trigo|COOKIE
lasagna_sheet|Lasagna Sheet|Folha de Lasanha|PAPER
pastry_dough|Pastry Dough|Massa Podre|CLAY_BALL
batter|Batter|Massa de Empanar|MUSHROOM_STEW
oat_flakes|Rolled Oats|Flocos de Aveia|WHEAT_SEEDS
cheese|Aged Cheese|Queijo Curado|SPONGE
vinegar|Vinegar|Vinagre|HONEY_BOTTLE
vanilla_extract|Vanilla Extract|Extrato de Baunilha|HONEY_BOTTLE
dried_chili|Dried Chili|Pimenta Seca|RED_DYE
chili_powder|Chili Powder|Pimenta em Pó|REDSTONE
curry_powder|Curry Powder|Curry em Pó|GLOWSTONE_DUST
ground_beef|Ground Beef|Carne Moída|BEEF
cured_pork|Cured Pork|Porco Curado|PORKCHOP
bacon|Smoked Bacon|Bacon Defumado|COOKED_PORKCHOP
smoked_salmon|Smoked Salmon|Salmão Defumado|COOKED_SALMON
smoke_brine|Brine|Salmoura|HONEY_BOTTLE
cooked_rice|Cooked Rice|Arroz Cozido|BOWL
sushi_rice|Sushi Rice|Arroz de Sushi|BOWL
nori|Nori|Alga Nori|DRIED_KELP
adobo|Adobo|Adobo|HONEY_BOTTLE
soy_sauce|Soy Sauce|Molho de Soja|HONEY_BOTTLE
soy_mash|Soy Mash|Pasta de Soja|BROWN_DYE
mayonnaise|Mayonnaise|Maionese|HONEY_BOTTLE
dressing|Dressing|Molho de Salada|HONEY_BOTTLE
dried_fruit|Dried Fruit|Frutas Secas|SWEET_BERRIES
custard|Custard|Creme de Confeiteiro|MUSHROOM_STEW
dried_coffee|Dried Coffee|Café Seco|COCOA_BEANS
roasted_coffee|Roasted Coffee|Café Torrado|COCOA_BEANS
ground_coffee|Ground Coffee|Café Moído|BROWN_DYE
withered_tea|Withered Tea|Chá Murcho|DEAD_BUSH
roasted_tea|Roasted Tea|Chá Torrado|DRIED_KELP
arcane_syrup|Arcane Syrup|Xarope Arcano|DRAGON_BREATH
ember_paste|Ember Paste|Pasta de Brasa|MAGMA_CREAM
raisin_bran|Seed Mix|Mistura de Sementes|MELON_SEEDS
beef_patty|Burger Patty|Carne de Hambúrguer|COOKED_BEEF
pizza_base|Pizza Base|Base de Pizza|CLAY_BALL
meat_ragu|Meat Ragu|Ragu de Carne|HONEY_BOTTLE
adobo_chicken|Adobo Chicken|Frango no Adobo|COOKED_CHICKEN
fried_fish|Battered Fish|Peixe Empanado|COOKED_COD
ground_beef_cooked|Seasoned Beef|Carne Refogada|COOKED_BEEF
dumpling_wrapper|Dumpling Wrapper|Massa de Guioza|PAPER
potato_hash|Golden Potatoes|Batatas Douradas|BAKED_POTATO
oatmeal|Oatmeal|Mingau de Aveia|MUSHROOM_STEW
breakfast_sandwich|Breakfast Sandwich|Sanduíche de Café da Manhã|BREAD
seafood_broth|Seafood Broth|Caldo de Frutos do Mar|RABBIT_STEW
ribs|Ribs|Costelas|COOKED_PORKCHOP
burger|Burger|Hambúrguer|BREAD
pizza|Pizza|Pizza|PUMPKIN_PIE
pasta|Pasta|Macarronada|PUMPKIN_PIE
lasagna|Lasagna|Lasanha|PUMPKIN_PIE
chicken_taco|Chicken Tacos|Tacos de Frango|BREAD
fish_taco|Fish Tacos|Tacos de Peixe|BREAD
burrito|Burritos|Burritos|BREAD
tamales|Tamales|Tamales|BAKED_POTATO
enchiladas|Enchiladas|Enchiladas|PUMPKIN_PIE
pozole|Pozole|Pozole|RABBIT_STEW
guacamole|Guacamole|Guacamole|MUSHROOM_STEW
mexican_rice|Mexican Rice|Arroz Mexicano|RABBIT_STEW
sushi|Sushi|Sushi|COOKED_SALMON
ramen|Ramen|Ramen|RABBIT_STEW
fried_rice|Fried Rice|Arroz Frito|RABBIT_STEW
dumplings|Dumplings|Guiozas|BAKED_POTATO
stir_fried_noodles|Stir-Fried Noodles|Macarrão Salteado|RABBIT_STEW
tempura|Tempura|Tempurá|COOKED_COD
rice_balls|Rice Balls|Bolinhos de Arroz|BAKED_POTATO
curry|Curry|Curry|RABBIT_STEW
tart|Fruit Tart|Torta de Frutas|PUMPKIN_PIE
ice_cream|Ice Cream|Sorvete|MUSHROOM_STEW
pudding|Pudding|Pudim|MUSHROOM_STEW
coffee|Coffee|Café|MUSHROOM_STEW
tea|Tea|Chá|MUSHROOM_STEW
spark_tonic|Spark Tonic|Tônico Faísca|HONEY_BOTTLE
moon_infusion|Moon Infusion|Infusão Lunar|MUSHROOM_STEW
explorer_ration|Explorer's Ration|Ração de Explorador|BREAD
miner_ration|Miner's Ration|Ração de Minerador|BREAD
warrior_meal|Warrior's Meal|Refeição do Guerreiro|COOKED_BEEF
revitalizing_soup|Revitalizing Soup|Sopa Revitalizante|RABBIT_STEW
focus_infusion|Focus Infusion|Infusão de Concentração|MUSHROOM_STEW
endurance_meal|Endurance Meal|Refeição de Resistência|RABBIT_STEW
arcane_meal|Arcane Pie|Torta Arcana|PUMPKIN_PIE
garden_salad|Garden Salad|Salada da Horta|BEETROOT_SOUP
golden_cider|Golden Cider|Sidra Dourada|HONEY_BOTTLE
meat_feast|Roast Feast|Banquete de Carne|COOKED_BEEF
veggie_feast|Garden Feast|Banquete Vegetariano|BEETROOT_SOUP
seafood_feast|Seafood Feast|Banquete de Frutos do Mar|COOKED_SALMON
festive_feast|Festive Feast|Banquete Festivo|CAKE
adventurer_feast|Adventurers' Feast|Banquete dos Aventureiros|RABBIT_STEW
legendary_feast|Legendary Feast|Banquete Lendário|ENCHANTED_GOLDEN_APPLE
expedition_feast|Expedition Feast|Banquete de Expedição|BUNDLE
"""
NAMES = {l.split('|')[0]: l.split('|')[1:] for l in NAMES.strip().split('\n')}
SPANISH = {'golden_cider': 'Sidra dorada', 'cilantro': 'Cilantro', 'basil': 'Albahaca', 'oregano': 'Orégano', 'peppercorn': 'Pimienta en grano', 'olive': 'Aceituna',
           'coffee_cherry': 'Cereza de café', 'tea_leaf': 'Hojas de té', 'golden_pippin': 'Reineta dorada', 'vanilla_pod': 'Vaina de vainilla',
           'cumin': 'Comino', 'ginger': 'Jengibre', 'shiitake': 'Shiitake', 'moon_lotus': 'Loto lunar', 'ember_root': 'Raíz de brasa',
           'oat': 'Avena en grano', 'avocado': 'Aguacate', 'soybean': 'Soja', 'spark_tonic': 'Tónico chispa', 'moon_infusion': 'Infusión lunar'}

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
    'smoker': ('Ahumador', 'Smoker', 'Defumador', 'SMOKER', ('III', 'WTW', 'BKB'), dict(I=IRON, W='minecraft:dark_oak_planks', T='minecraft:tripwire_hook', B=BRICKS, K='minecraft:campfire')),
    'barrel': ('Barril de conservación', 'Aging Barrel', 'Barril de Cura', 'BARREL', ('CWC', 'WBW', 'S S'), dict(C=C_, W=W, B=BARREL, S=SLAB)),
    'banquet': ('Mesa de banquetes', 'Banquet Table', 'Mesa de Banquetes', 'CARTOGRAPHY_TABLE', ('NGN', 'WWW', 'W W'), dict(N='minecraft:red_carpet', G='minecraft:gold_ingot', W=W)),
    'pantry': ('Despensa', 'Pantry', 'Despensa', 'BARREL', ('WNW', 'W W', 'WCW'), dict(W=W, N='minecraft:white_carpet', C=BARREL)),
    'counter': ('Encimera', 'Counter', 'Bancada', 'SMOOTH_STONE', ('SSS', 'WWW'), dict(S='minecraft:smooth_stone_slab', W=W)),
    'table': ('Mesa de restaurante', 'Restaurant Table', 'Mesa de Restaurante', 'OAK_PLANKS', ('NNN', ' W ', 'WWW'), dict(N='minecraft:white_carpet', W=W)),
    'planter': ('Maceta', 'Planter', 'Vaso de Plantio', 'FLOWER_POT', ('B B', 'BDB', 'BBB'), dict(B=BRICK, D='minecraft:dirt')),
    'trellis': ('Enrejado', 'Trellis', 'Treliça', 'LADDER', ('T T', 'TST', 'T T'), dict(T=STICK, S='minecraft:string')),
    'greenhouse': ('Invernadero', 'Greenhouse', 'Estufa', 'GLASS', ('GGG', 'GCG', 'III'), dict(G=GLASS, C=C_, I=IRON)),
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
GEAR = {
    'ingredient_bag': ('Bolsa de ingredientes', 'Ingredient Bag', 'Bolsa de Ingredientes', 'BUNDLE', ('SLS', 'L L', 'LLL'),
                       dict(S='minecraft:string', L='minecraft:leather')),
    'cooking_apron': ('Delantal', 'Apron', 'Avental', 'LEATHER_CHESTPLATE', ('S S', 'NNN', 'NRN'),
                      dict(S='minecraft:string', N='minecraft:white_wool', R='minecraft:red_dye')),
    'cooking_gloves': ('Guantes de cocina', 'Oven Gloves', 'Luvas de Cozinha', 'RABBIT_HIDE', ('N N', 'L L'),
                       dict(N='minecraft:red_wool', L='minecraft:leather'))}
VESSELS = {
    'jar': ('Tarro', 'Jar', 'Pote', 'GLASS_BOTTLE', ('L', 'G', 'G'), dict(L=SLAB, G=GLASS), 4),
    'plate': ('Plato', 'Plate', 'Prato', 'BOWL', ('BBB',), dict(B=BRICK), 4),
    'cup': ('Taza', 'Cup', 'Xícara', 'FLOWER_POT', ('B B', ' B '), dict(B='minecraft:clay_ball'), 4),
    'glass': ('Vaso', 'Glass', 'Copo', 'GLASS_BOTTLE', ('G G', 'G G'), dict(G='minecraft:glass_pane'), 4),
    'tray_large': ('Bandeja de banquete', 'Feast Platter', 'Bandeja de Banquete', 'LIGHT_WEIGHTED_PRESSURE_PLATE', ('N N', 'CCC'), dict(N='minecraft:gold_nugget', C=C_), 1)}

# efecto de effects.yml: los platos que lo dan
EFFECTS = {
    'morning': 'fried_eggs scrambled_eggs toast pancakes oatmeal breakfast_sandwich',
    'homely': 'tomato_soup mushroom_soup chicken_soup fish_soup vegetable_soup beef_stew lamb_stew refried_beans curry pasta lasagna',
    'brawny': 'grilled_steak roast_chicken skewers ribs burger pizza',
    'spicy': 'beef_taco quesadilla chilaquiles chicken_taco burrito tamales enchiladas pozole guacamole mexican_rice',
    'tide': 'grilled_fish seafood_broth fish_taco sushi',
    'sweet': 'cookies cake brownie sweet_bread churros caramel_fruit fruit_and_cream tart ice_cream pudding',
    'refreshed': 'lemonade juice smoothie fruit_water',
    'cozy': 'hot_chocolate tea',
    'nimble': 'ramen fried_rice dumplings stir_fried_noodles tempura rice_balls',
    'awake': 'coffee spark_tonic',
    'moonlit': 'moon_infusion',
    'explorer': 'explorer_ration',
    'miner': 'miner_ration',
    'warrior': 'warrior_meal',
    'revitalized': 'revitalizing_soup',
    'focused': 'focus_infusion',
    'enduring': 'endurance_meal',
    'arcane': 'arcane_meal',
    'roasted': 'meat_feast',
    'garden': 'veggie_feast',
    'high_tide': 'seafood_feast',
    'party': 'festive_feast',
    'fellowship': 'adventurer_feast',
    'legend': 'legendary_feast',
    'expedition': 'expedition_feast',
}
# Lo que dura siempre si se enciende la conservación: granos, especias, raciones y lo que se cambia por comida de Minecraft.
KEEPS = set('''rice bean soybean oat peppercorn cumin cinnamon_bark vanilla_pod bran corn_husk explorer_ration miner_ration loaf cake cookies
    lime_powder breadcrumbs cinnamon_powder ground_pepper chili_powder curry_powder refined_sugar roasted_coffee roasted_tea roasted_cocoa chocolate
    raisin_bran starter soy_mash fermented_cocoa golden_cider'''.split())
PORTIONS = {'expedition_feast': 6, 'festive_feast': 10, 'legendary_feast': 12}  # los demás, 8
DRINKS = {i for i in R if CAT[i] == 'Bebidas'} | {'focus_infusion'}
BROTHS = {'seafood_broth', 'pozole', 'ramen'}
EFFECT = {dish: e for e, dishes in EFFECTS.items() for dish in dishes.split()}


# De qué especialidad es cada cosa. Los postres y las bebidas van por su categoría.
SPECIALTY = {k: name for name, ids in {
    'bakery': '''flour starter bread_dough proofed_dough loaf bread_slice breadcrumbs enriched_dough proofed_enriched bun flour_dough flour_tortilla
        pasta_dough noodles lasagna_sheet corn_dough corn_tortilla tortilla_chips oat_flakes dumpling_wrapper pizza_base toast pizza lasagna
        breakfast_sandwich tamales sweet_bread''',
    'grill': '''ground_beef beef_fillet chicken_cut fish_fillet cured_pork bacon smoke_brine smoked_salmon roasted_tomato roasted_chili beef_patty adobo_chicken
        fried_fish ground_beef_cooked potato_hash fried_eggs scrambled_eggs grilled_steak roast_chicken ribs skewers burger grilled_fish beef_taco
        chicken_taco fish_taco quesadilla burrito chilaquiles fried_rice stir_fried_noodles tempura warrior_meal miner_ration meat_feast''',
    'stews': '''vegetable_stock chicken_stock beef_stock seafood_stock chopped_vegetables chopped_onion minced_garlic nixtamal cooked_rice sushi_rice tomato_paste
        tomato_sauce red_salsa adobo cooked_beans meat_ragu curry_powder tomato_soup mushroom_soup chicken_soup fish_soup vegetable_soup beef_stew
        lamb_stew seafood_broth pasta enchiladas pozole refried_beans guacamole mexican_rice sushi ramen dumplings rice_balls curry oatmeal
        revitalizing_soup endurance_meal garden_salad veggie_feast seafood_feast adventurer_feast''',
    'pastry': '''pastry_dough batter cream butter refined_sugar caramel vanilla_extract cinnamon_powder cocoa_paste chocolate fruit_jam custard whipped_cream
        cake_batter sponge pancakes fruit_and_cream arcane_meal''',
    'drinks': 'dried_coffee roasted_coffee ground_coffee withered_tea roasted_tea arcane_syrup golden_cider focus_infusion',
}.items() for k in ids.split()}
for k in R:
    if CAT[k] in ('Postres', 'Bebidas'):
        SPECIALTY.setdefault(k, 'pastry' if CAT[k] == 'Postres' else 'drinks')
assert set(SPECIALTY) <= set(R), set(SPECIALTY) - set(R)

# Los platos cerrados; los demás se saben desde el principio.
UNLOCK = {k: f'{{level: {level}}}' for level, ids in {
    5: 'ribs tart smoothie', 8: 'pizza fish_taco chilaquiles ice_cream', 10: 'burrito tamales dumplings', 12: 'lasagna enchiladas curry pudding',
    15: 'pozole sushi ramen tempura', 18: 'endurance_meal spark_tonic warrior_meal', 20: 'revitalizing_soup focus_infusion moon_infusion',
    25: 'arcane_meal'}.items() for k in ids.split()}
UNLOCK.update({k: f'{{dish: {dish}}}' for k, dish in dict(
    burger='grilled_steak', cake='cookies', seafood_broth='fish_soup', stir_fried_noodles='fried_rice').items()})
UNLOCK.update({k: f'{{challenge: {c}}}' for k, c in dict(
    adventurer_feast='first_menu', expedition_feast='varied_table', festive_feast='home_cook', meat_feast='daily_bread', veggie_feast='stock_pot',
    seafood_feast='good_hand', legendary_feast='fine_dining').items()})
assert set(UNLOCK) <= set(foods), set(UNLOCK) - set(foods)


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


# Los que por la cuenta de Effort darían menos que lo mismo asado en un horno de Minecraft. El helado, para no quedar por debajo de la fruta con crema
HUNGER = {'ribs': 12, 'ice_cream': 9, 'grilled_steak': 10, 'roast_chicken': 8, 'fruit_and_cream': 8}


def cooked(i):
    r = R[i]
    out = [f'{i}:', *head(SPANISH.get(i, r['name']), *NAMES[i])]
    if i in DRINKS:
        out.append('  kind: drink')
    if i.endswith('_feast'):
        out += ['  kind: feast', f'  portions: {PORTIONS.get(i, 8)}']
    if i in KEEPS:
        out.append('  keeps: always')
    if r['ves']:
        out.append(f'  vessel: {q(VESSEL.get(r["ves"], "rpgcooking:" + r["ves"]))}')
    if i in EFFECT:
        out.append(f'  effect: {EFFECT[i]}')
    if i.endswith(('_soup', '_stew')) or i in BROTHS:
        out.append('  hydration: 15')
    if i in HUNGER:
        out.append(f'  hunger: {HUNGER[i]}')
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
    if i in SPECIALTY:
        out.append(f'    specialty: {SPECIALTY[i]}')
    if i in UNLOCK:
        out.append(f'    unlock: {UNLOCK[i]}')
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
             '- {item: "rpgcooking:compost"}', '- {item: "minecraft:dried_kelp", amount: 2}'),
            ('quality_fertilizer', 'Abono de calidad', 'Quality Fertilizer', 'Adubo de Qualidade', 'YELLOW_DYE', 'mortar',
             '- {item: "rpgcooking:compost"}', '- {item: "minecraft:glowstone_dust", amount: 2}')]
    out = ['# Compost y abonos: se usan con un clic sobre un cultivo.', '']
    for k, es, en, pt, fb, st, *parts in rows:
        out += [f'{k}:', '  kind: fertilizer', *head(es, en, pt, fb), '  recipe:', f'    station: {st}', '    ingredients:',
                *('      ' + p for p in parts), '    amount: 2', f'    duration_ticks: {SEC[st] * 20}', '']
    files['ingredients/fertilizers.yml'] = out[:-1]
    return files


def main():
    files = {}
    dishes = [k for k in foods if {R[i]['st'] for i in closure(k)} <= set(S1)]
    need = set().union(*(closure(k) for k in dishes))
    for k in dishes:
        files[f'foods/{k}.yml'] = cooked(k)
    for st in S1:
        block = [line for k in R if k in need and k not in dishes and R[k]['st'] == st for line in (*cooked(k), '')]
        if block:
            files[f'ingredients/{st}.yml'] = [f'# Preparaciones de: {STATIONS[st][0].lower()}. Las claves, en recipes/_reference_full.yml', '', *block[:-1]]
    raw = ['# Lo que se cosecha o sobra de otra receta: no tiene receta propia.', '']
    for k in [*(c for c in CROPS if c in C1), *(c for c in CROPS if c not in C1), *BYN]:
        raw += [f'{k}:', '  kind: raw', *head(SPANISH.get(k) or CROPS.get(k) or BYN[k], *NAMES[k]), *(['  keeps: always'] if k in KEEPS else [])]
    raw += ['# Lo que es cualquier comida pasada, si se enciende la conservación en config.yml.', 'spoiled_food:', '  kind: raw',
            *head('Comida pasada', 'Spoiled Food', 'Comida Estragada', 'ROTTEN_FLESH'), '  keeps: always']
    files['ingredients/_raw.yml'] = raw
    known = set(CROPS) | need
    files['ingredients/_tags.yml'] = [
        '# Listas para «tag:» en las recetas: vale cualquiera. Puedes añadir ítems de Minecraft o de otros módulos (tipo:id).', '',
        *(line for t, (n, members) in TAG.items() if t != '#stock' for line in (
            f'# {n}', f'{t[1:]}:', *(f'  - {q(ref(a))}' for a in members if a.startswith('mc:') or a in known))),
        '# Lo que sirve para compost', 'compostable:', '  - "rpgcooking:bran"', '  - "rpgcooking:corn_husk"', '  - "rpgcooking:spoiled_food"',
        *(f'  - "minecraft:{i}"' for i in 'wheat_seeds rotten_flesh poisonous_potato short_grass kelp'.split())]
    for k, (es, en, pt, fb, shape, keys) in STATIONS.items():
        files[f'stations/{k}.yml'] = [f'{k}:', *head(es, en, pt, fb), *craft(shape, keys)]
    files['stations/_heat.yml'] = [
        '# Calor que da el bloque de debajo de una estación. Si se puede apagar (fogata, horno), solo calienta encendido.', '',
        'low:', '  - campfire', 'medium:', '  - furnace', '  - smoker', '  - blast_furnace', '  - magma_block', 'high:', '  - lava', '  - soul_campfire']
    files['stations/_fuel.yml'] = [
        '# Combustible del horno culinario y del ahumador: ticks de fuego por unidad (20 = 1 segundo). «#» es una lista de Minecraft.', '',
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
    gear = ['# Lo que lleva encima quien cocina. El delantal se pone en el pecho y da más experiencia; los guantes, en la otra mano, hacen que lo que',
            '# lleva calor tarde menos; la bolsa guarda nueve pilas de comida. Clic derecho para abrir la bolsa y el mortero.', '',
            'portable_mortar:', *head('Mortero portátil', 'Portable Mortar', 'Pilão Portátil', 'BOWL'), '  utensil: mortar', '  durability: 200',
            *craft((' T', 'SB'), dict(T=STICK, S=S_, B='minecraft:bowl')), '']
    for k, (es, en, pt, fb, shape, keys) in GEAR.items():
        gear += [f'{k}:', f'  kind: {k.split("_")[-1]}', *head(es, en, pt, fb), '  max-stack: 1', *craft(shape, keys), '']
    files['utensils/gear.yml'] = gear[:-1]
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
