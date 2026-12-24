# RPGRoll Combat — diseño (2026-12-04)

Pide: Sack · Origen: «Prompt maestro — RPGRoll Combat» (2026-12-03). Sack contestó «Empieza ya» a las
preguntas de diseño, así que las decisiones de este documento son de Claude salvo donde se diga otra cosa.
Documentos de trabajo: `docs/combat/`.

## 1. Intención

Convertir el combate vanilla en un combate RPG con combos, ataques con peso, defensa y progresión, en
Paper y sin mods en el cliente. Amplía lo que RPGRoll ya tiene; no lo sustituye.

Antiobjetivos (aunque funcione, sería un fallo si…):
- un golpe del motor se salta las protecciones, los encantamientos o los listeners de otros módulos;
- crea una segunda stamina, un segundo motor de hechizos o un segundo catálogo de estados;
- obliga a comprar el core;
- un arma con modelo de Items deja de funcionar por instalar Combat;
- se declara compatible algo que no se probó en un servidor.

## 2. Auditoría (fase 1)

Leída en el código de `main` (a2b73d7f). Nada de esta tabla se probó en un servidor.

| Módulo | Qué hace hoy con el combate | Qué hace Combat |
|---|---|---|
| Core (`CombatEffectsListener`) | Crítico del atacante (LOWEST); evasión, armadura y salud RPG de la víctima (LOW) | Lo deja igual. Su multiplicador entra en LOWEST, antes de la salud RPG |
| Items (`ItemTriggerListener`) | Suma el stat `damage`, tira otro crítico, resta `defense`, gasta durabilidad, dispara habilidades | Reutiliza sus armas. El bono plano se escala con el ataque (§4.3) |
| Items (`StatRegistry`) | Registra `attack_speed` y `armor_penetration`, pero ningún código los aplica | Fase de atributos |
| Enchantments | Disparadores por golpe | Siguen: el golpe es un ataque vanilla real |
| Effects | Estados (sangrado, quemadura, congelación, veneno, silencio) | Aplica sus estados por `EffectsAPI` |
| Magic | Hechizos, maná, resistencia mágica; exige el core | Fase de armas con habilidades, por `MagicAPI` |
| Mobs | Esquiva, resistencias y defensa del mob | Siguen |
| Dungeons, Guilds, Ascension | Multiplicadores | Siguen. Guilds da además los aliados |
| Extras | Stamina (`stats/stamina.yml`) con regeneración y consumo; resta 2 por golpe que hace daño | Se usa esa stamina (§4.5) |
| Emotes | Cuerpo entero animado con BetterModel | Candidato para las animaciones (fase 6) |
| Crafting, Recipes, Utilities | Recetas, calidad, aleaciones | Fase de fabricación |

No existen módulos Artifacts ni Cooking. Los «artefactos» son los accesorios de Items; la comida que
recupera stamina ya la cubre `restore` en los stats de Extras.

Plataforma: Paper 26.3 build 273 es estable y pide Java 25 (fill.papermc.io, 2026-12-03). RPGRoll compila
contra la API 26.1.1, y Combat también: main corre 26.1.2.

## 3. Enfoques

| Enfoque | Gana | Cuesta |
|---|---|---|
| **A · Módulo nuevo `combat`, motor propio y golpe vanilla (elegido)** | Encantamientos, protecciones y los ocho listeners siguen funcionando. Se vende suelto | Hay que controlar la carga del arma y el barrido vanilla |
| B · Motor dentro de Items | Todo junto | Infla un producto vendido; quien use armas vanilla tendría que comprar Items |
| C · Motor que hace su propio daño (`target.damage`) | Control total | Pierde Filo, Aspecto Ígneo, durabilidad y todo lo que cuelga del ataque vanilla |

## 4. Diseño del motor

### 4.1 Entrada

El cliente vanilla manda pocas señales. Se usan las que existen igual en teclado y mando:

| Ataque | Señal |
|---|---|
| Ligero (combo) | Clic izquierdo |
| Pesado; cargado si se mantiene | Agacharse + clic izquierdo |
| En carrera | Clic izquierdo corriendo |
| De salto | Clic izquierdo en el aire |
| Descendente | Clic izquierdo cayendo más de `plunge-min-fall` bloques |
| Con ambas manos | Arma de la misma familia en la otra mano |

El clic sobre un bloque ataca solo si el arma no sirve para picarlo: así un hacha sigue talando.
El clic derecho queda para bloquear (fase 4).

### 4.2 Fases

`IDLE → WINDUP → ACTIVE → RECOVERY → IDLE`, en ticks de servidor. El impacto ocurre al acabar la
preparación. Un ataque puede dar varios golpes (`hits`, `hit-interval`). Un clic en los últimos
`buffer-ticks` encadena el siguiente del combo; pasada `combo-window`, el combo vuelve al principio.

Se corta en preparación si cambia el arma, si el jugador muere o se teletransporta, o si recibe un golpe
(salvo ataques `unstoppable`).

### 4.3 Daño

Cada objetivo recibe `player.attack(target)`, el ataque vanilla completo. Combat solo:
1. sube la velocidad de ataque un instante, para que la carga vanilla esté al 100 %;
2. cancela el barrido vanilla: el área es la del ataque;
3. multiplica el daño una vez por objetivo, en LOWEST.

Orden: base vanilla (atributo, Filo, caída de la maza) → quitar el crítico vanilla (configurable) →
ataque × arma × carga × espalda × mano ocupada × agotamiento × objetivo secundario × PvP o PvE → límites →
core, Items, Enchantments, Effects, Guilds y Mobs como hoy.

Items suma un bono plano **después**. Sin corregirlo, un golpe rápido de 0,6 sumaría los 18 puntos enteros
de una lanza. La Lib gana `MeleeHit.scale()`, que Combat fija durante el golpe, e Items multiplica su bono
por él. Sin Combat vale 1 y nada cambia.

El daño que otros plugins hacen dentro del mismo evento no se multiplica: la escala se gasta una vez por
objetivo. Así un encantamiento que daña no crea un ciclo con Combat.

### 4.4 Impacto

Geometría pura contra las cajas de las entidades: `arc` (sector con altura), `thrust` (cápsula), `slam`
(esfera delante, en el suelo). Un giro es un `arc` de 360°. Después: línea de visión, filtros, orden por
cercanía a la mira y tope de objetivos. El objetivo principal siempre cuenta; los demás solo si son
hostiles (configurable), para no matar aldeanos ni mascotas de paso.

### 4.5 Stamina

`StaminaPort` con dos implementaciones: la de Extras, si está, o una propia en memoria. Extras cobra 2 por
cada golpe con daño; Combat repone ese cobro al acabar el impacto y cobra solo su coste. Sin stamina
suficiente, el ataque sale debilitado.

### 4.6 Contenido

- `combos/<familia>.yml`: los movimientos de una familia.
- `weapons/<arma>.yml`: qué ítem usa qué familia, con sus ajustes. Un ítem se reconoce por la marca propia,
  por el id de RPGRoll-Items (marca PDC, sin compilar contra Items) o por el material, en ese orden.

## 5. Alcance por entregas

| Entrega | Contenido | Fases del prompt |
|---|---|---|
| **0.1** | Motor, daño, 20 familias cuerpo a cuerpo, stamina por ataque, aliados, comandos | 1, 2 y parte de la 3 |
| 0.2 | Bloqueo, parry, contraataque, ruptura de guardia, esquiva, escudos | 4 |
| **0.3** | Arcos, ballesta, chakram y báculo con Magic | resto de la 3 |
| **0.4** | Maestrías, habilidades y armas especiales | 5 |
| **0.5** | Modelos, animaciones, forja y recetas | 6 |
| 0.6 | Menús, integraciones restantes y atributos (`attack_speed`, penetración) | 7 y §6 |
| 0.7 | Balance, carga y seguridad | 9 |
| 1.0 | Anticheat y tienda (a la venta desde el 2026-12-23, 14.99 USD) | 9 |

Bedrock (fase 8): aplazado. Sack dejó Bedrock de lado el 2026-11-16. El prompt lo pide; se retoma cuando
Sack lo confirme.

## 6. Riesgos

- **Sin compensación de latencia en la 0.1.** El servidor mira dónde están los objetivos en el tick del
  impacto. Con mucho ping el jugador nota el golpe tarde. Se mide en el banco antes de decidir.
- **El cliente mueve el brazo al instante.** Por eso las preparaciones ligeras son de 2 a 4 ticks.
- **Lanzas vanilla (26.x).** Atacan por otro camino (perforación) sin evento de Paper previo. No están en
  el mapeo de fábrica.
- **Lib e Items cambian.** Combat, Items y Lib se publican juntos.

## 7. Entrega 0.2 — defensa (2026-12-05)

Decisiones de Claude, con el mismo mandato de Sack («Empieza ya»).

### 7.1 Señales

| Acción | Señal del cliente vanilla |
|---|---|
| Guardia | Mantener el clic derecho con un escudo (en cualquier mano) o con un arma propia de Combat cuya familia tenga `guard` |
| Parry | Que el golpe llegue en los primeros `parry-window` ticks de la guardia |
| Contraataque | Atacar en `counter.window-ticks` tras un parry o una esquiva perfecta |
| Esquiva | Doble toque de izquierda, derecha o atrás (A, D, S con las teclas de fábrica) |

Sin mods, la única forma de que el cliente levante el ítem, camine despacio y el servidor sepa que bloquea
(`isBlocking`) es el componente vanilla `blocks_attacks`. Mantener el clic derecho con una espada sin él no manda
nada continuo. Doble toque de adelante no: vanilla ya lo usa para correr. `PlayerInputEvent` da las teclas de
movimiento desde 1.21.2.

### 7.2 Dos clases de guardia

- **Escudo**: el ítem trae `blocks_attacks` con reducciones (el escudo vanilla, los de Items, los de Combat). Vanilla
  bloquea, como siempre (todo de frente, retraso de 0,25 s, las hachas lo desactivan). Combat añade stamina, parry,
  ruptura y contraataque. Se sabe que vanilla bloqueó por el modificador `BLOCKING` del evento, como ya hace Items.
- **Arma**: solo las armas propias de Combat, que reciben `blocks_attacks` **sin reducciones**: vanilla no bloquea
  nada y Combat quita `guard.reduction` del daño, en LOWEST, después de escalar su propio golpe.

No se tocan los ítems de Items ni los vanilla: un arma de una mano con `blocks_attacks` se quedaría el clic derecho
y no dejaría comer ni poner antorchas de la otra mano, y las de Items pueden tener habilidades en ese clic. Por eso
la guardia de fábrica solo está en las familias a dos manos; las de una mano bloquean con un escudo.

### 7.3 Reglas

- **Ángulo.** El arma bloquea lo que llega dentro de `guard.angle` grados (total, como el `angle` de los ataques).
  El escudo, lo que decida vanilla.
- **Stamina.** Cada golpe parado cuesta `daño parado × guard.stamina-per-damage × guard.stamina de la familia ×
  guard-damage del ataque`. Los pesados llevan `guard-damage` 2 o 3.
- **Ruptura.** Si no alcanza la stamina, el golpe se para igual, pero la guardia cae: el ítem queda en recarga
  `break.cooldown-ticks` y el jugador, lento. Sin fuente de stamina, la guardia no se rompe.
- **Parry.** El golpe llega con la guardia efectiva desde hace `parry-window` ticks o menos: no hace daño ni cuesta
  stamina, el atacante queda aturdido `parry.stagger-ticks` (un jugador de Combat pierde el ataque y no puede atacar;
  cualquiera, lentitud y retroceso) y se abre el contraataque. Para que no se pesque el parry subiendo y bajando la
  guardia, una guardia que empieza a menos de `parry.recharge-ticks` de la anterior no tiene ventana.
- **Contraataque.** El siguiente ataque en la ventana usa el `counter` de la familia si lo tiene (si no, el que toque),
  es imparable y hace `counter.damage` más.
- **Esquiva.** Solo con un arma de Combat en la mano, en el suelo y sin estar atacando (o en la recuperación, que
  se corta). Impulso `strength` hacia el lado, `invulnerable-ticks` sin daño de entidades ni proyectiles, coste y
  recarga. Un golpe que se esquiva en esos ticks es una esquiva perfecta: abre el contraataque.

### 7.4 Escudos como familias

`light_shield` (el escudo vanilla, por material) y `heavy_shield` (arma propia): combo de golpes con el escudo
cuando va en la mano principal, y guardia. El escudo pesado usa `blocks_attacks` con más retraso y que las hachas
desactivan la mitad de tiempo; gasta menos stamina y su parry es más corto.

### 7.5 Límites conocidos de la 0.2

- Las armas de Items y las vanilla no se ponen en guardia (§7.2).
- En primera persona el arma no cambia de postura al bloquear: el cliente solo levanta así los escudos. En tercera
  persona sí se ve el brazo en guardia. **Corregido en §10.3:** el cliente 26.1.2 sí gira el arma.
- Bloquear con un escudo vanilla sigue teniendo los 0,25 s de retraso de vanilla; la ventana de parry cuenta
  desde que el escudo bloquea.

## 8. Entrega 0.3 — distancia y báculo (2026-12-08)

### 8.1 Arcos y ballesta: el disparo vanilla, ajustado

No hay un segundo sistema de proyectiles. El arco y la ballesta siguen siendo los vanilla (tensado, munición,
encantamientos, multidisparo); Combat escucha `EntityShootBowEvent` y ajusta la flecha según la sección `ranged`
de la familia:

- **Potencia.** La curva vanilla (`(f² + 2f) / 3`) con `f = ticks tensando / draw-ticks`. El arco largo
  (`draw-ticks: 30`) tarda más en llegar a tope; el corto (12), menos. Por debajo de 0,1 no dispara. La ballesta,
  siempre a tope.
- **Velocidad.** Se corrige la de vanilla a la potencia propia y se multiplica por `velocity`. Como la flecha
  vanilla pega según su velocidad, `velocity` también sube el daño.
- **Daño base.** × `damage` × daño del arma × agotado. El crítico de arco, solo a potencia completa.
- **Perforación** sumada a la de Perforación (encantamiento), con el tope de 127.
- **Stamina:** una vez por tick, así el multidisparo cobra un disparo.

Estas familias no tienen combo (`light` vacío): el motor no se queda su clic izquierdo. Los arcos y las ballestas
vanilla no se mapean a ninguna familia y siguen siendo vanilla.

Balance de partida, a potencia completa y sin encantar: arco largo ×1,38 por flecha y 1,5 s; arco corto ×0,63 y
0,6 s; ballesta pesada ×1,65 y atraviesa uno más.

### 8.2 Chakram: lanzar y volver

Combo cuerpo a cuerpo y un ataque `throw` (clic derecho). El arma vuela a 1,2 bloques por tick (constante, para
que se vea y no salte por encima de nadie) hasta `reach` o un bloque, y vuelve a la mano siguiendo al jugador.
Lo que se ve es un `ItemDisplay` no persistente que gira; el ítem se queda en la mano con recarga. El golpe es el
mismo `hit()` del cuerpo a cuerpo, con el ítem de la mano: si se cambia de arma, se muere o se cambia de mundo, el
vuelo se acaba. En cada sentido golpea una vez a cada objetivo, hasta `max-targets`; el primero puede ser
cualquiera y los demás, solo hostiles si `hostile-only`. La lógica de la trayectoria está en `Flight`, sin
Bukkit, con pruebas.

### 8.3 Báculo con RPGRoll-Magic

`arcane_staff` es un combo de báculo para los catalizadores de Magic (`weapons/magic_staffs.yml`:
`catalysts: [ember_staff]`). El catálogo reconoce el catalizador por su marca (`rpgrollmagic:catalyst-id`),
después de las armas de Items y antes del material. No hay segundo motor de hechizos: Magic sigue lanzando los
suyos. Para no pisarse:

- el báculo no tiene guardia: el clic derecho es de Magic;
- un clic izquierdo al aire no ataca si el hechizo elegido es de clic izquierdo (`MagicBridge`, que solo carga las
  clases de Magic si el plugin está). Golpear a una criatura sí ataca: Magic no lanza con ese clic.

### 8.4 Límites conocidos de la 0.3

- Sin modelos: el chakram es una pepita de hierro y no se apila. El arco largo y el corto se ven como el arco.
- El tensado propio se lee de `getActiveItemUsedTime()` en el momento del disparo (comprobado en el banco el
  2026-12-08).
- La flecha disparada con potencia propia no cambia lo que el cliente enseña al tensar: el arco se dibuja tenso a
  los 20 ticks aunque el largo necesite 30.

## 9. Entrega 0.4 — maestrías, técnicas y armas especiales (2026-12-08)

### 9.1 Qué ya existía y qué no se duplica

Habilidades hay en tres sitios: las skills de clase del core (maná y cooldown), las habilidades de los ítems de
RPGRoll-Items (trigger, condiciones, acciones y cooldown) y los hechizos de RPGRoll-Magic. Combat no añade un cuarto
motor. Sus habilidades activas son **técnicas**: un ataque más de la familia (`technique`), con el mismo motor que el
resto (forma, tiempos, daño, estados, empujón, impulso), más un cooldown. Una técnica puede lanzar un hechizo de Magic
(`spell`) por su API: Magic cobra su maná y aplica su recarga. Las habilidades de Items siguen siendo de Items.

Maestrías por familia no había (Ascension tiene la de los oficios). Son nuevas y de Combat.

### 9.2 Maestrías

- **Experiencia** por daño real hecho con Combat (cuerpo a cuerpo, chakram y flechas de sus arcos), tope en la vida
  que le quedaba al objetivo, más un extra al matar. Contra las granjas y el daño repetido:
  - nada contra jugadores (configurable), soportes, mascotas, aliados ni criaturas sin IA;
  - las de spawner dan una parte (`spawner: 0.25`);
  - cada criatura da como mucho `per-target` de experiencia en total;
  - tope por minuto y jugador.
- **Niveles** de 1 a `max-level` (30) con una curva geométrica; un **punto** por nivel desde el 2.
- **Bonos por nivel** pequeños (daño y stamina, hasta un +6 % y un −15 % al máximo).
- **Árbol** común a todas las familias (`mastery.yml`), con tres ramas: ofensiva, defensa y movilidad. Cada nodo tiene
  rangos, coste y requisitos (otro nodo o puntos ya puestos en la rama). Los bonos que existen: daño, stamina de los
  ataques, stamina de la guardia, ventana de parry, stamina de la esquiva y recarga de las técnicas.
- **Desbloqueos**: cualquier ataque puede pedir un nivel de maestría (`mastery: N`). Un paso del combo bloqueado
  corta el combo ahí; un especial bloqueado cae al combo; una técnica bloqueada avisa.
- **Reinicio**: devuelve los puntos; se configura si está permitido y cada cuánto.
- Se guarda en `plugins/RPGRoll-Combat/mastery/<uuid>.yml`.
- Evento `CombatMasteryEvent` (cancelable, se puede cambiar la experiencia) en cada ganancia.

### 9.3 Técnicas

Tecla F (cambiar de mano) con un arma de Combat en la mano: sale la técnica de la familia, si la tiene, está
desbloqueada y no está en recarga. Agachado + F cambia de mano como siempre (dagas y hachas dobles). En arcos y
ballestas la técnica no golpea: carga las próximas `hits` flechas con su daño y sus `on-hit` (flechas elementales).
Campos nuevos de un ataque: `cooldown` (ticks), `heal` (parte del daño hecho que cura al atacante), `spell` (hechizo
de Magic) y `mastery`.

### 9.4 Armas especiales

Un arma (`weapons/*.yml`) puede cambiar cualquier ataque especial de su familia con `attacks:` (la técnica, el pesado,
el contraataque…). Así una arma especial es una familia más unos cambios, y vale igual para las propias de Combat que
para las de Items asignadas a una familia. Se incluyen las diez del encargo (espada ígnea, katana del viento, guadaña
espectral, martillo sísmico, lanza glaciar, dagas sombrías, espadón del vacío, maza del guardián, arco tormentoso y
escudo ancestral), sin modelo ni receta hasta la 0.5.

### 9.5 Límites de la 0.4

- El árbol se ve y se usa con comandos; el menú llega con la 0.6 (§11).
- La tecla F es la única libre sin mods; quien la tenga en otra tecla usa esa.
- Las armas especiales tienen el aspecto del material hasta la 0.5.

## 10. Entrega 0.5 — modelos, forja y recetas (2026-12-23)

### 10.1 Qué ya existía y qué no se duplica

- **Mesas.** Crafting tiene su motor de estaciones y calidad, y RPGRoll-Recipes enseña todo lo que se registra en
  Bukkit. Combat no abre una estación ni un menú propios: usa la mesa de crafteo y la de herrería del juego. Así las
  recetas salen solas en RPGRoll-Recipes y en el libro del juego, y no hace falta ningún módulo más.
- **Pack.** Como Cooking, Effects y los demás: `resourcepack/` dentro del jar y
  `ModuleAssetSync.registerEmbeddedPack`. Se aplica con `/srp publish`.

### 10.2 Modelos

Las 34 armas propias tienen modelo 3D, generado con `tools/combat/armas.py` y la skill `minecraft-models`. `vista.py`
las dibuja en la mano con las transformaciones del cliente 26.1.2, para colocarlas sin abrir el juego.

- `model:` en `weapons/*.yml` apunta a `rpgroll_combat:<id>`. Los modelos de ese espacio solo se ponen si
  SackResourcePack registró el pack; si no, el arma se ve como su material y no como un cubo morado. Un modelo de otro
  espacio (el pack del servidor) se pone siempre.
- Un arma hecha antes toma su modelo al sacarla o al entrar (`WeaponItems.sync`), salvo que otro plugin le haya puesto
  otro aspecto.
- La alabarda, la lanza, la guadaña, el bastón y los martillos se agarran por el mango y no por la punta de abajo.

### 10.3 Animaciones

- **Guardia.** El bytecode de `ItemInHandRenderer` (26.1.2) aplica la pose clásica de bloqueo de la espada a
  cualquier ítem que no sea un escudo y tenga `blocks_attacks`. §7.5 decía lo contrario sin haberlo visto. No hace
  falta un modelo aparte; los escudos sí llevan el suyo (`_blocking`), con las poses del escudo del juego.
- **Tensado.** Los arcos cambian de dibujo al ritmo de `draw-ticks` de su familia: el largo llega a tope a los 30 ticks
  y el corto, a los 12. Resuelve el límite de §8.4. Si un servidor cambia `draw-ticks`, el dibujo sigue con el de
  fábrica.
- **Chakram.** Vuela tumbado y girando, como un disco.
- **Cuerpo entero: no.** El motor de Emotes esconde al jugador y pone un modelo encima. En un combate con golpes cada
  pocos ticks, eso cambiaría la caja que se golpea, la armadura que se ve y lo que ve el propio jugador. El movimiento
  del brazo sigue siendo el del cliente, con la duración de cada familia.

### 10.4 Recetas y forja

- **De hierro (24):** `craft:` en la mesa de crafteo, con materiales normales. La maza pide un núcleo pesado, porque
  conserva el golpe en caída de la del juego: por cuatro lingotes sería mucho más barata que la original.
- **Especiales (10):** `forge:` en la mesa de herrería: el arma de hierro de su familia, un material con su tema y un
  fragmento de netherita (el espadón del vacío, un lingote). Conserva encantamientos, desgaste y nombre.
- La receta registrada pide el arma recién hecha, que es la que enseñan los visores. `WeaponRecipes.onForge` acepta
  también una gastada, encantada o con nombre.
- Los ingredientes son el material pelado: un ítem de otro módulo hecho de hierro no vale como hierro.
- Un arma propia no sirve de ingrediente, ni dos gastadas se juntan en la mesa en una espada de hierro. El yunque y la
  afiladora siguen igual.

### 10.5 Límites conocidos de la 0.5

- Con el pack servido, quien lo rechace ve un cubo morado en vez del arma, como con los ítems de Cooking.
- El arma forjada pasa al material de la especial sin repararse, como al pasar de diamante a netherita.
- Los `weapons/*.yml` que ya estén en el disco de una versión anterior no ganan `model`, `craft` ni `forge` solos: hay
  que borrarlos para que salgan los nuevos. Combat no se ha vendido ni está en producción, así que no hay migración.
- Probado con bots y con un cliente 26.3 el 2026-12-23 (`docs/combat/DEVELOPMENT_STATUS.md`).

## 11. Entrega 0.6 — menús, ritmo, penetración y marcadores (2026-12-23)

### 11.1 Menús

Siete, con la familia de fondos «armería» (`tools/combat/menus.py`), dentro del jar y con `menus.pack: auto`:

| Menú | Se abre con | Qué hace |
|---|---|---|
| Portada (`hub`) | `/rpgcombat`, `/combate` | El arma de la mano y tres botones: familias, arsenal y controles |
| Familias (`families`) | `/rpgcombat weapons` o `mastery` | Todas, con tu nivel. Clic: su ficha |
| Ficha (`family`) | `/rpgcombat weapons <familia>` | Sus ataques, su guardia y sus armas. Lo que la familia no tiene sale tapado y lo que pide más maestría, con candado |
| Árbol (`tree`) | `/rpgcombat mastery <familia>` | Una fila por rama. Clic en un nodo: lo sube. Reiniciar pide dos clics |
| Arsenal (`arsenal`) | Portada | Las armas propias. Clic: su receta |
| Receta (`weapon`) | Arsenal o ficha | La mesa y los ingredientes. Quien tenga `rpgcombat.admin.give` se la da con Mayús + clic |
| Controles (`controls`) | `/rpgcombat controls` | Cómo se hace cada ataque y cada defensa |

- Los textos de chat que repetían la ficha y el árbol se quitan. La consola conserva `weapons` y `controls`; `learn`,
  `reset`, `set` y `xp` siguen como comandos.
- El aviso de subida de nivel se puede pulsar: abre el árbol de esa familia.
- El árbol sale de `mastery.yml`: caben cuatro ramas y siete nodos por rama. Un nodo que no sea de fábrica usa el dibujo
  del bono que da. Lo que no quepa se sube con el comando.
- Sin editores de administrador: los archivos siguen siendo YAML con `/rpgcombat reload`.

### 11.2 Ritmo de ataque

Hasta la 0.5, la velocidad de ataque no cambiaba nada: el motor lleva sus propios tiempos. Ahora el ritmo del jugador
acorta o alarga la preparación y la recuperación de cada ataque cuerpo a cuerpo. Es el producto de:

- **El atributo del juego**, sin lo que suma el arma: los porcentajes del core (rasgos), Ascension (`attack_speed: 8` =
  +8 %), Prisa y Fatiga minera, y los de cualquier otro plugin. Se lee y no se toca.
- **`attack_speed` de la Lib** (`Stats`), en %: lo da RPGRoll-Items. Los packs traen valores de 0,7 a 1,9, pensados como
  «golpes por segundo»; en % apenas se notan, y está bien así, porque el peso de esas armas ya lo pone su familia.

Va de 0,5 a 2 (`combat.yml`, `attack-speed`). Lo que no llena un tick se guarda para el siguiente ataque: con +10 % en un
ataque de 8 ticks, casi todos duran 7 y de vez en cuando uno dura 8. Sin eso, un 5 % no haría nada en las armas rápidas.
El tensado de los arcos lo lleva el cliente y no cambia.

### 11.3 Penetración de armadura

`armor_penetration` va en %: 10 = ignora un 10 % de la armadura. La dan RPGRoll-Items y Ascension por `Stats`.

- Combat la aplica a la armadura del juego en sus golpes y en las flechas de sus arcos, en HIGHEST: después de que todos
  los módulos hayan puesto su daño. Resistencia y Protección se recalculan sobre lo que ahora pasa. Como mucho ignora un
  75 % (`combat.yml`, `damage.max-penetration`).
- Items la aplica a su stat `defense`, con Combat o sin él, y ahí puede llegar al 100 %. La `resistance` de Items
  no es armadura y no se perfora.
- El core y su salud RPG no se tocan.

### 11.4 Marcadores

`%rpgrollcombat_…%` con PlaceholderAPI: `family`, `level`, `xp` y `points` del arma de la mano, `stamina`, y
`level_<familia>`, `xp_<familia>` y `points_<familia>`.

### 11.5 Límites conocidos de la 0.6

- El ritmo cambia la recuperación, no la animación del brazo: su duración va en el arma.
- Sin SackResourcePack, los menús son cofres normales con sus iconos del juego.
- Items tiene que publicarse otra vez para dar `attack_speed` y `armor_penetration`.

## 12. Entrega 0.7 — balance, carga y seguridad (2026-12-23)

La 1.0 se parte en dos: esto, que es código, y el lanzamiento, que espera la prueba con un anticheat y la ficha de la
tienda.

### 12.1 Balance

- **El pesado cargado** rinde al menos el 70 % de lo que da el combo en el mismo tiempo, y **la técnica** al menos el 120 %
  (el 100 % en los escudos, que dan guardia). Donde no llegaba se subió `charge-damage` o el daño de la técnica. Una prueba
  lo vigila.
- **Interrupciones.** Tras un corte hay 30 ticks sin otro. Una daga cortaba uno de cada dos golpes de un espadón.
- **Stamina.** La propia vuelve a 15 por segundo. La de Extras no se recupera en combate: Combat le devuelve lo que gastó la
  pelea, a la misma velocidad y tras 1 s sin gastar. No da nada que la pelea no quitara, así correr y saltar siguen siendo
  cosa de Extras.

### 12.2 Seguridad

- Las recargas de las técnicas y la stamina propia sobreviven a salir y volver a entrar.
- `pvp.yml` manda también en las flechas de los arcos de Combat.
- Un archivo de maestría que no se puede leer se deja como está y ese jugador no guarda: antes, la primera muerte lo pisaba.
- Los guardados de un jugador van en orden y se terminan al apagar.

### 12.3 Carga

Combat añade entre 1 y 3,5 ms por tick con 20 jugadores contra 200 zombis. Lo caro es el golpe vanilla y los plugins que lo
escuchan, y ese es el precio de que las protecciones y los encantamientos funcionen solos (§4). Repartir los golpes de un
área en varios ticks lo abarataría, pero cambiaría el momento del impacto: no se hace.
