# RPGRoll Traders — fase 3 (0.2): aparición y cuerpos — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Los comerciantes aparecen en el mundo con un cuerpo (aldeano, maniquí con skin o mob con modelo), solos o
puestos por un admin, y un clic en ellos abre su tienda.

**Architecture:** Lo que existe es el **ejemplar** (`TraderInstance`), no la entidad. `TraderSpawnService` lleva los
ejemplares; los permanentes van a SQL y los temporales solo a memoria. La entidad nunca se guarda con el mundo
(`setPersistent(false)`, como en RPGRoll-NPCs): se crea cuando su chunk está cargado y se vuelve a crear si falta, así
que un cierre en seco no deja cuerpos sueltos. Condiciones, sorteo y búsqueda de sitio son lógica pura, sin Bukkit.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.14, JUnit 5.11.4 + Mockito 5.15.2. RPGRoll-Mobs y
FreeMinecraftModels 2.12.3, opcionales.

**Spec:** `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md`, §10 (menos lo aplazado abajo), §12, §13
(`spawn.yml`) y §14 (`spawn`).

## Decisiones tomadas al planear [Claude]

1. **RPGRoll-Mobs no cambia** (§12 preveía una opción `passive`). Su IA solo recorre `MobEngine.getActiveMobs()`:
   quitando de ahí la entidad recién creada y borrando su marca `mob-definition-id`, deja de atacar, de lanzar
   habilidades y de dar botín, aunque la definición sea hostil. No basta `setAI(false)`: `MobAITask` golpea igual si la
   definición tiene `melee: true`. Todo es API pública de Mobs. Se prueba en el banco.
2. **Un modelo en esta fase**, `goblin_veta`, para probar `mobs:` con contenido propio. Los demás siguen en la fase 7.
   Su definición y su modelo van en las carpetas de Traders (`bodies/` y `models/`), no se escribe en la de Mobs.
3. **Aplazado a la fase 8** (integraciones): `DUNGEON`, `EVENT`, `PLAYER_RUN`, planos de Structures en `STRUCTURE` y la
   condición de estación. Se leen, avisan una vez y no aparecen solos.
4. **`TEMPORARY`** no aparece solo: lo pone un comando o `/invocar comerciante:<id>`. `WANDERING` no camina.
5. **Stock `TRADER`** sigue compartido por todos los ejemplares de un comerciante; por ejemplar llega en la fase 4.
6. **`/rpgtraders despawn`** (quita el más cercano) es nuevo: sin él, un permanente no se podría quitar.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nunca en `E:\Dev\RPGRoll`. Sin subagentes.
- `:traders` pasa a `version = "0.2.0"` (`build.gradle.kts` y `plugin.yml`). `depend: [RPGRoll-Lib]` no cambia;
  `softdepend` gana `RPGRoll-Mobs` y `FreeMinecraftModels`. Nunca `compileOnly(project(":core"))`. `:common` no se toca.
- `compileOnly(project(":mobs"))`, tocado **solo** desde `body/MobsBody.java`. La comprobación de que el plugin está
  activo vive **fuera** de esa clase: la JVM carga sus tipos al verificarla (fallo de NPCs 1.1.9).
- Todo lo ajustable, en YAML. Nada de nombres, tiempos, pesos ni cuerpos fijos en el código.
- Nombres, modelos y texturas originales; nada de Goblin Traders, Bountiful ni Mojang.
- Nunca cargar ni generar chunks para buscar sitio o crear un cuerpo.
- Textos en `lang/` es, en y pt_BR. Comentarios en español.
- `./gradlew :traders:test --offline` sin preguntar. `build`/`jar`, push, merge, tienda y servidor: cada uno con el OK
  de Sack.

## Review Focus

1. **Cierre en seco con comerciantes puestos**: al arrancar, un cuerpo por permanente y ninguno de los temporales. Tests en la tarea 6; `docker kill` en la 10.
2. **Dos avisos de carga del mismo chunk, o chunk descargado y recargado**: un solo cuerpo. Test en la tarea 6.
3. **Invocar sin sitio, o con doble clic**: el ítem solo se gasta si el comerciante aparece, y una vez. Tests en la tarea 7.
4. **Cuerpo quitado por otro plugin o por `/kill`**: vuelve sin soltar botín y el ejemplar sigue. Tests en las tareas 6 y 7.
5. **Nether**: el «suelo más alto» es el techo de roca; nadie debe aparecer ahí. Test en la tarea 4.

---

### Task 1: Modelo y lectura de `body`, `spawn` y `spawn.yml`

**Files:**
- Create: `traders/src/main/java/com/sack/rpgroll/traders/model/{BodyDef,SpawnDef,SpawnType,SpawnConditions,SummonDef}.java`
- Create: `.../registry/{SpawnParser,SpawnSettings}.java`, `traders/src/main/resources/spawn.yml`
- Modify: `model/TraderDef.java`, `registry/TraderParser.java`, `resources/traders/_reference_full.yml`
- Modify (constructor de `TraderDef`): `RegistryTest.java:32`, `TradeEngineTest.java:76`
- Test: `registry/SpawnParserTest.java`, `registry/SpawnSettingsTest.java`; ampliar `TraderParserTest`

**Interfaces — Produces:**
- `record BodyDef(Kind kind, String value)`, `enum Kind { MOBS, SKIN, VILLAGER, WANDERING, NPC }`, `static BodyDef parse(String)`. `wandering` no lleva valor; los demás, sí.
- `enum SpawnType { PERMANENT, WANDERING, TEMPORARY, BIOME, DIMENSION, UNDERGROUND, STRUCTURE, SUMMONED, DUNGEON, EVENT, PLAYER_RUN }` con `boolean natural()` (`WANDERING`, `BIOME`, `DIMENSION`, `UNDERGROUND`, `STRUCTURE`) y `boolean supported()` (falso en los tres últimos).
- `record SpawnConditions(Set<String> worlds, Set<String> biomes, Set<String> environments, Set<String> structures, Integer yMin, Integer yMax, int maxLight /*15 = da igual*/, HourRange hours /*nullable*/, Set<DayOfWeek> days, Set<Weather> weather, String permission, int minPlayers)`; conjuntos vacíos = sin filtro. Anidados `enum Weather { CLEAR, RAIN, THUNDER }` y `record HourRange(int fromTick, int toTick)`.
- `record SummonDef(ItemRef item, Duration cooldown)`.
- `record SpawnDef(SpawnType type, SpawnConditions conditions, String rarity, Duration lifetime /*null = la de spawn.yml*/, SummonDef summon /*solo SUMMONED*/)`.
- `TraderDef` gana al final `BodyDef body, BodyDef fallbackBody, SpawnDef spawn /*null = no aparece*/`. Por defecto `fallbackBody` = `villager:none` y `body` = `fallbackBody`.
- `record SpawnSettings(boolean enabled, Duration checkEvery, double chance, int minDistance, int maxDistance, int attempts, Duration defaultLifetime, Duration playerCooldown, int maxGlobal, int maxPerWorld, int limitRadius, int maxInRadius, Map<String, Double> rarities, int announceRadius, Effect appear, Effect leave)`, anidado `record Effect(String sound, String particle)`, y `static SpawnSettings parse(ConfigurationSection)`.

Valores de `spawn.yml`: `enabled: true`, `check-every: 60s`, `chance: 0.10`, `distance: {min: 16, max: 48}`,
`attempts: 12`, `default-lifetime: 20m`, `player-cooldown: 20m`, `limits: {global: 20, per-world: 8, radius: 128,
in-radius: 1}`, `rarities: {common: 100, uncommon: 40, rare: 12, epic: 3, legendary: 1}`, `announce-radius: 48`
(0 = sin aviso), `effects.appear` y `effects.leave` con `sound` y `particle`.

`hours` es hora del juego (`"18:00-06:00"`, 06:00 = tick 0); `days`, día real del servidor.

- [ ] **Step 1: tests**
  - `TraderParserTest.parsesBodyAndSpawn`: el `cave_goblin` de §4.1 → `body == MOBS/goblin_veta`, `spawn.type() == UNDERGROUND`, `yMin == -40`, `yMax == 30`, `rarity == "uncommon"`, `lifetime == 20 min`.
  - `TraderParserTest.withoutBodyOrSpawn`: `body == fallbackBody == VILLAGER/none`, `spawn == null`.
  - `SpawnParserTest.rejects` (parametrizado): tipo desconocido, `y-min` > `y-max`, `max-light: 16`, hora `"25:00-06:00"`, `body: "mobs:"`, `SUMMONED` sin `summon.item`, `STRUCTURE` sin `structures`, `BIOME` sin `biomes`, `DIMENSION` sin `environments` → `IllegalArgumentException` con el id y el campo.
  - `SpawnParserTest.hours`: `"18:00-06:00"` → `HourRange(12000, 0)`.
  - `SpawnSettingsTest.bundledFile`: los valores de arriba. `SpawnSettingsTest.clampsNonsense`: `chance: 5` → 1, `distance.min` > `max` → se intercambian, `check-every: 0s` → `IllegalArgumentException`, peso negativo → 0.
- [ ] **Step 2:** `./gradlew :traders:test --offline --tests "*Spawn*" --tests "*TraderParserTest"` → FAIL (clases inexistentes).
- [ ] **Step 3:** implementar y documentar cada clave en `_reference_full.yml` y `spawn.yml`.
- [ ] **Step 4:** `./gradlew :traders:test --offline` → PASS.
- [ ] **Step 5:** commit `traders: cuerpo y aparición en el YAML`.

### Task 2: Ejemplares en la base de datos (migración v2)

**Files:**
- Create: `.../spawn/TraderInstance.java`
- Modify: `storage/{Migrations,Database,TradeStore,SqlTradeStore}.java`, `fakes/MemoryTradeStore.java`
- Test: `storage/MigrationsTest.java`; ampliar `SqlTradeStoreTest`

**Interfaces — Produces:**
- `record TraderInstance(UUID id, String traderId, String world, double x, double y, double z, float yaw, long createdAt, long expiresAt /*0 = permanente*/)` con `boolean permanent()`, `int chunkX()`, `int chunkZ()`.
- `TradeStore`: `void saveInstance(TraderInstance)`, `void deleteInstance(UUID)`, `List<TraderInstance> allInstances()` (espera; solo al arrancar, como `allUsage`).
- `Migrations.run(Connection, Dialect, Path backups /*null en MySQL*/, Logger)`, `LATEST = 2`; tabla `trader_instance(id PK, trader, world, x, y, z, yaw, created_at, expires_at)`.

- [ ] **Step 1: tests**
  - `MigrationsTest.v1DatabaseKeepsItsDataAndIsBackedUp`: base creada con `v1` y una fila en `mailbox` → tras `run`, versión 2, la fila sigue, y en `backups/` hay un `data-1-*.db` que abre con esa fila.
  - `MigrationsTest.newDatabaseHasNoBackup`. `MigrationsTest.runTwiceDoesNothing`.
  - `SqlTradeStoreTest.instancesSurviveReopen`: guardar dos, borrar una, cerrar y reabrir → queda la otra, igual campo a campo.
- [ ] **Step 2:** FAIL. **Step 3:** implementar; la copia es la de Structures (`VACUUM INTO`), y se quita el `shortcut:` de `Migrations`. **Step 4:** PASS.
- [ ] **Step 5:** commit `traders: ejemplares en la base de datos`.

### Task 3: Quién puede aparecer y sorteo

**Files:** Create `.../spawn/{SpawnContext,SpawnRules}.java`; Test `spawn/SpawnRulesTest.java`

**Interfaces:**
- Consumes: `SpawnConditions`, `SpawnDef`, `SpawnSettings`, `TraderInstance`.
- Produces:
  - `record SpawnContext(String world, String environment, String biome, Set<String> structures, int worldTick, DayOfWeek day, Weather weather, int onlinePlayers, Predicate<String> hasPermission)`.
  - `SpawnRules`, estático y puro: `boolean allowed(SpawnConditions, SpawnContext)` (todo menos altura y luz, que dependen del sitio), `Optional<TraderDef> pick(Collection<TraderDef>, SpawnContext, SpawnSettings, RandomGenerator)` (solo tipos `natural()`, peso por rareza), `boolean withinLimits(Collection<TraderInstance> temporales, SpawnSettings, String world, double x, double z)`.

- [ ] **Step 1: tests** — `hoursAcrossMidnight` (`18:00-06:00`: tick 13000 y 23999 sí, 1000 no); `equalHoursMeanAllDay`; `emptyFiltersAllowEverything`; `eachFilterBlocks` (parametrizado: mundo, dimensión, bioma, estructura, día, clima, permiso, jugadores); `onlyNaturalTypesArePicked`; `weightZeroOrUnknownRarityNeverAppears`; `pickFollowsTheWeights` (10 000 sorteos con semilla fija, 100 contra 40: proporción ±5 %); `limits` (global, por mundo, radio; los permanentes no cuentan).
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS. **Step 5:** commit `traders: condiciones y sorteo de aparición`.

### Task 4: Búsqueda de sitio

**Files:** Create `.../spawn/{Terrain,SpotFinder,WorldTerrain}.java`; Test `spawn/SpotFinderTest.java`

**Interfaces — Produces:**
- `interface Terrain { boolean loaded(int x, int z); int minY(); int maxY(); int highestY(int x, int z); boolean roofed(); boolean floor(int x, int y, int z); boolean free(int x, int y, int z); boolean caveAir(int x, int y, int z); int light(int x, int y, int z); boolean inStructure(int x, int y, int z, Set<String> ids); }`
- `record Spot(int x, int y, int z)`; `SpotFinder.find(Terrain, SpawnDef, SpawnSettings, int px, int py, int pz, RandomGenerator): Optional<Spot>`.
- `WorldTerrain(World)` implementa `Terrain`. `floor`: sólido y no magma, cactus, fogata ni hoja; `free`: atravesable y sin líquido, fuego, telaraña ni nieve en polvo.

Regla: hasta `attempts` columnas al azar en el anillo `min`–`max` alrededor del jugador, solo cargadas. En superficie
(mundo sin techo y tipo distinto de `UNDERGROUND`) se prueba `highestY + 1`. Con techo o `UNDERGROUND` se recorre la
columna desde `py` hacia arriba y abajo, dentro de `yMin`–`yMax` y de 24 bloques. Siempre: suelo, dos bloques libres
encima, altura y luz dentro de lo pedido; en `UNDERGROUND`, además, `caveAir` y por debajo de `highestY`.

- [ ] **Step 1: tests** (terreno falso) — `surfaceStandsOnTop`; `neverOnTheNetherRoof`; `neverInAnUnloadedColumn`; `undergroundNeedsCaveAirAndRange` (una cueva a y 10 sí, a y 40 no, una casa a y 10 sin `caveAir` no); `needsTwoFreeBlocks`; `lightAboveMaxIsRejected`; `staysInsideTheRing`; `structureMustContainTheSpot`; `noSpotReturnsEmpty`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS. **Step 5:** commit `traders: búsqueda de sitio`.

### Task 5: Cuerpos

**Files:**
- Create: `.../body/{Body,Bodies,BodyMark,VillagerBody,SkinBody,MobsBody}.java`, `resources/models/skins/_reference_full.yml`, `resources/bodies/_reference_full.yml`
- Modify: `traders/build.gradle.kts` (`compileOnly` y `testImplementation` de `:mobs`), `TradersPlugin.java` (`onLoad`)
- Test: `body/BodiesTest.java`, `body/MobsBodyTest.java`

**Interfaces — Produces:**
- `interface Body { Optional<LivingEntity> spawn(Location at, String value, Consumer<Entity> prepare); default void refresh(LivingEntity e) {} }`. `prepare` corre **antes** de que salte `EntitySpawnEvent` (en `mobs:`, justo después de crearla).
- `BodyMark`: PDC `rpgroll-traders:trader` = id del ejemplar; `static void set(Entity, UUID)`, `static Optional<UUID> of(Entity)`.
- `Bodies(Map<BodyDef.Kind, Body>, Logger)`: `Optional<LivingEntity> spawn(TraderDef, TraderInstance)`: prueba `body`, luego `fallbackBody`, luego `villager:none`, con un aviso por comerciante y motivo; `void refresh(TraderDef, LivingEntity)`. Con `npc:` devuelve vacío sin avisar.
- A toda entidad, sea cual sea el cuerpo: marca, `setPersistent(false)`, `setRemoveWhenFarAway(false)`, `setInvulnerable(true)`, `setAI(false)`, `setSilent(true)`, `setCollidable(false)`, nombre del comerciante visible y la rotación del ejemplar.
- `VillagerBody`: profesión por clave (`villager:toolsmith`; desconocida → vacío) con `setVillagerExperience(1)`; `wandering` con `setDespawnDelay(0)`.
- `SkinBody(Path skins)`: `skin:<archivo>` lee `models/skins/<archivo>.yml` (`value`, `signature` opcional, `pose`); maniquí con `setImmovable(true)` y `setDescription(null)`. Nunca llama a MineSkin. Un nombre con `/`, `\` o `..` se rechaza.
- `MobsBody(Path bodies)`: busca `<id>` en `MobsPlugin.getMobManager()` y, si no, en `bodies/<id>.yml` con `MobParser`. Tras `getEngine().spawnMob(...)`: quita la entidad de `getActiveMobs()`, borra su PDC `rpgroll-mobs:mob-definition-id`, pone el nombre del comerciante y llama a `ModelsIntegration.rename`. `refresh` llama a `ModelsIntegration.ensureAttached` (FMM puede no estar listo al arrancar). Con `bossBar().enabled()` devuelve vacío: esa barra no se puede quitar desde fuera. `static void syncModels(Path models, Path plugins)` usa `ModelFolder.sync`, desde `onLoad`.

- [ ] **Step 1: tests**
  - `BodiesTest.fallsBackWhenMobsIsMissing`, `BodiesTest.warnsOncePerTrader`, `BodiesTest.npcBodyCreatesNothing`, `BodiesTest.everyBodyIsMarkedAndNotPersistent`, `BodiesTest.skinNameCannotLeaveTheFolder`.
  - `MobsBodyTest.hostileMobStopsBeingActive`: con `MobEngine` simulado, la entidad ya no está en `getActiveMobs()` ni lleva el PDC de la definición. `MobsBodyTest.bossBarIsRejected`. `MobsBodyTest.ownBodiesFolderIsTheSecondChoice`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar; la comprobación de `isPluginEnabled("RPGRoll-Mobs")` va en `TradersPlugin`. **Step 4:** PASS. **Step 5:** commit `traders: cuerpos de aldeano, skin y mob`.

### Task 6: Servicio de aparición

**Files:** Create `.../spawn/{TraderSpawnService,SpawnWorld,BukkitSpawnWorld}.java`; Test `spawn/TraderSpawnServiceTest.java`

**Interfaces:**
- Consumes: `TraderRegistry`, `TradeStore`, `Bodies`, `SpawnRules`, `SpotFinder`, `Clock`.
- Produces:
  - `interface SpawnWorld`: lo que el servicio pide al servidor, con un falso en memoria para las pruebas: `boolean chunkLoaded(TraderInstance)`, `boolean alive(UUID entity)`, `Optional<UUID> create(TraderDef, TraderInstance)`, `void remove(UUID entity)`, `void refresh(TraderDef, UUID entity)`, `List<Near> players()` (jugador, contexto y `Terrain`; sin espectadores), `void announce(TraderDef, TraderInstance, boolean appears)`.
  - `TraderSpawnService`: `void load()`, `Optional<TraderInstance> place(TraderDef, Location)` (permanente), `Optional<TraderInstance> summon(TraderDef, Location)` (temporal), `boolean despawn(UUID)`, `Optional<TraderInstance> nearest(Location, double)`, `Optional<TraderDef> traderOf(UUID instance)`, `void chunkLoaded(String world, int cx, int cz)`, `void tick()` (cada segundo), `void naturalPass()` (cada `checkEvery`), `void reload(SpawnSettings)`, `void shutdown()`.

`tick` retira lo caducado (esté o no cargado su chunk), vuelve a crear los cuerpos que falten en chunks cargados y llama a
`refresh`. `naturalPass` no hace nada con `enabled: false`; si el cuerpo no se crea (otro plugin lo canceló), no queda
ejemplar ni empieza el enfriamiento del jugador. `reload` rehace los cuerpos con el YAML nuevo; un permanente cuyo
comerciante ya no existe se queda en la base sin cuerpo, con aviso, y vuelve si el comerciante vuelve.

- [ ] **Step 1: tests** — `permanentIsSavedAndComesBackAfterRestart`; `temporaryIsNeverSaved`; `oneBodyEvenIfTheChunkLoadsTwice`; `bodyComesBackAfterTheChunkReloads`; `removedBodyIsRecreated`; `expiredInAnUnloadedChunkIsGone`; `naturalSpawnRespectsChanceLimitsAndCooldown`; `cancelledBodyLeavesNothing`; `reloadChangesTheBody`; `unknownTraderKeepsItsRow`; `missingWorldIsSkipped`; `shutdownRemovesEveryBody`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS. **Step 5:** commit `traders: servicio de aparición`.

### Task 7: Clic, protección e invocación

**Files:** Create `.../listener/{TraderBodyListener,SummonListener}.java`; Test `listener/TraderBodyListenerTest.java`, `listener/SummonListenerTest.java`

**Interfaces — Produces:**
- `TraderBodyListener(TraderSpawnService, BiConsumer<Player, TraderDef> open, LangManager)`:
  - `PlayerInteractEntityEvent` (también el de FMM, que es hijo suyo) y `EntityDamageByEntityEvent` de un jugador → cancelar, frase al azar de `dialogue.greet` en el chat y abrir la tienda. Solo mano principal y como mucho un clic cada 300 ms por jugador, como en `NpcEntityListener`.
  - Cancela en los cuerpos: todo `EntityDamageEvent`, `EntityTransformEvent`, `EntityPortalEvent`, `PlayerLeashEntityEvent`, `EntityMountEvent`, `VillagerCareerChangeEvent`. En `EntityDeathEvent`, vacía botín y experiencia.
  - `EntitySpawnEvent` (HIGHEST): deshace la cancelación solo de los permanentes; un temporal respeta la región.
  - `ChunkLoadEvent` → `chunkLoaded`. `PlayerQuitEvent` → olvida al jugador.
- `SummonListener(TraderSpawnService, TraderRegistry, ItemMatcher, Clock)`: `PlayerInteractEvent` de clic derecho en un bloque con el ítem de un `SUMMONED`. Comprueba condiciones y enfriamiento (por jugador y comerciante, en memoria), invoca sobre ese bloque y **solo entonces** resta 1 (ni en creativo). Cancela siempre el uso normal del ítem.

- [ ] **Step 1: tests** — `rightAndLeftClickOpenTheShop`; `offHandDoesNothing`; `twoFastClicksOpenOnce`; `bodyCannotBeHurtOrTransformed`; `killedBodyDropsNothing`; `otherEntitiesAreLeftAlone`; `regionCannotCancelAPermanentButCanCancelATemporary`; `summonConsumesOneOnlyIfItAppears`; `summonTwiceInARowIsOnCooldown`; `creativeDoesNotConsume`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS. **Step 5:** commit `traders: clic en el cuerpo e invocación`.

### Task 8: Comandos, arranque y contenido

**Files:**
- Modify: `command/TradersCommand.java`, `TradersPlugin.java`, `gui/TradersServices.java` (gana `TraderSpawnService spawns`), `plugin.yml`, `build.gradle.kts`, `command-words.yml`, `lang/*.yml`, `resources/traders/{cave_goblin,blacksmith,farmer}.yml`
- Modify (constructor de `TradersServices`): `TradersCommandTest.java:40`, `LeftClickOnlyTest.java:45`
- Test: ampliar `TradersCommandTest`, `BundledContentTest`

**Interfaces — Produces:**
- `/rpgtraders spawn <comerciante> [temp]`: donde está el admin, mirando como él; permanente, o temporal con `temp`.
- `/rpgtraders despawn`: quita el más cercano a 5 bloques y dice cuál. Los dos, con `rpgtraders.admin.spawn` (op).
- `Things.summon(this, "comerciante", …)` → `summon`.
- Arranque: `spawns.load()` y los temporizadores van **un tick después** de habilitar, con Mobs y FMM ya activos. `onDisable`: `spawns.shutdown()` antes de `store.flush()`.
- Contenido: `cave_goblin` con `body: mobs:goblin_veta`, `fallback-body: villager:mason` y el `spawn` de §4.1; `blacksmith`, `villager:toolsmith`, `PERMANENT`; `farmer`, `villager:farmer`, `BIOME` en `plains`, `sunflower_plains` y `meadow`, `hours: "06:00-18:00"`.

- [ ] **Step 1: tests** — `spawnNeedsAPlayer`, `spawnUnknownTrader`, `despawnSaysWhichOrThatThereIsNone`, `spawnNeedsItsPermission`; `BundledContentTest` lee `spawn.yml`, `bodies/` y comprueba que cada `mobs:` del contenido existe en `bodies/` y tiene su `.bbmodel`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar (versión 0.2.0). **Step 4:** `./gradlew :traders:test --offline` → PASS, salvo la comprobación del `.bbmodel`, que cierra la tarea 9. **Step 5:** commit con la tarea 9.

### Task 9: Modelo del goblin de veta

**Files:** Create `tools/traders/goblins.py`, `traders/src/main/resources/models/rpgroll_goblin_veta.bbmodel`, `.../bodies/goblin_veta.yml`

- [ ] **Step 1:** con la skill `minecraft-models`, un goblin minero original de unos 1,2 bloques: casco con lámpara, mochila con minerales y pico al hombro; animaciones `idle` y `walk`.
- [ ] **Step 2:** mirar las vistas previas (de frente, de lado y la animación) y corregir hasta que se lea bien de lejos.
- [ ] **Step 3:** `bodies/goblin_veta.yml`: `base-entity-type: VILLAGER`, `model.model-engine-id: rpgroll_goblin_veta`, `ai.goals: [STAY_STILL]`.
- [ ] **Step 4:** `./gradlew :traders:test --offline` → PASS completo. **Step 5:** commit `traders: comandos, contenido y modelo del goblin (0.2.0)`.

### Task 10: Banco y cliente (con OK de Sack)

- [ ] **Step 1:** pedir el OK para el jar de desarrollo. Sin él, parar aquí.
- [ ] **Step 2:** en `E:\Dev\scratchpad\traders-qa`, con la base 0.1.0 que ya tiene: migra a la v2, deja copia y conserva usos y buzón. Repetir con MariaDB.
- [ ] **Step 3:** sin Mobs: `spawn` y `despawn`; clic izquierdo y derecho con bot; alejarse y volver; `/kill` al cuerpo; `docker kill` con un permanente y un temporal → al arrancar, uno y cero.
- [ ] **Step 4:** aparición natural con `chance: 1` y `check-every: 10s`: superficie, cueva y Nether; límites, caducidad y `/rpgtraders reload`.
- [ ] **Step 5:** con Mobs y FMM: modelo visible y con su nombre, clic en el modelo, y un comerciante con `body: mobs:forest_goblin` (hostil) junto a un bot 60 s → el bot no pierde vida.
- [ ] **Step 6:** repetir `qa.js` de la fase 2. Medir el coste con `spark` con 20 comerciantes.
- [ ] **Step 7:** con el OK de Sack, su cliente: los tres comerciantes, capturas y clic en cada uno.
- [ ] **Step 8:** `docs/traders/QA-fase3.md`, spec al día (§12 y el §10 aplazado) y commit.

**Hecho cuando:** las pruebas pasan; en el banco un comerciante aparece solo, se abre con un clic, se va al caducar y
tras un cierre en seco hay exactamente un cuerpo por permanente; y el goblin se ve con su modelo en el cliente.

## Cambios al ejecutarlo (tareas 1 a 9)

- Sin `ChunkLoadEvent`: `tick` ya repone cada segundo los cuerpos que falten en chunks cargados.
- El clic izquierdo usa `PrePlayerAttackEntityEvent`: con un cuerpo invulnerable no llega a haber evento de daño.
- Un cofre u otro contenedor se abre con normalidad aunque se lleve en la mano el ítem de un `SUMMONED`.
- El goblin lleva el pico en la mano y no al hombro: ahí lo tapaba la oreja.
- Los cuerpos con modelo llevan una caja `Interaction` para los clics (lo descubrió el banco: ver `docs/traders/QA-fase3.md`).
