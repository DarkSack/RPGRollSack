# RPGRoll Utilities · Fase 4B-2 (fluidos) — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** fluidos virtuales en mB, guardados con la misma garantía que los ítems. Añade tanque y bomba en la base, salidas con probabilidad, las ocho máquinas de fluidos, el generador de combustión y la lava líquida en el generador de lava.

**Arquitectura:**
- Un dispositivo puede tener **depósitos** (`FluidTanks`), igual que tiene inventario (`DeviceInventory`).
- Los depósitos se guardan en una tabla nueva, `u_device_fluid`, en la misma fila y la misma transacción que el inventario. Así el paso de líquido entre dos dispositivos usa el mismo mecanismo `moved` de la 4A.
- Cada depósito tiene un índice fijo. Una máquina tiene los 0 y 1 de entrada y los 2 y 3 de salida. Un depósito con capacidad 0 está **escondido**: no se ve ni se usa, pero su contenido sigue en la base, como las ranuras escondidas de la 4B-1.
- Las recetas de máquina ganan `fluid_inputs`, `fluid_outputs`, `catalyst` y `extra`.
- `GainCheck` cuenta cada fluido como un recurso más (`fluid:<id>`, en mB) y las salidas extra por su máximo.
- Las recetas sin ingredientes de ítem («libres») se eligen con el reloj del menú.
- El tanque y la bomba son tipos de bloque nuevos (`tank`, `pump`) en la carpeta `blocks/` de la **base**.
- Las caras de la 4A mueven ítems y fluidos a la vez.

**Tecnologías:** Paper API 26.1.1, Java 25, JUnit 5 + Mockito. Arte con la skill minecraft-models y `utilities/art/fase3/fondos.py`.

**Spec:** `docs/superpowers/specs/2026-12-03-utilities-fase4b-fluidos-design.md`, todo salvo lo que ya hizo la 4B-1 (§5.1 sin `fluids`, ya en main en 76fcd07e). Lo que no dice, como en los planes de la 4A (`2026-12-02-utilities-fase4a-maquinas.md`) y de la 4B-1 (`2026-12-03-utilities-fase4b1-bloques-yaml.md`).

**Decisiones mías para este plan (Sack puede cambiarlas al revisarlo):**
1. **Índices fijos de los depósitos.**
   - Máquina: 0–1 de entrada y 2–3 de salida.
   - Tanque, bomba y generadores: un solo depósito, el 0.
   - Bajar o quitar un depósito en el YAML lo deja con capacidad 0: escondido, sin perder nada.
   - Si la capacidad baja por debajo de lo que hay dentro, no se pierde nada. El depósito solo deja de admitir líquido hasta bajar de su capacidad.
2. **`recover` no da los fluidos escondidos.** No son ítems. Vuelven si el depósito vuelve. El arranque los cuenta en el aviso de contenido escondido.
3. **Selector de recetas libres.** Una receta sin ingredientes de ítem (solo fluidos o `catalyst`) es «libre».
   - Primero se prueban las recetas con ítems, como en la 4A.
   - Si ninguna empieza, se usa la libre elegida en `data["pick"]`. Sin elección, la primera libre que se pueda hacer.
   - En el menú, clic en el reloj recorre «Automática» y cada receta libre.
   - Las recetas libres no se comparan entre sí con `conflict`.
4. **La bomba solo trabaja con su dueño conectado.** Las protecciones (`Protection.canBreak`) necesitan un `Player`, como la cantera de RPGRoll-Machines. Sin dueño, su estado es `LOCKED`.
5. **Recorrido de la bomba.**
   - La lista de posiciones de su zona está ordenada por distancia y se calcula una vez por tamaño de zona.
   - Cada tick de la bomba (cada 10) lee como mucho 512 posiciones y sigue donde lo dejó, en memoria.
   - Al tomar una fuente vuelve a empezar desde la más cercana.
   - Tras una vuelta entera sin fuentes, espera 200 ticks.
   - Lleno o sin energía, solo comprueba eso, que es barato.
6. **Iconos de fluido con un solo modelo teñido.** `rpgroll_utilities:fluid` con tinte `minecraft:dye`, y el color del fluido como `dyed_color`. Así un fluido nuevo de `fluids.yml` tiene icono sin arte. El depósito vacío usa `rpgroll_utilities:fluid_empty`.
7. **Ranuras de cubo de las máquinas.** Son las ranuras 16 (cubo de entrada) y 17 (cubo de salida) del inventario de 18, que ya existe: no cambia el tamaño. El tanque, la bomba y el generador de combustión tienen un inventario de 9 con el cubo de entrada en la ranura 0 y el de salida en la 1.
8. **Caudal por empuje** en `energy.yml`, `tiers.<n>.fluid-transfer`: T1 250, T2 1 000, T3 4 000 mB. Cada empuje mueve como mucho eso por cara.
9. **`max-yield-per-raw` en `recipes.yml`** de la base, 4 por defecto. Una receta de máquina con un mineral bruto como ingrediente se omite con el motivo `yield` si su salida máxima (con todas las `extra` del mismo ítem) supera 4 por unidad. Un mineral bruto es un material vanilla que empieza por `RAW_` o acaba en `_ORE`.
10. **Números** (dentro de §5.5 y de BALANCE). Están en las Tareas 8 y 10. El combustible rinde 50 000 RE por carbón y la cadena gasta 8 000 RE: neto 42 000, frente a los 32 000 del generador de carbón.

## Restricciones globales

- Siguen vigentes las de las fases 1–4B-1:
  - paquete `com.sack.rpgroll.utilities`; namespace `rpgroll_utilities`;
  - `SafeMath` y `long` para la energía **y los mB**;
  - nada de SQL en el hilo principal, y nada de mundo ni inventarios fuera de él;
  - ninguna tarea por dispositivo ni por menú;
  - textos en `lang/es.yml`, `en.yml` y `pt_BR.yml`, sin texto fijo en el código (los nombres de fluidos y bloques van en su YAML);
  - no tocar `common/`, `recipes/` ni `machines/`;
  - en `…utilities.api` solo se añade: los records ganan constructores, no pierden los que tienen.
- `utilities-machines` importa solo `…utilities.api`, la Lib y su licencia (`PluginYmlTest.onlyTheApiOfTheBaseIsUsed`).
- Las migraciones solo van hacia delante: `u_device_fluid` es la v2 de `core`.
- **Antes de cualquier `gradlew build`, `jar` o `shadowJar`, preguntar a Sack.** `./gradlew :utilities:test :utilities-machines:test` sí se puede correr.
- **Worktree:** uno nuevo, `E:\Dev\scratchpad\rpgroll-utilities-f4b2`, desde el `main` del momento (hoy `a2b73d7f`).
  - Sin commits salvo que Sack los autorice: cada tarea acaba con una instantánea de árbol.
  - No se tocan los worktrees f2, f3, f4 ni f4b.
- **Banco:** uno nuevo, `utilities-qa-f4b2`.
  - Lleva copias de `utilities-qa-world-f4-2612` y `utilities-qa-db-f4-2612` (26.1.2) y puertos 25675–25678.
  - Los bancos f4 y f4b se quedan como están.
  - El cliente de Sack, solo con su permiso.
- Antes de cerrar, `DEVELOPMENT_STATUS.md` deja de decir «sin push» en la 4B-1: ya está en GitHub.

## Foco de revisión

1. **Una caída a mitad de un paso de fluido.**
   - **Qué se espera:** si el lote de `moved(a, b)` falla, ni `a` pierde ni `b` gana. El reintento fila por fila de `saveBatch` no puede guardar una sin la otra para un par enlazado.
   - **Qué hay hoy:** con ítems esto ya pasa así en la 4A, y en la 4A se aceptó.
   - **Qué se exige aquí:** `save()` conserva los fluidos pendientes de una fila anterior igual que conserva el inventario.
   - **Pruebas (Tarea 2):** `pendingFluidsSurviveANewerRowWithoutThem` y `failedSaveMarksFluidsChangedAgain`.
2. **La bomba en zona protegida o con el dueño fuera.** No quita ninguna fuente donde el dueño no puede romper. Sin dueño conectado no quita nada y queda `LOCKED`. Una fuente en un chunk sin cargar no se toca. (Tarea 7: `pumpSkipsProtectedSource`, `pumpWaitsForItsOwner` y `pumpSkipsUnloadedChunks`.)
3. **Reducir o quitar un depósito con líquido dentro.** El líquido no se pierde al romper, colocar ni reiniciar. No se procesa ni se empuja. Vuelve si el depósito vuelve. Si la capacidad baja por debajo de lo que hay, solo deja de admitir. (Tarea 2: `hiddenTankSurvivesSaveAndLoad`; Tarea 4: `hiddenTankIsNotUsed`; Tarea 5: `hiddenTankIsNotPushed`.)
4. **Una salida extra o un fluido de salida que no caben.** La operación no empieza si no cabe el máximo posible: todas las `extra` con suerte y todos los fluidos de salida. Al acabar nunca se pierde una salida ni se gastan entradas sin dar nada. (Tarea 4: `extrasMustFitAtTheirMaximum` y `fluidOutputMustFit`.)
5. **Un fluido desconocido.**
   - El caso: un fluido borrado de `fluids.yml` con líquido de ese tipo ya en un depósito.
   - Se conserva, se ve como «?» y no se procesa, empuja ni vacía en cubos.
   - Una receta que lo pide se omite con `fluid`.
   - Pruebas: Tarea 2 `unknownFluidInTankIsKept`, Tarea 3 `recipeWithUnknownFluidIsSkipped`, Tarea 4 `unknownFluidIsNotBottled` y Tarea 5 `unknownFluidStays`.

## Mapa de archivos

```
utilities/src/main/java/com/sack/rpgroll/utilities/
  api/FluidRole.java          INPUT, OUTPUT, BUFFER
  api/TankSpec.java           record(FluidRole role, long capacity)
  api/FluidHandler.java       acceso a los depósitos de un dispositivo
  fluid/FluidDef.java         un fluido de fluids.yml (record)
  fluid/FluidsConfig.java     fluids.yml -> fluidos y problemas (puro)
  fluid/FluidTanks.java       depósitos de un dispositivo: llenar, vaciar, cambios, instantánea
  fluid/Buckets.java          cubos <-> depósitos (ranuras de cubo y clic con cubo)
  fluid/FluidPusher.java      empuje de fluidos por las caras (junto a ItemPusher)
  fluid/TankType.java, fluid/PumpType.java, fluid/PumpScan.java
  energy/generator/CombustionGenerator.java
  gui/FluidIcons.java, gui/FluidDeviceMenu.java
  (se modifican) api/{DeviceType,DeviceView,MachineSpec,UtilitiesApi}, device/{Device,DeviceRow,DeviceRepository,
  DeviceService}, scheduler/Flusher, storage/CoreMigrations, recipe/{UtilRecipe,RecipesConfig,GainCheck,MachineRecipes,
  UtilitiesRecipeSource}, gui/{RecipeViewerMenu,MachineMenu,DeviceMenu,FacesMenu}, machine/{MachineType,ItemPusher,Faces},
  block/{BlockDef,BlockFile,BlockRegistry,BlockLook}, energy/{EnergyConfig,generator/LavaGenerator}, UtilitiesPlugin
utilities/src/main/resources/  fluids.yml, energy.yml, recipes.yml, lang/*.yml, blocks/{tank_basic,tank_industrial,
  tank_advanced,pump}.yml, resourcepack/…
utilities-machines/src/main/resources/blocks/{ore_washer,purifier,distiller,extruder,liquefier,solidifier,refinery,
  crystallizer}.yml
```

---

### Task 1: Fluidos y API

**Archivos:**
- Crear: `api/FluidRole.java`, `api/TankSpec.java`, `api/FluidHandler.java`, `fluid/FluidDef.java`, `fluid/FluidsConfig.java`, `resources/fluids.yml`.
- Modificar: `api/DeviceType.java`, `api/DeviceView.java`.
- Pruebas: `fluid/FluidsConfigTest.java`.

**Interfaces:**
- Produce:
  - `enum FluidRole { INPUT, OUTPUT, BUFFER }`. `BUFFER`: admite por las caras de entrada y empuja por las de salida (tanque).
  - `record TankSpec(FluidRole role, long capacity)`. `capacity` va de 0 a 10 000 000, y 0 es escondido.
  - `interface FluidHandler`:
    - lectura: `int size()`, `String fluid(int tank)` (null si vacío), `long amount(int tank)`, `long capacity(int tank)`, `FluidRole role(int tank)`;
    - `long fill(String fluid, long mB, boolean simulate)`: va al primer depósito de entrada o BUFFER con ese fluido y, si no, al primero vacío;
    - `long drain(int tank, long mB, boolean simulate)`;
    - `static FluidHandler EMPTY`.
  - `DeviceType.tanks()`: `default List<TankSpec> tanks() { return List.of(); }`.
  - `DeviceType.acceptsFluid(DeviceView d, int tank, String fluid)`: por defecto `true`.
  - `DeviceView.fluids()`: `default FluidHandler fluids() { return FluidHandler.EMPTY; }`.
  - `record FluidDef(String id, Map<String,String> names, int color, Material bucket, Material block)`. `bucket` y `block` son null si no tiene.
  - `record FluidsConfig(Map<String, FluidDef> fluids, List<String> problems)` y `static FluidsConfig load(ConfigurationSection y, Predicate<Material> isItem, Predicate<Material> isBlock)`.

**`fluids.yml`:**
- Cabecera en español que explica los campos.
- Formato: `fluids: {<id>: {name: {es,en,pt_BR}, color: "#RRGGBB", bucket: MATERIAL, block: MATERIAL}}`.
- Los ocho de la spec (§5.2), con estos colores:

| Fluido | Color | Fluido | Color |
|---|---|---|---|
| `water` | `#3F76E4` | `fuel` | `#C9A227` |
| `lava` | `#E85A12` | `molten_iron` | `#D8D2CC` |
| `distilled_water` | `#9FD8F0` | `molten_gold` | `#F5C542` |
| `crude_oil` | `#2B2118` | `molten_copper` | `#D9824B` |

**Errores:** un fluido no válido se omite con su motivo en `problems`. Los motivos son:
- `"<id>: id"`;
- `"<id>: color"` (no es `#RRGGBB`);
- `"<id>: bucket"` (no es un ítem);
- `"<id>: block"` (no es un bloque).

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `defaultsLoad`: el `fluids.yml` del jar da 8 fluidos. `water` tiene `WATER_BUCKET` y `WATER`; `fuel` no tiene ni cubo ni bloque.
  - `badEntriesAreSkipped`: cada motivo de arriba, y los demás fluidos cargan.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*FluidsConfigTest*'`. Esperado: no compila.
- [ ] **Paso 3: implementar.** `FluidsConfig` es puro: los predicados sustituyen a `Material::isItem` y `isBlock`.
- [ ] **Paso 4: ver que pasan.** Esperado: `BUILD SUCCESSFUL`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 2: Depósitos y guardado

**Archivos:**
- Crear: `fluid/FluidTanks.java`.
- Modificar:
  - `device/Device.java` (campo `public final FluidTanks fluids` y `fluids()`);
  - `device/DeviceRow.java` (componente `Map<Integer, FluidAmount> fluids`, null = no se toca; se conserva el constructor de 9 argumentos con `fluids` null);
  - `device/DeviceRepository.java`, `device/DeviceService.java`, `scheduler/Flusher.java`, `storage/CoreMigrations.java`.
- Pruebas: `fluid/FluidTanksTest.java`, `device/DeviceRepositoryTest.java`, `device/DeviceServiceTest.java`.

**Interfaces:**
- Consume: Tarea 1.
- Produce:
  - `record DeviceRow.FluidAmount(String fluid, long amount)`.
  - `FluidTanks implements FluidHandler`.
    - Constructor: `FluidTanks(List<TankSpec> specs, BiPredicate<Integer,String> accepts)`.
    - Cambios y guardado: `boolean changed()`, `void setChanged(boolean)`, `Map<Integer, FluidAmount> snapshot()` (incluye los índices escondidos) y `void load(Map<Integer, FluidAmount>)`. `load` guarda los índices que no caben en `specs` como escondidos.
  - `CoreMigrations` v2: `u_device_fluid`.

```sql
CREATE TABLE IF NOT EXISTS u_device_fluid(device_id <shortText> NOT NULL, tank INTEGER NOT NULL,
  fluid <shortText> NOT NULL, amount BIGINT NOT NULL, PRIMARY KEY(device_id, tank),
  FOREIGN KEY(device_id) REFERENCES u_device(id) ON DELETE CASCADE)
```

**Reglas de `FluidTanks`:**
- Un depósito con capacidad 0 no admite, no da y no cuenta en `fill`.
- Un depósito lleva un fluido, y vacío no tiene ninguno. `fill` respeta `accepts(tank, fluid)`. Por encima de su capacidad, solo vacía.
- `fill` y `drain` con `simulate=false` marcan `changed`.
- Sumas con `SafeMath`; nada negativo.

**Repositorio:**
- `insertRow`, `saveRow` y `toItemForm` borran y escriben `u_device_fluid` cuando `fluids != null`, en su misma transacción.
- `query` carga los fluidos.
- `countHiddenFluids(String type, Set<Integer> hiddenTanks)` sigue el modelo de `countHidden`.

**Servicio:**
- Donde hoy se toca `inventory.changed()`, se hace lo mismo con `fluids.changed()`:
  - `Device.toFlushRow`;
  - `DeviceService.takeLinked`, la línea 744, el filtro de descarga y la restauración de la línea 889;
  - `Flusher`.
- `save()` conserva `old.fluids()` si la fila nueva no los trae, igual que el inventario.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `FluidTanksTest`:
    - `fillGoesToSameFluidThenEmpty`;
    - `drainNeverGoesNegative`;
    - `overCapacityOnlyDrains`;
    - `hiddenTankRefusesEverything`;
    - `unknownFluidInTankIsKept`: un depósito de `tar` cargado con `load` sale igual en `snapshot`.
  - `DeviceRepositoryTest`:
    - `fluidsRoundTrip`;
    - `fluidsTravelWithItemForm`;
    - `hiddenTankSurvivesSaveAndLoad`: el índice 3 con capacidad 0 sigue en la base tras guardar y cargar;
    - `migrationV2CreatesFluidTable` en SQLite.
  - `DeviceServiceTest`:
    - `pendingFluidsSurviveANewerRowWithoutThem`;
    - `failedSaveMarksFluidsChangedAgain`;
    - `movedPairSavesFluidsTogether`: con `moved(a, b)`, un `saveBatch` que falla no deja `a` guardado sin `b`. Se prueba con un repositorio falso cuyo lote falla entero.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*FluidTanksTest*' --tests '*DeviceRepositoryTest*' --tests '*DeviceServiceTest*'`. Esperado: no compila.
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan, y la suite entera** (`:utilities:test :utilities-machines:test`). Esperado: `BUILD SUCCESSFUL`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 3: Recetas con fluidos, catalizador y salidas extra

**Archivos:**
- Modificar: `recipe/UtilRecipe.java`, `recipe/RecipesConfig.java`, `recipe/GainCheck.java`, `recipe/MachineRecipes.java`, `resources/recipes.yml` (`max-yield-per-raw: 4`).
- Pruebas: `recipe/RecipesConfigTest.java`, `recipe/GainCheckTest.java`.

**Interfaces:**
- Consume: Tarea 1 (ids de fluidos y la capacidad de los depósitos de la máquina).
- Produce:
  - `UtilRecipe` gana:
    - `Map<String,Long> fluidInputs`, `Map<String,Long> fluidOutputs` y `Map<String,Long> catalyst` (fluidos e ítems: clave en minúsculas = fluido o id de Utilities; en MAYÚSCULAS = material);
    - `List<Extra> extras`, con `record Extra(String key, int amount, double chance)`.
    - Los constructores actuales siguen y dan mapas y listas vacíos.
    - `output` vale `Part.EMPTY` si la receta solo da fluidos.
    - `boolean free()`: sin ingredientes de ítem.
  - `RecipesConfig.Machine` gana `List<TankSpec> tanks` y conserva su constructor de 3 argumentos (sin depósitos).
  - `RecipesConfig.load(...)` gana `Predicate<String> fluid` y conserva la firma anterior (sin fluidos).
  - `MachineRecipes` gana `Set<String> fluids(String machine)` (los que pide alguna receta, en `fluid_inputs` o `catalyst`) y `List<UtilRecipe> free(String machine)`, en el orden del archivo.

**Reglas nuevas de una receta de máquina, con su motivo:**

| Motivo | Cuándo |
|---|---|
| `ingredients` | Sin `ingredients`, sin `fluid_inputs` y sin `catalyst` |
| `output` | Sin `output` ni `fluid_outputs` (el `output` por defecto, el nombre de la receta, solo vale si no hay `fluid_outputs`) |
| `fluid` | Un fluido desconocido; una cantidad que no es entera de 1 a la capacidad del mayor depósito de su papel; una receta con fluidos en una máquina sin depósitos de ese papel; más fluidos de entrada distintos que depósitos de entrada |
| `extra` | `extra` no es una lista de `{item, amount (1–64), chance (0 < chance ≤ 1)}` con `item` de salida válido |
| `yield` | Ver la decisión 9 |
| `conflict` | Solo entre recetas con ítems: los mismos ítems **y** los mismos fluidos de entrada |

**`GainCheck`:**
- Cada receta se parte en pasos `ingrediente → salida`. Las salidas son el ítem principal, cada `extra` y cada fluido de salida.
- Los ingredientes son los ítems y los fluidos de entrada. El `catalyst` no cuenta, porque no se gasta.
- Los fluidos van como `fluid:<id>`, en mB.
- La cantidad de una salida es su máximo: el principal más todas las `extra` del mismo ítem con suerte.
- Una receta libre sin entradas que se gasten no puede cerrar un ciclo: se acepta, como el generador de adoquín.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `fluidRecipeParses`: `distill: {fluid_inputs: {water: 1000}, fluid_outputs: {distilled_water: 1000}}` en una máquina con un depósito de entrada y uno de salida de 8 000 da `free()`, `output == Part.EMPTY` y los dos mapas.
  - `recipeWithUnknownFluidIsSkipped`: `tar` da `fluid`.
  - Un caso por cada fila de la tabla.
  - `extrasParse`: `extra: [{item: dust_iron, amount: 1, chance: 0.5}]`.
  - `yieldCountsTheMaximum`: `RAW_IRON → 3 dust_iron + extra 2 al 50 %` da `yield`; `→ 2 + extra 1 al 50 %` se acepta.
  - `gainCountsFluids`: hielo → 1 000 mB de agua y 1 000 mB de agua → 2 hielos da `gain` en la segunda; con 1 hielo, se acepta.
  - `gainCountsExtrasAtMaximum`: A → B y B → A con extra A al 1 % da `gain`.
  - `catalystDoesNotCountAsInput`.
  - `freeRecipesDoNotConflict`: tres recetas con solo `catalyst: {water: 1000, lava: 1000}` cargan las tres.
  - `oldConstructorsStillWork`.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*RecipesConfigTest*' --tests '*GainCheckTest*'`.
- [ ] **Paso 3: implementar.** `MachineRecipes.of()` sigue devolviendo solo las recetas con ítems, ordenadas como antes.
- [ ] **Paso 4: ver que pasan, y la suite entera.** Las 172 recetas de la 4A deben seguir cargando: lo comprueba `MachinesYmlTest.sameRecipesAsBefore`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 4: Máquinas con depósitos, salidas extra y cubos

**Archivos:**
- Crear: `fluid/Buckets.java`.
- Modificar: `api/MachineSpec.java` (componente `List<TankSpec> tanks` de 4 elementos y constructores anteriores con 4 depósitos de capacidad 0), `machine/MachineType.java`.
- Pruebas: `machine/MachineTypeTest.java`, `fluid/BucketsTest.java`.

**Interfaces:**
- Consume: Tareas 1–3.
- Produce:
  - `MachineType.BUCKET_IN = 16` y `MachineType.BUCKET_OUT = 17`.
  - `MachineType(…, Supplier<RandomGenerator> random)`: el constructor actual usa `RandomGenerator.getDefault()`.
  - `static final String MachineType.PICK = "pick"`.
  - `static void Buckets.transfer(DeviceView d, int inSlot, int outSlot, Function<String,FluidDef> fluids, Function<Material,ItemStack> stacks)`: un cubo por llamada.
  - `static ItemStack Buckets.click(DeviceView d, int tank, ItemStack cursor, …)`: devuelve el cursor nuevo.

**Reglas:**
- **`tanks()`:** los 4 de la spec. 0–1 de entrada (`INPUT`) y 2–3 de salida (`OUTPUT`).
- **`acceptsFluid(d, tank, fluid)`:** depósito de entrada con capacidad mayor que 0, y `fluid` está en `MachineRecipes.fluids(id())`.
- **`accepts` de la ranura 16:**
  - un cubo vacío si la máquina tiene un depósito de salida;
  - un cubo lleno de un fluido que admite;
  - nada si la máquina no tiene depósitos.
- **Ranura 17:** no admite nada desde fuera, como las salidas.
- **`affordable`:** además, `fluidInputs` (suma de los depósitos de entrada de ese fluido, dividida por la cantidad) y el `catalyst`. Este último pide tener al menos esa cantidad, no se multiplica por las operaciones y no se gasta.
- **`fits`:** caben las salidas de ítem **más todas las `extra` al máximo**, y caben los `fluidOutputs` (simulando en los depósitos de salida). Si no, no empieza: `OUTPUT_FULL`.
- **`finish`:**
  1. Gasta ítems y fluidos.
  2. Llena los fluidos de salida.
  3. Por cada `extra` y cada operación, tira `random.nextDouble() < chance` y añade la cantidad que salga.
  4. Si algo no cupiera, no gasta nada (igual que hoy).
- **`start`:**
  1. Las recetas con ítems, como en la 4A.
  2. Si ninguna empieza: `data[PICK]`, si es una libre de esta máquina; si no, la primera libre que se pueda hacer.
  3. Las mejoras valen igual para las libres.
- **Cubos:** cada tick llama a `Buckets.transfer(d, 16, 17, …)`.
  - Un cubo lleno se vacía en un depósito de entrada que admita 1 000 mB de su fluido, y el cubo vacío pasa a la 17.
  - Un cubo vacío se llena con 1 000 mB de un depósito de salida cuyo fluido tenga cubo, y el lleno pasa a la 17.
  - Solo si la 17 tiene sitio. Todo o nada.
  - Las ranuras 16 y 17 no son escondidas ni salidas: `hiddenSlots()` no las incluye y `ItemPusher` no las empuja.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `MachineTypeTest`:
    - `washerMakesTwoAndSometimesThree`: con un `RandomGenerator` falso que da 0.4 y después 0.6, dos operaciones dan 3 y 2 polvos, y gastan 2 minerales y 2 000 mB.
    - `extrasMustFitAtTheirMaximum`: con 5 ranuras de salida llenas y sitio para 2 pero no para 3, no empieza y queda `OUTPUT_FULL`.
    - `fluidOutputMustFit`;
    - `catalystIsNotSpent`;
    - `freeRecipeUsesPick`: el extrusor con `pick = extruder/stone` hace piedra aunque `cobblestone` vaya antes.
    - `freeRecipeWithoutPickTakesFirstAffordable`;
    - `hiddenTankIsNotUsed`: una receta que pide agua no la toma de un depósito de capacidad 0.
    - `machinesWithoutTanksBehaveAsBefore`: lo cubren las pruebas de la 4A, que siguen igual.
  - `BucketsTest`:
    - `fullBucketFillsInputTank`;
    - `emptyBucketTakesFromOutputTank`;
    - `noRoomInBucketOutDoesNothing`;
    - `fluidWithoutBucketIsNotBottled`;
    - `unknownFluidIsNotBottled`;
    - `clickWithBucketOnTank`.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*MachineTypeTest*' --tests '*BucketsTest*'`.
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan, y la suite entera.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 5: Fluidos por las caras

**Archivos:**
- Crear: `fluid/FluidPusher.java`.
- Modificar: `machine/Faces.java` (`static boolean has(DeviceType t)`: máquina o con algún depósito), `machine/ItemPusher.java`, `energy/EnergyConfig.java` (`Tier` gana `long fluidTransfer` y conserva su constructor de 2 argumentos con 250, 1 000 y 4 000 según el nivel), `resources/energy.yml`.
- Pruebas: `fluid/FluidPusherTest.java`, `machine/ItemPusherTest.java`, `energy/EnergyConfigTest.java`.

**Interfaces:**
- Consume: Tareas 2 y 4.
- Produce:
  - `FluidPusher(ChunkIndex index, BiPredicate<Device,Device> mutual, BiConsumer<Device,Device> moved, IntToLongFunction rate)`;
  - `void push(DeviceView view)`.
  - `ItemPusher.push` llama también a `FluidPusher.push`: un solo `Consumer<DeviceView>` para `MachineType`, `TankType` y `PumpType`.

**Reglas:**
- Por cada cara en `OUT`, a un vecino que:
  - no esté `busy` ni en `PENDING`;
  - tenga `Faces.has`;
  - tenga esa cara en `IN`;
  - sea `mutual`.
- Desde los depósitos que dan, que son los de salida o el `BUFFER`, se llena con `fill(fluid, min(amount, rate(tier)), false)` del vecino.
- Un fluido desconocido no sale.
- Los depósitos escondidos no dan.
- Cada movimiento llama a `moved(from, to)`.
- `admits` de `ItemPusher` usa `Faces.has` en vez de `instanceof MachineType`.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `FluidPusherTest`:
    - `pushesUpToTheTierRate`: T2 mueve 1 000 de 5 000.
    - `onlyIntoAnInFace`;
    - `notWithoutMutualAccess`;
    - `notIntoPending`;
    - `hiddenTankIsNotPushed`;
    - `unknownFluidStays`;
    - `movedLinksBoth`.
  - `EnergyConfigTest`:
    - `fluidTransferDefaults`;
    - `badFluidTransferFallsBack`.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan, y la suite entera.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 6: Bloques `tank` y `pump`, y `fluids` en las máquinas

**Archivos:**
- Modificar:
  - `block/BlockFile.java` (`TYPES = machine, tank, pump`);
  - `block/BlockDef.java` (componentes `List<TankSpec> tanks` y `PumpSpec pump`, con `pump` null salvo en las bombas, en `Restart`);
  - `block/BlockRegistry.java` (respaldo de aspecto por tipo);
  - `block/BlockLook.java`;
  - `UtilitiesPlugin.java` (la base llama a `registerBlocks(this)` y crea el tipo según `def.type()`).
- Crear: `resources/blocks/{tank_basic,tank_industrial,tank_advanced,pump}.yml` y `config.yml` de la base con `blocks.energy-multiplier` y `blocks.time-multiplier` si no los tiene.
- Pruebas: `block/BlockFileTest.java`, `block/BlockRegistryTest.java`.

**Interfaces:**
- Consume: Tareas 1, 4 y 5.
- Produce:
  - `record PumpSpec(int horizontal, int down, int interval, long energy)`, en `block/`.
  - `BlockLook.generic(String type, boolean fluids)`:

    | Tipo | Modelo | Fondo del menú |
    |---|---|---|
    | `machine` sin fluidos | `machine_generic` | `machine_generic` |
    | `machine` con fluidos | `machine_generic` | `machine_generic_fluid` |
    | `tank` | `tank_generic` | `tank_generic` |
    | `pump` | `pump_generic` | `pump_generic` |

**Campos y motivos nuevos:**

| Tipo | Campo | Regla | Motivo |
|---|---|---|---|
| `machine` | `fluids` | Lista opcional de `{role: input\|output, capacity: 1–1 000 000}`, como mucho 2 de cada papel; van a los índices 0–1 y 2–3 por orden | `fluids` |
| `tank` | `capacity` | Obligatoria, de 1 a 10 000 000 | `capacity` |
| `tank` | `slots`, `fluids`, `recipes` | No se leen | — |
| `pump` | `capacity` | De 1 000 a 1 000 000; 8 000 si falta | `capacity` |
| `pump` | `radius` | `{horizontal: 1–16 (8), down: 1–64 (16)}` | `radius` |
| `pump` | `interval` | 1–1 200 (20) | `interval` |
| `pump` | `energy` | 0–búfer de su nivel (200) | `energy` |

Lo que pide reiniciar se amplía con los depósitos y los campos de la bomba.

**Los cuatro archivos de la base** (con la misma cabecera que los de Machines, adaptada):

| Archivo | Nivel | Contenido | Receta de fabricación (`craft`) |
|---|---|---|---|
| `tank_basic.yml` | T1 | 16 000 mB | `{tier: 1, ingredients: {casing_basic: 1, plate_metal: 4, GLASS: 4}}` |
| `tank_industrial.yml` | T2 | 64 000 mB | `{tier: 2, ingredients: {tank_basic: 1, casing_industrial: 1, plate_industrial: 4, GLASS: 4}}` |
| `tank_advanced.yml` | T3 | 256 000 mB | `{tier: 3, ingredients: {tank_industrial: 1, casing_advanced: 1, alloy_reinforced: 4, crystal_energy: 1}}` |
| `pump.yml` | T2 | 8 000 mB, 8/16, 20 ticks, 200 RE | `{tier: 2, ingredients: {casing_industrial: 1, motor: 1, piston_industrial: 1, BUCKET: 2, circuit_advanced: 1}}` |

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `BlockFileTest`:
    - `tankParses`;
    - `pumpDefaults`;
    - `machineFluidsParse`: los índices 0 y 2, y capacidad 0 en 1 y 3;
    - cada motivo de la tabla;
    - `tankFieldsAreRestartOnly`.
  - `BlockRegistryTest`:
    - `genericLookByType`;
    - `baseBlocksRegister`: los cuatro archivos de la base se copian y se registran con sus tipos.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: implementar.** La base registra sus bloques en `onEnable`, después de crear los tipos de energía.
- [ ] **Paso 4: ver que pasan, y la suite entera.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 7: Tanque y bomba

**Archivos:**
- Crear: `fluid/TankType.java`, `fluid/PumpType.java`, `fluid/PumpScan.java`.
- Pruebas: `fluid/TankTypeTest.java`, `fluid/PumpTypeTest.java`, `fluid/PumpScanTest.java`.

**Interfaces:**
- Consume: Tareas 4–6.
- Produce:
  - `TankType(BlockDef def, EnergyConfig energy, Consumer<DeviceView> push, Supplier<BlockLook> look, Function<String,FluidDef> fluids)`.
    - `tanks()` = `[TankSpec(BUFFER, capacity)]`.
    - `inventorySize()` 9, con el cubo de entrada en la 0 y el de salida en la 1.
    - `tickInterval()` 10.
    - Sin energía.
    - `tick` hace cubos y empuje.
  - `PumpType(BlockDef def, EnergyConfig energy, Consumer<DeviceView> push, Supplier<BlockLook> look, Function<String,FluidDef> fluids, PumpWorld world)`.
    - `tanks()` = `[TankSpec(OUTPUT, capacity)]`.
    - Es consumidor de energía del nivel.
    - `tickInterval()` 10.
  - `interface PumpWorld`. Va aparte para probar sin servidor:
    - `boolean loaded(BlockPos)`;
    - `Material source(BlockPos)`: el material si es fuente (nivel 0, sin `waterlogged`); si no, null;
    - `boolean canBreak(UUID owner, BlockPos)`: false si el dueño no está conectado;
    - `boolean online(UUID owner)`;
    - `void remove(BlockPos)`.
  - `PumpScan.offsets(int horizontal, int down)`: `List<int[]>` ordenada por distancia y, en un empate, por (y, x, z). Se guarda en caché por tamaño.

**Tick de la bomba, en este orden:**
1. Sin dueño conectado: `LOCKED` y nada más.
2. Depósito sin sitio para 1 000, o energía por debajo de `energy`: `OUTPUT_FULL` o `NO_ENERGY`.
3. Si no ha pasado `interval` desde la última fuente (en memoria), solo empuja.
4. Lee hasta 512 posiciones desde el cursor. Por cada una:
   - se salta las de un chunk sin cargar;
   - mira `source()` y busca un fluido de `fluids.yml` con ese `block`;
   - el depósito tiene que admitir ese fluido.
   - Si `canBreak` falla, sigue con la siguiente.
   - Si vale, **en este orden**: `remove`, `fill(fluid, 1000)`, cobra `energy`, cursor a 0 y `PROCESSING`.
5. Vuelta entera sin fuentes: `NO_INPUT` y espera 200 ticks.
6. Empuja.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `PumpScanTest`:
    - `nearestFirst`;
    - `cachedBySize`;
    - `areaSize`: 8/16 da 17 × 17 × 17 posiciones.
  - `PumpTypeTest` (con un `PumpWorld` falso):
    - `takesNearestSourceAndCharges`;
    - `pumpSkipsProtectedSource`: la protegida sigue en su sitio y la siguiente se toma;
    - `pumpWaitsForItsOwner`;
    - `pumpSkipsUnloadedChunks`;
    - `fullTankStops`;
    - `noEnergyStops`;
    - `atMost512ReadsPerTick`;
    - `idleAfterAFullEmptyLap`;
    - `lavaAndWaterAreBothTaken`;
    - `respectsInterval`.
  - `TankTypeTest`:
    - `bucketsInAndOut`;
    - `bufferAcceptsAnyKnownFluidThenOnlyThatOne`;
    - `pushesThroughOutFaces`.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: implementar.** En `UtilitiesPlugin`, `PumpWorld` usa:
  - `World.isChunkLoaded`;
  - `Levelled` y `Waterlogged`;
  - `Protection.canBreak(Bukkit.getPlayer(owner), block)`;
  - `block.setType(AIR)`.
- [ ] **Paso 4: ver que pasan, y la suite entera.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 8: Generadores

**Archivos:**
- Crear: `energy/generator/CombustionGenerator.java`.
- Modificar: `energy/generator/LavaGenerator.java`, `energy/EnergyConfig.java` (generador `combustion`), `resources/energy.yml`, `UtilitiesPlugin.energyTypes`, `resources/recipes.yml` (receta del generador).
- Pruebas: `energy/generator/CombustionGeneratorTest.java`, `energy/generator/LavaGeneratorTest.java`.

**Interfaces:**
- Consume: Tareas 2 y 4.
- Produce:
  - `CombustionGenerator(EnergyConfig c)`:
    - id `gen_combustion`, T2, productor;
    - `tanks()` = `[TankSpec(INPUT, 8000)]` y solo admite `fuel`;
    - `inventorySize()` 9, con los cubos en 0 y 1 aunque `fuel` no tenga cubo: así un fluido con cubo nuevo funciona.
  - `energy.yml`: `combustion: {re-per-tick: 100, mb-per-tick: 1}`.
  - `LavaGenerator.tanks()` = `[TankSpec(INPUT, 4000)]` y solo admite `lava`.
  - `recipes.yml`: `gen_combustion: {tier: 2, ingredients: {casing_industrial: 1, motor: 1, gen_coal: 1, piston_industrial: 2, circuit_advanced: 1}}`.

**Reglas:**
- **Combustión:** consume `mb-per-tick` de `fuel` por tick y da `re-per-tick`, si el búfer admite al menos un tick. Sin `fuel` queda `OFF`.
- **Lava:** cuando su quemado llega a 0 y no hay cubo en el inventario, toma 1 000 mB del depósito y suma `re-per-bucket / re-per-tick` ticks de quemado. Es el mismo rendimiento por mB que el cubo.
- **Cadena (BALANCE):**

| Paso | Valor |
|---|---|
| 1 carbón en la licuadora | 500 mB de crudo (4 000 RE) |
| 500 mB de crudo en la refinadora | 500 mB de combustible (4 000 RE) |
| 500 mB de combustible | 50 000 RE |
| Neto por carbón | 42 000 RE |
| Generador de carbón | 32 000 RE |

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `burnsFuelAtItsRate`;
  - `stopsWhenBufferIsFull`;
  - `onlyFuelEnters`;
  - `lavaFromTankLikeABucket`: 1 000 mB dan 20 000 RE en 500 ticks.
  - `bucketGoesFirst`;
  - `chainBeatsCoal`: con los números de `energy.yml` y de los dos YAML de la Tarea 10, leídos de los archivos.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan, y la suite entera.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 9: Menús

**Archivos:**
- Crear: `gui/FluidIcons.java` y `gui/FluidDeviceMenu.java` (tanque, bomba y generador de combustión).
- Modificar: `gui/MachineMenu.java`, `gui/DeviceMenu.java`, `UtilitiesPlugin` (qué menú abre cada tipo), `lang/*.yml`.
- Pruebas: `gui/FluidIconsTest.java`, `LangKeysTest`. (Los fondos nuevos los comprueba `MenuIdsTest` en la Tarea 11; hasta entonces, el respaldo genérico.)

**Interfaces:**
- Consume: Tareas 1, 4, 7 y 8.
- Produce: `static ItemStack FluidIcons.tank(LangManager lang, FluidHandler f, int tank, Function<String,FluidDef> fluids, Locale)`.
  - Nombre: «Agua: 4 000 / 8 000 mB», o «Vacío: 0 / 8 000 mB».
  - Un fluido desconocido sale como «?: 500 / 8 000 mB».
  - Modelo `rpgroll_utilities:fluid` con `dyed_color` del fluido, o `fluid_empty`.

**Casillas:**

| Menú | Casillas |
|---|---|
| `MachineMenu` | Depósitos 0 y 1 en las casillas 28 y 29. Depósitos 2 y 3 en la 33 y la 34. Cubos: entrada en la 42 (ranura 16), salida en la 43 (ranura 17). Solo los que tiene. |
| `FluidDeviceMenu` (27) | Depósito en la 13. Cubos en la 11 y la 15. Fila de abajo: estado en la 18, dueño en la 20, información en la 22, caras en la 24 y acceso en la 26. |
| `DeviceMenu` del generador de lava | Icono del depósito en `view + 6` |

**Clics:**
- Clic en un icono de depósito con un cubo en el cursor: `Buckets.click`.
- Clic en el reloj de una máquina con recetas libres: recorre «Automática» y cada libre. Escribe `data[PICK]` y lo dice en el lore del reloj.
- La ranura de cubo de salida solo retira.

**Lang:**
- `menu.fluid.tank`, `menu.fluid.empty`, `menu.fluid.unknown`;
- `menu.machine.pick`, `menu.machine.pick_auto`, `menu.machine.pick_hint`;
- `menu.fluid.title`;
- en los tres idiomas.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `FluidIconsTest`:
    - `nameShowsAmountAndCapacity`;
    - `unknownFluidShowsQuestionMark`;
    - `emptyTank`.
  - `LangKeysTest`: las claves nuevas en los tres idiomas.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: implementar.** Los clics siguen el patrón de `SlotClicks`: se cancelan y se aplican a mano.
- [ ] **Paso 4: ver que pasan, y la suite entera.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 10: Las ocho máquinas y el recetario

**Archivos:**
- Crear: `utilities-machines/src/main/resources/blocks/{ore_washer,purifier,distiller,extruder,liquefier,solidifier,refinery,crystallizer}.yml`, con la cabecera de los de la 4A ampliada con `fluids`, `fluid_inputs`, `fluid_outputs`, `catalyst`, `extra` y el selector.
- Modificar:
  - `recipe/UtilitiesRecipeSource.java` (notas «Agua: 1 000 mB», «Catalizador: …» y «+1 polvo de hierro (50 %)»);
  - `gui/RecipeViewerMenu.java` (las mismas notas);
  - `lang/*.yml`;
  - `docs/utilities/BALANCE.md`.
- Pruebas: `utilities-machines/…/MachinesYmlTest.java`, `Blocks.java` (los 13 ids), `LangKeysTest`, `recipe/UtilitiesRecipeSourceTest.java`.

**Las ocho** (nivel, ranuras, depósitos y recetas; ticks y energía por operación):

| Id | T | slots in/out | Depósitos | Recetas |
|---|---|---|---|---|
| `ore_washer` | 3 | 3/6 | in 8 000 | `RAW_IRON`, `RAW_GOLD`, `RAW_COPPER`, `IRON_ORE`, `DEEPSLATE_IRON_ORE`, `GOLD_ORE`, `DEEPSLATE_GOLD_ORE`, `COPPER_ORE`, `DEEPSLATE_COPPER_ORE`, cada uno con 1 000 mB de `water` → 2 polvos y `extra` 1 polvo al 0.5; 160 t, 6 400 RE |
| `purifier` | 3 | 3/6 | in 8 000 | Los mismos minerales con 1 000 mB de `distilled_water` → 3 polvos; 200 t, 10 000 RE |
| `distiller` | 2 | 1/1 | in 8 000, out 8 000 | `water: 1000` → `distilled_water: 1000`; 100 t, 2 000 RE |
| `extruder` | 2 | 1/6 | in 8 000, in 8 000 | Libres, con `catalyst: {water: 1000, lava: 1000}`: `COBBLESTONE` (20 t, 200 RE), `STONE` (40 t, 400 RE) y `BASALT` (60 t, 600 RE). `OBSIDIAN` gasta `lava: 1000` con `catalyst: {water: 1000}` (100 t, 2 000 RE) |
| `liquefier` | 3 | 3/1 | out 8 000, out 8 000 | `ICE` → `water: 1000` (40 t, 400 RE). `MAGMA_BLOCK` → `lava: 1000` (100 t, 2 000 RE). `IRON_INGOT`, `dust_iron`, `GOLD_INGOT`, `dust_gold`, `COPPER_INGOT` y `dust_copper` → 100 mB de su metal fundido (40 t, 800 RE). `COAL` → `crude_oil: 500` (100 t, 4 000 RE). `COAL_BLOCK` → `crude_oil: 4500` (400 t, 36 000 RE) |
| `solidifier` | 3 | 1/6 | in 8 000, in 8 000 | Libres: `water: 1000` → `ICE` (40 t, 400 RE). 100 mB de cada metal fundido → su lingote (40 t, 400 RE). 900 mB → su bloque (200 t, 2 000 RE) |
| `refinery` | 3 | 1/1 | in 8 000, out 8 000 | `crude_oil: 500` → `fuel: 500`; 100 t, 4 000 RE |
| `crystallizer` | 3 | 3/6 | in 8 000 | `SAND: 4` + `distilled_water: 500` → `QUARTZ` (200 t, 4 000 RE). `dust_diamond: 1` + `GLOWSTONE_DUST: 4` + `distilled_water: 1000` → `crystal_energy` (400 t, 20 000 RE) |

**Recetas de fabricación** (`craft`, nivel de mesa = nivel de la máquina; las que salen de otra máquina la piden):

| Id | `craft` |
|---|---|
| `ore_washer` | `{tier: 3, ingredients: {crusher: 1, casing_advanced: 1, motor: 1, BUCKET: 2, circuit_advanced: 1}}` |
| `purifier` | `{tier: 3, ingredients: {ore_washer: 1, casing_advanced: 1, crystal_energy: 1, GLASS: 4, circuit_advanced: 1}}` |
| `distiller` | `{tier: 2, ingredients: {casing_industrial: 1, coil: 2, GLASS: 4, BUCKET: 1, circuit_basic: 1}}` |
| `extruder` | `{tier: 2, ingredients: {casing_industrial: 1, piston_industrial: 1, gear: 2, BUCKET: 2, circuit_basic: 1}}` |
| `liquefier` | `{tier: 3, ingredients: {casing_advanced: 1, coil: 4, MAGMA_BLOCK: 2, BUCKET: 1, circuit_advanced: 1}}` |
| `solidifier` | `{tier: 3, ingredients: {liquefier: 1, casing_advanced: 1, PACKED_ICE: 2, gear: 2, circuit_advanced: 1}}` |
| `refinery` | `{tier: 3, ingredients: {liquefier: 1, casing_advanced: 1, alloy_reinforced: 2, BUCKET: 2, circuit_advanced: 1}}` |
| `crystallizer` | `{tier: 3, ingredients: {casing_advanced: 1, crystal_energy: 1, AMETHYST_BLOCK: 2, GLASS: 4, circuit_advanced: 1}}` |

Si un id de otra máquina (`crusher`, `ore_washer`, `liquefier`) no vale como ingrediente de `craft`, se cambia por su carcasa y se apunta como ruling.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `MachinesYmlTest`:
    - `theFolderHasTheThirteenMachines`;
    - `everyRecipeLoads`: ninguna da problema y salen todas las del cuadro;
    - `washerAveragesTwoAndAHalf`: la media de la `extra` es 2,5;
    - `purifierYieldsThree`;
    - `noRecipeBreaksTheYieldCap`;
    - `sameRecipesAsBefore` sigue verde.
  - `UtilitiesRecipeSourceTest`:
    - `fluidAndChanceNotes`.
  - `LangKeysTest`: los nombres de las ocho en sus archivos.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: escribir los archivos y las notas;** BALANCE.md con la tabla y la cuenta del combustible.
- [ ] **Paso 4: ver que pasan, y la suite entera.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 11: Arte

**Archivos:**
- Modificar: `utilities-machines/art/maquinas.py` (ocho máquinas, apagadas y encendidas) y `utilities/art/fase3/fondos.py`. Los fondos nuevos son:
  - `machine_<id>` de las ocho, con los huecos de depósitos y cubos;
  - `machine_generic_fluid`;
  - `tank_generic`;
  - `pump_generic`;
  - `fluid_device`, el fondo común de `FluidDeviceMenu`, con su color por tipo.
- Crear: `utilities/art/fase4b/fluidos.py`, que genera:
  - los tres tanques, la bomba y `gen_combustion`, apagados y encendidos;
  - `tank_generic` y `pump_generic` con su `_on`;
  - `fluid`, en escala de grises con tinte `minecraft:dye`;
  - `fluid_empty`.
- Pruebas: `ResourcePackTest` (cada tipo nuevo tiene `items/<id>.json` y `_on`; `fluid` lleva el tinte), `MachinesPackTest` (las 13), `MenuIdsTest` (los fondos nuevos existen en el pack).

- [ ] **Paso 1: escribir las pruebas que fallan** (las dos de arriba).
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: generar el arte** con la skill minecraft-models y mirar las vistas previas.
- [ ] **Paso 4: enseñar a Sack** las vistas previas en `E:\Dev\RPGRoll\docs\utilities\arte\fase4b2\`. **No seguir a la Tarea 12 sin su visto bueno al arte.**
- [ ] **Paso 5: ver que pasan, y la suite entera.** Instantánea de árbol.

### Task 12: Banco, rendimiento, cliente y documentos

- [ ] **Paso 1: pedir a Sack permiso para compilar** los dos jars de desarrollo (`./gradlew :utilities:jar :utilities-machines:jar -Prpgroll.dev=true --offline`).
- [ ] **Paso 2: montar el banco `utilities-qa-f4b2`.** Copiar los volúmenes de 26.1.2, usar los puertos 25675–25678 y poner `menus.pack: auto`. Copiar los guiones de `utilities-qa-f4b-20261203\scripts` y hacer `qa4b2.js`.
- [ ] **Paso 3: pasos con bots** (cada uno con su recuento de PASS):

| Paso | Qué comprueba |
|---|---|
| `arranque` | `u_device_fluid` creada; 13 máquinas, 3 tanques, bomba y generador; validate en orden |
| `cadena` | Bomba en un lago → tanque → destilador → purificadora con mineral → polvos. Bomba y tanque en el mismo dueño, con caras puestas a mano |
| `lavadora` | 100 operaciones dan entre 200 y 300 polvos y gastan 100 000 mB |
| `combustible` | Licuadora con carbón → refinadora → generador de combustión. El búfer sube según la cuenta |
| `cubos` | Cubo de agua al destilador y cubo vacío por la salida; clic con cubo en el icono |
| `proteccion` | Bomba de QaF4 junto a un terreno de GriefPrevention de otro: no quita las fuentes de dentro. Con QaF4 desconectado, `LOCKED` |
| `caida` | Matar el contenedor con `docker kill` durante un paso de fluido entre dos tanques. Al volver, la suma de los dos no cambia, salvo lo de antes del último guardado, que se pierde en los dos o en ninguno |
| `reducir` | Bajar `fluids` del destilador a uno y reiniciar: el agua de salida sigue en la base; al volver, aparece |
| `extrusor` | El reloj elige piedra; sin elección, adoquín |

- [ ] **Paso 4: rendimiento.** 100 máquinas de fluidos trabajando y 20 bombas en lagos: MSPT medido como en la 4A (`perf/fase4b2.md`).
- [ ] **Paso 5: cliente de Sack** (con su permiso). Pasar el banco a 26.3 y hacer `srp publish`. Ver:
  - las ocho máquinas, los tres tanques, la bomba y el generador, apagados y encendidos;
  - los menús con sus depósitos;
  - un cubo con clic;
  - la bomba vaciando un charco.
- [ ] **Paso 6: documentos.**
  - QA, ARCHITECTURE, BALANCE, CHANGELOG, FEATURES (`core_fluids`), SECURITY (bomba y protecciones) y DEVELOPMENT_STATUS (4B-2; la 4B-1 ya en GitHub).
  - Instantánea de árbol y registro en el ledger.

## Criterios de aceptación

- Los fluidos de los ocho de `fluids.yml` funcionan en máquinas, tanques, bomba, cubos y caras, y se guardan en `u_device_fluid`.
- Ninguna caída duplica ni pierde líquido entre dos dispositivos enlazados (banco, `caida`).
- La bomba nunca quita una fuente donde su dueño no puede romper ni con él desconectado.
- Bajar o quitar un depósito no pierde nada.
- Salidas extra con suerte; `gain` y `yield` las cuentan por su máximo.
- Las ocho máquinas, el generador de combustión y la lava líquida, con los números de este plan.
- El arte, aprobado por Sack. Banco PASS, rendimiento medido y cliente visto.

## Fuera de esta parte

- Tuberías (fase 5), contenedor portátil, bomba de drenaje, botellas y fluidos reales en el mundo.
- La experiencia como fluido (4D).
- Pasar a YAML los dispositivos de la base que ya existen (parte pequeña después).
- Piezas móviles de las máquinas (Sack, «para después»).
- El arreglo de fondo de `GainCheck` (tarea aparte ya propuesta).
