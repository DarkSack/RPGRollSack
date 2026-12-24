# RPGRoll-Traders: cómo retomar el trabajo

Punto de entrada para una sesión nueva. Actualizado el 2026-12-22. Si algo de aquí no cuadra con `git log`, manda git.

## Dónde está

| Fase | Versión | Estado |
|---|---|---|
| 2, comercio | 0.1.0 | Hecha (`docs/traders/QA-fase2.md`) |
| 3, aparición y cuerpos | 0.2.0 | Hecha, en `main` y GitHub (`f2f237da`); banco y cliente bien (`docs/traders/QA-fase3.md`) |
| 4, stock, precios y arbitraje | 0.3.0 | Hecha, en `main` y GitHub; banco y cliente bien (`docs/traders/QA-fase4.md`) |
| 5, reputación y facciones | 0.4.0 | Hecha, en `main` y GitHub; banco (`docs/traders/QA-fase5.md`) y cliente bien |
| 6, contratos y tableros | 0.5.0 | Hecha, en `main` y GitHub (`a77d7c33`; arreglos del cliente, `4f36f754`); banco y cliente bien (`docs/traders/QA-fase6.md`) |
| 7, objetos, modelos y menús | 0.6.0 y 0.6.1 | Hecha, en `main` y GitHub (`236a7447`); banco y cliente bien (`docs/traders/QA-fase7.md`) |
| 8, integraciones | 0.7.0 | Hecha, en `main` y GitHub; banco bien (`docs/traders/QA-fase8.md`), sin cliente |
| 8, puestos de jugador | 0.7.1 | Hecha, en `main` y GitHub (`6ca7e516`); banco y cliente bien (`docs/traders/QA-fase8.md`) |
| 9 | 0.8.0, 0.9.0 y 1.0.0 | Plan aprobado por Sack el 2026-12-22 (`docs/superpowers/plans/2026-12-22-traders-fase9-version-1.md`); 0.8.0 hecha, en `main` y GitHub (`4fa6bc9a`); banco y cliente bien (`docs/traders/QA-fase9.md`); 0.9.0 hecha, en `main` y GitHub (`88eda5d8`); banco y cliente bien (mismo informe); 1.0.0 hecha, en `main` y GitHub (revisión `3e5d2f76`); banco y cliente bien (mismo informe); a la venta |

**A la venta desde el 2026-12-23:** 9.99 USD / 199.99 MXN, versión 1.0.0 (`573d4443`), ficha en tres idiomas con 10 imágenes (código de la
tienda `ec80fd1`). Documentación publicada en https://docs.sackito.online/traders (`2bfbe0b`). Desplegada en main el mismo día (`sackito-network`, `infra/vps/despliegues/2026-12-23-traders-100`). Vista allí con el cliente: cuatro
comerciantes, sus menús y una compra. Los tres fijos están puestos en el spawn del survival
y siguen ahí tras los reinicios de main. La licencia solo de Traders, probada con la 1.0.1 (`docs/traders/QA-fase9.md`).

**1.0.2, publicada en la tienda el 2026-12-23** (`af6e9414`, catálogo `a1ac881`): suben la pluma de fénix y el orbe antiguo
(`docs/traders/CHANGELOG.md`). Puesta en el servidor esa noche: carga en el reinicio de las 05:20 del 24; falta mirarla allí.

**1.0.1, publicada en la tienda el 2026-12-23** (`148059a0`, catálogo `837de5f`): los cuatro nombres grises en blanco
(`docs/traders/CHANGELOG.md`). En el servidor sigue la 1.0.0, con esos nombres ya cambiados a mano.

## Siguiente paso

La fase 8 va en dos entregas; su plan, aprobado el 2026-12-21, es
`docs/superpowers/plans/2026-12-21-traders-fase8-integraciones-puestos.md`. No toca ningún otro módulo.

- **0.7.0, integraciones (tareas 1 a 7):** hecha y probada en el banco, en SQLite y MariaDB.
- **0.7.1, puestos de jugador (tareas 8 a 11):** hecha y probada en el banco, en SQLite y MariaDB, y con el cliente. Trae el puesto
  comercial, el cofre comercial y la licencia, y tres menús.
- **Fase 9, 0.8.0 (tareas 1 a 6):** hecha el 2026-12-22 y unida a `main` ese día; probada en el banco y en el cliente. Plan:
  `docs/superpowers/plans/2026-12-22-traders-fase9-version-1.md`.
  La herrera se ve bien con el paquete; sin él, morada y negra. Decisión de Sack (2026-12-22): el paquete es obligatorio
  (`distribution.required: true` en SackResourcePack; en main ya lo era desde el 2026-11-03). No se usa MineSkin.
- **Fase 9, 0.9.0 (tareas 7 a 10):** los 20 comerciantes, con sus precios, dos tableros más, el silbato, la moneda del vacío, 13 skins y tres
  modelos. Hecha el 2026-12-22 y unida a `main` ese día. Probada en el banco (SQLite) y en el cliente ese día (tarea 11): solo
  hubo que arreglar la auditoría de arbitraje (`13fd65d1`).
- **Fase 9, 1.0.0 (tarea 12):** hecha el 2026-12-22 y unida a `main` ese día. No cambia el código: textos repasados, página de docs en tres idiomas,
  README y versión. Sigue la tarea 13; cada punto pide su OK.
  Revisión de todo lo cambiado desde la 0.7.1 (2026-12-22): dos fallos corregidos con su prueba. Al comprar menos de lo pedido no se
  decía cuánto se había hecho, y el editor guardaba vacío un libro con varios encantamientos o una caja llena. 6236 pruebas del
  repositorio en verde antes de corregirlos, y 1049 de Traders después. Vistos los dos en el cliente el
  2026-12-23. El jar de venta está en `E:\Dev\scratchpad\shop-structures\.rel\jar-traders100`; con licencia arranca y
  comercia. Precio decidido por Sack: 9.99 USD / 199.99 MXN. Siguen las capturas y la tienda.
- **Precio de las rarezas del vacío (1.0.2, decidido por Sack el 2026-12-23):** la pluma de fénix pide 60 monedas y el orbe antiguo, 120 (antes 25
  y 25). En una visita se juntan 42 como mucho. Economy los vende a 140 000 y 500 000. Van una vez por jugador.

**Menús.** Sack pidió el 2026-12-19 no olvidar ninguna GUI. Están todas las de la spec (§11.3). Detalles por pulir: final de
`QA-fase4.md`.

«Hacer» una GUI incluye dibujar su fondo. Los veintidós menús y el cofre comercial lo tienen (vista previa en
`docs/traders/arte/menus.png`): los genera `tools/traders/menus.py`, viajan en el jar (`resourcepack/`, namespace
`rpgroll_traders`) y `menus.pack: auto` los usa para quien tiene cargado el paquete de SackResourcePack. Cada menú nuevo necesita su entrada en
`MENUS`, su `ID` y su línea en `MenuArtTest`, que compara las casillas pintadas con las de Java. Vistos en
el cliente 26.3: los diecinueve primeros, el 2026-12-21 (`QA-fase7.md`), y los tres del puesto, el 2026-12-22 (`QA-fase8.md`). Un
icono que deba brillar no puede ser un cofre: el cliente no le dibuja el brillo. El cofre comercial es el barril de verdad: su
fondo (`stall_chest`) va en el título, al abrirlo (`BlockListener.onOpen`). Visto en el cliente el 2026-12-22.

Que exista este archivo no es permiso para compilar ni subir nada.

## Fase 9: lo que se decidió al programar

- Comprar 64 es un solo cobro, una sola entrega y una fila del diario con `times` (esquema v7). Si no alcanza para todas, se hacen las que
  se pueda y se dice por qué no hubo más. Un cupón se gasta por compra, no por unidad.
- Un intercambio con `plugin:` no existe si ese plugin no está activo, y no avisa. Se mira al recargar y en el primer tick.
- `requires.season` sin RPGRoll-Seasons no se cumple nunca. `kind: RANDOM` se rechaza: para eso está `rotation`.
- Las pociones y los libros van como `potion:`, `splash_potion:`, `lingering_potion:` y `book:<encantamiento>/<nivel>`.
- **Precios del catálogo.** Salen de lo que cobra la tienda de fábrica de Economy (`buy`, por unidad): lo que vende un comerciante, `base`
  90 %, `min` 55 % y `max` 180 %; lo que compra, 36 %, 18 % y 50 %; lo que vende el contrabandista, 130 %, 90 % y 200 %. Con 1 decimal por
  debajo de 20 y enteros desde ahí. Así, ni con todos los descuentos se compra algo por menos de lo que otro paga. Lo vigilan
  `BalanceTest` (lo que no sigue la regla va en su lista, con el motivo) y `ArbitrageAuditTest`, con las recetas de Minecraft de
  `src/test/resources/recetas.txt`: las que llevan a algo que compra un comerciante o la tienda. Si se compra algo nuevo, añadir las suyas.
- Skins: `models/skins/<nombre>.yml` usa `texture` si SackResourcePack reparte el paquete de Traders; si no, `value` y `signature`; si no,
  el `fallback-body`. Las dibuja `tools/traders/skins.py` (vista previa en `docs/traders/arte/skins.png`).
- La v7 lleva también el índice `tx_journal_totals`, con todas las columnas de `SqlTradeStore.TOTALS`. Si la consulta del monitor gana una
  columna, el índice también: `MigrationsTest` lo vigila.
- El repaso de seguridad está en `docs/traders/SEGURIDAD.md`.

## Fase 8: lo que se decidió al programar

- Cada plugin externo tiene una sola clase puente en `integration/` (o `item/`) y una línea en `integrations.yml`, que la apaga.
  `IntegrationsTest` exige que las dos listas coincidan. Los cambios de ese archivo necesitan reiniciar.
- Eventos del mundo: `/rpgtraders event <mundo> <evento> [duración|stop]`. Viven en memoria: un reinicio los termina. Repetir la
  orden alarga, no duplica. Seasons no avisa de los suyos: los lanza con su componente `COMMAND`.
- La acción `TRADER` de Dungeons pone uno por partida y comerciante. Con `x`, `y`, `z` usa las coordenadas del archivo de la
  mazmorra (sirve en instancias); sin ellas, donde pasó la acción. Se va al acabar la partida, mirado cada segundo.
- `CLEAR_DUNGEON` sale de comparar cada segundo lo que Dungeons guarda de cada jugador conectado. Lo completado antes de entrar, o
  mientras se está fuera, no cuenta.
- Las construcciones de Structures llegan por su módulo `traders`. Las que dejan de avisar 30 s (chunk descargado) no cuentan. El
  comerciante sale dentro o a 8 bloques. Structures no deja quitar un módulo: tras recargar solo Traders hay que reiniciar.
- Un puesto enseña una tienda de RPGRoll-Economy; el dinero, los impuestos y las existencias los lleva Economy. Su comerciante no se
  guarda en la base: cada segundo se repone si el bloque y la tienda siguen, y se llama como la tienda.
- Sin Economy (o mientras arranca) un puesto conserva la tienda elegida. Si la tienda se borró, se queda sin ninguna.
- Al comprar en un puesto se paga el precio visto o uno menor. Si subió, no se compra y se vuelve a la lista, para que un doble clic
  no acepte el nuevo. La lista enseña el nombre del ítem, no el que le puso quien vende.
- El cofre comercial va pegado a un puesto propio, uno por puesto, y solo repone líneas que la tienda ya tiene. Hay que quitarlo antes
  que el puesto. Si algo borra el puesto sin avisar (WorldEdit), el cofre queda como un barril cualquiera.
- El cofre lo guarda el chunk y la tienda, el archivo de Economy. Tras una caída a mitad, lo que pasó desde el último guardado del
  chunk puede volver a estar en el cofre.
- `rpgtraders.admin.stalls` permite quitar puestos y abrir cofres de otros.
- ItemsAdder, Oraxen y Nexo están hechos contra su API publicada y sin probar: no hay copia de ellos en el banco.

## Fase 7: lo que se decidió al programar

Además de las quince decisiones del plan:

- Un objeto propio lleva su marca en el PDC: cambiar su nombre, material o modelo en `items.yml` no estropea los repartidos.
- Un intercambio que pide un objeto que no existe avisa la primera vez que se mira, no al cargar: otros módulos registran sus
  ítems después.
- El tablero de bloque se abre aunque una protección niegue el clic. Los demás objetos hechos de un bloque no se pueden poner.
- El mapa señala también a los «uncommon»: de fábrica no hay ninguno más raro en el mundo normal.
- El editor guarda con el mismo parser que carga: si algo no vale, no toca el archivo y dice qué es. Conserva los comentarios.
  Recarga solo comerciantes, intercambios y facciones, y busca arbitraje 30 s después del último cambio.
- Cambiar un precio ensancha sus límites si se sale; uno fijo (mínimo igual a máximo) sigue fijo. 0 quita el dinero.
- Un comerciante apagado no se ve, no aparece y deja de vender en las tiendas que ya estén abiertas.
- El monitor suma todo el diario de los últimos 7 días sin índice propio: con 100 000 filas tarda alrededor de 1 s, sin parar el
  servidor.
- En los `lang/`, `on` y `off` no valen como clave: YAML los lee como verdadero y falso.

Por pulir: cada cambio del editor rehace los cuerpos de todos los comerciantes puestos, que parpadean un instante.

## Fase 6: lo que se decidió al programar

Además de las decisiones del plan:

- Traders lleva los plazos y los pagos; las misiones de Quests (`traders_<encargo>`) solo cuentan el progreso. Sin Quests, los
  tableros solo ofrecen entregas.
- Antes de pagar una misión se guarda como hecha: ante un corte se puede perder un pago, pero nunca se paga dos veces.
- Un contrato cancelado (se borró del YAML, o falta Quests) no castiga ni cuenta como hecho.
- Una entrega se hace en el tablero donde se aceptó, aunque ese día ya no salga: desde el tablero, botón «Encargos».
- Quests no sabe quitar una misión: la de un encargo borrado queda hasta reiniciar, y `/quest list` enseña todas las de los
  contratos. Nadie puede empezarlas con `/quest start`, porque piden `rpgtraders.internal.contract`.
- Cosechar cuenta una lista fija de cultivos (`GoalListener`): uno nuevo de Minecraft hay que añadirlo.
- Traders añade a Quests cinco objetivos que no trae: `HARVEST_CROP`, `CRAFT_ITEM`, `COOK_ITEM`, `KILL_RPG_MOB` y
  `TRADE_WITH`. Sirven también en las misiones del admin.
- Una entrega o misión terminada entre el vencimiento y la revisión de cada minuto se paga.
- El goblin aparece al azar y se va. Para que su tablero no dependa de encontrarlo, un NPC con
  `rpgtraders board mina {player}`.

## Fase 5: lo que se decidió al programar

Además de las decisiones del plan:

- `closed` solo vale en los niveles más bajos y seguidos: así hay un único punto al que se vuelve al recuperarse.
- La recuperación de un nivel cerrado cuenta fracciones de día y se calcula al mirar los puntos; no hay ninguna tarea.
- El reloj del servidor puede ir hacia atrás: ni el tope diario ni la visita diaria vuelven a empezar.
- El Reino de RPGRoll-Ascension se llama `kingdom` por dentro, no `reino`; `ascension-faction` respeta las mayúsculas.
- Toda entrada a una tienda (clic, comando o NPC) pasa por `ShopDoor`, que saluda, cuenta la visita o echa al hostil.
- Solo `AscensionLink` y `QuestReputationListener` nombran clases de Ascension y Quests; una prueba lo vigila.

## Fase 4: lo que se decidió al programar

Además de las decisiones del plan:

- El bloque `stock` de un intercambio sustituye entero al del comerciante y tiene que decir su `scope`.
- El tope de reventa usa siempre `max-discount`, no el descuento de cada jugador: si no, uno con carisma compraría barato para
  que otro revendiera. Revender al mismo comerciante paga como mucho el 54 % del precio base.
- Con `on-cycle: disable` se corta el último intercambio de cada vuelta, el que paga. Cada búsqueda parte de cero, así que
  corregir el YAML y hacer `reload` lo devuelve. Las vueltas cortadas se siguen enseñando.
- La búsqueda no mira los `UNIQUE`, los regalos, el combustible, el dinero que pida una estación de Crafting ni los
  recipientes que devuelve una receta.

Buscar arbitraje ocupa el hilo principal unos 100 ms al arrancar y en cada `reload`.

## Documentos

- Diseño: `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md`. Manda sobre los planes.
- Auditoría de lo que ya había: `docs/superpowers/specs/2026-12-13-traders-auditoria.md`.
- Planes: `docs/superpowers/plans/*traders*`.

## Dónde y cómo trabajar

- Worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nunca en `E:\Dev\RPGRoll` (es `main`).
- Pruebas: `./gradlew :traders:test --offline -q`. El 2026-12-21: 979 del módulo y 5597 de todo el repositorio.
- Jar de desarrollo, con OK: `./gradlew :traders:assemble -Prpgroll.dev=true --offline -q`. Sale en `traders/build/libs/`.
  Se salta la licencia: nunca a producción ni a la tienda.
- Jar de venta, con OK: siempre desde un worktree nuevo del commit. La 1.0.0 lleva los YAML en CRLF y esta carpeta los tiene en LF: compilado
  aquí, todos los YAML editados por los compradores saldrían como «versión nueva».
- Todo en español. Sin subagentes. Sin líneas de atribución en los commits.

**Cada cosa pide su propio OK de Sack:** compilar un jar, push, unir a `main`, jar de venta, tienda, docs, desplegar, y
usar su cliente de Minecraft. Los tests y los commits locales, no.

**Al unir a `main`:** otras sesiones también lo mueven. Comprobar antes que `main` y `github/main` siguen donde se esperaba,
correr toda la suite después de unir, y no encadenar el push tras un `| tail`. Modelo:
`E:\Dev\scratchpad\traders-qa\subir-main.sh` (lleva un commit fijo en `ESP`: cambiarlo).

## Banco de pruebas

`E:\Dev\scratchpad\traders-qa`, contenedores `traders-qa` (Paper 26.1.2) y `traders-qa-maria`. Están parados. Desde Git Bash:

```bash
cd /e/Dev/scratchpad/traders-qa
export NODE_PATH=E:/Dev/SackitoNetwork/e2e/bot/node_modules QUIET=1 SQL=maria
docker start traders-qa-maria; sleep 8
node -e "require('./scripts/lib').start().then(()=>process.exit(0))"
MODO=eco node scripts/qa.js goblin dinero       # fase 2; la moneda activa es Economy
node scripts/qa3.js poner modelo                # fase 3
node scripts/qa4.js pon global rotacion quita   # fase 4
node scripts/qa5.js pon precios hostil quita    # fase 5; `enlace` pide RPGRoll, Ascension y Quests
node scripts/qa6.js pon cumple+lleno quita      # fase 6; pide Quests (sin el núcleo). `a+b` = a la vez
node scripts/qa7.js pon menus editor quita      # fase 7; pide Quests y Mobs
node scripts/qa8.js pon reinicio estacion evento temporada+obra+mazmorra+papi quita  # fase 8; `CAIDA=1 … mazreinicia` mata el servidor
node -e "require('./scripts/lib').stopClean().then(()=>process.exit(0))"
docker stop traders-qa-maria
```

- La configuración activa es la de MariaDB. Las dos están en `no-usados/config-{maria,sqlite}.yml`; con SQLite, quitar
  `SQL=maria`.
- Los guiones de las fases 2 y 3 esperan precios fijos: en `economy.yml`, `stock-factor: 0` y `demand.enabled: false`.
- RPGRoll, Ascension y Quests están apartados en `no-usados/nucleo5/`. Con los tres, a un jugador nuevo se le abre la
  pantalla de crear personaje encima de cualquier menú. Para la fase 6 basta copiar Quests solo a `server/plugins/`.
- `scripts/tanda6.sh` es la tanda completa; empieza con MariaDB, Quests puesto y `qa6.js pon` hecho. Antes de `qa5.js gana`
  hay que vaciar `reputation`, o la jugadora no empieza de cero.
- `scripts/tanda8a.sh` y `scripts/tanda8b.sh` son las tandas de la 0.7.0: la segunda repite las fases anteriores en las dos bases.
- `scripts/qa9.js` prueba los puestos. `scripts/tanda9.sh [maria]` es su tanda y `scripts/tanda9b.sh`, la regresión de la 0.7.1 en las
  dos bases (termina con MariaDB como configuración activa).
- `scripts/qa10.js` prueba la 0.8.0. `zonasantes`, parar, `zonas`, copiar los jars de `no-usados/protecciones/`, arrancar, `protege natural`:
  las protecciones. `monton` y `desmonta`: 50 puestos y 30 comerciantes. `DIAS=90 … millon`: el monitor. `scripts/tanda10.sh` es la
  regresión, por tramos: se retoma sola y salta los que estén en `resultados/tanda10.hechos` (borrarlo para empezar de cero).
- `scripts/qa11.js` prueba la 0.9.0; pide `resultados/catalogo.json` (`scripts/catalogo.py <jar>`). `fabrica reales pon trades trato libro quita`,
  `estaciones tableros bloques`, `modelos evento cuerpos recoge mazmorra`, `aparece` (reinicia dos veces) y `solo` (sin Economy; `MONEDA=1` compra
  con Vault). `arbitraje` necesita los jars de `no-usados/recetas/` y `pon`. En el cliente, `scripts/cliente11.js escena | mira <0-5>`.
- `scripts/qa12.js` prueba los dos arreglos de la 1.0.0 y `scripts/cliente12.js` los monta en el cliente. Para probar el contenido exacto del jar
  de venta sin licencia se usa ese mismo jar con `LicenseBuild` y `LicenseGate` del de desarrollo (`no-usados/100/`).
- Arrancar el banco 26.1.2 con todos los plugins ha reiniciado la PC. Aligerado aguanta: apartar FreeMinecraftModels, Mobs, Structures, Dungeons,
  NPCs, Guilds y PlaceholderAPI, y `docker update --cpus 2 traders-qa`.
- Los modelos en el banco 26.3: copiar los dos jars de `no-usados/modelos-263/pocos/` (Mobs 1.4.0, con menos modelos) y añadir en `external-packs` de
  SackResourcePack la salida de FreeMinecraftModels, excluyendo los modelos de mobs. Con los de Mobs 1.8.0 la PC se reinició dos veces. El
  contenedor `traders-qa263` está limitado a 3 procesadores por eso (`docker update --cpus`).
- `E:\Dev\scratchpad\traders-qa-b` (contenedor `traders-qa-b`, puertos 25757 y 25758) es una copia con SQLite. La PC se reinicia de golpe con
  facilidad: un solo servidor a la vez.
- Los jars de Dungeons, Structures y Mobs de la tienda piden licencia en el banco. Los de desarrollo salen al compilar Traders con
  `-Prpgroll.dev=true`, en `<módulo>/build/libs`.
- Un solo Minecraft de prueba a la vez (regla de Sack). `scripts/cofre080.ps1` enseña cómo usar el que esté abierto en su menú: espera a que
  nadie toque la PC, se mueve con Tab e Intro mirando qué botón está marcado y lo deja en el menú principal.
- `qa4.js limites` solo pasa una vez al día por base: los límites diarios y los `UNIQUE` se guardan.
- `lib.js` `start()` espera un «Done» nuevo: llamarlo solo con el contenedor apagado.
- Cada guion deja filas (reputación, demanda, buzón, comerciantes puestos) que hacen fallar al siguiente: vaciar esas tablas
  entre tandas. `scripts/compara-jar.py` dice qué YAML del banco no son los del jar.
- Si la PC se reinicia de golpe, buscar archivos llenos de ceros antes de arrancar. Sin `.rpgroll/recursos.properties` el plugin
  toma los YAML por editados y no los actualiza.
- El jar se copia a `server/plugins/`. Los YAML y `lang/` extraídos se actualizan solos si nadie los ha tocado.
- Las claves están en `rcon.txt`, `maria.txt` y la configuración: no mostrarlas ni subirlas.
- `spark profiler` sube el perfil a una web pública. Para medir, `/tick query`.

**Cliente de Sack (Java 26.3), sin modelos:** contenedor propio `traders-qa263`, en `127.0.0.1:25753` (carpeta
`traders-qa\server263`, parado). Con el entorno de arriba más
`CONT=traders-qa263 GAME_PORT=25753 RCON_PORT=25754 SERVIDOR=server263`, arrancarlo con `lib.js` y montar la escena con
`node scripts/cliente4.js escena` cuando Sack esté dentro. Para las fases 5 y 6, `scripts/cliente6.js`: `prepara` con el
servidor parado, y `mundo` y `jugador` después; `bash scripts/r6.sh "orden"` manda órdenes sueltas. Ya lleva Quests. Lleva SackResourcePack con el paquete en el puerto 25755. En el launcher, perfil «Banco 26.3».

**Cliente aparte, sin ocupar el de Sack:** `scripts/cliente.ps1 abrir | pasos … | cerrar`. Abre otro Minecraft 26.3 en
`traders-qa\cliente`, con el jugador `QaVista` y sin cuenta, y le manda teclas y clics solo a su ventana. Tiene que estar al
frente; si otra la tapa, se para, y `cliente.ps1 frente` la recupera. `JUGADOR=QaVista node scripts/cliente7.js jugador` le da lo
de la fase 7; `scripts/cliente9.js` (`prepara` con el servidor parado, y `jugador`), lo de los puestos. `$env:FOTOS` elige la carpeta.

**Con modelos de FreeMinecraftModels:** banco `E:\Dev\scratchpad\mobs-overhaul-qa`, contenedor `mobs-overhaul-qa263`, en
`127.0.0.1:25733`. Lo usa la sesión de Mobs: si está encendido, no tocarlo.

- Los jars de Traders, Economy y Vault están apartados en su `no-usados/traders/`. Copiarlos a `server263/plugins/`
  (Traders, recién compilado) y devolverlos al acabar.
- Escena: `scripts/clientetraders.js`, con `CONT=mobs-overhaul-qa263 RCON_PORT=25734 GAME_PORT=25733`.
- Para que se vean los modelos, servir `paquete/` con `python -m http.server 25790 --bind 127.0.0.1`.

## Trampas ya pagadas

- FreeMinecraftModels tarda en arrancar, y más con los modelos de Mobs 1.6.0 (unos cinco minutos): esperar a «Fully initialized!» en el log.
- FreeMinecraftModels esconde la entidad al cliente. Los cuerpos con modelo llevan una caja `Interaction` para los clics.
- Un cuerpo invulnerable no genera evento de daño: el clic izquierdo entra por `PrePlayerAttackEntityEvent`.
- La comprobación «¿está el otro plugin?» no puede vivir en la clase que usa sus tipos: la JVM los carga al verificarla.
- Las escrituras SQL pueden repetirse tras un corte: deben dar el mismo resultado dos veces.
- El fondo de los menús es gris claro: títulos oscuros (`{name}` es el nombre sin colores).

## Sin probar de la fase 3

WorldGuard, un maniquí con skin firmada y varios jugadores a la vez.
