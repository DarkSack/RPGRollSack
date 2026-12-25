# Utilities 4E · Cuatro máquinas de varios bloques — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** horno industrial, refinería, procesador masivo y ensambladora avanzada, que se montan con carcasas propias y se comportan
como un solo bloque grande.

**Arquitectura:** el controlador es un `MachineType` con cuerpo (`Body`), así que el motor de recetas, el menú, las mejoras y el guardado
son los de hoy. Las carcasas son dispositivos `plainDrop`, como los cables. Un servicio, `Multiblocks`, decide qué controlador está
entero y lo apunta en `ChunkIndex`; todo lo que hoy pregunta «qué dispositivo hay aquí» para usarlo pregunta `whole(p)` y recibe el
controlador. No hay tablas nuevas ni tarea por dispositivo.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks`, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-25-utilities-fase4e-multibloques-design.md`, aprobado por Sack el 2026-12-25, como este plan. Base: ecc7db24.

## Reglas

- Solo `utilities/`, `utilities-machines/` y `docs/`. Ninguna tabla nueva.
- `…utilities.api` solo crece: `DeviceState.INCOMPLETE` y nada más.
- Solo API pública de Paper. Lo que toque un bloque o una entidad real va detrás de una interfaz.
- Romper una pieza no pierde ni duplica ítems, fluidos, RE ni la operación en marcha.
- 4 por mineral bruto como mucho. Ninguna operación gasta menos RE que las sueltas a las que sustituye.
- Hasta 7 × 7 × 7 y cuatro chunks. Se comprueba al cambiar algo y cada 100 ticks, nunca en cada tick de una máquina.
- Textos en es, en y pt_BR. Cada menú, con fondo dibujado.
- Pruebas: `./gradlew :utilities:test :utilities-machines:test`. Partida: 1 047 y 32 en verde.

## Decisiones tomadas al planificar

1. **Una comprobación por vuelta.** Colocar o cargar piezas solo apunta su controlador; se comprueba una vez en la vuelta siguiente del
   hilo principal, como los brazos de los cables. Cargar 45 piezas no son 45 comprobaciones.
2. **Un chunk está listo cuando se aplicaron sus filas,** no cuando se carga: entre medias las piezas parecen faltar y la máquina se
   desmontaría y se volvería a montar en cada carga.
3. **Lo que se recuerda es solo para dibujar.** `data["whole"]` en el controlador y `data["of"]` en cada pieza dicen qué modelo tocaba. La
   verdad son los bloques.
4. **Una máquina en pausa o con error sigue montada.** `Multiblocks` no usa el aviso `lifecycle`, que las da de baja, sino uno propio de
   presencia.
5. **El controlador también es una barrera,** como las carcasas: con una rejilla se vería a través del modelo grande.
6. **El frente se fija al colocar y no se cambia en el menú:** girar una máquina montada la desmontaría. La casilla 48, la del frente en
   las de la 4D-2, es la del plano.
7. **`from` copia también las recetas que tienen los mismos ingredientes que una propia;** el reloj elige y, en automático, manda la
   propia. Así el procesador tiene lingotes y polvo enriquecido.
8. **`hide-pieces` solo cuenta si hay modelo grande.** Un bloque del dueño sin arte propio enseña sus piezas.
9. **El controlador se rompe agachándose y golpeando.** Las barreras caen de un golpe, y uno sin querer desmontaría la máquina entera. Sin
   agacharse, un aviso lo explica. Las carcasas siguen cayendo de un golpe, y en creativo manda el juego.
10. **Cuántas operaciones caben se busca partiendo por la mitad,** no de una en una: con 128 y la salida casi llena, serían 128
   simulaciones en cada pasada.

## Foco de la revisión

- Un vecino que toca varias piezas, o que es otra máquina grande: un solo envío y ninguna vuelta infinita.
- Un chunk con parte de la máquina que se descarga a mitad de una operación o de un envío.
- Dos controladores que comparten sitio: nunca los dos enteros, y al romper uno el otro se monta.
- Una rotura que la base rechaza: la pieza vuelve y la máquina también.
- Quien puede romper una carcasa ajena puede parar la máquina: solo su dueño o alguien de su confianza.

## Tareas

### 1. El patrón

Archivos: `multiblock/Pattern.java`, `multiblock/Body.java` (nuevos); prueba `PatternTest`.

**Produce:**
```java
/** Las casillas respecto al controlador, mirando su frente: x a la derecha, y arriba, z hacia el fondo. */
public record Pattern(int width, int height, int depth, Map<Cell, String> pieces) {
    public record Cell(int x, int y, int z) {}
    /** null si no vale: capas o filas desiguales, más de 7, letra sin pieza, o no hay una sola C abajo y en la fila del frente. */
    public static Pattern parse(List<List<String>> layers, Map<Character, String> pieces);
    /** Cada casilla en el mundo con el id que toca, sin el controlador. {@code front}: 0 a 3, en el orden de Faces. */
    public Map<BlockPos, String> at(BlockPos controller, int front);
    /** Las posiciones de fuera que tocan esa cara del conjunto, una vez cada una. */
    public List<BlockPos> outside(BlockPos controller, int front, int face);
}
/** @param batch operaciones por tanda sin mejoras */
public record Body(Pattern pattern, int batch, boolean hidePieces) {}
```

- [ ] Pruebas que fallan. Con `["#C#","###","###"]` tres veces: 26 piezas. Con el controlador en (0, 64, 0) y frente al norte, el cuerpo
  va de z 0 a z 2 y de x −1 a x 1; al sur, de z −2 a z 0; al este, de x −2 a x 0; al oeste, de x 0 a x 2. `outside` da 9 por cara en ese
  cubo, y en 5 × 2 × 3: 10 al frente y al fondo, 6 a los lados y 15 arriba y abajo.
- [ ] Un espacio es un hueco: no es pieza, y su vecino de fuera cuenta en la cara que lo mira. Un patrón asimétrico sale igual girado, no
  reflejado: su esquina derecha sigue a la derecha de quien mira el frente en las cuatro orientaciones.
- [ ] Cada motivo de `parse` a null, con un caso. Suite en verde. Commit.

### 2. Los dos `type` en `blocks/`

Archivos: `block/BlockDef.java`, `block/BlockFile.java`, `block/BlockLook.java`, `block/BlockRegistry.java`, `multiblock/FrameType.java`
(nuevo), `UtilitiesPlugin.java`; pruebas `BlockFileTest`, `BlockRegistryTest`, `BaseBlocksTest`.

**Produce:**
```java
// BlockDef gana `Body body`, null en los demás; entra en restart()
// BlockLook gana `String whole` (null si no hay): el conjunto parado. modelOn es el conjunto en marcha y model, el controlador suelto.
//   Se conserva el constructor de tres
// YAML: model_whole; en el jar, el arte <id>, <id>_whole y <id>_on
public final class FrameType implements DeviceType {}   // BARRIER, plainDrop, sin energía ni tick, displayScale 1.0
```

- [ ] Pruebas que fallan. `type: frame` carga con `tier` y `craft`. `type: multiblock` admite todo lo de `machine` (`slots`, `fluids`, `pick`,
  `ticks`, `energy`, `recipes`, `import`) más `operations` (1 a 64), `pattern`, `pieces`, `hide-pieces` y `from` (lista de ids). Motivos de
  rechazo: `operations`, `pattern`, `pieces`, `hide-pieces` y `from`.
- [ ] `recipeSection` da su `machines.<id>`, con `from`. Un patrón cambiado con la máquina colocada pide reinicio.
- [ ] Sin arte propio: la carcasa, el modelo de `frame_industrial` hasta T3 y el de `frame_quantum` después; el controlador, el genérico de
  máquina y `whole` null.
- [ ] Suite en verde. Commit.

### 3. El índice sabe de conjuntos

Archivos: `device/ChunkIndex.java`, `device/Device.java`, `device/DeviceService.java`, `device/DeviceListener.java`,
`api/DeviceState.java`, `lang/` ×3; pruebas `ChunkIndexTest`, `DeviceServiceTest`, `LangKeysTest`.

**Produce:**
```java
// ChunkIndex
public void claim(Device controller, Set<BlockPos> pieces, List<List<BlockPos>> outside);   // sustituye lo anterior
public void release(Device controller);
public Optional<Device> whole(BlockPos p);              // el controlador de una pieza montada; si no, at(p)
public List<BlockPos> outside(Device d, int face);      // el vecino de siempre si no está montada
public List<Device> around(Device d, int face);         // whole() de outside(), sin repetir y sin ella misma
// Device, sin guardar en la base
public enum Standing { SINGLE, WAITING, INCOMPLETE, WHOLE }
public Standing standing;                               // SINGLE; WAITING al nacer si su tipo tiene cuerpo
// DeviceService
public interface Presence {
    void arrived(Device d);                              // confirmada, cargada, o su rotura falló; también en PAUSED y ERROR
    void left(Device d);                                 // empieza su rotura, evict, remove o su chunk se va
    void ready(ChunkKey k);  void gone(ChunkKey k);      // filas aplicadas / chunk descargado
    void placed(Player p, Device d);                     // después de arrived, solo al colocarla
}
public void presence(Presence p);
// DeviceState.INCOMPLETE, al final
```

- [ ] Pruebas que fallan del índice: `whole` de una pieza reclamada, de una suelta y de aire; quitar el controlador del índice suelta sus
  piezas; `around` con el mismo vecino en tres posiciones da uno; `at` no cambia nunca.
- [ ] Pruebas del servicio: el orden de cada aviso; `ready` llega después de activar todas las filas, también con un chunk vacío y con uno
  recién generado (`ChunkLoadEvent` nuevo); al descargar, `left` de cada uno y luego `gone`; una rotura cancelada por un plugin no avisa,
  una que falla en la base da `left` y `arrived`; pausar no avisa.
- [ ] Suite en verde. Commit.

### 4. Montar y desmontar

Archivos: `multiblock/Multiblocks.java` (nuevo), `world/Front.java`, `device/DeviceService.java`, `UtilitiesPlugin.java`; prueba
`MultiblocksTest`.

**Consume:** `Pattern` (1), `Presence`, `claim` y `Standing` (3).
**Produce:**
```java
public final class Multiblocks implements DeviceService.Presence {
    public enum Need { MISSING, BLOCKED, FOREIGN }       // falta; hay otra cosa; hay una pieza que no puede usar
    /** Lo que la máquina hace al cambiar: red de energía, modelos, sonido. */
    public interface Effects { void formed(Device controller, Set<BlockPos> pieces, boolean now); void broken(Device controller, Set<BlockPos> pieces); void waiting(Device controller); }
    public Multiblocks(ChunkIndex index, Executor main, BiPredicate<Device, Device> mutual, Predicate<BlockPos> free, Effects effects);
    /** Qué falta y dónde; vacío si está entera. */
    public Map<BlockPos, Need> missing(Device controller);
    public Map<String, Integer> missingPieces(Device controller);   // por id de carcasa, para el menú
    public void sweep();                                 // vuelve a mirar todos los controladores cargados
}
// Front
/** El frente de un controlador: la cara que mira a quien lo pone. Solo N, S, E, W. */
public static int facing(float yaw);
```

Reglas: `WHOLE` si cada casilla tiene la pieza de su id, `arrived`, con `mutual` y sin otro dueño; `WAITING` si alguna casilla está en un
chunk que no está listo y ninguna de las listas falla; `INCOMPLETE` en lo demás. Al pasar a `WHOLE` se reclama y se escriben `whole` y
`of`; a `INCOMPLETE`, se sueltan y se borran; a `WAITING`, se conserva lo escrito y no se dibuja nada. `now` es falso al cargar, para no
repetir el sonido.

- [ ] Pruebas que fallan: montar con las piezas en tres órdenes, y con el controlador al final; quitar cada una de las 26 desmonta y
  reponerla monta; una carcasa de otro nivel no vale; una de otro dueño, solo con confianza en los dos sentidos.
- [ ] Dos controladores que comparten una columna: se monta el primero y, al romperlo, el segundo en la vuelta siguiente.
- [ ] Cuatro chunks: cargar en cualquier orden acaba en `WHOLE` con un solo `formed` y ningún `broken`; descargar uno da `WAITING` y al
  volver `WHOLE` sin redibujar.
- [ ] Una pieza con `of` cuyo controlador no aparece al estar listo su chunk vuelve a verse. Un controlador con `whole` al que le falta una
  pieza al cargar queda `INCOMPLETE`.
- [ ] Cargar 45 piezas hace una comprobación. `sweep` cada 100 ticks como tarea de sistema: recoge un cambio de confianza o de acceso.
- [ ] `facing`: mirar al sur (0) da norte, y mirar al este (−90), oeste. Se fija al colocar, también un ítem ligado.
- [ ] Suite en verde. Commit.

### 5. La máquina con cuerpo

Archivos: `machine/MachineType.java`, `UtilitiesPlugin.java`; pruebas `MachineTypeTest`, `MultiblockMachineTest` (nueva).

**Produce:** `MachineType` con un último parámetro `Body body` (null en las de hoy) y `public Body body()`. Con cuerpo, `carrier()` es
`BARRIER`.

- [ ] Pruebas que fallan: con `batch` 16 y 40 ítems hace 16, 16 y 8; con dos de paralelo, 40 de una vez; con sitio en la salida para 5,
  hace 5; `INCOMPLETE` y `WAITING` no gastan ni avanzan, y la operación sigue por el mismo tick al volver a `WHOLE`.
- [ ] Estados: `INCOMPLETE` se ve como tal; `WAITING`, como `OFF`; una en `PAUSED` no cambia.
- [ ] Incompleta no empuja nada a sus vecinos. Su menú deja meter y sacar.
- [ ] `fitting` por mitades: el mismo resultado que contando de uno en uno con 1 a 128 operaciones, y como mucho 8 simulaciones.
- [ ] Suite en verde sin tocar las pruebas viejas. Commit.

### 6. Vecinos, energía y clics

Archivos: `machine/ItemPusher.java`, `gui/FacesMenu.java`, `gui/SorterMenu.java`, `gui/DeviceMenu.java`, `energy/EnergyService.java`,
`energy/CableDisplays.java`, `energy/EnergyMeter.java`, `device/DeviceListener.java`, `command/RpguAdminCommands.java`,
`UtilitiesPlugin.java`; pruebas `ItemPusherTest`, `EnergyServiceTest`, `DeviceListenerTest`, `FacesMenuTest`.

**Consume:** `around`, `outside` y `whole` (3), `Effects` (4).
**Produce:** `EnergyService.extent(Device d, Set<BlockPos> pieces)`: las posiciones donde también está; vacío = solo la suya. Se conserva al
pausar y se olvida al salir del juego.

- [ ] Pruebas que fallan del paso de cosas: una pequeña pegada a una esquina mete en la grande por la cara que toca; la grande saca por
  esa cara a tres vecinas distintas, una vez a cada una; dos grandes pegadas, un solo envío por pasada; un destino `INCOMPLETE` o
  `WAITING` no recibe; el orden de reparto con una sola vecina es el de hoy.
- [ ] De la energía: un cable en cualquier pieza la carga; con tres cables de dos redes recibe como mucho su transferencia; en los
  informes cuenta una vez; desmontarla corta la red en esa vuelta; un cambio de acceso rehace todas sus uniones; pausar y reanudar la
  deja como estaba.
- [ ] Los cables sacan brazo hacia una pieza montada y lo quitan al desmontarla.
- [ ] Clic derecho en una pieza montada abre el menú del controlador, con el permiso del controlador; en una suelta, el de siempre.
- [ ] Romper es siempre la pieza tocada; el controlador, solo agachándose: de pie sale el aviso y no se rompe nada. La distancia del menú se mide a la pieza más cercana.
- [ ] `FacesMenu` y el clasificador enseñan el primer vecino de cada lado. El medidor y `/rpgu energy` leen el conjunto.
- [ ] Suite en verde. Commit.

### 7. Lo que se ve: modelo grande, plano y fantasma

Archivos: `device/DeviceDisplays.java`, `multiblock/Ghost.java`, `multiblock/BukkitGhost.java` (nuevos), `gui/MachineMenu.java`,
`UtilitiesPlugin.java`, `lang/` ×3; pruebas `DeviceDisplaysTest`, `GhostTest`, `MachineMenuTest`.

**Produce:**
```java
// DeviceDisplays: con data["of"] no hay display; con data["whole"], modelo whole/modelOn y
//   escala = 1.002 × max(ancho, alto, fondo) / 3, desplazamiento local (0, (alto − 1) / 2, (fondo − 1) / 2)
//   y setDisplayWidth/Height que cubran el conjunto. ensureOne corrige lo que quedó de más o de menos tras una caída.
public interface GhostView { Object show(Player p, BlockPos at, String piece, boolean blocked); void hide(Object shown); }
/** Un minuto por jugador; se refresca al cambiar lo que falta y se quita al completarla, al salir y al cambiar de mundo. */
public final class Ghost { public void show(Player p, Device controller); public void changed(Device controller); public void tick(); public void forget(UUID player); }
```

El modelo grande se hace en la caja de −16 a 32 de un modelo de ítem (tres bloques), centrado; la medida mayor la llena. Un ítem expuesto
se ve girado 180° respecto a su entidad, así que el fondo del cuerpo queda hacia donde mira ella.

- [ ] Pruebas que fallan de los displays: al montar desaparecen los de las piezas y el del controlador cambia modelo, escala y
  desplazamiento; al desmontar vuelven; una máquina de un bloque queda exactamente como hoy; una caída entre guardar la base y el mundo se
  corrige al cargar, en los dos sentidos.
- [ ] Del fantasma: solo para quien lo pidió; una pieza a media escala donde falta y un cristal rojo con contorno donde estorba algo; se
  va al minuto; al poner una pieza desaparece la suya; no se guarda con el mundo; con una máquina descargada, se quita.
- [ ] Al colocar el controlador sale solo. Menú: casilla 48, «Plano», con lo que falta de cada carcasa, lo que estorba o «parte en un
  chunk sin cargar»; un clic cierra el menú y lo enseña. Solo en las que tienen cuerpo.
- [ ] Sonido y partículas al completarla, una vez. Suite en verde. Commit.

### 8. Recetas heredadas

Archivos: `recipe/RecipesConfig.java`, `UtilitiesPlugin.java`; prueba `RecipesConfigTest`.

- [ ] Pruebas que fallan: `from: [a, b]` copia las de `a` y `b` con id `<máquina>/<nombre>`, su nivel, sus ticks y su RE; las propias de `a`
  salen en el recetario y las que `a` importa siguen sin salir; se aplica después de los `import`, sin importar el orden de los archivos.
- [ ] Una copia que no cabe (más ingredientes que ranuras, más fluido que depósito) se salta sin aviso, como en `import`. Un id que no es
  una máquina registrada da el problema `from` y las demás siguen; heredar de sí misma, también. Lo que la otra hereda no se copia: una
  sola vuelta, sin cadenas.
- [ ] Con los mismos ingredientes que una propia, quedan las dos, la propia primero, y el reloj elige.
- [ ] `/rpgu reload` las actualiza cuando cambia la máquina de origen. Suite en verde. Commit.

### 9. El horno industrial y el primer banco

Archivos: `utilities-machines/…/blocks/{frame_industrial,furnace_industrial}.yml`, sus modelos, fondo y textos,
`utilities/art/fase4e/` (nuevo), `utilities/art/fase3/fondos.py`; pruebas `MachinesYmlTest`, `MachinesPackTest`.

| Id | Cifras |
|---|---|
| `frame_industrial` | T3; mesa T3: `casing_advanced` 1, `plate_industrial` 4, `alloy_reinforced` 2 → 4 |
| `furnace_industrial` | T3; 3 × 3 × 3; `operations` 32; ranuras 6 y 6; ticks y RE, los heredados; `from: [furnace_electric]`; mesa T3: `casing_advanced` 4, `coil` 8, `alloy_reinforced` 4, `processor` 2, `crystal_energy` 1 |

- [ ] Pruebas que fallan: los dos cargan sin avisos; se fabrican desde cero; hace todo lo del horno eléctrico al mismo coste; su consumo sin
  mejoras cabe en la transferencia de su nivel; tiene sus tres modelos y su fondo.
- [ ] Arte: carcasa, controlador suelto, conjunto parado y en marcha. Se miran por los cuatro lados y desde arriba, y ningún cubo se sale
  de la caja. Vistas previas a Sack; no frenan el banco.
- [ ] Banco nuevo, copia del de la 4D-2: `E:\Dev\scratchpad\utilities-qa-4e-20261225`, Paper 26.1.2-74, puertos 25745 a 25748. Con bots:
  montar, usar, romper y reponer a mitad contando ítems y RE; las cuatro orientaciones; entre cuatro chunks con uno descargado; dos
  dueños con y sin confianza; pistón y explosión; diez `docker kill` montando, rompiendo y trabajando.
- [ ] Lo que falle se arregla con su prueba antes de seguir. Commit.

### 10. Las otras tres

Archivos: `utilities-machines/…/blocks/{frame_quantum,multiblock_refinery,multiblock_processor,multiblock_assembler}.yml`, arte, fondos y
textos; pruebas `MachinesYmlTest`, `MachinesPackTest`.

| Id | Cifras |
|---|---|
| `frame_quantum` | T4; mesa T4: `casing_advanced` 1, `material_dense` 2, `alloy_reinforced` 2 → 4 |
| `multiblock_refinery` | 3 × 5 × 3; `operations` 16; ranuras 1 y 6; dos depósitos de entrada y dos de salida de 64 000. `crude_oil` 1 000 → `fuel` 1 000 y 1 `graphite`, 200 t y 16 000 RE; `from: [distiller]`. Mesa T4: `casing_advanced` 2, `material_dense` 4, `core_advanced` 1, `circuit_quantum` 2, `BUCKET` 4 |
| `multiblock_processor` | 5 × 3 × 3; `operations` 16; ranuras 6 y 6; un depósito de entrada de 128 000. `RAW_IRON`, `RAW_GOLD` o `RAW_COPPER` + `distilled_water` 2 000 → 3 lingotes y 1 más con 0,5, 300 t y 20 000 RE; `from: [enricher]`. Mesa T4: `casing_advanced` 2, `material_dense` 4, `core_advanced` 2, `motor` 8, `processor_quantum` 1 |
| `multiblock_assembler` | 5 × 2 × 3; `operations` 8; ranuras 6 y 6, cada ingrediente en la suya; `from: [assembler]`, y `core_advanced` y `component_dimensional` con los ingredientes de `recipes.yml`, 600 t y 100 000 RE. Mesa T4: `casing_advanced` 2, `core_advanced` 2, `processor_quantum` 2, `piston_industrial` 8, `component_dimensional` 1 |

- [ ] Pruebas que fallan: son 41 máquinas y dos carcasas; ninguna cadena pasa de 4 por mineral; por carbón, la cadena con la refinería da
  menos RE que con la refinadora y más que quemarlo (38 000 frente a 42 000 y 32 000); la refinería no gasta
  menos que refinar ese crudo y sacar aparte el grafito (8 000 + 8 000); el procesador no gasta menos que la enriquecedora
  más el horno; las dos piezas T4 cuestan lo mismo que en la mesa; todas se fabrican desde cero.
- [ ] Arte: carcasa y nueve modelos con su silueta (torre, línea con rodillos, mesa con brazos), y tres fondos. Vistas previas a Sack.
- [ ] Suite en verde. Commit.

### 11. Banco completo, cliente y cierre

- [ ] Con bots, las cuatro de principio a fin, y la refinería dando agua destilada al procesador pegado.
- [ ] Actualizar un mundo de la 4D-2: nada colocado se pierde ni cambia.
- [ ] WorldEdit: borrar una pieza y recargar deja la máquina incompleta con todo dentro.
- [ ] Rendimiento, 60 s por tramo: 20 montadas trabajando, unas 740 piezas. El MSPT no sube más de 2 ms, y montar la de 44 piezas no pasa
  de 5 ms en su tick.
- [ ] Una revisión de todo el conjunto con ojos nuevos, y una sola tanda de arreglos, cada uno con su prueba.
- [ ] Cliente 26.3, si el Minecraft de Sack está libre y da permiso: fantasma, montar, los cuatro conjuntos en las cuatro orientaciones y
  mirando sus extremos, de noche, menús y plano.
- [ ] `QA.md`, `BALANCE.md`, `FEATURES.md`, `SECURITY.md`, `ARCHITECTURE.md`, `CHANGELOG.md` y `DEVELOPMENT_STATUS.md`. Commit y push.
