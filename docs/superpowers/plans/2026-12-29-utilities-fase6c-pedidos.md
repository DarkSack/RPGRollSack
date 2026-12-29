# Utilities 6C · Pedidos — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** pedir desde la terminal algo que no hay, ver qué gasta y que la red lo fabrique sola, con sus piezas intermedias, usando mesas y máquinas.

**Arquitectura:** tres piezas separadas. El **calculador** es puro: recibe un catálogo de recetas y cuánto hay de cada cosa, y da un plan; no conoce Bukkit. El **procesador** es un dispositivo con
compartimentos (`Bins`) donde vive todo lo de su pedido; un solo sistema recorre los pedidos cada 10 ticks. La **máquina** solo gana una reserva en sus datos: con ella hace la receta del pedido y no recibe
ni saca nada por su cuenta. Lo que pasa entre procesador y máquina se guarda en la misma transacción, con el estado del pedido como un `Companion`.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks` y `FakeWorld`, Mockito, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-29-utilities-fase6c-pedidos-design.md`, aprobado por Sack el 2026-12-29, y el de la fase,
`2026-12-28-utilities-fase6-almacenamiento-design.md`.

## Reglas

- Rama `utilities-fase5`, al día con `github/main`. Se une por avance rápido cuando pase el banco y el cliente. **No se publica ni se despliega:** la venta de Storage, su precio y el despliegue se preguntan.
- Solo `utilities/`, `utilities-storage/`, `common/` si hace falta, `tools/vscode/` y `docs/`. `machines-vehicles/` y la versión 1.2.0 son de otra sesión.
- `…utilities.api` solo crece. SQL solo en su hilo, mundo solo en el principal, ninguna tarea por dispositivo. Una migración del núcleo, la v8, que solo añade.
- **Una máquina sin reserva hace exactamente lo de hoy.** Las pruebas de máquinas que ya existen no se tocan.
- Textos en es, en y pt_BR. Todo menú con fondo dibujado: `skin.button` solo si el icono está en el fondo. Texto y números, con la caja del juego.
- Medidas: 10 000 unidades por pedido (`orders.max-amount`); 2 s y 20 000 pasos de cálculo (`orders.plan-ms`, `orders.plan-steps`); 10 fabricaciones por segundo y 50 RE cada una del juego
  (`orders.crafts-per-second`, `orders.craft-energy`); `orders.recipe-plugins` vacío; un minuto para vaciarse una máquina; cinco minutos para que una reservada sin nada dentro se suelte sin su procesador;
  un minuto entre dos intentos de entregar.
- Tiempos: 8 pedidos con 64 máquinas, menos de 1 ms más por tick que las mismas máquinas solas; calcular 64 procesadores cuánticos con todas las recetas del juego, menos de 1 s y fuera del tick.
- Pruebas: `./gradlew :common:test :utilities:test :utilities-machines:test :utilities-transport:test :utilities-storage:test :machines-vehicles:test --parallel --continue`.
  Punto de partida: 187, 1 859, 40, 14, 14 y 62, sin fallos.

## Decisiones tomadas al planificar

1. **Primero el precio, después el árbol.** El calculador saca de una pasada cuánto «cuesta» una unidad de cada cosa y ordena las maneras por ese precio; luego baja por el árbol probándolas en ese orden. Así
   no prueba todas las combinaciones, que con las recetas del juego son millones.
2. **Si una manera no alcanza para todo, hace lo que puede y sigue con la siguiente:** 10 troncos de roble y 10 de abedul dan 80 tablas aunque ninguno llegue solo.
3. **El plan entero no tiene vueltas**, no solo cada rama: si en una parte el polvo sale del lingote, en otra el lingote no sale del polvo. Con eso, hacer en cualquier orden lo que ya tiene sus
   piezas acaba siempre: nunca se queda un paso esperando a otro que le espera.
4. **«Volver a pedir esa parte» y «la receta ya no existe» son lo mismo:** se calcula otra vez lo que falta con lo que ya tiene el procesador, y se reúne la diferencia.
5. **Una entrega con quien pidió desconectado mira los permisos del dueño del procesador,** como un insertador. En un cofre por el que no se puede preguntar, no entra; en las piezas de Utilities, sí.
6. **Los permisos para reunir se preguntan al dar a Empezar,** todos de una vez, con la persona delante. Si se desconecta mientras reúne, sigue.
7. **La reserva vive en los datos de la máquina** (`order`) y no en una tabla: se guarda con ella y no puede quedar desparejada de lo que lleva dentro.
8. **Los menús básicos van antes que las máquinas** (tarea 5), para que el banco pida como un jugador desde el primer corte.

## Foco de la revisión

- Un jugador, una tubería o un extractor tocan una máquina reservada, o alguien abre su menú con un clic ya en camino: nada del pedido sale ni nada ajeno entra. (Tarea 6)
- Un ítem de Utilities con otro nombre (yunque) lleva el mismo id que uno normal: no puede contarse ni gastarse. (Tarea 3)
- La máquina reservada, o el procesador, se rompe y se coloca en otra red, o en otro servidor con la misma base: no arrastra una reserva muerta. (Tareas 4 y 6)
- Se quita el permiso de pedir, o se rompe la terminal, entre ver el plan y dar a Empezar. (Tarea 5)
- Dos personas empiezan a la vez con los mismos materiales, o con el último procesador libre: uno empieza y al otro le sale el plan nuevo. (Tareas 4 y 5)

## Tareas

### 1. El catálogo de recetas

Archivos: `utilities/…/order/Way.java`, `order/Ways.java`, `recipe/VanillaCrafting.java` (nuevos), `recipe/MachineRecipes.java`, `UtilitiesPlugin.java`; pruebas `WaysTest`, `VanillaCraftingTest` (nuevas).

**Consume:** `RecipeRegistry.all()`, `UtilRecipe`, `UtilRecipe.KEY_NAMESPACE`. **Produce:**
```java
/** Una manera de hacer algo, venga de donde venga. Inmutable y sin Bukkit. */
public record Way(String id, Kind kind, String station, int tier, List<Need> needs, Map<String, Integer> gives, List<Integer> grid,
                  int ticks, long energy, Set<String> fluids) {
    public enum Kind { CRAFT, TABLE, MACHINE }                 // mesa del juego, mesa de Utilities, máquina
    /** Lo que gasta: la misma clave de {@code keys} para toda la cantidad. */
    public record Need(List<String> keys, int amount) {}
}
/** Todas, por lo que dan. */
public final class Ways {
    public Ways(Collection<Way> all);
    public static Ways of(RecipeRegistry tables, MachineRecipes machines, List<Way> vanilla);
    public List<Way> making(String key);
    public Optional<Way> byId(String id);
    public Set<String> keys();                                 // todo lo que alguna da
}
/** Las recetas de mesa de crafteo del servidor. */
public final class VanillaCrafting {
    public static List<Way> read(Iterator<Recipe> recipes, Set<String> namespaces, Function<ItemStack, String> keyOf);
}
// MachineRecipes: public Collection<UtilRecipe> all()
```
`grid`: para cada casilla de la mesa, el índice de su `Need`, o -1; vacío en las demás. `gives` lleva también los cubos y botellas que quedan (`Material.getCraftingRemainingItem`), y nunca las salidas con suerte.

- [ ] **Prueba** en `VanillaCraftingTest`: un cofre son 8 de una misma tabla, con todas las maderas como opciones y sus 9 casillas; dos grupos con las mismas opciones son un solo `Need`; una tarta devuelve tres cubos;
  de otro `namespace` no entra salvo que esté en la lista; una `ComplexRecipe`, una con `ExactChoice` y una cuyo resultado lleva datos no entran.
- [ ] **Prueba** en `WaysTest`: `processor_advanced` sale por mesa (2 procesadores, da 1) y por `assembler` (3, da 2); las comprimidas de Utilities salen como `CRAFT`; una receta solo de líquidos sin objeto no sale; una
  con catalizador lo lleva en `fluids`; las de horno importadas salen con su máquina; las extras con suerte no están en `gives`.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*order*' --tests '*VanillaCrafting*'`. Implementar. En el plugin se rehace en `/rpgu reload` y en `ServerResourcesReloadedEvent`, después de `recipeLoader.reload()`.
- [ ] Verlas pasar. Batería entera. Commit: `Utilities: catálogo de recetas para los pedidos`.

### 2. El que calcula

Archivos: `order/Planner.java`, `order/Plan.java` (nuevos); prueba `PlannerTest` (nueva).

**Consume:** `Ways`, `Way`. **Produce:**
```java
/** Calcula un plan. Puro: vale desde cualquier hilo. */
public final class Planner {
    /**
     * @param held      lo que ya tiene el procesador: se usa antes y no cuesta
     * @param can       si esa manera se puede hacer en esta red y por esta persona
     * @param preferred clave → id de la manera que va primero
     * @param banned    claves que no se sacan del almacén
     */
    public record Ask(String key, long amount, Map<String, Long> stock, Map<String, Long> held, Predicate<Way> can,
                      Map<String, String> preferred, Set<String> banned) {}
    public Planner(Ways ways, int maxSteps, long maxNanos, LongSupplier clock);
    public Plan plan(Ask ask);
    /** El mayor pedido, hasta {@code ask.amount()}, al que no le falta nada; 0 si ni uno. */
    public long most(Ask ask);
}
/** {@code spends} sale del almacén; {@code spare}, lo que sobra. {@code steps} va de las piezas al final. */
public record Plan(String key, long amount, Verdict verdict, List<Step> steps, Map<String, Long> spends, Map<String, Long> missing,
                   Map<String, Long> spare, long energy) {
    public enum Verdict { OK, MISSING, CANNOT, TOO_BIG }       // CANNOT: nadie en la red sabe hacerlo
    /** @param keys la clave elegida de cada {@link Way#needs()} */
    public record Step(String way, long times, List<String> keys) {}
    public long seconds(Ways ways, ToIntFunction<String> machines, int craftsPerSecond);   // aproximado: la estación con más trabajo
}
```
El precio de una unidad de una clave es el menor entre 1 / (lo que hay + 1), si hay, y el mejor de sus maneras: (suma de cantidad × precio) / lo que da. Se repite hasta que no cambia. Lo que no hay ni se puede
hacer cuesta 1 000 000. A igual precio, menos pasos y luego menos energía.

- [ ] **Prueba** con las recetas reales de `utilities` y `utilities-machines`, leídas de sus YAML: 64 `processor_advanced` con todo a mano y todas las máquinas gastan 96 diamantes; sin máquinas y con la mesa T3, 256;
  con las dos, el plan es el de 96.
- [ ] **Prueba:** con 40 circuitos guardados usa los 40 y fabrica el resto; con `banned` no toca ninguno; con `preferred` hace esa aunque cueste más, y si no alcanza usa otra.
- [ ] **Prueba:** 200 de 300 diamantes pierde contra 2 000 de 50 000 de cobre. Con lo mismo, gana el de menos pasos, y luego el de menos energía.
- [ ] **Prueba:** 10 troncos de roble y 10 de abedul dan 80 tablas de cualquiera en una receta que admite las dos, y nunca mezcla en una misma fabricación.
- [ ] **Prueba:** lingote ↔ bloque ↔ pepita y lingote ↔ polvo no dan vueltas; en un mismo plan, si A sale de B, B no sale de A. Pedir algo de lo que ya hay lo fabrica igual: lo pedido no se cuenta como hecho.
- [ ] **Prueba:** una que da de dos en dos deja 1 en `spare`, y otra rama del mismo plan lo usa antes de fabricar más.
- [ ] **Prueba:** falta redstone: `MISSING` con cuánta, y `most` da el mayor que sí; sin nadie que lo haga, `CANNOT`; pasado el tope de pasos o de tiempo, `TOO_BIG`; cantidades que desbordarían un `long`, también. `seconds` con dos
  ensambladoras es la mitad que con una, y nunca da 0.
- [ ] **Prueba al azar** (500 árboles con semilla fija, 5 a 60 recetas, algunas con vueltas): se **ejecuta** el plan sobre un mapa de cantidades, haciendo cada vez un paso cualquiera de los que tienen sus piezas; acaba siempre, da
  lo pedido más `spare`, gasta exactamente `spends` y nada queda negativo.
- [ ] Verlas fallar, implementar y verlas pasar. Medir 64 `processor_quantum` con las recetas del juego (volcadas del banco a un recurso de prueba): menos de 1 s.
- [ ] Batería entera. Commit: `Utilities: cálculo de pedidos`.

### 3. Sacar y guardar sin un jugador

Archivos: `index/NetMoves.java`, `index/FarTaker.java` (nuevos), `index/Withdraw.java`, `index/Deposit.java`, `index/FarFetch.java`, `index/Stock.java`, `pipe/NetChests.java`, `UtilitiesPlugin.java`; pruebas `NetMovesTest` (nueva),
`StockTest`, `NetChestsTest`; las de `Withdraw`, `Deposit` y `FarFetch` que ya hay siguen igual.

**Produce:**
```java
/** Lo que Withdraw y Deposit hacen con los contenedores, sin decir de quién sale ni a quién llega. Solo hilo principal. */
public final class NetMoves {
    public int take(Device from, BlockPos chest, ItemStack what, int amount);                         // 0 si ya no está unido
    public int put(Device from, ItemStack s, Predicate<BlockPos> may, Predicate<BlockPos> holds, Set<BlockPos> touched);   // el orden de la 6B
}
/** A quién le llega lo de un contenedor sin cargar. */
public interface FarTaker {
    boolean valid();
    int room(ItemStack what);
    Withdraw.Result take(BlockPos chest, ItemStack what, int amount);
    boolean saved();
    Object who();                                              // uno a la vez por cada uno
}
// FarFetch.fetch(FarTaker t, Device from, List<Far> chests, ItemStack what, int amount, Consumer<Result> done)
// Stock: Map<String, Long> keys(Function<ItemStack, String> keyOf)   — solo lo que da clave
// NetChests: List<Device> machines(Device processor, Predicate<Device> what)   — ida y vuelta por la red, cara sin cerrar
```

- [ ] **Prueba** en `StockTest`: `keys` junta lo mismo de varios cofres; un lingote con nombre, una espada encantada, un material de Utilities con otro nombre, un disco con número y una batería no salen.
- [ ] **Prueba** en `NetChestsTest`: `machines` da la que toca una tubería por una cara de entrada o de salida, no por una cerrada; no la del otro lado de un puente de un sentido, en ninguno de los dos; sí la del
  otro lado de un nodo abierto; no la de otro dueño sin confianza mutua.
- [ ] **Prueba** en `NetMovesTest`: el orden de guardar es el mismo que en `DepositTest`; `may` falso no recibe; sacar de un cofre que se soltó da 0.
- [ ] Verlas fallar, implementar moviendo el código (no copiándolo) y verlas pasar. Batería entera. Commit: `Utilities: sacar y guardar en la red sin un jugador`.

### 4. El procesador y su pedido

Archivos: `order/ProcessorType.java`, `order/Order.java`, `order/OrderStore.java`, `order/OrderRepository.java`, `order/Orders.java`, `order/PlanCodec.java` (nuevos), `storage/CoreMigrations.java` (v8), `block/BlockFile.java`,
`device/DeviceService.java`, `UtilitiesPlugin.java`, `config.yml`, `utilities-storage/…/blocks/crafting_processor.yml`, `lang/`; pruebas `OrderTest`, `OrderStoreTest`, `OrdersTest`, `PlanCodecTest`, `ProcessorTypeTest` (nuevas),
`MigrationRunnerTest`, `BlockFileTest`, `StorageYmlTest`.

**Produce:** `u_order(id, processor UNIQUE, requester, state, item, amount, plan TEXT, done TEXT, deliver, created_at)`. `plan` no cambia hasta que se vuelve a calcular; `done` es cuántas veces van de cada paso.
```java
/** Ranura 0, la mesa; 1 a 17, lo que no se apila; 256 compartimentos sin tope para lo demás. Límite STORAGE, una por bloque. */
public final class ProcessorType implements DeviceType {
    public static final int TABLE = 0;
    public int tableTier(Device d);                            // 0 sin mesa
    public Map<String, Long> held(Device d);
    public long give(Device d, ItemStack s, long n);           // cuánto entró
    public long take(Device d, String key, long n);
}
public final class Order {
    public enum State { GATHERING, WORKING, BLOCKED, DELIVERING }
    public enum Why { NONE, ENERGY, LIQUID, UNLOADED, MACHINE, SPACE, LOST, RECIPE }
    public UUID id(); public UUID requester(); public Plan plan(); public long left(int step);
}
/** Todos los pedidos cargados. Un sistema cada 10 ticks, no una tarea por procesador. */
public final class Orders {
    /** Vuelve a calcular con lo de ahora; empieza solo si el plan gasta y hace lo mismo que el enseñado. */
    public Start start(Player p, Device terminal, Planner.Ask ask, Plan shown, boolean toPlayer);
    public record Start(Did did, Plan plan) { public enum Did { OK, CHANGED, NO_PROCESSOR, NO_PERMISSION, BUSY } }
    public void cancel(Order o);
    public Optional<Order> of(Device processor);
    public void tick(long now);
}
```
YAML: `type: crafting_processor`.

- [ ] **Prueba** en `ProcessorTypeTest`: en la ranura 0 solo entra una mesa de Utilities, y no sale con un pedido en marcha; por tubería no recibe nada; dos baterías con carga distinta van a dos huecos y salen iguales; sin
  mesa `tableTier` es 0.
- [ ] **Prueba** en `OrdersTest`, reunir: pasa lo de `spends` repartido, 32 pilas por pasada como mucho; lo lejano por `FarFetch`; si falta algo devuelve todo y avisa; quien pidió se va y sigue; dos pedidos a la vez con materiales para uno:
  empieza uno y el otro da `CHANGED`.
- [ ] **Prueba**, trabajar: hace los pasos `CRAFT` y `TABLE` en cuanto tienen sus piezas, 10 por segundo y ni uno más tras un tirón; gasta 50 RE o lo de su receta; sin energía queda en `ENERGY` y sigue sola; el resultado de verdad
  sale de `Crafting`, y si no es el del plan se para en `RECIPE` sin gastar nada.
- [ ] **Prueba**, acabar: lo pedido, lo que sobra y los cubos van al almacén o a quien lo pidió, y si no caben, el resto al almacén; lo que no cabe se queda, se reintenta al minuto y el procesador no acepta otro; con la persona
  desconectada, un cofre protegido no recibe y un cajón sí. Quien pidió recibe el aviso una vez, si está.
- [ ] **Prueba**, cancelar en cada estado: vuelve todo, y lo que hay entre red y procesador antes y después es lo mismo.
- [ ] **Prueba** en `OrderStoreTest`: el pedido y los dispositivos van en una transacción: si falla, se repite entera; un pedido en `GATHERING` al arrancar pasa a cancelado y devuelve; uno en `WORKING` sigue con su `done`; uno cuyo
  procesador ya no existe se borra.
- [ ] **Prueba:** romper el procesador guarda el pedido con su ítem; puesto en otra red que puede acabarlo, sigue; en una que no, `MACHINE`. Copiado en creativo, el pedido es de uno solo: el id del dispositivo.
- [ ] **Prueba** en `PlanCodecTest`: ida y vuelta de un plan de 500 pasos; uno que no se entiende deja el pedido en `RECIPE`, sin perder lo de dentro. En `MigrationRunnerTest`, la v8 sobre una v7 con datos no cambia ninguna fila.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities Storage: el procesador y su pedido`.

### 5. Pedir desde la terminal

Archivos: `gui/CraftablesMenu.java`, `gui/PlanMenu.java`, `gui/WaysMenu.java`, `gui/OrdersMenu.java`, `gui/ProcessorMenu.java`, `order/Asks.java` (nuevos), `gui/IndexerMenu.java`, `gui/PeopleMenu.java`, `gui/TextDialog.java`,
`index/TerminalAccess.java`, `UtilitiesPlugin.java`, `lang/`; pruebas `CraftablesMenuTest`, `PlanMenuTest`, `WaysMenuTest`, `OrdersMenuTest`, `ProcessorMenuTest`, `AsksTest` (nuevas), `TerminalAccessTest`, `PeopleMenuTest`,
`IndexerMenuTest`.

**Consume:** `Orders`, `Planner`, `Stock.keys`, `NetChests.machines`. **Produce:**
```java
// TerminalAccess.Right gana ORDER, letra 'o', el último; SEE, PUT y TAKE no cambian de letra
/** Las preferidas y prohibidas de una terminal, en sus datos: hasta 64 de cada. Y los cálculos en marcha. */
public final class Asks {
    public static Map<String, String> preferred(DeviceView terminal);
    public static Set<String> banned(DeviceView terminal);
    public static void prefer(DeviceView terminal, String key, String way);     // null la quita
    public static void ban(DeviceView terminal, String key, boolean on);
    /** Copia lo de ahora, calcula fuera del hilo principal y llama en él. Uno por jugador: otro cancela el anterior. */
    public void plan(Player p, Device terminal, Session seen, String key, long amount, Consumer<Plan> then);
}
```

- [ ] **Prueba** en `TerminalAccessTest`: una lista guardada por la 6B se lee igual y nadie en ella puede pedir; con confianza y fuera de la lista, sí; pedir sin mirar no vale; pedir sin sacar deja pedir, pero no a tu inventario.
- [ ] **Prueba** en `IndexerMenuTest`: el botón de pedir sale solo con ese permiso y con un procesador en la red; el de los pedidos, también desde la inalámbrica; el indexador no tiene ninguno.
- [ ] **Prueba** en `CraftablesMenuTest`: salen las claves que alguna manera posible da, con cuánto hay; busca en el idioma del jugador; las que tiene prohibidas por permiso no salen; 1 500 no se notan (solo se dibuja la página).
- [ ] **Prueba** en `PlanMenuTest`: gasta, fabrica, falta y sobra, con más de 45 iconos en páginas; Empezar solo con `OK`; «Pedir lo que alcanza» cambia la cantidad; clic derecho en algo que gasta lo prohíbe y recalcula; un clic doble en Empezar
  hace un pedido; con `CHANGED` sale el plan nuevo y no empieza; sin permiso o sin terminal al hacer clic, se cierra y lo dice; dice a qué máquinas pedirá turno.
- [ ] **Prueba** en la caja de la cantidad: 0, -1, `1e9`, letras y 10 001 dicen lo que admite.
- [ ] **Prueba** en `WaysMenuTest`: las maneras posibles con lo que gasta cada una; elegir la marca y vuelve al plan; borrar todas.
- [ ] **Prueba** en `ProcessorMenuTest` y `OrdersMenuTest`: cada paso con hechas y total, el porqué de la parada, cancelar con confirmación solo quien pidió o quien puede usar el procesador; sacar a mano lo que se quedó; poner y quitar la mesa.
- [ ] **Prueba** en `PeopleMenuTest`: cuatro botones por persona, en las mismas filas.
- [ ] Verlas fallar, implementar y verlas pasar. Fondos genéricos hasta la tarea 8. Batería entera.
- [ ] **Cortes, ya aquí:** banco `E:\Dev\scratchpad\utilities-qa-6c-<fecha>`, copia del de la 6B con contenedores, puertos y volúmenes propios. Diez `docker kill` mientras se reúne, se fabrica y se entrega un pedido solo de mesas, contando
  red, procesador y jugador: exacto, salvo lo último movido a un inventario. Si no, no se sigue.
- [ ] Commit: `Utilities Storage: pedir desde la terminal`.

### 6. Las máquinas

Archivos: `order/Turn.java`, `order/Floor.java` (nuevos), `machine/MachineType.java`, `machine/ItemPusher.java`, `pipe/PipeRoutes.java`, `gui/MachineMenu.java`, `order/Orders.java`, `UtilitiesPlugin.java`, `lang/`; pruebas `TurnTest`, `FloorTest`
(nuevas), `MachineTypeTest`, `PipeFeedTest`, `ItemPusherTest`, `MachineMenuTest`, `OrdersTest`: en las que ya existen solo se añade.

**Produce:**
```java
/** La reserva de una máquina, en sus datos («order»), y lo que su dueño permite («orders»). */
public final class Turn {
    public enum Mode { SHARE, FREE_ONLY, NO }                  // sin dato, SHARE
    public enum Phase { ASKED, HELD }                          // ASKED: acaba lo suyo
    /** @param given cuántas operaciones se le dieron y no se han recogido */
    public record Held(UUID processor, UUID order, Phase phase, int step, String recipe, int given, long since) {}
    public static Mode mode(DeviceView d);
    public static Optional<Held> of(DeviceView d);
    public static boolean open(DeviceView d);                  // si recibe por tuberías y de las pegadas
}
/** Reparte los pasos MACHINE entre las máquinas de la red. */
public final class Floor {
    public void work(Device processor, Order o, long now);
    public void release(Order o);                              // recoge lo de dentro y suelta todas
}
```

- [ ] **Prueba** en `TurnTest`: vacía queda `HELD` al momento; ocupada, `ASKED`, y `HELD` en cuanto entradas y salidas quedan vacías; en `FREE_ONLY` ocupada no se toca; en `NO`, nunca; al minuto sin vaciarse vuelve a lo suyo, el pedido prueba con otra y,
  sin otra, da `MACHINE` con su sitio y si es por falta de un ingrediente o de salida; una reservada para un pedido no la coge otro.
- [ ] **Prueba** en `MachineTypeTest`: reservada hace solo la receta del pedido aunque su dueño tenga otra elegida, y al soltarla la elección sigue; no saca nada por sus caras; con la receta desaparecida se queda quieta; de varios bloques, su tanda. Sin reserva, las
  pruebas de siempre.
- [ ] **Prueba** en `PipeFeedTest` e `ItemPusherTest`: ni `ASKED` ni `HELD` reciben objetos por tubería ni de una máquina pegada, y siguen siendo candidatas al soltarse; `HELD` admite por conducto los líquidos de esa receta y no otros; `ASKED` saca lo suyo.
- [ ] **Prueba** en `MachineMenuTest`: reservada, entradas y salidas no responden, tampoco a un clic que llega tarde, las mejoras sí; dice para quién trabaja; su botón cambia entre las tres posiciones; Soltar lo devuelve al procesador, o lo deja dentro si no está cargado.
- [ ] **Prueba** en `FloorTest`: reparte un paso entre cuatro iguales y dos pasos distintos a la vez; no da más de dos tandas por delante; un ingrediente de más de una pila, o que no se apila, usa los huecos que hagan falta; recoge salidas y extras con suerte; cuenta hechas las
  que recogió; una máquina sin más trabajo se suelta aunque el pedido siga; una nueva en la red se usa sin volver a pedir.
- [ ] **Prueba:** sin líquido, `LIQUID` con cuál; máquina sin energía, `ENERGY`; en un chunk sin cargar, las demás siguen y al final `UNLOADED`; depósito de salida lleno, `SPACE`.
- [ ] **Prueba,** reservas muertas: al cargar una máquina cuyo pedido no existe, se suelta; sin su procesador cinco minutos y vacía, también; con algo dentro, espera; rota, el ítem no lleva la reserva.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera.
- [ ] **Cortes:** quince `docker kill` con un pedido de tres niveles en seis máquinas, contando red, procesador y máquinas por materia prima: exacto. Si no, no se sigue.
- [ ] Commit: `Utilities: las máquinas trabajan para los pedidos`.

### 7. Perder una parte, y los comandos

Archivos: `order/Orders.java`, `gui/ProcessorMenu.java`, `gui/PlanMenu.java`, `command/RpguAdminCommands.java`, `UtilitiesPlugin.java`, `utilities-storage/…/StoragePlugin.java`, `lang/`; pruebas `OrdersTest`, `RpguAdminCommandsTest`,
`ProcessorMenuTest`.

**Produce:** `Orders.again(Order o, Player p)`: calcula lo que falta con `held` y lo enseña como un plan; al aceptarlo sustituye al anterior. `/rpgu admin orders` y `/rpgu admin orders cancel <número> [confirm]`.

- [ ] **Prueba:** romper una máquina con piezas dentro deja `LOST` con qué falta; `again` pide solo la diferencia y el total entregado es el del primer pedido; lo que llevaba la máquina sigue en su ítem.
- [ ] **Prueba:** `/rpgu reload` que quita la receta de un paso: lo que ya está en una máquina acaba y luego `RECIPE`; `again` encuentra otra manera o dice que no la hay. Si la receta cambia de cantidades con el mismo nombre, igual.
- [ ] **Prueba:** Storage apagado, o sin licencia, suelta las máquinas y para los pedidos; al volver siguen. Con la config en `orders.enabled: false`, no se empieza ninguno y los que había acaban.
- [ ] **Prueba:** la lista enseña número, quién, qué, estado y dónde; cancelar pide `confirm`; un pedido sin cargar se cancela cuando cargue. Empezar, acabar y cancelar quedan en la auditoría con lo gastado. Un `config.yml` sin `orders` usa los de
  fábrica.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities Storage: pedidos que pierden una parte, y sus comandos`.

### 8. Arte, recetas y herramientas

Archivos: `utilities-storage/art/pedidos.py`, `resourcepack/`, `blocks/crafting_processor.yml`, `lang/*.yml`; `pipe/FlowMeter.java`, `tools/vscode/`, `docs/utilities/BALANCE.md`; pruebas `StoragePackTest`, `StorageYmlTest`, `MenuIdsTest`,
`FlowMeterTest`.

- [ ] Con la skill minecraft-models: procesador parado, trabajando y detenido, distinto de la terminal y de la unidad de lejos. Fondos: lo que se puede pedir, plan, otras maneras, pedidos y procesador; el de personas con cuatro botones, el de la terminal con
  los dos nuevos y el de máquina con el de pedidos. Mirar las vistas previas y comprobar que cada botón se ve sobre su fondo.
- [ ] Receta en la mesa cuántica, apuntada en `BALANCE.md` con lo que gasta y su velocidad: no usa ningún dispositivo y no da vueltas (`GainCheck`).
- [ ] **Prueba** en `FlowMeterTest`: el medidor cuenta los procesadores y los que trabajan. `npm run schema` y `npm test` en `tools/vscode`.
- [ ] Batería entera. Commit: `Utilities Storage: arte, recetas y medidor de la 6C`.

### 9. Banco

Guiones `qa6c.js`, `cortes6c.js` y `carga6c.js` en la carpeta de la tarea 5.

- [ ] **El criterio de la fase:** 64 procesadores avanzados desde mineral en bruto, solos, contados: lo gastado es lo del plan y no queda nada fuera de su sitio.
- [ ] **A la vez:** dos pedidos con materiales para uno; tres procesadores; una trituradora con la mina enchufada, que después sigue con la mina.
- [ ] **Cancelar** reuniendo, en mesas, en máquinas y entregando; **romper** procesador y máquina a medias; `again`.
- [ ] **Paradas:** sin energía, sin líquido, sin sitio, chunk de la máquina y del procesador descargados, y cada una sigue sola.
- [ ] **Quién y qué:** persona de la lista con y sin pedir; cofres en terreno de GriefPrevention; quien pidió, desconectado; espada encantada, lingote con nombre y material con nombre que no se tocan.
- [ ] **Veinticinco `docker kill`** repartidos entre reunir, máquinas, entregar y cancelar. Todo exacto entre piezas nuestras; con un jugador, lo del último segundo.
- [ ] **Lejanos:** materiales en cofres sin cargar, y uno que alguien vació antes.
- [ ] **Versiones:** los mundos de la 5D, la 6A y la 6B, idénticos. Utilities sin Storage y sin Machines, sin errores.
- [ ] Repetir de la 6B `terminal`, `personas` y `dos`, de la 6A `red` y de la 5D `lejos`. De la fase 4, la cadena de máquinas y la de varios bloques.
- [ ] **Rendimiento:** los tiempos de las reglas contra el mismo mundo sin pedidos, y el tick mientras se calcula el pedido grande.
- [ ] Lo que falle se arregla con su prueba en rojo antes. Commit de los arreglos.

### 10. Revisión, cliente y cierre

- [ ] Documentos: `QA.md`, `FEATURES.md`, `CHANGELOG.md`, `ARCHITECTURE.md`, `SECURITY.md`, `BALANCE.md`, `DEVELOPMENT_STATUS.md` y `PROJECT_PLAN.md`.
- [ ] Revisión de toda la rama con el foco de arriba. Lo importante se arregla en una pasada, con su prueba.
- [ ] **Cliente 26.3**, si no lo usa otra sesión: el procesador en sus tres estados, de día y de noche, un pedido entero hecho a mano y todos los menús. Salir y dejar el juego en el menú principal.
- [ ] Baterías, `rebase` sobre `github/main`, comprobar el avance rápido y subir a main.
- [ ] Memoria y resumen a Sack con las decisiones y lo pendiente. Preguntar por la venta de Storage: precio, ficha y despliegue.
