# RPGRoll Utilities — Rendimiento, fase 4A

Medido el 2026-12-02 y el 2026-12-03 en el banco `utilities-qa-f4` (`QA.md`, «Fase 4A»), con los jars de desarrollo
posteriores a la revisión final: Utilities `c635dd17…841a` y Utilities-Machines `1bf3dc43…9a1d`.

## Carga

- **Base:** la carga de referencia de la fase 2 (1200 `debug_buffer` llenos, 20 redes de 100 nodos y el chunk de 256
  cables), con las pocas máquinas sueltas de las pruebas de la 4A. Unos 1310 activos en el planificador.
- **Las 100 máquinas:** 50 parejas de trituradora y horno eléctrico en 5 filas de 20, sin mejoras, en 4 chunks. Cada fila
  tiene un cable T3 detrás y dos acumuladores. Cada trituradora saca por una cara al horno de al lado. Las colocaron bots.
- Paper 26.1.2-74, Java 25, 3 GB, SQLite, sin jugadores.

## Equipo y qué más corría

PC de 12 núcleos lógicos, Docker con 31 GB. Los otros contenedores (Supabase, Ownfoil) estaban en reposo y el banco de la
fase 3, en pausa. Se mide cada tick por JMX con `scripts/TickTimes.java`, como en las fases 1 y 2.

## Resultados

| Medición | Duración | Media | p50 | p95 | p99 | Máx. |
|---|---|---:|---:|---:|---:|---:|
| Base | 240 s | 2,106 ms | 2,015 | 2,611 | 3,292 | 17,2 |
| Las 100 procesando | 150 s | **2,326 ms** | 2,233 | 2,886 | 4,071 | 12,2 |
| Base, primera vuelta | 150 s | 2,192 ms | 2,080 | 2,744 | 3,872 | 15,9 |
| Las 100 llenas, primera vuelta | 150 s | **2,660 ms** | 2,496 | 3,698 | 4,781 | 10,9 |
| Base, segunda vuelta | 150 s | 2,209 ms | 2,126 | 2,741 | 3,499 | 6,2 |
| Las 100 llenas, segunda vuelta | 150 s | **2,744 ms** | 2,672 | 3,592 | 4,860 | 13,3 |

- **Procesando:** +0,22 ms de media. Las 100 estaban en `PROCESSING` al empezar y al acabar la medición.
- **Llenas:** +0,47 y +0,54 ms. Es una cadena que nadie vacía: entradas y salidas a 64 y todas en `OUTPUT_FULL`. Cuesta el
  doble que trabajar porque en cada pasada se vuelve a probar si algo cabe. Se midió alternando con la base.
- Los dos casos cumplen el objetivo del plan: menos de 1 ms de media por 100 máquinas.

## Lo que no vale o falta

- Una medición de 240 s procesando (media 2,349 ms) no cuenta: los hornos acabaron sin energía.
- Una de las llenas dio 3,294 ms con un modelo de IA local corriendo en el PC. Se descartó y se repitió alternando.
- El revisor final encontró que la cadena llena costaba bastante más. Se corrigió antes de medir, así que no hay cifra del
  antes. Si un día pesa, lo siguiente es dormir la máquina parada hasta que cambie su inventario o el del vecino.
- Sin medir: 26.3, con jugadores, con mejoras de velocidad y con MariaDB.
