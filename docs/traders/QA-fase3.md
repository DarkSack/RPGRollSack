# RPGRoll-Traders 0.2.0 — pruebas de la fase 3 (aparición y cuerpos)

2026-12-17. Banco Docker con Paper 26.1.2 y bots; jar de desarrollo. 214 pruebas unitarias, 0 fallos.

| Qué | Resultado |
|---|---|
| Base 0.1.0 en SQLite: migra a la v2, deja copia y conserva el diario | PASS |
| Base 0.1.0 en MariaDB: migra a la v2 y conserva el diario (sin copia: es de SQLite) | PASS |
| `spawn`, `spawn … temp`, `despawn`, permisos, `/invocar comerciante:<id>` | PASS |
| Clic izquierdo y derecho, en supervivencia y creativo; saludo | PASS |
| `/kill`, rayo: sigue habiendo un cuerpo, sin botín | PASS |
| Descargar el chunk y volver: un cuerpo, con y sin modelo | PASS |
| `docker kill`: un cuerpo por permanente, ningún temporal, sin restos del modelo | PASS |
| Aparición natural en superficie, cueva y Nether (no en el techo); límite por zona, aviso, horario y caducidad | PASS |
| Ítem de invocación con maniquí: gasta 1 solo si aparece; espera entre usos | PASS |
| `reload` cambia el cuerpo; un comerciante sin archivo conserva su fila y vuelve con él | PASS |
| Goblin con modelo de FreeMinecraftModels, también si estaba puesto antes de que FMM arranque | PASS |
| Cuerpo de un mob hostil (`forest_goblin`) 60 s junto a un jugador: ni pega ni se mueve | PASS |
| Regresión de la fase 2: goblin, dinero, economía caída, inventario lleno, clics, NPC, corte y buzón | PASS |
| Coste de 20 goblins con modelo y un jugador: de 0,8 a 1,1 ms por tick (1,0 a 1,8 ms en P95) | Medido |

Arreglado durante las pruebas: con modelo, FreeMinecraftModels esconde la entidad al cliente y un clic derecho con la
mano vacía no llegaba al servidor. Los cuerpos con modelo llevan ahora una caja de clic invisible (`Interaction`).

Cliente de verdad (Java 26.3, Paper 26.3, FreeMinecraftModels 2.14.0, Mobs 1.4.0): los tres comerciantes se ven, el goblin
con su modelo y su nombre; clic derecho con la mano vacía e izquierdo abren el menú; un trueque de 8 de hierro en bruto
por 2 esmeraldas entrega bien. PASS.

Arreglado tras verlo en el cliente: el título del menú usaba el color del nombre y el gris de la herrera casi no se leía.
Ahora sale en gris oscuro (`shop.title` y `confirm.title` en `lang/`; `{name}` es el nombre sin colores y `{trader}` con
ellos). Comprobado en el banco con un bot, no en el cliente.

Sin probar: comprar o vender con dinero en el cliente, WorldGuard, la skin firmada de un maniquí y varios jugadores a la vez.

FreeMinecraftModels tarda unos dos minutos en arrancar en el banco. Hasta entonces el goblin se ve como un aldeano.
