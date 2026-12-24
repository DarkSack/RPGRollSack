# QA en servidor de RPGRoll-Structures, fases 1-2 (2026-11-23)

## Banco

`structures-qa` es un contenedor Docker con Paper 26.1.2, en modo offline. Lleva estos plugins:
- RPGRoll-Lib 1.1.12 (de desarrollo, con el cambio de `/dar`)
- RPGRoll-Structures 1.0.0 (de desarrollo, `-Prpgroll.dev=true`)
- GriefPrevention 16.18.7
- VaultUnlocked 2.20.3, sin economía

Archivos y datos:
- La carpeta está en `E:\Dev\scratchpad\structures-20261123`.
- La base de datos y el mundo están en los volúmenes de Docker `structures-qa-db` y `structures-qa-world`.
- SQLite en modo WAL no se lee bien a través del montaje de Windows. Para leer la base, copia `data.db`, `data.db-wal` y `data.db-shm` con `docker cp`.

Las pruebas las hacen dos bots de mineflayer (QaDueno y QaOtro) con RCON. Script: `qa.js` con los pasos `base`, `reinicio`, `gp` y `receta`.

## Resultado

| Prueba | Resultado |
|---|---|
| `/structuresadmin give QaDueno constructor 1` | OK: 1 mesa |
| Colocar: se registra en la base y gasta el ítem | OK |
| Clic derecho abre «Centro de construcción» con las 9 casillas | OK |
| Mejora a Ingeniero con los materiales justos (confirmar) | OK: cobra 16/8/4 y el bloque pasa a mesa de herrería |
| Mejora a Arquitecto con doble clic en Confirmar y el doble de materiales | OK: cobra una sola vez y el bloque pasa a faro |
| Añadir de confianza por el menú y el chat | OK: queda en la base |
| El de confianza abre el menú, pero no Mejoras | OK: «Solo el dueño de la mesa puede abrir esto.» |
| Quitar de confianza | OK; sin confianza no abre: «No tienes acceso a esta mesa.» |
| Otro jugador intenta romperla | OK: no se rompe y no le cae un faro |
| Dos TNT junto a la mesa | OK: la mesa sigue |
| El dueño la rompe | OK: se borra la fila, el bloque queda en aire y suelta 1 mesa |
| Recolocarla | OK: mismo id, nivel ARQUITECTO y misma serie |
| Ítem falsificado (crafting_table con claves de mesa inventadas) | OK: no se coloca ni se registra |
| Reiniciar el servidor | OK: la mesa sigue sin marcarse huérfana y el menú abre |
| Colocar en un claim ajeno de GriefPrevention | OK: no se registra, no queda bloque y el ítem vuelve |
| Receta: la rejilla muestra la mesa | OK |
| Receta: Q sobre el resultado | OK: no gasta ingredientes ni suelta muestras |
| Receta: clic normal | OK: da la mesa y gasta una serie; la fabricada se coloca y se registra |
| Log del servidor durante todo el QA | Sin errores ni excepciones del plugin |

## Sin probar en servidor

- Mundos que cargan tarde (WorldForge o Multiverse) y el indexado en `WorldLoadEvent` (C1).
- Wither, pistones, Crafter automático, Mayús+clic, teclas numéricas y Ctrl+Q sobre el resultado.
- Modelo 3D con ItemDisplay: no hay resource pack en el banco y el modelo por defecto es `""`.
- Cambiar `fallback-block` y recargar chunks (I3).
- Vault con una economía real (el coste en dinero por defecto es 0).
- MySQL o MariaDB.
- `/dar mesa:<nivel> N` con N > 1.
- Cliente real de Sack: los menús solo los ha visto un bot. Falta el aspecto visual.

## Cliente real de Sack (Minecraft 26.3 vía ViaVersion, DarkSack), 2026-11-23

| Prueba | Resultado |
|---|---|
| Colocar la mesa y abrir «Centro de construcción» | OK, con 9 botones e iconos correctos |
| Mejoras: requisitos con ✔ en verde y ✘ en rojo, «(te faltan N)», «Mejorar → Pasa a: Ingeniero» | OK |
| Confirmar: botones «Confirmar» y «Cancelar» con su texto (arreglo I4) | OK |
| Mejora a Ingeniero | OK: «Mesa mejorada.», se cobran los materiales y el bloque pasa a mesa de herrería |
| Ayuda: 3 páginas | OK |
| Romper con hacha | OK: se borra la fila y vuelve «Mesa de construcción: Ingeniero», Serie #53 |
| Receta: el resultado muestra la mesa | OK |
| Receta: tecla numérica y Ctrl+Q sobre el resultado | OK: se cancelan; no gastan ingredientes ni sueltan nada |
| Receta: Mayús+clic | OK: 1 mesa (Serie #37) y una sola tanda de ingredientes |

Detalles visuales encontrados:
- Los nombres y el lore de los botones de los menús salen en cursiva. Falta `ITALIC false`. El ítem de la mesa sí sale bien.
- El relleno de cristal gris muestra un tooltip vacío; con F3+H muestra el id. Le falta ocultar el tooltip.
- La muestra de la receta dice «Serie: #0».
- Mejoras y Acceso no tienen una línea de lore que explique qué hacen.

## Pulido y fondos dibujados con el cliente real de Sack (2026-11-24)

Banco con JAR de desarrollo nuevo (129 pruebas en verde) y `menus.pack: "sackito:menus"`. El pack de producción se mezcló con los 15 fondos nuevos y lo sirve `server.properties` desde `http://127.0.0.1:25637/banco.zip`.

| Prueba | Resultado |
|---|---|
| Fondo de Centro, Mejoras, Confirmar, Acceso y Ayuda (taller, Constructor) | OK |
| Fondo de Centro (ingenio, Ingeniero) y Centro y Mejoras (arcano, Arquitecto) | OK |
| Botones invisibles sobre los iconos dibujados, con su tooltip | OK |
| Nombres y lore sin cursiva; descripción en los botones (Ayuda: «Cómo funciona la mesa») | OK |
| Relleno sin tooltip | OK |
| Mejoras: falta de materiales con ✘ y «(te faltan 3)» | OK |
| Mejoras en el nivel máximo | OK |
| Añadir de confianza por el chat desde Acceso | OK |

Capturas en `E:\Dev\scratchpad\structures-20261123\capturas\` (originales) y `E:\Dev\RPGRollDocs\public\capturas\structures\` (recortadas).

Sin probar todavía: capturas con el ratón encima de un botón (tooltips avanzados de F3+H activados en el cliente), mundos de WorldForge (probado el 2026-12-01, al final). MySQL: el 2026-11-26 se probó con MariaDB (abajo).

## Fases 3-5: qué probar en el banco

Requiere el JAR de Structures 1.1.0 con la Lib 1.1.14 (con otra Lib el plugin se desactiva con un SEVERE). Copiar `structures/caseta.yml` de las pruebas y un `caseta.nbt` a las carpetas del plugin. Cada fila se anota con OK o el fallo.

### Flujo de obra

| Prueba | Qué debe pasar |
|---|---|
| Depositar con el inventario lleno | No se pierde nada: lo que no cabe se devuelve o queda pendiente (botón «Recoger pendientes» del menú de materiales; solo aparece si hay pendientes) |
| Desconexión justo al depositar | Al volver, los materiales están en la obra o en pendientes; nunca duplicados ni perdidos |
| Reinicio a mitad de obra | La obra sigue en BUILDING desde el cursor guardado; sin bloques repetidos ni cobro doble |
| Apagar el servidor a mitad de obra | Cursor y consumos guardados (`flushAll` antes de cerrar la BD); sin «PENDIENTE PERDIDO» en el log |
| Cancelar | Devuelve según la política (P%) al dueño de la obra; segundo intento no devuelve más |
| Chunk descargado | La obra espera y sigue al cargarse; no carga chunks por su cuenta |
| Dos obras a la vez (mesas distintas) | Avanzan las dos dentro del presupuesto por tick; una mesa no puede tener dos obras |
| Solapes | Una obra que pisa a otra activa o terminada se rechaza |
| `.schem` sin WorldEdit | La estructura sale en `validate` con el motivo; el resto del catálogo carga |
| Apagar el servidor con un depósito o una devolución en vuelo | `runTask` en `onDisable` no corre: comprobar que no se pierde nada y que queda en el libro de movimientos o en pendientes (y no en ambos) |
| Autoguardado del jugador entre retirar del inventario y confirmar en la BD | Provocar un cierre brusco en esa ventana (latencia de BD): el material no puede desaparecer ni duplicarse |
| MySQL/MariaDB real | Migración v1→v2 con datos, `INSERT IGNORE`, `AUTO_INCREMENT`, columna `cursor` y `applyMovements` con savepoints; repetir el flujo de obra completo |
| Varias construcciones instantáneas seguidas | Transacciones por segundo razonables en la BD (SQLite y MySQL); sin retraso visible en el tick |

### Comprobaciones que solo se ven con servidor

| Prueba | Qué comprobar |
|---|---|
| Leer `.nbt` y `.schem` reales | Tamaño, bloques, estados y tiles coinciden con el original (probar uno hecho en vanilla y otro de WorldEdit/FAWE) |
| `BlockData#rotate` | Escaleras, puertas, cabezas y bloques con facing salen bien a 90, 180 y 270 grados |
| Tiles al construir girado | Cofre y cartel conservan contenido y orientación al rotar la obra |
| `isSimilar` | Un ítem renombrado o con lore NO cuenta como el vanilla del material |
| PDC `rpgroll:item_id` | Un ítem de otro módulo se reconoce; comprobar el tipo real del PDC (cadena) |
| Coste de vista previa o validación grande (MSPT) | Con una estructura cercana al tamaño máximo de Arquitecto, medir MSPT al abrir la vista previa y al hacer `validate`; el escaneo corre en un tick |
| `sendMultiBlockChange` | Los bloques falsos se ven; al cerrar la vista previa se restauran los reales, también tras salir del chunk y volver |
| Reabrir la vista previa | Mayús + clic derecho con la mesa la reabre sin perder rotación ni posición |
| Reabrir tras recargar chunks | Los bloques falsos se reenvían (límite conocido: no siempre) |

## Fases 6-7: qué probar en el banco

- Floodgate (reflexión, FloodgateApi.getInstance().isFloodgatePlayer): con un jugador Bedrock, la vista previa solo dibuja contorno y avisa una vez (`preview.bedrock`); con Floodgate sin cargar, `/structuresadmin integrations` lo marca ✘.
- `/structuresadmin integrations` y `reload` (relee integrations.yml).
- Protección de la zona entera (`protect/AreaGuards`, WorldGuard y GriefPrevention por reflexión). Se mira la caja girada completa, una vez, por el UUID del dueño de la obra, al confirmar la vista previa y al arrancar (`ConstructionEngine.start`); la vista barata al mover no pregunta. Probar con un jugador sin `rpgrollstructures.bypass` (y otro con él: se salta todo):
  - Claim ajeno de GriefPrevention que cruza la caja (aunque sea una esquina): confirmar da `protect.griefprevention`; arrancar una obra READY ya creada da `build.protected` y sigue READY.
  - Claim propio (o con `/trust` de construir): se confirma y se construye. Caja entera dentro de una subdivisión con permiso pero sin permiso en el claim de fuera: se niega (atajo conocido).
  - Región de WorldGuard sin ser miembro: `protect.worldguard`. Como miembro o dueño: se construye. Región con `build allow` o `passthrough allow`, o con `block-place allow` y `block-break allow` (como WG al poner bloques): se construye. Región con `block-place deny` o `block-break deny` aunque el dueño sea miembro: se niega. `__global__` con `build deny`: se niega en todo el mundo.
  - Prioridades de WorldGuard: parcela (cuboide, prioridad 10, el dueño es miembro) dentro de una ciudad (prioridad 0, no es miembro). Caja entera dentro de la parcela: se construye. Caja que asoma de la parcela a la ciudad: se niega. Caja sobre naturaleza y una región propia: se construye. Parcela poligonal: se niega siempre que la ciudad no deje (atajo conocido: un polígono nunca «contiene» la caja).
  - Dueño desconectado: el dueño de la mesa arranca la obra de otro jugador que no está; se comprueba por el dueño (WG lo envuelve con `wrapOfflinePlayer`, GP por UUID) y da el mismo resultado que con él conectado. Los grupos de permisos de WG no cuentan para el dueño desconectado.
  - Romper la reflexión (versión incompatible): la primera comprobación niega con `protect.error`, la consola avisa UNA vez y `/structuresadmin integrations` marca esa integración ✘. Desde ahí se sigue negando con `protect.error` (sin volver a llamar a ese plugin) mientras esté activada en integrations.yml y el plugin esté cargado; `reload` la vuelve a probar. Apagarla en integrations.yml (o quitar el plugin) deja construir sin esa protección.
- Recuperación (Task 3), con una obra progresiva en marcha:
  - Mesa sin cargar: alejarse hasta que el chunk de la mesa se descargue (con la obra en chunks que sigan cargados, p. ej. con `/forceload`): la obra se queda en BUILDING sin avanzar y las demás siguen; al volver, sigue sola.
  - Protección a mitad de obra: crear un claim o región ajena sobre la caja mientras construye. En 60 s como mucho (`protection-recheck-seconds`) pasa a PAUSED, el dueño conectado recibe `project.paused.protected` y el menú Obra muestra ese motivo. Reanudar con la protección aún puesta da `build.protected` y sigue PAUSED; quitarla y reanudar sigue construyendo.
  - Reinicio: con la zona protegida y la obra en BUILDING, reiniciar: al instalar el plan se pausa con motivo. Una obra PAUSED con motivo sigue PAUSED tras reiniciar. Una obra arrancada con bypass en zona protegida se pausa tras reiniciar (el bypass solo vive en memoria) y otro con bypass la reanuda.
  - `/structuresadmin debug <id>` y `debug <jugador>` (conectado y desconectado ya visto por el servidor): estado, cursor/total, colocados, saltados, motivo, mesa, mundo y origen. Sin `rpgrollstructures.admin`: `admin.no_permission`.
- Romper la mesa con obra activa (Task 4), en config.yml `break-policy` y `/structuresadmin reload`:
  - `pause` con la obra construyendo: el bloque y el display se van, sale el ítem (mismo nivel), `workbench.break.paused`; la obra pasa a PAUSED con `project.paused.bench` (el dueño de la obra, si es otro y está conectado, recibe ese aviso). Con la obra esperando materiales o lista no cambia de estado. Colocar el ítem en otro sitio: la mesa vuelve con sus obras, la obra sigue en su sitio original y se reanuda (`build.resumed`). Con la zona protegida para el dueño: sigue PAUSED con `project.paused.protected`, también si quien coloca tiene bypass. Reiniciar con la mesa recogida y colocarla después: igual.
  - Mesa recogida (o quitada con WorldEdit y ya huérfana): poner otra mesa en ese mismo bloque funciona, también tras reiniciar.
  - `cancel`: romper la mesa cancela la obra (lo devuelto llega al dueño de la obra según `cancel-refund`, a pendientes si no está) y luego suelta la mesa con `build.cancelled`. Con la base de datos parada (o la obra ocupada con un depósito), `build.cancel-error` y la mesa se queda.
- Dinero de las estructuras (Task 5), con una estructura de `money: 10` y EssentialsX + Vault:
  - Sin Vault (o `vault` apagado en integrations.yml): la ficha muestra «Elegir» con `structure.needs-vault`; «Vista previa» abre la vista y su botón Confirmar es una barrera con el mismo motivo; confirmar no cobra ni crea nada.
  - Con Vault y saldo de 9,99: `structure.no-money` con 10.00 y nada creado. Con 10,00 o más: se cobra entero al confirmar (`structure.charged`), el menú Materiales muestra «Dinero pagado» y en `ledger` hay un MONEY_CHARGE de 1000.
  - Cancelar con `cancel-refund: 100` una obra con 25 de 100 bloques puestos: vuelven 7,50 al DUEÑO de la obra (también si cancela el dueño de la mesa), MONEY_REFUND de 750 en `ledger` y fila en `pending_money` con `paid_at` puesto.
  - Cancelar con el dueño desconectado: se le ingresa igual (OfflinePlayer). Cancelar sin Vault (quitarlo tras crear la obra): la fila queda sin `paid_at`; al volver a poner Vault y reiniciar (o al entrar el jugador) se paga una vez y avisa `structure.money-paid`. Entrar y salir varias veces no paga dos veces.
  - Base de datos parada al confirmar: `catalog.create-error` y el dinero vuelve al momento (sin «DINERO PERDIDO» en la consola).
  - Economía que lanza en `withdrawPlayer` (plugin de economía roto): el jugador puede haber pagado o no; solo queda una línea SEVERE («Cobro de ... con error; revisar su saldo») y no se crea la obra. Revisar su saldo a mano.
  - Commit ambiguo (el alta llega a la base y el driver lanza): no se devuelve el dinero; la obra se recupera en memoria con un SEVERE. Si ni siquiera se puede mirar el libro: «COBRO SIN VERIFICAR» en la consola, sin devolución ni obra en memoria; un admin mira `projects` y devuelve a mano si no está.
- Módulos (Task 6), con una estructura con `module: {type: farm, note: {es: "...", en: "..."}}`:
  - La ficha muestra la nota en el idioma del servidor (sin ella, en español). `type: teleporter` sale en `/structuresadmin validate` como `module.type` y esa estructura no está en el catálogo.
  - Terminar una obra de la granja: el dueño recibe `build.completed` igual que sin módulo; tras reiniciar, la construcción sigue en «Mis construcciones».
  - `/structuresadmin delete <id-de-construcción>` (id en la tabla `builds`): `admin.delete.done`, los bloques se quedan y la caja ya no choca con una vista previa nueva. Repetirlo: `admin.delete.none`. Texto que no es un UUID: `admin.delete.usage`. Sin `rpgrollstructures.admin`: `admin.no_permission`.
- Granja de mobs `mob_farm` (Task 7), con una estructura con `module: {type: mob_farm, spawner: [x,y,z], mob: zombie, max-entities: 12}` y un spawner en esa posición del esquemático:
  - Construir con cada giro: el spawner de ESA posición (girada) toma el tipo; si ahí no hay spawner, la consola avisa «no hay un spawner en ...». Una posición fuera de la caja en cualquier giro: `build.module-denied` al confirmar.
  - Vanilla: con `max-entities` zombis a 16 bloques el spawner se para (rango 0) y al matarlos se reactiva (16), en 5 s como mucho (tickEvery 100).
  - `mob: mythic:<Nombre>` sin MythicMobs: `/structuresadmin validate` da problema `module.mob`. Con MythicMobs 5.12.1: el spawner queda parado y, con un jugador a 16 bloques, sale un mob Mythic cada 5 s hasta `max-entities` (contados por etiqueta PDC `rpgrollstructures:mob_farm_mythic`; los Mythic del mismo nombre ajenos a la granja no cuentan). Nombre Mythic que no existe: no sale nada y no hay error. Reflexión rota (otra versión): el log avisa una vez y `/structuresadmin integrations` marca MythicMobs ✘.
  - `mob: spawner:<id>` se rechaza (la Lib no tiene fuente `spawner` en Things).
  - Mythic: el bloque sobre el spawner (el mob sale a +1) debe estar libre (aire); si es sólido el mob no sale bien. Dejar ese hueco en el esquemático.
- Parcela `parcel` (Task 8), con una estructura con `module: {type: parcel, claim: griefprevention}` (y otra con `claim: worldguard`, otra con `claim: none`):
  - `claim: towny` sale en `/structuresadmin validate` como `module.claim`. `claim: none`: se construye y no crea nada.
  - GriefPrevention 16.18.x: con menos bloques de terreno libres que el área XZ de la caja, confirmar da `parcel.not-enough-blocks`; con un claim (propio o ajeno) que cruza la caja, `parcel.overlaps-claim`. Con bloques de sobra: al terminar hay un claim del dueño sobre la caja (`/claimslist`), desde 5 bloques bajo el suelo de la caja (`ExtendIntoGroundDistance`) hasta arriba, y sus bloques libres bajan en el área. En `build_modules` queda `griefprevention:<id del claim>`.
  - WorldGuard 7.0.18: otra región (que no sea `__global__`) que cruza la caja: `parcel.overlaps-region`. Al terminar: región cuboide `rpgroll_parcel_<8 primeros del id de la construcción>` sobre la caja, con el dueño como owner (`/rg info`), y `worldguard:<nombre>` en `build_modules`. Con las regiones apagadas en el mundo: `parcel.no-regions`.
  - Dueño desconectado al terminar la obra: el claim o la región salen igual a su nombre (UUID).
  - Integración pedida pero apagada en integrations.yml (o sin el plugin): confirmar y arrancar dan `parcel.inactive`.
  - Fallo al crear (p. ej. gastar los bloques entre confirmar y terminar, o crear a mano un claim encima mientras construye): la construcción queda en «Mis construcciones», el dueño conectado recibe el motivo (`parcel.not-enough-blocks`, `parcel.overlaps-claim`...) o `parcel.failed`, y la consola lo avisa. Reflexión rota (otra versión): `parcel.error`/`parcel.failed`, aviso una vez y `/structuresadmin integrations` marca ese plugin ✘.
  - `/structuresadmin delete <id-de-construcción>`: el claim (o la región) guardado desaparece y su fila de `build_modules` también; si la integración ya no está activa, la consola dice que hay que quitarlo a mano y la fila se queda. Una región hija que alguien puso dentro de la parcela de WorldGuard se queda (sin padre).
  - Reglas de GP a mano (las mismas que la pala): mundo con claims apagados en GP → `parcel.claims-disabled`; dueño con `MaximumNumberOfClaimsPerPlayer` claims → `parcel.too-many-claims` (con `griefprevention.overrideclaimcountlimit` y conectado no cuenta; desconectado sí); caja más estrecha que `MinimumWidth` → `parcel.too-narrow`; área menor que `MinimumArea` → `parcel.too-small`. El permiso `griefprevention.createclaims` no se mira.
  - El plugin rechaza un terreno concreto (p. ej. otro plugin cancela `ClaimCreatedEvent` lanzando, o el mundo no está cargado): falla solo esa parcela con aviso en la consola, y la integración sigue activa en `/structuresadmin integrations`.
- Reparar (Task 9), desde «Mis construcciones» abierto en una mesa libre propia:
  - Romper 5 bloques de una casa terminada y pulsarla: confirmación con «faltan 5 de N»; aceptar crea la obra de reparación (`repair.created`) y abre Materiales con el precio proporcional (redondeo hacia arriba). Depositar y construir: solo vuelven esos 5 bloques; un bloque que otro jugador puso en un hueco se queda (cuenta como saltado). Al terminar, «Mis construcciones» sigue con UNA sola entrada con la fecha nueva, y en `builds` no hay fila nueva.
  - Con `money: 10` y 5 de 100 bloques faltando: la confirmación dice 0.50 y se cobra eso (`structure.charged`). Sin Vault: `structure.needs-vault`.
  - Casa intacta: `repair.nothing`. Toda la casa quitada (WorldEdit): `repair.vanished` y desaparece de la lista (en una parcela, su claim o región se borra como con `/structuresadmin delete`).
  - Estando lejos (parte de la caja en chunks sin cargar): `repair.not-loaded`. Con la mesa ocupada: `catalog.bench-busy`. Con la mesa de otro (con acceso) o de nivel bajo: `repair.needs-bench` / `catalog.locked-tier`. Cambiar el esquemático (otro hash) y recargar: `repair.changed`; una construcción de antes (sin hash en `builds`) se puede reparar.
  - Dos mesas reparando la misma construcción a la vez: la segunda da `repair.overlaps`.
  - Parcela con su terreno puesto: la reparación arranca (su `precheck` no se mira) y al terminar no se crea otro terreno.
  - Límite de lo pagado: romper 1 bloque, aceptar la reparación, romper luego 3 más y construir: vuelve SOLO 1 bloque (los otros 3 huecos cuentan como saltados). Reiniciar a mitad de una reparación: tras el reinicio no escribe más de lo pagado (puede colarse lo escrito en el último segundo antes de una caída sin guardar).
  - Una construcción grande (decenas de miles de bloques): el clic no da tirón (se lee en varios ticks, 4096 por tick); clics seguidos mientras se lee dan `repair.scanning`. Alejarse mientras se lee (un chunk se descarga): `repair.not-loaded`.
  - Bloques de la lista `replace` de la estructura (p. ej. tierra) en un hueco cuentan como faltantes y se pagan.
  - Límite conocido: una construcción desaparecida cuya estructura cambió (`repair.changed`) o que pide dinero sin Vault (`structure.needs-vault`) no se puede limpiar desde el menú: el motivo sale antes de mirar el mundo. Se quita con `/structuresadmin delete <id>`.
- Mejorar (Task 10), con `casa2.yml` que lleve `upgrade_from: casa` (y una tercera con `upgrade_from: nada` para ver el problema `upgrade_from` en `/structuresadmin validate`):
  - En «Mis construcciones», una casa terminada muestra «Clic derecho: mejorar a otra estructura». Clic derecho: lista con `casa2`; «Volver» regresa a la lista. Una construcción sin mejoras: `build-upgrade.none`.
  - Elegir `casa2`: confirmación con el precio ENTERO de `casa2` (materiales y `money:`); aceptar crea la obra (`build-upgrade.created`) en el mismo origen y giro y abre Materiales.
  - Antes de depositar, cambiar a mano un bloque de la casa (p. ej. un tablón por adoquín) y poner tierra en un hueco de la caja nueva: al construir, los bloques originales que siguen igual se cambian por los de `casa2`; el adoquín puesto a mano y la tierra se quedan (cuentan como saltados).
  - Al terminar: en «Mis construcciones» queda UNA entrada, `casa2`, con la caja nueva; en `builds` la fila vieja ya no está.
  - `casa2` más grande que la casa: si la caja nueva pisa otra construcción terminada, aceptar da `build-upgrade.overlaps` (sin cobrar; con dinero, se devuelve). Con otra obra activa en la caja nueva, igual.
  - Mejorar mientras la misma casa se repara (o mejora) desde otra mesa: `build-upgrade.overlaps`.
  - Granja → granja (`module.type: farm` en las dos): al terminar, el log no avisa de fallos; la granja nueva funciona. Parcela vieja con terreno → estructura sin parcela: al terminar se borra el terreno viejo.
  - Límite conocido (ruling): parcela con terreno → parcela no se puede mejorar: el `precheck` de la nueva choca con el terreno viejo (`parcel.overlaps-claim` / `parcel.overlaps-region`).
  - Cancelar a mitad una mejora: lo ya cambiado se queda puesto y la construcción sigue siendo la vieja. Repararla luego solo repone huecos: los bloques ya cambiados cuentan como ajenos y no se pisan.
  - Tras la revisión final: mejora junto al terreno de otro jugador (la caja nueva lo pisa): al aceptar sale el motivo de protección ANTES de cobrar; con bypass, deja. Mejora más alta que el techo del mundo: `preview.out-of-world`.
  - Casa girada 90/180/270 y `casa2` más grande: la parte «casa» de `casa2` cae exactamente sobre la vieja y la ampliación crece hacia el lado que le toca según el giro.
  - Un cofre con ítems (o un cartel con texto) de la casa vieja en una posición que la mejora cambia: el cofre se queda con sus ítems (cuenta como saltado).
  - Abrir «Mis construcciones», borrar la construcción (`/structuresadmin delete` o `repair.vanished`) y, con el menú viejo abierto, mejorarla: `build-upgrade.gone`, sin cobrar.

## Banco de los planes 2 y 3 (Lib 1.1.14 + Structures 1.1.0 de desarrollo, 2026-11-25/26)

Banco Docker `structures-qa`, bots QaDueno (dueño) y QaOtro, script `E:\Dev\scratchpad\structures-20261123\qa6.js` (pasos `construir`, `reparar`, `mejorar`, `girada`; `BX=<x>` cambia la mesa de `girada`). Las `.nbt` de prueba (`caseta` 5x4x5 con cofre y `caseta2` 7x4x5 con abeto, barril y cristal) salen de `hacer_nbt.py`.

| Prueba | Resultado |
|---|---|
| Arranque: «Base de datos migrada a la versión 6», sin errores | OK |
| `validate`: 2 válidas; `mala.yml` (`upgrade_from: nada`) sale con [upgrade_from] | OK |
| Construir `caseta` desde la mesa (catálogo, vista previa, confirmar, depositar, construir) | OK 4/4 |
| Reparar tras romper 3 bloques: confirmación con lo que falta, precio proporcional (2 tablones + 1 adoquín), los 3 bloques vuelven, sigue UNA construcción | OK (el script marcó 1 fallo suyo: la confirmación sí se abrió) |
| Mejorar a `caseta2` con clic derecho: paredes a abeto, el bloque cambiado a mano (stone_bricks) y el cofre con 5 diamantes se quedan, cristal en +x, `builds` cambia a `caseta2` con la caja nueva | OK 9/9 |
| Mejora de una caseta girada 180°: origen x-2, cristal en -x, nada en +x, `builds` con caja ox-2..ox+4 | OK |
| Terreno de GP de QaOtro donde iría la ampliación, con el dueño SIN op: «La zona cruza un claim de GriefPrevention…» antes de cobrar, sin obra nueva | OK |
| Lo mismo con el dueño op: deja mejorar (op lleva `rpgrollstructures.bypass`, default op) | OK, por diseño |

- Trampa del banco: los bots op se saltan la protección de zona. Para probar WorldGuard o GriefPrevention, `deop` al dueño.
| MySQL (MariaDB 10.4 en el anfitrión, `host.docker.internal:3307`): base nueva migrada a la versión 6 | OK |
| MySQL: construir `caseta` con bots (`MYSQL=1 node qa6.js construir`) | OK 5/5 |
| MySQL: reparar 3 bloques (`MYSQL=1 node qa6.js reparar`) | OK (el mismo fallo del script) |

- Trampa al cambiar de base: las mesas que el chunk guarda y la base nueva no tiene se quitan del chunk («se quita del chunk»). Al volver a la base vieja, las que perdieron su bloque salen como huérfanas; las demás no dieron aviso (no comprobado a mano). No hay migración entre bases: cambiar de SQLite a MySQL con mesas puestas las deja sin datos en la base nueva.
- Sin probar en el banco: `build-upgrade.gone` (cubierto por prueba unitaria), granjas y parcelas en una mejora, mundos de WorldForge (el jar de venta exige licencia; hace falta un jar de desarrollo).

## Plan 4a: contenido de fábrica (Structures 1.2.0 de desarrollo, 2026-11-26)

Banco `structures-qa` con `RPGRoll-Structures-1.2.0.jar` de desarrollo, SQLite y `menus.pack: auto`. Script `qa6.js`, pasos `fabrica [ids]`, `zombiwatch` y `zombikill`.

| Prueba | Resultado |
|---|---|
| Primer arranque: copia las 5 estructuras de fábrica y `.fabrica.txt`; catálogo con 7; las `.nbt` reales validan | OK |
| `casa_madera` construida por bot | OK |
| `granja_cultivos`: la tierra arada sigue húmeda (agua escrita con físicas) | OK, también tras el cambio de `BlockWriter` |
| `torre_piedra` (ingeniero) | OK |
| `parcela`: claim de GP 16x16 en (682, 292), `griefprevention:3` | OK |
| `granja_zombis`: el spawner saca zombis, caen por el pozo central y mueren con 2 o más golpes; el cofre recoge carne podrida | OK 7/7, 5 muertes |
| Cliente real (Minecraft 26.3, DarkSack) con la mesa de cada nivel: centro, catálogo, lista, ficha, vista previa, mis construcciones, materiales, obra, mejoras y acceso en taller, ingenio y arcano | OK: fondo de su familia, sin «▯», botones en su sitio |
| Iconos en el cliente: las 5 categorías con estructuras y las 5 estructuras de fábrica con su modelo; las de prueba antiguas siguen con papel | OK, sin cubos morados |

Capturas: `E:\Dev\scratchpad\structures-20261123\capturas\4a\` (taller-, ingenio- y arcano-).

- Trampa de 26.1: la gamerule `spawn_mobs false` también para los spawners. El banco la deja en false; `zombiwatch` la pone a true y la devuelve.
- Trampa del rango del spawner: la distancia al jugador se mide desde los PIES y debe ser menor de 16. Por eso el suelo de la sala está a 12 y el jugador espera abajo.
- Corregido en `BlockWriter`: un líquido escrito sin físicas no corre nunca. Una pared puesta sin físicas junto al agua deja el agua corriendo hacia un hueco que ya no existe. Ahora el líquido, y lo que queda pegado a él, se escriben con físicas.
- Rediseño de la granja de zombis: con una corriente de un solo lado, los zombis se quedaban al final. Ahora hay dos corrientes hacia un pozo central con un cartel que corta el agua.
- Los zombis bebés no se pueden golpear en la celda (diseño de la granja: caen ~10 bloques).
- Sin probar: el aire del esquemático no limpia el terreno (anotado), `parcela` con solo WorldGuard (pide GP), y el libro de ayuda (vanilla).

## Plan 4b: pilotos, API, editor de admin (Structures 1.3.0 de desarrollo, 2026-11-27)

Banco `structures-qa` con `RPGRoll-Structures-1.3.0.jar` de desarrollo (sha256 5a193e83…), Lib 1.1.14 de desarrollo, WorldEdit 7.4.5 y SQLite. Suite: 538 pruebas en verde. Scripts en `E:\Dev\scratchpad\structures-20261123`: `qa7.js` (editor), `qa7c.js`/`qa7f.js` (MSPT con 64×96×64) y `qa7g.js` (casillas de la lista de admin).

| Prueba | Resultado |
|---|---|
| `create` sin selección de WorldEdit | OK: «No tienes una selección completa de WorldEdit» |
| `create` con 301×161×301 | OK: «Demasiado grande … el nivel 3 admite como mucho 64×96×64», sin leer bloques ni escribir archivos |
| `create qa_casa` sobre la caseta de 5×4×5 (WorldEdit real, reflexión) | OK: `qa_casa.yml` con `draft: true`, nivel 1, categoría `casas`, y `qa_casa.nbt`. Materiales 55 tablones + 25 piedra labrada + 1 cofre = lo mismo que `//distr` (100 bloques, 19 de aire): `fill(origen, tamaño)` guarda la caja entera |
| `create` con un id que ya existe | OK: «no se pisa» |
| Borrador oculto: `/estructuras info qa_casa` como jugador | OK: «No existe la estructura qa_casa» |
| `publish qa_casa` | OK: `draft: false`, catálogo recargado |
| `export qa_casa` → `exports/qa_casa.zip` | OK |
| `import qa_casa.zip` con el id ya puesto | OK: se niega con el id y no cambia ni un byte |
| Borrar yml + nbt e `import qa_casa.zip` («otro servidor») | OK: mismos sha256 de YAML y esquemático |
| Pilotos en el cliente real (Minecraft 26.3, DarkSack): las 21 variantes (3 niveles × 7 estados) con `custom_model_data` | OK: gris, ámbar, verde, azul, naranja, blanco y rojo distintos en los 3 niveles; sin cubos morados. Captura `capturas/4b/pilotos-7-estados.jpg` |
| Mesa real en obra: el display lleva `custom_model_data.strings = ["building"]` | OK |
| Menús Forja en el cliente: `/structuresadmin edit` (lista), editor de `qa_casa` y submenú de materiales | OK: fondo Forja, los iconos y la descripción de cada botón |
| Editor: clic izquierdo en «Nivel» | OK: `tier: 2` en el YAML al momento; clic derecho lo devuelve a 1 |
| Cerrar el editor recarga el catálogo | OK: «Catálogo: 9 estructura(s)» en el log al cerrar |

**MSPT (Paper 26.1, banco en Docker, 1 jugador o bot):**

| Momento | MSPT (media/máx.) |
|---|---|
| Reposo | ~1,3 / 5 ms |
| `create` de 64×96×64 (393 216 bloques de piedra) | un tick de ~1,5 s (lee los bloques en el hilo principal); después, normal |
| Vista previa de la de 64×96×64 abierta | ~1,6–2,2 / 20–114 ms (picos al abrirla) |
| Obra progresiva de la de 64×96×64 en marcha, 60 s | ~1,1–1,8 / 2–6 ms |

- Ritmo de la obra con los valores por defecto (`blocks-per-cycle` y `ticks-per-cycle` sin poner): ~976 bloques en el primer minuto. Una de 393 216 tardaría horas; para estructuras grandes conviene subir `blocks-per-cycle`.
- Trampa del banco: tras cambiar de jar, `srp publish` no reconstruyó el pack hasta hacer `srp reload` y luego `srp publish`. Hasta entonces el cliente veía el modelo base (sin color de piloto).
- Trampa de las pruebas con `summon item_display`: `right_rotation: [0,0,0,0]` da NaN y el display no se ve; hay que usar `[0,0,0,1]`.
- `materials` de una obra se guarda al confirmarla (`project_materials`): cambiar el YAML después no cambia lo que pide una obra ya creada.

**Sin probar en el banco (a la guía):**
- Eventos de la API con un plugin que escuche y cancele (`callEvent` real y `ServicesManager.load(StructuresApi.class)`): solo pruebas unitarias con el sink falso.
- `.schem` suelto en `import` (necesita WorldEdit o FAWE para leerlo); `import` de un `.nbt` suelto.
- Selección de WorldEdit en otro mundo distinto del jugador (la regla está en `SelectionSource`, con prueba unitaria).
- Editor: nombre por chat, ciclo de categoría, modo, orden, tiempo, permiso, coste, módulo (quitar con Q y confirmar), Validar y Publicar desde el menú, añadir el ítem de la mano.
- Casos de la spec §17 ya cubiertos por la guía de fases 3-7 y no repetidos aquí: inventario lleno, desconexión al depositar, reinicio a mitad de obra, cancelación, sin permisos, esquemático inválido, bloques no compatibles, obras simultáneas, mesa rota, chunk descargado, fallo de base de datos, dependencias ausentes.

### Segunda pasada del plan 4b (jar de desarrollo de 83ce6711, con los arreglos de la revisión final, 2026-11-28)

Plugin de banco `QaEventos` (en `scratchpad/structures-20261123/qaeventos`, fuera del repo) que escucha los 7 eventos, dice el hilo y veta el que se le pida con `/qaveto <Evento>`. Scripts `qa8.js`, `qa8b.js` (eventos), `qa9.js` y `qa9b.js` (editor).

| Prueba | Resultado |
|---|---|
| `ServicesManager.load(StructuresApi.class)` desde otro plugin | OK: 1.0.0 con 9 estructuras |
| `StructurePreviewEvent` vetado | OK: «Otro plugin no permitió esta acción», sin vista previa ni obra |
| `StructureMaterialsDepositEvent` vetado | OK: no quita ni un ítem (55 tablones y 25 piedra siguen) |
| `StructureBuildStartEvent` vetado | OK: la obra sigue READY |
| Sin veto: depósito, inicio, 6 `StructureBuildProgressEvent` y `StructureBuildCompleteEvent` | OK: COMPLETED 81/81, todos en el hilo principal |
| `WorkbenchUpgradeEvent` vetado | OK: ni ítems cobrados ni nivel cambiado; sin veto sube a Ingeniero y cobra |
| `StructureBuildCancelEvent` vetado | OK: la obra sigue (el jugador ve `build.cancel-error`, menor anotado); sin veto queda CANCELLED |
| Editor: «Nivel» 3→1 en `qa_grande` (64×96×64) | OK: «no cabe en el nivel 1 (máximo 16×16×16); el nivel no cambia» |
| Editor: «Modo» con Q no cambia; con clic sí | OK |
| Editor: categoría, bloques por ciclo, nombre por chat, Validar, materiales «añadir el de la mano» | OK, escritos en el YAML al momento |
| Editor: Q en «Módulo» + confirmar quita la sección `module` | OK |
| Editor: cerrar con `mob_farm` sin config | OK: «qa_casa ya no carga (2 problemas)» con la lista; `farm` y `parcel` sin config cargan y no avisan |
| `create` de una selección toda de aire | OK: «La selección no tiene ningún bloque (todo aire)», sin archivos |
| `import` de un zip corrupto | OK: «No se importó: zip END header not found» |
| `import` de un `.nbt` suelto | OK: borrador `qa_suelto` |
| `import` de un `.schem` suelto (guardado con `//schem save` de WorldEdit 7.4.5) | OK: borrador `qa_we` con los mismos 3 materiales |

- Sin probar en el juego: reparar una obra cuya estructura volvió a `draft: true` (arreglo de una línea en `BuildsMenu`) y Publicar desde el botón del editor (mismo camino que `/structuresadmin publish`, probado).

## 1.3.1 y 1.3.2: reparar (2026-11-30)

- **1.3.1, cliente real**: faltaban 3 de 337 bloques de la casa de madera; pidió 2 tablones y 1 panel, terminó y los tres bloques volvieron. Fallo: en cada reparación la consola decía que «la estructura cambió al recargar».
- **1.3.2, bot** (`qa6b.js reparar131`): mismo precio, obra terminada y sin ese aviso. El «FALLO» del guion es su filtro, que toma `glass_pane` como sobrante.
- **1.3.2 en main con el cliente** (jar de venta, `creativo`): menús con sus fondos, catálogo, ficha, vista previa (avisó «Hay bloques en el camino» por unas flores), depósito y obra de la casa de madera (337 de 337). Al quitar tablón, panel y tablón, «Faltan 3 de 337 bloques»: gastó 2 tablones y 1 panel, terminó en `COMPLETED` y el aviso falso no salió en el registro.

## 1.3.3: cuatro fallos aplazados (2026-11-30)

Revisados en el código. Los tres corregidos tienen pruebas que fallaban antes del arreglo. 569 pruebas en verde, 17 nuevas. El del hash se probó además en el banco con un jar de desarrollo (abajo); los otros dos, solo con pruebas automáticas, porque piden un fallo de la base en el momento justo. Sin jar de venta.

| Fallo anotado | Resultado |
|---|---|
| `take` cobra ítems de otros plugins con el mismo material | Ya estaba corregido: solo cuentan y se cobran ítems sin datos propios (`upgradeCostOnlyCountsAndTakesPlainItems`) |
| Nivel viejo en memoria tras una mejora que la base no aceptó: cada intento cobraba y devolvía | Corregido: se relee la fila y la memoria toma su nivel. Si el driver falla pero la mejora se guardó, vale y no se devuelve el cobro; antes se devolvía y la mejora quedaba gratis. Si no se puede releer, se devuelve como antes |
| La obra queda en `BUILDING` si el driver falla después de guardar el final | Corregido en obras, mejoras y reparaciones: cada reintento usa el mismo registro y la base reconoce el que ya guardó |
| El hash usa `BlockData.getAsString()` y puede cambiar con Minecraft | Corregido: se guarda también la versión de datos de Minecraft (`source_version`, migración v7) y el hash no se compara si las dos versiones se conocen y son distintas (`StructureDefinition.changedSince`, que usan el motor y `RepairMath.matches`). La medida se sigue comprobando al reparar y mejorar. Antes podía pasar a ERROR las obras en curso e impedir reparar o mejorar construcciones terminadas |

Si la fila de la mesa ya no está en la base, la mejora se sigue rechazando y se devuelve lo cobrado en cada intento.

Sobre el hash y la versión de Minecraft:

- **Orden al actualizar:** la 1.3.3 tiene que arrancar una vez antes de actualizar Minecraft. La v7 marca los hashes ya guardados con la versión de ese arranque; si Minecraft cambió antes, la marca no es la correcta y el bloqueo puede darse igual.
- **Copia:** en SQLite, la v7 deja antes `backups/data-6-<fecha>.db`. En MySQL no hay copia automática: hay que hacerla a mano. La v7 no se probó en MySQL.
- **Coste aceptado:** si a la vez que Minecraft cambia el esquemático por otro de la misma medida, no se detecta. Las construcciones y las obras a medias de un Minecraft anterior se quedan sin comparar el hash mientras el servidor siga en otra versión.
- **Volver a la 1.3.2:** el hash no cambia y la 1.3.2 ignora la columna nueva. Probado con el código real de la 1.3.2 (`de97d23a`) sobre una base SQLite v7 de prueba: lee, termina y crea obras, y al volver la 1.3.3 la base abre bien. Lo que escribe la 1.3.2 queda sin versión y se compara como antes, porque la v7 no se repite: esas filas pueden bloquearse al cambiar de Minecraft.
- **Después (2026-12-01):** probado con MariaDB y en un Paper 26.3 real; ver «MariaDB y Minecraft 26.3» más abajo. MySQL no se ha probado. El cambio de hash solo se ha probado simulado: entre la 26.1.2 y la 26.3, el de `casa_madera` no cambia.

### El hash en el banco (2026-11-30)

`structures-qa` (Paper 26.1.2, SQLite), jar de desarrollo 1.3.3 de `187e1e3b` (sha256 `3bd4013a…`) y bots (`qa10.js`). Con el servidor apagado se puso en la base un hash falso en la misma obra a medias (casa de madera, 80/337) y en la misma caseta terminada, y solo se cambió la versión guardada. La versión de datos de 26.1.2 es 4790 (`version.json` de Minecraft).

| Prueba | Resultado |
|---|---|
| Migración de una base v6 con datos (27 obras y 16 construcciones) | Todas marcadas con 4790. La copia `data-6-*.db` es igual a la base de antes, tabla por tabla. Los datos de antes no cambian, salvo la versión del esquema y las 64 series que se reservan en cada arranque, como en la 1.3.2 |
| Obra, reparación y construcción nuevas | Guardan 4790 (11/11) |
| 1.3.2 real sobre la base v7, versión 4700 | Reproduce el fallo: la obra pasa a ERROR y la reparación se rechaza. Por lo demás construye y repara, y lo que escribe queda sin versión |
| Vuelta a la 1.3.3, hash falso y versión 4790 | Sigue bloqueando: obra en ERROR, reparación y mejora rechazadas con su mensaje. La v7 no se repite y lo que escribió la 1.3.2 se puede reparar (8/8) |
| 1.3.3, hash falso y versión 4700 | La obra termina (337/337) y su construcción guarda el hash y la versión de la obra. La caseta se repara y se mejora a caseta2, que guarda 4790 (13/13) |

En la primera pasada con la 1.3.2 fallaron dos comprobaciones de reparación: el guion hacía clic en otra casilla, porque «Mis construcciones» pone primero las obras sin terminar. Corregido el guion y repetidas: 5/5. El aviso `no hay un spawner en 727,-46,299` ya salía con la 1.3.0, la 1.3.1 y la 1.3.2 (una granja vieja del banco).

Al terminar, el mundo, la carpeta del plugin y el jar 1.3.2 se restauraron y son idénticos a la copia inicial. No se probó con el cliente real: el cambio no toca los menús.

### MariaDB y Minecraft 26.3 (2026-12-01)

Mismo jar de desarrollo 1.3.3 (sha256 `3bd4013a…`), sobre copias del mundo y de los datos v6 de `structures-qa`. El mundo, la carpeta del plugin y el jar 1.3.2 del banco original quedaron iguales (comparados al terminar).

**MariaDB 10.4.28** (base nueva y temporal, Paper 26.1.2, bots): 47/47.

| Prueba | Resultado |
|---|---|
| Migración v6 → v7 (28 mesas, 27 obras, 16 construcciones) | Las 27 obras y las 16 construcciones quedan con 4790. Comparando volcados, lo demás no cambia, salvo la versión del esquema y las 64 series reservadas en cada arranque. No hay copia automática, como está previsto |
| Obra, reparación y construcción nuevas; obra a medias al apagar | 11/11 y 3/3 |
| 1.3.2 sobre la v7, hash falso y versión 4700 | Reproduce el fallo (12/12) |
| Vuelta a la 1.3.3, hash falso y versión 4790 | Sigue bloqueando (8/8) |
| 1.3.3, hash falso y versión 4700 | La obra termina; la caseta se repara y se mejora (13/13) |

Dos intentos previos no cuentan: el guion que pasaba los datos de SQLite a MariaDB falló (un aviso de Python acabó en el SQL; después, faltaban comillas en la columna `cursor`) y la base quedó vacía. El guion definitivo comprueba los recuentos antes de arrancar.

**Paper 26.3-262 real** (versión de datos 5023; SQLite; mundo y base creados con la 1.3.3 en la 26.1.2 y sin editar):

- La 1.3.3 arranca y carga el catálogo. Los únicos avisos del catálogo son `mala.yml`, que ya era inválida, y `qa_we.yml`, que necesita WorldEdit.
- Una obra de `casa_madera` que estaba en 80/337 en la 26.1.2 termina en la 26.3 (337/337). Su construcción conserva el hash y la versión 4790 de la obra.
- Control con la 1.3.2 y esa misma obra en 80/337: también termina. El hash de `casa_madera` no cambió entre estas versiones, así que este salto **no prueba** el arreglo del hash; eso sigue cubierto solo por la simulación.
- Reparar y mejorar no se probaron aquí con bots (sí después con el cliente; ver el final): el servidor echa al bot de 26.1 al entrar con ViaBackwards (`invalid_player_movement`), como ya pasó en el banco de Utilities.
- WorldEdit 7.4.5 no admite la 26.3: falla al activarse y cierra el servidor. Se quitó de la copia. Al actualizar Minecraft hace falta un WorldEdit compatible.
- La 26.3 reorganiza el mundo moviendo su carpeta. Con `world` en un volumen aparte, el arranque falla con `AtomicMoveNotSupportedException` y, en esta prueba, el mundo quedó sin actualizar. Se repitió con todo en un mismo volumen.

Sin probar: MySQL y un cambio de versión en el que el hash cambie de verdad. Los menús en la 26.3 y el cliente real se probaron después (abajo).

### 1.3.3 en main con el cliente (2026-12-01)

Jar de venta (sha256 `59ff02f7…`) con la licencia verificada, en Paper 26.1.2 con SQLite. Cliente de Minecraft 26.3 con la cuenta DarkSack, en `creativo` y en modo supervivencia.

| Prueba | Resultado |
|---|---|
| Mesa y menús | La mesa se ve con su modelo. El centro, el catálogo, la lista, la ficha, la vista previa, los materiales, «Mis construcciones», las mejoras y la confirmación salen con su fondo |
| Obra de la casa de madera | Una flor bloqueó el sitio («Hay bloques en el camino»). Al quitarla, la obra se creó. El depósito tomó los materiales exactos y la obra terminó con 337 de 337 y 0 omitidos. La obra y la construcción guardan 4790 |
| Reparar | Se quitaron tablón, panel y tablón: «Faltan 3 de 337 bloques». Gastó 2 tablones y 1 panel, los tres bloques volvieron y terminó en `COMPLETED` |
| Mejorar la mesa a Ingeniero | Pide confirmación antes de cobrar. Gastó 16 lingotes de hierro, 8 de redstone y 4 lámparas. Cambiaron el nivel en la base, el modelo y los menús |
| Romper la mesa mejorada | Suelta una mesa de herrería (el bloque de Ingeniero), sin dañar el suelo. No queda su fila en la base. No se volvió a colocar |

Sin avisos ni errores nuevos en el registro, y TPS de 20,0. El terreno quedó idéntico a la copia (17 136 bloques). En la base solo queda historial: 2 obras `COMPLETED` (una de reparación), 13 filas de materiales y 129 del ledger. El inventario y la experiencia del jugador no cambiaron, y no hay logros ni recetas nuevos.

No se provocaron fallos de la base ni cambió la versión de Minecraft, así que esta prueba no comprueba los arreglos de la 1.3.3 para esos casos. La mejora a Arquitecto no se probó en main; sí en el banco con la 26.3 (abajo).

### Mundo de WorldForge y cliente en la 26.3 (2026-12-01)

Jar de desarrollo 1.3.3 (sha256 `3bd4013a…`) con SQLite, sobre copias del banco `structures-qa`. Los contenedores y volúmenes temporales se borraron al terminar.

**WorldForge 1.0.0 de desarrollo (sha256 `7c267b82…`, Paper 26.1.2, bots): 21/21** (9 antes de reiniciar y 12 después).

- WorldForge abre `qa_tarde` después de «Done». Structures avisó antes de que el mundo de las mesas no estaba cargado.
- Las dos mesas conservan id, nivel, serie, bloque y modelo, y ninguna queda huérfana. El menú abre y se puede reparar.
- Una obra en 80/337 termina (337/337) sin jugadores conectados.
- La primera pasada tras reiniciar no cuenta: al guion le faltaba una función y falló antes de comprobar nada. No hubo control con una versión anterior.

**Paper 26.3-262 real con el cliente de Minecraft 26.3.** La caseta se construyó en la 26.1.2 con un bot llamado DarkSack (5/5) y quedó con la versión 4790. Después se actualizó la copia a la 26.3, sin WorldEdit y con ViaVersion 5.12.3.

| Prueba | Resultado |
|---|---|
| Mesa y menús | La mesa sale con su modelo y los menús abiertos, con su fondo |
| Reparar | «Faltan 1 de 81». Gastó 1 tablón de roble y terminó en `COMPLETED`. La reparación guarda 5023 y la construcción conserva 4790 |
| Mejorar a `caseta2` | Termina en `COMPLETED` y gasta 50 tablones de abeto y 24 de vidrio. La construcción nueva guarda 5023. Puso 104 de 105 bloques y omitió 1; una mejora del 26-nov en la 26.1.2 dio lo mismo. No se buscó qué bloque es |
| Mejorar la mesa a Ingeniero y Arquitecto | Gasta los ítems exactos. Cambian los menús, y el modelo final es el de Arquitecto. La base guarda `ARQUITECTO`, sin quedar huérfana |

Los únicos avisos de Structures fueron los ya conocidos (`mala.yml` y la granja) y `qa_we.yml`, que necesita WorldEdit. No se comprobó si el hash de `caseta` cambia entre estas versiones, así que esto **no prueba** el arreglo del hash, que sigue cubierto solo por la simulación.

**Detalles menores diferidos.** Se contrastaron con el código los que podían afectar a objetos, archivos o avisos, no los ~80.

- Ya corregidos: devolver la mesa en creativo o a un jugador desconectado, rutas `../` en `schematic`, romper una mesa cuya fila ya no existe, una colocación que no se pudo deshacer, los cambios de acceso fuera del hilo principal, el aviso al dar un acceso que ya existía, las migraciones a medias, el cierre de la base, la escritura de la clave secreta y las recargas a medias.
- Corregidos el 2026-12-06 en la 1.3.5 (rama `fix-structures-menores-135`, con pruebas de unidad; en el banco, ver «1.3.5 en el banco» más abajo):
  - Una estructura sin la clave `materials` (por ejemplo, mal escrita) ya no se carga gratis sin aviso: sale como problema «falta materials (pon [] si es gratis)». `materials: []` sigue valiendo para una estructura gratis. La documentación ya decía que `materials` es obligatoria.
  - Si falla la integración con el plugin de protección, la obra en pausa, el botón Construir, Reanudar y la mesa recolocada dicen `protect.error` («No se pudo comprobar la protección de la zona; avisa a un administrador»), no que la zona está protegida.
- Siguen abiertos, a propósito (cuestan más de lo que arreglan):
  - Tras una caída real durante una reparación, se puede superar lo pagado en lo escrito durante ~1 s.
  - Un bloque vanilla igual al de la mesa puede sustituirse si se quitó la mesa desde fuera y luego cambia `fallback-block` (anotado en el código).

Probados el 2026-12-06, ver «Hash real, jar de venta en la 26.3 y descarga de pago» más abajo.

### 1.3.5 en el banco (2026-12-06)

Jar de desarrollo de `d89373ba` (`DEV_BUILD = true`, sha256 `b7de9c0b…`) en `structures-qa`, sobre la base v6 de la 1.3.2, que migró a la v7 al arrancar. Guiones en `E:\Dev\scratchpad\structures-20261123`: `qa135.js` (pasos `obra` y `gp`) y `copia-135/` (YAML de prueba y copia de antes).

| Prueba | Resultado |
|---|---|
| `qa_sinmat.yml` con la clave mal escrita (`material:`) | Sale como problema: «falta materials (pon [] si es gratis)» |
| `qa_gratis.yml` con `materials: []` | Carga sin problemas (12 estructuras, 2 con problemas: `qa_sinmat.yml` y la ya conocida `mala.yml`) |
| Obra nueva de `caseta` y reparar 1 bloque | 9/9 |
| Terreno de GriefPrevention de otro jugador puesto sobre una obra ya creada; el dueño, sin op, pulsa Construir | 5/5: dice «La zona de la obra está protegida para su dueño.», no el error de la integración, y la obra se queda en `READY` sin colocar bloques |

El aviso `protect.error` no se pudo provocar en el banco, porque hace falta que falle el plugin de protección; lo cubren las pruebas de unidad. Después se devolvió el banco a la 1.3.2 con la base v6. En el mundo quedan la caseta en x 1502 y la mesa con su obra en x 1540, sin fila en la base.

### Hash real, jar de venta en la 26.3 y descarga de pago (2026-12-06)

**Hash real: no se puede provocar con las versiones que hay.** Se compararon los informes de bloques de vanilla (`--reports` de `mojang_26.1.2.jar` y `mojang_26.3.jar`; `E:\Dev\scratchpad\structures-20261123\hash-real\diff.py`). Ningún bloque cambia sus propiedades ni sus valores; la 26.3 solo añade 118 bloques. Como el hash usa `getAsString()`, ninguna estructura cambia de hash entre estas versiones. El arreglo de la 1.3.3 solo actuará con una versión futura que cambie algún bloque; sigue cubierto por la simulación.

**Jar de venta 1.3.5 en Paper 26.3 (262):** banco `structures-venta263` (copia de `structures-qa`, `venta-263/preparar.sh`), sin `-Drpgroll.devmode`, sin los jars de desarrollo de Guilds y Traps y sin WorldEdit 7.4.5. La JVM confía en la raíz de Norton, que inspecciona TLS.

| Prueba | Resultado |
|---|---|
| Sin `license.yml` | Arranca; Structures y SackResourcePack se desactivan con el aviso de licencia |
| Con la licencia interna del autor | Verifica contra la tienda y se activa; migra la base v6 → v7; catálogo de 10 con solo el problema conocido de `mala.yml`; `structuresadmin validate` responde |
| Tienda | La licencia pasa de 2 a 3 servidores (el banco queda registrado) |

El aviso sin licencia dice «Si compraste en voxel.shop, descarga el jar desde tu panel de compras»: no sirve a quien compra en la tienda propia (texto del módulo de licencias, común a todos los plugins).

**Descarga de pago:** `POST /api/download` con la licencia interna y la versión 1.3.5 devuelve 200 y un enlace firmado de Supabase. El archivo baja como `RPGRoll-Structures-1.3.5.jar`, con 2415582 bytes y sha256 `63d4e17e…`, igual que el jar de venta compilado.

### 1.3.5 en main con el cliente (2026-12-06)

Jar de venta 1.3.5 con la licencia verificada, en Paper 26.1.2 con SQLite. Cliente de Minecraft 26.3 con la cuenta DarkSack, en `creativo` y en modo supervivencia. Antes se copiaron el jugador, la carpeta de plugins y la base (`/srv/sackito/backups/antes-prueba-cliente-structures-135-20261206-1821`) y el terreno (17 136 bloques, a y=100).

| Prueba | Resultado |
|---|---|
| Mesa y menús | La mesa Constructor se ve con su modelo. La ayuda de la primera vez, el centro, el catálogo, la ficha, la vista previa, los materiales, «Mis construcciones» y la confirmación salen con su fondo |
| Obra de la casa de madera | Cuatro flores bloqueaban el sitio y se quitaron. El depósito tomó los materiales exactos («¡Ya está todo!») y la obra terminó con 337 de 337 y 0 omitidos. La obra y la construcción guardan 4790 |
| Reparar | Se quitaron por consola el tablón de 147, el panel de 148 y el tablón de 153 (y=-58, z=148): «Faltan 3 de 337 bloques». Pidió 2 tablones y 1 panel, los tres bloques volvieron y terminó en `COMPLETED`, con 3 colocados y **1 omitido** |
| Romper la mesa | Suelta la mesa y no queda su fila en la base |

**Fallo visual de la reparación (no es de la 1.3.5):** el omitido es el panel de 152. Al quitar el tablón de 153, Minecraft le cambió el estado a `east=false`. La reparación solo cuenta los huecos, escribe sin avisar a los vecinos y no pisa un bloque que ya no coincide. Así que el panel quedó sin unir a la pared y la ventana se ve abierta por ese lado. Pasa con cualquier panel, verja, muro o barrote junto a un bloque que se repara. Arreglo posible: tras reparar, volver a escribir los bloques de la obra que solo difieren en el estado (mismo material, sin contenido), sin cobrarlos.

Sack también vio que los iconos de materiales no muestran la cantidad (solo sale en el texto al pasar el ratón) y que nada impide tocar una obra a medias. Los tres puntos se arreglan en la 1.3.6 (abajo).

Al terminar se rompió la mesa, se borró la construcción con `/structuresadmin delete` y se restauró el terreno (idéntico a la copia, 17 136 bloques; las 4 entidades de la zona siguen). El jugador volvió al lobby en creativo, con el mismo inventario, cofre de ender, experiencia, vida y efectos, y sin logros ni recetas nuevos. En la base solo queda historial: 2 obras `COMPLETED` (una de reparación), 13 filas de materiales y 129 del ledger. Sin avisos ni errores nuevos en el registro, y TPS de 20,0.

### 1.3.6: cantidades, obra protegida y paneles (2026-12-06)

| Cambio | Pruebas |
|---|---|
| La ficha muestra en la pila de cada material lo que pide, y el menú de materiales lo que falta, hasta 99 (el texto sigue con la cantidad exacta). Las camas y puertas suben su tope a 99 para que se vea el número | `stackAmountShowsTheCountUpTo99`, `materialsIconCountsWhatIsStillMissing` |
| Obra en BUILDING o PAUSED: nadie rompe, pone, usa cubos, abre ni pisa bloques de su caja, y las explosiones no le quitan bloques. `rpgrollstructures.bypass` se salta la regla. Mensaje `project.site-protected` | `SiteGuardTest` (5), `siteAtFindsOnlyProjectsUnderConstruction` |
| Reparar vuelve a escribir, sin cobrar, los bloques de la obra que solo cambian sus uniones (north, south, east, west, up). Una puerta abierta u otro estado se respetan | `repairReconnectsANeighbourThatOnlyLostItsConnections`, `repairKeepsOtherStateChangesOfABlock`, `onlyConnectionsDifferComparesTheBlockString` |

Suite de Structures: 583/583. No cubre pistones, mobs que pisan cultivos ni bloques que caen dentro de la caja.

**En el banco con bots (2026-12-06):** jar dev de 8d2e3c35 (sha256 `4aba459d…`) en `structures-qa` (Paper 26.1.2), con `qa136.js` (`copia-136/generar.py`).

| Prueba | Resultado |
|---|---|
| Ficha de `casa_madera` | La pila enseña 74 tablones de roble, 81 de piedra, 25 losas, 12 troncos y 99 para los 130 de abeto; la cama, 1 |
| Menú de materiales | Empieza con lo que falta (74, 99...); tras depositar 10 tablones pasa a 64; con todo depositado, cada icono enseña 1 |
| Obra en marcha (96 de 337 puestos) | Otro jugador sin op no rompe el bloque de abajo ni pone encima: el bloque sigue y le sale «Esa obra está a medias…». Al terminar (337/337, 0 omitidos) ya lo rompe sin aviso |
| Dueño rompiendo la obra en marcha | No se comprobó: la obra ya había terminado cuando lo intentó (en el banco tarda unos segundos). El código no distingue al dueño |
| Reparar tablón, panel y tablón de la fachada | El panel vecino quedó con `east=false`. «3 bloques»; terminó con 3 colocados, 0 omitidos, y el panel volvió a `east=true` |

Resultado: 16/17 y 8/8. Después se devolvió el banco a la 1.3.2 con su carpeta del plugin idéntica a la copia (`copia-136/antes`). La casa de prueba en 1602,-60,296 se quedó en el mundo del banco.

**Con el cliente de Sack (2026-12-06, Minecraft 26.3, DarkSack sin op y en supervivencia):** el mismo jar en `structures-qa`. Para tener tiempo de probar la obra en marcha, `casa_madera.yml` del banco se dejó a 2 bloques por ciclo de 20 ticks (`copia-136/casa_lenta.yml`).

| Prueba | Resultado |
|---|---|
| Ficha de `casa_madera` | Se ven los números en las pilas: 99, 81, 74, 25, 12 y 8; el resto, sin número. El texto del abeto dice «Hacen falta: 130» |
| Menú de materiales | Empieza con lo que falta (99, 81, 74, 25, 12, 8); tras «Depositar todo», cada icono queda sin número y sale «¡Ya está todo! Pulsa Construir» |
| El dueño pica la obra en marcha (50 de 337 puestos) | El bloque no se rompe y sale «Esa obra está a medias: no se puede tocar hasta que termine.» Con el clic mantenido el aviso sale una vez por intento (dos líneas) |
| El dueño pone piedra encima del suelo de la obra | No se pone (sigue con 4 en la mano) y sale el mismo aviso |
| Obra terminada | 337 colocados, 0 omitidos |
| Reparar tablón, panel y tablón de la fachada (quitados por rcon) | El panel vecino quedó con `east=false`. La mesa pide 2 tablones y 1 panel; terminó con 3 colocados, 0 omitidos, y el panel volvió a `east=true`. Las dos ventanas se ven unidas al marco |

Resultado: todo como se esperaba. De paso se vio que «Terminada:» en «Mis construcciones» enseña la hora en UTC (05:53 en vez de las 23:53 locales); viene de antes de la 1.3.6. Después se devolvió el banco a la 1.3.2 (apagado) con su carpeta del plugin idéntica a `copia-136/antes` (se borró el respaldo `data-6-20261207-054717-886.db` que hizo la 1.3.6). La casa de prueba en 1676,-60,299 y la mesa en 1680,-60,297 se quedaron en el mundo del banco; DarkSack volvió a op y a creativo.

### 1.3.6 en main con el cliente (2026-12-12)

Jar de venta 1.3.6 desplegado en main (Paper 26.1.2, SQLite). Cliente de Minecraft 26.3 con la cuenta DarkSack, en `creativo` y en supervivencia, con `rpgrollstructures.bypass` negado por 2 h con LuckPerms (hereda `*` del grupo admin). Copia previa del jugador, los plugins y la base en `/srv/sackito/backups/antes-prueba-cliente-structures-136-20261212-1817`; el terreno (140,-63,142 a 175,-50,175) se copió a y=100.

| Prueba | Resultado |
|---|---|
| Ficha de `casa_madera` | Números en las pilas: 99, 81, 74, 25, 12 y 8 |
| Vista previa y Confirmar | El fantasma sale delante de la mesa; Confirmar crea la obra («Obra de Casa de madera… deposita los materiales») |
| Menú de materiales | Empieza con 99, 81, 74, 25, 12 y 8; tras «Depositar todo», sin números y «¡Ya está todo!» |
| El dueño sin bypass pica la obra en marcha | El bloque (piedra de 147,-60,149) sigue y sale «Esa obra está a medias: no se puede tocar hasta que termine.» una vez por intento |
| Obra terminada | 337 colocados, 0 omitidos; una sola construcción |
| Reparar tablón, panel y tablón de la fachada (y=-58, z=149, quitados por consola) | El panel de 152 quedó con `east=false`. «Faltan 3 de 337 bloques»; pidió 2 tablones y 1 panel. Terminó en `COMPLETED` con 3 colocados y 0 omitidos; el panel volvió a `west=true,east=true` |

Resultado: todo como se esperaba.

**Trampa de la prueba (no es del plugin):** al principio Confirmar no hacía nada. La ventana de Claude estaba encima de la de Minecraft y tapaba la última columna del menú. Los clics de la columna 9 iban a la ventana de Claude; el cliente seguía enseñando el texto de Confirmar al pasar el ratón. Con JFR (`jdk.MethodTrace` sobre `GUIListener.onInventoryClick`) se vio que esos clics no llegaban al servidor. Se arregló con la ventana de Minecraft restaurada y movida a la izquierda.

Al terminar se rompió la mesa (sin fila en la base), se borró la construcción con `/structuresadmin delete`, se devolvió el terreno (idéntico a la copia, 17 136 bloques), se vació la copia de y=100 y se quitó el forceload. Se quitó la negación del bypass. DarkSack volvió al lobby en creativo; comparado con la copia, inventario, cofre de ender, equipo, experiencia, vida, posición y efectos son iguales, sin logros nuevos (solo cambian el pase y los datos de sesión). Registro sin errores y 20 TPS. Se borraron las grabaciones JFR del contenedor.

### MySQL 8.4 de Oracle (2026-12-05)

Imagen oficial `mysql:8.4` (8.4.13, sha `dda33f32…`) con la configuración de fábrica: usuario creado con `caching_sha2_password`, modo estricto y `utf8mb4_0900_ai_ci`. Contenedor `structures-oracle-db` en `127.0.0.1:3307` y Paper `structures-mysql` sobre copias del mundo y de la carpeta del plugin de `structures-qa`. Guiones en `E:\Dev\scratchpad\structures-20261123\copia-oracle` (`montar.sh`, `pasos.sh`, `pasos2.sh`, `m.sh`) y `qa10o.js`.

**Fallo encontrado (1.3.2 y 1.3.3):** el plugin no conecta con un MySQL 8 recién arrancado. Al activarse se desactiva con `java.sql.SQLException: RSA public key is not available client side (option serverRsaPublicKeyFile not set)`. El driver de MariaDB va sin SSL y la URL no permitía pedir la clave pública, así que el primer inicio de sesión de ese usuario tras arrancar MySQL falla. Solo funciona si otro cliente ya inició sesión con ese usuario (MySQL guarda la validación en caché hasta que se reinicia). Con MariaDB no pasa: su método de contraseña por defecto es otro. Utilities arma la URL igual.

**Arreglo (rama `fix-structures-mysql8`, sin commit):** `Database.mysqlUrl` añade `&allowPublicKeyRetrieval=true`. Prueba `DatabaseTest.mysqlUrlCarriesASocketTimeout` en rojo antes y en verde después; suite de Structures 569/569. Probado con la caché fría (jar de desarrollo 1.3.3 con el arreglo, sha256 `2a334290…`): tras `docker restart` de MySQL y sin ningún inicio de sesión previo de `qa`, el plugin se activa, abre la conexión (`qa` en `processlist`), `structuresadmin validate` responde y lee las obras de la base (rechaza confirmar una obra que se cruza con otra). Con la 1.3.2, en esa misma situación, se desactivaba.

**Resto del flujo, con la caché de `qa` llenada antes de cada arranque (sesión con TLS): 47/47**, igual que con MariaDB.

| Prueba | Resultado |
|---|---|
| La 1.3.2 crea el esquema en la base vacía | Versión 6, sin errores |
| Datos v6 del banco cargados | Recuentos iguales a SQLite (28 mesas, 27 obras, 16 construcciones, 114 materiales, 936 movimientos) |
| La 1.3.3 migra v6 → v7 | Las 27 obras y las 16 construcciones con 4790; `source_version` es `int` |
| Obra, reparación y construcción nuevas; obra a medias al apagar | 11/11 y 3/3 |
| 1.3.2 sobre la v7, hash falso y versión 4700 | Reproduce el fallo (12/12) |
| 1.3.3, hash falso y versión 4790 | Sigue bloqueando (8/8) |
| 1.3.3, hash falso y versión 4700 | La obra termina; la caseta se repara y se mejora (13/13) |

El primer intento de `base` no cuenta: la 1.3.2 arrancó sobre la base vacía y quitó del chunk las 28 mesas del mundo copiado (la trampa ya conocida de cambiar de base). Se volvió a copiar el mundo y se repitió desde `base`.

### 1.3.8: MySQL corta la conexión (2026-12-24)

Banco `E:\Dev\scratchpad\traders-qa` (Paper con la 1.3.8 de desarrollo) contra MariaDB en `traders-qa-maria`, base `rpgrollstructures`. Guion `scripts/qa138.js`, pasos `corte` y `obra`.

**Fallo reproducido con la 1.3.7:** tras un `KILL` de su conexión, ningún trabajo de la base vuelve a funcionar hasta reiniciar el servidor.

| Prueba con la 1.3.8 | Resultado |
|---|---|
| `KILL` de la conexión y pedir una mesa | Al segundo intento ya la entrega; el que pilla el corte puede fallar |
| `KILL` mientras nadie usa la base (12 s) | Entrega a la primera |
| Apagar MariaDB con una obra a 80 de 337 bloques | No entrega mesas y el servidor no se congela |
| Encenderla unos 10 s después | «Conexión con MySQL reabierta.»; la obra llega a `COMPLETED` (337 de 337) sin reiniciar |
| Registro de la obra | Una sola construcción; pedido, depositado y consumido coinciden con el libro de movimientos en los 11 materiales |

Durante el corte el registro repite «No se pudo guardar el progreso de la obra» y «N CONSUME de N no se apuntaron»: es lo esperado, se cobran con el siguiente avance. Pruebas del módulo: 584, sin fallos (`DatabaseOutageTest`, 3 de 4 en rojo antes del arreglo).

**Sin probar:** MySQL de Oracle con un corte real (comparte driver y código) y cortes de red en los que el servidor deja de contestar sin cerrar la conexión; ahí mandan los plazos de 5 s para conectar y 30 s para leer.
