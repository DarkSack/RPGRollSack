# Rendimiento de la 4B-1 (2026-12-03, banco utilities-qa-f4b, Paper 26.1.2, mundo con las 100 máquinas de la 4A)

40 archivos de bloque = los 5 de serie + 35 copias sin `craft` (7 de cada uno, en blocks/perf/; copia en perf/blocks-perf-40).

| | 5 bloques | 40 bloques | 40 bloques, GainCheck sin rehacer `amounts` |
|---|---:|---:|---:|
| Arranque: «Modelos registrados» de Machines → línea siguiente (registerBlocks + recetas) | 154 ms | 454 ms | 489 ms |
| `/rpgu reload` completo por RCON (ida y vuelta) | 156–289 ms | 758–867 ms | 637–868 ms |

JFR (15 recargas con 40 bloques): de 205 muestras del hilo principal en código de RPGRoll, ~180 son `GainCheck.gains`/
`amounts` (control de ganancia de la 4A, crece con el cuadrado de las recetas de máquina) y ~7 son BlockRegistry/BlockFile.
Objetivo del plan (<200 ms) no cumplido; la causa no es la carga de bloques. Seguimiento propuesto: GainCheck incremental.

## GainCheck incremental (2026-12-04)

`GainCheck` guarda las recetas aceptadas como pasos `ingrediente → salida` con la mejor razón de cada par (las copias de una
máquina no añaden nada) y, para cada candidata, solo recorre lo que se alcanza desde sus salidas, parando en cuanto cierra
una vuelta con ganancia. `RecipesConfig` le va dando cada receta aceptada en vez de pasarle la lista entera.

Medida en unitaria (`RecipesConfig.load` completo, las 13 máquinas de hoy y copias sin `craft`; JIT caliente, PC de
escritorio, mejor de 15). Las recetas aceptadas y los problemas son los mismos antes y después.

| | 13 máquinas | 13 + 35 copias (como el banco de la 4B-1) | 13 + 91 copias |
|---|---:|---:|---:|
| Antes | 25,2 ms | 74,6 ms | 155,9 ms |
| Después | 17,6 ms | 34,5 ms | 60,7 ms |
| Sin control de ganancia (suelo) | 15,0 ms | 28,6 ms | 51,5 ms |

El control pasa de unos 10 / 46 / 104 ms a 3 / 6 / 9 ms. Lo que queda es leer y comprobar las recetas. En el servidor (JIT
más frío, otra máquina) las cifras absolutas son mayores; falta repetir la medida de `/rpgu reload` en el banco.
