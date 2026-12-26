# Crear criaturas en RPGRoll-Mobs

Todo el contenido son archivos de `plugins/RPGRoll-Mobs/`. Para añadir un creeper, un zombi, un esqueleto, una araña o
una vaca no hace falta tocar código: se crea un archivo y se usa `/mobadmin reload`.

| Carpeta | Qué define |
|---|---|
| `variants/` | Variantes de criaturas vanilla: dónde salen, vida, rasgos, habilidades, modelo y botín |
| `traits/` | Rasgos pasivos: inmunidades, efectos, esconderse, saltar, curarse, reflejar proyectiles… |
| `behaviors/` | Habilidades reutilizables: disparador, probabilidad, espera y acciones |
| `loot-tables/` | Tablas de botín |
| `spawn-rules/` | Apariciones extra en biomas donde la criatura vanilla no sale |
| `models/` | Modelos `.bbmodel` de Blockbench, para FreeMinecraftModels |

- Se leen también las subcarpetas (`variants/zombie/`, `variants/esqueletos/nieve/`…). El nombre del archivo da igual;
  cuenta su `id`.
- Los archivos que empiezan por `_` no se cargan: son plantillas.
- Al actualizar el plugin, lo que hayas editado no se pisa; la versión nueva queda en `.rpgroll/actualizaciones/`.
- `/mobadmin overhaul validate` dice qué está mal escrito: rasgos, habilidades, tablas, biomas, bloques, efectos,
  partículas y estadísticas que no existen.

## Una variante nueva

1. Copia `variants/_plantilla_zombi.yml` (o `_plantilla_esqueleto.yml`, `_plantilla_camuflado.yml` si embosca, o `_plantilla_animal.yml` para un animal) a, por ejemplo, `variants/zombie/mi_zombi.yml`.
2. Cambia `id`, `entity` y lo que quieras. Solo `id` y `entity` son obligatorios.
3. `/mobadmin reload`, `/mobadmin overhaul validate` y `/mobadmin spawn mi_zombi`.

`entity` es cualquier criatura con `support: variants` en `vanilla-entities.yml`.

`stats` acepta cualquier atributo de Minecraft por su nombre (`max_health`, `attack_damage`, `jump_strength`,
`step_height`, `safe_fall_distance`…) con su valor final, y con `_multiplier` detrás para multiplicar el vanilla
(`movement_speed_multiplier: 1.1`). `health`, `damage` y `movement` son nombres cortos. En las que explotan,
`explosion_radius` multiplica el radio (máximo 1) y `block_damage: 0` evita que rompan bloques.

En las criaturas de `mobs/`, `stats.speed` va en centésimas de la velocidad del juego, no en porcentaje: un zombi es 23, un
esqueleto 25, una araña 30 y un piglin bruto 35. Con 100 corre a unos 15 bloques por segundo y no hay quien escape.

`conditions` acepta `worlds`, `environments`, `biomes` (con `#` para etiquetas), `structures`, `regions`, `tags`,
`not-tags`, `min-y`, `max-y`, `min-temperature`, `max-temperature`, `hour`, `moon-phases`, `weather`, `difficulties`,
`sees-sky`, `nearby-blocks`, `min-player-level` y `max-player-level`.

El bioma vale también bajo tierra. Para que una criatura de superficie no salga en las cuevas de su bioma, pide algo que
solo haya arriba: `nearby-blocks: [GRASS_BLOCK, PODZOL]` mira los bloques a 2 de distancia o menos. Para una de cueva,
`sees-sky: false` y la altura.

## Un animal

Vacas, ovejas, gallinas y demás criaturas pacíficas siguen las mismas reglas, con cuatro diferencias:

- `config.yml` → `overhaul.fauna` manda sobre ellas: `replace` (si aparecen), `stats`, `skills` y `food`. Las tres últimas
  vienen en `false`: hasta que las enciendas, una vaca con variante solo cambia de aspecto y de botín.
- Tienen sus propios topes en `performance.yml` → `fauna`, para no quitarle sitio a los hostiles.
- `inherit: false` hace que sus crías salgan vanilla. Sin ponerlo, cada cría sale como uno de sus padres, al azar. Las que
  nacen de un huevo (tortugas, ranas) no heredan.
- `food: [APPLE]` cambia con qué se crían (con `overhaul.fauna.food: true`).

Los animales de RPGRoll-Ranching nunca reciben variante (`vanilla-entities.yml` → `protect-ranching`).

`spawn.roll: herd`, lo normal en un animal, hace la tirada una vez por zona fija de 2×2 chunks: lo que nace en ella sale
de la misma variante, o vanilla. Con `each`, lo normal en los hostiles, cada uno tira por su cuenta. Un animal
atado a un sitio pequeño (`nearby-blocks`, como la geoda) va con `each`: la zona siempre saca lo mismo.

Con modelo se ordeñan, esquilan, tiñen, crían, atan, nombran, ensillan y montan como siempre. Los caballos, burros, llamas,
camellos y nautilos, no: con modelo no se pueden montar ni abrir.

- `model.wool-bones: [wool]` dice qué huesos del modelo de una oveja toman el color de su lana. Dibuja la lana clara: el
  tinte la multiplica.
- `model.baby-scale: 0.5` es el tamaño del modelo de la cría sobre el del adulto. Vale también para los hostiles con crías
  (piglin, hoglin, ahogado, zombi).
- La silla que se ve es la vanilla: deja el lomo del modelo a la altura del animal vanilla.

## Una criatura propia

Con `original: true` la variante deja de ser una versión de su `entity`: solo toma su IA. `variants/_plantilla_original.yml`
trae un ejemplo completo, con su regla de aparición.

- **No sustituye a nadie.** Sale solo por una regla de `spawn-rules/`, con `/mobadmin spawn` o desde otro plugin. `stats`,
  `skills` y `traits` funcionan siempre: `overhaul.fauna` no manda sobre ella. `overhaul.originals: false` apaga sus reglas.
- **Sin su modelo no aparece**, y si FreeMinecraftModels no está, tampoco.
- **No se guarda.** Se va al descargarse su zona, salvo que le pongas nombre, la ates o haya recogido un objeto.
- **No es su base.** Ni se ordeña, ni se cría, ni se doma, ni se monta; la correa y la etiqueta sí valen. No suelta el botín
  de su base, aunque no tenga `loot-table`; lo que haya recogido del suelo, sí.
- Tiene sus propios topes en `performance.yml` → `originals`.
- **Respeta lo ajeno.** Si su base caza (un lobo, por ejemplo), no elige presas con nombre, atadas o de RPGRoll-Ranching.
  Con `forbid: [TARGET_NON_PLAYERS]` no caza nada.
- El tamaño va en `stats.scale`, y el modelo lo sigue: dibújalo a la escala de su base.

| Clave | Qué hace |
|---|---|
| `remove-goals` | Lo que su base haría y ella no: `[tempt, breed, follow_mob]`. Los nombres son los de `VanillaGoal` de Paper |
| `last-goals` | Lo que solo hace si no tiene otra cosa: con `[random_swimming]` un delfín deja de pasear para morder |
| `sounds` | `ambient`, `hurt`, `death`, `every` (segundos, de media), `volume` y `pitch`. Su base calla. Vale en cualquier variante |

En su regla de `spawn-rules/`:

| Clave | Qué hace | Por defecto |
|---|---|---|
| `chance` | Probabilidad, de 0 a 1, por cada aparición natural de ese mundo | obligatorio |
| `place` | Dónde nace: `SURFACE` (en el suelo, a cielo abierto o bajo las hojas), `CAVE` (con techo), `WATER` (bajo el agua) o `AIR`. El bioma y las `conditions` de la variante se miran ahí | al lado de la aparición vanilla |
| `group` | Cuántas nacen juntas: `3` o `[2, 4]` | 1 |
| `radius` | Hasta qué distancia de la aparición vanilla busca sitio | 16 |
| `min-player-distance` | A menos bloques de un jugador no nace | 24 con `place`, 0 sin él |

En `SURFACE`, `nearby-blocks: [GRASS_BLOCK]` en la variante evita que nazca en un tejado.

## Un rasgo nuevo

Un archivo en `traits/`. Todo menos `id` es opcional y se combina:

```yaml
id: mi_rasgo
immune-to: [FALL, FIRE]          # causas de daño de Bukkit (DamageCause)
effects: [RESISTANCE]            # efectos permanentes sin partículas
silent: true                     # no hace ruido
reflect-projectiles: 0.2         # devuelve el 20 % del daño de los proyectiles
blink: {min-distance: 4, max-distance: 8, particle: PORTAL}   # se teletransporta al recibir uno
leap: {height: 0.62, push: 0.3}  # salta obstáculos al perseguir
hide:                            # escondido mientras no tiene objetivo
  on-blocks: ["#minecraft:sand", GRAVEL]
  animation: burrow              # animación del modelo mientras está escondido
  particle: FALLING_DUST
  particle-block: SAND
regen: {tag: corrupted, health-per-second: 1}   # sin "tag", se cura en cualquier sitio
trail: {particle: SPORE_BLOSSOM_AIR, count: 4}  # partículas al moverse
flee: {distance: 10, sneaking-distance: 4, speed: 1.4, up: 0}   # huye del jugador; "up", bloques que sube (aves)
alarm: {distance: 16, every-seconds: 6, sound: block.note_block.bell}   # suena si hay un hostil cerca
fuse-sound: {sound: entity.creeper.primed, volume: 1, pitch: 0.6, last-ticks: 20}   # solo creepers
```

Se usa con `traits: [mi_rasgo]` en la variante.

## Esconderse y emboscar

`hide:` se escribe en un rasgo y vale para todas las variantes que lo citen. Una variante puede llevar su propio `hide:`,
que **solo cambia las claves que escribe**. `traits/ambush.yml` trae todas las claves explicadas. Las principales:

| Clave | Qué hace | Si falta |
|---|---|---|
| `on-blocks` | Suelos donde se esconde; `[ANY]` es cualquiera sólido | no se esconde |
| `in-water` | Solo en el fondo del agua | `false` |
| `disguise` | Bloques con los que se tapa, de abajo arriba: `[BIRCH_LOG, BIRCH_LOG]`, `["snow[layers=3]"]`. Necesita `reveal` | no se tapa |
| `replace` | Se mete en bloques que ya estaban, como el tronco de un árbol. Necesita `reveal` | no |
| `needs-model` | Sin modelo no se esconde | `false` |
| `still` | Se queda quieta y sin sentidos. Necesita `reveal` | `false` |
| `burns-in-day` | Arde al sol escondida | `true` |
| `align-to-block` | Se centra en el bloque y mira a un punto cardinal | `false` |
| `particle…` | La pista: partícula, bloque, cantidad, cada cuánto, a qué distancia, altura y anchura (`particle-spread`) | sin pista |
| `reveal` | Cómo sale: `distance`, `sneaking-distance`, `line-of-sight`, `on-damage`, `on-click`, `attack`, `animation` | sale al fijar objetivo |
| `return-after` | Segundos sin objetivo para volver a esconderse; `0` = nunca | `10` |
| `settle-seconds` | Al aparecer no busca presa durante este rato, para que le dé tiempo a esconderse | `0` |

Los bloques de `disguise` son los del juego, dibujados solo mientras está escondida: cada jugador los ve con su paquete de
texturas y no se pueden romper ni chocan. Usa los que no cambian de color con el bioma (la hierba y las hojas de roble
saldrían con el color por defecto). Si empujan a la criatura fuera de su bloque, sale.

El disfraz tiene que taparla entera. A las arañas y a los endermans les brillan los ojos aunque sean invisibles: a su altura
pon un bloque lleno. Una araña normal no cabe en un bloque; con `stats: {scale: 0.7}` sí, y con `0.6` cabe en un cofre.

Si se mete en un árbol de ramas bajas, como el abeto, las hojas le tapan la vista y no sale al acercarse: pon
`reveal: {line-of-sight: false}`.

Con `replace` busca cerca una columna de esos bloques y ocupa su sitio. Mientras espera no toca nada: el árbol está entero y
se puede talar, lo que la despierta. Al salir, ese trozo desaparece y vuelve a los pocos segundos. Si no hay ninguna que
valga, usa `disguise`.

| Clave de `replace` | Qué hace | Por defecto |
|---|---|---|
| `blocks` | De qué bloques: nombres o etiquetas (`"#minecraft:logs"`) | obligatorio |
| `height` | Cuántos, uno sobre otro. Que tape a la criatura entera | 1 |
| `radius` | Hasta qué distancia busca (máximo 12) | 6 |
| `topped-by` | En qué acaba la columna. Con hojas solo valen árboles, no los pilares de una casa | en lo que sea |
| `seconds` | Lo que tarda en volver | 10 |

Debajo de la columna tiene que haber un bloque de `on-blocks`. La criatura con `replace` no se asfixia. No lo hace en los terrenos de
GriefPrevention ni en las regiones de WorldGuard (`respect-land` de `performance.yml`; si tu archivo es de una versión anterior, la clave no está: se respetan los dos, y para
cambiarlo la escribes tú), ni con `mob_griefing` en `false`; no coge nada
que guarde objetos (cofres, colmenas), espera a que no haya nadie en el hueco para devolver los bloques y no pisa lo que un
jugador construya ahí. Al apagar el servidor los devuelve todos; si se cae de golpe en esos segundos, el hueco se queda.

Lo que pasa al salir y al esconderse son habilidades con los disparadores `REVEAL` y `HIDE`:

```yaml
skills:
  - id: salida
    trigger: REVEAL
    actions:
      - {type: SOUND, sound: BLOCK_MOSS_BREAK}
      - {type: PARTICLE, particle: BLOCK, particle-block: MOSS_BLOCK, count: 30}
      - {type: LEAP, strength: 1.0, vertical: 0.4}   # salta hacia quien la despertó
```

Nunca se queda congelada: al descargarse su zona o apagarse el plugin despierta, y en disco se guarda despierta.

## Lo que tiene prohibido

`forbid:` va en el rasgo, en la variante o en los dos (se suman). `allow:` en la variante quita una heredada.

| Valor | Qué impide |
|---|---|
| `BABY`, `RIDER` | Que la variante le toque a una cría, o a quien monta o lleva jinete |
| `PICK_UP_ITEMS`, `PICK_UP_BLOCKS` | Recoger objetos del suelo, llevarse bloques (enderman) |
| `BREAK_DOORS` | Romper puertas |
| `BURN_IN_DAY` | Arder al sol, escondida o no |
| `TRANSFORM` | Convertirse en otra criatura (zombi en ahogado, esqueleto en glacial) |
| `TELEPORT` | Teletransportarse |
| `TARGET_NON_PLAYERS` | Atacar a aldeanos, gólems y demás |

Qué criaturas no se tocan nunca está en `vanilla-entities.yml` (`protect: [TAMED, NAMED]`), y los límites generales, en
`performance.yml`.

Una criatura de `mobs/` (no una variante) no se convierte en otra vanilla: un zombi propio no se ahoga ni un esqueleto
propio se congela. Para permitirlo, en su archivo:

```yaml
custom-data:
  can-transform: true   # al convertirse deja de ser de RPGRoll: pierde su botín y su barra
```

## Cuándo salta una habilidad

`SHOOT` vale para el arco y para todo lo que la criatura lanza (bola de fuego, bala de shulker, tridente, poción); `CAST`,
para los hechizos del invocador; `ATTACK`, para el golpe, también el de un proyectil o el de los colmillos. Los demás:
`SPAWN`, `DEATH`, `DAMAGED`, `PLAYER_ENTER_RANGE`, `PERIODIC`, `EXPLODE`, `HIDE` y `REVEAL`.

Quien dispara está lejos de su presa, y las acciones de área (`POTION_AREA`, `PUSH_AREA`…) se miden desde la criatura. Para
la presa hay dos: `POTION` (`effect`, `duration`, `amplifier`) le pone el efecto esté donde esté, y `EFFECT_CLOUD` con
`at: target` deja la nube a sus pies.

## Las que nacen con una estructura

Los shulkers, los illagers de las mansiones o los piglins de los bastiones no aparecen: ya están en el terreno al
generarse. Les toca variante con `reasons: [CHUNK_GEN]`, una sola vez y solo en terreno nuevo.

## Un jefe

Un jefe es un archivo de `mobs/` con `attacks:`: golpes que se ven venir. Se clava en el sitio, dibuja la zona con
partículas y, al acabar el aviso, alcanza a los jugadores que sigan dentro. `mobs/bosses/forest_guardian.yml` es el ejemplo.

```yaml
attacks:
  every: 4s              # descanso entre ataques
  list:
    pisoton:
      weight: 10         # cuánto toca; 0 = solo si una fase se lo da
      cooldown: 7s
      range: 0-5         # a qué distancia del objetivo lo usa
      shape: CIRCLE      # CIRCLE, CONE (angle), LINE (width), RING (inner) o MARKS (una marca bajo cada
                         # jugador hasta max-marks, y scatter: N añade N sueltas alrededor del objetivo)
      at: SELF           # TARGET: alrededor del objetivo
      size: 5
      warn: 1.3s         # el aviso; nunca menos de 0,6 s
      lead: 0            # de 0 a 1: cuánto se adelanta a quien se mueve (con at: TARGET, LINE, CONE y MARKS)
      particle: WAX_ON   # las que piden datos (DUST, BLOCK) no se dibujan
      sound: entity.ravager.roar
      animation: pisoton
      start: []          # acciones al empezar el aviso
      hit: [{type: DAMAGE, amount: 14}, {type: PUSH, strength: 1.1}]   # a cada alcanzado
      end: []            # una vez, al acabar
phases:
  - id: furioso
    health-threshold-percent: 50
    invulnerable: 1.5s   # mientras cambia de fase
    attacks: {every: 2.6s, pisoton: 20}   # otro descanso y otros pesos
```

Dale al menos un ataque `MARKS` o `at: TARGET` con `range` de 12 o más: es lo que llega a quien se sube a una torre. La
animación de cada ataque dura el aviso y un poco más para volver, con el golpe justo cuando acaba el aviso.

Para que salte de verdad: `at: TARGET` y `start: [{type: LEAP, to: target, ticks: 22}]`, con un aviso de unos ticks más. Cae
donde estaba el objetivo al empezar.

Para que elija bien, cada ataque puede llevar `when:` (por cuánto se multiplica su peso en cada situación) y `then:` (el que
encadena, si la fase tiene `combo:`):

```yaml
    pisoton:
      when: {crowd: 3, still: 2, behind: 0}   # 0 = así no lo usa nunca
      then: raices
phases:
  - id: furioso
    combo: 0.35          # probabilidad de encadenar; el segundo avisa con todo su tiempo y no hay tercero
    combo-rest: 0.6s
```

Situaciones: `crowd` (dos o más al alcance), `alone`, `close` (hasta 4 bloques), `far` (desde 8), `still` (dos segundos
quieto), `healing` (come o bebe), `shield`, `behind` (a la espalda del jefe), `weak` (30 % de vida o menos), `kiting`
(seis segundos a 8 bloques o más) y `unreachable`
(subido a algo: los que salen del jefe no se usan contra él, salvo que lo escribas). Sin `when`, cuenta la forma: CIRCLE y RING prefieren `crowd`; LINE, `far`; CONE, `close`; MARKS, `unreachable`.

Con `lead: 1` apunta a donde estará el objetivo al acabar el aviso si sigue igual, como mucho a 4 bloques de donde está:
cambiar de dirección lo esquiva. Entre 0,4 y 0,8 obliga a moverse sin acertar siempre.

Un jefe aprende dentro de cada fase: el ataque que falla sale menos y el que acierta, un poco más. Y si te curas en la segunda
mitad de su descanso y tiene listo un ataque con `healing` mayor que 1, lo lanza ya, una vez cada 8 segundos como mucho.

`shape: SAFE` va al revés: dibuja un refugio de radio `size` cerca de cada jugador (y `scatter` más) y alcanza a quien quede
fuera. Avisa 2 segundos como mínimo y no sale si a alguien no se le encuentra sitio.

Un ataque con `weight: 0` que en `then` nombra a otro con `weight: 0` alarga la cadena: `frenzy`, `frenzy_2` y `frenzy_3` de
`corrupted_beast.yml` son tres golpes seguidos. En los demás casos una cadena es de dos.

Una fase también puede cambiar el cuerpo: `model: <id>` pone otro modelo y `drop-parts: [id]` suelta para siempre esas partes.

Tres acciones más, para `start`, `hit`, `end`, `skills` o `triggers`:

- `{type: BURROW, duration: 1.6s}`: se hunde y sale en la marca. Con `at: TARGET`; validate avisa por encima de 5 s.
- `{type: GRAB, duration: 3s, damage: 15, release-percent: 4}`: sostiene a uno y reparte ese daño por segundos. Lo suelta antes
  si pierde ese tanto por ciento de su vida.
- `{type: DIVE, in: 1.2s}`: baja en picado y llega en ese tiempo. `{type: FLY}`: despega sin esperar. Solo con `flight:`.

## Un jefe que vuela

```yaml
flight:
  height: 7        # bloques sobre el suelo
  speed: 0.5       # bloques por tick
  air: 10s         # cuánto aguanta arriba
  ground: 14s      # cuánto está abajo antes de volver a subir: que sea más que air
  knock-down: 6    # perder un 6 % de su vida volando lo tira; 0 = no se le puede tirar
  stunned: 4s      # lo que tarda en levantarse
```

Cada ataque dice en `while:` desde dónde se usa: `GROUND` (si no se escribe), `AIR` o `ANY`. Necesita al menos uno `AIR` o
`ANY`, o arriba no haría nada. Las marcas se dibujan siempre en el suelo. Sin 4 bloques libres encima no despega: en su altar,
sube `arena.min-open-height`. Disparadores: `TAKE_OFF` y `KNOCKED_DOWN`. Ejemplo: `mobs/bosses/elemental_dragon.yml`.

## Un jefe por partes

```yaml
parts:
  body:
    model: rpgroll_abyssal_serpent_body
    follow: CHAIN    # va por donde pasó la cabeza; el orden del archivo es el de la cadena
    count: 4
    spacing: 1.5     # bloques hasta la anterior
    damage: 0.7      # qué parte del golpe le llega al jefe
    scale: 1.3
  crystals:
    model: rpgroll_crystal_golem_crystal
    follow: FIXED    # clavada al cuerpo, una por punto
    at: [[0.9, 2.2, 0], [-0.9, 2.2, 0]]   # a su izquierda, arriba y delante, en bloques
    damage: 0.3
    health: 60       # se rompe; sin health, no
    armor: true      # mientras quede una entera, el jefe recibe un 80 % menos
    respawn: 40s     # desde que cae la última
```

Doce partes como mucho. Un barrido o una explosión que alcance a varias cuenta una vez. Disparadores: `PART_BROKEN` y `EXPOSED`
(cayó la última con `armor`). Las partes no se guardan en el mundo: se van con su jefe. Ejemplos: `abyssal_serpent.yml` y
`crystal_golem.yml` en `mobs/bosses/`.

## Lanzar un hechizo

Con RPGRoll-Magic 1.1.14 o posterior, una criatura puede lanzar cualquier hechizo de `spells/`:

```yaml
    lanza:
      shape: LINE        # la marca avisa; el hechizo sale hacia ella
      size: 22           # que cubra lo que alcanza el hechizo: validate avisa si se queda corta
      width: 2.4
      warn: 1.1s
      end:
        - {type: CAST_SPELL, spell: ice_spear, from: SELF, power: 1}
```

- `spell`: el id del hechizo. `from: SELF` sale de la criatura; `from: AT`, en la marca (en `MARKS`, uno en cada una).
  `power` multiplica su daño, y la dificultad también cuenta.
- Sin Magic, o si el hechizo no existe, ese ataque no entra en el sorteo y la pelea sigue. No dejes a un jefe solo con hechizos.
- Vale también en `skills:` y `triggers:` de cualquier criatura, no solo de un jefe. Ahí apunta a donde está su objetivo:

```yaml
skills:
  - id: escarcha
    trigger: ATTACK
    cooldown: 8s
    chance: 20
    actions:
      - {type: CAST_SPELL, spell: ice_spear}
```

Qué hace cada componente del hechizo cuando lo lanza una criatura:

| Componente | Lanzado por una criatura |
|---|---|
| `PROJECTILE`, `DAMAGE_*`, `PUSH`, `PULL` | Solo a jugadores en supervivencia o aventura; en un altar, solo a los que pelean. El proyectil atraviesa a los demás seres |
| `APPLY_EFFECT`, `REMOVE_EFFECT`, `HEAL` | Igual. Con `target: self`, a la criatura |
| `DASH`, `LEAP`, `TELEPORT` | Mueven a la criatura |
| `IGNITE` | Prende a los jugadores alcanzados, nunca el suelo |
| `PARTICLE`, `SOUND`, `ORBIT`, `DELAY` | Igual que para un jugador |
| `VISUAL` | Se omite si el efecto tiene pasos pegados al lanzador. Evita los que envuelven al objetivo: le tapan la vista |
| `BREAK_BLOCK`, `PLACE_BLOCK`, `FREEZE_WATER`, `COMMAND`, `SUMMON`, `MESSAGE` | No hacen nada |

No gasta maná ni espera, y si la criatura muere con el hechizo en el aire, se corta.

## Cómo pelea (IA)

`ai/` tiene una forma de pelear por archivo. `ai/brute.yml` explica cada número. Para una nueva, copia uno con otro `id`.

| Para | Perfiles |
|---|---|
| Criaturas | `brute`, `archer`, `pack`, `assassin`, `coward`, `stalker`, `beast` (embiste), `berserk` (no espera turno), `bodyguard` (protege a los suyos), `flyer`, `slime` |
| Jefes | `boss`, `duelist` (gira cerca y entra), `warlord` (media distancia), `dragon` (como `warlord`, más lejos y entra menos), `commander` (algo más cerca, entra cada poco), `skirmisher` (pega y se aparta), `juggernaut` (no para de avanzar), `predator` (a por el herido) |

- En una criatura de `mobs/`: `ai: {profile: pack}`. En una variante: `ai-profile: pack`. `none` la deja con la IA del juego.
- En una élite: `ai-profile` en su archivo de `elites/`, y manda sobre el de la variante. No cambia a tiradores ni creepers.
- Si nadie lo escribe, manda la lista por tipo de `ai/_rules.yml`; una criatura de `mobs/` con barra de jefe lleva `boss`.
- `aggro-range`, `move-speed` y `flee-health-percent` (con `FLEE` en `goals`) de la criatura mandan sobre su perfil.
- También la llevan las criaturas vanilla que sacan otros plugins. Las naturales sin variante y las de generadores, no,
  salvo que lo enciendas en `ai/_rules.yml`.
- Slimes, cubos de magma, blazes, ghasts, fantasmas y vex se mueven solos: su perfil elige a quién atacan y si esquivan.
- Un piglin, piglin bruto, hoglin o zoglin solo lleva perfil si es de `mobs/`. Wardens, breezes, shulkers y guardianes, nunca.
- Tres claves para que huir no sea correr en línea recta. Sin escribirlas, no lo hacen:
  - `senses.track: true`: si te pierde, sigue en la dirección en la que huías. Si te pierden varias, cada una mira hacia un
    lado. Lo que hagas sin que te vea no lo sabe: doblar otra esquina la despista.
  - `move.intercept: 0.8`: si corres de lado, va a donde estarás. De 0 (a donde estás) a 1. Cambiar de dirección la engaña.
  - `group.surround: true`: si ya te atacan dos por su lado, entra por otro.
  - `group.surround-speed: 1.6`: cuánto corre de más mientras va a ese lado. Con 1 va a su paso y no te adelanta si los golpes te empujan hacia atrás.

  De fábrica las llevan `brute` (las tres), `pack`, `assassin` y `beast` (sin rodear), `coward` (sin cortar el paso), y
  `bodyguard`, `archer`, `berserk` y `stalker` (solo el rastro). Los perfiles de jefe, ninguna.
- `move.dodge: 5s` hace que salte a un lado cuando le apuntan con un arco, y que no repita en 5 segundos.
- En una mazmorra de RPGRoll-Dungeons, las criaturas de una sala saben dónde está cada vivo del grupo y no hacen caso de nadie
  más. Las de una ruina natural la defienden y se vuelven si las alejas.

Al actualizar, los archivos de fábrica que no editaste se ponen al día solos. Los que editaste no se tocan: su versión nueva
queda en `.rpgroll/actualizaciones/`, para que la compares y copies `ai-profile`, `ai.profile`, `lead` o las tres claves de arriba.

`/mobadmin ai` dice qué está haciendo cada criatura a 32 bloques. Se apaga toda con `overhaul.ai: false`.

## Un altar

Un archivo de `encounters/` dice con qué bloques, ofrenda, bioma y hora se llama a un jefe, y cómo es su arena.
`encounters/forest_guardian.yml` lleva todas las claves explicadas. Dos altares con los mismos bloques tienen que ir en biomas
distintos. El centro puede ser un cofre o un barril: sin la ofrenda en la mano se abre como siempre. Los jugadores los ven en `/altares`. `/mobadmin encounter start <id>` empieza la pelea donde estás, sin altar ni
ofrenda; `list` y `stop` las enseñan y las cortan. Se apagan todos con `overhaul.bosses: false`.

`/mobadmin overhaul validate` avisa de lo que falte o esté mal escrito.

## Un modelo

1. Guarda el `.bbmodel` en `models/` y pon su nombre, sin extensión, en `model.id` de la variante.
2. `/mobadmin reload` lo copia a FreeMinecraftModels. Después, `/fmm reload`. Si el paquete de recursos lo sirve
   SackResourcePack, falta `srp publish`.

Si una parte tiene que brillar de noche (ojos, luciérnagas, brasas), pon `light_emission` (0 a 15) en ese cubo del
`.bbmodel`. Hace falta FreeMinecraftModels 2.14 o posterior; la 2.12 lo ignora y esa parte se ve con la luz del sitio.

Los nombres de hueso, la caja `hitbox` y los límites son los de FreeMinecraftModels. Animaciones que se usan solas:
`idle`, `walk`, `attack` (al golpear, al disparar el arco y cuando acierta otro proyectil), `death` y, en los creepers,
`fuse` (1,5 s, la mecha). La de una oveja necesita además `sheared`: un bucle con la lana a escala 0,01. La de un
armadillo, `rolled`: el bucle que se ve mientras está asustado. Un murciélago solo está quieto cuando cuelga, así que su
`idle` es el modelo cabeza abajo, con la cabeza en un hueso sin `h_`: los `h_` siguen la mirada y no dan la vuelta. Un rasgo puede pedir otra (`burrow`), y una habilidad también, con la acción `ANIMATION`.

FreeMinecraftModels ilumina cada hueso según el bloque donde está su pivote: en una animación que hunde el modelo en el
suelo, lo que asoma debe ser un hueso aparte con el pivote por encima del suelo, o se verá negro.

Cambiar `model.id` no cambia el modelo de las criaturas que ya estaban vivas.

Sin FreeMinecraftModels, o con más de `max-modeled-near-player` modelos cerca de un jugador (`performance.yml`), se ve la
criatura vanilla con la partícula `fallback-particle`.

Con el modelo puesto no se ve lo que la criatura lleve en la mano ni puesto: flotaría sobre él. Lo sigue usando y lo
suelta igual. `model.hide-equipment: false` lo deja a la vista. Los ojos de arañas y endermans no se pueden ocultar: el
modelo tiene que taparlos, también escondido.

Si una animación se llama de otra forma en tu archivo: `model.animations: {attack: golpe, fuse: mecha}`.

Una criatura que embosca necesita `hide` (en bucle, encogida a escala 0,01 para caber dentro de su `disguise`) y `reveal`
(0,6 s, creciendo). Desde FreeMinecraftModels 2.14 esas animaciones van encima de `idle` y `walk`, multiplicando escalas: lo
que `idle` encoge no lo agranda `hide`, salvo con la opción **Override** de Blockbench.

El modelo crece y encoge con el atributo `scale`: con `stats: {scale: 0.7}` se ve a 0,7 de como lo dibujaste. El tamaño
aleatorio y las rarezas no tocan el de una variante con modelo, salvo con `random-size.rpgroll-modeled: true`.

El de un slime o un cubo de magma se dibuja al tamaño 2 (un bloque): el plugin lo agranda o encoge con el de la criatura.
El de un animal se dibuja adulto y se ve a la mitad mientras es cría.
Un shulker se pega a paredes y techos y su modelo no se da la vuelta: hazlo igual por arriba que por abajo.

Los modelos del plugin se generan con `tools/mobs/creepers.py`, `tools/mobs/camuflaje.py`, `tools/mobs/familias.py`,
`tools/mobs/fauna.py`, `tools/mobs/originales.py` y `tools/mobs/jefes.py`. El fondo de `/altares`, con `tools/mobs/menus.py`.

## Desde otro plugin

Con `depend: [RPGRoll-Mobs]` en tu `plugin.yml`:

```java
@Override
public void onLoad() {
    // Copia variants/, traits/, behaviors/, loot-tables/, spawn-rules/, encounters/ y models/ de tu jar.
    MobsOverhaul.installContent(this);
}

@Override
public void onEnable() {
    // Rasgo en código: se cita en traits: como los demás.
    MobsOverhaul.get().registerTrait("espinas", new TraitReactions() {
        @Override
        public void onDamaged(LivingEntity victim, VariantDefinition variant, EntityDamageEvent event) {
            if (event instanceof EntityDamageByEntityEvent hit && hit.getDamager() instanceof Player player) {
                player.setFireTicks(40);
            }
        }
    });
    // Acción en código: se usa en behaviors/ con "type: LLUVIA_DE_LANA".
    MobsOverhaul.get().registerAction("LLUVIA_DE_LANA", (action, context) ->
            context.mob().getWorld().dropItem(context.mob().getLocation(), new ItemStack(Material.WHITE_WOOL)));
}
```

Para traducir el nombre de una variante: `overhaul.variant.<id>.name` en los archivos de `lang/`.

`MobsOverhaul.get()` también tiene `variantOf(entity)`, `spawnVariant(id, location)` y `contextTags()`. Es `null` si
RPGRoll-Mobs está desactivado.
