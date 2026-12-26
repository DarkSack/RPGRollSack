# Vehículos V2: túneles e Industrial — plan de implementación

> **Para quien lo ejecute:** superpowers:executing-plans, nativo. **Pendiente del visto bueno de Sack.**

**Objetivo:** un modo túnel que excava recto, en rampa y con giros de 90°, y la Perforadora industrial (3×3), que se fabrica a partir de la Ligera.

**Arquitectura:** el modo túnel es otra forma de mover el mismo vehículo: `Mover` sigue para el modo libre y `Grid` decide casillas. Las cuentas de
casillas van sin Bukkit. La excavación, el registro de lo picado y el guardado de la V1 no cambian. Las piezas de un módulo pasan a colocarse
respecto a su ranura, para que un mismo módulo sirva en los dos vehículos.

**Tecnología:** la de la V1. **Diseño:** `docs/superpowers/specs/2026-12-26-machines-vehiculos-design.md`, secciones 9, 11, 12 y 15.

## Restricciones globales

- Las de la V1 siguen: RPGRoll-Machines no se toca, solo Java, menús dibujados, tres idiomas, nada exige comandos, nunca se cargan chunks.
- El taladro se enciende y se apaga (Sack, 2026-12-26). También en modo túnel: apagado, avanza alineado sin picar.
- Industrial: nivel 2, 5 bloques/s, 3×3, 8 bloques/s de picado, dureza 5, 36 pilas, 600 000 RE, 8 RE/tick al conducir.
- Topes: 2 bloques por tick por vehículo y 8 entre todos. 20 vehículos excavando, 2 ms por tick de media como mucho.
- Una Ligera ya colocada antes de la V2 sigue igual: mismas piezas a la vista, módulos, bodega y energía.
- Banco: un servidor cada vez, con tope de 2 procesadores, y nunca con Sack jugando. El PC se apaga con los picos de carga.

## Decisiones mías, a corregir si no encajan

- **Control del modo túnel:** botón en el panel. W avanza; mirar más de 30° arriba o abajo hace rampa; A o D gira 90°.
- **Giro dentro de la roca:** con el taladro encendido excava antes una cámara del largo del vehículo. La barra dice cuánto falta.
- **Agua o lava delante:** se para y avisa. El módulo Sellador queda para la V3, con la ranura de accesorios.
- **Módulos compartidos:** el taladro, las orugas, el nitro y los contenedores sirven en los dos. En la Industrial se ven más grandes.
- **La Ligera se gasta al fabricar la Industrial**, vacía y sin módulos extra. Si lleva algo dentro, la mesa no la acepta y dice por qué.

## Atención de la revisión

1. Fabricar con una Ligera cargada: se perdería la bodega. La mesa la rechaza → Tarea 2.
2. Ancho impar: con 3×3 el centro va en mitad del bloque y no en el borde. Mal alineada, excava cuatro de ancho → Tareas 3 y 4.
3. Activar el modo túnel en diagonal dentro de roca: no cabe al enderezarse. No se activa y lo dice → Tarea 4.
4. Un bloque colocado encima del vehículo lo deja atrapado (visto en el banco de la V1): no se puede colocar dentro → Tarea 5.
5. Un corte a mitad de la cámara de giro: vuelve quieto, en modo túnel y alineado → Tareas 4 y 7.

6. Tras un apagón justo al colocar queda en el inventario una copia del ítem (visto en `cortes.js`). Hoy no sirve de nada. Si la mesa la gastara y
   borrara la fila, otra copia pasaría por un vehículo nuevo → Tarea 2.

## Tareas

### Tarea 1: piezas respecto a la ranura

`def/{VehicleDef,ModuleDef,Catalog}`, `vehicle/VehicleBody`, `vehicles/light_drill.yml`, `modules/*.yml`.

- [ ] Prueba `CatalogTest.theLightDrillLooksTheSame`: la posición final de cada pieza de la Ligera es la de la V1, con todos los módulos.
- [ ] `slots: {front: {size: small, at: [0, 0.8125, 1.55], scale: 1}}`; el `at` de un módulo pasa a ser relativo. El formato corto (`front: small`) da un aviso claro.
- [ ] `SlotDef(Size size, double x, double y, double z, double scale)`; `VehicleBody.add(Part, SlotDef)`.

### Tarea 2: ingredientes que son vehículos

`utilities/api/UtilitiesApi`, `recipe/TableCrafter`, `VehicleItems`.

- [ ] Prueba `TableCrafterTest.anIngredientCanRefuse`: con una Ligera ocupada y otra vacía gasta la vacía; solo con la ocupada, no fabrica.
- [ ] `UtilitiesApi.guardIngredient(Plugin owner, String id, Predicate<ItemStack> usable)`. Solo se añade: sin guardia, todo igual.
- [ ] La mesa rechaza la copia de un vehículo que está fuera. Al fabricar, la fila del gastado se marca `spent` en la misma transacción que guarda
  la mesa; nunca se borra, para que otra copia siga siendo una copia.
- [ ] Prueba `VehicleStoreTest.aSpentVehicleNeverComesBack`.

### Tarea 3: cuentas de casillas

`drive/Grid.java`, sin Bukkit.

- [ ] Pruebas `GridTest`: sección de 2×2 y 3×3 en los cuatro rumbos; centro en borde o en mitad según el ancho; rampa que sube y baja un bloque por casilla con el techo libre; cámara de giro donde el cuerpo cabe a 0°, 45° y 90°.
- [ ] `Grid.align(double x, double z, float yaw, int width)`, `Grid.ahead(Pose, Slope, int width, int height)`, `Grid.chamber(Pose, double length, int height)`.

### Tarea 4: modo túnel

`drive/Tunneler.java`, `vehicle/{Vehicle,VehicleService,Digger}`, opción nueva guardada en `options`.

- [ ] Avanza a la casilla siguiente cuando la sección está vacía; pica como en la V1 mientras no lo esté.
- [ ] Rampas, giro con cámara y parada ante líquidos. Avisos: «excavando el giro 12/30», «hay agua delante», «no cabe para alinearse».

### Tarea 5: nada se construye dentro de un vehículo

`VehicleListener`.

- [ ] Colocar un bloque que toca el cuerpo se cancela; un pistón que empujaría uno dentro, también.

### Tarea 6: la Industrial

`vehicles/industrial_drill.yml`, `recipes.yml`, `lang/*`, `art/*`, `gui/PanelMenu`.

- [ ] Modelos: cuerpo y vehículo entero; el resto son los módulos a escala. Silueta propia en los fondos de panel y módulos.
- [ ] Botón del modo túnel, dibujado. `ResourcesTest` lo cubre.

### Tarea 7: banco y cliente

- [ ] `prueba.js` de la V1 sigue en verde sin cambios.
- [ ] `tunel.js`: 200 bloques rectos, rampa de 10 arriba y abajo, giro de 90° en roca, agua delante y región ajena en medio.
- [ ] `cortes.js`: diez, con la Industrial en modo túnel, dos de ellos a mitad de un giro.
- [ ] `carga.js`: 20 Industriales excavando, 2 ms de media como mucho.
- [ ] Cliente 26.3: conducción, rampas, giro, menús y los módulos a escala. Capturas y `QA.md`.
