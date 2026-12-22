# RPGRoll Traders — fase 7 (0.6): objetos, modelos y todos los menús — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Estado:** aprobado por Sack el 2026-12-20 para programar las tareas 1 a 6, 8 y 9, con todos los menús dibujados. El
jar, el banco y el cliente (tareas 7 y 10) piden otro OK.

**Goal:** El jugador tiene catálogo, comparador, historial, desbloqueados y diálogo, objetos propios (monedas, bolsa, cupón, sello,
mapa, contrato en papel) y dos bloques (tablero y campamento); el admin crea y vigila comerciantes sin abrir un archivo.

**Architecture:** Los objetos son datos de `items.yml` con una marca en el ítem; se registran en `Things` con el tipo `traders`, así
que los intercambios y los contratos ya saben cobrarlos y darlos. Los bloques son vanilla, apuntados en el PDC del chunk. Los
menús leen lo que ya existe (reputación, diario, ofertas): no hay tablas nuevas. El editor cambia el YAML y recarga.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.14, JUnit 5.11.4 + Mockito 5.15.2. Skill `minecraft-models` para los
goblins; `tools/traders/*.py` para los dibujos.

**Spec:** `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md`, §8, §11, §14 y §19.

## Decisiones tomadas al planear [Claude] — para que Sack las apruebe

1. **Dos entregas.** La 0.6.0 lleva lo que ve el jugador (tareas 1 a 6). La 0.6.1, el editor y el monitor de admin (tareas 8 y
   9). Cada una con su banco (tareas 7 y 10) y su OK. Juntas serían once menús y demasiado que revisar de una vez.
2. **Sin prueba de Bedrock.** El 2026-11-16 dejaste Sackito solo en Java. Los menús siguen usando solo clic izquierdo, pero no se
   hace el cuerpo alternativo para Bedrock ni se prueba.
3. **A la fase 8**, con los puestos de jugadores, que son los que los usan: puesto comercial, cofre comercial, licencia y la
   reputación que se pierde por romper un cofre ajeno. Un comerciante fijo ya se pone con `/rpgtraders spawn`.
4. **A la fase 9**, con su comerciante: las skins de los oficios (cada una pide subir una imagen a MineSkin, y eso necesita tu OK)
   y los modelos del coleccionista, el mercader de las profundidades y el del vacío. El ítem de invocación ya funciona con cualquier
   objeto, también con uno de `items.yml`; el primero de fábrica llega con el coleccionista.
5. **Sin insignia de reputación.** El nivel ya se ve en la tienda, en el menú de reputación y en el catálogo.
6. **Sin `gui.yml`.** Los botones van pintados en el fondo: moverlos en un archivo los separaría del dibujo. El texto se cambia en
   `lang/` y el dibujo con `menus.pack`.
7. **El diálogo no se mete delante de la tienda.** Es un botón «Hablar», solo si el comerciante tiene `talk:` en su archivo. La
   tienda sigue a un clic.
8. **Descubrir un comerciante es haber entrado a su tienda.** Ya se guarda con la reputación; sirve para los jugadores de ahora.
9. **El mapa comercial es una brújula** que apunta al comerciante raro más cercano en ese mundo. Se gasta al usarla, y no se gasta
   si no hay ninguno.
10. **El cupón rebaja una compra entera** (hasta 64 unidades) y se suma a los demás descuentos, sin pasar de `max-discount` (40 %).
    Se elige en la confirmación, donde ya se ve el precio final.
11. **El sello se lleva encima, no se gasta**: abre los intercambios que lo pidan. Se puede prestar a otro jugador.
12. **Las monedas solo van en un sentido**: se ganan vendiendo a los goblins nuevos y la herrera las cambia por saldo (1, 10 y 100).
    Nadie vende monedas por saldo, así que no hay vuelta con ganancia. Sin Economy siguen sirviendo para pagar a los goblins.
13. **Hay un bloque por tablero** (`tablero_campo`, `tablero_mina`), cada uno con su receta. «El de su zona» sería adivinar.
14. **Quitar un comerciante desde el editor lo apaga** (`enabled: false`), no borra su archivo: se puede deshacer, y un archivo de
    fábrica borrado volvería solo al reiniciar.
15. **Las horas pasan a ser cuentas atrás** («en 3 h 20 min»). El servidor no sabe la zona horaria del jugador.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nunca en `E:\Dev\RPGRoll`. Sin subagentes.
- `:traders` pasa a `version = "0.6.0"` en la tarea 6 y a `"0.6.1"` en la 9 (`build.gradle.kts` y `plugin.yml`). Ningún otro módulo
  se toca.
- Sin migración: la base sigue en la v5. Los YAML de la 0.5.0 siguen valiendo sin tocarlos.
- Todo lo ajustable, en YAML. Solo clic izquierdo en los menús. Textos en `lang/` es, en y pt_BR. Comentarios en español.
- Cada menú nuevo lleva su fondo: entrada en `MENUS` (`tools/traders/menus.py`), su `ID` y su línea en `MenuArtTest` y en
  `LeftClickOnlyTest`. Mirar la vista previa antes de dar la tarea por hecha.
- `./gradlew :traders:test --offline` sin preguntar. Jar, push, merge, tienda, servidor y cliente: cada uno con el OK de Sack.
- `git add` solo de los archivos de la tarea, sin `--force`. Sin líneas de atribución.

## Review Focus

1. **Un objeto propio usado como su material**: una moneda de oro que se funde en lingote, arde de combustible o paga un precio en
   pepitas. No vale de nada fuera de Traders. Tests en la tarea 3.
2. **Cambiar el nombre, el material o el modelo en `items.yml` con monedas ya repartidas**: las viejas siguen pagando. Tests en la 3.
3. **Cupón con doble clic, con el precio cambiado o con el pago fallido**: ni se pierde ni rebaja dos veces. Tests en la 3.
4. **Un atril normal donde antes hubo un tablero** (WorldEdit, plugin quitado un tiempo, objeto borrado del YAML): es un atril
   normal. Tests en la 4.
5. **Un valor mal escrito en el editor, o un archivo que alguien dejó roto a mano**: no se guarda nada, se dice qué falla y el
   comerciante sigue como estaba. Tests en la 8.

---

Las rutas de Java cuelgan de `traders/src/main/java/com/sack/rpgroll/traders/` (o su par en `test/`) y los recursos, de
`traders/src/main/resources/`, en todo el plan.

## Primera entrega: 0.6.0

### Task 1: Historial en cofre, buzón con su contenido y cuentas atrás

**Files:**
- Create: `gui/HistoryMenu.java`
- Modify: `gui/{MenuIcons,HubMenu,MailboxMenu,ShopMenu,BoardMenu,ContractIcons,TradersServices}.java`, `TradersPlugin.java`
  (`Menus.history`), `lang/*.yml`, `tools/traders/menus.py`
- Test: `gui/{HistoryMenuTest,MailboxMenuTest,MenuIconsTest,BoardMenuTest,MenuArtTest,LeftClickOnlyTest}.java`

**Interfaces (Produces):**

```java
HistoryMenu(Player viewer, TradersServices s, UUID of)      // ID "history", 6 filas: 0–44 operaciones, BACK 49
static String MenuIcons.span(Duration d)                    // "2 d 4 h", "3 h 20 min", "5 min", "<1 min"; redondea hacia arriba
static String MenuIcons.until(Instant when)                 // span desde ahora; sustituye a time()
static List<ItemStack> TradersServices.stacks(byte[] bytes) // vacía si no se pueden leer
// TradersServices gana ItemCodec codec
```

- [ ] **Step 1:** `MenuIconsTest`, que falla: 100 min → `1 h 40 min`; 26 h → `1 d 2 h`; 61 s → `2 min`; 20 s → `<1 min`; ya
  pasado → `<1 min`. Las unidades son iguales en los tres idiomas.
- [ ] **Step 2:** `HistoryMenuTest`, que falla. Una compra enseña el objeto recibido, con quién, cuánto se pagó y hace cuánto; una
  venta por dinero, el objeto entregado y lo cobrado; un encargo, el nombre del tablero y del encargo; un sorteo, «Volver a
  sortear». El estado sale traducido (`history.state.committed`…), nunca `COMMITTED`. Bytes que no se pueden leer → papel con el
  nombre. Comerciante borrado → su id. Sin operaciones → «Todavía no has comerciado».
- [ ] **Step 3:** `MailboxMenuTest`, que falla: un envío con 3 pilas usa la primera de icono y lista las tres con su cantidad; más
  de 8, las 8 primeras y «y {count} más»; solo dinero, como ahora.
- [ ] **Step 4:** `BoardMenuTest`, que falla: un encargo `ACTIVE` lleva brillo (`setEnchantmentGlintOverride(true)`); los demás, no.
- [ ] **Step 5:** FAIL → implementar. `HISTORY` del menú principal abre el cofre (45 últimas con `store.history(id, 45)`), y
  `/rpgtraders history` también. Los textos que decían «a las {time}» pasan a «en {time}» o «hace {time}». Fondo `history`.
- [ ] **Step 6:** `./gradlew :traders:test --offline` → PASS. Commit `traders: historial en cofre, buzón detallado y cuentas atrás`.

### Task 2: Catálogo, comparador, desbloqueados y diálogo

**Files:**
- Create: `gui/{CatalogMenu,OffersMenu,CompareMenu,UnlockedMenu,TalkMenu}.java`, `trade/PriceCompare.java`, `model/TalkDef.java`
- Modify: `reputation/ReputationService.java`, `model/TraderDef.java` y `registry/TraderParser.java` (`talk`),
  `gui/{HubMenu,ShopMenu,ConfirmMenu}.java`, `command/TradersCommand.java`, `command-words.yml`, `lang/*.yml`,
  `tools/traders/menus.py`
- Test: `trade/PriceCompareTest.java`, `gui/{CatalogMenuTest,CompareMenuTest,UnlockedMenuTest,TalkMenuTest}.java`,
  `reputation/ReputationServiceTest.java`, `registry/TraderParserTest.java`, `command/TradersCommandTest.java`

**Interfaces (Produces):**

```java
List<TraderDef> ReputationService.known(UUID player)        // a cuya tienda entró y siguen en el contenido, por nombre
record TalkDef(String ask, List<String> say)                // TraderDef gana List<TalkDef> talk, de 0 a 7
/** El mismo producto en varios comerciantes, el mejor trato primero. */
final class PriceCompare {
    record Row(TraderDef trader, OfferView offer, OptionalDouble perUnit)   // vacío = solo trueque
    static Optional<ItemRef> product(TradeDef)               // primer resultado si compra; primer costo si vende
    static List<Row> rows(ItemRef product, Direction, Collection<TraderDef>, Function<TraderDef, List<OfferView>> offers)
}
```

| Menú | Filas | Casillas |
|---|---|---|
| `CatalogMenu(Player, TradersServices, int page)`, `catalog` | 6 | comerciantes 0–44, flechas 45 y 53, `BACK` 49 |
| `OffersMenu(Player, TradersServices, TraderDef)`, `offers` | 6 | ofertas 0–44, `BACK` 49 |
| `CompareMenu(Player, TradersServices, ItemRef, Direction, Runnable back)`, `compare` | 6 | comerciantes 0–44, `BACK` 49 |
| `UnlockedMenu(Player, TradersServices, int page)`, `unlocked` | 6 | intercambios 0–44, flechas 45 y 53, `BACK` 49 |
| `TalkMenu(Player, TradersServices, TraderVisit)`, `talk` | 3 | `SPEAKER` 4, preguntas 10–16, `BACK` 22 |
| `HubMenu` gana | 3 | `CATALOG` 20, `UNLOCKED` 24 |
| `ShopMenu` gana | 6 | `TALK` 51, solo si tiene `talk` |
| `ConfirmMenu` gana | 3 | `COMPARE` 24 |

- [ ] **Step 1:** `ReputationServiceTest`, que falla: entrar a una tienda lo hace conocido aunque `daily-greeting` sea 0 (hoy no
  guarda la fila); entrar dos veces guarda una; la reputación ganada con un encargo, sin haber entrado, no lo hace
  conocido (manda `greetedDay`); un comerciante borrado no sale; una facción, tampoco.
- [ ] **Step 2:** `PriceCompareTest`, que falla. Comprando pan: 16 por 40 (2,50 la unidad) va antes que 8 por 24 (3,00). Vendiendo,
  el que más paga primero. Los trueques sin dinero, al final. Monedas distintas no se mezclan en el orden: van en grupos, primero
  la de por defecto. Lo agotado y lo bloqueado sale, detrás de lo disponible. `pan` y `item:pan` son productos distintos.
- [ ] **Step 3:** tests de los menús, en rojo. Catálogo: cada comerciante con su nivel de trato y «cerrado para ti» si es hostil;
  clic → `OffersMenu`, que enseña las ofertas de ahora sin existencias (en el mundo, cada ejemplar tiene las suyas) y no deja
  comprar: clic → `CompareMenu`. `COMPARE` vuelve a la misma confirmación, con presupuesto y reserva nuevos. Desbloqueados: los
  intercambios con `requires` de los comerciantes conocidos, también los de su rotación; en color los que ya puede y en gris los
  demás con lo que falta; un `UNLOCKABLE` sin cumplir no se nombra. Diálogo: clic en una pregunta → `SPEAKER` enseña una de sus
  respuestas, con `{player}` sustituido.
- [ ] **Step 4:** `TraderParserTest`, que falla: `talk` con `ask` vacío, sin `say` o con más de 7 preguntas → error que nombra el campo.

```yaml
talk:
  - ask: "¿De dónde sacas el mineral?"
    say: ["&7De donde no llega la luz, {player}.", "&7Si te lo digo, tengo que enterrarte."]
```

- [ ] **Step 5:** FAIL → implementar. `catalog` es subcomando de jugador (`catalogo`, `catalogo`). Cinco fondos y el de `hub` con
  seis placas; iconos nuevos `catalogo`, `desbloqueados`, `comparar` y `hablar` (este, suelto como `board`).
- [ ] **Step 6:** PASS. Commit `traders: catálogo, comparador, desbloqueados y diálogo`.

### Task 3: Objetos propios

**Files:**
- Create: `item/{OwnItems,OwnItemDef,OwnKind}.java`, `registry/OwnItemSettings.java`, `listener/{OwnItemListener,OwnItemGuard}.java`,
  `resources/items.yml`, `tools/traders/items.py`
- Modify: `item/ItemMatcher.java`, `model/Requirement.java`, `registry/TradeParser.java`, `trade/{TradeNeed,TradeEngine,TradeRequest,
  TradeTransactionService}.java`, `gui/{ConfirmMenu,MenuIcons,ContractMenu,TradersServices}.java`,
  `registry/ContractSettings.java` (`give-paper`), `spawn/TraderSpawnService.java`, `TradersPlugin.java`, `lang/*.yml`
- Test: `registry/OwnItemSettingsTest.java`, `item/{OwnItemsTest,ItemMatcherTest}.java`,
  `listener/{OwnItemListenerTest,OwnItemGuardTest}.java`, `trade/{TradeEngineTest,TradeTransactionServiceTest}.java`

**Interfaces (Produces):**

```java
enum OwnKind { PLAIN, BAG, COUPON, COMPASS, CATALOG, BOARD, CAMP }
record OwnItemDef(String id, OwnKind kind, Material material, String name, List<String> lore, double discount, int rolls,
                  List<Loot> loot, Set<String> rarities, String board, RecipeDef recipe)   // recipe null = sin receta
record Loot(ItemRef item, int min, int max, int weight)
record RecipeDef(List<String> shape, Map<Character, Material> keys, int amount)            // solo ingredientes vanilla
record OwnItemSettings(Map<String, OwnItemDef> items) { static OwnItemSettings parse(ConfigurationSection, Consumer<String> problems) }

final class OwnItems {                                       // marca: PDC rpgroll-traders:item = id
    static Optional<String> id(ItemStack)
    Optional<OwnItemDef> of(ItemStack);  Optional<ItemStack> create(String id);  Collection<String> ids()
    ItemStack paper(ContractDef);        static Optional<String> contract(ItemStack)   // id reservado "contrato"
    void recipes(Server)                 // quita las suyas y las vuelve a poner; clave rpgroll-traders:<id>
}
Things.give(plugin, "traders", own::ids, own::create)        // traders:moneda_cobre, también con /dar
// Requirement gana ItemRef item; TradeNeed.Kind gana ITEM; TradeEngine, BiPredicate<UUID, ItemRef> carries
// TradeRequest gana ItemRef coupon (null = sin cupón); ConfirmMenu gana COUPON 20; TradersServices gana OwnItems own
Customer TradersServices.customer(Player, TraderDef, ItemRef coupon)   // suma el descuento del cupón; null = como hoy
Optional<TraderInstance> TraderSpawnService.nearest(Location at, Set<String> rarities)     // de paso y en ese mundo
```

`items.yml` de fábrica:

```yaml
items:
  moneda_cobre: { kind: PLAIN, material: COPPER_NUGGET, name: "&6Moneda de cobre", lore: ["&7La herrera la cambia por 1."] }
  moneda_plata: { kind: PLAIN, material: IRON_NUGGET, name: "&fMoneda de plata", lore: ["&7La herrera la cambia por 10."] }
  moneda_oro: { kind: PLAIN, material: GOLD_NUGGET, name: "&eMoneda de oro", lore: ["&7La herrera la cambia por 100."] }
  sello_gremio: { kind: PLAIN, material: FLINT, name: "&2Sello del gremio", lore: ["&7Llévalo encima: abre tratos de los goblins."] }
  cupon: { kind: COUPON, material: PAPER, name: "&aCupón", discount: 0.20, lore: ["&7Se usa al confirmar una compra."] }
  mapa: { kind: COMPASS, material: COMPASS, name: "&dRumbo mercante", rarities: [rare, epic, legendary] }
  bolsa:
    kind: BAG
    material: RABBIT_HIDE
    name: "&6Bolsa de mercancía"
    rolls: 2
    loot:
      - { item: experience_bottle, min: 2, max: 4, weight: 40 }
      - { item: name_tag, min: 1, max: 1, weight: 20 }
      - { item: "traders:cupon", min: 1, max: 1, weight: 10 }
  catalogo:
    kind: CATALOG
    material: BOOK
    name: "&bCatálogo de comerciantes"
    recipe: { shape: ["TP", "PB"], keys: { T: INK_SAC, P: PAPER, B: BOOK } }
  # tablero_campo, tablero_mina y campamento: tarea 4
```

- [ ] **Step 1:** `OwnItemSettingsTest`, que falla. El de fábrica carga sin avisos. Se salta ese objeto, con su ruta en el aviso, y
  carga el resto: `kind` desconocido, material que no es un ítem, id fuera de `[a-z0-9_-]` o igual a `contrato`, `discount` fuera
  de (0, 1), `rolls` fuera de 1–9, `BAG` sin `loot`, `min > max`, `weight < 1`, `BOARD` sin `board`, receta con una letra sin
  ingrediente, filas de distinto largo o más de 3×3, `material` de `BOARD` o `CAMP` que no sea un bloque.
- [ ] **Step 2:** `ItemMatcherTest`, que falla. Una moneda cuenta como `traders:moneda_oro` por su marca, también con otro nombre,
  lore, material o modelo. No cuenta como `gold_nugget`, ni una pepita como moneda. `ItemMatcher.ref(moneda)` es
  `traders:moneda_oro`: así la búsqueda de arbitraje ve sus recetas.
- [ ] **Step 3:** `OwnItemGuardTest`, que falla. Con un objeto propio entre los ingredientes no sale ninguna receta en mesa
  (`PrepareItemCraftEvent`), mesa automática (`CrafterCraftEvent`) ni herrería, no se cocina y no arde. Las recetas sin ninguno
  siguen igual. Mismo esquema que `RecipeGuardListener` de Items.
- [ ] **Step 4:** `OwnItemListenerTest`, que falla. Clic derecho, al aire o a un bloque que no sea un cofre. Bolsa: gasta una y da
  2 sorteos por peso; con el inventario lleno, al buzón; si ninguno de sus objetos existe, avisa y no gasta. Mapa: gasta uno de la
  pila y da otro apuntando al sitio (`CompassMeta`, sin piedra imán), con el nombre y lo que le queda en el lore; uno ya marcado no
  hace nada; sin comerciante raro, avisa y no gasta. Catálogo: abre `CatalogMenu`. Contrato: abre `ContractMenu`; si ya se cerró,
  el papel desaparece y lo dice. Con el evento cancelado por una protección, nada.
- [ ] **Step 5:** `TradeEngineTest`, que falla: `requires: { item: "traders:sello_gremio" }` sin llevarlo → `LOCKED` con
  `TradeNeed(ITEM, "traders:sello_gremio")`; llevándolo, disponible y sigue en el inventario tras comprar. Si el objeto no existe,
  bloqueado para todos y aviso al cargar.
- [ ] **Step 6:** `TradeTransactionServiceTest`, que falla. Con cupón de 0,20 y precio 100, se cobra 80 y se gasta un cupón aunque
  sean 8 unidades. El cupón va en los costos de la primera: si Economy falla, vuelve. Sin cupón encima al confirmar →
  `MISSING_ITEMS`. Dos clics → una compra y un cupón. Precio cambiado → `PRICE_CHANGED` y el cupón intacto. Trato de 0,30 más
  cupón de 0,20 → se queda en 0,40. Vender o un trueque sin dinero → no se ofrece.
- [ ] **Step 7:** FAIL → implementar. `COUPON` solo sale si lleva uno; pulsarlo lo pone o lo quita y enseña el precio nuevo; con
  varios distintos usa el mayor. `give-paper` (por defecto `true`) da el papel al aceptar si cabe, y se lo quita del inventario al
  cerrarse el encargo. El modelo del ítem se pone solo si SackResourcePack sirve el paquete. Cambiar `items.yml` y `reload` rehace
  las recetas.
- [ ] **Step 8:** `tools/traders/items.py` dibuja un icono de 16×16 por objeto (incluidos los de la tarea 4 y `contrato`) en
  `items/<id>.json`, `models/` y `textures/item/`. Un test comprueba que cada id de `items.yml` tiene el suyo.
- [ ] **Step 9:** PASS. Commit `traders: objetos propios, cupones y sellos`.

### Task 4: Tablero y campamento

**Files:**
- Create: `block/PlacedBlocks.java`, `listener/BlockListener.java`
- Modify: `resources/{items,spawn}.yml`, `registry/SpawnSettings.java`, `spawn/{SpawnWorld,BukkitSpawnWorld,TraderSpawnService}.java`,
  `TradersPlugin.java`, `lang/*.yml`, `fakes/FakeSpawnWorld.java`
- Test: `block/PlacedBlocksTest.java`, `listener/BlockListenerTest.java`, `spawn/TraderSpawnServiceTest.java`,
  `registry/SpawnSettingsTest.java`

**Interfaces:**
- Consumes: `OwnItems` y `OwnItemDef` de la tarea 3.
- Produces:

```java
/** PDC del chunk, rpgroll-traders:blocks: lista de "id@x,y,z:MATERIAL". Solo en el hilo principal. */
final class PlacedBlocks {
    void put(Block, String item);  Optional<String> remove(Block)
    Optional<String> at(Block)                               // vacío, y borra la entrada, si el material ya no es el mismo
    boolean any(Location at, int radius, BiPredicate<String, Block> test)   // solo chunks cargados
}
// SpawnSettings gana int campRadius, double campBoost; SpawnWorld.Near, BooleanSupplier camp
```

```yaml
# items.yml
  tablero_campo:
    kind: BOARD
    material: LECTERN
    board: campo
    name: "&6Tablero del campo"
    recipe: { shape: ["WPW", "PIP", "WTW"], keys: { W: OAK_PLANKS, P: PAPER, I: INK_SAC, T: WHEAT } }
  tablero_mina:     # igual, con board: mina y T: RAW_IRON
  campamento:
    kind: CAMP
    material: CAMPFIRE
    name: "&6Campamento mercante"
    recipe: { shape: ["LLL", "LFL", " C "], keys: { L: WHITE_WOOL, F: CAMPFIRE, C: CHEST } }
# spawn.yml: con un campamento encendido cerca, la probabilidad del jugador se multiplica. Varios no se suman.
camp: { radius: 48, chance-multiplier: 2.0 }   # multiplicador de 1 a 10
```

- [ ] **Step 1:** `PlacedBlocksTest`, que falla: poner, leer y quitar; dos en el mismo chunk; una entrada que no se entiende se
  ignora; si ahí hay ahora otro material, `at` es vacío y la borra; un chunk sin cargar no se carga.
- [ ] **Step 2:** `BlockListenerTest`, que falla. Colocar el objeto lo apunta; si una protección cancela, no. Romperlo da el objeto
  y no un atril ni carbón; en creativo, nada. No lo rompen explosiones, fuego ni el wither (se saca de la lista o se cancela). Clic
  derecho en el tablero abre `BoardMenu` y no el atril, también con un libro en la mano; agachado con un bloque, deja colocar.
  Objeto borrado de `items.yml`: se porta como un atril normal, y la marca sigue por si vuelve. Tablero que no está en
  `contracts.yml`: aviso al jugador.
- [ ] **Step 3:** `TraderSpawnServiceTest`, que falla: con `chance` 0,10 y campamento, 0,15 de sorteo aparece; sin él, no. Dos
  campamentos, lo mismo que uno. Apagado no cuenta. No cambia límites ni `player-cooldown`. `chance-multiplier` 0 o 50 → 1 y 10.
- [ ] **Step 4:** FAIL → implementar → PASS. Commit `traders: bloques de tablero y campamento`.

### Task 5: Goblins de brasas y de la grieta, y variantes por bioma

**Files:**
- Modify: `tools/traders/goblins.py`, `model/TraderDef.java`, `registry/TraderParser.java`, `body/Bodies.java`
- Create: `resources/models/rpgroll_goblin_{brasas,grieta,veta_arena,veta_escarcha}.bbmodel`, `resources/bodies/goblin_{…}.yml`,
  `resources/traders/{ember_goblin,rift_goblin}.yml`, sus `trades/`
- Test: `body/BodiesTest.java`, `registry/TraderParserTest.java`, `BundledContentTest.java`

**Interfaces (Produces):**

```java
// TraderDef gana Map<String, BodyDef> biomeBodies (vacío = siempre body)
BodyDef TraderDef.bodyAt(String biome)                       // "minecraft:desert"; sin prefijo en el YAML es minecraft:
```

- [ ] **Step 1:** tests que fallan. `body-by-biome: { desert: "mobs:goblin_veta_arena" }` pone ese cuerpo en el desierto y `body` en
  los demás; si no se puede poner, `fallback-body`. Un cuerpo mal escrito → error que nombra el bioma.
- [ ] **Step 2:** FAIL → implementar → PASS.
- [ ] **Step 3:** modelos con la skill `minecraft-models`. Misma base `goblin(...)`: brasas (piel rojiza, delantal, tenazas, ojos que
  brillan), grieta (piel violácea, capa, farol con una perla) y dos paletas de la veta, arena y escarcha. Mirar las vistas previas.
- [ ] **Step 4:** contenido. `ember_goblin`: Nether, `rarity: uncommon`; compra cuarzo, polvo de piedra luminosa y lingotes de oro por
  monedas de cobre y plata. `rift_goblin`: End, `rarity: rare`; compra perlas y fruta de coro por plata y oro, y vende por monedas
  la bolsa y el mapa. Los dos, facción `gremio_subterraneo`, con `talk` y `hostile`. Los precios tienen que pasar las
  pruebas de la tarea 6, paso 1.
- [ ] **Step 5:** `BundledContentTest`: todo cuerpo `mobs:` de fábrica tiene su archivo en `bodies/` y su `.bbmodel`. PASS. Commit
  `traders: goblins de brasas y de la grieta, y variantes por bioma`.

### Task 6: Contenido de la 0.6.0, referencias y versión

**Files:**
- Modify: `resources/traders/*.yml`, `resources/trades/*.yml`, `resources/contracts.yml`, los `_reference_full.yml`,
  `build.gradle.kts`, `plugin.yml`
- Test: `BundledContentTest.java`

- [ ] **Step 1:** tests que fallan. Todo `traders:<id>` nombrado en el contenido existe en `items.yml`. La búsqueda de arbitraje no
  encuentra vueltas con el contenido de fábrica más las recetas de `items.yml`. Ningún comerciante compra lo que puede salir de la
  bolsa (la búsqueda de arbitraje no ve los sorteos). Las monedas se cambian a 1, 10 y 100 exactos, con cualquier trato y demanda.
- [ ] **Step 2:** contenido. La herrera compra las tres monedas (`price` con `base`, `min` y `max` iguales). El goblin de veta gana un
  intercambio `UNLOCKABLE` que pide `sello_gremio`. El sello sale de `pedido_del_gremio` y el cupón, de `banquete`. `talk` para
  los cinco comerciantes. `body-by-biome` para el goblin de veta: arena en desierto y badlands; escarcha en los biomas nevados.
- [ ] **Step 3:** referencias con los campos nuevos (`talk`, `body-by-biome`, `requires.item`). Versión 0.6.0.
- [ ] **Step 4:** `./gradlew test --offline` completo → PASS. Commit `traders: contenido y referencias de la 0.6.0`.

### Task 7: Banco y cliente de la 0.6.0 (con OK de Sack)

- [ ] **Step 1:** pedir el OK para el jar de desarrollo. Sin él, parar aquí.
- [ ] **Step 2:** con la base y los YAML de la 0.5.0: arranca sin migrar y los jugadores de antes ya tienen su catálogo. Con SQLite
  y con MariaDB.
- [ ] **Step 3:** guion nuevo `qa7.js`: los seis menús nuevos; fabricar y poner los dos bloques, usarlos, reiniciar, romperlos y
  volarlos; bolsa con el inventario lleno; cupón con dos clics; moneda en la mesa, en la mesa automática y en el horno; sello; mapa;
  papel del encargo. Repetir `qa3.js` a `qa6.js`.
- [ ] **Step 4:** el campamento, con `chance` a 0,5 y 200 intentos, aparece cerca del doble. `/tick query` con 10 jugadores y
  campamentos: sin diferencia frente a la 0.5.0.
- [ ] **Step 5:** con el OK de Sack, su cliente: los menús, los iconos y los cuatro modelos nuevos (banco de Mobs, si está libre).
- [ ] **Step 6:** `docs/traders/QA-fase7.md`, spec al día (§10.3, §11, §14 y §17 según las decisiones), `CONTINUAR.md` y commit.

## Segunda entrega: 0.6.1

### Task 8: Editor de comerciantes

**Files:**
- Create: `registry/ContentEditor.java`, `gui/admin/{AdminMenu,AdminTraderMenu,AdminTradesMenu,AdminTradeMenu}.java`
- Modify: `model/TraderDef.java`, `registry/{TraderParser,TraderRegistry}.java` (`enabled`), `gui/TradersServices.java`,
  `TradersPlugin.java`, `command/TradersCommand.java`, `command-words.yml`, `plugin.yml`, `lang/*.yml`, `tools/traders/menus.py`
- Test: `registry/{ContentEditorTest,RegistryTest}.java`, `gui/admin/AdminMenusTest.java`, `command/TradersCommandTest.java`

**Interfaces (Produces):**

```java
/** Cambia un YAML de contenido: lee, aplica, comprueba con su parser, guarda de una vez y recarga. */
final class ContentEditor {
    enum Folder { TRADERS, TRADES }
    ContentEditor(Path dataFolder, Runnable reload)
    Optional<String> edit(Folder, String id, Consumer<YamlConfiguration>)     // vacío = guardado; si no, qué falla
    Optional<String> create(Folder, String id, Consumer<YamlConfiguration>)   // además: id mal escrito o repetido
}
// TraderDef gana boolean enabled (por defecto true). TraderRegistry.traders() y trader() no dan los apagados
Collection<TraderDef> TraderRegistry.all()                   // con los apagados, para el editor
```

| Menú | Filas | Casillas |
|---|---|---|
| `AdminMenu`, `admin` | 6 | comerciantes 0–44, flechas 45 y 53, `CREATE` 47, `BACK` 49, `MONITOR` 51 (tarea 9) |
| `AdminTraderMenu`, `admin_trader` | 3 | `NAME` 10, `FACTION` 11, `BOARD` 12, `TRADES` 13, `PLACE` 14, `RESTOCK` 15, `ENABLED` 16, `BACK` 22 |
| `AdminTradesMenu`, `admin_trades` | 6 | intercambios 0–44, flechas 45 y 53, `ADD` 47, `BACK` 49, `NEW` 51 |
| `AdminTradeMenu`, `admin_trade` | 6 | costos 10–12, resultado 14–16, `PRICE` 28, `USES` 30, `DIRECTION` 32, `REMOVE` 34, `BACK` 49 |

- [ ] **Step 1:** `ContentEditorTest`, que falla. Cambiar `display-name` guarda solo eso y conserva los comentarios del archivo. Lo
  encuentra por su `id:`, aunque el archivo se llame de otra forma. Un valor que el parser rechaza → no toca el archivo, no recarga
  y devuelve el texto del parser. Un archivo con YAML roto → no lo pisa y lo dice. Se escribe en un temporal y se mueve encima.
  `create` con un id repetido, también de un apagado, o fuera de `[a-z0-9_-]` → error.
- [ ] **Step 2:** `RegistryTest`, que falla: con `enabled: false` no abre, no aparece, no sale en el catálogo y sus ejemplares
  puestos no se ven; al encenderlo, vuelven.
- [ ] **Step 3:** `AdminMenusTest`, que falla. Nombre, precio y usos se piden por el chat (`ChatPromptManager`) y el menú vuelve a
  abrirse. Facción y tablero cambian con cada clic, pasando por «ninguno». En un intercambio, clic en una casilla copia lo que el
  admin lleva en la mano, con su cantidad, sin gastarlo; con la mano vacía, la quita; un objeto que Traders no sabe leer avisa.
  `NEW` pide un id y crea uno que vende por 100 lo que lleva en la mano. `ADD` enseña los que no tiene. `REMOVE` lo saca de este
  comerciante y no borra su archivo. `ENABLED` pide un segundo clic para apagar. Sin `rpgtraders.admin.edit`, ningún menú cambia
  nada aunque siga abierto.
- [ ] **Step 4:** comandos, con tests antes: `admin`, `create <id>`, `edit <id>`, `remove <id>` (apaga), todos con
  `rpgtraders.admin.edit`; autocompletan.
- [ ] **Step 5:** FAIL → implementar. Guardar recarga comerciantes, intercambios y cuerpos, sin la búsqueda de arbitraje (100 ms):
  esa corre al salir del editor y con `/rpgtraders reload`. Cuatro fondos. Cuerpo, aparición, reposición y requisitos siguen en el
  YAML, y el menú lo dice con la ruta del archivo.
- [ ] **Step 6:** PASS. Commit `traders: editor de comerciantes`.

### Task 9: Monitor económico y 0.6.1

**Files:**
- Create: `gui/admin/MonitorMenu.java`, `storage/TradeTotal.java`
- Modify: `storage/{TradeStore,SqlTradeStore}.java`, `fakes/MemoryTradeStore.java`, `command/TradersCommand.java`, `lang/*.yml`,
  `tools/traders/menus.py`, `build.gradle.kts`, `plugin.yml`
- Test: `storage/SqlTradeStoreTest.java`, `gui/admin/MonitorMenuTest.java`, `command/TradersCommandTest.java`

**Interfaces (Produces):**

```java
/** charged: lo que pagaron los jugadores (dinero que sale). paid: lo que cobraron (dinero que entra). */
record TradeTotal(String trader, String trade, String currency, int deals, double charged, double paid)
CompletableFuture<List<TradeTotal>> TradeStore.totals(long since)   // filas COMMITTED y MAILED
MonitorMenu(Player, TradersServices)                                // "monitor", 6 filas: 0–44, SUMMARY 47, BACK 49
```

- [ ] **Step 1:** `SqlTradeStoreTest`, que falla: suma por comerciante, intercambio y moneda; no cuenta `ROLLED_BACK`, `ABANDONED`
  ni lo anterior a `since`; separa lo cobrado de lo pagado. MariaDB se prueba en el banco.
- [ ] **Step 2:** `MonitorMenuTest`, que falla. Los últimos 7 días, primero lo que más dinero mueve. Cada intercambio enseña precio
  base y de ahora, presión de la demanda, operaciones, cobrado y pagado. `SUMMARY`, por moneda, el dinero que entró, el que salió y
  la diferencia. Un intercambio borrado sale con su id. Los encargos, con el nombre del tablero.
- [ ] **Step 3:** `audit player <jugador>` abre su `HistoryMenu`, también si está desconectado pero el servidor lo conoce; desde la
  consola, mensaje. Test antes.
- [ ] **Step 4:** FAIL → implementar → `./gradlew test --offline` completo → PASS. Versión 0.6.1. Commit
  `traders: monitor económico y 0.6.1`.

### Task 10: Banco y cliente de la 0.6.1 (con OK de Sack)

- [ ] **Step 1:** pedir el OK para el jar. Guion `qa7b.js`: crear un comerciante y un intercambio desde los menús, ponerlo, comprarle,
  cambiar el precio con su tienda abierta (la compra se rechaza, no cobra el viejo), apagarlo con un ejemplar puesto, encenderlo,
  reiniciar. Valores malos en cada pregunta.
- [ ] **Step 2:** monitor con las operaciones de la tanda, en SQLite y MariaDB: las sumas coinciden con el libro de Economy. Con 100 000 filas en el diario,
  la consulta no toca el hilo principal.
- [ ] **Step 3:** con el OK de Sack, su cliente: los cinco menús. `QA-fase7.md`, spec, `CONTINUAR.md` y commit.

**Hecho cuando:** las pruebas pasan; el jugador llega a todo desde el menú principal o un clic en el mundo; ningún objeto propio se
duplica, se pierde ni vale como su material; y un admin crea un comerciante que vende sin abrir un archivo.
