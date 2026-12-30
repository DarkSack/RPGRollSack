# RPGRoll Utilities — Arquitectura

Estado: diseño (Fase 0, 2026-11-25). Las decisiones y su porqué están en
`docs/superpowers/specs/2026-11-25-rpgroll-utilities-design.md`. Este documento describe la forma del
sistema. Los nombres de clases son orientativos hasta la Fase 1.

## 1. Mapa de plugins

```
RPGRoll-Lib (gratis)
   └── RPGRoll-Utilities (base de pago: núcleo + energy + materials)
          ├── -Machines ······ (soft) Transport, desde la fase 5
          ├── -Transport
          ├── -Storage ······· (soft) Transport, Machines
          ├── -Farming ······· (soft) Transport
          ├── -Mobs ·········· (soft) MythicMobs, RPGRoll-Mobs
          ├── -Tools
          ├── -World ········· (soft) RPGRoll-Machines
          ├── -Arcane ········ (soft) MythicMobs
          └── -Transmutation
```

- Cada expansión tiene `depend: [RPGRoll-Lib, RPGRoll-Utilities]`. `···` es `softdepend`. Sin ciclos.
- Energía (generadores, baterías, cables, medidores) y materiales (componentes, aleaciones, comprimidos,
  ítems de mejora) son paquetes de la base: `…utilities.energy` y `…utilities.materials`.
- Una expansión nunca importa clases de otra que solo tiene en softdepend. Se hablan por la API del
  núcleo (tipos de nodo, canales, servicios en el `ServicesManager`) o por marcas PDC.
- Módulos Gradle: `utilities`, `utilities-machines`, … Cada uno con `rpgroll.addon-conventions` y
  licencia embebida (slug propio).
- El esquema de datos es estable desde la Fase 1, porque la publicación va por tandas: migraciones solo
  hacia delante.
- Paquete raíz: `com.sack.rpgroll.utilities`. Cada expansión, en `com.sack.rpgroll.utilities.<expansión>`.
- API pública del núcleo: `com.sack.rpgroll.utilities.api`. Solo interfaces, records y eventos.

## 2. Servicios del núcleo

| Servicio | Responsabilidad | Hilo |
|---|---|---|
| `UtilitiesRegistry` (ítems, tipos de dispositivo, máquinas, fluidos, mejoras) | Registro por id `rpgroll_utilities:<id>`, con validación al cargar. Rechaza ids duplicados entre expansiones. | Principal, al arrancar y al recargar |
| `DeviceService` | Colocar y romper dispositivos, índice por chunk, portador y display, dueño y acceso. | Principal |
| `DeviceStore` | Lectura y escritura por lotes de dispositivos y estado sucio. | Hilo de la base |
| `Scheduler` | La tarea única por tick, presupuesto, cola round robin y escalones de degradación. | Principal |
| `EnergyService` / `EnergyNetworkManager` | Grafos de red, reparto, pérdidas, enlaces inalámbricos y estadísticas. | Principal (cálculo dentro del presupuesto) |
| Fluidos (`…utilities.fluid`, fase 4B-2) | Depósitos virtuales en mB, cubos, paso por las caras, tanques y bomba. No hay un servicio aparte: cada dispositivo lleva sus depósitos (sección 6 quater). Las redes de fluidos llegan con Transport. | Principal |
| `RecipeRegistry` + `CraftingService` | Tipos de receta, búsqueda por entrada, `RecipeSource` para RPGRoll-Recipes. **Fase 3** (paquete `…utilities.recipe`): `UtilRecipe` es el único modelo, para las mesas, el visor, el `RecipeSource` y las recetas de la mesa vanilla. `RecipeLoader` lee y valida `recipes.yml` y publica una foto inmutable `RecipeRegistry`; al recargar se construye otra y se sustituye, y si el archivo no se puede leer se conserva la anterior. `TableCrafter` es puro: simula el crafteo sobre una copia del inventario y el menú aplica el resultado de una vez. Desde la fase 4A lee también los archivos de las expansiones (`registerRecipes`), con las recetas de las máquinas en `MachineRecipes`. | Principal |
| `ResearchService` / `ProgressionService` | Árbol, requisitos, temporizadores y desbloqueos. Ámbito jugador, equipo o global. | Principal + base |
| `UpgradeService` | Ranuras, compatibilidad, rendimientos decrecientes y topes. En la fase 4A es `machine/Upgrades`, un record puro con los tres efectos. | Principal |
| `ProtectionService` | Fachada sobre `Protection` de la Lib y WorldGuard/GriefPrevention. Confianza por dispositivo. | Principal |
| `TransactionJournal` | Diario `pending → applied` para operaciones mundo + base, con reconciliación al arrancar. | Base + principal |
| `AuditService` | Registro de admin, transmutación, ítems invalidados y anomalías. | Base |
| `IntegrationManager` | Detecta plugins opcionales y activa adaptadores. Si falta uno, se apaga solo lo suyo. | Principal |
| `ModelService` | Modelos por estado y sincronización del pack embebido (`ModuleAssetSync`). | Principal |
| `GuiService` | Menús base (máquina, caras, mejoras, red, investigación, admin) sobre `InventoryGUI` + `MenuSkin`. | Principal |
| `PlayerDataService` | Preferencias, confianza y límites por jugador. Caché con carga asíncrona. | Base + principal |
| `OfflineSimulationService` | Producción agregada al cargar un chunk (sección 6). | Principal |
| `MultiblockService` | Patrones, validación de la estructura física e invalidación al romper una pieza. | Principal |
| `PerformanceMonitor` | MSPT, coste por tipo de máquina y por red, y los informes de `/rpgu performance`. | Principal |

Cada expansión registra lo suyo en `onEnable` a través de la API y lo da de baja en `onDisable`.

## 3. Contratos públicos (API)

Interfaces en `com.sack.rpgroll.utilities.api`. Más adelante, las de energía pasan a la Lib (diseño 5.2).

- `EnergyHolder`: `stored()`, `capacity()`, `insert(long, boolean simulate)`, `extract(long, boolean simulate)`,
  `maxInput()`, `maxOutput()`.
- `EnergyProvider`, `EnergyConsumer` y `EnergyStorage` especializan `EnergyHolder`, con prioridad.
- `DeviceType`: id, nivel, portador (tiene que dejar pasar la luz; por defecto, rejilla de cobre encerada), modelos por estado, intervalo de tick, `create(DeviceContext)`.
- `MachineSpec` (fase 4A): lo que una expansión declara de una máquina de recetas: id, nivel, ranuras de entrada y salida, si
  cada ingrediente va en una sola y, desde la 4B-2, sus cuatro depósitos (`TankSpec`). `UtilitiesApi.registerMachine` la registra y la base pone el proceso, el menú, las mejoras y
  las caras. No hay interfaz pública de recetas: van en un YAML (`registerRecipes`). Las salidas con probabilidad
  (`extra`) están en ese YAML desde la 4B-2.
- `ExpansionTexts` (fase 4A): los textos de una expansión (`registerTexts`). La base los consulta cuando una clave no es
  suya, así que el nombre de una máquina sale en ítems, menús y comandos.
- `UtilitiesStorage` (`UtilitiesApi.storage()`, 1.2.0): transacciones en la base para una expansión con tablas propias (`registerMigrations`).
  Su `Companion` se guarda en la misma transacción que los dispositivos: `DeviceService.save` pide lo pendiente en el hilo principal, y si el
  lote falla lo repite aparte y se lo dice. Lo usa RPGRoll-Vehicles para el muelle y para lo que pica.
- `TransportNode`: canales (`ITEM`, `ENERGY`, `FLUID`, `XP`, `SIGNAL`), lados, modo y filtro.
- `ItemHandler` / `FluidHandler`: insertar y extraer con simulación. Es la única puerta a inventarios de dispositivos.
  `FluidHandler` existe desde la 4B-2 (`DeviceView.fluids()`): un `DeviceType` declara sus depósitos en `tanks()` y filtra con
  `acceptsFluid`. Un depósito es de entrada, de salida o de las dos cosas (`FluidRole`).
- `StorageProvider`: lo implementan las redes digitales para exponer almacenamiento a autorizados.
- `ResearchProvider`: los nodos de investigación de cada expansión.
- `UpgradeProvider`: los tipos de mejora.
- `ProtectionProvider`: plugins de protección de terceros.
- `IntegrationProvider`: adaptadores opcionales.
- `ModelProvider`: nativo, ItemsAdder, Oraxen o Nexo (los tres últimos en la fase 12).
- `OfflineSimulationProvider`: `simulate(elapsedTicks, budget) -> SimulationResult`.

Eventos (Bukkit, cancelables donde tiene sentido). Todos se disparan en el hilo principal:
- Dispositivos: `DevicePlaceEvent`, `DeviceBreakEvent`.
- Procesamiento: `MachineProcessStartEvent`, `MachineProcessFinishEvent`.
- Transferencias: `EnergyTransferEvent` (solo entre redes y enlaces, no por cada tick interno),
  `ItemTransferEvent`, `FluidTransferEvent`.
- Investigación: `ResearchStartEvent`, `ResearchCompleteEvent`.
- Otros: `UtilitiesCraftEvent`, `TransmuteEvent`, `NetworkCreateEvent`, `NetworkDestroyEvent`,
  `UpgradeApplyEvent`, `OfflineSimulationEvent`.

## 4. Modelo de datos (tablas del núcleo)

| Tabla | Clave | Contenido |
|---|---|---|
| `u_schema` | módulo | Versión de migración por expansión |
| `u_device` | `id` UUID | tipo, mundo, x, y, z, dueño, expansión, estado (blob), versión, `broken` |
| `u_device_inv` | (device, slot) | bytes del `ItemStack` |
| `u_device_energy` | device | almacenada (long) |
| `u_device_fluid` | (device, tanque) | fluido, mB (migración 2 del núcleo, fase 4B-2) |
| `u_device_upgrade` | (device, ranura) | tipo y nivel |
| `u_device_access` | (device, jugador) | rol (miembro, público) |
| `u_research` | (ámbito, nodo) | estado, inicio, fin, materiales depositados |
| `u_player` | jugador | preferencias y contadores de límites |
| `u_journal` | id | tipo, payload, estado `pending`/`applied`/`reverted`, fecha |
| `u_audit` | id | actor, acción, objetivo, detalle, fecha |
| `u_value_item` | UUID | ítems con valor (disco, cápsula, batería): dueño, contenido o referencia, vinculado sí/no |

Cada expansión añade sus tablas con prefijo propio. Ejemplos: `us_disk_item` (Storage), `ut_ledger` (Transmutation).

Las redes no se guardan: se reconstruyen a partir de `u_device` al cargar los chunks. Solo se guardan
las estadísticas históricas, agregadas por hora, con un tope.

## 5. Ciclo de vida de un dispositivo

1. **Colocar.** Se comprueban el permiso, la protección de la zona, el límite por jugador, chunk y mundo,
   y la investigación. Se pone el portador, se crea el display y se inserta en `u_device` (asíncrono).
   Hasta que la base confirma, el dispositivo está en estado `PENDIENTE` y no procesa. Con un ítem ligado
   (paso 6) el display y el índice esperan a que la base confirme, porque una copia comparte el UUID.
2. **Cargar el chunk.** Se lee el índice, se reconcilia contra los portadores reales y se aplica la
   simulación offline si toca. Luego se une a las redes.
3. **Tick.** El planificador lo llama cada N ticks si está activo.
4. **Descargar el chunk.** Se vuelca el estado sucio, sale de las redes y se anota la hora.
5. **Romper.** Se comprueban el dueño y la protección. En una transacción se anota en el diario
   (`pending`) y la fila pasa a forma de ítem (posición NULL, contenido intacto en la base). Luego se
   borran el portador y el display, se suelta **un** ítem ligado al UUID del dispositivo y se marca
   `applied`. El contenido nunca se suelta en el mundo: viaja dentro del ítem, como en una caja de
   shulker. Si el servidor cae en medio, la reconciliación termina o deshace la operación.
6. **Colocar un ítem ligado.** `UPDATE … WHERE id=? AND world IS NULL`: solo la primera colocación de
   ese UUID toca una fila. Una copia toca cero, se confisca y se anota `device.copy-rejected`.

## 6. Hilos

- El mundo, las entidades y los inventarios solo se tocan en el hilo principal.
- SQL solo en «RPGRoll-Utilities-DB»: un hilo y una conexión, con cola.
- Los cálculos pesados y puros (árbol de autocrafteo, validación de ciclos de RV, informes) van en un
  pool pequeño y vuelven al principal con `Bukkit.getScheduler().runTask`.
- Ninguna tarea por dispositivo. Ningún `runTaskTimer` fuera del `Scheduler` y del volcado periódico.

## 6 bis. Máquinas de recetas (fase 4A)

Paquete `…utilities.machine` de la base. Desde la 4B-1, `utilities-machines` no tiene código de máquinas: trae sus
archivos de `blocks/`, el `recipes.yml` de las mejoras, su `config.yml` y su arte, e importa únicamente `…utilities.api`, la
Lib y su licencia (ver «Bloques en YAML»).

- **Tipo:** `MachineType` sirve para todas. Inventario de 18: 0–5 entradas (se usan las de `MachineSpec`), 6–11 salidas y
  12–15 mejoras. Corre cada 10 ticks y procesa de una vez los ticks transcurridos, aunque acabe varias operaciones.
- **Operación:** `MachineJob` (receta, operaciones a la vez, duración, RE por tick y progreso) se fija al empezar y va en
  `data["job"]`. Los ingredientes se gastan al terminar, en el mismo paso que entra la salida: en ningún momento hay ítems
  fuera del inventario.
- **Caras:** `data["faces"]`, seis letras en el orden norte, sur, este, oeste, arriba y abajo (`I` entra, `O` sale, `X`
  cerrada). De fábrica, todas entran. `ItemPusher` saca la salida al vecino de cada cara `O` si la cara del otro es `I` y
  los dos dueños pueden usar la máquina del otro. Nadie tira de una máquina: solo empuja el origen.
- **Guardado:** cada paso une origen y destino (`DeviceService.moved`) y el siguiente guardado, sea el volcado, el cierre
  de un menú, una rotura o la descarga de un chunk, los escribe a los dos en la misma transacción.
  Si la base rechaza el lote se reintenta fila por fila y esa garantía se pierde hasta el siguiente volcado bueno. Descargar
  un chunk sin dispositivos no guarda nada.
- **Recetas:** cada archivo conserva su última versión legible. `import: smelting` toma las recetas de horno de
  `minecraft` y `import: compression` los comprimidos; desde la 4C-2, `import: stonecutting` las del cortapiedras y
  `import: decompression` los comprimidos al revés. Funcionan pero no se publican en el recetario. Se releen con
  `/rpgu reload` y con `/minecraft:reload`.
- **Varias recetas con lo mismo (4C-2):** de un bloque el cortapiedras saca varias cosas. `MachineRecipes.variants` las junta
  por ingredientes y el reloj del menú elige (`MachineType.options`, `picked` y `pick`): clic izquierdo, la siguiente; derecho,
  la anterior. Lo elegido se guarda en `pick` y solo decide entre las que gastan lo mismo que ella; con otra cosa dentro, la
  primera que se pueda hacer. Entre las recetas propias de un archivo, dos con los mismos ingredientes siguen siendo `conflict`.
- **Reciclar (4C-2):** `recycle: {return-percent, scrap, items}` en el archivo de una máquina genera
  `<máquina>/recycle_<pieza>` después de leer todas las recetas. De cada ingrediente cuenta lo mínimo que gasta cualquier
  receta que haga la pieza, así que fabricar y reciclar pierde siempre; `gain` solo mira la chatarra. Una pieza con nombre
  propio, encantamientos u otros datos no entra (`RecipeItems.clean`).
- **Máquinas que trabajan con ítems (4D-1):** `WorkMachine` es lo común a todas (ranuras, mejoras, depósitos, caras y menú).
  `MachineType` hace recetas; `ItemMachineType` hace lo que diga su `ItemWork` (`RepairWork`, `EnchantWork`, `DisenchantWork`,
  `CraftWork`); `SorterType` reparte. `ItemWork.next` da un `Plan` con su clave: si lo de dentro cambia, la clave cambia y la
  operación empieza de cero. Todo se gasta y se entrega junto al terminar. Los `type` son `repairer`, `enchanter`,
  `disenchanter`, `crafter` y `sorter`.
- **Lo que se marca (4D-1):** el patrón y las marcas del clasificador son texto en `data` (`Samples`), nunca pilas: no se pueden
  perder ni sacar. Un ítem con nombre o datos se guarda por sus bytes; el patrón solo admite ítems sin tocar.
- **Mesa sin jugador (4D-1):** `Crafting` pide la receta al servidor, que solo mira el material. Por eso `CraftWork` descarta los
  patrones con ítems de Utilities y las recetas propias. El resultado se recuerda por patrón hasta `/rpgu reload`.
- **Pociones (4D-1):** el juego no enseña sus mezclas a los plugins, así que `Brewing` lleva la tabla y `import: brewing` da una
  receta por poción, con todos sus pasos. Una clave de poción es `POTION/swiftness`. Una poción que la tabla no conozca se
  avisa al arrancar y no se hace. Con `pick: strict`, si hay una elegida solo se hace esa, y el reloj enseña las que gastan
  todo lo de dentro o, si no hay ninguna, algo.
- **`disable-with` (4D-1):** un archivo se apaga si está instalado alguno de esos plugins, como con `enabled: false`.
- **Máquinas que tocan el mundo (4D-2):** están en `world/`. Las que trabajan por una cara (`MinerWork`, `PlacerWork`, `UserWork`,
  `FisherWork`) son un `ItemWork` más, `FrontWork`; `Front` guarda la cara en `data` y gira el display. Las de zona comparten
  `ZoneType`, que una vez por segundo pregunta a su `ZoneWork` (`ItemCollector`, `OrbCollector`, `Feeder`). `DetectorType` va aparte:
  su bloque es una diana, que da la señal. El mundo se ve por `FrontWorld` y `ZoneWorld`, así que las pruebas no lo necesitan.
  Los `type` son `miner`, `placer`, `user`, `fisher`, `collector`, `feeder` y `detector`.
- **Permisos en el mundo (4D-2):** todo va a nombre del dueño, que tiene que estar conectado, y se pregunta por el bloque o el ítem
  afectado. `Permits` pregunta una vez por sitio y pasada, y para tras 16 negativas.
- **Lo recogido del suelo (4D-2):** `u_absorbed` guarda el UUID de cada ítem u orbe recogido, y los de los que se le fusionaron, en la
  misma transacción que lo que entra en la máquina. Si tras una caída el mundo vuelve a traer uno, se borra al cargar. Lo de la
  sesión se olvida a la hora; lo de sesiones anteriores, a los 30 días.
- **Abonar (4D-2):** `Block.applyBoneMeal` de Paper 26.1 responde que no aunque el cultivo crezca. Vale `BlockFertilizeEvent`.
- **Sin la expansión:** sus máquinas colocadas se quedan quietas con su contenido en la base y vuelven al ponerla otra vez.

## 6 ter. Bloques en YAML (fase 4B-1)

Paquete `…utilities.block` de la base. Un plugin llama a `UtilitiesApi.registerBlocks(this)` y la base hace el resto.

- **Carpeta:** `plugins/<Plugin>/blocks/`, un archivo por bloque, en subcarpetas si se quiere; el id es el nombre del
  archivo y no puede repetirse. Al arrancar se copian los de serie del jar (`BlockFolder.syncDefaults`) salvo los que ya
  están en `blocks/.copied`: así uno borrado no vuelve con las actualizaciones. Quitar su línea y reiniciar lo devuelve.
- **Lo nuevo de cada versión** (`StockFiles` y `StockMerge`): al arrancar, `energy.yml`, `fluids.yml`, `materials.yml`, `recipes.yml`, los
  de `blocks/` y el archivo que una expansión pase a `registerRecipes` reciben lo que cambió en el jar. `.stock/` guarda lo último que se
  entregó; con eso, lo instalado y lo del jar se decide entrada por entrada: lo que el dueño no tocó se actualiza, lo que cambió se queda
  (y el log enseña la de serie si también cambió), lo que borró no vuelve y lo nuevo se añade. Una entrada (una receta, un material, los
  `ticks` de una máquina) va entera, nunca a medias. Solo se cambian sus líneas: comentarios y orden se quedan. El archivo de antes va a
  `backups/archivos-<fecha>/`. Uno que no se lee no se toca, se avisa y se reintenta. `config.yml`, `storage.yml`, `performance.yml`,
  `security.yml` y `command-words.yml` no entran: lo que les falte vale su valor por defecto. `lang/` toma del jar lo que falta.
- **Lectura:** `BlockFile.parse` da un `BlockDef` o el primer motivo (id, type, tier, slots, name, model, menu, craft,
  enabled). Un archivo malo se omite entero y los demás cargan. Tipos: `machine` y, desde la 4B-2, `tank` y `pump`; la base
  tiene también su carpeta `blocks/`, con los tres tanques y la bomba.
- **Registro:** cada bloque activo pasa a un `MachineSpec` (tier, entradas, salidas y una ranura por ingrediente) y a
  `registerDevice`. Sus recetas (`craft` y `machines.<id>`) entran en `RecipeLoader` como una fuente más, con su última
  versión buena, y se escalan con `blocks.energy-multiplier` y `blocks.time-multiplier` del `config.yml` del plugin.
- **Aspecto:** `BlockLook` (modelo, modelo en marcha y fondo del menú) sale del archivo, o del arte del jar del plugin
  (`items/<id>.json` y `font/menus/machine_<id>.json`), o del genérico de la base (`machine_generic`). Se cambia en
  caliente: `DeviceService.redraw` vuelve a dibujar las colocadas.
- **Recarga:** `/rpgu reload` aplica nombres, aspecto y recetas. Lo que cambia el tipo (crear o borrar archivos,
  `enabled`, `type`, `tier`, `slots`) espera al reinicio: `BlockRegistry.reload` compara con la foto del arranque
  (`BlockDef.Restart`) y lo avisa.
- **Ranuras de menos:** las que el archivo ya no tiene quedan escondidas (`MachineType.hiddenSlots`): no se ven, no se
  procesan ni se empujan, y su contenido sigue en la base. El arranque cuenta las máquinas afectadas
  (`DeviceRepository.countHidden`) y `/rpgu machine recover` lo entrega: de la memoria si la máquina está colocada y sana
  (`DeviceService.takeSlots`), o de la base antes de la máquina si está rota o en forma de ítem.
- **Validación:** `/rpgu blocks validate` y `/rpgu reload` listan los problemas con archivo e id.

## 6 quater. Fluidos (fase 4B-2)

Paquete `…utilities.fluid` de la base. Los líquidos son cifras en mB (1 000 = un cubo), no bloques del mundo.

- **Registro:** `fluids.yml` (`FluidsConfig`): id, nombre en tres idiomas, color del icono y, si los tiene, el cubo que lo lleva
  y el bloque del mundo que es. Se relee con `/rpgu reload`. Un fluido que ya no está se conserva en su depósito, sin uso.
- **Depósitos:** `FluidTanks`, uno por dispositivo, con los índices fijos de su tipo. Una máquina tiene siempre cuatro (0 y 1 de
  entrada, 2 y 3 de salida); los que su archivo no declara tienen capacidad 0 y quedan escondidos, con lo que llevaran dentro.
  Uno vacío solo admite lo que gasta alguna receta de esa máquina. Un fluido va al depósito de
  entrada que ya lo tiene, aunque esté lleno: dos depósitos de entrada no se llenan del mismo. Las salidas sí se reparten.
- **Guardado:** la tabla `u_device_fluid` se escribe en la misma transacción que los ítems y los datos del dispositivo, y viaja
  con él al romperlo. Solo se reescribe si cambió.
- **Caras:** las mismas que los ítems. `ItemPusher` busca el vecino, mira las caras y los permisos, y llama a `FluidPusher`,
  que pasa como mucho `fluid-transfer` mB por cara en cada empuje. Origen y destino se guardan juntos.
- **Cubos:** `Buckets` atiende las dos ranuras de cubo en cada tick (un cubo lleno a un depósito de entrada, uno vacío desde uno
  de salida) y el clic en el icono de un depósito con un cubo en el cursor. Un cubo entra o sale entero o no se mueve.
- **Recetas:** `fluid_inputs`, `fluid_outputs`, `catalyst` (tiene que estar, no se gasta) y `extra` (salidas con suerte). El
  líquido se gasta al terminar, con los ítems. Una receta sin ítems se elige con el reloj del menú (`data["recipe"]`). El
  control de ganancia (`GainCheck`, incremental: guarda las aceptadas como pasos sin repetir y solo mira lo alcanzable desde la
  candidata) cuenta los fluidos y da por seguras las salidas con suerte; `max-yield-per-raw` limita lo
  que da cada mineral bruto.
- **Tanque, bomba y generador:** `TankType`, `PumpType` y `CombustionGenerator` heredan de `OneTankType` (un depósito y dos
  ranuras de cubo) y comparten el menú `FluidDeviceMenu`.
- **Bomba:** mira su zona de la fuente más cercana a la más lejana (`PumpScan`), con un cursor en memoria y topes por tick: 512
  posiciones y 16 negativas de las protecciones. Solo quita fuentes de chunks cargados, con su dueño conectado y donde él
  podría romper. Parada también atiende sus cubos y empuja.

## 6 quinquies. Dispositivos de la base en YAML

Los 15 dispositivos que la base registraba en código (tres cables, cinco generadores, tres baterías, la estación de carga y las
tres mesas) son archivos de `utilities/src/main/resources/blocks/` y entran por `api.registerBlocks(this)`, como los tanques.

- **Tipos:** `BlockFile` lee ocho más: `cable`, `generator_fuel`, `solar`, `generator_lava`, `generator_combustion`, `battery`,
  `charging_station` y `table`. Sus cifras van a `BlockDef.numbers` y los combustibles a `BlockDef.fuels`; los dos entran en la
  foto de reinicio. Un campo que el tipo no usa se ignora.
- **Construcción:** `UtilitiesPlugin.energyType(def, …)` da la clase de cada tipo (`CableType`, `FuelGenerator`, `SolarPanel`,
  `LavaGenerator`, `CombustionGenerator`, `BatteryType`, `ChargingStation`, `TableType`). Carbón y biomasa son el mismo
  `FuelGenerator` con otros `fuels`.
- **Cifras:** los generadores escriben `re-per-tick` y lo suyo. Cables, baterías y estación siguen a `tiers` de `energy.yml`
  salvo que el archivo traiga `transfer` (y, en baterías y estación, `capacity`). `energy.yml` se queda con `network` y `tiers`; si uno instalado trae
  `coal`, `solar`, `lava`, `combustion` o `biomass`, el arranque avisa una vez por sección y no las usa.
- **Recetas:** el `craft` de cada archivo. Si un `recipes.yml` instalado ya trae la receta de ese id, gana `recipes.yml`
  (la primera fuente gana) y el `craft` se omite con el motivo `id`.
- **Mesas:** el tipo `table` solo admite `station_tech_basic`, `station_industrial` y `station_advanced`. La base pasa sus ids
  a `BlockRegistry` como obligatorios: si el archivo falta, está roto o apagado, `BlockRegistry.read` usa el del jar, lo
  apunta como problema `required` (lo enseñan `/rpgu validate` y el log) y no deja reinicio pendiente.
- **Aspecto de una copia sin `model`:** el del bloque de serie de su tipo (`BlockLook`): un cable, el de su nivel; una batería,
  la de su nivel; un generador de combustibles, `gen_coal`.

## 6 sexies. Máquinas de varios bloques (fase 4E)

Paquete `…utilities.multiblock`. Una máquina así es un `MachineType` con `Body` (patrón, operaciones por tanda y si un modelo grande
sustituye a las piezas). Las piezas son dispositivos `FrameType`, que no guardan nada.

- **Tipos de archivo:** `type: multiblock` (lo de `machine` más `operations`, `pattern`, `pieces`, `hide-pieces` y `from`) y
  `type: frame`. `pattern` va de abajo arriba, del frente al fondo y como la ve quien mira el frente; `C` es el controlador, abajo y en
  la fila de delante, y un espacio es un hueco. Hasta 7×7×7.
- **`Multiblocks`** decide si está entera. Mandan los bloques: `data` guarda `whole` en el controlador y `of` en cada pieza solo para
  saber qué modelo se enseña. `DeviceService.Presence` avisa de lo que llega, se va o se carga; se apuntan los controladores
  afectados y se comprueban juntos en la vuelta siguiente. Cada 100 ticks se miran todos, por la confianza y los bloques que estorban.
- **`Device.standing`:** `SINGLE`, `WAITING` (algún chunk sin cargar), `INCOMPLETE` o `WHOLE`. Solo trabaja y trata con sus vecinas
  si es `SINGLE` o `WHOLE` (`usable()`).
- **Un solo bloque para los demás:** `ChunkIndex.claim` apunta las piezas; `whole(pos)` da el controlador, `around(d, cara)` los vecinos
  de toda esa cara y `body(d)` sus posiciones. Los usan `ItemPusher`, los cables, el medidor, los menús y los clics. En la red de
  energía ocupa todas sus posiciones (`EnergyService.extent`) y cuenta una vez.
- **Modelos:** `<id>` es el controlador suelto, `<id>_whole` el conjunto parado y `<id>_on` en marcha. El grande se dibuja a un tercio de su
  medida mayor y `DeviceDisplays.shape` lo agranda y lo centra. El portador es una barrera: una rejilla se vería a través.
- **Plano:** el botón del menú y colocar el controlador enseñan un fantasma (`Ghost`) que solo ve esa persona, durante un minuto. Son
  entidades que no se guardan con el mundo.
- **`from`:** una máquina hace también las recetas de otras, a su coste y con su duración. Es de un solo nivel y se salta lo que no cabe.

## 6 septies. Tuberías (fase 5A)

El código está en la base (`…utilities.pipe`, `chest` y `network`); RPGRoll-Utilities-Transport trae los bloques, las recetas y el arte.

- **Red:** `network/DeviceGrid` es el grafo común de cables y tuberías: quién se une con quién (acceso, caras cerradas y máquinas de varios
  bloques). `Pipes` dice qué pieza une y cuál cuelga. Poner o quitar una pieza solo rehace lo suyo; en cada tick no se recalcula nada.
- **Reparto:** `PipeRoutes.send` entrega una pila al instante: primero los destinos de más prioridad y, dentro de ella, por turnos o al que menos
  tiene. `ItemPusher` la llama después de las máquinas pegadas a esa cara. `MachineType.pipeSlots` evita que un ingrediente llene las ranuras
  de los que faltan.
- **Extremos:** `EndWork` es lo que hacen el extractor, el insertador y el nodo, y por qué están parados (`Why`). Sin trabajo miran cada 20 y luego
  cada 40 ticks. `ChestPermit` guarda la última respuesta de las protecciones en `chest_ok`.
- **Cofres del juego:** todo pasa por `ChestStore`. Cada mitad lleva una `ChestMark` en sus datos (id, posición, última tanda confirmada y lo
  movido desde ella) que se escribe al final del tick, así que Paper la guarda siempre junto con el contenido. `ChestLedger` junta lo movido
  en tandas numeradas; van a `u_chest_move` en la misma transacción que las máquinas, una vez por segundo. Al cargar un chunk,
  `ChestLedger.correction` dice qué sumar o quitar al cofre. La historia se borra cuando el cofre lleva `chest-history-minutes`
  (`storage.yml`, 20) cargado con ella ya apuntada; la de uno quitado, a los 30 días.
- **Menús y medidor:** `EndMenu` sirve a los tres extremos, `NetMenu` enseña la red y `PipeStats` cuenta el último minuto en memoria.

### Conductos (fase 5B)

- **Una red por clase:** `Carry` es lo que se lleva (objetos, líquidos, experiencia, energía) y cada una tiene su `DeviceGrid`. `ConduitType` dice
  cuáles lleva; el universal es una pieza de las cuatro, y su energía va por `EnergyService` como un cable de su nivel. Qué cuelga de cada red
  sale de `DeviceType.usesFluid`: lo que la pieza puede usar, no lo que tiene fijado. `/rpgu reload` vuelve a colgar todo.
- **Reparto:** `FluidRoutes.send`, una por clase, lleva cada empuje de `FluidPusher` a las máquinas por turnos y luego a los tanques. Un tanque que
  también da a esa red no recibe de otro tanque: se lo pasarían sin parar. Lo que no encuentra destino espera 20 y luego 40 ticks por cara.
  `Hangers` recuerda lo que cuelga de cada red hasta que cambia.
- **Válvula:** `DeviceGrid` la trata como pieza aparte: une con sus vecinas sin fundirlas, así que es una red de una pieza. El envío salta de red en red
  por las abiertas y con cupo (`Valves`), una vez por cada una. El cupo va por segundos del reloj y suma los dos sentidos; vive en memoria.
- **Sin atascos:** `WorkMachine.pipeFluid` y `pipeSlots` solo dejan entrar por la red lo que combina con lo que la máquina ya tiene. A mano entra
  lo de siempre.
- **Nada en tránsito:** los mB salen de un depósito y entran en otro en el mismo tick, y los dos se guardan en la misma transacción.

### Enlaces, puentes y señales (fase 5C)

- **Cruces:** `Crossing` es lo que comparten `BridgeType` y `LinkType`: une como un cable. Un extremo es una pieza más de su red; el puente, de la
  de delante, y por detrás solo mira, así que las dos redes no se funden. `Hangers.reach` salta de una a otra en un solo sentido y `Crossings.lets` decide si pasa (botón, marcas, señal, distancia, mundo y permiso);
  para `PipeRoutes` y `FluidRoutes`, lo del otro lado es un destino más.
- **Enlaces:** `Links` lee en los datos del que envía los identificadores de sus receptores y los busca entre los cargados. Si falta el otro
  extremo, no pasa nada y queda el motivo. Los de un dueño, cargados o no, salen de una consulta en el hilo de la base al abrir la lista.
- **Energía:** cada extremo y el puente llevan una reserva de un segundo en `data["energy"]`. `EnergyService.cycle` reparte las redes y luego pasa de
  reserva a reserva. Los círculos se buscan solo cuando cambia la lista de caminos.
- **Guardar la energía junta:** el ciclo avisa de cada dispositivo al que le cambió (`onMoved`) y todos van en el siguiente guardado, aunque lo pida
  uno solo. Si no, descargar un lado del enlace dejaba su energía en la base sin haberla restado del otro.
- **Señales:** `Signals` mira en cada tick una décima parte de cada red; de una encendida, solo la pieza por la que le llega. También pone el
  estado de sus cables, que no se tickean. `BukkitWorldAccess` pregunta por
  la redstone y por los cables de señales en el mismo sitio, así que cada pieza la oye sin saber de dónde viene.

### Indexador (fase 5D)

- **Qué ve:** `NetChests` recorre la red desde el indexador, tubería a tubería y por los cruces que lo dejan, y apunta cada cofre con los chunks
  de su camino. Guarda el resultado hasta que la red cambie o pasen 5 s.
- **Leer:** `Session` es de un jugador. `StockReader` lee cofres con un tope de 2 ms por tick entre todos los menús abiertos y `Stock` junta los
  objetos iguales. Los cargados se releen solos mientras el menú está abierto.
- **Sacar:** `Withdraw` va por el mismo camino que un extractor: `ChestStore.take`, el jugador y el guardado en el mismo tick.
- **Lejos:** `FarChests` guarda en `u_index_link` qué cofres recuerda cada indexador y por qué chunks se llega, y en `u_index_chest` la foto de
  cada uno al descargarse. `FarFetch` carga los chunks del camino con `ChunkLoads`, comprueba que sigue unido, saca y los suelta.
- **Apuntes de los cofres:** `u_chest_move` se conserva `keep` ms también cuando el chunk vuelve: puede venir de la memoria del juego y no
  estar aún en el disco. Borrarlos antes duplicaba lo sacado si el servidor se caía.
- **Nombres:** `GameNames` baja de Mojang los nombres en español y portugués, comprueba su sha1 y los guarda en `names/`.

### Almacenes (fase 6A)

El código está en la base (`…utilities.store`, `device/Bins`); RPGRoll-Utilities-Storage trae los bloques, las recetas y el arte.

- **Cantidades grandes:** `Bins` guarda por compartimento un objeto y un `long`, en `u_device_bin` (v6). Va en la misma fila y transacción que el resto
  del dispositivo. Lo que no se puede leer, o sobra al bajar la capacidad, queda escondido y nunca se borra.
- **Lo común:** `StoreType` es lo que cumplen cajón, cofre y controlador: huecos, meter, sacar, contar y prioridad. Lo usan `PipeRoutes`, `NetChests`,
  `ItemPusher` y `StoreContainers`, que los publica por `ItemContainers`.
- **Compactador:** guarda en la forma menor. `Compacting` lee las parejas de las recetas del juego y de los comprimidos: solo las que van y vuelven.
- **Controlador:** `DrawerWall` recorre la pared pegada, hasta 128 piezas a 16 bloques. Un cajón que toca la red y además está en una pared cuenta una vez.
- **Reparto:** a igual prioridad va antes el almacén que ya tiene eso. `Priority.LAST`, que no se elige, es para papeleras y cajones que tiran lo que sobra.
- **Clics:** `DrawerClicks` en el frente y `FreeSlots` en las casillas de cofres y papeleras. Cada uno mira lo que hay de verdad antes de mover.
- **El jugador y la base, juntos:** `PlayerSaves` guarda a quien movió algo una vez por segundo, justo detrás de la base. Lo usa también el indexador.
- **Mejorar un cofre:** `DeviceService.retype` cambia el tipo en una transacción, con la pieza fuera de juego hasta que la base confirma.
- **Frentes:** `DrawerFronts` pone el objeto y la cifra solo con alguien a menos de 24 bloques, 20 cajones por tick, y los redibuja dos veces por
  segundo como mucho. No se guardan con el mundo.

### Discos y terminal (fase 6B)

Código en `…utilities.disk`, `index` y `store/MonitorType`; los bloques y el arte, en Storage.

- **Un disco:** `Disk` es su contenido (hasta 63 líneas, bytes contados) y `DiskStore` los que hacen falta en memoria, que manda sobre la base. Se guardan
  en `u_disk` y `u_disk_item` (v7) como acompañante (`Companion`) de los dispositivos, en su misma transacción y solo las líneas que cambiaron.
- **Número y llave:** los lleva el ítem (`DiskItems`). La llave cambia cada vez que sale de una unidad, y solo entra el ítem con la llave de la base. Un
  disco vacío no tiene número. Al arrancar, un disco que está en su hueco con su llave vuelve a su unidad aunque la base no lo diga.
- **La unidad** (`DriveType`) cumple `StoreType`: tuberías, indexador y lejanos la tratan como un cajón. No da ni recibe hasta que `DiskStore.load`
  responde, ni sin energía para la vuelta entera. `StoreType.version` evita releerla si no cambió, salvo por un paso con filtro.
- **En el suelo** (`DiskGuard`): ítem invulnerable y sin caducidad. Si se ve desaparecer, `lost_at`; `DiskRescue` da otro con llave nueva y
  `forgetLost` borra a los 30 días.
- **Guardar** (`Deposit`): lo contrario de `Withdraw`, con el orden del diseño y sin cargar chunks. **Permisos** (`TerminalAccess`): la lista de
  personas va en los datos de la terminal y manda sobre las piezas de su mismo dueño; lo demás se pregunta a las protecciones.
- **La inalámbrica** (`WirelessItem`, `WirelessReach`) abre el mismo menú y mira el alcance cada segundo.
- **El monitor:** `NetCounts` recuenta una vez por red y dueño cada 100 ticks, con 0,5 ms por tick como mucho entre todos. Si algo está a medio cargar, la
  señal se queda como estaba.
- **Frentes:** `BukkitFronts` dibuja cajones, monitores y unidades (`Fronted`). En la unidad se dibujan discos sin número, porque lo dibujado llega a todos.

### Pedidos (fase 6C)

Código en `…utilities.order`, `machine/Turn` y `gui/` (`CraftablesMenu`, `PlanMenu`, `WaysMenu`, `OrdersMenu`, `ProcessorMenu`); el bloque y el arte, en Storage.

- **Maneras** (`Ways`, `Way`): un solo catálogo con las recetas del juego, las de mesa y las de máquina. Se rehace la primera vez que hace falta tras una recarga.
- **El plan** (`Planner`): puro, fuera del hilo principal y con tope de pasos y de tiempo. Primero el camino barato; si falta algo, reparte entre maneras. `Asks`
  le da una copia de lo que hay y guarda en la terminal lo preferido y lo apartado.
- **El pedido** (`Order`) va entero en los datos de su procesador (`order`) y lo reunido, en sus cantidades (`Bins`): se guardan en la misma fila y viaja con el
  ítem. `Orders` lo lleva por tres estados: reunir, trabajar y guardar. Uno que reunía al caerse el servidor devuelve lo reunido.
- **Las máquinas** (`Floor`): pide turno, da dos tandas por delante, recoge y suelta. La reserva (`Turn`) va en los datos de la máquina, que cuenta ella misma lo hecho
  y lo que le falta. Procesador y máquina se marcan juntos y se guardan en la misma transacción: tras una caída, o están los dos cambios o ninguno.
- **Con reserva,** `MachineType` solo hace la receta del pedido, y `ItemPusher`, `PipeRoutes` y el menú no tocan sus casillas. Sin reserva, el camino de siempre.
- **Huérfanas:** `Floor.sweep` suelta cada 100 ticks las máquinas cuyo pedido ya no existe, y todas si Storage no está.
- **Volver a pedir** (`Orders.again`): el mismo pedido con un plan nuevo para el resto, que gasta antes lo que el procesador ya lleva.

### Contenedores de otros plugins

`com.sack.rpgroll.common.block.ItemContainers`, en RPGRoll-Lib 1.1.19. Un plugin publica los suyos y avisa cuando aparecen y desaparecen:

```java
ItemContainers.register(this, cell -> Optional.ofNullable(drawers.at(cell)).map(DrawerContainer::new));
// al colocarlo o cargarlo; UNLOADED y REMOVED se lanzan antes, con los objetos aún dentro
new ItemContainerEvent(new DrawerContainer(drawer), ItemContainerEvent.Change.APPEARED).callEvent();
```

`at` se llama a menudo: tiene que ser rápido y no cargar chunks. Si `data()` devuelve un `PersistentDataContainer` que se guarda a la vez que lo de
dentro, una caída se corrige igual que en un cofre. Con una Lib anterior Utilities arranca y no los ve.

## 7. Configuración en disco

```
plugins/RPGRoll-Utilities/
  config.yml  messages.yml (lang/)  gui.yml  storage.yml  energy.yml  progression.yml  research.yml
  integrations.yml  performance.yml  permissions.yml  security.yml  offline-simulation.yml
  resourcepack.yml  modules.yml
  recipes.yml (fase 3: recetas de las mesas)  fluids.yml (fase 4B-2)  blocks/ (tanques, bomba y los 15 dispositivos de la base)
  items/ blocks/ machines/ generators/ recipes/ materials/ fluids/ upgrades/ research/ tools/
  storage/ transport/ transmutation/ multiblocks/ resourcepack/ backups/ logs/
plugins/RPGRoll-Utilities-<Expansión>/   (sus propios YAML; Machines: blocks/, recipes.yml, config.yml y lang/)
```

- Cada YAML se valida al cargar. Un error se informa con archivo, ruta y motivo, y desactiva solo esa
  entrada.
- `/rpgu validate` vuelve a correr todos los validadores.
- Los perfiles de balance (casual, equilibrado, difícil, tecnológico, RPG) son conjuntos de overrides
  que no pisan valores ya editados sin `--force` y confirmación.

## 8. Bloques y modelos

- Portador vanilla + `ItemDisplay` con `item_model = rpgroll_utilities:<id>[/<estado>]`.
- Pack embebido en cada jar (`src/main/resources/resourcepack/`), registrado en SackResourcePack con
  `ModuleAssetSync.registerEmbeddedPack`.
- Sin SackResourcePack, el `resourcepack.yml` del núcleo permite exportar un zip para servirlo por otra vía.
- Fondos de menú: fuentes `rpgroll_utilities:menus/<id>` vía `MenuSkin`. Sin pack, los menús se ven
  con ítems vanilla.
  - Desde la fase 3 los dibujos van en el pack del jar: `utilities/art/fase3/fondos.py` los genera con la familia
    «forja» del generador de Sackito y debe ejecutarse después de `fase2/construir.py`, que borra el pack entero.
  - `menus.pack: auto` (`config.yml`) usa ese pack solo si SackResourcePack lo registró, y solo para quien lo tiene
    cargado: los demás ven el cofre normal (lo decide `InventoryGUI` con `MenuSkin.missing`). `""` los apaga y otro
    valor es el prefijo de otro pack, que se dibuja siempre.
  - Un fondo por menú (`main`, `table`, `recipes`, `access`, `confirm`, `admin_devices`) y uno por filas para el de un
    dispositivo (`device_1` a `device_6`). El catálogo y la ficha del visor comparten `recipes`.
  - Contenido: casillas de material y el ítem real encima. Iconos fijos: dibujo en el fondo y el ítem invisible con
    `skin.button`. Huecos: un marco en el fondo y el ítem visible encima (botones que cambian o no siempre salen).
- Cada máquina (fase 4A) tiene dos modelos, `<id>` y `<id>_on`, y su fondo `machine_<id>`, en el pack de su expansión. Ese
  pack comparte el namespace del de la base, así que ninguna ruta puede repetirse (`MachinesPackTest`).
- Las mesas (fase 3) son `DeviceType` sin inventario con el mismo portador (rejilla de cobre encerada) y modelo propio.
  La T2 y la T3 son consumidoras de la red con el `EnergySpec` de la fase 2.
