# Utilities 4D-1 · Las siete máquinas que trabajan por dentro — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [x]`.

**Objetivo:** fabricador automático, encantador, desencantador, reparador, cervecería, clasificador y generador de bloques, con
la experiencia como fluido.

**Arquitectura:** una interfaz común (`WorkMachine`) da menú, caras y paso de ítems a todo lo que tenga entradas y salidas. Cuatro
máquinas comparten un motor (`ItemMachineType`) que pregunta a un `ItemWork` qué toca hacer; el clasificador tiene su tipo; la
cervecería y el generador son recetas del motor que ya existe.

**Tecnología:** Java, Paper API 26.1.1+, JUnit 5 con `FakeStacks`, Gradle. Sin servidor en las pruebas unitarias.

**Spec:** `docs/superpowers/specs/2026-12-24-utilities-fase4d-design.md` (5.1, 5.3, 6 a 9). Base: 5a22fc91.

## Reglas

- Solo `utilities/`, `utilities-machines/` y `docs/`. Nada de `common/`, `recipes/` ni `machines/`. Sin tablas nuevas.
- En `…utilities.api` no cambia nada: `MachineSpec` y `DeviceType` se quedan como están.
- Solo API pública de Paper. Todo lo que toque un `ItemStack` real pasa por una interfaz, como `Stacks` y `PumpWorld`.
- Textos en es, en y pt_BR. Cada menú, con fondo dibujado.
- Los ingredientes se gastan al terminar, en el mismo paso en que entra la salida. Si la salida no cabe entera, no se empieza.
- `max-yield-per-raw` 4 y ninguna vuelta con ganancia.
- Pruebas: `./gradlew :utilities:test :utilities-machines:test`. Partida: 847 y 26 en verde.

## Decisiones tomadas al planificar

1. **Clasificador, ocho ítems por cara** (el diseño decía nueve): así cada cara es una fila del menú, con su icono delante. Las
   caras de entrada, salida y cerrada son las de siempre; una de salida sin ítems marcados es la de «resto».
2. **La operación se identifica por lo que hay dentro.** Las cuatro de ítems recalculan qué toca en cada tick; si cambia el
   ítem o el libro, el progreso vuelve a cero. Añadir más libros o más material no lo reinicia.
3. **Las mejoras de paralelo no entran** en las cuatro de ítems ni en el clasificador: trabajan de una en una.
4. **Las cifras de los tipos nuevos cambian al reiniciar**, como las de la bomba. Recetas, nombres y aspecto, con reload.
5. **Marcar un ítem modificado** guarda sus bytes en base64 dentro de `data`. Tope de 32 000 caracteres por máquina, porque
   la columna es `TEXT` en MySQL; al pasarlo se rechaza la marca con un aviso.
6. **Experiencia de serie:** 40 puntos por nivel al encantar, 80 si es de tesoro, la mitad al quitar. Depósito de 64 000 mB
   (3 200 puntos).

## Foco de la revisión

- Cambiar a mitad de operación el ítem por otro igual de tipo: ni se encanta el nuevo gratis ni se gasta el libro.
- Un libro con un encantamiento que sirve y otro que no: aplica el que sirve; si ninguno aporta, no se gasta.
- Un jugador con nivel 0, con media barra o con el depósito casi lleno: ningún punto aparece ni se pierde.
- Una receta marcada en el fabricador que un datapack quita, o que ahora da otra cosa.
- Una máquina colocada cuyo bloque pasa a estar apagado por `disable-with`: quieta y con su contenido recuperable.

## Tareas

### 1. Interfaz común de las máquinas con entradas y salidas

Archivos: `machine/WorkMachine.java` (nuevo), `machine/MachineType.java`, `machine/Faces.java`, `machine/ItemPusher.java`,
`gui/MachineMenu.java`, `command/RpguAdminCommands.java`; pruebas `ItemPusherTest`, `FacesTest`, `MachineMenuTest`.

**Produce:**
```java
public interface WorkMachine extends DeviceType {
    int inputSlots();                       // de 1 a 6
    int outputSlots();                      // de 0 a 6
    boolean wet();                          // si se ven sus ranuras de cubo
    String menu();
    Set<Integer> hiddenSlots();
    boolean canPick(DeviceView d);          // si el reloj tiene algo que elegir
    Component picked(DeviceView d, Function<UtilRecipe, Component> recipe); // null = automático
    void pick(DeviceView d, int step);
}
// ItemPusher
public interface Rule { boolean sends(int face, int slot); }
public int push(DeviceView view, Rule rule, int max);   // ítems movidos; push(view) = salidas, sin tope
```

- [x] Pruebas que fallan: `push` con una regla solo mueve las ranuras y caras que dice; respeta `max` partiendo una pila;
  `Faces.has` vale para un `WorkMachine` que no es `MachineType`; el menú abre con uno de cero salidas.
- [x] `MachineType` implementa la interfaz (`inputSlots()` y `outputSlots()` salen de `spec`). Los cinco usos de
  `instanceof MachineType` que solo miran ranuras o caras pasan a `WorkMachine`; `recipeMachine` de `UtilitiesPlugin` no.
- [x] Suite de `utilities` en verde sin tocar lo que esperan las pruebas viejas. Commit.

### 2. Experiencia líquida

Archivos: `fluid/Experience.java` (nuevo), `fluid/FluidsConfig.java`, `gui/FluidIcons.java`, `gui/MachineMenu.java`,
`fluids.yml`, `lang/` ×3; pruebas `ExperienceTest` (nueva), `FluidsConfigTest`, `FluidIconsTest`.

**Produce:**
```java
public final class Experience {
    public static final String FLUID = "experience";
    public static final long MB_PER_POINT = 20;
    static int pointsAt(int level);                              // puntos totales al empezar ese nivel
    /** Lo que cambia un clic. points > 0 entra al depósito; < 0 sale. */
    static int deposit(int total, int level, long freeMb, boolean all);
    static int withdraw(int total, int level, long storedMb, boolean all);
}
```

- [x] Pruebas que fallan:
```java
assertEquals(0, Experience.pointsAt(0));
assertEquals(160, Experience.pointsAt(10));
assertEquals(550, Experience.pointsAt(20));
assertEquals(1395, Experience.pointsAt(30));
// con media barra, un clic deja al jugador al principio de su nivel; sin barra, le quita un nivel entero
assertEquals(5, Experience.deposit(165, 10, 1_000_000, false));
assertEquals(160 - Experience.pointsAt(9), Experience.deposit(160, 10, 1_000_000, false));
assertEquals(0, Experience.deposit(0, 0, 1_000_000, true));
assertEquals(3, Experience.deposit(165, 10, 79, true));          // caben 3 puntos enteros, no 3,95
assertEquals(2, Experience.withdraw(0, 0, 59, true));            // el resto se queda dentro
```
  Más un bucle de 0 a 100 niveles: meter todo y sacar todo deja los mismos puntos.
- [x] El clic en un depósito cuyo tipo admite `experience`: izquierdo mete, derecho saca, Mayús todo. Lee con
  `calculateTotalExperiencePoints` y escribe con `setExperienceLevelAndProgress`, primero quitando donde estaba y después
  poniendo. En los demás depósitos, los cubos siguen igual.
- [x] `experience` en `fluids.yml` (`#7EFC20`, sin cubo ni bloque). `FluidsConfig.load` recibe además la sección del jar y toma
  de ella solo ese fluido si el archivo instalado no lo nombra; si lo nombra mal, es un problema como los demás.
- [x] Lang: `menu.fluid.xp_hint`. Suite en verde. Commit.

### 3. Motor de las máquinas de ítems y reparador

Archivos: `machine/ItemWork.java`, `machine/ItemMachineType.java`, `machine/Gear.java`, `machine/RepairWork.java`,
`block/WorkSpec.java` (nuevos), `block/BlockDef.java`, `block/BlockFile.java`, `block/BlockLook.java`, `device/DeviceInventory.java`,
`UtilitiesPlugin.java`; pruebas `ItemMachineTypeTest`, `RepairWorkTest`, `BlockFileTest`.

**Produce:**
```java
public interface ItemWork {
    /** key: identifica la operación, sin '|'. commit: gasta y entrega; falso, sin tocar nada, si ya no cabe. */
    record Plan(String key, int ticks, long energy, BooleanSupplier commit) {}
    record Step(Plan plan, DeviceState stop) {}      // plan null: por qué no hay nada que hacer
    Step next(DeviceView d);
    boolean accepts(DeviceView d, int slot, ItemStack item);   // solo entradas
    default boolean canPick(DeviceView d) { return false; }
    default Component picked(DeviceView d) { return null; }
    default void pick(DeviceView d, int step) {}
}
public record WorkSpec(int ticks, long energy, int xpPerLevel, Set<String> deny, Set<String> namespaces,
                       boolean mending, boolean foreignItems, int rate) {}
public interface Gear {                               // lo que toca un ItemStack real; Gear.BUKKIT es el de verdad
    Map<String, Integer> enchants(ItemStack s);       // claves con namespace
    Map<String, Integer> stored(ItemStack book);
    boolean plainBook(ItemStack s);                   // libro encantado sin datos de otros plugins
    boolean fits(String enchant, ItemStack s);
    boolean conflicts(String a, String b);
    int max(String enchant);
    boolean treasure(String enchant);
    boolean cursed(String enchant);
    ItemStack withEnchants(ItemStack s, Map<String, Integer> all);
    ItemStack book(String enchant, int level);
    int damage(ItemStack s);
    int maxDamage(ItemStack s);                       // 0 si no se gasta
    ItemStack withDamage(ItemStack s, int damage);
    boolean repairs(ItemStack s, ItemStack material);
    boolean foreign(ItemStack s);                     // con datos de otro plugin
}
// DeviceInventory
public int fingerprint(int slot);                     // de los bytes ya guardados en caché; 0 si está vacía
```

- [x] Pruebas del motor que fallan, con un `ItemWork` de mentira: avanza y cobra RE por tick; sin RE, `NO_ENERGY`; cambiar la
  clave pone el progreso a cero; `commit` falso da `OUTPUT_FULL` y no gasta; termina varias operaciones en un tick largo; el
  progreso sobrevive a guardar y cargar (`MachineJob` con `recipe` = clave y una operación); velocidad y eficiencia cuentan
  y `upgrade_parallel` no entra.
- [x] Pruebas del reparador que fallan: 100 de 400 de desgaste con una unidad, queda en 0; 350 de 400, en 250; nunca gasta más
  unidades de las que hacen falta; sale al quedar sin desgaste y, si falta material, espera dentro; conserva su nombre y sus encantamientos; `mending: false` rechaza Reparación;
  `foreign-items: false`, los de otro plugin; un ítem sin desgaste no entra. Entrada 0, el ítem; de la 1 a la 5, material.
- [x] `BlockFile`: `type: repairer` con `ticks` (5 a 72000), `energy` (hasta 1/20 del búfer por tick, como una máquina),
  `mending` y `foreign-items` (true si faltan). Motivos: el nombre de la clave. `slots` y `fluids` como en `machine`.
  `BlockLook.generic` usa el arte `machine_generic` para los tipos nuevos.
- [x] Suite en verde. Commit.

### 4. Encantador, desencantador y `disable-with`

Archivos: `machine/EnchantWork.java`, `machine/DisenchantWork.java`, `machine/EnchantMath.java` (nuevos), `block/BlockFile.java`,
`block/BlockRegistry.java`, `UtilitiesPlugin.java`, `lang/` ×3; pruebas `EnchantMathTest`, `EnchantWorkTest`,
`DisenchantWorkTest`, `BlockRegistryTest`.

**Consume:** `ItemWork`, `Gear`, `WorkSpec` (3) y `Experience.FLUID`, `MB_PER_POINT` (2).
**Produce:**
```java
final class EnchantMath {
    record Result(Map<String, Integer> enchants, long points) {}   // null si el libro no aporta nada
    static Result apply(Map<String, Integer> item, Map<String, Integer> book, Predicate<String> allowed, Gear gear,
                        ItemStack target, int pointsPerLevel);
    static long removal(String enchant, int level, Gear gear, int pointsPerLevel);   // la mitad de ponerlo, hacia arriba
}
```

- [x] Pruebas de cuentas que fallan: Afilado III + III = IV; V + V = V y no aporta; un Afilado VII puesto por otro plugin se
  queda en VII; Protección con Protección contra el fuego puesta, no entra; libro con uno válido y otro no, solo el válido;
  IV cuesta 160 y Reparación I, 80; para todo encantamiento y nivel, poner cuesta más de lo que cuesta quitar.
- [x] Pruebas del encantador: gasta un libro, su experiencia y su RE al terminar; sin experiencia, `NO_INPUT` y nada gastado; cada
  operación aplica un libro y el ítem sale con la última, cuando ningún otro libro de dentro aporta; un ítem sin libros, o con
  libros que no le sirven, se queda en la entrada (`NO_INPUT`); una maldición
  o algo de `enchantments.deny` no se aplica; un libro como objetivo no entra; un libro de RPGRoll no entra.
- [x] Pruebas del desencantador: automático, un libro por encantamiento y el ítem sale limpio; elegido uno, sale tras ese;
  maldiciones y encantamientos de RPGRoll se quedan; sin libros, `NO_INPUT`; sin sitio para el libro, `OUTPUT_FULL`.
- [x] `disable-with: [plugins]` en cualquier bloque: `BlockRegistry` recibe `Predicate<String> installed`
  (`getPlugin(n) != null`, porque todos están cargados antes de activarse el primero) y trata el bloque como
  `enabled: false`, con una línea en el log que dice por qué. No vale en las mesas (motivo `disable-with`). Prueba: con el plugin,
  no está en la lista de activos y no queda como «pendiente de reinicio»; sin él, sí se registra.
- [x] Suite en verde. Commit.

### 5. Fabricador automático

Archivos: `machine/Samples.java`, `machine/CraftWork.java`, `machine/Crafting.java`, `gui/PatternMenu.java` (nuevos),
`gui/MachineMenu.java`, `block/BlockFile.java`, `UtilitiesPlugin.java`, `lang/` ×3; pruebas `SamplesTest`, `CraftWorkTest`,
`PatternMenuTest`.

**Produce:**
```java
/** Los ítems marcados de una máquina. Cada uno, "k:<CLAVE>" o "b:<base64>"; null = hueco. */
public final class Samples {
    public static final int MAX_CHARS = 32_000;
    public static List<String> read(DeviceView d, String key, int size);
    public static boolean write(DeviceView d, String key, List<String> samples);     // falso si no cabe
    public static String of(ItemStack s, RecipeItems items, Stacks stacks);
    public static ItemStack icon(String sample, RecipeItems items, Stacks stacks);
    public static boolean matches(String sample, ItemStack s, RecipeItems items, Stacks stacks);
}
public interface Crafting {                               // Crafting.BUKKIT: getCraftingRecipe y craftItemResult
    record Result(String namespace, ItemStack output, List<ItemStack> rest) {}
    Optional<Result> craft(List<ItemStack> grid, String world);
}
```

- [x] Pruebas que fallan: ocho piedras en anillo dan un horno y gastan ocho; una tarta devuelve tres cubos y, si no caben, no
  empieza; siete ingredientes distintos se rechazan al marcar; receta de otro namespace, no, salvo en `namespaces:`; la receta
  desaparece y la máquina se para sin gastar; la entrada solo admite lo del patrón y repartido, sin que uno llene el sitio
  de los demás; cambiar el patrón a mitad pone el progreso a cero.
- [x] `CraftWork` guarda el resultado por patrón y lo olvida con `/rpgu reload` y con `/minecraft:reload` (mismo gancho que
  `import: smelting`).
- [x] `PatternMenu`: 45 casillas, rejilla de 3×3, resultado, volver y vaciar. Clic con un ítem lo marca sin gastarlo; con el
  cursor vacío, lo quita. Solo ítems sin modificar. Se abre desde la casilla 31 de `MachineMenu`, que enseña lo que se fabrica.
- [x] `type: crafter` con `ticks`, `energy` y `namespaces`. Suite en verde. Commit.

### 6. Clasificador

Archivos: `machine/SorterType.java`, `gui/SorterMenu.java` (nuevos), `block/BlockFile.java`, `UtilitiesPlugin.java`, `lang/` ×3;
pruebas `SorterTypeTest`, `SorterMenuTest`.

**Consume:** `ItemPusher.push(view, rule, max)` (1) y `Samples` (5), con la clave `sort` y 48 marcas: 8 por cara.

- [x] Pruebas que fallan, con tres vecinos de verdad en un `ChunkIndex`: cada ítem va a la cara que lo tiene marcado; si esa
  no lo admite o ninguna lo tiene, a una de resto; sin resto, espera y no frena a los demás; una espada con nombre solo va
  donde se marcó esa misma; a la máquina de otro dueño sin confianza, nada; cada ítem cuesta `energy` y sin RE no pasa;
  nunca mueve más de `rate` por pasada; velocidad sube `rate`.
- [x] Dos pasadas de `push`: primero las caras con marcas, después las de resto. Sin salidas propias (`outputSlots()` 0).
- [x] `SorterMenu`: seis filas, una por cara; la primera casilla cambia el modo de la cara (el de `Faces`) y las otras ocho son
  las marcas. `type: sorter` con `rate` (1 a 64, 16 de serie) y `energy` por ítem.
- [x] Suite en verde. Commit.

### 7. Cervecería y generador de bloques

Archivos: `recipe/PotionKeys.java`, `recipe/Brewing.java` (nuevos), `recipe/RecipeItems.java`, `recipe/RecipesConfig.java`,
`machine/MachineType.java`, `block/BlockDef.java`, `block/BlockFile.java`, `UtilitiesPlugin.java`; pruebas `BrewingTest`,
`RecipeItemsTest`, `RecipesConfigTest`, `MachineTypeTest`.

**Produce:**
```java
public final class PotionKeys {                       // "POTION/long_swiftness", "SPLASH_POTION/…", "LINGERING_POTION/…"
    public static Optional<String> of(ItemStack s);   // vacío si lleva algo más que su tipo
    public static Optional<ItemStack> create(String key);
}
public final class Brewing {
    /** ticks de cada una = pasos de la cadena; agua en fluidInputs. */
    public static List<UtilRecipe> read(Collection<String> potionTypes);
}
```

- [x] Pruebas de la tabla que fallan: toda poción de `PotionType` sale, salvo `water`, `mundane`, `thick`, `awkward` y `luck`; una
  de una versión nueva que la tabla no conozca se salta con un aviso; ninguna pide más de seis ingredientes; la de
  invisibilidad larga arrojadiza pide exactamente tres botellas, verruga, zanahoria dorada, ojo fermentado, redstone y
  pólvora; la persistente sale de tres arrojadizas y un aliento de dragón; todas dan tres y gastan 1 000 mB de agua,
  menos la persistente.
- [x] `importAll` copia los fluidos de la receta y multiplica `ticks` y `energy` por sus pasos (1 si `ticks` es 0, como las
  de hoy). Una receta con un fluido que la máquina no puede tener no se importa. Prueba: `smelting` y `stonecutting` dan
  exactamente lo mismo que antes.
- [x] `pick: strict` en un archivo `machine`: el reloj recorre todas las recetas que usan algo de la entrada y, elegida una, solo
  se hace esa. Prueba: azúcar, verruga y botellas con «velocidad larga» elegida esperan a la redstone; en automático, no.
  Sin la clave, el comportamiento de hoy.
- [x] `RecipeItems` conoce las claves de poción al leer y al crear. Una botella de agua no es una poción.
- [x] Suite en verde. Commit.

### 8. Archivos, recetas, textos y arte

Archivos: siete `utilities-machines/src/main/resources/blocks/<id>.yml`, `utilities-machines/art/maquinas.py`,
`utilities/art/fase3/fondos.py`, `lang/` ×3; pruebas `MachinesYmlTest`, `MachinesPackTest`, `LangKeysTest`.

- [x] Los siete archivos, con la cabecera de los demás y solo las claves de su tipo explicadas:

| Id | Nivel | Tipo | ticks | energy | Otras |
|---|---:|---|---:|---:|---|
| `auto_crafter` | 3 | `crafter` | 40 | 800 | 6 entradas, 6 salidas |
| `auto_enchanter` | 3 | `enchanter` | 200 | 20 000 | depósito 64 000; `xp-per-level: 40`; `enchantments.deny: []` |
| `disenchanter` | 3 | `disenchanter` | 200 | 20 000 | lo mismo; `disable-with: [RPGRoll-Enchantments]` |
| `repairer` | 2 | `repairer` | 100 | 4 000 | por unidad de material |
| `brewery_auto` | 3 | `machine` | 400 | 4 000 | por paso; agua 8 000; `import: brewing`, `pick: strict` |
| `auto_sorter` | 2 | `sorter` | — | 10 | por ítem; `rate: 16` |
| `block_generator` | 2 | `machine` | — | — | agua 8 000; tierra 1 000 RE, grava 2 400, arena 4 600, arcilla 3 000 |

- [x] Su receta de mesa: la carcasa y el circuito de su nivel más lo que la distingue (mesa de crafteo, mesa de encantamientos,
  muela, yunque, soporte de pociones, tolvas y pistones).
- [x] Pruebas que fallan primero: los siete cargan sin avisos; se pueden fabricar desde cero; la grava y la arena del generador
  no cuestan menos RE que sacarlas de la extrusora y la trituradora; el generador no da arena roja ni nada que otra máquina
  convierta en un metal que la piedra de la extrusora no dé ya; todos tienen modelo, modelo en marcha y fondo.
- [x] Catorce modelos y nueve fondos: las siete, el patrón y las caras del clasificador. Los iconos y marcas se miran sobre la
  casilla oscura. Vistas previas a Sack; no frenan el banco.
- [x] Las dos suites en verde. Commit.

### 9. Banco, cliente, documentos y cierre

- [ ] Jars de prueba y banco nuevo con copia del mundo de la 4C-2. Nada colocado se pierde al actualizar.
- [ ] Con bots en 26.1.2: las siete de principio a fin; ítem con nombre, descripción y datos que sale igual salvo lo cambiado;
  meter y sacar experiencia y comparar los puntos; con RPGRoll-Enchantments y sin él; poner el plugin con un desencantador
  ya colocado; `/rpgu machine recover` con ítems dentro; cinco `docker kill` a mitad de operación, contando ítems.
- [ ] 100 máquinas de esta parte trabajando: el MSPT no sube más de 2 ms sobre el mismo mundo sin ellas.
- [ ] Cliente 26.3 en el banco: modelos, menús, patrón, caras del clasificador y clics de experiencia. Solo si el Minecraft de
  Sack está libre y él da el sí.
- [ ] FEATURES, BALANCE, SECURITY, ARCHITECTURE, QA, CHANGELOG y DEVELOPMENT_STATUS. Revisión del diff entero contra el diseño y el
  foco de arriba. Commit y push tras comprobar el avance rápido. Banco parado.

## Lo que cambió al ejecutarlo

- `pick: strict`: el reloj enseña las recetas que gastan todo lo de dentro y, solo si no hay ninguna, las que gastan algo. Con las
  botellas solas, «algo» daba 114 opciones.
- `Brewing.read` recibe también quién se entera de las pociones que no conoce. La cervecería no gasta polvo de blaze: usa energía.
- `Samples.matches` recibe la clave ya sacada, y `Crafting.craft` no recibe mundo: las recetas son las mismas en todos.
- El menú del clasificador ocupa las seis filas y no tiene botón de volver: se sale cerrándolo.
- **Hueco encontrado al preparar el banco:** el servidor compara materiales, así que una célula de energía marcada en el fabricador
  daba nueve lingotes de hierro, y con `rpgroll-utilities` en `namespaces` una piedra suelta daba nueve. Un patrón con un ítem
  nuestro ya no da nada, ni las recetas propias. La reparadora tampoco gasta materiales con datos de un plugin.
- **Encontrado en el banco:** `/rpgu machine recover` no sacaba nada de una máquina apagada, aunque los archivos lo decían desde la
  4B-1. Ahora entrega lo que lleva dentro y deja el bloque.
- Las tareas 4, 5 y 6 fueron en un solo commit: se tocaban las mismas clases.
