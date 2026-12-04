# RPGRoll Combat — estado

Actualizado: 2026-12-04. Diseño: [2026-12-04-rpgroll-combat-design.md](../superpowers/specs/2026-12-04-rpgroll-combat-design.md).

## Fases del encargo

| Fase | Estado |
|---|---|
| 1. Auditoría | Hecha, leyendo el código. Está en el diseño |
| 2. Motor de ataques | Código, pruebas automáticas y banco con bots en Paper 26.1.2 (2026-12-04) |
| 3. Familias y combos | 20 de 27, con un arma de hierro propia cada archivo. Faltan las de distancia, el báculo y los escudos |
| 4. Defensa y stamina | Solo la stamina de los ataques |
| 5. Maestrías y habilidades | Sin empezar |
| 6. Fabricación y modelos | Sin empezar |
| 7. Integraciones | Items, Extras, Effects y Guilds probados en el banco |
| 8. Java y Bedrock | Java: bots de mineflayer en 26.1.2; 26.3 solo arranque y comandos. Bedrock, aplazado |
| 9. Balance, seguridad y lanzamiento | Sin empezar |

## Qué está comprobado y cómo

Pruebas automáticas, sin servidor:

- geometría de los tres tipos de impacto, espalda y elección de objetivos;
- tiempos: preparación, impactos múltiples, recuperación, clic guardado, combo, interrupción y carga;
- orden del daño, una sola multiplicación por objetivo, barrido cancelado, empujón y atracción;
- stamina propia;
- el contenido de fábrica: carga sin avisos, no hay dos familias con los mismos movimientos, los estados y los
  ítems que nombra existen, y el daño por segundo de las armas de hierro está entre 7 y 12 (la espada vanilla
  da 9,6);
- los tres idiomas tienen las mismas claves y el código no usa ninguna que falte;
- permisos del comando;
- en Items, el bono proporcional y la durabilidad en área.

Banco con servidor (2026-12-04, `E:\Dev\scratchpad\combat-qa-20261204`, jars de desarrollo de Lib 1.1.14,
Items 1.1.13, Extras 1.1.12, Effects 1.1.9, Guilds 1.1.12 y Combat 0.1.0). 45 de 45 comprobaciones pasan;
los scripts están en `scripts/` y los resultados en `resultados/`.

| Qué | Cómo | Resultado |
|---|---|---|
| Un clic, un golpe, con la carga vanilla completa | Bot en 26.1.2, `/rpgcombat debug` | Espada corta: vanilla 6, con el ataque 4,8 |
| Combo y spam de clics | 3 clics; 20 clics en 1,2 s | slash → backslash → finisher; el spam da 3 golpes |
| Clic al aire con más alcance que vanilla | Lanza a 4 bloques | Estocada que acierta |
| Área con caída por objetivo | Espadón contra 3 zombis | 10 → 8,5 → 7; el aldeano de al lado no recibe |
| Durabilidad en área | Mismo barrido | El arma pierde 1 |
| Pesado cargado | Maza recién agachado y tras 1,6 s | 7,36 → 8,96 (×1,4 a carga completa) |
| Carrera, salto | Bot esprintando y saltando | «En carrera», «De salto» |
| Atracción y elevación | Remate del látigo; pesado del martillo | Arrastra 5 bloques; levanta 1,8 bloques |
| Hacha contra un tronco | Picar el tronco y la tierra | El tronco se tala sin atacar; la tierra ataca |
| Cambiar de arma, morir o desconectarse en la preparación | Bot | No sale el golpe; sin errores |
| Aliados | Equipo de scoreboard sin fuego amigo; team de Guilds | No reciben; fuera del equipo, sí |
| Mascota propia y aldeano | Perro sentado y aldeano en el arco | No reciben |
| Mundo desactivado | `disabled-worlds` y `/rpgcombat reload` | Vuelve el golpe vanilla |
| Stamina de Extras | Leerla cada 40 ms | Cobra 7 al clic; no cobra los 2 por golpe de Extras |
| Stamina propia (sin Extras) | Solo Lib y Combat | Barra de acción; agotada, el ataque sale a la mitad |
| Estados de Effects y pociones | Garras y maza | Sangrado (−1 por segundo) y lentitud |
| Paper 26.3 | Arranque y RCON | Carga limpia de los seis plugins; `weapons`, `reload` y `/combate armas` |
| Carga | 5 bots barriendo a 50 zombis durante 20 s | 475 golpes; mspt medio de 3,0 a 4,8 ms (máximo 44,8) |

Trampas del banco, para la próxima vez:

- `team` lo cambia RPGRoll-Guilds: por RCON hay que escribir `minecraft:team`, y `join` acepta un solo nombre.
- La sed y el estrés de Extras bajan con el bot conectado mucho rato y dan debilidad (−4 al vanilla).
- El contenedor `combat-qa` usa los puertos 25695 y 25696: el 25685 lo tomó el banco de Dungeons.
- `kill @e` sin jugadores dentro no ve las entidades de los chunks descargados.
- mineflayer manda los ids viejos de `entity_action`: el sprint hay que mandarlo a mano (`actionId: 1`).
- Un `swingArm` con la criatura dentro del alcance vanilla no ataca: el cliente real mandaría un paquete de
  ataque. Para probar el clic al aire, la criatura tiene que estar más lejos.

## Banco de pruebas pendiente

1. 26.3 con un cliente de verdad (los bots no entran en 26.3).
2. Tirar un ítem con la tecla Q con un cliente real: el cliente también mueve el brazo. Con un arma de Combat en la
   mano no debería pasar nada: al tirarla, la mano queda vacía.
3. GrimAC y otros anticheat.
4. Región protegida (WorldGuard), maza cayendo y que el arma se rompa en plena preparación.

## Antes de vender

- Darlo de alta en la tienda y poner su id en `licensing.properties` (ahora `combat=0`).
- Modelos, recetas y página de documentación.
- Publicar Lib, Items y Combat juntos.
