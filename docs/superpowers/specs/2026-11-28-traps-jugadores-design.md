# RPGRoll-Traps 1.2.0 — trampas de jugador

Fecha: 2026-11-28. Pedido de Sack: «corrijamos y mejoremos en gran manera traps», «necesito un comando para dar ítems
y que además se puedan crear las trampas», «crear más contenido con texturas, modelos y todo».

## Intención

Hoy una trampa solo existe si un admin la pone con `/trapadmin place`. Sack quiere que sean cosa de **jugadores de
supervivencia que defienden su base**: un ítem que se craftea o se da por comando, se coloca como un bloque, se
camufla con el bloque que elija el dueño y castiga a intrusos y mobs, nunca al dueño ni a su gente. Además, que el
plugin aguante muchas trampas sin pesar y que haya trampas nuevas con modelo y textura propios.

**Éxito:** un jugador craftea una mina, la entierra en la entrada de su casa, la camufla con un bloque de pasto, y un
zombi o un jugador ajeno que la pisa vuela; él y los de su gremio pasan por encima sin que pase nada; al recogerla le
vuelven el ítem y el bloque de pasto.

## Objetivos

1. Ítem de trampa para cada trampa de un solo bloque (no las de zona).
2. `/trapadmin give <jugador> <trampa> [cantidad]`.
3. Receta de crafteo por trampa, en su YAML.
4. Trampa colocada con **dueño**; el dueño y sus aliados (team o gremio de RPGRoll-Guilds) no la disparan.
5. Camuflaje elegido por el dueño con cualquier bloque permitido; visible igual para todos.
6. Un detalle del modelo 3D asoma sobre la trampa armada; al dispararse se ve entero.
7. Rendimiento: índice por chunk y guardado diferido en segundo plano.
8. Ocho trampas nuevas (cinco más tres tiers de pinchos) con modelo, textura, receta y textos en es/en/pt_BR.

## No objetivos

- Trampas de zona colocadas por jugadores (siguen siendo de admin con `place`).
- Ver la trampa distinta según el jugador (el camuflaje es un bloque real, igual para todos).
- Bedrock (Sackito es solo Java).
- Ingredientes de receta de RPGRoll-Items (solo materiales vanilla; se puede añadir después).
- Mover las trampas a RPGRoll-Furniture o BetterModel.

## Anti-objetivos

- Que una trampa sirva para **duplicar o robar** bloques (diamante, obsidiana) o para guardar cosas (cofres).
- Que un jugador dañe a otro donde el PvP está apagado.
- Que un intruso desarme una base con TNT o pistones sin pisar nada.
- Romper las trampas de admin que ya hay en servidores (sin dueño se comportan como hoy).

## Enfoques considerados

1. **Ampliar Traps tal como está (ELEGIDO por Sack).** Ítem como `TurretItem`, dueño y camuflaje en `PlacedTrap`,
   aliados con la lógica de `TurretAccess`, camuflaje sobre el `BLOCK_SWAP` existente, detalle en un `item_display`
   con los modelos del pack. Reutiliza casi todo y no añade dependencias.
2. Trampas como muebles de RPGRoll-Furniture o BetterModel: animaciones más ricas, pero dependencia nueva y rehacer la
   colocación. Descartado.
3. Trampas solo de entidades, sin bloque real: fáciles de proteger, pero no son sólidas ni se pisan, y el camuflaje
   no engaña de cerca. Choca con «bloque camuflado». Descartado.

## Lo que decidió Sack

- Las colocan **jugadores**, con dueño; dueño y gremio a salvo.
- **Visibles con camuflaje de bloque**, y el dueño la cambia por **cualquier bloque** (diamante, obsidiana…).
- Camino 1.
- El contenido nuevo lo elige Claude ([[eleccion-de-contenido-delegada]]).
- **Las trampas sirven de granja de mobs**: «me gusta para hacer granjas con pinchos». El daño de una trampa con dueño
  se atribuye al dueño si está conectado (`damage(amount, owner)`), así el mob suelta experiencia y botín de jugador y
  las protecciones de PvP de otros plugins (GriefPrevention, WorldGuard) se aplican solas. Con el dueño desconectado,
  daño sin causante (sin experiencia). Las trampas de daño pueden tener cargas infinitas.

## Diseño

### Datos

**YAML de trampa** — sección nueva, opcional:

```yaml
item:
  player-placeable: true        # sin esto, la trampa no tiene ítem ni receta (como hoy)
  block: SMOOTH_STONE           # aspecto al colocarla, antes de camuflarla
  recipe:                       # opcional; misma forma que las recetas de Structures
    shape: ["ITI", "TPT", "ITI"]
    keys: { I: IRON_INGOT, T: TNT, P: STONE_PRESSURE_PLATE }
```

Ser «de zona» no es parte de la definición: lo decide el admin al colocarla con `place … zone`. El ítem siempre coloca
una trampa de un bloque, así que cualquier trampa puede llevar `item:` (decisión de Claude; sin validación extra).

**`PlacedTrap`** gana dos campos al final, opcionales en `locations.yml` (los ficheros viejos cargan igual):
`UUID owner` (null = de admin) y `Material camouflage` (null = el `item.block`).

**`config.yml`**:

```yaml
players:
  max-traps-per-player: 8       # rpgrolltraps.limit.bypass lo salta
  mobs-trigger: true            # los mobs hostiles disparan trampas de jugador
  explosion-immune: true        # TNT y creepers no rompen trampas de jugador
  piston-immune: true
  recipes: true                 # registrar las recetas de item.recipe
storage:
  save-delay-seconds: 5
```

### Ítem

`TrapItem` (como `TurretItem`): material = `item.block`, `item_model` = el `model:` de la trampa, cargas en el lore.
Nombre y lore salen de claves de idioma por id (`trap.<id>.name`, `trap.<id>.lore` en `lang/*.yml`), con
`display-name` y `description` del YAML de respaldo para trampas sin clave (decisión de Claude). El navegador de admin
usa las mismas claves. PDC: `trap_id` y `charges`. Ítems con las mismas cargas se apilan. Un ítem cuyo `trap_id` ya
no existe no se coloca (aviso) y no se borra.

### Comando y recetas

- `/trapadmin give <jugador> <trampa> [cantidad]`: cantidad 1-64, por defecto 1. Solo trampas `player-placeable`; si
  el inventario está lleno, lo que sobra cae al suelo. Autocompletado de jugadores y trampas.
- Recetas: `ShapedRecipe` por trampa con `item.recipe`, validadas con las mismas reglas que `WorkbenchRecipe.problem`
  (copiar la validación, no depender de Structures). El resultado de la receta es el ítem real. Se quitan y se vuelven
  a registrar en `/trapadmin reload`; se descubren al entrar el jugador para que salgan en el libro de recetas.

### Colocar

`BlockPlaceEvent` en prioridad HIGH con `ignoreCancelled`: así GriefPrevention, WorldGuard y compañía ya cancelaron
donde el jugador no puede construir. Si el jugador llegó al límite, se cancela con aviso. Si no, se registra la
`PlacedTrap` con dueño en ese bloque, con las cargas del ítem.

### Quién la dispara

Una trampa **con dueño**:

- No la disparan el dueño ni sus aliados (team o gremio, misma lógica que `TurretAccess.isAlly`; sin Guilds, solo el
  dueño). Tampoco jugadores en creativo o espectador.
- La disparan los demás jugadores **solo si el PvP está activo en ese mundo** (`World#getPVP`). Shortcut: no mira la
  bandera `pvp` de WorldGuard; añadirla si en la network hay regiones sin PvP dentro de mundos con PvP.
- La disparan los mobs hostiles (`Enemy`) si `mobs-trigger: true`. No los animales pasivos ni las mascotas.

Una trampa **sin dueño** (de admin) se comporta exactamente como hoy.

Estas reglas valen también para **quien recibe** el efecto, no solo para quien la dispara (decisiones de Claude, salen
de los anti-objetivos):

- Los efectos de área de una trampa de jugador (EXPLOSION, llamas, EVOKER_FANGS, rayo) filtran sus víctimas con las
  mismas reglas: el dueño, sus aliados y los jugadores de mundos sin PvP no reciben daño ni efecto. EXPLOSION en una
  trampa con dueño deja de usar `createExplosion` sobre entidades: hace el efecto visual y el sonido y aplica daño y
  empuje propios a las víctimas filtradas.
- Una trampa con dueño **nunca rompe bloques** (`break-blocks` y `fire` se ignoran), para que un zombi no abra un
  cráter en la casa del dueño ni en el claim del vecino.
- El PvP se mira **por acción**: una acción que no hace daño (MESSAGE, NOTIFY_OWNER, el brillo de la alarma) sí se
  aplica a jugadores con el PvP apagado, así la alarma sigue avisando en mundos pacíficos.
- `chain` no se aplica en trampas con dueño (dispararía trampas de otros jugadores del mismo tipo).

`TriggerContext` pasa de `Player` a `LivingEntity target` (con un `player()` de ayuda). Las acciones que actúan sobre
«quien la pisó» (DAMAGE, EFFECT, FIRE, TELEPORT, POTION, empuje de EXPLOSION) usan `target`; las que solo tienen
sentido con un jugador (MESSAGE, COMMAND_AS_PLAYER) no hacen nada con un mob.

### Camuflaje

- Clic derecho del dueño o un aliado sobre su trampa con un bloque en la mano: el bloque real de la trampa pasa a ese
  material, se gasta 1 del inventario (no en creativo) y se cancela la colocación normal. Si ya tenía camuflaje, el
  anterior se devuelve.
- Bloques permitidos: sólidos, cubo completo (`isOccluding`), sin inventario ni tile entity (cofres, hornos, shulkers,
  spawners), sin gravedad (arena, grava) y no `item.block` de otra trampa. Los demás se rechazan con aviso.
- Al dispararse, si la trampa tiene `disguise.revealed-material`, se muestra ese; al rearmarse vuelve el camuflaje del
  dueño (o `item.block`). Es el `BLOCK_SWAP` de hoy con el material visible tomado de la trampa colocada.

### Romper

- Dueño o aliado: le vuelven el ítem con las cargas que queden y el bloque de camuflaje. No se dispara.
- Cualquier otro: si está armada, se dispara sobre él; después se rompe **sin soltar nada** (ni camuflaje ni ítem).
- Explosiones y pistones no la mueven ni la rompen (si `explosion-immune` / `piston-immune`).
- Una trampa gastada (0 cargas) de jugador se quita sola y no deja ítem (ya lo hace f9edef79 para todas). Antes de
  quitarla, el bloque vuelve a su camuflaje (o a `item.block`), nunca se queda en `revealed-material`: ese bloque ya lo
  pagó el dueño al craftear o camuflar, así que queda como bloque normal sin crear material de la nada (decisión de
  Claude).

### Detalle visible

Cada trampa armada lleva encima un `item_display` no persistente con su modelo, pequeño y casi enterrado (lo que
asoma: el gatillo, las puntas). Se crea al cargar el chunk y se quita al descargarlo, así no quedan entidades
huérfanas. Al dispararse, el display crece al tamaño completo con interpolación durante 1 s y vuelve. Trampas sin
modelo no llevan display. Cifras de escala y desplazamiento: decisión del implementador, a afinar en el cliente.

### Rendimiento

- Índice `ChunkKey → trampas armadas` por tipo de disparo, actualizado al añadir, quitar o cambiar de estado. Las de
  zona se indexan en cada chunk que tocan; las de radio, en los chunks que alcanza su radio.
- `PlayerMoveEvent` y `EntityMoveEvent` miran solo el chunk del objetivo; si no hay trampas ahí, salen sin más.
- `EntityMoveEvent` solo para mobs hostiles y solo si hay trampas de jugador o ENTITY en ese chunk.
- El tick periódico salta trampas en chunks no cargados.
- `PlacedTrapManager`: marca de sucio y guardado agrupado en otro hilo cada `save-delay-seconds` (instantánea en el
  hilo principal, escritura fuera); guardado síncrono en `onDisable`. Escritura a fichero temporal y renombrado.
- Meta: 500 trampas colocadas y 20 jugadores moviéndose sin subir el MSPT más de 1 ms en el banco.

### Contenido nuevo (elegido por Claude)

Las ocho son `player-placeable`, con modelo y textura propios (skill minecraft-models), receta vanilla y textos en
es/en/pt_BR. Las trampas de un bloque que ya existen (landmine) también pasan a `player-placeable` con receta.

| id | Disparo | Efecto | Cargas |
|----|---------|--------|--------|
| `bear_trap` (cepo) | PRESSURE | daño 6 y lentitud V 3 s: lo deja clavado | 3, rearme 8 s |
| `flame_vent` (respiradero) | PRESSURE | columna de llamas, fuego 4 s | infinitas, rearme 6 s |
| `frost_rune` (runa de escarcha) | PROXIMITY 2 | congelación (ticks de nieve polvo) y lentitud II | 5, rearme 10 s |
| `tripwire_alarm` (alarma) | MOVEMENT | brillo 10 s al intruso y aviso al dueño y aliados conectados; sin daño | infinitas, rearme 20 s |
| `tesla_coil` (bobina) | PROXIMITY 3 | rayo visual sin fuego, daño 5 | 4, rearme 12 s |
| `iron_spikes` (pinchos de hierro) | MOVEMENT sobre el bloque | daño 4 cada 1 s mientras siga encima; sin experiencia | infinitas, rearme 1 s |
| `gold_spikes` (pinchos de oro) | igual | lo mismo que los de hierro, y el mob suelta su experiencia | infinitas, rearme 1 s |
| `diamond_spikes` (pinchos de diamante) | igual | daño 6, experiencia y botín de jugador (atribuido al dueño) | infinitas, rearme 1 s |

**Pinchos (pedido de Sack, 2026-11-28, con una imagen de referencia):** tres tiers para granjas de mobs. El modelo es
un racimo de pirámides cuadradas sobre una placa fina, en el color del material (gris hierro, dorado, celeste
diamante), de diseño propio. El detalle de los pinchos se ve **entero** (no enterrado como el resto), porque son una
pieza de granja y no una trampa escondida. No empujan, para que los mobs se queden encima y mueran.

Atribución por tier (sustituye la regla general para los pinchos):
- Hierro: daño sin causante; el mob muere sin experiencia ni botín de jugador.
- Oro: daño sin causante, pero al morir por los pinchos suelta la experiencia que daría matado por un jugador.
- Diamante: daño atribuido al dueño si está conectado (experiencia y botín de jugador); con el dueño desconectado se
  comporta como los de oro.

Recetas escalonadas (hierro barato, diamante caro); cifras exactas al implementador. Ocho trampas nuevas en total.

Acciones nuevas que hacen falta: `POTION` (efecto vanilla al objetivo) y `NOTIFY_OWNER` (mensaje al dueño y aliados
conectados con coordenadas). La congelación usa `setFreezeTicks`. El rayo es `LIGHTNING` con `strikeLightningEffect`
más DAMAGE.

### Versión y documentación

Traps 1.2.0. Notas de versión, ficha y docs en una tarea final, sin publicar hasta que Sack diga.

## Restricciones

- Paper 26.1.2, Java 25. RPGRoll-Guilds sigue siendo dependencia blanda por reflexión.
- Compilar un jar (dev o de tienda) exige preguntar a Sack antes ([[preguntar-antes-de-compilar]]); las pruebas
  unitarias (`gradlew :traps:test`) no.
- `locations.yml` viejos cargan sin cambios. Las trampas de admin no cambian de comportamiento.
- Textos de jugador en es/en/pt_BR.

## Pruebas

- Unitarias: validación de receta, PDC del ítem, aliados (dueño, team, sin Guilds), reglas de quién dispara (PvP
  apagado, creativo, mob pasivo), materiales de camuflaje permitidos, índice por chunk (zona en varios chunks, quitar,
  cambio de estado), guardado diferido (varias escrituras → una), carga de `locations.yml` viejo.
- Banco Docker con bots: crafteo y `give`; colocar en terreno propio y rechazo en ajeno (GriefPrevention); dueño y
  aliado de gremio pasan; intruso y zombi disparan; PvP apagado no daña al intruso; camuflaje con diamante y
  devolución; intruso rompe → no suelta nada; TNT no la rompe; límite 8; MSPT con 500 trampas; capturas del detalle y
  del disparo en el cliente de Sack.

## Lo que queda al implementador

Escala y posición del detalle, sonidos y partículas de las trampas nuevas, recetas concretas (equilibradas con su
efecto), textos exactos, nombres de clases nuevas y si el índice vive en `PlacedTrapManager` o en una clase aparte.
