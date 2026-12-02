# RPGRoll Utilities — Seguridad y recuperación

Estado: diseño (Fase 0). Cada medida se marca como **Implementada** solo cuando tenga una prueba que la
cubra.

## 1. Principios

1. **Una sola fuente de verdad por valor.** Energía, fluidos, inventarios de dispositivos, discos y RV
   viven en la base de datos (con caché en memoria). Los ítems solo llevan un UUID y, si hace falta,
   una cifra firmada.
2. **El portador no es un contenedor.** Tolvas, soltadores y plugins de terceros no ven el inventario
   de las máquinas. Solo `ItemHandler` y `FluidHandler` de la API.
3. **Simular antes de mover.** Toda transferencia hace `simulate=true` en origen y destino y después
   ejecuta. Si la ejecución real difiere, se revierte y se audita.
4. **Lo que toca mundo y base a la vez pasa por el diario** (`u_journal`).
5. **Todo tope es finito.** Mejoras, multiplicadores, alcance, nodos por red, dispositivos por jugador,
   chunk y mundo, partículas y entidades.

## 2. Amenazas y medidas

| Amenaza | Medida |
|---|---|
| Duplicar ítems con tolvas o soltadores | El portador no es inventario. Las tolvas vanilla no conectan en v1. |
| Duplicar con pistones | Se cancela `BlockPistonExtend/Retract` si mueve un portador o un bloque dentro del área de un multibloque activo. |
| Duplicar con explosiones | Los portadores salen de la lista de bloques de `EntityExplode`/`BlockExplode`. Configurable: inmunes, o rotos con soltado normal por el diario. |
| WorldEdit/FAWE borra o copia portadores | La reconciliación al cargar el chunk compara el índice con el mundo. Un portador sin registro se queda como bloque vanilla inerte, sin función. Un registro sin portador se marca `broken` y su contenido queda en espera de `/rpgu machine recover`. Copiar un portador nunca crea un dispositivo. |
| Romper una máquina con contenido y valor | El contenido no se suelta: se queda en la base y sale un único ítem ligado al UUID del dispositivo (como una caja de shulker). El diario anota `pending` y la fila pasa a forma de ítem en la misma transacción; se marca `applied` al terminar. Una copia del ítem (creativo o restos de una caída) solo se coloca si el UUID está libre; si no, se confisca y se audita. Así no hay duplicado aunque las entidades y los bloques se guarden por separado. La energía se pierde o se conserva firmada, según `security.yml`. |
| Caída del servidor a mitad de una operación | Al arrancar, cada entrada `pending` se termina si el mundo confirma el efecto o se deshace si no. Ninguna se aplica dos veces: el id de operación es idempotente. |
| Ítems falsificados (NBT editado) | Cifras de valor con HMAC (secreto del servidor, patrón `SerialSigner`). Sin firma válida, el ítem no tiene valor y se audita. La batería portátil no va firmada: su carga está en la base (`u_item_energy`), por UUID, y el ítem solo lleva ese UUID. |
| Copiar en creativo un disco, cápsula o batería | Ítem con UUID: el primer uso lo vincula. Las copias se invalidan y se auditan. |
| Desconexión durante una operación | Las operaciones son del servidor y no esperan al cliente. Los menús se cierran al salir y se devuelve el cursor. |
| Dos pedidos de autocrafteo con los mismos materiales | Reserva transaccional en memoria (fase 6): los materiales reservados no cuentan como disponibles. Se libera al cancelar o al fallar. |
| Recetas circulares | **Implementada (fase 3) para las mesas:** al cargar `recipes.yml` se omite, con el motivo `cycle`, toda receta cuya salida dependa de sí misma a través de recetas anteriores. Límite: el control no ve la compresión de la mesa vanilla, así que una receta que dé un comprimido por menos de 9 del nivel anterior permite duplicar. Lo avisa la cabecera de `recipes.yml`. El control antes de cada pedido de autocrafteo llega con la fase 6. |
| Fabricar en una mesa con ítems parecidos a un ingrediente | **Implementada (fase 3):** solo valen ítems vanilla sin modificar, nuestros materiales y comprimidos. Se rechazan los renombrados, encantados, con descripción, dañados, con PDC o `custom_data` ajenos, los dispositivos, la batería portátil, el medidor y la mano secundaria (unitarias y banco A5). Un comprimido tampoco vale como bloque en la receta vanilla de la primera mesa. |
| Fabricar sin espacio o con más de lo que alcanza | **Implementada (fase 3):** el crafteo se simula en una copia del inventario y se aplica de una vez en el hilo principal. Sin hueco para la salida no se gasta nada, ni ítems ni RE. Mayús+clic hace exactamente las que alcanzan y cada batería sale con su UUID (unitarias y banco A3, A4 y A7). |
| Usar una mesa o un dispositivo que ya no vale con el menú abierto | **Implementada (fase 3):** cada clic vuelve a comprobar que el dispositivo existe y no se está rompiendo, el acceso, el permiso y que la receta no cambió. También que el jugador está vivo, en el mismo mundo y a 8 bloques como mucho del bloque: tras un `/tp` lejos, el menú se cierra con un aviso y no fabrica (unitarias, banco A4 y A8, y cliente). |
| Menús abiertos al desactivar el plugin | **Implementada (fase 3):** `onDisable` cierra primero todos los menús de Utilities, así que tras `/bukkit:reload` nadie saca sus iconos (banco B1 y B3). Desactivar solo Utilities con un gestor de plugins está sin probar. RPGRoll-Recipes 1.1.9 no cierra su visor: ver `COMPATIBILITY.md`. |
| Caída entre el guardado del jugador y el de la mesa | Riesgo aceptado: el inventario del jugador lo guarda Paper y la RE de la mesa, el volcado de Utilities. Una caída entre los dos puede dejar un crafteo con los ítems gastados y la RE sin descontar, o al revés. Es el mismo riesgo que ya tenía el menú de un dispositivo. |
| Transmutación infinita | Detector de ciclos sobre el grafo de recetas y valores RV: ningún ciclo puede dar RV neto positivo. Además, impuesto, límite diario y auditoría. |
| Redes cíclicas en transporte | El grafo tolera ciclos. Cada ítem en tránsito lleva un TTL de saltos. Las rutas se cachean sin bucles. |
| Captura de criaturas | Lista negra por defecto: jugadores, jefes, NPCs (Citizens, RPGRoll-NPCs), entidades de misión, MythicMobs no autorizados, mascotas ajenas y entidades con PDC de otros plugins. La captura guarda solo los datos permitidos. La criatura se borra después de confirmar la escritura en la base. |
| Acciones no autorizadas | Cada acción pasa por permiso, protección de zona y acceso del dispositivo (dueño, miembros, equipo, público). |
| Vuelo con anillos | Respeta permiso, mundo, región (WorldGuard), modo de juego y el anticheat. Se apaga al entrar en zona prohibida, con caída lenta de 5 s. |
| Dinero por Vault | Se cobra antes de aplicar. Si falla la aplicación, se devuelve por el diario (patrón `PendingRewardMoney` de la Lib). |
| Desbordamiento numérico | `long` con suma y multiplicación saturadas. Pruebas con valores cercanos a `Long.MAX_VALUE`. |

## 3. Auditoría

`u_audit` registra:
- comandos de admin (`give`, `energy set/add`, `research unlock/reset`, `transmutation setvalue`, `machine remove`, `restore`);
- ítems invalidados;
- reversiones del diario;
- transmutaciones por encima de un umbral;
- jugadores con más dispositivos de lo normal.

Se consulta con `/rpgu audit`. Tiene retención configurable.

## 4. Recuperación de datos

- **Copias:** `/rpgu backup` vuelca la base (SQLite: copia en caliente con `VACUUM INTO`; MySQL: lo hace
  el admin con sus herramientas) y la configuración a `backups/<fecha>/`.
- **Restaurar:** `/rpgu restore <copia>` exige confirmación escrita. Para restaurar, la tarea se para,
  la base se sustituye y el plugin se recarga. Se avisa de que no se puede deshacer.
- **Dispositivos rotos o huérfanos:** `/rpgu machine recover <id>` devuelve el contenido al dueño, con
  una entrega pendiente si está desconectado.
- **Migraciones:** cada expansión versiona su esquema. Antes de migrar se hace una copia automática.
  Una migración que falla deja la versión anterior intacta y la expansión deshabilitada, con un aviso.
- Esta guía se amplía con los procedimientos probados en la fase 1. No se documenta un procedimiento
  que no se haya ejecutado de verdad.
