# Mobs, fase 7: jefes con altar

Parte de `2026-12-13-mobs-vanilla-overhaul-design.md` (§4.11). Enfoque elegido por Sack el 2026-12-21 («sí, con el altar»).
Estado: **aprobada por Sack el 2026-12-21**.

## Por qué

Hoy un jefe de Mobs es una criatura con mucha vida: sus habilidades saltan por azar y hacen daño sin que se vea venir. Nadie
puede aprender la pelea ni hacerlo mejor la segunda vez. Y sin Dungeons no hay forma de encontrarse uno.

**Lo que se busca:** que un jugador reúna una ofrenda, elija cuándo pelear, muera porque no se apartó y vuelva sabiendo qué
hacer.

**Sería un fracaso** si un golpe grande llega sin aviso, si se le gana subido a una torre o disparando desde fuera, si se
puede montar una granja de jefes, si la pelea rompe la casa de alguien, o si los jefes que un servidor ya tiene cambian al
actualizar.

## Entregas

| Versión | Qué | Modelos |
|---|---|---|
| 1.8.0 | Motor de ataques, altares, arena y tres jefes piloto | 3 |
| 1.9.0 | Hechizos de Magic lanzados por criaturas y 5 jefes más | 5 |
| 1.10.0 | Los 6 que quedan y la dificultad de Dungeons en el daño, no solo en la vida | 6 |

Los mutantes van después, y usarán los mismos ataques. Este documento detalla la **1.8.0**; lo de Magic queda esbozado al
final para no cerrarle la puerta. Cada entrega posterior tendrá su documento corto.

## Enfoques

| Enfoque | A favor | En contra |
|---|---|---|
| **A. Ampliar el motor de `mobs/` (elegido)** | Los jefes sirven en Dungeons y Disasters sin tocarlos; los que ya existen siguen igual | Hay que hacer ataques, altar y arena |
| B. Como las criaturas originales | Aparición, topes y modelos hechos | Sin fases ni barra |
| C. Solo dentro de Dungeons | Salas y reinicio hechos | Quien compra solo Mobs se queda sin jefes |

## La pelea, vista por el jugador

1. Abre `/altares`: ve cada jefe, su bioma, la forma del altar y la ofrenda.
2. Construye el altar con bloques normales en ese bioma y pulsa el bloque del centro con la ofrenda en la mano.
3. Suena, la ofrenda se gasta y tiene 5 segundos para colocarse. Se dibuja el borde de la arena.
4. El jefe aparece, dice su frase y ataca con golpes que se ven venir: una marca en el suelo, un sonido y su animación.
5. A mitad de vida cambia de fase: un par de segundos sin recibir daño, y ataques nuevos o más seguidos.
6. Si gana, cada participante recibe su premio. Si el grupo muere o se va, el jefe se marcha y la ofrenda se pierde.

## Ataques (`attacks:` en el YAML del jefe)

```yaml
attacks:
  every: 5s                 # descanso entre uno y otro
  list:
    root_slam:
      weight: 10
      cooldown: 8s
      range: 0-7            # a qué distancia de su objetivo lo elige
      shape: CIRCLE         # CIRCLE, CONE, LINE, RING o MARKS
      at: SELF              # SELF o TARGET
      size: 5
      warn: 1.2s            # aviso; nunca menos de 0.6s
      particle: HAPPY_VILLAGER
      sound: entity.warden.sonic_charge
      animation: slam
      start: []             # acciones una vez, al empezar el aviso
      hit:                  # acciones por cada jugador alcanzado
        - {type: DAMAGE, amount: 9}
        - {type: PUSH, strength: 1.2}
      end: []               # acciones una vez, al acabar
```

- **Formas:** círculo; cono hacia donde mira; línea; anillo (seguro pegado a él y lejos); y marcas, un círculo bajo cada
  participante, hasta `max-marks`. La forma se fija al empezar el aviso: quien se aparta, se libra.
- **Uno cada vez.** Durante el aviso no anda ni da golpes normales.
- **Elección** por peso entre los que alcanzan a su objetivo y no están en espera, sin repetir el mismo más de dos veces
  seguidas si hay otro.
- **`hit`, `start` y `end` usan las acciones que ya existen.** Las que se dirigen a un objetivo reciben a cada alcanzado.
- **Fases:** cada fase puede cambiar `every` y los pesos (`attacks: {root_slam: 20, thorns: 0}`). Con
  `invulnerable: 2s`, el jefe no recibe daño al entrar en ella.
- **A quién alcanza:** a jugadores en supervivencia o aventura. Nunca a otras criaturas, animales ni aldeanos.
- **Sin bloques:** ningún ataque pone ni rompe nada.
- Un jefe sin `attacks:` funciona exactamente como hoy, y las `skills:` siguen valiendo junto a los ataques.

También se arreglan los `dialogues:`, que hoy se leen y se editan en el menú pero nadie dice: aparición, cambio de fase y
muerte, a quien esté a 40 bloques. **Esto sí se nota al actualizar** en los jefes que ya los tengan escritos. Si la fase
tiene además su `dialogue`, solo sale una frase.

## Altares (`encounters/*.yml`)

```yaml
id: forest_guardian
mob: forest_guardian
altar:
  center: MOSSY_COBBLESTONE
  corners: OAK_LOG          # los cuatro bloques en diagonal, a la misma altura
offering: {item: GOLDEN_APPLE, amount: 1}
biomes: [FOREST, FLOWER_FOREST, BIRCH_FOREST, OLD_GROWTH_BIRCH_FOREST]
time: ANY                   # ANY, DAY o NIGHT
# max-y: 0                  # opcional, y min-y: para un altar bajo tierra
arena: {radius: 20, min-open-height: 5}  # bajo tierra hay que despejar el sitio
health-per-extra-player: 0.6
player-cooldown: 30m
min-contribution: 5         # % de la vida que hay que quitarle para cobrar
```

- **`offering.item`** admite también ítems de RPGRoll-Items si está instalado.
- **`regions`**, opcional: solo dentro de esas regiones de Mobs. Sirve para una arena fija de administrador.
- **No se puede invocar** si no es el bioma, la altura o la hora, si no hay sitio (menos de `min-open-height` bloques libres sobre la
  mitad de la arena), si otra pelea está a menos de dos radios, si ya hay `max-active` peleas en el servidor (3 de fábrica), si el
  jugador está en espera o si la zona es un terreno protegido. El mensaje dice cuál es la razón y **la ofrenda no se gasta**.
- **Terrenos protegidos:** `respect-land` de `performance.yml`, como el resto de Mobs. Se cierra también al dueño, para que
  nadie pelee dentro de una casa. `allow-protected: true` lo abre en un altar concreto; es lo que usará una arena fija dentro
  de una región de WorldGuard.
- El altar no se gasta ni se marca. No hay nada que limpiar en el mundo.

## Arena

- Un círculo con centro en el altar. El borde se dibuja con partículas; no hay muros.
- **Participante** es quien esté dentro, vivo y en supervivencia o aventura. Se puede entrar con la pelea empezada.
- **Quien está fuera no cuenta:** el jefe no recibe daño de fuera ni ataca a nadie de fuera.
- El jefe no sale: si lo sacan, vuelve al centro.
- **La vida se fija al empezar**, según cuántos haya dentro: +60 % por cada jugador extra, con tope de 8 jugadores. Si
  `overhaul.difficulty` está encendido, se multiplica además por el factor del sitio. El daño no crece con el grupo.
- **15 segundos sin nadie dentro** y el jefe se marcha con sus invocados, sin premio. Vale también si todos mueren: quien
  vuelva a tiempo sigue la pelea con la vida que le quede al jefe.
- **30 minutos** como mucho por pelea.
- **Torres y esquinas:** todo jefe lleva al menos un ataque de marcas o a distancia que llega a quien esté subido. Si lleva
  10 segundos sin camino hasta nadie, aparece junto al objetivo con el aviso del Teletransportador.
- El jefe y sus invocados no se guardan con el mundo. Al apagar el servidor con una pelea en marcha, la ofrenda se deja caer
  sobre el altar. Si el servidor se cae sin apagarse, se pierde.

En una sala de Dungeons no hay altar ni arena: manda la sala. El jefe usa sus ataques contra los jugadores a los que persigue.

## Premio

- Sale del `loot:` del jefe, que ya distingue compartido y por jugador.
- Cobra quien le haya quitado al menos `min-contribution` de la vida. El compartido se sortea entre ellos.
- Con espera por jugador (30 minutos) desde que cobra; se guarda en el jugador. Puede ayudar a otros mientras tanto, pero
  no cobra ni invoca.
- Objetos vanilla de momento: los materiales propios son de la fase 8.

## Los tres piloto

En la propuesta estaba el Titán glaciar. **Lo cambio por el Señor infernal**, porque la Sackito Network ya tiene a Jotunn,
Titán de Escarcha, y serían casi el mismo jefe. El Titán glaciar pasa a la última entrega.

| | Guardián del bosque | Rey de las criptas | Señor infernal |
|---|---|---|---|
| Dónde | Bosques | Bajo tierra (cualquier bioma, por debajo de y=0) | Páramos del Nether |
| Para quién | Hierro | Diamante | Diamante encantado |
| Altar | Adoquín musgoso y troncos de roble | Pizarra cincelada y hueso | Piedra negra dorada y magma |
| Ofrenda | Manzana dorada | 4 bloques de oro | 2 lágrimas de ghast |
| Vida, uno solo | 250 | 400 | 600 |
| Ataques | Pisotón (círculo), raíces (marcas que frenan), barrido (cono), espinas (anillo) | Estocada (línea), tajo (cono), llamar a la guardia (4 esqueletos), tumba (marcas) | Lanza de fuego (línea), lluvia de brasas (marcas), onda (anillo), salto con golpe (círculo) |
| Segunda fase, al 50 % | Más seguidos y espinas | La guardia y dos estocadas por aviso | Lluvia más densa y rastro de fuego que no quema bloques |
| Botín | Esmeraldas, manzana dorada, libro encantado | Diamantes, tótem raro, libro encantado | Restos de netherita, diamantes, plantilla de mejora rara |

La ofrenda es siempre **un solo tipo de ítem**, porque se entrega con lo que se lleva en la mano.

**Meta de la pelea:** entre 2 y 4 minutos con el equipo indicado y un jugador. Ningún ataque mata de un golpe a quien esté
con la vida llena y ese equipo. Los números se ajustan en el banco.

Modelos propios con la skill `minecraft-models`: `idle`, `walk`, `attack`, `death` y una animación por ataque grande, con la
misma duración que su aviso. Sin FreeMinecraftModels se ven como su criatura base, con equipo, y los avisos funcionan igual.

## Menú y comandos

- **`/altares`** (jugadores): menú con fondo dibujado. Una ficha por jefe con el altar por capas, la ofrenda, el bioma y lo que
  le queda de espera. Solo clic izquierdo.
- **`/mobadmin encounter list | start <id> | stop`**: ver las peleas, empezar una donde está el administrador sin altar ni
  ofrenda, y cortarla.
- **`/mobadmin overhaul validate`** revisa también: ataques sin acciones, avisos por debajo del mínimo, animaciones que el
  modelo no tiene, jefes sin ataque que llegue a una torre, mobs, bloques, biomas e ítems que no existen.
- El editor de jefes en juego **conserva** `attacks:` al guardar, pero no lo edita en esta entrega.

## Configuración

- `overhaul.bosses`: apaga los altares. En una instalación nueva, `true`; al actualizar se escribe `false`.
- Los ataques no dependen de ese interruptor: son parte del YAML de cada jefe.
- `performance.yml`, `encounters: {max-active: 3, max-minutes: 30}`.
- Textos en español, inglés y portugués. `encounters/` se copia y se actualiza como las demás carpetas de contenido.

## Piezas

| Pieza | Qué hace |
|---|---|
| `AttackDefinition`, `AttackParser` | Leen `attacks:`; `MobDefinition` y `MobPhase` ganan su campo |
| `AttackShape` | Dada una forma, un origen y una dirección: puntos que dibujar y si alguien está dentro. Sin Bukkit, se prueba con números |
| `AttackPicker` | Elige el siguiente ataque: peso, espera, distancia y no repetir |
| `AttackRunner` | Lleva cada ataque: aviso, golpe y descanso. Lo llama `MobAITask` |
| `EncounterDefinition`, `EncounterManager` | `encounters/*.yml` |
| `AltarListener` | Clic en el altar, comprobaciones y ofrenda |
| `Encounter`, `EncounterService` | Una pelea en marcha: arena, participantes, vida, final y limpieza |
| `AltarsGUI` | `/altares` |

- Los avisos usan `TempBlocks.later`, como `BLAST`. `BLAST` se queda como está: lo usan las élites.
- `MobAITask` pasa cada 10 ticks. El golpe se programa aparte para que caiga justo cuando acaba el aviso.
- `Minions` ya limpia a los invocados cuando se va quien los llamó.
- Los constructores actuales de `MobDefinition` y `MobPhase` siguen existiendo: los usan pruebas y el editor.
- No cambia ninguna firma que usen Dungeons o Disasters. RPGRoll-Lib no cambia, pero Mobs exige
  la 1.1.15 (ya publicada) por el fondo de `/altares`.

## Pruebas

- **Unidad:** formas con puntos dentro y fuera a mano, elección de ataques, lectura y escritura del YAML sin perder nada,
  razones por las que un altar no abre, vida por jugadores, reparto del premio y los avisos del validador.
- **Bancos 26.1.2 y 26.3:** los ataques contra un bot quieto (alcanzado) y uno que se aparta (no); el aviso medido en
  milisegundos; abandono, muerte, reinicio y caída del servidor; flechas desde fuera; bot en una torre; terreno protegido;
  una sala de jefe de Dungeons; coste por tick con 3 peleas.
- **Que nada cambie:** Jotunn, Archiliche y Wyrm con sus YAML de producción, antes y después.
- **Cliente 26.3:** los tres modelos con sus animaciones, los avisos de día y de noche, y el menú.

Orden: motor y Guardián del bosque de principio a fin, visto en el cliente; después los otros dos.

## Magic (1.9.0, esbozo)

- `MagicAPI.cast(String, LivingEntity, LivingEntity)`: sin maná, espera, catalizador, runas ni afinidad. Apunta al objetivo.
- Lanzado por una criatura, un hechizo solo daña a jugadores y no toca bloques ni ejecuta comandos.
- Acción `CAST_SPELL` en Mobs. Sin Magic instalado, ese ataque no entra en el sorteo.
- Exige publicar una versión nueva de RPGRoll-Magic.

## Fuera de la 1.8.0

Materiales y trofeos propios, bestiario de jefes, edición de ataques en el menú, aparición de jefes en el mundo sin altar,
clasificaciones y jefes de varias piezas.

## Llamadas mías, para revisar

1. Señor infernal en lugar de Titán glaciar entre los piloto.
2. Si el grupo pierde, la ofrenda se pierde.
3. No se puede pelear en terrenos protegidos, ni siendo el dueño, salvo que el altar lo permita.
4. Media hora de espera por jugador después de cobrar.
5. Los altares vienen apagados al actualizar.
6. Los diálogos que ya estaban escritos empezarán a oírse.
7. El menú se abre con `/altares`.
