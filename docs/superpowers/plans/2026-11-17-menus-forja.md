# Menús Forja (fase 1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fondos dibujados para menús de cofre y los menús Forja de la Cantera, el Infusor y el Súper encantador.

**Architecture:** El fondo es un glifo de una fuente del paquete de recursos que va delante del título del menú (`MenuBackground` en la Lib). El arte (PNG, fuente e indicadores) lo genera `infra/maquinas/menus.py` en sackito-network y entra por el módulo `sackito-maquinas` de SackResourcePack. Cada menú lee su fondo de la configuración; vacío de fábrica, se ve como hoy.

**Tech Stack:** Java 25 / Paper 26.1.2 (Adventure), JUnit 5, Gradle; Python 3 + Pillow para el arte.

**Spec:** `docs/superpowers/specs/2026-11-17-maquinas-forja-design.md` (fase 1 del «Orden de trabajo»). Las fases 2-4 (base común, Pescadora, Granja, Leñadora) tendrán su propio plan cuando esta esté probada.

## Global Constraints

- **Preguntar a Sack antes de cualquier `gradlew build`/`shadowJar`** (las pruebas `:<módulo>:test` sí se pueden correr) y antes de desplegar; reiniciar producción solo con 0 jugadores y su OK.
- **Sin commits ni push** salvo que Sack los pida: los pasos «Commit» de la plantilla se sustituyen por «dejar sin commit».
- Todo lo que depende del pack va **apagado de fábrica** en los jar (claves vacías); se enciende en `E:\Dev\sackito-network\config\prod\main\...`.
- Sin paquete de recursos o con la clave vacía, cada menú se ve **exactamente como hoy** (título de texto, rellenos de cristal).
- Textos al jugador en es/en/pt_BR; el arte **no lleva palabras** (solo iconos), para que valga en los tres idiomas.
- Estilo A · Forja industrial: chapa de hierro remachada, franja de peligro amarilla/negra arriba, casillas hundidas. Acento por máquina: Cantera `#F2C94C` (amarillo), Infusor `#A066FF` (violeta), Súper encantador `#3FD7E8` (cian).
- Java solo; nada de Bedrock. Pruebas en juego dentro de ±3000 del overworld.

## Review Focus

- **Pack sin cargar todavía (jugador recién entrado) o clave vacía:** el título debe ser el de siempre, sin cuadrados raros. Prueba en Task 1 (`blankBackgroundKeepsTitle`).
- **Menú abierto mientras la cantera avanza:** el indicador de profundidad cambia sin cerrar el menú, y la tarea de refresco se para al cerrarlo (no se queda corriendo). Prueba manual en Task 5; lógica de nivel en Task 3 (`gaugeLevels`).
- **Clave de fuente mal escrita en la config** (`"sackito:Menus/Cantera"`, sin dos puntos): no revienta el menú; se ve el título normal y se avisa una vez en el log. Prueba en Task 1 (`invalidKeyKeepsTitle`).
- **Clic en las casillas vacías del fondo** (antes eran cristales): no hace nada ni deja meter ítems. Ya lo cubre `event.setCancelled(true)` de `QuarryMenu.handleClick`; comprobar en juego en Task 5.
- **Infusor con muchas pociones** (llena 9-35): los ítems tapan el dibujo de esa zona, que debe ser solo casillas hundidas, no decoración. Revisión del arte en Task 2.

---

### Task 1: `MenuBackground` en la Lib

**Files:**
- Create: `common/src/main/java/com/sack/rpgroll/gui/MenuBackground.java`
- Test: `common/src/test/java/com/sack/rpgroll/gui/MenuBackgroundTest.java`

**Interfaces:**
- Produces: `public static Component MenuBackground.title(String fontKey, Component title)` y `public static boolean MenuBackground.active(String fontKey)` (true si la clave es un `Key` válido no vacío). Constantes `SHIFT_LEFT = "\uF801"`, `GLYPH = "\uE000"`, `SHIFT_BACK = "\uF802"`.

- [ ] **Step 1: Write the failing test**

```java
@Test void blankBackgroundKeepsTitle() {
    Component t = Component.text("Cantera");
    assertSame(t, MenuBackground.title("", t));
    assertSame(t, MenuBackground.title(null, t));
    assertFalse(MenuBackground.active(" "));
}
@Test void invalidKeyKeepsTitle() {
    Component t = Component.text("Cantera");
    assertSame(t, MenuBackground.title("sackito:Menus/Cantera", t));   // mayúsculas: Key inválida
    assertFalse(MenuBackground.active("sin dos puntos y espacios"));
}
@Test void glyphGoesBeforeTitleWithItsFont() {
    Component c = MenuBackground.title("sackito:menus/cantera", Component.text("Cantera"));
    assertEquals("\uF801\uE000\uF802Cantera", PlainTextComponentSerializer.plainText().serialize(c));
    Component glyph = c.children().getFirst();
    assertEquals(Key.key("sackito:menus/cantera"), glyph.font());
    assertEquals(NamedTextColor.WHITE, glyph.color());
    assertNull(c.children().get(1).font());   // el título sigue con la fuente normal
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :common:test --offline --tests "*MenuBackgroundTest"`
Expected: FAIL (no compila: `MenuBackground` no existe)

- [ ] **Step 3: Implement `MenuBackground`**

`title`: si `!active(fontKey)` devuelve `title` tal cual; si no, `Component.empty().append(Component.text(SHIFT_LEFT + GLYPH + SHIFT_BACK).font(Key.key(fontKey)).color(NamedTextColor.WHITE)).append(title)`. `active`: no nulo, no en blanco y `Key.parseable(fontKey)`. Un aviso de log por clave inválida (un `Set<String>` estático de claves ya avisadas, `Bukkit.getLogger()` solo si hay servidor: comprobar `Bukkit.getServer() != null`).

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :common:test --offline --tests "*MenuBackgroundTest"`
Expected: PASS (3 tests)

- [ ] **Step 5: Dejar sin commit**

---

### Task 2: Arte Forja (sackito-network)

**Files:**
- Create: `E:\Dev\sackito-network\infra\maquinas\menus.py`
- Modify: `E:\Dev\sackito-network\infra\maquinas\construir.sh` (llamar a `menus.py` después de copiar los modelos, antes de escribir `pack.yml`; actualizar la `description` del `pack.yml` para que mencione los menús)
- Output (generado): `modulo/sackito-maquinas/assets/sackito/{font/menus/*.json, textures/menus/*.png, items/menus/*.json, models/menus/*.json}` y `vistas/menus.png`

**Interfaces:**
- Produces (claves que usan Task 3-5):
  - Fuentes: `sackito:menus/cantera`, `sackito:menus/infusor`, `sackito:menus/super_encantador`.
  - Indicador: modelos de ítem `sackito:menus/cantera_profundidad_0` … `sackito:menus/cantera_profundidad_8`.
  - Interruptor: `sackito:menus/interruptor_on`, `sackito:menus/interruptor_off`.

- [ ] **Step 1: Escribir `menus.py`** (Pillow; se ejecuta con `python -I menus.py modulo/sackito-maquinas`). Pinta cada fondo a 176 px de ancho:

| Menú | Filas | Alto PNG | Casillas hundidas (índice de cofre) | Detalle propio |
|---|---|---|---|---|
| cantera | 4 | 89 | 4, 8, 19-25, 31 | indicador de profundidad alrededor de la casilla 8; tubería que une 19-25 |
| infusor | 5 | 107 | 4, 9-35, 40 | crisol con burbujas detrás de la casilla 4 |
| super_encantador | 4 | 89 | 4, 9-26, 31 | yunque con chispas detrás de la casilla 4 |

  - Casilla `i`: columna `i % 9`, fila `i / 9`; marco 18×18 en `x = 7 + col*18`, `y = 17 + fila*18`.
  - Fuera de las casillas: chapa, remaches en las cuatro esquinas, franja de peligro de 6 px arriba, placa del título (x 4-120, y 3-14) con el color de acento.
  - Fuente de cada menú (`font/menus/<id>.json`): proveedor `bitmap` `sackito:menus/<id>.png`, `chars ["\uE000"]`, `height` = alto del PNG, `ascent: 13`; proveedor `space` con `"\uF801": -8` y `"\uF802": -169`.
  - Indicador: 9 texturas 16×16 `cantera_profundidad_0..8` (barra vertical que se llena de abajo arriba en amarillo de acento) con su `items/menus/<id>.json` (`minecraft:model`) y `models/menus/<id>.json` (`item/generated`). Igual para `interruptor_on` (palanca abajo, luz verde) e `interruptor_off` (palanca arriba, luz roja).
  - `vistas/menus.png`: los tres fondos a ×3 con casillas numeradas, para aprobarlos.
  - Botones dibujados: solo el interruptor. Los botones de mejora siguen mostrando su material
    (azúcar, bloque de hierro, lapislázuli…), que ya dice qué mejoran; lo marco a Sack como decisión mía.

- [ ] **Step 2: Generar y mirar la vista previa**

Run: `bash infra/maquinas/construir.sh` (desde `E:\Dev\sackito-network`)
Expected: «listo: modulo/sackito-maquinas»; existen los 3 `font/menus/*.json`, los 3 PNG de fondo de 176×89/107, 11 modelos de ítem; abrir `infra/maquinas/vistas/menus.png` y comprobar que cada casilla de la tabla cae en su marco hundido.

- [ ] **Step 3: Enseñar `vistas/menus.png` a Sack** (SendUserFile) y ajustar hasta que lo apruebe. No seguir con Task 5 sin su OK al arte.

- [ ] **Step 4: Dejar sin commit**

---

### Task 3: Menú de la Cantera con fondo e indicador

**Files:**
- Modify: `machines/src/main/java/com/sack/rpgroll/machines/quarry/QuarrySettings.java` (nuevo componente final `Menu menu` en el record y en `from(...)` línea ~152)
- Modify: `machines/src/main/java/com/sack/rpgroll/machines/quarry/QuarryMenu.java`
- Modify: `machines/src/main/resources/quarries.yml` (sección `menu`, comentada, vacía)
- Test: `machines/src/test/java/com/sack/rpgroll/machines/MachinesMathTest.java`

**Interfaces:**
- Consumes: `MenuBackground.title(String, Component)`, `MenuBackground.active(String)` (Task 1); claves de Task 2.
- Produces: `record QuarrySettings.Menu(String background, String gauge, String toggleOn, String toggleOff)` con `static Menu from(ConfigurationSection section)` (sección nula → todo `""`) y `NamespacedKey gaugeModel(int level)` (reemplaza `{level}` en `gauge`; `null` si `gauge` está vacío). `static int Quarry.gaugeLevel(double progress)` = `floor(progress*8)` limitado a 0..8.

- [ ] **Step 1: Write the failing tests** (en `MachinesMathTest`)

```java
@Test void gaugeLevels() {
    assertEquals(0, Quarry.gaugeLevel(0.0));
    assertEquals(0, Quarry.gaugeLevel(0.12));
    assertEquals(4, Quarry.gaugeLevel(0.5));
    assertEquals(8, Quarry.gaugeLevel(1.0));
    assertEquals(8, Quarry.gaugeLevel(1.7));
    assertEquals(0, Quarry.gaugeLevel(-0.2));
}
@Test void quarryMenuSettings() {
    YamlConfiguration yaml = new YamlConfiguration();
    yaml.set("menu.background", "sackito:menus/cantera");
    yaml.set("menu.gauge", "sackito:menus/cantera_profundidad_{level}");
    QuarrySettings.Menu menu = QuarrySettings.Menu.from(yaml.getConfigurationSection("menu"));
    assertEquals("sackito:menus/cantera", menu.background());
    assertEquals("sackito:menus/cantera_profundidad_3", menu.gaugeModel(3).toString());
    QuarrySettings.Menu none = QuarrySettings.Menu.from(null);
    assertEquals("", none.background());
    assertNull(none.gaugeModel(3));
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :machines:test --offline`
Expected: FAIL (no compila: `gaugeLevel`, `Menu` no existen)

- [ ] **Step 3: Implement**
  - `QuarrySettings.Menu` y su lectura desde la sección `menu` de `quarries.yml`.
  - `QuarryMenu`: título `super(player, MenuBackground.title(service.settings().menu().background(), lang.component("quarry.menu_title")), 36)`. Con fondo activo: **no** poner `Ui.filler()` en las casillas libres; poner el indicador en la casilla `GAUGE = 8` (`Ui.button(Material.PAPER, menu.gaugeModel(Quarry.gaugeLevel(progress)), <nombre "quarry.status_progress">, <lore = líneas de estado>)`); el interruptor usa `Ui.model(menu.toggleOn()/toggleOff())` con el tinte de hoy como material de respaldo. Sin fondo: todo como hoy (sin casilla 8).
  - Refresco: al abrir, `runTaskTimer` cada 20 ticks que llama a `build()` mientras `player.getOpenInventory().getTopInventory() == inventory`; si no, se cancela.
  - `quarries.yml`: sección comentada `menu: {background: "", gauge: "", toggle-on: "", toggle-off: ""}` explicando que son claves del paquete de recursos y que vacías dejan el menú de siempre.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :machines:test --offline`
Expected: PASS (los 6 de antes + 2 nuevos)

- [ ] **Step 5: Dejar sin commit**

---

### Task 4: Infusor y Súper encantador con fondo

**Files:**
- Modify: `enchantments/src/main/java/com/sack/rpgroll/enchantments/station/Infuser.java`, `InfuserGUI.java:35`
- Modify: `enchantments/src/main/java/com/sack/rpgroll/enchantments/station/SuperEnchanter.java`, `SuperEnchanterGUI.java:36`
- Modify: `enchantments/src/main/resources/config.yml` (`infuser.menu-background: ""`, `super-enchanter.menu-background: ""`, con comentario)

**Interfaces:**
- Consumes: `MenuBackground.title(String, Component)` (Task 1).
- Produces: `String Infuser.menuBackground()` y `String SuperEnchanter.menuBackground()`, leídos donde hoy se lee `model` (`s.getString("menu-background", "")`).

- [ ] **Step 1: Implementar** — los dos `super(player, ...)` pasan a `super(player, MenuBackground.title(infuser.menuBackground(), lang.component("station.infuser.title")), 45)` y el equivalente con `"station.super.title"`, 36. Ninguno usa rellenos, así que no cambia nada más.

- [ ] **Step 2: Correr las pruebas del módulo**

Run: `./gradlew :enchantments:test --offline`
Expected: PASS (las que hay hoy; no se añaden: el cableado es una línea por menú y `MenuBackground` ya está probado en Task 1)

- [ ] **Step 3: Dejar sin commit**

---

### Task 5: Configuración de Sackito, despliegue y prueba en el cliente

**Files:**
- Modify: `E:\Dev\sackito-network\config\prod\main\rpgroll\RPGRoll-Machines\quarries.yml` (`menu.background: "sackito:menus/cantera"`, `menu.gauge: "sackito:menus/cantera_profundidad_{level}"`, `menu.toggle-on: "sackito:menus/interruptor_on"`, `menu.toggle-off: "sackito:menus/interruptor_off"`)
- Modify: la copia de producción del `config.yml` de RPGRoll-Enchantments (`menu-background: "sackito:menus/infusor"` y `"sackito:menus/super_encantador"`); si no hay copia local, bajarla del servidor primero.

- [ ] **Step 1: Preguntar a Sack si compilar** Lib, Machines y Enchantments. Con su sí: `./gradlew :common:build :machines:build :enchantments:build --offline` y comprobar que pasan todas las pruebas.
- [ ] **Step 2: Preguntar a Sack si desplegar.** Con su sí y 0 jugadores: copia de los jar y configs actuales en `/srv/sackito/backups/antes-menus-forja-<fecha>`, subir `modulo/sackito-maquinas` a `plugins/SackResourcePack/content/`, los tres jar y las dos configs; reiniciar main con el patrón de `/root/desplegar-recetario.sh`; `srp rebuild` si el script no lo hace.
- [ ] **Step 3: Probar en el cliente de Sack** (computer-use, `Javaw`): abrir cada menú (`/machines give DarkSack quarry`, poner en un claim dentro de ±3000; Infusor y Súper encantador en el lobby o donde estén). Comprobar: fondo alineado con las casillas (si no, ajustar `ascent` y los espacios en `menus.py` y repetir Task 2 Step 2 + `srp rebuild`), el indicador sube mientras la cantera pica con el menú abierto, el interruptor cambia de dibujo, las casillas vacías no aceptan ítems, el Infusor lleno de pociones se lee bien.
- [ ] **Step 4: Capturas a Sack** (SendUserFile) y anotar en `E:\Dev\_diagnosticos\minecraft-2026-11-15\CODEX-ESTADO.md`. Dejar sin commit.
