# RPGRoll Combat — estado

Actualizado: 2026-12-23. Diseño: [2026-12-04-rpgroll-combat-design.md](../superpowers/specs/2026-12-04-rpgroll-combat-design.md).

## Fases del encargo

| Fase | Estado |
|---|---|
| 1. Auditoría | Hecha, leyendo el código. Está en el diseño |
| 2. Motor de ataques | Código, pruebas automáticas y banco con bots en Paper 26.1.2 (2026-12-04) |
| 3. Familias y combos | 27 de 27. Las de distancia, el chakram y el báculo (entrega 0.3, 2026-12-08): código, pruebas automáticas y banco con bots: 11 de 11 (2026-12-08) |
| 4. Defensa y stamina | Entrega 0.2 (2026-12-05): guardia, parry, contraataque, ruptura y esquiva. Código, pruebas automáticas y banco con bots: 13 de 13 (2026-12-05) |
| 5. Maestrías y habilidades | Entrega 0.4 (2026-12-08): maestrías por familia, árbol, técnicas (tecla F) y 10 armas especiales. Código, pruebas automáticas y banco con bots: 12 de 12 (2026-12-08) |
| 6. Fabricación y modelos | Entrega 0.5 (2026-12-23): 34 modelos, tensado y guardia dibujados, 24 recetas de mesa y 10 de herrería. Probada con bots en 26.1.2, y con cliente en 26.3 |
| 7. Integraciones y menús | Items, Extras, Effects y Guilds probados en el banco. Entrega 0.6 (2026-12-23): siete menús dibujados, ritmo de ataque, penetración de armadura y marcadores: código, pruebas automáticas y banco con bots: 29 de 29, y los siete menús vistos con cliente en 26.3 |
| 8. Java y Bedrock | Java: bots de mineflayer en 26.1.2; 26.3 solo arranque y comandos. Bedrock, aplazado |
| 9. Balance, seguridad y lanzamiento | Entrega 0.7 (2026-12-23): balance, carga, WorldGuard, core y Ascension, probados con bots; GrimAC, con bots y con cliente. Entrega 1.0 (2026-12-23): a la venta en shop.sackito.online a 14.99 USD / 299.99 MXN, con ficha, documentación e Items 1.1.15 |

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
- maestrías y técnicas (0.4): curva de nivel, árbol (requisitos, puntos por rama, un solo remate), tope de
  experiencia por objetivo y por minuto, que la experiencia no pase de la vida que le quedaba al objetivo, que
  jugadores, soportes, mascotas y criaturas sin IA no den nada y las de spawner den un cuarto, guardado atómico en
  YAML, combos y especiales que se cortan donde la maestría no llega, la técnica de cada familia (con maestría y
  recarga) y las 10 armas especiales (un 25 % más de daño que la de hierro como mucho);
- balance (0.7): en todas las familias, el pesado cargado rinde al menos el 70 % del combo y la técnica al menos el 120 %
  (los escudos, el 100 %); tras un corte hay ticks sin otro; a la stamina de Extras se le devuelve lo gastado y nunca más;
- guardado de la maestría (0.7): un archivo ilegible no se sobrescribe, los guardados se escriben en orden, reentrar lee
  el que está pendiente y apagar los vacía;
- permisos del comando;
- en Items, el bono proporcional y la durabilidad en área.
- modelos y recetas (0.5): cada arma propia tiene en el jar su definición, sus modelos y sus texturas; los arcos se
  dibujan al ritmo de su familia; todas se pueden hacer, sin dos recetas iguales ni del revés; la maza pide su núcleo;
  una receta mal escrita dice qué arma y por qué; sin el pack no se pone un modelo nuestro.
- menús, ritmo y penetración (0.6): cada botón está donde lo dibuja el fondo, el árbol de fábrica coincide con su dibujo y
  uno más grande no pisa los botones; todos los modelos que piden los menús están en el jar; la consola recibe texto y el
  jugador, el menú; un 5 % de ritmo se cobra entero a lo largo de cien ataques; la penetración respeta lo que paró la guardia
  y recalcula Protección y la absorción; en Items, la penetración ignora `defense` y no `resistance`.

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

Maestrías y técnicas (0.4), mismo banco el 2026-12-08 con el jar de desarrollo de Combat 0.4.0, core 1.1.11 y
Magic 1.1.13; un bot (`Maestro`). 12 de 12 comprobaciones pasan (`scripts/qa04.js`, `resultados/qa04.json`). `qa1.js`
da 15 de 16 (solo falla el aviso de red de Yggdrasil, del entorno) y `qa03.js` 11 de 11. El banco tuvo que ir en una
copia del contenedor, `combat-qa2` (puertos 25715 y 25716), porque `utilities-qa-mdb` tenía los de siempre; `lib.js`
lee `CONT`, `GAME_PORT` y `RCON_PORT` del entorno.

| Qué | Cómo | Resultado |
|---|---|---|
| Técnica bloqueada | Espada larga con maestría 1, tecla F (`block_dig` estado 6) | Aviso «pide maestría 5» y el arma sigue en la mano derecha |
| Técnica y recarga | Maestría 5, F dos veces contra un zombi | `crescent` (7 → 14,6); la segunda, barra «Técnica lista en 13,8 s» y sin golpe |
| Agachado + F | Agachado, F | El arma pasa a la mano izquierda |
| Sin IA no da experiencia | Golpe a un zombi con `NoAI` | 0 de experiencia |
| Tope por objetivo | 12 golpes a un zombi con IA de 40 de vida, curado entre golpe y golpe (89,5 de daño) | 60 de experiencia (1,5 × 40) |
| Subida de nivel | `/rpgcombat mastery katana xp 150` | «¡Maestría de Katana: nivel 2! Puntos libres: 1» |
| Árbol | `learn` ferocity, edge ×3, ferocity, bulwark con 4 puntos | Pide el nodo anterior, rangos 1–3, rango 1 y «No te quedan puntos» |
| Reinicio | `reset` dos veces | Devuelve 4 puntos; el segundo, «No tienes puntos puestos» |
| Guardado | Salir y volver a entrar | `mastery/<uuid>.yml` con las dos familias; nivel 7 al volver |
| Arco tormentoso | F y cuatro disparos | Las tres primeras flechas con daño base 3,48 (×1,5) y brillo; la cuarta, 2,32 y sin brillo |
| Guadaña espectral | F con 17,8 de vida | `soul_harvest` hace 17,9 y deja al jugador en 20 |
| Báculo con Magic | F con el Báculo de Brasas | `arcane_nova` golpea a uno y Magic pone en recarga el Estallido de Escarcha |

El banco encontró un fallo, ya arreglado: los ataques especiales se llamaban siempre como su clave (`technique`,
`heavy`) aunque el YAML les diera `id`. Ahora se respeta el `id` (con prueba en MovesetParserTest).

Segunda pasada el 2026-12-09, mismo banco y mismos jars; dos bots (`Maestro` ataca y `Diana` hace de blanco
jugador). 10 de 10 comprobaciones pasan (`scripts/qa04b.js`, `resultados/qa04b.json`):

| Qué | Cómo | Resultado |
|---|---|---|
| Tope por minuto | Mandoble con Fuerza V contra cuatro zombis con IA de 100 de vida (150 cada uno) en 34 s | 400,4 de experiencia |
| Spawner | Zombi salido de un bloque generador, un golpe de 6,54 | 2 de experiencia (la cuenta redondea; sin el ×0,25 serían 7) |
| Espada ígnea | F contra Diana | `flame_crescent` le pone Quemadura de Effects |
| Lanza glaciar | F contra Diana | `frost_lance`: Lentitud III siempre y Congelación de Effects |
| Katana del viento | F contra un zombi a 6 bloques | `gale_draw` lo alcanza y el servidor manda al jugador 1,8 hacia delante |
| Dagas sombrías | F de frente y por la espalda | `umbral_strike` 8,06 y 24,19 (×3,00); el zombi queda ciego |
| Martillo sísmico | Cuatro zombis alrededor, uno detrás a 4 bloques | `tremor` golpea a los cuatro y los deja lentos |
| Espadón del vacío | Zombis con IA a 4 bloques delante y 3 detrás | `void_maelstrom` golpea a los dos y los acerca (de 64,5 a 61,9 y de 57,5 a 61,3) |
| Maza del guardián | Diana en guardia con la katana | Un golpe normal: BLOCK (stamina 6,9); la técnica: BREAK (stamina 95,2) |
| Escudo ancestral | Parry a un puñetazo de Diana y contraataque | `ancestral_wave` hace 11,24 y cura 2,91 (25 % = 2,81, con la vida del core) |

Lo que quedaba de la 0.2 con bots, el mismo día (`scripts/qa02b.js`, `resultados/qa02b.json`), 4 de 4:

| Qué | Cómo | Resultado |
|---|---|---|
| Hacha contra el escudo ligero | Hacha de hierro vanilla contra la guardia alta | Escudo desarmado 120 ticks (100 × 1,2) |
| Hacha contra el escudo pesado | Igual | 50 ticks (100 × 0,5) |
| Durabilidad de la guardia | Katana en guardia, un puñetazo parado | El daño del ítem pasa de 0 a 1 |
| Escudo en la mano izquierda | Espada larga en la derecha y escudo vanilla en la izquierda | BLOCK con stamina 10,5 y, al subirlo justo, PARRY |

No hizo falta cambiar código: los fallos de la primera pasada eran del banco (trampas de abajo). `qa04.js` repetido
después: 12 de 12. Antes de borrar los archivos de maestría, su reinicio contestó «Podrás volver a reiniciarlo en
7.8 h»: la espera de 24 h del día anterior sobrevivió al reinicio del servidor.

Cliente real (Minecraft 26.3 de Sack, manejado por Claude con permiso de Sack), el 2026-12-09, con el banco en Paper
26.3 build 262; antes se guardó una copia del mundo de 26.1.2 y después se restauró.

**Fallo encontrado y arreglado:** en 26.3 ningún arma de Combat se podía crear (`/rpgcombat give` →
`NoSuchFieldError: DataComponentTypes ... SWING_ANIMATION` en `WeaponItems.create`). 26.3 renombró el componente
`swing_animation` a `attack_animation`, y Combat se compila contra la API de 26.1. Ahora `SwingComponent` lo busca
por su clave en el registro (primero el nombre nuevo), con `SwingComponentTest`. Comprobado en los dos: la lanza lleva
`attack_animation {stab, 8}` en 26.3 y `swing_animation {stab, 8}` en 26.1.2. La katana no enseña el componente en
ninguno porque su `whack 6` es el valor por defecto del ítem. Con el jar nuevo, `qa04.js` en 26.1.2 da 12 de 12.

| Qué | Cómo | Resultado |
|---|---|---|
| Tecla F real | Espada larga con maestría 5, F contra un zombi | Sale `crescent` (7,28 → 15,16), brazo y partículas de barrido; el arma sigue en la derecha |
| Recarga en la barra | F otra vez enseguida | «Técnica lista en 9.4 s» |
| Técnica bloqueada | Maestría 1, F | Aviso en el chat y el arma no se mueve |
| Sonido | Subtítulos activados un momento (luego se dejaron como estaban) | «Ataque con barrido» al lanzar la técnica |
| Esquiva | Doble toque de A con la katana | El jugador se mueve 3,9 bloques a la izquierda (un toque de andar: 0,2) |
| Chakram en vuelo | Clic derecho al aire | El `ItemDisplay` gira (tres fotogramas con caras distintas) y la ranura enseña la recarga |
| Chakram contra una puerta | Clic derecho mirando una puerta de roble | La puerta se abre y no sale ningún chakram |
| Tecla Q | Espada larga en la mano, Q | El arma cae, la mano queda vacía y no sale ningún golpe |

Sin probar con el cliente, porque la herramienta no puede mantener pulsado el clic derecho ni sostener Mayús mientras
pulsa F: la guardia del arma a la vista, la guardia rota que baja sola, el parry con su sonido, y agachado + F.
Detalle menor: la barra escribe «9.4 s» con punto, no con coma.

Modelos y recetas (0.5), el 2026-12-23, con los jars de desarrollo de Combat 0.5.0 y Lib 1.1.17, SackResourcePack
1.1.10 y Recipes 1.1.9. No hizo falta cambiar código del plugin. `scripts/qa05.js`, dos bots en 26.1.2: 14 de 14 con
SackResourcePack y 14 de 14 sin él (`SIN_PACK=1`).

| Qué | Cómo | Resultado |
|---|---|---|
| Recetas de mesa | Las 24, puestas a mano en la mesa | Cada una da su arma con su modelo y gasta lo justo |
| Forja | Las 10, en la mesa de herrería | Cada una da su especial y gasta uno de cada |
| Forja con uso | Katana gastada, con filo III y nombre | La del viento conserva las tres cosas |
| Lo que no vale | Lingote con nombre, daga en vez de katana, espada de hierro normal | Sin resultado |
| Armas propias de ingrediente | Dos espadas largas juntas, arco largo para un dispensador, crafteador automático | Sin resultado; con las normales, sí |
| Arma sin modelo | Katana sin `item_model`, cambiar de ranura | Toma el suyo; sin el pack, lo pierde |
| Recargas | `/rpgcombat reload` y `/minecraft:reload` | Siguen las recetas; `/recetas mano` enseña la de la katana una sola vez |
| Pack | `/srp publish` y leer el zip | Las 34 definiciones, 51 modelos y 48 texturas; 791 KB |
| Paper 26.3 | `scripts/qa05-263.js`, 24 crafteadores por RCON en un mundo nuevo | 24 de 24, y siguen tras las dos recargas |

Sin regresiones: `qa04.js` 12 de 12 y `qa03.js` 11 de 11 con core y Magic; `qadefensa.js` 13 de 13 y `qamundo.js` 2 de
2 sin ellos. `qa1.js` da 15 de 16: el fallo es un error de Extras en el registro (trampa de abajo).

Modelos con cliente (Minecraft 26.3, el de pruebas, con permiso de Sack), el mismo día, en un Paper 26.3 con Lib, Combat
0.5.0 y SackResourcePack. Capturas en `E:/Dev/scratchpad/combat-qa-20261204/resultados/cliente05`. Sin cambios de código.

| Qué | Cómo | Resultado |
|---|---|---|
| Los 34 modelos | Barra, primera persona, y maniquíes con el arma en la mano y otra en el suelo | Todos cargan, sin cubos morados, agarrados por el mango |
| Escudos en reposo | Al lado del escudo vanilla | La misma pose: el vanilla también va tumbado junto al brazo |
| Guardia | Mantener el clic derecho con 12 armas | El arma se cruza delante en primera persona y el brazo se levanta en tercera; los escudos cubren el cuerpo |
| Tensado | Arco largo, corto, tormentoso y ballesta | La cuerda y la flecha retroceden; la ballesta queda cargada con su flecha |
| Chakram | Clic derecho al aire | Vuela tumbado, como un disco |
| Herrería | Katana a media vida, vara de brisa y fragmento de netherita | Da la del viento con su desgaste, y la flecha **no** sale tachada |

En guardia, la alabarda, la guadaña y el bastón quedan bajos: la barra tapa parte de la cabeza. No estorba y se deja así.

Menús, ritmo y penetración (0.6), el 2026-12-23, con los jars de desarrollo de Combat 0.6.0, Items 1.1.14 y Lib 1.1.17,
core 1.1.11, SackResourcePack 1.1.10 y PlaceholderAPI 2.12.3, sobre la configuración que dejó la 0.5 (se actualizó sola al
arrancar). `scripts/qa06.js`, hasta cinco bots a la vez en 26.1.2: 29 de 29.

| Qué | Cómo | Resultado |
|---|---|---|
| Comandos | Un jugador sin permisos, los siete | Cada uno abre su menú con su fondo; la consola recibe texto |
| No se saca nada | Nueve tipos de clic y un arrastre en cinco menús, con tierra en el inventario | Ni entra, ni sale, ni cae nada |
| Fichas y recetas | Las 25 familias y las 34 armas | Todas abren, con textos completos y su receta |
| Árbol | Nivel 7, seis puntos | Sube, respeta los requisitos y el máximo; reiniciar pide dos clics separados; un `reload` con él abierto no lo rompe |
| Sin el paquete | `menus.pack: ""`, y un jugador que rechaza el paquete | Cofres normales, sin cuadros morados |
| Ritmo | 12 s de clics con Prisa II, Fatiga II, un ítem con +50 % y el tope | 17 golpes sin nada; ×1,24, ×0,82, ×1,53 y ×2,06 |
| Penetración del 50 % | Zombi con diamante; con Protección IV | De 1,33 a 3,99; de 0,48 a 1,44: lo que da la fórmula |
| `defense` de Items | PvP contra un ítem con 4 | De 0,71 a 2,70: lo que da la fórmula |
| Flechas | Arco largo a medio tensar contra diamante | De 1 a 3 |

Salió un error, corregido: con un arco en la mano, `/rpgcombat inspect` y la portada decían que en ese mundo el combate
es el vanilla.

Sin regresiones: `qa03.js` 11 de 11 y `qa04.js` 12 de 12 con core y Magic; `qa05.js` 14 de 14, `qadefensa.js` 13 de 13 y
`qamundo.js` 2 de 2 sin ellos. `qa1.js` da 15 de 16, como en la 0.5: el error de Extras en el registro.

Menús con cliente (Minecraft 26.3, con permiso de Sack), el mismo día, en un Paper 26.3 con Lib, Combat 0.6.0 y
SackResourcePack. Capturas en `E:/Dev/scratchpad/combat-qa-20261204/resultados/cliente06`. Los siete fondos cargan, cada
botón cae en su placa y los textos se leen; el árbol sube y se reinicia, y la técnica sin nivel sale con candado. Un
cambio: un nodo en rango 1 se veía igual que uno sin comprar (el juego no pinta el «1»), y ahora lo comprado va en verde.

Balance, carga y seguridad (0.7), el 2026-12-23, con el jar de desarrollo de Combat en Paper 26.1.2. Guiones `qa10.js`,
`qa10b.js`, `qawg.js`, `qaritmo.js` y `qacarga10.js`. Todo pasa.

| Qué | Cómo | Resultado |
|---|---|---|
| Balance | Las armas de hierro con Filo V contra diamante, calculado con los YAML | Entre 3,6 y 5,1 de daño por segundo |
| Chakram | Dos zombis en línea | Todos los golpes con el arma cargada: vanilla 5 a la ida y a la vuelta. Antes, 1,25 desde el segundo |
| Stamina con Extras | Pelea larga, 4 s atacando y 3 parado | 0 golpes flojos de 45, y 1 de 46 en otra pasada. Antes, 33 de 50 |
| Interrupciones | Daga contra espadón, 12 s | 8 golpes del espadón. Antes, 5 (libre da 11) |
| Horda | Varios zombis pegando | 15 ataques en 12 s |
| Salir y entrar | Técnica en recarga | Sigue en recarga. Antes se recargaba y llenaba la stamina propia |
| `pvp.yml` y flechas | `damage: 0.1`, y PvP apagado | De 7 a 0,4, y 0. Antes no les afectaba |
| WorldGuard | Combo, técnica, chakram y flecha, con `pvp` en deny y en allow; `damage-animals` | Con deny no hay daño, empujón, estados ni maestría |
| Core y Ascension | `/rpgcombat inspect` | Humano ×1, enano ×0,95, gigante ×0,92, duelista ×1,1, y ×1,32 con Prisa II |
| Maza en caída | Desde 4 y 10 bloques, con dos husks | Vanilla 21,66 y 42,88 al primero y 6 al segundo; quien acierta no se hace daño |
| Arma que falta | Se quita a media preparación; se rompe en el primer golpe del área | No sale el golpe; los demás no reciben; después el puño pega normal |
| Carga | 20 jugadores contra 200 zombis | 11,6, 10,1 y 13,8 ms por tick; con el combate vanilla, 8,2, 8,7 y 12,7 |

En la carga hay un pico de 114 a 191 ms en el tick en que los 20 bots golpean a la vez, unos 120 golpes. Con un perfil del
servidor, el 69 % de ese tiempo es el golpe vanilla con los listeners de los demás plugins (WorldGuard el que más). El
31 % restante es de Combat, y un tercio de eso es dibujar el golpe al suelo. No se ha cambiado nada por esto.

Sin regresiones: `qa03.js` 11 de 11, `qa04.js` 12 de 12 y `qa06.js` 29 de 29 con core, Magic y Ascension; `qa05.js` 14 de
14, `qadefensa.js` 13 de 13 y `qamundo.js` 2 de 2 sin ellos.

GrimAC 2.3.74 (0.7), el mismo día, con la configuración de fábrica y su registro detallado en la consola. Hicieron falta
cero cambios en Combat.

| Qué | Cómo | Resultado |
|---|---|---|
| Bots en 26.1.2 (`qagrim.js`) | Combos, clics sin parar, embestidas, técnicas, armas especiales (impulso de hasta 1,8), saltos y caídas, esquiva, guardia, chakram, arco, y recibir golpes que empujan, levantan y atraen | Nada que no salga también con el mundo en `disabled-worlds` |
| Control | Un bot que esquiva sin aplicarse el empujón | GrimAC lo marca (`AntiKB`) |
| Cliente real en 26.3 (`qagrimcliente.js`) | Lo mismo menos recibir golpes de jugadores; además, andar, correr y saltar en guardia | 0 avisos. La esquiva mueve unos 4 bloques, los impulsos suman de 1,4 a 2 y la guardia frena de 6,45 a 1,29 bloques en 1,5 s |
| Control | El margen de alcance de GrimAC, falseado | Marca los seis golpes: sí estaba mirando |

Trampas del banco, para la próxima vez:

- mineflayer no manda el fin de tick y divide entre 8000 la velocidad que recibe: GrimAC lo marca hasta quieto. `cliente.js`
  lo arregla para el bot que lo use. Lo que mandaba mal el bot no era de Combat.
- `disabled-worlds` está en `config.yml`, no en `combat.yml`.
- La guardia es de las familias a dos manos: con la espada larga no se levanta.
- El cliente 26.3 acepta teclas enviadas a su ventana, pero no clics: esos van como entrada del sistema (`teclas.ps1`).
- Los zombis arden de día y pierden 1 por segundo: para medir vida, husks.
- `/rpgcombat reload` borra las recargas y lo que se debe devolver de stamina: los casos que recargan van solos.
- El RCON puede cerrar con órdenes sin contestar: `lib.js` las repite desde el 2026-12-23.
- Un arma con el daño al máximo cuenta como rota y no da sus atributos: para que le quede un uso, `damage:0.004`.

- Recién arrancado, el servidor puede pararse unos segundos leyendo del montaje de Windows y dar fallos falsos: repetir en
  caliente.
- `qa05.js` y `qadefensa.js` van sin core: su «Selecciona tu Raza» tapa la mesa y su armadura cambia la vida que se quita.
- Los fondos solo salen a quien aceptó el paquete y después de `/srp publish`. El paquete se ofrece antes de que el bot
  aparezca: hay que escucharlo al crearlo (`L.bot(nombre, alCrear)`).
- El core abre «Selecciona tu Raza» a los jugadores nuevos, encima de cualquier menú: `/rpg setrace` y `/rpg setclass`.
- El core da críticos al azar de ×1,5 antes que Combat: para medir daño, repetir hasta que el vanilla sea el del arma.
- Un jugador sin permisos que manda órdenes seguidas acaba expulsado: `spam-exclusions` en `spigot.yml`.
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
- minecraft-data 26.1 describe mal `blocks_attacks`: con un escudo de Combat o su lista de recetas el bot deja de
  recibir paquetes. `lib.js` lo corrige en memoria desde el 2026-12-23.
- El RCON del juego contesta solo a la primera de dos órdenes que llegan juntas: con dos bots a la vez hay que
  mandarlas en cola, o el guion se queda esperando.
- Con el cliente de pruebas, `scripts/vista05.ps1` mantiene pulsada la tecla de usar (R) y captura con F2: así se ve la
  guardia y el tensado. Necesita la ventana al frente y la interfaz visible (F1).
- En 26.3, `/item modify` pide `type` donde 26.1 pedía `function`.
- El core abre su menú de personaje a los jugadores nuevos y tapa las mesas: `qa05.js` espera un servidor sin core.
- Extras pierde sus recetas con `/minecraft:reload`, y al entrar un jugador el registro dice «Tried to load
  unrecognized recipe: rpgroll-extras…». No es de Combat; `qa1.js` lo cuenta como error si antes hubo esa recarga.
- Un contraataque puede matar al bot atacante, y al morir pierde la Fuerza: curarlo y dársela antes de cada golpe.
- `/rpgcombat debug` alterna: un bot que ya lo tenía encendido de otra pasada lo apaga.
- La stamina de Extras se regenera a golpes de +8: para medir un cobro hay que leerla justo antes y quedarse con lo
  más bajo de los 300 ms siguientes.
- Una ballesta cargada dispara al pulsar el clic derecho, no al soltarlo.
- Con el báculo pasa como con el resto: un objetivo dentro del alcance vanilla (3) no deja clic al aire.
- El RCON contesta «Test passed. Count: 1» con mayúscula: las expresiones que buscan `count:` necesitan `/i`.
- Las criaturas de prueba con IA necesitan `knockback_resistance` 1 y volver a su sitio antes de cada golpe: si no,
  el empujón las saca del alcance.
- El core (RPGRoll) cambia la vida que se pierde: sus defensas van después de Combat. `qadefensa.js` espera un
  servidor sin core.
- El core da a los jugadores un 10 % de evasión: un golpe a un bot puede salir con daño 0 y la barra «¡Evadiste el
  golpe!». Sin daño no hay efectos ni cura; las pruebas contra jugadores repiten el golpe.
- RCON recorta el NBT largo con «...»: para leer la durabilidad hay que pedir el componente
  (`SelectedItem.components."minecraft:damage"`).
- Otro plugin del banco registra su propio `/item`, que solo acepta jugadores: por RCON hay que escribir
  `minecraft:item replace`. Hasta el 2026-12-09, `c.js` no vaciaba la mano izquierda por esto.
- `/rpgcombat mastery <familia>` enseña la experiencia redondeada a enteros.
- La espera del reinicio del árbol se guarda en `mastery/<uuid>.yml`: `qa04.js` borra esa carpeta antes de entrar.

## Banco de pruebas pendiente

0. **Lo que una persona tiene que mirar en su cliente** (el 2026-12-09 y el 2026-12-23 se hizo el resto, ver
   arriba): agachado + F cambia de mano; la guardia rota baja sola; el parry con su sonido y partículas; la espera de
   24 h del reinicio del árbol vista desde el juego.
1. 26.3 con bots (mineflayer no entra en 26.3): lo de arriba se probó en 26.3 solo con el cliente.
2. Otros anticheat (Vulcan, Matrix…). Recibir el golpe de otro jugador con GrimAC y un cliente real: solo con bots.

## Lanzamiento (2026-12-23)

- A la venta en shop.sackito.online: 14.99 USD / 299.99 MXN. `licensing.properties` sigue en `combat=0`: es el id de
  voxel.shop y la tienda propia no lo usa.
- Jars de venta de `3d29e444`: Combat 1.0.0 (sha256 `a576ab24…`) e Items 1.1.15 (`3709e2b8…`). Lib no cambia: basta la 1.1.16.
- Frente a los de desarrollo solo cambian las dos clases de la licencia. Sin clave, los dos se desactivan y dicen dónde
  ponerla. Con una clave comprada no se ha probado.
- Los jars de desarrollo de esas versiones pasaron en el banco (26.1.2) ritmo, penetración, menús, maza en caída y arma
  rota: 35 comprobaciones, 0 fallos. Las capturas de la ficha son de un cliente 26.3 con Combat 1.0.0.
- Documentación: https://docs.sackito.online/combat

