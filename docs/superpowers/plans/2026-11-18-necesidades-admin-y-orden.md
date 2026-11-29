# Menú de admin de necesidades y orden — plan

> Ejecución inline (superpowers:executing-plans). Spec:
> `docs/superpowers/specs/2026-11-18-necesidades-admin-y-orden-design.md`.

**Goal:** menú de admin para las necesidades de RPGRoll-Extras y orden de cofres/inventario.
**Tech:** Paper 26.1.2, JUnit 5 + Mockito, módulo `:extras`.

## Global Constraints
- No compilar jars ni desplegar sin preguntar a Sack; `./gradlew :extras:test` sí.
- Textos en `lang/{es,en,pt_BR}.yml`, nada a mano en el código.
- Sin commits.

## Review Focus
- Shift+clic en casilla con ítem debe seguir moviendo el ítem (solo casilla vacía ordena).
- Un menú de plugin (holder null) o una mochila nunca se ordena.
- Ordenar nunca pierde ni duplica ítems (la suma de cantidades se conserva).
- Inmune activado con una condición puesta por umbral: la condición se quita.
- Escribir YAML conserva el resto de claves del archivo.

### Task 1: StatEngine — velocidad e inmunidad
Files: `extras/src/main/java/com/sack/rpgroll/extras/stat/StatEngine.java`, test `StatEngineTest`.
- `linkSpeeds(Map<String, Double>)`; `rateMultiplier` × `speeds.getOrDefault(id, 1.0)`.
- `decay(Player, StatDefinition)` y `regenerate(Player, StatDefinition)` package-private, usados por
  los ticks; saltan si AFK o inmune.
- `setImmune(Player, boolean)`, `isImmune(Player)`; persistencia en `initializePlayer`/`save` (clave
  PDC `needs_immune`, BYTE); `tickThresholdsFor` package-private, salta inmunes; al activar inmune
  quita las condiciones de umbrales activos y limpia `activeThresholds`.
- `NeedsSpeed.from(ConfigurationSection)` lee `needs-speed`.
Tests: speedScalesDecay, immunePlayerDoesNotDecay, immunePlayerSkipsThresholds,
settingImmuneRemovesThresholdConditions, needsSpeedReadsConfig.

### Task 2: Ajustes y menú de admin
Files: `extras/.../admin/NeedsSettings.java` (puro), `NeedsAdminMenu.java`, `ExtrasAdminCommand`
(sub `menu`), `ExtrasPlugin` (temperatura apagable, `linkSpeeds`, guardar YAML + reload).
- `NeedsSettings.nextSpeed(double) -> double` cicla 0.25,0.5,1,1.5,2,3; `toggle(List<String>, String)`;
  `idleStep(int, int delta) -> int` mínimo 60; `cureValue(StatDefinition) -> double` (start 0 → 0, si no max).
- `TemperatureSettingsLoader.enabled(JavaPlugin) -> boolean`.
Tests: NeedsSettingsTest (ciclo, toggle, mínimo, cureValue).

### Task 3: Orden
Files: `extras/.../sort/InventorySorter.java` (puro genérico), `SortGroup`, `SortListener`,
`SortCommand`.
- `InventorySorter.sort(List<T>, Ops<T>) -> List<T>`: junta y ordena; nulos/vacíos fuera.
- `SortListener`: clic MIDDLE o SHIFT_LEFT/RIGHT con `getCurrentItem()` vacío → ordena el inventario
  clicado si es ordenable; cancela el evento.
Tests: mergesPartialStacks, ordersByGroupThenName, keepsTotals, respectsMaxStack.

### Task 4: Textos y config
`config.yml` (`needs-speed`, `inventory-sort`), `temperature.yml` (`enabled`), lang ×3, config de prod.
Verificación: `./gradlew :extras:test` verde.
