# RPGRoll Combat — estado

Actualizado: 2026-12-08. Diseño: [2026-12-04-rpgroll-combat-design.md](../superpowers/specs/2026-12-04-rpgroll-combat-design.md).

## Fases del encargo

| Fase | Estado |
|---|---|
| 1. Auditoría | Hecha, leyendo el código. Está en el diseño |
| 2. Motor de ataques | Código, pruebas automáticas y banco con bots en Paper 26.1.2 (2026-12-04) |
| 3. Familias y combos | 27 de 27. Las de distancia, el chakram y el báculo (entrega 0.3, 2026-12-08): código, pruebas automáticas y banco con bots: 11 de 11 (2026-12-08) |
| 4. Defensa y stamina | Entrega 0.2 (2026-12-05): guardia, parry, contraataque, ruptura y esquiva. Código, pruebas automáticas y banco con bots: 13 de 13 (2026-12-05) |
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
- defensa (0.2): parada con arma y con escudo, ángulo, retraso de la guardia, parry y su ventana, recarga del parry,
  coste por familia y por ataque, ruptura, proyectiles; doble toque, recarga y ticks sin daño de la esquiva, esquiva
  perfecta y lados según hacia dónde se mira; aturdimiento en cualquier fase; el contraataque elige el `counter` y
  multiplica el daño; solo bloquean las familias a dos manos y los escudos;
- distancia (0.3): curva de tensado y la sección `ranged`; trayectoria del chakram (ida, tope, choque, vuelta
  siguiendo al jugador, rendirse) y un golpe por objetivo en cada sentido; catalizadores de Magic reconocidos
  después de Items y antes del material, y que los catalizadores mapeados existen en Magic;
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

Defensa (0.2), mismo banco el 2026-12-05 con el jar de desarrollo de Combat 0.2.0 y dos bots (`Defensor` y
`Atacante`); el atacante pega con el puño y Fuerza II (7 de vanilla, sin pasar por Combat), salvo donde se dice.
13 de 13 comprobaciones pasan (`scripts/qadefensa.js`, `resultados/qadefensa.json`). La batería del motor de la 0.1
(`qa1.js`) vuelve a pasar con la 0.2, y el paso del mundo desactivado se repitió aparte (`qamundo.js`) porque en la
pasada completa la recarga se colgó en el disco (ver trampas).

| Qué | Cómo | Resultado |
|---|---|---|
| Guardia de katana de frente | Guardia en alto 1 s, golpe de 7 | BLOCK: para 4,2 (60 %), cobra 6,3 de stamina; pierde 2,8 de vida |
| Guardia por la espalda | El defensor mira hacia el otro lado | Sin guardia; pierde 7 |
| Parry | Golpe 120 ms después de levantar la guardia | PARRY: sin daño; el atacante, lento y avisado («¡Te han parado el golpe!»); barra «¡Parada!» |
| Contraataque tras el parry | El defensor baja la guardia y ataca | «Contraataque»: 7 → 12,6 (×1,8 = ataque 1,5 × bono de contraataque 1,5 × PvP 0,8) |
| Recarga del parry | Bajar y subir la guardia en 100 ms y recibir el golpe | BLOCK, no PARRY |
| Ruptura | Stamina 3 y golpe que cuesta 6,3 | BREAK; lentitud, barra «¡Guardia rota!», el arma no se puede volver a levantar y el golpe siguiente entra entero |
| Pesado contra la guardia | Martillo de guerra: golpe normal y pesado | Coste por punto parado 1,5 y 4,5 (`guard-damage: 3`) |
| Escudo vanilla | Guardia en alto 1 s | Vanilla lo para todo (7), Combat cobra 10,5 de stamina; vida intacta |
| Escudo vanilla: parry | Golpe 400 ms después de levantarlo (tarda 5 ticks en subir) | PARRY |
| Escudo pesado de Combat | Guardia en alto 1,2 s | Lo para todo (7) y cobra 6,3 (coste ×0,6) |
| Flecha contra la guardia | `summon arrow` de frente con la katana en alto | BLOCK: para 3 de 5 |
| Esquiva | Doble toque de A con `player_input` | El servidor manda 0,9 hacia el oeste (la izquierda mirando al norte) y 0,2 hacia arriba; cobra 15 de stamina más el gasto de Extras |
| Esquiva perfecta | Golpe en plena esquiva | Sin daño; barra «¡Esquiva perfecta!» y contraataque (12,6) |

Distancia y báculo (0.3), mismo banco el 2026-12-08 con el jar de desarrollo de Combat 0.3.0, y además core 1.1.11 y
Magic 1.1.13 de desarrollo compilados del mismo árbol; un bot (`Arquero`). 11 de 11 comprobaciones pasan
(`scripts/qa03.js`, `resultados/qa03.json`). `qa1.js` vuelve a pasar (salvo el aviso de red de Yggdrasil, del
entorno). `qadefensa.js` da 13 de 13 sin core ni Magic; con el core instalado da 9 de 13: la guardia calcula lo
mismo en el debug, pero el jugador pierde menos vida porque las defensas del core se aplican después, y la esquiva
sale con su velocidad pero la regeneración de stamina tapa el cobro. No es un fallo de Combat; core y Magic quedan
en `server/plugins-off/core-magic`.

| Qué | Cómo | Resultado |
|---|---|---|
| Tensado propio del arco corto | Tensar 0,8 s y 0,3 s | Potencia 1 (daño base 1,4, velocidad 2,7) y 0,42–0,5: `getActiveItemUsedTime()` sirve al disparar |
| Tensado propio del arco largo | Tensar 0,8 s y 1,7 s | 0,45 (vanilla ya estaría a tope) y 1 (daño 2,3, velocidad 3,6); cobra 6 de stamina |
| Sin tensar | Soltar a los 100 ms | No dispara ni gasta la flecha |
| Ballesta pesada | Dos zombis en fila | Daño base 3, potencia 1; la flecha hiere a los dos |
| Multidisparo | Ballesta pesada con Multidisparo | Tres flechas, un cobro de 8 |
| Chakram | Zombi a 6 bloques | Un `ItemDisplay` en vuelo; golpe a la ida (4,4) y a la vuelta (2,4, el segundo de un área); desaparece al volver |
| Chakram contra un muro | Piedra a 3 bloques, zombi detrás | No golpea; vuelve en 0,3–0,4 s |
| Chakram y cambio de ranura | Cambiar de ranura en pleno vuelo | El vuelo acaba al momento y se puede lanzar otra vez |
| Báculo de Brasas con Magic | Grimorio, `/magic select fireball`, clic izquierdo al aire hacia un zombi a 3,6 bloques | Estocada `jab`: daño 4 × 0,8 = 3,2 |
| Hechizo de clic izquierdo | `/magic select flame_dash` y el mismo clic | Sin golpe de Combat; Magic lanza la Embestida Ígnea (queda en recarga) |

Trampas del banco, para la próxima vez:

- `team` lo cambia RPGRoll-Guilds: por RCON hay que escribir `minecraft:team`, y `join` acepta un solo nombre.
- La sed y el estrés de Extras bajan con el bot conectado mucho rato y dan debilidad (−4 al vanilla).
- El contenedor `combat-qa` usa los puertos 25695 y 25696: el 25685 lo tomó el banco de Dungeons.
- `kill @e` sin jugadores dentro no ve las entidades de los chunks descargados.
- mineflayer manda los ids viejos de `entity_action`: el sprint hay que mandarlo a mano (`actionId: 1`).
- Un `swingArm` con la criatura dentro del alcance vanilla no ataca: el cliente real mandaría un paquete de
  ataque. Para probar el clic al aire, la criatura tiene que estar más lejos.
- El jar del banco se compila con `./gradlew :combat:jar -Prpgroll.dev=true`; sin la propiedad, la licencia lo
  deshabilita aunque el servidor arranque con `-Drpgroll.devmode=true`.
- Norton revisa los archivos del montaje de Windows: el primer arranque tras reiniciar Docker se quedó minutos leyendo
  `libraries/.../sqlite-jdbc` y una recarga tardó 65 s abriendo YAML (vigilancia de Paper, bots y RCON caídos). Al
  repetir, la caché ya está caliente y la recarga tarda menos de 1 s.
- En 26.1 la regla es `natural_health_regeneration`; con ella activa, la saturación cura entre golpe y golpe y la
  vida no cuadra.
- Paper manda la barra de acción con su propio paquete (`action_bar`), que mineflayer no lee: hay que escucharlo en
  `bot._client`.
- mineflayer no aplica a su propio jugador la velocidad que manda el servidor: la esquiva se comprueba con el paquete
  `entity_velocity`, no con la posición.
- mineflayer no sabe leer el componente `blocks_attacks` de los escudos de Combat («Chunk size … partial packet»).
  Es un aviso del bot; el servidor no se queja.
- Un contraataque puede matar al bot atacante, y al morir pierde la Fuerza: curarlo y dársela antes de cada golpe.
- `/rpgcombat debug` alterna: un bot que ya lo tenía encendido de otra pasada lo apaga.
- La stamina de Extras se regenera a golpes de +8: para medir un cobro hay que leerla justo antes y quedarse con lo
  más bajo de los 300 ms siguientes.
- Una ballesta cargada dispara al pulsar el clic derecho, no al soltarlo.
- Con el báculo pasa como con el resto: un objetivo dentro del alcance vanilla (3) no deja clic al aire.
- El core (RPGRoll) cambia la vida que se pierde: sus defensas van después de Combat. `qadefensa.js` espera un
  servidor sin core.

## Banco de pruebas pendiente

00. **Distancia y báculo (0.3) con un cliente real.** Cómo se ve el chakram girando en vuelo, que el clic derecho
    en un bloque que se usa (una puerta) no lo lance, y la recarga del ítem en la barra.
0. **Defensa (0.2) con un cliente real.** Que el arma propia se levante con el clic derecho y se vea en guardia;
   que la guardia rota baje sola; que la esquiva mueva al jugador (los bots no aplican la velocidad); el sonido y las
   partículas. Con bots falta: el hacha que desarma el escudo (`axe-disable`), la durabilidad que gasta la guardia
   del arma y un escudo en la mano izquierda.
1. 26.3 con un cliente de verdad (los bots no entran en 26.3).
2. Tirar un ítem con la tecla Q con un cliente real: el cliente también mueve el brazo. Con un arma de Combat en la
   mano no debería pasar nada: al tirarla, la mano queda vacía.
3. GrimAC y otros anticheat.
4. Región protegida (WorldGuard), maza cayendo y que el arma se rompa en plena preparación.

## Antes de vender

- Darlo de alta en la tienda y poner su id en `licensing.properties` (ahora `combat=0`).
- Modelos, recetas y página de documentación.
- Publicar Lib, Items y Combat juntos.
