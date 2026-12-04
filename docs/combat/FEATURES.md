# RPGRoll Combat — qué hace

Versión 0.1.0. Lo de esta página está en el código, con pruebas automáticas, y se probó con bots en un servidor
de pruebas el 2026-12-04. Lo que se probó y lo que falta está en [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md).

## Ataques

| Cómo se hace | Qué sale |
|---|---|
| Clic izquierdo, varias veces | El combo de la familia, golpe a golpe |
| Agachado + clic | Ataque pesado; cuanto más tiempo agachado, más daño, hasta su tope |
| Corriendo + clic | Ataque en carrera |
| En el aire + clic | Ataque de salto |
| Cayendo más de 1,5 bloques + clic | Ataque descendente |
| Un arma de la misma familia en cada mano | Combo doble (dagas y hachas) |

Cada ataque tiene preparación, impacto y recuperación, en ticks del servidor. Un clic al final de un ataque se
guarda y encadena el siguiente. Recibir un golpe durante la preparación lo corta, salvo en los ataques
imparables de las armas pesadas.

Las formas de impacto son tres: corte en sector (hasta 360°), estocada en línea y golpe al suelo. Un ataque
puede dar varios impactos, empujar, atraer, levantar, impulsar al atacante, pegar más por la espalda y dejar un
estado o una poción.

## Familias

18 archivos en `combos/` que cubren 20 de las 27 familias pedidas: las dagas dobles y las hachas dobles son el
combo `dual` de su familia.

| Familia | Manos | Qué la distingue |
|---|---|---|
| Espada corta | 1 | Tres cortes rápidos y remate ancho |
| Espada larga | 1 | Más alcance; remata de arriba abajo |
| Espadón | 2 | Barre a varios; pesado imparable |
| Daga, dagas dobles | 1 | La más corta y rápida; más daño por la espalda |
| Katana | 2 | Pesado que cruza al enemigo y se carga hasta ×1,8 |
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

Faltan: báculo, chakram, arco largo, arco corto, ballesta pesada, escudo ligero y escudo pesado.

## Armas

- **Propias:** una de hierro por familia (`/rpgcombat give`, o `/dar arma:iron_katana`). Usan el aspecto de la
  espada, el hacha o la maza de hierro: todavía no tienen modelo ni receta.
- **Vanilla:** espadas → espada corta; hachas → hacha de batalla; maza → maza; tridente → lanza.
- **De RPGRoll-Items:** 21 armas de los packs tienen familia asignada (katana de plasma, sable del corsario,
  martillo de reactor…). Las demás pelean según su material.

## Daño

El golpe es el ataque vanilla completo. El orden y los límites están en
[ARCHITECTURE.md](ARCHITECTURE.md#orden-del-daño). En área, cada objetivo recibe un 15 % menos que el anterior,
con un mínimo del 40 %, y el arma se gasta una sola vez.

A quien no es hostile solo se le golpea si está bajo la mira. Nunca a tus mascotas, ni a los jugadores de tu
team, guild o equipo de scoreboard (salvo `friendly-fire: true`).

## Stamina

Con RPGRoll-Extras, la suya. Sin Extras, una propia que se enseña en la barra de acción. Si no alcanza, el
ataque sale a la mitad de daño.

## Comandos

| Comando | Permiso | Por defecto |
|---|---|---|
| `/rpgcombat weapons [familia]`, `controls` | `rpgcombat.use` | todos |
| `/rpgcombat give <jugador> <arma> [cantidad]` | `rpgcombat.admin.give` | op |
| `/rpgcombat inspect` | `rpgcombat.admin.inspect` | op |
| `/rpgcombat debug` | `rpgcombat.admin.debug` | op |
| `/rpgcombat reload` | `rpgcombat.admin.reload` | op |

También responde a `/combate` y `/combat`, con los subcomandos en español y portugués.

## Lo que todavía no hace

Bloqueo direccional, parry, contraataque, ruptura de guardia, esquivas, fijación de objetivo, maestrías,
habilidades, armas especiales, forja, recetas, modelos propios, animaciones de cuerpo entero y menús. Van en las
entregas siguientes del [diseño](../superpowers/specs/2026-12-04-rpgroll-combat-design.md).
