# RPGRoll-Traders 0.8.0 — pruebas de la fase 9 (primera entrega)

2026-12-22. Banco Docker con Paper 26.1.2 y bots, y Paper 26.3 con cliente. RPGRoll-Lib 1.1.16, Economy 1.1.10, Quests 1.1.13,
NPCs 1.1.11, Dungeons 1.4.1, Structures 1.3.7, Mobs 1.7.0, Seasons 1.1.9 y Guilds 1.1.12. Jar de desarrollo de `4fe0a196`; el índice del
monitor y la regresión, con el de `4a55c12f`. 1036 pruebas unitarias del módulo, 0 fallos. Guion: `qa10.js`.

| Qué | SQLite | MariaDB |
|---|---|---|
| Subida de la 0.7.1 (v6 a v7): copia de seguridad en SQLite, y cada fila vieja del diario cuenta una vez | PASS | PASS |
| La misma subida, retomada después de cortarse a medias (la columna ya existía) | — | PASS |
| Comprar 64 con dinero: un cobro, una entrega y una fila con `times` 64; unos 155 ms desde el clic hasta ver los panes | PASS | PASS |
| 64 con dinero para 36: se hacen 36 y dice por qué no hubo más. Lo mismo sin sitio y con un trueque a medias | PASS | PASS |
| Pociones y libros; un intercambio de un plugin que no está no existe y no avisa; `max-uses: tres` se rechaza con su nombre | PASS | PASS |
| Sube el precio, o se pierde el permiso, con la confirmación abierta: no cobra | PASS | PASS |
| Dos administradores cambian a la vez el mismo precio: queda uno de los dos y el archivo entero | PASS | PASS |
| 20 bots a la vez por un stock `GLOBAL` de 10: salen 10 y se pagan 10 | PASS | PASS |
| 46 puestos con su comerciante y 30 más: 3,2 ms por tick (antes, unos 3) | — | PASS |
| Monitor con un millón de filas | — | PASS (1) |
| WorldGuard con `mob-spawning deny`: ni los de paso ni los que salen solos; los permanentes y los puestos, sí | — | PASS |
| GriefPrevention: aparecen todos | — | PASS |
| En las dos: un extraño no pone su puesto ni lo pierde, compra en los que ya había y no hace daño al comerciante | — | PASS |
| Consola sin errores de Traders | PASS | PASS |

(1) El monitor suma los últimos 7 días. Con un millón de filas en 90 días tardaba 6,6 s y ahora tarda 0,3: la v7 lleva un índice con todas las
columnas de su consulta (uno solo por `created_at` no lo usaba MariaDB). Con el millón entero dentro de los 7 días, que son 1,6
intercambios por segundo sin parar, sigue en unos 4,3 s. En ningún caso se para el servidor.

## Con el cliente (Minecraft 26.3)

Con el cliente aparte de las pruebas (`scripts/cliente.ps1`, jugador `QaVista`), no con el del launcher: el inicio de sesión de Xbox estaba
caído.

| Qué | Resultado |
|---|---|
| La herrera con el paquete: de frente, de lado y de espaldas, con la segunda capa en relieve | Se ve bien |
| La herrera sin el paquete | **Morada y negra** |
| Comprar 64 picos con 3 en stock: entrega 3, cobra 9 hierros y avisa de que no quedan | PASS |
| El comerciante de paso se va con la confirmación abierta: «Ese intercambio ya no se ofrece», y no cobra | PASS |
| Morir con la confirmación abierta: se cierra y no cobra | PASS |
| El cofre comercial, abierto con su fondo: título, casillas y cosas en su sitio (jar de `5713f012`) | PASS |

## Regresión de las fases anteriores

| Guion | Base | Resultado |
|---|---|---|
| `qa9.js` (puestos) | MariaDB | 75 comprobaciones, 0 fallos del plugin (2) |
| `qa8.js` (integraciones) | MariaDB | PASS; la mazmorra, a la segunda: 17 de 17 (3) |
| `qa7.js` (fase 7) | SQLite y MariaDB | 104 y 54 comprobaciones; el libro de Economy, igual que en la 0.7.1 (4) |
| `qa6.js` (fase 6) | SQLite | 79 comprobaciones; `abandona`, a la segunda (3) |
| `qa5.js` (fase 5) | MariaDB | 52 comprobaciones, 0 fallos del plugin (2) |
| `qa4.js` (fase 4) | SQLite y MariaDB | PASS; demanda, reventa y mercado, repetidas en MariaDB: 16 de 16 (3) |
| `qa3.js` (fase 3) | MariaDB | PASS, con el guion puesto al día: la herrera ya no es un aldeano |
| `qa.js` (fase 2), con Economy | MariaDB | PASS |
| `qa.js` (fase 2), con Vault y sin Economy | SQLite | PASS, con una duda (5) |
| Monitor con un millón de filas | SQLite | PASS: 0,7 a 0,8 s |

(2) «Consola sin errores» falla en casi todos los tramos por conexiones que no salieron (Mojang, PaperMC y PlaceholderAPI). De Traders, nada.

(3) Con varios bots a la vez, un menú o una partida no llegaron a tiempo y el guion siguió sin ellos. Sueltas pasan.

(4) Las mismas cuatro operaciones del 21 y el 22 de diciembre, de cuando los guiones mataban el servidor.

(5) En la tanda larga, tres compras seguidas al goblin no se hicieron: ni cobró ni gastó usos. Repetido tres veces, con los mismos pasos
antes, no vuelve a pasar. Causa sin aclarar.

## Se queda así

- Entre poner el jar y `/srp publish`, quien lleve un paquete viejo ve «▯» delante del nombre del cofre comercial. Los demás menús no: la
  Lib lo comprueba, pero no lo ofrece fuera de ella.
- Dentro de un terreno ajeno, GriefPrevention escribe su «no tienes permiso» al abrir un puesto, aunque la tienda se abre y vende.
- Los tiempos de `spawn.yml` piden reiniciar, como antes.

## Decidido

- **Las skins sin el paquete.** Quien lo rechaza ve al comerciante morado y negro, así que el paquete es obligatorio (Sack, 2026-12-22):
  `distribution.required: true` en SackResourcePack, que echa a quien lo rechaza. En main ya estaba. No se sube nada a mineskin.org.
