# RPGRoll Cooking 0.2.0 (cultivos, suelo y semillas): plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Un jugador encuentra semillas en el campo, siembra los 14 cultivos de la primera tanda, cuida la tierra y cosecha con
un clic. Así cocina los 31 platos sin que un administrador le dé nada.

**Architecture:** Cada planta es un estado del hilo (`tripwire`) que el paquete dibuja como cultivo. Qué es y cuánto ha crecido
vive en el PDC de su chunk; el bloque solo es su aspecto y se repara solo. Las reglas (crecer, suelo, clima, cosecha) son Java
puro. No hay tareas por planta: un barrido recorre los chunks cargados con un tope de tiempo por tick.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.16, JUnit 5.11.4 y Mockito 5.15.2. Arte: Python con Pillow.

**Spec:** `docs/superpowers/specs/2026-12-21-cooking-design.md`, §5, §11 y §15. **Catálogo:** `2026-12-21-cooking-catalogo.md`, §1.
**Medidas previas:** `docs/cooking/cultivos-prueba.md`.

## Alcance

Entra: 14 cultivos con sus semillas y etapas dibujadas, suelo, clima, agua, compost, dos fertilizantes, harina de hueso, árboles
de limón, aceituna y canela, tres menús nuevos y el principal rehecho.

**No entra:** los otros 23 cultivos (0.5.0); la calidad de la cosecha (0.6.0, con el resto de calidades); macetas, enrejado
suelto, invernadero, cruces, estaciones del año y `CropAdapter` en la Lib (0.8.0). No es una versión para vender.

## Decisiones tomadas al planear [Claude]

1. **Sin ajustes en el servidor.** Leído en Paper 26.3: un hilo solo cambia solo por dos motivos. Si le pisan, se cancela con
   `EntityInsideBlockEvent`. Si cambia un bloque vecino, el plugin lo repone en el tick siguiente. Así las trampas de hilo del
   servidor siguen funcionando. Si la tarea 1 no lo confirma, se exigirá `disable-tripwire-updates: true` y se avisará al arrancar.
2. **Solo estados con `disarmed=true`.** El juego nunca los deja puestos en un hilo normal, así que el hilo de siempre conserva su
   dibujo. Son 64; los 32 de `attached=false` tienen una caja de medio bloque, más fácil de pulsar.
3. **58 estados para 14 cultivos:** 2 brotes compartidos, 11 plantas × 4 etapas, 3 partes altas de maíz, 3 árboles jóvenes y 6 de
   fruta (verde y madura). Quedan 6 libres: los 23 cultivos de la 0.5.0 necesitarán otro bloque.
4. **Reserva con `ItemDisplay`,** `crops.look: auto | states | displays`. `auto` usa displays si no hay paquete o si están Nexo,
   ItemsAdder u Oraxen, que también dibujan sobre el hilo. El bloque es entonces `STRUCTURE_VOID` y el tope baja a 64 por chunk.
5. **Los árboles son bloques de Minecraft.** Al hacerse adulto pone tronco y hojas vanilla, y la fruta cuelga debajo como planta
   que vuelve a crecer. Cortar el árbol o quitar la hoja suelta la fruta. La canela sale igual, en tiras que cuelgan.
6. **Tomate, frijol y pimienta llevan su enrejado dibujado** en la propia planta. No hay que fabricarlo.
7. **Un clic derecho hace todo:** madura, cosecha y resiembra con una de sus semillas; con compost, fertilizante o harina de hueso
   en la mano, los aplica; con la mano vacía sobre una sin madurar, abre su ficha. Romperla también cosecha, sin resembrar.
8. **El suelo no estropea nada.** Pobre crece más lento, nunca se seca ni muere.

## Reglas y cifras (punto de partida del balance)

- Las etapas van de 0 (brote) a 4 (madura). El cultivo `cinnamon` da el ítem `cinnamon_bark`; los demás, el de su mismo nombre.
- Cosechar una planta da además 1 semilla, y otra con 25 %; al resembrar con clic se gasta una. Los árboles no dan semilla al
  recoger su fruta. Romper una planta sin madurar devuelve la semilla.
- `velocidad = clima × agua × suelo × fertilizante`. Clima: 1, o 0,5 fuera del suyo. Agua: 1 con tierra húmeda, 0,6 seca; los
  árboles y su fruta no la miran. Fertilizante de crecimiento: 1,5 hasta la cosecha. Con luz menor de 9 no crece.
- Fertilidad de 0 a 100, empieza en 50. Pobre < 25 (×0,75), normal < 60 (×1), rico < 85 (×1,15), excelente (×1,3).
- Cosechar resta 8, o 3 si el cultivo anterior de esa tierra era otro. Compost: +25. Rico da +1 con 50 %; excelente, +1 siempre.
- Harina de hueso: adelanta un 25 % de la etapa. Fertilizante de rendimiento: +2 en la próxima cosecha.
- Lejos del jugador crece al cargar el chunk, con tope de 2 horas (`crops.offline-hours: 2`).
- Tope de 256 plantas por chunk (`crops.per-chunk`).
- Clima por bioma: frío < 0,3; templado 0,3–0,9; cálido > 0,9. Seco si la humedad ≤ 0,3; húmedo si ≥ 0,85.
- Compost ×2: fermentador, 4 de la lista `compostable` y 1 tierra. Fertilizante de crecimiento ×2: mortero, compost y 2 harina de
  hueso. De rendimiento ×2: mortero, compost y 2 alga seca.

| Cultivo | Forma | Temperatura | Humedad | Min. por etapa | Da | Tras cosechar | Semilla: 2 % al romper |
|---|---|---|---|---|---|---|---|
| tomato | planta | templado, cálido | — | 4 | 2–3 | etapa 3 | hierba, templado |
| onion | planta | todas | — | 3,5 | 2–3 | resiembra | hierba, templado |
| corn | alta (2) | templado, cálido | — | 5 | 2–3 | resiembra | hierba, templado |
| garlic | planta | frío, templado | — | 3,5 | 2–3 | resiembra | hierba en bosque |
| chili | planta | cálido | — | 4 | 2–3 | etapa 3 | hierba, cálido seco |
| strawberry | planta | templado | — | 4 | 2–4 | etapa 3 | hierba en bosque |
| bean | planta | templado, cálido | — | 4 | 2–4 | etapa 3 | hierba, templado |
| cilantro | planta | templado | — | 2,5 | 2–3 | etapa 2 | hierba, templado |
| basil | planta | cálido | — | 2,5 | 2–3 | etapa 2 | hierba, cálido seco |
| oregano | planta | cálido | seco | 2,5 | 2–3 | etapa 2 | hierba, cálido seco |
| peppercorn | planta | cálido | húmedo | 5 | 3–4 | etapa 3 | hojas de jungla |
| lemon | árbol | cálido | — | 8; fruta 10 | 1–2 por fruta | fruta verde | hojas de acacia |
| olive | árbol | cálido | seco | 8; fruta 10 | 2–3 por fruta | fruta verde | hojas de roble oscuro |
| cinnamon | árbol | cálido | húmedo | 8; tira 10 | 1–2 por tira | tira verde | hojas de jungla |

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-cooking`, rama nueva `cooking-cultivos` desde `main`. En `E:\Dev\RPGRoll` no se toca código.
- `:cooking`, versión `0.2.0`. `:common` y los demás módulos no se tocan. Nunca `compileOnly(project(":core"))`.
- **Todo menú sale con su fondo dibujado en la misma tarea que lo estrena;** `MenuArtTest` lo comprueba.
- Uso diario con un clic y sin escribir en el chat. Solo Java.
- Nunca un cultivo vanilla como bloque. Nada se duplica ni se pierde: el cambio se escribe en el chunk en el mismo paso.
- Un mundo de la 0.1.0 abre sin migrar nada: las claves `station/…` no cambian.
- Textos en `lang/` es, en y pt_BR. Comentarios en español. Arte y nombres originales.
- `./gradlew :cooking:test --offline` sin preguntar. **La aprobación de este plan cubre los commits locales y el jar de desarrollo para los bancos.**
  Push, unión a main, tienda y producción se piden aparte.
- Un solo cliente de Minecraft a la vez entre todas las sesiones; al acabar se deja en el menú principal.

## Review Focus

1. **Dos jugadores cosechan la misma planta a la vez:** da una vez. Test en la tarea 5.
2. **El servidor se apaga en seco tras cosechar:** al volver, la planta está donde se quedó y no madura otra vez. Tests en la 3 y la 9.
3. **Bloques al lado, agua, pistones, explosiones, fuego o WorldEdit:** nunca sale hilo ni queda una planta fantasma. Test en la 6.
4. **Pisar o quitar la tierra, y secarse sin agua:** seca no se destruye bajo una planta; pisada o quitada, suelta lo suyo. Test en la 6.
5. **Terreno protegido:** no se siembra, cosecha ni abona sin permiso, y un árbol no crece dentro de una construcción. Tests en la 5 y la 7.

## Archivos

```text
cooking/src/main/java/com/sack/rpgroll/cooking/
  crop/  Crop Climate Soil Plant CropLogic CropCodec CropRepository CropService CropListener CropLook CropDisplays SeedFinder Trees
  gui/   CropsMenu CropMenu PlantMenu; cambia HubMenu y CookingMenus
  model/ ItemKind (nuevos SEED y FERTILIZER); registry/ ContentParser y ContentRegistry; CookingPlugin
cooking/src/main/resources/
  crops/<id>.yml (14), ingredients/_seeds.yml, ingredients/fertilizers.yml, config.yml, lang/
  resourcepack/assets/minecraft/blockstates/tripwire.json, assets/rpgroll_cooking/{models,textures}/crop/, menus
tools/cooking/  cultivos.py (nuevo); cambian contenido.py, iconos.py y menus.py
```

---

### Task 1: Prueba corta de la reparación del hilo

En `E:\Dev\scratchpad\cooking-cultivos`, con `disable-tripwire-updates: false`. Usar y tirar.

- [ ] **Step 1:** el plugin de prueba cancela `EntityInsideBlockEvent` sobre hilos con `disarmed=true` y, en `BlockPhysicsEvent`, repone en el tick siguiente el estado que cambió.
- [ ] **Step 2:** comprobar 50 plantas juntas: piedra puesta y quitada al lado, vecina quitada, cerdo encima, pistón, y un hilo de verdad con ganchos a dos bloques que sigue disparando. Esperado: 50 intactas a los 2 ticks y la trampa funciona.
- [ ] **Step 3:** anotar el resultado en `docs/cooking/cultivos-prueba.md` y decidir según la decisión 1. Commit `docs(cooking): el hilo se repara sin ajustes`.

### Task 2: Contenido de los cultivos

**Files:** Create: `crop/{Crop,Climate}.java`, `crops/*.yml`, `ingredients/{_seeds,fertilizers}.yml`. Modify: `ItemKind`, `ContentParser`, `ContentRegistry`, `_tags.yml`, `tools/cooking/contenido.py`, `lang/`. Test: `CropContentTest`, y amplía `BundledContentTest` y `LangKeysTest`.

**Interfaces — Produces:**
- `enum Crop.Form { PLANT, TALL, TREE }`; `record Crop(String id, ItemRef item, ItemRef seed, Form form, Set<Climate.Heat> heat, Set<Climate.Damp> damp, int stageTicks, int fruitTicks, int min, int max, int regrow, SeedSource source, TreeShape tree)`. `Crop.STAGES = 5` (0 a 4); `regrow` es la etapa a la que vuelve, o −1. `damp` vacío = cualquiera.
- `record SeedSource(Set<Material> blocks, Set<Climate.Heat> heat, Set<Climate.Damp> damp, Set<String> biomes, double chance)`; `record TreeShape(Material log, Material leaves)`.
- `record Climate(Heat heat, Damp damp)` con `Heat { COLD, TEMPERATE, WARM }`, `Damp { DRY, NORMAL, HUMID }` y `static Climate of(double temperature, double humidity)`.
- `ContentRegistry.crops() -> Collection<Crop>`, `crop(String)`, `cropOf(ItemRef seed) -> Optional<Crop>`. `ItemKind.SEED` y `FERTILIZER`; ambos `obtainable()` según su origen.
- Problemas nuevos: `crop`, `seed` y `climate`. Un cultivo mal escrito se omite; un YAML ilegible conserva todo lo anterior, como ya hacen las recetas.

- [ ] **Step 1: tests**
  - `CropContentTest.bundled`: 14 cultivos, cada uno con semilla de tipo `SEED`, y cada `RAW` de cultivo tiene su cultivo; 0 problemas.
  - `.climateBounds`: `of(0.29, 0.5)` es COLD y NORMAL; `of(0.3, 0.3)`, TEMPERATE y DRY; `of(0.95, 0.9)`, WARM y HUMID.
  - `.badCropIsSkipped`: etapa de 0 ticks, `min > max`, semilla inexistente, bloque mal escrito → su problema, y los demás cargan.
  - `.noGainLoops`: `GainCheck` sigue sin avisos con compost y fertilizantes.
- [ ] **Step 2:** `./gradlew :cooking:test --offline` → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): cultivos, semillas y fertilizantes en YAML`.

### Task 3: Reglas y guardado

**Files:** Create: `crop/{Soil,Plant,CropLogic,CropCodec}.java`. Test: `SoilTest`, `CropLogicTest`, `CropCodecTest`. Sin Bukkit.

**Interfaces — Produces:**
- `record Soil(int fertility, String last)`: `level()` (`POOR, NORMAL, RICH, EXCELLENT`), `harvested(String crop) -> Soil`, `composted() -> Soil`; `Soil.FRESH = new Soil(50, null)`, que no se guarda.
- `final class Plant { String crop; int x, y, z; int stage; double progress; long lastTick; boolean fruit, boosted, rich; }`.
- `CropLogic.speed(Crop, Climate, boolean wet, Soil, Plant) -> double`; `advance(Plant, Crop, long elapsed, double speed, int maxStage) -> boolean` (avanza varias etapas de golpe; `maxStage` la frena si no cabe la parte alta); `harvest(Plant, Crop, Soil, RandomGenerator) -> int`, o 0 si no está madura; deja la etapa en `regrow`, o en 0.
- `CropCodec.write(Chunk) -> byte[]` y `read(byte[])`, versión 1 en el primer byte, con tabla de textos. Datos que no se entienden → chunk bloqueado: ni se toca ni se deja sembrar en él.

- [ ] **Step 1: tests**
  - `CropLogicTest.speeds`: tabla de «Reglas y cifras»: clima ajeno y seco en suelo pobre = 0,5 × 0,6 × 0,75; todo bueno y abonado = 1,3 × 1,5.
  - `.oneBigStepEqualsMany`: avanzar 10 000 ticks de una vez o en pasos de 100 da la misma etapa y el mismo progreso (±1e-6).
  - `.doesNotGrowPastRipe` y `.waitsForRoom` (con `maxStage` 1 el maíz se queda en 1 y no acumula de más).
  - `.harvestTwice` (Review Focus 1): la segunda da 0. `.richSoilGivesMore`, `.yieldFertilizerIsSpent`.
  - `SoilTest`: 50 → cosecha 42; con otro cultivo antes, 47; nunca baja de 0 ni pasa de 100; límites 24/25, 59/60 y 84/85.
  - `CropCodecTest.roundTrip` con 256 plantas y suelos; `.garbageLocks` con bytes cortados y versión 9; `.size`: 256 plantas ocupan menos de 8 KB.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): crecimiento, suelo y guardado de los cultivos`.

### Task 4: Aspecto de los cultivos

**Files:** Create: `tools/cooking/cultivos.py`, `crop/CropLook.java`, `blockstates/tripwire.json`, modelos y texturas. Modify: `iconos.py` (14 semillas y 3 abonos). Test: `CropLookTest`.

**Interfaces — Produces:** `CropLook.state(String look) -> BlockData` y `look(Crop, Plant) -> String` (`sprout_broad`, `tomato_2`, `corn_3_top`, `lemon_ripe`); `isOurs(BlockData)`: `disarmed=true`. El reparto de estados sale de `crops/_states.json`, que escribe `cultivos.py`: un dibujo nuevo va al final y los de antes no se mueven.

- [ ] **Step 1:** dibujar en `cultivos.py` las 58 texturas de 16 píxeles (cruz o cuatro planos; estacas en tomate, frijol y pimienta), los iconos y una lámina `docs/cooking/arte/cultivos.png`.
- [ ] **Step 2: tests**
  - `CropLookTest.everyStageHasArt`: cada etapa de cada cultivo tiene estado, modelo y textura; ninguno repetido salvo los brotes.
  - `.vanillaStringIsUntouched`: `tripwire.json` cubre los 128 estados, y los 64 con `disarmed=false` son los de Minecraft.
  - `.statesDoNotMove`: el reparto coincide con una copia fija en los recursos de prueba.
- [ ] **Step 3:** → FAIL, implementar, → PASS. `python tools/validate-models.py` → `totals {}`.
- [ ] **Step 4:** ver la lámina y **enviársela a Sack**; seguir sin esperar, y rehacer lo que no le guste.
- [ ] **Step 5:** commit `feat(cooking): etapas de los cultivos dibujadas`.

### Task 5: Sembrar, crecer y cosechar

**Files:** Create: `crop/{CropRepository,CropService,CropDisplays,SeedFinder}.java`. Modify: `CookingPlugin`, `config.yml`. Test: `CropServiceTest`, `CropRepositoryTest`, `SeedFinderTest`; amplía `World.java`.

**Interfaces — Consumes:** `CropLogic`, `CropCodec`, `CropLook`, `Protection`. **Produces:**
- `CropRepository`: una clave `rpgroll_cooking:crops` por chunk; `at(Block)`, `soil(Block)`, `put`, `remove`, `flush(Chunk)`. El barrido escribe una vez por chunk; lo que hace un jugador, en el acto.
- `CropService`: `plant(Player, Block soil, Crop) -> Result` (`OK, NO_SOIL, NO_ROOM, FULL, DENIED`), `harvest(Player, Block) -> boolean`, `feed(Player, Block, ItemStack) -> boolean`, `pop(Block)`, `tick()`, `repair(Block)`, `load`, `unload`, `close`, y `view(Block) -> PlantView` para el menú.
- Barrido: por turnos entre chunks, cada planta como mucho cada 100 ticks, con tope de 0,5 ms por tick. Un fallo se registra una vez y no detiene a las demás plantas.
- `SeedFinder.drop(Block, Player, RandomGenerator) -> Optional<ItemStack>`: supervivencia, sin tijeras ni toque de seda.

- [ ] **Step 1: tests**
  - `CropServiceTest.plantGrowHarvest`: tomate en tierra húmeda y clima templado: madura a los 4 × 4800 ticks; cosechar da 2 o 3 y vuelve a la etapa 3.
  - `.replantUsesOneSeed`: la cebolla queda sembrada y da al menos una semilla menos la usada.
  - `.twoPlayersHarvestOnce` (Review Focus 1). `.fullBagDropsAtTheirFeet`: lo que no cabe cae al suelo, no se pierde.
  - `.protectedLand` (Review Focus 5): sembrar, cosechar y abonar devuelven false y no gastan nada.
  - `.limitPerChunk`: la 257 da `FULL` y conserva la semilla. `.creativeKeepsTheSeed`.
  - `.harvestIsWrittenAtOnce` (Review Focus 2): tras cosechar, leer el PDC de nuevo da la planta en su etapa nueva.
  - `.offlineGrowthIsCapped`: 10 horas fuera cuentan 2. `.replacedBlockIsForgotten`: un `/setblock` encima la retira sin soltar nada dos veces.
  - `SeedFinderTest`: hierba en llanura puede dar tomate y nunca chile; en creativo, nada.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): sembrar, crecer y cosechar`.

### Task 6: Que el mundo no la estropee

**Files:** Create: `crop/CropListener.java`. Test: `CropListenerTest`.

Escucha: clic derecho, romper, `BlockPhysicsEvent` (repara, o suelta si falta la tierra), `EntityInsideBlockEvent`, agua (`BlockFromToEvent`), pistones, explosiones que destruyen, fuego, `BlockFadeEvent` y pisar la tierra, colocar sobre un `STRUCTURE_VOID` nuestro, y carga y descarga de chunks. Las roturas de prueba de `Protection.testing()` y las de `MachineBreakEvent` no cosechan.

- [ ] **Step 1: tests**
  - `.neverDropsString` (Review Focus 3): agua, pistón, explosión, fuego y romper sueltan lo de la planta una vez y ningún `STRING`.
  - `.neighbourChangeIsRepaired`: tras el evento y un tick, el estado es el de su etapa.
  - `.steppingDoesNothing`: `EntityInsideBlockEvent` se cancela en los nuestros y no en un hilo normal.
  - `.dryFarmlandStays` y `.trampledFarmlandPops` (Review Focus 4). `.breakingUnripeGivesTheSeed`.
  - `.tallCornIsOnePlant`: romper cualquiera de sus dos mitades quita las dos y suelta una vez.
  - `.windChargeDoesNothing`: con `TRIGGER_BLOCK` sigue plantada.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): los cultivos aguantan el mundo`.

### Task 7: Árboles

**Files:** Create: `crop/Trees.java`. Modify: `CropService`. Test: `TreesTest`.

Forma fija: tronco de 4, copa de 5×5 en dos capas sin esquinas y una de 3×3 encima, hojas `persistent`, y 4 frutas bajo la copa. Se siembra en tierra o hierba, no hace falta labrar.

**Interfaces — Produces:** `Trees.cells(TreeShape) -> Map<Vector, Material>`, `Trees.fruits() -> List<Vector>`, `Trees.grow(Block sapling, Crop) -> boolean`: solo si todas las celdas están libres o son reemplazables, y tras lanzar `StructureGrowEvent` sin que nadie lo cancele.

- [ ] **Step 1: tests**
  - `.growsWithFruit`: 4 frutas verdes registradas, cada una bajo una hoja.
  - `.blockedWaits` (Review Focus 5): con una piedra en la copa, o el evento cancelado, sigue joven y no cambia ni un bloque; al quitarla, crece.
  - `.fruitRegrows` y `.fruitFallsWithItsLeaf`: suelta fruta solo si estaba madura.
  - `.acrossChunks`: una copa que toca un chunk sin cargar espera.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): limoneros, olivos y canelos`.

### Task 8: Menús, dibujados

**Files:** Create: `gui/{CropsMenu,CropMenu,PlantMenu}.java`. Modify: `HubMenu`, `RecipeMenu` (un ingrediente de cultivo abre su ficha), `tools/cooking/menus.py`, `lang/`. Test: `CropMenusTest`; amplía `MenuArtTest`.

| Fondo | Filas | Contenido | Botones dibujados | Huecos |
|---|---|---|---|---|
| `crops` | 6 | 0–44: los cultivos | 49 volver | 45, 53 páginas |
| `crop` | 6 | 4 cultivo; 19–23 sus cinco etapas; 28 clima, 30 dónde sale la semilla, 32 cuánto da, 34 suelo; 37–43 recetas que lo usan | 45 volver | 4, 28, 30, 32, 34 |
| `plant` | 3 | 4 planta y su avance; 10 clima, 12 agua, 14 suelo, 16 abono | 22 ficha | 4, 10, 12, 14, 16 |
| `hub` | 3 | 10 libro, 12 puedo hacer, 14 cultivos, 16 administración o comidas | 10, 12, 14 | 16 |

Fondos nuevos con el estilo «campo» aprobado: huerto con surcos y cielo para `crops` y `crop`, y corte de la tierra bajo la planta en `plant`. `PlantMenu` se actualiza cada segundo y se cierra si la planta desaparece.

- [ ] **Step 1: tests**
  - `CropMenusTest.plantShowsWhyItIsSlow`: fuera de clima, seca y suelo pobre salen en rojo con su ×.
  - `.nothingCanBeTaken`: clic, mayúsculas, número y arrastrar no mueven ningún ítem.
  - `.seedSourceIsReadable`: ninguna ficha enseña un nombre interno.
  - `MenuArtTest`: los tres menús y el nuevo `hub` coinciden con su dibujo.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar y dibujar. **Step 4:** → PASS; ver las previas.
- [ ] **Step 5:** commit `feat(cooking): menús de cultivos dibujados`.

### Task 9: Banco, cliente y documentos

**Files:** Create: `docs/cooking/QA-0.2.0.md`. Modify: `licensing.properties`, versión del módulo, `scripts/casos.js` del banco.

- [ ] **Step 1:** jar de desarrollo a los bancos 26.1.2 y 26.3, sobre el mundo de la 0.1.0. Esperado: sin errores y las estaciones siguen.
- [ ] **Step 2:** bots, por zonas y a la vez: los 14 cultivos de semilla a cosecha (reloj acelerado), dos bots sobre la misma planta, terreno de WorldGuard, agua, pistón, dinamita, pisar, árbol bloqueado, chunk descargado, y `docker kill` justo después de cosechar.
- [ ] **Step 3:** una hogaza y un taco completos sin `/dar` salvo las semillas.
- [ ] **Step 4:** carga con 5000 plantas creciendo y un jugador mirándolas, un minuto con y otro sin ellas. Límite: +1 ms de media. Si no cumple, bajar el ritmo del barrido antes de seguir.
- [ ] **Step 5:** cliente 26.3: las 58 etapas, los tres árboles, los cuatro menús, un bloque puesto al lado de una planta, un hilo normal, y la reserva con displays.
- [ ] **Step 6:** QA y memoria al día. Commit `docs(cooking): QA de la 0.2.0`.
- [ ] **Step 7:** revisión final de la rama por un revisor aparte, y una sola pasada de correcciones.

---

## Después de este plan

La 0.3.0 trae nutrición, variedad y efectos, con sus menús dibujados. La 0.5.0 tendrá que elegir un segundo bloque para los otros
23 cultivos, porque en el hilo solo quedan 6 estados.
