# RPGRoll Utilities — diseño (2026-11-25)

Fecha: 2026-11-25 · Pide: Sack · Origen: «Prompt maestro — RPGRoll Utilities» (pegado el 2026-11-25)
Documentos de trabajo: `docs/utilities/` (PROJECT_PLAN, ARCHITECTURE, FEATURES, COMPATIBILITY,
DEVELOPMENT_STATUS, BALANCE, SECURITY, CHANGELOG).

## 1. Intención

Llevar a Paper, sin mods en el cliente, lo mejor de unos veinte mods técnicos y mágicos de Forge
(Extra Utilities, Thermal, Mekanism, AE2/Refined Storage, Ender IO, Botania, ProjectE…): energía,
máquinas, tuberías, almacenamiento digital con autocrafteo, granjas, herramientas, magia técnica y
transmutación. Con mecánicas investigadas en esos mods, pero con nombres, código, modelos y texturas
propios.

Para quién: **los dos a la vez** (Sack, 2026-11-25).
- Producto para la tienda (shop.sackito.online, y voxel.shop más adelante), vendido por expansiones.
- Contenido de Sackito Network, un Survival RPG público.

Éxito: un jugador de Sackito arranca con un generador de carbón y una trituradora. Avanza por cinco
niveles tecnológicos con investigación y termina con una red digital que fabrica sola 64 procesadores.
Nada se duplica ni se pierde aunque el servidor se caiga, y el TPS aguanta. Un comprador instala solo
las expansiones que quiere y funcionan.

## 2. Objetivos, no objetivos y antiobjetivos

Objetivos
- Una base (RPGRoll-Utilities: núcleo, energía y materiales) más nueve expansiones, todo dentro del repo
  RPGRoll (enfoque A, sección 4).
- Una sola energía (RE) para todo, incluida la magia técnica.
- Todo con receta real o un método de obtención documentado. Nada solo por comando, salvo lo administrativo.
- Menús con fondo dibujado y modelos y texturas propios, hechos con la skill minecraft-models.
- Persistencia recuperable tras un apagado brusco, sin duplicados.
- Rendimiento medido de verdad: escenarios de 100 a 5000 máquinas con hardware, TPS y MSPT anotados.
- Documentación para jugadores (en el juego y en RPGRollDocs), administradores y la API.

No objetivos (por ahora)
- **Bedrock.** Decisión de Sack del 2026-11-25: primero solo Java; Bedrock vendrá después. La matriz de
  compatibilidad lleva una columna Bedrock marcada «Pendiente (fase posterior)».
- Folia. Se compila y prueba para Paper.
- Mods de cliente, Forge o Fabric.
- Copiar código, texturas o nombres de los mods de referencia.

Antiobjetivos (aunque funcione, sería un fracaso si…)
- Duplica ítems, energía, fluidos, criaturas, experiencia, dinero o RV por cualquier vía.
- Hace caer el TPS de main por debajo de 19 con la carga normal de Sackito.
- Obliga a comprar el núcleo de RPGRoll (`:core`): las expansiones dependen solo de la Lib, como el resto.
- Rompe o duplica lo que ya venden RPGRoll-Machines, Extras, Recipes, Crafting o Structures (sección 6).
- Declara que algo funciona sin probarlo en un servidor real.

## 3. Restricciones verificadas

- **Paper 26.3** existe y es estable: build 262 del 2026-11-24, Java 25 como mínimo
  (fill.papermc.io, consultado el 2026-11-25). Artefacto de la API: `io.papermc.paper:paper-api:26.3.build.262-stable`.
- **Main corre Paper 26.1.2**, porque EssentialsX no publica versiones más nuevas (memoria de
  sackito-network). RPGRoll compila contra `paper-api:26.1.1.build.29-alpha` con `api-version: "26.1.1"`.
  Decisión (mía): Utilities compila con las mismas convenciones que el resto (`rpgroll.addon-conventions`).
  Se prueba en un banco con 26.3 y en otro con 26.1.2. Si algún día hace falta API exclusiva de 26.3,
  se decide entonces.
- La regla de la Lib: cada módulo depende solo de RPGRoll-Lib (`depend`). El `:core` es como mucho
  `softdepend`. La licencia va embebida en cada jar.
- Antes de cualquier `gradlew build`/`shadowJar` hay que preguntar a Sack. Los commits, la tienda y
  producción también son decisión suya.
- La Lib tiene trabajo local sin commit (1.1.14, de Structures, y cambios de otra sesión en
  `common/block` e `integration`). Utilities no toca la Lib hasta que eso esté commiteado (sección 5.2).
- Sin mods en el cliente no hay bloques nuevos de verdad. Cada bloque propio es un bloque vanilla
  «portador» cubierto por un `ItemDisplay` con su modelo: el mismo truco que ya usan la Cantera de
  Machines y Furniture (sección 5.3).

## 4. Enfoques considerados

| Enfoque | Qué es | Gana | Cuesta |
|---|---|---|---|
| **A · Familia nueva en el repo RPGRoll (elegido)** | Un plugin núcleo, RPGRoll-Utilities, más una expansión por área. Todos dependen de la Lib. | No toca productos vendidos. Reutiliza menús, pack, licencias, `/dar` y el visor de recetas. Sin choque de nombres. | Algunas funciones existen ya en otros módulos y hay que integrarlas, no duplicarlas (sección 6). |
| B · Ampliar módulos existentes | Energía en la Lib; Machines, Magic y Extras crecen. | Nada duplicado. | La Lib gratis llevaría funciones de pago. Infla productos ya vendidos. |
| C · Repo aparte con núcleo propio | Proyecto independiente. | Aislamiento. | Duplica Lib, menús, pack y licencias. Va contra «reutiliza lo que hay». |

Sack eligió **A** el 2026-11-25.

## 5. Decisiones de diseño

### 5.1 Plugins, nombres y dependencias

Prefijo `RPGRoll-Utilities-` en todos los nombres, para no chocar con RPGRoll-Machines ni RPGRoll-Magic,
que ya existen. La «RPGRoll Magic» del prompt pasa a llamarse **Arcane** (decisión mía: Magic ya es
otro producto, con maná de personaje).

**Venta (Sack, 2026-11-25):** el núcleo, Energy y Materials se funden en **un solo plugin base de pago**,
RPGRoll-Utilities. Cada expansión es otro producto de pago y exige esa base. Así se resuelve la
contradicción entre «se vende suelta» y las dependencias: lo único que se exige es la base. Energy y
Materials pasan a ser paquetes del módulo `utilities` (`…utilities.energy`, `…utilities.materials`).

| Módulo Gradle | Plugin | Slug de licencia | `depend` (además de RPGRoll-Lib) | `softdepend` principal |
|---|---|---|---|---|
| `utilities` | RPGRoll-Utilities (núcleo + energía + materiales) | `utilities` | — | Vault, PlaceholderAPI, WorldGuard, GriefPrevention, RPGRoll-Guilds, RPGRoll-Recipes, RPGRoll-Items, SackResourcePack |
| `utilities-machines` | RPGRoll-Utilities-Machines | `utilities-machines` | Utilities | Transport |
| `utilities-transport` | RPGRoll-Utilities-Transport | `utilities-transport` | Utilities | — |
| `utilities-storage` | RPGRoll-Utilities-Storage | `utilities-storage` | Utilities | Transport, Machines |
| `utilities-farming` | RPGRoll-Utilities-Farming | `utilities-farming` | Utilities | Transport |
| `utilities-mobs` | RPGRoll-Utilities-Mobs | `utilities-mobs` | Utilities | MythicMobs, RPGRoll-Mobs |
| `utilities-tools` | RPGRoll-Utilities-Tools | `utilities-tools` | Utilities | — |
| `utilities-world` | RPGRoll-Utilities-World | `utilities-world` | Utilities | RPGRoll-Machines |
| `utilities-arcane` | RPGRoll-Utilities-Arcane | `utilities-arcane` | Utilities | MythicMobs |
| `utilities-transmutation` | RPGRoll-Utilities-Transmutation | `utilities-transmutation` | Utilities | — |

Nueve expansiones más la base: diez jars y diez slugs nuevos en `licensing.properties`.

El grafo no tiene ciclos. Ninguna expansión compila contra otra a la que solo tiene en `softdepend`:
se hablan por la API del núcleo (servicios, tipos de nodo, canales) o por marcas PDC.

### 5.2 Qué vive en el núcleo y qué en la Lib

El núcleo lleva:
- los registros (ítems, bloques/dispositivos, máquinas, recetas, investigación, mejoras, fluidos);
- la infraestructura de energía (`EnergyService` y redes);
- el planificador central, la persistencia y las transacciones;
- la investigación y la progresión;
- la base de las GUI, los permisos, la administración, el diagnóstico y la API pública.

Las expansiones aportan el contenido: generadores, máquinas, tuberías, etc.

Contratos de energía en la Lib: en el enfoque A dijimos que irían ahí, para que Machines o Magic puedan
usar RE sin depender de Utilities. Para no mezclarlos con la 1.1.14 sin commit, se hace en dos pasos
(decisión mía):
1. Fase 1: los contratos (`EnergyHolder`, `EnergyNetworks`) van en el paquete público `api` del núcleo,
   sin dependencias de Bukkit más allá de `Location`/`UUID`.
2. Cuando la Lib 1.1.14 esté commiteada y un módulo de fuera necesite RE, esas interfaces se mueven a
   `com.sack.rpgroll.common.energy`. El núcleo las reexporta para que el cambio sea compatible.

### 5.3 Bloques propios

- Cada dispositivo es un **bloque portador** vanilla. El portador es sólido, sin inventario, sin tick
  aleatorio y sin gravedad; se configura por tipo. Lo cubre un `ItemDisplay` a escala 1.002 con el
  modelo `rpgroll_utilities:<id>`.
- Los estados visuales (apagada, procesando, sin energía, error…) cambian el `item_model` del display.
  Un estado sin modelo propio usa el base.
- La identidad vive en la base de datos (UUID del dispositivo) y en un índice por chunk en memoria.
  Además, el chunk guarda una marca PDC para detectar huérfanos.
- Como el portador no es un contenedor, tolvas, soltadores y otros plugins no lo ven como inventario.
  Así se cierra la puerta a duplicados por tolva. Las tolvas vanilla no se conectan a las máquinas en
  la primera versión: el transporte va por las tuberías propias.
- Pistones, explosiones, WorldEdit y gravedad: los portadores registrados se protegen
  (`BlockPistonExtend/Retract`, `EntityExplode`, `BlockExplode`). Si una edición externa borra el
  portador, la reconciliación al cargar el chunk marca el dispositivo como roto y guarda su contenido
  para devolverlo (SECURITY.md).
- Tuberías y cables usan un `ItemDisplay` por brazo conectado. Su portador (barrera con `Interaction`
  como Furniture, o un bloque sólido fino) se decide en la Fase 5 con una prueba en el cliente real.

### 5.4 Energía (RE)

- Cantidades en `long`, siempre con aritmética saturada (`Math.addExact` y recorte al máximo). Nunca
  hay desbordamiento.
- Una red es el componente conexo de cables más los dispositivos pegados a ellos. Se reconstruye de
  forma incremental: al poner una pieza se une a la red vecina; al quitarla se hace una búsqueda en
  anchura solo desde los vecinos de esa pieza. La red guarda en caché productores, consumidores,
  almacenes y su capacidad de paso.
- Cada ciclo de la red reparte por prioridad y luego en round robin, respetando la entrada y salida
  máximas de cada nodo y la pérdida configurable.
- La transferencia inalámbrica y las redes independientes son nodos de enlace con dueño y alcance.
- Los niveles T1–T5 llevan la capacidad y la transferencia de la tabla del prompt. Se configuran en
  `energy.yml`.

### 5.5 Planificador

- Una sola tarea repetida cada tick para todo el ecosistema. Nunca hay una tarea por máquina.
- Cada máquina declara un intervalo (por ejemplo, cada 10 ticks). Al tocarle, calcula con los ticks
  transcurridos.
- La tarea tiene presupuesto de tiempo (`performance.yml`, `max-ms-per-tick`, 2 ms por defecto) y de
  operaciones. Lo que no cabe pasa al tick siguiente en round robin.
- Las máquinas inactivas (sin entrada, sin energía, salida llena) salen de la cola hasta que un
  evento las despierta: un depósito, energía nueva o un cambio de red.
- Con MSPT alto se degrada por escalones configurables: primero menos efectos, luego intervalos más
  largos y, en el último escalón, máquinas no esenciales en pausa.

### 5.6 Persistencia

- SQLite por defecto y MariaDB/MySQL opcional. El driver de MariaDB se declara en `libraries:`, como
  hace Structures.
- Una sola base para toda la familia, que abre el núcleo. Cada expansión registra sus migraciones con
  su prefijo de tabla. Se generaliza el `Database` de Structures: una conexión, un hilo
  («RPGRoll-Utilities-DB») y migraciones versionadas.
- Las escrituras no van una a una: el estado sucio se vuelca en lote cada 30 s (configurable), al
  descargar un chunk y al apagar. Nunca hay SQL en el hilo principal.
- Inventarios: `ItemStack#serializeAsBytes`. Energía, fluidos y progreso, en columnas.
- Las operaciones que tocan a la vez un inventario de Minecraft y la base usan un diario con estados
  `pending → applied`, el mismo patrón de devoluciones en vuelo que Structures. Al arrancar se
  reconcilia lo que quedó `pending` (SECURITY.md).

### 5.7 Ítems con valor

- Un ítem que lleva valor (batería cargada, disco, cápsula con criatura, contenedor de experiencia)
  guarda solo un UUID y, si hace falta, una cifra firmada con HMAC y el secreto del servidor. Es el
  patrón `SerialSigner` de Structures.
- El contenido de discos y cápsulas vive en la base, indexado por ese UUID.
- Copiar el ítem en creativo da dos ítems con el mismo UUID. El primero que se usa queda vinculado y el
  otro se invalida y se anota en la auditoría.
- Los dispositivos siguen el mismo patrón (decisión de la Fase 1): al romperlos sale un único ítem ligado
  a su UUID y el contenido se queda en la base. Soltar el contenido en el mundo no es atómico, porque
  desde Minecraft 1.17 las entidades se guardan aparte de los bloques.

### 5.8 Investigación y progresión

- Árbol con ramas configurables en `research/*.yml`. Cada nodo tiene requisitos (investigación previa,
  nivel tecnológico, XP, puntos, materiales, dinero por Vault, permiso, logro, tiempo, mobs o jefes
  derrotados) y desbloqueos (máquinas, recetas, ítems).
- Ámbito configurable: individual (por defecto), por equipo con RPGRoll-Guilds si está instalado, o
  global. Los admins pueden apagar la progresión entera: todo queda desbloqueado.
- Las misiones se integran más adelante con RPGRoll-Quests (fase 12).

### 5.9 Menús e idioma

- `InventoryGUI` de la Lib, `MenuSkin` y `MenuBackground` con fondos dibujados, en el estilo de colores
  vivos que Sack eligió el 2026-11-17 para las máquinas: un color por máquina, una banda arriba e
  iconos unidos por cables.
- Los fondos se generan con el sistema de `sackito-network/infra/maquinas/menus_jugador.py`.
- Textos en `lang/es.yml`, `en.yml` y `pt_BR.yml` con `LangManager`. Comandos con `BrigadierCommands` y
  `command-words.yml`.

### 5.10 Recetas y el visor

- Las recetas propias (máquinas, estaciones, infusiones) se registran en `RecipeRegistry` y se publican
  como `RecipeSource`. Así RPGRoll-Recipes las muestra junto a todo lo demás. El crafteo vanilla se
  registra con `Bukkit.addRecipe`.
- El núcleo trae un visor básico, limitado al contenido de Utilities (buscar, cómo se hace, para qué
  sirve, máquina necesaria e investigación bloqueada), para quien no tenga RPGRoll-Recipes. Con
  Recipes instalado, `/rpgu recipes` abre el de Recipes. Decisión mía: un comprador de Utilities no
  tiene por qué tener Recipes.

### 5.11 Comandos y permisos

`/rpgutilities` con alias `/rpgu`. Restaurar y eliminar piden confirmación. Los ítems se registran en
`Things`, así que `/dar` también da los de Utilities.

Subcomandos:
- Jugador: `help`, `menu`, `guide`, `recipes`, `research`, `machines`, `networks`, `energy`, `storage`,
  `transmutation`, `settings`, `status`, `trust <jugador>`, `untrust <jugador>`.
- Admin: `admin`, `reload`, `give`, `inspect`, `debug`, `performance`, `integrations`, `modules`,
  `validate`, `backup`, `restore`, `network inspect`, `machine list|remove|recover`,
  `research unlock|reset`, `energy set|add`, `transmutation setvalue`, `recipe validate`, `audit`.

Permisos:
- Generales: `rpgutilities.use`, `.admin`, `.bypass`.
- Máquinas: `.machine.place`, `.machine.break`, `.machine.use`.
- Por sistema: `.energy.use`, `.storage.use`, `.transport.use`, `.research.use`,
  `.transmutation.use`, `.flight.use`, `.quarry.use`, `.chunkloader.use`.
- Por nivel: `.tier.1` … `.tier.5`.
- Por elemento: `rpgutilities.device.<id>`, `rpgutilities.recipe.<id>`, `rpgutilities.research.<id>`,
  `rpgutilities.module.<expansión>`. Por defecto `true`, salvo los de admin.

Acceso por dispositivo: dueño, miembros de confianza, equipo (RPGRoll-Guilds) y público.

Este texto sustituye al prompt maestro como fuente. El prompt no está en el repo; lo que hace falta de él
está copiado aquí, en FEATURES.md y en BALANCE.md.

### 5.12 Simulación sin chunk cargado

- Solo para máquinas que implementan `OfflineSimulationProvider`. Al cargar el chunk se calcula el
  tiempo transcurrido, con tope en `max_hours`.
- Se resuelve en una sola operación: n = mín(tiempo/duración, energía disponible/consumo por
  operación, entradas, hueco en la salida, tope de producción).
- Nunca simula bloques del mundo, entidades, inventarios de fuera ni redes.
- Es distinto de la carga de chunks: los cargadores de chunks (Utilities-World) usan tickets de plugin
  (`Chunk#addPluginChunkTicket`, ya usado por Ranching) con límites, consumo y apagado por TPS bajo.

## 6. Lo que ya existe y cómo se integra

Una expansión solo puede exigir la base de Utilities, nunca otros productos de pago de RPGRoll. Tampoco
debe duplicar lo que ya venden otros módulos. Sack aprobó esta tabla el 2026-11-25 (sección 9).

| Función del prompt | Ya existe en | Propuesta |
|---|---|---|
| Cantera física | RPGRoll-Machines (Cantera, con mejoras, claims y `MachineBreakEvent`) | Utilities-World no la repite. Aporta la avanzada, la cuántica y la dimensional. Con Machines instalado, su Cantera puede consumir RE (gancho opcional). |
| Granjas de área, leñadora, pescador automático | RPGRoll-Machines (Granja, Leñadora, Pescadora) | Utilities-Farming hace las variantes industriales (con RE y tuberías). Las de Machines siguen igual. |
| Spawners mejorables, granja de mobs | RPGRoll-Machines (spawners), Structures (módulo `mob_farm`) | Utilities-Mobs hace triturador, ventilador, aspiradores y simulador. No toca los spawners. |
| Elevadores | RPGRoll-Extras (`elevator`) | Utilities-World solo hace los elevadores avanzados (energía, varios pisos, sin bloque de lana). |
| Mochilas | RPGRoll-Extras (mochilas mejorables) | Utilities-Tools hace solo la mochila energética, con otra marca PDC. |
| Visor de recetas tipo JEI | RPGRoll-Recipes | Se publica `RecipeSource`. Visor básico propio en el núcleo (5.10). |
| Estaciones de crafteo | RPGRoll-Crafting | Las estaciones de Utilities son propias (necesitan energía e investigación). Si Crafting existe, sus recetas siguen apareciendo en el visor. |
| Menas personalizadas | RPGRoll-Items (`ore`) | Materials las usa como entrada cuando Items está, por configuración. No genera menas nuevas en el mundo. |
| Construcción multibloque por planos | RPGRoll-Structures (antes StructureCraft) | Integración en la fase 12, cuando Structures publique su API con eventos (plan 4 de Structures, aún no hecho). |
| Equipos | RPGRoll-Guilds | Ámbito de investigación por equipo y acceso «miembros». |

## 7. Fases

Están en PROJECT_PLAN.md, con criterios de aceptación. Resumen:
- Fase 0: este diseño y los documentos.
- Fases 1–14: el orden del prompt, con dos cambios:
  - Materiales se adelanta a la Fase 2, junto a Energía, porque todas las recetas los necesitan.
  - Bedrock sale de la Fase 13.
- La fase 4 va en cinco partes (Sack, 2026-12-02): 4A motor, mejoras, caras y cinco máquinas; 4B fluidos y sus ocho
  máquinas, con la lavadora; 4C las demás de recetas; 4D las que tocan el mundo o las entidades; 4E multibloques.
- Cada fase se baja a uno o varios planes de implementación (superpowers:writing-plans) y se ejecuta
  tarea por tarea con revisión.
- Cada fase termina con pruebas, una compilación (con el OK de Sack), una prueba en el banco Docker
  con bots y la actualización de FEATURES y DEVELOPMENT_STATUS.

## 8. Arte

- Modelos y texturas con la skill minecraft-models: spec en Python por expansión, `.bbmodel` editable,
  modelo Java, previsualización PNG. Van embebidos en `src/main/resources/resourcepack/` y se registran
  con `ModuleAssetSync.registerEmbeddedPack`, como Structures 1.0.1.
- Namespace `rpgroll_utilities`. Nunca se toca el de otros módulos.
- Estilo por nivel:
  - T1: madera, cobre y piedra.
  - T2: acero y engranajes.
  - T3: circuitos y cristal.
  - T4: oscuro con luz.
  - T5 y Arcane: runas y cristales.

## 9. Decisiones de Sack (2026-11-25)

1. **Para quién:** tienda y Sackito.
2. **Enfoque:** A, familia nueva dentro del repo RPGRoll.
3. **Bedrock:** fuera por ahora; primero solo Java.
4. **Venta:** una base de pago (núcleo + Energy + Materials en un plugin). Las expansiones son de pago y
   exigen la base (5.1).
5. **Solapes:** se aprueba la tabla de la sección 6 sin duplicar.
   - La Cantera física, los elevadores básicos, las mochilas y las granjas de área siguen en sus módulos.
   - Utilities solo hace las versiones avanzadas.
   - RPGRoll-Machines recibe un gancho opcional para consumir RE con Utilities instalado. Es una tarea
     en `machines/` en la fase 9 y una versión nueva de Machines.
   - En FEATURES.md esas filas quedan como «Bloqueado — cubierto por …».
6. **Publicación por tandas.**
   - La primera venta, en acceso anticipado, sale tras la Fase 4: base + Machines. Desde el 2026-12-02 eso quiere
     decir con las 41 máquinas del catálogo, es decir, al acabar la parte 4E.
   - Después sale cada expansión al cerrar su fase.
   - Consecuencia: el esquema de datos es estable desde la Fase 1. Las migraciones van solo hacia
     delante y no rompen datos de jugadores.
   - Cada tanda trae ficha de tienda, página en RPGRollDocs y licencia.
   - Tienda, despliegue y precio siguen necesitando el OK de Sack en cada tanda.

### Decisiones mías tras la revisión del constructor

- **Lib sin commit.** La Fase 1 usa solo la API de la Lib ya commiteada (1.1.13 o la 1.1.14 si Sack la
  commitea antes). `ProtectionService` empieza sobre `Protection.canPlace/canBreak`. Si
  `ProtectionProviders`/`BlockPermissionEvent` siguen sin commit, se adoptan cuando entren, sin copias
  en el núcleo. El `Database` generalizado vive en el núcleo, no en la Lib.
- **Carga de referencia.** Hardware de main: VPS Contabo con 8 vCPU y 23 GB. Carga de referencia para
  los criterios: 30 jugadores a la vez, 40 dispositivos activos por jugador (1200 en total) y 20 redes
  de 100 nodos. Se revisa con los datos reales de Sackito en la fase 14.

## 10. Lo que se deja al constructor

- Nombres finales de clases y paquetes dentro de `com.sack.rpgroll.utilities[.<expansión>]`.
- Valores de balance iniciales, dentro de los rangos de BALANCE.md.
- El portador concreto de cada tipo de bloque, dentro de las reglas de 5.3.
- El orden de las tareas dentro de cada fase.
