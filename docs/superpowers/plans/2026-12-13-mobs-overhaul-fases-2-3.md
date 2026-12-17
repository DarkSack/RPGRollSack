# RPGRoll-Mobs Vanilla Overhaul — fases 2 y 3 — Plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Arreglar M01–M07 del motor y añadir la capa de variantes (registro, aparición, ganchos, botín, bestiario mínimo) con los 15 creepers, como RPGRoll-Mobs 1.2.0.

**Architecture:** Enfoque C de la spec. Las variantes se aplican sobre la misma entidad vanilla (PDC + modificadores de atributo + habilidades por eventos), sin nombre, sin tarea por criatura. Comparten con el motor actual `MobParser` (skills, loot, modelo, resistencias), `ActionRegistry` y `MobConditionEvaluator`. Lógica pura en clases sin Bukkit (probadas con JUnit); los listeners son finos.

**Tech Stack:** Java 25, Paper API 26.1.1 (servidor 26.1.2), JUnit 5 + Mockito 5.23, Gradle (módulo `:mobs`), FreeMinecraftModels 2.12.3 (blando).

**Spec:** `docs/superpowers/specs/2026-12-13-mobs-vanilla-overhaul-design.md` (§2 fallos, §4.3–4.5, §4.9, §4.13, §4.15–4.17, §5.1). Léela entera antes de empezar.

## Global Constraints

- Trabajo solo en el worktree `E:\Dev\scratchpad\rpgroll-mobs-overhaul`, rama `mobs-overhaul`. Nunca en `E:\Dev\RPGRoll` (main).
- `./gradlew :mobs:test` se puede correr. **`gradlew build`, `shadowJar` o cualquier jar: preguntar a Sack antes.**
- **Commits:** solo en `mobs-overhaul`, `git add` solo de los archivos de la tarea, sin `--force`, sin `git stash` a secas. Pedir el OK de Sack para commitear (una vez para toda la rama vale si él lo da así). Sin push, merge, tienda ni despliegue.
- Mobs no compila contra `:core`; nada nuevo depende de Magic, Combat, Ranching ni Dungeons.
- Firmas públicas actuales de `MobsPlugin`, `MobManager`, `MobEngine.spawnMob`, `MobDefinition`, `MobSpawnEvent`, `MobDeathEvent` no cambian. `MobActionContext` gana un constructor, conserva el de 3 argumentos.
- Paquete nuevo: `com.sack.rpgroll.mobs.overhaul` (subpaquetes `variant`, `spawn`, `behavior`, `loot`, `command`).
- Las variantes **no llevan nombre** (`customName` intacto). Su nombre sale en la barra de vida y el bestiario.
- `replacement_chance` en archivos nuevos va de 0 a 1. `replace-chance` (0–100) de `mobs/` sigue igual.
- Claves PDC (namespace del plugin): `variant` (id de variante), `variant-display` no se usa (el nombre se resuelve por id).
- Claves de modificadores de atributo: `rpgroll-mobs:variant`, `rpgroll-mobs:phase`. Orden de aplicación: variante → rareza → élite → dificultad → tamaño.
- Motivos de aparición por defecto de una variante: `NATURAL, CHUNK_GEN, PATROL, RAID, REINFORCEMENTS`. `SPAWNER` y `TRIAL_SPAWNER` nunca, salvo que la variante los liste.
- Ids en inglés; nombres visibles en `lang/es.yml`, `en.yml`, `pt_BR.yml` bajo `overhaul.variant.<id>.name` y `.hint`.
- Textos de log y comentarios en español, como el resto del módulo.
- Versión al final: `mobs/build.gradle.kts` y `plugin.yml` → `1.2.0`.

## Review Focus

1. **Entidad con nombre puesto por un jugador o mascota domada** al recargar el chunk: nunca debe recibir variante ni perder la suya. Prueba en Task 7 (`VariantEligibility`).
2. **Variante cuyo YAML desaparece o cambia de id tras un reload** con criaturas vivas que la llevan: deben quedar como vanilla (quitar modificadores `rpgroll-mobs:variant`) sin excepción. Prueba en Task 7 (`StatPlan` con variante ausente → plan de limpieza).
3. **`replacement_chance` escrito como porcentaje** (`15` en vez de `0.15`): el validador lo marca y el parser lo recorta a 1. Prueba en Task 4.
4. **Explosión cancelada o con la lista de bloques vaciada por una protección**: las acciones de bloque no ponen nada y las de efecto sí ocurren. Prueba en Task 10 (`TempBlockPlan` con lista vacía).
5. **Slime/creeper que se transforma o divide** sin variante equivalente en el destino: el resultado queda vanilla. Prueba en Task 8 (`TransformRule`).

---

## Mapa de archivos

Rutas desde `mobs/src/main/java/com/sack/rpgroll/mobs/` (main) y `mobs/src/test/java/com/sack/rpgroll/mobs/` (test).

| Archivo | Responsabilidad | Tarea |
|---|---|---|
| `engine/PhaseEffects.java` (nuevo) | Multiplicadores de fase → atributos; fase solo avanza | 1 |
| `engine/MobEngine.java` (mod.) | Aplicar fase, `adopt`, daño con multiplicador | 1, 3 |
| `engine/ActiveMobState.java` (mod.) | `statMultiplier(String)` | 1 |
| `listener/MeleePolicy.java` (nuevo) | Quién muerde y cada cuánto | 2 |
| `listener/MobAITask.java` (mod.) | Melee con política, instantánea de jugadores, partícula de fase | 1, 2, 3 |
| `listener/NaturalSpawnListener.java` (mod.) | Índice por tipo, adoptar en sitio | 3 |
| `core/MobParser.java` (mod.) | Ayudantes públicos reutilizables | 4 |
| `core/MobTrigger.java` (mod.) | `EXPLODE`, `SHOOT` | 9 |
| `registry/MobActionContext.java` (mod.) | `displayName` | 9 |
| `overhaul/variant/*` (nuevo) | Definición, parser, gestor, catálogo vanilla, índice | 4, 7 |
| `overhaul/spawn/*` (nuevo) | Contexto, condiciones, elección, topes, motor de aparición | 5, 6, 8 |
| `overhaul/behavior/*` (nuevo) | Habilidades reutilizables, ganchos de eventos, rasgos, ticker | 9, 11 |
| `overhaul/loot/*` (nuevo) | Tablas de botín | 9 |
| `overhaul/action/OverhaulActions.java` (nuevo) | Acciones nuevas | 10 |
| `overhaul/command/*` (nuevo) | `/mobadmin overhaul …`, validador | 12 |
| `bestiary/Bestiary.java` (mod.) | Especie `variant.<id>` | 13 |
| `healthbar/HealthBars.java` (mod.) | Resolver de nombre base | 3, 14 |
| `MobsPlugin.java` (mod.) | Cableado, carpetas, config | 14 |
| `resources/variants/creeper/*.yml`, `behaviors/creeper_*.yml`, `loot-tables/creeper_*.yml`, `vanilla-entities.yml`, `performance.yml` | Contenido | 4, 6, 11 |

---

### Task 1: Fases que sí cambian al jefe (M01, M07)

**Files:**
- Create: `engine/PhaseEffects.java`
- Modify: `engine/MobEngine.java` (`checkPhaseTransition`, `rollAttackDamage`), `engine/ActiveMobState.java`, `listener/MobAITask.java` (`tickPeriodic`)
- Test: `engine/PhaseEffectsTest.java`

**Interfaces:**
- Produces: `PhaseEffects.attributeMultipliers(Map<String,Double> statMultipliers) -> Map<String,Double>` (clave = nombre de `Attribute` de Bukkit: `MAX_HEALTH`, `MOVEMENT_SPEED`, `ARMOR`, `KNOCKBACK_RESISTANCE`); `PhaseEffects.damageMultiplier(Map<String,Double>) -> double`; `PhaseEffects.nextPhase(int current, int candidate) -> int` (nunca baja); `ActiveMobState.statMultiplier(String key) -> double` (1.0 por defecto) y `setStatMultipliers(Map<String,Double>)`.

- [ ] **Step 1: Pruebas que fallan** en `PhaseEffectsTest`:
  - `healthAndSpeedMapToAttributes`: `{health: 1.5, speed: 1.2, armor: 2}` → `{MAX_HEALTH:1.5, MOVEMENT_SPEED:1.2, ARMOR:2.0}`.
  - `damageIsNotAnAttribute`: `{damage: 1.3}` → `attributeMultipliers` vacío y `damageMultiplier == 1.3`.
  - `unknownKeysIgnored`: `{foo: 3}` → vacío, daño 1.0.
  - `phaseNeverGoesBack`: `nextPhase(2, 1) == 2`, `nextPhase(-1, 0) == 0`, `nextPhase(0, 2) == 2`.
- [ ] **Step 2:** `./gradlew :mobs:test --tests "*PhaseEffectsTest"` → FAIL (clase no existe).
- [ ] **Step 3:** Implementar `PhaseEffects`. En `checkPhaseTransition`: usar `nextPhase`; al cambiar, quitar el modificador `rpgroll-mobs:phase` de cada atributo y poner uno `MULTIPLY_SCALAR_1` con `valor − 1`; si sube `MAX_HEALTH`, conservar el porcentaje de vida; guardar el daño en `state.setStatMultipliers`; disparar ahí `HEALTH_THRESHOLD` (una vez por fase). `rollAttackDamage` recibe el estado y multiplica por `statMultiplier("damage")` (sobrecarga nueva; la de 1 argumento sigue). Quitar `HEALTH_THRESHOLD` de `tickPeriodic`. `particleEffect` de la fase: en `tickPeriodic` (cada 3 s) 12 partículas alrededor del mob si su fase tiene partícula.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS (todo el módulo).
- [ ] **Step 5:** Commit `fix(mobs): las fases aplican multiplicadores y partícula (M01, M07)`.

### Task 2: Que no muerda quien ya ataca (M02)

**Files:**
- Create: `listener/MeleePolicy.java`
- Modify: `listener/MobAITask.java` (`tryAttack`), `core/AIBehaviorDef.java` (+ `Boolean melee`, `long meleeCooldownMillis`), `core/MobParser.java` (`parseAI`: `melee`, `melee-cooldown`), `core/MobDefinitionWriter.java`
- Test: `listener/MeleePolicyTest.java`, `core/MobParserTest.java`

**Interfaces:**
- Produces: `MeleePolicy.shouldMelee(boolean hasNativeAttack, Boolean override) -> boolean`; `MeleePolicy.ready(long lastHitMillis, long nowMillis, long cooldownMillis) -> boolean`; `ActiveMobState.lastMeleeMillis()` / `markMelee(long)`. `AIBehaviorDef` conserva el constructor de 6 argumentos (delegando con `melee=null`, `meleeCooldownMillis=1000`).

- [ ] **Step 1: Pruebas:** `nativeAttackerDoesNotMelee` (`shouldMelee(true, null) == false`), `passiveBaseMelees` (`(false,null) → true`), `overrideWins` (`(true, TRUE) → true`, `(false, FALSE) → false`), `cooldownRespected` (`ready(1000, 1500, 1000) == false`, `ready(1000, 2000, 1000) == true`). En `MobParserTest`: `ai.melee: true` y `melee-cooldown: 2s` se leen; sin ellos, `null` y 1000.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar. `hasNativeAttack` lo calcula `MobAITask` con `Enemy.class.isAssignableFrom(type.getEntityClass())` o tipo en `{WOLF, IRON_GOLEM, POLAR_BEAR, PANDA, BEE, LLAMA, TRADER_LLAMA, DOLPHIN, GOAT, FOX}`. `tryAttack` sigue fijando objetivo y moviendo; el `target.damage` solo si `shouldMelee` y `ready`.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `fix(mobs): sin mordisco doble en mobs con ataque propio (M02)`.

### Task 3: Sustituir en sitio, índice y jugadores en caché (M03–M06)

**Files:**
- Create: `core/DefinitionIndex.java`, `listener/PlayerSnapshot.java`
- Modify: `engine/MobEngine.java` (nuevo `adopt`), `listener/NaturalSpawnListener.java`, `listener/MobAITask.java`, `healthbar/HealthBars.java` (resolver de nombre), `MobsPlugin.java`
- Test: `core/DefinitionIndexTest.java`, `listener/PlayerSnapshotTest.java`

**Interfaces:**
- Produces: `MobEngine.adopt(LivingEntity entity, MobDefinition def, boolean showName) -> LivingEntity` (aplica definición sobre una entidad existente; `spawnMob` pasa a ser `spawnEntity` + `adopt(…, true)`); `DefinitionIndex.rebuild(Collection<MobDefinition>)`, `naturalFor(String entityType) -> List<MobDefinition>`; `HealthBars.baseName(Function<LivingEntity, Component> resolver)` (si devuelve no nulo, se usa en vez del tipo traducido cuando no hay `customName`); `PlayerSnapshot.of(List<UUID>, List<double[]> xyz, String world)`, `nearest(double x,double y,double z,double range) -> Optional<UUID>`, `within(x,y,z,range) -> List<UUID>`.

- [ ] **Step 1: Pruebas:** `DefinitionIndexTest.onlyNaturalOfType` (3 definiciones: zombi natural, zombi no natural, esqueleto natural → `naturalFor("ZOMBIE")` tiene 1), `caseInsensitive` (`"zombie"` igual que `"ZOMBIE"`); `PlayerSnapshotTest.nearestInRange`, `outOfRangeEmpty`, `withinReturnsAll`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar. `NaturalSpawnListener`: usa el índice (reconstruido en `initialize`/`reload` de `MobManager` vía `MobsPlugin`); con categoría `NORMAL`/`ELITE`/`NEUTRAL` → `adopt(event.getEntity(), def, false)` sin cancelar; el resto (jefes) sigue cancelando y creando, como hoy. Con `showName=false` el nombre no se pone; `MobsPlugin` registra en `HealthBars.baseName` un resolver que devuelve `definition.displayName()` para entidades con `mob-definition-id` (Task 14 lo amplía a variantes). `MobAITask.run` construye un `PlayerSnapshot` por mundo una vez por pasada y lo usa en `tickPlayerRange` y `findNearestTarget` (solo SURVIVAL/ADVENTURE entran en la instantánea de objetivos).
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `fix(mobs): sustitución en sitio sin nombre, índice por tipo y jugadores en caché (M03-M06)`.

### Task 4: Modelo de variante, parser, gestor y catálogo vanilla

**Files:**
- Create: `overhaul/variant/VariantDefinition.java`, `VariantConditions.java`, `VariantSpawn.java`, `VariantParser.java`, `VariantManager.java`, `VanillaEntityCatalog.java`, `EntitySupport.java`
- Modify: `core/MobParser.java` — hacer **públicos** `parseNumberMap`, `parseModel`, `parseSkills`, `parseActions`, `parseLoot`, `parseWeaknesses`
- Create resources: `mobs/src/main/resources/vanilla-entities.yml`
- Test: `overhaul/variant/VariantParserTest.java`, `VanillaEntityCatalogTest.java`

**Interfaces:**
- Produces:
  - `record VariantDefinition(String id, String entityType, String family, String displayName, VariantConditions conditions, VariantSpawn spawn, Map<String,Double> stats, Map<String,Double> multipliers, List<String> abilities, List<MobSkill> skills, List<String> traits, String lootTable, boolean replaceVanillaLoot, MobModel model, String fallbackParticle, Map<String,Double> resistances, List<MobWeakness> weaknesses, boolean inheritOnTransform, String bestiaryRarity, List<String> warnings) implements RPGContent`
  - `record VariantConditions(List<String> worlds, List<String> environments, List<String> biomes, int minY, int maxY, double minTemperature, double maxTemperature, int hourMin, int hourMax, List<Integer> moonPhases, String weather, List<String> difficulties, List<String> regions, List<String> structures, List<String> requiredTags, List<String> forbiddenTags, Boolean seesSky, List<String> nearbyBlocks, int minPlayerLevel, int maxPlayerLevel)` — vacío/`-1`/`null` = sin restricción; `minY=-64`, `maxY=320` por defecto; temperaturas `-∞/+∞`.
  - `record VariantSpawn(double replacementChance, Set<String> reasons, double weight, List<String> extraRules)`
  - `VariantManager extends ContentManager<VariantDefinition>` (carpeta `variants`, recursiva, opcional).
  - `enum EntitySupport { VARIANTS, COSMETIC, EXCLUDED }`; `VanillaEntityCatalog.parse(YamlConfiguration) -> VanillaEntityCatalog`; `support(String type) -> EntitySupport` (`EXCLUDED` si no está); `reason(String type) -> String`; `unclassified(Collection<String> serverTypes) -> List<String>`.
- YAML de variante (claves exactas): `id`, `entity`, `family`, `display-name`, `conditions.{worlds, environments, biomes, min-y, max-y, min-temperature, max-temperature, hour (“19-6”), moon-phases, weather, difficulties, regions, structures, tags, not-tags, sees-sky, nearby-blocks, min-player-level, max-player-level}`, `spawn.{replacement_chance, reasons, weight, extra}`, `stats.{health, damage, armor, knockback_resistance, follow_range, scale}`, `stats.movement_multiplier` (va a `multipliers.movement`), `abilities`, `skills`, `traits`, `loot-table`, `replace-vanilla-loot`, `model.{id, skins, fallback-particle}`, `resistances`, `weaknesses`, `inherit-on-transform`, `bestiary.rarity`.

- [ ] **Step 1: Pruebas** (`VariantParserTest`, con el YAML del ejemplo de la spec §4.3):
  - `parsesSwampCreeperExample`: `entityType "CREEPER"`, `family "creeper"`, `biomes` con `minecraft:swamp`, `replacementChance 0.15`, `stats.health 24.0`, `multipliers.movement 1.05`, `abilities [poison_cloud]`, `lootTable swamp_creeper_rewards`, `model.modelEngineId "rpgroll_swamp_creeper"`.
  - `missingEntityThrows`, `missingIdThrows` (`IllegalArgumentException`).
  - `percentChanceIsClampedAndWarned`: `replacement_chance: 15` → `1.0` y `warnings` contiene `replacement_chance`.
  - `defaultReasons`: sin `reasons` → `{NATURAL, CHUNK_GEN, PATROL, RAID, REINFORCEMENTS}`.
  - `hourRangeParsed`: `hour: "19-6"` → `hourMin 19`, `hourMax 6`.
  - `VanillaEntityCatalogTest`: `unknownIsExcluded`, `unclassifiedListsMissing` (`["CREEPER","NEW_MOB"]` con solo `CREEPER` en el yml → `["NEW_MOB"]`), `readsReason`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar. `vanilla-entities.yml`: una entrada por tipo vivo de `EntityType` de Paper 26.1.1 (`support`, `reason`), con las excepciones de la tabla §4.3 de la spec; los demás hostiles y animales `variants`; `armor_stand`, `player`, `giant`, `illusioner` `excluded`; `ender_dragon`, `wither` `cosmetic`. Formato: `creeper: {support: variants}` / `giant: {support: excluded, reason: "No aparece solo"}`.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): definición, parser y catálogo de variantes`.

### Task 5: Contexto y condiciones (de barata a cara)

**Files:**
- Create: `overhaul/spawn/SpawnContext.java`, `ConditionMatcher.java`
- Test: `overhaul/spawn/ConditionMatcherTest.java`

**Interfaces:**
- Consumes: `VariantConditions` (Task 4).
- Produces: `record SpawnContext(String entityType, String reason, String world, String environment, String biome, Set<String> biomeTags, int y, double temperature, int hour, int moonPhase, String weather, String difficulty, Set<String> regions, Set<String> tags, boolean seesSky, int playerLevel, Supplier<Set<String>> structures, Predicate<List<String>> blocksNearby)`; `ConditionMatcher.matches(VariantConditions c, SpawnContext ctx) -> boolean`; `ConditionMatcher.firstFailure(VariantConditions, SpawnContext) -> Optional<String>` (nombre de la condición que falló, para `/mobadmin overhaul here`).
- Orden fijo: mundo → entorno → altura → bioma/etiqueta (`#minecraft:is_jungle` busca en `biomeTags`) → temperatura → hora (rango que cruza medianoche) → fase lunar → clima (`clear|rain|thunder|any`) → dificultad → regiones → etiquetas requeridas/prohibidas → cielo → nivel de jugador → estructuras (supplier) → bloques cercanos (predicate). Las dos últimas solo se llaman si todo lo anterior pasa.

- [ ] **Step 1: Pruebas:** `emptyConditionsMatchAnything`; `biomeTagMatches` (`#minecraft:is_jungle` con `biomeTags` que la contiene); `midnightWrap` (`19-6`: hora 23 sí, 12 no); `forbiddenTagBlocks`; `expensiveChecksNotCalledWhenCheapFails` (supplier y predicate que hacen `fail()` si se llaman, con un bioma que no encaja); `firstFailureNamesCondition` (`"biome"`).
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): condiciones de variante en orden de coste`.

### Task 6: Elección, topes y `performance.yml`

**Files:**
- Create: `overhaul/spawn/VariantPicker.java`, `SpawnCaps.java`, `PerformanceSettings.java`; resource `performance.yml`
- Test: `overhaul/spawn/VariantPickerTest.java`, `SpawnCapsTest.java`, `PerformanceSettingsTest.java`

**Interfaces:**
- Produces: `VariantPicker.pick(List<VariantDefinition> matching, DoubleSupplier rng) -> Optional<VariantDefinition>` (primera tirada: por `weight`; segunda: `rng < replacementChance`); `SpawnCaps(PerformanceSettings)` con `allows(long chunkKey, String world, String family, Collection<UUID> nearbyPlayers) -> boolean`, `add(UUID entity, long chunkKey, String world, String family, UUID nearestPlayer)`, `remove(UUID entity)`, `moveChunk(UUID, long newChunkKey)`, `count(String world, String family) -> int`; `record PerformanceSettings(int perChunk, int perPlayer, int perFamilyPerWorld, int perWorld, int activeRadius, int maxMobsPerTick, int maxModeledNearPlayer)` con `from(ConfigurationSection)`.
- Valores por defecto de `performance.yml`: `caps.per-chunk: 2`, `caps.per-player: 12`, `caps.per-family-per-world: 120`, `caps.per-world: 400`, `active-radius: 48`, `max-mobs-per-tick: 40`, `max-modeled-near-player: 12`.

- [ ] **Step 1: Pruebas:** `pickRespectsWeights` (rng fija), `chanceRollRejects` (`replacementChance 0.15`, rng 0.2 → vacío), `emptyListEmpty`; `capsPerChunk` (dos en el mismo chunk, tercera rechazada), `removeFreesSlot`, `perPlayerCountsNearest`; `defaultsWhenSectionMissing`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar (contadores en `HashMap`, sin Bukkit).
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): elección de variante y topes de aparición`.

### Task 7: Aplicar y conservar una variante en la entidad

**Files:**
- Create: `overhaul/variant/StatPlan.java`, `VariantEligibility.java`, `VariantApplier.java`, `VariantRuntime.java`
- Test: `overhaul/variant/StatPlanTest.java`, `VariantEligibilityTest.java`

**Interfaces:**
- Consumes: `VariantDefinition` (Task 4), `SpawnCaps` (Task 6), `ModelsIntegration.ensureAttached` (existente).
- Produces:
  - `record StatChange(String attribute, String operation, double amount)`; `StatPlan.compute(Map<String,Double> vanillaBase, VariantDefinition v) -> List<StatChange>` (absolutos → `ADD_NUMBER` de la diferencia; `multipliers` → `MULTIPLY_SCALAR_1` de `valor−1`; atributos: `health→MAX_HEALTH`, `damage→ATTACK_DAMAGE`, `armor→ARMOR`, `knockback_resistance→KNOCKBACK_RESISTANCE`, `follow_range→FOLLOW_RANGE`, `scale→SCALE`, `movement→MOVEMENT_SPEED`); `StatPlan.cleanup() -> List<String>` (atributos de los que quitar `rpgroll-mobs:variant`).
  - `VariantEligibility.eligible(boolean tamed, boolean playerNamed, boolean hasDefinitionId, boolean hasVariant, EntitySupport support) -> boolean` (`true` solo si `support == VARIANTS` y no domada, ni nombrada por jugador, ni mob de `mobs/`, ni con variante ya).
  - `VariantApplier.apply(LivingEntity, VariantDefinition)`: PDC `variant`, modificadores (`rpgroll-mobs:variant`), vida al máximo nuevo, skin/modelo (`ModelsIntegration.ensureAttached` con nombre `null`), rasgos (Task 11), efectos permanentes de rasgos. `VariantApplier.strip(LivingEntity)`.
  - `VariantRuntime`: `Optional<VariantDefinition> variantOf(LivingEntity)`; escucha `EntityAddToWorldEvent` (rehace modelo y caché; si el id ya no existe → `strip`) y `EntityRemoveFromWorldEvent` (libera topes); `Set<UUID> loaded()`.
- «Nombrada por jugador»: tiene `customName` y no tiene `mob-definition-id` ni `variant`.

- [ ] **Step 1: Pruebas:** `absoluteHealthBecomesAddDifference` (vanilla 20, variante 24 → `MAX_HEALTH ADD_NUMBER 4`); `multiplierBecomesScalar` (`movement 1.05` → `MOVEMENT_SPEED MULTIPLY_SCALAR_1 0.05`); `noStatsNoChanges`; `cleanupListsAllAttributes`; `VariantEligibilityTest`: `tamedNeverEligible`, `playerNamedNeverEligible`, `rpgrollMobNeverEligible`, `alreadyVariantNotTwice`, `cosmeticOrExcludedNotEligible`, `plainHostileEligible`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar. `VariantApplier`/`VariantRuntime` tocan Bukkit y no llevan prueba unitaria: se prueban en el banco (Task 15).
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): aplicar, conservar y retirar variantes en la entidad`.

### Task 8: Motor de aparición

**Files:**
- Create: `overhaul/spawn/SpawnRuleEngine.java`, `SpawnContextFactory.java`, `ExtraSpawnRule.java`, `ExtraSpawnManager.java`, `TransformRule.java`
- Test: `overhaul/spawn/TransformRuleTest.java`, `ExtraSpawnRuleTest.java`

**Interfaces:**
- Consumes: Tasks 4–7.
- Produces:
  - `SpawnRuleEngine` (Listener): `CreatureSpawnEvent` prioridad `HIGH`, `ignoreCancelled=true`. Pasos: si el `overhaul.replace-vanilla` es `false` → nada; si la entidad ya es de `mobs/` (la adoptó `NaturalSpawnListener`, que corre en `NORMAL`) → nada; elegibilidad → índice por tipo → motivo → condiciones → `VariantPicker` → `SpawnCaps.allows` → `VariantApplier.apply`.
  - `SpawnContextFactory.of(LivingEntity, CreatureSpawnEvent.SpawnReason, MobContextTags, PlayerSnapshot) -> SpawnContext` (temperatura de `Block#getTemperature`, hora `(time/1000+6)%24`, fase lunar `(fullTime/24000)%8`, estructuras con `Chunk#getStructures()`, bloques cercanos en cubo 5×5×5).
  - `MobContextTags`: `tags(World, Location) -> Set<String>` = etiquetas de región (`regions/*.yml` gana `tags:`) + eventos activos del mundo; `start(String world, String eventId)`, `stop(...)`.
  - `record ExtraSpawnRule(String id, String world, String environment, List<String> biomes, double chance, String variant, int radius)` en `spawn-rules/*.yml`; `ExtraSpawnManager.onNaturalSpawn(Location, String environment, String biome, DoubleSupplier rng) -> List<ExtraSpawnRule>` (reglas que tocan). El motor crea la entidad base en un punto válido a ≤ `radius` (bloque sólido abajo, 2 de aire arriba, luz según el tipo), con un `CreatureSpawnEvent` de motivo `CUSTOM` que los plugins de protección pueden cancelar, y aplica la variante.
  - `TransformRule.resultVariant(String fromVariantId, String fromFamily, String toEntityType, Map<String,List<VariantDefinition>> byType, boolean inherit) -> Optional<String>`: si `inherit` y hay una variante de la misma `family` en `toEntityType` con el mismo sufijo de región (p. ej. `swamp_`), esa; si no, vacío. Slimes al dividirse: misma variante.
- Cambio en `region/MobRegion` + `MobRegionParser`: campo `tags` (lista, opcional).

- [ ] **Step 1: Pruebas:** `TransformRuleTest`: `sameVariantOnSlimeSplit`, `inheritsMatchingFamilyPrefix` (`swamp_zombie` → `DROWNED` con `swamp_drowned` existente), `noEquivalentGivesEmpty`, `inheritOffGivesEmpty`. `ExtraSpawnRuleTest`: `matchesEnvironmentAndBiome`, `chanceRejects`, `parseFromYaml`. `MobRegionParserTest`: `tagsParsed`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar y registrar en `MobsPlugin` (Task 14 cablea). `EntityTransformEvent` aplica `TransformRule` sobre cada entidad resultante.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): motor de aparición de variantes, extra y conversiones`.

### Task 9: Habilidades por evento y botín de variante

**Files:**
- Create: `overhaul/behavior/BehaviorDefinition.java`, `BehaviorParser.java`, `BehaviorManager.java`, `VariantHooks.java`, `VariantTicker.java`, `overhaul/loot/LootTable.java`, `LootTableParser.java`, `LootTableManager.java`, `LootRoll.java`
- Modify: `core/MobTrigger.java` (+ `EXPLODE`, `SHOOT`), `registry/MobActionContext.java`, `registry/BuiltinMobActions.java:221` (`ctx.displayName()`)
- Test: `overhaul/behavior/BehaviorParserTest.java`, `overhaul/loot/LootRollTest.java`, `registry/MobActionContextTest.java`

**Interfaces:**
- Produces:
  - `record MobActionContext(LivingEntity mob, MobDefinition definition, LivingEntity target, String displayName)` + constructor de 3 argumentos que usa `definition.displayName()`; `ctx.displayName()`.
  - `record BehaviorDefinition(String id, List<MobSkill> skills) implements RPGContent` (`behaviors/*.yml`: `id`, `skills:` con la sintaxis de `MobSkill`).
  - `VariantHooks` (Listener): `EntityExplodeEvent` (MONITOR, solo creepers con variante) → `EXPLODE`; `EntityDamageByEntityEvent` → `ATTACK` (atacante variante) y `DAMAGED` (víctima variante, aplica resistencias/debilidades con la tabla de `MobEngine.mapCauseToElement`, hecha `static` pública); `EntityShootBowEvent` → `SHOOT`; `EntityDeathEvent` → `DEATH` + botín; `EntityTargetLivingEntityEvent` → `PLAYER_ENTER_RANGE`. Cooldown y probabilidad por `ActiveMobState`-ligero: `VariantState` en un `Map<UUID,…>` que se borra al quitar la entidad.
  - `VariantTicker`: una tarea cada 10 ticks; procesa `loaded()` en lotes de `maxMobsPerTick`, solo variantes con `PERIODIC` o con rasgos periódicos y con jugador a ≤ `activeRadius`.
  - `record LootTable(String id, List<MobLootEntry> entries, boolean requirePlayerKill, boolean allowSpawner)`; `record Rolled(MobLootEntry entry, int amount)`; `LootRoll.roll(LootTable, DoubleSupplier rng, IntBinaryOperator between) -> List<Rolled>`.
  - Reparto: `ITEM` se añade a `event.getDrops()` (resuelto con `ItemsIntegration.resolveItemStack`, si no, `Material`); `MONEY`/`EXPERIENCE` al asesino si lo hay; `COMMAND`/`QUEST` solo con asesino. `replaceVanillaLoot` vacía antes los drops vanilla. Para variantes, `requirePlayerKill` es `false` por defecto (botín de variante normal, como vanilla).

- [ ] **Step 1: Pruebas:** `BehaviorParserTest.poisonCloudParsed` (trigger `EXPLODE`, 1 acción `EFFECT_CLOUD`); `LootRollTest`: `chanceFilters`, `amountsInRange`, `emptyTable`; `MobActionContextTest.threeArgUsesDefinitionName` (con `MobDefinition` mínima del estilo de `MobDefinitionTest`), `explicitNameWins`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): habilidades por evento, ticker por lotes y botín de variantes`.

### Task 10: Acciones nuevas de las explosiones

**Files:**
- Create: `overhaul/action/OverhaulActions.java`, `overhaul/action/TempBlockPlan.java`, `overhaul/action/SafeTeleport.java`
- Test: `overhaul/action/TempBlockPlanTest.java`, `SafeTeleportTest.java`

**Interfaces:**
- Produces: `OverhaulActions.registerAll(ActionRegistry, Plugin)` con estas acciones (parámetros exactos):
  - `EFFECT_CLOUD`: `effect`, `amplifier` (0), `duration` (ticks del efecto, 120), `radius` (3.0), `cloud-duration` (ticks, 120), `color` (hex opcional).
  - `POTION_AREA`: `effect`, `amplifier`, `duration`, `radius`; solo jugadores y mobs no aliados en el radio.
  - `PUSH_AREA`: `radius`, `strength` (1.2), `vertical` (0.4).
  - `TEMP_BLOCKS`: `block`, `radius`, `count`, `seconds` (3–10), `only-air` (true).
  - `SHARDS`: `count` (8), `damage` (3), `spread` (grados, 60).
  - `TELEPORT_TARGETS`: `radius`, `distance` (8).
  - `FREEZE_AREA`: `radius`, `ticks` (100) (ticks de congelación, `setFreezeTicks`).
  - `ABSORPTION_SHIELD`: `amount` (4), `recharge` (s, 10).
- `TempBlockPlan.cells(List<int[]> candidates, Set<Long> protectedOrRemoved, boolean mobGriefing, boolean onlyAir, Predicate<int[]> isAir, int max) -> List<int[]>`: vacío si `mobGriefing` es falso; solo celdas de aire no protegidas. En juego, «protegida» = un `EntityChangeBlockEvent` sintético por celda que alguien canceló; si la acción corre dentro de un `EXPLODE` y la lista de bloques de la explosión quedó vacía tras las protecciones, no se pone ningún bloque. Los bloques se quitan a los `seconds` solo si siguen siendo el bloque puesto.
- `SafeTeleport.pick(List<int[]> candidates, Predicate<int[]> solidBelow, Predicate<int[]> airAt, Predicate<int[]> dangerous) -> Optional<int[]>`.

- [ ] **Step 1: Pruebas:** `TempBlockPlanTest`: `noGriefingNoBlocks`, `skipsProtected`, `onlyAirRespected`, `capsAtMax`, `emptyExplosionListMeansNothing`. `SafeTeleportTest`: `rejectsLavaAndVoid`, `picksFirstSafe`, `noneSafeEmpty`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): acciones de área, bloques temporales y teletransporte seguro`.

### Task 11: Rasgos y los 15 creepers

**Files:**
- Create: `overhaul/behavior/Traits.java`; resources `variants/creeper/{desert,jungle,bamboo,snow,ice,swamp,mushroom,cave,ocean,lava,soul,end,crystal,arcane,corrupted}_creeper.yml`, `behaviors/creeper_<efecto>.yml`, `loot-tables/creeper_<id>_rewards.yml`, `spawn-rules/{nether_basalt_creeper,soul_valley_creeper,end_islands_creeper,mushroom_fields_creeper}.yml`; claves `overhaul.variant.*` en los tres `lang/*.yml`
- Test: `overhaul/behavior/TraitsTest.java`, `overhaul/BundledContentTest.java`

**Interfaces:**
- Produces: `enum Trait { BURROW, LEAP_OBSTACLE, SILENT_FUSE, PROJECTILE_REFLECT, ARROW_BLINK, REGEN_IN_TAG, SPORE_TRAIL, FIRE_IMMUNE, FREEZE_IMMUNE, WATER_BREATHING }`; `Traits.parse(List<String>) -> EnumSet<Trait>` (desconocidos fuera, con aviso); `Traits.permanentEffects(EnumSet<Trait>) -> List<String>` (`FIRE_IMMUNE→FIRE_RESISTANCE`, `WATER_BREATHING→WATER_BREATHING`); `Traits.periodic(EnumSet<Trait>) -> boolean` (`BURROW`, `SPORE_TRAIL`, `SILENT_FUSE`, `REGEN_IN_TAG`, `LEAP_OBSTACLE`).
- Contenido: la tabla de creepers de la spec §4.5 **es la fuente**; cada fila = un YAML con sus condiciones, `replacement_chance` (0.15 salvo `arcane_creeper` 0.02 y `corrupted_creeper` 0.25 con etiqueta), rasgo y efecto. Reglas comunes de la §4.5: ninguna explosión rompe más que vanilla (`desert` −20 % de radio con `ExplosionPrimeEvent`; `ocean`, `ice`, `crystal`, `mushroom` sin bloques); bloques temporales 3–10 s; creeper cargado conserva variante. `mushroom_fields_creeper.yml` con `enabled: false`. Botín: un material por variante (id de Items `mobs_<material>`; respaldo `Material` vanilla con nombre en `lang`), 1–2 unidades, 35 %.
- `BundledContentTest`: carga todos los YAML de `src/main/resources/{variants,behaviors,loot-tables,spawn-rules}` con los parsers reales y comprueba: 15 variantes `family: creeper`; toda `abilities` existe en `behaviors/`; todo `loot-table` existe; toda acción usada está registrada (lista de `BuiltinMobActions` + `OverhaulActions`); cada id tiene `name` y `hint` en `es`, `en` y `pt_BR`; ningún `replacement_chance > 1`.

- [ ] **Step 1: Pruebas:** `TraitsTest` (`unknownIgnored`, `effectsMapped`, `periodicDetected`) y `BundledContentTest` (las comprobaciones de arriba).
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar `Traits` (lógica de cada rasgo en `VariantHooks`/`VariantTicker`) y escribir el contenido. Nombres en español de la tabla de la spec; en inglés y portugués, traducción propia.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): rasgos y los 15 creepers regionales`.

### Task 12: `/mobadmin` ampliado y validador

**Files:**
- Create: `overhaul/command/OverhaulValidator.java`, `overhaul/command/OverhaulCommand.java`
- Modify: `command/MobAdminCommand.java` (subcomandos `variants`, `overhaul`, `perf`; `spawn` acepta id de variante; tab-complete), `lang/*.yml`
- Test: `overhaul/command/OverhaulValidatorTest.java`

**Interfaces:**
- Produces: `OverhaulValidator.validate(Collection<VariantDefinition>, Set<String> behaviorIds, Set<String> lootIds, Set<String> actionTypes, VanillaEntityCatalog, Collection<String> serverTypes) -> List<String>` (mensajes en español, uno por problema); subcomandos de la spec §4.16 limitados a fases 2–3: `variants [familia]`, `spawn <id> [jugador]`, `overhaul validate`, `overhaul rules <id>`, `overhaul here`, `overhaul set <id> <stat> <valor>`, `overhaul event start|stop <id>`, `perf`.
- `overhaul here`: arma el `SpawnContext` donde está el jugador como si apareciera cada tipo con variantes y lista, por variante, «podría» o la `firstFailure`.
- `perf`: variantes cargadas por familia, tiempo medio de `VariantTicker` (ms), topes alcanzados y apariciones rechazadas desde el arranque.

- [ ] **Step 1: Pruebas:** `missingBehaviorReported`, `missingLootReported`, `unknownActionReported`, `entityNotVariantCapableReported` (variante sobre `giant`), `unclassifiedServerTypeReported`, `cleanContentHasNoProblems`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): /mobadmin variants, overhaul y perf`.

### Task 13: Bestiario con variantes

**Files:**
- Modify: `bestiary/Bestiary.java` (`speciesOf`, `species()`), `bestiary/BestiaryGUI.java` (nombre e icono de variante)
- Test: `bestiary/BestiaryTest.java`

**Interfaces:**
- Produces: `Bestiary.variantKey(String variantId) -> String` = `"variant." + id` saneado igual que `rpgrollKey`; `speciesOf` mira primero `variant`, luego `mob-definition-id`, luego el tipo. `species()` añade las variantes tras las de RPGRoll, agrupadas por familia, icono = huevo del tipo, nombre = `overhaul.variant.<id>.name`. Las claves `rpgroll.<id>` y vanilla no cambian (no se pierde lo guardado).

- [ ] **Step 1: Pruebas:** `variantKeySanitized` (`"Swamp Creeper!"` → `"variant.swamp_creeper_"`), `variantKeyDiffersFromRpgrollKey`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS.
- [ ] **Step 5:** Commit `feat(mobs): variantes en el bestiario`.

### Task 14: Cableado, configuración, catálogo y versión

**Files:**
- Modify: `MobsPlugin.java`, `resources/config.yml`, `resources/plugin.yml`, `mobs/build.gradle.kts`, `MobsPlugin` reload (`/mobadmin reload` recarga variantes, behaviors, loot, spawn-rules, performance)
- Create: `overhaul/MobsOverhaul.java` (API), `overhaul/api/MobVariantApplyEvent.java`; `docs/mobs/catalogo.md`
- Test: `overhaul/OverhaulConfigTest.java`

**Interfaces:**
- Produces: `MobsOverhaul.get() -> MobsOverhaul` con `variantOf(LivingEntity) -> Optional<String>`, `spawnVariant(String id, Location) -> Optional<LivingEntity>`, `contextTags() -> MobContextTags`; `MobVariantApplyEvent` (cancelable; `getEntity()`, `getVariantId()`), lanzado por `VariantApplier.apply` antes de tocar nada.
- `config.yml` nuevo bloque:
  ```yaml
  overhaul:
    enabled: true
    replace-vanilla: true
  ```
  `OverhaulConfig.firstInstall(boolean configExisted) -> boolean replaceVanilla`: si `config.yml` ya existía antes de `saveDefaultConfig()` y no tiene `overhaul.replace-vanilla`, se escribe `false` (actualizar no cambia un servidor en marcha).
- `DIRECTORIES` = `mobs, regions, variants, behaviors, loot-tables, spawn-rules`; `vanilla-entities.yml` y `performance.yml` con `saveResource(…, false)`.
- Registro: `SpawnRuleEngine`, `VariantRuntime`, `VariantHooks`, `ExtraSpawnManager`, `VariantTicker`, `OverhaulActions.registerAll`, `HealthBars.baseName(variante → nombre de lang)`. Con `overhaul.enabled: false`, nada de esto se registra.
- `docs/mobs/catalogo.md`: tabla de la spec §6 con los 15 creepers en `código`.
- Versión `1.2.0` en `build.gradle.kts` y `plugin.yml`.

- [ ] **Step 1: Pruebas:** `updateDisablesReplacement` (`configExisted=true`, sin clave → `false`), `freshInstallEnables`, `explicitValueKept`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** `./gradlew :mobs:test` → PASS completo del módulo, y `./gradlew :dungeons:test :disasters:test :ascension:test` → PASS (no se rompió la API).
- [ ] **Step 5:** Commit `feat(mobs): cableado del overhaul y versión 1.2.0`.

### Task 15: Banco de pruebas en Paper 26.1.2 y cliente

Sin código de producto. **Antes de generar el jar de prueba, preguntar a Sack** (regla de compilación). Jar de desarrollo: nunca a producción.

- [x] **Step 1:** Banco Paper 26.1.2 aislado (como en Combat/Dungeons) con Lib + Mobs 1.2.0 de desarrollo, sin FMM; `/mobadmin overhaul validate` sin problemas.
- [x] **Step 2: Con bots**, por cada creeper (`/mobadmin spawn` y por aparición natural forzada en su bioma con `replacement_chance: 1` temporal): misma UUID que el vanilla, sin `customName`, barra de vida con su nombre, stats esperados, explosión con su efecto, bloques temporales que se van. Anotar en `E:\Dev\scratchpad\mobs-overhaul-qa\QA.md`.
- [x] **Step 3: Persistencia y topes:** descargar/recargar chunk y reiniciar (variante y modelo vuelven); alejarse 128 bloques (desaparece como vanilla); 3.ª variante en un chunk rechazada; spawner de creepers sin variantes.
- [x] **Step 4: Protecciones:** región con `mob-spawning` denegado (sin apariciones extra), con `creeper-explosion` denegado (sin bloques temporales; efectos sí), `mobGriefing false`.
- [x] **Step 5: Regresión:** `ash_colossus` cambia en fase 2 (M01); esqueleto propio no muerde (M02); una de las 18 criaturas naturales de producción copiada al banco aparece y desaparece bien (M03/M04); granja vanilla de creepers funciona.
- [x] **Step 6: Cliente de Sack 26.3:** ver y matar cada creeper; bestiario muestra las variantes; con `computer-use` y capturas.
- [x] **Step 7:** Actualizar `docs/mobs/catalogo.md` (`banco OK` / `cliente OK`) y la nota de memoria `rpgroll-mobs-overhaul`.

**Añadido por Sack el 2026-12-16, hecho en la misma versión:** modelos propios de los 15 creepers y contenido todo en YAML
(rasgos en `traits/`, cualquier atributo en `stats`, `models/`, API para otros plugins). El `enum Trait` de la tarea 11 ya
no existe. Guía: `docs/mobs/crear-criaturas.md`.
