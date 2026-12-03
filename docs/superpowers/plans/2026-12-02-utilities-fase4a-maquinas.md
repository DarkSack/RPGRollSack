# RPGRoll Utilities · Fase 4A (motor de máquinas y cinco máquinas) — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** primera expansión de Utilities, con cinco máquinas que procesan ítems con RE, se pasan la producción entre ellas y admiten mejoras.

**Arquitectura:**
- El motor va en la base (`utilities`, paquete nuevo `…utilities.machine`), porque Farming, Arcane y las demás expansiones lo usarán. Incluye el proceso, las mejoras, las caras, el empuje y los menús.
- `utilities-machines` (plugin RPGRoll-Utilities-Machines) es contenido: cinco `MachineSpec`, `machines.yml`, textos y arte. Solo usa el paquete `…utilities.api`.
- `UtilRecipe` sigue siendo el único modelo de receta. Gana `ticks`, que es 0 en las mesas.
- Los ítems se gastan al terminar la operación. Todo el estado vive en la fila del dispositivo (inventario y `data`), sin migraciones.

**Tecnologías:** Paper API 26.1.1, Java 25, JUnit 5 + Mockito. Arte con la skill minecraft-models.

**Spec:**
- `docs/superpowers/specs/2026-11-25-rpgroll-utilities-design.md`, §2, §5.1, §5.2, §5.5, §5.6, §5.9, §5.10, §6 y §8.
- `docs/utilities/PROJECT_PLAN.md`, fila 4. `docs/utilities/BALANCE.md`, §2 y §3.
- `docs/utilities/FEATURES.md`: `furnace_electric`, `crusher`, `alloy_smelter`, `compactor`, `press_industrial`, `core_upgrades`, `upgrade_items`, `core_menu_faces`, `recipe_types` y `core_api`.

**Decisiones de Sack (2026-12-02):**
1. **Alcance:** las máquinas que nombra PROJECT_PLAN entran ahora y **la venta espera a las 41 del catálogo**. Sustituye a «la primera tanda sale tras la Fase 4» solo en que la fase 4 pasa a tener varias partes.
2. **Conexiones:** máquinas pegadas o con tuberías. Pegadas, en este plan; las tuberías, en la fase 5, sobre las mismas caras. Cofres y tolvas, no.
3. **Mejoras:** velocidad, eficiencia y paralelo, de un solo nivel. Capacidad y los otros nueve tipos se aplazan.
4. **Lavadora:** pasa a 4B, con los fluidos. Aquí quedan cinco máquinas y el máximo es de 2 polvos por mineral bruto.

**Decisiones mías (Sack puede cambiarlas al aprobar):**
1. Números y recetas de `machines.yml` (Tarea 6): 58 recetas de máquina y 8 de mesa.
2. La fundidora da el doble que la mesa con los mismos ingredientes. La prensa gasta la mitad de metal en las placas.
3. El horno eléctrico hace también las recetas de horno vanilla (solo las del namespace `minecraft`). No da experiencia: el recolector de experiencia llega más adelante.
4. Las caras son absolutas (norte, sur, este, oeste, arriba y abajo). El menú enseña qué hay en cada una. Los modelos tienen los cuatro lados iguales.
5. Todas las caras empiezan en **entrada**. Para montar una cadena basta con poner en **salida** una cara de la primera máquina.
6. Dos máquinas de dueños distintos solo se pasan ítems si cada dueño puede usar la otra, igual que la energía.
7. Las mejoras son ítems de la base (`materials.yml`), no apilables, y su receta viene con Machines. Sin ninguna expansión solo salen con `/rpgu give`.
8. Las mejoras repetidas se multiplican. Si se sumaran, cuatro de velocidad bajarían el gasto por operación al 57 % y la tabla de BALANCE se contradiría.
9. La prensa no lleva moldes ni selector. Cada ingrediente tiene una sola receta en la máquina y la configuración rechaza las repetidas.
10. Partes siguientes: **4B**, fluidos (`core_fluids`) con las ocho máquinas que los piden (lavadora incluida); **4C**, las demás máquinas de recetas; **4D**, las que tocan el mundo o las entidades; **4E**, multibloques. Cada una con su plan.

## Restricciones globales

- Siguen vigentes las de las fases 1–3:
  - paquete `com.sack.rpgroll.utilities`; namespace `rpgroll_utilities`, salvo las claves de receta, que usan `rpgroll-utilities`;
  - `SafeMath` para la energía, siempre en `long`;
  - nada de SQL en el hilo principal, y nada de mundo ni inventarios fuera de él;
  - ninguna tarea por dispositivo ni por menú;
  - textos en `lang/es.yml`, `en.yml` y `pt_BR.yml`, sin texto fijo en el código;
  - no tocar `common/`, `recipes/` ni `machines/` (RPGRoll-Machines es otro producto);
  - en `…utilities.api` solo se añade; no cambia ninguna firma.
- `utilities-machines` importa solo `…utilities.api`, la Lib y su licencia. Su paquete es `com.sack.rpgroll.utilities.machines`.
- Búfer y transferencia de una máquina: los de su nivel en `energy.yml` (T1 10 000 RE y 100 RE/t; T2 100 000 RE y 500 RE/t).
- Topes: duración mínima de 5 ticks y 4 operaciones a la vez como máximo.
- **Antes de cualquier `gradlew build`, `jar` o `shadowJar`, preguntar a Sack.** `./gradlew :utilities:test :utilities-machines:test` sí se puede correr.
- Se trabaja en un worktree nuevo, `E:\Dev\scratchpad\rpgroll-utilities-f4`, creado desde el `main` del momento. Sin commits salvo que Sack los autorice: cada tarea acaba con una instantánea de árbol, como en las fases 2 y 3. No se tocan los worktrees f2 y f3.
- No tocar los contenedores de otras sesiones. El banco es `utilities-qa-f3`.

## Foco de revisión

1. **El servidor se cae justo después de pasar ítems entre dos máquinas.** Al arrancar, los ítems están en una de las dos, nunca en las dos ni en ninguna (Tarea 4: `closingOneMenuSavesBothMachines`, `unloadingOneChunkSavesThePartner` y `breakingSavesThePartnerFirst`).
2. **Trampas con la operación en marcha.** Empezar con un mineral y meter 63 al 99 %, o quitar las mejoras a mitad, no da producción gratis (Tarea 3: `lateInputsDoNotRideAlong` y `upgradesApplyToTheNextJob`).
3. **Salida llena o casi.** No se gasta nada que no quepa. Con paralelo, hace menos a la vez y no se bloquea (Tarea 3: `fullOutputConsumesNothing` y `parallelShrinksToFit`).
4. **Una cadena circular de recetas crea ítems**, por ejemplo hierro → polvo ×2 → hierro. La receta que cierra la ganancia se omite con su motivo (Tarea 1: `gainingLoopIsSkipped`).
5. **`machines.yml` roto o la expansión quitada.** Las mesas y la base siguen igual. Una operación cuya receta ya no existe se descarta sin gastar los ítems (Tareas 1 y 3: `brokenExpansionFileKeepsItsLastGoodVersion` y `vanishedRecipeDropsTheJob`).

---

## Mapa de archivos

```
utilities/src/main/java/com/sack/rpgroll/utilities/
  api/MachineSpec.java        lo que una expansión declara de una máquina
  api/ExpansionTexts.java     textos de una expansión
  machine/MachineType.java    DeviceType de toda máquina: ranuras, filtro y tick
  machine/MachineJob.java     la operación en marcha, como texto en data["job"] (puro)
  machine/Upgrades.java       ids y efecto de las mejoras (puro)
  machine/Faces.java          modo de cada cara, en data["faces"] (puro)
  machine/ItemPusher.java     empuja la salida al dispositivo vecino
  recipe/MachineRecipes.java  recetas por máquina, con las importadas (puro)
  recipe/GainCheck.java       ¿esta receta cierra un ciclo que gana? (puro)
  recipe/VanillaSmelting.java recetas de horno vanilla → UtilRecipe
  gui/MachineMenu.java  gui/FacesMenu.java  gui/SlotClicks.java
  (se modifican) api/{UtilitiesApi,DeviceType}, device/{BlockPos,Device,DeviceInventory,DeviceService},
  scheduler/Flusher, energy/CableDisplays, materials/MaterialItems, recipe/{UtilRecipe,RecipesConfig,RecipeLoader,
  RecipeRegistry,UtilitiesRecipeSource}, gui/{DeviceMenu,RecipeViewerMenu}, UtilitiesPlugin
utilities/src/main/resources/   materials.yml  lang/*.yml  resourcepack/…
utilities/art/fase4/mejoras.py  utilities/art/fase3/fondos.py (se amplía)
utilities-machines/
  build.gradle.kts  art/maquinas.py
  src/main/java/com/sack/rpgroll/utilities/machines/{MachinesPlugin,MachineCatalog}.java
  src/main/resources/ plugin.yml  machines.yml  lang/{es,en,pt_BR}.yml  license/license.yml  resourcepack/…
settings.gradle.kts (include)  licensing.properties (utilities-machines=0)
```

---

### Task 1: Recetas de máquina en el registro

**Archivos:**
- Crear: `recipe/MachineRecipes.java`, `recipe/GainCheck.java`, `recipe/VanillaSmelting.java`.
- Modificar: `recipe/UtilRecipe.java`, `recipe/RecipesConfig.java`, `recipe/RecipeLoader.java`, `recipe/RecipeRegistry.java`, `recipe/UtilitiesRecipeSource.java`, `gui/RecipeViewerMenu.java`, `UtilitiesPlugin.java` (validación) y `lang/*.yml`.
- Pruebas: `recipe/MachineRecipesTest.java`, `recipe/GainCheckTest.java`, `recipe/VanillaSmeltingTest.java` y las que ya existen de las clases modificadas.

**Interfaces:**
- Produce:
  - `record UtilRecipe(String id, String station, int tier, int width, List<Part> inputs, Part output, long energy, int ticks)`. Se conserva el constructor de 7 argumentos, con `ticks = 0`. `ticks > 0` significa «de máquina», con `station` = id de la máquina e id `<máquina>/<receta>`.
  - `record RecipesConfig.Source(String file, ConfigurationSection yaml)` y `record RecipesConfig.Machine(int tier, int inputSlots, long capacity)`.
  - `record RecipesConfig(List<UtilRecipe> recipes, List<UtilRecipe> imported, List<Problem> problems)`.
  - Nueva sobrecarga `static RecipesConfig load(List<Source> sources, …los mismos parámetros que hoy…, Function<String, Optional<Machine>> machine, Map<String, List<UtilRecipe>> imports, List<UtilRecipe> fixed)`. La que existe delega en ella con un origen `recipes.yml`, ninguna máquina y listas vacías.
  - `record Problem(String file, String recipe, String reason)`, con constructor de 2 argumentos para `recipes.yml`.
  - `MachineRecipes(List<UtilRecipe> all)`:
    - `List<UtilRecipe> of(String machine)`: primero las que tienen más ingredientes; entre iguales, el orden de carga.
    - `Set<String> ingredients(String machine)` y `Optional<UtilRecipe> byId(String id)`.
  - `MachineRecipes RecipeLoader.machines()`: las propias más las importadas. `RecipeRegistry` lleva solo las propias.
  - `void RecipeLoader.add(Plugin owner, File file)` y `void RecipeLoader.remove(Plugin owner)`; `remove` no recarga nada.
  - `static boolean GainCheck.gains(List<UtilRecipe> accepted, UtilRecipe candidate)`.
  - `static List<UtilRecipe> VanillaSmelting.read(Iterator<Recipe> recipes)`: solo `FurnaceRecipe` de namespace `minecraft`, con `MaterialChoice` y resultado sin datos propios. Una receta por material de entrada, con id `smelt_<material>`.

**Formato de un archivo de expansión.** Tiene dos secciones opcionales; al menos una tiene que existir:

```yaml
recipes: {}                 # recetas de mesa, con el formato de recipes.yml
machines:
  <id de máquina>:
    ticks: 100              # por defecto de la máquina
    energy: 1000            # RE por operación, por defecto de la máquina
    import: smelting        # opcional: smelting o compression
    recipes:
      <id>: {ingredients: {CLAVE: n}, output: CLAVE, amount: n, ticks: n, energy: n}
```

Reglas de una receta de máquina, por orden y con su motivo:

| Motivo | Cuándo |
|---|---|
| `machine` | La máquina no está registrada (se anota una vez y se omite entera) o `import` no existe |
| `id` | No cumple `[a-z0-9_]+` o el id completo ya existe, también en otro archivo |
| `ingredients` | Como en las mesas, y además más claves que `inputSlots` |
| `output` | No es un id de Utilities ni un material vanilla válido. Si falta, es el id de la receta |
| `amount` | No es un entero de 1 a 64 |
| `ticks` | No es un entero de 5 a 72 000 |
| `energy` | No es un entero de 0 a `capacity`, o `energy / ticks` pasa de `capacity / 20` |
| `conflict` | Otra receta propia de esa máquina usa las mismas claves de ingrediente |
| `gain` | `GainCheck.gains` es cierto |

- Las recetas de mesa de una expansión usan los valores por defecto `energy.2` y `energy.3` del `recipes.yml` de la base.
- El permiso de una receta de máquina es `rpgutilities.recipe.<máquina>` y solo decide si se ve en los visores. La máquina trabaja sin jugador y no lo consulta.
- Las importadas toman `ticks` y `energy` de la máquina e id `<máquina>/<id original>`, con `/` cambiada por `_`. Si sus claves chocan con una propia, gana la propia sin aviso.
- `GainCheck` trata cada receta como aristas `ingrediente → salida` con razón `salida / cantidad del ingrediente`, como si los demás ingredientes fueran gratis. Gana si un ciclo tiene producto mayor que `1 + 1e-9`. Entran las recetas fijas, las de mesa, las de máquina y las importadas. No ve el crafteo vanilla; la cabecera de `machines.yml` lo avisa.
- `closesCycle` sigue valiendo solo para las recetas de mesa, y sus dependencias no incluyen las de máquina.
- Cada archivo conserva su última versión legible. Uno ilegible no cambia lo suyo, no toca los demás y queda como `Problem(archivo, archivo, "yaml")`.
- `RecipeRegistry.forTable` filtra además por `ticks == 0`.
- En RPGRoll-Recipes y en el visor, una receta de máquina enseña su coste y `recipe_viewer.time` («{seconds} s», con un decimal como mucho). No enseña `recipe_viewer.higher_tables`.
- Los textos `rpgu.validate.recipe.*` cambian el «recipes.yml» fijo por `{file}`. Se añaden los de `machine`, `ticks`, `conflict` y `gain`.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `tableRecipesKeepTheirBehaviour`: el `recipes.yml` del jar da las mismas 45 recetas, todas con `ticks == 0`, y `forTable(3)` sigue dando 45 con una receta de máquina T2 en el registro.
  - `badMachineRecipesAreSkippedWithAReason`: un caso por motivo y una buena al final. Incluye `ticks: 4`, `energy: capacity + 1`, 2 claves con `inputSlots = 1` y dos recetas con `IRON_INGOT` solo.
  - `sameIdInTwoFilesIsReportedWithItsFile`: el problema lleva el nombre del segundo archivo.
  - `gainingLoopIsSkipped`: con `IRON_INGOT:1 → dust_iron ×2` aceptada, `dust_iron:1 → IRON_INGOT ×1` sale con `gain`. Con ×1 en las dos, ninguna. El ciclo de tres recetas con producto 1,5 también se detecta. La compresión 9:1 y 1:9 no es ganancia.
  - `smeltingImportsOnlyPlainVanilla`: entran `minecraft:iron_ingot_from_smelting_raw_iron` y un resultado normal. No entran una de otro namespace, una con `ExactChoice` ni una `BlastingRecipe`.
  - `ownRecipeBeatsTheImportedOne` e `importsAreNotPublished`: `machines().of(id)` la contiene y `current().all()` no.
  - `moreIngredientsGoFirst`: con recetas `A` y `A + B`, `of` da antes `A + B`.
  - `brokenExpansionFileKeepsItsLastGoodVersion`: primera carga buena, después YAML roto y `reload()`. Siguen las recetas de los dos archivos. Si nunca se pudo leer, la base tiene sus 45.
  - `viewerShowsMachineTime`: 100 ticks da «5 s» y 50 da «2.5 s».
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*recipe*'`. Esperado: no compilan, porque faltan las clases.
- [ ] **Paso 3: implementar.** `UtilitiesPlugin.onResourcesReloaded` llama además a `recipeLoader.reload()` y `publishRecipes()`, porque las recetas de horno pueden haber cambiado.
- [ ] **Paso 4: ver que pasa todo.** `./gradlew :utilities:test`. Esperado: `BUILD SUCCESSFUL`, 469 pruebas o más.
- [ ] **Paso 5:** instantánea de árbol.

### Task 2: Mejoras

**Archivos:**
- Crear: `machine/Upgrades.java`.
- Modificar: `materials/MaterialItems.java`, `materials.yml`, `lang/*.yml` y `RecipeCoverageTest.java`.
- Pruebas: `machine/UpgradesTest.java` y `materials/MaterialsTest.java`.

**Interfaces:**
- Produce:
  - `Upgrades.SPEED = "upgrade_speed"`, `EFFICIENCY = "upgrade_efficiency"`, `PARALLEL = "upgrade_parallel"` y `Set<String> Upgrades.IDS`.
  - `record Upgrades(int speed, int efficiency, int parallel)`, con `static Upgrades of(Iterable<String> ids)`. Un id desconocido o null no cuenta.
  - `int duration(int ticks)`, `long perTick(long energy, int ticks)` (RE por tick de **una** operación) e `int operations()`.

Con `s` mejoras de velocidad y `e` de eficiencia, y redondeando siempre hacia arriba:
- `duration = max(5, ticks × Π(1 − 0,25 × 0,8^(i−1)))`, con i de 1 a `s`.
- `perTick = energy / ticks × Π(1 + 0,40 × 0,8^(i−1)) × Π(1 − 0,15 × 0,8^(j−1))`, con i de 1 a `s` y j de 1 a `e`. Es 0 si `energy` es 0.
- `operations = min(4, 1 + parallel)`.

El redondeo es `Math.ceil(x − 1e-6)`, porque `0,75 × 0,8` en `double` se pasa de 0,6 y daría un tick de más.

En `materials.yml`: `upgrade_speed: 2`, `upgrade_efficiency: 2` y `upgrade_parallel: 3`. `MaterialItems.create` les pone `setMaxStackSize(1)`, así cada ranura lleva una.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `speedTable`, con 2000 RE y 100 ticks: duración 100, 75, 60, 51 y 44 con 0 a 4 mejoras; por tick, 20, 28, 37, 47 y 56.
  - `speedNeverMakesAnOperationCheaper`: `duration × perTick` es 2000, 2100, 2220, 2397 y 2464.
  - `efficiencyTable`: 20, 17, 15, 14 y 13 RE por tick con 0 a 4.
  - `durationHasAFloor`: con `ticks = 5` y 4 de velocidad, 5.
  - `parallelIsCappedAtFour`: 0, 1, 3 y 4 mejoras dan 1, 2, 4 y 4.
  - `upgradesDoNotStack`: la meta de cada mejora pide pila de 1; la de `gear`, no.
  - `everythingHasARecipe` resta `Upgrades.IDS`, con el comentario de que su receta está en las expansiones.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*UpgradesTest' --tests '*MaterialsTest'`.
- [ ] **Paso 3: implementar.** Nombres en español: «Mejora de velocidad», «Mejora de eficiencia» y «Mejora de paralelo».
- [ ] **Paso 4: ver que pasan.** `ResourcePackTest` falla hasta la Tarea 7 por los tres modelos: es lo esperado y se anota en el registro.
- [ ] **Paso 5:** instantánea de árbol.

### Task 3: El proceso de una máquina

**Archivos:**
- Crear: `api/MachineSpec.java`, `machine/MachineJob.java`, `machine/MachineType.java`.
- Modificar: `api/DeviceType.java`, `device/Device.java`, `device/DeviceInventory.java`.
- Pruebas: `machine/MachineJobTest.java`, `machine/MachineTypeTest.java` y `device/DeviceInventoryTest.java`.

**Interfaces:**
- Consume: `UtilRecipe` y `MachineRecipes` (Tarea 1), `Upgrades` (Tarea 2), `RecipeItems.keyOf` y `outputs`.
- Produce:
  - `record MachineSpec(String id, int tier, int inputSlots, boolean oneSlotPerIngredient)`. Lanza `IllegalArgumentException` si `tier` no está en 1..3 o `inputSlots` en 1..6.
  - `default boolean DeviceType.accepts(DeviceView device, int slot, ItemStack item) { return accepts(slot, item); }`. `Device` pasa a usar este filtro.
  - `boolean DeviceInventory.insertAll(List<ItemStack> stacks, int from, int to, boolean simulate)`: todo o nada, sin filtro y solo en las ranuras `[from, to)`.
  - `record MachineJob(String recipe, int operations, int duration, long perTick, int progress)`. `perTick` es el de todas las operaciones juntas. `String encode()` y `static MachineJob decode(String)`, que da null si el texto no es válido.
  - `MachineType(MachineSpec spec, EnergyConfig energy, Supplier<MachineRecipes> recipes, Supplier<RecipeItems> items, Consumer<DeviceView> push)`.
    - `INPUT = 0`, `OUTPUT = 6`, `UPGRADE = 12`, `UPGRADES = 4`, `JOB = "job"`. `inventorySize()` es 18 y `tickInterval()` es 10.
    - `EnergySpec(capacity, transfer, 0, CONSUMER, 0)` del nivel. `essential()` es false.
    - `model(PROCESSING)` es `rpgroll_utilities:<id>_on`; los demás estados usan el base.
    - `MachineSpec spec()`.

**Filtro:**
- Ranuras `0..inputSlots−1`: la clave del ítem está en `ingredients(id)`. Con `oneSlotPerIngredient`, además ninguna otra ranura de entrada tiene esa clave.
- Ranuras 12–15: solo ids de `Upgrades.IDS`.
- Las demás: nada. La salida solo la llena la propia máquina con `insertAll`.

**Algoritmo de `tick(d, elapsed)`:**
1. Lee la operación. Si su receta ya no existe o las entradas no llegan para una vuelta, la borra sin gastar nada.
2. Mientras queden ticks:
   - Sin operación, recorre las ranuras de entrada en orden y toma la primera receta de `of(id)` que use esa clave, tenga todos sus ingredientes y quepa. `operations` es el máximo entre 1 y `Upgrades.operations()` que permiten las entradas **y** el hueco de salida. Si no hay ninguna, para con `NO_INPUT`, o con `OUTPUT_FULL` si alguna solo falló por el hueco.
   - Avanza `n = min(ticks que quedan, lo que falta, energía / perTick)` ticks y descuenta `n × perTick`. Con `perTick == 0`, la energía no limita. Si `n` es 0 y falta progreso, para con `NO_ENERGY`.
   - Al completarla, hace `min(job.operations, las que permiten ahora las entradas)`: quita los ingredientes, mete las salidas y borra la operación. Si una recarga cambió la salida y ya no cabe, la conserva completa, para con `OUTPUT_FULL` y lo reintenta.
3. Guarda la energía y la operación solo si cambiaron. El estado es `PROCESSING` si avanzó algún tick; si no, el motivo de la parada. Llama a `setState` solo si cambia.
4. Llama a `push`.

- [ ] **Paso 1: escribir las pruebas que fallan** (con `FakeStacks` y una máquina T2 de prueba: `RAW_IRON:1 → dust_iron ×2`, 2000 RE y 100 ticks).
  - `oneOperationTakesExactTimeAndEnergy`: 10 ticks de máquina de 10 gastan 2000 RE, quitan 1 y dan 2. Con 9 no ha salido nada y la entrada sigue ahí.
  - `bigElapsedDoesSeveralOperations`: `elapsed = 250` con 5 minerales y energía da 2 hechas, progreso 50 y 5000 RE gastados.
  - `stopsAndResumesWithoutEnergy`: con 1000 RE llega a la mitad en `NO_ENERGY`. Con 1000 más, termina, y el total es 2000.
  - `fullOutputConsumesNothing`: salida llena de otro ítem → `OUTPUT_FULL`, con entradas, energía y `job` sin cambios.
  - `parallelShrinksToFit`: 3 mejoras de paralelo y hueco para 4 polvos → 2 operaciones a 40 RE por tick.
  - `lateInputsDoNotRideAlong`: con 3 de paralelo, empieza con 1 mineral, se añaden 63 a progreso 90 y al terminar solo se gasta 1.
  - `upgradesApplyToTheNextJob`: se meten 4 de velocidad a progreso 50. Esa operación tarda 100 ticks y la siguiente, 44.
  - `removedInputsCancelTheJob` y `vanishedRecipeDropsTheJob`: no sale nada, las entradas que queden no cambian y `data["job"]` desaparece.
  - `resumesAfterReload`: `Device.fromRow(d.toRow(), …)` continúa desde el mismo progreso.
  - `corruptJobIsIgnored`: `decode` da null con `""`, `"x"`, números negativos, progreso mayor que la duración y más de 4 operaciones.
  - `slotsOnlyTakeWhatTheyShould`: un ítem renombrado no entra; una mejora no entra en la entrada ni un mineral en las mejoras; nada entra en 6–11, 16 ni 17.
  - `oneSlotPerIngredientLeavesRoomForTheRest`: con 3 ranuras, la segunda pila de `dust_iron` se rechaza y `dust_coal` entra.
  - `insertAllIsAllOrNothing` e `insertAllStaysInItsRange`.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*machine*' --tests '*DeviceInventoryTest'`.
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan**, junto con las de `device`, `energy` y `scheduler`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 4: Caras, empuje y guardado conjunto

**Archivos:**
- Crear: `machine/Faces.java`, `machine/ItemPusher.java`.
- Modificar: `device/BlockPos.java`, `energy/CableDisplays.java`, `device/DeviceService.java`, `scheduler/Flusher.java`.
- Pruebas: `machine/FacesTest.java`, `machine/ItemPusherTest.java`, `device/DeviceServiceTest.java` y `scheduler/FlusherTest.java`.

**Interfaces:**
- Consume: `MachineType` (Tarea 3) y `DeviceListener.canAccess`.
- Produce:
  - `List<BlockPos> BlockPos.neighbours()`, en orden N, S, E, W, UP, DOWN. `CableDisplays.neighbours` se borra y sus usos pasan a este. El de `EnergyGraph` es privado y no se toca.
  - `enum Faces.Mode { IN, OUT, OFF }`. `static Mode Faces.mode(DeviceView d, int face)`, `static void Faces.cycle(DeviceView d, int face)` (IN → OUT → OFF → IN) y `static int Faces.opposite(int face)`.
    - Se guarda en `data["faces"]` como seis letras, `I`, `O` o `X`. Si falta o no es válido, vale `IIIIII`.
  - `ItemPusher(ChunkIndex index, BiPredicate<Device, Device> mutual, BiConsumer<Device, Device> moved)`, con `void push(DeviceView d)`.
  - `void DeviceService.moved(Device a, Device b)`: los dos cambiaron en el mismo movimiento y se guardan juntos.

**Empuje.** Para cada cara en `OUT` y cada ranura de salida con algo, mete lo que quepa en el vecino con `insert` (con su filtro) y quita lo mismo con `extract`. El vecino vale si:
- está en el índice y no está `busy` ni en `PENDING`, porque una colocación que falla perdería los ítems;
- tiene inventario y los dos dueños pueden usar la otra pieza (`mutual`);
- si es una máquina, su cara opuesta está en `IN`.

Después marca los dos como sucios y llama a `moved` si se movió algo.

**Guardado conjunto.** Hoy `saveNow`, la descarga de un chunk y la rotura guardan un dispositivo sin los demás. Si A acaba de pasar ítems a B y solo se guarda B, una caída los deja en los dos. `DeviceService` guarda un conjunto `linked` con los implicados desde el último guardado:
- `saveNow` y `onChunkUnload` añaden a su lote las filas de todo `linked` que siga vivo, sucio y no `busy`, en la misma transacción, y vacían el conjunto. `saveNow` también lo hace si el dispositivo está en `linked` aunque no esté sucio.
- `breakDevice` guarda `linked` **antes** de poner `busy` y de abrir su transacción, siempre que el dispositivo esté en él. Las dos van al mismo hilo, en orden.
- El volcado periódico ya lo guarda todo en un lote. Después vacía el conjunto.
- Si un lote falla, sus dispositivos vivos vuelven a `linked`.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `facesDefaultToInput`, `cycleGoesInOutOff` y `corruptFacesAreAllInput`.
  - `pushesIntoTheMachineNextDoor`: trituradora con `OUT` al este y horno al este → los 2 polvos pasan al horno y `moved` recibe a los dos.
  - `respectsTheOtherFace`: con la cara oeste del horno en `OUT` u `OFF`, no se mueve nada.
  - `movesOnlyWhatFits`: caben 3 de 10 → quedan 7, y la suma no cambia.
  - `strangersNeedMutualAccess`: dueños distintos con una sola dirección permitida → nada.
  - `neverPushesIntoPendingOrBusy`.
  - `filterOfAnyDeviceApplies`: `COAL` entra en un generador de carbón; `dust_iron`, no.
  - `closingOneMenuSavesBothMachines`: tras `moved(a, b)`, `saveNow(b)` produce un solo lote con las dos filas.
  - `unloadingOneChunkSavesThePartner`: con `a` y `b` en chunks distintos, descargar el de `b` guarda las dos y deja `a` limpia y viva.
  - `breakingSavesThePartnerFirst`: el lote con `a` y `b` llega a la base antes que la transacción de rotura de `a`.
  - `flushClearsTheLinks` y `failedBatchLinksThemAgain`.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*FacesTest' --tests '*ItemPusherTest' --tests '*DeviceServiceTest' --tests '*FlusherTest'`.
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan**, junto con las de `energy`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 5: API pública y menús

**Archivos:**
- Crear: `api/ExpansionTexts.java`, `gui/MachineMenu.java`, `gui/FacesMenu.java`, `gui/SlotClicks.java`.
- Modificar: `api/UtilitiesApi.java`, `gui/DeviceMenu.java`, `UtilitiesPlugin.java` y `lang/*.yml`.
- Pruebas: `gui/MachineMenuTest.java`, `gui/FacesMenuTest.java`, `gui/MenuIdsTest.java`, `lang/LangKeysTest.java` y `UtilitiesPluginTest.java`.

**Interfaces:**
- Consume: todo lo anterior.
- Produce, en `UtilitiesApi`:
  - `void registerMachine(Plugin owner, MachineSpec spec)`: crea el `MachineType` y lo registra como cualquier dispositivo.
  - `void registerRecipes(Plugin owner, File file)`: se leen al terminar de cargar el servidor. Si ya cargó, se recarga todo en la vuelta siguiente del hilo principal, una sola vez aunque lleguen varias.
  - `void registerTexts(Plugin owner, ExpansionTexts texts)`: llama a `texts.reload(idioma actual)` al momento y en cada `/rpgu reload`.
  - `interface ExpansionTexts { String raw(String key, Object... placeholderPairs); void reload(String locale); }`. `raw` devuelve la propia clave si no la tiene, como `LangManager`.
- En el `LangManager` del plugin, `raw` pregunta a las expansiones cuando la base devuelve la clave. Así salen sus nombres en ítems, menús, visor y `/rpgu`.
- `SlotClicks`: los clics sobre una ranura del dispositivo que hoy están en `DeviceMenu.deviceSlot` y `handlePlayerInventoryClick`, sin cambiar su comportamiento. Los usan los dos menús.
- Al desactivarse una expansión se quitan también sus textos y sus archivos de recetas.

**`MachineMenu`** (54 casillas, implementa `DeviceGui`, fondo `machine_<id>`):

| Casillas | Contenido |
|---|---|
| 10, 11, 12, 19, 20, 21 | Entrada; solo las `inputSlots` primeras. Las demás son relleno |
| 22 | Progreso: porcentaje, operaciones a la vez y RE por tick; sin operación, el motivo de la parada |
| 14, 15, 16, 23, 24, 25 | Salida: solo se retira |
| 37, 38, 39, 40 | Mejoras |
| 45, 47, 49, 51, 53 | Estado, dueño, información con la energía, caras y acceso |

- Usa `DeviceMenu.invalid` en cada clic, como los demás menús.
- `refreshEnergy()` repinta también las ranuras, el progreso y el estado.
- El botón de acceso sale solo para quien puede cambiarlo. El de caras, para cualquiera que pueda usar la máquina.

**`FacesMenu`** (27 casillas, id `faces`): las seis caras en 10, 11, 12, 14, 15 y 16, y volver en 22. El icono es el del dispositivo vecino o, si no hay, un cristal (verde en entrada, naranja en salida, gris en cerrada). Nombre: la cara y su modo. Descripción: el vecino y «Clic para cambiar». Valida igual que `MachineMenu` y vuelve a él.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `eachSlotMapsToItsDeviceSlot`: un ítem distinto en cada ranura 0–15 sale en la casilla de la tabla.
  - `outputSlotsOnlyGiveItems`: clic con un ítem en el cursor sobre la salida → no cambia nada.
  - `shiftClickFromPlayerGoesToInputsOrUpgrades`.
  - `clickAfterBreakOrFarAwayMovesNothing` y `lostAccessClosesTheMenu`, en los dos menús.
  - `refreshRepaintsProgress`: con progreso 50 de 100, la casilla 22 dice 50 %.
  - `facesButtonCyclesOnlyThatFace`.
  - `expansionNamesAreResolved`: con una expansión que traduce `device.crusher.name`, `UtilitiesItems.typeName` da su nombre. Sin ella, `crusher`.
  - `disablingAnExpansionDropsTextsAndRecipes`.
  - `recipesRegisteredLateAreLoadedOnce`: dos `registerRecipes` tras la carga del servidor dan una sola recarga.
  - `machineTextsExistInAllLocales`, con los marcadores de las claves `menu.machine.*`, `menu.faces.*`, `face.*` y `face_mode.*`.
  - Las de `DeviceMenu` siguen pasando sin cambios.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*gui*' --tests '*LangKeysTest' --tests '*UtilitiesPluginTest'`.
- [ ] **Paso 3: implementar.** En `UtilitiesPlugin`, el menú se elige por tipo: `TableType`, `MachineType` y, si no, `DeviceMenu`.
- [ ] **Paso 4: ver que pasan.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 6: RPGRoll-Utilities-Machines

**Archivos:**
- Crear: todo `utilities-machines/` menos el arte.
- Modificar: `settings.gradle.kts` (`"utilities-machines"` tras `"utilities"`) y `licensing.properties` (`utilities-machines=0`).
- Pruebas: `utilities-machines/src/test/java/…/{MachinesYmlTest,PluginYmlTest,LangKeysTest}.java`.

**Interfaces:**
- Consume: `UtilitiesApi`, `MachineSpec` y `ExpansionTexts` (Tareas 3 y 5).
- Produce: `static List<MachineSpec> MachineCatalog.all()`.

| Id | Nombre | Nivel | `inputSlots` | Una ranura por ingrediente |
|---|---|---|---|---|
| `furnace_electric` | Horno eléctrico | 1 | 3 | No |
| `crusher` | Trituradora | 2 | 3 | No |
| `alloy_smelter` | Fundidora de aleaciones | 2 | 3 | Sí |
| `compactor` | Compactadora | 2 | 3 | No |
| `press_industrial` | Prensa industrial | 2 | 3 | No |

- `build.gradle.kts`: `rpgroll.addon-conventions`, versión `0.1.0`, nombre de archivo `RPGRoll-Utilities-Machines`, `compileOnly(project(":utilities"))` y `testImplementation(project(":utilities"))`.
- `plugin.yml`: `depend: [RPGRoll-Lib, RPGRoll-Utilities]`, `softdepend: [SackResourcePack, RPGRoll-Utilities-Transport]` y `api-version: "26.1.1"`. Sin comandos ni permisos propios.
- `MachinesPlugin.onEnable`: licencia, textos, `UtilitiesApi` del `ServicesManager`, pack embebido, textos, máquinas y `machines.yml`, en ese orden. Sin la API (la base se apagó), un mensaje en el log y se desactiva.

`machines.yml` (la cabecera explica el formato, `/rpgu reload` y que el control de ganancia no ve el crafteo vanilla):

```yaml
recipes:
  furnace_electric: {tier: 1, ingredients: {casing_basic: 1, FURNACE: 1, coil: 2, circuit_basic: 1}}
  crusher: {tier: 2, ingredients: {casing_industrial: 1, motor: 1, gear: 4, FLINT: 4, circuit_basic: 1}}
  alloy_smelter: {tier: 2, ingredients: {casing_industrial: 1, BLAST_FURNACE: 1, coil: 4, circuit_advanced: 1}}
  compactor: {tier: 2, ingredients: {casing_industrial: 1, piston_industrial: 2, gear: 2, circuit_basic: 1}}
  press_industrial: {tier: 2, ingredients: {casing_industrial: 1, piston_industrial: 1, motor: 1, IRON_BLOCK: 1, circuit_basic: 1}}
  upgrade_speed: {tier: 2, ingredients: {plate_industrial: 1, gear: 2, circuit_advanced: 1, REDSTONE_BLOCK: 1}}
  upgrade_efficiency: {tier: 2, ingredients: {plate_industrial: 1, alloy_conductive: 2, circuit_advanced: 1, LAPIS_LAZULI: 4}}
  upgrade_parallel: {tier: 3, ingredients: {plate_industrial: 2, motor: 1, processor: 1}}

machines:
  furnace_electric:
    ticks: 100
    energy: 1000
    import: smelting
    recipes:
      dust_iron: {ingredients: {dust_iron: 1}, output: IRON_INGOT}
      dust_gold: {ingredients: {dust_gold: 1}, output: GOLD_INGOT}
      dust_copper: {ingredients: {dust_copper: 1}, output: COPPER_INGOT}

  crusher:
    ticks: 100
    energy: 2000
    recipes:
      raw_iron: {ingredients: {RAW_IRON: 1}, output: dust_iron, amount: 2}
      raw_gold: {ingredients: {RAW_GOLD: 1}, output: dust_gold, amount: 2}
      raw_copper: {ingredients: {RAW_COPPER: 1}, output: dust_copper, amount: 2}
      iron_ore: {ingredients: {IRON_ORE: 1}, output: dust_iron, amount: 2}
      deepslate_iron_ore: {ingredients: {DEEPSLATE_IRON_ORE: 1}, output: dust_iron, amount: 2}
      gold_ore: {ingredients: {GOLD_ORE: 1}, output: dust_gold, amount: 2}
      deepslate_gold_ore: {ingredients: {DEEPSLATE_GOLD_ORE: 1}, output: dust_gold, amount: 2}
      copper_ore: {ingredients: {COPPER_ORE: 1}, output: dust_copper, amount: 6}
      deepslate_copper_ore: {ingredients: {DEEPSLATE_COPPER_ORE: 1}, output: dust_copper, amount: 6}
      coal_ore: {ingredients: {COAL_ORE: 1}, output: COAL, amount: 3}
      deepslate_coal_ore: {ingredients: {DEEPSLATE_COAL_ORE: 1}, output: COAL, amount: 3}
      diamond_ore: {ingredients: {DIAMOND_ORE: 1}, output: DIAMOND, amount: 2}
      deepslate_diamond_ore: {ingredients: {DEEPSLATE_DIAMOND_ORE: 1}, output: DIAMOND, amount: 2}
      emerald_ore: {ingredients: {EMERALD_ORE: 1}, output: EMERALD, amount: 2}
      deepslate_emerald_ore: {ingredients: {DEEPSLATE_EMERALD_ORE: 1}, output: EMERALD, amount: 2}
      lapis_ore: {ingredients: {LAPIS_ORE: 1}, output: LAPIS_LAZULI, amount: 12}
      deepslate_lapis_ore: {ingredients: {DEEPSLATE_LAPIS_ORE: 1}, output: LAPIS_LAZULI, amount: 12}
      redstone_ore: {ingredients: {REDSTONE_ORE: 1}, output: REDSTONE, amount: 8}
      deepslate_redstone_ore: {ingredients: {DEEPSLATE_REDSTONE_ORE: 1}, output: REDSTONE, amount: 8}
      nether_quartz_ore: {ingredients: {NETHER_QUARTZ_ORE: 1}, output: QUARTZ, amount: 3}
      iron_ingot: {ingredients: {IRON_INGOT: 1}, output: dust_iron}
      gold_ingot: {ingredients: {GOLD_INGOT: 1}, output: dust_gold}
      copper_ingot: {ingredients: {COPPER_INGOT: 1}, output: dust_copper}
      coal: {ingredients: {COAL: 1}, output: dust_coal}
      diamond: {ingredients: {DIAMOND: 1}, output: dust_diamond}
      obsidian: {ingredients: {OBSIDIAN: 1}, output: dust_obsidian, amount: 2}
      stone: {ingredients: {STONE: 1}, output: COBBLESTONE}
      cobblestone: {ingredients: {COBBLESTONE: 1}, output: GRAVEL}
      gravel: {ingredients: {GRAVEL: 1}, output: SAND}
      deepslate: {ingredients: {DEEPSLATE: 1}, output: COBBLED_DEEPSLATE}
      bone: {ingredients: {BONE: 1}, output: BONE_MEAL, amount: 5}
      blaze_rod: {ingredients: {BLAZE_ROD: 1}, output: BLAZE_POWDER, amount: 4}

  alloy_smelter:
    ticks: 200
    energy: 4000
    recipes:
      ingot_steel: {ingredients: {dust_iron: 2, dust_coal: 2}, amount: 2}
      ingot_bronze: {ingredients: {dust_copper: 3, dust_iron: 1}, amount: 4}
      alloy_conductive: {ingredients: {dust_gold: 1, dust_copper: 2, REDSTONE: 2}, amount: 2}
      alloy_reinforced: {ingredients: {ingot_steel: 2, dust_obsidian: 2, dust_diamond: 1}, amount: 2}

  compactor:
    ticks: 40
    energy: 400
    import: compression
    recipes:
      iron_nugget: {ingredients: {IRON_NUGGET: 9}, output: IRON_INGOT}
      gold_nugget: {ingredients: {GOLD_NUGGET: 9}, output: GOLD_INGOT}
      copper_nugget: {ingredients: {COPPER_NUGGET: 9}, output: COPPER_INGOT}
      iron_ingot: {ingredients: {IRON_INGOT: 9}, output: IRON_BLOCK}
      gold_ingot: {ingredients: {GOLD_INGOT: 9}, output: GOLD_BLOCK}
      copper_ingot: {ingredients: {COPPER_INGOT: 9}, output: COPPER_BLOCK}
      raw_iron: {ingredients: {RAW_IRON: 9}, output: RAW_IRON_BLOCK}
      raw_gold: {ingredients: {RAW_GOLD: 9}, output: RAW_GOLD_BLOCK}
      raw_copper: {ingredients: {RAW_COPPER: 9}, output: RAW_COPPER_BLOCK}
      coal: {ingredients: {COAL: 9}, output: COAL_BLOCK}
      redstone: {ingredients: {REDSTONE: 9}, output: REDSTONE_BLOCK}
      lapis_lazuli: {ingredients: {LAPIS_LAZULI: 9}, output: LAPIS_BLOCK}
      diamond: {ingredients: {DIAMOND: 9}, output: DIAMOND_BLOCK}
      emerald: {ingredients: {EMERALD: 9}, output: EMERALD_BLOCK}

  press_industrial:
    ticks: 80
    energy: 1600
    recipes:
      plate_metal: {ingredients: {IRON_INGOT: 1}}
      gear: {ingredients: {plate_metal: 1}}
      wire: {ingredients: {COPPER_INGOT: 1}, amount: 3}
      screw: {ingredients: {rod: 1}, amount: 6}
      plate_industrial: {ingredients: {ingot_steel: 1}}
```

- `compression` importa las 30 recetas de comprimir (no las de descomprimir) de `CompressionRecipes.recipes()`.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `bundledFileIsValid`: cargado junto al `recipes.yml` de la base con los ids y las máquinas reales, `problems()` está vacío. Hay 8 recetas de mesa, y 3, 32, 4, 14 y 5 en las máquinas, en el orden de la tabla.
  - `everyMachineAndUpgradeHasARecipe`: salidas de mesa = ids del catálogo más `Upgrades.IDS`.
  - `noLoopThroughVanillaStorageBlocks`: añadiendo a mano las recetas vanilla bloque ↔ 9 lingotes o gemas y lingote ↔ 9 pepitas, `GainCheck` sigue sin encontrar ganancia.
  - `oreIsNeverWorthMoreThanTwoDusts`: la ruta `RAW_IRON` → trituradora → horno da 2 lingotes. Igual con oro y cobre.
  - `machinesNeedOnlyTheBase`: con las mesas y los materiales de la base se fabrican las cinco máquinas y las tres mejoras, sin ciclos.
  - `pluginYmlDependsOnTheBase` y `namesExistInAllLocales`.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities-machines:test`.
- [ ] **Paso 3: implementar.** `license.yml` es el de la base con el nombre cambiado.
- [ ] **Paso 4: ver que pasan** las de los dos módulos.
- [ ] **Paso 5:** instantánea de árbol.

### Task 7: Arte

**Archivos:**
- Crear: `utilities-machines/art/maquinas.py` y `utilities/art/fase4/mejoras.py` (con `fase3/mesas.py` como modelo), más sus salidas en los dos `resourcepack/`.
- Modificar: `utilities/art/fase3/fondos.py` (fondo `faces` en la base; `machine_<id>` en el pack de Machines).
- Pruebas: `ResourcePackTest` de la base y uno nuevo en Machines.
- Vistas previas: `E:\Dev\RPGRoll\docs\utilities\arte\fase4\`, sin commit.

**Estilo:** el steampunk aprobado en las fases 2 y 3, con los cuatro lados iguales. Cada máquina se reconoce por su silueta:
- **Horno eléctrico:** cobre y ladrillo, con resistencias. Encendido, al rojo.
- **Trituradora:** tolva arriba y dos rodillos dentados. Encendida, los rodillos giran (textura animada).
- **Fundidora:** crisol con tres bocas. Encendida, el metal brilla.
- **Compactadora:** pistones por los lados y bloque en el centro. Encendida, los pistones bajan.
- **Prensa:** columna con plancha y volante. Encendida, la plancha baja.
- **Mejoras:** tres placas iguales con símbolo y color distintos (flecha, hoja y tres barras).

Cada máquina tiene `<id>` y `<id>_on`, y tapa toda la rejilla `WAXED_COPPER_GRATE`. Los fondos `machine_<id>` son de la familia «forja», con una banda de un color por máquina y la misma distribución que la tabla de la Tarea 5. El pack de Machines lleva su propio `pack.yml` (`id: rpgroll-utilities-machines`, `namespace: rpgroll_utilities`, `priority: 26`) y no repite ningún archivo de la base.

- [ ] **Paso 1:** escribir las pruebas del pack de Machines: modelo base y `_on` de cada máquina, fondo de cada máquina, texturas que existen, `.mcmeta` en las animadas y **ningún archivo en la misma ruta que el pack de la base**. Ver que fallan.
- [ ] **Paso 2:** generar los modelos, las texturas y los fondos.
- [ ] **Paso 3:** ver que pasan las pruebas de los dos módulos y mirar los PNG: sin caras sin textura y con siluetas distintas.
- [ ] **Paso 4:** enviar las vistas a Sack con `SendUserFile`. **No se compila ningún jar hasta que apruebe el arte.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 8: Pruebas completas, banco y documentos

**Archivos:** en `docs/utilities/`, `FEATURES.md`, `BALANCE.md`, `SECURITY.md`, `ARCHITECTURE.md`, `COMPATIBILITY.md`, `QA.md`, `PROJECT_PLAN.md`, `DEVELOPMENT_STATUS.md`, `CHANGELOG.md` y `perf/fase4.md`. En el diseño, §7 y §9.6.

- [ ] **Paso 1:** correr `./gradlew :utilities:test :utilities-machines:test`. Esperado: 0 fallos.
- [ ] **Paso 2: pedir permiso a Sack** para compilar los dos jars de desarrollo (`-Prpgroll.dev=true`), ponerlos en `utilities-qa-f3` y reiniciarlo. Leer antes `E:\Dev\scratchpad\utilities-qa-20261126\CONTINUAR.md` y guardar los jars, la configuración y la base anteriores. El `materials.yml` del banco no tiene las mejoras: hay que añadirlas.
- [ ] **Paso 3: banco, proceso.** El mundo del banco ya está en 26.3, donde los bots no entran: los pasos con bots van en un mundo nuevo de 26.1.2, y en 26.3 se repite por RCON lo que se pueda.
  - Fabricar las cinco máquinas y las tres mejoras desde las mesas.
  - Contar ítems y RE de una operación de cada máquina, con y sin mejoras, contra la tabla de la Tarea 2.
  - Salida llena, sin energía, máquina rota a media operación y recolocada, y dos jugadores en el mismo menú.
  - Pila renombrada, batería y dispositivo en la entrada: se rechazan.
- [ ] **Paso 4: banco, cadena.** Trituradora → horno pegados, con 64 minerales de hierro: 128 lingotes exactos. Después, las máquinas a ambos lados de un borde de chunk y con dueños distintos.
- [ ] **Paso 5: banco, caídas.** Con la cadena en marcha y otra ida y vuelta de ítems, `docker kill` diez veces en momentos distintos, dos de ellas justo después de cerrar un menú. Tras cada arranque, la suma «mineral × 2 + polvo + lingotes» no supera la inicial ni baja de ella. El volcado normal puede devolver producción reciente a mineral; eso no cambia la suma.
- [ ] **Paso 6: banco, configuración.** `machines.yml` roto y `/rpgu reload`; una receta con ganancia; `/minecraft:reload`; arrancar sin Machines con sus máquinas colocadas y volver a ponerlo (siguen con su contenido). Con RPGRoll-Recipes, 172 recetas en la fuente `RPGRoll-Utilities`.
- [ ] **Paso 7: rendimiento.** 100 máquinas procesando a la vez, con la mitad empujando a otra, y la carga de referencia de 1200 dispositivos. Se anota media, p95 y máximo por tick, el hardware y qué más corría en el PC. Objetivo: las 100 máquinas añaden menos de 1 ms de media. Subir `limits.per-player` y `per-chunk` solo en el banco.
- [ ] **Paso 8: cliente** (con permiso de Sack para usar su cliente): las cinco máquinas apagadas y encendidas, las mejoras, los cinco fondos y el de caras, el progreso, y una cadena montada a mano. Comprobar que se ven los modelos de los dos packs, que comparten namespace: SackResourcePack fusiona por ruta de archivo, y `/srp conflicts` no debe citar ninguno de los dos.
- [ ] **Paso 9:** limpiar el banco y actualizar los documentos con los resultados reales, también lo que no se probó. Además:
  - `PROJECT_PLAN.md` y el diseño recogen las partes 4A–4E y la decisión de venta del 2026-12-02.
  - `BALANCE.md` dice que las mejoras se multiplican y qué hace cada número.
  - `DEVELOPMENT_STATUS.md` deja de decir «Sin push» en la fase 3: se subió el 2026-12-02.
- [ ] **Paso 10:** revisión final de toda la rama y, después, preguntar a Sack cómo integrarla.

## Criterios de aceptación

| Criterio de PROJECT_PLAN | Cómo se comprueba |
|---|---|
| 100 máquinas procesando a la vez con MSPT medido | Tarea 8, paso 7 |
| Una mejora de velocidad sube el consumo según la tabla | `speedTable` y `speedNeverMakesAnOperationCheaper` (Tarea 2) y el banco (Tarea 8, paso 3) |
| No hay multiplicadores ilimitados | `parallelIsCappedAtFour`, `durationHasAFloor` (Tarea 2), `gainingLoopIsSkipped` (Tarea 1) y `oreIsNeverWorthMoreThanTwoDusts` (Tarea 6) |
| Mejoras y caras configurables | Tareas 2, 4 y 5 |

## Fuera de esta parte

- La lavadora, los fluidos y las salidas con probabilidad (4B), y las otras 35 máquinas (4B–4E).
- Las tuberías (fase 5), los cofres y las tolvas.
- La mejora de capacidad y las otras nueve, los niveles de mejora y la simulación sin chunk cargado.
- La experiencia de fundir, las recetas de horno de otros plugins y los minerales de RPGRoll-Items (`ore_integration`).
- El jar de venta, la tienda, el precio y el despliegue en main.
