# RPGRoll Utilities — Banco de QA

Cómo levantar el banco en Docker y repetir las pruebas de la fase 1. El banco de la tarea 13 vive en
`E:\Dev\scratchpad\utilities-qa-20261126` (scripts en `scripts/`, resultados en `resultados/` y `perf/`).

## Qué hace falta

- Docker Desktop y la imagen local `eclipse-temurin:25-jre`.
- Paper:
  - **26.3 build 262**, de la API oficial de PaperMC (`fill.papermc.io/v3/projects/paper/versions/26.3/builds/262`).
    Hay que comprobar el sha256 que da la API.
  - **26.1.2 build 74**, solo para la repetición en 26.1.
- Plugins:
  - RPGRoll-Lib 1.1.13 y el jar de desarrollo de Utilities (`./gradlew :utilities:jar -Prpgroll.dev=true`).
  - GriefPrevention 16.18.7.
  - WorldEdit y WorldGuard: 7.4.5 y 7.0.18 en 26.1.2; 7.4.6 y 7.0.21 en 26.3. WorldEdit 7.4.5 tumba Paper 26.3
    al arrancar (`NoCapablePlatformException`), y sin WorldEdit, WorldGuard no habilita.
- Node con mineflayer (`NODE_PATH=E:/Dev/SackitoNetwork/e2e/bot/node_modules`), Python 3 y un JDK en el equipo
  (para `TickTimes.java`).

## Montaje

1. Carpeta del servidor montada en `/data`.
   - El mundo va en un volumen de Docker (`/data/world`).
   - La carpeta del plugin también (`/data/plugins/RPGRoll-Utilities`).
   - La base SQLite **nunca** va en el montaje de Windows: en modo WAL no se lee bien a través de él.
2. Puertos, solo en 127.0.0.1:
   - 25645 → 25565 (juego);
   - 25646 → 25575 (RCON);
   - 25648 → 25648 (JMX).
3. Arranque con `sh /data/start.sh`, que lee `bench.env`:
   - `JAR=` el jar de Paper;
   - `EXTRA=` las opciones extra de la JVM.

   Lleva siempre `-Drpgroll.devmode=true`: el jar de desarrollo solo se salta la licencia con esa propiedad. Lleva
   también JMX sin autenticación en el puerto 25648, que el banco usa para medir cada tick.
4. `server.properties`:
   - `online-mode=false`, `level-type=minecraft:flat`, `difficulty=peaceful`, `spawn-protection=0`;
   - `pause-when-empty-seconds=-1`: si no, el servidor se pausa sin jugadores y la carga no tickea;
   - `enable-jmx-monitoring=true` y RCON con una clave aleatoria (`rcon.txt`).
5. `bukkit.yml`: `connection-throttle: -1`. GriefPrevention: `Spam.LoginCooldownSeconds: 0`. Sin esto, los bots
   que entran seguidos se quedan fuera.
6. `config.yml` de Utilities con `debug.test-devices: true`. Se copia al volumen con `docker cp` antes del primer
   arranque.
7. Jugadores de prueba:
   - `QaAdmin` es op;
   - `QaDueno`, `QaOtro` y `QaCarga01..30` no lo son. Op salta permisos y terrenos.

```
docker create --name utilities-qa -p 127.0.0.1:25645:25565 -p 127.0.0.1:25646:25575 -p 127.0.0.1:25648:25648 \
  -v "E:/Dev/scratchpad/utilities-qa-20261126/server:/data" -v utilities-qa-world:/data/world \
  -v utilities-qa-db:/data/plugins/RPGRoll-Utilities -w /data eclipse-temurin:25-jre sh /data/start.sh
```

## Pruebas

`node scripts/qa.js <paso>`. Cada paso deja `resultados/<paso>.json`.

| Paso | Qué cubre |
|---|---|
| `base` | 3.1–3.3: colocar, display, inspect; 64 piedras, `/stop` y arranque; romper, ítem ligado, volver a colocar. `BX=<n>` lo desplaza en x. |
| `caida` | 3.4: `-Drpgu.test.haltAfterJournal=true` mata la JVM tras el diario de la rotura. |
| `guardas`, `gp` | 3.5 pistones, TNT y tolvas; 3.6 ajeno y `/rpgu trust`; 3.7 terreno de GriefPrevention (`gp`, con pala de oro). |
| `we` | 3.8: `//set air`, recarga del chunk, `machine list` y `machine recover`. |
| `admin` | Botones del menú de admin: pausa, reanudar y eliminar con confirmación. |
| `guardado` | Guardado al cerrar el menú y al salir. Necesita `flush-seconds: 3600` en `storage.yml`. |
| `rollback` | Caída tras colocar un ítem ligado: re-ligadura con `getChunkAtAsync` sobre un chunk descargado. |
| `copia` | Dispositivo reclamado más un ítem ligado a la vez: `device.copy-rejected`. |
| `backup` | 3.9: `/rpgu backup`, `/rpgu restore <copia> confirm` y reinicio. |

Carga: `node scripts/carga.js forceload`, luego `colocar` (30 bots, 40 cada uno) y `contar`. Después, con el
servidor parado:

1. `python -I scripts/llenar.py <copia de data.db>`: 9 pilas distintas por dispositivo.
2. `docker cp` de la base de vuelta al volumen.

Medición: `node scripts/medir.js 300 <nombre>` (JMX, un dato por tick) y `python -I scripts/pico.py perf/<nombre>.csv`
para el pico del volcado.

## Trampas

- Mineflayer 4.39 solo habla 26.1.
  - En Paper 26.3, con ViaVersion y ViaBackwards 5.12.3, el bot entra, pero el servidor lo echa con el primer
    paquete de posición («Invalid move player packet received»).
  - Sin paquetes de posición no lo echa, pero el servidor rechaza todas las colocaciones, también las de bloques
    vanilla.
  - Por eso las pruebas con bots se hicieron en 26.1.2.
  - El ViaVersion 5.12.3-SNAPSHOT del banco de Structures no casa con ViaBackwards 5.12.3.
- RCON devuelve la respuesta antes de que lleguen las respuestas asíncronas: `backup`, `audit`, `machine list` y
  `spark`. Por RCON salen vacías. Hay que pedirlas desde un jugador (el admin).
- `execute if block` y el recuento de entidades solo valen con el chunk cargado. Hay que tener un jugador cerca o
  usar forceload.
- Un jugador de pie en el bloque impide colocar ahí. No hay que confundirlo con el rechazo de GriefPrevention.
- Para leer la base, copiar `data.db`, `-wal` y `-shm` con `docker cp`. Para escribirla, parar el servidor antes.
- MySQL no se prueba en este banco.

## Fase 2 (tarea 12): energía y materiales

Banco: el mismo `utilities-qa`, recreado el 2026-11-29 con volúmenes nuevos `utilities-qa-world-f2` (en
`/data/mundos`) y `utilities-qa-db-f2`. Los de la fase 1 se quedan sin borrar. Jar de desarrollo compilado el
2026-11-29 (`./gradlew :utilities:jar -Prpgroll.dev=true`, sha256 `81664159…d38a`). Plugins: GriefPrevention
16.18.7, RPGRoll-Lib 1.1.13 y Utilities; WorldEdit, WorldGuard y Via apartados en `plugins-fuera-f2/`.

Todo lo de bots se hizo en Paper 26.1.2-74. Después se guardó una copia de ese mundo y esa base
(`utilities-qa-world-f2-2612` y `utilities-qa-db-f2-2612`) y el mundo se subió a 26.3-262, donde se midió la carga
otra vez y queda encendido para la prueba en el cliente (`PRUEBA-CLIENTE-FASE2.md` en la carpeta del banco).

Scripts nuevos en `scripts/`: `lib2.js` (colocar por tipo, golpe de clic izquierdo, lectura de energía con
`/rpgu admin energy add 0` y `/rpgu admin network inspect`), `qa2.js` (pasos), `carga2.js` (carga y mediciones),
`confver.js`, `cliente.js`, `cruce6.js` y `llenar2.py`. Resultados en `resultados/f2-*.json`.

`NODE_PATH=E:/Dev/SackitoNetwork/e2e/bot/node_modules MSYS_NO_PATHCONV=1 node scripts/qa2.js <paso>`

| Paso | Qué cubre | Resultado |
|---|---|---|
| `red200` (+ `partida`) | Criterios 1 y 2: 200 cables de un dueño, dos celdas, dos estaciones y un panel. Reparto desde un almacén, prioridad del productor, rotura del cable del medio con clic izquierdo | 13/14 + 2/2 (ver nota) |
| `dueno` | Cable ajeno junto a una celda PRIVATE; PUBLIC en un lado y en los dos; TRUSTED sin confianza, en un sentido, mutua y `untrust` | 8/8 |
| `compresion`, `crafter` | Mayúsculas+clic en la mesa (576 → 64 x1 → 576), ida y vuelta de 9^5 y crafter con pulso de redstone | 5/5 |
| `persist` | Criterio 3: `/stop` y `docker kill`; estación en DRAIN con batería portátil rota o descargada justo antes de un `docker kill` | 6/6 |
| `medidor` | Clic derecho con el medidor en una celda y en un cable | 2/2 |
| `confver.js` | Con la carga puesta, la confianza une o separa 16 cables ajenos de un chunk de 256 | 3/3 |

Detalle:

- **1. Reparto.** Con todo a 0 y la celda S a 10 000 (de noche, el panel no produce), la foto de la red a 0,3 s da
  S 6 000, las dos estaciones 2 000 y 2 000 y la otra celda 0: partes iguales, un almacén no llena a otro y la suma
  es 10 000. De día, lo del panel va a las estaciones (240 y 240) y la celda vacía no recibe nada; con las estaciones
  llenas, el sobrante va a las celdas. En el juego todos los tipos tienen prioridad 0, así que la prioridad entre
  consumidores solo la cubren las pruebas unitarias (`EnergyDistributorTest`); aquí se ve el orden productor →
  consumidor → almacén.
- **2. Partición.** Al romper el cable 100 de 200 de un golpe (clic izquierdo de un bot en supervivencia, sin pico),
  la barrera desaparece, se borra la fila y cae un ítem de cable. La mitad mayor conserva el id de la red con sus 3
  dispositivos, la otra es una red nueva con 2 y una tercera red aparte no cambia de id. Después solo recibe la
  estación de la mitad con la celda (C1 6 360, C2 0 y 0 dos segundos después).
- **Dueños.** El cable de QaOtro junto a la celda PRIVATE de QaDueno no la une (la celda no tiene red, 10 000 y 0).
  PUBLIC solo en la celda, tampoco. PUBLIC en la celda y en el cable ajeno, sí: dos fotos seguidas dan 7 000 + 7 000
  y 4 000 + 10 000 (la suma no cambia). Con las dos piezas en TRUSTED: sin confianza no se unen, con confianza en un
  solo sentido tampoco, con confianza mutua sí, y tras `/rpgu untrust` el ciclo siguiente ya no mueve nada (8 000 y 0
  tres segundos después).
- **Compresión.** 9 pilas de 64 en la mesa y mayúsculas+clic dan 64 x1 y 0 bloques; 64 x1 dan 576. La ida y vuelta
  de 9^5 baja de 1 x5 a 9 bloques (con 8 de cada nivel por el camino) y sube otra vez a 1 x5, con 59 049 bloques
  equivalentes en cada uno de los 10 pasos. En el crafter, 2 bloques por casilla y dos pulsos dan 2 x1 en el cofre de
  debajo, y 1 x1 da 9 bloques sin componentes. El crafter no tiene mayúsculas+clic: se probó por pulsos.
- **3. Persistencia.** Una celda a 7 777 sigue a 7 777 tras `/stop` y arranque. Con 5 555 volcados y 1 111 sin
  volcar, `docker kill` vuelve a 5 555: se pierde lo de menos de 30 s, nada más. Estación en DRAIN con una batería
  portátil de 10 000 ya volcada: tras romperla y `docker kill` 1 s después, la fila (en forma de ítem) tiene 10 000 y
  la batería 0 (suma 10 000). Lo mismo con la descarga del chunk en vez de la rotura (suma 10 000). Antes del arreglo
  I1 esa suma habría sido 20 000. La batería ya estaba vacía al guardar, así que esta prueba no mira un drenaje a
  medias.
- **Medidor.** En la celda: «Celda de energía: 10,000 / 10,000 RE (Almacén)» y la línea de su red; en un cable, la red.

Nota sobre `red200`: el primer pase dio 3 fallos y todos eran del script. Un cable no se colocó, porque el bot falló
al poner, así que hubo dos redes; ahora `put` reintenta. El orden en que el admin ponía las energías también
falseaba dos cuentas: la celda iba antes que las estaciones, y la celda con lo del panel cubría a la estación de su
mitad. En la segunda pasada salieron 13 de 14: la última seguía con el orden malo y dio C2=280, que son justo los
280 RE que la celda tenía del panel. Se repitió en `partida` con la celda vaciada antes que C2 y pasó (2/2). Esa
repetición usa la red ya partida, no una recién montada. Los resultados de la primera pasada se sobrescribieron.

Nota sobre `compresion`: `f2-compresion.json` conserva un fallo del crafter al comprimir. Era del script, que leía un
texto recortado por RCON: ya salían 2 ítems, pero no se veía su id. Se repitió en `crafter`, que pide `item_model` y la
cantidad aparte, y pasó (2/2).

Nota sobre F1: es el único FAIL de los 40 (F2 salió después), y no tiene archivo en `resultados/`. Se vio con `scripts/clidebug2.js`, cuya
salida no se guardó. Abrir el menú de pie es lo esperado; el fallo es que tampoco se podía colocar agachado.

Alcance en 26.3: en la fase 2 solo se midió la carga, por RCON. Las pruebas de funcionamiento son de 26.1.2, porque
los bots no entran en 26.3.

### Carga y mediciones

Carga de referencia (§9): los 1200 `debug_buffer` de la fase 1 (30 bots, 40 cada uno, inventarios llenos con
`llenar2.py`, que toma las pilas de la base de la fase 1) más 20 redes de 100 nodos (`QaRed01..20`: 94 cables, 2
paneles, 2 celdas y 2 estaciones cada una; `node scripts/carga2.js redes`) y un chunk con 256 cables de QaCable más
16 cables de QaOtro en el borde (`cables256`). En total: 1200 + 137 dispositivos con energía (con los de las pruebas)
y 2559 cables, en 229 chunks forzados. Resultados en `perf/fase2.md`.

- `node scripts/medir.js 300 <nombre>`: MSPT por JMX, como en la fase 1.
- `node scripts/carga2.js i3 <nombre> <x> <z>`: 8 ciclos de quitar y poner el forceload del chunk y esperar a que se
  vayan y vuelvan los displays. Con `ENT=marker` y un marcador sirve de control en un chunk vacío.
- `node scripts/carga2.js confianza <nombre>`: 10 cambios de confianza, uno cada 4 s. Con `CMD="/rpgu help"`, control.

### Fallos

- **F1 · No se puede colocar nada contra la cara de un dispositivo.** Un clic derecho sobre un cable (o sobre
  cualquier dispositivo) abre su menú y no coloca el bloque de la mano. Con el bot pasa también agachado.
  Reproducción: poner un cable en el suelo y, con otro cable o con piedra en la mano, hacer clic derecho en su cara
  de arriba o en una lateral (`scripts/clidebug2.js`). Las cuatro pruebas abren `generic_9x1` y no colocan nada. En
  el código, `DeviceListener.onInteract` cancela todo `RIGHT_CLICK_BLOCK` sobre un dispositivo sin mirar si el
  jugador va agachado. Efecto: una columna de cables o un cruce en alto solo se monta apoyando en otro bloque (así se
  hizo el cruce de 6 de la zona de cliente, `cruce6.js`). Sin confirmar que mineflayer mande bien el agacharse: queda
  pendiente de cliente.
  **Corregido en el código el 2026-11-30**, después del banco: agachado y con un bloque en la mano, `onInteract` deja
  pasar el clic y el juego coloca el bloque. Solo con bloques: un hacha, un panal o una brújula actuarían sobre el
  bloque portador, así que con ellos se sigue abriendo el menú. Lo cubre
  `DeviceListenerTest.sneakingWithABlockPlacesInsteadOfOpeningTheMenu`. El jar del banco lleva el arreglo desde el
  2026-11-30. **Probado en el cliente ese día (26.3), PASS:** ver «Prueba en el cliente».
- **F2 · Un generador encendido muestra el modelo apagado.** Salió el 2026-11-30, al revisar la zona de cliente, después
  de las 40 comprobaciones. Reproducción: con la zona cargada, leer el `item_model` del display de los generadores de
  z = 511. En la base, el de carbón está en ON, su `burn` baja y el acumulador sube, pero los displays siguen con el
  modelo base (`gen_coal`, `solar_panel`…) en tres muestras tomadas en unos 40 s. Causa: nadie llamaba a
  `DeviceDisplays.update()`, ni siquiera en la fase 1, y `ResourcePackTest` solo comprueba que los modelos existan.
  **Corregido en el código el 2026-11-30:** un cambio de estado redibuja el modelo, como mucho una vez por tick, y al
  cargar el chunk, o si falla una rotura, se corrige el que quedó viejo. Lo cubren `stateChangeRedrawsTheModelOncePerTick`,
  `pendingModelRedrawSkipsUnloadedAndBreakingDevices`, `loadingAChunkRefreshesOnlyTypesWithStateModels`,
  `failedBreakRedrawsTheModelItSkipped` y `failedPlainBreakRedrawsTheModelItSkipped`. Comprobado el
  2026-11-30 por RCON en 26.3 con el jar nuevo. Al cargar la zona, los generadores de carbón y biomasa y el panel,
  que estaban en ON, pasaron a `_on`; el de lava (sin combustible) y los apagados siguieron con el modelo base. Sin
  descargar la zona, el panel pasó a `solar_panel` de noche y volvió a `solar_panel_on` de día. **Probado en el cliente ese
  día, PASS:** ver «Prueba en el cliente». Las cargas medidas son anteriores: el coste con muchos generadores está sin
  medir.
- **F3 · Las máquinas, las baterías y la estación salen casi negras a pleno día.** Salió el 2026-11-30 en el cliente
  real; por RCON y con bots no se ve. Solo se veía lo que brilla; los cables, bien. Causa: un display toma la luz de su
  posición, que está dentro del portador. Los portadores eran opacos (piedra, cuarzo, hierro, oro, esmeralda…) y ahí la
  luz es 0; la barrera de los cables la deja pasar. Comprobado sin tocar el código: con `brightness` puesto a mano en un
  display, el modelo sale bien (se quitó después). En una comparación aparte, el mismo modelo sale negro sobre
  `blackstone` y `emerald_block` y bien sobre `waxed_copper_grate`. Techado y con antorcha, sobre la rejilla toma la luz
  de la antorcha. La rejilla no asoma, tampoco por el vidrio del T3. No se fija el brillo: las máquinas brillarían en
  las cuevas o no tomarían la luz de las antorchas.
  **Corregido en el código el 2026-11-30:** `DeviceType.carrier()` vale por defecto `WAXED_COPPER_GRATE` y solo lo
  cambian los cables (y `debug_buffer`, de diagnóstico). Dos consecuencias, también cubiertas:
  - La mano secundaria ya no actúa sobre un dispositivo, porque un hacha ahí le quitaría la cera al portador y la
    reconciliación lo daría por roto (`DeviceListenerTest.offHandToolCannotChangeTheCarrier`).
  - El menú de admin usa el modelo de cada tipo como icono, porque el portador ya no los distingue (sin prueba).

  Lo cubren `BatteryTypeTest`, `GeneratorsTest` y `ChargingStationTest`. El jar del banco
  lo lleva desde el 2026-11-30. **Visto en el cliente ese día, PASS:** ver «Segunda pasada». Las piezas colocadas con un
  jar anterior quedarían rotas al cargar: en el banco, sus portadores se cambiaron antes con `scripts/rejilla.js`.
- **F4 · Nombres y descripciones en cursiva** (estético), en los ítems y en los menús. El juego pone la cursiva si no se
  quita, y los otros módulos la quitan. **Corregido en el código el 2026-11-30** en un solo sitio, el `LangManager` del
  plugin. Sin prueba unitaria. **Visto en el cliente ese día, PASS:** ver «Segunda pasada».
- **F5 · Efectos de la rejilla de F3.** Salieron el 2026-11-30 en la revisión del código de F3 y F4, después de la
  segunda pasada en el cliente. El panel y el agua se comprobaron en el banco (26.3, jar de F1 a F4) con `setblock`; lo
  demás, leyendo el código. Todo se dejó como estaba. **Corregido en el código el 2026-11-30. El jar del banco lo
  lleva desde ese día (sha256 5cfa400c…c4d4) y se comprobó en 26.3, PASS:** ver «Tercera pasada».
  - Un panel solar con otra rejilla encima recibía sol: al cambiar la piedra por una rejilla se encendía. Se podían
    apilar paneles y todos producían. Ahora mira toda la columna, también con huecos. Cuenta también una rejilla de
    cobre encerada decorativa (`solarPanelUnderAnotherCarrierGetsNoSun`).
  - Un dispensador con un cubo de agua inundaba la rejilla. Se cancela con cualquier cubo lleno, también los de peces;
    el vacío puede sacar el agua (`dispenserCannotWaterlogACarrier`). El agua de al lado no la inunda, ni con una fuente
    ni con dos. Colocar una pieza dentro del agua no se probó.
  - Un ítem creado con el portador anterior dejaba su bloque puesto y devolvía un ítem nuevo, así que duplicaba el
    bloque. Ahora se pone el portador correcto al colocarlo (`itemWithAnOldCarrierIsNormalizedInsteadOfDuplicated`).
  - Los nombres de la lista de confianza salían en cursiva. Es un resto de F4, sin prueba unitaria. En la
    tercera pasada salieron sin cursiva, pero en morado (el color de Minecraft para las descripciones sin color). Ahora
    van en blanco; ese cambio es posterior al jar del banco y no se ha visto.
- Al recibir los 36 primeros ítems saltó el logro de vanilla «La Edad de Piedra». Es probable que fuera por el generador
  de lava, que era `BLACKSTONE`; con F3 deja de serlo. No se aisló el ítem que lo dio. Los comprimidos siguen siendo
  ítems de su bloque base.
- No hay más fallos del plugin conocidos. Las cifras de I3 y de confianza están en `perf/fase2.md`: no pasan de un tick
  (~12 ms), pero son picos que un jugador puede provocar a voluntad.

### Prueba en el cliente (2026-11-30)

Hecha por Claude con el cliente Java 26.3 de Sack en Paper 26.3-262, con el jar de F1 y F2 y `utilities-pack.zip`. Sin
errores de Utilities al cargar el paquete ni en el log del servidor. Capturas en `resultados/f2-cliente/` del banco.

| Qué | Resultado |
|---|---|
| Brazos N/S y E/O, cruce de 3 (T2) y de 6 (T3) | PASS |
| Vidrio translúcido del cable T3, y brillo de su núcleo de noche | PASS |
| Luz de los modelos de máquinas, baterías y estación | **FAIL (F3)**; corregido, PASS en la segunda pasada |
| Arte de los 12 modelos, encendidos y apagados | PASS, visto en displays de muestra sobre la rejilla; las piezas reales, en la segunda pasada |
| Animaciones de carbón, lava, biomasa, celda, acumulador y estación (muestras); `crystal_energy` y `processor_advanced` (ítems) | PASS |
| F2 en vivo: panel de noche y de día; carbón al llenar y vaciar la red | PASS |
| F1: de pie abre el menú; agachado coloca piedra contra un cable y una máquina, y un cable contra otro; hacha agachado abre el menú | PASS |
| Romper un cable de un golpe: suelta el ítem y el vecino quita el brazo | PASS |
| Menús en español del generador, el cable y la estación (cambio de modo) y apertura del de acceso | PASS, salvo la cursiva (F4; corregida, ver la segunda pasada) |
| Ítems en el inventario: dispositivos, materiales, batería, medidor y comprimidos x1–x5. En la mano: acumulador, piedra comprimida x1, cable T1 y medidor | PASS |
| Medidor y `/rpgu admin network inspect` | PASS |

Sin probar en el cliente:
- Meter combustible con Mayús+clic: la herramienta no se lo hace llegar al juego. El clic normal no mete ítems, porque
  el inventario del jugador se bloquea con el menú abierto (ya estaba anotado como pendiente de venta). Por eso los
  generadores de lava y biomasa no se vieron cambiar de estado en vivo.
- Las animaciones del panel solar, del cable T3 y de los demás materiales animados.
- Cambiar el acceso, un jugador sin acceso y las interfaces en inglés y portugués.
- Después de F3: si sigue saltando el logro «La Edad de Piedra», y el coste (las cargas medidas son anteriores).
- Después de F4: los demás menús (la cursiva se quita en un solo sitio para todos).

#### Segunda pasada: F3 y F4 (2026-11-30)

Mismo cliente y servidor, con el jar dev de F1 a F4 (sha256 904a53f1…c960). Antes del cambio de jar, `rejilla.js` puso la
rejilla en las máquinas, baterías y estaciones ya colocadas. Solo quedó rota una estación, la de (2000, -60, 1000). Ya no
tenía bloque ni display antes del cambio; la causa no se confirmó (puede ser un resto de la prueba de `docker kill`).
Arranque limpio y sin errores en el log.

| Qué | Resultado |
|---|---|
| F3: máquinas, estación, acumuladores y baterías reales de la zona, iluminados y con el arte aprobado | PASS |
| F3: colocar un generador de lava en supervivencia (sale iluminado) y romperlo con un pico de hierro: suelta un ítem y no queda bloque ni display | PASS |
| F3: de pie, con un hacha en la mano secundaria y la principal vacía: abre el menú y la rejilla sigue encerada (RCON) | PASS |
| F4: menú del generador de lava (título e información) | PASS, sin cursiva |
| F4: nombre de 5 ítems (generador de lava, batería portátil, adoquín comprimido x3, cristal de energía y medidor) y línea de carga de los dos primeros | PASS, sin cursiva |
| Menú de admin: buscar por dueño, pasar de página e icono propio de las 8 máquinas, baterías y estación y de los cables T1–T3; texto de un cable sin cursiva | PASS |

#### Tercera pasada: F5 (2026-11-30)

Paper 26.3-262, jar dev de F1 a F5. Arranque limpio, sin errores en el log y sin más piezas rotas. Los dos primeros, por
RCON; los demás, con el cliente y RCON. Todo se limpió después.

| Qué | Resultado |
|---|---|
| Panel solar real: con vidrio o sin nada encima produce; con una rejilla justo encima o con un hueco en medio, no | PASS |
| Dispensador con cubo de agua contra una celda real: no la inunda y conserva el cubo. Control: sí inunda una rejilla suelta | PASS |
| Colocar un `iron_block` con los datos de una celda actual (imita el ítem viejo): queda en rejilla, activa en la base y con su modelo, y no vuelve ningún ítem. Al romperla suelta uno | PASS |
| Nombre de la lista de confianza, sin cursiva | PASS; el color blanco, sin ver |

Sin probar: un ítem viejo ligado a un dispositivo ya roto (usa el mismo `place`), los cubos con peces y los soltadores.

### Trampas nuevas

- **Paper retrasa la descarga.** «execute if loaded» da falso enseguida, pero las entidades y los dispositivos siguen
  ahí mientras el chunk tenga al lado otro forzado: el vecino lo mantiene a nivel de borde. Para medir la descarga hay
  que quitar también el forceload de los vecinos y esperar a que se vayan los displays.
- **Git Bash convierte rutas.** `CMD="/rpgu help"` llegó como «C:/Program Files/Git/rpgu help», un mensaje de chat, y
  GriefPrevention baneó al bot por spam. Hay que poner `MSYS_NO_PATHCONV=1` y, si pasa, `pardon <bot>`.
- **No se coloca contra un dispositivo** de pie, ni agachado con un jar anterior a F1: para montar en alto, hay que poner un bloque de apoyo y quitarlo
  después.
- **La subida a 26.3 cambia las reglas de juego.** `doDaylightCycle` pasa a llamarse `advance_time` y vuelve a true
  (y el tiempo se avanza). Tras subir: `gamerule advance_time false`, `time set 6000`, `weather clear` y
  `gamerule advance_weather false`.
- Las lecturas de energía de la base van hasta 30 s atrasadas. Las de las pruebas se hacen en vivo con los comandos de
  admin.
- Los cambios de energía del admin con la red en marcha falsean las sumas. Hay que poner antes los receptores y la
  fuente la última, o comparar dos fotos de la red.

## Fase 3 (tarea 8): recetas y mesas

Banco: `utilities-qa-f3`, un contenedor nuevo con la misma carpeta `server/` y los mismos puertos que `utilities-qa`, y
volúmenes nuevos `utilities-qa-world-f3` y `utilities-qa-db-f3`, copiados de los de la fase 2 en 26.1.2. Los dos
contenedores no pueden estar encendidos a la vez. `utilities-qa` y sus volúmenes se quedan parados y sin borrar. Jars de
desarrollo compilados el 2026-12-01 con permiso de Sack: Utilities (sha256 `2865d3b4…0e59`) y RPGRoll-Recipes 1.1.9
(`e4d55908…883e`). Antes de cargar nada con el jar nuevo, `scripts/rejilla3.js` cambió los 149 portadores opacos que
quedaban por la rejilla de cobre encerada.

Pruebas con bots en Paper 26.1.2-74 y después, con el mundo subido a 26.3-262, por RCON y en el cliente de Sack. Scripts
en `scripts/` (`qa3*.js`, `plan3.js`, `pausa3.js`, `zona3.js`, `verif3.js`); resultados en `resultados/f3-*`. El
informe completo está en el registro de la fase (`task-8-bench-report.md`) y lo que hay que saber para volver al banco,
en `CONTINUAR.md` de la carpeta del banco.

| Prueba | Resultado |
|---|---|
| A1 primera mesa en la mesa vanilla | PASS: gasta exactamente lo de la receta; con un comprimido o una piedra con nuestro id no sale nada |
| A2 cadena desde ítems vanilla hasta la T3 | PASS: 393 ítems vanilla y 69 000 RE (cifras en `BALANCE.md`) |
| A3 las 45 recetas con clic y con Mayús+clic | PASS: ítems y RE exactos, y paradas exactas por ingredientes, RE y espacio |
| A4 inventario lleno, mesa sin RE, dos jugadores y mesa rota con el menú abierto | PASS (4.º intento; los anteriores fallaron por el script) |
| A5 ingredientes parecidos (11 variantes) | PASS: ninguno se gasta; los controles vanilla sí |
| A6 romper y recolocar una T2 y una T3 con RE | PASS: misma fila y la misma RE |
| A7 dos baterías con Mayús+clic | PASS: UUID distintos, también tras reiniciar |
| A8 menús: búsqueda, Esc, salir, morir y teletransporte | PASS (25/25). Tras un `/tp` en el mismo mundo la mesa seguía abierta y fabricaba de lejos: arreglado después (ver «Cliente») |
| A9 visor básico | PASS (18/18). Sin probar el doble clic en las entradas que navegan |
| A10 permisos sin op | PASS (17/17). El Crafter comprime aunque el permiso esté negado (no tiene jugador; decisión 7 del plan) |
| A11 `recipe validate`, ciclo, YAML roto y `/rpgu reload` | PASS: se conservan las recetas anteriores y un menú abierto no fabrica la receta cambiada |
| A12 `lang/` y `materials.yml` de la fase 2 | PASS. Con un `es.yml` editado, 3 textos que cambiaron quedan tapados por el viejo |
| A13 idioma y libro de recetas | PASS |
| B1 `/bukkit:reload confirm` con 6 menús abiertos y carbón en el cursor | PASS: los menús de Utilities se cierran y nadie saca iconos en 392 clics |
| B2 desactivar solo Utilities | SIN PROBAR: PlugMan no está autorizado |
| B3 `stop` con menús y cursor | PASS |
| B4 dos `/minecraft:reload` | PASS: la primera mesa, la compresión y la guardia siguen; nadie pierde recetas del libro |
| C1–C5 con RPGRoll-Recipes | PASS: 106 fuentes en 26.1.2 y 26.3, compresión sin pasos repetidos, su visor o el básico según el permiso, cambios tras `/rpgu reload` y una batería que no cambia al mirarla |
| C6 desactivar RPGRoll-Recipes en marcha | SIN PROBAR: hace falta un gestor de plugins |
| C7 B1 con el visor de RPGRoll-Recipes abierto | **FAIL de RPGRoll-Recipes 1.1.9**: su visor no se cierra y se sacan iconos que valen como ingredientes. Causa: su `onDisable` no cierra menús. Utilities no está afectado |
| D1 carga de referencia | Ver abajo |
| D2 clics rápidos en la T3 (1 y 4 bots, 10 y 20 clics/s) | PASS: 9 088 fabricaciones exactas; peor tick con clics, 25,5 ms |
| E 26.3 por RCON | PASS: arranque, validate, recargas, 106 fuentes y 3 892 dispositivos bien |

**Carga (D1, 1 287 activos, 300 s, sin RPGRoll-Recipes).** En 26.1.2, con el PC tranquilo: media 2,631 ms, p95 3,885 y
máximo 61,0, frente a 2,444, 3,277 y 47,5 de la fase 2 (+8 % de media, una sola muestra). Las mediciones de la tarde y
la de 26.3 se hicieron con el PC cargado y no sirven para comparar: 26.3 queda por medir.

**`/minecraft:reload`** bloquea el hilo principal 1,41–1,47 s en 26.1.2 con el PC tranquilo. La parte de Utilities no se
pudo separar del resto.

### Cliente (2026-12-01 y 2026-12-02)

Cliente Java 26.3 de Sack, con su permiso, hecho con computer-use. Resultados y capturas en
`resultados/f3-cliente/RESULTADO.md` de la carpeta del banco.

- **Primera pasada (2026-12-01):** PASS en las tres mesas colocadas, en la mano y en el inventario; el vidrio, la
  animación y la luz de la T3; los textos sin cursiva; los huecos vacíos de la rejilla; la primera mesa; la compresión;
  fabricar en la T1 y en la T2 con RE; romper y recolocar con RE; la búsqueda; y el visor de RPGRoll-Recipes y el
  básico. Hallazgos: una piedra encima tapa la parte alta de las mesas (lo decide Sack), RPGRoll-Recipes enseña las
  mesas sin su modelo, y tras `/tp` la mesa seguía abierta.
- **Arreglos tras la primera pasada:** con un clic a más de 8 bloques, en otro mundo o muerto, la mesa y el menú de un
  dispositivo se cierran con «Estás demasiado lejos del dispositivo.» y el menú de acceso se cierra solo. Además, los
  siete menús de Utilities tienen fondo dibujado (`ARCHITECTURE.md`, «Bloques y modelos»); Sack aprobó el diseño el
  2026-12-02.
- **Segunda pasada (2026-12-02),** con un jar de desarrollo nuevo (sha256 `4afebc65…45d8`) y
  `menus.pack: "rpgroll_utilities:menus"` en el banco, que no tiene SackResourcePack: PASS en el cierre por `/tp` de la
  mesa y de la estación de carga, y en los fondos de la mesa, el menú principal, la administración, el acceso y un
  dispositivo de dos filas.
- **Sin ver en el cliente:** Mayús+clic, porque la herramienta manda el clic sin la tecla (lo cubren los bots); el menú
  de confirmar, que se abre con Mayús+clic; el fondo del visor básico, porque con op se abre RPGRoll-Recipes; y el
  parpadeo de dos mesas iguales juntas en movimiento continuo.
- **Observado:** dos veces el primer clic en la sección de administración dejó el icono en el cursor del cliente sin
  abrir nada. Era solo del cliente: el servidor no dio ningún ítem. Al repetir abrió bien.

### Trampas nuevas de la fase 3

- **Un SIGTERM de Docker no apaga los plugins.** Paper guarda el mundo, pero Utilities no hace su volcado final. Para
  parar el banco, `stop` por RCON.
- **Las claves de compresión de la fase 2** que los jugadores tengan en el libro dan una línea ERROR de vanilla al
  entrar; el juego las borra.
- **`menus.pack: auto` sin SackResourcePack** deja los menús sin fondo. En el banco hay que poner el prefijo a mano.
- **El clic con Mayús de computer-use** llega como clic simple: en la lista de administración teletransporta al
  dispositivo.
- **La RCON recorta las respuestas largas;** los controles que leen listas deben pedir menos datos.

## Fase 4A (tarea 8): las cinco primeras máquinas

Banco nuevo: contenedor `utilities-qa-f4` en `E:\Dev\scratchpad\utilities-qa-f4-20261202`, con carpeta, puertos y volúmenes
propios (`utilities-qa-world-f4` y `utilities-qa-db-f4`, copias de los de la fase 2). Puertos en 127.0.0.1: 25655 juego,
25656 RCON, 25658 JMX y 25657 el paquete de recursos. Los bancos de las fases 1 a 3 no se tocaron. Cómo volver, en su
`CONTINUAR.md`.

Jars de desarrollo compilados con permiso de Sack. Los primeros, del 2026-12-02: Utilities `3aede62c…4312` y
Utilities-Machines `330324d3…1d31`. Los segundos, del mismo día y ya con los arreglos de la revisión final: `c635dd17…841a`
y `1bf3dc43…9a1d`. Pruebas con bots en Paper 26.1.2-74 (`scripts/qa4*.js`; resultados en `resultados/f4-*`, y los de los
primeros jars en `resultados/jar1`).

| Prueba | Resultado |
|---|---|
| `fabricar`: las cinco máquinas y las tres mejoras, en sus mesas | PASS (11/11): un ítem y 0, 1 000 o 10 000 RE exactos. Una mesa no enseña recetas de un nivel superior. Con los primeros jars |
| `operar`: ítems, RE y duración en las cinco, con y sin mejoras | PASS (33/33): cifras de `BALANCE.md`, y el menú enseña las mismas |
| `limites`: salida llena, sin energía, rota al 60 % y recolocada, ítems que no valen | PASS (21/21): nunca se gasta de más, la operación sigue donde estaba y la máquina rota conserva contenido, mejoras, energía y progreso |
| `dos`: dos jugadores en el mismo menú, y rota con otro dentro | PASS (5/5): 12 rondas a la vez cuadran y los 64 minerales salen una sola vez. Un extraño no entra en una privada |
| `cadena`: trituradora → horno pegados | PASS (7/7): 64 minerales dan 128 lingotes, también a ambos lados de un borde de chunk. Con las caras de fábrica no se mueve nada, y una cara cerrada no deja entrar |
| `duenos`: dos dueños | PASS (4/4): solo se pasan ítems con confianza en los dos sentidos |
| `anillo` y `descarga`: un circuito que no para, y sus chunks descargados y vueltos a cargar | PASS (3/3 y 4/4): la suma de mineral × 2 + polvo + lingotes no cambia |
| `caidas`: diez `docker kill` con todo en marcha, dos justo tras cerrar un menú | PASS dos veces, con los dos juegos de jars: entre máquinas no se duplica ni se pierde nada (ver abajo) |
| `config`: `machines.yml` roto, con ganancia y con valores malos; `/rpgu reload`, `/minecraft:reload` y `/bukkit:reload confirm` | PASS: cada fallo se dice con su archivo y su receta, y las recetas anteriores siguen. Con los primeros jars |
| `sin`: arrancar sin Utilities-Machines y volver a ponerlo | PASS (9/9): la base arranca sola y el contenido sigue en la base (ver abajo) |
| `recetario`: RPGRoll-Recipes 1.1.9 | PASS: 172 recetas, también tras `/rpgu reload`. Con los primeros jars |
| Carga de 100 máquinas | PASS: +0,22 ms de media procesando y +0,5 ms llenas (`perf/fase4.md`) |
| 26.3-262 por RCON, con el mundo subido | PASS: arranque limpio, 20 tipos, contenido intacto, recetas en orden tras `/minecraft:reload` y los dos packs fusionados por SackResourcePack sin conflictos |

**Caídas.** La cuenta es exacta entre máquinas. El inventario del jugador lo guarda Paper aparte, así que tras
una caída vuelve a su último guardado: lo que metió desde entonces está en la máquina y también en su inventario (16
minerales de 16 en la prueba, que guarda al jugador justo antes de meterlos), y lo que sacó se pierde (12 lingotes). Es el
riesgo aceptado en `SECURITY.md` desde la fase 3, no algo nuevo de las máquinas.

**Sin la expansión.** Una máquina colocada es entonces una rejilla de cobre normal, y quien la pica se lleva la rejilla. Al
volver la expansión, esa fila queda rota con su contenido y `/rpgu machine recover <id>` se la da al administrador que lo
pide. Comprobado con 64 minerales dentro.

**Observado, sin ser fallos.**
- Con el menú de un dispositivo abierto, el inventario propio solo admite Mayús+clic (desde la fase 1): no se puede partir
  una pila sin cerrarlo.
- La cara cambia en orden Entrada, Salida y Cerrada. Al cerrarla se pasa un momento por Salida, y la máquina puede empujar
  algo al vecino.
- Con `/bukkit:reload confirm` y jugadores dentro, Paper lanzó una vez una `ConcurrentModificationException` suya al mandar
  los comandos. No pasa por ningún plugin nuestro.

### Cliente (2026-12-03)

Cliente Java 26.3 de Sack, con su permiso, hecho con computer-use contra el banco en 26.3-262 con los segundos jars.
Resultados y capturas en `resultados/f4-cliente/RESULTADO.md` de la carpeta del banco.

- **PASS:** el paquete fusionado de SackResourcePack se descarga al entrar; las cinco máquinas apagadas tienen su modelo, y
  el horno y la trituradora del anillo, el encendido; los menús de máquina y de caras tienen el fondo aprobado; la
  información muestra tipo, nivel, posición y energía; la cara cambia entre Entrada, Salida y Cerrada; el progreso
  avanza en vivo con «A la vez» y el consumo por tick; «Parada: Sin materia prima»; las mejoras tienen su icono, se cogen
  con el cursor y, dejadas sobre una entrada, van solas a una ranura de mejora; una prensa colocada a mano se ve en el
  suelo y en la mano, y al romperla no deja restos.
- **Sin ver en el cliente:** Mayús+clic, porque la herramienta no le hace llegar la tecla al juego (lo cubren los bots).
  Por eso tampoco se montó una cadena desde cero ni se vieron encendidas la fundidora, la compactadora y la prensa.

**Sin probar.** MariaDB. Los bots en 26.3, que no pueden entrar.
Quitar la expansión en marcha, sin reiniciar, porque hace falta un gestor de plugins.

### Trampas nuevas de la fase 4A

- **`forceload remove all`** suelta también la carga de referencia. `scripts/forzar4.js` vuelve a forzar el chunk de cada
  dispositivo.
- **Un paso deja restos para el siguiente.** `cadena` vacía su pareja antes de empezar, y `sin` usa un sitio propio.
- **El bot no siempre recoge el ítem de una máquina rota** aunque el plugin lo suelte al momento: usar `recoger` de `lib4.js`.
- **Para romper `machines.yml` en una prueba**, cambiar la línea `machines:`; la primera aparición de ese texto es un
  comentario.
- **El límite de 16 dispositivos por chunk** no deja montar las 100 máquinas: se subió en el banco y se restauró después.
- **Los jars de `build/libs` los regenera `test`** sin el modo de desarrollo: al banco, solo los recién compilados con
  `-Prpgroll.dev=true`.

## Fase 4B-1 (tarea 8): bloques en YAML

Banco propio `utilities-qa-f4b` (carpeta `E:\Dev\scratchpad\utilities-qa-f4b-20261203`; puertos 25665 juego, 25666 RCON,
25667 paquete y 25668 JMX), con copias de los volúmenes `utilities-qa-world-f4-2612` y `utilities-qa-db-f4-2612`: el mundo
de la 4A en Paper 26.1.2-74, con sus 100 máquinas, el anillo y la cadena. El banco de la 4A (`utilities-qa-f4`, 26.3) no se
tocó. Jars de desarrollo del 2026-12-03 (Machines `d4b89a05…`; Utilities `72fb7eaf…`, con el arreglo de `recover` y el de
`GainCheck`). Pasos: `NODE_PATH=E:/Dev/SackitoNetwork/e2e/bot/node_modules node scripts/qa4.js <paso>`; los de la 4B-1
están en `scripts/qa4b1.js`.

| Paso | Resultado |
|---|---|
| Arranque | PASS: aparecen `blocks/` con los cinco archivos y `.copied`, y `config.yml` y `recipes.yml`; el `machines.yml` viejo se queda sin leer. `/rpgu blocks validate` y `/rpgu recipe validate`: «Todo en orden (20 tipos)» |
| `anillo`: las máquinas colocadas en la 4A | PASS: el anillo y la cadena siguen sumando 128 con su contenido |
| `recetario` | PASS: RPGRoll-Recipes enseña 172 recetas de RPGRoll-Utilities, también tras `/rpgu reload` |
| `operar`: las cinco con 0 a 4 mejoras | PASS 33/33: los mismos ítems, tiempos y RE que en la 4A |
| `editar`: nombre, `amount` y `ticks` de la trituradora con `/rpgu reload` | PASS 5/5: 3 polvos, 60 ticks (34 RE/t, 2 040 RE) y el nombre nuevo en el ítem, sin reiniciar |
| `reinicio`: `tier: 3` e `inputs: 2` con mineral en la tercera entrada | PASS 13/13 (uno corregido en el guion): `/rpgu reload` avisa «crusher: … al reiniciar» y no lo aplica; al reiniciar, búfer T3, la tercera ranura escondida y sin procesar, su mineral sigue en la base y el log lo avisa (51 trituradoras: las 50 de la prueba de 100 también tenían mineral ahí). Al volver las entradas, vuelve. Bajadas otra vez, `/rpgu machine recover` da el mineral y la máquina sigue en su sitio; se quita de la base y un segundo `recover` no da nada |
| `nuevo`: `crusher_mk2.yml` copiado de `crusher.yml` | PASS 6/6: 21 tipos sin problemas, se da y se coloca, modelo `machine_generic` y en marcha `machine_generic_on`, menú con `menus/machine_generic` (con `menus.pack: auto`; la copia lo traía vacío y ningún menú tenía fondo), y procesa con sus recetas (4 polvos, 40 RE/t) |
| `borrar`: `compactor.yml` | PASS 8/8: no vuelve tras dos reinicios ni con el jar copiado otra vez; la compactadora no abre menú, `recover` dice «tipo desconocido» (como sin la expansión en la 4A) y sus 9 lingotes siguen en la base. Quitada su línea de `.copied` y reiniciado, el archivo vuelve igual y la máquina hace el bloque de hierro |
| `roto`: `alloy_smelter.yml` roto en marcha | PASS 4/4: `/rpgu reload` y `/rpgu blocks validate` lo citan y la fundidora sigue con lo de antes |
| `multi` | PASS 4/4: `time-multiplier: 2.0` da 200 ticks a 10 RE/t; `energy-multiplier: 0` avisa en el log y vale 1,0 |

**Rendimiento** (`perf/fase4b1.md`): con 40 archivos de bloque, el registro de
Machines al arrancar pasa de 154 a unos 470 ms y `/rpgu reload` de unos 220 a 640–870 ms. **No cumple el objetivo de
200 ms.** JFR: casi todo el tiempo es el control de ganancia de la 4A (`GainCheck`), que crece con el cuadrado de las
recetas de máquina; leer y registrar los bloques es un 3 %. Se quitó lo más fácil (−15 %); el arreglo de fondo queda aparte.

**Arreglado durante el banco:** `/rpgu machine recover` en una máquina colocada y sana con contenido escondido respondía «no
necesita recuperarse», aunque el aviso del arranque manda usarlo. Ahora da solo lo escondido, sacado de la máquina cargada
(de la base, el siguiente guardado lo habría vuelto a escribir: ítems duplicados). Unitarias y banco.

### Cliente (2026-12-03)

Cliente Java 26.3 de Sack, con su permiso, hecho con computer-use. Antes, un bot dejó la `crusher_mk2` con 64 minerales y
sin energía. Después el banco pasó a 26.3-262 (volumen copiado; los `-f4-2612` siguen en 26.1.2) y se hizo `srp publish`.
Resultados y capturas en `resultados/f4b1-cliente/RESULTADO.md` de la carpeta del banco.

- **PASS:** `crusher_mk2` con el modelo genérico, apagada (ventana oscura) y encendida (naranja) tras
  `/rpgu admin energy set`; su menú con el fondo genérico, el nombre «Trituradora MK2» y la operación en marcha
  (5 operaciones, 20 polvos, 10 000 RE); las máquinas de la 4A con su modelo y la trituradora con su franja verde de
  siempre. Sin errores en el log.
- **Sin ver en el cliente:** Mayús+clic (como en la 4A, lo cubren los bots) y los avisos del dueño (bots y RCON en 26.1.2).

**Arreglado tras la revisión final (solo unitarias; los jars del banco son de antes):** el ítem de una máquina cuyo bloque
está desactivado, borrado o roto se colocaba como rejilla del juego y se perdía; ahora no se coloca y avisa. Y `recover`
ya no saca lo escondido de una máquina que se está rompiendo (lo duplicaba) y guarda en el momento lo que saca.

**Sin probar:** MariaDB; jugadores reales; los avisos del dueño en 26.3 (en 26.3 solo se vio el arte y una operación); un
bloque con `model` o `menu` propios en el archivo (lo cubren las unitarias).

## Fase 4B-2 (tarea 12): fluidos

Banco propio `utilities-qa-f4b2` (carpeta `E:\Dev\scratchpad\utilities-qa-f4b2-20261204`; puertos 25675 juego, 25676 RCON,
25677 paquete y 25678 JMX), con copias de los volúmenes `utilities-qa-world-f4-2612` y `utilities-qa-db-f4-2612`: una base de la
4A que se actualiza sola. Los bancos de la 4A y la 4B-1 no se tocaron. Paper 26.1.2-74. Jars de desarrollo del 2026-12-04
(Utilities `dd000dee…` y Machines `2a0a6a29…`), compilados con permiso de Sack. Pasos:
`NODE_PATH=E:/Dev/SackitoNetwork/e2e/bot/node_modules node scripts/qa4.js <paso>`; los de la 4B-2 están en `scripts/qa4b2.js`.

| Paso | Resultado |
|---|---|
| `arranque` | PASS 19/19: el núcleo migra a la versión 2 (con su copia previa), aparecen `fluids.yml`, los cuatro archivos de `blocks/` de la base y los ocho de Machines, `validate` en orden con 33 tipos, y cada bloque se coloca con su modelo, su nombre y su menú con depósitos |
| `operar`: una operación de lavadora, destilador, licuadora y solidificadora | PASS 5/5: 6 400, 2 000, 400 y 400 RE y lo que dice su receta |
| `lavadora`: 100 operaciones | PASS 5/5: 245 polvos (200 fijos y 45 de 100 al 50 %) y 100 000 mB de agua justos. Una pasada anterior dio 248 |
| `cadena`: bomba → tanque → destilador → purificadora | PASS 7/7: con las caras de fábrica no pasa nada; con las caras puestas, 8 minerales dan 24 polvos, 80 000 RE en la purificadora y 200 RE por cubo bombeado |
| `combustible`: carbón → crudo → combustible → RE | PASS 7/7: un carbón da 500 mB y 50 000 RE exactos a unos 100 RE/t; licuadora y refinadora gastan 8 000. También metal fundido (5 lingotes y 4 polvos vuelven como 9 lingotes) y la cristalizadora |
| `extrusor`: los cuatro productos con el reloj del menú | PASS 7/7: adoquín, piedra y basalto no gastan líquido; la obsidiana, un cubo de lava. La elección se guarda |
| `cubos`: por la ranura, con Mayús+clic y con clic en el icono | PASS 14/14: no se mezclan fluidos, un cubo lleno no entra en un depósito de salida, uno renombrado no vale, y un tanque roto y recolocado conserva su líquido |
| `proteccion`: la bomba y GriefPrevention | PASS 7/7: saca las tres fuentes de fuera y ninguna de dentro, sin avisos al dueño; con él desconectado, `LOCKED`; con `/trust` del terreno saca también las de dentro |
| `caida`: cuatro `docker kill` con líquido pasando entre dos tanques | PASS 7/7: 250 + 15 750, 6 750 + 9 250, 13 500 + 2 500 y 8 750 + 7 250 mB en la base. Siempre 16 000 |
| `reducir`: quitar el depósito de salida del destilador con agua dentro | PASS 7/7: `/rpgu reload` avisa y pide reiniciar; al reiniciar, el log avisa del líquido escondido, el depósito no se ve y su agua sigue en la base; al volver el depósito, vuelve |
| `recetario` (RPGRoll-Recipes 1.1.9) | PASS: 228 recetas de RPGRoll-Utilities (172 de la 4B-1, 43 de las máquinas nuevas y 13 de fabricación), también tras `/rpgu reload`, sin errores |

**Rendimiento** (`perf/fase4b2.md`): 100 máquinas con fluidos y 20 bombas suman entre 0,16 y 0,24 ms de media por tick;
20 bombas buscando sin agua, entre 0,03 y 0,14 ms. El objetivo era menos de 1 ms.

**Arreglado durante el banco** (con prueba unitaria antes):

- El generador de combustión no tenía nombre en ningún idioma y salía su id.
- Con el menú de un dispositivo abierto el jugador no podía coger nada de su inventario con un clic (desde la fase 1), así que el
  clic con un cubo en el icono de un depósito era imposible. Ahora los clics simples en el inventario propio funcionan en los tres
  menús de dispositivo.

### Revisión final (2026-12-04)

Un revisor nuevo leyó todo el cambio: sin críticos y un importante, arreglado. Con agua automática, la extrusora llenaba de agua
sus dos depósitos y la lava ya no entraba. Pruebas: `fullTankDoesNotSpillIntoTheNextInput`,
`clickedTankRefusesWhatAnotherInputAlreadyHas` y `automaticWaterLeavesRoomForLava`, vistas en rojo antes. En el banco
(`scripts/aguaauto.js`, Paper 26.3-262, jar Utilities `8c87ebc5…`): un tanque con 16 000 mB de agua pegado a la extrusora deja
8 000 en ella y 8 000 en el tanque; después, 4 000 mB de lava por la misma cara dan 4 obsidianas y gastan 8 000 RE. El resto de
pasos, el rendimiento y el cliente se probaron con el jar anterior (`dd000dee…`) y no se repitieron.

### Cliente (2026-12-04)

Cliente Java 26.3 de Sack, con su permiso, hecho con computer-use, después de pasar el banco a 26.3-262 y hacer `srp publish`.
Resultados y capturas en `resultados/f4b2-cliente/RESULTADO.md` de la carpeta del banco. Para ver la galería en marcha,
`scripts/galeria.js` puso líquidos, ítems y energía en la base.

- **PASS:** los trece bloques nuevos con su modelo, y en marcha las ocho máquinas, los tanques, la bomba y el generador; los menús
  de la bomba, el tanque industrial, la cristalizadora, la licuadora y la extrusora, con su fondo y el depósito del color de su
  líquido; un cubo lleno y uno vacío con clic en el depósito; el reloj de la extrusora; y la bomba vaciando cuatro charcos. Sin
  errores en el log.
- **Sin ver en el cliente:** Mayús+clic (como en la 4A, lo cubren los bots), el menú de los otros bloques nuevos y las recetas con
  fluidos en los recetarios.

**Sin probar:** MariaDB; jugadores reales a la vez; los bots en 26.3 (allí solo se vio con el cliente); una protección que no sea
GriefPrevention.

### Trampas nuevas de la fase 4B-2

- El puerto JMX 25658 del anfitrión es el del banco de la 4A: `medir.js` ejecuta `TickTimes` dentro del contenedor.
- Un guion que mide con un bot conectado no puede usar `execFileSync`: bloquea al bot y el servidor lo echa.
- Para comparar dos menús hay que cortar antes el paso entre ellos: entre abrir uno y otro pasan empujes.
- `recipes.yml` del banco se sustituyó por el del jar: en un servidor ya instalado no se toca, y le falta la receta del generador de
  combustión.

## Dispositivos de la base en YAML

Banco propio `utilities-qa-dy` (carpeta `E:\Dev\scratchpad\utilities-qa-dy-20261205`; puertos 25685 juego, 25686 RCON,
25687 paquete y 25688 JMX), con copias de los volúmenes `utilities-qa-world-f4-2612` y `utilities-qa-db-f4-2612`. Paper
26.1.2-74. Primero arrancó con los jars de la 4B-2 (Utilities `8c87ebc5…`, Machines `2a0a6a29…`) y `scripts/antes.js` guardó
la foto de antes (`resultados/antes.json`): 2 873 dispositivos de los 15 tipos, con energía, estado, `data` e inventario;
227 recetas de Utilities en RPGRoll-Recipes 1.1.9; 33 tipos. Después, los jars de desarrollo del 2026-12-05 (Utilities
`1404a991…`, Machines `f125bc60…`), compilados con permiso de Sack. Pasos: `node scripts/qady.js <paso>`.

| Paso | Resultado |
|---|---|
| `arranque` | PASS 6/6: se copian los 15 archivos a `blocks/` y a `.copied`; `blocks validate` en orden con 33 tipos; el `energy.yml` viejo avisa una vez por cada sección vieja que trae (`coal`, `solar`, `lava` y `biomass`); `recipe validate` omite justo los 13 `craft` que ya están en el `recipes.yml` instalado (decisión 6); el recetario pasa de 227 a 228 (el generador de combustión, que ese `recipes.yml` no traía) |
| `energia` | PASS 2/2: con el servidor parado, los 2 873 dispositivos son idénticos a la foto de antes (energía, estado, `data` con `burn` e inventarios) |
| `ritmos` | PASS 7/7: carbón 19,9 RE/t, solar entre 3,96 y 4,2 de día, lava 38,9; los cables entre un acumulador lleno y una mesa avanzada vacía pasan 99, 495 y 1 975 RE/t (100, 500 y 2 000) |
| `combustion` (el paso `combustible` de la 4B-2) | PASS 7/7: un carbón da 500 mB y 50 000 RE exactos a 99,1 RE/t |
| `copia`: `gen_coal_mk2` (`re-per-tick: 40`) y `cable_super` (nivel 3, `transfer: 8000`) | PASS 5/5 y `scripts/sonda-red.js` 1/1: 35 tipos, `/rpgu give` da las dos, el MK2 da 38,1 RE/t, dos supercables y un cable T3 forman una red con paso 2 000 RE/t (manda el más lento) y el supercable se ve como el T3 |
| `recarga` | PASS 7/7 con el jar del arreglo: el `name` cambia en la mesa y en el ítem dado (`Generador QA`) sin reiniciar; receta en caliente (el `craft` de `gen_coal_mk2` pasa de 2 a 3 bobinas); `re-per-tick` deja en el log el aviso de reinicio; con los archivos como estaban ya no avisa y vuelve el nombre |
| `primera`: reinicio en frío y, sin `/rpgu reload`, `recipe give` de `rpgroll-utilities:station_tech_basic` | PASS 2/2 con `e9e56542…` (`Unlocked 1 recipe`). Con `a25bc87d…` daba **FAIL** (`Unknown recipe`): la receta vanilla de la mesa T1 se registraba antes que la mesa (la halló la revisión final) |
| `cifras`: `gen_coal.yml` sin `re-per-tick` y con un combustible `OLD_FUEL`; `gen_coal_mk2.yml` sin `re-per-tick`; reinicio | PASS 6/6 con `871cacdd…`: el log avisa de `OLD_FUEL` y se ignora; `gen_coal` da 20,0 RE/t (la cifra del jar); `gen_coal_mk2` se omite (`re-per-tick`) y vuelve al dejar los archivos como estaban |
| `liquido1` con los jars de la 4B-2 (`8c87ebc5…`, `2a0a6a29…`) y `liquido2` con los nuevos (`871cacdd…`, `f125bc60…`): licuadora → refinadora → generador de combustión con el búfer lleno, actualizar y quemar | PASS 2/2 y 4/4: la 4B-2 guarda `fuel 500` (8 000 de capacidad) sin quemarlo; tras actualizar, la fila de `u_device_fluid`, la energía y el menú son los mismos, y los 500 mB dan 50 000 RE exactos |
| Recetas repetidas con el jar `fb12dc34…`: reinicio; luego `gear: 2` → `gear: 3` en el `craft` de `gen_coal.yml`, `/rpgu reload` y `recipe validate`; archivo restaurado | PASS: en el arranque, 0 avisos «se omite» (antes 13: los 13 `craft` son iguales a los del `recipes.yml` instalado) y `recipe validate` «Todo en orden»; con el `craft` cambiado, «'gen_coal' ya tiene otra receta en un archivo que se lee antes…» y en el log «se omite (duplicate)»; restaurado, «Todo en orden». El paso `arranque` sale 3 FAIL por el estado del banco, no por el jar: lo pensado para el primer arranque (los 15 archivos, mismos tipos, recetario +1) ya no vale tras `copia` y `mesas`; `recetario` PASS (+3) |
| `mesas`: sin `station_industrial.yml` y reinicio | PASS 5/5: el log y `blocks validate` avisan (`required`), la mesa colocada sigue y en ella se fabrica una trituradora (receta T2) |
| `recetario` | PASS 2/2: 230 recetas de Utilities (las 227 de antes, la del generador de combustión y las de las dos copias) |

Los arranques duran de 4 a 7 minutos: Paperclip revisa sus parches por el bind mount de Windows. Al entrar el primer bot tras
arrancar, el watchdog de Paper salta leyendo disco (ficheros de región); el guion lo apunta aparte como aviso de entorno.

**Arreglado durante el banco** (con prueba unitaria antes): el `name` de los 15 archivos no se veía nunca, ni con
`/rpgu reload` ni al reiniciar, porque `lang/` de la base seguía trayendo sus nombres y se miraba antes. Ahora el `name` de
`blocks/` manda (`ExpansionsTest.blockNamesWinOverBaseLang`) y los 15 nombres salen de `lang/` es, en y pt_BR.

Repetido `recarga` el 2026-12-06 con el jar de Utilities `a25bc87d…` (Machines sin cambios, `f125bc60…`), compilado con permiso de Sack: PASS 7/7. El banco queda sin `blocks/station_industrial.yml` (lo quita el paso `mesas`): el log avisa en cada recarga y se usa la mesa del jar.

Tras la revisión final, el 2026-12-06, con el jar de Utilities `e9e56542…` (arreglos C1, M1 y M2; Machines sin cambios, `f125bc60…`), compilado con permiso de Sack: `primera` PASS 2/2, `recarga` PASS 7/7 y `mesas` PASS 5/5.

Con los arreglos de M3 y M4 (combustible desconocido y cifras que faltan), el 2026-12-06, jar de Utilities `871cacdd…` compilado con permiso de Sack: `cifras` PASS 6/6, `ritmos` PASS 7/7 y `primera` PASS 2/2.

**Sin probar:** el líquido guardado de un generador de combustión colocado antes de actualizar (la base del banco no tenía
ninguno); MariaDB; el cliente de Sack (el arte es el de siempre).

### Trampas nuevas de los dispositivos en YAML

- La energía sube en tandas cada 20 ticks: medir el ritmo con lecturas seguidas cada 1,4 s daba un 15 % menos. `qady.js` usa
  dos lecturas separadas 15 s (6 s en los de 40 RE/t, que llenan su búfer de 10 000) y acepta tanda y media de error.
- Una copia que se ve como la de serie engaña a `E.hold`, que elige el ítem por subcadena del componente: hay que vaciar el
  inventario antes de colocar la de serie.
- `docker exec` desde Windows estropea lo que no es ASCII en los argumentos: los `sed` del guion van sin acentos.
- Las mesas de la base del banco son de `QaF4` con acceso TRUSTED: los pasos que las abren usan ese bot.
- El log rota a medianoche UTC: un `Done` de antes queda en el `.gz`.

## MariaDB y varios jugadores (2026-12-08)

Banco `E:\Dev\scratchpad\utilities-qa-mdb-20261208`: Paper 26.1.2 con MariaDB 11.8 oficial en otro contenedor de la misma red
(`storage.yml` en `type: mysql`, driver `org.mariadb.jdbc` de las `libraries` de `plugin.yml`), mundo plano nuevo. Guiones
`qamdb.js <paso>`, `varios2.js`, `copia3.js` y `caida2.js`; `sql()` consulta MariaDB con `docker exec … mariadb`.

| Paso | Resultado |
|---|---|
| Esquema: las 8 tablas y `u_schema` (core 2, energy 1) | PASS |
| Energía de una celda guardada en el volcado de 30 s; máquina, tanque | PASS |
| Reinicio: dispositivos, energía e inventarios iguales | PASS |
| Copia de un ítem ligado: se rechaza (`device.copy-rejected`) y la fila sigue en su sitio | PASS |
| 3 jugadores, cada uno en su trituradora a la vez: 8/8/8 polvos | PASS |
| 2 jugadores (uno de confianza) en la misma compactadora: 18 lingotes, 2 bloques, sin duplicar | PASS |
| Un tercero sin confianza no la abre | PASS |
| Cada fila con posición tiene su ItemDisplay (18) | PASS |
| MariaDB parada 40 s con la celda cambiada: el juego la guarda y llega a la base al volver | PASS 3/3 con el arreglo |
| Colocar una celda con la base caída: se devuelve al jugador, sin bloque ni fila | PASS |

**Arreglado durante el banco** (con pruebas unitarias antes): tras caerse MariaDB, `Database.ready()` solo comprobaba la
conexión tras 60 s sin uso, así que con trabajo cada menos de 60 s no la reabría nunca. Ahora un error de conexión (SQLState
`08…` o las excepciones de conexión de JDBC) la marca como sospechosa y el siguiente trabajo la valida y la reabre; si el
servidor sigue caído, el trabajo siguiente lo vuelve a intentar. Un solo aviso por caída. Con el jar de banco: reabre 11 s
después de volver la base y la fila llega en el siguiente volcado.

**Sabido:** las entradas de auditoría de la caída se pierden (aviso «No se pudo anotar la auditoría»; no se reintentan).
Un intento de copia aislado aceptó la colocación en el segundo sitio tras rechazar el primero; nunca hubo dos dispositivos y
no se reprodujo.

**Trampas:** el banco solo acepta jars compilados con `-Prpgroll.dev=true`. Abrir los menús de varios bots en paralelo
cuelga a los bots (no al servidor): `varios2.js` los abre uno tras otro. La celda tiene tope 10 000 RE.

## Cliente (2026-12-08)

Cliente Java 26.3 de Sack (instalación «Banco 26.3» del launcher) en el banco `utilities-qa-f4b2` (Paper 26.3-262) con los jars
de main 17481e6e (dev). Capturas y detalle en `E:\Dev\scratchpad\utilities-qa-f4b2-20261204\resultados\cliente-20261208`.

| Comprobación | Resultado |
|---|---|
| Dispositivos de energía colocados con la 4B-2: modelo de siempre; su menú con el nombre de `blocks/` | PASS |
| Ítems de `/rpgu give` con su modelo en el inventario | PASS |
| Menús de la lavadora, purificadora, destilador, solidificadora, refinadora y generador de combustión | PASS |
| `/rpgu recipes`: «Cómo se hace: Hielo» con el agua y el coste en mB | PASS |
| Icono de la estación en RPGRoll-Recipes (receta y filtro del catálogo) | FALLO: salía la rejilla de cobre. Arreglado (f6ebe35b) y visto en el cliente con el modelo de la máquina |

Encontrado y arreglado después (4825c977): el título «Dispositivo: Generador de carbón» no cabía en la barra (ahora solo el
nombre). No probado: Mayús+clic (la herramienta no lo manda).

### Arreglos de 4825c977 (2026-12-21)

Jars de desarrollo con el código de 4825c977 (Utilities `448ae0ed…`, Recipes `d3b7e0da…`). Bots en `utilities-qa-mdb` (26.1.2;
`scripts/arreglos.js` y `scripts/fluidos-recetario.js`) y cliente 26.3 en `utilities-qa-f4b2`. Capturas en
`E:\Dev\scratchpad\utilities-qa-f4b2-20261204\resultados\cliente-20261221`.

| Comprobación | Resultado |
|---|---|
| Título del menú: «Generador de carbón» y «Acumulador industrial» caben en la barra | PASS (bot y cliente) |
| `/rpgu trust` y `untrust` a quien jugó aquí y no ha entrado desde el arranque, con otras mayúsculas o por UUID; a quien nunca jugó, «No conozco a…» | PASS (bot; en 26.3 por nombre) |
| `/rpgu machine list` de un jugador que no ha entrado desde el arranque | PASS (también en 26.3) |
| Recetas que hacen y gastan seis fluidos, contra lo que dicen los YAML | PASS 6/6. Con el Recipes anterior, Combustible enseñaba 33 usos de otros fluidos; ahora 0 (también en el cliente) |

## Fase 4C-1: niveles T4 y T5 (2026-12-13)

Banco propio `utilities-qa-4c1` (carpeta `E:\Dev\scratchpad\utilities-qa-4c1-20261213`; puertos 25705 juego, 25706 RCON,
25707 paquete y 25708 JMX), con copias de los volúmenes del banco de dispositivos YAML (`utilities-qa-world-dy` y
`utilities-qa-db-dy`) en `utilities-qa-world-4c1` y `utilities-qa-db-4c1`. Paper 26.1.2-74. Primero arrancó con los jars que
tenía ese banco, de antes de la 4C (Utilities `071112a0…`, Machines `f125bc60…`, guardados en `jars-antes/`); después, los
jars de desarrollo de la 4C-1 compilados con permiso de Sack el 2026-12-13 (Utilities `b6855d4e…`, Machines `021ebe93…`).
Pasos: `node scripts/qa4c1.js <paso>`; la foto de todo lo colocado la hace `scripts/foto.py`.

| Paso | Resultado |
|---|---|
| `antes` | PASS 2/2: foto con los jars viejos de 4 239 dispositivos, 1 depósito de fluido y 11 741 ranuras de inventario; 35 tipos. El mundo copiado no tenía fluidos: antes de la foto, `qady.js liquido1` dejó 500 mB de combustible en un generador de combustión |
| `actualizar` | PASS 6/6: arranca sin errores; 40 tipos (cinco más) y ningún problema nuevo en `blocks validate`, `recipe validate` ni `validate`; los cinco archivos nuevos, `station_quantum.yml` incluido, se copian a `blocks/`; el `energy.yml` viejo, sin `tiers.4` ni `tiers.5`, no da avisos nuevos |
| `conservado` | PASS 4/4: con el servidor parado, las filas de `u_device`, `u_device_fluid` y `u_device_inv` son idénticas a las de antes |
| `nuevos` | PASS 4/4: sin `materials.yml` ni `recipes.yml`, se vuelven a copiar del jar con los 14 materiales; `/rpgu give` da los 14 materiales y los cinco dispositivos |
| `t4` | PASS 7/7: generador de carbón → cable T4 → acumulador cuántico → mesa cuántica; el acumulador sube a 19,8 RE/t; capacidad 10 000 000 (cuántico) y 100 000 000 (estabilizado); una red con un cable T4 y uno T1 pasa 99 RE/t (paso 100); paso de red 10 000 con T5+T4 y 50 000 solo con T5 |
| `mesa` | PASS 8/8: la mesa cuántica se fabrica en la avanzada por 10 000 RE y se coloca; con una receta T4 y otra T5 añadidas a `recipes.yml` y `/rpgu reload`, la T5 sale en `recipe validate` («no tiene un tier entero de 1 a 4; se omite»), la T4 sale en la mesa cuántica, cuesta 100 000 RE y no sale en la avanzada |
| `permisos` | 3/5, **sin probar en el banco**: `permissions.yml` de Bukkit (un nodo `notop` con el hijo `rpgutilities.tier.4: false`) no le quita al bot el `default: true` de `plugin.yml`, así que colocó la mesa y el acumulador cuánticos. Sin plugin de permisos no se puede negar un permiso en el banco; LuckPerms está en disco pero descarga sus librerías al arrancar. La regla la cubre `PlacementRulesTest` (`place.denied.tier`), y `DeviceListener` pide `rpgutilities.tier.<nivel>` para cualquier nivel |

`/rpgu admin validate` solo lo puede usar un jugador: el motivo `tier` se comprueba con `rpgu recipe validate`.

### Cliente (2026-12-13)

Cliente Java 26.3 de Sack (DarkSack), con su permiso, hecho con computer-use. Antes, los bots montaron en 26.1.2 una escena en
x 6700–6712, z 6060–6070 (`scripts/escena4c1.js`); después, `a263.js` pasó el banco a Paper 26.3-262 e hizo `srp publish`.
Resultados y capturas en `resultados/4c1-cliente/RESULTADO.md` de la carpeta del banco.

| Comprobación | Resultado |
|---|---|
| Los cinco dispositivos colocados, con su modelo | PASS: cada uno el suyo; los dos acumuladores y la mesa no tienen modelo encendido (una sola pieza, como el acumulador industrial) |
| Brazos de los cables IV y V, sueltos, en pareja y en una red (T4 con T5, con generador, acumulador y mesa) | PASS |
| Generador de carbón encendido en una red con cables IV y V | PASS: la mesa cuántica de la red sube de 383 280 a 391 680 RE; el acumulador estabilizado se queda en 0 mientras la mesa no se llena |
| Los 14 materiales y los cinco dispositivos en el inventario | PASS: los 19 iconos y su nombre en español |
| Menú de la mesa cuántica | PASS: título, recetas y «Energía: 0 / 10,000,000 RE» |
| Menú del acumulador estabilizado | PASS: «Nivel: 5», «Energía: 0 / 100,000,000 RE», dueño y estado |
| Log del servidor | Sin errores |

- **Trampa del banco:** la copia del banco `dy` traía en `plugins/SackResourcePack/config.yml` la `public-url` con su puerto
  (25677). El cliente no bajó el paquete y todo salió como cubo morado y negro. Corregida a 25707; `srp reload` no la
  aplica, hace falta reiniciar.
- **Sin ver en el cliente:** el menú del acumulador cuántico (el mismo menú de batería que el estabilizado).

### Trampas nuevas

- `/rpgu admin network inspect` solo ve una red con dispositivos: un tramo de cables sueltos responde «No miras ningún
  cable…». El guion pone un acumulador y una mesa en los extremos.
- `E.nets` solo mira: el admin tiene que estar cerca (`vigilar`) antes de llamarlo.
- El banco de origen tenía zonas con `forceload` de pasos anteriores; `antes` hace `forceload remove all` para que nada
  trabaje entre la foto de antes y la de `conservado`.

## Fase 4C-2: nueve máquinas y la cadena hasta T5 (2026-12-24)

Carpeta `E:\Dev\scratchpad\utilities-qa-4c2-20261224`, copia del banco de la 4C-1; puertos 25715 juego, 25716 RCON, 25717 paquete
y 25718 JMX. Pasos: `node scripts/qa4c2.js <paso>`. Jars de desarrollo con la Lib 1.1.18 y SackResourcePack 1.1.12.

| Paso | Dónde | Resultado |
|---|---|---|
| Actualizar desde la 4C-1 (`antes`, `actualizar`, `conservado`) | Paper 26.3-262 | PASS: 49 tipos (nueve más), sin problemas nuevos en `validate`, los nueve archivos se copian solos; 4 280 dispositivos, 1 depósito y 11 742 ranuras idénticos |
| Actualizar desde antes de la 4C (`foto`, `conservado`) | Paper 26.1.2-74 | PASS: 4 239 dispositivos y 11 741 ranuras idénticos. Con el `materials.yml` viejo, lo que usa materiales nuevos se omite con aviso (`ingredients`) hasta renovarlo |
| `nuevos`: renovar los archivos instalados | 26.1.2 | PASS: 49 tipos, «Todo en orden» |
| `recetas`: 22 cargas en las nueve máquinas, la compactadora y el horno, contando ítems y RE | 26.1.2, bots | PASS: salidas y energía exactas, hasta el acumulador estabilizado (5 000 400 RE); la centrifugadora, también con lava y con crudo (3 000 mB → 1 500 mB de combustible) |
| `mesa`: las cinco recetas T4 y la fabricadora molecular | 26.1.2, bots | PASS 6/6, 100 000 RE cada una |
| `elegir`: la cortadora con piedra | 26.1.2, bots | PASS: el reloj avanza y retrocede, hace solo lo elegido, no estorba a otra materia y se conserva |
| `reciclar`: las 11 piezas, un ítem que no está en la lista y una pieza con nombre propio | 26.1.2, bots | PASS 13/13 |
| Carga: 40 cortadoras, 20 pulverizadoras, 20 separadoras y 20 ensambladoras trabajando (`carga4c2.js`) | 26.1.2, 60 s por tramo | PASS: 4,61 ms de media y 7,59 de p99, contra 4,88 y 8,11 sin ellas: por debajo del ruido |

- El consumo se redondea hacia arriba por tick, como en las demás: 16 000 RE en 240 t son 67 RE/t y 16 080 RE.
- Encontrado al repasar: con una receta elegida y la entrada vacía, el reloj no hacía nada; ahora vuelve a automática.
- **Cliente 26.3 (2026-12-24), PASS:** contenedor `utilities-qa-4c2-cliente` con copia del mundo de 26.1.2 y la escena de `scripts/escena4c2.js`.
  Vistos los nueve modelos parados y en marcha, los nueve menús dibujados, su progreso, los depósitos y la salida de cada
  máquina, también tras reiniciar, y la receta del procesador cuántico en el recetario.
- Encontrado ahí: el polvo de carbón no se distinguía de la casilla oscura, y el grafito casi tampoco. Aclarados y vistos.
- Sin probar en el cliente: el botón de elegir receta (con bots, PASS) y el fondo sin el paquete aceptado.

### Trampas nuevas

- Un banco viejo trae `menus.pack: ""` y los menús salen de cofre: ponerlo en `auto` y `/rpgu reload`.
- Un archivo de `blocks/` borrado no vuelve al reiniciar mientras su línea siga en `blocks/.copied`.
- Los bots 26.1 no entran en Paper 26.3: lo funcional se probó en 26.1.2 y en 26.3 solo por RCON y en la base.
- `tick freeze` antes de cargar y `tick sprint` después: así la energía gastada se puede contar y la cadena no tarda horas.

## Fase 4D-1: siete máquinas que trabajan con lo de dentro (2026-12-24)

Carpeta `E:\Dev\scratchpad\utilities-qa-4d1-20261224`, copia del banco de la 4C-2 en Paper 26.1.2-74; puertos 25725 juego, 25726
RCON, 25727 paquete y 25728 JMX. Pasos: `node scripts/qa4d1.js <paso>`. Jars de desarrollo con la Lib 1.1.18 y SackResourcePack
1.1.12. 974 pruebas unitarias en verde.

| Paso | Resultado |
|---|---|
| `antes`, `actualizar`, `conservado`: desde la 4C-2 | PASS: 56 tipos (siete más), sin problemas nuevos en `validate`, los siete archivos se copian solos; 4 360 dispositivos, 2 depósitos y 12 178 ranuras idénticos |
| `xp`: un nivel, todo, 60 clics seguidos y 200 000 puntos en un depósito de 64 000 mB | PASS: ni un punto de más ni de menos |
| `reparar`: espada con nombre, descripción, encantamiento y datos de otro plugin | PASS: 4 lingotes, 16 000 RE; lo demás igual. Un lingote con datos o una placa nuestra no entran |
| `encantar`: Filo II sobre Filo II, Irrompibilidad III, Reparación, Castigo y una maldición | PASS: 320 puntos y 60 000 RE; Castigo se queda sin gastar y la maldición no entra. Al desencantarla, tres libros, 160 puntos y la espada como al principio. Con uno elegido sale solo ese |
| `fabricar`: horno, tarta, una célula de energía, una placa y piedra comprimida | PASS: la tarta devuelve los tres cubos; con ítems de Utilities, nada |
| `cerveza`: Velocidad, arrojadiza larga, Debilidad y persistente fuerte | PASS: una operación gasta todo lo de dentro; 4 000 RE por paso |
| `generar`: las cuatro | PASS |
| `clasificar`: tres caras de salida, una marca con nombre propio y una cara sin marcas | PASS: 85 ítems y 850 RE, cada uno por la suya |
| `rival` y `sinrival`: poner y quitar RPGRoll-Enchantments con el desencantador lleno | PASS: se apaga con lo suyo dentro, `/rpgu machine recover` lo entrega una sola vez, y al quitar el plugin vuelve |
| `cortes`: cinco `docker kill` con cuatro máquinas trabajando | PASS: piedra, agua, espada e ítems clasificados cuadran las cinco veces |
| Carga: 30 fabricadores, 30 generadores, 20 encantadores y 20 clasificadores atascados (`carga4d1.js`), 60 s por tramo | PASS: 1,50 ms de media y 4,31 de p99, contra 1,18 y 2,21 sin ellas |

- Encontrado y arreglado: el fabricador tomaba un ítem de Utilities por su material, y `/rpgu machine recover` no sacaba nada
  de una máquina apagada.
- Cliente de Sack en 26.3 el 2026-12-24, sobre una copia del mundo (`utilities-qa-4d1-cliente`; la escena la deja
  `qa4d1.js escena`): PASS en los siete modelos parados y en marcha, los nueve menús dibujados, el patrón del horno, las caras y
  marcas del clasificador y meter y sacar un nivel (107 puntos = 2 140 mB, y vuelve entero). Mayús+clic no se pudo mandar
  desde el cliente: lo cubren los bots (`xp`).
- Sin probar: un datapack que quite una receta marcada y `foreign-items: false` en el servidor (tiene pruebas unitarias).

### Trampas nuevas

- `data get entity` recorta los datos largos con `...`: comparar dos salidas suyas no prueba nada. Usar
  `execute if items entity <jugador> container.* <ítem>[componente=valor]`.
- `xp query` redondea hacia abajo: tras `xp add 1000` puede decir 999.
- El consumo por tick se redondea hacia arriba: la arcilla cuesta 3 040 RE, no 3 000.
- El `config.yml` del banco, heredado de fases viejas, trae `menus.pack: ""`: los menús salen sin dibujo. De fábrica es `auto`.
- El clasificador no hace caso de `time-multiplier`: para verlo encendido, `tick rate 2`.

## Fase 4D-2: ocho máquinas que tocan el mundo (2026-12-25)

Carpeta `E:\Dev\scratchpad\utilities-qa-4d2-20261224`, copia del banco de la 4D-1 en Paper 26.1.2-74 con `menus.pack: auto`; puertos
25735 juego, 25736 RCON, 25737 paquete y 25738 JMX. Pasos: `node scripts/qa4d2.js <paso>`. Jars de desarrollo con la Lib 1.1.18,
SackResourcePack 1.1.12 y GriefPrevention 16.18.7. 1 047 pruebas unitarias en la base y 32 en Machines, en verde.

| Paso | Resultado |
|---|---|
| `antes`, `actualizar`, `conservado`, `vista`: desde la 4D-1 | PASS: 64 tipos (ocho más), sin problemas nuevos en `validate`, los ocho archivos se copian solos; 4 477 dispositivos, 26 depósitos y 12 404 ranuras idénticos; las siete de la 4D-1 se ven igual |
| `minero`: piedra, diamante, tronco, piedra base, obsidiana, cofre lleno, colmena, agua, generador y una máquina propia | PASS: rompe los tres primeros, a 800 RE; los demás, ni tocarlos ni gastar |
| `caras` y `redstone`: las seis caras y las tres posiciones | PASS: rompe solo donde mira, y el modelo gira a las seis |
| `colocador`: piedra, hojas y siete cosas que no debe poner | PASS: solo entran bloques sin modificar; no pone encima de una vaca |
| `usuario`: labrar, tierra enraizada, camino, descortezar, rascar, encerar, panal, miel y abonar | PASS: 400 RE por uso; una herramienta a un uso del final se queda quieta |
| `pescador`: 18 fuentes y 6 fuentes | PASS: cinco capturas en 2 000 ticks; con 6 no pesca |
| `recolector` y `orbes`: dueño, soltado hace poco, de adorno, de otro plugin, filtro y orbes que valen por varios | PASS: deja los cuatro; a los diez segundos coge lo soltado; 38 puntos son 760 mB y vuelven enteros |
| `alimentador` y `fijada`: tres vacas, un lobo sin domar y una cría con la edad fijada | PASS: come una pareja, nace una cría y come una vez por minuto |
| `detector`: jugadores, espectador, animales, al menos y menos de, una flecha, sin energía y sin dueño | PASS |
| `terreno`: las siete en el borde de un terreno de otro jugador con GriefPrevention | PASS: nada dentro se toca ni se gasta; con `/trust`, sí, y con `/untrust`, otra vez no |
| `fuera`: el dueño se desconecta a mitad de una operación | PASS: «Bloqueado» en un segundo, sin gastar más; al volver, sigue |
| `vecinos`: con RPGRoll-Items y RPGRoll-Ranching | PASS: su mena da su botín, la que pide mejor pico se queda, y sus vacas no comen |
| `matanza`: diez `docker kill` con los dos recolectores trabajando, dos durante el apagado | PASS: 2 190 ítems y 2 816 puntos; nunca uno de más. En dos cortes faltó lo del último segundo: 48 ítems y 38 puntos |
| Carga (`carga4d2.js`): 100 máquinas, 20 de ellas recolectores con 500 pilas en el suelo; 60 s por tramo, con el dueño fuera y dentro | PASS: 1,96 ms de media sin trabajar y 2,30 trabajando, con los recolectores llenos; con sitio libre, 2,47 y 2,29; con 250 pilas, todas en terreno ajeno y sitio libre, 2,20 y 2,05 |

- Encontrado y arreglado: las hojas del colocador se caían; el polvo de hueso salía gratis en Paper 26.1, donde `applyBoneMeal`
  responde que no aunque el cultivo crezca; comía también el animal sin pareja; y una cría con la edad fijada gastaba comida.
- **Cliente 26.3 (2026-12-25), PASS:** contenedor `utilities-qa-4d2-cliente` (Paper 26.3-262) con copia del mundo y la escena de
  `scripts/escena4d2.js` y `scripts/vida4d2.js`. Las ocho trabajan con su dueño dentro; vistos sus modelos parados y en marcha, los
  ocho menús y el del filtro, marcar un ítem, los botones del detector, girar desde la brújula y el detector de noche y a oscuras.
- Encontrado en el cliente y arreglado: minero, colocador, usuario y pescador enseñaban la espalda al bloque en el que trabajan. El
  cliente da media vuelta al modelo de un `ItemDisplay`, y los bots solo leían el giro de la entidad. Ahora el frente mira al bloque
  en las seis caras, y las ya colocadas se corrigen al cargar su chunk.
- Sin ver en el cliente: Mayús+clic (lo cubren los bots) y el fondo `detector` de respaldo, que solo sale con archivos de otros.
  Lo funcional en 26.3 se vio con la escena; los pasos completos de `qa4d2.js` son de 26.1.2.

### Trampas nuevas

- Paper cierra la conexión RCON si le llegan muchas órdenes juntas: mandarlas de una en una.
- Con el servidor arrancando, el puerto de Docker acepta y corta: el guion termina sin decir nada. `scripts/espera.sh` espera respuesta.
- Un ítem con `Age:-32768` es eterno y el recolector no lo mira: para la carga, `Age:-12000`.
- `gamerule spawn_mobs false` antes de contar animales: en el mundo plano nacen solos.
- La salida de un comando dice `Count:` con mayúscula.

## Fase 4E: cuatro máquinas de varios bloques (2026-12-25)

Carpeta `E:\Dev\scratchpad\utilities-qa-4e-20261225`, copia del banco de la 4D-2 en Paper 26.1.2-74; puertos 25745 juego, 25746 RCON,
25747 paquete y 25748 JMX. Pasos: `node scripts/qa4e.js <paso>` (los de `qa4e-b.js` también). Jars de desarrollo. 1 102 pruebas unitarias en la base y 40 en
Machines, en verde.

| Paso | Resultado |
|---|---|
| `antes`, `actualizar`, `conservado`: desde la 4D-2 | PASS: 70 tipos (seis más), sin problemas nuevos en `validate`, los seis archivos se copian solos; 4 587 dispositivos, 27 depósitos y 12 492 ranuras idénticos |
| `montar`: horno industrial de 26 piezas | PASS: fantasma con las 26, una piedra en medio sale en rojo y en el plano, con la última queda un solo modelo, el menú se abre desde una pieza y sigue montado tras reiniciar |
| `usar`: 384 minerales | PASS: tandas de 32, 384 lingotes y 384 000 RE; se enciende y se apaga |
| `piezas`: quitar una a medio trabajo y reponerla; el controlador de pie y agachado | PASS: incompleta no gasta ni pierde, y sigue donde iba: 40 lingotes por 40 000 RE en total. El controlador vuelve con su energía |
| `orientar`: las cuatro, cada una hacia un lado | PASS: un modelo, su tamaño, su energía y su menú |
| `duenos`: pieza de otra persona, con y sin confianza | PASS: se monta y se desmonta sola en cinco segundos; nadie rompe la pieza de otra persona |
| `chunks`: entre cuatro chunks, con uno cargado y los otros no | PASS: espera sin gastar, y al cargar el resto termina los 100 |
| `golpes`: pistón, TNT, creeper y rotura en creativo | PASS |
| `vecinas`: cable por detrás, acumulador y trituradora a un lado | PASS: tocada por tres cables cuenta una vez; el polvo entra por cualquier pieza de la cara |
| `cadena`: refinería pegada al procesador | PASS: seis cubos de agua y tres cobres brutos dan 12 lingotes, 12 000 RE y 60 300 RE |
| `fantasma`: con otra persona al lado | PASS: solo lo ve quien lo pide; cada pieza puesta quita la suya, se borra al minuto, el botón «Plano» lo repite y se va al romper el controlador. `/rpgu reload` no desmonta nada |
| `ensambladora`: ocho núcleos avanzados | PASS: una tanda, 801 600 RE |
| `worldedit`: `//set air` en una pieza y reinicio | PASS: incompleta con los 70 dentro; repuesta, termina |
| `cortes`: diez `docker kill` trabajando, quitando y poniendo piezas | PASS: los 384 ítems siguen en los diez y la energía cuadra RE a RE con lo hecho y la tanda guardada; en cuatro quedó a medias, y se ve lo que hay |
| Carga (`carga4e.js`): 20 máquinas, cinco de cada una, 735 bloques, trabajando los 55 s que se miden | PASS: 0,86 ms de media con ellas y sin ellas |
| Montar la refinería de 44 piezas (`pico4e.js`), 18 veces | PASS: el tick entero, hasta 4,5 ms. Hubo dos sueltos, de 6,2 y 15,5 ms; poniendo una pieza sin montar nada hubo otro de 7,0 |

- Encontrado y arreglado: el clic derecho sobre una carcasa suelta abría un menú, así que había que agacharse para poner otra encima.
- La orden `from` comprobada en el juego: la refinería destila (receta del destilador).
- Cliente de Sack en 26.3 (2026-12-25, Paper 26.3-262, contenedor `utilities-qa-4e-cliente` con copia del mundo y de la base): PASS.
  - Las cuatro por delante y por detrás, cada una hacia un lado; de cerca y con la base fuera de la vista no desaparecen.
  - Horno montado a mano: el fantasma sale con las 26, cada pieza quita la suya, y con la última se monta. Al quitar una vuelven a verse las piezas.
  - Una carcasa sobre otra va sin agacharse; sobre el controlador se abre su menú, como con un horno del juego.
  - Menús de las cuatro, estado y plano, incompleto y completo.
  - En marcha y de noche: las cuatro encendidas, y la refinería pasa el agua destilada al procesador de al lado.
  - Solo en creativo y con una carcasa o un controlador en la mano, el juego pinta el símbolo rojo de barrera sobre las piezas. El objeto es una
    barrera, como los cables; en supervivencia no pasa.

### Trampas nuevas

- Git Bash cambia `/data/start.sh` por una ruta de Windows en `docker create`: `MSYS_NO_PATHCONV=1`, y `-w /data`.
- Lo guardado va con retraso: para mirar la base, `docker stop` antes.
- Vaciar una máquina que trabaja deja una tanda dentro: `tick freeze` antes.
- Rellenarla con el tiempo parado conserva la tanda a medias, ya pagada: dejarla vacía unos ticks antes de contar energía.
- `/clone` de barreras por RCON responde «No blocks were cloned» aunque sí las copia.

## Fusión de los archivos instalados (2026-12-25)

Unitarias: 1 161 en la base y 40 en Machines, en verde. `StockMergeTest` incluye 1 500 fusiones al azar sobre los archivos de serie, con
versiones viejas y cambios de dueño inventados, comparadas con otro lector de YAML.

Banco: `E:\Dev\scratchpad\utilities-qa-fusion-20261225` (contenedor `utilities-qa-fusion`, Paper 26.1.2, copia del mundo y de la base de
la 4E) y su gemelo `utilities-qa-fusion-b` para los cortes. Pasos en `scripts/qafus.js`; `difs.py` compara lo instalado con lo de serie.

| Paso | Resultado |
|---|---|
| `sinstock`: arrancar sobre lo ya instalado, sin copia de serie | PASS: solo añade lo que falta y avisa de lo distinto; 5 762 dispositivos, 37 depósitos y 12 590 casillas iguales; el segundo arranque no toca nada |
| `desde4b2`: archivos de la 4B-2 y siete bloques de los primeros, con siete cambios del dueño | PASS: los siete siguen (receta cambiada, receta borrada, receta y material propios, `enabled`, `ticks` y un bloque en una subcarpeta) y todo lo demás queda como el de serie; una entrada que cambió en los dos sitios se queda y se avisa. Los 69 tipos encendidos, sin problemas; la compactadora vieja hace el material denso y la mesa vieja la mejora de velocidad |
| `roto`: `recipes.yml` con un error de YAML | PASS: el servidor arranca y avisa, no lo toca ni lo da por entregado, y al arreglarlo lo fusiona |
| `cortes`: cinco `docker kill` a mitad de la fusión (quedaban por entregar 8, 7, 7, 4 y 2 copias de serie de las 72) | PASS: todos los archivos se leen siempre, y el arranque siguiente termina con el mismo resultado |
| Un arranque en Paper 26.3-262 con los archivos viejos | PASS: fusiona y «Todo en orden (69 tipos)» |
| Tiempo que añade al arranque, medido aparte | Unos 80 ms sin cambios; menos de 1 s el día que cambian todos los archivos |

- Encontrado y arreglado: una copia de serie dañada por un corte de luz impedía la fusión para siempre; un bloque que no se podía copiar
  contaba como borrado por el dueño; lo escrito no se forzaba al disco (el PC se reinició solo a mitad de la prueba y dejó archivos a ceros).
- `blocks/.copied` solo se escribe cuando cambia, y de una vez: antes se reescribía en cada arranque y un corte podía devolver los bloques borrados.

### Trampas nuevas

- Con dos bancos a la vez el arranque tarda más: esperar por tiempo, no por número de vueltas, o el corte cae antes de la fusión.

## Jars de venta 1.0.0 (2026-12-25)

Compilados de `0ba002c3` en una copia limpia, sin `-Prpgroll.dev` (`DEV_BUILD` a `false`, slugs `utilities` y `utilities-machines`). sha256:
`345053eb517e…7be0cc` (RPGRoll-Utilities) y `e3ce37573450…2e8f4` (RPGRoll-Utilities-Machines). Están en
`E:\Dev\scratchpad\utilities-venta\venta`. Frente a los de desarrollo del mismo commit solo cambian `LicenseBuild` y `LicenseGate`. 1 162 pruebas en la
base y 40 en Machines.

Rehechos ese mismo día de `7960f33a`: `18fd91111c27…9f827` y `cf2bb96a37a4…f7d18`. Comparados clase a clase con los de arriba, solo cambia
`plugin.yml`, que ya no nombra integraciones que aún no existen (Vault, PlaceholderAPI, Guilds, Items y Transport). La tabla se hizo con los primeros.

| Qué | Resultado |
|---|---|
| Los de venta sin clave, Paper 26.3, con `-Drpgroll.devmode=true` puesto | PASS: no se activan, dicen por qué y en qué archivo va la clave; el servidor sigue y no quedan órdenes suyas |
| Primera instalación (los de desarrollo): Paper 26.1.2 y RPGRoll-Lib 1.1.16, sin nada más | PASS: 67 tipos en orden, una máquina y una mesa trabajan con un bot, y tras reiniciar sigue todo; sin avisos nuestros en la consola |
| Actualizar el banco de la 4E, en 26.3 | PASS: 5 764 dispositivos, 37 depósitos y 12 591 casillas iguales |

**Con licencia (2026-12-25, con permiso de Sack), los jars rehechos, Paper 26.3:** PASS. Sin clave se apagan los dos; con una clave que cubre
solo estos dos productos arrancan (67 tipos, `/rpgu validate` en orden, 24 dispositivos trabajando). La descarga de comprador entrega los mismos
sha256, la de otro producto da 403 y, anulada la clave, las dos dan 403. El contenedor necesitó el certificado del antivirus de este PC.

## Utilities 1.1.1: buscar sin salir del indexador (2026-12-27)

| Paso | Resultado |
|---|---|
| Pruebas de los tres módulos | PASS: 1 630 |
| `config.yml` sin la sección `indexer`, arranque en 26.3 | PASS: la añade con sus comentarios y conserva el resto |
| Cliente 26.3 en Paper 26.3 (`utilities-qa-5d-cliente`): «hierro», Volver, Escape y sacar un lingote después | PASS: el menú sigue debajo de la caja |
| Cliente 26.3 en Paper 26.1.2 con ViaVersion 5.13.3 (`utilities-qa-5d-a`): «blaze», Escape y sacar uno | PASS |
| Clientes anteriores a la 1.21.6 y Bedrock | Sin probar: la caja depende de lo que hagan ViaBackwards y Geyser |

- Sabido: la caja no sale con el cursor puesto (hay que hacer clic en ella; Tab va antes al aviso) e Intro no busca. Es del cliente.
- Trampa: el jar de desarrollo pide `-Prpgroll.dev=true`; con `-Prpgroll.dev` a secas sale el de venta.
- Jar de venta compilado de `5a119028` en una copia limpia, `DEV_BUILD` a `false`. sha256 `e186f3ab111c…d65233`, 1 880 525 bytes; el de la tienda, bajado, es igual.
  Sin clave no se activa y dice por qué (el compilado antes del commit, en `utilities-qa-5d-cliente`). No se arrancó con una licencia.

## Jars de venta 1.1.0 y Transport 1.0.0 (2026-12-27)

Compilados de `eeb48859` en una copia limpia, sin `-Prpgroll.dev`. sha256: `3fa5479c9e23…4a362d` (RPGRoll-Utilities 1.1.0), `9b5cf438378c…1c9742`
(RPGRoll-Utilities-Transport 1.0.0), `9615eb930db9…0965f5` (RPGRoll-Furniture 1.1.15) y `400cf2783433…1b8baf` (RPGRoll-Lib 1.1.19). Están en
`E:\Dev\scratchpad\utilities-venta\20261227`. Frente a los de desarrollo probados solo cambian `LicenseBuild`, `LicenseGate` y la descripción del
`plugin.yml` de Transport. Machines sigue en la 1.0.0, con el jar del 2026-12-25.

| Qué | Resultado |
|---|---|
| Base y Transport sin clave, Paper 26.3, con `-Drpgroll.devmode=true` puesto | PASS: no se activan, dicen por qué y en qué archivo va la clave |
| Los tres con una licencia de prueba de la tienda real | PASS: arrancan sin errores con la Lib 1.1.19; Machines 1.0.0 trabaja con la base 1.1.0 |
| Actualizar la base 1.0.0 a la 1.1.0 con su base de datos | PASS: migra a las versiones 4 y 5, y fusiona `materials.yml` y los idiomas con copia |
| Descargar como comprador | PASS: los tres con su sha; un producto que la licencia no cubre, 403; anulada la licencia, 403 en los tres |
| Furniture 1.1.15 de venta | Sin arrancar con licencia: solo se comparó con el jar probado |

La licencia de prueba quedó anulada. Fichas en español, inglés y portugués, y las 7 capturas, comprobadas en la web.

## Storage 1.0.0 y la base 1.3.0 en producción (2026-12-30)

En main (Paper 26.1.2, cliente 26.3 con ViaVersion), con una plataforma temporal ya retirada y el jugador en supervivencia.

| Qué | Resultado |
|---|---|
| Arranque, `/rpgu validate`, paquete y errores nuevos | PASS: 40 módulos, 104 tipos en orden, paquete 200, ninguno |
| Colocar a mano conductos, generador, unidad, terminal, procesador y cajón | PASS: modelos y uniones |
| Meter y sacar un disco; el modelo lo enseña; conserva lo suyo sin energía | PASS |
| Terminal: guardar 64 troncos, sacar uno y buscar | PASS: 63 |
| Pedido de 40 tablones | PASS: plan de 10 troncos; quedan 53 troncos y 40 tablones |
| Cajón: llenar y vaciar por el frente, contador, visto desde la terminal | PASS |
| Romper a mano cajón (por arriba) y trituradora | PASS: sueltan su pieza |
| Avisos de Grim, TPS | Ninguno; 19,9 |
| Inventario del jugador antes y después | Idéntico |
| Menú de la trituradora con Machines 1.0.0 | El botón de pedidos sale sin marco: arreglado en Machines 1.0.1 |

Sin probar allí: romper una unidad de discos agachándose, los demás almacenes, los pedidos con máquinas y la terminal inalámbrica.

## Jar de venta Machines 1.0.1 (2026-12-30)

Solo cambian los 28 fondos de menú, la versión y `LibVersion` (compartida, ya publicada en otros módulos). sha256 `a291949be01d…9e03cb`, en
`E:\Dev\scratchpad\utilities-venta\20261230`. 2 069 pruebas. El de desarrollo arranca en `utilities-qa-6b-cliente` y cambia los fondos ya instalados
(28 de 28, partiendo de los de la 1.0.0). El de venta no se arrancó con licencia. Sin desplegar en producción.

## Jars de venta 1.3.0 y Storage 1.0.0 (2026-12-30)

Compilados de `55aac088` en una copia limpia, sin `-Prpgroll.dev`. sha256: `30c10adad4f4…307092` (RPGRoll-Utilities 1.3.0) y `1e2ab864bedb…6d941e`
(RPGRoll-Utilities-Storage 1.0.0). Están en `E:\Dev\scratchpad\utilities-venta\20261229`. Frente a los de desarrollo probados solo cambian `LicenseBuild`,
`LicenseGate`, los saltos de línea de algunos archivos de datos y el `plugin.yml` de Storage: Transport pasa de opcional a obligatorio, porque sin él ya
se desactivaba, y la ficha de la tienda saca de ahí lo que hay que comprar además.

| Qué | Resultado |
|---|---|
| Los cuatro sin clave, Paper 26.3, con `-Drpgroll.devmode=true` puesto | PASS: no se activan, dicen por qué y en qué archivo va la clave |
| Storage sin Transport | PASS: Paper no lo carga y dice que falta `RPGRoll-Utilities-Transport` |
| Los cuatro con una licencia de prueba de la tienda real y la Lib 1.1.22 | PASS: arrancan sin errores; 100 tipos registrados y `/rpgu validate` en orden |
| Actualizar la base 1.2.1 a la 1.3.0 con su base de datos | PASS: 286 dispositivos y 14 depósitos iguales, sin migración; de 87 huecos cambian 5, los de tres máquinas trabajando |
| Descarga como comprador, con la licencia de prueba | PASS: los cuatro jars con su sha256; 403 en uno que no cubre (Seasons) y, al anularla, 403 en los cuatro |

La licencia de prueba quedó anulada. Ficha en español, inglés y portugués, con precio y lo que hay que comprar además, y las 6 capturas, comprobadas en la web.

## Fase 6C: pedidos (2026-12-29)

Banco: `E:\Dev\scratchpad\utilities-qa-6c-20261229`: `utilities-qa-6c` y su copia `-b` (Paper 26.1.2). Pasos en `scripts/qa6c.js`, `qa6cb.js`,
`cortes6c.js`, `cortesmaq6c.js`, `carga6c.js` y `mundos6c.sh`. La escena entera (`escena6c.js`) son doce máquinas, un procesador y diez cajones de
materia prima.

| Paso | Resultado |
|---|---|
| `criterio`: 64 procesadores avanzados desde mineral, 20 pasos | PASS: exacto, en 239 s |
| 32 `docker kill` a mitad de un pedido: 10 de mesa y 22 con seis máquinas | PASS: 32 exactos |
| `dos` y `tres`: al segundo le falta lo que el primero ya dio por suyo; tres pedidos con tres procesadores | PASS: exactos |
| `cancelar`: a los 0, 0,3, 4, 9, 16 y 24 s | PASS: todo vuelve |
| `romper`: una máquina con ocho piezas dentro, en supervivencia | PASS: se para, dice que se perdió una parte y con «Volver a pedir esto» acaba |
| `mudar`: el procesador roto a medias y vuelto a poner | PASS: exacto, con las máquinas esperándole |
| `paradas` y `lleno`: sin energía en el procesador o en una máquina, sin agua destilada, sin sitio | PASS: dice qué falta y dónde, y al arreglarlo sigue solo, también tras reiniciar |
| `mina`: una trituradora que no para de recibir cobre | PASS: cede el turno, hace los 40 y vuelve al cobre |
| `chunks`: sin nadie, la máquina sin cargar y luego todo | PASS: espera y acaba; exacto |
| `lejanos`: materiales en un cofre sin cargar, a 12 chunks | PASS: exacto |
| `personas` y `raros`: sin permiso no hay botón ni efecto; lingotes con nombre y espada encantada no cuentan | PASS |
| `ordenes`: `/rpgu admin orders` y cancelar con `confirm` | PASS |
| `sinstorage` y `sinmachines`: un arranque sin el plugin a mitad de un pedido | PASS: sin errores ni pérdidas. Sin Machines, al volver sigue; sin Storage, las máquinas se sueltan con lo que tenían y hay que vaciarlas o cancelar |
| Actualizar el mundo de la 5D y el de la 6B | PASS: 4 104 y 2 146 dispositivos, idénticos |
| Repetido de la 6B (`terminal`, `personas`, `dos`), la 6A (`red`), la 5D (`lejos`) y la fábrica de la 5A con su horno de varios bloques | PASS |
| Ocho pedidos de 10 000 en una red con 64 trituradoras (tope +1 ms por tick) | PASS: 3,72 ms de media contra 3,81 las mismas 64 trabajando solas |
| Calcular 60 procesadores cuánticos, fuera del hilo principal (tope 1 s) | PASS: 10 ms medido aparte; desde el menú no se distingue del tiempo de los clics, y el primero tras arrancar suma 0,2 s |
| Cliente 26.3: el procesador libre, trabajando y parado (libre y parado también de noche), un pedido de 16 procesadores avanzados hecho a mano, los menús de pedir, plan, otras maneras, pedidos, procesador y personas, y los dos botones de las máquinas | PASS |

- Encontrado y arreglado: al recoger lo hecho sin dar más trabajo en la misma vuelta no se guardaba la cuenta del pedido, y un reinicio ahí lo dejaba
  parado por «una parte perdida» que ya estaba hecha. Ahora todas las pruebas comprueban, en cada vuelta, que lo guardado es lo que hay.
- Encontrado y arreglado: una máquina que recibe sin parar nunca cedía el turno, porque el pedido se cansaba al minuto. El minuto cuenta solo si no trabaja.
- Encontrado y arreglado: un arranque sin Machines daba por perdidas las máquinas que trabajaban.
- Encontrado y arreglado en el cliente: un rastro amarillo de un píxel en el borde de la lista de personas.
- Menor, sin tocar: cuando falta mineral, el plan puede pedir el bloque (280 bloques de hierro en bruto) en vez del mineral suelto; con cualquiera de los dos sirve.
- Repetido con la base 1.3.0 unida a main (Lib 1.1.22 y el cambio de Cooking en `push`): `dos`, `cancelar`, `romper`, `mina`, `ordenes` y 7 de los cortes. Lo demás de la tabla es de antes de unir.
- Sin probar: un cofre en terreno de GriefPrevention, que este banco no tiene. Los permisos son los mismos de la terminal, vistos en la 6B.

### Trampas nuevas

- `execute if loaded` da falso en el chunk vecino de uno forzado, que sigue activo: para descargar de verdad hay que alejarse tres.
- Lo guardado va hasta `flush-seconds` por detrás; el banco lo tiene en 3 y los guiones esperan 4,5 s.
- Sembrar dos veces en el mismo mundo deja dos dibujos por máquina: al romperla parece que sigue ahí. Los ítems de la siembra son papel, no los de verdad.
- Tras `carga6c.js`, sembrar solo la zona pequeña deja 64 trituradoras reservadas para un pedido que ya no existe y «exacto» falla sin motivo. `qa6c.js siembra` limpia ya toda la zona.
- La carpeta de datos de una expansión se llama como su jar: al quitarla, filtrar por `.jar`.

## Fase 6B: discos y terminal (2026-12-29)

Banco: `E:\Dev\scratchpad\utilities-qa-6b-20261228`: `utilities-qa-6b` (Paper 26.1.2), `-v` (copia del mundo de la 6A), `-5` (copia del de la 5D) y `-cliente`
(26.3). Pasos en `scripts/qa6b.js`, `qa6b2.js`, `qa6b3.js`, `cortes6b.js`, `cortesterm6b.js`, `sube6b.sh`, `carga6b.js`, `perf6b.sh` y `cliente6b.js`.

| Paso | Resultado |
|---|---|
| `discos` y `terminal`: poner y quitar los ocho, frente, guardar una pila, una unidad, todo, buscar y sacar | PASS |
| `cien`: 100 000 objetos dentro y fuera | PASS: exactos |
| `raros`: 480 objetos distintos (encantados, con nombre, libros, cabezas, mapas) | PASS: vuelven con los mismos datos |
| `dos`: dos bots guardando y sacando lo mismo a la vez, 300 clics | PASS: 2 000 = 2 000 |
| `personas` y `gp`: mirar, guardar y sacar por separado, con el menú abierto; cajón de otra persona y cofre en terreno de GriefPrevention | PASS |
| `inalambrica`: ligar, 63 y 79 bloques, transmisor, 90, otro mundo | PASS |
| `energia` y `monitor`: sin energía no salen y se avisa; señal justo en su cantidad | PASS |
| `copias` y `restaura`: dos ítems iguales, y la base vuelta a una copia de antes | PASS: vale uno; el otro dice que es una copia |
| `suelo` y `rescate`: lava, fuego, tres TNT, cactus, sin caducidad; vacío y `restore` | PASS |
| `lejos`: sacar de una unidad sin cargar (150 ms) y monitor con la mitad de la red sin cargar | PASS: exacto |
| 14 `docker kill` poniendo y quitando discos | PASS: 14 exactos |
| 18 `docker kill` por la terminal, entre inventario, cofre, cajón y discos | 12 exactos; en 6, diferencia de lo último movido. En las 12 últimas se midió: 0,4 s como mucho |
| Actualizar el mundo de la 6A y el de la 5D (datos de la 1.1.0, mismo esquema que la 1.1.1), este sin Storage | PASS: todos los dispositivos, casillas, depósitos y cantidades idénticos, sin avisos |
| Repetido de la 6A (`mano`, `cofre`, `red`) y de la 5D (`almacen`, `lejos`) | PASS, salvo los armarios de `almacen`: el banco trae armarios viejos y con los jars de la 5D falla igual |
| 32 unidades llenas (16 128 tipos) en una red de 512 (tope 0,5 ms cerrado y 2 abierto) | PASS: 6,37 ms por tick cerrado y 6,75 abierto; sin ellas, 7,12 y 7,30. Abrir y leer, 1 s; sin ellas, 0,3 |
| 50 monitores en esa red (tope 0,5 ms) | PASS: 7,60 ms contra 7,12. Antes del arreglo, 9,28 |
| Cliente 26.3: la unidad por sus cuatro lados, encendida, apagada, de día y de noche; discos en la mano y en el suelo; monitor, transmisor y todos los menús | Bien. Discos e inalámbrica tapaban la esquina en la mano: más pequeños y vuelto a ver. Sin ver: una fila llena en la lista de personas y lo que se hace con Mayús |

- Encontrado y arreglado: partida la red, un monitor podía seguir contando la otra mitad; y cada monitor recorría la red entera por su cuenta para
  recordar los lejanos: ahora los de una misma red miran juntos.
- Los cortes con diferencia son los de `save-all`: Paper guarda a la persona al momento y la base, en el segundo. Es el riesgo aceptado en la 5D
  (`SECURITY.md`).
- Sin arreglar, menor: tras reiniciar, si quien puso el monitor no ha entrado y en la red hay cofres del juego, la señal se queda como estaba hasta que
  entre: no se puede preguntar a las protecciones.

### Trampas nuevas

- Con el disco en la mano, un clic en la unidad lo mete en vez de abrir el menú.
- Tres TNT abren el suelo del mundo plano y el ítem cae al vacío: hay que poner roca madre alrededor.
- GriefPrevention expulsa por entrar seguido y por muchas cuentas desde la misma IP: quitarlo en cuanto acabe `gp`.
- Las repeticiones de la 5D gastan el `CajonQA` (`plugins/CajonQA/config.yml`).

## Fase 6A: almacenes (2026-12-28)

Banco: `E:\Dev\scratchpad\utilities-qa-6a-20261228`: `utilities-qa-6a` (Paper 26.1.2) y `-cliente` (26.3). Pasos en `scripts/qa6a.js`,
`cortes6a.js`, `cortesbot6a.js`, `mina6a.js`, `mundo6a.js`, `lejos6a.js`, `version6a.js`, `carga6a.js` y `cliente6a.js`.

| Paso | Resultado |
|---|---|
| `mano` y `seis`: guardar y sacar por el frente, por cuartos, del compactador; de lado se recoge con todo dentro, en supervivencia y en creativo | PASS |
| `cofre` y `mejora`: páginas, arrastre, orden, guardado rápido, y de hierro a oro con todo dentro | PASS |
| `red`, `basura` y `xp`: tuberías, indexador, controlador, papeleras y tanque de experiencia | PASS |
| `cien`: 64 512 objetos dentro y 64 512 fuera de un barril | PASS: exactos |
| `dos`: dos bots en el mismo cajón y en el mismo cofre a la vez | PASS: exactos |
| `amigo` y `medidor` | PASS |
| `mina6a`: una mina de una hora (72 000 ticks) contra cajones | PASS: nueve materiales exactos y ninguna máquina con algo dentro |
| 20 `docker kill`: 10 entre piezas y 10 con un bot en cajón, cofre y tanque de experiencia | PASS: 20 exactos |
| `mundo6a`: pistones, TNT, creeper cargado, Wither, agua, tolvas, WorldEdit y GriefPrevention | PASS |
| `lejos6a`: sacar de cajón, barril, compactador, cofre de 270 y pared, cargados y no | PASS: 18 de 18 |
| Actualizar el mundo de la 5D, sin Storage y con él, y con RPGRoll-Lib 1.1.16 | PASS: 443 dispositivos, 125 casillas y 7 depósitos idénticos. Storage con la Lib 1.1.16 avisa y se desactiva |
| Repetido de la 5D (`almacen`, `muebles`, `lejos`) y de la 5B (`universal`) | PASS |
| Carga, tres jugadores: 500 cajones, 100 extractores y unas 400 tuberías | Vacío, 3,19 ms por tick; quieto, 4,69; con los extractores moviendo, 5,49 |
| 500 frentes quietos (tope 1 ms) | PASS: +0,4 ms. Antes de crearlos solo con alguien cerca, +1,8 |
| Indexador con 512 contenedores, la mitad cajones de cuatro | Cerrado, 4,73 ms de media; abierto y buscando, 5,01. Leerlos, 0,25-0,3 s; la primera vez tras arrancar, 1,9 s |
| Guardar un cofre de 270 lleno | 2,8 ms de media; antes 4,4, porque se reescribía entero |
| `fantasma`: doble clic con lag, el segundo contra el bloque que el cliente cree haber puesto delante | PASS: guarda los 300 |
| Cliente Java 26.3 en `-cliente` (`cliente6a.js`), 2026-12-28 | PASS: las trece piezas, los frentes por los cuatro lados, de día y de noche, la pared y la red; guardar, sacar y mantener el botón en supervivencia y en creativo; nueve menús dibujados; arrastrar, ordenar, buscar y pasar página en un cofre; sacar por el controlador |

- Encontrado y arreglado: la experiencia de un tanque no se guardaba a la vez que el jugador; la base no cargaba con una Lib anterior a la 1.1.19; un
  extractor sacaba dos veces lo mismo de un compactador; sacar de lejos justo cuando el chunk se descarga decía que aún se estaba cargando; y lo
  movido a mano podía quedar sin apuntar en la auditoría.
- Encontrado con el cliente y arreglado: los botones de buscar, ordenar y guardar de un cofre salían como marcos vacíos, y con lag el doble clic en un
  cajón solo guardaba la pila de la mano.
- Con el cliente no se probó lo que pide mantener Mayús (sacar de uno en uno, mejorar un cofre puesto) ni el doble clic rápido: la herramienta no
  llega. Los tres están probados con bots.
- Sin confirmar: que ningún tick suba más de 5 ms con el indexador. Hay ticks sueltos de 23 a 45 ms con el menú abierto y también cerrado, sin causa conocida.
- Sabido: lo borrado por la red en el último minuto no llega a la auditoría si el servidor muere de golpe, y el medidor de energía no cuenta la papelera.

### Trampas nuevas

- Los pasos de `qa6a.js` gastan lo sembrado: `siembra` antes de repetir `mano`.
- Las cantidades se vuelcan cada 30 s: leer la base antes hace creer que no se mueve nada.
- El banco va en `difficulty peaceful`: un zombi mató al bot a mitad de una prueba.
- El primer arranque de una copia del banco con SackResourcePack tarda minutos: copia el paquete archivo a archivo por la carpeta de Windows. RCON
  «clave rechazada» en ese rato solo quiere decir que aún no escucha.

## Fase 5A: tuberías de objetos (2026-12-26)

Banco: `E:\Dev\scratchpad\utilities-qa-5a-20261226`, Paper 26.1.2: `utilities-qa-5a` (copia del de la 4E, con GriefPrevention y WorldEdit) y dos ligeros,
`-a` y `-b`, para los cortes. Pasos en `scripts/qa5a.js`, `fabrica.js`, `cortes.js`, `carga5a.js` y `actualiza.sh`.

| Paso | Resultado |
|---|---|
| Cofres sin tuberías: 28 `docker kill` (sin guardar, tras `save-all`, en `save-all flush` y al descargar el chunk) | PASS: 28 exactos, con 248 correcciones |
| `fabrica corta`: 20 `docker kill` con la fábrica entera (cofre → trituradora → horno → cofre, seis líneas directas de 1 728, generador de carbón y horno industrial) | PASS: 20 exactos, objeto a objeto, con 657 correcciones |
| `doble`: cofre doble con cada mitad en un chunk y un corte a mitad | PASS: 1 280 de 1 280 |
| `menus`: filtro de 9 y de 27, tarjeta, cantidad, desgaste, estado, romper y volver a poner | PASS: 14 de 14 |
| `red`: tubería, interruptor (clic, señal y modelo), medidor y `admin network inspect` | PASS: 8 de 8 |
| `reparto`: por turnos, alta, baja y equilibrado con tres destinos | PASS: 7 de 7 |
| `cofres`: con llave, de botín, barril, trampa y cobre; alguien sacando con el cofre abierto; pistón, TNT y WorldEdit | PASS: 11 de 11 |
| `permiso`: cofre en el terreno de otra persona, con el dueño dentro y fuera, antes y después de `/trust` | PASS: 4 de 4; tras dar permiso tarda hasta un minuto |
| `actualiza`: mundo y base de la 1.0.0 vendida | PASS en Paper 26.3: 5 764 dispositivos, 12 591 casillas y 37 depósitos idénticos, copia de la base antes de migrar, límites añadidos a `config.yml` y una línea nueva mueve 640 de 640 (metida por la base: los bots no entran en 26.3) |
| Carga: 1 000 tuberías en una red, 50 extractores y 50 insertadores trabajando, 45 s | PASS: 2,30 ms de media; el mismo mundo sin ellos, 0,82 (+1,48; tope 2). p95 3,49. Movidos 70 704 objetos |
| Lo mismo, quieto | 1,44 ms de media, +0,62 sobre el mundo vacío: **no cumple el tope de 0,3**. No es la red: 1 100 modelos iguales invocados por comando, sin tuberías, dan 1,445. En JFR lo nuestro son unos 0,05 ms por tick. Es lo que cuesta enseñar un modelo por pieza, igual que en los cables |
| Quitar y poner la tubería del medio | PASS: el peor tick de los 45 s, 4,7 ms con todo incluido (tope 5) |

- Encontrado y arreglado: el primer reparto preparaba los 50 destinos en cada envío y subía los ticks 3,2 ms; ahora cada uno se mira cuando le
  toca. Raspar o encerar un cofre de cobre olvidaba su cuenta. Un extractor borrado con `/fill` o WorldEdit seguía sacando objetos sin verse
  hasta recargar el chunk; ahora se para (banco `fantasma`).
- Tras esos cambios se repitieron `reparto`, `menus`, `cofres` y diez cortes más con la fábrica entera, también exactos.
- **Cliente 26.3 (2026-12-26), PASS:** contenedor `utilities-qa-5a-cliente` (Paper 26.3-262, volúmenes `-5a-c`), escena de
  `scripts/cliente5a.js`. Vistos los tres extremos en las seis caras, las formas de tubería, el interruptor abierto y cerrado, la unión con una
  máquina y con un barril, de día y de noche; colocados a mano extractor, tubería e insertador contra dos cofres; los cuatro menús, la tarjeta,
  una marca y sus opciones.
- Encontrado en el cliente y arreglado: el destello nacía entre los dos bloques y no se veía; ahora sale por el borde de la junta. La fila de
  arriba del menú estaba vacía sin explicar nada; ahora un catalejo dice cómo elegir una marca.
- Sin ver en el cliente: Mayús+clic en los menús (lo cubren los bots) y dos jugadores a la vez.
- Si el servidor cae en los segundos siguientes a colocar un extremo, espera a que su dueño entre para volver a preguntar el permiso.

### Trampas nuevas

- Llenar un cofre por RCON y cortar enseguida no es una pérdida: Paper aún no lo había guardado. `save-all flush` antes de contar.
- Un mundo abierto con 26.3 deja a 26.1.2 parado en «Preparing spawn area», sin decirlo claro.
- El contenedor no trae `jcmd`: `Jfr.java` graba por JMX y `perfil.py` reparte las muestras.

## Fase 5B: conductos de fluidos y experiencia (2026-12-26)

Banco: `E:\Dev\scratchpad\utilities-qa-5b-20261226`, copia del de la 5A: `utilities-qa-5b` y `-a` (Paper 26.1.2), `-b` y `-cliente` (26.3). Pasos en
`scripts/qa5b.js`, `cortes5b.js`, `carga5b.js`, `act.sh` y `cliente5b.js`; `siembra.js` pone una escena entera por la base.

| Paso | Resultado |
|---|---|
| `liquidos`: bomba de agua y de lava en una red con lavadora, extrusora, generador de lava, destilador y tanque fijado a agua | PASS: 5 de 5, cada uno solo con lo suyo |
| `xp`: recolector → encantador, y alguien que mete y saca niveles | PASS: 5 de 5; 2 782 puntos de 2 782. Nada pasa al conducto de fluidos de al lado |
| `universal`: cofre → lavadora → cofre, bomba, acumulador, recolector y encantador con un solo tipo de conducto | PASS: 3 de 3 |
| `valvula`: cerrada, un líquido, límite y redstone | PASS: 6 de 6. Límite de 500: 509 mB por segundo en 31 s (+1,8 %; tope 5) |
| `menus`: medidor en tres redes, `admin network inspect`, vaciar y fijar un tanque, auditoría | PASS: 7 de 7 |
| `cortes5b`: veinte `docker kill` (la mitad tras `save-all` o en `save-all flush`) con agua, experiencia y lava moviéndose y objetos por el universal | PASS: 20 exactos, mB por líquido y objeto a objeto |
| Repetido de la 5A: `red`, `reparto`, `menus`, `cofres` y cinco cortes con la fábrica entera | PASS: 40 de 40 y 5 exactos |
| Actualizar desde el mundo de la 5A y desde la 1.0.0 vendida (Paper 26.3) | PASS: 1 174 y 5 764 dispositivos, 9 y 12 591 casillas y 37 depósitos idénticos |
| Carga: 1 000 conductos de fluidos y 100 tanques trabajando, 45 s | PASS: 3,80 ms de media; la misma zona sin ellos, también recién arrancada, 2,72 (+1,09; tope 2) |
| Lo mismo con el universal | PASS: 3,76 ms (+1,04) |
| Quieto, en JFR | PASS: ninguna de 175 muestras en las redes de conductos; todo el plugin, 0,12 ms por tick con otras escenas activas. Los modelos cuestan lo mismo que en la 5A |
| Quitar y poner el conducto del medio, diez veces | PASS con reserva: el peor tick, 8,25 ms con todo incluido, 4,6 sobre la media (tope 5). Este equipo tenía otra carga: quieto y sin tocar nada, el peor fue 7,5 |

- Encontrado y arreglado: la bomba colgaba también de los conductos de experiencia; la válvula decía que rechazaba un líquido mientras dejaba pasar
  el elegido; y el medidor decía «nada le da a esta red» cuando la válvula ya había gastado lo de ese segundo.
- **Cliente 26.3 (2026-12-26), PASS:** los tres conductos sueltos, en línea, en cruz y subiendo, junto a la tubería y el cable, de día y de noche; el
  universal con una pieza distinta en cada cara; la válvula abierta y cerrada, tumbada y en vertical; los menús de la válvula, del tanque y del
  medidor; y un universal colocado a mano, que se une al de fluidos.
- Sin ver en el cliente: vaciar un depósito con Mayús y clic derecho (lo cubren los bots) y dos jugadores a la vez.
- Sabido, de antes de esta fase: si se borra una pieza con `/fill` y se pone otra en el mismo sitio antes de recargar el chunk, el modelo viejo se queda.
  Se quita con `/kill` en esa entidad.

### Trampas nuevas

- La bomba y los recolectores no trabajan sin su dueño conectado: en el banco hace falta el bot dentro.
- Un anillo de dos tanques iguales no prueba nada al cortar: lo que va vuelve en el mismo tick. Hace falta una válvula en la vuelta.
- Comparar ticks solo entre arranques iguales: recién arrancado, el mismo mundo cuesta 1 ms más.

## Fase 5D: indexador (2026-12-26)

Banco: `E:\Dev\scratchpad\utilities-qa-5d-20261226`, copia del de la 5C: `utilities-qa-5d`, `-a` y `-b` (Paper 26.1.2) y `-cliente` (26.3). Pasos en
`scripts/qa5d.js`, `cortes5d.js`, `carga5d.js` y `cliente5d.js`. Dos plugins de prueba: `cajon/` (un contenedor con 100 000 esmeraldas) y `lentos/` (dice en qué
se va cada tick de más de 20 ms).

| Paso | Resultado |
|---|---|
| `almacen`: 40 contenedores, cuatro armarios, un cajón y uno en el Nether; totales contra lo sembrado, buscar, sacar uno, una pila y todo | PASS: 53 objetos y 6 408 unidades exactos |
| `idioma`: «hierro», «ferro» e «iron», cada uno con su idioma | PASS: los tres objetos de hierro |
| `cajon`: Mayús y clic con 100 000 dentro | PASS: 2 304, lo que cabe |
| `shulker`: romperla justo después de sacar; sacar de un armario que otro tiene abierto | PASS |
| `lejos`: un cofre del Nether y otro a 20 chunks sin nadie allí | PASS: salen marcados, llegan en 0,2-0,3 s y el chunk se suelta |
| `cortado`: tubería quitada a mitad de camino con el cofre sin cargar | PASS: dice que ya no está unido, no saca nada y desaparece |
| `apagado`: un armario lejano tras un apagado normal | PASS: se recuerda y se saca |
| `dos`: dos bots sacando lo mismo a la vez | PASS: 1 728 = 584 + 1 144 |
| `amigo` y `gp`: alguien de confianza, y un cofre en una reclamación de GriefPrevention | PASS: ni lo lejano, ni coordenadas, ni lo de la reclamación |
| `medidor` y `/rpgu admin network inspect` | PASS |
| `cortes5d`: 30 `docker kill` sacando sin parar, 16 de cofres y armarios cargados y 14 de uno lejano | PASS: 23 exactos y 7 con diferencia, toda de lo pedido en el último segundo (como mucho 128 bloques) |
| Repetido: 5C `mina`, `puente`, `inalambrico` y `senales`, 5B `universal`, y cinco cortes con la fábrica entera | PASS; 5 exactos |
| Con RPGRoll-Lib 1.1.16 y 1.1.18 y Furniture 1.1.14 | PASS: arranca sin errores; los armarios no salen |
| Actualizar desde la 1.0.0 vendida (Paper 26.3) y desde el mundo de la 5C | PASS: 5 764 y 254 dispositivos, casillas y depósitos idénticos |
| Carga: 512 cofres dobles llenos (27 648 casillas) | PASS: con el menú cerrado, 0,05 ms por tick (tope 0,1); abriendo, buscando y sacando sin parar, 5,0 ms en el peor tick (tope 5) |
| Lo mismo recién arrancado | La primera apertura cuesta dos ticks de 25-35 ms: Java en frío. Leer los 512 tarda 4 s la primera vez y 1 s después |
| Descargar un chunk con 20 cofres recordados | PASS: unos 1,6 ms de media (tope 2); la primera vez, más |
| Cliente Java 26.3 en `-cliente` (`cliente5d.js`), 2026-12-27 | PASS: el modelo por todos sus lados, de día y de noche; brazos a cofre, doble, trampa, cobre, barril, shulker y cómoda, también hacia arriba; los dos menús dibujados; «hierro» y «corazon» encuentran por el nombre en español; sacar una pila, uno y lo de la cómoda. Mayús y clic, solo con bots |

- Encontrado y arreglado: el menú abierto no se refrescaba; un cofre ya olvidado seguía en la lista; una caída duplicaba lo sacado de un cofre cuyo chunk
  se había descargado y vuelto a cargar enseguida (se borraban apuntes que el disco aún no tenía); y mirar 512 cofres costaba 17 ms
  cada 5 s.
- Encontrado en el cliente y arreglado: la lupa dibujada no era un botón y la búsqueda iba en un catalejo al lado. Ahora se busca con la lupa.
- Sabido: el contenedor de otro plugin se puede abrir a mano en los milisegundos en que se compara al cargarse.
- Sabido: una shulker puesta por un dispensador, o un cofre puesto por un comando, no redibuja el brazo hasta el siguiente cambio al lado.
- Sabido, de la 1.0.0: `BukkitWorldAccess.powered` puede cargar el chunk vecino de una pieza que está en el borde de lo cargado.

### Trampas nuevas

- El planificador da a cada tarea los ticks transcurridos, no la hora.
- Los guiones gastan lo sembrado: `almacen` solo vale después de `siembra` y `muebles`. `/fill` no borra los armarios de Furniture, solo su bloque.
- Un mundo abierto en 26.3 no arranca en 26.1.2: se queda en «Preparing spawn area».

## Fase 5C: enlaces y señales (2026-12-26)

Banco: `E:\Dev\scratchpad\utilities-qa-5c-20261226`, copia del de la 5B: `utilities-qa-5c` y `-a` (Paper 26.1.2), `-b` y `-cliente` (26.3). Pasos en
`scripts/qa5c.js`, `cortes5c.js`, `carga5c.js` y `cliente5c.js`; `siembra.js` pone también escenas en el Nether.

| Paso | Resultado |
|---|---|
| `mina`: cofre, tanques de agua y experiencia y batería en el Nether surten máquinas del mundo principal | PASS: 6 de 6; todo exacto |
| `parar`: se descarga un lado y luego el otro | PASS: 6 de 6; motivo correcto, nada se pierde y sigue solo |
| `puente`: sentido, los cuatro botones, marcas y redstone | PASS: 13 de 13 |
| `inalambrico`: tres receptores, uno a 600 bloques, soltar | PASS: 11 de 11. 60 objetos en tandas de 16: 28, 16 y 16 |
| `amigo`: menú, lista y medidor de alguien de confianza | PASS: ninguna coordenada en 81 textos |
| `mundos`: quitar un mundo de la lista con `/rpgu reload` y devolverlo | PASS |
| `senales`: 200 cables con bloque de redstone, palanca, repetidor y detector; una máquina y una válvula al final | PASS: 15 de 15; como mucho 1,3 s hasta ver el modelo |
| `medidor` y `/rpgu admin network inspect` con un puente | PASS |
| `cortes5c`: 25 `docker kill` con los dos mundos trabajando, diez de ellos con la energía a medio pasar | PASS: exactos en mB, puntos, objetos y RE |
| Repetido de la 5B: `liquidos`, `xp`, `universal`, `valvula` y `menus`, y cinco cortes con la fábrica entera | PASS: 26 de 26 y 5 exactos |
| Actualizar desde el mundo de la 5B y desde la 1.0.0 vendida (Paper 26.3) | PASS: 1 271 y 5 764 dispositivos, 16 y 12 591 casillas, 62 y 37 depósitos idénticos |
| Carga: 100 enlaces pasando objetos, agua y energía (1 200 piezas) y 1 007 cables de señales, 40 s | PASS justo: 4,45 ms de media; la misma zona vacía, 2,46 (+1,98; tope 2). Recién arrancado, 4,49 y luego 4,13 |
| Lo mismo quieto | 4,30 ms; casi todo es enseñar 2 200 modelos. En JFR, las señales gastan 0,15 ms por tick con los 1 007 apagados, el peor caso (tope 0,1): es el juego mirando la redstone |
| Partir y unir la red de 1 007 cables, y poner y quitar un transmisor, diez veces | PASS: el peor tick, 8,0 ms, 3,7 sobre la media (tope 5) |
| Cliente Java 26.3 en `-cliente` (`cliente5c.js`) | PASS: las cinco piezas por todos sus lados, de día y de noche; lo que trabaja y la señal encendida brillan, lo parado y lo apagado no; los menús de puente, transmisor, receptores, receptor y los dos del conector, dibujados y alineados |

- Encontrado y arreglado: una caída duplicaba la energía recién pasada por un enlace, porque se guardaba un lado sin el otro; los turnos de una red
  volvían a empezar al cargar cualquier chunk con tuberías (era de la 5A); y la cola del planificador miraba todos los dispositivos en cada tick.
- Sabido: el transmisor y el receptor inalámbricos enseñan vacío el hueco del botón enviar o recibir, que solo tiene el conector.
- Sabido, de la 5A: si un cofre que ya usaban las tuberías se cambia por otro con `/fill` o WorldEdit y el servidor se cae antes del siguiente
  autoguardado, lo movido en ese rato puede perderse o duplicarse. Romperlo y ponerlo a mano no tiene ese problema.

### Trampas nuevas

- `L.sql` copia la base entera y bloquea a los bots: varias seguidas los desconectan. Tras `guarda()` se copia una sola vez.
- Remontar la escena de cortes con `/fill` deja apuntados los cofres viejos: hay que hacer `save-all flush` antes de cortar.
- Cubos morados en el cliente: `public-url` de SackResourcePack apuntaba al puerto del banco anterior; solo se lee al arrancar.
- El detector necesita su bloque (`target`) y elegir qué cuenta; de fábrica cuenta jugadores.
