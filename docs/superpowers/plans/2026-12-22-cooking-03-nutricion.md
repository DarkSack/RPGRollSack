# RPGRoll Cooking 0.3.0 (nutrición, variedad y efectos): plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Lo que se come importa: cada plato alimenta según de qué está hecho, comer variado da ventajas suaves, los platos dan un
efecto propio, y todo se ve en menús dibujados. Nadie es castigado por comer siempre lo mismo.

**Architecture:** El aporte de un plato se calcula de sus materias primas, siguiendo la receta hasta lo crudo. Las reglas
(barras, racha, descubrimientos) son Java puro. El perfil vive en el PDC del jugador, junto a su inventario. Un solo servicio
aplica atributos y efectos, con una clave propia por atributo. Extras y Effects se usan a través de una clase puente cada uno.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.16, JUnit 5.11.4 y Mockito 5.15.2. `compileOnly` de `:extras` y `:effects`.
Arte: Python con Pillow.

**Spec:** `docs/superpowers/specs/2026-12-21-cooking-design.md`, §7.2, §7.3, §7.4, §11 y §15.

## Alcance

Entra: cinco nutrientes y la hidratación, sus ventajas, la racha, la colección con medios corazones, ocho efectos repartidos entre los
31 platos, sed y stamina con Extras, tres menús nuevos y el principal rehecho con cinco botones.

**No entra:** banquetes y conservación (0.5.0); calidad y experiencia culinaria (0.6.0), así que la racha solo alarga efectos; maná
y poder mágico (0.5.0, con los alimentos RPG, porque ningún plato de esta tanda es mágico); resistencia al frío y al calor de Extras,
que no ofrece cómo cambiarla desde fuera; PlaceholderAPI (0.8.0). `vanilla-foods: hard` (§4.6) no tenía versión asignada: se
propone para la 0.4.0. No es una versión para vender.

## Decisiones tomadas al planear [Claude]

1. **El perfil va en el PDC del jugador, no en SQLite o MySQL.** Se aparta del §8 del diseño. Paper lo guarda en el mismo archivo que
   el inventario: tras un corte, comida y perfil vuelven juntos y nada se duplica. Sin hilos ni migraciones. Cuesta: el perfil no
   se comparte entre servidores de una red. Si la 0.6.0 necesita base de datos por la maestría, se pasa al entrar cada jugador.
2. **Un solo motor de efectos, el de Cooking.** Se aparta del §7.4: `EffectsAPI.apply` no admite duración, y la racha la cambia.
   Un efecto propio funciona igual con y sin Effects. Quien tenga Effects puede añadir en `effects.yml` un `rpgeffects: <id>`, que
   se aplica además. Cuesta: los efectos de Cooking no salen en `/rpgeffects list`.
3. **El aporte no se escribe en el ítem.** Se ve en el libro, en la receta y en el menú. En el ítem separaría las pilas de comida cada
   vez que cambie una cifra del YAML.
4. **Las barras bajan con el esfuerzo,** contado con `EntityExhaustionEvent`. Quieto o desconectado no bajan.
5. **La hidratación sin Extras es una sexta barra** y cuenta para «equilibrada». Con Extras se lee y se sube su sed, y no hay sexta.
6. **Las bebidas se pueden tomar sin hambre** (`canAlwaysEat`); si no, con la barra llena no se podría quitar la sed.
   Las bebidas hechas antes siguen valiendo, pero no se apilan con las nuevas.
7. **La vida extra es un modificador temporal.** Quitar el plugin no deja corazones colgados. Minecraft recorta la vida al entrar, antes de
   que se ponga el modificador, así que el perfil guarda la vida al salir y la repone, sin pasar del máximo.

## Reglas y cifras (punto de partida del balance)

- Barras de 0 a 100: `protein`, `carbs`, `fat`, `fruit`, `vegetable` (y `hydration` sin Extras). Se empieza con 30 en todas.
- **Bajan:** 0,5 en cada barra por cada 4 puntos de agotamiento, que es lo que cuesta un punto de comida.
- **Suben:** `total = 3 × (hambre + saturación)` del plato, repartido según el peso de sus materias primas. Con hambre 10 y
  saturación 6 son 48 puntos, y gastar esa comida cuesta 40 entre las cinco: comiendo variado se sube poco a poco.
- Comida de Minecraft: `2 × hambre`, con el reparto escrito en `nutrition.yml`. Alimenta, pero sola no mantiene las barras altas.
- Hidratación: bebida 30, sopa o guiso 15, botella de agua 30 (esta, solo sin Extras; con él ya la suma Extras).
- **Equilibrada** (todas ≥ 40): la vida que da estar saciado, ×1,15, y 10 % menos de agotamiento.
- **Excelente** (todas ≥ 75): además, +5 % de velocidad de minado y de ataque.
- **Baja** (alguna < 15): nada de fábrica. Con `penalties: true`, −5 % de velocidad de minado y de ataque.
- **Racha:** platos de Cooking distintos entre los últimos 20. Con 8, 12 y 16, los efectos duran +10, +20 y +30 %.
- **Colección:** 10, 25, 45 y 70 platos probados dan 1 punto de vida cada uno. En esta versión hay 31 platos: se alcanzan dos.
- Un efecto de comida y uno de bebida a la vez. El nuevo reemplaza al de su grupo. Morir o beber leche los quita; las barras siguen.

| Efecto | Qué hace | Dura | Lo dan |
|---|---|---|---|
| `morning` Buen comienzo | +8 % de minado | 4 min | huevos fritos y revueltos, tostada, panqueques |
| `homely` Calor de hogar | inmune a congelarse, 5 % menos de agotamiento | 6 min | las cinco sopas, los dos guisos, frijoles |
| `brawny` Brío | +5 % de daño de ataque | 4 min | filete asado, pollo rostizado, brochetas |
| `spicy` Picante | resistencia al fuego | 45 s | tacos, quesadillas, chilaquiles |
| `tide` Marea | respiración acuática | 90 s | pescado a la parrilla (la sopa de pescado da `homely`) |
| `sweet` Dulzor | +6 % de velocidad al andar | 2 min | galletas, pastel, brownies, pan dulce, churros, las dos frutas |
| `refreshed` Refrescado (bebida) | 10 % menos de agotamiento; con Extras, +20 de stamina | 3 min | limonada, jugos, batidos, agua de frutas |
| `cozy` Reconfortado (bebida) | inmune a congelarse, +4 % de velocidad al andar | 4 min | chocolate caliente |

Reparto de materias primas (peso por unidad; se normaliza al 100 % del plato): carnes y pescados `protein 3, fat 1`; huevo
`protein 2, fat 1`; leche (medida) `protein 1, fat 1`; trigo, maíz y papa `carbs 2`; frijol `protein 1, carbs 1`; azúcar y miel
`carbs 1`; aceituna `fat 1`; cacao `fat 1, carbs 0.5`; frutas `fruit 2`; vegetales y hongos `vegetable 2`; cebolla, ajo y chile
`vegetable 1`; hierbas y especias `vegetable 0.25`; sal, hielo, hueso, agua, calcita y subproductos, 0.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-cooking`, rama `cooking-nutricion` desde `main` (ba636afd). En `E:\Dev\RPGRoll` no se toca código.
- `:cooking`, versión `0.3.0`. `:common`, `:extras`, `:effects` y los demás no se tocan. Nunca `compileOnly(project(":core"))`.
- Extras y Effects son `softdepend`. Cada puente en su clase, y quien pregunta si el plugin está es otra clase.
- **Todo menú sale con su fondo dibujado en la misma tarea que lo estrena;** `MenuArtTest` lo comprueba.
- Todo se alcanza con clics desde `/cocina`. Solo Java.
- Un mundo y un jugador de la 0.2.0 abren sin migrar nada. Los platos ya cocinados valen igual.
- Un modificador por atributo y motivo, con clave `rpgroll_cooking:…`, siempre temporal. Poner dos veces no suma dos veces.
- Textos en `lang/` es, en y pt_BR. Comentarios en español. Arte y nombres originales.
- `./gradlew :cooking:test --offline` sin preguntar. **La aprobación de este plan cubre los commits locales y el jar de desarrollo para los bancos.**
  Push, unión a main, tienda y producción se piden aparte.
- Un solo cliente de Minecraft a la vez entre todas las sesiones; al acabar se deja en el menú principal.

## Review Focus

1. **Comida cancelada por otro plugin, o soltada a medias:** no suma nada. Test en la tarea 4.
2. **Salir y entrar, morir, cambiar de mundo o recargar el plugin muchas veces:** la vida máxima y las velocidades quedan iguales, y nadie
   gana ni pierde vida. Tests en la 4 y prueba en la 7.
3. **El servidor se apaga en seco tras comer:** al volver, o se comió y contó, o ninguna de las dos. Prueba en la 7.
4. **Un plato o efecto borrado del YAML que sigue en el perfil de un jugador:** se ignora, no se pierde el resto ni falla el menú. Tests en la 3, la 5 y la 6.
5. **Un perfil que no se entiende (versión futura o bytes rotos):** se juega sin ventajas y no se sobrescribe. Test en la 3.

## Archivos

```text
cooking/src/main/java/com/sack/rpgroll/cooking/
  nutrition/   Nutrient Nutrients NutritionRules NutrientTable Profile ProfileCodec
               FoodEffect NutritionService NutritionListener ExtrasNeeds EffectsBridge
  gui/         NutritionMenu HistoryMenu CollectionMenu; cambian HubMenu, RecipeMenu, CookingServices y CookingCommand
  model/ CookItem (effect, hydration, stamina, nutrition); registry/ ContentParser y ContentRegistry; item/ Edible; CookingPlugin
cooking/src/main/resources/
  nutrition.yml, effects.yml, foods/*.yml (campo effect), lang/, plugin.yml, command-words.yml, resourcepack/…/menus
tools/cooking/  contenido.py, menus.py
```

---

### Task 1: Reglas y aporte de cada plato

**Files:** Create: `nutrition/{Nutrient,Nutrients,NutritionRules,NutrientTable}.java`, `nutrition.yml`. Modify: `Kitchen`, `ContentRegistry`, `CookingPlugin` (copiar el archivo). Test: `NutrientsTest`, `NutrientTableTest`. Sin Bukkit salvo leer YAML.

**Interfaces — Produces:**
- `enum Nutrient { PROTEIN, CARBS, FAT, FRUIT, VEGETABLE, HYDRATION }`.
- `Nutrients` inmutable: `get(Nutrient)`, `plus(Nutrients)`, `minusEach(double, Set<Nutrient>)`, `clamped()` (0 a 100); `Nutrients.ZERO`.
- `NutritionRules(double start, double loss, double gain, double vanillaGain, int balanced, int excellent, int low, boolean penalties, List<Integer> streak, List<Integer> hearts, …)` y `static read(ConfigurationSection, Consumer<Problem>)`. Una cifra fuera de rango usa la de fábrica y sale en `/rpgcooking validate`.
- `Level { LOW, NORMAL, BALANCED, EXCELLENT }` y `NutritionRules.level(Nutrients, boolean ownHydration) -> Level`.
- `NutrientTable(ContentRegistry, Effort, NutritionRules)`: `of(ItemRef) -> Nutrients`, `ZERO` si no alimenta. Recorre la receta como `Effort.raw`: con alternativas cuenta la primera, y lo que sobra de una receta no suma. `nutrition:` escrito en el plato manda.

- [ ] **Step 1: tests**
  - `NutrientTableTest.everyDishFeeds`: los 31 platos aportan más de 0 y ninguna cifra es negativa ni NaN.
  - `.followsTheChain`: el filete asado da sobre todo `PROTEIN`; la tostada, `CARBS`; la limonada, `FRUIT` y 30 de `HYDRATION`; los tacos, al menos tres nutrientes.
  - `.batchDoesNotMultiply`: una ración de una receta que da 3 aporta un tercio de lo que entra.
  - `.writtenWins` y `.vanillaFood` (manzana: `FRUIT`, 2 × 4; piedra: `ZERO`).
  - `.everyRawIngredientIsListed`: toda materia prima de una receta incluida tiene su peso en `nutrition.yml`, aunque sea 0.
  - `NutrientsTest.levels`: 39,9 / 40 / 74,9 / 75 en los límites, y una sola barra baja basta para no ser «equilibrada». Con hidratación propia, esta cuenta.
  - `.mealPaysForItself`: el total de un plato supera lo que cuesta gastar su hambre y saturación; el de un pan de Minecraft, no.
- [ ] **Step 2:** `./gradlew :cooking:test --offline` → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): cada plato alimenta según lo que lleva`.

### Task 2: Efectos en YAML

**Files:** Create: `nutrition/FoodEffect.java`, `effects.yml`. Modify: `CookItem`, `ContentParser`, `ContentRegistry`, `foods/*.yml`, `tools/cooking/contenido.py`, `lang/`. Test: `FoodEffectTest`; amplían `BundledContentTest` y `LangKeysTest`.

**Interfaces — Produces:**
- `record FoodEffect(String id, Map<String,String> names, int ticks, Map<String,Double> attributes, List<Potion> potions, double exhaustion, boolean freezeProof, double stamina, String rpgeffects)`. `attributes`: solo `mining_speed`, `attack_speed`, `attack_damage` y `movement_speed`, como fracción entre −0,5 y 0,5.
- `CookItem` gana `effect` (id o null), `hydration`, `nutrition` (o null). El grupo comida o bebida sale de `ItemKind`.
- `ContentRegistry.effects()`, `effect(String)`. Problemas nuevos: `effect` (no existe) y `effect_value`. Un efecto mal escrito se omite y su plato sigue alimentando.

- [ ] **Step 1: tests**
  - `BundledContentTest.effects`: 8 efectos, 0 problemas, los 31 platos con un efecto que existe y ninguno sin usar.
  - `FoodEffectTest.badOneIsSkipped`: atributo desconocido, 0,9 de velocidad, poción inexistente y 0 ticks dan su problema; los demás cargan.
  - `.unknownEffectKeepsTheDish`.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): efectos de los platos en YAML`.

### Task 3: Perfil del jugador

**Files:** Create: `nutrition/{Profile,ProfileCodec}.java`. Test: `ProfileTest`, `ProfileCodecTest`. Sin Bukkit.

**Interfaces — Produces:**
- `Profile`: `Nutrients bars`; `List<String> recent` (hasta 20, el último al final); `Set<String> tried`; `Active food, drink` (`record Active(String effect, int ticksLeft)`); `double exhaustion`; `double health` (−1 = nada guardado); `boolean locked`.
- `eat(String dish, Nutrients, NutritionRules) -> Eaten(boolean first, int streak, int hearts)`; `spend(double exhaustion, NutritionRules, boolean ownHydration) -> boolean` (si cambió alguna barra); `streak()`; `durationFactor(NutritionRules)`; `hearts(NutritionRules, Predicate<String> exists)`.
- `ProfileCodec.write(Profile) -> byte[]`, `read(byte[]) -> Profile`: versión 1 en el primer byte; lo que no se entiende da un perfil bloqueado, que no se guarda.

- [ ] **Step 1: tests**
  - `ProfileTest.streakCountsDistinct`: 20 veces lo mismo da 1; 8 distintos, +10 %; el número 21 empuja al primero.
  - `.repeatingNeverSubtracts`: comer lo mismo no baja barras, racha de otros platos dentro de los 20 ni colección.
  - `.spendIsProportional`: gastar 4 de una vez o en 40 trozos de 0,1 baja lo mismo (±1e-6); con 0 no baja más.
  - `.heartsAtMilestones`: 9 → 0, 10 → 1, 25 → 2. `.removedDishDoesNotCount` (Review Focus 4): un plato borrado no da corazones, pero sigue en el perfil por si vuelve.
  - `ProfileCodecTest.roundTrip` con 70 platos probados; `.garbageLocks` (Review Focus 5) con bytes cortados y versión 9; `.size`: menos de 4 KB.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): perfil de nutrición con racha y colección`.

### Task 4: Comer, gastar y sentir los efectos

**Files:** Create: `nutrition/{NutritionService,NutritionListener,ExtrasNeeds,EffectsBridge}.java`. Modify: `Edible`, `CookingPlugin`, `plugin.yml`, `build.gradle.kts`. Test: `NutritionServiceTest`, `NutritionListenerTest`; doble `Diner` (jugador con atributos y PDC de verdad en memoria).

**Interfaces — Produces:**
- `NutritionService`: `join(Player)`, `quit(Player)`, `eat(Player, ItemStack)`, `spend(Player, float)`, `tick()` cada 20 ticks (baja los efectos y reaplica si cambia el nivel), `clear(Player)`, `view(Player) -> View`, `reload()`, `close()`.
- `interface Needs { double thirst(Player); void drink(Player, double); void stamina(Player, double); }`; `ExtrasNeeds` lo cumple con `ExtrasAPI.get().needs()`. Sin Extras es null y se usa la barra propia.
- Claves de atributo: `nutrition_level`, `effect_food`, `effect_drink`, `discoveries`. Quitar y poner, nunca sumar.

Escucha: `PlayerItemConsumeEvent` (MONITOR, sin cancelados; también la botella de agua y el cubo de leche), `EntityExhaustionEvent` (HIGH rebaja, MONITOR cuenta), `EntityRegainHealthEvent` con motivo `SATIATED`, daño por congelación, muerte, reaparición, cambio de mundo, entrar y salir. En creativo y espectador no se gasta, pero sí se descubre.

El perfil se escribe en el PDC en el mismo evento de comer, y una vez por minuto si solo cambió el gasto. Al apagar o recargar, se escribe y se quitan los modificadores; al recargar se ponen de nuevo a los conectados.

- [ ] **Step 1: tests**
  - `NutritionServiceTest.eating`: un taco sube sus barras, entra en recientes y colección, y deja `spicy` activo; queda escrito en el PDC antes de volver.
  - `NutritionListenerTest.cancelledDoesNothing` (Review Focus 1).
  - `.oneEffectPerGroup`: filete y luego galleta deja `sweet` y ningún modificador de `brawny`; una limonada no quita `sweet`.
  - `.applyTwiceIsOnce` (Review Focus 2): entrar, recargar y reaparecer diez veces deja un modificador por clave y la misma vida máxima.
  - `.healthSurvivesRejoin` (Review Focus 2): con 22 de vida y máximo 22, salir y entrar da 22; si el máximo bajó a 20, da 20; quien salió con 5 sigue con 5; quien murió no recupera la de antes.
  - `.balancedSavesHunger`: con todo a 50 el agotamiento baja un 10 %; con `penalties` apagado y todo a 0 no hay ningún modificador.
  - `.milkClears` y `.deathClears`: se van los efectos y siguen barras, racha y corazones.
  - `.withExtras`: beber sube la sed de Extras una vez y no hay barra propia; `.withoutExtras`: la sube la propia. `.waterBottleIsNotCountedTwice`.
  - `.potionOfOthersStays`: con resistencia al fuego de 8 minutos de una poción, un taco no la acorta ni la quita al acabar.
  - `.failureKeepsTheMeal`: si Extras o Effects lanzan un error, se registra una vez y el plato alimenta igual.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): comer cuenta: barras, ventajas y efectos`.

### Task 5: Menús, dibujados

**Files:** Create: `gui/{NutritionMenu,HistoryMenu,CollectionMenu}.java`. Modify: `HubMenu`, `RecipeMenu`, `CookingServices`, `CookingCommand` (`nutrition`), `command-words.yml`, `tools/cooking/menus.py`, `lang/`. Test: `NutritionMenusTest`; amplían `MenuArtTest`, `CookingCommandTest` y `BookMenusTest`.

| Fondo | Filas | Contenido | Botones dibujados | Huecos |
|---|---|---|---|---|
| `nutrition` | 6 | filas 0 a 4, un nutriente por fila: casilla 0 su icono y 1–6 la barra | 45 volver, 47 historial, 51 colección | 8 estado, 17 racha, 26 hidratación, 35 efecto de comida, 44 efecto de bebida |
| `history` | 4 | 0–26: los últimos 20 platos, el más nuevo primero | 31 volver | 29 racha |
| `collection` | 6 | 0–44: los platos; el que falta sale en sombra con «sin probar» | 49 volver | 45, 53 páginas; 47 próximo medio corazón |
| `hub` | 3 | 9 libro, 11 puedo hacer, 13 cultivos, 15 nutrición, 17 administración o comidas | 9, 11, 13, 15 | 17 |

- La barra son seis piezas con cinco modelos por color (vacía, un cuarto, medio, tres cuartos y llena): 24 pasos. Sin el paquete, paneles de cristal de color y gris. El número exacto sale al pasar el ratón.
- Fondos nuevos con el estilo «campo» aprobado: una mesa puesta con un plato dividido para `nutrition`, un cuaderno para `history` y una alacena con estantes para `collection`.
- `RecipeMenu`: el plato dice lo que aporta, su efecto y cuánto dura para ese jugador.
- `NutritionMenu` se actualiza cada segundo y dice en una línea qué falta para el nivel siguiente («Te falta: frutas») y qué platos ya probados lo dan.

- [ ] **Step 1: tests**
  - `NutritionMenusTest.barMatchesTheNumber`: 0, 1, 50, 99 y 100 dibujan 0, 1, 12, 23 y 24 pasos.
  - `.saysWhatIsMissing`; `.removedDishIsSkipped` (Review Focus 4): historial y colección abren con un id que ya no existe.
  - `.nothingCanBeTaken`: clic, mayúsculas, número y arrastrar no mueven ningún ítem.
  - `.lockedProfile`: el menú lo dice y no enseña cifras falsas.
  - `MenuArtTest`: los tres menús y el nuevo `hub` coinciden con su dibujo, y hay 25 modelos de barra (cinco colores por cinco pasos); la hidratación va en su casilla, con número.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar y dibujar. **Step 4:** → PASS; ver las previas y **enviárselas a Sack**, sin esperar.
- [ ] **Step 5:** commit `feat(cooking): menús de nutrición, historial y colección dibujados`.

### Task 6: Administración y recarga

**Files:** Modify: `CookingCommand`, `AdminMenu` o `ProblemsMenu` (problemas nuevos), `CookingPlugin.reload`. Test: `CookingCommandTest`, `KitchenHolderTest`.

- [ ] **Step 1: tests**
  - `.resetClearsAPlayer`: `/rpgcooking resetnutrition <jugador>` (`rpgcooking.admin`) deja el perfil de fábrica y quita sus modificadores; también es la salida para un perfil bloqueado.
  - `.reloadKeepsProfiles`: con un `nutrition.yml` ilegible sigue la tabla anterior; con uno bueno, las cifras cambian al momento y los conectados conservan sus barras.
  - `.effectRemovedWhileActive` (Review Focus 4): al recargar sin ese efecto, se quita su modificador.
- [ ] **Step 2:** → FAIL. **Step 3:** implementar. **Step 4:** → PASS.
- [ ] **Step 5:** commit `feat(cooking): recargar y reiniciar la nutrición`.

### Task 7: Banco, cliente y documentos

**Files:** Create: `docs/cooking/QA-0.3.0.md`. Modify: versión en `build.gradle.kts`, `plugin.yml` y `PluginFileTest`; `scripts/` del banco.

- [ ] **Step 1:** jar de desarrollo a los bancos 26.1.2 y 26.3, sobre los mundos de la 0.2.0. Esperado: sin errores, y estaciones, cultivos y platos guardados siguen.
- [ ] **Step 2:** bots, a la vez: comer los 31 platos y leer su perfil; comida cancelada por otro plugin; morir; diez entradas y salidas con vida extra; correr y picar hasta bajar las barras; `docker kill` justo después de comer (Review Focus 3).
- [ ] **Step 3:** el mismo recorrido con Extras y Effects instalados y sin ellos: la sed sube una sola vez, la stamina sube y no hay errores al arrancar en ninguno.
- [ ] **Step 4:** carga: 50 bots corriendo un minuto con el plugin y otro con la nutrición sin escuchar. Límite: +0,2 ms de media por tick. Si el equipo no da para 50 bots, 20 y anotarlo.
- [ ] **Step 5:** cliente 26.3: los cuatro menús con barras vacías, medias y llenas, la receta con su aporte, el aviso de efecto, beber sin hambre y los corazones extra al volver a entrar.
- [ ] **Step 6:** QA y memoria al día. Commit `docs(cooking): QA de la 0.3.0`.
- [ ] **Step 7:** revisión final de la rama por un revisor aparte, y una sola pasada de correcciones.

---

## Después de este plan

La 0.4.0 cierra la primera tanda: platos servidos y estaciones en 3D definitivo, pulido y, si Sack lo aprueba, `vanilla-foods: hard`.
