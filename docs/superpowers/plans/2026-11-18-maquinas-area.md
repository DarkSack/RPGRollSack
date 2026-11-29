# Máquinas de área (Pescadora, Granja, Leñadora) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Tres máquinas nuevas en RPGRoll-Machines que trabajan solas en un área del claim de su dueño: Pescadora, Granja y Leñadora, con mejoras, menú Forja dibujado, modelo 3D, receta y `give`.

**Architecture:** Paquete nuevo `machines/area` con una base común (máquina, guardado, servicio, listener, trabajador, menús) y un `AreaKind` por máquina que solo aporta su trabajo por acción. La Cantera **no se toca**: sigue con su código y su `quarries.yml`/`data/quarries.yml` (ver Ruling 1). La pesca de RPGRoll-Fishing entra por un servicio nuevo de la Lib (`CatchSource`), como `RecipeSource`.

**Tech Stack:** Paper 26.1.2 (Java 25), JUnit 5, Gradle; Python + Pillow (`infra/maquinas/menus.py`) y la skill minecraft-models (`modelos.py`) para el pack.

**Spec:** `docs/superpowers/specs/2026-11-17-maquinas-forja-design.md` (secciones 3-5).

## Global Constraints

- Preguntar a Sack antes de compilar jars y antes de desplegar; producción solo con 0 jugadores y su OK. Sin commits ni push.
- Machines se vende: todo lo del pack de Sackito va apagado de fábrica (`item-model: ""`, `frame.enabled: false`, `menu.pack: ""`) y se enciende en la config de producción.
- Las canteras de producción no pierden sitio, mejoras ni búfer.
- Sin el pack, los menús se ven como hoy (cristales y materiales vanilla, título de texto).
- Solo trabajan con el dueño conectado, con el chunk cargado (nunca cargan chunks) y dentro del claim del dueño si `require-claim`.
- Rompen y plantan en nombre del dueño con `MachineBreakEvent` (protecciones y CoreProtect lo ven como suyo).
- Textos en es, en y pt_BR. Solo Java.
- `max-per-player` por tipo, en el fichero de cada máquina.

## Rulings de diseño (para Sack)

1. **La Cantera no pasa a la base común.** El spec dice «la Cantera pasa a ser un tipo más»; refactorizarla obliga a migrar `data/quarries.yml` de producción y a rehacer su trabajador (columnas, autofundido, filtro). El riesgo cae justo en el fracaso que el spec prohíbe (perder canteras pagadas). Las nuevas usan la base; la Cantera queda igual. Coste si es un error: unas 600 líneas parecidas entre `quarry/` y `area/`; se puede migrar más adelante con calma.
2. **Leñadora replanta gratis** un brote del tipo del tronco. Los troncos no sueltan brotes (salen de las hojas); sin esto, la Leñadora sin la mejora «hojas» no podría replantar nunca. La mejora «hojas» añade los drops de las hojas (brotes, manzanas, palos).
3. **Pesca vanilla con tabla propia** en `fishers.yml` (pez 85 %, basura 10 %, tesoro 5 %, ajustados por «suerte» como en vanilla). La tabla de botín de pesca de Bukkit pide anzuelo y herramienta en el contexto y falla sin ellos.
4. **Un árbol natural es el que tiene hojas no persistentes pegadas.** Así la Leñadora no tala casas de troncos (las hojas puestas a mano son persistentes).

## Review Focus

1. Romper la máquina con el búfer lleno: el búfer cae al suelo y el ítem conserva sus mejoras.
2. Recargar (`/machines reload`) con máquinas de área funcionando: siguen en su sitio y con su estado.
3. Un `fishers.yml` sin la sección `rpgroll-fishing` o sin RPGRoll-Fishing instalado: solo pesca vanilla, sin errores.
4. Árboles que salen del área o del claim: no se tala nada fuera del cuadrado.
5. Una máquina de área cuyo bloque desaparece sin evento (WorldEdit): se olvida y suelta el búfer, como la Cantera.

---

### Task 1: Servicio de capturas en la Lib + implementación en Fishing

**Files:**
- Create: `common/src/main/java/com/sack/rpgroll/common/fishing/CatchSource.java`
- Create: `fishing/src/main/java/com/sack/rpgroll/fishing/integration/MachineCatchSource.java`
- Modify: `fishing/src/main/java/com/sack/rpgroll/fishing/FishingPlugin.java` (registrar tras `FishingAPI.init`)
- Test: `fishing/src/test/java/com/sack/rpgroll/fishing/integration/MachineCatchSourceTest.java`

**Interfaces:**
- Produces: `interface CatchSource { Optional<ItemStack> roll(Player owner, Location water, int maxQuality); static void register(Plugin, CatchSource); static Optional<CatchSource> get(); }` — `maxQuality` es el ordinal más alto permitido (0 = común). Devuelve vacío si la tirada no da un pez (tesoro o basura de Fishing no cuentan).
- Produces: `MachineCatchSource.clamp(CatchQuality q, int max) -> CatchQuality` y `MachineCatchSource.price(double price, CatchQuality from, CatchQuality to) -> double`.

- [ ] Test: `clamp(MASTERWORK, 2) == EXCELLENT`, `clamp(GOOD, 2) == GOOD`, `clamp(GOOD, -1) == COMMON`; `price(30.0, MASTERWORK, EXCELLENT) == 30.0 / 3.0 * 1.7` (±1e-9).
- [ ] Run `gradlew :fishing:test --tests *MachineCatchSourceTest*` → FAIL (no existe).
- [ ] Implement: `roll` usa `FishingCatchEngine.resolveCatch(owner, water, FishingRod.defaultRod(), null)`; si es FISH, rehace el `CatchResult.fish` con la calidad recortada y el precio ajustado, y devuelve `FishingItemFactory.createCatchItem(result, lang)`.
- [ ] Run el test → PASS; `gradlew :common:test :fishing:test` → verde.

### Task 2: Base común de máquinas de área

**Files (todos en `machines/src/main/java/com/sack/rpgroll/machines/area/`):**
- `AreaSettings.java` — record con lo común de cada fichero: `enabled, disabledWorlds, block, itemModel, frame, frameModel, frameScale, menu (QuarrySettings.Menu), maxPerPlayer, requireClaim, actionsPerTick, scansPerTick, Map<String, QuarrySettings.Track> upgrades (en el orden del tipo), QuarrySettings.Recipe recipe, ConfigurationSection extra (raíz del fichero)`. `static AreaSettings from(FileConfiguration, String file, List<String> upgradeIds, Consumer<String> warn)`; `Track track(String id)`; `boolean allowed(String world)`.
- `AreaMachine.java` — `kind, world, x, y, z, owner, ownerName, Map<String,Integer> levels, enabled, List<ItemStack> buffer, double credit, AreaStatus status, int gauge (0..8), int cursor`; `key()` = `Displays.key` en forma de texto; `level(id)`, `level(id, n)`.
- `AreaStatus.java` — `WORKING, IDLE, OFF, NO_OWNER, NO_CHEST, NO_CLAIM, FULL, WAITING_CHUNK, NO_WATER`.
- `AreaKind.java` — interfaz: `String id()` (`fisher|farm|lumber`), `String file()`, `String art()` (`pescadora|granja|lenadora`), `List<String> upgrades()`, `AreaSettings settings()`, `void settings(AreaSettings)`, `int side(AreaMachine)` (lado del cuadrado que se pide en claim), `String placeProblem(Block)` (clave de idioma o null), `int work(AreaMachine, Block machine, Player owner, int budget, AreaContext ctx)` (acciones gastadas), `List<Component> lore(AreaMachine, LangManager)` (líneas extra de estado en el menú).
- `AreaContext.java` — lo que un tipo necesita del común: `List<ItemStack> breakAs(Player owner, Block target, ItemStack tool)` (lanza `MachineBreakEvent`, recoge drops y `ItemSpawnEvent` cercanos, deja el bloque en aire; lista vacía y bloque intacto si se cancela), `Random random()`.
- `AreaStore.java` — `data/machines.yml`, `machines.m<i>` con `kind, world, x, y, z, owner, owner-name, levels {id: n}, enabled, buffer [Base64]`; guarda a `.tmp` y `move`, como `QuarryStore`. `load()`, `save(boolean force)`, `dirty()`, `add`, `remove`, `at(key)`, `all()`, `count(UUID owner, String kind)`.
- `AreaService.java` — kinds por id; `at(Block)`, `kind(String)`, `kind(ItemStack)` (PDC `area-kind`), `item(AreaKind, AreaMachine from, int amount)` (niveles en PDC `area-<kind>-<upgrade>`), `copyUpgrades(ItemStack, AreaMachine)`, `areaAllowed(AreaMachine, World, int side)`, `output(Block)` (cofre, barril, shulker o tolva pegados), `flush(AreaMachine, Inventory) -> boolean`, `spill(AreaMachine, Location)`, `refreshFrame(Block, AreaKind)`, `removeFrame(Block)`, `registerRecipes()`, `unregisterRecipes()`.
- `AreaListener.java` — igual que `QuarryListener` (poner/comprobar, abrir, romper, explosiones y pistones) para todos los tipos; permiso `rpgroll.machines.<kind>.use`; límite por tipo; `kind.placeProblem(block)`.
- `AreaWorker.java` — `Runnable` + `Listener`: por tipo, presupuesto `actionsPerTick`; por máquina: chunk cargado, bloque presente (si no, spill y olvido), encendida, dueño conectado, salida, flush, crédito `+= speed / 20` con tope `max(1, speed)`, claim; luego `kind.work`. Recoge `ItemSpawnEvent` para `breakAs`.
- `AreaMenu.java` (36 casillas: máquina 13, mejoras 19, encendido 22, salida 23, indicador 25; fondo `<art>`, indicador modelo `<art>_indicador_<0..8>`) y `AreaUpgradesMenu.java` (fila por mejora, niveles 1-5 en casillas 3-7, atrás en 8; fondo `<art>_mejoras`).
- Modify: `MachinesPlugin.java` (crear, registrar, recargar, guardar cada 10 s y al apagar), `MachinesCommand.java` (`give <jugador> fisher|farm|lumber [cantidad]`, `info` sobre una máquina de área), `plugin.yml` (permisos `fisher.use`, `farm.use`, `lumber.use`, default true), `lang/{es,en,pt_BR}.yml` (sección `area:`).
- Test: `machines/src/test/java/com/sack/rpgroll/machines/AreaTest.java`

**Interfaces:**
- Consumes: `QuarrySettings.Track/Step/Recipe/Menu`, `Claims.owns`, `Displays`, `Cost`, `Payment`, `Ui`, `MachineBreakEvent`, `Quarry.min(int center, int side)`.
- Produces: todo lo de arriba; los Task 3-5 solo implementan `AreaKind`.

- [ ] Tests: `AreaSettings.from` lee `max-per-player`, `upgrades.speed.levels` (valor y coste) y deja un `Track` de un nivel con valor 0 si falta la mejora; `AreaStore` guarda y vuelve a leer una máquina sin búfer con niveles y `enabled=false` (fichero en `@TempDir`); `AreaMenu.gauge(double fraction)` da 0 para 0, 8 para 1 y 4 para 0.5.
- [ ] Run `gradlew :machines:test` → FAIL.
- [ ] Implementar la base.
- [ ] Run `gradlew :machines:test` → PASS.

### Task 3: Pescadora

**Files:** `area/FisherKind.java`, `area/FishLoot.java`, `resources/fishers.yml`; test en `AreaTest`.

- Bloque de fábrica `PRISMARINE_BRICKS`. Pide agua: cuenta fuentes de agua en el cuadrado 5×5 alrededor (capas y-1 e y); mínimo `min-water: 8`; si no, `NO_WATER` (y al ponerla avisa con `area.fisher.need_water`). Una acción = una captura; `rods` tiradas por acción.
- Mejoras: `speed` (capturas/s: 0.1, 0.2, 0.35, 0.5), `luck` (0-3), `rods` (1-4).
- `FishLoot.category(double roll, int luck) -> FISH|JUNK|TREASURE`: basura `0.10 - 0.025·luck` (mín. 0), tesoro `0.05 + 0.021·luck`. Listas de ítems y pesos en `fishers.yml` (`loot.fish`, `loot.junk`, `loot.treasure`); `ENCHANTED_BOOK` del tesoro se encanta con `ItemFactory.enchantWithLevels(…, 30, true, random)`.
- RPGRoll-Fishing: `rpgroll-fishing.chance: 0.25`, `rpgroll-fishing.max-quality: 2`; si `CatchSource.get()` existe y sale la probabilidad, se pide ahí; si da vacío, vanilla.
- Indicador: crédito de la tirada (0..8).
- [ ] Tests: `category(0.05, 0) == JUNK`, `category(0.12, 0) == TREASURE`, `category(0.5, 0) == FISH`, `category(0.0, 4) == TREASURE` (basura 0); `FishLoot.pick` con pesos `{COD:60, SALMON:25}` y roll 0.7 da `SALMON`.
- [ ] FAIL → implementar → PASS.

### Task 4: Granja

**Files:** `area/FarmKind.java`, `area/Crops.java`, `resources/farms.yml`; test en `AreaTest`.

- Bloque `MOSS_BLOCK`. Cuadrado centrado a la altura de la máquina; recorre con `cursor` (`scansPerTick` casillas por tick); una acción = un cultivo cosechado.
- Maduros: `WHEAT, CARROTS, POTATOES, BEETROOTS, NETHER_WART` (Ageable al máximo) → `breakAs` con herramienta vacía, quita una semilla de los drops (`Crops.seed`) y vuelve a poner el cultivo con edad 0; `SWEET_BERRY_BUSH` edad ≥ 2 → romper y volver a poner con edad 1 sin semilla; `COCOA` madura → romper y volver a poner con su orientación, quitando un grano; `PUMPKIN`, `MELON` → romper sin replantar.
- Mejoras: `speed` (cosechas/s: 1, 2, 4, 8), `area` (lado 5, 7, 9, 11), `fertilizer` (probabilidad por casilla inmadura revisada de `applyBoneMeal(UP)`: 0, 0.05, 0.1, 0.2).
- Indicador: maduros vistos en la última vuelta / cultivos vistos.
- [ ] Tests: `Crops.seed(WHEAT) == WHEAT_SEEDS`, `seed(CARROTS) == CARROT`, `seed(NETHER_WART) == NETHER_WART`, `seed(COCOA) == COCOA_BEANS`, `seed(PUMPKIN) == null`; `Crops.replant(PUMPKIN) == false`.
- [ ] FAIL → implementar → PASS.

### Task 5: Leñadora

**Files:** `area/LumberKind.java`, `area/TreeScan.java`, `resources/lumberjacks.yml`; test en `AreaTest`.

- Bloque `FLETCHING_TABLE` (no tiene menú vanilla). Recorre el cuadrado a la altura de la máquina buscando la base de un tronco (`Tag.LOGS`) con un bloque de tierra debajo.
- `TreeScan.collect(int[] start, Predicate<int[]> isLog, Predicate<int[]> inside, int max) -> List<int[]>`: BFS por los 26 vecinos, solo dentro del cuadrado (y de `y` a `y + 32`), hasta `max-logs: 128`. Es árbol si algún tronco toca hojas no persistentes (Ruling 4).
- Una acción = un árbol: `breakAs` con hacha de netherita por tronco; con `leaves` ≥ 1, también las hojas no persistentes conectadas (hasta `max-leaves: 256`) sin herramienta. Replanta el brote del tipo (`TreeScan.sapling(Material log)`) en la base si el suelo lo admite, gratis (Ruling 2).
- Mejoras: `speed` (árboles/s: 0.05, 0.1, 0.2, 0.33), `area` (lado 5, 9, 13, 17), `leaves` (0 o 1).
- Indicador: crédito hacia el próximo árbol.
- [ ] Tests: `collect` en un tronco recto de 5 + rama diagonal da 6; con `max = 3` da 3; un tronco fuera de `inside` no entra; `sapling(OAK_LOG) == OAK_SAPLING`, `sapling(MANGROVE_LOG) == MANGROVE_PROPAGULE`, `sapling(CRIMSON_STEM) == CRIMSON_FUNGUS`.
- [ ] FAIL → implementar → PASS.

### Task 6: Menús dibujados, modelos y config de Sackito

**Files:**
- Modify: `sackito-network/infra/maquinas/menus.py` — `ACCENT` `pescadora (64,140,255)`, `granja (88,200,72)`, `lenadora (160,104,56)`; escenas `scene_sea`, `scene_farm`, `scene_forest`; `draw_hub` y `draw_upgrades` reciben el tema y el nº de filas (el hub de área sin el candado de módulos de la 21); 6 fondos nuevos (`pescadora`, `pescadora_mejoras`, …, mejoras con 3 filas = 4 filas de cofre); indicadores `<art>_indicador_0..8`.
- Modify: `sackito-network/infra/maquinas/modelos.py` — `pescadora()`, `granja()`, `lenadora()` con el estilo de la cantera.
- Regenerar con `bash construir.sh`; revisar `vistas/` (PNG).
- [ ] Run `bash construir.sh` → «listo», `menus:` cuenta 6 fondos más; la hoja de vistas enseña los seis fondos.

### Task 7: Verificación y despliegue

- [ ] `gradlew :common:test :fishing:test :machines:test` → verde.
- [ ] Preguntar a Sack si compilar Lib, Fishing y Machines.
- [ ] Con OK y 0 jugadores: jars, `fishers.yml`/`farms.yml`/`lumberjacks.yml` de producción con `item-model`, `frame` y `menu.pack: "sackito:menus"`, módulo `sackito-maquinas` y `srp publish`.
