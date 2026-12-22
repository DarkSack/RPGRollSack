# Mobs, fase 6: élites, dificultad y mutantes

Parte de `2026-12-13-mobs-vanilla-overhaul-design.md` (§4.8 y §4.10). Estado: **aprobada por Sack el 2026-12-21**, igual que el
enfoque.

## Por qué

En `main` ya sale un 15 % de monstruos con rareza, pero un legendario pelea igual que uno común: solo aguanta y pega más.
Esta fase hace que se noten distintos en la pelea, y que un grupo de nivel alto no barra lo mismo que uno que empieza.

**Sería un fracaso** si sale algo imposible de matar, si un jugador muere sin haber visto venir el golpe, si una granja
fabrica botín de élite o si un servidor cambia al actualizar sin que su dueño lo pida.

## Dos entregas

| Versión | Qué | Modelos |
|---|---|---|
| 1.7.0 | 16 modificadores de élite y dificultad por contexto | ninguno |
| 1.8.0 | 8 mutantes | 8 |

Este documento detalla la 1.7.0. La 1.8.0 tendrá el suyo, corto, cuando esta esté publicada.

## Enfoques

**Élites**

| Enfoque | A favor | En contra |
|---|---|---|
| **A. La rareza decide cuántos modificadores lleva (elegido)** | Una sola idea para el jugador; reutiliza brillo, premio, filtros y barra | La frecuencia de élites depende de la de las rarezas |
| B. Sorteo aparte | Porcentajes independientes | Vida y premio se multiplican dos veces |

**Mutantes**

| Enfoque | A favor | En contra |
|---|---|---|
| **A. Como las criaturas originales de la 1.6.0 (elegido)** | Modelo, aparición, topes y botín ya hechos | Sin fases ni barra de jefe |
| B. El motor de `mobs/` | Fases y barra de jefe | Sin reglas de aparición ni topes |

**Cambios sobre lo aprobado en diciembre**

- Las élites salen de las rarezas y los mutantes van por la capa de variantes. El motor de `mobs/` queda para los jefes.
- La dificultad mira el **nivel** de los jugadores y no su equipo: con el equipo bastaría quitarse la armadura para que todo
  apareciera más flojo. Sin el core no hay niveles y solo cuentan la dimensión y la región.
- El multiplicador por tipo de criatura espera a la 1.8.0, y la dificultad de Dungeons a la fase 7.

## Élites

### Cuándo sale una

Después de que `MobRarities` ponga la rareza. Así hereda sus filtros: solo hostiles de aparición natural; nunca de
spawner, con nombre, domesticados, de `mobs/`, jefes ni originales. Vale para criaturas vanilla y para variantes.

`elites/_rules.yml`:

```yaml
tiers:                      # id de la rareza en config.yml; la que no esté no lleva modificadores
  raro:       {chance: 25, count: 1}
  legendario: {chance: 100, count: 1}
  galactico:  {chance: 100, count: 2-3}
forbidden:                  # nunca todos los de una línea a la vez
  - [fiery, glacial]
  - [regenerating, vampiric]
  - [armored, regenerating, arcane]
  - [armored, giant]
  - [swift, blinking]
limits:
  hit: 7                    # golpe de referencia (espada de diamante)
  hits-per-second: 1.6
  max-seconds: 45           # lo que puede aguantar ese golpe
  max-damage-multiplier: 2.0  # modificadores y dificultad juntos
  max-scale: 1.6            # contando el tamaño de la rareza
```

Con las rarezas de fábrica, el 6 % de los monstruos naturales sale élite (3 % raros, 2,7 % legendarios y 0,3 % galácticos).

Topes propios en `performance.yml` (`elites:`): 2 por chunk, 4 por jugador y 60 por mundo. Con el tope lleno, la criatura se
queda con su rareza y sin modificadores.

### Qué es un modificador

Un archivo por modificador en `elites/`, con lo que ya entienden las variantes más tres claves:

```yaml
id: vampiric
name: "&cVampírico"         # manda overhaul.elite.vampiric.name de lang/
weight: 10
exclude-entities: [CREEPER]
no-model: false             # true = no sale en variantes con modelo
add: {}                     # se suma al atributo: {armor: 6}
multipliers: {}             # {movement: 1.25}
damage: 1.0                 # multiplica todo golpe suyo: cuerpo a cuerpo, flecha o explosión
resistances: {}             # en %, tope 80
heals-per-second: 1.0       # lo que cura, para el límite de aguante
abilities: [elite_vampiric] # de behaviors/
traits: []                  # de traits/
particle: DAMAGE_INDICATOR
```

Un servidor puede cambiar los 16, quitar alguno (`weight: 0`) o añadir los suyos sin tocar código.

### Los 16

Números de partida; se ajustan en el banco.

| id | Nombre | Qué hace | No sale en |
|---|---|---|---|
| `swift` | Veloz | +25 % de velocidad | slime, cubo de magma, ghast, shulker |
| `armored` | Acorazado | +6 de armadura, +0,5 contra el empuje, −10 % de velocidad | — |
| `regenerating` | Regenerador | cura 1 por segundo si lleva 5 s sin recibir daño | — |
| `berserker` | Berserker | bajo el 40 % de vida: Velocidad I y Fuerza I | creeper, ghast, shulker, esqueletos, blaze |
| `vampiric` | Vampírico | cada golpe le cura 3 | creeper |
| `fiery` | Ígneo | 80 % contra fuego; sus golpes queman 4 s | creeper |
| `glacial` | Glaciar | 80 % contra hielo; sus golpes ralentizan 3 s | creeper |
| `venomous` | Venenoso | sus golpes dan Veneno I 4 s | creeper, araña de cueva |
| `volatile` | Explosivo | al morir, un círculo avisa 1,5 s y estalla: 8 de daño a 3 bloques, sin romper nada | creeper, slime, cubo de magma |
| `spectral` | Espectral | 50 % contra flechas; al recibir un golpe, a veces se vuelve invisible 2 s | variantes con modelo |
| `summoner` | Invocador | una vez por debajo del 70 % y otra por debajo del 35 %, llama a 2 de su especie | creeper, ghast, shulker, evocador |
| `protector` | Protector | los hostiles a 8 bloques reciben un 20 % menos; él no | — |
| `blinking` | Teletransportador | cada 8 s aparece a 3-5 bloques de su objetivo, con sonido antes | enderman, shulker, ghast, phantom, acuáticos |
| `giant` | Gigante | 1,4 veces más grande, ×1,5 de vida, −15 % de velocidad, empuja más | voladores, acuáticos, slime, cubo de magma, shulker, variantes con modelo |
| `corrupted` | Corrupto | sus golpes dan Wither I 3 s; al morir deja una nube 4 s | creeper, esqueleto wither |
| `arcane` | Arcano | 50 % contra magia; escudo de 4 cada 15 s | — |

Reglas que valen para todos:

- **Nada mata sin avisar.** Lo que hace daño en área (Explosivo) dibuja antes el círculo que va a alcanzar.
- **Los invocados** no dan botín, experiencia ni dinero, no llevan rareza y desaparecen a los 30 s o al morir quien los llamó.
- **Escondida no es élite todavía.** Una camuflada no suelta partículas de élite ni usa habilidades hasta que sale.
- El Gigante solo crece si cabe donde está; si no, se sortea otro.
- Nunca se rompen bloques.

### Que siempre se pueda matar

Antes de poner cada modificador se calcula cuánto aguantaría con todo junto: vida final (rareza, zombi líder y dificultad
incluidos), armadura con la fórmula del juego, resistencias y curación, contra el golpe de referencia.

1. Si con el modificador pasa de `max-seconds`, se prueba con otro.
2. Si ninguno cabe, sale con menos modificadores.
3. Si ya se pasa solo por la dificultad, se baja la dificultad hasta que quepa. La rareza no se toca: ya es así hoy.

`/mobadmin overhaul validate` avisa de los modificadores que no caben nunca en un zombi galáctico.

### Cómo se ve

- Barra de vida al golpearlo: `Legendario · Vampírico · Zombi 32/50`. La rareza conserva su color y cada modificador lleva
  el suyo.
- Una partícula propia y discreta, visible antes de pelear.
- El brillo y el aviso del galáctico siguen siendo los de la rareza.
- No se le pone nombre: un monstruo con nombre no desaparece.

### Premio

La rareza ya multiplica botín, experiencia y dinero. La élite añade la tabla `loot-tables/elite_rewards.yml`, una tirada por
modificador: algo de experiencia y, a veces, materiales vanilla (hierro, oro, esmeralda, perla y, rara vez, una manzana
dorada). Los materiales propios llegan en la fase 8.

Solo la da si la mata un jugador y si menos de la mitad de su vida se la quitó algo que no era un jugador o su mascota. Una
granja de caída o de lava no la cobra.

## Dificultad

`difficulty.yml`; interruptor `overhaul.difficulty` en `config.yml`.

```yaml
min: 0.75
max: 2.5
damage-share: 0.5           # factor 1.6 = +60 % de vida y +30 % de daño
experience: true            # la experiencia sube con el factor
dimensions: {NORMAL: 1.0, NETHER: 1.1, THE_END: 1.2}
worlds: {}                  # por nombre; manda sobre la dimensión
regions: {}                 # id de una región de Mobs: factor
group:
  radius: 48
  from-level: 10            # por debajo no suma
  step: 5                   # sube de cinco en cinco niveles
  per-step: 0.10
  max: 1.6
```

`factor = mundo o dimensión × región × grupo`, entre `min` y `max`.

- **Grupo:** la mediana del nivel de los jugadores en supervivencia o aventura dentro del radio; con un número par, la más
  baja de las dos centrales. Así un veterano no castiga a sus amigos novatos. Sin jugadores cerca o sin el core, 1.
- **Se fija al aparecer** y no cambia después. Sobrevive a la descarga del chunk y al reinicio.
- **A quién:** hostiles vanilla y variantes que aparecen por las causas de `rarities.spawn-reasons`, y originales de base
  hostil. No a los de spawner, a los de `mobs/` (sus números los
  pone su archivo), a los jefes vanilla ni a los animales.
- `/mobadmin overhaul here` enseña el factor del sitio y de dónde sale.

## Interruptores

| Clave de `config.yml` | Instalación nueva | Al actualizar |
|---|---|---|
| `overhaul.elites` | `true` | `false` |
| `overhaul.difficulty` | `false` | `false` |

Apagar las élites y hacer `/mobadmin reload` quita los modificadores a las cargadas, y a las demás al cargarse su chunk;
conservan la rareza. Con `rarities.enabled: false` no hay élites, y se avisa en el log.

## Comandos

- `/mobadmin overhaul elites`: los 16 con su peso y dónde no salen.
- `/mobadmin overhaul elite <modificadores…|none>`: pone o quita a la criatura mirada, sin sorteo; avisa si no cabría.
- `validate` revisa también `elites/` y `difficulty.yml`: ids, rarezas que no existen, atributos, resistencias de más de
  80, combinaciones y habilidades desconocidas.

El jugador no necesita ningún comando ni menú. El bestiario los contará en la fase 8.

## Cómo encaja en el código

Paquete nuevo `mobs/overhaul/elite`:

| Pieza | Qué hace |
|---|---|
| `EliteDefinition`, `EliteParser`, `EliteManager` | Leen `elites/`. Por dentro, las habilidades y rasgos de cada modificador son una `VariantDefinition` que no se registra, para usar `VariantHooks.run` y `TraitEngine` tal cual |
| `EliteRules` | `_rules.yml` |
| `ElitePicker` | Sorteo por peso, exclusiones y combinaciones; sin Bukkit |
| `Endurance` | Segundos que aguanta; sin Bukkit |
| `EliteApplier` | Pone y quita: PDC `elites`, un modificador de atributo por élite con su propia clave |
| `EliteRuntime` | Cuáles están cargadas, topes y eventos (golpear, recibir, morir) |
| `DifficultyService`, `DifficultySettings` | Factor de un sitio y su aplicación: PDC `difficulty` y modificador de vida |

Cambios en lo que hay:

- Un oyente propio de `CreatureSpawnEvent`, registrado justo después de `MobRarities` y con su misma prioridad; el orden
  queda variante, rareza, dificultad, élite. La dificultad funciona aunque las rarezas estén apagadas.
- El daño de élites y dificultad se aplica **en el evento de daño**, no en el atributo, para que valga en flechas y
  explosiones. El daño que una habilidad ya trae escrito no se multiplica.
- `VariantTicker` procesa también las élites, dentro del mismo `max-mobs-per-tick`.
- `TraitDefinition.Regen` gana `after-damage-seconds`.
- Acciones: `POTION` con `apply-to: self`; `POTION_AREA` con `allies: true`; `SUMMON` con `entity: SELF`, `minions: true` y
  `max-uses`; `BLINK_NEAR` y `BLAST` nuevas. `BLAST` lleva `fuse-ticks` y dibuja el círculo: es el ataque con aviso que usarán
  los mutantes.
- Los tiempos de espera de una habilidad de élite llevan el id del modificador delante, para no compartirlos con la
  misma habilidad en la variante.
- `ContentPack.FOLDERS` y `OverhaulConfig.SWITCHES` ganan `elites`.

Límites que se aceptan: al convertirse una criatura en otra (zombi en ahogado) pierde rareza y modificadores, como hoy la
rareza; al dividirse un slime, los pequeños salen comunes.

## Pruebas

- **Unidad:** sorteo (pesos, exclusiones, combinaciones, topes), aguante con casos calculados a mano, mediana y escalones,
  interruptores al instalar y al actualizar, lectura de los 16 archivos, premio con daño ajeno, quitar deja los atributos
  como estaban.
- **Bancos 26.1.2 y 26.3:** cada modificador contra un jugador de prueba, 2000 apariciones para medir porcentajes y tiempo de
  aguante, reinicio con élites vivas, granja de caída sin premio, y coste por tick con 60 élites.
- **Cliente 26.3:** la barra, las partículas, el círculo del Explosivo, el Gigante y el Espectral.
- **Actualización:** arrancar sobre una carpeta de la 1.6.0 sin que cambie nada hasta encender los interruptores.

Orden: primero el motor con tres piloto (Vampírico, Explosivo y Gigante) en el banco, y después los otros trece.

## Fuera de la 1.7.0

Mutantes (1.8.0), materiales propios y bestiario de élites (fase 8), menú de edición, dificultad en Dungeons (fase 7) y
élites en las criaturas originales.
