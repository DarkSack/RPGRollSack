# RPGRoll Combat — qué hace

Versión 1.0.0. Lo de esta página está en el código, con pruebas automáticas. Los ataques se probaron con bots en un
servidor de pruebas el 2026-12-04, y la defensa (0.2) el 2026-12-05, sin cliente real todavía. La distancia y el
báculo (0.3), el 2026-12-08, con un bot y con RPGRoll-Magic instalado. Las maestrías, las técnicas y las armas
especiales (0.4), el 2026-12-08, con un bot, core y Magic. Los modelos y las recetas (0.5), el 2026-12-23, con bots y con
un cliente. Los menús, el ritmo de ataque y la penetración (0.6), ese mismo día, con bots, y los menús con un cliente. El balance,
la carga y la seguridad (0.7), el mismo día, con bots. Lo que se probó y lo
que falta está en [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md).

## Ataques

| Cómo se hace | Qué sale |
|---|---|
| Clic izquierdo, varias veces | El combo de la familia, golpe a golpe |
| Agachado + clic | Ataque pesado; cuanto más tiempo agachado, más daño, hasta su tope |
| Corriendo + clic | Ataque en carrera |
| En el aire + clic | Ataque de salto |
| Cayendo más de 1,5 bloques + clic | Ataque descendente |
| Un arma de la misma familia en cada mano | Combo doble (dagas y hachas) |
| Clic derecho con un chakram | Lo lanza: golpea lo que cruza al ir y al volver |
| Tensar un arco o disparar una ballesta de Combat | El disparo vanilla, con el tensado, el daño, la velocidad y la perforación de su familia |
| Tecla F (cambiar de mano) | La técnica de la familia, si la maestría llega. Agachado + F sigue cambiando de mano |

Cada ataque tiene preparación, impacto y recuperación, en ticks del servidor. Un clic al final de un ataque se
guarda y encadena el siguiente. Recibir un golpe durante la preparación lo corta, salvo en los ataques
imparables de las armas pesadas. Tras un corte pasan 1,5 s sin que puedan cortarte otro (`combat.yml`,
`interrupt.immunity-ticks`), así un arma rápida no deja a una lenta sin atacar.

Las formas de impacto son tres: corte en sector (hasta 360°), estocada en línea y golpe al suelo. Un ataque
puede dar varios impactos, empujar, atraer, levantar, impulsar al atacante, pegar más por la espalda y dejar un
estado o una poción.

## Defensa

| Cómo se hace | Qué sale |
|---|---|
| Clic derecho mantenido con un escudo (cualquier mano) | Guardia: para todo lo de frente, como en vanilla |
| Clic derecho mantenido con un arma propia a dos manos | Guardia: para una parte (`reduction`) en su ángulo |
| Guardia justo al recibir el golpe | Parry: sin daño ni coste; el atacante queda aturdido |
| Atacar tras un parry o una esquiva perfecta | Contraataque: el `counter` de la familia, imparable y con más daño |
| Doble toque de A, D o S con un arma de Combat | Esquiva hacia ese lado, con unos ticks sin daño |

- **Stamina.** Cada golpe parado cuesta stamina según el daño, la familia y el ataque (los pesados cuestan el doble
  o el triple). Sin stamina, la guardia se rompe: el ítem no puede bloquear un rato y el jugador queda lento.
- **Parry.** Ventana de 3 a 6 ticks según la familia, desde que la guardia funciona. Subir y bajar la guardia sin
  parar no sirve: la que se sube a menos de 10 ticks de la anterior no tiene parry. Aturde al atacante: lentitud,
  un empujón y, si ataca con Combat, pierde su ataque y no puede atacar en 1 s. Una flecha parada no aturde.
- **Esquiva.** En el suelo y sin estar atacando, o en la recuperación de un ataque, que se corta. Gasta stamina y
  tiene recarga. Un golpe que llega en sus ticks sin daño es una esquiva perfecta.
- Todo se ajusta en `defense.yml`, y la guardia de cada familia en su sección `guard`.

## Maestrías y técnicas

- **Maestría por familia.** Pelear con un arma de Combat da experiencia en su familia: un punto por punto de daño,
  sin pasar de la vida que le quedaba al objetivo, y medio punto por cada punto de vida máxima al matarlo. Nivel
  máximo 30. Cada nivel da un 0,2 % de daño y un 0,5 % menos de stamina, y un punto para el árbol desde el 2.
- **Contra las granjas.** Un mismo objetivo da como mucho 1,5 veces su vida máxima hasta que pasan 10 minutos
  sin sacarle nada, y nadie gana más de 400 por minuto. Jugadores, soportes de armadura, mascotas y criaturas sin IA
  no dan nada; las de spawner, un cuarto. Todo se ajusta en `mastery.yml`.
- **Árbol.** El mismo para todas las familias, con tres ramas (ofensiva, defensa y movilidad): daño, coste de stamina,
  coste de la guardia, ventana de parry, coste de la esquiva y recarga de las técnicas. Cada rama acaba en un remate y
  solo se puede tener uno. Con todo el daño posible, el nivel 30 y el árbol no pasan de un 25 % más.
- **Reiniciar el árbol** devuelve los puntos; se puede una vez cada 24 horas.
- **Desbloqueos.** Cada paso del combo y cada ataque especial pueden pedir un nivel (`mastery`); si no llega, el combo
  se corta ahí y el especial sale como el combo normal. Las técnicas de fábrica piden el nivel 5.
- **Técnicas.** Una por familia, con su recarga (12 a 19 s). En arcos y ballestas no golpean: cargan las próximas
  flechas con más daño y sus efectos. La del báculo lanza el hechizo `frost_burst` de RPGRoll-Magic.
- Se guardan en `plugins/RPGRoll-Combat/mastery/<uuid>.yml`. Otros plugins pueden cambiar o cancelar la experiencia
  con `CombatMasteryEvent`.

## Familias

25 archivos en `combos/` que cubren las 27 familias pedidas: las dagas dobles y las hachas dobles son el
combo `dual` de su familia.

| Familia | Manos | Qué la distingue |
|---|---|---|
| Espada corta | 1 | Tres cortes rápidos y remate ancho |
| Espada larga | 1 | Más alcance; remata de arriba abajo |
| Espadón | 2 | Barre a varios; pesado imparable |
| Daga, dagas dobles | 1 | La más corta y rápida; más daño por la espalda |
| Katana | 2 | Pesado que cruza al enemigo y se carga hasta ×2,2 |
| Estoque | 1 | Estocadas largas a un solo objetivo |
| Sable | 1 | Combo de cuatro cortes y pesado doble |
| Lanza | 2 | El mayor alcance en línea sin ser látigo |
| Alabarda | 2 | Corte amplio, estocada y hachazo |
| Guadaña | 2 | Giros de 360° que atraen |
| Hoz | 1 | Engancha y acerca; pesado que sangra |
| Maza | 1 | Puede ralentizar; conserva el golpe en caída vanilla |
| Martillo de guerra | 2 | Golpes al suelo que levantan; el más lento |
| Hacha de batalla, hachas dobles | 1 | Hachazos de frente |
| Guanteletes | 1 | Directos, gancho y ascendente |
| Garras | 1 | Sangrado y ráfaga de tres |
| Bastón | 2 | Aparta y cierra con molinete |
| Látigo | 1 | 6 bloques de alcance, poco daño; arrastra |
| Escudo ligero | 1 | El escudo vanilla. Empujones; guardia con el parry más largo |
| Escudo pesado | 1 | Sube despacio y gasta poca stamina; golpe al suelo imparable |
| Chakram | 1 | Cortes rápidos; se lanza y vuelve |
| Báculo | 2 | Para los catalizadores de RPGRoll-Magic: golpes de báculo sin quitarle los hechizos |
| Arco largo | 2 | Tensado de 1,5 s; flecha más rápida y dañina |
| Arco corto | 2 | Tensado de 0,6 s; flechas flojas y seguidas |
| Ballesta pesada | 2 | Más daño y atraviesa a uno más |

Bloquean las familias a dos manos (espadón, katana, lanza, alabarda, guadaña, martillo y bastón) y los escudos. Las
de una mano bloquean con un escudo en la otra mano. Tienen contraataque propio la katana, el espadón, el estoque, la
espada larga, la daga, el bastón, la alabarda, la lanza y los dos escudos; las demás contraatacan con su ataque
normal.

## Armas

- **Propias:** una de hierro por familia salvo el báculo, con modelo 3D y receta en la mesa de crafteo (también
  `/rpgcombat give` o `/dar arma:iron_katana`). La maza pide un núcleo pesado, como la del juego. Los modelos necesitan
  SackResourcePack; sin él, cada arma se ve como su material.
- **Especiales:** diez, con su propia técnica o contraataque y hasta un 25 % más de daño que la de hierro:
  espada ígnea (quema), katana del viento (cruza el campo), guadaña espectral (cura un 30 % del daño), martillo
  sísmico (sacude el suelo), lanza glaciar (congela), dagas sombrías (ciega y sangra, ×3 por la espalda), espadón
  del vacío (atrae en 360°), maza del guardián (rompe guardias y no se interrumpe), arco tormentoso (tres flechas que
  queman o congelan) y escudo ancestral (contraataque en onda que cura). Se forjan en la mesa de herrería con la de
  hierro de su familia, que conserva sus encantamientos. Archivos `weapons/special_*.yml`;
  `attacks:` cambia los ataques de la familia solo para esa arma.
- **De RPGRoll-Magic:** el Báculo de Brasas (`ember_staff`) pelea como báculo. Otros catalizadores se añaden en
  `weapons/magic_staffs.yml`.
- **Vanilla:** espadas → espada corta; hachas → hacha de batalla; maza → maza; tridente → lanza; escudo → escudo
  ligero. El arco y la ballesta vanilla siguen siendo vanilla.
- **De RPGRoll-Items:** 21 armas de los packs tienen familia asignada (katana de plasma, sable del corsario,
  martillo de reactor…). Las demás pelean según su material.

## Daño

El golpe es el ataque vanilla completo. El orden y los límites están en
[ARCHITECTURE.md](ARCHITECTURE.md#orden-del-daño). En área, cada objetivo recibe un 15 % menos que el anterior,
con un mínimo del 40 %, y el arma se gasta una sola vez.

A quien no es hostile solo se le golpea si está bajo la mira. Nunca a tus mascotas, ni a los jugadores de tu
team, guild o equipo de scoreboard (salvo `friendly-fire: true`).

## Ritmo de ataque y penetración

- **Ritmo.** La velocidad de ataque del jugador acorta o alarga sus ataques cuerpo a cuerpo: los rasgos del core, Ascension,
  Prisa y Fatiga minera, `attack_speed` de RPGRoll-Items (en %) y cualquier plugin que use el atributo del juego. Lo que suma
  el arma no cuenta: su peso ya lo pone la familia. Entre la mitad y el doble (`combat.yml`, `attack-speed`).
- **Penetración.** `armor_penetration` (en %, de RPGRoll-Items o Ascension) ignora parte de la armadura en los golpes de
  Combat y en las flechas de sus arcos, hasta un 75 % (`damage.max-penetration`).

`/rpgcombat inspect` enseña los dos.

## Menús

`/rpgcombat` (o `/combate`) abre la portada: el arma de la mano, las familias, el arsenal y los controles. La ficha de una
familia enseña sus ataques, con candado lo que pide más maestría, y lleva a su árbol, donde un clic sube un nodo. El
arsenal enseña cómo se hace cada arma. Los fondos dibujados necesitan SackResourcePack y `/srp publish`; sin él salen como
cofres normales (`menus.pack` en `config.yml`).

## Marcadores

Con PlaceholderAPI: `%rpgrollcombat_family%`, `level`, `xp`, `points` (los del arma de la mano) y `stamina`; y de una familia
concreta, `level_<familia>`, `xp_<familia>` y `points_<familia>`.

## Stamina

Con RPGRoll-Extras, la suya. Sin Extras, una propia que se enseña en la barra de acción. Si no alcanza, el
ataque sale a la mitad de daño.

Vuelve a 15 por segundo tras 1 s sin gastar. La de Extras baja mientras peleas: Combat devuelve lo que gastó la pelea
(ataques, guardia, esquivas y lo que Extras quita por estar en combate), y nada más. Se ajusta en `stamina.yml`. Salir y
volver a entrar no la llena, ni recarga las técnicas.

## Comandos

| Comando | Permiso | Por defecto |
|---|---|---|
| `/rpgcombat`, `/rpgcombat weapons [familia]`, `controls`: abren los menús | `rpgcombat.use` | todos |
| `/rpgcombat mastery [familia]`: abre el árbol; `learn <nodo>` y `reset`, por escrito | `rpgcombat.use` | todos |
| `/rpgcombat mastery <familia> set <nivel> [jugador]`, `xp <cantidad> [jugador]` | `rpgcombat.admin.mastery` | op |
| `/rpgcombat give <jugador> <arma> [cantidad]` | `rpgcombat.admin.give` | op |
| `/rpgcombat inspect` | `rpgcombat.admin.inspect` | op |
| `/rpgcombat debug` | `rpgcombat.admin.debug` | op |
| `/rpgcombat reload` | `rpgcombat.admin.reload` | op |

También responde a `/combate` y `/combat`, con los subcomandos en español y portugués.

## Lo que todavía no hace

Guardia con las armas de RPGRoll-Items y las vanilla (solo con escudo) y fijación de objetivo. Tampoco anima el cuerpo entero: el diseño (§10.3) dice por qué. Lo demás va
en las entregas siguientes del [diseño](../superpowers/specs/2026-12-04-rpgroll-combat-design.md).
