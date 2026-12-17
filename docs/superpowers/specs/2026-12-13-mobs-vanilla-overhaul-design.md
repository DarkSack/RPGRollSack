# RPGRoll-Mobs — Vanilla Overhaul: auditoría (fase 1) y diseño

Fecha: 2026-12-13 · Pide: Sack · Origen: encargo «Vanilla Overhaul» de RPGRoll Mobs (variantes regionales,
élites, mutantes, fauna, criaturas propias y jefes).
Código revisado: `main` en b04f0e8d, Mobs 1.1.13. Contenido de producción revisado en
`sackito-network/config/prod/main/rpgroll/RPGRoll-Mobs/`.

Alcance de la auditoría: lectura del código. **No se ha ejecutado nada**: ni servidor, ni compilación, ni pruebas.
Cada fallo sale de seguir el código; antes de arreglarlo se reproduce con una prueba.

Estado: **aprobado por Sack el 2026-12-13** (enfoque C y respuestas de la §8). No hay código del producto escrito.

---

## 1. Qué es Mobs hoy

Unas 70 clases (~10 300 líneas) y 55 pruebas. Depende de la Lib; usa core, Items, Quests, Vault, PlaceholderAPI,
SackResourcePack y FreeMinecraftModels (FMM) si están. Dungeons lo exige (`depend`); Disasters y Ascension lo usan.
En producción hay 21 criaturas propias (`mobs/sackito/`), 18 con aparición natural y 7 con modelo FMM.

### 1.1 Piezas

| Pieza | Dónde | Qué hace |
|---|---|---|
| Definición | `core/MobDefinition` (record) + `MobParser` + `MobDefinitionWriter` | Un YAML por criatura: identidad, modelo, stats, resistencias, debilidades, IA, skills, triggers, fases, loot, bossbar, diálogos, reglas de aparición y datos libres. |
| Motor | `engine/MobEngine` | Crea la entidad, aplica modelo/stats/equipo, guarda el estado de combate en memoria, cambia de fase, reparte loot, bossbar. |
| Estado | `engine/ActiveMobState`, `instance/MobInstanceService` | Memoria: skills, cooldowns, daño por jugador. PDC: id de definición, fase, skin, tamaño. `MobReloadListener` lo rehace al recargar el chunk (sin el daño acumulado). |
| IA | `listener/MobAITask` | Cada 10 ticks recorre **todas** las criaturas propias y aplica el primer objetivo que sirva: `ATTACK_PLAYERS`, `FLEE`, `PATROL`, `GUARD_REGION`, `DEFEND_ALLY`, `FOLLOW_LEADER`, `STAY_STILL`. La IA vanilla sigue corriendo debajo. |
| Acciones | `registry/ActionRegistry` + `BuiltinMobActions` | 16 acciones: `MESSAGE`, `COMMAND`, `SOUND`, `PARTICLE`, `DAMAGE`, `HEAL`, `SUMMON`, `TELEPORT`, `EXPLOSION`, `FIRE`, `FREEZE`, `PUSH`, `PULL`, `ANIMATION`, `LIGHTNING`, `TITLE`. Otros módulos pueden registrar más. |
| Condiciones | `condition/MobConditionEvaluator` + `ConditionRegistry` | Expresiones `izq op der` sobre `mob.health`, `target.*`, `world`, `weather`, `night`, `biome`; registro extensible. |
| Aparición | `listener/NaturalSpawnListener` | Solo `NATURAL`. Filtra definiciones por tipo base, mundo, altura, bioma, región, hora, clima y distancia; elige por peso; con `replace-chance` **cancela** el spawn vanilla y crea una entidad nueva. |
| Regiones | `region/*` | Cajas con nombre (`regions/*.yml`) para aparición y `GUARD_REGION`. |
| Rarezas | `rarity/MobRarities` | Sobre mobs **vanilla**: común/raro/legendario/galáctico por peso; multiplican vida, daño, tamaño, botín, XP y dinero; brillo, partículas y anuncio. Sin rareza los de spawner y los de RPGRoll. Va en el PDC, sin nombre. |
| Tamaño | `size/RandomSize*` | Escala aleatoria al aparecer, con efecto configurable en vida, daño, velocidad, XP y botín. |
| Barra de vida | `healthbar/HealthBars` | Al golpear, el nombre pasa unos segundos a «nombre ▮▮▮▯ 45/100». Sirve en Java y Bedrock. |
| Bestiario | `bestiary/*` | `/bestiario`: bajas por especie y por rareza, en el PDC del jugador. Lista vanilla + RPGRoll. Sin descubrimiento ni fichas. |
| Modelos | `integration/ModelsIntegration` | FMM: mob invisible, el modelo lo sigue; `idle`/`walk` de FMM, `attack`/`death` y la acción `ANIMATION` desde Mobs. Skins propias por `EntityReskinService` de la Lib. |
| Comando | `command/MobAdminCommand` | `/mobadmin spawn|list|info|reload|killall|create|browser|editor`. Editor completo por menús. |
| API | `MobSpawnEvent`, `MobDeathEvent`, getters de `MobsPlugin` | Dungeons y Disasters invocan con `getMobManager().get(id)` + `getEngine().spawnMob(...)`. |

### 1.2 Lo que ofrecen los vecinos

| Módulo | Qué sirve | Límite encontrado |
|---|---|---|
| Lib | `Characters.get()` (nivel, raza, clase; vacío sin core), `Stats`, `VaultEconomy`, `EntityReskinService`, menús YAML, `Protection`/`ProtectionProviders` (por jugador), `ContentParser`, `BrigadierCommands`, `/invocar`. | `Protection` pregunta por un jugador; para explosiones de criaturas hay que apoyarse en `EntityExplodeEvent`. |
| Magic | Hechizos por componentes (proyectil, daño en área/línea/cono/cadena, invocar, curar, efectos, empujar…). `MagicAPI.cast(spellId, Player)`. | **El lanzador es siempre `Player`** (`SpellCastContext.caster()`). Una criatura no puede lanzar un hechizo sin tocar Magic. Magic exige core, así que Mobs solo puede tenerlo como `softdepend`. Su componente `SUMMON` dice «integración con RPGRoll-Mobs pendiente». |
| Dungeons | Dificultades por mazmorra (`health/damage/loot-multiplier` + modificadores), instancias, ruinas naturales con guardianes, `LootScaling`. Invoca criaturas por id. | La dificultad se aplica desde Dungeons (`applyDifficultyHealth`) y solo a la vida; Mobs no sabe que una criatura está en una mazmorra. |
| Combat | `DamagePipeline`, eventos `CombatHit/Guard/Dodge`. | No hay elementos de daño compartidos; Mobs traduce `DamageCause` a «elemento» por su cuenta. |
| Ranching | Animales con dueño, razas FMM (7 especies × 3), corral y mercado. | Toca las mismas especies que la fauna del overhaul: hay que repartir quién manda en cada animal (ver §4.6). |
| Items / Crafting | Ítems por id, rarezas, recetas (`crafting/vanilla-recipes`). | **No existen los módulos Cooking ni Artifacts.** Las recetas «de cocina» y «de artefactos» del encargo no tienen dónde vivir todavía. |
| Skill `minecraft-models` | Genera `.bbmodel`, texturas, animaciones, packs Java y Bedrock, carpetas para FMM/BetterModel. | Escala 0,7, clipping en movimiento y brillo del haz siguen abiertos (nota de la skill). En Bedrock, FMM funciona con la exportación de respaldo de huesos (probado con el coloso). |

---

## 2. Fallos en lo que ya se vende

Rutas desde `mobs/src/main/java/com/sack/rpgroll/mobs/`.

| # | Qué pasa | Dónde | Gravedad |
|---|---|---|---|
| M01 | Los `stat-multipliers` y la `particle` de una fase se leen y se guardan, pero **nadie los aplica**. El `ash_colossus` de ejemplo los usa: su fase 2 no cambia nada. | `core/MobParser.java:355`; ningún uso en `engine/` | Grave |
| M02 | La IA hace daño cuerpo a cuerpo cada 10 ticks a quien esté a 2,2 bloques, **sea cual sea el tipo base**: un esqueleto o un creeper propio también «muerden», además de su ataque vanilla. | `listener/MobAITask.java:186-190` | Grave para el overhaul |
| M03 | Toda criatura creada por el motor lleva nombre visible. Si eso la hace persistente (a comprobar en Paper 26.1.2), las sustituciones naturales nunca desaparecen. `MobRarities` evita el nombre justo por eso. | `engine/MobEngine.java:242-243` | A comprobar |
| M04 | Sustituir **cancela** el spawn vanilla y crea otra entidad: se salta el tope de mobs del mundo y las reglas de desaparición del original. | `listener/NaturalSpawnListener.java:61-62` | Medio |
| M05 | Cada spawn natural recorre todas las definiciones con un stream. Con cientos de variantes es caro. | `listener/NaturalSpawnListener.java:44` | Rendimiento |
| M06 | La IA mira, por criatura y cada 10 ticks, a todos los jugadores del mundo (dos veces: rango y objetivo). Coste criaturas × jugadores. | `listener/MobAITask.java:110, 293` | Rendimiento |
| M07 | La transición de fase solo se mira al recibir daño; una curación no devuelve la fase y `HEALTH_THRESHOLD` se dispara cada 3 s sin umbral propio. | `engine/MobEngine.java:435`, `listener/MobAITask.java:103` | Menor |

Estos siete se arreglan en la fase 2, porque el overhaul pasa por las mismas piezas.

---

## 3. Por qué y qué

**Intención.** Que el mundo vanilla se sienta vivo y regional sin cambiar de juego: un creeper del pantano no es
igual que uno del desierto, hay fauna nueva con función, élites y mutantes que se notan y jefes con encuentros
de verdad. Se vende como ampliación de RPGRoll-Mobs (mismo jar) y se usa en la Sackito Network.

**Objetivos**
- Variantes de criaturas vanilla dependientes del contexto (bioma, dimensión, altura, temperatura, hora, clima,
  dificultad, nivel del jugador, rareza, eventos, estructuras, mazmorras, corrupción, elemento).
- Familias hostiles, fauna, criaturas originales, élites, mutantes, minijefes y jefes (catálogo del encargo).
- Bestiario con descubrimiento, materiales nuevos con recetas, dificultad dinámica estable.
- Todo por YAML, con validación y comando de diagnóstico.

**No objetivos**
- No hay un segundo motor de criaturas ni un segundo sistema de rarezas, regiones o acciones.
- No se reescribe la IA vanilla de las familias vanilla: se decora.
- No hay datapack ni entidades nuevas a nivel de cliente; todo es servidor + paquete de recursos.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Lag: una tarea por criatura, escaneos de bloques por spawn o cientos de modelos FMM a la vista.
- Mundo saturado: criaturas con nombre que no desaparecen, o apariciones extra que rompen los topes.
- Granjas que fabrican botín de élite o de jefe.
- Cambiar una mecánica vanilla (cría, doma, comida, granjas de spawner) sin que la configuración lo pida.
- Modelos, texturas o nombres copiados de los mods de inspiración.
- Romper a Dungeons, Disasters, Ascension o Traders (la API pública actual de Mobs no cambia de firma).

**Restricciones**
- Paper 26.1.2 en main; cliente de Sack 26.3. `api-version` del plugin: 26.1.1.
- Mobs sigue sin compilar contra `:core` de forma dura (Lib + `Characters.get()`). Magic y Combat, solo `softdepend`.
- Lo que el jugador usa a menudo (bestiario) va en un menú de un clic.
- Sin `gradlew build`/`shadowJar` sin preguntar a Sack. Sin commit, push, tienda ni despliegue sin su OK por paso.

---

## 4. Diseño

### 4.1 Enfoques

| | Cómo | A favor | En contra |
|---|---|---|---|
| **A. Todo es `MobDefinition`** | Cada variante es un YAML de criatura completo; el motor actual la crea al sustituir. | Cero piezas nuevas. | Hereda M02–M06: la IA de polling pisa a la vanilla (un creeper que muerde), cada variante lleva nombre, se cancela y se recrea cada spawn. Con cientos de variantes, inviable. |
| **B. Capa de variantes sobre la entidad vanilla** | La criatura vanilla **se queda** (misma entidad, misma IA, mismo tope y desaparición). Se le pone un id de variante en el PDC y se le aplican stats, aspecto, habilidades por eventos y botín. Como ya hace `MobRarities`. | Barato, fiel a vanilla, sin nombres. | Solo sirve para lo que es «vanilla con cambios». Mutantes y jefes necesitan IA propia. |
| **C. Mixto (recomendado)** | **B** para variantes, fauna y élites; **A, arreglado y ampliado**, para criaturas originales, mutantes, minijefes y jefes. Las dos capas comparten acciones, condiciones, loot, modelos, resistencias y el registro de aparición. | Cada cosa con el coste que necesita; un solo motor, un solo lenguaje de YAML. | Dos rutas de aparición que hay que mantener coherentes (las une `SpawnRuleEngine`). |

Recomiendo **C**. A no escala y B no alcanza para jefes. C no crea un motor nuevo: la «capa de variantes» es un
servicio dentro de Mobs que reutiliza `ActionRegistry`, `MobConditionEvaluator`, `MobLootEntry`, `MobModel`,
`MobSkill` y las resistencias del motor actual.

### 4.2 Servicios (equivalencias del encargo)

Todo dentro de `mobs/`, paquete `com.sack.rpgroll.mobs.overhaul` salvo donde se dice «amplía».

| Servicio del encargo | Qué es aquí | Nuevo o amplía |
|---|---|---|
| `MobVariantRegistry` | Carga `variants/`, `species/`, `elites/`, `mutants/`, `bosses/`; índice por tipo de entidad y por familia; catálogo de entidades vanilla. | Nuevo (usa `ContentParser` de la Lib y los parsers parciales de `MobParser`). |
| `SpawnRuleEngine` | Decide sustitución y aparición extra; topes por familia/jugador/chunk/mundo; protecciones. Absorbe `NaturalSpawnListener`. | Amplía. |
| `EliteModifierRegistry` | Modificadores de élite, combinaciones permitidas, salvaguardas. | Nuevo. |
| `BehaviorRegistry` | Los objetivos de `MobAITask` pasan a un registro extensible; se añaden los nuevos (§4.7). | Amplía. |
| `BossEncounterAdapter` | Fases, ataques anunciados, arenas, puente con Dungeons y con Magic. | Amplía `MobEngine` (fases) + nuevo adaptador. |
| `MobDifficultyService` | Factor de dificultad por contexto (§4.8). | Nuevo; se integra con rarezas y tamaño. |
| `BestiaryService` | Descubrimiento, fichas, recompensas. | Amplía `bestiary/`. |
| `LootAdapter` | Tablas de botín compartidas (`loot-tables/`), escalado, anti-granja. | Amplía el loot del motor. |
| `ModelAdapter` | Modelo FMM, skin de la Lib o respaldo con partículas; animaciones por nombre. | Amplía `ModelsIntegration`. |

### 4.3 Capa de variantes (fases 2 y 3)

**Qué es una variante.** Una entidad vanilla de un tipo concreto que, al aparecer, recibe
`rpgroll-mobs:variant=<id>` en el PDC. Desde ahí:

- **Stats**: vida, daño, velocidad (`movement_multiplier`), armadura, retroceso, escala. Se escriben como
  modificadores de atributo con clave propia (no `setBaseValue`), para que rarezas, tamaño y dificultad se sumen
  sin pisarse y para poder quitarlos. Un valor absoluto (`health: 24`) se escribe como `ADD_NUMBER` de la
  diferencia con el valor vanilla; los multiplicadores (`movement_multiplier`, rareza, dificultad, tamaño) como
  `MULTIPLY_SCALAR_1`, aplicados después. Orden: variante → rareza → élite → dificultad → tamaño.
- **Aspecto**: `model` (FMM), `skins` (Lib) o, sin nada de eso, un respaldo vanilla (partículas suaves, equipo).
  **Sin nombre.** Se ve en la barra de vida al golpear, igual que las rarezas.
- **Habilidades**: `MobSkill` de siempre, pero disparadas por eventos de Bukkit (golpe, recibir daño, explotar,
  disparar, morir, ver al jugador) en vez de por la tarea de IA. Para las periódicas hay **una** tarea global
  que solo mira variantes con habilidad periódica y cerca de un jugador (§4.9).
- **Botín**: tabla propia (`loot-table`) además del botín vanilla, o en su lugar si la variante lo pide.
- **Resistencias y debilidades**: las del motor (`applyResistancesAndWeaknesses`), con la misma tabla de elementos.
- **IA**: la vanilla. Una variante puede añadir comportamientos del `BehaviorRegistry` que se enganchan a eventos
  (p. ej. «huye por debajo del 20 %»), nunca un bucle propio.

**Persistencia.** Todo vive en el PDC. Al recargar el chunk o reiniciar, el registro relee el id y vuelve a poner
el modelo (como ya hace `ensureAttached`). Los modificadores de atributo y efectos se guardan con la entidad.

**Conversiones vanilla.** `EntityTransformEvent` decide si la variante pasa al resultado:
zombi→ahogado, esqueleto→esqueleto glacial (`stray`), aldeano→bruja, piglin→piglin zombificado,
hoglin→zoglin, renacuajo→rana, slime/cubo de magma al dividirse (`SLIME_SPLIT`). Por defecto se hereda la familia
cuando existe una variante equivalente en el destino (`inherit-on-transform` en la variante) y se pierde en otro caso.

**Registro de entidades vanilla.** `vanilla-entities.yml` lista cada tipo con su estado:
`variants` (admite variantes), `cosmetic` (solo aspecto y botín, sin tocar stats ni IA), `excluded` (nada) y la
razón. El registro se compara al arrancar con `Registry.ENTITY_TYPE` del servidor: un tipo nuevo de una versión
futura aparece en `/mobadmin overhaul validate` como «sin clasificar» y queda `excluded` hasta que alguien lo
clasifique. Así no se hardcodea la lista de 26.1.2 en Java.

Excepciones técnicas ya conocidas (la lista completa se escribe en la fase 2 contra el servidor real):

| Tipo | Estado | Por qué |
|---|---|---|
| `ender_dragon`, `wither` | `cosmetic` | IA y fases propias del juego; tocarlas rompe la pelea vanilla. |
| `warden` | `variants` con tope 1 por zona | Aparece por chillido, no por spawn natural normal; hay que comprobar el `SpawnReason` en 26.1.2. |
| `elder_guardian` | `variants`, solo al generar el monumento | Aparece con el chunk, una vez. |
| `giant`, `illusioner` | `excluded` | No aparecen solos; sin IA útil. |
| `slime`, `magma_cube` | `variants` | Al dividirse heredan la variante (con su tamaño). |
| `armor_stand`, `player`, proyectiles, displays | `excluded` | No son criaturas. |
| Mascotas domadas, criaturas con nombre puesto por jugador | nunca cambian | Respeta lo que el jugador ya tiene. |

**Condiciones de una variante.** Se evalúan de barata a cara y se corta al primer fallo:

1. tipo de entidad (índice) y motivo de aparición;
2. mundo/dimensión, altura, bioma o etiqueta de bioma (`#minecraft:is_jungle`);
3. temperatura del bioma, hora, fase lunar, clima, dificultad del mundo;
4. regiones de Mobs, estructura en el sitio (`World#getStructures` en el chunk, solo si la regla lo pide),
   mazmorra (marca de Dungeons en el mundo de instancias), evento activo, corrupción y elemento;
5. nivel del jugador más cercano y factor de dificultad (§4.8);
6. probabilidad (`replacement_chance`) y topes. Cada variante que encaja tira la suya; `weight` solo desempata entre
   las que pasan.

«Evento», «corrupción» y «elemento» no existen hoy como sistema. Se definen como **etiquetas de contexto** que otros
publican: una región puede llevar `tags: [corrupted, element:fire]`, un evento de Disasters o un comando
`/mobadmin overhaul event start <id>` activa `event:<id>` en un mundo. La API (`MobContextTags`) permite a Disasters,
WorldForge o Seasons ponerlas sin dependencia dura.

**Ejemplo (el del encargo, con todos los campos de la fase 3):**

```yaml
# plugins/RPGRoll-Mobs/variants/creeper/swamp_creeper.yml
id: swamp_creeper
entity: CREEPER
family: creeper
display-name: "&2Creeper del lodazal"   # solo barra de vida y bestiario
conditions:
  biomes: ["minecraft:swamp", "minecraft:mangrove_swamp"]
spawn:
  replacement_chance: 0.15      # 0-1
  reasons: [NATURAL]
stats:
  health: 24
  movement_multiplier: 1.05
abilities: [poison_cloud]       # ids de behaviors/ o skills en línea
loot-table: swamp_creeper_rewards
model:
  id: rpgroll_swamp_creeper     # FMM; sin FMM, respaldo
  fallback-particle: SPORE_BLOSSOM_AIR
bestiary:
  rarity: uncommon
  hint: "Se esconde entre los manglares."
```

`replacement_chance` va de 0 a 1 en los archivos nuevos. El `replace-chance` (0–100) de las definiciones actuales
se sigue leyendo igual; el validador avisa si alguien pone `replacement_chance: 15`.

### 4.4 Aparición (`SpawnRuleEngine`)

- **Sustitución en sitio.** En `CreatureSpawnEvent` (prioridad `HIGH`, ignorando cancelados) se elige variante y se
  **transforma la misma entidad**: no se cancela ni se recrea. Arregla M04 y no toca los topes vanilla.
- **Aparición adicional** (`extra-spawns`). Para lugares donde la familia no aparece (creeper en el End o en el
  Nether). Nunca con una tarea: se «cuelga» de los spawns naturales que ya ocurren cerca (cualquier
  `CreatureSpawnEvent` NATURAL en ese mundo/bioma tira una probabilidad de crear además una criatura extra en un
  punto válido próximo). Así sigue el ritmo del juego y no corre donde no hay jugadores.
- **Topes.** Contadores en memoria por chunk, jugador cercano, familia y mundo, mantenidos con
  `EntityAddToWorldEvent`/`EntityRemoveFromWorldEvent` de Paper (sin `getEntities()` por spawn). Valores en
  `performance.yml`.
- **Motivos.** Por defecto `NATURAL`, `CHUNK_GEN`, `PATROL`, `RAID`, `REINFORCEMENTS`. `SPAWNER` y
  `TRIAL_SPAWNER` apagados por defecto (anti-granja).
- **Protecciones.** No se aparece extra dentro de regiones donde `mob-spawning` está denegado (se pregunta con un
  `CreatureSpawnEvent` propio antes de crear, que WorldGuard y compañía pueden cancelar). Los efectos de bloque de
  una habilidad solo tocan bloques de la lista que sobrevive a `EntityExplodeEvent` (ya filtrada por los plugins de
  protección) y respetan `mobGriefing`.
- **Prioridad con lo existente.** Las definiciones actuales con `natural-spawn: true` (las 18 de producción) siguen
  funcionando igual y se evalúan antes que las variantes. Un tipo con definición propia que sustituye no recibe
  además variante.

### 4.5 Familias hostiles (fase 3 = creepers; fase 4 = el resto)

**Creepers (fase 3).** Comportamiento vanilla de acercarse, sisear y explotar. Cada variante cambia la explosión
(`ExplosionPrimeEvent`/`EntityExplodeEvent`) y añade un rasgo pasivo. Nombres propios para la barra de vida y el
bestiario; ids en inglés como en el ejemplo.

| id | Nombre (es) | Dónde aparece | Rasgo | Al explotar | Botín propio |
|---|---|---|---|---|---|
| `desert_creeper` | Creeper de las dunas | desiertos, badlands | se entierra en arena al no tener objetivo (invisible 2 s al salir) | nube de arena: ceguera 3 s, radio −20 % | fragmento ocre |
| `jungle_creeper` | Creeper enredadera | jungla | detecta al jugador a +50 % de distancia; salta obstáculos de 2 bloques | enredaderas: lentitud III 4 s | fibra de liana |
| `bamboo_creeper` | Creeper de caña | bosque de bambú | +10 % velocidad, salta | púas: daño a pie que dura 3 s en el suelo | astilla de bambú |
| `snow_creeper` | Creeper de ventisca | biomas nevados | inmune a congelación | capa de nieve temporal + lentitud | copo eterno |
| `ice_creeper` | Creeper glacial | picos helados, hielo en púas, océano helado | resbala, más retroceso | congelación (ticks de frío) 5 s, sin romper bloques | esquirla gélida |
| `swamp_creeper` | Creeper del lodazal | pantano, manglar | 24 de vida, 1,05 de velocidad | `poison_cloud`: nube de veneno 6 s | glándula del lodazal |
| `mushroom_creeper` | Creeper de esporas | bosque oscuro (champiñones gigantes); extra en campos de champiñones **apagado** | deja esporas al andar | esporas: náusea 6 s, sin daño a bloques | espora brillante |
| `cave_creeper` | Creeper de grieta | y < 0, sin luz del cielo | silencioso (`setSilent`); siseo propio solo en el último segundo de la mecha | grava que cae + fatiga minera | piedra hueca |
| `ocean_creeper` | Creeper de marea | playas e islas del océano; respira bajo el agua | nada rápido | chorro de agua: mucho retroceso, sin daño a bloques; funciona sumergido | sal marina |
| `lava_creeper` | Creeper ígneo | y < −30 con lava a la vista (comprobación limitada a 5×5×5 tras pasar la probabilidad); extra en el Nether (deltas de basalto) | inmune al fuego | fuego en el área + charcos de magma temporales | núcleo ígneo |
| `soul_creeper` | Creeper de almas | extra en el valle de arena de almas | resistencia a proyectiles | llamas de alma; marchitamiento I 3 s | ceniza de alma |
| `end_creeper` | Creeper errante | extra en las islas exteriores del End | se teletransporta corto si recibe una flecha | teletransporta a los jugadores alcanzados hasta 8 bloques, solo a un sitio seguro (suelo sólido, sin vacío ni lava, fuera de regiones protegidas) | perla rota |
| `crystal_creeper` | Creeper de amatista | y < 30 en cuevas, junto a amatista (comprobación limitada a 5×5×5 tras pasar la probabilidad) | refleja 20 % del daño de proyectil | lanza esquirlas en cono; no rompe bloques | cristal de geoda |
| `arcane_creeper` | Creeper arcano | cualquier bioma de noche, raro (0,02); más en regiones `element:arcane` | escudo de 4 de absorción que se recarga | efecto aleatorio de una lista + daño mágico; usa Magic si está | polvo arcano |
| `corrupted_creeper` | Creeper corrupto | solo con etiqueta `corrupted` o evento activo | regenera en zona corrupta | marchitamiento + oscuridad; deja corrupción visual temporal | cristal de corrupción |

Reglas comunes de creepers:
- Ninguna explosión rompe más bloques que la vanilla; varias rompen menos o ninguno. `block-damage` configurable.
- Los bloques temporales (nieve, magma, púas) solo reemplazan aire, caen en 3–10 s y no se ponen en regiones
  protegidas.
- El creeper cargado por rayo conserva su variante; la carga multiplica el efecto como en vanilla.
- Gatos y ocelotes siguen ahuyentando a todas las variantes.

**Resto de hostiles (fase 4).** Misma técnica, con el gancho propio de cada familia: disparo de esqueleto
(`EntityShootBowEvent`), golpe de zombi y araña, bola de fuego de ghast y blaze, rayo del guardián, tridente del
ahogado, picado del phantom, hechizos de bruja y de illagers (`EntitySpellCastEvent`), teletransporte del enderman,
división del slime, rugido del warden y bala del shulker. Las variantes son las de la tabla del encargo; el
detalle de cada una (condiciones, rasgo, efecto, botín) se escribe en la spec de la fase 4, con la misma tabla que
los creepers. Después, el resto de familias vanilla según el registro.

### 4.6 Fauna (fase 5)

- Mismo mecanismo de variantes, con `entity` de animal (`cow`, `wolf`, …).
- Puede cambiar aspecto, botín, comida (`food:`), doma (`taming:` ítem y probabilidad) y conducta. **Cada cambio
  de mecánica tiene su propio interruptor y viene apagado**: una variante de vaca, con la configuración de fábrica,
  solo cambia el aspecto y añade botín opcional.
- **Reparto con Ranching.** Un animal con dueño de Ranching (su marca PDC) nunca recibe variante de fauna, y la
  cría de Ranching manda sobre la de Mobs. Mobs lee la marca por PDC, sin dependencia. Las razas de Ranching y las
  variantes de fauna se distinguen por la marca.
- Crías: heredan la variante de uno de los padres (50/50) salvo que la variante diga `inherit: false`.

### 4.7 IA y comportamientos (`BehaviorRegistry`)

- Los objetivos de hoy (`ATTACK_PLAYERS`, `FLEE`, …) pasan a ser entradas del registro. Los YAML existentes siguen
  valiendo sin cambios.
- Nuevos: patrulla por puntos o por región, emboscada (quieto e invisible hasta que el jugador entra en rango),
  huida, persecución con pérdida de interés, protección de aliados de la misma familia, distancia y cuerpo a
  cuerpo según el tipo base, cambio de objetivo (al más débil, al que más daño hizo, al sanador), ataques
  coordinados (un líder marca el objetivo a los de su manada), territorialidad, conducta nocturna, acuática,
  comer del suelo, criar, doma y reacciones al entorno (huir del fuego, refugiarse de la lluvia).
- **Sin tarea por criatura.** Dos rutas: comportamientos por evento (la mayoría) y una tarea global por lotes que
  reparte las criaturas activas en N grupos y procesa uno por tick, solo dentro de `active-radius` de un jugador
  (§4.9).
- El ataque cuerpo a cuerpo propio (M02) solo existe si el tipo base no tiene ataque, o si la definición lo pide,
  y con su propio tiempo de espera.
- Si el tipo base ya ataca, su golpe vanilla (cuerpo a cuerpo, flecha, bola de fuego, poción, colmillos) lleva el
  `damage` de la definición, con su puntería, su crítico, su fase y su tamaño, y la escala de dificultad de siempre
  contra jugadores. El daño de las habilidades y las explosiones no cambia. Sin `damage`, el golpe es el vanilla
  por el multiplicador de la fase.

### 4.8 Dificultad dinámica (`MobDifficultyService`)

No existe hoy un sistema global: hay rarezas (azar), tamaño (azar) y dificultad de mazmorra (solo vida). Se crea
un factor único y se aplica a las tres capas.

```
factor = base(dimensión, región)        # difficulty.yml
       × tipo(criatura)                  # normal, élite, mutante, jefe
       × grupo(jugadores cercanos)       # ver abajo
       × mazmorra(dificultad de Dungeons, si está en una)
```

- **Grupo, estable con varios jugadores.** Se toma el nivel y la puntuación de equipo de los jugadores en 48
  bloques, se usa la **mediana** (no el máximo), y se redondea a escalones de 5 niveles. El factor se fija **al
  aparecer** y no cambia mientras la criatura vive: un jugador fuerte que llega no infla a las que ya estaban.
- Puntuación de equipo: suma de la armadura, del daño del arma y de las mejoras de Items si están; sin core ni
  Items, solo vanilla.
- Progreso: el nivel de `Characters.get()`; sin core, 0 y el factor de grupo es 1.
- Tope duro: el factor final se queda entre `min` y `max` de `difficulty.yml` (por defecto 0,75 y 2,5).
- Dungeons pasará su dificultad por una marca PDC en la criatura al invocarla; Mobs la lee. Cambio pequeño en
  `dungeons/integration/MobsIntegration` (fase 7).

### 4.9 Rendimiento (`performance.yml`)

- Índice de variantes por tipo de entidad (arregla M05).
- Contadores por chunk/familia en memoria (sin escaneos).
- Tarea global por lotes para lo periódico; radio activo por defecto 48 bloques; presupuesto por tick
  (`max-mobs-per-tick`, por defecto 40) y aviso en consola si se supera varias veces seguidas.
- Tope de modelos FMM a la vista por jugador (`max-modeled-near-player`, por defecto 12): pasado el tope, la
  criatura nueva usa el respaldo vanilla.
- `/mobadmin perf`: criaturas activas por capa, tiempo medio de la tarea, topes alcanzados, spawns rechazados.

### 4.10 Élites y mutantes (fase 6)

**Élites.** Una variante (o criatura vanilla) puede salir élite. 16 modificadores: veloz, acorazado, regenerador,
berserker, vampírico, ígneo, glaciar, venenoso, explosivo, espectral, invocador, protector, teletransportador,
gigante, corrupto y arcano.
- Hasta 2 modificadores (3 con rareza «galáctico»). Pares prohibidos en `elites/_rules.yml`
  (p. ej. regenerador+vampírico+acorazado no pueden ir juntos; ígneo y glaciar se excluyen).
- **Ninguna combinación imposible de matar**: el validador simula la vida efectiva (vida × armadura × resistencias
  × regeneración por segundo) contra un DPS de referencia por nivel y rechaza las que pasen de un tiempo máximo
  configurable. Inmunidad total a un tipo de daño no existe: el máximo es 80 %.
- Se ven con el brillo de la rareza y un icono en la barra de vida.

**Mutantes.** Son criaturas completas (`mutants/`, capa A): mutante de zombi, esqueleto, creeper, enderman, araña,
slime, piglin y gólem, cada uno con modelo propio, stats, IA del `BehaviorRegistry`, habilidades y recompensas.
Aparición rara con topes de mundo; el detalle va en la spec de la fase 6.

### 4.11 Jefes y minijefes (fase 7)

Capa A ampliada. Catálogo del encargo: guardián del bosque, rey de las criptas, coloso de piedra, gólem
cristalino, serpiente abisal, señor infernal, caballero espectral, reina arácnida, titán glaciar, devorador del
vacío, guardián celestial, dragón elemental, bestia corrupta y mímico ancestral.

- **Fases** con multiplicadores que sí se aplican (M01), entrada y salida, invulnerabilidad breve al cambiar.
- **Ataques anunciados**: cada ataque grande tiene `telegraph` (partículas en el suelo, sonido, título o
  animación) y un retardo mínimo de 0,6 s antes del daño.
- **Patrones**: secuencias con pesos por fase, sin repetir el mismo ataque más de 2 veces seguidas.
- **Invocaciones** con tope y limpieza al morir el jefe.
- **Arenas**: región de Mobs o sala de Dungeons; reseteo si todos salen o mueren.
- **Habilidades por Magic**: hace falta que Magic acepte una criatura como lanzador
  (`MagicAPI.cast(spellId, LivingEntity caster, LivingEntity target)`). Es un cambio en Magic (componentes que hoy
  usan `Player`: maná, cooldown y catalizador se saltan si el lanzador no es jugador). Sin Magic, la habilidad cae
  a las acciones propias de Mobs. Se diseña en la spec de la fase 7.
- **Encuentros** en Dungeons: el jefe se coloca en una sala de jefe; Dungeons sigue mandando en la partida.

### 4.12 Botín y materiales (fase 8)

- Materiales nuevos como **ítems de RPGRoll-Items** (ids `mobs_<material>`): fragmentos elementales, esencias,
  colmillos, garras, pieles, escamas, caparazones, huesos reforzados, núcleos, cristales de corrupción, almas,
  trofeos e ingredientes. Sin Items, cada material cae como su ítem vanilla de respaldo con nombre.
- Recetas: **Crafting** (`vanilla-recipes/`) para lo general; **Combat** para forja de armas; **Magic** para
  catalizadores y runas; **Utilities** para componentes de máquinas. **Cooking y Artifacts no existen**: sus
  recetas se dejan escritas en `loot-tables/_recipes-pending/` y se activan cuando existan esos módulos.
- **Anti-granja**: el botín de élite, mutante y jefe exige muerte por jugador (`getKiller()` no nulo) y daño de
  jugador ≥ 50 % de la vida; no cae de criaturas de spawner; el exclusivo de jefe se entrega al inventario de
  quienes contribuyeron (como hoy) y no al suelo, así no lo recoge una tolva. `allow-automation: true` en la tabla
  lo permite.

### 4.13 Bestiario (fase 8)

Amplía `/bestiario` (un clic desde el menú del servidor, como hoy).
- Clave de especie nueva para variantes: `variant.<id>`. La de vanilla y la de `rpgroll.<id>` no cambian.
- **Descubrir** = ver de cerca (8 bloques, con línea de visión, comprobado en la tarea global por lotes) o matar.
  Antes de descubrir solo se ve «???» y la pista.
- Ficha: variantes, biomas, rareza, estadísticas, resistencias, debilidades, botín conocido (solo lo que el
  jugador ya ha visto caer), historial de bajas por rareza (lo de hoy) y recompensas por descubrir y por hitos
  (`bestiary.yml`: dinero, XP, ítems, título).
- Los datos siguen en el PDC del jugador, con versión de formato para migrar.

### 4.14 Modelos (fase 9; los 15 creepers, adelantados a la 1.2.0)

**Hecho en la 1.2.0 (2026-12-16, pedido de Sack):** modelo propio de los 15 creepers (`models/rpgroll_<id>.bbmodel`,
generados con `tools/mobs/creepers.py`) con `idle`, `walk`, `fuse`, `death` y `burrow` en el de las dunas. `models/` de
RPGRoll-Mobs se copia a FreeMinecraftModels al arrancar y con `/mobadmin reload`. `max-modeled-near-player` se aplica al
poner el modelo. La invisibilidad que esconde al mob lleva una marca propia y se quita al perder el modelo y antes de
explotar (si no, la nube de la explosión la contagia). Probado con FMM 2.12.3 y 2.14.0. Bedrock, sin probar.


- Motor: **FMM**, como hoy, más las skins de la Lib. BetterModel solo se usa en Emotes; no se mezcla aquí.
- Cada modelo sale de la skill `minecraft-models` (geometría y texturas propias): animaciones `idle`, `walk`,
  `attack`, `hurt`, `death` y una por habilidad; variantes visuales por textura.
- Creepers: un `.bbmodel` base de creeper propio (no el vanilla) con 15 juegos de textura y piezas extra por
  variante (cristales, enredaderas, setas).
- **Java y Bedrock**: Java ve el modelo FMM por el paquete de recursos (SRP). Bedrock lo ve con la exportación de
  respaldo de huesos de FMM 2.14 vía Geyser (probado con el coloso; el puente RSPM falla). Sin respaldo, Bedrock ve
  la criatura vanilla con partículas. La jugabilidad es igual en los dos. Diferencias documentadas en
  `docs/mobs/bedrock.md` (fase 9).
- Los modelos no son requisito para las fases 2–8: todo funciona y se prueba con el respaldo vanilla.

### 4.15 Configuración

```
plugins/RPGRoll-Mobs/
  config.yml            # existente; nueva sección overhaul.enabled y por capa
  vanilla-entities.yml  # registro de tipos vanilla (§4.3)
  bestiary.yml  difficulty.yml  performance.yml
  variants/<familia>/*.yml   species/*.yml   elites/*.yml (+ _rules.yml)
  mutants/*.yml   bosses/*.yml   behaviors/*.yml   spawn-rules/*.yml
  loot-tables/*.yml   traits/*.yml   models/*.bbmodel
  mobs/  regions/       # existentes, sin cambios
```

- `overhaul.enabled: true` por defecto en una instalación nueva; en una actualización se respeta lo que ya hay y
  se copian los YAML nuevos sin activar las capas que cambian la aparición (`overhaul.replace-vanilla: false`)
  hasta que el admin las active. Así actualizar no cambia un servidor en marcha.
- `spawn-rules/` agrupa reglas comunes (p. ej. `nether_extra.yml`) que las variantes referencian por id.
- **Nada fijo en el código (Sack, 2026-12-16):** los rasgos, que eran un `enum`, son archivos de `traits/`; `stats`
  acepta cualquier atributo de Minecraft; `models/` no tiene lista. Una criatura nueva de cualquier familia es un archivo
  nuevo. Guía: `docs/mobs/crear-criaturas.md`.
- `behaviors/` define habilidades reutilizables (como `poison_cloud`) con la sintaxis de `MobSkill`.

### 4.16 Comando

Se amplía `/mobadmin` (mismo permiso), con subcomando `overhaul` para no chocar con los actuales:

| Subcomando | Hace |
|---|---|
| `variants [familia]` | Lista variantes y su estado (catálogo §6). |
| `spawn <id> [jugador]` | Ya existe; acepta también ids de variante, élite, mutante y jefe. |
| `overhaul set <id> <stat> <valor>` | Edita y guarda una estadística (como el editor). |
| `overhaul validate` | Valida todo: ids, referencias, rangos, combinaciones de élite, tipos sin clasificar. |
| `overhaul rules <id>` / `overhaul here` | Reglas de una variante / qué podría aparecer donde estoy y por qué no. |
| `overhaul elite <entidad> <mod…>` | Pone o quita modificadores a la criatura mirada. |
| `overhaul boss start|stop|phase` | Control de encuentros para probar. |
| `overhaul event start|stop <id>` | Etiquetas de evento. |
| `perf` | Rendimiento (§4.9). |
| `bestiary [jugador]` | Abre el bestiario (de otro jugador para soporte). |
| `debug ai <entidad>` | Muestra comportamientos, objetivo y por qué. |

### 4.17 API y coordinación

- Firmas actuales de `MobsPlugin`, `MobManager`, `MobEngine.spawnMob`, `MobDefinition` y los eventos **no
  cambian**. Lo nuevo es aditivo: `MobsOverhaul.get()` con `variantOf(entity)`, `spawnVariant(id, location)`,
  `contextTags()`, `registerTrait`, `registerAction` e `installContent(plugin)` (copia las criaturas que trae el jar de
  otro plugin), y eventos `MobVariantApplyEvent` (cancelable) y `MobBestiaryDiscoverEvent`.
- Traders (otra sesión) usa los NPC de Mobs: no se toca `ARMED_MERCHANT` ni nada que use. Si Traders necesita algo
  nuevo, se añade a esta API.

---

## 5. Fases

| Fase | Entrega | Versión |
|---|---|---|
| 1 | Esta auditoría y diseño | — |
| 2 | Arreglos M01–M07; `MobVariantRegistry`, `vanilla-entities.yml`, capa de variantes, `SpawnRuleEngine` (sustitución en sitio, extra colgado de spawns, topes, protecciones), `performance.yml`, `overhaul validate/rules/here/perf`, catálogo §6 | 1.2.0 |
| 3 | Los 15 creepers con respaldo vanilla, `behaviors/` de explosiones, tablas de botín de creeper, bestiario mínimo (clave `variant.<id>`) | 1.2.0 |
| 4 | Resto de familias hostiles de la tabla, después el resto de vanilla | 1.2.x |
| 5 | Fauna (con interruptores apagados) y criaturas originales (`species/`) | 1.3.0 |
| 6 | Élites y mutantes; `MobDifficultyService` | 1.3.x |
| 7 | Jefes y minijefes; Magic con lanzador criatura; puente con Dungeons | 1.4.0 |
| 8 | Bestiario completo y materiales/recetas | 1.4.x |
| 9 | Modelos e integraciones (Bedrock documentado) | 1.5.0 |
| 10 | Balance y rendimiento con jugadores reales | — |

Fases 2 y 3 se pueden hacer seguidas en una sola entrega (1.2.0): la 2 sin la 3 no tiene contenido visible.
Cada fase siguiente lleva su propia spec corta antes del plan.

### 5.1 Pruebas (fases 2 y 3)

- **Unitarias**: parser de variantes y de `vanilla-entities.yml`; evaluación de condiciones en orden; elección por
  peso; topes; conversión `replace-chance`/`replacement_chance`; herencia en conversiones; validador;
  multiplicadores de fase (M01); que un esqueleto propio no muerda (M02).
- **Banco Paper 26.1.2 con bots** (como en Combat y Dungeons): sustitución en cada bioma; que la entidad es la
  misma (UUID) y no lleva nombre; desaparición al alejarse; topes por chunk; recarga de chunk y reinicio
  (persistencia); cada explosión; región protegida sin bloques rotos ni bloques temporales; creeper cargado; gato
  que los ahuyenta; spawner sin variantes; `overhaul here` y `perf`.
- **Cliente de Sack (26.3)**: ver y matar cada creeper; barra de vida; bestiario.
- **Bedrock**: solo en la fase 9 (modelos); antes, comprobar que la jugabilidad es igual por Geyser en el banco.
- Granjas: granja de creepers de techo oscuro vanilla sigue funcionando y no da botín de élite.

---

## 6. Catálogo de criaturas y variantes

Vive en `docs/mobs/catalogo.md` (se crea en la fase 2) y lo actualiza `/mobadmin variants`. Columnas: id, familia,
capa (variante/especie/élite/mutante/jefe), fase, estado (`diseño`, `código`, `banco OK`, `cliente OK`,
`modelo`, `publicado`), notas. Arranca con los 15 creepers en `diseño`.

---

## 7. Llamadas mías (para revisar)

1. Enfoque **C** (capa de variantes sobre la entidad vanilla + motor actual para mutantes y jefes).
2. Variantes **sin nombre**; se ven en la barra de vida y el bestiario.
3. Sustituir = transformar la misma entidad, no cancelar y recrear.
4. Aparición extra colgada de los spawns naturales, sin tareas.
5. Overhaul dentro del jar de Mobs (1.2.0), no un producto aparte; en una actualización viene sin reemplazar
   vanilla hasta que el admin lo active.
6. Creepers del Nether y del End como aparición extra activada con topes bajos; campos de champiñones apagado.
7. Dificultad: mediana del grupo, fijada al aparecer, factor entre 0,75 y 2,5.
8. Élites: 2 modificadores (3 en galáctico), inmunidad máxima 80 %.
9. Materiales como ítems de Items; recetas de Cooking y Artifacts aparcadas hasta que existan.
10. Fauna: todo cambio de mecánica apagado por defecto; los animales de Ranching con dueño, intocables.
11. Nombres de variantes en español en `lang/` (es/en/pt), ids en inglés.

## 8. Decisiones de Sack (2026-12-13)

1. **El overhaul va dentro del jar de RPGRoll-Mobs** (1.2.0 en adelante), sin producto aparte.
2. **Cooking y Artifacts se harán después.** Sus recetas quedan escritas en `loot-tables/_recipes-pending/` y se
   activan cuando existan esos módulos.
3. **Se toca Magic** en la fase 7 para que una criatura pueda lanzar hechizos
   (`MagicAPI.cast(spellId, LivingEntity caster, LivingEntity target)`).
