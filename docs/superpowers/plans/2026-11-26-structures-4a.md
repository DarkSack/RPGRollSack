# RPGRoll-Structures 4a (contenido de fábrica) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Structures 1.2.0 trae cinco estructuras que se construyen de verdad, los 12 menús con fondo dibujado en las tres familias e iconos propios de categoría y de estructura.

**Architecture:** Todo el arte y los esquemáticos salen de generadores en Python y se guardan como recursos (pack de Sackito en `sackito-network`, pack embebido y `fabrica/` en el jar de Structures). En Java solo cambian tres cosas pequeñas: la tabla de menús deja de tener excepciones, los iconos aceptan un modelo y el primer arranque copia la carpeta `fabrica/` sin pisar nada.

**Tech Stack:** Java 25, Paper API 26.1.2, JUnit 5, Gradle `--offline`; Python 3 con Pillow (ya lo usa `menus_jugador.py`).

**Spec:** `docs/superpowers/specs/2026-11-26-structures-4a-design.md` (delta de `docs/superpowers/specs/2026-11-23-sackstructures-design.md`, secciones 7, 8, 16 y 18).

## Global Constraints

- Módulo `E:\Dev\RPGRoll\structures`, paquete `com.sack.rpgroll.structures`. Versión nueva: **1.2.0** (`structures/build.gradle.kts`, línea `version = "1.1.0"`). La Lib no cambia (sigue 1.1.14).
- Pruebas: `./gradlew --offline :structures:test` desde `E:\Dev\RPGRoll`. Compilar jars (`shadowJar`, `build` con jar): **preguntar antes a Sack**.
- No tocar los cambios sin commit de otra sesión en `common/`: `Protection.java`, `ProtectionProviders.java`, `BlockPermissionEvent.java`, `VaultEconomy.java`, `PendingRewardMoney.java`, `ProtectionTest`. Hacer `git add` solo de rutas concretas.
- Commit y push: los commits del plan se hacen; el push, la tienda, el precio, quitar «acceso anticipado» y el despliegue en main los decide Sack.
- Ids de las cinco estructuras: `casa_madera`, `granja_cultivos`, `parcela`, `granja_zombis`, `torre_piedra`. Categorías: `casas`, `granjas_auto`, `parcelas`, `granjas_mobs`, `decoracion`.
- Tamaños máximos (`workbench.yml`): nivel 1 = 16×16×16, nivel 2 = 32×32×32.
- Namespace del pack embebido: `rpgroll_structures`. Familias de fondo: `taller` (Constructor), `ingenio` (Ingeniero), `arcano` (Arquitecto); id de fondo `<menu>_<familia>` (`StructuresMenus.background(menu, tier)`).
- Textos y comentarios en español; YAML con `name: {es, en, pt}`.

## Review Focus

1. Servidor que viene de 1.1.0 (ya tiene `structures/`, sin marca): recibe las cinco una vez y nunca pisa un `casa_madera.yml` que el admin ya tuviera. → Task 4, `installsOnUpgradeWithoutOverwriting`.
2. Admin que borra una estructura de fábrica: no vuelve tras reiniciar. → Task 4, `deletedDefaultStaysDeleted`.
3. `categories.yml` viejo sin `icon-model`: las 8 categorías de fábrica siguen saliendo con su icono; una categoría propia sin la clave sale con su material (nunca con el cubo morado de modelo inexistente). → Task 3, `knownCategoriesGetTheirModelEvenWithoutKey`.
4. Servidor sin SackResourcePack: con `menus.pack: auto` los menús salen como cofres normales (sin «▯» ni botones invisibles). → Task 2, `autoWithoutEmbeddedPackIsOff`.
5. Parcela en un servidor sin GriefPrevention, o con un jugador con menos de 256 bloques de terreno: el aviso sale antes de cobrar (`parcel.inactive` / `parcel.not-enough-blocks`). Lo cubre el precheck existente del plan 3; en el banco se prueba (Task 5).

---

### Task 1: Fondos de los 7 menús que faltan (Sackito) y fin de `WITH_ART`

**Files:**
- Modify: `E:\Dev\sackito-network\infra\maquinas\menus_jugador.py` (tabla de Structures ~líneas 116-127, `ICON_COLORS` e `ICONS` ~730-785)
- Modify: `structures/src/main/java/com/sack/rpgroll/structures/gui/StructuresMenus.java:48-70`
- Test: `structures/src/test/java/com/sack/rpgroll/structures/gui/MenuLayoutTableTest.java` (`onlyMenusWithArtUseTheSkin`)

**Interfaces:**
- Produces: los 36 fondos `font/menus/<menu>_<familia>.json` en `modulo/sackito-maquinas`; `Layout.skin()` = `StructuresMenus.skin()` para los 12 menús.

- [ ] **Step 1: Cambiar la prueba** `onlyMenusWithArtUseTheSkin` → `everyMenuUsesTheSkin`: con `MenuSkin.of("sackito:menus")` registrado, `StructuresMenus.LAYOUTS.stream().allMatch(l -> l.skin().drawn())` y `assertSame(StructuresMenus.skin(), StructuresMenus.VISTA.skin())`; con el skin a `null`, `StructuresMenus.CONSTRUCCIONES.skin()` no está dibujado.
- [ ] **Step 2:** `./gradlew --offline :structures:test --tests '*MenuLayoutTableTest*'` → FAIL en `everyMenuUsesTheSkin` (VISTA da `MenuSkin.OFF`).
- [ ] **Step 3: Borrar `WITH_ART` y `Layout.drawn()`**; `Layout.skin()` devuelve `StructuresMenus.skin()`; `fill` usa siempre `filler()`. Quitar el comentario `shortcut:` que pedía hacerlo.
- [ ] **Step 4:** misma orden → PASS; luego `:structures:test` completo en verde.
- [ ] **Step 5: Añadir los 7 menús a la tabla de `menus_jugador.py`**, copiados de `StructuresMenus` (pintados → `icons`, huecos sueltos → `sockets`, rejillas y listas → `content`):

| menú | filas | content | icons | sockets |
|---|---|---|---|---|
| categorias | 6 | grid(1,3) | — | [49] |
| lista | 6 | grid(1,4) | {49: volver} | [4, 45, 53] |
| ficha | 6 | grid(2,2) | {49: volver} | [4, 47, 51] |
| materiales | 6 | grid(1,4) | {45: depositar, 47: recuperar, 49: volver} | [4, 51, 53] |
| vista | 3 | — | {10: x_menos, 11: x_mas, 12: y_menos, 13: y_mas, 14: z_menos, 15: z_mas, 16: girar, 18: cerrar, 26: si} | [4, 22] |
| obra | 4 | — | {22: materiales, 24: cerrar, 31: volver} | [4, 13, 20] |
| construcciones | 6 | rng(0, 44) | — | [45, 49, 53] |

  `grid(f, n)` = columnas 1-7 de `n` filas desde la fila `f` (como `StructuresMenus.grid`). Iconos nuevos en `ICONS` (dibujo libre dentro de la casilla de 16 px): `depositar` (flecha hacia abajo a un cofre), `recuperar` (flecha hacia arriba), `materiales` (cofre), `girar` (flecha circular), `x_menos`…`z_mas` (flecha con la letra del eje; menos = izquierda/abajo/atrás). `cerrar`, `si` y `volver` ya existen.
- [ ] **Step 6:** `bash construir.sh` en `infra/maquinas` → imprime `menus: N fondos` con 21 más que antes; abrir `vistas/menus_jugador.png` y comprobar a ojo que los 21 nuevos cuadran con sus casillas y que los iconos se leen.
- [ ] **Step 7: Commit** en `sackito-network` (`infra/maquinas/menus_jugador.py`, `modulo/` si está versionado, `vistas/`) y en RPGRoll (`StructuresMenus.java`, `MenuLayoutTableTest.java`): «Structures: fondos de los 12 menús».

> Ojo al desplegar: la 1.2.0 en main sin estos fondos en `sackito-maquinas` sacaría «▯». Se despliegan juntos.

### Task 2: Fondos dentro del pack del jar (para compradores) — PENDIENTE DEL SÍ DE SACK

Hoy los fondos solo existen en el pack de Sackito y `menus.pack` viene vacío: el comprador nunca los ve, aunque la ficha de la tienda dice «menús con fondo dibujado». Si Sack lo aprueba, los 36 fondos van también en el pack embebido; si no, se salta esta tarea.

**Files:**
- Modify: `E:\Dev\sackito-network\infra\maquinas\menus.py` (`main`, `flat_item`: namespace como parámetro)
- Create: `structures/models/fondos.sh`
- Modify: `structures/src/main/resources/config.yml:11-14`, `structures/src/main/java/com/sack/rpgroll/structures/config/StructuresSettings.java:16`, `structures/src/main/java/com/sack/rpgroll/structures/StructuresPlugin.java:159`
- Test: `structures/src/test/java/com/sack/rpgroll/structures/config/StructuresSettingsTest.java`, `BundledModelsTest.java`

**Interfaces:**
- Consumes: la tabla de Task 1.
- Produces: `static String menusPack(String configured, boolean embeddedPackRegistered)` en `StructuresSettings`; recursos `resourcepack/assets/rpgroll_structures/{font/menus,textures/menus}/<menu>_<familia>.*` e `items/menus/invisible.json`.

- [ ] **Step 1: Pruebas** en `StructuresSettingsTest`:
  ```java
  @Test void autoWithEmbeddedPackUsesTheJarPack() { assertEquals("rpgroll_structures:menus", StructuresSettings.menusPack("auto", true)); }
  @Test void autoWithoutEmbeddedPackIsOff() { assertEquals("", StructuresSettings.menusPack("auto", false)); }
  @Test void explicitPackWins() { assertEquals("sackito:menus", StructuresSettings.menusPack("sackito:menus", false)); }
  ```
  y en `BundledModelsTest`: para cada `Layout` de `StructuresMenus.LAYOUTS` y cada familia, existe `resourcepack/assets/rpgroll_structures/font/menus/<background(id, tier)>.json`, y existe `items/menus/invisible.json`.
- [ ] **Step 2:** `--tests '*StructuresSettingsTest*' --tests '*BundledModelsTest*'` → FAIL (no existe `menusPack`, faltan recursos).
- [ ] **Step 3:** `menus.py`: `main(module_dir, namespace='sackito', only=None)`; `only` filtra los ids de menú (prefijos de Structures) y se salta los ítems de otras máquinas salvo `invisible`. `fondos.sh` llama a `menus.py` con `namespace=rpgroll_structures`, solo los menús de Structures, y escribe en `structures/src/main/resources/resourcepack/assets/rpgroll_structures`.
- [ ] **Step 4:** `menusPack` en `StructuresSettings`; `config.yml` pasa a `pack: auto` con el comentario «auto = el pack del jar si SackResourcePack está; vacío = cofres normales; en Sackito: "sackito:menus"». `StructuresPlugin` registra el pack embebido antes de leer `menus.pack` y le pasa el resultado.
- [ ] **Step 5:** las mismas pruebas → PASS; `:structures:test` en verde.
- [ ] **Step 6: Commit**: «Structures: fondos de los menús en el pack del jar».

### Task 3: Iconos propios de categoría y de estructura

**Files:**
- Modify: `structures/src/main/java/com/sack/rpgroll/structures/config/CategorySettings.java`, `structures/src/main/resources/categories.yml`
- Modify: `structures/src/main/java/com/sack/rpgroll/structures/catalog/StructureDefinition.java`, `StructureLoader.java:237`
- Modify: `structures/src/main/java/com/sack/rpgroll/structures/gui/StructuresMenus.java:259` y sus llamadas en `CategoriesMenu`, `ListMenu`, `DetailMenu`
- Create: `structures/models/iconos.py` (8 de categoría + 5 de estructura)
- Test: `CategorySettingsTest.java`, `StructureLoaderTest.java`, `BundledModelsTest.java`

**Interfaces:**
- Produces: `record Category(String id, String icon, int order, String model)`; nuevo componente `String iconModel` al final de `StructureDefinition` (con un constructor más que encadena con `null`, como los que ya hay); `StructuresMenus.icon(StructuresPlugin, String id, String model, Component name, List<Component> lore)` (el de 4 argumentos llama a este con `null`). Modelos `rpgroll_structures:category/<id>` y `rpgroll_structures:structure/<id>`.

- [ ] **Step 1: Pruebas**
  - `CategorySettingsTest.knownCategoriesGetTheirModelEvenWithoutKey`: YAML con `casas: {icon: minecraft:oak_door}` y `mias: {icon: minecraft:stone}` → `byId("casas").model()` = `"rpgroll_structures:category/casas"`, `byId("mias").model()` = `""`; `casas: {icon-model: ""}` → `""`; `casas: {icon-model: "otro:x"}` → `"otro:x"`. Los `DEFAULTS` también llevan su modelo.
  - `StructureLoaderTest.iconModelIsRead`: `BASE + "icon-model: rpgroll_structures:structure/x\n"` → `iconModel()` = ese valor; sin la clave → `""`.
  - `BundledModelsTest.everyDefaultIconShipsInTheEmbeddedPack`: cada `model()` de `CategorySettings.from(categories.yml)` y cada `icon-model` de `fabrica/structures/*.yml` (Task 4; si la carpeta aún no existe, solo las categorías) tiene `resourcepack/assets/<ns>/items/<path>.json`.
- [ ] **Step 2:** `--tests '*CategorySettingsTest*' --tests '*StructureLoaderTest*' --tests '*BundledModelsTest*'` → FAIL de compilación (no existen `model()` ni `iconModel()`).
- [ ] **Step 3:** `icon-model` se lee en las dos partes; ausente → el modelo de fábrica solo para los 8 ids de `DEFAULTS`, si no `""`. `icon(...)` hace `meta.setItemModel(NamespacedKey.fromString(model))` cuando `model` no está vacío y es válido (igual que `WorkbenchItems`), y sobre el `PAPER` de respaldo también. `categories.yml` documenta `icon-model` en su cabecera.
- [ ] **Step 4:** `iconos.py` (Pillow, 16×16, estilo plano con borde oscuro como `menus.py`) escribe `textures/item/{category,structure}/<id>.png`, `models/{category,structure}/<id>.json` (`parent: minecraft:item/generated`) e `items/{category,structure}/<id>.json` en el pack embebido, y una hoja de contacto en `structures/models/vistas/iconos.png`. Un `assert` comprueba que salen 13.
- [ ] **Step 5:** las pruebas del paso 2 → PASS; `:structures:test` en verde.
- [ ] **Step 6: Commit**: «Structures: iconos de categoría y de estructura».

### Task 4: Las cinco estructuras de fábrica y su copia al primer arranque

**Files:**
- Create: `structures/models/estructuras.py` (reutiliza el escritor NBT de `E:\Dev\scratchpad\structures-20261123\hacer_nbt.py`, copiado dentro)
- Create: `structures/src/main/resources/fabrica/structures/<id>.yml` y `fabrica/schematics/<id>.nbt` (los cinco, generados)
- Create: `structures/src/main/java/com/sack/rpgroll/structures/catalog/DefaultContent.java`
- Modify: `structures/src/main/java/com/sack/rpgroll/structures/StructuresPlugin.java:274-288` (`saveDefaults`)
- Test: `structures/src/test/java/com/sack/rpgroll/structures/catalog/DefaultContentTest.java`, `BundledStructuresTest.java`

**Interfaces:**
- Consumes: `icon-model` (Task 3).
- Produces: `public static List<String> DefaultContent.install(File dataFolder, List<String> ids, Function<String, InputStream> resource)` → ids copiados ahora. Marca: `structures/.fabrica.txt`, un id por línea (los ya ofrecidos). `DefaultContent.IDS` = los cinco.

**Las estructuras** (diseño libre dentro de esto; todas con `name` es/en/pt, `icon` vanilla de respaldo e `icon-model: rpgroll_structures:structure/<id>`):

| id | nivel | categoría | tamaño (x×y×z) | contenido obligatorio | módulo |
|---|---|---|---|---|---|
| casa_madera | 1 | casas | ≤ 9×7×9 | suelo, paredes de roble, tejado, puerta, ventanas, cama, cofre, mesa de crafteo | — |
| granja_cultivos | 1 | granjas_auto | 11×1×11 | marco de troncos, 9×9 interior de `farmland` con 1 bloque de agua en el centro (lo hidrata todo) | `{type: farm}` |
| parcela | 1 | parcelas | 16×2×16 | anillo de valla con una puerta de valla; farol encima de las 4 esquinas | `{type: parcel, claim: griefprevention}` con comentario «cambia a worldguard o none» |
| granja_zombis | 2 | granjas_mobs | ≤ 13×28×13 | sala oscura cerrada (sin luz dentro) con el spawner en el centro; canales de agua que llevan a los mobs a un pozo de 1×1; caída de 21-22 bloques; cámara de muerte con hueco para pegar desde fuera; tolvas → cofre | `{type: mob_farm, spawner: [x,y,z], mob: zombie, max-entities: 12}` |
| torre_piedra | 2 | decoracion | ≤ 7×16×7 | ladrillo de piedra, escalera de mano dentro, ventanas, almenas | — |

**Materiales** (los calcula `estructuras.py`, no a mano): un ítem por bloque (`farmland` → `dirt`; agua → `water_bucket` por fuente; puertas y camas cuentan una vez; el `spawner` no se cobra como bloque). `granja_zombis` suma `{item: diamond, amount: 8}` y `{item: rotten_flesh, amount: 64}` como precio del spawner. `build: {mode: progressive, order: bottom_up}` salvo la torre (`order: layers`).

- [ ] **Step 1: Pruebas de `DefaultContent`** (`@TempDir`, recurso falso que devuelve bytes `"x"` para cada `fabrica/...`):
  - `freshInstallCopiesAllAndWritesMarker`: carpeta vacía → devuelve los 5, existen `structures/<id>.yml` y `schematics/<id>.nbt`, `.fabrica.txt` tiene los 5.
  - `installsOnUpgradeWithoutOverwriting`: `structures/` con `casa_madera.yml` = `"mio"` y sin marca → `casa_madera.yml` sigue siendo `"mio"`, los otros 4 se copian, la marca lista los 5.
  - `deletedDefaultStaysDeleted`: tras instalar, borrar `torre_piedra.yml`, volver a llamar → devuelve `[]` y no existe `torre_piedra.yml`.
  - `newIdInALaterVersionIsOffered`: marca con 4 ids → se copia solo el quinto.
- [ ] **Step 2:** `--tests '*DefaultContentTest*'` → FAIL de compilación.
- [ ] **Step 3: `DefaultContent.install`**: por cada id no listado en la marca, copia `fabrica/structures/<id>.yml` y `fabrica/schematics/<id>.nbt` solo si el destino no existe; luego añade el id a la marca. Un recurso que falta → `IllegalStateException` (es un fallo del jar). `saveDefaults()` lo llama con `getResource`.
- [ ] **Step 4:** `--tests '*DefaultContentTest*'` → PASS.
- [ ] **Step 5: `estructuras.py`** escribe los 5 `.nbt` (DataVersion 4790 como `hacer_nbt.py`; el spawner con block entity `minecraft:mob_spawner`) y los 5 YAML en `fabrica/`. Self-checks con `assert`: cada tamaño cabe en su nivel; `spawner:` apunta a la casilla donde está el bloque `minecraft:spawner`; en `granja_cultivos` toda `farmland` está a ≤ 4 bloques del agua; la sala del spawner no tiene fuentes de luz. Ejecutar: `python -I structures/models/estructuras.py` → imprime los 5 ids con su tamaño y su lista de materiales.
- [ ] **Step 6: Prueba `BundledStructuresTest.defaultsLoadCleanly`**: copia `fabrica/` a un `@TempDir`, carga con `StructureLoader.load(structures, schematics, CategorySettings.from(categories.yml), tamaños de workbench.yml, id -> Material.matchMaterial(id) != null, f -> caja del nivel máximo, módulos reales farm/parcel/mob_farm)` → `problems()` vacío y 5 válidas con las categorías y niveles de la tabla. (El `.nbt` real solo se lee en servidor: el tamaño lo garantiza el `assert` del paso 5 y el banco.)
- [ ] **Step 7:** `:structures:test` completo en verde.
- [ ] **Step 8: Commit**: «Structures: cinco estructuras de fábrica».

### Task 5: Versión 1.2.0, jars de desarrollo y banco

**Files:**
- Modify: `structures/build.gradle.kts:6` (`1.2.0`), `structures/QA-fase1-2.md` (sección nueva «Plan 4a»)
- Modify: `E:\Dev\scratchpad\structures-20261123\qa6.js` (paso `fabrica`)

- [ ] **Step 1:** versión `1.2.0`; `:structures:test` en verde; commit «Structures 1.2.0».
- [ ] **Step 2: Preguntar a Sack** antes de compilar los jars de desarrollo (`-Prpgroll.dev=true`). Con su sí: instalar en `structures-qa` (`docker restart -t 60`) y, si hizo falta Task 1 en el pack del banco, regenerar `server/plugins/banco-pack` con solo el namespace `sackito`.
- [ ] **Step 3: Arranque**: el log dice «Catálogo: 7 estructura(s)» (5 de fábrica + caseta y caseta2 de pruebas), sin problemas nuevos, y existe `structures/.fabrica.txt`.
- [ ] **Step 4: Bots** — `qa6.js fabrica` construye cada una con su mesa (Ingeniero para las de nivel 2), deposita los materiales que dice la ficha y espera `COMPLETED`. Comprobar: `granja_zombis` tiene el spawner de zombi y llegan zombis al cofre en 5 minutos de `time set night`; `parcela` crea el terreno de GP (QaDueno sin op y con `adjustbonusclaimblocks QaDueno 1000`); `granja_cultivos` con semillas plantadas crece (`randomTickSpeed 300`).
- [ ] **Step 5: Cliente real de Sack**: los 12 menús en las tres familias (una mesa de cada nivel) sin «▯» y con botones donde toca; los 13 iconos. Capturas a `capturas/4a/`.
- [ ] **Step 6:** resultados en `QA-fase1-2.md`; commit.

> Después, con el permiso de Sack: jars de tienda en el worktree limpio, ficha (quitar «acceso anticipado», precio), docs con las cinco estructuras, `sackito-maquinas` + 1.2.0 en main juntos y `srp publish`.
