# RPGRoll-Traders 0.6.1 — pruebas de la fase 7 (objetos, modelos y menús)

2026-12-20 y 2026-12-21. Banco Docker con Paper 26.1.2, RPGRoll-Economy 1.1.10, RPGRoll-Quests 1.1.11, RPGRoll-Mobs 1.4.0,
RPGRoll-NPCs 1.1.10, FreeMinecraftModels y bots; jar de
desarrollo. 837 pruebas unitarias del módulo y 5276 de todo el repositorio, 0 fallos. Guion: `qa7.js`.

| Qué | SQLite | MariaDB |
|---|---|---|
| Subida de la 0.5.0: los YAML sin tocar se actualizan, salen los nuevos y no se pierde ni una fila | PASS | PASS |
| Principal con seis botones, historial, catálogo, comparador, desbloqueados y diálogo | PASS | PASS |
| Cupón: baja el precio, se gasta uno por compra, y no se ofrece donde el precio no puede bajar | PASS | PASS |
| Sello: sin él, bloqueado; con él se compra y no se gasta | PASS | PASS |
| Monedas: la herrera las cambia a 1, 10 y 100; ni la mesa, ni la mesa automática, ni el horno las toman por pepitas | PASS | PASS |
| Bolsa: dos sorteos; con el inventario lleno va todo al buzón | PASS | PASS |
| Mapa: señala al de paso más cercano sin piedra imán; sin nadie, avisa y no se gasta | PASS | PASS |
| Papel del encargo: sale al aceptar y abre su encargo | PASS | PASS |
| Tableros y campamento: receta, poner, reinicio, explosión y romper | PASS | PASS |
| Campamento encendido: 96 llegadas contra 50 sin él, con 4,23 ms por tick contra 3,43 | — | PASS |
| Editor: crear, nombre, tablero, intercambios, precios, usos, costos, apagar y encender; lo que no vale no se guarda y dice por qué | PASS | PASS |
| Cambiar el precio con la tienda abierta: esa compra se rechaza, no cobra el viejo | PASS | PASS |
| Monitor: su total es el del diario | PASS | PASS |
| Monitor con 100 000 filas: abre en 1356 y 728 ms, y la orden más lenta mientras tanto tarda 43 y 58 ms | PASS | PASS |
| Cada operación del diario está en el libro de Economy con su importe | PASS | PASS |
| Consola sin errores | PASS | PASS |

Regresión de las fases anteriores con la 0.6.1:

| Guion | Base | Resultado |
|---|---|---|
| `qa.js` (fase 2) | MariaDB | PASS (1) |
| `qa3.js` (fase 3) | MariaDB | PASS (1) |
| `qa4.js` (fase 4) | SQLite | PASS (2) |
| `qa5.js` (fase 5) | MariaDB | PASS, con la reputación y la demanda a cero (1) |
| `qa6.js` (fase 6) | SQLite | 79 comprobaciones, 0 fallos |

(1) En la tanda fallaron nueve pasos por filas de otras pasadas: demanda, envíos en el buzón y tres comerciantes puestos por
`qa7.js editor`. Repetidos con esas tablas vacías, pasan; también el clic en el maniquí, que falló una vez. El historial, que el guion buscaba en el chat, es un menú desde la
0.6.0.

(2) Cinco pasos del guion esperaban textos y precios de la 0.3.0 («hasta las 00:00», el descuento por reputación, tres
comerciantes de fábrica). `reventa` cerraba el menú antes de que acabaran los 64 cobros: ahora espera la respuesta.

## En el cliente

El 2026-12-21, Java 26.3 contra `traders-qa263` (Paper 26.3, SQLite, SackResourcePack, sin RPGRoll-Mobs). Todo PASS:

| Qué | Visto |
|---|---|
| Los diecinueve menús | Con su fondo y cada icono en su casilla: principal, buzón, reputación, historial, tienda, diálogo, confirmación, comparador, tablero, encargo, encargos, catálogo, ofertas, desbloqueados, editor (lista, comerciante, intercambios, intercambio) y monitor |
| Textos al pasar el ratón | Tienda, confirmación, cupón, comparador (por unidad) y monitor (total y cada intercambio) |
| Objetos | Las doce texturas; el cupón brilla al activarlo y se gasta uno; la bolsa da lo suyo; el mapa se vuelve brújula; el catálogo abre su menú; el papel llega al aceptar |
| Bloques | Los dos tableros se ponen y abren el suyo; el campamento arde |

El cliente era uno aparte, sin la cuenta de Sack: `scripts/cliente.ps1` del banco.

## Arreglado en el banco

- **El cupón se ofrecía donde no bajaba el precio.** En un intercambio de precio fijo, o ya en su mínimo, el botón salía y
  usarlo gastaba el cupón a cambio de nada. Ahora ahí no sale. Con prueba.

Los demás fallos fueron del guion o del propio banco: la PC se reinició de golpe el 20 y dejó diez archivos llenos de ceros, entre ellos
`.rpgroll/recursos.properties`. Sin ese registro el plugin toma los YAML por editados a mano y no los actualiza.

## Se queda así

- Los tableros y el campamento son un atril y una fogata de vanilla en el mundo; el dibujo propio lo lleva el ítem.
- Comprar 64 veces con dinero hace 64 cobros seguidos en el hilo principal, y Economy guarda la cartera en cada uno. En el
  disco compartido de Docker son entre 1 y 3 s; sin dinero, 0,1 s como mucho. Ya era así en la 0.3.0. Mirar cuánto es en
  producción antes de la 1.0.
- En las listas de una sola página, los marcos de «anterior» y «siguiente» salen vacíos.
- En el catálogo y en el editor cada comerciante lleva el icono de su primer intercambio: dos que venden pan se ven iguales
  hasta pasar el ratón.

## Sin probar

En el cliente, los goblins de brasas y de la grieta y la ropa del de veta en desierto y nieve: ese servidor no lleva
RPGRoll-Mobs ni FreeMinecraftModels. Tampoco varios admins a la vez en el editor.
