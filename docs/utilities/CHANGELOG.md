# RPGRoll Utilities — Historial de cambios

Formato: una sección por versión publicada de cada plugin. Cada versión incluye una nota de
actualización (qué migra, qué hay que tocar en la configuración, si hace falta copia antes de actualizar).

## Sin publicar

### 0.2.0 (sin publicar)

Fase 2: energía (RE) y materiales. No está a la venta ni en la tienda. El jar de desarrollo aún dice 0.1.0 en
`plugin.yml` y en `build.gradle`; el número se sube al publicar.

- Energía RE con tres niveles (`energy.yml`): T1 10 000 RE y 100 RE/t, T2 100 000 RE y 500 RE/t, T3 1 000 000 RE y
  2 000 RE/t. La red reparte cada 10 ticks: primero de productores a consumidores, por prioridad y por turnos; los
  almacenes cubren lo que falta y guardan lo que sobra. La energía se conserva y un dispositivo comparte su tope de
  entrada y salida entre todas sus redes.
- Cables T1–T3 (barrera con brazos dibujados en un solo display; se rompen de un golpe en supervivencia y sueltan un
  ítem normal que se apila). Límites propios: 2000 por jugador y 256 por chunk.
- Generadores T1: carbón, solar, lava (con cubos) y biomasa. Baterías: celda T1, banco T2 y acumulador T3.
- Estación de carga y batería portátil. La carga de la batería vive en la base (`u_item_energy`) por el UUID del ítem.
  Se guarda en el volcado periódico y también en cada guardado inmediato de un dispositivo (descarga del chunk, cierre
  del menú y rotura), así que una caída no crea RE.
- Medidor de energía y `/rpgu admin energy set|add` y `/rpgu admin network inspect`.
- Dos piezas de dueños distintos solo se unen si cada dueño puede usar la otra: PUBLIC en las dos o TRUSTED con
  confianza mutua. Dar o quitar confianza une o separa en el ciclo siguiente.
- 30 materiales técnicos (`materials.yml`) y bloques comprimidos x1–x5 de seis bases, con recetas 3×3 y de una casilla
  que funcionan en la mesa (también con mayúsculas+clic) y en el crafter. Los ítems de Utilities no sirven en recetas
  ni usos vanilla.
- Arte steampunk para todos los dispositivos y materiales (paquete en `resourcepack/`).
- El portador de los dispositivos es una rejilla de cobre encerada (los cables usan una barrera), que deja pasar la luz
  hasta el modelo. La mano secundaria ya no actúa sobre un dispositivo. Un dispensador no puede inundarlo y un panel
  solar no produce con otro portador (o una rejilla de cobre encerada) en su columna. Nombres y descripciones sin
  cursiva.
- Nota de actualización: migración `energy` versión 1 (tabla `u_item_energy`), automática. Ficheros nuevos:
  `energy.yml` y `materials.yml`. `/rpgu reload` aplica el intervalo y la pérdida de la red; la capacidad y la
  transferencia de los niveles (también la de los cables) y los generadores se leen al arrancar, así que cambiarlas
  pide reiniciar el servidor. `materials.yml` también pide reinicio.

### 0.1.0 (sin publicar)

Primera versión del núcleo (fase 1). No está a la venta ni en la tienda.

- Dispositivos con bloque portador vanilla y modelo en un ItemDisplay. El contenido vive solo en la base y viaja
  ligado al UUID del ítem al romper. Colocar el ítem es un UPDATE condicional: una copia solo se coloca una vez.
- Diario de roturas con conciliación al arrancar (REVERT/APPLY), re-ligadura de filas obsoletas y rechazo de copias
  (`device.copy-rejected`).
- Base SQLite o MySQL con migraciones por módulo, volcado periódico (`storage.yml`, 30 s) y guardado al cerrar el
  menú o salir.
- Planificador único con presupuesto por tick y degradación por MSPT.
- `/rpgu` (alias `rpgu`):
  - jugador: menú, estado, trust y untrust;
  - admin: menú, reload, give, inspect, debug, performance, modules, integrations, validate, backup,
    restore, machine list/remove/recover y audit.
- Protección contra pistones, explosiones (`security.yml`), tolvas y cambios de bloque. Acceso PRIVATE, TRUSTED o
  PUBLIC.
- API pública (`UtilitiesApi`) y eventos `DevicePlaceEvent` y `DeviceBreakEvent`.
- Dispositivo de diagnóstico `debug_buffer`, solo con `debug.test-devices: true`.
- Idiomas es, en y pt_BR.
- Requiere RPGRoll-Lib 1.1.13 o superior y Paper 26.1.1 o superior (probado en 26.1.2-74 y 26.3-262).
- Volcado sin tirones: bytes por ranura en caché e inventario sucio aparte (re-medido: ~1–17 ms con 1200 llenos).
- Estados `ON`/`OFF` con comillas en los idiomas (antes salía «state.OFF»).


### Documentación
- 2026-11-25: diseño (`docs/superpowers/specs/2026-11-25-rpgroll-utilities-design.md`) y documentos de
  la Fase 0: PROJECT_PLAN, ARCHITECTURE, FEATURES, COMPATIBILITY, DEVELOPMENT_STATUS, BALANCE, SECURITY
  y CHANGELOG.

## Guía de actualización

Se completa con la primera versión publicada. Regla fija: antes de cada actualización con migración de
esquema, el plugin hace una copia automática de la base en `backups/`.
