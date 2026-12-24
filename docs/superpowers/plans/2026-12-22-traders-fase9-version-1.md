# RPGRoll Traders — fase 9 (1.0): catálogo de 20, seguridad, balance y salida a la venta — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Estado:** aprobado por Sack el 2026-12-22. En marcha la 0.8.0 (tareas 1 a 5). Jar, banco y cliente piden otro OK.

**Goal:** Traders sale a la venta como 1.0: los 20 comerciantes de la spec con su aspecto, precios que no dejan ganancia sin fin, lo que
quedó sin probar en fases anteriores comprobado, y su documentación.

**Architecture:** El motor cambia poco: una compra de varias unidades pasa a ser una sola operación, y los intercambios aprenden a pedir un
plugin o una estación. Todo lo demás es contenido YAML con reglas de precio que una prueba vigila. Las skins de los oficios son texturas
del paquete de recursos (`skinPatch` del maniquí), sin subir nada a internet.

**Tech Stack:** Java 25, Paper API 26.1.1, RPGRoll-Lib 1.1.16, JUnit 5.11.4 + Mockito 5.15.2. Skill `minecraft-models` para los modelos;
`tools/traders/*.py` para skins, ítems y menús.

**Spec:** `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md`, §4, §8, §10.3, §11, §15, §16, §17 y §19.

## Decisiones tomadas al planear [Claude] — para que Sack las apruebe

1. **Tres entregas.** 0.8.0: motor, seguridad y rendimiento (tareas 1 a 6). 0.9.0: el catálogo de 20 (tareas 7 a 11). 1.0.0:
   documentación, jar de venta y salida (tareas 12 y 13). Cada una con su banco y sus OK.
2. **Las skins van en el paquete de recursos, no en MineSkin.** Paper deja que un maniquí lleve una textura del paquete. Así no se sube nada
   a una web ajena. A cambio, sin SackResourcePack se ve un aldeano (`fallback-body`), y a quien rechace el paquete le saldrá la textura rota.
   La tarea 4 lo prueba con la herrera antes de dibujar las demás; si en el cliente no se ve bien, vuelvo a preguntarte por MineSkin.
3. **Quedan fuera de la 1.0 la reparación de la herrera y la identificación de artefactos.** La spec las nombra, pero son sistemas nuevos con
   su menú, y RPGRoll-Artifacts no existe. Pueden ser una 1.1.
4. **La cartógrafa no vende mapas de estructuras.** Buscar una estructura para el server entre 10 y 20 segundos (ya nos pasó con `locate`).
   Vende el rumbo mercante y material de cartografía.
5. **No se toca ningún otro módulo.** RPGRoll-Magic, RPGRoll-Fishing y RPGRoll-Dungeons no ofrecen sus ítems a los demás. El hechicero vende
   libros encantados, la pescadora compra pescado de Minecraft y el mercader de las profundidades no vende llaves. Hacerlo bien serían
   pocas líneas en cada uno, con su propia versión: lo dejo apuntado.
6. **Lo que necesita otro plugin no se ve si falta** (`plugin: RPGRoll-Utilities` en el intercambio), en lugar de salir como «no disponible».
7. **Precios por regla**, tomando la tienda de fábrica de Economy: los comerciantes venden al 90 % de lo que cobra ella y compran al 36 %. Con
   todos los descuentos a favor del jugador siguen sin dejar ganancia. Una prueba lo comprueba producto a producto.
8. **`kind: RANDOM` se quita.** Nunca hizo nada distinto de `REPEATABLE`, y es mejor quitarlo antes de vender. Avisa de usar `rotation`.
9. **Dos tableros nuevos**, el de la cocina y el de la caza, con su bloque. Las facciones siguen siendo una.
10. **El mercader del vacío sale solo con un evento** (`/rpgtraders event <mundo> vacio`), y el coleccionista, con un silbato que da un
    encargo especial de caza. El vendedor de temporada necesita RPGRoll-Seasons.
11. **Instalaciones que ya existen:** los archivos nuevos se añaden solos. Los comerciantes nuevos que aparecen por el mundo empezarán a salir
    al actualizar. Hoy solo afecta a los bancos: Traders no está en ningún servidor.
12. **Precio de venta: 9.99 USD / 199.99 MXN**, decidido por Sack el 2026-12-23.

## Global Constraints

- Worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nunca en `E:\Dev\RPGRoll`. Sin subagentes.
- Versión en `traders/build.gradle.kts` y `plugin.yml`: `0.8.0` en la tarea 5, `0.9.0` en la 10 y `1.0.0` en la 12. Ningún otro módulo se toca.
- Los YAML de la 0.7.1 siguen valiendo, salvo `kind: RANDOM`. La base pasa de la v6 a la v7 en la tarea 1, con su copia automática.
- Sin el otro plugin, Traders arranca sin errores ni avisos por su contenido de fábrica.
- Todo lo ajustable, en YAML, y cada clave nueva en su `_reference_full.yml`. Solo clic izquierdo en los menús. Textos en `lang/` es, en y
  pt_BR. Comentarios en español.
- Nombres, texturas y modelos originales. Nada copiado de Goblin Traders ni de Bountiful.
- `./gradlew :traders:test --offline` sin preguntar. Jar, push, merge, tienda, docs, servidor y cliente: cada uno con el OK de Sack.
- `git add` solo de los archivos de la tarea, sin `--force`. Sin líneas de atribución.

## Review Focus

1. **Comprar 64 y que falle a la mitad** (sin hueco, sin saldo, sin stock o con la economía caída): se cobra exactamente lo entregado. Tests en
   la 1.
2. **Un servidor que solo tiene Traders y la Lib**: ningún comerciante de fábrica enseña ofertas rotas ni llena la consola. Tests en la 2 y la 8.
3. **Comprar a un comerciante y vender a otro, a la tienda o tras una receta**, con todos los descuentos a favor. Tests en la 7, y con las
   recetas de todos los módulos en el banco (tarea 11).
4. **Un jugador sin permiso, o un id con `../`, en cada orden de admin**: no hace nada y no sale de su carpeta. Tests en la 5.
5. **Una zona protegida que no deja aparecer criaturas**: no queda un comerciante a medias en la base ni se reintenta sin fin. Tests en la 5
   y banco con WorldGuard en la 6.

---

Las rutas de Java cuelgan de `traders/src/main/java/com/sack/rpgroll/traders/` (o su par en `test/`) y los recursos, de
`traders/src/main/resources/`, en todo el plan.

## Primera entrega: 0.8.0

### Task 1: Una compra de varias unidades es una sola operación

Hoy comprar 64 hace 64 cobros seguidos en el hilo principal y Economy guarda la cartera en cada uno: entre 1 y 3 s en el banco.

**Files:**
- Modify: `trade/{TradeTransactionService,Exchange}.java`, `storage/{Migrations,JournalRow,SqlTradeStore,TradeTotal}.java`,
  `gui/{HistoryMenu,MonitorMenu}.java`
- Test: `trade/{TradeTransactionServiceTest,ExchangeTest,ReconcilerTest}`, `storage/{MigrationsTest,SqlTradeStoreTest}`

**Interfaces (Produces):**

```java
JournalRow(..., int times)                       // cuántas veces el intercambio; columna `times`, v7, 1 en las filas viejas
Exchange.Deal(..., int times)                    // costs, results y money ya multiplicados
```

- [ ] **Step 1: Tests que fallan.** Comprar 64 a 2,5: `withdraw` se llama una vez con 160, y hay una fila del diario con `times` 64. Hueco solo para
  40: entrega 40, cobra 100 y devuelve `NO_SPACE`. Saldo para 10: cobra 10 y devuelve `INSUFFICIENT_FUNDS`. Stock 5: `NO_STOCK` tras 5. La economía
  dice que no: 0 entregadas, los ítems vuelven y no baja el stock. El cupón se gasta una vez. La demanda, la reputación y los contratos
  cuentan las unidades hechas. El historial y el monitor suman `times`, no filas. Subida v6 a v7 con filas: siguen contando 1.
- [ ] **Step 2: Verlos fallar.** `./gradlew :traders:test --offline --tests '*trade*' --tests '*storage*'`.
- [ ] **Step 3: Implementar.** En `execute`, buscar el mayor `n ≤ times` que cumple stock, costes, saldo y hueco (búsqueda binaria: las cuatro
  condiciones son monótonas) y hacer un solo `Exchange.run` con todo por `n`. Si `n < times`, se devuelve el motivo que frenó `n + 1`.
  Con `n = 0` no se escribe en el diario.
- [ ] **Step 4: Verlos pasar y commit** `perf(traders): una compra de varias unidades es una sola operación`.

### Task 2: Pociones, libros, plugin y estación en los intercambios

**Files:**
- Create: `item/VanillaVariants.java`
- Modify: `model/{TradeDef,Requirement,TradeKind}.java`, `registry/{TradeParser,TraderRegistry}.java`, `trade/{TradeEngine,TradeNeed}.java`,
  `TradersPlugin.java`, `lang/*.yml`, `trades/_reference_full.yml`, spec §4.2 y §8
- Test: `item/VanillaVariantsTest`, `registry/{TradeParserTest,RegistryTest}`, `trade/{TradeEngineTest,OfferScheduleTest}`

**Interfaces (Produces):**

```java
/** Los tipos potion:, splash_potion:, lingering_potion: y book: del registro Things. */
final class VanillaVariants {
    static List<Things.Give> all()                 // potion:strong_healing, splash_potion:swiftness, book:sharpness/5
}
TradeDef(..., String plugin)                       // null = no pide ninguno
Requirement(String reputation, String factionReputation, String permission, ItemRef item, Set<String> seasons)
TradeNeed.Kind.SEASON                              // detail: las estaciones que valen, separadas por comas
TraderRegistry.tradesOf / poolOf                   // ya sin los que piden un plugin que no está
```

- [ ] **Step 1: Tests que fallan.** `potion:strong_healing` crea esa poción y `ItemMatcher` la reconoce; una poción de otro tipo o con
  nombre no vale. `book:sharpness/5` da el libro con ese encantamiento; `book:sharpness/0`, `book:nada/1` y `potion:nada` no existen.
  Intercambio con `plugin: RPGRoll-Utilities` y sin él: no sale en la tienda, la rotación, el catálogo, el comparador ni el detector, y no
  avisa. Con él, sale. `requires.season: winter` o `[autumn, winter]`: en verano, `LOCKED` y dice la estación; con `UNLOCKABLE`, no
  se ve; sin Seasons, igual que en verano. `kind: RANDOM` se rechaza y el mensaje nombra `rotation`.
- [ ] **Step 2: Verlos fallar, implementar y verlos pasar.** El plugin se pregunta por la misma función que `Integrations.on`, así que apagarlo
  en `integrations.yml` también lo esconde; si no está en esa lista, basta con que esté activo. La estación sale de `Moments.season` con
  `Customer.at()`.
- [ ] **Step 3: Commit** `feat(traders): pociones, libros, plugin y estación en los intercambios`.

### Task 3: Icono propio de cada comerciante

Con 20 comerciantes, el catálogo y el editor no pueden enseñar el primer producto de cada uno: habría repetidos.

**Files:**
- Modify: `model/TraderDef.java`, `registry/TraderParser.java`, `gui/{MenuIcons,CatalogMenu,AdminMenu,CompareMenu}.java`, los seis comerciantes,
  `traders/_reference_full.yml`
- Test: `registry/TraderParserTest`, `gui/{CatalogMenuTest,AdminMenusTest}`, `BundledContentTest`

**Interfaces (Produces):** `TraderDef(..., ItemRef icon)`; null = el de su primer intercambio, como hasta ahora.

- [ ] **Step 1: Tests que fallan.** `icon: minecraft:anvil` sale en el catálogo y en el editor; un icono que no existe cae al primer intercambio y
  avisa una vez. `BundledContentTest.everyTraderHasItsOwnIcon`: todos los de fábrica lo llevan y no hay dos iguales (menos `player_stand`).
- [ ] **Step 2: Verlos fallar, implementar y verlos pasar.** Iconos: `cave_goblin` RAW_IRON, `ember_goblin` QUARTZ, `rift_goblin` ENDER_PEARL,
  `blacksmith` ANVIL, `farmer` WHEAT.
- [ ] **Step 3: Commit** `feat(traders): icono propio de cada comerciante`.

### Task 4: Skins desde el paquete de recursos, con la herrera de piloto

**Files:**
- Create: `tools/traders/skins.py`, `models/skins/herrera.yml`, `resourcepack/assets/rpgroll_traders/textures/entity/skins/herrera.png`
- Modify: `body/{SkinBody,Bodies}.java`, `TradersPlugin.java`, `models/skins/_reference_full.yml`, `traders/blacksmith.yml`
- Test: `body/{SkinBodyTest,BodiesTest}`, `BundledContentTest`

**Interfaces (Produces):**

```yaml
# models/skins/<nombre>.yml
texture: "rpgroll_traders:entity/skins/herrera"   # del paquete; sin él, se usa value/signature y, si tampoco, fallback-body
model: CLASSIC                                    # CLASSIC o SLIM
```

```java
SkinBody(Path skins, BooleanSupplier packServed)  // ¿reparte SackResourcePack el paquete de este plugin?
```

- [ ] **Step 1: Tests que fallan.** Con el paquete servido, el perfil lleva `skinPatch` con esa textura y ese modelo; sin él, usa
  `value` si lo hay y, si no, devuelve vacío y `Bodies` pone el `fallback-body`. Una clave mal escrita o un `model` desconocido avisa con el
  nombre del archivo. `BundledContentTest.everySkinIsDrawn`: cada skin nombrada tiene su YAML y su PNG de 64×64.
- [ ] **Step 2: Verlos fallar, implementar y verlos pasar.** `packServed` es la misma comprobación que usan los menús. Al publicarse el
  paquete por primera vez los cuerpos se rehacen, como ya hace el editor.
- [ ] **Step 3: Dibujar la herrera** con `skins.py` (base común de cuerpo y cara, más capas por oficio) y mirar la vista previa en
  `docs/traders/arte/skins.png` antes de seguir.
- [ ] **Step 4: Commit** `feat(traders): skins del paquete de recursos, con la herrera`.
- [ ] **Step 5: Verla en el cliente** en cuanto haya OK para el jar (tarea 6), antes de dibujar ninguna otra. Si el cliente no la pinta, parar y
  preguntar a Sack por MineSkin.

### Task 5: Repaso de seguridad y cierre de la 0.8.0

**Files:**
- Create: `docs/traders/SEGURIDAD.md` (qué se miró, qué se encontró y cómo se arregló)
- Modify: lo que salga; `docs/traders/CONTINUAR.md`; versiones a `0.8.0`
- Test: `command/TradersCommandTest`, `registry/ContentEditorTest`, `spawn/TraderSpawnServiceTest` y el de cada arreglo

- [ ] **Step 1: Tests de lo que ya debería cumplirse.** Los que fallen son hallazgos.
  - Cada orden de `ADMIN`, sin su permiso: mensaje de permiso y ningún cambio. La prueba recorre la lista, no la copia. El autocompletado no
    enseña ids a quien no puede usarlos.
  - `create`, `edit` y `remove` con `../x`, `a/b`, `C:x`, vacío y 200 letras: rechazados sin tocar el disco.
  - `setreputation` y los precios del editor con `NaN`, `Infinity`, `-1` y `1e308`: rechazados o recortados.
  - Un menú abierto cuando el jugador pierde el permiso, se cambia de mundo, muere, o el comerciante se va o se apaga: la siguiente
    pulsación no cobra.
  - Otro plugin cancela la aparición del cuerpo: no queda fila en la base ni se reintenta en cada tick.
- [ ] **Step 2: Repasar a mano**, contra la lista de la spec §16: el SQL (solo parámetros), el texto que pone un jugador (nombre de tienda de
  Economy) antes de pasar por MiniMessage o códigos `&`, los clics por número de casilla fuera del menú, las entregas al desconectarse y el
  registro, que no debe enseñar claves ni la contraseña de la base.
- [ ] **Step 3: Arreglar cada hallazgo** con su prueba primero, y apuntarlo en `SEGURIDAD.md`.
- [ ] **Step 4: Cerrar.** Versiones, spec, `CONTINUAR.md`, todo el módulo en verde y commit `fix(traders): repaso de seguridad (0.8.0)`.

### Task 6: Banco y cliente de la 0.8.0 (con OK de Sack)

- [ ] Jar de desarrollo. Ver a la herrera en el cliente 26.3, con y sin el paquete aceptado. Es lo primero: decide la tarea 10.
- [ ] `qa10.js`, en SQLite y MariaDB: comprar 64 con dinero (antes y después, en ms), subida v6 a v7, y lo que quedó «sin probar»: Vault sin
  Economy, un cambio de precio a mitad de la confirmación y dos admins a la vez en el editor.
- [ ] Protecciones: WorldGuard con `mob-spawning deny` y GriefPrevention. Los jars ya están en el banco de Mobs (`no-usados`); no hay que descargar
  nada.
- [ ] Muchos a la vez: 20 bots comprando en el mismo comerciante con stock `GLOBAL` de 10 (se venden 10 y la suma de dinero cuadra), 50 puestos
  cargados y 30 comerciantes puestos. `/tick query` antes y durante.
- [ ] El monitor con 1 000 000 de filas. Si tarda más de 3 s, índice por `created_at` en la migración v7.
- [ ] Repetir `qa.js` a `qa9.js` con Dungeons 1.4.1, Structures 1.3.7 y Mobs 1.7.0. Resultados en `docs/traders/QA-fase9.md`.

---

## Segunda entrega: 0.9.0, el catálogo

### Task 7: Reglas de balance, antes que el contenido

**Files:**
- Create: `BalanceTest.java` (en `test/`)
- Modify: `fakes/Shop.java`, `docs/traders/CONTINUAR.md` (la regla)

La referencia es el precio de compra (`buy`) de la tienda de fábrica de Economy, por unidad:

| Sentido | `base` | `min` | `max` |
|---|---|---|---|
| El comerciante vende (`SELL_TO_PLAYER`) | 90 % | 55 % | 180 % |
| El comerciante compra (`BUY_FROM_PLAYER`) | 36 % | 18 % | 50 % |
| El contrabandista vende | 130 % | 90 % | 200 % |

Se redondea a 1 decimal por debajo de 20 y a entero desde ahí. Lo más barato que se puede comprar (55 %) queda siempre por encima de lo más
que se paga (50 %), y también de lo que paga la tienda con el mejor carisma (31 %).

- [ ] **Step 1: Escribir las pruebas.** Para cada intercambio con dinero, un solo producto y precio de referencia: su `base` está a menos de un 3 % de la
  regla y sus límites la cumplen. Los de la 0.7.1 (`farmer_*`, `blacksmith_pickaxe`) y los de monedas van en una lista de excepciones con su
  motivo. Lo que no tiene precio de referencia tiene que estar en otra lista con el suyo: así ninguno entra sin mirarlo.
- [ ] **Step 2: Ampliar `ArbitrageAuditTest.factoryContentIsClean`** con las recetas de Minecraft que tocan productos del catálogo (bloques y
  lingotes, papel, libros, flechas, armaduras de hierro y cuero, comida, redstone) y con cada estación.
- [ ] **Step 3: Verlas pasar** con lo que hay hoy, plantar a propósito un precio malo para ver que fallan, quitarlo y commit
  `test(traders): reglas de balance del catálogo`.

### Task 8: Los nueve oficios

**Files:**
- Create: `traders/{armorer,alchemist,sorcerer,engineer,cook,hunter,fisher,archaeologist,cartographer}.yml` y sus `trades/`, con el id del
  comerciante delante
- Modify: `contracts.yml` (tableros `cocina` y `caza`), `items.yml` (`tablero_cocina`, `tablero_caza`, `silbato`), `tools/traders/items.py`, los
  dibujos que genera, `traders/{farmer,blacksmith}.yml` (cuerpo)
- Test: `BundledContentTest`

V = vende, C = compra. Precio por la regla de la tarea 7; entre paréntesis, el precio base de lo que no tiene referencia. `max-uses` es 4 salvo
que se diga, y la rareza, `common`. «Rota N» = `rotation` con `show: N` y `every: 1d`.

| id | Aparece | Fijos | Rota |
|---|---|---|---|
| `armorer` | `PERMANENT` | V: casco, peto, grebas y botas de hierro; escudo. C: 16 cuero, 16 piel de conejo, 4 escamas de tortuga | 1: plantilla de adorno `coast`, `sentry` o `dune` (600, 1 uso, `rare`, `respected`) |
| `alchemist` | `WANDERING`, `uncommon` | V: `potion:strong_healing`, `splash_potion:strong_healing`. C: 16 verruga, 16 ojos de araña, 4 lágrimas de ghast | 2: `long_swiftness`, `long_fire_resistance`, `strong_strength`, `long_water_breathing`, `long_slow_falling` |
| `sorcerer` | `WANDERING`, 18:00-06:00, `rare` | V: 16 frascos de experiencia; `book:mending/1` (1 uso, `epic`, `respected`). C: 32 lapislázuli, 16 amatista, 16 perlas | 2: `sharpness/5`, `efficiency/5`, `unbreaking/3`, `protection/4`, `looting/3` (1 uso, `rare`) |
| `engineer` | `PERMANENT` | V: 8 repetidores, 8 observadores, 4 tolvas, 8 pistones pegajosos. C: 32 redstone, 32 cuarzo, 16 bolas de slime. Con Utilities, V: 2 `utilities:circuit_basic` (80), `utilities:motor` (300, `uncommon`) | — |
| `cook` | `STRUCTURE`, las cinco aldeas, `common` | V: 16 filetes, 8 pasteles de calabaza, 16 zanahorias doradas. C: 16 manzanas, 16 huevos, 16 calabazas. Tablero `cocina` | — |
| `hunter` | `BIOME`, bosques y taigas, `common` | V: 64 flechas, 16 espectrales, ballesta. C: 64 carne podrida, 32 huesos, 32 hilo, 32 pólvora. Tablero `caza` | — |
| `fisher` | `BIOME`, ríos, playas y océanos, `common` | V: caña, `book:lure/3` (400, 1 uso, `rare`). C: 16 bacalaos (18), 16 salmones (24), 16 sacos de tinta | 1: C 4 peces globo (20) o 4 peces tropicales (20) |
| `archaeologist` | `BIOME`, desiertos y badlands, `uncommon` | V: pincel; catalejo | 3: C un fragmento de cerámica `angler`, `prize`, `skull`, `snort`, `heart` o `howl` (40, 2 usos) |
| `cartographer` | `WANDERING`, `uncommon` | V: `traders:mapa` (60), mapa en blanco, brújula, patrón de estandarte del globo (200). C: 16 tinta luminosa, 32 plumas | — |

| Tablero | Diarios | Semanal | Especial |
|---|---|---|---|
| `cocina` | `despensa` (DELIVERY: 32 calabazas, 32 huevos, 32 manzanas), `fogones` (COOK: 32 bacalao, 16 cordero, 16 conejo) | `gran_guiso` (COOK: 192 filetes) | `encargo_dulce` (DELIVERY: 4 tartas; da un cupón) |
| `caza` | `rastro` (HUNT: 20 zombis, 10 creepers, 8 ahogados), `pieles` (DELIVERY: 32 cuero, 64 huesos, 64 hilo) | `gran_batida` (HUNT: 120 zombis) | `trofeo` (DELIVERY: 16 membranas de fantasma; da `traders:silbato`) |

Pagos de los contratos: una entrega, 1,6 veces lo que paga un comerciante por lo mismo (la prueba que ya existe pone el tope en 2); los demás, como sus
pares de `campo` y `mina`.

- [ ] **Step 1: Tests que fallan.** Los tableros son `campo`, `mina`, `cocina` y `caza`, con un encargo de cada tipo de plazo y una entrega. Cada
  tablero tiene su bloque con receta y dibujo. `silbato` solo sale de `trofeo`. Con solo Minecraft y la Lib, ningún comerciante de fábrica
  tiene una oferta `BROKEN`; `theTestShopHasEverything` incluye los nuevos.
- [ ] **Step 2: Escribir el contenido**, con dos frases de saludo y al menos dos preguntas de `talk` por comerciante. Cuerpos: `skin:` con el nombre del
  oficio (llegan en la tarea 10) y su aldeano de `fallback-body`.
- [ ] **Step 3: Dibujar los dos tableros y el silbato** y mirar la vista previa.
- [ ] **Step 4: Verlos pasar, también los de la tarea 7, y commit** `feat(traders): nueve oficios y dos tableros`.

### Task 9: Los seis especiales

**Files:**
- Create: `traders/{collector,smuggler,dungeon_merchant,wandering_peddler,season_vendor,void_trader}.yml` y sus `trades/`
- Modify: `items.yml` (`moneda_vacio`, `PLAIN`), `tools/traders/items.py` y su dibujo
- Test: `BundledContentTest`, `BalanceTest`

| id | Aparece | Intercambios |
|---|---|---|
| `collector` | `SUMMONED` con `traders:silbato`, enfriamiento 1 d, 15 min | C, 1 uso: corazón del mar (400), huevo de sniffer (500), disco `pigstep` (400), cráneo de esqueleto Wither. V: tótem de la inmortalidad (`UNIQUE`, `legendary`) |
| `smuggler` | `WANDERING`, 20:00-05:00, `rare` | V, con la regla del contrabandista: 8 TNT, 16 perlas, `potion:invisibility`, 32 pólvora. Cada compra, `reputation: {blacksmith: -2}`. C: sello del gremio (150, 1 uso, `gremio_subterraneo: -10`) |
| `dungeon_merchant` | `DUNGEON` | V: `potion:strong_healing`, `potion:long_regeneration`, manzana dorada, 64 flechas, 16 filetes. Con Items: `item:healing_potion` (45) |
| `wandering_peddler` | `WANDERING`, `common` | Rota 4: V 16 brotes de cerezo, 16 de roble pálido, 16 bayas luminosas, 16 pepinos de mar, 64 bambú, flor de esporas, 32 enredaderas, 64 musgo, 16 cactus, 32 podzol |
| `season_vendor` | `WANDERING`, las cuatro estaciones, `uncommon` | `UNLOCKABLE` con `requires.season`. Primavera: 16 brotes de cerezo, 16 girasoles. Verano: 64 rodajas de melón, `potion:long_fire_resistance`. Otoño: 8 pasteles de calabaza, 32 bayas dulces. Invierno: 16 zanahorias doradas, `potion:long_night_vision` |
| `void_trader` | `EVENT vacio`, 20 min | Por `moneda_vacio`: 2 conchas de shulker dan 1; 4 alientos de dragón dan 1; una estrella del Nether da 12. V: `book:mending/1` por 8; élitros por 40 (1 uso, `legendary`). Con Items: `item:phoenix_feather` e `item:ancient_orb` por 25 |

- [ ] **Step 1: Tests que fallan.** Son 20 más `player_stand`. Cada estación deja ver exactamente dos ofertas del vendedor de temporada. Nadie da dinero
  por `moneda_vacio` ni por `silbato`. El sello sigue abriendo `cave_goblin_scrap`. Los seis pasan `BalanceTest`.
- [ ] **Step 2: Escribir el contenido, dibujar la moneda del vacío, verlos pasar y commit** `feat(traders): los seis comerciantes especiales`.

### Task 10: Skins, modelos y cierre de la 0.9.0

**Files:**
- Create: `models/skins/*.yml` y su PNG para `armorer`, `alchemist`, `sorcerer`, `engineer`, `farmer`, `cook`, `hunter`, `fisher`, `archaeologist`,
  `cartographer`, `smuggler`, `wandering_peddler` y `season_vendor` (13); `tools/traders/personajes.py`;
  `bodies/{coleccionista,mercader_profundidades,mercader_vacio}.yml` y `models/rpgroll_{coleccionista,mercader_profundidades,mercader_vacio}.bbmodel`
- Modify: `tools/traders/skins.py`, spec §11.1, §11.2 y §19, `docs/traders/CONTINUAR.md`, versiones a `0.9.0`
- Test: `BundledContentTest` (`everySkinIsDrawn` y los modelos, que ya se comprueban)

- [ ] **Step 1: Las 13 skins**, sobre la base de la herrera. Cada oficio se reconoce por la silueta y el color a 10 bloques: mirar la vista previa
  con las 14 juntas y a tamaño pequeño.
- [ ] **Step 2: Los tres modelos** con la skill `minecraft-models` (leerla antes): coleccionista con mochila de vitrinas, mercader de las profundidades
  con farol y armadura vieja, mercader del vacío flotando y sin pies. Animaciones `idle` y `walk`. Vista previa por delante y por detrás.
- [ ] **Step 3: Verlos pasar y commit** `feat(traders): skins de los oficios y modelos de los especiales (0.9.0)`. Enseñar a Sack las vistas previas.

### Task 11: Banco y cliente de la 0.9.0 (con OK de Sack)

- [x] `qa11.js`: abrir los 20, hacer cada intercambio una vez y cuadrar el dinero con el libro de Economy; cada forma de aparecer, con el silbato, el
  evento y las cuatro estaciones; los dos tableros nuevos.
- [x] `/rpgtraders audit arbitrage` con todos los módulos que traen recetas instalados: cero vueltas. Aquí se ajustan los precios de Utilities.
- [x] Servidor con solo la Lib y Traders, y otro con Vault sin Economy: sin errores, sin avisos y sin ofertas rotas.
- [x] Subida de la 0.7.1 a la 0.9.0 con datos y con un comerciante de fábrica editado a mano: se respeta.
- [x] Cliente aparte: las 14 skins, los tres modelos y los goblins de brasas, de la grieta, de arena y de escarcha, que nunca se han visto en él.
  El catálogo y el editor con 20. Ampliar `QA-fase9.md`.

---

## Tercera entrega: 1.0.0

### Task 12: Documentación y versión final

**Files:**
- Create: en un worktree nuevo de `E:\Dev\RPGRollDocs`, desde `origin/main`: `src/pages/Traders.tsx` y `src/pages/copy/traders.ts` (es, en, pt)
- Modify: ahí mismo, los registros donde ya está `structures` (`App.tsx`, `content/{nav,search,addons,integrations,pageFiles}.ts`,
  `i18n/{translated.ts,data/addonBlurbs.ts}`); en RPGRoll, `README.md`, `docs/traders/CONTINUAR.md` y versiones a `1.0.0`

- [x] **Step 1: Repasar los textos del jar** en los tres idiomas: `LangKeysTest` en verde y lectura entera de los `_reference_full.yml` y de cada
  comentario de configuración, comparándolos con lo que hace el código.
- [x] **Step 2: Escribir la página**: qué es y qué necesita, primeros pasos (poner a la herrera y abrirla), crear un comerciante y un intercambio
  desde el juego y en YAML, aparición, precios y arbitraje, reputación, contratos, puestos de jugador, objetos, comandos y permisos,
  integraciones, y límites conocidos. Ahí van ItemsAdder, Oraxen y Nexo, «sin probar en el juego», y que las skins piden el paquete.
- [x] **Step 3: Compilar la web en local** y mirarla a 360 y 1280 px en los tres idiomas. Commit local en los dos repositorios, sin push.

### Task 13: Revisión final y salida (cada punto, con su OK)

- [x] Revisión de toda la rama desde la 0.7.1, corrección de lo que salga y suite entera del repositorio en verde.
- [x] Push de `traders` y unión a `main`, comprobando antes que es avance rápido.
- [x] Jar de venta, sin `-Prpgroll.dev`, desde un worktree limpio (2026-12-23, de `065abb15`). Sin licencia no arranca y lo explica.
- [x] Probarlo con una licencia de verdad (2026-12-23): una de prueba que cubre todo (`*`), porque `traders` aún no existe en la tienda.
- [x] Capturas para la ficha con el cliente aparte (2026-12-23): 10 en `E:\Dev\RPGRoll-Capturas\32-traders` (escenas en
  `E:\Dev\scratchpad\traders-qa\escenas`, guiones `fotos.js`, `foto.ps1` y `menus.ps1`).
- [x] (2026-12-23) Tienda: `traders` en `PLUGIN_ESPERADO` (`lib/jar.ts`), producto con ficha en los tres idiomas, precio que diga Sack, capturas y versión 1.0.0.
  Revisar los números de «RPGRoll Completo».
- [x] Publicar la documentación (2026-12-23).
- [x] (2026-12-23) Producción: qué comerciantes se encienden en Sackito, copia previa, despliegue y prueba con el cliente. Con su registro en `sackito-network`.
