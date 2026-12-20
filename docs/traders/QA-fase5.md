# RPGRoll-Traders 0.4.0 — pruebas de la fase 5 (reputación y facciones)

2026-12-19. Banco Docker con Paper 26.1.2, RPGRoll-Economy 1.1.10 y bots; jar de desarrollo. 444 pruebas unitarias del
módulo y 4689 de todo el repositorio, 0 fallos. Guion: `qa5.js`, en el banco.

| Qué | SQLite | MariaDB |
|---|---|---|
| Base 0.3.0: migra a la v4 y conserva diario, usos y demanda (en SQLite, con copia antes) | PASS | PASS |
| Facción sin archivo o nivel borrado: avisa, y el intercambio queda bloqueado, no abierto | PASS | PASS |
| La visita da puntos una vez al día; 64 intercambios de una vez solo dan el tope diario (40) | PASS | PASS |
| Al comerciante y la mitad a su facción; `reputation: {otro: -2}` resta por cada vez | PASS | PASS |
| Cruzar a Neutral avisa, abre el intercambio bloqueado y enseña el `UNLOCKABLE` | PASS | PASS |
| Los descuentos se suman y no pasan del 40 %; se cobra lo que enseña el menú | PASS | PASS |
| Hostil con la tienda o la confirmación abierta: no se cobra y se explica | PASS | PASS |
| Hostil con el comerciante o con su facción: no abre por clic, por `open` ni invocado (y el ítem no se gasta) | PASS | PASS |
| Hostil se pasa solo con los días y se queda justo donde la tienda abre | PASS | PASS |
| Menú de reputación: orden, puntos, siguiente nivel, descuento, vacío y vuelta al principal | PASS | PASS (1) |
| `setreputation` con jugador, destino o número malos: mensaje y nada cambia; sin permiso, no | PASS | PASS |
| Tras un reinicio y tras un `kill`: mismos puntos, tope diario y visita del día | PASS | PASS |
| RPGRoll-Ascension: lo ganado suma en la facción enlazada; `setreputation` no la toca | PASS | PASS |
| Descuento de una facción enlazada: una sola vez, en el comerciante y en `/tienda` | PASS | PASS |
| RPGRoll-Quests: una misión da y quita puntos según `reputation.yml` | PASS | PASS |
| Enlace a una facción que no existe, o id repetido sin enlazar: aviso en la consola | PASS | PASS |
| Sin RPGRoll, Ascension ni Quests: arranca sin errores | PASS | PASS |

(1) Con el núcleo de RPGRoll puesto, la pantalla de crear personaje se abría encima del menú: el bot era nuevo en esa base.
Repetida sin el núcleo, PASS.

Regresión: `qa4.js` en SQLite, y `qa.js` y `qa3.js` en MariaDB con la demanda y `stock-factor` apagados (esos guiones esperan
precios fijos).

Comprobaciones que fallaron por el guion y pasaron al repetirlas, sin cambiar el plugin:

- `qa4.js arbitraje` encontró la vuelta de las galletas porque corrió con los comerciantes de prueba puestos: la misma de
  `QA-fase4.md`. Con el contenido limpio, ninguna.
- `qa4.js instancia2` no pudo quitar los comerciantes: el paso anterior le había quitado el op al bot.
- `qa3.js natural` y `cueva`: el bot llegó ardiendo y murió a mitad de la prueba, y el sitio de aparición es al azar.
- `qa3.js killmodelo`: lo que quedaba al quitar al goblin era una oveja del mundo. El guion ahora dice qué queda.

## Arreglado en la revisión, antes del banco

- Un jugador hostil que invocaba a un comerciante perdía el ítem.
- Una versión de Ascension incompatible cortaba el arranque del plugin; ahora avisa y sigue sin enlazar.
- `setreputation` enseñaba `600.0` en vez de `600`.

## Sin probar

El cliente de Sack: menú de reputación, su botón en el principal, intercambio bloqueado, aviso de nivel y tienda cerrada.
Tampoco varios jugadores a la vez ni una base con muchas filas de reputación (se cargan todas en memoria al arrancar).
