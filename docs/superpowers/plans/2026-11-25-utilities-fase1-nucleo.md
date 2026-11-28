# RPGRoll Utilities · Fase 1 (núcleo) — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** el plugin base `RPGRoll-Utilities` arranca con licencia y tiene:
- base de datos con migraciones por módulo;
- registro de dispositivos;
- dispositivos de bloque (portador + display) que se ponen, rompen, recargan y sobreviven a un apagado brusco sin duplicar ni perder nada;
- planificador central;
- menús base;
- `/rpgu` con administración;
- API y eventos para las expansiones.

**Arquitectura:**
- Módulo Gradle nuevo `utilities` con `rpgroll.addon-conventions`; depende solo de RPGRoll-Lib 1.1.13.
- El SQL corre en un único hilo («RPGRoll-Utilities-DB»).
- El mundo solo se toca en el hilo principal, a través de `MainQueue`.
- Las operaciones mundo + base pasan por un diario con reconciliación.
- La identidad de cada dispositivo vive en la base y, como respaldo, en el PDC del chunk.

**Tecnologías:**
- Paper API 26.1.1 (`api-version: "26.1.1"`), Java 25.
- JUnit 5 + Mockito, y sqlite-jdbc en las pruebas.
- Gson (viene en Paper) para los payloads del diario.
- Driver de MariaDB por `libraries:`.

**Spec:** `docs/superpowers/specs/2026-11-25-rpgroll-utilities-design.md`. También `docs/utilities/ARCHITECTURE.md` y `docs/utilities/SECURITY.md`.

## Restricciones globales

- Paquete raíz `com.sack.rpgroll.utilities`; API pública en `com.sack.rpgroll.utilities.api`.
- Namespace de recursos y PDC: `rpgroll_utilities`. Id de ítem en el PDC: clave `rpgroll_utilities:id` (STRING).
- `depend: [RPGRoll-Lib]`. RPGRoll-Lib mínima **1.1.13**: comprobarla en `onEnable`, como `libOk()` de Structures.
- `softdepend: [SackResourcePack, Vault, PlaceholderAPI, WorldGuard, GriefPrevention, RPGRoll-Guilds, RPGRoll-Recipes, RPGRoll-Items]`.
- No compilar contra `:core`. No tocar `common/`: tiene trabajo sin commit de otras sesiones.
- Slug de licencia `utilities`; en `licensing.properties`, `utilities=0`.
- Idiomas: `lang/es.yml`, `en.yml` y `pt_BR.yml`, con `LangManager(this, List.of("es","en","pt_BR"), "es")`. Ningún texto visible queda fijo en el código.
- Comando `/rpgutilities` con alias `rpgu`. Los nombres traducidos van en `command-words.yml`.
- Las cantidades son `long` con aritmética saturada (`SafeMath`). Nunca `+` ni `*` directos sobre energía o cantidades.
- Nunca SQL en el hilo principal. Nunca tocar mundo, entidades ni inventarios fuera del hilo principal.
- Ninguna tarea por dispositivo. Los únicos `runTaskTimer` permitidos son `MainQueue::drain` (cada tick), `UtilitiesScheduler` (cada tick) y el volcado periódico.
- Antes de **cualquier** `gradlew build`, `jar` o `shadowJar`, preguntar a Sack. `gradlew :utilities:test` sí se puede correr.
- Commits: solo si Sack los autorizó al elegir la ejecución. Hacer `git add` solo de las rutas de la tarea: el repo tiene muchos cambios ajenos sin commit.

## Foco de revisión

1. **Apagado brusco entre «diario `pending`» y «quitar el bloque».** Al arrancar, la reconciliación termina o deshace la operación. Nunca queda el ítem de la máquina y además la máquina en el mundo (Tarea 7).
2. **Dos roturas del mismo dispositivo a la vez** (dos jugadores, o jugador + explosión en el mismo tick). Solo una sale adelante (Tarea 7, `secondBreakWhileBusyIsRejected`).
3. **WorldEdit borra o copia un portador.**
   - Un registro sin portador queda `broken` y recuperable.
   - Un portador copiado sin marca no crea un dispositivo.
   - Prueba: Tarea 9, `copiedCarrierWithoutMarkerIsInert`.
4. **Chunk descargado con estado sucio.** Se vuelca antes de salir del índice. Un reinicio inmediato no pierde el contenido (Tarea 9, `unloadFlushesDirtyDevices`).
5. **MySQL caído o `storage.yml` mal escrito.** El plugin se desactiva limpio, sin medio arranque (Tarea 3, `openFailureLeavesNoThreadRunning`).

---

## Mapa de archivos

```
utilities/
  build.gradle.kts
  src/main/resources/
    plugin.yml  config.yml  storage.yml  performance.yml  security.yml  command-words.yml
    license/license.yml  lang/{es,en,pt_BR}.yml
  src/main/java/com/sack/rpgroll/utilities/
    UtilitiesPlugin.java            arranque y apagado
    MainQueue.java                  copia de la de Structures (vuelta al hilo principal)
    math/SafeMath.java
    storage/{Dialect,Database,SqlWork,ModuleMigrations,MigrationRunner,CoreMigrations,Backups}.java
    api/{UtilitiesApi,DeviceType,DeviceState,DeviceView,ItemHandler,MenuSection}.java
    api/event/{DevicePlaceEvent,DeviceBreakEvent}.java
    registry/{UtilitiesRegistry,UtilitiesItems}.java
    device/{BlockPos,ChunkKey,Device,DeviceInventory,ChunkIndex,DeviceRow,DeviceRepository,
            ChunkMarkers,DeviceDisplays,PlacementRules,DeviceService,DeviceListener,
            DeviceGuardListener,Reconciler,TrustRepository}.java
    journal/{Journal,JournalEntry,JournalHandler,BreakPayload}.java
    audit/AuditLog.java
    scheduler/{UtilitiesScheduler,DegradeLevel}.java
    gui/{MainMenu,DeviceMenu,AccessMenu,AdminDevicesMenu,ConfirmMenu}.java
    command/{RpguCommand,RpguAdminCommands}.java
    debug/DebugBufferType.java
  src/test/java/com/sack/rpgroll/utilities/...   (una clase de prueba por clase de lógica)
docs/utilities/QA.md                             banco de pruebas (Tarea 13)
settings.gradle.kts, licensing.properties        (alta del módulo)
```

---

### Task 1: Módulo, licencia y arranque vacío

**Archivos:**
- Crear: `utilities/build.gradle.kts`, `plugin.yml`, `config.yml`, `storage.yml`, `performance.yml`, `security.yml`, `command-words.yml`, `license/license.yml`, `lang/*.yml`, `UtilitiesPlugin.java`, `MainQueue.java`.
- Modificar: `settings.gradle.kts` (añadir `"utilities"` antes de `"packinstaller"`) y `licensing.properties` (`utilities=0` tras `structures=0`).
- Prueba: `utilities/src/test/java/com/sack/rpgroll/utilities/PluginYmlTest.java`.

**Interfaces:**
- Produce:
  - `UtilitiesPlugin extends JavaPlugin` con `public LangManager lang()` y `public MainQueue main()`.
  - `MainQueue`: misma API que `structures/.../MainQueue.java` (`execute`, `drain`, `drainAtShutdown`). Se copia tal cual, cambiando solo el paquete.

- [ ] **Paso 1: escribir la prueba que falla.**

```java
class PluginYmlTest {
    YamlConfiguration yml = YamlConfiguration.loadConfiguration(
        new InputStreamReader(getClass().getResourceAsStream("/plugin.yml"), StandardCharsets.UTF_8));

    @Test void dependsOnlyOnTheLib() {
        assertEquals(List.of("RPGRoll-Lib"), yml.getStringList("depend"));
        assertFalse(yml.getStringList("softdepend").contains("RPGRoll"));
    }
    @Test void apiVersionMatchesTheRestOfRPGRoll() { assertEquals("26.1.1", yml.getString("api-version")); }
    @Test void declaresTheMariaDbDriver() {
        assertEquals(List.of("org.mariadb.jdbc:mariadb-java-client:3.5.11"), yml.getStringList("libraries"));
    }
    @Test void everyPermissionOfTheSpecExists() {
        for (String p : List.of("use", "admin", "bypass", "machine.place", "machine.break", "machine.use",
                "tier.1", "tier.2", "tier.3", "tier.4", "tier.5"))
            assertNotNull(yml.get("permissions.rpgutilities." + p), p);
    }
    @Test void licenseYmlIsBundled() { assertNotNull(getClass().getResourceAsStream("/license/license.yml")); }
}
```

- [ ] **Paso 2:** `./gradlew :utilities:test --tests '*PluginYmlTest'`. Esperado: falla porque no existe el módulo o `plugin.yml`.

- [ ] **Paso 3: crear el módulo.**
  - `build.gradle.kts`: como `structures/build.gradle.kts`, con `version = "0.1.0"` y `archivesName = "RPGRoll-Utilities"`.
    - `compileOnly(project(":sackresourcepack"))` y `compileOnly` de VaultAPI 1.7.1 (excluye bukkit).
    - `testImplementation` de `sqlite-jdbc:3.49.1.0` y `mariadb-java-client:3.5.11`.
  - `plugin.yml`: `name: RPGRoll-Utilities`, `main: com.sack.rpgroll.utilities.UtilitiesPlugin`, `api-version: "26.1.1"`, más el depend, el softdepend y `libraries` de las restricciones.
  - Permisos de `plugin.yml`:
    - `rpgutilities.use`, `.machine.place`, `.machine.break`, `.machine.use` y `.tier.1`…`.tier.5`: `default: true`.
    - `rpgutilities.bypass`: `default: op`.
    - `rpgutilities.admin`: `default: op`, con `children: {rpgutilities.bypass: true}`.
  - `license.yml`: copia del de Structures, con «RPGRoll-Utilities» en el texto.
  - `storage.yml`: como el de Structures, con `database: rpgrollutilities`.
  - `onEnable`, en este orden:
    1. `LicenseGate.verify(...)`; si falla, se desactiva.
    2. Comprobar que la Lib es ≥ 1.1.13; si no, se desactiva.
    3. Crear `MainQueue` y `runTaskTimer(main::drain, 1, 1)`.
    4. `saveDefaultConfig()` y `saveResource` de cada YAML sin sobrescribir.
    5. Crear `LangManager`.
  - `onDisable`: pasos aislados con `step(...)`, como en Structures.

- [ ] **Paso 4:** misma orden que el paso 2. Esperado: PASS (5 pruebas).
- [ ] **Paso 5:** commit, si está autorizado: `git add utilities settings.gradle.kts licensing.properties` y `git commit -m "Utilities: módulo base con licencia y arranque"`.

### Task 2: SafeMath

**Archivos:** crear `math/SafeMath.java`. Prueba: `math/SafeMathTest.java`.

**Interfaces:**
- Produce: `static long add(long a, long b)`, `static long sub(long a, long b)`, `static long mul(long a, long b)`.
  - Las tres saturan en `Long.MAX_VALUE` y `Long.MIN_VALUE`.
- Produce: `static long clamp(long v, long min, long max)`.
- Produce: `static long transfer(long available, long room, long limit)`.
  - Devuelve `min(available, room, limit)`; nunca negativo.
  - Una entrada negativa cuenta como 0.

- [ ] **Paso 1: escribir la prueba que falla.**

```java
@Test void addSaturates() { assertEquals(Long.MAX_VALUE, SafeMath.add(Long.MAX_VALUE - 1, 5)); }
@Test void subSaturatesLow() { assertEquals(Long.MIN_VALUE, SafeMath.sub(Long.MIN_VALUE + 1, 5)); }
@Test void mulSaturatesBothSigns() {
    assertEquals(Long.MAX_VALUE, SafeMath.mul(Long.MAX_VALUE / 2, 3));
    assertEquals(Long.MIN_VALUE, SafeMath.mul(Long.MAX_VALUE / 2, -3));
}
@Test void transferNeverNegative() {
    assertEquals(0, SafeMath.transfer(-10, 50, 50));
    assertEquals(7, SafeMath.transfer(7, 50, 100));
    assertEquals(3, SafeMath.transfer(70, 3, 100));
}
@Test void clampOrdersBounds() { assertEquals(5, SafeMath.clamp(9, 0, 5)); }
```

- [ ] **Paso 2:** correr las pruebas. Esperado: FAIL (no compila).
- [ ] **Paso 3:** implementar con `Math.addExact`, `subtractExact` y `multiplyExact`. Atrapar `ArithmeticException` y saturar según el signo del resultado exacto.
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: aritmética saturada».

### Task 3: Base de datos y migraciones por módulo

**Archivos:** crear `storage/Dialect.java`, `Database.java`, `SqlWork.java`, `ModuleMigrations.java`, `MigrationRunner.java` y `CoreMigrations.java`. Pruebas: `storage/DatabaseTest.java` y `MigrationRunnerTest.java`.

**Interfaces:**
- `Dialect`: copia del de Structures, pero los tres métodos son `public`.
- `Database`: copia del de Structures, con estos cambios:
  - El hilo se llama `"RPGRoll-Utilities-DB"` y el de cierre, `"RPGRoll-Utilities-DB-close"`.
  - `open(Dialect, String url, String user, String password, Logger log, List<ModuleMigrations> migrations)`.
  - Nuevo: `public <T> CompletableFuture<T> transaction(SqlWork<T> work)`. Hace `setAutoCommit(false)`, corre `work`, hace commit; ante cualquier excepción hace rollback y vuelve a `setAutoCommit(true)`.
  - Nuevo: `public Dialect dialect()`.
- `ModuleMigrations` (API):

  ```java
  public interface ModuleMigrations {
      String module();                          // "core", "machines"...
      List<List<String>> versions(Dialect d);   // versions.get(0) = v1. Una que salió no se edita.
  }
  ```

- `MigrationRunner.run(Connection, Dialect, Path backupsOrNull, Logger, List<ModuleMigrations>)`.
  - Tabla `u_schema(module VARCHAR(64) PRIMARY KEY, version INTEGER NOT NULL)`.
  - Para cada módulo, aplica las versiones que falten.
  - Antes de migrar una base con tablas, copia el `.db` a `backups/pre-migracion-<módulo>-v<n>-<fecha>.db` (solo SQLite).
  - Si una versión de la base es mayor que la del código, lanza `SQLException` con un mensaje claro: «base más nueva que el plugin».
- `CoreMigrations implements ModuleMigrations`, `module() = "core"`. Su v1 crea:
  - `u_device(id PK, type, world, x, y, z, owner, access DEFAULT 'TRUSTED', state DEFAULT 'PENDING', data TEXT, broken INTEGER DEFAULT 0, created_at BIGINT, updated_at BIGINT, UNIQUE(world,x,y,z))`. Todas las columnas de texto corto usan `d.shortText()`.
  - `u_device_inv(device_id, slot INTEGER, item BLOB NOT NULL, PRIMARY KEY(device_id, slot), FK ON DELETE CASCADE)`.
  - `u_trust(owner, trusted, PRIMARY KEY(owner, trusted))`.
  - `u_journal(id d.autoId(), kind, payload TEXT NOT NULL, status DEFAULT 'pending', created_at BIGINT, updated_at BIGINT)`.
  - `u_audit(id d.autoId(), actor, action, target, detail TEXT, created_at BIGINT)`.

- [ ] **Paso 1: escribir las pruebas que fallan.**

```java
@Test void coreV1CreatesAllTables()          // tras open(): existen u_schema, u_device, u_device_inv, u_trust, u_journal, u_audit
@Test void secondModuleMigratesIndependently() // módulo "x" con v1 → u_schema tiene ("core",1) y ("x",1)
@Test void addingAVersionOnlyRunsTheNewOne()   // reabrir con "x" v1+v2: v1 no se repite (contar filas de una tabla sembrada en v1)
@Test void newerDatabaseThanCodeRefusesToOpen() // u_schema core=99 → SQLException con "más nueva"
@Test void backupIsTakenBeforeMigratingAnExistingDb() // reabrir con versión nueva → existe backups/pre-migracion-x-v2-*.db
@Test void transactionRollsBackOnFailure()     // insert en u_audit + throw → 0 filas
@Test void openFailureLeavesNoThreadRunning()  // url "jdbc:sqlite:/nonexistent/dir/a.db" → SQLException y
                                               // ningún hilo vivo llamado "RPGRoll-Utilities-DB"
```

Además se copian las cuatro pruebas de `structures/.../DatabaseTest.java`.

- [ ] **Paso 2:** correr. Esperado: FAIL.
- [ ] **Paso 3:** implementar. `open` pasa la lista de migraciones a `connect` y de ahí a `MigrationRunner.run`.
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** cablear en `UtilitiesPlugin.onEnable`.
  - `openDatabase(storage.yml)`, como Structures, con `CoreMigrations` más las que registren las expansiones. Las de las expansiones se registran antes de que habiliten, por `UtilitiesApi.registerMigrations`; ver Tarea 4.
  - Si falla: `SEVERE` y `disablePlugin`.
  - En `onDisable`, `database.close()` va el último.
- [ ] **Paso 6:** commit: «Utilities: base de datos con migraciones por módulo».

> **Orden de arranque de las expansiones.** Una expansión habilita después de la base porque la tiene en `depend`. Por eso **no** puede añadir migraciones al `open` del núcleo. `UtilitiesApi.registerMigrations(ModuleMigrations)` las corre en el momento, en el hilo de la base, y devuelve `CompletableFuture<Void>`. `MigrationRunner` expone `runModule(Connection, Dialect, Path, Logger, ModuleMigrations)` para eso.
>
> Añadir la prueba `lateModuleRegistrationMigrates`: registrar el módulo "x" después de `open()` → `u_schema` tiene `("x",1)`.

### Task 4: API pública y registro

**Archivos:**
- Crear: `api/UtilitiesApi.java`, `DeviceType.java`, `DeviceState.java`, `DeviceView.java`, `ItemHandler.java`, `MenuSection.java`.
- Crear: `api/event/DevicePlaceEvent.java`, `DeviceBreakEvent.java`.
- Crear: `registry/UtilitiesRegistry.java`, `UtilitiesItems.java`.
- Pruebas: `registry/UtilitiesRegistryTest.java`, `UtilitiesItemsTest.java`.

**Interfaces (producidas; las usan todas las tareas siguientes y todas las expansiones):**

```java
public enum DeviceState { PENDING, OFF, ON, PROCESSING, NO_ENERGY, NO_INPUT, OUTPUT_FULL, PAUSED, ERROR, LOCKED, BROKEN }

public interface DeviceType {
    String id();                         // [a-z0-9_]+, sin namespace
    int tier();                          // 0 = sin nivel, 1..5
    Material carrier();                  // bloque sólido, sin inventario, sin gravedad
    default String model(DeviceState s) { return null; } // null = modelo base rpgroll_utilities:<id>
    default int tickInterval() { return 0; }             // 0 = no se tickea
    default int inventorySize() { return 0; }            // múltiplo de 9, máx. 54
    default void tick(DeviceView device, long elapsedTicks) {}
    default boolean essential() { return true; }         // false = se pausa en DegradeLevel.PAUSE
}

public interface DeviceView {                // lo que ve una expansión; Device (Tarea 6) lo implementa
    UUID id(); DeviceType type(); UUID owner(); Location location();
    DeviceState state(); void setState(DeviceState s);
    String data(String key); void data(String key, String value);   // estado propio, persistido como JSON
    ItemHandler items();                                              // vacío si inventorySize() == 0
    void markDirty();
}

public interface ItemHandler {
    int size();
    ItemStack get(int slot);                                   // copia; nunca null (AIR)
    int insert(ItemStack stack, boolean simulate);             // devuelve cuántas entraron
    ItemStack extract(int slot, int amount, boolean simulate); // devuelve lo extraído (AIR si nada)
}

public record MenuSection(String id, int order, ItemStack icon, String permission, Consumer<Player> open) {}

public interface UtilitiesApi {                // ServicesManager, ServicePriority.Normal
    void registerDevice(Plugin owner, DeviceType type);        // lanza IllegalArgumentException si hay id duplicado
    CompletableFuture<Void> registerMigrations(ModuleMigrations m);
    void registerMenuSection(Plugin owner, MenuSection s);
    Optional<DeviceType> type(String id);
    Optional<ItemStack> createItem(String id, int amount);
    Optional<String> idOf(ItemStack item);
    Optional<DeviceView> deviceAt(Block block);
}
```

- `DevicePlaceEvent` (cancelable): `getPlayer()`, `getDeviceType()` y `getBlock()`.
- `DeviceBreakEvent` (cancelable): `getActor()` (Player, o null en una explosión) y `getDevice()` (DeviceView).
- Los dos se disparan en el hilo principal.
- `UtilitiesRegistry`:
  - Al registrar, valida el id (regex) y que `carrier().isBlock() && carrier().isSolid() && !carrier().hasGravity()`.
  - Valida también que el estado por defecto del portador no sea un `Container`: `Bukkit.createBlockData(carrier).createBlockState()`. Esa comprobación va en un `Predicate<Material>` inyectable, para poder probarla sin servidor.
  - `unregisterAll(Plugin)` se llama en `PluginDisableEvent`.
- `UtilitiesItems`:
  - `create(DeviceType, int)` usa el material del portador, `setItemModel(NamespacedKey("rpgroll_utilities", id))`, el PDC id y el nombre `lang.component("device."+id+".name")`.
  - `idOf(ItemStack)` lee solo el PDC.

- [ ] **Paso 1: escribir las pruebas que fallan.**

```java
@Test void duplicateIdIsRejectedAcrossPlugins()     // registrar "crusher" con dos Plugin mock → IllegalArgumentException
@Test void badIdIsRejected()                         // "Crusher", "a b", "x:y" → IllegalArgumentException
@Test void containerCarrierIsRejected()              // carrier CHEST → IllegalArgumentException
@Test void gravityCarrierIsRejected()                // SAND → IllegalArgumentException
@Test void unregisterAllRemovesOnlyThatPluginsTypes()
@Test void idOfReadsPdcNotNameOrModel()              // ítem con mismo modelo y nombre pero sin PDC → Optional.empty()
```

`UtilitiesItemsTest` usa `ItemStack` + PDC con Mockito (`ItemMeta` mock), como en las pruebas de Structures.

- [ ] **Paso 2:** esperado: FAIL.
- [ ] **Paso 3:** implementar.
  - La implementación de `UtilitiesApi` vive en `UtilitiesPlugin` (clase interna `ApiImpl`).
  - Se publica con `getServer().getServicesManager().register(UtilitiesApi.class, api, this, ServicePriority.Normal)`.
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: API pública y registro de dispositivos».

### Task 5: Modelo del dispositivo, índice por chunk y repositorio

**Archivos:** crear `device/BlockPos.java`, `ChunkKey.java`, `Device.java`, `DeviceInventory.java`, `ChunkIndex.java`, `DeviceRow.java`, `DeviceRepository.java` y `TrustRepository.java`. Pruebas: `device/DeviceInventoryTest.java`, `ChunkIndexTest.java`, `DeviceRepositoryTest.java` y `TrustRepositoryTest.java`.

**Interfaces:**
- `record BlockPos(String world, int x, int y, int z)` con `ChunkKey chunk()` (`x >> 4`, `z >> 4`) y `static BlockPos of(Block)`.
- `record ChunkKey(String world, int cx, int cz)`.
- `final class Device implements DeviceView`. Campos:
  - `UUID id`, `DeviceType type`, `BlockPos pos`, `UUID owner`;
  - `String access` (`"PRIVATE"`, `"TRUSTED"` o `"PUBLIC"`), `DeviceState state`;
  - `Map<String,String> data`, `DeviceInventory inventory`;
  - `long lastTick`, `boolean dirty`, `boolean busy`.
  - `location()` resuelve el mundo con `Bukkit.getWorld(pos.world())` y solo se usa en el hilo principal.
- `interface Stacks` (en `device/`). Encapsula todo lo que toca un `ItemStack` real, porque en las pruebas
  un `ItemStack` sin servidor no se puede construir. Las pruebas de Structures hacen lo mismo con mocks y
  serializadores inyectados.
  - Métodos: `boolean empty(ItemStack)`, `boolean similar(ItemStack, ItemStack)`, `int maxStack(ItemStack)`,
    `ItemStack withAmount(ItemStack, int)` (copia), `byte[] toBytes(ItemStack)` y `ItemStack fromBytes(byte[])`.
  - `Stacks.BUKKIT` es la implementación real: `isSimilar`, `getMaxStackSize`, `clone`+`setAmount`,
    `serializeAsBytes` y `deserializeBytes`.
  - Las pruebas usan `FakeStacks`, sobre mocks de `ItemStack` con cantidad y «tipo» guardados en un mapa.
- `DeviceInventory(int size, Stacks stacks) implements ItemHandler`:
  - Array `ItemStack[]`. Apila con `stacks.similar` y respeta `stacks.maxStack`.
  - `insert`/`extract` con `simulate` no cambian nada y devuelven lo mismo que la llamada real.
  - `byte[][] snapshot()` usa `stacks.toBytes` (vacío = null). `load(byte[][])` hace lo contrario.
- `record DeviceRow(UUID id, String type, BlockPos pos, UUID owner, String access, DeviceState state, String dataJson, boolean broken, Map<Integer, byte[]> inventory)`.
- `ChunkIndex`: `put(Device)`, `remove(UUID)`, `Optional<Device> at(BlockPos)`, `Optional<Device> byId(UUID)`, `Collection<Device> in(ChunkKey)`, `Collection<Device> all()`, `int countByOwner(UUID)` y `int countIn(ChunkKey)`.
- `DeviceRepository(Database)`. Todos sus métodos van en el hilo de la base y devuelven `CompletableFuture`:
  - `insert(DeviceRow)`, `loadChunk(ChunkKey) -> List<DeviceRow>` y `loadById(UUID) -> Optional<DeviceRow>`;
  - `saveBatch(List<DeviceRow>)`: una transacción; actualiza `state`, `data` y `access`, y reemplaza el inventario;
  - `setBroken(UUID, boolean)` y `delete(UUID)` (en cascada al inventario);
  - `byOwner(UUID) -> List<DeviceRow>`, `countByOwner(UUID) -> Integer` y `listBroken() -> List<DeviceRow>`.
- `TrustRepository(Database)`: `trust(UUID owner, UUID other)`, `untrust(...)`, `trusted(UUID owner) -> Set<UUID>`. Va cacheado en memoria al entrar el jugador.

- [ ] **Paso 1: escribir las pruebas que fallan.**

```java
// DeviceInventoryTest (FakeStacks)
@Test void simulateDoesNotChangeContents()
@Test void insertStacksUpToMaxStackSize()      // 2 ranuras vacías, max 64, insertar 150 → devuelve 128
@Test void insertNeverMergesDifferentItems()   // ranura con A (10), insertar B → va a otra ranura o devuelve 0
@Test void extractReturnsAtMostWhatIsThere()
@Test void simulatedAndRealInsertReturnTheSameAmount()
// ChunkIndexTest
@Test void putThenAtAndByIdAndIn()
@Test void removeClearsAllThreeViews()
@Test void countsByOwnerAndChunk()
// DeviceRepositoryTest (SQLite en @TempDir)
@Test void insertThenLoadChunkRoundTrips()     // incluye data JSON e inventario de 2 ranuras
@Test void saveBatchReplacesInventory()        // slot 0 y 1 → guardar con solo slot 3 → al cargar solo slot 3
@Test void uniquePositionRejectsSecondInsert() // misma pos, otro id → futuro fallido con SQLException
@Test void deleteCascadesInventory()
// TrustRepositoryTest
@Test void trustIsPerOwnerAndIdempotent()
```

- [ ] **Paso 2:** esperado: FAIL.
- [ ] **Paso 3:** implementar. `data` se serializa con Gson (`Map<String,String>`).
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: modelo de dispositivo, índice y repositorio».

### Task 6: Diario de operaciones y auditoría

**Archivos:** crear `journal/Journal.java`, `JournalEntry.java`, `JournalHandler.java`, `BreakPayload.java` y `audit/AuditLog.java`. Pruebas: `journal/JournalTest.java` y `audit/AuditLogTest.java`.

**Interfaces:**
- `record JournalEntry(long id, String kind, String payload, String status, long createdAt)`.
- `interface JournalHandler { String kind(); Outcome reconcile(JournalEntry e); enum Outcome { APPLY, REVERT, RETRY_LATER } }`.
  - `reconcile` corre en el hilo principal y puede mirar el mundo.
  - `RETRY_LATER` se usa cuando el mundo del payload no está cargado.
- `Journal(Database)`:
  - `long begin(Connection c, String kind, String payload) throws SQLException`: síncrono, con la conexión de una transacción que ya existe. Para usarlo dentro de `Database.transaction`.
  - `CompletableFuture<Void> applied(long id)` y `reverted(long id)`.
  - `CompletableFuture<List<JournalEntry>> pending()`.
  - `void register(JournalHandler)`.
  - `CompletableFuture<Integer> reconcileAll(Executor main)`: lee los pendientes, llama a cada handler en `main` y marca el resultado. Devuelve cuántos resolvió. Un pendiente sin handler registrado se deja como está y se avisa (WARNING) una vez.
- `record BreakPayload(UUID deviceId, BlockPos pos, String type, UUID owner)` con `String toJson()` y `static BreakPayload fromJson(String)`.
- `AuditLog(Database)`: `record(String actor, String action, String target, String detail)` (sin esperar) y `CompletableFuture<List<String>> last(int n)` (líneas ya formateadas con fecha).

- [ ] **Paso 1: escribir las pruebas que fallan.**

```java
@Test void beginInsideTransactionIsRolledBackWithIt() // transaction{ begin(...); throw } → pending() vacío
@Test void reconcileApplyMarksApplied()
@Test void reconcileRevertMarksReverted()
@Test void retryLaterStaysPending()
@Test void unknownKindStaysPendingAndWarnsOnce()      // Logger con Handler de prueba: 1 aviso aunque haya 3 entradas
@Test void reconcileIsIdempotent()                    // llamar reconcileAll dos veces: el handler corre una sola vez por entrada
@Test void breakPayloadRoundTrips()
@Test void auditLastReturnsNewestFirst()
```

- [ ] **Paso 2:** esperado: FAIL.
- [ ] **Paso 3:** implementar.
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: diario de operaciones y auditoría».

### Task 7: Colocar y romper dispositivos

**Archivos:** crear `device/ChunkMarkers.java`, `DeviceDisplays.java`, `PlacementRules.java`, `DeviceService.java` y `DeviceListener.java`. Pruebas: `device/PlacementRulesTest.java` y `DeviceServiceTest.java`.

**Interfaces:**
- `ChunkMarkers`: en el PDC del chunk, la clave `rpgroll_utilities:devices` guarda un STRING con un JSON `{"x,y,z": "uuid|type|owner"}`.
  - Métodos: `put(Chunk, BlockPos, UUID, String type, UUID owner)`, `remove(Chunk, BlockPos)` y `Map<BlockPos, Marker> read(Chunk)`.
  - `record Marker(UUID id, String type, UUID owner)`.
- `DeviceDisplays`:
  - `ItemDisplay spawn(Device)`: en el centro del bloque, escala 1.002, `setPersistent(true)`, PDC `rpgroll_utilities:device` = uuid. El ítem lleva el `item_model` de `type.model(state)` o el base.
  - `void update(Device)`: cambia el modelo al cambiar el estado.
  - `void remove(Device)`, `List<ItemDisplay> find(Device)` (en el chunk, por PDC) y `void ensureOne(Device)`: borra los sobrantes y crea el que falte.
- `PlacementRules(int perPlayer, int perChunk, Set<String> disabledWorlds)`.
  - `Optional<String> deny(PlaceContext c)`.
  - `record PlaceContext(String world, boolean hasPlacePerm, boolean hasTypePerm, boolean hasTierPerm, boolean bypass, int ownerCount, int chunkCount)`.
  - Devuelve claves de idioma: `place.denied.world`, `.permission`, `.tier`, `.limit-player` y `.limit-chunk`.
  - Un límite `-1` es ilimitado. `bypass` se salta los límites, pero no el mundo.
- `DeviceService` (hilo principal salvo donde se indica):
  - `void place(Player p, Block block, DeviceType type)`:
    1. Crear `Device` en estado `PENDING` (solo en memoria), ponerlo en el índice, escribir el marcador y el display. Con un ítem ligado, el índice y el display esperan a que confirme el UPDATE (una copia comparte el UUID con el dispositivo vivo).
    2. Ítem sin UUID: `repo.insert` con estado `OFF` y acceso `TRUSTED`. Ítem ligado (`boundId`): `UPDATE … WHERE id=? AND world IS NULL`; si toca 0 filas es una copia: quitar portador y display, confiscar el ítem y auditar `device.copy-rejected`.
    3. Al confirmar, en `main`: estado `OFF`, `markDirty` y alta en el planificador.
    4. Si la escritura falla: quitar el portador (y el display, si se puso), devolver el ítem al jugador (o soltarlo) y auditar.
  - `boolean breakDevice(Device d, Player actorOrNull)`:
    1. Si `d.busy` o el estado es `PENDING`, devuelve false.
    2. Disparar `DeviceBreakEvent`; si se cancela, false.
    3. Poner `busy = true`, sacarlo del planificador y cerrar los menús abiertos de ese dispositivo.
    4. En una transacción: `journal.begin("device.break", payload)` + posición a NULL y estado `OFF` (forma de ítem) + guardar el inventario actual.
    5. Al confirmar, en `main`: borrar el display, poner el portador en `AIR`, quitar el marcador, soltar **un** ítem ligado (`createBound(type, id)`) y sacarlo del índice. El contenido no se suelta.
    6. Después: `journal.applied`.
    7. Si falla la transacción del paso 4: `busy = false` y vuelve al planificador. No se toca el mundo.
  - `void registerJournalHandlers(Journal j)`. Para `device.break`:
    - Si el portador sigue en la posición del payload y el marcador tiene el mismo deviceId: REVERT (restaurar la posición con `WHERE id=? AND world IS NULL`; el dispositivo sigue vivo). Si el UPDATE toca 0 filas, el ítem ligado ya se colocó en otro sitio: se trata como APPLY y se quitan el portador y el marcador sobrantes.
    - Si falta el portador: APPLY (la fila ya está en forma de ítem).
    - La marca del diario se encadena a la escritura: si falla, la entrada sigue `pending`.
    - Si el mundo no está cargado: RETRY_LATER.
- `DeviceListener`:
  - `BlockPlaceEvent` en HIGH (`ignoreCancelled`): si `idOf(item)` es un tipo registrado, `rules.deny` y `DevicePlaceEvent` deciden; si alguno lo niega, se cancela el evento. En MONITOR (`ignoreCancelled`): `service.place`.
  - `BlockBreakEvent` (HIGH, `ignoreCancelled`) sobre una posición del índice:
    1. Cancelar el evento vanilla.
    2. Comprobar el acceso (dueño, confiado si `access=TRUSTED`, o `rpgutilities.bypass`) y el permiso `machine.break`.
    3. Llamar a `service.breakDevice`.
  - `PlayerInteractEvent` (clic derecho al portador): comprobar el acceso y `machine.use` y abrir `DeviceMenu` (Tarea 10).

**Por qué la reconciliación de la rotura es correcta (va en el javadoc de `DeviceService`):**
- Desde Minecraft 1.17 las entidades (ítems soltados, displays) se guardan aparte de los bloques, así que soltar el contenido no sería atómico con quitar el portador.
- Por eso el contenido nunca se suelta: vive en la base y sale un único ítem ligado al UUID.
- Si tras una caída sobrevive el ítem y también vuelve el dispositivo (REVERT), el ítem es una copia: al colocarlo el UPDATE condicional toca 0 filas y se confisca.
- El ítem del dispositivo se suelta en el mundo y **nunca** va al inventario del jugador, que se guarda por separado.

- [ ] **Paso 1: escribir las pruebas que fallan.**

```java
// PlacementRulesTest
@Test void disabledWorldDeniesEvenWithBypass()
@Test void missingPermissionDenies()
@Test void playerLimitDeniesAtLimitNotBelow()   // perPlayer=2: ownerCount 1 → ok, 2 → place.denied.limit-player
@Test void minusOneIsUnlimited()
@Test void bypassSkipsLimits()
// DeviceServiceTest (Mockito para World/Block/Chunk; repo y journal reales sobre SQLite; MainQueue drenada a mano)
@Test void breakDropsInventoryAndEmptyDeviceItemAtTheBlock()
@Test void secondBreakWhileBusyIsRejected()
@Test void failedBreakTransactionLeavesWorldUntouched()   // Database cerrada → breakDevice; el portador sigue, busy=false
@Test void reconcileRevertsWhenCarrierStillThere()
@Test void reconcileAppliesWhenCarrierGone()
@Test void placeFailureReturnsItemAndClearsCarrier()      // insert con posición duplicada
```

- [ ] **Paso 2:** esperado: FAIL.
- [ ] **Paso 3:** implementar.
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: colocar y romper dispositivos con diario».

### Task 8: Guardas contra pistones, explosiones y cambios de bloque

**Archivos:** crear `device/DeviceGuardListener.java`. Prueba: `device/DeviceGuardListenerTest.java`.

**Interfaces:**
- `DeviceGuardListener(ChunkIndex, DeviceService, ExplosionPolicy)`, con `enum ExplosionPolicy { IMMUNE, BREAK }`.
- La política se lee de `security.yml` (`explosions: immune` por defecto).
- Eventos:
  - `BlockPistonExtendEvent` / `BlockPistonRetractEvent`: cancelar si algún bloque movido, o su destino, está en el índice.
  - `EntityExplodeEvent` / `BlockExplodeEvent`: quitar de `blockList()` las posiciones del índice. Con `BREAK`, además llamar a `breakDevice(d, null)` para cada una.
  - `EntityChangeBlockEvent`, `BlockBurnEvent`, `BlockFadeEvent`, `LeavesDecayEvent` y `BlockFormEvent` sobre una posición del índice: cancelar.

- [ ] **Paso 1: escribir las pruebas que fallan.**

```java
@Test void pistonPushingACarrierIsCancelled()
@Test void pistonPushingIntoACarrierPositionIsCancelled()
@Test void immuneExplosionRemovesCarriersFromBlockList()
@Test void breakExplosionBreaksThroughTheJournal()        // verify(service).breakDevice(device, null)
@Test void endermanCannotTakeACarrier()
```

- [ ] **Paso 2:** esperado: FAIL.
- [ ] **Paso 3:** implementar.
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: guardas de pistones, explosiones y cambios de bloque».

### Task 9: Carga, descarga y reconciliación de chunks

**Archivos:** crear `device/Reconciler.java`. Modificar `DeviceListener` (eventos de chunk). Prueba: `device/ReconcilerTest.java`.

**Interfaces:**
- `Reconciler.plan(Map<BlockPos, Marker> markers, List<DeviceRow> rows, Predicate<BlockPos> carrierPresent)` devuelve un `ReconcilePlan(List<DeviceRow> activate, List<DeviceRow> markBroken, Map<BlockPos, Marker> recreateRows, List<BlockPos> dropMarkers)`. Es una función pura: aquí está la lógica que se prueba.
- Las cuatro reglas:
  1. Fila + portador + marcador: `activate`.
  2. Fila sin portador: `markBroken` (fuera del índice, contenido en la base).
  3. Marcador + portador sin fila: `recreateRows`.
  4. Marcador sin portador ni fila: `dropMarkers`.
- Un portador sin marcador ni fila es un bloque vanilla y no se toca.
- `ChunkLoadEvent`:
  - `repo.loadChunk` y, en `main`, `plan` y aplicarlo.
  - Para `activate`: crear el `Device`, `ensureOne` del display, índice, planificador y, después, la simulación offline (fase 2; aquí no se hace nada).
- `ChunkUnloadEvent`: volcar en un `saveBatch` los dispositivos sucios del chunk, y después sacarlos del índice y del planificador.
- Al habilitar: aplicar lo mismo a los chunks ya cargados (`Bukkit.getWorlds()` → `getLoadedChunks()`).
- Después: `journal.reconcileAll(main)`, una vez al habilitar y otra en `ServerLoadEvent`.

- [ ] **Paso 1: escribir las pruebas que fallan.**

```java
@Test void rowCarrierAndMarkerActivates()
@Test void rowWithoutCarrierIsMarkedBroken()          // WorldEdit lo borró
@Test void markerAndCarrierWithoutRowRecreatesRow()   // apagado tras poner y antes de que la base confirmara
@Test void markerWithoutCarrierOrRowIsDropped()
@Test void copiedCarrierWithoutMarkerIsInert()        // portador en el mundo, sin marcador ni fila → nada en el plan
@Test void unloadFlushesDirtyDevices()                // DeviceRepository real: sucio → unload → loadChunk devuelve el estado nuevo
```

- [ ] **Paso 2:** esperado: FAIL.
- [ ] **Paso 3:** implementar.
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: reconciliación al cargar y descargar chunks».

### Task 10: Planificador central y volcado periódico

**Archivos:** crear `scheduler/UtilitiesScheduler.java` y `DegradeLevel.java`. Prueba: `scheduler/UtilitiesSchedulerTest.java`.

**Interfaces:**
- `enum DegradeLevel { NORMAL, REDUCED_FX, SLOW, PAUSE }`.
  - Se decide por la media de MSPT contra `performance.yml`: `degrade.reduced-fx-mspt: 40`, `slow-mspt: 45`, `pause-mspt: 48`.
  - Para volver a un nivel más bajo hacen falta 100 ticks seguidos por debajo del umbral.
- `UtilitiesScheduler(LongSupplier nanoTime, LongSupplier gameTime, DoubleSupplier mspt, long budgetNanos, int maxOpsPerTick) implements Runnable`.
  - `register(Device)`, `unregister(UUID)`, `sleep(UUID)` y `wake(UUID)`.
  - `DegradeLevel level()` y `Stats stats()`, con `record Stats(int active, int sleeping, long lastTickNanos, long ticksOverBudget)`.
- Cada `run()`:
  1. Recorre la cola en round robin, empezando donde se quedó.
  2. Ejecuta los dispositivos que tocan (`gameTime - lastTick >= interval`; con `SLOW`, el intervalo × 2; con `PAUSE`, los no esenciales se saltan) con `tick(view, gameTime - lastTick)` y actualiza `lastTick`.
  3. Para al agotar el presupuesto de tiempo o de operaciones.
- Una excepción en `tick` pone el dispositivo en `ERROR`, lo saca de la cola y lo audita una vez; nunca corta el bucle.
- Los valores por defecto: `budgetNanos` sale de `performance.yml` (`max-ms-per-tick: 2`) y `maxOpsPerTick` también (`max-ops-per-tick: 500`).
- Volcado: `runTaskTimer` cada `storage.flush-seconds` (30) × 20 ticks. Toma en `main` instantáneas de los dispositivos sucios, llama a `saveBatch` y limpia `dirty` solo tras confirmar.

- [ ] **Paso 1: escribir las pruebas que fallan.**

```java
@Test void ticksOnlyWhenIntervalElapsed()
@Test void passesElapsedTicksNotOne()                 // intervalo 10, gameTime avanza 25 → tick recibe 25
@Test void stopsAtTimeBudgetAndResumesNextTickWhereItStopped()
@Test void stopsAtOpsBudget()
@Test void sleepingDevicesAreSkippedUntilWoken()
@Test void exceptionInTickMarksErrorAndContinues()
@Test void slowDoublesIntervalAndPauseSkipsNonEssential()
@Test void degradeNeedsHundredCalmTicksToRecover()
```

- [ ] **Paso 2:** esperado: FAIL.
- [ ] **Paso 3:** implementar. En el plugin: `nanoTime = System::nanoTime`, `gameTime = () -> Bukkit.getWorlds().get(0).getGameTime()` y `mspt = Bukkit::getAverageTickTime`.
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: planificador central con presupuesto y degradación».

### Task 11: Menús base

**Archivos:** crear `gui/MainMenu.java`, `DeviceMenu.java`, `AccessMenu.java`, `AdminDevicesMenu.java`, `ConfirmMenu.java` y `gui.yml`. Prueba: `gui/MenuIdsTest.java`.

**Interfaces:**
- Todos extienden `com.sack.rpgroll.gui.InventoryGUI`.
- Toman el título con `MenuSkin.get("utilities").title(id, …)`.
- Leen `menus.pack` de `config.yml` y lo registran con `MenuSkin.register("utilities", …)` al habilitar y al recargar.
- Ids de fondo, fijos: `main`, `device`, `access`, `admin_devices` y `confirm`.
- Sin `MyDevicesMenu`: Sack lo quitó el 2026-11-26 porque repite `/rpgu status`.
- `MainMenu`: las `MenuSection` registradas, ordenadas por `order` y filtradas por permiso. En la fase 1 el núcleo registra solo, para admins, `admin` (order 900).
- `DeviceMenu(Device)`:
  - Las ranuras del inventario del dispositivo son una vista directa: depositar y retirar pasan por `ItemHandler`, nunca por el inventario Bukkit.
  - Muestra el estado (nombre de idioma `state.<estado>`), el dueño, el botón de acceso (solo para el dueño o un admin) y el de información.
  - Se cierra solo si el dispositivo pasa a `busy`.
  - **Clics:** `shift`, `número`, `doble clic` y `arrastrar` sobre ranuras del dispositivo se manejan uno a uno o se cancelan. Nunca se deja pasar el clic vanilla.
- `AccessMenu`: cicla `PRIVATE → TRUSTED → PUBLIC` y muestra la lista de confianza del dueño. Las personas se añaden con `/rpgu trust`.
- `AdminDevicesMenu`:
  - Busca por dueño con `ChatPromptManager`.
  - Por cada dispositivo: teletransportarse, desactivar (estado `PAUSED` y fuera del planificador) y eliminar (`ConfirmMenu` → `breakDevice(d, admin)` + auditoría).
- `ConfirmMenu(Component question, Runnable onYes)`.

- [ ] **Paso 1: escribir la prueba que falla.**

```java
@Test void everyMenuIdHasALangTitleInAllThreeLocales() // claves menu.<id>.title en es/en/pt_BR
@Test void menuIdsAreValidFontPaths()                   // [a-z0-9_/]+ (igual que MenuBackgroundIdsTest de Machines)
@Test void deviceMenuRejectsHotbarSwapIntoDeviceSlots() // InventoryClickEvent NUMBER_KEY sobre ranura del dispositivo → cancelado y nada cambia en ItemHandler
@Test void deviceMenuShiftClickGoesThroughItemHandler()  // MOVE_TO_OTHER_INVENTORY desde el jugador → insert(simulate=false) llamado una vez
```

- [ ] **Paso 2:** esperado: FAIL.
- [ ] **Paso 3:** implementar. Botones con `ItemBuilder` de la Lib y `MenuSkin.button`/`filler`.
- [ ] **Paso 4:** esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: menús base, acceso y administración de dispositivos».

### Task 12: `/rpgu`, copias, dispositivo de diagnóstico y `/dar`

**Archivos:** crear `command/RpguCommand.java`, `RpguAdminCommands.java`, `storage/Backups.java` y `debug/DebugBufferType.java`. Pruebas: `command/RpguCommandTest.java`, `storage/BackupsTest.java` y `debug/DebugBufferTypeTest.java`.

**Interfaces:**
- `RpguCommand implements CommandExecutor, TabCompleter`. Se registra con `BrigadierCommands.register(this, "rpgutilities", desc, List.of("rpgu"), cmd, cmd, "rpgutilities.use")`.
- Subcomandos de la fase 1:
  - Jugador: `help`, `menu`, `status` y su alias `machines` (dispositivos propios con tipo, posición y estado, por `repo.byOwner`), `trust <jugador>` y `untrust <jugador>`.
  - Admin (`rpgutilities.admin`): `admin`, `reload` (config, lang, performance, security y menús; **no** `storage.yml`), `give <jugador> <id> [cantidad]`, `inspect` (el dispositivo que se mira: id, tipo, dueño, estado y datos), `debug` (alterna el registro detallado), `performance` (`stats()` y nivel de degradación), `modules` (expansiones registradas y versiones), `integrations` (soft-depends presentes), `validate` (valida configs y tipos registrados), `backup`, `restore <copia> confirm`, `machine list <jugador>`, `machine remove <id> confirm`, `machine recover <id>` y `audit [n]`.
- Los demás subcomandos de la spec (`research`, `energy`, `networks`…) los añade su fase. Hasta entonces no aparecen en el autocompletado.
- `Backups`:
  - `CompletableFuture<Path> backup(Database, Path dir)`. En SQLite: `VACUUM INTO '<dir>/<yyyyMMdd-HHmmss>.db'` más una copia de los YAML a `<dir>/<fecha>/config/`.
  - En MySQL, futuro fallido con el mensaje de idioma `backup.mysql` («usa mysqldump»).
  - `void scheduleRestore(Path dataFolder, String name)` escribe `restore.pending`.
  - `static void applyPendingRestore(Path dataFolder, Logger)` se llama en `onEnable` **antes** de abrir la base. Si existe `restore.pending`: mueve `data.db` a `backups/antes-de-restaurar-<fecha>.db`, copia la copia elegida a `data.db` y borra el marcador.
- `machine recover <id>`: para un dispositivo `broken`, crea en el hilo principal un cofre de entrega con su inventario, más el ítem del dispositivo, a los pies del admin. Después `delete` + auditoría.
- `DebugBufferType implements DeviceType`:
  - `id = "debug_buffer"`, tier 0, carrier `LODESTONE`, `tickInterval = 20`, `inventorySize = 9`, `essential = false`.
  - En cada `tick`, suma `elapsedTicks` a `data("ticks")` y llama a `markDirty`.
  - Solo se registra si `config.yml` tiene `debug.test-devices: true` (por defecto `false`). Es una herramienta de diagnóstico para admins, documentada.
- `Things.give(this, "utilities", () -> ids registrados, id -> api.createItem(id, 1))`.

- [ ] **Paso 1: escribir las pruebas que fallan.**

```java
@Test void adminSubcommandsAreHiddenWithoutPermission()   // onTabComplete con sender sin admin: no aparece "restore"
@Test void restoreWithoutConfirmDoesNothing()             // no crea restore.pending
@Test void removeWithoutConfirmDoesNothing()
@Test void backupWritesAReadableSqliteCopy()              // abrir la copia con DriverManager: u_device existe
@Test void pendingRestoreSwapsTheFileAndKeepsTheOld()
@Test void debugBufferAccumulatesElapsedTicks()           // tick(view, 25) dos veces → data("ticks") = "50"
```

- [ ] **Paso 2:** esperado: FAIL.
- [ ] **Paso 3:** implementar. Textos en `lang/*.yml`; los alias en `command-words.yml` (`rpgutilities: {es: utilidades, pt: utilidades}`).
- [ ] **Paso 4:** esperado: PASS. Después correr todo: `./gradlew :utilities:test`. Esperado: PASS.
- [ ] **Paso 5:** commit: «Utilities: /rpgu, copias, recuperación y dispositivo de diagnóstico».

### Task 13: Banco de pruebas, compilación y documentos

**Archivos:**
- Crear `docs/utilities/QA.md`.
- Modificar `docs/utilities/FEATURES.md` (filas `core_*` de la fase 1), `DEVELOPMENT_STATUS.md` y `CHANGELOG.md`.

- [ ] **Paso 1: preguntar a Sack** si compilar `:utilities` (`./gradlew :utilities:jar -Prpgroll.dev=true` para el banco). No seguir sin su sí.
- [ ] **Paso 2: montar el banco**, con el patrón de `E:\Dev\scratchpad\structures-20261123`.
  - Docker con Paper 26.3 build 262 y Java 25.
  - Plugins: RPGRoll-Lib 1.1.13 (jar de la tienda), el jar de Utilities, WorldGuard y GriefPrevention.
  - `config.yml` con `debug.test-devices: true`.
  - La base en un volumen de Docker, nunca en el montaje de Windows.
  - Mundo plano con `difficulty peaceful`.
- [ ] **Paso 3: escribir `qa.js` (mineflayer), con estas comprobaciones:**
  1. `/dar utilities:debug_buffer`, colocarlo y verificar el display por `/rpgu inspect`.
  2. Meter 64 piedras desde el menú, `/stop` y arrancar: siguen las 64, `ticks` creció y el display es único.
  3. Romperlo: sale 1 debug_buffer ligado (sin piedras sueltas) y `/rpgu inspect` ya no lo encuentra. Colocarlo de nuevo: vuelven las 64 piedras.
  4. **Apagado brusco:** poner otro, llenar, ordenar la rotura y matar el contenedor (`docker kill`) justo tras el `pending`. Al arrancar: o el dispositivo sigue con su contenido, o hay un ítem ligado que lo restaura. Si quedan las dos cosas, colocar el ítem se rechaza y se audita (`device.copy-rejected`). El contenido nunca existe dos veces.
     - Forzar el punto exacto con la propiedad de sistema `-Drpgu.test.haltAfterJournal=true`: hace `Runtime.halt` tras la transacción del paso 4 de `breakDevice`. Solo existe con el jar `-Prpgroll.dev`.
  5. Pistón empujando el portador: no se mueve. TNT al lado: el portador sigue y el contenido no sale.
     Una tolva debajo y otra encima del portador: no sacan ni meten nada.
  6. Un jugador ajeno no lo abre ni lo rompe (`access=TRUSTED` sin confianza). Con `/rpgu trust`, sí.
  7. Claim de GriefPrevention de otro jugador: no se puede colocar.
  8. `//set air` de WorldEdit sobre el portador y recargar el chunk: `/rpgu machine list` lo muestra roto. `/rpgu machine recover` lo devuelve.
  9. `/rpgu backup`, `/rpgu restore <copia> confirm` y reinicio: vuelve el estado de la copia.
  10. Repetir 1–3 en Paper 26.1.2 build 74.
- [ ] **Paso 4: carga.** 1200 `debug_buffer` (carga de referencia del diseño) repartidos en 30 jugadores falsos (`/rpgu give` + colocación por comando de prueba). Anotar en `docs/utilities/perf/fase1.md` MSPT medio y p95 durante 5 min, `stats()` y el hardware.
- [ ] **Paso 5: documentos.**
  - `QA.md`: cómo levantar el banco.
  - FEATURES: las filas `core_*` cubiertas pasan a «En pruebas» o «Validado», con la columna de pruebas.
  - DEVELOPMENT_STATUS: fase 1 cerrada o con pendientes.
  - CHANGELOG: entrada «0.1.0 (sin publicar)».
- [ ] **Paso 6:** recompilar **sin** `-Prpgroll.dev` solo si Sack lo pide. El jar de desarrollo se salta la licencia.
- [ ] **Paso 7:** commit, si está autorizado: «Utilities: banco de QA y documentos de la fase 1».

---

## Fuera de esta fase (no implementar aquí)

- Energía, materiales, recetas, investigación, mejoras y fluidos: fases 2, 3 y 7.
- Firma HMAC de ítems con valor (`ValueSigner`): fase 2, junto a las baterías.
- Simulación offline: fase 2. El gancho en `Reconciler.activate` queda vacío y comentado con «fase 2».
- Acceso por equipo con RPGRoll-Guilds: fase 7.
- Perfiles de balance e informes: fase 14.
