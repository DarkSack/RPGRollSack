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
| Duplicar con pistones | Se cancela `BlockPistonExtend/Retract` si mueve un portador. Las piezas de un multibloque son dispositivos, así que también (banco 4E). |
| Duplicar con explosiones | Los portadores salen de la lista de bloques de `EntityExplode`/`BlockExplode`. Configurable: inmunes, o rotos con soltado normal por el diario. |
| WorldEdit/FAWE borra o copia portadores | La reconciliación al cargar el chunk compara el índice con el mundo. Un portador sin registro se queda como bloque vanilla inerte, sin función. Un registro sin portador se marca `broken` y su contenido queda en espera de `/rpgu machine recover`. Copiar un portador nunca crea un dispositivo. |
| Romper una máquina con contenido y valor | El contenido no se suelta: se queda en la base y sale un único ítem ligado al UUID del dispositivo (como una caja de shulker). El diario anota `pending` y la fila pasa a forma de ítem en la misma transacción; se marca `applied` al terminar. Una copia del ítem (creativo o restos de una caída) solo se coloca si el UUID está libre; si no, se confisca y se audita. Así no hay duplicado aunque las entidades y los bloques se guarden por separado. La energía se pierde o se conserva firmada, según `security.yml`. |
| Caída del servidor a mitad de una operación | Al arrancar, cada entrada `pending` se termina si el mundo confirma el efecto o se deshace si no. Ninguna se aplica dos veces: el id de operación es idempotente. |
| Ítems falsificados (NBT editado) | Cifras de valor con HMAC (secreto del servidor, patrón `SerialSigner`). Sin firma válida, el ítem no tiene valor y se audita. La batería portátil no va firmada: su carga está en la base (`u_item_energy`), por UUID, y el ítem solo lleva ese UUID. |
| Copiar en creativo un disco, cápsula o batería | Ítem con UUID: el primer uso lo vincula. Las copias se invalidan y se auditan. |
| Desconexión durante una operación | Las operaciones son del servidor y no esperan al cliente. Los menús se cierran al salir y se devuelve el cursor. |
| Dos pedidos de autocrafteo con los mismos materiales | **Implementada (fase 6C):** lo que un pedido aún no ha reunido no cuenta como disponible para el siguiente, y al empezar se vuelve a calcular. Se libera al cancelar o al fallar. |
| Recetas circulares | **Implementada (fase 3) para las mesas:** al cargar `recipes.yml` se omite, con el motivo `cycle`, toda receta cuya salida dependa de sí misma a través de recetas anteriores. Límite: el control no ve la compresión de la mesa vanilla, así que una receta que dé un comprimido por menos de 9 del nivel anterior permite duplicar. Lo avisa la cabecera de `recipes.yml`. El control antes de cada pedido de autocrafteo llega con la fase 6. |
| Fabricar en una mesa con ítems parecidos a un ingrediente | **Implementada (fase 3):** solo valen ítems vanilla sin modificar, nuestros materiales y comprimidos. Se rechazan los renombrados, encantados, con descripción, dañados, con PDC o `custom_data` ajenos, los dispositivos, la batería portátil, el medidor y la mano secundaria (unitarias y banco A5). Un comprimido tampoco vale como bloque en la receta vanilla de la primera mesa. |
| Fabricar sin espacio o con más de lo que alcanza | **Implementada (fase 3):** el crafteo se simula en una copia del inventario y se aplica de una vez en el hilo principal. Sin hueco para la salida no se gasta nada, ni ítems ni RE. Mayús+clic hace exactamente las que alcanzan y cada batería sale con su UUID (unitarias y banco A3, A4 y A7). |
| Recetas de máquina que crean ítems dando vueltas | **Implementada (fase 4A):** al cargar `recipes.yml` y los archivos de las expansiones se omite, con el motivo `gain`, la receta que cerraría una vuelta con ganancia (mesas, máquinas, horno y compresión). No ve la mesa de crafteo vanilla ni otros plugins: lo avisa la cabecera de `machines.yml` (unitarias y banco). |
| Trampas con la operación de una máquina en marcha | **Implementada (fase 4A):** los ingredientes se gastan al terminar, junto con la salida, y lo único más que se guarda es la operación (receta, cuántas a la vez, duración, consumo y progreso), fijada al empezar. Meter mineral al final o quitar las mejoras a mitad no da nada gratis. Si quitan lo que se procesaba, la operación se cancela sin gastar ítems. Sin hueco para la salida no se gasta nada (unitarias y banco). |
| Ítems parecidos en una máquina | **Implementada (fase 4A):** el mismo filtro que en las mesas. Se rechazan los renombrados o con descripción, los dispositivos y la batería portátil. Las mejoras solo entran en sus ranuras y en la salida solo mete la máquina (unitarias y banco). |
| Caída después de pasar ítems entre máquinas | **Implementada (fase 4A):** el origen y el destino de cada paso se guardan en la misma transacción, también al cerrar un menú, al romper una de las dos y al descargar su chunk. Tras una caída, los ítems están en una de las dos, nunca en las dos ni en ninguna (unitarias y diez `docker kill` en el banco). Excepción: si la base rechaza ese lote se reintenta fila por fila, y una caída antes del siguiente volcado bueno (30 s) puede dejar una mitad escrita. |
| Sacar o meter ítems en máquinas ajenas con una máquina propia | **Implementada (fase 4A):** dos máquinas solo se pasan ítems si el dueño de cada una puede usar la otra, como la energía (unitarias y banco). |
| Perder ítems al cambiar el YAML de una máquina | **Implementada (fase 4B-1):** bajar `slots` esconde las ranuras sobrantes sin borrar nada: no se ven ni se procesan, siguen en la base y vuelven si las ranuras vuelven. `/rpgu machine recover` las entrega: con la máquina colocada, de la memoria (sacarlas de la base las duplicaría con el siguiente guardado). Borrar un bloque deja sus máquinas quietas con su contenido. |
| Que un ítem de Utilities pase por su material | **Implementada (fase 4D-1):** el fabricador no pasa por los eventos de la mesa, así que lo comprueba él: un patrón con un ítem nuestro no da nada, ni las recetas de compresión, cuyo resultado registrado es de relleno. La reparadora no gasta materiales con datos de un plugin (unitarias y banco). |
| Duplicar o perder experiencia | **Implementada (fase 4D-1):** se cuenta en puntos enteros; al meter se quita antes de donde estaba. No cabe en cubos (unitarias y banco: 60 clics seguidos sin perder un punto). |
| Perder los datos de un ítem ajeno al encantarlo o repararlo | **Implementada (fase 4D-1):** se copia la pila y solo cambia lo suyo; nombre, descripción y datos de otros plugins siguen. Lo que no es de `minecraft` ni se pone ni se quita, y las maldiciones se quedan. `foreign-items: false` rechaza los ítems con datos de otro plugin (unitarias y banco). |
| Lo que hay en una máquina apagada | **Implementada (fase 4D-1):** `/rpgu machine recover <id>` entrega sus ítems aunque su archivo esté apagado o borrado; antes respondía «tipo desconocido» (unitarias y banco). |
| Tocar lo ajeno con una máquina que rompe, pone, recoge o alimenta | **Implementada (fase 4D-2):** solo con su dueño conectado y si las protecciones le dejan a él, en el bloque o el ítem afectado; el permiso se pregunta antes de empezar y otra vez al terminar. No toca bloques que guardan algo, otras máquinas, ítems con dueño, lo que otro jugador soltó hace menos de diez segundos ni animales de otros plugins (unitarias y banco con GriefPrevention, RPGRoll-Items y RPGRoll-Ranching). |
| Duplicar ítems u orbes del suelo con una caída | **Implementada (fase 4D-2):** el identificador de lo recogido se guarda con el contenido de la máquina, y lo que el mundo traiga repetido se borra al cargar, también si dos pilas se habían fusionado (unitarias y diez `docker kill` en el banco, dos durante el apagado). |
| Espiar con un detector | **Implementada (fase 4D-2):** da un número, nunca nombres ni sitios; no cuenta a espectadores ni a quien su dueño no puede ver (unitarias y banco). |
| Caída con máquinas que tocan el mundo | Riesgo aceptado: el mundo lo guarda Paper y la máquina, Utilities. Tras una caída puede repetirse o faltar un bloque por minero o colocador; puede perderse lo recogido en el último segundo; y si no llegó a guardarse el inventario de quien soltó algo, lo tendrá él y también la máquina. |
| Montar una máquina con piezas de otra persona o de otra máquina | **Implementada (fase 4E):** una pieza solo vale si el dueño de cada una puede usar la otra, y nunca es de dos máquinas a la vez; si se quita la confianza, la máquina se desmonta en cinco segundos. Romper la pieza lo decide el dueño de la pieza (unitarias y banco). |
| Perder o duplicar lo de dentro al romper, borrar o descargar parte de una máquina de varios bloques | **Implementada (fase 4E):** los ítems, el líquido, la energía y la operación viven en el controlador; una carcasa no guarda nada. Le falte una pieza o tenga un chunk sin cargar, se para sin gastar y sigue donde estaba (unitarias y banco: WorldEdit, chunks y diez `docker kill`). |
| Un `blocks/*.yml` malo o malicioso | **Implementada (fase 4B-1):** el archivo es del dueño y solo se leen datos (sin código ni rutas): id, tipo y nivel conocidos, ranuras 1–6, modelos como `namespace:ruta`. Un archivo roto se omite con su motivo; con el servidor en marcha se queda la última versión buena. Las recetas pasan los mismos controles que las demás, `gain` incluido. |
| Duplicar o perder líquido entre dispositivos | **Implementada (fase 4B-2):** el líquido se guarda con los ítems y la energía, y los dos lados de cada paso van en la misma transacción. Un cubo entra o sale entero. El líquido de una receta se gasta al terminar, junto con los ítems (unitarias y cuatro `docker kill` entre dos tanques en el banco). Vale la misma excepción que para los ítems: si la base rechaza el lote se reintenta fila por fila. |
| Sacar agua o lava de una zona protegida con una bomba | **Implementada (fase 4B-2):** la bomba solo trabaja con su dueño conectado y, por cada fuente, pregunta a las protecciones si él podría romper ahí. Las negativas no le mandan avisos y hay un tope de 16 por tick (unitarias y banco con GriefPrevention: saca las de fuera y ninguna de dentro, hasta que le dan permiso). |
| Crear líquido o ítems dando vueltas con fluidos | **Implementada (fase 4B-2):** el control `gain` cuenta los fluidos como un ingrediente más y las salidas con suerte como si salieran siempre. `yield` omite una receta que dé más de 4 polvos por mineral bruto (configurable). |
| Sacar ítems de un menú con un clic en el inventario propio | **Implementada (fase 4B-2):** con un menú de dispositivo abierto solo se permiten los clics simples, izquierdo y derecho, en el inventario del jugador, para poder coger un cubo. Doble clic, teclas numéricas, soltar, arrastrar y todo clic en el menú siguen cancelados y los decide el plugin (unitarias y banco). |
| Usar una mesa o un dispositivo que ya no vale con el menú abierto | **Implementada (fase 3):** cada clic vuelve a comprobar que el dispositivo existe y no se está rompiendo, el acceso, el permiso y que la receta no cambió. También que el jugador está vivo, en el mismo mundo y a 8 bloques como mucho del bloque: tras un `/tp` lejos, el menú se cierra con un aviso y no fabrica (unitarias, banco A4 y A8, y cliente). |
| Menús abiertos al desactivar el plugin | **Implementada (fase 3):** `onDisable` cierra primero todos los menús de Utilities, así que tras `/bukkit:reload` nadie saca sus iconos (banco B1 y B3). Desactivar solo Utilities con un gestor de plugins está sin probar. RPGRoll-Recipes 1.1.9 no cierra su visor: ver `COMPATIBILITY.md`. |
| Caída entre el guardado del jugador y el de la mesa | Riesgo aceptado: el inventario del jugador lo guarda Paper y la RE de la mesa, el volcado de Utilities. Una caída entre los dos puede dejar un crafteo con los ítems gastados y la RE sin descontar, o al revés. Es el mismo riesgo que ya tenía el menú de un dispositivo: al cerrarlo se guarda el dispositivo, pero no el jugador, así que tras una caída lo que metió desde su último guardado aparece también en su inventario y lo que sacó se pierde (medido en la fase 4A). |
| Transmutación infinita | Detector de ciclos sobre el grafo de recetas y valores RV: ningún ciclo puede dar RV neto positivo. Además, impuesto, límite diario y auditoría. |
| Redes cíclicas en transporte | **Implementada (fase 5A):** no hay ítems en tránsito. Un envío entra en su destino en el mismo tick, cada destino se prueba una vez y nunca es el cofre de origen; una red con bucles se recorre igual (unitarias y banco). |
| Duplicar o perder objetos entre un cofre del juego y las máquinas tras una caída | **Implementada (fase 5A):** el cofre lo guarda Paper y la máquina, nuestra base. Cada cofre lleva en sus datos una marca con lo movido y la última tanda confirmada; la base guarda las tandas en la misma transacción que las máquinas, y al cargar el chunk se corrige la diferencia. Hasta entonces nadie lo toca ni lo abre (unitarias y 58 `docker kill` exactos, 30 con una fábrica entera). |
| Vaciar el cofre de otra persona con un extractor | **Implementada (fase 5A):** se pregunta a las protecciones si el dueño de la pieza podría romper las dos mitades del cofre; al colocar, al girar y cada minuto si está conectado. Desconectado vale la última respuesta. Con llave o con botín sin abrir no se toca (unitarias y banco con GriefPrevention). |
| Quitar el permiso con el dueño desconectado | Riesgo aceptado: su extractor sigue hasta que el dueño vuelva a entrar y se pregunte de nuevo. Basta con romper la pieza o el cofre. |
| Objetos metidos a mano justo antes de una caída | Riesgo aceptado: los guarda Paper y pueden volver al jugador aunque la tubería ya los hubiera sacado. Es lo mismo que pasa hoy con cualquier cofre; queda en `u_audit` como `chest.missing`. |
| Líquido o experiencia duplicados o perdidos por un conducto | **Implementada (fase 5B):** no hay nada en tránsito; origen y destino cambian en el mismo tick y van en la misma transacción. El origen nunca es destino, ni dando la vuelta por una válvula (unitarias y banco con `docker kill`). |
| Conducto de otra persona pegado al tuyo | **Implementada (fase 5B):** dos piezas solo se unen, y un depósito solo da a otro, si el dueño de cada uno puede usar el del otro; la misma regla que los cables. |
| Tirar el contenido de un depósito sin querer | **Implementada (fase 5B):** hacen falta dos Mayús + clic derecho en el mismo depósito antes de cinco segundos, con acceso a la pieza; queda en `u_audit` como `device.tank.emptied`. La experiencia no se tira. |
| Sacar cosas de un mundo que debe estar aparte, por un enlace | **Implementada (fase 5C):** solo entre los mundos de `links.dimensional-worlds` (por defecto, el principal, su Nether y su End). Se comprueba al enlazar y en cada envío: quitar uno de la lista corta sus enlaces (banco `mundos`). |
| Ver por un enlace dónde tiene otro sus bases | **Implementada (fase 5C):** solo el dueño y los administradores abren la lista de receptores. Alguien de confianza ve cuántos hay y si funcionan; el medidor enseña solo la pieza que se mira (banco `amigo`). |
| Objetos, líquido o energía duplicados o perdidos entre dos mundos | **Implementada (fase 5C):** los dos lados van en la misma transacción, también la energía de un ciclo entero (unitarias y banco con `docker kill`). |
| Dos enlaces cruzados pasándose lo mismo sin parar | **Implementada (fase 5C):** nada vuelve a donde salió en el mismo envío, y la energía que podría volver no pasa. El menú lo dice. |
| Ver o sacar por el indexador lo de otra persona | **Implementada (fase 5D):** cada cofre se mira con el permiso del jugador al leer y otra vez al sacar. Los lejanos, que no se pueden comprobar sin cargar, y las coordenadas, solo para su dueño (banco `amigo` y `gp`) |
| Duplicar sacando por el indexador, con dos jugadores a la vez o con una caída | **Implementada (fase 5D):** el cofre y el jugador cambian en el mismo tick y se guardan juntos; tras una caída, el cofre se corrige con sus apuntes (banco `dos` y `cortes5d`) |
| Mantener chunks cargados pidiendo de lejos | **Implementada (fase 5D):** una petición por jugador y cuatro en todo el servidor, 10 s como mucho, y se sueltan cuando lo sacado está guardado (banco `lejos`) |
| Duplicar o perder en un cajón, un cofre mejorado o un tanque de experiencia, entre dos jugadores o con una caída | **Implementada (fase 6A):** cada clic mira lo que hay de verdad, y el jugador y la pieza se guardan en el mismo segundo. Lo que alguien lleve en el cursor cuando el servidor muere se pierde, como en un cofre del juego |
| Usar un controlador para llegar a cajones ajenos | **Implementada (fase 6A):** solo une piezas cuyos dueños se dan acceso, y al guardar o sacar se mira el permiso en cada cajón |
| Borrar sin querer con una papelera o un cajón que tira lo que sobra | **Implementada (fase 6A):** por la red solo borra lo marcado y cuando no cabe en ningún otro sitio. Lo borrado se apunta en la auditoría |
| Duplicar lo de un disco copiándolo | **Implementada (fase 6B):** el ítem solo lleva un número y una llave que cambia al salir de cada unidad. De dos copias vale una; la otra se rechaza y se apunta (banco `copias` y `restaura`) |
| Perder un disco lleno, o duplicarlo al rescatarlo | **Implementada (fase 6B):** en el suelo aguanta todo menos el vacío; `/rpgu admin disk restore` cambia la llave y mata el anterior, y se niega si está puesto. Lo que no se vio destruirse no se borra |
| Abrir algo ajeno por la lista de una terminal | **Implementada (fase 6B):** la lista solo vale para las piezas del dueño de la terminal; lo demás se pregunta con esa persona. Se mira en cada clic (banco `personas` y `gp`) |
| Duplicar o perder por la terminal con una caída | Riesgo aceptado, el mismo de la 5D: la persona y la base se guardan una vez por segundo, juntas. Si Paper guarda a la persona por su cuenta y el servidor muere en ese segundo, lo último que movió puede faltar o sobrar. En 12 cortes, 8 exactos y 4 con diferencia solo de los últimos 0,4 s |
| Un número de disco a la vista de todos | **Implementada (fase 6B):** lo que se dibuja en el frente de la unidad no lleva número ni llave |
| Duplicar o perder lo de un pedido con una caída | **Implementada (fase 6C):** todo está en el procesador o en una máquina, y los dos se guardan en la misma transacción |
| Usar un pedido para sacar de donde no se puede | **Implementada (fase 6C):** pedir es un permiso aparte de la terminal, y a cada cofre se le pregunta con quien pide. Con esa persona desconectada solo se usan piezas de gente de confianza y lo que ya se le dejó al empezar |
| Parar el servidor con un pedido enorme | **Implementada (fase 6C):** el plan se calcula fuera del hilo principal, con tope de pasos y de tiempo, y el pedido tiene una cantidad máxima (`orders.max-amount`) |
| Bloquear las máquinas de otra persona | **Implementada (fase 6C):** solo trabajan las de gente de confianza que den turno, y su dueño puede soltarlas siempre. Una reserva sin pedido se quita sola |
| Un archivo de nombres falso | **Implementada (fase 5D):** se baja por HTTPS de Mojang y se comprueba el sha1 de su propio índice; si falla, se busca en inglés |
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
