# Mobs 1.3.0, entrega 1: emboscada en YAML y tres pilotos — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (ejecución nativa, sin subagentes, por
> decisión de Sack). Los pasos usan casillas (`- [ ]`).

**Goal:** que una variante se esconda, espere quieta y salga de golpe, gobernada entera por YAML, con `moss_zombie`,
`birch_skeleton` y `rock_spider` completos.

**Architecture:** `HideSettings` lee `hide:` del rasgo y la variante lo retoca clave a clave. `Hiding` guarda quién está
escondido y decide esconder, despertar y recuperar. `Forbid` + `Restrictions` aplican lo prohibido. El equipo se oculta con
paquetes al jugador, sin tocar los objetos.

**Tech Stack:** Java 25, Paper 26.1.x, JUnit 5 + Mockito, FreeMinecraftModels, generador Python de `tools/mobs`.

**Spec:** `docs/superpowers/specs/2026-12-16-mobs-camuflaje-design.md`

## Global Constraints

- Java solo contiene mecanismos; qué, cuándo, cuánto y qué está prohibido, en YAML.
- Una clave que falte vale lo que hace la 1.2.0. Los archivos de la 1.2.0 no se tocan y se comportan igual.
- `:common` no se cambia. Ninguna firma pública de `MobsOverhaul` ni `TraitReactions` cambia.
- `./gradlew :mobs:test` sí; `build`/`shadowJar` solo tras el OK de Sack. Commits locales; sin push.
- Nada copiado de Mojang en texturas ni modelos. Textos en es, en y pt_BR.
- Paquete base: `com.sack.rpgroll.mobs.overhaul` (abajo, `…`).

## Review Focus

1. El servidor se apaga o el chunk se descarga con la criatura escondida: al volver, se mueve (Tarea 3, `recover`).
2. `/mobadmin reload` borra la variante o cambia su `hide` mientras está escondida: despierta (Tarea 3).
3. Rompen el bloque de debajo o el agua la arrastra: sale sin atacar (Tarea 3).
4. Creativo o espectador al lado: no la despierta; y no se esconde delante de alguien a quien atacaría ya (Tarea 3).
5. Otro plugin ya la tenía sin IA o en silencio: al despertar no se le cambia (Tarea 3).

---

### Task 1: Lo que seguía fijo en Java pasa a YAML

**Files:** Modify `…/spawn/PerformanceSettings.java`, `…/spawn/SpawnRuleEngine.java`, `…/spawn/SpawnContextFactory.java`,
`…/variant/VanillaEntityCatalog.java`, `…/behavior/{TraitDefinition,TraitParser,YamlTrait,TraitEngine,VariantTicker}.java`,
`resources/performance.yml`, `resources/vanilla-entities.yml`, `MobsPlugin.java`. Test: `PerformanceSettingsTest`,
`VanillaEntityCatalogTest`, `TraitsTest`.

**Produces:** `PerformanceSettings` suma `double periodicEverySeconds, int extraSpawnTries, int playerLevelRange,
double maxExplosionRadius` (defectos 3, 8, 64, 1.0) y conserva un constructor de 7 argumentos con esos defectos.
`VanillaEntityCatalog.protects(String what)` (`TAMED`, `NAMED`; sin la clave `protect`, las dos). `Blink(min, max,
particle, particleCount, tries)`, `Leap(height, push, minDistance)`.

- [ ] Pruebas: `readsTheBehaviourLimits` (3/8/64/1.0 sin archivo; 5/2/10/1.5 escritos); `protectDefaultsToTamedAndNamed`,
  `protectCanBeEmptied`, `protectIsNotAnEntityType`; `blinkAndLeapKeepTheOldDefaults` (20, 8, 2).
- [ ] Correr `:mobs:test` → FAIL. Implementar. → PASS. Commit.

### Task 2: Leer `hide:`, `forbid:`, `allow:` y `model:`

**Files:** Create `…/behavior/HideSettings.java`, `…/variant/Forbid.java`, `…/variant/VariantRules.java`. Modify
`TraitDefinition`, `TraitParser`, `VariantDefinition`, `VariantParser`, `TraitEngine`. Test: `HideSettingsTest`,
`VariantParserTest`, `TraitsTest`.

**Produces:**
- `record HideSettings(List<String> onBlocks, boolean inWater, boolean needsModel, boolean still, boolean silent, boolean
  burnsInDay, boolean alignToBlock, double invisibleSeconds, String animation, Particle particle, Material particleBlock,
  int particleCount, double particleEverySeconds, double particleDistance, double particleHeight, Reveal reveal, double
  returnAfter)` y `record Reveal(double distance, double sneakingDistance, boolean lineOfSight, boolean onDamage, boolean
  onClick, boolean attack, String animation, double animationSeconds)`.
- `static HideSettings from(ConfigurationSection s, HideSettings base, String owner)`: cada clave ausente toma la de `base`.
  `HideSettings.LEGACY`: sin bloques, quieta no, invisible 2 s, 3 partículas en cada pasada, sin `reveal`.
- `enum Forbid {BABY, RIDER, PICK_UP_ITEMS, PICK_UP_BLOCKS, BREAK_DOORS, BURN_IN_DAY, TRANSFORM, TELEPORT,
  TARGET_NON_PLAYERS}` con `static Optional<Forbid> of(String)`.
- `record VariantRules(ConfigurationSection hide, Set<Forbid> forbid, Set<Forbid> allow, boolean hideEquipment,
  Map<String, String> animations)`; `VariantRules.NONE`; `String animation(String id)` (sin entrada, el mismo id).
  `VariantDefinition.rules()` como último campo, con constructor sin él para no romper a nadie.
- `TraitEngine.hide(VariantDefinition)` → `HideSettings` o `null`; `TraitEngine.forbidden(VariantDefinition)` →
  `Set<Forbid>` = (rasgos ∪ variante) − `allow`. Con caché que limpia `clearCache()`.

- [ ] Pruebas: `burrowReadsAsBefore`; `aVariantChangesOnlyTheKeysItWrites` (cambia `particle-block` y `reveal.distance`, y
  conserva `sneaking-distance`); `anUnknownParticleSaysWhich`; `aVariantCanHideWithoutATrait`; `forbidJoinsTraitAndVariant`;
  `allowRemovesAnInheritedOne`; `anUnknownForbidIsAWarning` (variante) y error que lo nombra (rasgo);
  `animationsCanBeRenamed`.
- [ ] FAIL → implementar → PASS. Commit.

### Task 3: `Hiding`: esconder, esperar, salir y recuperar

**Files:** Create `…/behavior/Hiding.java`, test `HidingTest`. Modify `YamlTrait` (sale todo lo de `hide`), `TraitEngine`,
`VariantAnimator`, `VariantRuntime`, `core/MobTrigger.java` (`REVEAL`, `HIDE` al final), `MobsPlugin`.

**Produces:** `Hiding implements Listener, Runnable`: `void tick(LivingEntity, VariantDefinition)` (pasada del ticker),
`void run()` (cada 2 ticks, solo escondidas), `boolean hidden(LivingEntity)`, `void reveal(LivingEntity, LivingEntity
cause)`, `void recover(LivingEntity)`, `void recoverAll()`, `String animation(LivingEntity, VariantDefinition)`, `boolean
once(LivingEntity)` (la animación en curso no es un bucle), `void triggers(Triggers)` con `interface Triggers { void
run(MobTrigger, LivingEntity, VariantDefinition, LivingEntity); }`. `TraitEngine.hiding()`.

Reglas: sin `reveal` se comporta como la 1.2.0 (sin estado). Con `reveal`, la marca PDC `rpgroll-mobs:hidden` (byte) guarda
qué cambió: 1 = IA, 2 = silencio, 4 = arder al sol; `recover` deshace solo eso. `recover` se llama en
`VariantRuntime.track`, en `onStrip`, en el reload y en `onDisable`.

- [ ] Pruebas: `staysStillSilentAndUnburntWhileHidden`; `wakesAtFourBlocksAndTargetsThePlayer`; `aSneakingPlayerGetsCloser`
  (3 bloques: agachado no, de pie sí); `noLineOfSightNoAmbush`; `creativeAndSpectatorDoNotWakeIt`;
  `aHitWakesItAgainstTheAttacker`; `aClickWakesIt`; `noOtherTargetWhileHidden`; `losingTheBlockWakesItWithoutAttacking`;
  `hidesAgainOnlyAfterTenCalmSeconds`; `doesNotHideInFrontOfItsPrey`; `withoutModelItDoesNotHide`;
  `recoverUndoesOnlyWhatItChanged` (ya sin IA de antes: no se esconde); `revealAndHideRunTheirSkills`;
  `theRevealAnimationPlaysOnce`; `burrowKeepsWorkingWithoutReveal` (la prueba vieja sigue igual).
- [ ] FAIL → implementar → PASS. Commit.

### Task 4: `forbid` en el servidor

**Files:** Create `…/behavior/Restrictions.java`, test `RestrictionsTest`. Modify `SpawnRuleEngine`, `MobsPlugin`.

**Produces:** `Restrictions implements Listener`, `onApply(LivingEntity, VariantDefinition)` (recoger objetos, arder),
eventos de bloques, puertas, combustión por sol, conversión, teletransporte y objetivo;
`static boolean fits(LivingEntity, Set<Forbid>)` (crías y jinetes), usado por `SpawnRuleEngine.tryApply` a través de
`restrictions(Function<VariantDefinition, Set<Forbid>>)`.

- [ ] Pruebas, una por valor, más `nothingForbiddenNothingCancelled`, `aBabyStaysVanilla`, `aRiderStaysVanilla`,
  `aligningIsNotATeleport` (el propio centrado de `Hiding` no se cancela).
- [ ] FAIL → implementar → PASS. Commit.

### Task 5: Nada flota sobre el modelo y el tamaño aleatorio respeta al modelo

**Files:** Create `…/variant/HiddenEquipment.java`, test `HiddenEquipmentTest`. Modify `VariantRuntime`,
`size/RandomSizeListener.java`, la clase de rarezas si también escala, `MobsPlugin`.

**Produces:** `HiddenEquipment implements Listener`: al poner el modelo, al empezar a seguir a la criatura y al cambiar su
equipo, manda a quien la ve las seis ranuras vacías un tick después; al perder el modelo, las reales.
`VariantRuntime.modelHook(BiConsumer<LivingEntity, Boolean>)`. `RandomSizeListener.modeledVariant(Predicate<LivingEntity>)`.

- [ ] Pruebas: `emptyHandsWhileModeled`, `realGearWhenTheModelGoes`, `hideEquipmentFalseLeavesItAlone`,
  `aModeledVariantKeepsItsSize`, `rpgrollModeledTrueStillScalesIt`.
- [ ] FAIL → implementar → PASS. Commit.

### Task 6: Acciones `LEAP` y `PARTICLE` con bloque

**Files:** Modify `…/action/OverhaulActions.java`, `registry/BuiltinMobActions.java`, validador. Test: `OverhaulActionsTest`.

**Produces:** `LEAP` (`strength` 1.0, `vertical` 0.4; la criatura hacia `ctx.target()`, sin objetivo no hace nada).
`PARTICLE` acepta `particle-block`; una partícula de bloque sin él avisa y no lanza excepción.

- [ ] Pruebas: `leapGoesTowardTheTarget`, `leapWithoutTargetDoesNothing`, `blockParticlesUseTheirBlock`.
- [ ] FAIL → implementar → PASS. Commit.

### Task 7: Los tres pilotos

**Files:** Create `resources/traits/ambush.yml` (spec §4.1, literal), `resources/variants/{zombie/moss_zombie,
skeleton/birch_skeleton,spider/rock_spider}.yml`, `resources/loot-tables/{moss_zombie,birch_skeleton,rock_spider}_rewards.yml`,
`resources/variants/_plantilla_camuflado.yml`, `tools/mobs/camuflaje.py`, `resources/models/rpgroll_<id>.bbmodel`. Modify
`lang/{es,en,pt_BR}.yml`, `docs/mobs/{catalogo,crear-criaturas}.md`, `OverhaulValidator`, `BundledContentTest`,
`build.gradle.kts` y `plugin.yml` (1.3.0).

| | moss_zombie | birch_skeleton | rock_spider |
|---|---|---|---|
| Entidad y bioma | ZOMBIE, `lush_caves` | SKELETON, `birch_forest`, `old_growth_birch_forest` | SPIDER, `stony_peaks`, `windswept_hills`, `windswept_gravelly_hills` |
| Probabilidad | 0.15 | 0.15 | 0.15 |
| `stats` | — | — | `scale: 0.7` |
| Pista | FALLING_DUST de MOSS_BLOCK | FALLING_DUST de BIRCH_LEAVES | FALLING_DUST de GRAVEL |
| `REVEAL` | BLOCK_MOSS_BREAK, lentitud 2 s radio 3 | BLOCK_WOOD_BREAK y hojas | BLOCK_STONE_BREAK, PUSH_AREA 0.8 |
| Botín | MOSS_BLOCK 1–2, 50 % | BIRCH_LOG 1–2, 50 % | COBBLESTONE 1–2, 50 % |
| Disfraz | roca de 1 bloque | tronco de 1×3 | roca de 1,5 |

Modelo: hueso `disguise` hijo de `root`, a escala 0,01 en todas las animaciones menos `hide`; en `hide`, el cuerpo a 0,01 y
el disfraz a 1; `reveal` (0,6 s) cruza las dos. En la araña, el disfraz envuelve la cabeza vanilla a escala 0,7.

- [ ] Pruebas en `BundledContentTest`: `modelsHaveTheirAnimations` pide además `attack`, `hide` y `reveal` donde toque;
  `ambushersCanActuallyHide` (cada variante con `ambush` tiene modelo, pista y `REVEAL`); `fifteenCreepers` cuenta solo la
  familia; validador sin avisos. `OverhaulValidatorTest`: bloque de `hide` inexistente en una variante; `still` sin `reveal`.
- [ ] FAIL → contenido y modelos, mirando cada vista previa → `python tools/validate-models.py` sin errores → PASS. Commit.

### Task 8: Banco y cliente (puerta: OK de Sack para compilar el jar de desarrollo)

- [ ] Preguntar a Sack. Con su OK: `./gradlew :mobs:shadowJar -Prpgroll.dev=true`, solo para el banco.
- [ ] Banco `mobs-overhaul-qa` (26.1.2, FMM 2.12.3): guion `qacamu.js` con las comprobaciones del §9 de la spec, reinicio y
  recarga de chunk incluidos, y repetir `qa1.js` (creepers) como regresión.
- [ ] Cliente en `mobs-overhaul-qa263`: los tres, escondidos y fuera; sin ojos, arco ni armadura flotando; foto a Sack.
