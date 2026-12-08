# RPGRoll-Dungeons · Fase 3: instancias — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** varias corridas a la vez de una misma mazmorra, cada una en su parcela de un mundo vacío, construida por
tandas desde una plantilla `.nbt`. Con reconexión, retomar tras un reinicio, portal, NPC, temporizador y reinicio.
Sale como Dungeons 1.3.0.

**Arquitectura:**
- `core/DungeonInstanceSpec` cuelga de `DungeonDefinition`; sin él, la mazmorra es de sitio fijo, como hoy.
- Cada `DungeonSession` lleva una `InstancePlacement`, nula en sitio fijo, que traduce los puntos del YAML a la parcela.
  `activeSessions` pasa a ir por id de sesión.
- Paquete nuevo `instance`:
  - `InstancesConfig`, `InstanceWorld` (mundo vacío) y `PlotRegistry` (parcelas y `plots.yml`);
  - `PastePlan` y `BlockPaster` (pegado por tandas) y `TemplateCapture`;
  - `InstanceManager`, que junta todo eso con el motor;
  - `SessionRecord` y `SessionRecordStore`, para suspender y retomar.
- Paquete nuevo `access`: portales, NPC y el menú de entrada.

**Tecnologías:** Paper API 26.1.1, Java 25, JUnit 5, Mockito 5.23.0, RPGRoll-Lib 1.1.14.

**Spec:** `docs/superpowers/specs/2026-12-08-dungeons-fase3-instancias-design.md` (aprobado por Sack el 2026-12-08).

**Decisiones mías para este plan (Sack puede cambiarlas al revisarlo):**
1. El permiso de administrador es el que ya existe, `rpgrolldungeons.admin.*`. El spec dice `rpgroll.dungeons.admin`,
   pero ese nombre no existe en `plugin.yml`.
2. `time-limit` solo cuenta en instanced, como lo pone el spec en §5.1.
3. El comando de entrada es `/dungeon enter`, el que existe hoy. El spec escribe `join` por el prompt.
4. La vara del portal es una vara de blaze marcada en su PDC; la da `/dungeonadmin portal wand`. No había vara.
5. El menú de entrada es nuevo, `gui/DungeonEntryGUI`: hoy no hay menús de jugador.
6. `/rpgdungeons` se registra como alias con la sobrecarga larga de `BrigadierCommands.register`, que ya acepta alias en
   la Lib 1.1.14.

## Restricciones globales

- **Paquetes:** `com.sack.rpgroll.dungeons.instance` y `com.sack.rpgroll.dungeons.access`.
- **Archivos de datos:**
  - `plugins/RPGRoll-Dungeons/instances.yml` (configuración);
  - `instances/templates/<id>.nbt`;
  - `instances/plots.yml`, `instances/portals.yml` e `instances/sessions/<uuid>.yml`.
- **Lib:** solo llamadas que existan en RPGRoll-Lib 1.1.14 (commit `1c5e8d9c`). No se toca `common/`.
- **Dependencias:** Dungeons no exige RPGRoll Structures ni WorldEdit.
- **Mundos originales:** nunca escribir un bloque en ellos al crear, reiniciar o limpiar una instancia.
- **Sitio fijo:** una mazmorra sin `mode: instanced` se comporta igual que en la 1.2.0. La única excepción es la
  reconexión: `reconnect-seconds`.
- **Valores por defecto de `instances.yml`:**
  - `world: rpgroll_instances`, `plot-spacing: 1024`, `max-instances: 8`;
  - `blocks-per-tick: 20000`, `reconnect-seconds: 300`, `resume-minutes: 30`, `keep-inventory: true`.
- **Versión:** `1.3.0` en `dungeons/build.gradle.kts` y en `plugin.yml`.
- **Textos:** al jugador y al administrador por lang, con las claves nuevas en `es`, `en` y `pt_BR`. Los logs de
  consola, en español.
- **Archivos CRLF:** respetar el salto de línea que ya tenga cada archivo.
- **Commits:** sin líneas de atribución. Nunca `git add -A`. Nunca `git stash` a secas.
- **Pruebas:** `./gradlew :dungeons:test` desde la raíz del worktree se ejecuta sin preguntar.
- **Compilar y publicar:** compilar cualquier jar (de desarrollo, desechable o de venta), publicar, desplegar o crear
  el mundo en main se hace solo con el sí de Sack.
- **Bancos:** no tocar los de Utilities ni Combat.

## Review Focus

1. **Servidor caído mientras se pega una parcela.** La parcela queda `building` en `plots.yml`. Al arrancar, debe
   volver a `free`, o a `reserved` si tiene una corrida suspendida. Nunca puede quedar bloqueada para siempre
   (prueba en la tarea 3).
2. **Un miembro vuelve justo cuando vence `resume-minutes`.** No puede haber a la vez una corrida retomada y una
   abandonada. El abandono gana si el vencimiento ya se procesó (prueba en la tarea 7).
3. **El líder se va mientras el grupo espera el pegado.** La corrida empieza con los conectados y el líder queda
   ausente; no se pierde la parcela (prueba en la tarea 5).
4. **Dos portales que se solapan, o un jugador que se queda quieto dentro.** El menú se abre una vez por entrada en la
   región, no en cada movimiento (prueba en la tarea 10).
5. **`keep-inventory: false` y limpieza.** Los objetos sueltos de un jugador se le devuelven antes de borrar entidades
   (prueba en la tarea 9).

---

### Tarea 0: prueba desechable en el banco

Sin TDD: es una prueba para decidir. **Antes de compilar el plugin desechable, pedir el sí de Sack.**

**Archivos:** `E:\Dev\scratchpad\dungeons-fase3-qa\` (nuevo; fuera del repo): plugin desechable `spike/` y notas en
`CONTINUAR.md`. Banco: imagen Paper 26.1.2 y 26.3 como en `E:\Dev\scratchpad\dungeons-fase2-qa` (copiar su
`docker-compose`, no reutilizar sus contenedores).

- [ ] **Paso 1:** plugin desechable con tres comandos:
  - `/spike world`: `WorldCreator` con un `ChunkGenerator` vacío;
  - `/spike capture x1 y1 z1 x2 y2 z2`: `StructureManager#createStructure`, `fill(..., true)` y `saveStructure`;
  - `/spike paste <archivo> <blocksPerTick>`: `BlockSources.read` y escritura por tandas, aire incluido.
- [ ] **Paso 2:** en 26.1.2, construir una región de 120×60×160 con cofres con contenido, un marco y un soporte de
  armadura. Capturarla. Anotar los ms del `fill` y si la API rechaza el tamaño.
- [ ] **Paso 3:** pegarla en el mundo vacío a 20 000 bloques por tick con 1 bot conectado. Anotar ticks totales, TPS
  mínimo (`/tps`) y si los cofres conservan el contenido. Las entidades se crean con `EntitySnapshot`.
- [ ] **Paso 4:** repetir los pasos 2 y 3 en 26.3 por RCON.
- [ ] **Paso 5:** si algo falla (tamaño rechazado, cofres vacíos, TPS < 15), parar y volver a Sack con los datos. Si
  todo va bien, anotar en el ledger los valores medidos y si `blocks-per-tick` cambia.

Esperado: `CONTINUAR.md` con tiempos, TPS y contenido de cofres en las dos versiones.

---

### Tarea 1: `mode: instanced` en el YAML y en el validador

**Archivos:**
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/core/DungeonInstanceSpec.java`
- Modificar:
  - `core/DungeonDefinition.java` (componente nuevo al final y constructor de 20 argumentos que delega con `null`);
  - `core/DungeonParser.java`;
  - `core/DungeonDefinitionWriter.java`;
  - `core/DungeonValidator.java`;
  - `lang/{es,en,pt_BR}.yml` (claves `validate.*`).
- Pruebas: `core/DungeonParserTest.java`, `core/DungeonValidatorTest.java`, `core/DungeonDefinitionTest.java`.

**Interfaces:**
- Produce:
  - `record DungeonInstanceSpec(String template, long timeLimitMillis, int maxInstances)`; `maxInstances <= 0`
    significa sin tope propio, y `template` vacío pasa a `<id>.nbt`.
  - En `DungeonDefinition`: `DungeonInstanceSpec instance()` (nulo en sitio fijo) y `boolean instanced()`.
  - En `DungeonValidator`, un constructor que además recibe
    `Function<DungeonDefinition, Optional<int[]>> templateSize` (ancho, alto, largo) e `int plotSpacing`.

- [ ] **Paso 1:** pruebas en rojo:
  - `parsesInstancedMode`: un YAML con `mode: instanced`, `template: a.nbt`, `time-limit: 40m` y `max-instances: 3` da
    `instanced()`, `template "a.nbt"`, `timeLimitMillis 2_400_000` y `maxInstances 3`;
  - `missingModeIsFixed`: sin `mode`, `instance() == null`;
  - `writerRoundTripsInstance`: escribir y volver a leer conserva el spec.
- [ ] **Paso 2:** pruebas del validador en rojo. Problemas graves (bloquean `playable`):
  - `instanced-no-bounds`;
  - `instanced-no-template`: `templateSize` vacío;
  - `instanced-template-size`: tamaño distinto de `bounds`;
  - `instanced-template-too-big`: ancho o largo + 32 > `plotSpacing`;
  - `instanced-point-outside`: una entrada de sala fuera de `bounds`. En sitio fijo sigue como hoy.
- [ ] **Paso 3:** implementar. El parser acepta `mode: fixed|instanced` (sin distinguir mayúsculas). Un `mode` desconocido
  es el problema grave `unknown-mode`.
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Esperado: todo en verde.
- [ ] **Paso 5:** commit «Dungeons: mode instanced en el YAML y el validador».

---

### Tarea 2: corridas por id y traducción de coordenadas

**Archivos:**
- Crear: `engine/InstancePlacement.java`
- Modificar:
  - `engine/DungeonSession.java` y `engine/DungeonEngine.java`;
  - `registry/BuiltinDungeonActions.java:161`;
  - `listener/DungeonObjectiveListener.java:88`;
  - `command/DungeonCommand.java:88` y `command/DungeonAdminCommand.java:295`;
  - `integration/DungeonsPlaceholders.java:62-90`.
- Pruebas: `engine/InstancePlacementTest.java` (nuevo), `engine/DungeonEngineRoomsTest.java`, `engine/EngineFixture.java`.

**Interfaces:**
- Produce:
  - `record InstancePlacement(World world, int dx, int dy, int dz)` con:
    - `Location at(DungeonPoint p)`: mundo de la parcela y `x+dx, y+dy, z+dz`, con yaw y pitch;
    - `int[] toYaml(int x, int y, int z)`;
    - `boolean inBox(DungeonBounds b, Location l)`;
    - `static InstancePlacement of(World w, DungeonBounds b, int originX, int originZ)`: `dx = originX - b.minX`,
      `dy = 0`, `dz = originZ - b.minZ`.
  - En `DungeonSession`: `InstancePlacement placement()` (nula en sitio fijo) y un constructor que la recibe.
  - En `DungeonEngine`:
    - `Location locate(DungeonSession s, DungeonPoint p)`;
    - `List<DungeonSession> sessionsOf(String dungeonId)`;
    - `Optional<DungeonSession> session(UUID sessionId)`.
  - Se elimina `getSession(String)`; sus tres llamadores pasan a `sessionsOf`.

- [ ] **Paso 1:** pruebas en rojo:
  - `InstancePlacementTest.atTranslatesFromBoundsMinToOrigin`: `bounds` con min (-60, 20, -100) y origen (2048, 0)
    lleva el punto (0, 50, 0) a (2108, 50, 100);
  - `toYamlInvertsAt`;
  - `DungeonEngineRoomsTest.instancedSessionTeleportsIntoPlot`: una sesión con placement mueve al grupo a la
    ubicación traducida, en el mundo de la parcela;
  - `mechanismCoordinatesAreTranslated`: un clic en el bloque traducido cumple `ACTIVATE_MECHANISM` con las
    coordenadas del YAML.
- [ ] **Paso 2:** implementar. Cambios en el motor:
  - todo `toLocation()` del motor pasa por `locate`;
  - las comprobaciones de `bounds` de `DungeonEngine:1061-1068` usan `inBox` cuando hay placement;
  - `SpawnSpots.near` recibe la ubicación ya traducida y una caja traducida.
- [ ] **Paso 3:** en sitio fijo sigue habiendo una sola corrida por mazmorra: `tryEnter` comprueba
  `sessionsOf(id).isEmpty()` y, si no, encola como hoy.
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Esperado: verde, incluidas todas las pruebas de sitio fijo de antes.
- [ ] **Paso 5:** commit «Dungeons: corridas por id y traducción de coordenadas».

---

### Tarea 3: configuración, mundo de instancias y parcelas

**Archivos:**
- Crear:
  - `instance/InstancesConfig.java`, `instance/InstanceWorld.java`, `instance/VoidGenerator.java`;
  - `instance/Plot.java`, `instance/PlotState.java`, `instance/PlotRegistry.java`;
  - `src/main/resources/instances.yml`.
- Modificar: `DungeonsPlugin.java` (cargar la configuración y crear el mundo en `onEnable`, antes de registrar
  oyentes).
- Pruebas: `instance/InstancesConfigTest.java`, `instance/PlotRegistryTest.java`.

**Interfaces:**
- Produce:
  - `record InstancesConfig(String world, int plotSpacing, int maxInstances, int blocksPerTick, int reconnectSeconds,
    int resumeMinutes, boolean keepInventory)`, con `static InstancesConfig from(ConfigurationSection)` y los valores
    por defecto de las restricciones globales.
  - `enum PlotState { FREE, BUILDING, IN_USE, RESERVED }`.
  - `record Plot(int index, String dungeonId, PlotState state, UUID sessionId, int sizeX, int sizeY, int sizeZ, int minY)`,
    con `int originX(int spacing)` (`index * spacing`) y `originZ() == 0`.
  - `PlotRegistry(Path file, InstancesConfig config)` con:
    - `Optional<Plot> allocate(String dungeonId, int perDungeonMax, int[] size, int minY)`: reutiliza primero una
      `FREE` de la misma mazmorra, luego cualquier `FREE` y luego un índice nuevo; vacío si se llega al tope;
    - `void setState(int index, PlotState s, UUID sessionId)`, `void release(int index)`;
    - `List<Plot> all()`, `int[] previousBox(int index)` y `void save()` (con `AtomicFiles`);
    - `void recoverAfterStart(Set<UUID> suspendedSessionIds)`.
  - `InstanceWorld.ensure(Server, InstancesConfig) -> World`: generador vacío, bioma `the_void`, gamerules
    `doMobSpawning false` y `doWeatherCycle false`.

- [ ] **Paso 1:** pruebas en rojo:
  - `defaultsMatchSpec`;
  - `reusesFreePlotOfSameDungeonFirst`;
  - `respectsGlobalAndPerDungeonCaps`;
  - `roundTripsPlotsFile`;
  - `previousBoxRemembersLargerDungeon`: tras liberar una parcela de 200×80×200 y asignarla a una de 100×60×100,
    `previousBox` devuelve 200×80×200.
- [ ] **Paso 2:** prueba en rojo `buildingPlotsRecoverOnStart` (Review Focus 1): en `recoverAfterStart`, una parcela
  `BUILDING` o `IN_USE` sin sesión suspendida pasa a `FREE`, y una con sesión suspendida pasa a `RESERVED`.
- [ ] **Paso 3:** implementar. Generador vacío: `ChunkGenerator` que no genera nada, con `BiomeProvider` fijo en
  `the_void`.
- [ ] **Paso 4:** `./gradlew :dungeons:test` en verde.
- [ ] **Paso 5:** commit «Dungeons: mundo de instancias y parcelas».

---

### Tarea 4: pegado por tandas, captura y D16

**Archivos:**
- Crear:
  - `instance/PastePlan.java`, `instance/BlockPaster.java`, `instance/TemplateCapture.java`;
  - `instance/TemplateEntities.java`;
  - `structure/CustomBlockSource.java`.
- Modificar: `structure/StructurePasteEngine.java` (`NATIVE` y `CUSTOM` pasan por `BlockPaster`; `SCHEMATIC` no cambia).
- Pruebas: `instance/PastePlanTest.java`, `structure/CustomBlockSourceTest.java`.

**Interfaces:**
- Produce:
  - `record Write(int x, int y, int z, BlockData data, BlockState tile)`: coordenadas relativas al origen; `data` nulo
    significa aire.
  - `PastePlan(BlockSource source, int[] clearBox)`: recorre por capas Y y luego Z y X la caja
    `max(source, clearBox)`. Métodos:
    - `List<Write> next(int budget)`;
    - `boolean done()`;
    - `int total()` y `int written()`.
  - `BlockPaster(Plugin plugin, int blocksPerTick)` con
    `void paste(World w, int ox, int oy, int oz, PastePlan plan, IntConsumer percent, Runnable done)`. Escribe por tick
    con `setBlockData(data, false)`, o con `tile.copy(location).update(true, false)` cuando hay `tile`.
  - `TemplateEntities.spawn(File template, World w, int ox, int oy, int oz)`: carga la plantilla con `StructureManager`
    y crea `getEntities()` con `createSnapshot().createEntity(...)`.
  - `TemplateCapture.capture(DungeonBounds b, File out) -> long millis`.
  - `CustomBlockSource(StructureDefinition def, StructureRotation r, Mirror m) implements BlockSource`.

- [ ] **Paso 1:** pruebas en rojo:
  - `coversEveryCellExactlyOnce`: una caja de 3×2×3 con 2 bloques fuente da 18 escrituras sin repetir, 16 de ellas
    de aire;
  - `respectsBudget`: `next(5)` devuelve como mucho 5;
  - `clearBoxExtendsWithAir`: una fuente de 2×2×2 con `clearBox` 4×2×4 da 32 celdas, y las de fuera de la fuente son
    aire;
  - `CustomBlockSourceTest.rotationMatchesOldTransform`: para `CLOCKWISE_90` con `FRONT_BACK`, las posiciones
    coinciden con las de `StructurePasteEngine.transform` de antes.
- [ ] **Paso 2:** implementar `PastePlan` y `CustomBlockSource`. `PastePlan` indexa la fuente en un mapa de
  `long` (posición empaquetada) a `SourceBlock` para buscar en O(1).
- [ ] **Paso 3:** implementar `BlockPaster`, `TemplateEntities` y `TemplateCapture`, sin pruebas unitarias: necesitan
  servidor. Se prueban en la tarea 12. Si la tarea 0 vio un límite de tamaño, `TemplateCapture` captura por trozos
  de 48 y escribe un solo `.nbt` con `structure/nbt/NbtWriter`. Anotar la decisión en el ledger.
- [ ] **Paso 4:** pasar el pegado del administrador (`StructurePasteEngine.place` en `NATIVE` y `CUSTOM`) a
  `BlockPaster`, con `clearBox` nulo, porque el administrador no quiere aire alrededor. `place` sigue devolviendo
  `boolean` y escribe un log al terminar.
- [ ] **Paso 5:** `./gradlew :dungeons:test` en verde.
- [ ] **Paso 6:** commit «Dungeons: pegado por tandas, captura y D16».

---

### Tarea 5: entrar a una instancia

**Archivos:**
- Crear: `instance/InstanceManager.java`, `instance/PlotBuilder.java`.
- Modificar:
  - `engine/DungeonEngine.java`: `tryEnter` para instanced, cola por mazmorra y liberación al acabar;
  - `DungeonsPlugin.java`.
- Pruebas: `instance/InstanceManagerTest.java` (con `EngineFixture` y un `PlotBuilder` falso que llama a `done` al
  momento o cuando la prueba lo pide).

**Interfaces:**
- Consume: `PlotRegistry` y `Plot` (tarea 3), `InstancePlacement.of` (tarea 2), `PastePlan` y `BlockPaster` (tarea 4).
- Produce:
  - `interface PlotBuilder { void build(Plot plot, DungeonDefinition def, IntConsumer percent, Runnable done); }`.
    La implementación real lee la plantilla, pega con `previousBox` como `clearBox` y crea las entidades.
  - `InstanceManager(DungeonEngine, PlotRegistry, PlotBuilder, InstancesConfig, World instanceWorld)` con:
    - `EnterResult enter(Team team, DungeonDefinition def, DungeonDifficulty diff)`;
    - `void release(DungeonSession s)`;
    - `void rebuild(DungeonSession s, Runnable then)`.
  - En `DungeonEngine`:
    - `void startInstanced(DungeonDefinition def, DungeonDifficulty diff, List<UUID> members, InstancePlacement p,
      int roomIndex)`;
    - un oyente de fin de corrida (`Consumer<DungeonSession> onSessionEnded`) que `InstanceManager` usa para liberar.
  - `EnterResult.OK_BUILDING` nuevo.

- [ ] **Paso 1:** pruebas en rojo:
  - `twoTeamsGetTwoPlots`: dos equipos en la misma mazmorra instanced dan dos sesiones con placements distintos;
  - `queuesWhenNoPlotFree`: con `max-instances: 1` del YAML, el segundo equipo da `OK_QUEUED`;
  - `releasePromotesQueue`: al acabar la primera, la cola entra en la parcela liberada;
  - `progressShownWhileBuilding`: los miembros reciben la barra con el porcentaje que da el builder.
- [ ] **Paso 2:** prueba en rojo `leaderQuitsWhileBuilding` (Review Focus 3): si el líder se desconecta antes de
  `done`, la corrida empieza con los demás, el líder queda ausente y la parcela pasa a `IN_USE`.
- [ ] **Paso 3:** implementar la entrada:
  1. Se guarda el punto de vuelta (`ReturnPoint.save`) de cada miembro.
  2. Se asigna la parcela, en estado `BUILDING`.
  3. Se muestra una barra de jefe con el avance.
  4. En `done`: estado `IN_USE`, `startInstanced` en la sala 0 y tickets de chunk sobre la caja.

  El grupo espera donde está: `startInstanced` no lleva al `lobby`.
- [ ] **Paso 4:** implementar la liberación:
  1. Se retiran los tickets.
  2. Se limpia con `PlotCleaner` (tarea 9; hasta entonces, borrar las entidades que no son jugadores).
  3. La parcela pasa a `FREE` y se promueve la cola de esa mazmorra.
- [ ] **Paso 5:** `./gradlew :dungeons:test` en verde.
- [ ] **Paso 6:** commit «Dungeons: entrar a una instancia».

---

### Tarea 6: reconexión (D17)

**Archivos:**
- Modificar:
  - `engine/DungeonSession.java`;
  - `engine/DungeonEngine.java`: derrota, escalado y `tick`;
  - `listener/DungeonPlayerSessionListener.java`.
- Pruebas: `engine/DungeonEngineMembersTest.java`.

**Interfaces:**
- Produce:
  - En `DungeonSession`: `void markAway(UUID id, long now)`, `boolean isAway(UUID id)`, `void markBack(UUID id)`,
    `List<UUID> presentMembers()` y `boolean allAway()`.
  - En `DungeonEngine`: `void onQuit(Player p)` y `void onRejoin(Player p)`.
  - `DungeonEngine` recibe un `IntSupplier reconnectSeconds`.
  - Hook nuevo `Consumer<DungeonSession> onAllAway`; en instanced lo usa la tarea 7.

- [ ] **Paso 1:** pruebas en rojo:
  - `quitMarksAwayInsteadOfLeaving`;
  - `awayMemberDoesNotCountForWipe`: si mueren todos los presentes es derrota aunque haya un ausente vivo;
  - `rejoinWithinWindowTeleportsToCurrentRoom`;
  - `rejoinDeadGoesToCheckpoint`;
  - `awayExpiresIntoLeave`: pasados 300 s, el miembro sale como hoy con `leave`;
  - `allAwayFixedAbandonsAfterWindow`: en sitio fijo, todos ausentes más plazo vencido da `ABANDONED`.
- [ ] **Paso 2:** implementar. `onQuit` sustituye a la llamada a `engine.leave` en el oyente de salida.
- [ ] **Paso 3:** `./gradlew :dungeons:test` en verde.
- [ ] **Paso 4:** commit «Dungeons: reconexión (D17)».

---

### Tarea 7: suspender y retomar

**Archivos:**
- Crear: `instance/SessionRecord.java`, `instance/SessionRecordStore.java`, `instance/SuspendedRuns.java`.
- Modificar:
  - `engine/DungeonEngine.java`: guardar en cada cambio, y `shutdown` suspende las corridas instanced en vez de
    abandonarlas;
  - `instance/InstanceManager.java`;
  - `listener/DungeonPlayerSessionListener.java`;
  - `DungeonsPlugin.java`: cargar los registros en `onEnable`.
- Pruebas: `instance/SessionRecordTest.java`, `instance/SuspendedRunsTest.java`.

**Interfaces:**
- Produce:
  - `record SessionRecord(UUID sessionId, String dungeonId, String difficultyId, int plotIndex, List<UUID> members,
    int checkpointRoomIndex, int retriesUsed, int sharedLivesRemaining, long elapsedMillis,
    Map<UUID, Double> damageContribution)`, con `void save(Path dir)` y `static Optional<SessionRecord> load(Path file)`.
  - `SessionRecordStore(Path dir)` con `save`, `delete(UUID)` y `List<SessionRecord> loadAll()`.
  - `SuspendedRuns(LongSupplier clock, long windowMillis)` con:
    - `void add(SessionRecord r)`;
    - `Optional<SessionRecord> claim(UUID playerId)`: lo quita de la lista; devuelve vacío si ya venció;
    - `List<SessionRecord> expire()`: devuelve y quita los vencidos.
  - En `DungeonEngine`: `void suspend(DungeonSession s)`, sin programar tareas.
  - En `InstanceManager`: `void resume(Player who, SessionRecord r)`.

- [ ] **Paso 1:** pruebas en rojo:
  - `recordRoundTrips`;
  - `windowStartsAtAdd`;
  - `claimAfterExpiryIsEmpty`;
  - `expireOnlyOnce` (Review Focus 2): tras `expire()`, `claim` del mismo grupo da vacío, y al revés.
- [ ] **Paso 2:** pruebas en rojo en `InstanceManagerTest`:
  - `shutdownSuspendsInstancedAndAbandonsFixed`;
  - `resumeStartsAtCheckpointWithRetriesAndLives`;
  - `secondMemberJoinsResumedRun`;
  - `timeLimitPausedWhileSuspended`: `elapsedMillis` no avanza durante la suspensión.
- [ ] **Paso 3:** implementar la suspensión:
  1. Se retiran las criaturas.
  2. La parcela pasa a `RESERVED`.
  3. Se guarda el registro.
  4. Los conectados vuelven a su punto de vuelta.
- [ ] **Paso 4:** implementar el retomar:
  1. `claim`.
  2. Si el jugador está en el mundo de instancias, sale a su punto de vuelta.
  3. `rebuild` de la parcela.
  4. `startInstanced` en el checkpoint, con los campos del registro.
- [ ] **Paso 5:** implementar el vencimiento (`expire` en `tick`): se borra el registro, se libera la parcela y no hay
  recompensa ni enfriamiento. El punto de vuelta del PDC hace el resto al entrar el jugador.
- [ ] **Paso 6:** `./gradlew :dungeons:test` en verde.
- [ ] **Paso 7:** commit «Dungeons: suspender y retomar corridas instanciadas».

---

### Tarea 8: temporizador, reinicio y comandos de administrador

**Archivos:**
- Modificar:
  - `engine/DungeonEngine.java`;
  - `command/DungeonCommand.java` (`restart`) y `command/DungeonAdminCommand.java` (`instance capture|list|reset`);
  - `command-words.yml` (`restart: {es: reiniciar, pt: reiniciar}`, `instance: {es: instancia, pt: instancia}`);
  - lang.
- Pruebas: `engine/DungeonEngineRoomsTest.java`, `instance/InstanceManagerTest.java`.

**Interfaces:**
- Produce:
  - En `InstanceManager`:
    - `RestartResult restart(Player leader)`: `OK`, `NOT_LEADER`, `NOT_INSTANCED` o `NOT_IN_RUN`;
    - `int reset(String target)`: id de sesión, id de mazmorra o `all`; devuelve cuántas corridas cerró.
  - En `DungeonSession`: `long elapsedMillis(long now)`, que excluye el tiempo suspendido.

- [ ] **Paso 1:** pruebas en rojo:
  - `timeLimitFailsRun`: pasado `time-limit`, la corrida acaba en `FAILED`;
  - `barShowsRemaining`;
  - `restartByLeaderRebuildsAndGoesToRoomZero`: no gasta reintentos;
  - `restartByMemberRejected`;
  - `resetAllFreesPlotsAndReturnsPlayers`.
- [ ] **Paso 2:** implementar. `instance list` muestra por parcela: índice, mazmorra, estado, líder y sala actual.
  `capture` avisa del tirón de lag antes de capturar y pide confirmar con el mismo comando y `confirm`.
- [ ] **Paso 3:** `./gradlew :dungeons:test` en verde.
- [ ] **Paso 4:** commit «Dungeons: temporizador, reinicio y comandos de instancias».

---

### Tarea 9: proteger el mundo de instancias, inventarios y limpieza

**Archivos:**
- Crear: `instance/InstanceWorldListener.java`, `instance/PlotCleaner.java`.
- Modificar: `instance/InstanceManager.java`, porque la liberación usa `PlotCleaner`.
- Pruebas: `instance/InstanceWorldListenerTest.java`, `instance/PlotCleanerTest.java`.

**Interfaces:**
- Produce:
  - `PlotCleaner.clean(World w, int[] box, Collection<UUID> members) -> boolean`: no hace nada y devuelve `false` si
    hay un miembro dentro de la caja; si no, borra las entidades que no son jugadores.
  - `InstanceWorldListener(InstancesConfig, DungeonEngine, ...)` atiende estos eventos:
    - `PlayerChangedWorldEvent` y `PlayerJoinEvent` en el mundo de instancias, sin corrida ni permiso
      `rpgrolldungeons.admin.*`: el jugador va a su `ReturnPoint` o al spawn del primer mundo;
    - `PlayerDeathEvent` con `keep-inventory`: `setKeepInventory(true)`, `getDrops().clear()`, `setKeepLevel(true)` y
      `setDroppedExp(0)`;
    - `CreatureSpawnEvent` con motivo `NATURAL`: se cancela.

- [ ] **Paso 1:** pruebas en rojo:
  - `strangerIsSentBack`;
  - `adminMayStay`;
  - `deathKeepsInventory`;
  - `cleanerRefusesWithMemberInside`;
  - `cleanerReturnsPlayerItemsWhenKeepInventoryOff` (Review Focus 5): los objetos sueltos con dueño (`getThrower`)
    vuelven al inventario del dueño, o a sus pies en su punto de vuelta si está lleno, antes de borrar.
- [ ] **Paso 2:** implementar y registrar el oyente en `DungeonsPlugin`.
- [ ] **Paso 3:** `./gradlew :dungeons:test` en verde.
- [ ] **Paso 4:** commit «Dungeons: protección del mundo de instancias y limpieza».

---

### Tarea 10: portal, NPC y menú de entrada

**Archivos:**
- Crear:
  - `access/PortalStore.java`, `access/Portal.java`, `access/PortalListener.java`;
  - `access/DungeonNpcs.java`, `access/NpcListener.java`, `access/PortalWand.java`;
  - `gui/DungeonEntryGUI.java`, `access/EntryService.java`.
- Modificar:
  - `command/DungeonCommand.java`: `handleEnter` pasa a usar `EntryService`;
  - `command/DungeonAdminCommand.java` (`portal wand|set|remove|list`, `npc create|remove`);
  - `command-words.yml`;
  - lang.
- Pruebas: `access/PortalStoreTest.java`, `access/PortalListenerTest.java`, `access/EntryServiceTest.java`.

**Interfaces:**
- Produce:
  - `record Portal(String id, String dungeonId, String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ)`
    con `boolean contains(Location)`.
  - `PortalStore(Path file)` con `add`, `remove(String id)`, `list()` y `Optional<Portal> at(Location)`.
  - `EntryService(DungeonManager, TeamManager, DungeonEngine, InstanceManager, LangManager)` con
    `EnterResult enter(Player p, String dungeonId, String difficultyId)`: hace lo que hoy hace `handleEnter`, con sus
    mensajes, y deriva a `InstanceManager` si la mazmorra es instanced.
  - `DungeonEntryGUI.open(Player p, DungeonDefinition def, EntryService s)`: un botón por dificultad. Al hacer clic se
    llama a `enter`.
  - `DungeonNpcs.create(Location at, DungeonDefinition def) -> Mannequin`: invulnerable, sin gravedad ni empuje, con el
    nombre visible y la clave PDC `rpgroll-dungeons:npc` igual al id de la mazmorra.
  - `PortalWand.give(Player)` y `PortalWand.selection(Player) -> Optional<int[][]>`: clic izquierdo y derecho con la
    vara (vara de blaze con la clave PDC `rpgroll-dungeons:wand`).

- [ ] **Paso 1:** pruebas en rojo:
  - `portalsRoundTrip`;
  - `opensOncePerEntry` (Review Focus 4): moverse dentro de la región no reabre el menú; salir y volver a entrar sí;
    con dos portales solapados se abre solo el primero de la lista;
  - `nonLeaderSeesWaitMessage`;
  - `entryServiceRoutesInstanced`.
- [ ] **Paso 2:** implementar. `PortalListener` solo mira `PlayerMoveEvent` cuando cambia de bloque. `NpcListener`
  atiende `PlayerInteractEntityEvent` sobre entidades con la clave PDC.
- [ ] **Paso 3:** `./gradlew :dungeons:test` en verde.
- [ ] **Paso 4:** commit «Dungeons: portal, NPC y menú de entrada».

---

### Tarea 11: alias, versión y la mazmorra de ejemplo

**Archivos:**
- Crear: `tools/dungeons/ceniza.py`, que genera `dungeons/src/main/resources/instances/templates/trial_of_ash.nbt`
  igual que `tools/dungeons/cripta.py`.
- Modificar:
  - `resources/dungeons/trial_of_ash.yml` (`mode: instanced`, y `bounds` que encierre todas las salas);
  - `DungeonsPlugin.java`: alias `rpgdungeons`, `DIRECTORIES` con `instances/templates` y copia de `instances.yml`;
  - `dungeons/build.gradle.kts` y `plugin.yml` (`1.3.0`).
- Pruebas: `engine/BundledContentTest.java`.

- [ ] **Paso 1:** pruebas en rojo:
  - `trialOfAshIsInstancedAndPlayable`: el validador, con el tamaño leído del `.nbt` de recursos, no da problemas
    graves;
  - `goblinDenStaysFixed`.
- [ ] **Paso 2:** escribir `ceniza.py`. El diseño de la construcción es libre: una sala por cada sala del YAML, unidas
  por pasillos, con cofres decorativos y antorchas. Las coordenadas de las salas del YAML caen dentro y sobre suelo.
  Generar el `.nbt` y ajustar el YAML.
- [ ] **Paso 3:** alias y versión.
- [ ] **Paso 4:** `./gradlew :dungeons:test` en verde.
- [ ] **Paso 5:** commit «Dungeons 1.3.0: trial_of_ash instanciada, alias y versión».

---

### Tarea 12: banco completo

Sin TDD. **Compilar el jar de desarrollo para el banco requiere el sí de Sack.**

**Archivos:** `E:\Dev\scratchpad\dungeons-fase3-qa\` (scripts de bots como `dungeons-fase2-qa\scripts\qa.js` y la
tabla de resultados en `CONTINUAR.md`).

- [ ] **Paso 1:** en 26.1.2, con bots, una fila por caso en `CONTINUAR.md`:
  - dos grupos a la vez en `trial_of_ash`;
  - cola llena y promoción;
  - barra de avance y TPS mínimo durante el pegado;
  - desconectar y volver dentro del plazo, y fuera del plazo;
  - todo el grupo fuera, suspensión y vuelta;
  - `docker kill` a mitad de corrida y retomar en el checkpoint;
  - plazo de retomar vencido y punto de vuelta;
  - `time-limit`;
  - `/dungeon restart` y `instance reset all`;
  - portal y NPC;
  - un extraño que entra al mundo de instancias por `/tp`;
  - morir con `keep-inventory`;
  - `goblin_den` de sitio fijo igual que antes;
  - pegado del administrador de una estructura `NATIVE` (D16);
  - `capture` de una región real y entrar con su plantilla.
- [ ] **Paso 2:** en 26.3, por RCON: crear el mundo, `capture`, entrar, `docker kill`, retomar y TPS del pegado.
- [ ] **Paso 3:** cada fallo se reproduce con una prueba en rojo antes de arreglarlo, en la tarea que posee el código,
  y se anota en el ledger.
- [ ] **Paso 4:** comprobar llamadas a la Lib frente a la 1.1.14 (`javap` del jar de desarrollo contra
  `1c5e8d9c`).

Esperado: todas las filas en verde o anotadas como sin probar, con su motivo. Bedrock y cliente real quedan como sin
probar.

---

### Tarea 13: docs, CHANGELOG y notas de tienda

**Archivos:**
- Modificar:
  - `docs/dungeons/CHANGELOG.md` (1.3.0, con el cambio de reconexión para quien ya la compró);
  - `docs/superpowers/specs/2026-12-03-dungeons-auditoria.md`: estado de la fase 3, y además corregir el párrafo de
    la fase 2, que dice «sin desplegar» y «Falta compilar…».
- Crear:
  - en el worktree de RPGRollDocs, una rama `dungeons-130` con la página de instancias;
  - `E:\Dev\scratchpad\shop-structures\.rel\notas-dungeons130.mjs`, sin ejecutar.

- [ ] **Paso 1:** escribir los tres textos. Las notas cuentan cómo pasar una mazmorra a instanced: `capture`, después
  `mode: instanced` y después `validate`.
- [ ] **Paso 2:** commit «Dungeons 1.3.0: CHANGELOG y estado de la auditoría».
- [ ] **Paso 3:** parar. Compilar el jar de venta, publicar (tienda, docs, GitHub), desplegar y crear
  `rpgroll_instances` en main se hacen solo con el sí de Sack.
