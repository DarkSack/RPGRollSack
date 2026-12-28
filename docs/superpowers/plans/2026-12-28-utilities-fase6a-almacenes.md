# Utilities 6A · Almacenes — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** cajones, barril, controlador, cofres mejorados, tanque de experiencia y papeleras, usables a mano y desde la red de tuberías y el
indexador.

**Arquitectura:** cada pieza es un dispositivo de Utilities, con su contenido en nuestra base. Las cantidades que pasan de una pila van en una tabla
nueva, con la misma idea que los depósitos de fluido. Hacia fuera, todas se ofrecen por la puerta común de la Lib (`ItemContainers`), la que ya usan
Furniture, el indexador y los extractores.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks` y `FakeWorld`, Mockito, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-28-utilities-fase6-almacenamiento-design.md`, aprobado por Sack el 2026-12-28. Este plan es solo la 6A.

## Reglas

- Rama `utilities-fase5`, al día con `github/main`. Se une a main por avance rápido cuando pase el banco y el cliente. **No se publica ni se despliega.**
- Solo `common/`, `utilities/`, `utilities-storage/` (nuevo), `utilities-transport/` si hace falta, `tools/vscode/`, `settings.gradle.kts` y `docs/`.
  `machines-vehicles/` y la versión 1.2.0 son de otra sesión: no se tocan.
- `…utilities.api` y la Lib solo crecen. Utilities sigue arrancando con la Lib 1.1.16; Storage pide la 1.1.20, Transport activo y la base con esto.
- SQL solo en su hilo, mundo solo en el principal, ninguna tarea por dispositivo. Una migración del núcleo, la v6, que solo añade una tabla.
- Textos en es, en y pt_BR. Todo menú con fondo dibujado. Buscar, con `SearchDialog`.
- Medidas: cajón 2 048; de cuatro, 1 024 cada uno; compactador, 1 024 de la forma mayor; barril 65 536; cofres 90, 135, 180 y 270 huecos; controlador a 16
  bloques y 128 piezas.
- Tiempos: 500 cajones a la vista y 100 cambiando, menos de 2 ms más por tick; quietos, menos de 1. Indexador con 512 contenedores, la mitad cajones:
  ningún tick +5 ms.
- Pruebas: `./gradlew :common:test :utilities:test :utilities-machines:test :utilities-transport:test :utilities-storage:test --parallel --continue`.
  Antes de empezar se apunta cuántas hay.

## Decisiones tomadas al planificar

1. **El barril es un cajón con más capacidad, y el tanque de experiencia, un `tank` fijado a un fluido.** Los tipos nuevos de `BlockFile` son cuatro:
   `drawer`, `drawer_controller`, `chest` y `trash`.
2. **El bloque portador de cajones y barriles es una barrera**, como en las máquinas de varios bloques: el cliente no intenta picarla y cada golpe llega
   entero. Con la rejilla de cobre, un pico la rompería a la vista antes de que el servidor dijera que no.
3. **Las piezas se publican en `ItemContainers` sin marca propia** (`data()` null): su contenido ya va en nuestra transacción. Al cambiar se
   apuntan en `DeviceService.moved`, y así viajan con el cofre o la máquina del otro lado.
4. **Tirar lo que sobra es un destino aparte, el último de la red.** El cajón solo dice que le cabe lo que le cabe; si no, se comería lo que otro
   cajón o un cofre podían guardar. A mano nunca tira nada.
5. **Un cajón es de un solo controlador**, el más cercano, y dentro de él no cuenta por separado aunque también lo toque una tubería.
6. **El compactador enseña sus tres formas en el indexador**, y las tres salen de lo mismo. La 6C tendrá que contarlo una vez: queda anotado en
   `ARCHITECTURE.md`.
7. **Arrastrar en un menú lo cancela hoy la Lib.** La 1.1.20 deja que un menú lo resuelva; con una Lib anterior todo funciona menos arrastrar.
8. **Las piezas de almacén llevan su propio límite**, `STORAGE`, 500 por jugador y 128 por chunk: una pared de cajones no puede comerse el de las
   máquinas.
9. **Lo que un jugador mete o saca se guarda con él una vez por segundo**, como ya hace el indexador: se saca de `Withdraw` a una clase para los dos.

## Foco de la revisión

- El contenido cambia entre ver y hacer clic, por una tubería u otro jugador: se mueve lo que hay de verdad, nunca de más. (Tareas 2 y 6)
- Un cajón que toca una tubería y además está en un controlador: se cuenta y se llena una vez. (Tarea 5)
- Alguien baja la capacidad o quita una receta en la configuración con el cajón lleno: no se pierde nada, y solo deja de entrar. (Tareas 1 y 4)
- Se sustituye un cofre con otro jugador dentro, o falla la base a mitad: ni dos cofres ni ninguno. (Tarea 6)
- Un objeto casi igual (con nombre, encantado, gastado) contra un cajón del normal: ni entra ni se convierte. (Tareas 1, 2 y 4)

## Tareas

### 1. Cantidades que pasan de una pila

Archivos: `utilities/…/device/Bins.java` (nuevo), `device/Device.java`, `device/DeviceRow.java`, `device/DeviceRepository.java`, `device/DeviceService.java`,
`api/DeviceType.java`, `api/DeviceView.java`, `storage/CoreMigrations.java` (v6), `command/RpguAdminCommands.java`; pruebas `BinsTest` (nueva), `DeviceRowTest`,
`DeviceRepositoryTest`, `DeviceServiceTest`, `MigrationRunnerTest`.

**Produce:** `u_device_bin(device_id, bin, item, amount BIGINT)`, con clave por las dos primeras y borrado en cascada, como `u_device_fluid`.
```java
/** Los compartimentos de un dispositivo: un objeto y cuánto, sin tope de pila. Solo hilo principal. */
public final class Bins {
    public Bins(List<Long> capacities, Stacks stacks);
    public int size();
    public ItemStack item(int bin);                   // una unidad; vacío si no es de nada
    public long amount(int bin);
    public long capacity(int bin);
    public long add(int bin, ItemStack what, long n, boolean simulate);   // cuánto entró; un compartimento sin objeto se queda con este
    public long remove(int bin, long n, boolean keep);                    // cuánto salió; keep: sigue siendo de eso a cero
    public void release(int bin);                                         // deja de ser de nada si está a cero
    public boolean changed();
    public Map<Integer, DeviceRow.BinAmount> snapshot();
    public void load(Map<Integer, DeviceRow.BinAmount> all);
}
// DeviceRow: record BinAmount(byte[] item, long amount), y el campo Map<Integer, BinAmount> bins; null = no se toca su guardado
// DeviceType: default List<Long> bins() { return List.of(); }
```

- [ ] **Prueba** en `BinsTest`: entran 2 048 y del 2 049 en adelante 0; `simulate` no cambia nada; con otro nombre, encantamiento o desgaste, 0; sacar más de lo que hay da
  lo que hay; a cero con `keep` sigue rechazando otros objetos, y sin él queda libre; `Long.MAX_VALUE` no desborda.
- [ ] **Prueba:** con 2 048 dentro y capacidad bajada a 1 000 no entra nada, sale todo y `snapshot` conserva lo que haya. Un compartimento que el tipo ya no
  tiene se conserva y vuelve si vuelve.
- [ ] **Prueba** en `DeviceRepositoryTest`: ida y vuelta de 65 536 de un objeto con componentes, y de uno a cero bloqueado, en SQLite y en el dialecto de MySQL; una fila con
  `bins` null no toca lo guardado; borrar el dispositivo borra los suyos; en forma de ítem y colocado de nuevo, iguales.
- [ ] **Prueba** en `DeviceServiceTest`: dos dispositivos con `moved` van en la misma transacción con sus cantidades; si falla, los dos vuelven a quedar pendientes; al descargar el
  chunk no se pierde un cambio sin volcar; en los tres sitios que rehacen una fila, `bins` pasa igual que `fluids`.
- [ ] **Prueba** en `MigrationRunnerTest`: la v6 sobre una base v5 con datos no cambia ninguna fila.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*BinsTest'` y las demás. Implementar. Verlas pasar.
- [ ] `/rpgu machine recover` entrega también las cantidades, en pilas y solo lo que cabe; el resto se queda. Con su prueba.
- [ ] Batería entera. Commit: `Utilities: cantidades grandes en un dispositivo`.

### 2. Cajón y barril en la mano

Archivos: `utilities/…/store/DrawerType.java`, `store/DrawerClicks.java`, `store/DrawerFronts.java`, `store/PlayerSaves.java`, `gui/DrawerMenu.java` (nuevos), `block/BlockFile.java`,
`UtilitiesPlugin.java`, `device/DeviceListener.java`, `api/LimitGroup.java`, `config.yml`, `world/Front.java`, `index/Withdraw.java`; módulo `utilities-storage/` (nuevo, copia de la forma de `utilities-transport/`)
con `StoragePlugin.java`, `plugin.yml`, `blocks/drawer_single.yml`, `blocks/barrel_mass.yml` y `lang/`; `settings.gradle.kts`; pruebas `DrawerClicksTest`,
`DrawerFrontsTest`, `DrawerMenuTest`, `PlayerSavesTest` (nuevas), `BlockFileTest`, `DeviceListenerTest`, `WithdrawTest`.

**Consume:** `Bins`. **Produce:**
```java
/** drawer: bins 1 o 4, capacity de cada uno. Portador BARRIER, con frente, sin energía, límite STORAGE. */
public final class DrawerType implements DeviceType {
    public static boolean locked(DeviceView d);
    public static boolean voids(DeviceView d);
    /** Lo que entra en el compartimento que ya es de eso o, solo a mano, en uno libre. */
    public long insert(Device d, ItemStack s, boolean byHand, boolean simulate);
    public long take(Device d, int bin, long n);
}
/** Los clics en el frente. */
public final class DrawerClicks {
    public enum Did { NOTHING, PUT, PUT_ALL, TOOK, MENU, OTHER_ITEM, FULL, NO_STACK }
    public Did right(Player p, Device d, int bin);
    public Did left(Player p, Device d, int bin);
    public static int bin(DrawerType t, int face, Vector hit);     // qué compartimento toca ese punto del frente
}
/** El objeto y la cifra del frente. No se guardan en el mundo. */
public final class DrawerFronts { public void show(Device d); public void hide(Device d); public void changed(Device d); public void tick(); }
/** Una vez por segundo: manda a la base lo movido y guarda a quien metió o sacó algo. */
public final class PlayerSaves { public void touch(Player p); public void second(); public boolean saved(Player p); }
```
YAML: `type: drawer`, `bins`, `capacity` (1 a 1 000 000).

- [ ] **Prueba** en `DrawerClicksTest`: derecho guarda la mano; dos derechos en 10 ticks guardan todo lo igual del inventario, con la mano ya vacía en el segundo; izquierdo
  saca una pila del tamaño de ese objeto (16 perlas) y agachado, uno; con el inventario casi lleno sale lo que cabe; con otro objeto, `OTHER_ITEM` y nada
  se mueve; lo que no se apila y las shulkers, `NO_STACK`; agachado con la mano vacía, `MENU`.
- [ ] **Prueba:** vaciado sin bloquear, acepta otro objeto; bloqueado, no. Lleno y con «tirar lo que sobre», a mano no tira nada.
- [ ] **Prueba** en `DeviceListenerTest`: golpear el frente en supervivencia y en creativo cancela y no rompe; otro lado rompe, con permiso y protección; agachado con un bloque en la
  mano coloca contra él; sin acceso, ni mete ni saca. Al colocarlo, el frente mira al jugador, siempre a un lado.
- [ ] **Prueba** en `DrawerFrontsTest`: aparece al colocar y al cargar, desaparece al romper, descargar y apagar; mil cambios en un segundo son como mucho dos dibujos; la cifra abrevia
  desde 10 000 (`65,5 k`).
- [ ] **Prueba** en `DrawerMenuTest`: bloquear, tirar, prioridad, acceso y Recoger, que hace lo mismo que romperlo y pide el mismo permiso. Perder el acceso con el menú
  abierto lo cierra al siguiente clic.
- [ ] **Prueba** en `PlayerSavesTest`: cinco cambios en un segundo guardan una vez y después de `flushMoves`; `WithdrawTest` sigue pasando sin cambiar lo que comprueba. Lo metido y sacado a mano va
  a `u_audit` sumado por jugador, pieza y objeto en ese segundo.
- [ ] **Prueba** en `PlacementRulesTest`: el cajón 129 del chunk no se coloca y las máquinas de ese chunk sí; un `config.yml` sin esos campos usa 500 y 128.
- [ ] **Prueba** en `BlockFileTest`: `{type: drawer, tier: 1, bins: 1, capacity: 2048}` vale; `bins: 3` y `capacity: 0`, no.
- [ ] Verlas fallar, implementar y verlas pasar. Modelos y fondo, los genéricos hasta la tarea 8. Storage se apaga con un mensaje claro sin Transport, con la Lib
  anterior a la 1.1.20 o con una base sin esto, con su prueba.
- [ ] Batería entera. Commit: `Utilities Storage: cajón y barril`.

### 3. En la red

Archivos: `store/Stores.java`, `store/StoreContainers.java` (nuevos), `pipe/Pipes.java`, `pipe/PipeRoutes.java`, `pipe/EndWork.java`, `pipe/NetChests.java`, `machine/ItemPusher.java`,
`UtilitiesPlugin.java`; pruebas `StoreContainersTest` (nueva), `PipesTest`, `PipeRoutesTest`, `EndWorkTest`, `NetChestsTest`, `FarChestsTest`, `ItemPusherTest`, `WithdrawTest`.

**Produce:**
```java
/** Lo que guarda una pieza de almacén, sea cual sea; vacío si no lo es. */
public final class Stores {
    public interface Store {
        int slots(); ItemStack item(int slot); long amount(int slot);
        boolean holds(ItemStack s);                    // ya es de eso, aunque esté a cero
        int insert(ItemStack s, boolean simulate);     // por tubería: nunca estrena uno libre de un cajón
        int take(int slot, int amount);
        int discard(ItemStack s);                      // lo que se tira; 0 si no tira
    }
    public Optional<Store> of(Device d);
}
/** Las piezas de almacén por la puerta común de la Lib; solo se carga con la 1.1.19. */
final class StoreContainers implements ItemContainers { }
// PipeRoutes.Priority gana LAST: solo para lo que tira; EndWork.cyclePriority sigue con las tres de siempre
```

- [ ] **Prueba** en `PipeRoutesTest`: de una máquina a un cajón que ya es de eso, sin insertador; a uno vacío, nada; en baja de fábrica, primero la máquina que lo pide; entre dos de
  igual prioridad, el que ya lo tiene, y si se llena, el siguiente; uno que tira lo que sobra no tira nada mientras quede otro sitio, y después sí.
- [ ] **Prueba** en `EndWorkTest`: un extractor vacía un cajón de 2 048 y no se lo devuelve por la red; un insertador contra un cajón mete lo suyo; con marca de cantidad
  «deja siempre 64», quedan 64.
- [ ] **Prueba** en `ItemPusherTest`: una máquina pegada a un cajón le pasa lo que ya guarda.
- [ ] **Prueba** en `NetChestsTest` y `FarChestsTest`: un cajón unido a una tubería sale una vez con su cantidad entera; al descargarse queda recordado, y al romperlo se olvida. La foto se
  toma antes de que el dispositivo salga del índice.
- [ ] **Prueba** en `WithdrawTest`: quien no tiene acceso al cajón no lo ve ni saca de él, aunque pueda romper en ese terreno.
- [ ] **Prueba** en `StoreContainersTest`: cada cambio deja el dispositivo en `moved`; uno en rotura o pendiente no responde.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera.
- [ ] **Cortes, ya aquí:** banco `E:\Dev\scratchpad\utilities-qa-6a-20261228`, copia del de la 5D con contenedores, puertos y volúmenes propios. Diez `docker kill` con cofre del juego → cajón → máquina →
  cajón sin parar, contando todo. Si las cuentas no salen, no se sigue hasta entenderlo.
- [ ] Commit: `Utilities: los cajones en la red de tuberías y en el indexador`.

### 4. Cajón de cuatro y compactador

Archivos: `store/Compacting.java` (nuevo), `store/DrawerType.java`, `store/DrawerFronts.java`, `block/BlockFile.java`, `blocks/drawer_multi.yml`, `blocks/drawer_compacting.yml`; pruebas
`CompactingTest` (nueva), `DrawerClicksTest`, `StoreContainersTest`, `BlockFileTest`.

**Produce:**
```java
/** Las formas de un material que van y vuelven sin pérdida, de menor a mayor y con cuántas unidades vale cada una. */
public final class Compacting {
    public record Form(ItemStack item, int units) {}
    public Compacting(Supplier<List<Pair>> pairs, Stacks stacks);  // las del juego y las de Utilities; se rehace con /rpgu reload
    public record Pair(ItemStack small, ItemStack big, int ratio) {}
    public List<Form> of(ItemStack s);                 // como mucho 3; si es una sola, vacía: no sirve para compactar
}
```
En el cajón compactador se guarda una sola cantidad, en unidades de la forma menor. YAML: `compacting: true`, con `capacity` de la forma mayor.

- [ ] **Prueba** en `CompactingTest`: pepita, lingote y bloque de hierro son 1, 9 y 81; cuarzo (cuatro a uno, sin vuelta) no vale; una cadena de más de tres se queda con las tres
  que incluyen lo que se metió; una receta que devuelve menos de lo que pide no vale; un lingote con nombre no vale.
- [ ] **Prueba:** entran 10 pepitas y salen un lingote y una pepita; pedir dos bloques con 100 unidades da uno; las tres formas cuentan bien tras cada movimiento; lleno a 1 024 bloques,
  no entra una pepita. Sin receta al recargar, lo guardado sigue ahí y sale en su forma menor.
- [ ] **Prueba** en `DrawerClicksTest`: en el de cuatro, cada cuarto del frente es el suyo desde los cuatro lados; en el compactador, arriba la mayor y abajo las otras dos. Un objeto que ya
  tiene compartimento no ocupa otro.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities Storage: cajón de cuatro y compactador`.

### 5. Controlador

Archivos: `store/ControllerType.java`, `store/DrawerWall.java` (nuevos), `store/Stores.java`, `pipe/NetChests.java`, `block/BlockFile.java`, `blocks/drawer_controller.yml`; pruebas `DrawerWallTest`
(nueva), `NetChestsTest`, `PipeRoutesTest`, `StoreContainersTest`.

**Produce:**
```java
/** Los cajones y barriles de cada controlador; se rehace al poner, quitar o cargar uno, nunca en cada tick. */
public final class DrawerWall {
    public List<Device> of(Device controller);         // los más cercanos antes; 16 bloques y 128 piezas como mucho
    public Optional<Device> controller(Device drawer);
    public void changed(BlockPos p);
}
```

- [ ] **Prueba** en `DrawerWallTest`: pegados en cadena, sí; en diagonal, no; el 129 y el de a 17 bloques, fuera; de otro dueño sin confianza, fuera y corta el paso; quitar el del medio parte
  la pared; con dos controladores, cada cajón es del más cercano y a igual distancia siempre del mismo.
- [ ] **Prueba:** un clic con objetos guarda todo lo que lleves que ya tenga cajón, menos la barra, y dice cuánto; lo demás no se mueve.
- [ ] **Prueba** en `NetChestsTest`: la red ve la pared con una tubería en el controlador; una pieza suya que toca otra tubería no cuenta dos veces; un cajón en un chunk sin cargar
  no cuenta y vuelve al cargarse.
- [ ] **Prueba** en `PipeRoutesTest`: lo que llega al controlador va al cajón que lo tiene, por su prioridad.
- [ ] Verlas fallar, implementar y verlas pasar. Su menú enseña cuántas piezas une y abre el buscador sobre ellas.
- [ ] Batería entera. Commit: `Utilities Storage: controlador de cajones`.

### 6. Cofres mejorados

Archivos: `common/…/gui/InventoryGUI.java`, `common/…/gui/listener/GUIListener.java`, `common/build.gradle.kts` (1.1.20); `store/ChestType.java`, `store/ChestUpgrade.java`, `gui/ChestMenu.java` (nuevos),
`block/BlockFile.java`, `device/DeviceListener.java`, `device/DeviceRepository.java`, `device/DeviceService.java`, `blocks/chest_*.yml`; pruebas `GUIListenerTest`, `ChestMenuTest`,
`ChestUpgradeTest` (nuevas), `DeviceServiceTest`, `BlockFileTest`.

**Produce:**
```java
// Lib: InventoryGUI — se llama con el evento ya cancelado; quien lo quiera reparte el cursor
public void handleDrag(InventoryDragEvent event) { }
/** El mismo dispositivo con otro tipo: mismo id, dueño, acceso y contenido, en una transacción. */
public CompletableFuture<Boolean> DeviceService.retype(Device d, DeviceType to);
```
YAML: `type: chest`, `slots` (múltiplo de 45, de 45 a 270).

- [ ] **Prueba** en `GUIListenerTest`: un arrastre que toca el menú se cancela siempre y llega a `handleDrag`; uno solo en el inventario del jugador, no.
- [ ] **Prueba** en `ChestMenuTest`: páginas de 45; clic, derecho y Mayús en los dos sentidos, entre todas las páginas; arrastrar con izquierdo y derecho reparte como el juego y sin
  perder el resto; ordenar junta pilas y no cambia el total; «guardar lo que ya hay» deja lo demás; buscar salta a lo encontrado.
- [ ] **Prueba:** dos jugadores en la misma página: al segundo que hace clic en una casilla que cambió solo se le repinta. Una shulker entra, porque el cofre no es una; un objeto de más de
  32 KB también, como en cualquier pieza.
- [ ] **Prueba** en `ChestUpgradeTest`: de 90 a 135 con todo dentro, en el mismo sitio y con el mismo dueño, y el viejo vacío a la mano; al mismo nivel o menor, no; con uno en la mano que
  lleva contenido, no; con otro jugador dentro, se le cierra; si la base falla, todo queda como estaba y el objeto vuelve; sin permiso de romper, no.
- [ ] Verlas fallar, implementar y verlas pasar.
- [ ] Medir en el banco un cofre de 270 lleno que cambia cada segundo: si escribirlo pasa de 5 ms en el hilo de la base, se escriben solo las ranuras cambiadas.
- [ ] Batería entera. Commit: `Lib: arrastrar en un menú (1.1.20)` y `Utilities Storage: cofres mejorados`.

### 7. Tanque de experiencia y papeleras

Archivos: `block/BlockFile.java`, `fluid/TankType.java`, `store/TrashType.java`, `gui/TrashMenu.java` (nuevos los dos), `gui/FluidDeviceMenu.java`, `pipe/PipeRoutes.java`, `pipe/FluidRoutes.java`,
`energy/EnergyDistributor.java`, `energy/EnergyService.java`, `api/EnergyRole.java`, `blocks/tank_xp.yml`, `blocks/trash_*.yml`; pruebas `TrashTypeTest`, `TrashMenuTest` (nuevas), `BlockFileTest`,
`PipeRoutesTest`, `FluidRoutesTest`, `EnergyDistributorTest`.

YAML: `tank` admite `fluid` (un id de `fluids.yml`): solo guarda ese y su menú no deja cambiarlo. `type: trash`, `of: item | fluid | energy`. `EnergyRole` gana `SINK`.

- [ ] **Prueba:** `tank_xp` se une al conducto de experiencia y al universal, y no al de fluidos; un clic deja o coge un nivel y Mayús, todos, con los niveles y puntos exactos del juego.
- [ ] **Prueba** en `TrashTypeTest`: sin marcas, ninguna tubería, máquina pegada ni conducto le mete nada; con ellas, solo lo marcado y solo cuando no cabe en otro sitio, tampoco en uno en
  baja; la marca de un objeto normal no se come el que tiene nombre o encantamientos.
- [ ] **Prueba** en `TrashMenuTest`: lo puesto a mano sigue ahí hasta «Borrar»; cerrar el menú, romperla o reiniciar no lo borra. «Borrar» deja en la auditoría quién, qué y cuánto; lo que llega por
  tubería se apunta sumado una vez por minuto.
- [ ] **Prueba** en `EnergyDistributorTest`: la papelera de energía recibe después de llenar los almacenes, y nada de lo que ellos guardan; apagada, que es como viene, nada. La energía
  sigue cuadrando. Lo mismo en `FluidRoutesTest`: después de los tanques.
- [ ] Verlas fallar, implementar y verlas pasar. Batería entera. Commit: `Utilities Storage: tanque de experiencia y papeleras`.

### 8. Arte, recetas y herramientas

Archivos: `utilities-storage/art/almacenes.py`, `resourcepack/`, `recipes.yml`, `blocks/*.yml`, `lang/*.yml`; `pipe/FlowMeter.java`, `command/RpguAdminCommands.java`, `tools/vscode/schema/`, `BALANCE.md`; pruebas
`FlowMeterTest`, `MenuIdsTest`, y las de archivos y recetas de Transport, copiadas para Storage.

- [ ] Con la skill minecraft-models: cuatro cofres que se distinguen de lejos, tres cajones con el hueco del objeto y la cifra a la vista, barril, controlador, tanque de experiencia y tres
  papeleras. Fondos dibujados: cofre, cajón, controlador, papelera de objetos, y las otras dos. Mirar las vistas previas antes de seguir.
- [ ] Recetas en las mesas de cada nivel, con piezas de ese nivel, apuntadas en `BALANCE.md`: el cajón T1 tiene que ser barato, que una pared pide decenas. Cada cofre se hace con el
  anterior. Ninguna receta da más de lo que gasta (`GainCheck`).
- [ ] **Prueba** en `FlowMeterTest`: el medidor y `/rpgu admin network inspect` cuentan las piezas de almacén, sin coordenadas.
- [ ] `npm run schema` en `tools/vscode`, con los campos nuevos. El visor de recetas las enseña.
- [ ] Batería entera. Commit: `Utilities Storage: arte, recetas y medidor`.

### 9. Banco

Guiones `qa6a.js`, `cortes6a.js` y `carga6a.js` en la carpeta de la tarea 3.

- [ ] **Mina:** minero → trituradora → horno → pared de 40 cajones y barriles con controlador, una hora de juego acelerada sin tocar nada: totales exactos y ninguna máquina atascada.
- [ ] **A mano:** dos bots en el mismo cajón y en el mismo cofre a la vez; 100 000 objetos entrando y saliendo, contados; golpes en los seis lados, en supervivencia y en creativo.
- [ ] **Red:** buscar y sacar de cajones, compactador, pared y cofre de 270 desde el indexador, cargados y lejanos.
- [ ] **Veinte `docker kill`**, diez entre piezas y diez con un bot metiendo y sacando: exacto, salvo el segundo que admite el diseño, y cada diferencia explicada por la hora del corte.
- [ ] **Permisos y mundo:** pieza ajena, de confianza y en terreno de GriefPrevention; pistón, TNT, Wither y WorldEdit contra una pared de cajones.
- [ ] **Versiones:** desde la 1.1.1 a la venta (Paper 26.1.2) y desde el mundo de la 5D: dispositivos, casillas y depósitos iguales. Utilities sin Storage, y con la Lib 1.1.16, sin errores.
- [ ] Repetir de la 5D `almacen` y `lejos`, y de la 5B `universal`.
- [ ] **Rendimiento:** los tiempos de las reglas, contra el mismo mundo sin las piezas. Si los frentes quietos pasan de 1 ms, se crean solo con un jugador a menos de 24 bloques.
- [ ] Lo que falle se arregla con su prueba en rojo antes. Commit de los arreglos.

### 10. Revisión, cliente y cierre

- [ ] Documentos: `QA.md`, `FEATURES.md` (fuera las once piezas que dice el diseño), `CHANGELOG.md`, `ARCHITECTURE.md`, `SECURITY.md`, `BALANCE.md`, `DEVELOPMENT_STATUS.md` y `PROJECT_PLAN.md`.
- [ ] Revisión de toda la rama con el foco de arriba. Lo importante se arregla en una pasada, con su prueba.
- [ ] **Cliente 26.3 en Paper 26.1.2 con ViaVersion**, como en main y si no lo usa otra sesión: el frente de los cajones de día, de noche y de lado; todos los clics, también manteniendo el
  botón; arrastrar en un cofre; sustituir uno; y todos los menús. Salir y dejar el juego en el menú principal.
- [ ] Baterías, `rebase` sobre `github/main`, comprobar el avance rápido y subir a main.
- [ ] Memoria y resumen a Sack con las decisiones y lo pendiente. Sigue el diseño de la 6B.
