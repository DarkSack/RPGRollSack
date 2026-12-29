import re,sys
from collections import Counter,OrderedDict
ST=OrderedDict([l.split('|') for l in """board|Tabla de cortar
mortar|Mortero
mill|Molino
mixer|Batidora
prep|Mesa de preparación
press|Prensa
pan|Sartén
grill|Parrilla
pot|Olla
oven|Horno culinario
smoker|Ahumador
rack|Secadero
evaporator|Pila de evaporación
fermenter|Fermentador
barrel|Barril de conservación
fridge|Refrigerador
banquet|Mesa de banquetes""".split('\n')])
SEC=dict(board=3,mortar=5,mill=10,mixer=6,prep=4,press=12,pan=12,grill=15,pot=30,oven=40,smoker=60,rack=120,evaporator=120,fermenter=240,barrel=600,fridge=60,banquet=4)
CROPS=OrderedDict(l.split('|') for l in """tomato|Tomate
onion|Cebolla
rice|Arroz
cabbage|Repollo
corn|Maíz
garlic|Ajo
chili|Chile
strawberry|Fresa
grape|Uva
lettuce|Lechuga
cucumber|Pepino
bell_pepper|Pimiento
coffee_cherry|Café
tea_leaf|Té
pineapple|Piña
bean|Frijol
zucchini|Calabacín
spinach|Espinaca
eggplant|Berenjena
lemon|Limón
orange|Naranja
golden_pippin|Manzana especial (reineta dorada)
vanilla_pod|Vainilla
cinnamon_bark|Canela
cilantro|Hierba: cilantro
basil|Hierba: albahaca
oregano|Hierba: orégano
peppercorn|Especia: pimienta
cumin|Especia: comino
ginger|Especia: jengibre
shiitake|Hongo culinario: shiitake
moon_lotus|Mágico: loto lunar
ember_root|Mágico: raíz de brasa
oat|Avena (añadido)
avocado|Aguacate (añadido)
olive|Aceituna (añadido)
soybean|Soja (añadido)""".split('\n'))
RAW=dict(water='Agua',milk='Leche')
MC=dict(wheat='Trigo',calcite='Calcita',egg='Huevo',sugar='Azúcar',cocoa_beans='Cacao',potato='Papa',carrot='Zanahoria',beef='Res cruda',porkchop='Cerdo crudo',chicken='Pollo crudo',mutton='Cordero crudo',cod='Bacalao',salmon='Salmón',bone='Hueso',apple='Manzana',sweet_berries='Bayas dulces',ice='Hielo',kelp='Alga',honey_bottle='Miel',brown_mushroom='Champiñón',glow_berries='Bayas luminosas',golden_carrot='Zanahoria dorada',beetroot='Remolacha',pumpkin='Calabaza',redstone='Redstone')
TAG={'#fruit':('Cualquier fruta',['mc:apple','strawberry','grape','orange','pineapple']),
'#berry':('Cualquier baya',['strawberry','mc:sweet_berries','mc:glow_berries']),
'#vegetable':('Cualquier vegetal',['tomato','zucchini','eggplant','bell_pepper','spinach','cabbage','cucumber','mc:carrot','mc:beetroot','mc:pumpkin']),
'#mushroom':('Cualquier hongo',['mc:brown_mushroom','shiitake']),
'#fish':('Cualquier pescado',['mc:cod','mc:salmon']),
'#stock':('Cualquier caldo',['vegetable_stock','chicken_stock','beef_stock','seafood_stock'])}
# id|nombre|cantidad|estación|ingredientes|recipiente|utensilio|subproducto
PROC="""
salt|Sal|4|evaporator|water*3
lime_powder|Cal|4|mortar|mc:calcite
flour|Harina|2|mill|mc:wheat*2|||bran
starter|Masa madre|2|fermenter|flour,water,#fruit|jar
bread_dough|Masa de pan|2|mixer|flour*4,water,salt,starter||roller
proofed_dough|Masa levada|2|fermenter|bread_dough*2
loaf|Hogaza|1|oven|proofed_dough||mold
bread_slice|Rebanada de pan|4|board|loaf||knife
breadcrumbs|Pan rallado|2|mortar|toast
enriched_dough|Masa enriquecida|2|mixer|flour*3,milk,butter,mc:egg,starter,refined_sugar||roller
proofed_enriched|Masa enriquecida levada|2|fermenter|enriched_dough*2
bun|Pan de hamburguesa|3|oven|proofed_enriched||tray
flour_dough|Masa de trigo|2|mixer|flour*2,oil,water,salt||roller
flour_tortilla|Tortilla de harina|4|pan|flour_dough*2||spatula
pasta_dough|Masa de pasta|2|mixer|flour*2,mc:egg,salt||roller
noodles|Fideos|3|prep|pasta_dough||knife
lasagna_sheet|Lámina de lasaña|3|prep|pasta_dough||roller
pastry_dough|Masa quebrada|2|mixer|flour*2,butter,water,salt||roller
batter|Rebozado|3|mixer|flour,mc:egg,water,salt
corn_kernels|Granos de maíz|3|board|corn||knife|corn_husk
nixtamal|Nixtamal|4|pot|corn_kernels*4,water,lime_powder||ladle
corn_dough|Masa de maíz|4|mortar|nixtamal*4,salt
corn_tortilla|Tortilla de maíz|4|pan|corn_dough*2||spatula
tortilla_chips|Totopos|4|pan|corn_tortilla*2,oil||spatula
oat_flakes|Copos de avena|2|mill|oat*2
cream|Crema|2|fridge|milk*3
butter|Mantequilla|2|mixer|cream*2,salt
curd|Cuajada|2|pot|milk*3,lemon||ladle
fresh_cheese|Queso fresco|2|press|curd*2,salt
cheese|Queso curado|3|barrel|fresh_cheese*2,salt
oil|Aceite|2|press|olive*3|bottle
vinegar|Vinagre|2|fermenter|grape*3,water|bottle
refined_sugar|Azúcar refinada|3|pot|mc:sugar*4,water
caramel|Caramelo|2|pan|refined_sugar*2,butter||spatula
vanilla_extract|Extracto de vainilla|3|barrel|vanilla_pod*2,refined_sugar,water|bottle
cinnamon_powder|Canela molida|3|mortar|cinnamon_bark*2
ground_pepper|Pimienta molida|3|mortar|peppercorn*2
dried_chili|Chile seco|2|rack|chili*2
chili_powder|Chile molido|3|mortar|dried_chili*2
dried_herbs|Hierbas secas|3|rack|basil,oregano
curry_powder|Polvo de curry|4|mortar|cumin*2,ginger,ground_pepper,chili_powder
vegetable_stock|Caldo de verduras|3|pot|#vegetable*2,onion,water*2,salt|bottle|ladle
chicken_stock|Caldo de pollo|3|pot|mc:chicken,onion,mc:carrot,water*2,salt|bottle|ladle
beef_stock|Caldo de res|3|pot|mc:bone*2,onion,garlic,water*2,ground_pepper|bottle|ladle
seafood_stock|Caldo de pescado|3|pot|#fish,onion,water*2,salt|bottle|ladle
chopped_vegetables|Vegetales cortados|3|board|#vegetable*2||knife
chopped_onion|Cebolla picada|2|board|onion||knife
minced_garlic|Ajo picado|2|board|garlic||knife
ground_beef|Carne picada|2|board|mc:beef||knife
beef_fillet|Filete de res|2|board|mc:beef||knife
chicken_cut|Pollo troceado|2|board|mc:chicken||knife
fish_fillet|Filete de pescado|2|board|#fish||knife
cured_pork|Cerdo curado|2|barrel|mc:porkchop*2,salt*2
bacon|Tocino ahumado|4|smoker|cured_pork*2
smoked_salmon|Salmón ahumado|2|smoker|smoke_brine,mc:salmon*2
smoke_brine|Salmuera|2|mixer|salt*2,water,refined_sugar
cooked_rice|Arroz cocido|3|pot|rice*3,water,salt||ladle
sushi_rice|Arroz para sushi|2|mixer|cooked_rice*2,vinegar,refined_sugar
nori|Alga nori|2|rack|mc:kelp*2
tomato_paste|Concentrado de tomate|2|rack|tomato*4,salt
tomato_sauce|Salsa de tomate|3|pot|tomato_paste,chopped_onion,minced_garlic,oil,dried_herbs|jar|ladle
roasted_tomato|Tomate asado|2|grill|tomato*2
roasted_chili|Chile asado|2|grill|chili*2
red_salsa|Salsa roja|3|mortar|roasted_tomato*2,roasted_chili,minced_garlic,salt|jar
adobo|Adobo|3|pot|dried_chili*2,vinegar,minced_garlic,cumin,oregano|jar|ladle
soy_sauce|Salsa de soja|3|barrel|soy_mash*2,water|bottle
soy_mash|Pasta de soja|2|fermenter|soybean*3,mc:wheat,salt
mayonnaise|Mayonesa|3|mixer|mc:egg,oil,lemon,salt|jar
dressing|Aderezo|3|mixer|oil,vinegar,dried_herbs,salt|jar
cooked_beans|Frijoles cocidos|3|pot|bean*3,water,salt,onion||ladle
fermented_cocoa|Cacao fermentado|3|fermenter|mc:cocoa_beans*3
roasted_cocoa|Cacao tostado|3|oven|fermented_cocoa*3||tray
cocoa_paste|Pasta de cacao|2|mill|roasted_cocoa*3
chocolate|Chocolate|3|mixer|cocoa_paste*2,refined_sugar,milk||mold
fruit_jam|Mermelada|3|pot|#berry*3,refined_sugar,lemon|jar|ladle
dried_fruit|Fruta seca|3|rack|#fruit*3
custard|Crema pastelera|2|pot|milk,mc:egg,refined_sugar,vanilla_extract||ladle
whipped_cream|Crema batida|2|mixer|cream*2,refined_sugar
cake_batter|Mezcla de pastel|2|mixer|flour*3,mc:egg*2,butter,refined_sugar,milk
sponge|Bizcocho|2|oven|cake_batter*2||mold
dried_coffee|Café seco|3|rack|coffee_cherry*3
roasted_coffee|Café tostado|3|pan|dried_coffee*3||spatula
ground_coffee|Café molido|3|mill|roasted_coffee*2
withered_tea|Té marchito|3|rack|tea_leaf*3
roasted_tea|Té tostado|3|pan|withered_tea*3||spatula
arcane_syrup|Jarabe arcano|2|pot|moon_lotus,refined_sugar,water|bottle|ladle
ember_paste|Pasta de brasa|2|mortar|ember_root,chili_powder
raisin_bran|Mezcla de semillas|3|mixer|bran*2,dried_fruit,mc:honey_bottle
"""
FOOD="""
@Desayunos
fried_eggs|Huevos fritos|1|pan|mc:egg*2,oil,salt|plate|spatula
scrambled_eggs|Huevos revueltos|1|pan|mc:egg*2,butter,milk,ground_pepper|plate|spatula
toast|Tostada|2|pan|bread_slice*2||spatula
pancakes|Panqueques|2|pan|flour*2,mc:egg,milk,butter,mc:honey_bottle|plate|spatula
oatmeal|Avena|2|pot|oat_flakes*2,milk,cinnamon_powder,dried_fruit|bowl|ladle
breakfast_sandwich|Sándwich de desayuno|2|prep|toast*2,fried_eggs,bacon,cheese||knife
fruit_and_cream|Fruta con crema|2|prep|#fruit*2,whipped_cream,mc:honey_bottle|bowl
@Sopas y guisos
tomato_soup|Sopa de tomate|2|pot|tomato_sauce,vegetable_stock,cream,basil|bowl|ladle
mushroom_soup|Sopa de hongos|2|pot|#mushroom*3,vegetable_stock,cream,ground_pepper|bowl|ladle
chicken_soup|Sopa de pollo|2|pot|chicken_cut,chicken_stock,noodles,chopped_vegetables|bowl|ladle
fish_soup|Sopa de pescado|2|pot|fish_fillet,seafood_stock,mc:potato,chopped_onion|bowl|ladle
vegetable_soup|Sopa de verduras|2|pot|chopped_vegetables*2,vegetable_stock,dried_herbs|bowl|ladle
beef_stew|Guiso de carne|3|pot|beef_fillet*2,beef_stock,mc:potato,mc:carrot,tomato_paste|bowl|ladle
lamb_stew|Estofado de cordero|3|pot|mc:mutton*2,beef_stock,chopped_vegetables,dried_herbs,minced_garlic|bowl|ladle
seafood_broth|Caldo de mariscos|2|pot|seafood_stock*2,mc:kelp,fish_fillet,ginger,chili_powder|bowl|ladle
@Carnes y platos principales
grilled_steak|Filete asado|1|grill|beef_fillet*2,butter,ground_pepper,salt|plate
roast_chicken|Pollo rostizado|2|oven|mc:chicken*2,butter,dried_herbs,lemon,salt|plate|tray
ribs|Costillas|2|smoker|mc:porkchop*2,adobo,mc:honey_bottle|plate
skewers|Brochetas|2|grill|beef_fillet,chopped_vegetables,oil,ground_pepper||skewer
burger|Hamburguesa|1|prep|bun,beef_patty,cheese,lettuce,mayonnaise|plate
pizza|Pizza|1|oven|pizza_base,tomato_sauce,cheese,basil||tray
pasta|Pasta|2|pot|noodles*2,tomato_sauce,cheese,basil|plate|ladle
lasagna|Lasaña|3|oven|lasagna_sheet*3,meat_ragu,cream,cheese|plate|tray
grilled_fish|Pescado a la parrilla|1|grill|fish_fillet*2,lemon,oil,dried_herbs|plate
@Cocina mexicana
beef_taco|Tacos de carne|2|prep|corn_tortilla*2,grilled_steak,chopped_onion,cilantro,red_salsa
chicken_taco|Tacos de pollo|2|prep|corn_tortilla*2,adobo_chicken,chopped_onion,cilantro,red_salsa
fish_taco|Tacos de pescado|2|prep|corn_tortilla*2,fried_fish,cabbage,mayonnaise,lemon
quesadilla|Quesadillas|2|pan|corn_tortilla*2,fresh_cheese,red_salsa|plate|spatula
burrito|Burritos|2|prep|flour_tortilla*2,ground_beef_cooked,refried_beans,mexican_rice,fresh_cheese
tamales|Tamales|4|pot|corn_dough*3,butter,adobo_chicken,corn_husk*2,salt||ladle
enchiladas|Enchiladas|2|oven|corn_tortilla*3,adobo,adobo_chicken,fresh_cheese,cream|plate|tray
pozole|Pozole|3|pot|nixtamal*3,mc:porkchop,chicken_stock,dried_chili,cabbage,oregano|bowl|ladle
chilaquiles|Chilaquiles|2|pan|tortilla_chips*3,red_salsa,fresh_cheese,cream,chopped_onion|plate|spatula
refried_beans|Frijoles preparados|2|pan|cooked_beans*2,oil,chopped_onion,fresh_cheese|bowl|spatula
guacamole|Guacamole|2|mortar|avocado*2,tomato,chopped_onion,cilantro,lemon,salt|bowl
mexican_rice|Arroz mexicano|2|pan|rice*2,tomato_paste,chicken_stock,minced_garlic,oil|bowl|spatula
@Cocina asiática
sushi|Sushi|3|prep|sushi_rice*2,nori,smoked_salmon,cucumber,soy_sauce|plate|knife
ramen|Ramen|2|pot|noodles*2,beef_stock,soy_sauce,mc:egg,shiitake,nori|bowl|ladle
fried_rice|Arroz frito|2|pan|cooked_rice*2,mc:egg,chopped_vegetables,soy_sauce,oil|bowl|spatula
dumplings|Dumplings|4|pot|dumpling_wrapper*4,ground_beef,cabbage,ginger,soy_sauce|plate|ladle
stir_fried_noodles|Fideos salteados|2|pan|noodles*2,chicken_cut,chopped_vegetables,soy_sauce,oil|bowl|spatula
tempura|Tempura|2|pan|batter*2,eggplant,zucchini,oil,soy_sauce|plate|spatula
rice_balls|Bolas de arroz|3|prep|sushi_rice*2,nori,smoked_salmon
curry|Curry|3|pot|curry_powder,chicken_cut,cooked_rice*2,mc:potato,vegetable_stock,cream|bowl|ladle
@Postres
cookies|Galletas|6|oven|flour*2,butter,refined_sugar,mc:egg,chocolate||tray
cake|Pastel|1|prep|sponge*2,whipped_cream*2,fruit_jam,strawberry|plate|spatula
tart|Tarta|2|oven|pastry_dough*2,custard,#fruit*2|plate|mold
brownie|Brownies|4|oven|cake_batter,chocolate*2,butter||tray
ice_cream|Helado|2|fridge|cream*2,custard,vanilla_extract,mc:ice|bowl
pudding|Pudín|2|fridge|custard*2,caramel|plate
sweet_bread|Pan dulce|3|oven|proofed_enriched,refined_sugar,butter,cinnamon_powder||tray
churros|Churros|4|pan|flour_dough*2,oil,refined_sugar,cinnamon_powder||spatula
caramel_fruit|Fruta caramelizada|2|prep|#fruit*2,caramel||skewer
@Bebidas
coffee|Café|2|pot|ground_coffee,water*2|cup
tea|Té|2|pot|roasted_tea,water*2|cup
hot_chocolate|Chocolate caliente|2|pot|chocolate,milk*2,cinnamon_powder|cup|ladle
lemonade|Limonada|2|mixer|lemon*2,refined_sugar,water*2|glass
juice|Jugos|2|press|#fruit*3|glass
smoothie|Batidos|2|mixer|#berry*2,milk,mc:honey_bottle,mc:ice|glass
fruit_water|Agua de frutas|3|mixer|#fruit,water*3,refined_sugar|glass
spark_tonic|Bebida energética (tónico chispa)|2|mixer|ground_coffee,orange,refined_sugar,water,mc:redstone|bottle
moon_infusion|Infusión mágica (lunar)|2|pot|arcane_syrup,roasted_tea,water*2|cup|ladle
@Banquetes
meat_feast|Banquete de carne|1|banquet|roast_chicken*2,ribs*2,grilled_steak*2,loaf|tray_large
veggie_feast|Banquete vegetariano|1|banquet|vegetable_soup*2,pasta*2,guacamole,garden_salad*2|tray_large
seafood_feast|Banquete de mariscos|1|banquet|grilled_fish*2,sushi*2,seafood_broth*2,lemonade*2|tray_large
festive_feast|Banquete festivo|1|banquet|tamales*4,pozole*2,cake,hot_chocolate*2|tray_large
adventurer_feast|Banquete de aventureros|1|banquet|beef_stew*3,loaf,cheese*2,juice*2|tray_large
legendary_feast|Banquete legendario|1|banquet|festive_feast,lasagna*2,arcane_meal,golden_cider*2|tray_large
@Alimentos RPG
explorer_ration|Ración de explorador|3|prep|raisin_bran*2,dried_fruit,bacon,cheese
miner_ration|Ración de minero|3|prep|flour_tortilla*2,refried_beans,bacon,potato_hash
warrior_meal|Comida del guerrero|1|prep|grilled_steak,fried_eggs,potato_hash,ember_paste|plate
revitalizing_soup|Sopa revitalizante|2|pot|chicken_stock,ginger,garlic,mc:golden_carrot,spinach|bowl|ladle
focus_infusion|Infusión de concentración|2|pot|roasted_tea,moon_lotus,mc:honey_bottle,water*2|cup|ladle
endurance_meal|Comida de resistencia|2|prep|cooked_rice*2,grilled_fish,mc:egg,avocado,soy_sauce|bowl
arcane_meal|Alimento arcano|1|oven|pastry_dough,arcane_syrup,shiitake,fresh_cheese,mc:glow_berries|plate|mold
expedition_feast|Banquete de expedición|1|banquet|explorer_ration*2,miner_ration*2,endurance_meal*2,coffee*2|tray_large
"""
AUX="""
beef_patty|Carne de hamburguesa|2|grill|ground_beef*2,breadcrumbs,salt,ground_pepper
pizza_base|Base de pizza|2|prep|proofed_dough,oil||roller
meat_ragu|Ragú de carne|2|pot|ground_beef*2,tomato_sauce,beef_stock|jar|ladle
adobo_chicken|Pollo adobado|2|pan|chicken_cut*2,adobo||spatula
fried_fish|Pescado rebozado|2|pan|fish_fillet*2,batter,oil||spatula
ground_beef_cooked|Carne guisada|2|pan|ground_beef*2,chili_powder,chopped_onion||spatula
dumpling_wrapper|Oblea|6|prep|pasta_dough||roller
garden_salad|Ensalada de la huerta|2|prep|lettuce,tomato,cucumber,dressing|bowl|knife
golden_cider|Sidra dorada (sin alcohol)|2|fermenter|golden_pippin*3,cinnamon_powder|glass
potato_hash|Papas doradas|2|pan|mc:potato*2,oil,chopped_onion,salt||spatula
"""
R=OrderedDict();CAT={}
def load(t,kind):
    c=kind
    for l in t.strip().split('\n'):
        if l[0]=='@': c=l[1:];continue
        p=(l.split('|')+['']*4)[:8]
        assert p[0] not in R,p[0]
        ing=[(a.split('*')[0],int(a.split('*')[1]) if '*' in a else 1) for a in p[4].split(',')]
        assert p[3] in ST,l; assert len(ing)<=6,l; assert len({i for i,_ in ing})==len(ing),l
        R[p[0]]=dict(name=p[1],n=int(p[2]),st=p[3],ing=ing,ves=p[5],tool=p[6],by=p[7]);CAT[p[0]]=c
load(PROC,'PROC');load(AUX,'AUX');load(FOOD,'FOOD')
BY={r['by']:k for k,r in R.items() if r['by']}
BYN={'bran':'Salvado','corn_husk':'Hoja de maíz'}
def name(i):
    if i.startswith('mc:'):return MC[i[3:]]
    if i in TAG:return TAG[i][0]
    return R[i]['name'] if i in R else CROPS.get(i) or RAW.get(i) or BYN[i]
def deps(i):
    return TAG[i][1] if i in TAG else [i]
def leaf(i): return i.startswith('mc:') or i in CROPS or i in RAW
def closure(i,seen=None,stack=()):
    seen=set() if seen is None else seen
    assert i not in stack,('CICLO',stack,i)
    if i in BY: i=BY[i]
    if i in TAG:
        for a in TAG[i][1]: assert leaf(a) or a in R,a
        i=TAG[i][1][0]
        if leaf(i): return seen
    if leaf(i): name(i);return seen
    assert i in R,('FALTA',i)
    if i in seen:return seen
    for a,_ in R[i]['ing']: closure(a,seen,stack+(i,))
    seen.add(i);return seen
def depth(i):
    i=BY.get(i,i)
    if i in TAG:i=TAG[i][1][0]
    return 0 if leaf(i) else 1+max(depth(a) for a,_ in R[i]['ing'])
def path(i):
    i=BY.get(i,i)
    if i in TAG:i=TAG[i][1][0]
    return 0 if leaf(i) else SEC[R[i]['st']]+max(path(a) for a,_ in R[i]['ing'])
def crops(i):
    out=set()
    for r in closure(i):
        for a,_ in R[r]['ing']:
            a=deps(a)[0] if a in TAG else a
            if a in CROPS: out.add(a)
    return out
for k in R: closure(k)
used={BY.get(a,a) for r in R.values() for i,_ in r['ing'] for a in deps(i)}|{a for r in R.values() for i,_ in r['ing'] for a in deps(i)}
foods=[k for k in R if CAT[k] not in('PROC','AUX')]
if __name__=='__main__':
    print('alimentos',len(foods),'procesados',sum(c=='PROC' for c in CAT.values()),'aux',sum(c=='AUX' for c in CAT.values()),'recetas',len(R),'cultivos',len(CROPS),'estaciones',len(ST))
    print('sin uso:',[k for k in list(CROPS)+[k for k in R if k not in foods] if k not in used], 'mc sin uso',[m for m in MC if 'mc:'+m not in used])
    print('estaciones',Counter(r['st'] for r in R.values()))
    print('simples',[(k,len(closure(k))) for k in foods if len(closure(k))<4])
    for k in ['loaf','toast','beef_taco','burger','pizza','ramen','legendary_feast']: print(k,'pasos',len(closure(k)),'prof',depth(k),'min',round(path(k)/60,1))
    s=sorted(len(closure(k)) for k in foods);print('mediana pasos',s[len(s)//2],s)
