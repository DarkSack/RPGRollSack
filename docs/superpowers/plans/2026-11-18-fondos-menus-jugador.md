# Fondos de menús de jugador (tanda 1): plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Que la tienda, la selección de raza/clase/trabajo, el confirmar, el pase, el recetario y la
brújula tengan fondo dibujado cuando el módulo tiene `menus.pack`, y se vean como hoy cuando no lo tiene.

**Architecture:** La Lib (common) gana `MenuSkin`: un prefijo de pack por módulo, guardado en un
registro estático que cada plugin rellena al arrancar y al recargar. Las GUIs piden su skin al
registro y lo usan para el título, los botones invisibles y el relleno. Los menús YAML aceptan
`background:` y `model:`. Los fondos los dibuja un archivo nuevo, `menus_jugador.py`, junto a
`menus.py`.

**Tech Stack:** Java (la versión del proyecto) / Paper 26.1.2 (Adventure), JUnit 5, Gradle; Python 3 + Pillow.

**Spec:** `docs/superpowers/specs/2026-11-18-fondos-menus-jugador-design.md`

## Global Constraints

- **Sin commits ni push** (regla de Sack): donde una tarea diría «commit», no se commitea.
- **No compilar jars** (`gradlew jar/shadowJar/build`) sin preguntar a Sack. Los tests sí:
  `./gradlew :<mod>:test`.
- **No tocar ni compilar `extras`**: otra sesión lo está editando.
- Hay cambios sin commitear en core y economy (incluidos `RaceSelectionGUI`, `ClassSelectionGUI`,
  `JobsGUI`, `JobAbandonGUI`, `EconomyPlugin`): se edita encima, nunca `git checkout`/`stash`/`reset`.
- Clave de config en cada módulo: `menus.pack`, vacía de fábrica (`""`). En producción, `sackito:menus`.
- Fondos: PNG 176 × (114 + filas·18), ascent 13, glifo `\uE000`, espacios `\uF801` = −8 y
  `\uF802` = −169. Casilla `i`: x = 7 + (i % 9)·18, y = 17 + (i / 9)·18.
- Ítem de botón invisible: modelo `<pack>/invisible`, que ya existe en el módulo `sackito-maquinas`.
- Textos y comentarios en español. Solo Java (nada de Bedrock).

## Review Focus

1. **Creación obligatoria de personaje** (`mandatory = true`): en la casilla 31 no hay botón. El
   fondo solo pone un hueco ahí, y el ítem, si existe, sigue visible. Lo prueba
   `RaceSelectionGUITest.slot31IsNeverInvisible` (tarea 4).
2. **Relleno invisible:** no deja meter ni sacar ítems, y su tooltip va oculto. Los clics ya los
   cancela cada GUI, como hoy. La regla del modelo la prueba `MenuSkinTest.drawnPackBuildsKeys`
   (`fillerModel`). El tooltip oculto se comprueba en el servidor de prueba, porque `ItemStack`
   necesita un servidor.
3. **Pack mal escrito** (`Sackito:Menus`, espacios, `sackito`): se normaliza o se apaga, nunca deja
   el título roto. Lo prueba `MenuSkinTest.invalidPackIsOff` (tarea 1).
4. **`/rpgroll reload` y los reload de cada módulo:** cambiar `menus.pack` y recargar se ve en el
   siguiente menú que se abra. Cada tarea de módulo carga el skin en arranque **y** en recarga.
5. **Menú YAML sin claves nuevas** (las NPC de producción y el `servidor.yml` de hoy): se lee y se
   pinta exactamente igual. Lo prueba `MenuParserTest.menuWithoutBackgroundStaysPlain` (tarea 2).

---

### Task 1: `MenuSkin` en la Lib

**Files:**
- Create: `common/src/main/java/com/sack/rpgroll/gui/MenuSkin.java`
- Test: `common/src/test/java/com/sack/rpgroll/gui/MenuSkinTest.java`

**Interfaces:**
- Produces:
  - `public record MenuSkin(String pack)`; constante `MenuSkin.OFF` (pack `""`).
  - `static MenuSkin from(ConfigurationSection menus)`: lee `pack`, con trim y minúsculas (Locale.ROOT).
  - `static MenuSkin of(String pack)`: igual que `from`, pero desde un texto.
  - `boolean drawn()`: pack no vacío y `Key.parseable(pack)`.
  - `String background(String id)`: `pack + "/" + id`, o `""` si no está dibujado.
  - `String fillerModel()`: `pack + "/invisible"`, o `null` si no está dibujado.
  - `Component title(String id, Component title)`: llama a `MenuBackground.title(background(id), title)`.
  - `ItemStack button(ItemStack item)`: con fondo, una copia con `itemModel = pack/invisible`, mismo
    nombre y lore; sin fondo, el mismo `item`.
  - `ItemStack filler(ItemStack plain)`: con fondo, PAPER con `itemModel = pack/invisible` y
    `setHideTooltip(true)`; sin fondo, `plain`.
  - Registro: `static void register(String module, MenuSkin skin)` y `static MenuSkin get(String module)`.
    Es un `ConcurrentHashMap`; `get` devuelve `OFF` si el módulo no está registrado. Ids de módulo:
    `"core"`, `"economy"`, `"pass"`, `"recipes"`.

- [ ] **Step 1: Write the failing tests** (en `MenuSkinTest`)
  - `offByDefault`: `MenuSkin.get("nadie")` es `OFF`; `OFF.drawn()` es false; `OFF.background("tienda")` es `""`; `OFF.fillerModel()` es null.
  - `drawnPackBuildsKeys`: `MenuSkin.of("sackito:menus").background("tienda")` es `"sackito:menus/tienda"`; `fillerModel()` es `"sackito:menus/invisible"`.
  - `invalidPackIsOff`: `of(" Sackito:Menus ").background("x")` es `"sackito:menus/x"`; `of("con espacio:x y").drawn()` y `of("").drawn()` son false.
  - `titleWithoutPackIsSameComponent`: `assertSame(t, MenuSkin.OFF.title("tienda", t))`.
  - `registerReplacesAndGets`: después de `register("economy", of("sackito:menus"))`, `get("economy").drawn()` es true; después de `register("economy", OFF)`, `get("economy")` es `OFF`.
- [ ] **Step 2:** `./gradlew :common:test --tests '*MenuSkinTest*'` → FAIL (no compila: falta `MenuSkin`).
- [ ] **Step 3:** Implementa `MenuSkin` con la interfaz de arriba. `button` y `filler` usan `ItemMeta.setItemModel(NamespacedKey.fromString(...))`, como `SuperEnchanterGUI.named`.
- [ ] **Step 4:** `./gradlew :common:test` → PASS (incluidas `MenuBackgroundTest` y `MenuParserTest`).
- [ ] **Step 5:** Sin commit.

### Task 2: menús YAML con `background:` y `model:`

**Files:**
- Modify: `common/src/main/java/com/sack/rpgroll/common/menu/MenuDefinition.java`, `MenuItem.java`, `MenuParser.java`, `MenuGUI.java`
- Test: `common/src/test/java/com/sack/rpgroll/common/menu/MenuParserTest.java`

**Interfaces:**
- Produces:
  - `MenuDefinition(String id, String title, int rows, List<MenuItem> items, String filler, String background)`.
    `background` vacío o en blanco se guarda como `null`. Se conservan los constructores de 4 y 5
    argumentos (los usa `npcs`), con `background = null`.
  - `MenuItem(..., String permission, String model)`: `model` vacío pasa a `null`. Se conservan los
    constructores de 5 y 6 argumentos.
  - `MenuGUI`:
    - título: `MenuBackground.title(menu.background(), parse(menu.title()))`.
    - ítem con `model`:
      - si `background` es válido, `itemModel = <prefijo de background hasta la última '/'>/<model>`;
      - si no, sin cambio.
    - sin `filler` y con `background` válido, el relleno es el de `MenuSkin.of(prefijo).filler(...)`.

- [ ] **Step 1: Write the failing tests**
  - `readsBackgroundAndModel`: un YAML con `background: sackito:menus/brujula` y un ítem con `model: invisible` da `menu.background() == "sackito:menus/brujula"` y `item.model() == "invisible"`.
  - `menuWithoutBackgroundStaysPlain`: el YAML de hoy, sin esas claves, da `background() == null`, `model() == null`, y el mismo `filler`.
  - `prefixOfBackground`: `MenuGUI.modelKey("sackito:menus/brujula", "invisible")` (estático, puro) da `"sackito:menus/invisible"`; con background `null` da `null`.
- [ ] **Step 2:** `./gradlew :common:test --tests '*MenuParserTest*'` → FAIL.
- [ ] **Step 3:** Añade los campos a los records, el parseo en `MenuParser.parse` y `parseItems`, y `static String modelKey(String background, String model)` en `MenuGUI`, más su uso en el título y los ítems.
- [ ] **Step 4:** `./gradlew :common:test :npcs:test` → PASS (`npcs` usa los constructores viejos).
- [ ] **Step 5:** Sin commit.

### Task 3: fondos de la tanda 1 en el paquete

**Files:**
- Create: `E:\Dev\sackito-network\infra\maquinas\menus_jugador.py`
- Modify: `E:\Dev\sackito-network\infra\maquinas\menus.py` (`main` también recorre los de `menus_jugador`; descripción del pack en `construir.sh`)
- Output: `modulo/sackito-maquinas/assets/sackito/{textures/menus,font/menus}/<id>.*`, `vistas/menus_jugador.png`

**Interfaces:**
- Consumes: de `menus.py`, las piezas (`slot_xy`, `center`, `icon_back`, `icon_next`, `icon_close`,
  `icon_check`, `pill`, `W`, `ASCENT`, `SHIFT_*`, `write_json`, `contact_sheet`).
- Produces: `MENUS_JUGADOR: dict[str, (familia, filas, contenido, iconos, huecos)]` y
  `build_jugador(id) -> Image`. `menus.main` escribe la fuente y la textura de cada id igual que hoy, y
  falla con `AssertionError` si `im.height != 114 + filas*18`.

Familias (el boceto es `muestras_estilo.png` en la carpeta de notas; el detalle queda a tu criterio):
- `mercado`: madera de tablones con toldo rojo y blanco.
- `real`: pergamino con estandarte granate y filo dorado.
- `pase`: oro y púrpura «royale».
- `libro`: cuero marrón con páginas crema.
- `mapa`: pergamino de mapa con rosa de los vientos y acento rojo Nether.

Cada familia también tiñe el inventario del jugador y lleva la placa clara del título y la de «Inventario».

Datos por menú. «Contenido» son huecos de ese material. «Icono» es una placa con su dibujo, y en
Java ese ítem pasa a `invisible`. «Hueco» es una placa con marco y sin icono, y en Java el ítem se
queda visible.

| id | fam. | filas | contenido | icono | hueco |
|---|---|---|---|---|---|
| `tienda` | mercado | 6 | 0-44 | 53 cerrar | 49 |
| `tienda_categoria` | mercado | 6 | 0-44 | 45 volver, 53 cerrar | 48, 49, 50 |
| `tiendas_lista` | mercado | 5 | 0-35 | 44 cerrar | 40 |
| `tienda_jugador` | mercado | 5 | 0-35 | 44 volver | — |
| `tienda_gestion` | mercado | 5 | 0-35 | 44 volver | 39, 40, 41 |
| `raza` | real | 4 | 10-16, 19-25 | — | 4, 31 |
| `clase` | real | 4 | 10-16, 19-25 | — | 4, 31 |
| `trabajos` | real | 5 | 10-16, 19-25 | — | 4 |
| `trabajo_abandonar` | real | 3 | 9-17 | 22 cerrar | 4 |
| `confirmar` | real | 3 | — | 11 check, 15 cerrar | 13 |
| `pase` | pase | 6 | 10-16, 19-25, 28-34 | — | 4, 9, 18, 27, 45, 47, 49, 51, 53 |
| `pase_misiones` | pase | 6 | 10-16, 19-25, 28-34, 37-43, 46, 47 | 49 volver | 9, 18, 27 |
| `pase_diaria` | pase | 4 | 10-16 | 31 volver | 4, 22 |
| `recetario_categorias` | libro | 4 | 10-16, 20, 21, 22, 24 | 31 buscar (lupa), 35 cerrar | 23 |
| `recetario_plugins` | libro | 4 | 10-16, 19-25 | 27 volver, 35 cerrar | — |
| `recetario_catalogo` | libro | 6 | 0-44 | 52 cerrar | 45, 46, 47, 48, 49, 50, 51, 53 |
| `recetario_receta` | libro | 6 | 10-12, 19-21, 28-30 (rejilla), 16, 25, 34 (salidas) | 45 volver, 53 cerrar | 4, 14, 23, 47, 48, 49, 50 |
| `brujula` | mapa | 5 | — | — | 4, 10-16, 19-25, 28-34, 38, 40 |

- [ ] **Step 1:** Escribe `menus_jugador.py` con `MENUS_JUGADOR` (la tabla) y `build_jugador`, más la comprobación de alto en `menus.main`. Añade el icono `lupa` si hace falta.
- [ ] **Step 2:** `cd E:\Dev\sackito-network\infra\maquinas && python -I menus.py modulo/sackito-maquinas` → imprime `menus: 23 fondos, ...` sin `AssertionError`.
- [ ] **Step 3:** Abre `vistas/menus_jugador.png`. Comprueba que cada icono y cada hueco cae sobre su casilla y que ningún hueco de contenido queda tapado.
- [ ] **Step 4:** Sin commit. No se toca producción.

### Task 4: core (raza, clase, trabajos, abandonar, confirmar)

**Files:**
- Modify: `core/src/main/resources/config/config.yml` (bloque `menus: pack: ""` con el comentario del diseño)
- Modify: `core/src/main/java/com/sack/rpgroll/core/Bootstrap.java:184` y `command/commands/ReloadCommand.java:38`: `MenuSkin.register("core", MenuSkin.from(mainConfig.getConfigurationSection("menus")))`
- Modify: `gui/character/RaceSelectionGUI.java`, `ClassSelectionGUI.java`, `gui/job/JobsGUI.java`, `JobAbandonGUI.java`, `gui/confirm/ConfirmGUI.java`
- Test: `core/src/test/java/com/sack/rpgroll/gui/MenuBackgroundIdsTest.java`, `core/src/test/java/com/sack/rpgroll/gui/character/RaceSelectionGUITest.java`

**Interfaces:**
- Consumes: `MenuSkin.get("core")`, `title`, `button`, `filler` (tarea 1).
- Produces: en cada GUI, `public static final String BACKGROUND`, con valor `"raza"`, `"clase"`,
  `"trabajos"`, `"trabajo_abandonar"` y `"confirmar"`.
  `RaceSelectionGUI`/`ClassSelectionGUI` ganan `static boolean drawsIcon(int slot)` (puro), que
  devuelve false para 31 y 4.

- [ ] **Step 1: Write the failing tests**
  - `MenuBackgroundIdsTest.idsMatchPack`: las cinco constantes valen exactamente los ids de la tabla de la tarea 3.
  - `RaceSelectionGUITest.slot31IsNeverInvisible`: `assertFalse(RaceSelectionGUI.drawsIcon(31))`, `assertFalse(RaceSelectionGUI.drawsIcon(4))`, y lo mismo para `ClassSelectionGUI`.
- [ ] **Step 2:** `./gradlew :core:test --tests '*MenuBackgroundIdsTest*' --tests '*RaceSelectionGUITest*'` → FAIL.
- [ ] **Step 3:** Conecta cada GUI:
  - título: `skin.title(BACKGROUND, <título de hoy>)`;
  - relleno: `skin.filler(ItemBuilder.createFiller())`;
  - columna «icono» de la tabla: `skin.button(...)`;
  - columna «hueco»: el ítem de siempre.
  
  `ConfirmGUI` recibe un título de quien lo llama: se envuelve dentro del constructor.
- [ ] **Step 4:** `./gradlew :core:test` → PASS.
- [ ] **Step 5:** Sin commit.

### Task 5: economy (tienda del servidor y tiendas de jugadores)

**Files:**
- Modify: `economy/src/main/resources/config.yml` (`menus: pack: ""`); `EconomyPlugin.java`: registra `"economy"` en `onEnable` (tras `saveDefaultConfig`) y en `reloadContent` (tras `reloadConfig`)
- Modify: `economy/gui/ServerShopGUI.java`, `ServerShopCategoryGUI.java`, `ShopListGUI.java`, `ShopViewGUI.java`, `ShopManageGUI.java`
- Test: `economy/src/test/java/com/sack/rpgroll/economy/gui/MenuBackgroundIdsTest.java`

**Interfaces:**
- Consumes: `MenuSkin.get("economy")`.
- Produces: `BACKGROUND` = `"tienda"`, `"tienda_categoria"`, `"tiendas_lista"`, `"tienda_jugador"`, `"tienda_gestion"`.

- [ ] **Step 1:** Test `idsMatchPack` con las cinco constantes.
- [ ] **Step 2:** `./gradlew :economy:test --tests '*MenuBackgroundIdsTest*'` → FAIL.
- [ ] **Step 3:** Conecta igual que en la tarea 4, siguiendo la tabla. Las flechas 48/50 y el saldo 49 se quedan visibles.
- [ ] **Step 4:** `./gradlew :economy:test` → PASS.
- [ ] **Step 5:** Sin commit.

### Task 6: pass (pase, misiones, diaria)

**Files:**
- Modify: `pass/src/main/resources/config.yml` (`menus: pack: ""`); `PassPlugin.java`: registra `"pass"` en `onEnable` (tras `saveDefaultConfig`) y en `reload()` (tras `reloadConfig`)
- Modify: `pass/gui/PassGUI.java`, `MissionsGUI.java`, `DailyGUI.java`
- Test: `pass/src/test/java/com/sack/rpgroll/pass/gui/MenuBackgroundIdsTest.java`

**Interfaces:**
- Consumes: `MenuSkin.get("pass")`.
- Produces: `BACKGROUND` = `"pase"`, `"pase_misiones"`, `"pase_diaria"`.

- [ ] **Step 1:** Test `idsMatchPack`.
- [ ] **Step 2:** `./gradlew :pass:test --tests '*MenuBackgroundIdsTest*'` → FAIL.
- [ ] **Step 3:** Conecta según la tabla. Solo pasan a `invisible` el volver de misiones (49) y el de la diaria (31).
- [ ] **Step 4:** `./gradlew :pass:test` → PASS.
- [ ] **Step 5:** Sin commit.

### Task 7: recipes (recetario)

**Files:**
- Modify: `recipes/src/main/resources/config.yml` (`menus: pack: ""`); `RecipesPlugin.java`: registra `"recipes"` en `onEnable:47` y en la recarga `:79`
- Modify: `recipes/gui/CategoriesGUI.java`, `PluginsGUI.java`, `CatalogGUI.java`, `RecipeGUI.java` (el relleno sale de `Buttons.filler()`)
- Test: `recipes/src/test/java/com/sack/rpgroll/recipes/gui/MenuBackgroundIdsTest.java`

**Interfaces:**
- Consumes: `MenuSkin.get("recipes")`.
- Produces: `BACKGROUND` = `"recetario_categorias"`, `"recetario_plugins"`, `"recetario_catalogo"`, `"recetario_receta"`.

- [ ] **Step 1:** Test `idsMatchPack`.
- [ ] **Step 2:** `./gradlew :recipes:test --tests '*MenuBackgroundIdsTest*'` → FAIL.
- [ ] **Step 3:** Conecta según la tabla. En `RecipeGUI` hoy se ponen a `null` las casillas de la rejilla y de las salidas: se quedan así, porque el hueco dibujado se ve debajo. El título de `RecipeGUI` sale de `title(...)`: se envuelve con `skin.title`.
- [ ] **Step 4:** `./gradlew :recipes:test` → PASS.
- [ ] **Step 5:** Sin commit.

### Task 8: verificación y entrega a Sack

- [ ] **Step 1:** `./gradlew :common:test :npcs:test :core:test :economy:test :pass:test :recipes:test` → BUILD SUCCESSFUL. Pega el resumen.
- [ ] **Step 2:** Manda a Sack `vistas/menus_jugador.png`.
- [ ] **Step 3:** Deja una nota en la carpeta de notas con lo pendiente para producción. Nada de esto se hace sin el OK de Sack:
  - `menus.pack: sackito:menus` en las configs de core, economy, pass y recipes;
  - copiar el módulo `sackito-maquinas` y luego `srp publish`;
  - cuando `extras` quede libre, `background: sackito:menus/brujula` en `servidor.yml`;
  - compilar los jars de common, core, economy, pass y recipes.
- [ ] **Step 4:** Pregunta a Sack antes de compilar.
