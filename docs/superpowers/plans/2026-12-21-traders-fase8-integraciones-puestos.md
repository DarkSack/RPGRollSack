# RPGRoll Traders — fase 8 (0.7): integraciones y puestos de jugador — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Estado:** aprobado por Sack el 2026-12-21, con sus 13 decisiones. En marcha la 0.7.0 (tareas 1 a 6). El jar, el banco y el
cliente (tareas 7 y 11) piden otro OK.

**Goal:** Comerciantes de temporada, de evento, de mazmorra y de estructuras de jugadores; precios que cambian con la estación;
contratos de mazmorra; ítems de ItemsAdder, Oraxen y Nexo; datos para PlaceholderAPI; y puestos donde un jugador vende con un
comerciante delante de su tienda de Economy.

**Architecture:** Cada plugin tiene su puente: una clase que es la única que lo nombra y que solo se carga si está encendido en
`integrations.yml` y en el servidor. El resto de Traders habla con interfaces propias. Los puestos no crean un segundo sistema de
venta: guardan qué tienda de Economy hay en cada bloque y compran con `ShopManager.buy`.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.14, JUnit 5.11.4 + Mockito 5.15.2. Solo para compilar:
`me.clip:placeholderapi:2.11.5`, `io.th0rgal:oraxen:1.222.1`, `com.nexomc:nexo:1.31.0`,
`com.github.LoneDev6:API-ItemsAdder:3.6.3-beta-14`.

**Spec:** `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md`, §7.1, §9.1, §10, §11.1, §12, §13 y §15.

## Decisiones tomadas al planear [Claude] — para que Sack las apruebe

1. **Dos entregas.** La 0.7.0 lleva las integraciones (tareas 1 a 6). La 0.7.1, los puestos de jugador (tareas 8 a 10). Cada una
   con su banco y su OK.
2. **No se toca ningún otro módulo.** La spec pedía un evento nuevo en Dungeons. No hace falta: Dungeons ya deja registrar
   acciones de sala desde fuera y guarda cuándo completó cada jugador cada mazmorra.
3. **Los eventos de Seasons avisan con una orden.** Seasons no dice a los demás plugins que empezó un evento, pero un evento suyo
   puede ejecutar órdenes. Se añade `/rpgtraders event <mundo> <evento> [duración]`, que se pone en el YAML del evento. También
   sirve para cualquier otro plugin. La alternativa automática son unas 25 líneas en Seasons, con su propia versión.
4. **La estación cambia precios por intercambio** (`price.seasons: {winter: 1.4}`), no con una tabla general: subirlo todo a la vez
   no cambia nada. Lo que cotiza en el mercado de Economy ya cuenta su estación y no se multiplica dos veces.
5. **Comprar barato en una estación y vender caro en otra al mismo comerciante no deja ganancia**: lo que paga se mide contra lo más
   barato que lo vende en cualquier estación. Entre dos comerciantes lo avisa el detector de arbitraje.
6. **El comerciante de mazmorra se va cuando acaba la partida**, y no sale otro por volver a entrar en la sala.
7. **Un contrato de mazmorra cuenta para quien está conectado** al completarla. Lo completado antes de aceptarlo no cuenta.
8. **Estructuras de jugadores**: una estructura de RPGRoll-Structures atrae comerciantes si su YAML lleva `module: {type: traders}`.
   Una estructura solo admite un módulo, así que una granja o una parcela no puede llevarlo. El puesto comercial no se
   entrega como plano: el jugador pone el suyo dentro de lo que construya.
9. **ItemsAdder, Oraxen y Nexo no se prueban en el juego.** Son de pago y no los tenemos. Se escriben contra su API publicada y con
   pruebas simuladas; la ficha tendrá que decirlo hasta que alguien lo confirme.
10. **El puesto se pone llevando la licencia encima; la licencia no se gasta.** La vende la herrera a partir de «Respetado». Dos
    puestos por jugador. Todo se cambia en `config.yml`.
11. **Nadie puede romper el puesto ni el cofre de otro**, ni sacarle cosas con una tolva. Por eso no hace falta la pérdida de
    reputación por romper un cofre ajeno.
12. **El cofre comercial repone la tienda solo**: lo que se meta en él, también con tolvas, pasa a las líneas que ya están a la
    venta, hasta un tope por línea. No pone a la venta nada nuevo ni guarda dinero: lo cobrado va a la cartera del dueño.
13. **Los comerciantes `season_vendor` y `void_trader` siguen en la fase 9**, con los demás del catálogo. Aquí solo va el del puesto.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nunca en `E:\Dev\RPGRoll`. Sin subagentes.
- `:traders` pasa a `version = "0.7.0"` en la tarea 6 y a `"0.7.1"` en la 10 (`build.gradle.kts` y `plugin.yml`). Ningún otro
  módulo se toca.
- Los YAML de la 0.6.1 siguen valiendo sin tocarlos. La base pasa de la v5 a la v6 en la tarea 8, con su copia automática.
- Sin el otro plugin, o con su línea de `integrations.yml` en `false`, Traders arranca sin errores y sin cargar sus clases.
- Todo lo ajustable, en YAML. Solo clic izquierdo en los menús. Textos en `lang/` es, en y pt_BR. Comentarios en español.
- Cada menú nuevo lleva su fondo: entrada en `MENUS` (`tools/traders/menus.py`), su `ID` y su línea en `MenuArtTest` y en
  `LeftClickOnlyTest`. Mirar la vista previa antes de dar la tarea por hecha.
- `./gradlew :traders:test --offline` sin preguntar. Jar, push, merge, tienda, servidor y cliente: cada uno con el OK de Sack.
- `git add` solo de los archivos de la tarea, sin `--force`. Sin líneas de atribución.

## Review Focus

1. **El precio o el dueño de una línea cambian entre abrir el puesto y confirmar**: no se cobra más de lo que se vio. Tests en la 9.
2. **La tienda se borró, Economy no está o alguien quitó el bloque con WorldEdit**: el puesto no vende, no queda un comerciante
   suelto y el dueño no pierde mercancía. Tests en la 8.
3. **Sacar o duplicar mercancía por el cofre** (tolva debajo, dos cofres en un puesto, línea llena, dueño retirando a la vez): cada
   unidad está en un solo sitio. Tests en la 10.
4. **Entrar dos veces en la sala, partida abandonada o mundo de instancia reutilizado**: un comerciante por partida, y se va con
   ella. Tests en la 5.
5. **Un ítem de otro plugin que aún no ha cargado o cuyo id ya no existe**: el intercambio sale como no disponible; no cobra ni
   entrega el material base. Tests en la 2.

---

Las rutas de Java cuelgan de `traders/src/main/java/com/sack/rpgroll/traders/` (o su par en `test/`) y los recursos, de
`traders/src/main/resources/`, en todo el plan.

## Primera entrega: 0.7.0

### Task 1: `integrations.yml` y PlaceholderAPI

**Files:**
- Create: `integration/{Integrations,TradersPlaceholders}.java`, `integrations.yml`
- Modify: `TradersPlugin.java`, `plugin.yml` (`softdepend`: PlaceholderAPI), `traders/build.gradle.kts`
- Test: `integration/{IntegrationsTest,TradersPlaceholdersTest}.java`

**Interfaces (Produces):**

```java
/** ¿Está en el servidor y sin apagar en integrations.yml? Se lee solo al arrancar. */
final class Integrations {
    Integrations(ConfigurationSection yaml, Predicate<String> pluginEnabled)
    boolean on(String plugin)    // nombre del plugin: "RPGRoll-Quests"
}
TradersPlaceholders(Plugin plugin, ReputationService standing, TraderRegistry registry, ContractService contracts)
```

`integrations.yml` lleva una línea por plugin, todas en `true`: `RPGRoll-Quests`, `RPGRoll-Ascension`, `RPGRoll-Mobs`,
`RPGRoll-Crafting`, `RPGRoll-Seasons`, `RPGRoll-Dungeons`, `RPGRoll-Structures`, `PlaceholderAPI`, `ItemsAdder`, `Oraxen`, `Nexo`.
Una línea que falta cuenta como `true`. La moneda (Economy o Vault) no va aquí: la elige `Currencies`.

- [ ] **Step 1: Tests que fallan.** `IntegrationsTest`: `apagadoEnYamlEsFalso`, `sinElPluginEsFalso`, `unaLineaQueFaltaVale`,
  `unValorQueNoEsBooleanoAvisaYVale`. `TradersPlaceholdersTest`: `rep_farmer` → `"120"`; `level_farmer` → `"&aConocido"`;
  `rep_<facción>` usa la facción; `contracts_active` → `"2"`; `rep_noexiste` → `null`; jugador nulo → `""`.
- [ ] **Step 2: Verlos fallar.** `./gradlew :traders:test --offline --tests '*integration*'` → no compila: faltan las clases.
- [ ] **Step 3: Implementar.** `TradersPlaceholders` como `ChatPlaceholders` del módulo `chat`: identificador `rpgtraders`,
  `persist()` verdadero. Si un id es comerciante y facción a la vez, gana el comerciante, como en `setreputation`.
- [ ] **Step 4: Cambiar cada `isPluginEnabled(...)` de `TradersPlugin` por `integrations.on(...)`**, salvo el de Economy en
  `edges` y los de `Currencies`. En `onLoad`, donde aún no hay configuración, `RPGRoll-Mobs` se queda como está.
- [ ] **Step 5: Verlos pasar** con `./gradlew :traders:test --offline`, y commit `feat(traders): integrations.yml y PlaceholderAPI`.

### Task 2: Ítems de ItemsAdder, Oraxen y Nexo

**Files:**
- Create: `item/{ExternalItems,ItemsAdderItems,OraxenItems,NexoItems}.java`
- Modify: `item/ItemMatcher.java`, `TradersPlugin.java`, `traders/build.gradle.kts` (los tres repositorios y `compileOnly` sin
  dependencias transitivas), `plugin.yml` (`softdepend`), `trades/_reference_full.yml`
- Test: `item/{ExternalItemsTest,ItemMatcherTest}.java`

**Interfaces (Produces):**

```java
/** Los ítems de otro plugin, con su id. Un fallo del otro plugin cuenta como que no lo tiene. */
interface ExternalItems {
    String type();                              // "itemsadder", "oraxen", "nexo"
    Collection<String> ids();
    Optional<ItemStack> create(String id);
    Optional<String> idOf(ItemStack stack);
}
ItemMatcher(ItemFactory factory, Map<String, ExternalItems> external)   // el constructor de un argumento queda con Map.of()
```

- [ ] **Step 1: Comprobar las firmas en la documentación oficial** de cada plugin antes de escribir nada, y dejar el enlace en el
  comentario de su clase: ItemsAdder `CustomStack.getInstance/byItemStack/getNamespacedID/getNamespacedIdsInRegistry`; Oraxen
  `OraxenItems.getItemById/getIdByItem/getItemNames`; Nexo `NexoItems.itemFromId/idFromItem/itemNames`.
- [ ] **Step 2: Tests que fallan**, con un `ExternalItems` simulado: `reconocePorIdAunqueCambieNombreODesgaste`;
  `elMaterialBaseNoPagaComoElItem` y al revés; `idBorradoNoCreaNiReconoce`; `unaExcepcionDelOtroPluginEsVacio`;
  `itemsadderConDosPuntosEnElId` (`itemsadder:mina:rubi` → tipo `itemsadder`, id `mina:rubi`); `ref` de un ítem así devuelve su
  `ItemRef`.
- [ ] **Step 3: Verlos fallar, implementar y verlos pasar.** `ref` pasa a ser de instancia: ajustar sus llamadas. Cada puente
  encendido se registra también con `Things.register(this, Give)`, así `/dar` y los intercambios los crean por el mismo camino.
- [ ] **Step 4: Commit** `feat(traders): ítems de ItemsAdder, Oraxen y Nexo`.

### Task 3: Estaciones

**Files:**
- Create: `integration/{Moments,SeasonsLink}.java`
- Modify: `model/{SpawnConditions,PriceDef}.java`, `spawn/{SpawnContext,SpawnRules,BukkitSpawnWorld}.java`,
  `registry/{SpawnParser,TradeParser}.java`, `pricing/{Reference,EconomyMarket,PricingService}.java`, `TradersPlugin.java`,
  `traders/build.gradle.kts` (`compileOnly(project(":seasons"))`), `plugin.yml`, los dos `_reference_full.yml`
- Test: `spawn/SpawnRulesTest`, `registry/{SpawnParserTest,TradeParserTest}`, `pricing/{PricingServiceTest,EconomyMarketTest}`

**Interfaces (Produces):**

```java
/** Qué pasa en el mundo ahora y cambia precios o apariciones. */
interface Moments {
    Moments NONE = ...;                          // sin estación ni eventos
    Optional<String> season(Location at);        // vacío sin Seasons, sin sitio o si falla
    Set<String> events(String world);            // los llena la tarea 4
}
SpawnConditions(..., FactionNeed factionNeed, Set<String> seasons)
SpawnContext(..., BiPredicate<String,String> factionAtLeast, String season)           // null = no se sabe
PriceDef(String currency, double base, double min, double max, String market, int marketUnits,
         Map<String, Double> seasons, Map<String, Double> events)                     // el de seis queda, con mapas vacíos
Reference(double anchor, double current, boolean market)                              // el de dos queda, con false
```

- [ ] **Step 1: Tests que fallan.** Aparición: `soloEnSuEstacion`, `sinSeasonsNoApareceElQuePideEstacion`. Precio, con base 100 y
  `seasons: {winter: 1.4, summer: 0.8}`: en `winter` cuesta 140; en `summer`, 80; en `spring` o sin estación, 100; con
  `Reference.market` verdadero, 100 en `winter`. Con `max: 120`, 120 en `winter`. Tope de reventa: un comerciante que vende algo
  con esos valores y lo compra con base 100 nunca paga más de `80 × (1 − max-discount) × (1 − min-spread)`, en ninguna estación.
  `lowestBuy` usa 0,8 y `highestSell`, 1,4, para el detector. Lectura: un multiplicador de 0, negativo o que no es un número se
  rechaza diciendo la clave.
- [ ] **Step 2: Verlos fallar, implementar y verlos pasar.** Multiplicador de estación × el de cada evento activo, dentro de `clamp`.
  El más bajo posible es el producto de los `min(1, valor)` y el más alto, el de los `max(1, valor)`, contando una sola estación.
- [ ] **Step 3: Commit** `feat(traders): comerciantes y precios de temporada`.

### Task 4: Eventos

**Files:**
- Create: `spawn/WorldEvents.java`
- Modify: `model/{SpawnDef,SpawnType}.java`, `registry/SpawnParser.java`, `spawn/TraderSpawnService.java`,
  `command/TradersCommand.java`, `plugin.yml` (`rpgtraders.admin.event`), `command-words.yml`, `lang/*.yml`, `TradersPlugin.java`
- Test: `spawn/{WorldEventsTest,TraderSpawnServiceTest}`, `registry/SpawnParserTest`, `command/TradersCommandTest`

**Interfaces:**
- Consumes: `Moments.events` (tarea 3).
- Produces:

```java
WorldEvents(Clock clock)
boolean start(String world, String event, Duration d)   // falso si ya estaba: solo alarga el plazo
boolean stop(String world, String event)
Set<String> active(String world)
SpawnDef(..., SummonDef summon, String event)           // solo en EVENT; el constructor de cinco queda con null
int TraderSpawnService.event(String world, String event, Duration d)   // cuántos aparecieron
```

- [ ] **Step 1: Tests que fallan.** `EVENT` sin `spawn.event` se rechaza. Al empezar aparece uno de cada comerciante con ese evento,
  cerca de un jugador de ese mundo que cumpla sus condiciones, y se va al acabar el evento o su `lifetime`, lo que llegue antes.
  Repetir el evento en marcha alarga el plazo y no trae otro. Sin jugadores en ese mundo, 0. Respeta los límites de `spawn.yml`.
  `price.events: {feria: 0.8}` rebaja solo en ese mundo y mientras dura. Orden: mundo que no existe, duración mal escrita, sin
  permiso; `event <mundo> <evento> 0s` lo termina; sin duración usa la de `spawn.yml`; vale desde la consola.
- [ ] **Step 2: Verlos fallar, implementar y verlos pasar.** Los eventos en marcha viven en memoria: un reinicio los olvida, como en
  Seasons.
- [ ] **Step 3: Documentar** en `traders/_reference_full.yml` el trozo que va en el evento de Seasons:
  `- {type: COMMAND, command: "rpgtraders event %world% <evento> 20m"}`. Comprobar antes la forma exacta en `WorldEventParser`.
- [ ] **Step 4: Commit** `feat(traders): comerciantes y precios de evento`.

### Task 5: Mazmorras

**Files:**
- Create: `integration/{DungeonLink,DungeonClears}.java`
- Modify: `model/SpawnType.java` (`DUNGEON` admitido), `contract/ContractType.java`, `registry/ContractParser.java`,
  `contract/QuestContracts.java` (registra `CLEAR_DUNGEON`), `gui/ContractIcons.java` si distingue por tipo, `TradersPlugin.java`,
  `traders/build.gradle.kts`, `plugin.yml`, `contracts.yml` (comentario de tipos), `lang/*.yml`
- Test: `integration/{DungeonLinkTest,DungeonClearsTest}`, `registry/ContractParserTest`, `contract/QuestContractsTest`

**Interfaces (Produces):**

```java
/** Registra la acción de sala TRADER (param `trader`) y retira al comerciante cuando su partida ya no está activa. */
DungeonLink(DungeonsPlugin dungeons, TraderSpawnService spawns, TraderRegistry registry, Logger log)
void tick()                                      // cada segundo
/** Avisa cuando cambia la fecha en que un jugador completó una mazmorra. */
DungeonClears(Function<UUID, Map<String, Long>> completions, GoalListener.Progress progress)
void joined(Player p);  void quit(UUID p);  void tick(Collection<? extends Player> online)
```

- [ ] **Step 1: Tests que fallan.** Contrato: `type: DUNGEON` con `dungeon: cripta`, `amount: 2` → objetivo `CLEAR_DUNGEON`
  `{dungeon=cripta}` × 2; `dungeon: any` → sin parámetros; sin `dungeon`, error que dice la clave. Avances: lo completado antes de
  entrar no cuenta; completar avanza 1; repetirla avanza otra vez; dos a la vez avanzan las dos; quien sale y vuelve no suma de más.
  Acción: pone al comerciante donde dice `BuiltinDungeonActions.resolveLocation`; dos veces en la misma partida, uno solo; otra
  partida, otro; al desaparecer la partida se va; comerciante desconocido, un aviso y nada más.
- [ ] **Step 2: Verlos fallar, implementar y verlos pasar.** El id de mazmorra se compara en minúsculas en los dos lados.
- [ ] **Step 3: Commit** `feat(traders): comerciantes y contratos de mazmorra`.

### Task 6: Estructuras de jugadores y cierre de la 0.7.0

**Files:**
- Create: `integration/StructuresLink.java`
- Modify: `spawn/BukkitSpawnWorld.java`, `TradersPlugin.java`, `traders/build.gradle.kts`, `plugin.yml`,
  `traders/_reference_full.yml`, `docs/traders/CONTINUAR.md`, spec (§10.1, §12, §15), versiones a `0.7.0`
- Test: `integration/StructuresLinkTest`, `BundledContentTest`

**Interfaces (Produces):**

```java
/** Módulo `traders` de RPGRoll-Structures: recuerda qué construcciones cargadas atraen comerciantes. */
final class StructuresLink implements StructureModule {   // type() "traders"; tickEvery() 200
    Set<String> near(String world, int x, int z, int radius)   // "structures:<id de la estructura>"
}
```

- [ ] **Step 1: Tests que fallan.** Una construcción con ese módulo da `structures:caseta` a quien esté a `radius` bloques de su caja,
  y nada a quien esté más lejos o en otro mundo; al quitarla o si su chunk lleva 30 s sin avisar, deja de contar; una sección
  `module:` con otra clave la señala `validate`. `SpawnContext.structures` junta las de Minecraft y estas.
- [ ] **Step 2: Verlos fallar, implementar y verlos pasar.** Se registra en `onEnable` (Structures lee los módulos después, al terminar
  de cargar el servidor).
- [ ] **Step 3: Cerrar.** Versiones, spec, `CONTINUAR.md`, `./gradlew :traders:test --offline` entero y commit
  `feat(traders): comerciantes en estructuras de jugadores (0.7.0)`.

### Task 7: Banco de la 0.7.0 (con OK de Sack)

- [ ] Jar de desarrollo, `qa8.js` en SQLite y MariaDB con Seasons, Dungeons, Structures, Economy, Quests y PlaceholderAPI:
  estación cambiada con `/seasonsadmin`, evento lanzado por Seasons, sala que trae comerciante, contrato de mazmorra completado,
  estructura terminada, arranque con cada puente en `false` y arranque sin ninguno de esos plugins.
- [ ] Repetir `qa.js` a `qa7.js`. Informe en `docs/traders/QA-fase8.md`.

## Segunda entrega: 0.7.1

### Task 8: Puestos: base de datos, bloque y comerciante

**Files:**
- Create: `stall/{Stall,StallSettings,StallService,Shops,EconomyShops}.java`, `storage/StallRow.java`, `traders/player_stand.yml`
- Modify: `storage/{Migrations,TradeStore,SqlTradeStore}.java`, `item/OwnKind.java` (`POST`, `CHEST`), `listener/BlockListener.java`,
  `spawn/TraderSpawnService.java`, `model/SpawnType.java`, `registry/{SpawnParser,TraderParser,OwnItemSettings}.java`,
  `listener/TraderBodyListener.java`, `config.yml`, `items.yml`, `lang/*.yml`, `TradersPlugin.java`
- Test: `stall/{StallServiceTest,EconomyShopsTest}`, `storage/{MigrationsTest,SqlTradeStoreTest}`, `listener/BlockListenerTest`

**Interfaces (Produces):**

```java
/** @param shop null hasta que el dueño elige; @param instance su comerciante, null mientras no hay tienda */
record Stall(UUID id, UUID owner, UUID shop, UUID instance, String world, int x, int y, int z, float yaw)
/** Las tiendas de Economy sin nombrar sus clases. */
interface Shops {
    record Line(Object handle, ItemStack item, String name, double price, int stock) {}   // stock -1 = sin límite
    record Shop(UUID id, UUID owner, String name, boolean open, List<Line> lines) {}
    List<Shop> of(UUID owner);
    Optional<Shop> shop(UUID id);
    String price(UUID shop, double amount);
    Result buy(Player buyer, UUID shop, Object line, double seen, int quantity);
    int restock(UUID shop, List<ItemStack> goods, int maxStock);    // tarea 10
    enum Result { SUCCESS, CLOSED, GONE, OUT_OF_STOCK, NO_MONEY, FULL, SELLER_UNAVAILABLE, PRICE_CHANGED }
}
StallService: Optional<String> refuse(Player p, Block b)      // clave de idioma del motivo, vacío = puede
              Stall place(Player owner, Block b, float yaw);  void choose(Stall s, UUID shop);  void remove(Stall s)
              Optional<Stall> at(Block b);  Optional<Stall> ofInstance(UUID instance);  void tick()
```

`config.yml`: `stalls: {trader: player_stand, license: "traders:licencia", max-per-player: 2, max-stock: 3456, chest-every: 5s}`.
`items.yml`: `puesto_comercial` (`POST`, `BARREL`), `licencia` (`PLAIN`, `PAPER`), con receta solo el puesto. La herrera vende la
licencia por dinero con `requires.reputation: respected`. Tabla v6: `stall`, con las columnas de `Stall`.

- [ ] **Step 1: Tests que fallan.** Migración v5 → v6 con los datos de antes intactos y copia hecha. No deja poner: sin Economy, sin
  licencia encima, con dos puestos ya, y dice cuál. Poner no crea comerciante; elegir tienda, sí, con el nombre de la tienda;
  cambiar de tienda lo rehace; quitar devuelve el objeto y no toca la tienda. Tienda borrada: se retira el comerciante y el puesto
  queda por configurar. Bloque desaparecido con su chunk cargado: se borran puesto y comerciante; con el chunk sin cargar, no.
  Otro jugador no lo rompe; el dueño y `rpgtraders.admin.*`, sí. Tras reiniciar sigue todo.
- [ ] **Step 2: Verlos fallar, implementar y verlos pasar.** El comerciante va detrás del bloque, mirando a quien lo puso; si ahí no hay
  suelo o dos bloques libres, encima del puesto. Un comerciante `PLAYER_RUN` no necesita intercambios ni sale en el catálogo.
- [ ] **Step 3: Commit** `feat(traders): puesto comercial de jugador`.

### Task 9: Menús del puesto

**Files:**
- Create: `gui/{StallMenu,StallBuyMenu,StallOwnerMenu}.java`
- Modify: `tools/traders/menus.py`, `gui/TradersServices.java`, `listener/{TraderBodyListener,BlockListener}.java`, `lang/*.yml`
- Test: `gui/{StallMenuTest,StallBuyMenuTest,StallOwnerMenuTest,MenuArtTest,LeftClickOnlyTest}`

**Interfaces:**
- Consumes: `Shops` y `StallService` (tarea 8).
- Produces: `StallMenu` (ID `stall`, 6 filas, 0–35 líneas, 49 cerrar); `StallBuyMenu` (ID `stall_buy`, 3 filas: 4 ítem y total, 10 uno,
  11 ocho, 12 sesenta y cuatro, 15 sí, 16 volver); `StallOwnerMenu` (ID `stall_owner`, 6 filas: 0–35 sus tiendas, 47 ver como cliente,
  49 cerrar, 51 recoger el puesto).

- [ ] **Step 1: Tests que fallan.** El dueño abre `stall_owner` y los demás, `stall`; un puesto sin tienda dice que aún no vende. Comprar
  8 llama a `buy` con el precio visto. Si el precio subió, `PRICE_CHANGED`, no se cobra y se enseña el nuevo; si bajó, se cobra el
  nuevo. Línea quitada mientras miraba: `GONE`. Doble clic en «sí»: una compra. Una cantidad mayor que la que queda baja a la
  que queda. Sin tiendas, el dueño ve cómo crear una (`/economy shop`).
- [ ] **Step 2: Verlos fallar, implementar, dibujar los tres fondos y mirar la vista previa.**
- [ ] **Step 3: Verlos pasar y commit** `feat(traders): menús del puesto`.

### Task 10: Cofre comercial y cierre de la 0.7.1

**Files:**
- Create: `stall/StallChests.java`
- Modify: `stall/EconomyShops.java` (`restock`), `listener/BlockListener.java`, `items.yml` (`cofre_comercial`, `CHEST`, material `BARREL`),
  `lang/*.yml`, `docs/traders/CONTINUAR.md`, spec (§10.4, §11.1), versiones a `0.7.1`
- Test: `stall/{StallChestsTest,EconomyShopsTest}`, `listener/BlockListenerTest`, `BundledContentTest`

- [ ] **Step 1: Tests que fallan.** Solo se pone pegado a un puesto propio, uno por puesto. Pasa a la tienda lo que coincide con una
  línea y deja lo demás; con la línea a 3456 no mueve nada, y a 3440 mueve 16; la suma de cofre y tienda es la misma antes y después.
  Lo que no tiene línea no se pone a la venta. Tienda cerrada: también repone. Solo lo abre su dueño; una tolva mete, pero no
  saca. No se recoge el puesto con el cofre puesto. Romper el cofre suelta lo que tenga dentro.
- [ ] **Step 2: Verlos fallar, implementar y verlos pasar.** Se quita del cofre y se apunta en la tienda en el mismo tick, con un solo
  guardado por tienda (`listing.addStock` y luego `ShopManager.save`). Solo con el chunk cargado, cada `chest-every`.
- [ ] **Step 3: Cerrar.** Versiones, spec, `CONTINUAR.md`, pruebas enteras y commit `feat(traders): cofre comercial (0.7.1)`.

### Task 11: Banco y cliente de la 0.7.1 (con OK de Sack)

- [ ] Banco en SQLite y MariaDB: poner, elegir, comprar con dos bots a la vez la última unidad, reponer por tolva, intentar robar,
  recoger, reiniciar, subir de la 0.6.1 con datos. Repetir `qa.js` a `qa8.js`.
- [ ] Cliente aparte (`cliente.ps1`): los tres menús, el puesto y su comerciante, el cofre. Ampliar `docs/traders/QA-fase8.md`.
