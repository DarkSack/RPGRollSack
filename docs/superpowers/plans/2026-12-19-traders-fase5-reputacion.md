# RPGRoll Traders — fase 5 (0.4): reputación y facciones — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Estado:** pendiente de que Sack lo apruebe. No hay nada programado.

**Goal:** Comerciar con alguien mejora tu trato con él y con su facción: baja precios, abre intercambios y hace aparecer
comerciantes; portarse mal cierra la tienda.

**Architecture:** `ReputationService` guarda los puntos (en memoria, con escritura a la base como la demanda) y responde a
todas las preguntas: nivel, descuento, si cumple un requisito, si la tienda está cerrada. El motor, la transacción, la
aparición y los menús solo le preguntan. Ascension y Quests se tocan desde una clase puente cada uno.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.14, JUnit 5.11.4 + Mockito 5.15.2. Economy, Ascension y Quests,
opcionales.

**Spec:** `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md`, §4.1, §4.2, §7.1 (descuento), §8, §11.3 (menú de
reputación), §13 y §14 (`reputation`, `setreputation`).

## Decisiones tomadas al planear [Claude] — para que Sack las apruebe

1. **Pegar a un comerciante no resta.** La spec lo pide, pero el clic izquierdo abre la tienda y el cuerpo es invulnerable:
   no hay forma de distinguir un golpe de un clic. Lo negativo de esta fase sale de los puntos 2 y 3. Los contratos
   abandonados llegan en la fase 6 y los cofres rotos en la 7.
2. **Un intercambio puede dar o quitar por su cuenta**, con `reputation: { gremio_subterraneo: -3 }`: sirve para el
   contrabandista de la spec (tratar con él molesta a otros).
3. **Las misiones de Quests** dan o quitan por id o comodín (`mineria_*`). De fábrica la lista viene vacía.
4. **Hostil no es para siempre.** Con la tienda cerrada no habría cómo recuperarse, así que se recuperan 10 puntos al día
   hasta salir de Hostil (`recovery-per-day`; con 0, nunca). Se calcula al consultar, sin tareas.
5. **La tienda se cierra si te es hostil el comerciante o su facción.** Vale también para los que abre un NPC o un comando.
6. **Dos descuentos que se suman**: el del nivel con el comerciante y el del nivel con su facción, más el carisma y la
   oferta, todo dentro del `max-discount` de la 0.3.0 (40 %). Así el detector de arbitraje no cambia: ya cuenta ese máximo.
7. **Enlace con Ascension en un solo sentido.** Lo ganado en Traders se suma a la facción de Ascension; lo ganado en
   Ascension no cambia el nivel de Traders. El descuento de una facción enlazada lo pone Ascension. Si Ascension no está, o
   no tiene esa facción, lo pone Traders.
8. **Requisitos de intercambio**: `reputation` (nivel con el comerciante), `faction-reputation` (con su facción) y
   `permission`. `season` y `hour` quedan para la fase 8, con Seasons. Los servicios (`services:`) aún no existen.
9. **Un intercambio bloqueado se ve**, en gris y con lo que falta. Con `kind: UNLOCKABLE` no se ve hasta cumplirlo.
10. **Comerciantes que aparecen desde un nivel**: el requisito es con la **facción** (`spawn.faction-reputation`). Con el
    propio comerciante sería imposible: nadie tendría trato con alguien a quien no ha visto.
11. **El nombre de cada nivel va en `reputation.yml`**, no en `lang/`: el admin puede añadir o quitar niveles. Los de fábrica
    vienen en español, como los nombres de los comerciantes.
12. **Al actualizar desde la 0.3.0** todos empiezan en Desconocido (0 puntos); no se calcula nada hacia atrás con el diario.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nunca en `E:\Dev\RPGRoll`. Sin subagentes.
- `:traders` pasa a `version = "0.4.0"` (`build.gradle.kts` y `plugin.yml`). `:common`, `:economy`, `:ascension` y `:quests`
  no se tocan. `softdepend` gana `RPGRoll-Ascension` y `RPGRoll-Quests`.
- Ascension solo se toca desde `reputation/AscensionLink` y Quests desde `listener/QuestReputationListener`. La comprobación
  de que el plugin está activo vive **fuera** de esas clases.
- Todo lo ajustable, en YAML. Los archivos de contenido de la 0.3.0 siguen valiendo sin tocarlos.
- La migración v3 se queda como está: se añade la v4.
- Un fallo al apuntar reputación nunca deshace ni repite un intercambio ya hecho.
- Solo clic izquierdo. Textos en `lang/` es, en y pt_BR. Comentarios en español.
- `./gradlew :traders:test --offline` sin preguntar. Jar, push, merge, tienda y servidor: cada uno con el OK de Sack.
- `git add` solo de los archivos de la tarea, sin `--force`. Sin líneas de atribución.

## Review Focus

1. **Descuento contado dos veces**: facción enlazada con Ascension, o con el mismo id en los dos sitios sin enlazar. Tests en
   la tarea 4.
2. **Volverse hostil con la tienda o la confirmación abiertas**: no se cobra nada y se explica por qué. Tests en la 3.
3. **Granja de reputación** (comprar y vender sin parar, cambio de día, reloj atrasado): nunca más que el tope diario. Tests
   en la 2.
4. **Un nivel que se borra de `reputation.yml` y que algún intercambio pide**: queda bloqueado y se avisa, no se abre para
   todos. Tests en la 1 y la 3.
5. **Servidor que viene de la 0.3.0**, con comerciantes propios cuya `faction:` no tiene archivo: todo sigue abriendo, con un
   aviso. Test en la 1.

---

### Task 1: YAML de niveles, facciones y requisitos

**Files:**
- Create: `model/{FactionDef,Requirement}.java`, `registry/{ReputationSettings,FactionParser}.java`,
  `resources/reputation.yml`, `resources/factions/{_reference_full,gremio_subterraneo}.yml`
- Modify: `model/{TradeDef,SpawnConditions}.java`, `registry/{TradeParser,TraderParser,SpawnParser,TraderRegistry}.java`,
  `TradersPlugin.java` (copiar y leer lo nuevo)
- Test: `registry/{ReputationSettingsTest,FactionParserTest,TradeParserTest,SpawnParserTest,RegistryTest}.java`

Las rutas de Java cuelgan de `traders/src/main/java/com/sack/rpgroll/traders/` (o su par en `test/`) en todo el plan.

**Interfaces (Produces):**

```java
/** ascension null = sin enlazar. */
record FactionDef(String id, String displayName, String ascension) implements RPGContent
/** Cualquiera puede ser null. NONE = los tres. Los niveles se comparan por id. */
record Requirement(String reputation, String factionReputation, String permission)
// TradeDef gana Requirement requires (nunca null) y Map<String, Double> reputation (id → puntos por vez)
// SpawnConditions gana FactionNeed factionNeed (null = no pide): record FactionNeed(String faction, String level)

record Level(String id, String name, double from, double discount, Material icon, boolean closed)
record QuestRule(String quest, String target, double points)
record ReputationSettings(List<Level> levels, double min, double max, double factionShare, double recoveryPerDay,
                          double perTrade, double perMoney, double dailyCap, double dailyGreeting, List<QuestRule> quests) {
    static ReputationSettings parse(ConfigurationSection)  // inválido: IllegalArgumentException "reputation.yml: <ruta> ..."
    Level levelAt(double points)
    Optional<Level> next(Level)
    boolean atLeast(double points, String level)           // nivel que no existe: false
}
Optional<FactionDef> TraderRegistry.faction(String id);  Optional<FactionDef> TraderRegistry.factionOf(TraderDef)
Collection<FactionDef> TraderRegistry.factions()
List<String> TraderRegistry.reputationProblems(ReputationSettings)   // textos para la consola
```

`reputation.yml` de fábrica:

```yaml
levels:                       # en orden; el primero no lleva from: es todo lo que quede por debajo del segundo
  hostile:   { name: "&4Hostil", discount: 0, icon: WITHER_ROSE, closed: true }
  unknown:   { name: "&7Desconocido", from: -100, discount: 0, icon: GRAY_DYE }
  neutral:   { name: "&fNeutral", from: 50, discount: 0.02, icon: PAPER }
  known:     { name: "&aConocido", from: 200, discount: 0.04, icon: COPPER_INGOT }
  respected: { name: "&bRespetado", from: 600, discount: 0.07, icon: IRON_INGOT }
  allied:    { name: "&6Aliado", from: 1500, discount: 0.10, icon: GOLD_INGOT }
  legendary: { name: "&dLegendario", from: 4000, discount: 0.15, icon: NETHER_STAR }
range: { min: -500, max: 10000 }
faction-share: 0.50
recovery-per-day: 10
sources:
  trade: { per-trade: 1, per-money: 0.02, daily-cap: 40 }
  daily-greeting: 2
  quests: []                  # - { quest: "mineria_*", target: gremio_subterraneo, points: 25 }
```

- [ ] **Step 1:** tests que fallan. El archivo de fábrica da siete niveles; −101 es `hostile`, −100 y 0 `unknown`, 50
  `neutral`, 4000 `legendary`. Se rechaza, con su ruta en el mensaje: menos de dos niveles, un `from` que no sube, un segundo
  nivel sin `from`, que 0 caiga en un nivel `closed`, `discount` fuera de (−1, 1), `icon` desconocido, `min` mayor que
  `max`, `faction-share` fuera de [0, 1], y `per-trade`, `per-money`, `daily-cap` o `recovery-per-day` negativos.
- [ ] **Step 2:** más tests que fallan. `requires: { reputation: neutral }` se lee; sin `requires`, `Requirement.NONE`; una
  clave desconocida (`season`) se rechaza diciendo cuál. `reputation: { x: abc }` se rechaza. `spawn.faction-reputation` en
  un comerciante sin `faction:` se rechaza. Los ids de facción y de nivel se pasan a minúsculas, como los demás. Los comerciantes e intercambios de la 0.3.0 se leen igual.
- [ ] **Step 3:** registro, en rojo. `faction:` sin archivo → `factionOf` vacío, un aviso y el comerciante sigue. Una facción
  con el id de un comerciante se salta con aviso (`setreputation` no sabría a cuál). `reputationProblems` nombra el
  intercambio y el nivel que no existe, el destino desconocido de `reputation:` y de `quests`, y un `faction-reputation` en
  un intercambio de un comerciante sin facción.
- [ ] **Step 4:** correr → FAIL. Implementar. `reputation.yml` roto: se avisa y siguen los valores anteriores, como
  `economy.yml`.
- [ ] **Step 5:** `./gradlew :traders:test --offline` → PASS. Commit `traders: YAML de reputación, facciones y requisitos`.

### Task 2: Puntos, niveles y base de datos

**Files:**
- Create: `reputation/{ReputationService,Target,FactionLink}.java`, `storage/ReputationRow.java`
- Modify: `storage/{Migrations,TradeStore,SqlTradeStore}.java`, `fakes/MemoryTradeStore.java`
- Test: `reputation/ReputationServiceTest.java`, `storage/{MigrationsTest,SqlTradeStoreTest}.java`

**Interfaces (Produces):**

```java
/** key(): "trader:<id>" o "faction:<id>". */
record Target(Kind kind, String id) { enum Kind { TRADER, FACTION } }
/** Días: LocalDate.toEpochDay() en la zona del servidor. dayGain: lo ganado comerciando ese día. */
record ReputationRow(UUID player, String target, double points, long updatedAt, long day, double dayGain, long greetedDay)
// TradeStore gana: void saveReputation(ReputationRow); List<ReputationRow> allReputation();

interface FactionLink {                                  // NONE: exists siempre false y add no hace nada
    boolean exists(String ascensionFaction);
    void add(UUID player, String ascensionFaction, int points);
}

ReputationService(TradeStore, Clock, ZoneId, Supplier<ReputationSettings>, TraderRegistry, Consumer<Change> onLevel)
record Change(UUID player, Target target, Level from, Level to)
void load();  void link(FactionLink)
double points(UUID, Target);  Level level(UUID, Target);  List<Standing> standings(UUID)   // record Standing(Target, double points, Level)
boolean closed(UUID, TraderDef)                          // por el comerciante o por su facción
void traded(UUID, TraderDef, TradeDef, double unitPrice, int times)
void greeted(UUID, TraderDef)                            // una vez al día
void quest(UUID, String questId)
void set(UUID, Target, double points)                    // admin: ni reparte a la facción ni toca Ascension
```

Reglas: un intercambio da `per-trade + per-money × precio` por vez, con `daily-cap` por jugador y comerciante. Lo que de
verdad se suma a un comerciante, positivo o negativo, suma `× faction-share` a su facción. Los puntos de `reputation:` del
intercambio van aparte: los negativos sin tope, y los positivos cuentan para el `daily-cap` de su destino. Todo se recorta a
`range`. A Ascension se le manda la diferencia entre la parte entera de antes y la de después, así no se pierden decimales.
Recuperación: si el nivel guardado es `closed`, `puntos + días desde updated_at × recovery-per-day`, sin pasar del `from`
del nivel siguiente.

`load()` trae todas las filas, como los usos y la demanda: `shortcut:` cargar por jugador si la tabla llega a pesar.

- [ ] **Step 1:** `ReputationServiceTest`, que falla. Comprar a 100 una vez → 3 puntos con el comerciante y 1.5 con su
  facción. 30 veces → 40 y 20 por el tope; al día siguiente vuelve a sumar. Comprar y vender 500 veces en un día nunca pasa
  de 40. Reloj atrasado un día: no reinicia el tope. Saludar dos veces el mismo día suma una.
- [ ] **Step 2:** más casos en rojo. Cruzar 50 avisa un solo `Change` de `unknown` a `neutral`; bajar, también avisa.
  `reputation: { otra_faccion: -3 }` resta 3 por vez, sin tope. −150 con 10 al día: a los 4 días −110 y cerrado; a los 5,
  −100 y abierto; a los 50, −100. Misión `mineria_3` con la regla `mineria_*` suma; `cocina_1`, no. Enlazada: ganancias de
  0.4, 0.4 y 0.4 mandan a Ascension 0, 0 y 1. `set` no reparte ni llama al enlace, pero sí avisa
  si cambia el nivel. Recargar desde el almacén da lo mismo.
- [ ] **Step 3:** migración v4 `reputation(player, target, points, updated_at, day, day_gain, greeted_day)` con clave
  `(player, target)`. Tests: una base v3 conserva diario, usos, ejemplares y demanda, y deja copia `data-3-*.db`; correrla
  dos veces no hace nada; guardar dos veces la misma fila deja una.
- [ ] **Step 4:** FAIL → implementar → PASS. Commit `traders: puntos y niveles de reputación, con base v4`.

### Task 3: Precio, requisitos, tienda cerrada y aparición

**Files:**
- Create: `gui/ShopDoor.java`, `trade/TradeNeed.java`
- Modify: `trade/{TradeEngine,OfferView,OfferState,TradeOutcome,TradeTransactionService}.java`,
  `gui/{TradersServices,ShopMenu,ConfirmMenu}.java`, `listener/TraderBodyListener.java`,
  `spawn/{SpawnContext,SpawnRules,BukkitSpawnWorld}.java`, `TradersPlugin.java`, `lang/*.yml`
- Test: `trade/{TradeEngineTest,TradeTransactionServiceTest}.java`, `gui/ShopDoorTest.java`, `spawn/SpawnRulesTest.java`,
  `listener/TraderBodyListenerTest.java`, `fakes/Shop.java`

**Interfaces:**
- Consumes: `ReputationService` y `Requirement` de las tareas 1 y 2.
- Produces:

```java
/** Lo que le falta. detail: id del nivel, o el permiso. */
record TradeNeed(Kind kind, String detail) { enum Kind { REPUTATION, FACTION_REPUTATION, PERMISSION, CLOSED } }
// OfferView gana List<TradeNeed> missing;  OfferState.LOCKED;  TradeOutcome.LOCKED
// TradeEngine recibe ReputationService y BiPredicate<UUID, String> permission
List<TradeNeed> TradeEngine.missing(TraderVisit, TradeDef, UUID player)     // vacía = puede
double ReputationService.discount(UUID, TraderDef)                          // solo el del nivel con el comerciante
Customer TradersServices.customer(Player, TraderDef)                        // sustituye al estático customer(Player)
void ShopDoor.enter(Player, TraderVisit)      // la única entrada; pasar página o volver de la confirmación no saluda otra vez
// SpawnContext gana BiPredicate<String, String> factionAtLeast (facción, nivel)
```

- [ ] **Step 1:** tests del motor, que fallan. Con `requires: { reputation: neutral }` y 0 puntos → `LOCKED` con su
  `TradeNeed`; con 50 → `AVAILABLE`. `UNLOCKABLE` sin cumplir no sale en la lista; cumplido, o sin
  `requires`, sí. Sin el permiso → `LOCKED`.
  Un nivel que no existe → `LOCKED` siempre. `LOCKED` gana a `SOLD_OUT` y pierde con `BROKEN`.
- [ ] **Step 2:** tests de la transacción, que fallan. Presupuesto pedido y nivel perdido antes de confirmar → `LOCKED`, sin
  cobrar y con la reserva suelta. Comerciante hostil o facción hostil → `LOCKED`, y la
  confirmación se cierra en vez de volver a la tienda. Cinco veces hechas → `traded` una sola vez
  con 5; cobro fallido → ninguna. Si `traded` lanza una excepción, el resultado sigue siendo `SUCCESS`.
- [ ] **Step 3:** tests de la puerta y la aparición, que fallan. `ShopDoor`: cerrada → dice una frase de `dialogue.hostile`
  (sin ella, `trader.hostile`) y no abre; abierta → dice `greet`, cuenta el saludo diario y abre. El clic en el cuerpo,
  `open` y los NPC pasan por ella. `SpawnRules`: con `factionNeed` y sin el nivel, no puede salir.
- [ ] **Step 4:** FAIL → implementar. El descuento de `Customer` es el del comerciante más `Prices.discount(jugador, null)`;
  la facción entra en la tarea 4. Menús: en lo bloqueado, `shop.needs_reputation` («Necesitas ser {level} con {target}»),
  `shop.needs_permission`; en el botón de cerrar, `shop.reputation` («Tu trato: {level}»). Al cambiar de nivel,
  `reputation.level_up` o `reputation.level_down` en el chat.
- [ ] **Step 5:** PASS. Commit `traders: la reputación mueve precios, abre intercambios y cierra tiendas`.

### Task 4: Facciones en los precios, Ascension y Quests

**Files:**
- Create: `reputation/AscensionLink.java`, `listener/QuestReputationListener.java`
- Modify: `reputation/ReputationService.java`, `gui/TradersServices.java`, `TradersPlugin.java`, `build.gradle.kts`,
  `plugin.yml`
- Test: `reputation/{AscensionLinkTest,FactionPricesTest}.java`, `listener/QuestReputationListenerTest.java`

**Interfaces (Produces):**

```java
/** AscensionPlugin → getProgressService().factions() y getFactionManager(). */
AscensionLink(FactionEngine, FactionManager, Function<UUID, Player> online) implements FactionLink
static FactionLink AscensionLink.of(Plugin ascension)

boolean ReputationService.linked(FactionDef)             // tiene ascension y link.exists(ascension)
double ReputationService.factionDiscount(UUID, String faction)   // 0 si no es de Traders o si está enlazada
String ReputationService.priceFaction(TraderDef)         // qué preguntar a Prices: id de Ascension, el propio o null
```

`build.gradle.kts`: `compileOnly` y `testImplementation` de `:ascension` y `:quests`. Traders registra
`Prices.register(this, (jugador, facción) -> facción == null ? 0 : factionDiscount(...))`, y `customer` pasa a usar
`Prices.discount(jugador, priceFaction(comerciante))`: una sola llamada, que ya trae el carisma.

- [ ] **Step 1:** tests que fallan. Facción propia en `neutral` → 0.02. Enlazada y existente: `factionDiscount` 0 y
  `priceFaction` el id de Ascension. Enlazada sin Ascension, o con un id que allí no existe: 0.02 y el id propio. Facción
  desconocida → 0. Enlazada con su mismo id (`reino` ↔ `reino`): solo cuenta el descuento de Ascension.
- [ ] **Step 2:** más tests en rojo. `AscensionLink.add` con el jugador desconectado no hace nada; con 0 puntos no llama.
  `QuestCompleteEvent` llega a `quest` con el id. Sin Quests y sin Ascension el plugin no carga ninguna de las dos clases.
- [ ] **Step 3:** FAIL → implementar. Avisos al arrancar y en `reload`, un tick después como la moneda: `ascension-faction`
  que no existe allí, y facción sin enlazar cuyo id existe en Ascension («se sumarían los dos descuentos: enlázala o cámbiale
  el id»).
- [ ] **Step 4:** PASS. Commit `traders: facciones en los precios y enlace con Ascension y Quests`.

### Task 5: Menú de reputación y comandos

**Files:**
- Create: `gui/ReputationMenu.java`, `resources/resourcepack/**` de `reputation` (los genera el guion)
- Modify: `gui/HubMenu.java`, `command/TradersCommand.java`, `command-words.yml`, `plugin.yml`, `lang/*.yml`,
  `tools/traders/menus.py`, `docs/traders/arte/menus.png`
- Test: `gui/{MenuArtTest,LeftClickOnlyTest,ReputationMenuTest}.java`, `command/TradersCommandTest.java`

**Interfaces:** `ReputationMenu(Player, TradersServices, int page)`: `ID = "reputation"`, 54 casillas, `PAGE = 45`,
`PREVIOUS = 45`, `BACK = 49`, `NEXT = 53`. `HubMenu.REPUTATION = 13`.

- [ ] **Step 1:** tests que fallan. `MenuArtTest` con el fondo `reputation` (6 filas) y sus tres casillas, y la 13 del menú
  principal. `ReputationMenuTest`: primero las facciones y después los comerciantes, cada grupo de más a menos puntos; lo que
  ya no existe en el contenido no sale; sin nada, el aviso `reputation.empty` en el centro.
- [ ] **Step 2:** FAIL → implementar. Cada entrada usa el `icon` de su nivel y enseña nivel, puntos, cuánto falta para el
  siguiente, el descuento (en una facción enlazada, `reputation.ascension` en su lugar) y, en un nivel cerrado, cuánto se
  recupera al día. Las flechas son las propias (`TradersMenus.arrow`).
- [ ] **Step 3:** dibujo. `'reputation': ('caravana', 6, list(range(45)), {49: 'volver'}, [45, 53])`, el icono nuevo
  `reputacion` (una insignia) en la casilla 13 de `hub`, y regenerar. Mirar la vista previa antes de seguir.
- [ ] **Step 4:** comandos, con tests antes. `reputation` abre el menú (jugador). `setreputation <jugador>
  <comerciante|facción> <valor>` con `rpgtraders.admin.setreputation`: jugador conectado, número dentro de `range` y destino
  que exista, o mensaje de error; autocompleta los tres. `menu` también habla de la reputación en la ayuda.
- [ ] **Step 5:** PASS. Commit `traders: menú de reputación dibujado y comandos`.

### Task 6: Contenido, referencias y 0.4.0

**Files:**
- Create: `resources/trades/cave_goblin_gems.yml`
- Modify: `resources/traders/{_reference_full,cave_goblin}.yml`, `resources/trades/_reference_full.yml`, `economy.yml`
  (comentario de `max-discount`), `build.gradle.kts`, `plugin.yml`, `fakes/Shop.java`
- Test: `BundledContentTest.java`

- [ ] **Step 1:** `BundledContentTest` exige que las facciones de fábrica carguen, que toda `faction:` tenga archivo, que
  `reputationProblems` salga vacía y que el detector siga sin encontrar ciclos.
- [ ] **Step 2:** `cave_goblin` gana `cave_goblin_gems`: 16 esmeraldas por 1 diamante, `max-uses: 1`, `rarity: rare`,
  `requires: { reputation: neutral }`. Si el detector encuentra un ciclo, se sube el coste hasta que no lo haya.
- [ ] **Step 3:** las referencias documentan cada clave nueva con un ejemplo, y las frases «la reputación llega en una
  versión posterior» y «UNLOCKABLE todavía funciona como REPEATABLE» se corrigen. Versión 0.4.0.
- [ ] **Step 4:** `./gradlew test --offline` completo → PASS. Commit `traders: contenido y referencias de la 0.4.0`.

### Task 7: Banco y cliente (con OK de Sack)

- [ ] **Step 1:** pedir el OK para el jar de desarrollo. Sin él, parar aquí. Cómo se enciende el banco:
  `docs/traders/CONTINUAR.md`.
- [ ] **Step 2:** con la base de la 0.3.0: migra a la v4, deja copia (SQLite) y conserva todo. Repetir con MariaDB.
- [ ] **Step 3:** guion nuevo `qa5.js`: comprar hasta el tope diario, cruzar a Neutral y ver abrirse el intercambio,
  `setreputation` a −200 con la confirmación abierta, la tienda cerrada por clic y por `open`, y los puntos iguales tras
  reiniciar.
- [ ] **Step 4:** con RPGRoll y Ascension en el banco: una facción enlazada suma allí, el descuento se aplica una sola vez
  en el comerciante y en `/tienda`, y sin Ascension todo arranca. Con Quests: una misión da puntos.
- [ ] **Step 5:** repetir `qa.js`, `qa3.js` y `qa4.js`. Los que esperan precios fijos, con los descuentos de los niveles en 0.
- [ ] **Step 6:** con el OK de Sack, su cliente: menú de reputación, botón en el principal, intercambio bloqueado, aviso de
  subida de nivel y tienda cerrada.
- [ ] **Step 7:** `docs/traders/QA-fase5.md`, spec al día (§8 según las decisiones), `CONTINUAR.md` y commit.

**Hecho cuando:** las pruebas pasan; en el banco los puntos sobreviven a un reinicio, nadie gana comerciando más que el tope diario,
ningún descuento se cuenta dos veces y un jugador hostil no puede comerciar hasta recuperarse.
