# RPGRoll-Dungeons — auditoría (fase 1 de la expansión)

Fecha: 2026-12-03 · Pide: Sack · Origen: «Prompt maestro — Expansión de RPGRoll Dungeons»
Código revisado: `main` en a2b73d7f, Dungeons 1.1.11.

Alcance: lectura del código. **No se ha ejecutado nada**: ni servidor, ni compilación, ni pruebas. Cada fallo
sale de seguir el código; antes de arreglarlo se reproduce con una prueba.

## 1. Qué es hoy

Unas 70 clases y 47 pruebas. Depende de la Lib, Mobs y Guilds; usa Items, Quests, Vault, PlaceholderAPI y WorldEdit si están.
Está a la venta (15 USD) y tres packs traen una mazmorra cada uno: `cripta_de_los_reyes`,
`mareas_gruta_del_naufragio` y `jade_templo_de_los_nueve_sellos`.

Una mazmorra es **un sitio fijo del mundo con coordenadas absolutas**. El grupo entra, se teletransporta de sala
en sala en orden, mata oleadas y jefe, cobra el botín y vuelve. Solo cabe **un grupo a la vez**; los demás hacen cola.
No construye nada: el administrador pone los bloques (hay una biblioteca con 4 piezas pequeñas para pegar a mano).

El README la vende como «mazmorras instanciadas». No hay instancias.

## 2. Fallos en lo que ya se vende

Rutas desde `dungeons/src/main/java/com/sack/rpgroll/dungeons/`.

### Graves

| # | Qué pasa | Dónde |
|---|---|---|
| D01 | Si el jefe no existe (id mal escrito, pack sin instalar), la sala se da por superada al entrar. Si es la última, el grupo cobra el botín sin pelear. | `engine/DungeonEngine.java:255`, `:406` |
| D02 | Si ninguna criatura de una oleada existe, la sala no termina nunca (o cuenta como derrota si la oleada tiene límite de tiempo). | `engine/DungeonEngine.java:266` |
| D03 | Al apagar el servidor no se cierran las partidas: los jugadores quedan dentro, sin punto de vuelta, y las criaturas no se retiran. | `DungeonsPlugin.java:106` |
| D04 | `bounds` no hace nada. Se puede picar, construir y salir andando de la mazmorra. | solo lo usa `DungeonDefinitionWriter` |
| D05 | `/dungeon leave` de cualquier miembro termina la partida de todo el grupo. | `command/DungeonCommand.java:262` |
| D06 | `/dungeon revive` no mira el modo: revive aunque sea `NONE`, no gasta el ítem de `WITH_ITEM` y un muerto puede revivirse a sí mismo. `AUTO` no hace nada. | `command/DungeonCommand.java:298`, `engine/DungeonEngine.java:454` |

### Opciones que se configuran y no hacen nada

| # | Opción | Nota |
|---|---|---|
| D07 | `loot-multiplier` de la dificultad | «Difícil» da el mismo botín que «Normal». |
| D08 | `DOUBLE_DAMAGE_TAKEN`, `CONSTANT_RAIN`, `REDUCED_TIME_LIMIT` | Solo funcionan `NO_HEALING` y `PERMANENT_DARKNESS`. `goblin_den` usa el primero en «Difícil». |
| D09 | `delay-before` de las oleadas | Los tres packs lo usan. |
| D10 | `seconds` de `SURVIVE_TIME` y `RESIST_TIME` | Cuenta `amount`. El ejemplo de referencia («Sobrevive 30 segundos», `amount: 1`) se cumple en un segundo. |
| D11 | Tipo de sala (`REST`, `TREASURE`, `ENTRANCE`…) | Una sala sin oleadas, jefe ni objetivos se salta en el mismo tick. En los tres packs la sala de descanso dura cero segundos. |
| D12 | `mechanism-id` de `ACTIVATE_MECHANISM` | Solo compara x, y, z. Sin coordenadas, cualquier clic derecho en cualquier bloque cuenta. |

### Menores

| # | Qué pasa |
|---|---|
| D13 | Jefe y oleadas en la misma sala: matar al jefe descuenta una criatura de la oleada y no lanza `BOSS_DEFEATED`. |
| D14 | Todas las criaturas salen en el punto de entrada, encima de los jugadores. |
| D15 | La acción `SPAWN_MOB` crea criaturas que la partida no sigue ni limpia. |
| D16 | Pegar una estructura escribe todos los bloques en un solo tick. |
| D17 | Dificultad, reconexión y progreso viven en memoria: quien se desconecta queda fuera. |

### Hallados al arreglar

| # | Qué pasa |
|---|---|
| D18 | Los tres packs escriben `rewards:` y el lector solo conocía `loot:`: sus mazmorras no pagaban nada. |
| D19 | Las flechas y demás proyectiles no llevaban el daño de la dificultad ni contaban como contribución. |
| D20 | En `cripta_de_los_reyes` y `mareas_gruta_del_naufragio` la sala del jefe queda fuera de `bounds`; la de jade, en el borde. La referencia tiene cinco salas fuera. |
| D21 | Quien caía y reaparecía en su casa seguía bajo las reglas de la mazmorra: sin curarse, conservando el inventario si moría otra vez y gastando vidas del grupo. |
| D22 | La referencia usa `%player%` en las recompensas `COMMAND`; el motor solo cambia `{player}`. |
| D23 | `/dungeonadmin reload` no releía `config.yml`, aunque el propio archivo dice que sí. |
| D24 | Sin Vault (es opcional), una recompensa de dinero lanzaba `NoClassDefFoundError`: la corrida no se cerraba y el grupo quedaba encerrado en la última sala. `goblin_den` y los tres packs dan dinero. Hallado en el banco. |

### Estado (2026-12-04)

Arreglados D01–D15 y D18–D24, con `/dungeonadmin validate [id]`. En `main` desde el 2026-12-05 (commit
1e95cabf, rebasado sobre 43f6fe04). Publicados como **1.1.12** el 2026-12-05: tienda, docs y GitHub (ver
`docs/dungeons/CHANGELOG.md`) y desplegados en el servidor main ese mismo día. 124 pruebas automáticas en verde,
repetidas tras el rebase. Banco con bots
(`E:\Dev\scratchpad\dungeons-qa-20261204`, Paper 26.1.2, jars de desarrollo): 39 de 39, ver su `CONTINUAR.md`.
Sin probar con el cliente real ni en 26.3.

**Fase 2 (2026-12-08): ruinas naturales, versión 1.2.0, publicada el 2026-12-08 en tienda, docs y GitHub y
desplegada en el servidor main ese mismo día.** Hecha en la rama `dungeons-fase2` (worktree
`E:\Dev\scratchpad\rpgroll-dungeons-fase2`) y unida a `main` en 1f42ab60. Diseño en
`docs/superpowers/specs/2026-12-06-dungeons-fase2-naturales-design.md` y plan en
`docs/superpowers/plans/2026-12-06-dungeons-fase2-naturales.md`. 228 pruebas automáticas en verde. Banco
(`E:\Dev\scratchpad\dungeons-fase2-qa`, jars de desarrollo): Paper 26.1.2 con bots y 26.3 por RCON, ver su
`CONTINUAR.md`; encontró cuatro fallos que se arreglaron antes de cerrar. Sin probar con el cliente real ni con
jugadores en main: la Cripta solo sale en chunks nuevos.

**Fase 3 (2026-12-09): instancias, versión 1.3.0, publicada y desplegada en main el 2026-12-12.** Diseño en
`docs/superpowers/specs/2026-12-08-dungeons-fase3-instancias-design.md` y plan en
`docs/superpowers/plans/2026-12-08-dungeons-fase3-instancias.md`. Unida a `main` el 2026-12-12 (1b1b8bff, rebasada) y
publicada ese día: tienda (jar de venta y notas), catálogo, docs y GitHub. 338 pruebas automáticas en verde. Banco
(`E:\Dev\scratchpad\dungeons-fase3-qa`, jars de desarrollo): Paper 26.1.2 con bots y 26.3 por RCON, ver su
`CONTINUAR.md`; encontró dos fallos que se arreglaron antes de cerrar. En main, `trial_of_ash` pasó sola a
instanciada y se creó `rpgroll_instances` (registro en sackito-network 9d8fbf8). Sin probar con el cliente real ni con jugadores en 26.3.

**1.3.1 (2026-12-12): primera prueba con un cliente real.** En main, con el cliente 26.3 de Sack, `trial_of_ash`
entró, se retomó tras desconectar y se completó bien. Salieron dos fallos:

1. Con el grupo entero muerto, la pantalla de muerte se quedaba sin respuesta. `handleWipe` hacía reaparecer y curaba
   dentro del `PlayerDeathEvent`, así que el servidor ya tenía vivo al jugador e ignoraba «Reaparecer». El código es
   anterior a la 1.1.12, y el banco no lo vio porque mineflayer reaparece solo. Ahora la muerte se cuenta en el tick
   siguiente.
2. El Multiverse-Inventories de main no tenía `rpgroll_instances` en su grupo. Dentro, el inventario salía vacío, y
   la experiencia del premio se quedaba en ese mundo. Se arregla en la configuración del servidor y se avisa en el
   CHANGELOG y en las docs.

El arreglo del primer fallo se vio con el mismo cliente en el banco 26.3. La 1.3.1 se publicó el 2026-12-12 en la
tienda (jar de venta y notas), el catálogo, las docs y GitHub, y se desplegó en main el 2026-12-13 con
`rpgroll_instances` ya en el grupo `default` de Multiverse-Inventories (registro en sackito-network 272ea17). Detalle en `E:\Dev\scratchpad\dungeons-130-cliente\RESULTADOS.md`.

- **D16 resuelto en la fase 3.** `/dungeonadmin structure paste` (NATIVE y CUSTOM) y la construcción de parcelas
  escriben por tandas, con `blocks-per-tick` de `instances.yml` como tope. Siguen de un tick una NATIVE con espejo
  (el espejo de Minecraft no es el de las CUSTOM) y las `.schem`, que reparte WorldEdit.
- **D17 resuelto en la fase 3.** Quien se desconecta conserva su sitio `reconnect-seconds` y vuelve a la sala del
  grupo, en las dos modalidades. En las instanciadas, si se va todo el grupo o se reinicia el servidor, la corrida se
  suspende y se retoma en el checkpoint.

Cambios de comportamiento que hay que contar a quien ya la compró:

- Una mazmorra con un jefe que no existe, o con una oleada sin ninguna criatura válida, no deja entrar.
- Dentro de una corrida no se rompen ni colocan bloques (`protect-blocks` en `config.yml`), salvo los de un objetivo.
- `bounds` se aplica si todas las salas caen dentro.
- `/dungeon revive` solo funciona en `BY_TEAMMATE` y `WITH_ITEM`; sin `revive:` en el YAML, el modo es `NONE`.
- `/dungeon leave` saca solo a quien lo escribe.
- Las salas sin nada que hacer duran: 5 s la entrada, 10 s historia y cinemática, 20 s descanso y tesoro.
- Desde la 1.3.0, quien se desconecta en mitad de una corrida no sale al momento: conserva su sitio 5 minutos
  (`reconnect-seconds` en `instances.yml`).

## 3. Lo pedido frente a lo que hay

| Sección del prompt | Hoy | Falta |
|---|---|---|
| Naturales | Nada | Todo |
| Instanciadas | Sitio fijo con cola, reintentos, tiempos por oleada | Instancias, reconexión, reinicio, limpieza, portal y NPC |
| Procedurales | Nada | Todo |
| Estructuras | 4 piezas de texto | El catálogo de 13 familias |
| Dificultad | Multiplicadores fijos de vida y daño | Escalado por grupo y nivel, siete niveles |
| Modificadores | 5, de los que 2 funcionan | El resto, incompatibilidades y topes |
| Objetivos | 10 tipos; 6 con mecánica, los demás se avanzan con una acción | Escolta, defensa, llaves, salas, combinados y en secuencia |
| Trampas y acertijos | Nada propio | Puente con RPGRoll-Traps, acertijos, mímicos |
| Botín | Compartido, por jugador, por contribución (solo al mayor daño) | Cofres, tablas, primera vez, por tiempo |
| Grupos | Equipos de Guilds | Preparación, votación, espectadores |
| Progresión | Enfriamiento y clasificación por periodo | Diarias, semanales, pisos, temporadas |
| Llaves y mapas | Nada | Todo |
| Editor | 15 pantallas | Conectores, cofres, puntos de criaturas, validar, probar, exportar |
| Menús de jugador | Ninguno: todo por comando | Todos |

## 4. Qué se reutiliza

| Necesidad | De dónde sale |
|---|---|
| Leer `.nbt` y `.schem`, girar | Lib, `common/structure` (`BlockSources`, `Rotation`). Dungeons tiene hoy un lector propio. |
| Colocar bloques por tandas | El patrón de `BuildBudget` y `BlockWriter` de Structures. Structures es de pago, así que Dungeons **no puede exigirlo**: lo común pasaría a la Lib. |
| Jefes por fases, habilidades, invocaciones | Mobs ya lo tiene completo (`MobPhase`, `MobSkill`, triggers). No hace falta otro motor. |
| MythicMobs | Structures ya invoca criaturas de Mythic (`module/MythicSpawner`). Mismo patrón para el adaptador. |
| Trampas | Traps: 13 de fábrica y 24 acciones. Falta poder colocarlas en una instancia y retirarlas con ella. |
| Grupos, invitaciones, líder, emparejamiento | Guilds (`TeamManager`, `TeamMatchmakingQueue`). |
| Cofres con modelo y guardianes | Crates (`treasure/TreasureChests`), como referencia. |
| Modelos de llaves, mapas y cofres | Skill `minecraft-models` + `ModuleAssetSync`. |
| Estructuras naturales por datapack | WorldForge ya escribe datapacks en el mundo principal (`dimension/Dimensions`) y coloca plantillas en chunks nuevos (`generation/TemplatePopulator`). Es otro producto: sirve de referencia, no de dependencia. |

«RPGRoll Combat» aún no tiene código: otra sesión lo está diseñando desde el 2026-12-03, y hoy el combate está en el
core y en Magic. Dungeons no dependerá de él; se conecta en la fase 9 si ya existe. «StructureCraft» no está en el repo.

## 5. Condiciones que cambian el diseño

1. **Versión.** El prompt pide 26.3. Según las notas de `sackito-network`, main corre Paper 26.1.2, y RPGRoll compila
   contra 26.1.1. Propuesta: compilar igual que el resto y probar en 26.1.2 y 26.3.
2. **Main ya tiene estructuras.** Dungeons and Taverns, Towns & Towers y battle-towers, entre 38 datapacks activos. Las nuestras
   compiten por el mismo espacio, y solo saldrían en chunks que nadie ha generado.
3. **Los datapacks son por servidor, no por mundo**, y las estructuras nuevas se leen al arrancar. Cambiar la
   generación natural exige reiniciar.
4. **Bedrock.** El 2026-11-16 se decidió dejarlo de lado en Sackito; el prompt lo pide. Vale lo más reciente: se
   prueba al final de cada fase jugable. Los menús ya son de inventario, que es lo que Bedrock entiende.
5. **Otra sesión trabaja en Utilities** en este repo (worktree `rpgroll-utilities-f4b2`). Dungeons irá en su propio worktree.
6. **El comando actual es `/dungeon` y `/dungeonadmin`.** Se conservan; `/rpgdungeons` entra como nombre nuevo de lo mismo.

## 6. Enfoques para el núcleo (propuesta, sin aprobar)

**Dónde se juegan las instancias**

| Enfoque | Gana | Cuesta |
|---|---|---|
| **Un mundo vacío con parcelas separadas (recomendado)** | Crear una instancia es pegar bloques; nada de cargar mundos en plena partida. Los mundos originales no se tocan. | Hay que limpiar la parcela y vigilar los chunks. |
| Un mundo por instancia | Aislamiento total y limpieza borrando la carpeta. | Crear un mundo para el servidor un momento, cada vez que entra un grupo. |
| Copias en el mundo normal | Lo más simple. | Choca con «proteger mundos originales». |

**Cómo salen las naturales**

| Enfoque | Gana | Cuesta |
|---|---|---|
| **Estructuras nativas por datapack (recomendado)** | Bioma, dimensión, distancia mínima, semilla, adaptación al terreno y `/locate` los pone Minecraft. No toca chunks existentes. | Reinicio para aplicar cambios. El formato puede cambiar entre versiones de Minecraft. |
| Colocarlas al generar el chunk (como WorldForge) | Sin datapack. | Solo caben piezas pequeñas (unas decenas de bloques): no sirve para castillos. |
| Pegarlas después, en chunks ya generados | Sin límite de tamaño. | Justo lo que el prompt prohíbe. |

Antes de comprometerse con el datapack conviene una prueba desechable en 26.1.2 y en 26.3.

**Procedurales:** un motor propio sin dependencias del servidor (semilla → plano de salas), que se prueba con miles de
semillas, y que pega el resultado en una instancia.

**Compatibilidad:** las mazmorras de hoy siguen igual. Un YAML sin `mode` es «sitio fijo», como ahora.

## 7. Orden propuesto

El del prompt, con un paso delante y el catálogo repartido:

| Paso | Contenido |
|---|---|
| **0. Arreglos (nuevo)** | D01–D16, más `/dungeonadmin validate`. Sale como versión de corrección para quien ya compró. |
| 2. Registro y naturales | Registro con los lectores de la Lib, prueba del datapack, una estructura natural real. |
| 3. Instancias | Mundo de parcelas, reconexión (D17), limpieza, protección de bloques. |
| 4. Procedurales | Motor de planos y las 16 plantillas de sala. |
| 5–7 | Objetivos y trampas; dificultad y encuentros; botín y progresión. |
| 8. Editor y catálogo | Editor y una estructura por familia. Desde la fase 2, cada fase entrega ya alguna. |
| 9–10 | Integraciones; pruebas y lanzamiento. |

Son varios proyectos, no uno. Cada paso lleva su diseño, su plan y su aprobación, como en Utilities y Structures.
