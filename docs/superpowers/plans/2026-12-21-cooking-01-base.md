# RPGRoll Cooking 0.1.0 (base: ítems, recetas, estaciones y libro): plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Un jugador cocina de verdad la cadena entera de 31 platos (del trigo a la hogaza, del maíz al taco) en 14
estaciones, guiado por un libro que dice qué falta, con los 12 menús dibujados.

**Architecture:** El contenido (ítems y recetas) es YAML leído a registros inmutables. La lógica (validador, plan de
cocina, cola de una estación) es Java puro, sin Bukkit, y se prueba sin servidor. Una estación es un bloque portador con un
`ItemDisplay`; su estado vive en el PDC del chunk y se escribe en cada cambio. Los menús nunca contienen ítems reales: cada
clic pide una acción al servicio, que mueve los ítems.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.16, JUnit 5.11.4 y Mockito 5.15.2. Arte: Python con Pillow y el
generador de `E:\Dev\sackito-network\infra\maquinas`.

**Spec:** `docs/superpowers/specs/2026-12-21-cooking-design.md`, §3, §4, §6, §7.1, §11 y §12.
**Catálogo:** `docs/superpowers/specs/2026-12-21-cooking-catalogo.md`; sus datos están en `tools/cooking/catalogo.py`.

## Alcance

Entra: ítems con icono 2D, 83 recetas (31 alimentos y 52 preparaciones), 14 estaciones con receta y el fregadero, utensilios
y recipientes, libro con árbol, validador, `/rpgcooking`, `Things` y `RecipeSource`.

**No entra** (tiene su versión): cultivos en el mundo (0.2.0), mortero portátil, bolsa, delantal y guantes (0.6.0), nutrientes y efectos (0.3.0), platos 3D (0.4.0), calidad,
cocina conectada, `vanilla-foods: hard` y todo lo demás de §15. En la 0.1.0 los 14 cultivos existen como ítem y se
consiguen con `/dar`. No es una versión para vender.

## Decisiones tomadas al planear [Claude]

1. **La receta va dentro del ítem.** `foods/<id>.yml` y `ingredients/<estación>.yml` llevan su bloque `recipe:`.
   `recipes/` queda para recetas sueltas o alternativas y empieza solo con `_reference_full.yml`.
2. **Agua y leche no son ítems**, sino dos medidores de la estación (0 a 12). El cubo suma 3 y la botella de agua, 1; vuelve el
   recipiente vacío. En la receta son `water:` y `milk:`. Un cubo entra solo si caben sus 3.
3. **La cola guarda los ítems exactos.** Al encargar N tandas se retiran del inventario y quedan en la estación. Una tanda
   se gasta al empezar. Cancelar devuelve las que no empezaron.
4. **El menú de estación no tiene ranuras de entrada**: se elige la receta y la cantidad. Es un clic por paso.
5. **Combustible del horno** con tabla propia en `stations/_fuel.yml`: la API no da el tiempo de quemado.
6. **Material base `TRIAL_KEY`**: no tiene receta, no se vende a aldeanos, no quema ni está en `restore` de Extras. Las
   bóvedas comparan componentes y no deberían aceptarla; se comprueba en el banco. Es una constante en `CookingItems`.
7. **Sin base de datos** en esta versión: no hay datos de jugador que guardar.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-cooking`, rama `cooking`, desde `main`. En `E:\Dev\RPGRoll` no se toca código.
- `:cooking`, versión `0.1.0`, `depend: [RPGRoll-Lib]`, `softdepend: [SackResourcePack, RPGRoll-Recipes, WorldGuard]`. Exige Lib
  1.1.16. Nunca `compileOnly(project(":core"))`. `:common` y los demás módulos no se tocan.
- Paquete `com.sack.rpgroll.cooking`; namespace `rpgroll_cooking`; tipo `rpgcooking` en `Things`; permisos `rpgcooking.use` y `rpgcooking.admin`.
- **Todo menú sale con su fondo dibujado en la misma tarea que lo estrena.** La prueba `MenuArtTest` falla si un menú no tiene
  fondo o si una casilla no coincide con el dibujo.
- `menus.pack: auto`, con el arte en el jar. Sin paquete, menús de cofre e ítems con su modelo `fallback`.
- Uso diario con un clic izquierdo en un menú: ni Mayús, ni clic derecho, ni chat.
- Como mucho 6 ingredientes por receta, 16 tandas por encargo y 4 encargos en cola por estación.
- Textos en `lang/` es, en y pt_BR; los nombres del contenido, en su YAML con los tres idiomas. Comentarios en español.
- Nombres, texturas y modelos originales; nada de Farmer's Delight, Pam's HarvestCraft, Rustic ni Mojang.
- `./gradlew :cooking:test --offline` sin preguntar. Compilar un jar, push, merge, tienda y servidor: cada uno con el OK de
  Sack. Commits locales en la rama `cooking`: con el OK de Sack a este plan.

## Review Focus

1. **Dos jugadores pulsan el mismo resultado a la vez, o el doble clic de uno:** sale una sola vez. Test en la tarea 7.
2. **Inventario lleno al recoger o cancelar:** entra lo que cabe y el resto se queda en la estación. Nada cae ni se borra. Test en la 7.
3. **Se borra o cambia una receta con tandas en cola** (`/rpgcooking reload`): la tanda empezada termina con lo que se
   guardó; las demás se devuelven. Test en la 7.
4. **Chunk descargado, o servidor apagado en seco, a mitad de tanda:** al volver, la tanda sigue y no se repite ni se pierde. Test en la 8.
5. **Ingrediente vanilla renombrado, encantado o de otro plugin** (una gema hecha sobre huevo): no se gasta. Test en la 6.

## Archivos

```text
cooking/build.gradle.kts, src/main/resources/{plugin,config,command-words}.yml, lang/, license/, resourcepack/
  resources: ingredients/{_raw,_tags,<estación>}.yml  foods/<id>.yml  recipes/_reference_full.yml
             stations/{<estación>,_heat,_fuel}.yml  utensils/{utensils,vessels}.yml
com.sack.rpgroll.cooking
  CookingPlugin                 arranque, recarga y cierre
  model/    ItemRef ItemKind CookItem Part Recipe StationKind Heat
  registry/ ContentParser ContentRegistry RecipeValidator Problem GainCheck
  plan/     CookPlan Effort
  item/     CookingItems ItemMatcher VanillaGuard
  station/  Order StationState StationLogic StationCodec StationRepository StationService
            StationListener StationDisplays HeatSource
  gui/      CookingMenus MenuIcons HubMenu BookMenu RecipeMenu StepsMenu StationMenu AmountMenu AdminMenu ProblemsMenu
  command/  CookingCommand
  integration/ CookingRecipeSource
tools/cooking/ catalogo.py catalogo_md.py contenido.py iconos.py menus.py
```

---

### Task 1: Rama, módulo vacío y documentos

**Files:** Create: `cooking/**` (esqueleto). Modify: `settings.gradle.kts` (`"cooking"`), `licensing.properties` (`cooking=0`).
Copiar de `E:\Dev\RPGRoll`: los tres documentos `2026-12-21-cooking-*`, este plan y `tools/cooking/`.

**Interfaces — Produces:** `CookingPlugin extends JavaPlugin`, con `LicenseGate.verify` y la comprobación de versión de la Lib igual que en
`TradersPlugin`, y `config.yml` con `language: es` y `menus.pack: auto`.

- [ ] **Step 1:** crear el worktree y copiar los archivos.
- [ ] **Step 2: test** `PluginFileTest.dependsOnlyOnLib`: `plugin.yml` tiene `depend == [RPGRoll-Lib]`, versión `0.1.0` y la misma versión
  que `build.gradle.kts`.
- [ ] **Step 3:** `./gradlew :cooking:test --offline` → FAIL (falta el módulo o el archivo).
- [ ] **Step 4:** esqueleto, `license/license.yml` y lang vacíos con una clave de prefijo.
- [ ] **Step 5:** `./gradlew :cooking:test --offline` → PASS. Commit `feat(cooking): módulo vacío y diseño`.

### Task 2: Lámina de estilo (la aprueba Sack antes de seguir con el arte)

**Files:** Create: `tools/cooking/iconos.py`, `tools/cooking/menus.py`, `docs/cooking/arte/lamina.png`.

**Interfaces — Produces:**
- `iconos.py`: `ICONS: dict[str, Callable[[ImageDraw, int, int], None]]`, `draw(id) -> Image` de 16×16 y `main()` que escribe `textures/item/<id>.png`,
  `models/<id>.json` e `items/<id>.json` en `cooking/src/main/resources/resourcepack/assets/rpgroll_cooking/`.
- `menus.py`: familia **`fogon`** (azulejo crema y azul, encimera de madera oscura, cobre en los bordes y, en los menús con la primera fila libre, una
  cocina encendida con ollas y trenzas de ajo). Mismo formato que `tools/traders/menus.py`: `MENUS`, glifo U+E000 y espacios U+F801 y U+F802.

- [ ] **Step 1:** dibujar 12 iconos: `flour`, `salt`, `starter`, `bread_dough`, `loaf`, `corn_tortilla`, `red_salsa`, `beef_taco`, `tomato`,
  `tomato_soup`, `knife_iron`, `jar`; y los fondos `station_fire` y `book`.
- [ ] **Step 2:** componer la lámina ×6 con los 12 iconos sobre fondo claro y oscuro y los dos menús con ítems encima. Mirarla con Read y corregir
  lo que no se reconozca a tamaño real.
- [ ] **Step 3:** enviarla a Sack y **esperar su OK**. Las tareas 3, 4 y 7 no dependen de él y pueden avanzar.
- [ ] **Step 4:** commit `art(cooking): lámina de estilo`.

### Task 3: Modelo, lectura de YAML y validador

**Files:** Create: `model/*`, `registry/{ContentParser,ContentRegistry,RecipeValidator,Problem}.java`, `recipes/_reference_full.yml`.
Test: `ContentParserTest`, `RecipeValidatorTest`.

**Interfaces — Produces:**
- `record ItemRef(String type, String id)`, `static ItemRef parse(String)`: `minecraft:egg`, `rpgcooking:flour`; sin tipo → `IllegalArgumentException`.
- `enum ItemKind { RAW, PREP, FOOD, DRINK, VESSEL, UTENSIL, STATION, BOOK }`.
- `record CookItem(String id, ItemKind kind, Map<String, String> names, String fallback, String vessel, String utensil, int durability, double speed, int maxStack, Integer hunger)`;
  `vessel`, `utensil` y `hunger` pueden ser null.
- `enum StationKind { EVAPORATOR, MILL, MORTAR, BOARD, MIXER, PREP, PRESS, PAN, POT, OVEN, GRILL, FERMENTER, RACK, FRIDGE, SINK }` con `Group group()`:
  `HAND` (mortar, board, mixer, prep), `FIRE` (pan, pot, grill), `OVEN`, `TIME` (evaporator, mill, fermenter, rack, fridge), `PRESS`, `SINK`.
- `enum Heat { NONE, LOW, MEDIUM, HIGH }`.
- `record Part(List<ItemRef> options, int amount)`.
- `record Recipe(String id, StationKind station, List<Part> parts, int water, int milk, ItemRef output, int amount, int ticks, Heat heat, String utensil, String vessel, ItemRef byproduct, int byproductAmount)`.
- `record Problem(Level level, String where, String key, List<String> args)`, `enum Level { ERROR, WARNING }`.
- `ContentRegistry.load(Path folder, Function<ItemRef, Boolean> external) -> ContentRegistry` con `item(id)`, `items()`, `recipe(id)`, `recipes()`,
  `recipesAt(StationKind)`, `producing(ItemRef)`, `using(ItemRef)` y `problems()`. Una entrada con ERROR se omite; las demás cargan.
- `RecipeValidator.check(Collection<Recipe>, Predicate<ItemRef> exists) -> List<Problem>`.

El calor de cada receta sale de la estación: `pot` y `grill`, `LOW` (basta una fogata); `pan`, `MEDIUM`; `oven` usa combustible; el resto, `NONE`. La receta puede cambiarlo.

- [ ] **Step 1: tests**
  - `ContentParserTest.readsReference`: el `beef_taco` de §4.4 del diseño → 5 partes, la quinta con 2 opciones, `amount == 2`, `ticks == 80`, `heat == NONE`.
  - `ContentParserTest.rejects` (parametrizado): 7 ingredientes, `amount: 0`, `ticks: 0`, estación desconocida, `water: 13`, utensilio que no existe, id con mayúsculas → ERROR, y el resto del archivo carga.
  - `RecipeValidatorTest.unknownIngredient`, `.cycle` (`a→b→c→a`, el aviso nombra los tres), `.orphan` (preparación sin uso → WARNING; un subproducto no avisa), `.sameInputsAllowed` (carne picada y filete salen de la misma res en la tabla: válido, porque la receta se elige en el menú).
  - `RecipeValidatorTest.brokenChain`: si falta la harina, caen `bread_dough`, `proofed_dough` y `loaf`, cada una con su motivo.
- [ ] **Step 2:** `./gradlew :cooking:test --offline` → FAIL.
- [ ] **Step 3:** implementar. `_reference_full.yml` documenta cada clave y no se carga (los archivos con `_` se saltan, salvo `_raw`, `_tags`, `_heat` y `_fuel`).
- [ ] **Step 4:** mismo comando → PASS. Commit `feat(cooking): modelo, lectura y validador`.

### Task 4: Plan de cocina, esfuerzo y bucles

**Files:** Create: `plan/{CookPlan,Effort}.java`, `registry/GainCheck.java`. Test: `CookPlanTest`, `EffortTest`, `GainCheckTest`.

**Interfaces — Consumes:** `ContentRegistry`, `Recipe`. **Produces:**
- `record Step(Recipe recipe, int batches, boolean ready)`; `record Missing(Part part, int amount)`.
- `CookPlan.of(ContentRegistry, ItemRef target, int amount, Map<ItemRef, Integer> have) -> CookPlan` con `List<Step> steps()` (en orden de cocina),
  `List<Missing> missing()` (solo materias primas) y `Optional<Step> next()` (el primero con `ready`).
- `Effort.steps(ItemRef) -> int`, `Effort.raw(ItemRef) -> double`, `Effort.value(ItemRef) -> double`, `Effort.hunger(ItemRef) -> int`.
- `record Edge(String in, String out, double ratio)`; `GainCheck.gains(Collection<Edge>) -> List<List<String>>`, una vuelta por hallazgo.

Algoritmo de `CookPlan`: demanda en orden topológico inverso. Para cada ítem, `falta = demanda − have`; si es mayor que 0 y tiene receta, `tandas = techo(falta / amount)` y suma sus
partes por tanda; así un intermedio compartido se cuenta una vez y su sobrante se aprovecha. Con varias opciones, gana la que más se tenga; en empate, la primera.
`value = raw × min(3, 1 + 0,12 × steps)`. `hunger = redondeo(2 + 2,2 × √value)`, entre 1 y 14; en `DRINK`, la mitad, mínimo 1. `raw` no cuenta agua ni subproductos.
Agua y leche no entran en `missing` ni impiden `ready`: el menú las muestra como nota del paso.
`GainCheck` busca ciclos con producto de razones > 1 + 1e-9 (Bellman-Ford sobre `−ln(ratio)`). Las aristas son las recetas de Cooking y las de Bukkit (mesa, horno, ahumador, fogata y cortapiedras).

- [ ] **Step 1: tests**
  - `CookPlanTest.loafFromNothing`: 1 `loaf` sin nada → tandas `flour` 3, `salt` 1, `starter` 1, `bread_dough` 1, `proofed_dough` 1, `loaf` 1; cada paso va después de los que necesita. Falta: trigo 6 y una fruta.
  - `CookPlanTest.usesWhatYouHave`: con 5 `flour` y 1 `salt` no aparecen esos pasos. `next()` es `starter` si hay fruta.
  - `CookPlanTest.sharedIntermediate`: `beef_taco` ×2 → `salt` aparece una vez.
  - `EffortTest`: `steps(loaf) == 6`, `steps(beef_taco) == 17`, `steps(juice) == 1`; `hunger` de todos los alimentos entre 1 y 14; `hunger(beef_taco) > hunger(toast)`.
  - `GainCheckTest`: `a→b 2`, `b→a 0,5` no gana; `a→b 2`, `b→a 0,6` sí, y devuelve `[a, b]`.
- [ ] **Step 2:** `./gradlew :cooking:test --offline` → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): plan de cocina, esfuerzo y bucles`.

### Task 5: Contenido y sus iconos (tras el OK de la tarea 2)

**Files:** Create: `tools/cooking/contenido.py`, `ingredients/*.yml`, `foods/*.yml` (31), `stations/*.yml` (15), `utensils/*.yml` e iconos. Test: `BundledContentTest`.

**Interfaces — Produces:** el contenido de tanda 1 de `catalogo.py`, con `ticks = segundos × 20` de su tabla `SEC`. `contenido.py` añade los nombres en inglés y
portugués y el `fallback` de cada ítem, y escribe los YAML **una vez**: después manda el YAML y el script se niega a pisarlo sin `--force`.

- Listas de `_tags.yml`: las del catálogo, solo con los miembros que existen en la 0.1.0.
- Utensilios: `knife` (piedra 96, cobre 160, hierro 250, diamante 900, netherita 1600 usos; velocidad 1; 1,1; 1,2; 1,35; 1,5), y `ladle`, `spatula`, `roller`, `mold`, `tray` y `skewer` de un solo material (200 usos, velocidad 1).
- Recipientes: `jar`, `bottle` (es `minecraft:glass_bottle`), `bowl` (`minecraft:bowl`), `plate`, `cup` y `glass`.
- `_heat.yml`: fogata encendida `LOW`; horno vanilla encendido y magma `MEDIUM`; lava y fogata de almas encendida `HIGH`. `_fuel.yml`: carbón y carbón vegetal 1600, bloque de carbón 16000, vara de blaze 2400, troncos y tablones 300.
- Estación: material de fabricación en `craft:`, con forma y materiales vanilla. Estados del modelo: `rpgroll_cooking:station/<id>` y `<id>_on`.

- [ ] **Step 1: test** `BundledContentTest`: 31 alimentos, 52 preparaciones, 83 recetas, 14 estaciones con receta más el fregadero; `problems()` sin ningún ERROR; cada ítem tiene nombre en los
  tres idiomas, `fallback` que es un `Material`, y sus archivos `items/<id>.json`, `models/<id>.json` y textura de 16×16 que no es igual a otra; ninguna cadena pide algo que no exista.
- [ ] **Step 2:** `./gradlew :cooking:test --offline` → FAIL.
- [ ] **Step 3:** contenido, y después iconos: 14 cultivos, 83 ítems, los subproductos, utensilios y recipientes en 2D; las 15 estaciones, modelo de bloque sencillo con apagado y encendido. Lámina completa en `docs/cooking/arte/iconos.png`; mirarla con Read.
- [ ] **Step 4:** → PASS. Commit `feat(cooking): contenido y arte de la 0.1.0`.

### Task 6: Ítems, reconocimiento, comer y guarda

**Files:** Create: `item/{CookingItems,ItemMatcher,VanillaGuard}.java`. Test: `ItemMatcherTest`, `VanillaGuardTest`, `CookingItemsTest`.

**Interfaces — Produces:**
- `CookingItems.create(String id, int amount) -> Optional<ItemStack>`; `static Optional<String> id(ItemStack)`; clave PDC `rpgroll_cooking:id`; `damageUtensil(ItemStack, int) -> ItemStack` (null si se rompe).
- `ItemMatcher.matches(ItemStack, ItemRef) -> boolean`: propio, por PDC; vanilla, solo con `PaymentItems.isPlain`; otro tipo, `isSimilar` con una muestra de `Things`. `count(PlayerInventory) -> Map<ItemRef, Integer>`.
- Comida: componentes `FOOD` con `Effort.hunger` y saturación `0,6 × hambre`, `CONSUMABLE` (comer o beber) y `USE_REMAINDER` con su recipiente. `model` = `rpgroll_cooking:<id>` si el pack se sirve; si no, el `fallback`.

- [ ] **Step 1: tests**
  - `ItemMatcherTest`: huevo simple sí; huevo con nombre, con encantamiento o con PDC ajeno, no. Harina propia sí; `TRIAL_KEY` sin PDC, no.
  - `CookingItemsTest.stacksTogether`: dos `flour` creadas aparte son `isSimilar`. `.remainder`: la sopa de tomate deja `minecraft:bowl`; la tostada, nada.
  - `VanillaGuardTest`: un ítem propio anula una receta ajena de mesa, yunque y cortapiedras, no quema en un horno y no paga a un aldeano; nuestras recetas de `craft:` sí lo aceptan.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar; `VanillaGuard` sigue a `VanillaGuardListener` de Utilities. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): ítems, comida y guarda`.

### Task 7: Lógica de una estación (sin Bukkit)

**Files:** Create: `station/{Order,StationState,StationLogic}.java`. Test: `StationLogicTest`.

**Interfaces — Consumes:** `Recipe`. **Produces**, genéricas en el ítem `S` para probarlas sin servidor:
- `record Order<S>(String recipe, UUID by, List<List<S>> batches)`: lo que se retiró, por tanda.
- `StationState<S>`: `kind`, `owner`, `water`, `milk`, `fuel` (ticks), `utensil` (S o null), `queue` (máx. 4), `running` (`Running<S>(String recipe, List<S> outputs, int total, int done)` o null), `outputs` (9 huecos), `lastTick`.
- `StationLogic.advance(state, long ticks, Env env) -> boolean` (true si cambió). `Env`: `Heat heat()`, `boolean sun()`, `Optional<Recipe> recipe(String)`, `List<S> outputsOf(Recipe)`, `double speed()`, `int maxStack(S)`, `boolean similar(S, S)`.
- `enqueue(state, Recipe, List<List<S>>) -> Result` (`OK`, `QUEUE_FULL`, `NO_UTENSIL`); `take(state, int slot, long revision) -> S` (null si la revisión no coincide o está vacío); `cancel(state, int order) -> List<S>`; `revision()` sube en cada cambio.

Reglas: una tanda empieza solo si hay agua, leche, utensilio, calor o combustible, y **sitio para su resultado**; ahí gasta todo y fija `outputs`. Sin calor se detiene y conserva `done`. La pila de evaporación va ×2 con sol o calor.
El recipiente de cada ingrediente usado se devuelve con el resultado. Al terminar, el utensilio pierde 1 uso.

- [ ] **Step 1: tests**
  - `spendsAtStart`, `waitsForRoom` (salidas llenas → no gasta), `pausesWithoutHeat`, `burnsFuel` (1600 ticks de carbón = 2 hornadas de 800), `returnsVessels` (salsa de tomate en sopa → vuelve el tarro), `sunDoubles`.
  - `advanceIsAdditive`: avanzar 1000 de golpe deja el mismo estado que 100 veces 10.
  - `takeTwice` (Review Focus 1): dos `take` con la misma revisión → el segundo, null.
  - `cancelReturnsOnlyPending` y `cancelKeepsWhatDoesNotFit` (Review Focus 2): el servicio devuelve a `outputs` o deja en cola lo que no cupo.
  - `recipeGone` (Review Focus 3): receta ausente con 1 tanda en marcha y 3 en cola → termina la primera con lo guardado y las 3 vuelven.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** `./gradlew :cooking:test --offline` → PASS.
- [ ] **Step 5:** commit `feat(cooking): cola y proceso de las estaciones`.

### Task 8: Estaciones en el mundo

**Files:** Create: `station/{StationCodec,StationRepository,StationService,StationListener,StationDisplays,HeatSource}.java`. Test: `StationCodecTest`, `StationRepositoryTest`, `StationListenerTest`, `HeatSourceTest`.

**Interfaces — Produces:**
- `StationCodec.write(StationState<ItemStack>) -> byte[]` y `read(byte[])`, con versión `1` en el primer byte; ítems con `ItemStack.serializeItemsAsBytes`. Una versión desconocida no se borra: la estación queda bloqueada y avisa.
- `StationRepository`: PDC del chunk `rpgroll_cooking:stations`, por posición local. `get(Block)`, `put`, `remove`, `loaded()`. **Escribe en cada cambio**, no al descargar.
- `StationService`: `place`, `breakAt`, `interact(Player, Block)`, `enqueue(Player, Station, Recipe, int batches) -> int` (las que entraron), `take`, `cancel`, `fill`, `setUtensil`. Todo comprueba distancia (≤ 6), chunk cargado y `Protection.canBreak`.
- `HeatSource.at(Block below) -> Heat`.

Portador `WAXED_COPPER_GRATE` con `ItemDisplay` a escala 1,002. Revisión cada 10 ticks, solo estaciones activas en chunks cargados. Al cargar el chunk se avanza lo transcurrido (`world.getGameTime()`), con tope de 2 horas. El avance
fuera de línea usa el calor que haya al volver. El fregadero llena cubos y botellas, sin gastar nada.

- [ ] **Step 1: tests**
  - `StationCodecTest.roundTrip` con cola, tanda en marcha, utensilio gastado y medidores; `.unknownVersionLocks`.
  - `StationRepositoryTest.writesEveryChange`: tras `enqueue`, el PDC ya tiene la cola (Review Focus 4). `.reloadContinues`: leer de nuevo a mitad de tanda conserva `done` y no repite el gasto.
  - `StationListenerTest`: romper suelta contenido y estación una vez; explosión, pistón, enderman y `MachineBreakEvent` no dejan estado huérfano; sin permiso de `Protection` no se abre ni se rompe; dos `ItemDisplay` → se queda uno.
  - `HeatSourceTest`: cada caso de `_heat.yml` y una fogata apagada → `NONE`.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): estaciones en el mundo`.

### Task 9: Menús de estación, dibujados

**Files:** Create: `gui/{CookingMenus,MenuIcons,StationMenu,AmountMenu}.java`; `resourcepack/.../{font,textures}/menus/`. Modify: `tools/cooking/menus.py`. Test: `StationMenuTest`, `AmountMenuTest`, `MenuArtTest`.

**Interfaces — Consumes:** `StationService`. **Produces:** `CookingMenus.skin()` y `register(configured, served)` con `JAR_PACK = "rpgroll_cooking:menus"`; cada menú con `static final String ID` y sus casillas como constantes.

| Fondo | Filas | Contenido | Botones dibujados | Huecos (el ítem se ve) |
|---|---|---|---|---|
| `station_hand`, `station_fire`, `station_oven`, `station_time`, `station_press` | 6 | recetas 0-26, resultados 36-44 | 45 recoger todo, 49 cerrar, 53 libro | 27 y 35 páginas, 28 utensilio, 29 agua, 30 leche, 31 en marcha, 32 calor o combustible, 33 cancelar cola |
| `amount` | 3 | — | 10 una, 11 cuatro, 12 dieciséis, 13 las que pueda, 15 volver | 4 plato |

Cada fondo de estación lleva su escena: tabla y cuchillos; fuego y ollas; boca de horno; molino y tinajas; prensa de husillo. Las recetas que se pueden hacer ya van primero; las demás, atenuadas, dicen qué falta. Clic en un cubo, combustible o
utensilio del inventario propio lo mete. La barra de progreso de la casilla 31 se refresca cada 10 ticks.

- [ ] **Step 1: tests**
  - `StationMenuTest`: clic en receta posible abre `amount`; en una imposible, `recipe`. Clic en un resultado llama a `take` con la revisión que se pintó. Arrastrar, Mayús + clic, teclas numéricas y doble clic se cancelan. Dos jugadores con la misma estación abierta ven el cambio.
  - `AmountMenuTest`: «las que pueda» con material para 7 → encarga 7; nunca más de 16.
  - `MenuArtTest`: cada clase `*Menu` con `ID` tiene `font/menus/<id>.json` y textura de 114 + 18 × filas de alto; sus casillas coinciden con las de `MENUS` en `menus.py` (el script las escribe en `src/test/resources/menus.json`); no hay fondos sin clase ni dos iguales.
- [ ] **Step 2:** → FAIL. **Step 3:** dibujar los 6 fondos, mirarlos en `docs/cooking/arte/menus.png` y programar los menús. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): menús de estación dibujados`.

### Task 10: Libro, árbol, administración y comando, dibujados

**Files:** Create: `gui/{HubMenu,BookMenu,RecipeMenu,StepsMenu,AdminMenu,ProblemsMenu}.java`, `command/CookingCommand.java`, `command-words.yml`. Modify: `tools/cooking/menus.py`. Test: uno por menú, `CookingCommandTest`, `LangKeysTest`.

**Interfaces — Consumes:** `ContentRegistry`, `CookPlan`, `ItemMatcher.count`.

| Fondo | Filas | Contenido | Botones dibujados | Huecos |
|---|---|---|---|---|
| `hub` | 3 | — | 11 libro, 13 puedo hacer ya | 15 administración (solo con permiso) |
| `book` | 6 | 0-44 | 49 volver, 52 puedo hacer ya | 45 y 53 páginas, 47 sección |
| `recipe` | 6 | ingredientes 28-33, usos 37-43 | 45 volver, 47 pasos | 4 plato, 13 estación, 11 recipiente, 15 utensilio |
| `steps` | 6 | 0-44, un paso por casilla | 49 volver | 45 y 53 páginas, 47 siguiente paso |
| `admin` | 6 | 0-44, clic para darse el ítem | 47 problemas, 49 volver | 45 y 53 páginas, 51 sección |
| `problems` | 6 | 0-44 | 47 validar otra vez, 49 volver | 45 y 53 páginas |

- En `recipe`, clic en un ingrediente abre su receta; volver deshace el camino. Con alternativas, rotan cada segundo.
- En `steps`, verde lo que ya tienes, amarillo lo que puedes hacer ahora y gris lo que espera. Cada paso dice estación y tandas. Clic abre su receta.
- El libro físico es un ítem con receta y abre `book`. `/rpgcooking` y `/cocina` abren `hub`.
- Subcomandos: `recipes`, `recipe <id>`, `give <id> [cantidad] [jugador]`, `validate`, `reload`, `admin`. `menu` equivale a no poner nada. `nutrition`, `profile` y `kitchen` llegan en sus versiones y no se registran aún.

- [ ] **Step 1: tests**
  - `RecipeMenuTest.goesDownAndBack`: `beef_taco` → `corn_tortilla` → `corn_dough` → volver dos veces → `beef_taco`.
  - `StepsMenuTest.colours`: con solo trigo, `flour` en amarillo y `bread_dough` en gris.
  - `BookMenuTest.craftableNow`: con 2 `mc:wheat`, la lista es `flour`.
  - `CookingCommandTest`: sin permiso no completa ni ejecuta `admin`, `give`, `validate` ni `reload`; `give` con id malo sugiere; `reload` con un YAML roto conserva el contenido anterior.
  - `MenuArtTest` ya cubre los 12 fondos. `LangKeysTest`: las mismas claves en los tres idiomas y ninguna sin uso.
- [ ] **Step 2:** → FAIL. **Step 3:** dibujar los 6 fondos restantes, mirarlos y programar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): libro, pasos y administración dibujados`.

### Task 11: Fabricar estaciones y enlaces con otros módulos

**Files:** Create: `integration/CookingRecipeSource.java`, `item/CraftRecipes.java`. Modify: `CookingPlugin.java`. Test: `CraftRecipesTest`, `CookingRecipeSourceTest`.

**Interfaces — Produces:** `Things.give(this, "rpgcooking", ids, id -> items.create(id, 1))`; `CookingRecipeSource implements RecipeSource` con una `RecipeStation` por estación (`rpgroll-cooking:<id>`); `CraftRecipes.register()` y `unregister()`.

- [ ] **Step 1: tests:** `CraftRecipesTest.survivesReload`: con `ServerResourcesReloadedEvent` se registran otra vez, sin duplicar. `CookingRecipeSourceTest`: 83 entradas; agua y leche salen como nota; el utensilio, como nota.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar; al cerrar el plugin, cerrar los menús antes de soltar los servicios (fallo C1 de Utilities). **Step 4:** → PASS.
- [ ] **Step 5:** suite del módulo y `python tools/validate-models.py` sobre `cooking` → PASS. Commit `feat(cooking): recetas de fabricación e integraciones`.

### Task 12: Banco y cliente (pide el OK de Sack para compilar)

**Files:** Create: `docs/cooking/QA-0.1.0.md`; banco en `E:\Dev\scratchpad\cooking-qa`.

- [ ] **Step 1:** pedir permiso y compilar `:cooking:jar -Prpgroll.dev=true`.
- [ ] **Step 2: bots en Paper 26.1.2:** hogaza completa desde trigo; taco completo; dos bots recogen el mismo resultado; inventario lleno; `docker kill` a mitad de tanda; chunk descargado; `/rpgcooking reload` con cola; `/minecraft:reload`; explosión y pistón; tolva pegada; la comida base en una bóveda y con un
  bibliotecario; WorldGuard. Contar ítems antes y después en cada caso.
- [ ] **Step 3: carga:** 300 estaciones activas durante 1 minuto; anotar MSPT medio y p95. Más de 1 ms de media → parar y corregir.
- [ ] **Step 4: cliente 26.3:** los 12 menús, con el paquete, sin publicar y rechazándolo; las 15 estaciones apagadas y encendidas; comer y recibir el recipiente. Capturas en `docs/cooking/arte/`.
- [ ] **Step 5:** informe con PASS, FAIL y lo no probado. Commit `docs(cooking): QA de la 0.1.0`.

### Task 13: Prueba de las dos técnicas de cultivo (independiente; también pide el OK para compilar)

Decide cómo se ven los cultivos de la 0.2.0. Es código de usar y tirar en `E:\Dev\scratchpad\cooking-cultivos`, fuera del repositorio.

- [ ] **Step 1:** plugin mínimo con `/siembra <estado|display> <n>` y un paquete con un cultivo de prueba de 5 etapas. Listar qué estados de bloque quedan libres sin chocar con las menas de Items (`note_block`), ItemsAdder, Oraxen ni Nexo.
- [ ] **Step 2:** medir 0, 1000 y 5000 plantas con cada técnica y con trigo: MSPT medio y p95 en Paper 26.3, y FPS del cliente en el mismo sitio. Un minuto por medida.
- [ ] **Step 3:** criterio de §5.1: hasta 1 ms de media añadido y hasta 10 % menos de FPS que con trigo. Escribir cifras y elección en `docs/cooking/cultivos-prueba.md`. Si ninguna cumple, parar y consultar a Sack.

---

## Después de este plan

La 0.2.0 (cultivos) tiene su propio plan cuando la tarea 13 dé cifras. Sus menús también nacen dibujados.
