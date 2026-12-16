# RPGRoll-Mobs 1.3.0 — Criaturas camufladas: diseño

Estado: **aprobado por Sack el 2026-12-16**. Amplía `2026-12-13-mobs-vanilla-overhaul-design.md` (fase 4, «resto de
familias hostiles»). Base: Mobs 1.2.0 (`c4772616`). Rama `mobs-camuflaje`.

## 1. Qué y por qué

**Pedido de Sack (2026-12-16), con sus palabras:**
- «Agrega 10 nuevos mobs de cada tipo, zombies, esqueletos, y unos nuevos, el punto es que se puedan camuflar con su
  entorno.»
- «De preferencia que se puedan esconder pero si no se puede solo con el camuflaje.»
- «Sí, vamos con la emboscada.»
- «Recuerda que son yml, todo el código de lo que hace y lo que no debe poder manejarse por los ymls.»

**Objetivos**
- 30 variantes: 10 zombis, 10 esqueletos y 10 de otras familias, cada una hecha para un entorno concreto.
- Emboscada: la criatura parece parte del sitio, no se mueve y sale de golpe cuando te acercas o la golpeas.
- Todo lo que una criatura hace **y todo lo que tiene prohibido** se escribe en YAML. Un admin crea su propia criatura
  camuflada copiando archivos, sin Java.

**No objetivos**
- Posturas colgadas del techo o pegadas a la pared: piden quitar la gravedad. Solo suelo y fondo del agua.
- Que el disfraz cambie según el bloque de debajo.
- Slimes y cubos de magma: tienen tres tamaños y el modelo, uno.
- Materiales nuevos de botín, fauna, élites y jefes (fases 5 a 8).
- Bedrock: sin probar, como en la 1.2.0.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Trampa injusta: un jugador atento tiene que poder descubrirla. Siempre hay pista.
- Delatarse sola: un arco, unos ojos o una armadura flotando sobre la «roca».
- Criaturas congeladas para siempre tras un reinicio o un reload.
- Cambiar la emboscada del creeper de las dunas (1.2.0), que ya está a la venta.

## 2. Enfoques

| | Qué es | A favor | En contra |
|---|---|---|---|
| A | Solo archivos, con el `hide` de la 1.2.0 | Sin código | La criatura sigue paseando y ataca a la distancia vanilla: no hay sorpresa |
| **B** | **Ampliar `hide` con emboscada** | Reutiliza rasgos, modelos y habilidades; sirve a cualquier criatura | Un modelo por criatura |
| C | Convertirla en un bloque real con entidades extra | Textura idéntica al bloque | Más código, y todas acaban siendo un cubo |

**Elegida por Sack: B.**

## 3. Qué ve el jugador

1. Pasea por un bosque de abedules. Hay un tronco más. De vez en cuando le caen dos hojas: es la pista.
2. A 4 bloques (2,5 si va agachado) y con línea de visión, el tronco se abre: sonido, polvo y animación de salida.
3. El esqueleto ya lo tiene como objetivo. Desde ahí pelea como un esqueleto normal, con su disfraz a la espalda.
4. Si el jugador escapa, a los 10 s sin objetivo vuelve a esconderse donde esté, si el suelo le vale.

Golpearla, dispararle o hacerle clic derecho también la despierta. Un golpe desde lejos cuenta: premia al atento.

## 4. Todo en YAML

Regla: **Java solo sabe cómo se hace cada cosa; el YAML dice qué, cuándo, cuánto y qué está prohibido.**

### 4.1 Esconderse: `hide:`

Se escribe en un rasgo (`traits/`) y vale para todas las variantes que lo citen. Una variante puede llevar su propio
`hide:`, que **solo cambia las claves que escribe**. Así `ambush.yml` gobierna las 30 de una vez y cada una ajusta lo suyo.

```yaml
# traits/ambush.yml
id: ambush
hide:
  on-blocks: [ANY]          # ANY = cualquier suelo sólido; o una lista, con etiquetas "#minecraft:sand"
  in-water: false           # true = solo en el fondo del agua
  disguise: []              # bloques del juego con los que se tapa, de abajo arriba
  # replace: {blocks: [BIRCH_LOG], height: 3, radius: 6, topped-by: [BIRCH_LEAVES], seconds: 10}
  needs-model: true         # sin FreeMinecraftModels (o sin hueco de modelo) no se esconde
  still: true               # quieta: ni pasea, ni mira, ni busca objetivo
  silent: true
  burns-in-day: false       # escondida no arde al sol
  align-to-block: true      # se centra en el bloque y gira a 0/90/180/270
  invisible-seconds: 0      # el creeper de las dunas usa 2
  animation: hide
  particle: FALLING_DUST    # la pista
  particle-block: MOSS_BLOCK
  particle-count: 2
  particle-every-seconds: 4
  particle-distance: 12
  reveal:                   # sin esta sección, sale al fijar objetivo (como en la 1.2.0)
    distance: 4.0
    sneaking-distance: 2.5
    line-of-sight: true
    on-damage: true
    on-click: true
    attack: true            # ataca a quien la despertó
    animation: reveal
  return-after: 10          # segundos sin objetivo para volver a esconderse; 0 = nunca
forbid: [BABY, RIDER, PICK_UP_ITEMS, PICK_UP_BLOCKS]
```

Una clave que falte vale lo que hace hoy la 1.2.0, así que `burrow.yml` (creeper de las dunas) se comporta igual sin
tocarlo. `ambush.yml` las escribe todas.

Lo que pasa al salir y al esconderse no son claves nuevas: son **habilidades** con dos disparadores nuevos, `REVEAL` y
`HIDE`, y las acciones que ya existen (`SOUND`, `PUSH_AREA`, `POTION_AREA`, `FREEZE_AREA`, `SHARDS`…). Solo se añade una
acción, `LEAP` (la criatura salta hacia su objetivo, con `strength` y `vertical`), y `particle-block` a `PARTICLE`.

```yaml
skills:
  - id: salida
    trigger: REVEAL
    actions:
      - {type: SOUND, sound: BLOCK_MOSS_BREAK}
      - {type: PARTICLE, particle: BLOCK, particle-block: MOSS_BLOCK, count: 30}
      - {type: POTION_AREA, effect: SLOWNESS, radius: 3, duration: 40}
```

### 4.2 Lo que tiene prohibido: `forbid:`

Lista en el rasgo, en la variante o en los dos (se suman). `allow:` en la variante quita una prohibición heredada.

| Valor | Qué impide |
|---|---|
| `BABY` | que la variante toque a una cría |
| `RIDER` | que toque a quien monta o lleva jinete |
| `PICK_UP_ITEMS` | recoger objetos del suelo |
| `PICK_UP_BLOCKS` | llevarse bloques (enderman) |
| `BREAK_DOORS` | romper puertas |
| `BURN_IN_DAY` | arder al sol, escondida o no |
| `TRANSFORM` | convertirse (zombi en ahogado, esqueleto en glacial) |
| `TELEPORT` | teletransportarse |
| `TARGET_NON_PLAYERS` | atacar a aldeanos, gólems y demás |

Un valor desconocido sale en `/mobadmin overhaul validate`. No se añade «no desaparecer»: llenaría el mundo.

### 4.3 Modelo: `model:`

```yaml
model:
  id: rpgroll_birch_skeleton
  fallback-particle: CHERRY_LEAVES
  hide-equipment: true      # arco, armadura y bloque en mano no flotan sobre el modelo
  animations: {attack: attack, fuse: fuse}   # nombre de cada animación en el .bbmodel
```

`hide-equipment` conserva el objeto y su efecto: solo cambia cómo se dibuja mientras hay modelo. Al soltarlo o perder el
modelo recupera su aspecto.

### 4.4 Lo que la 1.2.0 aún tenía fijo en Java

Pasa a YAML con el mismo valor de hoy, así que nadie nota el cambio:

| Hoy en Java | Pasa a |
|---|---|
| Animación `fuse` | `model.animations.fuse` |
| Habilidades periódicas cada 3 s | `performance.yml` → `periodic-every-seconds: 3` |
| 8 intentos de aparición extra | `performance.yml` → `extra-spawn-tries: 8` |
| Nivel del jugador a 64 bloques | `performance.yml` → `player-level-range: 64` |
| Ninguna explosión mayor que la vanilla | `performance.yml` → `max-explosion-radius: 1.0` |
| Nunca a domadas ni con nombre | `vanilla-entities.yml` → `protect: [TAMED, NAMED]` |
| Invisibilidad de 2 s y 3 partículas al enterrarse | `hide.invisible-seconds`, `hide.particle-count` |
| Parpadeo: 20 partículas y 8 intentos | `blink.particle-count`, `blink.tries` |
| Salto: a partir de 2 bloques del objetivo | `leap.min-distance` |

En Java quedan solo los mecanismos (cómo se deja quieta, cómo se oculta un arco). Un mecanismo que no exista, como volar,
seguiría pidiendo código, y para eso ya está `registerTrait`. Los archivos de la 1.2.0 valen sin tocarlos: cada clave
nueva que falte toma el valor de hoy.

## 5. Cómo funciona por dentro

- **Esconderse.** El ticker de variantes (cada 10 ticks, por lotes) esconde a la criatura si tiene `hide`, no tiene
  objetivo, pisa un bloque válido, está apoyada y lleva el modelo puesto.
- **Quieta.** `Mob#setAware(false)`. Comprobado en el servidor de Paper 26.1.2: corta metas, sentidos y movimiento, y deja
  gravedad, empuje y desaparición natural. `MobAITask` lo evita porque bloquea el andar; aquí es justo lo que se busca.
- **Nunca se queda congelada.** Paper guarda ese estado con la criatura. Lleva marca propia, y se deshace al cargar el
  chunk, en el reload, al perder la variante y al apagar el plugin. Si el suelo desaparece, sale sin atacar.
- **Despertar.** Una pasada cada 2 ticks que mira **solo las escondidas** con un jugador cerca. A los 10 ticks del ticker,
  alguien corriendo avanzaría casi 3 bloques. Creativo y espectador no la despiertan por distancia.
- **Objetivos ajenos.** Mientras está escondida se cancela cualquier objetivo que no venga de la propia salida.
- **Animación.** `VariantAnimator` ya mantiene en bucle la que pide el rasgo. Se añade la de salida, una sola vez.
- **Lo que delata a una criatura invisible.** Comprobado en el cliente 26.1.2: la ropa de ahogado, glacial y empantanado se
  oculta sola; **se siguen dibujando** los ojos de araña y enderman, el objeto en mano, la armadura y el bloque del
  enderman. Los tres últimos los resuelve `hide-equipment`. Los ojos no se pueden quitar desde el servidor: el modelo tiene
  que taparlos. Por eso las arañas llevan `scale` de 0,7 o menos (la cabeza queda dentro del bloque) y el disfraz del
  enderman le envuelve la cabeza.
- **Tamaño aleatorio.** Fallo de la 1.2.0, activo en producción: `RandomSizeListener` corre después de poner la variante y
  le cambia el tamaño, pero el modelo no lo sigue. En una araña, además, sacaría los ojos del disfraz. Las variantes con
  modelo pasan a respetar la clave que ya existe para los demás mobs con modelo, `random-size.rpgroll-modeled: false`.
  Arregla también a los 15 creepers.

## 6. Las 30 criaturas

Todas sustituyen a la criatura vanilla **donde ya aparece** (comprobado en los datos de biomas de 26.1.2), sin apariciones
extra. Probabilidad de sustitución: 0,15 las comunes, 0,08 las raras (R), 0,03 las muy raras (MR). Vida y daño vanilla
salvo lo que diga su archivo. Botín: el vanilla más el bloque de su disfraz.

**Zombis**

| id | Nombre | Entidad | Dónde | Parece | Al salir |
|---|---|---|---|---|---|
| `moss_zombie` | Zombi de musgo | zombie | cuevas frondosas | roca cubierta de musgo | lentitud breve |
| `forest_zombie` | Zombi de hojarasca | zombie | bosque, bosque de flores | arbusto de roble | nube de hojas |
| `dune_husk` | Momia de las dunas | husk | desierto | montón de arena con arbusto seco | ceguera de 1 s |
| `badlands_zombie` | Zombi de terracota | zombie | badlands y sus variantes | piedra de capas de terracota | empujón |
| `snow_zombie` | Zombi de nieve | zombie | llanura y taiga nevadas, arboleda | montículo de nieve | congelación breve |
| `swamp_zombie` | Zombi del cieno | zombie | pantano, manglar | montón de barro con hierba | lentitud breve |
| `mushroom_zombie` | Zombi seta | zombie | bosque oscuro | seta roja gigante | esporas (náusea) |
| `hay_zombie` | Zombi de heno | zombie | llanura, girasoles | bala de heno | salto hacia ti |
| `ore_zombie` | Zombi mineral (R) | zombie | bajo tierra, y de 0 a 60 | piedra con hierro | esquirlas |
| `jungle_zombie` | Zombi melón | zombie | jungla | melón entre lianas | empujón |

**Esqueletos**

| id | Nombre | Entidad | Dónde | Parece | Al salir |
|---|---|---|---|---|---|
| `birch_skeleton` | Esqueleto de abedul | skeleton | bosques de abedul | tronco de abedul | lluvia de hojas |
| `spruce_skeleton` | Esqueleto de abeto | skeleton | taigas | tronco con helechos | lluvia de agujas |
| `bamboo_skeleton` | Esqueleto de bambú | skeleton | jungla de bambú | mata de bambú | astillas |
| `cactus_skeleton` | Esqueleto cactus | parched | desierto | cactus | púas a quien esté pegado |
| `dripstone_skeleton` | Esqueleto estalagmita | skeleton | cuevas de espeleotemas | estalagmita | esquirlas |
| `ice_skeleton` | Esqueleto de hielo | stray | picos de hielo, llanura nevada | aguja de hielo | congelación breve |
| `mangrove_skeleton` | Esqueleto de manglar | bogged | manglar | raíces de mangle | veneno breve |
| `pale_skeleton` | Esqueleto pálido (R) | skeleton | jardín pálido | tronco pálido con musgo colgante | oscuridad de 2 s |
| `cherry_skeleton` | Esqueleto de cerezo | skeleton | arboleda de cerezos | tronco de cerezo | remolino de pétalos |
| `fossil_skeleton` | Esqueleto fósil | skeleton | valle de arena de almas | costilla de fósil | marchitamiento breve |

**Nuevas**

| id | Nombre | Entidad | Dónde | Parece | Al salir |
|---|---|---|---|---|---|
| `rock_spider` | Araña de roca | spider | picos de piedra, colinas ventosas | roca con grava | empujón |
| `flower_spider` | Araña flor | spider | bosque de flores, prado | mata de flores | veneno breve |
| `savanna_spider` | Araña de la sabana | spider | sabanas | termitero con hierba seca | salto hacia ti |
| `abyssal_spider` | Araña abisal (R) | spider | bajo tierra, y < 0 | pizarra profunda con redstone | oscuridad de 2 s |
| `mimic_spider` | Cofre mímico (MR) | spider | bajo tierra, y de 0 a 50 | cofre | mordisco: daño extra |
| `coral_drowned` | Ahogado de coral | drowned | océano cálido | cabeza de coral | burbujas y empujón |
| `kelp_drowned` | Ahogado de algas | drowned | ríos y océanos templados y fríos | mata de algas | lentitud breve |
| `stump_witch` | Bruja del tocón (R) | witch | taigas, bosque oscuro | tocón con setas | nube de veneno |
| `chorus_enderman` | Enderman de coro | enderman | tierras altas del End | planta coral del End | teletransporta cerca a quien toque |
| `warped_enderman` | Enderman distorsionado | enderman | bosque distorsionado | hongo distorsionado | náusea breve |

Efectos «breves»: 2 s o menos, radio 4,5 (con 3 no alcanzaba a quien la despierta a 4 bloques), y ninguno rompe bloques. La
náusea dura algo más, 3 y 5 s, porque el cliente tarda en mostrarla. El cofre mímico suma a su botín una tirada pequeña de
objetos de mazmorra vanilla, solo si lo mata un jugador.

Ajustes al hacerlas, sobre la tabla:

- `mushroom_zombie`, `mangrove_skeleton`, `warped_enderman` y los esqueletos de abedul, abeto, cerezo y roble pálido se meten
  en uno de verdad (`replace`) si lo hay cerca. El cactus no: el de verdad hace daño.
- Las de superficie piden `nearby-blocks`: el bioma vale también bajo tierra y un melón en una cueva no engaña a nadie.
- El montón de barro lleva un arbusto de luciérnagas en vez de hierba, que se vería con el color por defecto.
- El cofre mímico da su botín extra solo si lo mata un jugador (`require-player-kill`), sin diamantes.

Nombres propios en `lang/` (es, en, pt_BR). Rareza en el bestiario: `uncommon`, `rare` y `epic` según su probabilidad, como los creepers.

## 7. Modelos

- 30 `.bbmodel` propios, generados con código como los creepers: `tools/mobs/camuflaje.py`, sobre una base común que sale
  de `creepers.py` (texturas y piezas). Nada copiado de Mojang.
- Tres cuerpos: humanoide (zombi, esqueleto, ahogado, bruja), araña y enderman.
- El disfraz **no** es parte del modelo (cambio pedido por Sack al verlo en el cliente: «podrías usar las mismas texturas de
  los bloques vanilla»). Son bloques del juego dibujados por el plugin (`hide.disguise`), sin copiar archivos de Mojang. En
  `hide` el cuerpo se encoge dentro de ellos.
- **`hide.replace`** (pedido por Sack: «que reemplazaran bloques, como el tronco de un árbol»). La criatura se mete en una
  columna que ya estaba, sin tocarla. Solo al salir se lleva esos bloques, y vuelven a los segundos que diga el YAML. Así un
  reinicio mientras espera no estropea ningún árbol.
- Animaciones: `idle`, `walk`, `attack`, `hide`, `reveal`, `death`.
- El bloque es idéntico a los de al lado con cualquier paquete de texturas, así que lo que hace justa la emboscada es la
  pista (partículas) y que el bloque esté donde no pega.

## 8. Orden de trabajo

1. **Motor y YAML** (§4 y §5), con sus pruebas. Incluye pasar a YAML lo que seguía fijo.
2. **Tres pilotos completos**: `moss_zombie` (bajo y ancho), `birch_skeleton` (alto, con arco) y `rock_spider` (ojos). Entre
   los tres aparecen todos los riesgos. Banco y cliente antes de seguir.
3. **Los otros 27**, con lo aprendido.
4. Plantilla `variants/_plantilla_camuflado.yml`, guía `docs/mobs/crear-criaturas.md` y catálogo.
5. Prueba final en banco y cliente.

Pide el OK de Sack, cada uno por separado: compilar jars, commit, push, unir a main, tienda, docs y producción.

## 9. Pruebas

- **Unitarias**: lectura de `hide`, de la mezcla rasgo + variante y de `forbid`/`allow`; que un archivo de la 1.2.0 se
  comporte igual; decisión de esconderse, despertar (distancia, agachado, sin visión, golpe, clic) y volver; que cargar,
  recargar y quitar la variante siempre la despierten; que el tamaño aleatorio no toque a una variante con modelo; que los 30 archivos carguen sin avisos y sus animaciones existan en
  el `.bbmodel`.
- **Banco Paper 26.1.2 con bots**: cada una aparece en su bioma; no se mueve escondida; despierta a su distancia; reinicio y
  descarga de chunk; de día no arde escondida; el arco y la armadura que sueltan se ven normales; `overhaul perf` con 40
  escondidas.
- **Cliente de Sack**: las 30, escondidas y fuera; sin ojos, arco ni armadura flotando.

## 10. Llamadas mías (para revisar)

1. La lista de las 30, sus disfraces, nombres y efectos al salir.
2. Distancia de emboscada: 4 bloques; 2,5 agachado; hace falta línea de visión.
3. Siempre hay pista: partículas cada 4 s a 12 bloques o menos.
4. Vuelven a esconderse a los 10 s sin objetivo.
5. Escondidas no arden; al salir de día arden como las vanilla.
6. Sin FreeMinecraftModels no se esconden: son la criatura vanilla con su partícula.
7. Las crías y los jinetes se quedan vanilla.
8. No recogen objetos ni bloques. Es un cambio frente al zombi vanilla, y se quita borrándolo de `forbid`.
9. Botín sin materiales nuevos.
10. Es la versión 1.3.0; la fauna, que la spec anterior ponía en ese número, pasa a la siguiente.
