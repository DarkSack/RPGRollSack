# RPGRoll Utilities — Historial de cambios

Formato: una sección por versión publicada de cada plugin. Cada versión incluye una nota de
actualización (qué migra, qué hay que tocar en la configuración, si hace falta copia antes de actualizar).

## Sin publicar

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
