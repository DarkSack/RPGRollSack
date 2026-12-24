# RPGRoll Cooking 0.4.0 (platos servidos, estaciones y pulido): plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** La comida se ve: se sirve sobre una mesa en 3D y cualquiera se la come de ahí; las estaciones enseñan lo que ya está listo; y
quien quiera que un pan cueste harina y sal puede quitar los atajos de Minecraft. Cierra la primera tanda.

**Architecture:** Un plato servido es una entidad `Interaction` (se pulsa, no estorba) con un `ItemDisplay` de pasajero (se ve). El ítem
va en el PDC de la `Interaction`: ella es la única verdad, y no hay otra copia que cuadrar. Comer del plato lanza el mismo
`PlayerItemConsumeEvent` que comer de la mano, así que nutrición, efectos y colección funcionan sin código nuevo.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.16, JUnit 5.11.4 y Mockito 5.15.2. Arte: Python con Pillow.

**Spec:** `docs/superpowers/specs/2026-12-21-cooking-design.md`, §4.6, §6, §7.1, §11 y §15.

## Alcance

Entra: 31 platos y 4 recipientes vacíos en 3D; servir, comer y recoger; repaso de las 15 estaciones, con el resultado encima;
`vanilla-foods`; y siete arreglos que quedaron apuntados en la 0.2.0 y la 0.3.0.

**No entra:** banquetes con porciones y conservación (0.5.0; reutilizarán esta entidad); calidad (0.6.0); cobrar por un plato servido
(0.7.0, restaurantes). No es una versión para vender. No hay menús nuevos, así que no hay fondos que dibujar.

## Decisiones tomadas al planear [Claude]

1. **Servir es agachado y clic derecho sobre la cara de arriba de un bloque.** De pie, el clic derecho tiene que seguir siendo comer: si
   sirviera, nadie podría comer mirando al suelo. Es la única acción de Cooking que pide Mayús, y no hace falta para jugar.
2. **De pie, clic derecho en un plato servido: comerlo. Clic izquierdo: recogerlo.** Un recipiente vacío se recoge con cualquiera de los dos.
3. **El recipiente se queda en la mesa.** Al comer, el plato servido pasa a ser su plato, cuenco, taza o vaso vacío. No va a la mochila.
4. **Come cualquiera; recoge quien podría romper ese bloque.** Servir es invitar. Con `served.eat: trusted` solo come quien podría
   recogerlo, para quien no quiera visitas gorronas.
5. **Uno por bloque,** centrado y mirando a quien lo sirvió. Dos no caben: un plato mide 12 de 16 píxeles.
6. **En la mano y en los menús sigue el icono 2D** aprobado. El modelo 3D solo se ve servido y encima de una estación.
7. **`vanilla-foods` viene en `keep`.** Con `hard` se quitan de la mesa y del crafteador el pan, el pastel y las galletas de Minecraft. Para
   que sigan existiendo (aldeanos, pastel colocable), en la mesa se cambia uno a uno la hogaza, el pastel y las galletas de Cooking por los suyos.
   No toca lo que venden los aldeanos ni los cofres. El pastel de calabaza se queda: Cooking no tiene equivalente.
8. **«Estaciones en 3D definitivo» es un repaso, no rehacerlas.** Ya son 3D, con animación, y el estilo está aprobado. Lo que les falta
   es decir de lejos si han terminado: el resultado se ve encima hasta que alguien lo recoge.

## Reglas y cifras

- Sirve: comida y bebida de Cooking. También los recipientes propios vacíos (plato, taza, vaso) y el cuenco que deja un plato servido; el
  cuenco de Minecraft suelto no se sirve, porque su clic es de Minecraft.
- Superficie: cara de arriba firme en el centro (`BlockSupport.CENTER`), con el bloque de encima sustituible y sin plato. Altura: la de la
  caja de colisión, así vale una losa. No sobre estaciones, cultivos ni bloques que abren algo.
- `config.yml`: `served: {enabled: true, eat: anyone, per-chunk: 48}` (`per-chunk` de 1 a 256) y `vanilla-foods: keep`.
- Comer servido da la misma hambre y saturación que de la mano, con los topes de Minecraft. La comida pide tener hambre; la bebida, no.
  Creativo come sin gastar el plato. Aventura puede comer, no servir ni recoger. Espectador, nada.
- Si cae el bloque de debajo (roto, explosión, pistón, fuego, arena), el plato cae como ítem.
- Encima de una estación: el primer resultado por recoger, sin pulsar nada. Una entidad por estación con algo listo, y no se guarda en el mundo.
- Modelo: hasta 40 cajas y 9 píxeles de alto, dentro de 14 × 14, sobre una textura compartida de losetas de 16 píxeles.

| Recipiente | Platos |
|---|---|
| Plato (9) | los que ya lo llevan en su YAML |
| Cuenco (9) | sopas, guisos y los demás que lo llevan |
| Vaso (4), taza (1) | bebidas |
| Sin recipiente (8) | sobre una servilleta de cuadros, que desaparece al comer |

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-cooking`, rama `cooking-platos` desde `main` (db16a357). En `E:\Dev\RPGRoll` no se toca código.
- `:cooking`, versión `0.4.0`. Los demás módulos no se tocan. Nunca `compileOnly(project(":core"))`.
- Un mundo y un jugador de la 0.3.0 abren sin migrar nada. Una actualización no pisa los YAML editados.
- Nada se duplica ni se pierde: primero se cambia o quita la entidad y después se entrega el ítem.
- Sin repasos periódicos de platos: todo va por eventos. Las llamadas al registro del servidor, fuera del código que cubren las pruebas unitarias.
- Textos en `lang/` es, en y pt_BR. Comentarios en español. Modelos y nombres originales. Solo Java.
- `./gradlew :cooking:test --offline` sin preguntar. La aprobación de este plan cubre los commits locales y el jar de desarrollo para los
  bancos. Unir y subir, con las pruebas en verde, van por la regla de Sack del 2026-12-23. Tienda, precio y producción se piden aparte.
- Un solo cliente de Minecraft a la vez entre todas las sesiones, y sin quitarle el foco a Sack: se maneja desde el servidor.

## Review Focus

1. **Dos jugadores comen o recogen el mismo plato en el mismo tick:** uno lo consigue; el otro, nada. Tests en la 2 y bots en la 6.
2. **Terreno protegido:** un visitante no sirve ni recoge en lo ajeno, y con `eat: trusted` tampoco come. Tests en la 2 y WorldGuard en la 6.
3. **Otro plugin cancela la comida:** el plato sigue servido y no alimenta. Test en la 2.
4. **`/kill`, un limpiador de entidades o una copia del chunk se llevan solo una de las dos entidades:** no queda un plato invisible que se
   pueda comer ni un dibujo que no se quite. Test en la 2.
5. **`hard` tras `/minecraft:reload`, `/rpgcooking reload` y volver a `keep`:** las tres recetas están o no están como dice la configuración, y nunca se
   pierden al quitar el plugin. Tests en la 4 y banco en la 6.

## Archivos

```text
cooking/src/main/java/com/sack/rpgroll/cooking/
  served/      ServedRules ServedService ServedListener ServedDisplays
  item/        VanillaFoods; cambian CraftRecipes y CookingItems
  station/     StationDisplays (resultado encima), StationService (mundos que se descargan)
  nutrition/   NutritionService, NutrientTable, ExtrasNeeds; gui/ RecipeMenu; CookingPlugin; ServerRecipes
cooking/src/main/resources/
  config.yml, lang/, plugin.yml, resourcepack/…/{models,items}/served, textures/item/served.png
tools/cooking/  platos.py (nuevo), estaciones.py
```

---

### Task 1: Modelos de los platos

**Files:** Create: `tools/cooking/platos.py`, `resourcepack/…/served/*`. Test: `ServedArtTest`.

**Interfaces — Produces:** modelo de ítem `rpgroll_cooking:served/<id>` por cada comida y bebida, y `served/{plate,cup,glass,bowl}` para los vacíos.
`platos.py` reutiliza `box`, `vat` y `model` de `estaciones.py`; `--lamina` compone `docs/cooking/arte/platos.png`.

- [ ] **Step 1: tests**
  - `ServedArtTest.everyDishHasAModel`: toda comida y bebida del jar tiene su `items/served/<id>.json`, su modelo y sus texturas; no sobra ninguno.
  - `.fitsOnATable`: cajas entre 1 y 15 en x y z, de 0 a 9 en y, 40 como mucho, ninguna con volumen negativo.
  - `.noTwins`: no hay dos modelos iguales.
- [ ] **Step 2:** `./gradlew :cooking:test --offline` → FAIL. **Step 3:** dibujar. **Step 4:** → PASS; ver la lámina y **enviársela a Sack**, sin esperar.
- [ ] **Step 5:** commit `feat(cooking): los 31 platos en 3D`.

### Task 2: Servir, comer y recoger

**Files:** Create: `served/{ServedRules,ServedService,ServedListener,ServedDisplays}.java`. Modify: `CookingPlugin`, `config.yml`, `lang/`. Test: `ServedServiceTest`, `ServedListenerTest`; doble `Table` (bloque, entidades y PDC en memoria).

**Interfaces — Consumes:** `CookingItems.id`, `Protection.canPlace`, `Protection.canBreak`, `NutritionListener` (por evento, sin llamarlo). **Produces:**
- `record ServedRules(boolean enabled, boolean anyoneEats, int perChunk)`.
- `ServedDisplays`: `spawn(Block, double height, float yaw, ItemStack) -> Interaction`, `item(Interaction) -> Optional<ItemStack>`, `change(Interaction, ItemStack)`, `remove(Interaction)`, `reconcile(Collection<Entity>)`.
- `ServedService`: `serve(Player, Block, ItemStack) -> Result { OK, DENIED, NO_ROOM, FULL, NOT_FOOD }`, `eat(Player, Interaction) -> boolean`, `take(Player, Interaction) -> boolean`, `drop(Block support)`.

Escucha: `PlayerInteractEvent` (agachado, cara de arriba), `PlayerInteractEntityEvent` y `PrePlayerAttackEntityEvent` sobre la `Interaction`, `EntitiesLoadEvent`; y romper,
explosiones, pistones, `BlockBurnEvent`, `BlockFadeEvent` y `EntityChangeBlockEvent` en MONITOR para soltar lo que había encima, un tick después si el bloque ya no sostiene.

- [ ] **Step 1: comprobar en el banco 26.1.2, con un plugin de prueba,** que el pasajero de una `Interaction` se guarda y vuelve con ella. Si no,
  el dibujo se crea al cargar el chunk y no se guarda; se anota como `Ruling`. Pegar a una `Interaction` ya funciona así en `FurnitureListener`
  (`PrePlayerAttackEntityEvent`, sin `ignoreCancelled`).
- [ ] **Step 2: tests**
  - `.serveAndEat`: servir quita uno de la mano; comer da hambre, saturación, barras, efecto y colección una vez, y deja el plato vacío. Un plato sin recipiente desaparece.
  - `.sameAsFromTheHand`: hambre y saturación finales iguales a comerlo de la mano, con 0, 15 y 19 de comida.
  - `.fullPlayer`: sin hambre no come y se le dice; una limonada sí.
  - `.onlyOneGetsIt` (Review Focus 1): dos comen, o uno come y otro recoge, en el mismo tick: un plato, un resultado.
  - `.protectedLand` y `.trusted` (Review Focus 2). `.cancelledStays` (Review Focus 3).
  - `.halfGone` (Review Focus 4): sin pasajero, se repone; un dibujo suelto se borra; un PDC que no se entiende no se toca ni se come.
  - `.takeWithFullBag`: con la mochila llena cae al suelo, no se pierde.
  - `.supportGone`: roto, volado, empujado y quemado sueltan un ítem, y uno solo. `.limitPerChunk`. `.modes`: creativo, aventura y espectador.
  - `ServedListenerTest.standingStillEats`: de pie con un plato en la mano y mirando a un bloque, el evento no se toca. `.notOnStationsOrCrops`.
- [ ] **Step 3:** → FAIL. **Step 4:** implementar. **Step 5:** → PASS.
- [ ] **Step 6:** `RecipeMenu` dice en el plato «Agachado y clic derecho sobre una mesa: servirlo»; test en `BookMenusTest`.
- [ ] **Step 7:** commit `feat(cooking): servir platos, comer de la mesa y recogerlos`.

### Task 3: Estaciones, repaso final

**Files:** Modify: `tools/cooking/estaciones.py`, `station/StationDisplays.java`, `StationService`. Test: `StationDisplaysTest`, `StationServiceTest`.

- El primer resultado por recoger se ve encima, a la altura de cada estación (`StationKind.top()`): con su modelo servido si es un plato y tumbado si es una preparación.
- Arte: los lados del evaporador llevan una marca azul que no se entiende y pasa a ser un termómetro de sal; la mesa de preparación, la batidora, la tabla y el
  mortero comparten mueble y cada una estrena frente; traseras dibujadas; nada asoma del bloque por los lados, para poder ponerlas en fila.

- [ ] **Step 1: tests**
  - `StationDisplaysTest.showsWhatIsReady`: aparece al acabar una tanda, cambia al recoger la primera pila y se va al vaciar, al romper y al descargar el chunk.
  - `.oneAtMost`: diez refrescos seguidos dejan una entidad. `.notSaved`: no es persistente.
  - `ServedArtTest.stationsStayInTheirBlock`: x y z entre 0 y 16, salvo el tirador del refrigerador.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar y dibujar. **Step 4:** → PASS; enviar la lámina nueva a Sack, sin esperar.
- [ ] **Step 5:** commit `feat(cooking): las estaciones enseñan lo que está listo`.

### Task 4: `vanilla-foods`

**Files:** Create: `item/VanillaFoods.java`. Modify: `CookingPlugin`, `ServerRecipes`, `config.yml`, `VanillaGuard`. Test: `VanillaFoodsTest`, `GainCheckTest`.

**Interfaces — Produces:** `VanillaFoods(Table)`: `apply(boolean hard)`, `close()`. `Table`: `take(NamespacedKey) -> Recipe` (la quita y la devuelve), `put(Recipe)`, `exchange(ItemRef from, ItemRef to)`.

- [ ] **Step 1: tests**
  - `.hardRemovesThree`: `minecraft:bread`, `cake` y `cookie` fuera, y tres cambios uno a uno dentro; `pumpkin_pie` sigue.
  - `.backAndForth` (Review Focus 5): `hard` dos veces, reload del servidor en medio, `keep` y cerrar: las tres recetas originales, una vez cada una.
  - `.alreadyGone`: si otro plugin ya quitó una, no falla ni la devuelve al cerrar.
  - `.unknownValue`: `vanilla-foods: fuerte` se trata como `keep` y sale en `/rpgcooking validate`.
  - `GainCheckTest.exchangeGivesNothing`: ninguna vuelta con los tres cambios devuelve más de lo que gasta.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): vanilla-foods para quitar los atajos de Minecraft`.

### Task 5: Pulido de lo pendiente

**Files:** Modify: `NutritionService`, `ExtrasNeeds`, `NutrientTable`, `StationService`, `CropService`, `ContentRegistry`, `CookingPlugin`, `lang/`. Test: los de cada clase.

- [ ] **Step 1: tests, uno por arreglo**
  - `NutritionServiceTest.staminaWithoutThirst`: con Extras y la sed apagada, la limonada da stamina y llena la barra propia.
  - `.thirstSwitchedOn`: encender o apagar la sed de Extras se nota con `/rpgcooking reload`, sin reiniciar, y nadie pierde su barra propia.
  - `.countsLikeTheMenu`: los avisos cuentan los platos que existen, como la colección.
  - `NutrientTableTest.writtenHydration`: `nutrition:` y `hydration:` en el mismo plato valen los dos.
  - `StationServiceTest.worldUnloaded` y `CropServiceTest.worldUnloaded`: al descargar un mundo se guardan y se sueltan sus chunks, y volver a cargarlo los encuentra.
  - `ContentRegistryTest.missingTagIsReported`: a un `_tags.yml` editado que no tiene `compostable` se le avisa en `validate`, y mientras tanto vale la del jar.
  - El texto de perfil ilegible pasa a «Está dañada o es de una versión más nueva. Avisa a un administrador».
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `fix(cooking): pendientes de la 0.2.0 y la 0.3.0`.

### Task 6: Banco, cliente y documentos

**Files:** Create: `docs/cooking/QA-0.4.0.md`. Modify: versión en `build.gradle.kts`, `plugin.yml` y `PluginFileTest`; `scripts/` del banco.

- [ ] **Step 1:** jar de desarrollo a los bancos 26.1.2 y 26.3, sobre los mundos de la 0.3.0. Esperado: sin errores, y estaciones, cultivos y perfiles siguen.
- [ ] **Step 2:** bots, a la vez: servir, comer y recoger los 31 platos; dos bots al mismo plato, 50 veces, contando ítems antes y después; WorldGuard con `anyone` y con `trusted`; reinicio y `docker kill` con platos servidos; romper, volar y empujar la mesa.
- [ ] **Step 3:** `hard`: el pan de trigo no sale en mesa ni crafteador; la hogaza se cambia; `/minecraft:reload`; volver a `keep`.
- [ ] **Step 4:** los arreglos de la tarea 5 con Extras: sed apagada, encendida y reload.
- [ ] **Step 5:** carga: 500 platos servidos en 16 chunks y 300 estaciones con resultado encima. Límite: +0,2 ms de media por tick medidos directamente, y FPS del cliente anotados con y sin ellos.
- [ ] **Step 6:** cliente 26.3: una mesa con los 31 platos, los vacíos, una losa, las 15 estaciones con y sin resultado, y todo sin el paquete.
- [ ] **Step 7:** QA y memoria al día. Commit `docs(cooking): QA de la 0.4.0`.
- [ ] **Step 8:** revisión final de la rama por un revisor aparte, y una sola pasada de correcciones.

---

## Después de este plan

La 0.5.0 trae el resto de cultivos y platos, los banquetes con porciones y la conservación. Antes hay que resolver dónde se dibujan los cultivos que faltan: quedan
6 estados de hilo libres.
