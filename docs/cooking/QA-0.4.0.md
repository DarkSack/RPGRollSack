# QA de RPGRoll Cooking 0.4.0: platos servidos en 3D

Fecha: 2026-12-23. Bancos con Docker: Paper 26.1.2 (bots) y Paper 26.3 (cliente de Java), sobre los mundos de la 0.3.0. Jar de
desarrollo. Pruebas automáticas del módulo: todas en verde.

## Bots (Paper 26.1.2)

| Caso | Resultado |
|---|---|
| Actualizar desde la 0.3.0 con sus mundos | PASS, 147 ítems, 86 recetas y 14 cultivos, sin errores |
| Servir, comer y recoger los 31 platos | PASS, cada uno enseña su modelo, alimenta y deja su recipiente |
| Dos jugadores al mismo plato, 50 veces (comer contra comer y comer contra recoger) | PASS, 50 servidos: 29 comidos y 21 recogidos |
| Sin hambre | PASS, no se come y lo dice; las bebidas sí |
| Comida cancelada por otro plugin | PASS, el plato sigue y no alimenta |
| Romper la mesa, volarla, empujarla, arena que cae, poner un bloque encima | PASS, sale un plato, y uno solo |
| `/kill` al plato | PASS, se lleva también el dibujo |
| Losa, escalera al revés, alfombra, cristal y hojas | PASS, se sirve encima |
| Escalera del derecho, valla, antorcha, cofre, barril y mesa de trabajo | PASS, no se sirve |
| `/kill` solo a los dibujos | PASS tras un arreglo: vuelven en el tick siguiente |
| Reinicio y `docker kill` con un plato servido | PASS, sigue servido, uno |

WorldGuard, en la casa de otro:

| Caso | Resultado |
|---|---|
| La visita sirve o recoge | PASS, no puede |
| La visita come con `eat: anyone` | PASS tras un arreglo: WorldGuard cancelaba el clic y no se comía |
| La visita come con `eat: trusted` | PASS, no puede |

`vanilla-foods: hard`:

| Caso | Resultado |
|---|---|
| Pan, pastel y galletas de Minecraft | PASS, sus recetas no están; están los tres cambios |
| Cambiar la hogaza, el pastel y las galletas | PASS |
| `/minecraft:reload`, `/rpgcooking reload` dos veces, volver a `keep` y otra vez a `hard` | PASS |
| Un valor que no existe | PASS, se trata como `keep` |

Con RPGRoll-Extras 1.1.13, apagar y encender su sed con `/rpgcooking reload`: PASS, sin reiniciar.

## Carga (Paper 26.1.2, un jugador mirando)

| | ms por tick (tres medidas) |
|---|---|
| Nada | 2,9 · 2,9 · 3,8 |
| 500 platos en 16 chunks | 3,9 · 4,1 · 4,4 |
| Y 300 estaciones con resultado | 5,6 · 6,0 · 6,3 |

**No cumple el límite del plan (+0,2 ms).** 500 platos cuestan alrededor de 1,2 ms y las 300 estaciones, otros 1,9 ms. Se probó con
entidades de Minecraft puestas a mano, sin el código de Cooking, y 500 parejas iguales cuestan lo mismo: es el precio de tener mil
entidades a la vista. `served.per-chunk` (48) pone el tope. La máquina tenía otros servidores en marcha durante la medida.

## Cliente (Java 26.3)

- PASS: los 31 platos en una mesa y los recipientes vacíos (`arte/cliente-platos.png`).
- PASS: servir a mano sobre una losa, comer con clic derecho, aviso de plato nuevo y recoger el plato vacío con clic izquierdo.
- PASS: las 15 estaciones en fila sin resultado, y 14 con él encima (`arte/cliente-estaciones.png`).
- PASS tras un arreglo: con el hambre llena y una antorcha en la mano izquierda, el mismo clic que servía el pastel ponía la antorcha
  encima y lo tiraba. Ahora se queda.
- PASS tras un arreglo: con el botón apretado, la limonada recién servida se bebía sola y un plato vacío se recogía y se volvía a
  poner. Ahora hay que soltarlo.
- Sin el paquete de recursos, platos y estaciones se ven como cubos morados y negros, igual que las estaciones desde la 0.1.0.
- FPS a 1920 × 991 con sincronización vertical a 60 Hz: 60 sin nada, 60 con 500 platos a la vista y 50 con 300 estaciones más.

## Sin comprobar

- El fregadero con un resultado encima: la escena de prueba no lo ponía.
- FPS sin el límite de 60.
- Mesas de RPGRoll-Furniture.

## Límites conocidos

- Hojas que se secan o agua que llega a una mesa no sueltan el plato hasta que se vuelve a cargar el chunk. No se pierde.
- Tras volver de `hard` a `keep`, quien entró mientras tanto puede hacer el pan, pero no lo ve en su libro de recetas.
- Con `hard`, una hogaza hecha antes de cambiar el idioma o sus cifras no se puede cambiar por pan.
