# QA de RPGRoll Cooking 0.5.0

La versión va en cuatro partes: cultivos (A), platos y estaciones (B), banquetes (C) y conservación (D). Cada una añade aquí la
suya. Jar de desarrollo. Bancos con Docker: Paper 26.1.2 (bots) y Paper 26.3 (cliente de Java).

## A. Cultivos (2026-12-28)

Pruebas automáticas del módulo: todas en verde.

### Bloque de los dibujos nuevos

Prototipo con las 64 formas de `pale_moss_carpet[bottom=false]`, en 26.1.2 y en 26.3, con el mismo resultado:

| Caso | Plantas intactas |
|---|---|
| Recién puestas y atravesables | 65 de 65 |
| Piedra al lado y encima, y luego quitada | 65 de 65 |
| Vecina quitada; cerdo e ítem encima; pistón al lado; alfombra normal con harina de hueso; tierra cambiada | 64 de 64 |
| Agua que corre | 60 de 64; el módulo ya trata ese caso y la planta cae con lo suyo |

### Bots (Paper 26.1.2)

| Caso | Resultado |
|---|---|
| Actualizar desde la 0.4.0 con su mundo | PASS, sin errores |
| Sembrar, abonar con 16 harinas y cosechar los 20 cultivos nuevos que no son árboles | PASS, 20 de 20 |
| Naranjo, reineta dorada y aguacate: crecen con su madera, cuelgan cuatro frutas y se recogen | PASS, 9 de 9 |
| Arroz y loto en agua quieta, shiitake en tronco, brasa en arena de almas; donde no toca, no se siembra y lo dice | PASS |
| Agua, cubo de agua, pistones, dinamita, sin su tierra, piedra al lado y un cerdo encima, con pepino (alfombra) | PASS, 8 de 8 |
| Lo mismo con tomate (hilo) | 7 de 8 la primera vez: con el cubo de agua no se encontró ningún tomate. Repetido cuatro veces, PASS. Sin causa demostrada |
| Fuego al lado del pepino | PASS, arde, suelta lo suyo y no deja alfombra de musgo |
| Alfombra suelta, sin planta (una copia de WorldEdit), con piedra, agua o rota a mano | PASS, se va sin dar musgo |
| `docker kill` con siete plantas a medias | PASS, siguen las siete y ninguna pierde lo crecido |
| Parada normal con siete plantas a medias | PASS, igual |
| 60 cofres de fortaleza del Nether y 60 de tesoro de naufragio | PASS, 14 con semilla de brasa y 11 con la de loto (se espera el 20 %) |
| 20 cofres de mazmorra | PASS, ninguna de las dos |

### Carga (Paper 26.1.2, un jugador mirando)

5000 plantas de 14 cultivos que usan la alfombra: el módulo gasta **0,075 ms de media por tick** (p95 0,34; máximo 0,69). El límite
del plan es 1 ms. El tick entero del servidor, 2,07 ms con el módulo y 1,91 sin él.

Otros bancos de pruebas estaban en marcha en la misma máquina durante la medida.

### Sin comprobar

- Los bots no entran en 26.3 (mineflayer llega a 26.1): allí se comprobó arrancando y con el cliente, sección E.

## B. Platos, ahumador y barril (2026-12-28)

Bots en Paper 26.1.2, actualizando el mundo de la parte A.

| Caso | Resultado |
|---|---|
| Cocinar en su estación, pulsando los menús, las 84 recetas nuevas con sus ingredientes directos | PASS, 84 de 84. En la primera pasada fallaron 43: al guion le faltaba dar los recipientes |
| Servir, comer y recoger los 38 platos nuevos | PASS, 38 de 38, cada uno con su recipiente |
| Ahumador sin combustible | PASS, espera, lo dice y no pierde nada; con un carbón acaba las dos raciones |

**Arreglado:** el tónico chispa se servía en un vaso y dejaba una botella dibujada como icono tumbado; ahora se ve en su botella, llena y
vacía. El pudín se dibuja en un plato y dejaba un cuenco: deja un plato. El barril no tapaba la rejilla de cobre que lleva debajo
cada estación; se vio en el cliente, y una prueba lo exige ya a todas.

## C. Banquetes (2026-12-28)

Bots en Paper 26.1.2.

| Caso | Resultado |
|---|---|
| Cocinar los siete en su mesa, y la ensalada, el aderezo y la sidra | PASS, 10 de 10 |
| Con el banquete en la mano: no se come, y dice dónde va | PASS |
| Servirlo de pie, con clic derecho encima de un bloque | PASS |
| Tomar una porción sin hambre; da su efecto | PASS |
| Segunda vez, el mismo jugador | PASS, no, y dice cuántas quedan |
| Recogerlo empezado y volver a servirlo | PASS, recuerda quién comió |
| Nueve jugadores a la vez, tres clics cada uno, a ocho porciones | PASS, comen ocho y queda una bandeja |
| Más de tres juntos | PASS, el efecto dura 15.000 ticks en vez de 12.000 |
| El modelo al vaciarse, con seis porciones | PASS, dos enteras, dos a medias, dos de restos y la bandeja |
| Romper la mesa a mitad | PASS, cae con las 11 que le quedaban |
| Reiniciar el servidor con uno empezado | PASS, sigue, y recuerda quién comió |

## D. Conservación (2026-12-28)

Bots en Paper 26.1.2, con `preservation.enabled: true` y pasando los días con `/time add`.

| Caso | Resultado |
|---|---|
| Lo recién hecho lleva fecha; la sal y lo que ya existía, no | PASS |
| Lo de días distintos no se apila | PASS |
| A tiempo se come; pasado, no, y lo dice | PASS |
| Apagarla con `/rpgcooking reload`: lo pasado se vuelve a comer | PASS |
| Compost con cuatro pudines pasados | PASS, da el compost y devuelve los cuatro recipientes |
| Encargar cebolla picada con cebollas pasadas | PASS, no se encarga y no se gastan |
| Doce días en el refrigerador | PASS, cuentan como tres |
| El `config.yml` editado del banco no recibe la sección nueva | Es lo previsto: se respeta, y funciona apagada |

## E. Cliente de Java 26.3 (2026-12-28 y 29)

| Caso | Resultado |
|---|---|
| Los 31 cultivos de suelo en sus cinco etapas | PASS |
| Arroz y loto sobre el agua, shiitake en el tronco, raíz de brasa en arena de almas | PASS |
| Romper a mano un bloque pegado a una planta | PASS: igual en la captura del momento y segundo y medio después |
| Los 38 platos nuevos servidos | PASS |
| Los siete banquetes, enteros, a medias y en restos | PASS |
| Las 18 estaciones, apagadas y en marcha | PASS tras corregir el barril |
| El menú de la mesa de banquetes | PASS |
