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

Sin probar: el cliente de verdad (menús, oferta y rotación), comprar y vender con dinero en él, Vault sin Economy en esta
versión, WorldGuard y `quote-tolerance` con un cambio de precio a mitad de la confirmación.

Guion: `E:\Dev\scratchpad\traders-qa\scripts\qa4.js`.
