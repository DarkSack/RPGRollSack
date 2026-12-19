# Mobs 1.5.0: fauna — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (ejecución nativa, sin subagentes, por
> decisión de Sack). Los pasos usan casillas (`- [ ]`).

**Goal:** 21 variantes de animales vanilla con modelo propio, sin romper granjas ni quitar sitio a los hostiles.

**Architecture:** la fauna usa la capa de variantes que ya existe. Qué es fauna se decide por el tipo de entidad. Los
interruptores de `config.yml` recortan la definición al cargarla, así el resto del motor no sabe nada de ellos. Un oyente
nuevo rehace los clics que FreeMinecraftModels se queda.

**Tech Stack:** Java 25, Paper 26.1.x, JUnit 5 + Mockito, FreeMinecraftModels 2.12.3/2.14.0, generador Python de
`tools/mobs`.

**Spec:** `docs/superpowers/specs/2026-12-19-mobs-fase5-fauna-design.md` (entrega 1.5.0). La 1.6.0 (originales) lleva
su propio plan después.

## Global Constraints

- Java solo contiene mecanismos; qué, cuándo, cuánto y qué está prohibido, en YAML.
- Una clave que falte vale lo que hace la 1.4.0, salvo las de fauna. Las 67 variantes actuales se comportan igual.
- Al actualizar, `overhaul.fauna.replace` se escribe `false`; en una instalación nueva, `true`.
- `stats`, `skills` y `food` de la fauna, apagados por defecto.
- `:common` no se cambia. Ninguna firma pública de `MobsOverhaul` ni `TraitReactions` cambia.
- `./gradlew :mobs:test` sí; `build`/`shadowJar` solo tras el OK de Sack. Commits locales; sin push.
- Nada copiado de Mojang en texturas ni modelos. Textos en es, en y pt_BR.
- Paquete base: `com.sack.rpgroll.mobs.overhaul` (abajo, `…`). Comando de pruebas: `./gradlew :mobs:test --offline -q`.

## Decisiones mías al planear

1. **Qué es fauna:** todo tipo cuya clase de Bukkit no es `Enemy`. La spec decía la categoría de aparición; da lo mismo y se
   sabe sin tener la entidad delante.
2. **Un cerdo con variante al que se le pone silla vuelve a ser vanilla.** Montado no puede llevar modelo.
3. **La cría hereda aunque el tope esté lleno.** El tope frena apariciones, no la granja de un jugador. Con 30 vacas
   juntas solo se ven 8 modelos (`max-modeled-near-player`); el resto, vanilla.
4. **Quien tenga hoy variantes propias de animales** dejará de verlas salir al actualizar, hasta poner
   `fauna.replace: true`; y sus `stats` y habilidades, hasta encender las suyas. Va en las notas de la versión.
5. **Tortugas y ranas no heredan.** Sus crías salen de un huevo o de un renacuajo, que no guarda a los padres: nacen vanilla.

## Review Focus

1. Otro plugin cancela el clic (terreno ajeno): ni leche, ni lana, ni correa (Tarea 6).
2. Cubo o cizallas en la última ranura, con el inventario lleno: el cubo de leche cae al suelo, no se pierde (Tarea 6).
3. Un animal de Ranching recién marcado que ya llevaba variante: la pierde sin perder su modelo de raza (Tarea 4).
4. `/mobadmin reload` con `fauna.replace` apagado: los que ya tienen variante la conservan; no salen nuevos (Tarea 1).
5. Manada en el borde de dos zonas o con coordenadas negativas: mismo resultado en las dos mitades de una zona (Tarea 3).

---

### Task 1: Qué es fauna y sus interruptores

**Files:** Create `…/variant/FaunaSettings.java`. Modify `…/variant/{VariantDefinition,VariantManager}.java`,
`…/spawn/SpawnRuleEngine.java`, `…/command/OverhaulCommand.java`, `MobsPlugin.java`, `resources/config.yml`. Test: create
`FaunaSettingsTest`; modify `ExtraSpawnTimingTest` (constructor).

**Produces:**
- `boolean VariantDefinition.fauna()`; `static boolean VariantDefinition.fauna(String entityType)` (tipo desconocido: `false`).
- `record FaunaSettings(boolean replace, boolean stats, boolean skills, boolean food)`, `static FaunaSettings
  from(ConfigurationSection)`, `static final OFF`, `VariantDefinition apply(VariantDefinition)`. `apply` devuelve la misma
  instancia si no es fauna. Sin `stats`: `stats` y `multipliers` vacíos. Sin `skills`: `abilities`, `skills`, `traits` y
  `rules.hide` fuera; `forbid` se queda.
- `VariantManager.fauna(FaunaSettings)`: recalcula `get`, `getAll` y `forType` con `apply`. `Collection<VariantDefinition>
  written()`: las definiciones tal como están en el archivo.
- `SpawnRuleEngine`: el último parámetro pasa de `BooleanSupplier` a `Predicate<String> replaces` (tipo de entidad).

- [ ] Pruebas: `faunaIsWhatIsNotAnEnemy` (COW, SQUID, BAT, POLAR_BEAR, IRON_GOLEM sí; ZOMBIE, HOGLIN, PIGLIN, SLIME, GHAST,
  SHULKER, PHANTOM, WARDEN y `NADA` no); `mechanicsAreOffByDefault`; `eachSwitchKeepsOnlyItsPart`;
  `hostilesAreNotTouched` (`assertSame`); `forbidSurvives`; `replaceOffStopsNewOnesOnly` (con `replaces` en falso para COW,
  una vaca nueva queda vanilla, un creeper no, y `get` sigue dando la variante a la que ya la tenía); en `BundledContentTest`,
  `noHostileOfTheJarCountsAsFauna` sobre las 67.
- [ ] Correr → FAIL. Implementar.
- [ ] `MobsPlugin`: `reloadOverhaulSettings` lee `overhaul.fauna`, llama a `variants.fauna(...)` y
  `replaces = type -> fauna(type) ? replaceVanilla && settings.replace() : replaceVanilla`. La clave ausente se escribe
  con `OverhaulConfig.firstInstall(configExisted, null)`, junto a `replace-vanilla`. El validador usa `written()`.
- [ ] `config.yml`: bloque `overhaul.fauna` comentado, con los valores de la spec. Corregir «por ahora, 15 creepers».
- [ ] Correr → PASS. Commit.

### Task 2: Topes aparte

**Files:** Modify `…/spawn/{PerformanceSettings,SpawnCaps,SpawnRuleEngine}.java`, `…/variant/VariantRuntime.java`,
`resources/performance.yml`. Test: `PerformanceSettingsTest`, `SpawnCapsTest`, `ModelCapTest`.

**Produces:**
- `record PerformanceSettings.Limits(int perChunk, int perPlayer, int perFamilyPerWorld, int perWorld, int
  maxModeledNearPlayer)`; componente nuevo `Limits fauna` (defecto 8, 24, 120, 400, 8); `Limits limits(boolean fauna)`.
  Los constructores de 7 y 12 argumentos se quedan, con ese defecto.
- `SpawnCaps.allows(boolean fauna, long, String, String, UUID)` y `add(UUID, boolean fauna, …)`; las firmas viejas
  equivalen a `fauna = false`. Contadores por grupo.
- `VariantRuntime.roomForModel` cuenta solo los modelos del mismo grupo.

YAML: sección `fauna:` con `per-chunk`, `per-player`, `per-family-per-world`, `per-world`, `max-modeled-near-player`.

- [ ] Pruebas: `faunaHasItsOwnLimits` (sin archivo y escritos); `aFullHerdLeavesRoomForHostiles` (8 vacas en un chunk: la
  novena no, un creeper sí); `removeFreesTheRightGroup`; `moveChunkKeepsTheGroup`; en `ModelCapTest`,
  `animalModelsDoNotUseTheHostileOnes`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 3: Manadas enteras

**Files:** Create `…/spawn/HerdRoll.java`. Modify `…/variant/{VariantSpawn,VariantParser}.java`,
`…/spawn/{VariantPicker,SpawnRuleEngine}.java`. Test: create `HerdRollTest`; modify `VariantParserTest`.

**Produces:**
- `VariantSpawn` gana `boolean herd` (`spawn.roll: herd | each`; sin la clave, `herd` si es fauna). Otro valor: aviso y
  el defecto. El constructor de 4 argumentos se queda, con `herd = false`.
- `static double HerdRoll.value(long worldSeed, int chunkX, int chunkZ, String salt)` en [0, 1): zona `chunk >> 1`, semilla
  mezclada y `SplittableRandom`.
- `VariantPicker.pick(List<VariantDefinition>, ToDoubleFunction<VariantDefinition> chance, DoubleSupplier tie)`. El motor
  pasa, para las de `herd`, `HerdRoll` con el id como sal; el desempate, con el tipo de entidad si todas son de manada.

- [ ] Pruebas: `sameZoneSameResult`; `negativeChunksShareTheirZone` (−2 y −1 juntos, −1 y 0 no); `theProportionHolds`
  (10 000 zonas, 0,2 ± 0,02); `variantsRollApart`; `wholeHerdGetsTheSame` (12 vacas en la zona, dos variantes al 0,5:
  un solo resultado); `rollDefaultsToHerdForAnimals`; `unknownRollWarns`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 4: Ranching manda

**Files:** Modify `…/variant/{VanillaEntityCatalog,VariantEligibility,VariantRuntime}.java`,
`…/spawn/SpawnRuleEngine.java`, `…/behavior/VariantTicker.java`, `MobsPlugin.java`, `resources/vanilla-entities.yml`.
Test: `VanillaEntityCatalogTest`, `VariantEligibilityTest`; create `RanchedAnimalTest`.

**Produces:**
- `VanillaEntityCatalog.protectRanching()`: clave `protect-ranching`, `true` si falta; no es un tipo de entidad.
- `static boolean VariantEligibility.ranched(Entity)`: PDC `rpgrollranching:tracked`.
- `VariantRuntime.releaseRanched(LivingEntity)`: si está marcado y la protección está puesta, `strip`, lo saca de los
  topes y devuelve `true`. La llaman `track` y el principio de `VariantTicker.tick`.

- [ ] Pruebas: `protectRanchingIsTheDefault`, `canBeTurnedOff`, `isNotAnEntityType`; `aRanchedAnimalGetsNoVariant`;
  `losesItWhenMarkedLater` (`verify(applier).strip`); `keepsItWithTheProtectionOff`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 5: Crías y oveja esquilada

**Files:** Create `…/behavior/Offspring.java`. Modify `…/variant/{VariantRules,VariantParser}.java`,
`integration/ModelsIntegration.java`, `…/behavior/VariantAnimator.java`, `MobsPlugin.java`. Test: create `OffspringTest`;
modify `VariantAnimatorTest`, `VariantParserTest`; la prueba de `sizeFactor` donde ya esté.

**Produces:**
- `VariantRules` gana `boolean inherit` (clave `inherit`, defecto `true`) y `Set<Material> food` (clave `food`; un nombre
  que no existe es aviso). `NONE` y el constructor de 5 argumentos se quedan.
- `Offspring implements Listener`: `EntityBreedEvent` en `HIGHEST`, `ignoreCancelled`. Elige un padre al azar y, si tiene
  variante con `inherit` y es del tipo de la cría, la aplica. Un padre sin variante da cría vanilla.
- `ModelsIntegration.sizeFactor`: además de los slimes, `0.5` para un `Ageable` que no es adulto.
- `VariantAnimator`: una `Sheep` esquilada pide la animación `sheared` en bucle.

- [ ] Pruebas: `theChildTakesAParentsVariant`, `aVanillaParentGivesAVanillaChild`, `inheritFalseStops`,
  `anotherSpeciesIsIgnored`; `babiesAreHalfSize`, `adultsAreNot`; `aShearedSheepLosesItsWool`, `itComesBack`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 6: Los clics que se queda el modelo

**Files:** Create `…/behavior/ModelClicks.java`. Modify `MobsPlugin.java`. Test: create `ModelClicksTest`.

**Produces:** `ModelClicks implements Listener`, sobre `PlayerInteractEntityEvent` en `HIGHEST`, `ignoreCancelled`, mano
principal. Solo criaturas con variante, sin marca de Ranching. El evento de FMM
(`com.magmaguy.freeminecraftmodels.api.ModeledEntityInteractEvent`) se reconoce por nombre de clase. Si hace algo,
cancela el evento de FMM. En creativo no gasta.

Con clic de FMM, la primera fila que encaje:

| Mano | Animal | Evento que puede impedirlo | Qué hace |
|---|---|---|---|
| nada o cualquier cosa, atado por el jugador | cualquiera | `PlayerUnleashEntityEvent` | suelta la correa y la devuelve |
| `LEAD` | que se deje atar | `PlayerLeashEntityEvent` | `setLeashHolder`, gasta una |
| `NAME_TAG` con nombre | cualquiera | `PlayerNameEntityEvent` | nombre y persistente, gasta una |
| `SHEARS` | `Shearable` lista | `PlayerShearEntityEvent` | `shear()`, 1 de desgaste |
| `BUCKET` | vaca, champivaca o cabra adulta | `PlayerBucketFillEvent` | cubo de leche |
| `BOWL` | champivaca adulta | — | estofado de champiñones |
| tinte | oveja sin esquilar de otro color | `SheepDyeWoolEvent` | color, gasta uno |
| `SADDLE` | cerdo adulto | — | quita la variante y pone la silla |
| `BRUSH` | armadillo adulto | — | una escama, 16 de desgaste |
| bacalao o salmón crudo | delfín | — | `setHasFish(true)`, gasta uno |
| su comida, adulto que puede criar | `Animals` | `EntityEnterLoveModeEvent` | 600 ticks de celo y quién lo causó, gasta una |
| su comida, cría | `Animals` | — | crece un 10 % de lo que le falta, gasta una |

«Su comida» es `rules.food()` si no está vacía; si no, `isBreedItem`. Con `food` propia y un clic normal (sin modelo), el
mismo oyente da de comer con ella y cancela la comida vanilla. `food` llega vacía si `fauna.food` está apagado
(`FaunaSettings.apply`, aquí se completa).

- [ ] Pruebas, una por fila, y además: `aCancelledClickDoesNothing`; `aPluginCanStopTheMilk`; `fullInventoryDropsTheMilk`;
  `creativeSpendsNothing`; `plainClicksAreLeftToTheGame`; `ranchedAnimalsAreLeftToRanching`; `offHandIsIgnored`;
  `ownFoodReplacesTheVanillaOne`; `foodIsOffByDefault`.
- [ ] Correr → FAIL. Implementar. → PASS. Commit.

### Task 7: Tres piloto

**Files:** Create `tools/mobs/fauna.py`, `resources/variants/{cow/highland_cow,sheep/mountain_ram,chicken/snow_grouse}.yml`,
`resources/variants/_plantilla_animal.yml`, sus `loot-tables/*_rewards.yml` y `models/rpgroll_*.bbmodel`. Modify `lang/` (3),
`docs/mobs/{catalogo,crear-criaturas}.md`, `mobs/build.gradle.kts` (1.5.0). Test: `BundledContentTest`.

- Las tres: `reasons: [NATURAL, CHUNK_GEN]`, `replacement_chance: 0.25`, `replace-vanilla-loot: false`, botín de una entrada
  con `fallback` vanilla y `chance: 25`. Sin `stats` ni `skills`.
- Biomas: `highland_cow` en `taiga`, `windswept_hills`, `windswept_forest`, `windswept_gravelly_hills`; `mountain_ram` en
  las tres ventosas y `meadow`; `snow_grouse` en `snowy_taiga`.
- Modelos con la skill `minecraft-models`; `idle`, `walk`, `attack` y `death`; la oveja, además `sheared` (la lana, a escala
  0,01). Caja igual a la del animal vanilla.

- [ ] Pruebas: familias `cow`, `sheep`, `chicken` en `everyFamilyIsComplete`; `sheepModelsCanBeSheared`;
  `faunaDoesNotPromiseMechanicsItDoesNotHave` (la del jar no trae `stats` ni `skills`); la plantilla, en `templatesWork`.
- [ ] Correr → FAIL. Modelos, YAML y textos. Mirar los PNG de vista previa. → PASS. Commit.
- [ ] Suite de quien usa Mobs: `:dungeons:test :disasters:test :ascension:test`. → PASS.

### Task 8: Banco y cliente con los tres piloto (para aquí: pide el OK de Sack)

- [ ] Pedir OK para el jar de desarrollo (`:mobs:assemble -Prpgroll.dev=true`) y para usar su cliente.
- [ ] Banco 26.1.2 y 26.3: terreno nuevo con manadas completas; la tabla de clics con bot; mano vacía y cría; criar, heredar
  y crecer; reinicio y descarga; animal de Ranching al lado; 30 vacas y hostiles alrededor, TPS y `/mobadmin perf`;
  WorldGuard y GriefPrevention impidiendo el clic.
- [ ] Cliente 26.3: los tres, adulto y cría, y la oveja esquilada. Apuntar en `QA.md`.
- [ ] Corregir lo que salga, con su prueba primero. Si el clic con la mano vacía no llega, la correa se suelta con `LEAD` en la mano.

### Task 9: Las otras 18

**Files:** los mismos tipos de archivo que la Tarea 7, para el resto de la tabla de la spec.

- Probabilidad 0,25; `glow_mooshroom`, `geode_bat` y `lantern_squid`, 0,2. `geode_bat` pide `nearby-blocks: [AMETHYST_BLOCK,
  BUDDING_AMETHYST, CALCITE]`.
- [ ] Pruebas: 21 de fauna en `everyFamilyIsComplete`; `everyLandAnimalHasItsBiome` (ninguna sin `biomes` salvo las de cueva).
- [ ] Correr → FAIL. Modelos, YAML y textos. → PASS. Commit.
- [ ] Guía `crear-criaturas.md`: sección «Animales». Catálogo: las 21.

### Task 10: Cierre (cada paso pide su OK)

- [ ] Banco y cliente con las 21. Cada especie tiene que salir sola en su bioma; el que no valga se cambia.
- [ ] Revisión de la rama entera y suite completa.
- [ ] Unir a `main` y push; jar de venta y tienda; docs; main con `fauna.replace: true`.
