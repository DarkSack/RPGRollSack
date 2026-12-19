# RPGRoll-Traders 0.3.0 — pruebas de la fase 4 (stock, precios y arbitraje)

2026-12-19. Banco Docker con Paper 26.1.2, RPGRoll-Economy 1.1.10 y bots; jar de desarrollo. 336 pruebas unitarias, 0 fallos.

| Qué | SQLite | MariaDB |
|---|---|---|
| Base 0.2.0: migra a la v3 y conserva diario y usos (en SQLite, con copia antes) | PASS | PASS |
| Archivos de la 0.2.0 sin tocar por el admin: se actualizan solos (`lang/`, `farmer.yml`, `config.yml`) | PASS | — |
| Dos comerciantes puestos no comparten stock; al quitarlos se borran sus usos | PASS | PASS |
| `GLOBAL` con una unidad y dos jugadores a la vez: solo uno la lleva y paga | PASS | PASS |
| Reservada se ve agotada para los demás; si el jugador se desconecta, se suelta | PASS | PASS |
| `per-day` y `UNIQUE`: `restock` no los salta | PASS | PASS |
| Reposición de uno en uno cada 15 s | PASS | PASS |
| La rotación cambia con la confirmación abierta: avisa, no cobra y enseña la oferta nueva | PASS | PASS |
| Oferta con `chance: 1`: 20 % menos, lo dice y cobra eso | PASS | PASS |
| 12 compras suben el precio de 10 a 11 (tope por hora); se cobra siempre lo que enseñó el menú | PASS | PASS |
| La última de 4 unidades cuesta más que la primera | PASS | PASS |
| Comprar 64 y vender 64 al mismo comerciante, tres veces: siempre pierde | PASS | PASS |
| `price.market`: precio de Economy, 10 compras lo suben; sin el producto, `price.base` y aviso; al volver, su precio | PASS | PASS |
| Tras reiniciar: stock, límites, rotación y precio siguen igual | PASS | PASS |
| `audit arbitrage` con el contenido del banco: ninguna vuelta | PASS | PASS |
| Vuelta plantada: se detecta, con `disable` se apaga uno y al corregirla vuelve | PASS | PASS |

Regresión de las fases 2 y 3 en MariaDB, con la demanda y `stock-factor` apagados (esos guiones esperan precios fijos):
PASS. Tres comprobaciones fallaron alguna vez y pasaron al repetirlas, sin cambiar el plugin:

- `cueva`: el granjero salió antes, sobre el techo de la cueva, y ocupó el cupo de la zona. El guion ahora lo deja fuera de
  horario.
- `hostil`: el bot llegaba herido por el rayo y el fuego de `poner`. Con los golpes registrados, el cuerpo hostil no dio
  ninguno. El guion ahora cura al bot antes.
- `natural` y `nether`: el sitio de aparición es al azar y en el tiempo de la prueba no siempre sale.

Medido: `audit arbitrage` ocupa el hilo principal entre 75 y 130 ms (leer recetas, intercambios y la tienda de Economy).
Pasa una vez al arrancar, en cada `reload` y al pedirlo a mano. `/tick query` no lo refleja.

El detector encontró por su cuenta una vuelta cierta en los comerciantes de prueba: `/tienda comida` vende 32 galletas por 32
y uno de ellos pagaba 5.4 por cada una.

## En el cliente de Sack (Java 26.3), 2026-12-19

Banco propio `traders-qa263` (Paper 26.3, SQLite, RPGRoll-Economy), con el jar de desarrollo 0.3.0. PASS:

| Menú | Qué se vio |
|---|---|
| Tienda | Título en gris oscuro, legible. Precio, existencias y oferta en cada objeto; lo agotado sale en gris, dice «Agotado.» y no se puede pulsar |
| Confirmación | Botones 1, 8, 64 y «Todo lo que pueda»: con 3 unidades calcula 3 y su total (32.22) |
| Principal | Buzón e historial |
| Buzón | Vacío y con envíos. Con el inventario lleno no entrega nada y avisa; con sitio lo entrega todo; la flecha vuelve al principal |

- Oferta: 80 en vez de 100, con «Oferta: -20 % hasta 20/12 00:00», y cobra 80.
- El precio sube: 10.00, 10.74 tras comprar una y 13.00 con la galleta agotada.
- Dinero: de 1000 a 883.18 después de comprar una manzana y cuatro galletas y vender una. Coincide con el libro de Economy.
- Sin dinero suficiente: «No te alcanza el dinero.» y no quita los lingotes.
- Rotación cada 60 s: cobre, pepita de oro y otra vez cobre. Puede repetir la misma oferta en ventanas seguidas.
- Sin errores en la consola.

Para pulir con los menús de la fase 7:

- Un envío del buzón solo dice el motivo, no qué objetos trae.
- El historial sale en el chat, con el id interno del intercambio (`qa_dem`) en vez de un nombre. La spec (§11.3) lo pide en
  cofre.
- Las horas son las del servidor (UTC en este banco), no las del jugador.

## Menús dibujados (2026-12-19)

Jar de desarrollo de `6d0e96ab` con SackResourcePack 1.1.10. `menus.pack: auto` se añade solo al `config.yml` que ya existía,
los fondos se registran al arrancar y el pack servido trae los 11 archivos de `rpgroll_traders`. Con un bot en el banco
26.1.2, los cuatro menús mandan la fuente de su fondo en el título y sus botones pintados llevan el modelo `invisible`;
las ofertas, la oferta elegida y el aviso de buzón vacío siguen visibles. Guion: `scripts/menus4.js`.

En el cliente 26.3 (capturas en `arte/menus-cliente.png`): los dibujos encajan con las casillas en los cuatro menús, los títulos
se leen y los botones pintados enseñan su nombre y responden. Vistos: 50 ofertas en dos páginas, cantidad 8 con su total (80),
compra con el inventario lleno (avisa), buzón vacío y con dos envíos. Sin errores en la consola.

Las flechas de página eran el ítem `arrow`, en diagonal y la misma para los dos lados. Desde ese mismo día cada una tiene su
modelo (`items/menus/previous.json` y `next.json`). Vistas en el cliente 26.3: cada una sale solo si hay página a ese lado y
cambia de página al pulsarla.

Sin probar: Vault sin Economy en esta versión, WorldGuard y `quote-tolerance` con un cambio de precio a mitad de la
confirmación.

Guiones: `E:\Dev\scratchpad\traders-qa\scripts\qa4.js` y, para el cliente, `cliente4.js`.
