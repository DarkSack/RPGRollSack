# QA de RPGRoll-Cooking 0.2.0

22 de diciembre de 2026. Jar de desarrollo de la rama `cooking-cultivos`, sobre los mundos y los datos que dejó la 0.1.0, con
RPGRoll-Lib 1.1.16, SackResourcePack 1.1.10, RPGRoll-Recipes 1.1.9, WorldGuard y WorldEdit. Mismo banco que la 0.1.0:
Paper 26.1.2 con bots y Paper 26.3 con cliente.

## Bots (Paper 26.1.2)

| Caso | Resultado |
|---|---|
| Las 11 plantas: sembrar, madurar con 16 harinas de hueso y cosechar con un clic | PASS, 11 de 11 |
| Dos jugadores cosechan la misma a la vez | PASS, da una vez |
| Limonero: con una piedra en la copa espera; al quitarla, crece con cuatro limones | PASS |
| Fruta: se recoge, sigue colgada y desaparece con su hoja | PASS |
| Agua, cubo de agua, dos casos de pistón, dinamita y quitar la tierra | PASS, suelta lo suyo |
| Agua: caía además un hilo | FAIL al principio; corregido y PASS |
| Bloque de planta copiado o devuelto por WorldEdit, sin planta: agua, pistón, dinamita y rotura | PASS, se va sin hilo |
| Piedra al lado y encima, un cerdo encima, tierra seca | PASS, sigue plantada |
| Sembrar justo después de un `/fill` | FAIL al principio, no dejaba durante 5 s; corregido y PASS |
| Reinicio con maíz a medias | PASS, conserva sus dos mitades y lo crecido |
| WorldGuard: sembrar, romper y abonar en terreno ajeno | PASS, ni pasa nada ni gasta el ítem |
| Pan, y taco de ternera con sus siete cultivos sembrados y cosechados por el bot | PASS, 2 de 2 |
| Romper 120 hierbas | PASS, salen semillas |

## Carga (Paper 26.1.2)

5000 plantas en 36 chunks, con Java ya caliente (30 s antes de contar) y 599 ticks medidos:

| | Media | p95 |
|---|---|---|
| Lo que gasta el módulo por tick | 0,23 ms | 0,51 ms |
| Tick del servidor con las plantas | 3,49 ms | 3,60 ms |
| Tick del servidor sin ellas | 3,48 ms | 3,55 ms |

El límite del plan era 1 ms. Recién arrancado el servidor gasta más: 1,13 ms de media en los primeros segundos.

## Cliente (Java 26.3)

- PASS: las 11 plantas en sus cinco etapas y los tres árboles con fruta verde y madura (`arte/cliente-cultivos.png`).
- PASS: los menús Cocina, Cultivos, Cultivo y Planta, y el paso de la ficha a la receta (`arte/cliente-menus-cultivos.png`).
- PASS: bloques con el nombre que les da el juego en el idioma del jugador.
- PASS: con `crops.look: displays`, lo plantado antes con `states` se convierte al arrancar y se ve casi igual.

## Sin comprobar

- Nexo, ItemsAdder y Oraxen instalados de verdad: solo se probó a mano el modo que se elige con ellos.
- Corte de luz justo después de cosechar: el chunk se escribe en ese momento, pero solo hay prueba automática.
