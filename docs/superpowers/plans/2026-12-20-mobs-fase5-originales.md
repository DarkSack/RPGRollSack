# Mobs 1.6.0: criaturas originales — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (ejecución nativa, sin subagentes, por
> decisión de Sack). Los pasos usan casillas (`- [ ]`).

**Goal:** 20 criaturas que no existen en Minecraft, con modelo propio, que aparecen solas en su bioma y se van solas.

**Architecture:** una original es una variante con `original: true` sobre una criatura vanilla que pone la IA. No sustituye a
nadie: solo la crea `SpawnRuleEngine` desde `spawn-rules/`. Nace ya marcada, escondida y no persistente, así que nunca se ve
ni se cuenta como su base. Lo que su base haría de más se quita en el YAML (`remove-goals`, `sounds`, `forbid`).

**Tech Stack:** Java 25, Paper 26.1.x, JUnit 5 + Mockito, FreeMinecraftModels 2.12.3/2.14.0, generador Python de
`tools/mobs`.

**Spec:** `docs/superpowers/specs/2026-12-19-mobs-fase5-fauna-design.md`, apartado «Entrega 1.6.0: originales».

## Global Constraints

- Java solo contiene mecanismos; qué, cuándo, cuánto y qué está prohibido, en YAML.
- Una clave que falte vale lo que hace la 1.5.0. Las 88 variantes y las 4 reglas actuales se comportan igual.
- Al actualizar, `overhaul.originals` se escribe `false`; en una instalación nueva, `true`.
- Sin FreeMinecraftModels, o sin su modelo, una original no aparece.
- `:common` no se cambia. Ninguna firma pública de `MobsOverhaul` ni `TraitReactions` cambia.
- `./gradlew :mobs:test` sí; `build`/`shadowJar` solo tras el OK de Sack. Commits locales en `mobs-originales`; sin push.
- Nada copiado de Mojang en texturas ni modelos. Textos en es, en y pt_BR.
- Paquete base: `com.sack.rpgroll.mobs.overhaul` (abajo, `…`). Pruebas: `./gradlew :mobs:test --offline -q`.

## Decisiones mías al planear (lo que la spec no decía o no funcionaba tal cual)

1. **Interruptor propio**, `overhaul.originals`. Sin él, actualizar llenaría de osos un servidor en marcha. No depende de
   `replace-vanilla`, porque no sustituye a nadie.
2. **6 por jugador, no 8, y siempre con modelo.** La spec daba 8 criaturas y 6 modelos: las otras dos se verían como una
   vaca o un ahogado. Las originales tampoco esperan a tener un jugador a 48 bloques para ponerse el modelo.
3. **Suenan como ellas.** Un ciervo que muge rompe el efecto. `sounds:` calla a la base y pone los suyos, de los que ya trae
   el juego, con otro tono. El búho se queda con la voz del loro: es lo que imita a los hostiles.
4. **`remove-goals:`** quita objetivos de la IA de la base por su nombre de Paper. Sin esto el ciervo sigue al trigo, el
   tiburón da Gracia del delfín, la serpiente se mete en la piedra y el cangrejo busca dónde poner huevos.
5. **Nacen a 24 bloques o más de cualquier jugador**, como en vanilla. Las reglas cuelgan de apariciones que pueden ocurrir
   en una cueva justo debajo de alguien.
6. **El bioma se mira donde nace la criatura**, no donde salió el mob del que cuelga. Solo en las reglas con `place`.
7. **El mapache no hace desaparecer objetos.** Con algo recogido se vuelve persistente, y al morir lo suelta siempre.
8. **La luz de las luciérnagas** es brillo del modelo y partículas. No ilumina bloques.

## Review Focus

1. `/mobadmin reload` tras borrar el archivo de una original viva: se va; no queda una vaca ni un ahogado vanilla (Tarea 2).
2. Un plugin de terrenos o `MobVariantApplyEvent` cancela la aparición: no queda nada a medias (Tarea 2).
3. Reinicio con un ciervo con nombre o atado: sigue ahí, con modelo y sin los objetivos quitados (Tareas 2 y 4).
4. El mapache lleva un diamante del jugador y muere o se descarga el chunk: el diamante no se pierde (Tarea 4).
5. Clic con trigo, cubo, hueso, silla o semillas, con el evento de FMM y con el normal, y con Ranching puesto: nada (Tarea 5).

---

### Task 1: Qué es una original y sus topes

**Files:** Create `…/variant/VariantGroup.java`. Modify `…/variant/{VariantDefinition,VariantRules,VariantParser,
FaunaSettings,VariantManager,VariantRuntime}.java`, `…/spawn/{PerformanceSettings,SpawnCaps,SpawnRuleEngine}.java`,
`…/command/{OverhaulCommand,OverhaulValidator}.java`, `MobsPlugin.java`, `resources/{config,performance}.yml`.
Test: `VariantParserTest`, `FaunaSettingsTest`, `SpawnCapsTest`, `PerformanceSettingsTest`, `TransformRuleTest`,
`OverhaulValidatorTest`.

**Produces:**
- `VariantRules` gana `boolean original` (clave `original`, defecto `false`). `VariantDefinition.original()`.
- `enum VariantGroup { HOSTILE, FAUNA, ORIGINAL }` y `VariantGroup VariantDefinition.group()`. `fauna()` pasa a ser
  `group() == FAUNA`, o sea, `false` en una original; `VariantDefinition.fauna(String)` no cambia.
- `PerformanceSettings` gana `Limits originals` (4, 6, 40, 120, 6); `Limits limits(VariantGroup)`. En `performance.yml`,
  sección `originals:` sin `max-modeled-near-player`.
- `SpawnCaps.allows(VariantGroup, …)` y `add(UUID, VariantGroup, …)`. Las firmas viejas equivalen a `HOSTILE`.
- `VariantManager.byType` y `forType` no traen originales: ni `tryApply` ni `TransformRule` pueden elegirlas.
- Con `original`, `replace-vanilla-loot` vale `true` si falta. `config.yml`: `overhaul.originals`.
- Validador: original sin `model.id`; original con `replacement_chance` mayor que 0; original que ninguna regla usa.

- [ ] Pruebas: `anOriginalIsNotFauna`; `faunaSwitchesDoNotTouchOriginals` (`assertSame`); `originalsHaveTheirOwnLimits`;
  `aFullHerdOfOriginalsLeavesRoomForTheRest`; `originalsNeverReplace` (no salen en `forType`);
  `aConvertedZombieIsNotACrocodile`; `originalLootReplacesByDefault`; una del validador por aviso.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 2: Nacer, irse y no enseñar nunca la base

**Files:** Create `…/variant/Originals.java`. Modify `…/spawn/SpawnRuleEngine.java`,
`…/variant/{VariantApplier,VariantRuntime}.java`, `integration/ModelsIntegration.java`, `…/behavior/VariantTicker.java`,
`MobsPlugin.java`. Test: create `OriginalsTest`; modify `ModelCapTest`, `ExtraSpawnTimingTest`.

**Produces:**
- `SpawnRuleEngine.spawnVariant`: una original se crea con el `Consumer` de `World.spawnEntity`, antes de que nadie la vea:
  marcas PDC `variant` y `original`, `setPersistent(false)`, invisible y, si es `Ageable`, adulta. Así `MobRarities` y
  `RandomSizeListener` la reconocen como variante. Sin modelo disponible (`ModelsIntegration.canShow(String id)`: FMM listo y
  el modelo existe) devuelve vacío sin crear nada. Si la aplicación se cancela, la entidad se borra.
- `Originals.leaves(LivingEntity)`: se va si no tiene nombre, ni correa, ni lleva algo recogido. `Originals.keep(entity)`:
  `setPersistent(true)`; lo llaman la etiqueta, la correa y recoger un objeto.
- `VariantRuntime.track`: con marca `original` y variante desaparecida, o con `overhaul.originals` apagado, la borra si
  `leaves`; si no, se queda como esté. `attachModel` no mira tope ni distancia en `ORIGINAL`, y si el modelo no se puede
  poner no la enseña: la reintenta el ticker.
- `overhaul.originals` apagado impide las reglas de originales, en `onSpawned`. El comando y la API sí pueden crearlas.

- [ ] Pruebas: `isMarkedBeforeItAppears` (al llegar `CreatureSpawnEvent` ya lleva las dos marcas); `noModelNoCreature`;
  `aCancelledApplyLeavesNothing`; `isNotSaved`; `aNamedOneStays`, `aLeashedOneStays`; `anOrphanGoesAway`,
  `aNamedOrphanStays`; `itsBaseIsNeverShown` (sin sitio para el modelo no se llama a `reveal`); `originalsOffStopsTheRules`;
  `updatingAServerKeepsThemOff`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 3: Dónde nacen

**Files:** Create `…/spawn/SpawnPlace.java`. Modify `…/spawn/{ExtraSpawnRule,ExtraSpawnRuleParser,SpawnRuleEngine}.java`,
`…/command/OverhaulValidator.java`. Test: create `SpawnPlaceTest`; modify `ExtraSpawnRuleTest`.

**Produces:**
- `ExtraSpawnRule` gana `SpawnPlace place` (`null` si falta: como hoy), `int groupMin, groupMax` (clave `group: [2, 4]` o un
  número; defecto 1) y `int minPlayerDistance` (clave `min-player-distance`; 24 con `place`, 0 sin él). El constructor de 8
  argumentos se queda. Un `place` que no existe es un error al cargar que dice cuáles valen.
- `SpawnPlace.find(World world, int x, int z, int nearY)` → `Optional<Location>`:

| Valor | Dónde |
|---|---|
| `SURFACE` | encima de `MOTION_BLOCKING_NO_LEAVES`; suelo sólido que no sea hoja, tronco ni bedrock; sin líquido |
| `CAVE` | suelo a ±6 de `nearY`, con techo: por debajo de la superficie |
| `WATER` | agua con agua encima, a ±16 de `nearY` |
| `AIR` | de 3 a 6 bloques sobre la superficie, con dos de aire; nunca sobre el vacío |

- Con `place`, el bioma de la regla y las `conditions` de la variante (`ConditionMatcher`) se miran en el sitio elegido; el
  mundo y la dimensión, antes, y la probabilidad, la primera de todas. Cada miembro del grupo busca su sitio a 4 bloques del
  primero y pasa por los topes.

- [ ] Pruebas: `noPlaceIsLikeBefore`; `surfaceIsNotACaveNorATreetop`; `caveHasARoof`; `waterIsDeepEnough`;
  `airIsNotOverTheVoid`; `theBiomeIsTheOneOfTheSpot`; `conditionsCount` (un búho de día no sale); `neverNextToAPlayer`;
  `theGroupRespectsTheCaps`; `groupReadsANumberOrARange`; `unknownPlaceFails`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 4: Comportamiento por YAML

**Files:** Create `…/variant/VariantSounds.java`, `…/behavior/{Goals,OwnSounds}.java`, `resources/traits/flee.yml`.
Modify `…/variant/{Forbid,VariantRules,VariantParser}.java`, `…/behavior/{TraitDefinition,TraitParser,YamlTrait,
Restrictions,VariantHooks,VariantTicker}.java`, `…/command/OverhaulValidator.java`. Test: create `FleeTest`, `GoalsTest`,
`OwnSoundsTest`; modify `TraitsTest`, `RestrictionsTest`.

**Produces:**
- Rasgo `flee: {distance: 10, sneaking-distance: 4, speed: 1.4}`. En cada pasada, si un jugador en supervivencia o aventura
  está más cerca (agachado, la otra distancia), `Mob.getPathfinder().moveTo` a 10 bloques en dirección contraria; sin
  camino, prueba a 45° a cada lado. Atada, no huye.
- `remove-goals: [tempt, dolphin_swim_with_player]` en la variante, solo en originales: `Goals.strip(Mob, Set<String>)` con
  `Bukkit.getMobGoals()`, al nacer y al volver a cargar (`trackHook`). Un nombre que `VanillaGoal` no tiene es aviso.
- `sounds: {ambient, hurt, death, every: 8, volume: 1, pitch: 1}`, en cualquier variante. Con la sección, `setSilent(true)`
  con la marca `SILENCED` de siempre. `ambient` sale en el ticker, de media cada `every` segundos; `hurt` y `death`, en los
  eventos de `VariantHooks`. Un sonido que no existe es aviso del validador.
- `Forbid` gana `HIDE_IN_BLOCKS` (`EntityChangeBlockEvent` de una lepisma), `EQUIPMENT` (nace sin nada en manos ni armadura)
  y `LIGHTNING` (un rayo no la convierte; `TRANSFORM` ya cubre el cerdo).
- `VariantHooks.dropLoot`: al limpiar el botín vanilla de una original se conserva lo que recogió.

- [ ] Pruebas: `fleesFromAStandingPlayer`, `sneakingGetsCloser`, `creativeDoesNotScareIt`, `aLeashedOneDoesNotRun`;
  `removesOnlyTheNamedGoals`, `unknownGoalWarns`, `goalsAreIgnoredOutsideOriginals`; `itsBaseIsSilent`,
  `hurtAndDeathSound`, `ambientIsNotEveryPass`; `silverfishStayOutOfStone`, `bornWithEmptyHands`;
  `whatItPickedUpIsNotLost`, `aThiefIsNotRemoved`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 5: No es su base

**Files:** Modify `…/behavior/{ModelClicks,Offspring}.java`. Test: `ModelClicksTest`, `OffspringTest`.

**Produces:** `ModelClicks.onOriginal(PlayerInteractEntityEvent)` en `LOWEST`, las dos manos, con el clic de FMM y con el
normal. Etiqueta, atar y soltar hacen lo de siempre y llaman a `Originals.keep`; el resto se cancela, así Ranching y los
demás no lo ven. `EntityTameEvent`, `EntityBreedEvent` y `EntityMountEvent` de una original se cancelan.

- [ ] Pruebas: `anOriginalGivesNoMilk`, `isNotFed`, `isNotTamed`, `isNotMounted`, `isNotBred`; `canBeNamedAndStays`,
  `canBeLeashedAndStays`; `offHandDoesNothingEither`; `fmmAndPlainClicksAreTheSame`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 6: Tres piloto — ciervo, cocodrilo y búho

**Files:** Create `tools/mobs/originales.py`, `resources/variants/original/{deer,crocodile,owl}.yml`,
`resources/variants/_plantilla_original.yml`, sus `spawn-rules/*.yml`, `loot-tables/*_rewards.yml` y
`models/rpgroll_*.bbmodel`. Modify `lang/` (3), `docs/mobs/{catalogo,crear-criaturas}.md`, `mobs/build.gradle.kts` (1.6.0).
Test: `BundledContentTest`.

| id | Base | Vida / daño | Regla | De la base se quita | Botín |
|---|---|---|---|---|---|
| `deer` | `COW` | 14 / – | `SURFACE`, `[2, 4]`, 0,03, bosques y taigas | `tempt`, `breed`; huye | carne y cuero, astas |
| `crocodile` | `DROWNED` | 30 / 6 | `WATER`, 1, 0,03, pantano y manglar | equipo, quemarse, recoger, transformarse, atacar a no jugadores | piel, dientes |
| `owl` | `PARROT` | 8 / – | `AIR`, `[1, 2]`, 0,03, bosque oscuro y taigas, 18–5 h | `follow_mob`; huye | plumas |

- Las probabilidades son un punto de partida: el banco las ajusta.
- Modelos con la skill `minecraft-models`: `idle`, `walk`, `attack` y `death`. Ciervo con astas y cuello alto; cocodrilo de
  2,4 bloques, bajo y con cola; búho de cabeza ancha y disco facial, con alas plegadas en `idle` y abiertas en `walk`.

- [ ] Pruebas: `everyOriginalIsComplete` (modelo, regla, botín, nombre en los tres idiomas); `originalsDoNotReplace`;
  `theirGoalsExist`; `theirSoundsExist`; la plantilla, en `templatesWork`.
- [ ] Correr → FAIL. Modelos, YAML y textos. Mirar los PNG de vista previa. → PASS. Commit.
- [ ] Quien usa Mobs: `:dungeons:test :disasters:test :ascension:test`. → PASS.

### Task 7: Banco y cliente con los tres piloto (para aquí: pide el OK de Sack)

- [ ] Pedir OK para el jar de desarrollo (`:mobs:assemble -Prpgroll.dev=true`) y para usar su cliente.
- [ ] Banco 26.1.2: salen solas en su bioma, en su sitio y a su hora, nunca a menos de 24 bloques; cuántas hay tras 10 minutos
  quieto y explorando; se van al descargarse el chunk; con nombre o correa vuelven tras reiniciar; todos los clics con bot;
  WorldGuard con `mob-spawning` denegado; Ranching al lado; las cuevas siguen teniendo los mismos hostiles; TPS y
  `/mobadmin perf` con 120 vivas y nadie mirando. Banco 26.3: arranque y validador.
- [ ] Cliente 26.3: las tres, quietas, andando, nadando o volando, golpeando y muriendo; que no asome la base; los sonidos.
- [ ] Corregir lo que salga, con su prueba primero. Si un delfín no sirve de tiburón (punto 4 de la spec), se decide aquí.

### Task 8: Las otras 17

**Files:** los mismos tipos de archivo que la Tarea 6, para el resto de la tabla de la spec.

- El tamaño va en `stats.scale`: el modelo lo sigue. Los animales de otros (`puma`, `bear`, `boar`, `shark`) no atacan al
  jugador si no los toca; `boar` embiste con `LEAP` al fijarlo. `puma` caza, pero no toca animales con nombre ni de Ranching.
- Se quita de la base, además de `tempt` y `breed`: `shark` los `dolphin_*` de nadar con jugadores, tesoros y objetos;
  `snake` y `scorpion` los `silverfish_*`; `crab` los `turtle_*` de huevos y vuelta a casa; `bear` y `boar` el ataque a zorros.
- [ ] Pruebas: 20 en `everyOriginalIsComplete`; `noneBurnsHidesOrTransforms`; `thePumaLeavesFarmsAlone`.
- [ ] Correr → FAIL. Modelos, YAML y textos. → PASS. Commit.
- [ ] Guía `crear-criaturas.md`: sección «Criaturas originales» (`original`, `remove-goals`, `sounds`, `flee`, `place`,
  `group`). Catálogo: las 20.

### Task 9: Cierre (cada paso pide su OK)

- [ ] Banco y cliente con las 20: cada una sale sola en su bioma; el que no valga se cambia.
- [ ] Revisión de la rama entera y suite completa.
- [ ] Unir a `main` y push; jar de venta y tienda; docs; main con `overhaul.originals: true`.
