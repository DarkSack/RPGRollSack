# Fondos dibujados para los menús de jugador (tanda 1)

Fecha: 2026-11-18 · Pide: Sack · Módulos: la Lib (common), RPGRoll (core), RPGRoll-Economy,
RPGRoll-Pass, RPGRoll-Recipes y el paquete de recursos de Sackito (`infra/maquinas` en sackito-network)

## Para qué

Los menús de la Cantera, el Infusor y el Súper encantador ya tienen fondos dibujados. Los demás menús
que usa un jugador (la tienda, la selección de raza/clase/trabajo, el pase, el recetario, la brújula)
siguen siendo cofres con cristales grises. Sack quiere que **todas las interfaces** tengan su fondo
dibujado, para que el servidor se vea propio y uniforme.

Éxito: un jugador con el paquete de recursos abre `/tienda`, elige raza al entrar, mira el pase o el
recetario y ve un menú dibujado con el material de su familia (madera de mercado, pergamino real,
oro del pase, cuero de libro, mapa). Los botones siguen en el mismo sitio de siempre, y el menú sigue
funcionando igual que hoy.

## Decisiones de Sack (2026-11-18)

- **Alcance:** «realmente todas las interfaces que existan», más el recetario, la brújula y el pase.
  Son unas 60 pantallas de jugador. Se hacen **por tandas**, con el visto bueno de Sack al cerrar
  cada tanda:
  - **Tanda 1 (este documento):** tienda del servidor, tiendas de jugadores, raza, clase, trabajos,
    abandonar trabajo, confirmar, pase, misiones del pase, recompensa diaria, recetario y brújula.
  - Tanda 2: lo demás que está en producción (subastas, banco, empresas, rancho, bestiario, cofres de
    premio, muebles, horno, generador de mobs, pesca, accesorios...).
  - Tanda 3: lo que no está en producción (gremios, magia, trabajadores, mazmorras, trampas...).
- **Misiones:** «las dos». Las del pase entran en la tanda 1. Las de historia (`/quest`, módulo
  quests) hoy van por chat y no tienen menú de jugador: hace falta un **diario de misiones** nuevo,
  que se propone como tarea aparte. Su fondo se dibuja cuando exista el menú.
- **Estilo: uno por familia** (bocetos en la carpeta de notas, `muestras_estilo.png`):
  - Mercado de **madera** con toldo a rayas: tienda del servidor y tiendas de jugadores.
  - **Pergamino real** con estandarte granate y oro: raza, clase, trabajos, abandonar, confirmar.
  - **Oro del pase** («pase royale»): pase, misiones, diaria.
  - **Libro** de cuero con páginas: recetario.
  - **Mapa** con rosa de los vientos, en rojo Nether como su título: brújula.
  - Lo demás de las tandas 2 y 3 en **Forja**, como las máquinas, salvo que una familia nueva lo pida.
- **Botones:** Sack lo dejó a mi criterio. Mi decisión: **cada botón se queda en la casilla que usa
  hoy** y se dibuja ahí. Así nada cambia de sitio, con o sin paquete.
- Solo Java.

## Objetivos

1. Un ayudante común en la Lib para que cualquier menú use un fondo con una sola clave de config.
2. Los menús YAML (`MenuGUI`, el de la brújula) aceptan `background:` y `model:` por ítem.
3. 19 fondos nuevos en `menus.py`, regenerados en el módulo `sackito-maquinas`.
4. Los 17 menús Java de la tanda 1 conectados, con su fondo y sus botones dibujados.

## No objetivos

- Cambiar lo que hace un menú, sus casillas o sus textos.
- El diario de `/quest` (tarea aparte).
- Menús de admin (editores y navegadores con el botón «nuevo»).
- Tocar el módulo `extras`: otra sesión lo está editando. La brújula se conecta sin tocar su código
  (ver «Brújula»). Solo falta poner la clave en su YAML cuando `extras` quede libre.
- Rehacer el `Menu` de Machines sobre el ayudante nuevo (funciona; se deja).
- Bedrock.

## Lo que lo haría un fracaso aunque funcione

- Que un botón dibujado aparezca cuando ese botón no está (por ejemplo «cancelar» en la creación de
  personaje obligatoria).
- Que **sin el paquete de recursos** un menú quede ilegible o vacío. En Sackito el pack es
  obligatorio (`required: true`), pero los módulos se venden y otros servidores no lo tienen. Sin clave, cada menú se ve
  exactamente como hoy: mismo título, mismos cristales y mismos ítems.
- Que un botón dibujado no coincida con su casilla, o que una casilla de contenido quede tapada.
- Que el relleno invisible deje meter o sacar ítems, o enseñe un recuadro de nombre vacío al pasar
  el ratón.
- Que se rompa la creación de personaje obligatoria (raza y clase al entrar).

## Restricciones

- Preguntar a Sack antes de compilar jars. Desplegar solo con su OK y con 0 jugadores. Tras tocar el
  pack en producción, `srp publish`, no `srp rebuild`. Sin commits ni push salvo que Sack los pida.
- Economy, Recipes, Pass y core **se venden**: la clave viene vacía de fábrica en el jar y se
  enciende en la config de producción de Sackito (`sackito:menus`).
- Hay cambios sin commitear en core (`RaceSelectionGUI`, `ClassSelectionGUI`, `JobsGUI`,
  `JobAbandonGUI`) y en economy: se edita encima, sin pisarlos.
- Fondos: PNG de 176 × (114 + filas·18), ascent 13, glifo `` y espacios ``/``.
  Casillas en x = 7 + col·18, y = 17 + fila·18 (lo que ya documenta `menus.py`).

## Enfoques considerados

- *Elegido (mi decisión, Sack dejó el cómo):* **`menus.pack` por módulo + `MenuSkin` en la Lib.**
  Cada módulo lee `menus.pack` de su config (como `menu.pack` en Machines). La Lib da un `MenuSkin`
  que arma la clave del fondo (`pack/<id>`), el modelo de un botón (`pack/invisible`) y el relleno.
  Ventajas: sigue el patrón que ya funciona, se enciende módulo a módulo (encaja con las tandas) y
  los módulos que se venden siguen apagados de fábrica.
- *Descartado:* una clave global en la Lib. La Lib no tiene config hoy, y no deja encender por tandas.
- *Descartado:* fondo siempre activo. El servidor no sabe si el cliente tiene el paquete.

## Diseño

### Lib (common)

`com.sack.rpgroll.gui.MenuSkin`, un record con el prefijo del pack (por ejemplo `sackito:menus`):

- `MenuSkin.from(ConfigurationSection)` lee `pack` (`""` si no hay); `MenuSkin.OFF` es el vacío.
- `drawn()`: el prefijo es una clave válida.
- `background(id)`: `pack + "/" + id`, o `""` sin fondo (eso hace que `MenuBackground.title` devuelva
  el título tal cual).
- `title(id, Component)`: atajo de `MenuBackground.title(background(id), title)`.
- `button(ItemStack)`: con fondo, el mismo ítem con `item_model = pack/invisible`, conservando nombre y
  lore. Sin fondo, el ítem sin cambios.
- `filler(ItemStack plain)`: con fondo, un ítem `invisible` con el tooltip oculto. Sin fondo, `plain`
  (cada módulo sigue pasando su cristal de hoy).

La parte que no toca Bukkit (validar el prefijo y armar claves) queda en métodos estáticos puros para
probarla sin servidor.

**Menús YAML:** `MenuParser` lee `background:` (una clave de fuente, opcional) y, en cada ítem,
`model:` (opcional). `MenuDefinition` y `MenuItem` llevan esos campos y `MenuGUI` los aplica: título
con `MenuBackground.title`; ítem con `item_model` si tiene `model:`. Si `filler` no viene y
`background` sí, el relleno es invisible. Sin esas claves, todo queda como hoy.

### Config de cada módulo

```yaml
# Menús dibujados del paquete de recursos (vacío = menús de cofre normales).
menus:
  pack: ""
```

En core (`config/config.yml`), economy, pass y recipes. En producción de Sackito: `sackito:menus`.

### Fondos (ids en `menus.py`)

| id | menú | filas | botones dibujados (casilla) |
|---|---|---|---|
| `tienda` | `ServerShopGUI` | 6 | saldo 49, cerrar 53 |
| `tienda_categoria` | `ServerShopCategoryGUI` | 6 | volver 45, ◀ 48, saldo 49, ▶ 50, cerrar 53 |
| `tiendas_lista` | `ShopListGUI` | 5 | mi tienda 40, cerrar 44 |
| `tienda_jugador` | `ShopViewGUI` | 5 | volver 44 |
| `tienda_gestion` | `ShopManageGUI` | 5 | añadir 39, renombrar 40, abrir/cerrar 41, volver 44 |
| `raza` | `RaceSelectionGUI` | 4 | info 4, cancelar 31 |
| `clase` | `ClassSelectionGUI` | 4 | info 4, cancelar/volver 31 |
| `trabajos` | `JobsGUI` | 5 | info 4 |
| `trabajo_abandonar` | `JobAbandonGUI` | 3 | info 4, cancelar 22 |
| `confirmar` | `ConfirmGUI` (core) | 3 | sí 11, objeto 13, volver 15 |
| `confirmar_peligro` | `ConfirmGUI` con `destructive` | 3 | solo huecos en 11, 13 y 15: los botones invierten el color (rojo = perder) y se quedan visibles |
| `pase` | `PassGUI` | 6 | cabecera 4, filas 9/18/27, ◀ 45, misiones 47, reclamar 49, diaria 51, ▶ 53 |
| `pase_misiones` | `MissionsGUI` | 6 | etiquetas 9/18/27, volver 49 |
| `pase_diaria` | `DailyGUI` | 4 | racha 4, días 10-16, bonus 22, volver 31 |
| `recetario_categorias` | `CategoriesGUI` | 4 | plugins 23, buscar 31, cerrar 35 |
| `recetario_plugins` | `PluginsGUI` | 4 | volver 27, cerrar 35 |
| `recetario_catalogo` | `CatalogGUI` | 6 | 45-53 (◀, estación, origen, buscar, info, mano, tipos, cerrar, ▶) |
| `recetario_receta` | `RecipeGUI` | 6 | rejilla 3×3, salidas, flecha, 45/47/48/49/50/53 |
| `brujula` | menú YAML `servidor` | 5 | según `servidor.yml` |

Las casillas de contenido (artículos, razas, misiones, recetas) se dibujan como huecos del material
de la familia; su ítem real va encima, como hoy. Los botones fijos se dibujan como placas con su icono,
y su ítem pasa a `invisible` (nombre y lore se conservan, así el tooltip sigue). Los botones cuyo
ítem cambia según el estado (saldo, abrir/cerrar tienda, días de la diaria, filas del pase) llevan
el marco dibujado, pero conservan su ítem visible.

**Botones que no siempre salen** (mi decisión): un solo fondo por menú. Solo se dibuja el icono de
los botones que salen siempre (cerrar, volver, saldo, buscar...). En los botones que dependen del caso
se dibuja un hueco con marco, sin icono, y su ítem se queda visible. Son estos:
- La casilla 31 de raza y clase: sin botón en la creación obligatoria; en clase puede ser cancelar o
  volver.
- La hoja de información en la 4.
- Las flechas ◀/▶, que solo salen si hay otra página.

Así, cuando el botón no está, el jugador ve un hueco vacío y nunca un botón dibujado que no hace nada.

**Casillas que reparte la config** (mi decisión):
- La portada de `/tienda` (cada sección en la casilla que dice su archivo de `server-shop/`, como
  `muebles.yml` en la 35) lleva una **rejilla de huecos en las 45 casillas de contenido**. Así aguanta
  secciones nuevas sin regenerar el pack.
- La brújula manda el archivo de **producción**
  (`sackito-network/config/prod/main/rpgroll/RPGRoll-Extras/menus/servidor.yml`). Se dibujan huecos
  en las casillas que usa hoy, y todos sus ítems siguen visibles: ninguno pasa a `invisible`. Así un
  cambio en el YAML nunca deja un botón sin icono. Lo peor que puede pasar es un ítem fuera de su hueco.

Cada familia tiñe también el inventario del jugador, como en las máquinas, con su placa clara donde
el juego escribe «Inventario».

### Brújula

`servidor.yml` vive en `extras`. El soporte de `background:`/`model:` va en la Lib (`MenuParser`), así
que no hay que tocar el código de `extras`. Se dibuja ya el fondo `brujula`. Lo único pendiente es
añadir `background: sackito:menus/brujula` (y `model: invisible` donde toque) al YAML de producción
cuando la otra sesión termine con `extras`.

## Pruebas (primero)

- `MenuSkinTest` (common): prefijo vacío/inválido = apagado; `background(id)` y la clave del modelo con
  el prefijo bueno; mayúsculas o espacios se normalizan como en Machines.
- `MenuParserTest` (common): `background:` y `model:` se leen; sin ellas, `null`/vacío.
- Por módulo, una prueba pequeña de que cada menú pide el id que tiene en la tabla (constante pública
  `BACKGROUND`), para que el id de Java y el de `menus.py` no se separen.
- `menus.py`: al generar, comprueba que el alto de cada PNG es `114 + filas·18`.
- `./gradlew :common:test :core:test :economy:test :pass:test :recipes:test`.

## Queda al criterio de quien lo construya

- El dibujo exacto de cada fondo, dentro del estilo de su familia y de los bocetos.
- El color de acento de cada menú dentro de su familia.
- Cómo se ve cada icono de botón (siguiendo los de `menus.py`: flechas, cerrar, check...).

## Después de esta tanda

- Sack revisa la hoja de contacto `vistas/menus.png` y aprueba antes de compilar.
- Compilar (con su OK), probar en un servidor local con el pack y desplegar con 0 jugadores.
- Proponer: tanda 2, tanda 3 y el diario de misiones de `/quest`.
