# RPGRoll Traders — fase 4 (0.3): stock, precios dinámicos y arbitraje — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Estado:** aprobado por Sack el 2026-12-17 para las tareas 1 a 9 (commits locales, sin jar). Hechas el 2026-12-19. De
la tarea 10 está hecho el banco (`docs/traders/QA-fase4.md`); falta el cliente. Para retomar el trabajo, empezar por `docs/traders/CONTINUAR.md`.

**Goal:** Cada comerciante tiene su propio stock, ofertas que rotan y precios que se mueven con la demanda, y el plugin
avisa si la suma de intercambios, recetas y tiendas permite ganar dinero sin fin.

**Architecture:** Todo lo que depende del tiempo (reposición, rotación, ofertas, caída de la demanda) se **calcula al
consultarlo**, con hora absoluta o con semilla: sin tareas periódicas, y un reinicio no cambia nada. El precio sale de un
solo sitio (`PricingService`) que usan el menú, la confirmación y la transacción. El detector trabaja con un grafo de
datos puros; leer recetas y tiendas queda aparte.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.14, JUnit 5.11.4 + Mockito 5.15.2. RPGRoll-Economy, opcional.

**Spec:** `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md`, §5 (presupuesto), §6, §7, §13 y §14
(`audit arbitrage`).

## Decisiones tomadas al planear [Claude] — para que Sack las apruebe

1. **Regla contra inflar y vender.** Con la fórmula de §7.1 tal cual, un jugador compra mucho, sube él mismo el precio y
   vende más caro. Por eso la demanda solo **encarece la compra** y solo **abarata la venta**: la demanda nunca baja una
   compra del precio de referencia ni sube una venta por encima de él. El diferencial (`min-spread`) se mide contra lo
   más barato que ese jugador podría comprar el mismo ítem a ese comerciante.
2. **Sin `smoothing`.** El tope de cambio por hora y la caída gradual ya suavizan. Un suavizado que retrasa el precio
   vuelve a abrir la trampa del punto 1.
3. **`max-change-per-cycle` limita solo la demanda propia de Traders.** El mercado de Economy ya tiene sus frenos.
4. **`estación` y `evento` valen 1** hasta la fase 8 (Seasons). Si el precio sale del mercado de Economy, su región y su
   estación sí cuentan, porque las aplica Economy.
5. **El descuento** es el de `Prices.discount(jugador, null)` de la Lib (carisma) más la oferta especial, con el tope
   `max-discount`. El de facción y reputación llega en la fase 5.
6. **Economy no cambia.** `EconomyAPI` no da acceso a la tienda del servidor, así que el detector lee
   `plugins/RPGRoll-Economy/server-shop/*.yml` con `ServerShopCategoryParser`, que es público.
7. **Se cobra el precio que el jugador vio.** Hoy se cobra el actual aunque la tolerancia permita una diferencia.
   `quote-tolerance` pasa a ser una fracción (`0.02` = 2 %). Con precios que se mueven, `0.0` mostraría «el precio
   cambió» muchas veces. El valor `0.0` que ya haya en un `config.yml` se respeta.
8. **`UNIQUE` funciona**: una vez por jugador para siempre, con cualquier comerciante. `RANDOM` y `UNLOCKABLE` siguen
   como `REPEATABLE`: para salir a veces está la rotación, y los desbloqueos son de la fase 5.
9. **Sin `stock.yml`** (§13 lo nombra): los valores por defecto caben en los del comerciante.
10. **Límite conocido del detector**: un intercambio que entrega varias cosas a la vez se mira cosa por cosa, así que un
    ciclo que necesite vender las dos puede pasar sin aviso. Se deja con un comentario `shortcut:`.
11. **El detector usa el precio base del mercado, no el más bajo posible.** Con el mercado de Economy hundido, comprar 16 de
    trigo en `/tienda` puede costar 8 y el agricultor paga 24. Con el precio mínimo, el aviso saldría siempre; lo que
    limita esa ganancia es `max-uses` (10 al día por jugador), no el detector. El comando lo dice en una línea.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nunca en `E:\Dev\RPGRoll`. Sin subagentes.
- `:traders` pasa a `version = "0.3.0"` (`build.gradle.kts` y `plugin.yml`). `:common` y `:economy` no se tocan.
- Economy solo se toca desde `currency/EconomyCurrency`, `pricing/EconomyMarket` y `arbitrage/ServerShopEdges`. La
  comprobación de que el plugin está activo vive **fuera** de esas clases.
- Todo lo ajustable, en YAML. Nada de tiempos, multiplicadores ni topes fijos en el código.
- Los archivos de contenido de la 0.2.0 siguen valiendo sin tocarlos.
- Las claves `player:<uuid>:<comerciante>` y `trader:<comerciante>` de `stock_usage` no cambian de forma.
- Nunca `NaN`, infinito ni precio negativo. Los precios se redondean a céntimos: la compra hacia arriba, la venta hacia
  abajo. Una compra con `base` mayor que 0 nunca baja de 0.01.
- Textos en `lang/` es, en y pt_BR. Comentarios en español.
- `./gradlew :traders:test --offline` sin preguntar. Jar, push, merge, tienda y servidor: cada uno con el OK de Sack.
- `git add` solo de los archivos de la tarea, sin `--force`. Sin líneas de atribución.

## Review Focus

1. **Comprar mucho y vender al mismo comerciante** (con descuento, con oferta, con Economy y sin él): nunca deja
   ganancia. Tests en la tarea 4.
2. **La oferta rota o caduca con la confirmación abierta**: no se cobra, se avisa y se vuelve a la tienda. Tests en la 6.
3. **Dos jugadores y la última unidad `GLOBAL`**, en dos comerciantes distintos: solo uno la consigue. Test en la 2.
4. **Reloj atrasado** (cambio de hora o reloj corregido): ni se repone de golpe ni queda bloqueado. Tests en la 2 y la 5.
5. **Economy se recarga o se quita el producto del mercado con el servidor en marcha**: se usa `price.base` y se avisa una
   vez. Test en la 5.

---

### Task 1: YAML de stock, rotación, ofertas y `economy.yml`

**Files:**
- Create: `traders/src/main/java/com/sack/rpgroll/traders/model/{RestockRule,RotationDef,SpecialDef}.java`
- Create: `traders/src/main/java/com/sack/rpgroll/traders/registry/{StockParser,EconomySettings}.java`
- Create: `traders/src/main/resources/economy.yml`
- Modify: `model/{StockRule,TraderDef,TradeDef,PriceDef}.java`, `registry/{TraderParser,TradeParser,TraderRegistry}.java`,
  `TradersPlugin.java` (copiar `economy.yml`)
- Test: `registry/{StockParserTest,EconomySettingsTest,TraderParserTest,TradeParserTest,RegistryTest}.java`

**Interfaces (Produces):**

```java
/** Exactamente uno de every, at o min+max. amount 0 = repone todo. */
record RestockRule(Duration every, LocalTime at, Duration min, Duration max, int amount)
/** restock null = no se repone solo. perDay 0 = sin límite. */
record StockRule(StockScope scope, RestockRule restock, int perDay)
record RotationDef(List<String> pool, int show, Duration every)
record SpecialDef(double chance, double discount, Duration duration)
/** market null = sin mercado. */
record PriceDef(String currency, double base, double min, double max, String market, int marketUnits)
// TraderDef gana RotationDef rotation (null = sin rotación)
// TradeDef gana StockRule stock (null = la del comerciante) y SpecialDef special (null = sin ofertas)
static EconomySettings EconomySettings.parse(ConfigurationSection)  // inválido: IllegalArgumentException "economy.yml: <ruta> ..."
List<TradeDef> TraderRegistry.poolOf(TraderDef)
```

YAML del comerciante: `stock: { scope, restock: { every | at | min+max, amount }, per-day }` y
`rotation: { pool: [...], show: 4, every: 1d }`. Del intercambio: `stock:` igual,
`special: { chance, discount, duration }`, `price.market` y `price.market-units`.

`economy.yml` de fábrica:

```yaml
max-price: 1000000
max-discount: 0.40
min-spread: 0.10
stock-factor: 0.25
demand: { enabled: true, per-trade: 0.01, max: 0.50, half-life: 6h, max-change-per-hour: 0.10 }
rarities: { common: 1.0, uncommon: 1.0, rare: 1.0, epic: 1.0, legendary: 1.0 }
levels: { 1: 1.0 }        # un nivel sin línea usa la del nivel inferior más cercano
arbitrage: { on-start: true, on-cycle: warn }   # warn | disable
```

- [ ] **Step 1:** tests que fallan. Los tres comerciantes de 0.2.0 se leen igual (`every` 120m, 60m y 1d, `perDay` 0,
  `rotation` null). Se rechaza, con el id y el campo en el mensaje: `every` junto con `at`, `min` mayor que `max`, `amount`
  negativo, `at: "25:00"`, `show` menor que 1, `discount` fuera de (0, 1), `chance` fuera de [0, 1], y `price.market` con
  varios ítems y sin `market-units`. Con un solo ítem, `market-units` es su cantidad. `min-spread: 2` se rechaza.
- [ ] **Step 2:** correrlos → FAIL por clases que no existen. **Step 3:** implementar.
- [ ] **Step 4:** `TraderRegistry`: un id de `pool` que no existe se salta con aviso; se quita el aviso de `GLOBAL`; dos
  comerciantes con distinta reposición para el mismo intercambio `GLOBAL` sin `stock:` propio → aviso con los dos ids.
- [ ] **Step 5:** `./gradlew :traders:test --offline` → PASS. Commit `traders: YAML de stock, rotación, ofertas y economía`.

### Task 2: Stock por ejemplar, global, único y límites diarios

**Files:**
- Create: `model/TraderVisit.java`, `stock/Restock.java`
- Modify: `stock/{StockKey,StockService}.java`, `spawn/TraderSpawnService.java`
- Test: `stock/{RestockTest,StockServiceTest}.java`, `spawn/TraderSpawnServiceTest.java`

**Interfaces (Produces):**

```java
/** Con qué comerciante se trata. instance null = abierto por comando o por un NPC. */
record TraderVisit(TraderDef trader, UUID instance)

static StockKey StockKey.of(TraderVisit visit, TradeDef trade, UUID player)
// PLAYER → player:<uuid>:<comerciante>      TRADER → trader:<comerciante>[:<ejemplar>]
// GLOBAL → global                           UNIQUE → unique:<uuid>

/** Usos que siguen contando y próxima reposición. Pura. seed = clave|intercambio. */
static Restock.State Restock.at(RestockRule rule, int used, long windowStart, long now, ZoneId zone, String seed)
record Restock.State(int used, long windowStart, OptionalLong next)

StockService(TradeStore, Clock, Duration reserveFor, ZoneId zone)
int remaining(TraderVisit, TradeDef, UUID player)      // el menor entre stock, límite del intercambio y del comerciante
Optional<Instant> restockAt(TraderVisit, TradeDef, UUID player)   // la del límite que esté agotado
Optional<Reservation> reserve(TraderVisit, TradeDef, UUID player, int times)
void consume(TraderVisit, TradeDef, UUID player, int times)
double ratio(TraderVisit, TradeDef, UUID player)       // quedan / máximo, en [0,1]; 1 sin límite. Sin contar reservas
void forget(UUID instance)
```

Los límites diarios son filas `day:<uuid>:<comerciante>` con el intercambio, o `*` para el del comerciante; cuentan si
`window_start` cae en el día de hoy en `zone`. `UNIQUE` deja un solo uso. `restock <comerciante>` borra sus filas
`player:`, `trader:` y las `global` de sus intercambios; no toca `unique:` ni `day:`. Si `now` es anterior a
`window_start`, la ventana se trata como empezada en `now`: ni repone ni bloquea.

- [ ] **Step 1:** `RestockTest`, que falla. `every` 120m con `amount` 0 repone todo a los 120m. Con `amount` 2 y 5 usados:
  a los 120m quedan 3 usados, a los 240m 1 y a los 360m 0. `at` 06:00 usado a las 05:59 repone a las 06:00, y usado a las
  06:01, al día siguiente. `min`/`max` da siempre la misma hora para la misma semilla y dentro del rango. Sin regla no hay
  `next`. Reloj atrasado una hora: mismos usos y `next` en el futuro.
- [ ] **Step 2:** `StockServiceTest`, que falla. Dos ejemplares de un `TRADER` no comparten usos; abierto por comando usa la
  fila antigua `trader:<id>`. `GLOBAL` con una unidad en dos comerciantes: la reserva de A deja 0 para B, y al soltarla, 1.
  `UNIQUE`: 0 tras un uso, también con otro comerciante y tras `restock`. `per-day: 2`: al tercero, 0; al cambiar el día, 2.
  `forget` borra solo las filas de ese ejemplar. Los diez tests que ya existen siguen pasando con la firma nueva.
- [ ] **Step 3:** correr → FAIL. **Step 4:** implementar. `load()` borra las filas `day:` de otros días.
- [ ] **Step 5:** `TraderSpawnService` llama a `forget` al quitar o caducar un ejemplar; al cargar, se borran las filas de
  ejemplares que ya no existen (los temporales de antes del reinicio). Test: caducar un temporal borra su fila.
- [ ] **Step 6:** PASS. Commit `traders: stock por ejemplar y global, reposición completa, únicos y límites diarios`.

### Task 3: Rotación y ofertas especiales

**Files:**
- Create: `trade/OfferSchedule.java`
- Test: `trade/OfferScheduleTest.java`

**Interfaces (Produces):**

```java
OfferSchedule(TraderRegistry, Clock, ZoneId)
List<TradeDef> trades(TraderDef)                 // los fijos y después los de la rotación de este periodo
Optional<Instant> rotatesAt(TraderDef)
Optional<Special> special(TraderDef, TradeDef)
record Special(double discount, Instant until)
```

Periodo = `floorDiv(ahora + desfase de la zona, duración)`, así que `1d` cambia a medianoche. Selección: barajar `pool` con
`Random` sembrado con un hash estable de `comerciante|periodo` (SHA-256, no `String.hashCode`) y tomar `show`. Oferta:
activa si el primer `double` de la semilla `comerciante|intercambio|tramo` es menor que `chance`.

- [ ] **Step 1:** tests que fallan. Mismo periodo → misma lista en dos instancias distintas. `show: 2` de un `pool` de 5 →
  2 distintos. En 50 periodos seguidos salen los 5. `show` mayor que el `pool` → todos. Un intercambio fijo que también esté
  en `pool` sale una vez. `1d` en `America/Mexico_City` cambia a las 00:00 locales. `chance` 0 → nunca; 1 → siempre, con
  `until` al final del tramo; 0.25 en 10 000 tramos → entre 23 % y 27 %.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS. Commit `traders: rotación y ofertas especiales`.

### Task 4: Fórmula del precio

**Files:**
- Create: `pricing/{PricingService,Customer,Reference}.java`
- Delete: `pricing/PriceCalculator.java` y su test, al acabar la tarea 6 (sus cuatro casos pasan al nuevo)
- Test: `pricing/PricingServiceTest.java`

**Interfaces (Produces):**

```java
/** at: dónde está el jugador, para la región de Economy (puede ser null). discount: en [0,1]. */
record Customer(UUID id, double discount, Location at)
/** Precio de referencia del intercambio y el que tocaría ahora por oferta y demanda. */
record Reference(double anchor, double current)
record PricedTrade(TraderDef trader, TradeDef trade, Customer customer)

PricingService(Supplier<EconomySettings>, TraderRegistry, StockService, OfferSchedule,
               Function<PricedTrade, Reference> references)
OptionalDouble price(TraderVisit, TradeDef, Customer)   // vacío: sin price o no calculable
double lowestBuy(TraderDef, TradeDef, double discount)  // sin demanda ni stock: lo usan el diferencial y el detector
double highestSell(TraderDef, TradeDef, double discount)
```

```
d       = min(max-discount, descuento del jugador + oferta activa)
compra  = max(ancla, actual) × rareza × nivel × (1 + stock-factor × (1 − ratio)) × (1 − d)
venta   = min(ancla, actual) × rareza × nivel × (1 − stock-factor × (1 − ratio)) × (1 + d)
después: recorte a [min, min(max, max-price)]
venta   = min(venta, cantidad × compra más barata por unidad × (1 − min-spread))
```

La última línea se aplica si el mismo comerciante (fijos **y** `pool` entero) vende ese ítem solo por dinero, en la misma
moneda; gana a `price.min`. «Compra más barata» = `lowestBuy` con el descuento del jugador más el mayor descuento de oferta
posible de ese intercambio, dentro de `max-discount`.

- [ ] **Step 1:** tests que fallan. Base 40, sin nada activo → 40.00. Stock a la mitad con factor 0.25 → compra 45.00,
  venta 35.00. Actual 60 con ancla 40 → compra 60, venta 40; actual 20 → compra 40, venta 20. Descuento 0.9 con tope 0.4 →
  24.00. Compra a 10 y venta a 12 en el mismo comerciante, con spread 0.10 → la venta paga 9.00. Base 0 → 0. `NaN` o
  infinito en `current` → se usa el ancla. 10.001 → compra 10.01, venta 10.00.
- [ ] **Step 2:** test de propiedad, que falla: 2 000 casos con semilla fija (ancla, actual antes y después, stock,
  descuento, oferta, `min`/`max`). Comprar N y vender N al mismo comerciante nunca deja más dinero que al principio.
- [ ] **Step 3:** FAIL. **Step 4:** implementar. **Step 5:** PASS. Commit `traders: fórmula del precio con diferencial`.

### Task 5: Demanda propia y mercado de Economy

**Files:**
- Create: `pricing/{DemandService,MarketAdapter,EconomyMarket}.java`, `storage/DemandRow.java`
- Modify: `storage/{Migrations,TradeStore,SqlTradeStore}.java`, `fakes/MemoryTradeStore.java`
- Test: `pricing/{DemandServiceTest,EconomyMarketTest}.java`, `storage/{MigrationsTest,SqlTradeStoreTest}.java`

**Interfaces (Produces):**

```java
record DemandRow(String trader, String trade, double value, long updatedAt, long windowStart, double windowChange)
// TradeStore gana: void saveDemand(DemandRow); List<DemandRow> allDemand();

DemandService(TradeStore, Clock, Supplier<EconomySettings>)   // load() al arrancar
double pressure(String trader, String trade)                  // en [0, demand.max], ya con la caída
void record(String trader, String trade, int times)

interface MarketAdapter {                                     // NONE: siempre vacío y no apunta nada
    Optional<Reference> reference(PriceDef price, Location at);
    void record(PriceDef price, Direction direction, int times);
}
```

Presión = fracción del precio: cada uso suma `per-trade`, sin pasar de `max` ni de `max-change-per-hour` en una hora, y se
reduce a la mitad cada `half-life`. Referencia propia: en compra `current = ancla × (1 + presión)`; en venta,
`ancla × (1 − presión)`. `EconomyMarket`: `r = price(p, at) / price(p)`, `anchor = basePrice × r × unidades`,
`current = price(p, at) × unidades`; vacío (y un aviso por id) si el producto no existe o su moneda no es la del
intercambio. `record` llama **una** vez a `recordBuy` o `recordSell` con `unidades × times`: cada llamada escribe el archivo
entero de Economy.

- [ ] **Step 1:** tests que fallan. `per-trade` 0.01: 5 usos → 0.05; tras 6h → 0.025. 30 usos seguidos → 0.10 por el tope
  por hora; una hora después se puede subir más. Nunca pasa de 0.50. Reloj atrasado: el valor no crece. `enabled: false` → 0.
  Recargar desde el almacén da lo mismo. Mercado: precio 12 con base 10 y 8 unidades → ancla 80, actual 96; producto
  borrado → vacío y un solo aviso en dos llamadas; excepción de Economy → vacío.
- [ ] **Step 2:** migración v3 `price_demand(trader, trade, value, updated_at, window_start, window_change)` con clave
  `(trader, trade)`. Tests: una base v2 con diario, usos y ejemplares los conserva y deja copia `data-2-*.db`; base nueva
  sin copia; correrla dos veces no hace nada.
- [ ] **Step 3:** FAIL. **Step 4:** implementar. **Step 5:** PASS. Commit `traders: demanda propia y mercado de Economy`.

### Task 6: Motor, confirmación y transacción

**Files:**
- Modify: `trade/{TradeEngine,OfferView,TradeRequest,TradeOutcome,TradeTransactionService}.java`,
  `gui/{ShopMenu,ConfirmMenu,TradersServices}.java`, `listener/TraderBodyListener.java`, `command/TradersCommand.java`,
  `TradersPlugin.java`, `config.yml`, `lang/*.yml`
- Test: `trade/{TradeEngineTest,TradeTransactionServiceTest}.java`, `gui/LeftClickOnlyTest.java`,
  `listener/TraderBodyListenerTest.java`, `command/TradersCommandTest.java`

**Interfaces:**
- Consumes: lo que producen las tareas 1 a 5.
- Produces: `OfferView` con `Optional<Special> special`; `TradeOutcome.NOT_OFFERED`;
  `boolean TradeEngine.offered(TraderVisit, TradeDef)`;
  `TradeRequest(TraderVisit visit, TradeDef trade, Customer customer, UUID quoteId, TradeInventory inventory)`.

- [ ] **Step 1:** tests que fallan. Motor: lista la rotación del periodo, el precio de `PricingService` y la oferta activa.
  Transacción: intercambio que ya rotó → `NOT_OFFERED`, sin cobrar y con la reserva suelta. Precio visto 40 y actual 40.5
  con tolerancia 0.02 → cobra **40**; actual 42 → `PRICE_CHANGED`. 5 veces → cobra las 5 el precio visto y apunta demanda
  5, en una sola llamada. Cobro fallido → no apunta demanda. Un fallo al apuntar en el mercado no rompe la venta ya hecha.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. El clic en un cuerpo pasa su ejemplar; comando y NPC, `null`.
  `quote-tolerance: 0.02` de fábrica, con su comentario. `reload` vuelve a leer `economy.yml`; si está roto, se avisa y
  siguen los valores anteriores.
- [ ] **Step 4:** menús: oferta con `shop.special` («Oferta: −{percent} % hasta las {time}»), hora de la próxima rotación en
  el botón de cerrar (`shop.rotates`) y `outcome.not_offered`. Las tres lenguas.
- [ ] **Step 5:** PASS. Commit `traders: rotación, ofertas y precio dinámico en la tienda`.

### Task 7: Detector de arbitraje

**Files:**
- Create: `arbitrage/{Edge,ArbitrageDetector,Cycle}.java`
- Test: `arbitrage/ArbitrageDetectorTest.java`

**Interfaces (Produces):**

```java
/** Gastando todos los inputs se obtiene output. tradeKey null = receta o tienda; si no, "comerciante/intercambio". */
record Edge(String label, String tradeKey, Map<String, Double> inputs, String output, double amount)
record Cycle(String node, double gain, List<Edge> steps)      // gain 1.12 = 12 % por vuelta
static List<Cycle> ArbitrageDetector.find(List<Edge> edges)
```

Nodos: `money:<moneda>` e ítems `tipo:id`. Bellman-Ford no vale con varios ingredientes, así que, por cada nodo que toca
un intercambio de Traders: su coste es 1 y el de los demás, infinito; se baja el coste de cada salida a la suma de sus
entradas dividida por la cantidad, hasta que nada baje o en 64 vueltas como máximo. Si el propio nodo se consigue por menos
de `1 − 1e-6`, hay ciclo; se para ahí, y los pasos salen de la mejor arista guardada por nodo. El coste inicial del nodo no
se sustituye: solo se compara. Se descartan los ciclos sin ningún intercambio de Traders y los repetidos (mismo conjunto de
aristas).

- [ ] **Step 1:** tests que fallan. 8 hierro → 1 bloque y 1 bloque → 9 hierro da un ciclo de ganancia 1.125 con sus dos
  pasos. 9 por 9, ninguno. Dinero → ítem → dinero con pérdida, ninguno; con ganancia, uno. Un ciclo que además gasta un
  ítem que no se puede conseguir desde ese nodo, ninguno. Un ciclo solo de recetas, ninguno. 3 000 aristas al azar con
  semilla fija terminan en menos de 5 s.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. **Step 4:** PASS. Commit `traders: detector de arbitraje`.

### Task 8: De dónde salen las aristas, comando y desactivación

**Files:**
- Create: `arbitrage/{TradeEdges,RecipeEdges,ServerShopEdges,ArbitrageAudit}.java`
- Modify: `trade/TradeEngine.java`, `command/TradersCommand.java`, `TradersPlugin.java`, `lang/*.yml`
- Test: `arbitrage/{TradeEdgesTest,ServerShopEdgesTest,ArbitrageAuditTest}.java`, `command/TradersCommandTest.java`

**Interfaces (Produces):**

```java
ArbitrageAudit(Supplier<List<Edge>> collect, Executor async, Executor main, Supplier<EconomySettings>, Logger)
void run(Consumer<List<Cycle>> done)     // collect en el hilo principal; la búsqueda, fuera
Set<String> disabled()                   // claves "comerciante/intercambio"
```

- `TradeEdges`: todos los intercambios, `pool` incluido, con `lowestBuy` y `highestSell` a `max-discount`.
- `RecipeEdges`: `Bukkit.recipeIterator()` (con y sin forma, hornos, cortapiedras y herrería) y los `RecipeSource` de la Lib.
  Un hueco con varias opciones da una arista por opción si la receta tiene un solo tipo de hueco; si no, usa la primera. Un
  ítem con datos propios y sin `rpgroll-items:item-id` se salta. El combustible no se cuenta.
- `ServerShopEdges`: los YAML de Economy (decisión 6), con `buy` y `sell`; las líneas con `market` usan `basePrice` y
  `server-shop.market-sell-ratio`. A los dos lados se les aplica a favor del jugador el
  `server-shop.player-prices.max-discount` de Economy (25 de fábrica). Sin Economy, lista vacía.

- [ ] **Step 1:** tests que fallan. Los tres comerciantes de fábrica con la tienda de fábrica de Economy
  (`economy/src/main/resources/server-shop`) no dan ningún ciclo. Un par plantado (se compra a 10 y otro comerciante lo paga
  a 12) da uno. Con `on-cycle: disable` queda desactivado el intercambio de Traders con más ganancia, sale como `BROKEN` en
  el motor y la segunda pasada no encuentra el ciclo. Con `warn` no se desactiva nada. Dos `run` seguidos: solo cuenta el
  último.
- [ ] **Step 2:** FAIL. **Step 3:** implementar. Corre un tick después de elegir la moneda y en cada `reload`, si
  `arbitrage.on-start`.
- [ ] **Step 4:** `/rpgtraders audit arbitrage`, con autocompletado: los ciclos paso a paso, o «sin ciclos». En consola, un
  aviso por ciclo con comerciante, ganancia y pasos, y si algún paso tiene `max-uses`, cuántas vueltas permite.
- [ ] **Step 5:** PASS. Commit `traders: auditoría de arbitraje`.

### Task 9: Contenido, referencias y 0.3.0

**Files:**
- Modify: `resources/traders/{_reference_full,farmer}.yml`, `resources/trades/_reference_full.yml`, `build.gradle.kts`,
  `plugin.yml`
- Create: `resources/trades/{farmer_carrot,farmer_potato,farmer_beetroot,farmer_bread}.yml`
- Test: `BundledContentTest.java`

- [ ] **Step 1:** `BundledContentTest` exige que todo `pool` exista y que el detector, con los intercambios y la tienda de
  fábrica, no encuentre ciclos.
- [ ] **Step 2:** `farmer` gana `rotation: { pool: [los cuatro], show: 2, every: 1d }`. `farmer_bread` es el único que vende
  (pan por dinero) y lleva `special: { chance: 0.15, discount: 0.20, duration: 6h }`. `farmer_wheat` no cambia. Precios:
  las tres cosechas, 32 unidades por 18 (`min` 9, `max` 25); el pan, 16 por 40 (`min` 24, `max` 80). La tienda de Economy
  vende 32 cosechas a 48, 36 con su descuento: el agricultor paga como mucho 18 × 1.4 = 25.2, así que no hay ciclo.
- [ ] **Step 3:** las dos referencias documentan cada clave nueva con un ejemplo. Versión 0.3.0.
- [ ] **Step 4:** `./gradlew test --offline` completo → PASS. Commit `traders: contenido y referencias de la 0.3.0`.

### Task 10: Banco y cliente (con OK de Sack)

- [x] **Step 1:** pedir el OK para el jar de desarrollo. Sin él, parar aquí. Cómo se enciende el banco:
  `docs/traders/CONTINUAR.md`.
- [x] **Step 2:** con la base de la 0.2.0 que ya tiene: migra a la v3, deja copia (SQLite) y conserva diario, usos y
  ejemplares. Repetir con MariaDB.
- [x] **Step 3:** guion nuevo `qa4.js`: dos herreras puestas no comparten stock; `GLOBAL` con una unidad y dos bots;
  `per-day`; `UNIQUE` tras reiniciar; rotación con `every: 1m` que cambia con la confirmación abierta; oferta con
  `chance: 1`.
- [x] **Step 4:** precios con Economy y sin él: 10 compras suben el precio, se cobra siempre lo que enseñó el menú, y comprar
  64 y vender 64 no deja ganancia. Quitar el producto del mercado y recargar Economy: no se rompe.
- [x] **Step 5:** `audit arbitrage` con los módulos del banco: cuánto tarda, que no para el servidor (`/tick query`) y un
  ciclo plantado que se detecta y se apaga con `disable`.
- [x] **Step 6:** repetir `qa.js` (fase 2) y `qa3.js` (fase 3).
- [x] **Step 7:** con el OK de Sack, su cliente: oferta, rotación y precio que sube. Aprovechar para lo que quedó de la fase
  3: comprar y vender con dinero, y el color de los títulos.
- [x] **Step 8:** `docs/traders/QA-fase4.md`, spec al día (§6, §7 y §13 según las decisiones), `CONTINUAR.md` y commit.

**Hecho cuando:** las pruebas pasan; en el banco el stock, la rotación y los precios sobreviven a un reinicio, comprar y
vender al mismo comerciante nunca da ganancia, y un ciclo plantado se detecta y se apaga.
