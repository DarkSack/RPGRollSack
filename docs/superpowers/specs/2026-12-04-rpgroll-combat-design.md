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
| 0.3 | Arcos, ballesta, chakram y báculo con Magic | resto de la 3 |
| 0.4 | Maestrías, habilidades y armas especiales | 5 |
| 0.5 | Modelos, animaciones, forja y recetas | 6 |
| 0.6 | Menús, integraciones restantes y atributos (`attack_speed`, penetración) | 7 y §6 |
| 1.0 | Balance, carga, seguridad y tienda | 9 |

Bedrock (fase 8): aplazado. Sack dejó Bedrock de lado el 2026-11-16. El prompt lo pide; se retoma cuando
Sack lo confirme.

## 6. Riesgos

- **Sin compensación de latencia en la 0.1.** El servidor mira dónde están los objetivos en el tick del
  impacto. Con mucho ping el jugador nota el golpe tarde. Se mide en el banco antes de decidir.
- **El cliente mueve el brazo al instante.** Por eso las preparaciones ligeras son de 2 a 4 ticks.
- **Lanzas vanilla (26.x).** Atacan por otro camino (perforación) sin evento de Paper previo. No están en
  el mapeo de fábrica.
- **Lib e Items cambian.** Combat, Items y Lib se publican juntos.
