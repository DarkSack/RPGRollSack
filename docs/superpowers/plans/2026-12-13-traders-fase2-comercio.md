# RPGRoll Traders — fase 2 (0.1): registro y comercio — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Un módulo RPGRoll-Traders que carga comerciantes e intercambios de YAML y los ejecuta de forma
atómica, con usos persistidos, buzón y menús de un clic, abriéndose con `/rpgtraders open`.

**Architecture:** Módulo Gradle `:traders` que solo depende de la Lib. La lógica de intercambio no toca
Bukkit directamente: trabaja contra tres puertos (`TradeInventory`, `CurrencyAdapter`, `TradeStore`) que
las pruebas sustituyen por falsos en memoria. SQL con un hilo propio, copiado de Structures.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib (`:common`), JUnit 5.11.4 + Mockito 5.15.2,
SQLite (runtime de Paper) y MariaDB 3.5.11 por `libraries:`.

**Spec:** `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md` (§3, §4, §5, §6 en su parte mínima,
§13, §14, §16 y §18). Auditoría: `docs/superpowers/specs/2026-12-13-traders-auditoria.md`.

## Global Constraints

- Todo vive en el worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nada en `E:\Dev\RPGRoll`.
- Módulo `:traders`, plugin `RPGRoll-Traders`, paquete `com.sack.rpgroll.traders`, `group = "com.sack"`,
  `version = "0.1.0"`, `archivesName = "RPGRoll-Traders"`, `api-version: "26.1.1"`, `depend: [RPGRoll-Lib]`.
- Nunca `compileOnly(project(":core"))`. En esta fase el único otro módulo es `compileOnly(project(":economy"))`
  (+ `testImplementation`), tocado solo desde `currency/EconomyCurrency.java`.
- `softdepend: [RPGRoll-Economy, Vault, RPGRoll-Items, RPGRoll-NPCs]`.
- Licencia embebida: `src/main/resources/license/license.yml` y `traders=0` en `licensing.properties`.
- Idiomas `es`, `en`, `pt_BR` en `lang/`; por defecto `es`. Comentarios y textos en español.
- Solo clic izquierdo en los menús. Cualquier otro `ClickType` se cancela y no hace nada.
- Se puede correr `./gradlew :traders:test` sin preguntar. **`build`, `jar` o `shadowJar` solo con el OK de
  Sack.** Commits en la rama `traders` con el OK de Sack para empezar a commitear; nunca push.
- Tiempos con `java.time.Clock` inyectado; en SQL, milisegundos epoch absolutos.

## Review Focus

1. **Dos confirmaciones del mismo presupuesto** (doble clic, dos menús abiertos): un solo intercambio. Test en la tarea 8.
2. **Ítem «parecido» como pago** (gema de Items hecha sobre esmeralda, esmeralda renombrada): no cuenta como `minecraft:emerald`. Test en la tarea 7.
3. **Reinicio entre «cobrado» y «entregado»**: la fila `TAKEN` acaba en el buzón al arrancar, una sola vez. Test en la tarea 8.
4. **Economy instalada pero caída** (`UNAVAILABLE`, saldo `NaN`): se devuelven los ítems y no queda nada a medias. Test en la tarea 8.
5. **YAML roto en un comerciante** (intercambio inexistente, cantidad 0, precio `NaN`): ese comerciante o intercambio se salta con aviso y el resto carga. Test en la tarea 2.

---

### Task 1: Esqueleto del módulo

**Files:**
- Modify: `settings.gradle.kts` (añadir `"traders",` tras `"combat",`), `licensing.properties` (`traders=0`)
- Create: `traders/build.gradle.kts`, `traders/src/main/resources/plugin.yml`, `.../license/license.yml` (copia de la de Combat con el nombre cambiado), `.../config.yml`, `.../command-words.yml`, `.../lang/{es,en,pt_BR}.yml`
- Create: `traders/src/main/java/com/sack/rpgroll/traders/TradersPlugin.java`
- Test: `traders/src/test/java/com/sack/rpgroll/traders/LangKeysTest.java`

**Interfaces:**
- Produces: `TradersPlugin extends JavaPlugin`; `onEnable` hace `LicenseGate.verify(...)` como `CombatPlugin` y registra un `LangManager(this, List.of("es","en","pt_BR"), "es")`.

- [ ] **Step 1:** `plugin.yml` con `libraries: ["org.mariadb.jdbc:mariadb-java-client:3.5.11"]`, comando no declarado (lo registra `BrigadierCommands`), permisos `rpgtraders.use` (true) y `rpgtraders.admin.*` (op) con hijos `open`, `restock`, `audit`, `reload`.
- [ ] **Step 2:** `config.yml` con `language: es` y bloque `storage:` igual al de Structures (`type: sqlite`, `sqlite.file: data.db`, `mysql.host/port/database: rpgrolltraders/user/password`), más `quote-ttl-seconds: 30`, `quote-tolerance: 0.0`, `reserve-seconds: 15`.
- [ ] **Step 3:** Escribir `LangKeysTest` copiando el de Combat (mismas claves y marcadores en los tres idiomas; toda clave usada en el código existe y ninguna sobra).
- [ ] **Step 4:** `./gradlew :traders:test --tests "*LangKeysTest"` → PASS.
- [ ] **Step 5:** Commit `traders: esqueleto del módulo`.

### Task 2: Modelo, parsers y registro

**Files:**
- Create: `traders/src/main/java/com/sack/rpgroll/traders/model/{TraderDef,TradeDef,ItemRef,ItemStackDef,PriceDef,StockRule,StockScope,Direction,TradeKind}.java`
- Create: `.../registry/{TraderParser,TradeParser,TraderRegistry}.java`
- Create: `traders/src/main/resources/traders/{_reference_full,cave_goblin,blacksmith,farmer}.yml`, `.../trades/{_reference_full,cave_goblin_iron,blacksmith_pickaxe,farmer_wheat}.yml`
- Test: `.../registry/TraderParserTest.java`, `.../registry/TradeParserTest.java`, `.../BundledContentTest.java`

**Interfaces:**
- Produces:
  - `record ItemRef(String type, String id)` con `static ItemRef parse(String)`; sin `:` → `type = "minecraft"`; todo en minúsculas; `toString()` = `type:id`.
  - `record ItemStackDef(ItemRef ref, int amount)` (amount ≥ 1).
  - `record PriceDef(String currency /*null = por defecto*/, double base, double min, double max)`.
  - `record StockRule(StockScope scope, Duration restockEvery /*null = nunca*/)`; `enum StockScope { PLAYER, TRADER, GLOBAL }` (GLOBAL se parsea pero en esta fase se trata como TRADER y avisa).
  - `enum Direction { SELL_TO_PLAYER, BUY_FROM_PLAYER }`, `enum TradeKind { REPEATABLE, UNIQUE, RANDOM, UNLOCKABLE }` (solo REPEATABLE tiene efecto en esta fase).
  - `record TradeDef(String id, Direction direction, List<ItemStackDef> costs, List<ItemStackDef> result, int maxUses /*0 = sin límite*/, String rarity, TradeKind kind, PriceDef price /*nullable*/) implements RPGContent`.
  - `record TraderDef(String id, String displayName, String category, String faction, int level, StockRule stock, List<String> tradeIds, Map<String, List<String>> dialogue) implements RPGContent`.
  - `TraderRegistry(JavaPlugin, YamlLoader, Logger)`: `void reload()`, `Optional<TraderDef> trader(String)`, `List<TradeDef> tradesOf(TraderDef)`, `Optional<TradeDef> trade(String)`, `Collection<TraderDef> traders()`.

- [ ] **Step 1: tests**
  - `TraderParserTest.parsesCaveGoblin`: `id == "cave_goblin"`, `stock.scope() == PLAYER`, `stock.restockEvery() == Duration.ofMinutes(120)`, `tradeIds == List.of("cave_goblin_iron")`.
  - `TradeParserTest.parsesCaveGoblinIron`: costs `[minecraft:raw_iron ×8]`, result `[minecraft:emerald ×2]`, `maxUses == 5`, `price == null`.
  - `TradeParserTest.rejects` (parametrizado): sin `result`, `amount: 0`, `price.base: .nan`, `price.min > price.max`, `direction` desconocida → el parser lanza `IllegalArgumentException` con el campo en el mensaje.
  - `TradeParserTest.itemRefWithoutTypeIsVanilla`: `"RAW_IRON"` → `minecraft:raw_iron`.
  - `RegistryTest.unknownTradeIdIsSkippedWithWarning`: comerciante con `trades: [nope]` → carga con `tradesOf` vacío y un aviso en el `Logger`.
  - `BundledContentTest`: todos los YAML de `traders/` y `trades/` (sin `_`) parsean, y `_reference_full.yml` de cada carpeta también.
- [ ] **Step 2:** correr → FAIL (clases inexistentes).
- [ ] **Step 3:** implementar. `TraderRegistry` usa dos `ContentManager` de la Lib (`"traders"`, `"trades"`) y valida referencias tras cargar los dos. Contenido: `cave_goblin` exacto del encargo; `blacksmith` vende `minecraft:iron_pickaxe` por `3 minecraft:iron_ingot` + `price {currency: null, base: 120, min: 60, max: 240}`, `maxUses 3`, `TRADER`, `restock 60m`; `farmer` compra `16 minecraft:wheat` (`BUY_FROM_PLAYER`, `costs`) y paga `price.base 24` (min 12, max 48), `maxUses 10`, `PLAYER`, `restock 1d`.
- [ ] **Step 4:** tests → PASS.
- [ ] **Step 5:** Commit `traders: modelo y registro de comerciantes`.

### Task 3: Precio fijo y presupuestos

**Files:**
- Create: `.../pricing/{PriceCalculator,Quote,QuoteBook}.java`
- Test: `.../pricing/PriceCalculatorTest.java`, `.../pricing/QuoteBookTest.java`

**Interfaces:**
- Produces:
  - `final class PriceCalculator { static OptionalDouble price(TradeDef trade) }`: vacío si `price == null` o `base` no finito; si no, `clamp(base, min, max)`.
  - `record Quote(UUID id, UUID player, String traderId, String tradeId, int times, double unitPrice, Instant expires)`.
  - `QuoteBook(Clock, Duration ttl)`: `Quote issue(UUID player, String trader, String trade, int times, double unitPrice)`; `Optional<Quote> consume(UUID quoteId, UUID player)` — devuelve y borra; vacío si no existe, es de otro jugador o caducó.

- [ ] **Step 1: tests** — `PriceCalculatorTest`: `base 500, min 20, max 80 → 80`; `base -5, min 0, max 10 → 0`; `base 1e308, max 1e6 → 1e6`; sin `price` → vacío. `QuoteBookTest`: `consumeTwiceReturnsEmptySecondTime`; `expiredQuoteIsEmpty` (reloj +31 s con ttl 30 s); `otherPlayerCannotConsume`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traders: precio fijo y presupuestos`.

### Task 4: Almacenamiento SQL

**Files:**
- Create (copiados de `structures/.../storage/`, cambiando paquete, nombre del hilo a `RPGRoll-Traders-DB` y marcando `// shortcut: copia de Structures; subir a la Lib si un cuarto módulo la necesita`): `.../storage/{Database,Dialect,SqlWork}.java`
- Create: `.../storage/{Migrations,JournalRow,JournalState,MailRow,UsageRow,SqlTradeStore}.java`, `.../storage/TradeStore.java`
- Modify: `traders/build.gradle.kts` (`testImplementation` de `org.xerial:sqlite-jdbc:3.49.1.0` y `org.mariadb.jdbc:mariadb-java-client:3.5.11`)
- Test: `.../storage/SqlTradeStoreTest.java`

**Interfaces:**
- Produces:
  - `enum JournalState { PENDING, TAKEN, COMMITTED, ROLLED_BACK, MAILED, ABANDONED }`.
  - `record JournalRow(UUID tx, UUID player, String trader, String trade, JournalState state, byte[] taken /*ítems quitados, serializados*/, byte[] results, String currency, double money, long createdAt, long updatedAt)`.
  - `record MailRow(long id, UUID player, byte[] items, String currency, double money, String reason, long createdAt)`.
  - `record UsageRow(String scopeKey, String tradeId, int used, long windowStart)`.
  - `interface TradeStore`: `void saveJournal(JournalRow)` (upsert por `tx`); `List<JournalRow> openJournal()` (PENDING y TAKEN); `Optional<JournalRow> journal(UUID tx)`; `List<JournalRow> history(UUID player, int limit)`; `void addMail(MailRow)`; `List<MailRow> mail(UUID player)`; `void deleteMail(long id)`; `void saveUsage(UsageRow)`; `List<UsageRow> allUsage()`; `void deleteUsage(String scopeKey, String tradeId)`.
  - `SqlTradeStore implements TradeStore`: escrituras por `Database.submit` sin esperar; lecturas `.join()` solo al arrancar y en comandos de admin. `void flush()` espera la cola (lo llama `onDisable`).
  - `Migrations.LATEST = 1`; v1 crea `tx_journal`, `mailbox`, `stock_usage` (+ índices por `player`).

- [ ] **Step 1: tests** (SQLite en `@TempDir`, como `MoneyServiceTest` de Structures): `journalUpsertKeepsLastState`; `openJournalListsOnlyPendingAndTaken`; `mailRoundTrip` (bytes iguales, borrar deja vacío); `usageSurvivesReopen` (cerrar y abrir otra `Database` sobre el mismo fichero → mismo `UsageRow`).
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traders: almacenamiento SQL`.

### Task 5: Stock (usos y reposición)

**Files:**
- Create: `.../stock/{StockKey,StockService,Reservation}.java`
- Test: `.../stock/StockServiceTest.java`

**Interfaces:**
- Consumes: `TradeStore` (tarea 4), `TraderDef`/`TradeDef`/`StockRule` (tarea 2).
- Produces:
  - `record StockKey(String value)` con `static StockKey of(StockScope, String traderId, UUID player)` → `"player:<uuid>:<trader>"` o `"trader:<trader>"`.
  - `StockService(TradeStore, Clock, Duration reserveFor)`: `void load()`; `int remaining(StockKey, TraderDef, TradeDef, UUID player)` (`Integer.MAX_VALUE` si `maxUses == 0`; descuenta reservas vivas de **otros** jugadores); `Optional<Instant> restockAt(StockKey, TraderDef, TradeDef)`; `Optional<Reservation> reserve(StockKey, TraderDef, TradeDef, UUID player, int times)`; `void release(UUID player)`; `void consume(StockKey, TraderDef, TradeDef, int times)` (guarda `UsageRow`); `void restock(String traderId)` (borra usos de ese comerciante en todos los ámbitos).
  - Ventana: empieza en el primer uso tras estar llena; al pasar `windowStart + restockEvery` se cuenta como vacía. Así reiniciar no repone antes de tiempo.

- [ ] **Step 1: tests** — `fiveUsesThenEmpty` (cave_goblin: 5 `consume` → `remaining == 0`); `restocksAfter120Minutes` (reloj +119 min → 0; +120 min → 5); `restartKeepsUsage` (otra `StockService` con el mismo `TradeStore` falso → 0); `reservationHidesUnitsFromOthersNotFromOwner`; `reservationExpiresAfter15Seconds`; `releaseOnQuit` (`release(player)` → unidades visibles otra vez); `traderScopeIsSharedBetweenPlayers`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traders: usos y reposición`.

### Task 6: Monedas

**Files:**
- Create: `.../currency/{CurrencyAdapter,CurrencyResult,VaultCurrency,EconomyCurrency,NoCurrency,Currencies}.java`
- Modify: `traders/build.gradle.kts` (`compileOnly(project(":economy"))`, `testImplementation(project(":economy"))`)
- Test: `.../currency/EconomyCurrencyTest.java`, `.../currency/CurrenciesTest.java`

**Interfaces:**
- Produces:
  - `enum CurrencyResult { SUCCESS, INSUFFICIENT_FUNDS, UNAVAILABLE, UNKNOWN_CURRENCY }`.
  - `interface CurrencyAdapter`: `String name()`; `boolean has(UUID, String currency, double)`; `CurrencyResult withdraw(UUID, String currency, double, boolean buying, String description)`; `CurrencyResult deposit(UUID, String currency, double, boolean buying, String description)`; `String format(String currency, double)`.
  - `EconomyCurrency`: `EconomyAPI.get().wallet()`; `currency == null` → `currencies().defaultCurrency().id()`; `TransactionType.MARKET_BUY` si `buying`, si no `MARKET_SELL`; mapea `SUCCESS→SUCCESS`, `INSUFFICIENT_FUNDS→INSUFFICIENT_FUNDS`, `UNKNOWN_CURRENCY→UNKNOWN_CURRENCY`, el resto `→UNAVAILABLE`; `has` con saldo `NaN` → false.
  - `VaultCurrency`: `VaultEconomy.get()`; ignora `currency`; sin proveedor → `UNAVAILABLE`.
  - `Currencies.select(PluginManager)`: Economy activa → `EconomyCurrency`; si no, Vault con proveedor → `VaultCurrency`; si no, `NoCurrency` (todo `UNAVAILABLE`, y los intercambios con `price` se muestran desactivados).

- [ ] **Step 1: tests** — `EconomyCurrencyTest.mapsEveryEconomyResult` (con `WalletService` simulado); `nanBalanceIsNotEnough`; `CurrenciesTest.prefersEconomyThenVaultThenNone`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traders: monedas por Economy o Vault`.

### Task 7: Ítems: crear, reconocer e inventario

**Files:**
- Create: `.../item/{ItemFactory,ItemMatcher,TradeInventory,PlayerTradeInventory,ItemCodec}.java`
- Test: `.../item/ItemMatcherTest.java`, `.../item/PlayerTradeInventoryTest.java`

**Interfaces:**
- Produces:
  - `ItemFactory`: `Optional<ItemStack> create(ItemRef ref, int amount)` vía `Things.resolve(Things.sources(Things.Give.class), ref.toString())`.
  - `ItemMatcher`: `boolean matches(ItemStack stack, ItemRef ref)`. `minecraft` → material igual **y** `PaymentItems.isPlain(stack)`; `item` → PDC `new NamespacedKey("rpgroll-items","item-id")` igual a `ref.id()`; otro tipo → `stack.isSimilar(muestra creada por ItemFactory)`.
  - `interface TradeInventory`: `int count(ItemRef)`; `boolean canFit(List<ItemStack> toAdd, List<ItemStackDef> freedBy)` (simula sobre una copia del almacenamiento, tras quitar lo que se paga); `List<ItemStack> take(ItemRef, int amount)` (devuelve las pilas exactas quitadas); `List<ItemStack> give(List<ItemStack>)` (devuelve lo que no cupo); `void restore(List<ItemStack>)`.
  - `PlayerTradeInventory(Player, ItemMatcher)` sobre `getStorageContents()`.
  - `ItemCodec`: `byte[] encode(List<ItemStack>)` / `List<ItemStack> decode(byte[])` con `ItemStack.serializeAsBytes` en Base64 por línea.

- [ ] **Step 1: tests** (ItemStack y meta simulados con Mockito, como `ShopManagerTest` de Economy) — `plainEmeraldMatches`; `renamedEmeraldDoesNotMatch`; `itemsGemOnEmeraldDoesNotMatchVanilla` (PDC no vacío); `itemsIdMatchesByPdc`; `canFitAccountsForPaidSlots` (inventario lleno salvo lo que se paga → true); `fullInventoryCannotFit`; `takeReturnsExactStacksAcrossSlots`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traders: ítems e inventario`.

### Task 8: Transacción, buzón y reconciliación

**Files:**
- Create: `.../trade/{TradeRequest,TradeOutcome,TradeTransactionService,Mailbox,Reconciler}.java`
- Test: `.../trade/TradeTransactionServiceTest.java`, `.../trade/ReconcilerTest.java`, `.../trade/fakes/{FakeInventory,FakeCurrency,MemoryTradeStore}.java`

**Interfaces:**
- Consumes: `QuoteBook`, `PriceCalculator` (3), `TradeStore`, `JournalRow`, `MailRow` (4), `StockService`, `StockKey` (5), `CurrencyAdapter` (6), `TradeInventory`, `ItemFactory`, `ItemCodec` (7).
- Produces:
  - `record TradeRequest(UUID player, TraderDef trader, TradeDef trade, UUID quoteId, TradeInventory inventory)`.
  - `enum TradeOutcome { SUCCESS, MAILED, NO_STOCK, NO_SPACE, MISSING_ITEMS, INSUFFICIENT_FUNDS, ECONOMY_UNAVAILABLE, QUOTE_INVALID, PRICE_CHANGED, BUSY, DISABLED }`.
  - `TradeTransactionService(TradeStore, StockService, QuoteBook, CurrencyAdapter, ItemFactory, ItemCodec, Clock, double quoteTolerance)`: `TradeOutcome execute(TradeRequest)`. Hace §5 de la spec una vez por cada `times` del presupuesto, todo en la misma llamada; se detiene en el primer fallo y devuelve el resultado de la última vuelta (la primera vuelta que falla no cobra nada). `Set<UUID>` de jugadores en curso → `BUSY` si se reentra.
  - Descripción del dinero: `traders:<trader>:<trade>:<tx>`.
  - La reserva del propio jugador cuenta como stock suyo; al terminar `execute` (bien o mal) se llama a `StockService.release(player)`.
  - `Mailbox(TradeStore, CurrencyAdapter, ItemCodec)`: `void post(UUID, List<ItemStack>, String currency, double money, String reason)`; `int deliver(UUID player, TradeInventory)` (entrega lo que cabe; lo que no, se queda).
  - `Reconciler(TradeStore, Mailbox, Clock)`: `int reconcile()` al arrancar: `TAKEN` → resultados al buzón y fila `MAILED`; `PENDING` → `ABANDONED`.

- [ ] **Step 1: tests** (`TradeTransactionServiceTest`, con los falsos):
  - `caveGoblinIronSucceeds`: 8 raw_iron → 2 emerald, `remaining` pasa de 5 a 4, fila `COMMITTED`.
  - `fullInventoryTakesNothing`: `NO_SPACE`, inventario y saldo iguales.
  - `economyUnavailableRestoresItems`: blacksmith, `FakeCurrency` devuelve `UNAVAILABLE` → `ECONOMY_UNAVAILABLE`, los 3 iron_ingot vuelven, fila `ROLLED_BACK`.
  - `insufficientFunds`: nada se mueve.
  - `noStock`: tras 5 usos → `NO_STOCK`.
  - `sameQuoteTwiceTradesOnce`: segundo `execute` con el mismo `quoteId` → `QUOTE_INVALID`.
  - `priceChangedIsRejected`: precio distinto del presupuesto por encima de la tolerancia → `PRICE_CHANGED`.
  - `failureWhileGivingGoesToMailbox`: `FakeInventory.give` lanza → `MAILED`, buzón con los 2 emerald, fila `MAILED`.
  - `buyFromPlayerDepositsMoney`: farmer, 16 wheat → +24, `deposit` con `buying=false`.
  - `timesStopsAtFirstFailure`: `times=8` con 5 usos → 5 hechos, `NO_STOCK`.
  - `ReconcilerTest`: `takenRowGoesToMailboxOnce` (dos `reconcile()` → un solo correo); `pendingRowIsAbandoned`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traders: transacción segura, buzón y reconciliación`.

### Task 9: Ofertas y menús

**Files:**
- Create: `.../trade/{TradeEngine,OfferView,OfferState}.java`
- Create: `.../gui/{ShopMenu,ConfirmMenu,MailboxMenu,HubMenu,MenuIcons}.java`, `traders/src/main/resources/gui.yml`
- Create: `.../listener/SessionListener.java`
- Test: `.../trade/TradeEngineTest.java`, `.../gui/LeftClickOnlyTest.java`

**Interfaces:**
- Produces:
  - `enum OfferState { AVAILABLE, SOLD_OUT, NO_CURRENCY, BROKEN }` (`BROKEN` = algún `ItemRef` no se puede crear; se avisa una vez en consola).
  - `record OfferView(TradeDef trade, OfferState state, OptionalDouble unitPrice, int remaining, Optional<Instant> restockAt)`.
  - `TradeEngine(TraderRegistry, StockService, CurrencyAdapter, ItemFactory)`: `List<OfferView> offers(UUID player, TraderDef trader)`.
  - Menús (`extends InventoryGUI` de la Lib, `MenuSkin.get("traders")`):
    - `ShopMenu(Player, TraderDef, ...)`: 54 casillas, 45 ofertas por página, flechas, agotado en gris con «repone a las HH:mm».
    - `ConfirmMenu`: costos, resultado, precio; botones `1`, `8`, `64`, `máx`; al elegir cantidad pide `QuoteBook.issue` y `StockService.reserve`; «Confirmar» llama a `execute` y muestra el `TradeOutcome` con `lang`.
    - `MailboxMenu`: botón «Recoger todo» → `Mailbox.deliver`.
    - `HubMenu`: «Buzón» e «Historial» (historial = últimas 10 filas en el chat).
    - Todos: `event.setCancelled(true)` siempre; si `event.getClick() != ClickType.LEFT`, no hacen nada más.
  - `SessionListener`: al entrar, `Mailbox.deliver` y aviso si queda algo; al salir o cerrar `ConfirmMenu`, `StockService.release`.

- [ ] **Step 1: tests** — `TradeEngineTest`: `soldOutShowsRestockTime`; `priceWithoutCurrencyIsNoCurrency`; `unknownItemRefIsBroken`. `LeftClickOnlyTest`: con `InventoryClickEvent` simulado y `ClickType.SHIFT_LEFT`/`RIGHT` sobre «Confirmar» → `execute` no se llama y el evento queda cancelado.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS.
- [ ] **Step 5:** Commit `traders: ofertas y menús`.

### Task 10: Comandos y arranque completo

**Files:**
- Create: `.../command/TradersCommand.java`
- Modify: `TradersPlugin.java`, `command-words.yml`, `lang/*.yml`
- Test: `.../command/TradersCommandTest.java`

**Interfaces:**
- Consumes: todo lo anterior.
- Produces: `/rpgtraders` registrado con `BrigadierCommands.register(this, "rpgtraders", ..., "rpgtraders.use")`:
  - `menu` → `HubMenu`; `history` → últimas 10 en el chat;
  - `open <comerciante> [jugador]` (`rpgtraders.admin.open`; desde consola exige jugador) → `ShopMenu`;
  - `restock <comerciante|all>` (`rpgtraders.admin.restock`);
  - `audit tx <id>` (`rpgtraders.admin.audit`) → estado de la fila del diario;
  - `reload` (`rpgtraders.admin.reload`) → registro, idioma y ajustes; no cierra la base de datos.
- Arranque en `onEnable`: licencia → copiar recursos → abrir `Database` → `StockService.load()` → `Reconciler.reconcile()` (log con el número) → `Currencies.select` **un tick después** (Economy y Vault registran sus servicios en su `onEnable`) → registrar listeners y comando. `onDisable`: `release` de todas las reservas, `SqlTradeStore.flush()`, `Database.close()`.

- [ ] **Step 1: tests** — `openUnknownTraderSaysSo`; `openFromConsoleNeedsPlayer`; `restockAllClearsUsage` (con `StockService` simulado); `subcommandsNeedTheirPermission`.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** `./gradlew :traders:test` completo → PASS.
- [ ] **Step 5:** Commit `traders: comandos y arranque`.

### Task 11: Prueba en el banco (con OK de Sack)

- [ ] **Step 1:** Pedir a Sack el OK para `./gradlew :traders:build` (jar de desarrollo). Sin OK, parar aquí.
- [ ] **Step 2:** Banco local Paper 26.1.2 con RPGRoll-Lib, Traders, Vault + EssentialsX (o similar) y, en una segunda pasada, RPGRoll-Economy. Nunca en el servidor de producción.
- [ ] **Step 3:** Con un jugador real (o bot) comprobar: cave_goblin 5 veces y la sexta agotado; blacksmith con dinero; farmer pagando; inventario lleno; quitar el proveedor de Vault en caliente (fallo de economía); `kill` del proceso a mitad de pruebas y arrancar → usos iguales y nada perdido; un NPC de RPGRoll-NPCs con `COMMAND: rpgtraders open cave_goblin {player}`.
- [ ] **Step 4:** Anotar resultados en `docs/traders/QA-fase2.md` y commit con el OK de Sack.
