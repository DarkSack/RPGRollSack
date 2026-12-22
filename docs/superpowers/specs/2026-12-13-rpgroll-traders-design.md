# RPGRoll Traders — diseño (2026-12-13)

Pide: Sack. Origen: encargo «RPGRoll Traders» del 2026-12-13 (comerciantes y NPC comerciales con
reputación, contratos, mercados y economía dinámica; inspirado en Goblin Traders y Bountiful, con
modelos, texturas y nombres originales). Auditoría: `2026-12-13-traders-auditoria.md`.

Decisión de Sack (2026-12-13): **enfoque A**, módulo nuevo. Sack delegó en Claude la elección de contenido
(2026-10-03), así que lo marcado **[Claude]** es decisión de Claude y Sack puede corregirlo.

## 1. Intención

Dar a RPGRoll comerciantes que aparecen por el mundo, con stock y precios que se mueven, reputación con
cada uno y un tablero de encargos. Tiene que reutilizar el dinero, el mercado, las misiones, los NPC y los
modelos que ya existen. Se vende suelto en la tienda y va en Sackito.

**Objetivos**
- 20 comerciantes de ejemplo, ampliables por YAML sin tocar código.
- Intercambios seguros: nunca se pierde ni se duplica un ítem o una moneda, ni con fallos, ni con
  desconexiones, ni con reinicios.
- Precios vivos pero acotados, sin ciclos de dinero infinito.
- Todo lo que el jugador usa a menudo, con un clic izquierdo en un menú.

**Antiobjetivos** (aunque funcione, sería un fallo si…)
- crea un segundo sistema de monedas, de misiones, de mercado o de NPC;
- obliga a comprar el core o cualquier otro módulo de pago para comerciar;
- un reinicio repone stock, borra límites o deja cobrar dos veces;
- un intercambio entrega algo sin cobrarlo, o cobra sin entregarlo;
- se puede comprar en un comerciante y vender en otro (o en `/tienda`, o tras una receta) con ganancia
  sin límite;
- un menú exige clic derecho, Mayús + clic o escribir en el chat para algo de uso diario;
- copia nombres, modelos o texturas de Goblin Traders o Bountiful;
- se declara compatible algo que no se probó en un servidor.

## 2. Enfoques

| Enfoque | Gana | Cuesta |
|---|---|---|
| **A · Módulo nuevo `traders`, solo depende de la Lib (elegido por Sack)** | Se vende suelto. No toca productos publicados. Reutiliza Economy, Quests, Mobs, NPCs y Ascension por puentes blandos | Copia la capa SQL (tercera copia). Necesita dos ganchos pequeños en otros módulos (Mobs y Dungeons, §12) |
| B · Ampliar Economy, NPCs, Quests y Ascension | Cero duplicación | Toca cuatro productos vendidos; la reputación queda atada al core; Traders no se vende suelto |
| C · Módulo autosuficiente con su dinero y sus misiones | Sin dependencias | Duplica lo que el encargo prohíbe duplicar. Descartado |

## 3. Arquitectura

- Módulo Gradle `:traders`, plugin **RPGRoll-Traders**, paquete `com.sack.rpgroll.traders`,
  `rpgroll.addon-conventions`, versión inicial `0.1.0`. `depend: [RPGRoll-Lib]`.
- `softdepend`: RPGRoll-Economy, RPGRoll-Quests, RPGRoll-Mobs, RPGRoll-NPCs, RPGRoll-Ascension,
  RPGRoll-Seasons, RPGRoll-Items, RPGRoll-Dungeons, RPGRoll-Structures, RPGRoll-Utilities, Vault,
  PlaceholderAPI, ItemsAdder, Oraxen, Nexo, floodgate.
- `compileOnly` de `:economy`, `:quests`, `:mobs`, `:ascension` y `:seasons`. Cada uno se toca desde **una
  sola clase puente** que solo se carga si el plugin está activo (patrón de `ItemsBridge` en Economy).
- Licencia embebida en el jar (`license/license.yml`), como los demás módulos de pago.
- Sin core: los requisitos de personaje se dan por cumplidos (regla de la Lib).

### 3.1 Servicios

| Servicio | Hace | Reutiliza |
|---|---|---|
| `TraderRegistry` | Carga `traders/`, `trades/`, `factions/`, `currencies/` y valida referencias | `ContentManager`, `YamlLoader` de la Lib |
| `TradeEngine` | Arma la oferta que ve un jugador: qué intercambios, a qué precio, con qué stock | — |
| `TradeTransactionService` | Ejecuta un intercambio de forma atómica (§5) | Diario al estilo de Utilities |
| `StockService` | Stock, usos, límites, reposición, rotación y reservas (§6) | — |
| `PricingService` | Precio final de compra y venta (§7) | `MarketEngine` de Economy, `Prices` de la Lib |
| `ArbitrageDetector` | Busca ciclos con ganancia (§7.3) | `RecipeSource` de la Lib, tienda de Economy |
| `ReputationService` | Puntos y niveles por comerciante y por facción (§8) | `FactionEngine` de Ascension (enlace opcional), `PriceSource` |
| `ContractService` | Tablero, oferta, aceptación, plazo y recompensa (§9) | Quests (`QuestManager`, `QuestEngine`, `NpcTalkEvent`) |
| `TraderSpawnService` | Aparición y retirada en el mundo (§10) | Seasons, Structures, Dungeons |
| `NPCAdapter` | Cuerpo del comerciante (§10.3) | Mobs (`MobEngine.spawnMob`), NPCs, vanilla |
| `CurrencyAdapter` | Cobrar y pagar en una moneda (§4.3) | Economy (`WalletService`, `CurrencyManager`) o `VaultEconomy` |
| `EconomyAuditService` | Historial, monitor, reconciliación y `/rpgtraders audit` | `TransactionLedger` de Economy |
| `Storage` | SQLite por defecto, MySQL/MariaDB opcional, un hilo propio, migraciones | Copia de la capa de Structures **[Claude]** |

**[Claude]** La capa SQL se copia de Structures en vez de llevarla a la Lib: moverla obliga a publicar una
Lib nueva y a volver a probar Structures y Utilities. Queda anotado como deuda (`shortcut:` en el código).

## 4. Datos

### 4.1 Comerciante (`traders/<id>.yml`)

```yaml
id: cave_goblin
display-name: "&2Goblin de veta"
category: goblin            # goblin | oficio | especial (solo para ordenar menús y estadísticas)
faction: gremio_subterraneo # opcional, id en factions/
level: 1                    # nivel del comerciante (mueve precios y desbloqueos)
body: mobs:goblin_veta      # §10.3
dialogue:
  greet: ["&7¿Brilla algo en tu mochila, {player}?"]
  hostile: ["&cNo trato con ladrones."]
spawn:
  type: UNDERGROUND
  worlds: [world]
  y-min: -40
  y-max: 30
  rarity: uncommon          # peso de aparición, de spawn.yml
  lifetime: 20m
stock:
  scope: PLAYER             # PLAYER | TRADER | GLOBAL
  restock: { every: 120m }
trades: [cave_goblin_iron, cave_goblin_gems]   # ids de trades/, o en línea con `inline-trades:`
services: [repair]
```

### 4.2 Intercambio (`trades/<id>.yml`)

```yaml
id: cave_goblin_iron
direction: SELL_TO_PLAYER   # SELL_TO_PLAYER (el jugador compra) | BUY_FROM_PLAYER (el jugador vende)
costs:
  - item: minecraft:raw_iron
    amount: 8
result:
  - item: minecraft:emerald
    amount: 2
max-uses: 5
rarity: common              # rareza del producto (rarities de Items si está; si no, la tabla propia)
kind: REPEATABLE            # REPEATABLE | UNIQUE | UNLOCKABLE (para que salga solo a veces: rotation del comerciante)
requires: { reputation: neutral }   # §8; también faction-reputation, permission, item y season (una o varias)
plugin: RPGRoll-Utilities   # opcional: sin ese plugin el intercambio no existe, y no avisa
enchantments: { allowed: [minecraft:efficiency], max-level: 3 }   # para costos o resultados encantables
price:                       # solo si el intercambio lleva dinero (§7)
  currency: gold
  base: 40
  min: 20
  max: 80
  market: IRON_INGOT         # opcional: id de producto del mercado de Economy
```

`costs` y `result` son listas de ítems. El dinero va solo en `price:`: con `SELL_TO_PLAYER` el jugador lo
paga además de los `costs`; con `BUY_FROM_PLAYER` lo cobra además del `result`. Eso cubre ítem por ítem,
varios ingredientes por un producto, dinero por ítem, ítem por dinero y costos mixtos, sin dos formas de
escribir lo mismo **[Claude, al escribir el plan de la fase 2]**.

### 4.3 Referencias de ítem y monedas

- **Dar**: `tipo:id` del registro `Things` de la Lib (`minecraft:`, `item:`, `gema:`, `mueble:`, `libro:`,
  `llave:`…). ItemsAdder, Oraxen y Nexo entran como tipos `itemsadder:`, `oraxen:` y `nexo:` por puentes
  que Traders registra en `Things`. Pociones y libros de Minecraft, que el material no distingue:
  `potion:strong_healing`, `splash_potion:`, `lingering_potion:` y `book:sharpness/5`.
- **Reconocer** lo que el jugador entrega: un `ItemMatcher` propio de Traders. Material vanilla solo si
  `PaymentItems.isPlain`; RPGRoll-Items por la marca `rpgroll-items:item-id` (como `ItemIdentity` de
  Crafting); ItemsAdder, Oraxen y Nexo por su API. **[Claude]** Vive en Traders; si otro módulo lo
  necesita, se sube a la Lib.
- **Monedas**: con Economy, cualquier moneda de su `currencies/`; `currencies/` de Traders solo dice qué
  monedas usa cada comerciante y su moneda física opcional. Sin Economy, una sola moneda por Vault. Las
  monedas físicas son ítems (`traders:moneda_cobre`), no saldos: no hay segunda billetera.

## 5. Transacción segura

Todo corre en el hilo principal, en el mismo tick: entre el primer y el último paso no puede entrar otro
clic, otra compra ni una desconexión.

1. **Presupuesto**: el menú muestra un precio con id y caducidad (`quote-ttl`, 30 s). Si al confirmar el
   precio cambió más de `quote-tolerance`, se vuelve a mostrar.
2. **Comprobar**: requisitos, stock, límites, saldo, ítems y **espacio para el resultado** (simulado en
   una copia del inventario). Si algo falla, no se toca nada.
3. **Diario**: fila `PENDING` con id de transacción, jugador, intercambio, costos y resultados exactos.
4. **Cobrar**: quitar los ítems (se apuntan las pilas exactas) y luego el dinero. Si el dinero falla
   (`EconomyResult` distinto de éxito, o Economy caída), se devuelven los ítems y la fila pasa a
   `ROLLED_BACK`.
5. **Entregar** los resultados y descontar stock y usos. Fila `COMMITTED`. El dinero ya quedó en el libro de
   Economy, porque `WalletService.withdraw`/`deposit` lo apuntan solos: Traders les pasa `MARKET_BUY` o
   `MARKET_SELL` y la descripción `traders:<trader>:<trade>:<tx>`, y no apunta nada más allí. Los
   intercambios sin dinero (y todos, con Vault) solo quedan en el diario de Traders.
6. Si una excepción corta los pasos 4–5, se compensa al momento. Lo que no se pueda devolver en el
   momento va al **buzón** del jugador (tabla `pending_delivery`, ítems serializados y dinero), que se
   entrega al entrar o desde el menú.

**Persistencia y reinicios.** Las escrituras van a la cola SQL de un hilo. Al apagar se vacía la cola. Al
arrancar, las filas `PENDING` sin cierre se reconcilian: si se cobró y no se entregó, se manda al buzón; si
no se cobró, se cierran. Stock, usos y próxima reposición se guardan con **marcas de tiempo absolutas**, así
que reiniciar no repone nada antes de tiempo.

**[Claude] Riesgo aceptado**: si el proceso muere de golpe (corte de luz, `kill -9`), se pierden como mucho
las escrituras de la cola en ese momento (normalmente menos de un segundo). Lo único que puede perderse es
el descuento de stock de esas compras, nunca ítems ni dinero, porque esos los guarda Minecraft y Economy.

## 6. Stock

- **Ámbitos**: `GLOBAL` (todo el servidor), `TRADER` (cada comerciante en el mundo), `PLAYER` (cada jugador
  con cada comerciante). Se elige por comerciante; el bloque `stock` de un intercambio lo sustituye entero y tiene que
  decir su `scope`.
- **Reposición**: cada `every` minutos, a una hora del día (`at: "06:00"`) o al azar entre `min` y `max`.
  Repone del todo o `amount` unidades.
- **Rotación**: `rotation: { pool: [...], show: 4, every: 1d }`. La selección usa una semilla
  (comerciante + periodo), así que el mismo periodo da la misma oferta aunque se reinicie.
- **Agotado**: el producto se ve en gris con la hora de reposición.
- **Límites diarios** por jugador e intercambio, y por jugador y comerciante.
- **Reservas**: al abrir la confirmación, se aparta el stock `reserve-seconds` (15 s). Si el jugador cierra
  o se desconecta, se suelta.
- **Ofertas especiales**: un intercambio puede tener `special: { chance, discount, duration }`.
- **`UNIQUE`**: una vez por jugador para siempre, con cualquier comerciante. Ni `restock` ni un reinicio lo devuelven.

## 7. Precios

### 7.1 Fórmula

```
base   = price.base, o el precio del mercado de Economy si `price.market` existe y Economy está
precio = base × stock × rareza × nivel × región × estación × evento × (1 − descuento)
```

- `stock` = `1 + k·(1 − stock/máximo)` para compras; el inverso para ventas. Sin stock limitado, 1.
- `rareza` y `nivel`: tablas de `economy.yml`.
- `estación` y `evento`: por intercambio, en `price.seasons` y `price.events` (`{winter: 1.4}`); lo que no está ahí vale 1. Si
  el precio sale del mercado de Economy, su región y su estación ya cuentan y `price.seasons` no se aplica. Lo que un comerciante
  paga se mide contra lo más barato que él lo vende en cualquier estación o evento, y el detector usa los extremos: esperar a otra
  estación no es negocio.
- `región`: la del mercado de Economy cuando el precio sale de ahí; si no, 1.
- `descuento`: el del nivel de reputación (§8) más `Prices.discount(player, faction)` (carisma del core,
  facción de Ascension), con un tope total (`max-discount`, 40 %).
- **Oferta y demanda**: si el producto cotiza en Economy, cada unidad comprada o vendida se apunta en su
  `MarketEngine` y el precio sale de ahí. Si no cotiza, Traders lleva una presión propia por comerciante con
  el mismo modelo (acumulador que decae) **[Claude]**: así no hay un segundo mercado global.
- **La demanda nunca favorece al jugador**: solo encarece lo que compra y solo abarata lo que vende. Si no, podría subir él
  mismo un precio y vender más caro.
- **Se cobra el precio que el jugador vio.** Si cambió más de `quote-tolerance` (0.02 = 2 %), se le enseña el nuevo.

### 7.2 Frenos

- `min` y `max` por intercambio, y un tope global en `economy.yml`.
- Variación máxima por hora de la demanda propia (`demand.max-change-per-hour`, 10 %). Sin suavizado: un precio que se
  retrasa reabre la trampa anterior. El mercado de Economy tiene sus propios frenos.
- **Diferencial**: para el mismo ítem en el mismo comerciante, la venta del jugador nunca paga más que
  `compra × (1 − min-spread)`, contando como compra lo más barato que cualquiera podría pagar (con `max-discount`).

### 7.3 Arbitraje

`ArbitrageDetector` arma un grafo: nodos = ítems y monedas; aristas = intercambios de todos los
comerciantes (con el descuento máximo y sin demanda; lo que cotiza en Economy, a su precio base), compra y venta
de la tienda de Economy, y recetas de todos los módulos vía `RecipeSource` (compresión de Utilities,
Crafting, Furniture, vanilla). Busca ciclos con ganancia (Bellman-Ford sobre −log de la tasa).

- Corre al arrancar, al recargar y con `/rpgtraders audit arbitrage`.
- Informa del ciclo paso a paso. Con `on-cycle: disable` desactiva el último intercambio de Traders del ciclo, el que
  paga; por defecto, `warn` **[Claude]**.
- No mira los `UNIQUE`, los regalos ni las ganancias que piden vender a la vez varias cosas de un mismo intercambio.
- Segunda línea en juego: los límites diarios y el diferencial de §7.2.

## 8. Reputación

- **Niveles** en `reputation.yml`, con umbral, descuento, nombre, color e icono: Hostil (< −100), Desconocido (0,
  inicio), Neutral (50), Conocido (200), Respetado (600), Aliado (1500), Legendario (4000) **[Claude:
  umbrales]**. Desconocido es el punto de partida; Hostil solo se alcanza con acciones negativas.
- **Ámbitos**: con cada comerciante (por tipo, no por ejemplar) y con cada facción (`factions/<id>.yml`).
  Lo ganado con un comerciante suma `faction-share` (50 %) a su facción.
- **Fuentes** (`reputation.yml`): compras y ventas (por valor, con tope diario), saludo diario, misiones de
  Quests (`QuestCompleteEvent`, por id o comodín) y lo que diga cada intercambio en `reputation:`, que puede
  restar. Con los contratos (fase 6), cumplirlos, abandonarlos o dejarlos caducar; con los cofres (fase 7),
  romper uno ajeno. Pegar a un comerciante no resta: el clic izquierdo abre la tienda.
- **Hostil**: no le venden ni le compran, ni el comerciante ni los demás de su facción si es la facción la
  que le es hostil. Se recuperan `recovery-per-day` puntos al día hasta salir de ahí.
- **Desbloqueos**: descuento por nivel, intercambios con `requires` (`reputation`, `faction-reputation`,
  `permission`; `season` y `hour` en la fase 8) y comerciantes que solo aparecen desde un nivel con su
  facción. Un intercambio bloqueado se ve con lo que falta; con `kind: UNLOCKABLE` no se ve hasta cumplirlo.
- **Descuentos**: el del comerciante, el de su facción, el carisma y la oferta se suman, y entre todos no
  pasan de `max-discount`.
- **Ascension**: una facción puede llevar `ascension-faction: kingdom` (el id, no el nombre). Lo que se gane
  se suma también allí (`FactionEngine.addReputation`); al revés, no. Traders registra un `PriceSource` para
  sus facciones (así `/tienda` aplica su descuento a las secciones con `faction:`), pero devuelve 0 en las
  enlazadas con Ascension para no contar dos veces.

## 9. Contratos

### 9.1 Modelo

- **Plantillas** en `contracts.yml`: tipo (`DELIVERY`, `HUNT`, `EXPLORE`, `CRAFT`, `FARM`, `COOK`, `GATHER`; con
  Dungeons, `DUNGEON`), rareza, plazo, requisitos, recompensa (dinero, ítems, reputación) y
  **variantes** (cantidad y objetivo concretos: `32 trigo`, `64 trigo`, `10 zombis`…).
- **Traders lleva los contratos**: plazos, pagos, castigos y quién tiene cada uno (tabla `player_contract`). Quests solo
  cuenta el progreso. Cada variante que no sea una entrega es una misión suya creada por código al arrancar, con id fijo
  `traders_<plantilla>_<variante>`; como el id no cambia, el progreso sobrevive a un reinicio.
- **Tableros** (`boards:` en `contracts.yml`): cuántas ofertas diarias y semanales, la probabilidad de la especial y qué
  plantillas. La oferta de cada periodo sale de una semilla (tablero + periodo) y no se guarda. Todos ven las mismas hasta
  que alguien paga por volver a sortear las diarias; cada oferta se cobra una vez por periodo.
- **Al tablero se llega** por un comerciante (`board: <id>` en su archivo pone un botón en su tienda) o con
  `/rpgtraders board <tablero> [jugador]`.
- **Aceptar** = `QuestEngine.forceStartQuest`: la misión pide un permiso que nadie tiene, así que `/quest start` no sirve.
  **Completar** = `QuestCompleteEvent` con prefijo `traders_`: Traders guarda el contrato como hecho y después paga, por el
  mismo camino que un intercambio (diario y buzón).
- **Fallar, abandonar o dejar vencer** resta una parte de la reputación que se habría ganado (`failure-share`). El plazo
  corre también con el jugador desconectado. Lo que se cancela por el servidor (se borró la plantilla, falta Quests) no resta.
- **Entregas**: las lleva Traders entero, con Quests o sin él, y admiten ítems de RPGRoll-Items. Se hacen en el tablero
  donde se aceptaron.
- **Tipos de objetivo nuevos** que Traders registra en Quests y alimenta con sus listeners: `CRAFT_ITEM`
  (crafteo y estaciones de Crafting), `COOK_ITEM` (horno, ahumador, alto horno y estaciones; las fogatas no, porque
  Bukkit no dice quién cocinó), `HARVEST_CROP` (cultivo maduro), `KILL_RPG_MOB`, `TRADE_WITH` (intercambios de Traders) y
  `CLEAR_DUNGEON` (Dungeons no avisa: se mira cada segundo cuándo completó cada jugador conectado cada mazmorra). Caza, exploración y recolección usan los que Quests ya tiene.
- **Límites**: contratos activos por jugador, enfriamiento por plantilla, precio y veces al día para volver a sortear.
  Volver a sortear no repite lo que el jugador ya vio ese día mientras quede otra cosa.
- **Sin Quests** solo funcionan las entregas.
- El contrato en **papel físico** (`give-paper: true`) va con los demás objetos, en la fase 7.

## 10. Aparición y cuerpos

### 10.1 Tipos

`PERMANENT` (puesto por un admin, guardado en SQL), `WANDERING` (cerca de jugadores, con probabilidad cada
X minutos), `TEMPORARY` (vida fija), `BIOME`, `DIMENSION`, `UNDERGROUND` (rango de altura, aire de cueva,
luz máxima), `STRUCTURE` (estructuras vanilla del chunk con `Chunk.getStructures()`, o construcciones de
Structures con `module: {type: traders}`), `DUNGEON` (acción `TRADER` de una sala; uno por partida, y se va con ella), `EVENT`
(mientras dura un evento del mundo, que empieza con `/rpgtraders event`; Seasons lo lanza con su componente `COMMAND`), `SUMMONED` (al usar un ítem:
lo gasta, dura X minutos, con enfriamiento) y `PLAYER_RUN` (opcional; ver §10.4).

### 10.2 Reglas comunes

Rareza (peso), duración, horario (horas y días), condiciones (clima, estación, permiso, jugadores
conectados mínimos) y límites (por mundo, en un radio, global y enfriamiento por jugador). Los temporales
se retiran al apagar y no vuelven; los permanentes se recrean al cargar su chunk.

### 10.3 Cuerpo (`body:`)

| Valor | Qué pone | Necesita |
|---|---|---|
| `mobs:<id>` | Mob de RPGRoll-Mobs con modelo de FreeMinecraftModels | Mobs (+ FMM para el modelo) |
| `skin:<archivo>` | `Mannequin` con skin propia de `models/` | — |
| `villager:<profesión>` / `wandering` | Aldeano o comerciante errante vanilla | — |
| `npc:<id>` | No crea nada: un NPC de RPGRoll-NPCs abre el comerciante con `COMMAND: rpgtraders open <id> {player}` | NPCs |

`body-by-biome` cambia el cuerpo según el bioma donde está, con los mismos valores (fase 7).

Traders marca la entidad (PDC `rpgroll-traders:trader` = id de ejemplar), la hace invulnerable, persistente
según el tipo y sin IA de ataque; cancela el menú vanilla del aldeano. Un clic (izquierdo o derecho, y el
toque de Bedrock) abre el menú. Si `mobs:` no está disponible, cae a `fallback-body` (por defecto,
aldeano).

### 10.4 Puestos de jugadores

Economy ya tiene tiendas de jugador (`PlayerShop`). **[Claude]** `PLAYER_RUN` no crea un segundo sistema:
pone un cuerpo de comerciante delante de una tienda de Economy y vende lo de ella.

Hecho en la 0.7.1. El jugador pone el puesto comercial llevando la licencia (`stalls:` en `config.yml`: comerciante, licencia,
máximo por jugador) y elige en su menú cuál de sus tiendas enseña. El comerciante sale detrás del bloque y se llama como la tienda.
Los demás compran 1, 8 o 64 al precio que ven. Solo su dueño lo recoge o lo rompe. El cofre comercial, pegado al puesto, pasa a la
tienda cada `chest-every` lo que ya vende, hasta `max-stock` por línea; admite tolvas, que meten pero no sacan.

## 11. Objetos, modelos y menús

### 11.1 Objetos

Hechos en la fase 7, en `items.yml`: tableros (un bloque por tablero), campamento, monedas, bolsa, contrato, sello, cupón, mapa
(una brújula que apunta al más cercano) y catálogo. Hechos en la 0.7.1, con los puestos de jugadores: puesto comercial, cofre
comercial y licencia. La insignia de reputación no se hace: el nivel ya se ve en tres menús. Hechos en la 0.9.0: los tableros de la
cocina y de la caza, el silbato que llama al coleccionista (solo sale del trofeo del tablero de la caza) y la moneda del vacío.

| Objeto | Para qué | Cómo se consigue |
|---|---|---|
| Tablero de contratos (bloque, fase 7) | Abre el tablero de su zona | Receta (madera + papel + tinta) |
| Puesto comercial (bloque) | Puesto de un jugador (§10.4) | Receta |
| Campamento (bloque) | Atrae ambulantes cerca (sube su probabilidad) | Receta (fogata + lana + cofre) |
| Monedas físicas (cobre, plata, oro) | Pago alternativo; se cambian por saldo | Ventas a comerciantes, botín |
| Bolsa de mercancía | Paquete sorpresa de un comerciante | Se compra |
| Contrato (fase 7) | Papel del encargo aceptado | Al aceptar |
| Sello y licencia | Desbloquean intercambios o el puesto de jugador | Contratos raros, comerciantes |
| Cupón | Descuento de un solo uso | Contratos, eventos |
| Mapa comercial | Marca dónde está un comerciante raro | Cartógrafo |
| Insignia de reputación | Se muestra; da el nivel en un ítem | Al subir de nivel |
| Catálogo | Muestra qué vende cada comerciante descubierto | Receta |
| Cofre comercial (bloque) | Repone la tienda de un puesto | Receta |
| Ítem de invocación | `SUMMONED` | Contratos raros, botín de mazmorras |

**[Claude]** Los bloques son bloques vanilla (barril, atril, fogata, cofre) marcados en el PDC del chunk al
ponerlos, con un modelo propio en el ítem, como la mesa de Structures. Recetas registradas con
`Bukkit.addRecipe` (las ve RPGRoll-Recipes sin más).

### 11.2 Modelos

Hechos en la fase 7: goblins de brasas y de la grieta, y la ropa del de veta en desierto y nieve. Hechos en la fase 9: las catorce
skins (`tools/traders/skins.py`) y los modelos del coleccionista y de los mercaderes de las profundidades y del vacío
(`tools/traders/personajes.py`). Bedrock no se prueba: Sackito es solo Java desde el 2026-11-16.

- Goblins (minero, infernal, dimensional) con variantes según el entorno: misma malla, textura por
  bioma (cueva, desierto, nieve, Nether, End). Hechos con la skill `minecraft-models` para FMM, originales.
- Oficios y especiales: `Mannequin` con skins propias (`models/skins/`), o modelos FMM para los especiales
  (mercader dimensional, coleccionista). Las skins de fábrica van en el paquete de recursos, sin MineSkin y con el
  paquete obligatorio (decidido por Sack el 2026-12-22); `value` y `signature` siguen valiendo para skins propias.
- Animaciones: las de FMM (`idle`, `walk`) y BetterModel por Emotes si está.
- **Bedrock**: FMM usa entidades de visualización que Geyser no pinta. Hay que probarlo; si no se ve, los
  goblins llevan `bedrock-body: villager` y, con Floodgate, un jugador de Bedrock ve el cuerpo vanilla
  (holograma propio por jugador) **[riesgo abierto, fase 7]**.

### 11.3 Menús

Tienda, confirmación, compra y venta, comparación de precios (mismo producto en los comerciantes
descubiertos), reputación, tablero, contratos (la lista y cada uno), historial, desbloqueados, diálogo, editor de admin y monitor
económico. Todos en cofre, con la Lib (`InventoryGUI`, `MenuSkin`), y con **solo clic izquierdo**: las
cantidades se eligen con botones (1, 8, 64, todo), nunca con Mayús + clic. Los botones van pintados en el fondo, sin `gui.yml`. Formularios
de Floodgate: fuera de alcance por ahora; el cofre ya es la versión apta para Bedrock **[Claude]**.

## 12. Cambios fuera de Traders

| Módulo | Cambio | Fase |
|---|---|---|
| Mobs | Comprobar que un mob puede ser pasivo, invulnerable y persistente; si su tarea de IA lo impide, una opción `passive: true` | 3 |
| Dungeons | Ninguno, al final: ya deja registrar acciones de sala desde fuera (`ActionRegistry`) y guarda lo que completó cada jugador | 8 |

Cada cambio necesita el OK de Sack para su propio commit y su propia versión.

## 13. Configuración

`config.yml` (almacenamiento, idioma, tiempos), `economy.yml` (multiplicadores, frenos, arbitraje),
`reputation.yml`, `contracts.yml` (plantillas y tableros), `spawn.yml`
(rarezas, límites globales), `gui.yml`, `integrations.yml` (activar o apagar cada puente). Carpetas:
`traders/`, `trades/`, `factions/`, `currencies/`, `models/`, `lang/` (es, en, pt_BR, como el resto de
módulos) **[Claude: `lang/` en vez de `locales/`, por coherencia con los demás]**. Cada carpeta trae un
`_reference_full.yml` documentado, como en Economy.

## 14. Comandos

`/rpgtraders` (palabras traducibles con `command-words.yml`):

| Subcomando | Quién | Hace |
|---|---|---|
| `menu` | jugador | Menú principal (todos los demás) |
| `reputation`, `contracts`, `history`, `catalog` | jugador | Abren su menú |
| `open <comerciante> [jugador]` | admin | Abre un comerciante sin cuerpo (lo usan los NPC de RPGRoll-NPCs) |
| `board <tablero> [jugador]` | admin | Abre un tablero de contratos, también desde un NPC |
| `admin` | admin | Editor y monitor |
| `create`, `edit`, `remove <id>` | admin | Crear, abrir en el editor y apagar (no borra el archivo) |
| `spawn <comerciante> [aquí]` | admin | Pone un ejemplar |
| `restock <comerciante\|all>` | admin | Repone |
| `setreputation <jugador> <comerciante\|facción> <valor>` | admin | — |
| `audit [arbitrage\|player <j>\|tx <id>]` | admin | Auditoría y reconciliación |
| `event <mundo> <evento> [duración\|stop]` | admin | Empieza, alarga o termina un evento del mundo para los comerciantes |
| `reload` | admin | Recarga |

## 15. Integraciones

| Plugin | Uso |
|---|---|
| Economy | Monedas, libro, mercado, tiendas de jugador, `/tienda` en el detector |
| Vault | Moneda única si no hay Economy |
| Quests | Contratos |
| Mobs | Cuerpos con modelo, `KILL_RPG_MOB` en contratos de caza |
| NPCs | NPC fijos que abren comerciantes |
| Ascension | Enlace de facciones |
| Seasons | Comerciantes de temporada y evento; multiplicador de estación |
| Items | Productos con rareza, reparación |
| Structures | Aparición en estructuras de jugadores. El puesto comercial no se da como plano: el jugador pone el suyo dentro |
| Dungeons | Comerciantes de mazmorra, contratos `CLEAR_DUNGEON` |
| Utilities, Crafting, Furniture | Recetas en el detector de arbitraje |
| Combat, Magic, Cooking, Artifacts | Combat y Magic solo venden sus ítems por `Things`. Cooking y Artifacts no existen: cocina por eventos vanilla y estaciones de Crafting; artefactos = accesorios y reliquias de Items |
| LuckPerms | Permisos normales de Bukkit; sin código propio |
| PlaceholderAPI | `%rpgtraders_rep_<id>%`, `%rpgtraders_level_<id>%`, `%rpgtraders_contracts_active%` |
| ItemsAdder, Oraxen, Nexo | Tipos de ítem en `Things` e `ItemMatcher`. Hechos contra su API publicada; sin probar con los plugins |
| Geyser, Floodgate | Saber si el jugador es de Bedrock (cuerpo alternativo) |

## 16. Seguridad y pruebas

Pruebas unitarias (JUnit 5 + Mockito, como el resto) y pruebas en un banco con bots, como Combat:

| Caso | Qué se comprueba |
|---|---|
| Compras simultáneas | Dos jugadores, una unidad de stock global: solo uno la consigue; la reserva caduca |
| Inventario lleno | No se cobra nada; mensaje claro |
| Desconexión | En la confirmación: se suelta la reserva; durante el intercambio: imposible (mismo tick) |
| Fallo de la economía | Economy devuelve `UNAVAILABLE`: se devuelven los ítems, fila `ROLLED_BACK` |
| Reinicio | Stock, usos, límites y reposición iguales tras reiniciar; filas `PENDING` reconciliadas |
| Stock agotado | No se vende; se ve la hora de reposición |
| Precios extremos | Base 0, negativa, enorme: se recorta a `min`/`max`; nada de `NaN` ni infinito |
| Objetos personalizados | Una gema sobre esmeralda no paga como esmeralda; un ítem de Items se reconoce por su id |
| Ciclos de arbitraje | Un ciclo plantado (compra 8 → vende 9) se detecta y, con `disable`, se apaga |
| Duplicación | Abrir dos menús, clic repetido, cerrar en mitad: un solo intercambio |

El repaso de la 0.8.0, con lo que se encontró y su prueba, está en `docs/traders/SEGURIDAD.md`.

## 17. Fases y entregas

| Fase | Entrega | Contenido |
|---|---|---|
| 1 | — | Auditoría (hecha) y este diseño |
| **2** | **0.1** | Ver §18 |
| 3 | 0.2 | Aparición, cuerpos (`NPCAdapter`), gancho de Mobs |
| 4 | 0.3 | Stock completo (ámbitos, rotación, reservas, ofertas), precios dinámicos, detector de arbitraje |
| 5 | 0.4 | Reputación y facciones, enlace con Ascension, `PriceSource` |
| 6 | 0.5 | Contratos y tableros sobre Quests |
| 7 | 0.6 | Objetos y bloques, modelos, todos los menús (0.6.0, jugador; 0.6.1, editor y monitor) |
| 8 | 0.7 | Integraciones restantes (Dungeons, Structures, Seasons, PlaceholderAPI, ItemsAdder/Oraxen/Nexo, puestos de jugador) |
| 9 | 1.0 | Seguridad, balance, catálogo de 20, documentación, jar de venta |

Cada fase lleva su plan en `docs/superpowers/plans/`. Compilar, commit, push, publicar y desplegar, cada
uno con el OK de Sack.

## 18. Alcance de la fase 2 (0.1)

**Entra**
- Módulo `:traders` (Gradle, `plugin.yml`, licencia, `lang/` es/en/pt_BR, `command-words.yml`).
- `TraderRegistry` con `traders/` y `trades/`, validación y `_reference_full.yml` de cada carpeta.
- `ItemMatcher` (vanilla, RPGRoll-Items) y entrega por `Things`.
- `CurrencyAdapter` (Economy si está; si no, Vault).
- `TradeEngine` y `TradeTransactionService` completos (§5), con buzón y reconciliación.
- `Storage` SQLite/MySQL con migraciones: diario, buzón y usos.
- Stock mínimo: `max-uses` con ámbito `PLAYER` o `TRADER` y reposición por intervalo, persistidos. Sin
  cuerpos todavía, el ejemplar de `TRADER` es el propio id del comerciante.
- Precio fijo (sin dinámica): `price.base` recortado a `min`/`max`.
- Menús: tienda, confirmación (con reserva) y buzón; solo clic izquierdo.
- Comandos `menu`, `open`, `history` (texto), `restock`, `audit tx`, `reload`.
- Contenido: `cave_goblin` del encargo y dos comerciantes más para probar (uno con dinero, uno de venta).
- Pruebas de §16 que aplican: inventario lleno, fallo de economía, reinicio (usos), stock agotado, objetos
  personalizados, duplicación.

**No entra**: cuerpos y aparición (los comerciantes se abren con `open` o desde un NPC de RPGRoll-NPCs),
precios dinámicos, reputación, contratos, modelos y objetos propios.

**Hecho cuando**: las pruebas pasan, el banco con un jugador real compra y vende con Economy y con Vault, y
un reinicio en mitad de las pruebas no repone usos ni pierde ítems.

## 19. Catálogo de 20 comerciantes [Claude]

Nombres originales. Los ids son los de los ficheros.

| id | Nombre | Grupo | Aparición | Cuerpo | Qué comercia |
|---|---|---|---|---|---|
| `cave_goblin` | Goblin de veta | goblin | subterráneo, y −40 a 30 | FMM | Minerales en bruto por esmeraldas, gemas |
| `ember_goblin` | Goblin de brasas | goblin | Nether, cerca de lava | FMM | Cuarzo, oro, materiales del Nether |
| `rift_goblin` | Goblin de la grieta | goblin | End, raro | FMM | Perlas, shulker, rarezas del End |
| `blacksmith` | Herrera del yunque | oficio | permanente / pueblos | skin | Herramientas, reparación |
| `armorer` | Armero del remache | oficio | permanente | skin | Armaduras, recortes de armadura |
| `alchemist` | Alquimista de la retorta | oficio | ambulante | skin | Pociones, ingredientes |
| `sorcerer` | Hechicero del candil | oficio | ambulante, noche | skin | Libros encantados y experiencia |
| `engineer` | Ingeniera de pistones | oficio | permanente | skin | Redstone, piezas de Utilities |
| `farmer` | Granjero de surco | oficio | llanuras | skin | Cosechas, contratos de granja |
| `cook` | Cocinera de la olla honda | oficio | pueblos | skin | Comida, contratos de cocina |
| `hunter` | Cazador de la linde | oficio | bosques | skin | Botín de mobs, contratos de caza |
| `fisher` | Pescadora de la red rota | oficio | costa y ríos | skin | Pescado, caña y un libro de cebo |
| `archaeologist` | Arqueólogo de la brocha | oficio | desiertos y badlands | skin | Compra fragmentos de cerámica, vende brochas |
| `cartographer` | Cartógrafa del compás | oficio | ambulante | skin | El rumbo mercante, mapas y brújulas |
| `collector` | Coleccionista de rarezas | especial | invocado | FMM | Compra rarezas caras, vende únicos |
| `smuggler` | Contrabandista de la niebla | especial | ambulante, noche | skin | Precios altos y reputación negativa; compra el sello del gremio |
| `dungeon_merchant` | Mercader de las profundidades | especial | mazmorras | FMM | Pociones, comida y flechas |
| `wandering_peddler` | Buhonero del camino | especial | ambulante | skin | Mezcla rotativa |
| `season_vendor` | Vendedor de temporada | especial | según estación de Seasons | skin | Productos de la estación |
| `void_trader` | Mercader del vacío | especial | evento `vacio` | FMM | Solo monedas del vacío: libros, élitros y reliquias |

## 20. Lo que decide quien construya

- Nombres de clases y paquetes dentro de §3.1, esquema SQL exacto y textos de idioma.
- Valores por defecto de los multiplicadores y umbrales (los de este documento son el punto de partida).
- El orden de las tareas dentro de cada fase.
