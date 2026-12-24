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

# 0.9.0: los veinte comerciantes

2026-12-22. Paper 26.1.2, SQLite, jar de desarrollo de `13fd65d1` (las tiendas, los 127 intercambios y la subida, con el de `9b605b3d`; entre
los dos solo cambia la auditoría de arbitraje). Guion: `scripts/qa11.js` del banco `traders-qa`.

| Qué | Resultado |
|---|---|
| Subida desde la 0.7.1 con datos: base en la v7, copia previa, mismas filas en diario, reputación y encargos | PASS |
| El granjero editado a mano sigue igual; su versión nueva queda en `.rpgroll/actualizaciones/` | PASS |
| Las veinte tiendas abren y ninguna oferta sale rota | PASS |
| Los 127 intercambios de 19 comerciantes, una vez cada uno: objetos justos y dinero igual al que se ve | PASS |
| Los 110 cobros, en el libro de Economy con su importe | PASS |
| Vendedor de temporada: dos ofertas por estación, y las ocho se compran | PASS |
| Cuatro compras al contrabandista y el sello: la herrera baja 8 y el gremio, 10 | PASS |
| Tableros `cocina` y `caza`, por orden y como bloque | PASS |
| El trofeo paga 92 y un silbato; el silbato trae al coleccionista y se gasta; otra vez el mismo día, ni viene ni se gasta | PASS |
| Evento `vacio`: llega con su modelo, vende y se va | PASS |
| El mercader de las profundidades, dentro de una mazmorra | PASS |
| Los veinte cuerpos: maniquí o modelo, y el clic abre su tienda | PASS |
| Apariciones de día y de noche en llanura, bosque, río, desierto y aldea: los suyos y nadie más | PASS (6) |
| `audit arbitrage` con Cooking, Furniture, Items, Machines, Recipes, Structures y Utilities: ninguna vuelta | PASS (7) |
| Solo la Lib y Traders: sin errores ni avisos, ninguna oferta rota | PASS (8) |
| Con Vault y sin Economy: tres compras cobran lo que marcan | PASS |

(6) `/place structure` no registra la aldea en el mundo: para probar STRUCTURE hace falta una natural (`/locate`).

(7) Arreglado en `13fd65d1`: la auditoría no reconocía los ítems de Utilities ni de Cooking y se saltaba sus recetas. Con compradores malos
plantados encuentra la vuelta por las recetas de Utilities. Cooking no se plantó. Los precios de Utilities se quedan como estaban.

(8) Sin Seasons, el vendedor de temporada nunca aparece solo; si un administrador lo pone a mano, su tienda sale vacía.

Cliente de verdad (Java 26.3, Paper 26.3, jar de `13fd65d1`), subiendo desde los datos de la 0.8.0:

| Qué | Resultado |
|---|---|
| Las 14 skins, de frente | Se ven bien |
| Coleccionista, mercader de las profundidades y mercader del vacío | Se ven bien |
| Goblins de veta, de brasas, de la grieta, de arena y de escarcha; los dos últimos salen solos por su bioma | Se ven bien |
| La tienda del goblin de brasas se abre desde su modelo; la del hechicero, por orden | PASS |
| Catálogo y editor con los veinte | Caben en una página |

En modo espectador se ve un aldeano transparente detrás de cada modelo: es el cuerpo invisible, y en los demás modos no sale.

Sin probar en la 0.9.0: MariaDB, varios jugadores a la vez en los comerciantes nuevos y las animaciones de los modelos en vídeo.

# RPGRoll-Traders 1.0.0 — jar de venta y arreglos de la revisión

2026-12-23. Jar de venta compilado de `065abb15` sin `-Prpgroll.dev` (`DEV_BUILD` a `false`), sha256 `573d4443ff9f…40ddf7`. Se arrancó sin
licencia en Paper 26.3. Lo demás se probó con ese mismo contenido y las dos clases de licencia del jar de desarrollo, en Paper 26.1.2 con
SQLite y RPGRoll-Lib 1.1.16. Guiones: `qa11.js` y `qa12.js`.

| Qué | Resultado |
|---|---|
| Sin licencia: se deshabilita, dice por qué y en qué archivo va la clave; el servidor sigue y no quedan órdenes suyas | PASS |
| Subida desde los datos de la 0.9.0: actualiza los YAML que nadie tocó y conserva los editados | PASS |
| Las veinte tiendas y los 127 intercambios, una vez cada uno: cobran lo que marcan y entregan lo suyo | PASS (1) |
| Las cuatro estaciones del vendedor de temporada; cada cobro, en el libro de Economy; consola sin errores | PASS |
| Pedir 8 con dinero para 5: hace 5, cobra 5 y dice «Se hizo 5 de 8 veces» y por qué | PASS |
| El editor rechaza un libro con dos encantamientos, una caja llena y un pico gastado; acepta un pico nuevo y un libro de uno | PASS |
| Los dos arreglos, vistos en el cliente 26.3 | PASS |
| El jar de venta tal cual, con carpeta nueva y una licencia de prueba de «todo»: la tienda la acepta, también al reiniciar; vende y compra | PASS |

(1) 122 sin RPGRoll-Items ni Utilities, y los 5 que venden cosas suyas en un segundo arranque con ellos.

Sin probar en la 1.0.0: una licencia solo de `traders` (el producto aún no existe en la tienda), MariaDB y varios jugadores.

# RPGRoll-Traders 1.0.1 — nombres en blanco

2026-12-23. Jar de venta compilado de `df7c8017` en una copia limpia, sin `-Prpgroll.dev`, sha256 `148059a024db…1a8d9`. Frente al 1.0.0 vendido
solo cambian `plugin.yml` y los cuatro YAML; ninguna clase. Probado en Paper 26.3 con las dos clases de licencia de desarrollo.

| Qué | Resultado |
|---|---|
| Subida desde los datos de la 1.0.0: actualiza los tres YAML sin tocar y conserva el editado, con el nuevo en `.rpgroll/actualizaciones/` | PASS |
| Copiar el apartado sobre el editado y `/rpgtraders reload`: nombre nuevo | PASS |
| Los cuatro nombres, legibles de día en el cliente 26.3; la tienda del mercader abre | PASS |
| Licencia de prueba solo de `traders` (creada y borrada ese día): la tienda entrega la 1.0.1, idéntica a la probada, y niega Seasons con 403 | PASS |
| Ese jar descargado arranca con esa licencia en Paper 26.3 y responde a sus órdenes; sin compra, porque los bots no entran en 26.3 | PASS |

Sin repetir en la 1.0.1: el arranque sin licencia (las clases son las mismas que en la 1.0.0). Tampoco varios
jugadores a la vez: se probó en la 0.8.0 (20 bots, SQLite y MariaDB) y desde entonces el cobro y las existencias solo ganaron un aviso al terminar.

# RPGRoll-Traders 1.0.2 — precio de las rarezas del vacío

2026-12-23. Jar de venta compilado de `dc12e5bd` en una copia limpia, sin `-Prpgroll.dev`, sha256 `af6e9414ffd1…d19af`. Frente al 1.0.1
solo cambian `plugin.yml` y los dos YAML. Probado en Paper 26.1.2 con SQLite, RPGRoll-Items y las dos clases de licencia de desarrollo.

| Qué | Resultado |
|---|---|
| Subida desde la 1.0.0: el orbe cambia solo; la pluma editada se conserva y la nueva queda en `.rpgroll/actualizaciones/` | PASS |
| Un bot compra la pluma con 60 monedas y el orbe con 120, sin que sobre ni falte nada | PASS |
| Con 59 y 119 no vende y no se pierde ninguna moneda | PASS |

Sin probar en la 1.0.2: con el cliente (solo cambian dos números) y sin licencia (las clases son las mismas).
