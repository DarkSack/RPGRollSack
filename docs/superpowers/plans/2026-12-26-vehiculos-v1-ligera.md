# Vehículos V1: Perforadora ligera — plan de implementación

> **Para quien lo ejecute:** se usa superpowers:executing-plans (nativo, en la misma sesión). Sack aprobó el diseño completo y pidió plan y código seguidos el 2026-12-26.

**Objetivo:** la Perforadora ligera completa: se fabrica, se coloca, se conduce, pica a la bodega, gasta RE, cambia tres módulos a la vista, se recarga y descarga en un muelle, y aguanta diez cortes sin perder ni duplicar nada.

**Arquitectura:** módulo nuevo `machines-vehicles` (plugin `RPGRoll-Vehicles`) que depende de RPGRoll-Lib y RPGRoll-Utilities. La base de datos de Utilities manda y las entidades son desechables. Lo que toca mundo y base a la vez se apunta en los dos lados (filas `mv_dug` y datos del chunk) y se compara al cargar el chunk. Las cuentas van en clases sin Bukkit.

**Tecnología:** Java 25, Paper API 26.1.1, JUnit 5, SQLite/MariaDB por `Database` de Utilities, SackResourcePack para el paquete.

**Diseño:** `docs/superpowers/specs/2026-12-26-machines-vehiculos-design.md`

## Restricciones globales

- RPGRoll-Machines no se toca. Utilities solo gana API; nada existente cambia de comportamiento.
- Solo Java. Nada de Bedrock.
- La conducción la mueve el servidor (raíz `ItemDisplay`, piezas y piloto como pasajeros).
- Energía RE. Ligera: 200 000 RE, 4 RE/tick conduciendo, 250 RE por piedra (dureza 1,5), en proporción a la dureza, de ×0,3 a ×12.
- Ligera: 6 bloques/s, marcha atrás 2,5, sección 2×2, 4 bloques/s de picado, dureza máxima 3, 18 pilas de bodega.
- Topes: 2 vehículos fuera por jugador, 4 por chunk, 2 bloques/tick por vehículo, 8 bloques/tick entre todos.
- Nunca carga ni genera chunks, ni rompe irrompibles, bloques con datos, dispositivos de Utilities o la lista `deny`.
- Todo menú lleva fondo dibujado y versión de cofre normal sin el paquete.
- Textos en es, en y pt_BR. Nada exige comandos.
- El vehículo nunca se destruye.

## Atención de la revisión

1. Un corte entre picar y guardar: el bloque vuelve con el mineral en la bodega, o al revés → Tareas 3 y 8.
2. Paper guarda al jugador montado junto con la raíz (`RootVehicle`): al volver tras un corte habría un vehículo fantasma → Tareas 4 y 8.
3. Bodega llena a mitad de un bloque con varios drops: se comprueba el sitio antes de romper; nunca se tira nada al suelo → Tarea 5.
4. Quitar el contenedor con la bodega ocupada por encima de lo que queda: se rechaza con motivo → Tarea 6.
5. Copia del ítem del vehículo (creativo, corte antes de guardar al jugador): la segunda no se coloca → Tareas 3 y 8.

## Archivos

| Archivo | Qué hace |
|---|---|
| `utilities/.../api/UtilitiesStorage.java` | Transacciones y guardado acompañado, para expansiones |
| `utilities/.../api/UtilitiesApi.java` | + `storage()`, `registerItem`, `trusts`, `push` |
| `machines-vehicles/.../def/{VehicleDef,ModuleDef,SlotType,Catalog}.java` | Definiciones de `vehicles/*.yml` y `modules/*.yml`, con sus errores |
| `.../drive/{DriveMath,DigMath,Section}.java` | Cuentas sin Bukkit: velocidad, giro, energía, ritmo, bloques de la sección |
| `.../store/{VehicleMigrations,VehicleRow,VehicleStore,DugLog,ChunkDug}.java` | Tablas, guardado y registro de lo picado |
| `.../vehicle/{Vehicle,Cargo,VehicleService,VehicleItems}.java` | Estado, bodega, vida del vehículo e ítems |
| `.../body/VehicleBody.java` | Entidades: raíz, piezas, animación |
| `.../tick/{VehicleTick,Digger,Mover,Budget}.java` | La única tarea: conducir, picar y repartir el presupuesto |
| `.../dock/DockType.java` | El muelle, un `DeviceType` |
| `.../gui/{PanelMenu,CargoMenu,ModulesMenu}.java` | Los tres menús |
| `.../{VehiclesPlugin,VehicleListener,VehiclesCommand}.java` | Arranque, eventos y comando |
| `machines-vehicles/art/{modelos,fondos}.py` | Generan `resourcepack/` |

---

### Tarea 1: acceso de las expansiones a la base de Utilities

**Archivos:** crear `api/UtilitiesStorage.java`; modificar `api/UtilitiesApi.java`, `UtilitiesPlugin.java`, `device/DeviceService.java` (save), `device/DeviceRepository.java` (saveBatch). Pruebas: `device/CompanionSaveTest.java`.

**Produce:**
```java
public interface UtilitiesStorage {
    /** Lo que una expansión guarda en la misma transacción que los dispositivos. */
    interface Companion {
        /** Hilo principal: lo pendiente, ya copiado; null si no hay nada. */
        SqlWork<Void> take();
        /** Hilo principal: terminó lo último que dio take(); failure es null si se guardó. */
        void done(Throwable failure);
    }
    Dialect dialect();
    <T> CompletableFuture<T> transaction(SqlWork<T> work);
    void companion(Plugin owner, Companion companion);   // null lo quita
    CompletableFuture<Void> flush();                      // vuelca ya dispositivos y acompañantes
}
// UtilitiesApi
UtilitiesStorage storage();
void registerItem(Plugin owner, String id, Supplier<ItemStack> factory);  // salida de recetas, /rpgu give y /dar
boolean trusts(UUID owner, UUID who);
int push(DeviceView device);   // su inventario, a las máquinas y tuberías pegadas; cuántos salieron
```

- [ ] Prueba `companionGoesInTheSameTransaction`: el acompañante lanza `SQLException` → la fila del dispositivo se guarda sola en el reintento, `done` recibe el fallo y `take` vuelve a pedirse en el siguiente volcado.
- [ ] Prueba `companionAloneIsSaved`: sin dispositivos sucios, `save(List.of())` guarda lo del acompañante.
- [ ] Prueba `bothOrNeither`: el lote falla en el dispositivo → lo del acompañante no queda escrito a medias.
- [ ] Implementar y pasar `:utilities:test`. Commit.

### Tarea 2: módulo, definiciones y cuentas

**Archivos:** `settings.gradle.kts`, `licensing.properties` (`machines-vehicles=0`), `machines-vehicles/build.gradle.kts`, paquetes `def` y `drive`, `vehicles/perforadora_ligera.yml`, `modules/*.yml`. Pruebas: `CatalogTest`, `DriveMathTest`, `DigMathTest`, `SectionTest`.

**Produce:**
```java
enum SlotType { FRONT, MOTION, STORAGE }
record ModuleDef(String id, SlotType slot, int tier, String size, List<Part> parts, Map<String, Double> stats) {}
record Part(String model, String spin /* none|wheel|drill|track */, double x, double y, double z) {}
record VehicleDef(String id, int tier, double maxSpeed, double reverse, double accel, double turn, int driveCost,
                  long battery, int storage, double width, double height, double length, double seat,
                  Map<SlotType, Slot> slots, Map<SlotType, String> defaults, List<Part> body) {}
Catalog.load(Path vehicles, Path modules) -> Catalog(Map<String,VehicleDef>, Map<String,ModuleDef>, List<Problem>)
Optional<String> Catalog.incompatible(VehicleDef v, SlotType slot, ModuleDef m)   // motivo, o vacío
double DriveMath.speed(double now, int throttle, double max, double reverse, double accel)
double DriveMath.turn(double speed, int steer, double degrees, boolean inPlace)
long DigMath.energy(double hardness)            // 250 * clamp(h / 1.5, .3, 12)
double DigMath.progress(double hardness, double perSecond)   // por tick
List<int[]> Section.cells(double x, double y, double z, float yaw, double distance, int width, int height)
```

- [ ] `DigMathTest`: piedra (1,5) = 250; netherrack (0,4) = 75; obsidiana (50) = 3 000; a 4 bloques/s la piedra tarda 5 ticks.
- [ ] `DriveMathTest`: llega a 6 y no la pasa; atrás se queda en −2,5; frena más deprisa que acelera; con ruedas parado no gira y con orugas sí.
- [ ] `SectionTest`: mirando a los cuatro lados y en diagonal, la sección deja sitio al cuerpo de 1,44 de ancho.
- [ ] `CatalogTest`: carga los YAML del jar sin problemas; un módulo de otra ranura o de tamaño mayor da motivo; un archivo roto se omite con aviso y no tumba los demás.
- [ ] Commit.

### Tarea 3: guardado y registro de lo picado

**Archivos:** paquete `store`, `vehicle/{Vehicle,Cargo}.java`. Pruebas con SQLite real: `VehicleStoreTest`, `ChunkDugTest`, `CargoTest`.

**Produce:** tablas `mv_vehicle(id, type, owner, world, x, y, z, yaw, energy, dug_seq, last_used)`, `mv_module(vehicle, slot, module)`, `mv_cargo(vehicle, slot, item)`, `mv_dug(seq, vehicle, world, cx, cz, x, y, z, material, at)`.
`world IS NULL` = en forma de ítem.

```java
CompletableFuture<List<VehicleRow>> VehicleStore.loadAll();
CompletableFuture<Boolean> VehicleStore.place(VehicleRow fresh);  // UPDATE … WHERE world IS NULL; si no hay fila, INSERT; false si ya está fuera
CompletableFuture<Boolean> VehicleStore.pickUp(UUID id);
UtilitiesStorage.Companion VehicleStore.companion();
// Por chunk, lo que el mundo sabe: último número y lo que la base aún no confirmó
record ChunkDug(long last, List<Entry> open) { record Entry(long seq, UUID vehicle, List<byte[]> items) }
record Fix(List<DugRow> clear, List<ChunkDug.Entry> credit) {}
static Fix DugLog.compare(ChunkDug world, List<DugRow> base, ToLongFunction<UUID> savedSeq);
```
Regla: filas con `seq > last` → el mundo perdió la rotura: el bloque se vacía sin dar nada. Entradas con `seq > dug_seq` del vehículo → la base perdió el mineral: entra en la bodega.

- [ ] `ChunkDugTest`: mundo atrasado, base atrasada, los dos iguales, recarga sin caída y dos vehículos en el mismo chunk.
- [ ] `VehicleStoreTest`: segunda colocación del mismo UUID → false; un guardado que falla se repite entero; energía, módulos, bodega y `mv_dug` van en la misma transacción.
- [ ] `CargoTest`: no entra a medias; encoger por debajo de lo ocupado se rechaza.
- [ ] Commit.

### Tarea 4: vida del vehículo en el mundo

**Archivos:** `vehicle/{VehicleService,VehicleItems}.java`, `body/VehicleBody.java`, `VehicleListener.java`, `VehiclesPlugin.java`, `lang/*.yml`, `recipes.yml`, `plugin.yml`.

- [ ] Colocar: clic derecho en el suelo con el ítem; pide sitio libre, `Protection.canPlace`, permiso de nivel y topes. Recoger: golpear agachado siendo el dueño, sin piloto; vuelve como ítem con su UUID y todo dentro.
- [ ] El ítem lleva su UUID desde que se fabrica (`registerItem`). `/vehiculos recuperar` da otra vez el ítem de los guardados: copiarlo no crea nada.
- [ ] Al cargar el chunk se crean las entidades (no persistentes, marcadas) y se aplica `DugLog.compare`; al descargarlo se quitan. Una entidad con la marca que el servicio no conoce se borra.
- [ ] El piloto baja antes de guardarse (salir, morir, cambiar de mundo). Al entrar un jugador montado en una raíz desconocida, se le baja y se borra.
- [ ] Commit.

### Tarea 5: conducir y picar

**Archivos:** paquete `tick`. Pruebas: `BudgetTest`.

- [ ] `Mover`: el del prototipo (tres cajas, escalón de 1, gravedad, inclinación); si el chunk de delante no está cargado, se para.
- [ ] `Digger`: por cada bloque, picable → dureza → energía → sitio en la bodega para todos sus drops → `MachineBreakEvent` → bodega y `DugLog`. Lo que cae con él entra en la bodega.
- [ ] `Budget`: 2 por vehículo y 8 en total, por turnos: con 20 vehículos ninguno se queda sin picar.
- [ ] Línea sobre la barra rápida con energía, bodega, velocidad, altura y aviso.
- [ ] Commit.

### Tarea 6: modelos y menús

- [ ] `art/modelos.py`: las piezas del prototipo con namespace `rpgroll_vehicles`, el ítem del vehículo, los iconos de módulos y el muelle encendido y apagado.
- [ ] `art/fondos.py`: `panel`, `cargo` y `modules`, familia forja, con la silueta en el de módulos.
- [ ] Panel: energía, bodega y estado; bodega, módulos y ajustes (girar con la mirada, perforar al empujar). Bodega: todo clic cancelado y movido por código. Módulos: poner, cambiar y quitar, con el motivo si no encaja.
- [ ] Al cerrar bodega o módulos con cambios: `player.saveData()` y guardado inmediato.
- [ ] Prueba `VehiclesPackTest` (modelos y fondos enteros) y `LangKeysTest` (mismas claves en los tres idiomas).
- [ ] Commit.

### Tarea 7: muelle

- [ ] `DockType`: 27 ranuras, nivel 1, búfer y transferencia del nivel; con un vehículo parado a 3 bloques lo recarga y pasa la bodega a su inventario, y empuja a máquinas y tuberías con `push`. Vehículo y muelle van en el mismo guardado (`storage().flush()`).
- [ ] Commit.

### Tarea 8: banco

- [ ] `prueba.js` en Paper 26.1.2: fabricar, colocar, conducir, picar, menús, módulos, muelle, vehículo ajeno, región protegida, bodega llena, desconexión y muerte montado.
- [ ] `cortes.js`: diez `docker kill` mientras pica, descarga, cambia un módulo y se coloca. Tras cada uno: minerales sacados + los que siguen en la pared = los del principio.
- [ ] Carga: 20 excavando ≤ 2 ms de media y 100 aparcados ≤ 0,7 ms.

### Tarea 9: cliente y documentos

- [ ] Verlo en el cliente 26.3 con los tres menús y el muelle.
- [ ] `docs/vehicles/{CHANGELOG,QA}.md` y estado en el diseño. Commit.
