# Utilities · Fusión de los archivos instalados — plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (en esta sesión) o
> superpowers:subagent-driven-development. Pasos con `- [ ]`.

**Objetivo:** que un servidor ya instalado reciba lo nuevo de los archivos de datos sin perder los cambios del dueño.

**Arquitectura:** `StockMerge` es puro: recibe tres textos y devuelve el fusionado y qué cambió. `StockFiles` pone los archivos, la copia
de serie, el respaldo y el log. `BlockFolder`, la base y `registerRecipes` lo llaman antes de leer.

**Tecnología:** Java, `org.yaml.snakeyaml` 2.x (viene con Paper) para saber en qué líneas está cada entrada, JUnit 5.

**Spec:** `docs/superpowers/specs/2026-12-25-utilities-fusion-archivos-design.md`. Base: 428cc15e.

## Reglas

- Solo `utilities/`, `utilities-machines/` y `docs/utilities/`. `…utilities.api` no cambia.
- Ante la duda, el archivo del dueño no se toca y el log lo dice.
- Una entrada es entera del dueño o entera de serie.
- `config.yml`, `storage.yml`, `performance.yml`, `security.yml`, `command-words.yml` y `lang/` quedan fuera.
- Pruebas: `./gradlew :utilities:test :utilities-machines:test`. Partida: 1 102 y 40 en verde.

## Foco de la revisión

1. Archivo del dueño con otro sangrado, CRLF, sin salto al final o con comentarios en la misma línea: se conserva y lo añadido encaja
   (tarea 1).
2. `recipes: {}` puesto a propósito para quitar todas: sigue vacío (tarea 1).
3. Una receta que el dueño pasó a varias líneas sin cambiar valores: cuenta como sin tocar y se actualiza entera (tarea 1).
4. Corte entre escribir el archivo y renovar la copia: la siguiente vez no cambia nada ni avisa (tarea 2).
5. Volver a un jar anterior: lo que el dueño no tocó vuelve a lo de esa versión, y lo suyo se queda (tarea 2).

## Tareas

### 1. `StockMerge`

**Archivos:** crear `utilities/src/main/java/com/sack/rpgroll/utilities/block/StockMerge.java`; prueba `…/block/StockMergeTest.java`;
recursos de prueba `utilities/src/test/resources/stock/{recipes,materials}-4b2.yml` (los de d3486022).

**Produce:**

```java
final class StockMerge {
    /** kept: entrada → texto de la nueva de serie, cuando se queda la del dueño. */
    record Result(String text, List<String> added, List<String> updated, List<String> removed, Map<String, String> kept) {
        boolean changed();
    }
    /** base es null si nunca se entregó nada. Vacío si mine no se lee, repite una clave o el resultado no sale como debe. */
    static Optional<Result> merge(String base, String mine, String next);
}
```

Las entradas se nombran `recipes.gear` o `ticks`. Los valores se comparan leídos: ni el estilo ni el orden de las claves cuentan.
Una entrada nueva va detrás de la que tiene delante en `next`, y si no está, al principio de su grupo; lleva los comentarios que tiene
justo encima y toma el sangrado de las del dueño. Un grupo que no existe se añade entero con su cabecera.

- [ ] Pruebas de la tabla del diseño, una por celda, sobre un `recipes.yml` de tres entradas: `untouchedEntryIsUpdated`,
  `ownersChangeStays`, `ownersChangeStaysAndIsReported` (`kept` = `{recipes.gear=gear: {tier: 2, …}}`), `deletedStaysDeleted`,
  `droppedStockEntryIsRemoved`, `newEntryIsAdded`, `ownersEntryWithANewStockNameStays`, `ownersOwnEntryStays`.
- [ ] Pruebas del texto: `untouchedFileIsReplacedWhole` (`text` igual a `next`), `commentsAndOrderStay`, `inlineCommentOfAnUpdatedEntry`
  (se va con el valor viejo), `fourSpaceIndentIsKept`, `crlfIsKept`, `noFinalNewline`, `newEntryBringsItsComment`,
  `newEntryGoesAfterItsNeighbour`, `newGroupIsAdded`.
- [ ] Pruebas de los límites: `emptyFlowGroupStaysEmpty`, `sameValuesInAnotherStyleIsUntouched`, `recipeIsNeverMixed` (el dueño cambia
  `amount`, la de serie `ingredients`: queda la suya entera), `brokenFileGivesNothing`, `repeatedKeyGivesNothing`, `withoutBaseOnlyAdds`.
- [ ] Con los archivos de verdad: `everyStockFileMergesWithItself` (todos los `.yml` de datos y de `blocks/` de los dos módulos: sin
  cambios), `from4b2Untouched` (sin tocar y con un comentario propio al final: mismas entradas que el de hoy) y
  `from4b2WithOwnersChanges` (`gear` cambiada, `rod` borrada, `mi_pieza` añadida: las tres siguen así y el resto es lo de hoy).
- [ ] Ver fallar, escribir, ver pasar: `./gradlew :utilities:test --tests '*StockMergeTest'`.
- [ ] Commit: `feat(utilities): fusión de tres versiones de un YAML`.

### 2. `StockFiles`

**Archivos:** crear `…/block/StockFiles.java`; prueba `…/block/StockFilesTest.java` (con `JarResourcesTest.jar` y `@TempDir`).

**Consume:** `StockMerge.merge`, `JarResources.has/open`. **Produce:**

```java
public final class StockFiles {
    public StockFiles(Path dataFolder, JarResources jar, String name, Logger log); // name: para el log, "RPGRoll-Utilities"
    /** El archivo path del jar en la misma ruta: lo copia si falta; si está, lo fusiona. */
    public void sync(String path);
    /** Lo mismo con el archivo del servidor en otro sitio (un bloque movido a una subcarpeta). */
    public void sync(String path, Path file);
}
```

`.stock/<path>`, `backups/archivos-<yyyyMMdd-HHmmss>/<path>` (una sola carpeta por instancia, creada al primer cambio). Escribir es
temporal al lado y `move` atómico. Un `IOException` se anota y el arranque sigue.

- [ ] Pruebas: `missingFileIsCopied`, `sameStockTouchesNothing` (ni la fecha del archivo ni un respaldo), `updateMergesAndBacksUp`
  (respaldo idéntico al de antes), `brokenFileIsLeftAloneAndRetried` (`.stock` no avanza; arreglado, el siguiente arranque fusiona),
  `cutBetweenFileAndStock` (archivo nuevo con `.stock` viejo: sin cambios, sin avisos y `.stock` al día), `olderJarGoesBack`,
  `conflictIsReportedOnce` (el segundo arranque no avisa), `noStockYetOnlyAdds`, `logSaysWhatChanged`.
- [ ] Ver fallar, escribir, ver pasar: `--tests '*StockFilesTest'`. Commit: `feat(utilities): entrega los archivos de serie con copia y respaldo`.

### 3. Engancharlo

**Archivos:** modificar `block/BlockFolder.java` (`syncDefaults(File folder, JarResources jar, StockFiles stock)`), `block/BlockRegistry.java`,
`UtilitiesPlugin.java` (onEnable: `materials.yml`, `recipes.yml`, `fluids.yml` y `energy.yml` por `StockFiles`, los otros cuatro como hoy;
`registerRecipes`: `sync` antes de `expansions.recipes` si el archivo está en la carpeta del plugin y su jar lo trae) y
`MachinesPlugin.java` (fuera el `saveResource` de `recipes.yml`: lo copia `registerRecipes`). Pruebas: `BlockFolderTest`, `BlockRegistryTest`.

- [ ] Pruebas: `installedBlockIsMerged` (`ticks` nuevo, `craft` del dueño intacto), `movedBlockIsMergedWhereItIs`,
  `disabledBlockStaysDisabled`, `deletedBlockDoesNotComeBack` con el de serie cambiado, `freshCopyLeavesItsStock`.
- [ ] Ver fallar, escribir, ver pasar las dos suites enteras. Commit: `feat(utilities): los archivos instalados reciben lo nuevo`.

### 4. Banco

Copia del banco de la 4E en contenedor propio (`utilities-qa-fusion`, puertos 25755-25758, volúmenes propios); el de la 4E no se toca.

- [ ] `sin-stock`: arranque sobre lo instalado. `/rpgu validate` «Todo en orden», mismos dispositivos, depósitos y ranuras que antes, y
  segundo arranque sin una sola línea de fusión.
- [ ] `desde-4b2`: archivos y `.stock` de d3486022 en la base y de 6 bloques, con cambios del dueño (receta cambiada, material borrado,
  receta propia, bloque apagado, bloque en subcarpeta, `ticks` cambiado). Tras arrancar: sus seis cambios siguen, 71 tipos o los que toquen
  sin problemas nuevos, y `upgrade_speed` y `material_dense` se fabrican con un bot.
- [ ] `roto`: `recipes.yml` con YAML inválido. Arranca, avisa, no lo toca; arreglado, fusiona.
- [ ] `corte`: `docker kill` durante el arranque, cinco veces en momentos distintos. Siempre un archivo legible y el mismo resultado final.
- [ ] Tiempo que añade al arranque: menos de 200 ms sin cambios. Un arranque en 26.3.

### 5. Cierre

- [ ] `docs/utilities/`: ARCHITECTURE (cómo se entrega un archivo), CHANGELOG (y quitar «renuévalos a mano» de las notas sin publicar), QA,
  DEVELOPMENT_STATUS; una línea en la cabecera de `materials.yml`, `recipes.yml`, `fluids.yml` y `energy.yml`: qué pasa al actualizar.
- [ ] Las dos suites en verde, revisión final del diff, avance rápido comprobado, push y memoria al día.
