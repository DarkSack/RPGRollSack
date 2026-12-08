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
más frío, otra máquina) las cifras absolutas son mayores.

## `/rpgu reload` en el banco (2026-12-08)

Banco `utilities-qa-dy` (Paper 26.1.2, jar fb12dc34 con el GainCheck incremental y los dispositivos en YAML), 15 recargas
por RCON tras 3 de calentamiento. Las 35 copias son las mismas de la 4B-1 (`blocks/perf/`).

| | Bloques de serie | Serie + 35 copias |
|---|---:|---:|
| Carpeta de Machines en la carpeta compartida de Windows (9p de Docker Desktop) | 327 ms | 767 ms |
| Misma carpeta en el disco del contenedor (enlace a /tmp) | 139 ms | 170 ms |
| Sin la lectura doble, carpeta compartida de Windows (jar 071112a0) | 183 ms | 406 ms |
| Sin la lectura doble, disco del contenedor (jar 071112a0) | 78 ms | 84 ms |

Con volcados de hilos durante 20 recargas (120 muestras, 89 en código de RPGRoll), `GainCheck` aparece en 1 muestra. Casi
todo es leer archivos: `BlockRegistry.read` y `BlockFolder.scan` esperando en `open`/`stat`. En la carpeta compartida de
Windows cada archivo cuesta varios milisegundos, así que el banco exagera. En un servidor con disco Linux, 40 bloques recargan
en unos 170 ms, por debajo del objetivo de 200 ms de la 4B-1.

La medida de la 4B-1 (758–867 ms, con GainCheck como causa) se hizo en otro banco y no se compara cifra a cifra con esta.

Cada recarga leía dos veces cada archivo de bloque (`BlockRegistry.reload` y luego `validateBlocks` → `check`, solo para
enseñar los problemas) y abría el jar por cada bloque de serie (`BlockRegistry.jarFile` → `JarResources.open`). Arreglado
después de esta medida: `/rpgu reload` enseña los problemas de su propia lectura (`blockProblems`) y `JarResources` guarda
cada archivo la primera vez que lo abre. `/rpgu blocks validate` sigue leyendo las carpetas tal como están. Medido en el
mismo banco con el jar 071112a0 (dos últimas filas de la tabla): la recarga tarda la mitad, y en disco Linux 40 bloques
cuestan casi lo mismo que los de serie.
