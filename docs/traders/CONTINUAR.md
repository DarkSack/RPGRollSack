# RPGRoll-Traders: cómo retomar el trabajo

Punto de entrada para una sesión nueva. Actualizado el 2026-12-20. Si algo de aquí no cuadra con `git log`, manda git.

## Dónde está

| Fase | Versión | Estado |
|---|---|---|
| 2, comercio | 0.1.0 | Hecha (`docs/traders/QA-fase2.md`) |
| 3, aparición y cuerpos | 0.2.0 | Hecha, en `main` y GitHub (`f2f237da`); banco y cliente bien (`docs/traders/QA-fase3.md`) |
| 4, stock, precios y arbitraje | 0.3.0 | Hecha, en `main` y GitHub; banco y cliente bien (`docs/traders/QA-fase4.md`) |
| 5, reputación y facciones | 0.4.0 | Hecha, en `main` y GitHub; banco (`docs/traders/QA-fase5.md`) y cliente bien |
| 6, contratos y tableros | 0.5.0 | Hecha, en `main` y GitHub (`a77d7c33`; arreglos del cliente, `4f36f754`); banco y cliente bien (`docs/traders/QA-fase6.md`) |
| 7, objetos, modelos y menús | 0.6.0 y 0.6.1 | Programada entera en commits locales de la rama `traders` (`ecd8bb77` a `c855c17f`), sin subir. **Sin probar en un servidor**: ni banco ni cliente |
| 8 y 9 | 0.7 a 1.0 | Solo en la spec (§17) |

No hay jar de venta, ni tienda, ni docs públicas, ni despliegue en producción. La venta está prevista para la 1.0.

## Siguiente paso

Cada cosa con su OK de Sack:

- Jar de desarrollo de la 0.6.1 y banco: tareas 7 y 10 del plan de la fase 7
  (`docs/superpowers/plans/2026-12-20-traders-fase7-objetos-menus.md`), que dicen qué probar. Con un solo jar valen las dos tandas.
  Después, el cliente de Sack, `QA-fase7.md`, push y unir a `main`.

**Menús.** Sack pidió el 2026-12-19 no olvidar ninguna GUI. Están todas las de la spec (§11.3). Detalles por pulir: final de
`QA-fase4.md`.

«Hacer» una GUI incluye dibujar su fondo. Los diecinueve menús lo tienen (vista previa en
`docs/traders/arte/menus.png`): los genera `tools/traders/menus.py`, viajan en el jar (`resourcepack/`, namespace
`rpgroll_traders`) y `menus.pack: auto` los usa si está SackResourcePack. Cada menú nuevo necesita su entrada en
`MENUS`, su `ID` y su línea en `MenuArtTest`, que compara las casillas pintadas con las de Java. Vistos en
el cliente 26.3: los cuatro primeros en `QA-fase4.md`; el de reputación y los tres de encargos, en `QA-fase6.md`. Los de la
fase 7 aún no.

Que exista este archivo no es permiso para compilar ni subir nada.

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
- El monitor suma todo el diario de los últimos 7 días sin índice propio: mirar cuánto tarda con 100 000 filas.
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
- Pruebas: `./gradlew :traders:test --offline -q`. El 2026-12-20: 836 del módulo y 5174 de todo el repositorio.
- Jar de desarrollo, con OK: `./gradlew :traders:assemble -Prpgroll.dev=true --offline -q`. Sale en `traders/build/libs/`.
  Se salta la licencia: nunca a producción ni a la tienda.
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
- `qa4.js limites` solo pasa una vez al día por base: los límites diarios y los `UNIQUE` se guardan.
- El jar se copia a `server/plugins/`. Los YAML y `lang/` extraídos se actualizan solos si nadie los ha tocado.
- Las claves están en `rcon.txt`, `maria.txt` y la configuración: no mostrarlas ni subirlas.
- `spark profiler` sube el perfil a una web pública. Para medir, `/tick query`.

**Cliente de Sack (Java 26.3), sin modelos:** contenedor propio `traders-qa263`, en `127.0.0.1:25753` (carpeta
`traders-qa\server263`, parado). Con el entorno de arriba más
`CONT=traders-qa263 GAME_PORT=25753 RCON_PORT=25754 SERVIDOR=server263`, arrancarlo con `lib.js` y montar la escena con
`node scripts/cliente4.js escena` cuando Sack esté dentro. Para las fases 5 y 6, `scripts/cliente6.js`: `prepara` con el
servidor parado, y `mundo` y `jugador` después; `bash scripts/r6.sh "orden"` manda órdenes sueltas. Ya lleva Quests. Lleva SackResourcePack con el paquete en el puerto 25755. En el launcher, perfil «Banco 26.3».

**Con modelos de FreeMinecraftModels:** banco `E:\Dev\scratchpad\mobs-overhaul-qa`, contenedor `mobs-overhaul-qa263`, en
`127.0.0.1:25733`. Lo usa la sesión de Mobs: si está encendido, no tocarlo.

- Los jars de Traders, Economy y Vault están apartados en su `no-usados/traders/`. Copiarlos a `server263/plugins/`
  (Traders, recién compilado) y devolverlos al acabar.
- Escena: `scripts/clientetraders.js`, con `CONT=mobs-overhaul-qa263 RCON_PORT=25734 GAME_PORT=25733`.
- Para que se vean los modelos, servir `paquete/` con `python -m http.server 25790 --bind 127.0.0.1`.

## Trampas ya pagadas

- FreeMinecraftModels tarda unos dos minutos en arrancar: esperar a «Fully initialized!» en el log.
- FreeMinecraftModels esconde la entidad al cliente. Los cuerpos con modelo llevan una caja `Interaction` para los clics.
- Un cuerpo invulnerable no genera evento de daño: el clic izquierdo entra por `PrePlayerAttackEntityEvent`.
- La comprobación «¿está el otro plugin?» no puede vivir en la clase que usa sus tipos: la JVM los carga al verificarla.
- Las escrituras SQL pueden repetirse tras un corte: deben dar el mismo resultado dos veces.
- El fondo de los menús es gris claro: títulos oscuros (`{name}` es el nombre sin colores).

## Sin probar de la fase 3

WorldGuard, un maniquí con skin firmada y varios jugadores a la vez.
