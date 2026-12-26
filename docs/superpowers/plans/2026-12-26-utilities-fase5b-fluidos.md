# Utilities 5B · Conductos de fluidos y experiencia — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** conductos que llevan líquidos, experiencia y, el universal, también objetos y energía, con una válvula, sin que un tanque ni una
máquina se queden con el líquido que no toca.

**Arquitectura:** cada clase de cosa tiene su red, un `DeviceGrid` más. `ItemPusher` ofrece el líquido primero al vecino pegado y después a la red
de esa cara. La válvula es una red de una sola pieza que el reparto cruza si la deja. Los dos lados de cada movimiento se guardan juntos,
como hoy; no hay tablas nuevas.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks`, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-26-utilities-fase5b-fluidos-design.md`, aprobado por Sack el 2026-12-26.

## Reglas

- Rama `utilities-fase5`, al día con `github/main`. Se une a main por avance rápido cuando pase el banco y el cliente. No se publica ni se
  despliega.
- Solo `utilities/`, `utilities-transport/` y `docs/`. `…utilities.api` solo crece. Solo API pública de Paper.
- SQL solo en su hilo, mundo solo en el principal, ninguna tarea por dispositivo.
- Textos en es, en y pt_BR. Cada menú, con fondo dibujado.
- Conductos de fluidos y experiencia, y válvula: T2. Universal: T3, con la energía de un cable T3 (2 000 RE por tick). Todos gastan el límite
  de los cables.
- Tope por cara y empuje: el `fluid-transfer` del nivel de quien da (250, 1 000, 4 000, 16 000 y 64 000 mB).
- Límites de la válvula: sin límite, 100, 250, 500, 1 000 y 4 000 mB por segundo, sumando los dos sentidos.
- Pruebas: `./gradlew :utilities:test :utilities-machines:test :utilities-transport:test --parallel --continue`. Partida: 1 300 + 40 + 10.

## Decisiones tomadas al planificar

1. **La válvula es una red aparte de una pieza.** `DeviceGrid` aprende que algunas piezas unen pero no se funden con otras. Así un tanque pegado a
   la válvula cuelga de ella sin nada especial, y cruzarla es pasar de una red a la vecina.
2. **El camino se busca en cada envío** saltando de red en red solo por las válvulas abiertas y con cupo; en una red sin válvulas no hay nada que
   buscar. Las fronteras de cada red se recuerdan hasta que cambie el grafo.
3. **Qué cuelga de cada red se decide por lo que la pieza puede usar, no por lo que tiene fijado:** fijar un tanque no rehace la red ni borra brazos.
4. **`/rpgu reload` vuelve a colgar todo:** `fluids.yml` y las recetas pueden cambiar qué líquidos usa una máquina.
5. **La válvula rota pierde sus ajustes y se apila,** como el interruptor. Un tanque fijado sí los conserva: ya viaja con lo que lleva dentro.
6. **El medidor, uno para todo:** el de la 5A enseña las redes que tenga la pieza, de la clase que sean.

## Foco de la revisión

- Un depósito que da por una cara y recibe por otra en la misma red: el origen nunca es destino y nada se crea. (Tarea 3)
- Dos válvulas en paralelo, una sin cupo: pasa por la otra; y en círculo, no hay vuelta infinita. (Tarea 5)
- Una máquina con un resto que no gasta: por conducto no entra lo que no combina, y el resto se puede tirar. (Tareas 4 y 7)
- Fijar un tanque con el cubo de otro líquido en su ranura: el cubo se queda donde está. (Tarea 4)
- El mismo dispositivo en la red de fluidos y en la de experiencia, o en dos redes por dos caras: el tope es por cara y no se dobla el
  contenido. (Tarea 3)

## Tareas

### 1. Las clases de red y los conductos

Archivos: `pipe/Carry.java`, `pipe/ConduitType.java` (nuevos), `pipe/Pipes.java`, `block/BlockFile.java`, `block/BlockLook.java`,
`api/DeviceType.java`, `machine/MachineType.java`, `UtilitiesPlugin.java`; pruebas `PipesTest`, `BlockFileTest`, `ConduitTypeTest`.

**Produce:**
```java
public enum Carry { ITEM, FLUID, EXPERIENCE, ENERGY }        // en YAML: item, fluid, experience, energy
/** Tipo {@code conduit}: carries: [fluid]. Con ENERGY, su energy() es la de un cable de su nivel. */
public final class ConduitType implements DeviceType {
    public ConduitType(BlockDef def, EnergyConfig config, Supplier<BlockLook> look);
    public Set<Carry> carries();
}
// DeviceType (api): si alguno de sus depósitos da o recibe ese fluido, sin contar lo que se le haya fijado
default boolean usesFluid(DeviceView d, String fluid);       // por defecto, acceptsFluid en algún depósito
// Pipes
public static Optional<DeviceGrid.Part> part(Device d, Carry c, Supplier<FluidsConfig> fluids);
public static boolean pipe(Device d, Carry c);               // si une en esa clase
public static boolean arm(Device from, Device to, int face, Supplier<FluidsConfig> fluids);
```

- [ ] **Prueba** en `PipesTest`: una tabla con cada pareja de {tubería, conducto de fluidos, de experiencia, universal, cable T1, cofre-extremo, tanque,
  trituradora sin depósito, encantador, batería} y si se dibuja un brazo de uno a otro. Del diseño: fluidos–experiencia no; universal con
  todos; fluidos–encantador no; experiencia–tanque sí; fluidos–trituradora seca no; universal–batería sí; hacia el frente de un extremo, no.
- [ ] **Prueba** en `BlockFileTest`: `{type: conduit, tier: 2, carries: [fluid]}` vale; sin `carries`, vacío, repetido o con un nombre que no existe
  se omite con motivo `carries`.
- [ ] **Prueba** en `ConduitTypeTest`: con `energy`, `energy()` es `CABLE` y transfiere lo de su nivel; sin él, `null`. Límite `CABLE`.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*PipesTest' --tests '*BlockFileTest' --tests '*ConduitTypeTest'`.
- [ ] Implementar. `carries` se lee de `def.yaml()`, sin tocar `BlockDef`. `MachineType.usesFluid`: lo que pide o da alguna receta suya. En los
  depósitos de salida de los demás, lo de `acceptsFluid`.
- [ ] `UtilitiesPlugin`: `Map<Carry, DeviceGrid>` para ITEM (el de hoy), FLUID y EXPERIENCE, con el mismo acceso, `activate`, `deactivate`,
  `extent`, `recheck` y brazos que hoy tiene `pipes`. Todo lo que hoy llama a `pipes` recorre el mapa. Tras `reload`, todos los activos salen y
  vuelven a entrar en FLUID y EXPERIENCE.
- [ ] Verlas pasar, y la batería entera. Commit: `Utilities: conductos y una red por clase`.

### 2. Los brazos de cada conducto

Archivos: `energy/CableDisplays.java`; prueba `CableTypeTest` (sus casos siguen) y `ConduitArmsTest`.

**Consume:** `Pipes.arm(from, to, face, fluids)`.

- [ ] **Prueba** `ConduitArmsTest`: un universal entre un cable, una tubería, un conducto y un tanque enciende los cuatro brazos; el cable
  también enciende el suyo hacia el universal; un conducto de fluidos entre un tanque y un conducto de experiencia, solo el del tanque.
- [ ] Verla fallar, implementar (`draw` pregunta a `Pipes.arm` para tuberías y conductos; los cables siguen igual) y verla pasar.
- [ ] Commit: `Utilities: brazos de los conductos`.

### 3. El reparto de líquidos

Archivos: `pipe/FluidRoutes.java` (nuevo), `machine/ItemPusher.java`, `fluid/FluidPusher.java`, `UtilitiesPlugin.java`; pruebas
`FluidRoutesTest`, `FluidPusherTest`, `ItemPusherTest`.

**Produce:**
```java
/** El reparto de un líquido entre los depósitos de una red. Solo hilo principal. */
public final class FluidRoutes {
    /** @param mutual y moved, como en PipeRoutes; now, el tick */
    public FluidRoutes(Carry carry, DeviceGrid grid, BiPredicate<Device, Device> mutual, BiConsumer<Device, Device> moved, LongSupplier now);
    /** Cuánto entró, hasta {@code max}. Guarda cada pareja que movió algo. No lo quita del origen. */
    public long send(Device from, int face, String fluid, long max);
}
// ItemPusher: sustituye al BiPredicate de fluidos
public interface Fluids {
    long move(Device from, Device to);                       // al pegado, con su tope, como hoy
    boolean route(Device from, int face, long already);      // a la red de esa cara, con lo que quede del tope
}
```

- [ ] **Prueba** `FluidRoutesTest`, con depósitos de mentira en el mundo «w»:
  - agua y lava en la misma red, tres máquinas con distintos líquidos: cada una recibe solo el suyo;
  - máquina y tanque con sitio: todo va a la máquina hasta llenarse, y después al tanque;
  - tres máquinas iguales, tres envíos de 250: 250 a cada una;
  - cara del destino en OUT o en OFF: no recibe; destino `busy` o PENDING: no recibe;
  - origen con una cara en IN en su propia red: no se lo queda;
  - tanque que da a la red: no recibe de otro tanque, sí de una bomba; tanque que solo recibe: sí de los dos;
  - dueños sin confianza: no; con confianza: sí;
  - dos envíos sin éxito seguidos esperan cada vez más, hasta 40 ticks, y el primer éxito o un cambio en la red vuelve al ritmo normal.
- [ ] **Prueba** `FluidPusherTest`: vecino con sitio para 100 y red detrás, tope 250: 100 y 150; experiencia por la red de fluidos: 0, y al revés;
  dos depósitos de salida comparten el tope de la cara; lo movido sale del origen exacto.
- [ ] Verlas fallar: `./gradlew :utilities:test --tests '*FluidRoutesTest' --tests '*FluidPusherTest' --tests '*ItemPusherTest'`.
- [ ] Implementar. Lo que `PipeRoutes` y esto tienen igual (caras que tocan un tubo, quién cuelga de cada red, el turno) pasa a una clase común
  `pipe/Hangers.java` sin cambiar `PipeRoutesTest`. Los guardados van por `devices::moved` con origen y destino, en una transacción.
- [ ] Verlas pasar, y la batería entera. Commit: `Utilities: reparto de líquidos por conductos`.

### 4. Nada se atasca: máquinas y tanque fijado

Archivos: `machine/WorkMachine.java`, `machine/MachineType.java`, `pipe/FluidRoutes.java`, `fluid/TankType.java`, `gui/FluidDeviceMenu.java`,
`utilities/art/fase3/fondos.py` (fondo `tank_generic`), textos; pruebas `PipeFeedTest`, `TankTypeTest`, `FluidDeviceMenuTest`, y en
Machines `MachinesYmlTest`.

**Produce:**
```java
default boolean pipeFluid(DeviceView d, String fluid);       // WorkMachine: si lo admite por conducto; por defecto, true
public static final String FIXED = "fluid";                  // TankType: dato del dispositivo; ausente = cualquiera
```

- [ ] **Prueba** `PipeFeedTest`: con receta elegida, solo su líquido; sin receta elegida y con un ingrediente dentro que pide agua, no entra lava; si el
  depósito ya tiene ese líquido, entra; un líquido que alguna receta gasta solo entra siempre; pegada, todo como hoy.
- [ ] **Prueba** en `MachinesYmlTest`: cada máquina con depósito del catálogo, con todos los líquidos de `fluids.yml` ofreciéndose por turnos y
  todos sus ingredientes, hace cien operaciones sin pararse más de una vuelta.
- [ ] **Prueba** `TankTypeTest`: fijado en agua no admite lava por conducto, pegado ni con cubo, y el cubo sigue en su ranura; fijado con otro
  dentro, lo conserva, lo da y al vaciarse solo admite el fijado; un líquido borrado de `fluids.yml` cuenta como «cualquiera».
- [ ] **Prueba** `FluidDeviceMenuTest`: botón en la casilla 4 solo en tanques; clic izquierdo: con algo dentro y sin fijar, fija ese; después recorre
  `cualquiera` y los de `fluids.yml` en su orden; derecho, al revés; sin acceso no cambia; sale guardado.
- [ ] Verlas fallar, implementar y verlas pasar. La regla de `pipeFluid` es la de `pipeSlots`: las recetas candidatas son la elegida o todas, y lo que
  «espera» son los ingredientes y líquidos de dentro que ninguna receta gasta solos.
- [ ] Redibujar `tank_generic` con la casilla 4 y mirar la vista previa. Commit: `Utilities: líquidos sin atascos y tanque fijado`.

### 5. La válvula

Archivos: `pipe/ValveType.java`, `pipe/Valves.java`, `gui/ValveMenu.java` (nuevos), `network/DeviceGrid.java`, `pipe/FluidRoutes.java`,
`pipe/Pipes.java`, `block/BlockFile.java`, `UtilitiesPlugin.java`, textos; pruebas `DeviceGridTest`, `ValveTest`, `ValveMenuTest`.

**Produce:**
```java
// DeviceGrid: las piezas apart unen lo que cuelga de ellas pero no se funden con otras que unen
public DeviceGrid(Function<Device, Optional<Part>> part, ToIntFunction<Device> closed, Predicate<Device> apart);
/** Si dos vecinas se unirían de no ser una apart: por ahí se cruza. */
public boolean borders(BlockPos p, BlockPos q);
/** Lo que deja pasar cada válvula; el cupo, en memoria. */
public final class Valves {
    public static final long[] LIMITS = {0, 100, 250, 500, 1_000, 4_000};   // 0 = sin límite
    public enum Why { OPEN, CLOSED, NO_SIGNAL, LIMIT, OTHER_FLUID }
    public Valves(WorldAccess world, LongSupplier now);
    public long room(Device valve, String fluid);            // 0 si no pasa nada
    public void passed(Device valve, long mB);
    public Why why(Device valve);
    public long lastMinute(Device valve);
}
```
Datos de la válvula: `closed`, el de `Redstone`, `fluid` y `limit`.

- [ ] **Prueba** `DeviceGridTest`: conducto–válvula–conducto son tres redes; un tanque pegado a la válvula cuelga de ella; `borders` respeta dueños.
- [ ] **Prueba** `ValveTest`: cerrada, sin señal o con otro líquido no pasa nada; límite 100: 100 en 20 ticks, y otros 100 en los 20 siguientes, sumando
  ida y vuelta; dos seguidas de 500 y 100: pasan 100; dos en paralelo, una agotada: pasa por la otra; tres redes en círculo: termina y nada se
  duplica; válvula–válvula y válvula–tanque pegados funcionan; dos tanques que dan y reciben, uno a cada lado: no se pasan nada; entre un
  conducto de fluidos y uno de experiencia, nada.
- [ ] **Prueba** `ValveMenuTest`: cada botón cambia lo suyo en los dos sentidos; sin acceso, nada; el aviso del universal sale solo con uno a cada
  lado; los textos existen en los tres idiomas.
- [ ] Verlas fallar, implementar y verlas pasar. El menú es de 27 casillas: abrir y cerrar en el centro, redstone, qué pasa y cuánto; abajo estado,
  dueño, información y acceso. Fondo `valve`. Commit: `Utilities: válvula`.

### 6. Transport: archivos, arte y recetas

Archivos en `utilities-transport/`: `blocks/conduit_fluid.yml`, `conduit_xp.yml`, `conduit_universal.yml`, `valve.yml`, `art/tuberias.py`, textos,
`resourcepack/`; `utilities/art/fase3/fondos.py` (fondo `valve`); pruebas `TransportYmlTest`, `TransportPackTest`.

- [ ] **Prueba**: los cuatro archivos se leen sin avisos, con su nivel, su receta alcanzable y `carries`; cada uno tiene modelo, icono y nombre en los
  tres idiomas; ninguna receta gasta un dispositivo; el universal cuesta más que sus cuatro partes; el paquete tiene los dos fondos.
- [ ] Cargar la skill `minecraft-models`. Tres conductos con núcleo y seis brazos, distintos entre sí, de la tubería y del cable por color y por forma; el
  universal reúne los cuatro colores. Válvula con volante, abierta y cerrada, que se distinga sin leer.
- [ ] Recetas en `BALANCE.md` y en los archivos: los conductos dan 4, más caros que la tubería.
- [ ] Mirar las vistas previas, ver pasar las pruebas y commit: `Utilities: conductos y válvula de Transport`.

### 7. Medidor, vaciar un depósito e informes

Archivos: `pipe/FlowMeter.java`, `pipe/PipeStats.java`, `gui/NetMenu.java`, `gui/FluidIcons.java`, `gui/MachineMenu.java`,
`gui/FluidDeviceMenu.java`, `command/RpguAdminCommands.java`, textos; pruebas `NetMenuTest`, `FluidIconsTest`, `PipeStatsTest`.

- [ ] **Prueba** `NetMenuTest`: una red de fluidos enseña cada depósito con su líquido, lo dado y lo recibido en el último minuto; motivos: lleno, cara
  cerrada, no usa lo que hay, fijado a otro, sin permiso; en un universal salen también los extremos de la 5A; una válvula sale como pieza con su
  motivo.
- [ ] **Prueba** `FluidIconsTest`: Mayús + clic derecho con el cursor vacío avisa; el segundo en 100 ticks vacía ese depósito y lo guarda; pasado el plazo,
  en otro depósito o en otro dispositivo, vuelve a avisar; con experiencia, saca como hoy; sin acceso, nada; queda en la auditoría.
- [ ] Verlas fallar, implementar y verlas pasar. `/rpgu network inspect` dice la clase de cada red y lo movido.
- [ ] Batería entera. Commit: `Utilities: medidor para conductos y vaciar un depósito`.

### 8. Banco

Carpeta `E:\Dev\scratchpad\utilities-qa-5b-20261226`, copia del de la 5A con contenedores y volúmenes propios. Guion `qa5b.js`.

- [ ] **Bomba de agua y bomba de lava** en una red con lavadora, extrusora, generador de lava, destilador y un tanque fijado: cada uno con lo suyo.
- [ ] **Experiencia:** recolector → tanque → encantador, y un jugador que mete y saca: los puntos cuadran exactos.
- [ ] **Universal:** la misma fábrica con un solo tipo de conducto, energía y cofres incluidos.
- [ ] **Válvula:** clic, redstone, un líquido y límite medido durante 30 s, con un error menor del 5 %.
- [ ] **Veinte `docker kill`**, la mitad con guardado forzado: suma de mB de cada líquido, de puntos y de objetos, exacta.
- [ ] Repetir de la 5A `red`, `reparto`, `menus`, `cofres` y cinco cortes con la fábrica: nada cambió.
- [ ] **Actualizar** desde la 1.0.0 (Paper 26.3) y desde el mundo de la 5A: dispositivos, casillas y depósitos iguales.
- [ ] **Rendimiento:** 1 000 conductos y 100 depósitos trabajando, y otra vez con universal: +2 ms como mucho; quietos, 0,1 ms nuestros en JFR y la
  diferencia comparada con los mismos modelos sin red; poner y quitar uno, 5 ms.
- [ ] Lo que falle se arregla con su prueba en rojo antes. Commit de los arreglos.

### 9. Revisión, cliente y cierre

- [ ] Documentos: `QA.md`, `FEATURES.md`, `CHANGELOG.md`, `ARCHITECTURE.md`, `SECURITY.md`, `BALANCE.md`, `DEVELOPMENT_STATUS.md`.
- [ ] Revisión de toda la rama con el foco de arriba. Lo importante se arregla en una pasada, con su prueba.
- [ ] **Cliente 26.3**, con permiso de Sack y si no lo usa otra sesión: los conductos juntos, junto a tubería y cable, de todos los lados y de
  noche; válvula; menús de la válvula, del tanque y del medidor. Salir y dejar el juego en el menú principal.
- [ ] Tres baterías, `rebase` sobre `github/main`, comprobar el avance rápido y subir a main. Sin publicar ni desplegar.
- [ ] Memoria y resumen a Sack con las decisiones y lo pendiente.
