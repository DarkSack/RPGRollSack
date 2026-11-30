# RPGRoll Utilities — Rendimiento, fase 2

Medido el 2026-11-29 y el 2026-11-30 en el banco de la tarea 12. Cómo montarlo: `docs/utilities/QA.md`, sección
«Fase 2». Jar de desarrollo del 2026-11-29 (sha256 `81664159…d38a`).

## Carga

La carga de referencia del diseño (§9): 1200 dispositivos y 20 redes de 100 nodos. Todo lo colocaron bots de verdad,
en Paper 26.1.2-74.

- **1200 `debug_buffer`**, como en la fase 1: 30 dueños (`QaCarga01..30`), 40 cada uno, en 90 chunks forzados. Las 9
  ranuras de cada uno van llenas con 9 pilas distintas (`llenar2.py`, 10 800 filas). Cada uno tickea cada 20 ticks
  y se marca sucio.
- **20 redes de 100 nodos** (`QaRed01..20`, una por dueño). Cada una tiene 94 cables T1 en línea, 2 paneles solares,
  2 celdas y 2 estaciones de carga en FILL, en 77 chunks forzados. A la hora de medir, las celdas y las estaciones ya
  estaban llenas, así que el reparto se calcula en cada ciclo pero apenas mueve energía.
- **Un chunk con 256 cables** (QaCable) y 16 cables de otro dueño (QaOtro) en el borde, en el chunk de al lado.
- Lo de las pruebas funcionales: dos líneas de unos 200 cables, redes pequeñas y algunas estaciones y celdas.
- En total: 1200 `debug_buffer` + 137 dispositivos con energía y 2559 cables, en 229 chunks forzados. 1287 activos en
  el planificador: los cables y las celdas no tickean.
- Sin jugadores, `pause-when-empty-seconds=-1`, vista y simulación a 6, SQLite.

## Cómo se mide

Igual que en la fase 1:
- **MSPT:** cada tick por JMX con `scripts/TickTimes.java`, 5 min por medición.
- **Pico del volcado:** `scripts/pico.py`.
- **Coste del ciclo de energía:** el reparto corre cada 10 ticks. Se agrupan los ticks por su resto módulo 10, sin el
  2 % más alto de cada grupo, y se mira cuánto sube el grupo más alto sobre los demás.

## Resultados

| Medición | Ticks | Media | p50 | p95 | p99 | Máx. |
|---|---|---|---|---|---|---|
| 26.1.2-74, carga completa (5 min) | 6019 | **2,444 ms** | 2,295 | 3,277 | 4,283 | 47,5 (*) |
| 26.1.2-74, sin las redes ni el chunk de 256 (sus 79 chunks sin forzar, 2,5 min) | 3009 | 1,352 ms | 1,307 | 1,642 | 2,073 | 10,9 |
| 26.3-262, carga completa (5 min, mundo subido desde 26.1.2) | 6019 | **2,620 ms** | 2,506 | 3,361 | 4,594 | 41,3 (*) |

(*) Un solo tick en cada medición, que cae en la fase del volcado. Sin él, el máximo es 17,5 ms (26.1.2) y 22,3 ms
(26.3), y la media de los ticks del volcado es de 2,4 a 3,9 ms. Lo más probable es el guardado automático del mundo
(cada 5 min). No está verificado.

En 26.3 la subida de versión dejó `advance_time` en true, así que durante esa medición se hizo de noche y los paneles
dejaron de producir. Las redes ya estaban llenas, así que casi no cambia nada. Después se puso a false.

**Ciclo de energía:** con las redes, el grupo de ticks del ciclo está 0,45–0,53 ms por encima de los demás (en
26.1.2, de 2,26–2,43 a 2,79 ms; en 26.3, de 2,45–2,55 a 2,98 ms). Sin las redes, la diferencia entre grupos es de
0,09 ms. El reparto de unas 2700 piezas cuesta, por tanto, ~0,5 ms cada 10 ticks, unos 0,05 ms por tick de media.

**Volcado (cada 30 s):** 26.1.2, del 1,2 al 3,9 ms salvo el tick de arriba; 26.3, del 2,6 al 3,1 ms.

**`/rpgu performance`:**
- 1287 activos y 0 dormidos;
- último tick del planificador entre 125 y 653 µs;
- de 3 a 7 pasadas de presupuesto desde el arranque;
- nivel NORMAL todo el rato.

**Contenedor:** del 6 al 9 % de CPU del host y de 2,2 a 2,4 GiB de memoria.

### Lectura

- La carga completa sube la media de 1,35 a 2,44 ms (26.1.2) y el p95 a 3,3 ms. Sigue muy lejos de los 50 ms.
- El reparto explica solo unos 0,05 ms por tick. El resto (~1 ms) lo ponen los 79 chunks forzados de más, con unos
  2400 `ItemDisplay` y los 88 paneles y estaciones que tickean. No se ha separado más: un perfil con spark publica los
  datos fuera y no se hizo.
- 26.3 cuesta un 7 % más que 26.1.2, como en la fase 1.

## I3: redibujo de brazos al cargar y descargar un chunk de 256 cables

`node scripts/carga2.js i3 …`: 8 ciclos en los que se quita el forceload del chunk, se espera a que se vayan los
displays, se vuelve a poner y se espera a que vuelvan. Todo con la carga completa en marcha, en 26.1.2. El chunk de
256 cables se descarga a la vez que el de al lado, que tiene los 16 cables de QaOtro: si el vecino sigue forzado, el
chunk no se descarga (ver QA.md, «Trampas nuevas»). Los displays se van a los ~260 ms y vuelven en 2–13 ms.

| Chunk | Ticks | Media | p99 | Picos de cada ciclo |
|---|---|---|---|---|
| 256 cables (+16 ajenos al lado) | 6620 | 2,739 ms | 4,356 | Descarga: **11,2–12,0 ms**, y 7,3–9,5 ms seis ticks después. Carga: 6,4–9,1 ms |
| Vacío, con un marcador (control) | 6619 | 2,777 ms | 3,914 | Ninguno: ningún tick del ciclo pasa de los picos sueltos de fondo |

Con la mediana en 2,6–2,7 ms, cada descarga del chunk lleno cuesta unos 9 ms más en un tick y 5–7 ms en otro, y cada
carga, 4–6 ms. No llega a un tick de 50 ms, pero un jugador puede provocarlo a voluntad yendo y viniendo. Si hace
falta bajarlo, el siguiente paso es el del informe de los arreglos: comparar los flags que ya trae el display antes
de hacer `setItemStack` en el primer dibujo.

## Cambio de confianza en una red grande

`node scripts/carga2.js confianza …`: QaCable da y quita la confianza a QaOtro 10 veces, una cada 4 s. Como QaOtro ya
confía en QaCable, cada cambio une o separa los 16 cables del borde del chunk de 256 (comprobado con `confver.js`,
3/3). Carga completa en 26.1.2, con el bot QaCable conectado: por eso la mediana sube a ~4,5 ms.

| Medición | Ticks | Mediana | Picos |
|---|---|---|---|
| Confianza y sin confianza, 10 veces | 963 | 4,55 ms | Uno por cambio, cada 80 ticks: **7,8–14,6 ms** |
| Control: `/rpgu help` 10 veces | 963 | 4,53 ms | Ninguno periódico |

Cada cambio de confianza cuesta unos 3–10 ms en el ciclo siguiente: el recorrido de unas 2700 piezas mirando a sus 6
vecinas y la reconstrucción de las 32 que lindan con otro dueño. No se ha medido con muchas más piezas junto a otro
dueño, que es el caso caro (O(6·n) más una reconstrucción por pieza del borde).

## Hardware

El de la fase 1: Ryzen 5 5600G, 63,8 GB, Docker Desktop (WSL2) con 12 CPU y 31,2 GiB visibles, Java 25 Temurin,
`-Xms2G -Xmx3G`, SQLite en un volumen de Docker.

## No medido

- MySQL/MariaDB.
- Con 30 jugadores conectados.
- Redes que mueven mucha energía de verdad: aquí estaban llenas.
- Cables T2 y T3 en la carga (son el mismo código con otro tope).

Archivos: `perf/f2-*.csv`, `*-muestras.txt` y `f2-i3-salida.txt` en la carpeta del banco.
