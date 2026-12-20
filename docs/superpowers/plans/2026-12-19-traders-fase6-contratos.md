# RPGRoll Traders — fase 6 (0.5): contratos y tableros — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Estado:** aprobado por Sack el 2026-12-19 para programar (tareas 1 a 6). El jar, el banco y el cliente piden otro OK.

**Goal:** Un comerciante puede tener un tablero de encargos: el jugador acepta uno, lo cumple antes del plazo y cobra dinero,
ítems y reputación.

**Architecture:** `ContractService` lleva las ofertas, los contratos aceptados, los plazos y los pagos. Las misiones de
RPGRoll-Quests solo cuentan el progreso (matar, cosechar, fabricar) detrás de la interfaz `ContractQuests`; sin Quests quedan
las entregas. Cobrar y pagar reutiliza los pasos de los intercambios (diario, buzón, reconciliación), sacados a una clase común.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.14, JUnit 5.11.4 + Mockito 5.15.2. Quests, Mobs y Crafting,
opcionales.

**Spec:** `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md`, §5, §8 (contratos), §9, §11.3, §13, §14 y §16.

## Decisiones tomadas al planear [Claude] — para que Sack las apruebe

1. **Paga Traders, no la misión.** La spec ponía el dinero y los ítems en las recompensas de la misión. Quests solo sabe dar
   ítems vanilla y tira al suelo lo que no cabe. Traders paga también ítems de RPGRoll-Items, manda al buzón lo que no cabe y
   lo deja en el diario.
2. **Las entregas las lleva Traders entero**, haya Quests o no: un solo camino en vez de dos, y admite ítems de RPGRoll-Items.
   A cambio, una entrega no sale en `/quest active`; sale en el menú de contratos.
3. **Nadie empieza un contrato con `/quest start`.** Las misiones piden un permiso que nadie tiene y Traders las inicia por la
   vía de administración de Quests. Si un admin fuerza una, al acabarla no se paga nada.
4. **Al tablero se llega por un comerciante** (`board: campo` en su archivo pone un botón en su tienda) o con
   `/rpgtraders board <tablero> [jugador]`, para los NPC. El bloque tablero y el contrato en papel (`give-paper`) van a la
   fase 7, con los demás objetos. `CLEAR_DUNGEON` va a la 8, con Dungeons.
5. **Las entregas se hacen en el tablero donde se aceptaron**, o en cualquier comerciante que tenga ese mismo tablero.
6. **Todos ven las mismas ofertas** hasta que alguien paga por volver a sortear; desde entonces ve las suyas hasta medianoche.
   Solo se vuelven a sortear las diarias. Las ofertas salen de la hora, como la rotación de la 0.3.0: no se guardan.
7. **Cada oferta se cobra una vez por periodo**, aunque un sorteo la vuelva a sacar. Las semanas empiezan el lunes.
8. **Fallar o abandonar resta la mitad de la reputación** que se habría ganado (`failure-share: 0.5`). Abandonar con
   `/quest abandon` cuenta igual. No se pierde dinero.
9. **El plazo corre también con el jugador desconectado**; lo vencido se resuelve cuando vuelve.
10. **El nombre de cada encargo va en el YAML** («32 de trigo»), no en `lang/`, como los nombres de comerciantes y niveles.
11. **Fogatas fuera**: Bukkit no dice quién cocinó en una. Cocinar cuenta en horno, ahumador, alto horno y estaciones de Crafting.
12. **Un límite de Quests que no se toca aquí**: recolectar (`COLLECT_ITEM`) cuenta lo que suelta un cofre roto. Los contratos
    `GATHER` de fábrica pagan poco y son uno por periodo; arreglarlo en Quests es otra tarea.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nunca en `E:\Dev\RPGRoll`. Sin subagentes.
- `:traders` pasa a `version = "0.5.0"` (`build.gradle.kts` y `plugin.yml`). Ningún otro módulo se toca. `softdepend` gana
  `RPGRoll-Crafting`.
- Quests solo se toca desde `contract/QuestContracts`, `listener/ContractQuestListener` y `listener/QuestReputationListener`;
  Crafting, desde `listener/CraftingGoalListener`; `MobDeathEvent`, desde `listener/MobsGoalListener`. La comprobación de que
  el plugin está activo vive **fuera** de esas clases.
- Todo lo ajustable, en YAML. Los archivos de la 0.4.0 siguen valiendo sin tocarlos. Se añade la migración v5; las
  anteriores no se editan.
- Solo clic izquierdo. Textos en `lang/` es, en y pt_BR. Comentarios en español. Cada menú nuevo lleva su fondo dibujado.
- `./gradlew :traders:test --offline` sin preguntar. Jar, push, merge, tienda, servidor y cliente: cada uno con el OK de Sack.
- `git add` solo de los archivos de la tarea, sin `--force`. Sin líneas de atribución.

## Review Focus

1. **Cobrar dos veces el mismo contrato**: clic repetido en «Entregar», misión completada justo al vencer, reinicio en mitad
   del pago. Se paga una vez o va al buzón. Tests en las tareas 2 y 3.
2. **Apagón con contratos a medias**: Quests guarda el progreso al salir y al completar, no en cada avance. El contrato sigue
   vivo, aunque el contador pueda volver atrás, y no cuenta como abandonado. Tests en la 4.
3. **Plantilla borrada o cambiada en `contracts.yml` con gente que la tiene aceptada**: borrada, se cancela sin castigo y se
   le dice; cambiada, valen la cantidad y la recompensa nuevas, y el plazo que ya tenía. Tests en la 3.
4. **Inventario lleno o Economy caída al terminar una caza**: la recompensa va al buzón, no se pierde. Test en la 2 y la 3.
5. **Fabricar con Mayús + clic, con el cursor ocupado o sin sitio**: cuenta lo que de verdad se fabricó. Tests en la 4.

---

### Task 1: `contracts.yml` y las ofertas de un tablero

**Files:**
- Create: `contract/{ContractDef,ContractType,BoardDef,BoardOffers,Goal,Reward,Slot}.java`,
  `registry/{ContractSettings,ContractParser}.java`, `util/Periods.java`, `resources/contracts.yml`
- Modify: `model/TraderDef.java` y `registry/TraderParser.java` (`board`), `trade/OfferSchedule.java` (usa `Periods`),
  `TradersPlugin.java` (copiar y leer)
- Test: `registry/ContractSettingsTest.java`, `contract/BoardOffersTest.java`, `util/PeriodsTest.java`,
  `registry/TraderParserTest.java`

Las rutas de Java cuelgan de `traders/src/main/java/com/sack/rpgroll/traders/` (o su par en `test/`) en todo el plan.

**Interfaces (Produces):**

```java
enum ContractType { DELIVERY, HUNT, EXPLORE, CRAFT, FARM, COOK, GATHER }
enum Slot { DAILY, WEEKLY, SPECIAL }
/** objective null = entrega, y entonces item es lo que se entrega. Si no, tipo y parámetros del objetivo de Quests. */
record Goal(String objective, Map<String, String> params, ItemRef item, int amount)
/** currency null = la de por defecto. reputation: id de comerciante o facción → puntos. */
record Reward(double money, String currency, List<ItemStackDef> items, Map<String, Double> reputation)
record ContractDef(String template, String variant, ContractType type, String title, String name, Material icon,
                   String rarity, Slot slot, Duration duration, Duration cooldown, Map<String, String> levels,
                   String permission, Goal goal, Reward reward) {
    String id()        // "<plantilla>_<variante>"
    String questId()   // "traders_" + id()
}
record BoardDef(String id, String name, int daily, int weekly, double specialChance, List<String> templates)
record ContractSettings(int maxActive, double failureShare, double rerollPrice, String rerollCurrency, int rerollsPerDay,
                        Map<String, Integer> weights, List<ContractDef> contracts, Map<String, BoardDef> boards) {
    /** Una plantilla o un tablero roto se salta y se dice en problems. Un ajuste general roto: IllegalArgumentException. */
    static ContractSettings parse(ConfigurationSection, Consumer<String> problems)
    Optional<ContractDef> contract(String id)
}
Periods(Clock, ZoneId) { long index(Duration every); Instant start(Duration every); Instant end(Duration every);
                         long week(); Instant weekStart(); Instant weekEnd(); }   // la semana, de lunes a lunes
BoardOffers(Periods) { List<Offer> offers(BoardDef, ContractSettings, UUID player, int rerolls, Predicate<ContractDef> usable) }
record Offer(ContractDef contract, Instant since, Instant until)
// TraderDef gana String board (null = sin tablero)
```

`contracts.yml` de fábrica empieza así:

```yaml
max-active: 3            # de 1 a 7
failure-share: 0.5       # al fallar o abandonar se resta esta parte de la reputación que se habría ganado
reroll: { price: 50, per-day: 2 }       # per-day: 0 = no se puede
weights: { common: 60, uncommon: 25, rare: 10, epic: 4, legendary: 1 }

boards:
  campo:
    name: "&6Tablero del campo"
    daily: 2
    weekly: 1
    special-chance: 0.15
    templates: [cosecha, saco, horno, gran_cosecha, banquete]
  mina:
    name: "&6Tablero de la mina"
    daily: 2
    weekly: 1
    special-chance: 0.15
    templates: [veta, limpieza, carga, gran_carga, pedido_del_gremio]

templates:
  cosecha:
    type: FARM
    title: "&aCosecha"
    icon: WHEAT
    slot: daily          # daily | weekly | special
    rarity: common
    duration: 24h        # desde que se acepta
    # cooldown: 3d       # opcional: cuánto esperar tras cerrar uno de esta plantilla
    # requires: { reputation: { gremio_subterraneo: neutral }, permission: mi.permiso }
    variants:
      trigo_32: { name: "32 de trigo", crop: WHEAT, amount: 32, reward: { money: 30, reputation: { farmer: 8 } } }
      trigo_64: { name: "64 de trigo", crop: WHEAT, amount: 64, reward: { money: 55, reputation: { farmer: 14 } } }
```

Qué pide cada tipo y a qué objetivo va:

| Tipo | Claves | Objetivo |
|---|---|---|
| `DELIVERY` | `item` (cualquier `tipo:id`) | ninguno |
| `HUNT` | `entity` **o** `mob` | `KILL_ENTITY {entity}` / `KILL_RPG_MOB {mob}` |
| `EXPLORE` | `region` **o** `world`, `x`, `y`, `z`, `radius` | `DISCOVER_REGION` / `REACH_LOCATION`, siempre 1 |
| `CRAFT`, `COOK` | `item` | `CRAFT_ITEM {item}`, `COOK_ITEM {item}` |
| `FARM` | `crop` (material del bloque) | `HARVEST_CROP {crop}` |
| `GATHER` | `item`, solo vanilla | `COLLECT_ITEM {material}` |

- [ ] **Step 1:** `PeriodsTest` y `OfferScheduleTest`. Con `America/Bogota`, `index(1 día)` cambia a las 00:00 locales; `week()`
  cambia el lunes a las 00:00 y no el jueves. Los tests actuales de `OfferSchedule` siguen pasando sin tocarlos.
- [ ] **Step 2:** `ContractSettingsTest`, que falla. El archivo de fábrica carga sin problemas. `item: wheat` queda como
  `minecraft:wheat`. `reward` de la plantilla vale para las variantes que no traen el suyo. Se saltan, con su ruta en el
  aviso, y el resto carga: `type: DUNGEON` («llega en la 0.7»), tipo desconocido, sin variantes, variante sin `name`, `amount`
  menor que 1, `HUNT` con `entity` y `mob` a la vez, `GATHER` con `item:gema`, recompensa vacía, `money` negativo o no finito,
  `duration` de menos de 1 minuto, ids con algo que no sea `[a-z0-9_-]` (Quests los usa de ruta en su YAML), y dos contratos
  con el mismo `id()`. Un tablero que pide una plantilla que no existe la ignora con aviso. Lanzan: `max-active` fuera de 1–7,
  `failure-share` fuera de [0, 1], `reroll.price` negativo.
- [ ] **Step 3:** `BoardOffersTest`, que falla. Mismo tablero y día → mismas ofertas para dos jugadores y tras crear otro
  `BoardOffers`; al día siguiente cambian las diarias y no la semanal. Nunca dos ofertas de la misma plantilla. Con `rerolls`
  1 cambian solo las diarias y solo para ese jugador. Si hay menos plantillas que huecos, salen las que hay. En 10 000 días
  con una `common` y una `rare` para un hueco, la `rare` sale entre el 12 % y el 17 % (10 de 70). `special-chance: 0` nunca,
  `1` siempre. Lo que `usable` rechaza no entra en el sorteo.
- [ ] **Step 4:** FAIL → implementar. Semillas con `Seeds.of(tablero + "|" + slot + "|" + periodo)`, más
  `"|" + jugador + "|" + rerolls` en las diarias si `rerolls > 0`. `rarity` que no está en `weights` pesa 1 y avisa.
- [ ] **Step 5:** `./gradlew :traders:test --offline` → PASS. Commit `traders: contracts.yml, tableros y ofertas por periodo`.

### Task 2: Cobro y pago comunes, y base v5

**Files:**
- Create: `trade/Exchange.java`, `storage/{ContractRow,RerollRow}.java`
- Modify: `trade/TradeTransactionService.java`, `storage/{Migrations,TradeStore,SqlTradeStore}.java`,
  `fakes/MemoryTradeStore.java`
- Test: `trade/ExchangeTest.java`, `storage/{MigrationsTest,SqlTradeStoreTest}.java`

**Interfaces (Produces):**

```java
/** Pasos 3 a 5 de §5: diario, cobrar, TAKEN, entregar. Quien llama ya comprobó ítems, saldo y sitio. */
final class Exchange {
    /** money: lo que paga el jugador; negativo, lo que recibe. */
    record Deal(UUID player, String trader, String trade, Map<ItemRef, Integer> costs, List<ItemStack> results,
                String currency, double money)
    TradeOutcome run(Deal, TradeInventory, Runnable onTaken)   // SUCCESS, MAILED, INSUFFICIENT_FUNDS, ECONOMY_UNAVAILABLE, DISABLED
}
Exchange TradeTransactionService.exchange()

enum ContractState { ACTIVE, DONE, FAILED, ABANDONED, CANCELLED }
record ContractRow(UUID player, String contract, String board, ContractState state, long acceptedAt, long deadline, long closedAt)
record RerollRow(UUID player, String board, long day, int count)
// TradeStore gana: saveContract, allContracts, saveReroll, allRerolls
```

- [ ] **Step 1:** sacar `Exchange` de `TradeTransactionService.once` sin cambiar nada: los tests actuales de
  `TradeTransactionServiceTest` pasan sin editarlos. `stock.consume` pasa a ser el `onTaken`.
- [ ] **Step 2:** `ExchangeTest`, que falla si el comportamiento se pierde: sin costos y con `money` −30 paga 30 y deja
  `COMMITTED`; con Economy caída devuelve los costos y `ROLLED_BACK`; si los resultados no caben, `MAILED`; `onTaken` corre una
  vez y solo si se cobró.
- [ ] **Step 3:** migración v5: `player_contract` con clave `(player, contract)` y `board_reroll` con clave `(player, board)`.
  Tests: una base v4 conserva diario, usos, ejemplares, demanda y reputación, y deja `data-4-*.db`; correrla dos veces no hace
  nada; guardar dos veces la misma fila deja una.
- [ ] **Step 4:** FAIL → implementar → PASS. Commit `traders: cobro y pago comunes, y base v5 para contratos`.

### Task 3: `ContractService`: aceptar, entregar, vencer y cobrar

**Files:**
- Create: `contract/{ContractService,ContractQuests,ContractOutcome}.java`, `fakes/FakeQuests.java`
- Modify: `reputation/ReputationService.java`, `listener/SessionListener.java`, `TradersPlugin.java`, `lang/*.yml`
- Test: `contract/ContractServiceTest.java`, `reputation/ReputationServiceTest.java`

**Interfaces:**
- Consumes: tareas 1 y 2.
- Produces:

```java
/** NONE: sin Quests; available() es false y lo demás no hace nada. */
interface ContractQuests {
    boolean available();
    void publish(Collection<ContractDef>);               // todas menos las entregas
    void start(UUID player, ContractDef);                // desde cero, y guardado al momento
    void drop(UUID player, String questId);
    OptionalInt progress(UUID player, String questId);   // vacío = no la tiene activa
    OptionalLong completedAt(UUID player, String questId);
    Set<String> active(UUID player);                     // solo las traders_*
    boolean alreadyThere(UUID player, ContractDef);      // EXPLORE en el sitio donde ya está
}
enum ContractOutcome { SUCCESS, NOT_OFFERED, LOCKED, TOO_MANY, ALREADY, COOLDOWN, ALREADY_THERE, UNAVAILABLE, WRONG_BOARD,
                       MISSING_ITEMS, NO_SPACE, NO_REROLLS, INSUFFICIENT_FUNDS, STORAGE_UNAVAILABLE }
enum Status { AVAILABLE, ACTIVE, DONE, COOLDOWN, LOCKED, UNAVAILABLE }

ContractService(TradeStore, Clock, ZoneId, Supplier<ContractSettings>, ReputationService, BiPredicate<UUID, String> permission,
                Exchange, ItemFactory, Supplier<CurrencyAdapter>, Function<UUID, TradeInventory>, Consumer<Notice> notices)
void load();  void link(ContractQuests)
List<BoardOffer> board(UUID, BoardDef)         // record BoardOffer(Offer, Status, List<Need> missing)
                                               // record Need(Target target, String level); target null = permiso
List<Active> active(UUID)                      // record Active(ContractDef, ContractRow, int progress); entregas: lo que lleva encima
ContractOutcome accept(UUID, BoardDef, String contract)
ContractOutcome deliver(UUID, String board, String contract)
ContractOutcome abandon(UUID, String contract)
ContractOutcome reroll(UUID, BoardDef);  int rerollsLeft(UUID, BoardDef)
void completed(UUID, String questId)           // lo llama el listener de Quests
void joined(UUID);  void left(UUID);  void tick()   // tick: cada minuto, solo con los que ya entraron
record Notice(UUID player, ContractDef contract, ContractState state, boolean mailed)
void ReputationService.grant(UUID, Target, double points)   // sin tope diario; reparte a la facción y a Ascension
```

Reglas:
- Un contrato se puede aceptar si sale en el tablero, cumple `levels` y `permission`, hay sitio en `max-active`, no tiene otro de
  la misma plantilla activo, no lo aceptó ya en este periodo (`acceptedAt >= since`) y pasó el `cooldown` desde que cerró el
  último de esa plantilla. `UNAVAILABLE`: pide dinero y no hay moneda, o un ítem que no se puede crear.
- Completar: primero se guarda `DONE`, después se paga. Si el pago no sale (`ECONOMY_UNAVAILABLE` o `DISABLED`), ítems y dinero
  al buzón. Entregar: se comprueban ítems, moneda y sitio; `DONE` se guarda en `onTaken`.
- La reputación, al final y en su propio `try`: si falla se apunta en el log y el pago vale.
- El castigo es `−failure-share ×` cada valor positivo de `reputation`.
- `joined`, por cada fila `ACTIVE` con misión: si Quests no la tiene y su `completedAt >= acceptedAt` → `DONE` sin pagar (ya se
  pagó en el mismo tick); si no la tiene y ya está, se vuelve a empezar. Las `traders_*` activas sin fila → `drop`.
- `tick` y cada apertura de menú: plazo vencido → `FAILED`; misión que ya no está → `ABANDONED`; contrato que ya no existe en el
  YAML → `CANCELLED`, sin castigo. Con una misión y Quests ausente, vencer tampoco castiga.

- [ ] **Step 1:** `ContractServiceTest`, aceptar, en rojo. Aceptar deja la fila y llama a `start` una vez; repetir → `ALREADY`;
  el cuarto → `TOO_MANY`; uno que no sale → `NOT_OFFERED`; sin el nivel → `LOCKED`. Hecho hoy → `ALREADY` aunque un sorteo lo
  saque otra vez; mañana, sí. `cooldown: 3d` → `COOLDOWN` hasta cumplirse. Sin Quests solo salen entregas.
- [ ] **Step 2:** entregar, en rojo. Con 31 de 32 → `MISSING_ITEMS` y no se toca nada. Con 40 → quedan 8, se cobra y hay una fila
  de diario con `trader = "board:campo"`. Dos clics seguidos → un solo pago. En otro tablero → `WRONG_BOARD`. Inventario lleno
  → `NO_SPACE`, contando el hueco que deja lo entregado. Economy caída → devuelve los ítems y el contrato sigue activo.
- [ ] **Step 3:** completar y cerrar, en rojo. `completed` paga dinero, ítems y reputación una vez; repetido, o sin fila activa,
  nada. Con el inventario lleno o Economy caída → buzón y `mailed`. Completar o entregar después del plazo, antes del `tick` →
  paga (llegó primero). Vencer → `FAILED`, −4 con 8 de recompensa y `drop`. Vencer desconectado → se aplica en
  `joined`, una sola vez. Borrada del YAML → `CANCELLED` sin castigo; con otra recompensa, paga la nueva. `grant` a un
  comerciante reparte a su facción y no gasta `daily-cap`.
- [ ] **Step 4:** volver a sortear, en rojo. Cobra 50 y cambia las diarias; sin saldo no cambia nada; el tercero del día →
  `NO_REROLLS`; al día siguiente vuelven a ser dos y las ofertas son las de todos.
- [ ] **Step 5:** FAIL → implementar → PASS. Commit `traders: contratos, plazos, pagos y sorteos`.

### Task 4: Misiones de Quests y objetivos nuevos

**Files:**
- Create: `contract/QuestContracts.java`,
  `listener/{ContractQuestListener,GoalListener,CraftingGoalListener,MobsGoalListener}.java`, `util/Crafted.java`
- Modify: `listener/QuestReputationListener.java`, `trade/TradeTransactionService.java`, `TradersPlugin.java`,
  `build.gradle.kts` (`compileOnly` y `testImplementation` de `:crafting`), `plugin.yml`
- Test: `contract/QuestContractsTest.java`, `listener/GoalListenerTest.java`, `util/CraftedTest.java`,
  `listener/QuestReputationListenerTest.java`

**Interfaces (Produces):**

```java
QuestContracts(QuestEngine, ObjectiveTypeRegistry, RegionManager, Function<UUID, Player> online) implements ContractQuests
static ContractQuests QuestContracts.of(Plugin quests)
/** En GoalListener. Lo que avanza un objetivo: QuestEngine.progressObjective, sin nombrar a Quests. */
interface Progress { void add(Player, String type, Map<String, String> params, int amount); }
static int Crafted.amount(CraftItemEvent)     // unidades que de verdad salen
```

- [ ] **Step 1:** `QuestContractsTest`, que falla. `publish` registra una misión por contrato que no sea entrega: id
  `traders_cosecha_trigo_32`, repetible, sin recompensas, categoría `DAILY`, `WEEKLY` o `EVENT`, un objetivo y el permiso
  `rpgtraders.internal.contract` (en `plugin.yml`, `default: false`); siguen tras `QuestManager.reload()`. `startQuest` la
  rechaza. `start` la deja a cero aunque ya estuviera activa, y guarda el estado. `active` no cuenta misiones ajenas.
- [ ] **Step 2:** `CraftedTest`, que falla. Pan: un clic normal → 1; Mayús con 10, 10 y 12 de trigo → 10; con sitio para 3 → 3;
  receta que da 4, Mayús con 2 → 8; acción `NOTHING` → 0.
- [ ] **Step 3:** `GoalListenerTest`, que falla. Trigo maduro roto → `HARVEST_CROP {crop: WHEAT}`; a medio crecer, no; roto por
  una máquina (`MachineBreakEvent`), no; bayas con `PlayerHarvestBlockEvent`, sí; caña de azúcar, no (`Ageable`, pero no es
  cosecha: solo `Tag.CROPS`, verruga y cacao). `FurnaceExtractEvent` de 12 → `COOK_ITEM` 12.
  Fabricar → `CRAFT_ITEM {item: minecraft:bread}`, con el `item` escrito igual en los dos; un resultado con datos que
  `ItemMatcher.ref` no sabe leer no cuenta. Evento cancelado: nada.
- [ ] **Step 4:** los puentes, con tests antes. `CraftCompleteEvent` avanza `CRAFT_ITEM` y `COOK_ITEM` con la cantidad del
  resultado. `MobDeathEvent` con asesino → `KILL_RPG_MOB {mob}`; sin él, nada. Un intercambio hecho 5 veces → `TRADE_WITH
  {trader}` 5, para las misiones que escriba el admin. `QuestReputationListener` no cuenta las `traders_*`: una regla `*` las
  pagaría dos veces.
- [ ] **Step 5:** FAIL → implementar. Se enlaza en `onEnable`, protegido como `FactionLink.orNone`: un Quests incompatible deja
  solo las entregas y un aviso. `publish` corre al enlazar y en cada `reload`. El test que vigila qué clases nombran a Ascension
  y Quests pasa a vigilar también las nuevas.
- [ ] **Step 6:** PASS. Commit `traders: los contratos cuentan el progreso con Quests`.

### Task 5: Menús dibujados y comandos

**Files:**
- Create: `gui/{BoardMenu,ContractsMenu,ContractMenu}.java`, `resources/resourcepack/**` de los tres (los genera el guion)
- Modify: `gui/{HubMenu,ShopMenu,TradersServices}.java`, `command/TradersCommand.java`, `command-words.yml`, `plugin.yml`,
  `lang/*.yml`, `tools/traders/menus.py`, `docs/traders/arte/menus.png`
- Test: `gui/{MenuArtTest,LeftClickOnlyTest,BoardMenuTest,ContractMenuTest}.java`, `command/TradersCommandTest.java`

**Interfaces (Produces):**

| Menú | Filas | Casillas |
|---|---|---|
| `BoardMenu(Player, TradersServices, BoardDef, TraderVisit from)`, `board` | 6 | diarias 10–16, semanales 19–25, especial 31, `CONTRACTS` 47, `BACK` 49, `REROLL` 51 |
| `ContractsMenu(Player, TradersServices)`, `contracts` | 3 | contratos 10–16, `BACK` 22 |
| `ContractMenu(Player, TradersServices, String contract, BoardDef board)`, `contract` | 3 | `INFO` 4, `ACTION` 11, `ABANDON` 13, `BACK` 15 |
| `HubMenu` | 3 | `MAILBOX` 10, `REPUTATION` 12, `CONTRACTS` 14, `HISTORY` 16 |
| `ShopMenu` | 6 | `BOARD` 47, solo si el comerciante tiene tablero |

`from` null = abierto por comando; `BACK` cierra en vez de volver a la tienda. `daily` y `weekly` se recortan a 7 en el tablero.

- [ ] **Step 1:** tests que fallan. `BoardMenuTest`: cada oferta enseña título, encargo, recompensa, plazo y su estado; lo
  bloqueado, en gris y con lo que falta; el clic abre `ContractMenu`. El botón de sortear enseña precio y cuántos quedan, y
  cobra al segundo clic («Pulsa otra vez para pagar {price}»). `ContractMenuTest`: `ACTION` es «Aceptar», o «Entregar» si es una
  entrega activa y se abrió desde su tablero; desde el menú de contratos dice en qué tablero se entrega. Abandonar pide un
  segundo clic y dice cuánta reputación cuesta. `MenuArtTest` y `LeftClickOnlyTest` con los tres menús y las casillas nuevas.
- [ ] **Step 2:** FAIL → implementar. `ACTION` y `ABANDON` no siempre salen: van como las flechas (`TradersMenus.arrow`), con
  modelos propios `accept`, `deliver`, `abandon` y `board`.
- [ ] **Step 3:** dibujo. Entradas `board`, `contracts` y `contract` en `MENUS`, la de `hub` con cuatro placas, iconos nuevos
  `contratos`, `sortear`, `aceptar`, `entregar` y `abandonar`, y regenerar. Mirar la vista previa antes de seguir.
- [ ] **Step 4:** comandos, con tests antes. `contracts` abre `ContractsMenu` (jugador). `board <tablero> [jugador]` con
  `rpgtraders.admin.board`, como `open`; tablero que no existe, mensaje; autocompleta los dos.
- [ ] **Step 5:** avisos en el chat: aceptado, cumplido (con «lo que no cupo está en tu buzón» si toca), vencido, abandonado y
  cancelado. El historial enseña el nombre del tablero y del encargo, no `board:campo`. PASS. Commit
  `traders: menús de contratos dibujados y comandos`.

### Task 6: Contenido, referencias y 0.5.0

**Files:**
- Modify: `resources/contracts.yml`, `resources/traders/{_reference_full,farmer,cave_goblin}.yml`,
  `registry/TraderRegistry.java`, `build.gradle.kts`, `plugin.yml`
- Test: `BundledContentTest.java`, `registry/RegistryTest.java`

- [ ] **Step 1:** tests que fallan. `List<String> TraderRegistry.contractProblems(ContractSettings)` nombra el comerciante con un
  `board` que no existe, y los destinos de `reputation` y niveles de `requires` desconocidos. `BundledContentTest`: los dos
  tableros cargan sin avisos, cada uno tiene al menos una entrega (funciona sin Quests), todo `board:` existe y ningún contrato
  de entrega paga más de 2 veces lo que paga vender lo mismo al comerciante que lo tiene.
- [ ] **Step 2:** contenido. `campo` (granjero): `cosecha` FARM, `saco` DELIVERY, `horno` COOK y `gran_cosecha` semanal. `mina`
  (goblin de veta): `veta` GATHER, `limpieza` HUNT, `carga` DELIVERY y `gran_carga` semanal. Especiales: `banquete` (COOK) y
  `pedido_del_gremio` (DELIVERY, con `requires: { reputation: { gremio_subterraneo: neutral } }`). De dos a cuatro variantes
  por plantilla.
- [ ] **Step 3:** `contracts.yml` documenta en sus comentarios cada tipo, también `EXPLORE` (sin ejemplo activo: las coordenadas
  dependen del mundo), y la referencia de comerciante, `board:`. Versión 0.5.0.
- [ ] **Step 4:** `./gradlew test --offline` completo → PASS. Commit `traders: contenido y referencias de la 0.5.0`.

### Task 7: Banco y cliente (con OK de Sack)

- [ ] **Step 1:** pedir el OK para el jar de desarrollo. Sin él, parar aquí.
- [ ] **Step 2:** con la base de la 0.4.0: migra a la v5, deja copia (SQLite) y conserva todo. Repetir con MariaDB.
- [ ] **Step 3:** guion nuevo `qa6.js`, con Quests: aceptar, cosechar, cazar, fabricar, cocinar, entregar, sortear, abandonar por
  menú y con `/quest abandon`, vencer (plantilla de 1 minuto) conectado y desconectado, `/quest start traders_*` rechazado.
- [ ] **Step 4:** lo que la spec dejó por probar: el progreso sigue igual tras un reinicio normal; tras un `kill`, el contrato
  sigue vivo. `/questadmin reload` y `/rpgtraders reload` no pierden contratos.
- [ ] **Step 5:** sin Quests: arranca, solo salen entregas y se cobran. Repetir `qa.js`, `qa3.js`, `qa4.js` y `qa5.js`.
- [ ] **Step 6:** con el OK de Sack, su cliente: los tres menús nuevos, el principal con cuatro botones y el botón de la tienda.
- [ ] **Step 7:** `docs/traders/QA-fase6.md`, spec al día (§9, §11.1 y §14 según las decisiones), `CONTINUAR.md` y commit.

**Hecho cuando:** las pruebas pasan; en el banco ningún contrato se paga dos veces ni se pierde con un reinicio o un corte, las
entregas funcionan sin Quests y los plazos vencidos restan reputación una sola vez.
