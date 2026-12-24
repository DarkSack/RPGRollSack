# Mobs 1.10.0 (vuelo, partes y seis jefes) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Jefes que vuelan y jefes hechos de varias partes, y los seis que faltan del catálogo, todo desde YAML.

**Architecture:** Dos paquetes nuevos, `flight` y `parts`, cada uno con su decisión en clases puras y un servicio que la aplica
al servidor. Los ataques siguen en `AttackRunner`. Un jefe sin las claves nuevas pasa por el mismo código que hoy.

**Tech Stack:** Java 25, Paper 26.1.x, JUnit 5, Mockito, FreeMinecraftModels 2.12+, Python para los modelos.

**Spec:** `docs/superpowers/specs/2026-12-23-mobs-1100-vuelo-partes-design.md`

## Global Constraints

- Ejecución nativa, sin subagentes. Rama `mobs-1100`; commits locales, sin push hasta que Sack diga.
- Todo lo que hace un jefe se escribe en YAML. Los textos, en `lang/es.yml`, `en.yml` y `pt_BR.yml`.
- Los ocho jefes actuales, sus archivos y `MobAITask` no cambian de comportamiento.
- No cambia ninguna firma pública que usen Dungeons, Disasters o Traders: los constructores actuales se quedan.
- Aviso mínimo: 0,6 s; en `SAFE`, 2 s. Partes: 12 como mucho por jefe. Vuelo: 5 bloques libres o no despega.
- `air` por defecto 10 s, `ground` 14 s, `knock-down` 6 %, `stunned` 4 s; coraza: 80 % menos de daño.
- Partes: cada 2 ticks y solo con un jugador a menos de 48 bloques. Sin buscar rutas.
- Un solo cliente de Minecraft y un solo bot a la vez. Producción no se toca.
- Suite de una tarea: `./gradlew :mobs:test --console=plain`.

## Review Focus

- El jefe muere, o acaba la pelea, **en el aire o bajo tierra**: no queda gravedad quitada, parte suelta ni jugador atrapado.
- El servidor se cae con partes en el mundo: al cargar el chunk, la parte huérfana se borra.
- El jugador atrapado se desconecta, muere o cambia de modo: queda libre y el jefe sigue.
- Techo bajo en mitad del vuelo o en una sala de Dungeons: pelea en el suelo, no se queda pegado al techo.
- Dos jugadores golpean la misma parte en el mismo tick: cuentan los dos golpes.

---

### Task 1: Prueba de viabilidad (desechable)

**Files:** fuera del repo, `E:\Dev\scratchpad\mobs-overhaul-qa\vuelo-spike\` (plugin suelto de una clase).

- [ ] `/spike velocity` y `/spike teleport`: un husk con modelo ya existente que gira a 7 bloques de alto y radio 10, y seis
  husk sin IA con modelo que siguen su rastro cada 1,6 bloques. Así se comparan las dos formas de moverlos.
- [ ] Verlo con el cliente en los bancos 26.1.2 y 26.3: giro, subida, bajada y pegarle a un segmento con espada y con arco.
  Expected: sin saltos a simple vista a 20 TPS, y cada golpe a un segmento lanza su `EntityDamageByEntityEvent`.
- [ ] Anotar en el ledger qué forma se usa. **Si ninguna se ve bien, parar y contárselo a Sack.** Quitar el plugin del banco.

### Task 2: Vuelo, la decisión

**Files:** Create `mobs/.../flight/{FlightDefinition,FlightParser,Flight}.java`; Modify `core/{MobDefinition,MobParser,MobDefinitionWriter}.java`,
`gui/editor/MobEditorSession.java`; Test `flight/{FlightParserTest,FlightTest}.java`.

**Interfaces — Produces:**
- `record FlightDefinition(double height, double speed, long airMillis, long groundMillis, double knockDownPercent, long stunnedMillis)`
- `MobDefinition.flight()`: `null` si no vuela.
- `Flight(FlightDefinition)`, `enum Stage {GROUND, RISING, AIR, LANDING, STUNNED}`, `Stage next(long now, double clearAbove, double altitude, boolean attacking)`,
  `void hurt(double percent)`, `void land()`, `Stage stage()`.

- [ ] Pruebas, RED:
  - `withoutFlightItIsNull`; `readsDefaults` (7, 0.5, 10 000, 14 000, 6, 4000); `theWriterKeepsIt` (parse → escribir → parse igual).
  - `staysOnTheGroundAtFirst`: a los 13 999 ms, `GROUND`; a los 14 000 con 8 libres, `RISING`.
  - `comesDownAfterItsTime`: 10 000 ms en `AIR` → `LANDING`; con `attacking` espera a que acabe, 3 s como mucho.
  - `doesNotTakeOffUnderALowCeiling`: 4,9 libres → sigue en `GROUND`. `aCeilingBringsItDown`: en `AIR` con 2 libres → `LANDING`.
  - `enoughDamageKnocksItDown`: 3 % + 3 % en el aire → `STUNNED` 4 s y luego `GROUND`; ese daño en el suelo no cuenta.
- [ ] Implementar, GREEN, commit `feat(mobs): decide cuándo vuela un jefe`.

### Task 3: Vuelo, en el servidor

**Files:** Create `flight/FlightService.java`; Modify `engine/ActiveMobState.java`, `ai/AiService.java`, `encounter/EncounterService.java`,
`MobsPlugin.java`; Test `flight/FlightServiceTest.java`, `encounter/ArenaTest.java`.

**Interfaces — Consumes:** `Flight`, `MobEngine.arenaPlayers`. **Produces:** `ActiveMobState.airborne()/airborne(boolean)`,
`FlightService implements Runnable, Listener` (cada 2 ticks), `void dive(LivingEntity, Location)`, `void release(LivingEntity)`.

- [ ] Pruebas, RED: gira a `height` del suelo y dentro del radio de la arena; un bloque delante lo desvía, no lo atraviesa;
  `release` devuelve la gravedad y borra la velocidad; al morir o salir del mundo se llama a `release`; sin daño por caída.
- [ ] `EncounterService.chase` no cuenta como inalcanzable a quien está `airborne` (`aFlyingBossDoesNotBlink`), y si está fuera
  de la arena se devuelve al centro sin perder el vuelo. `AiService` no le da órdenes de moverse mientras vuela.
- [ ] Implementar con la forma elegida en la tarea 1, GREEN, commit `feat(mobs): los jefes vuelan`.

### Task 4: Ataques según dónde esté, y refugios

**Files:** Modify `attack/{AttackDefinition,AttackParser,AttackArea,AttackRunner}.java`, `MobsPlugin.java`; Test los de `attack/`.

**Interfaces — Produces:** `AttackDefinition.stage()` (`enum Where {GROUND, AIR, ANY}`, clave `while`, por defecto `GROUND`),
`Shape.SAFE`, constructor de `AttackRunner` con `UnaryOperator<Location> floor` (los actuales usan identidad).

- [ ] Pruebas, RED:
  - `onlyAirAttacksWhileFlying` y al revés; `anyComesFromBoth`; `oldAttacksAreGround`.
  - `fromTheAirItMarksTheGround`: jefe a y = 77, suelo a 70, círculo `SELF`: alcanza a quien está debajo a y = 70.
  - `safeHurtsWhoIsOutside`: dentro de un círculo, 0 golpes; fuera, 1. `safeOffersOnePerPlayer`: un refugio por jugador, entre 4 y
    7 bloques de él, más `scatter` sueltos. `safeWarnsTwoSeconds`: `warn: 1s` → 40 ticks.
  - `noFloorNoRefuge`: si un jugador no tiene dónde poner su refugio, el ataque no sale.
- [ ] Implementar, GREEN, commit `feat(mobs): ataques del aire y zonas seguras`.

### Task 5: Partes, la lógica

**Files:** Create `parts/{PartDefinition,PartsParser,Trail,Hits,Coat}.java`; Modify `core/*` como en la tarea 2; Test `parts/*Test.java`.

**Interfaces — Produces:**
- `record PartDefinition(String id, String model, int count, Follow follow, double spacing, List<Vector> at, double damage, double health, boolean armor, long respawnMillis, double scale)`, `enum Follow {CHAIN, FIXED}`
- `MobDefinition.parts()`: `List<PartDefinition>`, vacía si no tiene.
- `Trail.add(Vector)`, `Optional<Vector> Trail.behind(double blocks)`; `Hits.first(UUID attacker, UUID projectile, int tick): boolean`;
  `Coat.hurt(int part, double damage, long now): boolean` (true si se rompe), `Coat.factor(long now): double`.

- [ ] Pruebas, RED:
  - `followsWhereTheHeadWent` (rastro en L: el segmento pasa por la esquina); `aTeleportCutsTheTrail` (salto de más de 6 bloques:
    las partes aparecen juntas detrás, no cruzan el mapa).
  - `oneSweepOneHit`: mismo atacante y tick, solo el primero; `twoPlayersBothCount`; `eachArrowCounts`.
  - `coatProtectsWhileOneStands`: factor 0,2 con una entera, 1 con todas rotas; vuelven enteras a los 40 s.
  - Más de 12 partes: `PartsParser` recorta a 12.
- [ ] Implementar, GREEN, commit `feat(mobs): partes de un jefe, la lógica`.

### Task 6: Partes, en el servidor

**Files:** Create `parts/PartsService.java`; Modify `engine/MobEngine.java`, `integration/ModelsIntegration.java`, `MobsPlugin.java`; Test
`parts/PartsServiceTest.java`.

**Interfaces — Produces:** `PartsService.attach(LivingEntity boss, MobDefinition)`, `detach(LivingEntity boss)`, `static boolean isPart(Entity)`,
`hide(LivingEntity boss, boolean)`; `ModelsIntegration.swap(LivingEntity, String model, Component name): boolean`.

- [ ] Pruebas, RED:
  - Golpe a una parte: evento cancelado en `LOWEST` y el jefe recibe `daño × damage` con el mismo causante; con flecha, conserva la flecha.
  - Un golpe del propio jefe, o de lava y caída, a una parte: se cancela y no pasa nada.
  - `detach` al morir, al `forget`, al descargar y al apagar; `anOrphanIsRemovedWhenItsChunkLoads`.
  - Las partes no sueltan nada, no cuentan en `MobEngine.getActiveMobs()`, ni reciben variante o rareza, ni son objetivo de criaturas.
- [ ] Implementar, GREEN, commit `feat(mobs): jefes por partes`.

### Task 7: `BURROW`, `GRAB`, `DIVE` y modelo por fase

**Files:** Create `overhaul/action/{BurrowAction,GrabAction}.java`; Modify `core/{MobPhase,MobParser,MobDefinitionWriter}.java`, `engine/MobEngine.java`,
`MobsPlugin.java`; Test `overhaul/action/{BurrowActionTest,GrabActionTest}.java`, `engine/PhaseModelTest.java`.

**Interfaces — Produces:** acciones `BURROW {duration}`, `GRAB {duration, damage, release-percent}`, `DIVE {}`; `MobPhase.model()`.

- [ ] Pruebas, RED:
  - `BURROW`: invulnerable y oculto con sus partes, sale en la marca, 5 s como mucho; sin hueco en la marca, sale donde estaba.
  - `GRAB`: reparte su daño; suelta al acabar, si el jefe pierde `release-percent`, y si el jugador muere, se va o cambia de modo;
    dos a la vez, no. Agacharse no lo suelta.
  - `DIVE`: baja a la marca y pasa a `GROUND`. En el suelo no hace nada.
  - Fase con `model`: cambia una vez al entrar; si el modelo no existe, conserva el que tenía. `withAttacksOf` lo conserva.
- [ ] Implementar, GREEN, commit `feat(mobs): hundirse, atrapar y picar`.

### Task 8: Dificultad

**Files:** Modify `encounter/EncounterService.java`, `engine/ActiveMobState.java`, `MobsPlugin.java`; `dungeons/.../engine/DungeonEngine.java`,
`listener/DungeonCombatListener.java`; Test `encounter/EncounterDamageTest.java`, `dungeons/.../engine/DungeonHealthTest.java`.

**Interfaces — Produces:** `ActiveMobState.damageFactor(double)`, que multiplica `statMultiplier("damage")` y sobrevive a los cambios de fase.

- [ ] Pruebas, RED: altar con factor 1,5 → un ataque de 20 hace lo que diga `DifficultySettings.damage(1.5)`; con la dificultad apagada, 20.
  Dungeons: 1000 de vida ×2 con tope 1024 → el daño recibido se divide entre 2000/1024; ×1, sin tocar; `/kill` lo mata.
- [ ] Implementar, GREEN en `:mobs:test` y `:dungeons:test`, commit `fix(mobs,dungeons): la dificultad cuenta entera en los jefes`.

### Task 9: Piloto, Serpiente abisal

**Files:** Create `tools/mobs/jefes_1100.py`, `resources/mobs/bosses/abyssal_serpent.yml`, `encounters/abyssal_serpent.yml`,
`models/rpgroll_abyssal_serpent{,_body,_tail}.bbmodel`; Modify `overhaul/command/BossValidator.java`, `BundledContentTest.java`.

- [ ] `BossValidator`: avisa de vuelo sin ataques `AIR` o `ANY`, parte sin modelo, más de 12 partes y `BURROW` de más de 5 s. Una prueba por aviso.
- [ ] Modelo y animaciones con la skill `minecraft-models`; revisar las láminas antes de seguir.
- [ ] YAML con las cifras de la spec: vida 950, golpe 9, radio 20, altar `DARK_PRISMARINE` y `SEA_LANTERN`, `HEART_OF_THE_SEA`,
  `STONY_SHORE`, espera 45 min; perfil de IA `stalker`.
- [ ] `BundledContentTest`: nueve jefes de altar, validador limpio, animaciones que acaban con su aviso, uno que llegue a quien esté subido.
- [ ] GREEN, commit. Jar de desarrollo, banco 26.1.2 y cliente: pelea entera, golpes a cada segmento, barrido y hundirse.

### Task 10: Piloto, Dragón elemental

**Files:** Create `mobs/bosses/elemental_dragon.yml`, `encounters/elemental_dragon.yml`, `models/rpgroll_elemental_dragon{,_ice,_storm,_tail}.bbmodel`.

- [ ] Igual que la tarea 9: vida 1400, golpe 13, radio 24, `MAGMA_BLOCK` y `RED_TERRACOTTA`, 4 `DRAGON_BREATH`, `BADLANDS`, `ERODED_BADLANDS` y
  `WOODED_BADLANDS`, 60 min; fases al 66 y 33 %; perfil `warlord`.
- [ ] Banco: **un bot solo con espada lo vence**; derribo con arco; muerte en el aire; bajo techo pelea en el suelo.
- [ ] Enviar a Sack fotos de los dos pilotos y seguir.

### Task 11: Los otros cuatro

**Files:** por jefe, un archivo en `mobs/bosses/`, otro en `encounters/` y su modelo; Modify `encounter/AltarListener.java`; Test `encounter/EncounterStartTest.java`.

- [ ] Mímico (`ancient_mimic`), perfil `predator`. `AltarListener`: sin ofrenda, el bloque que guarda cosas se abre y el aviso sale igual
  (`aChestAltarStillOpens`); con ofrenda, no se abre. Un commit.
- [ ] Guardián celestial (`celestial_guardian`), perfil `duelist`: vuelo y `SAFE`. Un commit.
- [ ] Gólem cristalino (`crystal_golem`), perfil `juggernaut`: coraza. Buscar cien puntos de `DRIPSTONE_CAVES` en el banco y contar cuántos
  admiten el altar; con menos de 5, pasar a `LUSH_CAVES` y `DRIPSTONE_CAVES`, y si tampoco, decírselo a Sack. Un commit.
- [ ] Bestia corrupta (`corrupted_beast`), perfil `berserk`: tres fases. Un commit.
- [ ] `/altares` con catorce jefes: caben en una página de dieciséis.

### Task 12: Banco, docs y cierre

- [ ] Unir a la rama lo último de `mobs-ia-2` y de `github/main`; suites de mobs, dungeons, magic, disasters, seasons y traders en verde.
- [ ] Bancos 26.1.2 y 26.3: cada jefe contra un bot quieto y uno que se aparta; ganar solo con espada; duración entre 2 y 4 minutos;
  parar, descargar y reiniciar a media pelea y contar partes sueltas (0); tres peleas a la vez, coste por tick; los ocho anteriores.
- [ ] Una sala de Dungeons con el Dragón y con la Serpiente.
- [ ] `docs/mobs/crear-criaturas.md` y `catalogo.md`; versión 1.10.0 en `mobs/build.gradle.kts` y `plugin.yml`; versión de Dungeons.
- [ ] Revisión propia de la rama entera con las cinco líneas de Review Focus. Resultados en `mobs-overhaul-qa\QA.md`, ledger y memoria.
- [ ] Parar: unir a main, GitHub, tienda y despliegue, cuando la IA nueva ya esté en main.
