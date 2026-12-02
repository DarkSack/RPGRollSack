# RPGRoll Utilities · Fase 3 (recetas y estaciones) — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** todo lo de las fases 1–3 se puede fabricar sin comandos:
- un registro de recetas que se edita en `recipes.yml`;
- tres mesas (básica T1, industrial T2 y avanzada T3);
- un visor básico («cómo se hace» y «para qué sirve»);
- las mismas recetas publicadas para RPGRoll-Recipes;
- arte de las tres mesas.

**Arquitectura:**
- Todo va en el módulo `utilities`, en el paquete nuevo `…utilities.recipe`, más dos menús en `gui`. No hay módulos nuevos ni cambios en el esquema de datos.
- `UtilRecipe` es el único modelo. Lo usan las mesas, el visor y el `RecipeSource`, también para la primera mesa y la compresión, que se hacen en la mesa de crafteo vanilla.
- `RecipeRegistry` es una foto inmutable. Al recargar se construye otra y se sustituye.
- `TableCrafter` es una clase pura: simula el crafteo en una copia del inventario. El menú aplica el resultado de una vez en el hilo principal.
- Las mesas son `DeviceType` sin inventario. Las T2 y T3 son consumidoras de la red con el `EnergySpec` de la Fase 2.

**Tecnologías:** Paper API 26.1.1, Java 25, JUnit 5 + Mockito. Arte con la skill minecraft-models.

**Spec:**
- `docs/superpowers/specs/2026-11-25-rpgroll-utilities-design.md`, §2, §5.9, §5.10, §5.11, §6 y §8.
- `docs/utilities/PROJECT_PLAN.md`, fila 3.
- `docs/utilities/FEATURES.md`: `core_recipe_registry`, `core_recipe_viewer`, `station_tech_basic`, `station_industrial`, `station_advanced` y `recipe_types`.
- `docs/utilities/SECURITY.md`: «Recetas circulares».

**Decisiones de Sack (2026-11-30):**
1. **Mesas:** lista de recetas. La mesa toma los ingredientes del inventario del jugador y nunca guarda ítems. El menú enseña lo que tienes y lo que falta, y lleva páginas, buscador y botón de acceso. «Clic: hace 1 · Mayús+clic: hasta 64».
2. **Energía:** solo T2 y T3. La T1 funciona sin energía. Una receta T1 no gasta RE en ninguna mesa.
3. **Sin Machines:** las mesas hacen todos los polvos, aleaciones y piezas, sin multiplicar minerales. Machines mejorará el rendimiento y lo automatizará. Se llega a T3 solo con la base.
4. **Polvos:** `dust_diamond` y `dust_obsidian` pasan a T2. Se hacen en la mesa T2 y ninguna receta T1 los pide.

**Decisiones mías (Sack puede cambiarlas al aprobar):**
1. Una mesa superior también hace las recetas de las inferiores. El crafteo es instantáneo.
2. El coste es de 1 000 RE por receta T2 y 10 000 RE por receta T3. Con un solo generador de carbón (20 RE/t), son 2,5 s y 25 s.
3. Cantidades de las 45 recetas de mesa (Tarea 1) y receta vanilla de la primera mesa (Tarea 2).
4. Los ingredientes solo pueden ser ítems vanilla sin modificar, materiales o comprimidos. Nunca dispositivos, la batería portátil ni el medidor: un dispositivo roto está ligado a su fila, y gastarlo destruiría su energía o su contenido.
5. El jugador debe tener todos los ingredientes en sus 36 casillas. No cuentan la mano secundaria ni la armadura.
6. Un ingrediente se gasta entero. Con `LAVA_BUCKET`, por ejemplo, no se devuelve el cubo.
7. `rpgutilities.recipe.<id>` está permitido salvo que se niegue de forma explícita, igual que `rpgutilities.device.<id>`. También vale para la primera mesa y la compresión. El autocrafteador vanilla no tiene jugador y no lo comprueba.
8. Las claves de nuestras recetas vanilla pasan al namespace `rpgroll-utilities`. Así RPGRoll-Recipes las reconoce como nuestras y sustituye las de compresión, que hoy enseña mal. Los ítems y los modelos siguen en `rpgroll_utilities`.
9. La API pública para registrar recetas llega en la Fase 4, con la primera máquina. `MachineRecipe` necesita duración y salidas con probabilidad; publicar ahora un `record` sin esos campos obligaría a romper su firma.
10. Los demás tipos de `recipe_types`, las otras estaciones y la investigación bloqueada se quedan en sus fases. `recipe_types` queda como parcial.

## Restricciones globales

- Las de las fases 1 y 2 siguen vigentes:
  - paquete `com.sack.rpgroll.utilities`. El namespace `rpgroll_utilities` se usa para todo menos las claves de recetas vanilla (decisión mía 8);
  - `SafeMath` para la energía, siempre en `long`;
  - nada de SQL en el hilo principal, y nada de mundo ni inventarios fuera de él;
  - ninguna tarea por dispositivo ni por menú;
  - los menús usan `MenuSkin.get(MainMenu.MODULE)` y el título `menu.<ID>.title`, como los que ya existen;
  - textos en `lang/es.yml`, `en.yml` y `pt_BR.yml`, sin texto fijo en el código;
  - no tocar `common/` ni `recipes/`;
  - no se cambia la firma de nada que ya exista en `…utilities.api`.
- Los búferes y la transferencia de las mesas salen de `energy.yml: tiers`. Por defecto son 100 000 RE y 500 RE/t en T2, y 1 000 000 RE y 2 000 RE/t en T3.
- **Antes de cualquier `gradlew build`, `jar` o `shadowJar`, preguntar a Sack.** `./gradlew :utilities:test` sí se puede correr.
- Se trabaja en un worktree nuevo, `E:\Dev\scratchpad\rpgroll-utilities-f3`, creado desde el `main` del momento. No hay commits salvo que Sack los autorice; se usan instantáneas de árbol, como en la Fase 2. No se toca el worktree de la Fase 2.
- No tocar los contenedores de otras sesiones. El banco es `utilities-qa`.

## Foco de revisión

1. **Inventario lleno.** Si los ingredientes liberan el hueco, la receta se hace. Si no cabe la salida, no se gasta nada, ni ítems ni RE (Tarea 3, `usesSpaceFreedByIngredients` y `noSpaceTakesNothing`).
2. **Mayús+clic sin material o RE para 64.** Hace exactamente las que alcanza, y cada batería portátil sale con su propio UUID (Tarea 3, `bulkStopsAtWhatIsAffordable` y `eachOutputIsCreatedSeparately`).
3. **La mesa se rompe, pasa a PRIVATE o el jugador pierde el permiso con el menú abierto.** El siguiente clic no fabrica nada (Tarea 4, `clickRechecksDeviceAccessAndPermission`).
4. **Ítems parecidos a un ingrediente:** renombrados, encantados, dañados, de otro plugin, dispositivos rotos o baterías. Nunca se gastan (Tarea 3, `lookalikesAreNeverIngredients`). Un comprimido tampoco vale como bloque en la receta vanilla de la mesa (Tarea 2, `onlyCompressionAcceptsOurItems`).
5. **Un `recipes.yml` mal editado.** Una receta mala se omite con su motivo y las demás siguen. Si el YAML no se puede leer al recargar, quedan las recetas anteriores. Un menú abierto no fabrica una receta quitada o cambiada (Tareas 1, 4 y 5: `badRecipesAreSkippedWithAReason`, `changedRecipeIsNotCrafted` y `unreadableFileKeepsPreviousRecipes`).

---

## Mapa de archivos

```
utilities/src/main/java/com/sack/rpgroll/utilities/
  recipe/UtilRecipe.java            modelo único (puro)
  recipe/RecipesConfig.java         lee y valida recipes.yml, con el control de ciclos
  recipe/RecipeRegistry.java        foto inmutable: por mesa, cómo se hace, usos y búsqueda
  recipe/RecipeLoader.java          carga, recarga y problemas; conserva la foto anterior
  recipe/FirstTableRecipe.java      receta vanilla de la mesa T1
  recipe/RecipeItems.java           clave ↔ ItemStack
  recipe/TableType.java             los tres DeviceType
  recipe/TableCrafter.java          simulación del crafteo (pura)
  recipe/UtilitiesRecipeSource.java RecipeSource para RPGRoll-Recipes
  gui/DeviceGui.java                interfaz común de los menús de un dispositivo
  gui/TableMenu.java  gui/RecipeViewerMenu.java
  (se modifican) materials/{CompressionRecipes,VanillaGuardListener}.java, gui/{DeviceMenu,AccessMenu}.java,
  command/{RpguCommand,RpguAdminCommands}.java, UtilitiesPlugin.java
utilities/src/main/resources/
  recipes.yml (nuevo)  materials.yml  command-words.yml  lang/{es,en,pt_BR}.yml  resourcepack/…
utilities/art/fase3/mesas.py
```

---

### Task 1: Modelo, configuración y registro

**Archivos:**
- Crear: `recipe/UtilRecipe.java`, `recipe/RecipesConfig.java`, `recipe/RecipeRegistry.java` y `resources/recipes.yml`.
- Modificar: `resources/materials.yml`.
- Pruebas: `recipe/RecipesConfigTest.java` y `recipe/RecipeRegistryTest.java`.

**Interfaces:**
- Produce:
  - `record UtilRecipe(String id, String station, int tier, int width, List<Part> inputs, Part output, long energy)`.
    - `record Part(String key, int amount)`, con `static final Part EMPTY = new Part("", 0)`. Una clave en minúsculas es un id de Utilities; en MAYÚSCULAS, un `Material`.
    - `station` es el id del dispositivo que la hace, o `UtilRecipe.CRAFTING = "crafting_table"`. `tier` es 0 en la mesa vanilla.
    - `width` es 0 si no hay orden y 3 si hay rejilla; con rejilla, `inputs` tiene 9 elementos y los huecos son `EMPTY`.
    - `String permission()` devuelve `"rpgutilities.recipe."` más el id hasta la primera `/`.
    - `boolean allowed(Permissible p)` es `!p.isPermissionSet(permission()) || p.hasPermission(permission())`.
  - `record RecipesConfig(List<UtilRecipe> recipes, List<Problem> problems)`, con `record Problem(String recipe, String reason)`.
    - `static RecipesConfig load(ConfigurationSection y, Predicate<String> ingredient, Predicate<String> output, Set<String> reservedIds, IntToLongFunction capacity, Predicate<Material> isItem)`.
    - `ingredient` y `output` responden por los ids de Utilities. `capacity` da el búfer de la mesa de cada nivel.
  - `RecipeRegistry(List<UtilRecipe> recipes)`:
    - `all()`, `Optional<UtilRecipe> byId(String)`;
    - `List<UtilRecipe> forTable(int tier)`: las de nivel 1 a `tier`, en el orden del archivo;
    - `List<UtilRecipe> making(String key)` y `List<UtilRecipe> using(String key)`;
    - `static boolean matches(String query, String plainName, String id)`: sin tildes ni mayúsculas; todas las palabras tienen que aparecer en el nombre o en el id. Una consulta vacía acepta todo.

**Reglas de `RecipesConfig`.** Una receta que incumple alguna se omite y queda en `problems` con el primer motivo, en este orden:

| Motivo | Cuándo |
|---|---|
| `id` | No cumple `[a-z0-9_]+` o está en `reservedIds` (los de la mesa vanilla) |
| `tier` | No es un entero de 1 a 3 |
| `ingredients` | Faltan, hay más de 9, una cantidad no es un entero de 1 a 64 o una clave no es válida |
| `output` | El id no existe. Si falta, es el propio id de la receta. Nunca es vanilla |
| `amount` | No es un entero de 1 a 64. Si falta, es 1 |
| `energy` | No es un entero de 0 a `capacity(tier)`, o no es 0 en T1. Si falta, es `energy.<tier>` |
| `cycle` | Con las recetas ya aceptadas, la salida depende de sí misma (un DFS de la salida a las entradas, solo con ids de Utilities) |

Una clave vanilla vale si `Material.getMaterial(clave)` existe, no es aire y cumple `isItem`. Si `energy.2` o `energy.3` no es un entero válido, se usa 1000 o 10000 y se anota `Problem("energy.<tier>", "energy")`. La salida de una receta es un dispositivo, un material o un comprimido, la batería portátil o el medidor. La estación de una receta de nivel `n` es la mesa de ese nivel.

**`recipes.yml`.** La cabecera explica, en español, la diferencia entre minúsculas y mayúsculas, las reglas de arriba, que el ingrediente se gasta entero y que se aplica con `/rpgu reload`. El contenido es este:

```yaml
energy:
  2: 1000
  3: 10000

recipes:
  # Mesa tecnológica básica (T1), sin energía
  dust_iron: {tier: 1, ingredients: {IRON_INGOT: 1}}
  dust_gold: {tier: 1, ingredients: {GOLD_INGOT: 1}}
  dust_copper: {tier: 1, ingredients: {COPPER_INGOT: 1}}
  dust_coal: {tier: 1, ingredients: {COAL: 1}}
  plate_metal: {tier: 1, ingredients: {IRON_INGOT: 2}}
  rod: {tier: 1, ingredients: {IRON_INGOT: 1}}
  screw: {tier: 1, ingredients: {rod: 1}, amount: 4}
  gear: {tier: 1, ingredients: {plate_metal: 1, screw: 2}}
  wire: {tier: 1, ingredients: {COPPER_INGOT: 1}, amount: 2}
  coil: {tier: 1, ingredients: {wire: 4, rod: 1}}
  circuit_basic: {tier: 1, ingredients: {plate_metal: 1, wire: 2, REDSTONE: 2, dust_gold: 1}}
  casing_basic: {tier: 1, ingredients: {plate_metal: 4, screw: 4, COPPER_INGOT: 2}}
  energy_cable_t1: {tier: 1, ingredients: {wire: 4, CLAY_BALL: 1}, amount: 4}
  gen_coal: {tier: 1, ingredients: {casing_basic: 1, FURNACE: 1, coil: 2, gear: 2}}
  solar_panel: {tier: 1, ingredients: {casing_basic: 1, GLASS: 3, LAPIS_LAZULI: 3, circuit_basic: 1}}
  gen_lava: {tier: 1, ingredients: {casing_basic: 1, BUCKET: 1, BRICKS: 4, coil: 4, circuit_basic: 1}}
  gen_biomass: {tier: 1, ingredients: {casing_basic: 1, COMPOSTER: 1, coil: 2, gear: 2}}
  energy_cell: {tier: 1, ingredients: {casing_basic: 1, coil: 2, circuit_basic: 1, REDSTONE_BLOCK: 1}}
  charging_station: {tier: 1, ingredients: {casing_basic: 1, plate_metal: 2, coil: 2, circuit_basic: 2}}
  battery_portable: {tier: 1, ingredients: {plate_metal: 2, coil: 1, circuit_basic: 1, REDSTONE: 4, dust_coal: 2}}
  energy_meter: {tier: 1, ingredients: {plate_metal: 1, wire: 2, circuit_basic: 1, GLASS_PANE: 1}}
  station_industrial: {tier: 1, ingredients: {casing_basic: 2, circuit_basic: 2, gear: 4, coil: 2, SMITHING_TABLE: 1}}

  # Mesa industrial (T2)
  dust_diamond: {tier: 2, ingredients: {DIAMOND: 1}}
  dust_obsidian: {tier: 2, ingredients: {OBSIDIAN: 1}}
  ingot_steel: {tier: 2, ingredients: {dust_iron: 2, dust_coal: 2}}
  ingot_bronze: {tier: 2, ingredients: {dust_copper: 3, dust_iron: 1}, amount: 2}
  alloy_conductive: {tier: 2, ingredients: {dust_gold: 1, dust_copper: 2, REDSTONE: 2}}
  alloy_reinforced: {tier: 2, ingredients: {ingot_steel: 2, dust_obsidian: 2, dust_diamond: 1}}
  plate_industrial: {tier: 2, ingredients: {ingot_steel: 2}}
  circuit_advanced: {tier: 2, ingredients: {circuit_basic: 2, alloy_conductive: 1, QUARTZ: 2}}
  motor: {tier: 2, ingredients: {coil: 4, gear: 2, ingot_bronze: 2, rod: 1}}
  piston_industrial: {tier: 2, ingredients: {PISTON: 1, plate_industrial: 1, ingot_bronze: 1, gear: 2}}
  cell_component: {tier: 2, ingredients: {plate_metal: 1, alloy_conductive: 1, dust_coal: 2, REDSTONE_BLOCK: 1}}
  electronic_component: {tier: 2, ingredients: {circuit_basic: 1, wire: 4, QUARTZ: 1}}
  casing_industrial: {tier: 2, ingredients: {casing_basic: 1, plate_industrial: 4, screw: 4}}
  energy_cable_t2: {tier: 2, ingredients: {wire: 4, alloy_conductive: 1, CLAY_BALL: 1}, amount: 4}
  battery_bank: {tier: 2, ingredients: {casing_industrial: 1, cell_component: 4, circuit_advanced: 1, alloy_conductive: 2}}
  station_advanced: {tier: 2, ingredients: {casing_industrial: 2, circuit_advanced: 2, motor: 2, piston_industrial: 2, alloy_reinforced: 2}}

  # Mesa avanzada (T3)
  crystal_energy: {tier: 3, ingredients: {AMETHYST_SHARD: 4, GLOWSTONE_DUST: 4, dust_diamond: 1, alloy_conductive: 2}}
  alloy_ender: {tier: 3, ingredients: {ENDER_PEARL: 2, alloy_reinforced: 1}}
  processor: {tier: 3, ingredients: {circuit_advanced: 2, electronic_component: 2, dust_diamond: 1}}
  processor_advanced: {tier: 3, ingredients: {processor: 2, crystal_energy: 1, alloy_ender: 1}}
  casing_advanced: {tier: 3, ingredients: {casing_industrial: 1, alloy_reinforced: 4, crystal_energy: 1}}
  energy_cable_t3: {tier: 3, ingredients: {crystal_energy: 1, alloy_conductive: 2, GLASS: 2}, amount: 4}
  accumulator_industrial: {tier: 3, ingredients: {casing_advanced: 1, crystal_energy: 4, cell_component: 4, processor: 1}}
```

En `materials.yml`, `dust_diamond` y `dust_obsidian` pasan a 2. Un `materials.yml` que ya exista en un servidor no se modifica, porque aún no se ha vendido nada. La mesa necesaria la decide `recipes.yml`, así que esa copia solo conserva el nivel anterior en el ítem. Se anota en el CHANGELOG.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `bundledFileHas45ValidRecipes`: con los ids reales, `recipes().size() == 45`, `problems()` vacío, 22 recetas T1, 16 T2 y 7 T3. Las T1 cuestan 0; las T2, 1000, y las T3, 10000.
  - `noTierOneRecipeUsesDiamondOrObsidianDust`. También comprueba que `materials.yml` da 2 a los dos polvos.
  - `badRecipesAreSkippedWithAReason`: un caso por motivo de la tabla, más una receta buena al final. `recipes()` contiene solo la buena y cada `Problem` trae el motivo exacto. Casos incluidos: `tier: "1"`, `amount: 1.5`, un ingrediente `AIR`, un id de dispositivo como ingrediente, `IRON_INGOT` como salida, `energy: 1` en T1 y `energy: capacity + 1` en T2.
  - `cycleSkipsTheRecipeThatClosesIt`: con `a←b`, `b←c` y `c←a`, se omite solo `c` con el motivo `cycle`. `a←a` también se omite.
  - `invalidDefaultEnergyFallsBack`: con `energy.2: -5`, una receta T2 cuesta 1000 y queda el problema anotado.
  - `higherTablesIncludeLowerTiers`: `forTable(1)` da 22; `forTable(2)`, 38, y `forTable(3)`, 45.
  - `makingAndUsing`: `making("gear")` da `[gear]`; `using("gear")` contiene `motor` y `station_industrial`; `using("DIAMOND")` da `[dust_diamond]`.
  - `searchIgnoresCaseAndAccents`: `matches("batería PORTATIL", "Batería portátil", "battery_portable")` es true, `matches("gear", "Engranaje", "gear")` es true y `matches("gear motor", "Engranaje", "gear")` es false.
  - `permissionIgnoresTheLevelSuffix`: el id `compress_dirt/x3` da `rpgutilities.recipe.compress_dirt`. `allowed` es true si el nodo no está puesto y false si se niega.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*RecipesConfigTest' --tests '*RecipeRegistryTest'`. Esperado: no compilan, porque faltan las clases.
- [ ] **Paso 3: implementar** las tres clases, `recipes.yml` y el cambio de `materials.yml`.
- [ ] **Paso 4: ver que pasan** con la misma orden. Esperado: `BUILD SUCCESSFUL`.

### Task 2: Primera mesa, claves y guardia vanilla

**Archivos:**
- Crear: `recipe/FirstTableRecipe.java`.
- Modificar: `recipe/UtilRecipe.java` (la constante), `materials/CompressionRecipes.java`, `materials/VanillaGuardListener.java` y `UtilitiesPlugin.java` (solo el constructor de la guardia, para que compile).
- Pruebas: `recipe/FirstTableRecipeTest.java` y `materials/MaterialsTest.java`.

**Interfaces:**
- Consume: `UtilRecipe` (Tarea 1).
- Produce:
  - `UtilRecipe.KEY_NAMESPACE = "rpgroll-utilities"`. `compressKey` y `decompressKey` lo usan.
  - `List<UtilRecipe> CompressionRecipes.recipes()`: 10 por base, con `station = CRAFTING`, `tier = 0` y `energy = 0`. Los ids son `compress_<base>` (x1) y `compress_<base>/x2`…`/x5`; `decompress_<base>` es x1 → 9 bloques y `decompress_<base>/x2`…`/x5` baja un nivel. Comprimir lleva `width = 3` y nueve partes de 1; descomprimir, `width = 0` y una parte.
  - `boolean CompressionRecipes.accepts(Recipe r)`: el `ours` actual, ahora público.
  - `VanillaGuardListener(MaterialItems materials, Predicate<Recipe> acceptsOurs)`: `foreign(r)` pasa a ser `!acceptsOurs.test(r)`.
  - En la guardia, `onCraftPermission(PrepareItemCraftEvent)` con prioridad `HIGHEST`: si la clave está en `KEY_NAMESPACE` y el jugador de la vista tiene negado `rpgutilities.recipe.<clave>`, el resultado pasa a null.
  - `FirstTableRecipe.KEY = new NamespacedKey(KEY_NAMESPACE, "station_tech_basic")`, `static UtilRecipe recipe()`, `register(Server, ItemStack result)` y `unregister(Server)`. Añadir la receta dos veces no falla.

Receta vanilla de la primera mesa: `"CIC"`, `"CTC"`, `"SSS"`, con `C` = `COPPER_INGOT`, `I` = `IRON_INGOT`, `T` = `CRAFTING_TABLE` y `S` = `STONE`. Da 1 mesa.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `vanillaKeysUseThePluginNamespace`: las claves de compresión y `KEY` usan `rpgroll-utilities`. El id del PDC y el modelo siguen en `rpgroll_utilities`.
  - `compressionRecipesListRealSteps`: 60 recetas con las 6 bases. `compress_dirt/x3` son nueve `compressed_dirt_x2` → un `compressed_dirt_x3`; `decompress_dirt` es un `compressed_dirt_x1` → nueve `DIRT`.
  - `onlyCompressionAcceptsOurItems`: con un comprimido en la rejilla, la guardia anula el resultado de la receta de la primera mesa, pero no el de compresión. Lo mismo con el autocrafteador: se cancela la primera y no la segunda.
  - `deniedRecipePermissionClearsTheResult`: una receta nuestra y otra ajena; si se niega el nodo, solo se anula la nuestra. Si no está puesto, se conserva.
  - `firstTableRecipeIsThreeByThree`: `recipe()` tiene 9 partes en el orden de arriba, `width = 3`, `tier = 0` y salida `station_tech_basic` × 1.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*FirstTableRecipeTest' --tests '*MaterialsTest'`.
- [ ] **Paso 3: implementar.** En `UtilitiesPlugin`, la guardia recibe `compression::accepts`. El registro de la primera mesa llega en la Tarea 4, cuando existe el tipo.
- [ ] **Paso 4: ver que pasan**, incluidas las pruebas de compresión que ya existían.

### Task 3: Mesas y crafteo

**Archivos:**
- Crear: `recipe/TableType.java`, `recipe/RecipeItems.java` y `recipe/TableCrafter.java`.
- Pruebas: `recipe/TableTypeTest.java`, `recipe/RecipeItemsTest.java`, `recipe/TableCrafterTest.java` y `RecipeCoverageTest.java` (en el paquete raíz, como `ResourcePackTest`, porque `energyTypes` no es público).

**Interfaces:**
- Consume:
  - `UtilRecipe`, `RecipesConfig` y `RecipeRegistry` (Tarea 1);
  - `FirstTableRecipe.recipe()` y `CompressionRecipes.recipes()` (Tarea 2);
  - `Stacks`, `EnergyConfig.tier(n)` y `EnergySpec`, que ya existen.
- Produce:
  - `TableType(int tier, EnergyConfig c)`, `static List<DeviceType> TableType.all(EnergyConfig c)` y `static String TableType.id(int tier)`. Los ids son `station_tech_basic`, `station_industrial` y `station_advanced`.
    - T1: `energy() == null`. T2 y T3: `EnergySpec(capacity, transfer, 0, CONSUMER, 0)` de su nivel.
    - `inventorySize()` y `tickInterval()` son 0. `plainDrop()` es false, porque con true la mesa contaría en el límite de cables de `PlacementRules`.
  - `RecipeItems(Function<String, Optional<ItemStack>> utilities, Function<ItemStack, Optional<String>> materialId, Predicate<ItemStack> anyUtilitiesId, Function<Material, ItemStack> plain, Stacks stacks)`:
    - `String keyOf(ItemStack item)`: lo que el ítem vale como ingrediente, o null. Un material o un comprimido da su id. Cualquier otro ítem de Utilities da null. Uno vanilla da el nombre de su `Material` solo si `stacks.similar(item, plain)`.
    - `ItemStack icon(Part part)`: la pila que se enseña, con su cantidad. Con `EMPTY` es `stacks.air()`.
    - `List<ItemStack> outputs(Part part)`: las pilas reales, sin superar el máximo de cada una. `battery_portable` sale en pilas de 1, con una llamada a `utilities` por cada una.
  - `enum TableCrafter.Stop { NONE, INGREDIENTS, ENERGY, SPACE }`.
  - `record TableCrafter.Result(int crafts, ItemStack[] after, long energyLeft, Stop stop)`.
  - `static Result TableCrafter.simulate(ItemStack[] storage, UtilRecipe r, int max, long stored, RecipeItems items, Stacks stacks)`.
  - `static int TableCrafter.have(ItemStack[] storage, String key, RecipeItems items)`: cuántos tiene el jugador.

**Algoritmo de `simulate`:** copia el array y clona sus pilas, así que nunca cambia `storage`. Repite hasta `max` veces:
1. Comprueba, en este orden, los ingredientes (`INGREDIENTS`) y la energía (`ENERGY`).
2. Sobre una copia de trabajo de la vuelta, quita los ingredientes y mete las salidas, primero en las pilas similares y después en los huecos. Si no caben, para con `SPACE` y descarta la copia.
3. Si caben, la copia pasa a ser el estado actual y resta la energía con `SafeMath`.

`stop` es `NONE` solo si se llegó a `max`. Con `crafts == 0`, el menú no aplica nada.

- [ ] **Paso 1: escribir las pruebas que fallan** (con `FakeStacks`).
  - `tableOneNeedsNoEnergyAndOthersConsume`: los valores de `EnergySpec` de arriba, `plainDrop()` false y los tres ids.
  - `lookalikesAreNeverIngredients`: `keyOf` da null con un ítem renombrado, encantado, dañado o con el PDC de otro plugin, un dispositivo ligado, uno sin ligar, una batería y un medidor. Da `IRON_INGOT` con un lingote normal y `gear` con un engranaje.
  - `takesExactlyTheIngredients`: con ingredientes repartidos en varias pilas, quita lo justo y lo demás no cambia. El array original tampoco.
  - `usesSpaceFreedByIngredients`: 36 casillas llenas, una de ellas con justo los ingredientes → 1 crafteo.
  - `noSpaceTakesNothing`: 36 casillas llenas y los ingredientes en una pila que no se vacía → 0 crafteos, `SPACE`, contenido idéntico y `energyLeft == stored`.
  - `bulkStopsAtWhatIsAffordable`: `max = 64`; con ingredientes para 10 y RE para 3 → 3 y `ENERGY`; con RE de sobra → 10 e `INGREDIENTS`; con todo para 100 → 64 y `NONE`.
  - `bulkStopsWhenFull`: hace las que caben y para con `SPACE`, sin gastar los ingredientes de la siguiente.
  - `tierOneCostsNothingAtAnyTable`: con `stored = 0`, se hace y `energyLeft` es 0.
  - `eachOutputIsCreatedSeparately`: `outputs(new Part("battery_portable", 3))` llama 3 veces a la fábrica y devuelve 3 pilas de 1. Una salida de 4 cables es una pila de 4.
  - `everythingHasARecipe` (`RecipeCoverageTest`): los ids de `UtilitiesPlugin.energyTypes` y `TableType.all`, todos los materiales y comprimidos, la batería y el medidor aparecen como salida en las 45 recetas, la primera mesa o la compresión. El dispositivo de depuración no cuenta.
  - `tierThreeIsReachableWithTheBaseOnly`: parte de los ítems vanilla, con la mesa vanilla disponible, y repite hasta que no salga nada nuevo. Una mesa solo cuenta después de fabricarla. Una receta con RE exige haber fabricado antes `gen_coal` y `energy_cable_t1`. Al final, se han fabricado todas las salidas de las 45 recetas.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*.recipe.*' --tests '*RecipeCoverageTest'`.
- [ ] **Paso 3: implementar** las tres clases.
- [ ] **Paso 4: ver que pasan.** Si falla una de las dos pruebas de cobertura, se corrige `recipes.yml`, no la prueba.

### Task 4: Menú de la mesa

**Archivos:**
- Crear: `gui/DeviceGui.java` y `gui/TableMenu.java`.
- Modificar: `gui/DeviceMenu.java`, `gui/AccessMenu.java`, `UtilitiesPlugin.java` y los tres `lang/*.yml`.
- Pruebas: `gui/TableMenuTest.java`, `gui/MenuIdsTest.java` y `lang/LangKeysTest.java`.

**Interfaces:**
- Consume: `TableType`, `TableCrafter` y `RecipeItems` (Tarea 3), `RecipeRegistry` (Tarea 1) y `FirstTableRecipe` (Tarea 2).
- Produce:
  - `interface DeviceGui { Device device(); default void refreshEnergy() {} }`. Lo implementan `DeviceMenu`, `AccessMenu` y `TableMenu`. `closeMenusOf`, `saveMenuDevice` y la tarea `menu-energy` pasan a usar `DeviceGui`, en lugar de mirar cada clase.
  - `static boolean DeviceMenu.valid(Player p, Device d, ChunkIndex index, BiPredicate<Player, Device> access)`: la condición del `gone()` actual (no `busy`, el mismo objeto en el índice y acceso). La usan los dos menús.
  - `TableMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main, BiPredicate<Player, Device> access, Supplier<RecipeRegistry> recipes, RecipeItems items, Stacks stacks, ChatPromptManager prompts, String query)`, con `ID = "table"`.

**Menú (54 casillas):**
- **0–44:** las recetas permitidas de `forTable(tier)` que coinciden con la búsqueda. Cada icono es la salida. La lore enseña una línea por ingrediente (`tienes/necesitas`, en verde o rojo), el coste en RE si lo hay y «Clic: hace 1 · Mayús+clic: hasta 64».
- **45 y 53:** página anterior y siguiente, solo si existen.
- **48:** buscar. Usa `promptKey` y, al responder, solo reabre el menú si `DeviceMenu.valid` sigue siendo true. Con el botón derecho se borra la búsqueda.
- **49:** energía guardada y capacidad. En la T1, «Sin energía».
- **52:** acceso, solo si `AccessMenu.canChange`.

**Clic en una receta** (izquierdo = 1, Mayús+izquierdo = 64; los demás no hacen nada):
1. Si `valid` es false, avisa con `menu.device.gone` y cierra.
2. Busca la receta por id en el registro actual. Si ya no existe, no es igual (`equals`) a la que se enseñaba o el jugador no tiene permiso, redibuja sin fabricar.
3. Llama a `simulate` con `player.getInventory().getStorageContents()` y `EnergySpec.stored(device)` (0 en la T1).
4. Con `crafts > 0`, llama a `setStorageContents(after)` y, si la receta gasta RE, a `EnergySpec.setStored`. Después redibuja.
5. Con `crafts == 0`, envía `menu.table.stop.ingredients`, `.energy` o `.space`.

Los clics en el inventario del jugador siguen cancelados por `GUIListener`, y `TableMenu` no sobrescribe `handlePlayerInventoryClick`.

**En `UtilitiesPlugin`:**
- Registrar `TableType.all(energyConfig)` después de `energyTypes(...)`, y la primera mesa junto a la compresión. Las recetas vanilla se quitan al desactivar el plugin, como las de compresión.
- `menuOpener` abre `TableMenu` si el tipo es `TableType`, y `DeviceMenu` si no.
- Crear `RecipeItems`, cuya fábrica de ids usa los `extraItems()` de administración y después el registro de dispositivos, como `Things.give`.
- Un campo `RecipeRegistry recipes`, de momento con `new RecipeRegistry(List.of())`. La Tarea 5 lo rellena.

- [ ] **Paso 1: escribir las pruebas que fallan** (con los mocks de `MenuIdsTest`).
  - `clickCraftsOneAndShiftUpToSixtyFour`: comprueba el inventario y la energía aplicados en los dos casos.
  - `failedCraftChangesNothing`: uno por motivo. Ni `setStorageContents` ni `setStored`, y el mensaje correcto.
  - `clickRechecksDeviceAccessAndPermission`: dispositivo ocupado, otro objeto en el índice, sin acceso y permiso negado después de abrir. No fabrica en ninguno.
  - `changedRecipeIsNotCrafted`: el registro cambia la receta o la quita con el menú abierto → no fabrica y redibuja.
  - `otherClicksOnARecipeDoNothing`: botón derecho, central, tecla numérica y doble clic.
  - `deniedRecipesAreHidden` y `pagesAndSearchShowTheRightRecipes`: 45 recetas en la primera página y el resto en la segunda, con 46 recetas de prueba.
  - `MenuIdsTest`: añadir `TableMenu.ID` a `IDS` y a `assertEquals5`.
  - `LangKeysTest`: los tres idiomas tienen las claves nuevas, entre ellas `device.<id>.name` de las tres mesas.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*.gui.*' --tests '*LangKeysTest'`.
- [ ] **Paso 3: implementar.** Nombres en español: «Mesa tecnológica básica», «Mesa industrial» y «Mesa avanzada».
- [ ] **Paso 4: ver que pasan** y correr todas las pruebas con `./gradlew :utilities:test`. Esperado: 0 fallos (`ResourcePackTest` no exige el arte de las mesas hasta la Tarea 7).

### Task 5: Carga, recarga, comandos y RPGRoll-Recipes

**Archivos:**
- Crear: `recipe/RecipeLoader.java` y `recipe/UtilitiesRecipeSource.java`.
- Modificar: `command/RpguCommand.java`, `command/RpguAdminCommands.java`, `UtilitiesPlugin.java`, `command-words.yml` y los tres `lang/*.yml`.
- Pruebas: `recipe/RecipeLoaderTest.java`, `recipe/UtilitiesRecipeSourceTest.java` y `command/RpguCommandTest.java`.

**Interfaces:**
- Consume: todo lo de las Tareas 1–4.
- Produce:
  - `RecipeLoader(File file, Function<ConfigurationSection, RecipesConfig> parse, List<UtilRecipe> fixed)`:
    - `void reload()`: lee con `YamlConfiguration.load(file)`. Si el archivo no se puede abrir o su YAML no es válido, conserva el registro anterior y `problems()` es `[Problem("recipes.yml", "yaml")]`. Al arrancar no hay registro anterior, así que quedan solo las recetas fijas.
    - `List<Problem> check()`: valida el archivo sin cambiar el registro.
    - `RecipeRegistry current()`: las recetas fijas (primera mesa y compresión) más las del archivo. Nunca es null.
    - `List<Problem> problems()`: los de la última carga.
  - `UtilitiesRecipeSource(Supplier<RecipeRegistry> recipes, RecipeItems items, Function<String, RecipeStation> station, LangManager lang)`, con `name()` = `"RPGRoll-Utilities"`.
    - El id de cada entrada es `"rpgroll-utilities:" + r.id()`. Coincide con la clave de Bukkit y, por eso, sustituye su versión.
    - Con `width > 0` usa `shaped(width, slots)`; si no, un `input` por parte. La salida es `items.icon(r.output())`.
    - Notas: el coste en RE, si lo hay, y «También en las mesas superiores» en T1 y T2. `visibleTo` es `r::allowed`.
    - `station`: la mesa vanilla usa `RecipeStation.vanilla(RecipeStation.CRAFTING, Material.CRAFTING_TABLE)`. Las nuestras usan el id `utilities_<id>`, el nombre del dispositivo y su ítem.
  - `/rpgu recipes [texto]`: `RpguCommand` recibe un `BiConsumer<Player, String>` más. La consola recibe el aviso de «solo jugadores» que ya existe.
  - `/rpgu recipe validate`: en `RpguAdminCommands`, con `rpgutilities.admin`. `Host` gana `List<String> validateRecipes()`, que redacta `check()` con `rpgu.validate.recipe.<motivo>`. `validateConfigs()` añade esas mismas líneas.
  - `boolean openInRecipes(Player p, String text)` en `UtilitiesPlugin`: con RPGRoll-Recipes activo y `rpgrollrecipes.use`, ejecuta como el jugador `rpgroll-recipes:recetas buscar @rpgroll-utilities <texto>` y devuelve true. Si no, devuelve false y se abre el visor básico. Hasta la Tarea 6, en ese caso se envía `rpgu.recipes.unavailable`, que esa tarea elimina.

**Ciclo de vida:**
- `recipes.yml` entra en la lista de archivos que se copian al arrancar.
- La primera carga se hace en `ServerLoadEvent`, cuando ya están los tipos de las expansiones. Después se registra el `RecipeSource`. Ese registro marca como viejo el índice de RPGRoll-Recipes, aunque ya lo hubiera montado.
- `reloadAll()` recarga las recetas. Después retira el `RecipeSource` y lo vuelve a registrar, para que RPGRoll-Recipes rehaga el índice la próxima vez que se abra. No hace falta cambiar `recipes/`.
- Un problema se escribe en el log en cada carga. Un YAML ilegible se escribe como `SEVERE`.
- Como ingrediente, un id de Utilities vale si es un material o un comprimido. Como salida, vale cualquiera de `registry.ids()` o `extraItems()`, menos el dispositivo de depuración.
- `reservedIds` son los ids de las recetas fijas. `capacity` es la del `EnergySpec` de la mesa ya registrada (0 en T1), porque cambiar `tiers` pide reiniciar.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `unreadableFileKeepsPreviousRecipes`: carga un archivo bueno, lo cambia por YAML roto y recarga → mismo registro y motivo `yaml`. En una primera carga con YAML roto quedan solo las fijas.
  - `checkDoesNotChangeTheRegistry` y `reloadReplacesRecipes`.
  - `fixedRecipesAreAlwaysPresent`: `current()` tiene 106 recetas con los archivos incluidos en el jar (45 + 1 + 60).
  - `publishedIdsMatchBukkitKeys`: la compresión x1, la descompresión x1 y la primera mesa usan exactamente la clave de Bukkit, y el origen es `RPGRoll-Utilities`. Los ids no se repiten y ninguna receta pasa de 9 entradas.
  - `sourceReadsTheCurrentRegistry`: cambia la foto y la siguiente llamada a `recipes()` devuelve las nuevas.
  - `publishedEntriesFollowPermissions`: con el nodo negado, `isVisibleTo` es false.
  - `RpguCommandTest`: `recipes` con y sin texto, desde la consola y en la ayuda y el autocompletado; `recipe validate` con y sin permiso, sin problemas y con dos. También comprueba las palabras nuevas de `command-words.yml`.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*.recipe.*' --tests '*RpguCommandTest'`.
- [ ] **Paso 3: implementar.** `openInRecipes` y el nuevo registro del servicio se comprueban en el banco (Tarea 8), porque dependen de un servidor.
- [ ] **Paso 4: ver que pasan**, también `LangKeysTest`.

### Task 6: Visor básico

**Archivos:**
- Crear: `gui/RecipeViewerMenu.java`.
- Modificar: `UtilitiesPlugin.java` y los tres `lang/*.yml`.
- Pruebas: `gui/RecipeViewerMenuTest.java` y `gui/MenuIdsTest.java`.

**Interfaces:**
- Consume: `RecipeRegistry`, `RecipeItems`, `openInRecipes` y `ChatPromptManager`.
- Produce:
  - `RecipeViewerMenu(Player player, LangManager lang, Supplier<RecipeRegistry> recipes, RecipeItems items, Function<String, ItemStack> stationIcon, ChatPromptManager prompts, String query)`, con `ID = "recipes"` y 54 casillas. El catálogo y la ficha de una receta son dos vistas del mismo menú, sin otra ventana.
  - La sección `recipes` del menú principal (orden 100, icono `KNOWLEDGE_BOOK`, permiso `rpgutilities.use`). Hace lo mismo que `/rpgu recipes`: `openInRecipes` y, si devuelve false, este visor.

**Vistas:**
- **Catálogo:** en 0–44, una vez cada salida de las recetas permitidas, en el orden del registro y filtrada por la búsqueda. 45 y 53 cambian de página y 49 busca (con el botón derecho se borra). Clic izquierdo: cómo se hace. Clic derecho: para qué sirve.
- **Ficha:** las entradas en la rejilla 10–12, 19–21 y 28–30; la estación en 23 (con su nivel y el coste en RE), y la salida en 25. 45 y 53 cambian de receta, 49 vuelve al catálogo con su búsqueda y su página. El contador «receta x de n» va en la lore de la estación. Un clic en una entrada o en la salida abre su ficha: izquierdo, cómo se hace; derecho, para qué sirve. Si no tiene recetas de ese tipo, avisa con `menu.recipes.none` y no cambia de vista.
- La clave de cada casilla se guarda al dibujarla; no se deduce del ícono.
- El menú no da ni quita ítems. Todos los clics se cancelan.
- En cada clic se usa el registro actual. Si una receta ya no existe o el jugador perdió su permiso, vuelve al catálogo.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `catalogShowsEachOutputOnce` y `catalogHidesDeniedRecipes`.
  - `leftShowsHowToMakeAndRightShowsUses`: con `gear`, la ficha enseña su receta y, en usos, `motor`. Desde la ficha, el clic derecho en `IRON_INGOT` enseña sus usos, y el izquierdo avisa de que no hay receta.
  - `detailKeepsTheGridOfShapedRecipes`: la receta de la primera mesa ocupa las 9 casillas en orden.
  - `backRestoresPageAndSearch` y `removedRecipeReturnsToCatalog`.
  - `everyClickIsCancelled`: incluye Mayús+clic, teclas numéricas y doble clic.
  - `MenuIdsTest`: añadir `RecipeViewerMenu.ID`.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*.gui.*'`.
- [ ] **Paso 3: implementar**, quitar `rpgu.recipes.unavailable` de los tres idiomas y conectar el menú principal y el comando.
- [ ] **Paso 4: ver que pasan**, también `LangKeysTest`.

### Task 7: Arte de las mesas

**Archivos:**
- Crear: `utilities/art/fase3/mesas.py` (con `utilities/art/fase2/construir.py` y `energia.py` como modelo) y sus salidas en `utilities/src/main/resources/resourcepack/`.
- Modificar: `ResourcePackTest.java`, para que `modelKeys()` incluya `TableType.all(...)`.
- Vistas previas: `E:\Dev\RPGRoll\docs\utilities\arte\fase3\`, sin commit.

**Estilo:** el steampunk que Sack aprobó en la Fase 2. La silueta de cada mesa tiene que reconocerse sin leer el nombre:
- **T1:** banco de madera y piedra, con herrajes de cobre y herramientas.
- **T2:** acero remachado, engranajes y prensa.
- **T3:** circuitos, vidrio translúcido y un cristal que brilla, con textura animada.

Cada mesa tiene un modelo, que sirve para el bloque y el ítem. Tapa toda la rejilla `WAXED_COPPER_GRATE`, como las máquinas de la Fase 2, y no tiene modelo «encendido».

- [ ] **Paso 1:** ampliar `ResourcePackTest` y ver que falla porque faltan los tres modelos: `./gradlew :utilities:test --tests '*ResourcePackTest'`.
- [ ] **Paso 2:** generar los modelos y las texturas con la skill minecraft-models y sacar un PNG de cada mesa y otro con las tres juntas.
- [ ] **Paso 3:** ver que `ResourcePackTest` pasa y mirar los PNG: sin caras sin textura, sin partes fuera del bloque y con siluetas distintas.
- [ ] **Paso 4:** enviar las vistas a Sack con `SendUserFile`. **No se compila el jar hasta que apruebe el arte.**

### Task 8: Pruebas completas, banco y documentos

**Archivos:**
- Modificar, en `docs/utilities/`: `FEATURES.md`, `BALANCE.md` (costes en RE y rendimiento de las mesas frente a Machines), `SECURITY.md`, `ARCHITECTURE.md`, `COMPATIBILITY.md`, `QA.md`, `DEVELOPMENT_STATUS.md` (también el «Sin push» de la Fase 2, que ya no es cierto) y `CHANGELOG.md`.

- [ ] **Paso 1:** correr `./gradlew :utilities:test`. Esperado: 0 fallos y más de 328 pruebas.
- [ ] **Paso 2: pedir permiso a Sack** para compilar el jar dev, ponerlo en `utilities-qa` y reiniciarlo. Leer antes `E:\Dev\scratchpad\utilities-qa-20261126\CONTINUAR.md` y guardar el jar anterior en `plugins-fuera-f2`. Para probar la integración también hace falta un jar dev de RPGRoll-Recipes; se incluye en la misma pregunta.
- [ ] **Paso 3: banco sin RPGRoll-Recipes** (bots en 26.1.2 y RCON en 26.3; los bots no entran en 26.3).
  - Fabricar la primera mesa en la mesa vanilla. Con un comprimido en la rejilla, no sale nada.
  - Hacer la cadena hasta las mesas T2 y T3 con sus recetas, entregando solo ingredientes vanilla y conectando las mesas a generadores con cables.
  - Contar ítems y RE antes y después, con un clic y con Mayús+clic.
  - Probar el inventario lleno, la mesa sin RE, dos jugadores en la misma mesa y la mesa rota con el menú abierto.
  - Romper una mesa T2 con energía y colocarla de nuevo: conserva su RE.
  - Comprobar los UUID de dos baterías hechas con Mayús+clic y reiniciar el servidor.
  - Comprobar `/rpgu recipe validate`, una receta con ciclo y un YAML roto seguido de `/rpgu reload`, sin excepciones en el log.
- [ ] **Paso 4: banco con RPGRoll-Recipes.**
  - `/recetas fuentes` da 106 recetas en `RPGRoll-Utilities` y no aparece `rpgroll_utilities`.
  - La compresión enseña los pasos reales de x1 a x5 y ninguno repetido.
  - `/rpgu recipes` y la sección del menú abren su visor. Sin `rpgrollrecipes.use`, abren el básico.
  - Cambiar una receta y usar `/rpgu reload`. Al abrir el visor de nuevo, sale el cambio.
- [ ] **Paso 5: cliente** (con permiso de Sack para usar su cliente). Mirar las tres mesas colocadas y en el inventario, la luz, el brillo, los tres menús y los textos sin cursiva. Guardar las capturas en `resultados\f3-cliente\`. Con computer-use, Mayús+clic no llega al juego: ese caso queda cubierto por los bots.
- [ ] **Paso 6:** medir el tiempo por tick con 1200 dispositivos, como en la Fase 2, y apuntarlo. La comparación es con sus medias: 2,44 ms en 26.1.2 y 2,62 ms en 26.3.
- [ ] **Paso 7:** limpiar lo que se creó en el banco y actualizar los documentos con los resultados reales, también lo que no se probó. En FEATURES, `core_recipe_registry`, `core_recipe_viewer` y las tres mesas quedan hechas. `recipe_types`, `cmd_player` y `cmd_admin` quedan como parciales.
- [ ] **Paso 8:** revisión final de toda la rama y, después, preguntar a Sack cómo integrarla.

## Criterios de aceptación

| Criterio de PROJECT_PLAN | Cómo se comprueba |
|---|---|
| Cada ítem de las fases 1–3 tiene receta o un método documentado | `everythingHasARecipe` y `tierThreeIsReachableWithTheBaseOnly` (Tarea 3), y la cadena del banco (Tarea 8, paso 3) |
| El visor muestra cómo se hace y para qué sirve | `leftShowsHowToMakeAndRightShowsUses` (Tarea 6) y el cliente (Tarea 8, paso 5) |
| RPGRoll-Recipes las lista | `publishedIdsMatchBukkitKeys` (Tarea 5) y el banco (Tarea 8, paso 4) |

## Fuera de esta fase

- La API pública de recetas, las máquinas, la fundición de polvos y las salidas con probabilidad (Fase 4). `VanillaGuardListener.onBurn` seguirá bloqueando la fundición de todos nuestros ítems hasta entonces.
- La investigación bloqueada en el visor (Fase 7) y la guía `core_guide`.
- `station_assembler_tech`, `station_quantum`, `station_infusion` y `station_modular_tools`.
- El jar de venta. Sack tiene que confirmar `WAXED_COPPER_GRATE` como portador antes de vender, porque las mesas también lo usan.
