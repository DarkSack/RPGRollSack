# QA de RPGRoll Cooking 0.9.0 y RPGRoll-Cooking-Industrial 0.9.0

Módulo nuevo: cuatro máquinas con energía que hacen las recetas de Cooking. Pide RPGRoll-Cooking 0.9.0 y RPGRoll-Utilities 1.2.1, que cambia
con permiso de Sack: la leche es un fluido, y `UtilitiesApi.push` saca de una máquina de trabajo solo lo terminado. Jar de desarrollo.

| Máquina | Nivel | Estaciones |
|---|---|---|
| Cocina industrial | 2 | Tabla, mortero, batidora, mesa de preparación, sartén, olla y parrilla; depósitos de agua y de leche |
| Molino, prensa y horno de cocina eléctricos | 1 | La suya |

No hacen las recetas que hay que aprender ni el guacamole, que pide siete cosas y no cabe en seis entradas. Fermentar, secar, ahumar, la
barrica, el refrigerador, el evaporador y los banquetes siguen siendo a mano. Lo que sale llega como mucho a Excelente. El dueño gana la
cuarta parte de la experiencia, esté o no conectado, y nada de maestría ni de desafíos.

## Pruebas automáticas

17 en el módulo. Una cocina cada receta de cada máquina y comprueba lo que sale, lo que se gasta y lo que baja cada depósito.

## Bots (Paper 26.1.2, 2026-12-29)

Con RPGRoll-Utilities 1.2.1, Machines 1.0.0 y Transport 1.0.0.

| Caso | Resultado |
|---|---|
| Poner las cuatro máquinas | PASS |
| Moler trigo; la piedra no entra | PASS |
| Cubos de agua y de leche a sus depósitos, y avena con leche | PASS, una medida menos de leche |
| Elegir receta con el reloj, y que siga elegida tras un corte | PASS |
| Lo de una receta que hay que aprender | PASS, no entra en el horno |
| Sin energía | PASS, espera y lo dice |
| Mejora de paralelo | PASS, dos hogazas a la vez |
| Salida por tubería a un cofre | PASS, llega la harina y el trigo que espera no sale |
| Servidor cortado de golpe con trigo dentro (mundo guardado antes) | PASS, 24 de trigo y 8 de harina de 32 |
| Experiencia de la dueña, conectada y fuera | PASS |

## Cliente de Java 26.3 (2026-12-29)

| Caso | Resultado |
|---|---|
| Los cuatro modelos, parados y en marcha, en el mundo y en la barra | PASS (`arte/0.9.0/cliente-maquinas.png`) |
| Los cuatro menús, con sus depósitos, mejora y progreso | PASS (`arte/0.9.0/cliente-menus.png`) |

Allí se vio que de un cubo salían dos tandas de una medida y no tres, por redondear hacia arriba: corregido, con su prueba.

## Sin comprobar

- El redondeo corregido, en un servidor: solo en su prueba automática.
- Agua o leche por conductos de Transport y energía por cable: se llenaron con cubos y con `/rpgu admin energy`.
- Fabricar las máquinas en las mesas de Utilities.
- Rendimiento con muchas máquinas a la vez.
- El primer arranque con Utilities en el banco tarda unos cinco minutos, mientras SackResourcePack rehace el paquete; los siguientes, no.
