# RPGRoll-Traps 1.2.0 — trampas de jugador · Plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Que los jugadores crafteen, coloquen y camuflen trampas con dueño (dueño y aliados a salvo, granjas de mobs
con pinchos), con un listener indexado por chunk, guardado diferido y ocho trampas nuevas con modelo.

**Architecture:** Se amplía el módulo `traps` sin dependencias nuevas. Los datos nuevos siguen el patrón de registro
lateral de `ItemModels` (para no tocar los 23 constructores de `PlacedTrap`/`TrapDefinition`); las reglas (quién
dispara, camuflaje, receta, crédito de daño) viven en clases puras con pruebas JUnit + Mockito, y los listeners solo
traducen eventos de Bukkit a esas reglas.

**Tech Stack:** Paper 26.1.2, Java 25, Gradle (`./gradlew --offline -q :traps:test`), JUnit 5, Mockito. Sin MockBukkit:
`ItemStack` y `Material#isOccluding` necesitan servidor, así que lo que dependa de ellos se prueba en el banco.

**Spec:** `docs/superpowers/specs/2026-11-28-traps-jugadores-design.md` (aprobado por Sack el 2026-11-28).

## Global Constraints

- Paper 26.1.2, Java 25. RPGRoll-Guilds sigue siendo dependencia blanda por reflexión (sin Guilds: solo el dueño).
- `locations.yml` viejos cargan sin cambios; una trampa sin dueño se comporta exactamente como hoy.
- Textos de jugador en `lang/es.yml`, `lang/en.yml` y `lang/pt_BR.yml` (las tres a la vez).
- Compilar un jar exige preguntar a Sack; `./gradlew --offline -q :traps:test` no.
- Versión `1.2.0` en `traps/build.gradle.kts` y `plugin.yml`.
- `config.yml` nuevo, valores por defecto exactos: `players.max-traps-per-player: 8`, `players.mobs-trigger: true`,
  `players.explosion-immune: true`, `players.piston-immune: true`, `players.recipes: true`,
  `storage.save-delay-seconds: 5`. Permiso de límite: `rpgrolltraps.limit.bypass`.
- Trampas con dueño: nunca rompen bloques, no siguen `chain`, filtran víctimas de área con las mismas reglas que el
  disparo, y el PvP se mira por acción (solo las dañinas se saltan a jugadores con `World#getPVP()` falso).
- Pinchos: hierro sin experiencia; oro suelta experiencia; diamante atribuido al dueño conectado (con el dueño
  desconectado, como oro). No empujan.
- Camuflaje: gasta 1 bloque (no en creativo), devuelve el anterior; solo bloques sólidos de cubo completo, sin tile
  entity ni gravedad. Intruso que rompe: dispara si está armada y no suelta nada.
- Trampa gastada: el bloque vuelve al camuflaje (o `item.block`) antes de quitarla.

## Review Focus

1. **Caída del servidor entre guardados:** colocar o recoger una trampa debe quedar en disco enseguida (si no, al
   reiniciar se pierde el ítem o reaparece la trampa ya devuelta = duplicado); solo cargas, estado y cooldown se
   agrupan. → prueba en Task 2.
2. **Dueño desconectado:** la trampa sigue disparando; el daño va sin causante y los pinchos de diamante se comportan
   como los de oro. → prueba en Task 5.
3. **Ítem de una trampa que ya no existe** (YAML borrado + reload): no se coloca, avisa y el ítem no se borra. →
   prueba en Task 6.
4. **Colocar sobre una trampa ya existente** o en el mismo bloque: se rechaza, nunca dos trampas en un bloque. →
   prueba en Task 7.
5. **Camuflar durante el cooldown:** se guarda el camuflaje nuevo pero el bloque no cambia hasta rearmarse (no pisa
   el `revealed-material`). → prueba en Task 7.

---

### Task 1: Datos de trampa de jugador (dueño, camuflaje, sección `item:`)

**Files:**
- Modify: `traps/src/main/java/com/sack/rpgroll/traps/location/PlacedTrap.java`
- Modify: `traps/src/main/java/com/sack/rpgroll/traps/location/PlacedTrapManager.java` (load/save)
- Create: `traps/src/main/java/com/sack/rpgroll/traps/item/TrapItemConfig.java`
- Create: `traps/src/main/java/com/sack/rpgroll/traps/item/TrapRecipeRules.java`
- Modify: `traps/src/main/java/com/sack/rpgroll/traps/core/TrapParser.java`, `TrapDefinitionWriter.java`
- Test: `PlacedTrapManagerTest`, `TrapParserTest`, new `TrapRecipeRulesTest`

**Interfaces:**
- Produces:
  - `PlacedTrap` gana dos componentes al final: `UUID owner`, `Material camouflage` (ambos nullable). Se conserva un
    constructor de 12 argumentos que delega con `null, null`. Nuevos: `boolean isOwned()`,
    `PlacedTrap withCamouflage(Material)`; todos los `with*` existentes conservan `owner` y `camouflage`.
  - `record TrapItemConfig(boolean playerPlaceable, Material block, List<String> recipeShape,
    Map<Character, Material> recipeKeys, double detailScale, double detailYOffset, boolean detailFull)`;
    `static TrapItemConfig none()`; registro lateral `TrapItemConfig.register(String trapId, TrapItemConfig)`,
    `static Optional<TrapItemConfig> of(String trapId)`, `static Set<String> placeableIds()`.
  - `TrapRecipeRules.problem(List<String> shape, Map<Character, Material> keys) -> Optional<String>`: mismas reglas que
    `structures/.../WorkbenchRecipe.problem` (1-3 filas de igual ancho 1-3, cada letra con clave, cada clave usada),
    copiadas, sin depender de Structures.

- [ ] **Step 1: Pruebas que fallan**

```java
// PlacedTrapManagerTest
@Test void oldFileLoadsWithoutOwner()   // locations.yml sin owner/camouflage -> owner()==null, camouflage()==null, isOwned()==false
@Test void ownerAndCamouflageRoundTrip() // addPoint + withCamouflage(DIAMOND_BLOCK) con owner -> save -> load -> mismos valores
// TrapParserTest
@Test void parsesItemSection()   // item: {player-placeable: true, block: SMOOTH_STONE, recipe:{shape:["ITI","TPT","ITI"], keys:{I: IRON_INGOT, T: TNT, P: STONE_PRESSURE_PLATE}}}
                                 // -> of("landmine").get().playerPlaceable()==true, block()==SMOOTH_STONE, recipeKeys().get('T')==TNT
@Test void invalidRecipeKeepsItemWithoutRecipe() // shape con letra sin clave -> playerPlaceable()==true, recipeShape().isEmpty()
@Test void noItemSectionMeansNotPlaceable()       // of(id).isEmpty() || !playerPlaceable()
@Test void writerKeepsItemSection()               // TrapDefinitionWriter guarda y vuelve a parsear igual
// TrapRecipeRulesTest
@Test void acceptsValidShape(); @Test void rejectsUnusedKey(); @Test void rejectsLetterWithoutKey(); @Test void rejectsRaggedRows();
```

Defaults del parser: `block` = `SMOOTH_STONE`, `detail.scale` = 0.5, `detail.y-offset` = 0.0, `detail.full` = false.
Claves YAML: `item.player-placeable`, `item.block`, `item.recipe.shape`, `item.recipe.keys`, `item.detail.scale`,
`item.detail.y-offset`, `item.detail.full`. Una receta inválida avisa en el log con el motivo de `problem()`.

- [ ] **Step 2:** `./gradlew --offline -q :traps:test` → FAIL (símbolos que no existen).
- [ ] **Step 3:** Implementar. `locations.yml`: claves `owner` (UUID en texto) y `camouflage` (nombre de Material); se
  omiten si son null.
- [ ] **Step 4:** `./gradlew --offline -q :traps:test` → PASS.
- [ ] **Step 5:** Commit `traps: dueño, camuflaje y sección item de las trampas`.

### Task 2: Índice por chunk y guardado diferido

**Files:**
- Modify: `traps/src/main/java/com/sack/rpgroll/traps/location/PlacedTrapManager.java`
- Modify: `traps/src/main/java/com/sack/rpgroll/traps/TrapsPlugin.java` (tarea de guardado y `onDisable`)
- Modify: `traps/src/main/resources/config.yml` (`storage.save-delay-seconds: 5` y la sección `players` de Global Constraints)
- Test: `PlacedTrapManagerTest`

**Interfaces:**
- Consumes: `PlacedTrap` de Task 1.
- Produces:
  - `void setRadiusLookup(ToDoubleFunction<String> radiusByTrapId)` (por defecto 0).
  - `List<PlacedTrap> inChunk(String world, int chunkX, int chunkZ)`: trampas cuyo bloque (o zona), ampliado por su
    radio, toca ese chunk. Se mantiene en add/remove/update; el mapa interno pasa a `ConcurrentHashMap`.
  - `int countOwnedBy(UUID owner)`.
  - `Optional<PlacedTrap> findAt(Location)` ya existe; se usa para «ya hay trampa aquí».
  - Guardado: `addPoint`/`addZone`/`remove` → `saveNow()` (inmediato, síncrono como hoy); `update` → solo
    `markDirty()`. `boolean flushIfDirty()` escribe una vez si estaba sucio y devuelve si escribió. `TrapsPlugin`
    programa `flushIfDirty` en asíncrono cada `save-delay-seconds` y lo llama síncrono en `onDisable`. Escritura a
    `locations.yml.tmp` y `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)`.

- [ ] **Step 1: Pruebas que fallan**

```java
@Test void zoneSpanningTwoChunksIsInBoth()      // zona x 14..18 -> inChunk(w,0,0) y inChunk(w,1,0) la contienen
@Test void radiusReachesNeighbourChunk()        // punto x=15, radio 3 -> inChunk(w,1,0) la contiene; radio 0 -> no
@Test void removeDropsFromIndex()
@Test void updateDoesNotWriteUntilFlush()       // 3 update() -> fichero sin cambios; flushIfDirty()==true; segundo flushIfDirty()==false
@Test void addAndRemoveWriteImmediately()       // addPoint -> load en otro manager la ve sin flush; remove -> desaparece sin flush
@Test void countOwnedBy()                       // 2 de A, 1 de B, 1 sin dueño -> 2 y 1
```

- [ ] **Step 2:** test → FAIL. **Step 3:** implementar. **Step 4:** test → PASS.
- [ ] **Step 5:** Commit `traps: índice por chunk y guardado agrupado`.

### Task 3: Aliados y reglas de quién recibe la trampa

**Files:**
- Create: `traps/src/main/java/com/sack/rpgroll/traps/access/Allies.java`
- Create: `traps/src/main/java/com/sack/rpgroll/traps/access/TrapTargetRules.java`
- Modify: `traps/src/main/java/com/sack/rpgroll/traps/turret/TurretAccess.java` (delega en `Allies`)
- Test: new `TrapTargetRulesTest`

**Interfaces:**
- Produces:
  - `Allies.sameTeamOrGuild(UUID a, UUID b) -> boolean` (la reflexión de `TurretAccess.sharesTeamOrGuild`, movida tal
    cual con su manejo de errores) y `Allies.isAlly(UUID owner, UUID other) -> boolean` (igual, o mismo grupo).
  - `record TargetFacts(boolean player, boolean hostile, boolean creativeOrSpectator, boolean ally, boolean worldPvp)`.
  - `TrapTargetRules.affects(boolean owned, TargetFacts t, boolean harmful, boolean mobsTrigger) -> boolean`.
    Sin dueño: `true` para todo (lo de hoy). Con dueño: aliado o creativo/espectador → false; jugador → `!harmful ||
    worldPvp`; mob hostil → `mobsTrigger`; otro mob (pasivo, mascota) → false.

- [ ] **Step 1: Pruebas que fallan** — una por fila:

```java
@Test void unownedAffectsEveryone()
@Test void ownerAndAlliesAreSafe()                 // ally=true -> false (harmful y no harmful)
@Test void creativeIsSafe()
@Test void strangerHurtOnlyWithPvp()               // player, worldPvp=false, harmful=true -> false; harmful=false -> true
@Test void hostileMobsFollowConfig()               // hostile, mobsTrigger true -> true; false -> false
@Test void passiveMobsNeverTriggerOwnedTraps()
```

- [ ] **Step 2:** FAIL. **Step 3:** implementar; `TurretAccess` llama a `Allies` y sus pruebas siguen verdes.
- [ ] **Step 4:** PASS. **Step 5:** Commit `traps: reglas de aliados y objetivos de trampas con dueño`.

### Task 4: Disparo con objetivo vivo, mobs y listener indexado

**Files:**
- Modify: `engine/TriggerContext.java`, `engine/TrapEngine.java`, `listener/TrapTriggerListener.java`, `TrapsPlugin.java`
- Test: `TrapEngineDepletionTest` (ampliar) y new `TrapEngineOwnedTest`

**Interfaces:**
- Consumes: `inChunk`, `setRadiusLookup` (Task 2); `TrapTargetRules`, `Allies` (Task 3).
- Produces:
  - `record TriggerContext(LivingEntity target)` con `static of(LivingEntity)`, `static none()` y
    `Player triggeringPlayer()` (el target si es jugador). Los llamadores actuales siguen compilando.
  - `TrapEngine.facts(PlacedTrap placed, LivingEntity target) -> TargetFacts` (usa `Allies.isAlly`, `GameMode`,
    `instanceof Enemy`, `world.getPVP()`), público para Task 5.
  - `TrapEngine.tryTrigger` rechaza el disparo si la trampa tiene dueño y `affects(true, facts, false, mobsTrigger)`
    es false (para disparar basta que la trampa le afecte aunque no sea dañina).
  - En `execute`: trampas con dueño no siguen `chain`. Al gastarse, antes de `remove`, el bloque vuelve a
    `camouflage` o a `TrapItemConfig.block`.
  - `tick()` salta trampas cuyo chunk no está cargado (`world.isChunkLoaded(x >> 4, z >> 4)`); PROXIMITY y
    LINE_OF_SIGHT en trampas con dueño buscan también mobs hostiles cercanos.
  - Listener: `onMove` y `onEntityMove` piden `inChunk` del chunk del objetivo y salen si está vacío; `onEntityMove`
    solo procesa `Enemy` y ahora también dispara PRESSURE/MOVEMENT de trampas con dueño (no solo ENTITY).
  - `TrapsPlugin` pasa `trapId -> trapManager.get(id).map(TrapDefinition::radius).orElse(0.0)` a `setRadiusLookup`.

- [ ] **Step 1: Pruebas que fallan**

```java
@Test void ownedTrapIgnoresChain()          // trampa con dueño y chain:["x"] -> forceTrigger de "x" no se llama
@Test void ownedTrapDoesNotFireForOwner()    // mismo patrón de mocks que TrapEngineDepletionTest; target = jugador dueño -> tryTrigger false
@Test void depletedOwnedTrapRestoresCamouflage() // última carga, camouflage DIAMOND_BLOCK -> block.setType(DIAMOND_BLOCK) antes de remove
```

- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS (las pruebas anteriores también).
- [ ] **Step 5:** Commit `traps: objetivos vivos, mobs y búsqueda por chunk`.

### Task 5: Acciones: víctimas filtradas, crédito de daño y acciones nuevas

**Files:**
- Modify: `registry/BuiltinTrapActions.java`, `registry/TrapActionContext.java`
- Create: `registry/TrapCredit.java`, `listener/TrapKillListener.java`
- Test: new `TrapCreditTest`, `TrapActionContextTest` (ampliar)

**Interfaces:**
- Consumes: `TrapEngine.facts`, `TrapTargetRules.affects` (Tasks 3-4).
- Produces:
  - `TrapActionContext.affects(LivingEntity victim, boolean harmful) -> boolean` (true si la trampa no tiene dueño).
  - `enum TrapCredit { NONE, XP, OWNER }`, `static TrapCredit parse(String, boolean owned)`: sin parámetro, `OWNER`
    si la trampa tiene dueño y `NONE` si no; valores `none|xp|owner` sin distinguir mayúsculas; inválido → por
    defecto con aviso.
  - `TrapCredit.effective(TrapCredit c, boolean ownerOnline) -> TrapCredit`: `OWNER` con dueño desconectado → `XP`.
  - DAMAGE acepta `credit:` y `knockback: false`. `OWNER` → `target.damage(amount, owner)`. `XP` → daño sin
    causante y marca PDC `rpgroll_traps:xp_credit` en el mob durante 5 s; `TrapKillListener` (EntityDeathEvent)
    pone la experiencia que daría si lo matara un jugador cuando la marca sigue viva y no hay `getKiller()`. Elegir
    la API de Paper para esa cifra; si no hay, 5 para `Enemy` y 1-3 aleatorio para el resto.
  - EXPLOSION, EVOKER_FANGS, SONIC_BOOM y el empuje solo tocan víctimas con `ctx.affects(v, true)`. Con dueño,
    EXPLOSION no llama a `createExplosion`: dibuja el efecto como hoy y aplica `damage(power * 2, crédito)` y empuje a
    las víctimas filtradas en el radio `power`. Con dueño `break-blocks` y `fire` se ignoran.
  - Nuevas: `POTION` (`effect`, `duration-ticks`, `amplifier`; vanilla, dañina si el efecto es `isHarmful`),
    `NOTIFY_OWNER` (clave de idioma `trap.notify` con `{trap}`, `{x}`, `{y}`, `{z}` al dueño y aliados conectados; no
    dañina), `LIGHTNING` (`strikeLightningEffect` en el objetivo; el daño va en un DAMAGE aparte), `FREEZE`
    (`ticks`: `setFreezeTicks`), `GLOW` (`ticks`: efecto GLOWING; no dañina).

- [ ] **Step 1: Pruebas que fallan**

```java
@Test void creditDefaultsByOwnership()   // parse(null,true)==OWNER; parse(null,false)==NONE; parse("Xp",true)==XP
@Test void ownerOfflineFallsBackToXp()    // effective(OWNER,false)==XP; effective(XP,false)==XP; effective(NONE,true)==NONE
@Test void contextAffectsUsesRules()      // ctx con trampa de dueño: victim aliado -> false; sin dueño -> true
```

- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traps: víctimas filtradas, crédito de daño y acciones nuevas`.

### Task 6: Ítem, `/trapadmin give`, recetas y nombres traducidos

**Files:**
- Create: `item/TrapItem.java`, `item/TrapRecipes.java`, `item/TrapTexts.java`
- Modify: `command/TrapAdminCommand.java` (+ autocompletado), `TrapsPlugin.java`, `gui/TrapBrowserGUI.java`, `lang/*.yml`
- Test: new `TrapTextsTest`, new `TrapGiveArgsTest`

**Interfaces:**
- Consumes: `TrapItemConfig`, `TrapRecipeRules` (Task 1); `ItemModels.apply(item, "trap", id)`.
- Produces:
  - `TrapItem.create(Plugin, TrapDefinition, LangManager, int charges, int amount) -> ItemStack` (material
    `TrapItemConfig.block`, `item_model`, nombre y lore de `TrapTexts`, cargas en el lore). PDC
    `rpgroll_traps:trap_id` (STRING) y `rpgroll_traps:charges` (INTEGER). `TrapItem.trapIdOf(Plugin, ItemStack) ->
    String` y `TrapItem.chargesOf(Plugin, ItemStack) -> int` (`-1` = infinitas).
  - `TrapTexts.name(LangManager, TrapDefinition)` y `lore(...)`: clave `trap.<id>.name` / `trap.<id>.lore`; si la
    clave falta, `displayName` / `description` del YAML.
  - `TrapGiveArgs.parseAmount(String) -> OptionalInt`: 1-64; ausente → 1; fuera de rango o no numérico → vacío.
  - `/trapadmin give <jugador> <trampa> [cantidad]`: solo ids de `TrapItemConfig.placeableIds()`; lo que no cabe cae
    a los pies; mensajes `admin.give.ok`, `admin.give.usage`, `admin.give.not_placeable`, `admin.give.no_player`.
  - `TrapRecipes.registerAll()` / `unregisterAll()`: `ShapedRecipe` con clave `rpgroll_traps:trap_<id>` y resultado
    `TrapItem.create(..., def.charges(), 1)`; solo si `players.recipes: true`; se rehacen en `/trapadmin reload` y se
    descubren al entrar el jugador (`discoverRecipe`).

- [ ] **Step 1: Pruebas que fallan**

```java
@Test void nameFallsBackToYaml()    // lang sin clave -> displayName del YAML; con clave -> el texto de la clave
@Test void amountDefaultsToOne()     // parseAmount(null)==1
@Test void amountRejectsOutOfRange() // "0", "65", "abc" -> empty
```

- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traps: ítem de trampa, give, recetas y textos`.

### Task 7: Colocar, camuflar, recoger y proteger

**Files:**
- Create: `listener/TrapPlacementListener.java`, `access/CamouflageRules.java`
- Modify: `listener/TrapBlockProtectionListener.java`, `TrapsPlugin.java`, `lang/*.yml`
- Test: new `CamouflageRulesTest`, new `PlacementRulesTest`

**Interfaces:**
- Consumes: Tasks 1-6.
- Produces:
  - `CamouflageRules.allowed(boolean solid, boolean occluding, boolean gravity, boolean tileEntity,
    boolean isTrapBlock) -> boolean` (todo sólido+opaco, sin gravedad, sin tile entity, no `item.block` de otra
    trampa). El listener lo alimenta con `Material#isSolid`, `isOccluding`, `hasGravity`, `BlockState instanceof
    TileState`.
  - `PlacementRules.check(boolean trapAlreadyThere, int ownedCount, int max, boolean bypass) -> Optional<String>`
    (clave de idioma del rechazo: `trap.place.occupied`, `trap.place.limit`).
  - Colocar: `BlockPlaceEvent` HIGH, `ignoreCancelled`; ítem sin trampa conocida → cancela, avisa
    `trap.place.unknown` y no consume el ítem; registra con `owner` y cargas del ítem.
  - Camuflar: clic derecho de dueño/aliado sobre su trampa con un bloque en mano → cancela, guarda
    `withCamouflage`, gasta 1 (no en creativo), devuelve el anterior; si la trampa no está ARMED solo guarda (el bloque
    cambia al rearmarse).
  - Romper: dueño/aliado → ítem con cargas restantes + camuflaje, sin disparar; otro → `tryTrigger` y
    `setDropItems(false)`; quitar la `PlacedTrap` en ambos casos.
  - Protección de trampas con dueño: explosiones y pistones (según `players.explosion-immune` / `piston-immune`).

- [ ] **Step 1: Pruebas que fallan**

```java
@Test void rejectsTileEntitiesGravityAndNonCubes() // cada flag a su valor malo -> false; todo bien -> true
@Test void rejectsOccupiedBlock()                  // trapAlreadyThere=true -> "trap.place.occupied"
@Test void enforcesLimitUnlessBypass()             // ownedCount=8,max=8 -> "trap.place.limit"; bypass -> empty
```

- [ ] **Step 2:** FAIL. **Step 3:** implementar (y la prueba de camuflaje en cooldown de Review Focus 5 como prueba
  de `TrapEngine`/listener con mocks: camuflar con estado COOLDOWN no llama a `block.setType`).
- [ ] **Step 4:** PASS. **Step 5:** Commit `traps: colocar, camuflar y recoger trampas de jugador`.

### Task 8: Detalle visible y revelado

**Files:**
- Create: `display/TrapDetailDisplays.java`
- Modify: `engine/TrapEngine.java` (avisar disparo/rearme), `TrapsPlugin.java`
- Test: new `TrapDetailPoseTest`

**Interfaces:**
- Consumes: `TrapItemConfig.detailScale/detailYOffset/detailFull`, `ItemModels.get("trap", id)`.
- Produces:
  - `TrapDetailPose.armed(TrapItemConfig) -> (scale, yOffset)` y `revealed() -> (1.0, 1.0)`. `detailFull` → la pose
    armada es la revelada.
  - `item_display` no persistente (`setPersistent(false)`) sobre cada trampa armada con modelo, creado en
    `ChunkLoadEvent`/al colocar y quitado en `ChunkUnloadEvent`/al quitar; al disparar, interpolación a `revealed()`
    en 20 ticks y vuelta al rearmarse. `right_rotation` / `left_rotation` siempre cuaterniones unidad
    `[0,0,0,1]`.

- [ ] **Step 1:** pruebas de pose (`detailFull` → armada == revelada; por defecto escala 0.5).
- [ ] **Step 2-4:** FAIL → implementar → PASS. **Step 5:** Commit `traps: detalle 3D de las trampas colocadas`.

### Task 9: Contenido: ocho trampas, modelos y textos

**Files:**
- Create: `resources/traps/{bear_trap,flame_vent,frost_rune,tripwire_alarm,tesla_coil,iron_spikes,gold_spikes,diamond_spikes}.yml`
- Modify: `resources/traps/landmine.yml` (`item:` con receta)
- Create: modelos, texturas e `items/trap/<id>.json` en `resources/resourcepack/assets/rpgroll_traps/`, fuentes en
  `resources/blockbench/trap/` (skill minecraft-models; diseño propio)
- Modify: `lang/es.yml`, `en.yml`, `pt_BR.yml` (`trap.<id>.name` / `.lore` de las nueve)
- Test: new `BundledTrapsTest`

Valores exactos del spec (tabla «Contenido nuevo»): cepo PRESSURE daño 6 + lentitud V 3 s, 3 cargas, rearme 8 s;
respiradero PRESSURE fuego 4 s, infinitas, 6 s; runa PROXIMITY 2 congelación + lentitud II, 5 cargas, 10 s; alarma
MOVEMENT brillo 10 s + NOTIFY_OWNER, infinitas, 20 s; bobina PROXIMITY 3 rayo + daño 5, 4 cargas, 12 s; pinchos de
hierro/oro MOVEMENT daño 4 cada 1 s, `credit: none`/`xp`, infinitas, rearme 1 s; pinchos de diamante daño 6, `credit:
owner`. Pinchos con `knockback: false` y `detail.full: true`. Recetas: hierro barato, diamante caro.

- [ ] **Step 1: Prueba que falla**

```java
@Test void everyBundledTrapParsesCleanly()  // todos los .yml de resources/traps (salvo _reference_full) -> sin avisos
@Test void placeableTrapsHaveValidRecipeAndModel() // cada player-placeable: recipe válida (TrapRecipeRules) y existe items/trap/<id>.json
@Test void everyPlaceableTrapHasNameInThreeLanguages()
```

- [ ] **Step 2:** FAIL. **Step 3:** crear contenido; revisar los PNG de vista previa del skill. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traps: ocho trampas nuevas con modelos y textos`.

### Task 10: Versión, notas y docs

**Files:**
- Modify: `traps/build.gradle.kts`, `traps/src/main/resources/plugin.yml` (`1.2.0`)
- Create: `traps/NOTAS-1.2.0.md` (es, para la tienda; sin publicar)
- Modify: `E:\Dev\RPGRollDocs\src\pages\copy\traps.ts` y `Traps.tsx` (sin commit en Docs hasta que Sack lo diga)

- [ ] **Step 1:** subir versión; `./gradlew --offline -q :traps:test` → PASS.
- [ ] **Step 2:** notas y docs (ítem, give, recetas, dueño y aliados, camuflaje, pinchos, rendimiento).
- [ ] **Step 3:** Commit `traps: 1.2.0`.

QA en banco (después de la revisión final, con permiso de Sack para compilar): la lista de «Pruebas» del spec.
