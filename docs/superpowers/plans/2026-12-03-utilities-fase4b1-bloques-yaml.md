# RPGRoll Utilities · Fase 4B-1 (bloques en YAML) — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** que cada máquina sea un archivo YAML en la carpeta `blocks/` de su plugin, que el dueño del servidor pueda ajustar, copiar o borrar, y que las cinco máquinas de la 4A funcionen igual que hoy pero desde esos archivos.

**Arquitectura:**
- El cargador va en la base (paquete nuevo `…utilities.block`), porque todas las expansiones lo usarán. Una expansión solo llama a `api.registerBlocks(this)`.
- Cada archivo se lee una vez al arrancar. Los de tipo `machine` se convierten en un `MachineSpec` y se registran por el mismo camino que `registerMachine`.
- Las recetas de cada bloque no tienen un lector propio: el archivo se traduce a una sección con `recipes:` y `machines:`, la misma que entiende `RecipesConfig`. Esa sección entra en `RecipeLoader` como una entrada más, con su «última versión buena».
- Lo que se puede cambiar con `/rpgu reload` (nombres, modelos, fondo, recetas, `craft`, `ticks`, `energy`, `import`) se lee de un registro vivo. Lo que pide reiniciar (añadir o quitar, `enabled`, `type`, `tier`, ranuras) se compara con una foto del arranque y solo se avisa.

**Tecnologías:** Paper API 26.1.1, Java 25, JUnit 5 + Mockito. Arte con la skill minecraft-models y `utilities/art/fase3/fondos.py`.

**Spec:** `docs/superpowers/specs/2026-12-03-utilities-fase4b-fluidos-design.md`, §5.1, §5.6 (solo el modelo y el fondo genéricos de máquina), §5.7, §6, §7 (puntos 3, 4, 5 y 9) y §8 punto 1. Lo que no dice, como en el plan de la 4A (`docs/superpowers/plans/2026-12-02-utilities-fase4a-maquinas.md`).

**Decisiones mías para este plan (Sack puede cambiarlas al revisarlo):**
1. En la 4B-1 el único `type` válido es `machine`. `tank` y `pump` llegan con la 4B-2; hasta entonces dan el motivo `type`.
2. `slots.inputs` es obligatorio. `slots.outputs` vale 6 si falta, y `one_per_ingredient`, `false`.
3. Los nombres de las cinco máquinas pasan de `lang/*.yml` al campo `name` de cada archivo, para que el dueño los vea donde los cambia.
4. Los multiplicadores redondean `ticks` al entero más cercano y `energy` hacia arriba. Si el resultado incumple las reglas de siempre (`ticks` de 5 a 72 000, `energy` por tick como mucho 1/20 del búfer), la receta se omite con su motivo de siempre. Un multiplicador no positivo, no numérico o infinito vale 1.0, con un aviso.
5. `/rpgu machine recover <id>` entrega además lo que el dispositivo tenga en ranuras escondidas. Lo saca de la base de datos **antes** de dar el ítem de la máquina.
6. Los modelos y los fondos de respaldo (`machine_generic`, `machine_generic_on` y el fondo `machine_generic`) van en el pack de la **base**, para que cualquier expansión los tenga.
7. Las multiplicaciones globales se leen del `config.yml` del plugin dueño del bloque. En este plan solo Machines tiene bloques; la base añade las suyas con el tanque y la bomba (4B-2).

## Restricciones globales

- Siguen vigentes las de las fases 1–4A:
  - paquete `com.sack.rpgroll.utilities`; namespace `rpgroll_utilities`;
  - `SafeMath` y `long` para la energía;
  - nada de SQL en el hilo principal, y nada de mundo ni inventarios fuera de él;
  - ninguna tarea por dispositivo ni por menú;
  - textos en `lang/es.yml`, `en.yml` y `pt_BR.yml`, sin texto fijo en el código;
  - no tocar `common/`, `recipes/` ni `machines/`;
  - en `…utilities.api` solo se añade: ninguna firma cambia; los records ganan constructores, no pierden los que tienen.
- `utilities-machines` importa solo `…utilities.api`, la Lib y su licencia (`PluginYmlTest.onlyTheApiOfTheBaseIsUsed`).
- Id de bloque: el nombre del archivo sin `.yml`, con `[a-z0-9_]+`. Se admiten subcarpetas.
- Las migraciones solo van hacia delante. Este plan no añade ninguna tabla.
- **Antes de cualquier `gradlew build`, `jar` o `shadowJar`, preguntar a Sack.** `./gradlew :utilities:test :utilities-machines:test` sí se puede correr.
- Se trabaja en un worktree nuevo, `E:\Dev\scratchpad\rpgroll-utilities-f4b`, creado desde el `main` del momento (hoy `ec6dd935`). Sin commits salvo que Sack los autorice: cada tarea acaba con una instantánea de árbol, como en la 4A. No se tocan los worktrees f2, f3 y f4.
- El banco es `utilities-qa-f4` (sigue encendido desde la 4A). No tocar los contenedores de otras sesiones.

## Foco de revisión

1. **Un bloque borrado vuelve tras actualizar el plugin.** Con `crusher` en `.copied` y sin su archivo, arrancar con un jar que lo trae no lo copia. Si se borra `.copied` entero, vuelven todos (está en la cabecera de cada archivo). (Tarea 2: `deletedBlockDoesNotComeBack` y `deletingCopiedRestoresAll`.)
2. **Un archivo se rompe con el servidor en marcha.** `/rpgu reload` deja ese bloque con su última versión buena (nombre, modelo y recetas) y no toca los demás. Al arrancar con el archivo roto, el bloque no se registra y sus máquinas colocadas se quedan quietas con su contenido. (Tarea 3: `brokenFileOnReloadKeepsLastGood` y `brokenAtStartIsNotRegistered`.)
3. **El dueño baja las ranuras de una máquina con ítems dentro.** Lo que queda fuera no se procesa, no se empuja, no se ve y no se pierde al romper, colocar ni reiniciar. Vuelve a verse si las ranuras vuelven, y `recover` lo entrega. (Tarea 5: `hiddenInputsAreIgnored`, `hiddenOutputsAreNotPushed`, `hiddenContentSurvivesBreakAndPlace` y `recoverGivesHiddenContent`.)
4. **Un multiplicador deja una receta fuera de sus límites, o vale 0.** La receta se omite con `ticks` o `energy`; las demás cargan; un multiplicador 0, negativo, `NaN` o texto vale 1.0 con aviso. (Tarea 1: `multipliersAreApplied`, `multiplierOutOfRangeSkipsTheRecipe` y `badMultiplierFallsBackToOne`.)
5. **El mismo id en dos subcarpetas o en dos plugins.** Gana siempre el mismo: dentro de un plugin, la primera ruta en orden alfabético; entre plugins, el que se registró antes. El otro sale con `duplicate`. (Tarea 2: `sameIdInTwoFoldersIsDuplicate`; Tarea 3: `sameIdInTwoPluginsIsDuplicate`.)

## Mapa de archivos

```
utilities/src/main/java/com/sack/rpgroll/utilities/
  block/BlockDef.java        un bloque ya leído (record, puro)
  block/BlockFile.java       YAML de un bloque -> BlockDef o motivo; BlockDef -> sección de recetas (puro)
  block/BlockFolder.java     carpeta blocks/: copia de los de serie con .copied y lista de archivos (solo archivos)
  block/JarResources.java    lo que trae el jar de un plugin bajo una ruta
  block/BlockRegistry.java   bloques de todos los plugins: arranque, recarga, foto de reinicio, problemas, nombres y aspecto
  (se modifican) api/{UtilitiesApi,DeviceType,MachineSpec}, recipe/RecipeLoader, machine/{MachineType,ItemPusher},
  gui/MachineMenu, device/{DeviceDisplays,DeviceRepository,DeviceService}, registry/UtilitiesItems,
  command/RpguAdminCommands, Expansions, UtilitiesPlugin
utilities/src/main/resources/   lang/*.yml  resourcepack/… (machine_generic)
utilities/art/fase3/fondos.py (fondo machine_generic)  utilities/art/fase4b/generico.py
utilities-machines/
  src/main/resources/blocks/{furnace_electric,crusher,alloy_smelter,compactor,press_industrial}.yml
  src/main/resources/{recipes.yml,config.yml}   (se borran machines.yml y MachineCatalog.java)
  src/main/java/…/machines/MachinesPlugin.java
```

---

### Task 1: Un archivo de bloque

**Archivos:**
- Crear: `block/BlockDef.java`, `block/BlockFile.java`.
- Pruebas: `block/BlockFileTest.java`.

**Interfaces:**
- Produce:
  - `record BlockDef(String id, String type, boolean enabled, int tier, Map<String, String> names, String model, String modelOn, String menu, int inputs, int outputs, boolean onePerIngredient, ConfigurationSection yaml)`. `model`, `modelOn` y `menu` son `null` si el archivo no los trae: el respaldo lo decide la Tarea 3, que sabe qué trae el jar. `yaml` es el archivo entero, para la sección de recetas.
  - `record BlockFile.Result(BlockDef def, String reason)`: uno de los dos es `null`.
  - `static BlockFile.Result BlockFile.parse(String id, ConfigurationSection y)`.
  - `static YamlConfiguration BlockFile.recipeSection(BlockDef d, double energyMultiplier, double timeMultiplier)`.
  - `static double BlockFile.multiplier(Object raw, Consumer<String> warn)`: 1.0 si no es un número finito mayor que 0.

**Reglas de `parse`, por orden y con su motivo** (el primero que falla; el bloque se omite entero):

| Motivo | Cuándo |
|---|---|
| `id` | El id no cumple `[a-z0-9_]+` |
| `type` | Falta, o no es `machine` |
| `tier` | Falta o no es un entero de 1 a 3 |
| `slots` | Falta `slots.inputs`, o `inputs` u `outputs` no son enteros de 1 a 6, o `one_per_ingredient` no es booleano |
| `name` | Existe y no es un mapa de textos |
| `model` | `model` o `model_on` existen y no son una clave `[a-z0-9_.-]+:[a-z0-9_./-]+` |
| `menu` | Existe y no cumple `[a-z0-9_]+` |
| `craft` | Existe y no es un mapa |

`enabled` vale `true` si falta; si no es booleano, motivo `enabled`. Las claves desconocidas se ignoran.

**`recipeSection`** devuelve:

```yaml
recipes:  {<id>: <craft tal cual>}            # solo si hay craft
machines: {<id>: {ticks, energy, import, recipes}}   # copiados del archivo
```

con `ticks` y `energy` multiplicados en el nivel de la máquina y en cada receta que los traiga. Un valor que no es número se copia tal cual, para que `RecipesConfig` dé su motivo de siempre.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `crusherFileParses`: el `crusher.yml` de la Tarea 6 (copiado como texto en la prueba) da `tier 2`, `inputs 3`, `outputs 6`, `onePerIngredient false` y los tres nombres.
  - `eachReasonInOrder`: un archivo por motivo de la tabla; además, `tier: 2` con `type: tank` da `type`, no `tier`.
  - `missingOptionalFieldsAreNull`: sin `model`, `model_on` ni `menu` salen `null`; sin `enabled`, `true`.
  - `recipeSectionMatchesTheOldFormat`: la sección de `crusher.yml` con multiplicadores 1.0 tiene en `machines.crusher` las mismas claves y valores que la sección `machines.crusher` del `machines.yml` de la 4A (texto copiado en la prueba).
  - `multipliersAreApplied`: `ticks: 100`, `energy: 2000` y una receta con `ticks: 50` dan, con tiempo ×1.5 y energía ×0.75, `150`, `1500` y `75`; con energía ×0.3333, `667` (hacia arriba).
  - `multiplierOutOfRangeSkipsTheRecipe`: con tiempo ×0.01, `RecipesConfig.load` con la sección da `Problem(…, "crusher/raw_iron", "ticks")` y no lanza.
  - `badMultiplierFallsBackToOne`: `0`, `-1`, `"x"`, `NaN` y `Infinity` dan 1.0 y un aviso cada uno; `2` da 2.0 sin aviso.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*BlockFileTest*'`. Esperado: no compila, faltan las clases.
- [ ] **Paso 3: implementar** `BlockDef` y `BlockFile`. Puros: sin servidor, sin archivos.
- [ ] **Paso 4: ver que pasan.** El mismo comando. Esperado: `BUILD SUCCESSFUL`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 2: La carpeta `blocks/` y `.copied`

**Archivos:**
- Crear: `block/BlockFolder.java`, `block/JarResources.java`.
- Pruebas: `block/BlockFolderTest.java`, `block/JarResourcesTest.java` (con un jar hecho en la prueba con `JarOutputStream` en `@TempDir`).

**Interfaces:**
- Consume: nada de las tareas anteriores.
- Produce:
  - `JarResources(File jar)`: `List<String> list(String prefix)` (rutas de archivos, ordenadas), `boolean has(String path)`, `InputStream open(String path)`. `static JarResources of(Plugin p)` toma el jar de `p.getClass().getProtectionDomain().getCodeSource()`.
  - `static List<String> BlockFolder.syncDefaults(File folder, JarResources jar)`: copia cada `blocks/**.yml` del jar cuyo id no está en `folder/.copied` ni existe ya en la carpeta, a la misma ruta relativa. Añade a `.copied` los ids copiados **y** los que ya existían. Devuelve los copiados.
  - `record BlockFolder.Found(String id, File file, String path)` (`path` relativo, con `/`).
  - `record BlockFolder.Scan(List<Found> files, List<Problem> problems)`, con `RecipesConfig.Problem(file, id, reason)`.
  - `static BlockFolder.Scan BlockFolder.scan(File folder)`: todos los `*.yml` de la carpeta y sus subcarpetas, ordenados por ruta. Un id repetido da `duplicate` en la segunda ruta. Un nombre que no cumple el patrón da `id`. Se ignoran los archivos que empiezan por `.`.

**`.copied`:** un id por línea, en UTF-8; las líneas vacías y las que empiezan por `#` se ignoran. Se reescribe entero, ordenado, con una cabecera de dos líneas que explica para qué sirve. Si no se puede escribir, el arranque sigue y se avisa en el log (los bloques ya están copiados; el peor caso es que vuelva uno borrado).

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `firstStartCopiesEverything`: carpeta vacía y un jar con `blocks/crusher.yml` y `blocks/sub/press.yml`: se copian los dos en su ruta y `.copied` tiene `crusher` y `press`.
  - `deletedBlockDoesNotComeBack`: con `crusher` en `.copied` y sin su archivo, no se copia.
  - `deletingCopiedRestoresAll`: sin `.copied` y sin archivos, vuelven todos.
  - `newDefaultInAnUpdateIsCopied`: `.copied` con `crusher` y el jar trae además `washer`: solo se copia `washer`.
  - `editedFileIsNeverOverwritten`: un `crusher.yml` del dueño con otro contenido sigue igual tras `syncDefaults`.
  - `sameIdInTwoFoldersIsDuplicate`: `a/crusher.yml` y `b/crusher.yml` dan uno encontrado (`a/…`) y `Problem("b/crusher.yml", "crusher", "duplicate")`.
  - `badFileNameIsReported`: `Crusher.yml` da `id`; `.hidden.yml` no sale.
  - `jarListsOnlyUnderThePrefix` y `jarHasAndOpen`.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*block*'`. Esperado: no compila.
- [ ] **Paso 3: implementar.** `java.util.jar.JarFile` y `java.nio.file.Files.walk`; nada más.
- [ ] **Paso 4: ver que pasan.** El mismo comando. Esperado: `BUILD SUCCESSFUL`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 3: El registro de bloques y su recarga

**Archivos:**
- Crear: `block/BlockRegistry.java`.
- Modificar: `recipe/RecipeLoader.java`, `Expansions.java`.
- Pruebas: `block/BlockRegistryTest.java`, `recipe/RecipeLoaderTest.java`, `ExpansionsTest.java`.

**Interfaces:**
- Consume: `BlockFile.parse`, `BlockFile.recipeSection`, `BlockFile.multiplier` (Tarea 1); `BlockFolder.syncDefaults`, `BlockFolder.scan`, `JarResources` (Tarea 2).
- Produce:
  - `interface RecipeLoader.SourceReader { ConfigurationSection read() throws IOException, InvalidConfigurationException; }`.
  - `void RecipeLoader.add(Plugin owner, String name, SourceReader reader)`. `add(Plugin, File)` pasa a delegar en esta con el lector de archivo de hoy (mismas comprobaciones de secciones). Cada entrada sigue con su última versión buena.
  - `record BlockLook(String model, String modelOn, String menu)`, ya con los respaldos aplicados.
  - `BlockRegistry(Logger log)`, solo hilo principal salvo `look`:
    - `List<BlockDef> register(Plugin owner, File folder, JarResources jar, ConfigurationSection config)`: `syncDefaults`, `scan`, `parse` de cada archivo. Devuelve los bloques **activos y válidos** que no repiten un id de otro plugin, en orden de ruta. Guarda su foto de reinicio.
    - `SourceReader recipes(String id)`: devuelve la sección de la última lectura buena **de esta recarga**; si el archivo está roto ahora, lanza `InvalidConfigurationException`, y `RecipeLoader` conserva la anterior.
    - `List<String> reload()`: vuelve a leer cada carpeta (con `owner.reloadConfig()` para los multiplicadores), aplica nombres, aspecto y recetas, y devuelve los ids con cambios que piden reiniciar: archivos nuevos o borrados, y cambios de `enabled`, `type`, `tier`, `inputs`, `outputs` u `onePerIngredient`.
    - `Optional<BlockLook> look(String id)`: lectura sin bloqueo (mapa `volatile` que se sustituye entero).
    - `ExpansionTexts texts()`: `device.<id>.name` en el idioma dado, si el archivo lo trae en ese idioma; si no, la clave.
    - `List<Problem> problems()` (los de la última lectura) y `List<Problem> check()` (lee sin aplicar nada; para `validate`).
    - `void remove(Plugin owner)`.
  - `Expansions.raw` consulta `BlockRegistry.texts()` antes que los textos de las expansiones.

**Respaldo del aspecto** (lo decide `register`/`reload` con el `JarResources` del dueño):
- `model`: el del archivo; si no, `rpgroll_utilities:<id>` si el jar trae `resourcepack/assets/rpgroll_utilities/items/<id>.json`; si no, `rpgroll_utilities:machine_generic`.
- `modelOn`: igual con `<id>_on` y `machine_generic_on`.
- `menu`: el del archivo; si no, `machine_<id>` si el jar trae `resourcepack/assets/rpgroll_utilities/font/menus/machine_<id>.json`; si no, `machine_generic`.

**Problemas:** cada uno como `Problem("<Plugin>/blocks/<ruta>", id, motivo)`. Un archivo que no es YAML válido da `yaml`. Un id que ya registró otro plugin da `duplicate`. Al arrancar y en cada recarga, cada problema sale una vez en el log como hoy los de recetas.

- [ ] **Paso 1: escribir las pruebas que fallan.** Con carpetas en `@TempDir`, un jar de prueba y un `Plugin` de Mockito.
  - `registerReturnsOnlyValidEnabled`: tres archivos (bueno, `enabled: false` y roto) dan un `BlockDef`, y un `Problem` con `yaml`.
  - `sameIdInTwoPluginsIsDuplicate`: el segundo plugin no registra `crusher` y su problema dice `duplicate`.
  - `brokenAtStartIsNotRegistered`: un archivo roto al arrancar no sale en lo que devuelve `register`, así que su tipo no existe y sus máquinas colocadas se comportan como al quitar la expansión.
  - `lookFallsBackToGeneric`: un `mixer.yml` sin modelo en un jar sin arte da `machine_generic`, `machine_generic_on` y `machine_generic`; `crusher` con su arte en el jar da los suyos; un `model:` del archivo gana a los dos.
  - `reloadAppliesNameModelAndRecipes`: cambiar `name.es`, `model` y el `amount` de una receta, `reload()` y `RecipeLoader.reload()`: `texts().raw("device.crusher.name")` en `es`, `look("crusher").model()` y `machines().of("crusher")` muestran lo nuevo. `reload()` no devuelve nada pendiente.
  - `restartOnlyChangesAreReportedNotApplied`: cambiar `tier`, poner `enabled: false`, añadir `new.yml` y borrar otro: `reload()` devuelve los cuatro ids, y `look` y la foto siguen como al arrancar.
  - `brokenFileOnReloadKeepsLastGood`: romper `crusher.yml` y recargar: siguen su nombre, su aspecto y sus recetas; el otro archivo, cambiado a la vez, sí se aplica; `problems()` tiene el `yaml`.
  - `namesFallBackPerLocale`: con solo `name.es`, en `en` `raw` devuelve la clave, y `Expansions.raw` acaba en la del lang de la expansión.
  - `RecipeLoaderTest.readerEntryKeepsLastGood`: un `SourceReader` que primero da una sección y después lanza conserva la primera.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*block*' --tests '*RecipeLoaderTest*' --tests '*ExpansionsTest*'`. Esperado: no compila.
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan.** `./gradlew :utilities:test`. Esperado: `BUILD SUCCESSFUL`, las 587 de antes más las nuevas.
- [ ] **Paso 5:** instantánea de árbol.

### Task 4: La API, el aspecto y los comandos

**Archivos:**
- Modificar: `api/UtilitiesApi.java`, `api/DeviceType.java`, `api/MachineSpec.java`, `machine/MachineType.java`, `gui/MachineMenu.java`, `device/DeviceDisplays.java`, `device/DeviceService.java`, `registry/UtilitiesItems.java`, `command/RpguAdminCommands.java`, `UtilitiesPlugin.java`, `lang/*.yml`, `command-words.yml` si hace falta.
- Pruebas: las de esas clases, y `UtilitiesPluginTest`.

**Interfaces:**
- Consume: `BlockRegistry` y `BlockLook` (Tarea 3).
- Produce:
  - `void UtilitiesApi.registerBlocks(Plugin owner)`: lee `owner.getDataFolder()/blocks` con `JarResources.of(owner)` y `owner.getConfig().getConfigurationSection("blocks")`, y registra cada máquina devuelta con su `MachineSpec` y su aspecto. Va en `onEnable`, como `registerMachine`. Además añade a `RecipeLoader` una entrada por bloque, `add(owner, "<Plugin>/blocks/<ruta>", blocks.recipes(id))`, y pide la lectura como `Expansions.recipes` (`reloadSoon`). Un archivo nuevo con el servidor en marcha no entra hasta reiniciar; uno borrado conserva sus recetas hasta reiniciar.
  - `MachineSpec(String id, int tier, int inputSlots, int outputSlots, boolean oneSlotPerIngredient)`. El constructor de 4 argumentos de la 4A sigue, con `outputSlots = 6`. `outputSlots` de 1 a 6.
  - `default String DeviceType.itemModel()`: `rpgroll_utilities:<id>`. `UtilitiesItems.create` y `DeviceDisplays.item` (cuando `model(s)` es `null`) lo usan en vez de construir la clave.
  - `MachineType(MachineSpec, EnergyConfig, Supplier<MachineRecipes>, Supplier<RecipeItems>, Consumer<DeviceView>, Supplier<BlockLook>)`. `itemModel()` y `model(PROCESSING)` salen de `look`; `String menu()` también. El constructor de 5 argumentos usa el aspecto de la 4A (`<id>`, `<id>_on`, `machine_<id>`), para `registerMachine`.
  - `MachineMenu.background(MachineType)` usa `type.menu()`.
  - `void DeviceService.redraw(Set<String> typeIds)`: pone en la cola de modelos los dispositivos cargados de esos tipos.
  - `/rpgu blocks validate` (permiso de administración, como `recipe validate`) y el método `List<String> validateBlocks()` del `Host`.
  - `/rpgu reload`, en `reloadAll`: `blocks.reload()` antes de `recipeLoader.reload()`; después, `devices.redraw` de los ids cuyo aspecto cambió; si hay ids pendientes de reinicio, `rpgu.blocks.restart_pending` con la lista, a quien recargó y al log.
  - `onPluginDisable` del dueño: `blocks.remove(owner)`.

**Textos nuevos** (en los tres idiomas): `rpgu.blocks.restart_pending` («{ids}: estos cambios se aplican al reiniciar»), `rpgu.usage_blocks`, y `rpgu.validate.block.<motivo>` para `yaml`, `id`, `type`, `tier`, `slots`, `name`, `model`, `menu`, `craft`, `enabled` y `duplicate`, con `{file}` y `{id}`.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `machineSpecKeepsTheOldConstructor`: `new MachineSpec("x", 1, 3, false).outputSlots() == 6`; `outputSlots` 0 y 7 lanzan.
  - `lookDrivesModelsAndMenu`: un `MachineType` con un `Supplier<BlockLook>` que cambia: `itemModel()`, `model(PROCESSING)` y `menu()` siguen al último valor; `model(OFF)` es `null`.
  - `itemAndDisplayUseItemModel`: un tipo con `itemModel()` propio da ese `item_model` en el ítem y en el display apagado.
  - `reloadRedrawsChangedTypesOnly`: con dos tipos cargados y solo uno con el aspecto cambiado, `redraw` recibe ese id.
  - `blocksValidateListsProblems` y `restartPendingIsSent`, en `RpguAdminCommandsTest` con un `Host` falso.
  - `registerBlocksRegistersEachMachine` en `UtilitiesPluginTest` (o en una prueba de `ApiImpl`): un plugin de prueba con dos archivos válidos deja dos tipos en el registro con su `MachineSpec`.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test`. Esperado: no compila.
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan.** `./gradlew :utilities:test`. Esperado: `BUILD SUCCESSFUL`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 5: Ranuras escondidas

**Archivos:**
- Modificar: `machine/MachineType.java`, `machine/ItemPusher.java`, `gui/MachineMenu.java`, `device/DeviceRepository.java`, `command/RpguAdminCommands.java`, `UtilitiesPlugin.java`, `lang/*.yml`.
- Pruebas: `machine/MachineTypeTest.java`, `machine/ItemPusherTest.java`, `gui/MachineMenuTest.java`, `device/DeviceRepositoryTest.java`, `command/RpguAdminCommandsTest.java`.

**Interfaces:**
- Consume: `MachineSpec.outputSlots()` (Tarea 4).
- Produce:
  - Escondidas = entradas `inputSlots..5` y salidas `6 + outputSlots..11`. El inventario sigue siendo de 18 ranuras y la base de datos guarda las 18 como hoy.
  - `MachineType`: solo inserta en `OUTPUT..OUTPUT + outputSlots`. `accepts` rechaza también las salidas escondidas.
  - `ItemPusher`: solo empuja desde las salidas visibles.
  - `MachineMenu`: enseña solo las visibles; una escondida se dibuja como el fondo, sin ítem, y no responde a clics.
  - `CompletableFuture<Integer> DeviceRepository.countHidden(String type, int inputs, int outputs)`: dispositivos de ese tipo con alguna fila de `u_device_inv` en una ranura escondida.
  - `CompletableFuture<Map<Integer, byte[]>> DeviceRepository.takeSlots(UUID id, Set<Integer> slots)`: lee y borra esas filas en una transacción y devuelve lo que había.
  - Al terminar de cargar el servidor, por cada máquina con menos de 6 entradas o salidas, `countHidden` y, si da más de 0, un aviso `rpgu.blocks.hidden_content` en el log con el tipo y la cuenta.
  - `recover`: si el tipo es una `MachineType` con ranuras escondidas, `takeSlots` **antes** de `finishRecover`; los ítems se dan al administrador (al suelo si no caben) y quedan en la auditoría (`device.admin.recover.hidden`).

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `hiddenInputsAreIgnored`: spec con 2 entradas y mineral en la ranura 3: no arranca ninguna operación.
  - `hiddenOutputsAreNotFilled`: con 1 salida llena, la máquina para con `OUTPUT_FULL` aunque las ranuras 7–11 estén vacías.
  - `hiddenOutputsAreNotPushed`: un polvo en la ranura 9 con `outputSlots = 2` no pasa al vecino.
  - `menuHidesAndBlocksHiddenSlots`: no se ve el ítem y un clic no lo saca.
  - `hiddenContentSurvivesBreakAndPlace`: romper y volver a colocar conserva la ranura 9 (las filas de la base no cambian).
  - `countHiddenCountsDevicesNotRows` y `takeSlotsIsAtomic` (SQLite en memoria, como las pruebas del repositorio que ya existen).
  - `recoverGivesHiddenContent`: el administrador recibe la máquina y el polvo de la ranura 9, y la fila ya no está.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities:test --tests '*machine*' --tests '*DeviceRepository*' --tests '*RpguAdmin*'`. Esperado: fallan las nuevas.
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan.** `./gradlew :utilities:test`. Esperado: `BUILD SUCCESSFUL`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 6: Las cinco máquinas en `blocks/`

**Archivos:**
- Crear: `utilities-machines/src/main/resources/blocks/{furnace_electric,crusher,alloy_smelter,compactor,press_industrial}.yml`, `recipes.yml` y `config.yml`.
- Modificar: `MachinesPlugin.java`, `lang/{es,en,pt_BR}.yml` (quitar `device.<id>.name` de las cinco), las pruebas del módulo.
- Borrar: `MachineCatalog.java` y `machines.yml`.

**Interfaces:**
- Consume: `UtilitiesApi.registerBlocks` (Tarea 4), `BlockFile.parse` y `BlockFile.recipeSection` (Tarea 1, en las pruebas).
- Produce: nada que usen otras tareas.

**Contenido.** Cada archivo lleva:
- Una cabecera de comentarios con las reglas de `machines.yml` de la 4A que siguen valiendo (formato de recetas, motivos, aviso de `gain`), más: qué campos se aplican con `/rpgu reload` y cuáles al reiniciar; que borrar el archivo lo quita y no vuelve con las actualizaciones; cómo recuperarlo (quitar su línea de `.copied` y reiniciar); que `/rpgu blocks validate` y `/rpgu recipe validate` enseñan los problemas; y que un modelo o un fondo nuevo necesita estar en el paquete de recursos (`srp publish`).
- `type: machine`, `tier`, `name` en los tres idiomas (los textos de hoy de `lang/*.yml`), `slots` (3 entradas, 6 salidas; `one_per_ingredient: true` solo en la fundidora), `craft` (la receta de mesa de hoy) y `ticks`, `energy`, `import` y `recipes` tal como están hoy en `machines.yml`. Sin `model` ni `menu`: el jar trae su arte.

`recipes.yml` lleva solo `recipes:` con las tres mejoras, como hoy. `config.yml` lleva `blocks: {energy-multiplier: 1.0, time-multiplier: 1.0}` con un comentario por clave.

`MachinesPlugin.onEnable`: `saveDefaultConfig()`, `registerTexts`, `api.registerBlocks(this)` y `registerRecipes(this, recipes.yml)` (copiándolo si falta).

- [ ] **Paso 1: escribir las pruebas que fallan** (o cambiar las de hoy):
  - `MachinesYmlTest`: cada prueba carga ahora la base, los cinco `blocks/*.yml` pasados por `BlockFile.parse` + `recipeSection(1.0, 1.0)` y `recipes.yml`. Siguen igual `bundledFileIsValid`, `everyMachineAndUpgradeHasARecipe`, `noLoopThroughVanillaStorageBlocks`, `oreIsNeverWorthMoreThanTwoDusts` y `machinesNeedOnlyTheBase`. `theCatalogIsTheFiveMachines` pasa a `theFolderHasTheFiveMachines`: los cinco ids, con su `tier`, sus entradas y `onePerIngredient` de hoy.
  - `sameRecipesAsBefore`: las recetas resultantes (id, entradas, salida, cantidad, ticks y energía) son las 58 de máquina y 8 de mesa de la 4A. La lista esperada va escrita en la prueba, sacada una vez de `machines.yml` antes de borrarlo.
  - `LangKeysTest.namesExistInAllLocales` pasa a mirar el `name` de cada archivo en `es`, `en` y `pt_BR`.
  - `MachinesPackTest` toma los ids de la carpeta `blocks/` en vez de `MachineCatalog`.
  - `everyFileExplainsCopied`: cada archivo nombra `.copied` en su cabecera.
- [ ] **Paso 2: ver que fallan.** `./gradlew :utilities-machines:test`. Esperado: fallan porque no existe `blocks/`.
- [ ] **Paso 3: implementar**: crear los archivos, cambiar `MachinesPlugin` y borrar `MachineCatalog.java` y `machines.yml`.
- [ ] **Paso 4: ver que pasan.** `./gradlew :utilities:test :utilities-machines:test`. Esperado: `BUILD SUCCESSFUL`.
- [ ] **Paso 5:** instantánea de árbol.

### Task 7: Modelo y fondo genéricos

**Archivos:**
- Crear: `utilities/art/fase4b/generico.py` (con `utilities-machines/art/maquinas.py` como modelo) y sus salidas en `utilities/src/main/resources/resourcepack/` (`items/`, `models/item/` y `textures/item/` de `machine_generic` y `machine_generic_on`).
- Modificar: `utilities/art/fase3/fondos.py` (fondo `machine_generic`, en la base), `ResourcePackTest`.
- Vistas previas: `E:\Dev\RPGRoll\docs\utilities\arte\fase4b\`, sin commit.

**Estilo:** el steampunk de la 4A, neutro: carcasa de hierro y cobre sin silueta de ninguna máquina, una ventana gris apagada y, encendida, una luz ámbar. Tapa toda la rejilla `WAXED_COPPER_GRATE`, con los cuatro lados iguales. El fondo `machine_generic` es de la familia «forja», con la banda en gris y la misma distribución que los de la 4A.

- [ ] **Paso 1:** pruebas en `ResourcePackTest`: existen `machine_generic` y `machine_generic_on` (definición, modelo y texturas), el fondo `machine_generic` y su fuente, y ninguno choca con una ruta del pack de Machines. Ver que fallan.
- [ ] **Paso 2:** generar el modelo, las texturas y el fondo.
- [ ] **Paso 3:** ver que pasan las pruebas de los dos módulos y mirar los PNG.
- [ ] **Paso 4:** enviar las vistas a Sack con `SendUserFile`. **No se compila ningún jar hasta que apruebe el arte.**
- [ ] **Paso 5:** instantánea de árbol.

### Task 8: Pruebas completas, banco y documentos

**Archivos:** en `docs/utilities/`, `FEATURES.md`, `ARCHITECTURE.md`, `BALANCE.md` (las tablas de la 4A citan `blocks/<id>.yml`), `SECURITY.md`, `QA.md`, `DEVELOPMENT_STATUS.md` y `CHANGELOG.md`. En el diseño de la 4B, nada salvo erratas.

- [ ] **Paso 1:** correr `./gradlew :utilities:test :utilities-machines:test`. Esperado: 0 fallos.
- [ ] **Paso 2: pedir permiso a Sack** para compilar los dos jars de desarrollo (`-Prpgroll.dev=true`), ponerlos en `utilities-qa-f4` y reiniciarlo. Leer antes `E:\Dev\scratchpad\utilities-qa-f4-20261202\CONTINUAR.md` y guardar los jars y la carpeta de Machines anteriores. El `machines.yml` viejo del banco se deja donde está: el plugin ya no lo lee.
- [ ] **Paso 3: banco, arranque.** Aparece `plugins/RPGRoll-Utilities-Machines/blocks/` con los cinco archivos y `.copied`. Las máquinas colocadas en la 4A siguen funcionando con su contenido: la cadena del anillo produce y RPGRoll-Recipes enseña las mismas 172 recetas de la fuente `RPGRoll-Utilities`.
- [ ] **Paso 4: banco, el dueño edita** (por RCON y con bots en 26.1.2):
  - Cambiar el nombre, el `amount` de una receta y `ticks` de la trituradora, y `/rpgu reload`: se aplica sin reiniciar.
  - Cambiar `tier` y `slots.inputs`, y `/rpgu reload`: avisa de reinicio y no lo aplica; al reiniciar, sí.
  - Copiar `crusher.yml` como `crusher_mk2.yml`, con otro nombre y otras recetas, y reiniciar: existe, se da con `/rpgu give`, usa el modelo y el fondo genéricos y procesa.
  - Borrar `compactor.yml`, reiniciar dos veces y cambiar el jar por otro igual: no vuelve. Las compactadoras colocadas se quedan quietas con su contenido; `/rpgu machine recover` las entrega. Quitar su línea de `.copied` y reiniciar: vuelve, y las colocadas funcionan.
  - Romper `alloy_smelter.yml` con el servidor en marcha y `/rpgu reload`: sigue funcionando con lo de antes, y `/rpgu blocks validate` lo cita.
  - Bajar las entradas de una trituradora con mineral en la ranura 3 y reiniciar: el log avisa de contenido escondido, la ranura no se ve y no se procesa; subirlas y reiniciar: vuelve; bajarlas otra vez y `recover`: lo entrega.
  - `time-multiplier: 2.0` y `/rpgu reload`: una operación de la trituradora tarda 200 ticks. `energy-multiplier: 0` avisa y vale 1.0.
- [ ] **Paso 5: rendimiento.** Arranque con 40 archivos de bloque (copias de los cinco) y la carga de referencia: anotar el tiempo de `registerBlocks` y de `/rpgu reload`. Objetivo: menos de 200 ms cada uno.
- [ ] **Paso 6: cliente** (con permiso de Sack para usar su cliente): `crusher_mk2` con el modelo y el fondo genéricos, apagada y encendida, y una máquina de la 4A con su arte de siempre tras `srp publish`.
- [ ] **Paso 7:** limpiar el banco (devolverle los jars de la 4A si Sack no quiere dejar los nuevos) y actualizar los documentos con los resultados reales, también lo que no se probó. `DEVELOPMENT_STATUS.md` añade la 4B-1 y deja la 4B-2 como siguiente.
- [ ] **Paso 8:** revisión final de toda la rama y, después, preguntar a Sack cómo integrarla.

## Criterios de aceptación

| Criterio del diseño (§5.1 y §8.1) | Cómo se comprueba |
|---|---|
| Un archivo por bloque; añadir es copiar y quitar es borrar o `enabled: false` | Tareas 2, 3 y 6; banco, Tarea 8, paso 4 |
| Una actualización no devuelve un bloque borrado | `deletedBlockDoesNotComeBack` (Tarea 2); banco |
| Un archivo roto no tumba los demás ni el arranque | `registerReturnsOnlyValidEnabled`, `brokenFileOnReloadKeepsLastGood` (Tarea 3); banco |
| Reload frente a reinicio | `reloadAppliesNameModelAndRecipes`, `restartOnlyChangesAreReportedNotApplied` (Tarea 3) |
| Multiplicadores globales | Tarea 1; banco |
| Reducir ranuras no pierde nada | Tarea 5; banco |
| La 4A funciona igual desde archivos | `sameRecipesAsBefore` (Tarea 6); banco, paso 3 |
| En la API solo se añade | `machineSpecKeepsTheOldConstructor` (Tarea 4) y que compile Machines sin cambios en sus llamadas a la API de la 4A |

## Fuera de esta parte

- Los fluidos, el tanque, la bomba, las salidas con probabilidad, las ocho máquinas y los generadores (4B-2). También los campos `fluids` y los tipos `tank` y `pump`.
- Pasar a YAML los dispositivos de la base (parte pequeña después de la 4B-2).
- Las piezas móviles de las máquinas encendidas.
- El jar de venta, la tienda y el despliegue en main.
