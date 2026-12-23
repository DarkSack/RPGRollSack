# Mobs 1.9.0: hechizos en criaturas y cinco jefes. Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (nativo; Sack pidió sin subagentes). Los pasos
> usan casillas (`- [ ]`).

**Goal:** que cualquier criatura de Mobs pueda lanzar un hechizo de Magic como ataque con aviso, y cinco jefes de altar nuevos.
**Architecture:** Magic admite un lanzador que no es jugador, con sus límites en un `CreatureCast` que rellena quien llama.
Mobs lo usa desde una sola clase (`MagicBridge`) a través de la acción `CAST_SPELL`, que recibe la marca del ataque. Los jefes
son solo YAML y modelos.
**Tech Stack:** Java 25, Paper 26.1/26.3, JUnit 5, Mockito 5, `minecraft-models` para los modelos.
**Spec:** docs/superpowers/specs/2026-12-23-mobs-190-magia-jefes-design.md

## Global Constraints

- Rama `mobs-190`, worktree `E:\Dev\scratchpad\rpgroll-mobs-fauna`. Commits locales. Compilar jars, unir a main, subir, vender,
  publicar docs y desplegar: cada uno pide su permiso a Sack.
- **Para los jugadores, Magic no cambia.** Las firmas `cast(String, Player)` y `cast(String, Player, SpellCatalyst)` se quedan.
- Un hechizo de criatura solo alcanza a jugadores en supervivencia o aventura; en un altar, solo a los participantes. No toca
  bloques, no ejecuta comandos, no invoca, no pone fuego en el suelo.
- Mobs funciona sin Magic y con Magic anterior a la 1.1.14. Lib, FX y Effects no cambian.
- Todo número de los jefes está en YAML. Ningún jefe tiene código propio. Avisos de 0,6 s como mínimo.
- Cada animación de ataque dura su aviso + 0,35 s (`BundledContentTest`).
- Un solo cliente de Minecraft y un solo bot a la vez.
- Pruebas: `./gradlew :magic:test :mobs:test --offline -q --continue`.

## Review Focus

- La criatura muere, se descarga o su pelea se corta con un proyectil en el aire o un `DELAY` a medias: el hechizo se corta
  sin error y sin dañar (tarea 2).
- El objetivo se desconecta o cambia de mundo durante el aviso: se lanza a la marca o no pasa nada, nunca una excepción
  (tareas 4 y 5).
- Criatura y punto de mira en el mismo sitio: la dirección no puede dar NaN (tarea 2).
- `/magicadmin reload` quita un hechizo a media pelea, y Magic desactivado con el servidor en marcha (tarea 5).
- Un aldeano, una mascota u otro jugador entre el jefe y su objetivo: el proyectil lo atraviesa y no se gasta (tarea 2).

---

### Task 1: Fijar lo que hoy hace Magic con un jugador

**Files:** Create `magic/src/test/java/com/sack/rpgroll/magic/engine/PlayerCastTest.java`

**Interfaces:** Produces: la red de seguridad de la tarea 2. No se toca código de producción.

- [ ] **Step 1:** Escribir las pruebas con `SpellComponentExecutor` y `SpellCastContext` reales y mundo simulado; una por
  comportamiento:
  - `areaHurtsEveryLivingButTheCaster`: jugador, zombi y aldeano cerca reciben `damage(5, lanzador)`; el lanzador no.
  - `lineAndConeFollowTheEyes`: alcanzan a quien está delante y no a quien está detrás.
  - `chainJumpsToTheNearest`, `directUsesTheTargets`, `pushFollowsTheLook`, `pullComesToTheCaster`.
  - `resistanceTakesUpToEightyPercent`.
  - `breakBlockGoesThroughThePlayer`: `Player.breakBlock` se llama una vez.
  - `igniteWithoutTargetsAsksForTheBlock`: lanza `BlockIgniteEvent`.
  - `commandRunsInTheConsole`, `summonSpawns`, `messageReachesTheCaster`.
- [ ] **Step 2:** `./gradlew :magic:test --offline -q --tests '*PlayerCastTest'`. Expected: PASS. Fijan lo que hay; si una
  falla, la prueba está mal, no el código.
- [ ] **Step 3:** Comprobar que muerden: cambiar a mano `!entity.equals(caster)` en `executeDamageArea`, ver que
  `areaHurtsEveryLivingButTheCaster` falla y deshacerlo.
- [ ] **Step 4:** Commit `test(magic): fija lo que hace cada componente en manos de un jugador`.

### Task 2: Una criatura como lanzador

**Files:**
- Create `magic/src/main/java/com/sack/rpgroll/magic/api/CreatureCast.java`
- Modify `engine/SpellCastContext.java`, `engine/SpellComponentExecutor.java`, `engine/SpellCastEngine.java`, `api/MagicAPI.java`
- Test `magic/src/test/java/com/sack/rpgroll/magic/engine/CreatureCastTest.java`

**Interfaces — Produces:**

```java
public record CreatureCast(LivingEntity caster, Location aim, boolean fromAim, double power,
        Predicate<Player> victims, BiConsumer<Player, Double> damage) {}

// MagicAPI
public boolean hasSpell(String spellId)
public CastResult castAs(String spellId, CreatureCast cast)   // sin maná, espera, runas, afinidad ni SpellCastEvent

// SpellCastContext
LivingEntity caster(); Player player();        // player(): null si es una criatura
CreatureCast creature();                       // null si es un jugador
Location origin(); Vector direction();         // jugador: ojos y mirada de ese instante, como hoy
boolean reaches(LivingEntity e);               // jugador: todo menos él mismo; criatura: solo Player que pase victims
void hurt(LivingEntity target, double amount); // resistencia mágica y luego damage(…) o el de CreatureCast
boolean alive();                               // criatura: isValid() && !isDead(); jugador: siempre true
```

Con una criatura, `direction()` se calcula una vez, de sus ojos a `aim`; si están a menos de 0,01, hacia donde mira. Con
`fromAim`, `origin()` y el `currentLocation` inicial son `aim`.

- [ ] **Step 1: Pruebas que fallan** (`CreatureCastTest`):
  - `onlyHurtsAllowedPlayers`: área con un permitido, un no permitido, un aldeano y otra criatura: solo el primero, y por
    `CreatureCast.damage`.
  - `projectileGoesThroughTheRest`: un aldeano y un jugador no permitido en medio no lo paran; llega al permitido.
  - `aimIsFixed`: si la criatura gira después de lanzar, línea y cono siguen hacia `aim`.
  - `fromAimStartsAtTheMark`: el área se mide desde `aim`.
  - `noNaNWhenAimIsTheCaster`.
  - `powerMultipliesDamageAndHeal`: `amount: 10`, `power: 1.5` → 15.
  - `touchesNothing`, parametrizada con `BREAK_BLOCK`, `PLACE_BLOCK`, `FREEZE_WATER`, `COMMAND`, `SUMMON`, `MESSAGE`: ni
    bloques, ni eventos, ni consola, ni entidades.
  - `igniteBurnsTargetsNotTheGround`.
  - `diesWithTheCaster`: muerta tras el lanzamiento, ni el proyectil ni lo que va tras un `DELAY` hacen daño.
  - `noCostNoEvent`: ningún `SpellCastEvent` ni libro de hechizos.
  - `unknownSpellFails` y `missingSchoolFails`: `CastResult.success()` falso, sin excepción.
- [ ] **Step 2:** `./gradlew :magic:test --offline -q --tests '*CreatureCastTest'`. Expected: no compila (`CreatureCast` no existe).
- [ ] **Step 3:** Implementar. `caster` pasa a `LivingEntity` en el contexto; los filtros `!entity.equals(caster)` pasan a
  `context.reaches(living)`; `hurt` se muda al contexto. Los componentes de bloque, comando, invocación y mensaje empiezan
  con `if (context.player() == null) return;`. `runFrom` y cada paso del proyectil miran `alive()`.
- [ ] **Step 4:** `VISUAL`, `trail-effect`, `impact-effect` y el efecto de la escuela, con criatura: si el efecto tiene algún
  paso con `target` `SELF` o `ALL_NEARBY`, se omite; si no, se lanza con el jugador permitido más cercano como espectador
  y el punto actual; sin ninguno cerca, se omite. Prueba `visualTiedToTheCasterIsSkipped`.
- [ ] **Step 5:** `./gradlew :magic:test :combat:test :emotes:test --offline -q --continue`. Expected: PASS, incluida `PlayerCastTest`
  sin tocarla.
- [ ] **Step 6:** Commit `feat(magic): una criatura puede lanzar un hechizo, solo contra quien se le permita`.

### Task 3: Escuela del vacío y tres hechizos

**Files:** Create `magic/src/main/resources/schools/void.yml`, `spells/ice_spear.yml`, `spells/spectral_wave.yml`,
`spells/void_rift.yml`; Modify `engine/SpellCastEngine.java`, `spells/_reference_full.yml`; Test
`magic/src/test/java/com/sack/rpgroll/magic/core/BundledSpellsTest.java`

**Interfaces — Produces:** hechizos `ice_spear`, `spectral_wave`, `void_rift`; parámetro `pierce: <n>` de `PROJECTILE`
(a cuántos atraviesa; de fábrica, lo de hoy).

| Hechizo | Componentes |
|---|---|
| `ice_spear` | `PROJECTILE` speed 1.6, max-distance 24, hit-radius 1.0, estela `SNOWFLAKE` ×3; `DAMAGE_DIRECT` 16; `APPLY_EFFECT` `frozen`; `VISUAL` `frost_shatter` |
| `spectral_wave` | `PROJECTILE` speed 0.7, max-distance 18, hit-radius 1.6, pierce 8, estela `SOUL` ×6 con trail-offset 0.8; `DAMAGE_DIRECT` 18 |
| `void_rift` | `PARTICLE` `REVERSE_PORTAL` 40; `DELAY` 10; `DAMAGE_AREA` radius 3, amount 20; `PULL` strength 1.0; `SOUND` `ENTITY_ENDERMAN_TELEPORT` |

- [ ] **Step 1:** Prueba `everyBundledSpellIsSound`: cada YAML se lee, su escuela existe, partículas y sonidos existen, su
  `effect-id` existe en los recursos de `fx` o `effects`, y ninguno de los tres nuevos está en un grimorio de fábrica.
  Prueba `pierceFromYaml` en `CreatureCastTest`: con `pierce: 8` alcanza a dos jugadores en fila; sin él, solo al primero.
- [ ] **Step 2:** Correrlas. Expected: FAIL (los ficheros no existen; `pierce` no hace nada).
- [ ] **Step 3:** Escribir los YAML y el parámetro. Coste, espera y rareza para jugadores: 25, 40 y 35 de maná; 60, 120 y
  160 ticks; RARE los tres. Documentar `pierce` en `_reference_full.yml`.
- [ ] **Step 4:** `./gradlew :magic:test --offline -q`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(magic): escuela del vacío y tres hechizos`.

### Task 4: La marca llega a las acciones

**Files:** Modify `mobs/.../registry/MobActionContext.java`, `attack/AttackPicker.java`, `attack/AttackRunner.java`,
`MobsPlugin.java`; Test `AttackPickerTest`, `AttackRunnerTest`, `MobActionContextTest`

**Interfaces — Produces:**

```java
record MobActionContext(LivingEntity mob, MobDefinition definition, LivingEntity target, String displayName,
        List<Location> marks)          // vacía fuera de un ataque; los dos constructores actuales se quedan
AttackPicker.pick(…, Predicate<AttackDefinition> usable, …)   // tras onCooldown
new AttackRunner(actions, later, clock, random, Predicate<AttackDefinition> usable)  // el de 4 argumentos: todos valen
```

`marks` se fija al empezar el aviso: en `MARKS` y con `at: TARGET`, el centro de cada área, 0,2 por encima del suelo; en las
demás, donde estaba el objetivo, a media altura.

- [ ] **Step 1:** Pruebas:
  - `endKnowsWhereItWasMarked`: el objetivo se mueve durante el aviso y `marks` sigue siendo el punto inicial.
  - `everyMarkOnce`: `MARKS` con 2 jugadores y `scatter: 2` da 4 puntos en un solo contexto.
  - `aSpellItCannotUseIsNeverPicked` y `anUnusableFollowUpIsSkipped`.
  - `phaseMultipliesTheSpellToo`: con `damage: 1.5` en la fase, `CAST_SPELL` recibe `power` 1.5, o 3 si traía 2.
- [ ] **Step 2:** `./gradlew :mobs:test --offline -q --tests '*attack*'`. Expected: FAIL.
- [ ] **Step 3:** Implementar. `scaled` multiplica `power` (1 si falta) en `CAST_SPELL`. El encadenado comprueba `usable` al
  decidir y al empezar.
- [ ] **Step 4:** `./gradlew :mobs:test --offline -q`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(mobs): las acciones de un ataque saben dónde se marcó`.

### Task 5: `CAST_SPELL`

**Files:** Create `mobs/.../integration/MagicBridge.java`, `mobs/.../overhaul/action/SpellAction.java`; Modify `MobsPlugin.java`,
`mobs/src/main/resources/plugin.yml`, `mobs/build.gradle.kts`; Test `mobs/src/test/java/com/sack/rpgroll/mobs/overhaul/action/SpellActionTest.java`

**Interfaces:** Consumes: `MagicAPI.hasSpell`, `castAs`, `CreatureCast` (tarea 2); `marks`, `usable` (tarea 4). Produces:

```java
/** Lo que Mobs necesita de Magic. NONE: no hay Magic. */
interface Spells { Spells NONE; boolean has(String id); void cast(String id, LivingEntity caster, Location aim,
        boolean fromAim, double power, Predicate<Player> victims, BiConsumer<Player, Double> damage); }
SpellAction.register(ActionRegistry, Supplier<Spells>, Function<LivingEntity, Collection<Player>> arena)
SpellAction.usable(Supplier<Spells>) -> Predicate<AttackDefinition>   // false si algún CAST_SPELL suyo no existe
```

- [ ] **Step 1:** Pruebas con un `Spells` de mentira:
  - `castsOncePerMark`; `withoutMarksItAimsAtTheTarget`; `withoutTargetNothingHappens`.
  - `aTargetGoneMidWarningIsHarmless`: ataque con marca y objetivo desconectado: se lanza a la marca.
  - `onlyWhoFightsInTheArena`: con arena, solo participantes; sin arena, quien esté en supervivencia o aventura.
  - `damageCountsAsAnAbility`: el daño corre dentro de `ScriptedDamage`, también si llega ticks después.
  - `usableFollowsMagic`: deja de valer cuando `has` pasa a falso y vuelve cuando vuelve.
- [ ] **Step 2:** Correrlas. Expected: no compila.
- [ ] **Step 3:** Implementar. `MagicBridge.current()` devuelve `NONE` si `SoftDepend.enabled("RPGRoll-Magic")` es falso,
  si falta la clase `CreatureCast` (Magic anterior a la 1.1.14; un solo aviso al arrancar) o si `MagicAPI.isReady()` es
  falso. Se pregunta en cada uso; solo la búsqueda de la clase se recuerda. `softdepend` gana `RPGRoll-Magic`; `build.gradle.kts`,
  `compileOnly(project(":magic"))`.
- [ ] **Step 4:** `./gradlew :mobs:test --offline -q`. Expected: PASS. `BundledContentTest.everyActionIsRegistered` conoce `CAST_SPELL`.
- [ ] **Step 5:** Commit `feat(mobs): acción CAST_SPELL, con Magic si está`.

### Task 6: Validador

**Files:** Modify `mobs/.../overhaul/command/BossValidator.java`, `MobsPlugin.java`; Magic `api/MagicAPI.java`; Test `BossValidatorTest`

**Interfaces — Produces:** `Known` gana `Function<String, Reach> spell` (`null`: no existe) y `boolean magic`;
`record Reach(double radius, double width, Set<String> ignored)`. Magic gana `MagicAPI.reach(String) -> double[]{radio, ancho}`
y `MagicAPI.ignoredByCreatures(String) -> Set<String>`; `MagicBridge` los une en `Reach`.

- [ ] **Step 1:** Una prueba por aviso del diseño (hechizo que no existe; alcanza más que su marca, con círculo y con
  línea; componentes que se ignoran; `CAST_SPELL` con `DAMAGE` en `hit`; sin Magic, nadie llega a una torre) y
  `withoutMagicItIsOnlyANote`: sin Magic, los hechizos no se dan por inexistentes; sale una sola línea informativa.
- [ ] **Step 2:** Correrlas. Expected: FAIL.
- [ ] **Step 3:** Implementar. La regla de la torre se evalúa sin contar los ataques con hechizo.
- [ ] **Step 4:** `./gradlew :magic:test :mobs:test --offline -q --continue`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(mobs): el validador revisa los hechizos de los ataques`.

### Task 7: Titán glaciar, de principio a fin

**Files:** Create `mobs/src/main/resources/mobs/bosses/glacial_titan.yml`, `encounters/glacial_titan.yml`,
`models/rpgroll_glacial_titan.bbmodel`; Modify `tools/mobs/jefes.py`, `BundledContentTest.java`

**Interfaces:** Consumes: `ice_spear` (3), `CAST_SPELL` (5). Produces: la forma de los cuatro jefes que siguen.

Vida 950, daño 9, armadura 12, velocidad 24, escala 1.7, base `HUSK`, débil al fuego (+25 %). `every: 3.6s`.

| id | Forma | Medidas | range | cooldown | peso | warn | Golpe |
|---|---|---|---|---|---|---|---|
| `ice_spear` | LINE | 22 × 2.4 | 5-22 | 7s | 12 | 1.1s | `end`: `CAST_SPELL` `ice_spear`, `from: SELF` |
| `stomp` | CIRCLE | 5 | 0-7 | 7s | 10 | 1.3s | 22 + SLOWNESS 40 t nivel 1 |
| `blizzard` | CONE | 9, 80° | 0-9 | 9s | 9 | 1.4s | 14 + congelación 100 t; `when: {still: 2.5, close: 1.5}` |
| `icicles` | MARKS | 2.2, max 8, scatter 4 | 0-24 | 9s | 10 | 1.5s | 18; `when: {unreachable: 4, crowd: 1.5}` |
| `frost_ring` | RING | 8, hueco 2.6 | 0-8 | 9s | 8 | 1.4s | 20 + PUSH 1.0 |

Fase al 50 %: `every: 2.6s`, `icicle_storm` (como `icicles` con scatter 12, peso 0 → 13) en lugar de `icicles`, `combo: 0.4`,
`ice_spear` encadena con `stomp`. Altar, ofrenda, biomas y espera: los del diseño, arena 20, `min-open-height: 6`.

- [ ] **Step 1:** Prueba `theEightAltarsAreThere` en `BundledContentTest`: de momento, espera `glacial_titan` entre los ids.
  `theBundledBossesAreClean` recibe los alcances leídos de los YAML de Magic. Expected: FAIL.
- [ ] **Step 2:** Modelo en `jefes.py`: cuerpo de placas de hielo sin rostro, núcleo azul que brilla en el pecho, un brazo
  acabado en lanza. Animaciones: `idle`, `walk`, `attack`, `death` y una por fila de la tabla. Mirar las vistas previas y
  repetir hasta que se lea bien de frente, de lado y golpeando.
- [ ] **Step 3:** Escribir los YAML con tres frases y botín por jugador: 3-6 diamantes, 8-16 hielo azul, 15 % de libro
  Paso Helado II, 350-500 de experiencia.
- [ ] **Step 4:** `./gradlew :mobs:test --offline -q`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(mobs): Titán glaciar, el primero que lanza un hechizo`.
- [ ] **Step 6: PARADA.** Preguntar a Sack si compila los jars de prueba (Mobs y Magic). Con su sí: banco 26.1.2, bot
  quieto (alcanzado por la lanza y congelado) y bot que se aparta (no); aldeano dentro y segundo jugador fuera, ilesos; con
  Magic 1.1.13 y sin Magic, la pelea sigue y sale un solo aviso. Después, en el cliente: modelo, animaciones y lanza.

### Tasks 8-11: los otros cuatro jefes

Uno por tarea, con los pasos 1 a 5 de la tarea 7: ampliar la prueba, verla fallar, modelo con vistas previas, YAML, pruebas
en verde y commit. Todos con base `HUSK`. Altar, ofrenda, bioma, hora, arena y espera salen del diseño.

**Task 8: Reina arácnida** (`arachnid_queen`). Vida 750, daño 6, armadura 6, velocidad 30, escala 1.5, `every: 3.8s`.

| id | Forma | Medidas | range | cooldown | peso | warn | Golpe |
|---|---|---|---|---|---|---|---|
| `bite` | CONE | 4.5, 70° | 0-5 | 5s | 11 | 0.9s | 12 + POISON 60 t |
| `web` | MARKS | 2.2, max 8, scatter 2 | 0-22 | 9s | 10 | 1.3s | 8 + SLOWNESS 40 t nivel 5; `when: {unreachable: 4, far: 1.5}` |
| `pounce` | LINE | 14 × 3 | 4-14 | 8s | 10 | 1.1s | `start`: LEAP al objetivo, 22 t; 14 + PUSH 1.2 |
| `lay` | CIRCLE | 4 | 0-20 | 18s | 7 | 1.2s | `end`: SUMMON 3 CAVE_SPIDER, `minions: true`, 20 s |

Fase al 50 %: `every: 2.6s`, `lay: 11`, `combo: 0.4`, `web` encadena con `pounce`. Modelo: abdomen, tórax, corona de púas y
ocho patas en dos grupos alternos. Botín: 3-5 esmeraldas, 4-8 telarañas, libro Perdición de los artrópodos IV al 25 %, 200-300
de experiencia. El tope de seis crías sale de los
tiempos (3 cada 18 s, viven 20 s); prueba extra en `BundledContentTest`: en todo jefe, cantidad × ⌈segundos / espera⌉ ≤ 6.

**Task 9: Caballero espectral** (`spectral_knight`). Vida 850, daño 9, armadura 10, velocidad 30, escala 1.3, `every: 3s`.

| id | Forma | Medidas | range | cooldown | peso | warn | Golpe |
|---|---|---|---|---|---|---|---|
| `lunge` | LINE | 9 × 1.8 | 3-10 | 5s | 12 | 0.8s | 22 |
| `whirl` | CIRCLE | 4 | 0-4 | 6s | 10 | 1.0s | 18 + PUSH 0.8; `when: {crowd: 2, behind: 2}` |
| `vanish` | CIRCLE, `at: TARGET` | 3 | 0-18 | 10s | 9 | 1.0s | `start`: BLINK_NEAR; 20; `when: {far: 2, healing: 2.5, unreachable: 2}` |
| `spectral_wave` | LINE | 18 × 4 | 4-18 | 9s | 10 | 1.1s | `end`: `CAST_SPELL` `spectral_wave`, `from: SELF` |
| `sword_rain` | MARKS | 2, max 8, scatter 4 | 0-22 | 10s | 8 | 1.4s | 16; `when: {unreachable: 4}` |

Fase al 40 %: `every: 2s`, `combo: 0.6`, velocidad ×1.15, `lunge` encadena con `whirl` y `vanish` con `lunge`. Modelo: armadura
hueca con llama azul dentro, capa rota y espada larga. Botín: 3-6 diamantes, 1 tótem al 15 %, libro Filo IV al 25 %, 350-500 de
experiencia.

**Task 10: Coloso de piedra** (`stone_colossus`). Vida 1100, daño 13, armadura 18, velocidad 20, escala 1.9, `every: 4s`.

| id | Forma | Medidas | range | cooldown | peso | warn | Golpe |
|---|---|---|---|---|---|---|---|
| `slam` | CIRCLE | 6 | 0-7 | 7s | 12 | 1.8s | 30 |
| `quake` | RING | 10, hueco 3 | 0-10 | 9s | 10 | 1.6s | 26 + PUSH 1.2; `when: {crowd: 2}` |
| `boulders` | MARKS | 2.6, max 8, scatter 4 | 0-24 | 9s | 10 | 1.7s | 24; `when: {unreachable: 4, far: 2}` |
| `sweep` | CONE | 7, 110° | 0-7 | 7s | 10 | 1.4s | 24 + PUSH 1.8 |

Fase al 50 %: `stat-multipliers: {armor: 0.4, speed: 1.4}`, `every: 2.8s`, `combo: 0.35`, `quake` encadena con `slam`. Modelo:
bloques de piedra apilados con musgo, brazos hasta el suelo. Botín: 4-8 diamantes, 2-4 bloques de hierro, 1-2 restos de
netherita al 50 %, 450-600 de experiencia.

**Task 11: Devorador del vacío** (`void_devourer`). Vida 1300, daño 13, armadura 16, velocidad 26, escala 1.7, `every: 3.4s`.

| id | Forma | Medidas | range | cooldown | peso | warn | Golpe |
|---|---|---|---|---|---|---|---|
| `rift` | MARKS | 3, max 8 | 0-24 | 9s | 12 | 1.2s | `end`: `CAST_SPELL` `void_rift`, `from: AT` |
| `drag` | CIRCLE | 11 | 4-11 | 12s | 9 | 1.3s | 8 + PULL 1.4; encadena con `maw` |
| `maw` | CONE | 5, 90° | 0-5 | 6s | 12 | 1.1s | 28 |
| `ray` | LINE | 20 × 2.4 | 4-20 | 8s | 10 | 1.2s | 26 + DARKNESS 60 t |
| `swap` | CIRCLE, `at: TARGET` | 4 | 0-22 | 11s | 8 | 1.2s | `start`: BLINK_NEAR; 24; `when: {unreachable: 4, far: 2}` |

Fase al 50 %: `every: 2.6s`, `combo: 0.4`, `double_rift` (como `rift` con scatter 3, peso 0 → 14) en lugar de `rift`. Fase al 20 %:
`every: 2s`, `combo: 0.6`. Modelo: masa oscura con boca vertical, anillos que giran y ojos púrpura. Botín: 6-10 diamantes, 2-3
restos de netherita, 1 caparazón de shulker al 50 %, plantilla de mejora al 15 %, 700-900 de experiencia. Prueba extra en
`SafeTeleportTest`: junto al borde de una isla, `BLINK_NEAR` no elige un punto sin suelo.

### Task 12: El aviso de las criaturas camufladas

**Files:** Modify `mobs/.../overhaul/behavior/Hiding.java:579`; Test `HidingTest`

- [ ] **Step 1:** Prueba `aChunkUnloadingDoesNotRemoveItsCover`: al salir del mundo por descarga, los bloques no reciben
  `remove()` dentro del evento, sí en el tick siguiente si siguen siendo válidos, y no queda nada en `covers`.
  Expected: FAIL.
- [ ] **Step 2:** `onRemove` limpia los mapas y programa el borrado de los bloques para el tick siguiente. Son
  `persistent: false`: si el chunk ya se fue, desaparecen con él. Al apagar el plugin se borran en el acto, como hoy.
- [ ] **Step 3:** `./gradlew :mobs:test --offline -q --tests '*HidingTest'`. Expected: PASS.
- [ ] **Step 4:** Commit `fix(mobs): sin avisos al descargar criaturas camufladas`.

### Task 13: Documentación y versión

**Files:** Modify `docs/mobs/crear-criaturas.md`, `docs/mobs/catalogo.md`, `mobs/src/main/resources/mobs/bosses/_reference_full.yml`,
`README.md`, `mobs/build.gradle.kts` y `mobs/src/main/resources/plugin.yml` (1.9.0), `magic/build.gradle.kts` y
`magic/src/main/resources/plugin.yml` (1.1.14)

- [ ] **Step 1:** `CAST_SPELL` con sus tres claves, la tabla de qué hace cada componente en una criatura y un ejemplo para
  una criatura normal, no un jefe. Catálogo con los cinco jefes. README con el historial de los dos módulos.
- [ ] **Step 2:** Suite completa del repositorio. Expected: PASS; un fallo por tiempo se repite a solas y se anota.
- [ ] **Step 3:** Commit `docs(mobs): hechizos en criaturas y los cinco jefes; Mobs 1.9.0 y Magic 1.1.14`.

### Task 14: Bancos y cliente

Con el permiso de compilar de la tarea 7, o pidiéndolo de nuevo si hay cambios que Sack no conozca.

- [ ] **Step 1:** Bancos 26.1.2 y 26.3, un bot cada vez, por jefe: alcanzado quieto, ileso apartándose, cambio de fase,
  abandono, muerte, bot en una torre. Duración de la pelea con el equipo indicado: entre 2 y 4 minutos; ajustar el YAML.
- [ ] **Step 2:** Devorador al borde de una isla del End: 20 tirones y 20 apariciones, ninguna caída al vacío.
- [ ] **Step 3:** Que nada cambie: `fireball`, `meteor` y un arma mágica de Combat en manos de un jugador, con Magic 1.1.13 y
  1.1.14, mismo daño; los tres jefes de la 1.8.0, mismos ataques.
- [ ] **Step 4:** `/magicadmin reload` sin `ice_spear` a media pelea y `/mobadmin encounter stop` con una lanza en el aire:
  sin errores en el registro.
- [ ] **Step 5:** Tres peleas a la vez: coste por tick frente a la 1.8.0.
- [ ] **Step 6:** Cliente 26.3: los cinco modelos y los tres hechizos, con fotos. Al acabar, salir y dejarlo en el menú.
- [ ] **Step 7:** Anotar los resultados en `E:\Dev\scratchpad\mobs-overhaul-qa\QA.md` y en la memoria.
