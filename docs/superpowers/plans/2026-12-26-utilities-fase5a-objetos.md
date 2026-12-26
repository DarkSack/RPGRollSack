# Utilities 5A · Tuberías de objetos — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** tuberías que unen máquinas y cofres del juego, con extractor, insertador, nodo, filtros, interruptor y medidor, sin que un
corte duplique ni pierda objetos.

**Arquitectura:** la red de tuberías usa el mismo grafo que los cables. `ItemPusher` pregunta a la red cuando una cara de salida toca una
tubería, así que todo lo que ya empuja funciona sin cambios. Cada cofre lleva una marca en sus propios datos y la base guarda lo que se movió
en la misma transacción que las máquinas; al cargar se resta lo uno de lo otro y se corrige.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks`, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-25-utilities-fase5-transporte-design.md`, aprobado por Sack el 2026-12-26.

## Reglas

- Rama `utilities-fase5` desde `github/main`. Main se queda como está a la venta hasta que la 5A pase el banco. No se publica ni se
  despliega.
- Solo `utilities/`, `utilities-transport/` (nuevo), `settings.gradle.kts`, `licensing.properties` y `docs/`.
- `…utilities.api` solo crece. Solo API pública de Paper. Lo que toque un bloque real va detrás de una interfaz.
- SQL solo en su hilo. Ninguna tarea por dispositivo: extremos en el planificador, lo demás en tareas de sistema.
- Textos en es, en y pt_BR. Cada menú, con fondo dibujado.
- Extractor e insertador T1, 16 objetos cada 10 ticks; nodo T2, 64. Límite propio: 300 por jugador y 64 por chunk.
- Pruebas: `./gradlew :utilities:test :utilities-machines:test :utilities-transport:test`. La partida se apunta al empezar.

## Decisiones tomadas al planificar

1. **Se apunta el neto, no cada movimiento.** La base guarda, por cofre y segundo, cuánto entró o salió de cada objeto. La marca del cofre
   dice hasta dónde está al día y qué lleva de más. Al cargar: lo que falta = lo de la base después de esa marca − lo que ya lleva. Sirve igual
   si el cofre va por detrás, por delante o a medias, y son muchas menos filas.
2. **La marca se escribe una vez por tick,** al acabar la pasada del planificador. Paper solo guarda chunks entre ticks, así que contenido y
   marca van siempre juntos.
3. **Un cofre roto no se borra de la base,** se apunta como quitado: si una caída lo devuelve, su cuenta sigue ahí.
4. **Lo que hay que devolver a un cofre y no cabe, cae al suelo junto a él.** Es del jugador. Lo que hay que quitar y ya no está se anota en
   la auditoría.
5. **La regla de los ingredientes que combinan vale para los que solo sirven en recetas de varios.** Los de una trituradora entran como hoy:
   cada ranura trabaja sola y no se atasca.
6. **Los generadores de combustible también reciben por tubería:** admiten ítems de sus vecinas hoy, y la red es una vecina.
7. **Una copia de un cofre hecha por WorldEdit lleva la marca del original.** La marca guarda su posición: si no coincide, es un cofre nuevo.
8. **`EnergyService` se parte en dos.** Lo que lleva piezas, dueños y accesos pasa a una clase común, `DeviceGrid`, sin cambiar lo que hace.
9. **Las tarjetas y el medidor son ítems de la base,** como las mejoras; su receta la trae Transport.
10. **Se guardan 20 minutos de historia por cofre,** configurable: cuatro veces el autoguardado de Paper. Con el autoguardado apagado en ese
    mundo, no se borra hasta ver el cofre guardado.

## Foco de la revisión

- Un cofre compartido por dos extractores de redes distintas en el mismo tick: una sola cuenta. (Tarea 1)
- Descargar y volver a cargar el chunk del cofre antes de que la base confirme: la comparación ve lo recién enviado. (Tarea 3)
- Una mitad de un cofre doble que se rompe o se une a otra con la fábrica en marcha. (Tarea 3)
- Una red en la que A saca hacia B y B hacia A: nada se crea y no hay vuelta infinita en un tick. (Tarea 6)
- Un destino que se llena a mitad de un reparto entre varios: lo que no entra sigue en el origen. (Tarea 6)

## Tareas

### 1. La cuenta de un cofre

Archivos: `chest/ChestMark.java`, `chest/ChestLedger.java` (nuevos); prueba `ChestLedgerTest`.

**Produce:**
```java
/** Lo que un cofre lleva apuntado en sus datos. {@code open}: neto de cada objeto aún sin confirmar, con signo. */
public record ChestMark(UUID id, BlockPos pos, long base, Map<String, Integer> open) {
    public String encode();
    public static ChestMark decode(String s);            // null si no se entiende
}
/** Una mitad de cofre con su cuenta en marcha. Clave de objeto: base64 de los bytes de una unidad. Sin Bukkit; solo hilo principal. */
public final class ChestLedger {
    public record Row(UUID chest, BlockPos pos, long seq, Map<String, Integer> net) {}
    public ChestLedger(ChestMark mark);
    public void moved(String item, int signed);          // + entra en el cofre, − sale
    public Optional<Row> take();                         // cierra la tanda abierta; vacío si no hay nada
    public List<Row> unconfirmed();                      // las enviadas sin respuesta, iguales, para reintentar
    public void confirmed(long seq);
    public ChestMark mark();                             // base = última confirmada; open = todo lo demás
    /** Qué sumar o quitar para que el cofre diga lo que dice la base. Sin ceros. */
    public static Map<String, Integer> correction(ChestMark saved, List<Row> rows);
}
```

- [ ] Pruebas que fallan. Con la base en −16 y −16 (tandas 1 y 2): marca `base 0, open {}` da −32; `base 1, open {}` da −16; `base 1,
  open {−16}` da vacío; `base 2, open {}` da vacío. Sin filas y `open {−16}` da +16. Con una tanda guardada a medias, `open {−5}` contra −16
  da −11.
- [ ] Entra y sale lo mismo en una tanda: `take()` vacío. Dos objetos distintos no se mezclan.
- [ ] `confirmed(1)` con la 2 en vuelo y otra abierta: `base` 1 y `open` la suma de las dos. Una tanda reintentada es idéntica, con su número.
- [ ] Prueba con azar y semilla fija, 10 000 historias: mover, cerrar, confirmar y «guardar el cofre» en cualquier orden, cortar en cualquier
  punto y corregir; el total entre cofre y máquina es el de la base siempre.
- [ ] `decode(encode(m))` es `m`; texto roto da null. Suite en verde. Commit.

### 2. La base guarda las tandas con las máquinas

Archivos: `storage/CoreMigrations.java`, `chest/ChestRepository.java` (nuevo), `device/DeviceRepository.java`, `device/DeviceService.java`,
`scheduler/Flusher.java`; pruebas `ChestRepositoryTest`, `DeviceServiceTest`, `CoreMigrationsTest`.

**Consume:** `ChestLedger.Row` (1).
**Produce:**
```java
// Migración v4: u_chest(id PK, world, x, y, z, gone_at BIGINT NULL) con índice por mundo y posición;
//               u_chest_move(chest, seq, item, amount, at, PK(chest, seq, item)). item va en d.blob() y la clave usa su SHA-256
public final class ChestRepository {
    public record History(UUID chest, BlockPos pos, boolean gone, boolean complete, List<ChestLedger.Row> rows) {}
    static void write(Connection c, List<ChestLedger.Row> rows) throws SQLException;     // REPLACE: repetir no cambia nada
    public CompletableFuture<List<History>> inChunk(ChunkKey k);                         // complete = aún está la tanda 1
    public CompletableFuture<Optional<History>> byId(UUID chest);
    public CompletableFuture<Void> gone(UUID chest, long now);
    public CompletableFuture<Void> forget(UUID chest, long uptoSeq);                     // ya vistas en el cofre guardado
    public CompletableFuture<Integer> purge(long before, Set<String> worldsWithoutAutosave);
}
// DeviceRepository
public CompletableFuture<Map<UUID, Exception>> saveBatch(List<DeviceRow> rows, List<ChestLedger.Row> chests);  // la de hoy, con List.of()
// DeviceService
public interface ChestMoves { List<ChestLedger.Row> take(); void saved(List<ChestLedger.Row> rows); void failed(List<ChestLedger.Row> rows); }
public void chests(ChestMoves c);
```

Regla: las tandas salen solo en los lotes que llevan `takeLinked()` o el volcado periódico entero, nunca en otro: así la fila de una máquina no
llega a la base sin la del cofre. Si falla el lote y se reintenta fila por fila, las tandas van en su propia transacción (la excepción que
ya documenta `SECURITY.md`).

- [ ] Pruebas que fallan: una máquina y un cofre en el mismo lote, con un fallo provocado en la segunda sentencia, no dejan nada; repetir una
  tanda no la duplica; `complete` es falso después de `forget`; `purge` respeta los mundos sin autoguardado.
- [ ] Del servicio: `saveNow`, `saveAbsorbed`, `onChunkUnload`, romper una máquina enlazada y el volcado llevan las tandas; `flushUnsaved` y el
  reintento al descargar un chunk vacío no las llevan solas. Un fallo llama a `failed` y el lote siguiente las repite iguales.
- [ ] Migrar una base v3 con datos la deja igual y con las tablas vacías. SQLite y el SQL de MySQL. Suite en verde. Commit.

### 3. Los cofres del mundo

Archivos: `chest/ChestStore.java`, `chest/ChestWorld.java`, `chest/BukkitChestWorld.java`, `chest/ChestListener.java` (nuevos),
`UtilitiesPlugin.java`, `storage.yml`; pruebas `ChestStoreTest`, `ChestListenerTest`.

**Consume:** 1 y 2.
**Produce:**
```java
/** Una mitad de cofre o un barril. Lo que toca el servidor de verdad, para probar lo demás sin él. */
public interface ChestWorld {
    enum Kind { NONE, CHEST, LOCKED, LOOT }              // LOCKED: con llave; LOOT: botín sin abrir
    Kind kind(BlockPos p);
    List<BlockPos> halves(BlockPos p);                   // una o dos, izquierda primero
    ItemStack[] read(BlockPos half);  void write(BlockPos half, int slot, ItemStack s);
    String mark(BlockPos half);       void mark(BlockPos half, String s);          // en los datos del propio cofre
    Set<BlockPos> marked(ChunkKey k); void marked(ChunkKey k, Set<BlockPos> all);  // en los del chunk
    void drop(BlockPos at, ItemStack s);
}
public final class ChestStore implements DeviceService.ChestMoves {
    public enum Ready { YES, NO_CHEST, LOCKED, WAITING }
    public Ready ready(BlockPos p);                      // WAITING: sin comparar, sin cargar o con más de 200 tandas sin confirmar
    public List<ItemStack> contents(BlockPos p);         // las dos mitades seguidas
    public int insert(BlockPos p, ItemStack s, boolean simulate);
    public int take(BlockPos p, int slot, int amount);
    public int count(BlockPos p, Predicate<ItemStack> what);
    public void onChunk(ChunkKey k);  public void onUnload(ChunkKey k);  public void onGone(BlockPos p);
    public void endTick();                               // escribe las marcas de lo que cambió
}
```

`BukkitChestWorld` lee con `getState(false)`, para no copiar el cofre entero y para que la marca quede en el bloque vivo. Valen `CHEST`,
`TRAPPED_CHEST`, `BARREL` y los ocho cofres de cobre; `ENDER_CHEST`, no.

- [ ] Pruebas que fallan de la comparación: por detrás, por delante, a medias e igual; sin marca y con historia completa se repite todo; sin
  marca y con historia incompleta es nuevo; con marca de otra posición es nuevo; quitado en la base y con su marca, se corrige igual.
- [ ] Devolver a un cofre lleno suelta lo que no cabe a su lado; quitar lo que ya no está lo anota (`chest.missing`) y no baja de cero.
- [ ] Cofre doble: cada mitad con su cuenta; mitades en chunks distintos, con uno sin cargar, da `WAITING`; al romper una, la otra sigue con la
  suya; al unirse dos, cada una conserva la suya.
- [ ] `onUnload` manda lo pendiente antes de olvidar el cofre, y una carga inmediata lee la base después de ese envío.
- [ ] Del listener: abrir uno sin comparar se cancela con aviso; romperlo, quemarlo o volarlo llama a `onGone`; una rotura cancelada, no.
- [ ] Limpieza de lo viejo cada diez minutos con `chest-history-minutes: 20`, mínimo 5, comentado en `storage.yml`. Suite en verde. Commit.

### 4. Banco de los cofres: seguir o parar

Archivos: `debug/` (el dispositivo `debug_chest`, solo con `test-devices`), banco nuevo `E:\Dev\scratchpad\utilities-qa-5a-20261226` copiado del
de la 4E, Paper 26.1.2-74, puertos libres comprobados antes.

`debug_chest` pasa 16 objetos por medio segundo del cofre que tiene al norte a una máquina de prueba al sur, y al revés, hasta que se para.

- [ ] Sin cortes: 10 000 objetos de ida y vuelta; el total, exacto.
- [ ] Veinte `docker kill`: cinco sin guardado, cinco justo después de `save-all`, cinco durante `save-all flush` y cinco con el chunk
  descargándose. Tras cada uno se cuenta cofre + máquina + suelo. **Tiene que dar el total exacto las veinte.**
- [ ] Lo mismo, cinco veces, con un cofre doble entre dos chunks y con un cofre usado por primera vez en ese arranque.
- [ ] Coste de `endTick` con 100 cofres cambiando a la vez: menos de 1 ms por tick de media.
- [ ] **Si algún corte no cuadra y no es un fallo del código, se para aquí** y se le cuenta a Sack con los números. Commit.

### 5. Piezas de tubería y su red

Archivos: `network/DeviceGrid.java` (nuevo, sale de `EnergyService`), `energy/EnergyService.java`, `energy/CableDisplays.java`,
`pipe/PipeType.java`, `pipe/EndType.java` (nuevos), `block/BlockFile.java`, `api/DeviceType.java`, `api/LimitGroup.java` (nuevo),
`device/PlacementRules.java`, `device/ChunkIndex.java`, `device/DeviceListener.java`, `device/DeviceService.java`, `world/Front.java`,
`config.yml`; pruebas `DeviceGridTest`, `BlockFileTest`, `PlacementRulesTest`, `CableDisplaysTest`, `FrontTest`.

**Produce:**
```java
/** Qué dispositivos forman redes, dónde está cada uno y con qué acceso entró. Hoy, la primera mitad de EnergyService. */
public final class DeviceGrid {
    public record Part(EnergyRole role, long transfer) {}                    // vacío = no entra en esta red
    public DeviceGrid(Function<Device, Optional<Part>> part);
    public void access(EnergyService.AccessModel m, LongSupplier trustVersion);
    public void onChange(Consumer<BlockPos> listener);
    public void extent(Device d, Set<BlockPos> pieces);
    public void activate(Device d);  public void deactivate(Device d);  public void refresh(Device d);
    public void recheck();                                                   // accesos y confianza que cambiaron
    public EnergyGraph graph();      public Device at(BlockPos p);
    public long version();                                                   // sube con cada cambio
}
// api
public enum LimitGroup { MACHINE, CABLE, TRANSPORT }
default LimitGroup limitGroup() { return plainDrop() ? LimitGroup.CABLE : LimitGroup.MACHINE; }     // en DeviceType
// BlockFile: type pipe; type extractor, inserter y transfer_node con `rate` (1 a 1024) — inserter no lo lleva
// EndType: BARRIER no, portador de siempre; con frente; inventario de una ranura para la tarjeta; tickInterval 10
// Front
public static int against(BlockFace clicked);                                // hacia el bloque contra el que se coloca
```

- [ ] `DeviceGrid` sale de `EnergyService` sin tocar una sola prueba vieja: `EnergyServiceTest` y `EnergyGraphTest` en verde tal cual.
- [ ] Pruebas que fallan: `pipe`, `extractor`, `inserter` y `transfer_node` cargan; `rate` fuera de rango u olvidado los omite con su motivo.
- [ ] Límites: un extractor número 65 en el chunk se rechaza con 16 máquinas puestas y 200 cables; −1 es sin límite; una tubería gasta los de
  los cables; un `config.yml` de la 1.0.0 recibe las dos claves nuevas.
- [ ] Contra un cofre, el frente mira al cofre desde las seis caras; si no, como hoy. Se puede girar.
- [ ] Brazos: la tubería sale hacia tuberías, extremos y todo dispositivo con inventario; no hacia un cable, una batería ni una carcasa suelta; un
  extremo no une por su frente. Los cables, igual que hoy.
- [ ] Suite en verde. Commit.

### 6. El reparto

Archivos: `pipe/PipeRoutes.java`, `pipe/Target.java` (nuevos), `machine/ItemPusher.java`, `machine/MachineType.java`,
`device/DeviceInventory.java`, `UtilitiesPlugin.java`; pruebas `PipeRoutesTest`, `ItemPusherTest`, `PipeFeedTest` (nueva).

**Consume:** `DeviceGrid` (5).
**Produce:**
```java
public final class PipeRoutes {
    public enum Priority { HIGH, NORMAL, LOW }
    /** Reparte la pila entre los destinos de las redes que toca {@code from} por esa cara; devuelve cuánto entró. */
    public int send(Device from, int face, ItemStack s);
    /** Para un extremo: por todas sus caras menos el frente. {@code balanced}: al que menos tiene; {@code chest}: de dónde sale, o null. */
    public int send(Device from, ItemStack s, boolean balanced, BlockPos chest);
}
/** Un destino. Una máquina, o el cofre de un insertador. */
interface Target { Device device(); Priority priority(); int insert(ItemStack s, boolean simulate); int has(ItemStack s); BlockPos chest(); }
// ItemPusher gana un parámetro, interface Route { int send(Device from, int face, ItemStack s); }: 0 si no hay red; va después de las vecinas
// MachineType
/** Qué ranuras valen para un objeto que llega por tubería; ninguna si no combina con lo que hay. */
public IntPredicate pipeSlots(DeviceView d, ItemStack item);
// DeviceInventory
public int insert(ItemStack s, boolean simulate, IntPredicate slots);        // el filtro de siempre y además ese
```

Orden: prioridad; dentro de ella, por turnos desde el siguiente al último servido (un contador por red), o el que menos tiene. Los destinos de una
red se guardan mientras no cambie `version()`; qué cara es de entrada se mira al enviar. Un destino vale si una cara suya en `IN` toca esa red,
`mutual` con el origen, usable, no `busy` ni `PENDING`, y no es el origen ni su mismo cofre.

- [ ] Pruebas que fallan del reparto: turnos entre tres destinos; alta antes que normal y normal antes que baja; equilibrado; un destino lleno pasa
  al siguiente y el resto se queda en el origen; dos redes que tocan la misma cara; un ciclo de tuberías; A hacia B y B hacia A en el mismo tick.
- [ ] Una máquina de varios bloques es un destino una sola vez, por cualquiera de sus piezas. Dueños sin confianza no se pasan nada, ni aunque los una
  la tubería de un tercero.
- [ ] Origen y destino quedan enlazados para el mismo guardado (`moved`), y el cofre, en su cuenta.
- [ ] `ItemPusher`: con una vecina pegada y una red, primero la vecina; sin red, exactamente como hoy. Minero, clasificador y recolector sacan por
  tubería. El clasificador respeta sus marcas por cara.
- [ ] `pipeSlots`: en la fundidora vacía entra hierro; con hierro dentro entra lo que alguna receta use con hierro y no lo demás; con receta elegida,
  solo lo suyo; el mismo ingrediente no ocupa dos ranuras. En la trituradora, como hoy. Nunca una mejora.
- [ ] Todas las recetas de varios ingredientes de Machines: con los ingredientes de todas las recetas de la máquina ofrecidos sin parar en orden al azar
  (semilla fija), la máquina termina al menos 50 operaciones.
- [ ] Suite en verde. Commit.

### 7. Extractor e insertador trabajando

Archivos: `pipe/EndWork.java`, `pipe/ChestPermit.java`, `machine/Filter.java` (nuevos), `pipe/EndType.java`, `world/ItemCollector.java`,
`UtilitiesPlugin.java`; pruebas `EndWorkTest`, `ChestPermitTest`, `FilterTest`.

**Consume:** `ChestStore` (3), `PipeRoutes` (6).
**Produce:**
```java
/** Las marcas de un recolector o de un extremo; las claves de datos son las de hoy. */
public final class Filter { public static boolean passes(DeviceView d, ItemStack s, int marks, RecipeItems items, Stacks stacks); }
/** La última respuesta de las protecciones, guardada en la pieza. */
public final class ChestPermit {
    public enum Answer { YES, NO, UNKNOWN }
    public Answer of(Device d);                                              // UNKNOWN hasta la primera respuesta
    public void ask(Device d);                                               // solo con el dueño conectado; al colocar, girar y cada 1 200 ticks
}
public enum Why { WORKING, EMPTY, FULL, FILTERED, NO_SIGNAL, NO_PERMISSION, NO_CHEST, LOCKED, WAITING }
```

- [ ] Pruebas que fallan del extractor: 16 por pasada como mucho aunque salgan de varias ranuras; salta lo que el filtro no deja; si un objeto no
  tiene destino prueba con el siguiente distinto; sin nada que mover, la espera pasa de 10 a 20 y a 40 ticks y vuelve a 10 al mover.
- [ ] `Redstone` en los tres modos. Cada `Why`, con un caso.
- [ ] El permiso se guarda: con el dueño fuera vale la última respuesta; girar la pieza hacia otro cofre la vuelve a `UNKNOWN`; `UNKNOWN` y `NO` no mueven.
- [ ] El recolector se comporta igual con `Filter`: sus pruebas, sin tocar.
- [ ] Mientras un jugador tiene el cofre abierto, lo que él coge y lo que coge el extractor suman lo que había.
- [ ] Suite en verde. Commit.

### 8. RPGRoll-Utilities-Transport y la primera cadena en el banco

Archivos: `utilities-transport/` (calcado de `utilities-machines/`: `TransportPlugin`, `plugin.yml`, `config.yml`, `recipes.yml`, `lang/` ×3, `blocks/`),
`settings.gradle.kts`, `licensing.properties` (línea nueva, sin tocar las demás), `utilities/build.gradle.kts` a 1.1.0; prueba `TransportYmlTest`.

`TransportPlugin.onEnable`: licencia, textos, y comprueba que la base sea 1.1.0 o posterior; si no, lo dice en el log y se apaga.

- [ ] Pruebas que fallan: cada bloque carga sin avisos; las claves de los tres idiomas coinciden; con la base en 1.0.0 se apaga; con 1.1.0 y 1.10.0, no.
- [ ] Modelos provisionales con el genérico; el arte llega en la tarea 11.
- [ ] Banco con bots: cofre → extractor → trituradora → horno → insertador → cofre; 10 000 objetos con reinicio limpio a mitad y con un `docker kill`
  a mitad, contando cada uno; generador de carbón alimentado de un cofre; horno industrial alimentado por una carcasa.
- [ ] Lo que falle se arregla con su prueba antes de seguir. Commit.

### 9. Nodo, filtro avanzado e interruptor

Archivos: `pipe/EndType.java`, `pipe/EndWork.java`, `pipe/SwitchType.java` (nuevo), `machine/Filter.java`, `machine/Samples.java`,
`materials.yml`, `utilities-transport/…/blocks/`; pruebas `EndWorkTest`, `SwitchTypeTest`, `FilterTest`.

**Produce:** `SwitchType` (`plainDrop`, `BARRIER`, tubería mientras está abierto; `tickInterval` 10 para mirar la señal). Marca avanzada: la de hoy con un
sufijo de tres indicadores (nombre, encantamientos, desgaste). Tarjeta: ítem `filter_advanced` en la ranura 0 del extremo.

- [ ] Pruebas que fallan del nodo: saca y recibe del mismo cofre sin devolverse nada a sí mismo; 64 por pasada.
- [ ] De la tarjeta: 27 marcas con ella y 9 sin ella, y las otras 18 vuelven al reponerla; una espada gastada pasa si el desgaste no cuenta y no pasa si
  cuenta; «deja N» y «no pases de N» exactos con el objeto repartido en varias ranuras y en las dos mitades. Romper la pieza la conserva.
- [ ] Del interruptor: cerrado parte la red en dos y la vuelve a unir al abrir; con señal y sin ella; con un clic; el estado sobrevive a recargar.
- [ ] Suite en verde. Commit.

### 10. Menús, medidor y avisos

Archivos: `gui/EndMenu.java`, `gui/NetMenu.java`, `pipe/FlowMeter.java`, `pipe/PipeStats.java`, `pipe/PipeFx.java` (nuevos), `gui/FilterMenu.java`,
`command/RpguAdminCommands.java`, `UtilitiesPlugin.java`, `lang/` ×3; pruebas `EndMenuTest`, `NetMenuTest`, `PipeStatsTest`, `FilterMenuTest`.

**Produce:** `PipeStats.record(Device end, int items)` y `lastMinute(Device end)`, seis cubos de diez segundos en memoria.

- [ ] Pruebas que fallan: el menú del extractor (marcas, solo/menos, turnos/equilibrado, redstone, girar, tarjeta, acceso, estado con su `Why`); el del
  insertador (igual, con prioridad y sin reparto); el del nodo (los dos). Un clic comprueba acceso y distancia como los demás.
- [ ] Sin tarjeta, la cantidad y las 18 marcas no se ven. La tarjeta se pone y se saca con las reglas de clic de siempre.
- [ ] Medidor: clic en una tubería abre la red con sus extremos, lo movido en el último minuto y el porqué de los parados, paginado; en un extremo, igual; sin
  permiso `rpgutilities.transport.use`, aviso. En una pieza con energía y sin tubería no estorba.
- [ ] `/rpgu admin network inspect` sobre una tubería enseña su red.
- [ ] Destello al mover: para jugadores a 16 bloques, 20 por tick como mucho en todo el servidor, apagable en `config.yml` y apagado desde `REDUCED_FX`.
- [ ] Suite en verde. Commit.

### 11. Arte, recetas y textos

Archivos: `utilities/art/fase5a/` (nuevo), `utilities/art/fase3/fondos.py`, `utilities-transport/src/main/resources/`, `recipes.yml`; pruebas `TransportPackTest`,
`TransportYmlTest`.

| Id | Receta |
|---|---|
| `pipe_item` | Mesa T1: `COPPER_INGOT` 2, `GLASS_PANE` 1 → 4 |
| `extractor` | Mesa T1: `pipe_item` 1, `HOPPER` 1, `gear` 1 |
| `inserter` | Mesa T1: `pipe_item` 1, `HOPPER` 1, `plate_metal` 1 |
| `transport_switch` | Mesa T1: `pipe_item` 1, `LEVER` 1, `REDSTONE` 1 |
| `flow_meter` | Mesa T1: `pipe_item` 1, `circuit_basic` 1, `REDSTONE` 2 |
| `transfer_node` | Mesa T2: `extractor` 1, `inserter` 1, `circuit_advanced` 1 |
| `filter_advanced` | Mesa T2: `circuit_advanced` 1, `PAPER` 4, `HOPPER` 1 |

- [ ] Pruebas que fallan: todo se fabrica desde cero solo con la base; todo tiene modelo, textura, nombre y descripción en los tres idiomas; los cuatro
  menús tienen fondo.
- [ ] Arte con la skill minecraft-models: tubería con seis brazos, interruptor abierto y cerrado, extractor, insertador y nodo parados y en marcha,
  medidor y tarjeta. Se miran por todos los lados. Cuatro fondos: `end_extractor`, `end_inserter`, `end_node` y `pipe_network`. Vistas previas a Sack; no
  frenan lo demás.
- [ ] Suite en verde. Commit.

### 12. Banco completo, revisión, cliente y cierre

- [ ] Con bots: veinte `docker kill` con la fábrica entera, contando cada objeto; cofre ajeno, terreno de GriefPrevention con y sin permiso, y con el dueño
  desconectado; cofre con llave y de botín; un bot con el cofre abierto sacando a la vez; pistones, explosión y WorldEdit sobre tubería y cofre; doble cofre
  entre chunks.
- [ ] Actualizar un mundo de la 1.0.0: nada colocado cambia y las tuberías funcionan en él.
- [ ] Rendimiento, 60 s por tramo: 1 000 tuberías y 100 extremos trabajando, y los mismos quietos. No sube más de 2 ms trabajando ni 0,3 ms quieto. Poner y
  quitar una tubería en mitad de esa red, 5 ms como mucho.
- [ ] Una revisión de toda la rama con ojos nuevos y una sola tanda de arreglos, cada uno con su prueba.
- [ ] Cliente 26.3, con permiso de Sack y si su Minecraft está libre: colocar contra un cofre, los modelos por todos los lados y de noche, y los menús.
- [ ] `QA.md`, `BALANCE.md`, `FEATURES.md` (sin `sorter`), `SECURITY.md`, `ARCHITECTURE.md`, `COMPATIBILITY.md`, `CHANGELOG.md`, `PROJECT_PLAN.md` y
  `DEVELOPMENT_STATUS.md`. Unir a main, si es avance rápido, y push.
