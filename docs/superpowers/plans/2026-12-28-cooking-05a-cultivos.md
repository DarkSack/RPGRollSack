# RPGRoll Cooking 0.5.0, parte A (los 23 cultivos que faltan): plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Los 37 cultivos del catálogo se siembran, crecen y se cosechan, cada uno en su sitio: el arroz y el loto en agua, el shiitake en un tronco a
oscuras y la raíz de brasa en arena de almas.

**Architecture:** Los dibujos nuevos van sobre estados imposibles de la alfombra de musgo pálido (`bottom=false` con algún lado `tall`), sin entidades. El hilo
de la 0.2.0 no se mueve. Suelo y luz dejan de deducirse de la forma y pasan a ser dos claves del YAML del cultivo.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.16, JUnit 5.11.4 y Mockito 5.15.2. Arte: Python con Pillow.

**Spec:** `docs/superpowers/specs/2026-12-21-cooking-design.md`, §5 y §15; catálogo, §1.

## La 0.5.0 va en cuatro partes

A, cultivos (este plan); B, 45 platos, 46 preparaciones, ahumador, barril y mesa de banquetes; C, banquetes con porciones; D, conservación. Cada una con su plan,
todas en la rama `cooking-050`. La versión sube al cerrar la última. Hasta la parte B, los cultivos nuevos se cosechan pero solo sirven los que caben en una
lista («cualquier fruta», «cualquier vegetal»), así que A no se une sola a `main`.

## La prueba previa: dónde se dibujan

El hilo tiene 6 estados libres y hacen falta 71. `MossyCarpetBlock` (Paper 26.3, descompilado) solo pone un lado `tall` en la parte de arriba si encima hay
otra parte de arriba, y el juego nunca apila dos: `bottom=false` con algún `tall` son **65 estados que no salen jugando**. No chocan, dejan pasar la luz, no tienen
tick propio y casi ningún plugin los usa. Probado con un plugin de usar y tirar (`E:\Dev\scratchpad\cooking-050`) en 26.1.2 y 26.3:

| Caso | Intactos |
|---|---|
| Recién puestos, sobre tierra labrada y sobre agua | 65 de 65, y los 65 se atraviesan |
| Piedra al lado y encima, y luego quitada | 65 de 65 |
| Una vecina quitada; un cerdo y un ítem encima; un pistón al lado | 64 de 64 |
| Una alfombra de verdad al lado, con polvo de hueso | 64 de 64 |
| La tierra de debajo cambiada | 64 de 64 |
| Agua que corre encima | se lleva las que toca, como al hilo; ya lo trata `onFlow` |

A diferencia del hilo, un cambio al lado no la deforma: el juego la **rompe** siempre, con `BlockDestroyEvent`, y ese evento se cancela.

## Decisiones tomadas al planear [Claude]

1. **La fruta de los árboles sigue en el hilo** (sus 6 últimos estados). Colgada sobre una alfombra de verdad, la de abajo la vería como su parte de arriba.
2. **La etapa 1 se comparte** con un cultivo parecido que ya la tiene, y alguna etapa 2 también. Los estados no dan para 5 dibujos por cultivo, y a esa edad se parecen.
   Las etapas 3 y 4 son siempre propias. El shiitake, el loto y la brasa no brotan como hierba: su etapa 0 es su etapa 1.
3. **El arroz y el loto van en el aire, sobre un bloque de agua quieta de uno de hondo.** El agua no se toca: hace de tierra. Se siembran pulsando el fondo.
4. **`soil` y `light` en el YAML**, con lo de siempre si faltan. Así un cultivo de un servidor también puede ir en agua o a oscuras.
5. **El loto y la brasa salen en cofres** (`seed_from.chests`): no hay hierba que los dé. La reineta dorada, en hojas de roble, al 0,3 %. Donde ya salían varias semillas (llanura, sabana, jungla), las nuevas van al 1 %: con todas al 2 %, una de cada cinco hierbas daría semilla.
6. **La canela, el café y el té son como el resto.** Sin mecánica nueva para descortezar o podar.
7. **Un servidor sin paquete o con Nexo, ItemsAdder u Oraxen** sigue usando `displays`, también para los nuevos.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-cooking`, rama `cooking-050` desde `github/main` (e0b6feaf). En `E:\Dev\RPGRoll` no se toca código.
- `:cooking` y nada más. Los demás módulos no se tocan.
- Los 58 estados de hilo de la 0.2.0 no cambian. Un mundo de la 0.4.0 abre sin migrar nada. Una actualización no pisa los YAML editados.
- Nada se duplica ni se pierde. Ningún menú sin fondo dibujado: aquí no hay menús nuevos.
- Textos en `lang/` es, en y pt_BR. Comentarios en español. Dibujos y nombres originales. Solo Java.
- Compilar, hacer commit y subir la rama, con las pruebas en verde, no se preguntan. Producción, sí.
- Un solo cliente de Minecraft a la vez entre todas las sesiones.

## Review Focus

1. **Alguien pone o rompe un bloque junto a una planta nueva:** sigue ahí, con su dibujo y su etapa. Test en la 1 y banco en la 4.
2. **Una alfombra de musgo pálido de verdad,** con sus lados, junto a un cultivo o suelta por el mapa: ni cambia de aspecto ni se toma por planta. Test en la 1.
3. **Se vacía el agua del arroz o se pica el tronco del shiitake:** la planta cae y suelta lo suyo una vez. Test en la 2.
4. **Agua que corre, o de dos de hondo:** no deja sembrar arroz, y dice por qué. Test en la 2.
5. **El mismo cofre abierto dos veces, o llenado por otro plugin:** la semilla sale una vez, al generarse el botín. Test en la 3.

## Archivos

```text
cooking/src/main/java/com/sack/rpgroll/cooking/crop/
  StateSkin (era WireSkin), CropLook, CropListener, CropService, Crop, CropLogic, WorldGround, SeedChests (nuevo)
cooking/src/main/java/com/sack/rpgroll/cooking/  registry/ContentParser, gui/CropMenu, gui/PlantMenu, CookingPlugin
cooking/src/main/resources/  crops/, ingredients/{_raw,_seeds,_tags}.yml, nutrition.yml, crop_states.json, lang/, resourcepack/
tools/cooking/  cultivos.py, contenido.py, iconos.py
```

---

### Task 1: Los dibujos nuevos sobre la alfombra

**Files:** Modify: `CropLook`, `CropListener`, `CropService`, `CookingPlugin`; rename `WireSkin` → `StateSkin`. Test: `CropLookTest`, `CropListenerTest`.

**Interfaces — Produces:**
- `crop_states.json`: valor sin `[` = propiedades del hilo; `pale_moss_carpet[…]` = ese bloque. Un dibujo compartido repite el estado del otro, y su `items/crop/<id>.json` apunta a su modelo: así conserva su nombre.
- `CropLook.states() -> Map<String, String>` con el bloque completo (`tripwire[…]`); `CropLook.ours(BlockData)`.
- `CropSkin.fragile(Block) -> boolean`: el juego lo rompe si cambia un vecino. `CropService.spared(Block) -> boolean`: es frágil, y a su planta no le falta su suelo ni su hoja.

- [ ] **Step 1: tests**
  - `CropLookTest.realCarpetIsNotOurs`: `bottom=true` con cualquier lado, y `bottom=false` con lados `low` o `none`, no son nuestros; con un `tall`, sí.
  - `.sharedLooks`: `cucumber_1` tiene el estado de `bean_1` y conserva su nombre.
  - `.vanillaCarpetIsUntouched`: en `blockstates/pale_moss_carpet.json`, para cada estado normal, los modelos que se aplican son los del juego; para cada uno nuestro, solo el suyo.
  - `CropListenerTest.neighboursDoNotBreakIt` (Review Focus 1): `BlockDestroyEvent` sobre una frágil con su suelo se cancela, no suelta nada y la planta sigue; sin su suelo, cae.
- [ ] **Step 2:** `./gradlew :cooking:test --offline` → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): los cultivos también se dibujan sobre la alfombra de musgo pálido`.

### Task 2: Suelo y luz

**Files:** Modify: `Crop`, `CropLogic`, `CropService`, `CropListener`, `WorldGround`, `ContentParser`, `PlantMenu`, `CropMenu`, `lang/`, `_reference_full.yml`. Test: `CropServiceTest`, `CropListenerTest`, `CropContentTest`, `CropMenusTest`.

**Interfaces — Produces:**
- `Crop.Bed { FARMLAND, DIRT, WATER, LOG, SOUL }`, clave `soil`; si falta, `dirt` en un árbol y `farmland` en los demás. Un árbol solo admite `dirt`.
- `Crop.Light { SUN, DARK, NIGHT, ANY }`, clave `light`; si falta, `sun`. `SUN`: luz 9 o más. `DARK`: 7 o menos. `NIGHT`: de noche y a cielo abierto.
- `CropService.Ground.lit(Block, Crop.Light) -> boolean` y `shallow(Block) -> boolean`; `WATER` = agua quieta, con un bloque firme debajo y sin más agua encima; `SOUL` = arena o tierra de almas.
- Fuera de `FARMLAND`, la sequedad no cuenta (`CropLogic.water` = 1).

- [ ] **Step 1: tests**
  - `CropServiceTest.eachBed`: cada cultivo se siembra en su suelo y en ningún otro.
  - `.losesItsBed` (Review Focus 3): agua recogida con cubo y tronco picado: suelta la semilla, o la cosecha si estaba madura, una vez.
  - `.onlyStillShallowWater` (Review Focus 4). `.growsInTheDark`, `.growsAtNight`: a la luz, o de día, velocidad 0 y sin perder lo crecido.
  - `CropListenerTest.sowsThroughTheWater`: clic en el fondo, cara de arriba: planta sobre el agua; con agua de dos de hondo, `crop.no_water`.
  - `CropContentTest`: `soil: lava`, `light: moon` y un árbol con `soil: water` se omiten con su aviso.
  - `CropMenusTest`: la ficha dice su suelo y su luz; la planta parada de día dice que espera la noche.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): cultivos de agua, de tronco, de arena de almas y de noche`.

### Task 3: Los 23 cultivos

**Files:** Create: `crops/*.yml` (23), `crop/SeedChests.java`, texturas y modelos. Modify: `contenido.py`, `cultivos.py`, `iconos.py`, `_raw.yml`, `_seeds.yml`, `_tags.yml`, `nutrition.yml`, `CookingPlugin`. Test: `CropContentTest`, `CropLookTest`, `BundledContentTest`, `SeedChestsTest`.

**Interfaces — Produces:** `Crop.SeedSource` gana `Set<String> chests` (nombres de tabla sin `chests/`, como `nether_bridge`) y `double chestChance`; `SeedChests(Supplier<Kitchen>, RandomGenerator)` escucha `LootGenerateEvent`.
Ids de cultivo: los del catálogo, salvo `coffee`, `tea`, `vanilla` y `apple_tree`, que dan `coffee_cherry`, `tea_leaf`, `vanilla_pod` y `golden_pippin`.

- [ ] **Step 1: tests**
  - `CropContentTest.bundled`: 37 cultivos y 37 semillas; cada uno con una fuente: hierba, hojas o cofre.
  - `.climates`: clima, humedad y forma de cada uno como en el catálogo.
  - `CropLookTest.everyStageHasArt` y `.statesDoNotMove`: los 58 de la 0.2.0, intactos; las etapas 3 y 4 de cada cultivo, propias.
  - `SeedChestsTest`: con su tabla y suerte, una semilla; con otra tabla, ninguna; con `isPlugin()` o cancelado, ninguna (Review Focus 5).
  - `BundledContentTest.itemsHaveTheirOwnIcon`: 46 iconos nuevos, sin repetir.
- [ ] **Step 2:** → FAIL. **Step 3:** dibujar y escribir. **Step 4:** → PASS; mirar la lámina entera y **enviársela a Sack**, sin esperar.
- [ ] **Step 5:** commit `feat(cooking): los 37 cultivos del catálogo`.

### Task 4: Banco y cliente

**Files:** Modify: `docs/cooking/cultivos-prueba.md`; Create: `docs/cooking/QA-0.5.0.md` (lo irán completando las partes B, C y D).

- [ ] **Step 1:** jar de desarrollo en 26.1.2 y 26.3 sobre los mundos de la 0.4.0. Esperado: sin errores; lo plantado sigue y se ve igual.
- [ ] **Step 2:** bots: sembrar, abonar y cosechar los 23; poner y quitar bloques alrededor; pistón, agua, fuego y explosión; `docker kill` y reinicio.
- [ ] **Step 3:** 5000 plantas de alfombra. Límite: 1 ms de media por tick.
- [ ] **Step 4:** cliente 26.3, si está libre: las 5 etapas de los 23, un arrozal, y poner un bloque al lado sin que parpadee más de un instante.
- [ ] **Step 5:** commit `docs(cooking): QA de los cultivos de la 0.5.0`.
