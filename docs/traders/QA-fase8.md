# RPGRoll-Traders 0.7.0 — pruebas de la fase 8 (integraciones)

2026-12-21. Banco Docker con Paper 26.1.2, RPGRoll-Lib 1.1.14, Economy 1.1.10, Quests 1.1.11, Mobs 1.6.0, NPCs 1.1.10, Dungeons
1.3.3, Structures 1.3.6, Seasons 1.1.9, Guilds 1.1.12, PlaceholderAPI 2.12.3 y bots; jar de desarrollo de `7f7fc9c5`.
891 pruebas unitarias del módulo y 5509 de todo el repositorio, 0 fallos, ya unido a `main`. Guion: `qa8.js`.

| Qué | SQLite | MariaDB |
|---|---|---|
| Subida de la 0.6.1: arranca sin errores e `integrations.yml` sale con sus 11 puentes | PASS | PASS |
| Estación: el precio pasa de 100 a 200 y a 50; con la confirmación abierta avisa y no cobra | PASS | PASS |
| Evento lanzado por Seasons: trae a sus dos feriantes, repetirlo no los duplica, `stop` y el final del plazo se los llevan | PASS | PASS |
| `/rpgtraders event`: argumentos mal escritos, sin permiso y sin jugadores | PASS | PASS |
| Mazmorra: un comerciante por partida, en las coordenadas del YAML; se compra dentro y se va al abandonar | PASS | PASS |
| Mazmorra: `/dungeon restart`, desconexión y vuelta, y caída del servidor a media partida; ninguno suelto | PASS | PASS |
| Encargos `DUNGEON`: cualquiera, una concreta y otra que no cuenta | PASS | PASS |
| Estructura construida por un jugador desde la mesa: atrae al suyo dentro o a 8 bloques | PASS | PASS |
| La misma estructura, tras reiniciar | PASS | — |
| PlaceholderAPI: reputación, nivel y encargos activos; lo que no existe se queda como estaba escrito | PASS | PASS |
| Los 11 puentes en `false`: arranca limpio y nada de lo suyo responde | PASS | — |
| Sin Dungeons, Structures, Seasons, Quests, Guilds ni PlaceholderAPI: arranca limpio y se comercia | PASS | — |
| Consola sin errores | PASS | PASS |

La 0.7.0 no toca la base de datos: sigue en la v5, con el mismo código de guardado que la 0.6.1.

Regresión de las fases anteriores con la 0.7.0:

| Guion | Base | Resultado |
|---|---|---|
| `qa7.js` (fase 7) | SQLite y MariaDB | 104 y 54 comprobaciones, PASS (1) |
| `qa6.js` (fase 6) | SQLite | 79 comprobaciones, 0 fallos |
| `qa5.js` (fase 5) | MariaDB | 52 comprobaciones, 0 fallos |
| `qa4.js` (fase 4) | SQLite | 47 comprobaciones, 0 fallos |
| `qa.js` (fase 2) | MariaDB | PASS |
| `qa3.js` (fase 3) | MariaDB | PASS (2) |

(1) En SQLite, dos de 50 operaciones no estaban en el libro de Economy: son de los segundos antes de que `qa6.js` matara el
servidor a propósito.

(2) «Despawn quita también el modelo» dio FAIL en las dos pasadas: contaba también a un caballo salvaje que andaba cerca. Del goblin no
quedó nada en ninguna, ni aldeano ni piezas. El guion ya solo cuenta lo suyo.

## Se queda así

- Cambiar `check-every` en `spawn.yml` pide reiniciar, no basta con `/rpgtraders reload`. Ya era así y el archivo lo dice.
- `%rpgtraders_level_…%` devuelve el nombre con su código de color (`&fNeutral`), como los de los demás módulos.
- Economy escribe su libro cada 30 segundos. Si el servidor se cae, su libro pierde lo último; el diario de Traders y las carteras, no.

## Sin probar

- **ItemsAdder, Oraxen y Nexo en el juego.** Son de pago y no los tenemos: están hechos contra su API publicada, con pruebas simuladas.
- Con un cliente de verdad: la 0.7.0 no cambia ningún menú.
- El banco usó un jar anterior a unir `main`: Lib 1.1.16, Dungeons 1.4.1, Structures 1.3.7, Quests 1.1.13 y NPCs 1.1.11 solo han pasado las pruebas
  unitarias con Traders.

# RPGRoll-Traders 0.7.1 — pruebas de la fase 8 (puestos de jugador)

2026-12-22. Mismo banco, ya con `main` unido: RPGRoll-Lib 1.1.16, Economy 1.1.10, Quests 1.1.13 y NPCs 1.1.11; el resto, como en la
0.7.0. Jar de desarrollo de `0fba21cd`. 979 pruebas unitarias del módulo y 5597 de todo el repositorio, 0 fallos. Guion: `qa9.js`.

| Qué | SQLite | MariaDB |
|---|---|---|
| Subida desde la 0.7.0: la base pasa de la v5 a la v6 y conserva las siete tablas comprobadas | PASS | PASS |
| Con el `config.yml` de antes, sin `stalls:`, valen los valores de fábrica | PASS | PASS |
| Poner: sin licencia no; con ella sí, y no se gasta; el tercero no | PASS | PASS |
| Elegir tienda: sale un comerciante con su nombre; pulsarlo o pulsar el puesto abre lo mismo | PASS | PASS |
| Comprar 8: cobra lo que enseña, baja las existencias y paga a la dueña aunque no esté conectada | PASS | PASS |
| Dos jugadores a la vez por la última unidad: la tiene uno y paga uno | PASS | PASS |
| El precio sube con la confirmación abierta: no cobra, ni con doble clic, y enseña el nuevo | PASS | PASS |
| Cofre: solo pegado a un puesto propio y uno por puesto; pasa lo que la tienda vende y deja lo demás | PASS | PASS |
| Cofre: una tolva mete y no saca; se para en `max-stock`, y al subirlo con `reload` sigue | PASS | PASS |
| Otro jugador no rompe el puesto ni el cofre, no abre el cofre, y su puesto al lado no se lo queda; TNT tampoco los rompe | PASS | PASS |
| Chunk descargado y vuelto a cargar, reinicio y servidor matado: un solo comerciante por puesto | PASS | PASS |
| Recoger: antes hay que quitar el cofre, que suelta lo de dentro y a sí mismo una sola vez | PASS (1) | PASS |
| Bloque borrado por orden (como WorldEdit): se van el puesto y su comerciante | PASS | PASS |
| Sin Economy: arranca, no vende, no deja poner puestos y conserva la tienda elegida | PASS | PASS |
| Tienda borrada: el puesto deja de vender y la olvida | PASS | PASS |
| La herrera vende la licencia desde «Respetado»; las dos recetas existen | PASS | PASS |

(1) En SQLite se vieron salir el contenido y el cofre, pero el guion no contaba bien lo que caía al suelo. El recuento exacto es el de
MariaDB.

Regresión con la 0.7.1:

| Guion | Base | Resultado |
|---|---|---|
| `qa8.js` (0.7.0) | MariaDB | 43 y 8 comprobaciones, 0 fallos |
| `qa7.js` (fase 7) | SQLite y MariaDB | 104 y 54 comprobaciones; 2 FAIL del banco en SQLite (2) |
| `qa6.js` (fase 6) | SQLite | 79 comprobaciones; 2 FAIL del guion (3) |
| `qa5.js` (fase 5) | MariaDB | 52 comprobaciones, 0 fallos |
| `qa4.js` (fase 4) | SQLite | 47 comprobaciones; 2 FAIL del guion (3) |
| `qa.js` (fase 2) y `qa3.js` (fase 3) | MariaDB | PASS |

(2) Cuatro operaciones no están en el libro de Economy: son de los segundos antes de que `qa6.js` matara el servidor, ayer y hoy. Y la
mesa automática contó un lingote de la pasada anterior: con el suelo limpio, en MariaDB, pasa.

(3) Esperaban cinco comerciantes de fábrica y ahora son seis. Guiones corregidos.

## Con el cliente

2026-12-22, Minecraft 26.3 en `traders-qa263`, con SQLite y el paquete de SackResourcePack cargado. Montaje: `cliente9.js`.

| Qué | Resultado |
|---|---|
| Los dibujos del puesto, el cofre y la licencia, en la barra; el puesto y el cofre, también en la mano | PASS |
| Poner el puesto y elegir tienda; sale el comerciante, con el nombre de la tienda en su color | PASS |
| Menú del dueño, vista de cliente y cantidad, con su fondo; precio, existencias y «Agotado» | PASS |
| Comprar 8 panes: llegan y vuelve a la lista | PASS |
| Cambiar de tienda desde el menú: la elegida se distingue | FALLO, corregido en `6ca7e516` y visto con el jar nuevo |
| Poner el cofre pegado al puesto y abrirlo | PASS |

El fallo: la tienda elegida llevaba el brillo sobre un cofre, y el cliente no se lo dibuja a los cofres. Ahora es un barril.

## Se queda así

- El cofre comercial se abría con la ventana normal de un barril: es el inventario del propio bloque. Sack pidió dibujarla el
  2026-12-22 y va en la 0.8.0, sin ver aún en el cliente.

- Al negar la colocación de un puesto o un cofre, Paper escribe en la consola `POI data mismatch`: el barril es un puesto de trabajo de
  aldeano. No estropea nada.
- Si el servidor se cae, lo que el cofre pasó a la tienda desde el último guardado del chunk puede volver a estar en el cofre.
- Economy solo deja crear una tienda por jugador desde su menú: con dos puestos, los dos enseñan la misma.

## Sin probar

- Con el cliente, recoger el puesto desde su botón. En el banco pasa.
- Dungeons 1.4 y Structures 1.3.7: el banco sigue con 1.3.3 y 1.3.6.
- Muchos puestos a la vez: no se midió el rendimiento.
