# Utilities 5C · Enlaces y señales — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** pasar objetos, líquidos, experiencia y energía de una red a otra en un sentido, en la misma base, a distancia o entre mundos, y
llevar una señal de redstone por cable.

**Arquitectura:** los extremos de un enlace y el puente son una tubería más de las redes que tocan. El enlace es una flecha de la red del que
envía a la del que recibe, y el reparto la sigue si el menú deja pasar eso. La energía va por una reserva en cada extremo. La señal es una red
propia que responde donde hoy se pregunta por la redstone.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks` y `FakeWorld`, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-26-utilities-fase5c-enlaces-design.md`, aprobado por Sack el 2026-12-26.

## Reglas

- Rama `utilities-fase5`, al día con `github/main`. Se une a main por avance rápido cuando pase el banco y el cliente. No se publica ni se
  despliega: Transport sale a la venta con la 5D.
- Solo `utilities/`, `utilities-transport/` y `docs/`. `…utilities.api` solo crece. Solo API pública de Paper.
- SQL solo en su hilo, mundo solo en el principal, ninguna tarea por dispositivo. Sin tabla ni migración nuevas.
- Textos en es, en y pt_BR. Cada menú, con fondo dibujado.
- Puente y cable de señales, T2; inalámbricos, T4; conector dimensional, T5. El cable gasta el límite de los cables; los demás, el de
  transporte. Ninguno gasta energía.
- Energía por tick y reserva: 500 y 10 000 RE en T2; 10 000 y 200 000 en T4; 50 000 y 1 000 000 en T5. Es decir, el `transfer` de su nivel en
  `energy.yml` y veinte veces eso.
- Hasta 8 receptores por transmisor. `links.wireless-range: 512`. `links.dimensional-worlds: auto` = mundo principal, su Nether y su End.
- Señal: medio segundo de retraso como mucho.
- Pruebas: `./gradlew :utilities:test :utilities-machines:test :utilities-transport:test --parallel --continue`. Partida: 1 425 en total.

## Decisiones tomadas al planificar

1. **Los extremos no son una red aparte, como la válvula, sino una tubería más.** Lo que cuelga de un transmisor está en su red, sin reglas
   nuevas; lo único nuevo es la flecha. Dos extremos pegados se unen como dos tuberías pegadas: se separan con un bloque.
2. **El puente es una tubería cerrada por cinco caras.** Pertenece a la red de delante, y la flecha sale de lo que tenga detrás, sea una red o una
   máquina pegada. Por eso la cara cerrada de `DeviceGrid` pasa de una a varias.
3. **La flecha existe solo con los dos extremos activos;** los chunks sin cargar no necesitan ninguna regla. Distancia, mundos, dueños, señal y
   botones se miran en cada envío.
4. **Objetos y líquidos buscan el camino con el mismo código**, que sale de `FluidRoutes` y pasa a `Hangers`.
5. **La energía de un enlace se reparte después de la de las máquinas y antes de llenar las baterías.** Las baterías también se la dan, como a una
   máquina.
6. **El círculo de energía se mira por los botones, no por la señal,** y solo cuando cambia una red o un ajuste: si no, dos enlaces con la misma
   palanca encenderían y apagarían el motivo.
7. **La señal la oye quien ya tiene botón de redstone.** Las máquinas de recetas, como la trituradora, no lo tienen y no lo ganan aquí.
8. **Con `/rpgu reload` cambian el alcance y los mundos** sin reiniciar.

## Foco de la revisión

- Un receptor en la misma red que su transmisor: nada da vueltas, ni objetos, ni líquidos, ni energía. (Tareas 2 y 3)
- Un transmisor roto o descargado con energía dentro: la reserva va con él, y el receptor no la cobra dos veces. (Tarea 3)
- Alguien de confianza abre el menú o la lista ya abierta después de perder el acceso: no ve coordenadas ni cambia nada. (Tarea 5)
- Un enlace guardado hacia algo que ya no es un receptor, por ejemplo un conector puesto en «enviar»: no pasa nada y lo dice. (Tarea 4)
- Un mundo autorizado con inventario aparte: solo cuentan los de la lista, también si se cambia el nombre del mundo principal. (Tarea 4)

## Tareas

### 1. Las piezas y sus archivos

Archivos: `pipe/LinkType.java`, `pipe/BridgeType.java`, `pipe/SignalType.java` (nuevos), `block/BlockFile.java`, `world/Front.java`,
`pipe/Pipes.java`, `network/DeviceGrid.java`, `energy/CableDisplays.java`, `UtilitiesPlugin.java`; pruebas `BlockFileTest`, `LinkTypeTest`,
`DeviceGridTest`, `PipesTest`, `FrontTest`.

**Produce:**
```java
/** Los dos extremos de un enlace. link: role: send | receive | both; reach: world | dimensional. */
public final class LinkType implements DeviceType, Crossing {
    public enum Role { SEND, RECEIVE, BOTH }
    public LinkType(BlockDef def, EnergyConfig config, Supplier<BlockLook> look, Predicate<Device> working);
    public boolean dimensional();
    public boolean sends(DeviceView d);                       // BOTH: lo elegido en su menú; recién puesto, envía
    public boolean receives(DeviceView d);
    public static void flip(DeviceView d);                    // solo BOTH
}
/** bridge: entra por detrás y sale por delante. */
public final class BridgeType implements DeviceType, Crossing {
    public BridgeType(BlockDef def, EnergyConfig config, Supplier<BlockLook> look, Predicate<Device> working);
}
/** Lo que deja cruzar de una red a otra en un sentido. */
public interface Crossing {
    static boolean carries(DeviceView d, Carry c);            // los cuatro botones; sin dato, todo
    static void toggle(DeviceView d, Carry c);
}
/** signal: una pieza de la red de señales. */
public final class SignalType implements DeviceType { public SignalType(BlockDef def, Supplier<BlockLook> look, Predicate<Device> on); }
// DeviceGrid: closed pasa de una cara (-1 = ninguna) a un bit por cara (0 = ninguna)
// Pipes
public static int closed(Device d);                           // EndType: su frente; BridgeType: todas menos su frente
```

- [ ] **Prueba** en `BlockFileTest`: `{type: link, tier: 4, role: send, reach: world}`, `{type: bridge, tier: 2}` y `{type: signal, tier: 2}` valen; sin `role`
  o con otro valor se omite con motivo `role`; `reach`, igual; `role: both` con `reach: world` vale.
- [ ] **Prueba** en `LinkTypeTest`: energía de cada nivel como en las reglas; límite `TRANSPORT`; `plainDrop` falso; `sends` y `receives` por rol y tras
  `flip`. `Crossing.toggle` quita y pone cada uno sin tocar los otros.
- [ ] **Prueba** en `DeviceGridTest`: un puente entre dos conductos son dos redes, y él está en la de delante; girarlo las cambia en el siguiente
  `recheck`; un extremo con su frente cerrado sigue como hoy.
- [ ] **Prueba** en `PipesTest`: transmisor, receptor y conector sacan brazo de tubería, los tres conductos y cable T4 por las seis caras; el puente,
  solo por detrás y por delante; el cable de señales, de ninguno de ellos. En `FrontTest`, el puente tiene frente y mira hacia donde mira
  quien lo pone.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*BlockFileTest' --tests '*LinkTypeTest' --tests '*DeviceGridTest' --tests '*PipesTest' --tests '*FrontTest'`.
- [ ] Implementar. En la red de energía entran como cable sin tope propio (`Part(CABLE, Long.MAX_VALUE)`): uno T2 no frena una línea T5.
  `CableDisplays` no les dibuja brazos, pero sí los brazos de los demás hacia ellos.
- [ ] Verlas pasar, y la batería entera. Commit: `Utilities: piezas de enlace, puente y cable de señales`.

### 2. Cruzar en un sentido: objetos, líquidos y experiencia

Archivos: `pipe/Crossings.java` (nuevo), `pipe/Hangers.java`, `pipe/PipeRoutes.java`, `pipe/FluidRoutes.java`, `network/DeviceGrid.java`,
`UtilitiesPlugin.java`; pruebas `CrossingsTest`, `PipeRoutesTest`, `FluidRoutesTest`.

**Consume:** `Crossing`, `Valves.room/passed`, `Filter.rules(d, Filter.BASIC, false, items, stacks)`, `Redstone.of(d).runs(world, pos)`.

**Produce:**
```java
/** Lo que deja pasar cada enlace o puente y por qué no. Solo hilo principal. */
public final class Crossings {
    public enum Why { WORKING, NO_RECEIVERS, NO_SIGNAL, UNLOADED, FAR, WORLD, NOT_RECEIVING, NO_PERMISSION, LOOP, OFF }
    public Crossings(WorldAccess world, LongSupplier now, Supplier<RecipeItems> items, Stacks stacks);
    public boolean lets(Device from, Carry what);             // botón y señal
    public boolean lets(Device from, ItemStack s);            // además, sus marcas
    public void passed(Device from, Device to, Carry what, long n);   // to: el receptor, o null en un puente
    public long lastMinute(Device d, Carry what);
}
// Hangers
/** Un paso de una red a otra: la pieza que lo permite y su receptor (null en un puente). */
record Step(Device by, Device to, EnergyGraph.Network into) {}
/** Una red a la que se llega, las válvulas y los pasos del camino. */
record Leg(Net net, EnergyGraph.Network network, List<Device> valves, List<Step> steps) {}
List<Leg> reach(Device from, IntPredicate faces, Predicate<Device> valve, Predicate<Step> step);   // las de menos saltos, antes
boolean returns(EnergyGraph.Network from, EnergyGraph.Network to, Predicate<Device> valve, Predicate<Step> step);
// DeviceGrid
public Set<Device> crossings();                               // las que están dentro, para no buscarlas en toda la red
```

- [ ] **Prueba** `CrossingsTest`: cada botón corta solo lo suyo; marcas en «solo estas» y en «todas menos estas»; con señal, sin señal y siempre; el
  último minuto, aparte por clase.
- [ ] **Prueba** en `PipeRoutesTest`, con puentes:
  - de A a B pasa, de B a A no; puente girado, al revés;
  - máquina pegada detrás y máquina pegada delante, sin tuberías: pasa;
  - insertador en alta al otro lado va antes que una máquina de este; con la misma prioridad, por turnos entre los dos lados;
  - dos puentes seguidos con marcas distintas: pasa solo lo que dejan los dos; dos en paralelo: llega por el que lo deja;
  - tres redes en círculo: termina, y lo que sale de un cofre no vuelve a él;
  - dueños sin confianza a cada lado: no.
- [ ] **Prueba** en `FluidRoutesTest`, con puentes: agua sí y experiencia no con el botón quitado; válvula de 100 y puente seguidos: 100; tanque que da
  y recibe al otro lado sin vuelta: recibe; con un segundo puente de vuelta: no recibe; máquinas antes que tanques también al otro lado.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*CrossingsTest' --tests '*PipeRoutesTest' --tests '*FluidRoutesTest'`.
- [ ] Implementar. `FluidRoutes` pasa a usar `Hangers.reach` y sus pruebas de válvulas siguen sin cambios. El turno de `PipeRoutes` recuerda el
  dispositivo y no la posición, por red de salida y prioridad, como el de los líquidos. En una red sin pasos ni válvulas no se crea nada de más.
- [ ] Verlas pasar, y la batería entera. Commit: `Utilities: objetos y líquidos cruzan por un puente`.

### 3. La energía

Archivos: `energy/EnergyDistributor.java`, `energy/EnergyService.java`, `UtilitiesPlugin.java`; pruebas `EnergyDistributorTest`, `EnergyServiceTest`.

**Produce:**
```java
// EnergyDistributor: late se sirve después de consumers y antes de llenar storages
public static Result distribute(List<Node> producers, List<Node> consumers, List<Node> late, List<Node> storages,
                                long throughput, long elapsedTicks, int lossPercent, int rrOffset);
// EnergyService
/** @param lets si ese enlace deja pasar energía ahora; moved, para guardar los dos extremos juntos */
public void crossings(Function<Device, List<Device>> receivers, Predicate<Device> lets, BiConsumer<Device, Device> moved);
public boolean loops(Device from);                            // si su energía podría volver; se recalcula solo si algo cambió
```

- [ ] **Prueba** en `EnergyDistributorTest`: con 100 disponibles, máquina que pide 80 y enlace: 80 y 20, la batería nada; sin enlaces, todo como hoy.
- [ ] **Prueba** en `EnergyServiceTest`:
  - puente T2 entre dos redes T5: 500 RE por tick como mucho, y ninguna de las dos redes va más lenta para lo demás;
  - batería pegada detrás del puente, sin cable: también da;
  - un transmisor y tres receptores: se reparte a partes iguales, y el lleno deja lo suyo a los otros;
  - la suma de energía de todo es la misma tras mil ciclos con pérdida 0;
  - dos enlaces cruzados, tres en triángulo y un receptor en la red de su transmisor: `loops`, y no pasa nada; quitar el botón de energía a uno
    lo arregla en el ciclo siguiente;
  - extremo `busy`: no participa; cada movimiento entre extremos llama a `moved` con los dos.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*EnergyDistributorTest' --tests '*EnergyServiceTest'`.
- [ ] Implementar. En cada ciclo: el que envía entra como `late` en su red (el puente, en las de detrás), el que recibe da en la suya, y después la
  reserva pasa de uno a otro con `EnergySpec.setStored`. Los presupuestos por tick salen de `Node.fresh`.
- [ ] Verlas pasar, y la batería entera. Commit: `Utilities: energía por los enlaces`.

### 4. Enlaces a distancia y entre mundos

Archivos: `pipe/Links.java` (nuevo), `pipe/Crossings.java`, `pipe/Hangers.java`, `UtilitiesPlugin.java`, `src/main/resources/config.yml`; pruebas `LinksTest`,
`PipeRoutesTest`, `TransportLimitsTest`.

**Produce:**
```java
/** A qué receptores envía cada uno: su dato {@code links}, identificadores separados por comas. */
public final class Links {
    public static final int MAX = 8;
    public record Rules(long range, Set<String> worlds) {}    // range -1 = sin límite
    public Links(ChunkIndex index, Supplier<Rules> rules, BiPredicate<Device, Device> mutual);
    public static List<UUID> of(DeviceView d);                // sin repetidos ni entradas rotas
    public static boolean toggle(DeviceView d, UUID receiver);   // false si ya hay MAX
    public Crossings.Why why(Device from, UUID receiver);     // WORKING, UNLOADED, FAR, WORLD, NOT_RECEIVING o NO_PERMISSION
    /** El motivo sin tenerlo cargado: por mundo y distancia. */
    public Crossings.Why why(Device from, BlockPos receiver);
    public List<Device> receivers(Device from);               // los que ahora valen
}
```

- [ ] **Prueba** `LinksTest`: a 512 bloques vale y a 513 no; otro mundo no vale para el inalámbrico; el dimensional vale entre dos de la lista, también en
  el mismo mundo, y no si uno falta; receptor que envía, de otro tipo o de otro alcance: `NOT_RECEIVING`; otro dueño sin confianza: `NO_PERMISSION`;
  sin activar: `UNLOADED`; el noveno no entra; datos corruptos: lista vacía.
- [ ] **Prueba** en `PipeRoutesTest`: de un extractor en «w» a un insertador en «w_nether»; al desactivar el receptor deja de llegar y nada se pierde; al
  activarlo, vuelve; roto y colocado en otro sitio con su mismo identificador, sigue; ocho receptores, por turnos.
- [ ] **Prueba** en `TransportLimitsTest`: a un `config.yml` viejo se le añaden `links.wireless-range` y `links.dimensional-worlds` con su comentario, sin tocar lo
  demás; `auto` da los tres mundos por su clave de Minecraft y no por el nombre; una lista vale tal cual; un número no válido usa 512 y avisa.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*LinksTest' --tests '*PipeRoutesTest' --tests '*TransportLimitsTest'`.
- [ ] Implementar. `Hangers` añade una flecha por cada receptor activo de cada `LinkType` que envía. Cambiar un enlace o el modo llama a `refresh` de esa
  pieza en las cuatro redes. `/rpgu reload` relee las dos opciones.
- [ ] Verlas pasar, y la batería entera. Commit: `Utilities: enlaces inalámbricos y dimensionales`.

### 5. Los menús

Archivos: `gui/CrossingMenu.java`, `gui/ReceiverMenu.java`, `gui/ReceiversMenu.java` (nuevos), `device/DeviceRepository.java`, `UtilitiesPlugin.java`, textos en
los tres idiomas; pruebas `CrossingMenuTest`, `ReceiversMenuTest`, `DeviceRepositoryTest`, `MenuIdsTest`.

**Produce:**
```java
public CompletableFuture<List<DeviceRow>> byOwner(UUID owner, Set<String> types);   // los colocados, por mundo y posición
```

- [ ] **Prueba** en `DeviceRepositoryTest`: solo los de ese dueño y esos tipos, y ninguno que esté en forma de ítem.
- [ ] **Prueba** `CrossingMenuTest` (transmisor, conector que envía y puente): cuatro botones, nueve marcas y su modo, redstone, dirección solo en el
  puente, modo solo en el conector, receptores solo en los enlaces, estado con lo pasado en el último minuto de cada clase y el motivo. Sin
  acceso, nada cambia. Alguien de confianza ve cuántos hay y si funcionan, el botón de la lista no se abre y en ningún texto salen coordenadas.
- [ ] **Prueba** `ReceiversMenuTest`: 45 por página; uno cargado, uno sin cargar, uno lejos y uno en un mundo no autorizado, cada uno con su icono y su
  texto; clic enlaza y otro suelta; los que no valen no se enlazan, pero sí se sueltan; el noveno avisa; uno que ya no existe se quita de los
  datos al abrir; quien pierde el acceso con el menú abierto no cambia nada; un administrador sí puede.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*CrossingMenuTest' --tests '*ReceiversMenuTest' --tests '*DeviceRepositoryTest' --tests '*MenuIdsTest'`.
- [ ] Implementar. `CrossingMenu`, 36 casillas: arriba los cuatro botones, en medio las marcas, debajo modo de marcas, redstone y dirección, modo o
  receptores, y abajo estado, dueño, información y acceso. `ReceiverMenu`, 27: cuántos le envían, lo recibido, modo en el conector y lo de
  siempre. La lista se pide a la base y se abre en el hilo principal, volviendo a mirar el acceso. Fondos `crossing_link`, `crossing_bridge`,
  `receiver` y `receivers`.
- [ ] Verlas pasar, y la batería entera. Commit: `Utilities: menús de los enlaces`.

### 6. El cable de señales

Archivos: `pipe/Signals.java` (nuevo), `world/BukkitWorldAccess.java`, `world/BukkitFrontWorld.java`, `world/BukkitZoneWorld.java`, `pipe/Pipes.java`,
`pipe/FlowMeter.java`, `UtilitiesPlugin.java`; pruebas `SignalsTest`, `FlowMeterTest`
(nuevas).

**Produce:**
```java
/** Qué redes de señales están encendidas. Solo hilo principal. */
public final class Signals {
    public Signals(DeviceGrid grid, ChunkIndex index, Predicate<BlockPos> vanilla);
    public void tick();                                       // una décima parte de cada red por tick
    public boolean on(BlockPos device);                       // si algún cable que lo toca, por cualquiera de sus piezas, está encendido
    public Optional<BlockPos> source(BlockPos cable);         // por dónde le llega
    public static boolean listens(Device d);                  // a qué saca brazo el cable
}
// BukkitWorldAccess
protected BukkitWorldAccess(Predicate<BlockPos> signal);      // powered = la del juego o esta
```

- [ ] **Prueba** `SignalsTest`: 200 cables con una palanca en un extremo encienden la red en 10 ticks y la apagan en otros 10; dos entradas, quitar una no la
  apaga; al partir la red, el trozo sin entrada se apaga; dueños sin confianza no se unen ni se oyen; una máquina de varios bloques la oye
  por cualquiera de sus piezas; válvula, interruptor, extremo, puente, transmisor, minero y recolector la oyen;
  un tanque, una trituradora y un cable no, porque hoy tampoco miran la redstone.
- [ ] **Prueba** en `FlowMeterTest`: sobre un cable de señales dice encendida, con la posición de donde le llega, o apagada; sin permiso, no.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*SignalsTest' --tests '*FlowMeterTest'`.
- [ ] Implementar. Lo primero que se mira en cada red es la pieza que la encendió la última vez. La red de señales es otro `DeviceGrid` con el mismo
  acceso y los mismos avisos que las demás.
- [ ] Verlas pasar, y la batería entera. Commit: `Utilities: cable de señales`.

### 7. Transport: archivos, arte y recetas

Archivos en `utilities-transport/`: `blocks/network_bridge.yml`, `wireless_transmitter.yml`, `wireless_receiver.yml`, `dimensional_connector.yml`,
`signal_cable.yml`, `art/enlaces.py`, textos, `resourcepack/`; `utilities/art/fase3/fondos.py` (los cuatro fondos); pruebas `TransportYmlTest`,
`TransportPackTest`.

- [ ] **Prueba**: los cinco archivos se leen sin avisos, con su nivel y su receta alcanzable; cada uno tiene modelo parado y en marcha, icono y nombre en
  los tres idiomas; ninguna receta gasta un dispositivo; los inalámbricos piden piezas T4 y el conector, `component_dimensional`; el paquete
  tiene los cuatro fondos.
- [ ] Cargar la skill `minecraft-models`. Transmisor y receptor, distintos de lejos; conector enviando y recibiendo; puente con la flecha visible por los
  seis lados; cable de señales más fino que el de energía, apagado y encendido.
- [ ] Recetas en `BALANCE.md` y en los archivos. El cable de señales da 4. El conector se hace en la mesa T4: no hay mesa T5.
- [ ] Mirar las vistas previas, ver pasar las pruebas y commit: `Utilities: enlaces y señales de Transport`.

### 8. Medidor e informes

Archivos: `gui/NetMenu.java`, `pipe/Pipes.java`, `command/RpguAdminCommands.java`, textos; prueba `NetMenuTest` (nueva).

- [ ] **Prueba** `NetMenuTest`: una red con un transmisor, un receptor y un puente los enseña una sola vez aunque estén en las cuatro redes, con lo pasado y
  su motivo; en el que envía dice cuántos receptores hay y ninguna coordenada de ellos.
- [ ] Verla fallar, implementar y verla pasar. `/rpgu network inspect` dice los enlaces y puentes de la red y su motivo.
- [ ] Batería entera. Commit: `Utilities: enlaces en el medidor`.

### 9. Banco

Carpeta `E:\Dev\scratchpad\utilities-qa-5c-20261226`, copia del de la 5B con contenedores y volúmenes propios. Guion `qa5c.js`.

- [ ] **Entre mundos:** una mina en el Nether con cofre, tanque, recolector de experiencia y generador surte una fábrica del mundo principal. Dos bots,
  uno en cada lado.
- [ ] **Parar y seguir:** sacar un bot descarga su extremo; el motivo es el correcto, nada se pierde y al volver sigue solo.
- [ ] **Puente e inalámbrico:** los cuatro botones, marcas, redstone, varios receptores, demasiado lejos y mundo quitado de la lista con `/rpgu reload`.
- [ ] **Menús:** enlazar y soltar con un bot; un bot de confianza no encuentra coordenadas en ningún menú ni con el medidor.
- [ ] **Señales:** palanca, repetidor, bloque de redstone y detector encienden una red de 200 cables que para una máquina y una válvula, en 10 ticks más lo
  que tarde cada una en mirar.
- [ ] **Veinte `docker kill`**, la mitad con guardado forzado, con los dos mundos trabajando: objetos, mB, puntos y energía, exactos. La energía, con
  generadores parados y sin consumo.
- [ ] Repetir de la 5B `liquidos`, `xp`, `universal`, `valvula` y `menus`, y cinco cortes con la fábrica: nada cambió.
- [ ] **Actualizar** desde la 1.0.0 (Paper 26.3) y desde el mundo de la 5B: dispositivos, casillas y depósitos iguales.
- [ ] **Rendimiento:** 100 enlaces trabajando y 1 000 cables de señales: +2 ms como mucho sobre el mismo mundo, también recién arrancado; quietos, 0,1 ms
  nuestros en JFR; poner y quitar uno, 5 ms. Si la señal pasa del tope, mirar solo los cables que tocan algo que no es nuestro.
- [ ] Lo que falle se arregla con su prueba en rojo antes. Commit de los arreglos.

### 10. Revisión, cliente y cierre

- [ ] Documentos: `QA.md`, `FEATURES.md`, `CHANGELOG.md`, `ARCHITECTURE.md`, `SECURITY.md`, `BALANCE.md`, `DEVELOPMENT_STATUS.md` y `PROJECT_PLAN.md` (fila 5D).
- [ ] Revisión de toda la rama con el foco de arriba. Lo importante se arregla en una pasada, con su prueba.
- [ ] **Cliente 26.3**, si no lo usa otra sesión: los cinco modelos de todos los lados y de noche, parados y en marcha, y los cuatro menús. Salir y dejar
  el juego en el menú principal.
- [ ] Tres baterías, `rebase` sobre `github/main`, comprobar el avance rápido y subir a main. Sin publicar ni desplegar.
- [ ] Memoria y resumen a Sack con las decisiones y lo pendiente.
