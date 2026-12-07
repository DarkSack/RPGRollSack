# RPGRoll-Dungeons · Fase 2: ruinas naturales — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** ruinas que Minecraft coloca solo en chunks nuevos por un datapack que escribe Dungeons, con guardianes que
despiertan al entrar, cofres cerrados hasta despejar y la Cripta olvidada de fábrica. Sale como Dungeons 1.2.0.

**Arquitectura:**
- `naturals/<id>.yml` → `NaturalLibrary`. `NaturalValidator` decide qué natural puede llegar al datapack.
- `DatapackContent` (JSON puro, sin disco) y `DatapackInstaller` (disco, `manifest.yml`, hashes, retiradas) escriben
  `<mundo principal>/datapacks/rpgroll-dungeons/`. `NaturalService` junta biblioteca, validador, instalador y estado.
- En juego, `NaturalSites` encuentra ruinas con `chunk.getStructures()`, las despierta, lleva sus guardianes y guarda su
  estado en `SiteStore`. `SiteLifecycle` tiene las reglas puras. `RuinLockListener` cierra los contenedores.

**Tecnologías:** Paper API 26.1.1, Java 25, JUnit 5 y Mockito 5.23.0, Gson (viene con Paper).

**Spec:** `docs/superpowers/specs/2026-12-06-dungeons-fase2-naturales-design.md` (aprobado por Sack el 2026-12-06).

**Decisiones mías para este plan (Sack puede cambiarlas al revisarlo):**
1. `spacing` por defecto 32. `fixed-height` por defecto `min-y` 0 y `max-y` 60.
2. Cada entrada de la etiqueta de biomas va con `"required": false`: un bioma mal escrito no tumba el datapack entero.
3. Una natural con un problema bloqueante nunca entra al datapack. Si ya estaba, conserva sus archivos viejos con la
   etiqueta de biomas vacía, igual que una retirada.
4. Una natural retirada (YAML borrado) conserva en disco sus archivos tal como estaban; solo se vacía su etiqueta de
   biomas. Así no hace falta guardar su configuración.
5. Los guardianes no se guardan con el chunk (`setPersistent(false)`). Tras un reinicio no queda ninguno y el sitio
   está dormido sin despejar.
6. Una natural sin guardianes: la primera visita asigna el botín y deja el sitio despejado. `respawn` vuelve a llenar.
7. Al volver a armarse (`respawn`) solo se rellenan los contenedores de chunks cargados en ese momento.
8. La caché de sitios es por chunk. Se borra al descargarse el chunk.

## Restricciones globales

- Paquete `com.sack.rpgroll.dungeons.natural`, con subpaquetes `datapack` y `site`. Namespace `rpgroll_dungeons`.
  Carpeta del datapack `rpgroll-dungeons`.
- Solo llamadas a la Lib que existan en RPGRoll-Lib 1.1.14 (commit `1c5e8d9c`). No se toca `common/`.
- Nunca modificar un chunk que ya existía. Nunca lanzar `/minecraft:reload`.
- Versión `1.2.0` en `dungeons/build.gradle.kts` y `plugin.yml`.
- Lo de hoy sigue igual: mazmorras de sitio fijo, sus YAML y sus comandos.
- Textos al jugador y al admin por lang (`es`, `en`, `pt_BR`), con claves nuevas en los tres. Logs de consola en
  español. Comentarios en español.
- Trabajo en el worktree `E:\Dev\scratchpad\rpgroll-dungeons-fase2` (rama `dungeons-fase2`). Nunca `git add -A`.
  Commits sin líneas de atribución.
- `./gradlew :dungeons:test` se corre sin preguntar. **Compilar jars (`jar`, `shadowJar`, `build`) solo con el sí de
  Sack.** Descargar Paper 26.3 solo con el sí de Sack.
- Publicar en tienda o docs, hacer push y desplegar en main: solo con el sí de Sack.

## Foco de revisión

1. **Un YAML malo no puede romper la generación del servidor**: `spacing <= separation`, un bioma inexistente o una
   estructura borrada dejan esa natural fuera (o vacía), y el resto del datapack sigue cargando. Pruebas en la tarea 5.
2. **Un cofre de doble ancho con una mitad de la ruina** se trata como de la ruina. Prueba en la tarea 9.
3. **Un cofre puesto por un jugador dentro de la ruina** no se cierra ni se rellena. Prueba en la tarea 8.
4. **Reinicio con un sitio despierto**: no quedan guardianes y el sitio no cuenta como despejado. Prueba en la tarea 8.
5. **Dos jugadores en la ruina y uno se va**: el sitio no se duerme mientras quede alguien a 16 bloques. Prueba en la
   tarea 8.

---

### Tarea 0: Prueba desechable del datapack (puerta de todo lo demás)

Nada de esta tarea entra al repositorio salvo el resultado, que se apunta en el diseño.

**Archivos:**
- Crear: `E:\Dev\scratchpad\dungeons-fase2-qa\` (banco nuevo; tomar como modelo `E:\Dev\scratchpad\dungeons-qa-20261204`).
- Modificar: `docs/superpowers/specs/2026-12-06-dungeons-fase2-naturales-design.md` (sección nueva «9. Resultado de la
  prueba del datapack»).

- [ ] **Paso 1: Montar el banco.** Contenedor Docker `dungeons-fase2-qa` (`eclipse-temurin:25-jre`), Paper 26.1.2 (el
  jar del banco anterior). Mundo **normal**, no plano: con `level-type=minecraft:normal` y `level-seed=20261206`.
  Un mundo plano no genera estructuras de datapack. RCON y juego en puertos libres por encima de 25686. Sin plugins.
- [ ] **Paso 2: Escribir las plantillas de prueba.** Un script Python de usar y tirar (escritor NBT mínimo con gzip)
  genera `spike_big.nbt` y `spike_small.nbt`. `spike_big` es un muro hueco de piedra de 64×16×64 con lana de color
  en las esquinas. `spike_small` mide 9×5×9.
- [ ] **Paso 3: Escribir el datapack a mano** en `world/datapacks/rpgroll-dungeons/`, con los cinco archivos por
  estructura que fija la tarea 4 y `pack.mcmeta` `{"pack":{"description":"spike","min_format":[101,0],"max_format":[101,1]}}`.
  Añadir `data/rpgroll_dungeons/predicate/in_spike_big.json`, un `minecraft:location_check` con
  `"predicate":{"structures":"rpgroll_dungeons:spike_big"}`.
- [ ] **Paso 4: Arrancar y comprobar.** Con RCON y un bot de mineflayer
  (`NODE_PATH=E:/Dev/SackitoNetwork/e2e/bot/node_modules`):
  - `datapack list` incluye `file/rpgroll-dungeons` activo, sin errores en el log;
  - `locate structure rpgroll_dungeons:spike_big` y `spike_small` responden con coordenadas;
  - al llevar al bot a esas coordenadas, sus bloques (`blockAt`) muestran la lana de las esquinas de `spike_big`
    completa (las 64×64 en varios chunks);
  - `execute as <bot> at @s if predicate rpgroll_dungeons:in_spike_big` es verdadero dentro y falso fuera;
  - `sink` (altura de inicio negativa con `project_start_to_heightmap`) y `bury` dejan la pieza hundida.
- [ ] **Paso 5: Retirar una estructura con chunks ya generados.** Borrar los archivos de `spike_small`, reiniciar
  y anotar qué dice el log al cargar sus chunks. Después reponer sus archivos con la etiqueta de biomas vacía,
  reiniciar y anotar lo mismo. Así se confirma la decisión 4.
- [ ] **Paso 6: Probar en 26.3.** Buscar en la API de PaperMC si hay builds de 26.3. Si las hay, **pedir a Sack el sí
  para descargar el jar** y repetir los pasos 3 a 5. Anotar el `pack.mcmeta` que acepta (si 101 no vale, el valor que
  pide el log).
- [ ] **Paso 7: Apuntar el resultado** en la sección 9 del diseño: por versión, qué pasó en cada comprobación, el
  `pack.mcmeta` válido y cualquier campo del JSON que haya habido que cambiar. **Si algo falla, parar y avisar a Sack
  antes de seguir.** Commit: `Dungeons: resultado de la prueba del datapack (fase 2)`.

### Tarea 1: Paleta con estados de bloque

**Archivos:**
- Modificar: `dungeons/src/main/java/com/sack/rpgroll/dungeons/structure/StructureDefinition.java` (tipo de `palette`).
- Modificar: `dungeons/src/main/java/com/sack/rpgroll/dungeons/structure/StructureParser.java`.
- Modificar: `dungeons/src/main/java/com/sack/rpgroll/dungeons/structure/StructurePasteEngine.java` (`placeCustom`).
- Modificar: `dungeons/src/main/resources/structures/_reference_full.yml` (documentar el estado de bloque y quitar el
  aviso de que no hay orientación).
- Test: `dungeons/src/test/java/com/sack/rpgroll/dungeons/structure/StructureParserTest.java`.

**Interfaces:**
- Produce: `StructureDefinition.palette()` pasa a `Map<Character, String>`: estado de bloque normalizado,
  `minecraft:<id>` o `minecraft:<id>[k=v,...]`. `.` y espacio siguen siendo `minecraft:air` en la paleta.
- Produce: `static String StructureParser.normalizeState(String raw)`, paquete-privado. Devuelve null si no vale.

- [ ] **Paso 1: Pruebas que fallan**

```java
@Test void paletteAcceptsBlockState()        // 'S': "minecraft:stone_brick_stairs[facing=north,half=bottom]" → igual
@Test void paletteMaterialNameIsNormalized() // 'G': GLOWSTONE → "minecraft:glowstone"
@Test void paletteStateWithoutNamespace()    // 'C': "chest[facing=south]" → "minecraft:chest[facing=south]"
@Test void paletteRejectsUnknownBlock()      // 'X': NOT_A_BLOCK → palette no tiene 'X'
@Test void paletteRejectsOtherNamespace()    // 'M': "mymod:thing" → palette no tiene 'M'
@Test void dotAndSpaceAreAir()               // palette.get('.') y get(' ') == "minecraft:air"
```

Ajustar las pruebas actuales que comparaban con `Material`.

- [ ] **Paso 2:** `./gradlew :dungeons:test --tests '*StructureParserTest'`. Debe fallar (no compila).
- [ ] **Paso 3: Implementar.** El id base se valida con `Material.matchMaterial(base)` y debe ser un bloque.
  Las propiedades no se validan aquí: las comprueba `Bukkit.createBlockData` en `validate` (tarea 6) y al pegar.
  En `placeCustom`, convertir cada carácter a `BlockData` una sola vez. Antes de `setBlockData(data, false)`, aplicar
  `data.rotate(rotation)` y `data.mirror(mirror)`. Un estado que `createBlockData` rechace se salta con un aviso en
  el log, una vez por carácter.
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: la paleta CUSTOM acepta estados de bloque y se gira al pegar`.

### Tarea 2: Escritor NBT y plantilla desde CUSTOM

**Archivos:**
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/structure/nbt/NbtWriter.java`.
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/structure/nbt/TemplateWriter.java`.
- Test: `dungeons/src/test/java/com/sack/rpgroll/dungeons/structure/nbt/NbtTestReader.java` (lector mínimo, solo para
  las pruebas), `NbtWriterTest.java`, `TemplateWriterTest.java`.

**Interfaces:**
- Produce: `static byte[] NbtWriter.gzip(Map<String, Object> root)`. Raíz con nombre vacío. Valores admitidos:
  `Integer` (TAG_Int), `String` (TAG_String), `Map<String, ?>` (TAG_Compound) y `List<?>` (TAG_List). El tipo de la
  lista sale del primer elemento; una lista vacía es TAG_End. Cualquier otro tipo lanza `IllegalArgumentException`.
- Produce: `static byte[] TemplateWriter.fromCustom(StructureDefinition def, int dataVersion)`. Formato de plantilla de
  Minecraft:
  - `DataVersion` y `size` `[ancho, alto, largo]`;
  - `palette`: lista de `{Name, Properties?}` sin repetir;
  - `blocks`: lista de `{pos:[x,y,z], state}`, con x = columna, y = capa, z = fila, sin anclaje;
  - `entities` vacía.

  Un `.` escribe aire. Un espacio, o un carácter que no está en la paleta, no escribe nada.

- [ ] **Paso 1: Pruebas que fallan**

```java
// NbtWriterTest
@Test void roundTripsNestedCompound()  // {a:1, b:"x", c:{d:[1,2]}} → NbtTestReader devuelve lo mismo
@Test void emptyListIsWritten()        // {l:[]} → l == List.of()
@Test void rejectsUnsupportedType()    // {f:1.5} → IllegalArgumentException
// TemplateWriterTest (estructura 3×3×3 del _reference_full)
@Test void sizeMatchesLayers()                 // size == [3,3,3]
@Test void dotWritesAirSpaceWritesNothing()    // capa con ". " → un bloque minecraft:air, la posición del espacio no aparece
@Test void blockStateSplitsNameAndProperties() // Name "minecraft:stone_brick_stairs", Properties {facing:north, half:bottom}
@Test void paletteHasNoDuplicates()            // 26 piedras → una sola entrada de paleta
@Test void dataVersionIsWritten()              // fromCustom(def, 4321) → DataVersion == 4321
```

- [ ] **Paso 2:** correr las pruebas y verlas fallar.
- [ ] **Paso 3: Implementar.** Big-endian con `DataOutputStream` sobre `GZIPOutputStream`.
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: escritor de plantillas NBT para estructuras CUSTOM`.

### Tarea 3: El YAML de una natural

**Archivos:**
- Crear en `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/`: `NaturalDefinition.java`, `GuardianSpec.java`,
  `NaturalParser.java`, `NaturalLibrary.java`.
- Crear: `dungeons/src/main/resources/naturals/_reference_full.yml` (todos los campos, comentados en español, como el
  ejemplo de §5.2 del diseño).
- Test: `dungeons/src/test/java/com/sack/rpgroll/dungeons/natural/NaturalParserTest.java`.

**Interfaces (produce):**

```java
public record NaturalDefinition(String id, boolean enabled, String displayName, String structureId,
        List<String> biomes, int spacing, int separation, int salt, Placement placement, Terrain terrain,
        Avoid avoid /* null si no hay */, List<GuardianSpec> guardians, String lootTable /* null si no hay */,
        long respawnMillis /* -1 = never */) implements RPGContent {
    public enum PlacementType { SURFACE, FIXED_HEIGHT }
    public record Placement(PlacementType type, int sink, int minY, int maxY) {}
    public enum Terrain { NONE, BEARD_THIN, BEARD_BOX, BURY, ENCAPSULATE;
        public String json() { return name().toLowerCase(Locale.ROOT); } }
    public record Avoid(String structureSet, int chunks) {}
}
public record GuardianSpec(String mobId /* null si es entity */, String entity /* null si es mob */,
        String fallback /* null si no hay */, int amount) {}
public final class NaturalParser implements ContentParser<NaturalDefinition> {
    public static int defaultSalt(String id) { /* Math.floorMod(("rpgroll_dungeons:" + id).hashCode(), Integer.MAX_VALUE) */ }
}
public class NaturalLibrary extends ContentManager<NaturalDefinition> // carpeta "naturals", label "ruina natural",
                                                                      // optionalContent() = true
```

Reglas del parser:
- `id` y `structure` son obligatorios; sin ellos, `IllegalArgumentException`.
- `enabled` vale `true` por defecto.
- `spacing` vale 32 por defecto, acotado a 1..4096. `separation` vale `spacing / 2` por defecto, acotado a 0..4096.
  Que `spacing` sea mayor que `separation` no se corrige aquí: lo marca el validador.
- `salt` ausente o 0 pasa a `defaultSalt(id)`.
- `placement.type`: `surface` o `fixed-height`. `sink` vale 0 por defecto. `min-y`/`max-y` valen 0/60.
- `terrain`: `beard_thin` por defecto en superficie y `bury` a altura fija.
- `avoid.chunks` se acota a 1..16.
- `amount` vale 1 por defecto, con mínimo 1.
- `respawn`: `never` o ausente es -1; si no, `DurationParser.parseMillis`, y un 0 resultante es -1.

- [ ] **Paso 1: Pruebas que fallan**

```java
@Test void fullFileParses()            // el YAML de §5.2: spacing 40, separation 16, SURFACE sink 6, BURY,
                                       // avoid minecraft:villages 6, 2 guardianes (SKELETON×3, ZOMBIE×2),
                                       // loot minecraft:chests/simple_dungeon, respawn -1, 4 biomas en orden
@Test void defaultsApply()             // solo id+structure → enabled, 32/16, salt == defaultSalt(id), SURFACE 0, BEARD_THIN, -1
@Test void fixedHeightDefaultsToBury() // placement.type fixed-height, sin terrain → BURY, minY 0, maxY 60
@Test void missingStructureThrows()
@Test void avoidChunksClampedTo16()    // chunks: 40 → 16
@Test void respawnDurationParsed()     // "7d" → 604_800_000
@Test void mobGuardianKeepsFallback()  // {mob: forest_goblin, fallback: ZOMBIE, amount: 2}
@Test void defaultSaltIsStableAndPositive() // dos llamadas iguales, >= 0, distinto entre dos ids
```

- [ ] **Paso 2:** correr las pruebas y verlas fallar.
- [ ] **Paso 3: Implementar.**
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: YAML de ruinas naturales`.

### Tarea 4: Contenido del datapack

**Archivos:**
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/datapack/DatapackContent.java`.
- Test: `dungeons/src/test/java/com/sack/rpgroll/dungeons/natural/datapack/DatapackContentTest.java`.

**Interfaces:**
- Consume: `NaturalDefinition` (tarea 3).
- Produce:

```java
public final class DatapackContent {
    public static final String NAMESPACE = "rpgroll_dungeons";
    public static final String PACK_MCMETA = /* el de la tarea 0 */;
    /** Rutas relativas a la carpeta del datapack → bytes. Orden alfabético. */
    public static SortedMap<String, byte[]> filesFor(NaturalDefinition n, boolean active, byte[] template);
    public static String biomeTagPath(String id); // data/rpgroll_dungeons/tags/worldgen/biome/has_structure/<id>.json
    public static byte[] biomeTag(List<String> biomes); // biomes vacía → {"values":[]}
}
```

JSON exacto (Gson, con sangría). Si la tarea 0 cambió algún campo, gana lo que diga la sección 9 del diseño:
- `worldgen/structure/<id>.json`:
  - siempre: `type` `minecraft:jigsaw`, `biomes` `#rpgroll_dungeons:has_structure/<id>`, `spawn_overrides` `{}`,
    `terrain_adaptation` `terrain.json()`, `start_pool` `rpgroll_dungeons:<id>/start`, `size` 1,
    `max_distance_from_center` 80, `use_expansion_hack` false;
  - en superficie: `step` `surface_structures`, `start_height` `{"absolute": -sink}` y
    `project_start_to_heightmap` `WORLD_SURFACE_WG`;
  - a altura fija: `step` `underground_structures`,
    `start_height` `{"type":"minecraft:uniform","min_inclusive":{"absolute":minY},"max_inclusive":{"absolute":maxY}}`,
    sin `project_start_to_heightmap`.
- `worldgen/template_pool/<id>/start.json`: `fallback` `minecraft:empty`, un elemento de peso 1 con
  `element_type` `minecraft:single_pool_element`, `location` `rpgroll_dungeons:<id>`, `projection` `rigid` y
  `processors` `{"processors":[]}`.
- `worldgen/structure_set/<id>.json`:
  - `structures` `[{"structure":"rpgroll_dungeons:<id>","weight":1}]`;
  - `placement` `{"type":"minecraft:random_spread","spacing":..,"separation":..,"salt":..}`;
  - con `avoid`, además `"exclusion_zone":{"other_set":..,"chunk_count":..}`.
- Etiqueta de biomas: `{"values":[{"id":"<bioma o #etiqueta>","required":false}, ...]}`; inactiva, `{"values":[]}`.
- `structure/<id>.nbt`: los bytes de `template` tal cual.

- [ ] **Paso 1: Pruebas que fallan**

```java
@Test void fivePathsPerNatural()        // claves exactas de filesFor para "forgotten_crypt"
@Test void surfaceStructureJson()       // valores de arriba con sink 6 → start_height.absolute == -6
@Test void fixedHeightStructureJson()   // min 30 max 90 → uniform; sin project_start_to_heightmap; underground_structures
@Test void structureSetWithAvoid()      // exclusion_zone minecraft:villages / 6
@Test void structureSetWithoutAvoid()   // sin exclusion_zone
@Test void biomeEntriesAreOptional()    // cada entrada {"id":..., "required":false}, incluido "#minecraft:is_forest"
@Test void inactiveHasEmptyBiomeTag()   // active=false → values == []
@Test void templateBytesCopiedAsIs()
```

- [ ] **Paso 2:** correr las pruebas y verlas fallar.
- [ ] **Paso 3: Implementar.**
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: JSON del datapack de ruinas naturales`.

### Tarea 5: Instalador del datapack

**Archivos:**
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/util/AtomicFiles.java` (temporal + `ATOMIC_MOVE`, como
  `SafeFiles.writeAtomic` de WorldForge, copiado: Dungeons no depende de WorldForge).
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/datapack/DatapackInstaller.java`.
- Test: `dungeons/src/test/java/com/sack/rpgroll/dungeons/natural/datapack/DatapackInstallerTest.java` (`@TempDir`).

**Interfaces:**
- Consume: `DatapackContent` (tarea 4).
- Produce:

```java
public final class DatapackInstaller {
    public record Entry(NaturalDefinition natural, boolean active, boolean writable, byte[] template /* null si !writable */) {}
    public record Result(boolean changed, boolean firstInstall, Set<String> written, Set<String> retired) {}
    public DatapackInstaller(Path datapackDir, Logger logger);
    public Result install(List<Entry> entries) throws IOException;
    public boolean pendingRestart(String id); // hash actual del id != hash del id al arrancar
}
```

Reglas:
- `manifest.yml` guarda `ids: {<id>: <sha256 hex de los archivos de ese id, en orden de ruta>}`.
- El manifiesto se lee **una sola vez** por arranque, en el primer `install`; esos son los hashes «del arranque».
- `writable` y en el manifiesto: archivos nuevos de `filesFor`.
- `!writable` y en el manifiesto: se conservan sus archivos y solo se reescribe la etiqueta de biomas vacía.
- `!writable` y nuevo: no se escribe nada.
- Un id del manifiesto sin `Entry` queda **retirado**: se conservan sus archivos y se vacía su etiqueta de biomas.
- Solo se escribe un archivo si cambió. `changed` es verdadero si algún hash difiere del arranque.
- `firstInstall` es verdadero si no había manifiesto.
- Los archivos de la carpeta que no son de ningún id se dejan como están.

- [ ] **Paso 1: Pruebas que fallan**

```java
@Test void firstInstallWritesEverythingAndIsPending()
@Test void sameContentChangesNothing()             // segundo instalador sobre la misma carpeta: changed=false, mtime igual
@Test void changedSpacingRewritesAndIsPending()
@Test void pendingSurvivesSecondInstallInSameBoot() // mismo objeto, dos install con el cambio → sigue pending
@Test void removedNaturalIsRetired()               // structure json intacto, etiqueta de biomas values []
@Test void notWritableNewNaturalIsSkipped()        // ningún archivo con ese id
@Test void notWritableKnownNaturalKeepsOldFiles()  // .nbt y JSON viejos iguales, etiqueta vacía
@Test void noTempFilesLeft()                        // ningún *.tmp tras install
```

- [ ] **Paso 2:** correr las pruebas y verlas fallar.
- [ ] **Paso 3: Implementar.**
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: instalador del datapack con manifiesto y retiradas`.

### Tarea 6: Validación, servicio y comandos

**Archivos:**
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/NaturalValidator.java`.
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/NaturalService.java`.
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/NaturalStatus.java`.
- Modificar: `dungeons/src/main/java/com/sack/rpgroll/dungeons/command/DungeonAdminCommand.java`
  (`natural list|locate`, `validate`, uso y autocompletado).
- Modificar: `dungeons/src/main/resources/lang/es.yml`, `en.yml`, `pt_BR.yml`.
- Test: `dungeons/src/test/java/com/sack/rpgroll/dungeons/natural/NaturalValidatorTest.java`.

**Interfaces:**
- Consume: `NaturalDefinition`, `StructureDefinition`, `DatapackInstaller`, `TemplateWriter`, `DungeonValidator.Problem`.
- Produce:

```java
public final class NaturalValidator {
    public NaturalValidator(Function<String, Optional<StructureDefinition>> structures, Predicate<String> nbtExists,
            Predicate<String> biomeOrTagExists, Predicate<String> blockStateValid, Predicate<String> mobExists,
            Predicate<String> entityTypeExists, Predicate<String> lootTableExists,
            Function<StructureDefinition, int[]> size /* [ancho, alto, largo] */);
    public List<DungeonValidator.Problem> validate(NaturalDefinition n);
    public boolean writable(NaturalDefinition n); // sin problemas bloqueantes
}
public enum NaturalStatus { ACTIVE, PENDING_RESTART, DISABLED }
public final class NaturalService {
    public NaturalService(NaturalLibrary naturals, StructureLibrary structures, NaturalValidator validator,
            DatapackInstaller installer, Path structuresDir, Predicate<String> registered /* rpgroll_dungeons:<id> en Registry.STRUCTURE */,
            BooleanSupplier globallyEnabled, IntSupplier dataVersion, Logger logger);
    public DatapackInstaller.Result install();       // arma las Entry y avisa en consola (textos en la tarea 10)
    public NaturalStatus status(String id);          // DISABLED si !enabled o !global; PENDING_RESTART si pendingRestart o no registrada
    public boolean live(NaturalDefinition n);        // enabled && global && registered: lo usan los sitios
    public Collection<NaturalDefinition> all();
}
```

Problemas, con clave bajo `validate.`. Los bloqueantes impiden escribir la natural:

| Clave | Bloquea | Cuándo |
|---|---|---|
| `natural-structure-missing` `{structure}` | sí | no existe en `structures/` |
| `natural-schematic` | sí | la estructura es SCHEMATIC |
| `natural-nbt-missing` `{structure}` | sí | NATIVE sin `structures/<id>.nbt` |
| `natural-bad-state` `{state}` | sí | un estado de la paleta CUSTOM que `createBlockData` rechaza |
| `natural-spacing` `{spacing}` `{separation}` | sí | `spacing <= separation` |
| `natural-height` `{min}` `{max}` | sí | `min-y > max-y` |
| `natural-no-biomes` | no | lista vacía |
| `natural-unknown-biome` `{biome}` | no | ni bioma ni etiqueta del registro |
| `natural-unknown-mob` `{mob}` | no | id de Mobs que no existe y sin `fallback` |
| `natural-unknown-entity` `{entity}` | no | `entity` o `fallback` que no es un `EntityType` válido para aparecer |
| `natural-unknown-loot` `{table}` | no | `Bukkit.getLootTable` no la encuentra |
| `natural-too-big` `{size}` | no | ancho o largo > 64 |

Comandos:
- `/dungeonadmin natural list`: cabecera y una línea por natural con `{id} {status} {biomes} {spacing} {separation}
  {cleared}`. `{cleared}` viene de `SiteStore.clearedCount` (tarea 7); hasta entonces es 0.
- `/dungeonadmin natural locate <id>`: solo jugadores. Usa `Registry.STRUCTURE.get(new NamespacedKey("rpgroll_dungeons", id))`;
  si es null, aviso de reinicio pendiente. Si no, `world.locateNearestStructure(loc, structure, 100, false)`. El
  resultado es un mensaje con `{x} {y} {z}` y clic que ejecuta `/tp {x} {y} {z}`.
- `validate` sin id revisa mazmorras y naturales. Con id, la mazmorra o la natural con ese id. Las naturales usan
  la misma cabecera y el mismo resumen que las mazmorras. Una natural con reinicio pendiente añade
  `natural-pending-restart` como aviso.
- Textos en español (en/pt_BR con el mismo sentido):
  - `validate.natural-pending-restart`: «hay cambios sin aplicar: reinicia el servidor»;
  - `command.dungeonadmin.natural.status.active`: «activa»;
  - `...status.pending_restart`: «pendiente de reinicio»;
  - `...status.disabled`: «desactivada».

- [ ] **Paso 1: Pruebas que fallan.** Una prueba por fila de la tabla, con su clave y `blocking`. Además:
  `cleanNaturalHasNoProblems`, `writableFalseWithBlocking`, `fallbackCoversUnknownMob`.
- [ ] **Paso 2:** correr las pruebas y verlas fallar.
- [ ] **Paso 3: Implementar** validador, estado, servicio, comandos y textos.
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: validar ruinas naturales y comandos natural list/locate`.

### Tarea 7: Sitios y su almacén

**Archivos:**
- Crear en `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/site/`: `SiteKey.java`, `SiteRecord.java`,
  `SiteStore.java`.
- Test: `dungeons/src/test/java/com/sack/rpgroll/dungeons/natural/site/SiteStoreTest.java` (`@TempDir`).

**Interfaces (produce):**

```java
public record SiteKey(UUID world, int minX, int minY, int minZ) {
    public static SiteKey of(UUID world, BoundingBox box); // esquina mínima, redondeada hacia abajo
    public String asString();                           // "<uuid>:<x>,<y>,<z>"
    public static Optional<SiteKey> parse(String raw);
}
public final class SiteRecord {           // mutable; solo en el hilo principal
    public String naturalId(); public boolean cleared(); public long clearedAt();
    public void markCleared(long now); public void rearm(); // rearm: cleared=false
    public Set<Long> containers();        // posiciones empaquetadas con BlockPos-style long (x 26 bits, z 26, y 12)
    public Set<Long> scannedChunks();     // Chunk.getChunkKey
}
public final class SiteStore {
    public SiteStore(Path folder /* data/naturals */, Executor async, Logger logger);
    public Optional<SiteRecord> get(SiteKey key);
    public SiteRecord getOrCreate(SiteKey key, String naturalId);
    public void markDirty(SiteKey key);   // guarda ese mundo fuera del hilo principal, como mucho una vez por segundo
    public int clearedCount(String naturalId);
    public void flush();                  // síncrono, en onDisable
}
```

Un archivo por mundo, `<uuid>.yml`, cargado la primera vez que se pide. Un archivo que no se puede leer se renombra a
`<uuid>.yml.roto`; se avisa en el log y se empieza vacío. La foto para guardar se toma en el hilo principal y se
escribe con `AtomicFiles` en `async`.

- [ ] **Paso 1: Pruebas que fallan**

```java
@Test void keyRoundTrips()             // parse(asString()) == key; parse("basura") vacío
@Test void recordRoundTrips()          // getOrCreate, markCleared(123), 2 contenedores, flush, store nuevo → iguales
@Test void unknownKeyIsEmpty()
@Test void clearedCountPerNatural()    // 2 despejados de "a", 1 de "b", 1 sin despejar de "a" → a=2, b=1
@Test void brokenFileIsSetAside()      // YAML inválido → <uuid>.yml.roto existe y get() vacío
@Test void packedPositionRoundTrips()  // negativos incluidos: (-30000000, -64, 29999999)
```

- [ ] **Paso 2:** correr las pruebas y verlas fallar.
- [ ] **Paso 3: Implementar.** Conectar `{cleared}` de `natural list` a `clearedCount`.
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: registro de sitios de ruinas naturales`.

### Tarea 8: Despertar, guardianes, botín y despeje

**Archivos:**
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/site/SiteLifecycle.java` (reglas puras).
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/site/NaturalSites.java`.
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/site/NaturalSiteListener.java` (muerte de
  guardián, descarga de entidades, carga y descarga de chunk).
- Modificar: `dungeons/src/main/java/com/sack/rpgroll/dungeons/engine/SpawnSpots.java` (pasa a `public`, método nuevo).
- Modificar: los tres lang (`natural.wake`, `natural.cleared`).
- Test: `SiteLifecycleTest.java`, `NaturalSitesTest.java` (Mockito) y `SpawnSpotsTest.java` (casos nuevos).

**Interfaces:**
- Consume: `NaturalService.live`, `NaturalLibrary`, `SiteStore`, `SiteKey`, `MobsIntegration.spawnMob`.
- Produce:

```java
final class SiteLifecycle {
    static final long SLEEP_AFTER_MILLIS = 60_000;
    static final int NEARBY_MARGIN = 16;
    static boolean canWake(SiteRecord record /* null = nunca visitado */, NaturalDefinition n, boolean live, long now);
    static boolean shouldSleep(long lastSeenNearby, long now);
}
public final class SpawnSpots { public static Location inBox(World world, BoundingBox box, RandomGenerator random); } // null si no hay sitio
public final class NaturalSites {
    public static final String GUARDIAN_KEY = "natural_site"; // NamespacedKey(plugin, ...) con la SiteKey en texto
    public NaturalSites(Plugin plugin, NaturalService service, NaturalLibrary naturals, SiteStore store,
            LangManager lang, LongSupplier clock, RandomGenerator random);
    public void tick();                              // cada 20 ticks
    public void onChunkLoad(Chunk chunk);
    public void onChunkUnload(Chunk chunk);
    public void onGuardianDeath(LivingEntity entity);
    public void onEntitiesUnload(List<Entity> entities);
    public boolean isLockedContainer(Block block);   // de la ruina y con el sitio despierto
    public void refreshLive();                       // tras reload: duerme los sitios de naturales que ya no están vivas
    public void shutdown();                          // retira guardianes y store.flush()
}
```

Comportamiento (diseño §5.4 y §5.5):
- **`tick`:** solo cuentan jugadores en supervivencia o aventura. Se miran los sitios del chunk del jugador, de una
  caché por chunk hecha con `chunk.getStructures()` y filtrada al namespace `rpgroll_dungeons` con una natural
  conocida. Jugador dentro de la caja y `canWake` → despertar. A los sitios despiertos con alguien a menos de
  `NEARBY_MARGIN` se les renueva `lastSeen`; si `shouldSleep`, se duermen.
- **Despertar:**
  - `getOrCreate` y escaneo de los chunks cargados de la caja que no estén en `scannedChunks`: los `Container`
    dentro de la caja pasan a `containers`;
  - a los contenedores de la ruina vacíos y sin tabla se les pone la `loot-table` con
    `setLootTable(tabla, semilla)`, con semilla `Objects.hash(key)`;
  - aparecen los guardianes en `SpawnSpots.inBox`, con `setPersistent(false)`, `setRemoveWhenFarAway(false)` y la
    clave en el PDC;
  - `natural.wake` a los de dentro.
  - Sin guardianes: el botín como arriba y `markCleared` en el acto.
- **`onChunkLoad`:** si el chunk corta un sitio con registro y no está escaneado, se escanea. Si el sitio está
  despierto, sus contenedores nuevos reciben botín.
- **Muerte del último guardián:** `markCleared(now)`, `markDirty`, `natural.cleared` a los de dentro. Se suelta el sitio.
- **Dormir** (por tiempo, o porque se descarga un guardián): se retiran los guardianes y el sitio vuelve a dormido
  sin despejar.
- **`respawn` vencido:** `rearm()` y se despierta como siempre, con el relleno de botín de arriba.
- Criaturas: `entity` con `world.spawnEntity`. `mob` con `MobsIntegration.spawnMob`; si no devuelve nada, `fallback`.
  Sin nada de eso, la entrada se salta.

- [ ] **Paso 1: Pruebas que fallan**

```java
// SiteLifecycleTest
@Test void wakesWhenNeverVisited()
@Test void noWakeWhenNotLive()
@Test void noWakeWhenClearedAndNeverRespawns()
@Test void wakesAfterRespawnElapsed()       // clearedAt 0, respawn 1000, now 1000 → true
@Test void noWakeBeforeRespawnElapsed()     // now 999 → false
@Test void sleepsAfterSixtySecondsAlone()   // 60_000 → true, 59_999 → false
// SpawnSpotsTest
@Test void inBoxFindsStandingSpotInsideBox()
@Test void inBoxReturnsNullWhenAllSolid()
// NaturalSitesTest (World, Chunk, GeneratedStructure, Player mockeados; reloj manual)
@Test void creativePlayerDoesNotWake()
@Test void guardiansAreNotPersistentAndTagged()   // verify(setPersistent(false)), PDC con la clave
@Test void playerChestPlacedAfterScanIsNotTheRuins() // contenedor que aparece tras el escaneo → isLockedContainer false
@Test void lastGuardianDeathClearsAndSaves()
@Test void staysAwakeWhileOnePlayerRemains()      // dos dentro, uno se va 61 s → despierto
@Test void restartLeavesSiteDormantNotCleared()   // NaturalSites nuevo con el mismo store: record sin cleared, canWake true
@Test void disabledNaturalSleepsOnRefresh()       // refreshLive con live=false → guardianes retirados
@Test void noGuardiansMeansClearedOnFirstVisit()
```

- [ ] **Paso 2:** correr las pruebas y verlas fallar.
- [ ] **Paso 3: Implementar.**
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: guardianes, botín y despeje de las ruinas naturales`.

### Tarea 9: Cierre de los contenedores

**Archivos:**
- Crear: `dungeons/src/main/java/com/sack/rpgroll/dungeons/natural/site/RuinLockListener.java`.
- Modificar: los tres lang (`natural.locked`: «Los guardianes vigilan este cofre»).
- Test: `dungeons/src/test/java/com/sack/rpgroll/dungeons/natural/site/RuinLockListenerTest.java`.

**Interfaces:**
- Consume: `NaturalSites.isLockedContainer(Block)`.
- Produce: `public RuinLockListener(NaturalSites sites, LangManager lang)`. Maneja estos eventos:
  - `InventoryOpenEvent`: se cancela y se avisa;
  - `BlockBreakEvent`: se cancela;
  - `InventoryMoveItemEvent`: si el origen es de la ruina, se cancela (tolvas y vagonetas);
  - `EntityExplodeEvent` y `BlockExplodeEvent`: los bloques cerrados se quitan de `blockList()`.

  Un `DoubleChest` está cerrado si lo está cualquiera de sus dos mitades.

- [ ] **Paso 1: Pruebas que fallan**

```java
@Test void openingLockedChestIsCancelledWithMessage()
@Test void openingUnlockedChestPasses()
@Test void breakingLockedChestIsCancelled()
@Test void hopperCannotPullFromLockedChest()
@Test void explosionSparesLockedChestOnly()   // blockList pierde el cerrado y conserva los demás
@Test void doubleChestWithOneLockedHalfIsLocked()
```

- [ ] **Paso 2:** correr las pruebas y verlas fallar.
- [ ] **Paso 3: Implementar.**
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: los cofres de una ruina se cierran mientras vivan sus guardianes`.

### Tarea 10: Conexión en el plugin y versión 1.2.0

**Archivos:**
- Modificar: `dungeons/src/main/java/com/sack/rpgroll/dungeons/DungeonsPlugin.java`.
- Modificar: `dungeons/src/main/java/com/sack/rpgroll/dungeons/command/DungeonAdminCommand.java` (`reload`).
- Modificar: `dungeons/src/main/resources/config.yml`, `plugin.yml` y `dungeons/build.gradle.kts`.
- Modificar: los tres lang (`natural.restart_needed`, `command.dungeonadmin.reload.ok` con `{naturals}`).

Lo que cambia:
- `DIRECTORIES` añade `"naturals"`.
- Carpeta del datapack: `getServer().getWorldContainer().toPath().resolve(getServer().getWorlds().getFirst().getName())
  .resolve("datapacks").resolve("rpgroll-dungeons")`.
- La versión de datos sale de `Bukkit.getUnsafe().getDataVersion()`.
- `registered` comprueba `Registry.STRUCTURE.get(new NamespacedKey("rpgroll_dungeons", id)) != null`.
- `NaturalService.install()` se llama en `onEnable` y en `reload`. Avisos en consola, exactos:
  - Primera vez: `✔ Ruinas naturales escritas en <ruta>. Reinicia el servidor para que empiecen a salir.` y
    `• Si no quieres la Cripta olvidada, pon enabled: false en naturals/forgotten_crypt.yml antes de reiniciar.`
  - Cambio: `⚠ Cambiaron las ruinas naturales: reinicia el servidor para aplicarlas.` Además, `natural.restart_needed`
    a los jugadores con `rpgrolldungeons.admin.*`.
- Una tarea cada 20 ticks para `NaturalSites.tick()`. Se registran `NaturalSiteListener` y `RuinLockListener`.
  En `onDisable`, `NaturalSites.shutdown()`. En `reload`, `naturalLibrary.reload()`, `install()` y `refreshLive()`.
- `config.yml` añade, con un comentario de dos líneas sobre el reinicio:

```yaml
naturals:
  enabled: true
```

- [ ] **Paso 1:** `./gradlew :dungeons:test`. Todo en verde: las pruebas de la Biblioteca siguen cargando.
- [ ] **Paso 2: Commit** `Dungeons 1.2.0: ruinas naturales conectadas al plugin`.

### Tarea 11: La Cripta olvidada

**Archivos:**
- Crear: `tools/dungeons/cripta.py`. Genera el YAML CUSTOM y se puede volver a correr.
- Crear: `dungeons/src/main/resources/structures/forgotten_crypt.yml` (salida del script).
- Crear: `dungeons/src/main/resources/naturals/forgotten_crypt.yml`.
- Modificar: `dungeons/src/test/java/com/sack/rpgroll/dungeons/engine/BundledContentTest.java`.

La estructura sigue §5.7 del diseño:
- 21 × 12 × 21, con `display-name` «&7Cripta olvidada».
- Arriba asoma una entrada de piedra musgosa, con escalera de bajada orientada.
- Abajo, una sala central con columnas y tres nichos con un cofre orientado cada uno.
- Telarañas, ladrillos agrietados y pocas antorchas.
- Espacios (dejar terreno) alrededor de la entrada, para que `bury` la asiente.

La natural: los biomas `#minecraft:is_forest`, `#minecraft:is_taiga`, `minecraft:plains` y `minecraft:meadow`;
`spacing` 40, `separation` 16; `surface` con `sink` 6; `bury`; `avoid` `minecraft:villages` a 6 chunks; guardianes
3 `SKELETON` y 2 `ZOMBIE`; `minecraft:chests/simple_dungeon`; `respawn: never`.

- [ ] **Paso 1: Prueba que falla** `forgottenCryptIsComplete`:
  - la estructura mide 21 de ancho, 12 de alto y 21 de largo;
  - ningún valor de la paleta es null;
  - hay exactamente 3 bloques cuyo estado empieza por `minecraft:chest[`;
  - la natural la nombra, con los valores de arriba;
  - `NaturalValidator` (con predicados de prueba que aceptan todo) no da problemas bloqueantes.
- [ ] **Paso 2:** correr la prueba y verla fallar.
- [ ] **Paso 3:** escribir `cripta.py`, correrlo y escribir la natural.
- [ ] **Paso 4:** `./gradlew :dungeons:test`. Todo en verde.
- [ ] **Paso 5: Commit** `Dungeons: la Cripta olvidada, primera ruina natural`.

### Tarea 12: Banco completo y compatibilidad con la Lib 1.1.14

- [ ] **Paso 1: Pedir a Sack el sí para compilar** los jars de desarrollo (`-Prpgroll.dev`) de Lib, Mobs, Guilds y
  Dungeons.
- [ ] **Paso 2: Montar el banco.** En el banco de la tarea 0, con mundo nuevo (semilla 20261206), instalar los jars y
  arrancar dos veces: la primera escribe el datapack y la segunda lo aplica. Comprobar que el primer arranque da los
  dos avisos exactos de la tarea 10.
- [ ] **Paso 3: Guion de bots** en `E:\Dev\scratchpad\dungeons-fase2-qa\scripts\qa.js`, con resultados en
  `resultados/*.json`. Cada línea pasa (PASS) o falla (FAIL):
  - `natural list` dice «activa»;
  - `natural locate forgotten_crypt` da coordenadas, y `/locate` las mismas;
  - el bot llega y hay 3 cofres;
  - entrar despierta 5 guardianes;
  - abrir, romper, tolva y TNT sobre un cofre cerrado no sueltan nada;
  - un cofre puesto por el bot dentro se abre;
  - matar a los 5 despeja el sitio y los cofres traen botín de `simple_dungeon`;
  - tras un reinicio, el sitio sigue despejado y no hay guardianes;
  - salir 61 s con guardianes vivos los retira, y volver los despierta de nuevo;
  - con `enabled: false` y `reload`, entrar no despierta nada;
  - una natural de prueba `qa_nether` (`fixed-height` 30–90, biomas `#minecraft:is_nether`) sale en el Nether;
  - `validate` sobre una natural con `spacing: 4` y `separation: 8` la bloquea, y el resto del datapack carga.
- [ ] **Paso 4: Repetir en 26.3** si la tarea 0 consiguió el jar.
- [ ] **Paso 5: Comprobar la Lib.** Con `javap -v`, cada `Methodref` e `InterfaceMethodref` del jar de Dungeons hacia
  `com/sack/rpgroll/common/` o `com/sack/rpgroll/util/` debe existir en la Lib compilada en `1c5e8d9c`. Mismo método
  que en la 1.1.12.
- [ ] **Paso 6: Apuntar** en `E:\Dev\scratchpad\dungeons-fase2-qa\CONTINUAR.md` el banco, el guion, el resultado
  (N PASS, 0 FAIL) y las trampas nuevas. Sin commit en el repositorio.

### Tarea 13: Documentación de la 1.2.0 (sin publicar)

**Archivos:**
- Modificar: `docs/dungeons/CHANGELOG.md` (sección «## 1.2.0», con la fecha del día).
- Modificar en `E:\Dev\RPGRollDocs` (rama local, sin push): `src/pages/copy/dungeons.ts` y `src/pages/Dungeons.tsx`.
  Sección «Ruinas naturales» en es/en/pt con los campos del YAML, el reinicio, los comandos y la Cripta.
- Preparar sin ejecutar: `E:\Dev\scratchpad\shop-structures\.rel\notas-dungeons120.mjs`, con un párrafo en español que
  acabe en «Necesita RPGRoll-Lib 1.1.14.».
- Modificar: `docs/superpowers/specs/2026-12-03-dungeons-auditoria.md` («Estado»: fase 2 hecha y sin publicar).

El CHANGELOG cuenta, para quien actualiza:
- el reinicio doble;
- cómo quitar la Cripta antes del segundo arranque;
- que las ruinas solo salen en chunks nuevos;
- que borrar la carpeta del datapack deja avisos de «estructura desconocida» en los chunks que ya las tenían.

- [ ] **Paso 1:** escribir los textos.
- [ ] **Paso 2:** en RPGRollDocs, correr las mismas comprobaciones que en la 1.1.12 (tipos y build de Vite).
- [ ] **Paso 3: Commits** `Dungeons 1.2.0: CHANGELOG y estado de la auditoría` en este repositorio y
  `Dungeons: ruinas naturales` en RPGRollDocs.
- [ ] **Paso 4:** avisar a Sack de que está listo para publicar, compilar el jar de venta y desplegar, que se hace
  solo con su sí.
