# RPGRoll Utilities — Rendimiento, fase 4B-2

Medido el 2026-12-04 en el banco `utilities-qa-f4b2` (`QA.md`, «Fase 4B-2»), con los jars de desarrollo de ese día:
Utilities `dd000dee…` y Utilities-Machines `2a0a6a29…`.

## Carga

- **Base:** el mundo de la 4A (la carga de referencia de la fase 2, las 100 máquinas y las pruebas), con las piezas sueltas de las
  pruebas de la 4B-2. 1 440 activos en el planificador.
- **Las máquinas con fluidos:** 20 grupos en 4 columnas de 5, cada uno con una bomba junto a un lago, una lavadora y un
  destilador pegados a ella, una purificadora detrás del destilador, y una licuadora que pasa agua a una solidificadora. Son 100
  máquinas y 20 bombas, todas del mismo dueño. Las colocaron bots.
- El dueño (un bot) está conectado en todas las mediciones y lejos: sin él las bombas no trabajan.
- Cada medición dura 120 s y se alterna con la base. En la base, la zona de los grupos está descargada.
- Paper 26.1.2-74, Java 25, 3 GB, SQLite.

## Equipo y qué más corría

PC de 12 núcleos lógicos, Docker con 31 GB. Los bancos de las fases 3, 4A y 4B-1 estaban encendidos y vacíos, así que la base sale
más alta que en `fase4.md`. Solo vale la diferencia entre cada pareja. Se mide cada tick por JMX con `scripts/TickTimes.java`.

## Resultados

| Medición | Media | p50 | p95 | p99 | Máx. |
|---|---:|---:|---:|---:|---:|
| Base, primera vuelta | 3,623 ms | 3,451 | 4,851 | 5,796 | 20,9 |
| Las 120 trabajando, primera vuelta | **3,785 ms** | 3,557 | 5,017 | 7,148 | 62,3 |
| Base, segunda vuelta | 3,479 ms | 3,297 | 4,716 | 6,155 | 21,2 |
| Las 120 trabajando, segunda vuelta | **3,719 ms** | 3,501 | 5,097 | 6,954 | 19,6 |
| Base, tercera vuelta | 4,058 ms | 3,902 | 5,377 | 6,455 | 25,1 |
| Las 20 bombas buscando sin agua, primera vuelta | **4,089 ms** | 3,822 | 5,518 | 9,628 | 46,4 |
| Base, cuarta vuelta | 3,571 ms | 3,471 | 4,579 | 5,681 | 24,3 |
| Las 20 bombas buscando sin agua, segunda vuelta | **3,708 ms** | 3,557 | 4,805 | 6,532 | 27,1 |

- **Trabajando:** +0,16 y +0,24 ms de media. En la primera vuelta las 120 estaban en `PROCESSING` al empezar y al acabar. En la
  segunda se fueron llenando las bombas (`OUTPUT_FULL`) y casi todos los destiladores; las demás seguían trabajando.
- **Buscando sin agua:** +0,03 y +0,14 ms. Las 100 máquinas estaban sin materia prima y las bombas recorrían su zona vacía
  (4 913 posiciones) y esperaban 200 ticks, una y otra vez.
- Cumple el objetivo del plan: menos de 1 ms de media por 100 máquinas.
- Cada pareja lleva alguna pausa suelta de 20 a 62 ms, también la base. No se buscó la causa.

## Lo que falta

- Sin medir: una bomba dentro de una zona protegida de otro (el tope es de 16 preguntas cada 10 ticks), 26.3, con jugadores,
  con mejoras y con MariaDB.
