# QA de RPGRoll Cooking 0.7.0

Cocina conectada, despensa, «Preparar todo», restaurantes y concursos. Jar de desarrollo. Bancos con Docker: Paper 26.1.2 (bots, con una
economía de Vault de prueba) y Paper 26.3 (cliente de Java). Los dos arrancan sobre los datos de la 0.6.0: se crean las tres estaciones
nuevas y la base se copia y pasa a la versión 2, sin errores.

## Bots (Paper 26.1.2, 2026-12-29)

| Caso | Resultado |
|---|---|
| Poner despensa, encimera, mesa y siete estaciones | PASS |
| La despensa guarda harina y no una espada | PASS |
| Un vecino no la abre; con confianza sí; al quitársela, no | PASS |
| Dos personas pulsan lo mismo a la vez | PASS, sale una vez |
| Dos hogazas desde trigo, con el agua del fregadero y el carbón, el molde y el rodillo de la despensa | PASS |
| El mismo pedido con el servidor cortado de golpe a medias (mundo guardado antes) | PASS, acaba y no deja nada en las estaciones |
| Pedir en la mesa cobra al cliente y no paga aún al dueño | PASS, 100 a 77 y 100 |
| Cancelar | PASS, vuelve a 100 |
| El dueño lo cocina desde el pedido, se sirve solo y entonces cobra | PASS, 123 y 77 |
| Sin servir en su plazo | PASS, se devuelve |
| Caduca con el cliente desconectado y un corte por medio | PASS, se devuelve una vez |
| Concurso: abrir, anunciar, entregar, repetir igual sin gastar, empate por hora | PASS |
| Premio a quien no estaba, tras el corte | PASS, una sola vez |

Una receta con leche espera y lo dice («Falta leche») si no hay leche en la despensa: el menú no lo avisa antes de empezar.

## Cliente de Java 26.3 (2026-12-29)

| Caso | Resultado |
|---|---|
| Despensa, encimera y mesa puestas | PASS |
| Los once menús nuevos, el principal con sus dos botones | PASS |
| Medallas de los desafíos sin cumplir (pendiente de la 0.6.0) | PASS, grises |
| Aviso de «Empezar» | Era una línea demasiado larga; partida en dos. No se ha vuelto a mirar en el cliente |

## Sin comprobar

- MySQL/MariaDB: solo SQLite.
- Una economía comercial (EssentialsX, CMI…): la del banco es de prueba, aunque entra por Vault.
- Precios en el cliente con economía: el banco 26.3 no tiene, así que allí salía «Gratis».
