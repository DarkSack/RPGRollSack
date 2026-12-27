# Utilities 5D · Indexador — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** un bloque unido por tuberías a los contenedores de objetos que los enseña juntos, busca por nombre y saca con un clic, también de
los que no están cargados.

**Arquitectura:** los cofres salen de recorrer la red de objetos del indexador contra el sentido de los enlaces y mirar qué toca cada tubería. Todo
lo que sale pasa por `ChestStore`, que ya lleva la cuenta contra las caídas y aprende a usar shulkers y contenedores de otros plugins por
una interfaz de la Lib. De lo no cargado se guarda la última foto en la base; al sacar se carga el camino unos segundos.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks` y `FakeWorld`, Mockito, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-26-utilities-fase5d-indexador-design.md`, aprobado por Sack el 2026-12-26.

## Reglas

- Rama `utilities-fase5`, al día con `github/main`. Se une a main por avance rápido cuando pase el banco y el cliente. No se despliega ni se pone
  Transport a la venta: eso lo decide Sack después.
- Solo `common/`, `furniture/`, `utilities/`, `utilities-transport/` y `docs/`. `…utilities.api` y la Lib solo crecen. Solo API pública de Paper.
- Lib 1.1.19 y Furniture 1.1.15. Utilities y Furniture siguen arrancando con la Lib 1.1.16: lo que use la interfaz nueva va en clases que solo se
  cargan con `LibVersion.atLeast(plugin, "1.1.19")`.
- SQL solo en su hilo, mundo solo en el principal, ninguna tarea por dispositivo. Una migración, la v5, que solo añade tablas.
- Textos en es, en y pt_BR. El menú, con fondo dibujado.
- Indexador: T4, límite `TRANSPORT`, sin energía, sin inventario. `indexer.max-chests: 512`, `indexer.download-names: true`.
- Lejanos: 10 segundos, 64 chunks de camino, una petición por jugador y cuatro en el servidor.
- Tiempos: abrir o buscar con 512 cofres dobles, ningún tick +5 ms; menú cerrado, 0,1 ms nuestros; descargar un chunk con 20 cofres recordados, 2 ms.
- Pruebas: `./gradlew :common:test :furniture:test :utilities:test :utilities-machines:test :utilities-transport:test --parallel --continue`.
  Partida: 1 513 en las tres de Utilities.

## Decisiones tomadas al planificar

1. **La interfaz cuenta por huecos con cantidad `long`**, no por pilas: un cajón es un hueco con 4 000. Quien la implementa guarda sus objetos y, si
   ofrece sus datos persistentes, entra en la cuenta contra caídas de los cofres.
2. **Un contenedor propio puede aparecer después que su chunk.** Los muebles son entidades y Paper las carga aparte. Por eso avisa él, y hasta
   compararlo está en espera, como un cofre.
3. **El recorrido de vuelta se mira por objeto solo si hay enlaces o puentes por medio.** Dos enlaces con marcas distintas hacia la misma red dejan pasar
   cosas distintas; una red sin enlaces se mira una vez.
4. **El menú lee los cofres por tandas de 2 ms por tick** y va sumando. Mientras lee, lo dice. Nada se lee con el menú cerrado.
5. **La foto de un cofre lejano se suma en el hilo principal y se escribe en el de la base:** convertir a bytes 1 000 pilas no cabe en 2 ms.
6. **Guardar al jugador:** una vez por segundo como mucho, en la misma vuelta que envía la cuenta de los cofres.
7. **Una shulker no entra en otra**, tampoco por un insertador: es la regla del juego.

## Foco de la revisión

- El cofre cambia entre dibujar el menú y hacer clic, o dos jugadores sacan lo mismo: sale lo que hay de verdad, nunca de más. (Tarea 6)
- El inventario lleno, o el jugador se va mientras se trae algo de lejos: nada sale del cofre sin llegar a alguien. (Tareas 6 y 8)
- Un mueble con almacén abierto por otra persona, retirado o descargado mientras se saca. (Tareas 2 y 3)
- La red se corta con la parte lejana descargada: no se saca y deja de salir. (Tarea 8)
- La Lib o Furniture antiguas, y un plugin que lanza un error desde su contenedor: el indexador sigue con los demás. (Tarea 3)

## Tareas

### 1. La puerta común en la Lib

Archivos: `common/…/common/block/ItemContainer.java`, `ItemContainers.java`, `ItemContainerEvent.java` (nuevos), `common/build.gradle.kts` (1.1.19), changelog de
la Lib; prueba `common/…/block/ItemContainersTest`.

**Produce:**
```java
/** Un contenedor de objetos que no es un bloque del juego: un mueble, un cajón. Solo hilo principal. */
public interface ItemContainer {
    Block anchor();                                   // siempre el mismo, por cualquiera de sus bloques
    List<Block> cells();
    int slots();
    ItemStack item(int slot);                         // una unidad, o vacío
    long amount(int slot);                            // puede pasar de una pila
    boolean may(Player p);                            // si puede sacar y meter
    int insert(ItemStack s, boolean simulate);        // cuánto entra
    int take(int slot, int amount);                   // cuánto salió
    default PersistentDataContainer data() { return null; }   // se guarda junto con lo de dentro; null = sin cuenta contra caídas
}
/** Quien los tiene; se publica en el ServicesManager, como RecipeSource. */
public interface ItemContainers {
    Optional<ItemContainer> at(Block cell);
    static void register(Plugin owner, ItemContainers source);
    static Optional<ItemContainer> find(Block cell);  // el primero que responda; un error de uno se registra y se sigue
}
/** Un contenedor aparece (colocado o cargado), se descarga o deja de existir. UNLOADED y REMOVED se lanzan antes. */
public final class ItemContainerEvent extends Event {
    public enum Change { APPEARED, UNLOADED, REMOVED }
    public ItemContainerEvent(ItemContainer container, Change change);
}
```

- [ ] **Prueba:** `find` devuelve el del segundo si el primero no lo tiene; si el primero lanza `RuntimeException` o `LinkageError`, responde el segundo y el
  error se registra una vez por plugin; sin nadie, vacío.
- [ ] Verla fallar: `./gradlew :common:test --tests '*ItemContainersTest'`. Implementar. Verla pasar.
- [ ] Commit: `Lib: contenedores de objetos de otros plugins (1.1.19)`.

### 2. Los muebles con almacén

Archivos: `furniture/…/storage/FurnitureContainers.java` (nuevo), `storage/StorageService.java`, `listener/LifecycleListener.java`, `placed/FurnitureService.java`,
`FurniturePlugin.java`, `furniture/build.gradle.kts` (1.1.15), changelog; prueba `furniture/…/storage/FurnitureContainersTest`.

**Consume:** la tarea 1; `FurnitureService.at/definition/canRemove`, `FurnitureIndex`.

**Produce:** `StorageService.live(PlacedFurniture, FurnitureDefinition) → Inventory`, el mismo que ve quien lo tenga abierto, y
`StorageService.changed(PlacedFurniture)`, que lo guarda ya en el mueble.

- [ ] **Prueba:** un mueble con almacén responde por cada uno de sus bloques con el mismo `anchor`; uno sin almacén o una papelera, no.
- [ ] **Prueba:** sacar con alguien mirando cambia lo que ve, y cerrarlo después no devuelve lo sacado; sacar sin nadie queda en el PDC al momento.
- [ ] **Prueba:** `may`: el dueño sí; otro, no si el almacén es `owner-only` (es lo de fábrica); sin él, quien pueda retirarlo según `canRemove`.
- [ ] **Prueba:** colocar y cargar lanzan `APPEARED`; retirar, `REMOVED` antes de soltar lo de dentro; descargar, `UNLOADED` antes de olvidarlo; girarlo,
  `UNLOADED` con sus bloques viejos y `APPEARED` con los nuevos.
- [ ] Verlas fallar, implementar y verlas pasar. Con la Lib vieja, `FurniturePlugin` no toca `FurnitureContainers`.
- [ ] Commit: `Furniture: los almacenes se ofrecen a otros plugins (1.1.15)`.

### 3. Shulkers y contenedores propios en `ChestStore`

Archivos: `utilities/…/chest/ChestWorld.java`, `BukkitChestWorld.java`, `ChestStore.java`, `ChestListener.java`, `chest/CustomChests.java` (nuevo, lo único que toca la
interfaz de la Lib), `world/BukkitWorldAccess.java`, `device/DeviceListener.java`; pruebas `ChestStoreTest`, `ChestListenerTest`, `EndWorkTest`.

**Produce:**
```java
// ChestWorld
/** Un contenedor de otro plugin; null si lo de ahí es del juego o no hay nada. */
Box box(BlockPos p);
interface Box { BlockPos anchor(); List<BlockPos> cells(); List<ItemStack> contents(); boolean may(Player p); int insert(ItemStack s, boolean simulate); int take(int slot, int amount); boolean marks(); }
// ChestStore
/** Saca hasta {@code amount} de lo que sea igual a {@code what}, de las pilas pequeñas a las grandes; cuánto salió. */
public int remove(BlockPos p, ItemStack what, int amount);
public void onBox(BlockPos anchor);                   // apareció: se compara con la base; hasta entonces WAITING
/** Nada enviado sin confirmar. */
public boolean settled(BlockPos p);
```
`contents` da una pila con la cantidad entera aunque pase del máximo; nadie la mete tal cual en un inventario.

- [ ] **Prueba** en `ChestStoreTest`: una shulker colocada mete, saca y se corrige tras un corte como un cofre; romperla y ponerla en el mismo sitio y en otro no
  hereda la cuenta. `insert` de una shulker en una shulker da 0.
- [ ] **Prueba:** `remove` en un cofre doble quita de las dos mitades y cada una apunta lo suyo; pide más de lo que hay y da lo que hay.
- [ ] **Prueba:** un contenedor propio con marca se corrige tras un corte en los dos sentidos; sin marca, no apunta nada y funciona; uno con 100 000 en un hueco
  cuenta 100 000. Antes de `onBox`, `ready` da `WAITING`. Uno que lanza un error da `NO_CHEST` y no para a los demás.
- [ ] **Prueba** en `EndWorkTest`: extractor, insertador y nodo trabajan con un contenedor propio, y el permiso es su `may` con el dueño conectado.
- [ ] **Prueba** en `ChestListenerTest`: `APPEARED` compara, `UNLOADED` envía lo pendiente antes de olvidarlo, `REMOVED` es como romperlo.
- [ ] Verlas fallar, implementar y verlas pasar. Un extremo colocado contra uno de estos lo mira, como a un cofre.
- [ ] Batería entera. Commit: `Utilities: shulkers y contenedores de otros plugins en las tuberías`.

### 4. Qué cofres tiene una red, y el brazo hacia ellos

Archivos: `pipe/NetChests.java` (nuevo), `pipe/Hangers.java`, `pipe/Pipes.java`, `pipe/PipeRoutes.java`, `energy/CableDisplays.java`, `pipe/IndexerType.java` (nuevo),
`UtilitiesPlugin.java`; pruebas `NetChestsTest` y `CableDisplaysTest` (nuevas), `PipesTest`, `PipeRoutesTest`.

**Produce:**
```java
/** indexer: enseña los cofres de su red. Sin inventario; encendido mientras alguien lo mira. */
public final class IndexerType implements DeviceType { public IndexerType(BlockDef def, Supplier<BlockLook> look); }
/** Los cofres que dan a la red de un indexador, mientras no cambie. Solo hilo principal. */
public final class NetChests {
    /** @param chunks los del camino, del indexador al cofre, sin repetir */
    public record Found(BlockPos chest, List<BlockPos> cells, List<ChunkKey> chunks, EnergyGraph.Network network) {}
    public List<Found> of(Device indexer);            // los de menos tuberías antes; hasta indexer.max-chests
    public int left(Device indexer);                  // los que no entraron por el máximo
    /** Si eso puede llegar de esa red al indexador ahora. */
    public boolean arrives(Device indexer, EnergyGraph.Network from, ItemStack s);
}
```

- [ ] **Prueba** en `NetChestsTest`: cuenta el pegado a una tubería, a un conducto universal y a un interruptor abierto; no el de un interruptor cerrado, un cable, un
  conducto de fluidos o un enlace; cuenta el del frente de un extractor, un insertador y un nodo. Un doble tocado por las dos mitades sale una vez; con su
  otra mitad en un chunk sin cargar, no sale. Con llave o de botín, no.
- [ ] **Prueba:** al otro lado de un puente sale si apunta al indexador y no si apunta al revés; por un enlace, igual; `arrives` sigue el botón de objetos, la señal
  y las marcas; dos enlaces a la misma red con marcas distintas dejan llegar las dos cosas.
- [ ] **Prueba:** el camino de un cofre a tres chunks trae los tres en orden, y por un enlace, los de los dos mundos. Con 5 cofres y máximo 3, los tres más
  cercanos y `left` 2.
- [ ] **Prueba** en `PipesTest` y `CableDisplaysTest`: la tubería, el conducto universal y el interruptor sacan brazo hacia un cofre; los demás no. Ponerlo o romperlo lo
  redibuja; en el borde de un chunk, al cargar el del cofre. Mirarlo no carga ningún chunk.
- [ ] **Prueba** en `PipeRoutesTest`: el indexador no es destino de nada.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities: los cofres de una red`.

### 5. Sumar, ordenar y buscar

Archivos: `index/Stock.java`, `index/StockReader.java`, `index/GameNames.java` (nuevos), `recipe/RecipeRegistry.java`, `gui/RecipeViewerMenu.java`, `gui/TableMenu.java`,
`config.yml`; pruebas `StockTest`, `StockReaderTest`, `GameNamesTest`.

**Produce:**
```java
/** Lo que hay entre varios cofres, junto por objeto. */
public final class Stock {
    public enum Order { AMOUNT, NAME }
    public record Line(ItemStack item, long total, int chests, long far) {}
    public void put(BlockPos chest, List<ItemStack> contents, boolean far);   // sustituye lo anterior de ese cofre
    public void forget(BlockPos chest);
    public List<Line> lines(String query, Order order, Function<ItemStack, String> text);
    public List<BlockPos> holding(ItemStack what);     // cargados antes; entre ellos, el que menos tenga antes
}
/** Lee los cofres por tandas; {@code step} gasta como mucho ese tiempo. */
public final class StockReader { public boolean step(long nanos); public boolean done(); }
/** Los nombres del juego en español y portugués, bajados una vez de Mojang para la versión del servidor. */
public final class GameNames {
    public String text(ItemStack s, Locale who);       // el puesto en el yunque, el de su idioma y el inglés
    public CompletableFuture<Void> load(Path folder, String version, boolean download);
}
```

- [ ] **Prueba** en `StockTest`: 1 240 de hierro entre tres cofres y uno lejano: total, cofres y lejano; dos espadas con distinto encantamiento, dos líneas; por cantidad
  de más a menos y por nombre; `holding` en su orden; 100 000 de un cajón suman bien.
- [ ] **Prueba:** buscar «hierro», «HIÉRRO», «lingote hie» e «iron» encuentra el lingote; el nombre del yunque y el id, también; vacío, todo.
- [ ] **Prueba** en `StockReaderTest`: con un reloj falso, para al gastar su tiempo y sigue donde iba; un cofre que desaparece a mitad se salta.
- [ ] **Prueba** en `GameNamesTest` contra un `HttpServer` local: baja el índice y los dos archivos, comprueba su sha1 y guarda solo nombres de bloques y objetos; con el
  archivo ya guardado no pide nada; con un sha1 malo, sin red o con `download: false`, queda el inglés y se registra una sola línea.
- [ ] Verlas fallar, implementar y verlas pasar. Los idiomas `es_*` usan `es_es`; `pt_*`, `pt_br`. El visor de recetas y las mesas buscan con `GameNames.text`.
- [ ] Batería entera. Commit: `Utilities: búsqueda por el nombre en tu idioma`.

### 6. El indexador: menú y sacar de lo cargado

Archivos: `index/Withdraw.java`, `gui/IndexerMenu.java`, `gui/IndexerChestsMenu.java` (nuevos), `block/BlockFile.java`, `block/BlockLook.java`, `UtilitiesPlugin.java`, `lang/*.yml`,
`utilities-transport/…/blocks/indexer.yml`; pruebas `WithdrawTest`, `IndexerMenuTest`, `BlockFileTest`.

**Consume:** `NetChests`, `Stock`, `StockReader`, `ChestStore.remove`, `AccessMenu.canChange`, `ChatPromptManager`.

**Produce:**
```java
/** Pasa objetos de los cofres al inventario de quien los pide. Solo hilo principal. */
public final class Withdraw {
    public enum Why { OK, GONE, FULL, NO_PERMISSION, CUT, WAITING }
    public record Result(int moved, Why why) {}
    public Result take(Player p, Device indexer, List<BlockPos> chests, ItemStack what, int amount);
    public void second();                             // guarda a los que sacaron algo, tras enviar la cuenta de los cofres
}
```

- [ ] **Prueba** en `WithdrawTest`: una pila, uno y todo lo que quepa; con dos huecos libres sale lo que cabe y el resto sigue en su cofre; con lo dibujado ya
  sacado por otro, sale lo que quede; ya vacío, `GONE`. Dos seguidos sobre lo mismo no dan más de lo que había.
- [ ] **Prueba:** de un cofre que quien pide no podría romper no sale nada, aunque sea el dueño del indexador; de uno que dejó de estar unido, `CUT`; de uno cuyo enlace
  ya no deja pasar eso, `CUT`.
- [ ] **Prueba:** sacar cinco veces en un segundo guarda al jugador una vez, después de `flushMoves`; quien se fue no se guarda. Cada retirada va a `u_audit` con quién, qué,
  cuánto y de dónde.
- [ ] **Prueba** en `IndexerMenuTest`: clic, derecho y Mayús piden 1 pila, 1 y todo; páginas de 45; «leyendo» hasta terminar; orden y búsqueda; alguien de confianza
  no ve los cofres protegidos ni ninguna coordenada; perder el acceso con el menú abierto lo cierra al siguiente clic. Los demás clics no hacen nada.
- [ ] **Prueba** en `BlockFileTest`: `{type: indexer, tier: 4}` vale y no pide campos.
- [ ] Verlas fallar, implementar y verlas pasar. Con el menú abierto se vuelve a leer cada segundo, por tandas. La receta va en la tarea 9.
- [ ] Batería entera. Commit: `Utilities: indexador`.

### 7. Recordar los lejanos

Archivos: `index/FarRepository.java`, `index/FarChests.java` (nuevos), `storage/CoreMigrations.java` (v5), `chest/ChestListener.java`, `UtilitiesPlugin.java`,
`gui/IndexerMenu.java`; pruebas `FarRepositoryTest`, `FarChestsTest` (nuevas), `MigrationRunnerTest`, `IndexerMenuTest`.

**Produce:** `u_index_chest(world, x, y, z, contents, seen_at)` con clave por posición, y `u_index_link(indexer, world, x, y, z, path)` con clave por indexador y posición.
```java
public final class FarChests {
    public record Far(BlockPos chest, List<ChunkKey> path, long seenAt) {}
    public void seen(Device indexer, List<NetChests.Found> now);  // al abrir y cuando cambia su red, una vez por segundo como mucho
    public void onUnload(ChunkKey k);                 // foto de los recordados de ese chunk
    public void onBoxUnload(BlockPos anchor);
    public CompletableFuture<Map<Far, List<ItemStack>>> of(Device indexer);
    public void removed(Device indexer);              // roto o recogido
    public void forget(Device indexer, BlockPos chest);
}
```

- [ ] **Prueba** en `FarChestsTest`: descargar el chunk de un cofre unido guarda lo que tenía; si el indexador está lejos y alguien cambia el cofre, al descargarse se
  guarda lo nuevo; uno que no es de ningún indexador no se guarda.
- [ ] **Prueba:** `seen` quita los que estaban cargados y ya no están unidos, y deja los de chunks sin cargar. Romper el indexador borra los suyos, y la foto si no la
  usa otro. Puesto en otro sitio empieza de cero. Apagar el servidor guarda la foto de los cargados.
- [ ] **Prueba** en `FarRepositoryTest`: ida y vuelta de 54 objetos distintos y de uno con 100 000; en SQLite y en el dialecto de MySQL. Un objeto que ya no se puede leer
  se salta y los demás salen.
- [ ] **Prueba** en `MigrationRunnerTest`: la v5 sobre una base v4 con cofres y dispositivos no cambia ninguna fila.
- [ ] **Prueba** en `IndexerMenuTest`: lo lejano sale marcado y con su hora, solo al dueño.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities: el indexador recuerda los cofres lejanos`.

### 8. Sacar de los lejanos

Archivos: `index/FarFetch.java`, `index/ChunkLoads.java` (nuevos), `gui/IndexerMenu.java`, `UtilitiesPlugin.java`; prueba `FarFetchTest`.

**Produce:**
```java
/** Cargar y soltar chunks; aparte para probar sin servidor. */
public interface ChunkLoads { boolean exists(String world); CompletableFuture<Void> hold(ChunkKey k); void release(ChunkKey k); }
public final class FarFetch {
    public enum Why { OK, BUSY, TOO_FAR, NO_WORLD, LATE, CUT, NO_PERMISSION, GONE, FULL, LEFT }
    public record Result(int moved, Why why) {}
    public void fetch(Player p, Device indexer, ItemStack what, int amount, Consumer<Result> done);
    public void tick();                               // cada 5 ticks, solo con peticiones
    public void stop();                               // al apagar: suelta todo
}
```

- [ ] **Prueba:** se retienen los chunks del camino, se espera a que el cofre esté unido y comparado, sale lo pedido y se sueltan todos, una vez cada uno, solo cuando
  `settled` es verdad y el jugador está guardado.
- [ ] **Prueba** de cada motivo: 65 chunks, mundo que no existe, 10 segundos sin comparar, camino cortado (además se olvida), sin permiso, ya no hay, sin sitio,
  y el jugador se va o el indexador se rompe mientras. En todos se sueltan los chunks y el cofre queda como estaba.
- [ ] **Prueba:** la segunda petición del mismo jugador y la quinta del servidor dan `BUSY`. Dos peticiones por el mismo chunk no lo sueltan hasta acabar las dos.
- [ ] **Prueba:** si hacen falta dos cofres lejanos, van uno detrás de otro; lo que falte se dice. Lo sacado pone al día la foto.
- [ ] Verlas fallar, implementar y verlas pasar. El menú dice «trayendo» y el motivo si no sale; primero gasta los cargados.
- [ ] Batería entera. Commit: `Utilities: sacar de los cofres lejanos`.

### 9. Arte, receta y medidor

Archivos: `utilities-transport/art/indexador.py` (nuevo, aparte de `tuberias.py` y `enlaces.py`), `resourcepack/`, `blocks/indexer.yml`, `pipe/FlowMeter.java`, `lang/*.yml`,
`BALANCE.md`; pruebas `FlowMeterTest`, `MenuIdsTest`, las de archivos y recetas de Transport.

- [ ] Con la skill minecraft-models: indexador parado y en marcha, reconocible por las seis caras. Fondos dibujados `indexer` e `indexer_chests`. Mirar las vistas previas
  antes de seguir. El brazo hacia un cofre es el de siempre; se comprueba en el cliente.
- [ ] Receta T4 en `blocks/indexer.yml`: 1 carcasa avanzada, 1 circuito cuántico, 2 cristales energéticos y 4 cofres. Se apunta en `BALANCE.md`.
- [ ] **Prueba** en `FlowMeterTest`: en un indexador, cuántos cofres ve y cuántos lejanos, sin coordenadas; `/rpgu admin network inspect` los cuenta.
- [ ] Verla fallar, implementar y verla pasar. Batería entera. Commit: `Utilities: arte y receta del indexador`.

### 10. Banco

Carpeta `E:\Dev\scratchpad\utilities-qa-5d-20261226`, copia del de la 5C con contenedores, puertos y volúmenes propios, más Furniture y la Lib 1.1.19. Guiones
`qa5d.js`, `cortes5d.js` y `carga5d.js`; un plugin de prueba con un cajón de 100 000 por la puerta común. Copiar la base una sola vez tras guardar.

- [ ] **Almacén:** 40 contenedores (dobles, simples, barriles, shulkers y armarios): los totales cuadran con un recuento por RCON; buscar «hierro» y sacar.
- [ ] **Contenedores propios:** sacar de un armario abierto por otro bot; romper una shulker justo después de sacar; el cajón de 100 000; extractor e insertador con
  armario y shulker.
- [ ] **Lejos:** un cofre en el Nether por un enlace y otro a 20 chunks, sin nadie allí: salen, se sacan y los chunks se sueltan. Cortar la tubería lejana y pedir:
  no sale nada y desaparece.
- [ ] **Permisos:** dos bots sacando lo mismo a la vez; uno de confianza no ve lo protegido con GriefPrevention, ni lo lejano, ni coordenadas.
- [ ] **Veinte `docker kill`** sacando sin parar, diez de cargados y diez de lejanos, contando cofres, muebles y jugadores. Fuera del segundo que admite el diseño, exacto;
  cada diferencia se explica por la hora del corte.
- [ ] **Versiones:** arranca con la Lib 1.1.18 y con Furniture 1.1.14, sin errores y sin ver los muebles. Actualizar desde la 1.0.0 (Paper 26.3) y desde el mundo de la 5C:
  dispositivos, casillas y depósitos iguales.
- [ ] Repetir de la 5C `mina`, `puente`, `inalambrico` y `senales`, de la 5B `universal`, y cinco cortes con la fábrica.
- [ ] **Rendimiento:** los tiempos de las reglas, con 512 cofres dobles llenos, también recién arrancado. Contra el mismo mundo sin abrir el menú.
- [ ] Lo que falle se arregla con su prueba en rojo antes. Commit de los arreglos.

### 11. Revisión, cliente y cierre

- [ ] Documentos: `QA.md`, `FEATURES.md`, `CHANGELOG.md`, `ARCHITECTURE.md`, `SECURITY.md`, `BALANCE.md`, `DEVELOPMENT_STATUS.md`, `PROJECT_PLAN.md` y los de Furniture. La interfaz
  de la Lib, con un ejemplo para otros plugins.
- [ ] Revisión de toda la rama con el foco de arriba. Lo importante se arregla en una pasada, con su prueba.
- [ ] **Cliente 26.3**, si no lo usa otra sesión: el indexador de todos los lados y de noche, los brazos hacia cofres, dobles, shulkers y armarios, los dos menús y buscar
  «hierro» en español. Salir y dejar el juego en el menú principal.
- [ ] Baterías, `rebase` sobre `github/main`, comprobar el avance rápido y subir a main.
- [ ] Memoria y resumen a Sack con las decisiones y lo pendiente: poner Transport a la venta, su precio y el despliegue.
