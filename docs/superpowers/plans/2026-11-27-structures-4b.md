# RPGRoll-Structures plan 4b — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Cerrar RPGRoll-Structures: pilotos de estado en las tres mesas, API pública con sus 7 eventos, editor de admin (crear, importar, exportar, editar y publicar), docs y QA final. Sale como 1.3.0. Bedrock queda fuera por decisión de Sack (2026-11-27).

**Architecture:** Todo dentro del módulo `structures` (paquetes existentes). Los pilotos son una sola definición de ítem por nivel con `minecraft:select` sobre `custom_model_data` (7 casos), y el display pone la cadena del estado. Los eventos pasan por una interfaz `EventSink` que los servicios reciben por constructor, para probar sin servidor. El editor escribe `.nbt` con el `StructureManager` de Paper y un YAML borrador (`draft: true`) que el catálogo no ofrece hasta publicarlo.

**Tech Stack:** Paper API 26.1.2, Java 25, Gradle `--offline`, JUnit 5 + Mockito, skill `minecraft-models` (Python) para los modelos.

**Spec:** `docs/superpowers/specs/2026-11-23-sackstructures-design.md` (§6 estados y piloto, §7 menús de admin, §13 comandos, §15 API, §17 pruebas; el `.mcpack` de §8 y el «jugador Bedrock» de §17 quedan fuera) y `docs/superpowers/specs/2026-11-26-structures-4a-design.md` («Qué no entra»).

## Global Constraints

- Compila contra `paper-api:26.1.2.build.74-stable` y Java 25; `api-version` 26.1.
- Preguntar a Sack antes de compilar jars (`gradlew test` sí). Pruebas: `./gradlew --offline :structures:test` desde `E:\Dev\RPGRoll`.
- Sin Bedrock: ni pack, ni mappings de Geyser, ni pruebas con jugador Bedrock (Sack, 2026-11-27).
- «Nada de bloques alrededor ni más de un ItemDisplay por mesa» (spec §6).
- Eventos: «cada uno documenta si es cancelable y en qué hilo se lanza (todos en el principal)» (spec §15).
- Antes de usar una API externa (WorldEdit), leer su documentación vigente; acceso por reflexión como `protect/WorldGuardApi.java`, sin dependencia de compilación.
- Textos nuevos en `lang/es.yml`, `en.yml`, `pt_BR.yml`.
- No tocar los cambios sin commit de otras sesiones en `common/` (`Protection.java`, `ProtectionProviders.java`, `BlockPermissionEvent.java`, `VaultEconomy.java`, `PendingRewardMoney.java`) ni el arreglo de `traps/` sin commit. Trabajar en un worktree desde `main` (4c721c3d o posterior).
- Commit, push, tienda, precio, quitar «acceso anticipado» y despliegue en main: decisión de Sack.

## Review Focus

- Un evento cancelado a mitad (depósito, mejora, inicio de obra) no debe dejar ítems quitados, dinero cobrado ni estado cambiado.
- Un admin que pone un modelo propio en `workbench.yml` (sin variantes) no debe ver un cubo morado: el piloto cae al modelo base.
- `/structuresadmin create` con una selección enorme o en otro mundo debe negarse con motivo antes de leer bloques.
- Un borrador (`draft: true`) nunca aparece en el catálogo de jugadores ni se puede construir, aunque esté bien formado.
- Exportar e importar el mismo zip en otro servidor debe dar la misma estructura (YAML y esquemático) sin pisar una existente con el mismo id.

---

### Task 1: Pilotos de estado en las tres mesas

**Files:**
- Modify: `structures/models/mesas.py` (pieza `pilot` por nivel y 7 variantes)
- Create: `structures/models/pilotos.py` (escribe las 3 definiciones de ítem con `select`)
- Create: `structures/src/main/java/com/sack/rpgroll/structures/workbench/BenchPilots.java`
- Modify: `structures/src/main/java/com/sack/rpgroll/structures/workbench/WorkbenchDisplay.java`
- Modify: `structures/src/main/java/com/sack/rpgroll/structures/StructuresPlugin.java` (tarea cada 20 ticks)
- Test: `structures/src/test/java/com/sack/rpgroll/structures/workbench/BenchPilotsTest.java`, `BundledModelsTest.java` (ampliar)

**Interfaces:**
- Produces: `BenchPilots.key(WorkbenchState s) -> String` (nombre en minúsculas: `idle`, `waiting_materials`, `ready`, `building`, `paused`, `completed`, `error`); `BenchPilots.tick()`; `WorkbenchDisplay.setState(WorkbenchRecord r, WorkbenchState s)`.

- [ ] **Step 1: Pruebas que fallan.** `BenchPilotsTest`: `key` da las 7 cadenas de arriba; `tick()` llama a `setState` solo cuando el estado de una mesa cargada cambia (dos ticks seguidos sin cambio = una sola llamada; mesa que pasa de `READY` a `BUILDING` = segunda llamada). `BenchPilots` recibe por constructor `Supplier<Collection<WorkbenchRecord>> loaded`, `Function<UUID, WorkbenchState> state` y `BiConsumer<WorkbenchRecord, WorkbenchState> show`. `BundledModelsTest.pilotsCoverEveryState`: cada `items/workbench/<nivel>.json` es `minecraft:select` con `property: minecraft:custom_model_data`, 7 `cases` con las cadenas de `key`, y cada modelo citado existe en `models/item/workbench/<nivel>/<estado>.json`; el `fallback` es el modelo base.
- [ ] **Step 2:** `./gradlew --offline :structures:test --tests '*BenchPilotsTest*' --tests '*BundledModelsTest*'` → FAIL (clase y archivos no existen).
- [ ] **Step 3: Modelos.** En `mesas.py`, cada nivel gana una pieza `pilot` (Constructor: farol pequeño en la esquina delantera derecha; Ingeniero: la `lamp` actual; Arquitecto: el `crystal` actual) y una función `variants(tier)` que devuelve 7 `Item('workbench/<nivel>/<estado>', ...)` cambiando solo el material del piloto. Colores: idle gris apagado, waiting_materials ámbar, ready verde, building azul con `pulse=True`, paused naranja, completed blanco, error rojo con `pulse=True`. `pilotos.py` sobrescribe tras el build las 3 definiciones `items/workbench/<nivel>.json` con el `select` (fallback = `rpgroll_structures:item/workbench/<nivel>`). Copiar la salida al pack embebido como en 1.0.1.
- [ ] **Step 4: Código.** `WorkbenchDisplay.setState` busca el display de la mesa (`nearby`) y le pone `CustomModelDataComponent` con `strings = [BenchPilots.key(s)]`; sin display (sin modelo) no hace nada. `show()` arranca con el estado actual. `BenchPilots` guarda el último estado mostrado por mesa (`Map<UUID, WorkbenchState>`) y olvida las mesas que ya no están cargadas. En `StructuresPlugin`, `runTaskTimer(..., 20, 20)` con `projects::benchState`.
- [ ] **Step 5:** misma orden → PASS; luego `./gradlew --offline :structures:test` → todo verde.
- [ ] **Step 6: Commit** `Structures: piloto de la mesa según el estado de la obra`.

### Task 2: API pública y sus 7 eventos

**Files:**
- Create: `structures/src/main/java/com/sack/rpgroll/structures/api/StructuresApi.java`, `api/EventSink.java`, `api/event/StructurePreviewEvent.java`, `StructureBuildStartEvent.java`, `StructureBuildProgressEvent.java`, `StructureBuildCompleteEvent.java`, `StructureBuildCancelEvent.java`, `StructureMaterialsDepositEvent.java`, `WorkbenchUpgradeEvent.java`
- Create: `structures/src/main/java/com/sack/rpgroll/structures/api/StructuresApiImpl.java`
- Modify: `preview/PreviewService.java` (`start`), `build/ConstructionEngine.java` (`start`/`resume`, avance por ciclo, `COMPLETED`), `deposit/ReturnService.java` (`cancel`), `deposit/DepositService.java` (`deposit`), `workbench/WorkbenchService.java` (`upgrade`), `StructuresPlugin.java` (registro en `ServicesManager`, prioridad `Normal`)
- Test: `structures/src/test/java/com/sack/rpgroll/structures/api/EventsTest.java`, `StructuresApiImplTest.java`

**Interfaces:**
- Produces: `interface EventSink { boolean fire(org.bukkit.event.Event e); }` (true = sigue; false = cancelado). De fábrica `e -> { Bukkit.getPluginManager().callEvent(e); return !(e instanceof Cancellable c && c.isCancelled()); }`.
- Produces: `StructuresApi` con `String VERSION = "1.0.0"`, `List<StructureDefinition> structures()`, `Optional<StructureDefinition> structure(String id)`, `List<String> categories()`, `Optional<Project> project(UUID bench)`, `double progress(UUID projectId)` (0..1), `List<String> missing(Player p, String structureId)` (motivos de requisitos sin cumplir: nivel, permiso, mundo; vacío = puede), `void registerMaterialProvider(MaterialProvider p)`, `void registerModule(StructureModule m)`.
- Eventos (todos en el hilo principal; `getHandlerList` estático): Preview (cancelable; jugador, estructura, mesa), BuildStart (cancelable; jugador o null, proyecto), BuildProgress (no; proyecto, colocados, total), BuildComplete (no; proyecto, `BuiltStructure`), BuildCancel (cancelable; jugador, proyecto, porcentaje de devolución), MaterialsDeposit (cancelable; jugador, proyecto, mapa material→cantidad que se va a quitar), WorkbenchUpgrade (cancelable; jugador, mesa, nivel de y a).

- [ ] **Step 1: Pruebas que fallan.** `EventsTest` con un `EventSink` falso que cancela el evento de cada caso:
  - depósito cancelado: inventario del jugador y depósito del proyecto sin cambios, ningún movimiento en el libro;
  - inicio cancelado: el proyecto sigue en `READY`;
  - mejora cancelada: la mesa sigue en su nivel y no se cobra nada;
  - cancelación de obra cancelada: el proyecto sigue en su estado y no se devuelve nada;
  - vista previa cancelada: no hay sesión (`session(p)` vacío);
  - Progress y Complete se lanzan una vez por ciclo y una vez al terminar (cuenta del sink).
  `StructuresApiImplTest`: `missing` da el motivo de nivel con una mesa de nivel 1 y estructura de nivel 2; `structures()` no incluye borradores (ver Task 3).
- [ ] **Step 2:** `--tests '*EventsTest*' --tests '*StructuresApiImplTest*'` → FAIL (no existen).
- [ ] **Step 3:** Crear los eventos y `EventSink`; inyectar el sink en los cinco servicios (constructor nuevo que encadena desde el actual con el sink de fábrica, para no romper las llamadas existentes). Cada evento cancelable se lanza ANTES de quitar, cobrar o cambiar estado; Progress y Complete después. `StructuresApiImpl` delega en `StructureRegistry`, `CategorySettings`, `ProjectService`, `MaterialRegistry` y `ModuleRegistry` (los registros por API sobreviven a `/structuresadmin reload`).
- [ ] **Step 4:** → PASS; suite entera verde.
- [ ] **Step 5: Commit** `Structures: API pública 1.0.0 con 7 eventos`.

Ruling de este plan (Sack puede corregirlo): la API no crea proyectos ni añade materiales (§15 lo nombra). Crear y depositar fuera de la mesa saltaría el bloqueo por jugador y el libro de movimientos; se deja para cuando un plugin real lo necesite.

### Task 3: Editor de admin — crear, importar, exportar y publicar

**Files:**
- Create: `structures/src/main/java/com/sack/rpgroll/structures/editor/MaterialEstimator.java`, `editor/StructureWriter.java`, `editor/SelectionSource.java` (WorldEdit por reflexión), `editor/Exporter.java`
- Modify: `catalog/StructureLoader.java` (lee `draft`), `catalog/StructureDefinition.java` (componente `boolean draft`, overload que encadena `false`), `command/StructuresAdminCommand.java` (`create`, `import`, `export`, `publish`), lang ×3, `plugin.yml` (permisos `rpgrollstructures.admin.create`)
- Test: `structures/src/test/java/com/sack/rpgroll/structures/editor/MaterialEstimatorTest.java`, `StructureWriterTest.java`, `ExporterTest.java`, `catalog/StructureLoaderTest.java` (ampliar)

**Interfaces:**
- Produces: `MaterialEstimator.estimate(List<BlockData> blocks) -> LinkedHashMap<String,Integer>` (id de ítem → cantidad, de mayor a menor); `StructureWriter.draft(String id, String schematicFile, Map<String,Integer> materials, int tier, String category) -> YamlConfiguration` y `StructureWriter.publish(File yml)`; `Exporter.export(File structuresDir, File schematicsDir, String id, File out)` y `Exporter.importZip(File zip, File structuresDir, File schematicsDir) -> String id`.
- Consumes: `WorkbenchSettings` (tamaño máximo por nivel), `CategorySettings`.

- [ ] **Step 1: Pruebas que fallan.**
  - `MaterialEstimatorTest`: puerta (2 mitades) cuenta 1 `oak_door`; cama (2 partes) 1 `red_bed`; `wall_torch` → `torch`; agua fuente → `water_bucket`, agua que corre → nada; aire, `cave_air`, `structure_void` y `barrier` → nada; losa doble `type=double` → 2 losas; bloques sin ítem (`fire`, `piston_head`) → nada.
  - `StructureWriterTest`: el borrador escrito vuelve a cargar con `StructureLoader` sin problemas, con `draft == true`, `tier` y materiales iguales; `publish` deja `draft: false` sin tocar el resto del archivo.
  - `StructureLoaderTest.draftIsLoadedButNotOffered`: el borrador sale en `result.valid()` con `draft()` y el registro de catálogo lo filtra (método `StructureRegistry.offered()`).
  - `ExporterTest`: exportar e importar da los mismos bytes de YAML y esquemático; importar un id que ya existe lanza `IllegalStateException` con el id y no escribe nada; un zip con rutas `../` se rechaza.
- [ ] **Step 2:** → FAIL.
- [ ] **Step 3: Implementar.**
  - `create <id>`: la selección sale de WorldEdit (`SelectionSource.of(player)`: sesión del jugador, región cúbica, mismo mundo); sin WorldEdit o sin selección, motivo y fin. Se niega antes de leer bloques si la caja supera el nivel 3 de `workbench.yml`. Escribe `schematics/<id>.nbt` con `Bukkit.getStructureManager().createStructure()`, `fill(min, max, false)` y `saveStructure(file, structure)`, y `structures/<id>.yml` con `StructureWriter.draft` (nivel = el menor cuyo tamaño máximo la contiene; categoría = la primera de `categories.yml`). No pisa un id existente.
  - `import <archivo>`: zip de `plugins/RPGRoll-Structures/import/` (de `export`) o `.nbt`/`.schem` suelto (crea borrador como `create`).
  - `export <id>`: `exports/<id>.zip` con el YAML y el esquemático.
  - `publish <id>`: `StructureWriter.publish` + recarga del catálogo; antes valida y, si hay problemas, los lista y no publica.
- [ ] **Step 4:** → PASS; suite verde.
- [ ] **Step 5: Commit** `Structures: editor de admin (crear, importar, exportar y publicar)`.

### Task 4: Editor de admin — menús Forja

**Files:**
- Create: `structures/src/main/java/com/sack/rpgroll/structures/gui/admin/AdminListMenu.java`, `AdminEditMenu.java`, `AdminMaterialsMenu.java`
- Modify: `structures/models/fondos.py` (3 fondos Forja: `admin_lista`, `admin_editor`, `admin_materiales`), `command/StructuresAdminCommand.java` (`edit [id]`), `gui/StructuresMenus.java` (layouts nuevos), lang ×3
- Test: `structures/src/test/java/com/sack/rpgroll/structures/gui/MenuLayoutTableTest.java` (ampliar), `BundledModelsTest` (los 3 fondos están en el pack)

**Interfaces:**
- Consumes: `StructureWriter`, `StructureRegistry`, `CategorySettings`, `WorkbenchSettings`.
- Produces: `AdminEditMenu(Player, StructuresPlugin, String id)`. Campos editables (spec §7): nombre (es/en/pt por chat), categoría (ciclar), nivel (1-3), materiales (submenú: más/menos 1 y 16, quitar, añadir el ítem de la mano), tiempo (`blocks-per-cycle`, `ticks-per-cycle`), modo (`instant`/`progressive`), orden (`bottom_up`, `layers`, `center_out`), permiso, coste (`money`), módulo (ninguno/`farm`/`mob_farm`/`parcel`), y los botones Validar y Publicar.

- [ ] **Step 1: Pruebas que fallan.** `MenuLayoutTableTest.adminMenusUseForja`: los 3 menús de admin piden el fondo de su id; `BundledModelsTest.adminBackgroundsShip`: existen `font/menus/admin_lista.json`, `admin_editor.json` y `admin_materiales.json` con su textura.
- [ ] **Step 2:** → FAIL.
- [ ] **Step 3:** Generar los 3 fondos con la familia `forja` de `menus_jugador.py` desde `fondos.py`; menús con `MenuSkin` del módulo. Cada cambio se guarda en el YAML al momento (`StructureWriter`) y marca el catálogo para recargar al cerrar. Lista: todas las estructuras, borradores primero con su marca.
- [ ] **Step 4:** → PASS; suite verde.
- [ ] **Step 5: Commit** `Structures: menús Forja del editor de admin`.

### Task 5: Versión 1.3.0, docs y QA final

**Files:**
- Modify: `structures/build.gradle.kts` y `plugin.yml` (1.3.0), `structures/QA-fase1-2.md` (sección «Plan 4b»), `README.txt` de `structures/` (editor y API)
- Docs (repo RPGRollDocs): página de Structures — jugadores (las 5 estructuras, pilotos), admins (editor, comandos, `draft`), API (versión, métodos, eventos con cancelable e hilo), compatibilidad (WorldEdit opcional; Bedrock sin soporte), limitaciones.

- [ ] **Step 1:** suite entera → verde; anotar el número.
- [ ] **Step 2: Jar de desarrollo y banco** (pedir permiso a Sack para compilar). En `structures-qa` con bots y el cliente de Sack, los casos de la spec §17 que faltan: inventario lleno, desconexión al depositar, reinicio a mitad de obra, cancelación, sin permisos, schematic inválido, bloques no compatibles, obras simultáneas, mesa rota, chunk descargado, fallo de base de datos, dependencias ausentes; los 7 colores del piloto vistos en el cliente; `create`/`edit`/`publish`/`export`/`import` de punta a punta; MSPT con una estructura de 64×96×64 en obra progresiva (anotar antes y durante). Lo que no se pueda probar, a la guía.
- [ ] **Step 3:** escribir resultados en `QA-fase1-2.md` y la página de docs (sin publicar).
- [ ] **Step 4: Commit** `Structures 1.3.0: QA final y docs`.

Después (decisión de Sack, fuera del plan): jars de tienda sin `-Prpgroll.dev`, versión 1.3.0 en la tienda con notas, quitar «acceso anticipado», precio, publicar docs y desplegar en main con `srp publish`.
