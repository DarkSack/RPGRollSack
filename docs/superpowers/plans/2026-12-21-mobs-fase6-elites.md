# Mobs 1.7.0: élites y dificultad — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (ejecución nativa, sin subagentes, por
> decisión de Sack). Los pasos usan casillas (`- [ ]`).

**Goal:** que un monstruo con rareza pelee distinto, con 1 a 3 modificadores de 16, y que la vida y el daño de los hostiles
sigan el nivel del grupo, sin que nada sea imposible de matar.

**Architecture:** la rareza decide cuántos modificadores lleva una criatura. Cada modificador es un YAML de `elites/` que por
dentro guarda una `VariantDefinition` sin registrar (`elite:<id>`), así que habilidades, rasgos y botín usan los motores que
ya hay. Las marcas viven en el PDC de la criatura; los números, en modificadores de atributo con clave propia; el daño se
multiplica en el evento.

**Tech Stack:** Java 25, Paper 26.1.x, JUnit 5 + Mockito.

**Spec:** `docs/superpowers/specs/2026-12-21-mobs-fase6-elites-design.md`.

## Global Constraints

- Java solo contiene mecanismos; qué, cuánto y cuándo, en YAML.
- Con `overhaul.elites` y `overhaul.difficulty` en `false`, todo se comporta como en la 1.6.0.
- Al actualizar se escriben las dos en `false`. En una instalación nueva, `elites: true` y `difficulty: false`.
- Resistencias de élite: tope 80 %. Nunca se rompen bloques. A nadie se le pone nombre.
- `:common` no se cambia. Ninguna firma pública de `MobsOverhaul` ni `TraitReactions` cambia. Nada de Traders.
- `./gradlew :mobs:test --offline -q` sí; `build` y `shadowJar`, solo tras el OK de Sack. Sin push.
- Textos en es, en y pt_BR.
- Rama `mobs-elites`, desde `mobs-originales`. Paquete base `com.sack.rpgroll.mobs.overhaul` (abajo, `…`).

## Decisiones mías al planear

1. **`overhaul.elites` y `overhaul.difficulty` son independientes.** La dificultad funciona con las rarezas apagadas.
2. **Topes en un `SpawnCaps` aparte.** El de las variantes guarda un hueco por criatura, y una variante élite necesita dos.
3. **El límite del Invocador se guarda en la criatura**, no en memoria: un reinicio no le devuelve las llamadas.
4. **El daño ajeno se cuenta en memoria.** Si el chunk se descarga a media pelea se olvida, a favor del jugador.
5. **La Fuerza del Berserker no entra en `max-damage-multiplier`:** es una poción del juego, que suma 3 y no multiplica.

## Review Focus

1. Reinicio, descarga del chunk o `/mobadmin reload` con un Gigante vivo: sigue igual, no crece otra vez ni se cura (Tareas 2
   y 4).
2. `/mobadmin reload` tras borrar o renombrar el archivo de un modificador que lleva una criatura viva: lo pierde entero,
   también sus atributos (Tarea 4).
3. Una criatura que es variante y élite a la vez: las dos habilidades iguales no comparten espera, y al dejar de ser una cosa
   sigue siendo la otra (Tareas 4 y 5).
4. Muerte por `/kill`, por caída o por otro mob: el Explosivo avisa y no falla sin asesino, y no hay premio (Tareas 3 y 6).
5. Matar al Invocador, o que se descargue, con los suyos vivos: no queda ninguno (Tarea 5).

---

### Task 1: Datos, sorteo y aguante

**Files:** Create `…/elite/{EliteDefinition,EliteParser,EliteManager,EliteRules,ElitePicker,Endurance}.java`. Test:
`EliteParserTest`, `EliteRulesTest`, `ElitePickerTest`, `EnduranceTest` en `…/elite`.

**Produces:**
- `record EliteDefinition(String id, String name, double weight, Set<String> excludeEntities, boolean noModel,
  Map<String, Double> add, Map<String, Double> multipliers, double damage, double healsPerSecond, String particle,
  VariantDefinition behavior) implements RPGContent`. `behavior` tiene id `elite:<id>` y lleva `abilities`, `traits` y
  `resistances`. `boolean allows(String entityType, boolean modeled)`.
- `EliteParser`: lo escrito en `resistances` por encima de 80 se recorta y deja aviso en `behavior.warnings()`.
- `EliteManager extends ContentManager<EliteDefinition>`: carpeta `elites`, recursiva, contenido opcional.
- `record EliteRules(Map<String, Tier> tiers, List<Set<String>> forbidden, Limits limits)`; `Tier(double chance, int min,
  int max)`; `Limits(double hit, double hitsPerSecond, double maxSeconds, double maxDamageMultiplier, double maxScale)`;
  `static EliteRules from(ConfigurationSection)`. `count` acepta un número o `2-3`. Defectos: 7, 1.6, 45, 2.0, 1.6.
- `ElitePicker.pick(List<EliteDefinition> pool, int count, List<Set<String>> forbidden, Predicate<List<EliteDefinition>>
  fits, DoubleSupplier random)` → `List<EliteDefinition>`: por peso y sin repetir; descarta lo que complete una línea de
  `forbidden` o no pase `fits`, y prueba otro.
- `Endurance.seconds(double health, double armor, double toughness, double resistancePercent, double healPerSecond,
  Limits limits)`: infinito si cura más de lo que recibe. Reducción de armadura, la del juego:
  `min(20, max(a / 5, a − 4·hit / (t + 8))) / 25`.

- [ ] Pruebas:
  - `EnduranceTest`: `aGalacticZombie` (80, 2, 0, 0, 0 → 7,3 ± 0,1); `armorCounts` (80, 8 → 8,7); `healingCounts`
    (400, 0, 0, 0, 1 → 39,2); `moreHealingThanDamageNeverDies` (cura 12 → `POSITIVE_INFINITY`).
  - `ElitePickerTest`: `picksByWeight`; `zeroWeightNeverComesOut`; `neverTwice`; `neverAForbiddenSet` (con tres de tres sí
    salen dos); `triesAnotherWhenItDoesNotFit`; `fewerWhenNothingFits`; `anEmptyPoolGivesNothing`.
  - `EliteRulesTest`: `readsANumberOrARange`; `anUnknownTierHasNoElites`; `missingFileUsesDefaults`.
  - `EliteParserTest`: `readsEveryKey`; `resistanceIsCappedAt80`; `excludesByEntityAndModel`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): modificadores de élite, sorteo y aguante`.

### Task 2: Dificultad

**Files:** Create `…/difficulty/{DifficultySettings,DifficultyService}.java`, `resources/difficulty.yml` (el de la spec, con
comentarios). Modify `rarity/MobRarities.java`, `MobsPlugin.java`, `resources/config.yml`. Test: `DifficultySettingsTest`,
`DifficultyServiceTest`.

**Produces:**
- `DifficultySettings.from(ConfigurationSection)`; `double group(List<Integer> levels)`: mediana baja, escalones y tope;
  `double factor(String world, String environment, Double region, List<Integer> levels)`, entre `min` y `max`;
  `double damage(double factor)` = `1 + (factor − 1) · damageShare`.
- `DifficultyService implements Listener`: `CreatureSpawnEvent` en `HIGHEST`, registrado tras `MobRarities`. PDC
  `rpgroll-mobs:difficulty` (DOUBLE) y modificador `rpgroll-mobs:difficulty` `MULTIPLY_SCALAR_1` en `MAX_HEALTH`; vida al
  máximo. `double of(LivingEntity)` (1 si no lleva). `Breakdown at(Location)` para el comando.
- Baja el factor hasta que `Endurance` quepa en `max-seconds`, nunca por debajo de 1 si el factor pasaba de 1.
- Daño: `EntityDamageByEntityEvent` en `HIGH`, cuerpo a cuerpo, proyectil o explosión; no con `ScriptedDamage.active()` ni
  con `ScriptedDamage.PROJECTILE_TAG`. Experiencia en `EntityDeathEvent` si `experience: true`.
- `MobRarities.eligible(LivingEntity, SpawnReason)`: sus filtros de hoy, sacados de `onSpawn` sin cambiar ninguno.
  La dificultad pide `eligible`, `Enemy` y que no sea de spawner; o una original que sea `Enemy`.

- [ ] Pruebas: `noPlayersIsOne`; `theMedianIsTheLowerOne` ([10, 60] → 10); `goesUpInSteps` (24 y 20 igual, 25 más);
  `belowTheFirstLevelAddsNothing`; `isCapped`; `aWorldBeatsItsDimension`; `damageGrowsHalf` (1,6 → 1,3);
  `spectatorsDoNotCount`; `offDoesNothing`; `spawnersAndMobsFilesAreLeftAlone`; `anArrowIsScaledToo`;
  `scriptedDamageIsNot`; `aReloadDoesNotApplyItTwice`; `neverBeyondTheEnduranceLimit`;
  `updatingAServerKeepsItOff`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): dificultad por dimensión, región y nivel del grupo`.

### Task 3: Acciones y rasgo que faltan

**Files:** Modify `…/action/{OverhaulActions,TempBlocks}.java`, `registry/BuiltinMobActions.java`,
`…/behavior/{TraitDefinition,TraitParser,YamlTrait}.java`. Create `…/action/Minions.java`. Test: `OverhaulActionsTest`,
`TraitsTest`, create `MinionsTest`.

**Produces:**

| Acción | Parámetros |
|---|---|
| `POTION` | gana `apply-to: self` (defecto, `target`: como hoy) |
| `POTION_AREA` | gana `allies: true`: a los `Enemy` del radio, sin contarse él |
| `SUMMON` | gana `entity: SELF`, `minions: true`, `seconds: 30` y `max-uses` (total de llamadas de esa criatura, PDC `summons`) |
| `BLINK_NEAR` | `min-distance: 3`, `max-distance: 5`, `particle`, `sound`, `warn-ticks: 10`: suena, espera y aparece en un sitio con suelo cerca de su objetivo |
| `BLAST` | `radius: 3`, `damage: 8`, `fuse-ticks: 30`, `particle`: dibuja el borde del círculo cada 5 ticks y al final daña a los de `victims` dentro; sin explosión ni bloques |

- `BLAST` sirve aunque la criatura ya haya muerto: guarda el sitio. `TempBlocks` gana `later(Runnable, long ticks)`.
- `Minions`: marca PDC `minion` puesta con el `Consumer` de `spawnEntity`, `setPersistent(false)`; se van a los `seconds`,
  al morir o al descargarse quien los llamó. `static boolean is(Entity)`. Su `EntityDeathEvent` (`HIGHEST`) queda sin objetos
  ni experiencia. `MobRarities.eligible` los rechaza aunque `spawn-reasons` esté vacío: ni rareza, ni dificultad, ni élite.
- `TraitDefinition.Regen` gana `int afterDamageSeconds` (clave `after-damage-seconds`, defecto 0: como hoy).

- [ ] Pruebas: `potionGoesToItselfOnlyWhenAsked`; `alliesAreTheHostileOnes`; `selfIsItsOwnKind`; `summonsRunOut`;
  `minionsGiveNothing`; `minionsHaveNoRarity`; `minionsLeaveWithTheirSummoner`; `blinkKeepsItsDistance`; `blinkWithoutTargetDoesNothing`;
  `blastWarnsBeforeItHurts` (antes de `fuse-ticks`, ningún daño); `blastWorksWithoutAKiller`;
  `regenWaitsAfterAHit`; `regenWithoutTheKeyIsLikeBefore`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): acciones con aviso, aliados e invocados`.

### Task 4: Poner, quitar y guardar

**Files:** Create `…/elite/{EliteApplier,EliteSpawner,EliteRuntime}.java`. Modify `…/spawn/{PerformanceSettings,
SpawnCaps}.java`, `…/variant/VariantGroup.java`, `…/{OverhaulConfig,ContentPack,Overhaul}.java`, `MobsPlugin.java`,
`resources/{config,performance}.yml`; create `resources/elites/_rules.yml`. Test: `EliteApplierTest`, `EliteSpawnerTest`,
`EliteRuntimeTest`, `PerformanceSettingsTest`, `OverhaulConfigTest`, `ContentPackTest`.

**Produces:**
- `EliteApplier.apply(LivingEntity, List<EliteDefinition>)`: PDC `rpgroll-mobs:elites` (ids con comas) y, por cada uno,
  modificadores con clave `rpgroll-mobs:elite_<id>` (`add` → `ADD_NUMBER`, `multipliers` → `MULTIPLY_SCALAR_1`); vida al
  máximo; `TraitEngine.onApply`. `strip(LivingEntity)` quita toda clave que empiece por `elite_`, se conozca o no.
  `List<String> ids(LivingEntity)`.
- `EliteApplier.fits(LivingEntity, List<EliteDefinition>, Limits)`: aguante con los atributos de ahora más los nuevos, tamaño
  final hasta `max-scale` y, si crece, que el mundo no tenga choque en la caja agrandada.
- `EliteSpawner`: `CreatureSpawnEvent` en `HIGHEST`, registrado tras `DifficultyService`; lee `MobRarities.tierOf`.
- `EliteRuntime`: cargadas (`loaded()`), `List<EliteDefinition> of(LivingEntity)`; al entrar al mundo la apunta sin volver a
  aplicar nada; con el interruptor apagado, o un id que ya no existe, la limpia y vuelve a poner los que queden.
  `rescan()` en el arranque y en `reload`.
- `VariantGroup.ELITE`, `PerformanceSettings.elites()` = `Limits(2, 4, 60, 60, 0)`, sección `elites:`.
- `OverhaulConfig.SWITCHES` gana `overhaul.elites`; `ContentPack.FOLDERS`, `elites`. Con las rarezas apagadas, aviso en el log.

- [ ] Pruebas: `aRareOneOnlySometimes`; `aGalacticGetsTwoOrThree`; `noRarityNoElite`; `aVariantCanBeElite`;
  `modelledOnesSkipGiantAndSpectral`; `theGiantNeedsRoom`; `aFullChunkKeepsTheRarity`; `stripLeavesTheAttributesAsTheyWere`;
  `stripAlsoRemovesUnknownOnes`; `aReloadedChunkDoesNotGrowAgain` (mismos modificadores y misma vida);
  `turningThemOffCleansTheLoadedOnes`; `aDeletedFileIsForgotten`; `updatingAServerKeepsElitesOff`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): la rareza trae modificadores`.

### Task 5: Pelear

**Files:** Modify `…/behavior/{VariantHooks,VariantTicker}.java`, `…/elite/EliteRuntime.java`, `MobsPlugin.java`. Test:
create `EliteFightTest`; modify `TickOrderTest`.

**Produces:**
- `VariantHooks.run(MobTrigger, LivingEntity, VariantDefinition, LivingEntity target, String scope)`: `scope` va delante del
  id en las esperas. La firma de hoy equivale a `""`.
- `EliteRuntime` escucha golpear (`ATTACK`), recibir (`DAMAGED`), daño recibido en `HIGH` (resistencias con
  `VariantHooks.resisted` y `TraitEngine.onDamaged`) y morir (`DEATH`). Multiplica el daño que hace en `HIGH` con las mismas
  excepciones que la dificultad: producto de élites y dificultad hasta `max-damage-multiplier`.
- `VariantTicker` recorre la unión de `runtime.loaded()` y `elites.loaded()` con el mismo presupuesto; una criatura gasta un
  turno aunque sea las dos cosas. Por élite: rasgos periódicos, `PERIODIC` y su partícula (2, a media altura).
- La habilidad de `DEATH` corre después de que `VariantHooks` olvide a la criatura: sus esperas se vuelven a borrar al salir
  del mundo, para que no queden en memoria.
- Escondida (`Hiding.hidden`): ni partículas ni habilidades de élite.

- [ ] Pruebas: `aVampiricOneHeals`; `theSameSkillOfVariantAndEliteDoNotShareCooldown`; `resistsWhatItsFileSays`;
  `damageHasACeilingWithDifficulty` (1,8 × 1,5 → 2,0); `anArrowHitsHarder`; `aCreeperExplosionHitsHarder`;
  `hiddenOnesDoNotGiveThemselvesAway`; `aVanillaMobTicksToo`; `theBudgetIsShared`; `nothingIsKeptAfterDeath`; `noEliteNoCost` (sin élites, el
  ticker no toca criaturas vanilla).
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): las élites pelean`.

### Task 6: Premio y barra

**Files:** Modify `…/behavior/VariantHooks.java`, `…/elite/EliteRuntime.java`, `healthbar/HealthBars.java`,
`MobsPlugin.java`, `resources/lang/{es,en,pt_BR}.yml`; create `resources/loot-tables/elite_rewards.yml`. Test:
`EliteLootTest`, `HealthBarsTest`.

**Produces:**
- `VariantHooks.grant(EntityDeathEvent, LootTable, Player killer)`: el reparto de hoy sacado de `dropLoot`, sin cambiarlo.
- Una tirada de `elite_rewards` por modificador, en `HIGH` y después de `MobRarities`, para que la rareza no la multiplique.
  Solo con asesino jugador, si no es de spawner ni invocada, y si el daño ajeno es menos de la mitad de su vida máxima.
  Ajeno: todo lo que no venga de un jugador, su proyectil o su mascota.
- `elite_rewards.yml`: experiencia 8-15 (100 %), hierro 1-3 (30 %), oro 1-2 (20 %), esmeralda 1-2 (12 %), perla de ender 1
  (8 %), manzana dorada 1 (2 %).
- Prefijo de la barra: con modificadores, `Rareza · Mod · Mod ·`; sin ellos, igual que hoy. Nombre:
  `overhaul.elite.<id>.name` o el del archivo.

- [ ] Pruebas: `oneRollPerModifier`; `aFallFarmGetsNothing`; `aWolfCountsAsItsOwner`; `noKillerNoReward`;
  `theRarityDoesNotMultiplyIt`; `theBarNamesThem`; `withoutElitesTheBarIsTheSame`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): premio de élite y nombre en la barra`.

### Task 7: Comandos y validador

**Files:** Modify `…/command/{OverhaulCommand,OverhaulValidator}.java`, `resources/lang/*.yml`. Test:
`OverhaulValidatorTest`, `OverhaulInfoTest`.

**Produces:**
- `/mobadmin overhaul elites`; `/mobadmin overhaul elite <ids…|none>` sobre la criatura mirada (hasta 20 bloques), con
  autocompletado; avisa si no cabría, pero la pone. `here` añade el factor y su desglose.
- `OverhaulValidator.validateElites(Collection<EliteDefinition>, EliteRules, Set<String> tierIds, Set<String> behaviorIds,
  Set<String> traitIds, Predicate<String> attributeExists)` y `validateDifficulty(DifficultySettings, Set<String>
  regionIds)`: lo que pide la spec, y el modificador que no cabe nunca en un zombi galáctico (80 de vida, 2 de armadura).

- [ ] Pruebas: una por aviso; `theBundledRulesAreClean`; `theCommandReplacesThePrevious`; `noneCleans`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit `feat(mobs): comandos y validador de élites`.

### Task 8: Tres piloto y banco

**Files:** Create `resources/elites/{vampiric,volatile,giant}.yml`, `resources/behaviors/elite_{vampiric,volatile}.yml`;
`lang/*.yml`; `BundledContentTest`; versión `1.7.0` en `mobs/build.gradle.kts`.

- [ ] Pruebas en `BundledContentTest`: `everyEliteNamesWhatExists`, `everyEliteHasItsNameInThreeLanguages`. Commit.
- [ ] **Parar: pedir el OK de Sack** para compilar el jar de desarrollo.
- [ ] Banco 26.1.2 con Ana (`scripts/qaelites.js`): los tres piloto contra un jugador; círculo antes del daño; Gigante en una
  cueva baja; reinicio con los tres vivos; granja de caída. Apuntar en `QA.md`.

### Task 9: Los otros trece

**Files:** Create los trece `elites/*.yml` y sus `behaviors/elite_*.yml` y `traits/elite_*.yml` según la tabla de la spec;
`_rules.yml` completo; `lang/*.yml`.

- [ ] Prueba: `theSixteenAreThere` (ids exactos de la spec) y `forbiddenNamesExist`. Commit.
- [ ] **Parar: pedir el OK de Sack** para el segundo jar de desarrollo.
- [ ] Bancos 26.1.2 y 26.3: los 16 uno a uno; 2000 apariciones por rareza (raro 25 % ± 3, legendario 100 %, galáctico 2-3) y
  ninguna por encima de 45 s; dificultad con jugadores de nivel 5, 30 y 60; `overhaul validate` limpio; coste por tick con 60
  élites, comparado con el banco vacío.
- [ ] Actualización: arrancar sobre una carpeta de la 1.6.0; las dos claves en `false` y ninguna élite hasta encenderlas.
- [ ] Cliente 26.3: barra, partículas, círculo, Gigante, Espectral, Teletransportador. Capturas para Sack.
- [ ] Ajustar números en los YAML. Commit.

### Task 10: Cierre

- [ ] `./gradlew :mobs:test :dungeons:test :disasters:test :ascension:test :licensing:test --offline -q` → 0 fallos.
- [ ] Revisión final de la rama contra la spec y el Review Focus; arreglos con prueba que falle antes.
- [ ] Informe a Sack. Subir la rama, el jar de venta, la tienda, los docs y el despliegue: cada uno con su OK.
