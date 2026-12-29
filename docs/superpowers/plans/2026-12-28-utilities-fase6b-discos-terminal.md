# Utilities 6B · Discos y terminal — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** guardar cientos de objetos distintos en un bloque con discos, y usar la red entera, también para guardar, desde una terminal fija o en la mano.

**Arquitectura:** la unidad de discos es una pieza que guarda más (`StoreType`), así que tuberías, extractores, indexador y lejanos la usan sin saber que
son discos. El contenido de cada disco vive en dos tablas nuestras y viaja en la transacción de los dispositivos como un `Companion`. La terminal es un
`IndexerType` que además guarda; la inalámbrica abre ese mismo menú y solo cambia cómo se mira la distancia.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks` y `FakeWorld`, Mockito, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-28-utilities-fase6b-discos-terminal-design.md`, aprobado por Sack el 2026-12-28, y el de la fase,
`2026-12-28-utilities-fase6-almacenamiento-design.md`.

## Reglas

- Rama `utilities-fase5`, al día con `github/main`. Se une por avance rápido cuando pase el banco y el cliente. **No se publica ni se despliega.**
- Solo `utilities/`, `utilities-storage/`, `common/` si hace falta, `tools/vscode/` y `docs/`. `machines-vehicles/` y la versión 1.2.0 son de otra sesión.
- `…utilities.api` solo crece. SQL solo en su hilo, mundo solo en el principal, ninguna tarea por dispositivo. Una migración del núcleo, la v7, que solo añade.
- Textos en es, en y pt_BR. Todo menú con fondo dibujado: `skin.button` solo si el icono está en el fondo (fallo de la 6A). Texto, con la caja del juego.
- Medidas: 8 discos por unidad; 63 distintos por disco; 8 bytes por distinto y 1 por cada 8 unidades hacia arriba; bytes de `BALANCE.md`; objetos de hasta 32 KB (32 768 bytes);
  8 RE por tick y 2 por disco; 64 bloques de alcance; recuento del monitor cada 100 ticks; 30 días para lo perdido.
- Tiempos: 32 unidades llenas en una red de 512 contenedores, menos de 2 ms más por tick con el menú abierto y menos de 0,5 cerrado; 50 monitores, menos de 0,5.
- Pruebas: `./gradlew :common:test :utilities:test :utilities-machines:test :utilities-transport:test :utilities-storage:test :machines-vehicles:test --parallel --continue`.
  Punto de partida: 187, 1 731, 40, 14 y 13, sin fallos.

## Decisiones tomadas al planificar

1. **El disco lleva su número y una llave al azar, no una vuelta que sube.** Con un contador, un ítem que quedó de más tras una caída volvería a valer cuando
   el disco saliera otra vez. Por fuera es lo mismo: vale una copia. «Llave» es la «vuelta» del diseño.
2. **Un disco es un ítem de la unidad y nada más.** El ítem vive en el inventario del dispositivo, como en cualquier máquina; en las tablas solo está lo de dentro.
3. **Los discos y la inalámbrica se describen en `blocks/`** (`type: disk` y `type: wireless`) para tener nombre, nivel y receta como todo lo demás, pero no se colocan: se
   registran con `extraItem`, como la batería portátil.
4. **La señal del monitor ya tiene precedente:** el detector de la 4D-2 da redstone con una diana como portador. No hace falta la prueba previa del diseño.
5. **Guardar mira la red hacia fuera y sacar hacia dentro.** Con un puente de un sentido, una terminal puede sacar de un sitio donde no puede guardar.
6. **Quien está en la lista no ve lo lejano:** hoy solo lo ve el dueño del indexador, y así sigue.
7. **Un recuento a medias no cambia la señal del monitor:** si falta por leer o por preguntar algún contenedor, se queda la última.
8. **La unidad sin energía cuenta como vacía** para todos a la vez: `amount` es 0 y ni entra ni sale. No hay que tocar tuberías, extractor ni indexador.

## Foco de la revisión

- Un disco sale de la unidad mientras otro jugador, o una tubería, está guardando en él: nada en los dos lados ni en ninguno. (Tareas 1 y 2)
- El chunk de la unidad se descarga y se carga antes de que la base responda: se ve lo último, no lo de antes. (Tarea 1)
- Alguien baja los bytes de un disco lleno en la configuración, o apaga Storage: no se pierde nada, solo deja de entrar. (Tareas 1 y 2)
- A alguien se le quita de la lista, o la confianza, con la terminal abierta: su siguiente clic ya no hace nada. (Tarea 5)
- La inalámbrica con la terminal rota, movida, en otro mundo o con el transmisor quitado con el menú abierto. (Tarea 6)

## Tareas

### 1. El disco y su contenido

Archivos: `utilities/…/disk/Disk.java`, `disk/DiskStore.java`, `disk/DiskRepository.java`, `disk/DiskItems.java` (nuevos), `storage/CoreMigrations.java` (v7), `block/BlockFile.java`,
`UtilitiesPlugin.java`; pruebas `DiskTest`, `DiskStoreTest`, `DiskRepositoryTest`, `DiskItemsTest` (nuevas), `BlockFileTest`, `MigrationRunnerTest`.

**Produce:** `u_disk(id, type, lock_key, drive, holder, lost_at)` y `u_disk_item(disk, line, item, amount BIGINT)`, con clave (disk, line) y borrado en cascada.
```java
/** Lo de dentro de un disco: hasta 63 objetos distintos, por bytes. Solo hilo principal. */
public final class Disk {
    public static final int LINES = 63;
    public Disk(UUID id, String type, long bytes, String key, Stacks stacks, Function<ItemStack, ?> same);
    public UUID id();
    public String key();
    public UUID drive();                                       // null: fuera de una unidad
    public long used();                                        // 8 por línea + (cantidad + 7) / 8 de cada una
    public int lines();
    public ItemStack item(int line);
    public long amount(int line);
    public int find(ItemStack s);                              // -1 si no lo tiene; por hash, no recorriendo
    public long add(ItemStack s, long n, boolean simulate);
    public long remove(int line, long n);                      // a cero, la línea queda libre
}
/** Los discos cargados y su guardado, junto con los dispositivos. */
public final class DiskStore implements UtilitiesStorage.Companion {
    /** El número y la llave que lleva un ítem. */
    public record Ticket(UUID id, String key) {}
    public enum Entry { OK, COPY, INSIDE, UNKNOWN }             // COPY: la llave no es; INSIDE: ya está en una unidad
    public CompletableFuture<Entry> check(Ticket t);           // responde en el hilo principal
    public Disk create(String type, UUID drive);
    public void enter(Ticket t, UUID drive);                   // solo después de un OK, en el mismo tick
    public Optional<Ticket> leave(UUID disk, UUID holder);     // llave nueva; vacío si no tenía nada: se borra su número
    public CompletableFuture<Void> load(UUID drive);           // los de una unidad que se carga
    public void unload(UUID drive);
    public Optional<Disk> get(UUID disk);
    public void lost(UUID disk);                               // se vio destruir
}
/** El ítem: su tipo, su ticket y lo que enseña. */
public final class DiskItems {
    public Optional<String> type(ItemStack s);
    public Optional<DiskStore.Ticket> ticket(ItemStack s);
    public ItemStack with(ItemStack disk, DiskStore.Ticket t, Disk content);   // máximo 1 por pila, con bytes, tipos y los 5 con más cantidad
    public ItemStack blank(String type, int amount);
    /** Lo que no entra en un disco: discos con número, unidades con algo, cajas y sacos llenos, y más de 32 768 bytes. */
    public boolean fits(ItemStack s);
}
```
YAML: `type: disk`, `bytes` (de 64 a 1 099 511 627 776).

- [ ] **Prueba** en `DiskTest`: en un disco de 1 024 bytes caben 8 128 de un objeto y ni uno más; con 63 distintos no entra el 64 aunque sobren bytes y sí más de los que hay; 1 unidad gasta 9 bytes,
  8 también y 9 gastan 10; `simulate` no cambia nada; con otro nombre, encantamiento o desgaste, otra línea; al vaciar una línea se libera y `find` da -1.
- [ ] **Prueba:** con 1 000 bytes usados y el tipo bajado a 512 no entra nada y sale todo. Un objeto que no se puede leer se conserva, ocupa sus bytes y no se enseña.
- [ ] **Prueba** en `DiskItemsTest`: `fits` dice que no a un disco con número, una unidad ligada, una shulker y un saco con algo, y un libro de 40 KB; y sí a la shulker vacía, al disco sin número y a
  la batería portátil.
- [ ] **Prueba** en `DiskStoreTest`: dos ítems con el mismo ticket: el primero `OK`, el segundo `INSIDE` con el primero dentro y `COPY` cuando ya salió; tras salir y entrar tres veces, ninguna
  llave anterior vale; un disco vacío sale sin ticket y su fila desaparece.
- [ ] **Prueba:** cambiar 100 veces una línea manda una fila; las otras 62, ninguna; si el guardado falla se repite entero con lo último; `unload` con cambios sin guardar los guarda, y un `load` pedido antes de que
  acaben ve lo nuevo.
- [ ] **Prueba** en `DiskRepositoryTest`: ida y vuelta de 63 objetos con componentes en SQLite y en el dialecto de MySQL; disco y dispositivo en la misma transacción: si falla uno, ninguno. En
  `MigrationRunnerTest`, la v7 sobre una v6 con datos no cambia ninguna fila.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*Disk*'`. Implementar. Verlas pasar.
- [ ] Batería entera. Commit: `Utilities: el disco y su contenido`.

### 2. La unidad

Archivos: `disk/DriveType.java`, `disk/DriveClicks.java`, `disk/DiskGuard.java`, `gui/DriveMenu.java` (nuevos), `block/BlockFile.java`, `world/Front.java`, `device/DeviceListener.java`, `device/DeviceService.java`,
`UtilitiesPlugin.java`, `utilities-storage/…/blocks/disk_drive.yml` y `blocks/disk_*.yml`, `lang/`; pruebas `DriveTypeTest`, `DriveClicksTest`, `DiskGuardTest`, `DriveMenuTest` (nuevas), `DeviceListenerTest`, `DeviceServiceTest`,
`StorageYmlTest`.

**Consume:** `Disk`, `DiskStore`, `DiskItems`. **Produce:**
```java
/** Ocho discos (ranuras 0 a 7 de un inventario de 9) y la energía que piden. Límite STORAGE, con frente lateral. */
public final class DriveType implements StoreType {
    public static final int DISKS = 8;
    public boolean works(Device d);            // con energía y con sus discos leídos
    public Optional<Disk> disk(Device d, int slot);
}
/** Poner y quitar discos a mano. */
public final class DriveClicks {
    public enum Did { PUT, TOOK, NO_ROOM, COPY, INSIDE, UNKNOWN, INVENTORY_FULL, LOADING }
    public void put(Player p, Device drive, int inventorySlot, Consumer<Did> then);
    public Did take(Player p, Device drive, int slot);
}
/** Discos con número y unidades llenas en el suelo. */
public final class DiskGuard implements Listener { }
```
YAML: `type: drive`, `energy` (8) y `energy-per-disk` (2), por tick.

- [ ] **Prueba** en `DriveClicksTest`: un disco sin número entra y sigue sin número hasta guardar lo primero; con número, se pregunta a la base y, cuando responde, se comprueba otra vez que el jugador lo sigue
  llevando en esa casilla y que el hueco sigue libre: si no, no pasa nada y no se pierde. Dos jugadores con la misma copia a la vez: entra una. La copia se apunta en la auditoría.
- [ ] **Prueba:** quitar un disco con el inventario lleno no lo quita; al quitarlo cambia la llave, se guarda la unidad y después el jugador (`PlayerSaves`). Sin energía se puede poner y quitar.
- [ ] **Prueba** en `DriveTypeTest`: gasta 8 + 2 por disco y tick, por lo transcurrido; sin energía `amount` es 0, `insert` y `take` dan 0 y `works` es falso; hasta que la base responde, igual; al volver, todo
  como estaba.
- [ ] **Prueba** en `DeviceServiceTest`: romper la unidad guarda los discos en su ítem y al colocarla de nuevo están; borrarla como admin deja sus discos fuera, marcados como perdidos, para poder
  rescatarlos.
- [ ] **Prueba** en `DiskGuardTest`: el ítem que sale al suelo queda invulnerable y sin caducidad, también el que suelta un cofre roto y la unidad con discos; el disco sin número, no. Quitado por vacío, muerte o
  caducidad llama a `lost`; recogido, fundido con otro o descargado, no.
- [ ] **Prueba** en `DeviceListenerTest`: clic en la unidad con un disco en la mano lo pone en el primer hueco libre y no abre el menú; con otra cosa o la mano vacía, lo abre; sin acceso, nada.
- [ ] **Prueba** en `DriveMenuTest`: ocho huecos con bytes y tipos; un clic en un disco de tu inventario lo pone y en uno puesto lo quita; prioridad, acceso y Recoger como en el cajón; el estado dice «sin
  energía» o «leyendo».
- [ ] Verlas fallar, implementar y verlas pasar. Modelos y fondo, los genéricos hasta la tarea 9. Batería entera.
- [ ] **Cortes, ya aquí:** banco `E:\Dev\scratchpad\utilities-qa-6b-<fecha>`, copia del de la 6A con contenedores, puertos y volúmenes propios. Diez `docker kill` mientras un bot pone y quita discos
  y otro guarda: cada disco en un solo sitio útil, o en ninguno y recuperable. Si no, no se sigue.
- [ ] Commit: `Utilities Storage: unidad de discos`.

### 3. La unidad en la red

Archivos: `disk/DriveType.java`, `disk/DiskMerge.java` (nuevo), `gui/DriveMenu.java`, `gui/FilterMenu.java`, `store/StoreType.java`, `index/Session.java`, `chest/ChestStore.java`; pruebas `DiskMergeTest` (nueva),
`DriveTypeTest`, `PipeRoutesTest`, `NetChestsTest`, `SessionTest`, `FarChestsTest`, `EndWorkTest`.

**Produce:**
```java
// StoreType: slots = 8 × 63 en la unidad; el hueco i es la línea i % 63 del disco i / 63
default long version(Device d) { return -1; }                  // cambia con su contenido; -1: hay que releerla siempre
/** Pasa el contenido de un disco a los otros de su unidad. */
public final class DiskMerge { public static long pour(Device drive, int from, DriveType type); }   // cuánto pasó
```

- [ ] **Prueba** en `DriveTypeTest`: un objeto va al disco que ya lo tiene aunque sea el último; si se llena, al siguiente que lo tenga y luego al primero con sitio; lo que no pasa `fits` no entra; con filtro
  puesto solo entra lo marcado, y lo de antes sale igual.
- [ ] **Prueba** en `PipeRoutesTest`: de una máquina a una unidad sin insertador, y después que las máquinas en su prioridad de fábrica; entre un cajón que lo tiene y una unidad, el cajón.
- [ ] **Prueba** en `EndWorkTest`: un extractor vacía una unidad entera respetando su filtro y sus cantidades, sin devolvérselo.
- [ ] **Prueba** en `NetChestsTest` y `FarChestsTest`: 504 líneas salen en el indexador con sus totales, también lejanos y tras romperla se olvidan.
- [ ] **Prueba** en `SessionTest`: una unidad que no cambia se lee una vez; tras un cambio, otra; las de otro tipo, siempre.
- [ ] **Prueba** en `DiskMergeTest`: con sitio pasa todo y el disco queda sin número; sin sitio pasa lo que cabe y el resto se queda; el total no cambia nunca.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities Storage: los discos en la red`.

### 4. La terminal: guardar

Archivos: `index/Deposit.java` (nuevo), `pipe/IndexerType.java`, `pipe/NetChests.java`, `gui/IndexerMenu.java`, `block/BlockFile.java`, `UtilitiesPlugin.java`, `blocks/terminal_storage.yml`; pruebas `DepositTest`
(nueva), `IndexerMenuTest`, `NetChestsTest`.

**Consume:** `StoreType`, `ChestStore.insert`, `PlayerSaves`. **Produce:**
```java
// IndexerType: boolean stows()  — verdadero en type: terminal, que además cuenta en el límite STORAGE
// NetChests: boolean leaves(Device from, Found to, ItemStack s)  — si eso puede ir de la terminal a ese contenedor
/** Lo contrario de Withdraw: del inventario a los contenedores de la red. */
public final class Deposit {
    public enum Why { OK, FULL, NO_PERMISSION, NOTHING }
    public record Result(int moved, Why why, List<BlockPos> touched) {}
    public Result put(Player p, Device terminal, int inventorySlot, int amount);
    public Result all(Player p, Device terminal);              // casillas 9 a 35
}
```

- [ ] **Prueba** en `DepositTest`: con uno de cada en la misma prioridad el orden es cajón que lo tiene, disco que lo tiene, otro disco, cofre que lo tiene y cofre con sitio; una prioridad más alta va antes que
  todo; un cofre del juego cuenta como baja; el cajón vacío no se estrena; nunca a máquinas ni papeleras, aunque estén en la red.
- [ ] **Prueba:** cruzando un puente de un sentido hacia la terminal, saca pero no guarda; con una marca que no deja pasar ese objeto, tampoco; un contenedor lejano no recibe.
- [ ] **Prueba:** `all` deja la barra, la armadura y la otra mano, y lo que no cabe se queda en su casilla. Lo movido va a la auditoría sumado por jugador y objeto. Un cofre protegido para quien usa el menú no recibe.
- [ ] **Prueba** en `IndexerMenuTest`: clic en tu inventario guarda la pila y derecho uno; Mayús, doble clic, Q y números no hacen nada; el botón guarda todo y dice cuánto quedó; en el indexador nada de eso
  existe; avisa de cuántas unidades están sin energía.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities Storage: terminal`.

### 5. Personas

Archivos: `index/TerminalAccess.java`, `gui/PeopleMenu.java`, `gui/TextDialog.java` (nuevos; `SearchDialog` pasa a usarlo), `gui/AccessMenu.java`, `gui/IndexerMenu.java`, `index/Withdraw.java`, `index/Deposit.java`,
`index/Session.java`, `device/DeviceListener.java`, `UtilitiesPlugin.java`; pruebas `TerminalAccessTest`, `PeopleMenuTest` (nuevas), `WithdrawTest`, `DepositTest`, `SessionTest`, `SearchDialogTest`.

**Produce:**
```java
/** Quién puede qué en una terminal. En los datos del dispositivo: uuid y sus letras, hasta 45 personas. */
public final class TerminalAccess {
    public enum Right { SEE, PUT, TAKE }
    public static Map<UUID, Set<Right>> people(DeviceView d);
    public static void set(Device d, UUID who, Set<Right> rights);      // null: fuera de la lista
    /** El dueño, siempre. En la lista, lo suyo. Si no, los tres si puede usar el dispositivo, y ninguno si no. */
    public boolean may(Player p, Device terminal, Right r);
    /** Si puede tocar ese contenedor desde esa terminal. */
    public boolean reaches(Player p, Device terminal, BlockPos at);
}
```

- [ ] **Prueba** en `TerminalAccessTest`, una por casilla de esta tabla (`reaches`):

  | Quién | Pieza del dueño de la terminal | Pieza de otro dueño | Cofre del juego |
  |---|---|---|---|
  | En la lista, sin confianza | sí | lo de siempre | lo que diga la protección con esa persona |
  | Con confianza, no en la lista | lo de siempre | lo de siempre | lo que diga la protección |
  | Nadie de los dos, terminal pública | lo de siempre | lo de siempre | lo que diga la protección |

- [ ] **Prueba:** sin `rpgutilities.machine.use` no abre nadie, tampoco en la lista; una pieza en `PRIVATE` del dueño sí obedece a la lista; un indexador con datos de lista puestos a mano no les hace
  caso; solo el dueño o un admin cambian la lista.
- [ ] **Prueba** en `WithdrawTest` y `DepositTest`: solo con mirar, ni saca ni guarda; solo con guardar y sin mirar, no abre; quitar un permiso con el menú abierto vale para el siguiente clic; lo que hace cada
  uno queda en la auditoría con su nombre.
- [ ] **Prueba** en `SessionTest`: alguien de la lista ve los cajones y discos del dueño y no lo lejano.
- [ ] **Prueba** en `PeopleMenuTest`: añadir por nombre con la caja de texto a alguien que ya entró al servidor; un nombre desconocido lo dice; tres botones por persona y quitarla; el aviso de que con confianza se
  puede abrir el cajón a mano.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities Storage: personas en la terminal`.

### 6. La inalámbrica y el transmisor

Archivos: `index/WirelessReach.java`, `index/WirelessItem.java`, `store/RangeType.java` (nuevos), `gui/IndexerMenu.java`, `gui/IndexerChestsMenu.java`, `block/BlockFile.java`, `pipe/Pipes.java`, `UtilitiesPlugin.java`,
`blocks/terminal_wireless.yml`, `blocks/range_transmitter.yml`; pruebas `WirelessReachTest`, `WirelessItemTest` (nuevas), `IndexerMenuTest`, `PipesTest`.

**Produce:**
```java
public final class WirelessReach {
    public enum Why { OK, FAR, OTHER_WORLD, GONE, DENIED }
    public Why of(Player p, UUID terminal, BlockPos where);    // where: dónde estaba al ligarla
}
// IndexerMenu recibe Function<Player, String> gone: la clave del aviso, o null si vale; de cerca es DeviceMenu.invalid
```
YAML: `type: wireless`; `type: range` y `type: terminal` con `range` (64; de 8 a 512).

- [ ] **Prueba** en `WirelessReachTest`: a 64 bloques de la terminal o de un transmisor cargado de su red, sí; a 65, no; el transmisor de otra red o al otro lado de un puente que no deja pasar, no; dos seguidos suman; otro
  mundo, terminal sin cargar, rota y vuelta a poner en otro sitio, cada una con su aviso.
- [ ] **Prueba** en `WirelessItemTest`: clic en una terminal que puedes abrir la liga y no abre el menú; en una ajena, no; clic al aire abre; sin ligar, lo dice; mirando a un cofre no estorba abrirlo.
- [ ] **Prueba** en `IndexerMenuTest`: abierto a distancia, al salir del alcance se cierra en menos de un segundo y al hacer clic antes; el botón de acceso no sale; los contenedores siguen preguntando a las
  protecciones.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities Storage: terminal inalámbrica`.

### 7. El monitor

Archivos: `store/MonitorType.java`, `index/NetCounts.java`, `gui/MonitorMenu.java`, `store/Fronted.java` (nuevos), `store/DrawerFronts.java`, `store/BukkitFronts.java`, `store/DrawerType.java`, `index/Session.java`, `world/Front.java`,
`block/BlockFile.java`, `UtilitiesPlugin.java`, `blocks/storage_monitor.yml`; pruebas `MonitorTypeTest`, `NetCountsTest`, `MonitorMenuTest` (nuevas), `DrawerFrontsTest`, `SessionTest`.

**Produce:**
```java
/** Lo que enseña en su frente un objeto y una cantidad por panel. */
public interface Fronted { int panels(Device d); ItemStack shown(Device d, int panel); long number(Device d, int panel); }
/** Cuánto hay de algo en la red de cada monitor: una lectura por red y dueño cada 100 ticks. */
public final class NetCounts {
    public OptionalLong of(Device monitor, ItemStack what);    // vacío hasta el primer recuento completo
    public void tick(long nanos);
}
/** Portador TARGET, como el detector. */
public final class MonitorType implements DeviceType, Fronted {
    public enum Signal { OFF, ABOVE, BELOW }                   // ABOVE: cantidad o más; BELOW: menos
    public static Signal signal(DeviceView d);
    public static long at(DeviceView d);
}
// Session deja de pedir un Player: recibe si es el dueño y un Predicate<BlockPos> de permiso
```

- [ ] **Prueba** en `MonitorTypeTest`: con 100, `ABOVE` da señal con 100 y no con 99; `BELOW`, al revés; apagado o sin objeto, nunca; sin recuento completo se queda la última; al pausarlo o romperlo se
  apaga.
- [ ] **Prueba** en `NetCountsTest`: diez monitores del mismo dueño en una red hacen una lectura; de dos dueños, dos; lo descargado cuenta con lo último visto; un cofre por el que no se pudo preguntar
  deja el recuento a medias; sin monitores no se lee nada.
- [ ] **Prueba** en `DrawerFrontsTest`: el monitor enseña objeto y cifra abreviada y los cajones siguen igual.
- [ ] **Prueba** en `MonitorMenuTest`: elegir el objeto con un clic de lo que llevas, sin gastarlo; escribir la cantidad en la caja de texto, y lo que no es un número lo dice; cambiar la señal. Clic en
  el frente con un objeto lo elige.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities Storage: monitor`.

### 8. Rescate y limpieza

Archivos: `command/RpguAdminCommands.java`, `disk/DiskRepository.java`, `utilities/src/main/resources/config.yml`, `lang/`; pruebas `RpguAdminCommandsTest`, `DiskRepositoryTest`.

**Produce:** `/rpgu admin disk list <jugador>` y `/rpgu admin disk restore <número> [confirm]`; `disks.keep-lost-days: 30`.

- [ ] **Prueba:** `list` enseña los que ese jugador fue el último en tener, con su estado (puesto, fuera, perdido y cuántos días quedan) y sus cinco objetos con más cantidad; un clic escribe el
  `restore`. Desde la consola también, sin coordenadas.
- [ ] **Prueba:** `restore` pide `confirm`, cambia la llave y da el ítem; el anterior da `COPY`; con el disco puesto en una unidad se niega; con el inventario lleno no hace nada. Queda en la auditoría.
- [ ] **Prueba** en `DiskRepositoryTest`: se borran solo los marcados hace más de 30 días; uno fuera y sin marcar, nunca; si un disco marcado aparece y se usa, se le quita la marca. Un `config.yml` sin el campo usa 30.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities: rescatar discos`.

### 9. Arte, recetas y herramientas

Archivos: `utilities-storage/art/discos.py`, `resourcepack/`, `blocks/*.yml`, `lang/*.yml`; `pipe/FlowMeter.java`, `tools/vscode/`, `docs/utilities/BALANCE.md`; pruebas `StoragePackTest`, `StorageYmlTest`, `MenuIdsTest`,
`FlowMeterTest`.

- [ ] Con la skill minecraft-models: unidad apagada y encendida, con sus ocho discos a la vista (un modelo por hueco ocupado, por entidad, solo con alguien a menos de 24 bloques, como los frentes); ocho discos por color y marca;
  terminal, inalámbrica, transmisor y monitor. Fondos: unidad, terminal, personas y monitor. Mirar las vistas previas y comprobar que cada botón se ve sobre su fondo.
- [ ] Recetas en las mesas de su nivel, apuntadas en `BALANCE.md`: ninguna gasta un almacén ni un disco con número, y ninguna da más de lo que gasta (`GainCheck`). Cada disco cuesta menos por byte que el anterior.
- [ ] **Prueba:** un disco con número en una mesa de Utilities o en la del juego no vale de ingrediente.
- [ ] **Prueba** en `FlowMeterTest`: el medidor cuenta unidades, terminales, transmisores y monitores. `npm run schema` y `npm test` en `tools/vscode`.
- [ ] Batería entera. Commit: `Utilities Storage: arte, recetas y medidor de la 6B`.

### 10. Banco

Guiones `qa6b.js`, `cortes6b.js` y `carga6b.js` en la carpeta de la tarea 2.

- [ ] **Exactitud:** 500 objetos raros (encantados, con nombre, libros, mapas, cabezas) entran y salen con los mismos bytes; 100 000 unidades contadas.
- [ ] **Copias y suelo:** copiar en creativo un disco y una unidad llena; lava, TNT, cactus y seis minutos en el suelo; vacío y rescate; restaurar una copia de la base anterior y ver qué discos se rechazan.
- [ ] **Veinte `docker kill`:** diez metiendo y sacando discos, diez guardando y sacando por la terminal entre jugador, cofres del juego, cajones y discos.
- [ ] **Terminal:** dos jugadores a la vez; persona de la lista contra cajón del dueño, cajón ajeno y cofre en terreno de GriefPrevention; quitarla con el menú abierto; inalámbrica entrando y saliendo del alcance.
- [ ] **Energía y lejanos:** cortar la energía con el menú abierto; sacar de una unidad descargada; monitor con media red descargada.
- [ ] **Versiones:** desde la 1.1.1 a la venta y desde el mundo de la 6A, todo igual. Utilities sin Storage, sin errores.
- [ ] Repetir de la 6A `mano`, `cofre` y `red`, y de la 5D `almacen` y `lejos`.
- [ ] **Rendimiento:** los tiempos de las reglas contra el mismo mundo sin las piezas nuevas.
- [ ] Lo que falle se arregla con su prueba en rojo antes. Commit de los arreglos.

### 11. Revisión, cliente y cierre

- [ ] Documentos: `QA.md`, `FEATURES.md`, `CHANGELOG.md`, `ARCHITECTURE.md`, `SECURITY.md`, `BALANCE.md`, `DEVELOPMENT_STATUS.md` y `PROJECT_PLAN.md`.
- [ ] Revisión de toda la rama con el foco de arriba. Lo importante se arregla en una pasada, con su prueba.
- [ ] **Cliente 26.3**, si no lo usa otra sesión: la unidad por sus lados y con discos distintos, discos en la mano y en el suelo, monitor de día y de noche con una lámpara, y todos los menús. Salir y dejar el juego en el
  menú principal.
- [ ] Baterías, `rebase` sobre `github/main`, comprobar el avance rápido y subir a main.
- [ ] Memoria y resumen a Sack con las decisiones y lo pendiente. Sigue el diseño de la 6C.
