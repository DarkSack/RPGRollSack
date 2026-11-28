# RPGRoll Utilities — Estado del desarrollo

Última actualización: 2026-11-27.

## Fase actual: 1 · Núcleo — cerrada con pendientes

Código de la fase 1 en el módulo `utilities` (versión 0.1.0, sin publicar). Jar de desarrollo compilado el 2026-11-26
(`./gradlew :utilities:jar -Prpgroll.dev=true`) y probado en el banco de la tarea 13 (`QA.md`, `perf/fase1.md`).

| Criterio de aceptación | Estado |
|---|---|
| Poner, romper, recargar y reiniciar sin perder estado | Hecho en 26.1.2-74 con bots (3.1–3.3, también repetido); en 26.3-262 por RCON sobre el mundo subido |
| Apagado brusco a mitad de una rotura | Hecho: halt tras el diario → `reverted`, sin duplicado. También la caída tras colocar un ítem ligado (re-ligadura) y el caso de las dos cosas (`device.copy-rejected`) |
| Pistones, explosiones y tolvas | Hecho (26.1.2) |
| Pruebas unitarias (aritmética saturada, migraciones, diario) | Hechas en las tareas 1–12 |
| Carga de referencia (1200 dispositivos) | Medida en 26.1.2 y 26.3: media 1,4–1,6 ms, p95 2,1 ms; pico del volcado de 55–178 ms, ~1–17 ms tras B1 |

### Pendientes de la fase 1
- Pico del tick del volcado: arreglado (B1) y re-medido el 2026-11-28 en 26.3: de 55–132 ms a ~1–2 ms (solo datos) y
  17 ms con inventarios cambiados (`perf/fase1.md`). B2 (estados ON/OFF) arreglado y comprobado.
- Pruebas con bots en Paper 26.3: mineflayer 26.1 + ViaBackwards 5.12.3 no puede moverse ni colocar (expulsión
  «Invalid move player packet»). En 26.3 se probó por RCON: arranque, subida del mundo, 1200 activos, inventarios,
  ticks, backup y `//set air` + recarga (fila rota). Falta un cliente 26.3 (bot actualizado o cliente real).
- MySQL sin probar en banco.
- Sin hacer el paso 6 (jar sin `-Prpgroll.dev`) ni el 7 (commit): no autorizados.

| Tarea | Estado |
|---|---|
| Inspeccionar los proyectos (RPGRoll, Lib, Machines, Structures, Recipes, Items, Magic, Extras) | Hecho |
| Verificar la versión de Paper y el JDK | Hecho (26.3 build 262, Java 25) |
| Definir la arquitectura | Borrador en ARCHITECTURE.md |
| Catálogo maestro | Borrador en FEATURES.md |
| Criterios de aceptación | PROJECT_PLAN.md |
| Aprobación del diseño por Sack | Aprobado (2026-11-25) |
| Plan de la Fase 1 | `docs/superpowers/plans/2026-11-25-utilities-fase1-nucleo.md` (13 tareas), pendiente de revisión |

## Código

Módulo `utilities` (0.1.0). Solo existe el jar de desarrollo, que se salta la licencia con `-Drpgroll.devmode=true`.

## Bloqueos y riesgos conocidos

- La Lib 1.1.14 y los cambios de otras sesiones en `common/` están sin commit. Utilities no toca la Lib
  hasta que se commiteen.
- La integración con RPGRoll-Structures espera a su API pública (plan 4 de Structures).
- Main corre Paper 26.1.2 por EssentialsX: Utilities se compila contra la API 26.1.1, igual que el resto.

## Registro

- 2026-11-26/27: tarea 13. Se compila el jar de desarrollo y se monta el banco `utilities-qa` en Docker.
  - QA con bots en Paper 26.1.2-74: 108 comprobaciones, 0 fallos del plugin.
  - Carga de 1200 dispositivos con inventario lleno, en 26.1.2 y en 26.3-262.
  - Sack autorizó ViaBackwards/ViaVersion 5.12.3 y WorldEdit 7.4.6 / WorldGuard 7.0.21 para 26.3.

- 2026-11-25: Sack elige el enfoque A (familia nueva en el repo RPGRoll), vender y Sackito, y solo Java
  por ahora. Se escriben el diseño y los ocho documentos.
- 2026-11-25: revisión del constructor y respuestas de Sack:
  - una base de pago (núcleo + energía + materiales);
  - sin duplicar Cantera, elevadores, mochilas ni granjas básicas;
  - publicación por tandas, la primera tras la Fase 4.
