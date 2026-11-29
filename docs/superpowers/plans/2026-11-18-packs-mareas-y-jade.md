# Packs «Mareas Malditas» y «Dinastía de Jade» + tesoros enterrados — plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Tesoros enterrados en RPGRoll-Crates y dos packs de contenido completos (todos los módulos con sentido, modelos 3D en Java y Bedrock).

**Architecture:** Los tesoros son una carpeta nueva `treasures/` de RPGRoll-Crates: lógica pura (parser, botín, elección de punto, pista) probada con JUnit y una capa Bukkit fina (mapa, escucha, cofre con `ItemDisplay`, comando). Los packs son datos: YAML por módulo en `RPGRoll/packs/<pack>/<Plugin>/...`, y modelos generados por código en `sackito-network/infra/packs/`.

**Tech Stack:** Java 25, Paper 26.1.2, JUnit 5 + Mockito, Gradle; Python 3 para los modelos (objetos/construir.py, criaturas_packs.py).

**Spec:** `docs/superpowers/specs/2026-11-18-packs-mareas-y-jade-design.md`

## Global Constraints

- Ids con prefijo del pack: `mareas_` y `jade_`; namespace de modelos `mareas:` y `jade:`.
- El pack solo lleva carpetas de plugins que conoce el instalador (`packinstaller`), más `LEEME.md`.
- Compilar jars (`gradlew build/shadowJar/release`) solo con permiso de Sack; `gradlew test` sí se puede.
- Nada a producción. No commit ni push sin que Sack lo pida.
- Textos de jugador en es/en/pt_BR en los `lang/` del módulo; contenido de pack en español.
- Comentarios del código y YAML en español, como el resto del repo.
- Nombres propios, sin marcas ni personajes de juegos existentes.

## Review Focus

1. Mapa leído en un mundo sin el bioma pedido: tras N intentos avisa y no se gasta (test en Task 1).
2. Dos jugadores cavan el mismo tesoro / el cofre se abre dos veces: un solo botín (test en Task 2).
3. Reinicio con un cofre sin abrir: el cofre sigue y se abre; sin huérfanos de barrera (Task 2, prueba en juego).
4. Zona protegida: si el jugador no puede romper el bloque, no aparece nada (Task 2: el listener va a `ignoreCancelled = true`, prioridad MONITOR).
5. Ítem de pack inexistente en el botín (Items no instalado o id mal escrito): se avisa en consola y la entrada se salta, el resto sale (test en Task 1).

---

### Task 1: Tesoros — núcleo puro (Crates)

**Files:**
- Create: `crates/src/main/java/com/sack/rpgroll/crates/treasure/{Treasure.java, TreasureParser.java, TreasureLoot.java, TreasureSpot.java, TreasureHint.java}`
- Test: `crates/src/test/java/com/sack/rpgroll/crates/treasure/{TreasureParserTest, TreasureLootTest, TreasureSpotTest, TreasureHintTest}.java`

**Interfaces (Produces):**
- `record Treasure(String id, String displayName, MapItem map, Placement placement, Chest chest, Loot loot, List<LuckyAction> actions) implements RPGContent` con records anidados:
  `MapItem(Material material, String model, String name, List<String> lore)`,
  `Placement(List<String> worlds, Set<String> biomes, int minDistance, int maxDistance, int depth)`,
  `Chest(String model, double scale, int rows, String title, List<LuckyAction> guardians)`,
  `Loot(int minRolls, int maxRolls, List<Entry> entries)`, `Entry(String item, int min, int max, double weight)` (`item`: material vanilla o id de RPGRoll-Items).
- `TreasureParser implements ContentParser<Treasure>`; reutiliza el parseo de acciones de `LuckyParser` (hacer `action(...)` package-visible o extraerlo a un helper estático).
- `TreasureLoot.roll(Loot, RandomGenerator, Function<String, Optional<ItemStack>> resolver, Consumer<String> warn) -> List<ItemStack>`.
- `TreasureSpot.pick(int originX, int originZ, Placement, RandomGenerator, BiPredicate<Integer,Integer> valid, int tries) -> Optional<int[]>` (x, z en el anillo [min,max]).
- `TreasureHint.direction(dx, dz) -> String` (clave de lang: `n, ne, e, se, s, so, o, no`) y `TreasureHint.distance(dx, dz) -> int`.

- [ ] Tests primero: parser con todos los campos y con mínimos (defaults: rows 3, depth 3, min 120, max 500, rolls 3-6), entradas con peso 0 descartadas, id sin entradas → error de carga; `roll` respeta tiradas y pesos (semilla fija), salta y avisa un id desconocido; `pick` cae en el anillo y devuelve vacío si `valid` nunca acepta; `direction` en los 8 sectores (norte = -z).
- [ ] `./gradlew :crates:test --tests "*treasure*"` → FAIL (clases no existen).
- [ ] Implementar. `./gradlew :crates:test` → PASS (suite entera de crates).

### Task 2: Tesoros — runtime Bukkit (Crates)

**Files:**
- Create: `crates/.../treasure/{TreasureManager.java, TreasureMaps.java, TreasureChests.java, TreasureListener.java, TreasureCommand.java, ItemsBridge.java}`
- Modify: `CratesPlugin.java` (alta en enable/reload/disable), `crates/build.gradle.kts` (`compileOnly(project(":items"))`), `plugin.yml` (softdepend `RPGRoll-Items`, `RPGRoll-Mobs`; permisos `rpgrollcrates.treasure.admin` op), `config.yml` (`treasures: {enabled: true, hint-interval-ticks: 20, mark-radius: 6}`), `lang/{es,en,pt_BR}.yml` (`treasure.*`), `resources/treasures/_referencia.yml` (todos los campos, comentado).
- Test: `TreasureChestsTest` (estado de un cofre: abrir una vez, segundo intento rechazado).

**Interfaces:**
- Consumes: Task 1; `LuckyExecutor.placeholders` y su ejecución de acciones (exponer `runActions(Player, Block, List<LuckyAction>)` en `LuckyExecutor`).
- Produces: `TreasureMaps.create(Treasure, int amount) -> ItemStack`; PDC del mapa `treasure_id`, `treasure_target` ("world,x,y,z"). `TreasureChests.spawn(Treasure, Block)`; `ItemDisplay` con PDC `treasure_chest=<id>` y bloque `BARRIER`. Comando `/tesoro` (alias `/treasure`): `give <jugador> <id> [n]`, `list`, `reload`.

- [ ] Test RED → implementación → `./gradlew :crates:test` PASS.
- [ ] Comportamiento: clic derecho con mapa sin destino → `TreasureSpot.pick` con `World#getBiome` en chunks cargados de forma asíncrona (`getChunkAtAsync`); guarda destino; con destino → la pista. Tarea repetida cada `hint-interval-ticks`: barra de acción con distancia y dirección a quien lleva un mapa en la mano; a `mark-radius` o menos, partículas en la superficie. `BlockBreakEvent` (MONITOR, ignoreCancelled) en el bloque destino con el mapa en el inventario → gasta el mapa, `TreasureChests.spawn`, ejecuta `guardians`. Clic derecho en la barrera de un cofre → inventario con `TreasureLoot.roll` (una sola vez); al cerrar, lo que queda cae y se quitan barrera y display; ejecuta `actions`. Al arrancar, los displays con `treasure_chest` en chunks que se cargan siguen funcionando.
- [ ] Ejemplo de prod en `resources/treasures/`: ninguno activo de fábrica salvo `_referencia.yml` (el `_` lo ignora el ContentManager; comprobar).

### Task 3: Modelos «Mareas Malditas» (sackito-network)

**Files:** Create `infra/packs/mareas.py`; Modify `infra/packs/construir_packs.py` (`PACKS` += `mareas`), `infra/packs/criaturas_packs.py` (criaturas de Mareas) si hace falta una forma nueva (pulpo/kraken: tentáculos).

- [ ] Definir `PACK` como en `yermo.py`: armas (pistola de chispa, trabuco, sable, garfio, ancla, tridente), armadura Capitán (casco, peto, grebas, botas + capas puestas), consumibles (ron, galleta, poción de agua salada, kit de reparación), materiales (perla negra, coral maldito, doblón), reliquia (brújula maldita), catalizador (caracola), mapas (2) y cofres de tesoro (Cofre del Capitán, Arcón de Coral), muebles (baúl de barco, barril de ron, timón, ancla de pared, red con flotadores, farol de barco), caña y cebo.
- [ ] Criaturas: tripulante ahogado, cangrejo acorazado, sirena abisal, anguila voltaica, minijefe Capitán Sin Rostro, jefe Kraken Ancestral (tentáculos animados).
- [ ] `PYTHONIOENCODING=utf-8 python construir_packs.py mareas` → exit 0; revisar las hojas en `infra/packs/hojas/` (cada pieza se reconoce; nada vacío).

### Task 4: Contenido «Mareas Malditas» (RPGRoll/packs/mareas-malditas)

Formato de cada módulo: leer su `_reference_full.yml`/`_referencia.yml` en `src/main/resources` y un ejemplo de los packs actuales antes de escribir.

- [ ] `RPGRoll/races/mareas_triton.yml`, `classes/` (bucanero, brujo de las mareas), `traits/` (2), `jobs/mareas_buzo.yml`.
- [ ] `RPGRoll-Items/packs/mareas_malditas/*.yml` (todos con `item-model:` de Task 3; armas de fuego con `SHOOT`).
- [ ] `RPGRoll-Magic/{schools,spells,catalysts}`, `RPGRoll-Enchantments/enchantments/` (3), `RPGRoll-FX/effects/`.
- [ ] `RPGRoll-Mobs/mobs/{normal,bosses}` con modelos FMM, spawn natural en océanos/playas, botín con mapas (COMMAND `tesoro give {player} ...` o el mecanismo que use Mobs para ítems de otros plugins).
- [ ] `RPGRoll-Quests/quests/` (historia de 5 + 3 diarias) y `RPGRoll-NPCs/npcs/` (3 NPCs: capitana del puerto, cartógrafo, tabernero).
- [ ] `RPGRoll-Dungeons/dungeons/mareas_gruta_del_naufragio.yml` y `RPGRoll-Traps/traps/` (2-3 trampas).
- [ ] `RPGRoll-Crafting/stations/mareas_astillero.yml` + `recipes/`; `RPGRoll-Economy/server-shop/mareas.yml`; `RPGRoll-Crates/crates/mareas.yml`; `RPGRoll-Crates/treasures/` (2); `RPGRoll-Furniture/furniture/mareas.yml` (6, dos con `storage`); `RPGRoll-Fishing/{species,baits,rods,treasures}`.
- [ ] `LEEME.md` como el de Yermo (qué incluye, instalación, modelos, cómo encaja, dependencias con versiones mínimas: Crates con tesoros).
- [ ] `PYTHONIOENCODING=utf-8 python construir_packs.py mareas` comprueba los `item-model:` → exit 0.

### Task 5: Modelos y contenido «Dinastía de Jade»

Igual que Tasks 3 y 4 con `jade.py` y `RPGRoll/packs/dinastia-de-jade`:
- Raza Kitsune; clases Monje del Puño de Jade y Espadachín del Loto; trabajo Alquimista de té; escuela Qi; catalizador pergamino.
- Armas: dao, lanza de media luna, abanico de guerra, guantes de jade, arco compuesto, shuriken (SHOOT con proyectil). Armadura Guardián Imperial.
- Criaturas: guerrero de terracota, zorro espectral, grulla de tinta, guardián león de piedra, minijefe General Sin Sombra, jefe Dragón de Jade.
- Mazmorra Templo de los Nueve Sellos; estación Forja de Jade; tesoros Arca Lacada y Relicario del Dragón; muebles (cofre lacado, gabinete de té, linterna de papel, biombo, mesa baja, bonsái); Ranching: una raza (gallina sedosa o carpa koi según lo que admita Ranching).

### Task 6: Validación

- [ ] Extender o añadir pruebas que pasen los parsers reales por las carpetas de los dos packs: Items (ya existe `ContentPacksParseTest`), Crates/treasures (nuevo, en crates), y los demás módulos cuyo parser sea usable en test (`ContentParser` sin servidor). Cada YAML de pack carga sin errores.
- [ ] Comprobador de referencias cruzadas (script en `sackito-network/infra/packs/comprobar_packs.py`, guardado): ids de ítems usados en botín, tienda, recetas, misiones y tesoros existen en el pack o en vanilla; sonidos, partículas y efectos existen; cada `item-model` tiene modelo; cada mob con modelo FMM tiene su `.bbmodel`.
- [ ] `./gradlew test` completo → PASS.
- [ ] Pedir permiso a Sack para compilar Crates (tesoros) y probar en el servidor de capturas con bots: mapa → pista → cavar → cofre → botín; mobs con modelo; una pasada por cada ítem.
