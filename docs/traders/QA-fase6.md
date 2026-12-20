# RPGRoll-Traders 0.5.0 — pruebas de la fase 6 (contratos y tableros)

2026-12-20. Banco Docker con Paper 26.1.2, RPGRoll-Economy 1.1.10, RPGRoll-Quests 1.1.11, RPGRoll-Mobs 1.4.0 y bots; jar de
desarrollo. 634 pruebas unitarias del módulo y 4879 de todo el repositorio, 0 fallos. Guion: `qa6.js`; la tanda entera,
`tanda6.sh`.

| Qué | SQLite | MariaDB |
|---|---|---|
| Base de la 0.4.0: migra a la v5 y conserva diario, usos, demanda, reputación y buzón (en SQLite, con copia antes) | PASS | PASS |
| Los YAML de la 0.4.0 sin tocar ganan su `board:`; se crea `contracts.yml` | PASS | PASS |
| Contenido de fábrica: granjero y goblin de veta con su botón, y dos diarios y uno semanal en cada tablero | PASS | PASS |
| Aceptar, los siete a la vez, y un octavo que no | PASS | PASS |
| Entregar: sin los ítems no se cobra; con cinco clics seguidos se paga una vez | PASS | PASS |
| Cosechar (el verde no cuenta), cazar, fabricar (suelto y con Mayús), cocinar, recoger y llegar a un sitio | PASS | PASS |
| Cazar un mob de RPGRoll-Mobs | PASS | PASS |
| Inventario lleno al terminar: los ítems van al buzón, el dinero llega, y se recoge una vez | PASS | PASS |
| Abandonar por el menú (dos clics) y con `/quest abandon`: resta la mitad y avisa | PASS | PASS |
| Plazo de un minuto, conectado y desconectado: vence, resta una sola vez, y cazar después no paga | PASS | PASS |
| Bloqueado por nivel, semanal, especial, y `/quest start` de un contrato rechazado | PASS | PASS |
| Volver a sortear: sin dinero no; cobra 50 cada vez, dos al día, y no cambia las ofertas de los demás | PASS | PASS |
| Tienda → tablero → encargo → encargos, y vuelta; un `board:` que no existe avisa y no pone botón | PASS | PASS |
| Una misión del admin con `TRADE_WITH` y `HARVEST_CROP` avanza | PASS | PASS |
| `/questadmin reload` y `/rpgtraders reload`: no se pierde nada | PASS | PASS |
| Plantilla borrada con un encargo aceptado: se cancela, no castiga y lo dice | PASS | PASS |
| Reinicio normal: mismos contratos, plazos y progreso | PASS | PASS |
| `kill`: el contrato sigue vivo, lo ya cobrado no se paga otra vez, y se puede terminar (1) | PASS | PASS |
| Sin Quests: solo salen entregas, se cobran, y la misión a medias sigue sin castigo | PASS | — |
| Consola sin errores | PASS | PASS |

(1) El progreso vuelve a 0: Quests lo guarda al salir y al completar, no en cada avance. Es lo previsto en el plan.

Regresión, con el cobro ya compartido entre intercambios y contratos:

| Guion | Base | Resultado |
|---|---|---|
| `qa.js` (fase 2) | MariaDB | 30 comprobaciones, 0 fallos |
| `qa3.js` (fase 3) | MariaDB | PASS; `invocado`, al repetirlo (2) |
| `qa4.js` (fase 4) | SQLite | 48 comprobaciones; un aviso de precio, correcto (3) |
| `qa5.js` (fase 5) | MariaDB | PASS, con la reputación de la jugadora de prueba a cero (4) |

(2) En la tanda, la jugadora murió quemada a mitad del paso. Repetido solo, 4 de 4.

(3) El mercado de Economy bajó un paso entre ver el precio y confirmar: «El precio cambió: revísalo y confirma otra vez», y
no cobró nada. El banco lleva `quote-tolerance: 0.0`; de fábrica es 0.02 y un cambio así no se nota.

(4) `gana` y `precios` piden una jugadora sin reputación, y en la tanda conservaba la de la fase 5. Repetidos con la tabla
vacía, 47 de 47; `guarda`, `reinicio` y `guardado` pasaron ya en la tanda.

## Arreglado en el banco

- **Cocinar contaba mal.** Paper lanza `FurnaceExtractEvent` una vez por receta usada y luego las olvida: al sacar el horno en
  dos veces solo contaba la primera, y lo que salía de dos recetas (hierro de mena y en bruto) contaba doble. Ahora se cuenta
  lo que se saca en el propio clic. Con prueba, y visto en el banco sacando media pila cada vez.

Los demás fallos fueron del guion: varias órdenes RCON a la vez se perdían. `lib.js` ya las manda de una en una.

## Se queda así

- Al terminar una misión salen dos avisos: el de Traders y el de Quests («✔ Misión completada: q6_caza»).
- `/quest list` enseña a los jugadores las misiones de los contratos, aunque no puedan empezarlas.
- Al fabricar con Ctrl + Q se cuenta una vez la receta, aunque el juego las haga todas.

## Sin probar

El cliente de Sack: los tres menús nuevos, el principal con cuatro botones y el botón del tablero en la tienda, además de lo
pendiente de la 0.4.0. Tampoco las estaciones de RPGRoll-Crafting en un servidor (solo en pruebas unitarias), ni una base con
muchos contratos (se cargan todos en memoria al arrancar).
