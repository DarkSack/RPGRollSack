# IA de criaturas y jefes (RPGRoll-Mobs 1.8.0)

Aprobado por Sack el 2026-12-22: «sí, apruebo el diseño, empieza con la IA, quiero que la IA quede lo más pulida
posible» y «que cubra la mayor parte de escenarios posibles».

## Para qué

Hoy toda criatura persigue en línea recta al jugador más cercano, aunque haya una pared en medio; cambia de objetivo cada
medio segundo; no se coordina con nadie, y los jefes eligen el ataque al azar. Además, con `goals: [ATTACK_PLAYERS, FLEE]`
nunca huye: atacar gana siempre. Se busca que cada tipo pelee distinto, que se pueda jugar contra ella (esconderse,
partir el grupo, esquivar) y que no haya sitios donde matarla gratis.

**No es:** que las criaturas rompan bloques, ni que adivinen dónde está quien no ven, ni más daño o vida. Los avisos de
los ataques no cambian: se siguen pudiendo esquivar.

## Caminos posibles

1. **Un cerebro en Mobs, con perfiles en YAML (elegido).** Lo heredan Dungeons, Disasters y Seasons, y cubre las criaturas
   vanilla que sacan otros plugins sin tocarlos.
2. Una IA por módulo: repite código y acaban comportándose distinto.
3. Escribir objetivos de Minecraft por dentro (NMS): más control, pero se rompe en cada versión.

## Piezas

- **`ai/<perfil>.yml`**: los números de cada forma de pelear. Un archivo nuevo es un perfil nuevo.
- **`ai/_rules.yml`**: qué perfil lleva cada tipo de criatura si nadie dice otro, a cuáles se aplica (propias, de otros
  plugins, naturales) y los topes de rendimiento.
- **`ai.profile`** en una criatura de `mobs/` y **`ai-profile`** en una variante: el suyo. `none` = sin IA nueva.
- **`Brain`**: decide. Recibe una foto de la situación y devuelve qué hacer; no toca el servidor, y por eso cada escenario
  lleva su prueba.
- **`AiService`**: hace la foto, llama al cerebro y ejecuta. Dos objetivos de la API de Paper: uno solo manda mientras quiere
  mover a la criatura, y el otro mientras ha elegido a quién atacar. Cuando no, la IA del juego sigue como siempre: un
  esqueleto dispara con su arco y un creeper se enciende.
- Los que no usan esos objetivos (piglins, hoglins, warden, breeze) y los que se mueven a su manera (slimes, fantasmas,
  ghasts, vex) se quedan con la IA del juego.

**Quién ve a quién.** Las variantes y las vanilla siguen viendo como en Minecraft (sigilo, invisibilidad, cabezas, oro con
los piglins, enderman): el cerebro parte del objetivo que elige el juego. Las de `mobs/`, que hoy ven a través de paredes,
pasan a usar vista, oído y golpes.

## Perfiles

| | Cómo pelea |
|---|---|
| `brute` | De frente. Se planta delante de los tiradores heridos de su grupo |
| `archer` | Guarda distancia, retrocede si te acercas y busca línea de tiro |
| `pack` | Dos atacan y los demás rodean; se turnan |
| `assassin` | Entra por la espalda, pega y se aparta |
| `coward` | Como `brute`; herido, huye hacia los suyos una vez |
| `stalker` | Creepers: se acercan por donde no miras |
| `boss` | Persigue y castiga según la situación (abajo) |

## Escenarios

| # | Pasa esto | Hace esto |
|---|---|---|
| 1 | No te ve ni te oye | No te ataca |
| 2 | Corres, pegas, rompes o comes cerca | Te oye y va a mirar |
| 3 | Vas agachado fuera de su vista | No te oye |
| 4 | Te escondes | Va a donde te vio, busca alrededor y se cansa |
| 5 | Te vuelve a ver mientras busca | Sigue la pelea |
| 6 | Le disparas desde donde no te ve | Va hacia el sitio del disparo |
| 7 | Sois varios | A por quien más daño hizo y más cerca está, sin cambiar a cada rato |
| 8 | Mueres, te vas, cambias de mundo o de modo de juego | Pasa al siguiente, o busca y vuelve |
| 9 | Creativo, espectador, invisible con vanish o NPC de otro plugin | Como si no existiera |
| 10 | Le pega un lobo, un gólem u otra criatura | Responde la IA del juego |
| 11 | Ve a un aldeano y a ningún jugador | Lo ataca como siempre |
| 12 | Ataca a un grupo | Avisa a los suyos cerca que no estén ocupados ni escondidos |
| 13 | Son muchos contra uno | Atacan unos pocos por turnos; el resto rodea |
| 14 | Queda uno solo del grupo | Ataca sin esperar turno |
| 15 | Te cubres con el escudo | Rodea hasta tu espalda |
| 16 | Le apuntas con arco o ballesta | Se acerca en zigzag |
| 17 | Comes o bebes una poción | Aprieta: ataca aunque no sea su turno |
| 18 | Te subes a una torre o cruzas agua | Salta si llega; si no, se cubre donde no le ves |
| 19 | Se atasca | Prueba otro camino; si tampoco, va directo |
| 20 | El sitio al que quería ir es lava, fuego, vacío o pared | Elige otro o va directo |
| 21 | Está muy herido (si su perfil huye) | Huye hacia los suyos, y vuelve pasado un rato |
| 22 | Huye y está acorralado | Pelea |
| 23 | Lo alejas de su sitio (si tiene) | Vuelve a casa y no persigue hasta llegar |
| 24 | Le pegas mientras vuelve | Se defiende si estás dentro de su zona |
| 25 | Un creeper se enciende o hay TNT al lado | Se aparta |
| 26 | Va montado, atado, dormido, escondido o sin IA | No lo mueve |
| 27 | Está avisando un ataque | No se mueve ni cambia de objetivo |
| 28 | Pelea en un altar | Solo ve a los de la arena; no huye, no busca, no vuelve |
| 29 | Nadie cerca | No gasta nada |
| 30 | Se descarga y se carga su chunk, o se recarga el plugin | Recuerda su sitio; lo demás empieza de cero |
| 31 | Otro plugin prohíbe ese objetivo (región segura, mascota) | Lo respeta y no insiste durante unos segundos |
| 32 | Viene de un generador de criaturas | IA del juego: las granjas no cambian |

## Jefes

Cada ataque puede llevar `when:` con lo que lo hace más probable:

```yaml
stomp:
  when: { crowd: 3, close: 2 }    # el triple si hay varios cerca, el doble si está pegado
  then: roots                     # lo que puede encadenar
```

Situaciones: `crowd` (dos o más dentro del alcance), `alone`, `close` (≤ 4), `far` (≥ 8), `still` (lleva 2 s quieto),
`healing` (come o bebe), `shield`, `behind` (a la espalda del jefe), `weak` (≤ 30 % de vida), `unreachable`. Sin `when`,
el peso sale de la forma: CIRCLE y RING prefieren `crowd`; LINE, `far`; CONE, `close`; MARKS, `unreachable`.

`combo:` en una fase es la probabilidad de encadenar `then` tras un ataque, con `combo-rest` (0,6 s). El encadenado avisa
con todo su tiempo. Nunca más de dos seguidos.

## Encender y apagar

`overhaul.ai` en config.yml, con la regla de siempre: encendida en una instalación nueva y apagada al actualizar un
servidor en marcha. Los `when` y los combos de los jefes no dependen de ella: son parte de su archivo.
`/mobadmin ai` dice qué está pensando la criatura que miras. `overhaul validate` revisa los perfiles.

## Rendimiento

Cada criatura decide cada medio segundo, repartidas entre ticks; como mucho 40 por pasada y solo con un jugador a 48
bloques. Tres comprobaciones de visión como máximo por decisión. Meta: 60 criaturas peleando, menos de 2 ms por tick.

## Decisiones mías

- El perfil por tipo lo pone Mobs al ver aparecer la criatura, sin tocar Crates, Magic, Items, Dungeons ni Disasters: hace
  lo mismo que propuse y no obliga a republicar cinco módulos.
- Las criaturas naturales sin variante quedan fuera de fábrica (`apply.natural: false`).
- El Guardián no cambia de números hasta medir otra vez con la IA nueva.
