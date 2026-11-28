# RPGRoll Utilities — Rendimiento, fase 1

Medido el 2026-11-27 en el banco de la tarea 13. Cómo montarlo: `docs/utilities/QA.md`.

## Carga

- 1200 `debug_buffer` (la carga de referencia del diseño), colocados de verdad por 30 bots (`QaCarga01..30`), 40 por
  dueño. En la base: 30 dueños, 40 cada uno.
- Repartidos en 90 chunks con forceload: 14, 14 y 12 por bot. El tope es 16 por chunk.
- Inventarios llenos: las 9 ranuras de cada uno con 9 pilas distintas (redstone, lingote de hierro, piedra, carbón,
  diamante, esmeralda, tronco de roble, tierra y arena). Son 10 800 filas en `u_device_inv`.
  - Se escribieron con el servidor parado, con blobs reales que el plugin ya había serializado.
- Cada `debug_buffer` tickea cada 20 ticks y se marca sucio. Así, cada volcado (cada 30 s) guarda los 1200
  dispositivos con sus 9 ranuras.
- Sin jugadores conectados. `pause-when-empty-seconds=-1`, vista y simulación a 6. SQLite.

## Cómo se mide

- **MSPT:** la duración de **cada** tick por JMX (`net.minecraft.server:type=Server`, atributo `tickTimes`),
  leída cada segundo con `scripts/TickTimes.java`. Son 5 min por medición, unos 6000 ticks.
- **Pico del volcado:** `scripts/pico.py` busca la fase de 600 ticks cuya media es la más alta y da sus valores.
- **Planificador:** `/rpgu performance`.

## Resultados

| Medición | Ticks | Media | p50 | p95 | p99 | Máx. |
|---|---|---|---|---|---|---|
| 26.1.2-74, sin dispositivos (90 chunks forzados, 2 min) | 2401 | 0,340 ms | 0,313 | 0,494 | 1,042 | 3,1 |
| 26.1.2-74, 1200 llenos (5 min) | 6004 | 1,423 ms | 1,103 | 2,087 | 3,318 | 178,0 |
| 26.3-262, 1200 llenos (5 min, mundo subido desde 26.1.2) | 5999 | 1,631 ms | 1,275 | 2,104 | 3,386 | 550,4 (*) |

**Pico del tick del volcado (cada 30 s):**

| Versión | Ticks del volcado, en ms | Máx. | Media |
|---|---|---|---|
| 26.1.2 | 107,8 · 87,3 · 178,0 · 167,5 · 102,4 · 85,7 · 164,1 · 95,6 · 84,8 | **178,0** | 119,2 |
| 26.3 | 132,3 · 62,2 · 69,5 · 54,8 · 60,7 · 61,5 · 65,1 · 72,2 · 61,5 · 73,5 | **132,3** | 71,3 |

Sin los ticks del volcado:

| Versión | Media | p95 |
|---|---|---|
| 26.1.2 | 1,246 ms | 2,072 ms |
| 26.3 | 1,515 ms | 2,090 ms |

(*) El tick de 550 ms de 26.3 es uno solo y no cae en la fase del volcado. Lo siguen ticks de 29 y 13 ms.

- Lo más probable es el guardado automático del mundo recién subido de versión.
- No está verificado.

**`/rpgu performance` (26.1.2):**
- 1200 activos y 0 dormidos;
- último tick del planificador entre 126 y 546 µs;
- 4 pasadas de presupuesto desde el arranque (82 en las ~9 h anteriores);
- nivel NORMAL todo el rato.

**Paper `mspt` (26.1.2):** media de 5 s entre 0,9 y 1,1 ms. El máximo de 1 min llegó a 88–117 ms: el volcado.

**Contenedor:** ~4 % de CPU del host y 2,44 GiB de memoria.

## Lectura

- El coste continuo es bajo: de 0,34 a 1,4–1,6 ms de media por 1200 dispositivos. El p95 queda en 2,1 ms.
- **El volcado no cumple.** Cada 30 s hay un tick de 55 a 178 ms, más de 1 a 3,5 ticks enteros: un tirón visible
  en cada volcado.
- Causa probable (sin perfilar):
  - `Flusher.flush` hace en el hilo principal la instantánea de **todos** los sucios en un solo tick;
  - `Device.toRow` → `DeviceInventory.snapshot` → `ItemStack.serializeAsBytes` serializa 1200 × 9 = 10 800 pilas.
- Queda anotado como fallo de rendimiento para el controlador (informe de la tarea 13). Arreglos posibles:
  - repartir la instantánea en varios ticks;
  - serializar solo las ranuras que cambiaron;
  - no ensuciar el inventario cuando solo cambian los datos.
- Sin repetir: la carga con inventarios vacíos, para separar el coste de serializar del de `toRow`.

## Hardware

- **CPU:** AMD Ryzen 5 5600G (6 núcleos, 12 hilos).
- **RAM:** 63,8 GB.
- **Discos:** SSD TEAM T2532TB, WD Blue SA510 y Kingston SNV2S1000G.
- **Docker Desktop (WSL2):** kernel 6.18.33.1, 12 CPU y 31,2 GiB visibles, sin límites en el contenedor.
- **JVM:** Java 25.0.4.1 (Temurin, imagen `eclipse-temurin:25-jre`), `-Xms2G -Xmx3G`, con JMX activado.
- **Base:** SQLite en un volumen de Docker. El montaje de Windows llevaba ~9 h encendido y el arranque tardó 108 s.
  No afecta al tick, pero sí a los tiempos de arranque.

## No medido

- MySQL/MariaDB.
- Más de 1200 dispositivos.
- Carga con jugadores conectados.
- Perfil con spark: subirlo publica el perfil en un servicio externo, y no se hizo.

## Re-medición tras B1/B2 (2026-11-28)

Jar dev recompilado el 2026-11-28 a las 10:06 (sha256 `7aa553b4…60e9`). Incluye:
- B1: caché de bytes por ranura e inventario sucio aparte, más el arreglo de las 10:28 (la fila de un dispositivo que
  sale del índice lleva el inventario completo);
- B2: claves `"ON"`/`"OFF"` entre comillas.

Paper 26.3-262, mismo mundo y misma base: 1199 dispositivos llenos activos, porque el de (2049,-60,2049) quedó roto
en la prueba de WorldEdit. Mismo método: JMX, 5 min.

| Medición | Ticks | Media | p50 | p95 | p99 | Máx. | Pico del volcado (máx. / media) |
|---|---|---|---|---|---|---|---|
| Antes (B1 sin arreglar) | 5999 | 1,631 ms | 1,275 | 2,104 | 3,386 | 550,4 | 132,3 / 71,3 ms |
| Tras B1, solo cambian datos | 6012 | 1,318 ms | 1,178 | 1,973 | 3,541 | 61,9 (*) | 61,9 / 7,4 ms; los otros 9 ciclos, 1,0–2,1 ms |
| Tras B1, con inventarios que cambian | 6013 | 1,274 ms | 1,071 | 2,665 | 4,616 | 17,1 | 17,1 / 2,8 ms; el ciclo con los cambios, 17,1 ms; el resto, 1,0–1,5 ms |

(*) El tick de 61,9 ms coincide con la entrada del bot por ViaBackwards (10:10:04), que lo expulsaron ahí mismo. Sin
ese ciclo, el volcado queda en 1,0–2,1 ms.

**Tramo con inventarios que cambian:**
- Un bot (QaAdmin, por ViaBackwards) abre dispositivos de la carga y saca con shift+clic la pila de la ranura 0. El
  menú se guarda al cerrarse y el volcado vuelve a guardar el inventario.
- Cambiaron 18 dispositivos durante la medición, y 29 en total.
- ViaBackwards expulsa al bot a los ~20 dispositivos («invalid_player_movement»), así que no se llegó a 100. Dos
  intentos; queda anotado como límite del banco.

**Lectura:**
- El volcado ya no frena el servidor: pasa de 55–132 ms a ~1–2 ms con solo datos, y a 17 ms en el ciclo con
  inventarios cambiados.
- El p95 queda por debajo de 2,7 ms en los dos casos.
- `/rpgu performance`: 1199 activos, último tick entre 113 y 740 µs, de 2 a 3 pasadas de presupuesto, nivel NORMAL.
