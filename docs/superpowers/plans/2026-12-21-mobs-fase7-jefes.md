# Mobs 1.8.0: jefes con altar — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (ejecución nativa, sin subagentes, por
> decisión de Sack). Los pasos usan casillas (`- [ ]`).

**Goal:** que un jugador invoque a un jefe en un altar y lo gane aprendiendo a apartarse de ataques que se ven venir.

**Architecture:** los ataques son parte de `MobDefinition` (`attacks:`) y los ejecuta un `AttackRunner` al que llama
`MobAITask`; geometría y elección son clases puras. El altar y la arena van aparte, en `encounter/`: un `EncounterService`
crea el jefe con `MobEngine.spawnMob`, decide a quién puede dañar y quién cobra, y lo limpia todo al acabar. Sin encuentro
(Dungeons, Disasters, comando) los ataques funcionan igual.

**Tech Stack:** Java 25, Paper 26.1.x, JUnit 5 + Mockito, Python para modelos y fondos.

**Spec:** `docs/superpowers/specs/2026-12-21-mobs-fase7-jefes-design.md`.

## Global Constraints

- Java solo contiene mecanismos; qué, cuánto y cuándo, en YAML.
- Un mob sin `attacks:` se comporta como en la 1.7.0, salvo que sus `dialogues:` ahora se dicen.
- `overhaul.bosses`: `true` en instalación nueva, `false` al actualizar. Apagado: ni altares ni `/altares`.
- Aviso mínimo de un ataque: 0,6 s. Ningún ataque pone, rompe ni quema bloques. Solo alcanza a jugadores en supervivencia o
  aventura.
- La ofrenda solo se gasta si el altar abre.
- No cambia ninguna firma que usen Dungeons, Disasters o Traders. El código de RPGRoll-Lib no se toca.
- `./gradlew :mobs:test --offline -q` sí; `:mobs:jar`, solo tras el OK de Sack. Sin push.
- Textos en es, en y pt_BR. Nada copiado de Mojang ni de otros mods.
- Rama `mobs-jefes`. Paquete base `com.sack.rpgroll.mobs` (abajo, `…`).

## Decisiones mías al planear

1. **Mobs 1.8.0 exige RPGRoll-Lib 1.1.15** (`LibVersion.atLeast`). El fondo de `/altares` va en el jar, y solo desde esa Lib un
   jugador sin el paquete ve un menú normal en vez de cuadros. Ya está publicada; en main habrá que subirla antes.
2. **Dentro de un encuentro, el jefe solo recibe daño de participantes**, más fuego, veneno, wither y magia. Lava, caída,
   asfixia, explosiones de bloques y otras criaturas no le hacen nada: así no hay granja. `/kill` sí funciona.
3. **El golpe se decide al acabar el aviso con la forma fijada al empezar.** El jefe mira hacia donde apuntó.
4. **Las esperas de los ataques y el descanso viven en memoria**, como las de las habilidades.
5. **La espera del jugador es una por jefe**, guardada en su PDC como hora de fin.
6. **La ofrenda al apagar** se suelta como ítem en el altar dentro de `onDisable`, antes de quitar al jefe.

## Review Focus

1. El objetivo muere, se desconecta o cambia de mundo a mitad de un aviso: el ataque acaba sin error y el jefe sigue (Tarea 3).
2. `/mobadmin reload` con una pelea en marcha: sigue con los números nuevos, o termina y devuelve la ofrenda si el jefe o el
   altar ya no existen (Tarea 6).
3. Dos jugadores pulsan el altar en el mismo tick, o uno con la ofrenda justa en la otra mano: un solo jefe y una sola ofrenda
   gastada (Tarea 5).
4. Todos los participantes mueren en el mismo golpe que mata al jefe: cobran igual (Tarea 7).
5. El editor en juego guarda un jefe con `attacks:`: no se pierde nada (Tarea 1).

---

### Task 1: Leer y guardar los ataques

**Files:** Create `…/attack/{AttackDefinition,AttackSet,AttackParser}.java`. Modify `core/{MobDefinition,MobPhase,MobParser,
MobDefinitionWriter}.java`, `gui/editor/MobEditorSession.java`. Test: `attack/AttackParserTest`, `core/MobDefinitionWriterTest`.

**Produces:**
- `record AttackDefinition(String id, double weight, long cooldownMillis, double minRange, double maxRange, Shape shape,
  boolean atTarget, double size, double width, double angle, double inner, int maxMarks, int warnTicks, String particle,
  String sound, String animation, List<MobAction> start, List<MobAction> hit, List<MobAction> end)`;
  `enum Shape { CIRCLE, CONE, LINE, RING, MARKS }`. Defectos: peso 10, espera 0, distancia 0-16, tamaño 4, ancho 2 (LINE),
  ángulo 90 (CONE), hueco 2 (RING), 8 marcas, aviso 24 ticks.
- `record AttackSet(long everyMillis, List<AttackDefinition> list)`; `EMPTY`; `boolean isEmpty()`.
- `AttackParser.parse(ConfigurationSection)` → `AttackSet`. `warn` por debajo de 12 ticks se sube a 12.
- `MobDefinition` gana `AttackSet attacks`; `MobPhase` gana `Long attackEveryMillis` (null = el del jefe),
  `Map<String, Double> attackWeights` y `long invulnerableMillis`. En YAML: `attacks: {every: 3s, root_slam: 20}` y
  `invulnerable: 2s`. **Los constructores actuales se conservan** con `AttackSet.EMPTY`, `null`, `Map.of()` y `0`.

- [ ] Pruebas:
  - `AttackParserTest`: `readsEveryKey`; `missingKeysUseDefaults`; `warnIsNeverUnder12Ticks`; `rangeIsANumberOrARange`
    (`7` = 0-7); `anUnknownShapeIsSkippedWithItsName` (lanza `IllegalArgumentException` con id y forma).
  - `MobDefinitionWriterTest.attacksSurviveASave`: leer el jefe de prueba con todas las claves, guardar, leer: `attacks` y
    `phases` iguales. También a través de `MobEditorSession` sin tocar nada.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): ataques de jefe en el YAML`.

### Task 2: Geometría y elección

**Files:** Create `…/attack/{AttackArea,AttackPicker}.java`. Test: `AttackAreaTest`, `AttackPickerTest`.

**Produces:**
- `record AttackArea(Shape shape, double x, double y, double z, double dirX, double dirZ, double size, double width,
  double angle, double inner)`; `boolean contains(double px, double py, double pz)`: en horizontal según la forma y a ±3
  bloques de altura; `List<double[]> outline(int points)`: puntos `{x, z}` del borde.
- `AttackPicker.pick(List<AttackDefinition> attacks, Map<String, Double> weights, double distance, Predicate<String>
  onCooldown, List<String> lastTwo, DoubleSupplier random)` → `Optional<AttackDefinition>`. `weights` sustituye al peso; 0 lo
  quita.

- [ ] Pruebas:
  - `AttackAreaTest` (origen 0,64,0; dirección +z): `circle` (4,9 dentro de 5; 5,1 fuera); `cone` de 90° (3,3 dentro; 3,-3
    fuera); `line` larga 10 ancha 2 (0,9 dentro; 1,1 en x fuera; 0,-1 fuera); `ring` 2-6 (1 fuera; 4 dentro; 7 fuera);
    `aboveIsOut` (4 bloques arriba, fuera); `outlineIsOnTheEdge` (cada punto a la distancia del borde ± 0,01).
  - `AttackPickerTest`: `byWeight`; `phaseWeightWins`; `outOfRangeOrCoolingDownIsOut`; `neverThreeInARow`;
    `threeInARowIfItIsTheOnlyOne`; `nothingFits`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): formas y elección de ataques`.

### Task 3: Ejecutar un ataque

**Files:** Create `…/attack/AttackRunner.java`. Modify `engine/{MobEngine,ActiveMobState}.java`, `listener/{MobAITask,
MobCombatListener}.java`, `MobsPlugin.java`. Test: `attack/AttackRunnerTest`, `engine/PhaseInvulnerableTest`,
`engine/DialoguesTest`.

**Consumes:** Tareas 1 y 2; `TempBlocks.later(Runnable, long)`; `ActionRegistry.executeAll(List<MobAction>,
MobActionContext)`; `ModelsIntegration.play(LivingEntity, String, boolean)`; `OverhaulActions.particle(String)`.

**Produces:**
- `AttackRunner(ActionRegistry actions, BiConsumer<Runnable, Long> later, LongSupplier clock, DoubleSupplier random)`.
  `boolean tick(LivingEntity mob, MobDefinition definition, ActiveMobState state, LivingEntity target, Collection<Player>
  reachable)`: devuelve `true` mientras avisa, y entonces `MobAITask` no lo mueve ni le deja golpear.
- Orden de un ataque: elegir, mirar al objetivo, fijar áreas, `start` + sonido + animación, redibujar el borde cada 5 ticks,
  y a los `warnTicks`: `hit` por cada jugador dentro (en un ataque de marcas, una vez aunque se solapen) y `end`.
- Las acciones de `hit` y `end` corren dentro de `ScriptedDamage.run`, y el `amount` de `DAMAGE` se multiplica por el
  multiplicador de daño de la fase.
- `ActiveMobState`: `attackingUntil`, `nextAttackMillis`, `lastAttacks`, `invulnerableUntil`.
- `MobEngine.audience(BiFunction<LivingEntity, MobDefinition, Collection<Player>>)`: a quién alcanza y a quién persigue. Por
  defecto, los jugadores válidos en `aggro-range`; la Tarea 6 lo cambia para un encuentro.
- `MobEngine.say(LivingEntity, MobDefinition, MobTrigger, String phaseId)`: `dialogues` con ese `phase` o, si no hay, con ese
  disparador. En un cambio de fase, si la fase tiene `dialogue` se dice solo ese.
- `MobCombatListener.onDamage` cancela el daño mientras dura `invulnerableUntil`, salvo `KILL` y `VOID`.

- [ ] Pruebas (`FakeMob` y reloj falso):
  - `AttackRunnerTest`: `warnsBeforeItHurts` (nada antes del último tick, daño en él); `whoLeavesIsSafe`;
    `theAreaDoesNotFollow`; `overlappingMarksHitOnce`; `onlyPlayersInSurvival`; `oneAtATime`; `waitsBetweenAttacks`;
    `aDeadMobEndsQuietly`; `aGoneTargetEndsQuietly`; `phaseMultipliesTheDamage`; `withoutAttacksItDoesNothing`.
  - `PhaseInvulnerableTest`: `noDamageRightAfterThePhase`, `killStillWorks`, `zeroByDefault`.
  - `DialoguesTest`: `saysSpawnAndDeath`, `phaseLineWinsOverTheTrigger`, `onlyOneLinePerPhase`.
- [ ] Correr → FAIL. Implementar. → PASS toda la suite. Commit `feat(mobs): los jefes avisan antes de golpear`.

### Task 4: Altares y encuentros en YAML

**Files:** Create `…/encounter/{EncounterDefinition,EncounterParser,EncounterManager,AltarShape,AltarCheck}.java`. Modify
`overhaul/{ContentPack,OverhaulConfig}.java`, `overhaul/spawn/PerformanceSettings.java`, `resources/{config,performance}.yml`.
Test: `EncounterParserTest`, `AltarCheckTest`, `OverhaulConfigTest`.

**Produces:**
- `record EncounterDefinition(String id, String mobId, String center, String corners, String offeringItem, int offeringAmount,
  Set<String> biomes, Integer minY, Integer maxY, Time time, Set<String> regions, double radius, int minOpenHeight,
  double healthPerExtraPlayer, long playerCooldownMillis, double minContribution, boolean allowProtected) implements
  RPGContent`; `enum Time { ANY, DAY, NIGHT }`. `biomes` y `regions` vacíos = en cualquiera.
- `EncounterManager extends ContentManager<EncounterDefinition>`: carpeta `encounters`, contenido opcional.
  `Optional<EncounterDefinition> at(Block center)`: bloque central y las cuatro diagonales; varios con la misma forma, gana el
  que cumple el bioma.
- `AltarCheck.reason(EncounterDefinition, Site, Limits)` → `Optional<Reason>`, puro. `record Site(String biome, int y, boolean
  day, Set<String> regions, double openShare, double nearestFight, int fights, boolean protectedLand, long cooldownLeft)`;
  `enum Reason { OFF, COOLDOWN, BIOME, HEIGHT, TIME, REGION, PROTECTED, NO_ROOM, TOO_CLOSE, TOO_MANY }`, en ese orden.
- `PerformanceSettings` gana `Encounters(int maxActive, int maxMinutes)`: 3 y 30.
- `OverhaulConfig.SWITCHES` gana `overhaul.bosses`; `ContentPack.FOLDERS`, `encounters`.

- [ ] Pruebas:
  - `EncounterParserTest`: `readsEveryKey`; `missingKeysUseDefaults`; `needsMobAltarAndOffering`.
  - `AltarCheckTest`: una por `Reason`; `allowProtectedOpensIt`; `everythingFineOpens`; `cooldownIsSaidFirst`.
  - `OverhaulConfigTest`: `bossesStartOffWhenUpdating`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): altares de jefe en encounters/`.

### Task 5: Invocar en el altar

**Files:** Create `…/encounter/{AltarListener,EncounterService,Encounter}.java`. Modify `MobsPlugin.java`, `overhaul/Overhaul.java`,
`lang/{es,en,pt_BR}.yml`. Test: `AltarListenerTest`, `EncounterStartTest`.

**Consumes:** Tarea 4; `MobEngine.spawnMob(MobDefinition, Location)`; `ProtectedLand.covers(Block)`;
`ItemsIntegration.resolveItemStack(String)`; `DifficultyService.at(Location)`.

**Produces:**
- `AltarListener`: clic derecho con la mano principal en el bloque central. Sin ofrenda: dice qué pide. Con ella:
  `EncounterService.start`. Cancela la interacción solo si hay altar.
- `EncounterService.start(Player, EncounterDefinition, Block)` → `Optional<Reason>`; `startHere(EncounterDefinition,
  Location)` para el comando; `stop(Encounter, End)`; `Collection<Encounter> active()`; `stopAll()` en `onDisable`.
  `enum End { WON, ABANDONED, TIME, STOPPED }`.
- La ofrenda se quita en el mismo tick en que se registra la pelea. Cuenta atrás de 5 s; el jefe aparece a 3 bloques del altar.
  Si no aparece, la ofrenda vuelve y se dice.
- Vida: `base · (1 + min(extra, 7) · healthPerExtraPlayer) · factor`, con el factor de dificultad solo si está encendida.
  Jefe con `setPersistent(false)`.

- [ ] Pruebas: `withoutTheOfferingItSaysWhat`; `aClosedAltarKeepsTheOffering`; `startsOnceForTwoClicks`;
  `offeringInTheOffHandDoesNotCount`; `returnsTheOfferingIfTheBossCannotAppear`; `healthGrowsWithTheGroup` (250, 3
  jugadores, 0,6 → 550; 20 jugadores → 1300); `switchedOffItIsJustABlock`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): invocar a un jefe en su altar`.

### Task 6: La arena

**Files:** Modify `encounter/{Encounter,EncounterService}.java`, `engine/MobEngine.java`. Create
`…/encounter/EncounterListener.java`. Test: `ArenaTest`, `EncounterDamageTest`, `EncounterReloadTest`.

**Produces:**
- `EncounterService.tick()` cada 10 ticks: participantes (dentro del radio en horizontal y a ±16 de altura), borde dibujado con
  un cuarto de los puntos por pasada, barra de jefe a todos ellos y quitada a quien sale.
- `ABANDONED` a los 15 s seguidos sin participantes; `TIME` a los `maxMinutes`.
- El jefe vuelve al centro si sale. Con 10 s sin camino a ningún participante (`Pathfinder.findPath` nulo o que no llega a 3
  bloques), usa `BLINK_NEAR` contra el más cercano.
- `EncounterListener`, `EntityDamageEvent` en `LOWEST`: según la decisión 2. `MobEngine.audience` devuelve solo participantes.
- `stop` quita jefe, invocados, barra y tarea. Con `STOPPED` devuelve la ofrenda.
- Al recargar: cada pelea vuelve a leer su definición; si falta el altar o el mob, `STOPPED`.

- [ ] Pruebas:
  - `ArenaTest`: `fifteenSecondsAlone`; `comingBackResetsTheCount`; `joiningLateCounts`; `creativeAndSpectatorDoNotCount`;
    `theBossComesBack`; `timeRunsOut`; `aTowerGetsAVisit`.
  - `EncounterDamageTest`: `arrowsFromOutsideDoNothing`; `fireAndPoisonCount`; `lavaFallAndMobsDoNot`; `killWorks`;
    `aBossWithoutEncounterIsUntouched`.
  - `EncounterReloadTest`: `keepsGoing`; `endsAndReturnsTheOfferingIfTheMobIsGone`; `disableDropsTheOffering`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): arena de jefe sin trampas`.

### Task 7: Premio

**Files:** Create `…/encounter/BossCooldowns.java`. Modify `engine/{MobEngine,ActiveMobState}.java`,
`encounter/EncounterListener.java`. Test: `EncounterLootTest`, `BossCooldownsTest`.

**Produces:**
- `ActiveMobState.winners(Set<UUID>)`: si está puesto, `PER_PLAYER` va a cada uno y `SHARED` a uno al azar por entrada. Sin
  él, el reparto de hoy.
- Al morir el jefe (`EntityDeathEvent` en `LOWEST`): ganadores = quien aportó `minContribution` % de la vida máxima, conectado y
  sin espera. Vale aunque esté muerto o fuera.
- `BossCooldowns`: PDC del jugador `rpgroll-mobs:boss_<id>` (LONG, hora de fin). `long left(Player, String)`, `start(…)`.
- Mensaje a cada ganador, y a quien no llegó o está en espera, con el motivo.

- [ ] Pruebas: `everyWinnerGetsTheirs`; `sharedGoesToOneWinner`; `underFivePercentGetsNothing`; `onCooldownGetsNothing`;
  `winsEvenIfDead`; `withoutEncounterLootIsAsBefore`; `cooldownIsPerBoss`; `aPastCooldownIsOver`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): premio de jefe por participación`.

### Task 8: `/altares`, comando y validador

**Files:** Create `…/encounter/{AltarsGUI,AltarsCommand}.java`, `tools/mobs/menus.py`, `resources/resourcepack/`. Modify
`gui/MobMenus.java`, `MobsPlugin.java`, `command/MobAdminCommand.java`, `overhaul/command/OverhaulValidator.java`, `lang/*`,
`resources/plugin.yml`. Test: `gui/MenuBackgroundIdsTest`, `gui/AltarsGUITest`, `overhaul/command/BossValidatorTest`.

**Produces:**
- `AltarsGUI extends PaginatedGUI`, fondo `altares`: una ficha por jefe con altar por capas, ofrenda, bioma traducido, altura,
  hora y espera restante. Solo clic izquierdo, que no hace nada más que leer. `/altares` (alias `/altars`) con
  `BrigadierCommands`, como `/bestiario`.
- `tools/mobs/menus.py`: el fondo `altares` con el generador que usa `tools/dungeons/menus.py`, familia propia «altar» (piedra
  tallada y velas). `MobMenus` registra `MenuSkin.of(configurado, JAR_PACK, servido)`, como Dungeons en `main`. Los demás
  menús de Mobs no cambian. `LibVersion.atLeast(this, "1.1.15")` al arrancar.
- `/mobadmin encounter list|start <id>|stop`, con autocompletado.
- `OverhaulValidator.validateBosses(...)`: ataque sin `hit` ni `end`; animación que no está en su `.bbmodel`; ningún ataque con
  `MARKS`, o con `atTarget` y alcance de 12 o más; mob, bloque, bioma, ítem o región que no existe; peso de fase para un
  ataque que no existe.

- [ ] Pruebas: el fondo existe y sus casillas son las de la GUI; `showsTheTimeLeft`; un caso por aviso del validador;
  `theBundledBossesAreClean`.
- [ ] Vista previa del fondo a Sack con `SendUserFile`. Correr → FAIL. Implementar. → PASS. Commit
  `feat(mobs): menú de altares, comando y validador`.

### Task 9: Guardián del bosque, de principio a fin

**Files:** Create `resources/mobs/bosses/forest_guardian.yml`, `resources/encounters/forest_guardian.yml`, `tools/mobs/jefes.py`,
`resources/models/rpgroll_forest_guardian.bbmodel`. Modify `mobs/build.gradle.kts` (1.8.0), `lang/*`, `docs/mobs/crear-criaturas.md`.

- [ ] Modelo con la skill `minecraft-models`: `idle`, `walk`, `attack`, `death`, `slam`, `roots`, `sweep`, `thorns`, cada una con la
  duración de su aviso. Vista previa a Sack.
- [ ] YAML según la tabla de la spec: 250 de vida; `slam` CIRCLE 5, `roots` MARKS 2 con lentitud, `sweep` CONE 6, `thorns` RING
  2-7 solo en la segunda fase. `BundledContentTest` y `theBundledBossesAreClean` → PASS. Commit.
- [ ] **Parar y pedir a Sack el OK del jar de desarrollo, el banco y el cliente.**
- [ ] Banco 26.1.2: aviso medido (±100 ms), bot quieto y bot que se aparta, abandono, muerte, reinicio, caída del servidor, flecha
  de fuera, torre, terreno de GriefPrevention, premio y espera, `/mobadmin reload` a media pelea. Jotunn, Archiliche y Wyrm con
  su YAML de producción: mismos daños y habilidades que en la 1.7.0; se oyen sus frases.
- [ ] Una sala de jefe de Dungeons 1.4.0 con el Guardián: sin arena, ataca y la sala se completa.
- [ ] Cliente 26.3: modelo, animaciones, avisos de día y de noche, borde, barra y `/altares`. Capturas para Sack. Ajustes en YAML.

### Task 10: Rey de las criptas y Señor infernal

**Files:** Create los YAML, encuentros y modelos de `crypt_king` y `infernal_lord`. Modify `tools/mobs/jefes.py`, `lang/*`.

- [ ] Los dos según la tabla de la spec. Rey: 400, `lunge` LINE, `slash` CONE, `call_guard` (`SUMMON` de 4 esqueletos con `minions:
  true` en `start`), `grave` MARKS; altar con `max-y: 0`. Señor: 600, `fire_lance` LINE, `ember_rain` MARKS, `shockwave` RING,
  `leap` CIRCLE en el objetivo.
- [ ] El arranque del `leap` es un salto de verdad: `LEAP` en `start`, y el golpe cae donde apuntó.
- [ ] Bancos 26.1.2 y 26.3 y cliente (el mismo OK de la Tarea 9 si Sack lo da para los tres; si no, pedirlo). Duración de la pelea
  con el equipo de la spec: 2 a 4 minutos, medida con el daño por segundo de `Endurance`. Coste por tick con 3 peleas a la vez.
- [ ] Commit `feat(mobs): Rey de las criptas y Señor infernal`.

### Task 11: Cierre

- [ ] Suites `:mobs`, `:dungeons`, `:disasters`, `:traders`, `:licensing` en paralelo. Revisión propia de la rama entera con las
  cinco líneas del Review Focus. Arreglos con su prueba.
- [ ] Actualizar `QA.md` del banco, ledger y memoria. Informe a Sack.
- [ ] Unir a main y push, jar de venta, tienda, docs, y despliegue (con la Lib 1.1.15 en main): cada uno con su OK.
