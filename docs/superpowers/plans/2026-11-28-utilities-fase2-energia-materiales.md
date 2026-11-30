# RPGRoll Utilities · Fase 2 (energía y materiales) — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** el plugin base `RPGRoll-Utilities` trae energía (RE) y materiales:
- redes de cables que reparten por prioridad y round robin;
- generadores de carbón, solar, lava y biomasa;
- baterías T1–T3;
- batería portátil y estación de carga;
- medidor;
- unos 30 materiales técnicos T1–T3 y bloques comprimidos exactos;
- arte de todas las piezas.

**Arquitectura:**
- Todo va en el módulo `utilities`, en los paquetes `…utilities.energy` y `…utilities.materials`. No hay módulos nuevos.
- La energía es un atributo opcional de `DeviceType`: un dispositivo con energía guarda su carga en `data["energy"]`. Así viaja con la fila, el volcado, el ítem ligado y la reconciliación de la Fase 1 sin tocar el esquema.
- El grafo de redes y el reparto son clases puras sin Bukkit, probadas a fondo. `EnergyService` las conecta con el ciclo de vida de los dispositivos y con el planificador.
- Los cables son dispositivos con el portador `BARRIER` y un solo `ItemDisplay`. Los brazos se dibujan con condiciones de `custom_model_data` y, al romperlos, sale un ítem normal que se apila.

**Tecnologías:** Paper API 26.1.1, Java 25, JUnit 5 + Mockito, sqlite-jdbc en las pruebas. Arte con la skill minecraft-models.

**Spec:**
- `docs/superpowers/specs/2026-11-25-rpgroll-utilities-design.md`, §5.3, §5.4, §5.5, §5.7 y §8.
- `docs/utilities/BALANCE.md` §1.
- `docs/utilities/FEATURES.md`, secciones Energía y Materiales.

**Decisiones de Sack (2026-11-28):**
1. Cable: barrera + un modelo. Sack lo mira en su cliente.
2. Cargador sí, con batería portátil.
3. Materiales: solo los técnicos T1–T3.
4. Arte ahora, con vistas previas para que las apruebe.

## Restricciones globales

- Las de la Fase 1 siguen vigentes:
  - paquete `com.sack.rpgroll.utilities` y namespace `rpgroll_utilities`;
  - `SafeMath` para toda cantidad;
  - nada de SQL en el hilo principal, y nada de mundo, entidades ni inventarios fuera de él;
  - ninguna tarea por dispositivo;
  - textos en `lang/es.yml`, `en.yml` y `pt_BR.yml`, sin texto fijo en el código;
  - no tocar `common/`.
- Energía en `long` y nunca `+`/`*` directos. Los valores de partida son los de BALANCE.md §1 y van en `energy.yml`:

  | Nivel | Capacidad | Transferencia |
  |---|---:|---:|
  | T1 | 10 000 RE | 100 RE/t |
  | T2 | 100 000 RE | 500 RE/t |
  | T3 | 1 000 000 RE | 2 000 RE/t |

  Generadores:
  - carbón: 20 RE/t, 1600 ticks por carbón o carbón vegetal, 16 000 por bloque de carbón;
  - solar: 4 RE/t de día, con luz de cielo 15 encima y sin tormenta;
  - lava: 40 RE/t, un cubo = 1000 mB = 20 000 RE (500 ticks), y devuelve el cubo vacío;
  - biomasa: 10 RE/t, 200 ticks por ítem orgánico de la lista de `energy.yml`.

  Regla: ningún renovable supera a uno de combustible del mismo nivel.
- La red reparte cada `energy.yml: network.interval-ticks` (10 por defecto) y multiplica las cantidades por los ticks transcurridos. La pérdida es `network.loss-percent` (0 por defecto).
- **Antes de cualquier `gradlew build`, `jar` o `shadowJar`, preguntar a Sack.** `./gradlew :utilities:test` sí se puede correr.
- Se trabaja en un worktree aparte, `E:\Dev\scratchpad\rpgroll-utilities-f2`, separado de `main`. No hay commits salvo que Sack los autorice; se usan instantáneas de árbol como en la Fase 1.
- La API pública solo crece. No se cambia la firma de nada que ya exista en `…utilities.api`.

## Foco de revisión

1. **Romper un cable en mitad de un reparto.** La red se parte en ese momento y la suma de energía no sube nunca: antes = después + pérdida (Tareas 2 y 4, `breakingMidCycleConservesEnergy`).
2. **Red repartida entre dos chunks y uno se descarga.** La mitad cargada sigue repartiendo sola. Al volver el chunk, se une otra vez sin duplicar nodos (Tarea 4, `unloadingOneChunkSplitsAndReloadRejoins`).
3. **Copias de la batería portátil** (clic central en creativo, o un fallo de duplicado). Todas comparten la misma reserva de la base; cargar una no crea energía en la otra (Tarea 8, `copiesShareOneReserve`).
4. **Valores extremos.** `energy set` con `Long.MAX_VALUE`, y un búfer lleno que recibe más. Nada se desborda ni pasa a negativo (Tareas 3 y 9, `extremeValuesSaturate`).
5. **Un material o un comprimido usado en una receta vanilla, un yunque, un telar o un intercambio con aldeano.** Se bloquea. Comprimir y descomprimir da exactamente lo que entró (Tarea 10, `vanillaStationsRejectUtilitiesItems` y `compressionRoundTripIsExact`).

---

## Mapa de archivos

```
utilities/src/main/java/com/sack/rpgroll/utilities/
  api/EnergyRole.java            PRODUCER, CONSUMER, STORAGE, CABLE
  api/EnergySpec.java            record(capacity, maxIn, maxOut, role, priority)
  api/ChargeableItems.java       API de ítems con energía (para Tools)
  api/DeviceType.java            + energy(), plainDrop()
  energy/EnergyGraph.java        grafo incremental (puro)
  energy/EnergyDistributor.java  reparto (puro)
  energy/EnergyService.java      ciclo de vida + tick de redes
  energy/EnergyConfig.java       lee energy.yml
  energy/CableType.java  CableDisplays.java
  energy/generator/{CoalGenerator,SolarPanel,LavaGenerator,BiomassGenerator}.java
  energy/storage/BatteryType.java
  energy/charge/{ItemEnergyRepository,ChargingStation,PortableBattery}.java
  energy/EnergyMigrations.java   módulo "energy": u_item_energy
  energy/EnergyMeter.java
  materials/{MaterialItems,MaterialsConfig,CompressionRecipes,VanillaGuardListener}.java
src/main/resources/
  energy.yml  materials.yml  resourcepack/…
```

---

### Task 1: Contratos de energía

**Archivos:**
- Crear: `api/EnergyRole.java`, `api/EnergySpec.java`.
- Modificar: `api/DeviceType.java`, `registry/UtilitiesRegistry.java`.
- Pruebas: `registry/UtilitiesRegistryTest.java`, `energy/EnergySpecTest.java`.

**Interfaces:**
- Produce:
  - `enum EnergyRole { PRODUCER, CONSUMER, STORAGE, CABLE }`.
  - `record EnergySpec(long capacity, long maxIn, long maxOut, EnergyRole role, int priority)`. El constructor rechaza negativos y lanza `IllegalArgumentException`.
  - En `DeviceType`, `default EnergySpec energy() { return null; }`: null = sin energía.
  - En `DeviceType`, `default boolean plainDrop() { return false; }`: true = al romperlo sale `create(type,1)` y se borra la fila. Solo vale con `inventorySize()==0` y un rol `CABLE` o sin energía.
  - `static long EnergySpec.stored(DeviceView d)`: lee `data("energy")`. Si falta o está corrupto, da 0.
  - `static void EnergySpec.setStored(DeviceView d, long v)`: recorta a `[0, capacity]` y escribe solo si cambió.

- [ ] Prueba `specRejectsNegativeValues`.
- [ ] Prueba `storedReadsZeroWhenMissingOrCorrupt`.
- [ ] Prueba `setStoredClampsAndSkipsUnchanged`: no marca sucio si el valor no cambia.
- [ ] Prueba `registryRejectsPlainDropWithInventory`.
- [ ] Implementar. Correr `./gradlew :utilities:test`: todo en verde, incluidas las 182 de antes.

### Task 2: Grafo de redes

**Archivos:**
- Crear: `energy/EnergyGraph.java`.
- Prueba: `energy/EnergyGraphTest.java`.

**Interfaces:**
- Consume `BlockPos` de la Fase 1.
- Produce la clase `EnergyGraph` (pura, sin Bukkit):
  - `void add(BlockPos p, EnergyRole role, long cableTransfer)`
  - `void remove(BlockPos p)`
  - `Optional<Network> networkOf(BlockPos p)`
  - `Collection<Network> networks()`
- Produce `Network`:
  - `id()`
  - `cables()`
  - `producers()`, `consumers()`, `storages()`
  - `long throughput()`

**Comportamiento:**
- Dos posiciones se conectan si son vecinas por cara.
- Un dispositivo con energía solo se conecta a cables, y dos dispositivos pegados sin cable no forman red. Un dispositivo puede estar en varias redes a la vez. Ruling: así no se reparte dos veces sin cable.
- `add` une las redes vecinas.
- `remove` hace una búsqueda en anchura (BFS) solo desde los vecinos de la pieza quitada.
- `throughput()` es la transferencia del cable más lento de la red. Ruling: es la «capacidad de paso» de §5.4.

- [ ] Prueba `addingACableJoinsNeighbourNetworks`.
- [ ] Prueba `removingTheMiddleOf200CablesSplitsInTwo`: 200 en línea, quitar el 100 → 2 redes con 99 y 100 cables.
- [ ] Prueba `removeOnlyVisitsTheAffectedComponent`: contar los nodos visitados; otra red de 1000 cables no se recorre.
- [ ] Prueba `devicesTouchingOnlyEachOtherFormNoNetwork`.
- [ ] Prueba `throughputIsTheSlowestCable`.
- [ ] Implementar y correr las pruebas.

### Task 3: Reparto

**Archivos:**
- Crear: `energy/EnergyDistributor.java`.
- Prueba: `energy/EnergyDistributorTest.java`.

**Interfaces:**
- Produce `static Result distribute(List<Node> producers, List<Node> consumers, List<Node> storages, long throughput, long elapsedTicks, int lossPercent, int rrOffset)`.
- `Node` es un record mutable con estos campos: `long stored`, `EnergySpec spec`, `Object key`.
- `Result` es un record: `moved`, `lost`, `nextRrOffset`.

**Algoritmo:**
1. **Oferta.** Cada productor ofrece `min(stored, maxOut×elapsed)`. Después, los almacenes ofrecen lo mismo si hace falta.
2. **Tope de la red.** El total que se mueve es como mucho `throughput×elapsed`.
3. **Demanda.** Los consumidores, ordenados por `priority` descendente, piden `min(capacity−stored, maxIn×elapsed)`. Dentro de una misma prioridad, el reparto es round robin desde `rrOffset`, con la división entera exacta y el resto por turnos.
4. **Sobrante.** Lo que sobra de los productores va a los almacenes.
5. **Pérdida.** Es `moved×lossPercent/100`, redondeada hacia abajo, y se descuenta del lado del que recibe.

Un almacén nunca se paga a sí mismo.

**Pruebas:**
- [ ] `higherPriorityIsServedFirst`.
- [ ] `equalPriorityIsRoundRobinAcrossCycles`: 3 consumidores, oferta 10. En tres ciclos, cada uno recibe 10.
- [ ] `neverCreatesEnergy`: con 1000 casos aleatorios de semilla fija, la suma antes es igual a la suma después más la pérdida.
- [ ] `throughputCapsTheCycle`.
- [ ] `storageAbsorbsSurplusAndCoversDeficit`.
- [ ] `extremeValuesSaturate`: capacidad y stored con `Long.MAX_VALUE`, y elapsed 1e9.
- [ ] Implementar y correr las pruebas.

### Task 4: EnergyService

**Archivos:**
- Crear: `energy/EnergyService.java`, `energy/EnergyConfig.java`, `resources/energy.yml`.
- Modificar:
  - `UtilitiesPlugin.java`: crea el servicio, lo recarga en `reload` y añade `energy.yml` a `validateConfigs`.
  - `device/DeviceService.java`: avisa de activar y desactivar. Hoy `activate` y la descarga son los puntos únicos.
  - `scheduler/UtilitiesScheduler.java`: una tarea de sistema.
- Prueba: `energy/EnergyServiceTest.java`.

**Interfaces:**
- Consume:
  - `EnergyGraph` y `EnergyDistributor`;
  - `Device`;
  - `EnergySpec.stored/setStored`;
  - `TickRegistry`.
- Produce:
  - `EnergyService.onActivate(Device)` y `onDeactivate(Device)`, en el hilo principal;
  - `Optional<NetworkInfo> networkAt(BlockPos)`, con estos datos: nodos, almacenado, capacidad, lo movido en el último ciclo y el throughput.
  - `UtilitiesScheduler.addSystemTask(String name, int intervalTicks, LongConsumer task)`. La tarea entra en el mismo presupuesto y en el mismo round robin. En `DegradeLevel.SLOW` dobla el intervalo y en `PAUSE` no se pausa, porque la red es esencial.

**Comportamiento:**
- Todo dispositivo con `energy()!=null` entra en el grafo al activarse y sale al desactivarse: al descargar el chunk, al romperlo, con `remove` o con `evict`.
- Cada ciclo construye los `Node` desde los dispositivos, llama a `distribute` y escribe con `setStored`.
- Un dispositivo `busy` (con una rotura en curso) no participa.
- `energy.yml` se valida al arrancar y en `reload`. Un valor inválido se registra en el log y se queda el de por defecto.

**Pruebas:**
- [ ] `activationJoinsAndDeactivationLeaves`.
- [ ] `breakingMidCycleConservesEnergy`.
- [ ] `unloadingOneChunkSplitsAndReloadRejoins`.
- [ ] `busyDevicesAreSkipped`.
- [ ] `energyPersistsThroughRowRoundTrip`: `toRow` → `fromRow` conserva `data["energy"]`.
- [ ] Implementar y correr las pruebas.

### Task 5: Cable

**Archivos:**
- Crear: `energy/CableType.java`, `energy/CableDisplays.java`.
- Modificar:
  - `device/DeviceListener.java`: clic izquierdo sobre un portador `BARRIER` registrado = romper, igual que `FurnitureListener.onInteract`, con los mismos permisos y la misma protección que `onBreak`.
  - `device/DeviceService.java`: la rama de `plainDrop` en `breakDevice` borra la fila, suelta `create(type,1)` y audita `device.break`. No pasa por el diario de ítem ligado, porque no hay contenido.
  - `device/DeviceDisplays.java`: permite fijar flags de `CUSTOM_MODEL_DATA` en el ítem del display.
- Prueba: `energy/CableTypeTest.java`, `device/DeviceListenerTest.java` (ampliada).

**Interfaces:**
- Produce `CableType(int tier)`, con ids `energy_cable_t1`, `_t2` y `_t3`. El portador es `BARRIER`, `plainDrop()=true` y `energy()` da el rol `CABLE` con la transferencia del nivel.
- Produce `CableDisplays.refresh(BlockPos)`: calcula 6 flags en orden N, S, E, W, UP, DOWN. Un flag vale true si en esa cara hay un cable o un dispositivo con energía. Se llama al poner o quitar cualquier pieza con energía en la posición y en sus 6 vecinas, y al cargar el chunk.
- Escala del display: 1.0. Los dispositivos siguen en 1.002.

**Pruebas:**
- [ ] `cableBreakDropsAStackablePlainItemAndDeletesTheRow`.
- [ ] `leftClickOnBarrierCarrierBreaksWithPermission`, y sin permiso no hace nada.
- [ ] `connectionFlagsFollowNeighbours`.
- [ ] `cableNeverProducesABoundItem`.
- [ ] Implementar y correr las pruebas.

### Task 6: Generadores

**Archivos:**
- Crear `energy/generator/{CoalGenerator,SolarPanel,LavaGenerator,BiomassGenerator}.java`.
- Pruebas en `energy/generator/*Test.java`.

**Interfaces:**
- Produce cuatro `DeviceType`: `gen_coal` (T1), `solar_panel` (T1), `gen_lava` (T1) y `gen_biomass` (T1).
- Cada uno tiene `energy()`: rol `PRODUCER`, capacidad T1 y `maxOut` igual a la transferencia T1.
- `tickInterval()` es 20.
- `tick(device, elapsed)`:
  - Quema combustible de su inventario de 9 ranuras y lleva los ticks de quemado restantes en `data["burn"]`.
  - Produce `rate×ticks quemados`, con saturación, en su búfer.
  - Se pone `ON` mientras quema y `OFF` sin combustible.
  - `model(ON)` da `rpgroll_utilities:<id>_on`.
- Lava: consume un cubo de lava de una ranura y pone un cubo vacío en esa misma ranura.
- Biomasa: solo acepta lo que está en `energy.yml: biomass.items`. Ese tipo de filtro, y cualquier otro, se aplica en `insert` del inventario.
- Solar: la condición se evalúa en el hilo principal (hora, `getLightFromSky()==15` del bloque de encima, `!hasStorm()`). No tiene inventario.
- Con el búfer lleno, no quema. Nunca tira combustible.

**Pruebas:**
- [ ] `coalBurnsAndProducesExactly`: un carbón = 32 000 RE, en varios ticks con elapsed variable.
- [ ] `lavaReturnsAnEmptyBucket`.
- [ ] `biomassRejectsNonOrganicItems`.
- [ ] `solarOnlyInDaylightOpenSky`.
- [ ] `fullBufferPausesBurning`.
- [ ] `renewableNeverBeatsFuelOfSameTier`: lee `energy.yml` y lo comprueba.
- [ ] Implementar y correr las pruebas.

### Task 7: Baterías y menú de energía

**Archivos:**
- Crear `energy/storage/BatteryType.java`.
- Modificar:
  - `gui/DeviceMenu.java`: añade la línea de energía cuando `energy()!=null`;
  - `registry/UtilitiesItems.java`: añade la carga a la lore del ítem ligado cuando el tipo tiene energía;
  - los tres archivos de idioma.

**Interfaces:**
- Produce `BatteryType`, con estos tres:

  | Id | Nivel | Capacidad | Transferencia |
  |---|---|---:|---:|
  | `energy_cell` | T1 | 10 000 | 100 |
  | `battery_bank` | T2 | 100 000 | 500 |
  | `accumulator_industrial` | T3 | 1 000 000 | 2 000 |

  El rol es `STORAGE`, sin inventario y sin tick propio.
- En FEATURES, `energy_cell` cambia de T2 a T1. Ruling: es la batería T1 de la fase.
- El menú enseña `menu.device.energy`: «{stored} / {capacity} RE» y una barra de 10 segmentos. Se refresca cada 20 ticks mientras está abierto, con un solo temporizador para todos los menús abiertos y no uno por menú.

**Pruebas:**
- [ ] `brokenChargedBatteryKeepsItsEnergyInTheBoundItem`: romper y volver a colocar conserva `data["energy"]`.
- [ ] `boundItemLoreShowsCharge`.
- [ ] `energyLineAppearsOnlyForEnergyDevices`.
- [ ] Implementar y correr las pruebas.

### Task 8: Batería portátil y estación de carga

**Archivos:**
- Crear:
  - `api/ChargeableItems.java`;
  - `energy/charge/{ItemEnergyRepository,ChargingStation,PortableBattery}.java`;
  - `energy/EnergyMigrations.java` (módulo `"energy"`).
- Modificar `UtilitiesPlugin.java`: registra las migraciones y la API en `ServicesManager`.

**Interfaces:**
- Produce `ChargeableItems`:
  - `Optional<UUID> idOf(ItemStack)`
  - `long capacity(ItemStack)`
  - `CompletableFuture<Long> stored(UUID)`
  - `long cachedStored(UUID)`
  - `long insert(UUID, long, boolean simulate)`
  - `long extract(UUID, long, boolean simulate)`

  Todo en el hilo principal sobre una caché en memoria. La caché se carga al ver el UUID y se vuelca en el lote de 30 s por el hilo de la base.
- Migración v1 del módulo `energy`: `CREATE TABLE IF NOT EXISTS u_item_energy(id <shortText> PRIMARY KEY, stored BIGINT NOT NULL, updated_at BIGINT NOT NULL)`.
- `battery_portable` es un ítem, no un dispositivo:
  - PDC `rpgroll_utilities:id=battery_portable`, más `rpgroll_utilities:charge=<UUID>`, que se crea al darlo;
  - capacidad T1, 10 000 RE;
  - la lore muestra la carga en caché y se actualiza cuando la estación la toca.
- `charging_station` (T1) es un dispositivo:
  - rol `CONSUMER` cuando llena y `PRODUCER` cuando vacía;
  - una ranura (inventario de 9; la ranura 0 es la de carga y el resto se bloquea en `insert`);
  - mueve hasta 100 RE/t entre su búfer y el ítem de la ranura 0;
  - cambia de modo con un botón del menú, y el modo se guarda en `data["mode"]`.
- Copias: dos ítems con el mismo UUID comparten la reserva. Ruling: así ninguna copia crea energía y no hace falta invalidar copias (§5.7 lo permite).

**Pruebas:**
- [ ] `copiesShareOneReserve`.
- [ ] `stationFillsAndDrainsWithinRate`.
- [ ] `reserveSurvivesRestart`: la caché se vuelca, el repositorio se reabre con SQLite real y el valor sigue igual.
- [ ] `stationRejectsNonChargeableItems`.
- [ ] Implementar y correr las pruebas.

### Task 9: Medidor y comandos

**Archivos:**
- Crear `energy/EnergyMeter.java`.
- Modificar `command/RpguAdminCommands.java`, `command-words.yml` y los idiomas.

**Interfaces:**
- `energy_meter` es un ítem de mano (PDC `id=energy_meter`). Clic derecho sobre un cable o un dispositivo con energía muestra en el chat el `NetworkInfo` de su red. Si es un dispositivo, muestra además su carga y su rol. No coloca nada.
- `/rpgu admin energy set|add <cantidad>`, mirando a un dispositivo con energía. Pasa por `setStored`, con saturación, y audita `energy.admin.set` o `energy.admin.add`.
- `/rpgu admin network inspect`, mirando a un cable. Muestra `NetworkInfo` y los 5 nodos con más energía.
- Permisos: `rpgutilities.energy.use` para el medidor y `rpgutilities.admin` para los comandos.
- La GUI de redes (`core_menu_network`) queda para más adelante y se anota en FEATURES.

**Pruebas:**
- [ ] `setAndAddSaturate`, también con `Long.MAX_VALUE`.
- [ ] `meterShowsNetworkTotals`.
- [ ] `commandsRequireAdmin`.
- [ ] Implementar y correr las pruebas.

### Task 10: Materiales y compresión

**Archivos:**
- Crear `materials/{MaterialItems,MaterialsConfig,CompressionRecipes,VanillaGuardListener}.java` y `resources/materials.yml`.
- Modificar `UtilitiesPlugin.java`: `Things.give` también da los materiales.

**Interfaces:**
- `MaterialItems`:
  - `create(String id, int amount)`
  - `idOf(ItemStack)` (el mismo PDC `rpgroll_utilities:id`)
  - `ids()`
- Antes de elegir el material base, mirar cómo lo hace RPGRoll-Items y usar lo mismo. Si allí no hay nada, el base es `PAPER`. El modelo es `rpgroll_utilities:<id>` y el nombre sale de `material.<id>.name`.
- Materiales (30), en `materials.yml` con su nivel:
  - polvos: `dust_iron`, `dust_gold`, `dust_copper`, `dust_coal`, `dust_diamond` y `dust_obsidian`;
  - piezas T1: `plate_metal`, `gear`, `screw`, `rod`, `wire`, `coil`, `circuit_basic` y `casing_basic`;
  - metales y piezas T2: `ingot_steel`, `ingot_bronze`, `alloy_conductive`, `alloy_reinforced`, `plate_industrial`, `circuit_advanced`, `motor`, `piston_industrial`, `cell_component`, `electronic_component` y `casing_industrial`;
  - T3: `processor`, `processor_advanced`, `casing_advanced`, `crystal_energy` y `alloy_ender`.
- Comprimidos:
  - Bases de `materials.yml`: `cobblestone`, `dirt`, `gravel`, `sand`, `netherrack` y `cobbled_deepslate`.
  - Ids `compressed_<base>_x<n>`, con n de 1 a 5. x1 = 9 bases y cada nivel = 9 del anterior. x5 es el `compressed_adv` de FEATURES.
  - Recetas vanilla con `Bukkit.addRecipe`: una con forma de 3×3 `ExactChoice` → 1, y una sin forma 1 → 9.
  - Las claves son `rpgroll_utilities:compress_<id>` y `decompress_<id>`, y se quitan al deshabilitar.
  - Los comprimidos no se pueden colocar: se cancela `BlockPlaceEvent` si el ítem tiene un id de materiales.
- `VanillaGuardListener` anula el resultado si algún ingrediente lleva `rpgroll_utilities:id` y la receta no es de `rpgroll_utilities`:
  - `PrepareItemCraftEvent`;
  - `PrepareResultEvent` (yunque, afiladora, herrería, cartografía, telar, cortapiedras);
  - el uso como combustible de horno;
  - y cancela el intercambio con aldeanos que pida un ítem nuestro.

**Pruebas:**
- [ ] `compressionRoundTripIsExact`: 9^5 bases → x5 → otra vez bases da el mismo número.
- [ ] `vanillaStationsRejectUtilitiesItems`.
- [ ] `compressedItemsCannotBePlaced`.
- [ ] `allThirtyMaterialsHaveNamesInAllLanguages`.
- [ ] `recipesAreRemovedOnDisable`.
- [ ] Implementar y correr las pruebas.

### Task 11: Arte

**Archivos:**
- Crear `utilities/art/fase2/` con la spec Python de minecraft-models y `src/main/resources/resourcepack/assets/rpgroll_utilities/…`.
- Modificar `UtilitiesPlugin.java`: `ModuleAssetSync.registerEmbeddedPack(this)`, como `StructuresPlugin:171`.
- Vistas previas en `E:\Dev\RPGRoll\docs\utilities\arte\fase2\*.png`.

**Contenido:**
- Modelos de bloque de los 4 generadores, cada uno con su estado `_on`.
- Las 3 baterías y la estación de carga.
- Los cables T1–T3, cada uno en un solo item definition `minecraft:composite`: el núcleo, más 6 brazos dentro de `minecraft:condition` con `property: minecraft:custom_model_data` e `index` 0..5, en el orden de la Tarea 5.
- Ítems de mano: el medidor y la batería portátil.
- Los 30 materiales.
- Los comprimidos: una textura por base, con un marco que oscurece por nivel.
- Estilo de §8: T1 madera, cobre y piedra; T2 acero y engranajes; T3 circuitos y cristal.

**Pasos:**
- [ ] La prueba `everyRegisteredIdHasAModel` recorre los ids de dispositivos y materiales, más los `_on`, y comprueba que exista su item definition en el pack.
- [ ] Generar con la skill. Comprobar las vistas previas PNG de cada pieza.
- [ ] El controlador manda las vistas a Sack. Su aprobación no frena las demás tareas, pero sin ella no se compila el jar de venta.

### Task 12: Banco y documentos

Este paso necesita el sí de Sack antes de compilar `./gradlew :utilities:jar -Prpgroll.dev=true`.

**Banco:**
- Reutiliza `E:\Dev\scratchpad\utilities-qa-20261126` y el contenedor `utilities-qa`, siguiendo su `CONTINUAR.md` y el mismo método de colocación masiva que la carga de la Fase 1.
- Bots en 26.1.2-74 y RCON en 26.3-262.

**Criterios de aceptación de PROJECT_PLAN:**
1. Una red de 200 cables reparte bien por prioridad y round robin.
2. Romper un cable a la mitad parte la red en dos sin recalcular el resto.
3. La energía persiste tras reiniciar, también tras `docker kill`, con la pérdida de hasta 30 s documentada.
4. Comprimir y descomprimir es exacto.

**Más pruebas en el banco:**
- Rotura de un cable con clic izquierdo por un bot.
- MSPT con 1200 dispositivos más 20 redes de 100 nodos, según la carga de referencia de §9, anotado en `perf/fase2.md`.
- **Sack mira en su cliente** los cables, los generadores encendidos y apagados, y las vistas.

**Documentos:**
- FEATURES: las filas de esta fase con su estado real.
- DEVELOPMENT_STATUS.
- CHANGELOG «0.2.0 (sin publicar)».
- BALANCE, si cambió algún valor.
- QA.md.

**Fallos:** se anotan con su reproducción y los arregla el controlador aparte, como en la Fase 1.
