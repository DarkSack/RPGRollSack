# Rendimiento de la 4B-1 (2026-12-03, banco utilities-qa-f4b, Paper 26.1.2, mundo con las 100 máquinas de la 4A)

40 archivos de bloque = los 5 de serie + 35 copias sin `craft` (7 de cada uno, en blocks/perf/; copia en perf/blocks-perf-40).

| | 5 bloques | 40 bloques | 40 bloques, GainCheck sin rehacer `amounts` |
|---|---:|---:|---:|
| Arranque: «Modelos registrados» de Machines → línea siguiente (registerBlocks + recetas) | 154 ms | 454 ms | 489 ms |
| `/rpgu reload` completo por RCON (ida y vuelta) | 156–289 ms | 758–867 ms | 637–868 ms |

JFR (15 recargas con 40 bloques): de 205 muestras del hilo principal en código de RPGRoll, ~180 son `GainCheck.gains`/
`amounts` (control de ganancia de la 4A, crece con el cuadrado de las recetas de máquina) y ~7 son BlockRegistry/BlockFile.
Objetivo del plan (<200 ms) no cumplido; la causa no es la carga de bloques. Seguimiento propuesto: GainCheck incremental.
