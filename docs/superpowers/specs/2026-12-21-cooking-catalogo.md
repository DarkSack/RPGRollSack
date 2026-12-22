# RPGRoll Cooking: catálogo de recetas y cultivos (2026-12-21)

Anexo de `2026-12-21-cooking-design.md`. Lo generó un script a partir de una sola lista, que comprobó que cada ingrediente
existe, que ninguna cadena se muerde la cola, que nada queda sin uso y que ninguna receta pide más de 6 ingredientes. Las
cantidades y los tiempos son el punto de partida del balance, no cifras probadas en juego.

- 174 recetas: 76 alimentos y 98 preparaciones. 37 cultivos. 17 estaciones con receta.
- «Da» es lo que sale de una tanda. «Pasos» cuenta las preparaciones distintas desde cero, incluida la última.
- «Min» es la espera mínima si nada está preparado y las ramas van a la vez, sin contar cultivar ni moverse.
- «Agua» y «Leche» son medidas: un cubo da 3 y una botella de agua, 1. Los recipientes vuelven al vaciarlos.
- «Tanda» 1 es la primera entrega. Vacío: tandas siguientes.
- «Cualquier fruta» y similares aceptan toda su lista; está al final.

## 1. Cultivos

Semilla: probabilidad al romper lo que se indica, además de Traders. Las plantas vanilla (trigo, papa, zanahoria, cacao…) se usan tal cual.

| ID | Cultivo | Forma | Clima | Mejor estación | Semilla | Tanda |
|---|---|---|---|---|---|---|
| `tomato` | Tomate | planta con enrejado | templado, cálido | verano | hierba de llanura | 1 |
| `onion` | Cebolla | raíz | cualquiera | primavera | hierba de llanura | 1 |
| `rice` | Arroz | acuático (1 de agua) | húmedo | verano | hierba de pantano |  |
| `cabbage` | Repollo | suelo | frío, templado | otoño | hierba de taiga |  |
| `corn` | Maíz | alto (2 bloques) | templado, cálido | verano | hierba de llanura | 1 |
| `garlic` | Ajo | raíz | frío, templado | otoño | hierba de bosque | 1 |
| `chili` | Chile | suelo | cálido | verano | hierba de sabana | 1 |
| `strawberry` | Fresa | suelo, no se arranca | templado | primavera | hierba de bosque | 1 |
| `grape` | Uva | enrejado, no se arranca | templado, cálido | otoño | hojas de roble |  |
| `lettuce` | Lechuga | suelo | frío, templado | primavera | hierba de llanura |  |
| `cucumber` | Pepino | planta con enrejado | templado | verano | hierba de llanura |  |
| `bell_pepper` | Pimiento | suelo | cálido | verano | hierba de sabana |  |
| `coffee_cherry` | Café | arbusto (2 bloques) | cálido, húmedo | todo el año | hojas de jungla |  |
| `tea_leaf` | Té | arbusto | húmedo | primavera | hojas de cerezo |  |
| `pineapple` | Piña | suelo | cálido, húmedo | verano | hierba de jungla |  |
| `bean` | Frijol | planta con enrejado | templado, cálido | verano | hierba de llanura | 1 |
| `zucchini` | Calabacín | suelo | templado | verano | hierba de llanura |  |
| `spinach` | Espinaca | suelo | frío, templado | primavera | hierba de taiga |  |
| `eggplant` | Berenjena | suelo | cálido | verano | hierba de sabana |  |
| `lemon` | Limón | árbol frutal | cálido | invierno | hojas de acacia | 1 |
| `orange` | Naranja | árbol frutal | cálido | invierno | hojas de acacia |  |
| `golden_pippin` | Manzana especial (reineta dorada) | árbol frutal | templado | otoño | hojas de roble, muy rara |  |
| `vanilla_pod` | Vainilla | enrejado | cálido, húmedo | verano | hojas de jungla |  |
| `cinnamon_bark` | Canela | árbol: se descorteza | cálido, húmedo | todo el año | hojas de jungla | 1 |
| `cilantro` | Hierba: cilantro | maceta o suelo | templado | primavera | hierba de llanura | 1 |
| `basil` | Hierba: albahaca | maceta o suelo | cálido | verano | hierba de sabana | 1 |
| `oregano` | Hierba: orégano | maceta o suelo | cálido, seco | verano | hierba de meseta | 1 |
| `peppercorn` | Especia: pimienta | enrejado | cálido, húmedo | verano | hojas de jungla | 1 |
| `cumin` | Especia: comino | suelo | cálido, seco | primavera | hierba de sabana |  |
| `ginger` | Especia: jengibre | raíz | húmedo | otoño | hierba de jungla |  |
| `shiitake` | Hongo culinario: shiitake | tronco a oscuras | húmedo | otoño | hongos de bosque oscuro |  |
| `moon_lotus` | Mágico: loto lunar | acuático, crece de noche | cualquiera | todo el año | cofres y Traders |  |
| `ember_root` | Mágico: raíz de brasa | raíz en arena de almas | Nether | todo el año | cofres del Nether |  |
| `oat` | Avena (añadido) | suelo | frío, templado | otoño | hierba de llanura |  |
| `avocado` | Aguacate (añadido) | árbol frutal | cálido, húmedo | primavera | hojas de jungla |  |
| `olive` | Aceituna (añadido) | árbol frutal | cálido, seco | otoño | hojas de roble oscuro | 1 |
| `soybean` | Soja (añadido) | suelo | templado | verano | hierba de llanura |  |

## 2. Preparaciones

| ID | Nombre | Da | Estación | Ingredientes | Recipiente, utensilio | Tanda |
|---|---|---|---|---|---|---|
| `salt` | Sal | 4 | Pila de evaporación | 3 Agua | — | 1 |
| `lime_powder` | Cal | 4 | Mortero | Calcita | — | 1 |
| `flour` | Harina | 2 | Molino | 2 Trigo | sobra: salvado | 1 |
| `starter` | Masa madre | 2 | Fermentador | Harina, Agua, Cualquier fruta | tarro | 1 |
| `bread_dough` | Masa de pan | 2 | Batidora | 4 Harina, Agua, Sal, Masa madre | rodillo | 1 |
| `proofed_dough` | Masa levada | 2 | Fermentador | 2 Masa de pan | — | 1 |
| `loaf` | Hogaza | 1 | Horno culinario | Masa levada | molde | 1 |
| `bread_slice` | Rebanada de pan | 4 | Tabla de cortar | Hogaza | cuchillo | 1 |
| `breadcrumbs` | Pan rallado | 2 | Mortero | Tostada | — |  |
| `enriched_dough` | Masa enriquecida | 2 | Batidora | 3 Harina, Leche, Mantequilla, Huevo, Masa madre, Azúcar refinada | rodillo | 1 |
| `proofed_enriched` | Masa enriquecida levada | 2 | Fermentador | 2 Masa enriquecida | — | 1 |
| `bun` | Pan de hamburguesa | 3 | Horno culinario | Masa enriquecida levada | bandeja |  |
| `flour_dough` | Masa de trigo | 2 | Batidora | 2 Harina, Aceite, Agua, Sal | rodillo | 1 |
| `flour_tortilla` | Tortilla de harina | 4 | Sartén | 2 Masa de trigo | espátula |  |
| `pasta_dough` | Masa de pasta | 2 | Batidora | 2 Harina, Huevo, Sal | rodillo | 1 |
| `noodles` | Fideos | 3 | Mesa de preparación | Masa de pasta | cuchillo | 1 |
| `lasagna_sheet` | Lámina de lasaña | 3 | Mesa de preparación | Masa de pasta | rodillo |  |
| `pastry_dough` | Masa quebrada | 2 | Batidora | 2 Harina, Mantequilla, Agua, Sal | rodillo |  |
| `batter` | Rebozado | 3 | Batidora | Harina, Huevo, Agua, Sal | — |  |
| `corn_kernels` | Granos de maíz | 3 | Tabla de cortar | Maíz | cuchillo, sobra: hoja de maíz | 1 |
| `nixtamal` | Nixtamal | 4 | Olla | 4 Granos de maíz, Agua, Cal | cucharón | 1 |
| `corn_dough` | Masa de maíz | 4 | Mortero | 4 Nixtamal, Sal | — | 1 |
| `corn_tortilla` | Tortilla de maíz | 4 | Sartén | 2 Masa de maíz | espátula | 1 |
| `tortilla_chips` | Totopos | 4 | Sartén | 2 Tortilla de maíz, Aceite | espátula | 1 |
| `oat_flakes` | Copos de avena | 2 | Molino | 2 Avena (añadido) | — |  |
| `cream` | Crema | 2 | Refrigerador | 3 Leche | — | 1 |
| `butter` | Mantequilla | 2 | Batidora | 2 Crema, Sal | — | 1 |
| `curd` | Cuajada | 2 | Olla | 3 Leche, Limón | cucharón | 1 |
| `fresh_cheese` | Queso fresco | 2 | Prensa | 2 Cuajada, Sal | — | 1 |
| `cheese` | Queso curado | 3 | Barril de conservación | 2 Queso fresco, Sal | — |  |
| `oil` | Aceite | 2 | Prensa | 3 Aceituna (añadido) | botella | 1 |
| `vinegar` | Vinagre | 2 | Fermentador | 3 Uva, Agua | botella |  |
| `refined_sugar` | Azúcar refinada | 3 | Olla | 4 Azúcar, Agua | — | 1 |
| `caramel` | Caramelo | 2 | Sartén | 2 Azúcar refinada, Mantequilla | espátula | 1 |
| `vanilla_extract` | Extracto de vainilla | 3 | Barril de conservación | 2 Vainilla, Azúcar refinada, Agua | botella |  |
| `cinnamon_powder` | Canela molida | 3 | Mortero | 2 Canela | — | 1 |
| `ground_pepper` | Pimienta molida | 3 | Mortero | 2 Especia: pimienta | — | 1 |
| `dried_chili` | Chile seco | 2 | Secadero | 2 Chile | — |  |
| `chili_powder` | Chile molido | 3 | Mortero | 2 Chile seco | — |  |
| `dried_herbs` | Hierbas secas | 3 | Secadero | Hierba: albahaca, Hierba: orégano | — | 1 |
| `curry_powder` | Polvo de curry | 4 | Mortero | 2 Especia: comino, Especia: jengibre, Pimienta molida, Chile molido | — |  |
| `vegetable_stock` | Caldo de verduras | 3 | Olla | 2 Cualquier vegetal, Cebolla, 2 Agua, Sal | botella, cucharón | 1 |
| `chicken_stock` | Caldo de pollo | 3 | Olla | Pollo crudo, Cebolla, Zanahoria, 2 Agua, Sal | botella, cucharón | 1 |
| `beef_stock` | Caldo de res | 3 | Olla | 2 Hueso, Cebolla, Ajo, 2 Agua, Pimienta molida | botella, cucharón | 1 |
| `seafood_stock` | Caldo de pescado | 3 | Olla | Cualquier pescado, Cebolla, 2 Agua, Sal | botella, cucharón | 1 |
| `chopped_vegetables` | Vegetales cortados | 3 | Tabla de cortar | 2 Cualquier vegetal | cuchillo | 1 |
| `chopped_onion` | Cebolla picada | 2 | Tabla de cortar | Cebolla | cuchillo | 1 |
| `minced_garlic` | Ajo picado | 2 | Tabla de cortar | Ajo | cuchillo | 1 |
| `ground_beef` | Carne picada | 2 | Tabla de cortar | Res cruda | cuchillo |  |
| `beef_fillet` | Filete de res | 2 | Tabla de cortar | Res cruda | cuchillo | 1 |
| `chicken_cut` | Pollo troceado | 2 | Tabla de cortar | Pollo crudo | cuchillo | 1 |
| `fish_fillet` | Filete de pescado | 2 | Tabla de cortar | Cualquier pescado | cuchillo | 1 |
| `cured_pork` | Cerdo curado | 2 | Barril de conservación | 2 Cerdo crudo, 2 Sal | — |  |
| `bacon` | Tocino ahumado | 4 | Ahumador | 2 Cerdo curado | — |  |
| `smoked_salmon` | Salmón ahumado | 2 | Ahumador | Salmuera, 2 Salmón | — |  |
| `smoke_brine` | Salmuera | 2 | Batidora | 2 Sal, Agua, Azúcar refinada | — |  |
| `cooked_rice` | Arroz cocido | 3 | Olla | 3 Arroz, Agua, Sal | cucharón |  |
| `sushi_rice` | Arroz para sushi | 2 | Batidora | 2 Arroz cocido, Vinagre, Azúcar refinada | — |  |
| `nori` | Alga nori | 2 | Secadero | 2 Alga | — |  |
| `tomato_paste` | Concentrado de tomate | 2 | Secadero | 4 Tomate, Sal | — | 1 |
| `tomato_sauce` | Salsa de tomate | 3 | Olla | Concentrado de tomate, Cebolla picada, Ajo picado, Aceite, Hierbas secas | tarro, cucharón | 1 |
| `roasted_tomato` | Tomate asado | 2 | Parrilla | 2 Tomate | — | 1 |
| `roasted_chili` | Chile asado | 2 | Parrilla | 2 Chile | — | 1 |
| `red_salsa` | Salsa roja | 3 | Mortero | 2 Tomate asado, Chile asado, Ajo picado, Sal | tarro | 1 |
| `adobo` | Adobo | 3 | Olla | 2 Chile seco, Vinagre, Ajo picado, Especia: comino, Hierba: orégano | tarro, cucharón |  |
| `soy_sauce` | Salsa de soja | 3 | Barril de conservación | 2 Pasta de soja, Agua | botella |  |
| `soy_mash` | Pasta de soja | 2 | Fermentador | 3 Soja (añadido), Trigo, Sal | — |  |
| `mayonnaise` | Mayonesa | 3 | Batidora | Huevo, Aceite, Limón, Sal | tarro |  |
| `dressing` | Aderezo | 3 | Batidora | Aceite, Vinagre, Hierbas secas, Sal | tarro |  |
| `cooked_beans` | Frijoles cocidos | 3 | Olla | 3 Frijol, Agua, Sal, Cebolla | cucharón | 1 |
| `fermented_cocoa` | Cacao fermentado | 3 | Fermentador | 3 Cacao | — | 1 |
| `roasted_cocoa` | Cacao tostado | 3 | Horno culinario | 3 Cacao fermentado | bandeja | 1 |
| `cocoa_paste` | Pasta de cacao | 2 | Molino | 3 Cacao tostado | — | 1 |
| `chocolate` | Chocolate | 3 | Batidora | 2 Pasta de cacao, Azúcar refinada, Leche | molde | 1 |
| `fruit_jam` | Mermelada | 3 | Olla | 3 Cualquier baya, Azúcar refinada, Limón | tarro, cucharón | 1 |
| `dried_fruit` | Fruta seca | 3 | Secadero | 3 Cualquier fruta | — |  |
| `custard` | Crema pastelera | 2 | Olla | Leche, Huevo, Azúcar refinada, Extracto de vainilla | cucharón |  |
| `whipped_cream` | Crema batida | 2 | Batidora | 2 Crema, Azúcar refinada | — | 1 |
| `cake_batter` | Mezcla de pastel | 2 | Batidora | 3 Harina, 2 Huevo, Mantequilla, Azúcar refinada, Leche | — | 1 |
| `sponge` | Bizcocho | 2 | Horno culinario | 2 Mezcla de pastel | molde | 1 |
| `dried_coffee` | Café seco | 3 | Secadero | 3 Café | — |  |
| `roasted_coffee` | Café tostado | 3 | Sartén | 3 Café seco | espátula |  |
| `ground_coffee` | Café molido | 3 | Molino | 2 Café tostado | — |  |
| `withered_tea` | Té marchito | 3 | Secadero | 3 Té | — |  |
| `roasted_tea` | Té tostado | 3 | Sartén | 3 Té marchito | espátula |  |
| `arcane_syrup` | Jarabe arcano | 2 | Olla | Mágico: loto lunar, Azúcar refinada, Agua | botella, cucharón |  |
| `ember_paste` | Pasta de brasa | 2 | Mortero | Mágico: raíz de brasa, Chile molido | — |  |
| `raisin_bran` | Mezcla de semillas | 3 | Batidora | 2 Salvado, Fruta seca, Miel | — |  |
| `beef_patty` | Carne de hamburguesa | 2 | Parrilla | 2 Carne picada, Pan rallado, Sal, Pimienta molida | — |  |
| `pizza_base` | Base de pizza | 2 | Mesa de preparación | Masa levada, Aceite | rodillo |  |
| `meat_ragu` | Ragú de carne | 2 | Olla | 2 Carne picada, Salsa de tomate, Caldo de res | tarro, cucharón |  |
| `adobo_chicken` | Pollo adobado | 2 | Sartén | 2 Pollo troceado, Adobo | espátula |  |
| `fried_fish` | Pescado rebozado | 2 | Sartén | 2 Filete de pescado, Rebozado, Aceite | espátula |  |
| `ground_beef_cooked` | Carne guisada | 2 | Sartén | 2 Carne picada, Chile molido, Cebolla picada | espátula |  |
| `dumpling_wrapper` | Oblea | 6 | Mesa de preparación | Masa de pasta | rodillo |  |
| `garden_salad` | Ensalada de la huerta | 2 | Mesa de preparación | Lechuga, Tomate, Pepino, Aderezo | cuenco, cuchillo |  |
| `golden_cider` | Sidra dorada (sin alcohol) | 2 | Fermentador | 3 Manzana especial (reineta dorada), Canela molida | vaso |  |
| `potato_hash` | Papas doradas | 2 | Sartén | 2 Papa, Aceite, Cebolla picada, Sal | espátula |  |

## 3. Alimentos

### Desayunos

| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |
|---|---|---|---|---|---|---|---|---|
| `fried_eggs` | Huevos fritos | 1 | Sartén | 2 Huevo, Aceite, Sal | plato, espátula | 3 | 2 | 1 |
| `scrambled_eggs` | Huevos revueltos | 1 | Sartén | 2 Huevo, Mantequilla, Leche, Pimienta molida | plato, espátula | 5 | 2 | 1 |
| `toast` | Tostada | 2 | Sartén | 2 Rebanada de pan | espátula | 8 | 9 | 1 |
| `pancakes` | Panqueques | 2 | Sartén | 2 Harina, Huevo, Leche, Mantequilla, Miel | plato, espátula | 5 | 2 | 1 |
| `oatmeal` | Avena | 2 | Olla | 2 Copos de avena, Leche, Canela molida, Fruta seca | cuenco, cucharón | 4 | 2 |  |
| `breakfast_sandwich` | Sándwich de desayuno | 2 | Mesa de preparación | 2 Tostada, Huevos fritos, Tocino ahumado, Queso curado | cuchillo | 16 | 13 |  |
| `fruit_and_cream` | Fruta con crema | 2 | Mesa de preparación | 2 Cualquier fruta, Crema batida, Miel | cuenco | 4 | 1 | 1 |

### Sopas y guisos

| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |
|---|---|---|---|---|---|---|---|---|
| `tomato_soup` | Sopa de tomate | 2 | Olla | Salsa de tomate, Caldo de verduras, Crema, Hierba: albahaca | cuenco, cucharón | 10 | 5 | 1 |
| `mushroom_soup` | Sopa de hongos | 2 | Olla | 3 Cualquier hongo, Caldo de verduras, Crema, Pimienta molida | cuenco, cucharón | 5 | 3 | 1 |
| `chicken_soup` | Sopa de pollo | 2 | Olla | Pollo troceado, Caldo de pollo, Fideos, Vegetales cortados | cuenco, cucharón | 8 | 3 | 1 |
| `fish_soup` | Sopa de pescado | 2 | Olla | Filete de pescado, Caldo de pescado, Papa, Cebolla picada | cuenco, cucharón | 5 | 3 | 1 |
| `vegetable_soup` | Sopa de verduras | 2 | Olla | 2 Vegetales cortados, Caldo de verduras, Hierbas secas | cuenco, cucharón | 5 | 3 | 1 |
| `beef_stew` | Guiso de carne | 3 | Olla | 2 Filete de res, Caldo de res, Papa, Zanahoria, Concentrado de tomate | cuenco, cucharón | 6 | 4 | 1 |
| `lamb_stew` | Estofado de cordero | 3 | Olla | 2 Cordero crudo, Caldo de res, Vegetales cortados, Hierbas secas, Ajo picado | cuenco, cucharón | 6 | 2 | 1 |
| `seafood_broth` | Caldo de mariscos | 2 | Olla | 2 Caldo de pescado, Alga, Filete de pescado, Especia: jengibre, Chile molido | cuenco, cucharón | 6 | 3 |  |

### Carnes y platos principales

| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |
|---|---|---|---|---|---|---|---|---|
| `grilled_steak` | Filete asado | 1 | Parrilla | 2 Filete de res, Mantequilla, Pimienta molida, Sal | plato | 6 | 2 | 1 |
| `roast_chicken` | Pollo rostizado | 2 | Horno culinario | 2 Pollo crudo, Mantequilla, Hierbas secas, Limón, Sal | plato, bandeja | 5 | 3 | 1 |
| `ribs` | Costillas | 2 | Ahumador | 2 Cerdo crudo, Adobo, Miel | plato | 5 | 6 |  |
| `skewers` | Brochetas | 2 | Parrilla | Filete de res, Vegetales cortados, Aceite, Pimienta molida | brocheta | 5 | 1 | 1 |
| `burger` | Hamburguesa | 1 | Mesa de preparación | Pan de hamburguesa, Carne de hamburguesa, Queso curado, Lechuga, Mayonesa | plato | 24 | 12 |  |
| `pizza` | Pizza | 1 | Horno culinario | Base de pizza, Salsa de tomate, Queso curado, Hierba: albahaca | bandeja | 16 | 13 |  |
| `pasta` | Pasta | 2 | Olla | 2 Fideos, Salsa de tomate, Queso curado, Hierba: albahaca | plato, cucharón | 14 | 13 |  |
| `lasagna` | Lasaña | 3 | Horno culinario | 3 Lámina de lasaña, Ragú de carne, Crema, Queso curado | plato, bandeja | 19 | 13 |  |
| `grilled_fish` | Pescado a la parrilla | 1 | Parrilla | 2 Filete de pescado, Limón, Aceite, Hierbas secas | plato | 4 | 2 | 1 |

### Cocina mexicana

| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |
|---|---|---|---|---|---|---|---|---|
| `beef_taco` | Tacos de carne | 2 | Mesa de preparación | 2 Tortilla de maíz, Filete asado, Cebolla picada, Hierba: cilantro, Salsa roja | — | 17 | 2 | 1 |
| `chicken_taco` | Tacos de pollo | 2 | Mesa de preparación | 2 Tortilla de maíz, Pollo adobado, Cebolla picada, Hierba: cilantro, Salsa roja | — | 17 | 5 |  |
| `fish_taco` | Tacos de pescado | 2 | Mesa de preparación | 2 Tortilla de maíz, Pescado rebozado, Repollo, Mayonesa, Limón | — | 13 | 2 |  |
| `quesadilla` | Quesadillas | 2 | Sartén | 2 Tortilla de maíz, Queso fresco, Salsa roja | plato, espátula | 13 | 2 | 1 |
| `burrito` | Burritos | 2 | Mesa de preparación | 2 Tortilla de harina, Carne guisada, Frijoles preparados, Arroz mexicano, Queso fresco | — | 19 | 4 |  |
| `tamales` | Tamales | 4 | Olla | 3 Masa de maíz, Mantequilla, Pollo adobado, 2 Hoja de maíz, Sal | cucharón | 14 | 5 |  |
| `enchiladas` | Enchiladas | 2 | Horno culinario | 3 Tortilla de maíz, Adobo, Pollo adobado, Queso fresco, Crema | plato, bandeja | 16 | 5 |  |
| `pozole` | Pozole | 3 | Olla | 3 Nixtamal, Cerdo crudo, Caldo de pollo, Chile seco, Repollo, Hierba: orégano | cuenco, cucharón | 7 | 3 |  |
| `chilaquiles` | Chilaquiles | 2 | Sartén | 3 Totopos, Salsa roja, Queso fresco, Crema, Cebolla picada | plato, espátula | 17 | 3 | 1 |
| `refried_beans` | Frijoles preparados | 2 | Sartén | 2 Frijoles cocidos, Aceite, Cebolla picada, Queso fresco | cuenco, espátula | 7 | 3 | 1 |
| `guacamole` | Guacamole | 2 | Mortero | 2 Aguacate (añadido), Tomate, Cebolla picada, Hierba: cilantro, Limón, Sal | cuenco | 3 | 2 |  |
| `mexican_rice` | Arroz mexicano | 2 | Sartén | 2 Arroz, Concentrado de tomate, Caldo de pollo, Ajo picado, Aceite | cuenco, espátula | 6 | 4 |  |

### Cocina asiática

| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |
|---|---|---|---|---|---|---|---|---|
| `sushi` | Sushi | 3 | Mesa de preparación | 2 Arroz para sushi, Alga nori, Salmón ahumado, Pepino, Salsa de soja | plato, cuchillo | 11 | 16 |  |
| `ramen` | Ramen | 2 | Olla | 2 Fideos, Caldo de res, Salsa de soja, Huevo, Hongo culinario: shiitake, Alga nori | cuenco, cucharón | 10 | 16 |  |
| `fried_rice` | Arroz frito | 2 | Sartén | 2 Arroz cocido, Huevo, Vegetales cortados, Salsa de soja, Aceite | cuenco, espátula | 7 | 16 |  |
| `dumplings` | Dumplings | 4 | Olla | 4 Oblea, Carne picada, Repollo, Especia: jengibre, Salsa de soja | plato, cucharón | 8 | 16 |  |
| `stir_fried_noodles` | Fideos salteados | 2 | Sartén | 2 Fideos, Pollo troceado, Vegetales cortados, Salsa de soja, Aceite | cuenco, espátula | 10 | 16 |  |
| `tempura` | Tempura | 2 | Sartén | 2 Rebozado, Berenjena, Calabacín, Aceite, Salsa de soja | plato, espátula | 7 | 16 |  |
| `rice_balls` | Bolas de arroz | 3 | Mesa de preparación | 2 Arroz para sushi, Alga nori, Salmón ahumado | — | 9 | 4 |  |
| `curry` | Curry | 3 | Olla | Polvo de curry, Pollo troceado, 2 Arroz cocido, Papa, Caldo de verduras, Crema | cuenco, cucharón | 10 | 3 |  |

### Postres

| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |
|---|---|---|---|---|---|---|---|---|
| `cookies` | Galletas | 6 | Horno culinario | 2 Harina, Mantequilla, Azúcar refinada, Huevo, Chocolate | bandeja | 10 | 6 | 1 |
| `cake` | Pastel | 1 | Mesa de preparación | 2 Bizcocho, 2 Crema batida, Mermelada, Fresa | plato, espátula | 10 | 3 | 1 |
| `tart` | Tarta | 2 | Horno culinario | 2 Masa quebrada, Crema pastelera, 2 Cualquier fruta | plato, molde | 9 | 12 |  |
| `brownie` | Brownies | 4 | Horno culinario | Mezcla de pastel, 2 Chocolate, Mantequilla | bandeja | 11 | 6 | 1 |
| `ice_cream` | Helado | 2 | Refrigerador | 2 Crema, Crema pastelera, Extracto de vainilla, Hielo | cuenco | 5 | 12 |  |
| `pudding` | Pudín | 2 | Refrigerador | 2 Crema pastelera, Caramelo | cuenco | 8 | 12 |  |
| `sweet_bread` | Pan dulce | 3 | Horno culinario | Masa enriquecida levada, Azúcar refinada, Mantequilla, Canela molida | bandeja | 10 | 9 | 1 |
| `churros` | Churros | 4 | Sartén | 2 Masa de trigo, Aceite, Azúcar refinada, Canela molida | espátula | 7 | 2 | 1 |
| `caramel_fruit` | Fruta caramelizada | 2 | Mesa de preparación | 2 Cualquier fruta, Caramelo | brocheta | 6 | 2 | 1 |

### Bebidas

| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |
|---|---|---|---|---|---|---|---|---|
| `coffee` | Café | 2 | Olla | Café molido, 2 Agua | taza | 4 | 3 |  |
| `tea` | Té | 2 | Olla | Té tostado, 2 Agua | taza | 3 | 3 |  |
| `hot_chocolate` | Chocolate caliente | 2 | Olla | Chocolate, 2 Leche, Canela molida | taza, cucharón | 7 | 5 | 1 |
| `lemonade` | Limonada | 2 | Batidora | 2 Limón, Azúcar refinada, 2 Agua | vaso | 2 | 1 | 1 |
| `juice` | Jugos | 2 | Prensa | 3 Cualquier fruta | vaso | 1 | 1 | 1 |
| `smoothie` | Batidos | 2 | Batidora | 2 Cualquier baya, Leche, Miel, Hielo | vaso | 1 | 1 | 1 |
| `fruit_water` | Agua de frutas | 3 | Batidora | Cualquier fruta, 3 Agua, Azúcar refinada | vaso | 2 | 1 | 1 |
| `spark_tonic` | Bebida energética (tónico chispa) | 2 | Batidora | Café molido, Naranja, Azúcar refinada, Agua, Redstone | botella | 5 | 2 |  |
| `moon_infusion` | Infusión mágica (lunar) | 2 | Olla | Jarabe arcano, Té tostado, 2 Agua | taza, cucharón | 5 | 3 |  |

### Banquetes

| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |
|---|---|---|---|---|---|---|---|---|
| `meat_feast` | Banquete de carne | 1 | Mesa de banquetes | 2 Pollo rostizado, 2 Costillas, 2 Filete asado, Hogaza | bandeja de banquete | 19 | 9 |  |
| `veggie_feast` | Banquete vegetariano | 1 | Mesa de banquetes | 2 Sopa de verduras, 2 Pasta, Guacamole, 2 Ensalada de la huerta | bandeja de banquete | 22 | 13 |  |
| `seafood_feast` | Banquete de mariscos | 1 | Mesa de banquetes | 2 Pescado a la parrilla, 2 Sushi, 2 Caldo de mariscos, 2 Limonada | bandeja de banquete | 21 | 16 |  |
| `festive_feast` | Banquete festivo | 1 | Mesa de banquetes | 4 Tamales, 2 Pozole, Pastel, 2 Chocolate caliente | bandeja de banquete | 30 | 6 |  |
| `adventurer_feast` | Banquete de aventureros | 1 | Mesa de banquetes | 3 Guiso de carne, Hogaza, 2 Queso curado, 2 Jugos | bandeja de banquete | 16 | 12 |  |
| `legendary_feast` | Banquete legendario | 1 | Mesa de banquetes | Banquete festivo, 2 Lasaña, Alimento arcano, 2 Sidra dorada (sin alcohol) | bandeja de banquete | 50 | 13 |  |

### Alimentos RPG

| ID | Alimento | Da | Estación | Ingredientes | Recipiente, utensilio | Pasos | Min | Tanda |
|---|---|---|---|---|---|---|---|---|
| `explorer_ration` | Ración de explorador | 3 | Mesa de preparación | 2 Mezcla de semillas, Fruta seca, Tocino ahumado, Queso curado | — | 10 | 13 |  |
| `miner_ration` | Ración de minero | 3 | Mesa de preparación | 2 Tortilla de harina, Frijoles preparados, Tocino ahumado, Papas doradas | — | 14 | 13 |  |
| `warrior_meal` | Comida del guerrero | 1 | Mesa de preparación | Filete asado, Huevos fritos, Papas doradas, Pasta de brasa | plato | 14 | 2 |  |
| `revitalizing_soup` | Sopa revitalizante | 2 | Olla | Caldo de pollo, Especia: jengibre, Ajo, Zanahoria dorada, Espinaca | cuenco, cucharón | 3 | 3 |  |
| `focus_infusion` | Infusión de concentración | 2 | Olla | Té tostado, Mágico: loto lunar, Miel, 2 Agua | taza, cucharón | 3 | 3 |  |
| `endurance_meal` | Comida de resistencia | 2 | Mesa de preparación | 2 Arroz cocido, Pescado a la parrilla, Huevo, Aguacate (añadido), Salsa de soja | cuenco | 9 | 16 |  |
| `arcane_meal` | Alimento arcano | 1 | Horno culinario | Masa quebrada, Jarabe arcano, Hongo culinario: shiitake, Queso fresco, Bayas luminosas | plato, molde | 10 | 3 |  |
| `expedition_feast` | Banquete de expedición | 1 | Mesa de banquetes | 2 Ración de explorador, 2 Ración de minero, 2 Comida de resistencia, 2 Café | bandeja de banquete | 30 | 16 |  |

## 4. Listas de ingredientes

| Lista | Acepta |
|---|---|
| Cualquier fruta | Manzana, Fresa, Uva, Naranja, Piña |
| Cualquier baya | Fresa, Bayas dulces, Bayas luminosas |
| Cualquier vegetal | Tomate, Calabacín, Berenjena, Pimiento, Espinaca, Repollo, Pepino, Zanahoria, Remolacha, Calabaza |
| Cualquier hongo | Champiñón, Hongo culinario: shiitake |
| Cualquier pescado | Bacalao, Salmón |
| Cualquier caldo | Caldo de verduras, Caldo de pollo, Caldo de res, Caldo de pescado |
