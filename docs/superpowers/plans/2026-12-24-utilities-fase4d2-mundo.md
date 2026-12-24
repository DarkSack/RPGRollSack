# Utilities 4D-2 · Las ocho máquinas que tocan el mundo — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** minero, colocador, usuario mecánico, pescador, recolector de objetos, recolector de experiencia, alimentador y
detector, sin romper lo ajeno, duplicar nada ni frenar el servidor.

**Arquitectura:** las cuatro que trabajan hacia delante son un `ItemWork` más (`FrontWork`) sobre el motor de la 4D-1, que ya pone
tiempo, energía, mejoras y guardado. Las cuatro de zona comparten un tipo nuevo (`ZoneType`) que pregunta a un `ZoneWork`. El
mundo se ve por interfaces, como en la bomba. Lo recogido del suelo deja su UUID en `u_absorbed`, en la misma transacción que
el contenido de la máquina.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks`, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-24-utilities-fase4d-design.md` (5.2, 5.4, 6 a 9). Base: 33b0c505.

## Reglas

- Solo `utilities/`, `utilities-machines/` y `docs/`. Nada de `common/`, `recipes/` ni `machines/`. Una sola tabla nueva.
- `…utilities.api` no cambia.
- Solo API pública de Paper. Todo lo que toque un bloque, una entidad o un `ItemStack` real pasa por una interfaz.
- Con el dueño desconectado, `LOCKED`. Permiso por `Protection` en el bloque afectado, 16 negativas por pasada como mucho. Solo
  chunks cargados.
- Zona: cubo de `radius` 1 a 16, cada 20 ticks. Mejoras de velocidad y eficiencia, menos el detector; la de paralelo
  no entra.
- Ninguna acción cuesta menos RE que la receta equivalente que ya existe.
- Textos en es, en y pt_BR. Cada menú, con fondo dibujado.
- Pruebas: `./gradlew :utilities:test :utilities-machines:test`. Partida: 944 y 30 en verde.

## Comprobado antes de planificar (banco, Paper 26.1.2-74, 2026-12-24)

- `TARGET` con `power=15` puesta sobre un `TARGET` que ya estaba la mantiene con cambios en los vecinos y tras reiniciar, y
  enciende redstone y lámparas al cambiar. **El plan alternativo del bloque de redstone no hace falta.**

Sin probar todavía; se comprueba al llegar a su tarea:
- Al crear un `TARGET` ya con potencia, el juego la borraría: por si acaso se pone vacío y después se enciende (tarea 7).
- Un orbe valdría `getExperience() × getCount()`, porque los iguales se juntan en uno: se cuenta con orbes fusionados (tarea 6).

## Decisiones tomadas al planificar

1. **`u_absorbed` no se vacía al cerrar limpio** (el diseño decía que sí): Paper guarda los mundos después de apagar los
   plugins, y un corte ahí duplicaría. Lo de esta sesión se olvida a la hora; lo de sesiones anteriores, a los 30 días.
2. **Pilas y orbes que se fusionan en el suelo.** Si B entra en A después del guardado del mundo y A se recoge, tras una caída
   volvería B. A lleva apuntados los UUID que se tragó y se guardan todos.
3. **Parada por redstone = `OFF`, nunca `PAUSED`:** `PAUSED` es la pausa de un administrador y el planificador no la reanuda.
4. **El minero no toca ningún bloque con datos propios** (`TileState`), como la Cantera: cofres, colmenas, generadores, carteles.
5. **El colocador no pone bloques de dos partes** (puertas, camas, plantas altas) ni algo sólido donde haya un ser vivo.
6. **El frente del modelo mira al sur** (+Z) y el display gira con `setRotation`, como los muebles.
7. **El depósito del recolector de experiencia es de papel `BUFFER`,** en el índice 2: así entra y sale por el menú y por las
   caras.
8. Las cifras de los tipos nuevos cambian al reiniciar, como las demás.
9. **El detector no lleva mejoras:** gasta 20 RE por segundo y no tiene nada que acelerar. Es un `DeviceType` sin inventario,
   con su propio menú.
10. **Sin permiso en todo lo que podría tocar, el estado es `LOCKED`,** como con el dueño fuera: «Sin materia prima» mandaría a
    buscar el fallo donde no está.

## Foco de la revisión

- Una pila o un orbe fusionado justo antes de una caída: ni duplicado ni perdido.
- Un ítem que el dueño no puede coger, en medio de otros que sí: no bloquea a los demás ni pregunta sin parar.
- Una máquina propia delante del minero: `DeviceListener` la rompería a nombre del dueño; no llega a lanzarse el evento.
- Un plugin que cancela la rotura o la colocación en el último momento: nada gastado, nada roto, y no se reintenta cada tick.
- El detector pausado por un administrador, o con el dueño que se va: no se queda dando señal.

## Tareas

### 1. Los tipos nuevos en `blocks/`

Archivos: `block/WorldSpec.java`, `block/LootTable.java` (nuevos), `block/BlockDef.java`, `block/BlockFile.java`,
`block/BlockLook.java`; pruebas `BlockFileTest`, `LootTableTest`.

**Produce:**
```java
public record WorldSpec(int radius, int ticks, long energy, int rate, String tool, Set<String> deny, Set<String> actions,
                        int minWater, LootTable loot, int maxAnimals, boolean experience, boolean foreignItems) {}
/** chances y listas con pesos; roll y pick en [0, 1). */
public record LootTable(double junk, double treasure, Map<String, Integer> fish, Map<String, Integer> junkItems,
                        Map<String, Integer> treasureItems) {
    public String draw(double roll, double pick);
}
// BlockDef gana `WorldSpec world`, null en los demás; entra en restart() y en scaled(energy, time, buffer)
```

- [ ] Pruebas que fallan. Cada tipo con lo mínimo carga; cada campo fuera de rango da como motivo su nombre:

| `type` | Ranuras (entradas, salidas) | Campos |
|---|---|---|
| `miner` | 0, 1–6 | `ticks`, `energy`, `tool` (herramienta, `IRON_PICKAXE`), `deny` (materiales) |
| `placer` | 1–6, 0 | `ticks`, `energy`, `deny` |
| `user` | 1–6, 1–6 | `ticks`, `energy`, `actions` (de la lista; todas si falta), `foreign-items` |
| `fisher` | 0, 1–6 | `ticks`, `energy`, `min-water` (1–64, 12), `loot` |
| `collector` | `items`: 0, 1–6 · `experience`: 0, 0 | `collects`, `radius`, `energy`, `rate` (1–64, 16); con `experience`, un depósito |
| `feeder` | 1–6, 0 | `radius`, `energy`, `rate`, `max-animals` (1–256, 24) |
| `detector` | 0, 0 | `radius`, `energy` |

  `slots` con un número distinto de cero donde la tabla pone 0 es motivo `slots`. `energy` va hasta 1/20 del búfer por tick, o
  por acción en las de zona. Un material de `loot` o `deny` que esta versión no tenga se salta con aviso, como en `fuels`; una
  lista de `loot` vacía es motivo `loot`.
- [ ] `LootTable`: 0,05 → basura, 0,12 → tesoro y 0,5 → pescado, con 0,10 y 0,05 de probabilidad; los pesos reparten bien en 0
  y en 0,999.
- [ ] `BlockLook.generic` usa el arte `machine_generic` para los siete. Suite en verde. Commit.

### 2. Lo recogido no vuelve al suelo: `u_absorbed`

Archivos: `device/Absorbed.java` (nuevo), `storage/CoreMigrations.java`, `device/DeviceRow.java`, `device/Device.java`,
`device/DeviceRepository.java`, `device/DeviceService.java`, `UtilitiesPlugin.java`; pruebas `AbsorbedTest`,
`DeviceRepositoryTest`, `DeviceServiceTest`, `MigrationRunnerTest`.

**Produce:**
```java
// migración 3: u_absorbed(entity PRIMARY KEY, at BIGINT NOT NULL)
// DeviceRow gana `List<UUID> absorbed` (vacía en los constructores de hoy)
// Device: public void absorbed(Collection<UUID> entities)   — lo marca sucio; la fila siguiente se los lleva
// DeviceService: public void saveAbsorbed()                 — un solo lote con los que tengan algo que apuntar
public final class Absorbed implements Listener {
    static final long SESSION_MS = 3_600_000L, OLD_MS = 30L * 86_400_000L;
    static boolean expired(long at, long sessionStart, long now);
    public boolean contains(UUID entity);
    public static List<UUID> of(Entity e);                    // el suyo y los que se tragó
}
```

- [ ] Pruebas de la base que fallan: guardar un dispositivo con absorbidos escribe contenido y UUID en la misma transacción; si
  falla una de las dos cosas no queda ninguna, y el siguiente guardado los lleva; `saveBatch`, `toItemForm` (romperla con algo
  recién recogido) y la descarga del chunk los llevan todos; repetir un UUID no falla; dos filas pendientes del mismo
  dispositivo suman sus listas; actualizar desde la versión 2 conserva todo.
- [ ] Pruebas de caducidad: `expired(ahora − 2 h, inicio = ahora − 3 h, ahora)` sí; con inicio = ahora − 1 h, no; a los 31 días, sí.
- [ ] La lista se lee entera al arrancar. `EntitiesLoadEvent` en LOWEST, y un repaso de lo ya cargado en `ServerLoadEvent`, borran
  las entidades apuntadas; las caducadas se quitan cada 10 minutos.
- [ ] `ItemMergeEvent` y `ExperienceOrbMergeEvent` en MONITOR apuntan en el PDC del que queda (`rpgroll_utilities:merged`) el UUID
  del que desaparece y los que este traía. Una fusión parcial, con el otro aún vivo, no se apunta: se borraría al recargar.
- [ ] Tarea de sistema `absorbed`, cada 20 ticks: `saveAbsorbed()`. Suite en verde. Commit.

### 3. Frente, redstone y acceso al mundo

Archivos: `world/WorldAccess.java`, `world/FrontWorld.java`, `world/FrontWork.java`, `world/Front.java`, `world/Redstone.java`
(nuevos), `machine/WorkMachine.java`, `machine/ItemMachineType.java`, `device/DeviceDisplays.java`, `device/DeviceService.java`,
`gui/MachineMenu.java`, `UtilitiesPlugin.java`, `lang/` ×3; pruebas `FrontTest`, `FrontWorkTest`, `DeviceDisplaysTest`,
`DeviceServiceTest`, `MachineMenuTest`.

**Consume:** `ItemWork`, `ItemMachineType` (4D-1) y `WorldSpec` (1).
**Produce:**
```java
public interface WorldAccess {
    long now();                                          // tick del servidor
    boolean loaded(BlockPos p);
    boolean online(UUID owner);
    boolean powered(BlockPos p);
    boolean mayBreak(UUID owner, BlockPos p);
    boolean mayPlace(UUID owner, BlockPos p, ItemStack item);
}
public final class Front {                               // data["front"], en el orden de Faces; NORTH si falta
    public static int of(float yaw, float pitch);        // arriba o abajo desde 50 grados
    public static int face(DeviceView d);
    public static void set(DeviceView d, int face);
    static float yaw(int face);                          // S 0, W 90, N 180, E 270
    static float pitch(int face);                        // UP −90, DOWN 90
}
public enum Redstone { ALWAYS, POWERED, UNPOWERED; public static Redstone of(DeviceView d); public static void cycle(DeviceView d); }
/** Dueño, redstone, chunk y permiso; la subclase dice qué hacer en ese bloque. */
public abstract class FrontWork implements ItemWork {
    protected FrontWork(BlockDef def, FrontWorld world);
    protected abstract Step work(DeviceView d, BlockPos at);
    protected abstract boolean allowed(DeviceView d, BlockPos at);
    protected final boolean ask(DeviceView d, BlockPos at);   // la de verdad, justo antes de actuar
}
// WorkMachine: inputSlots() admite 0; default boolean front(), redstone() → false
// ItemWork: default boolean front() → false
```

- [ ] Pruebas que fallan: 45° de giro y 0 de inclinación, −60 y 60, y los cuatro puntos cardinales; sin dueño, `LOCKED`; en
  `POWERED` sin señal, `OFF`, y sigue en el planificador; chunk vecino sin cargar, `NO_INPUT` sin leerlo; un permiso concedido
  vale 100 ticks y uno negado 200, y `ask` pregunta siempre; una negativa en `ask` no gasta ni toca nada, deja `LOCKED`
  y no repite hasta pasados los 200.
- [ ] `front` se fija al colocar, también al volver a colocar un ítem ligado. El display gira al crearse, al cargar el chunk y al
  cambiar el frente; los que no tienen frente quedan como hoy.
- [ ] `MachineMenu`: botón de frente en la casilla 48 (recorre las seis caras) y de redstone en la 50, solo en las que los
  tienen.
- [ ] Suite en verde sin tocar lo que esperan las pruebas viejas. Commit.

### 4. Minero y colocador

Archivos: `world/MinerWork.java`, `world/PlacerWork.java`, `world/BukkitFrontWorld.java` (nuevos), `world/FrontWorld.java`,
`UtilitiesPlugin.java`; pruebas `MinerWorkTest`, `PlacerWorkTest`.

**Produce en `FrontWorld`:**
```java
enum Kind { EMPTY, BLOCK, SPECIAL }                      // SPECIAL: TileState, irrompible o líquido
Kind kind(BlockPos p);
String material(BlockPos p);
List<ItemStack> drops(UUID owner, BlockPos p, ItemStack tool);
List<ItemStack> breakBlock(UUID owner, BlockPos p, ItemStack tool);   // lo que cayó de más; null si lo cancelaron
void spill(BlockPos p, List<ItemStack> left);
boolean fits(BlockPos p, String material);               // hueco, Block.canPlace, sin dos partes ni seres vivos
boolean place(UUID owner, BlockPos p, BlockPos against, ItemStack item);
```

- [ ] Pruebas del minero que fallan: rompe y guarda; con la salida llena no rompe y da `OUTPUT_FULL`; aire, líquido, `deny`,
  `SPECIAL` y un dispositivo del `ChunkIndex` dan `NO_INPUT` sin lanzar nada; si lo cancelan no rompe ni guarda, deja `LOCKED` y
  espera 200 ticks; lo que otro plugin suelta de más entra, y lo que no cabe cae ahí; cambiar el bloque a mitad pone el progreso a cero.
- [ ] `breakBlock`: `MachineBreakEvent(block, dueño, herramienta, -1)`, `isDropItems`, `setType(AIR, true)` y captura de
  `ItemSpawnEvent` a menos de dos bloques, como `AreaWorker.breakAs`. El orden es: sortear lo que suelta, ver que cabe,
  preguntar, romper.
- [ ] Pruebas del colocador que fallan: pone el primero que se pueda y gasta uno; los demás no frenan; un ítem con nombre, uno
  nuestro, una cabeza, un cofre o una puerta no entran; sin hueco, `OUTPUT_FULL`; cancelado, nada gastado.
- [ ] `place`: guarda el `BlockState`, pone el bloque, lanza `BlockPlaceEvent` del dueño y, si se cancela, lo restaura con
  `update(true, false)`. Suite en verde. Commit.

### 5. Usuario mecánico y pescador

Archivos: `world/UserWork.java`, `world/BlockActions.java`, `world/FisherWork.java`, `world/WaterBody.java` (nuevos),
`world/FrontWorld.java`, `world/BukkitFrontWorld.java`, `UtilitiesPlugin.java`; pruebas `BlockActionsTest`, `UserWorkTest`,
`FisherWorkTest`, `WaterBodyTest`.

**Produce:**
```java
public final class BlockActions {
    public static final Set<String> NAMES = Set.of("bone_meal", "till", "path", "strip", "scrape", "wax", "harvest_hive");
    enum Cost { ITEM, DAMAGE }
    record Action(String name, String to, Cost cost, String extra, int extraAmount) {}   // to null: no cambia de material
    /** Qué hace ese ítem en ese bloque, o null. */
    static Action find(String item, String block, boolean airAbove, int honey, Predicate<String> exists, Set<String> allowed);
}
public final class WaterBody {
    /** Fuentes unidas a start por sus caras, a cinco bloques como mucho; para al llegar a enough. */
    static int count(BlockPos start, int enough, Predicate<BlockPos> source);
}
```

- [ ] Tabla que falla primero: azada en hierba con aire encima → `FARMLAND`, y sin aire, nada; azada en tierra gruesa → `DIRT`; en
  tierra con raíces → `DIRT` y una raíz colgante; pala → `DIRT_PATH`; hacha en `OAK_LOG` → `STRIPPED_OAK_LOG`, en
  `WAXED_COPPER_BLOCK` → `COPPER_BLOCK` y en `OXIDIZED_COPPER` → `WEATHERED_COPPER`; panal en `COPPER_BLOCK` → encerado; tijeras
  con miel 5 → 3 panales, y con 4, nada; botella con miel 5 → una de miel. Una puerta de cobre o un cofre de cobre, nada.
- [ ] Pruebas del usuario: gasta un ítem o un uso; Irrompibilidad cuenta como en la mano; a un uso de romperse se para
  (`NO_INPUT`); lo que sale tiene que caber antes de actuar; polvo de hueso que no hace nada no se gasta;
  `foreign-items: false` rechaza herramientas con datos de otro plugin.
- [ ] El bloque nuevo conserva giro y forma, y pasa por `EntityChangeBlockEvent` del dueño; el polvo de hueso, por
  `Block.applyBoneMeal`. Las entidades no se tocan.
- [ ] Pruebas del pescador: con 11 fuentes, `NO_INPUT`, y con 12 pesca; un estanque de 30 deja de contar en 12; nunca lee un chunk
  sin cargar; cuenta el agua cada 200 ticks; sin una casilla de salida vacía no empieza (`OUTPUT_FULL`); sale lo que dice
  `LootTable`.
- [ ] Suite en verde. Commit.

### 6. Máquinas de zona y recolectores

Archivos: `world/ZoneType.java`, `world/ZoneWork.java`, `world/ZoneWorld.java`, `world/BukkitZoneWorld.java`,
`world/ItemCollector.java`, `world/OrbCollector.java`, `gui/FilterMenu.java` (nuevos), `gui/MachineMenu.java`,
`gui/FluidIcons.java`, `UtilitiesPlugin.java`, `lang/` ×3; pruebas `ZoneTypeTest`, `ItemCollectorTest`, `OrbCollectorTest`,
`FilterMenuTest`.

**Consume:** `Device.absorbed` y `Absorbed.of` (2), `Redstone` y `WorldAccess` (3), `Samples` (4D-1) con la clave `filter`.
**Produce:**
```java
/** tickInterval 20. Cobra energy por cada cosa hecha; velocidad sube rate. */
public final class ZoneType implements WorkMachine { }
public interface ZoneWork {
    /** Hace hasta max y dice cuántas; con cero, por qué. */
    record Pass(int done, DeviceState stop) {}
    Pass pass(DeviceView d, int max);
}
public interface ZoneWorld extends WorldAccess {
    record Loose(UUID id, BlockPos at, ItemStack stack, int delay, int age, UUID owner, UUID thrower, boolean mobPickup,
                 boolean foreign, boolean forever, List<UUID> all) {}
    record Orb(UUID id, BlockPos at, long points, List<UUID> all) {}
    List<Loose> items(BlockPos center, int radius);
    List<Orb> orbs(BlockPos center, int radius);
    void remove(UUID entity);
}
// ItemCollector: static boolean free(Loose l, UUID owner);
```

- [ ] `free`, un caso por línea: con retraso, no; con dueño ajeno, no, y con el propio, sí; si no lo pueden coger los mobs, no;
  con datos de otro plugin en la entidad o con vida ilimitada, no; soltado por otro hace 199 ticks, no, y hace 200, sí; soltado
  por el dueño, sí. El PDC `merged` propio no cuenta como dato ajeno.
- [ ] Pruebas del recolector que fallan: coge pilas enteras y solo si caben enteras; una que no cabe no frena a las demás; el
  filtro deja solo lo marcado o todo menos eso; `absorbed` recibe el UUID y los que se tragó, y la entidad se quita en el mismo
  paso; un sitio negado se recuerda 200 ticks, y con 17 negados delante coge el que sí puede en la pasada siguiente; si
  todo lo que hay está negado, `LOCKED`; con todas
  las salidas llenas mira el suelo cada 200 ticks.
- [ ] Pruebas del de experiencia: un orbe de 7 puntos y cuenta 3 da 420 mB; si no cabe entero se queda; la vista del menú mete y
  saca con los mismos clics que el encantador; empuja por sus caras de salida.
- [ ] `FilterMenu`, 27 casillas: nueve marcas, el botón «solo esos / todo menos esos» y volver. Se abre desde la casilla 31.
  Redstone en la 50.
- [ ] Suite en verde. Commit.

### 7. Alimentador y detector

Archivos: `world/Feeder.java`, `world/DetectorType.java`, `gui/DetectorMenu.java` (nuevos), `world/ZoneWorld.java`,
`world/BukkitZoneWorld.java`, `device/DeviceDisplays.java`, `device/DeviceService.java`, `device/DeviceGuardListener.java`,
`UtilitiesPlugin.java`, `lang/` ×3; pruebas `FeederTest`, `DetectorTypeTest`, `DetectorMenuTest`, `DeviceGuardListenerTest`.

**Produce en `ZoneWorld`:**
```java
record Animal(UUID id, BlockPos at, int age, boolean ready, boolean foreign) {}      // foreign: datos de otro plugin o sin domar
List<Animal> animals(BlockPos center, int radius);
boolean eats(UUID animal, ItemStack food);
void love(UUID animal, UUID owner);                      // 600 ticks, a nombre del dueño
void grow(UUID animal);                                  // un 10 % de lo que le falta, como en la mano
enum Counted { PLAYERS, MONSTERS, ANIMALS, ITEMS }
int count(Counted what, BlockPos center, int radius, UUID owner);
int power(BlockPos p);
void power(BlockPos p, int level);
```

- [ ] Pruebas del alimentador que fallan: un adulto listo gasta una unidad y entra en celo; una cría crece; el que ya está en celo o
  en espera, nada; con 24 animales no pone en celo a nadie, pero las crías comen; los de RPGRoll-Ranching, los que lleven datos
  de otro plugin y los sin domar, nunca; sin permiso en el sitio del animal, nada.
- [ ] Pruebas del detector que fallan: al menos 3 con 3 da 15, y con 2, 0; menos de 3, al revés; sin dueño o sin RE, 0; solo escribe
  si cambia; si alguien altera la potencia, la corrige en la pasada siguiente; no cuenta espectadores ni a quien el dueño no
  puede ver (`canSee`).
- [ ] `carrier()` = `TARGET`. Su display lleva `Brightness(0, 15)`, y se mira de noche y bajo techo en el cliente. Al pausarlo un
  administrador, la potencia pasa a 0. `ProjectileHitEvent` sobre un portador `TARGET` nuestro se cancela.
- [ ] `DetectorMenu`, 27 casillas: qué cuenta, «al menos / menos de», número de 1 a 64 (clic ±1, Mayús ±8) y lo que ve ahora.
- [ ] Suite en verde. Commit.

### 8. Archivos, recetas, textos y arte

Archivos: ocho `utilities-machines/src/main/resources/blocks/<id>.yml`, `utilities-machines/art/maquinas.py`,
`utilities/art/fase3/fondos.py`, `lang/` ×3; pruebas `MachinesYmlTest`, `MachinesPackTest`, `LangKeysTest`.

- [ ] Los ocho archivos, con la cabecera de los demás y solo las claves de su tipo explicadas:

| Id | Nivel | ticks | energy | Otras |
|---|---:|---:|---:|---|
| `mechanical_miner` | 2 | 40 | 800 | `tool: IRON_PICKAXE`, `deny: []`, 6 salidas |
| `block_placer` | 2 | 20 | 200 | `deny: []`, 6 entradas |
| `mechanical_user` | 2 | 20 | 400 | todas las acciones, 6 y 6 |
| `auto_fisher` | 2 | 400 | 6 000 | `min-water: 12`; pescado 85, basura 10, tesoro 5 |
| `item_collector` | 1 | — | 20 por pila | `radius: 4`, `rate: 16`, 6 salidas |
| `xp_collector` | 2 | — | 20 por orbe | `radius: 6`, `rate: 16`, depósito 64 000 |
| `auto_feeder` | 2 | — | 200 por animal | `radius: 5`, `rate: 4`, `max-animals: 24` |
| `industrial_detector` | 2 | — | 20 por pasada | `radius: 8` |

- [ ] El botín, con los pesos del juego y sin lo que no es un material suelto (libros encantados, botella de agua): pescado
  `COD 60, SALMON 25, TROPICAL_FISH 2, PUFFERFISH 13`; basura `LILY_PAD 17, BOWL 10, FISHING_ROD 2, LEATHER 10, LEATHER_BOOTS 10,
  ROTTEN_FLESH 10, STICK 5, STRING 5, BONE 10, INK_SAC 1, TRIPWIRE_HOOK 10`; tesoro `NAME_TAG 1, SADDLE 1, NAUTILUS_SHELL 1,
  BOW 1, FISHING_ROD 1`.
- [ ] Su receta de mesa: la carcasa y el circuito de su nivel más lo que la distingue (pico, pistón, dispensador, caña, tolva,
  botella, trigo, observador).
- [ ] Pruebas que fallan primero: los ocho cargan sin avisos y son 37; se pueden fabricar desde cero; picar un bloque no cuesta menos
  RE que sacar piedra de la extrusora; el botín no da nada que otra máquina convierta en un metal; todas tienen modelo, modelo
  en marcha y fondo.
- [ ] Dieciséis modelos y diez fondos: las ocho, el filtro y el detector. En las cuatro primeras el frente (+Z) se reconoce de un
  vistazo también desde arriba. Iconos y marcas, sobre la casilla oscura. Vistas previas a Sack; no frenan el banco.
- [ ] Las dos suites en verde. Commit.

### 9. Banco, cliente, documentos y cierre

- [ ] Jars de prueba y banco nuevo con copia del mundo de la 4D-1 y **`menus.pack: auto`** en su `config.yml`. La migración 3 pasa,
  nada colocado se pierde y las que no tienen frente se ven igual.
- [ ] Con bots en 26.1.2, las ocho de principio a fin; las tres posiciones de redstone; las seis caras de trabajo.
- [ ] GriefPrevention con dos jugadores, una a una: minero, colocador, usuario, los dos recolectores y alimentador en el borde de un
  terreno ajeno no tocan nada dentro. El dueño se desconecta a mitad: `LOCKED` en un segundo, y el detector sin señal.
- [ ] Con RPGRoll-Items y RPGRoll-Ranching puestos: una mena suya da su botín, y sus animales no se alimentan.
- [ ] Diez `docker kill` con recolectores trabajando y pilas y orbes fusionándose, dos de ellos durante el apagado: ítems y puntos,
  en máquinas más suelo, nunca suben, y bajan como mucho lo recogido en el último segundo.
- [ ] Rendimiento, 60 s por tramo: 100 máquinas de esta parte, y 20 recolectores con 500 ítems en el suelo (la mitad negados). El
  MSPT no sube más de 2 ms sobre el mismo mundo sin ellas.
- [ ] Cliente 26.3: modelos, giro en las seis caras, brillo del detector de noche y bajo techo, y menús. Solo si el Minecraft de
  Sack está libre y él da el sí.
- [ ] En SECURITY, lo aceptado: un bloque por minero o colocador tras una caída, el último segundo de un recolector, y lo que un
  jugador soltó si su inventario no llegó a guardarse. FEATURES, BALANCE, ARCHITECTURE, QA, CHANGELOG y DEVELOPMENT_STATUS.
- [ ] Revisión del diff entero contra el diseño y el foco de arriba. Commit y push tras comprobar el avance rápido. Banco parado.
