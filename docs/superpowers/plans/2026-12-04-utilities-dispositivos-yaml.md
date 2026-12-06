# RPGRoll Utilities · Dispositivos de la base en YAML — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** los 15 dispositivos de la base que siguen en código pasan a `utilities/src/main/resources/blocks/<id>.yml`, con sus números, y funcionan igual que hoy.

**Arquitectura:**
- `BlockFile` aprende ocho tipos nuevos: `cable`, `generator_fuel`, `solar`, `generator_lava`, `generator_combustion`, `battery`, `charging_station` y `table`. Lee sus números a `BlockDef.numbers` y la lista de combustibles a `BlockDef.fuels`. Los dos entran en la foto de reinicio.
- Cada clase de tipo se construye desde un `BlockDef` y un `Supplier<BlockLook>`, como `TankType` y `PumpType`. `CoalGenerator` y `BiomassGenerator` se funden en `FuelGenerator`, que pasa a ser concreta.
- `UtilitiesPlugin` deja de registrar estos tipos a mano: salen de `api.registerBlocks(this)`. `energy.yml` se queda con `network` y `tiers`. Las recetas de estos bloques pasan al `craft` de su archivo.

**Tecnologías:** Paper API 26.1.1, Java 25, JUnit 5 + Mockito. Sin arte nuevo.

**Spec:** `docs/superpowers/specs/2026-12-04-utilities-dispositivos-yaml-design.md` (aprobado por Sack el 2026-12-04). Detrás, el diseño de la 4B (`docs/superpowers/specs/2026-12-03-utilities-fase4b-fluidos-design.md`) y el plan de la 4B-1 para todo lo que ya hacen los bloques en YAML.

**Decisiones mías para este plan (Sack puede cambiarlas al revisarlo):**
1. **Un campo que el tipo no usa se ignora**, como en la 4B-1 (por ejemplo `capacity` en un cable). La spec decía «se omite»; la 4B-1 nunca lo hizo y cambiarlo rompería archivos que hoy valen. La spec se corrige.
2. **Las mesas no pueden faltar.** Si el archivo de una de las tres mesas falta, está roto o está apagado, se usa la copia del jar y se avisa en el log. Sin mesa de nivel 1 no se podría fabricar nada.
3. **Aspecto de una copia sin `model`:** el arte del bloque de serie de su tipo. Un cable usa el cable de su nivel; una batería, la de su nivel; un generador de combustibles, `gen_coal`. No hace falta arte genérico nuevo.
4. **`menu` solo cuenta** en el generador de combustión (fondo `fluid_device`) y en las mesas (fondo `table`). Los demás menús eligen fondo por tamaño, como hoy.
5. **Cables, baterías y estación de carga de serie no escriben `capacity` ni `transfer`:** siguen a `tiers` de `energy.yml`, como hoy. Los generadores sí escriben sus números, porque salen de `energy.yml`.
6. **Receta repetida:** si un `recipes.yml` ya instalado trae la receta de uno de estos bloques, gana `recipes.yml` y el `craft` del archivo se omite con el motivo `id`. Es la regla actual de `RecipesConfig` (la primera fuente gana).

## Restricciones globales

- Siguen vigentes las de las fases 1–4B-2:
  - paquete `com.sack.rpgroll.utilities`; namespace `rpgroll_utilities`;
  - `SafeMath` y `long` para la energía;
  - nada de SQL en el hilo principal;
  - ninguna tarea por dispositivo ni por menú;
  - textos en `lang/es.yml`, `en.yml` y `pt_BR.yml`;
  - no tocar `common/`, `recipes/` ni `machines/`;
  - en `…utilities.api` solo se añade.
- **Los ids no cambian:** `energy_cable_t1`–`t3`, `gen_coal`, `gen_biomass`, `solar_panel`, `gen_lava`, `gen_combustion`, `energy_cell`, `battery_bank`, `accumulator_industrial`, `charging_station`, `station_tech_basic`, `station_industrial` y `station_advanced`.
- **Las cifras de serie son las de hoy** (tabla de la Tarea 3). Cambiar una es un fallo.
- Fuera: `DebugBufferType`, `PortableBattery` y `EnergyMeter`, que siguen en código.
- **Antes de cualquier `gradlew build`, `jar` o `shadowJar`, preguntar a Sack.** `./gradlew :utilities:test :utilities-machines:test` sí se puede correr.
- **Worktree:** uno nuevo, `E:\Dev\scratchpad\rpgroll-utilities-dy`, desde el `main` del momento (hoy `8cd648b8`).
  - Sin commits salvo que Sack los autorice: cada tarea acaba con una instantánea de árbol.
  - No se tocan los worktrees f2, f3, f4, f4b ni f4b2.
- **Banco:** uno nuevo, `utilities-qa-dy`, con copias de `utilities-qa-world-f4-2612` y `utilities-qa-db-f4-2612` (26.1.2, donde se mueven los bots) y puertos 25685–25688. Los demás bancos se quedan como están.

## Foco de revisión

1. **Una mesa borrada, rota o apagada.** Se espera que las tres mesas sigan existiendo, que se avise y que las recetas sigan cargando. (Tarea 4: `missingTableComesFromTheJar`.)
2. **Un dispositivo ya colocado tras actualizar.** Conserva su energía, su inventario, el quemado en curso (`data["burn"]`) y su líquido. (Tarea 5: banco, paso `energia`.)
3. **Un generador copiado con `re-per-tick` mayor que su búfer.** Nunca produciría nada: el archivo se omite con `re-per-tick`. (Tarea 1: `rateAboveTheBufferIsRejected`.)
4. **Un `energy.yml` viejo con las secciones de generadores editadas.** No puede ignorarse en silencio: avisa en el log con el archivo nuevo de cada sección. (Tarea 3: `oldGeneratorSectionsAreReported`.)
5. **Un cable copiado sin `model`.** Se ve como el cable de su nivel, con brazos, y se conecta con los de serie. (Tarea 2: `copiedCableLooksLikeItsTier`; Tarea 5: paso `copia`.)

---

### Task 1: `BlockFile` lee los tipos nuevos

**Archivos:**
- Modificar: `block/BlockFile.java`, `block/BlockDef.java`, `lang/{es,en,pt_BR}.yml`.
- Pruebas: `block/BlockFileTest.java`.

**Interfaces:**
- Produce:
  - `BlockDef` gana `Map<String, Long> numbers` y `Map<String, Long> fuels` (claves: nombre de `Material` en mayúsculas). Constructor nuevo con los dos al final; el de hoy los pasa vacíos. Los dos entran en `BlockDef.Restart`.
  - `BlockFile.TYPES` = los tres de hoy más `cable`, `generator_fuel`, `solar`, `generator_lava`, `generator_combustion`, `battery`, `charging_station` y `table`.
  - `static final Map<String, Integer> BlockFile.TABLES = {station_tech_basic: 1, station_industrial: 2, station_advanced: 3}`.

**Campos por tipo** (`buffer` = `energy.applyAsLong(tier)`; un número que falta y tiene valor por defecto no se escribe en `numbers`):

| Tipo | Clave en `numbers` | Rango | Si falta |
|---|---|---|---|
| `cable` | `transfer` | 1 a 1 000 000 000 | el de su nivel (no se guarda) |
| `battery`, `charging_station` | `capacity` | 1 a 1 000 000 000 000 | el de su nivel |
| | `transfer` | 1 a 1 000 000 000 | el de su nivel |
| `generator_fuel` | `re-per-tick` | 1 a `buffer` | obligatorio |
| | `fuels` (a `fuels`) | 1 a 64 entradas; `Material.getMaterial(nombre)` no null; ticks de 1 a 1 000 000 | obligatorio |
| `solar` | `re-per-tick` | 1 a `buffer` | obligatorio |
| `generator_lava` | `re-per-tick`, `re-per-bucket` | 1 a `buffer`; `re-per-bucket` de 1 a 1 000 000 000 y múltiplo de `re-per-tick` | obligatorios |
| `generator_combustion` | `re-per-tick`, `mb-per-tick` | 1 a `buffer`; 1 a 8 000 | obligatorios |
| `table` | — | el id está en `TABLES` y `tier` es el suyo; `enabled: false` no vale | — |

Motivos nuevos: `transfer`, `capacity` (ya existe), `re-per-tick`, `re-per-bucket`, `mb-per-tick` y `fuels`. Una mesa con otro id o con otro tier da `id`; una apagada, `enabled`. Textos `rpgu.validate.block.<motivo>` en los tres idiomas. El texto de `type` lista los once tipos.

- [ ] **Paso 1: escribir las pruebas que fallan** en `BlockFileTest`:
  - `cableReadsTransfer`: `type: cable, tier: 2, transfer: 8000` da `numbers = {transfer: 8000}`; sin `transfer`, `numbers` vacío.
  - `fuelGeneratorReadsItsFuels`: `fuels: {COAL: 1600, COAL_BLOCK: 16000}` da `fuels` con las dos, y `re-per-tick: 20` en `numbers`.
  - `unknownFuelIsRejected`: `fuels: {NOT_A_THING: 10}` da `fuels`; `fuels: {}` también.
  - `rateAboveTheBufferIsRejected`: `generator_fuel`, `tier: 1`, `re-per-tick: 10001` con búfer de 10 000 da `re-per-tick`.
  - `lavaBucketMustBeAMultiple`: `re-per-tick: 40, re-per-bucket: 20001` da `re-per-bucket`.
  - `batteryKeepsTierDefaults`: sin números da `numbers` vacío; `capacity: 0` da `capacity`.
  - `tableOnlyForItsThreeIds`: `station_industrial` con `tier: 2` vale; `my_table` da `id`; `station_industrial` con `tier: 3` da `id`; `enabled: false` da `enabled`.
  - `numbersAndFuelsNeedARestart`: dos `BlockDef` que solo cambian en `re-per-tick` tienen `restart()` distinto; dos que solo cambian `name` lo tienen igual.
- [ ] **Paso 2: ver que fallan** (`./gradlew --offline :utilities:test --tests '*BlockFileTest'`): no compilan o dan `type`.
- [ ] **Paso 3: implementar** en `BlockFile.parse`, un `case` por tipo, con el `number(...)` de hoy.
- [ ] **Paso 4: ver que pasan, y la suite entera.** Instantánea de árbol.

### Task 2: Los tipos se construyen desde su archivo

**Archivos:**
- Modificar: `energy/CableType.java`, `energy/generator/{FuelGenerator,LavaGenerator,SolarPanel,CombustionGenerator}.java`, `energy/storage/BatteryType.java`, `energy/charge/ChargingStation.java`, `recipe/TableType.java`, `block/BlockLook.java`, `block/BlockRegistry.java`.
- Borrar: `energy/generator/{CoalGenerator,BiomassGenerator}.java`.
- Pruebas: `CableTypeTest`, `GeneratorsTest`, `CombustionGeneratorTest`, `BatteryTypeTest`, `ChargingStationTest`, `TableTypeTest`, `block/BlockRegistryTest`. Las demás que crean estos tipos (`DeviceListenerTest`, `DeviceServiceTest`, `FluidDeviceMenuTest`, `ItemPusherTest`, `TableMenuTest`, `UtilitiesPluginTest`) se adaptan sin cambiar lo que comprueban.
- Crear en pruebas: `block/TestBlocks.java` con `static BlockDef def(String id, String yaml)`, que pasa el texto por `BlockFile.parse` con los búferes de `EnergyConfig.DEFAULTS` y lanza si se omite.

**Interfaces:**
- Consume: `BlockDef.numbers()` y `fuels()` (Tarea 1).
- Produce (el último parámetro de cada uno es el aspecto):
  - `CableType(BlockDef d, EnergyConfig c, Supplier<BlockLook> look)`: transfer de `numbers` o de `c.tier(d.tier())`.
  - `FuelGenerator(BlockDef d, EnergyConfig c, Supplier<BlockLook> look)`, concreta. `burnTicks(Material m)` lee `d.fuels()`. `LavaGenerator(BlockDef d, EnergyConfig c, Supplier<BlockLook> look)` la extiende, con el depósito de 4 000 mB de hoy.
  - `SolarPanel(BlockDef d, EnergyConfig c, Supplier<BlockLook> look)`; el constructor de pruebas con `Predicate<DeviceView> sunny` se conserva, con los mismos tres primeros parámetros.
  - `CombustionGenerator(BlockDef d, EnergyConfig c, Supplier<BlockLook> look, Supplier<FluidsConfig> fluids, Supplier<RecipeItems> items)`, con el depósito de 8 000 mB de hoy.
  - `BatteryType(BlockDef d, EnergyConfig c, Supplier<BlockLook> look)` y `ChargingStation(BlockDef d, EnergyConfig c, Supplier<BlockLook> look, ChargeableItems, BiFunction<ItemStack, Long, ItemStack>, Consumer<Device>)`.
  - `TableType(BlockDef d, EnergyConfig c, Supplier<BlockLook> look)`. `TableType.id(int)` se queda; `TableType.all` se borra.
  - Todos: `id()` y `tier()` del archivo; `itemModel()` = `look.get().model()`; encendidos, `look.get().modelOn()`. `CombustionGenerator.menu()` y el fondo de `TableMenu` salen de `look.get().menu()`.
  - `BlockLook.generic(String type, int tier, boolean fluids)` sustituye al de dos parámetros. Para los tipos nuevos devuelve `BlockLook.of` del bloque de serie: `cable` → `energy_cable_t<tier>`, `battery` → `energy_cell` / `battery_bank` / `accumulator_industrial` según el tier, `generator_fuel` → `gen_coal`, `solar` → `solar_panel`, `generator_lava` → `gen_lava`, `charging_station` → `charging_station`, `generator_combustion` → `gen_combustion` con menú `fluid_device`, y `table` → el de su id con menú `table`.

- [ ] **Paso 1: escribir las pruebas que fallan.** Las de hoy siguen comprobando lo mismo, pero con `TestBlocks.def(...)` y los números de hoy. Nuevas:
  - `copiedCoalGeneratorUsesItsOwnNumbers` (`GeneratorsTest`): `gen_coal_mk2` con `re-per-tick: 40` y `fuels: {COAL: 800}` da 40 RE por tick durante 800 ticks con un carbón.
  - `biomassBurnsTheListedItems` (`GeneratorsTest`): con `fuels: {WHEAT: 200}`, el trigo dura 200 ticks y una manzana no entra.
  - `copiedCableUsesItsTransfer` (`CableTypeTest`): `transfer: 8000` da `energy().transfer() == 8000`; sin `transfer`, el del nivel.
  - `copiedCableLooksLikeItsTier` (`BlockRegistryTest`): un `cable_super.yml` de tier 3 sin `model` da `look.model() == "rpgroll_utilities:energy_cable_t3"`.
  - `batteryCopyHasItsCapacity` (`BatteryTypeTest`): `capacity: 50000` da ese búfer.
  - `tableMenuFollowsTheFile` (`TableTypeTest`): `menu: my_bg` cambia el fondo; sin `menu`, `table`.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: implementar.** Los ítems de combustible siguen el filtro de hoy (`FuelGenerator.plain`).
- [ ] **Paso 4: ver que pasan, y la suite entera.** Instantánea de árbol.

### Task 3: Los 15 archivos de serie, `energy.yml` y `recipes.yml`

**Archivos:**
- Crear: `utilities/src/main/resources/blocks/<id>.yml` para los 15.
- Modificar: `resources/energy.yml`, `resources/recipes.yml`, `energy/EnergyConfig.java`.
- Pruebas: `block/BaseBlocksTest.java` (nueva), `energy/EnergyConfigTest.java`, `recipe/RecipesConfigTest.java` si comprueba esas recetas.

**Cifras de serie** (las de hoy):

| Archivo | `type` | `tier` | Números | `craft` |
|---|---|---|---|---|
| `energy_cable_t1`, `_t2`, `_t3` | `cable` | 1, 2, 3 | ninguno | los de hoy, con `amount: 4` |
| `gen_coal` | `generator_fuel` | 1 | `re-per-tick: 20`, `fuels: {COAL: 1600, CHARCOAL: 1600, COAL_BLOCK: 16000}` | el de hoy |
| `gen_biomass` | `generator_fuel` | 1 | `re-per-tick: 10`, `fuels`: los 32 ítems de `energy.yml` a 200 | el de hoy |
| `solar_panel` | `solar` | 1 | `re-per-tick: 4` | el de hoy |
| `gen_lava` | `generator_lava` | 1 | `re-per-tick: 40`, `re-per-bucket: 20000` | el de hoy |
| `gen_combustion` | `generator_combustion` | 2 | `re-per-tick: 100`, `mb-per-tick: 1` | el de hoy |
| `energy_cell`, `battery_bank`, `accumulator_industrial` | `battery` | 1, 2, 3 | ninguno | los de hoy |
| `charging_station` | `charging_station` | 1 | ninguno | el de hoy |
| `station_tech_basic` | `table` | 1 | — | ninguno (receta vanilla fija) |
| `station_industrial`, `station_advanced` | `table` | 2, 3 | — | los de hoy |

- Cada archivo lleva `name` en los tres idiomas (los textos de hoy de `lang/*.yml`) y una cabecera como la de `tank_basic.yml`: qué se aplica con `/rpgu reload` (name, model, model_on, menu y craft) y qué al reiniciar (lo demás), cómo quitarlo, los campos de su tipo y cómo hacer una copia. La de las mesas dice que no se copian ni se apagan. La de los cables, el formato de brazos de un `model` propio.
- `recipes.yml` pierde las recetas de los 15. `battery_portable`, `energy_meter` y el resto se quedan.
- `energy.yml` pierde `coal`, `solar`, `lava`, `combustion` y `biomass`, y su comentario dice dónde están ahora.
- `EnergyConfig` pierde `generator(String)`, `biomassItems()` y `GEN_DEFAULTS`. Gana `List<String> legacy()`: las secciones viejas que trae el archivo, en ese orden.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `BaseBlocksTest.stockFilesAreTodaysDevices`: cada archivo del jar pasa por `BlockFile.parse` sin motivo, con el tipo, el tier, los números y los combustibles de la tabla.
  - `BaseBlocksTest.stockCraftsAreTodays`: el `craft` de cada archivo es igual a la receta que hoy trae `recipes.yml` (copiada en la prueba).
  - `BaseBlocksTest.stockNamesMatchLang`: el `name` de cada idioma es igual a `device.<id>.name` de su `lang`.
  - `EnergyConfigTest.oldGeneratorSectionsAreReported`: un `energy.yml` con `coal` y `biomass` da `legacy() == [coal, biomass]` y no da `problems`.
  - `RecipesConfigTest`: el `recipes.yml` del jar ya no trae ninguno de los 15 ids.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: escribir los archivos y recortar los dos YAML y `EnergyConfig`.**
- [ ] **Paso 4: ver que pasan, y la suite entera** (las pruebas de la Tarea 4 pueden seguir en rojo si dependen del registro; anotarlo). Instantánea de árbol.

### Task 4: La base los registra desde `blocks/`

**Archivos:**
- Modificar: `UtilitiesPlugin.java` (`blockTypes`, `onEnable`, `energyTypes` se borra), `block/BlockRegistry.java`.
- Pruebas: `block/BlockRegistryTest.java`, `ResourcePackTest.java`, `RecipeCoverageTest.java`, `lang/LangKeysTest.java`.

**Interfaces:**
- Consume: Tareas 1–3.
- Produce:
  - `blockTypes` gana un `case` por tipo nuevo, con los constructores de la Tarea 2.
  - `onEnable` ya no llama a `energyTypes(...)` ni a `TableType.all(...)`. Lo que hoy usan esas llamadas (`itemEnergy`, `battery::withCharge`, `energy::refreshRole`) ya existe antes de `api.registerBlocks(this)`. Nada entre las dos posiciones lee estos tipos del registro: comprobarlo y, si algo lo hace, subir `registerBlocks`.
  - `BlockRegistry.register(Plugin, File, JarResources, ConfigurationSection, Set<String> required)`: un id de `required` que falta, está roto o apagado se lee del jar (`JarResources`) y se registra igual, con el problema `required` en el log. La base pasa los tres ids de las mesas; las expansiones, un conjunto vacío (el método de hoy delega con `Set.of()`).
  - Al arrancar, cada sección de `energy.legacy()` da un aviso en el log: `energy.yml: '<sección>' ya no se usa; sus cifras están en blocks/<archivo>.yml`.
  - Texto nuevo `rpgu.validate.block.required` en los tres idiomas.
  - `ResourcePackTest` y `RecipeCoverageTest` sacan los ids de los archivos de `blocks/` del jar en vez de `energyTypes` y `TableType.all`.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `missingTableComesFromTheJar` (`BlockRegistryTest`): carpeta sin `station_industrial.yml` (y con su id en `.copied`): el registro lo devuelve igual, leído del jar, con el problema `required`. Lo mismo con el archivo roto y con `enabled: false`.
  - `everyStockBlockHasAModel` (`ResourcePackTest`): cada archivo de `blocks/` de la base tiene `items/<id>.json` (y `<id>_on.json` si su tipo se enciende).
  - `everyStockBlockHasARecipe` (`RecipeCoverageTest`): igual que hoy, ahora con los ids de los archivos (salvo `station_tech_basic`, que tiene la receta fija).
  - `LangKeysTest`: los textos nuevos existen en los tres idiomas.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: implementar.**
- [ ] **Paso 4: ver que pasan, y la suite entera.** Instantánea de árbol.

### Task 5: Banco y documentos

- [ ] **Paso 1: pedir a Sack permiso para compilar** los dos jars de desarrollo (`./gradlew :utilities:jar :utilities-machines:jar -Prpgroll.dev=true --offline`).
- [ ] **Paso 2: montar el banco `utilities-qa-dy`.** Copiar los volúmenes de 26.1.2 y los guiones de `utilities-qa-f4b2-20261204\scripts`, usar los puertos 25685–25688 y hacer `qady.js`. Antes de poner el jar nuevo, arrancar con el de main (`8cd648b8`) para que la base tenga la 4B-2, y anotar la energía, el inventario y `data` de cada dispositivo de energía.
- [ ] **Paso 3: pasos con bots** (cada uno con su recuento de PASS):

| Paso | Qué comprueba |
|---|---|
| `arranque` | Se copian los 15 archivos; `validate` en orden con el mismo número de tipos que antes; el `energy.yml` viejo del banco avisa una vez por sección |
| `energia` | Cada dispositivo de energía colocado conserva su energía, su inventario, `data["burn"]` y su líquido. Un generador de carbón da 20 RE/t, el solar 4 de día, el de lava 40, el de combustión 100, y los cables pasan lo de su nivel |
| `copia` | `gen_coal_mk2` (`re-per-tick: 40`) y `cable_super` (tier 3, `transfer: 8000`) tras reiniciar: se dan, se colocan, producen y conectan con los de serie; el cable se ve como el de nivel 3 |
| `recarga` | Cambiar `name` y `craft` de `gen_coal` con `/rpgu reload`: cambia sin reiniciar. Cambiar `re-per-tick`: `/rpgu reload` avisa de reinicio |
| `mesas` | Borrar `station_industrial.yml` y reiniciar: la mesa sigue, se fabrica en ella y el log avisa |
| `recetario` | RPGRoll-Recipes enseña el mismo número de recetas que antes |

- [ ] **Paso 4: documentos.**
  - QA (sección nueva), ARCHITECTURE (bloques de la base), FEATURES, CHANGELOG (nota: `energy.yml` y `recipes.yml` instalados no se tocan; sus secciones viejas avisan) y DEVELOPMENT_STATUS.
  - La spec cambia «se omite» por «se ignora» en los campos que un tipo no usa (decisión 1).
  - Instantánea de árbol y registro en el ledger.

## Criterios de aceptación

- Los 15 dispositivos salen de `blocks/` con las cifras, recetas, nombres y arte de hoy.
- Un generador o un cable copiados funcionan con sus propios números.
- Nada colocado se pierde ni cambia tras actualizar.
- Las tres mesas existen siempre.
- Suite en verde y banco PASS.

## Fuera de esta parte

- La 4C (el resto de máquinas de recetas).
- Los menores aplazados de la revisión de la 4B-2.
- `DebugBufferType`, `PortableBattery` y `EnergyMeter` en YAML.
