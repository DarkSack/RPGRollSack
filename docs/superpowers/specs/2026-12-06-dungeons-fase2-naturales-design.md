# RPGRoll-Dungeons — fase 2: ruinas naturales (diseño)

Fecha: 2026-12-06. Parte de la expansión de Dungeons (prompt maestro del 2026-12-03). La auditoría está en
`2026-12-03-dungeons-auditoria.md`; la 1.1.12 (arreglos) ya está publicada y desplegada.

## 1. Qué y por qué

El prompt pide mazmorras que aparezcan solas en el mundo al generarse terreno nuevo, repartidas por bioma y dimensión,
con rareza, distancia mínima, terreno válido y semilla reproducible, por generación nativa cuando se pueda y sin tocar
chunks que ya existen. Hoy Dungeons no tiene nada de eso: cada mazmorra es un sitio fijo con coordenadas absolutas.

Sack delegó la decisión de qué vive el jugador. Decisión (de Claude):

**Una ruina natural es un sitio para explorar, no una corrida.** El jugador la encuentra explorando. Al entrar despiertan
sus guardianes; mientras vivan, los cofres de la ruina no se abren. Al matarlos la ruina queda despejada y los cofres
dan su botín. Cualquiera puede entrar, solo o acompañado, sin cola ni grupo.

Por qué no una corrida con salas, oleadas y jefe: el motor de corridas ata cada mazmorra a coordenadas absolutas y
admite una sola partida por mazmorra a la vez (`activeSessions` por id, con cola). Que cada ruina del mundo pudiera
alojar una corrida exige plantillas relativas e instancias, que es justo la fase 3. Esta fase deja guardado cada sitio
(mundo, caja, estado) para que la fase 3 pueda ponerle una entrada a una corrida.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**

- Ruinas naturales configurables en `plugins/RPGRoll-Dungeons/naturals/<id>.yml`: estructura, biomas (y con ellos la
  dimensión), rareza, distancia mínima, forma de asentarse en el terreno, guardianes y tabla de botín.
- Generación nativa por datapack: la pone Minecraft al crear chunks nuevos, con su semilla, y `/locate` la encuentra.
- Guardianes que despiertan al entrar, cofres cerrados hasta despejar, estado guardado entre reinicios.
- Una ruina real lista de fábrica: la **Cripta olvidada**.
- `/dungeonadmin validate` revisa también las naturales; `/dungeonadmin natural list|locate`.
- Lo de hoy sigue igual: las mazmorras de sitio fijo, sus YAML y sus comandos no cambian.

**No objetivos (van en otras fases)**

- Corridas dentro de una ruina, instancias y reconexión: fase 3.
- Pegar por tandas (D16): pasa a la fase 3, donde pegar estructuras es lo central (ver §6).
- Estructuras de varias piezas (castillos por jigsaw): más adelante, con el catálogo (fase 8).
- Ruinas desde `.schem`: no en esta fase (ver §5.1).
- Botín con objetos de RPGRoll-Items, jefes, oleadas en la ruina: fases 6 y 7.
- Editor de naturales en menús: fase 8.

**Antiobjetivos (fallaría aunque funcione)**

- Que se modifique un chunk que ya existía.
- Que haga falta Structures, WorldForge o una Lib más nueva: Dungeons 1.2.0 debe funcionar con RPGRoll-Lib 1.1.14,
  la que se vende. Se comprueba como en la 1.1.12 (llamadas del jar frente a la Lib de la tienda, con `javap`).
- Picos de lag al revisar si alguien entró en una ruina.
- Que desactivar o borrar una natural deje errores en chunks ya generados.

## 3. Condiciones

- **Main ya está generado.** El overworld de main tiene borde de 6000 y está pregenerado entero: ahí no saldrá ninguna
  ruina salvo que se amplíe el borde. Sí saldrán en `recursos` (10 de unas 64 regiones generadas), en el Nether y en el
  End, que no tienen borde. Para el producto da igual: un servidor nuevo las tiene por todo el mapa.
- **Los datapacks son por servidor** (carpeta del mundo principal) y la generación se lee al arrancar: cambiar una
  natural exige reiniciar.
- **Versiones.** RPGRoll compila contra Paper 26.1.1; main corre 26.1.2; el prompt pide 26.3. WorldForge escribe hoy su
  datapack con `"min_format":[101,0],"max_format":[101,1]`.
- **Competencia por espacio.** Main tiene 38 datapacks, entre ellos Dungeons and Taverns, Towns & Towers y
  battle-towers. Las ruinas comparten el mapa con ellos.
- **RPGRoll-Mobs de fábrica** solo trae `forest_goblin` y `ash_colossus`. La Cripta usa criaturas vanilla.

## 4. Enfoques

| Enfoque | Gana | Cuesta |
|---|---|---|
| **A. Datapack nativo (elegido)** | Bioma, dimensión, rareza, distancia mínima, semilla, ajuste al terreno y `/locate` los pone Minecraft. Nunca toca chunks viejos. Sin límite práctico de tamaño para una pieza. | Reiniciar tras cambiar una natural. El formato del datapack puede cambiar entre versiones. |
| B. Colocar al generar el chunk (como `TemplatePopulator` de WorldForge) | Sin datapack ni reinicio. | `LimitedRegion` solo deja escribir el chunk y un margen: piezas de unas decenas de bloques. Rareza, distancia y terreno, a mano. |
| C. Pegar en chunks recién generados | Cualquier tamaño, sin reinicio. | La ruina puede caer sobre chunks vecinos ya visitados (el antiobjetivo). Sin `/locate`; terreno y lag a nuestra cuenta. |

Se eligió A, como proponía la auditoría. Sack delegó la elección. Antes de construir nada se hace una prueba
desechable del datapack en 26.1.2 y en 26.3 (§7, paso 1); si falla en alguna, se para y se vuelve a Sack.

Descartado también: convertir Dungeons en plugin de Paper (`paper-plugin.yml`) para registrar el datapack desde el
jar con `DatapackRegistrar`. Evitaría el primer reinicio, pero cambia cómo se cargan las clases de la Lib y del resto
de módulos. No compensa.

## 5. Diseño

### 5.1 Estructuras que puede usar una natural

La biblioteca de estructuras (`structures/*.yml`) no cambia de formato. Una natural apunta a una entrada de ella:

- **NATIVE (`.nbt`)**: se copia tal cual al datapack. Es el formato de Minecraft; conserva aire, entidades y bloques
  con datos (cofres, letreros).
- **CUSTOM (paleta y capas)**: se convierte a `.nbt` al escribir el datapack, con un escritor NBT propio de Dungeons
  (no de la Lib, para no exigir otra versión). Dos mejoras al formato, que valen también para pegar:
  - La paleta acepta un estado de bloque completo además de un material:
    `'S': "minecraft:stone_brick_stairs[facing=north,half=bottom]"`. Se valida con `Bukkit.createBlockData`.
    Así una CUSTOM puede llevar escaleras, puertas y cofres orientados.
  - En una natural, `.` es aire (vacía el terreno) y el espacio ` ` no escribe nada (deja el terreno como esté). Al
    pegar con `/dungeonadmin structure paste` los dos siguen siendo aire, como hoy.
- **SCHEMATIC (`.schem`)**: no vale para naturales en esta fase. Los lectores de la Lib descartan el aire y las
  entidades, y una ruina sin aire dentro sale rellena de tierra. Camino documentado: pegarla con WorldEdit e
  importarla a `.nbt` con lo que ya existe. `validate` lo explica si alguien lo intenta.

Por eso «registro con los lectores de la Lib» de la auditoría queda así: las naturales no usan esos lectores. Se usarán
en la fase 3 para pegar por tandas, y para eso la Lib tendrá que dar el aire (cambio de Lib en esa fase, no en esta).

### 5.2 El YAML de una natural

`plugins/RPGRoll-Dungeons/naturals/<id>.yml`, cargado con el `ContentManager` de la Lib como `structures/` y
`dungeons/`. Campos (nombres en inglés, como el resto de YAML de Dungeons):

```yaml
id: forgotten_crypt
enabled: true
display-name: "&7Cripta olvidada"
structure: forgotten_crypt          # id de structures/
biomes:                             # biomas o etiquetas; definen también la dimensión
  - "#minecraft:is_forest"
  - "#minecraft:is_taiga"
  - minecraft:plains
  - minecraft:meadow
spacing: 40                         # tamaño de la rejilla, en chunks: más grande, más rara
separation: 16                      # distancia mínima entre dos, en chunks; menor que spacing
salt: 0                             # 0 = derivado del id; cambiarlo mueve todas las del mapa
placement:
  type: surface                     # surface | fixed-height
  sink: 6                           # surface: bloques que se hunde bajo la superficie
  # min-y: 30                       # fixed-height: rango de altura de inicio
  # max-y: 90
terrain: bury                       # none | beard_thin | beard_box | bury | encapsulate
avoid:                              # opcional: no salir cerca de otro conjunto de estructuras
  structure-set: minecraft:villages
  chunks: 6
guardians:
  - entity: SKELETON
    amount: 3
  - entity: ZOMBIE
    amount: 2
  # - mob: forest_goblin            # criatura de RPGRoll-Mobs; sin Mobs se usa fallback
  #   fallback: ZOMBIE
  #   amount: 2
loot-table: minecraft:chests/simple_dungeon
respawn: never                      # never | duración ("7d"): vuelve a armarse tras despejarse
```

Valores por defecto: `enabled: true`, `separation` = `spacing / 2`, `salt` derivado del id con un hash estable,
`placement.type: surface`, `sink: 0`, `terrain: beard_thin` en superficie y `bury` a altura fija, `respawn: never`.
Sin `guardians` la ruina no tiene guardianes ni cofres cerrados. Sin `loot-table` los cofres quedan como vengan en la
estructura.

`_reference_full.yml` documenta todos los campos, como en `structures/` y `dungeons/`.

### 5.3 El datapack

Carpeta `<mundo principal>/datapacks/rpgroll-dungeons/`, espacio de nombres `rpgroll_dungeons`. El mundo principal es
el de `Bukkit.getWorlds().get(0)`, como hace WorldForge. Por cada natural:

| Archivo | Contenido |
|---|---|
| `data/rpgroll_dungeons/structure/<id>.nbt` | La estructura (copiada o convertida). |
| `data/rpgroll_dungeons/worldgen/template_pool/<id>/start.json` | Una sola pieza `single_pool_element`, proyección `rigid`, sin procesadores. |
| `data/rpgroll_dungeons/worldgen/structure/<id>.json` | Tipo `jigsaw`, `size` 1, `biomes` a la etiqueta de abajo, `step` (`surface_structures` o `underground_structures`), `terrain_adaptation`, altura de inicio y proyección al mapa de alturas según `placement`. |
| `data/rpgroll_dungeons/worldgen/structure_set/<id>.json` | `random_spread` con `spacing`, `separation`, `salt` y, si hay `avoid`, `exclusion_zone`. |
| `data/rpgroll_dungeons/tags/worldgen/biome/has_structure/<id>.json` | Los biomas del YAML. |

Más `pack.mcmeta` (formato como WorldForge, a confirmar en la prueba) y un `manifest.yml` propio con los ids escritos
y un hash del contenido.

**Cuándo se escribe.** Al arrancar el plugin y con `/dungeonadmin reload`. Minecraft ya leyó el datapack al arrancar,
así que lo escrito vale desde el siguiente reinicio. El plugin compara el hash nuevo con el del `manifest.yml`
(lo que Minecraft cargó en este arranque); si difiere, reescribe y avisa en consola y a los admins conectados:
«Reinicia el servidor para aplicar los cambios de las ruinas naturales». La primera instalación avisa además de cómo
quitar la Cripta antes de reiniciar (`enabled: false`).

**Desactivar o borrar.** Una natural con `enabled: false`, o cuyo YAML desapareció pero sigue en `manifest.yml`,
se sigue escribiendo con la etiqueta de biomas vacía: deja de salir, pero los chunks que ya la tienen no dan errores
de «estructura desconocida». `naturals.enabled: false` en `config.yml` hace lo mismo con todas.

Desactivar apaga también las ruinas que ya existen: no despiertan, no hay guardianes ni cofres cerrados, y los
guardianes que estén vivos se retiran. Sirve para apagar una natural que da problemas sin esperar a reiniciar
(`/dungeonadmin reload` basta para esa parte).

**Escritura segura.** Cada archivo se escribe a uno temporal y se renombra, para no dejar el datapack a medias si el
servidor cae. Dungeons nunca lanza `/minecraft:reload`: lo escrito solo entra al reiniciar.

**Estado de cada natural** (para `list` y `validate`): *activa* si el registro de estructuras de Paper tiene
`rpgroll_dungeons:<id>` y el hash coincide; *pendiente de reinicio* si no; *desactivada*.

### 5.4 Sitios: encontrar una ruina generada

Un **sitio** es una ruina concreta ya generada: mundo, caja (`BoundingBox` de `GeneratedStructure`), id de la natural.
Clave: uid del mundo + esquina mínima de la caja.

- Detección: cada segundo, por cada jugador en supervivencia o aventura, `chunk.getStructures()` del chunk donde está,
  filtrando el espacio de nombres `rpgroll_dungeons`. Si el jugador está dentro de la caja, ese es su sitio. Se cachea
  por chunk para no repetir la consulta mientras el jugador no cambie de chunk.
- Guardado: `plugins/RPGRoll-Dungeons/data/naturals/<uid-del-mundo>.yml`, solo los sitios que alguien despertó:
  estado (`CLEARED`), fecha de despeje y **los contenedores de la ruina**. Se guarda fuera del hilo principal al cambiar.
- Contenedores de la ruina: los cofres, barriles y similares que hay en la caja la primera vez que se revisa cada
  chunk del sitio (al despertar, o al cargarse después ese chunk). Solo esos cuentan para cerrar y rellenar: un cofre
  que un jugador ponga luego dentro no se cierra ni se rellena.

### 5.5 Despertar, cofres y despeje

Estados de un sitio: **dormido** (nadie dentro o nunca visitado), **despierto** (guardianes vivos), **despejado**.

1. **Despertar.** Un jugador entra en un sitio dormido que no está despejado (o cuyo `respawn` ya venció):
   - Aparecen los guardianes en sitios seguros dentro de la caja: suelo sólido y dos bloques de aire encima. La lógica
     de `SpawnSpots` se generaliza para servir a una caja, no solo a una sala.
   - Los guardianes llevan en su `PersistentDataContainer` la clave del sitio y no desaparecen por distancia.
   - Los contenedores de la ruina (§5.4) que no tengan objetos ni tabla reciben la `loot-table`, con semilla derivada
     de la clave del sitio. Los de chunks que no estén cargados la reciben al cargarse.
   - Mensaje a quien entró: «Algo se agita en la cripta…» (texto en lang).
2. **Despierto.** Los contenedores de la ruina quedan cerrados del todo, porque en vanilla romper, vaciar con una
   tolva o volar un cofre con tabla también suelta el botín:
   - abrirlo se cancela con un aviso («Los guardianes vigilan este cofre»);
   - romperlo se cancela;
   - una tolva o vagoneta no saca nada;
   - una explosión no lo rompe.

   El resto de bloques no se protege: la ruina se puede romper como una estructura vanilla.
3. **Despejar.** Al morir el último guardián, el sitio pasa a despejado, se guarda la fecha y los que estén dentro
   reciben el aviso. Los cofres ya se abren.
4. **Volver a dormir.** Si nadie está dentro de la caja (más 16 bloques) durante 60 s, o se descargan los guardianes,
   se retiran los guardianes que queden y el sitio vuelve a dormido sin despejar. Tras un reinicio, los guardianes
   sueltos con la clave de un sitio se retiran al cargarse.
5. **`respawn`.** Con una duración, un sitio despejado vuelve a despertar cuando alguien entra después de vencer el
   plazo; los contenedores de la ruina que estén vacíos reciben otra vez la tabla. Con `never` queda despejado para
   siempre.

Criaturas: `entity` es un `EntityType` vanilla. `mob` es un id de RPGRoll-Mobs, con `MobsIntegration.spawnMob`; si
Mobs no está o el id no existe, se usa `fallback`, y sin `fallback` esa entrada no aparece (y `validate` avisa).

### 5.6 Comandos y validación

- `/dungeonadmin natural list`: cada natural con su estado (§5.3), biomas, `spacing`/`separation` y número de sitios
  despejados guardados.
- `/dungeonadmin natural locate <id>`: la más cercana al admin con `World#locateNearestStructure`, con coordenadas
  clicables para teletransportarse. Equivale a `/locate structure rpgroll_dungeons:<id>`.
- `/dungeonadmin validate` añade a cada natural: estructura existente y de tipo NATIVE o CUSTOM; biomas y etiquetas
  que existen en el registro; `separation < spacing`; `min-y <= max-y`; criaturas resolubles; tabla de botín
  existente (`Bukkit.getLootTable`); estado de reinicio pendiente; aviso si la estructura pasa de 64 bloques de ancho o
  largo (tamaño no probado).
- Permisos: los de `/dungeonadmin` que ya existen. Textos nuevos en `lang/es.yml`, `en.yml` y `pt_BR.yml`; las claves
  nuevas llegan aunque el servidor tenga sus lang editados, porque el jar da los valores por defecto.

### 5.7 La Cripta olvidada

La ruina real de esta fase, `forgotten_crypt`, entregada como estructura CUSTOM con estados de bloque (puede
generarse con un script, como los packs temáticos).

- Overworld: bosques, taiga, llanuras y prados. `spacing` 40, `separation` 16, lejos de aldeas.
- Unos 21 × 12 × 21 bloques, hundida en el terreno: asoma una entrada de piedra musgosa con escalera que baja a una sala
  central con columnas y dos o tres nichos laterales. Telarañas, ladrillos agrietados, luz escasa.
- Tres cofres en los nichos, tabla `minecraft:chests/simple_dungeon`.
- Guardianes: 3 esqueletos y 2 zombis.

Para probar Nether y altura fija se usa una natural de prueba en el banco, no una segunda ruina de fábrica.

## 6. Qué cambia frente a la auditoría

- **D16 (pegar en un tick) pasa a la fase 3.** Hoy solo afecta a `/dungeonadmin structure paste`, que usa un admin a
  mano; en la fase 3 pegar por tandas es lo que crea cada instancia.
- **Los lectores de la Lib no se usan en esta fase** (§5.1).
- **Versión:** Dungeons 1.2.0 (función nueva). La Lib no cambia.

## 7. Orden de trabajo

1. **Prueba desechable del datapack** en el banco Docker, en 26.1.2 y en 26.3: un datapack escrito a mano con una
   estructura de una pieza de más de 48 bloques; comprobar que sale en chunks nuevos, que `/locate` la encuentra, que
   `chunk.getStructures()` y `World#locateNearestStructure` la ven desde el plugin, el `pack.mcmeta` que acepta cada
   versión, y qué pasa al quitar una estructura con chunks ya generados. Si algo falla, se para y se vuelve a Sack.
2. Escritor NBT y conversión CUSTOM → `.nbt`; estados de bloque en la paleta (también al pegar).
3. YAML de naturales, parser y validador.
4. Escritor del datapack, `manifest.yml`, estados y avisos de reinicio.
5. Sitios: detección, guardado, despertar, cofres, despeje, vuelta a dormir, `respawn`.
6. Comandos `natural list|locate` y `validate`.
7. La Cripta olvidada.
8. Prueba completa en el banco (reinicio, `/locate`, entrar, guardianes, cofres cerrados frente a abrir, romper,
   tolva y explosión, despeje, botín, reinicio con sitio despejado, desactivar, Nether con la natural de prueba) y
   comprobación de llamadas contra la Lib 1.1.14. Bedrock no se prueba en el banco: esta fase no tiene menús y todo
   lo que ve el jugador son bloques y criaturas vanilla. Queda anotado como sin probar con un cliente Bedrock.
9. Docs, CHANGELOG 1.2.0 y notas de tienda, sin publicar: publicar, compilar el jar de venta y desplegar en main se
   hace solo con el sí de Sack, como siempre.

## 8. Lo que decide quien construye

- Estructura interna de clases y nombres, mientras se respeten los formatos de §5.
- Cómo se generaliza `SpawnSpots` y cómo se reparte el trabajo por ticks para no causar lag.
- Detalles del JSON del datapack que la prueba del paso 1 obligue a cambiar (formato, campos por versión).
- El diseño fino de la Cripta dentro de lo descrito en §5.7.

## 9. Resultado de la prueba del datapack (2026-12-06)

Banco `E:\Dev\scratchpad\dungeons-fase2-qa` (contenedores `dungeons-fase2-qa` y `dungeons-fase2-qa263`), mundo normal
con semilla 20261206, datapack escrito a mano con el JSON de la tarea 4 del plan. Plantillas de prueba: `spike_big`
(64×16×64, superficie, `start_height` −4, `beard_thin`) y `spike_small` (9×5×9, altura fija 40–60, `bury`).

| Comprobación | 26.1.2-74 | 26.3-262 |
|---|---|---|
| El datapack carga solo («Found new data pack … loading it automatically») | sí | sí |
| `locate structure rpgroll_dungeons:<id>` | sí | sí |
| La pieza de 64×64 sale entera en varios chunks | sí (x 16..79, z 0..63) | sí, en el mismo sitio |
| Hundida: suelo de la pieza y=67, terreno al lado y=66 | sí | sí |
| Altura fija: `spike_small` a y=50 | sí | sí |
| Un bioma inexistente con `"required": false` no da error | sí | sí |
| `location_check` con `structures` acierta dentro y falla fuera de la caja (también por altura) | sí | sí |
| Borrar los cinco archivos de una estructura ya generada | avisos «Found reference to unknown structure … discarding» y un «Unknown structure start»; los bloques se quedan; el servidor arranca | igual |
| Reponerla con la etiqueta de biomas vacía | sin avisos; no salen nuevas; `locate` ya no la encuentra | (mismo mecanismo; no repetido) |

Lo que cambia el plan:

- **Un archivo mal formado o una referencia rota en el datapack impiden arrancar el servidor** («Failed to load
  datapacks, can't proceed with server load»). Pasó en 26.3 con un predicado escrito al estilo de 26.1 y con un
  `structure_set` que apuntaba a una estructura borrada. Por eso:
  - el instalador nunca borra archivos de un id, y los cinco archivos de un id se escriben siempre juntos;
  - solo se escriben los tipos probados aquí: `worldgen/structure`, `worldgen/structure_set`,
    `worldgen/template_pool`, `structure/*.nbt` y `tags/worldgen/biome`. Ni predicados ni otros registros.
- **26.3 cambió el formato de los predicados** (`type` en vez de `condition`), pero no el de los cinco archivos de
  arriba, que cargan igual en las dos versiones.
- **`pack.mcmeta`:** 26.1.2 es el formato de datos 101.1 y 26.3 el 121.0. Un pack que declara
  `"min_format":[101,0],"max_format":[101,1]` carga igual en 26.3, sin aviso. Se escribe
  `"min_format":[101,0],"max_format":[121,0]`, el rango probado; la tarea 12 lo confirma en las dos versiones.
- **Versión de datos de las plantillas:** 26.1.2 es 4790 y 26.3 es 5023. Una plantilla de 4790 carga en 26.3. El
  plugin usa la del servidor en marcha.
- **Misma semilla, mismos sitios** en 26.1.2 y 26.3.
- **Borrar el datapack pierde las referencias** de los chunks que se cargan después: esas ruinas quedan como bloques
  sueltos aunque el datapack vuelva. Va al CHANGELOG.
- **`locate` devuelve la esquina del chunk de inicio**, que coincide con la esquina mínima de la pieza sin girar.
- **El bot de mineflayer solo habla 26.1**: en 26.3 el banco se comprueba por RCON (`execute if block`, predicados).
